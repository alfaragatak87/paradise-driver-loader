// Jembatan PDL -> app lain: konstanta kontrak, isi tabel (cursor), dan kabar perubahan (ContentObserver + broadcast).
// Kontrak lengkap untuk pembuat app: docs/bridge.md. Hanya baca status; app lain tidak bisa menyuruh PDL menjalankan apa pun.
package id.alfa.paradise.bridge

import android.content.Context
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.moduleLabel
import id.alfa.paradise.ui.UiState

object Bridge {
    const val AUTHORITY = "id.alfa.paradise.bridge"
    const val PERMISSION = "id.alfa.paradise.permission.DRIVER_STATUS"
    const val ACTION_CHANGED = "id.alfa.paradise.action.DRIVERS_CHANGED"
    const val EXTRA_RUNNING = "running"
    const val EXTRA_NODES = "nodes"

    val URI_DRIVERS: Uri = Uri.parse("content://$AUTHORITY/drivers")
    val URI_SYSTEM: Uri = Uri.parse("content://$AUTHORITY/system")

    val DRIVER_COLS = arrayOf(
        "name", "type", "module", "running", "hidden", "status",
        "vermagic", "vermagic_match", "purpose", "nodes", "last_run",
    )
    val SYSTEM_COLS = arrayOf("kernel", "root", "root_version", "android", "pdl_version", "running_count", "updated_at")

    private var lastSignature: String? = null

    /** Input: state terbaru + nama berkas (null = semua). Output: satu baris per berkas driver. */
    fun drivers(s: UiState, only: String?): MatrixCursor {
        val c = MatrixCursor(DRIVER_COLS)
        s.files.filter { only == null || it.name == only }.forEach { f -> c.addRow(row(f)) }
        return c
    }

    private fun row(f: DriverFile): Array<Any?> = arrayOf(
        f.name, f.type.name.lowercase(), f.moduleLabel(), if (f.running) 1 else 0, if (f.hidden) 1 else 0,
        f.status.name.lowercase(),
        f.info.vermagic.ifBlank { f.info.embeddedVermagic }, f.info.vermagicMatch.name, f.info.purpose,
        f.nodes.joinToString(" "), f.lastRun.coerceAtLeast(0),
    )

    /** Satu baris info sistem: kernel, root, versi PDL, jumlah driver berjalan, waktu data diambil. */
    fun system(s: UiState, updatedAt: Long): MatrixCursor = MatrixCursor(SYSTEM_COLS).apply {
        addRow(arrayOf<Any?>(
            s.sys.kernel, s.sys.rootType, s.sys.rootVersion, s.sys.android, s.appVersion,
            s.files.count { it.running }, updatedAt,
        ))
    }

    /**
     * Dipanggil sesudah tiap refresh. Bila daftar driver berjalan atau jalurnya berubah: kabari pemantau
     * ContentObserver dan kirim broadcast [ACTION_CHANGED] hanya ke app yang memegang izin [PERMISSION].
     */
    fun onRefresh(ctx: Context, files: List<DriverFile>) {
        val running = files.filter { it.running && it.status != FileStatus.DELETED }
        val sig = running.joinToString("|") { it.name + ":" + it.nodes.joinToString(",") }
        if (sig == lastSignature) return
        lastSignature = sig
        ctx.contentResolver.notifyChange(URI_DRIVERS, null)
        val intent = Intent(ACTION_CHANGED)
            .putExtra(EXTRA_RUNNING, running.map { it.name }.toTypedArray())
            .putExtra(EXTRA_NODES, running.flatMap { it.nodes }.toTypedArray())
        ctx.sendBroadcast(intent, PERMISSION)
    }
}
