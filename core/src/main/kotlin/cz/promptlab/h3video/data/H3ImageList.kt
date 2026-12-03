package cz.promptlab.h3video.data

object H3ImageList {

    private val CISLOVKY = listOf(
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
    )
    private val RADOVE = listOf(
        "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth",
        "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth",
    )

    fun platno(panely: H3ImagePanely, tvar: H3ImageTvar): Pair<Int, Int> {
        val mpx = panely.pocet.coerceIn(9, 16).toDouble()
        return H3ImageRozmery.spocitej((panely.sloupcu * tvar.w).toDouble(), (panely.radku * tvar.h).toDouble(), mpx)
    }

    fun zadaniNavrhu(dej: String, panely: H3ImagePanely): String =
        SbList.zadaniNavrhu(dej, SbFilmPlan.DELKA_AUTO, pocetFotek = 0, policek = panely.pocet)

    fun maxTokenu(panely: H3ImagePanely): Int = (900 + 160 * panely.pocet).coerceAtMost(4096)

    data class Navrh(val zabery: List<SbPrecteny>, val vzhled: Map<String, String>, val misto: String)

    fun precti(text: String, panely: H3ImagePanely): Navrh? {
        val spojeny = SbFilmPlan.spojRozdeleneRepliky(SbList.spojPoleNavrhu(text))
        val cteni = SbFilmPlan.precti(spojeny)
        val zabery = cteni.panely.sortedBy { it.cislo }
        if (zabery.size != panely.pocet) return null
        return Navrh(zabery, cteni.vzhled, SbList.misto(spojeny))
    }

    private fun veta(s: String): String = s.trim().trimEnd('.', ' ', ';', ',')

    fun prompt(n: Navrh, panely: H3ImagePanely, tvar: H3ImageTvar): String {
        require(n.zabery.size == panely.pocet) { "list má ${panely.pocet} políček, záběrů je ${n.zabery.size}" }
        val pocet = CISLOVKY[panely.pocet - 1]
        val b = StringBuilder()
        b.append("A storyboard sheet made of a grid of $pocet equal ${tvar.slovy} film stills in ")
            .append(CISLOVKY[panely.radku - 1]).append(" rows and ").append(CISLOVKY[panely.sloupcu - 1])
            .append(" columns, separated by thin straight black gutters, read from left to right and top to bottom. ")
            .append("All $pocet stills are photorealistic frames from one continuous film scene, shot on a 35 mm cinema ")
            .append("camera with natural lighting.")
        val misto = veta(n.misto)
        if (misto.isNotEmpty()) b.append("\n\nThe place is the same in every still: ").append(misto).append(".")
        val lide = n.vzhled.entries.filter { it.key.isNotBlank() }
        if (lide.isNotEmpty()) {
            b.append("\n\nThe people are the same in every still.")
            lide.forEach { (jmeno, vzhled) ->
                b.append(" ").append(jmeno.trim())
                val v = veta(vzhled)
                if (v.isNotEmpty()) b.append(" is ").append(v)
                b.append(".")
            }
            b.append(" Each person keeps the same face, hair and clothes through the whole scene, and every person is ")
                .append("shown with a natural pose and a whole, clearly readable body.")
        } else {
            b.append("\n\nEvery person keeps the same face, hair and clothes through the whole scene.")
        }
        b.append("\n")
        n.zabery.forEachIndexed { i, z ->
            val velikost = veta(z.typ).lowercase()
            b.append("\nIn the ${RADOVE[i]} still: ")
            if (velikost.isNotEmpty() && velikost != "none") b.append("a $velikost shot. ")
            b.append(veta(SbFilmPlan.slangDoAnglictiny(z.popis))).append(".")

            val mluvci = SbFilmPrepis.repliky(z.repliky).map { it.first.trim() }.filter { it.isNotEmpty() }.distinct()
            if (mluvci.isNotEmpty()) b.append(" ").append(mluvci.joinToString(" and "))
                .append(if (mluvci.size > 1) " face" else " faces").append(" the camera.")
        }
        b.append("\n\nReal materials and textures, natural skin and consistent colour grading. ")
            .append("No text, no letters, no numbers, no captions anywhere on the sheet.")
        return b.toString()
    }
}
