package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object PromptRewriteBuilder {

    const val N_REWRITER = "1"
    const val N_PREVIEW = "2"
    const val N_FIRST = "3"
    const val N_LAST = "4"

    const val NODE_CLASS = "MiniMaxH3PromptWriter8B"

    fun vyberModel(nabidka: List<String>): String? =
        nabidka.firstOrNull {
            it.contains("on disk", true) &&
                (it.contains("huihui", true) || it.contains("abliterated", true))
        }
            ?: nabidka.firstOrNull { it.contains("on disk", true) }
            ?: nabidka.firstOrNull()

    fun build(
        prompt: String,
        model: String,
        task: String,
        resolution: String,
        durationSec: Int,
        seed: Long,

        firstImage: String? = null,

        lastImage: String? = null,
    ): JSONObject {
        val wf = JSONObject()
        val inputs = JSONObject()
            .put("prompt", prompt)
            .put("model", model)
            .put("task", task)
            .put("resolution", resolution)
            .put("duration", durationSec)

            .put("quantization", "nf4")
            .put("greedy", true)
            .put("seed", seed)
            .put("keep_model_loaded", false)
        if (firstImage != null) {
            wf.put(N_FIRST, loadImage(firstImage))
            inputs.put("first_frame", JSONArray().put(N_FIRST).put(0))
        }
        if (lastImage != null) {
            wf.put(N_LAST, loadImage(lastImage))
            inputs.put("last_frame", JSONArray().put(N_LAST).put(0))
        }
        wf.put(
            N_REWRITER,
            JSONObject()
                .put("class_type", NODE_CLASS)
                .put("inputs", inputs)
                .put("_meta", JSONObject().put("title", "Vylepšení promptu")),
        )
        wf.put(
            N_PREVIEW,
            JSONObject()
                .put("class_type", "PreviewAny")
                .put(
                    "inputs",
                    JSONObject().put("source", JSONArray().put(N_REWRITER).put(0)),
                )
                .put("_meta", JSONObject().put("title", "Výsledek")),
        )
        return wf
    }

    fun bezPodkresoveHudby(text: String): String {
        val radky = text.split("\n").toMutableList()
        var naslo = false
        for (i in radky.indices) {
            if (radky[i].trimStart().startsWith("non_diegetic_music:", ignoreCase = true)) {
                radky[i] = "non_diegetic_music: None — no soundtrack, only the natural " +
                    "sound of the scene."
                naslo = true
            }
        }

        if (!naslo) {
            radky += "non_diegetic_music: None — no soundtrack, only the natural sound of the scene."
        }
        return radky.joinToString("\n")
    }

    private fun loadImage(name: String): JSONObject = JSONObject()
        .put("class_type", "LoadImage")
        .put("inputs", JSONObject().put("image", name))
        .put("_meta", JSONObject().put("title", "Snímek pro přepis"))
}
