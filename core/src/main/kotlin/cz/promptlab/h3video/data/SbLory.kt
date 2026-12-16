package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class SbLora(val soubor: String, val sila: Float = SbLory.VYCHOZI, val spoustec: String = "")

object SbLory {
    const val MAX = 3
    const val MIN_SILA = 0f
    const val MAX_SILA = 1.5f
    const val VYCHOZI = 0.8f

    private val H3 = Regex("(^|[^a-z0-9])h3([^a-z0-9]|$)")
    private val RYCHLOSTNI = Regex(
        "turbo|taomate|fasth3|lightx2v|lightning|[0-9]-?steps?([^a-z]|$)|(^|[^a-z])(acc|pdd)([^a-z]|$)"
    )
    private val ZAKLAD = listOf(
        "ss_base_model_version", "base_model", "modelspec.architecture",
        "ss_sd_model_name", "base_model_name_or_path",
    )

    private fun normalizovany(text: String) = text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    fun jeVeSlozceH3(soubor: String): Boolean =
        soubor.replace('\\', '/').substringBefore('/', "").equals("h3", ignoreCase = true)

    fun jeH3(soubor: String, metadata: JSONObject? = null): Boolean {
        if (jeVeSlozceH3(soubor)) return true
        val zaklad = metadata?.let { m -> ZAKLAD.mapNotNull { k -> m.optString(k).takeIf { it.isNotBlank() } } }
            .orEmpty().joinToString(" ")
        if (zaklad.isNotBlank()) {
            val n = normalizovany(zaklad)
            if ("minimax" in n) return true

            if (n.isNotBlank()) return false
        }
        val jmeno = soubor.lowercase(Locale.ROOT)
        return "minimax" in normalizovany(jmeno) || H3.containsMatchIn(jmeno)
    }

    fun jeVestavena(soubor: String): Boolean {
        val jmeno = soubor.lowercase(Locale.ROOT)
        val zaklad = jmeno.substringAfterLast('/').substringAfterLast('\\')
        return zaklad == cz.promptlab.h3video.comfy.RealismusLora.SOUBOR.lowercase(Locale.ROOT) ||
            zaklad == cz.promptlab.h3video.comfy.DetailyLora.SOUBOR.lowercase(Locale.ROOT) ||
            "realismpeople" in normalizovany(zaklad) || RYCHLOSTNI.containsMatchIn(jmeno)
    }

    fun nabidka(soubory: List<EditLoraFile>, vybrane: List<SbLora>): List<EditLoraFile> =
        soubory.filter { f ->
            jeH3(f.name, f.metadata) && !jeVestavena(f.name) && vybrane.none { it.soubor == f.name }
        }.distinctBy { it.name }.sortedBy { it.name.lowercase(Locale.ROOT) }

    fun platne(vybrane: List<SbLora>, naServeru: Collection<String>): List<SbLora> {
        val mnozina = naServeru.toSet()
        return vybrane.filter { it.soubor in mnozina }
    }

    fun kratkeJmeno(soubor: String): String =
        soubor.substringAfterLast('/').substringAfterLast('\\').removeSuffix(".safetensors")

    fun sila(l: SbLora): Double =
        Math.round(l.sila.coerceIn(MIN_SILA, MAX_SILA) * 100.0) / 100.0

    fun zNastaveni(lory: List<LoraEntry>): List<SbLora> =
        lory.filter { it.enabled && it.name.isNotBlank() && it.strength > 0f }.map { SbLora(it.name, it.strength.coerceIn(MIN_SILA, MAX_SILA)) }

    fun doGrafu(lory: List<SbLora>): List<SbLora> =
        lory.filter { it.soubor.isNotBlank() && sila(it) != 0.0 }.distinctBy { it.soubor }.take(MAX)

    private fun obsahuje(text: String, slovo: String): Boolean =
        Regex("(?i)(?<![\\p{L}\\p{N}])" + Regex.escape(slovo) + "(?![\\p{L}\\p{N}])").containsMatchIn(text)

    fun spoustec(l: SbLora): String =
        l.spoustec.trim().ifBlank { H3LoraTriggery.pro(l.soubor).orEmpty().trim() }

    fun sTriggery(text: String, lory: List<SbLora>): String {
        var vysledek = text
        doGrafu(lory).map { spoustec(it) }.filter { it.isNotBlank() }.distinct().reversed().forEach { slovo ->
            if (!obsahuje(vysledek, slovo)) vysledek = "$slovo,\n$vysledek"
        }
        return vysledek
    }

    fun zakoduj(lory: List<SbLora>): JSONArray = JSONArray().also { a ->
        lory.forEach { a.put(JSONObject().put("soubor", it.soubor).put("sila", it.sila.toDouble()).put("spoustec", it.spoustec)) }
    }

    fun dekoduj(a: JSONArray?): List<SbLora> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val soubor = o.optString("soubor").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val sila = o.optDouble("sila", VYCHOZI.toDouble()).toFloat().takeIf { it.isFinite() } ?: VYCHOZI
            SbLora(soubor, sila.coerceIn(MIN_SILA, MAX_SILA), o.optString("spoustec"))
        }.distinctBy { it.soubor }.take(MAX)
    }
}
