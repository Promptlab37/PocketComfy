package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.LongMmPomer
import cz.promptlab.h3video.data.LongMmPozornost
import cz.promptlab.h3video.data.LongMmRozliseni
import cz.promptlab.h3video.data.LongMmScene
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object LongMmBuilder {

    val N_REFERENCE = listOf("214", "215", "216", "217")

    const val N_MEDIA = "280"

    const val N_UNET = "190"

    const val N_KROKY = "5"
    const val N_KROKY_DALSI = "293"

    const val N_ZADANI = "270"

    const val N_VYSTUP = "268"
    const val N_SEED = "6"

    const val N_LATENT_ULOZ = "272"

    const val N_ZDROJ = "264"

    const val N_VODITKO = "375"

    const val N_LATENT_NACTI = "356"

    const val N_USEK = "328"
    const val N_SEED_DALSI = "343"
    const val N_LATENT_ULOZ_DALSI = "355"

    const val N_SLEPENI = "335"

    const val N_SAGE = "18"

    const val N_POZORNOST = "400"

    const val N_TURBO = "271"
    const val N_TURBO_DALSI = "339"

    const val N_REALISMUS = "281"

    const val N_DVA_PRUCHODY = "282"

    const val N_DETAILY = "285"

    const val N_SHIFT = "500"
    const val N_NIZKE_ZADANI = "501"
    const val N_NIZKY_VYSTUP = "502"
    const val N_NIZKY_GUIDER = "503"
    const val N_PRUCHOD1 = "504"
    const val N_ROZDELENI = "505"
    const val N_ZVETSENI = "506"
    const val N_SLOZENI = "507"
    const val N_SIGMY_ZJEMNENI = "508"

    const val SIGMY_ZJEMNENI = "0.9035, 0.3158, 0.0000"

    const val SHIFT_VIDEO = 12.0
    const val SHIFT_AUDIO = 3.0

    const val UPSCALER = "minimax_h3_latent_upscaler_3d_fp16.safetensors"

    const val LORA_REALISMUS = RealismusLora.SOUBOR

    const val STEPS = 8

    const val SEED_MAX = 4_294_967_295L

    private var cachePrvni: String? = null
    private var cacheDalsi: String? = null

    private fun sablonaPrvni(): String = cachePrvni ?: ZdrojeRegistr.text("workflow_longmm_start").also { cachePrvni = it }

    private fun sablonaDalsi(): String = cacheDalsi ?: ZdrojeRegistr.text("workflow_longmm_dalsi").also { cacheDalsi = it }

    fun buildPrvni(scene: LongMmScene, seed: Long, reference: List<String>): JSONObject =
        buildPrvni(sablonaPrvni(), scene, seed, reference)

    fun buildDalsi(scene: LongMmScene, seed: Long, zdroj: String, reference: List<String>,
    ): JSONObject = buildDalsi(sablonaDalsi(), scene, seed, zdroj, reference)

    fun buildPrvni(
        sablona: String, scene: LongMmScene, seed: Long, reference: List<String>,
    ): JSONObject {
        val wf = JSONObject(sablona)
        val zadani = wf.inputs(N_ZADANI)
        zadani.put("prompt", sRealismem(zadaniUseku(scene), scene))
        zadani.put("resolution", scene.rozliseni.kod)
        zadani.put("aspect_ratio", scene.pomer.kod)
        platno(zadani, scene)
        zadani.put("seconds", scene.sekundy.toDouble())
        wf.inputs(N_SEED).put("noise_seed", seed)
        wf.inputs(N_LATENT_ULOZ).put("filename_prefix", nazevLatentu(scene))
        zapojSestavu(wf, scene, N_TURBO, N_KROKY)
        zapojPozornost(wf, scene)
        zapojOstrost(wf, scene, N_ZADANI)
        zapojRealismus(wf, scene, N_TURBO, N_KROKY)
        zapojDetaily(wf, scene, N_TURBO, N_KROKY)

        val pouzite = reference.take(LongMmScene.MAX_REFERENCI)
        if (pouzite.isEmpty()) {

            zadani.remove("media")
            wf.remove(N_MEDIA)
            N_REFERENCE.forEach { wf.remove(it) }
        } else {
            val media = wf.inputs(N_MEDIA)
            media.put("image_count", pouzite.size)
            N_REFERENCE.forEachIndexed { i, uzel ->
                if (i < pouzite.size) {
                    wf.inputs(uzel).put("image", pouzite[i])
                } else {
                    wf.remove(uzel)
                    media.remove("image_${i + 1}")
                }
            }
        }

        zapojDvaPruchody(wf, scene)
        return wf
    }

    private fun zapojReference(wf: JSONObject, reference: List<String>, doUzlu: String) {
        val pouzite = reference.take(LongMmScene.MAX_REFERENCI)
        if (pouzite.isEmpty()) return
        val media = JSONObject()
            .put("image_count", pouzite.size)
            .put("video_count", 0)
            .put("audio_count", 0)
        pouzite.forEachIndexed { i, jmeno ->
            val uzel = N_REFERENCE[i]
            wf.put(
                uzel,
                JSONObject()
                    .put("class_type", "LoadImage")
                    .put("inputs", JSONObject().put("image", jmeno)),
            )
            media.put("image_${i + 1}", JSONArray().put(uzel).put(0))
        }
        wf.put(
            N_MEDIA,
            JSONObject()
                .put("class_type", "MiniMaxH3EasyMediaBridge_SatoDive")
                .put("inputs", media),
        )
        wf.inputs(doUzlu).put("media", JSONArray().put(N_MEDIA).put(0))
    }

    fun buildDalsi(
        sablona: String, scene: LongMmScene, seed: Long, zdroj: String,
        reference: List<String> = emptyList(),
    ): JSONObject {
        val wf = JSONObject(sablona)
        wf.inputs(N_ZDROJ).put("file", zdroj)
        wf.inputs(N_LATENT_NACTI).put("latent_file", scene.latent)
        wf.inputs(N_SEED_DALSI).put("seed", seedProNavazani(seed))
        wf.inputs(N_LATENT_ULOZ_DALSI).put("filename_prefix", nazevLatentu(scene))

        val usek = wf.inputs(N_USEK)
        val prompt = sRealismem(zadaniUseku(scene), scene)
        usek.put("prompt", prompt)
        usek.put("resolution", scene.rozliseni.kod)
        usek.put("aspect_ratio", scene.pomer.kod)
        platno(usek, scene)
        usek.put("seconds", scene.sekundy.toDouble())

        usek.put("segment_seconds", List(useku(prompt)) { scene.sekundy }.joinToString(","))

        zapojSestavu(wf, scene, N_TURBO_DALSI, N_KROKY_DALSI)
        zapojPozornost(wf, scene)
        zapojOstrost(wf, scene, N_USEK)
        zapojRealismus(wf, scene, N_TURBO_DALSI, N_KROKY_DALSI)
        zapojDetaily(wf, scene, N_TURBO_DALSI, N_KROKY_DALSI)
        if (scene.referenceVNavazani) zapojReference(wf, reference, N_USEK)
        wf.inputs(N_VODITKO).put("seconds", LongMmScene.VODITKO_S)
        wf.inputs(N_SLEPENI).put("overlap_frames", LongMmScene.KONTEXT_SNIMKU)
        zapojShiftNavazani(wf, scene)
        return wf
    }

    private fun zapojRealismus(
        wf: JSONObject,
        scene: LongMmScene,
        poTurbu: String,
        krokyUzel: String,
    ) {
        if (!scene.realismus) return

        val zdroj: JSONArray = if (wf.has(poTurbu)) JSONArray().put(poTurbu).put(0)
        else wf.inputs(krokyUzel).getJSONArray("model").let { JSONArray().put(it.getString(0)).put(it.getInt(1)) }
        val zdrojId = zdroj.getString(0)
        val zdrojSlot = zdroj.getInt(1)
        wf.put(
            N_REALISMUS,
            JSONObject()
                .put("class_type", "MiniMaxH3TurboLoRA")
                .put(
                    "inputs",
                    JSONObject()
                        .put("model", zdroj)
                        .put("lora_name", LORA_REALISMUS)
                        .put("strength", scene.realismusSila.toDouble())
                        .put("low_vram", false),
                ),
        )
        val naRealismus = JSONArray().put(N_REALISMUS).put(0)
        wf.keys().asSequence().toList().forEach { id ->
            if (id == N_REALISMUS) return@forEach
            val ins = wf.getJSONObject(id).getJSONObject("inputs")
            val odkaz = ins.optJSONArray("model") ?: return@forEach
            if (odkaz.optString(0) == zdrojId && odkaz.optInt(1) == zdrojSlot) {
                ins.put("model", naRealismus)
            }
        }
    }

    private fun zapojDetaily(
        wf: JSONObject,
        scene: LongMmScene,
        poTurbu: String,
        krokyUzel: String,
    ) {
        if (!scene.detaily) return
        val zdroj: JSONArray = when {
            wf.has(N_REALISMUS) -> JSONArray().put(N_REALISMUS).put(0)
            wf.has(poTurbu) -> JSONArray().put(poTurbu).put(0)
            else -> wf.inputs(krokyUzel).getJSONArray("model").let { JSONArray().put(it.getString(0)).put(it.getInt(1)) }
        }
        val zdrojId = zdroj.getString(0)
        val zdrojSlot = zdroj.getInt(1)
        wf.put(
            N_DETAILY,
            uzel(
                DetailyLora.TRIDA,
                JSONObject()
                    .put("model", zdroj)
                    .put("lora_name", DetailyLora.SOUBOR)
                    .put("strength", DetailyLora.sila(scene.detailySila))
                    .put("low_vram", false),
            ),
        )
        val naDetaily = odkaz(N_DETAILY)
        wf.keys().asSequence().toList().forEach { id ->
            if (id == N_DETAILY) return@forEach
            val ins = wf.getJSONObject(id).getJSONObject("inputs")
            val odkaz = ins.optJSONArray("model") ?: return@forEach
            if (odkaz.optString(0) == zdrojId && odkaz.optInt(1) == zdrojSlot) {
                ins.put("model", naDetaily)
            }
        }
    }

    private fun zapojOstrost(wf: JSONObject, scene: LongMmScene, uzel: String) {
        val ins = wf.optJSONObject(uzel)?.optJSONObject("inputs") ?: return
        val sila = scene.ostrost.coerceIn(-1f, 1f)
        ins.put("enable_detail_daemon", Math.abs(sila) > 0.001f)
        ins.put("detail_strength", sila.toDouble())
    }

    private fun uzel(trida: String, vstupy: JSONObject): JSONObject =
        JSONObject().put("class_type", trida).put("inputs", vstupy)

    private fun odkaz(id: String, slot: Int = 0): JSONArray =
        JSONArray().put(id).put(slot)

    fun rozmery(rozliseni: LongMmRozliseni, pomer: LongMmPomer): Pair<Int, Int> {
        val casti = pomer.kod.split(":")
        val rw = casti[0].toInt()
        val rh = casti[1].toInt()
        val celkem = rozliseni.megapixely * 1024.0 * 1024.0
        val scale = Math.sqrt(celkem / (rw * rh))
        fun zarovnej(v: Double): Int = Math.max(32, (Math.round(v / 32.0) * 32L).toInt())
        return zarovnej(rw * scale) to zarovnej(rh * scale)
    }

    private fun platno(uzel: JSONObject, scene: LongMmScene) {
        if (scene.rozliseni != LongMmRozliseni.R768) return
        val (w, h) = when (scene.pomer.kod) {
            "9:16" -> 768 to 1344
            "1:1" -> 768 to 768
            else -> 1344 to 768
        }
        uzel.put("aspect_ratio", "Custom").put("width", w).put("height", h)
    }

    private fun vlozShift(wf: JSONObject, spotrebitele: List<String>, shiftZvuk: Double = SHIFT_AUDIO) {
        val zdroj = wf.optJSONObject(spotrebitele.first())
            ?.optJSONObject("inputs")?.optJSONArray("model") ?: return
        wf.put(
            N_SHIFT,
            uzel(
                "MiniMaxH3SigmaShift",
                JSONObject()
                    .put("model", zdroj)
                    .put("shift_video", SHIFT_VIDEO)
                    .put("shift_audio", shiftZvuk),
            ),
        )
        spotrebitele.forEach { id ->
            val ins = wf.optJSONObject(id)?.optJSONObject("inputs")
            if (ins != null && ins.has("model")) ins.put("model", odkaz(N_SHIFT))
        }
    }

    private fun zapojDvaPruchody(wf: JSONObject, scene: LongMmScene) {
        if (!scene.dvaPruchody) return

        vlozShift(wf, listOf("4", N_KROKY), scene.shiftZvuk)

        wf.inputs(N_KROKY).put("model", odkaz(N_UNET))

        val nizke = JSONObject(wf.getJSONObject(N_ZADANI).toString())
        nizke.getJSONObject("inputs").put("resolution", scene.rozliseni.nizkeProDvaPruchody)

        nizke.getJSONObject("inputs").put("aspect_ratio", scene.pomer.kod)
        wf.put(N_NIZKE_ZADANI, nizke)
        wf.put(
            N_NIZKY_VYSTUP,
            uzel(
                "MiniMaxH3EasyOutput_SatoDive",
                JSONObject().put("h3_context", odkaz(N_NIZKE_ZADANI, 1)),
            ),
        )
        wf.put(
            N_NIZKY_GUIDER,
            uzel(
                "BasicGuider",
                JSONObject()
                    .put("model", odkaz(N_SHIFT))
                    .put("conditioning", odkaz(N_NIZKY_VYSTUP, 0)),
            ),
        )

        wf.put(
            N_PRUCHOD1,
            uzel(
                "SamplerCustomAdvanced",
                JSONObject()
                    .put("noise", odkaz(N_SEED))
                    .put("guider", odkaz(N_NIZKY_GUIDER))
                    .put("sampler", odkaz("7"))
                    .put("sigmas", odkaz(N_KROKY))
                    .put("latent_image", odkaz(N_NIZKY_VYSTUP, 1)),
            ),
        )

        val rozmer = rozmery(scene.rozliseni, scene.pomer)
        wf.put(
            N_ROZDELENI,
            uzel("LTXVSeparateAVLatent", JSONObject().put("av_latent", odkaz(N_PRUCHOD1))),
        )
        wf.put(
            N_ZVETSENI,
            uzel(
                "MinimaxH3LatentUpscaler3D",
                JSONObject()
                    .put("latent", odkaz(N_ROZDELENI, 0))
                    .put("model_name", UPSCALER)

                    .put("mode", "target dimensions")
                    .put("mode.width", rozmer.first)
                    .put("mode.height", rozmer.second)
                    .put("align", 32)
                    .put("enable_temporal_chunking", true)
                    .put("force_unload", true)
                    .put("device", "cuda")
                    .put("precision", "fp16"),
            ),
        )
        wf.put(
            N_SLOZENI,
            uzel(
                "LTXVConcatAVLatent",
                JSONObject()
                    .put("video_latent", odkaz(N_ZVETSENI))
                    .put("audio_latent", odkaz(N_ROZDELENI, 1)),
            ),
        )

        wf.put(
            N_SIGMY_ZJEMNENI,
            uzel("ManualSigmas", JSONObject().put("sigmas", SIGMY_ZJEMNENI)),
        )
        wf.inputs("8").put("sigmas", odkaz(N_SIGMY_ZJEMNENI))
        wf.inputs("8").put("latent_image", odkaz(N_SLOZENI))
    }

    private fun zapojShiftNavazani(wf: JSONObject, scene: LongMmScene) {
        if (!scene.dvaPruchody) return
        vlozShift(wf, listOf(N_SEED_DALSI, N_KROKY_DALSI), scene.shiftZvuk)
        wf.inputs(N_KROKY_DALSI).put("model", odkaz(N_UNET))
    }

    private fun zapojSestavu(wf: JSONObject, scene: LongMmScene, lora: String, kroky: String) {
        wf.inputs(N_UNET).put("unet_name", scene.model.unet)
        wf.inputs(kroky).put("steps", scene.kroky)

        if (scene.model.sampler.isNotBlank()) {
            wf.keys().asSequence().toList().forEach { id ->
                val u = wf.optJSONObject(id) ?: return@forEach
                if (u.optString("class_type") == "KSamplerSelect") {
                    u.getJSONObject("inputs").put("sampler_name", scene.model.sampler)
                }
            }
        }

        if (scene.silaLory <= 0f) {
            premostiUzel(wf, lora, "model")
            return
        }

        val vstup = wf.inputs(lora).getJSONArray("model")
        wf.put(
            lora,
            JSONObject()
                .put("class_type", scene.model.nacitac)
                .put(
                    "inputs",
                    JSONObject()
                        .put("model", vstup)
                        .put("lora_name", scene.model.lora)
                        .also { ins ->
                            if (scene.model.nacitac == "LoraLoaderModelOnly") {
                                ins.put("strength_model", scene.silaLory.toDouble())
                            } else {
                                ins.put("strength", scene.silaLory.toDouble())
                                ins.put("low_vram", false)
                            }
                        },
                ),
        )
    }

    private fun zapojPozornost(wf: JSONObject, scene: LongMmScene) {
        when (scene.pozornost) {
            LongMmPozornost.SAGE -> premostiUzel(wf, N_POZORNOST, "model")
            LongMmPozornost.KITCHEN -> premostiUzel(wf, N_SAGE, "model")
            LongMmPozornost.SERVER -> {
                premostiUzel(wf, N_POZORNOST, "model")
                premostiUzel(wf, N_SAGE, "model")
            }

            LongMmPozornost.PLNA -> {
                premostiUzel(wf, N_SAGE, "model")
                wf.optJSONObject(N_POZORNOST)?.optJSONObject("inputs")?.put("attention", "pytorch attention")
            }
        }
    }

    private fun premostiUzel(wf: JSONObject, uzel: String, propust: String) {
        val zdroj = wf.optJSONObject(uzel)?.optJSONObject("inputs")?.optJSONArray(propust)
            ?: return
        wf.keys().asSequence().toList().forEach { id ->
            if (id == uzel) return@forEach
            val ins = wf.getJSONObject(id).getJSONObject("inputs")
            ins.keys().asSequence().toList().forEach { pole ->
                val v = ins.optJSONArray(pole) ?: return@forEach
                if (v.optString(0) == uzel) ins.put(pole, zdroj)
            }
        }
        wf.remove(uzel)
    }

    fun seedProNavazani(seed: Long): Long = Math.floorMod(seed, SEED_MAX + 1L)

    const val POLE_HUDBY = "non_diegetic_music:"

    fun zadaniUseku(scene: LongMmScene): String {
        val prompt = scene.prompt.trim()
        return if (scene.hudba) prompt else bezHudby(prompt)
    }

    fun bezHudby(prompt: String): String {
        val casti = mutableListOf(mutableListOf<String>())
        prompt.replace("\r\n", "\n").split("\n").forEach { r ->
            if (r.trim() == "---") casti += mutableListOf<String>() else casti.last() += r
        }
        return casti.joinToString("\n---\n") { radky ->
            val text = radky.joinToString("\n")
            val i = text.indexOf(POLE_HUDBY, ignoreCase = true)
            val zbytek = (if (i >= 0) text.substring(0, i) else text).trimEnd()
            if (zbytek.isEmpty()) "$POLE_HUDBY N/A" else "$zbytek\n\n$POLE_HUDBY N/A"
        }
    }

    fun sRealismem(prompt: String, scene: LongMmScene): String {
        if (!scene.realismus) return prompt
        val casti = mutableListOf(mutableListOf<String>())
        prompt.replace("\r\n", "\n").split("\n").forEach { r ->
            if (r.trim() == "---") casti += mutableListOf<String>() else casti.last() += r
        }
        return casti.joinToString("\n---\n") { radky -> RealismusLora.sTriggerem(radky.joinToString("\n").trim()) }
    }

    fun useku(prompt: String): Int = prompt
        .replace("\r\n", "\n").split("\n")
        .count { it.trim() == "---" } + 1

    fun nazevLatentu(scene: LongMmScene): String = scene.nazev.trim()
        .replace(' ', '_')
        .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
        .ifBlank { "zaber" }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "CLIPLoader", "VAELoader", "MiniMaxH3TurboLoRA",
        "MiniMaxH3EasyModelAdapter_SatoDive",
        "MiniMaxH3MemoryEfficientSageAttentionPatch" -> Stage.MODELS
        "ModelAttentionBackend" -> Stage.MODELS
        "LoadImage", "LoadVideo", "GetVideoComponents",
        "MiniMaxH3EasyMediaBridge_SatoDive",
        "MiniMaxH3EasyVideoTailSlicer_SatoDive",
        "MiniMaxH3EasyLoadLatent_SatoDive" -> Stage.REFERENCES
        "MiniMaxH3Easy_SatoDive", "MiniMaxH3EasyContextSegments_SatoDive",
        "MiniMaxH3EasyOutput_SatoDive", "BasicGuider", "BasicScheduler",
        "KSamplerSelect", "RandomNoise" -> Stage.ENCODING

        "SamplerCustomAdvanced", "MiniMaxH3EasySegmentRender_SatoDive",
        "MiniMaxH3EasyProgressiveUpscale_SatoDive" -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun rangeForClass(cls: String?, dvaPruchody: Boolean = false): Pair<Float, Float> =
        rangeForNode(null, cls, dvaPruchody)

    fun rangeForNode(id: String?, cls: String?, dvaPruchody: Boolean): Pair<Float, Float> =
        when (stageForClass(cls)) {
            Stage.MODELS -> 0.00f to 0.10f
            Stage.REFERENCES -> 0.10f to 0.16f
            Stage.ENCODING -> 0.16f to 0.22f
            Stage.SAMPLING -> when {
                !dvaPruchody -> 0.22f to 0.88f

                id == N_PRUCHOD1 -> 0.22f to 0.66f
                else -> 0.66f to 0.88f
            }
            else -> 0.88f to 1.00f
        }

    fun maDvaPruchody(nodeClasses: Map<String, String>): Boolean =
        nodeClasses.containsKey(N_PRUCHOD1)

    fun reportsSteps(cls: String?): Boolean =
        cls == "SamplerCustomAdvanced" ||
            cls == "MiniMaxH3EasySegmentRender_SatoDive" ||

            cls == "MiniMaxH3EasyProgressiveUpscale_SatoDive"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
