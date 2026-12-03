package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.UpscaleScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONObject

object RealFotoBuilder {

    const val N_IMAGE = "10"
    const val N_OPTIKA = "30"

    val SKALOVANE = listOf(
        "lens_distortion", "haze_strength", "lift_blacks", "dof_intensity", "light_wrap_strength",
        "promist_strength", "halation_strength", "chromatic_aberration", "vignette_intensity",
        "grain_power", "highlight_rolloff",
    )

    const val SILA_MIN = 0.5f
    const val SILA_MAX = 2f

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_realfoto").also { cached = it }

    fun build(scene: UpscaleScene, images: List<String>): JSONObject = build(template(), scene, images)

    fun build(template: String, scene: UpscaleScene, images: List<String>): JSONObject {
        val wf = JSONObject(template)
        wf.getJSONObject(N_IMAGE).getJSONObject("inputs").put("image", images.getOrElse(0) { "" })
        val sila = scene.realSila.coerceIn(SILA_MIN, SILA_MAX).toDouble()
        val o = wf.getJSONObject(N_OPTIKA).getJSONObject("inputs")
        for (k in SKALOVANE) if (o.has(k)) o.put(k, o.getDouble(k) * sila)
        return wf
    }

    fun stageForClass(cls: String?): Stage? = when (cls) {
        "LoadDA3Model" -> Stage.MODELS
        "DA3Inference", "DA3Render", "ImageInvert", "OpticalRealism" -> Stage.SAMPLING
        else -> null
    }

    fun rangeForClass(cls: String?): Pair<Float, Float>? = when (cls) {
        "LoadDA3Model" -> 0.06f to 0.20f
        "DA3Inference" -> 0.20f to 0.55f
        "DA3Render", "ImageInvert" -> 0.55f to 0.60f
        "OpticalRealism" -> 0.60f to 0.86f
        else -> null
    }
}
