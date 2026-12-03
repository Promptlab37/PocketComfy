package cz.promptlab.h3video.comfy

import org.json.JSONObject

object EditFaze {

    const val STEPS = 12

    fun stageForClass(cls: String?): Stage = when (cls) {
        "CLIPLoader", "UNETLoader", "VAELoader", "LoraLoaderModelOnly" -> Stage.MODELS
        "LoadImage", "VAEEncode" -> Stage.REFERENCES
        "EmptySD3LatentImage" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecode" -> Stage.DECODING
        "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "CLIPLoader", "UNETLoader", "VAELoader" -> 0.00f to 0.04f
        "LoraLoaderModelOnly" -> 0.04f to 0.06f
        "LoadImage", "VAEEncode" -> 0.06f to 0.09f
        "EmptySD3LatentImage" -> 0.09f to 0.12f
        "KSampler" -> 0.12f to 0.86f
        "VAEDecode" -> 0.86f to 0.89f
        "SaveImage" -> 0.89f to 0.90f
        else -> 0.12f to 0.86f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
