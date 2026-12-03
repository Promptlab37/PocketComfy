package cz.promptlab.h3video.chat

object Cisla {

    private val JEDNOTKY = listOf(
        "nula", "jedna", "dva", "tři", "čtyři", "pět", "šest", "sedm", "osm", "devět"
    )
    private val NACT = listOf(
        "deset", "jedenáct", "dvanáct", "třináct", "čtrnáct",
        "patnáct", "šestnáct", "sedmnáct", "osmnáct", "devatenáct"
    )
    private val DESITKY = listOf(
        "", "", "dvacet", "třicet", "čtyřicet", "padesát",
        "šedesát", "sedmdesát", "osmdesát", "devadesát"
    )
    private val STOVKY = listOf(
        "", "sto", "dvě stě", "tři sta", "čtyři sta",
        "pět set", "šest set", "sedm set", "osm set", "devět set"
    )

    private val DEN = listOf(
        "", "prvního", "druhého", "třetího", "čtvrtého", "pátého", "šestého",
        "sedmého", "osmého", "devátého", "desátého", "jedenáctého", "dvanáctého",
        "třináctého", "čtrnáctého", "patnáctého", "šestnáctého", "sedmnáctého",
        "osmnáctého", "devatenáctého", "dvacátého", "dvacátého prvního",
        "dvacátého druhého", "dvacátého třetího", "dvacátého čtvrtého",
        "dvacátého pátého", "dvacátého šestého", "dvacátého sedmého",
        "dvacátého osmého", "dvacátého devátého", "třicátého", "třicátého prvního"
    )

    private val MESIC = listOf(
        "", "ledna", "února", "března", "dubna", "května", "června",
        "července", "srpna", "září", "října", "listopadu", "prosince"
    )

    private val MESIC_CISLO: Map<String, Int> =
        MESIC.mapIndexed { i, m -> m to i }.filter { it.second > 0 }.toMap()

    private data class Jednotka(
        val jedna: String,
        val sg: String,
        val pl: String,
        val gen: String,
        val genSg: String
    )

    private val JEDNOTKY_MERY: Map<String, Jednotka> = mapOf(
        "%" to Jednotka("jedno", "procento", "procenta", "procent", "procenta"),
        "MB" to Jednotka("jeden", "megabajt", "megabajty", "megabajtů", "megabajtu"),
        "GB" to Jednotka("jeden", "gigabajt", "gigabajty", "gigabajtů", "gigabajtu"),
        "kB" to Jednotka("jeden", "kilobajt", "kilobajty", "kilobajtů", "kilobajtu"),
        "KB" to Jednotka("jeden", "kilobajt", "kilobajty", "kilobajtů", "kilobajtu"),
        "TB" to Jednotka("jeden", "terabajt", "terabajty", "terabajtů", "terabajtu"),
        "ms" to Jednotka("jedna", "milisekunda", "milisekundy", "milisekund", "milisekundy"),

        "s" to Jednotka("jedna", "sekunda", "sekundy", "sekund", "sekundy"),
        "sec" to Jednotka("jedna", "sekunda", "sekundy", "sekund", "sekundy"),
        "sek" to Jednotka("jedna", "sekunda", "sekundy", "sekund", "sekundy"),
        "min" to Jednotka("jedna", "minuta", "minuty", "minut", "minuty"),
        "h" to Jednotka("jedna", "hodina", "hodiny", "hodin", "hodiny"),
        "hod" to Jednotka("jedna", "hodina", "hodiny", "hodin", "hodiny"),
        "px" to Jednotka("jeden", "pixel", "pixely", "pixelů", "pixelu"),
        "km" to Jednotka("jeden", "kilometr", "kilometry", "kilometrů", "kilometru")
    )

    private val JEDNOTKY_VZOR: String =
        JEDNOTKY_MERY.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }

    private val HODINA = Jednotka("jedna", "hodina", "hodiny", "hodin", "hodiny")
    private val MINUTA = Jednotka("jedna", "minuta", "minuty", "minut", "minuty")
    private val SEKUNDA = Jednotka("jedna", "sekunda", "sekundy", "sekund", "sekundy")

    private val ZKRATKY: List<Pair<Regex, String>> = listOf(
        "atd\\." to "a tak dále",
        "apod\\." to "a podobně",
        "např\\." to "například",
        "tzn\\." to "to znamená",
        "tzv\\." to "takzvaně",
        "tj\\." to "to je",
        "resp\\." to "respektive",
        "mj\\." to "mimo jiné",
        "popř\\." to "popřípadě",
        "cca" to "cirka",
        "str\\." to "strana",
        "obr\\." to "obrázek"
    ).map { (vzor, slovo) -> Regex("(?<![\\p{L}])$vzor", RegexOption.IGNORE_CASE) to slovo }

    private val ISO_DATUM = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
    private val DATUM_S_ROKEM = Regex("""\b(\d{1,2})\.\s?(\d{1,2})\.\s?(\d{4})\b""")
    private val DATUM_SLOVNI = Regex(
        """\b(\d{1,2})\.\s?(${MESIC_CISLO.keys.joinToString("|")})(\s+(\d{4}))?\b""",
        RegexOption.IGNORE_CASE
    )

    private val TECKOVE = Regex(
        """(?<![\d.\p{L}])(\d+)((?:\.\d+)+)(?!\d)(?!\s?(?:$JEDNOTKY_VZOR)(?![\p{L}]))"""
    )
    private val DATUM_BEZ_ROKU = Regex("""\b(\d{1,2})\.\s?(\d{1,2})\.(?!\s?\d)""")
    private val CAS = Regex("""\b(\d{1,2}):(\d{2})(?::(\d{2}))?\b""")
    private val VERZE = Regex("""\bv(\d+)\.(\d+)(?:\.(\d+))?\b""")
    private val ROZMER = Regex("""\b(\d+)\s?[x×]\s?(\d+)\b""")
    private val ROZSAH = Regex("""\b(\d+)\s?[–—]\s?(\d+)\b""")

    private val DESETINNE_S_JEDNOTKOU = Regex(
        """\b(\d+)[,.](\d+)\s?($JEDNOTKY_VZOR)(?![\p{L}])"""
    )
    private val CELE_S_JEDNOTKOU = Regex(
        """\b(\d+)\s?($JEDNOTKY_VZOR)(?![\p{L}])"""
    )
    private val DESETINNE = Regex("""\b(\d+),(\d+)\b""")

    fun normalizuj(text: String): String {
        if (text.isBlank()) return text
        var t = text

        t = ISO_DATUM.replace(t) { m ->
            val (r, me, d) = m.destructured
            datum(d.toInt(), me.toInt(), r.toInt())
        }
        t = DATUM_S_ROKEM.replace(t) { m ->
            val (d, me, r) = m.destructured
            datum(d.toInt(), me.toInt(), r.toInt())
        }
        t = DATUM_SLOVNI.replace(t) { m ->
            val d = m.groupValues[1].toInt()
            val me = MESIC_CISLO[m.groupValues[2].lowercase()] ?: return@replace m.value
            val r = m.groupValues[4].toIntOrNull()
            datum(d, me, r)
        }
        t = TECKOVE.replace(t) { m ->
            val casti = (listOf(m.groupValues[1]) + m.groupValues[2].split('.').filter { it.isNotEmpty() })
                .map { it.toLongOrNull() ?: return@replace m.value }
            casti.joinToString(" tečka ") { cislovka(it) }
        }
        t = DATUM_BEZ_ROKU.replace(t) { m ->
            val (d, me) = m.destructured
            datum(d.toInt(), me.toInt(), null)
        }
        t = CAS.replace(t) { m ->
            cas(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toIntOrNull())
        }
        t = VERZE.replace(t) { m ->
            val casti = m.groupValues.drop(1).filter { it.isNotEmpty() }.map { cislovka(it.toLong()) }
            "verze " + casti.joinToString(" tečka ")
        }
        t = ROZMER.replace(t) { m ->
            cislovka(m.groupValues[1].toLong()) + " krát " + cislovka(m.groupValues[2].toLong())
        }
        t = ROZSAH.replace(t) { m ->
            cislovka(m.groupValues[1].toLong()) + " až " + cislovka(m.groupValues[2].toLong())
        }
        t = DESETINNE_S_JEDNOTKOU.replace(t) { m ->
            val j = JEDNOTKY_MERY[m.groupValues[3]] ?: return@replace m.value
            desetinne(m.groupValues[1], m.groupValues[2]) + " " + j.genSg
        }
        t = CELE_S_JEDNOTKOU.replace(t) { m ->
            val j = JEDNOTKY_MERY[m.groupValues[2]] ?: return@replace m.value
            sPoctem(m.groupValues[1].toLong(), j)
        }
        t = DESETINNE.replace(t) { m -> desetinne(m.groupValues[1], m.groupValues[2]) }

        for ((vzor, slovo) in ZKRATKY) t = vzor.replace(t, slovo)

        return t.replace(Regex("\\s{2,}"), " ").trim()
    }

    private fun datum(den: Int, mesic: Int, rok: Int?): String {
        if (den !in 1..31 || mesic !in 1..12) return buildString {
            append(den); append(". "); append(mesic); append("."); rok?.let { append(" $it") }
        }
        val zaklad = DEN[den] + " " + MESIC[mesic]
        return if (rok == null) zaklad else "$zaklad ${cislovka(rok.toLong())}"
    }

    private fun cas(hodin: Int, minut: Int, sekund: Int?): String {
        if (hodin > 23 || minut > 59) return "$hodin:$minut"
        val sb = StringBuilder(sPoctem(hodin.toLong(), HODINA))
        if (minut > 0) sb.append(' ').append(sPoctem(minut.toLong(), MINUTA))
        if (sekund != null && sekund in 1..59) sb.append(' ').append(sPoctem(sekund.toLong(), SEKUNDA))
        return sb.toString()
    }

    private fun desetinne(cela: String, za: String): String =
        cislovka(cela.toLong()) + " celá " + cislovka(za.toLong())

    private fun sPoctem(n: Long, j: Jednotka): String = when {
        n == 1L -> "${j.jedna} ${j.sg}"

        n == 2L && j.jedna != "jeden" -> "dvě ${j.pl}"
        n in 2..4 ->"${cislovka(n)} ${j.pl}"
        else -> "${cislovka(n)} ${j.gen}"
    }

    fun cislovka(n: Long): String {
        if (n < 0) return "mínus " + cislovka(-n)
        return when {
            n < 10 -> JEDNOTKY[n.toInt()]
            n < 20 -> NACT[(n - 10).toInt()]
            n < 100 -> spoj(DESITKY[(n / 10).toInt()], n % 10)
            n < 1_000 -> spoj(STOVKY[(n / 100).toInt()], n % 100)
            n < 1_000_000 -> spoj(radTisic(n / 1_000), n % 1_000)
            n < 1_000_000_000 -> spoj(radMilion(n / 1_000_000), n % 1_000_000)
            else -> n.toString()
        }
    }

    private fun spoj(zaklad: String, zbytek: Long): String =
        if (zbytek == 0L) zaklad else "$zaklad ${cislovka(zbytek)}"

    private fun radTisic(k: Long): String = when {
        k == 1L -> "tisíc"
        k in 2..4 -> "${cislovka(k)} tisíce"
        else -> "${cislovka(k)} tisíc"
    }

    private fun radMilion(m: Long): String = when {
        m == 1L -> "milion"
        m in 2..4 -> "${cislovka(m)} miliony"
        else -> "${cislovka(m)} milionů"
    }
}
