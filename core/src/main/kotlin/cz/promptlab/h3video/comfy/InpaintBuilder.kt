package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.InpaintModel
import cz.promptlab.h3video.data.InpaintRezim
import cz.promptlab.h3video.data.InpaintScene
import cz.promptlab.h3video.data.Smer
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object InpaintBuilder {

    const val N_IMAGE = "10"
    const val N_MASK = "11"
    const val N_TEXT = "30"

    const val N_NOISE = "42"
    const val N_SAMPLER = "45"

    const val KLEIN_STEPS = 4
    const val FILL_STEPS = 8
    const val QWEN21_STEPS = 25

    fun stepsFor(model: InpaintModel): Int = when (model) {
        InpaintModel.KLEIN -> KLEIN_STEPS
        InpaintModel.FILL -> FILL_STEPS
        InpaintModel.QWEN21 -> QWEN21_STEPS
    }

    fun zadaniProModel(model: InpaintModel, prompt: String): String {
        val text = prompt.trim()
        if (text.isEmpty()) return text
        return when (model) {
            InpaintModel.FILL -> text
            InpaintModel.KLEIN ->
                "Repaint the masked region of the image so that it shows: $text. " +
                    "Actually change that region — do not return it unchanged. " +
                    "Match the surrounding lighting, perspective and grain, and keep " +
                    "the rest of the image exactly as it is."

            InpaintModel.QWEN21 ->
                "In <image1>, repaint the masked region so that it shows: $text. " +
                    "Apply the change clearly — the region must not come back unchanged. " +
                    "Keep the people, objects and style outside the masked region " +
                    "exactly as they are, and match the surrounding lighting, " +
                    "perspective, focus and grain so the repainted part blends in."
        }
    }

    private val cached = HashMap<InpaintModel, String>()

    private fun template(model: InpaintModel): String = cached.getOrPut(model) {
        val res = when (model) {
            InpaintModel.KLEIN -> "workflow_inpaint_klein"
            InpaintModel.FILL -> "workflow_inpaint_fill"
            InpaintModel.QWEN21 -> "workflow_inpaint_qwen21"
        }
        ZdrojeRegistr.text(res)
    }

    private var cachedRozsireni: String? = null

    private fun templateRozsireni(): String = cachedRozsireni
        ?: ZdrojeRegistr.text("workflow_outpaint_qwen21").also { cachedRozsireni = it }

    const val N_LORA_KLEIN = "5"

    const val N_POPIS = "23"
    const val N_LORA_ROZSIRENI = "5"

    const val N_PLATNO = "15"

    const val ROZSIRENI_MAX = 100

    fun build(model: InpaintModel, prompt: String, seed: Long, images: List<String>,
        lora: String = "", loraSila: Float = 0.9f, sila: Float = 1f,
    ): JSONObject = build(template(model), model, prompt, seed, images, lora, loraSila, sila)

    fun build(
        template: String, model: InpaintModel, prompt: String, seed: Long, images: List<String>,
        lora: String = "", loraSila: Float = 0.9f, sila: Float = 1f,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_MASK).put("image", images.getOrElse(1) { "" })

        wf.inputs(N_TEXT).put(
            if (model == InpaintModel.QWEN21) "prompt" else "text",
            zadaniProModel(model, prompt),
        )
        if (model == InpaintModel.QWEN21) {
            wf.inputs(N_SAMPLER).put("seed", seed)

            if (cz.promptlab.h3video.data.Qwen21Lora.soubor(lora)) zapojLoraQwen21(wf, lora, loraSila)

            wf.inputs(N_SAMPLER).put("denoise", 1.0)
        } else if (model == InpaintModel.KLEIN) {
            wf.inputs(N_NOISE).put("noise_seed", seed)

            if (lora.isNotBlank()) {
                wf.put(
                    N_LORA_KLEIN,
                    JSONObject()
                        .put("class_type", "LoraLoaderModelOnly")
                        .put(
                            "inputs",
                            JSONObject()
                                .put("model", JSONArray().put("1").put(0))
                                .put("lora_name", lora)
                                .put("strength_model", loraSila.toDouble()),
                        )
                        .put("_meta", JSONObject().put("title", "Doplňková LoRA")),
                )
                wf.inputs("43").put("model", JSONArray().put(N_LORA_KLEIN).put(0))
            }
        } else {
            wf.inputs(N_SAMPLER).put("seed", seed)

            wf.inputs(N_SAMPLER).put("denoise", sila.coerceIn(0.1f, 1f).toDouble())

            if (lora.isNotBlank()) {
                wf.inputs("4").put(
                    "lora_2",
                    JSONObject()
                        .put("on", true)
                        .put("lora", lora)
                        .put("strength", loraSila.toDouble()),
                )
            }
        }
        return wf
    }

    const val N_LORA_QWEN21 = "6"

    const val ODSTRANENI_LORA = "Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors"

    const val SPOUSTEC_ODSTRANENI = "Remove the red highlighted object from the scene"

    const val N_LORA_ODSTRANENI = "7"

    fun buildOdstraneni(seed: Long, images: List<String>): JSONObject =
        buildOdstraneni(template(InpaintModel.QWEN21), seed, images)

    fun buildOdstraneni(template: String, seed: Long, images: List<String>): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_MASK).put("image", images.getOrElse(1) { "" })
        wf.inputs(N_TEXT).put("prompt", SPOUSTEC_ODSTRANENI)
        wf.inputs(N_SAMPLER).put("seed", seed).put("denoise", 1.0)
        wf.put(
            N_LORA_ODSTRANENI,
            JSONObject()
                .put("class_type", "LoraLoaderModelOnly")
                .put(
                    "inputs",
                    JSONObject()
                        .put("model", JSONArray().put("1").put(0))
                        .put("lora_name", ODSTRANENI_LORA)
                        .put("strength_model", 1.0),
                )
                .put("_meta", JSONObject().put("title", "Object Remover")),
        )
        wf.inputs("4").put("model", JSONArray().put(N_LORA_ODSTRANENI).put(0))
        wf.getJSONObject("60").getJSONObject("inputs").put("filename_prefix", "PocketRemoveQwen21")
        return wf
    }

    fun zapojLoraQwen21(wf: JSONObject, lora: String, sila: Float) {
        if (lora.isBlank() || sila <= 0f) return
        wf.put(
            N_LORA_QWEN21,
            JSONObject()
                .put("class_type", "LoraLoaderModelOnly")
                .put(
                    "inputs",
                    JSONObject()
                        .put("model", JSONArray().put("1").put(0))
                        .put("lora_name", lora)
                        .put("strength_model", sila.toDouble()),
                )
                .put("_meta", JSONObject().put("title", "Doplňková LoRA")),
        )
        wf.inputs("4").put("model", JSONArray().put(N_LORA_QWEN21).put(0))
    }

    const val SPOUSTEC_ROZSIRENI = "Outpaint the image: replace the solid gray areas with a " +
        "seamless continuation of the scene, keeping the existing picture unchanged."

    const val POPIS_FOTKY = "Write the text-to-image prompt that would generate this exact picture. " +
        "One paragraph of 50 to 90 words. Begin with the medium and style in a few words, such as " +
        "\"Photograph\", \"Smartphone photo\", \"Anime illustration\", \"Oil painting\" or \"3D render\". " +
        "Then describe the subject, the setting, and what fills every part of the frame from edge to " +
        "edge, including the background and the areas near the borders. Include materials, colours, " +
        "lighting, time of day, camera angle and framing. Quote any readable text exactly. Use plain " +
        "factual language; do not start with 'The image' or 'This picture' and do not give opinions. " +
        "Output only the prompt."

    fun zadaniPopisu(prompt: String): String {
        val text = prompt.trim()
        return if (text.isEmpty()) POPIS_FOTKY
        else "$POPIS_FOTKY Also include in the prompt: $text"
    }

    fun okrajPx(rozmer: Int, procent: Int, zvoleny: Boolean): Int =
        if (!zvoleny || rozmer <= 0) 0
        else ((rozmer * procent / 100) / 8) * 8

    fun buildRozsireni(scene: InpaintScene, seed: Long, images: List<String>, sirka: Int, vyska: Int): JSONObject =
        buildRozsireni(templateRozsireni(), scene, seed, images, sirka, vyska)

    fun buildRozsireni(
        template: String, scene: InpaintScene, seed: Long, images: List<String>,
        sirka: Int, vyska: Int,
    ): JSONObject {
        val wf = JSONObject(template)
        val foto = images.getOrElse(0) { "" }
        wf.inputs(N_IMAGE).put("image", foto)
        wf.inputs(N_PLATNO).put("image", foto)
        wf.inputs(N_POPIS).put("prompt", zadaniPopisu(scene.prompt))

        if (cz.promptlab.h3video.data.Qwen21Lora.soubor(scene.lora)) {
            zapojLoraQwen21(wf, scene.lora, scene.loraSila)
            if (wf.has(N_LORA_QWEN21))
                wf.inputs(N_LORA_QWEN21).put("model", JSONArray().put(N_LORA_ROZSIRENI).put(0))
        }
        wf.inputs(N_PLATNO).apply {
            put("pad_top", okrajPx(vyska, scene.procento(Smer.NAHORU), Smer.NAHORU in scene.smery))
            put("pad_bottom", okrajPx(vyska, scene.procento(Smer.DOLU), Smer.DOLU in scene.smery))
            put("pad_left", okrajPx(sirka, scene.procento(Smer.VLEVO), Smer.VLEVO in scene.smery))
            put("pad_right", okrajPx(sirka, scene.procento(Smer.VPRAVO), Smer.VPRAVO in scene.smery))
        }
        wf.inputs(N_SAMPLER).put("seed", seed)
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "CLIPLoader", "DualCLIPLoader", "VAELoader",
        "Power Lora Loader (rgthree)", "LoraLoaderModelOnly",
        "QwenImage21Cache" -> Stage.MODELS
        "LoadImage", "ImageToMask", "InpaintCropImproved", "GetImageSize",
        "VAEEncode", "SetLatentNoiseMask", "AUSBOSS_NODES_LoadImagePad" -> Stage.REFERENCES
        "CLIPTextEncode", "ReferenceLatent", "ConditioningZeroOut", "FluxGuidance",
        "InpaintModelConditioning", "Flux2Scheduler", "KSamplerSelect", "RandomNoise",
        "CFGGuider", "TextEncodeQwenImage21", "TextGenerate", "StringConcatenate" -> Stage.ENCODING
        "KSampler", "SamplerCustomAdvanced" -> Stage.SAMPLING
        "VAEDecode", "InpaintStitchImproved", "SaveImage", "SplitImageWithAlpha",
        "AUSBOSS_NODES_StitchInpaint" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.14f
        Stage.ENCODING -> 0.14f to 0.18f
        Stage.SAMPLING -> 0.18f to 0.84f
        else -> 0.84f to 0.90f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler" || cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
