package cz.promptlab.h3video.asistent

import cz.promptlab.h3video.higgs.HiggsClient
import okhttp3.Request
import org.json.JSONObject

object AsistentPripojeni {

    class Odpoved(val kod: Int, val telo: String)

    enum class Druh { NEODPOVIDA, STARSI, PRIPRAVEN }

    data class Vysledek(
        val druh: Druh,

        val zaklad: String? = null,

        val pocket: Boolean? = null,
        val stav: AsStav? = null,
    ) {

        val proObrazovku: AsStav?
            get() = when (druh) {
                Druh.NEODPOVIDA -> null
                Druh.STARSI -> AsistentKlient.NEUMI
                Druh.PRIPRAVEN -> stav
            }
    }

    fun zjisti(adresa: String, spoustec: String, znamy: String?, sonda: (String) -> Odpoved?): Vysledek {
        val raw = adresa.trim().trimEnd('/')
        if (raw.isBlank()) return Vysledek(Druh.NEODPOVIDA)
        if (!znamy.isNullOrBlank()) {
            val o = sonda("$znamy/asistent/stav") ?: return Vysledek(Druh.NEODPOVIDA)
            stav(o)?.let { return Vysledek(Druh.PRIPRAVEN, znamy, znamy == "$raw/higgs", it) }

        }
        val s = sonda("$raw/status") ?: return Vysledek(Druh.NEODPOVIDA)
        val pocket = s.kod in 200..299 && json(s.telo)?.optString("server") == "pocketcomfy"
        if (pocket) {
            val zaklad = "$raw/higgs"
            val o = sonda("$zaklad/asistent/stav") ?: return Vysledek(Druh.NEODPOVIDA, pocket = true)
            stav(o)?.let { return Vysledek(Druh.PRIPRAVEN, zaklad, true, it) }
            return if (o.kod == 404) Vysledek(Druh.STARSI, pocket = true) else Vysledek(Druh.NEODPOVIDA, pocket = true)
        }

        val zaklad = spoustec.trim().trimEnd('/')
        if (zaklad.isBlank()) return Vysledek(Druh.NEODPOVIDA, pocket = false)
        val o = sonda("$zaklad/asistent/stav") ?: return Vysledek(Druh.NEODPOVIDA, pocket = false)
        stav(o)?.let { return Vysledek(Druh.PRIPRAVEN, zaklad, false, it) }

        val jeSpoustec = o.kod == 404 && sonda("$zaklad/status")?.let { it.kod in 200..299 && json(it.telo)?.has("higgs") == true } == true
        return Vysledek(if (jeSpoustec) Druh.STARSI else Druh.NEODPOVIDA, pocket = false)
    }

    private fun json(telo: String): JSONObject? = runCatching { JSONObject(telo) }.getOrNull()

    private fun stav(o: Odpoved): AsStav? {
        if (o.kod !in 200..299) return null
        val j = json(o.telo) ?: return null
        return if (j.has("claude") || j.has("api")) AsStav.zJson(j) else null
    }

    fun sitovaSonda(url: String): Odpoved? = try {
        HiggsClient.SDILENY_LAUNCHER.newCall(Request.Builder().url(url).build()).execute().use { r ->
            Odpoved(r.code, r.body?.string().orEmpty())
        }
    } catch (_: Exception) { null }
}
