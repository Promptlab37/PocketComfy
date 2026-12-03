package cz.promptlab.h3video.higgs

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object HlasySeznam {

    data class ZeSpoustece(val hlasy: List<Voice>, val rev: String)

    data class Ulozeny(val adresa: String, val rev: String, val hlasy: List<Voice>)

    fun zeSpoustece(text: String): ZeSpoustece {
        val o = JSONObject(text)
        return ZeSpoustece(hlasyZPole(o.getJSONArray("voices")), o.optString("rev", ""))
    }

    private fun hlasyZPole(arr: JSONArray): List<Voice> =
        (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { runCatching { Voice.zJson(it) }.getOrNull() }
        }

    const val SOUBOR_SEZNAMU = "hlasy_seznam.json"

    fun doJson(u: Ulozeny): String = JSONObject()
        .put("verze", 1)
        .put("adresa", u.adresa)
        .put("rev", u.rev)
        .put("voices", JSONArray().apply { u.hlasy.forEach { put(it.doJson()) } })
        .toString()

    fun zJsonu(text: String, adresa: String): Ulozeny? = runCatching {
        val o = JSONObject(text)
        if (o.optString("adresa") != adresa) return null
        val hlasy = hlasyZPole(o.getJSONArray("voices"))
        if (hlasy.isEmpty()) null else Ulozeny(adresa, o.optString("rev", ""), hlasy)
    }.getOrNull()

    fun nacti(soubor: File, adresa: String): Ulozeny? =
        runCatching { if (soubor.isFile) zJsonu(soubor.readText(), adresa) else null }.getOrNull()

    fun uloz(soubor: File, u: Ulozeny) {
        runCatching {
            soubor.parentFile?.mkdirs()
            val tmp = File(soubor.parentFile, soubor.name + ".tmp")
            tmp.writeText(doJson(u))
            if (!tmp.renameTo(soubor)) {
                tmp.copyTo(soubor, overwrite = true)
                tmp.delete()
            }
        }
    }

    private val NEBEZPECNE = Regex("[^A-Za-z0-9_.-]")

    fun bezpecne(s: String): String = s.replace(NEBEZPECNE, "_")

    fun jmenoUkazky(id: String, ver: String, pripona: String = "wav"): String =
        if (ver.isBlank()) "${bezpecne(id)}.wav"
        else "${bezpecne(id)}__${bezpecne(ver)}.${bezpecne(pripona)}"

    fun ulozenaUkazka(slozka: File, id: String, ver: String): File? =
        (if (ver.isBlank()) listOf("wav") else listOf("mp3", "wav"))
            .map { File(slozka, jmenoUkazky(id, ver, it)) }
            .firstOrNull { it.isFile && it.length() > 0L }

    fun pripona(contentType: String?): String =
        if (contentType.orEmpty().contains("mpeg", ignoreCase = true)) "mp3" else "wav"

    fun stareVerze(slozka: File, id: String, ponechat: File): List<File> {
        val prefix = bezpecne(id) + "__"
        return slozka.listFiles().orEmpty().filter {
            it.isFile && it.name.startsWith(prefix) && it.name != ponechat.name
        }
    }
}
