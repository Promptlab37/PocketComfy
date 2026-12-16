package cz.promptlab.h3video.data

import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Pozornost(val backend: String, private val titleCs: String) {
    KITCHEN("comfy kitchen attention", "Comfy Kitchen"),
    SAGE("", "Sage Attention"),
    PLNA("pytorch attention", "PyTorch");

    val title: String get() = t(titleCs)

    companion object {

        fun proKartu(p: Pozornost, sSage: Boolean): Pozornost = if (!sSage && p == SAGE) KITCHEN else p
    }
}

data class GenParams(
    val mode: Mode = Mode.ALLINONE,
    val profile: Profile = Profile.TURBO,

    val turboLora: String = REF2V_TURBO8,

    val turboLoraOn: Boolean = true,
    val turboLoraStrength: Float = TURBO.STRENGTH.toFloat(),
    val prompt: String = "",
    val aspect: Aspect = Aspect.LANDSCAPE_16_9,
    val megapixels: Float = 0.4f,

    val refImageSize: String = "match",
    val steps: Int = 8,
    val sampler: String = "euler",
    val scheduler: String = "simple",
    val seed: Long = 0L,
    val randomSeed: Boolean = true,
    val shiftVideo: Float = 12f,
    val shiftAudio: Float = 3f,

    val pozornost: Pozornost = Pozornost.KITCHEN,

    val qwen21Dvak: Boolean = false,

    val qwen21Detailer: Boolean = false,

    val flux3Pup: Boolean = true,

    val flux3PupOdvazany: Boolean = true,

    val qwen21Vylepsit: Boolean = true,

    val sensenovaTurbo: Boolean = false,

    val sbListModel: String = "qwen21",

    val sensenovaVylepsit: Boolean = true,

    val sensenovaSamooprava: Boolean = true,

    val obrazekVylepsit: Boolean = true,

    val tkMpx: Float = cz.promptlab.h3video.comfy.ThreeStepBuilder.MPX_PRVNI_PRUCHOD.toFloat(),
    val tkZvetseni: Float = cz.promptlab.h3video.comfy.ThreeStepBuilder.ZVETSENI,
    val tkKroky: Int = cz.promptlab.h3video.comfy.ThreeStepBuilder.KROKY,
    val tkSampler: String = cz.promptlab.h3video.comfy.ThreeStepBuilder.SAMPLER,
    val tkScheduler: String = cz.promptlab.h3video.comfy.ThreeStepBuilder.SCHEDULER,
    val tkShiftObraz: Float = cz.promptlab.h3video.comfy.ThreeStepBuilder.SHIFT_OBRAZ,
    val tkShiftZvuk: Float = cz.promptlab.h3video.comfy.ThreeStepBuilder.SHIFT_ZVUK,

    val tkUnet: String = "",

    val tkVernost: String = "max",

    val clipName: String = CLIP_NVFP4,

    val livePreview: Boolean = true,

    val teaCache: Boolean = false,

    val extraLoras: List<LoraEntry> = emptyList(),

    val detaily: Boolean = false,
    val detailySila: Float = cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI,

    val imageLoras: Map<String, List<EditLora>> = emptyMap(),

    val rewriteHudba: Boolean = false,

    val zimageModel: String = "qwen21",

    val zimageKroky: Int = 0,

    val zimageCfg: Float = 0f,

    val sbListKroky: Int = 0,
    val sbListCfg: Float = 0f,

    val seconds: Int = 8,

    val unetFl2va: String = "",
) {
    val resolution: Resolution get() = Resolution.of(aspect, megapixels)
    val frames: Int get() = framesForSeconds(seconds)

    val vlastniUnet: String get() = unetJenFl2va(unetFl2va)
    val realSeconds: Float get() = frames / 24f
    val sageAttention: Boolean get() = pozornost == Pozornost.SAGE

    val nativeResolution: Resolution get() = nativeCanvas(aspect)

    val isNativeResolution: Boolean get() = resolution == nativeResolution

    val aboveNative: Boolean get() = resolution.pixels > nativeResolution.pixels * 1.35

    val nativeOverhead: Int
        get() = maxOf(
            0,
            ((resolution.pixels.toDouble() / nativeResolution.pixels - 1.0) * 100).toInt()
        )

    val imageSlots: Int
        get() = when (mode) {

            Mode.PROJEKT, Mode.CHAT -> 0
            Mode.TALK -> MAX_SPEAKERS

            Mode.SCENAR -> 40
            Mode.ALLINONE -> AioScene.MAX_REFS

            Mode.LONG -> AioScene.MAX_REFS

            Mode.EDIT -> 2
            Mode.UPSCALE -> 1

            Mode.IMAGE -> 0

            Mode.H3IMAGE -> H3ImageScene.MAX_FOTEK

            Mode.SBLIST -> 0

            Mode.THREESTEP -> cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI
            Mode.MUSIC -> 0
            Mode.RESTORE -> 1

            Mode.DANCE -> 1

            Mode.ANIMATE -> 1

            Mode.POHYB -> 1

            Mode.UPRAVA_VIDEA -> AioScene.MAX_REFS
            Mode.VYLEPSENI_VIDEA -> 0

            Mode.LONGMM -> LongMmScene.MAX_REFERENCI

            Mode.SBFILM -> SbKnihovnaFilm.MAX_FOTEK + SbMistoDeje.MAX_OBRAZKU

            Mode.PREVIS -> PrevisScene.MAX_POSTAV

            Mode.ANGLE -> 1

            Mode.MODEL3D -> 4

            Mode.FACESWAP -> 3

            Mode.INPAINT -> 2
        }

    val schedulerForRefPath: String
        get() = if (scheduler == profile.scheduler && profile.schedulerRef.isNotBlank())
            profile.schedulerRef else scheduler

    fun turboLoraProCestu(referencni: Boolean): String =
        if (!referencni && profile == Profile.TURBO && turboLora == REF2V_TURBO8) TURBO8_LORA else turboLora

    fun shiftVideoProCestu(referencni: Boolean): Float =
        if (!referencni && profile == Profile.TURBO && turboLora == REF2V_TURBO8 && shiftVideo == Profile.TURBO.shiftVideo)
            TURBO8_SHIFT else shiftVideo
}

fun GenParams.obrazovyBeh(): GenParams =
    if (mode == Mode.SBLIST) copy(
        zimageModel = cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.id,
        zimageKroky = sbListKroky,
        zimageCfg = sbListCfg,
    ) else this

enum class Aspect(val comfyValue: String, val label: String, val w: Int, val h: Int) {
    LANDSCAPE_16_9("16:9 (Widescreen)", "16:9", 16, 9),
    PORTRAIT_9_16("9:16 (Portrait Widescreen)", "9:16", 9, 16),
    SQUARE_1_1("1:1 (Square)", "1:1", 1, 1),
    LANDSCAPE_4_3("4:3 (Standard)", "4:3", 4, 3),
    PORTRAIT_3_4("3:4 (Portrait Standard)", "3:4", 3, 4),
    LANDSCAPE_3_2("3:2 (Photo)", "3:2", 3, 2),
    PORTRAIT_2_3("2:3 (Portrait Photo)", "2:3", 2, 3),
    ULTRAWIDE_21_9("21:9 (Ultrawide)", "21:9", 21, 9),
    ;

    val pomer: Float get() = w.toFloat() / h

    companion object {

        fun nejblizsi(sirka: Int, vyska: Int): Aspect? {
            if (sirka <= 0 || vyska <= 0) return null
            val cil = kotlin.math.ln(sirka.toFloat() / vyska)
            return entries.minByOrNull { kotlin.math.abs(kotlin.math.ln(it.pomer) - cil) }
        }
    }
}

fun unetJenFl2va(unet: String): String =
    if (unet.contains("singularity", ignoreCase = true) || unet.contains("ref2va", ignoreCase = true)) "" else unet

fun presnePlatno(sirka: Int, vyska: Int, pixely: Long): Pair<Int, Int> {
    val r = sirka.toDouble() / vyska
    val w = (Math.round(kotlin.math.sqrt(pixely * r) / 32.0) * 32).toInt().coerceAtLeast(64)
    val h = (Math.round(w / r / 32.0) * 32).toInt().coerceAtLeast(64)
    return w to h
}

data class Resolution(val width: Int, val height: Int) {
    val label: String get() = "${width}×${height}"
    val shortEdge: Int get() = minOf(width, height)
    val pixels: Long get() = width.toLong() * height

    companion object {
        fun of(aspect: Aspect, megapixels: Float): Resolution {

            if (kotlin.math.abs(megapixels - nativeMegapixels(aspect)) < 0.004f) {
                return nativeCanvas(aspect)
            }
            val (w, h) = calc(aspect, megapixels)
            return Resolution(w, h)
        }

        fun calc(aspect: Aspect, megapixels: Float, multiple: Int = 32): Pair<Int, Int> {
            val total = megapixels.toDouble() * 1024.0 * 1024.0
            val scale = sqrt(total / (aspect.w * aspect.h))
            val w = (aspect.w * scale / multiple).roundToInt() * multiple
            val h = (aspect.h * scale / multiple).roundToInt() * multiple
            return w to h
        }
    }
}

fun nativeCanvas(aspect: Aspect): Resolution {
    val ratio = aspect.w.toDouble() / aspect.h
    var w: Double
    var h: Double
    if (ratio >= 1.0) {
        w = NATIVE_SHORT_EDGE * ratio; h = NATIVE_SHORT_EDGE.toDouble()
    } else {
        w = NATIVE_SHORT_EDGE.toDouble(); h = NATIVE_SHORT_EDGE / ratio
    }
    val cap = NATIVE_SHORT_EDGE.toDouble() * NATIVE_LONG_EDGE
    if (w * h > cap) {
        val s = sqrt(cap / (w * h))
        w *= s; h *= s
    }

    fun snap(v: Double) = maxOf(32, (Math.rint(v / 32.0) * 32).toInt())
    return Resolution(snap(w), snap(h))
}

fun nativeMegapixels(aspect: Aspect): Float =
    nativeCanvas(aspect).pixels / (1024f * 1024f)

fun sizeStepsFor(aspect: Aspect): List<Float> {
    val native = nativeMegapixels(aspect)
    val bezBlizkych = MEGAPIXEL_STEPS.filter { kotlin.math.abs(it - native) >= 0.04f }
    return (bezBlizkych + native).sorted()
}

fun framesForSeconds(seconds: Number): Int {
    val n = maxOf(5, Math.round(seconds.toDouble() * 24.0).toInt())
    return n + Math.floorMod(5 - Math.floorMod(n, 17), 17)
}

const val MIN_SECONDS = 2
const val MAX_SECONDS = 15
const val TRAINED_MIN_FRAMES = 124

const val CLIP_NVFP4 = "qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors"
const val CLIP_INT8 = "qwen3vl_32b_minimax_h3_int8_convrot.safetensors"

const val TURBO_V4 = "minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors"

const val TURBO8_LORA = "minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors"
const val TURBO8_SHIFT = 6f

const val REF2V_TURBO8 = "minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors"

const val FASTH3_LORA =
    "minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors"

object TURBO {
    const val LORA_FILE = "minimax_h3_turbo_4step_ckpt500_pruned_comfyui.safetensors"
    const val STRENGTH = 1.0

    val KNOWN = listOf(
        LoraProfile(LORA_FILE, "ckpt500 (vyladěné workflow)", steps = 8, shiftVideo = 12.191111f),
        LoraProfile(
            "minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors",
            "v4 step600 EMA (autor doporučuje)", steps = 8, shiftVideo = 12.191111f
        ),
        LoraProfile(
            "minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors",
            "lightx2v 8step v1.0 (544p)", steps = 8, shiftVideo = 12f
        ),
        LoraProfile(
            "minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors",
            "lightx2v 4step v1.0 (768p)", steps = 4, shiftVideo = 6f
        ),
        LoraProfile(
            TURBO8_LORA,
            "lightx2v 8step v1.0 (768p) — nejlepší zvuk", steps = 8, shiftVideo = 6f
        ),

        LoraProfile(
            "minimax_h3_fl2v_turbo_4step_v1.2_768p_comfyui_bf16.safetensors",
            "lightx2v 4step v1.2 (768p)", steps = 4, shiftVideo = 6f
        ),
        LoraProfile(
            "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
            "lightx2v ref2v 4step (pro reference)", steps = 4, shiftVideo = 12f
        ),

        LoraProfile(
            "minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors",
            "lightx2v ref2v 8step v1.0 (768p, pro reference)", steps = 8, shiftVideo = 12f
        ),
        LoraProfile(FASTH3_LORA, "FastH3 4step (bez referencí)", steps = 4, shiftVideo = 12f),
    )

    fun profileFor(file: String): LoraProfile? = KNOWN.firstOrNull { it.file == file }
}

data class LoraProfile(
    val file: String,
    private val labelCs: String,
    val steps: Int,
    val shiftVideo: Float,
) {

    val label: String get() = t(labelCs)
}

enum class Profile(
    private val titleCs: String,
    private val detailCs: String,
    val steps: Int,
    val sampler: String,
    val scheduler: String,
    val shiftVideo: Float,
    val useLora: Boolean,

    val clip: String = CLIP_NVFP4,

    val lora: String = "",

    val schedulerRef: String = "",

    val bezReferenci: Boolean = false,

    val jenReference: Boolean = false,
) {

    TURBO(
        titleCs = "Rychlé",
        detailCs = "lightx2v LoRA, 8 kroků – rychlé",
        steps = 8, sampler = "euler", scheduler = "simple",
        shiftVideo = 12f, useLora = true,
        lora = REF2V_TURBO8,
    ),

    FULL(
        titleCs = "Kvalitní",
        detailCs = "Plný model bez LoRA, 10 kroků – lepší hlas",
        steps = 10, sampler = "euler", scheduler = "beta",
        shiftVideo = 12.191111f, useLora = false,
    ),

    V2_QUALITY(
        titleCs = "Nejvěrnější",
        detailCs = "Bez LoRA, res_multistep, 10 kroků – nejvěrnější",
        steps = 10, sampler = "res_multistep", scheduler = "simple",
        shiftVideo = 12f, useLora = false,
        clip = CLIP_NVFP4,
    ),

    SINGULARITY(
        titleCs = "Ostré HD",
        detailCs = "Singularity, 2 průchody – 480P → HD",
        steps = 12, sampler = "euler", scheduler = "beta",
        shiftVideo = 12f, useLora = true,
        clip = CLIP_NVFP4,
        lora = cz.promptlab.h3video.comfy.SbFilmBuilder.LORA_SINGULARITY,
        jenReference = true,
    ),

    FAST(
        titleCs = "Nejrychlejší",
        detailCs = "FastH3, 4 kroky – nejrychlejší, ale bez referencí",
        steps = 4, sampler = "euler", scheduler = "simple",
        shiftVideo = 12f, useLora = true,
        clip = CLIP_NVFP4,
        lora = FASTH3_LORA,
        bezReferenci = true,
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)

    fun applyTo(p: GenParams): GenParams = p.copy(
        profile = this,
        steps = steps,
        sampler = sampler,
        scheduler = scheduler,
        shiftVideo = shiftVideo,
        turboLoraOn = useLora,

        turboLora = lora.ifBlank { p.turboLora },
        clipName = clip,
    )
}

@cz.promptlab.h3video.util.Immutable
data class LoraEntry(
    val name: String,
    val enabled: Boolean = true,
    val strength: Float = 1f,
)

val SAMPLERS = listOf(
    "euler", "res_multistep", "res_multistep_ancestral", "euler_ancestral",
    "dpmpp_2m", "dpmpp_2m_sde", "dpmpp_3m_sde", "uni_pc", "ddim", "deis", "lcm"
)

val SCHEDULERS = listOf(
    "beta", "simple", "normal", "sgm_uniform", "karras", "exponential",
    "ddim_uniform", "linear_quadratic", "kl_optimal", "bong_tangent", "beta57"
)
