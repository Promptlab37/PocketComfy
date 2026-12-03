package cz.promptlab.h3video.data

object SbTempo {
    const val MAX_TICHY_PRESUN_S = 3.0
    const val MAX_BLOK_PRESUNU_S = 4.5
    const val MAX_DOZNENI_KONCE_S = 7.0

    private val PRESUN = Regex(
        """(?<!\p{L})(běží|běžel\p{L}*|běžet|utíká\p{L}*|utekl\p{L}*|prchá\p{L}*|spěchá\p{L}*|kráčí|kráčel\p{L}*|""" +
            """stoupá|vybíhá\p{L}*|vyběhne|vyběh\p{L}*|přebíhá\p{L}*|sbíhá\p{L}*|seběhne|rozbíhá\p{L}*|rozběhne\p{L}*|""" +
            """jde(?!\s+o\s)|jdou(?!\s+o\s)|šla|přechází|runs?|running|sprints?|sprinting|walks?|walking|climbs?|climbing|""" +
            """hurries|hurrying|rushes|rushing)(?!\p{L})""",
        RegexOption.IGNORE_CASE,
    )
    private val DRZI = Regex(
        """(?<!\p{L})(pauz\p{L}*|ticho|mlčí|mlčky|zírá|reakce|reakcí|pointa|pointou|dlouze|váhá|detail|detailu|silence|stares?|staring|reaction|close-up)(?!\p{L})""",
        RegexOption.IGNORE_CASE,
    )

    fun jePresun(p: SbPanel): Boolean {
        if (SbFilmPrepis.repliky(p.repliky).isNotEmpty()) return false
        return PRESUN.containsMatchIn(p.popis) && !DRZI.containsMatchIn(p.popis)
    }

    fun tichePresuny(panely: List<SbPanel>, delka: (SbPanel) -> Double): Map<Int, Double> {
        val ven = mutableMapOf<Int, Double>()
        var i = 0
        while (i < panely.size) {
            if (!jePresun(panely[i])) {
                i++
                continue
            }
            var j = i
            while (j + 1 < panely.size && jePresun(panely[j + 1])) j++
            val blok = panely.subList(i, j + 1)
            val strop = blok.map { minOf(delka(it), MAX_TICHY_PRESUN_S) }
            val soucet = strop.sum()
            val k = if (soucet > MAX_BLOK_PRESUNU_S) MAX_BLOK_PRESUNU_S / soucet else 1.0
            blok.forEachIndexed { n, p ->
                val nova = maxOf(strop[n] * k, minOf(delka(p), SbDialogy.MIN_ZABER_S))
                if (nova < delka(p)) ven[p.cislo] = nova
            }
            i = j + 1
        }

        panely.lastOrNull()?.let { p ->
            if (panely.size > 1 && SbFilmPrepis.repliky(p.repliky).isEmpty() && !DRZI.containsMatchIn(p.popis) && delka(p) > MAX_DOZNENI_KONCE_S)
                ven[p.cislo] = MAX_DOZNENI_KONCE_S
        }
        return ven
    }
}
