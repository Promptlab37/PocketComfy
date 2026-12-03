package cz.promptlab.h3video.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cz.promptlab.h3video.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        runCatching {
            val info = UpdateChecker.check(ctx, AppSettings(ctx).githubToken) ?: return@runCatching
            val prefs = ctx.getSharedPreferences("aktualizace_stahovani", Context.MODE_PRIVATE)
            val apk = UpdateChecker.stazeno(ctx, info) ?: UpdateChecker.download(ctx, info, AppSettings(ctx).githubToken) { }

            if (prefs.getString(OZNAMENO, null) != info.znacka) {
                UpdateChecker.oznamPripraveno(ctx, info, apk)
                prefs.edit().putString(OZNAMENO, info.znacka).apply()
            }
        }.fold(onSuccess = { Result.success() }, onFailure = { Result.retry() })
    }

    companion object {
        private const val PRACE = "aktualizace_na_pozadi"
        private const val OZNAMENO = "oznameno_pripraveno"

        fun naplanuj(ctx: Context) {
            val podminky = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
            val prace = PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS, 1, TimeUnit.HOURS)
                .setConstraints(podminky)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PRACE, ExistingPeriodicWorkPolicy.KEEP, prace)
        }
    }
}
