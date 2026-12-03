package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.ZdrojeRegistr

object Qwen21Vylepsovac {

    const val PREDPONA = "vyl_"
    const val N_VYTAH = "vyl_rx"

    const val UVOD = "User instruction (Czech or another language; write the description in English): "

    const val UVOD_UPRAVA = "Edit instruction for the attached image (Czech or another language). " +
        "Rewrite it in English as an instruction that states the requested change explicitly: "

    const val VZOR = """^.*?"rewritten_prompt"\s*:\s*"(.*?)"\s*[,}].*$"""

    fun system(uprava: Boolean): String {
        if (uprava) return ZdrojeRegistr.text("qwen21_vylepsovac_uprava").trim()
        val zaklad = ZdrojeRegistr.text("qwen21_pe_system_t2i").trim()
        val konec = zaklad.lines().last().takeIf { it.trimEnd().endsWith(":") && it.contains("rewrite", ignoreCase = true) }
        val dodatek = ZdrojeRegistr.text("qwen21_vylepsovac_dodatek_t2i")
        return if (konec == null) zaklad + "\n" + dodatek
        else zaklad.removeSuffix(konec).trimEnd() + "\n" + dodatek.trimEnd() + "\n\n" + konec
    }

    const val TEPLOTA_UPRAVA = 0.2
    const val TEPLOTA_OBRAZEK = 0.7

    fun zapoj(
        wf: JSONObject, textNode: String, zadani: String, system: String, seed: Long,
        model: String, mmproj: String, obrazky: List<String> = emptyList(),
    ) {
        val vidi = mmproj != "None" && obrazky.isNotEmpty()
        val g = ImagePromptBuilder.graf(
            (if (obrazky.isNotEmpty()) UVOD_UPRAVA else UVOD) + zadani.trim(), model, seed, system,
            maxTokens = 1200, teplota = if (obrazky.isNotEmpty()) TEPLOTA_UPRAVA else TEPLOTA_OBRAZEK,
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
                    vstupy.put(k, JSONArray().put(PREDPONA + v.getString(0)).put(v.get(1)))
                }
            }
            wf.put(PREDPONA + id, uzel)
        }
        wf.put(N_VYTAH, JSONObject()
            .put("class_type", "RegexReplace")
            .put("_meta", JSONObject().put("title", "Vylepšené zadání"))
            .put("inputs", JSONObject()
                .put("string", JSONArray().put(PREDPONA + ImagePromptBuilder.N_LLM).put(0))
                .put("regex_pattern", VZOR)
                .put("replace", "\\1")
                .put("case_insensitive", false)
                .put("multiline", false)
                .put("dotall", true)
                .put("count", 1)))
        wf.put(N_NAHLED, JSONObject()
            .put("class_type", "PreviewAny")
            .put("_meta", JSONObject().put("title", "Vylepšené zadání (náhled)"))
            .put("inputs", JSONObject().put("source", JSONArray().put(N_VYTAH).put(0))))

        val text = wf.getJSONObject(textNode).getJSONObject("inputs")
        val puvodni = text.optString("prompt").trim()
        val navic = if (puvodni.startsWith(zadani.trim())) puvodni.removePrefix(zadani.trim()).trim() else ""
        if (navic.isEmpty()) {
            text.put("prompt", JSONArray().put(N_VYTAH).put(0))
        } else {
            wf.put(N_KONEC, JSONObject()
                .put("class_type", "StringConcatenate")
                .put("_meta", JSONObject().put("title", "Zadání + doplněk karty"))
                .put("inputs", JSONObject()
                    .put("string_a", JSONArray().put(N_VYTAH).put(0))
                    .put("string_b", navic)
                    .put("delimiter", " ")))
            text.put("prompt", JSONArray().put(N_KONEC).put(0))
        }
    }

    const val N_KONEC = "vyl_konec"

    const val N_NAHLED = "vyl_nahled"

    fun zadaniZVystupu(node: String?, nodeClasses: Map<String, String>, output: JSONObject?): String? {
        if (node != N_NAHLED || nodeClasses[N_NAHLED] != "PreviewAny" || nodeClasses[N_VYTAH] != "RegexReplace") return null
        val a = output?.optJSONArray("text") ?: return null
        val text = (0 until a.length()).joinToString("") { a.optString(it) }

        return text.replace("\\n", "\n").replace("\\\"", "\"").trim().ifEmpty { null }
    }
}
