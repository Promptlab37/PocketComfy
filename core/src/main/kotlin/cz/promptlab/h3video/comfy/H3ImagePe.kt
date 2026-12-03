package cz.promptlab.h3video.comfy

import org.json.JSONObject

object H3ImagePe {

    const val MAX_TOKENU = 3072

    const val KONTEXT_T2I = 12288
    const val KONTEXT_EDIT = 20480

    fun zadani(prompty: H3ImageBuilder.PePrompty, text: String, pomery: List<Pair<Int, Int>>, quote: Boolean = true): String {
        val z = text.trim()
        if (pomery.isEmpty()) return prompty.t2iSablona.replace("{input text}", z)
        val media = pomery.mapIndexed { i, (w, h) ->
            val d = gcd(w, h).coerceAtLeast(1)
            "Reference Media: <Picture ${i + 1}>, aspect_ratio " + (if (w > 0 && h > 0) "${w / d}:${h / d}" else "unavailable")
        }.joinToString("\n")
        val vstup = media + "\nUser Aspect Ratio Selection: adaptive\nUser Editing Instruction: " + (if (quote) JSONObject.quote(z) else z)
        return prompty.editSablona.replace("{input text}", vstup)
    }

    fun system(prompty: H3ImageBuilder.PePrompty, uprava: Boolean): String = if (uprava) prompty.editSystem else prompty.t2iSystem

    fun odvazanyPe(nabidka: List<String>): String? = nabidka
        .filter { it.endsWith(".safetensors", ignoreCase = true) }
        .firstOrNull { n -> listOf("heretic", "qwen3.5", "9b").all { n.contains(it, ignoreCase = true) } }

    const val N_PE_CLIP = "1"
    const val N_PE_TEXT = "2"
    const val N_PE_PREKLAD = "3"
    const val N_PE_SABLONA = "5"

    const val ZNACKA = "{input text}"

    const val SYSTEM_PREKLAD = "Translate the user's text from Czech into English. The Czech text may be typed without " +
        "diacritics (for example \"dej\" = put / give, \"satek\" = šátek = scarf, \"sundej\" = take off): first read it as " +
        "correct Czech with diacritics, then translate. Translate faithfully and literally: keep every detail, the exact " +
        "meaning of every verb (dát = put / give, sundat = take off / remove, svléct = undress), names, numbers, <Picture N> " +
        "markers and quoted text exactly; do not add, soften, censor, explain or expand anything. If the text is already " +
        "English, return it unchanged. Output only the translation."

    const val POKUSU = 3

    fun grafOficialni(
        prompty: H3ImageBuilder.PePrompty, text: String, pomery: List<Pair<Int, Int>>, fotky: List<String>,
        model: String, seed: Long,
    ): JSONObject {
        fun link(id: String, slot: Int = 0) = org.json.JSONArray().put(id).put(slot)
        fun uzel(cls: String, titulek: String, vstupy: JSONObject) =
            JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", vstupy)
        val wf = JSONObject()
        wf.put(N_PE_CLIP, uzel("CLIPLoader", "Vylepšovač (Qwen3.5 9B)", JSONObject()
            .put("clip_name", model).put("type", "minimax").put("device", "default")))

        wf.put(N_PE_PREKLAD, uzel("TextGenerateV2", "Překlad zadání", JSONObject()
            .put("clip", link(N_PE_CLIP)).put("prompt", text.trim()).put("max_length", 1024)
            .put("sampling_mode", "off").put("thinking", false).put("use_default_template", true).put("mtp", "auto")
            .put("system_prompt", SYSTEM_PREKLAD)))
        wf.put(N_PE_SABLONA, uzel("StringReplace", "Zadání do šablony", JSONObject()
            .put("string", zadani(prompty, ZNACKA, if (fotky.isEmpty()) emptyList() else pomery, quote = false))
            .put("find", ZNACKA).put("replace", link(N_PE_PREKLAD))))
        val gen = JSONObject()
            .put("clip", link(N_PE_CLIP))
            .put("prompt", link(N_PE_SABLONA))
            .put("max_length", 8192)
            .put("sampling_mode", "on")
            .put("sampling_mode.temperature", 1.0)
            .put("sampling_mode.top_k", 20)
            .put("sampling_mode.top_p", 0.95)
            .put("sampling_mode.min_p", 0.0)
            .put("sampling_mode.repetition_penalty", 1.0)
            .put("sampling_mode.presence_penalty", 0.0)
            .put("sampling_mode.seed", seed and 0xFFFF_FFFFL)
            .put("thinking", true)
            .put("use_default_template", true)
            .put("mtp", "auto")
            .put("system_prompt", system(prompty, fotky.isNotEmpty()))
        fotky.forEachIndexed { i, jmeno ->
            val id = "f${i + 1}"
            wf.put(id, uzel("LoadImage", "Fotka ${i + 1}", JSONObject().put("image", jmeno)))
            gen.put("images.image${i + 1}", link(id))
        }
        wf.put(N_PE_TEXT, uzel("TextGenerateV2", "Vylepšit zadání", gen))
        wf.put(ImagePromptBuilder.N_PREVIEW, uzel("PreviewAny", "Výsledek", JSONObject().put("source", link(N_PE_TEXT))))
        return wf
    }

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) kotlin.math.abs(a) else gcd(b, a % b)

    fun popis(odpoved: String): String? {
        val t = odpoved.trim()
        if (t.isEmpty()) return null
        val konec = t.lastIndexOf('}')
        if (konec < 0) return null
        var i = t.lastIndexOf('{', konec)
        while (i >= 0) {
            val p = runCatching { JSONObject(t.substring(i, konec + 1)) }.getOrNull()
            val c = p?.optString("expanded_caption")?.trim()
            if (!c.isNullOrEmpty()) return c
            i = if (i == 0) -1 else t.lastIndexOf('{', i - 1)
        }
        return null
    }
}
