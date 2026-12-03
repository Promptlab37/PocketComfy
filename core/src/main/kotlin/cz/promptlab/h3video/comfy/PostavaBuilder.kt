package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object PostavaBuilder {

    const val UNET = SbListBuilder.UNET
    const val CLIP = SbListBuilder.CLIP
    const val VAE = "texture_fix_vae_for_qwen_image_2.1_bf16.safetensors"
    const val KROKU = 25
    const val ROZLISENI_REFERENCI = 1024

    const val CELA_W = 1024
    const val CELA_H = 1536
    const val TVAR_W = 1024
    const val TVAR_H = 1024

    const val PREFIX_CELA = "pocket_postava/cela"
    const val PREFIX_TVAR = "pocket_postava/tvar"

    const val N_UNET = "1"
    const val N_CLIP = "2"
    const val N_VAE = "3"

    const val N_SAVE_CELA = "15"
    const val N_SAVE_TVAR = "25"
    fun nReference(i: Int) = (100 + i).toString()

    const val ODHAD_S = 150

    private fun uzel(trida: String, nazev: String, vstupy: JSONObject) =
        JSONObject().put("class_type", trida).put("_meta", JSONObject().put("title", nazev)).put("inputs", vstupy)

    private fun odkaz(k: String, i: Int = 0) = JSONArray().put(k).put(i)

    private fun veta(t: String) = t.trim().trimEnd('.', ',', ';').let { if (it.isBlank()) "" else "$it. " }

    fun promptCela(vzhled: String, obleceni: String, fotekObleceni: Int): String {
        val zFotek = (2 until 2 + fotekObleceni).joinToString(" and ") { "<image$it>" }
        val satstvo = when {
            obleceni.isNotBlank() && fotekObleceni > 0 -> "Wearing ${obleceni.trim().trimEnd('.')}, exactly the clothes from $zFotek. "
            obleceni.isNotBlank() -> "Wearing ${obleceni.trim().trimEnd('.')}. "
            fotekObleceni > 0 -> "Wearing exactly the clothes from $zFotek. "
            else -> ""
        }
        return "Full body studio reference photo of the person from <image1>, with exactly the same face, eyes, nose, mouth, " +
            "hairline, hair and skin as in <image1>. " + veta(vzhled) + satstvo +
            "Standing upright on both feet, facing the camera, front view, camera at chest height and perfectly level, " +
            "arms relaxed at the sides, neutral expression, natural body proportions. The whole body from the top of the head " +
            "to the shoes is visible, with the legs, the trousers or skirt and the shoes clearly shown. " +
            "Plain seamless light grey background, soft even studio lighting. The person fills almost the whole height of the frame."
    }

    fun promptTvar(vzhled: String, obleceni: String): String =
        "Close-up studio portrait photo of the person from <image1>, with exactly the same face, eyes, nose, mouth, " +
            "hairline, hair and skin as in <image1>. " + veta(vzhled) +
            (if (obleceni.isNotBlank()) "The top of the outfit is visible at the shoulders: ${obleceni.trim().trimEnd('.')}. " else "") +
            "Head and shoulders, front view, facing the camera, eyes looking into the lens, camera at eye level, " +
            "neutral expression, the whole head with the hair fully in the frame. " +
            "Plain seamless light grey background, soft even studio lighting."

    fun graf(tvar: String, obleceni: List<String>, vzhled: String, popisObleceni: String, seed: Long): JSONObject {
        val wf = JSONObject()
        wf.put(N_UNET, uzel("UNETLoader", "Qwen Image 2.1", JSONObject().put("unet_name", UNET).put("weight_dtype", "default")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Textový enkodér", JSONObject().put("clip_name", CLIP).put("type", "qwen_image").put("device", "default")))
        wf.put(N_VAE, uzel("VAELoader", "VAE", JSONObject().put("vae_name", VAE)))
        val ref = listOf(tvar) + obleceni.take(2)
        ref.forEachIndexed { i, jmeno -> wf.put(nReference(i), uzel("LoadImage", if (i == 0) "Tvář" else "Oblečení $i", JSONObject().put("image", jmeno))) }
        fun vetev(od: Int, nazev: String, prompt: String, reference: Int, w: Int, h: Int, prefix: String, s: Long) {
            val text = JSONObject().put("clip", odkaz(N_CLIP)).put("prompt", prompt).put("negative_prompt", "")
                .put("resolution", ROZLISENI_REFERENCI).put("vae", odkaz(N_VAE))
            (0 until reference).forEach { i -> text.put("images.image_${i + 1}", odkaz(nReference(i))) }
            wf.put("${od}", uzel("EmptyLatentImage", "$nazev – plátno", JSONObject().put("width", w).put("height", h).put("batch_size", 1)))
            wf.put("${od + 1}", uzel("TextEncodeQwenImage21", "$nazev – zadání", text))
            wf.put("${od + 2}", uzel("KSampler", "$nazev – kreslení", JSONObject()
                .put("model", odkaz(N_UNET)).put("positive", odkaz("${od + 1}", 0)).put("negative", odkaz("${od + 1}", 1))
                .put("latent_image", odkaz("$od")).put("seed", s).put("steps", KROKU).put("cfg", 1.0)
                .put("sampler_name", "euler").put("scheduler", "simple").put("denoise", 1.0)))
            wf.put("${od + 3}", uzel("VAEDecode", "$nazev – dekódování", JSONObject().put("samples", odkaz("${od + 2}")).put("vae", odkaz(N_VAE))))
            wf.put("${od + 5}", uzel("SaveImage", "$nazev – uložit", JSONObject().put("images", odkaz("${od + 3}")).put("filename_prefix", prefix)))
        }
        vetev(10, "Celá postava", promptCela(vzhled, popisObleceni, ref.size - 1), ref.size, CELA_W, CELA_H, PREFIX_CELA, seed)
        vetev(20, "Tvář", promptTvar(vzhled, popisObleceni), 1, TVAR_W, TVAR_H, PREFIX_TVAR, seed + 1)
        return wf
    }

    val POTREBNE_UZLY = listOf("UNETLoader", "CLIPLoader", "VAELoader", "EmptyLatentImage",
        "TextEncodeQwenImage21", "KSampler", "VAEDecode", "SaveImage", "LoadImage")
}
