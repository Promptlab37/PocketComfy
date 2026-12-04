package cz.promptlab.h3video.data

object SbStrihyPodleReci {

    const val PRED_DALSI_S = 0.05

    const val TOLERANCE_S = 0.02

    private val STRIH = Regex("""(\[Shot \d+]\s+At\s+)(\d{1,2}):(\d{2}(?:\.\d+)?)""")

    fun reci(stopa: SbDialogy.Stopa): List<Pair<Double, Double>> =
        stopa.umisteni.map { u ->
            val od = u.startS - stopa.predponaS
            (od + u.odS) to (od + u.delkaS)
        }.sortedBy { it.first }

    fun problemy(s: SbFilmScene, existuje: (java.io.File) -> Boolean = { it.exists() }): List<String> {
        if (!s.dialogyHiggs || s.zadaniUseku.size != s.useky.size) return emptyList()
        val stopy = runCatching { SbDialogy.planuj(s, s.useky, existuje = existuje) }.getOrDefault(emptyList())
        return s.zadaniUseku.withIndex().flatMap { (i, z) ->
            val stopa = stopy.filter { it.usek == i }.singleOrNull() ?: return@flatMap emptyList()
            vReci(z, stopa).map { (cas, text) ->
                t("Úsek %d: střih v %s padne doprostřed repliky „%s“. Napiš prompty znovu.").format(i + 1, SbFilmPlan.casH3(cas), text.take(40))
            }
        }
    }

    fun vReci(text: String, stopa: SbDialogy.Stopa): List<Pair<Double, String>> {
        val rec = stopa.umisteni.map { u -> Triple(u.startS - stopa.predponaS + u.odS, u.startS - stopa.predponaS + u.delkaS, u.text) }
        return STRIH.findAll(oprav(text, stopa)).mapNotNull { m ->
            val cas = m.groupValues[2].toInt() * 60 + m.groupValues[3].toDouble()
            rec.firstOrNull { (a, b, _) -> cas > a + TOLERANCE_S && cas < b - TOLERANCE_S }?.let { cas to it.third }
        }.toList()
    }

    fun oprav(text: String, stopa: SbDialogy.Stopa?): String {
        if (stopa == null || stopa.umisteni.isEmpty()) return text
        val rec = reci(stopa)
        val strihy = STRIH.findAll(text).toList()
        val casy = strihy.map { it.groupValues[2].toInt() * 60 + it.groupValues[3].toDouble() }
        val sb = StringBuilder()
        var od = 0
        strihy.forEachIndexed { i, m ->
            val t = casy[i]
            var novy = t
            val v = rec.firstOrNull { (a, b) -> t > a && t < b - TOLERANCE_S }
            if (v != null) {
                val dalsi = rec.firstOrNull { it.first > v.first + 1e-6 }?.first
                novy = if (dalsi != null) minOf(v.second, dalsi - PRED_DALSI_S) else v.second

                casy.getOrNull(i + 1)?.let { if (novy >= it - PRED_DALSI_S) novy = t }
            }
            sb.append(text, od, m.range.first)
            sb.append(if (novy > t) m.groupValues[1] + SbFilmPlan.casH3(novy) else m.value)
            od = m.range.last + 1
        }
        return sb.append(text.substring(od)).toString()
    }
}
