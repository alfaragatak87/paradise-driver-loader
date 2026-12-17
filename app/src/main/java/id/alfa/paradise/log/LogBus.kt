// Penampung log gaya terminal untuk kotak log di Beranda; disimpan ke berkas supaya log tetap ada saat app dibuka lagi.
package id.alfa.paradise.log

import id.alfa.paradise.driver.ErrStage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.text.SimpleDateFormat
import java.util.concurrent.Executors
import java.util.Date
import java.util.Locale

enum class Level(val tag: String) { INFO("[INFO]"), CMD("[$]"), WARN("[WARN]"), SUCCESS("[SUCCESS]"), FAILED("[FAILED]") }

data class LogLine(val time: String, val level: Level, val text: String) {
    fun render() = "$time ${level.tag} $text"
}

class LogBus(private val file: File) {
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val io = Executors.newSingleThreadExecutor()
    private val _lines = MutableStateFlow(restore())
    val lines: StateFlow<List<LogLine>> = _lines
    private val _results = MutableSharedFlow<LogLine>(extraBufferCapacity = 8)

    /** Hanya [SUCCESS]/[FAILED]: dipakai notifikasi singkat (snackbar) di layar. */
    val results: SharedFlow<LogLine> = _results

    private val _partial = MutableStateFlow("")

    /** Teks skrip yang belum diakhiri newline (biasanya pertanyaan seperti "[y/n] "). */
    val partial: StateFlow<String> = _partial

    fun partial(text: String) { _partial.value = text }

    fun add(level: Level, text: String) {
        val line = LogLine(fmt.format(Date()), level, text)
        _lines.update { (it + line).takeLast(MAX_LINES) }
        val snapshot = _lines.value
        io.execute { save(snapshot) }
        if (level == Level.SUCCESS || level == Level.FAILED) _results.tryEmit(line)
    }

    fun info(t: String) = add(Level.INFO, t)
    fun cmd(t: String) = add(Level.CMD, t)
    fun warn(t: String) = add(Level.WARN, t)

    /** Hanya dipanggil setelah verifikasi nyata (/proc/modules atau exit code 0). */
    fun success(t: String) = add(Level.SUCCESS, t)

    fun failed(stage: ErrStage, why: String) = add(Level.FAILED, "${stage.name}: $why")

    fun clear() {
        _lines.update { emptyList() }
        io.execute { file.delete() }
    }

    /** Simpan sebagai TAB: jam, level, teks (satu baris per log). */
    private fun save(lines: List<LogLine>) = runCatching {
        file.writeText(lines.joinToString("\n") { "${it.time}\t${it.level.name}\t${it.text.replace('\n', ' ')}" })
    }

    private fun restore(): List<LogLine> = runCatching {
        file.readLines().mapNotNull { row ->
            val p = row.split('\t', limit = 3)
            if (p.size < 3) null else LogLine(p[0], Level.valueOf(p[1]), p[2])
        }.takeLast(MAX_LINES)
    }.getOrDefault(emptyList())

    fun text(): String = _lines.value.joinToString("\n") { it.render() }

    companion object {
        const val MAX_LINES = 400
    }
}
