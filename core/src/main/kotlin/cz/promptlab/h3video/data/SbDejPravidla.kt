package cz.promptlab.h3video.data

object SbDejPravidla {

    const val JEDNO_MISTO = " The whole film takes place in this one place: when a shot below names another place " +
        "(for example a cemetery, a street or another room), it means this same place, with the same walls, light and colours."

    fun kontinuitaPostav(kontinuita: String, jmena: Collection<String>): String {
        val kmeny = jmena.map { it.trim().lowercase() }.filter { it.length >= 3 }
            .map { if (it.length > 5) it.dropLast(2) else it }
        if (kmeny.isEmpty()) return ""

        val vzory = kmeny.map { Regex("""(?<!\p{L})""" + Regex.escape(it)) }
        return kontinuita.split(Regex("""(?<=[.!?])\s+""")).map { it.trim() }
            .filter { v -> v.isNotBlank() && vzory.any { it.containsMatchIn(v.lowercase()) } }
            .joinToString(" ")
    }

    fun vetaPohledu(mluvci: List<String>): String =
        if (mluvci.distinctBy { it.lowercase() }.size < 2) ""
        else " In this dialogue the camera always shows whoever is speaking, close up, like a dialogue scene in a film; " +
            "the speaker talks to the other person, who stands right next to the camera, with eyes just beside the " +
            "lens, never with the other person behind their back."

    fun kompozice(mluvci: String, idMluvcich: Collection<String>, jedenZaber: Boolean): String {
        val lide = idMluvcich.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        if (lide.size != 2 || lide.none { it.equals(mluvci, ignoreCase = true) }) return ""
        val komu = lide.first { !it.equals(mluvci, ignoreCase = true) }

        val vlevo = lide[0].equals(mluvci, ignoreCase = true)
        val stranaMluvciho = if (vlevo) "left" else "right"
        val stranaKomu = if (vlevo) "right" else "left"

        return if (jedenZaber) "framing: $mluvci on the $stranaMluvciho and $komu on the $stranaKomu face each other, " +
            "seen from the side; $mluvci talks to $komu with eyes on $komu, not on the lens."
        else "framing: medium close-up of $mluvci alone, from the chest up, close to the camera and large in the frame, " +
            "a little to the $stranaMluvciho of centre; $komu is not in this shot but stands right next to the camera, " +
            "so $mluvci talks to $komu with eyes just beside the lens, almost into the camera."
    }

    private val DO_KAMERY = Regex(
        """\b(looks?|looking|looked|stares?|staring|gazes?|gazing|glances?|glancing|speaks?|speaking|talks?|talking|turns?|turning|turned|faces?|facing|faced|address(?:es)?|addressing)""" +
            """(\s+(?:directly|straight|right|back|slightly|fully))?\s+(?:(into|at|toward|towards|to)\s+)?(?:the\s+)?(?:camera|lens|viewer)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun predlozka(m: MatchResult): String {
        val sloveso = m.groupValues[1].lowercase()
        val p = m.groupValues[3].lowercase()
        return when {
            p.isEmpty() -> ""
            p == "into" -> if (sloveso.startsWith("speak") || sloveso.startsWith("talk")) " to" else " at"
            else -> " " + m.groupValues[3]
        }
    }

    private val DEF_POSTAVY = Regex("""<Subject\s*(\d+)>\s+is\s+([^,.;\n]+)""")
    private val ZNACKA = Regex("""<Subject\s*(\d+)>""")

    private val ZABER_RADEK = Regex("""(?m)^[ \t]*\[Shot\s*(\d+)\]([^\n]*)""")
    private val VYSKYT = Regex("""(?m)^([ \t]*<Subject\s*(\d+)>\s*)\(appears in [^)]*\)""")
    private val SLOZENO_Z = Regex(""",?\s*built from [^.;\n]*""")
    private val PUVODNI_PROMPT = Regex("""\s+from the original prompt""")
    private val ZIDLE = Regex("""\s+in (her|his|their) (chair|seat)\b""")

    private val SEZENI = Regex("""(<Subject\s*\d+>|\b(she|he|they)\b)[^.\n]*?\b(sits|sitting|seated)\b""", RegexOption.IGNORE_CASE)

    fun uklidDialogu(text: String): String {
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        val dd = text.substring(iDd, konec)
        val kde = mutableMapOf<Int, MutableList<Int>>()
        ZABER_RADEK.findAll(dd).forEach { z ->
            ZNACKA.find(z.groupValues[2])?.groupValues?.get(1)?.toInt()?.let { kde.getOrPut(it) { mutableListOf() } += z.groupValues[1].toInt() }
        }
        var pred = text.substring(0, iDd)
        pred = VYSKYT.replace(pred) { m ->
            val zabery = kde[m.groupValues[2].toInt()] ?: return@replace m.value
            m.groupValues[1] + "(appears in " + zabery.joinToString(", ") { "[Shot $it]" } + ")"
        }
        val iS = pred.indexOf("summary:")
        val iR = pred.indexOf("retention_analysis:")
        if (iS >= 0 && iR > iS) pred = pred.substring(0, iS) + SLOZENO_Z.replace(pred.substring(iS, iR), "") + pred.substring(iR)
        var zbytek = text.substring(konec)
        if (!SEZENI.containsMatchIn(dd)) zbytek = ZIDLE.replace(zbytek, "")
        return PUVODNI_PROMPT.replace(pred, "") + dd + zbytek
    }

    private fun uvodPopisu(text: String): IntRange? {
        val i = text.indexOf("detailed_description:").takeIf { it >= 0 } ?: return null
        val od = i + "detailed_description:".length
        val shot = Regex("""(?m)^[ \t]*\[Shot""").find(text, od)?.range?.first ?: return null
        return od until shot
    }

    fun stejnyStyl(zadani: List<String>): List<String> {
        val prvni = zadani.firstOrNull() ?: return zadani
        val r = uvodPopisu(prvni) ?: return zadani
        val styl = prvni.substring(r.first, r.last + 1)
        if (styl.isBlank()) return zadani
        return zadani.mapIndexed { i, t ->
            if (i == 0) t else uvodPopisu(t)?.let { u -> t.substring(0, u.first) + styl + t.substring(u.last + 1) } ?: t
        }
    }

    fun bezKameryVeVystupu(text: String, mluvci: Collection<String>): String {
        val lide = mluvci.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        if (lide.size != 2) return text
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val defs = text.substring(0, iDd)
        val cisla = lide.map { j ->
            DEF_POSTAVY.findAll(defs).firstOrNull { d ->
                Regex("""(?<![\p{L}\p{N}])${Regex.escape(j)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).containsMatchIn(d.groupValues[2])
            }?.groupValues?.get(1)?.toInt() ?: return text
        }
        if (cisla[0] == cisla[1]) return text
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        val dd = text.substring(iDd, konec)
        val novy = DO_KAMERY.replace(dd) { m ->
            val pred = dd.substring(maxOf(0, m.range.first - 300), m.range.first).replace(Regex("""<d>.*?</d>"""), " ")
            val kdo = ZNACKA.findAll(pred).map { it.groupValues[1].toInt() }.lastOrNull { it in cisla } ?: return@replace m.value
            val druhy = cisla.first { it != kdo }
            "${m.groupValues[1]}${m.groupValues[2]}${predlozka(m)} <Subject $druhy>"
        }
        return text.substring(0, iDd) + novy + text.substring(konec)
    }

    fun pohledNaDruheho(popis: String, mluvci: List<String>): String {
        val lide = mluvci.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        if (lide.size != 2) return popis
        return DO_KAMERY.replace(popis) { m ->
            val pred = popis.substring(0, m.range.first)
            val kdo = lide.maxByOrNull { j ->
                Regex("""(?<![\p{L}\p{N}])${Regex.escape(j)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).findAll(pred).lastOrNull()?.range?.first ?: -1
            }?.takeIf { j -> Regex("""(?<![\p{L}\p{N}])${Regex.escape(j)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).containsMatchIn(pred) }
                ?: return@replace m.value
            val druhy = lide.first { !it.equals(kdo, ignoreCase = true) }
            "${m.groupValues[1]}${m.groupValues[2]}${predlozka(m)} $druhy"
        }
    }
}
