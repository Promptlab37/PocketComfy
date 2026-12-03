package cz.promptlab.h3video.util

import android.content.Context
import android.net.ConnectivityManager
import cz.promptlab.h3video.data.AppSettings

object Sit {

    const val PRAH_VELKYCH: Long = 20L * 1024 * 1024

    fun odlozitVelke(ctx: Context, settings: AppSettings): Boolean = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false

        if (!cm.isActiveNetworkMetered) return false
        val sporic = cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        sporic || !settings.velkeNaDatech
    }.getOrDefault(false)
}
