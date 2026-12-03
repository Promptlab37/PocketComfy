package cz.promptlab.h3video.data

import java.io.File

enum class SbStavKroku { HOTOVO, TED, CEKA }

object SbKrokyKarty {

    const val POCET = 6

    fun podkladyHotove(s: SbFilmScene): Boolean =
        s.panely.isNotEmpty() && (s.zdroj != SbZdroj.SCENAR || otiskScenare(s.scenar) == s.scenarPlanu) &&
            SbPodklady.cteniPlati(s)

    fun maRepliky(s: SbFilmScene): Boolean = s.panely.any { SbFilmPrepis.repliky(it.repliky).isNotEmpty() }

    fun hlasyHotove(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): Boolean =
        !s.dialogyHiggs || !maRepliky(s) || SbDialogy.chybejici(s, existuje).isEmpty()

    fun postavyHotove(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): Boolean =
        (s.zdroj == SbZdroj.DEJ || s.postavy.all { s.jmenoFotky(it.soubor) != null }) && hlasyHotove(s, existuje)

    fun stavy(s: SbFilmScene, natoceno: Boolean, existuje: (File) -> Boolean = { it.exists() }): List<SbStavKroku> {
        val hotove = listOf(
            sbLzePripravit(s),
            podkladyHotove(s),
            postavyHotove(s, existuje),
            sbPripraveno(s),
            natoceno,

            false,
        )
        val prvni = hotove.indexOfFirst { !it }.let { if (it < 0) POCET else it }
        return List(POCET) { i -> when { i < prvni -> SbStavKroku.HOTOVO; i == prvni -> SbStavKroku.TED; else -> SbStavKroku.CEKA } }
    }

    fun nazevStavu(stav: SbStavKroku): String = when (stav) {
        SbStavKroku.HOTOVO -> t("hotovo")
        SbStavKroku.TED -> t("teď")
        SbStavKroku.CEKA -> t("čeká")
    }

    fun promptFilmu(s: SbFilmScene): String = s.zadaniUseku.joinToString("\n---\n")

    fun natocenyFilm(s: SbFilmScene, historie: List<VideoItem>): VideoItem? {
        if (!sbPripraveno(s)) return null
        val prompt = promptFilmu(s)
        return historie.filter { it.mode == Mode.SBFILM.name && it.upravy.isBlank() && !it.sHudbou && it.prompt == prompt }
            .maxByOrNull { it.createdAt }
    }
}
