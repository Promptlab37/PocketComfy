package cz.promptlab.h3video.data

object SbMluvciReplik {

    private val D = Regex("""<d>(.*?)</d>""", RegexOption.DOT_MATCHES_ALL)
    private val PAR = Regex("""(<Subject\s*(\d+)>\s*)?\((S\d+)\)""")
    private val SUBJ_S = Regex("""<Subject\s*(\d+)>\s*\((S\d+)\)""")

    private val HRANICE = Regex("""[.!?]\s+|</d>|\[Shot\s*\d+]|\n""")
    private val SAYS = Regex("""\bsays\b""")
    private val CAS = Regex("""^\s*At\s+\d{1,2}:\d{2}(?:\.\d+)?\s*,?""")
    private val UVOD = Regex(
        """^\s*(?:(?:then|now|finally|next|suddenly|immediately|after the previous line ends)\s*,?\s*)*$""",
        RegexOption.IGNORE_CASE,
    )

    private val PREDLOZKA = setOf(
        "toward", "towards", "to", "at", "with", "from", "beside", "behind", "near", "by", "of", "past",
        "over", "into", "onto", "on", "in", "for", "facing", "watching", "addressing", "beyond", "around",
    )
    private val DEF_SID = Regex("""^\s*<Subject\s*(\d+)>\s*\((S\d+)\)""")
    private val KONEC_DD = listOf("overall_soundscape:", "non_diegetic_music:")

    fun oprav(text: String, usek: SbUsek, idMluvcich: Map<String, String>): String {
        if (idMluvcich.values.distinct().size < 2) return text
        val repliky = usek.panely.flatMap { SbFilmPrepis.repliky(it.repliky) }
        if (repliky.isEmpty()) return text
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val konec = KONEC_DD.map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        val dd = text.substring(iDd, konec)
        val definice = definice(text, iDd)
        val vsechnyPary = SUBJ_S.findAll(dd).toList()

        val nahrady = mutableListOf<Pair<IntRange, String>>()
        for (d in D.findAll(dd)) {
            val zacatek = HRANICE.findAll(dd.substring(0, d.range.first)).lastOrNull()?.range?.last?.plus(1) ?: 0
            val veta = dd.substring(zacatek, d.range.first)
            val says = SAYS.find(veta) ?: continue
            val pary = PAR.findAll(veta.substring(0, says.range.first)).toList()
            val podmet = pary.firstOrNull() ?: continue
            if (!UVOD.matches(veta.substring(0, podmet.range.first).replaceFirst(CAS, ""))) continue

            val nejasne = pary.drop(1).any { p ->
                val slovo = Regex("""([\p{L}']+)\W*$""").find(veta.substring(0, p.range.first))?.groupValues?.get(1)?.lowercase()
                slovo !in PREDLOZKA
            }
            if (nejasne) continue
            val obsah = SbKontrolaPromptu.norm(bezJazyka(d.groupValues[1]))
            val kdo = repliky.filter { SbKontrolaPromptu.norm(it.second) == obsah }
                .map { it.first }.distinctBy { it.lowercase() }.singleOrNull() ?: continue
            val sid = idMluvcich.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value ?: continue
            val maSubjekt = podmet.groups[1] != null
            val rozsah = (zacatek + podmet.range.first)..(zacatek + podmet.range.last)

            val ostatni = vsechnyPary.filter { it.range.first !in rozsah }
            val subjekt = if (maSubjekt) subjektPro(sid, kdo, definice, ostatni) ?: continue else null
            if (podmet.groupValues[3] == sid && (!maSubjekt || podmet.groupValues[2] == subjekt)) continue
            val mezera = if (maSubjekt) podmet.groupValues[1].removePrefix("<Subject").substringAfter('>') else ""
            nahrady += rozsah to ((if (maSubjekt) "<Subject $subjekt>$mezera" else "") + "($sid)")
        }
        if (nahrady.isEmpty()) return text
        val sb = StringBuilder(dd)
        nahrady.sortedByDescending { it.first.first }.forEach { (r, s) -> sb.replace(r.first, r.last + 1, s) }
        return text.substring(0, iDd) + sb + text.substring(konec)
    }

    private fun definice(text: String, iDd: Int): List<Pair<String, String>> {
        val iSd = text.indexOf("subject_definitions:")
        if (iSd < 0 || iSd > iDd) return emptyList()
        val iSum = text.indexOf("summary:", iSd).takeIf { it in iSd..iDd } ?: iDd
        return text.substring(iSd, iSum).lines().mapNotNull { r ->
            Regex("""^\s*<Subject\s*(\d+)>""").find(r)?.let { it.groupValues[1] to r }
        }
    }

    private fun subjektPro(
        sid: String, kdo: String, definice: List<Pair<String, String>>, pary: List<MatchResult>,
    ): String? {

        val jmeno = Regex(
            """^\s*<Subject\s*\d+>\s*(?:\(S\d+\)\s*)?(?:is|=|:)\s*(?:(?:the|a|an)\s+)?${Regex.escape(kdo)}(?![\p{L}\p{N}])""",
            RegexOption.IGNORE_CASE,
        )
        definice.filter { (_, r) -> DEF_SID.find(r)?.groupValues?.get(2) == sid }.map { it.first }.distinct().singleOrNull()?.let { return it }
        definice.filter { jmeno.containsMatchIn(it.second) }.map { it.first }.distinct().singleOrNull()?.let { return it }
        return pary.filter { it.groupValues[2] == sid }.map { it.groupValues[1] }.distinct().singleOrNull()
    }

    private fun bezJazyka(t: String) = t.replace(Regex("""^\s*\[[^\]]*]\s*"""), "")

    private val SK = Regex("""\((S\d+)\)""")

    fun opravPodleJmena(text: String, idMluvcich: Map<String, String>): String {
        val jmena = idMluvcich.filterKeys { it.trim().length >= 2 && !Regex("""S\d+""").matches(it.trim()) }
        if (jmena.isEmpty() || !text.contains("(S")) return text
        val repliky = D.findAll(text).map { it.range }.toList()
        val nahrady = mutableListOf<Pair<IntRange, String>>()
        for (m in SK.findAll(text)) {
            if (repliky.any { m.range.first in it }) continue
            val pred = text.substring(0, m.range.first).trimEnd()
            val kdo = jmena.filter { (jm, _) ->
                pred.endsWith(jm.trim()) && pred.dropLast(jm.trim().length).lastOrNull()?.let { !it.isLetterOrDigit() && it != '-' } != false
            }
            val spravne = kdo.values.distinct().singleOrNull() ?: continue
            if (spravne == m.groupValues[1]) continue
            val delka = kdo.keys.maxOf { it.trim().length }
            if (pred.dropLast(delka).trimEnd().endsWith(">")) continue
            nahrady += m.range to "($spravne)"
        }
        if (nahrady.isEmpty()) return text
        val sb = StringBuilder(text)
        nahrady.sortedByDescending { it.first.first }.forEach { (r, s) -> sb.replace(r.first, r.last + 1, s) }
        return sb.toString()
    }

    private val SLOVESO = Regex(
        """\b(says|replies|answers|asks|adds|whispers|speaks|shouts|responds|continues|exclaims|calls|announces|murmurs|mutters|saying|speaking|replying)\b""",
    )

    fun doplnKotvu(text: String, usek: SbUsek, idMluvcich: Map<String, String>): String {
        if (idMluvcich.values.distinct().size < 2) return text
        val repliky = usek.panely.flatMap { SbFilmPrepis.repliky(it.repliky) }
        if (repliky.isEmpty()) return text
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val konec = KONEC_DD.map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        val dd = text.substring(iDd, konec)
        val definice = definice(text, iDd)
        val vsechnyPary = SUBJ_S.findAll(dd).toList()
        val vlozit = mutableListOf<Pair<Int, String>>()
        for (d in D.findAll(dd)) {
            val zacatek = HRANICE.findAll(dd.substring(0, d.range.first)).lastOrNull()?.range?.last?.plus(1) ?: 0
            val veta = dd.substring(zacatek, d.range.first)
            if (SK.containsMatchIn(veta)) continue
            val obsah = SbKontrolaPromptu.norm(bezJazyka(d.groupValues[1]))
            val kdo = repliky.filter { SbKontrolaPromptu.norm(it.second) == obsah }
                .map { it.first }.distinctBy { it.lowercase() }.singleOrNull() ?: continue
            val sid = idMluvcich.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value ?: continue

            val jine = idMluvcich.filter { it.value != sid && it.key.trim().length >= 2 && !Regex("""S\d+""").matches(it.key.trim()) }.keys
            if (jine.any { Regex("""(?<![\p{L}\p{N}])${Regex.escape(it.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).containsMatchIn(veta) }) continue
            val subjekty = Regex("""<Subject\s*(\d+)>""").findAll(veta).toList()
            val kam: Pair<Int, String> = when {
                subjekty.isEmpty() -> {

                    val sl = SLOVESO.findAll(veta).lastOrNull()
                    if (sl != null) (zacatek + sl.range.first) to "($sid) " else d.range.first to "($sid) "
                }
                subjekty.size == 1 -> {
                    val n = subjektPro(sid, kdo, definice, vsechnyPary) ?: continue
                    if (subjekty[0].groupValues[1] != n) continue
                    (zacatek + subjekty[0].range.last + 1) to " ($sid)"
                }
                else -> continue
            }
            vlozit += kam
        }
        if (vlozit.isEmpty()) return text
        val sb = StringBuilder(dd)
        vlozit.sortedByDescending { it.first }.forEach { (i, s) -> sb.insert(i, s) }
        return text.substring(0, iDd) + sb + text.substring(konec)
    }
}
