package cz.promptlab.h3video.data

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONObject

class MusicStore(ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun load(): MusicScene = runCatching {
        val j = JSONObject(sp.getString(KEY, "{}")!!)
        MusicScene(

            motor = runCatching { MusicMotor.valueOf(j.optString("motor")) }
                .getOrDefault(MusicMotor.YUE2),
            styl = j.optString("styl"),
            text = j.optString("text"),
            maxSeconds = j.optInt("maxSeconds", 240)
                .coerceIn(MusicMotor.YUE2.minSeconds, MusicMotor.YUE2.maxSeconds),
            aceSeconds = j.optInt("aceSeconds", MusicScene.ACE_VYCHOZI_SECONDS)
                .coerceIn(MusicMotor.ACE_FLASH.minSeconds, MusicMotor.ACE_FLASH.maxSeconds),
            plan = runCatching { MusicPlan.valueOf(j.optString("plan")) }
                .getOrDefault(MusicPlan.FULL),
            rezim = runCatching { MusicRezim.valueOf(j.optString("rezim")) }
                .getOrDefault(MusicRezim.NOVA),

            predloha = j.optString("predloha").takeIf { it.isNotBlank() }
                ?.let { java.io.File(it) }?.takeIf { it.exists() },
            predlohaAkordy = j.optBoolean("predlohaAkordy", false),
        )
    }.getOrDefault(MusicScene())

    fun save(s: MusicScene) {
        sp.edit().putString(
            KEY,
            JSONObject()
                .put("motor", s.motor.name)
                .put("styl", s.styl)
                .put("text", s.text)
                .put("maxSeconds", s.maxSeconds)
                .put("aceSeconds", s.aceSeconds)
                .put("plan", s.plan.name)
                .put("rezim", s.rezim.name)
                .put("predloha", s.predloha?.absolutePath ?: "")
                .put("predlohaAkordy", s.predlohaAkordy)
                .toString()
        ).apply()
    }

    private companion object { const val KEY = "musicScene" }
}
