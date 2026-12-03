package cz.promptlab.h3video.data

import kotlin.math.abs

object SbShodaPanelu {

    const val TOLERANCE_S = 0.05

    private val D = Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)
    private val AT = Regex("""\bAt\s+(\d{1,2}):(\d{2}(?:\.\d+)?)(?!\d)""")
    private val ZNACKY = Regex("""<(?:Subject|Picture|Audio|Video)\s*\d+>|\[Shot\s*\d+]|\(S\d+\)""")
    private val KONEC_DD = listOf("overall_soundscape", "non_diegetic_music")
    private val CESKA_PISMENA = Regex("[ěščřžýáíéůúťďň]")
    private val ANGL_SPOJKY = setOf("the", "and", "in", "on", "at", "of", "with", "his", "her", "he", "she", "from", "for", "is", "are")

    fun cesky(popis: String): Boolean {
        val w = popis.split(Regex("""[^\p{L}]+""")).filter { it.isNotEmpty() }
        val ceskaSlova = w.count { it[0].isLowerCase() && CESKA_PISMENA.containsMatchIn(it) }
        val angl = w.count { it.lowercase() in ANGL_SPOJKY }
        return ceskaSlova >= 1 && angl < 2
    }

    fun zabery(prompt: String): List<Pair<Int, String>>? {
        val iDd = prompt.indexOf("detailed_description:")
        if (iDd < 0) return null
        val konec = KONEC_DD.map { prompt.indexOf("$it:", iDd) }.filter { it > 0 }.minOrNull() ?: prompt.length
        val dd = prompt.substring(iDd, konec)
        val znacky = SbZnackaZaberu.ZNACKA.findAll(dd).toList()
        return znacky.mapIndexed { i, m ->
            m.groupValues[1].toInt() to dd.substring(m.range.last + 1, znacky.getOrNull(i + 1)?.range?.first ?: dd.length).trim()
        }
    }

    fun zkontroluj(prompt: String, u: SbUsek, k: Int = 0): List<String> {
        val pre = t("Úsek %d").format(k + 1) + ": "
        val panely = u.panely
        if (panely.isEmpty()) return emptyList()
        val zab = zabery(prompt) ?: return listOf(pre + t("prompt nemá popis záběrů."))
        fun pan(i: Int) = panely.getOrNull(i)?.cislo ?: (i + 1)
        val chyby = mutableListOf<String>()
        if (zab.size > panely.size) chyby += pre + t("záběr navíc — %d záběrů na %d panelů.").format(zab.size, panely.size)
        if (zab.size < panely.size) (zab.size until panely.size).forEach { chyby += pre + t("chybí panel %d.").format(pan(it)) }
        if (zab.map { it.first } != (1..zab.size).toList()) chyby += pre + t("záběry nejsou očíslované popořadě (%s).").format(zab.joinToString(", ") { "${it.first}" })

        var zacatek = 0.0
        zab.forEachIndexed { i, (_, text) ->
            if (i >= panely.size) return@forEachIndexed
            val m = AT.find(text.take(120))
            val cas = m?.let { it.groupValues[1].toDouble() * 60 + it.groupValues[2].toDouble() }
            when {
                i == 0 && cas != null && abs(cas) > TOLERANCE_S ->
                    chyby += pre + t("záběr 1 (panel %d) má začínat v 00:00.000, začíná v %s.").format(pan(0), SbVynuceni.cas(cas))
                i > 0 && cas == null ->
                    chyby += pre + t("záběr %d (panel %d) nemá čas střihu, má začínat v %s.").format(i + 1, pan(i), SbVynuceni.cas(zacatek))
                i > 0 && abs(cas!! - zacatek) > TOLERANCE_S ->
                    chyby += pre + t("záběr %d (panel %d) začíná v %s, má začínat v %s.").format(i + 1, pan(i), SbVynuceni.cas(cas), SbVynuceni.cas(zacatek))
            }
            zacatek += panely[i].sekundy
        }

        if (zab.size == panely.size && panely.size >= 2) chyby += obsah(zab.map { it.second }, panely).map { pre + it }
        return chyby
    }

    private fun cizi(skore: Array<DoubleArray>, velikosti: List<Int>, i: Int, j: Int): Boolean {
        val vlastni = skore[i][i]
        val jiny = skore[i][j]

        if (vlastni < 0 || jiny < 0) return false

        val spolecnych = Math.round(jiny * velikosti[j]).toInt()
        return spolecnych >= 3 && jiny >= 0.4 && jiny >= vlastni + 0.25 && jiny >= 2 * vlastni
    }

    private fun obsah(zabery: List<String>, panely: List<SbPanel>): List<String> {
        val skore = podobnost(zabery, panely.map { it.popis }) ?: return emptyList()
        val velikosti = rozlisujici(panely.map { it.popis }).map { it.size }
        val n = panely.size

        val ukazuje = IntArray(n) { i ->
            (0 until n).filter { it != i && cizi(skore, velikosti, i, it) }.maxByOrNull { skore[i][it] } ?: i
        }
        if (ukazuje.withIndex().all { it.index == it.value }) return emptyList()

        fun stejne(a: Int, b: Int) = panely[a].cislo == panely[b].cislo
        val out = mutableListOf<String>()
        ukazuje.forEachIndexed { i, j ->
            if (j != i && !stejne(i, j)) out += t("záběr %d ukazuje panel %d místo panelu %d.").format(i + 1, panely[j].cislo, panely[i].cislo)
        }
        if (out.isEmpty()) return emptyList()
        val ukazane = ukazuje.map { panely[it].cislo }
        val chybi = panely.map { it.cislo }.distinct().filter { it !in ukazane }
        chybi.forEach { out += t("chybí panel %d.").format(it) }
        if (chybi.isEmpty() && ukazane.distinct().size == ukazane.size) out += t("panely jsou v jiném pořadí (%s).").format(ukazane.joinToString(", "))
        ukazane.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.forEach { out += t("panel %d je v promptu dvakrát.").format(it) }
        return out
    }

    fun podobnost(zabery: List<String>, popisy: List<String>): Array<DoubleArray>? {
        val rozlisujici = rozlisujici(popisy)
        if (rozlisujici.none { it.size >= 3 }) return null
        val z = zabery.map { slova(it) }

        val cesky = popisy.map { cesky(it) }
        return Array(z.size) { i ->
            DoubleArray(rozlisujici.size) { j ->
                val r = rozlisujici[j]
                if (r.size < 3 || cesky[j]) -1.0 else (r intersect z[i]).size.toDouble() / r.size
            }
        }
    }

    private fun rozlisujici(popisy: List<String>): List<Set<String>> {
        val p = popisy.map { slova(it) }
        val vsude = if (p.size >= 2) p.reduce { a, b -> a intersect b } else emptySet()
        return p.map { it - vsude }
    }

    private val STOP = setOf(
        "the", "and", "with", "from", "into", "onto", "over", "under", "their", "they", "them", "then", "there",
        "this", "that", "these", "those", "while", "when", "where", "which", "what", "who", "whose", "his", "her",
        "hers", "its", "for", "are", "was", "were", "been", "being", "have", "has", "had", "not", "but", "all",
        "each", "other", "another", "some", "more", "most", "very", "just", "also", "still", "only", "both",
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "him", "she", "you", "your",
        "out", "off", "back", "front", "behind", "toward", "towards", "around", "across", "through", "after",
        "before", "again", "once", "same", "such", "than", "too", "can", "will", "would", "should", "could",
        "about", "above", "below", "between", "down", "near", "next", "left", "right", "side", "sides",

        "shot", "shots", "camera", "frame", "frames", "framing", "view", "medium", "close", "closeup", "wide",
        "static", "steady", "stays", "remains", "keeps", "holds", "cut", "cuts", "lens", "angle", "scene",
        "subject", "picture", "storyboard", "panel", "background", "foreground", "light", "soft", "clear",
        "slow", "slowly", "quick", "quickly", "fast", "gentle", "gently", "full", "focus", "visible", "show",
        "shows", "shown", "reveal", "reveals", "appear", "appears", "begin", "begins", "start", "starts",
        "continue", "continues", "says", "speaks", "silent", "silence", "nobody", "everyone", "line", "lines",
        "mood", "sound", "title", "voice", "expression", "face", "look", "looks", "looking",
    )

    fun slova(text: String): Set<String> =
        ZNACKY.replace(D.replace(text, " "), " ").replace(AT, " ").lowercase()
            .split(Regex("""[^\p{L}\p{N}]+""")).asSequence()
            .filter { it.length >= 3 && it !in STOP && it.any(Char::isLetter) }
            .map { kmen(it) }.filter { it.length >= 3 && it !in STOP }.toSet()

    private fun kmen(w0: String): String {
        var w = w0
        w = when {
            w.endsWith("ing") && w.length > 5 -> w.dropLast(3)
            w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
            w.endsWith("ed") && w.length > 4 -> w.dropLast(2)
            w.endsWith("es") && w.length > 4 && (w.endsWith("shes") || w.endsWith("ches") || w.endsWith("xes") || w.endsWith("sses")) -> w.dropLast(2)
            w.endsWith("s") && !w.endsWith("ss") && w.length > 3 -> w.dropLast(1)
            else -> w
        }
        if (w.endsWith("ly") && w.length > 5) w = w.dropLast(2)
        return w.take(6)
    }
}
