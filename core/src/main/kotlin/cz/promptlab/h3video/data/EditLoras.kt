package cz.promptlab.h3video.data

import org.json.JSONObject
import java.util.Locale

data class EditLora(val name: String = "", val strength: Float = 0.8f)
enum class LoraCompatibility { MATCH, UNKNOWN, INCOMPATIBLE, BUILT_IN }
data class EditLoraFile(val name: String, val metadata: JSONObject? = null) {
    fun compatibility(motor: EditMotor): LoraCompatibility = EditLoras.compatibility(motor, name, metadata)
}

object LoraTrigger {

    private const val PISMENO = "\\p{L}\\p{N}"
    private const val MEZERY = "\\s*"
    private const val MEZERA = "\\s"

    private val KLICE = listOf(
        "modelspec.trigger_phrase", "ss_trigger_words", "trigger_words",
        "activation_text", "ss_activation_text", "trainedWords",
    )

    private val NUDNE = setOf(
        "1girl", "1boy", "solo", "woman", "man", "person", "photo", "photograph",
        "realistic", "photorealistic", "highres", "best quality", "masterpiece",
    )

    fun prosoubor(file: EditLoraFile?): String? = zMetadat(file?.metadata)

    fun zMetadat(m: JSONObject?): String? {
        if (m == null) return null
        for (klic in KLICE) {
            prvni(m.optString(klic))?.let { return it }
        }
        return zTagu(m.optString("ss_tag_frequency"))
    }

    private fun prvni(hodnota: String?): String? {
        val text = hodnota?.trim().orEmpty()
        if (text.isBlank() || text == "null" || text == "[]" || text == "{}") return null
        val pole = runCatching { org.json.JSONArray(text) }.getOrNull()
        if (pole != null) {
            for (i in 0 until pole.length()) {
                val v = pole.optString(i).trim()
                if (v.isNotBlank() && v.lowercase(Locale.ROOT) !in NUDNE) return v
            }
            return null
        }
        return text.split(',')
            .map { it.trim().trim('"', '[', ']') }
            .firstOrNull { it.isNotBlank() && it.lowercase(Locale.ROOT) !in NUDNE }
    }

    private fun zTagu(text: String?): String? {
        val root = runCatching { JSONObject(text.orEmpty()) }.getOrNull() ?: return null
        var nejlepsi: String? = null
        var nejvic = 0
        for (slozka in root.keys()) {
            val tagy = root.optJSONObject(slozka) ?: continue
            for (tag in tagy.keys()) {
                val pocet = tagy.optInt(tag)
                val cisty = tag.trim()
                if (cisty.isBlank() || cisty.lowercase(Locale.ROOT) in NUDNE) continue
                if (pocet > nejvic) { nejvic = pocet; nejlepsi = cisty }
            }
        }
        return nejlepsi
    }

    fun dosad(prompt: String, stary: String?, novy: String?): String {
        var text = prompt
        if (!stary.isNullOrBlank() && stary != novy) text = odeber(text, stary)
        if (novy.isNullOrBlank()) return text.trim()
        if (obsahuje(text, novy)) return text.trim()
        return if (text.isBlank()) novy else text.trimEnd().trimEnd(',') + ", " + novy
    }

    private fun obsahuje(prompt: String, fraze: String): Boolean =
        Regex("(^|[^" + PISMENO + "])" + Regex.escape(fraze) + "($|[^" + PISMENO + "])",
            RegexOption.IGNORE_CASE).containsMatchIn(prompt)

    private fun odeber(prompt: String, fraze: String): String =
        prompt.replace(
            Regex("(^|," + MEZERY + ")" + Regex.escape(fraze) + "(?=$|[," + MEZERA + "])",
                RegexOption.IGNORE_CASE), "",
        ).replace(Regex("," + MEZERY + ","), ", ").trim().trim(',').trim()
}

object Qwen21Lora {
    private val VZOR = Regex("qwenimage2(?![02-9])|qwen21(?![0-9])")

    fun je(normalizovany: String): Boolean = VZOR.containsMatchIn(normalizovany)

    fun jeDetailer(normalizovany: String): Boolean = "detailer" in normalizovany && je(normalizovany)

    fun jeVestavena(normalizovany: String): Boolean =
        jeDetailer(normalizovany) || (je(normalizovany) && (
            "outpaint" in normalizovany || "objectremover" in normalizovany ||
                "bodyswap" in normalizovany))

    fun soubor(jmeno: String): Boolean {
        val n = jmeno.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        return je(n) && !jeVestavena(n)
    }
}

object EditLoras {
    private fun normalized(text: String) = text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    fun compatibility(motor: EditMotor, name: String, metadata: JSONObject? = null): LoraCompatibility {

        if (motor == EditMotor.H3IMAGE) return H3ImageLoras.compatibility(EditLoraFile(name, metadata))

        if (motor == EditMotor.SENSENOVA || motor == EditMotor.MING) return LoraCompatibility.INCOMPATIBLE
        val filename = normalized(name)
        if (filename.contains("krea2identityedit") || Qwen21Lora.jeVestavena(filename)) {
            return LoraCompatibility.BUILT_IN
        }

        val base = metadata?.let { m -> listOf(
            "ss_base_model_version", "ss_sd_model_name", "modelspec.architecture",
            "modelspec.implementation", "base_model", "base_model_name_or_path",
        ).mapNotNull { key -> m.optString(key).takeIf { it.isNotBlank() } }.joinToString(" ") }.orEmpty()
        val fromMetadata = classify(motor, normalized(base))
        if (fromMetadata != LoraCompatibility.UNKNOWN) return fromMetadata
        return classify(motor, filename)
    }

    private fun classify(motor: EditMotor, value: String): LoraCompatibility {
        if (value.isBlank()) return LoraCompatibility.UNKNOWN
        val family = when {

            "krea2" in value -> return LoraCompatibility.INCOMPATIBLE
            "flux3" in value -> EditMotor.FLUX3
            Qwen21Lora.je(value) -> EditMotor.QWEN21
            "klein" in value && "4b" in value -> return LoraCompatibility.INCOMPATIBLE
            "klein" in value && "9b" in value -> EditMotor.KLEIN

            "qwen" in value -> return LoraCompatibility.INCOMPATIBLE

            "klein" in value || "flux2" in value -> return LoraCompatibility.UNKNOWN
            listOf("flux1", "fluxdev", "fluxfill", "fluxkontext", "sdxl", "sd15", "sd3", "zimage", "minimax", "wan2")
                .any { it in value } -> return LoraCompatibility.INCOMPATIBLE
            else -> return LoraCompatibility.UNKNOWN
        }
        return if (family == motor) LoraCompatibility.MATCH else LoraCompatibility.INCOMPATIBLE
    }

    fun encode(choices: Map<EditMotor, EditLora>): JSONObject = JSONObject().apply {
        choices.forEach { (motor, lora) -> put(motor.name, JSONObject()
            .put("name", lora.name).put("strength", lora.strength.toDouble())) }
    }

    fun decode(root: JSONObject?): Map<EditMotor, EditLora> = EditMotor.entries.mapNotNull { motor ->
        val entry = root?.optJSONObject(motor.name) ?: return@mapNotNull null
        val strength = entry.optDouble("strength", .8).toFloat()
        motor to EditLora(entry.optString("name"), strength.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: .8f)
    }.toMap()
}
