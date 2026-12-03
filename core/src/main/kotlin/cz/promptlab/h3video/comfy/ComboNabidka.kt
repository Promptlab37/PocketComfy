package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.nabidkaArr(klic: String): JSONArray {
    val spec = optJSONArray(klic) ?: return JSONArray()
    spec.optJSONArray(0)?.let { return it }
    if (spec.optString(0) == "COMBO") {
        spec.optJSONObject(1)?.optJSONArray("options")?.let { return it }
    }
    return JSONArray()
}

fun JSONObject.nabidka(klic: String): List<String> {
    val a = nabidkaArr(klic)
    return (0 until a.length()).map { a.optString(it) }
}
