package cz.promptlab.h3video.data

object OdpocetFaze {

    data class Vysledek(val zbyvaS: Int, val dobiha: Boolean)

    fun spocitej(
        step: Int, total: Int, usek: Int, useku: Int,
        sekundNaKrok: Double, krokOdMs: Long, fazeOdMs: Long, tedMs: Long,
    ): Vysledek? {
        if (total <= 0 || sekundNaKrok <= 0.0 || fazeOdMs <= 0L) return null
        val film = useku > 1 && usek in 1..useku
        val zacatek = if (film) (usek - 1) * total / useku else 0
        val konec = if (film) usek * total / useku else total
        val zbyvaKroku = (konec - step.coerceAtLeast(zacatek)).coerceAtLeast(0)
        if (zbyvaKroku == 0) return null

        val kotva = if (step > zacatek && krokOdMs > 0L) maxOf(krokOdMs, fazeOdMs) else fazeOdMs
        val uplynulo = ((tedMs - kotva) / 1000.0).coerceAtLeast(0.0)
        val plny = zbyvaKroku * sekundNaKrok
        val spodek = (zbyvaKroku - 1) * sekundNaKrok
        val z = plny - uplynulo
        return if (z < spodek) Vysledek(Math.ceil(spodek).toInt(), dobiha = true)
        else Vysledek(Math.ceil(z).toInt(), dobiha = false)
    }
}
