package cz.promptlab.h3video.data

object SbPokyn {

    fun otazka(pokyn: String, panely: List<SbPanel>, postavy: Collection<String>): String {
        val n = panely.size
        val ted = panely.joinToString("\n") { p ->
            "PANEL ${p.cislo}: ${p.popis.trim().ifBlank { "-" }} | ${p.repliky.trim().ifBlank { "none" }}"
        }
        val jmena = postavy.filter { SbFilmPrepis.jePostava(it) }.distinct()
        return buildString {
            append("This is a storyboard sheet with $n panels. The author wrote, in their own words, what should happen in the film:\n")
            append("\"").append(pokyn.trim()).append("\"\n\n")
            append("What the panels show now (read from the drawing):\n").append(ted).append("\n")
            if (jmena.isNotEmpty()) append("Characters: ").append(jmena.joinToString(", ")).append(" (use exactly these names).\n")
            append("\nRewrite the action of every panel so the film follows the author's intention and still matches what is drawn in that panel. ")
            append("ACTION is one short English sentence: who does what, only visible action, no quotes.\n")
            append("DIALOGUE: words the author wrote for that panel, verbatim in the author's language, as Name: \"words\". ")
            append("Never invent dialogue the author did not write; a panel without the author's words has DIALOGUE: none.\n")
            append("If the author's text only tells how to read the sheet and says nothing about the story, repeat the current actions unchanged.\n")
            append("Answer with exactly $n lines, one line per panel, and nothing else. Example:\n")
            append("PANEL 1 | ACTION: The man hands the woman a letter. | DIALOGUE: Muž: \"To je pro tebe.\"\n")
            append("PANEL 2 | ACTION: The woman reads the letter and smiles. | DIALOGUE: none")
        }
    }

    data class Uprava(val deje: Map<Int, String>, val repliky: Map<Int, String>)

    private val PANEL = Regex("""(?i)PANEL\s*(\d+)\s*[|:.-]?\s*(.*?)(?=\s*PANEL\s*\d+\s*[|:.-]|$)""", RegexOption.DOT_MATCHES_ALL)
    private val AKCE = Regex("""(?i)ACTION\s*:\s*(.*?)(?=\|\s*DIALOGUE\s*:|$)""", RegexOption.DOT_MATCHES_ALL)
    private val DIALOG = Regex("""(?i)DIALOGUE\s*:\s*(.*)$""", RegexOption.DOT_MATCHES_ALL)

    fun rozeber(odpoved: String, pokyn: String, panely: List<SbPanel>): Uprava? {
        val cisla = panely.map { it.cislo }.toSet()

        val radky = PANEL.findAll(odpoved).mapNotNull { m ->
            val c = m.groupValues[1].toInt().takeIf { it in cisla } ?: return@mapNotNull null
            val t = m.groupValues[2].trim().trimEnd('|').trim()
            val akce = AKCE.find(t)?.groupValues?.get(1)
            val dialog = DIALOG.find(t)?.groupValues?.get(1)
            if (akce != null || dialog != null) Triple(c, akce.orEmpty().trim().trimEnd('|').trim(), dialog.orEmpty().trim())
            else t.split("|").map { it.trim() }.let { Triple(c, it.getOrElse(0) { "" }, it.drop(1).joinToString(" | ").trim()) }
        }.toList().distinctBy { it.first }
        if (radky.size * 2 < panely.size) return null
        val slovaPokynu = slova(pokyn)
        val deje = mutableMapOf<Int, String>()
        val repliky = mutableMapOf<Int, String>()
        radky.forEach { (c, dej0, dialog0) ->

            val replikaVDeji = SbFilmPrepis.repliky(SbFilmPrepis.vnitrniUvozovky(dej0)).isNotEmpty()
            val dej = if (replikaVDeji) "" else dej0
            val dialog = if (replikaVDeji && jePrazdne(dialog0)) dej0 else dialog0
            val d = dej.trim().trim('"').trim()
            if (d.isNotBlank() && !jePrazdne(d)) deje[c] = if (d.last() in ".!?") d else "$d."
            if (jePrazdne(dialog) || panely.first { it.cislo == c }.repliky.isNotBlank()) return@forEach
            val r = SbFilmPrepis.repliky(SbFilmPrepis.vnitrniUvozovky(dialog))
                .filter { (_, co) -> zPokynu(co, slovaPokynu) }
            if (r.isNotEmpty()) repliky[c] = r.joinToString("; ") { (kdo, co) -> "$kdo: „${co.trim().trim('"', '„', '“', '”')}“" }
        }
        return Uprava(deje, repliky)
    }

    private fun jePrazdne(t: String): Boolean =
        t.trim().trim('.', '"', '-').lowercase() in setOf("", "none", "keep", "same", "no dialogue", "n/a", "-", "žádná", "nic")

    private fun slova(t: String): List<String> =
        Regex("""\p{L}+""").findAll(t.lowercase()).map { it.value }.toList()

    private fun zPokynu(replika: String, slovaPokynu: List<String>): Boolean {
        val s = slova(replika)
        if (s.isEmpty()) return false
        val v = slovaPokynu.toSet()
        return s.count { it in v } * 5 >= s.size * 4
    }
}
