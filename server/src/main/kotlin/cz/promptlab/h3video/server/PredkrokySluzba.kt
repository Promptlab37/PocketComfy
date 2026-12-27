package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.BehKarty
import cz.promptlab.h3video.beh.FazeBehu
import cz.promptlab.h3video.beh.HlaseniBehu
import cz.promptlab.h3video.beh.JsonKodek
import cz.promptlab.h3video.beh.KartyBehu
import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.Obrazy
import cz.promptlab.h3video.beh.Pixely
import cz.promptlab.h3video.beh.PredkrokyHlasu
import cz.promptlab.h3video.beh.PredkrokyObrazu
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.higgs.HiggsClient
import cz.promptlab.h3video.higgs.HiggsLauncher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

object AwtObrazy : Obrazy {
    override fun nacti(bajty: ByteArray): Pixely? {
        val img = runCatching { ImageIO.read(ByteArrayInputStream(bajty)) }.getOrNull() ?: return null
        val px = img.getRGB(0, 0, img.width, img.height, null, 0, img.width)
        return Pixely(img.width, img.height, px)
    }

    override fun png(p: Pixely): ByteArray {
        val img = BufferedImage(p.w, p.h, BufferedImage.TYPE_INT_ARGB)
        img.setRGB(0, 0, p.w, p.h, p.px, 0, p.w)
        return ByteArrayOutputStream().use { o -> ImageIO.write(img, "png", o); o.toByteArray() }
    }

    override fun zmen(p: Pixely, w: Int, h: Int): Pixely {
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val sy = (y.toLong() * p.h / h).toInt().coerceIn(0, p.h - 1)
            for (x in 0 until w) {
                val sx = (x.toLong() * p.w / w).toInt().coerceIn(0, p.w - 1)
                px[y * w + x] = p.px[sy * p.w + sx]
            }
        }
        return Pixely(w, h, px)
    }

    override fun zmenHladce(p: Pixely, w: Int, h: Int): Pixely {
        val src = BufferedImage(p.w, p.h, BufferedImage.TYPE_INT_ARGB).also { it.setRGB(0, 0, p.w, p.h, p.px, 0, p.w) }
        val dst = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = dst.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(src, 0, 0, w, h, null)
        g.dispose()
        return Pixely(w, h, dst.getRGB(0, 0, w, h, null, 0, w))
    }
}

class PredkrokySluzba(
    private val komfy: KomfyMost?,

    private val higgsUrl: String = HIGGS,

    private val claude: cz.promptlab.h3video.beh.ClaudePisatel? = if (ClaudeVolba.vychozi) ClaudeVolba.pisatel(higgsUrl) else null,

    private val data: File? = null,

    private val storyboardPocitac: (cz.promptlab.h3video.sbmistne.SbMistniPisatel) -> cz.promptlab.h3video.sbmistne.SbMistniPocitac =
        StoryboardPc.pocitac(higgsUrl),
) {

    private val pamet = PametCteni(data?.let { File(it, "pamet_cteni.json") })
    private val pametListu get() = pamet.listy
    private val pametScenaru get() = pamet.scenare

    class Uloha(val id: String, val druh: String, val vytvoreno: Long) {
        @Volatile var stav: FazeBehu = FazeBehu.CEKA
        @Volatile var postup: Float = 0f
        @Volatile var poznamka: String? = null
        @Volatile var vysledek: JSONObject? = null
        @Volatile var chyba: String? = null
        @Volatile var job: Job? = null

        @Volatile var claudeZprava: String? = null

        @Volatile var nabidni: String? = null

        @Volatile var volaniClauda = 0

        fun json(): JSONObject = JSONObject()
            .put("id", id).put("druh", druh).put("vytvoreno", vytvoreno)
            .put("stav", stav.name).put("postup", postup.toDouble())
            .put("poznamka", poznamka ?: JSONObject.NULL)
            .put("claudeZprava", claudeZprava ?: JSONObject.NULL)
            .put("chyba", chyba ?: JSONObject.NULL)

            .put("poznamka_en", cz.promptlab.h3video.data.Jazyk.anglickaVerze(poznamka) ?: JSONObject.NULL)
            .put("claudeZprava_en", cz.promptlab.h3video.data.Jazyk.anglickaVerze(claudeZprava) ?: JSONObject.NULL)
            .put("chyba_en", cz.promptlab.h3video.data.Jazyk.anglickaVerze(chyba) ?: JSONObject.NULL)
            .put("vysledek", vysledek ?: JSONObject.NULL)
            .also { j -> nabidni?.let { j.put("nabidni", it) }; if (volaniClauda > 0) j.put("volaniClauda", volaniClauda) }
    }

    private val ulohy = ConcurrentHashMap<String, Uloha>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun popis(): JSONObject = JSONObject().put("predkroky", JSONArray(listOf(
        JSONObject().put("nazev", "odstraneni").put("popis", "Domalovat → Odstranit předmět: fotka + maska štětce → fotka s rámečkem a maska rámečku")
            .put("vstup", JSONObject().put("fotka", "jméno v input ComfyUI").put("maska", "jméno v input ComfyUI")),
        JSONObject().put("nazev", "bubliny").put("popis", "Film ze storyboardu: list bez bublin s replikou (OCR na serveru)")
            .put("vstup", JSONObject().put("list", "jméno").put("repliky", "[text…]")),
        JSONObject().put("nazev", "nahravky").put("popis", "Nahrávky replik filmu: stejná hlasitost, telefonní pásmo")
            .put("vstup", JSONObject().put("nahravky", "[{jmeno, telefon}]")),
        JSONObject().put("nazev", "repliky").put("popis", "Repliky filmu podle jádra (synchronně): panel, mluvčí, text, podání, model, platná nahrávka")
            .put("vstup", JSONObject().put("sbFilmScene", "{SbFilmScene}")),
        JSONObject().put("nazev", "previs").put("popis", "Režie scény (synchronně): jiná sada a šablona záběru → upravená scéna")
            .put("vstup", JSONObject().put("previsScene", "{PrevisScene}").put("sada", "OBYVAK…").put("sablona", "KE_KAMERE…")),
        JSONObject().put("nazev", "namluvit").put("popis", "Replika přes Higgs nebo Drama 3 → WAV v input ComfyUI; se sbFilmScene, panel, index → scéna s nahrávkou jako appka")
            .put("vstup", JSONObject().put("text", "…").put("model", "higgs|drama").put("hlas", "id hlasu z knihovny")
                .put("vzorek", "jméno vzorku v input (jen Higgs)").put("podani", "").put("pokus", 0).put("smer", "(Drama)")),
        JSONObject().put("nazev", "navrh-zaberu").put("popis", "Film ze storyboardu → Vytvořit z děje: návrh záběrů z textu děje")
            .put("vstup", JSONObject().put("sbFilmScene", "{SbFilmScene s vyplněným dej, fotky jako jména v input}")),
        JSONObject().put("nazev", "napsat-prompty").put("popis", "Film: zadání všech úseků přepisovačem (místní model)")
            .put("vstup", JSONObject().put("sbFilmScene", "{SbFilmScene}").put("krokOd", 1)),
        JSONObject().put("nazev", "plan").put("popis", "Film ze storyboardu / Obrázkový scénář: plán úseků a kontroly dialogů podle nahrávek (bez modelu)")
            .put("vstup", JSONObject().put("sbFilmScene", "{SbFilmScene, nahrávky replik = jména v input}").put("sbNahravky", "{soubor: jméno v input} (nepovinné)")),
        JSONObject().put("nazev", "cteni").put("popis", "Film ze storyboardu / Obrázkový scénář → Přečíst: list (a scénář) → panely ke kontrole; s Claudem na PC čte Claude")
            .put("vstup", JSONObject().put("sbFilmScene", "{SbFilmScene se storyboard = jméno listu v input}").put("claude", true)),
        JSONObject().put("nazev", "vylepsit").put("popis", "✨ Vylepšit zadání (h3, reference, navazani, prodlouzeni, preklad, obrazek) — výsledek {text}")
            .put("vstup", JSONObject().put("druh", "h3").put("zadani", "…").put("pomer", "16:9").put("sekundy", 5)),
        JSONObject().put("nazev", "storyboard").put("popis", "Storyboard na počítači celý naráz: příběh → plán (píše Claude nebo místní model) → celý list kreslí počítač")
            .put("vstup", JSONObject().put("zadani", "příběh").put("policek", "4|6|9").put("format", "9:16|16:9|1:1").put("pise", "claude|mistni")
                .put("postavy", "[{jmeno, fotka: jméno v input (nepovinné)}]").put("seed", "(nepovinné)")),
        JSONObject().put("nazev", "storyboard-plan").put("popis", "Storyboard na počítači: jen plán políček → {plan, napsal}")
            .put("vstup", JSONObject().put("zadani", "příběh").put("policek", "4|6|9").put("format", "9:16|16:9|1:1").put("jmena", "[jméno…]").put("pise", "claude|mistni")),
        JSONObject().put("nazev", "storyboard-prepis").put("popis", "Storyboard na počítači: přepsané řádky plánu → {plan, napsal, cizi}")
            .put("vstup", JSONObject().put("zadani", "příběh").put("plan", "{…}").put("radky", "[všechny řádky po úpravě]").put("format", "…").put("pise", "claude|mistni")),
        JSONObject().put("nazev", "storyboard-list").put("popis", "Storyboard na počítači: plán → celý list → {soubory, list, jmeno, reference, seed, napsal}")
            .put("vstup", JSONObject().put("plan", "{…}").put("format", "…").put("fotky", "{jméno: jméno v input}").put("reference", "{…}").put("seed", "…").put("sila", 1.0)),
        JSONObject().put("nazev", "storyboard-oprava").put("popis", "Storyboard na počítači: oprava jednoho políčka hotového listu větou → {soubory, list, jmeno, pred, po, prelozil}")
            .put("vstup", JSONObject().put("list", "jméno v input").put("policek", "4|6|9").put("policko", 1).put("veta", "co změnit").put("pise", "claude|mistni")),
        JSONObject().put("nazev", "hlasy").put("popis", "Knihovna hlasů Higgs (synchronně, GET)"),
        JSONObject().put("nazev", "nahled").put("popis", "Graf karty bez spuštění, s předkroky jazykového modelu (vylepšené zadání, návrh záběrů)")
            .put("vstup", JSONObject().put("karta", "…").put("zadani", "{ZadaniBehu}").put("vstupy", "{NahraneSoubory}")),
    )))

    fun uloha(id: String): Uloha? = ulohy[id]

    fun zrus(id: String): Uloha? {
        val u = ulohy[id] ?: return null
        if (u.stav !in KONCOVE) { u.job?.cancel(); u.stav = FazeBehu.ZRUSENO }
        return u
    }

    fun spust(nazev: String, telo: JSONObject): Uloha {
        val prace: suspend (Uloha) -> JSONObject = when (nazev) {
            "odstraneni" -> { u -> odstraneni(u, telo) }
            "bubliny" -> { u -> bubliny(u, telo) }
            "nahravky" -> { u -> nahravky(u, telo) }

            "namluvit" -> if (telo.has("sbFilmScene")) film(telo) { u, scena, bk -> namluvitFilm(u, telo, scena, bk) }
                else { u -> namluvit(u, telo) }
            "nahled" -> nahled(telo)
            "navrh-zaberu" -> film(telo) { u, scena, bk ->
                val nova = cz.promptlab.h3video.beh.PredkrokyFilmu.navrhZaberu(scena, cz.promptlab.h3video.beh.KomfyUzly(bk.klient),
                    nahraniZeVstupu(), spustText(u, bk, claudeZTela(telo)))
                    ?: throw ComfyException("navrh prazdny", "Záběry se nepodařilo navrhnout. Zkus to znovu.")
                JSONObject().put("sbFilmScene", JsonKodek.naJson(nova))
            }
            "napsat-prompty" -> film(telo) { u, scena, bk ->
                val cl = claudeZTela(telo)
                val uzly = cz.promptlab.h3video.beh.KomfyUzly(bk.klient)
                val existuje = existenceNahravek(telo, bk)

                val stopy = cz.promptlab.h3video.beh.PredkrokyFilmu.stopyPromptu(scena, existuje)
                val ctx = cz.promptlab.h3video.beh.PredkrokyFilmu.kontextPrepisu(scena)
                val rezie = if (cl != null && cz.promptlab.h3video.data.SbPromptyTok.kNapsani(scena, stopy, scena.pametPromptu, ctx, true).isNotEmpty()) {
                    u.poznamka = "Claude prochází celý film"
                    val r = cz.promptlab.h3video.beh.PredkrokyFilmu.rezie(scena, stopy, cl) { _, f -> Spolecne.fotka(f.path.replace(File.separatorChar, '/')) }
                    r.chyba?.let { u.claudeZprava = it }
                    r
                } else null
                val v = cz.promptlab.h3video.beh.PredkrokyFilmu.napisPrompty(scena, uzly,
                    nahraniZeVstupu(), spustText(u, bk, cl), krokOd = telo.optInt("krokOd", 1),
                    claude = cl != null, rezie = rezie?.text.orEmpty(), existuje = existuje)
                val nalezyRezie = rezie?.nalezy.orEmpty().map { cz.promptlab.h3video.data.SbNalez(0, it) }
                val vv = v.copy(nalezy = nalezyRezie + v.nalezy)
                JSONObject().put("sbFilmScene", JsonKodek.naJson(cz.promptlab.h3video.beh.PredkrokyFilmu.sPrompty(scena, vv)))
                    .put("zadaniUseku", JSONArray(vv.zadani)).put("zPameti", vv.zPameti)
                    .put("nalezy", JSONArray(vv.nalezy.map { JsonKodek.naJson(it) }))
            }
            "cteni" -> film(telo) { u, scena, bk -> cteni(u, scena, bk, claudeZTela(telo)) }

            "plan" -> film(telo) { u, scena, bk ->
                u.poznamka = "Počítám plán úseků"
                val p = cz.promptlab.h3video.beh.PredkrokyFilmu.planDialogu(scena, existenceNahravek(telo, bk))
                JSONObject().put("sbFilmScene", JsonKodek.naJson(p.scena))
                    .put("useky", JSONArray(p.scena.useky.map { JsonKodek.naJson(it) }))
                    .put("stopy", JSONArray(p.stopy.map { JsonKodek.naJson(it) }))
                    .put("problemy", JSONArray(p.problemy))
                    .put("chybejici", JSONArray(p.chybejici.map { JsonKodek.naJson(it) }))
                    .put("bezHlasu", JSONArray(p.bezHlasu))
                    .put("strihy", JSONArray(p.strihy))
                    .put("plan", runCatching { JSONObject(p.plan) }.getOrElse { p.plan })
                    .put("lzePsat", p.problemy.isEmpty() && p.chybejici.isEmpty() && p.bezHlasu.isEmpty())
            }
            "vylepsit" -> vylepsit(telo)
            "hlas-vzorek" -> hlasVzorek(telo)
            "video-info" -> videoInfo(telo)

            "obsadit-hlasy" -> film(telo) { u, scena, _ ->
                u.poznamka = "Načítám knihovnu hlasů"
                val hlasy = withContext(Dispatchers.IO) { knihovnaHlasu() }
                val nova = cz.promptlab.h3video.data.SbDialogy.sObsazenim(scena, hlasy, emptyMap())
                JSONObject().put("sbFilmScene", JsonKodek.naJson(nova))
                    .put("stitky", JSONObject(cz.promptlab.h3video.data.SbDialogy.stitkyObsazeni(nova).mapValues { JSONArray(it.value) }))
            }
            in StoryboardPc.NAZVY -> storyboard(nazev, telo)
            else -> throw ChybaZadani("Neznámý předkrok „$nazev“ (umím ${NAZVY.joinToString()}).", "nazev")
        }
        val u = Uloha(UUID.randomUUID().toString(), nazev, System.currentTimeMillis())
        uklid()
        ulohy[u.id] = u
        u.job = scope.launch {
            try {
                u.stav = FazeBehu.PREDKROK
                u.vysledek = prace(u)
                u.stav = FazeBehu.HOTOVO
                u.postup = 1f
                u.poznamka = null
            } catch (e: CancellationException) {
                u.stav = FazeBehu.ZRUSENO
            } catch (e: cz.promptlab.h3video.sbmistne.SbMistniChyba) {

                if (e.nabidniMistni) u.nabidni = "mistni"
                u.chyba = e.proUzivatele; u.stav = FazeBehu.CHYBA
            } catch (e: ComfyException) {
                u.stav = FazeBehu.CHYBA; u.chyba = e.userMessage
            } catch (e: Exception) {
                u.stav = FazeBehu.CHYBA; u.chyba = e.message ?: e.toString()
            }
        }
        return u
    }

    fun hlasy(): JSONObject {
        return JSONObject().put("hlasy", JSONArray(knihovnaHlasu().map { it.doJson() }))
    }

    private fun knihovnaHlasu(): List<cz.promptlab.h3video.higgs.Voice> =
        HiggsLauncher(higgsUrl).voices()?.hlasy?.takeIf { it.isNotEmpty() }
            ?: runCatching { HiggsClient(higgsUrl).voices() }.getOrElse {
                throw ComfyException("higgs", "Knihovna hlasů na počítači neodpovídá. Zkus to za chvíli znovu.")
            }

    private fun storyboard(nazev: String, telo: JSONObject): suspend (Uloha) -> JSONObject {
        StoryboardPc.over(nazev, telo)
        val m = most()
        return { u ->

            if (nazev !in setOf("storyboard-plan", "storyboard-prepis") && !withContext(Dispatchers.IO) { m.klient.isAlive() })
                throw ComfyException("comfy nezije", "ComfyUI neodpovídá.")
            var faze: String? = null
            val sb = StoryboardPc(
                m.klient,
                extra = UlohaPocketcomfy.extra(karta = "SBLIST", zadani = telo.optString("zadani"),
                    klient = UlohaPocketcomfy.klient(telo.optString(UlohaPocketcomfy.KLIC_KLIENTA)), pomocny = true),
                hlas = { text, poznamka ->
                    if (text != null) faze = text
                    u.poznamka = if (poznamka != null) poznamka else faze
                },
                pocitac = storyboardPocitac, stahni = { stahni(it) },
            )
            try { sb.proved(nazev, telo) } finally { u.volaniClauda = sb.volaniClauda }
        }
    }

    private fun most(): KomfyMost = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.", "bez_comfy")

    private fun jmeno(telo: JSONObject, klic: String): String {
        val j = telo.optString(klic).trim()
        if (j.isEmpty()) throw ChybaZadani("Chybí „$klic“ (jméno souboru ve vstupní složce ComfyUI).", klic)
        return Spolecne.fotka(j)
    }

    private suspend fun stahni(jmeno: String): ByteArray = withContext(Dispatchers.IO) {
        val k = most().klient
        val tmp = File.createTempFile("predkrok_", ".bin")
        try {
            k.download(k.viewUrl(jmeno.substringAfterLast('/'), jmeno.substringBeforeLast('/', ""), "input"), tmp) { _, _ -> }
            tmp.readBytes()
        } finally {
            tmp.delete()
        }
    }

    private suspend fun nahrajObrazek(b: ByteArray): String =
        withContext(Dispatchers.IO) { most().klient.uploadImage(b, PredkrokyObrazu.jmenoZObsahu(b)) }

    private suspend fun odstraneni(u: Uloha, telo: JSONObject): JSONObject {
        val fotka = jmeno(telo, "fotka")
        val maska = jmeno(telo, "maska")
        u.poznamka = "Vyznačuji předmět"

        val bajtyFotky = stahni(fotka)
        val bajtyMasky = stahni(maska)
        val v = try {
            PredkrokyObrazu.odstraneni(bajtyFotky, bajtyMasky, AwtObrazy)
        } catch (e: IllegalArgumentException) {
            throw ComfyException(
                "remove box",
                if (e.message == PredkrokyObrazu.PRAZDNA_MASKA) "Začmárej prstem předmět, který má zmizet."
                else "Fotku nebo označené místo se nepodařilo přečíst. Přilož fotku znovu.",
            )
        }
        return JSONObject().put("fotka", nahrajObrazek(v.fotka)).put("maska", nahrajObrazek(v.maska)).put("ramecku", v.ramecku)
    }

    private suspend fun bubliny(u: Uloha, telo: JSONObject): JSONObject {
        val list = jmeno(telo, "list")
        val repliky = (telo.optJSONArray("repliky") ?: JSONArray()).let { a -> (0 until a.length()).map { a.optString(it) } }
            .filter { it.isNotBlank() }
        u.poznamka = "Čistím bubliny na listu"
        val bajty = stahni(list)
        val k = most().klient
        val cisty = PredkrokyObrazu.bubliny(k, UlohaPocketcomfy.clientIdWebu(), bajty, repliky, AwtObrazy, { nahrajObrazek(it) })
        val zmeneno = cisty !== bajty
        return JSONObject().put("list", if (zmeneno) nahrajObrazek(cisty) else list).put("zmeneno", zmeneno)
    }

    private suspend fun nahravky(u: Uloha, telo: JSONObject): JSONObject {
        val a = telo.optJSONArray("nahravky") ?: throw ChybaZadani("Chybí „nahravky“ ([{jmeno, telefon}]).", "nahravky")
        val ven = JSONArray()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val jmeno = jmeno(o, "jmeno")
            val tel = o.optBoolean("telefon", false)
            u.poznamka = "Upravuji nahrávku ${i + 1} z ${a.length()}"
            u.postup = i.toFloat() / a.length()
            val nove = withContext(Dispatchers.IO) {
                val tmp = File.createTempFile("nahravka_", ".wav")
                val cil = File(tmp.parentFile, cz.promptlab.h3video.data.SbTelefon.nazevUpravy(File(jmeno), tel))
                try {
                    tmp.writeBytes(stahni(jmeno))
                    if (cz.promptlab.h3video.data.SbTelefon.uprav(tmp, cil, tel)) most().klient.uploadMedia(cil, cil.name) else jmeno
                } finally {
                    tmp.delete(); cil.delete()
                }
            }
            ven.put(JSONObject().put("puvodni", jmeno).put("jmeno", nove))
        }
        return JSONObject().put("nahravky", ven)
    }

    private suspend fun zajistiHiggs(u: Uloha, k: HiggsClient) {
        if (withContext(Dispatchers.IO) { k.modelReady() }) return
        u.poznamka = "Spouštím Higgs"
        withContext(Dispatchers.IO) { runCatching { HiggsLauncher(higgsUrl).start() } }
        repeat(150) {
            delay(2_000)
            if (withContext(Dispatchers.IO) { k.modelReady() }) return
        }
        throw ComfyException("higgs", "Higgs se na počítači nepodařilo spustit. Zkus to znovu, případně PocketComfy na počítači restartuj.")
    }

    private suspend fun namluvit(u: Uloha, telo: JSONObject): JSONObject {
        val text = telo.optString("text").trim()
        if (text.isEmpty()) throw ChybaZadani("Chybí „text“ repliky.", "text")
        val model = telo.optString("model", "higgs").lowercase()
        val hlas = telo.optString("hlas").trim().ifEmpty { null }
        val pokus = telo.optInt("pokus", 0)
        val cil = File.createTempFile("replika_", ".wav")
        try {
            if (model == "drama") {
                val id = hlas ?: throw ChybaZadani("Drama umí jen hlasy z knihovny. Vyber hlas.", "hlas")
                val sp = HiggsLauncher(higgsUrl)
                withContext(Dispatchers.IO) { PredkrokyHlasu.chybaDramy(sp) }?.let { throw ComfyException("drama", it) }
                val seed = if (telo.has("seed")) telo.optLong("seed")
                else cz.promptlab.h3video.data.DramaPodani.seed(text, id, pokus)
                withContext(Dispatchers.IO) {
                    PredkrokyHlasu.drama(sp, id, text, telo.optString("smer"), seed, cil) { s -> u.poznamka = "Drama namlouvá… $s s" }
                }
            } else {
                val k = HiggsClient(higgsUrl)
                zajistiHiggs(u, k)
                val vzorek = telo.optString("vzorek").trim().ifEmpty { null }?.let { Spolecne.fotka(it) }
                if (hlas == null && vzorek == null) throw ChybaZadani("Vyber hlas z knihovny, nebo přidej vlastní vzorek.", "hlas")
                val vzorekSoubor = vzorek?.let { v ->
                    File.createTempFile("vzorek_", "." + v.substringAfterLast('.', "wav")).also { it.writeBytes(stahni(v)) }
                }
                try {
                    u.poznamka = "Higgs namlouvá"
                    withContext(Dispatchers.IO) {
                        PredkrokyHlasu.higgs(
                            k, text, hlas, vzorekSoubor, klicHlasu = hlas ?: ("vzorek:" + vzorek), pokus = pokus, cil = cil,
                            podani = telo.optString("podani"), jazyk = telo.optString("jazyk", "cs"),
                        ) { p -> u.postup = p }
                    }
                } finally {
                    vzorekSoubor?.delete()
                }
            }
            val jmeno = withContext(Dispatchers.IO) {
                val hex = java.security.MessageDigest.getInstance("SHA-1").digest(cil.readBytes()).take(8)
                    .joinToString("") { "%02x".format(it) }
                most().klient.uploadMedia(cil, "replika_$hex.wav")
            }
            val sekundy = runCatching { wavSekundy(cil) }.getOrNull()
            return JSONObject().put("jmeno", jmeno).put("sekundy", sekundy ?: JSONObject.NULL).put("model", model)
        } finally {
            cil.delete()
        }
    }

    private fun existenceNahravek(telo: JSONObject, bk: BehKarty): (File) -> Boolean = existenceVeVstupu(telo, bk.klient)

    private fun existenceVeVstupu(telo: JSONObject, klient: cz.promptlab.h3video.comfy.ComfyClient?): (File) -> Boolean {
        val zname = telo.optJSONObject("sbNahravky")?.let { o -> o.keySet() + o.keySet().map { o.optString(it) } }.orEmpty()
            .map { it.replace(File.separatorChar, '/') }.toSet()
        val overene = ConcurrentHashMap<String, Boolean>()
        return { f ->
            val j = f.path.replace(File.separatorChar, '/')
            j in zname || f.name in zname || f.exists() || overene.getOrPut(j) {
                runCatching {
                    val k = klient ?: return@runCatching false

                    val jm = if (f.isAbsolute) Spolecne.fotka(f.name) else Spolecne.fotka(j)
                    k.existuje(k.viewUrl(jm.substringAfterLast('/'), jm.substringBeforeLast('/', ""), "input")) == true
                }.getOrDefault(false)
            }
        }
    }

    private suspend fun namluvitFilm(u: Uloha, telo: JSONObject, scena: cz.promptlab.h3video.data.SbFilmScene, bk: BehKarty): JSONObject {
        if (!telo.has("panel") || !telo.has("index")) throw ChybaZadani("Chybí „panel“ (číslo panelu) a „index“ (pořadí repliky v panelu).", "panel")
        val panel = telo.optInt("panel")
        val index = telo.optInt("index")
        val slozka = withContext(Dispatchers.IO) { java.nio.file.Files.createTempDirectory("namluvit_").toFile() }
        try {
            val v = cz.promptlab.h3video.beh.NamlouvaniFilmu.namluv(scena, panel, index, hlasyFilmu(u, slozka, telo.optBoolean("drzetDramu")), slozka, existenceNahravek(telo, bk))
            return JSONObject().put("sbFilmScene", JsonKodek.naJson(v.scena)).put("klic", v.klic).put("jmeno", v.jmeno)
                .put("sekundy", v.nahravka.delkaS).put("model", v.nahravka.model)
                .put("nahravka", JSONObject(v.scena.nahravky.getValue(v.klic)))
        } finally {
            withContext(Dispatchers.IO) { slozka.deleteRecursively() }
        }
    }

    private fun hlasyFilmu(u: Uloha, slozka: File, drzetDramu: Boolean = false) = object : cz.promptlab.h3video.beh.NamlouvaniFilmu.Hlasy {
        override suspend fun higgs(text: String, hlas: cz.promptlab.h3video.data.VoiceSource, nastaveni: cz.promptlab.h3video.higgs.HiggsEmoce.Nastaveni, jazyk: String, cil: File): File {
            val k = HiggsClient(higgsUrl)
            zajistiHiggs(u, k)
            u.poznamka = "Higgs namlouvá"
            val vzorek = (hlas as? cz.promptlab.h3video.data.VoiceSource.Sample)?.let { v ->
                File(slozka, "vzorek_" + v.file.name).also { it.writeBytes(stahni(Spolecne.fotka(v.file.path.replace(File.separatorChar, '/')))) }
            }
            return withContext(Dispatchers.IO) {
                val id = when (hlas) {
                    is cz.promptlab.h3video.data.VoiceSource.Library -> k.speak(text, hlas.voiceId, nastaveni)
                    is cz.promptlab.h3video.data.VoiceSource.Sample -> k.clone(text, vzorek!!, nastaveni, jazyk)
                }
                repeat(450) {
                    val j = k.job(id)
                    u.postup = j.progress.coerceIn(0f, 0.95f)
                    if (j.failed) throw ComfyException("higgs", j.error.ifBlank { "Namluvení se nepovedlo." })
                    if (j.done) { k.downloadAudio(id, cil); return@withContext cil }
                    Thread.sleep(1_000)
                }
                throw ComfyException("higgs", "Namlouvání trvá neúměrně dlouho, zkus kratší text.")
            }
        }

        override suspend fun drama(voiceId: String, text: String, smer: String, seed: Long, cil: File): File {
            val sp = HiggsLauncher(higgsUrl)

            withContext(Dispatchers.IO) {
                var chyba = PredkrokyHlasu.chybaDramy(sp)
                var kolo = 0
                while (chyba != null && kolo++ < 15 && sp.dramaStav()?.let { it.comfy && it.vahy && it.ramGb < it.ramMinGb } == true) {
                    u.poznamka = "Čekám, až se uvolní paměť počítače"
                    Thread.sleep(3_000)
                    chyba = PredkrokyHlasu.chybaDramy(sp)
                }
                chyba
            }?.let { throw ComfyException("drama", it) }
            return withContext(Dispatchers.IO) {
                try {
                    PredkrokyHlasu.drama(sp, voiceId, text, smer, seed, cil) { sek -> u.poznamka = "Drama namlouvá… $sek s" }
                } finally {

                    if (!drzetDramu) runCatching { sp.dramaUvolni() }
                }
            }
        }

        override suspend fun nahraj(f: File): String = withContext(Dispatchers.IO) {
            val hex = java.security.MessageDigest.getInstance("SHA-1").digest(f.readBytes()).take(8)
                .joinToString("") { "%02x".format(it) }
            most().klient.uploadMedia(f, "replika_$hex.wav")
        }

        override fun delkaS(f: File): Double = runCatching { wavSekundy(f) }.getOrNull() ?: 0.0
    }

    fun repliky(telo: JSONObject): JSONObject {
        val sj = telo.optJSONObject("sbFilmScene") ?: throw ChybaZadani("Chybí „sbFilmScene“ (scéna filmu).", "sbFilmScene")
        val s = try {
            JsonKodek.zJson(sj, cz.promptlab.h3video.data.SbFilmScene::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Scéna: ${e.message}", "sbFilmScene")
        }
        val dlg = cz.promptlab.h3video.data.SbDialogy
        val ex = existenceVeVstupu(telo, komfy?.klient)
        val radky = cz.promptlab.h3video.data.SbNamlouvani.radky(s, existuje = ex)
        val mluvci = radky.map { it.kdo }.distinctBy { it.lowercase() }
        return JSONObject()
            .put("repliky", JSONArray(radky.map { r ->
                val p = s.panely.first { it.cislo == r.cislo }
                val podani = p.podani.takeIf { it.isNotBlank() }?.split(";")?.getOrNull(r.index)?.trim().orEmpty()
                val ulozena = dlg.nahravkaZ(s.nahravky[dlg.klic(r.cislo, r.index)])
                JSONObject().put("panel", r.cislo).put("index", r.index).put("klic", dlg.klic(r.cislo, r.index))
                    .put("kdo", r.kdo).put("text", r.text).put("podani", podani)
                    .put("model", dlg.modelRepliky(s, r.cislo, r.index).klic)
                    .put("platna", r.nahravka != null)
                    .put("stav", r.stav)
                    .put("nahravka", ulozena?.let { n ->
                        JSONObject().put("jmeno", if (n.soubor.isAbsolute) n.soubor.name else n.soubor.path.replace(File.separatorChar, '/'))
                            .put("sekundy", n.delkaS).put("pokus", n.pokus).put("model", n.model).put("hlas", n.hlas)
                    } ?: JSONObject.NULL)
            }))
            .put("mluvci", JSONArray(mluvci))
            .put("souhrn", cz.promptlab.h3video.data.SbNamlouvani.souhrn(s, ex))

            .put("odhady", JSONArray(cz.promptlab.h3video.data.SbOdhadReci.panely(s, ex).map { o ->
                JSONObject().put("panel", o.cislo).put("rec_s", o.recS).put("potreba_s", o.potrebaS)
                    .put("panel_s", o.panelS).put("max_repliky_s", o.maxReplikyS).put("namluveno", o.namluveno)
                    .put("problem", o.problem?.name?.lowercase() ?: JSONObject.NULL)
                    .put("replika", o.replika).put("replika_s", o.replikaS)
            }))
    }

    fun previs(telo: JSONObject): JSONObject {
        val sj = telo.optJSONObject("previsScene") ?: JSONObject()
        val s = try {
            JsonKodek.zJson(sj, cz.promptlab.h3video.data.PrevisScene::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Scéna: ${e.message}", "previsScene")
        }
        fun <E : Enum<E>> vycet(klic: String, hodnoty: Array<E>): E? = telo.optString(klic).trim().takeIf { it.isNotEmpty() }?.let { h ->
            hodnoty.firstOrNull { it.name == h } ?: throw ChybaZadani("Neznámá hodnota „$h“ pole „$klic“ (umím ${hodnoty.joinToString { it.name }}).", klic)
        }
        val v = cz.promptlab.h3video.beh.PredkrokyRezie.uprav(
            s, vycet("sada", cz.promptlab.h3video.data.PrevisSada.entries.toTypedArray()),
            vycet("sablona", cz.promptlab.h3video.data.PrevisSablona.entries.toTypedArray()),
        )
        return JSONObject().put("previsScene", JsonKodek.naJson(v))
    }

    private fun nahraniZeVstupu() = cz.promptlab.h3video.beh.PredkrokyFilmu.Nahrani { _, f, _ ->
        Spolecne.fotka(f.path.replace(File.separatorChar, '/'))
    }

    private fun claudeZTela(telo: JSONObject): cz.promptlab.h3video.beh.ClaudePisatel? =
        ClaudeVolba.proPozadavek(claude, telo)

    private suspend fun textGrafu(u: Uloha, bk: BehKarty, wf: JSONObject, uzel: String, cl: cz.promptlab.h3video.beh.ClaudePisatel?): String {
        if (cl != null) cz.promptlab.h3video.beh.PredkrokyFilmu.zkusClauda(wf, cl) { u.claudeZprava = it }?.let { return it }
        return bk.textZGrafu(wf, uzel)
    }

    private fun pomocneBehKarty(m: KomfyMost, telo: JSONObject) = BehKarty(
        m.klient, clientId = UlohaPocketcomfy.clientIdWebu(), obrazy = AwtObrazy,
        extraData = UlohaPocketcomfy.extra(
            karta = telo.optString("karta"), zadani = null,
            klient = UlohaPocketcomfy.klient(telo.optString(UlohaPocketcomfy.KLIC_KLIENTA)), pomocny = true,
        ),
    )

    private fun spustText(u: Uloha, bk: BehKarty, cl: cz.promptlab.h3video.beh.ClaudePisatel? = null) =
        cz.promptlab.h3video.beh.PredkrokyFilmu.SpustText { wf, uzel, krok ->
            u.poznamka = if (krok != null) "Píšu – krok ${krok + 1}" else "Píšu"
            textGrafu(u, bk, wf, uzel, cl)
        }

    private fun cteniServer(u: Uloha, bk: BehKarty, cl: cz.promptlab.h3video.beh.ClaudePisatel?) =
        object : cz.promptlab.h3video.beh.PredkrokyCteni.Server {
            override fun objectInfo(trida: String): JSONObject? = bk.klient.objectInfo(trida)
            override suspend fun nahraj(png: ByteArray, nazev: String): String =
                withContext(Dispatchers.IO) { bk.klient.uploadImage(png, nazev) }
            override suspend fun spust(
                wf: JSONObject, uzel: String, krok: Int, novyKrok: Boolean, konecKroku: Boolean, dotazu: Int, extra: JSONObject?,
            ): String {
                u.poznamka = "Čtu – krok ${krok + 1}"
                return textGrafu(u, bk, wf, uzel, cl)
            }
            override val claude: Boolean get() = cl != null
            override suspend fun zkusClauda(wf: JSONObject, krok: Int, novyKrok: Boolean, konecKroku: Boolean): String? =
                cl?.let { c -> cz.promptlab.h3video.beh.PredkrokyFilmu.zkusClauda(wf, c) { u.claudeZprava = it } }
            override suspend fun claudePis(telo: JSONObject): Pair<String?, String?> =
                cl?.pis(telo) ?: (null to "Claude není zapnutý")
        }

    private suspend fun cteni(u: Uloha, s0: cz.promptlab.h3video.data.SbFilmScene, bk: BehKarty, cl: cz.promptlab.h3video.beh.ClaudePisatel?): JSONObject {
        val jmenoListu = s0.storyboard?.path?.replace(File.separatorChar, '/')
            ?: throw ChybaZadani("Chybí „storyboard“ ve scéně (jméno listu ve vstupní složce ComfyUI).", "storyboard")
        val bajty = stahni(Spolecne.fotka(jmenoListu))
        val pc = cz.promptlab.h3video.beh.PredkrokyCteni

        val sScenarem = s0.zdroj == cz.promptlab.h3video.data.SbZdroj.SCENAR && s0.scenar.isNotBlank() && !cz.promptlab.h3video.data.sbJenPokyn(s0.scenar)
        val s = if (s0.zdroj == cz.promptlab.h3video.data.SbZdroj.SCENAR && !sScenarem) cz.promptlab.h3video.data.sbPrepniZdroj(s0, cz.promptlab.h3video.data.SbZdroj.STORYBOARD) else s0
        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(s)
        val ven = JSONObject()
        if (sScenarem) {
            val klic = cz.promptlab.h3video.data.otiskScenare(s.scenar)
            val v = pc.prectiScenar(s.scenar, bajty, cteniServer(u, bk, cl), pametScenaru[klic])
            v.claudeZprava?.let { u.claudeZprava = it }
            v.modelem?.let { pametScenaru[klic] = it }
            val vyber = pc.vyber(v)
            val scenar = vyber.scenar ?: throw ComfyException("scenar", pc.NEROZDELENO)
            val nova = pc.pouzijScenar(s, s.scenar, scenar, v.text,
                vyber.rozdily.map { cz.promptlab.h3video.data.SbNalez(0, it) }, otisk)
                ?: throw ComfyException("scenar", pc.NEROZDELENO)
            ven.put("sbFilmScene", JsonKodek.naJson(nova)).put("cteniObrazku", v.text)
                .put("ctenoClaudem", v.claude != null).put("neshoda", vyber.neshoda)
                .put("rozdily", JSONArray(vyber.rozdily))

            val modelem = v.modelem
            ven.put("sbFilmSceneModelem", if (vyber.neshoda && modelem != null)
                pc.pouzijScenar(s, s.scenar, modelem, v.text, emptyList(), otisk)?.let { JsonKodek.naJson(it) } ?: JSONObject.NULL
            else JSONObject.NULL)
            return ven
        }

        val pokyn = s.scenar.trim().takeIf { it.isNotBlank() && cz.promptlab.h3video.data.sbJenPokyn(it) }
        if (cl != null) {
            u.poznamka = "Claude čte list"
            val c = pc.prectiListClaudem(bajty, pokyn, cteniServer(u, bk, cl))
            val celek = c.celek
            val cteni = c.cteni
            if (celek != null && cteni != null) {
                val nova = pc.pouzijScenar(s, "", cteni, celek, emptyList(), otisk)
                    ?: throw ComfyException("scenar", pc.NEROZDELENO)
                return ven.put("sbFilmScene", JsonKodek.naJson(nova)).put("cteniObrazku", celek)
                    .put("ctenoClaudem", true).put("neshoda", false).put("rozdily", JSONArray()).put("sbFilmSceneModelem", JSONObject.NULL)
            }
            u.claudeZprava = "Claude list nepřečetl, četl ho místní model. Důvod: ${c.duvod ?: u.claudeZprava ?: "neodpověděl"}"
        }
        val otiskListu = cz.promptlab.h3video.data.SbPodklady.cteni(s.copy(scenar = ""))
        val zPameti = pametListu[otiskListu]?.takeIf { pokyn != null }
        var krok = 0
        val prubeh = object : cz.promptlab.h3video.data.SbCteniTok.Prubeh {
            override fun krokNavic(): Int = ++krok
        }
        val obraz = try {
            cz.promptlab.h3video.beh.ObrazListu(bajty, AwtObrazy)
        } catch (e: IllegalArgumentException) {
            throw ComfyException("storyboard", "Storyboard se nepodařilo otevřít (obrázek nejde přečíst).")
        }

        val c = pc.prectiStoryboard(obraz, cteniServer(u, bk, cl), prubeh, pokyn, zPameti)
        pametListu[otiskListu] = c.v0
        val nova = pc.poCteniStoryboardu(s, c.v, otisk)
            ?: throw ComfyException("storyboard", "Storyboard se nepodařilo přečíst. Zkus to znovu.")
        return ven.put("sbFilmScene", JsonKodek.naJson(nova)).put("cteniObrazku", c.v.text)
            .put("ctenoClaudem", false).put("neshoda", false).put("rozdily", JSONArray()).put("sbFilmSceneModelem", JSONObject.NULL)
    }

    private fun film(
        telo: JSONObject,
        prace: suspend (Uloha, cz.promptlab.h3video.data.SbFilmScene, BehKarty) -> JSONObject,
    ): suspend (Uloha) -> JSONObject {
        val sj = telo.optJSONObject("sbFilmScene") ?: throw ChybaZadani("Chybí „sbFilmScene“ (scéna filmu).", "sbFilmScene")
        val scena = try {
            JsonKodek.zJson(sj, cz.promptlab.h3video.data.SbFilmScene::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Scéna: ${e.message}", "sbFilmScene")
        }
        val m = most()
        return { u ->
            if (!withContext(Dispatchers.IO) { m.klient.isAlive() }) throw ComfyException("comfy nezije", "ComfyUI neodpovídá.")
            prace(u, scena, pomocneBehKarty(m, telo))
        }
    }

    private fun vylepsit(telo: JSONObject): suspend (Uloha) -> JSONObject {
        val druh = telo.optString("druh")
        if (druh !in DRUHY_VYLEPSENI) throw ChybaZadani("Neznámý „druh“ „$druh“ (umím ${DRUHY_VYLEPSENI.joinToString()}).", "druh")
        val zadani = telo.optString("zadani").trim()
        if (zadani.isEmpty()) throw ChybaZadani("Napiš nejdřív aspoň pár slov zadání.", "zadani")
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) throw ChybaZadani(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, "zadani")
        fun volitelne(k: String) = telo.optString(k).trim().takeIf { it.isNotEmpty() }?.let { Spolecne.fotka(it) }
        val m = most()
        return { u ->
            if (!withContext(Dispatchers.IO) { m.klient.isAlive() }) throw ComfyException("comfy nezije", "ComfyUI neodpovídá.")
            val bk = pomocneBehKarty(m, telo)
            val cl = claudeZTela(telo)
            val sp = object : cz.promptlab.h3video.beh.VylepseniTlacitkem.Server {
                override fun objectInfo(trida: String): JSONObject? = m.klient.objectInfo(trida)
                override suspend fun nahraj(png: ByteArray, nazev: String): String = withContext(Dispatchers.IO) { m.klient.uploadImage(png, nazev) }
                override suspend fun text(wf: JSONObject, uzel: String): String { u.poznamka = "Píšu"; return textGrafu(u, bk, wf, uzel, cl) }
                override fun volnaVram(): Long? = runCatching { cz.promptlab.h3video.comfy.ComfyClient.vramZe(m.klient.systemStats())?.first }.getOrNull()
            }
            val vz = cz.promptlab.h3video.beh.VylepseniTlacitkem
            val pomer = telo.optString("pomer", "16:9")
            val sekundy = telo.optDouble("sekundy", 5.0)
            val text = when (druh) {
                "h3" -> {
                    val prvni = volitelne("prvniSnimek")
                    val zH3 = if (telo.optBoolean("prelozit", true)) vz.prelozProH3(sp, zadani, sReferenci = false) else zadani
                    vz.doPole(vz.prepisovacH3(sp, cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zH3), pomer,
                        Math.round(sekundy).toInt(), prvni, volitelne("posledniSnimek")), telo.optBoolean("hudba", false))
                }
                "reference" -> {
                    val fotky = telo.optJSONArray("fotky")?.let { a -> (0 until a.length()).map { File(Spolecne.fotka(a.getString(it))) } }.orEmpty()
                    if (fotky.isEmpty()) throw ComfyException("fotky", "Chybí „fotky“ (reference ve vstupní složce ComfyUI).")
                    val zH3 = vz.prelozProH3(sp, zadani, sReferenci = true)
                    cz.promptlab.h3video.beh.PredkrokyFilmu.prepisSReferencemi(cz.promptlab.h3video.beh.KomfyUzly(bk.klient),
                        nahraniZeVstupu(), spustText(u, bk, cl), fotky, sekundy, zH3, vychoziPomer = pomer)
                }
                "navazani" -> vz.navazani(sp, zadani)

                "preklad" -> cz.promptlab.h3video.comfy.ImagePromptBuilder.ocisti(vz.preklad(sp, zadani))
                "obrazek" -> cz.promptlab.h3video.comfy.ImagePromptBuilder.ocisti(vz.obrazek(sp,
                    cz.promptlab.h3video.comfy.T2iModel.zId(telo.optString("model", cz.promptlab.h3video.comfy.T2iModel.QWEN21.id)), zadani))

                else -> {
                    val video = volitelne("video")
                    if (video != null) {

                        val lory = telo.optJSONArray("extraLoras")?.let { a -> (0 until a.length()).mapNotNull { i ->
                            a.optJSONObject(i)?.let { JsonKodek.zJson(it, cz.promptlab.h3video.data.LoraEntry::class.java) }
                        } }.orEmpty()
                        vz.prodlouzeniKarty(sp, zadani, sekundy.toFloat(), lory) {
                            val tmp = File.createTempFile("zdroj_", "." + video.substringAfterLast('.', "mp4"))
                            try {
                                tmp.writeBytes(stahni(video))
                                withContext(Dispatchers.IO) { SnimkyVidea.konecAZacatek(tmp) }
                            } finally {
                                tmp.delete()
                            }
                        }
                    } else {
                        val snimky = telo.optJSONArray("snimky")?.let { a -> (0 until a.length()).map { Spolecne.fotka(a.getString(it)) } }.orEmpty()
                        vz.prodlouzeni(sp, sekundy, cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zadani)) { snimky }
                    }
                }
            }
            JSONObject().put("text", text)
        }
    }

    private fun hlasVzorek(telo: JSONObject): suspend (Uloha) -> JSONObject {
        val id = telo.optString("hlas").trim()
        if (id.isEmpty() || id.contains('/') || id.contains("..")) throw ChybaZadani("Chybí „hlas“ (id hlasu z knihovny).", "hlas")
        val m = most()
        return { u ->
            u.poznamka = "Stahuji ukázku hlasu"
            val tmp = File.createTempFile("hlas_", ".wav")
            try {
                val f = withContext(Dispatchers.IO) { cz.promptlab.h3video.higgs.HiggsLauncher(higgsUrl).reference(id, tmp) }
                    ?.takeIf { it.isFile && it.length() > 44 }
                    ?: throw ComfyException("hlas", "Ukázku hlasu se nepodařilo stáhnout. Hlas nejspíš nemá nahrávku, vyber jiný.")
                val jmeno = withContext(Dispatchers.IO) { m.klient.uploadMedia(f, "hlas_${id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40)}.wav") }
                JSONObject().put("hlasVzorek", jmeno).put("hlasId", id)
            } finally {
                tmp.delete()
            }
        }
    }

    private fun videoInfo(telo: JSONObject): suspend (Uloha) -> JSONObject {
        val video = jmeno(telo, "video")
        val typ = telo.optString("typ", "input").takeIf { it in setOf("input", "output") }
            ?: throw ChybaZadani("„typ“ je input nebo output.", "typ")
        val slozka = telo.optString("slozka").trim().also { if (it.contains("..")) throw ChybaZadani("Špatná „slozka“.", "slozka") }
        val m = most()
        return { u ->
            u.poznamka = "Měřím video"
            val tmp = File.createTempFile("video_", "." + video.substringAfterLast('.', "mp4"))
            try {
                withContext(Dispatchers.IO) {
                    val c = java.net.URL(m.klient.viewUrl(video, slozka, typ)).openConnection() as java.net.HttpURLConnection
                    c.connectTimeout = 5_000; c.readTimeout = 120_000
                    try {
                        if (c.responseCode != 200) throw ComfyException("video", "Video „$video“ na počítači není.")
                        c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                    } finally { c.disconnect() }
                }
                val info = withContext(Dispatchers.IO) { VideoInfo.zmer(tmp) }
                    ?: throw ComfyException("ffprobe", "Video se nepodařilo změřit. Soubor nejspíš není video, nebo na počítači chybí program ffmpeg.")
                info.json()
            } finally {
                tmp.delete()
            }
        }
    }

    private fun nahled(telo: JSONObject): suspend (Uloha) -> JSONObject {
        val mode = telo.optString("karta").let { k ->
            Mode.entries.firstOrNull { it.name == k } ?: throw ChybaZadani("Neznámá karta „$k“.", "karta")
        }
        val karta = KartyBehu.karta(mode)
        val zj = telo.optJSONObject("zadani") ?: throw ChybaZadani("Chybí „zadani“ (objekt ZadaniBehu).", "zadani")
        val zadani = try {
            val params = zj.optJSONObject("params") ?: JSONObject()
            params.put("mode", mode.name)
            zj.put("params", cz.promptlab.h3video.beh.PrevodZadani.sProfilem(params))
            if (!zj.has("t2i")) zj.put("t2i", karta.t2i)
            JsonKodek.zJson(zj, ZadaniBehu::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Zadání: ${e.message}", "zadani")
        }
        val vstupy = try {
            JsonKodek.zJson(telo.optJSONObject("vstupy") ?: JSONObject(), NahraneSoubory::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Vstupy: ${e.message}", "vstupy")
        }
        KartyBehu.chybaZadani(karta, zadani)?.let { throw ChybaZadani(it, "karta") }
        val zadaniBehu = cz.promptlab.h3video.beh.PrevodZadani.jakoAppka(zadani, vstupy.obrazky)
        val m = most()
        return { u ->
            val bk = pomocneBehKarty(m, telo)
            val h = bk.nahled(zadaniBehu, vstupy, object : HlaseniBehu {
                override fun stav(faze: FazeBehu, postup: Float, poznamka: String?) {
                    u.postup = maxOf(u.postup, postup); u.poznamka = poznamka
                }
            })
            JSONObject().put("graf", h.graf).put("seed", h.seed).put("kroky", h.planovaneKroky)
                .put("vylepsene_zadani", h.vylepseneZadani ?: JSONObject.NULL)
        }
    }

    private fun uklid() {
        if (ulohy.size < MAX) return
        ulohy.values.filter { it.stav in KONCOVE }.sortedBy { it.vytvoreno }.take(ulohy.size - MAX + 1)
            .forEach { ulohy.remove(it.id) }
    }

    companion object {
        const val HIGGS = "http://127.0.0.1:7860"
        const val MAX = 200
        val NAZVY = listOf("odstraneni", "bubliny", "nahravky", "namluvit", "nahled", "navrh-zaberu", "napsat-prompty", "cteni", "plan", "vylepsit", "hlas-vzorek", "video-info", "obsadit-hlasy") + StoryboardPc.NAZVY
        val DRUHY_VYLEPSENI = listOf("h3", "reference", "navazani", "prodlouzeni", "preklad", "obrazek")
        val KONCOVE = setOf(FazeBehu.HOTOVO, FazeBehu.CHYBA, FazeBehu.ZRUSENO)

        fun wavSekundy(f: File): Double? {
            val b = f.readBytes()
            if (b.size < 44 || String(b, 0, 4, Charsets.US_ASCII) != "RIFF") return null
            fun le32(i: Int) = (b[i].toLong() and 0xff) or ((b[i + 1].toLong() and 0xff) shl 8) or
                ((b[i + 2].toLong() and 0xff) shl 16) or ((b[i + 3].toLong() and 0xff) shl 24)
            var i = 12
            var bajtuZaSek = 0L
            while (i + 8 <= b.size) {
                val id = String(b, i, 4, Charsets.US_ASCII)
                val delka = le32(i + 4)
                if (id == "fmt ") bajtuZaSek = le32(i + 8 + 8)
                if (id == "data") return if (bajtuZaSek > 0) delka.toDouble() / bajtuZaSek else null
                i += 8 + delka.toInt() + (delka.toInt() and 1)
            }
            return null
        }
    }
}
