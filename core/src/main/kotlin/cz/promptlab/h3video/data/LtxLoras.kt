package cz.promptlab.h3video.data

import org.json.JSONObject
import java.util.Locale

object LtxLoras {

    private fun norm(text: String) =
        text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    private val CIZI = listOf(
        "flux1", "flux2", "fluxdev", "fluxfill", "fluxkontext", "krea2",
        "sdxl", "sd15", "sd3", "zimage", "qwenimage", "qwen2", "wan2",
        "minimaxh3", "hunyuan", "cogvideo", "mochi",
    )

    fun compatibility(file: EditLoraFile): LoraCompatibility =
        compatibility(file.name, file.metadata)

    fun compatibility(name: String, metadata: JSONObject? = null): LoraCompatibility {

        val base = metadata?.let { m ->
            listOf(
                "ss_base_model_version", "ss_sd_model_name", "modelspec.architecture",
                "modelspec.implementation", "base_model", "base_model_name_or_path",
            ).mapNotNull { k -> m.optString(k).takeIf { it.isNotBlank() } }.joinToString(" ")
        }.orEmpty()
        zMetadat(norm(base))?.let { return it }
        return zMetadat(norm(name)) ?: LoraCompatibility.UNKNOWN
    }

    private fun zMetadat(value: String): LoraCompatibility? = when {
        value.isBlank() -> null

        "ltx" in value -> LoraCompatibility.MATCH
        CIZI.any { it in value } -> LoraCompatibility.INCOMPATIBLE
        else -> null
    }

    fun serad(soubory: List<EditLoraFile>): List<EditLoraFile> =
        soubory.sortedWith(
            compareByDescending<EditLoraFile> { blizkost(norm(it.name)) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )

    private fun blizkost(value: String): Int = when {
        "ltx25" in value || "ltx2.5" in value -> 3
        "ltx23" in value || "ltx2.3" in value -> 2
        "ltx" in value -> 1
        else -> 0
    }

    fun poznamka(file: EditLoraFile): String = when (blizkost(norm(file.name))) {
        3 -> t("pro 2.5")
        2 -> t("pro 2.3 — na 2.5 sedí")
        1 -> t("rodina LTX")
        else -> ""
    }
}
