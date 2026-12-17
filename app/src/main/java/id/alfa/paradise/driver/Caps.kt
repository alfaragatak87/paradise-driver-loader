// Kemampuan driver/skrip hasil analisis pdr.sh (kode CAPS/SHCAPS) -> teks mudah dipahami + tingkat risiko.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t

enum class Risk { LOW, MEDIUM, HIGH }

enum class Capability(val code: String, private val id: String, private val en: String, val risk: Risk) {
    MEM("mem", "Membaca/menulis memori aplikasi lain", "Reads/writes other apps' memory", Risk.HIGH),
    HWBP("hwbp", "Hardware breakpoint (memantau alamat memori)", "Hardware breakpoints (watches memory addresses)", Risk.HIGH),
    HOOK("hook", "Menyadap fungsi kernel (hook/kprobe)", "Hooks kernel functions (hook/kprobe)", Risk.HIGH),
    HIDE("hide", "Menyembunyikan file, proses, atau dirinya", "Hides files, processes or itself", Risk.HIGH),
    CFI("cfi", "Mematikan proteksi CFI kernel", "Disables kernel CFI protection", Risk.HIGH),
    DESTROY("destroy", "Bisa menghapus data (rm -rf / dd)", "Can delete data (rm -rf / dd)", Risk.HIGH),
    KSYM("ksym", "Mencari simbol kernel yang tidak diekspor", "Looks up non-exported kernel symbols", Risk.MEDIUM),
    INPUT("input", "Membaca/menyuntik input sentuh", "Reads/injects touch input", Risk.MEDIUM),
    NET("net", "Menyaring lalu lintas jaringan", "Filters network traffic", Risk.MEDIUM),
    LOADKO("loadko", "Memuat modul kernel (.ko)", "Loads kernel modules (.ko)", Risk.MEDIUM),
    APPS("apps", "Mengelola aplikasi (pm/am)", "Manages apps (pm/am)", Risk.MEDIUM),
    FW("fw", "Mengatur firewall (iptables)", "Changes the firewall (iptables)", Risk.MEDIUM),
    NETDL("netdl", "Mengunduh dari internet", "Downloads from the internet", Risk.MEDIUM),
    IOCTL("ioctl", "Antarmuka khusus untuk aplikasi (ioctl/dev)", "Custom interface for apps (ioctl/dev)", Risk.LOW),
    CPU("cpu", "Mengatur CPU", "Tunes the CPU", Risk.LOW),
    GPU("gpu", "Mengatur/memantau GPU", "Tunes/monitors the GPU", Risk.LOW),
    THERMAL("thermal", "Mengatur suhu (thermal)", "Tunes thermal", Risk.LOW),
    SYSFS("sysfs", "Mengubah setelan kernel (sysfs/proc)", "Changes kernel settings (sysfs/proc)", Risk.LOW),
    PROP("prop", "Mengubah properti sistem (setprop)", "Changes system properties (setprop)", Risk.LOW),
    ;

    val label: String get() = t(id, en)

    companion object {
        /** Input: kode dipisah spasi dari pdr.sh. Output: kemampuan dikenal, risiko tertinggi dulu. */
        fun parse(codes: String): List<Capability> {
            val set = codes.split(' ').filter { it.isNotBlank() }.toSet()
            return entries.filter { it.code in set }.sortedByDescending { it.risk }
        }
    }
}

/** Risiko tertinggi dari daftar kemampuan (null bila tidak ada). */
fun List<Capability>.maxRisk(): Risk? = maxOfOrNull { it.risk }

fun Risk.label(): String = when (this) {
    Risk.HIGH -> t("Risiko tinggi", "High risk")
    Risk.MEDIUM -> t("Risiko sedang", "Medium risk")
    Risk.LOW -> t("Risiko rendah", "Low risk")
}
