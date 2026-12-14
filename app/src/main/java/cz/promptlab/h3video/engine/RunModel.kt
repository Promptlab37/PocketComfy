package cz.promptlab.h3video.engine

import org.json.JSONObject

object RunModel {

    private const val ZPETNE = '\\'

    private val NACITACE = listOf(
        "UNETLoader" to "unet_name",
        "UnetLoaderGGUF" to "unet_name",
        "CheckpointLoaderSimple" to "ckpt_name",

        "KandinskySRModelLoader" to "model_name",
    )

    fun zGrafu(wf: JSONObject?): Pair<String, String> {
        if (wf == null) return "" to ""

        val pouzite = HashSet<String>()
        for (id in wf.keys()) {
            val ins = wf.optJSONObject(id)?.optJSONObject("inputs") ?: continue
            for (k in ins.keys()) {
                val v = ins.optJSONArray(k) ?: continue
                if (v.length() == 2) pouzite.add(v.optString(0))
            }
        }
        for ((trida, vstup) in NACITACE) {
            for (id in wf.keys()) {
                if (id !in pouzite) continue
                val u = wf.optJSONObject(id) ?: continue
                if (u.optString("class_type") != trida) continue
                val soubor = u.optJSONObject("inputs")?.opt(vstup) as? String ?: continue
                if (soubor.isBlank()) continue
                val jmeno = soubor.substringAfterLast(ZPETNE).substringAfterLast('/')
                return nazev(jmeno) to jmeno
            }
        }
        return "" to ""
    }

    fun nazev(soubor: String): String {
        val s = soubor.lowercase()
        return when {
            "qwen_image_2.1" in s || "qwen-image-2.1" in s -> "Qwen Image 2.1"
            "2511" in s && "qwen" in s -> "Qwen Image Edit 2511"
            "2509" in s && "qwen" in s -> "Qwen Image Edit 2509"
            "2512" in s && "qwen" in s -> "Qwen Image 2512"
            "krea" in s -> "Krea 2"
            "flux3" in s && "klein" in s -> "FLUX 3 Klein"
            "klein" in s -> "FLUX.2 Klein"
            "fill" in s && "flux" in s -> "Flux Fill"
            "ernie" in s -> "ERNIE Image"
            "singularity" in s -> "MiniMax H3 Singularity"
            "10eros" in s && "turbo" in s -> "Eros Max Turbo"
            "10eros" in s -> "Eros Max"
            "fastvideo" in s -> "MiniMax H3 FastVideo"
            "minimax_h3_ref2va" in s -> "MiniMax H3 (reference)"
            "minimax_h3_image" in s -> "MiniMax H3 Image"
            "minimax_h3" in s || "minimax-h3" in s -> "MiniMax H3"
            "dancer" in s -> "Wan 2.2 Dancer"
            "wan_animate_2" in s -> "Wan-Animate 2"
            "wan" in s -> "Wan"
            "seedvr2" in s -> "SeedVR2"
            "kandinsky" in s -> "Kandinsky ImageSR"
            "trellis" in s -> "TRELLIS.2"
            "yue2" in s -> "YuE2"
            "ace_music" in s -> "ACE Music"
            else -> soubor.substringBeforeLast('.')
        }
    }
}
