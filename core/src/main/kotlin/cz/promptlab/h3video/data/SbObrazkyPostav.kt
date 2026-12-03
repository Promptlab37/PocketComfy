package cz.promptlab.h3video.data

object SbObrazkyPostav {

    private val RADEK = Regex("""^\s*<Subject\s*\d+>""")
    private val OBRAZEK = Regex("""<Picture\s*(\d+)>""")

    fun oprav(text: String, jmenaFotek: List<String>, prvniPostava: Int): String {
        if (jmenaFotek.size < 2) return text
        val iSd = text.indexOf("subject_definitions:")
        if (iSd < 0) return text
        val konec = SbKontrolaPromptu.POLE.drop(1).map { text.indexOf("$it:", iSd) }.filter { it > iSd }.minOrNull() ?: text.length
        val obrazekJmena = jmenaFotek.mapIndexed { i, jm -> (prvniPostava + i) to jm }.toMap()
        fun vzor(jm: String) = Regex("""(?<![\p{L}\p{N}])${Regex.escape(jm.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        val blok = text.substring(iSd, konec)
        var zmena = false
        val novy = blok.split('\n').joinToString("\n") { radek ->
            if (!RADEK.containsMatchIn(radek)) return@joinToString radek
            val kdo = obrazekJmena.entries.filter { vzor(it.value).containsMatchIn(radek) }.map { it.key }
            val muj = kdo.singleOrNull() ?: return@joinToString radek
            OBRAZEK.replace(radek) { m ->
                val n = m.groupValues[1].toIntOrNull() ?: return@replace m.value
                if (n == muj || n !in obrazekJmena) m.value else { zmena = true; "<Picture $muj>" }
            }
        }
        return if (zmena) text.substring(0, iSd) + novy + text.substring(konec) else text
    }

    private val Z_OBRAZKU = Regex("""\s*,?\s*\b(?:taken from|as shown in|shown in|seen in|from|in|of)\s+<Picture\s*\d+>""", RegexOption.IGNORE_CASE)
    private val RADEK_OBRAZKU = Regex("""^\s*<Picture\s*(\d+)>""")

    fun bezCizichFotek(text: String, jmenaFotek: List<String>, bezFotky: List<String>, prvniPostava: Int): String {
        if (jmenaFotek.isEmpty()) return text
        fun vzor(jm: String) = Regex("""(?<![\p{L}\p{N}])${Regex.escape(jm.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
        val sFotkou = jmenaFotek.map(::vzor)
        val bez = bezFotky.filter { b -> jmenaFotek.none { it.equals(b, ignoreCase = true) } }.map(::vzor)
        val fotkyPostav = (prvniPostava until prvniPostava + jmenaFotek.size).toSet()
        if (bez.isEmpty()) return text
        fun blok(t: String, pole: String): IntRange? {
            val i = t.indexOf("$pole:").takeIf { it >= 0 } ?: return null
            val konec = SbKontrolaPromptu.POLE.map { t.indexOf("$it:", i + pole.length + 1) }.filter { it > i }.minOrNull() ?: t.length
            return i until konec
        }
        fun prepis(t: String, pole: String, radek: (String) -> String?): String {
            val r = blok(t, pole) ?: return t
            return t.substring(0, r.first) + t.substring(r).split('\n').mapNotNull(radek).joinToString("\n") + t.substring(r.last + 1)
        }

        val cisloSubjektu = Regex("""^\s*<Subject\s*(\d+)>""")
        val bezCisla = blok(text, "subject_definitions")?.let { text.substring(it) }.orEmpty().split('\n')
            .filter { r -> RADEK.containsMatchIn(r) && sFotkou.none { it.containsMatchIn(r) } && bez.any { it.containsMatchIn(r) } }
            .mapNotNull { cisloSubjektu.find(it)?.groupValues?.get(1) }.toSet()
        fun bezFotkyPostav(r: String): String =
            if (!r.contains("<Picture") || cisloSubjektu.find(r)?.groupValues?.get(1) !in bezCisla) r
            else Z_OBRAZKU.replace(r) { m -> if ((OBRAZEK.find(m.value)?.groupValues?.get(1)?.toIntOrNull() ?: 0) in fotkyPostav) "" else m.value }
                .replace(OBRAZEK) { m -> if ((m.groupValues[1].toIntOrNull() ?: 0) in fotkyPostav) "" else m.value }
                .replace(Regex(""" {2,}"""), " ").replace(" ,", ",").replace(" .", ".")
        var v = prepis(text, "subject_definitions", ::bezFotkyPostav)
        v = prepis(v, "retention_analysis", ::bezFotkyPostav)

        jmenaFotek.forEachIndexed { j, jm ->
            val n = prvniPostava + j
            val sd = blok(v, "subject_definitions")?.let { v.substring(it) } ?: return@forEachIndexed
            if (sd.split('\n').any { RADEK.containsMatchIn(it) && Regex("""<Picture\s*$n>""").containsMatchIn(it) }) return@forEachIndexed
            var hotovo = false
            v = prepis(v, "subject_definitions") { r ->
                val m = if (!hotovo && RADEK.containsMatchIn(r)) vzor(jm).find(r) else null
                if (m == null) r else { hotovo = true; r.substring(0, m.range.last + 1) + " from <Picture $n>" + r.substring(m.range.last + 1) }
            }
        }

        if (prvniPostava == 1) {
            val sd = blok(v, "subject_definitions")?.let { v.substring(it) }.orEmpty()
            val nese = fotkyPostav.filter { n -> sd.split('\n').any { RADEK.containsMatchIn(it) && Regex("""<Picture\s*$n>""").containsMatchIn(it) } }.toSet()
            fun bezRadkuFotky(r: String): String? {
                val n = RADEK_OBRAZKU.find(r)?.groupValues?.get(1)?.toIntOrNull()
                return if (n != null && n in nese) null else r
            }
            v = prepis(v, "subject_definitions", ::bezRadkuFotky)
            v = prepis(v, "retention_analysis", ::bezRadkuFotky)
        }
        return v
    }
}
