package cz.promptlab.h3video.data

object SbIdentitaPostav {

    private val RADEK = Regex("""(?m)^[ \t]*<Subject\s*(\d+)>[^\n]*""")
    private val ZNACKA = Regex("""<Subject\s*(\d+)>""")
    private val DEF_POSTAVY = Regex("""<Subject\s*(\d+)>\s+is\s+([^,.;\n]+)""")

    private val TOTOZNOST = Regex(
        """(?i)(?<![\p{L}])(?:hair|haired|bald|balding|beard|bearded|moustache|mustache|stubble|goatee|sideburns|face|faced|""" +
            """eyes|eyed|eyebrows|skin|freckles|freckled|wrinkles|wrinkled|cheeks|jaw|chin|nose|forehead|""" +
            """years?[ -]old|in (?:his|her|their) (?:early |mid |late |mid-)?\d0s|\d0s|elderly|middle-aged|teenage|teenager|""" +
            """grey-haired|gray-haired|white-haired|blond|blonde|brunette|redhead|fur|furry|scales)(?![\p{L}])""",
    )

    private val VEK = Regex(
        """(?i)\b(an? (?:(?:older|old|elderly|young|younger|middle-aged|teenage|little|small)\s+)?(?:man|woman|boy|girl)(?: in (?:his|her) (?:early |mid |late |mid-)?\d0s)?)""",
    )
    private val S_VEKEM = Regex("""(?i)(?<![\p{L}])(?:older|old|elderly|young|younger|middle-aged|teenage|little|small|\d0s)(?![\p{L}])""")

    private fun pole(text: String, nazev: String): IntRange? {
        val i = text.indexOf("$nazev:")
        if (i < 0) return null
        val konec = SbKontrolaPromptu.POLE.map { text.indexOf("$it:", i + nazev.length) }.filter { it > i }.minOrNull() ?: text.length
        return i until konec
    }

    fun maTotoznost(radek: String, prvniPostava: Int): Boolean {
        val bezZnacek = radek.replace(ZNACKA, " ")

        if (Regex("""<Picture\s*(\d+)>""").findAll(bezZnacek).any { (it.groupValues[1].toIntOrNull() ?: 0) >= prvniPostava }) return true
        return TOTOZNOST.containsMatchIn(bezZnacek.replace(Regex("""<Picture\s*\d+>"""), " "))
    }

    fun totoznostZeVzhledu(vzhled: String): List<String> {
        if (vzhled.isBlank() || !KnihovnaPostav.jeAnglicky(vzhled)) return emptyList()
        val obleceni = setOf("shirt", "sweater", "jacket", "trousers", "skirt", "dress", "suit", "shoes", "hat", "scarf", "tie", "glasses", "gloves", "apron")
        return vzhled.split(Regex(""",|;|\.\s""")).map { it.trim().trimEnd('.') }.filter { k ->
            k.isNotBlank() && TOTOZNOST.containsMatchIn(k) && (SbVzhledPostav.casti(k) intersect obleceni).isEmpty()
        }.map { it.removePrefix("with ").removePrefix("and ").trim() }.distinct()
    }

    fun vekZHlasu(hlas: String): String? =
        VEK.find(hlas)?.groupValues?.get(1)?.trim()?.takeIf { S_VEKEM.containsMatchIn(it) }

    fun totoznost(jmeno: String, vzhled: Map<String, String>, vzhledListu: Map<String, String>, hlasy: Map<String, String>): String? {
        fun z(m: Map<String, String>) = m.entries.firstOrNull { it.key.equals(jmeno, ignoreCase = true) }?.value
            ?: m.entries.filter { SbScenar.stejnaPostava(jmeno, it.key) }.map { it.value }.distinct().singleOrNull()
        val kusy = totoznostZeVzhledu(z(vzhled).orEmpty()).ifEmpty { totoznostZeVzhledu(z(vzhledListu).orEmpty()) }
        if (kusy.isEmpty()) return null

        val vek = if (kusy.any { S_VEKEM.containsMatchIn(it) }) null else z(hlasy)?.let(::vekZHlasu)
        return (listOfNotNull(vek) + kusy).joinToString(", ")
    }

    fun bezTotoznosti(text: String, mluvci: Collection<String>, prvniPostava: Int): List<String> =
        mluvci.filter { SbFilmPrepis.jePostava(it) }.filter { jm ->
            val k = SbDefinicePostav.subjektPostavy(text, jm) ?: return@filter false
            val r = pole(text, "subject_definitions") ?: return@filter false
            val radek = RADEK.findAll(text.substring(r.first, r.last + 1)).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k }
                ?: return@filter false
            !maTotoznost(radek.value.replace(Regex("""(?i)(?<![\p{L}])${Regex.escape(jm)}(?![\p{L}])"""), " "), prvniPostava)
        }

    fun dopln(text: String, totoznost: Map<String, String>, prvniPostava: Int): String {
        var out = text
        bezTotoznosti(out, totoznost.keys, prvniPostava).forEach { jm ->
            val ident = totoznost[jm]?.takeIf { it.isNotBlank() } ?: return@forEach
            val k = SbDefinicePostav.subjektPostavy(out, jm) ?: return@forEach
            val r = pole(out, "subject_definitions") ?: return@forEach
            val blok = out.substring(r.first, r.last + 1)
            val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k } ?: return@forEach
            val novy = radek.value.trimEnd().removeSuffix(".") + "; recognisable in every shot by the face, hair and age: $ident."
            out = out.substring(0, r.first) + blok.replaceRange(radek.range, novy) + out.substring(r.last + 1)
            val rr = pole(out, "retention_analysis") ?: return@forEach
            val bl = out.substring(rr.first, rr.last + 1)
            val ret = RADEK.findAll(bl).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k } ?: return@forEach
            val i = ret.value.indexOf(" - ")
            if (i < 0 || maTotoznost(ret.value.substring(i), prvniPostava)) return@forEach
            val nr = ret.value.substring(0, i + 3) + "the face, hair and age ($ident) and " + ret.value.substring(i + 3)
            out = out.substring(0, rr.first) + bl.replaceRange(ret.range, nr) + out.substring(rr.last + 1)
        }
        return out
    }

    private val ZABER = Regex("""(?m)^\[Shot\s*(\d+)][^\n]*(?:\n(?!\[Shot|\s*(?:overall_soundscape|non_diegetic_music)\s*:)[^\n]*)*""")
    private val MLUVI = Regex("""<Subject\s*(\d+)>\s*\((S\d+)\)[^<]{0,160}?\b(?:says|sings|asks|answers|replies|shouts|whispers)\b""")
    private val MLUVCI_ID = Regex("""<Subject\s*(\d+)>\s*\(S\d+\)""")
    private val MIMO_OBRAZ = Regex("""(?i)(?<![\p{L}])(?:off-?screen|unseen|out of (?:the )?frame|not (?:visible|in (?:the )?(?:frame|shot))|no face|voice-?over|over the phone|behind the camera)(?![\p{L}])""")
    private val VIC_LIDI =Regex("""(?i)(?<![\p{L}])(?:both|each other|together|side by side|the pair|the two|two (?:men|women|friends|people))(?![\p{L}])""")
    private val DO_KAMERY = Regex("""(?i)\b(?:into|at|to|toward|towards)\s+(?:the\s+)?(?:lens|camera|viewer)(?![\p{L}])""")
    private val ZAPOR = Regex("""(?i)(?<![\p{L}])(?:never|not|no|without|away from|back|backs)(?![\p{L}])""")

    fun doKamery(text: String): Boolean = DO_KAMERY.findAll(text).any { m ->
        val pred = text.substring(maxOf(0, m.range.first - 30), m.range.first)
        !ZAPOR.containsMatchIn(pred.substringAfterLast(',').substringAfterLast(';'))
    }

    private val POKRACUJE = Regex("""(?i)\b(?:the same\b[^.]{0,80}\bcontinues|continues\b[^.]{0,60}\bnow favou?ring|now favou?ring)""")

    fun zretelnyMluvci(
        text: String,

        mluvciJmena: Collection<String> = emptyList(),
    ): String {
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        var dd = text.substring(iDd, konec)
        ZABER.findAll(dd).toList().asReversed().forEach { z ->
            val blok = z.value
            if (blok.contains("clearly visible", ignoreCase = true)) return@forEach
            val bezD = blok.replace(Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL), " ")

            if (doKamery(bezD)) return@forEach
            val postavy = ZNACKA.findAll(bezD).map { it.groupValues[1].toInt() }.distinct().toList()
            val pokracuje = POKRACUJE.containsMatchIn(bezD)
            val vic = postavy.size >= 2 || VIC_LIDI.containsMatchIn(bezD)
            if (!vic && !pokracuje) return@forEach
            val mluvi = MLUVI.find(blok) ?: return@forEach
            val kdo = mluvi.groupValues[1].toInt()

            val zacatekMluvci = blok.substring(0, mluvi.range.first).replace(Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)) { " ".repeat(it.value.length) }
                .indexOfLast { it == '.' || it == '!' || it == '?' || it == ']' }.let { it + 1 }
            val okoli = blok.substring(zacatekMluvci, mluvi.range.last + 1)
            if (MIMO_OBRAZ.containsMatchIn(okoli)) return@forEach

            val pred = ZNACKA.find(blok.substring(0, mluvi.range.first).replace(Regex("""<d>.*?</d>"""), " "))?.groupValues?.get(1)?.toInt()

            val mluvciFilmu = (MLUVCI_ID.findAll(text).map { it.groupValues[1].toInt() } + DEF_POSTAVY.findAll(text.substring(0, iDd))
                .filter { d -> mluvciJmena.any { it.equals(d.groupValues[2].trim(), ignoreCase = true) } }
                .map { it.groupValues[1].toInt() }).distinct().toList()

            val jinyMluvci = postavy.any { it != kdo && it in mluvciFilmu }
            if (pred == kdo && !pokracuje && !jinyMluvci) return@forEach
            val komu = (postavy.firstOrNull { it != kdo && it in mluvciFilmu }
                ?: mluvciFilmu.filter { it != kdo }.singleOrNull())?.let { "<Subject $it>" } ?: "the person they talk to"
            val veta = "<Subject $kdo> (${mluvi.groupValues[2]}) is fully in frame in a three-quarter view, turned toward $komu, face and lips clearly visible while speaking. "

            val zacatekVety = blok.lastIndexOf(". ", mluvi.range.first).let { if (it < 0) -1 else it + 2 }
            val novy = if (zacatekVety > 0 && zacatekVety > blok.indexOf(']')) blok.substring(0, zacatekVety) + veta + blok.substring(zacatekVety)
            else {
                val konecD = blok.indexOf("</d>", mluvi.range.last).takeIf { it >= 0 } ?: return@forEach
                val tecka = blok.indexOf(". ", konecD).takeIf { it >= 0 }?.plus(2) ?: blok.length
                blok.substring(0, tecka).trimEnd() + " " + veta.trimEnd() + (if (tecka < blok.length) " " + blok.substring(tecka) else "")
            }
            dd = dd.replaceRange(z.range, novy)
        }
        return text.substring(0, iDd) + dd + text.substring(konec)
    }
}
