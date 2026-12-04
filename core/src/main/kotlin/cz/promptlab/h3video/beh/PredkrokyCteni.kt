package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.H3RefWriteBuilder
import cz.promptlab.h3video.comfy.ImagePromptBuilder
import cz.promptlab.h3video.comfy.SbFilmBuilder
import cz.promptlab.h3video.comfy.SbReader
import cz.promptlab.h3video.comfy.nabidka
import cz.promptlab.h3video.data.ClaudePisar
import cz.promptlab.h3video.data.ClaudeScenar
import cz.promptlab.h3video.data.SbCteniTok
import cz.promptlab.h3video.data.SbFilmKontrola
import cz.promptlab.h3video.data.SbFilmPlan
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbNalez
import cz.promptlab.h3video.data.SbPanelyObrazu
import cz.promptlab.h3video.data.SbPodklady
import cz.promptlab.h3video.data.SbPokyn
import cz.promptlab.h3video.data.SbScenar
import cz.promptlab.h3video.data.SbScenarCteni
import cz.promptlab.h3video.data.SbScenarModel
import cz.promptlab.h3video.data.SbScenarPokryti
import cz.promptlab.h3video.data.SbZdroj
import cz.promptlab.h3video.data.otiskScenare
import cz.promptlab.h3video.data.t
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

object PredkrokyCteni {

    const val LIST = "sbfilm_storyboard.png"

    fun jmenoPodleObsahu(nazev: String, png: ByteArray): String {
        val otisk = java.security.MessageDigest.getInstance("SHA-1").digest(png)
            .joinToString("") { "%02x".format(it) }.take(12)
        val tecka = nazev.lastIndexOf('.')
        return if (tecka > 0) nazev.substring(0, tecka) + "_" + otisk + nazev.substring(tecka) else nazev + "_" + otisk
    }

    interface Server {

        fun objectInfo(trida: String): JSONObject?

        suspend fun nahraj(png: ByteArray, nazev: String): String

        suspend fun spust(
            wf: JSONObject, uzel: String, krok: Int,
            novyKrok: Boolean = true, konecKroku: Boolean = true, dotazu: Int = 1, extra: JSONObject? = null,
        ): String

        val claude: Boolean get() = false

        suspend fun zkusClauda(wf: JSONObject, krok: Int, novyKrok: Boolean, konecKroku: Boolean): String? = null

        suspend fun claudePis(telo: JSONObject): Pair<String?, String?> = null to t("Claude není zapnutý")
    }

    private fun nabidkaCteni(sp: Server): List<String> {
        val spec = sp.objectInfo(SbFilmBuilder.CTENI_CLASS) ?: throw ComfyException(
            "caption chybi",
            t("Server nemá uzel na čtení obrázku — aktualizuj balík " +
                "MiniMax-H3-Prompt-Rewriter-ComfyUI a restartuj ComfyUI."),
        )
        return spec.getJSONObject("input").getJSONObject("required").nabidka("model")
    }

    private fun ctecka(nabidka: List<String>): String = SbReader.vyber(nabidka) ?: throw ComfyException(
        "sbreader chybi",
        t("Server nemá čtecí model %s — nahraj ho s projektorem do %s a restartuj ComfyUI.")
            .format(SbReader.SOUBOR, SbReader.SLOZKA),
    )

    private fun seed() = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL)

    data class Storyboard(val v0: SbCteniTok.Vysledek, val v: SbCteniTok.Vysledek)

    suspend fun prectiStoryboard(
        obraz: SbCteniTok.Obraz,
        sp: Server,
        prubeh: SbCteniTok.Prubeh,
        pokyn: String? = null,
        zPameti: SbCteniTok.Vysledek? = null,
    ): Storyboard {
        val nabidka = nabidkaCteni(sp)
        val ctecka = ctecka(nabidka)

        val model = H3RefWriteBuilder.vyberOdblokovany(nabidka, H3RefWriteBuilder.CAPTIONER_ODVAZANY)
            ?: throw ComfyException(
                "zadny captioner",
                t("Přepisovač nemá čím obrázek přečíst — chybí vidoucí GGUF s projektorem."),
            )
        val tok = object : SbCteniTok.Model {
            override suspend fun nahraj(png: ByteArray, nazev: String) = sp.nahraj(png, jmenoPodleObsahu(nazev, png))
            override suspend fun ocr(jmeno: String, oblasti: List<SbPanelyObrazu.Obdelnik>, krok: Int): List<String>? =
                ocrZvetseni(jmeno, oblasti, krok, SbFilmBuilder.OCR_ZVETSENI)?.let { SbFilmBuilder.textyOcr(it) }

            override suspend fun ocrVetsi(jmeno: String, oblasti: List<SbPanelyObrazu.Obdelnik>, krok: Int): List<String>? =
                ocrZvetseni(jmeno, oblasti, krok, SbFilmBuilder.OCR_ZVETSENI_POTVRZENI)?.let { SbFilmBuilder.textyOcr(it) }
            private suspend fun ocrZvetseni(jmeno: String, oblasti: List<SbPanelyObrazu.Obdelnik>, krok: Int, zvetseni: Int): String? {

                if (sp.objectInfo(SbFilmBuilder.OCR_CLASS) == null) return null
                val wf = SbFilmBuilder.buildOcr(jmeno, SbFilmBuilder.oblastiJson(oblasti), zvetseni)
                return sp.spust(wf, SbFilmBuilder.N_OCR_VYSTUP, krok)
            }
            override suspend fun precti(jmeno: String, otazka: String, krok: Int) = prectiJedno(jmeno, otazka, krok)
            private suspend fun prectiJedno(jmeno: String, otazka: String, krok: Int, novyKrok: Boolean = true, konecKroku: Boolean = true) =
                sp.spust(
                    SbFilmBuilder.buildCteni(jmeno, model, seed(), otazka = otazka, ctecka = ctecka),
                    SbFilmBuilder.N_CTENI_VYSTUP, krok, novyKrok = novyKrok, konecKroku = konecKroku,
                )

            private val umiVic by lazy { sp.objectInfo(SbFilmBuilder.CTENI_VIC_CLASS) != null }

            override suspend fun prectiVic(dotazy: List<Pair<String, String>>, krok: Int): List<String> {
                if (dotazy.size == 1 || !umiVic || sp.claude) return dotazy.mapIndexed { i, (j, o) ->
                    prectiJedno(j, o, krok, novyKrok = i == 0, konecKroku = i == dotazy.lastIndex)
                }

                val casti = SbFilmBuilder.skupinyCteni(dotazy).map { ix -> ix.map { dotazy[it] } }
                return casti.flatMapIndexed { i, cast ->
                    val text = sp.spust(
                        SbFilmBuilder.buildCteniVic(cast, model, seed(), ctecka = ctecka),
                        SbFilmBuilder.N_CTENI_VIC_VYSTUP, krok,
                        novyKrok = i == 0, konecKroku = i == casti.lastIndex, dotazu = cast.size,
                    )

                    SbFilmBuilder.textyCteniVic(text, cast.size)
                        ?: cast.map { (j, o) -> prectiJedno(j, o, krok, novyKrok = false, konecKroku = false) }
                }
            }
        }
        val v0 = zPameti ?: SbCteniTok.precti(obraz, tok, prubeh)
        if (pokyn == null) return Storyboard(v0, v0)
        val zaklad = SbCteniTok.sestav(v0)
        val panely = zaklad.plan.panely
        val krok = prubeh.krokNavic()
        val png = obraz.original()
        val jmeno = sp.nahraj(png, jmenoPodleObsahu(LIST, png))

        val odpoved = try {
            tok.precti(jmeno, SbPokyn.otazka(pokyn, panely, zaklad.plan.hlasy.keys + zaklad.plan.vzhled.keys), krok)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        val u = odpoved?.let { SbPokyn.rozeber(it, pokyn, panely) }
        return Storyboard(v0, if (u == null) v0 else v0.copy(deje = v0.deje + u.deje, repliky = v0.repliky + u.repliky))
    }

    fun poCteniStoryboardu(s: SbFilmScene, v: SbCteniTok.Vysledek, otisk: String = SbPodklady.cteni(s)): SbFilmScene? {
        val sestaveno = SbCteniTok.sestav(v)
        val (cteni, plan, nalezy) = sestaveno
        if (plan.panely.isEmpty()) return null
        return SbPodklady.poCteni(s.copy(panely = plan.panely, delkyStoryboardu = emptyMap(), nazev = cteni.nazev.orEmpty(),
            casyZeStoryboardu = plan.zeStoryboardu, zadaniUseku = emptyList(), hlasy = plan.hlasy, vzhled = plan.vzhled,

            kontinuita = cteni.kontinuita.orEmpty(),
            hudbaStyl = plan.hudbaStyl ?: s.hudbaStyl,
            nalezy = nalezy, radku = cteni.radku ?: 0, sloupcu = cteni.sloupcu ?: 0,

            panelyObrazku = cteni.panely.size,

            strih = if (s.zdroj == SbZdroj.STORYBOARD) sestaveno.strih else s.strih), otisk)
    }

    data class ListClaudem(val celek: String?, val cteni: SbScenarCteni?, val duvod: String?)

    suspend fun prectiListClaudem(obrazek: ByteArray, pokyn: String?, sp: Server, poCelku: () -> Unit = {}): ListClaudem {
        val nabidka = nabidkaCteni(sp)
        val ctecka = SbReader.vyber(nabidka) ?: nabidka.firstOrNull().orEmpty()
        val jmeno = sp.nahraj(obrazek, jmenoPodleObsahu(LIST, obrazek))
        val celek = sp.zkusClauda(
            SbFilmBuilder.buildCteni(jmeno, ctecka, seed(), ctecka = ctecka),
            krok = 0, novyKrok = true, konecKroku = true,
        ) ?: return ListClaudem(null, null, null)
        poCelku()
        val (odpoved, chyba) = sp.claudePis(ClaudePisar.telo(
            ClaudePisar.Pozadavek(ClaudeScenar.SYSTEM_LIST, ClaudeScenar.zadaniListu(pokyn), listOf(jmeno)),
        ))
        val v = odpoved?.let { ClaudeScenar.zOdpovedi(it, "") }
        if (v?.cteni == null) return ListClaudem(null, null, v?.chyba ?: chyba ?: t("neodpověděl"))
        return ListClaudem(celek, v.cteni, null)
    }

    data class Scenar(
        val text: String,
        val rozbor: SbScenarCteni?,
        val modelem: SbScenarCteni?,
        val claude: SbScenarCteni?,
        val claudeZprava: String?,
    )

    suspend fun prectiScenar(scenar: String, obrazek: ByteArray, sp: Server, zPameti: SbScenarCteni? = null): Scenar {
        val rozbor = SbScenar.rozeber(scenar)
        val ctecka = ctecka(nabidkaCteni(sp))
        val jmeno = sp.nahraj(obrazek, jmenoPodleObsahu(LIST, obrazek))
        val prvni = sp.spust(

            SbFilmBuilder.buildCteni(jmeno, ctecka, seed(), ctecka = ctecka),
            SbFilmBuilder.N_CTENI_VYSTUP, krok = 0,

            extra = JSONObject().put("pocketcomfy_scenar", scenar),
        )
        var claudeCteni: SbScenarCteni? = null
        var claudeZprava: String? = null

        if (sp.claude) {
            val (odpoved, chyba) = sp.claudePis(ClaudePisar.telo(
                ClaudePisar.Pozadavek(ClaudeScenar.SYSTEM, ClaudeScenar.zadani(scenar), listOf(jmeno)),
            ))
            val v = odpoved?.let { ClaudeScenar.zOdpovedi(it, scenar) }
            claudeCteni = v?.cteni
            if (claudeCteni == null) claudeZprava =
                t("Claude scénář nepřečetl (%s) — četla ho appka.").format(v?.chyba ?: chyba ?: t("neodpověděl"))
        }

        val jednotky = SbScenarModel.jednotky(scenar)
        val modelem = if (claudeCteni != null) null else zPameti ?: runCatching {
            val llama = sp.objectInfo(ImagePromptBuilder.LOADER_CLASS) ?: return@runCatching null
            val jazykovy = ImagePromptBuilder.vyberModel(llama.getJSONObject("input").getJSONObject("required").nabidka("model"))
                ?: return@runCatching null
            val zadani = SbScenarModel.zadani(jednotky)

            val vystup = (jednotky.size * 24 + 200).coerceAtMost(8000)
            val kontext = ((zadani.length + SbScenarModel.SYSTEM.length) / 2 + vystup + 512)
                .let { ((it + 2047) / 2048) * 2048 }.coerceIn(8192, 32768)
            var cteni: SbScenarCteni? = null
            for (seed in listOf(1L, 2L)) {
                val odpoved = sp.spust(
                    ImagePromptBuilder.graf(
                        zadani = zadani, model = jazykovy, seed = seed, system = SbScenarModel.SYSTEM,
                        maxTokens = vystup, teplota = if (seed == 1L) 0.0 else 0.2, nCtx = kontext,
                    ),
                    ImagePromptBuilder.N_PREVIEW, krok = 1,
                )
                cteni = SbScenarModel.stitky(odpoved, jednotky)?.let { SbScenarModel.cteni(jednotky, it) }
                if (cteni != null) break
            }
            cteni
        }.getOrElse { e -> if (e is CancellationException) throw e else null }
        return Scenar(prvni, rozbor, modelem, claudeCteni, claudeZprava)
    }

    data class VyberScenare(val scenar: SbScenarCteni?, val rozdily: List<String>, val neshoda: Boolean)

    fun vyber(v: Scenar): VyberScenare {
        val scenar = v.claude ?: SbScenarModel.vyber(v.rozbor, v.modelem)
        val rozdily = if (v.rozbor != null && v.modelem != null && scenar === v.rozbor)
            SbScenarModel.rozdily(v.rozbor, v.modelem) else emptyList()
        return VyberScenare(scenar, rozdily, rozdily.isNotEmpty() && scenar === v.rozbor)
    }

    fun pouzijScenar(
        s: SbFilmScene, textScenare: String, scenar: SbScenarCteni, cteniObrazku: String,
        dalsiNalezy: List<SbNalez>, otisk: String = SbPodklady.cteni(s),
    ): SbFilmScene? {
        val obrazek = SbFilmPlan.precti(cteniObrazku)
        val plan = SbFilmPlan.naplanuj(SbScenar.cteni(scenar, obrazek))
        if (plan.panely.isEmpty()) return null
        val nepokryte = SbScenarPokryti.nepokryte(textScenare, scenar)
            .map { SbNalez(0, t("Nezařazeno ze scénáře: „%s“").format(it.take(90))) }
        return SbPodklady.poCteni(s.copy(
            panely = SbScenar.doplnPanely(plan.panely, scenar),
            delkyStoryboardu = emptyMap(),

            vzhled = plan.vzhled,

            vzhledListu = obrazek.vzhled,
            nazev = scenar.nazev.ifBlank { obrazek.nazev.orEmpty() },
            casyZeStoryboardu = plan.zeStoryboardu, zadaniUseku = emptyList(),
            hlasy = plan.hlasy, hudbaStyl = plan.hudbaStyl ?: s.hudbaStyl,
            kontinuita = scenar.kontinuita, strih = SbScenar.strih(scenar),
            scenarOdhadem = scenar.odhadem, panelyObrazku = obrazek.panely.size,
            radku = obrazek.radku ?: 0, sloupcu = obrazek.sloupcu ?: 0,
            oknaScenare = scenar.okna.size,
            scenarPlanu = otiskScenare(textScenare),

            nalezy = SbFilmKontrola.scenar(obrazek.panely.size, scenar.okna.size) + dalsiNalezy + nepokryte,
        ), otisk)
    }

    val NEROZDELENO: String get() = t("Scénář se nepodařilo rozdělit na okna. Očísluj je (OKNO 1, OKNO 2…).")
}
