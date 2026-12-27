package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.BehKarty
import cz.promptlab.h3video.beh.FazeBehu
import cz.promptlab.h3video.beh.HlaseniBehu
import cz.promptlab.h3video.beh.JsonKodek
import cz.promptlab.h3video.beh.KartyBehu
import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.VysledekBehu
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.Jazyk
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.obrazovyBeh
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private typealias FilmKarty = suspend (File) -> Pair<ZadaniBehu, NahraneSoubory>

interface VstupySluzby {
    suspend fun stahni(jmeno: String, cil: File)
    fun rozmery(f: File): Pair<Int, Int>?
}

interface Spoustec {
    suspend fun spust(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu): VysledekBehu
    fun zrus()

    fun most(): cz.promptlab.h3video.beh.RetezUseku.Most? = null

    fun prubeh(): BehKarty.StavPrubehu? = null
}

class BehSluzba(
    private val komfy: KomfyMost?,

    private val claude: cz.promptlab.h3video.beh.ClaudePisatel? = null,

    private val spoustec: () -> Spoustec? = { null },

    private val higgsUrl: String? = null,

    private val nastaveni: Nastaveni? = null,

    private val vstupySluzby: VstupySluzby? = null,

    private val modelyUrl: String? = null,

    private val intervalSouhlasu: Long = 1_000,

    private val uzlyOvereni: cz.promptlab.h3video.beh.UzlyServeru? = null,

    private val uklidVstupu: UklidVstupu? = komfy?.let { UklidVstupu.nad(it) },
) {
    class Beh(val id: String, val karta: Mode, val vytvoreno: Long) {
        @Volatile var faze: FazeBehu = FazeBehu.CEKA
        @Volatile var postup: Float = 0f
        @Volatile var poznamka: String? = null
        @Volatile var promptId: String? = null
        @Volatile var vysledek: VysledekBehu? = null
        @Volatile var chyba: String? = null
        @Volatile var job: Job? = null
        @Volatile var behKarty: Spoustec? = null

        @Volatile var kroky: List<VysledekBehu>? = null
        @Volatile var pocetKroku: Int = 1

        @Volatile var stahovani: cz.promptlab.h3video.comfy.ZajisteniModelu.Prubeh? = null

        @Volatile var licence: List<cz.promptlab.h3video.comfy.ModelyServeru.Licence> = emptyList()

        fun json(): JSONObject = JSONObject()
            .put("stahovani_modelu", stahovani?.let {
                JSONObject().put("stazeno", it.stazeno).put("celkem", it.celkem).put("souboru", it.souboru)
            } ?: JSONObject.NULL)
            .put("licence", JSONArray(licence.map {
                JSONObject().put("id", it.id).put("nazev", it.nazev).put("odkaz", it.odkaz)
                    .put("mimo_uzemi", JSONArray(it.mimoUzemi))
            }))
            .put("id", id).put("karta", karta.name).put("vytvoreno", vytvoreno)
            .put("stav", faze.name).put("postup", postup.toDouble())
            .put("poznamka", poznamka ?: JSONObject.NULL)

            .put("poznamka_en", Jazyk.anglickaVerze(poznamka) ?: JSONObject.NULL)
            .put("chyba_en", Jazyk.anglickaVerze(chyba) ?: JSONObject.NULL)

            .put("prubeh", behKarty?.prubeh()?.takeIf { faze == FazeBehu.BEZI }?.let { p ->
                JSONObject().put("krok", p.krok).put("celkem", p.celkem)
                    .put("zbyva_s", p.zbyvaS?.let { Math.round(it) } ?: JSONObject.NULL)
                    .put("faze", p.faze ?: JSONObject.NULL)
            } ?: JSONObject.NULL)
            .put("prompt_id", promptId ?: JSONObject.NULL)
            .put("chyba", chyba ?: JSONObject.NULL)
            .put("vysledky", JSONArray(vysledek?.vystupy.orEmpty().map {
                JSONObject().put("soubor", it.soubor).put("podslozka", it.podslozka).put("typ", it.typ)
                    .put("druh", it.druh).put("uzel", it.uzel)
            }))
            .put("texty", JSONArray(vysledek?.texty.orEmpty()))
            .put("seed", vysledek?.seed ?: JSONObject.NULL)
            .put("vylepsene_zadani", vysledek?.vylepseneZadani ?: JSONObject.NULL)
            .put("pocet_kroku", pocetKroku)
            .put("kroky", kroky?.let { k -> JSONArray(k.map { v ->
                JSONObject().put("prompt_id", v.promptId).put("seed", v.seed)
                    .put("vylepsene_zadani", v.vylepseneZadani ?: JSONObject.NULL)
                    .put("vysledky", JSONArray(v.vystupy.map {
                        JSONObject().put("soubor", it.soubor).put("podslozka", it.podslozka).put("typ", it.typ)
                            .put("druh", it.druh).put("uzel", it.uzel)
                    }))
            }) } ?: JSONObject.NULL)
    }

    private val behy = ConcurrentHashMap<String, Beh>()

    private val podleKlienta = ConcurrentHashMap<String, String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun spust(telo: JSONObject): Beh {

        val klientId = klientId(telo)
        klientId?.let { behKlienta(it) }?.let { return it }
        val mode = telo.optString("karta").let { k ->
            Mode.entries.firstOrNull { it.name == k }
                ?: throw ChybaZadani("Neznámá karta „$k“ (umím ${Mode.entries.joinToString { it.name }}).", "karta")
        }
        val karta = KartyBehu.karta(mode)
        val zadaniJson = telo.optJSONObject("zadani") ?: throw ChybaZadani("Chybí „zadani“ (objekt ZadaniBehu).", "zadani")
        val (zadaniBehu, vstupy, film) = krok(mode, karta, zadaniJson, telo.optJSONObject("vstupy"), "")

        val retezJson = telo.optJSONArray("retez")
        if (retezJson != null && film != null) throw ChybaZadani("Film z dialogů / scénáře je jeden běh — „retez“ vynech.", "retez")
        val kroky: List<cz.promptlab.h3video.beh.RetezUseku.Krok>? = retezJson?.let { a ->
            if (a.length() == 0) throw ChybaZadani("„retez“ je prázdný — pošli další úseky, nebo pole vynech.", "retez")
            if (a.length() > MAX_KROKU - 1) throw ChybaZadani("Řetěz má nejvýš $MAX_KROKU úseků.", "retez")
            val prvni = cz.promptlab.h3video.beh.RetezUseku.Krok(zadaniBehu, vstupy, telo.optBoolean("vylepsit", false))
            listOf(prvni) + (0 until a.length()).map { i ->
                val o = a.optJSONObject(i) ?: throw ChybaZadani("retez[$i] není objekt.", "retez")
                val zj = o.optJSONObject("zadani") ?: throw ChybaZadani("retez[$i]: chybí „zadani“.", "retez")
                val (z, n, _) = krok(mode, karta, zj, o.optJSONObject("vstupy"), "retez[$i]: ")
                cz.promptlab.h3video.beh.RetezUseku.Krok(z, n, o.optBoolean("vylepsit", false))
            }
        }
        kroky?.forEachIndexed { i, k ->
            cz.promptlab.h3video.beh.RetezUseku.chybaKroku(k.zadani, i == 0)?.let { throw ChybaZadani(if (i == 0) it else "retez[${i - 1}]: $it", "retez") }
        }
        val beh = Beh(UUID.randomUUID().toString(), mode, System.currentTimeMillis())
        if (kroky != null) beh.pocetKroku = kroky.size
        val hlaseni = object : HlaseniBehu {
            override fun stav(faze: FazeBehu, postup: Float, poznamka: String?) {
                beh.faze = faze
                beh.postup = maxOf(beh.postup, postup.coerceIn(0f, 1f))
                beh.poznamka = poznamka
            }
            override fun odeslano(promptId: String, graf: JSONObject) { beh.promptId = promptId }
            override fun stahovaniModelu(prubeh: cz.promptlab.h3video.comfy.ZajisteniModelu.Prubeh?) { beh.stahovani = prubeh }

            override suspend fun souhlasLicence(licence: List<cz.promptlab.h3video.comfy.ModelyServeru.Licence>): Boolean {
                val url = modelyUrl ?: return false
                val klient = cz.promptlab.h3video.comfy.ModelyKlient(url)
                beh.licence = licence
                try {
                    while (true) {
                        val p = kotlinx.coroutines.withContext(Dispatchers.IO) { klient.prehled() }
                        if (p is cz.promptlab.h3video.comfy.ModelyServeru.Vysledek.Ok &&
                            p.prehled.souhlasy.containsAll(licence.map { it.id })) return true
                        kotlinx.coroutines.delay(intervalSouhlasu)
                    }
                } finally {
                    beh.licence = emptyList()
                }
            }
        }
        val nahrada = spoustec()
        val pomocne = uklidVstupu?.beh()
        val bk: Spoustec = nahrada ?: run {
            val most = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.", "bez_comfy")

            val popis = telo.optJSONObject("pocketcomfy")
            val k = BehKarty(
                most.klient, clientId = UlohaPocketcomfy.clientIdWebu(),
                rozmery = { f -> rozmeryVstupu(most, f) }, obrazy = AwtObrazy,
                claude = ClaudeVolba.proPozadavek(claude, telo),
                snimkyVidea = { f -> kotlinx.coroutines.withContext(Dispatchers.IO) { SnimkyVidea.konecAZacatek(f) } },
                namlouvani = higgsUrl?.let { url -> NamlouvaniHiggs(url) { jmeno, cil -> stahniVstup(most, jmeno, cil) } },
                modely = modelyUrl?.let { cz.promptlab.h3video.comfy.ZajisteniModelu(cz.promptlab.h3video.comfy.ModelyKlient(it)) },
                extraData = UlohaPocketcomfy.extra(
                    karta = popis?.optString("karta").orEmpty().ifBlank { mode.title },
                    zadani = popis?.optString("zadani"),
                    klient = UlohaPocketcomfy.klient(telo.optString(UlohaPocketcomfy.KLIC_KLIENTA)),
                    beh = beh.id,
                    zdroj = UlohaPocketcomfy.zdroj(popis),
                ),
                pomocne = pomocne,
            )
            object : Spoustec {
                override suspend fun spust(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu) = k.spust(z, n, h)
                override fun zrus() = k.zrus()
                override fun most(): cz.promptlab.h3video.beh.RetezUseku.Most = k
                override fun prubeh() = k.prubehBehu
            }
        }
        if (kroky != null && bk.most() == null) throw ChybaZadani("Řetěz úseků tady nejde spustit.", "retez")
        beh.behKarty = bk
        uklid()
        behy[beh.id] = beh
        if (klientId != null) {

            val drivejsi = podleKlienta.putIfAbsent(klientId, beh.id)
            if (drivejsi != null && drivejsi != beh.id) {
                behy.remove(beh.id)
                behy[drivejsi]?.let { return it }
            }
        }
        beh.job = scope.launch {
            try {
                if (nahrada == null) higgsUrl?.let { uvolniPoHlasech(it, hlaseni) }
                if (film != null) {

                    hlaseni.stav(FazeBehu.PRIPRAVA, 0.02f, "Skládám film z replik")
                    val slozka = java.nio.file.Files.createTempDirectory("film_repliky").toFile()
                    try {
                        val (z, n) = film(slozka)
                        beh.vysledek = bk.spust(z, n, hlaseni)
                    } finally {
                        slozka.deleteRecursively()
                    }
                } else if (kroky != null) {
                    val v = cz.promptlab.h3video.beh.RetezUseku.spust(kroky, bk.most()!!, hlaseni)
                    beh.kroky = v.kroky
                    beh.vysledek = v.kroky.last()
                } else beh.vysledek = bk.spust(zadaniBehu, vstupy, hlaseni)
                beh.faze = FazeBehu.HOTOVO
                beh.postup = 1f
                beh.poznamka = null
            } catch (e: CancellationException) {
                beh.faze = FazeBehu.ZRUSENO
            } catch (e: ComfyException) {
                beh.faze = FazeBehu.CHYBA
                beh.chyba = e.userMessage
            } catch (e: Exception) {
                beh.faze = FazeBehu.CHYBA
                beh.chyba = e.message ?: e.toString()
            } finally {
                pomocne?.konec()
                uklidVstupy()
            }
        }
        return beh
    }

    private fun uklidVstupy() {
        val u = uklidVstupu ?: return
        scope.launch {
            repeat(POKUSU_UKLIDU) { i ->
                if (runCatching { u.uklid() }.getOrDefault(1) == 0) return@launch
                kotlinx.coroutines.delay(if (i < 5) 10_000L else 60_000L)
            }
        }
    }

    private fun krok(mode: Mode, karta: KartyBehu.Karta, zadaniPuvodni: JSONObject, vstupyJson: JSONObject?, pred: String): Triple<ZadaniBehu, NahraneSoubory, FilmKarty?> {

        val zadaniJson = JSONObject(zadaniPuvodni.toString())
        val sceny = KartyBehu.SCENY_KARET.keys.filter { zadaniJson.has(it) && !zadaniJson.isNull(it) }
        if (sceny.size > 1) throw ChybaZadani("${pred}Zadání má víc scén najednou (${sceny.joinToString()}).", "karta")
        val scenaKarty = sceny.firstOrNull()?.let { jmeno ->
            if (jmeno !in karta.sceny) throw ChybaZadani("${pred}Scéna „$jmeno“ nepatří ke kartě ${mode.name} (čekám ${karta.sceny.joinToString()}).", "karta")
            val cls = KartyBehu.SCENY_KARET.getValue(jmeno)
            val o = zadaniJson.getJSONObject(jmeno)
            zadaniJson.remove(jmeno)
            try { jmeno to JsonKodek.zJson(o, cls) } catch (e: JsonKodek.KodekChyba) {
                throw ChybaZadani("${pred}Zadání: $jmeno: ${e.message}", "zadani")
            }
        }
        val zadaniPrectene = try {
            val params = zadaniJson.optJSONObject("params") ?: JSONObject()

            params.put("mode", mode.name)
            nastaveni?.doplnParams(params)
            zadaniJson.put("params", cz.promptlab.h3video.beh.PrevodZadani.sProfilem(params))
            if (!zadaniJson.has("t2i")) zadaniJson.put("t2i", karta.t2i)
            JsonKodek.zJson(zadaniJson, ZadaniBehu::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("${pred}Zadání: ${e.message}", "zadani")
        }
        val vstupy = try {
            JsonKodek.zJson(vstupyJson ?: JSONObject(), NahraneSoubory::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("${pred}Vstupy: ${e.message}", "vstupy")
        }
        KartyBehu.chybaZadani(karta, zadaniPrectene)?.let { throw ChybaZadani(pred + it, "karta") }

        val zadani = if (mode == Mode.SBLIST) zadaniPrectene.copy(params = zadaniPrectene.params.obrazovyBeh()) else zadaniPrectene
        if (scenaKarty != null && zadani.talkFilm != null) throw ChybaZadani("${pred}Pošli buď hotový „talkFilm“, nebo scénu „${scenaKarty.first}“.", "karta")

        zadani.interpScene?.let { s ->
            cz.promptlab.h3video.data.vylepseniProblem(s.copy(video = s.video ?: java.io.File(vstupy.interpVideo.ifBlank { "video" })))
                ?.let { throw ChybaZadani(pred + it, "zadani") }
        }
        val film: FilmKarty? = scenaKarty?.let { (_, scena) ->
            jmenaScenyKarty(scena).forEach { Spolecne.fotka(it) }
            filmKarty(scena, zadani.params)
        }

        val sNahravkami = zadani.sbFilmScene?.let { s -> vstupy.copy(sbNahravky = nahravkyFilmu(s) + vstupy.sbNahravky) } ?: vstupy
        bezpecneVstupy(sNahravkami)

        return Triple(cz.promptlab.h3video.beh.PrevodZadani.jakoAppka(zadani, sNahravkami.obrazky), sNahravkami, film)
    }

    private class PredkrokPriOvereni : RuntimeException()

    fun over(telo: JSONObject): JSONObject {
        val chyby = mutableListOf<String>()
        val varovani = mutableListOf<String>()
        fun odpoved(mode: Mode?, uzlu: Int? = null) = JSONObject().put("ok", chyby.isEmpty()).put("chyby", JSONArray(chyby))
            .put("varovani", JSONArray(varovani))
            .put("vyrabi", mode?.let { cz.promptlab.h3video.beh.ReceptyKaret.recept(it)?.vyrabi } ?: JSONObject.NULL)
            .put("uzlu", uzlu ?: JSONObject.NULL)
        val mode = Mode.entries.firstOrNull { it.name == telo.optString("karta") }
        if (mode == null) {
            chyby += "Neznámá karta „${telo.optString("karta")}“."
            return odpoved(null)
        }
        val karta = KartyBehu.karta(mode)
        val zadaniJson = telo.optJSONObject("zadani") ?: JSONObject()
        val vstupyJson = telo.optJSONObject("vstupy")
        val prevedene = try {
            krok(mode, karta, zadaniJson, vstupyJson, "")
        } catch (e: ChybaZadani) {
            chyby += e.message.orEmpty()
            null
        }
        val retez = telo.optJSONArray("retez")
        if (retez != null) for (i in 0 until retez.length()) {
            val o = retez.optJSONObject(i)
            val zj = o?.optJSONObject("zadani")
            if (zj == null) { chyby += "retez[$i]: chybí „zadani“."; continue }
            try { krok(mode, karta, zj, o.optJSONObject("vstupy"), "retez[$i]: ") } catch (e: ChybaZadani) { chyby += e.message.orEmpty() }
        }
        val n = runCatching { JsonKodek.zJson(vstupyJson ?: JSONObject(), NahraneSoubory::class.java) }.getOrNull()
        if (n != null) chyby += cz.promptlab.h3video.beh.ReceptyKaret.chyby(mode, zadaniJson, n).filter { it !in chyby }
        if (prevedene == null || n == null || chyby.isNotEmpty()) return odpoved(mode)
        val (z, vstupy, film) = prevedene
        prevedene.first.inpaintScene?.let { s ->

            val sMaskou = if (s.mask == null && vstupy.obrazky.size >= 2) s.copy(mask = File(vstupy.obrazky[1])) else s
            val sFotkou = if (sMaskou.source == null && vstupy.obrazky.isNotEmpty()) sMaskou.copy(source = File(vstupy.obrazky[0])) else sMaskou
            runCatching { cz.promptlab.h3video.data.inpaintProblem(sFotkou) }.getOrNull()?.let { chyby += "inpaintScene: $it" }
        }
        val zastupne = telo.optBoolean("zastupne", false)
        val jmena = (vstupy.obrazky + vstupy.talkZvuky + listOfNotNull(vstupy.video) + listOf(
            vstupy.hudbaPredloha, vstupy.danceHudba, vstupy.animateVideo, vstupy.interpVideo, vstupy.hlasVideo, vstupy.hlasUkazka,
            vstupy.scailVideo, vstupy.cnVideo, vstupy.berniniVideo, vstupy.rychlostVideo)).filter { it.isNotBlank() }
        val maZastupne = jmena.any { ZASTUPNY in it }
        val uzly = uzlyOvereni ?: komfy?.takeIf { runCatching { it.zije() }.getOrDefault(false) }?.uzly
        if (uzly == null) {
            varovani += "ComfyUI neběží — uzly, modely a vstupní soubory se ověří až při spuštění."
            return odpoved(mode)
        }

        for (j in jmena.filter { ZASTUPNY !in it }.distinct()) {
            val url = uzly.viewUrl(j.substringAfterLast('/'), j.substringBeforeLast('/', ""), "input")
            if (runCatching { uzly.existuje(url) }.getOrNull() == false) chyby += "Soubor „$j“ ve vstupní složce ComfyUI není."
        }
        if (chyby.isNotEmpty()) return odpoved(mode)
        if (film != null || z.sbFilmScene != null || z.talkFilm != null || z.sbOstreni != null || z.sbPost != null) {
            varovani += "Film se skládá až při běhu (nahrávky replik, zadání úseků, kroky dokončení) — graf se nanečisto nestaví."
            return odpoved(mode)
        }
        val obal = object : cz.promptlab.h3video.beh.UzlyServeru by uzly {
            override fun existuje(url: String): Boolean? = if (ZASTUPNY in url) true else uzly.existuje(url)
        }
        val platforma = object : cz.promptlab.h3video.beh.PlatformaBehu {
            override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String = throw PredkrokPriOvereni()
            override fun faze(poznamka: String?, postup: Float?) {}
            override fun rozmeryObrazku(f: File): Pair<Int, Int>? =
                if (ZASTUPNY in f.path) 1024 to 1024 else komfy?.let { m -> rozmeryVstupu(m, f) } ?: (1024 to 1024)
        }
        var uzlu: Int? = null
        try {
            val sablona = z.sablonaBalicku?.let { jmeno ->
                komfy?.let { m -> runCatching { m.klient.workflowTemplate(jmeno) }.getOrNull() }
                    ?: run { varovani += "Šablona „$jmeno“ se načte až při běhu — graf se nanečisto nestaví."; return odpoved(mode) }
            }
            val graf = kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeout(30_000) {
                    cz.promptlab.h3video.beh.StavbaGrafu.sestav(z, z.params.copy(seed = 1L), vstupy, obal, platforma, sablona)
                }
            }
            uzlu = graf.graf.length()
        } catch (e: PredkrokPriOvereni) {
            varovani += "Zadání si před během upraví jazykový model na počítači (vylepšení / návrh záběrů) — graf vznikne až potom."
        } catch (e: ComfyException) {

            if (maZastupne && zastupne) varovani += e.userMessage else chyby += e.userMessage
        } catch (e: ChybaZadani) {
            chyby += e.message.orEmpty()
        } catch (e: kotlinx.coroutines.CancellationException) {

            varovani += "Graf se nanečisto nepodařilo sestavit včas; ověří se při spuštění."
        } catch (e: IllegalStateException) {

            val text = e.message?.takeIf { it.isNotBlank() } ?: "Zadání karty nejde sestavit."
            if (maZastupne && zastupne) varovani += text else chyby += text
        } catch (e: Exception) {
            varovani += "Graf se nanečisto nepodařilo sestavit (${e.javaClass.simpleName}); ověří se při spuštění."
        }
        return odpoved(mode, uzlu)
    }

    private fun vstupy(): VstupySluzby = vstupySluzby ?: run {
        val m = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.", "bez_comfy")
        object : VstupySluzby {
            override suspend fun stahni(jmeno: String, cil: File) { stahniVstup(m, jmeno, cil) }
            override fun rozmery(f: File): Pair<Int, Int>? = rozmeryVstupu(m, f)
        }
    }

    private fun filmKarty(scena: Any, p: cz.promptlab.h3video.data.GenParams): FilmKarty = { slozka ->
        val zdroj = vstupy()
        val stahni: suspend (String) -> File = { jmeno -> File(slozka, jmeno.replace('/', '_')).also { zdroj.stahni(jmeno, it) } }
        when (scena) {
            is cz.promptlab.h3video.data.TalkScene -> cz.promptlab.h3video.beh.FilmZeSceny.dialogy(scena, p, stahni)
            is cz.promptlab.h3video.data.ObrazkovyScenar -> cz.promptlab.h3video.beh.FilmZeSceny.scenar(scena, p, stahni) { zdroj.rozmery(it) }
            else -> throw ChybaZadani("Neznámá scéna karty.", "karta")
        }
    }

    private fun jmenaScenyKarty(scena: Any): List<String> = when (scena) {
        is cz.promptlab.h3video.data.TalkScene -> scena.speakers.mapNotNull { it.image } + listOfNotNull(scena.prostredi) +
            scena.lines.mapNotNull { it.audio }
        is cz.promptlab.h3video.data.ObrazkovyScenar -> scena.postavy.mapNotNull { it.image } + scena.mista.mapNotNull { it.image } +
            scena.sceny.mapNotNull { it.obrazek } + scena.sceny.flatMap { c -> c.repliky.mapNotNull { it.audio } }
        else -> emptyList()
    }.map { cz.promptlab.h3video.beh.FilmZeSceny.jmeno(it) }

    private fun nahravkyFilmu(s: cz.promptlab.h3video.data.SbFilmScene): Map<File, String> =
        s.nahravky.values.mapNotNull { cz.promptlab.h3video.data.SbDialogy.nahravkaZ(it)?.soubor }
            .filter { !it.isAbsolute && it.path.isNotBlank() }
            .associateWith { cz.promptlab.h3video.beh.FilmZeSceny.jmeno(it) }

    private suspend fun stahniVstup(most: KomfyMost, jmeno: String, cil: File) = kotlinx.coroutines.withContext(Dispatchers.IO) {
        most.klient.download(most.klient.viewUrl(jmeno.substringAfterLast('/'), jmeno.substringBeforeLast('/', ""), "input"), cil) { _, _ -> }
    }

    fun beh(id: String): Beh? = behy[id]

    fun behKlienta(klientId: String): Beh? = podleKlienta[klientId]?.let { behy[it] }

    private fun klientId(telo: JSONObject): String? =
        telo.optString(KLIC_KLIENT_ID).trim().takeIf { KomfyMost.PROMPT_ID.matches(it) }

    private fun uvolniPoHlasech(url: String, h: HlaseniBehu) {
        runCatching {
            val l = cz.promptlab.h3video.higgs.HiggsLauncher(url)
            h.stav(FazeBehu.PRIPRAVA, 0.01f, "Uvolňuji grafiku po Higgsi")
            runCatching { l.stopNicNespoustel() }
            if (l.dramaStav()?.nacteno == true) {
                h.stav(FazeBehu.PRIPRAVA, 0.016f, "Uvolňuji paměť po Dramě")
                l.dramaUvolni()
            }
        }
    }

    fun seznam(): List<Beh> = behy.values.sortedByDescending { it.vytvoreno }

    fun zrus(id: String): Beh? {
        val b = behy[id] ?: return null
        if (b.faze in setOf(FazeBehu.HOTOVO, FazeBehu.CHYBA, FazeBehu.ZRUSENO)) return b
        b.behKarty?.zrus()
        b.job?.cancel()
        b.faze = FazeBehu.ZRUSENO
        return b
    }

    private fun uklid() {
        if (behy.size >= MAX_BEHU) behy.values.filter { it.faze in setOf(FazeBehu.HOTOVO, FazeBehu.CHYBA, FazeBehu.ZRUSENO) }
            .sortedBy { it.vytvoreno }.take(behy.size - MAX_BEHU + 1).forEach { behy.remove(it.id) }
        podleKlienta.entries.removeIf { !behy.containsKey(it.value) }
    }

    private fun bezpecneVstupy(n: NahraneSoubory) {
        val jmena = n.obrazky + n.talkZvuky + n.sbNahravky.values + listOfNotNull(n.video) + listOf(
            n.hudbaPredloha, n.danceHudba, n.animateVideo, n.interpVideo, n.hlasVideo, n.hlasUkazka,
            n.scailVideo, n.cnVideo, n.berniniVideo, n.rychlostVideo,
        )
        jmena.filter { it.isNotBlank() }.forEach { Spolecne.fotka(it) }
    }

    private fun rozmeryVstupu(most: KomfyMost, f: File): Pair<Int, Int>? = runCatching {
        val url = most.klient.viewUrl(f.name, f.parent.orEmpty().replace('\\', '/'), "input")
        val spojeni = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        spojeni.connectTimeout = 5_000
        spojeni.readTimeout = 30_000
        try {
            if (spojeni.responseCode != 200) return null
            javax.imageio.ImageIO.createImageInputStream(spojeni.inputStream).use { vstup ->
                val ctecka = javax.imageio.ImageIO.getImageReaders(vstup).asSequence().firstOrNull() ?: return null
                try {
                    ctecka.input = vstup
                    ctecka.getWidth(0) to ctecka.getHeight(0)
                } finally {
                    ctecka.dispose()
                }
            }
        } finally {
            spojeni.disconnect()
        }
    }.getOrNull()

    companion object {
        const val MAX_BEHU = 200

        const val KLIC_KLIENT_ID = "klient_id"

        const val MAX_KROKU = 7

        const val ZASTUPNY = "__zastupny__"

        const val POKUSU_UKLIDU = 65
    }
}
