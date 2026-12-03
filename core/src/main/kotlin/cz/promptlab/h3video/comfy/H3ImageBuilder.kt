package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.H3ImageScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONArray
import org.json.JSONObject

object H3ImageBuilder {

    const val UNET = "minimax_h3_image_pruned_int8_convrot.safetensors"
    const val CLIP = "qwen3vl_32b_minimax_h3_int8_convrot.safetensors"
    const val VAE = "minimax_h3_image_vae_fp16.safetensors"

    const val STEPS = 6

    const val N_UNET = "1"
    const val N_CLIP = "2"
    const val N_VAE = "3"
    const val N_COND = "5"
    const val N_ZERO = "6"
    const val N_SAMPLER = "7"
    const val N_DECODE = "8"
    const val N_SAVE = "9"
    const val N_FOTKA = "45"
    const val N_ZMENSIT = "56"
    const val N_NASOBEK = "48"
    const val N_ROZMER = "50"

    const val PREDPONA_LORY = "lora_"

    const val PREDPONA_FOTKY = "foto_"

    data class PePrompty(val t2iSystem: String, val t2iSablona: String, val editSystem: String, val editSablona: String) {
        companion object {
            fun zJson(text: String): PePrompty {
                val j = JSONObject(text)
                return PePrompty(
                    j.getString("t2i_system"), j.getString("t2i_sablona"),
                    j.getString("edit_system"), j.getString("edit_sablona"),
                )
            }
        }
    }

    private var cache: PePrompty? = null

    fun prompty(): PePrompty = cache ?: PePrompty.zJson(ZdrojeRegistr.text("h3image_pe_prompty")).also { cache = it }

    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
    private fun uzel(cls: String, titulek: String, inputs: JSONObject) =
        JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", inputs)

    fun build(
        scene: H3ImageScene, seed: Long, images: List<String>,
        zadani: String = scene.prompt.trim(),
        rozmery: Pair<Int, Int>? = null,
    ): JSONObject {
        val fotky = images.filter { it.isNotBlank() }.take(H3ImageScene.MAX_FOTEK)
        val wf = JSONObject()
        wf.put(N_UNET, uzel("UNETLoader", "MiniMax H3 Image", JSONObject().put("unet_name", UNET).put("weight_dtype", "default")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Textový enkodér", JSONObject().put("clip_name", CLIP).put("type", "minimax").put("device", "default")))
        wf.put(N_VAE, uzel("VAELoader", "VAE", JSONObject().put("vae_name", VAE)))

        val cond = JSONObject().put("clip", link(N_CLIP)).put("vae", link(N_VAE)).put("prompt", zadani)
        if (fotky.isNotEmpty()) {
            wf.put(N_FOTKA, uzel("LoadImage", "Upravovaná fotka", JSONObject().put("image", fotky[0])))
            wf.put(N_ZMENSIT, uzel("ResizeImageMaskNode", "Na ${scene.velikost.mpx} Mpx", JSONObject()
                .put("input", link(N_FOTKA)).put("resize_type", "scale total pixels")
                .put("resize_type.megapixels", scene.velikost.mpx.toDouble()).put("scale_method", "area")))
            wf.put(N_NASOBEK, uzel("ResizeImageMaskNode", "Násobek 32", JSONObject()
                .put("input", link(N_ZMENSIT)).put("resize_type", "scale to multiple")
                .put("resize_type.multiple", 32).put("scale_method", "area")))
            wf.put(N_ROZMER, uzel("GetImageSize", "Rozměr výstupu", JSONObject().put("image", link(N_NASOBEK))))
            cond.put("width", link(N_ROZMER, 0)).put("height", link(N_ROZMER, 1))
            cond.put("images.image_1", link(N_NASOBEK))
            fotky.drop(1).forEachIndexed { i, jmeno ->
                val id = PREDPONA_FOTKY + (i + 2)
                wf.put(id, uzel("LoadImage", "Fotka ${i + 2}", JSONObject().put("image", jmeno)))
                cond.put("images.image_${i + 2}", link(id))
            }
        } else {
            val (w, h) = rozmery ?: scene.rozmery
            cond.put("width", w).put("height", h)
        }
        wf.put(N_COND, uzel("MiniMaxH3ImageConditioning", "MiniMax H3 Image Conditioning", cond))
        wf.put(N_ZERO, uzel("ConditioningZeroOut", "Prázdný negativ", JSONObject().put("conditioning", link(N_COND))))
        wf.put(N_SAMPLER, uzel("KSampler", "Vzorkování", JSONObject()
            .put("model", link(N_UNET)).put("positive", link(N_COND, 0)).put("negative", link(N_ZERO))
            .put("latent_image", link(N_COND, 1))
            .put("seed", seed).put("steps", STEPS).put("cfg", 1.0).put("sampler_name", "euler").put("scheduler", "simple")
            .put("denoise", 1.0)))
        wf.put(N_DECODE, uzel("VAEDecode", "Dekódovat", JSONObject().put("samples", link(N_SAMPLER)).put("vae", link(N_VAE))))
        wf.put(N_SAVE, uzel("SaveImage", "Uložit", JSONObject().put("images", link(N_DECODE)).put("filename_prefix", "H3Video_h3image")))
        zapojLory(wf, scene.loras)
        return wf
    }

    private fun zapojLory(wf: JSONObject, loras: List<cz.promptlab.h3video.data.EditLora>) {
        var predchozi = N_UNET
        cz.promptlab.h3video.data.H3ImageLoras.aktivni(loras).forEachIndexed { i, lora ->
            val id = PREDPONA_LORY + (i + 1)
            wf.put(id, uzel("LoraLoaderModelOnly", "LoRA ${i + 1}", JSONObject()
                .put("model", link(predchozi)).put("lora_name", lora.name)
                .put("strength_model", lora.strength.coerceIn(0f, 2f).toDouble())))
            predchozi = id
        }
        if (predchozi != N_UNET) wf.getJSONObject(N_SAMPLER).getJSONObject("inputs").put("model", link(predchozi))
    }

    fun jeH3Image(nodeClasses: Map<String, String>): Boolean = nodeClasses.values.any { it == "MiniMaxH3ImageConditioning" }

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()

    fun stageForClass(cls: String?): Stage = when (cls) {
        "CLIPLoader", "UNETLoader", "VAELoader", "LoraLoaderModelOnly" -> Stage.MODELS
        "LoadImage", "ResizeImageMaskNode", "GetImageSize" -> Stage.REFERENCES
        "MiniMaxH3ImageConditioning", "ConditioningZeroOut" -> Stage.ENCODING
        "KSampler" -> Stage.SAMPLING
        "VAEDecode" -> Stage.DECODING
        "SaveImage" -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (cls) {
        "CLIPLoader", "UNETLoader", "VAELoader", "LoraLoaderModelOnly" -> 0.00f to 0.10f
        "LoadImage", "ResizeImageMaskNode", "GetImageSize" -> 0.10f to 0.12f
        "MiniMaxH3ImageConditioning", "ConditioningZeroOut" -> 0.12f to 0.25f
        "KSampler" -> 0.25f to 0.84f
        "VAEDecode" -> 0.84f to 0.89f
        "SaveImage" -> 0.89f to 0.90f
        else -> 0.25f to 0.84f
    }

    fun reportsSteps(cls: String?): Boolean = cls == "KSampler"
}
