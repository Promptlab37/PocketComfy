package cz.promptlab.h3video.asistent

import cz.promptlab.h3video.chat.ChatKlient
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsClient
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AsistentKlient(private val base: String) {

    class Odmitnuto(zprava: String, val kod: String) : IOException(zprava)

    private val http: OkHttpClient get() = HiggsClient.SDILENY_LAUNCHER

    fun nazvyHlasu(): List<String> = try {
        http.newCall(Request.Builder().url("$base/voices").build()).execute().use { r ->
            if (!r.isSuccessful) emptyList()
            else jmena(JSONObject(r.body?.string().orEmpty()).optJSONArray("voices"), "name")
        }
    } catch (_: Exception) { emptyList() }

    fun jmenaPostav(): List<String> = try {
        http.newCall(Request.Builder().url("$base/asistent/knihovna").build()).execute().use { r ->
            if (!r.isSuccessful) emptyList()
            else {
                val postavy = JSONObject(r.body?.string().orEmpty()).optJSONArray("postavy")
                jmena(postavy, "jmeno") + (0 until (postavy?.length() ?: 0)).flatMap { i ->
                    val p = postavy?.optJSONObject(i)?.optJSONArray("prezdivky")
                    (0 until (p?.length() ?: 0)).map { p!!.optString(it) }
                }.filter { it.isNotBlank() }
            }
        }
    } catch (_: Exception) { emptyList() }

    private fun jmena(pole: JSONArray?, klic: String): List<String> =
        (0 until (pole?.length() ?: 0)).mapNotNull { i -> pole?.optJSONObject(i)?.optString(klic)?.takeIf { it.isNotBlank() } }

    fun zaloz(
        klientId: String, text: String, prilohy: List<String>, navazujeNa: String?, potvrzovat: String, anglicky: Boolean,

        role: List<String> = emptyList(),
    ): String {
        val telo = JSONObject()
            .put("klient_id", klientId).put("text", text).put("zdroj", "appka").put("potvrzovat", potvrzovat)
            .put("jazyk", if (anglicky) "en" else "cs")
            .put("prilohy", JSONArray().apply {
                prilohy.forEachIndexed { i, s ->
                    put(JSONObject().put("soubor", s).apply { role.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { put("role", it) } })
                }
            })
        if (!navazujeNa.isNullOrBlank()) telo.put("navazuje_na", navazujeNa)
        return posli("/asistent/zakazka", telo).optString("id").ifBlank { throw IOException(t("Počítač zakázku nepřijal.")) }
    }

    fun seznam(): List<AsSouhrn> =
        http.newCall(Request.Builder().url("$base/asistent/zakazky").build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException(t("Počítač odpověděl chybou %d.").format(r.code))
            val a = JSONObject(r.body?.string().orEmpty()).optJSONArray("zakazky") ?: JSONArray()
            (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(AsSouhrn::zJson) }
        }

    fun zakazka(id: String): AsZakazka? =
        http.newCall(Request.Builder().url("$base/asistent/zakazka/$id").build()).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw IOException(t("Počítač odpověděl chybou %d.").format(r.code))
            AsZakazka.zOdpovedi(JSONObject(r.body?.string().orEmpty()))
        }

    fun schval(id: String, verze: Int) { posli("/asistent/zakazka/$id/schvalit", JSONObject().put("verze", verze)) }

    fun odpovez(id: String, odpovedi: List<String>?, verze: Int = 0) {
        val telo = if (odpovedi == null) JSONObject().put("rozhodni_sam", true)
            else JSONObject().put("odpovedi", JSONArray().apply { odpovedi.forEach { put(it) } })
        if (verze > 0) telo.put("verze", verze)
        posli("/asistent/zakazka/$id/odpoved", telo)
    }

    fun zmenPlan(id: String, text: String, verze: Int) {
        posli("/asistent/zakazka/$id/zmenit", JSONObject().put("text", text).apply { if (verze > 0) put("verze", verze) })
    }

    fun dejVstup(id: String, krok: String, soubor: String? = null, hodnota: String? = null) {
        val telo = JSONObject().put("krok", krok)
        soubor?.let { telo.put("soubor", it) }
        hodnota?.let { telo.put("hodnota", it) }
        posli("/asistent/zakazka/$id/vstup", telo)
    }

    fun doKarty(id: String, krok: String?, prepsat: Boolean = false): DoKarty =
        posli("/asistent/zakazka/$id/do-karty", JSONObject().apply {
            krok?.let { put("krok", it) }
            if (prepsat) put("prepsat", true)
        }).let { DoKarty(it.optString("karta"), it.optBoolean("prepsano", false)) }

    data class DoKarty(val karta: String, val prepsano: Boolean)

    fun pripojClauda(potvrzeno: Boolean = false): Boolean =
        posli("/asistent/claude/pripojit", JSONObject().put("potvrzeno", potvrzeno)).optBoolean("pripojeno")

    fun knihovna(): JSONObject? = try {
        http.newCall(Request.Builder().url("$base/asistent/knihovna").build()).execute().use { r ->
            if (!r.isSuccessful) null else JSONObject(r.body?.string().orEmpty())
        }
    } catch (_: Exception) { null }

    fun bajty(url: String): ByteArray? = try {
        http.newCall(Request.Builder().url(url).build()).execute().use { r -> if (r.isSuccessful) r.body?.bytes() else null }
    } catch (_: Exception) { null }

    fun snimek(soubor: String, typ: String, cast: Float, sirka: Int = 384): String =
        "${nahled(soubor, typ, sirka)}&cast=$cast"

    fun zastav(id: String) { posli("/asistent/zakazka/$id/zastavit", JSONObject()) }

    fun zopakuj(id: String, zmena: String? = null) {
        posli("/asistent/zakazka/$id/zopakovat", JSONObject().apply { zmena?.takeIf { it.isNotBlank() }?.let { put("zmena", it) } })
    }
    fun skryj(id: String) { posli("/asistent/zakazka/$id/skryt", JSONObject()) }

    fun posliKnihovnu(knihovna: JSONObject) { posli("/asistent/knihovna", knihovna) }

    fun vycisti(text: String): String? = try {
        HiggsClient.DIKTAT.newCall(
            Request.Builder().url("$base/diktat/vycistit").post(JSONObject().put("text", text).toString().toRequestBody(JSON)).build(),
        ).execute().use { r ->
            if (!r.isSuccessful) null else JSONObject(r.body?.string().orEmpty()).optString("text").takeIf { it.isNotBlank() }
        }
    } catch (_: Exception) { null }

    fun nahled(soubor: String, typ: String = "output", sirka: Int = 384): String =
        "$base/asistent/nahled?soubor=${URLEncoder.encode(soubor, "UTF-8")}&typ=$typ&w=$sirka"

    fun cti(
        id: String, od: Int, pripraveno: (Call) -> Unit = {}, zruseno: () -> Boolean = { false },
        naSpojeni: (Boolean) -> Unit = {},

        ziva: () -> Boolean = { true },
        naUdalost: (JSONObject) -> Unit,
    ) {
        var dalsi = od
        var konec = false
        var pokus = 0
        var vypadekOd = 0L
        while (!konec && !zruseno()) {
            if (pokus > 0) {
                if (vypadekOd == 0L) vypadekOd = System.currentTimeMillis()
                if (System.currentTimeMillis() - vypadekOd > NAPOJOVAT_MS) throw IOException(t("Spojení s počítačem se nepodařilo obnovit."))
                naSpojeni(false)
                Thread.sleep(if (pokus < 10) 2000 else 8000)
                if (zruseno()) return
            }
            pokus++
            try {
                val call = ChatKlient.PROUD.newCall(Request.Builder().url("$base/asistent/zakazka/$id/udalosti?od=$dalsi").build())
                pripraveno(call)
                call.execute().use { r ->
                    if (r.code == 404) throw Odmitnuto(t("Zakázka už na počítači není."), "neni")
                    if (!r.isSuccessful) throw IOException(t("Počítač odpověděl chybou %d.").format(r.code))
                    val zdroj = r.body?.source() ?: throw IOException(t("Počítač neposlal odpověď."))
                    naSpojeni(true)
                    vypadekOd = 0L
                    pokus = 1
                    while (true) {
                        val radek = zdroj.readUtf8Line() ?: break
                        if (radek.isBlank()) continue
                        val j = runCatching { JSONObject(radek) }.getOrNull() ?: continue
                        if (j.has("ping")) continue

                        if (j.optString("typ") == "znovu") {
                            dalsi = 0
                            naUdalost(j)
                            continue
                        }
                        dalsi = maxOf(dalsi, j.optInt("n", dalsi) + 1)
                        if (j.optString("typ") == "konec") konec = true
                        naUdalost(j)
                    }
                }

                if (!konec && !ziva()) konec = true
            } catch (e: Odmitnuto) {
                throw e
            } catch (e: IOException) {
                if (zruseno()) return
            }
        }
    }

    private fun posli(cesta: String, telo: JSONObject): JSONObject =
        http.newCall(Request.Builder().url(base + cesta).post(telo.toString().toRequestBody(JSON)).build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            val j = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
            if (!r.isSuccessful) {

                val zprava = AsZakazka.veta(j, "chyba").ifBlank { j.optString("error") }
                if (r.code == 404 && zprava.isBlank()) throw IOException(t("Počítač Asistenta ještě neumí. Aktualizuj PocketComfy na počítači."))
                throw Odmitnuto(zprava.ifBlank { t("Počítač odpověděl chybou %d.").format(r.code) }, j.optString("kod"))
            }
            j
        }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        const val NAPOJOVAT_MS = 10L * 60 * 1000

        const val KOD_PREPSAT = "prepsat"

        const val KOD_OKNO = "okno"

        fun dotazPrepsat(e: Throwable?): String? =
            (e as? Odmitnuto)?.takeIf { it.kod == KOD_PREPSAT }?.message
                ?.ifBlank { t("V téhle kartě už máš rozdělanou práci. Když ji otevřeš z Asistenta, přepíše se.") }
        val NEUMI = AsStav(umi = false, claude = false, claudeDuvod = "", mcp = false, hrajeSe = false, limit = null)

        fun procNejde(s: AsStav?): String? = when {
            s == null -> t("Počítač neodpovídá. Zkontroluj, že je zapnutý a že na něm běží PocketComfy.")
            !s.umi -> t("Počítač Asistenta ještě neumí. Aktualizuj PocketComfy na počítači.")
            !s.claude -> s.claudeDuvod.ifBlank { t("Asistent potřebuje Claude Code na počítači.") }
            !s.mcp -> t("Na počítači neběží propojení pro Asistenta (MCP). Restartuj PocketComfy na počítači.")
            else -> null
        }
    }
}
