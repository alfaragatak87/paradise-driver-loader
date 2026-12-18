// Mesin app (satu per proses, dibuat di ParadiseApp): cek root, scan, aksi driver, konflik upload, log.
// Sengaja bukan ViewModel supaya state & skrip yang jalan tetap ada walau layar ditutup lalu dibuka lagi.
package id.alfa.paradise.ui

import android.app.Application
import android.net.Uri
import android.content.Context
import android.content.Intent
import id.alfa.paradise.ScriptService
import id.alfa.paradise.KeepService
import id.alfa.paradise.BootReceiver
import android.os.PowerManager
import android.provider.Settings
import id.alfa.paradise.bridge.Bridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import id.alfa.paradise.update.Updater
import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import id.alfa.paradise.driver.Conflict
import id.alfa.paradise.driver.ConflictAction
import id.alfa.paradise.driver.ConflictKind
import id.alfa.paradise.driver.DriverRepo
import id.alfa.paradise.driver.ErrStage
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.Installer
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.StateStore
import id.alfa.paradise.driver.SysInfo
import id.alfa.paradise.driver.Uploader
import id.alfa.paradise.driver.ZipItem
import id.alfa.paradise.driver.ZipPicker
import id.alfa.paradise.log.LogBus
import id.alfa.paradise.root.Backend
import id.alfa.paradise.root.RootDetector
import id.alfa.paradise.root.RootShell
import id.alfa.paradise.root.ScriptRunner
import id.alfa.paradise.ui.parts.DriverFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class Engine(private val app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val log = LogBus(File(app.filesDir, "log.txt"))
    private val backend = Backend(app)
    private val state = StateStore(app.filesDir)
    private val repo = DriverRepo(app, backend, state, log)
    /** Skrip interaktif yang sedang jalan; UI memakai [ScriptRunner.active] untuk kolom input. */
    val runner = ScriptRunner(backend)
    private val installer = Installer(backend, repo, state, log, runner)
    private val uploader = Uploader(app, backend, repo, log)
    private val mutex = Mutex()
    private val prefs = app.getSharedPreferences("ui", Context.MODE_PRIVATE)

    /** Posisi scroll tiap tab, disimpan di sini supaya tetap sama saat app dibuka lagi. */
    val homeList = LazyListState()
    val systemList = LazyListState()

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    init {
        I18n.lang = runCatching { Lang.valueOf(prefs.getString(KEY_LANG, null)!!) }.getOrDefault(Lang.ID)
        _ui.update {
            it.copy(
                showGuide = !prefs.getBoolean(KEY_GUIDE_DONE, false),
                tab = prefs.getInt(KEY_TAB, 0),
                // Info dasar dari Android (tanpa root) supaya kartu status tidak kosong sebelum izin su diberikan.
                sys = SysInfo(
                    device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (${android.os.Build.DEVICE})",
                    android = android.os.Build.VERSION.RELEASE, sdk = android.os.Build.VERSION.SDK_INT.toString(),
                    kernel = System.getProperty("os.version").orEmpty(),
                ),
                appVersion = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull().orEmpty(),
                filter = runCatching { DriverFilter.valueOf(prefs.getString(KEY_FILTER, null)!!) }.getOrDefault(DriverFilter.ALL),
            )
        }
        watchScripts()
        _ui.update { it.copy(keepAlive = prefs.getBoolean(KEY_KEEP, false), batteryFree = batteryFree()) }
        if (_ui.value.keepAlive) runCatching { KeepService.start(app) }
        runCatching { state.load() }.onFailure { log.failed(ErrStage.STATE_SYNC, t("state.json rusak: ${it.message}", "state.json corrupt: ${it.message}")) }
        checkRoot()
    }

    /** Jalankan [block] satu per satu (tanpa tumpang tindih) dengan indikator sibuk. */
    private fun task(block: suspend () -> Unit) = scope.launch {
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
            val manager = rootManagerName()
            _ui.update { it.copy(rootManager = manager) }
            log.failed(ErrStage.ROOT_SU, msg)
            log.info(
                if (manager != null) t("Root terdeteksi: $manager, tapi izin su belum diberikan ke app ini.", "Root detected: $manager, but su has not been granted to this app.")
                else t("HP belum di-root: tidak ada su maupun app manager root.", "The phone is not rooted: no su and no root manager app."),
            )
            return@task
        }
        _ui.update { it.copy(rootManager = null) }
        log.info(msg)
        val sys = RootDetector.parseInfo(backend.call("info"))
        _ui.update { it.copy(sys = sys) }
        log.info("root: ${sys.rootType} ${sys.rootVersion} · kernel ${sys.kernel}")
        refresh()
        checkUpdate(force = true)
        log.info(t("Driver berjalan: ${_ui.value.running}", "Running: ${_ui.value.running}"))
    }

    /**
     * Geser ke bawah untuk refresh. Tidak lewat antrean supaya tetap bisa dipakai
     * walau ada skrip yang sedang menunggu jawaban.
     */
    fun pullRefresh() {
        if (_ui.value.root != RootStatus.GRANTED) { checkRoot(); return }
        if (_ui.value.refreshing) return
        scope.launch {
            _ui.update { it.copy(refreshing = true) }
            try { refresh(verbose = true) } finally { _ui.update { it.copy(refreshing = false) } }
        }
        checkUpdate()
    }

    private var lastUpdateCheck = 0L

    /** Cek rilis terbaru di GitHub (paling sering tiap [UPDATE_EVERY_MS] kecuali [force]). */
    fun checkUpdate(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastUpdateCheck < UPDATE_EVERY_MS) return
        lastUpdateCheck = now
        scope.launch {
            val cur = _ui.value.appVersion
            var u = Updater.check(cur)
            // Jaringan app bisa diblokir ROM (mis. crDroid "restricted networking"): coba lewat curl sebagai root.
            if (u == null && Updater.lastError != null && _ui.value.root == RootStatus.GRANTED) {
                val f = File(app.cacheDir, "release.json")
                if (backend.call("fetch", Updater.API, f.absolutePath, timeoutMs = FETCH_MS).ok) {
                    u = runCatching { Updater.parse(f.readText(), cur) }.getOrNull()
                    Updater.lastError = null
                }
                f.delete()
            }
            _ui.update { it.copy(update = u) }
            when {
                Updater.lastError != null -> log.warn(t("cek pembaruan gagal: ", "update check failed: ") + Updater.lastError)
                u != null -> log.info(t("Versi baru v${u.version} tersedia di GitHub", "New version v${u.version} is available on GitHub"))
                force -> log.info(t("Aplikasi sudah versi terbaru (v${_ui.value.appVersion})", "App is up to date (v${_ui.value.appVersion})"))
            }
        }
    }

    /** Unduh APK rilis terbaru lalu pasang lewat su (app ditutup dan dibuka lagi otomatis). Tanpa root: buka di browser. */
    fun installUpdate() {
        val u = _ui.value.update ?: return
        val url = u.apkUrl ?: return openUrl(u.pageUrl)
        if (_ui.value.root != RootStatus.GRANTED) return openUrl(url)
        if (_ui.value.updatePct != null) return
        scope.launch {
            val dest = File(app.cacheDir, "update.apk")
            log.cmd(t("unduh v${u.version}", "download v${u.version}") + " ($url)")
            _ui.update { it.copy(updatePct = 0) }
            var ok = Updater.download(url, dest) { p -> _ui.update { it.copy(updatePct = p) } }
            if (!ok) ok = backend.call("fetch", url, dest.absolutePath, timeoutMs = FETCH_MS).ok // cadangan lewat root
            _ui.update { it.copy(updatePct = null) }
            if (!ok) { log.failed(ErrStage.FILE_IO, t("unduhan gagal, coba lagi atau buka GitHub", "download failed, try again or open GitHub")); return@launch }
            log.info(t("✓ terunduh, memasang v${u.version}… app akan terbuka lagi", "✓ downloaded, installing v${u.version}… the app will reopen"))
            backend.call("apkinstall", dest.absolutePath).error?.let { log.failed(ErrStage.FILE_IO, it.col(1)) }
        }
    }

    /** Unduh zip modul root dari GitHub lalu pasang lewat manager root (ksud / magisk / apd). */
    fun installModule() {
        if (_ui.value.root != RootStatus.GRANTED || _ui.value.moduleInstall in 0..100 || _ui.value.moduleInstall == -1) return
        scope.launch {
            val url = Updater.moduleUrl(_ui.value.appVersion)
            val zip = File(app.cacheDir, "module.zip")
            log.cmd(t("unduh modul root", "download root module") + " ($url)")
            _ui.update { it.copy(moduleInstall = 0) }
            var ok = Updater.download(url, zip) { p -> _ui.update { it.copy(moduleInstall = p) } }
            if (!ok) ok = backend.call("fetch", url, zip.absolutePath, timeoutMs = FETCH_MS).ok
            if (!ok) {
                _ui.update { it.copy(moduleInstall = null) }
                log.failed(ErrStage.FILE_IO, t("unduh modul gagal", "module download failed")); return@launch
            }
            _ui.update { it.copy(moduleInstall = -1) }
            val r = backend.call("modinstall", zip.absolutePath, timeoutMs = FETCH_MS)
            r.all("OUT").forEach { log.info("│ ${it.col(0)}") }
            if (r.ok) {
                log.success(t("Modul Paradise Driver Root terpasang. Restart HP untuk mengaktifkan.", "Paradise Driver Root module installed. Restart the phone to activate it."))
                _ui.update { it.copy(moduleInstall = 101) }
                refresh()
            } else {
                _ui.update { it.copy(moduleInstall = null) }
                log.failed(ErrStage.FILE_IO, r.error?.col(1) ?: t("pasang modul gagal", "module install failed"))
            }
        }
    }

    fun hideModuleHint() = _ui.update { it.copy(moduleHintHidden = true) }

    /** Restart HP setelah pasang modul (tanpa dialog driver tersembunyi). */
    fun rebootForModule() = rebootPhone()

    /** Zip diunggah: tampilkan isinya (.ko/.sh) untuk dipilih, atau tolak bila tidak ada yang bisa dipasang. */
    private suspend fun openZip(zip: File) {
        val existing = _ui.value.files.filter { it.status != FileStatus.DELETED }.map { it.name }.toSet()
        val c = runCatching { ZipPicker.read(zip, existing) }.getOrElse {
            val locked = it.message.orEmpty().contains("encrypt", ignoreCase = true)
            log.failed(
                ErrStage.FILE_IO,
                if (locked) t("${zip.name} terkunci password, ekstrak dulu dengan app arsip lalu upload isinya", "${zip.name} is password-protected; extract it with an archive app first, then upload its files")
                else t("zip tidak bisa dibaca: ${it.message}", "cannot read zip: ${it.message}"),
            )
            zip.delete(); return
        }
        if (c.items.isEmpty() && !c.isModule) {
            log.failed(ErrStage.FILE_IO, t("${zip.name} tidak berisi .ko / .sh", "${zip.name} contains no .ko / .sh")); zip.delete(); return
        }
        val rc = ZipPicker.recommend(c, _ui.value.sys.kernel)
        val best = rc.items.filter { it.match == true }.joinToString { it.name }
        log.info(t("zip ${zip.name}: ${c.items.size} driver/skrip", "zip ${zip.name}: ${c.items.size} drivers/scripts") + if (c.isModule) t(" · modul root", " · root module") else "")
        if (best.isNotEmpty()) log.info(t("Disarankan untuk kernel ini: $best", "Recommended for this kernel: $best"))
        val bad = rc.items.filter { it.vmatch == id.alfa.paradise.driver.VermagicMatch.MISMATCH }.joinToString { it.name }
        if (bad.isNotEmpty()) log.warn(t("vermagic tidak cocok dengan kernel: $bad", "vermagic does not match the kernel: $bad"))
        _ui.update { it.copy(zipChoice = rc) }
    }

    /** Pasang (simpan) .ko/.sh terpilih dari zip ke /data/local/tmp; berkas yang sudah ada ditimpa. Belum dijalankan. */
    fun installFromZip(items: List<ZipItem>, password: String? = null) = task {
        val c = _ui.value.zipChoice ?: return@task
        val zip = File(c.zipPath)
        val files = runCatching { ZipPicker.extract(zip, items, File(app.cacheDir, "upload"), password) }.getOrElse {
            // Password salah: dialog tetap terbuka supaya bisa dicoba lagi.
            log.failed(ErrStage.FILE_IO, t("${c.zipName}: ", "${c.zipName}: ") + (it.message ?: "gagal ekstrak"))
            return@task
        }
        _ui.update { it.copy(zipChoice = null) }
        zip.delete()
        val ok = files.count { uploader.put(it) }
        refresh()
        log.info(t("$ok dari ${items.size} berkas terpasang dari ${c.zipName}. Tekan Mulai di kartunya.", "$ok of ${items.size} files installed from ${c.zipName}. Tap Run on their cards."))
    }

    /** Pasang zip sebagai modul root (KernelSU/Magisk/APatch). */
    fun installZipAsModule() = task {
        val c = _ui.value.zipChoice ?: return@task
        _ui.update { it.copy(zipChoice = null) }
        log.cmd(t("pasang modul ", "install module ") + c.zipName)
        val r = backend.call("modinstall", c.zipPath, timeoutMs = FETCH_MS)
        r.all("OUT").forEach { log.info("│ ${it.col(0)}") }
        if (r.ok) log.success(t("Modul ${c.zipName} terpasang. Restart HP untuk mengaktifkan.", "Module ${c.zipName} installed. Restart the phone to activate it."))
        else log.failed(ErrStage.FILE_IO, r.error?.col(1) ?: t("pasang modul gagal", "module install failed"))
        refresh()
    }

    fun cancelZip() {
        _ui.value.zipChoice?.let { File(it.zipPath).delete() }
        _ui.update { it.copy(zipChoice = null) }
    }

    /** Jalankan ulang driver yang masih berjalan tersembunyi (setelah konfirmasi; bisa memuat salinan kedua). */
    fun askRerun(name: String) = _ui.update { it.copy(confirmRerun = name) }

    fun rerunConfirmed() {
        val name = _ui.value.confirmRerun ?: return
        _ui.update { it.copy(confirmRerun = null) }
        toggleTask(name)
    }

    fun dismissRerun() = _ui.update { it.copy(confirmRerun = null) }

    fun dismissReboot() = _ui.update { it.copy(confirmReboot = false) }

    /** Restart HP lewat su: satu-satunya cara menghentikan driver yang tersembunyi dari /proc/modules. */
    fun rebootPhone() {
        _ui.update { it.copy(confirmReboot = false) }
        log.warn(t("restart HP…", "restarting phone…"))
        scope.launch { RootShell.run("svc power reboot || reboot", RootShell.CHECK_TIMEOUT_MS) }
    }

    /**
     * Cari app manager root terpasang (paket umum, atau label berisi KernelSU/Magisk/APatch karena manager
     * sering memakai nama paket acak). Output: Intent pembuka, atau null bila tidak ditemukan.
     */
    fun rootManagerIntent(): Intent? {
        val pm = app.packageManager
        val known = listOf("com.rifsxd.ksunext", "me.weishu.kernelsu", "com.topjohnwu.magisk", "me.bmax.apatch")
        known.firstNotNullOfOrNull { pm.getLaunchIntentForPackage(it) }?.let { return it }
        val apps = pm.getInstalledApplications(0)
        val hit = apps.firstOrNull { a ->
            val label = pm.getApplicationLabel(a).toString()
            listOf("KernelSU", "Magisk", "APatch").any { label.contains(it, ignoreCase = true) }
        } ?: return null
        return pm.getLaunchIntentForPackage(hit.packageName)
    }

    /** Nama manager root dari label app-nya (tanpa su). Output: "KernelSU Next", "KernelSU", "Magisk", "APatch", atau null. */
    fun rootManagerName(): String? {
        val pm = app.packageManager
        val pkg = rootManagerIntent()?.component?.packageName ?: return null
        val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault("")
        return listOf("KernelSU Next", "KernelSU", "Magisk", "APatch").firstOrNull { label.contains(it, ignoreCase = true) }
            ?: label.ifBlank { null }
    }

    fun openRootManager() {
        rootManagerIntent()?.let { runCatching { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    fun openUrl(url: String) {
        runCatching { app.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /**
     * Untuk jembatan (BridgeProvider): tunggu cek root selesai, lalu baca ulang status dari kernel.
     * Bila PDL sibuk lebih dari [BRIDGE_WAIT_MS] (mis. skrip menunggu jawaban y/n), dipakai state terakhir.
     */
    suspend fun liveState(): UiState {
        withTimeoutOrNull(BRIDGE_WAIT_MS) {
            while (_ui.value.root == RootStatus.CHECKING) delay(POLL_MS)
            if (_ui.value.root == RootStatus.GRANTED) mutex.withLock { refresh() }
        }
        return _ui.value
    }

    /**
     * Dipanggil KeepService tiap 30 detik: baca ulang status dari kernel bila PDL tidak sedang sibuk.
     * Output: teks ringkas untuk notifikasi.
     */
    suspend fun backgroundSync(): String {
        if (_ui.value.root == RootStatus.GRANTED && mutex.tryLock()) {
            try { refresh() } finally { mutex.unlock() }
        }
        val s = _ui.value
        return t("${s.activeDrivers} driver berjalan: ${s.running}", "${s.activeDrivers} drivers running: ${s.running}")
    }

    /** Sakelar "Tetap aktif di latar": simpan pilihan lalu nyalakan/matikan KeepService. */
    fun setKeepAlive(on: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP, on).apply()
        _ui.update { it.copy(keepAlive = on) }
        if (on) KeepService.start(app) else KeepService.stop(app)
        log.info(if (on) t("Tetap aktif di latar: NYALA", "Keep running in background: ON") else t("Tetap aktif di latar: MATI", "Keep running in background: OFF"))
    }

    private fun batteryFree(): Boolean =
        app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName)

    /**
     * Intent dialog sistem "Izinkan app selalu berjalan di latar?" (pengecualian optimasi baterai).
     * Dibuka dari Activity (bukan Application) supaya sesudah dijawab pengguna kembali ke PDL.
     */
    fun batteryIntent(): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${app.packageName}"))

    fun sync() = task {
        _ui.update { it.copy(batteryFree = batteryFree()) }
        if (_ui.value.root == RootStatus.GRANTED) refresh(verbose = true)
    }

    private suspend fun refresh(verbose: Boolean = false) {
        val mods = repo.modules()
        val files = repo.scan(_ui.value.showAll, _ui.value.sys.kernel, mods, _ui.value.sys.bootAt, repo.nodes())
        _ui.update { it.copy(modules = mods, files = files) }
        Bridge.onRefresh(app, files)
        syncModule(files)
        if (verbose) log.info(t("sync: ${files.size} berkas, ${files.count { it.running }} driver aktif, ${mods.size} modul kernel", "sync: ${files.size} files, ${files.count { it.running }} drivers running, ${mods.size} kernel modules"))
    }

    /** Tulis status ke deskripsi modul KernelSU pendamping (bila ada) dan baca versinya. */
    private suspend fun syncModule(files: List<id.alfa.paradise.driver.DriverFile>) {
        val ver = _ui.value.appVersion
        val desc = t(
            "APK v$ver · ${files.count { it.running }} driver aktif · ${files.size} berkas · berjalan: ${_ui.value.running}",
            "APK v$ver · ${files.count { it.running }} drivers running · ${files.size} files · running: ${_ui.value.running}",
        )
        val rec = backend.call("modsync", desc).first("KSUMOD") ?: return
        val installed = rec.col(0).takeIf { it.isNotBlank() && it != "none" }
        _ui.update { it.copy(ksuModule = installed, ksuModuleOn = rec.col(2) == "1") }
    }

    fun setFilter(f: DriverFilter) { prefs.edit().putString(KEY_FILTER, f.name).apply(); _ui.update { it.copy(filter = f) } }
    /** Ganti bahasa: disimpan, lalu scan ulang supaya teks hasil inspect ikut berganti. */
    fun setLang(l: Lang) {
        if (I18n.lang == l) return
        I18n.lang = l
        prefs.edit().putString(KEY_LANG, l.name).apply()
        repo.clearCache()
        sync()
    }

    fun setTab(t: Int) { prefs.edit().putInt(KEY_TAB, t).apply(); _ui.update { it.copy(tab = t) } }
    fun setModuleQuery(q: String) = _ui.update { it.copy(moduleQuery = q) }

    fun setShowAll(v: Boolean) { _ui.update { it.copy(showAll = v) }; sync() }

    /** Tombol utama kartu: Mulai bila belum jalan, Hentikan bila aktif. Berkas tidak pernah dihapus di sini. */
    fun toggle(name: String) {
        if (file(name)?.hidden == true) { _ui.update { it.copy(confirmReboot = true) }; return }
        toggleTask(name)
    }

    private fun toggleTask(name: String) = fileTask(name) {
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
        if (_ui.value.root != RootStatus.GRANTED) { log.failed(ErrStage.ROOT_SU, t("upload butuh izin root", "upload needs root permission")); return@task }
        val cache = uploader.copyToCache(uri) ?: return@task
        if (cache.name.endsWith(".zip", ignoreCase = true)) { openZip(cache); return@task }
        if (!cache.name.endsWith(".ko") && !cache.name.endsWith(".sh")) {
            log.failed(ErrStage.FILE_IO, t("${cache.name} bukan driver: pilih berkas .ko, .sh, atau .zip", "${cache.name} is not a driver: choose a .ko, .sh or .zip file"))
            cache.delete(); return@task
        }
        log.info("upload: ${cache.name} (${cache.length()} byte)")
        refresh()
        val conflict = uploader.detect(cache, _ui.value.files, _ui.value.modules)
        if (conflict != null) {
            val why = if (conflict.kind == ConflictKind.NAME_EXISTS) t("nama ${conflict.newName} sudah ada", "name ${conflict.newName} already exists")
            else t("modul '${conflict.activeModule}' sudah aktif", "module '${conflict.activeModule}' is already running")
            log.failed(ErrStage.COLLISION, t("$why, pilih tindakan di banner", "$why, choose an action in the banner"))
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
            log.info(t("${cache.name} terpasang, belum jalan. Tekan Mulai di kartunya.", "${cache.name} installed, not running yet. Tap Run on its card."))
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
            ConflictAction.CANCEL -> { uploader.discard(c); log.info(t("pasang ${c.newName} dibatalkan", "install of ${c.newName} cancelled")) }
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
            log.failed(ErrStage.COLLISION, t("$m masih dipakai ${users.joinToString()}, hentikan dulu secara berurutan", "$m is still used by ${users.joinToString()}, stop them in order first"))
            return false
        }
        return installer.unloadOne(m)
    }

    private suspend fun deleteOld(c: Conflict, cache: File) {
        if (!releaseOld(c)) { uploader.discard(c); return }
        val old = c.oldFile?.let(::file)
        if (old != null) installer.delete(old, _ui.value.files, _ui.value.modules)
        refresh()
        if (uploader.put(cache)) log.info(t("${c.newName} terpasang, belum jalan. Tekan Mulai di kartunya.", "${c.newName} installed, not running yet. Tap Run on its card."))
    }

    /** Kirim jawaban ke skrip yang sedang jalan (tidak lewat antrean, karena skrip itu sendiri sedang memegang antrean). */
    fun sendInput(text: String) = scope.launch {
        log.cmd("> " + text.ifEmpty { "(Enter)" })
        log.partial("")
        if (!runner.send(text)) log.warn(t("skrip sudah selesai, jawaban tidak terkirim", "script already finished, answer not sent"))
    }

    fun stopScript() = scope.launch {
        log.warn(t("menghentikan skrip…", "stopping script…"))
        runner.stop()
    }

    /**
     * Selama ada skrip yang jalan, nyalakan foreground service (notifikasi) supaya proses app
     * tidak dimatikan sistem walau app di-swipe dari Recent; skrip & terminal tetap ada saat dibuka lagi.
     */
    private fun watchScripts() = scope.launch {
        runner.active.collect { name ->
            val intent = Intent(app, ScriptService::class.java)
            if (name != null) app.startForegroundService(intent.putExtra(ScriptService.EXTRA_NAME, name))
            else app.stopService(intent)
        }
    }

    /** Panduan 3 langkah di Beranda: tampil sampai pengguna menutupnya sekali. */
    fun dismissGuide() {
        prefs.edit().putBoolean(KEY_GUIDE_DONE, true).apply()
        _ui.update { it.copy(showGuide = false) }
    }

    private fun file(name: String) = _ui.value.files.firstOrNull { it.name == name }

    companion object {
        private const val KEY_GUIDE_DONE = "guide_done"
        private const val KEY_TAB = "tab"
        private const val KEY_FILTER = "filter"
        private const val KEY_LANG = "lang"
        private const val KEY_KEEP = BootReceiver.KEY_KEEP
        private const val UPDATE_EVERY_MS = 10 * 60 * 1000L
        private const val FETCH_MS = 6 * 60 * 1000L
        private const val BRIDGE_WAIT_MS = 8_000L
        private const val POLL_MS = 100L
    }
}
