package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.Aspect
import org.json.JSONObject

object MingBuilder {
    const val UNET = "ming_image_0.2_design_int8_convrot.safetensors"
    const val TEXT = "ming_image_0.2_ling_mini_2.0_w4a8.safetensors"
    const val VAE = "ming_image_vae_bf16.safetensors"
    const val KROKY = 12
    const val MEGAPIXELY = 4.0
    const val NASOBEK = 32

    const val N_TEXT = "40"
    const val N_LATENT = "41"
    const val N_SAMPLING = "42"
    const val N_NOISE = "26"

    fun rozmery(aspect: Aspect): Pair<Int, Int> {
        val meritko = Math.sqrt(MEGAPIXELY * 1024 * 1024 / (aspect.w * aspect.h))
        fun zaokr(v: Double) = (Math.round(v / NASOBEK) * NASOBEK).toInt()
        return zaokr(aspect.w * meritko) to zaokr(aspect.h * meritko)
    }

    const val MAX_PREDLOH = 7

    private var editCache: String? = null

    fun edit(prompt: String, obrazky: List<String>, seed: Long): JSONObject =
        edit(editCache ?: cz.promptlab.h3video.util.ZdrojeRegistr.text("workflow_ming_edit").also { editCache = it },
            prompt, obrazky, seed)

    fun edit(template: String, prompt: String, obrazky: List<String>, seed: Long): JSONObject {
        val wf = JSONObject(template)
        fun vstupy(id: String) = wf.getJSONObject(id).getJSONObject("inputs")
        vstupy("100").put("image", obrazky.getOrElse(0) { "" })
        val enc = vstupy("57").put("prompt", prompt)
        obrazky.drop(1).take(MAX_PREDLOH).forEachIndexed { i, jmeno ->
            val id = (101 + i).toString()
            wf.put(id, JSONObject().put("class_type", "LoadImage").put("inputs", JSONObject().put("image", jmeno)))
            enc.put("images.image_${i + 2}", org.json.JSONArray().put(id).put(0))
        }
        vstupy("26").put("noise_seed", seed)
        return wf
    }

    fun t2i(template: String, prompt: String, aspect: Aspect, seed: Long): JSONObject {
        val wf = JSONObject(template)
        val (w, h) = rozmery(aspect)
        fun vstupy(id: String) = wf.getJSONObject(id).getJSONObject("inputs")
        vstupy(N_TEXT).put("text", prompt)
        vstupy(N_LATENT).put("width", w).put("height", h)
        vstupy(N_SAMPLING).put("width", w).put("height", h)
        vstupy(N_NOISE).put("noise_seed", seed)
        return wf
    }
}
