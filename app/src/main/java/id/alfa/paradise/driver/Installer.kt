// Aksi driver: Mulai (insmod/jalankan skrip), Hentikan (rmmod), Hapus, dan versi berurutan. Semua lewat pdr.sh + verifikasi.
package id.alfa.paradise.driver

import id.alfa.paradise.log.LogBus
import id.alfa.paradise.root.Backend
import id.alfa.paradise.root.BackendResult
import id.alfa.paradise.root.ScriptRunner

class Installer(
    private val backend: Backend,
    private val repo: DriverRepo,
    private val state: StateStore,
    private val log: LogBus,
    private val runner: ScriptRunner,
) {
    /** Mulai satu berkas. Output: tawaran berurutan bila butuh dependency, selain itu null. */
    suspend fun install(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? = when (f.type) {
        FileType.KO -> loadKo(f, files, mods)
        FileType.SH -> { runSh(f); null }
        FileType.OTHER -> { log.warn("${f.name} bukan .ko/.sh, tidak bisa dijalankan"); null }
    }

    private suspend fun loadKo(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        val live = mods.map { it.name }.toSet()
        val missing = f.info.depends.filter { it !in live }
        if (missing.isNotEmpty()) {
            val order = Deps.loadOrder(f, files, live)
            if (order != null) {
                return ChainOffer("Butuh dependency", "${f.name} butuh modul: ${missing.joinToString()}. Mulai berurutan?",
                    order.map { it.name }, unload = false)
            }
            log.warn("${f.name} butuh ${missing.joinToString()} yang belum aktif dan tidak ada di /data/local/tmp")
        }
        if (f.info.vermagicMatch == VermagicMatch.MISMATCH) {
            log.warn("vermagic ${f.info.vermagic} tidak cocok dengan kernel; insmod kemungkinan ditolak")
        }
        val ok = loadOne(f)
        if (ok != null) return null
        val syms = lastSyms
        if (syms.isEmpty()) return null
        val providers = files.filter { p -> p.type == FileType.KO && p.name != f.name && p.info.exports.any { it in syms } }
        if (providers.isEmpty()) return null
        return ChainOffer("Unknown symbol", "Simbol ${syms.joinToString()} disediakan oleh ${providers.joinToString { it.name }}. Mulai berurutan?",
            providers.map { it.name } + f.name, unload = false)
    }

    private var lastSyms: List<String> = emptyList()

    /** insmod + verifikasi /proc/modules. Output: nama modul bila aktif, null bila gagal. */
    private suspend fun loadOne(f: DriverFile): String? {
        log.cmd("insmod /data/local/tmp/${f.name}")
        val r = backend.call("load", f.name)
        lastSyms = r.all("USYM").map { it.col(0) }
        if (r.ok) {
            val m = r.first("OK")!!.col(0)
            log.success("${f.name} aktif sebagai '$m' (${r.first("OK")!!.col(1)})")
            repo.remember(f, action = "load", result = "SUCCESS")
            return m
        }
        val stage = fail(r, "insmod ${f.name}")
        repo.remember(f, action = "load", result = "FAILED", stage = stage)
        return null
    }

    /**
     * Jalankan skrip secara interaktif (output langsung, bisa dijawab y/n lewat kolom input); sukses = exit code 0.
     * Modul baru yang dimuat skrip dicatat untuk tombol Hentikan.
     */
    suspend fun runSh(f: DriverFile): Boolean {
        log.cmd("sh /data/local/tmp/${f.name}")
        val r = runner.run(f.name, SH_TIMEOUT_MS, onLine = { log.info("│ $it") }, onPartial = log::partial)
        if (runner.wasStopped) {
            log.info("■ ${f.name} dihentikan")
            return false
        }
        val newMods = r.all("NEWMOD").map { it.col(0) }
        newMods.forEach { log.info("modul baru aktif: $it") }
        if (r.ok) {
            log.success("${f.name} selesai, exit code 0" + if (newMods.isEmpty()) "" else " (+${newMods.size} modul)")
            repo.remember(f, action = "run", result = "SUCCESS", scriptModules = (f.scriptModules + newMods).distinct())
            return true
        }
        val stage = fail(r, "sh ${f.name}")
        repo.remember(f, action = "run", result = "FAILED", stage = stage, scriptModules = (f.scriptModules + newMods).distinct())
        return false
    }

    /** Hentikan. Output: tawaran "Hentikan Berurutan" bila modul masih dipakai modul lain. */
    suspend fun uninstall(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        val targets = if (f.type == FileType.KO) listOfNotNull(f.info.moduleName) else f.scriptModules.reversed()
        val liveTargets = targets.filter { t -> mods.any { it.name == t } }
        if (liveTargets.isEmpty()) {
            log.info("${f.name}: tidak ada modul aktif untuk dihentikan")
            return null
        }
        for (m in liveTargets) {
            val users = mods.first { it.name == m }.usedBy
            if (users.isNotEmpty()) return offerUnloadChain(m, files, mods)
            if (!unloadOne(m)) return null
        }
        repo.remember(f, action = "unload", result = "OK")
        return null
    }

    private fun offerUnloadChain(m: String, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        val order = Deps.unloadOrder(m, mods)
        val own = files.flatMap { listOfNotNull(it.info.moduleName) + it.scriptModules }.toSet()
        val foreign = order.filter { it != m && it !in own }
        if (foreign.isNotEmpty()) {
            log.failed(ErrStage.KERNEL_MOD, "$m masih dipakai modul sistem/vendor: ${foreign.joinToString()}. Tidak dihentikan otomatis.")
            return null
        }
        log.warn("$m masih dipakai oleh: ${mods.first { it.name == m }.usedBy.joinToString()}")
        return ChainOffer("Modul masih dipakai", "$m dipakai modul lain. Hentikan berurutan: ${order.joinToString(" → ")}?",
            order, unload = true)
    }

    /** rmmod + verifikasi hilang dari /proc/modules. */
    suspend fun unloadOne(m: String): Boolean {
        log.cmd("rmmod $m")
        val r = backend.call("unload", m)
        if (r.ok) {
            log.info("✓ $m dihentikan (${r.first("OK")!!.col(1)})")
            return true
        }
        fail(r, "rmmod $m")
        return false
    }

    /** Jalankan langkah berurutan; berhenti di langkah pertama yang gagal. */
    suspend fun runChain(offer: ChainOffer, files: List<DriverFile>) {
        log.info("${if (offer.unload) "Hentikan" else "Mulai"} Berurutan: ${offer.steps.joinToString(" → ")}")
        offer.steps.forEachIndexed { i, step ->
            log.info("langkah ${i + 1}/${offer.steps.size}: $step")
            val ok = if (offer.unload) unloadOne(step) else installStep(step, files)
            if (!ok) {
                log.failed(ErrStage.KERNEL_MOD, "berhenti di langkah ${i + 1} ($step)")
                return
            }
        }
        if (!offer.unload) { state.saveChain(offer.steps); repo.persist() }
        log.info("berurutan selesai: ${offer.steps.size} langkah terverifikasi")
    }

    private suspend fun installStep(name: String, files: List<DriverFile>): Boolean {
        val f = files.firstOrNull { it.name == name } ?: run {
            log.failed(ErrStage.FILE_IO, "$name tidak ditemukan saat scan"); return false
        }
        return if (f.type == FileType.SH) runSh(f) else loadOne(f) != null
    }

    /** Hapus berkas dari /data/local/tmp; hentikan dulu bila modulnya aktif. */
    suspend fun delete(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        if (f.active) {
            val offer = uninstall(f, files, mods)
            if (offer != null) return offer
            if (repoActive(f)) return null
        }
        log.cmd("rm /data/local/tmp/${f.name}")
        val r = backend.call("rm", f.name)
        if (r.ok) { log.info("✓ ${f.name} dihapus"); repo.forget(f.name) } else fail(r, "rm ${f.name}")
        return null
    }

    private suspend fun repoActive(f: DriverFile): Boolean {
        val live = repo.modules().map { it.name }.toSet()
        val still = (listOfNotNull(f.info.moduleName) + f.scriptModules).any { it in live }
        if (still) log.failed(ErrStage.KERNEL_MOD, "${f.name} tidak dihapus karena modulnya masih aktif")
        return still
    }

    companion object {
        /** Batas waktu skrip interaktif (menunggu jawaban pengguna). */
        const val SH_TIMEOUT_MS = 10 * 60 * 1000L
    }

    /** Catat [FAILED] dengan lokasi error + pesan perintah/dmesg. */
    fun fail(r: BackendResult, what: String): ErrStage {
        val err = r.error
        val stage = err?.col(0)?.let { s -> ErrStage.entries.firstOrNull { it.name == s } } ?: ErrStage.KERNEL_MOD
        log.failed(stage, err?.col(1)?.ifBlank { null } ?: "$what gagal")
        r.all("DMESG").forEach { log.info("dmesg: ${it.col(0)}") }
        return stage
    }
}
