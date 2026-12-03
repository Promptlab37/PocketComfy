package cz.promptlab.h3video.higgs

import org.json.JSONArray
import org.json.JSONObject

data class VoiceObsazeni(
    val f0Hz: Double? = null,
    val tempoSlabik: Double? = null,
    val vyska: String = "",
    val energie: String = "",
    val barva: List<String> = emptyList(),
    val role: List<String> = emptyList(),

    val auto: String = "",

    val celeJmeno: String = "",
) {
    fun doJson(): JSONObject = JSONObject().apply {
        f0Hz?.let { put("f0_median_hz", it) }
        tempoSlabik?.let { put("tempo_slabik_s", it) }
        if (vyska.isNotEmpty()) put("vyska", vyska)
        if (energie.isNotEmpty()) put("energie", energie)
        if (barva.isNotEmpty()) put("barva", JSONArray(barva))
        if (role.isNotEmpty()) put("role", JSONArray(role))
        if (auto.isNotEmpty()) put("auto", auto)
        if (celeJmeno.isNotEmpty()) put("cele_jmeno", celeJmeno)
    }

    companion object {
        fun zJson(j: JSONObject): VoiceObsazeni = VoiceObsazeni(
            f0Hz = j.optDouble("f0_median_hz").takeIf { !it.isNaN() && it > 0 },
            tempoSlabik = j.optDouble("tempo_slabik_s").takeIf { !it.isNaN() && it > 0 },
            vyska = j.optString("vyska", ""),
            energie = j.optString("energie", ""),
            barva = seznam(j.opt("barva")),
            role = seznam(j.opt("role")),
            auto = j.optString("auto", "").lowercase(),
            celeJmeno = j.optString("cele_jmeno", ""),
        )

        private fun seznam(v: Any?): List<String> = when (v) {
            is JSONArray -> (0 until v.length()).map { v.optString(it) }.filter { it.isNotBlank() }
            is String -> v.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
            else -> emptyList()
        }
    }
}
