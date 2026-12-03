package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.AnimateScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object AnimateBuilder {

    const val N_FOTKA = "900"
    const val N_VIDEO = "901"

    const val N_ZADANI = "582"

    const val N_POHYB = "585"

    const val N_PLATNO = "600"
    const val N_SEED = "597"
    const val N_ULOZ = "911"

    const val STEPS = 6

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_wan_animate2").also { cached = it }

    fun build(scene: AnimateScene, seed: Long, fotka: String, video: String): JSONObject =
        build(template(), scene, seed, fotka, video)

    fun build(
        template: String, scene: AnimateScene, seed: Long, fotka: String, video: String,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_FOTKA).put("image", fotka)
        wf.inputs(N_VIDEO).put("file", video)
        wf.inputs(N_ZADANI).put("text", scene.zadani)
        wf.inputs(N_POHYB).put("text", scene.pohyb.trim())
        wf.inputs(N_SEED).put("noise_seed", seed)
        wf.inputs(N_PLATNO).put("resize_type.width", scene.sirka)
        wf.inputs(N_PLATNO).put("resize_type.height", scene.vyska)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader",
        "CLIPVisionLoader", "ModelSamplingSD3", "WanAnimate2Cache" -> Stage.MODELS
        "LoadImage", "LoadVideo", "GetVideoComponents", "ResizeImageMaskNode",
        "GetImageSize", "ImageFromBatch", "CLIPVisionEncode" -> Stage.REFERENCES
        "CLIPTextEncode", "WanAnimate2ToVideo", "BasicScheduler", "KSamplerSelect",
        "PrimitiveInt", "ComfyMathExpression" -> Stage.ENCODING
        "SamplerCustom" -> Stage.SAMPLING
        "VAEDecode", "RebatchImages", "CreateVideo", "SaveVideo" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.14f
        Stage.ENCODING -> 0.14f to 0.20f
        Stage.SAMPLING -> 0.20f to 0.90f
        else -> 0.90f to 1.00f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "SamplerCustom"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
