// Auto-inspector: mengurai hasil `pdr.sh inspect`, menebak kegunaan, mencocokkan vermagic, dan menentukan asal berkas.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t
import android.content.pm.PackageManager
import id.alfa.paradise.root.BackendResult

object Inspector {
    private val PURPOSE_RULES = listOf(
        listOf("kgsl", "gpu", "adreno") to "GPU",
        listOf("cpufreq", "sched", "/cpu", "cpu_") to "CPU",
        listOf("thermal") to "Thermal",
        listOf("input", "touch", "_ts", "tp_", "focaltech", "goodix") to "Touch",
        listOf("zram", "/vm/", "lmk", "swappiness") to t("Memori", "Memory"),
        listOf("wlan", "wifi") to "Wi-Fi",
        listOf("audio", "snd", "sound") to "Audio",
        listOf("camera", "cam_") to t("Kamera", "Camera"),
        listOf("block/", "iosched", "scheduler") to "I/O",
    )

    /** Input: hasil inspect + uname -r. Output: [DriverInfo] lengkap dengan tebakan kegunaan. */
    fun parse(name: String, r: BackendResult, kernel: String): DriverInfo =
        parseBase(name, r, kernel).copy(caps = Capability.parse(r.first("CAPS")?.col(0).orEmpty() + " " + r.first("SHCAPS")?.col(0).orEmpty()))

    private fun parseBase(name: String, r: BackendResult, kernel: String): DriverInfo {
        val hints = r.first("PKGHINT")?.col(0).orEmpty().split(' ').filter { it.isNotBlank() }
        r.first("KO")?.let { ko ->
            val info = DriverInfo(
                moduleName = ko.col(0).ifBlank { null },
                description = ko.col(1),
                author = ko.col(2),
                depends = ko.col(3).split(',', ' ').map { it.trim().replace('-', '_') }.filter { it.isNotBlank() },
                vermagic = ko.col(4),
                license = ko.col(5),
                exports = r.first("EXPORTS")?.col(0).orEmpty().split(' ').filter { it.isNotBlank() },
                pkgHints = hints,
            )
            val haystack = "$name ${info.description} ${info.moduleName}".lowercase()
            return info.copy(
                purpose = guess(haystack) ?: t("Modul kernel", "Kernel module"),
                vermagicMatch = matchVermagic(info.vermagic, kernel),
            )
        }
        r.first("SH")?.let { sh ->
            val targets = sh.col(2).split(' ').filter { it.isNotBlank() }
            val embeds = sh.col(3) == "1"
            val haystack = (targets.joinToString(" ") + " $name").lowercase()
            val emb = r.first("EMBED")
            val embName = emb?.col(0)?.ifBlank { null }
            val purpose = guess(haystack) ?: when {
                embName != null -> t("Pemuat modul $embName", "Module loader: $embName")
                embeds -> t("Pemuat modul (.ko)", "Module loader (.ko)")
                else -> t("Skrip umum", "General script")
            }
            return DriverInfo(
                description = sh.col(0).ifBlank { emb?.col(2).orEmpty() }, author = sh.col(1), targets = targets,
                embedsKo = embeds || embName != null, lines = sh.col(4).trim().toIntOrNull() ?: 0,
                pkgHints = hints, purpose = purpose,
                embeddedModule = embName, embeddedVermagic = emb?.col(1).orEmpty(),
                vermagicMatch = if (emb != null) matchVermagic(emb.col(1), kernel) else VermagicMatch.UNKNOWN,
            )
        }
        return DriverInfo(pkgHints = hints, purpose = t("Berkas lain", "Other file"))
    }

    private fun guess(text: String): String? =
        PURPOSE_RULES.firstOrNull { (keys, _) -> keys.any { it in text } }?.second

    /**
     * Dengan CONFIG_MODVERSIONS, kernel mengabaikan bagian versi di vermagic dan hanya
     * membandingkan flag (SMP preempt mod_unload modversions aarch64); CRC simbol yang menentukan.
     */
    fun matchVermagic(vermagic: String, kernel: String): VermagicMatch {
        if (vermagic.isBlank()) return VermagicMatch.UNKNOWN
        val parts = vermagic.trim().split(Regex("\\s+"))
        if (parts.first() == kernel) return VermagicMatch.EXACT
        val flags = parts.drop(1)
        val sameBase = parts.first().substringBefore('-').split('.').take(2) == kernel.split('.').take(2)
        return if ("modversions" in flags && sameBase) VermagicMatch.COMPATIBLE else VermagicMatch.MISMATCH
    }

    /** Pemilik berkas: uid -> nama paket (PackageManager.getPackagesForUid). */
    fun owner(pm: PackageManager, uid: Int): String = when (uid) {
        0 -> "root"
        2000 -> "shell (adb)"
        1000 -> "system"
        else -> pm.getPackagesForUid(uid)?.firstOrNull() ?: "uid $uid"
    }

    /** Label asal: diunggah lewat app (tercatat di state.json) atau eksternal (MT Manager/adb/app lain). */
    fun origin(entry: StateEntry?, sha: String, owner: String): String = when {
        entry?.origin == "app" && entry.sha256 == sha -> t("Upload app", "App upload")
        entry?.origin == "app" -> t("Upload app, lalu ditimpa dari luar", "App upload, later overwritten externally")
        else -> t("Eksternal ($owner)", "External ($owner)")
    }
}
