package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class DanceStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "dance").also { it.mkdirs() }

    fun fotkaFile(): File = File(dir(), "fotka.png")

    fun load(): DanceScene = runCatching {
        val j = org.json.JSONObject(sp.getString(KEY, "{}")!!)
        DanceScene(

            fotka = j.optString("fotka").takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() },
            hudba = j.optString("hudba").takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() },
            hudbaSekund = j.optDouble("hudbaSekund", 0.0).toFloat(),
            kvalita = runCatching { DanceKvalita.valueOf(j.optString("kvalita")) }
                .getOrDefault(DanceKvalita.RYCHLE),
            styl = runCatching { DanceStyl.valueOf(j.optString("styl")) }
                .getOrDefault(DanceStyl.LATINA),
            rozsah = runCatching { DanceRozsah.valueOf(j.optString("rozsah")) }
                .getOrDefault(DanceRozsah.STREDNI),
            sekundy = j.optInt("sekundy", DanceScene.SEKUND_NA_USEK)
                .coerceIn(DanceScene.DELKY.first(), DanceScene.DELKY.last()),
            popis = j.optString("popis"),
        )
    }.getOrDefault(DanceScene())

    fun save(s: DanceScene) {
        sp.edit().putString(
            KEY,
            org.json.JSONObject()
                .put("fotka", s.fotka?.absolutePath ?: "")
                .put("hudba", s.hudba?.absolutePath ?: "")
                .put("hudbaSekund", s.hudbaSekund.toDouble())
                .put("kvalita", s.kvalita.name)
                .put("styl", s.styl.name)
                .put("rozsah", s.rozsah.name)
                .put("sekundy", s.sekundy)
                .put("popis", s.popis)
                .toString()
        ).apply()
    }

    private companion object { const val KEY = "danceScene" }
}
