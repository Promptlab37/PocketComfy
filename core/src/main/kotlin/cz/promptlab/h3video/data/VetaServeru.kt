package cz.promptlab.h3video.data

import org.json.JSONObject

object VetaServeru {

    fun z(j: JSONObject?, klic: String): String? {
        val cesky = text(j, klic) ?: return null
        if (!Jazyk.anglicky) return cesky
        return text(j, klic + "_en") ?: Jazyk.anglickaVerze(cesky) ?: cesky
    }

    private fun text(j: JSONObject?, klic: String): String? =
        if (j == null || j.isNull(klic)) null else j.optString(klic).ifBlank { null }
}
