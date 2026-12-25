package cz.promptlab.h3video.server

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.H3ImageBuilder
import cz.promptlab.h3video.higgs.HiggsLauncher
import cz.promptlab.h3video.sbmistne.SbMistniChyba
import cz.promptlab.h3video.sbmistne.SbMistniFaze
import cz.promptlab.h3video.sbmistne.SbMistniFormat
import cz.promptlab.h3video.sbmistne.SbMistniKomfy
import cz.promptlab.h3video.sbmistne.SbMistniKresleni
import cz.promptlab.h3video.sbmistne.SbMistniMrizka
import cz.promptlab.h3video.sbmistne.SbMistniObraz
import cz.promptlab.h3video.sbmistne.SbMistniOpravaQwen
import cz.promptlab.h3video.sbmistne.SbMistniPisatel
import cz.promptlab.h3video.sbmistne.SbMistniPlan
import cz.promptlab.h3video.sbmistne.SbMistniPocitac
import cz.promptlab.h3video.sbmistne.SbMistniRetez
import cz.promptlab.h3video.sbmistne.SbMistniScenar
import cz.promptlab.h3video.sbmistne.SbMistniServer
import cz.promptlab.h3video.sbmistne.SbMistniZadani
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.random.Random

class StoryboardPc(
    private val klient: ComfyClient,
    private val extra: JSONObject,
    private val hlas: (text: String?, poznamka: String?) -> Unit,
    private val pocitac: (SbMistniPisatel) -> SbMistniPocitac,
    private val stahni: suspend (String) -> ByteArray,
    private val kresleni: ((Triple<String, String, String>) -> Unit, (String?) -> Unit) -> SbMistniKresleni =
        { stazeno, poznamka -> Kresleni(klient, extra, stazeno, poznamka) },
) {
    private class Kresleni(k: ComfyClient, extra: JSONObject, stazeno: (Triple<String, String, String>) -> Unit, poznamka: (String?) -> Unit) :
        SbMistniKomfy(k, clientId = UlohaPocketcomfy.clientIdWebu(), extraData = extra, stazeno = stazeno, poznamka = poznamka) {
        override fun dekoduj(png: ByteArray): SbMistniObraz = AwtObrazy.nacti(png)?.let { SbMistniObraz(it.w, it.h, it.px) }
            ?: throw SbMistniChyba("Obrázek z počítače se nepodařilo přečíst.")

        override fun zakoduj(obraz: SbMistniObraz): ByteArray = AwtObrazy.png(cz.promptlab.h3video.beh.Pixely(obraz.w, obraz.h, obraz.body))
    }

    private var posledni: Triple<String, String, String>? = null

    private val pocitace = mutableListOf<SbMistniPocitac>()

    val volaniClauda: Int get() = pocitace.sumOf { it.volaniClauda }

    private fun retez(pise: SbMistniPisatel) = SbMistniRetez(pocitac(pise).also { pocitace += it }, kresleni({ posledni = it }, { hlas(null, it) }))

    private fun faze(pise: SbMistniPisatel): (SbMistniFaze) -> Unit = { hlas(it.text(pise), null) }

    suspend fun proved(nazev: String, telo: JSONObject): JSONObject = when (nazev) {
        "storyboard-plan" -> navrhni(telo).let { JSONObject().put("plan", it.doJson()).put("napsal", it.napsal) }
        "storyboard-prepis" -> prepis(telo)
        "storyboard-list" -> list(telo, plan(telo), fotky(telo.optJSONObject("fotky")), fotky(telo.optJSONObject("reference")))
        "storyboard-oprava" -> oprav(telo)
        "storyboard" -> {
            val lide = osoby(telo)
            val plan = navrhni(telo, lide.map { it.first })

            val nepouzite = lide.filter { (j, f) -> f != null && plan.people.none { SbMistniRetez.klicJmena(it.name) == SbMistniRetez.klicJmena(j) } }.map { it.first }
            if (nepouzite.isNotEmpty()) throw SbMistniChyba("Plán pojmenoval postavy jinak, fotku nemá komu dát: ${nepouzite.joinToString()}. Napiš jejich jména do příběhu a zkus to znovu.")
            val fotky = LinkedHashMap<String, ByteArray>()
            lide.forEach { (j, f) -> if (f != null) fotky[j] = stahni(f) }
            list(telo, plan, fotky, emptyMap()).put("plan", plan.doJson())
        }
        else -> throw ChybaZadani("Neznámý krok storyboardu „$nazev“.", "nazev")
    }

    private suspend fun navrhni(telo: JSONObject, jmena: List<String> = jmena(telo)): SbMistniPlan {
        val pise = pisatel(telo)
        return retez(pise).navrhni(telo.optString("zadani"), mrizka(telo), jmena, faze(pise), format = format(telo))
    }

    private suspend fun prepis(telo: JSONObject): JSONObject {
        val pise = pisatel(telo)
        val plan = plan(telo)
        val a = telo.optJSONArray("radky") ?: JSONArray()
        if (a.length() != plan.panels.size) throw ChybaZadani("„radky“ musí mít stejný počet řádků jako plán políček.", "radky")
        val cizi = JSONObject()
        val novy = retez(pise).prepis(plan, (0 until a.length()).associateWith { a.optString(it) }, mrizkaPlanu(plan), faze(pise),
            cizi = { m -> m.forEach { (p, j) -> cizi.put(p.toString(), JSONArray(j)) } }, zadani = telo.optString("zadani"), format = format(telo))
        return JSONObject().put("plan", novy.doJson()).put("napsal", novy.napsal).put("cizi", cizi)
    }

    private suspend fun list(telo: JSONObject, plan: SbMistniPlan, odUzivatele: Map<String, ByteArray>, reference: Map<String, ByteArray>): JSONObject {
        val mrizka = mrizkaPlanu(plan)
        val lora = withContext(Dispatchers.IO) {
            if (!maSoubor(klient.unetNames(), H3ImageBuilder.UNET)) throw SbMistniChyba("Na počítači chybí model MiniMax H3 Image.")
            SbMistniZadani.najdiLoru(klient.loraNames())
        } ?: throw SbMistniChyba("Na počítači chybí LoRA storyboardu (${SbMistniZadani.LORA_SOUBOR}). Bez ní místní storyboard nakreslit nejde.")
        val seed = telo.optLong("seed", -1L).takeIf { it >= 0 } ?: Random.nextLong(1, 999_999_999_999_999L)
        val sila = telo.optDouble("sila", 1.0).toFloat().coerceIn(0.5f, 1.2f)
        val nakreslene = LinkedHashMap<String, ByteArray>()
        val v = retez(SbMistniPisatel.VYCHOZI).nakresli(
            plan, mrizka, format(telo), reference + odUzivatele, seed, lora, sila,
            postavaHotova = { jmeno, data -> nakreslene[jmeno] = data }, odUzivatele = odUzivatele.keys,
        ) { f, _ -> hlas(f.text, null) }
        val vystup = posledni ?: throw SbMistniChyba("Kreslení na počítači doběhlo, ale žádný obrázek neuložilo. Zkus to znovu.")
        val nove = JSONObject()
        nakreslene.forEach { (jmeno, data) -> nove.put(jmeno, nahraj(data)) }
        uvolni()
        return vysledekListu(v.list, mrizka, vystup).put("reference", nove).put("seed", seed).put("napsal", plan.napsal)
    }

    private suspend fun oprav(telo: JSONObject): JSONObject {
        val pise = pisatel(telo)
        val mrizka = mrizka(telo)
        val policko = telo.optInt("policko")
        if (policko !in 1..mrizka.policek) throw ChybaZadani("„policko“ je číslo políčka od 1 do ${mrizka.policek}.", "policko")
        if (!withContext(Dispatchers.IO) { maSoubor(klient.unetNames(), SbMistniOpravaQwen.potrebnyModel) }) throw SbMistniChyba(
            "Na počítači chybí model Qwen Image 2.1, proto tu políčka nejde opravovat. Stáhneš ho na stránce Modely.")
        val seed = telo.optLong("seed", -1L).takeIf { it >= 0 } ?: Random.nextLong(1, 999_999_999_999_999L)
        val v = retez(pise).oprav(stahni(jmeno(telo, "list")), mrizka, policko, telo.optString("veta"), seed) { f, _ -> hlas(f.text(pise), null) }
        uvolni()
        val cisty = withContext(Dispatchers.IO) { klient.uploadVystup(v.list, SbMistniRetez.jmenoPodleObsahu(v.list, "Storyboard_opraveny_")) }
        return vysledekListu(v.list, mrizka, cisty).put("pred", nahraj(v.pred)).put("po", nahraj(v.po)).put("prelozil", v.prelozil).put("policko", policko)
    }

    private suspend fun vysledekListu(list: ByteArray, mrizka: SbMistniMrizka, vystup: Triple<String, String, String>): JSONObject = JSONObject()
        .put("jmeno", nahraj(sCisly(list, mrizka.sloupcu, mrizka.radku))).put("list", nahraj(list))
        .put("soubory", JSONArray().put(JSONObject().put("soubor", vystup.first).put("podslozka", vystup.second).put("typ", vystup.third).put("druh", "obrazek")))

    private suspend fun nahraj(b: ByteArray): String = withContext(Dispatchers.IO) { klient.uploadImage(b, SbMistniRetez.jmenoPodleObsahu(b)) }

    private suspend fun uvolni() = withContext(Dispatchers.IO) {
        runCatching { if (ComfyClient.smiUvolnit(klient.systemStats())) klient.freeMemory() }
    }

    private suspend fun fotky(o: JSONObject?): Map<String, ByteArray> {
        val v = LinkedHashMap<String, ByteArray>()
        o?.keySet()?.forEach { j -> o.optString(j).trim().takeIf { it.isNotEmpty() }?.let { v[j] = stahni(Spolecne.fotka(it)) } }
        return v
    }

    companion object {
        val NAZVY = listOf("storyboard", "storyboard-plan", "storyboard-prepis", "storyboard-list", "storyboard-oprava")

        fun pocitac(higgsUrl: String): (SbMistniPisatel) -> SbMistniPocitac = { SbMistniServer(HiggsLauncher(higgsUrl).base, pise = it) }

        fun over(nazev: String, telo: JSONObject) {
            pisatel(telo); format(telo)
            when (nazev) {
                "storyboard", "storyboard-plan" -> {
                    mrizka(telo)
                    if (telo.optString("zadani").isBlank()) throw ChybaZadani("Napiš děj, ze kterého má storyboard vzniknout.", "zadani")
                    if (telo.optString("zadani").trim().length > SbMistniScenar.MAX_ZADANI) throw ChybaZadani("Zadání storyboardu smí mít nejvýš ${SbMistniScenar.MAX_ZADANI} znaků.", "zadani")
                    if (nazev == "storyboard") osoby(telo)
                }
                "storyboard-oprava" -> {
                    mrizka(telo); jmeno(telo, "list")
                    if (telo.optString("veta").isBlank()) throw ChybaZadani("Napiš, co se má v políčku změnit.", "veta")
                }
                else -> plan(telo)
            }
        }

        private fun maSoubor(nabidka: List<String>, soubor: String) = nabidka.any { it.replace('\\', '/').substringAfterLast('/') == soubor }

        fun pisatel(telo: JSONObject): SbMistniPisatel = telo.optString("pise").trim().let { p ->
            if (p.isEmpty()) SbMistniPisatel.VYCHOZI
            else SbMistniPisatel.zId(p) ?: throw ChybaZadani("„pise“ je claude nebo mistni.", "pise")
        }

        private fun mrizka(telo: JSONObject): SbMistniMrizka = telo.optInt("policek", 9).let { n ->
            SbMistniMrizka.entries.firstOrNull { it.policek == n } ?: throw ChybaZadani("„policek“ je 4, 6 nebo 9.", "policek")
        }

        private fun mrizkaPlanu(p: SbMistniPlan): SbMistniMrizka = SbMistniMrizka.entries.first { it.policek == p.panels.size }

        private fun format(telo: JSONObject): SbMistniFormat = telo.optString("format").trim().let { f ->
            if (f.isEmpty()) SbMistniFormat.NAVYSKU
            else SbMistniFormat.entries.firstOrNull { it.label == f } ?: throw ChybaZadani("„format“ je 9:16, 16:9 nebo 1:1.", "format")
        }

        private fun plan(telo: JSONObject): SbMistniPlan {
            val j = telo.optJSONObject("plan")
            val n = j?.optJSONArray("panels")?.length() ?: 0
            return j?.takeIf { SbMistniMrizka.entries.any { it.policek == n } }?.let { SbMistniPlan.zJson(it, n) }
                ?: throw ChybaZadani("Chybí plán storyboardu. Nejdřív ho nech navrhnout.", "plan")
        }

        private fun jmena(telo: JSONObject): List<String> = (telo.optJSONArray("jmena") ?: JSONArray()).let { a -> (0 until a.length()).map { a.optString(it).trim() } }.filter { it.isNotEmpty() }

        private fun osoby(telo: JSONObject): List<Pair<String, String?>> = (telo.optJSONArray("postavy") ?: JSONArray()).let { a ->
            (0 until a.length()).map { i ->
                val o = a.optJSONObject(i) ?: JSONObject()
                val jmeno = o.optString("jmeno").trim()
                if (jmeno.isEmpty()) throw ChybaZadani("postavy[$i]: chybí jméno postavy.", "postavy")
                jmeno to o.optString("fotka").trim().takeIf { it.isNotEmpty() }?.let { Spolecne.fotka(it) }
            }
        }

        private fun jmeno(telo: JSONObject, klic: String): String =
            Spolecne.fotka(telo.optString(klic).trim().ifEmpty { throw ChybaZadani("Chybí „$klic“ (jméno souboru ve vstupní složce ComfyUI).", klic) })

        fun sCisly(png: ByteArray, sloupcu: Int, radku: Int): ByteArray {
            val src = ImageIO.read(ByteArrayInputStream(png)) ?: throw SbMistniChyba("Obrázek z počítače se nepodařilo přečíst.")
            val img = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            try {
                g.drawImage(src, 0, 0, null)
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                val rezy = SbMistniObraz.rezy(src.width, src.height, sloupcu, radku)
                val vyska = (rezy.first().h * 0.085f).coerceAtLeast(28f)
                val sirka = vyska * 1.15f
                g.font = Font(Font.SANS_SERIF, Font.BOLD, 1).deriveFont(vyska * 0.72f)
                val m = g.fontMetrics
                rezy.forEachIndexed { i, r ->
                    val x = r.x0 + vyska * 0.25f
                    val y = r.y0 + vyska * 0.25f
                    g.color = Color(0x10, 0x10, 0x14, 0xE6)
                    g.fill(java.awt.geom.RoundRectangle2D.Float(x, y, sirka, vyska, vyska * 0.44f, vyska * 0.44f))
                    g.color = Color.WHITE
                    val cislo = (i + 1).toString()
                    g.drawString(cislo, x + (sirka - m.stringWidth(cislo)) / 2f, y + (vyska - m.height) / 2f + m.ascent)
                }
            } finally {
                g.dispose()
            }
            return ByteArrayOutputStream().use { o -> ImageIO.write(img, "png", o); o.toByteArray() }
        }
    }
}
