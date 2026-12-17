// Menjalankan skrip .sh lewat `pdr.sh exec` dengan stdin tetap tersambung: output tampil langsung, pengguna bisa kirim jawaban (y/n dll) atau Stop.
package id.alfa.paradise.root

import id.alfa.paradise.ui.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.Writer

class ScriptRunner(private val backend: Backend) {
    @Volatile private var proc: Process? = null
    @Volatile private var writer: Writer? = null
    @Volatile private var pid: String? = null
    @Volatile private var stopped = false

    /** true bila run terakhir dihentikan lewat Stop/Hentikan (bukan selesai sendiri). */
    val wasStopped: Boolean get() = stopped

    private val _active = MutableStateFlow<String?>(null)

    /** Nama skrip yang sedang jalan (null = tidak ada). Dipakai UI untuk menampilkan kolom input. */
    val active: StateFlow<String?> = _active

    /**
     * Input: nama berkas di /data/local/tmp, batas waktu, callback baris lengkap & teks prompt tanpa newline.
     * Output: record kontrol dari pdr.sh (PID, NEWMOD, GONEMOD, RC, OK/ERR).
     */
    suspend fun run(
        name: String,
        timeoutMs: Long,
        onLine: (String) -> Unit,
        onPartial: (String) -> Unit,
    ): BackendResult = withContext(Dispatchers.IO) {
        val cmd = "sh " + RootShell.q(backend.scriptPath()) + " exec " + RootShell.q(name)
        val p = try {
            ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
        } catch (e: IOException) {
            val err = Rec("ERR", listOf("ROOT_SU", t("su tidak bisa dijalankan: ${e.message}", "su cannot be started: ${e.message}")))
            return@withContext BackendResult(listOf(err), ShellResult(-1, emptyList(), e.message.orEmpty(), notFound = true))
        }
        proc = p; writer = p.outputStream.bufferedWriter(); pid = null; stopped = false
        _active.value = name
        val recs = mutableListOf<Rec>()
        coroutineScope {
            val watchdog = launch { delay(timeoutMs); stop() }
            try {
                read(p.inputStream, recs, onLine, onPartial)
                p.waitFor()
            } finally {
                watchdog.cancel()
                proc = null; writer = null; _active.value = null
            }
        }
        if (recs.none { it.tag == "RC" || it.tag == "ERR" }) {
            val why = if (stopped) t("dihentikan (Stop / batas waktu)", "stopped (Stop / time limit)") else t("pdr.sh exec berhenti tanpa kode keluar", "pdr.sh exec ended without an exit code")
            recs += Rec("ERR", listOf("SCRIPT_EXEC", why))
        }
        BackendResult(recs, ShellResult(p.exitValue(), emptyList(), ""))
    }

    /** Kirim satu baris jawaban ke stdin skrip. Output: false bila skrip sudah selesai. */
    suspend fun send(text: String): Boolean = withContext(Dispatchers.IO) {
        val w = writer ?: return@withContext false
        runCatching { w.write(text); w.write("\n"); w.flush() }.isSuccess
    }

    /** Hentikan skrip (beserta anak prosesnya) lewat `pdr.sh stop <pid>`. */
    suspend fun stop() {
        stopped = true
        pid?.let { RootShell.run("sh " + RootShell.q(backend.scriptPath()) + " stop " + RootShell.q(it), STOP_TIMEOUT_MS) }
        proc?.destroy()
    }

    /** Baca output sedikit demi sedikit supaya prompt tanpa newline ("[y/n] ") langsung terlihat. */
    private fun read(input: InputStream, recs: MutableList<Rec>, onLine: (String) -> Unit, onPartial: (String) -> Unit) {
        val reader = input.reader(Charsets.UTF_8)
        val chars = CharArray(BUF)
        val pending = StringBuilder()
        while (true) {
            val n = reader.read(chars)
            if (n < 0) break
            pending.append(chars, 0, n)
            var nl = pending.indexOf("\n")
            while (nl >= 0) {
                handle(pending.substring(0, nl), recs, onLine)
                pending.delete(0, nl + 1)
                nl = pending.indexOf("\n")
            }
            onPartial(clean(pending.toString()))
        }
        if (pending.isNotEmpty()) handle(pending.toString(), recs, onLine)
        onPartial("")
    }

    /** Pisahkan record kontrol "@@PDR@@<TAB>..." (bisa muncul setelah prompt di baris yang sama) dari output skrip. */
    private fun handle(raw: String, recs: MutableList<Rec>, onLine: (String) -> Unit) {
        val i = raw.indexOf(MARK)
        val text = clean(if (i < 0) raw else raw.substring(0, i))
        if (text.isNotBlank()) onLine(text)
        if (i < 0) return
        val parts = raw.substring(i + MARK.length).trimEnd('\r').split('\t')
        val rec = Rec(parts.first(), parts.drop(1))
        if (rec.tag == "PID") pid = rec.col(0)
        recs += rec
    }

    private fun clean(s: String) = s.replace(ANSI, "").replace("\u001B", "").replace("\r", "")

    companion object {
        const val MARK = "@@PDR@@\t"
        const val STOP_TIMEOUT_MS = 10_000L
        private const val BUF = 4096
        private val ANSI = Regex("\u001B\\[[0-9;?]*[A-Za-z]")
    }
}
