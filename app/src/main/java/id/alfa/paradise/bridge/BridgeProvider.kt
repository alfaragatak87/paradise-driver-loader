// ContentProvider jembatan: app lain (yang diberi izin DRIVER_STATUS oleh pengguna) membaca status driver yang
// diambil langsung dari kernel saat ditanya. Hanya baca: insert/update/delete ditolak.
package id.alfa.paradise.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.net.Uri
import id.alfa.paradise.ParadiseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class BridgeProvider : ContentProvider() {
    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(Bridge.AUTHORITY, "drivers", DRIVERS)
        addURI(Bridge.AUTHORITY, "drivers/*", DRIVER_ONE)
        addURI(Bridge.AUTHORITY, "system", SYSTEM)
    }

    override fun onCreate(): Boolean = true

    /**
     * Input: content://id.alfa.paradise.bridge/drivers[/<nama berkas>] atau /system.
     * Output: cursor (kolom: [Bridge.DRIVER_COLS] / [Bridge.SYSTEM_COLS]). Status dicek ulang ke kernel dulu
     * (paling lama beberapa detik; bila PDL sedang sibuk, dipakai hasil terakhir).
     */
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? {
        val code = matcher.match(uri)
        if (code == UriMatcher.NO_MATCH) return null
        val engine = (context!!.applicationContext as ParadiseApp).engine
        val s = runBlocking(Dispatchers.IO) { engine.liveState() }
        val c = when (code) {
            DRIVERS -> Bridge.drivers(s, null)
            DRIVER_ONE -> Bridge.drivers(s, uri.lastPathSegment)
            else -> Bridge.system(s, System.currentTimeMillis() / 1000)
        }
        c.setNotificationUri(context!!.contentResolver, Bridge.URI_DRIVERS)
        return c
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        DRIVERS -> "vnd.android.cursor.dir/vnd.${Bridge.AUTHORITY}.driver"
        DRIVER_ONE -> "vnd.android.cursor.item/vnd.${Bridge.AUTHORITY}.driver"
        SYSTEM -> "vnd.android.cursor.item/vnd.${Bridge.AUTHORITY}.system"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException(READ_ONLY)
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int =
        throw UnsupportedOperationException(READ_ONLY)
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = throw UnsupportedOperationException(READ_ONLY)

    private companion object {
        const val DRIVERS = 1
        const val DRIVER_ONE = 2
        const val SYSTEM = 3
        const val READ_ONLY = "Jembatan PDL hanya baca"
    }
}
