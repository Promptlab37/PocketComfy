package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.UpscaleScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object SmartUpscaleBuilder {

    const val N_IMAGE = "1"
    const val N_PLANOVAC = "1217"
    const val N_DIREKTOR = "1218"
    const val N_STYL = "1246"
    const val N_VYBER = "1221"
    const val N_GEN_TEXT = "q10"
    const val N_GEN_SAMPLER = "q20"
    const val N_SAVE = "32"

    val NASOBKY = listOf(1.5f, 2f, 3f, 4f)

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_smart_upscale").also { cached = it }

    fun build(scene: UpscaleScene, seed: Long, images: List<String>): JSONObject =
        build(template(), scene, seed, images)

    fun build(template: String, scene: UpscaleScene, seed: Long, images: List<String>): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_PLANOVAC).put("scale_factor", scene.chytreNasobek.toString().toDouble())
        wf.inputs(N_DIREKTOR).put("base_seed", seed)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun jeChytre(classes: Map<String, String>): Boolean =
        classes.containsValue("SmartUpscaledTilePlanner")

    fun stageForClass(cls: String?): Stage? = when (cls) {
        "LoadImage", "SmartUpscaledTilePlanner" -> Stage.REFERENCES
        "SmartCachedTextGenerate", "SmartCachedTilePromptGenerator", "SmartTileJobDirector",
        "SmartUnifiedPromptGuidance" -> Stage.ENCODING
        "UNETLoader", "CLIPLoader", "VAELoader", "QwenImage21Cache" -> Stage.MODELS

        "SmartSamplerTileSelector", "TextEncodeQwenImage21", "KSampler", "VAEDecode",
        "SmartTileColorMatch" -> Stage.SAMPLING
        "SmartTileFinalizer", "SaveImage" -> Stage.MUXING
        else -> null
    }

    fun rangeForClass(cls: String?): Pair<Float, Float>? = when (stageForClass(cls)) {
        Stage.REFERENCES -> 0.00f to 0.05f
        Stage.ENCODING -> 0.05f to 0.35f
        Stage.MODELS -> 0.35f to 0.40f
        Stage.SAMPLING -> 0.40f to 0.94f
        Stage.MUXING -> 0.94f to 0.99f
        else -> null
    }

    fun reportsSteps(cls: String?): Boolean = false
}
