package cz.promptlab.h3video.data

import org.json.JSONObject

object LoraOdAutora {
    const val KLIC_SILA = "promptlab.sila"
    const val KLIC_POPIS = "promptlab.popis"

    fun sila(m: JSONObject?): Float? =
        m?.optString(KLIC_SILA)?.trim()?.replace(',', '.')?.toFloatOrNull()
            ?.takeIf { it.isFinite() && it > 0f && it <= 2f }

    fun popis(m: JSONObject?): String? =
        m?.optString(KLIC_POPIS)?.trim()?.takeIf { it.isNotBlank() && it != "null" }
}
