package cz.promptlab.h3video.data

object OdhadPrepisu {

    const val MIN_TOKENU = 8
    const val MIN_SEKUND = 3.0

    data class Vysledek(

        val zbyvaS: Long?,

        val podil: Float?,
    )

    fun spocitej(
        ted: Long,
        beziOd: Long,
        prvniTokenOd: Long,
        prvniHodnota: Int,
        napsano: Int,
        strop: Int,
        obvykleTokeny: Int,
        obvyklaRychlost: Double,
        obvykleNacitaniS: Int,
        obvykleCelkemS: Int = 0,
    ): Vysledek {
        val cil = cilTokenu(napsano, strop, obvykleTokeny)

        if (prvniTokenOd > 0L) {
            val sekund = (ted - prvniTokenOd) / 1000.0
            val pribylo = napsano - prvniHodnota
            val rychlost = when {
                pribylo >= MIN_TOKENU && sekund >= MIN_SEKUND -> pribylo / sekund
                obvyklaRychlost > 0 -> obvyklaRychlost
                else -> 0.0
            }
            val podil = if (cil > 0) (napsano.toFloat() / cil).coerceIn(0f, 0.99f) else null
            if (rychlost <= 0 || cil <= 0) return Vysledek(null, podil)
            val zbyva = ((cil - napsano).coerceAtLeast(0) / rychlost).toLong()
            return Vysledek(zbyva, podil)
        }

        if (beziOd > 0L && obvyklaRychlost > 0 && cil > 0) {
            val nacitaniZbyva = (obvykleNacitaniS - (ted - beziOd) / 1000).coerceAtLeast(0)
            return Vysledek(nacitaniZbyva + (cil / obvyklaRychlost).toLong(), null)
        }

        if (beziOd > 0L && obvyklaRychlost <= 0 && obvykleCelkemS > 0) {
            val bezi = (ted - beziOd) / 1000
            val zbyva = (obvykleCelkemS - bezi).coerceAtLeast(0)
            return Vysledek(zbyva, (bezi.toFloat() / obvykleCelkemS).coerceIn(0f, 0.97f))
        }
        return Vysledek(null, null)
    }

    fun cilTokenu(napsano: Int, strop: Int, obvykleTokeny: Int): Int {
        val zaklad = if (obvykleTokeny > 0) obvykleTokeny else strop
        if (zaklad <= 0) return 0
        val cil = maxOf(zaklad, napsano + REZERVA)
        return if (strop > 0) minOf(cil, strop) else cil
    }

    const val REZERVA = 20
}
