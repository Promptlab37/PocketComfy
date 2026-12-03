package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.LtxRezim
import cz.promptlab.h3video.data.LtxScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object Ltx25Builder {

    const val N_OBRAZEK = "452"

    const val N_ZVUK = "460"

    const val N_POPIS = "411"

    const val N_ROZLISENI = "474"

    const val N_FPS = "422"

    const val N_DELKA = "436"
    const val N_NOISE_1 = "433"
    const val N_NOISE_2 = "442"

    const val N_SEKUNDY = "481"

    const val N_CLIP = "418"

    const val STEPS = 11

    private val cached = mutableMapOf<LtxRezim, String>()

    private fun zdroj(rezim: LtxRezim): String = when (rezim) {
        LtxRezim.TEXT -> "workflow_ltx25_t2v"
        LtxRezim.OBRAZEK -> "workflow_ltx25_i2v"
        LtxRezim.ZVUK -> "workflow_ltx25_audio"
    }

    private fun template(rezim: LtxRezim): String = cached.getOrPut(rezim) {
        ZdrojeRegistr.text(zdroj(rezim))
    }

    fun build(scene: LtxScene, seed: Long, obrazek: String, zvuk: String): JSONObject =
        build(template(scene.rezim), scene, seed, obrazek, zvuk)

    fun build(
        template: String, scene: LtxScene, seed: Long, obrazek: String, zvuk: String,
    ): JSONObject {
        val wf = JSONObject(template)

        if (scene.rezim.chceObrazek) wf.inputs(N_OBRAZEK).put("image", obrazek)
        if (scene.rezim == LtxRezim.ZVUK) {
            wf.inputs(N_ZVUK).apply {
                put("audio", zvuk)
                put("start_time", 0.0)

                put("duration", 0.0)
            }
        } else {

            wf.inputs(N_SEKUNDY).put("value", scene.sekundy.toDouble())
        }
        wf.inputs(N_POPIS).put("text", scene.popis)
        wf.inputs(N_ROZLISENI).put("aspect_ratio", scene.pomer.hodnota)
        wf.inputs(N_FPS).put("value", LtxScene.FPS)

        zapojLory(wf, scene.vsechnyLory)

        wf.inputs(N_NOISE_1).put("noise_seed", seed)

        wf.inputs(N_NOISE_2).put("noise_seed", druhySeed(seed))
        return wf
    }

    fun druhySeed(seed: Long): Long = (seed % 999_999_999_937L) + 1

    const val N_UNET = "410"

    const val N_LORA = "990"

    fun zapojLoru(wf: JSONObject, lora: cz.promptlab.h3video.data.EditLora) = zapojLory(wf, listOf(lora))

    fun zapojLory(wf: JSONObject, lory: List<cz.promptlab.h3video.data.EditLora>) {
        val vybrane = lory.filter { it.name.isNotBlank() }
        if (vybrane.isEmpty()) return
        val spotrebitele = wf.keys().asSequence().toList().filter { id ->
            wf.getJSONObject(id).getJSONObject("inputs").optJSONArray("model")?.optString(0) == N_UNET
        }
        var predchozi = N_UNET
        vybrane.forEachIndexed { i, lora ->
            val id = (N_LORA.toInt() + i).toString()
            wf.put(
                id,
                JSONObject()
                    .put("class_type", "LoraLoaderModelOnly")
                    .put("_meta", JSONObject().put("title", "LoRA ${lora.name}"))
                    .put(
                        "inputs",
                        JSONObject()
                            .put("model", org.json.JSONArray().put(predchozi).put(0))
                            .put("lora_name", lora.name)
                            .put("strength_model", lora.strength.toDouble()),
                    ),
            )
            predchozi = id
        }
        val naKonec = org.json.JSONArray().put(predchozi).put(0)
        spotrebitele.forEach { id -> wf.getJSONObject(id).getJSONObject("inputs").put("model", naKonec) }
    }

    fun encoderZPredlohy(rezim: LtxRezim): String =
        encoderZPredlohy(template(rezim))

    fun encoderZPredlohy(template: String): String =
        JSONObject(template).getJSONObject(N_CLIP).getJSONObject("inputs")
            .getString("clip_name")

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "LTXVEmptyLatentAudio", "LTXVAudioVAEDecode" -> Stage.ENCODING
        "UNETLoader", "CLIPLoader", "VAELoader", "LatentUpscaleModelLoader",
        "LoraLoaderModelOnly" -> Stage.MODELS
        "LoadImage", "VHS_LoadAudioUpload", "ResizeImageMaskNode",
        "LTXVPreprocess", "ResolutionSelector" -> Stage.REFERENCES
        "CLIPTextEncode", "LTXVConditioning", "LTXVAudioVAEEncode",
        "EmptyLTXVLatentVideo", "LTXVImgToVideoInplace", "LTXVConcatAVLatent",
        "SetLatentNoiseMask", "SolidMask" -> Stage.ENCODING
        "SamplerCustomAdvanced", "LTXVLatentUpsampler" -> Stage.SAMPLING
        "VAEDecodeTiled", "CreateVideo", "SaveVideo" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "UNETLoader", "CLIPLoader", "VAELoader", "LatentUpscaleModelLoader" -> 0.00f to 0.10f
        "LoadImage", "VHS_LoadAudioUpload" -> 0.10f to 0.12f
        "ResizeImageMaskNode", "LTXVPreprocess", "ResolutionSelector" -> 0.12f to 0.15f
        "CLIPTextEncode", "LTXVConditioning" -> 0.15f to 0.18f
        "LTXVAudioVAEEncode", "EmptyLTXVLatentVideo", "LTXVImgToVideoInplace",
        "LTXVConcatAVLatent", "SetLatentNoiseMask", "SolidMask" -> 0.18f to 0.22f

        "LTXVLatentUpsampler" -> 0.60f to 0.64f
        "VAEDecodeTiled" -> 0.90f to 0.95f
        "CreateVideo", "SaveVideo" -> 0.95f to 1.00f
        else -> 0.22f to 0.90f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> = Yue2MusicBuilder.nodeClasses(wf)
}
