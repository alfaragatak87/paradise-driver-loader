// Menjalankan perintah lewat `su -c` dengan batas waktu, supaya UI tidak pernah menunggu selamanya.
package id.alfa.paradise.root

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Hasil satu pemanggilan su. [notFound] = biner su tidak bisa dijalankan sama sekali. */
data class ShellResult(
    val code: Int,
    val out: List<String>,
    val err: String,
    val timedOut: Boolean = false,
    val notFound: Boolean = false,
)

object RootShell {
    const val CHECK_TIMEOUT_MS = 5_000L
    const val DEFAULT_TIMEOUT_MS = 90_000L

    /** Kutip satu argumen untuk shell (aman untuk spasi dan tanda kutip). */
    fun q(arg: String): String = "'" + arg.replace("'", "'\\''") + "'"

    /**
     * Input: perintah shell (string utuh) dan batas waktu.
     * Output: [ShellResult]. Proses dibunuh paksa bila melewati batas waktu.
     */
    suspend fun run(cmd: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): ShellResult =
        withContext(Dispatchers.IO) {
            val proc = try {
                ProcessBuilder("su", "-c", cmd).start()
            } catch (e: IOException) {
                return@withContext ShellResult(-1, emptyList(), e.message ?: "su tidak ada", notFound = true)
            }
            proc.outputStream.close()
            coroutineScope {
                val outJob = async(Dispatchers.IO) { proc.inputStream.bufferedReader().readLines() }
                val errJob = async(Dispatchers.IO) { proc.errorStream.bufferedReader().readText() }
                val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
                if (!finished) proc.destroyForcibly()
                val code = if (finished) proc.exitValue() else -1
                ShellResult(code, outJob.await(), errJob.await().trim(), timedOut = !finished)
            }
        }
}
