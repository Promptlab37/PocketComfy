package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONObject
import java.io.File

class Model3dStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "model3d").apply { mkdirs() }

    fun imageFile(): File = File(dir(), "predloha.jpg")

    fun pohledFile(slot: String): File = File(dir(), "pohled_$slot.jpg")

    fun save(s: Model3dScene) {
        sp.edit().putString(
            "model3dScene",
            JSONObject()
                .put("hasImage", s.source != null)
                .put("kvalita", s.kvalita.name)
                .put("motor", s.motor.name)
                .put("detail", s.detail)
                .put("textura", s.textura)
                .put("pohledy", org.json.JSONArray(s.pohledy.keys.toList()))
                .toString()
        ).apply()
    }

    fun load(): Model3dScene {
        val raw = sp.getString("model3dScene", "") ?: ""
        if (raw.isBlank()) return Model3dScene()
        return runCatching {
            val root = JSONObject(raw)
            val f = imageFile().takeIf { root.optBoolean("hasImage") && it.exists() }
            Model3dScene(
                source = f,
                thumb = f?.let { ImageUtils.loadFileThumb(it) },
                kvalita = Model3dKvalita.entries
                    .firstOrNull { it.name == root.optString("kvalita") } ?: Model3dKvalita.PBR,
                motor = Model3dMotor.entries
                    .firstOrNull { it.name == root.optString("motor") } ?: Model3dMotor.TRELLIS,

                detail = root.optInt("detail", 1024)
                    .takeIf { it in Model3dScene.DETAILY } ?: 1024,
                textura = root.optInt("textura", 2048)
                    .takeIf { it in Model3dScene.TEXTURY } ?: 2048,
                pohledy = (0 until (root.optJSONArray("pohledy")?.length() ?: 0))
                    .map { root.getJSONArray("pohledy").getString(it) }
                    .filter { it in Model3dScene.POHLEDY }
                    .mapNotNull { slot -> pohledFile(slot).takeIf { it.exists() }?.let { f -> slot to LongMmRef(f, ImageUtils.loadFileThumb(f)) } }
                    .toMap(),
            )
        }.getOrDefault(Model3dScene())
    }
}
