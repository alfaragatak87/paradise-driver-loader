// Model data bersama: status root, info sistem, modul kernel, berkas driver, konflik, dan lokasi error.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t

enum class RootStatus(private val id: String, private val en: String) {
    CHECKING("Memeriksa root…", "Checking root…"),
    GRANTED("Root Aktif", "Root Active"),
    DENIED("Root Ditolak", "Root Denied"),
    NO_ROOT("Tidak Ada Root", "No Root"),
    ;

    val label: String get() = t(id, en)
}

/** Lokasi/tahap error sesuai spesifikasi. */
enum class ErrStage { ROOT_SU, FILE_IO, COLLISION, KERNEL_COMPAT, KERNEL_MOD, SCRIPT_EXEC, STATE_SYNC }

enum class FileStatus(private val id: String, private val en: String) {
    NEW("BARU", "NEW"),
    CHANGED("DIGANTI", "CHANGED"),
    SAME("TIDAK BERUBAH", "UNCHANGED"),
    DELETED("DIHAPUS", "DELETED"),
    ;

    val label: String get() = t(id, en)
}

enum class FileType { KO, SH, OTHER;
    companion object {
        fun of(name: String) = when {
            name.endsWith(".ko") -> KO
            name.endsWith(".sh") -> SH
            else -> OTHER
        }
    }
}

/** Hasil pencocokan vermagic modul dengan kernel yang berjalan. */
enum class VermagicMatch(private val id: String, private val en: String) {
    EXACT("Cocok persis", "Exact match"),
    COMPATIBLE("Versi beda, flag sama (MODVERSIONS: ditentukan CRC simbol)", "Different version, same flags (MODVERSIONS: symbol CRCs decide)"),
    MISMATCH("TIDAK COCOK", "MISMATCH"),
    UNKNOWN("Tidak ada vermagic", "No vermagic"),
    ;

    val label: String get() = t(id, en)
}

data class SysInfo(
    val rootType: String = "-",
    val rootVersion: String = "",
    val kernel: String = "-",
    val procVersion: String = "-",
    val android: String = "-",
    val sdk: String = "-",
    val device: String = "-",
    val rom: String = "-",
    val selinux: String = "-",
    /** Status modul paradise: "visible" (ada di /proc/modules), "hidden" (hanya di log kernel), "none". */
    val paradise: String = "none",
    /** Perkiraan waktu boot (detik epoch) = waktu baca info - uptime. 0 = tidak diketahui. */
    val bootAt: Long = 0,
)

/**
 * Status modul paradise untuk header & tab Sistem. Sumber: /proc/modules, log kernel,
 * atau catatan app bahwa skrip yang menanam modul itu sukses dijalankan sejak boot terakhir.
 */
fun paradiseLabel(sys: SysInfo, files: List<DriverFile>): String = when (paradiseState(sys, files)) {
    ParadiseState.VISIBLE -> t("aktif terpasang", "actively installed")
    ParadiseState.HIDDEN -> t("aktif terpasang (tersembunyi dari /proc/modules)", "actively installed (hidden from /proc/modules)")
    ParadiseState.MAYBE -> t(
        "mungkin aktif (dijalankan sebelum app mencatat waktu; restart HP untuk memastikan)",
        "possibly active (run before the app recorded times; restart the phone to be sure)",
    )
    ParadiseState.NONE -> t("belum terpasang", "not installed")
}

enum class ParadiseState { VISIBLE, HIDDEN, MAYBE, NONE }

fun paradiseState(sys: SysInfo, files: List<DriverFile>): ParadiseState {
    val loaders = files.filter { it.info.embeddedModule == PARADISE_MODULE }
    return when {
        sys.paradise == "visible" -> ParadiseState.VISIBLE
        sys.paradise == "hidden" -> ParadiseState.HIDDEN
        loaders.any { sys.bootAt > 0 && it.lastRun > sys.bootAt } -> ParadiseState.HIDDEN
        loaders.any { it.lastRun == -1L } -> ParadiseState.MAYBE
        else -> ParadiseState.NONE
    }
}

const val PARADISE_MODULE = "paradise"

data class KMod(val name: String, val size: Long, val refcnt: Int, val usedBy: List<String>, val state: String)

data class DriverInfo(
    val moduleName: String? = null,
    val description: String = "",
    val author: String = "",
    val depends: List<String> = emptyList(),
    val vermagic: String = "",
    val license: String = "",
    val exports: List<String> = emptyList(),
    val targets: List<String> = emptyList(),
    val embedsKo: Boolean = false,
    val lines: Int = 0,
    val pkgHints: List<String> = emptyList(),
    /** Modul .ko yang tertanam (base64) di dalam skrip .sh, bila ada. */
    val embeddedModule: String? = null,
    val embeddedVermagic: String = "",
    val purpose: String = "",
    val vermagicMatch: VermagicMatch = VermagicMatch.UNKNOWN,
)

data class DriverFile(
    val name: String,
    val type: FileType,
    val size: Long,
    val mtime: Long,
    val uid: Int,
    val sha256: String,
    val status: FileStatus,
    val origin: String,
    val owner: String,
    val info: DriverInfo,
    val active: Boolean,
    val scriptModules: List<String> = emptyList(),
    /** Skrip sudah sukses dijalankan untuk isi berkas ini (detik epoch, -1 = sukses tapi jam tidak tercatat, 0 = belum). */
    val lastRun: Long = 0,
    /** Modul tertanam skrip ini berjalan tapi tersembunyi dari /proc/modules (tidak bisa dihentikan, hanya restart HP). */
    val hidden: Boolean = false,
) {
    /** Dihitung sebagai driver yang berjalan (terlihat atau tersembunyi). */
    val running: Boolean get() = active || hidden

    val summary: String
        get() = listOf(info.purpose, info.description.ifBlank { null }, origin)
            .filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
}

enum class ConflictKind { NAME_EXISTS, MODULE_ACTIVE }

/** Konflik saat upload: berkas baru [newName] (sudah disalin ke [cachePath]). */
data class Conflict(
    val kind: ConflictKind,
    val newName: String,
    val cachePath: String,
    val oldFile: String?,
    val activeModule: String?,
)

/** Tawaran pasang/lepas berurutan yang menunggu persetujuan pengguna. */
data class ChainOffer(val title: String, val message: String, val steps: List<String>, val unload: Boolean)
