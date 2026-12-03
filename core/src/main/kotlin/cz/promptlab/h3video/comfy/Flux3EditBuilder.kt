package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.ImageEditScene
import org.json.JSONArray
import org.json.JSONObject

object Flux3EditBuilder {

    const val UNET = "flux3_image_klein_sd_int8_convrot.safetensors"
    const val CLIP = "qwen3vl_4b_int8_convrot.safetensors"
    const val VAE = "flux3-vae.safetensors"
    const val KROKY = 16

    const val N_UNET = "1"
    const val N_CLIP = "2"
    const val N_VAE = "3"
    const val N_TEXT = "4"
    const val N_SAMPLER = "7"
    const val N_DECODE = "8"
    const val N_SAVE = "9"
    const val N_IMAGE = "11"
    const val N_IMAGE2 = "12"
    const val N_REF = "17"
    const val N_ZERO = "32"

    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
    private fun uzel(cls: String, titulek: String, inputs: JSONObject) =
        JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", inputs)

    fun build(
        scene: ImageEditScene, seed: Long, images: List<String>, pupSystem: String? = null,

        pupOdvazany: Pair<String, String>? = null,
    ): JSONObject {
        val wf = JSONObject()
        wf.put(N_UNET, uzel("UNETLoader", "FLUX 3 Image Klein", JSONObject().put("unet_name", UNET).put("weight_dtype", "default")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Textový enkodér", JSONObject().put("clip_name", CLIP).put("type", "flux3").put("device", "default")))
        wf.put(N_VAE, uzel("VAELoader", "VAE", JSONObject().put("vae_name", VAE)))
        wf.put(N_IMAGE, uzel("LoadImage", "Upravovaná fotka", JSONObject().put("image", images.getOrElse(0) { "" })))
        wf.put(N_TEXT, uzel("CLIPTextEncode", "Zadání", JSONObject().put("clip", link(N_CLIP)).put("text", scene.prompt.trim())))
        wf.put(N_ZERO, uzel("ConditioningZeroOut", "Prázdný negativ", JSONObject().put("conditioning", link(N_TEXT))))
        val ref = JSONObject()
            .put("positive", link(N_TEXT)).put("negative", link(N_ZERO)).put("vae", link(N_VAE))
            .put("resolution", "resize")
            .put("resolution.megapixels", Math.round(scene.megapixels.coerceIn(0.4f, ImageEditScene.MAX_MEGAPIXELS) * 100.0) / 100.0)
            .put("images.image0", link(N_IMAGE))
        images.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { druha ->
            wf.put(N_IMAGE2, uzel("LoadImage", "Osoba navíc", JSONObject().put("image", druha)))
            ref.put("images.image1", link(N_IMAGE2))
        }
        wf.put(N_REF, uzel("ReferenceMultiLatent", "Předlohy", ref))
        wf.put(N_SAMPLER, uzel("KSampler", "Vzorkování", JSONObject()
            .put("model", link(N_UNET)).put("positive", link(N_REF, 0)).put("negative", link(N_REF, 1))
            .put("latent_image", link(N_REF, 2))
            .put("seed", seed).put("steps", KROKY).put("cfg", 1.0).put("sampler_name", "euler").put("scheduler", "simple")
            .put("denoise", 1.0)))
        wf.put(N_DECODE, uzel("VAEDecode", "Dekódovat", JSONObject().put("samples", link(N_SAMPLER)).put("vae", link(N_VAE))))
        wf.put(N_SAVE, uzel("SaveImage", "Uložit", JSONObject().put("images", link(N_DECODE)).put("filename_prefix", "H3Video_flux3_edit")))
        EditLoraBuilder.attach(wf, scene, N_SAMPLER)
        if (pupSystem != null && pupOdvazany != null) Flux3Pup.zapojOdvazany(
            wf, N_TEXT, scene.prompt, pupSystem, seed, pupOdvazany.first, pupOdvazany.second,
            obrazky = images.filter { it.isNotBlank() }.take(2),
        ) else if (pupSystem != null) Flux3Pup.zapoj(
            wf, N_TEXT, scene.prompt, pupSystem, seed,
            obrazky = listOfNotNull(link(N_IMAGE), if (wf.has(N_IMAGE2)) link(N_IMAGE2) else null),
        )
        return wf
    }

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
