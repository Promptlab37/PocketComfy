package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.VetaServeru
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ModelyServeru {

    data class Soubor(
        val soubor: String, val slozka: String, val velikost: Long?, val licence: String?, val soukromy: Boolean,
        val stav: String, val stazeno: Long, val chyba: String?, val rychlost: Double?,

        val karty: Map<String, String>,
    )

    data class Karta(
        val id: String, val nazev: String, val vychozi: Boolean, val skryta: Boolean,
        val nutneCelkem: Int, val nutneHotovo: Int, val gbNutne: Double, val gbChybiNutne: Double, val gbChybiVse: Double,

        val licence: List<String>,
    ) {
        val hotova: Boolean get() = nutneHotovo >= nutneCelkem
    }

    data class Licence(val id: String, val nazev: String, val souhlas: Boolean, val odkaz: String, val mimoUzemi: List<String>)

    data class PolozkaFronty(val soubor: String, val stav: String, val stazeno: Long, val celkem: Long?, val chyba: String?)

    data class Prehled(
        val karty: List<Karta>, val modely: Map<String, Soubor>, val fronta: List<PolozkaFronty>,
        val souhlasy: Set<String>, val licence: Map<String, Licence>, val volno: Long?,
        val bezi: Boolean, val pozastaveno: Boolean,
    ) {
        fun karta(id: String): Karta? = karty.firstOrNull { it.id == id }

        fun souboryKarty(id: String): List<Soubor> = modely.values.filter { id in it.karty }
            .sortedWith(compareBy({ if (it.karty[id] == "nutny") 0 else 1 }, { it.soubor }))

        fun bezSouhlasu(id: String): List<String> = karta(id)?.licence.orEmpty().filter { it !in souhlasy }

        fun licenceKeSchvaleni(): Map<String, List<String>> {
            val kdo = linkedMapOf<String, MutableList<String>>()
            karty.forEach { k -> k.licence.filter { it !in souhlasy }.forEach { kdo.getOrPut(it) { mutableListOf() } += k.nazev } }
            return kdo
        }

        fun keStazeni(id: String, volitelne: Boolean = false): List<Soubor> = souboryKarty(id).filter {
            (it.karty[id] == "nutny" || volitelne) && it.stav in setOf("chybi", "chyba", "souhlas")
        }

        fun maloMista(id: String, volitelne: Boolean = false): Boolean {
            val k = karta(id) ?: return false
            val gb = if (volitelne) k.gbChybiVse else k.gbChybiNutne
            return volno != null && gb > 0 && gb * 1e9 > volno
        }

        val zije: Boolean get() = bezi || fronta.any { it.stav in AKTIVNI }
    }

    sealed interface Vysledek {
        data class Ok(val prehled: Prehled) : Vysledek

        data object StarsiServer : Vysledek

        data class Vypnuto(val hlaska: String) : Vysledek

        data class Nedostupny(val hlaska: String) : Vysledek
    }

    data class Zarazeno(val pridano: List<String>, val preskoceno: Map<String, String>)

    val AKTIVNI = setOf("ceka", "bezi", "pauza", "overuje")

    fun kartaProMode(mode: Mode): String = mode.name.lowercase()

    const val NAZEV = "Modely"
    const val POPIS_NASTAVENI = "Co chybí pro jednotlivé karty, stažení a licence"
    const val STARSI_SERVER = "Server na PC stahování modelů neumí — aktualizuj PocketComfy na počítači (nainstaluj znovu nejnovější verzi)."
    const val VYPNUTO = "Stahování modelů je na tomhle serveru vypnuté. Modely je potřeba nakopírovat do složky ComfyUI ručně."
    const val NEDOSTUPNY = "Počítač neodpověděl. Zkontroluj, že běží a že je appka připojená."
    const val NABIDKA_CHYBI = "Stáhnout chybějící modely"
    const val LICENCE_NADPIS = "Licence ke schválení"
    const val LICENCE_POPIS = "Bez souhlasu s licencí nejde stáhnout modely, které ji vyžadují."
    const val SOUHLASIM = "Souhlasím"
    const val TEXT_LICENCE = "Text licence"
    const val STAHNOUT = "Stáhnout"
    const val STAHNOUT_VSE = "Stáhnout vše pro kartu"
    const val VCETNE_VOLITELNYCH = "včetně volitelných"
    const val ZRUSIT = "Zrušit"
    const val POZASTAVIT = "Pozastavit"
    const val POKRACOVAT = "Pokračovat"
    const val VYCISTIT = "Vyčistit hotové"
    const val FRONTA = "Fronta"
    const val NIC_SE_NESTAHUJE = "Nic se nestahuje."
    const val CEKA_NA_SOUHLAS = "Čeká na souhlas s licencí %s"
    const val MALO_MISTA = "Nevejde se: chybí %s, na disku je volných %s."
    const val VOLNO = "Na disku volno %s"
    const val VSE_STAZENO = "Všechny nutné modely karty jsou stažené."
    const val DODAT_RUCNE = "dodat ručně do složky %s"
    const val VOLITELNY = "volitelný"
    const val NACITA = "Načítá se…"
    const val OBNOVIT = "Obnovit"
    const val ZAVRIT = "Zavřít"
    const val VSECHNY_KARTY = "Všechny karty"
    const val NEPLATI_V = "neplatí v: %s"

    fun stavSlovy(stav: String): String = when (stav) {
        "hotovo" -> "hotovo"
        "chybi" -> "chybí"
        "ceka" -> "ve frontě"
        "bezi" -> "stahuje se"
        "pauza" -> "pozastaveno"
        "overuje" -> "ověřuje se"
        "chyba" -> "chyba"
        "soukromy" -> "dodat ručně"
        "souhlas" -> "čeká na souhlas"
        else -> stav
    }

    fun gb(bajty: Long?): String = bajty?.let { String.format(java.util.Locale.ROOT, "%.1f GB", it / 1e9) } ?: "?"

    fun procenta(stazeno: Long, celkem: Long?): Int =
        if (celkem == null || celkem <= 0) 0 else (stazeno * 100 / celkem).toInt().coerceIn(0, 100)

    private val PRIPONY = Regex("""(?i)[\w.\-/\\]+\.(safetensors|gguf|sft|pt|pth|ckpt|onnx)\b""")

    fun chybejiciVChybe(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        val vysledek = linkedSetOf<String>()
        text.lines().forEach { radek ->
            val r = radek.lowercase()
            val oModelu = "not in list" in r || "not found" in r || "no such file" in r || "does not exist" in r ||
                "nenalezen" in r || "chybí" in r
            if (!oModelu) return@forEach

            PRIPONY.find(radek)?.value?.replace('\\', '/')?.substringAfterLast('/')?.let { vysledek += it }
        }
        return vysledek.toList()
    }

    private fun JSONObject.longOrNull(k: String): Long? = if (has(k) && !isNull(k)) optLong(k) else null
    private fun JSONObject.textOrNull(k: String): String? = if (has(k) && !isNull(k)) optString(k).ifBlank { null } else null
    private fun JSONArray?.texty(): List<String> = this?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()

    private fun soubor(o: JSONObject, k: String): Soubor {
        val karty = linkedMapOf<String, String>()
        o.optJSONObject("karty")?.let { kk -> kk.keys().forEach { karty[it] = kk.optString(it) } }
        return Soubor(
            soubor = o.optString("soubor", k), slozka = o.optString("slozka"), velikost = o.longOrNull("velikost"),
            licence = o.textOrNull("licence"), soukromy = o.optBoolean("soukromy"), stav = o.optString("stav", "chybi"),
            stazeno = o.optLong("stazeno"), chyba = VetaServeru.z(o, "chyba"),
            rychlost = if (o.has("rychlost") && !o.isNull("rychlost")) o.optDouble("rychlost") else null, karty = karty,
        )
    }

    data class Kontrola(val chybi: List<Soubor>, val neznam: List<String>)

    fun rozeberKontrolu(j: JSONObject): Kontrola = Kontrola(
        chybi = j.optJSONArray("chybi")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { soubor(it, it.optString("soubor")) }
        }.orEmpty(),
        neznam = j.optJSONArray("neznam").texty(),
    )

    fun rozeber(j: JSONObject): Prehled {
        val modely = linkedMapOf<String, Soubor>()
        j.optJSONObject("modely")?.let { m ->
            m.keys().forEach { k ->
                val o = m.optJSONObject(k) ?: return@forEach
                modely[k] = soubor(o, k)
            }
        }
        val karty = j.optJSONArray("karty")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                Karta(
                    id = o.optString("id"), nazev = o.optString("nazev", o.optString("id")), vychozi = o.optBoolean("vychozi"),
                    skryta = o.optBoolean("skryta"), nutneCelkem = o.optInt("nutne_celkem"), nutneHotovo = o.optInt("nutne_hotovo"),
                    gbNutne = o.optDouble("gb_nutne", 0.0), gbChybiNutne = o.optDouble("gb_chybi_nutne", 0.0),
                    gbChybiVse = o.optDouble("gb_chybi_vse", 0.0), licence = o.optJSONArray("licence").texty(),
                )
            }
        }.orEmpty()
        val fronta = j.optJSONArray("fronta")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                PolozkaFronty(o.optString("soubor"), o.optString("stav"), o.optLong("stazeno"), o.longOrNull("celkem"), VetaServeru.z(o, "chyba"))
            }
        }.orEmpty()
        val licence = linkedMapOf<String, Licence>()
        j.optJSONObject("licence")?.let { l ->
            l.keys().forEach { k ->
                val o = l.optJSONObject(k) ?: return@forEach
                licence[k] = Licence(k, o.optString("nazev", k), o.optBoolean("souhlas"), o.optString("odkaz"), o.optJSONArray("mimo_uzemi").texty())
            }
        }
        return Prehled(
            karty = karty, modely = modely, fronta = fronta, souhlasy = j.optJSONArray("souhlasy").texty().toSet(),
            licence = licence, volno = j.longOrNull("volno"), bezi = j.optBoolean("bezi"), pozastaveno = j.optBoolean("pozastaveno"),
        )
    }

    fun zarazeno(j: JSONObject): Zarazeno {
        val pres = linkedMapOf<String, String>()
        j.optJSONObject("preskoceno")?.let { p -> p.keys().forEach { pres[it] = p.optString(it) } }
        return Zarazeno(j.optJSONArray("pridano").texty(), pres)
    }
}

class ModelyKlient(base: String) {
    val base: String = base.trimEnd('/')

    data class Akce(val ok: Boolean, val chyba: String? = null, val zarazeno: ModelyServeru.Zarazeno? = null)

    private val http: OkHttpClient get() = SDILENY

    fun prehled(): ModelyServeru.Vysledek = try {
        http.newCall(Request.Builder().url("$base/modely").build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            when {
                r.code == 404 || r.code == 405 -> ModelyServeru.Vysledek.StarsiServer
                r.code == 503 -> ModelyServeru.Vysledek.Vypnuto(
                    VetaServeru.z(runCatching { JSONObject(text) }.getOrNull(), "chyba").orEmpty())
                !r.isSuccessful -> ModelyServeru.Vysledek.Nedostupny("HTTP ${r.code}")
                else -> {
                    val j = runCatching { JSONObject(text) }.getOrNull()

                    if (j == null || !j.has("karty")) ModelyServeru.Vysledek.StarsiServer
                    else ModelyServeru.Vysledek.Ok(ModelyServeru.rozeber(j))
                }
            }
        }
    } catch (e: Exception) {
        ModelyServeru.Vysledek.Nedostupny(e.javaClass.simpleName)
    }

    fun kontrola(graf: JSONObject): ModelyServeru.Kontrola? = try {
        http.newCall(
            Request.Builder().url("$base/modely/kontrola")
                .post(JSONObject().put("graf", graf).toString().toRequestBody("application/json".toMediaType())).build()
        ).execute().use { r ->
            val j = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
            if (!r.isSuccessful || j == null || !j.has("chybi")) null else ModelyServeru.rozeberKontrolu(j)
        }
    } catch (e: Exception) {
        null
    }

    fun stahnout(karty: List<String> = emptyList(), modely: List<String> = emptyList(), volitelne: Boolean = false): Akce =
        akce("stahnout", JSONObject().put("karty", JSONArray(karty)).put("modely", JSONArray(modely)).put("volitelne", volitelne))

    fun souhlas(licence: String): Akce = akce("souhlas", JSONObject().put("licence", licence))
    fun zrusit(soubor: String): Akce = akce("zrusit", JSONObject().put("soubor", soubor))
    fun pozastavit(): Akce = akce("pozastavit", JSONObject())
    fun pokracovat(): Akce = akce("pokracovat", JSONObject())
    fun vycistit(): Akce = akce("vycistit", JSONObject())

    private fun akce(nazev: String, telo: JSONObject): Akce = try {
        http.newCall(
            Request.Builder().url("$base/modely/$nazev")
                .post(telo.toString().toRequestBody("application/json".toMediaType())).build()
        ).execute().use { r ->
            val j = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
            when {
                r.code == 404 && j?.has("chyba") != true -> Akce(false, ModelyServeru.STARSI_SERVER)
                !r.isSuccessful -> Akce(false, VetaServeru.z(j, "chyba") ?: "HTTP ${r.code}")
                j?.has("chyba") == true -> Akce(false, VetaServeru.z(j, "chyba").orEmpty())
                else -> Akce(
                    j?.optBoolean("ok", true) ?: true,
                    zarazeno = if (nazev == "stahnout" && j != null) ModelyServeru.zarazeno(j) else null,
                )
            }
        }
    } catch (e: Exception) {
        Akce(false, ModelyServeru.NEDOSTUPNY)
    }

    companion object {
        private val SDILENY: OkHttpClient by lazy {
            OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
        }
    }
}
