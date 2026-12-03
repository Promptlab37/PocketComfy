package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import org.json.JSONArray
import org.json.JSONObject

data class ChybejiciSoubor(val trida: String, val vstup: String, val soubor: String)

data class AuditReport(

    val missingNodes: List<String>,

    val missingModels: List<ChybejiciSoubor>,

    val aioOk: Boolean,
    val checkedClasses: Int,
) {
    val ok: Boolean get() = missingNodes.isEmpty() && missingModels.isEmpty() && aioOk
}

object ServerAudit {

    private val DOSAZOVANE = setOf(
        "LoadImageWithFilename.image",
        "LoadImage.image",
    )

    val PRIDAVANE_ZA_BEHU = listOf(
        "ModelPreviewOverrideKJ",
        "MiniMaxH3TeaCache",

        "UnetLoaderGGUF",

        "H3CacheBust",
        "H3IdentityAnchor",
        "MiniMaxH3MemoryEfficientSageAttentionPatch",
        "LoraLoaderModelOnly",
        "LoadVideo",
        "LoadAudio",
        "GetVideoComponents",
        "VAEEncode",

        BingHledani.UZEL,

        SbHudbaBuilder.DUCK_CLASS,

        SbOstreniBuilder.RTX_CLASS,
        SbOstreniBuilder.SLICE_CLASS,
        SbOstreniBuilder.ULOZ_CLASS,
        SbOstreniBuilder.SPOJ_CLASS,

        SbPostprodukceBuilder.AKCE_CLASS,
        SbPostprodukceBuilder.TITULKY_CLASS,
    )

    val SOUBORY_ZA_BEHU: List<Triple<String, String, String>> = listOf(

        Triple("LoraLoaderModelOnly", "lora_name", cz.promptlab.h3video.data.REF2V_TURBO8),
        Triple("LoraLoaderModelOnly", "lora_name", cz.promptlab.h3video.data.TURBO8_LORA),
    )

    fun collect(templates: List<String>): Map<String, List<Pair<String, String>>> {
        val out = mutableMapOf<String, MutableList<Pair<String, String>>>()
        templates.forEach { text ->
            val wf = JSONObject(text)
            wf.keys().forEach { id ->
                val node = wf.optJSONObject(id) ?: return@forEach
                val cls = node.optString("class_type").takeIf { it.isNotEmpty() } ?: return@forEach
                val list = out.getOrPut(cls) { mutableListOf() }
                val inputs = node.optJSONObject("inputs") ?: return@forEach
                inputs.keys().forEach { k ->
                    val v = inputs.opt(k)
                    if (v is String && v.isNotBlank() && "$cls.$k" !in DOSAZOVANE) list += k to v
                }
            }
        }
        return out
    }

    fun options(spec: JSONObject, input: String): List<String>? {
        for (grp in listOf("required", "optional")) {
            val arr = spec.optJSONObject("input")?.optJSONObject(grp)
                ?.optJSONArray(input) ?: continue
            val first = arr.opt(0)
            if (first is JSONArray) return (0 until first.length()).map { first.optString(it) }
            if (first == "COMBO") {
                val opts = arr.optJSONObject(1)?.optJSONArray("options") ?: return emptyList()
                return (0 until opts.length()).map { opts.optString(it) }
            }
            return null
        }
        return null
    }

    fun run(client: ComfyClient, templates: List<String>): AuditReport {
        val potreby = collect(templates).toMutableMap()
        PRIDAVANE_ZA_BEHU.forEach { potreby.getOrPut(it) { mutableListOf() } }
        SOUBORY_ZA_BEHU.forEach { (cls, vstup, soubor) ->
            potreby[cls] = potreby[cls].orEmpty() + (vstup to soubor)
        }
        val chybiUzly = mutableListOf<String>()
        val chybiModely = mutableListOf<ChybejiciSoubor>()
        potreby.keys.sorted().forEach { cls ->
            val spec = client.objectInfo(cls)
            if (spec == null) {
                chybiUzly += cls
                return@forEach
            }
            potreby.getValue(cls).distinct().forEach { (input, value) ->
                val opts = options(spec, input) ?: return@forEach
                if (opts.isNotEmpty() && value !in opts) {
                    chybiModely += ChybejiciSoubor(cls, input, value)
                }
            }
        }
        return AuditReport(
            missingNodes = chybiUzly,
            missingModels = chybiModely.distinct(),
            aioOk = client.hasAllInOne(),
            checkedClasses = potreby.size,
        )
    }

    fun zprava(r: AuditReport): String = buildString {
        if (r.ok) {
            append(t("Server má všechno (%d druhů uzlů, balík All in One i modely).").format(r.checkedClasses))
            return@buildString
        }
        if (!r.aioOk) {
            append(t("Chybí balík ComfyUI-ALLinONE-MinimaxH3 — bez něj nejedou karty All in One a Dialogy.")).append('\n')
            append("  https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3\n\n")
        }
        if (r.missingNodes.isNotEmpty()) {
            append(t("CHYBĚJÍCÍ UZLY — doinstaluj balík a restartuj ComfyUI:")).append('\n')

            r.missingNodes.groupBy { Katalog.balikProUzel(it) }.forEach { (balik, uzly) ->
                if (balik == null) {
                    uzly.sorted().forEach { append("• ").append(it).append('\n') }
                    append("  (").append(t("neznámý balík — hledej název uzlu v ComfyUI-Manageru")).append(")\n")
                } else {

                    append("• ").append(t(balik.nazev)).append(" — ").append(t(balik.karty)).append('\n')
                    append("  ").append(t("chybí:")).append(' ').append(uzly.sorted().joinToString(", ")).append('\n')
                    if (balik.odkaz.isNotBlank()) append("  ").append(balik.odkaz).append('\n')
                }
            }
            append('\n')
        }
        if (r.missingModels.isNotEmpty()) {
            append(t("CHYBĚJÍCÍ MODELY — stáhni a nakopíruj do složky (restart netřeba):")).append('\n')
            r.missingModels.forEach { m ->
                val info = Katalog.soubor(m.soubor)
                val slozka = info?.slozka ?: Katalog.slozkaPodleVstupu(m.vstup) ?: "models"
                append("• ").append(m.soubor).append('\n')
                append("  → ").append(t(slozka))
                info?.karta?.let { append(" · ").append(t("karta")).append(' ').append(t(it)) }
                append('\n')
                info?.odkaz?.let { append("  ").append(it).append('\n') }
            }
            append('\n')
        }
        append(t("Úplný seznam včetně velikostí je v POZADAVKY.md v repozitáři appky."))
    }
}
