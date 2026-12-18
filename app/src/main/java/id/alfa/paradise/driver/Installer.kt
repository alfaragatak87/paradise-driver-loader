// Aksi driver: Mulai (insmod/jalankan skrip), Hentikan (rmmod), Hapus, dan versi berurutan. Semua lewat pdr.sh + verifikasi.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t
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
        FileType.OTHER -> { log.warn(t("${f.name} bukan .ko/.sh, tidak bisa dijalankan", "${f.name} is not a .ko/.sh, cannot run it")); null }
    }

    private suspend fun loadKo(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        val live = mods.map { it.name }.toSet()
        val missing = f.info.depends.filter { it !in live }
        if (missing.isNotEmpty()) {
            val order = Deps.loadOrder(f, files, live)
            if (order != null) {
                return ChainOffer(t("Butuh dependency", "Needs dependency"), t("${f.name} butuh modul: ${missing.joinToString()}. Mulai berurutan?", "${f.name} needs modules: ${missing.joinToString()}. Run in order?"),
                    order.map { it.name }, unload = false)
            }
            log.warn(t("${f.name} butuh ${missing.joinToString()} yang belum aktif dan tidak ada di /data/local/tmp", "${f.name} needs ${missing.joinToString()}, which is not running and not in /data/local/tmp"))
        }
        if (f.info.vermagicMatch == VermagicMatch.MISMATCH) {
            log.warn(t("vermagic ${f.info.vermagic} tidak cocok dengan kernel; insmod kemungkinan ditolak", "vermagic ${f.info.vermagic} does not match the kernel; insmod will likely be rejected"))
        }
        val ok = loadOne(f)
        if (ok != null) return null
        val syms = lastSyms
        if (syms.isEmpty()) return null
        val providers = files.filter { p -> p.type == FileType.KO && p.name != f.name && p.info.exports.any { it in syms } }
        if (providers.isEmpty()) return null
        return ChainOffer("Unknown symbol", t("Simbol ${syms.joinToString()} disediakan oleh ${providers.joinToString { it.name }}. Mulai berurutan?", "Symbols ${syms.joinToString()} are provided by ${providers.joinToString { it.name }}. Run in order?"),
            providers.map { it.name } + f.name, unload = false)
    }

    private var lastSyms: List<String> = emptyList()

    /** insmod + verifikasi /proc/modules. Output: nama modul bila aktif, null bila gagal. */
    private suspend fun loadOne(f: DriverFile): String? {
        log.cmd("insmod /data/local/tmp/${f.name}")
        val before = repo.nodes()
        val r = backend.call("load", f.name)
        lastSyms = r.all("USYM").map { it.col(0) }
        if (r.ok) {
            val m = r.first("OK")!!.col(0)
            log.success(t("${f.name} aktif sebagai '$m'", "${f.name} running as '$m'") + " (${r.first("OK")!!.col(1)})")
            repo.remember(f, action = "load", result = "SUCCESS", nodes = newNodes(f, before))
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
        val before = repo.nodes()
        val r = runner.run(f.name, SH_TIMEOUT_MS, onLine = { log.info("│ $it") }, onPartial = log::partial)
        if (runner.wasStopped) {
            log.info(t("■ ${f.name} dihentikan", "■ ${f.name} stopped"))
            return false
        }
        val newMods = r.all("NEWMOD").map { it.col(0) }
        newMods.forEach { log.info(t("modul baru aktif: $it", "new module running: $it")) }
        if (r.ok) {
            log.success(t("${f.name} selesai, exit code 0", "${f.name} finished, exit code 0") + if (newMods.isEmpty()) "" else t(" (+${newMods.size} modul)", " (+${newMods.size} modules)"))
            repo.remember(f, action = "run", result = "SUCCESS", scriptModules = (f.scriptModules + newMods).distinct(),
                nodes = newNodes(f, before))
            return true
        }
        val stage = fail(r, "sh ${f.name}")
        repo.remember(f, action = "run", result = "FAILED", stage = stage, scriptModules = (f.scriptModules + newMods).distinct())
        return false
    }

    /**
     * Jalur /dev atau /proc yang muncul sesudah [f] dimulai (dibanding [before]). Jalur lama yang sudah tercatat
     * dan masih ada tetap dipakai (Mulai ulang tidak membuat jalur baru). Output: daftar jalur, dicatat di log.
     */
    private suspend fun newNodes(f: DriverFile, before: Set<String>): List<String> {
        val now = repo.nodes()
        val fresh = (now - before).sorted()
        val kept = state.files[f.name]?.nodes.orEmpty().filter { it in now }
        fresh.forEach { log.info(t("jalur baru dari ${f.name}: $it", "new interface from ${f.name}: $it")) }
        return (kept + fresh).distinct()
    }

    /** Hentikan. Output: tawaran "Berhenti Berurutan" bila modul masih dipakai modul lain. */
    suspend fun uninstall(f: DriverFile, files: List<DriverFile>, mods: List<KMod>): ChainOffer? {
        val targets = if (f.type == FileType.KO) listOfNotNull(f.info.moduleName) else f.scriptModules.reversed()
        val liveTargets = targets.filter { t -> mods.any { it.name == t } }
        if (liveTargets.isEmpty()) {
            log.info(t("${f.name}: tidak ada modul aktif untuk dihentikan", "${f.name}: no running module to stop"))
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
            log.failed(ErrStage.KERNEL_MOD, t("$m masih dipakai modul sistem/vendor: ${foreign.joinToString()}. Tidak dihentikan otomatis.", "$m is still used by system/vendor modules: ${foreign.joinToString()}. Not stopped automatically."))
            return null
        }
        log.warn(t("$m masih dipakai oleh: ${mods.first { it.name == m }.usedBy.joinToString()}", "$m is still used by: ${mods.first { it.name == m }.usedBy.joinToString()}"))
        return ChainOffer(t("Modul masih dipakai", "Module still in use"), t("$m dipakai modul lain. Berhenti berurutan: ${order.joinToString(" → ")}?", "$m is used by other modules. Stop in order: ${order.joinToString(" → ")}?"),
            order, unload = true)
    }

    /** rmmod + verifikasi hilang dari /proc/modules. */
    suspend fun unloadOne(m: String): Boolean {
        log.cmd("rmmod $m")
        val r = backend.call("unload", m)
        if (r.ok) {
            log.info(t("✓ $m dihentikan", "✓ $m stopped") + " (${r.first("OK")!!.col(1)})")
            return true
        }
        fail(r, "rmmod $m")
        return false
    }

    /** Jalankan langkah berurutan; berhenti di langkah pertama yang gagal. */
    suspend fun runChain(offer: ChainOffer, files: List<DriverFile>) {
        log.info((if (offer.unload) t("Berhenti Berurutan", "Stop in order") else t("Mulai Berurutan", "Run in order")) + ": ${offer.steps.joinToString(" → ")}")
        offer.steps.forEachIndexed { i, step ->
            log.info(t("langkah ${i + 1}/${offer.steps.size}: $step", "step ${i + 1}/${offer.steps.size}: $step"))
            val ok = if (offer.unload) unloadOne(step) else installStep(step, files)
            if (!ok) {
                log.failed(ErrStage.KERNEL_MOD, t("berhenti di langkah ${i + 1} ($step)", "stopped at step ${i + 1} ($step)"))
                return
            }
        }
        if (!offer.unload) { state.saveChain(offer.steps); repo.persist() }
        log.info(t("berurutan selesai: ${offer.steps.size} langkah terverifikasi", "in-order run finished: ${offer.steps.size} steps verified"))
    }

    private suspend fun installStep(name: String, files: List<DriverFile>): Boolean {
        val f = files.firstOrNull { it.name == name } ?: run {
            log.failed(ErrStage.FILE_IO, t("$name tidak ditemukan saat scan", "$name not found during scan")); return false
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
        if (r.ok) { log.info(t("✓ ${f.name} dihapus", "✓ ${f.name} deleted")); repo.forget(f.name) } else fail(r, "rm ${f.name}")
        return null
    }

    private suspend fun repoActive(f: DriverFile): Boolean {
        val live = repo.modules().map { it.name }.toSet()
        val still = (listOfNotNull(f.info.moduleName) + f.scriptModules).any { it in live }
        if (still) log.failed(ErrStage.KERNEL_MOD, t("${f.name} tidak dihapus karena modulnya masih aktif", "${f.name} not deleted because its module is still running"))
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
        log.failed(stage, err?.col(1)?.ifBlank { null } ?: t("$what gagal", "$what failed"))
        r.all("DMESG").forEach { log.info("dmesg: ${it.col(0)}") }
        return stage
    }
}
