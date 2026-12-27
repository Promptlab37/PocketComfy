package cz.promptlab.h3video.data

import java.io.File

object SbMistoDeje {

    const val MAX_REKVIZIT = 2

    const val MAX_OBRAZKU = 1 + MAX_REKVIZIT

    data class Rekvizita(val obrazek: Int, val popis: String)

    data class Misto(val prostredi: Int?, val popisProstredi: String, val rekvizity: List<Rekvizita>) {
        val pocet: Int get() = (if (prostredi != null) 1 else 0) + rekvizity.size
    }

    data class Postava(val jmeno: String, val obrazky: List<Int>, val zena: Boolean?, val jenTvar: Boolean = false)

    fun obrazky(s: SbFilmScene): List<File> =
        if (s.zdroj != SbZdroj.DEJ) emptyList()
        else listOfNotNull(s.prostrediDeje?.soubor) + s.rekvizityDeje.take(MAX_REKVIZIT).map { it.soubor }

    fun poZmeneDeje(s: SbFilmScene, dej: String): SbFilmScene {
        if (s.souboryMistaDeje.isEmpty()) return s.copy(dej = dej)
        val puvodni = s.dejMista.ifBlank { s.dej }

        if (podobnost(dej, puvodni) >= 0.5) return s.copy(dej = dej)
        return s.copy(dej = dej, prostrediDeje = null, rekvizityDeje = emptyList(), popisyDeje = emptyMap(), dejMista = "")
    }

    fun podobnost(a: String, b: String): Double {
        fun slova(t: String) = Regex("""\p{L}+""").findAll(
            java.text.Normalizer.normalize(t.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}+"""), ""),
        ).map { it.value }.filter { it.length > 2 }.toSet()
        val x = slova(a)
        val y = slova(b)
        if (x.isEmpty() && y.isEmpty()) return 1.0
        return (x intersect y).size.toDouble() / (x union y).size
    }

    private fun popisSouboru(s: SbFilmScene, f: File): String? =
        s.popisyDeje[f.absolutePath] ?: s.popisyDeje[f.path.replace('\\', '/')] ?: s.popisyDeje[f.name]

    fun misto(s: SbFilmScene): Misto? {
        if (obrazky(s).isEmpty()) return null
        var n = (if (s.seStoryboardem) 1 else 0) + SbKnihovnaFilm.fotky(s).size
        val prostredi = s.prostrediDeje?.let { ++n }
        val rekvizity = s.rekvizityDeje.take(MAX_REKVIZIT).map { r ->
            Rekvizita(++n, popisSouboru(s, r.soubor)?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() } ?: "a prop")
        }
        val popis = s.prostrediDeje?.let { popisSouboru(s, it.soubor) }?.trim()?.trimEnd('.').orEmpty()
        return Misto(prostredi, popis, rekvizity)
    }

    fun roleOtazky(s: SbFilmScene): Map<Int, String> {
        val m = misto(s) ?: return emptyMap()
        val o = mutableMapOf<Int, String>()
        m.prostredi?.let { p -> RoleReference.PROSTREDI.otazka?.let { o[p - 1] = it } }
        m.rekvizity.forEach { r -> RoleReference.REKVIZITA.otazka?.let { o[r.obrazek - 1] = it } }
        return o
    }

    fun postavy(s: SbFilmScene): List<Postava> {
        val prvni = if (s.seStoryboardem) 2 else 1
        val vzhled = SbKnihovnaFilm.vzhled(s)
        return SbKnihovnaFilm.fotky(s).withIndex()
            .mapNotNull { (i, f) ->
                val tvar = f.jenTvar || f.soubor.absolutePath in s.refModFotek
                f.jmeno?.trim()?.takeIf { it.isNotEmpty() }?.let { Triple(it, prvni + i, tvar) }
            }
            .groupBy({ it.first.lowercase() }, { it })
            .map { (_, l) ->
                val jm = l.first().first
                val v = vzhled.entries.firstOrNull { it.key.trim().equals(jm, ignoreCase = true) }?.value.orEmpty()
                Postava(jm, l.map { it.second }, SbScenar.zena(jm, v), jenTvar = l.all { it.third })
            }
    }

    fun definiceProstredi(subjekt: Int, obrazek: Int, popis: String): String =
        "<Subject $subjekt> is the place in <Picture $obrazek>, where the whole scene takes place" +
            (if (popis.isNotBlank()) ": $popis." else ".")

    fun retenceProstredi(subjekt: Int): String =
        "<Subject $subjekt>: fully_preserved - the place, its furniture and its light are retained."

    fun definiceRekvizity(subjekt: Int, r: Rekvizita): String = "<Subject $subjekt> is ${r.popis} from <Picture ${r.obrazek}>."

    fun retenceRekvizity(subjekt: Int): String =
        "<Subject $subjekt>: fully_preserved - its shape, size and colours stay identical in every shot."

    fun vetaPostavy(p: Postava, prostredi: Int): String {
        val (jeho, on) = when (p.zena) { true -> "her" to "she is"; false -> "his" to "he is"; null -> "their" to "they are" }
        val fotky = p.obrazky.joinToString(" and ") { "<Picture $it>" }
        val co = if (p.jenTvar) "face" else "look"
        return "Only $jeho $co comes from $fotky; $on always shown inside <Subject $prostredi>, framed as each shot describes."
    }

    fun hlidka(m: Misto, lidi: Int, postavy: List<Postava>): String {
        val sb = StringBuilder()
        var k = lidi
        val e = m.prostredi?.let { p ->
            val subj = ++k
            sb.append(" <Picture $p> is the place where the whole film takes place")
            if (m.popisProstredi.isNotBlank()) sb.append(" (").append(m.popisProstredi).append(")")
            sb.append(": in subject_definitions write \"").append(definiceProstredi(subj, p, ""))
                .append("\" and in retention_analysis \"").append(retenceProstredi(subj))
                .append("\" Every shot happens inside <Subject $subj>, seen from the shot's own camera position.")
            subj
        }
        m.rekvizity.forEach { r ->
            val subj = ++k
            sb.append(" <Picture ${r.obrazek}> is ${r.popis}, a prop of the film: in subject_definitions write \"")
                .append(definiceRekvizity(subj, r)).append("\" and in retention_analysis \"").append(retenceRekvizity(subj)).append("\"")
        }
        val sFotkou = postavy.filter { it.obrazky.isNotEmpty() }
        if (e != null && sFotkou.isNotEmpty()) {
            sb.append(" In retention_analysis end the line of each character with this sentence: ")
            sb.append(sFotkou.joinToString(" ") { "${it.jmeno} - \"${vetaPostavy(it, e)}\"" })
        }
        return sb.toString()
    }

    private const val SD = "subject_definitions"
    private const val RA = "retention_analysis"
    private val RADEK = Regex("""(?m)^[ \t]*<Subject\s*(\d+)>[^\n]*""")
    private val ZNACKA = Regex("""<Subject\s*(\d+)>""")

    private fun pole(text: String, nazev: String): IntRange? {
        val i = Regex("""(?m)^[ \t]*$nazev:""").find(text)?.range?.first ?: return null
        val za = text.indexOf(':', i) + 1
        val konec = SbKontrolaPromptu.POLE.filter { it != nazev }
            .mapNotNull { Regex("""(?m)^[ \t]*$it:""").find(text, za)?.range?.first }.minOrNull() ?: text.length
        return za until konec
    }

    private fun obrazekVzor(n: Int) = Regex("""<Picture\s*$n>(?!\d)""")

    fun oprav(text: String, s: SbFilmScene): String {
        val m = misto(s) ?: return text
        return oprav(text, m, postavy(s))
    }

    fun oprav(text: String, m: Misto, postavy: List<Postava>): String {
        if (pole(text, SD) == null || pole(text, RA) == null) return text
        var t = text
        val jmena = postavy.map { it.jmeno }
        var e: Int? = null
        m.prostredi?.let { p ->
            val (nt, k) = zajisti(t, p, jmena, { definiceProstredi(it, p, m.popisProstredi) }, ::retenceProstredi)
            t = nt; e = k
        }
        m.rekvizity.forEach { r -> t = zajisti(t, r.obrazek, jmena, { definiceRekvizity(it, r) }, ::retenceRekvizity).first }
        val ek = e ?: return t
        postavy.filter { it.obrazky.isNotEmpty() }.forEach { p ->
            val k = SbDefinicePostav.subjektPostavy(t, p.jmeno) ?: return@forEach
            val veta = vetaPostavy(p, ek)
            t = upravRadek(t, RA, k) { radek ->
                when {
                    radek == null -> "<Subject $k>: $veta"
                    radek.contains("always shown inside <Subject") -> radek
                    else -> radek.trimEnd().let { if (it.endsWith(".")) it else "$it." } + " " + veta
                }
            }
        }
        return pozadiZaberu(t, m, postavy, ek)
    }

    private const val DD = "detailed_description"
    private val ZABER = Regex("""(?m)^[ \t]*\[Shot\s*\d+\][^\n]*""")
    private val NA_OKRAJI = Regex(""",\s*[^,.;]*\bvisible\b[^,.;]*\bedge of the frame""")

    fun pozadiZaberu(text: String, m: Misto, postavy: List<Postava>, e: Int): String {
        val r = pole(text, DD) ?: return text
        val sFotkou = postavy.filter { it.obrazky.isNotEmpty() }
            .mapNotNull { p -> SbDefinicePostav.subjektPostavy(text, p.jmeno)?.let { it to p } }.toMap()
        val misto = Regex("""<Subject\s*$e>(?!\d)|\bbehind (her|him|them)\b""", RegexOption.IGNORE_CASE)
        val popis = m.popisProstredi.trim().trimEnd('.')
        val blok = text.substring(r.first, r.last + 1)
        val novy = ZABER.replace(blok) { mr ->
            var z = NA_OKRAJI.replace(mr.value, "")
            val p = ZNACKA.find(z.substringAfter(']'))?.groupValues?.get(1)?.toInt()?.let { sFotkou[it] }
            if (p != null && !misto.containsMatchIn(z)) {
                val on = when (p.zena) { true -> "her"; false -> "him"; null -> "them" }
                z = z.trimEnd() + " Behind $on is <Subject $e>" + (if (popis.isNotEmpty()) ", $popis." else ".")
            }
            z
        }
        return if (novy == blok) text else text.substring(0, r.first) + novy + text.substring(r.last + 1)
    }

    private fun zajisti(
        text: String, obr: Int, jmena: List<String>, definice: (Int) -> String, retence: (Int) -> String,
    ): Pair<String, Int> {
        val vzor = obrazekVzor(obr)
        val sd = pole(text, SD)!!
        val postavy = jmena.mapNotNull { SbDefinicePostav.subjektPostavy(text, it) }.toSet()
        val k = RADEK.findAll(text.substring(sd.first, sd.last + 1))
            .filter { vzor.containsMatchIn(it.value) }
            .map { ZNACKA.find(it.value)!!.groupValues[1].toInt() }
            .firstOrNull { it !in postavy }
            ?: ((ZNACKA.findAll(text).map { it.groupValues[1].toInt() }.maxOrNull() ?: 0) + 1)
        var t = bezRadkuObrazku(text, SD, obr)
        t = bezRadkuObrazku(t, RA, obr)
        t = upravRadek(t, SD, k) { definice(k) }
        t = upravRadek(t, RA, k) { retence(k) }
        return t to k
    }

    private fun bezRadkuObrazku(text: String, nazev: String, obr: Int): String {
        val r = pole(text, nazev) ?: return text
        val blok = text.substring(r.first, r.last + 1)
        val novy = blok.split('\n').filterNot { Regex("""^[ \t]*<Picture\s*$obr>(?!\d)""").containsMatchIn(it) }.joinToString("\n")
        return if (novy == blok) text else text.substring(0, r.first) + novy + text.substring(r.last + 1)
    }

    private fun upravRadek(text: String, nazev: String, k: Int, novy: (String?) -> String): String {
        val r = pole(text, nazev) ?: return text
        val blok = text.substring(r.first, r.last + 1)
        val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k }
        val odsazeni = (radek ?: RADEK.find(blok))?.value?.takeWhile { it == ' ' || it == '\t' }.orEmpty()
        val novyBlok = if (radek != null) {
            blok.replaceRange(radek.range, odsazeni + novy(radek.value.trim()))
        } else {
            val obsah = blok.trimEnd()
            obsah + "\n" + odsazeni + novy(null) + blok.substring(obsah.length)
        }
        return text.substring(0, r.first) + novyBlok + text.substring(r.last + 1)
    }
}
