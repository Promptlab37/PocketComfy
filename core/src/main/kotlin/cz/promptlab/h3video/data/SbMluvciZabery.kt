package cz.promptlab.h3video.data

import kotlin.math.roundToLong

object SbMluvciZabery {

    const val PRED_REPLIKOU_S = 0.1

    const val MIN_ZABER_S = 1.0

    const val MIN_KRATKY_S = 0.6

    private val ZVUK = Regex("""\s*Sound:[^\n]*$""")

    val MIMO_OBRAZ = Regex("""(?iu)(?<![\p{L}])(mimo obraz|off-?screen|voice[- ]?over|v\.\s?o\.|o\.\s?s\.|z\s+telefonu|z\s+reproduktoru|ze\s+sluchátka|over the phone)(?![\p{L}])""")

    fun rozdel(u: SbUsek, stopa: SbDialogy.Stopa?, claude: Boolean = false): SbUsek {
        if (stopa == null) return u
        var zacatek = 0.0
        val out = mutableListOf<SbPanel>()
        u.panely.forEach { p ->
            out += rozdelPanel(p, zacatek, stopa, claude)
            zacatek += p.sekundy
        }
        return if (out.size == u.panely.size) u else SbUsek(out)
    }

    private fun ms(s: Double) = (s * 1000).roundToLong() / 1000.0

    fun popisDalsihoMluvciho(kdo: String, popis: String, claude: Boolean): String =
        if (!claude) "Reverse shot: cut to a close-up of $kdo, who speaks next with face and lips clearly visible, the " +
            "others only listening at the edge of the frame; same place, light and clothes: $popis"
        else "The same moment of this panel goes on with a cut while $kdo speaks next: $popis Who is on screen in this " +
            "shot follows the screenplay: if it has this line heard over the phone, off-screen or as a voice-over, $kdo is " +
            "not in this shot - cut to a new, closer framing of the listener in the same place, reacting while the line " +
            "is heard; otherwise cut to a close-up of $kdo with face and lips clearly visible, filling the frame, the " +
            "listeners out of the frame. Same place, light and clothes."

    fun rozdelPanel(p: SbPanel, zacatek: Double, stopa: SbDialogy.Stopa, claude: Boolean = false): List<SbPanel> {
        val repl = SbFilmPrepis.repliky(p.repliky)

        val skupiny = mutableListOf<MutableList<Int>>()
        repl.forEachIndexed { i, (kdo, _) ->
            if (i > 0 && repl[i - 1].first.trim().equals(kdo.trim(), ignoreCase = true)) skupiny.last() += i
            else skupiny += mutableListOf(i)
        }
        if (skupiny.size < 2) return listOf(p)

        val podaniRepl = p.podani.split(";").map { it.trim() }
        if (repl.indices.all { MIMO_OBRAZ.containsMatchIn(podaniRepl.getOrNull(it).orEmpty()) }) return listOf(p)
        val konec = zacatek + p.sekundy
        fun najdi(i: Int): SbDialogy.Umisteni? {
            val (kdo, text) = repl[i]
            return stopa.umisteni.firstOrNull {
                val od = it.startS - stopa.predponaS
                it.kdo.equals(kdo.trim(), ignoreCase = true) && it.text.trim() == text.trim() && od >= zacatek - 1e-6 && od < konec
            }
        }

        val konceReci = skupiny.map { g -> (najdi(g.last()) ?: return listOf(p)).let { it.startS - stopa.predponaS + it.delkaS } }

        fun dost(od: Double, `do`: Double, g: Int) =
            `do` - od >= MIN_ZABER_S || (`do` - od >= MIN_KRATKY_S && konceReci[g] <= `do` + PRED_REPLIKOU_S)
        val strihy = mutableListOf<Double>()
        for (g in 1 until skupiny.size) {
            val um = najdi(skupiny[g].first()) ?: return listOf(p)
            val zacatekReci = um.startS - stopa.predponaS + um.odS

            val c = ms(minOf(maxOf(um.startS - stopa.predponaS - PRED_REPLIKOU_S, konceReci[g - 1]), zacatekReci - 0.02))
            if (!dost(strihy.lastOrNull() ?: zacatek, c, g - 1)) return listOf(p)
            strihy += c
        }
        if (!dost(strihy.last(), konec, skupiny.lastIndex)) return listOf(p)
        val hranice = listOf(zacatek) + strihy
        val podani = if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() }
        var zbyva = p.sekundy
        return skupiny.mapIndexed { g, idx ->
            val kdo = repl[idx.first()].first.trim()
            val sekundy = if (g == skupiny.lastIndex) ms(zbyva) else ms(hranice[g + 1] - hranice[g])
            zbyva -= sekundy

            val popis = if (g == 0 && claude) "${p.popis} Who is on screen follows the screenplay: a line it has heard " +
                "over the phone, off-screen or as a voice-over is spoken by someone not in this shot."
            else if (g == 0) "Favouring $kdo, who speaks in this shot: ${p.popis}"
            else popisDalsihoMluvciho(kdo, ZVUK.replace(p.popis, "").trim(), claude)
            p.copy(
                popis = popis,
                typ = if (g > 0) (if (claude) "closer" else "close-up") else p.typ,
                sekundy = sekundy,
                repliky = idx.joinToString("; ") { "${repl[it].first}: „${repl[it].second}“" },
                podani = idx.map { podani.getOrNull(it).orEmpty() }.takeIf { pd -> pd.any { it.isNotBlank() } }?.joinToString(";").orEmpty(),
                zvuk = if (g == 0) p.zvuk else "",
            )
        }
    }
}
