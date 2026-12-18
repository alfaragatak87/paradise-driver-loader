// Setelah HP menyala atau app diperbarui: nyalakan lagi "Tetap aktif di latar" bila pengguna mengaktifkannya.
package id.alfa.paradise

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val on = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_KEEP, false)
        if (on) runCatching { KeepService.start(ctx) }
    }

    companion object {
        /** Sama dengan berkas & kunci yang dipakai Engine. */
        const val PREFS = "ui"
        const val KEY_KEEP = "keep_alive"
    }
}
