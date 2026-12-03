package cz.promptlab.h3video.data

import java.util.Locale

object SbVynuceni {

    private val SHOT = SbZnackaZaberu.ZNACKA
    private val D = Regex("""<d>(.*?)</d>""", RegexOption.DOT_MATCHES_ALL)
    private val AT = Regex("""\bAt\s+\d{1,2}:\d{2}(?:\.\d+)?""")
    private val KONEC_DD = listOf("overall_soundscape", "non_diegetic_music")
    private val VETA = Regex("""(?<=[.!?])\s+(?=[A-Z<\[(])""")
    private val MLUVENI = Regex("""\b(says|said|speaks|speaking|spoken|asks|replies|answers|adds|line|lines|lips|whispers|shouts)\b""", RegexOption.IGNORE_CASE)
    private val TICHO = Regex("""\b(silent|silence|no dialogue)\b""", RegexOption.IGNORE_CASE)
    private const val SMAZAT = "\u0000SMAZAT\u0000"

    data class Vysledek(val prompt: String, val zahozeneZabery: Int = 0, val zahozene: List<String> = emptyList())

    fun cas(s: Double): String {
        val ms = Math.round(s * 1000)
        return String.format(Locale.ROOT, "%02d:%02d.%03d", ms / 60000, (ms / 1000) % 60, ms % 1000)
    }

    fun vynut(prompt: String, u: SbUsek, jazyk: String?, idMluvcich: Map<String, String>): String =
        vynutS(prompt, u, jazyk, idMluvcich).prompt

    fun vynutS(prompt: String, u: SbUsek, jazyk: String?, idMluvcich: Map<String, String>): Vysledek {
        val iDd = prompt.indexOf("detailed_description:")
        if (iDd < 0 || u.panely.isEmpty()) return Vysledek(prompt)

        val subjekt = Regex("""<Subject\s*(\d+)>\s*\((S\d+)\)""").findAll(prompt)
            .associate { it.groupValues[2] to "<Subject ${it.groupValues[1]}>" }
            .let { podleId -> podleJmena(prompt, idMluvcich) + podleId }
        val konec = KONEC_DD.map { prompt.indexOf("$it:", iDd) }.filter { it > 0 }.minOrNull() ?: prompt.length
        val dd = prompt.substring(iDd, konec)
        val znacky = SHOT.findAll(dd).toList()
        val uvod = if (znacky.isEmpty()) dd.trimEnd() + "\n" else dd.substring(0, znacky.first().range.first)
        var zabery = znacky.mapIndexed { i, m ->
            dd.substring(m.range.last + 1, znacky.getOrNull(i + 1)?.range?.first ?: dd.length).trim()
        }

        val zahozene = (zabery.size - u.panely.size).coerceAtLeast(0)
        var zahozeneTexty = emptyList<String>()
        if (zahozene > 0) {
            val nechat = vyber(zabery, u.panely)
            zahozeneTexty = zabery.filterIndexed { i, _ -> i !in nechat }
            zabery = nechat.map { zabery[it] }
        }
        var t = 0.0
        val vystup = StringBuilder(uvod)
        u.panely.forEachIndexed { k, p ->
            var text = zabery.getOrNull(k)

                ?: "The shot cuts to a ${p.typ.ifBlank { "medium" }} view. ${bezPoznamek(p.popis)}"

            text = if (k == 0) text.replaceFirst(AT, "").replace(Regex("""^\s*,\s*"""), "")
                .replaceFirst(Regex("""^the shot cuts to\s*""", RegexOption.IGNORE_CASE), "").replaceFirstChar { it.uppercaseChar() }
            else if (AT.containsMatchIn(text.take(120))) text.replaceFirst(AT, "At ${cas(t)}")
            else "At ${cas(t)}, " + text.replaceFirstChar { it.lowercaseChar() }
            text = repliky(text, SbFilmPrepis.repliky(p.repliky), jazyk, idMluvcich, subjekt, SbFilmPrepis.zpivaneRepliky(p))
            vystup.append("[Shot ${k + 1}] ").append(text.trim()).append("\n")
            t += p.sekundy
        }
        return Vysledek(prompt.substring(0, iDd) + vystup.toString().trimEnd() + "\n\n" + prompt.substring(konec).trimStart(), zahozene, zahozeneTexty)
    }

    fun vyber(zabery: List<String>, panely: List<SbPanel>): List<Int> {
        val n = panely.size
        val prvni = (0 until minOf(n, zabery.size)).toList()
        if (zabery.size <= n || zabery.size > 16) return prvni
        val skore = SbShodaPanelu.podobnost(zabery, panely.map { it.popis }) ?: return prvni
        var nej = prvni
        fun sk(i: Int, k: Int) = skore[i][k].coerceAtLeast(0.0)
        var nejSkore = prvni.withIndex().sumOf { (k, i) -> sk(i, k) }
        fun zkus(od: Int, vybrane: List<Int>) {
            if (vybrane.size == n) {
                val soucet = vybrane.withIndex().sumOf { (k, i) -> sk(i, k) }

                if (soucet > nejSkore + 1e-9) { nej = vybrane; nejSkore = soucet }
                return
            }
            for (i in od..zabery.size - (n - vybrane.size)) zkus(i + 1, vybrane + i)
        }
        zkus(0, emptyList())
        return nej
    }

    private fun repliky(
        zaber: String, ocek: List<Pair<String, String>>, jazyk: String?, id: Map<String, String>, subjekt: Map<String, String>,
        zpivane: List<String> = emptyList(),
    ): String {
        val jazykZnacka = jazyk ?: D.find(zaber)?.groupValues?.get(1)?.let { Regex("""^\s*\[([^\]]+)]""").find(it)?.groupValues?.get(1) }
        fun dTag(text: String) = "<d>" + (jazykZnacka?.let { "[$it] " } ?: "") + text + "</d>"

        val nalezene = D.findAll(zaber).toList()
        val dvojice = nalezene.indices.flatMap { a -> ocek.indices.map { b -> Triple(a, b, podobnost(nalezene[a].groupValues[1], ocek[b].second)) } }
            .sortedByDescending { it.third }
        val prirazeni = HashMap<Int, Int>()
        val pouzite = HashSet<Int>()
        for ((a, b, _) in dvojice) if (a !in prirazeni && b !in pouzite) { prirazeni[a] = b; pouzite += b }
        var poradi = 0
        var out = D.replace(zaber) { _ ->
            val b = prirazeni[poradi++]
            if (b != null) dTag(ocek[b].second) else SMAZAT
        }
        var vety = out.split(VETA).filterNot { SMAZAT in it }

        if (ocek.isEmpty()) vety = vety.filterNot { "<d>" !in it && MLUVENI.containsMatchIn(it) && !TICHO.containsMatchIn(it) }
        out = vety.joinToString(" ").replace(Regex("""\s{2,}"""), " ").trim()

        val chybi = ocek.filterIndexed { b, _ -> b !in pouzite }
        if (chybi.isNotEmpty()) {
            val vlozit = chybi.joinToString(" ") { (kdo, co) ->
                val sid = id[kdo]
                val kdoText = listOfNotNull(sid?.let { subjekt[it] }, sid?.let { "($it)" }).joinToString(" ").ifBlank { "The speaker" }
                if (zpivane.any { podobnost(it, co) >= 0.999 }) "$kdoText ${SbZpev.ZPEV_H3}, ${dTag(co)}"
                else "$kdoText says: ${dTag(co)}"
            }
            val v = out.split(VETA)
            out = (listOf(v.first()) + vlozit + v.drop(1)).joinToString(" ")
        }
        return out
    }

    fun podleJmena(prompt: String, id: Map<String, String>): Map<String, String> {
        val iSd = prompt.indexOf("subject_definitions:")
        if (iSd < 0 || id.isEmpty()) return emptyMap()
        val konec = listOf("summary:", "retention_analysis:", "detailed_description:").map { prompt.indexOf(it, iSd) }
            .filter { it > iSd }.minOrNull() ?: prompt.length
        val radky = Regex("""(?m)^\s*<Subject\s*(\d+)>\s+is\s+([^\n]*)""").findAll(prompt.substring(iSd, konec))
            .map { it.groupValues[1] to it.groupValues[2].split(',').first() }.toList()
        val out = HashMap<String, String>()
        id.forEach { (jmeno, sx) ->
            if (jmeno.isBlank()) return@forEach
            val vzor = Regex("""(?<![\p{L}\p{N}])${Regex.escape(jmeno.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
            radky.filter { vzor.containsMatchIn(it.second) }.map { it.first }.distinct().singleOrNull()
                ?.let { out[sx] = "<Subject $it>" }
        }
        return out
    }

    private fun podobnost(a: String, b: String): Double {
        fun slova(t: String) = java.text.Normalizer.normalize(t.replace(Regex("""^\s*\[[^\]]*]"""), "").lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("""\p{M}"""), "").split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotEmpty() }.toSet()
        val x = slova(a); val y = slova(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return (x intersect y).size.toDouble() / (x union y).size
    }

    private fun bezPoznamek(popis: String) = popis.replace(Regex("""\s*(Mood|Sound|Title):[^.]*\.?"""), "").trim()
}
