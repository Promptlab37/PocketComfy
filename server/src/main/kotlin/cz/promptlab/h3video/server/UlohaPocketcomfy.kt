package cz.promptlab.h3video.server

import org.json.JSONObject
import java.util.UUID

object UlohaPocketcomfy {

    const val HLAVICKA_KLIENTA = "X-PocketComfy-Klient"

    const val KLIC_KLIENTA = "_pocketcomfyKlient"

    const val MAX_ZADANI = 300

    fun clientIdWebu(): String = "web-" + UUID.randomUUID().toString()

    fun klient(hodnota: String?): String? =
        hodnota?.trim()?.takeIf { it.isNotEmpty() && it.length <= 80 && it.all { c -> c.isLetterOrDigit() || c == '-' } }

    fun zkrat(text: String?): String = text.orEmpty().trim().let { if (it.length > MAX_ZADANI) it.take(MAX_ZADANI) else it }

    fun zdroj(popis: JSONObject?): String = if (popis?.optString("zdroj") == "asistent") "asistent" else "web"

    fun extra(
        karta: String,
        zadani: String?,
        klient: String? = null,
        beh: String? = null,
        pomocny: Boolean = false,
        od: Long = System.currentTimeMillis(),
        zdroj: String = "web",
    ): JSONObject {
        val p = JSONObject().put("zdroj", zdroj).put("karta", karta.trim()).put("zadani", zkrat(zadani)).put("od", od)
        klient?.let { p.put("klient", it) }
        beh?.let { p.put("beh", it) }
        if (pomocny) p.put("pomocny", true)
        return JSONObject().put("pocketcomfy", p)
    }

    fun doplnOdeslani(extra: JSONObject?, klient: String?): JSONObject {
        val ven = extra?.let { JSONObject(it.toString()) } ?: JSONObject()
        val p = ven.optJSONObject("pocketcomfy") ?: JSONObject()
        p.put("zdroj", "web")
        p.put("karta", p.optString("karta").trim())
        p.put("zadani", zkrat(p.optString("zadani")))
        if (p.optLong("od", 0L) <= 0L) p.put("od", System.currentTimeMillis())
        if (!p.has("klient")) klient?.let { p.put("klient", it) }
        ven.put("pocketcomfy", p)
        return ven
    }
}
