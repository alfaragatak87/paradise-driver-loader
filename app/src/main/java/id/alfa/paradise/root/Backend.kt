// Jembatan ke backend "Paradise Driver Root" (assets/pdr.sh): menyalin skrip, memanggilnya, dan mengurai keluarannya.
package id.alfa.paradise.root

import id.alfa.paradise.ui.t
import android.content.Context
import java.io.File

/** Satu baris keluaran pdr.sh: TAG lalu kolom-kolom yang dipisah TAB. */
data class Rec(val tag: String, val cols: List<String>) {
    fun col(i: Int) = cols.getOrElse(i) { "" }
}

/** Hasil satu perintah pdr.sh. */
data class BackendResult(val recs: List<Rec>, val shell: ShellResult) {
    fun all(tag: String) = recs.filter { it.tag == tag }
    fun first(tag: String) = recs.firstOrNull { it.tag == tag }
    val error: Rec? get() = first("ERR")
    val ok: Boolean get() = error == null && first("OK") != null
}

class Backend(private val context: Context) {
    private val script = File(context.filesDir, SCRIPT_NAME)

    /** Salin pdr.sh dari assets bila belum ada atau isinya berbeda. */
    fun install() {
        val bytes = context.assets.open(SCRIPT_NAME).use { it.readBytes() }
        if (script.exists() && script.readBytes().contentEquals(bytes)) return
        script.writeBytes(bytes)
        script.setReadable(true, false)
    }

    /** Path pdr.sh di folder privat app (dipasang dulu bila perlu). */
    fun scriptPath(): String { install(); return script.absolutePath }

    /**
     * Input: perintah pdr.sh + argumen (dikutip otomatis).
     * Output: [BackendResult]; bila su gagal/timeout, ditambahkan Rec ERR ROOT_SU / SCRIPT_EXEC.
     */
    suspend fun call(vararg args: String, timeoutMs: Long = RootShell.DEFAULT_TIMEOUT_MS): BackendResult {
        install()
        val cmd = "sh " + RootShell.q(script.absolutePath) + " " + args.joinToString(" ") { RootShell.q(it) }
        val res = RootShell.run(cmd, timeoutMs)
        val recs = res.out.filter { it.isNotBlank() }.map { line ->
            val parts = line.split('\t')
            Rec(parts.first(), parts.drop(1))
        }.toMutableList()
        when {
            res.notFound -> recs += Rec("ERR", listOf("ROOT_SU", t("su tidak bisa dijalankan: ${res.err}", "su cannot be started: ${res.err}")))
            res.timedOut -> recs += Rec("ERR", listOf("SCRIPT_EXEC", "pdr.sh ${args.firstOrNull()} melewati batas waktu"))
            recs.none { it.tag == "ERR" } && res.code != 0 && res.err.isNotBlank() ->
                recs += Rec("ERR", listOf("ROOT_SU", "su keluar ${res.code}: ${res.err}"))
        }
        return BackendResult(recs, res)
    }

    companion object {
        const val SCRIPT_NAME = "pdr.sh"
    }
}
