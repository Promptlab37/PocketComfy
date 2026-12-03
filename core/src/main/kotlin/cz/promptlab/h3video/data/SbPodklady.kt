package cz.promptlab.h3video.data

import java.io.File
import java.security.MessageDigest

object SbPodklady {

    private fun sha(casti: List<String>): String =
        MessageDigest.getInstance("SHA-256").digest(casti.joinToString("\u0001").toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun soubor(f: File?): String = f?.let { "${it.absolutePath}:${it.length()}" } ?: "-"

    private fun mapa(m: Map<String, String>): String =
        m.entries.filter { it.value.isNotBlank() }.sortedBy { it.key }.joinToString("\u0002") { "${it.key}=${it.value}" }

    fun cteni(s: SbFilmScene): String {
        val dej = s.zdroj == SbZdroj.DEJ
        return sha(listOf(
            "cteni1", s.zdroj.name,
            if (dej) "-" else soubor(s.storyboard),

            if (s.zdroj != SbZdroj.DEJ && s.scenar.isNotBlank()) s.scenar.trim() else "-",
            if (dej) s.dej.trim() else "-",
            if (dej) s.cilSekund.toString() else "-",
            if (dej) s.postavy.joinToString("|") { soubor(it.soubor) } else "-",
        ))
    }

    fun prompty(s: SbFilmScene): String = sha(listOf(
        "prompty1", cteni(s), s.pomer.name,
        s.panely.joinToString("\u0002") { it.toString() },
        s.postavy.joinToString("|") { soubor(it.soubor) },
        s.jenTvar.sorted().joinToString("|"),
        mapa(s.jmenaFotek), mapa(s.hlasy), mapa(s.vzhled), s.kontinuita,
        s.dialogyHiggs.toString(), mapa(s.hlasyMluvcich), mapa(s.nahravky),

        "herectvi2:" + s.herectvi.kod,
    ) + knihovna(s) + (if (s.vzhledListu.isEmpty()) emptyList() else listOf("vzhledListu1", mapa(s.vzhledListu))) +

        SbMistoDeje.obrazky(s).let { o -> if (o.isEmpty()) emptyList() else listOf("misto1", o.joinToString("|") { soubor(it) }, mapa(s.popisyDeje)) })

    private fun knihovna(s: SbFilmScene): List<String> =
        if (s.postavyKnihovny.isEmpty()) emptyList()
        else listOf("knihovna1") + s.postavyKnihovny.map { u ->
            listOf(u.jmeno, u.dalsiJmena.joinToString(","), u.postavaId, u.otisk, u.variantaId, u.vzhledEn, u.jenTvar.toString(),
                u.fotky.joinToString(",") { "${it.role.kod}:${soubor(it.soubor)}" }).joinToString("\u0003")
        }

    fun cteniPlati(s: SbFilmScene): Boolean = s.panely.isNotEmpty() && s.otiskCteni == cteni(s)

    fun zadaniPlati(s: SbFilmScene): Boolean =
        s.zadaniUseku.isNotEmpty() && cteniPlati(s) && s.otiskZadani == prompty(s)

    fun sPrompty(s: SbFilmScene, zadani: List<String>): SbFilmScene =
        s.copy(zadaniUseku = zadani).let { n -> n.copy(otiskZadani = if (zadani.isEmpty()) "" else prompty(n)) }

    fun cteniSeZmenilo(aktualni: SbFilmScene, otisk: String): Boolean = cteni(aktualni) != otisk

    fun promptySeZmenily(aktualni: SbFilmScene, otisk: String): Boolean = prompty(aktualni) != otisk

    private fun vzhledPostavy(vzhled: Map<String, String>, jmeno: String): String =
        vzhled.entries.firstOrNull { it.key.trim().equals(jmeno.trim(), ignoreCase = true) }?.value
            ?.trim()?.lowercase()?.replace(Regex("""\s+"""), " ").orEmpty()

    fun zneplatni(pred: SbFilmScene, po: SbFilmScene): SbFilmScene {
        val jmena = (po.hlasyMluvcich.keys + po.jmenaFotek.values).map { it.trim() }.filter { it.isNotBlank() }
        val puvodni = pred.puvodniVzhled ?: jmena.associateWith { vzhledPostavy(pred.vzhled, it) }
        return po.copy(
            panely = emptyList(), nazev = "", casyZeStoryboardu = false,
            zadaniUseku = emptyList(), otiskZadani = "", otiskCteni = "",
            hlasy = emptyMap(), vzhled = emptyMap(), vzhledListu = emptyMap(), hudbaStyl = "", kontinuita = "", strih = emptyList(),
            scenarOdhadem = false, panelyObrazku = 0, oknaScenare = 0, scenarPlanu = 0,
            nalezy = emptyList(), radku = 0, sloupcu = 0,
            nahravky = emptyMap(), delkyStoryboardu = emptyMap(),
            pametPromptu = emptyList(), hraniceUseku = emptyList(),
            puvodniVzhled = puvodni,
        )
    }

    fun poZmene(pred: SbFilmScene, po: SbFilmScene): SbFilmScene {
        val s = if (cteni(pred) != cteni(po)) zneplatni(pred, po) else po
        return if (s.zadaniUseku.isNotEmpty() && !zadaniPlati(s)) s.copy(zadaniUseku = emptyList(), otiskZadani = "") else s
    }

    fun poCteni(s: SbFilmScene, otisk: String): SbFilmScene {
        val n = s.copy(otiskCteni = otisk)
        val puvodni = n.puvodniVzhled ?: return n
        val jmena = jmenaPostav(n).map { it.lowercase() }.toSet()
        fun zustane(jmeno: String): Boolean {
            val j = jmeno.trim()

            if (n.zdroj == SbZdroj.DEJ) return j.lowercase() in jmena
            val pred = puvodni.entries.firstOrNull { it.key.equals(j, ignoreCase = true) } ?: return false
            return j.lowercase() in jmena && pred.value == vzhledPostavy(n.vzhled, j)
        }
        return n.copy(
            hlasyMluvcich = n.hlasyMluvcich.filterKeys { zustane(it) },
            jmenaFotek = n.jmenaFotek.filterValues { zustane(it) },
            puvodniVzhled = null,
        )
    }

    fun poNacteni(s0: SbFilmScene, maOtisky: Boolean): SbFilmScene {
        var s = s0
        if (!maOtisky && s.panely.isNotEmpty()) {
            val prevzit = when (s.zdroj) {
                SbZdroj.STORYBOARD -> true
                SbZdroj.SCENAR -> otiskScenare(s.scenar) == s.scenarPlanu
                SbZdroj.DEJ -> false
            }
            s = if (prevzit) s.copy(otiskCteni = cteni(s)) else zneplatni(s, s)
            if (s.zadaniUseku.isNotEmpty()) s = s.copy(otiskZadani = prompty(s))
        }
        if (s.panely.isNotEmpty() && !cteniPlati(s)) s = zneplatni(s, s)
        if (s.zadaniUseku.isNotEmpty() && !zadaniPlati(s)) s = s.copy(zadaniUseku = emptyList(), otiskZadani = "")
        return s
    }

    fun oznac(s: SbFilmScene): SbFilmScene {
        val c = if (s.panely.isNotEmpty()) s.copy(otiskCteni = cteni(s)) else s
        return if (c.zadaniUseku.isNotEmpty()) c.copy(otiskZadani = prompty(c)) else c
    }
}
