package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.AioMode
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Upscaler
import cz.promptlab.h3video.data.planExtend
import org.json.JSONArray
import org.json.JSONObject

object AioBuilder {

    const val N_CLIP = "1"
    const val N_UNET = "2"
    const val N_VAE_VIDEO = "3"
    const val N_VAE_AUDIO = "4"
    const val N_SHIFT = "5"
    const val N_COND = "6"
    const val N_GUIDER = "7"
    const val N_NOISE = "8"
    const val N_SCHEDULER = "9"
    const val N_SAMPLER_SELECT = "10"
    const val N_SAMPLING = "11"
    const val N_DECODE_VIDEO = "12"
    const val N_DECODE_AUDIO = "13"
    const val N_CREATE_VIDEO = "14"
    const val N_SAVE_VIDEO = "15"

    const val N_EXTRA = "16"

    const val N_EXTEND_CONTEXT = "18"

    const val N_MASK_SLICE = "34"

    const val N_MASK_PREPARE = "18"

    const val N_MASK_SAM = "19"

    const val N_MASK_TARGET = "20"

    const val N_MASK_TRACK = "21"

    const val VAE_VIDEO = "minimax_h3_video_vae_fp16.safetensors"
    const val VAE_AUDIO = "minimax_h3_audio_vae_fp32.safetensors"
    const val UNET_FL2VA = "minimax_h3_fl2va_pruned_int8_convrot.safetensors"

    const val UNET_REF2VA = "minimax_h3_ref2va_pruned_int8_convrot.safetensors"
    const val SAM3_CKPT = "sam3.1_multiplex_fp16.safetensors"

    const val N_SHEET_PROMPT = "17"

    const val N_SHEET_STYLE_REAL = "32"

    const val N_PREVIEW = "3050"
    const val N_CACHE_BUST = "499"

    const val N_DETAILY = "961"

    private const val TAEH3 = "taeh3.safetensors"

    fun buildTalk(
        template: String,
        p: GenParams,
        prompt: String,
        frames: Int,
        images: List<String>,
        audios: List<String>,

        refMods: List<String> = emptyList(),
    ): JSONObject {
        val wf = JSONObject(template)
        var nextId = 200
        fun newId(): String = (nextId++).toString()

        patchModels(wf, p, referencni = true)
        val res = rozliseniPrvni(p)
        wf.inputs(N_COND).apply {
            put("prompt", prompt)
            put("width", res.width)
            put("height", res.height)
            put("length", frames)
            if (has("ref_image_size")) put("ref_image_size", p.refImageSize)
        }
        wf.inputs(N_NOISE).put("noise_seed", p.seed)
        wf.inputs(N_SCHEDULER).put("steps", p.steps)

        wf.inputs(N_SCHEDULER).put("scheduler", p.schedulerForRefPath)
        if (wf.optJSONObject(N_SAMPLER_SELECT)?.optString("class_type") == "KSamplerSelect") {
            wf.inputs(N_SAMPLER_SELECT).put("sampler_name", p.sampler)
        }

        images.forEachIndexed { idx, name ->
            val id = newId()
            wf.put(id, loadImage(name, "Postava ${idx + 1}"))
            wf.inputs(N_COND).put("ref_images.ref_image_$idx", link(id))
        }
        audios.forEachIndexed { idx, name ->
            val id = newId()
            wf.put(id, node("LoadAudio", "Replika ${idx + 1}", JSONObject().put("audio", name)))
            wf.inputs(N_COND).put("ref_audios.ref_audio_$idx", link(id))
        }

        insertModelChain(wf, p, referencni = true)
        insertCacheBust(wf, p, prompt, images + audios + refMods, frames)
        singularita(wf, p)
        if (refMods.isNotEmpty()) refModPodminka(wf, images, audios, refMods)
        return wf
    }

    const val N_REFMOD_STACK = "970"
    const val N_REFMOD_MEDIA = "971"

    const val REFMOD_ENCODE = "MiniMaxH3FantasticRefModTextEncode"

    private fun refModPodminka(wf: JSONObject, images: List<String>, audios: List<String>, refMods: List<String>) {
        val stara = wf.inputs(N_COND)
        val media = JSONArray()
        images.forEach { media.put(JSONObject().put("kind", "picture").put("file", it)) }
        audios.forEach { media.put(JSONObject().put("kind", "audio").put("file", it)) }
        wf.put(N_REFMOD_MEDIA, node("MiniMaxH3MediaLoader", "Fotky a repliky", JSONObject().put("media_state", media.toString())))
        val picks = JSONArray()
        refMods.forEach { picks.put(JSONObject().put("visual", JSONObject().put("file", it).put("w", 1.0))) }
        wf.put(N_REFMOD_STACK, node("MiniMaxH3RefModStack", "Postavy z počítače", JSONObject()
            .put("stack_state", JSONObject().put("picks", picks).toString())))
        wf.put(N_COND, node(REFMOD_ENCODE, "Podmínka s postavami z počítače", JSONObject()
            .put("clip", stara.get("clip"))
            .put("vae", stara.get("vae"))
            .put("audio_vae", stara.get("audio_vae"))
            .put("prompt", stara.optString("prompt"))
            .put("width", stara.optInt("width"))
            .put("height", stara.optInt("height"))
            .put("length", stara.optInt("length"))
            .put("ref_image_size", stara.optString("ref_image_size", "match").ifBlank { "match" })
            .put("reference_fps", 24.0)
            .put("max_total_tokens", 0)
            .put("mods", link(N_REFMOD_STACK))
            .put("references", link(N_REFMOD_MEDIA))))
        wf.inputs(N_SAMPLING).put("latent_image", link(N_COND, 2))
    }

    fun build(
        template: String,
        p: GenParams,
        scene: AioScene,
        images: List<String> = emptyList(),
        video: String? = null,

        audios: List<String> = emptyList(),
    ): JSONObject {
        val wf = JSONObject(template)
        if (scene.mode == AioMode.UPSCALE) return buildUpscale(wf, scene, video)
        if (scene.mode == AioMode.CHARSHEET) return buildCharSheet(wf, p, scene, images)

        var nextId = 200
        fun newId(): String = (nextId++).toString()

        patchCommon(wf, p, scene)

        when (scene.mode) {
            AioMode.IMAGE -> {
                var i = 0
                if (scene.first.image != null) {
                    val id = newId()
                    wf.put(id, loadImage(images.getOrElse(i++) { "" }, "První snímek"))
                    wf.inputs(N_COND).put("first_frame", link(id))
                }
                if (scene.useLastFrame && scene.last.image != null) {
                    val id = newId()
                    wf.put(id, loadImage(images.getOrElse(i) { "" }, "Poslední snímek"))
                    wf.inputs(N_COND).put("last_frame", link(id))
                }
            }

            AioMode.REFERENCE -> {
                var firstImageId: String? = null
                images.forEachIndexed { idx, name ->
                    val id = newId()
                    wf.put(id, loadImage(name, "Reference ${idx + 1}"))
                    wf.inputs(N_COND).put("ref_images.ref_image_$idx", link(id))
                    if (idx == 0) firstImageId = id
                }

                if (scene.sDialogem) audios.forEachIndexed { idx, name ->
                    val id = newId()
                    wf.put(id, node("LoadAudio", "Replika ${idx + 1}", JSONObject().put("audio", name)))
                    wf.inputs(N_COND).put("ref_audios.ref_audio_$idx", link(id))
                }

                firstImageId?.takeIf { scene.kotvaUcinna }?.let { imgId ->
                    val cond = wf.inputs(N_COND)
                    val kf = newId()
                    wf.put(
                        kf, node(
                            "H3IdentityAnchor", "Kotva totožnosti", JSONObject()
                                .put("conditioning", link(N_COND, 0))
                                .put("vae", link(N_VAE_VIDEO, 0))
                                .put("latent", link(N_COND, 1))
                                .put("frame_count", cond.optInt("length", scene.frames))
                                .put("width", cond.optInt("width", p.resolution.width))
                                .put("height", cond.optInt("height", p.resolution.height))
                                .put("anchor", "first")
                                .put("image", link(imgId))
                        )
                    )
                    wf.inputs(N_GUIDER).put("conditioning", link(kf))
                }
                if (video != null) {

                    val lv = newId()
                    wf.put(lv, node("VHS_LoadVideo", "Referenční video (24 fps)", JSONObject()
                        .put("video", video)
                        .put("force_rate", 24.0)
                        .put("custom_width", 0)
                        .put("custom_height", 0)
                        .put("frame_load_cap", scene.frames)
                        .put("skip_first_frames", if (scene.refVideoSekund > 0f) Math.round(scene.refVideoOd * 24f) else 0)
                        .put("select_every_nth", 1)
                        .put("format", "None")))
                    wf.inputs(N_COND).put("ref_videos.ref_video_0", link(lv))

                    if (scene.refVideoAudio) {
                        wf.inputs(N_COND).put("ref_video_audios.ref_video_audio_0", link(lv, 2))
                    }
                    if (scene.zvukZeZdroje) {
                        wf.inputs(N_CREATE_VIDEO).put("audio", link(lv, 2))
                    }
                }
            }

            AioMode.KEYFRAMES -> {
                val positions = JSONArray()
                var cislo = 0
                scene.keysWithImage.forEachIndexed { idx, slot ->
                    cislo++
                    val id = newId()
                    wf.put(id, loadImage(images.getOrElse(idx) { "" }, "Klíčový snímek $cislo"))
                    wf.inputs(N_EXTRA).put("keyframe_image_$cislo", link(id))
                    positions.put(slot.position.coerceIn(1, scene.frames))
                }
                wf.inputs(N_EXTRA).put(
                    "keyframe_state",
                    JSONObject().put("count", cislo).put("positions", positions).toString()
                )
            }

            AioMode.EXTEND -> wf.inputs(N_EXTRA).put("file", video.orEmpty())

            AioMode.MASK -> {
                wf.inputs(N_EXTRA).put("file", video.orEmpty())

                wf.inputs(N_MASK_SLICE).put("duration", scene.seconds.toDouble())
                wf.inputs(N_MASK_PREPARE).put("max_seconds", scene.seconds.toDouble())
                wf.inputs(N_MASK_SAM).put("ckpt_name", SAM3_CKPT)
                wf.inputs(N_MASK_TARGET).put("text", scene.maskTarget.trim())
                wf.inputs(N_MASK_TRACK).put("max_objects", scene.maskObjects.coerceIn(1, 8))

                images.forEachIndexed { idx, name ->
                    val id = newId()
                    wf.put(id, loadImage(name, "Náhrada ${idx + 1}"))
                    wf.inputs(N_COND).put("ref_images.ref_image_$idx", link(id))
                }
            }

            else -> Unit
        }
        if (scene.mode == AioMode.REFERENCE) singularita(wf, p)
        return wf
    }

    const val SINGULARITY_MAX_MP = 0.4f
    const val N_SING_ROZDEL = "950"
    const val N_SING_ZVETSENI = "951"
    const val N_SING_SPOJ = "952"
    const val N_SING_SIGMY_2 = "953"
    const val N_SING_GUIDER_2 = "954"
    const val N_SING_PRUCHOD_2 = "955"
    const val SINGULARITY_ZVETSOVAC = "minimax_h3_latent_upscaler_3d_fp16.safetensors"

    fun rozliseniPrvni(p: GenParams): cz.promptlab.h3video.data.Resolution =
        if (p.profile == cz.promptlab.h3video.data.Profile.SINGULARITY && p.megapixels > SINGULARITY_MAX_MP)
            cz.promptlab.h3video.data.Resolution.of(p.aspect, SINGULARITY_MAX_MP)
        else p.resolution

    fun singularita(wf: JSONObject, p: GenParams) {
        if (p.profile != cz.promptlab.h3video.data.Profile.SINGULARITY) return
        wf.inputs(N_UNET).put("unet_name", SbFilmBuilder.UNET_SINGULARITY)
        wf.put(N_SCHEDULER, node("ManualSigmas", "Kroky – 1. průchod", JSONObject().put("sigmas", SbFilmBuilder.SINGULARITY_SIGMY_1)))
        wf.put(N_SING_ROZDEL, node("LTXVSeparateAVLatent", "Obraz a zvuk 1. průchodu", JSONObject()
            .put("av_latent", link(N_SAMPLING, 1))))
        wf.put(N_SING_ZVETSENI, node("MinimaxH3LatentUpscaler3D", "Zvětšení ×1,5", JSONObject()
            .put("latent", link(N_SING_ROZDEL, 0))
            .put("model_name", SINGULARITY_ZVETSOVAC)
            .put("mode", "scale by multiplier")
            .put("mode.scale", SbFilmBuilder.SINGULARITY_ZVETSENI)
            .put("align", 32)
            .put("enable_temporal_chunking", false)
            .put("force_unload", true)
            .put("device", "cuda")
            .put("precision", "fp16")))
        wf.put(N_SING_SPOJ, node("LTXVConcatAVLatent", "Obraz a zvuk pro 2. průchod", JSONObject()
            .put("video_latent", link(N_SING_ZVETSENI, 0))
            .put("audio_latent", link(N_SING_ROZDEL, 1))))
        wf.put(N_SING_SIGMY_2, node("ManualSigmas", "Kroky – 2. průchod", JSONObject().put("sigmas", SbFilmBuilder.SINGULARITY_SIGMY_2)))
        wf.put(N_SING_GUIDER_2, node("BasicGuider", "Vedení 2. průchodu", JSONObject()
            .put("model", wf.inputs(N_GUIDER).get("model"))
            .put("conditioning", link(N_COND, 0))))
        wf.put(N_SING_PRUCHOD_2, node("SamplerCustomAdvanced", "2. průchod", JSONObject()
            .put("noise", link(N_NOISE))
            .put("guider", link(N_SING_GUIDER_2))
            .put("sampler", link(N_SAMPLER_SELECT))
            .put("sigmas", link(N_SING_SIGMY_2))
            .put("latent_image", link(N_SING_SPOJ))))
        wf.inputs(N_DECODE_VIDEO).put("samples", link(N_SING_PRUCHOD_2, 1))
        wf.inputs(N_DECODE_AUDIO).put("samples", link(N_SING_PRUCHOD_2, 1))
    }

    fun vlastniModelPlati(rezim: cz.promptlab.h3video.data.AioMode): Boolean =
        rezim != cz.promptlab.h3video.data.AioMode.IMAGE && rezim != cz.promptlab.h3video.data.AioMode.KEYFRAMES

    private fun patchModels(wf: JSONObject, p: GenParams, referencni: Boolean, vlastniPlati: Boolean = true) {
        wf.inputs(N_CLIP).put("clip_name", p.clipName)
        if (p.vlastniUnet.isNotBlank() && !referencni && vlastniPlati) {
            wf.inputs(N_UNET).put("unet_name", p.vlastniUnet)
        }

        if (wf.inputs(N_UNET).optString("unet_name").isBlank()) {
            wf.inputs(N_UNET).put("unet_name", UNET_FL2VA)
        }
        if (wf.optJSONObject(N_VAE_VIDEO)?.optJSONObject("inputs")
                ?.optString("vae_name").isNullOrBlank()
        ) {
            wf.inputs(N_VAE_VIDEO).put("vae_name", VAE_VIDEO)
            wf.inputs(N_VAE_AUDIO).put("vae_name", VAE_AUDIO)
        }
        wf.inputs(N_SHIFT).put("shift_video", p.shiftVideoProCestu(referencni).toDouble())
        wf.inputs(N_SHIFT).put("shift_audio", p.shiftAudio.toDouble())
    }

    private fun patchCommon(wf: JSONObject, p: GenParams, scene: AioScene) {
        patchModels(wf, p, referencni = scene.mode.usesRefWeights, vlastniPlati = vlastniModelPlati(scene.mode))

        val res = scene.platno?.let { (w, h) -> cz.promptlab.h3video.data.Resolution(w, h) }
            ?: if (scene.mode == AioMode.REFERENCE) rozliseniPrvni(p) else p.resolution
        val frames = if (scene.mode == AioMode.EXTEND) {
            val (kontext, cil, _) = planExtend(scene.seconds)
            if (wf.optJSONObject(N_EXTEND_CONTEXT)?.optString("class_type") ==
                "MiniMaxH3ExistingVideoMaskedContext"
            ) {
                wf.inputs(N_EXTEND_CONTEXT).put("context_length", kontext)
            }
            cil
        } else scene.frames

        wf.inputs(N_COND).apply {

            put("prompt", cz.promptlab.h3video.data.PovLora.sSpoustecem(cz.promptlab.h3video.data.aioPromptSDialogem(scene), p.extraLoras))

            if (!scene.mode.fixedSize) {
                put("width", res.width)
                put("height", res.height)
                put("length", frames)
            }

            if (has("ref_image_size")) put("ref_image_size", p.refImageSize)
        }

        wf.inputs(N_NOISE).put("noise_seed", p.seed)
        wf.inputs(N_SCHEDULER).put("steps", p.steps)

        wf.inputs(N_SCHEDULER).put(
            "scheduler",
            if (scene.mode.usesRefWeights) p.schedulerForRefPath else p.scheduler
        )
        if (wf.optJSONObject(N_SAMPLER_SELECT)?.optString("class_type") == "KSamplerSelect") {
            wf.inputs(N_SAMPLER_SELECT).put("sampler_name", p.sampler)
        }

        insertModelChain(wf, p, referencni = scene.mode.usesRefWeights)
        insertCacheBust(wf, p, scene)
    }

    private fun insertModelChain(wf: JSONObject, p: GenParams, referencni: Boolean = false) {
        var model = link(N_UNET, 0)
        var nextId = 100
        fun newId(): String = (nextId++).toString()

        if (p.detaily) {
            wf.put(N_DETAILY, node(DetailyLora.TRIDA, "Detaily", JSONObject()
                .put("model", model).put("lora_name", DetailyLora.SOUBOR)
                .put("strength", DetailyLora.sila(p.detailySila)).put("low_vram", false)))
            model = link(N_DETAILY)
        }

        p.extraLoras.filter { it.name.isNotBlank() && it.enabled && it.strength != 0f }
            .forEach { lora ->
                val id = newId()
                wf.put(
                    id, node(
                        "LoraLoaderModelOnly", "LoRA ${lora.name}", JSONObject()
                            .put("model", model)
                            .put("lora_name", lora.name)
                            .put("strength_model", lora.strength.toDouble())
                    )
                )
                model = link(id)
            }

        val loraSedi = !(referencni && p.profile.bezReferenci)
        if (p.turboLoraOn && p.turboLora.isNotBlank() && loraSedi) {
            val id = newId()
            wf.put(
                id, node(
                    "LoraLoaderModelOnly", "Turbo LoRA", JSONObject()
                        .put("model", model)
                        .put("lora_name", p.turboLoraProCestu(referencni))
                        .put("strength_model", p.turboLoraStrength.toDouble())
                )
            )
            model = link(id)
        }

        if (p.sageAttention) {
            val id = newId()
            wf.put(
                id, node(
                    "MiniMaxH3MemoryEfficientSageAttentionPatch", "Sage Attention",
                    JSONObject().put("model", model)
                )
            )
            model = link(id)
        } else {

            val id = newId()
            wf.put(
                id, node(
                    "ModelAttentionBackend", "Attention",
                    JSONObject().put("model", model).put("attention", p.pozornost.backend)
                )
            )
            model = link(id)
        }

        if (p.teaCache) {
            val id = newId()
            wf.put(
                id, node(
                    "MiniMaxH3TeaCache", "TeaCache", JSONObject()
                        .put("model", model)
                        .put("rel_l1_thresh", 0.15)
                        .put("start_step", 2)
                        .put("end_step", -2)
                        .put("total_steps", p.steps)
                )
            )
            model = link(id)
        }

        if (p.livePreview) {
            wf.put(
                N_PREVIEW, node(
                    "ModelPreviewOverrideKJ", "Model Preview Override", JSONObject()
                        .put("model", model)
                        .put("max_resolution", 512)
                        .put("jpeg_quality", 70)
                        .put("suppress_default_preview", true)

                        .put("preview_frames", 8)
                        .put("preview_fps", 12)
                        .put("tiny_vae", TAEH3)
                )
            )
            model = link(N_PREVIEW)
        }

        wf.inputs(N_SHIFT).put("model", model)
    }

    private fun insertCacheBust(wf: JSONObject, p: GenParams, scene: AioScene) =
        insertCacheBust(wf, otisk = fingerprint(p, scene))

    private fun insertCacheBust(
        wf: JSONObject,
        p: GenParams,
        prompt: String,
        soubory: List<String>,
        frames: Int,
    ) = insertCacheBust(
        wf,
        otisk = JSONObject()
            .put("mode", "talk")
            .put("prompt", prompt)
            .put("seed", p.seed)
            .put("steps", p.steps)
            .put("width", p.resolution.width)
            .put("height", p.resolution.height)
            .put("frames", frames)
            .put("files", JSONArray().also { arr -> soubory.forEach { arr.put(it) } })
            .toString()
    )

    private fun insertCacheBust(wf: JSONObject, otisk: String) {
        wf.put(
            N_CACHE_BUST, node(
                "H3CacheBust", "Zneplatnění mezipaměti", JSONObject()
                    .put("clip", link(N_CLIP))
                    .put("fingerprint", otisk)
            )
        )
        wf.keys().asSequence().toList().forEach { id ->
            if (id == N_CACHE_BUST) return@forEach
            val inputs = wf.optJSONObject(id)?.optJSONObject("inputs") ?: return@forEach
            inputs.keys().asSequence().toList().forEach { key ->
                val v = inputs.opt(key)
                if (v is JSONArray && v.length() == 2 && v.optString(0) == N_CLIP && v.optInt(1) == 0) {
                    inputs.put(key, link(N_CACHE_BUST))
                }
            }
        }
    }

    fun fingerprint(p: GenParams, scene: AioScene): String = JSONObject()
        .put("mode", scene.mode.kod)
        .put("prompt", cz.promptlab.h3video.data.PovLora.sSpoustecem(cz.promptlab.h3video.data.aioPromptSDialogem(scene), p.extraLoras))
        .put("seed", p.seed)
        .put("steps", p.steps)

        .apply {
            if (!scene.mode.fixedSize) {
                put("width", scene.platno?.first ?: p.resolution.width)
                put("height", scene.platno?.second ?: p.resolution.height)
                put("frames", scene.frames)
            } else {
                put("seconds", scene.seconds)
            }
        }
        .put("files", JSONArray().also { arr ->
            scene.uploadImages.forEach { arr.put(it.name + ":" + it.length()) }
            scene.uploadVideo?.let { arr.put(it.name + ":" + it.length()) }

            scene.uploadAudios.forEach { arr.put(it.name + ":" + it.length() + ":" + it.lastModified()) }
        })
        .put("keys", JSONArray().also { arr ->
            scene.keysWithImage.forEach { arr.put(it.position) }
        })

        .put("sheet", "${scene.sheetPanels}:${scene.sheetPhotoreal}")
        .toString()

    private fun buildCharSheet(
        wf: JSONObject,
        p: GenParams,
        scene: AioScene,
        images: List<String>,
    ): JSONObject {
        var nextId = 200
        fun newId(): String = (nextId++).toString()

        wf.inputs(N_CLIP).put("clip_name", p.clipName)
        wf.inputs(N_NOISE).put("noise_seed", p.seed)

        wf.inputs(N_SHEET_PROMPT).put("string_a", scene.prompt.trim())
        if (scene.sheetPhotoreal && wf.has(N_SHEET_STYLE_REAL)) {
            wf.inputs(N_SHEET_PROMPT).put("string_b", link(N_SHEET_STYLE_REAL))
        }

        images.forEachIndexed { idx, name ->
            val id = newId()
            wf.put(id, loadImage(name, "Reference ${idx + 1}"))
            wf.inputs(N_COND).put("ref_images.ref_image_$idx", link(id))
        }

        var model = link(N_UNET, 0)
        if (p.sageAttention) {
            val id = newId()
            wf.put(
                id, node(
                    "MiniMaxH3MemoryEfficientSageAttentionPatch", "Sage Attention",
                    JSONObject().put("model", model)
                )
            )
            model = link(id)
        } else {

            val id = newId()
            wf.put(
                id, node(
                    "ModelAttentionBackend", "Attention",
                    JSONObject().put("model", model).put("attention", p.pozornost.backend)
                )
            )
            model = link(id)
        }
        if (p.livePreview) {
            wf.put(
                N_PREVIEW, node(
                    "ModelPreviewOverrideKJ", "Model Preview Override", JSONObject()
                        .put("model", model)
                        .put("max_resolution", 512)
                        .put("jpeg_quality", 70)
                        .put("suppress_default_preview", true)
                        .put("preview_frames", 8)
                        .put("preview_fps", 12)
                        .put("tiny_vae", TAEH3)
                )
            )
            model = link(N_PREVIEW)
        }
        wf.inputs(N_GUIDER).put("model", model)
        wf.inputs(N_SCHEDULER).put("model", model)

        insertCacheBust(wf, p, scene)
        return wf
    }

    private fun buildUpscale(wf: JSONObject, scene: AioScene, video: String?): JSONObject {
        wf.inputs("1").put("file", video.orEmpty())
        when (scene.upscaler) {
            Upscaler.SEEDVR2 -> if (wf.optJSONObject("5")?.optString("class_type") == "SeedVR2VideoUpscaler") {
                wf.inputs("5").put("resolution", scene.upscaleResolution)
            }
            Upscaler.RTX -> if (wf.optJSONObject("3")?.optString("class_type") == "RTXVideoSuperResolution") {
                wf.inputs("3").put("resize_type", "scale by multiplier")
                wf.inputs("3").put("resize_type.scale", scene.upscaleMultiplier)
                if (!wf.inputs("3").has("strength")) wf.inputs("3").put("strength", 1.0)
                if (!wf.inputs("3").has("image_encoding")) wf.inputs("3").put("image_encoding", "8-bit RGB")
            }

            Upscaler.RECAVSR -> Unit
        }
        return wf
    }

    private fun node(cls: String, title: String, inputs: JSONObject) = JSONObject()
        .put("inputs", inputs)
        .put("class_type", cls)
        .put("_meta", JSONObject().put("title", title))

    private fun loadImage(name: String, title: String) =
        node("LoadImage", title, JSONObject().put("image", name))

    private fun link(node: String, slot: Int = 0) = JSONArray().put(node).put(slot)

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        null -> Stage.SAMPLING
        "CLIPLoader", "UNETLoader", "VAELoader", "MiniMaxH3SigmaShift",
        "LoraLoaderModelOnly", "MiniMaxH3MemoryEfficientSageAttentionPatch",
        "ModelPreviewOverrideKJ", "MiniMaxH3TeaCache",
        "SeedVR2LoadDiTModel", "SeedVR2LoadVAEModel", "ReCaVSRLoader" -> Stage.MODELS

        "LoadImage", "LoadVideo", "LoadAudio", "GetVideoComponents",
        "MiniMaxH3CustomKeyframes", "MiniMaxH3ExistingVideoMaskedContext",
        "H3IdentityAnchor", "H3CacheBust" -> Stage.REFERENCES

        "MiniMaxH3ImageToVideo", "MiniMaxH3ReferenceToVideo", "BasicGuider",
        "RandomNoise", "BasicScheduler", "KSamplerSelect",
        "PrimitiveStringMultiline", "StringConcatenate" -> Stage.ENCODING

        "SamplerCustomAdvanced", "SeedVR2VideoUpscaler", "RTXVideoSuperResolution", "ReCaVSRUpscale" -> Stage.SAMPLING

        "VAEDecode", "VAEDecodeAudio" -> Stage.DECODING

        "CreateVideo", "SaveVideo", "MiniMaxH3MotionContextTrim",
        "MiniMaxH3AssembleExtension", "H3AudioJoinSmooth",
        "ImageFromBatch", "ImageStitch", "SaveImage" -> Stage.MUXING

        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "CLIPLoader", "UNETLoader", "VAELoader",
        "SeedVR2LoadDiTModel", "SeedVR2LoadVAEModel", "ReCaVSRLoader" -> 0.00f to 0.03f

        "MiniMaxH3SigmaShift", "LoraLoaderModelOnly",
        "MiniMaxH3MemoryEfficientSageAttentionPatch", "ModelPreviewOverrideKJ" -> 0.03f to 0.04f

        "LoadImage", "LoadVideo", "LoadAudio", "GetVideoComponents",
        "MiniMaxH3CustomKeyframes", "MiniMaxH3ExistingVideoMaskedContext",
        "H3IdentityAnchor", "H3CacheBust" -> 0.04f to 0.055f

        "MiniMaxH3ImageToVideo", "MiniMaxH3ReferenceToVideo" -> 0.055f to 0.075f
        "BasicGuider", "RandomNoise", "BasicScheduler", "KSamplerSelect",
        "PrimitiveStringMultiline", "StringConcatenate" -> 0.075f to 0.08f

        "SamplerCustomAdvanced", "SeedVR2VideoUpscaler",
        "RTXVideoSuperResolution", "ReCaVSRUpscale" -> 0.08f to 0.86f

        "VAEDecodeAudio" -> 0.86f to 0.87f
        "VAEDecode" -> 0.87f to 0.89f
        "CreateVideo", "SaveVideo", "MiniMaxH3MotionContextTrim",
        "MiniMaxH3AssembleExtension", "H3AudioJoinSmooth",
        "ImageFromBatch", "ImageStitch", "SaveImage" -> 0.89f to 0.90f

        else -> 0.08f to 0.86f
    }

    fun reportsSteps(cls: String?): Boolean =
        cls == "SamplerCustomAdvanced" || cls == "SeedVR2VideoUpscaler" || cls == "ReCaVSRUpscale"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
