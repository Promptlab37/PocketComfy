package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.UpscaleScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONObject

object KandinskySrBuilder {

    const val N_IMAGE = "10"
    const val N_UPSCALE = "30"

    val NASOBKY = listOf("2", "4")
    const val KREATIVITA_MIN = 0
    const val KREATIVITA_MAX = 8
    const val KREATIVITA_VYCHOZI = 4

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_kandinsky_sr").also { cached = it }

    fun build(scene: UpscaleScene, images: List<String>): JSONObject = build(template(), scene, images)

    fun build(template: String, scene: UpscaleScene, images: List<String>): JSONObject {
        val wf = JSONObject(template)
        wf.getJSONObject(N_IMAGE).getJSONObject("inputs").put("image", images.getOrElse(0) { "" })
        val u = wf.getJSONObject(N_UPSCALE).getJSONObject("inputs")
        u.put("upscale_factor", scene.kandinskyNasobek.takeIf { it in NASOBKY } ?: "4")
        u.put("creativity", scene.kandinskyKreativita.coerceIn(KREATIVITA_MIN, KREATIVITA_MAX))
        return wf
    }

    fun stageForClass(cls: String?): Stage? = when (cls) {
        "KandinskySRModelLoader" -> Stage.MODELS
        "KandinskySRUpscale" -> Stage.SAMPLING
        else -> null
    }

    fun rangeForClass(cls: String?): Pair<Float, Float>? = when (cls) {
        "KandinskySRModelLoader" -> 0.06f to 0.25f
        "KandinskySRUpscale" -> 0.25f to 0.92f
        else -> null
    }
}
