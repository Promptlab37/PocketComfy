package cz.promptlab.h3video.comfy

import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object FaceSwapBuilder {

    const val N_UNET = "340"
    const val N_TARGET = "239"
    const val N_FACE = "240"
    const val N_MASK = "244"
    const val N_LORA = "337"
    const val N_CROP = "420"
    const val N_STITCH = "421"
    const val N_SAMPLER = "346"
    const val N_SAVE = "413"

    const val STEPS = 12

    const val Q_CIL = "470"
    const val Q_HLAVA = "475"
    const val Q_SAMPLER = "490"
    const val STEPS_QWEN = 8
    const val TRIDA_QWEN = "TextEncodeQwenImage21"
    const val Q_ZADANI = "496"

    const val ZADANI_QWEN = "head_swap: start with <image1> as the base image, keeping its lighting, environment, and background. remove the head from <image1> completely and replace it with the head from <image2>, strictly preserving the hair, eye color, nose structure from <image2>. copy the direction of the eye, head rotation, micro expressions from <image1>, high quality, sharp details, 4k"

    const val LORA_TELO = "bfs_body_swap_v1.0_qwen_2.1.safetensors"
    const val Q_LORA = "493"
    const val Q_REF = "478"
    const val Q_LATENT = "486"

    const val ZADANI_TELO = "body_swap: start with <image1> as the base image, keeping its lighting, environment, and background. replace the body from <image1> with the body from <image2>, strictly preserving the clothing, body shape and proportions from <image2>. strictly replicate the exact pose, arm positions, leg positions, hand gestures, head rotation, eye direction and micro expressions from <image1>"

    const val TELO_REF_MP = 0.59

    private fun naTelo(wf: JSONObject) {
        wf.inputs(Q_LORA).put("lora_name", LORA_TELO).put("strength_model", 1.0)
        wf.inputs(Q_ZADANI).put("prompt", ZADANI_TELO)
        wf.put(Q_REF, JSONObject()
            .put("class_type", "ImageScaleToTotalPixels")
            .put("inputs", JSONObject()
                .put("image", org.json.JSONArray().put(Q_HLAVA).put(0))
                .put("upscale_method", "lanczos")
                .put("megapixels", TELO_REF_MP)
                .put("resolution_steps", 32))
            .put("_meta", JSONObject().put("title", "Reference postavy 0,59 MP")))
        wf.remove(Q_LATENT)
        wf.inputs(Q_SAMPLER).put("latent_image", org.json.JSONArray().put(Q_ZADANI).put(2))
        wf.getJSONObject("461").getJSONObject("inputs").put("filename_prefix", "H3Video_qwen21_bodyswap")
    }

    fun kroky(motor: cz.promptlab.h3video.data.SwapMotor): Int =
        if (motor == cz.promptlab.h3video.data.SwapMotor.QWEN21) STEPS_QWEN else STEPS

    fun jeQwen(nodeClasses: Map<String, String>): Boolean = nodeClasses.containsValue(TRIDA_QWEN)

    private var cached: String? = null
    private var cachedQwen: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_ace_faceswap").also { cached = it }

    private fun templateQwen(): String = cachedQwen ?: ZdrojeRegistr.text("workflow_qwen21_faceswap").also { cachedQwen = it }

    fun build(motor: cz.promptlab.h3video.data.SwapMotor, seed: Long, images: List<String>,
        telo: Boolean = false,
    ): JSONObject =
        if (motor == cz.promptlab.h3video.data.SwapMotor.QWEN21) buildQwen(templateQwen(), seed, images, telo)
        else build(template(), seed, images)

    fun buildQwen(template: String, seed: Long, images: List<String>, telo: Boolean = false): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(Q_CIL).put("image", images.getOrElse(0) { "" })
        wf.inputs(Q_HLAVA).put("image", images.getOrElse(1) { "" })
        wf.inputs(Q_SAMPLER).put("seed", seed)
        wf.inputs(Q_ZADANI).put("prompt", ZADANI_QWEN)
        if (telo) naTelo(wf)
        return wf
    }

    fun build(template: String, seed: Long, images: List<String>): JSONObject {
        val wf = JSONObject(template)

        wf.inputs("343").put("text", "Retain face. ")
        wf.inputs(N_TARGET).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_FACE).put("image", images.getOrElse(1) { "" })
        wf.inputs(N_MASK).put("image", images.getOrElse(2) { "" })
        wf.inputs(N_SAMPLER).put("seed", seed)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "DualCLIPLoader", "VAELoader", "CLIPLoader", "LoraLoaderModelOnly",
        "QwenImage21Cache", "Power Lora Loader (rgthree)" -> Stage.MODELS
        "LoadImage", "InpaintCropImproved", "ImageResize+", "ImageConcanate",
        "EmptyImage", "ResizeMask", "MaskToImage", "ImageToMask",
        "ImpactGaussianBlurMask", "ResolutionSelector", "ImageResizeKJv2",
        "ImageScaleToTotalPixels" -> Stage.REFERENCES
        "CLIPTextEncode", "FluxGuidance", "ConditioningZeroOut",
        "InpaintModelConditioning", TRIDA_QWEN, "EmptyLatentImage" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecode", "ImageCrop", "InpaintStitchImproved", "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.14f
        Stage.ENCODING -> 0.14f to 0.18f
        Stage.SAMPLING -> 0.18f to 0.84f
        else -> 0.84f to 0.90f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
