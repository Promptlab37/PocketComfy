package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.MusicScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object Yue2MusicBuilder {

    const val N_CKPT = "15"
    const val N_ABC = "24"
    const val N_MUSIC = "25"
    const val N_LATENT = "5"
    const val N_ZERO = "18"
    const val N_SAMPLER = "8"
    const val N_DECODE = "9"
    const val N_SAVE = "10"

    const val N_ENCODER = "43"
    const val N_AUDIO = "45"
    const val N_PREPIS = "41"

    const val STEPS = 32

    const val SHEETSAGE = "sheetsage2_bf16.safetensors"

    private var cached: String? = null
    private var cachedCover: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_yue2_music").also { cached = it }

    private fun templateCover(): String = cachedCover ?: ZdrojeRegistr.text("workflow_yue2_cover").also { cachedCover = it }

    fun build(scene: MusicScene, seed: Long, predloha: String = ""): JSONObject =
        if (scene.predelava) buildCover(templateCover(), scene, seed, predloha)
        else build(template(), scene, seed)

    fun buildCover(
        template: String, scene: MusicScene, seed: Long, predloha: String,
    ): JSONObject {
        val wf = JSONObject(template)

        wf.inputs(N_AUDIO).put("audio", predloha)
        wf.inputs(N_ENCODER).put("audio_encoder_name", SHEETSAGE)
        wf.inputs(N_PREPIS).put("mode", scene.predlohaMode)

        wf.inputs(N_MUSIC).apply {
            put("style", scene.styl)
            put("lyrics", scene.text)
            put("seed", seed)
            put("mode", scene.predlohaMode)
            put("max_duration", scene.maxSeconds.toDouble())
        }

        wf.inputs(N_SAMPLER).put("seed", seed)
        return wf
    }

    fun build(template: String, scene: MusicScene, seed: Long): JSONObject {
        val wf = JSONObject(template)

        wf.inputs(N_MUSIC).apply {
            put("style", scene.styl)
            put("lyrics", scene.text)
            put("seed", seed)
            put("mode", scene.plan.mode)

            put("max_duration", scene.maxSeconds.toDouble())
        }

        if (scene.plan.piseNoty) {
            wf.inputs(N_ABC).apply {
                put("style", scene.styl)
                put("lyrics", scene.text)
                put("seed", seed)
                put("mode", scene.plan.mode)
            }
        } else {

            wf.inputs(N_MUSIC).put("abc", "")
            wf.remove(N_ABC)
        }

        wf.inputs(N_SAMPLER).put("seed", seed)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "CheckpointLoaderSimple", "AudioEncoderLoader" -> Stage.MODELS

        "LoadAudio", "SheetSage2AudioToABC" -> Stage.REFERENCES

        "YuE2GenerateABC" -> Stage.REFERENCES
        "YuE2GenerateMusic", "EmptyYuE2LatentAudio",
        "ConditioningZeroOut" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecodeAudio", "SaveAudioMP3" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "CheckpointLoaderSimple", "AudioEncoderLoader" -> 0.00f to 0.08f
        "LoadAudio" -> 0.08f to 0.10f
        "SheetSage2AudioToABC" -> 0.10f to 0.28f
        "YuE2GenerateABC" -> 0.08f to 0.28f
        "YuE2GenerateMusic" -> 0.28f to 0.58f
        "EmptyYuE2LatentAudio", "ConditioningZeroOut" -> 0.58f to 0.60f
        "KSampler" -> 0.60f to 0.86f
        "VAEDecodeAudio" -> 0.86f to 0.90f
        "SaveAudioMP3" -> 0.90f to 0.92f
        else -> 0.60f to 0.86f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
