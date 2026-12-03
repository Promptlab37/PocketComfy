package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class AnimateStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "animate").also { it.mkdirs() }

    fun fotkaFile(): File = File(dir(), "postava.png")

    fun load(): AnimateScene = runCatching {
        val j = org.json.JSONObject(sp.getString(KEY, "{}")!!)
        AnimateScene(
            fotka = j.optString("fotka").takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() },
            video = j.optString("video").takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() },
            videoSekund = j.optDouble("videoSekund", 0.0).toFloat(),
            videoSnimku = j.optInt("videoSnimku", 0),
            naVysku = j.optBoolean("naVysku", true),
            postava = j.optString("postava"),
            prostredi = j.optString("prostredi"),
            pohyb = j.optString("pohyb"),
        ).let { s -> if (s.video == null) s.copy(videoSekund = 0f, videoSnimku = 0) else s }
    }.getOrDefault(AnimateScene())

    fun save(s: AnimateScene) {
        sp.edit().putString(
            KEY,
            org.json.JSONObject()
                .put("fotka", s.fotka?.absolutePath ?: "")
                .put("video", s.video?.absolutePath ?: "")
                .put("videoSekund", s.videoSekund.toDouble())
                .put("videoSnimku", s.videoSnimku)
                .put("naVysku", s.naVysku)
                .put("postava", s.postava)
                .put("prostredi", s.prostredi)
                .put("pohyb", s.pohyb)
                .toString()
        ).apply()
    }

    private companion object { const val KEY = "animateScene" }
}
