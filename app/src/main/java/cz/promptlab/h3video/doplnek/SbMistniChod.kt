package cz.promptlab.h3video.doplnek

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.sbmistne.SbMistniChyba

class SbMistniChod {
    private var cislo = 0

    @Synchronized fun novy(): Int = ++cislo

    @Synchronized fun zrus() { cislo++ }

    @Synchronized fun plati(beh: Int): Boolean = beh == cislo

    @Synchronized fun kdyzPlati(beh: Int, zapis: () -> Unit): Boolean {
        if (beh != cislo) return false
        zapis()
        return true
    }
}

class SbMistniHlidka(zacatek: Long) {
    private var odpovedelV = zacatek
    private var kresliOd = 0L

    fun odpovedel(ted: Long, kresli: Boolean) {
        odpovedelV = ted
        if (!kresli) kresliOd = 0L else if (kresliOd == 0L) kresliOd = ted
    }

    fun stav(ted: Long): String? {
        val ticho = ted - odpovedelV
        if (ticho > BEZ_ODPOVEDI_MS) throw SbMistniChyba(
            t("Počítač už pět minut neodpovídá. Zkontroluj, že běží a je připojený; rozdělané kreslení na něm mohlo doběhnout — zkus to znovu."))
        if (kresliOd != 0L && ted - kresliOd > STROP_MS) throw SbMistniChyba(
            t("Kreslení trvá přes čtvrt hodiny, což není normální, proto jsem ho ukončila. Zkus to znovu."))
        return if (ticho > TICHO_MS) t("Počítač neodpovídá, zkouším to dál…") else null
    }

    companion object {
        const val TICHO_MS = 20_000L
        const val BEZ_ODPOVEDI_MS = 5 * 60_000L
        const val STROP_MS = 15 * 60_000L
    }
}
