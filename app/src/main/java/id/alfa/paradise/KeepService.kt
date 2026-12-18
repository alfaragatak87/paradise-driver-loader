// Foreground service "Tetap aktif di latar": menjaga proses PDL hidup saat app di-minimize/ditutup, menyinkronkan
// status driver dengan kernel tiap [SYNC_MS] (jembatan & broadcast ikut segar), dan menampilkan ringkasan di notifikasi.
package id.alfa.paradise

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import id.alfa.paradise.ui.t
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class KeepService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, notification(t("Menyiapkan…", "Starting…")), type)
        if (loop?.isActive != true) loop = scope.launch { syncLoop() }
        return START_STICKY
    }

    /** Tiap [SYNC_MS]: baca ulang status dari kernel (dilewati bila PDL sedang sibuk), lalu perbarui notifikasi. */
    private suspend fun syncLoop() {
        val engine = (application as ParadiseApp).engine
        while (scope.isActive) {
            val text = engine.backgroundSync()
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, notification(text))
            delay(SYNC_MS)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, t("Aktif di latar", "Background"), NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_chip)
            .setContentTitle(t("PDL aktif di latar", "PDL running in background"))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "keep"
        private const val NOTIF_ID = 8
        private const val SYNC_MS = 30_000L

        fun start(ctx: Context) = ctx.startForegroundService(Intent(ctx, KeepService::class.java))
        fun stop(ctx: Context) = ctx.stopService(Intent(ctx, KeepService::class.java))
    }
}
