package cz.promptlab.h3video.data

object SbBezListu {

    const val MAX_PANELU = 3

    fun plati(s: SbFilmScene): Boolean {
        if (!s.seStoryboardem || s.panely.isEmpty() || s.panely.size > MAX_PANELU) return false
        return mluvciMajiFotky(s)
    }

    fun mluvciMajiFotky(s: SbFilmScene): Boolean {
        val mluvci = s.panely.flatMap { p -> SbFilmPrepis.repliky(p.repliky).map { it.first.trim() } }
            .filter { it.isNotBlank() && !SbFilmPrepis.jeVypravec(it) }
            .map { KnihovnaPostav.norm(it) }.toSet()
        if (mluvci.isEmpty()) return false
        val sFotkou = SbKnihovnaFilm.fotky(s).mapNotNull { it.jmeno?.let(KnihovnaPostav::norm) }.toSet()
        return mluvci.all { it in sFotkou }
    }

    private val PIC = Regex("""<Picture\s+(\d+)>""")
    private val PIC1 = Regex("""<Picture\s+1>""")

    fun uprav(text: String): String {
        val radky = text.lines().mapNotNull { radek ->
            if (!PIC1.containsMatchIn(radek)) return@mapNotNull radek
            val vety = radek.split(Regex("""(?<=[.!?])\s+""")).filterNot { PIC1.containsMatchIn(it) }
            vety.joinToString(" ").trim().takeIf { it.isNotEmpty() }
        }
        return radky.joinToString("\n").replace(PIC) { m ->
            val n = m.groupValues[1].toInt()
            if (n >= 2) "<Picture ${n - 1}>" else m.value
        }
    }
}
