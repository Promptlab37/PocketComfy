package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ScenarStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "scenar").apply { mkdirs() }

    fun novyObrazek(druh: String, key: Int): File = File(dir(), "${druh}_${key}_${cz.promptlab.h3video.util.jedinecnyCas()}.jpg")

    fun novaNahravka(key: Int, pripona: String = "wav"): File = File(dir(), "line_${key}_${cz.promptlab.h3video.util.jedinecnyCas()}.$pripona")

    fun ulozVzorek(key: Int, zdroj: File): File? = runCatching {
        val cil = File(dir(), "sample_${key}_${cz.promptlab.h3video.util.jedinecnyCas()}.${zdroj.extension.ifBlank { "wav" }}")
        zdroj.copyTo(cil, overwrite = true)
        cil
    }.getOrNull()

    private fun refmodJson(r: RefModPostava?) = JSONObject()
        .put("nazev", r?.nazev ?: "").put("stitek", r?.stitek ?: "").put("vzhled", r?.vzhled ?: "").put("video", r?.jeVideo ?: true)

    private fun refmodZ(o: JSONObject?): RefModPostava? = o?.optString("nazev")?.takeIf { RefModPostava.platnyNazev(it) }?.let {
        RefModPostava(it, o.optString("stitek").ifBlank { it.substringAfterLast('/') }, o.optString("vzhled"), o.optBoolean("video", true))
    }

    private fun soubor(jmeno: String?): File? = jmeno?.takeIf { it.isNotBlank() }?.let { File(dir(), it) }?.takeIf { it.exists() }

    fun save(s: ObrazkovyScenar) {
        val postavy = JSONArray()
        s.postavy.forEach { p ->
            postavy.put(JSONObject().put("key", p.key).put("jmeno", p.jmeno).put("image", p.image?.name ?: "")
                .put("popis", p.popis).put("refmod", refmodJson(p.refmod))
                .put("voiceId", (p.hlas as? VoiceSource.Library)?.voiceId ?: "")
                .put("voiceName", (p.hlas as? VoiceSource.Library)?.voiceName ?: "")
                .put("sample", (p.hlas as? VoiceSource.Sample)?.file?.name ?: "")
                .put("sampleLabel", (p.hlas as? VoiceSource.Sample)?.label ?: "")
                .put("naFotce", p.naFotce).put("zena", when (p.zena) { true -> "z"; false -> "m"; null -> "" })
                .put("poloha", p.poloha.name))
        }
        val mista = JSONArray()
        s.mista.forEach { m ->
            mista.put(JSONObject().put("key", m.key).put("nazev", m.nazev).put("image", m.image?.name ?: "").put("popis", m.popis))
        }
        val sceny = JSONArray()
        s.sceny.forEach { c ->
            val repliky = JSONArray()
            c.repliky.forEach { r ->
                repliky.put(JSONObject().put("key", r.key).put("postava", r.speakerKey).put("text", r.text)
                    .put("spoken", r.spokenText).put("spokenVoice", r.spokenVoice).put("pokus", r.pokus)
                    .put("podani", r.podani).put("spokenPodani", r.spokenPodani)
                    .put("audio", r.audio?.name ?: "").put("seconds", r.audioSeconds.toDouble()))
            }
            sceny.put(JSONObject().put("key", c.key).put("sObrazkem", c.sObrazkem).put("obrazek", c.obrazek?.name ?: "")
                .put("popis", c.popis).put("sekundy", c.sekundy).put("postavy", JSONArray(c.postavy))
                .put("misto", c.misto ?: -1).put("repliky", repliky).put("prechod", c.prechod.name)
                .put("naMluvciho", c.naMluvciho))
        }
        sp.edit().putString("obrazkovyScenar", JSONObject()
            .put("postavy", postavy).put("mista", mista).put("sceny", sceny)
            .put("preklady", JSONObject(s.preklady as Map<*, *>)).toString()).apply()
    }

    fun load(): ObrazkovyScenar {
        val raw = sp.getString("obrazkovyScenar", "") ?: ""
        if (raw.isBlank()) return ObrazkovyScenar()
        return runCatching {
            val root = JSONObject(raw)
            fun pole(k: String) = root.optJSONArray(k) ?: JSONArray()
            val pA = pole("postavy")
            val postavy = (0 until pA.length()).map { i ->
                val o = pA.getJSONObject(i)
                val img = soubor(o.optString("image"))
                val vzorek = soubor(o.optString("sample"))
                val voiceId = o.optString("voiceId")
                ScenarPostava(o.optInt("key"), o.optString("jmeno"), img, img?.let { ImageUtils.loadFileThumb(it) },
                    refmodZ(o.optJSONObject("refmod")), o.optString("popis"),
                    hlas = when {
                        voiceId.isNotBlank() -> VoiceSource.Library(voiceId, o.optString("voiceName", voiceId))
                        vzorek != null -> VoiceSource.Sample(vzorek, o.optString("sampleLabel", t("vlastní nahrávka")))
                        else -> null
                    },
                    naFotce = o.optBoolean("naFotce", false),
                    zena = when (o.optString("zena")) { "z" -> true; "m" -> false; else -> null },
                    poloha = cz.promptlab.h3video.data.ScenarPoloha.z(o.optString("poloha")))
            }
            val mA = pole("mista")
            val mista = (0 until mA.length()).map { i ->
                val o = mA.getJSONObject(i)
                val img = soubor(o.optString("image"))
                ScenarMisto(o.optInt("key"), o.optString("nazev"), img, img?.let { ImageUtils.loadFileThumb(it) }, o.optString("popis"))
            }
            val sA = pole("sceny")
            val sceny = (0 until sA.length()).map { i ->
                val o = sA.getJSONObject(i)
                val img = soubor(o.optString("obrazek"))
                val rA = o.optJSONArray("repliky") ?: JSONArray()
                val pk = o.optJSONArray("postavy") ?: JSONArray()
                ScenarScena(
                    key = o.optInt("key"),
                    sObrazkem = o.optBoolean("sObrazkem", true),
                    obrazek = img, obrazekThumb = img?.let { ImageUtils.loadFileThumb(it) },
                    popis = o.optString("popis"),
                    sekundy = o.optDouble("sekundy", ScenarFilm.VYCHOZI_SEKUND),
                    postavy = (0 until pk.length()).map { pk.getInt(it) },
                    misto = o.optInt("misto", -1).takeIf { it >= 0 },
                    repliky = (0 until rA.length()).map { j ->
                        val r = rA.getJSONObject(j)
                        val audio = soubor(r.optString("audio"))
                        ScenarReplika(
                            key = r.optInt("key"), speakerKey = r.optInt("postava"), text = r.optString("text"),
                            audio = audio, status = if (audio != null) VoiceStatus.READY else VoiceStatus.NONE,
                            spokenText = r.optString("spoken"), spokenVoice = r.optString("spokenVoice"),
                            pokus = r.optInt("pokus", 0), podani = r.optString("podani"),
                            spokenPodani = r.optString("spokenPodani"), audioSeconds = r.optDouble("seconds", 0.0).toFloat(),
                        )
                    },
                    prechod = ScenarPrechod.z(o.optString("prechod")),
                    naMluvciho = o.optBoolean("naMluvciho", false),
                )
            }
            ObrazkovyScenar(
                postavy = postavy, mista = mista,
                sceny = sceny.ifEmpty { listOf(ScenarScena(key = 1)) },
                preklady = root.optJSONObject("preklady")?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty(),
            )
        }.getOrDefault(ObrazkovyScenar())
    }

    fun uklid(s: ObrazkovyScenar, chranene: Set<File> = emptySet()) {
        val pouzite = (s.sceny.mapNotNull { it.obrazek } + s.postavy.mapNotNull { it.image } + s.mista.mapNotNull { it.image } +
            s.sceny.flatMap { c -> c.repliky.mapNotNull { it.audio } } +
            s.postavy.mapNotNull { (it.hlas as? VoiceSource.Sample)?.file }).toSet() + chranene
        dir().listFiles()?.filter { it.isFile && it !in pouzite && System.currentTimeMillis() - it.lastModified() > 24 * 3600_000L }
            ?.forEach { runCatching { it.delete() } }
    }
}
