package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.DlssStyl
import cz.promptlab.h3video.data.UpscaleScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object DlssBuilder {

    const val N_IMAGE = "10"
    const val N_SETTINGS = "20"
    const val N_ENHANCE = "30"
    const val N_SAVE = "40"

    const val MODE_1X = "1x (DLAA / native)"
    const val MODE_15X = "1.5x (Quality)"
    const val MODE_2X = "2x (Performance)"
    const val MODE_3X = "3x (Ultra Performance)"

    const val MAX_LONG_EDGE = 7680
    const val MAX_SHORT_EDGE = 4320

    fun modeFor(nasobek: String): String = when (nasobek) {
        "1.5x" -> MODE_15X
        "2x" -> MODE_2X
        "3x" -> MODE_3X
        else -> MODE_1X
    }

    fun factorFor(nasobek: String): Float = when (nasobek) {
        "1.5x" -> 1.5f
        "2x" -> 2f
        "3x" -> 3f
        else -> 1f
    }

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_dlss_enhance").also { cached = it }

    fun build(scene: UpscaleScene, images: List<String>): JSONObject =
        build(template(), scene, images)

    fun build(template: String, scene: UpscaleScene, images: List<String>): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        val s = wf.inputs(N_SETTINGS)
        s.put("upscaling_mode", modeFor(scene.dlssNasobek))
        s.put("nr_style", scene.dlssStyl.uzel)
        s.put("nr_intensity", scene.dlssSila.toDouble())

        s.put("automatic_mask", scene.dlssPlet)
        s.put("skin_structure_strength", if (scene.dlssPlet) 2.0 else -1.0)

        s.put("motion", "none")
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage? = when (cls) {
        "LoadImage" -> Stage.REFERENCES
        "DLSS5Settings" -> Stage.MODELS
        "DLSS5EnhanceImages", "DLSS5EnhanceVideoFile" -> Stage.SAMPLING
        "SaveImage" -> Stage.MUXING
        else -> null
    }

    fun rangeForClass(cls: String?): Pair<Float, Float>? = when (stageForClass(cls)) {
        Stage.REFERENCES -> 0.00f to 0.06f
        Stage.MODELS -> 0.06f to 0.10f
        Stage.SAMPLING -> 0.10f to 0.86f
        Stage.MUXING -> 0.86f to 0.90f
        else -> null
    }

    fun reportsSteps(cls: String?): Boolean = false

    fun jeDlss(classes: Map<String, String>): Boolean =
        classes.containsValue("DLSS5EnhanceImages")

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
