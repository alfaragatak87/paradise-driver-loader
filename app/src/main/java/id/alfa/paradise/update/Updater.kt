// Cek pembaruan dari GitHub Releases (rilis terbaru) dan unduh APK-nya; pemasangan dilakukan lewat su (pdr.sh apkinstall).
package id.alfa.paradise.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Rilis yang lebih baru dari versi terpasang. [apkUrl] null bila rilis tidak punya berkas .apk. */
data class UpdateInfo(val version: String, val apkUrl: String?, val pageUrl: String, val notes: String)

object Updater {
    const val REPO = "alfaragatak87/paradise-driver-loader"
    const val RELEASES_URL = "https://github.com/$REPO/releases/latest"

    /** Zip modul root untuk versi app [version] (aset rilis bernama paradise-driver-root-v<versi>.zip). */
    fun moduleUrl(version: String) = "https://github.com/$REPO/releases/download/v$version/paradise-driver-root-v$version.zip"
    const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val TIMEOUT_MS = 10_000
    private const val UA = "ParadiseDriverLoader"

    /**
     * Input: versi terpasang (mis. "1.2").
     * Output: [UpdateInfo] bila rilis terbaru di GitHub lebih baru, null bila sudah terbaru / gagal cek.
     */
    /** Pesan error pengecekan terakhir (null = berhasil), untuk ditampilkan di log. */
    @Volatile var lastError: String? = null

    suspend fun check(current: String): UpdateInfo? = withContext(Dispatchers.IO) {
        lastError = null
        runCatching {
            val c = open(API).apply { setRequestProperty("Accept", "application/vnd.github+json") }
            if (c.responseCode != HttpURLConnection.HTTP_OK) {
                lastError = "HTTP ${c.responseCode}"
                return@runCatching null
            }
            parse(c.inputStream.bufferedReader().use { it.readText() }, current)
        }.onFailure { lastError = it.toString() }.getOrNull()
    }

    /** Baca JSON rilis GitHub. Output: [UpdateInfo] bila lebih baru dari [current]. */
    fun parse(json: String, current: String): UpdateInfo? {
        val j = JSONObject(json)
        val tag = j.getString("tag_name").removePrefix("v")
        if (!newer(tag, current)) return null
        val assets = j.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0)).map { assets!!.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") }?.getString("browser_download_url")
        return UpdateInfo(tag, apk, j.optString("html_url", RELEASES_URL), j.optString("body").take(NOTES_MAX))
    }

    /** true bila versi [a] lebih baru dari [b] (bandingkan angka per bagian: 1.10 > 1.9). */
    fun newer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /** Unduh [url] ke [dest] (ikut redirect GitHub). [onProgress] menerima persen 0..100. Output: berhasil/tidak. */
    suspend fun download(url: String, dest: File, onProgress: (Int) -> Unit): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val c = open(url)
            if (c.responseCode != HttpURLConnection.HTTP_OK) return@runCatching false
            val total = c.contentLengthLong
            val tmp = File(dest.parentFile, dest.name + ".part")
            c.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(BUF)
                    var done = 0L
                    var last = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        val pct = if (total > 0) (done * 100 / total).toInt() else 0
                        if (pct != last) { last = pct; onProgress(pct) }
                    }
                }
            }
            tmp.renameTo(dest).also { if (it) dest.setReadable(true, false) }
        }.getOrDefault(false)
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", UA)
    }

    private const val NOTES_MAX = 600
    private const val BUF = 64 * 1024
}
