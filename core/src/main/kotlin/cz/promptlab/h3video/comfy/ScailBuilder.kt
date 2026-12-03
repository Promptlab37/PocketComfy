package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.UpravaScene
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object ScailBuilder {

    const val N_FOTKA = "900"
    const val N_VIDEO = "901"
    const val N_POPIS = "363"
    const val N_KOHO_VIDEO = "348"
    const val N_KOHO_FOTKA = "365"
    const val N_SEED = "333"
    const val N_PLATNO = "324"
    const val N_ULOZ = "911"

    const val STEPS = 6

    const val KRATSI = 512
    const val DELSI = 896

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_scail_postava").also { cached = it }

    fun build(scene: UpravaScene, seed: Long, fotka: String, video: String): JSONObject =
        build(template(), scene, seed, fotka, video)

    fun build(template: String, scene: UpravaScene, seed: Long, fotka: String, video: String): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_FOTKA).put("image", fotka)
        wf.inputs(N_VIDEO).put("file", video)
        wf.inputs(N_POPIS).put("text", scene.popis.trim())
        val koho = scene.kohoVymenit.trim().ifEmpty { UpravaScene.KOHO_VYCHOZI }
        wf.inputs(N_KOHO_VIDEO).put("text", koho)
        wf.inputs(N_KOHO_FOTKA).put("text", koho)
        wf.inputs(N_SEED).put("noise_seed", seed)
        wf.inputs(N_PLATNO).put("resize_type.width", if (scene.naVysku) KRATSI else DELSI)
        wf.inputs(N_PLATNO).put("resize_type.height", if (scene.naVysku) DELSI else KRATSI)

        if (scene.postavaOrez) {
            wf.put(N_OREZ, JSONObject()
                .put("class_type", "Video Slice")
                .put("inputs", JSONObject()
                    .put("video", org.json.JSONArray().put(N_VIDEO).put(0))
                    .put("start_time", scene.postavaZacatek.toDouble())
                    .put("duration", scene.postavaDelka.toDouble())
                    .put("strict_duration", false))
                .put("_meta", JSONObject().put("title", "Zkrácení videa")))
            wf.keys().asSequence().toList().filter { it != N_OREZ }.forEach { id ->
                val ins = wf.getJSONObject(id).optJSONObject("inputs") ?: return@forEach
                ins.keys().asSequence().toList().forEach { k ->
                    val v = ins.opt(k)
                    if (v is org.json.JSONArray && v.length() == 2 && v.opt(0) == N_VIDEO) {
                        ins.put(k, org.json.JSONArray().put(N_OREZ).put(v.getInt(1)))
                    }
                }
            }
        }
        return wf
    }

    const val N_OREZ = "912"

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader", "CLIPVisionLoader",
        "CheckpointLoaderSimple", "ModelSamplingSD3" -> Stage.MODELS
        "LoadImage", "LoadVideo", "GetVideoComponents", "ResizeImageMaskNode", "GetImageSize",
        "ImageFromBatch", "CLIPVisionEncode", "SAM3_VideoTrack", "SCAIL2ColoredMask" -> Stage.REFERENCES
        "CLIPTextEncode", "WanSCAILToVideo", "BasicScheduler", "KSamplerSelect",
        "ComfyMathExpression" -> Stage.ENCODING
        "SamplerCustom" -> Stage.SAMPLING
        "VAEDecode", "ColorTransfer", "RebatchImages", "TrimAudioDuration", "CreateVideo", "SaveVideo" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.08f
        Stage.REFERENCES -> 0.08f to 0.16f
        Stage.ENCODING -> 0.16f to 0.20f
        Stage.SAMPLING -> 0.20f to 0.90f
        else -> 0.90f to 1.00f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "SamplerCustom"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
