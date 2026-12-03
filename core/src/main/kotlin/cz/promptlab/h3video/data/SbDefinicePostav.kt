package cz.promptlab.h3video.data

object SbDefinicePostav {

    private val RADEK = Regex("""(?m)^[ \t]*<Subject\s*(\d+)>[^\n]*""")
    private val ZNACKA = Regex("""<Subject\s*(\d+)>""")
    private val CARKA = Regex(""",(?![^(]*\))""")

    private val KONCETINY = Regex(
        """^\s*<Subject\s*\d+>\s+(?:is|are)\s+(?:the\s+|a\s+|an\s+)?(?:(?:extra|additional|other|third|second|fourth|""" +
            """two|four|six|eight|many|multiple|several|working|moving)\s+)*(?:(?:pair|pairs|set|sets)\s+of\s+)?""" +
            """(?:(?:extra|additional|other)\s+)?(hands?|arms?|legs?|feet|foot)\b""",
        RegexOption.IGNORE_CASE,
    )

    private fun pole(text: String, nazev: String): IntRange? {
        val i = text.indexOf("$nazev:")
        if (i < 0) return null
        val konec = SbKontrolaPromptu.POLE.map { text.indexOf("$it:", i + nazev.length) }.filter { it > i }.minOrNull() ?: text.length
        return i until konec
    }

    private fun jmenoVzor(jmeno: String) =
        Regex("""(?<![\p{L}\p{N}])${Regex.escape(jmeno.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

    private fun definice(text: String): List<Pair<Int, String>> {
        val r = pole(text, "subject_definitions") ?: return emptyList()
        return RADEK.findAll(text.substring(r.first, r.last + 1)).map { m ->
            ZNACKA.find(m.value)!!.groupValues[1].toInt() to m.value
        }.toList()
    }

    fun subjektPostavy(text: String, jmeno: String): Int? {
        val vzor = jmenoVzor(jmeno)
        return definice(text).filter { (_, r) -> KONCETINY.find(r) == null && vzor.containsMatchIn(r.split(CARKA).first()) }
            .map { it.first }.distinct().singleOrNull()
    }

    fun koncetiny(text: String, postavy: Collection<String>): String {
        val jmena = postavy.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        if (jmena.isEmpty()) return text
        val defs = definice(text)
        val castove = jmena.mapNotNull { j -> subjektPostavy(text, j)?.let { j to it } }
        val nahrady = LinkedHashMap<Int, String>()
        defs.forEach { (k, r) ->
            val m = KONCETINY.find(r) ?: return@forEach
            val majitel = castove.firstOrNull { (j, _) -> jmenoVzor(j).containsMatchIn(r) }?.second
                ?: castove.map { it.second }.distinct().singleOrNull()
                ?: return@forEach
            if (majitel == k) return@forEach
            val cast = m.groupValues[1].lowercase()
            nahrady[k] = "<Subject $majitel>'s " + when {
                cast.startsWith("hand") -> "extra hands"
                cast.startsWith("arm") -> "extra arms"
                cast == "foot" || cast == "feet" -> "feet"
                cast.startsWith("leg") -> "legs"
                else -> cast
            }
        }
        if (nahrady.isEmpty()) return text
        var out = text

        nahrady.keys.forEach { k ->
            listOf("subject_definitions", "retention_analysis").forEach { nazev ->
                val r = pole(out, nazev) ?: return@forEach
                val blok = out.substring(r.first, r.last + 1)
                val novy = blok.split('\n').filterNot { radek ->
                    ZNACKA.find(radek)?.let { it.range.first == radek.indexOfFirst { c -> !c.isWhitespace() } && it.groupValues[1].toInt() == k } == true
                }.joinToString("\n")
                out = out.substring(0, r.first) + novy + out.substring(r.last + 1)
            }
        }

        out = Regex("""<Subject\s*(\d+)>('s)?(\s+(\p{L}+))?""").replace(out) { m ->
            val n = nahrady[m.groupValues[1].toInt()] ?: return@replace m.value
            if (m.groupValues[2].isNotEmpty()) return@replace n.substringBefore("'s") + "'s" + m.groupValues[3]
            val slovo = m.groupValues[4]
            val sloveso = when {
                slovo.isEmpty() -> ""
                slovo == "is" -> "are"
                slovo == "has" -> "have"
                slovo == "was" -> "were"
                slovo == "does" -> "do"
                slovo.length > 3 && slovo.endsWith("es") && Regex("""(?:ch|sh|ss|x|z|o)es$""").containsMatchIn(slovo) -> slovo.dropLast(2)
                slovo.length > 2 && slovo.endsWith("s") && !slovo.endsWith("ss") && slovo.lowercase() == slovo &&
                    slovo !in setOf("his", "its", "this", "as", "across", "us", "plus", "thus") -> slovo.dropLast(1)
                else -> slovo
            }
            n + (if (m.groupValues[3].isEmpty()) "" else m.groupValues[3].replace(slovo, sloveso))
        }
        return precisluj(out)
    }

    private fun precisluj(text: String): String {
        val poradi = definice(text).map { it.first }.distinct()
        val mapa = poradi.withIndex().associate { (i, k) -> k to i + 1 }
        if (mapa.all { (k, v) -> k == v }) return text
        return ZNACKA.replace(text) { m -> mapa[m.groupValues[1].toInt()]?.let { "<Subject $it>" } ?: m.value }
    }

    fun kotvy(text: String, id: Map<String, String>): String {
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0 || id.isEmpty()) return text
        val subjekt = SbVynuceni.podleJmena(text, id) +
            Regex("""<Subject\s*(\d+)>\s*\((S\d+)\)""").findAll(text).associate { it.groupValues[2] to "<Subject ${it.groupValues[1]}>" }
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, iDd) }.filter { it > 0 }.minOrNull() ?: text.length
        var dd = text.substring(iDd, konec)
        Regex("""\((S\d+)\)""").findAll(dd).toList().asReversed().forEach { m ->
            val pred = dd.substring(0, m.range.first).trimEnd()
            val posledni = pred.lastOrNull() ?: return@forEach
            if (posledni == '>' || posledni.isLetterOrDigit() || posledni == '[') return@forEach
            if (pred.lastIndexOf("<d>") > pred.lastIndexOf("</d>")) return@forEach
            val s = subjekt[m.groupValues[1]] ?: return@forEach
            dd = dd.substring(0, m.range.first) + "$s " + dd.substring(m.range.first)
        }
        return text.substring(0, iDd) + dd + text.substring(konec)
    }

    private val CASTI_OBLECENI = setOf("shirt", "sweater", "jacket", "trousers", "skirt", "dress", "suit", "shoes", "hat", "scarf", "tie", "apron", "gloves")

    fun vzhled(text: String, vzhled: Map<String, String>): String {
        var out = text
        vzhled.filter { it.key.isNotBlank() && it.value.isNotBlank() }.forEach { (jmeno, look0) ->
            val look = look0.trim().trimEnd('.').trim()
            val k = subjektPostavy(out, jmeno) ?: return@forEach
            val moje = SbVzhledPostav.vazby(look)
            val mojeCasti = RE_CASTI(look)
            if (mojeCasti.isEmpty()) return@forEach
            val r = pole(out, "subject_definitions") ?: return@forEach
            val blok = out.substring(r.first, r.last + 1)
            val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k } ?: return@forEach
            val defCasti = RE_CASTI(radek.value)
            val obleceniVzhledu = mojeCasti intersect CASTI_OBLECENI

            val jine = SbVzhledPostav.vazby(radek.value, dedit = false).any { v -> moje.any { it.first == v.first } && v !in moje }
            val chybi = (mojeCasti - defCasti).isNotEmpty() ||
                (obleceniVzhledu.isNotEmpty() && (defCasti intersect CASTI_OBLECENI - obleceniVzhledu).isNotEmpty())
            if (!chybi && !jine) return@forEach
            val kusy = radek.value.trimEnd().removeSuffix(".").split(CARKA)
            val zustava = kusy.filterIndexed { i, kus ->
                i == 0 || kus.contains('<') || (RE_CASTI(kus) intersect (mojeCasti + CASTI_OBLECENI)).isEmpty()
            }
            val novy = zustava.joinToString(",").trimEnd(',', ' ') + ", with " + look + "."
            val novyBlok = blok.replaceRange(radek.range, novy)
            out = out.substring(0, r.first) + novyBlok + out.substring(r.last + 1)
            out = retence(out, k, mojeCasti, look)
        }
        return out
    }

    private fun retence(text: String, k: Int, mojeCasti: Set<String>, look: String): String {
        val r = pole(text, "retention_analysis") ?: return text
        val blok = text.substring(r.first, r.last + 1)
        val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k } ?: return text
        val i = radek.value.indexOf(" - ")
        if (i < 0) return text
        val popis = radek.value.substring(i + 3)
        val casti = RE_CASTI(popis)
        if ((casti intersect (mojeCasti + CASTI_OBLECENI)).isEmpty()) return text
        val moje = SbVzhledPostav.vazby(look)
        val sedi = SbVzhledPostav.vazby(popis, dedit = false).all { v -> moje.none { it.first == v.first } || v in moje } &&
            (casti intersect CASTI_OBLECENI).all { it in mojeCasti }
        if (sedi) return text
        val novy = radek.value.substring(0, i + 3) + look + " stay identical in every shot."
        return text.substring(0, r.first) + blok.replaceRange(radek.range, novy) + text.substring(r.last + 1)
    }

    @Suppress("FunctionName")
    private fun RE_CASTI(t: String): Set<String> = SbVzhledPostav.casti(t)
}
