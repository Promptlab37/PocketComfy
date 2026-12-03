package cz.promptlab.h3video.engine

import org.json.JSONObject

object VystupyBehu {
    fun poradiKlicu(outputs: JSONObject, graf: JSONObject?): List<String> {
        val spotrebovane = mutableSetOf<String>()
        graf?.keys()?.forEach { id ->
            val vstupy = graf.optJSONObject(id)?.optJSONObject("inputs") ?: return@forEach
            vstupy.keys().forEach { k -> vstupy.optJSONArray(k)?.takeIf { it.length() == 2 }?.optString(0)?.let { spotrebovane += it } }
        }
        return outputs.keys().asSequence().toList().sortedBy { if (it in spotrebovane) 1 else 0 }
    }
}
