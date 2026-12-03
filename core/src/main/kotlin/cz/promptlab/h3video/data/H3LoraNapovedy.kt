package cz.promptlab.h3video.data

object H3LoraNapovedy {

    data class Pravidlo(val kotvy: List<String>, val fraze: List<String>)

    data class Napoveda(val soubor: String, val pravidla: List<Pravidlo>, val zdroj: String)

    val ZAZNAMY: List<Napoveda> = emptyList()

    private val PODLE_JMENA: Map<String, Napoveda> = ZAZNAMY.associateBy { it.soubor }

    private fun jmeno(soubor: String) = soubor.substringAfterLast('/').substringAfterLast('\\')

    fun pro(soubor: String?): Napoveda? = soubor?.takeIf { it.isNotBlank() }?.let { PODLE_JMENA[jmeno(it)] }

    private val SHOT = SbZnackaZaberu.ZNACKA
    private val REPLIKA = Regex("(?s)<d>.*?</d>")

    private fun maKotvu(text: String, kotva: String): Boolean =
        Regex("(?i)(?<![\\p{L}\\p{N}])" + Regex.escape(kotva)).containsMatchIn(text)

    private fun obsahuje(text: String, fraze: String): Boolean =
        Regex("(?i)(?<![\\p{L}\\p{N}])" + Regex.escape(fraze) + "(?![\\p{L}\\p{N}])").containsMatchIn(text)

    fun sNapovedami(text: String, lory: List<SbLora>): String {
        val pravidla = SbLory.doGrafu(lory).mapNotNull { pro(it.soubor) }.distinctBy { it.soubor }.flatMap { it.pravidla }
        if (pravidla.isEmpty()) return text
        var vysledek = text
        for (p in pravidla) vysledek = doplnJedno(vysledek, p)
        return vysledek
    }

    private fun doplnJedno(text: String, p: Pravidlo): String {
        val zacatky = SHOT.findAll(text).map { it.range.first }.toList()
        for ((i, od) in zacatky.withIndex()) {

            val dalsi = zacatky.getOrNull(i + 1) ?: text.length
            val radek = text.indexOf('\n', od).let { if (it < 0) text.length else it }
            val konec = minOf(dalsi, radek)
            val zaber = text.substring(od, konec)
            val bezReplik = REPLIKA.replace(zaber, " ")
            if (!p.kotvy.all { maKotvu(bezReplik, it) }) continue
            val chybi = p.fraze.filter { !obsahuje(bezReplik, it) }
            if (chybi.isEmpty()) return text
            val telo = zaber.trimEnd()
            val mezera = zaber.substring(telo.length)
            val veta = chybi.joinToString(", ").replaceFirstChar { it.uppercaseChar() } + "."
            val konciVetou = telo.endsWith('.') || telo.endsWith('!') || telo.endsWith('?') || telo.endsWith("</d>")
            return text.substring(0, od) + telo + (if (konciVetou) " " else ". ") + veta + mezera + text.substring(konec)
        }
        return text
    }
}
