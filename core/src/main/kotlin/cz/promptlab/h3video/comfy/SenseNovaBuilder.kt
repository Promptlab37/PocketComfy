package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONArray
import org.json.JSONObject

object SenseNovaBuilder {

    const val CKPT = "sensenova_u1.6_8b_mot_int8_convrot.safetensors"
    const val LORA_TURBO = "sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors"
    const val PE_T2I = "qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors"
    const val PE_I2I = "qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors"

    const val KROKY_KVALITA = 50
    const val KROKY_TURBO = 8

    const val MEGAPIXELY = 4.0
    const val NASOBEK = 32

    const val MAX_PREDLOH = 3

    const val N_SEED = "7"
    const val N_SAVE = "24"
    const val N_TURBO = "34"
    const val N_PLATNO = "42"
    const val N_TEXTGEN = "57"
    const val N_PE = "60"
    const val N_ZADANI = "64"
    const val N_SAMPLER = "67"
    const val N_SAMOOPRAVA = "75"
    const val N_REF = "29"
    const val N_FOTKA = "79"
    const val N_ZMENSIT = "80"
    const val N_NASOBEK = "81"

    data class Volby(
        val turbo: Boolean = false, val vylepsit: Boolean = true, val samooprava: Boolean = true,
        val odvazanyPe: String? = null,
    )

    const val N_PE_CLIP = "55"
    const val N_PREKLAD = "58"

    fun kroky(turbo: Boolean): Int = if (turbo) KROKY_TURBO else KROKY_KVALITA

    fun rozmery(aspect: Aspect): Pair<Int, Int> {
        val celkem = MEGAPIXELY * 1024 * 1024
        val meritko = Math.sqrt(celkem / (aspect.w * aspect.h))
        fun zaokr(v: Double) = (Math.round(v / NASOBEK) * NASOBEK).toInt()
        return zaokr(aspect.w * meritko) to zaokr(aspect.h * meritko)
    }

    private fun JSONObject.vstupy(id: String): JSONObject = getJSONObject(id).getJSONObject("inputs")
    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)

    private fun spolecne(wf: JSONObject, zadani: String, seed: Long, v: Volby) {
        wf.vstupy(N_ZADANI).put("value", zadani)
        wf.vstupy(N_TURBO).put("value", v.turbo)
        wf.vstupy(N_PE).put("value", v.vylepsit)
        wf.vstupy(N_SAMOOPRAVA).put("value", v.samooprava)
        if (v.vylepsit && !v.odvazanyPe.isNullOrBlank()) {
            wf.vstupy(N_PE_CLIP).put("clip_name", v.odvazanyPe)
            wf.put(N_PREKLAD, JSONObject().put("class_type", "TextGenerateV2")
                .put("_meta", JSONObject().put("title", "Překlad zadání"))
                .put("inputs", JSONObject()
                    .put("clip", link(N_PE_CLIP)).put("prompt", link(N_ZADANI)).put("max_length", 1024)
                    .put("sampling_mode", "off").put("thinking", false).put("use_default_template", true)
                    .put("mtp", "auto").put("system_prompt", H3ImagePe.SYSTEM_PREKLAD)))
            wf.vstupy(N_TEXTGEN).put("prompt", link(N_PREKLAD))
        }
        wf.vstupy(N_SEED).put("value", seed and 0x7FFF_FFFF_FFFFL)
        wf.vstupy(N_TEXTGEN).put("sampling_mode.seed", seed and 0x7FFF_FFFFL)

        val s = wf.vstupy(N_SAMPLER)
        if (s.opt("seed") !is JSONArray) s.put("seed", seed and 0x7FFF_FFFF_FFFFL)
    }

    fun t2i(zadani: String, aspect: Aspect, seed: Long, v: Volby): JSONObject =
        t2i(ZdrojeRegistr.text("workflow_sensenova_t2i"), zadani, aspect, seed, v)

    fun t2i(sablona: String, zadani: String, aspect: Aspect, seed: Long, v: Volby): JSONObject {
        val wf = JSONObject(sablona)
        spolecne(wf, zadani, seed, v)
        wf.vstupy(N_PLATNO).put("aspect_ratio", aspect.comfyValue)
        return wf
    }

    fun edit(zadani: String, obrazky: List<String>, seed: Long, v: Volby): JSONObject =
        edit(ZdrojeRegistr.text("workflow_sensenova_edit"), zadani, obrazky, seed, v)

    fun edit(sablona: String, zadani: String, obrazky: List<String>, seed: Long, v: Volby): JSONObject {
        val wf = JSONObject(sablona)
        spolecne(wf, zadani, seed, v)
        val jmena = obrazky.filter { it.isNotBlank() }
        wf.vstupy(N_FOTKA).put("image", jmena.firstOrNull() ?: "")
        jmena.drop(1).take(MAX_PREDLOH).forEachIndexed { i, jmeno ->
            val k = i + 2
            val load = "${900 + k}"; val zm = "${910 + k}"; val nas = "${920 + k}"
            wf.put(load, JSONObject().put("class_type", "LoadImage")
                .put("_meta", JSONObject().put("title", "Předloha $k")).put("inputs", JSONObject().put("image", jmeno)))
            wf.put(zm, JSONObject(wf.getJSONObject(N_ZMENSIT).toString()).also { it.getJSONObject("inputs").put("input", link(load)) })
            wf.put(nas, JSONObject(wf.getJSONObject(N_NASOBEK).toString()).also { it.getJSONObject("inputs").put("input", link(zm)) })
            wf.vstupy(N_REF).put("images.image_$k", link(nas))
            wf.vstupy(N_TEXTGEN).put("images.image$k", link(nas))
        }
        return wf
    }

    fun stageForClass(cls: String?): Stage = when (cls) {
        "CheckpointLoaderSimple", "LoraLoaderModelOnly", "CLIPLoader" -> Stage.MODELS
        "TextGenerateV2", "CLIPTextEncode", "HiDreamO1ReferenceImages", "SenseNovaConditioning",
        "EmptyHiDreamO1LatentImage", "LoadImage", "ResizeImageMaskNode" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecode", "SenseNovaInterleaveDecode", "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.ENCODING -> 0.10f to 0.20f
        Stage.SAMPLING -> 0.20f to 0.92f
        Stage.MUXING -> 0.92f to 0.98f
        else -> 0.20f to 0.92f
    }

    fun jeGraf(wf: JSONObject): Boolean = wf.keys().asSequence().any {
        wf.optJSONObject(it)?.optString("class_type") == "SenseNovaConditioning"
    }
}
