package cz.promptlab.h3video.data

import kotlin.math.abs
import kotlin.math.sqrt

object SbPlatno {

    const val VYCHOZI_MP = 0.5f

    const val MAX_PIXELU: Long = NATIVE_SHORT_EDGE.toLong() * NATIVE_LONG_EDGE

    const val NASOBEK_PX = 32

    private val STITKY = listOf("480P" to 0.4, "540P" to 0.5, "720P" to 0.9)

    fun aspect(pomer: LongMmPomer): Aspect = when (pomer) {
        LongMmPomer.NASIRKU -> Aspect.LANDSCAPE_16_9
        LongMmPomer.NAVYSKU -> Aspect.PORTRAIT_9_16
        LongMmPomer.CTVEREC -> Aspect.SQUARE_1_1
    }

    fun nativni(pomer: LongMmPomer): Resolution = nativeCanvas(aspect(pomer))

    fun nabidka(pomer: LongMmPomer): List<Float> {
        val a = aspect(pomer)
        return sizeStepsFor(a).filter { Resolution.of(a, it).pixels <= MAX_PIXELU }
    }

    fun vybrane(pomer: LongMmPomer, mp: Float): Float =
        nabidka(pomer).minByOrNull { abs(it - mp) } ?: VYCHOZI_MP

    fun platno(pomer: LongMmPomer, mp: Float): Resolution = Resolution.of(aspect(pomer), vybrane(pomer, mp))

    fun jeNativni(pomer: LongMmPomer, mp: Float): Boolean = platno(pomer, mp) == nativni(pomer)

    fun prepni(stary: LongMmPomer, novy: LongMmPomer, mp: Float): Float =
        if (jeNativni(stary, mp)) nativeMegapixels(aspect(novy)) else vybrane(novy, mp)

    fun stitek(pomer: LongMmPomer, platno: Resolution): String? {
        val a = aspect(pomer)
        return STITKY.firstOrNull { (_, mp) -> platnoStitku(a, mp) == platno }?.first
    }

    fun stitekNejblizsi(platno: Resolution): String {
        val mp = platno.pixels / (1024.0 * 1024.0)
        return (STITKY + ("768P" to 1.0)).minByOrNull { abs(it.second - mp) }!!.first
    }

    fun platnoStitku(a: Aspect, mp: Double): Resolution {
        val s = sqrt(mp * 1024 * 1024 / (a.w * a.h))
        fun al(v: Double) = maxOf(NASOBEK_PX, (Math.rint(v / NASOBEK_PX) * NASOBEK_PX).toInt())
        return Resolution(al(a.w * s), al(a.h * s))
    }

    fun pomerPanelu(panely: List<SbPanelyObrazu.Obdelnik>): LongMmPomer? {
        val pomery = panely.filter { it.sirka > 0 && it.vyska > 0 }.map { it.sirka.toDouble() / it.vyska }.sorted()
        if (pomery.size < 2) return null
        val m = pomery[pomery.size / 2]
        return when {
            m < 0.8 -> LongMmPomer.NAVYSKU
            m > 1.25 -> LongMmPomer.NASIRKU
            m in 0.85..1.18 -> LongMmPomer.CTVEREC
            else -> null
        }
    }

    fun zRozliseni(r: SbRozliseni, pomer: LongMmPomer): Float = when (r) {
        SbRozliseni.R480 -> 0.4f
        SbRozliseni.R540 -> 0.5f
        SbRozliseni.R720 -> 0.9f
        SbRozliseni.R768 -> nativeMegapixels(aspect(pomer))
    }
}
