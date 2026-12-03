package cz.promptlab.h3video.data

import java.text.Normalizer

object SbZpev {

    private val NOTY = Regex("""[♪♫♬🎵🎶]""")

    val KLICE = listOf(
        "zpiv", "zazpiv", "prozpev", "pozpev", "zpevem", "zpevav", "pobruk", "zabrouk", "brouka=", "broukaj", "broukal",
        "broukani", "notuj", "zanotuj", "prozpevuj",
        "sing=", "sings", "singing", "sang=", "sung=", "croon", "humm", "hums=", "hum=",
    )

    private val ZAPOR = setOf("ne", "bez", "not", "without", "no", "never", "stops", "prestane")

    private fun bezDiakritiky(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "").lowercase()

    private val VZORY = KLICE.associateWith { k ->
        val cele = k.endsWith("=")
        Regex("""(?<![\p{L}\p{N}])""" + Regex.escape(k.removeSuffix("=")) + if (cele) """(?![\p{L}\p{N}])""" else "")
    }

    fun slovoZpevu(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val t = bezDiakritiky(text)
        return VZORY.values.any { v ->
            v.findAll(t).any { m ->
                val pred = t.substring(0, m.range.first).trimEnd().split(Regex("""[^\p{L}]+""")).lastOrNull { it.isNotEmpty() }
                pred == null || pred !in ZAPOR
            }
        }
    }

    fun jeZpev(podani: String?, text: String?): Boolean =
        (text != null && NOTY.containsMatchIn(text)) || (podani != null && NOTY.containsMatchIn(podani)) || slovoZpevu(podani)

    fun bezNot(text: String): String = NOTY.replace(text, " ").replace(Regex("""\s{2,}"""), " ").trim()

    fun textProHiggs(text: String, zpev: Boolean): String {
        val t = bezNot(text)
        if (!zpev) return t
        return t.replace(Regex("""\s*(…|\.{3})\s*(?=\S)"""), ", ")
            .replace(Regex("""\s*(…|\.{3})\s*$"""), "")
            .replace(Regex(""",\s*,"""), ",").trim()
    }

    fun podaniBezZpevu(podani: String): String {
        val slova = podani.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val zbyle = slova.filter { !slovoZpevu(it.trim(',', '.', ';', ':')) }
        return zbyle.joinToString(" ").trim().trim(',', ';', ':').trim()
    }

    private val D_BLOK = Regex("""<d>\s*\[[^\]]*]\s*(.*?)</d>""", RegexOption.DOT_MATCHES_ALL)
    private val SLOVESO = Regex("""\b(says|said|speaks|spoken|talks|hums|murmurs|mutters|whispers|recites)\b""", RegexOption.IGNORE_CASE)
    private val MLUVENI = Regex("""\b(speaking|talking|humming|murmuring|muttering|reciting)\b""", RegexOption.IGNORE_CASE)

    private val ZAVRENA_USTA = Regex(
        """,?\s*(?:and\s+)?(?:with\s+(?:his|her|their)?\s*(?:closed|pursed|sealed|shut)\s+(?:lips|mouth)|(?:lips|mouth)\s+(?:closed|pressed together|shut)|closed[- ]mouth(?:ed)?)""",
        RegexOption.IGNORE_CASE,
    )

    private val JAKO_MLUVCI = Regex("""\b[Ss]peaking as (?:a|an|the) [^<.]{0,120}?\b(?:voice|pace)\b\s*,?\s*""")
    private val JAKO_SUBJEKT = Regex("""\b[Ss]peaking as (<Subject \d+>(?:\s*\(S\d+\))?)\s*,?\s*""")
    private val TEMPO_MLUVY =Regex(""",?\s*speaking at (?:a|an) (?:lively|natural|calm|steady)[^<.]*?pace\b,?""", RegexOption.IGNORE_CASE)

    fun bezPopisuMluvy(pred: String): String {
        var nove = JAKO_MLUVCI.replace(pred, "")
        nove = TEMPO_MLUVY.replace(nove, "")
        if (nove == pred) return pred

        val zacatek = nove.indexOfFirst { !it.isWhitespace() }
        if (zacatek >= 0 && nove[zacatek] == ',') nove = nove.substring(0, zacatek) + nove.substring(zacatek + 1).trimStart()
        nove = nove.replace(Regex(""" {2,}"""), " ").replace(" ,", ",").replace(Regex(""",\s*,"""), ",")
        val prvni = nove.indexOfFirst { !it.isWhitespace() }
        if (prvni >= 0 && pred.trimStart().firstOrNull()?.isUpperCase() == true && nove[prvni].isLowerCase())
            nove = nove.substring(0, prvni) + nove[prvni].uppercaseChar() + nove.substring(prvni + 1)
        return nove
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    const val ZPEV_H3 = "sings the words as a light melodic hum"

    private const val ZPEV_H3_597 = "sings softly to a light, easy melody"

    fun uprav(prompt: String, zpivane: Collection<String>): String {
        if (zpivane.isEmpty()) return prompt
        val hledane = zpivane.map { norm(bezNot(it)) }.filter { it.isNotEmpty() }.toSet()
        var text = prompt.replace(ZPEV_H3_597, ZPEV_H3)
        val zacatekPopisu = text.indexOf("detailed_description:").coerceAtLeast(0)
        D_BLOK.findAll(text).filter { it.range.first >= zacatekPopisu && norm(it.groupValues[1]) in hledane }
            .toList().asReversed().forEach { m ->
                val zacatekVety = maxOf(
                    text.lastIndexOf('.', m.range.first - 1), text.lastIndexOf('\n', m.range.first - 1),
                    text.lastIndexOf("</d>", m.range.first - 1).let { if (it < 0) -1 else it + 3 },
                ) + 1
                val pred = text.substring(zacatekVety, m.range.first)
                var nove = bezPopisuMluvy(pred)

                nove = JAKO_SUBJEKT.replace(nove) { m -> m.groupValues[1] + " sings, " }
                nove = ZAVRENA_USTA.replace(nove, "")
                nove = SLOVESO.replace(nove) { "sings" }
                nove = MLUVENI.replace(nove) { "singing" }
                if (!Regex("""\bsing""", RegexOption.IGNORE_CASE).containsMatchIn(nove)) {
                    nove = nove.trimEnd().trimEnd(',') + (if (nove.isBlank()) "" else ", ") + "sings "
                }
                nove = nove.replace(Regex(""" {2,}"""), " ").replace(" ,", ",").replace(Regex(""",\s*,"""), ",")

                val prvni = nove.indexOfFirst { !it.isWhitespace() }
                if (prvni >= 0 && pred.trimStart().firstOrNull()?.isUpperCase() == true && nove[prvni].isLowerCase())
                    nove = nove.substring(0, prvni) + nove[prvni].uppercaseChar() + nove.substring(prvni + 1)

                if (!nove.contains("melod", ignoreCase = true))
                    nove = Regex("""\bsings\b""", RegexOption.IGNORE_CASE).replaceFirst(nove, ZPEV_H3)
                if (nove.trimEnd().endsWith(" hum") || nove.trimEnd().endsWith("melody")) nove = nove.trimEnd() + ", "

                Regex("""\(S\d+\)""").findAll(nove).groupBy { it.value }.values.filter { it.size > 1 }.forEach { opak ->
                    opak.drop(1).asReversed().forEach { m ->
                        nove = nove.removeRange(m.range).replace(Regex(""",\s*,"""), ",").replace(Regex(""" {2,}"""), " ")
                    }
                }
                text = text.substring(0, zacatekVety) + nove + text.substring(m.range.first)
            }

        return text
    }
}
