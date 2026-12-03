package cz.promptlab.h3video.data

object SbNavaznost {

    private const val STEJNY_POKRACUJE =
        """(?:stejn(?:ý|á|é|y|a|e)|tentýž|tentyz|táž|taz|totéž|totez|týž|tyz)\s+(?:\p{L}+\s+){0,2}?""" +
            """(?:celek|polocelek|detail|polodetail|záběr|zaber|scéna|scena|místo|misto|prostředí|prostredi|pohled|""" +
            """výřez|vyrez|plán|plan|kompozice)\s+(?:plynule\s+|dál\s+|dal\s+|nadále\s+|nadale\s+)?""" +
            """(?:pokračuje|pokracuje)(?![\p{L}\p{N}])"""

    private val STEJNY_POKRACUJE_NA_ZACATKU = Regex("""(?iu)^\s*$STEJNY_POKRACUJE""")
    private val STEJNY_POKRACUJE_VE_VETE = Regex("""(?iu)(?<![\p{L}])$STEJNY_POKRACUJE""")

    private enum class Velikost { POLODETAIL, DETAIL, POLOCELEK, CELEK }

    private val VELIKOSTI = listOf(
        Velikost.POLODETAIL to Regex("""(?iu)(?<![\p{L}])(polodetail\p{L}*|medium\s+close-?ups?)(?![\p{L}])"""),

        Velikost.DETAIL to Regex("""(?iu)(?<![\p{L}-])(detail(?:u|em|y|ů|ech)?|velk\p{L}*\s+detail\p{L}*|close-?ups?|closeups?)(?![\p{L}])"""),
        Velikost.POLOCELEK to Regex(
            """(?iu)(?<![\p{L}])(polocel(?:ek|ku|kem|ky)|středn\p{L}*\s+(?:záběr\p{L}*|plán\p{L}*)|medium(?:\s+wide)?\s+shots?|medium(?=\s*(?:[.,:;—–-]|$)))(?![\p{L}])""",
        ),
        Velikost.CELEK to Regex("""(?iu)(?<![\p{L}-])(cel(?:ek|ku|ky)|wide\s+shots?|long\s+shots?|establishing\s+shots?|wide(?=\s*(?:[.,:;—–-]|$)))(?![\p{L}])"""),
    )

    private fun velikost(text: String): Velikost? {
        var zbytek = text

        VELIKOSTI.forEach { (v, r) ->
            if (r.containsMatchIn(zbytek)) return v
            zbytek = r.replace(zbytek, " ")
        }
        return null
    }

    private fun stejnyPokracujeSNovouVelikosti(prvni: String, predchoziPopis: String?, predchoziTyp: String = ""): Boolean {
        val m = STEJNY_POKRACUJE_VE_VETE.find(prvni) ?: return false
        val nova = velikost(prvni.removeRange(m.range)) ?: return false
        val stara = predchoziPopis?.let { velikost(prvniVeta(it)) ?: velikost(predchoziTyp) }
        return nova != stara
    }

    private val NOVY_ZABER = Regex(
        """^\s*(?:úvodní|uvodni|opening|establishing|detail|close-?up|extreme close-?up|celek|wide shot|""" +
            """mezitím|mezitim|meanwhile|later|později|pozdeji|o den později|next day|cut to|střih|strih|""" +

            """insert|flashback|venku|outside|exterior|interiér|interior|reverse shot)\b""",
        RegexOption.IGNORE_CASE,
    )

    private val ODJEZD = Regex(
        """\b(?:(?:the\s+)?(?:shot|frame|view|camera)\s+(?:widens|pulls back|pulls out|zooms out|dollies out|eases back)|""" +
            """widens to reveal|pulls back to reveal|""" +
            """záběr\s+se\s+(?:rozšíří|rozšiřuje|oddálí|oddaluje)|zaber\s+se\s+(?:rozsiri|rozsiruje|oddali|oddaluje)|""" +
            """kamera\s+(?:odjede|odjíždí|odjizdi|couvne|se\s+oddálí|se\s+oddali))""",
        RegexOption.IGNORE_CASE,
    )
    private val NAJEZD = Regex(
        """\b(?:(?:the\s+)?(?:shot|frame|view|camera)\s+(?:tightens|pushes in|zooms in|moves in|dollies in|closes in)|""" +
            """záběr\s+se\s+(?:přiblíží|přibližuje|zúží)|zaber\s+se\s+(?:priblizi|priblizuje|zuzi)|""" +
            """kamera\s+(?:najede|najíždí|najizdi|se\s+přiblíží|se\s+priblizi))""",
        RegexOption.IGNORE_CASE,
    )

    private val PROMENA = Regex(
        """(?:\b(?:za\s+(?:ním|ní|nimi|nim|ni)|v\s+pozadí|v\s+pozadi|kolem\s+(?:něj|nej|ní|ni))\s+se\s+(?:objeví|objevují|objevi|objevuji|vynoří|vynori)|""" +
            """\bse\s+objeví\s+za\s+(?:ním|ní)|\bodhalí\s+se\b|\bodhali\s+se\b|\bodkryje\s+se\b|""" +
            """\bappears?\s+behind\s+(?:him|her|them)\b|\bbehind\s+(?:him|her|them)\b[^.]{0,80}\bappear|""" +
            """\b(?:are|is)\s+revealed\b|^\s*(?:gradace|gradation)\b|\bescalat|\bstupňuje\s+se\b|""" +
            """\bin the same (?:shot|take)\b|\bone continuous (?:shot|take)\b|\bplynule\s+(?:pokračuje|navazuje)\b|\bv\s+jednom\s+záběru\b|""" +

            """(?<![\p{L}])$STEJNY_POKRACUJE)""",
        RegexOption.IGNORE_CASE,
    )

    private val KAMERA_NAVAZUJE = Regex(
        """(?iu)(?<![\p{L}])(?:(?:odjezd|odjezdem|nájezd|nájezdem|najezd|najezdem|oddálení|oddaleni|přiblížení|priblizeni)\s+kamery|""" +
            """kamera\s+(?:\p{L}+\s+){0,2}?(?:odhalí|odhali)|camera\s+(?:\p{L}+\s+){0,2}?reveals?|""" +

            """^\s*bez\s+(?:střihu|strihu)|^\s*without\s+a\s+cut)(?![\p{L}])""",
    )

    private const val ZABER_JEDNOTNE = """(záběr|zaber)(u|em|e)?"""

    private const val STRIH_JEN_MISTNE =
        """(?!\s+(uprostřed|během|uvnitř|při|v\s+replik|v\s+dialog|ve\s+větě|ve\s+větách|mezi\s+slov))"""

    private val JEDEN_ZABER = Regex(

        """(?iu)(?<![\p{L}])(jeden|jedn(?:om|ím|im|ého|eho|é|e|á|a|u|ou|ým|ym)|jedin\p{L}*)\s+((\p{L}+(?:ý|á|é|ém|ým|ého|ou|í|ím|ího|ých)|selfie)\s+){0,3}($ZABER_JEDNOTNE|take)(?![\p{L}])|""" +
        """(?<![\p{L}])(souvisl|nepřeruš|kontinuáln)(?!ost)\p{L}*\s+((\p{L}+(?:ý|á|é|ém|ým|ého|ou|í|ím|ího)|selfie)\s+){0,2}$ZABER_JEDNOTNE(?![\p{L}])|""" +

        """(?<![\p{L}])(nikoli|nikoliv|ne|žádn\p{L}*|bez)\s+(jediného\s+|žádného\s+)?střih\p{L}*+$STRIH_JEN_MISTNE|""" +
            """bez\s+(jediného\s+)?střih\p{L}*+$STRIH_JEN_MISTNE|bez\s+(jedineho\s+)?strih\p{L}*+$STRIH_JEN_MISTNE|""" +
            """\bone\s+(continuous|unbroken|single|uninterrupted)\s+(shot|take)\b|\bwithout\s+(a\s+|any\s+)?cuts?\b|\bno\s+cuts\b|\boner\b|""" +

            """(?<![\p{L}])fáz\p{L}*\s+(jedné|jedne|jediné|jedine)\s+(souvisl\p{L}*\s+|plynul\p{L}*\s+|nepřerušen\p{L}*\s+)?scén\p{L}*|""" +
            """\bphases?\s+of\s+(one|a\s+single)\s+(continuous\s+|unbroken\s+)?scene\b|""" +
            """(?<![\p{L}])bez\s+resetován\p{L}*|(?<![\p{L}])(nikoli|ne)\s+sled\s+oddělen\p{L}*""",
    )

    fun jedenZaber(textCelehoFilmu: String): Boolean =

        textCelehoFilmu.split(KONEC_VETY).any { v ->
            JEDEN_ZABER.containsMatchIn(v) && (!JEN_CAST_FILMU.containsMatchIn(v) || CELY_FILM.containsMatchIn(v))
        }

    private val KONEC_VETY = Regex("""(?<=[.!?])\s+|\n+""")
    private val JEN_CAST_FILMU = Regex(
        """(?<![\p{L}])(závěr\p{L}*|zaver\p{L}*|finál\p{L}*|poslední\p{L}*|úvod\p{L}*|první\p{L}*|okn[oaeu]\s+\d+|panel\p{L}*\s+\d+|ending|finale|final|last|opening|first)(?![\p{L}])""",
        RegexOption.IGNORE_CASE,
    )
    private val CELY_FILM = Regex("""(?<![\p{L}])(cel\p{L}*\s+(film|video|scén\p{L}*|příběh)|whole\s+(film|video)|entire\s+(film|video))(?![\p{L}])""", RegexOption.IGNORE_CASE)

    fun celyFilmPokracuje(popisy: List<String>): Boolean =
        popisy.size > 1 && (1 until popisy.size).all { i ->
            val prvni = prvniVeta(popisy[i])
            STEJNY_POKRACUJE_NA_ZACATKU.containsMatchIn(prvni) &&

                !stejnyPokracujeSNovouVelikosti(prvni, popisy[i - 1])
        }

    const val POHYB_JEDEN_ZABER = "the camera keeps moving with the action in one continuous move"

    private fun prvniVeta(popis: String): String = popis.trim().split(Regex("""(?<=[.!?])\s+""")).firstOrNull().orEmpty()

    fun jePokracovani(p: SbPanel, predchozi: SbPanel?, jedenZaber: Boolean = false): Boolean {
        if (predchozi == null) return false
        if (jedenZaber) return true
        val popis = p.popis.trim()
        if (popis.isEmpty() || NOVY_ZABER.containsMatchIn(popis)) return false

        if (predchozi.popis.trimStart().startsWith("Reverse shot", ignoreCase = true)) return false
        val kamera = p.kamera.trim()

        if (kamera.isNotEmpty() && NOVY_ZABER.containsMatchIn(kamera)) return false
        val prvni = prvniVeta(popis)
        if (stejnyPokracujeSNovouVelikosti(prvni, predchozi.popis, predchozi.typ)) return false
        return ODJEZD.containsMatchIn(prvni) || NAJEZD.containsMatchIn(prvni) || PROMENA.containsMatchIn(prvni) ||
            KAMERA_NAVAZUJE.containsMatchIn(prvni) || KAMERA_NAVAZUJE.containsMatchIn(kamera)
    }

    fun pokracovani(panely: List<SbPanel>, jedenZaber: Boolean = false): List<Boolean> =
        panely.mapIndexed { i, p -> jePokracovani(p, panely.getOrNull(i - 1), jedenZaber) }

    fun pohyb(p: SbPanel, jedenZaber: Boolean = false, akce: Boolean = true): String {

        if (jedenZaber && akce) return POHYB_JEDEN_ZABER
        val prvni = prvniVeta(p.popis)
        val kamera = p.kamera
        return when {
            ODJEZD.containsMatchIn(prvni) -> "the camera slowly pulls back"
            Regex("""(?iu)(?<![\p{L}])(?:odjezd\p{L}*|oddálení|oddaleni)\s+kamery|pull(?:s|ing)?\s+back""").containsMatchIn(kamera) ->
                "the camera slowly pulls back"
            Regex("""(?iu)(?<![\p{L}])(?:nájezd\p{L}*|najezd\p{L}*|přiblížení|priblizeni)\s+kamery|push(?:es|ing)?\s+in""").containsMatchIn(kamera) ->
                "the camera slowly pushes in"
            NAJEZD.containsMatchIn(prvni) -> "the camera slowly pushes in"
            Regex("""^\s*(?:gradace|gradation)\b|\bescalat""", RegexOption.IGNORE_CASE).containsMatchIn(prvni) ->
                "the camera eases back a little"
            else -> "the camera holds on the same framing"
        }
    }

    fun kameraProZadani(p: SbPanel, pokracovani: Boolean, jedenZaber: Boolean = false, akce: Boolean = true): String = when {

        jedenZaber && akce -> "follows the action, moving with it in one continuous move"

        jedenZaber -> pohyb(p).removePrefix("the camera ")
        pokracovani -> pohyb(p).removePrefix("the camera ")
        else -> p.kamera
    }

    fun pokynProPrepisovac(p: SbPanel, jedenZaber: Boolean = false, akce: Boolean = true): String =
        "this panel is the same continuous shot as the previous panel, in the same place, and ${pohyb(p, jedenZaber, akce)}." +

            " What this panel shows behind and around the people is already there from the start of the shot and every " +
            "object keeps its place, so the camera only reveals more of the same room."

    private val RYCHLA_AKCE = Regex(
        """(?iu)(?<![\p{L}])(běž\p{L}*|běh(?!em(?![\p{L}]))\p{L}*|utík\p{L}*|utíká|sprint\p{L}*|vyskoč\p{L}*|seskoč\p{L}*|přeskoč\p{L}*|proskoč\p{L}*|skoč\p{L}*|skáč\p{L}*|odrazí|odraz\p{L}*|""" +
            """runs?|running|sprints?|sprinting|jumps?|jumping|leaps?|leaping|vaults?|vaulting|dash\p{L}*|parkour)(?![\p{L}])""",
    )

    fun jeRychlaAkce(p: SbPanel): Boolean = jeRychlaAkce(p.popis)

    fun jeRychlaAkce(popis: String): Boolean = RYCHLA_AKCE.containsMatchIn(popis)

    const val REALNA_RYCHLOST = "the action in this shot moves at natural real-time speed, quick and energetic."

    private val BEZ_VELIKOSTI = Regex(
        """^\s*(?:a|an|the)\s+(?:[\w-]+\s+){0,3}(?:shot|view|angle|frame)(?:\s+(?:from|at|of)\s+[\w-]+(?:\s+[\w-]+)?)?\s+(?:continues as|continues|follows|tracks|shows|picks up|stays on|holds on|captures|frames)\s+""",
        RegexOption.IGNORE_CASE,
    )

    private val ZNACKA = Regex("""(?m)^[ \t]*\[Shot\s*(\d+)][ \t]*""")
    private val AT_CAS = Regex("""^\s*At\s+(\d{1,2}:\d{2}(?:\.\d{1,3})?)\s*,?\s*""", RegexOption.IGNORE_CASE)
    private val ODKAZ = Regex("""\[Shot\s*(\d+)]""")
    private val DUPLICITA = Regex("""\[Shot (\d+)](?:,\s*|\s+and\s+|\s*&\s*)\[Shot \1](?!\d)""")

    fun sloucit(prompt: String, pokracovani0: List<Boolean>, pohyby: List<String>, jedenZaber: Boolean = false, akce: Boolean = true): String {
        if (pokracovani0.none { it } && !jedenZaber) return prompt
        val iDd = prompt.indexOf("detailed_description:")
        if (iDd < 0) return prompt
        val konecDd = listOf("overall_soundscape:", "non_diegetic_music:").map { prompt.indexOf(it, iDd) }
            .filter { it > 0 }.minOrNull() ?: prompt.length
        var dd = prompt.substring(iDd, konecDd)
        val znacky = ZNACKA.findAll(dd).toList()

        val pokracovani = if (jedenZaber) List(znacky.size) { it > 0 } else pokracovani0
        if (znacky.size != pokracovani.size || pokracovani.none { it }) return prompt

        val nove = IntArray(pokracovani.size)
        var c = 0
        pokracovani.forEachIndexed { i, p -> if (!p || i == 0) c++; nove[i] = c }

        for (i in znacky.indices.reversed()) {
            val m = znacky[i]
            if (i > 0 && pokracovani[i]) {
                val za = dd.substring(m.range.last + 1)
                val at = AT_CAS.find(za)
                val cas = at?.groupValues?.get(1)
                var zbytek = if (at != null) za.substring(at.range.last + 1) else za
                zbytek = zbytek.replaceFirstChar { ch -> if (zbytek.startsWith("A ") || zbytek.startsWith("An ") || zbytek.startsWith("The ")) ch.lowercaseChar() else ch }
                val pohyb = pohyby.getOrNull(i)?.takeIf { it.isNotBlank() }?.let { " as $it" }.orEmpty()

                val uvod = if (jedenZaber) {

                    zbytek = BEZ_VELIKOSTI.replace(zbytek, "")
                        .replace(Regex("""^(?:behind|after|with|alongside|beside|on)\s+(<Subject \d+>)"""), "$1")
                        .replace(Regex("""^(<Subject \d+>)\s+as\s+(?:she|he|they|it)\s+"""), "$1 ")

                        .replace(Regex("""^(?:behind|after|with|alongside|beside)\s+(?:her|him|them|it)\s+as\s+(she|he|they|it)\s+"""), "$1 ")

                    if (akce) "Without breaking stride, as the same tracking shot continues, " else "Without a cut, as the same shot continues, "

                } else "Then, without a cut, the same shot continues$pohyb: "

                var zacatek = m.range.first
                while (zacatek > 0 && (dd[zacatek - 1] == '\n' || dd[zacatek - 1] == ' ' || dd[zacatek - 1] == '\t')) zacatek--
                dd = dd.substring(0, zacatek) + " " + uvod + zbytek
            } else {
                val cislo = nove[i]
                dd = dd.substring(0, m.range.first) + dd.substring(m.range.first, m.range.last + 1)
                    .replace(Regex("""\[Shot\s*\d+]"""), "[Shot $cislo]") + dd.substring(m.range.last + 1)
            }
        }

        fun precisluj(s: String): String {
            var x = ODKAZ.replace(s) { m ->
                val stare = m.groupValues[1].toInt()
                if (stare in 1..nove.size) "[Shot ${nove[stare - 1]}]" else m.value
            }
            while (true) {
                val y = DUPLICITA.replace(x) { m -> "[Shot ${m.groupValues[1]}]" }
                if (y == x) break
                x = y
            }
            return x
        }

        val ddOdkazy = run {
            val sb = StringBuilder()
            var od = 0
            ZNACKA.findAll(dd).forEach { m ->
                sb.append(precislujVety(dd.substring(od, m.range.first), nove)).append(m.value)
                od = m.range.last + 1
            }
            sb.append(precislujVety(dd.substring(od), nove))
            sb.toString()
        }
        return precisluj(prompt.substring(0, iDd)) + ddOdkazy + precisluj(prompt.substring(konecDd))
    }

    private fun precislujVety(s: String, nove: IntArray): String {
        var x = ODKAZ.replace(s) { m ->
            val stare = m.groupValues[1].toInt()
            if (stare in 1..nove.size) "[Shot ${nove[stare - 1]}]" else m.value
        }
        while (true) {
            val y = DUPLICITA.replace(x) { m -> "[Shot ${m.groupValues[1]}]" }
            if (y == x) break
            x = y
        }
        return x
    }
}
