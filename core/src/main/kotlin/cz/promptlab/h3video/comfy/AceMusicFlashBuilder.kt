package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.MusicPlan
import cz.promptlab.h3video.data.MusicScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONObject

object AceMusicFlashBuilder {

    const val N_CKPT = "1"
    const val N_ABC = "6"
    const val N_MUSIC = "7"
    const val N_LATENT = "8"
    const val N_ZERO = "9"
    const val N_SAMPLER = "10"
    const val N_DECODE = "11"
    const val N_SAVE = "13"

    const val STEPS = 15

    const val CKPT = "ace_music_v1_flash_int8_convrot.safetensors"

    const val MAX_SECONDS = 600

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_ace_music_flash").also { cached = it }

    fun build(scene: MusicScene, seed: Long): JSONObject = build(template(), scene, seed)

    fun build(template: String, scene: MusicScene, seed: Long): JSONObject {
        val wf = JSONObject(template)

        val delka = scene.delka.coerceAtMost(MAX_SECONDS).toDouble()

        wf.inputs(N_MUSIC).apply {
            put("caption", scene.styl)
            put("lyrics", scene.text)
            put("duration", delka)
            put("seed", seed)
        }

        if (scene.ucinnyPlan == MusicPlan.NONE) {

            wf.inputs(N_MUSIC).apply {
                put("abc", "")
                put("plan_mode.plan", "")
                put("use_abc", false)
            }
            wf.remove(N_ABC)
        } else {
            wf.inputs(N_ABC).apply {
                put("caption", scene.styl)
                put("lyrics", scene.text)
                put("duration", delka)
                put("seed", seed)
            }
        }

        wf.inputs(N_SAMPLER).put("seed", seed)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "CheckpointLoaderSimple" -> Stage.MODELS

        "AceMusicFlashGenerateABC" -> Stage.REFERENCES
        "TextEncodeAceMusicFlash", "EmptyAceMusicFlashLatentAudio",
        "ConditioningZeroOut" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecodeAudio" -> Stage.DECODING
        "SaveAudioMP3" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "CheckpointLoaderSimple" -> 0.00f to 0.08f
        "AceMusicFlashGenerateABC" -> 0.08f to 0.30f
        "TextEncodeAceMusicFlash" -> 0.30f to 0.62f
        "EmptyAceMusicFlashLatentAudio", "ConditioningZeroOut" -> 0.62f to 0.64f
        "KSampler" -> 0.64f to 0.88f
        "VAEDecodeAudio" -> 0.88f to 0.92f
        "SaveAudioMP3" -> 0.92f to 0.94f
        else -> 0.64f to 0.88f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
