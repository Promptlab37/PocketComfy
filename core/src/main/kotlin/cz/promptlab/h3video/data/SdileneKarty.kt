package cz.promptlab.h3video.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object SdileneKarty {

    private val ID = Regex("^[A-Z0-9_]{1,64}$")
    const val MAX_KARET = 100

    data class Mistni(
        val skryte: Set<String>,
        val zmeneno: Long,
        val ceka: Boolean,

        val prvni: Boolean = false,
    )

    data class Vzdaleny(val skryte: Set<String>, val zmeneno: Long, val vychozi: Boolean = false)

    sealed interface Krok {

        data object Nic : Krok

        data class Prevzit(val skryte: Set<String>, val zmeneno: Long) : Krok

        data class Zapsat(val skryte: Set<String>, val zmeneno: Long) : Krok
    }

    fun sluc(mistni: Mistni, server: Vzdaleny, ted: Long): Krok = when {
        mistni.skryte == server.skryte -> Krok.Nic
        server.zmeneno <= 0L ->
            if (mistni.skryte.isEmpty()) Krok.Nic
            else Krok.Zapsat(mistni.skryte, if (mistni.zmeneno > 0L) mistni.zmeneno else ted)
        mistni.ceka && mistni.zmeneno > server.zmeneno -> Krok.Zapsat(mistni.skryte, mistni.zmeneno)

        mistni.prvni && mistni.skryte.isNotEmpty() && server.vychozi ->
            Krok.Zapsat(mistni.skryte, casZmeny(ted, server.zmeneno))
        else -> Krok.Prevzit(server.skryte, server.zmeneno)
    }

    fun casZmeny(ted: Long, znamyCasServeru: Long): Long = maxOf(ted, znamyCasServeru + 1)

    fun platneId(id: String): Boolean = ID.matches(id)

    fun cizi(skryte: Set<String>): Set<String> {
        val zname = NABIZENE_KARTY.map { it.name }.toSet()
        return skryte.filter { it !in zname && platneId(it) }.toSet()
    }

    fun kOdeslani(ucinne: Set<Mode>, cizi: Set<String>): Set<String> =
        (ucinne.filter { it.nabizena }.map { it.name } + cizi).filter(::platneId).take(MAX_KARET).toSet()

    data class Prevzato(val karty: Set<Mode>, val volby: Set<String>)

    fun prevezmi(zeServeru: Set<String>, skryteVolby: Set<String>): Prevzato {
        var karty = NABIZENE_KARTY.filter { it.name in zeServeru }.toSet()

        if (NABIZENE_KARTY.all { it in karty }) karty = karty - NABIZENE_KARTY.first()
        var volby = skryteVolby
        val schovaneVolbami = VolbyKaret.ucinneSkryte(emptySet(), volby) - karty
        schovaneVolbami.forEach { k -> volby = volby - VolbyKaret.proKartu(k).map { it.klic }.toSet() }
        return Prevzato(karty, volby)
    }

    fun rozeber(j: JSONObject): Vzdaleny? {
        val pole = j.optJSONArray("skryte_karty") ?: return null
        val karty = (0 until pole.length()).mapNotNull { (pole.opt(it) as? String)?.takeIf(::platneId) }.toSet()
        return Vzdaleny(karty, j.optLong("zmeneno", 0L).coerceAtLeast(0L), vychozi = j.optString("zdroj") != ZDROJ_UZIVATEL)
    }

    const val ZDROJ_UZIVATEL = "uzivatel"

    fun telo(skryte: Set<String>, zmeneno: Long): JSONObject =
        JSONObject().put("skryte_karty", JSONArray(skryte.sorted())).put("zmeneno", zmeneno).put("zdroj", ZDROJ_UZIVATEL)
}

class SdileneKartyKlient(base: String) {
    private val base: String = base.trimEnd('/')

    fun nacti(): SdileneKarty.Vzdaleny? = runCatching {
        HTTP.newCall(Request.Builder().url("$base/nastaveni/sdilene").build()).execute().use { r ->
            if (!r.isSuccessful) null else SdileneKarty.rozeber(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    fun zapis(skryte: Set<String>, zmeneno: Long): SdileneKarty.Vzdaleny? = runCatching {
        val telo = SdileneKarty.telo(skryte, zmeneno).toString().toRequestBody("application/json".toMediaType())
        HTTP.newCall(Request.Builder().url("$base/nastaveni/sdilene").put(telo).build()).execute().use { r ->
            if (!r.isSuccessful) null else SdileneKarty.rozeber(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    private companion object {
        val HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS)
                .writeTimeout(6, TimeUnit.SECONDS).build()
        }
    }
}
