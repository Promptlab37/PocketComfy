package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object AngleBuilder {

    const val N_IMAGE = "41"
    const val N_PROMPT = "103"
    const val N_PROMPT_ZAPORNY = "100"
    const val N_LORA_UHLY = "110"
    const val N_SAMPLER = "105"
    const val N_SAVE = "9"

    const val STEPS = 8

    const val SPOUSTEC = "<sks>"

    val AZIMUTY: List<Pair<String, String>> = listOf(
        "front view" to "zepředu",
        "front-right quarter view" to "zprava zepředu",
        "right side view" to "zprava",
        "back-right quarter view" to "zprava zezadu",
        "back view" to "zezadu",
        "back-left quarter view" to "zleva zezadu",
        "left side view" to "zleva",
        "front-left quarter view" to "zleva zepředu",
    )

    val VYSKY: List<Pair<String, String>> = listOf(
        "low-angle shot" to "podhled",
        "eye-level shot" to "v úrovni očí",
        "elevated shot" to "mírný nadhled",
        "high-angle shot" to "nadhled",
    )

    val ODSTUPY: List<Pair<String, String>> = listOf(
        "close-up" to "detail",
        "medium shot" to "polocelek",
        "wide shot" to "celek",
    )

    const val POZ = 96

    fun uhelProSmer(smer: Int): Float = (smer.coerceIn(AZIMUTY.indices) * 45).toFloat()

    fun smerZUhlu(stupne: Float): Int {
        val norm = ((stupne % 360f) + 360f) % 360f
        return (Math.round(norm / 45f) % AZIMUTY.size)
    }

    val VYSKA_STUPNE = listOf(-30f, 0f, 30f, 60f)

    fun uhelProVysku(vyska: Int): Float = VYSKA_STUPNE[vyska.coerceIn(VYSKY.indices)]

    fun vyskaZUhlu(stupne: Float): Int {
        val omezene = stupne.coerceIn(VYSKA_STUPNE.first(), VYSKA_STUPNE.last())
        return VYSKA_STUPNE.indices.minByOrNull { kotlin.math.abs(VYSKA_STUPNE[it] - omezene) } ?: 1
    }

    val ODSTUP_POMER = listOf(0.42f, 0.66f, 0.92f)

    fun pomerProOdstup(odstup: Int): Float = ODSTUP_POMER[odstup.coerceIn(ODSTUPY.indices)]

    fun odstupZPomeru(pomer: Float): Int =
        ODSTUP_POMER.indices.minByOrNull { kotlin.math.abs(ODSTUP_POMER[it] - pomer) } ?: 1

    fun prompt(azimut: Int, vyska: Int, odstup: Int): String = listOf(
        SPOUSTEC,
        AZIMUTY[azimut.coerceIn(AZIMUTY.indices)].first,
        VYSKY[vyska.coerceIn(VYSKY.indices)].first,
        ODSTUPY[odstup.coerceIn(ODSTUPY.indices)].first,
    ).joinToString(" ")

    fun popis(azimut: Int, vyska: Int, odstup: Int): String = listOf(
        AZIMUTY[azimut.coerceIn(AZIMUTY.indices)].second,
        VYSKY[vyska.coerceIn(VYSKY.indices)].second,
        ODSTUPY[odstup.coerceIn(ODSTUPY.indices)].second,
    ).joinToString(", ") { t(it) }

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_qwen_angle").also { cached = it }

    fun build(seed: Long, images: List<String>,
        azimut: Int, vyska: Int, odstup: Int, sila: Float = 1f,
    ): JSONObject = build(template(), seed, images, azimut, vyska, odstup, sila)

    fun build(
        template: String, seed: Long, images: List<String>,
        azimut: Int, vyska: Int, odstup: Int, sila: Float = 1f,
    ): JSONObject {
        val wf = JSONObject(template)
        wf.inputs(N_IMAGE).put("image", images.getOrElse(0) { "" })
        wf.inputs(N_SAMPLER).put("seed", seed)
        wf.inputs(N_PROMPT).put("prompt", prompt(azimut, vyska, odstup))

        wf.inputs(N_PROMPT_ZAPORNY).put("prompt", "")
        wf.inputs(N_LORA_UHLY).put("strength_model", sila.toDouble())
        return wf
    }

    private fun JSONObject.inputs(node: String): JSONObject =
        getJSONObject(node).getJSONObject("inputs")

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader" -> Stage.MODELS
        "LoadImage", "FluxKontextImageScale" -> Stage.REFERENCES
        "TextEncodeQwenImageEditPlus", "FluxKontextMultiReferenceLatentMethod",
        "ModelSamplingAuraFlow", "CFGNorm", "VAEEncode" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecode", "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader" -> 0.00f to 0.10f
        "LoadImage", "FluxKontextImageScale" -> 0.10f to 0.12f
        "TextEncodeQwenImageEditPlus", "FluxKontextMultiReferenceLatentMethod",
        "ModelSamplingAuraFlow", "CFGNorm", "VAEEncode" -> 0.12f to 0.18f
        "KSampler" -> 0.18f to 0.84f
        "VAEDecode" -> 0.84f to 0.89f
        "SaveImage" -> 0.89f to 0.90f
        else -> 0.18f to 0.84f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
