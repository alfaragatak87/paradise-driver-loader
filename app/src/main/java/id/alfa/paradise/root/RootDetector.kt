// Mengecek izin su (dengan timeout) dan membaca info sistem + jenis root lewat pdr.sh.
package id.alfa.paradise.root

import id.alfa.paradise.ui.t
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.SysInfo

object RootDetector {
    /**
     * Output: status izin su + pesan penjelasan untuk log.
     * Catatan KernelSU: app yang belum diberi izin tidak melihat biner su sama sekali,
     * jadi "su tidak ditemukan" bisa berarti tidak ada root ATAU belum diizinkan.
     */
    suspend fun checkSu(): Pair<RootStatus, String> {
        val res = RootShell.run("id -u", RootShell.CHECK_TIMEOUT_MS)
        return when {
            res.notFound -> RootStatus.NO_ROOT to
                t("su tidak ditemukan. Tidak ada root, atau KernelSU/Magisk belum memberi izin ke app ini.", "su not found. No root, or KernelSU/Magisk has not granted this app.")
            res.timedOut -> RootStatus.DENIED to t("su tidak menjawab dalam ${RootShell.CHECK_TIMEOUT_MS / 1000} detik (prompt izin?)", "su did not answer within ${RootShell.CHECK_TIMEOUT_MS / 1000} seconds (permission prompt?)")
            res.code == 0 && res.out.firstOrNull()?.trim() == "0" -> RootStatus.GRANTED to t("su diizinkan (uid=0)", "su granted (uid=0)")
            else -> RootStatus.DENIED to t("su ditolak (kode ${res.code}) ${res.err}", "su denied (code ${res.code}) ${res.err}").trim()
        }
    }

    fun parseInfo(r: BackendResult): SysInfo {
        val root = r.first("ROOT")
        val android = r.first("ANDROID")
        val dev = r.first("DEVICE")
        return SysInfo(
            rootType = rootLabel(root?.col(0).orEmpty()),
            rootVersion = root?.col(1).orEmpty(),
            kernel = r.first("KERNEL")?.col(0) ?: "-",
            procVersion = r.first("PROCVER")?.col(0) ?: "-",
            android = android?.col(0) ?: "-",
            sdk = android?.col(1) ?: "-",
            device = dev?.let { "${it.col(0)} ${it.col(1)} (${it.col(2)})" } ?: "-",
            rom = r.first("ROM")?.col(0) ?: "-",
            selinux = r.first("SELINUX")?.col(0) ?: "-",
            paradise = r.first("PARADISE")?.col(0) ?: "none",
            bootAt = r.first("UPTIME")?.col(0)?.toLongOrNull()?.let { System.currentTimeMillis() / 1000 - it } ?: 0,
        )
    }

    private fun rootLabel(code: String) = when (code) {
        "kernelsu_next" -> "KernelSU Next"
        "kernelsu" -> "KernelSU"
        "magisk" -> "Magisk"
        "apatch" -> "APatch"
        "generic" -> t("Root generik", "Generic root")
        else -> t("Tidak diketahui", "Unknown")
    }
}
