// Upload berkas .zip: baca daftar .ko/.sh di dalamnya (dan apakah zip itu modul root), lalu ekstrak yang dipilih pengguna.
package id.alfa.paradise.driver

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

/** Satu .ko/.sh di dalam zip. [name] = nama berkas tujuan, [path] = jalur di dalam zip, [exists] = sudah ada di /data/local/tmp. */
data class ZipItem(val name: String, val path: String, val size: Long, val exists: Boolean)

/** Isi zip yang ditampilkan di dialog pilih. [isModule] = zip berisi module.prop (bisa dipasang sebagai modul root). */
data class ZipChoice(val zipPath: String, val zipName: String, val items: List<ZipItem>, val isModule: Boolean, val encrypted: Boolean = false)

object ZipPicker {
    private const val MAX_ITEMS = 200

    /** Input: zip di cache + nama berkas yang sudah ada. Output: [ZipChoice] (nama ganda di folder berbeda: diambil yang pertama). */
    suspend fun read(zip: File, existing: Set<String>): ZipChoice = withContext(Dispatchers.IO) {
        runCatching { readPlain(zip, existing) }.getOrElse { readEncrypted(zip, existing) }
    }

    /** Zip berpassword: daftar isi dibaca dari central directory (nama tidak terenkripsi). */
    private fun readEncrypted(zip: File, existing: Set<String>): ZipChoice {
        val entries = RawZip.entries(zip)
        val items = entries.filter { it.name.endsWith(".ko") || it.name.endsWith(".sh") }
            .map { ZipItem(it.name.substringAfterLast('/'), it.name, it.size, it.name.substringAfterLast('/') in existing) }
            .filter { it.name.isNotBlank() && !it.name.startsWith(".") }.distinctBy { it.name }.take(MAX_ITEMS)
        return ZipChoice(zip.absolutePath, zip.name, items, isModule = false, encrypted = entries.any { it.encrypted })
    }

    private fun readPlain(zip: File, existing: Set<String>): ZipChoice =
        ZipFile(zip).use { z ->
            val entries = z.entries().toList().filter { !it.isDirectory }
            val items = entries
                .filter { it.name.endsWith(".ko") || it.name.endsWith(".sh") }
                .map { ZipItem(it.name.substringAfterLast('/'), it.name, it.size, it.name.substringAfterLast('/') in existing) }
                .filter { it.name.isNotBlank() && !it.name.startsWith(".") }
                .distinctBy { it.name }
                .take(MAX_ITEMS)
            val isModule = entries.any { it.name == "module.prop" || it.name.endsWith("/module.prop") && it.name.count { c -> c == '/' } == 1 }
            ZipChoice(zip.absolutePath, zip.name, items, isModule)
        }

    /** Ekstrak [items] terpilih ke [outDir] (nama datar, tanpa folder). Output: berkas hasil ekstrak. */
    suspend fun extract(zip: File, items: List<ZipItem>, outDir: File, password: String? = null): List<File> = withContext(Dispatchers.IO) {
        outDir.mkdirs()
        if (password != null) {
            val byPath = RawZip.entries(zip).associateBy { it.name }
            return@withContext items.mapNotNull { item ->
                val e = byPath[item.path] ?: return@mapNotNull null
                File(outDir, item.name).apply { writeBytes(RawZip.read(zip, e, password)); setReadable(true, false) }
            }
        }
        ZipFile(zip).use { z ->
            items.mapNotNull { item ->
                val entry = z.getEntry(item.path) ?: return@mapNotNull null
                val out = File(outDir, item.name)
                z.getInputStream(entry).use { input -> out.outputStream().use { input.copyTo(it) } }
                out.setReadable(true, false)
                out
            }
        }
    }
}
