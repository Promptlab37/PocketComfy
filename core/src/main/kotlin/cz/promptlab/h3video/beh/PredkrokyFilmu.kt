package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.H3RefWriteBuilder
import cz.promptlab.h3video.comfy.ImagePromptBuilder
import cz.promptlab.h3video.comfy.nabidka
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.t
import org.json.JSONObject
import java.io.File

fun interface ClaudePisatel { suspend fun pis(telo: JSONObject): Pair<String?, String?> }

object PredkrokyFilmu {

    fun interface Nahrani { suspend fun nahraj(i: Int, f: File, jmeno: String): String }

    fun interface SpustText { suspend fun spust(wf: JSONObject, uzel: String, krok: Int?): String }

    suspend fun navrhZaberu(s: SbFilmScene, uzly: UzlyServeru, nahrani: Nahrani, spust: SpustText): SbFilmScene? {
        if (s.dej.isBlank()) throw ComfyException("bez deje", t("Napiš, o čem má film být."))
        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(s)
        val spec = uzly.objectInfo(ImagePromptBuilder.LOADER_CLASS) ?: throw ComfyException(
            "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich návrh záběrů nejede."),
        )
        val req = spec.getJSONObject("input").getJSONObject("required")
        val model = ImagePromptBuilder.vyberModel(req.nabidka("model")) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        val mmproj = ImagePromptBuilder.vyberMmproj(model, req.nabidka("mmproj"))
        val fotky = if (mmproj == "None") emptyList()
        else s.postavy.mapIndexed { i, p -> nahrani.nahraj(i, p.soubor, "sbfilm_postava${i + 1}.png") }
        val wf = ImagePromptBuilder.graf(
            zadani = cz.promptlab.h3video.data.SbFilmPlan.zadaniNavrhu(
                s.dej, s.cilSekund, fotky.size,

                jmenaFotek = s.postavy.mapNotNull { s.jmenoFotky(it.soubor) }.takeIf { it.size == fotky.size }.orEmpty(),
            ),
            model = model,
            seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL),
            system = cz.promptlab.h3video.data.SbFilmPlan.SYSTEM_NAVRH,

            maxTokens = 2400,
            teplota = 0.7,
            mmproj = mmproj,
            obrazky = fotky,
        )
        return poNavrhu(s, spust.spust(wf, ImagePromptBuilder.N_PREVIEW, 0), otisk)
    }

    fun poNavrhu(s: SbFilmScene, text: String, otisk: String = cz.promptlab.h3video.data.SbPodklady.cteni(s)): SbFilmScene? {
        val plan = cz.promptlab.h3video.data.SbFilmPlan.naplanujNavrh(text, s.cilSekund, s.dej)
        if (plan.panely.isEmpty()) return null
        val precteno = cz.promptlab.h3video.data.SbFilmPlan.precti(text)
        return cz.promptlab.h3video.data.SbPodklady.poCteni(s.copy(panely = plan.panely, delkyStoryboardu = emptyMap(),
            nazev = precteno.nazev.orEmpty(),
            casyZeStoryboardu = false, zadaniUseku = emptyList(), hlasy = plan.hlasy, vzhled = plan.vzhled,
            hudbaStyl = plan.hudbaStyl ?: s.hudbaStyl, nalezy = emptyList(),

            kontinuita = precteno.kontinuita.orEmpty()
                .takeUnless { k -> cz.promptlab.h3video.data.SbNavaznost.jedenZaber(k) }.orEmpty()), otisk)
    }

    suspend fun prepisSReferencemi(
        uzly: UzlyServeru,
        nahrani: Nahrani,
        spust: SpustText,
        fotky: List<File>,
        sekundy: Double,
        zadani: String,
        vychoziPomer: String,
        storyboard: Boolean = false,
        hlidka: String? = null,
        pomer: String? = null,
        hlidatDialogy: Boolean = true,
        krok: Int? = null,
        jenTvar: Set<Int> = emptySet(),
        doplnek: cz.promptlab.h3video.data.DoplnkovyPrepisovac.Volba? = null,
        roleOtazky: Map<Int, String> = emptyMap(),
    ): String {
        val spec = uzly.objectInfo(H3RefWriteBuilder.NODE_CLASS) ?: throw ComfyException(
            "universal writer chybi",
            t("Server neumí reference v přepisovači — aktualizuj balík " +
                "MiniMax-H3-Prompt-Rewriter-ComfyUI a restartuj ComfyUI."),
        )
        val req = spec.getJSONObject("input").getJSONObject("required")
        fun volby(klic: String): List<String> = req.nabidka(klic)
        val captioner = H3RefWriteBuilder.vyberOdblokovany(volby("caption_model"), H3RefWriteBuilder.CAPTIONER_ODVAZANY)
            ?: throw ComfyException("zadny captioner", t("Přepisovač nemá čím fotky přečíst — chybí vidoucí GGUF s projektorem."))

        val pisatel = cz.promptlab.h3video.data.DoplnkovyPrepisovac.pisatel(volby("writer_model"), doplnek)
        val writer = pisatel.writer ?: throw ComfyException("zadny writer", t("Přepisovač nemá čím psát — nahraj GGUF do models/LLM."))
        val rozliseni = volby("resolution").let { en ->
            en.firstOrNull { it == (pomer ?: vychoziPomer) } ?: en.firstOrNull { it == "16:9" } ?: en.firstOrNull() ?: "16:9"
        }
        val jmena = fotky.mapIndexed { i, f -> nahrani.nahraj(i, f, "rw_ref${i + 1}.png") }
        val wf = H3RefWriteBuilder.build(
            zadani = if (hlidatDialogy) cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zadani)
            else "${zadani.trimEnd().trimEnd('.')}. Do not add any on-screen text or captions unless explicitly requested.",
            obrazky = jmena,
            sekundy = sekundy.coerceIn(2.0, 60.0),
            pomer = rozliseni,
            captioner = captioner,
            writer = writer,
            seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL),
            storyboard = storyboard,
            hlidka = hlidka,
            jenTvar = jenTvar,
            roleOtazky = roleOtazky,
            systemPrompt = pisatel.systemPrompt,

            maxTokenu = if (hlidka != null) H3RefWriteBuilder.MAX_TOKENU_STORYBOARD else H3RefWriteBuilder.MAX_TOKENU,
        )
        return spust.spust(wf, H3RefWriteBuilder.N_PREVIEW, krok)
    }

    fun kontextPrepisu(s: SbFilmScene): String =
        "${s.pomer.kod}|${cz.promptlab.h3video.data.DoplnkovyPrepisovac.aktivni()?.hashCode() ?: 0}"

    fun stopyPromptu(s: SbFilmScene, existuje: (java.io.File) -> Boolean = { it.exists() }): List<cz.promptlab.h3video.data.SbDialogy.Stopa> {
        if (!s.dialogyHiggs) return emptyList()
        val dlg = cz.promptlab.h3video.data.SbDialogy
        dlg.bezHlasu(s, existuje).firstOrNull()?.let { throw ComfyException("dialogy hlas", t("Vyber hlas pro %s.").format(it)) }
        dlg.chybejici(s, existuje).firstOrNull()?.let { throw ComfyException("dialogy nahravka", t("Namluv repliku „%s“.").format(it.text.take(40))) }
        val st = dlg.planuj(s, s.useky, existuje = existuje)
        dlg.problemy(st, s.zamcenaStopa).firstOrNull()?.let { throw ComfyException("dialogy meze", it) }
        return st
    }

    fun prepoctiZadani(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }, claude: Boolean = false): SbFilmScene {
        if (!cz.promptlab.h3video.data.SbKrokyKarty.hlasyHotove(s, existuje)) return s.copy(zadaniUseku = emptyList(), otiskZadani = "")
        if (!cz.promptlab.h3video.data.SbPodklady.cteniPlati(s)) return s.copy(zadaniUseku = emptyList(), otiskZadani = "")
        val zadani = runCatching {
            cz.promptlab.h3video.data.SbPromptyTok.zPameti(s, stopyPromptu(s, existuje), s.pametPromptu, kontextPrepisu(s), claude)
        }.getOrNull()
        return cz.promptlab.h3video.data.SbPodklady.sPrompty(s, zadani.orEmpty())
    }

    data class PlanDialogu(

        val scena: SbFilmScene,
        val stopy: List<cz.promptlab.h3video.data.SbDialogy.Stopa>,

        val problemy: List<String>,
        val chybejici: List<cz.promptlab.h3video.data.SbDialogy.Replika>,
        val bezHlasu: List<String>,

        val strihy: List<String>,

        val plan: String,
    )

    fun planDialogu(s0: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): PlanDialogu {
        val dlg = cz.promptlab.h3video.data.SbDialogy
        val s = if (s0.dialogyHiggs) s0.copy(panely = dlg.upravPanely(s0, existuje)) else s0
        val stopy = if (s.dialogyHiggs) dlg.planuj(s, s.useky, existuje = existuje) else emptyList()
        return PlanDialogu(
            scena = s, stopy = stopy,
            problemy = if (s.dialogyHiggs) dlg.problemy(stopy, s.zamcenaStopa) else emptyList(),
            chybejici = if (s.dialogyHiggs) dlg.chybejici(s, existuje) else emptyList(),
            bezHlasu = if (s.dialogyHiggs) dlg.bezHlasu(s, existuje) else emptyList(),
            strihy = cz.promptlab.h3video.data.SbStrihyPodleReci.problemy(s, existuje),
            plan = cz.promptlab.h3video.data.SbPlanDialogu.zmraz(s, stopy, existuje),
        )
    }

    suspend fun napisPrompty(
        s: SbFilmScene, uzly: UzlyServeru, nahrani: Nahrani, spust: SpustText, krokOd: Int = 1,
        claude: Boolean = false, rezie: String = "",
        existuje: (File) -> Boolean = { it.exists() },
    ): cz.promptlab.h3video.data.SbPromptyTok.Vysledek {
        val stopy = stopyPromptu(s, existuje)
        val doplnek = cz.promptlab.h3video.data.DoplnkovyPrepisovac.aktivni()
        return cz.promptlab.h3video.data.SbPromptyTok.napis(s, { sekundy, zadani, hlidka, jenTvar, krok ->
            prepisSReferencemi(
                uzly, nahrani, spust, s.uploadImages, sekundy, zadani, vychoziPomer = s.pomer.kod,
                storyboard = s.seStoryboardem, hlidka = hlidka, hlidatDialogy = false, pomer = s.pomer.kod,
                krok = krok, jenTvar = jenTvar, doplnek = doplnek,

                roleOtazky = cz.promptlab.h3video.data.SbMistoDeje.roleOtazky(s),
            )
        }, stopy, krokOd, s.pametPromptu, kontextPrepisu(s), claude = claude, rezie = rezie)
    }

    suspend fun zkusClauda(wf: JSONObject, claude: ClaudePisatel, duvod: (String) -> Unit = {}): String? {
        val poz = cz.promptlab.h3video.data.ClaudePisar.zGrafu(wf) ?: return null
        val (text, chyba) = claude.pis(cz.promptlab.h3video.data.ClaudePisar.telo(poz))
        if (text == null || cz.promptlab.h3video.data.ClaudePisar.nepouzitelne(text)) {
            val proc = if (text != null) t("Claude to odmítl napsat") else chyba ?: t("Claude na počítači neodpověděl")
            duvod(t("Claude nepsal (%s) — psal místní model.").format(proc))
            return null
        }
        return text
    }

    data class Rezie(val text: String, val nalezy: List<String>, val chyba: String?)

    suspend fun rezie(
        s: SbFilmScene, stopy: List<cz.promptlab.h3video.data.SbDialogy.Stopa>, claude: ClaudePisatel,
        nahraj: suspend (Int, File) -> String?,
    ): Rezie {
        val (odpoved, chyba) = runCatching {
            val obrazky = s.uploadImages.mapIndexedNotNull { i, f -> nahraj(i, f) }
            val useky = cz.promptlab.h3video.data.SbPromptyTok.useky(s, stopy, kontextPrepisu(s), true)
            claude.pis(cz.promptlab.h3video.data.ClaudePisar.telo(cz.promptlab.h3video.data.ClaudePisar.Pozadavek(
                cz.promptlab.h3video.data.SbRezie.SYSTEM, cz.promptlab.h3video.data.SbRezie.zadani(s, useky), obrazky,
            )))
        }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; null to it.message }
        val plan = cz.promptlab.h3video.data.SbRezie.zOdpovedi(odpoved) ?: return Rezie(
            "", emptyList(),
            t("Claude film předem nezkontroloval (%s) — části píše bez společného plánu.").format(chyba ?: t("nepoužitelná odpověď")),
        )
        return Rezie(plan.text, plan.proUzivatele, null)
    }

    suspend fun hlavyNaListu(
        s: SbFilmScene, jmena: List<String>, claude: ClaudePisatel,
    ): List<cz.promptlab.h3video.data.SbTvareListu.Hlava> {
        val tl = cz.promptlab.h3video.data.SbTvareListu
        if (!tl.plati(s) || jmena.isEmpty()) return emptyList()
        val fotky = cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(s)

        val pary = fotky.mapIndexedNotNull { i, f -> val soubor = jmena.getOrNull(i + 1); val jm = f.jmeno?.trim()
            if (soubor != null && !jm.isNullOrEmpty()) soubor to jm else null }
        if (pary.isEmpty()) return emptyList()
        val (odpoved, _) = claude.pis(cz.promptlab.h3video.data.ClaudePisar.telo(
            cz.promptlab.h3video.data.ClaudePisar.Pozadavek(
                tl.SYSTEM_HLAVY,
                tl.zadaniHlav(pary.map { it.second }, cz.promptlab.h3video.data.SbKnihovnaFilm.vzhled(s), s.scenar),
                listOf(jmena[0]) + pary.map { it.first },
            ),
        ))
        return odpoved?.let { tl.zOdpovedi(it, pary.map { p -> p.second }) }.orEmpty()
    }

    fun klicHlav(s: SbFilmScene, jmena: List<String>): String? {
        if (jmena.isEmpty()) return null
        val pary = cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(s).mapIndexedNotNull { i, f ->
            val soubor = jmena.getOrNull(i + 1); val jm = f.jmeno?.trim()
            if (soubor != null && !jm.isNullOrEmpty()) "$soubor=$jm" else null
        }
        return (listOf(jmena[0]) + pary).joinToString("|")
    }

    fun sPrompty(s: SbFilmScene, v: cz.promptlab.h3video.data.SbPromptyTok.Vysledek): SbFilmScene =
        cz.promptlab.h3video.data.SbPodklady.sPrompty(
            s.copy(pametPromptu = v.pamet, hraniceUseku = cz.promptlab.h3video.data.SbPromptyTok.hranice(s), nalezy = s.nalezy + v.nalezy),
            v.zadani,
        )
}
