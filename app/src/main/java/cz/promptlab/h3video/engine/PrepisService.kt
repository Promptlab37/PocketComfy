package cz.promptlab.h3video.engine

import cz.promptlab.h3video.data.t

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import cz.promptlab.h3video.R

class PrepisService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        kanal(this)
        val n = NotificationCompat.Builder(this, KANAL)
            .setSmallIcon(R.drawable.ic_stat_h3)
            .setContentTitle(t("Připravuji…"))
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 1, GenerationEngine.openIntent(this),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .build()
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(NOTIF, n)
        }.isSuccess
        naPopredi = ok
        if (!ok || !bezi) stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        naPopredi = false
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    companion object {
        private const val KANAL = "priprava"
        private const val NOTIF = 1003

        private val drzi = java.util.Collections.synchronizedSet(mutableSetOf<String>())
        @Volatile private var bezi = false

        @Volatile private var naPopredi = false

        private fun kanal(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(KANAL, t("Příprava na počítači"), NotificationManager.IMPORTANCE_LOW)
            )
        }

        fun nastav(ctx: Context, prave: Boolean) = drz(ctx, "prepis", prave)

        fun drz(ctx: Context, klic: String, zapnuto: Boolean) = synchronized(drzi) {

            if (zapnuto) drzi.add(klic) else drzi.remove(klic)
            val prave = drzi.isNotEmpty()
            if (prave == bezi) return@synchronized
            bezi = prave
            val i = Intent(ctx, PrepisService::class.java)
            val ok = runCatching {
                if (prave) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i) else ctx.startService(i)
                } else if (naPopredi) ctx.stopService(i)

            }.isSuccess

            if (!ok && prave) bezi = false
        }
    }
}
