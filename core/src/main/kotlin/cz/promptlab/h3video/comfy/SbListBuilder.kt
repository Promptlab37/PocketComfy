package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object SbListBuilder {

    const val UNET = "qwen_image_2.1_int8_convrot.safetensors"
    const val CLIP = "qwen3vl_8b_int8_convrot.safetensors"
    const val VAE = "qwen_image_2.1_vae_bf16.safetensors"

    const val KROKU = 25
    const val ROZLISENI_REFERENCI = 1024
    const val PREFIX = "pocket_storyboard/list"

    const val N_UNET = "1"
    const val N_CLIP = "2"
    const val N_VAE = "3"
    const val N_LATENT = "15"
    const val N_TEXT = "20"
    const val N_SAMPLER = "30"
    const val N_DECODE = "40"
    const val N_SAVE = "60"

    fun nReference(i: Int) = (100 + i).toString()

    private fun uzel(trida: String, nazev: String, vstupy: JSONObject) =
        JSONObject().put("class_type", trida).put("_meta", JSONObject().put("title", nazev)).put("inputs", vstupy)

    private fun odkaz(k: String, i: Int = 0) = JSONArray().put(k).put(i)

    fun graf(prompt: String, reference: List<String>, sirka: Int, vyska: Int, seed: Long): JSONObject {
        val wf = JSONObject()
        wf.put(N_UNET, uzel("UNETLoader", "Qwen Image 2.1", JSONObject().put("unet_name", UNET).put("weight_dtype", "default")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Textový enkodér", JSONObject().put("clip_name", CLIP).put("type", "qwen_image").put("device", "default")))
        wf.put(N_VAE, uzel("VAELoader", "VAE", JSONObject().put("vae_name", VAE)))
        wf.put(N_LATENT, uzel("EmptyLatentImage", "Plátno", JSONObject().put("width", sirka).put("height", vyska).put("batch_size", 1)))
        val text = JSONObject()
            .put("clip", odkaz(N_CLIP))
            .put("prompt", prompt)
            .put("negative_prompt", "")
            .put("resolution", ROZLISENI_REFERENCI)
            .put("vae", odkaz(N_VAE))
        reference.forEachIndexed { i, jmeno ->
            wf.put(nReference(i), uzel("LoadImage", "Reference ${i + 1}", JSONObject().put("image", jmeno)))
            text.put("images.image_${i + 1}", odkaz(nReference(i)))
        }
        wf.put(N_TEXT, uzel("TextEncodeQwenImage21", "Zadání listu", text))
        wf.put(N_SAMPLER, uzel("KSampler", "Kreslení", JSONObject()
            .put("model", odkaz(N_UNET))
            .put("positive", odkaz(N_TEXT, 0))
            .put("negative", odkaz(N_TEXT, 1))
            .put("latent_image", odkaz(N_LATENT))
            .put("seed", seed)
            .put("steps", KROKU)
            .put("cfg", 1.0)
            .put("sampler_name", "euler")
            .put("scheduler", "simple")
            .put("denoise", 1.0)))
        wf.put(N_DECODE, uzel("VAEDecode", "Dekódování", JSONObject().put("samples", odkaz(N_SAMPLER)).put("vae", odkaz(N_VAE))))
        wf.put(N_SAVE, uzel("SaveImage", "Uložit list", JSONObject().put("images", odkaz(N_DECODE)).put("filename_prefix", PREFIX)))
        return wf
    }

    val POTREBNE_UZLY = listOf("UNETLoader", "CLIPLoader", "VAELoader", "EmptyLatentImage",
        "TextEncodeQwenImage21", "KSampler", "VAEDecode", "SaveImage", "LoadImage")
}
