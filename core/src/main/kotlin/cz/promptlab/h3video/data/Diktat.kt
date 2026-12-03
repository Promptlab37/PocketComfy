package cz.promptlab.h3video.data

object Diktat {

    data class Usek(val text: String, val zmeneno: Boolean)

    data class Vysledek(
        val surovy: String,
        val cisty: String,

        val jazyk: String?,
        val trvaniS: Double,

        val cisteno: Boolean,
    ) {
        val useky: List<Usek> get() = rozdil(surovy, cisty)
        val zmenenoSlov: Int get() = useky.filter { it.zmeneno }.sumOf { it.text.trim().split(Regex("\\s+")).count { s -> s.isNotBlank() } }
    }

    fun system(jmena: List<String>): String = buildString {
        append(
            """You clean up dictated text. The speaker dictated a prompt for an AI image or video app, in Czech or English.
Return the text exactly as the speaker intended it:
- remove filler words and hesitations (ehm, hmm, eee, jakoby, vlastně, prostě, no, like, you know, I mean), stutters and immediate repetitions of the same word;
- apply the speaker's own corrections: "modrá, ne, červená" -> "červená"; "velký, teda malý dům" -> "malý dům"; "actually make it night" replaces the earlier daytime; a phrase like "to ne" / "scratch that" cancels what was just said;
- keep the speaker's language, word order, meaning, punctuation style and every piece of content; keep names exactly as given"""
        )
        if (jmena.isNotEmpty()) append(" (names in this project: ${jmena.joinToString(", ")})")
        append(
            """;
- do not add, invent, translate, summarize, shorten, explain or comment on anything; do not answer questions in the text; if nothing needs cleaning, return the text unchanged.
Output only the cleaned text."""
        )
    }

    private const val Z = """(?<![\p{L}\p{N}])"""
    private const val K = """(?![\p{L}\p{N}])"""
    private val NOVY_RADEK = Regex("""(?iu)\s*$Z(nov[ýy] řádek|nová řádka|na nov[ýy] řádek|new line|newline)$K[,.]?\s*""")
    private val ODSTAVEC = Regex("""(?iu)\s*$Z(nov[ýy] odstavec|new paragraph)$K[,.]?\s*""")
    private val SMAZ_SLOVO = Regex("""(?iu)[,.]?\s*$Z(?:(?:smaž|škrtni|vymaž|zruš) poslední slovo|delete (?:the )?last word)$K[,.]?""")

    private val SMAZ_VETU = Regex("""(?iu)[,.]?\s*$Z(?:(?:smaž|vymaž|zruš)(?: to| tohle| poslední větu| tu větu)|škrtni(?: to| tohle| poslední větu| tu větu)?|scratch that|delete that|delete (?:the )?last sentence)$K[,.]?""")
    private val KONEC_VETY = Regex("""[.!?…]\s+""")

    private fun velke(t: String) = if (t.isEmpty()) t else t[0].uppercaseChar() + t.substring(1)

    fun pravidla(surovy: String): String {
        var text = surovy.trim()
        for ((vzor, zalomeni) in listOf(ODSTAVEC to "\n\n", NOVY_RADEK to "\n")) {
            while (true) {
                val m = vzor.find(text) ?: break
                val pred = text.substring(0, m.range.first).trimEnd()
                val po = text.substring(m.range.last + 1).trimStart()
                text = if (pred.isEmpty()) velke(po) else pred + zalomeni + velke(po)
            }
        }
        while (true) {
            val slovo = SMAZ_SLOVO.find(text)
            val veta = SMAZ_VETU.find(text)
            val prvni = listOfNotNull(slovo, veta).minByOrNull { it.range.first } ?: break
            val pred = text.substring(0, prvni.range.first).trimEnd()
            val po = text.substring(prvni.range.last + 1).trimStart()
            if (prvni === slovo) {
                text = spoj(pred.replace(Regex("""\s*\S+$"""), ""), po)
            } else {

                val konec = KONEC_VETY.findAll(pred).lastOrNull()
                val zkraceno = if (konec != null && konec.range.last < pred.length - 1) pred.substring(0, konec.range.last + 1).trimEnd() else ""
                text = spoj(zkraceno, velke(po))
            }
        }
        return text.replace(Regex("[ \\t]+\n"), "\n").replace(Regex("\n{3,}"), "\n\n").trim()
    }

    fun spoj(stavajici: String, novy: String): String {
        val a = stavajici.trimEnd(' ')
        val b = novy.trim()
        return when {
            a.isBlank() -> b
            b.isBlank() -> a
            a.endsWith("\n") -> a + b
            else -> "$a $b"
        }
    }

    fun rozdil(surovy: String, cisty: String): List<Usek> {
        val a = slova(surovy)
        val b = slovaSMezerami(cisty)
        if (b.isEmpty()) return emptyList()
        val ka = a.map(::klic)
        val kb = b.map { klic(it.first) }
        val n = ka.size; val m = kb.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            lcs[i][j] = if (ka[i] == kb[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val stejne = BooleanArray(m)
        var i = 0; var j = 0
        while (i < n && j < m) {
            when {
                ka[i] == kb[j] -> { stejne[j] = true; i++; j++ }
                lcs[i + 1][j] >= lcs[i][j + 1] -> i++
                else -> j++
            }
        }
        val vysledek = mutableListOf<Usek>()
        b.forEachIndexed { k, (slovo, mezera) ->
            val zmeneno = !stejne[k]
            val posledni = vysledek.lastOrNull()
            if (posledni != null && posledni.zmeneno == zmeneno) vysledek[vysledek.size - 1] = posledni.copy(text = posledni.text + slovo + mezera)
            else vysledek += Usek(slovo + mezera, zmeneno)
        }
        return vysledek
    }

    private fun slova(t: String): List<String> = t.split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun slovaSMezerami(t: String): List<Pair<String, String>> =
        Regex("""(\S+)(\s*)""").findAll(t).map { it.groupValues[1] to it.groupValues[2] }.toList()

    private fun klic(s: String) = s.lowercase().trim { !it.isLetterOrDigit() }
}
