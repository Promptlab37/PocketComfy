package cz.promptlab.h3video.ui

import androidx.compose.ui.geometry.Offset

object ProhlizecMatika {

    const val MIN = 1f
    const val MAX = 5f

    fun meze(
        sirkaPlochy: Int, vyskaPlochy: Int,
        sirkaObrazku: Int, vyskaObrazku: Int,
        meritko: Float,
    ): Offset {
        if (sirkaPlochy <= 0 || vyskaPlochy <= 0) return Offset.Zero
        if (sirkaObrazku <= 0 || vyskaObrazku <= 0) return Offset.Zero
        val zaklad = minOf(
            sirkaPlochy.toFloat() / sirkaObrazku,
            vyskaPlochy.toFloat() / vyskaObrazku,
        )
        val sirka = sirkaObrazku * zaklad * meritko
        val vyska = vyskaObrazku * zaklad * meritko
        return Offset(
            ((sirka - sirkaPlochy) / 2f).coerceAtLeast(0f),
            ((vyska - vyskaPlochy) / 2f).coerceAtLeast(0f),
        )
    }

    fun srovnej(
        posun: Offset,
        sirkaPlochy: Int, vyskaPlochy: Int,
        sirkaObrazku: Int, vyskaObrazku: Int,
        meritko: Float,
    ): Offset {
        val m = meze(sirkaPlochy, vyskaPlochy, sirkaObrazku, vyskaObrazku, meritko)
        if (m == Offset.Zero) return Offset.Zero
        return Offset(posun.x.coerceIn(-m.x, m.x), posun.y.coerceIn(-m.y, m.y))
    }

    fun posunPriZvetseni(
        bod: Offset,
        stred: Offset,
        posun: Offset,
        meritko: Float,
        noveMeritko: Float,
    ): Offset {
        if (meritko <= 0f) return posun
        val v = bod - stred
        val k = noveMeritko / meritko
        return v - (v - posun) * k
    }
}
