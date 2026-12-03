package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object H3ImageLoras {

    const val MAX = 2

    const val VYCHOZI_SILA = 1f

    private fun norm(s: String) = s.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private fun slova(s: String) = s.lowercase(Locale.ROOT).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    fun slozka(jmeno: String): String {
        val i = jmeno.indexOfFirst { it == '/' || it == '\\' }
        return if (i < 0) "" else jmeno.substring(0, i).lowercase(Locale.ROOT)
    }

    private fun jeH3Image(text: String): Boolean =
        "h3image" in norm(text) || slova(text).any { it == "h3i" || it == "mmh3i" }

    fun compatibility(file: EditLoraFile): LoraCompatibility {
        val slozka = slozka(file.name)
        if (slozka == "h3image") return LoraCompatibility.MATCH

        if (slozka == "h3") return LoraCompatibility.INCOMPATIBLE
        val metadata = file.metadata?.let { m -> listOf("ss_base_model_version", "ss_sd_model_name",
            "modelspec.architecture", "modelspec.implementation", "base_model", "base_model_name_or_path")
            .mapNotNull { m.optString(it).takeIf(String::isNotBlank) }.joinToString(" ") }.orEmpty()
        val zMetadat = classify(metadata)
        return if (zMetadat != LoraCompatibility.UNKNOWN) zMetadat else classify(file.name)
    }

    private fun classify(text: String): LoraCompatibility {
        if (text.isBlank()) return LoraCompatibility.UNKNOWN
        if (jeH3Image(text)) return LoraCompatibility.MATCH
        val n = norm(text)

        return if ("h3" in slova(text) || listOf("minimax", "qwen", "krea", "flux", "klein", "ernie", "zimage",
                "wan2", "ltx", "sdxl", "sd15", "sd3", "hunyuan").any { it in n }) LoraCompatibility.INCOMPATIBLE
        else LoraCompatibility.UNKNOWN
    }

    fun aktivni(loras: List<EditLora>): List<EditLora> =
        loras.filter { it.name.isNotBlank() && it.strength.isFinite() && it.strength > 0f }
            .distinctBy { it.name }.take(MAX)

    fun encode(loras: List<EditLora>): JSONArray = JSONArray().apply {
        loras.take(MAX).forEach { put(JSONObject().put("name", it.name).put("strength", it.strength.toDouble())) }
    }

    fun decode(a: JSONArray?): List<EditLora> {
        if (a == null) return emptyList()
        return (0 until minOf(a.length(), MAX)).map { i ->
            val o = a.optJSONObject(i) ?: JSONObject()
            val sila = o.optDouble("strength", VYCHOZI_SILA.toDouble()).toFloat()
            EditLora(o.optString("name"), sila.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: VYCHOZI_SILA)
        }
    }
}
