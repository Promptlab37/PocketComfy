package cz.promptlab.h3video.data

object SbBehKarty {

    enum class Druh(val krokKarty: Int) { CTENI(2), NAVRH(2), NAMLOUVANI(3), PROMPTY(4) }

    data class Beh(
        val druh: Druh,

        val nadpis: String,
        val hotovo: Int,
        val celkem: Int,

        val od: Long,

        val zastavit: Boolean,
    )

    enum class Uroven { OK, POZOR, CHYBA }

    data class Vysledek(val druh: Druh, val text: String, val uroven: Uroven)

    fun kroky(kroky: List<KrokAkce>): Pair<Int, Int> {
        val skutecne = kroky.filterNot { it.predpoklad }
        return skutecne.count { it.trvaniS != null } to skutecne.size
    }

    private fun vychoziNadpis(druh: Druh): String = when (druh) {
        Druh.CTENI -> t("Čtu storyboard")
        Druh.NAVRH -> t("Připravuji záběry")
        Druh.PROMPTY -> t("Píšu prompty")
        Druh.NAMLOUVANI -> t("Namlouvám repliky")
    }

    fun beh(
        druh: Druh?,
        prepisOd: Long,
        kroky: List<KrokAkce>?,
        nadpisKroku: String?,
        namlouvani: SbNamlouvani.Prubeh?,
    ): Beh? {
        if (druh != null && druh != Druh.NAMLOUVANI) {

            if (namlouvani != null && druh == Druh.PROMPTY) {
                return Beh(druh, SbNamlouvani.faze(namlouvani), namlouvani.hotovo, namlouvani.celkem, prepisOd, zastavit = false)
            }
            val (hotovo, celkem) = kroky?.let { kroky(it) } ?: (0 to 0)
            return Beh(druh, nadpisKroku?.takeIf { it.isNotBlank() } ?: vychoziNadpis(druh), hotovo, celkem, prepisOd, zastavit = true)
        }
        if (namlouvani != null) {
            return Beh(Druh.NAMLOUVANI, SbNamlouvani.faze(namlouvani), namlouvani.hotovo, namlouvani.celkem, namlouvani.od, zastavit = false)
        }
        return null
    }

    fun detail(b: Beh, ted: Long): String = listOfNotNull(
        t("hotovo %d/%d").format(b.hotovo.coerceIn(0, b.celkem), b.celkem).takeIf { b.celkem > 1 },
        t("uběhlo %s").format(cas(((ted - b.od) / 1000).coerceAtLeast(0))),
    ).joinToString(" · ")

    fun podil(b: Beh): Float? = if (b.celkem > 1) (b.hotovo.toFloat() / b.celkem).coerceIn(0f, 1f) else null

    fun cas(s: Long): String = "%d:%02d".format(s / 60, s % 60)

    private fun pocet(n: Int, jeden: String, dva: String, pet: String): String =
        t(when { n == 1 -> jeden; n in 2..4 -> dva; else -> pet }).format(n)

    fun vysledek(
        druh: Druh,
        scena: SbFilmScene,
        chyba: String?,
        zastaveno: Boolean,
        trvaniS: Long,
        namluveno: Pair<Int, Int>? = null,

        duvod: String? = null,
    ): Vysledek {
        val doba = cas(trvaniS.coerceAtLeast(0))
        if (zastaveno) return Vysledek(druh, t("Zastaveno") + " · " + doba, Uroven.POZOR)
        if (!chyba.isNullOrBlank()) return Vysledek(druh, chyba, Uroven.CHYBA)
        val nalezy = scena.nalezy.size
        val sNalezy = if (nalezy > 0) " · " + pocet(nalezy, "%d nález", "%d nálezy", "%d nálezů") else ""
        val uroven = if (nalezy > 0) Uroven.POZOR else Uroven.OK
        return when (druh) {
            Druh.CTENI, Druh.NAVRH -> {
                if (scena.panely.isEmpty()) return Vysledek(druh, t("Nic se nepřečetlo") + sNalezy, Uroven.CHYBA)
                val co = if (druh == Druh.CTENI) t("Přečteno") else t("Záběry připravené")
                Vysledek(druh, listOf(co, pocet(scena.panely.size, "%d panel", "%d panely", "%d panelů"), doba).joinToString(" · ") + sNalezy, uroven)
            }
            Druh.PROMPTY -> {
                val hotove = scena.zadaniUseku.size == scena.useky.size && scena.useky.isNotEmpty() && scena.zadaniUseku.none { it.isBlank() }
                if (!hotove) return Vysledek(druh, t("Prompty nejsou hotové") + sNalezy, Uroven.CHYBA)
                Vysledek(druh, listOf(t("Prompty napsané"), pocet(scena.useky.size, "%d úsek", "%d úseky", "%d úseků"), doba).joinToString(" · ") + sNalezy, uroven)
            }
            Druh.NAMLOUVANI -> {
                val (ok, vse) = namluveno ?: (0 to 0)
                val proc = duvod?.takeIf { ok < vse && it.isNotBlank() }?.let { " · $it" }.orEmpty()
                Vysledek(druh, t("Namluveno %d/%d").format(ok, vse) + " · " + doba + proc, if (ok < vse) Uroven.CHYBA else Uroven.OK)
            }
        }
    }
}
