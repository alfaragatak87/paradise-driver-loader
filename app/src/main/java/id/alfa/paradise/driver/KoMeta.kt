// Baca vermagic langsung dari isi .ko (atau .ko yang ditanam base64 di skrip .sh) tanpa root dan tanpa memuatnya.
package id.alfa.paradise.driver

import java.util.Base64

object KoMeta {
    private const val KEY = "vermagic="
    private val HEREDOC = Regex("""base64 -d <<-?'?([A-Za-z0-9_]+)""")

    /** Input: isi berkas .ko. Output: nilai field vermagic di .modinfo, atau null bila tidak ada. */
    fun vermagic(ko: ByteArray): String? {
        val key = KEY.toByteArray()
        var i = indexOf(ko, key, 0)
        while (i >= 0) {
            // Field .modinfo selalu diawali NUL (atau awal section); lewati teks lain yang kebetulan berisi "vermagic=".
            if (i == 0 || ko[i - 1] == 0.toByte()) {
                val start = i + key.size
                var end = start
                while (end < ko.size && ko[end] != 0.toByte()) end++
                return String(ko, start, end - start, Charsets.US_ASCII).trim().ifBlank { null }
            }
            i = indexOf(ko, key, i + 1)
        }
        return null
    }

    /** Input: isi berkas .ko atau .sh. Output: vermagic modul (untuk .sh: modul yang ditanam base64), atau null. */
    fun vermagicOf(name: String, bytes: ByteArray): String? = when {
        name.endsWith(".ko") -> vermagic(bytes)
        name.endsWith(".sh") -> embeddedKo(String(bytes, Charsets.ISO_8859_1))?.let(::vermagic)
        else -> null
    }

    /** Ambil .ko dari heredoc `base64 -d <<'TANDA' ... TANDA` di dalam skrip. Output: bytes .ko atau null. */
    fun embeddedKo(script: String): ByteArray? {
        val tag = HEREDOC.find(script)?.groupValues?.get(1) ?: return null
        val lines = script.replace("\r", "").lines()
        val from = lines.indexOfFirst { HEREDOC.find(it)?.groupValues?.get(1) == tag }
        if (from < 0) return null
        val body = lines.drop(from + 1).takeWhile { it.trim() != tag }.joinToString("") { it.trim() }
        return runCatching { Base64.getMimeDecoder().decode(body) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray, from: Int): Int {
        outer@ for (i in from..hay.size - needle.size) {
            for (j in needle.indices) if (hay[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }
}
