package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

object BezpecneOdeslani {

    const val UZ_BEZI = "Spojení se přerušilo, ale úloha na počítač dorazila a už běží. Není třeba ji spouštět znovu."
    const val NEDORAZILA = "Úloha na počítač nedorazila (spojení se přerušilo). Spusť ji znovu."
    const val NEJDE_OVERIT = "Spojení s počítačem se přerušilo a nejde ověřit, jestli úlohu přijal. " +
        "Nejdřív se podívej do fronty na počítači, ať ji nespustíš dvakrát."

    enum class Vysledek {

        PRIJATO,

        UZ_BEZI,
    }

    const val OVERENI = 3

    fun cekaniOvereni(n: Int): Long = 1_500L * (n + 1)

    suspend fun odesli(
        posli: () -> Unit,
        zna: () -> Boolean?,
        hlas: (String) -> Unit = {},
        cekej: suspend (Long) -> Unit = { delay(it) },
        pokusu: Int = POKUSU,
    ): Vysledek {
        var pokus = 0
        while (true) {
            pokus++
            val dalsi = pokus < pokusu
            try {
                posli()
                return Vysledek.PRIJATO
            } catch (e: CancellationException) {
                throw e
            } catch (e: Nedorazila) {
                throw e
            } catch (e: ComfyException) {

                if (!chyba5xx(e)) throw e
                try {
                    return dohledej(zna, hlas, cekej)
                } catch (n: Nedorazila) {
                    if (!dalsi) throw n
                }
            } catch (e: Exception) {
                if (ChybyComfy.nedoslo(e)) {

                    if (!dalsi) throw Nedorazila()
                } else {
                    try {
                        return dohledej(zna, hlas, cekej)
                    } catch (n: Nedorazila) {
                        if (!dalsi) throw n
                    }
                }
            }

            val ms = cekaniOpakovani(pokus)
            hlas(t("Úloha na počítač nedorazila, zkouším to znovu za %d s…").format(ms / 1000))
            cekej(ms)
        }
    }

    const val POKUSU = 3

    fun cekaniOpakovani(n: Int): Long = (2_000L shl (n - 1).coerceIn(0, 4)).coerceAtMost(30_000L)

    private fun chyba5xx(e: ComfyException): Boolean = Regex("""^prompt 5\d\d""").containsMatchIn(e.message.orEmpty())

    internal suspend fun dohledej(zna: () -> Boolean?, hlas: (String) -> Unit, cekej: suspend (Long) -> Unit): Vysledek {
        hlas(t("Spojení se přerušilo, ověřuji, jestli úloha dorazila…"))
        var nezna = 0
        repeat(OVERENI) { n ->
            when (runCatching { zna() }.getOrNull()) {
                true -> {
                    hlas(t(UZ_BEZI))
                    return Vysledek.UZ_BEZI
                }
                false -> nezna++
                null -> Unit
            }

            if (n < OVERENI - 1) cekej(cekaniOvereni(n))
        }
        if (nezna == OVERENI) throw Nedorazila()
        throw ComfyException("submit unknown", t(NEJDE_OVERIT))
    }

    class Nedorazila : ComfyException("submit lost", t(NEDORAZILA))
}
