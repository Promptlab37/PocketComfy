package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.ImageEditScene
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object KleinEditBuilder {

    const val N_UNET = "1"
    const val N_CLIP = "2"
    const val N_VAE = "3"
    const val N_IMAGE = "20"
    const val N_SCALE = "21"
    const val N_SIZE = "22"
    const val N_ENCODE = "23"
    const val N_TEXT = "30"
    const val N_ZERO = "32"
    const val N_REF_POS = "33"
    const val N_REF_NEG = "34"
    const val N_LATENT = "10"
    const val N_SCHEDULER = "40"
    const val N_NOISE = "42"
    const val N_GUIDER = "43"
    const val N_SAMPLER = "44"
    const val N_SAVE = "60"

    const val N_IMAGE2 = "25"
    const val N_SCALE2 = "26"
    const val N_ENCODE2 = "27"
    const val N_REF_POS2 = "35"
    const val N_REF_NEG2 = "36"

    const val STEPS = 4

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_flux2_klein_edit").also { cached = it }

    fun build(scene: ImageEditScene, seed: Long, images: List<String>): JSONObject =
        build(template(), scene, seed, images)

    fun build(
        template: String,
        scene: ImageEditScene,
        seed: Long,
        images: List<String>,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_TEXT).put("text", scene.prompt.trim())
        wf.inputs(N_NOISE).put("noise_seed", seed)

        val druha = images.getOrNull(1)
        if (!druha.isNullOrBlank()) {
            wf.put(
                N_IMAGE2,
                node("LoadImage", "Druha predloha", JSONObject().put("image", druha)),
            )
            wf.put(
                N_SCALE2,
                node(
                    "ImageScaleToTotalPixels", "Srovnat druhou na 1 MP",
                    JSONObject()
                        .put("image", link(N_IMAGE2))
                        .put("upscale_method", "lanczos")
                        .put("megapixels", 1.0)
                        .put("resolution_steps", 1),
                ),
            )
            wf.put(
                N_ENCODE2,
                node(
                    "VAEEncode", "Druha predloha do latentu",
                    JSONObject().put("pixels", link(N_SCALE2)).put("vae", link(N_VAE)),
                ),
            )
            wf.put(
                N_REF_POS2,
                node(
                    "ReferenceLatent", "Druha predloha k zadani",
                    JSONObject().put("conditioning", link(N_REF_POS)).put("latent", link(N_ENCODE2)),
                ),
            )
            wf.put(
                N_REF_NEG2,
                node(
                    "ReferenceLatent", "Druha predloha k negativu",
                    JSONObject().put("conditioning", link(N_REF_NEG)).put("latent", link(N_ENCODE2)),
                ),
            )
            wf.inputs(N_GUIDER).put("positive", link(N_REF_POS2))
            wf.inputs(N_GUIDER).put("negative", link(N_REF_NEG2))
        }
        EditLoraBuilder.attach(wf, scene, N_GUIDER)
        return wf
    }

    private fun node(trida: String, titulek: String, vstupy: JSONObject): JSONObject =
        JSONObject()
            .put("class_type", trida)
            .put("inputs", vstupy)
            .put("_meta", JSONObject().put("title", titulek))

    private fun link(id: String, slot: Int = 0): JSONArray = JSONArray().put(id).put(slot)

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "CLIPLoader", "VAELoader", "LoraLoaderModelOnly" -> Stage.MODELS
        "LoadImage", "ImageScaleToTotalPixels", "GetImageSize", "VAEEncode" -> Stage.REFERENCES
        "CLIPTextEncode", "ConditioningZeroOut", "ReferenceLatent",
        "EmptyFlux2LatentImage", "Flux2Scheduler", "KSamplerSelect", "RandomNoise",
        "CFGGuider" -> Stage.ENCODING
        "SamplerCustomAdvanced" -> Stage.SAMPLING
        "VAEDecode" -> Stage.DECODING
        "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.18f
        Stage.ENCODING -> 0.18f to 0.26f
        Stage.SAMPLING -> 0.26f to 0.90f
        Stage.DECODING -> 0.90f to 0.96f
        else -> 0.96f to 1.00f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
