package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class SbMistniServer(
    zaklad: String,
    private val doprava: Doprava = Http(zaklad),
    private val cekej: suspend (Long) -> Unit = { delay(it) },
    private val ted: () -> Long = System::currentTimeMillis,
    override val pise: SbMistniPisatel = SbMistniPisatel.VYCHOZI,
) : SbMistniPocitac {

    private var claudaUmi = false

    @Volatile override var volaniClauda = 0
        private set

    interface Doprava {
        suspend fun volej(metoda: String, cesta: String, telo: String? = null, dlouhe: Boolean = false): Pair<Int, String>
    }

    data class Stav(
        val kDispozici: Boolean, val duvod: String, val model: Boolean, val adapter: Boolean, val lora: Boolean,

        val kresleni: Boolean = kDispozici, val duvodKresleni: String = if (kDispozici) "" else duvod,

        val claude: Pisatel? = null, val mistni: Pisatel = Pisatel(model || kDispozici, duvod),
    )

    data class Pisatel(val jde: Boolean, val duvod: String)

    suspend fun stav(): Stav? = dotazNaStav().stav

    data class Odpoved(val stav: Stav?, val odpovedel: Boolean)

    suspend fun dotazNaStav(): Odpoved = try {
        val (kod, text) = doprava.volej("GET", "stav")
        Odpoved(if (kod in 200..299) ctiStav(text) else null, true)
    } catch (e: IOException) {
        Odpoved(null, false)
    }

    override suspend fun scenar(text: String, policek: Int, jmena: List<String>, uloha: SbMistniUloha): SbMistniScenar {
        val j = krok("scenar", JSONObject().put("text", text).put("policek", policek).put("jmena", JSONArray(jmena)), uloha)
        return SbMistniScenar.zJson(j, policek)
            ?: throw SbMistniChyba(t("Počítač nevrátil scénář s %d políčky. Zkus to znovu.").format(policek))
    }

    override suspend fun plan(scenar: SbMistniScenar, uloha: SbMistniUloha): SbMistniPlan {
        val telo = JSONObject()
            .put("people", JSONArray(scenar.people.map { JSONObject().put("name", it.name).put("look", it.look).put("outfit_start", it.outfitStart) }))
            .put("panels", JSONArray(scenar.panels))
            .put("layout", SbMistniScenar.pole(scenar.layout))

        if (scenar.objects.isNotEmpty()) telo.put("objects", SbMistniScenar.pole(scenar.objects))
        val j = krok("plan", telo, uloha)
        if (!j.has("scenar")) j.put("scenar", JSONArray(scenar.panels))

        j.put("layout", SbMistniScenar.pole(scenar.layout))
        j.put("objects", SbMistniScenar.pole(scenar.objects.ifEmpty { "[]" }))
        return SbMistniPlan.zJson(j, scenar.panels.size)
            ?: throw SbMistniChyba(t("Počítač nevrátil plán s %d políčky. Zkus to znovu.").format(scenar.panels.size))
    }

    override suspend fun preklad(veta: String, uloha: SbMistniUloha): String {
        val j = krok("preklad", JSONObject().put("veta", veta).put("pise", pise.id), uloha)
        val text = j.optString("text").trim()
        if (text.isEmpty() || j.optString("pise", pise.id) != pise.id) throw SbMistniChyba(t("Počítač větu opravy nepřeložil. Zkus to znovu."))
        return text
    }

    override suspend fun navrhClaudem(text: String, policek: Int, format: SbMistniFormat, jmena: List<String>, uloha: SbMistniUloha): SbMistniPlan =
        planClauda(krok("navrh_claude", JSONObject().put("text", text).put("policek", policek).put("format", format.label)
            .put("jmena", JSONArray(jmena)), uloha), policek)

    override suspend fun prepisClaudem(text: String, plan: SbMistniPlan, radky: List<String>, format: SbMistniFormat, uloha: SbMistniUloha): SbMistniPlan =
        planClauda(krok("prepis_claude", JSONObject().put("text", text).put("plan", plan.doJson()).put("radky", JSONArray(radky))
            .put("format", format.label), uloha), radky.size)

    private fun planClauda(j: JSONObject, policek: Int): SbMistniPlan {
        val plan = SbMistniPlan.zJson(j, policek)
            ?: throw SbMistniChyba(t("Počítač nevrátil plán s %d políčky. Zkus to znovu.").format(policek))
        if (plan.napsal != SbMistniPisatel.CLAUDE.id) throw SbMistniChyba(t("Počítač nepotvrdil, že plán napsal Claude. Aktualizuj na něm PocketComfy."), nabidniMistni = true)
        return plan
    }

    override suspend fun uvolni() {
        try {
            doprava.volej("POST", "uvolni", "{}", dlouhe = true)
        } catch (e: IOException) {

        }
    }

    private suspend fun overClauda() {
        if (pise != SbMistniPisatel.CLAUDE || claudaUmi) return
        val o = dotazNaStav()
        if (!o.odpovedel) throw SbMistniChyba(t("Počítač neodpověděl. Zkontroluj, že běží a je připojený."))
        if (o.stav?.claude == null) throw SbMistniChyba(
            t("Počítač ještě neumí nechat plán psát Clauda. Aktualizuj na něm PocketComfy, nebo přepni psaní na místní model."), nabidniMistni = true)
        claudaUmi = true
    }

    private suspend fun krok(co: String, telo: JSONObject, uloha: SbMistniUloha): JSONObject {
        var id = uloha.id
        if (id == null) {
            overClauda()
            val (kod, text) = bezVypadku { doprava.volej("POST", "uloha", JSONObject(telo.toString()).put("krok", co).toString()) }

            if (kod == 404) return ctiOdpoved(bezVypadku { doprava.volej("POST", co, telo.toString(), dlouhe = true) })
            id = ctiOdpoved(kod to text).optString("id").ifEmpty { throw SbMistniChyba(t("Počítač krok nezaložil. Zkus to znovu.")) }
            uloha.zalozena(id)
        }
        try {
            return cekejNaUlohu(id, uloha)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { runCatching { doprava.volej("POST", "uloha/$id/zrus", "{}") } }
            throw e
        } finally {
            uloha.poznamka(null)
        }
    }

    private suspend fun cekejNaUlohu(id: String, uloha: SbMistniUloha): JSONObject {
        val od = ted()
        var vypadekOd = 0L
        while (true) {
            val odpoved = try {
                doprava.volej("GET", "uloha/$id")
            } catch (e: IOException) {

                if (vypadekOd == 0L) vypadekOd = ted()
                if (ted() - vypadekOd > VYPADEK_MS) throw SbMistniChyba(
                    t("Počítač přestal odpovídat (%s). Zkontroluj, že běží a je připojený, a zkus to znovu.").format(e.javaClass.simpleName), e)
                if (ted() - vypadekOd > 10_000L) uloha.poznamka(t("Počítač neodpovídá, zkouším to dál…"))
                null
            }
            if (odpoved != null) {
                vypadekOd = 0L
                if (odpoved.first == 404) throw SbMistniChyba(t("Počítač místní storyboard neumí (starší spouštěč)."))
                val j = ctiOdpoved(odpoved)
                when (j.optString("stav")) {
                    "hotovo" -> {
                        val vysledek = j.optJSONObject("vysledek") ?: JSONObject()
                        volaniClauda += vysledek.optInt("volani")
                        return ctiOdpoved(200 to vysledek.toString())
                    }
                    "ceka" -> uloha.poznamka(t("Počítač dopisuje jinou práci, storyboard je na řadě hned po ní."))
                    else -> uloha.poznamka(null)
                }
            }
            if (ted() - od > (if (pise == SbMistniPisatel.CLAUDE) STROP_CLAUDA_MS else STROP_MS)) {
                withContext(NonCancellable) { runCatching { doprava.volej("POST", "uloha/$id/zrus", "{}") } }
                throw SbMistniChyba(t("Počítači to trvá moc dlouho, krok jsem ukončila. Zkus to znovu."))
            }
            cekej(KROK_DOTAZU_MS)
        }
    }

    private suspend fun bezVypadku(akce: suspend () -> Pair<Int, String>): Pair<Int, String> = try {
        akce()
    } catch (e: IOException) {
        throw SbMistniChyba(t("Počítač neodpověděl (%s). Zkontroluj, že běží a je připojený.").format(e.javaClass.simpleName), e)
    }

    class Http(
        zaklad: String,
        private val kratky: OkHttpClient = HiggsClient.SDILENY_LAUNCHER,
        private val dlouhy: OkHttpClient = DLOUHY,
    ) : Doprava {
        private val zaklad = zaklad.trimEnd('/')

        override suspend fun volej(metoda: String, cesta: String, telo: String?, dlouhe: Boolean): Pair<Int, String> {
            val b = Request.Builder().url("$zaklad/storyboard-mistne/$cesta")
            if (metoda == "POST") b.post((telo ?: "{}").toRequestBody("application/json; charset=utf-8".toMediaType()))
            val call = (if (dlouhe) dlouhy else kratky).newCall(b.build())
            return suspendCancellableCoroutine { k ->
                k.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (k.isActive) k.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        val vysledek = runCatching { response.use { it.code to it.body?.string().orEmpty() } }
                        if (!k.isActive) return
                        vysledek.fold({ k.resume(it) }, { k.resumeWithException(if (it is IOException) it else IOException(it)) })
                    }
                })
            }
        }
    }

    companion object {

        const val KROK_DOTAZU_MS = 1500L

        const val STROP_MS = 12 * 60_000L

        const val STROP_CLAUDA_MS = 17 * 60_000L

        const val VYPADEK_MS = 3 * 60_000L

        val DLOUHY: OkHttpClient by lazy {
            HiggsClient.SDILENY_LAUNCHER.newBuilder().writeTimeout(60, TimeUnit.SECONDS).readTimeout(900, TimeUnit.SECONDS).build()
        }

        fun ctiStav(text: String): Stav? {
            val j = runCatching { JSONObject(text) }.getOrNull() ?: return null
            if (!j.has("k_dispozici")) return null
            val kDispozici = j.optBoolean("k_dispozici")
            val duvod = j.optString("duvod")
            val kresleni = j.optJSONObject("kresleni")

            if (kresleni == null) return Stav(
                kDispozici, duvod, j.optBoolean("model"), j.optBoolean("adapter"), j.optBoolean("lora"),
                kresleni = j.optBoolean("lora"), duvodKresleni = if (j.optBoolean("lora")) "" else duvod,
                claude = null, mistni = Pisatel(j.optBoolean("model"), if (j.optBoolean("model")) "" else duvod),
            )
            val pisatele = j.optJSONObject("pisatele")
            fun pisatel(kdo: String): Pisatel? = pisatele?.optJSONObject(kdo)?.let { p ->
                Pisatel(p.optBoolean("k_dispozici"), cz.promptlab.h3video.data.VetaServeru.z(p, "duvod").orEmpty())
            }
            return Stav(
                kDispozici, duvod, j.optBoolean("model"), j.optBoolean("adapter"), j.optBoolean("lora"),
                kresleni = kresleni.optBoolean("k_dispozici"),
                duvodKresleni = cz.promptlab.h3video.data.VetaServeru.z(kresleni, "duvod").orEmpty(),
                claude = pisatel("claude"), mistni = pisatel("mistni") ?: Pisatel(false, duvod),
            )
        }

        fun ctiOdpoved(odpoved: Pair<Int, String>): JSONObject = ctiOdpoved(odpoved.first, odpoved.second)

        fun ctiOdpoved(kod: Int, text: String): JSONObject {
            if (kod == 404) throw SbMistniChyba(t("Počítač místní storyboard neumí (starší spouštěč)."))
            if (kod == 413) throw SbMistniChyba(t("Zadání je moc dlouhé, počítač ho nepřijal. Zkrať ho prosím."))
            val j = runCatching { JSONObject(text) }.getOrNull()
            if (j == null || !j.optBoolean("ok")) {
                val duvod = cz.promptlab.h3video.data.VetaServeru.z(j, "chyba") ?: cz.promptlab.h3video.data.VetaServeru.z(j, "error") ?: "HTTP $kod"
                throw SbMistniChyba(
                    if (duvod.first().isUpperCase() && duvod.endsWith(".")) duvod else t("Počítač to nezvládl: %s").format(duvod),
                    nabidniMistni = j?.optString("nabidni") == "mistni",
                )
            }
            return j
        }
    }
}
