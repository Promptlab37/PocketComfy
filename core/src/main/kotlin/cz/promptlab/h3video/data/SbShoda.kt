package cz.promptlab.h3video.data

object SbShoda {

    fun vyber(kandidati: List<String>): String? {
        if (kandidati.isEmpty()) return null
        if (kandidati.size == 1) return kandidati[0]
        val klice = kandidati.map { klic(it) }
        for (i in kandidati.indices) {
            if (klice.count { it == klice[i] } >= 2) return kandidati[i]
        }
        return null
    }

    fun sporna(kandidati: List<String>): String? {
        val slova = kandidati.filter { it.isNotBlank() }.map { k ->
            val repl = SbFilmPrepis.repliky(k)
            (if (repl.isNotEmpty()) repl.joinToString(" ") { it.second } else k).let { text(it) }
                .split(' ').map { it.trim('.', ',', '!', '?', ';', ':', '…', '-', '–', '—') }.filter { it.isNotEmpty() }
        }.filter { it.isNotEmpty() }
        if (slova.size < 2) return null
        val delka = slova.groupingBy { it.size }.eachCount().maxByOrNull { it.value }!!.key
        val stejne = slova.filter { it.size == delka }
        if (stejne.size < 2) return null
        val rozdily = (0 until delka).mapNotNull { i ->
            val varianty = stejne.map { it[i] }.distinct()
            if (varianty.size > 1 && varianty.map { it.lowercase() }.distinct().size > 1) varianty.joinToString(" / ") else null
        }
        return rozdily.takeIf { it.isNotEmpty() }?.joinToString("; ")
    }

    fun klic(t: String): String {
        val repl = SbFilmPrepis.repliky(SbFilmPlan.sMluvcimVUvozovkach(t))

        return if (repl.isNotEmpty()) repl.joinToString(" ; ") { (kdo, co) ->
            (if (kdo.trim().equals(SbFilmPlan.VYCHOZI_MLUVCI, true)) "" else kdo.trim().lowercase() + ": ") + text(co)
        }
        else text(t).trim('(', ')', ' ').trimEnd('.').lowercase()
    }

    private fun text(t: String) = SbFilmPrepis.opravHacky(t).replace("…", "...")
        .replace(Regex("""[„“”"«»]"""), "").replace('‘', '\'').replace('’', '\'')
        .replace(Regex("""\s+"""), " ").trim()
}
