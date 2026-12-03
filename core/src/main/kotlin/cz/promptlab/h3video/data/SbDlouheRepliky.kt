package cz.promptlab.h3video.data

import java.io.File

object SbDlouheRepliky {

    const val MAX_ZNAKU = 170

    private const val CIL_PODIL = 0.8

    fun maxReciS(s: SbFilmScene): Double = SbFilmPlan.MAX_USEK_S - SbDialogy.NASTUP_RYCHLE_S -
        (if (s.zamcenaStopa) SbDialogy.DOZVUK_USEK_ZAMCENA_S else SbDialogy.DOZVUK_USEK_S)

    data class Vysledek(val scena: SbFilmScene, val rozdelene: List<Pair<String, Int>>)

    fun uprav(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): Vysledek {
        if (!s.dialogyHiggs || s.panely.isEmpty()) return Vysledek(s, emptyList())
        val maxRec = maxReciS(s)
        val rozdelene = mutableListOf<Pair<String, Int>>()
        var nahravky = s.nahravky
        val panely = s.panely.map { p ->
            val repl = SbFilmPrepis.repliky(p.repliky)

            if (repl.isEmpty() || SbFilmPrepis.oddelDej(p.repliky).second.isNotBlank()) return@map p
            val casti = repl.mapIndexed { i, (_, text) ->
                val n = SbDialogy.nahravkaZ(s.nahravky[SbDialogy.klic(p.cislo, i)])
                    ?.takeIf { norm(it.text) == norm(text) && existuje(it.soubor) }
                val pocet = when {
                    n != null -> if (n.delkaS > maxRec + 1e-9) Math.ceil(n.delkaS / (maxRec * CIL_PODIL)).toInt() else 1
                    text.length > MAX_ZNAKU -> Math.ceil(text.length.toDouble() / MAX_ZNAKU).toInt()
                    else -> 1
                }
                if (pocet < 2) listOf(text) else rozdelText(text, pocet)
            }
            if (casti.all { it.size < 2 }) return@map p
            val podani = if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() }
            val noveRepl = mutableListOf<Pair<String, String>>()
            val novePodani = mutableListOf<String>()
            val noveNahravky = mutableMapOf<String, String>()
            repl.forEachIndexed { i, (kdo, text) ->
                val c = casti[i]
                if (c.size > 1) rozdelene += text to c.size
                else s.nahravky[SbDialogy.klic(p.cislo, i)]?.let { noveNahravky[SbDialogy.klic(p.cislo, noveRepl.size)] = it }
                c.forEach { cast ->
                    noveRepl += kdo.trim() to cast
                    novePodani += podani.getOrNull(i).orEmpty()
                }
            }
            val predpona = "${p.cislo}:"
            nahravky = nahravky.filterKeys { !it.startsWith(predpona) } + noveNahravky
            p.copy(
                repliky = noveRepl.joinToString("; ") { (kdo, co) -> "$kdo: „$co“" },
                podani = if (podani.isEmpty()) "" else novePodani.joinToString("; "),
            )
        }
        if (rozdelene.isEmpty()) return Vysledek(s, emptyList())
        return Vysledek(s.copy(panely = panely, nahravky = nahravky), rozdelene)
    }

    fun rozdelText(text: String, pocet: Int): List<String> {
        var kusy = Regex("""(?<=[.!?…])\s+""").split(text.trim()).filter { it.isNotBlank() }
        val cil = text.length.toDouble() / pocet
        if (kusy.size < pocet || kusy.any { it.length > cil * 1.5 }) {
            kusy = kusy.flatMap { k -> if (k.length > cil * 1.2) Regex("""(?<=,)\s+""").split(k).filter { it.isNotBlank() } else listOf(k) }
        }
        if (kusy.size < 2) return listOf(text)
        val skupiny = mutableListOf<MutableList<String>>()
        var delka = 0
        kusy.forEachIndexed { i, k ->
            val zbyvaKusu = kusy.size - i
            val zbyvaSkupin = pocet - skupiny.size
            val novou = skupiny.isEmpty() ||
                (zbyvaSkupin > 0 && (zbyvaKusu <= zbyvaSkupin || Math.abs(delka + k.length - cil) > Math.abs(delka - cil)))
            if (novou) { skupiny += mutableListOf(k); delka = k.length } else { skupiny.last() += k; delka += k.length + 1 }
        }
        return skupiny.map { it.joinToString(" ") }
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")
}
