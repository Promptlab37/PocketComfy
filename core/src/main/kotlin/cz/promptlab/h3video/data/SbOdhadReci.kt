package cz.promptlab.h3video.data

import java.io.File

object SbOdhadReci {

    const val SLABIK_ZA_S = 4.55

    const val CARKA_S = 0.2

    enum class Problem {

        PANEL,

        USEK,
    }

    data class Odhad(
        val cislo: Int,

        val recS: Double,

        val potrebaS: Double,
        val panelS: Double,

        val maxReplikyS: Double,

        val namluveno: Boolean,
        val problem: Problem?,

        val replika: String,

        val replikaS: Double,
    )

    fun replika(text: String): Double = SbFilmPlan.slabiky(text) / SLABIK_ZA_S + CARKA_S * text.count { it == ',' }

    private fun mezera(a: Pair<String, String>, b: Pair<String, String>): Double =
        if (a.first.trim().equals(b.first.trim(), ignoreCase = true)) SbDialogy.MEZERA_STEJNY_S else SbDialogy.MEZERA_STRIDANI_S

    fun panel(s: SbFilmScene, p: SbPanel, existuje: (File) -> Boolean = { it.exists() }): Odhad? {
        val repl = SbFilmPrepis.repliky(p.repliky)
        if (repl.isEmpty()) return null
        var vse = true
        val delky = repl.mapIndexed { i, (kdo, text) ->
            val n = if (s.dialogyHiggs) runCatching { SbDialogy.platna(s, p, i, kdo, text, existuje) }.getOrNull() else null
            if (n == null) vse = false
            n?.delkaS ?: replika(text)
        }
        val rec = delky.sum() + repl.zipWithNext { a, b -> mezera(a, b) }.sum()
        val potreba = SbDialogy.NASTUP_S + rec + SbDialogy.DOZVUK_NA_RECI_S
        val maxRec = SbDlouheRepliky.maxReciS(s)
        val nejdelsi = delky.indices.maxByOrNull { delky[it] } ?: 0

        val dlouha = repl.indices.firstOrNull { i ->
            delky[i] > maxRec + 0.01 && (!s.dialogyHiggs || !rozdelitelna(repl[i].second, delky[i], maxRec))
        }
        val i = dlouha ?: nejdelsi
        val problem = when {
            dlouha != null -> Problem.USEK

            !s.dialogyHiggs && SbDialogy.NASTUP_RYCHLE_S + rec + SbDialogy.DOZVUK_NA_RECI_S > SbFilmPlan.MAX_USEK_S + 0.01 -> Problem.USEK
            !s.dialogyHiggs && potreba > p.sekundy + 0.05 -> Problem.PANEL
            else -> null
        }
        return Odhad(p.cislo, rec, potreba, p.sekundy, maxRec, vse, problem, repl[i].second, delky[i])
    }

    fun panely(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): List<Odhad> =
        s.panely.mapNotNull { panel(s, it, existuje) }

    private fun rozdelitelna(text: String, delka: Double, maxRec: Double): Boolean {
        val pocet = Math.ceil(delka / (maxRec * 0.8)).toInt().coerceAtLeast(2)
        val casti = SbDlouheRepliky.rozdelText(text, pocet)
        return casti.size >= 2 && casti.all { replika(it) <= maxRec + 0.01 }
    }

    fun stitek(o: Odhad): String =
        if (o.namluveno) t("Řeč %.1f s (namluveno)").format(o.recS) else t("Řeč asi %.1f s").format(o.recS)

    fun duvod(o: Odhad): String? = when (o.problem) {
        null -> null
        Problem.USEK -> if (o.replikaS > o.maxReplikyS + 0.01)
            t("Replika „%s“ má asi %.1f s řeči, do jednoho úseku se vejde nejvýš %.1f s. Zkrať ji, nebo ji rozděl na dvě.")
                .format(zkrat(o.replika), o.replikaS, o.maxReplikyS)
        else t("Řeč panelu má asi %.1f s a do jednoho úseku se nevejde. Rozděl repliky do dvou panelů.").format(o.recS)
        Problem.PANEL -> t("Řeč zabere asi %.1f s, panel má jen %.1f s. Prodluž panel, nebo repliky zkrať.")
            .format(o.potrebaS, o.panelS)
    }

    private fun zkrat(text: String) = if (text.length > 30) text.take(30).trimEnd() + "…" else text
}
