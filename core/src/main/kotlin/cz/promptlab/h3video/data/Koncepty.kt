package cz.promptlab.h3video.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object Koncepty {

    const val VERZE = 1
    const val ZDROJ_APPKA = "appka"
    const val ZDROJ_WEB = "web"

    const val PODSLOZKA = "pocketcomfy_koncepty"
    const val MAX_POPIS = 120

    val KARTY: List<Mode> = listOf(
        Mode.IMAGE, Mode.EDIT, Mode.THREESTEP, Mode.ALLINONE, Mode.UPSCALE, Mode.INPAINT,
        Mode.SBLIST, Mode.SBFILM, Mode.TALK, Mode.MUSIC, Mode.UPRAVA_VIDEA,
    )

    fun umi(m: Mode): Boolean = m in KARTY

    data class Koncept(
        val karta: String,
        val verze: Int,
        val zmeneno: Long,
        val zdroj: String,
        val zarizeni: String,
        val popis: String,
        val pole: JSONObject,
    )

    data class Shrnuti(val karta: String, val zmeneno: Long, val zdroj: String, val zarizeni: String, val popis: String)

    data class Mistni(val znamy: Long, val ceka: Boolean)

    sealed interface Krok {
        data object Nic : Krok

        data class Prevzit(val k: Koncept) : Krok

        data class Nabidnout(val k: Koncept) : Krok
    }

    fun rozhodni(server: Koncept?, ja: String, mistni: Mistni, prazdna: Boolean): Krok = when {
        server == null -> Krok.Nic
        server.zarizeni.isNotEmpty() && server.zarizeni == ja -> Krok.Nic
        server.zmeneno <= mistni.znamy -> Krok.Nic
        prazdna && !mistni.ceka -> Krok.Prevzit(server)
        else -> Krok.Nabidnout(server)
    }

    fun casZapisu(ted: Long, znamy: Long): Long = maxOf(ted, znamy + 1)

    private val TEXTY = listOf("prompt", "dej", "scenar", "text", "styl", "popis", "sceneNote", "nazev", "look")
    private val SOUBORY = setOf(
        "source", "person", "mask", "image", "file", "storyboard", "soubor", "predloha", "video", "prostredi", "obrazky",
    )

    fun prazdne(pole: JSONObject): Boolean = !maObsah(pole)

    private fun maObsah(h: Any?): Boolean = when (h) {
        is JSONObject -> h.keys().asSequence().any { k ->
            val v = h.opt(k)
            when {
                (k in TEXTY || k in SOUBORY) && v is String -> v.isNotBlank()
                k in SOUBORY && v is JSONArray -> (0 until v.length()).any { (v.opt(it) as? String)?.isNotBlank() == true }
                else -> maObsah(v)
            }
        }
        is JSONArray -> (0 until h.length()).any { maObsah(h.opt(it)) }
        else -> false
    }

    fun popis(pole: JSONObject): String = prvniText(pole)?.split(Regex("\\s+"))?.filter { it.isNotEmpty() }
        ?.joinToString(" ")?.take(MAX_POPIS).orEmpty()

    private fun prvniText(h: Any?): String? = when (h) {
        is JSONObject -> TEXTY.firstNotNullOfOrNull { k -> (h.opt(k) as? String)?.takeIf { it.isNotBlank() } }
            ?: h.keys().asSequence().toList().sorted().firstNotNullOfOrNull { prvniText(h.opt(it)) }
        is JSONArray -> (0 until h.length()).firstNotNullOfOrNull { prvniText(h.opt(it)) }
        else -> null
    }

    fun sluc(stare: JSONObject?, nove: JSONObject): JSONObject {
        val v = if (stare == null) JSONObject() else JSONObject(stare.toString())
        for (k in nove.keys()) {
            val a = v.opt(k)
            val b = nove.opt(k)
            v.put(k, if (a is JSONObject && b is JSONObject) sluc(a, b) else b)
        }
        return v
    }

    fun stejne(a: Any?, b: Any?): Boolean = when {

        a is JSONObject && b is JSONObject -> (a.keySet() + b.keySet()).all { stejne(a.opt(it), b.opt(it)) }
        a is JSONArray && b is JSONArray -> a.length() == b.length() && (0 until a.length()).all { stejne(a.opt(it), b.opt(it)) }
        a is Number && b is Number -> a.toDouble() == b.toDouble()
        (a == null || a == JSONObject.NULL) && (b == null || b == JSONObject.NULL) -> true
        else -> a == b
    }

    data class StavKaret(
        val params: GenParams = GenParams(),
        val edit: ImageEditScene = ImageEditScene(),
        val aio: AioScene = AioScene(),
        val upscale: UpscaleScene = UpscaleScene(),
        val inpaint: InpaintScene = InpaintScene(),
        val music: MusicScene = MusicScene(),
        val uprava: UpravaScene = UpravaScene(),
        val sbFilm: SbFilmScene = SbFilmScene(),
        val talk: TalkScene = TalkScene(),
        val threeStepRefs: List<File> = emptyList(),
    )

    private fun JSONObject.soubor(k: String, f: File?, jmeno: (File) -> String?): JSONObject =
        put(k, f?.let(jmeno) ?: JSONObject.NULL)

    fun naPole(m: Mode, s: StavKaret, jmeno: (File) -> String?): JSONObject? {
        val p = s.params
        return when (m) {
            Mode.IMAGE -> JSONObject().put("params", JSONObject().put("prompt", p.prompt)
                .put("zimageModel", p.zimageModel).put("aspect", p.aspect.name))
            Mode.SBLIST -> JSONObject().put("params", JSONObject().put("prompt", p.prompt)
                .put("sbListModel", p.sbListModel).put("aspect", p.aspect.name))
            Mode.THREESTEP -> JSONObject()
                .put("params", JSONObject().put("prompt", p.prompt).put("seconds", p.seconds).put("aspect", p.aspect.name))
                .put("vstupy", JSONObject().put("obrazky", JSONArray(s.threeStepRefs.mapNotNull(jmeno))))
            Mode.EDIT -> s.edit.let { e ->
                JSONObject().put("editScene", JSONObject().put("prompt", e.prompt).put("motor", e.motor.name)
                    .soubor("source", e.source, jmeno).soubor("person", e.person, jmeno)
                    .put("moreReferences", JSONArray(e.moreReferences.mapNotNull { r -> jmeno(r.file)?.let { JSONObject().put("file", it) } })))
            }
            Mode.ALLINONE -> s.aio.let { a ->
                fun slot(x: AioSlot) = JSONObject().put("key", x.key).soubor("image", x.image, jmeno)
                JSONObject().put("aioScene", JSONObject().put("mode", a.mode.name).put("prompt", a.prompt)
                    .put("seconds", a.seconds.toDouble()).put("first", slot(a.first)).put("last", slot(a.last))
                    .put("refs", JSONArray(a.refs.map(::slot))))
            }
            Mode.UPSCALE -> s.upscale.let { u ->
                JSONObject().put("upscaleScene", JSONObject().soubor("source", u.source, jmeno).put("metoda", u.metoda.name)
                    .put("grid", u.grid).put("dlssNasobek", u.dlssNasobek).put("dlssStyl", u.dlssStyl.name)
                    .put("dlssSila", u.dlssSila.toDouble()).put("dlssPlet", u.dlssPlet)
                    .put("chytreNasobek", u.chytreNasobek.toDouble()).put("realSila", u.realSila.toDouble())
                    .put("kandinskyNasobek", u.kandinskyNasobek).put("kandinskyKreativita", u.kandinskyKreativita))
            }
            Mode.INPAINT -> s.inpaint.let { i ->
                JSONObject().put("inpaintScene", JSONObject().soubor("source", i.source, jmeno).soubor("mask", i.mask, jmeno)
                    .put("prompt", i.prompt).put("model", i.model.name).put("lora", i.lora).put("loraSila", i.loraSila.toDouble())
                    .put("sila", i.sila.toDouble()).put("rezim", i.rezim.name).put("smery", JSONArray(i.smery.map { it.name }.sorted())))
            }
            Mode.SBFILM -> s.sbFilm.let { f ->
                JSONObject().put("sbFilmScene", JSONObject().put("zdroj", f.zdroj.name).soubor("storyboard", f.storyboard, jmeno)
                    .put("dej", f.dej).put("scenar", f.scenar).put("nazev", f.nazev)
                    .put("postavy", JSONArray(f.postavy.mapNotNull { r -> jmeno(r.soubor)?.let { JSONObject().put("soubor", it) } })))
            }
            Mode.TALK -> s.talk.let { t ->
                JSONObject().put("talkScene", JSONObject().put("sceneNote", t.sceneNote).put("kamera", t.kamera.name)
                    .soubor("prostredi", t.prostredi, jmeno)
                    .put("speakers", JSONArray(t.speakers.map { sp ->
                        JSONObject().put("key", sp.key).soubor("image", sp.image, jmeno).put("look", sp.look)
                            .put("voice", (sp.voice as? VoiceSource.Library)?.let { v ->
                                JSONObject().put("@typ", HLAS_KNIHOVNY).put("voiceId", v.voiceId).put("voiceName", v.voiceName)
                            } ?: JSONObject.NULL)
                    }))
                    .put("lines", JSONArray(t.lines.map { l ->
                        JSONObject().put("key", l.key).put("speakerKey", l.speakerKey).put("text", l.text)
                    })))
            }
            Mode.MUSIC -> s.music.let { h ->
                JSONObject().put("musicScene", JSONObject().put("motor", h.motor.name).put("styl", h.styl).put("text", h.text).put("maxSeconds", h.maxSeconds)
                    .put("aceSeconds", h.aceSeconds).put("plan", h.plan.name).put("rezim", h.rezim.name).soubor("predloha", h.predloha, jmeno)
                    .put("predlohaAkordy", h.predlohaAkordy))
            }
            Mode.UPRAVA_VIDEA -> s.uprava.let { u ->
                JSONObject().put("scailScene", JSONObject().soubor("video", u.video, jmeno).put("rezim", u.rezim.name)
                    .put("popis", u.popis))
            }
            else -> null
        }
    }

    const val HLAS_KNIHOVNY = "cz.promptlab.h3video.data.VoiceSource\$Library"

    data class Slot(

        val kam: String,

        val klic: Int,

        val jmeno: String,
    )

    private fun JSONObject.text(k: String): String? = (opt(k) as? String)
    private fun JSONObject.jmenoSouboru(k: String): String? = (opt(k) as? String)?.takeIf { it.isNotBlank() }
    private inline fun <reified E : Enum<E>> JSONObject.vycet(k: String, puvodni: E): E =
        (opt(k) as? String)?.let { j -> enumValues<E>().firstOrNull { it.name == j } } ?: puvodni
    private fun JSONObject.cislo(k: String): Double? = (opt(k) as? Number)?.toDouble()
    private fun JSONObject.ano(k: String): Boolean? = opt(k) as? Boolean

    fun prevezmi(m: Mode, pole: JSONObject, s: StavKaret): Pair<StavKaret, List<Slot>> {
        val sloty = mutableListOf<Slot>()
        fun slot(kam: String, klic: Int, jmeno: String?) { if (jmeno != null) sloty += Slot(kam, klic, jmeno) }
        val params = pole.optJSONObject("params")
        var p = s.params
        if (params != null) {
            params.text("prompt")?.let { p = p.copy(prompt = it) }
            params.text("zimageModel")?.takeIf { it.isNotBlank() }?.let { p = p.copy(zimageModel = it) }
            params.text("sbListModel")?.takeIf { it.isNotBlank() }?.let { p = p.copy(sbListModel = it) }
            p = p.copy(aspect = params.vycet("aspect", p.aspect))
            params.cislo("seconds")?.let { p = p.copy(seconds = it.toInt().coerceIn(1, 60)) }
        }
        var n = s.copy(params = p)
        when (m) {
            Mode.THREESTEP -> {
                val o = pole.optJSONObject("vstupy")?.optJSONArray("obrazky")
                if (o != null) {
                    n = n.copy(threeStepRefs = emptyList())
                    (0 until o.length()).forEach { i -> slot("threestep.ref", i, (o.opt(i) as? String)?.takeIf { it.isNotBlank() }) }
                }
            }
            Mode.EDIT -> pole.optJSONObject("editScene")?.let { e ->
                n = n.copy(edit = n.edit.copy(prompt = e.text("prompt") ?: n.edit.prompt, motor = e.vycet("motor", n.edit.motor),
                    source = null, thumb = null, person = null, personThumb = null, moreReferences = emptyList()))
                slot("edit.source", 0, e.jmenoSouboru("source"))
                slot("edit.person", 0, e.jmenoSouboru("person"))
                e.optJSONArray("moreReferences")?.let { r ->
                    (0 until r.length()).forEach { i -> slot("edit.ref", i, r.optJSONObject(i)?.jmenoSouboru("file")) }
                }
            }
            Mode.ALLINONE -> pole.optJSONObject("aioScene")?.let { a ->
                val stare = n.aio
                fun prazdnySlot(o: JSONObject?, puvodni: AioSlot): AioSlot =
                    AioSlot(key = (o?.opt("key") as? Number)?.toInt() ?: puvodni.key)
                val refs = a.optJSONArray("refs")?.let { r -> (0 until r.length()).mapNotNull { r.optJSONObject(it) } }
                n = n.copy(aio = stare.copy(
                    mode = a.vycet("mode", stare.mode), prompt = a.text("prompt") ?: stare.prompt,
                    seconds = a.cislo("seconds")?.toFloat() ?: stare.seconds,
                    first = prazdnySlot(a.optJSONObject("first"), stare.first),
                    last = prazdnySlot(a.optJSONObject("last"), stare.last),
                    refs = refs?.mapIndexed { i, o -> AioSlot(key = (o.opt("key") as? Number)?.toInt() ?: (i + 1)) }
                        ?.ifEmpty { null } ?: listOf(AioSlot(key = 1)),
                ))
                a.optJSONObject("first")?.let { slot("aio.first", n.aio.first.key, it.jmenoSouboru("image")) }
                a.optJSONObject("last")?.let { slot("aio.last", n.aio.last.key, it.jmenoSouboru("image")) }
                refs?.forEachIndexed { i, o -> slot("aio.ref", n.aio.refs.getOrNull(i)?.key ?: (i + 1), o.jmenoSouboru("image")) }
            }
            Mode.UPSCALE -> pole.optJSONObject("upscaleScene")?.let { u ->
                val st = n.upscale
                n = n.copy(upscale = st.copy(
                    source = null, thumb = null, metoda = u.vycet("metoda", st.metoda),
                    grid = u.text("grid")?.takeIf { it in UpscaleScene.GRIDS } ?: st.grid,
                    dlssNasobek = u.text("dlssNasobek")?.takeIf { it in UpscaleScene.DLSS_NASOBKY } ?: st.dlssNasobek,
                    dlssStyl = u.vycet("dlssStyl", st.dlssStyl),
                    dlssSila = u.cislo("dlssSila")?.toFloat()?.coerceIn(0f, 2f) ?: st.dlssSila,
                    dlssPlet = u.ano("dlssPlet") ?: st.dlssPlet,
                    chytreNasobek = u.cislo("chytreNasobek")?.toFloat() ?: st.chytreNasobek,
                    realSila = u.cislo("realSila")?.toFloat() ?: st.realSila,
                    kandinskyNasobek = u.text("kandinskyNasobek") ?: st.kandinskyNasobek,
                    kandinskyKreativita = u.cislo("kandinskyKreativita")?.toInt() ?: st.kandinskyKreativita,
                ))
                slot("upscale.source", 0, u.jmenoSouboru("source"))
            }
            Mode.INPAINT -> pole.optJSONObject("inpaintScene")?.let { i ->
                val st = n.inpaint
                val smery = i.optJSONArray("smery")?.let { a ->
                    (0 until a.length()).mapNotNull { k -> enumValues<Smer>().firstOrNull { it.name == a.opt(k) } }.toSet()
                }
                n = n.copy(inpaint = st.copy(
                    source = null, thumb = null, mask = null, prompt = i.text("prompt") ?: st.prompt,
                    model = i.vycet("model", st.model), lora = i.text("lora") ?: st.lora,
                    loraSila = i.cislo("loraSila")?.toFloat() ?: st.loraSila, sila = i.cislo("sila")?.toFloat() ?: st.sila,
                    rezim = i.vycet("rezim", st.rezim), smery = smery?.ifEmpty { null } ?: st.smery,
                ))
                slot("inpaint.source", 0, i.jmenoSouboru("source"))
                slot("inpaint.mask", 0, i.jmenoSouboru("mask"))
            }
            Mode.SBFILM -> pole.optJSONObject("sbFilmScene")?.let { f ->
                val st = n.sbFilm
                n = n.copy(sbFilm = st.copy(
                    zdroj = f.vycet("zdroj", st.zdroj), storyboard = null, storyboardNahled = null,
                    dej = f.text("dej") ?: st.dej, scenar = f.text("scenar") ?: st.scenar, nazev = f.text("nazev") ?: st.nazev,
                    postavy = emptyList(),
                ))
                slot("sbfilm.storyboard", 0, f.jmenoSouboru("storyboard"))
                f.optJSONArray("postavy")?.let { a -> (0 until a.length()).forEach { k -> slot("sbfilm.postava", k, a.optJSONObject(k)?.jmenoSouboru("soubor")) } }
            }
            Mode.TALK -> pole.optJSONObject("talkScene")?.let { t ->
                val st = n.talk
                val speakers = t.optJSONArray("speakers")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
                        val key = (o.opt("key") as? Number)?.toInt() ?: return@mapNotNull null
                        val hlas = o.optJSONObject("voice")?.let { v ->
                            v.text("voiceId")?.takeIf { it.isNotBlank() }?.let { id -> VoiceSource.Library(id, v.text("voiceName") ?: id) }
                        }
                        slot("talk.speaker", key, o.jmenoSouboru("image"))
                        Speaker(key = key, look = o.text("look").orEmpty(), voice = hlas)
                    }
                }
                val lines = t.optJSONArray("lines")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
                        val key = (o.opt("key") as? Number)?.toInt() ?: return@mapNotNull null
                        Line(key = key, speakerKey = (o.opt("speakerKey") as? Number)?.toInt() ?: 1, text = o.text("text").orEmpty())
                    }
                }
                n = n.copy(talk = st.copy(
                    sceneNote = t.text("sceneNote") ?: st.sceneNote, kamera = t.vycet("kamera", st.kamera),
                    prostredi = null, prostrediThumb = null,
                    speakers = speakers?.ifEmpty { null } ?: st.speakers, lines = lines?.ifEmpty { null } ?: st.lines,
                ))
                slot("talk.prostredi", 0, t.jmenoSouboru("prostredi"))
            }
            Mode.MUSIC -> pole.optJSONObject("musicScene")?.let { h ->
                val st = n.music
                n = n.copy(music = st.copy(
                    motor = h.vycet("motor", st.motor), styl = h.text("styl") ?: st.styl, text = h.text("text") ?: st.text,
                    maxSeconds = h.cislo("maxSeconds")?.toInt() ?: st.maxSeconds,
                    aceSeconds = h.cislo("aceSeconds")?.toInt() ?: st.aceSeconds, plan = h.vycet("plan", st.plan),
                    rezim = h.vycet("rezim", st.rezim), predloha = null, predlohaAkordy = h.ano("predlohaAkordy") ?: st.predlohaAkordy,
                ))
                slot("music.predloha", 0, h.jmenoSouboru("predloha"))
            }
            Mode.UPRAVA_VIDEA -> pole.optJSONObject("scailScene")?.let { u ->
                n = n.copy(uprava = n.uprava.copy(video = null, rezim = u.vycet("rezim", n.uprava.rezim), popis = u.text("popis") ?: n.uprava.popis))
                slot("uprava.video", 0, u.jmenoSouboru("video"))
            }
            else -> Unit
        }
        return n to sloty
    }

    fun rozeber(j: JSONObject): Koncept? {
        val karta = j.optString("karta").takeIf { Regex("^[A-Z0-9_]{1,64}$").matches(it) } ?: return null
        val pole = j.optJSONObject("pole") ?: return null
        return Koncept(karta, j.optInt("verze", VERZE), j.optLong("zmeneno", 0L).coerceAtLeast(0L), j.optString("zdroj"),
            j.optString("zarizeni"), j.optString("popis"), pole)
    }

    fun naJson(k: Koncept): JSONObject = JSONObject().put("karta", k.karta).put("verze", k.verze).put("zmeneno", k.zmeneno)
        .put("zdroj", k.zdroj).put("zarizeni", k.zarizeni).put("popis", k.popis).put("pole", k.pole)

    fun rozeberSeznam(j: JSONObject): List<Shrnuti> {
        val a = j.optJSONArray("koncepty") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val karta = o.optString("karta").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Shrnuti(karta, o.optLong("zmeneno"), o.optString("zdroj"), o.optString("zarizeni"), o.optString("popis"))
        }.sortedByDescending { it.zmeneno }
    }

    fun naposledy(seznam: List<Shrnuti>, ja: String, umi: Set<String>, ted: Long, max: Int = 4, stariMs: Long = 7L * 24 * 3600 * 1000): List<Shrnuti> =
        seznam.filter { it.zarizeni != ja && it.karta in umi && ted - it.zmeneno <= stariMs }
            .sortedByDescending { it.zmeneno }.take(max)

    fun jmenoSouboru(otisk: String, pripona: String): String {
        val ext = pripona.lowercase().filter { it.isLetterOrDigit() }.take(5).ifEmpty { "bin" }
        return otisk.filter { it.isLetterOrDigit() }.take(40) + "." + ext
    }
}

class KonceptyKlient(base: String) {
    private val base: String = base.trimEnd('/')

    data class Nacteno(val koncept: Koncepty.Koncept?)

    fun nacti(karta: String): Nacteno? = runCatching {
        HTTP.newCall(Request.Builder().url("$base/koncepty/$karta").build()).execute().use { r ->
            when {
                r.code == 404 -> {

                    Nacteno(null)
                }
                !r.isSuccessful -> null
                else -> Nacteno(Koncepty.rozeber(JSONObject(r.body?.string().orEmpty())))
            }
        }
    }.getOrNull()

    fun seznam(): List<Koncepty.Shrnuti>? = runCatching {
        HTTP.newCall(Request.Builder().url("$base/koncepty").build()).execute().use { r ->
            if (!r.isSuccessful) null else Koncepty.rozeberSeznam(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    fun zapis(k: Koncepty.Koncept): Pair<Koncepty.Koncept, Boolean>? = runCatching {
        val telo = Koncepty.naJson(k).toString().toRequestBody("application/json".toMediaType())
        HTTP.newCall(Request.Builder().url("$base/koncepty/${k.karta}").put(telo).build()).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val j = JSONObject(r.body?.string().orEmpty())
            Koncepty.rozeber(j)?.let { it to j.optBoolean("ulozeno", false) }
        }
    }.getOrNull()

    private companion object {
        val HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS)
                .writeTimeout(8, TimeUnit.SECONDS).build()
        }
    }
}
