// Upload & Pasang: salin berkas pilihan (SAF) ke cache, cek tabrakan nama/modul, lalu simpan ke /data/local/tmp lewat su.
package id.alfa.paradise.driver

import id.alfa.paradise.ui.t
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import id.alfa.paradise.log.LogBus
import id.alfa.paradise.root.Backend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ConflictAction { REPLACE, DELETE_OLD, CANCEL }

class Uploader(
    private val context: Context,
    private val backend: Backend,
    private val repo: DriverRepo,
    private val log: LogBus,
) {
    private val dir = File(context.cacheDir, "upload").apply { mkdirs() }

    /** Salin isi [uri] ke cache. Output: berkas cache, atau null bila gagal (dicatat FILE_IO). */
    suspend fun copyToCache(uri: Uri): File? = withContext(Dispatchers.IO) {
        val name = displayName(uri)?.replace('/', '_')?.trim()
        if (name.isNullOrBlank() || name == "." || name == "..") {
            log.failed(ErrStage.FILE_IO, t("nama berkas tidak terbaca", "file name unreadable")); return@withContext null
        }
        runCatching {
            val out = File(dir, name)
            context.contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
            out.setReadable(true, false)
            out
        }.onFailure { log.failed(ErrStage.FILE_IO, t("salin $name: ${it.message}", "copy $name: ${it.message}")) }.getOrNull()
    }

    /** Cek tabrakan: nama sudah ada di /data/local/tmp, atau nama modul .ko sudah aktif. */
    fun detect(cache: File, files: List<DriverFile>, mods: List<KMod>): Conflict? {
        val existing = files.firstOrNull { it.name == cache.name && it.status != FileStatus.DELETED }
        if (existing != null) {
            return Conflict(ConflictKind.NAME_EXISTS, cache.name, cache.absolutePath, existing.name,
                existing.info.moduleName?.takeIf { existing.active })
        }
        if (!cache.name.endsWith(".ko")) return null
        val mod = moduleNameOf(cache) ?: return null
        if (mods.none { it.name == mod }) return null
        val owner = files.firstOrNull { it.info.moduleName == mod && it.status != FileStatus.DELETED }
        return Conflict(ConflictKind.MODULE_ACTIVE, cache.name, cache.absolutePath, owner?.name, mod)
    }

    /** cp cache -> /data/local/tmp/<nama> lewat su, lalu catat origin "app" di state.json. */
    suspend fun put(cache: File): Boolean {
        log.cmd("cp ${cache.name} /data/local/tmp/${cache.name}")
        val r = backend.call("put", cache.absolutePath, cache.name)
        val ok = r.first("OK")
        if (ok == null) {
            log.failed(ErrStage.FILE_IO, r.error?.col(1) ?: t("put ${cache.name} gagal", "put ${cache.name} failed"))
            return false
        }
        repo.markUploaded(cache.name, ok.col(1), cache.length())
        log.info(t("✓ ${cache.name} tersimpan (sha256 ${ok.col(1).take(12)}…)", "✓ ${cache.name} saved (sha256 ${ok.col(1).take(12)}…)"))
        cache.delete()
        return true
    }

    fun discard(c: Conflict) { File(c.cachePath).delete() }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')

    companion object {
        /** Baca field `name=` dari section .modinfo (string null-terminated) di dalam berkas .ko. */
        fun moduleNameOf(ko: File): String? {
            val bytes = runCatching { ko.readBytes() }.getOrNull() ?: return null
            val key = "\u0000name=".toByteArray()
            var i = 0
            while (i <= bytes.size - key.size) {
                if (bytes[i] == key[0] && (key.indices).all { bytes[i + it] == key[it] }) {
                    val start = i + key.size
                    var end = start
                    while (end < bytes.size && bytes[end] != 0.toByte()) end++
                    return String(bytes, start, end - start).replace('-', '_').ifBlank { null }
                }
                i++
            }
            return null
        }
    }
}
