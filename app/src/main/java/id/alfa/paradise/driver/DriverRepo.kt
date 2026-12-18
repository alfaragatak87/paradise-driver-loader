// Scan /data/local/tmp + /proc/modules lewat pdr.sh, lalu hitung status BARU/DIGANTI/TIDAK BERUBAH/DIHAPUS dari state.json.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t
import android.content.Context
import id.alfa.paradise.log.LogBus
import id.alfa.paradise.root.Backend
import java.io.File

class DriverRepo(
    context: Context,
    private val backend: Backend,
    private val state: StateStore,
    private val log: LogBus,
) {
    private val pm = context.packageManager
    private val pkgFile = File(context.cacheDir, "pkgs.txt")
    private val inspectCache = mutableMapOf<String, DriverInfo>()

    suspend fun modules(): List<KMod> = backend.call("modules").all("MOD").map {
        KMod(
            name = it.col(0),
            size = it.col(1).toLongOrNull() ?: 0,
            refcnt = it.col(2).toIntOrNull() ?: 0,
            usedBy = it.col(3).split(',').map(String::trim).filter { u -> u.isNotBlank() && u != "-" },
            state = it.col(4),
        )
    }

    /** Jalur /dev dan /proc yang ada sekarang (untuk mencari antarmuka baru yang dibuat driver). */
    suspend fun nodes(): Set<String> = backend.call("nodes").all("NODE").map { it.col(0) }.toSet()

    /**
     * Input: tampilkan semua berkas atau hanya .ko/.sh, versi kernel, modul aktif.
     * Output: daftar berkas + entri DIHAPUS (ada di state.json tapi berkasnya sudah hilang).
     */
    suspend fun scan(showAll: Boolean, kernel: String, mods: List<KMod>, bootAt: Long = 0, nodes: Set<String> = emptySet()): List<DriverFile> {
        writePackageList()
        val r = backend.call("scan", if (showAll) "all" else "drivers")
        r.error?.let { log.failed(ErrStage.FILE_IO, "scan: ${it.col(1)}"); return emptyList() }
        val live = mods.filter { it.state == "Live" }.map { it.name }.toSet()
        val found = r.all("FILE").map { rec ->
            val name = rec.col(0)
            val sha = rec.col(4)
            val uid = rec.col(3).toIntOrNull() ?: -1
            val entry = state.files[name]
            val info = inspect(name, sha, kernel)
            val owner = Inspector.owner(pm, uid)
            val scriptMods = entry?.scriptModules.orEmpty()
            DriverFile(
                name = name, type = FileType.of(name),
                size = rec.col(1).toLongOrNull() ?: 0, mtime = rec.col(2).toLongOrNull() ?: 0,
                uid = uid, sha256 = sha,
                status = when {
                    entry == null -> FileStatus.NEW
                    entry.sha256 != sha -> FileStatus.CHANGED
                    else -> FileStatus.SAME
                },
                origin = Inspector.origin(entry, sha, owner), owner = owner, info = info,
                active = info.moduleName?.let { it in live } ?: scriptMods.any { it in live },
                scriptModules = scriptMods,
                lastRun = lastRunOf(entry, sha),
                hidden = hiddenRunning(info, lastRunOf(entry, sha), bootAt, live),
                nodes = entry?.nodes.orEmpty().filter { it in nodes },
            )
        }
        val names = found.map { it.name }.toSet()
        val deleted = state.files.filterKeys { it !in names }
            .filter { (k, _) -> showAll || FileType.of(k) != FileType.OTHER }
            .map { (k, e) -> deletedFile(k, e, live) }
        return (found + deleted).sortedWith(compareBy({ it.status == FileStatus.DELETED }, { it.type }, { it.name }))
    }

    private suspend fun inspect(name: String, sha: String, kernel: String): DriverInfo {
        if (FileType.of(name) == FileType.OTHER) return DriverInfo(purpose = t("Berkas lain", "Other file"))
        val key = "$name@$sha"
        inspectCache[key]?.let { return it }
        val r = backend.call("inspect", name, pkgFile.absolutePath)
        val info = Inspector.parse(name, r, kernel)
        inspectCache[key] = info
        return info
    }

    private fun deletedFile(name: String, e: StateEntry, live: Set<String>) = DriverFile(
        name = name, type = FileType.of(name), size = e.size, mtime = e.mtime, uid = -1,
        sha256 = e.sha256, status = FileStatus.DELETED,
        origin = if (e.origin == "app") t("Upload app", "App upload") else t("Eksternal", "External"), owner = "-",
        info = DriverInfo(moduleName = e.moduleName, purpose = t("Berkas sudah dihapus dari luar", "File was deleted externally")),
        active = e.moduleName?.let { it in live } ?: false,
        scriptModules = e.scriptModules,
    )

    /** Daftar paket terpasang (nama paket lengkap) untuk mencari jejak paket di dalam berkas. */
    private fun writePackageList() {
        if (pkgFile.exists() && System.currentTimeMillis() - pkgFile.lastModified() < PKG_TTL_MS) return
        val names = pm.getInstalledPackages(0).map { it.packageName }.filter { it.count { c -> c == '.' } >= 2 }
        pkgFile.writeText(names.joinToString("\n") + "\n")
        pkgFile.setReadable(true, false)
    }

    /** Catat berkas sebagai "sudah dikenal" (status jadi TIDAK BERUBAH sampai isinya berubah lagi). */
    fun remember(f: DriverFile, origin: String? = null, action: String? = null, result: String? = null,
                 stage: ErrStage? = null, scriptModules: List<String>? = null, nodes: List<String>? = null) {
        val old = state.files[f.name]
        val keepOrigin = origin ?: if (old?.origin == "app" && old.sha256 == f.sha256) "app" else "external"
        state.put(f.name, StateEntry(
            sha256 = f.sha256, size = f.size, mtime = f.mtime, type = f.type.name.lowercase(),
            origin = keepOrigin, uploadedAt = old?.uploadedAt ?: 0,
            moduleName = f.info.moduleName ?: old?.moduleName,
            lastAction = action ?: old?.lastAction, lastResult = result ?: old?.lastResult,
            lastErrorStage = stage?.name ?: if (result == "SUCCESS") null else old?.lastErrorStage,
            scriptModules = scriptModules ?: old?.scriptModules.orEmpty(),
            lastRunAt = if (action == "run" && result == "SUCCESS") System.currentTimeMillis() / 1000 else old?.lastRunAt ?: 0,
            nodes = nodes ?: old?.nodes.orEmpty(),
        ))
        persist()
    }

    /**
     * Skrip yang menanam modul .ko, sukses dijalankan sejak boot terakhir, tetapi modulnya tidak terlihat
     * di /proc/modules: dianggap masih berjalan secara tersembunyi (hanya restart HP yang bisa mematikannya).
     */
    private fun hiddenRunning(info: DriverInfo, lastRun: Long, bootAt: Long, live: Set<String>): Boolean {
        val mod = info.embeddedModule ?: return false
        return bootAt > 0 && lastRun > bootAt && mod.replace('-', '_') !in live
    }

    /** Skrip yang terakhir sukses dijalankan untuk isi yang sama (sha256 cocok). */
    private fun lastRunOf(e: StateEntry?, sha: String): Long = when {
        e == null || e.sha256 != sha -> 0
        e.lastAction != "run" || e.lastResult != "SUCCESS" -> 0
        e.lastRunAt > 0 -> e.lastRunAt
        else -> -1
    }

    /** Hapus cache hasil inspect (dipakai saat bahasa diganti supaya teks kegunaan ikut berganti). */
    fun clearCache() = inspectCache.clear()

    fun forget(name: String) { state.remove(name); persist() }

    fun markUploaded(name: String, sha: String, size: Long) {
        state.put(name, StateEntry(sha256 = sha, size = size, mtime = System.currentTimeMillis() / 1000,
            type = FileType.of(name).name.lowercase(), origin = "app", uploadedAt = System.currentTimeMillis() / 1000))
        persist()
    }

    fun persist() {
        runCatching { state.save() }.onFailure { log.failed(ErrStage.STATE_SYNC, t("simpan state.json: ${it.message}", "save state.json: ${it.message}")) }
    }

    companion object {
        const val PKG_TTL_MS = 10 * 60 * 1000L
    }
}
