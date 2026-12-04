package cz.promptlab.h3video.server

import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

internal object Spolecne {

    fun seed(j: JSONObject): Long =
        j.optLong("seed", -1L).takeIf { it >= 0 } ?: (Random.nextLong() and 0x7FFF_FFFF_FFFF_FFFFL)

    fun fotka(jmeno: String): String {
        val f = jmeno.trim()
        if (f.contains("..") || f.startsWith("/") || f.contains('\\') || f.contains(':'))
            throw ChybaZadani("Fotka musí být jméno souboru ve vstupní složce ComfyUI.")
        return f
    }

    fun fotky(j: JSONObject, klic: String): List<String> = (j.optJSONArray(klic) ?: JSONArray()).let { a ->
        (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }.map { fotka(it) }
    }

    fun text(j: JSONObject, klic: String): String? = if (j.isNull(klic)) null else j.optString(klic)
}
