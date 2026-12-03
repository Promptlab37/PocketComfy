package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.PredlohaDruh
import cz.promptlab.h3video.data.UpravaScene
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object H3ControlNetBuilder {

    const val N_VIDEO = "901"
    const val N_OBRYSY = "800"
    val N_POZA = listOf("810", "811", "812", "813", "814", "815")
    const val N_POZA_VYSTUP = "815"
    const val N_RYCHLE = "145"
    const val N_MODEL = "127"
    const val N_CONTROLNET = "172"
    const val N_ZADANI = "136"
    const val N_SEED = "129"
    const val N_KROKY = "124"
    const val N_ULOZ = "911"
    const val N_VYSTUP = "130"

    const val N_POZORNOST = "174"

    const val KROKY_RYCHLE = 4
    const val KROKY_KVALITA = 20
    const val KRATSI = 480
    const val DELSI = 864
    const val FPS = 24

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_h3_controlnet").also { cached = it }

    fun build(scene: UpravaScene, seed: Long, video: String, pozornost: cz.promptlab.h3video.data.Pozornost = cz.promptlab.h3video.data.Pozornost.SAGE): JSONObject =
        build(template(), scene, seed, video, pozornost)

    fun snimku(sekundy: Float): Int {
        val z = maxOf(5, Math.round(sekundy * FPS))
        return z + (5 - z % 17 + 17) % 17
    }

    fun build(template: String, scene: UpravaScene, seed: Long, video: String, pozornost: cz.promptlab.h3video.data.Pozornost = cz.promptlab.h3video.data.Pozornost.SAGE): JSONObject {
        val wf = JSONObject(template)
        val sekundy = scene.predlohaDelka
        wf.inputs(N_VIDEO).apply {
            put("video", video)
            put("force_rate", FPS.toDouble())
            put("frame_load_cap", snimku(sekundy))

            put("custom_width", if (scene.naVysku) 0 else DELSI)
            put("custom_height", if (scene.naVysku) DELSI else 0)
        }

        val rizeni = when (scene.predlohaDruh) {
            PredlohaDruh.OBRYSY -> { N_POZA.forEach { wf.remove(it) }; N_OBRYSY }
            PredlohaDruh.POZA -> { wf.remove(N_OBRYSY); N_POZA_VYSTUP }
        }
        wf.inputs(N_CONTROLNET).put("control_video", JSONArray().put(rizeni).put(0))

        nastavModel(wf, scene.predlohaRychle, pozornost)

        if (scene.videoMaZvuk) wf.inputs(N_VYSTUP).put("audio", JSONArray().put(N_VIDEO).put(2))

        val zadani = wf.inputs(N_ZADANI)
        zadani.put("prompt", scene.popis.trim())
        zadani.put("width", if (scene.naVysku) KRATSI else DELSI)
        zadani.put("height", if (scene.naVysku) DELSI else KRATSI)
        zadani.put("length", snimku(sekundy))
        wf.inputs(N_SEED).put("noise_seed", seed)
        return wf
    }

    const val N_PREVIS = "900"
    const val PREVIS_CLASS = "PocketPrevis_v1"
    const val N_FOTKY_OD = 950

    fun buildPrevis(scene: cz.promptlab.h3video.data.PrevisScene, seed: Long, fotky: List<String>,
        pozornost: cz.promptlab.h3video.data.Pozornost = cz.promptlab.h3video.data.Pozornost.SAGE,
    ): JSONObject = buildPrevis(template(), scene, seed, fotky, pozornost)

    fun buildPrevis(
        template: String, scene: cz.promptlab.h3video.data.PrevisScene, seed: Long, fotky: List<String>,
        pozornost: cz.promptlab.h3video.data.Pozornost = cz.promptlab.h3video.data.Pozornost.SAGE,
    ): JSONObject {
        val wf = JSONObject(template)
        listOf(N_VIDEO, N_OBRYSY).forEach { wf.remove(it) }
        N_POZA.forEach { wf.remove(it) }
        val w = if (scene.naVysku) KRATSI else DELSI
        val h = if (scene.naVysku) DELSI else KRATSI
        val n = snimku(scene.sekundy)
        wf.put(N_PREVIS, JSONObject()
            .put("class_type", PREVIS_CLASS)
            .put("_meta", JSONObject().put("title", "Scéna z Blenderu"))
            .put("inputs", JSONObject().put("scena", scene.scenaJson(w, h, n))))
        wf.inputs(N_CONTROLNET).put("control_video", JSONArray().put(N_PREVIS).put(0))
        nastavModel(wf, scene.rychle, pozornost)
        val zadani = wf.inputs(N_ZADANI)
        zadani.put("prompt", cz.promptlab.h3video.data.PrevisZadani.prompt(scene))
        zadani.put("width", w)
        zadani.put("height", h)
        zadani.put("length", n)
        fotky.filter { it.isNotBlank() }.forEachIndexed { i, jmeno ->
            val id = (N_FOTKY_OD + i).toString()
            wf.put(id, JSONObject().put("class_type", "LoadImage")
                .put("_meta", JSONObject().put("title", "Postava ${i + 1}"))
                .put("inputs", JSONObject().put("image", jmeno)))
            zadani.put("ref_images.ref_image_$i", JSONArray().put(id).put(0))
        }
        wf.getJSONObject(N_ULOZ).getJSONObject("inputs").put("filename_prefix", "PocketRezie")
        wf.inputs(N_SEED).put("noise_seed", seed)
        return wf
    }

    fun buildPrevisNahled(scene: cz.promptlab.h3video.data.PrevisScene): JSONObject {
        val w = if (scene.naVysku) KRATSI else DELSI
        val h = if (scene.naVysku) DELSI else KRATSI
        return JSONObject()
            .put(N_PREVIS, JSONObject().put("class_type", PREVIS_CLASS)
                .put("inputs", JSONObject().put("scena", scene.scenaJson(w, h, snimku(scene.sekundy))).put("nahled", true)))
            .put(N_NAHLED_ULOZ, JSONObject().put("class_type", "SaveImage")
                .put("inputs", JSONObject().put("images", JSONArray().put(N_PREVIS).put(0)).put("filename_prefix", "PocketRezieNahled")))
    }

    const val N_NAHLED_ULOZ = "901"

    private fun nastavModel(wf: JSONObject, rychle: Boolean, pozornost: cz.promptlab.h3video.data.Pozornost) {
        if (rychle) {
            wf.inputs(N_KROKY).put("steps", KROKY_RYCHLE)
        } else {
            wf.remove(N_RYCHLE)
            wf.inputs(N_CONTROLNET).put("model", JSONArray().put(N_MODEL).put(0))
            wf.inputs(N_KROKY).put("steps", KROKY_KVALITA)
        }
        if (pozornost != cz.promptlab.h3video.data.Pozornost.SAGE) {
            wf.put(N_POZORNOST, JSONObject()
                .put("class_type", "ModelAttentionBackend")
                .put("_meta", JSONObject().put("title", "Pozornost"))
                .put("inputs", JSONObject().put("model", JSONArray().put(N_MODEL).put(0)).put("attention", pozornost.backend)))
            val dalsi = if (rychle) N_RYCHLE else N_CONTROLNET
            wf.inputs(dalsi).put("model", JSONArray().put(N_POZORNOST).put(0))
        }
    }

    fun kroky(scene: cz.promptlab.h3video.data.PrevisScene): Int = if (scene.rychle) KROKY_RYCHLE else KROKY_KVALITA

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun kroky(scene: UpravaScene): Int = if (scene.predlohaRychle) KROKY_RYCHLE else KROKY_KVALITA

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "ModelPatchLoader", "VAELoader", "CLIPLoader",
        "CheckpointLoaderSimple", "MiniMaxH3FunControlNetApply" -> Stage.MODELS
        "VHS_LoadVideo", "Canny", "ResizeImageMaskNode", PREVIS_CLASS, "LoadImage",
        "RTDETR_detect", "SDPoseKeypointExtractor", "SDPoseDrawKeypoints" -> Stage.REFERENCES
        "MiniMaxH3ReferenceToVideo", "RandomNoise", "KSamplerSelect", "BasicScheduler",
        "BasicGuider" -> Stage.ENCODING
        "SamplerCustomAdvanced" -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.REFERENCES -> 0.10f to 0.20f
        Stage.ENCODING -> 0.20f to 0.26f
        Stage.SAMPLING -> 0.26f to 0.90f
        else -> 0.90f to 1.00f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
