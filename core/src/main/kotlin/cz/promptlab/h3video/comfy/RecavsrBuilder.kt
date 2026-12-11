package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONObject

object RecavsrBuilder {

    const val N_VIDEO = "1"
    const val N_UPSCALE = "4"
    const val TRANSFORMER = "transformer_int8_convrot.safetensors"
    val SOUBORY = listOf(TRANSFORMER, "prompt.safetensors", "flashdecoder.safetensors")

    const val NASOBEK_MIN = 2
    const val NASOBEK_MAX = 4

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_recavsr").also { cached = it }

    fun build(scene: AioScene, video: String?): JSONObject = build(template(), scene, video)

    fun build(template: String, scene: AioScene, video: String?): JSONObject {
        val wf = JSONObject(template)
        wf.getJSONObject(N_VIDEO).getJSONObject("inputs").put("file", video.orEmpty())
        wf.getJSONObject(N_UPSCALE).getJSONObject("inputs")
            .put("scale", scene.upscaleMultiplier.coerceIn(NASOBEK_MIN, NASOBEK_MAX).toDouble())
        return wf
    }
}
