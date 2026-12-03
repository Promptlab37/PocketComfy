package cz.promptlab.h3video.data

import cz.promptlab.h3video.comfy.T2iModel
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object ImageLoras {
    private fun norm(s: String) = s.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    fun compatibility(model: T2iModel, file: EditLoraFile): LoraCompatibility {
        val metadata = file.metadata?.let { m -> listOf("ss_base_model_version", "ss_sd_model_name",
            "modelspec.architecture", "modelspec.implementation", "base_model", "base_model_name_or_path")
            .mapNotNull { m.optString(it).takeIf(String::isNotBlank) }.joinToString(" ") }.orEmpty()
        if (Qwen21Lora.jeVestavena(norm(file.name))) return LoraCompatibility.BUILT_IN
        val fromMetadata = classify(model, norm(metadata))
        return if (fromMetadata != LoraCompatibility.UNKNOWN) fromMetadata else classify(model, norm(file.name))
    }

    private fun classify(model: T2iModel, value: String): LoraCompatibility {
        val family = when {
            "ernie" in value -> "ernie"
            ("klein" in value && "4b" in value) || "f2k4b" in value -> "klein4"
            ("klein" in value && "9b" in value) || "f2k9b" in value -> "klein9"

            "flux3" in value || "f3k" in value || "klein3" in value -> "flux3"
            Qwen21Lora.je(value) -> "qwen21"

            "zimage" in value || value.startsWith("zit") ||
            listOf("qwen", "krea", "minimax", "wan", "sdxl", "sd15", "flux1", "fluxdev", "fluxkontext")
                .any { it in value } -> "other"
            else -> return LoraCompatibility.UNKNOWN
        }
        val expected = when {
            model == T2iModel.KLEIN -> "klein9"
            model == T2iModel.FLUX3 -> "flux3"

            model == T2iModel.SENSENOVA -> "sensenova"

            model == T2iModel.MING -> "ming"

            model == T2iModel.H3IMAGE -> "h3image"

            model.jeQwen21 -> "qwen21"
            else -> "ernie"
        }
        return if (family == expected) LoraCompatibility.MATCH else LoraCompatibility.INCOMPATIBLE
    }

    fun selected(p: GenParams): List<EditLora> {
        val model = T2iModel.zId(p.zimageModel)
        return p.imageLoras[model.id] ?: emptyList()
    }

    fun encode(choices: Map<String, List<EditLora>>) = JSONObject().apply {
        choices.forEach { (model, loras) -> put(model, JSONArray().apply {
            loras.take(2).forEach { put(JSONObject().put("name", it.name).put("strength", it.strength.toDouble())) }
        }) }
    }.toString()

    fun decode(text: String): Map<String, List<EditLora>> = runCatching {
        val root = JSONObject(text)
        T2iModel.entries.mapNotNull { model ->
            val a = root.optJSONArray(model.id) ?: return@mapNotNull null
            model.id to (0 until minOf(a.length(), 2)).map { i ->
                val item = a.optJSONObject(i) ?: JSONObject()
                val strength = item.optDouble("strength", .8).toFloat()
                EditLora(item.optString("name"), strength.takeIf { it.isFinite() }?.coerceIn(0f, 2f) ?: .8f)
            }
        }.toMap()
    }.getOrDefault(emptyMap())
}
