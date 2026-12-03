package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONObject
import java.io.File

class UpscaleStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "upscale").apply { mkdirs() }

    fun save(s: UpscaleScene) {
        sp.edit().putString(
            "upscaleScene",
            JSONObject()
                .put("source", s.source?.name ?: "")
                .put("grid", s.grid)
                .put("metoda", s.metoda.name)
                .put("dlssNasobek", s.dlssNasobek)
                .put("chytreNasobek", s.chytreNasobek.toDouble())
                .put("dlssStyl", s.dlssStyl.name)
                .put("dlssSila", s.dlssSila.toDouble())
                .put("dlssPlet", s.dlssPlet)
                .put("realSila", s.realSila.toDouble())
                .put("kandinskyNasobek", s.kandinskyNasobek)
                .put("kandinskyKreativita", s.kandinskyKreativita)
                .toString()
        ).apply()
    }

    fun load(): UpscaleScene {
        val raw = sp.getString("upscaleScene", "") ?: ""
        if (raw.isBlank()) return UpscaleScene()
        return runCatching {
            val root = JSONObject(raw)
            val src = root.optString("source").takeIf { it.isNotBlank() }
                ?.let { File(dir(), it) }?.takeIf { it.exists() }
            UpscaleScene(
                source = src,
                thumb = src?.let { ImageUtils.loadFileThumb(it) },
                grid = root.optString("grid").takeIf { it in UpscaleScene.GRIDS } ?: "2x2",
                metoda = UpscaleMetoda.entries
                    .firstOrNull { it.name == root.optString("metoda") } ?: UpscaleMetoda.SEEDVR2,
                chytreNasobek = root.optDouble("chytreNasobek", 2.0).toFloat()
                    .takeIf { it in cz.promptlab.h3video.comfy.SmartUpscaleBuilder.NASOBKY } ?: 2f,
                dlssNasobek = root.optString("dlssNasobek")
                    .takeIf { it in UpscaleScene.DLSS_NASOBKY } ?: "1x",
                dlssStyl = DlssStyl.entries
                    .firstOrNull { it.name == root.optString("dlssStyl") } ?: DlssStyl.PRIROZENY,
                dlssSila = root.optDouble("dlssSila", 1.0).toFloat().coerceIn(0f, 2f),
                dlssPlet = root.optBoolean("dlssPlet", true),
                realSila = root.optDouble("realSila", 1.0).toFloat()
                    .coerceIn(cz.promptlab.h3video.comfy.RealFotoBuilder.SILA_MIN, cz.promptlab.h3video.comfy.RealFotoBuilder.SILA_MAX),
                kandinskyNasobek = root.optString("kandinskyNasobek")
                    .takeIf { it in cz.promptlab.h3video.comfy.KandinskySrBuilder.NASOBKY } ?: "4",
                kandinskyKreativita = root.optInt("kandinskyKreativita", 4)
                    .coerceIn(cz.promptlab.h3video.comfy.KandinskySrBuilder.KREATIVITA_MIN, cz.promptlab.h3video.comfy.KandinskySrBuilder.KREATIVITA_MAX),
            )
        }.getOrDefault(UpscaleScene())
    }
}
