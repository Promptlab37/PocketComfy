package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.DanceScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object DanceBuilder {

    const val N_FOTKA = "900"

    const val N_HUDBA = "901"

    const val N_DELKA = "494"

    const val N_STYL = "685"

    const val N_ROZSAH = "686"

    const val N_POPIS = "631"

    const val N_USEKY = "670"

    const val N_SEED = "654"

    val N_ROZMERY = listOf("640", "647", "668")

    const val N_ULOZ_NAHLED = "910"
    const val N_ULOZ = "911"

    const val STEPS = 12

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_dance_wan").also { cached = it }

    fun build(scene: DanceScene, seed: Long, fotka: String, hudba: String): JSONObject =
        build(template(), scene, seed, fotka, hudba)

    fun build(
        template: String, scene: DanceScene, seed: Long, fotka: String, hudba: String,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_FOTKA).put("image", fotka)
        wf.inputs(N_HUDBA).put("audio", hudba)

        wf.inputs(N_DELKA).put("duration", scene.sekundy.toDouble())
        wf.inputs(N_USEKY).put("num_segments", scene.useku)

        wf.inputs(N_STYL).put("replace", scene.styl.zadani)
        wf.inputs(N_ROZSAH).put("replace", scene.rozsah.zadani)
        wf.inputs(N_POPIS).put("value", scene.popis.trim())
        wf.inputs(N_SEED).put("noise_seed", seed)

        N_ROZMERY.forEach { uzel ->
            val ins = wf.inputs(uzel)
            if (ins.has("resize_type.width")) {
                ins.put("resize_type.width", scene.kvalita.sirka)
                ins.put("resize_type.height", scene.kvalita.vyska)
            } else {
                ins.put("width", scene.kvalita.sirka)
                ins.put("height", scene.kvalita.vyska)
            }
        }
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader",
        "CLIPVisionLoader", "ModelSamplingSD3", "SkipLayerGuidanceDiTSimple" -> Stage.MODELS
        "LoadImage", "LoadAudio", "ResizeImageMaskNode", "TrimAudioDuration",
        "CLIPVisionEncode" -> Stage.REFERENCES
        "CLIPTextEncode", "StringReplace", "StringConcatenate", "PrimitiveStringMultiline",
        "ConditioningZeroOut", "WanDancerEncodeAudio", "WanDancerVideo",
        "WanDancerPadKeyframesList", "BasicScheduler", "KSamplerSelect", "RandomNoise",
        "CFGGuider", "PrimitiveInt" -> Stage.ENCODING
        "SamplerCustom", "SamplerCustomAdvanced" -> Stage.SAMPLING
        "VAEDecode", "LatentCutToBatch", "ImageFromBatch", "RebatchImages",
        "CreateVideo", "SaveVideo" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.14f
        Stage.ENCODING -> 0.14f to 0.20f
        Stage.SAMPLING -> 0.20f to 0.90f
        else -> 0.90f to 1.00f
    }

    fun reportsSteps(cls: String?): Boolean =
        cls == "SamplerCustom" || cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
