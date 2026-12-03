package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class SbPametPromptu(val klic: String, val bezPopisu: Set<String>, val zaklad: String) {

    companion object {

        const val MAX = 24

        private val CAS_HLIDKY = Regex("""\b\d{2}:\d{2}\.\d{3}\b""")
        private val CELKEM = Regex("""Total \d+(?:\.\d+)? seconds""")
        private val SHOT = SbZnackaZaberu.ZNACKA
        private val AT = Regex("""\bAt\s+\d{1,2}:\d{2}(?:\.\d+)?(?!\d)""")
        private val KONEC_DD = listOf("overall_soundscape", "non_diegetic_music")

        fun klic(hlidka: String, zadani: String, fotky: List<File>, jenTvar: Set<Int>, kontext: String, podklady: String): String {
            val bezCasu = CELKEM.replace(CAS_HLIDKY.replace(hlidka, "T"), "Total")
            val obsah = listOf(
                bezCasu, zadani, kontext, jenTvar.sorted().joinToString(","), podklady,
                fotky.joinToString("|") { "${it.absolutePath}:${it.length()}:${it.lastModified()}" },
            ).joinToString("\u0001")
            return MessageDigest.getInstance("SHA-256").digest(obsah.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }

        fun najdi(pamet: List<SbPametPromptu>, klic: String, nahrani: Collection<String>): SbPametPromptu? =
            pamet.lastOrNull { z -> z.klic == klic && z.bezPopisu.all { m -> nahrani.any { it.equals(m, ignoreCase = true) } } }

        fun pridej(pamet: List<SbPametPromptu>, z: SbPametPromptu): List<SbPametPromptu> =
            (pamet.filterNot { it.klic == z.klic && it.bezPopisu == z.bezPopisu } + z).takeLast(MAX)

        fun casy(prompt: String, u: SbUsek): String? {
            val iDd = prompt.indexOf("detailed_description:")
            if (iDd < 0) return null
            val konec = KONEC_DD.map { prompt.indexOf("$it:", iDd) }.filter { it > 0 }.minOrNull() ?: prompt.length
            val dd = prompt.substring(iDd, konec)
            val znacky = SHOT.findAll(dd).toList()
            if (znacky.size != u.panely.size) return null
            val out = StringBuilder()
            var pos = 0
            var t = 0.0
            znacky.forEachIndexed { k, m ->
                val od = m.range.last + 1
                val doK = znacky.getOrNull(k + 1)?.range?.first ?: dd.length
                out.append(dd, pos, od)
                var text = dd.substring(od, doK)
                if (k > 0) AT.find(text.take(120))?.let { a ->
                    val (min, s) = a.value.substringAfter("At").trim().split(":")
                    if (Math.abs(min.toDouble() * 60 + s.toDouble() - t) > 0.0005)
                        text = text.replaceRange(a.range, "At ${SbVynuceni.cas(t)}")
                }
                out.append(text)
                pos = doK
                t += u.panely[k].sekundy
            }
            out.append(dd.substring(pos))
            return prompt.substring(0, iDd) + out + prompt.substring(konec)
        }

        fun doJson(pamet: List<SbPametPromptu>): JSONArray = JSONArray().also { a ->
            pamet.forEach { z ->
                a.put(JSONObject().put("klic", z.klic).put("zaklad", z.zaklad)
                    .put("bezPopisu", JSONArray().also { b -> z.bezPopisu.forEach { b.put(it) } }))
            }
        }

        fun zJson(a: JSONArray?): List<SbPametPromptu> = (0 until (a?.length() ?: 0)).mapNotNull { i ->
            val j = a!!.optJSONObject(i) ?: return@mapNotNull null
            val b = j.optJSONArray("bezPopisu")
            SbPametPromptu(
                j.optString("klic").ifBlank { return@mapNotNull null },
                (0 until (b?.length() ?: 0)).map { b!!.optString(it) }.filter { it.isNotBlank() }.toSet(),
                j.optString("zaklad").ifBlank { return@mapNotNull null },
            )
        }
    }
}
