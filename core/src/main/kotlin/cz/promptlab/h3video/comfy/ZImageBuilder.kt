package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.EditLora
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

enum class T2iModel(
    val id: String,
    val stitek: String,
    val popis: String,

    val kroky: Int,

    val cfg: Float,

    val soubor: String = "",

    val podtitul: String = "",
) {
    KLEIN(
        "klein", "FLUX.2 Klein 9B",
        "Nejlíp drží složité zadání a text v obraze. Velký model, načítá se dýl.",
        4,
        1f,
        "flux-2-klein-9b.safetensors",
        "drží složité zadání a text",
    ),
    ERNIE(
        "ernie", "ERNIE Image Turbo",
        "Baidu ERNIE na architektuře FLUX.2. Jiný rukopis než Qwen.",
        9,
        1f,
        "ernie-image-turbo-Q8_0.gguf",
        "jiný rukopis",
    ),
    QWEN21(
        "qwen21", "Qwen Image 2.1",
        "Tentýž model, co upravuje fotky. Zvládá text v obraze a průhledné pozadí.",

        25,
        1f,
        "qwen_image_2.1_int8_convrot.safetensors",
        "text v obraze a 2K",
    ),

    FLUX3(
        "flux3", "FLUX 3 Klein",
        "Nejnovější FLUX od BFL. Drží složité zadání a text v obraze, rychlý.",
        15,
        1f,
        "flux3_image_klein_sd_int8_convrot.safetensors",
        "nejnovější FLUX",
    ),

    SENSENOVA(
        "sensenova", "SenseNova U1.6",
        "Ostrý drobný text v obraze a samooprava nápisů, 4 megapixely. Česká diakritika slabší než H3 Image.",
        SenseNovaBuilder.KROKY_KVALITA,
        4f,
        SenseNovaBuilder.CKPT,
        "drobný text a samooprava",
    ),

    MING(
        "ming", "Ming-Image 0.2",
        "Nejvýš hodnocený otevřený model (listopad 2026), silný v designu, nápisech a neobvyklých zadáních. MIT licence.",
        MingBuilder.KROKY,
        1f,
        MingBuilder.UNET,
        "design a neobvyklá zadání",
    ),

    H3IMAGE(
        "h3image", "MiniMax H3 Image",
        "Velké rozlišení 4–16 Mpx, ostrý detail a nápisy, česká diakritika.",
        H3ImageBuilder.STEPS,
        1f,
        H3ImageBuilder.UNET,
        "4–16 Mpx a nápisy",
    ),

    STORYBOARD(
        "storyboard", "Storyboard 3×3 (Qwen 2.1)",
        "Z děje navrhne devět záběrů a nakreslí je jako jeden storyboard.",
        SbListBuilder.KROKU,
        1f,
        SbListBuilder.UNET,
        "devět záběrů z děje",
    );

    val jeQwen21: Boolean
        get() = this == QWEN21 || this == STORYBOARD

    val pomery: List<Aspect>
        get() = if (this == STORYBOARD) listOf(Aspect.LANDSCAPE_16_9, Aspect.PORTRAIT_9_16, Aspect.SQUARE_1_1)
        else Aspect.entries.toList()

    fun pomerProBeh(aspect: Aspect): Aspect = if (aspect in pomery) aspect else pomery.first()

    companion object {

        val NABIDKA: List<T2iModel> get() = listOf(QWEN21, H3IMAGE, MING, FLUX3, SENSENOVA, KLEIN, ERNIE)

        fun zId(id: String): T2iModel = entries.firstOrNull { it.id == id } ?: QWEN21
    }
}

object ZImageBuilder {

    const val KROKY_MIN = 1
    const val KROKY_MAX = 50
    const val CFG_MAX = 10f

    const val N_F2_UNET = "1"
    const val N_F2_CLIP = "2"
    const val N_F2_VAE = "3"
    const val N_F2_LATENT = "10"
    const val N_F2_TEXT = "30"
    const val N_F2_ZERO = "32"

    const val N_F2_KROKY = "40"
    const val N_F2_NOISE = "42"
    const val N_F2_SAMPLER = "44"
    const val N_F2_SAVE = "60"

    const val N_Q21_UNET = "1"
    const val N_Q21_TEXT = "10"
    const val N_Q21_LATENT = "15"
    const val N_Q21_SAMPLER = "20"

    fun vzorkovani(p: cz.promptlab.h3video.data.GenParams): Pair<Int, Float> {
        val m = T2iModel.zId(p.zimageModel)

        if (m == T2iModel.SENSENOVA) return SenseNovaBuilder.kroky(p.sensenovaTurbo) to (if (p.sensenovaTurbo) 1f else 4f)
        if (m == T2iModel.MING) return MingBuilder.KROKY to 1f
        val kroky = if (p.zimageKroky > 0) p.zimageKroky else m.kroky
        val cfg = when {
            p.zimageCfg > 0f -> p.zimageCfg

            m == T2iModel.STORYBOARD && sLorou(p) -> STORYBOARD_CFG_S_LORA
            else -> m.cfg
        }
        return kroky to cfg
    }

    const val STORYBOARD_CFG_S_LORA = 4f

    private fun sLorou(p: cz.promptlab.h3video.data.GenParams): Boolean =
        cz.promptlab.h3video.data.ImageLoras.selected(p).any { it.name.isNotBlank() && it.strength.isFinite() && it.strength > 0f }

    fun stepsFor(model: String): Int = T2iModel.zId(model).kroky

    private val cached = HashMap<T2iModel, String>()

    private fun rawFor(m: T2iModel): String = when (m) {
        T2iModel.KLEIN -> "workflow_flux2_klein_t2i"
        T2iModel.ERNIE -> "workflow_ernie_t2i"
        T2iModel.QWEN21 -> "workflow_qwen21_t2i"
        T2iModel.FLUX3 -> "workflow_flux3_klein_t2i"
        T2iModel.SENSENOVA -> "workflow_sensenova_t2i"
        T2iModel.MING -> "workflow_ming_t2i"
        T2iModel.H3IMAGE -> error("MiniMax H3 Image staví H3ImageBuilder ze scény H3 Image")

        T2iModel.STORYBOARD -> error("Storyboard 3×3 nemá předlohu karty Obrázek, staví ho buildStoryboard")
    }

    private fun template(m: T2iModel): String = cached[m]
        ?: ZdrojeRegistr.text(rawFor(m)).also { cached[m] = it }

    fun sizeFor(aspect: Aspect): Pair<Int, Int> = when (aspect) {
        Aspect.SQUARE_1_1 -> 1024 to 1024
        Aspect.LANDSCAPE_16_9 -> 1344 to 768
        Aspect.PORTRAIT_9_16 -> 768 to 1344
        Aspect.LANDSCAPE_4_3 -> 1152 to 864
        Aspect.PORTRAIT_3_4 -> 864 to 1152
        Aspect.LANDSCAPE_3_2 -> 1248 to 832
        Aspect.PORTRAIT_2_3 -> 832 to 1248
        Aspect.ULTRAWIDE_21_9 -> 1568 to 672
    }

    fun build(prompt: String, aspect: Aspect, seed: Long,
        model: String = "",
        userLoras: List<EditLora> = emptyList(),
        kroky: Int = 0,
        cfg: Float = 0f,
        qwen2k: Boolean = false,
        qwenDetailer: Boolean = false,
        flux3Pup: Boolean = false,
        flux3Encoder: String? = null,
        flux3PupOdvazany: Pair<String, String>? = null,
        sensenova: SenseNovaBuilder.Volby = SenseNovaBuilder.Volby(),
    ): JSONObject = if (T2iModel.zId(model) == T2iModel.STORYBOARD)
        buildStoryboard(prompt, aspect, seed, userLoras, kroky, cfg)
    else build(
        template(T2iModel.zId(model)),
        prompt, aspect, seed, model,
        userLoras, kroky, cfg, qwen2k, qwenDetailer,
        flux3Pup = if (flux3Pup && T2iModel.zId(model) == T2iModel.FLUX3) Flux3Pup.systemovy("t2i") else null,
        flux3Encoder = flux3Encoder,
        flux3PupOdvazany = flux3PupOdvazany,
        sensenova = sensenova,
    )

    fun build(
        template: String, prompt: String, aspect: Aspect, seed: Long,
        model: String = "",
        userLoras: List<EditLora> = emptyList(),
        kroky: Int = 0,
        cfg: Float = 0f,
        qwen2k: Boolean = false,
        qwenDetailer: Boolean = false,

        flux3Pup: String? = null,

        flux3Encoder: String? = null,

        flux3PupOdvazany: Pair<String, String>? = null,

        sensenova: SenseNovaBuilder.Volby = SenseNovaBuilder.Volby(),
    ): JSONObject {
        val m = T2iModel.zId(model)

        if (m == T2iModel.STORYBOARD) return buildStoryboard(prompt, aspect, seed, userLoras, kroky, cfg)
        if (m == T2iModel.SENSENOVA) return SenseNovaBuilder.t2i(template, prompt, aspect, seed, sensenova)
        if (m == T2iModel.MING) return MingBuilder.t2i(template, prompt, aspect, seed)
        val wf = JSONObject(template)
        val (w, h) = sizeFor(aspect)
        if (m == T2iModel.FLUX3) {
            buildFlux3(wf, prompt, w, h, seed, kroky, cfg)
            if (flux3Encoder != null) zapojEncoderFlux3(wf, flux3Encoder)
            if (flux3Pup != null) {
                if (flux3PupOdvazany != null) Flux3Pup.zapojOdvazany(wf, N_F3_TEXT, prompt, flux3Pup, seed, flux3PupOdvazany.first, platno = aspect.label)
                else Flux3Pup.zapoj(wf, N_F3_TEXT, prompt, flux3Pup, seed, platno = aspect.label)
            }
        } else if (m == T2iModel.QWEN21) {
            val (qw, qh) = if (qwen2k) size2kFor(aspect) else (w to h)
            buildQwen21(wf, prompt, qw, qh, seed, kroky, cfg)
            if (qwenDetailer) Qwen21EditBuilder.zapojDetailer(wf)
        } else {
            buildFlux2(wf, m, prompt, w, h, seed)
        }
        addUserLoras(wf, userLoras)
        return wf
    }

    fun rozmery(model: T2iModel, aspect: Aspect, qwen2k: Boolean = false): Pair<Int, Int> = when {
        model == T2iModel.STORYBOARD -> cz.promptlab.h3video.data.SbList.platno(model.pomerProBeh(aspect).label)
        model == T2iModel.QWEN21 && qwen2k -> size2kFor(aspect)
        model == T2iModel.SENSENOVA -> SenseNovaBuilder.rozmery(aspect)
        model == T2iModel.MING -> MingBuilder.rozmery(aspect)
        else -> sizeFor(aspect)
    }

    fun buildStoryboard(
        prompt: String, aspect: Aspect, seed: Long,
        userLoras: List<EditLora> = emptyList(),
        kroky: Int = 0,
        cfg: Float = 0f,
    ): JSONObject {
        val (w, h) = rozmery(T2iModel.STORYBOARD, aspect)
        val wf = SbListBuilder.graf(prompt, emptyList(), w, h, seed)
        val s = wf.inputs(SbListBuilder.N_SAMPLER)
        if (kroky > 0) s.put("steps", kroky)
        if (cfg > 0f) s.put("cfg", cfg.toDouble())
        if (s.optDouble("cfg", 1.0) > 1.0) {
            wf.inputs(SbListBuilder.N_TEXT).put("negative_prompt", "")
            s.put("negative", org.json.JSONArray().put(SbListBuilder.N_TEXT).put(1))
        }
        addUserLoras(wf, userLoras)
        return wf
    }

    const val N_F3_TEXT = "4"
    const val N_F3_LATENT = "6"
    const val N_F3_SAMPLER = "7"

    const val N_F3_CLIP = "2"

    fun odvazanyEncoderFlux3(nabidka: List<String>): String? = nabidka
        .filter { it.endsWith(".safetensors", ignoreCase = true) }
        .firstOrNull { n -> listOf("uncensored", "qwen3vl", "4b").all { n.contains(it, ignoreCase = true) } }

    fun zapojEncoderFlux3(wf: JSONObject, soubor: String) {
        wf.inputs(N_F3_CLIP).put("clip_name", soubor)
    }

    private fun buildFlux3(wf: JSONObject, prompt: String, w: Int, h: Int, seed: Long, kroky: Int, cfg: Float) {
        wf.inputs(N_F3_TEXT).put("text", prompt)
        wf.inputs(N_F3_LATENT).put("width", w).put("height", h)
        val s = wf.inputs(N_F3_SAMPLER)
        s.put("seed", seed)
        if (kroky > 0) s.put("steps", kroky)
        if (cfg > 0f) s.put("cfg", cfg.toDouble())
    }

    private fun addUserLoras(wf: JSONObject, loras: List<EditLora>) {
        val active = loras.filter { it.name.isNotBlank() && it.strength.isFinite() && it.strength > 0f }
            .distinctBy { it.name }.take(2)
        if (active.isEmpty()) return
        val originalNodes = wf.keys().asSequence().toList()
        val loader = originalNodes.single { wf.getJSONObject(it).optString("class_type") in
            listOf("UNETLoader", "UnetLoaderGGUF") }
        var upstream = loader
        var next = 800
        for (lora in active) {
            while (wf.has(next.toString())) next++
            val id = (next++).toString()
            wf.put(id, JSONObject().put("class_type", "LoraLoaderModelOnly").put("inputs", JSONObject()
                .put("model", org.json.JSONArray().put(upstream).put(0))
                .put("lora_name", lora.name).put("strength_model", lora.strength.coerceIn(0f, 2f).toDouble())))
            upstream = id
        }

        for (id in originalNodes) {
            val inputs = wf.getJSONObject(id).optJSONObject("inputs") ?: continue
            val link = inputs.optJSONArray("model") ?: continue
            if (link.optString(0) == loader && link.optInt(1) == 0)
                inputs.put("model", org.json.JSONArray().put(upstream).put(0))
        }
    }

    private fun buildFlux2(
        wf: JSONObject, m: T2iModel, prompt: String, w: Int, h: Int, seed: Long,
    ): JSONObject {
        wf.inputs(N_F2_TEXT).put("text", prompt)
        wf.inputs(N_F2_LATENT).put("width", w)
        wf.inputs(N_F2_LATENT).put("height", h)
        if (m == T2iModel.KLEIN) {

            wf.inputs(N_F2_KROKY).put("width", w)
            wf.inputs(N_F2_KROKY).put("height", h)
            wf.inputs(N_F2_NOISE).put("noise_seed", seed and 0xFFFF_FFFFL)
        } else {
            wf.inputs(N_F2_KROKY).put("seed", seed)
        }
        return wf
    }

    fun size2kFor(aspect: Aspect): Pair<Int, Int> = when (aspect) {
        Aspect.SQUARE_1_1 -> 2048 to 2048
        Aspect.LANDSCAPE_16_9 -> 2752 to 1536
        Aspect.PORTRAIT_9_16 -> 1536 to 2752
        Aspect.LANDSCAPE_4_3 -> 2400 to 1792
        Aspect.PORTRAIT_3_4 -> 1792 to 2400
        Aspect.LANDSCAPE_3_2 -> 2528 to 1696
        Aspect.PORTRAIT_2_3 -> 1696 to 2528
        Aspect.ULTRAWIDE_21_9 -> 3200 to 1344
    }

    private fun buildQwen21(
        wf: JSONObject, prompt: String, w: Int, h: Int, seed: Long, kroky: Int, cfg: Float,
    ): JSONObject {
        wf.inputs(N_Q21_TEXT).put("prompt", prompt)
        wf.inputs(N_Q21_LATENT).put("width", w)
        wf.inputs(N_Q21_LATENT).put("height", h)
        val s = wf.inputs(N_Q21_SAMPLER)
        s.put("seed", seed)
        if (kroky > 0) s.put("steps", kroky)
        if (cfg > 0f) s.put("cfg", cfg.toDouble())
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "UnetLoaderGGUF", "CLIPLoader", "VAELoader",
        "ModelSamplingAuraFlow", "LoraLoaderModelOnly" -> Stage.MODELS
        "CLIPTextEncode", "ConditioningZeroOut", "EmptySD3LatentImage",
        "EmptyFlux2LatentImage", "Flux2Scheduler", "KSamplerSelect", "RandomNoise",
        "CFGGuider", "TextEncodeQwenImage21", "EmptyLatentImage",
        "QwenImage21Cache" -> Stage.ENCODING
        "KSampler", "SamplerCustomAdvanced" -> Stage.SAMPLING
        "VAEDecode", "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.MODELS -> 0.00f to 0.10f
        Stage.ENCODING -> 0.10f to 0.14f
        Stage.SAMPLING -> 0.14f to 0.84f
        Stage.MUXING -> 0.84f to 0.90f
        else -> 0.14f to 0.84f
    }

    fun reportsSteps(cls: String?): Boolean =
        cls == "KSampler" || cls == "SamplerCustomAdvanced"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
