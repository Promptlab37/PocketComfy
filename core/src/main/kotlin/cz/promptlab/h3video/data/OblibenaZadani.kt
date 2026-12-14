package cz.promptlab.h3video.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object OblibenaZadani {

    const val MAX_POLOZEK = 200
    const val MAX_TEXT = 4000
    const val MAX_NAZEV = 60
    const val MAX_ID = 64

    const val SLOV_NAZVU = 4

    data class Polozka(val id: String, val nazev: String, val text: String)

    data class Stav(
        val seznam: List<Polozka> = emptyList(),
        val smazane: Set<String> = emptySet(),
        val znama: Set<String> = emptySet(),
    )

    private val MEZERY = Regex("\\s+")

    fun navrhNazvu(text: String): String =
        text.trim().split(MEZERY).filter { it.isNotEmpty() }.take(SLOV_NAZVU).joinToString(" ").take(MAX_NAZEV).trim()

    private fun platneId(id: String) = id.isNotEmpty() && id.length <= MAX_ID && id.none { it.isWhitespace() || it.isISOControl() }

    fun polozka(id: String, nazev: String, text: String): Polozka? {
        if (!platneId(id) || text.isBlank()) return null
        val t = text.take(MAX_TEXT)
        val n = nazev.split(MEZERY).filter { it.isNotEmpty() }.joinToString(" ").take(MAX_NAZEV).trim()
        return Polozka(id, n.ifEmpty { navrhNazvu(t) }, t)
    }

    fun pridej(s: Stav, id: String, nazev: String, text: String): Stav {
        val p = polozka(id, nazev, text) ?: return s
        val zbytek = s.seznam.filterNot { it.id == p.id }
        val odpadle = zbytek.drop(MAX_POLOZEK - 1).map { it.id }.toSet()
        return s.copy(
            seznam = listOf(p) + zbytek.take(MAX_POLOZEK - 1),
            smazane = s.smazane - p.id + odpadle.filter { it in s.znama },
        )
    }

    fun smaz(s: Stav, id: String): Stav =
        if (s.seznam.none { it.id == id }) s
        else s.copy(seznam = s.seznam.filterNot { it.id == id }, smazane = if (id in s.znama) s.smazane + id else s.smazane)

    fun vrat(s: Stav, p: Polozka, misto: Int): Stav {
        if (s.seznam.any { it.id == p.id }) return s
        val seznam = s.seznam.toMutableList().apply { add(misto.coerceIn(0, size), p) }.take(MAX_POLOZEK)
        return s.copy(seznam = seznam, smazane = s.smazane - p.id)
    }

    data class Slouceno(val stav: Stav, val zapsat: Boolean)

    fun sluc(s: Stav, server: List<Polozka>): Slouceno {
        val naServeru = server.map { it.id }.toSet()
        val nove = s.seznam.filter { it.id !in naServeru && it.id !in s.znama }
        val zeServeru = server.filter { it.id !in s.smazane }
        val seznam = (nove + zeServeru).distinctBy { it.id }.take(MAX_POLOZEK)
        return Slouceno(Stav(seznam, emptySet(), naServeru), zapsat = seznam != server)
    }

    fun poZapisu(server: List<Polozka>): Stav = Stav(server, emptySet(), server.map { it.id }.toSet())

    fun poSoubehu(pred: Stav, ted: Stav, server: List<Polozka>): Stav {
        val naServeru = server.map { it.id }.toSet()
        val zustaly = ted.seznam.map { it.id }.toSet()
        val smazaneBehem = pred.seznam.map { it.id }.filter { it !in zustaly }
        return ted.copy(smazane = (ted.smazane + smazaneBehem).filter { it in naServeru && it !in zustaly }.toSet(), znama = naServeru)
    }

    fun vloz(text: String, od: Int, po: Int, vkladany: String): Pair<String, Int> {
        val a = if (od < 0) text.length else od.coerceIn(0, text.length)
        val b = if (od < 0) text.length else po.coerceIn(a, text.length)
        val pred = text.substring(0, a)
        val za = text.substring(b)
        val vlevo = if (pred.isNotEmpty() && !pred.last().isWhitespace()) " " else ""
        val vpravo = if (za.isNotEmpty() && !za.first().isWhitespace()) " " else ""
        val stred = vlevo + vkladany.trim() + vpravo
        return (pred + stred + za) to (pred.length + stred.length)
    }

    fun zPole(a: JSONArray?): List<Polozka> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.opt("id") as? String ?: return@mapNotNull null
            val text = o.opt("text") as? String ?: return@mapNotNull null
            polozka(id, (o.opt("nazev") as? String).orEmpty(), text)
        }.distinctBy { it.id }.take(MAX_POLOZEK)
    }

    fun naPole(seznam: List<Polozka>): JSONArray =
        JSONArray(seznam.map { JSONObject().put("id", it.id).put("nazev", it.nazev).put("text", it.text) })

    fun rozeber(j: JSONObject): List<Polozka>? = j.optJSONArray("oblibena")?.let(::zPole)

    fun telo(seznam: List<Polozka>): JSONObject = JSONObject().put("oblibena", naPole(seznam))

    fun stavNaJson(s: Stav): JSONObject = JSONObject().put("seznam", naPole(s.seznam))
        .put("smazane", JSONArray(s.smazane.sorted())).put("znama", JSONArray(s.znama.sorted()))

    fun stavZJson(raw: String?): Stav {
        val j = runCatching { JSONObject(raw.orEmpty()) }.getOrNull() ?: return Stav()
        fun mnozina(k: String) = j.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.opt(it) as? String }.toSet() }.orEmpty()
        return Stav(zPole(j.optJSONArray("seznam")), mnozina("smazane"), mnozina("znama"))
    }
}

class OblibenaZadaniKlient(base: String) {
    private val base: String = base.trimEnd('/')

    fun nacti(): List<OblibenaZadani.Polozka>? = runCatching {
        HTTP.newCall(Request.Builder().url("$base/nastaveni/sdilene").build()).execute().use { r ->
            if (!r.isSuccessful) null else OblibenaZadani.rozeber(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    fun zapis(seznam: List<OblibenaZadani.Polozka>): List<OblibenaZadani.Polozka>? = runCatching {
        val telo = OblibenaZadani.telo(seznam).toString().toRequestBody("application/json".toMediaType())
        HTTP.newCall(Request.Builder().url("$base/nastaveni/sdilene").put(telo).build()).execute().use { r ->
            if (!r.isSuccessful) null else OblibenaZadani.rozeber(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    private companion object {
        val HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS).build()
        }
    }
}
