package cz.promptlab.h3video.data

data class SbNalez(

    val cislo: Int,
    val text: String,
)

object SbFilmKontrola {

    fun nalezyBrani(s: SbFilmScene): Boolean = s.nalezy.isNotEmpty() && !sbPripraveno(s)

    private val PODIVNE = Regex("""[^\p{L}\p{N}\s.,!?…:;'"„“”‚‘’«»()\-–—/%&+*]""")

    fun storyboard(
        cele: List<SbPrecteny>,
        radky: Map<Int, String>,
        radku: Int?,
        sloupcu: Int?,
        poRadcich: Boolean,
        panely: List<SbPanel>,
    ): List<SbNalez> {
        val out = mutableListOf<SbNalez>()
        if (radku != null && sloupcu != null && radku > 0 && sloupcu > 0) {
            val n = cele.size
            if (n > radku * sloupcu || n <= (radku - 1) * sloupcu) {
                out += SbNalez(0, t("Přečteno %d panelů, mřížka je %d × %d.").format(n, radku, sloupcu))
            }
        }

        val sousedni = { c: Int -> radky.filterKeys { it != c }.values.flatMap { SbFilmPrepis.repliky(it) }.map { norm(it.second) } }
        cele.forEach { p ->
            val zCelku = SbFilmPrepis.repliky(p.repliky)
            if (zCelku.isEmpty() || !poRadcich) return@forEach
            val r = radky[p.cislo]
            when {

                r == null -> out += SbNalez(p.cislo, t("Replika neověřena"))

                r.isBlank() && zCelku.any { norm(it.second) !in sousedni(p.cislo) } ->
                    out += SbNalez(p.cislo, t("Replika nejistá"))
            }
        }
        panely.forEach { p ->
            val repl = SbFilmPrepis.repliky(p.repliky)
            if (repl.any { PODIVNE.containsMatchIn(it.second) || it.second.contains('�') })
                out += SbNalez(p.cislo, t("Replika má podivné znaky"))
            val rec = SbFilmPlan.delkaReci(p.repliky)
            if (rec != null && rec > SbFilmPlan.MAX_PANEL_S)
                out += SbNalez(p.cislo, t("Replika je na panel moc dlouhá"))
        }
        return out.distinct()
    }

    fun scenar(panelyObrazku: Int, oken: Int): List<SbNalez> =
        if (panelyObrazku > 0 && oken > 0 && panelyObrazku != oken)
            listOf(SbNalez(0, t("Scénář má %d oken, storyboard %d panelů.").format(oken, panelyObrazku)))
        else emptyList()

    private fun norm(t: String) = t.lowercase().replace(Regex("""[„“”"«»‚‘’'.,!?…]"""), "").replace(Regex("""\s+"""), " ").trim()
}
