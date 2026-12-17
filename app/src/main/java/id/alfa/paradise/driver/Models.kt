// Model data bersama: status root, info sistem, modul kernel, berkas driver, konflik, dan lokasi error.
package id.alfa.paradise.driver

enum class RootStatus(val label: String) {
    CHECKING("Memeriksa root…"),
    GRANTED("Root Aktif"),
    DENIED("Root Ditolak"),
    NO_ROOT("Tidak Ada Root"),
}

/** Lokasi/tahap error sesuai spesifikasi. */
enum class ErrStage { ROOT_SU, FILE_IO, COLLISION, KERNEL_COMPAT, KERNEL_MOD, SCRIPT_EXEC, STATE_SYNC }

enum class FileStatus(val label: String) {
    NEW("BARU"),
    CHANGED("DIGANTI"),
    SAME("TIDAK BERUBAH"),
    DELETED("DIHAPUS"),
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
enum class VermagicMatch(val label: String) {
    EXACT("Cocok persis"),
    COMPATIBLE("Versi beda, flag sama (MODVERSIONS: ditentukan CRC simbol)"),
    MISMATCH("TIDAK COCOK"),
    UNKNOWN("Tidak ada vermagic"),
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
fun paradiseLabel(sys: SysInfo, files: List<DriverFile>): String {
    val loaders = files.filter { it.info.embeddedModule == PARADISE_MODULE }
    return when {
        sys.paradise == "visible" -> "aktif terpasang"
        sys.paradise == "hidden" -> "aktif terpasang (tersembunyi dari /proc/modules)"
        loaders.any { sys.bootAt > 0 && it.lastRun > sys.bootAt } -> "aktif terpasang (tersembunyi dari /proc/modules)"
        loaders.any { it.lastRun == -1L } -> "mungkin aktif (dijalankan sebelum app mencatat waktu; restart HP untuk memastikan)"
        else -> "belum terpasang"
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
) {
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
