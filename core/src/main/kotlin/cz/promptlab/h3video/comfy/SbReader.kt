package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.SbFilmPlan

object SbReader {
    const val SOUBOR = "SbReader-v1-Q6_K.gguf"
    const val SLOZKA = "models/LLM/sbreader"

    const val MODEL = "on disk: $SOUBOR [+mmproj, vision, 7.3 GB]"

    private const val PREDPONA = "on disk: $SOUBOR [+mmproj"

    fun vyber(nabidka: List<String>): String? =
        nabidka.firstOrNull { it == MODEL } ?: nabidka.firstOrNull { it.startsWith(PREDPONA) }

    private val RADEK = Regex("""^This image is one row of a film storyboard: the shot panels numbered (\d+) to (\d+),""")
    private val TABULKA = Regex("""^This image is one row of a two-column storyboard table \(VIDEO \| AUDIO\): shot (\d+)\.""")

    fun cte(otazka: String): Boolean {
        if (otazka == SbFilmPlan.OTAZKA_CTENI) return true
        RADEK.find(otazka)?.let { m ->
            val (a, b) = m.destructured
            return otazka == SbFilmPlan.otazkaRadku(a.toInt(), b.toInt())
        }
        TABULKA.find(otazka)?.let { m ->
            return otazka == SbFilmPlan.otazkaRadkuTabulky(m.groupValues[1].toInt())
        }
        return false
    }

    fun modelPro(otazka: String, zaklad: String, ctecka: String = MODEL): String =
        if (cte(otazka)) ctecka else zaklad
}
