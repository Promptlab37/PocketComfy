package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

class SbFilmStore(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)
    private fun dir(): File = File(ctx.filesDir, "sbfilm").apply { mkdirs() }
    fun soubor(jmeno: String) = File(dir(), jmeno)

    fun save(s: SbFilmScene) {
        sp.edit().putString(KEY, json(s).toString()).apply()
    }

    fun load(): SbFilmScene = nacti(sp.getString(KEY, "{}")!!)

    companion object {
        const val KEY = "sbFilmScene"

        fun nacti(text: String): SbFilmScene = runCatching {
            val j = org.json.JSONObject(text)
            SbPodklady.poNacteni(sbNormalizujZdroj(surove(j)), maOtisky = j.has("otiskCteni"))
        }.getOrDefault(SbFilmScene())

        fun nactiZadani(stav: org.json.JSONObject, cteniPlati: Boolean, zadaniPlati: Boolean): SbFilmScene = runCatching {
            var s = sbNormalizujZdroj(surove(stav)).copy(pametPromptu = emptyList(), otiskCteni = "", otiskZadani = "")
            if (cteniPlati && s.panely.isNotEmpty()) s = s.copy(otiskCteni = SbPodklady.cteni(s))
            if (cteniPlati && zadaniPlati && s.zadaniUseku.isNotEmpty()) s = s.copy(otiskZadani = SbPodklady.prompty(s))
            SbPodklady.poNacteni(s, maOtisky = true)
        }.getOrDefault(SbFilmScene())

        private fun surove(j: org.json.JSONObject): SbFilmScene {
            fun soubor(cesta: String) = cesta.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            val sb = soubor(j.optString("storyboard"))
            val postavy = (0 until (j.optJSONArray("postavy")?.length() ?: 0)).mapNotNull {
                soubor(j.getJSONArray("postavy").getString(it))?.let { f -> LongMmRef(f) }
            }
            val panely = (0 until (j.optJSONArray("panely")?.length() ?: 0)).map {
                val p = j.getJSONArray("panely").getJSONObject(it)
                SbPanel(p.optInt("cislo", it + 1), p.optString("popis"), p.optString("typ"),
                    p.optString("kamera"), p.optDouble("sekundy", 3.0), p.optString("repliky"),
                    podani = p.optString("podani"), zvuk = p.optString("zvuk"), obrazovka = p.optBoolean("obrazovka"),
                    oznaceni = p.optString("oznaceni"))
            }
            return SbFilmScene(
                storyboard = sb, postavy = postavy, dej = j.optString("dej"),
                refModFotek = (0 until (j.optJSONArray("refModFotek")?.length() ?: 0)).mapNotNull { i ->
                    val o = j.optJSONArray("refModFotek")?.optJSONObject(i) ?: return@mapNotNull null
                    val nazev = o.optString("nazev").takeIf { RefModPostava.platnyNazev(it) } ?: return@mapNotNull null
                    o.optString("fotka").takeIf { it.isNotBlank() }?.let { f ->
                        f to RefModPostava(nazev, o.optString("stitek").ifBlank { nazev.substringAfterLast('/') }, o.optString("vzhled"), o.optBoolean("jeVideo", true))
                    }
                }.toMap(),
                pomer = runCatching { LongMmPomer.valueOf(j.optString("pomer")) }.getOrDefault(LongMmPomer.NASIRKU),
                megapixely = nactiMegapixely(j),
                zdroj = runCatching { SbZdroj.valueOf(j.optString("zdroj")) }.getOrDefault(SbZdroj.STORYBOARD),

                cilSekund = j.optInt("delkaFilmu", SbFilmPlan.DELKA_AUTO)
                    .takeIf { it == SbFilmPlan.DELKA_AUTO || it in SbFilmScene.DELKY } ?: SbFilmPlan.DELKA_AUTO,

                model = runCatching { SbModel.valueOf(j.optString("model")) }.getOrDefault(SbModel.TURBO),
                krokyKvalita = j.optInt("krokyKvalita", SbFilmScene.KVALITA_KROKY)
                    .coerceIn(SbFilmScene.KVALITA_MIN_KROKU, SbFilmScene.KVALITA_MAX_KROKU),
                zadaniUseku = (0 until (j.optJSONArray("zadaniUseku")?.length() ?: 0))
                    .map { j.getJSONArray("zadaniUseku").getString(it) },
                nazev = j.optString("nazev"), casyZeStoryboardu = j.optBoolean("casyZeStoryboardu"),
                hlasy = j.optJSONObject("hlasy")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }
                    .orEmpty().filterValues { it.isNotBlank() },
                vzhled = j.optJSONObject("vzhled")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }
                    .orEmpty().filterValues { it.isNotBlank() },
                hudbaStyl = j.optString("hudbaStyl"),
                hudbaPodReci = j.optInt("hudbaPodReci", cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_VYCHOZI)
                    .coerceIn(cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MIN, cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MAX),
                panely = panely,

                vernostReferenci = j.optString("vernostReferenci", SbFilmScene.REF_MAX)
                    .takeIf { it in SbFilmScene.REF_VOLBY } ?: SbFilmScene.REF_MAX,
                realismus = j.optBoolean("realismus"),
                realismusSila = j.optDouble("realismusSila", SbFilmScene.REALISMUS_VYCHOZI.toDouble()).toFloat()
                    .coerceIn(SbFilmScene.REALISMUS_MIN, SbFilmScene.REALISMUS_MAX),

                detaily = j.optBoolean("detaily"),
                detailySila = j.optDouble("detailySila", cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI.toDouble()).toFloat()
                    .takeIf { it.isFinite() }?.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX)
                    ?: cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI,
                lory = SbLory.dekoduj(j.optJSONArray("lory")),

                herectvi = SbHerectvi.AUTO,
                scenar = j.optString("scenar"),
                kontinuita = j.optString("kontinuita"),
                scenarOdhadem = j.optBoolean("scenarOdhadem"),
                oknaScenare = j.optInt("oknaScenare"),
                scenarPlanu = j.optInt("scenarPlanu"),
                radku = j.optInt("radku"),
                sloupcu = j.optInt("sloupcu"),
                nalezy = (0 until (j.optJSONArray("nalezy")?.length() ?: 0)).map {
                    val n = j.getJSONArray("nalezy").getJSONObject(it)
                    SbNalez(n.optInt("cislo"), n.optString("text"))
                },
                jmenaFotek = j.optJSONObject("jmenaFotek")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }
                    .orEmpty().filterValues { it.isNotBlank() },
                jenTvar = j.optJSONArray("jenTvar")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() }.orEmpty(),
                dialogyHiggs = j.optBoolean("dialogyHiggs"),
                zamcenaStopa = j.optBoolean("zamcenaStopa"),
                drziHlas = j.optBoolean("drziHlas", false),
                singularityVystup = runCatching { SingularityVystup.valueOf(j.getString("singularityVystup")) }
                    .getOrElse { if (j.optBoolean("singularityHd", true)) SingularityVystup.HD else SingularityVystup.SD540 },
                hlasyMluvcich = j.optJSONObject("hlasyMluvcich")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }.orEmpty(),
                hlasovyModel = HlasovyModel.z(j.optString("hlasovyModel")).klic,
                modelReplik = j.optJSONObject("modelReplik")?.let { h -> h.keys().asSequence().associateWith { HlasovyModel.z(h.optString(it)).klic } }.orEmpty(),
                nahravky = j.optJSONObject("nahravky")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }.orEmpty(),
                delkyStoryboardu = j.optJSONObject("delkyStoryboardu")?.let { h ->
                    h.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to h.optDouble(k) } }.toMap()
                }.orEmpty(),
                pametPromptu = SbPametPromptu.zJson(j.optJSONArray("pametPromptu")),
                hraniceUseku = j.optJSONArray("hraniceUseku")?.let { a ->
                    (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { g -> (0 until g.length()).map { g.optInt(it) } } }
                }.orEmpty(),
                panelyObrazku = j.optInt("panelyObrazku"),
                strih = (0 until (j.optJSONArray("strih")?.length() ?: 0)).mapNotNull {
                    val r = j.getJSONArray("strih").getJSONObject(it)
                    val druh = runCatching { SbTextStrihu.Druh.valueOf(r.optString("druh")) }.getOrNull() ?: return@mapNotNull null
                    SbTextStrihu(r.optInt("cislo"), r.optString("text"), druh)
                },
                otiskCteni = j.optString("otiskCteni"),
                otiskZadani = j.optString("otiskZadani"),
                puvodniVzhled = j.optJSONObject("puvodniVzhled")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } },
                postavyKnihovny = SbKnihovnaFilm.seznamZJson(j.optJSONArray("postavyKnihovny")),
                vzhledListu = j.optJSONObject("vzhledListu")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }
                    .orEmpty().filterValues { it.isNotBlank() },
                knihovnaOdmitnute = j.optJSONArray("knihovnaOdmitnute")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() }.orEmpty(),
                hlasKnihovnyOdmitnut = j.optJSONArray("hlasKnihovnyOdmitnut")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet() }.orEmpty(),

                prostrediDeje = soubor(j.optString("prostrediDeje"))?.let { LongMmRef(it) },
                rekvizityDeje = (0 until (j.optJSONArray("rekvizityDeje")?.length() ?: 0)).mapNotNull {
                    soubor(j.getJSONArray("rekvizityDeje").optString(it))?.let { f -> LongMmRef(f) }
                }.take(SbMistoDeje.MAX_REKVIZIT),
                popisyDeje = j.optJSONObject("popisyDeje")?.let { h -> h.keys().asSequence().associateWith { h.optString(it) } }
                    .orEmpty().filterValues { it.isNotBlank() },
                dejMista = j.optString("dejMista"),

            )
        }

        fun json(s: SbFilmScene): org.json.JSONObject {
            val j = org.json.JSONObject()
                .put("storyboard", s.storyboard?.absolutePath ?: "")
                .put("postavy", org.json.JSONArray().also { a -> s.postavy.forEach { a.put(it.soubor.absolutePath) } })
                .put("refModFotek", org.json.JSONArray().also { a -> s.refModFotek.forEach { (f, r) ->
                    a.put(org.json.JSONObject().put("fotka", f).put("nazev", r.nazev).put("stitek", r.stitek).put("vzhled", r.vzhled).put("jeVideo", r.jeVideo))
                } })
                .put("dej", s.dej)
                .put("pomer", s.pomer.name)
                .put("megapixely", s.megapixely.toDouble())
                .put("zdroj", s.zdroj.name)
                .put("delkaFilmu", s.cilSekund)
                .put("model", s.model.name)
                .put("krokyKvalita", s.krokyKvalita)
                .put("zadaniUseku", org.json.JSONArray().also { a -> s.zadaniUseku.forEach { a.put(it) } })
                .put("nazev", s.nazev)
                .put("casyZeStoryboardu", s.casyZeStoryboardu)
                .put("hlasy", org.json.JSONObject().also { j -> s.hlasy.forEach { (k, v) -> j.put(k, v) } })
                .put("vzhled", org.json.JSONObject().also { j -> s.vzhled.forEach { (k, v) -> j.put(k, v) } })
                .put("hudbaStyl", s.hudbaStyl)
                .put("hudbaPodReci", s.hudbaPodReci)
                .put("vernostReferenci", s.vernostReferenci)
                .put("realismus", s.realismus)
                .put("realismusSila", s.realismusSila.toDouble())
                .put("detaily", s.detaily)
                .put("detailySila", s.detailySila.toDouble())
                .put("lory", SbLory.zakoduj(s.lory))
                .put("herectvi", s.herectvi.kod)
                .put("scenar", s.scenar)
                .put("kontinuita", s.kontinuita)
                .put("scenarOdhadem", s.scenarOdhadem)
                .put("panelyObrazku", s.panelyObrazku)
                .put("oknaScenare", s.oknaScenare)
                .put("scenarPlanu", s.scenarPlanu)
                .put("radku", s.radku)
                .put("sloupcu", s.sloupcu)
                .put("nalezy", org.json.JSONArray().also { a -> s.nalezy.forEach { a.put(org.json.JSONObject().put("cislo", it.cislo).put("text", it.text)) } })
                .put("jmenaFotek", org.json.JSONObject().also { j -> s.jmenaFotek.forEach { (k, v) -> j.put(k, v) } })
                .put("jenTvar", org.json.JSONArray().also { a -> s.jenTvar.forEach { a.put(it) } })
                .put("prostrediDeje", s.prostrediDeje?.soubor?.absolutePath ?: "")
                .put("rekvizityDeje", org.json.JSONArray().also { a -> s.rekvizityDeje.forEach { a.put(it.soubor.absolutePath) } })
                .put("popisyDeje", org.json.JSONObject().also { j -> s.popisyDeje.forEach { (k, v) -> j.put(k, v) } })
                .put("dejMista", s.dejMista)
                .put("dialogyHiggs", s.dialogyHiggs)
                .put("zamcenaStopa", s.zamcenaStopa)
                .put("drziHlas", s.drziHlas)
                .put("singularityVystup", s.singularityVystup.name)
                .put("hlasyMluvcich", org.json.JSONObject().also { j -> s.hlasyMluvcich.forEach { (k, v) -> j.put(k, v) } })
                .put("hlasovyModel", s.hlasovyModel)
                .put("modelReplik", org.json.JSONObject().also { j -> s.modelReplik.forEach { (k, v) -> j.put(k, v) } })
                .put("nahravky", org.json.JSONObject().also { j -> s.nahravky.forEach { (k, v) -> j.put(k, v) } })
                .put("delkyStoryboardu", org.json.JSONObject().also { j -> s.delkyStoryboardu.forEach { (k, v) -> j.put(k.toString(), v) } })
                .put("pametPromptu", SbPametPromptu.doJson(s.pametPromptu))
                .put("hraniceUseku", org.json.JSONArray().also { a -> s.hraniceUseku.forEach { g -> a.put(org.json.JSONArray(g)) } })
                .put("otiskCteni", s.otiskCteni)
                .put("otiskZadani", s.otiskZadani)
                .apply { s.puvodniVzhled?.let { m -> put("puvodniVzhled", org.json.JSONObject().also { j -> m.forEach { (k, v) -> j.put(k, v) } }) } }

                .apply { if (s.postavyKnihovny.isNotEmpty()) put("postavyKnihovny", SbKnihovnaFilm.seznamDoJson(s.postavyKnihovny)) }
                .apply { if (s.knihovnaOdmitnute.isNotEmpty()) put("knihovnaOdmitnute", org.json.JSONArray(s.knihovnaOdmitnute.toList())) }
                .apply { if (s.hlasKnihovnyOdmitnut.isNotEmpty()) put("hlasKnihovnyOdmitnut", org.json.JSONArray(s.hlasKnihovnyOdmitnut.toList())) }
                .apply { if (s.vzhledListu.isNotEmpty()) put("vzhledListu", org.json.JSONObject().also { j -> s.vzhledListu.forEach { (k, v) -> j.put(k, v) } }) }
                .put("strih", org.json.JSONArray().also { a ->
                    s.strih.forEach { a.put(org.json.JSONObject().put("cislo", it.cislo).put("text", it.text).put("druh", it.druh.name)) }
                })
                .put("panely", org.json.JSONArray().also { a ->
                    s.panely.forEach {
                        a.put(org.json.JSONObject().put("cislo", it.cislo).put("popis", it.popis)
                            .put("typ", it.typ).put("kamera", it.kamera).put("sekundy", it.sekundy)
                            .put("repliky", it.repliky).put("podani", it.podani).put("zvuk", it.zvuk)
                            .put("obrazovka", it.obrazovka)

                            .apply { if (it.oznaceni.isNotBlank()) put("oznaceni", it.oznaceni) })
                    }
                })
            return j
        }
    }
}
