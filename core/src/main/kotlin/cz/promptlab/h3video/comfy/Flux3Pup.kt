package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object Flux3Pup {

    const val CLIP = "qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors"
    const val MAX_DELKA = 3584

    const val N_CLIP = "40"
    const val N_SYSTEM = "41"
    const val N_GENERATE = "42"
    const val N_NAHLED = "43"
    const val N_BATCH = "44"

    private var cache: JSONObject? = null

    fun systemovy(klic: String): String {
        val j = cache ?: JSONObject(ZdrojeRegistr.text("flux3_pup_system_prompts")).also { cache = it }
        return j.getString(klic)
    }

    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
    private fun uzel(cls: String, titulek: String, inputs: JSONObject) =
        JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", inputs)

    fun zadaniZVystupu(node: String?, nodeClasses: Map<String, String>, output: JSONObject?): String? {
        val oficialni = node == N_NAHLED && nodeClasses[N_NAHLED] == "PreviewAny" && nodeClasses[N_GENERATE] == "TextGenerate"

        val odvazany = node == N_NAHLED_ODV && nodeClasses[N_NAHLED_ODV] == "PreviewAny" &&
            nodeClasses[PREDPONA_ODV + ImagePromptBuilder.N_LLM] == ImagePromptBuilder.NODE_CLASS
        if (!oficialni && !odvazany) return null
        val a = output?.optJSONArray("text") ?: return null
        return (0 until a.length()).joinToString("") { a.optString(it) }.trim().ifEmpty { null }
    }

    fun zadaniUpravy(pozadavek: String, obrazku: Int): String {
        val poradi = listOf("the first image", "the second image", "the third image").take(obrazku.coerceIn(1, 3)).joinToString(", ")
        return "Reference images follow in order ($poradi).\nUser request: ${pozadavek.trim()}\nOutput the caption."
    }

    fun zapoj(
        wf: JSONObject, textNode: String, zadani: String, systemPrompt: String, seed: Long,
        obrazky: List<JSONArray> = emptyList(), platno: String? = null,
    ) {
        val uprava = obrazky.isNotEmpty()
        val text = when {
            uprava -> zadaniUpravy(zadani, obrazky.size)
            platno != null -> "TARGET CANVAS: $platno\n${zadani.trim()}"
            else -> zadani.trim()
        }
        wf.put(N_CLIP, uzel("CLIPLoader", "Vylepšovač zadání (pup)", JSONObject()
            .put("clip_name", CLIP).put("type", "flux3").put("device", "default")))
        wf.put(N_SYSTEM, uzel("PrimitiveStringMultiline", "Systémový prompt pupu", JSONObject().put("value", systemPrompt)))
        val g = JSONObject()
            .put("clip", link(N_CLIP)).put("prompt", text).put("max_length", MAX_DELKA)
            .put("sampling_mode", "on")
            .put("sampling_mode.temperature", 1.0).put("sampling_mode.top_k", 1).put("sampling_mode.top_p", 0.95)
            .put("sampling_mode.min_p", 0.0).put("sampling_mode.repetition_penalty", 1.05)
            .put("sampling_mode.seed", seed and 0x7FFFFFFFFFFFFFFFL)
            .put("sampling_mode.presence_penalty", if (uprava) 0.0 else 1.5)
            .put("thinking", false).put("use_default_template", true).put("mtp", "auto")
            .put("system_prompt", link(N_SYSTEM))
        if (obrazky.size == 1) g.put("image", obrazky[0])
        else if (obrazky.size >= 2) {

            wf.put(N_BATCH, uzel("ImageBatch", "Předlohy pro pup", JSONObject().put("image1", obrazky[0]).put("image2", obrazky[1])))
            g.put("image", link(N_BATCH))
        }
        wf.put(N_GENERATE, uzel("TextGenerate", "Vylepšit zadání", g))
        wf.put(N_NAHLED, uzel("PreviewAny", "Vylepšené zadání", JSONObject().put("source", link(N_GENERATE))))
        wf.getJSONObject(textNode).getJSONObject("inputs").put("text", link(N_GENERATE))
    }

    const val PREDPONA_PREKLAD = "pre_"
    const val N_PREKLAD_PRED = "pre_pred"
    const val N_PREKLAD_PO = "pre_po"

    private val CESKA_PISMENA = Regex("[ěščřžýáíéúůťďňóĚŠČŘŽÝÁÍÉÚŮŤĎŇÓ]")
    private val ANGLICKA_SLOVA = Regex("""(?i)(?<![\p{L}])(the|a|an|with|in|on|of|and|is|are|her|his|wearing)(?![\p{L}])""")

    fun potrebujePreklad(text: String): Boolean =
        text.isNotBlank() && (CESKA_PISMENA.containsMatchIn(text) || !ANGLICKA_SLOVA.containsMatchIn(text))

    fun zapojPreklad(wf: JSONObject, zadani: String, model: String, seed: Long) {
        val gen = wf.optJSONObject(N_GENERATE)?.takeIf { it.optString("class_type") == "TextGenerate" } ?: return
        val vstupy = gen.getJSONObject("inputs")
        val prompt = vstupy.opt("prompt") as? String ?: return
        val z = zadani.trim()
        val i = prompt.indexOf(z)
        if (z.isEmpty() || i < 0) return
        val pred = prompt.substring(0, i)
        val po = prompt.substring(i + z.length)
        val g = ImagePromptBuilder.buildPreklad(z, model, seed)
        g.remove(ImagePromptBuilder.N_PREVIEW)
        g.keys().forEach { id ->
            val uzel = g.getJSONObject(id)
            val v = uzel.getJSONObject("inputs")
            v.keys().forEach { k ->
                val x = v.get(k)
                if (x is JSONArray && x.length() == 2 && x.get(0) is String) {
                    v.put(k, JSONArray().put(PREDPONA_PREKLAD + x.getString(0)).put(x.get(1)))
                }
            }
            wf.put(PREDPONA_PREKLAD + id, uzel)
        }
        fun spoj(a: Any, b: Any) = JSONObject().put("string_a", a).put("string_b", b).put("delimiter", "")
        var vystup = link(PREDPONA_PREKLAD + ImagePromptBuilder.N_LLM)
        if (pred.isNotEmpty()) {
            wf.put(N_PREKLAD_PRED, uzel("StringConcatenate", "Kostra + překlad", spoj(pred, vystup)))
            vystup = link(N_PREKLAD_PRED)
        }
        if (po.isNotEmpty()) {
            wf.put(N_PREKLAD_PO, uzel("StringConcatenate", "Překlad + konec kostry", spoj(vystup, po)))
            vystup = link(N_PREKLAD_PO)
        }
        vstupy.put("prompt", vystup)
    }

    const val PREDPONA_ODV = "pup_"
    const val N_NAHLED_ODV = "pup_nahled"

    fun zapojOdvazany(
        wf: JSONObject, textNode: String, zadani: String, systemPrompt: String, seed: Long,
        model: String, mmproj: String = "None", obrazky: List<String> = emptyList(), platno: String? = null,
    ) {
        val uprava = obrazky.isNotEmpty()
        val text = when {
            uprava -> zadaniUpravy(zadani, obrazky.size)
            platno != null -> "TARGET CANVAS: $platno\n${zadani.trim()}"
            else -> zadani.trim()
        }
        val vidi = mmproj != "None" && uprava
        val g = ImagePromptBuilder.graf(
            text, model, seed, systemPrompt,
            maxTokens = 1200, teplota = 0.7,
            mmproj = if (vidi) mmproj else "None",
            obrazky = if (vidi) obrazky else emptyList(),
            nCtx = if (vidi) 16384 else 8192,
        )
        g.remove(ImagePromptBuilder.N_PREVIEW)
        g.keys().forEach { id ->
            val uzel = g.getJSONObject(id)
            val vstupy = uzel.getJSONObject("inputs")
            vstupy.keys().forEach { k ->
                val v = vstupy.get(k)
                if (v is JSONArray && v.length() == 2 && v.get(0) is String) {
                    vstupy.put(k, JSONArray().put(PREDPONA_ODV + v.getString(0)).put(v.get(1)))
                }
            }
            wf.put(PREDPONA_ODV + id, uzel)
        }
        val vystup = link(PREDPONA_ODV + ImagePromptBuilder.N_LLM)
        wf.put(N_NAHLED_ODV, uzel("PreviewAny", "Vylepšené zadání (odvázaně)", JSONObject().put("source", vystup)))
        wf.getJSONObject(textNode).getJSONObject("inputs").put("text", vystup)
    }
}
