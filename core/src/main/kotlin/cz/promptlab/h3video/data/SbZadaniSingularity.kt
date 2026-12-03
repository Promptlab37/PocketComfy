package cz.promptlab.h3video.data

object SbZadaniSingularity {

    private val MLCENI = Regex(
        """\s*<Subject \d+>\s+(?:stays|remains|keeps)\s+silent\b[^.]*\.""",
    )

    private val SPOJKA_ZABERU = Regex(
        """Without (?:breaking stride|a cut), as the same (?:tracking )?shot continues,\s+""",
    )

    private val ZABER_BEZ_STRIHU = Regex(
        """(\[Shot \d+]\s+At \d{2}:\d{2}(?:\.\d{1,3})?,\s+)(?!the camera cuts)(a|an)\s+""",
    )

    private val SUMMARY_UVOD = Regex("""(summary:\s*\n\[[^\]\n]+]\s+)(?:A|An)\s+(?!\d+-second)""")

    fun uprav(prompt: String, usek: SbUsek, jedenZaber: Boolean): String {
        var text = MLCENI.replace(prompt, "")
        val sekundy = Math.round(usek.sekundy).toInt().coerceAtLeast(1)
        text = SUMMARY_UVOD.replaceFirst(text, "$1A $sekundy-second ")
        text = if (jedenZaber) jedenZaber(text, usek, sekundy) else vicZaberu(text, usek)
        return text
    }

    private fun jedenZaber(prompt: String, usek: SbUsek, sekundy: Int): String {
        var text = prompt
        val akce = usek.panely.any { SbNavaznost.jeRychlaAkce(it) }

        text = SPOJKA_ZABERU.replace(text, "Then ")
            .replace(Regex("""Then (?:behind|after|with|alongside|beside) (?:her|him|them|it) as (she|he|they|it) """), "Then $1 ")
        text = text.replace(" " + SbZadaniH3.JEDEN_ZABER_VETA, "").replace(" " + SbZadaniH3.JEDEN_ZABER_VETA_KLID, "")
        val druh = if (akce) "tracking shot" else "shot"
        val kotva = "A single continuous $sekundy-second seamless $druh. The camera follows <Subject 1> at matching speed and " +
            "distance, keeping <Subject 1> centered in the frame throughout the entire shot. "
        if (!text.contains(kotva)) text = text.replaceFirst(Regex("""(?m)^\[Shot 1]\s+"""), "[Shot 1] $kotva")

        text = text.replace(Regex("""(?m)^<Picture 1> is the storyboard reference[^\n]*"""),
            "<Picture 1> is the storyboard reference for [Shot 1]; its panels are successive moments along one continuous " +
                "camera path inside [Shot 1], defining the characters, the places and the route in order.")
        text = text.replace(Regex("""(?m)^<Picture 1> \(storyboard reference[^\n]*"""),
            "<Picture 1> (route storyboard for [Shot 1]): fully_preserved - the places and the order of the route follow its panels.")
        return text
    }

    private fun vicZaberu(prompt: String, usek: SbUsek): String {
        var text = ZABER_BEZ_STRIHU.replace(prompt) { m -> m.groupValues[1] + "the camera cuts to " + m.groupValues[2] + " " }

        val n = usek.panely.size
        if (n >= 2) {
            text = text.replace(Regex("""(?m)^(<Picture 1> is the storyboard reference[^\n]*?)\.?\s*$""")) { m ->
                val radek = m.groupValues[1]
                if (Regex("""maps to \[Shot""").containsMatchIn(radek)) m.value
                else radek + "; " + (1..n).joinToString(", ") { "panel ${usek.panely[it - 1].cislo} maps to [Shot $it]" } + "."
            }
        }
        return text
    }
}
