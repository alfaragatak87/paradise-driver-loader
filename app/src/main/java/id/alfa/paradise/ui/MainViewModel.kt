// ViewModel utama: menyatukan cek root, scan, aksi driver, konflik upload, dan log untuk kedua tab.
package id.alfa.paradise.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.alfa.paradise.driver.ChainOffer
import id.alfa.paradise.driver.Conflict
import id.alfa.paradise.driver.ConflictAction
import id.alfa.paradise.driver.ConflictKind
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.DriverRepo
import id.alfa.paradise.driver.ErrStage
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.Installer
import id.alfa.paradise.driver.KMod
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.StateStore
import id.alfa.paradise.driver.SysInfo
import id.alfa.paradise.driver.Uploader
import id.alfa.paradise.log.LogBus
import id.alfa.paradise.root.Backend
import id.alfa.paradise.root.RootDetector
import id.alfa.paradise.root.ScriptRunner
import id.alfa.paradise.ui.parts.DriverFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class UiState(
    val root: RootStatus = RootStatus.CHECKING,
    val sys: SysInfo = SysInfo(),
    val modules: List<KMod> = emptyList(),
    val files: List<DriverFile> = emptyList(),
    val showAll: Boolean = false,
    val busy: Boolean = false,
    val conflict: Conflict? = null,
    val chain: ChainOffer? = null,
    val sheet: String? = null,
    val showGuide: Boolean = false,
    /** Berkas yang sedang diproses (hanya kartunya yang menampilkan loading). */
    val working: String? = null,
    /** Berkas yang menunggu giliran (tombolnya sudah ditekan saat proses lain berjalan). */
    val queued: Set<String> = emptySet(),
    /** Filter daftar driver dan kata cari modul: disimpan di sini supaya tidak hilang saat pindah tab. */
    val filter: DriverFilter = DriverFilter.ALL,
    val moduleQuery: String = "",
) {
    val activeDrivers: Int get() = files.count { it.active }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val log = LogBus()
    private val backend = Backend(app)
    private val state = StateStore(app.filesDir)
    private val repo = DriverRepo(app, backend, state, log)
    /** Skrip interaktif yang sedang jalan; UI memakai [ScriptRunner.active] untuk kolom input. */
    val runner = ScriptRunner(backend)
    private val installer = Installer(backend, repo, state, log, runner)
    private val uploader = Uploader(app, backend, repo, log)
    private val mutex = Mutex()
    private val prefs = app.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    init {
        _ui.update { it.copy(showGuide = !prefs.getBoolean(KEY_GUIDE_DONE, false)) }
        runCatching { state.load() }.onFailure { log.failed(ErrStage.STATE_SYNC, "state.json rusak: ${it.message}") }
        checkRoot()
    }

    /** Jalankan [block] satu per satu (tanpa tumpang tindih) dengan indikator sibuk. */
    private fun task(block: suspend () -> Unit) = viewModelScope.launch {
        mutex.withLock {
            _ui.update { it.copy(busy = true) }
            try { block() } finally { _ui.update { it.copy(busy = false) } }
        }
    }

    /** Seperti [task], tapi menandai kartu [name] sebagai antre lalu sedang diproses. */
    private fun fileTask(name: String, block: suspend () -> Unit) {
        if (name == _ui.value.working || name in _ui.value.queued) return
        _ui.update { it.copy(queued = it.queued + name) }
        task {
            _ui.update { it.copy(queued = it.queued - name, working = name) }
            try { block() } finally { _ui.update { it.copy(working = null) } }
        }
    }

    fun checkRoot() = task {
        _ui.update { it.copy(root = RootStatus.CHECKING) }
        val (status, msg) = RootDetector.checkSu()
        _ui.update { it.copy(root = status) }
        if (status != RootStatus.GRANTED) {
            log.failed(ErrStage.ROOT_SU, msg)
            return@task
        }
        log.info(msg)
        val sys = RootDetector.parseInfo(backend.call("info"))
        _ui.update { it.copy(sys = sys) }
        log.info("root: ${sys.rootType} ${sys.rootVersion} · kernel ${sys.kernel}")
        if (!sys.paradise) log.info("Paradise Kernel tidak terdeteksi (kernel GKI stok)")
        refresh()
    }

    fun sync() = task { if (_ui.value.root == RootStatus.GRANTED) refresh(verbose = true) }

    private suspend fun refresh(verbose: Boolean = false) {
        val mods = repo.modules()
        val files = repo.scan(_ui.value.showAll, _ui.value.sys.kernel, mods)
        _ui.update { it.copy(modules = mods, files = files) }
        if (verbose) log.info("sync: ${files.size} berkas, ${files.count { it.active }} driver aktif, ${mods.size} modul kernel")
    }

    fun setFilter(f: DriverFilter) = _ui.update { it.copy(filter = f) }
    fun setModuleQuery(q: String) = _ui.update { it.copy(moduleQuery = q) }

    fun setShowAll(v: Boolean) { _ui.update { it.copy(showAll = v) }; sync() }

    /** Tombol utama kartu: Mulai bila belum jalan, Hentikan bila aktif. Berkas tidak pernah dihapus di sini. */
    fun toggle(name: String) = fileTask(name) {
        val f = file(name) ?: return@fileTask
        val s = _ui.value
        val offer = if (f.active) installer.uninstall(f, s.files, s.modules) else installer.install(f, s.files, s.modules)
        _ui.update { it.copy(chain = offer) }
        refresh()
    }

    fun delete(name: String) = fileTask(name) {
        val f = file(name) ?: return@fileTask
        val offer = installer.delete(f, _ui.value.files, _ui.value.modules)
        _ui.update { it.copy(chain = offer, sheet = if (offer == null) null else it.sheet) }
        refresh()
    }

    fun forget(name: String) = task { repo.forget(name); _ui.update { it.copy(sheet = null) }; refresh() }

    fun acceptChain() = task {
        val offer = _ui.value.chain ?: return@task
        _ui.update { it.copy(chain = null) }
        installer.runChain(offer, _ui.value.files)
        refresh()
    }

    fun dismissChain() = _ui.update { it.copy(chain = null) }

    /** Buka detail; berkas dianggap "sudah dilihat" sehingga BARU/DIGANTI menjadi TIDAK BERUBAH. */
    fun openSheet(name: String?) {
        _ui.update { it.copy(sheet = name) }
        val f = name?.let(::file) ?: return
        if (f.status == FileStatus.NEW || f.status == FileStatus.CHANGED) task { repo.remember(f); refresh() }
    }

    fun upload(uri: Uri) = task {
        if (_ui.value.root != RootStatus.GRANTED) { log.failed(ErrStage.ROOT_SU, "upload butuh izin root"); return@task }
        val cache = uploader.copyToCache(uri) ?: return@task
        log.info("upload: ${cache.name} (${cache.length()} byte)")
        refresh()
        val conflict = uploader.detect(cache, _ui.value.files, _ui.value.modules)
        if (conflict != null) {
            val why = if (conflict.kind == ConflictKind.NAME_EXISTS) "nama ${conflict.newName} sudah ada"
            else "modul '${conflict.activeModule}' sudah aktif"
            log.failed(ErrStage.COLLISION, "$why, pilih tindakan di banner")
            _ui.update { it.copy(conflict = conflict) }
            return@task
        }
        putFile(cache, start = false)
    }

    /**
     * Pasang = simpan berkas ke /data/local/tmp (belum jalan).
     * [start] true hanya untuk "Ganti/Timpa" driver yang tadinya aktif, supaya kembali jalan seperti semula.
     */
    private suspend fun putFile(cache: File, start: Boolean) {
        if (!uploader.put(cache)) return
        refresh()
        if (!start) {
            log.info("${cache.name} terpasang, belum jalan. Tekan Mulai di kartunya.")
            return
        }
        val f = file(cache.name) ?: return
        val offer = installer.install(f, _ui.value.files, _ui.value.modules)
        _ui.update { it.copy(chain = offer) }
        refresh()
    }

    /** Tombol banner konflik: Ganti/Timpa, Hapus File Lama, Batal Pasang. */
    fun resolve(action: ConflictAction) = task {
        val c = _ui.value.conflict ?: return@task
        _ui.update { it.copy(conflict = null) }
        val cache = File(c.cachePath)
        when (action) {
            ConflictAction.CANCEL -> { uploader.discard(c); log.info("pasang ${c.newName} dibatalkan") }
            ConflictAction.REPLACE -> if (releaseOld(c)) putFile(cache, start = c.activeModule != null) else uploader.discard(c)
            ConflictAction.DELETE_OLD -> deleteOld(c, cache)
        }
        refresh()
    }

    /** Hentikan modul lama yang bentrok. Output: false bila gagal (upload dibatalkan). */
    private suspend fun releaseOld(c: Conflict): Boolean {
        val m = c.activeModule ?: return true
        val users = _ui.value.modules.firstOrNull { it.name == m }?.usedBy.orEmpty()
        if (users.isNotEmpty()) {
            log.failed(ErrStage.COLLISION, "$m masih dipakai ${users.joinToString()}, hentikan dulu secara berurutan")
            return false
        }
        return installer.unloadOne(m)
    }

    private suspend fun deleteOld(c: Conflict, cache: File) {
        if (!releaseOld(c)) { uploader.discard(c); return }
        val old = c.oldFile?.let(::file)
        if (old != null) installer.delete(old, _ui.value.files, _ui.value.modules)
        refresh()
        if (uploader.put(cache)) log.info("${c.newName} terpasang, belum jalan. Tekan Mulai di kartunya.")
    }

    /** Kirim jawaban ke skrip yang sedang jalan (tidak lewat antrean, karena skrip itu sendiri sedang memegang antrean). */
    fun sendInput(text: String) = viewModelScope.launch {
        log.cmd("> " + text.ifEmpty { "(Enter)" })
        log.partial("")
        if (!runner.send(text)) log.warn("skrip sudah selesai, jawaban tidak terkirim")
    }

    fun stopScript() = viewModelScope.launch {
        log.warn("menghentikan skrip…")
        runner.stop()
    }

    /** App benar-benar ditutup: hentikan skrip interaktif supaya tidak menggantung menunggu jawaban. */
    override fun onCleared() {
        if (runner.active.value != null) kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runner.stop() }
        super.onCleared()
    }

    /** Panduan 3 langkah di Beranda: tampil sampai pengguna menutupnya sekali. */
    fun dismissGuide() {
        prefs.edit().putBoolean(KEY_GUIDE_DONE, true).apply()
        _ui.update { it.copy(showGuide = false) }
    }

    private fun file(name: String) = _ui.value.files.firstOrNull { it.name == name }

    companion object {
        private const val KEY_GUIDE_DONE = "guide_done"
    }
}
