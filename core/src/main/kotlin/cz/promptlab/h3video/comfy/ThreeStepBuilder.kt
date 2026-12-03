package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.LoraEntry
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object ThreeStepBuilder {

    const val N_PROMPT = "14"

    const val N_SEKUNDY = "20"

    const val N_ROZLISENI = "22"

    const val N_SEED = "37"

    const val N_SAVE = "4"

    const val N_ATTENTION = "40"

    const val ATTENTION_RYCHLA = "comfy kitchen attention"
    const val ATTENTION_PYTORCH = "pytorch attention"

    const val N_LORA_PREDLOHA = "41"

    const val N_SHIFT = "42"

    const val LORA_ID_OD = 9001

    const val MPX_PRVNI_PRUCHOD = 0.2

    const val ZVETSENI = 1.5811f
    const val KROKY = 3
    const val SAMPLER = "euler"
    const val SCHEDULER = "simple"
    const val SHIFT_OBRAZ = 12f
    const val SHIFT_ZVUK = 3f

    const val N_PLANOVAC = "8"
    const val N_ROZDELENI = "3"
    const val N_SAMPLER = "29"
    const val N_UNET = "34"
    val N_ZVETSENI = listOf("302", "303")
    val N_PRUVODCI = listOf("33", "35")
    const val N_NAHLED = "3050"
    const val TAEH3 = "taeh3.safetensors"

    const val MIN_SEKUND = 2.0
    const val MAX_SEKUND = 15.0

    private fun aspectLabel(a: Aspect): String = a.comfyValue

    fun template(): String =
        ZdrojeRegistr.text("workflow_h3_3step")

    data class Nastaveni(
        val mpx: Float = MPX_PRVNI_PRUCHOD.toFloat(),
        val zvetseni: Float = ZVETSENI,
        val kroky: Int = KROKY,
        val sampler: String = SAMPLER,
        val scheduler: String = SCHEDULER,
        val shiftObraz: Float = SHIFT_OBRAZ,
        val shiftZvuk: Float = SHIFT_ZVUK,
        val unet: String = "",
        val vernost: String = "max",
        val nahled: Boolean = false,
    ) {
        companion object {
            fun z(p: cz.promptlab.h3video.data.GenParams) = Nastaveni(
                p.tkMpx, p.tkZvetseni, p.tkKroky, p.tkSampler, p.tkScheduler,

                p.tkShiftObraz, p.shiftAudio, p.tkUnet, p.tkVernost, p.livePreview,
            )
        }
    }

    fun rozmery(aspect: Aspect, n: Nastaveni): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        val (w, h) = cz.promptlab.h3video.data.Resolution.calc(aspect, n.mpx)
        fun zv(a: Int) = Math.round(a * n.zvetseni / 32.0).toInt() * 32
        return (w to h) to (zv(w) to zv(h))
    }

    fun build(prompt: String, sekundy: Double, aspect: Aspect, seed: Long,
        rychlaPozornost: Boolean = true,
        lory: List<LoraEntry> = emptyList(),
        reference: List<String> = emptyList(),
        nastaveni: Nastaveni = Nastaveni(),
    ): JSONObject =
        build(template(), prompt, sekundy, aspect, seed, rychlaPozornost, lory, reference, nastaveni)

    fun build(
        template: String, prompt: String, sekundy: Double, aspect: Aspect, seed: Long,
        rychlaPozornost: Boolean = true,
        lory: List<LoraEntry> = emptyList(),
        reference: List<String> = emptyList(),
        nastaveni: Nastaveni = Nastaveni(),
    ): JSONObject {
        val wf = JSONObject(template)
        val n = nastaveni

        wf.getJSONObject(N_PROMPT).getJSONObject("inputs")
            .put("value", prompt.trim())

        wf.getJSONObject(N_SEKUNDY).getJSONObject("inputs")
            .put("value", sekundy.coerceIn(MIN_SEKUND, MAX_SEKUND))

        wf.getJSONObject(N_ROZLISENI).getJSONObject("inputs").apply {
            put("aspect_ratio", aspectLabel(aspect))
            put("megapixels", n.mpx.toString().toDouble())
        }

        N_ZVETSENI.forEach { id ->
            wf.getJSONObject(id).getJSONObject("inputs").put(
                "expression",
                "round(a*%s/32)*32".format(java.util.Locale.US, formatCislo(n.zvetseni)),
            )
        }

        wf.getJSONObject(N_PLANOVAC).getJSONObject("inputs").apply {
            put("steps", n.kroky)
            put("scheduler", n.scheduler)
        }
        wf.getJSONObject(N_ROZDELENI).getJSONObject("inputs").put("step", n.kroky)
        wf.getJSONObject(N_SAMPLER).getJSONObject("inputs").put("sampler_name", n.sampler)
        wf.getJSONObject(N_SHIFT).getJSONObject("inputs").apply {
            put("shift_video", n.shiftObraz.toString().toDouble())
            put("shift_audio", n.shiftZvuk.toString().toDouble())
        }
        if (n.unet.isNotBlank()) {
            wf.getJSONObject(N_UNET).getJSONObject("inputs").put("unet_name", n.unet)
        }

        wf.getJSONObject(N_SEED).getJSONObject("inputs")
            .put("noise_seed", seed)

        wf.getJSONObject(N_SAVE).getJSONObject("inputs")
            .put("filename_prefix", "video/h3_3step")

        wf.getJSONObject(N_ATTENTION).getJSONObject("inputs").put(
            "attention",
            if (rychlaPozornost) ATTENTION_RYCHLA else ATTENTION_PYTORCH,
        )

        nasadLory(wf, lory)
        nasadReference(wf, reference, prompt, n.vernost)
        if (n.nahled) nasadNahled(wf)

        return wf
    }

    private fun formatCislo(x: Float): String =
        java.math.BigDecimal(x.toDouble()).setScale(4, java.math.RoundingMode.HALF_UP)
            .stripTrailingZeros().toPlainString()

    private fun nasadNahled(wf: JSONObject) {
        wf.put(
            N_NAHLED, JSONObject()
                .put("class_type", "ModelPreviewOverrideKJ")
                .put(
                    "inputs", JSONObject()
                        .put("model", JSONArray().put(N_ATTENTION).put(0))
                        .put("max_resolution", 512)
                        .put("jpeg_quality", 70)
                        .put("suppress_default_preview", true)
                        .put("preview_frames", 8)
                        .put("preview_fps", 12)
                        .put("tiny_vae", TAEH3),
                )
                .put("_meta", JSONObject().put("title", "Model Preview Override")),
        )
        N_PRUVODCI.forEach {
            wf.getJSONObject(it).getJSONObject("inputs").put("model", JSONArray().put(N_NAHLED).put(0))
        }
    }

    val N_PODMINKY = listOf("16", "19")
    const val N_VIDEO_VAE = "7"
    const val N_AUDIO_VAE = "13"
    const val REF_ID_OD = 700
    const val MAX_REFERENCI = 4

    private fun nasadReference(
        wf: JSONObject, reference: List<String>, prompt: String, vernost: String = "max",
    ) {
        val fotky = reference.filter { it.isNotBlank() }.take(MAX_REFERENCI)
        if (fotky.isEmpty()) return
        fotky.forEachIndexed { i, jmeno ->
            wf.put(
                (REF_ID_OD + i).toString(),
                JSONObject()
                    .put("class_type", "LoadImage")
                    .put("inputs", JSONObject().put("image", jmeno)),
            )
        }
        N_PODMINKY.forEach { id ->
            val stare = wf.getJSONObject(id).getJSONObject("inputs")
            val nove = JSONObject()
                .put("clip", stare.getJSONArray("clip"))
                .put("prompt", stare.get("prompt"))
                .put("width", stare.get("width"))
                .put("height", stare.get("height"))
                .put("length", stare.get("length"))
                .put("ref_image_size", vernost)
                .put("vae", JSONArray().put(N_VIDEO_VAE).put(0))
                .put("audio_vae", JSONArray().put(N_AUDIO_VAE).put(0))
            fotky.indices.forEach { i ->
                nove.put("ref_images.ref_image_$i", JSONArray().put((REF_ID_OD + i).toString()).put(0))
            }
            wf.put(
                id,
                JSONObject()
                    .put("class_type", "MiniMaxH3ReferenceToVideo")
                    .put("inputs", nove),
            )
        }
        if (!prompt.contains("<Picture", ignoreCase = true)) {
            val znacky = fotky.indices.joinToString(", ") { "<Picture ${it + 1}>" }
            wf.getJSONObject(N_PROMPT).getJSONObject("inputs")
                .put("value", "Reference images: $znacky.\n\n" + prompt.trim())
        }
    }

    private fun nasadLory(wf: JSONObject, lory: List<LoraEntry>) {
        var predchozi = N_LORA_PREDLOHA
        lory.filter { it.enabled && it.name.isNotBlank() }
            .forEachIndexed { i, l ->
                val id = (LORA_ID_OD + i).toString()
                wf.put(
                    id, JSONObject()
                        .put("class_type", "LoraLoaderModelOnly")
                        .put(
                            "inputs", JSONObject()
                                .put("model", JSONArray().put(predchozi).put(0))
                                .put("lora_name", l.name)
                                .put("strength_model", l.strength.toDouble())
                        )
                        .put("_meta", JSONObject().put("title", "LoRA " + l.name))
                )
                predchozi = id
            }
        if (predchozi != N_LORA_PREDLOHA) {
            wf.getJSONObject(N_SHIFT).getJSONObject("inputs")
                .put("model", JSONArray().put(predchozi).put(0))
        }
    }

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().associateWith { wf.getJSONObject(it).optString("class_type") }

    fun stageForClass(cls: String?): String? = when (cls) {
        "SamplerCustomAdvanced" -> t("Generuji")
        "MinimaxH3LatentUpscaler3D" -> t("Zvětšuji")
        "VAEDecode", "VAEDecodeAudio" -> t("Skládám obraz")
        "SaveVideo" -> t("Ukládám")
        else -> null
    }
}
