// Keadaan layar (dibaca Compose): status root, info sistem, daftar berkas/modul, antrean, filter, tab.
package id.alfa.paradise.ui

import id.alfa.paradise.driver.ChainOffer
import id.alfa.paradise.driver.Conflict
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.KMod
import id.alfa.paradise.driver.ZipChoice
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.SysInfo
import id.alfa.paradise.driver.runningLabel
import id.alfa.paradise.ui.parts.DriverFilter
import id.alfa.paradise.update.UpdateInfo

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
    /** Tab bawah yang terbuka (0 = Beranda, 1 = Sistem); diingat supaya tampilan sama saat app dibuka lagi. */
    val tab: Int = 0,
    /** Sedang refresh karena layar digeser ke bawah. */
    val refreshing: Boolean = false,
    /** Versi app ini (versionName). */
    val appVersion: String = "",
    /** Modul KernelSU pendamping: versi (mis. "v1.1") atau null bila belum terpasang; [ksuModuleOn] = aktif. */
    val ksuModule: String? = null,
    val ksuModuleOn: Boolean = false,
    /** Rilis lebih baru di GitHub (null = sudah terbaru / belum dicek) dan progres unduhnya (null = tidak mengunduh). */
    val update: UpdateInfo? = null,
    val updatePct: Int? = null,
    /** Tampilkan konfirmasi restart HP (untuk menghentikan driver tersembunyi). */
    val confirmReboot: Boolean = false,
    /** Pemasangan modul root: null = belum, -1 = sedang memasang, 0..100 = mengunduh, 101 = selesai (perlu restart). */
    val moduleInstall: Int? = null,
    /** Pengguna menutup saran pasang modul. */
    val moduleHintHidden: Boolean = false,
    /** Nama manager root yang terpasang (dideteksi tanpa su), mis. "KernelSU Next"; null = tidak ditemukan. */
    val rootManager: String? = null,
    /** Isi zip yang sedang ditanyakan ke pengguna (dialog pilih .ko/.sh). */
    val zipChoice: ZipChoice? = null,
    /** Nama berkas tersembunyi yang menunggu konfirmasi "jalankan ulang". */
    val confirmRerun: String? = null,
    /** Sakelar "Tetap aktif di latar" (KeepService) menyala. */
    val keepAlive: Boolean = false,
    /** App dikecualikan dari optimasi baterai (tidak dibatasi saat di latar). */
    val batteryFree: Boolean = false,
) {
    val activeDrivers: Int get() = files.count { it.running }

    /** Teks status modul paradise untuk header & tab Sistem. */
    /** Daftar driver yang sedang berjalan (terlihat atau tersembunyi). */
    val running: String get() = runningLabel(files)
    val runningOn: Boolean get() = files.any { it.running }
}
