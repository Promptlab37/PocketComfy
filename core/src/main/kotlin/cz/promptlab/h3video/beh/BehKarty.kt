package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.PrubehGrafu
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.random.Random

enum class FazeBehu { CEKA, PRIPRAVA, PREDKROK, FRONTA, BEZI, HOTOVO, CHYBA, ZRUSENO }

data class VystupBehu(
    val soubor: String,
    val podslozka: String,

    val typ: String,

    val druh: String,

    val uzel: String,
)

data class VysledekBehu(
    val promptId: String,
    val seed: Long,
    val vystupy: List<VystupBehu>,

    val texty: List<String>,
    val vylepseneZadani: String?,
)

interface HlaseniBehu {
    fun stav(faze: FazeBehu, postup: Float, poznamka: String? = null)
    fun odeslano(promptId: String, graf: JSONObject) {}

    fun stahovaniModelu(prubeh: cz.promptlab.h3video.comfy.ZajisteniModelu.Prubeh?) {}

    suspend fun souhlasLicence(licence: List<cz.promptlab.h3video.comfy.ModelyServeru.Licence>): Boolean = false
}

class BehKarty(
    val klient: ComfyClient,
    val clientId: String = "pocketcomfy-beh-" + UUID.randomUUID().toString().take(8),

    val rozmery: (File) -> Pair<Int, Int>? = { null },

    val obrazy: Obrazy? = null,

    val claude: ClaudePisatel? = null,

    val snimkyVidea: (suspend (File) -> Pair<ByteArray?, ByteArray?>)? = null,

    val namlouvani: DialogAio.Namlouvani? = null,

    val modely: cz.promptlab.h3video.comfy.ZajisteniModelu? = null,

    val extraData: JSONObject? = null,

    val pomocne: PomocneVstupy? = null,
) : RetezUseku.Most {
    @Volatile private var promptId: String? = null

    data class StavPrubehu(val krok: Int, val celkem: Int, val zbyvaS: Double?, val faze: String?)

    @Volatile var prubehBehu: StavPrubehu? = null
        private set

    private suspend fun zajistiModely(graf: JSONObject, h: HlaseniBehu) {
        val z = modely ?: return
        val v = try {
            z.zajisti(graf, { licence ->
                h.stav(FazeBehu.PRIPRAVA, 0.04f, t(cz.promptlab.h3video.comfy.ZajisteniModelu.CEKA_NA_SOUHLAS))
                h.souhlasLicence(licence)
            }) { p ->
                h.stahovaniModelu(p)
                h.stav(FazeBehu.PRIPRAVA, 0.04f, p.text)
            }
        } finally {
            h.stahovaniModelu(null)
        }
        when (v) {
            cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.Pokracuj -> Unit
            is cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.BezSouhlasu -> throw ComfyException(
                "licence", t(cz.promptlab.h3video.comfy.ZajisteniModelu.BEZ_SOUHLASU),
            )
            is cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.Chyba -> throw ComfyException("modely", v.hlaska)
        }
    }

    override suspend fun spust(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu): VysledekBehu {
        val hlaseni = h
        if (z.params.mode == Mode.PROJEKT || z.params.mode == Mode.CHAT) throw ComfyException(
            "neni beh", t("Tahle karta nic negeneruje."),
        )
        hlaseni.stav(FazeBehu.PRIPRAVA, 0.01f, t("Připojuji se k serveru"))
        if (!klient.isAlive()) throw ComfyException("comfy nezije", t("ComfyUI neodpovídá."))
        runCatching { klient.zajistiTempSlozku() }
        val seed = if (z.params.randomSeed) Random.nextLong(1, 999_999_999_999_999L) else z.params.seed
        val effective = z.params.copy(seed = seed)
        val vicekrokovy = vicekrokovy(z, hlaseni)
        if (vicekrokovy != null) {
            val hotovy = HotovyGraf(vicekrokovy, z.sbOstreni?.seed ?: z.sbPost?.seed ?: z.params.seed, 0, emptyMap(), null)
            zajistiModely(hotovy.graf, hlaseni)
            val pid = UUID.randomUUID().toString().lowercase()
            promptId = pid
            hlaseni.stav(FazeBehu.FRONTA, 0.86f)
            odesli(hotovy.graf, pid, hlaseni)
            hlaseni.odeslano(pid, hotovy.graf)
            return vysledek(pid, sleduj(pid, hotovy, hlaseni), hotovy)
        }
        val hotovy = postav(z, effective, n, hlaseni)
        zajistiModely(hotovy.graf, hlaseni)
        val pid = UUID.randomUUID().toString().lowercase()
        promptId = pid
        hlaseni.stav(FazeBehu.FRONTA, 0.06f)
        odesli(hotovy.graf, pid, hlaseni)
        hlaseni.odeslano(pid, hotovy.graf)
        val history = sleduj(pid, hotovy, hlaseni)
        return vysledek(pid, history, hotovy)
    }

    suspend fun nahled(z: ZadaniBehu, n: NahraneSoubory, hlaseni: HlaseniBehu): HotovyGraf {
        if (!klient.isAlive()) throw ComfyException("comfy nezije", t("ComfyUI neodpovídá."))
        val seed = if (z.params.randomSeed) Random.nextLong(1, 999_999_999_999_999L) else z.params.seed
        return postav(z, z.params.copy(seed = seed), n, hlaseni)
    }

    private suspend fun postav(z: ZadaniBehu, effective: cz.promptlab.h3video.data.GenParams, n: NahraneSoubory, hlaseni: HlaseniBehu): HotovyGraf {
        val sablona = z.sablonaBalicku?.let { klient.workflowTemplate(it) }
        val platforma = object : PlatformaBehu {
            @Volatile var poznamka: String? = null
            override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String =
                cekejNaText(wf) { hlaseni.stav(FazeBehu.PREDKROK, postup, poznamka) }
            override fun faze(poznamka: String?, postup: Float?) {
                this.poznamka = poznamka
                if (postup != null) hlaseni.stav(FazeBehu.PREDKROK, postup, poznamka)
            }
            override fun rozmeryObrazku(f: File): Pair<Int, Int>? = rozmery(f)

            override fun vylepseniPreskoceno(text: String) {
                poznamka = t(text)
                hlaseni.stav(FazeBehu.PREDKROK, 0.03f, poznamka)
            }
            override suspend fun hlavyNaListu(scena: cz.promptlab.h3video.data.SbFilmScene, jmena: List<String>): List<cz.promptlab.h3video.data.SbTvareListu.Hlava> =
                claude?.let { PredkrokyFilmu.hlavyNaListu(scena, jmena, it) }.orEmpty()
        }
        val nn = pripravVstupy(z, n, hlaseni)
        val aio = z.aioScene?.takeIf { it.sDialogem } ?: return StavbaGrafu.sestav(z, effective, nn, KomfyUzly(klient), platforma, sablona)

        val slozka = java.nio.file.Files.createTempDirectory("aio_dialog_").toFile()
        try {
            val p = DialogAio.priprav(
                aio, slozka,
                stahni = { jmeno, cil -> cil.writeBytes(stahniVstup(jmeno)) },
                nahraj = { f -> withContext(kotlinx.coroutines.Dispatchers.IO) { klient.uploadMedia(f, f.name) } },
                namluv = namlouvani,
                hlas = { hlaseni.stav(FazeBehu.PREDKROK, 0.02f, it) },
            )
            val z2 = z.copy(aioScene = p.scena, params = z.params.copy(prompt = p.scena.prompt))
            return StavbaGrafu.sestav(z2, effective.copy(prompt = p.scena.prompt), nn.copy(talkZvuky = p.zvuky),
                KomfyUzly(klient), platforma, sablona)
        } finally {
            slozka.deleteRecursively()
        }
    }

    suspend fun spustRetez(kroky: List<RetezUseku.Krok>, hlaseni: HlaseniBehu): RetezUseku.Vysledek =
        RetezUseku.spust(kroky, this, hlaseni)

    override suspend fun doVstupu(v: VystupBehu): String = withContext(kotlinx.coroutines.Dispatchers.IO) {
        val tmp = File.createTempFile("usek_", "." + v.soubor.substringAfterLast('.', "mp4"))
        try {
            klient.download(klient.viewUrl(v.soubor, v.podslozka, v.typ), tmp) { _, _ -> }
            nahrajPomocny(tmp, "retez_" + v.soubor.substringAfterLast('/'))
        } finally {
            tmp.delete()
        }
    }

    private fun nahrajPomocny(soubor: File, jmeno: String): String {
        pomocne?.predNahranim(jmeno)
        return klient.uploadMedia(soubor, jmeno).also { pomocne?.nahrano(it, soubor) }
    }

    override suspend fun latenty(): List<String> = withContext(kotlinx.coroutines.Dispatchers.IO) { klient.latentNames() }

    override suspend fun vylepsi(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu): ZadaniBehu {
        val sp = VylepseniTlacitkem.nadKlientem(klient) { wf, uzel -> textZGrafu(wf, uzel) { h.stav(FazeBehu.PREDKROK, 0.03f, t("Vylepšuji zadání")) } }
        h.stav(FazeBehu.PREDKROK, 0.02f, t("Vylepšuji zadání"))
        z.aioScene?.takeIf { it.mode == cz.promptlab.h3video.data.AioMode.EXTEND && it.prompt.isNotBlank() }?.let { s ->
            val video = n.video
            val text = VylepseniTlacitkem.prodlouzeniKarty(sp, s.prompt, s.seconds, z.params.extraLoras) {
                val f = snimkyVidea ?: return@prodlouzeniKarty null to null
                if (video.isNullOrBlank()) return@prodlouzeniKarty null to null
                val tmp = File.createTempFile("zdroj_", "." + video.substringAfterLast('.', "mp4"))
                try {
                    tmp.writeBytes(stahniVstup(video))
                    f(tmp)
                } finally {
                    tmp.delete()
                }
            }
            return if (text.isBlank()) z else z.copy(aioScene = s.copy(prompt = text), params = z.params.copy(prompt = text))
        }
        z.longMmScene?.takeIf { it.rezim == cz.promptlab.h3video.data.LongMmRezim.NAVAZANI && it.prompt.isNotBlank() }?.let { s ->
            val text = VylepseniTlacitkem.navazani(sp, s.prompt)
            return if (text.isBlank()) z else z.copy(longMmScene = s.copy(prompt = text))
        }
        return z
    }

    suspend fun pripravVstupy(z: ZadaniBehu, n: NahraneSoubory, hlaseni: HlaseniBehu): NahraneSoubory {
        var v = n
        val o = obrazy
        if (o != null && z.inpaintScene?.rezim == cz.promptlab.h3video.data.InpaintRezim.ODSTRANIT) {
            if (v.obrazky.size < 2) throw ComfyException("remove box", t("Začmárej prstem předmět, který má zmizet."))
            hlaseni.stav(FazeBehu.PRIPRAVA, 0.02f, t("Vyznačuji předmět"))
            val vysledek = runCatching {
                PredkrokyObrazu.odstraneni(stahniVstup(v.obrazky[0]), stahniVstup(v.obrazky[1]), o)
            }.getOrElse { throw ComfyException("remove box", t("Začmárej prstem předmět, který má zmizet.")) }
            v = v.copy(obrazky = listOf(nahrajObrazek(vysledek.fotka), nahrajObrazek(vysledek.maska)))
        }
        val sb = z.sbFilmScene
        if (o != null && sb?.seStoryboardem == true && v.obrazky.isNotEmpty()) {
            hlaseni.stav(FazeBehu.PRIPRAVA, 0.025f, t("Čistím bubliny na listu"))
            val repliky = sb.panely.flatMap { p ->
                cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).map { it.second }
            }
            val list = stahniVstup(v.obrazky[0])
            val cisty = PredkrokyObrazu.bubliny(klient, clientId, list, repliky, o, { nahrajObrazek(it) })
            if (cisty !== list) v = v.copy(obrazky = listOf(nahrajObrazek(cisty)) + v.obrazky.drop(1))
        }
        val stopy = z.stopy { it.exists() || it in v.sbNahravky.keys }
        if (stopy.isNotEmpty() && v.sbNahravky.isNotEmpty()) {
            val telefonni = stopy.flatMap { it.umisteni }.filter { it.telefon }.map { it.soubor }.toSet()
            val upravene = LinkedHashMap<File, String>()
            for ((soubor, jmeno) in v.sbNahravky) {
                val tel = soubor in telefonni
                upravene[soubor] = runCatching {
                    val tmp = File.createTempFile("nahravka_", ".wav")
                    val cil = File(tmp.parentFile, cz.promptlab.h3video.data.SbTelefon.nazevUpravy(File(jmeno), tel))
                    try {
                        tmp.writeBytes(stahniVstup(jmeno))
                        if (cz.promptlab.h3video.data.SbTelefon.uprav(tmp, cil, tel))
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { nahrajPomocny(cil, cil.name) }
                        else jmeno
                    } finally {
                        tmp.delete(); cil.delete()
                    }
                }.getOrDefault(jmeno)
            }
            v = v.copy(sbNahravky = upravene)
        }
        return v
    }

    private suspend fun stahniVstup(jmeno: String): ByteArray = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val slozka = jmeno.substringBeforeLast('/', "")
        val soubor = jmeno.substringAfterLast('/')
        val tmp = File.createTempFile("vstup_", ".bin")
        try {
            klient.download(klient.viewUrl(soubor, slozka, "input"), tmp) { _, _ -> }
            tmp.readBytes()
        } finally {
            tmp.delete()
        }
    }

    private suspend fun nahrajObrazek(b: ByteArray): String =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { klient.uploadImage(b, PredkrokyObrazu.jmenoZObsahu(b)) }

    private suspend fun vicekrokovy(z: ZadaniBehu, hlaseni: HlaseniBehu): JSONObject? {
        val uzly = KomfyUzly(klient)
        z.sbPost?.let { return VicekrokoveBehy.postprodukce(it, uzly).wf }
        val o = z.sbOstreni ?: return null
        val casti = object : VicekrokoveBehy.CastiBehu {
            @Volatile var cast = 0
            @Volatile var celkem = 1
            @Volatile var poznamka: String? = null
            fun podil(): Float = 0.06f + 0.8f * (cast.toFloat() / celkem.coerceAtLeast(1))
            override suspend fun odesliCast(wf: JSONObject): String {
                zajistiModely(wf, hlaseni)
                val pid = UUID.randomUUID().toString().lowercase()
                promptId = pid
                odesli(wf, pid, hlaseni)
                val hotovy = HotovyGraf(wf, o.seed, 0, emptyMap(), null)
                val nazevCasti = poznamka
                sleduj(pid, hotovy, object : HlaseniBehu {
                    override fun stav(faze: FazeBehu, postup: Float, poznamka: String?) {

                        val dil = 0.8f / celkem.coerceAtLeast(1)
                        val uvnitr = ((postup - 0.08f) / 0.84f).coerceIn(0f, 1f)
                        hlaseni.stav(if (faze == FazeBehu.FRONTA) FazeBehu.FRONTA else FazeBehu.BEZI,
                            podil() + dil * uvnitr, nazevCasti ?: poznamka)
                    }
                })
                return pid
            }
            override suspend fun historie(promptId: String): JSONObject? = klient.history(promptId)
            override suspend fun zajistiRam(odhad: Long, poznamka: String?) =
                VicekrokoveBehy.zajistiRam(klient, odhad, poznamka) { text, _ ->
                    hlaseni.stav(FazeBehu.PREDKROK, podil(), text)
                }
            override fun stav(cast: Int, casti: Int, spojeni: Boolean, zbyva: Double, poznamka: String?) {
                this.cast = cast; this.celkem = casti; this.poznamka = poznamka
                hlaseni.stav(if (spojeni) FazeBehu.BEZI else FazeBehu.PREDKROK, podil(), poznamka)
            }
        }
        return (if (o.regen) VicekrokoveBehy.regen(o, uzly, casti) else VicekrokoveBehy.ostreni(o, uzly, casti)).wf
    }

    private suspend fun odesli(graf: JSONObject, pid: String, h: HlaseniBehu?) {
        cz.promptlab.h3video.comfy.BezpecneOdeslani.odesli(
            posli = { klient.queuePrompt(graf, clientId, pid, extraData) },
            zna = { klient.promptKnown(pid) },
            hlas = { h?.stav(FazeBehu.FRONTA, 0.06f, it) },
        )
    }

    fun zrus() {
        val pid = promptId ?: return
        runCatching { klient.deleteFromQueue(pid) }
        runCatching { klient.interrupt(pid) }
    }

    suspend fun textZGrafu(wf: JSONObject, uzel: String, hlas: () -> Unit = {}): String = cekejNaText(wf, uzel, hlas)

    private suspend fun cekejNaText(
        wf: JSONObject, uzel: String = cz.promptlab.h3video.comfy.ImagePromptBuilder.N_PREVIEW, hlas: () -> Unit,
    ): String {
        val pid = UUID.randomUUID().toString().lowercase()
        odesli(wf, pid, null)
        try {
            while (true) {
                val h = klient.history(pid)
                if (h != null) {
                    val st = h.optJSONObject("status")
                    if (st?.optString("status_str") == "error") throw ComfyException(
                        "navrh", chybaZeStavu(st) ?: t("Návrh záběrů na serveru selhal."),
                    )
                    val text = h.optJSONObject("outputs")
                        ?.optJSONObject(uzel)?.optJSONArray("text")
                    if (text != null && text.length() > 0) return text.getString(0)
                    if (st?.optBoolean("completed") == true) return ""
                }
                hlas()
                delay(1500L)
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { runCatching { klient.deleteFromQueue(pid) } }
            throw e
        }
    }

    private suspend fun sleduj(pid: String, hotovy: HotovyGraf, hlaseni: HlaseniBehu): JSONObject {

        val tridy = PrubehGrafu.tridy(hotovy.graf) + hotovy.tridyUzlu
        val prubeh = PrubehGrafu(tridy, PrubehGrafu.planovaneKroky(hotovy.graf))
        val ws: WebSocket? = runCatching {
            klient.openWebSocket(clientId, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val m = runCatching { JSONObject(text) }.getOrNull() ?: return
                    val d = m.optJSONObject("data") ?: return
                    if (d.optString("prompt_id").let { it.isNotEmpty() && it != pid }) return
                    synchronized(prubeh) {
                        when (m.optString("type")) {
                            "progress" -> prubeh.krok(d.optString("node").ifEmpty { null }, d.optInt("value"), d.optInt("max"))
                            "executing" -> prubeh.uzel(if (d.isNull("node")) null else d.optString("node").ifEmpty { null })
                        }
                    }
                }
            })
        }.getOrNull()
        try {
            var neznama = 0
            while (true) {
                val h = klient.history(pid)
                if (h != null) {
                    val st = h.optJSONObject("status")
                    if (st?.optString("status_str") == "error")
                        throw ComfyException("beh selhal", chybaZeStavu(st) ?: t("Generování na serveru selhalo."))
                    if (st == null || st.optBoolean("completed", true)) return h
                }
                val pos = klient.queuePosition(pid)
                if (pos > 0) {
                    neznama = 0
                    hlaseni.stav(FazeBehu.FRONTA, 0.06f, t("Ve frontě před tebou: %d").format(pos))
                } else if (pos == 0 || klient.promptKnown(pid) == true) {
                    neznama = 0
                    val (podil, popis, stav) = synchronized(prubeh) {
                        Triple(prubeh.podil ?: 0f, prubeh.popis(), StavPrubehu(prubeh.krok, prubeh.celkem, prubeh.zbyvaS(), prubeh.faze()))
                    }
                    prubehBehu = stav
                    hlaseni.stav(FazeBehu.BEZI, 0.08f + 0.84f * podil.coerceIn(0f, 1f), popis)
                } else if (h == null && ++neznama >= 20) {
                    throw ComfyException("prompt lost", t("Server ComfyUI se mezitím restartoval a rozdělaná úloha se ztratila."))
                }
                delay(1000L)
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) { zrus() }
            throw e
        } finally {
            runCatching { ws?.close(1000, null) }
        }
    }

    private fun vysledek(pid: String, h: JSONObject, hotovy: HotovyGraf): VysledekBehu {
        val vystupy = ArrayList<VystupBehu>()
        val texty = ArrayList<String>()
        val outputs = h.optJSONObject("outputs") ?: JSONObject()
        for (uzel in outputs.keySet()) {
            val o = outputs.optJSONObject(uzel) ?: continue
            for (klic in o.keySet()) {
                val a = o.optJSONArray(klic) ?: continue
                for (i in 0 until a.length()) {
                    val v = a.opt(i)
                    if (v is JSONObject && v.has("filename")) {
                        val jmeno = v.optString("filename")
                        vystupy += VystupBehu(jmeno, v.optString("subfolder"), v.optString("type", "output"), druh(jmeno), uzel)
                    } else if (klic == "text" && v is String) texty += v
                }
            }
        }
        if (vystupy.none { it.typ == "output" } && texty.isEmpty())
            throw ComfyException("bez vystupu", t("Server úlohu dokončil, ale nevrátil žádný výsledek."))
        return VysledekBehu(pid, hotovy.seed, vystupy, texty, hotovy.vylepseneZadani)
    }

    companion object {
        fun druh(jmeno: String): String = when (jmeno.substringAfterLast('.', "").lowercase()) {
            "png", "jpg", "jpeg", "webp", "gif", "bmp" -> "obrazek"
            "mp4", "webm", "mov", "mkv", "avi" -> "video"
            "mp3", "wav", "flac", "ogg", "m4a", "opus" -> "zvuk"
            "glb", "gltf", "obj", "ply", "stl" -> "model"
            else -> "jine"
        }

        fun chybaZeStavu(status: JSONObject?): String? = cz.promptlab.h3video.comfy.ChybyComfy.zeStavu(status)
    }
}
