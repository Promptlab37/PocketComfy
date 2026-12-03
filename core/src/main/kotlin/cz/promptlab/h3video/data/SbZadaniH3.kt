package cz.promptlab.h3video.data

object SbZadaniH3 {

    fun uprav(prompt: String, usek: SbUsek, jedenZaber: Boolean = false): String {
        val navaz = SbNavaznost.pokracovani(usek.panely, jedenZaber)
        val akce = usek.panely.any { SbNavaznost.jeRychlaAkce(it) }
        var text = SbNavaznost.sloucit(prompt, navaz, usek.panely.map { SbNavaznost.pohyb(it, jedenZaber, akce) }, jedenZaber, akce)

        if (jedenZaber) {
            if (akce) text = STATICKA_KAMERA.replace(text, "The camera follows the action in one continuous move")

            val k = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it) }.filter { it > 0 }.minOrNull()
            val veta = if (akce) JEDEN_ZABER_VETA else JEDEN_ZABER_VETA_KLID
            if (k != null && !text.contains(veta)) text = text.substring(0, k).trimEnd() + " " + veta + "\n\n" + text.substring(k)
        }
        val zpivane = usek.panely.flatMap { SbFilmPrepis.zpivaneRepliky(it) }
        text = SbZpev.uprav(text, zpivane)
        text = ustalProstredi(text)
        text = bezKonceZaberu(text)
        return text
    }

    fun bezKonceZaberu(text: String): String {

        fun cisti(kus: String) = KONEC_ZABERU.replace(kus, "")
            .replace(VISICI_CARKA) { m ->
                val pred = m.groupValues[1]
                (if (pred.isEmpty()) "" else pred.trimEnd() + " ") + m.groupValues[2].uppercase()
            }
        val sb = StringBuilder()
        var od = 0
        D_BLOK.findAll(text).forEach { m ->
            sb.append(cisti(text.substring(od, m.range.first))).append(m.value)
            od = m.range.last + 1
        }
        sb.append(cisti(text.substring(od)))
        return sb.toString()
    }

    private val KONEC_ZABERU = Regex(
        """(?i),?[ \t]*\b(?:(?:until|till)[ \t]+(?:the[ \t]+)?(?:(?:very[ \t]+)?end[ \t]+of[ \t]+(?:the|this)[ \t]+shot|shot[ \t]+ends|cut)""" +
            """|(?:as|when)[ \t]+(?:the[ \t]+)?(?:(?:very[ \t]+)?end[ \t]+of[ \t]+(?:the|this)[ \t]+shot|shot[ \t]+ends))\b""",
    )
    private val VISICI_CARKA = Regex("""(^|[.!?]\s*|\n\s*),\s*(\p{Ll})""")
    private val D_BLOK = Regex("""(?s)<d>.*?</d>""")

    const val JEDEN_ZABER_VETA = "One continuous tracking shot."

    const val JEDEN_ZABER_VETA_KLID = "One continuous shot."

    private val STATICKA_KAMERA = Regex(
        """\b[Tt]he camera (?:stays|remains|is|holds) (?:completely |fully )?(?:static|still|fixed|locked(?: off)?|stationary)\b""",
    )

    const val PROSTREDI = "The ambience of the setting continues at an even level through every shot, " +
        "under each line and up to the final frame."

    private val ZTISENI = Regex(
        """\b(?:returns?|drops?|falls?|fades?|settles?)\s+(?:back\s+)?(?:to|into)\s+(?:a\s+)?(?:quieter|quiet|soft|softer|near[- ]silent|silent|hushed)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val ZTISENI2 = Regex("""\b(?:fades?\s+(?:out|away)|goes\s+quiet|falls\s+silent|dies\s+down)\b""", RegexOption.IGNORE_CASE)

    fun ustalProstredi(prompt: String): String {
        val i = prompt.indexOf("overall_soundscape:")
        if (i < 0) return prompt
        val konec = prompt.indexOf("non_diegetic_music:", i).let { if (it < 0) prompt.length else it }
        val pole = prompt.substring(i, konec)
        val obsah = pole.removePrefix("overall_soundscape:").trim()
        if (obsah.isEmpty() || obsah.equals("N/A", ignoreCase = true) ||
            Regex("""\bsilen(?:ce|t)\s+throughout\b""", RegexOption.IGNORE_CASE).containsMatchIn(obsah) ||
            obsah.contains(PROSTREDI)
        ) return prompt
        var novy = ZTISENI.replace(obsah) { "keeps the same" }
        novy = ZTISENI2.replace(novy) { "continues steadily" }
        novy = novy.trimEnd()
        if (!novy.endsWith(".")) novy += "."
        novy += " " + PROSTREDI
        val zaPolem = pole.substring(pole.trimEnd().length)
        return prompt.substring(0, i) + "overall_soundscape:\n" + novy + zaPolem + prompt.substring(konec)
    }
}
