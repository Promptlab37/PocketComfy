package cz.promptlab.h3video.engine

import cz.promptlab.h3video.data.t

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
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import cz.promptlab.h3video.R
import cz.promptlab.h3video.comfy.Stage
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.data.file
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class GenerationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        if (intent == null && !GenerationEngine.isRunning) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!runCatching { startForegroundCompat(buildProgress(t("Připravuji…"), 0, false)) }.isSuccess) {
            stopSelf()
            return START_NOT_STICKY
        }
        naPopredi = true
        if (watcher == null) {
            watcher = scope.launch {

                kotlinx.coroutines.flow.combine(
                    GenerationEngine.state, RunQueue.queue,
                ) { st, q -> st to q.size }.collectLatest { (s, cekaVeFronte) ->
                    when (s) {
                        is GenState.Running -> {
                            val percent = (s.overall * 100).toInt().coerceIn(0, 100)
                            val text = buildString {

                                append(stageText(s.stage, s.kind, s.model))
                                if (s.stage == Stage.SAMPLING && s.useku > 1)
                                    append(" · " + t("úsek %d/%d").format(s.usek.coerceAtLeast(1), s.useku))
                                if (s.stage == Stage.SAMPLING && s.totalSteps > 0)
                                    append(" · " + t("krok %d/%d").format(s.step, s.totalSteps))
                            }

                            notify(
                                NOTIF_PROGRESS,
                                buildProgress(text, percent, true, s.kind, s.startedAt)
                            )
                        }
                        else -> if (cekaVeFronte > 0) {
                            notify(
                                NOTIF_PROGRESS,
                                buildProgress(
                                    t("Ve frontě čeká: %d").format(cekaVeFronte), 0, false,
                                ),
                            )
                        } else {

                            kotlinx.coroutines.delay(3000)
                            if (!GenerationEngine.isRunning) stopSelf()
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        naPopredi = false
        watcher?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    private fun startForegroundCompat(n: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_PROGRESS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_PROGRESS, n)
        }
    }

    private fun buildProgress(
        text: String, percent: Int, determinate: Boolean, kind: RunKind = RunKind.VIDEO,

        od: Long = 0L,
    ): Notification =
        NotificationCompat.Builder(this, CH_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_h3)
            .apply { if (od > 0L) setWhen(od).setShowWhen(true).setUsesChronometer(true) }
            .setContentTitle(notificationTitle(kind))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setProgress(100, percent, !determinate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openApp(this))
            .build()

    private fun notify(id: Int, n: Notification) {
        notifyIfAllowed(this, id, n)
    }

    companion object {
        private fun notifyIfAllowed(ctx: Context, id: Int, notification: Notification) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) return
            try {
                NotificationManagerCompat.from(ctx).notify(id, notification)
            } catch (_: SecurityException) {

            }
        }

        private const val CH_PROGRESS = "generation"
        private const val CH_DONE = "generation_done"
        private const val NOTIF_PROGRESS = 1001
        private const val NOTIF_DONE = 1002

        @Volatile var naPopredi: Boolean = false
            private set

        fun start(ctx: Context) {
            if (naPopredi) return
            val i = Intent(ctx, GenerationService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
                else ctx.startService(i)
            }
        }

        fun stop(ctx: Context) {
            if (RunQueue.queue.value.isNotEmpty()) return

            if (!naPopredi) return
            runCatching { ctx.stopService(Intent(ctx, GenerationService::class.java)) }
        }

        fun ensureChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CH_PROGRESS, t("Průběh generování"), NotificationManager.IMPORTANCE_LOW)
                    .apply { description = t("Živý průběh běžícího generování") }
            )
            nm.createNotificationChannel(
                NotificationChannel(CH_DONE, t("Hotová videa"), NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = t("Upozornění, když je video hotové") }
            )
        }

        private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
            ctx, 0, GenerationEngine.openIntent(ctx),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        const val EXTRA_VYSLEDEK = "vysledek"

        val otevritVysledek = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

        fun prevezmiVysledek(intent: Intent?) {
            val id = intent?.getStringExtra(EXTRA_VYSLEDEK)?.takeIf { it.isNotBlank() } ?: return
            intent.removeExtra(EXTRA_VYSLEDEK)
            otevritVysledek.value = id
        }

        private fun openResult(ctx: Context, item: VideoItem): PendingIntent = PendingIntent.getActivity(

            ctx, 1, GenerationEngine.openIntent(ctx).putExtra(EXTRA_VYSLEDEK, item.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun nahledVysledku(ctx: Context, item: VideoItem): android.graphics.Bitmap? = runCatching {
            val soubor = item.file(ctx).takeIf { it.isFile && it.length() > 0 } ?: return@runCatching null
            when {
                item.isImage -> {
                    val meze = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(soubor.absolutePath, meze)
                    var vzorek = 1
                    while (maxOf(meze.outWidth, meze.outHeight) / (vzorek * 2) >= NAHLED_HRANA) vzorek *= 2
                    android.graphics.BitmapFactory.decodeFile(
                        soubor.absolutePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = vzorek },
                    )
                }
                item.isVideoFile -> {
                    val r = android.media.MediaMetadataRetriever()
                    try {
                        r.setDataSource(soubor.absolutePath)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1)
                            r.getScaledFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, NAHLED_HRANA, NAHLED_HRANA)

                        else r.getFrameAtTime(0L)?.let { plny ->
                            val delsi = maxOf(plny.width, plny.height)
                            if (delsi <= NAHLED_HRANA) plny
                            else android.graphics.Bitmap.createScaledBitmap(
                                plny, maxOf(1, plny.width * NAHLED_HRANA / delsi), maxOf(1, plny.height * NAHLED_HRANA / delsi), true,
                            ).also { if (it !== plny) plny.recycle() }
                        }
                    } finally { r.release() }
                }
                else -> null
            }
        }.getOrNull()

        private const val NAHLED_HRANA = 800

        fun notifyDone(ctx: Context, item: VideoItem) {
            ensureChannels(ctx)
            val text =
                (if (item.isImage) item.resolution
                else "%.1f s · %s".format(item.seconds, item.resolution)) +
                    if (item.tookSeconds > 0)
                        " · hotovo za ${formatEta(item.tookSeconds)}" else ""
            val nahled = nahledVysledku(ctx, item)
            val n = NotificationCompat.Builder(ctx, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat_h3)
                .setContentTitle(
                    when {
                        item.isAudio -> t("Skladba je hotová")
                        item.isImage -> t("Obrázek je hotový")
                        else -> t("Video je hotové")
                    }
                )
                .setContentText(text)
                .apply {

                    if (nahled != null) {
                        setLargeIcon(nahled)
                        setStyle(
                            NotificationCompat.BigPictureStyle().bigPicture(nahled)
                                .bigLargeIcon(null as android.graphics.Bitmap?).setSummaryText(text)
                        )
                    } else setStyle(NotificationCompat.BigTextStyle().bigText(item.prompt.take(180)))
                }
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)

                .setContentIntent(openResult(ctx, item))
                .build()
            notifyIfAllowed(ctx, NOTIF_DONE, n)
        }

        fun notifyFailed(ctx: Context, message: String) {
            ensureChannels(ctx)
            val n = NotificationCompat.Builder(ctx, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat_h3)
                .setContentTitle(t("Generování se nepovedlo"))
                .setContentText(message.lineSequence().first())
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openApp(ctx))
                .build()
            notifyIfAllowed(ctx, NOTIF_DONE, n)
        }

        private const val NOTIF_ASISTENT = 1004

        const val EXTRA_ASISTENT = "asistent_zakazka"

        val otevritAsistenta = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

        fun prevezmiAsistenta(intent: Intent?) {
            val id = intent?.getStringExtra(EXTRA_ASISTENT)?.takeIf { it.isNotBlank() } ?: return
            intent.removeExtra(EXTRA_ASISTENT)
            otevritAsistenta.value = id
        }

        fun notifyAsistent(ctx: Context, zakazkaId: String, titulek: String, text: String) {
            ensureChannels(ctx)
            val n = NotificationCompat.Builder(ctx, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat_h3)
                .setContentTitle(titulek)
                .setContentText(text.lineSequence().firstOrNull().orEmpty())
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(
                    PendingIntent.getActivity(

                        ctx, 2, GenerationEngine.openIntent(ctx).putExtra(EXTRA_ASISTENT, zakazkaId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .build()
            notifyIfAllowed(ctx, NOTIF_ASISTENT, n)
        }

        fun zrusOznameniAsistenta(ctx: Context) {
            runCatching { NotificationManagerCompat.from(ctx).cancel(NOTIF_ASISTENT) }
        }

        fun formatEta(seconds: Int): String {
            val m = seconds / 60
            val s = seconds % 60
            return if (m > 0) "$m min $s s" else "$s s"
        }
    }
}
