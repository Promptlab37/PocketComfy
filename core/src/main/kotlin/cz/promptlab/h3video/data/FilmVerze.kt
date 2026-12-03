package cz.promptlab.h3video.data

import org.json.JSONObject

object FilmVerze {
    const val HUDBA = "hudba"

    const val RUCHY = "ruchy"
    const val OSTRENI = "ostreni"

    const val REGEN = "regen"
    const val AKCE = "akce"

    const val TITULKY = "titulky"

    val OBRAZ = listOf(OSTRENI, REGEN, AKCE, TITULKY)

    val STYLY_TITULKU = listOf("filmove", "karaoke", "komiksova_bublina", "pruh_pribehu", "slovo_po_slove", "vyrazne_slovo", "akcni_3d", "inter_blue")
    const val STYL_VYCHOZI = "filmove"

    fun upravy(item: VideoItem): List<String> {
        val z = item.upravy.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return if (item.sHudbou && z.none { it == HUDBA }) listOf(HUDBA) + z else z
    }

    private fun ma(item: VideoItem, krok: String) = upravy(item).any { it == krok || it.startsWith("$krok-") }

    fun upravyPo(item: VideoItem, krok: String): String {

        val z = upravy(item).filterNot { krok == HUDBA && (it == HUDBA || it == RUCHY) }
        return (z + krok).joinToString(",")
    }

    fun koren(item: VideoItem, historie: List<VideoItem>): String {
        if (item.filmKoren.isNotBlank()) return item.filmKoren
        if (!item.sHudbou) return item.id
        return historie
            .filter { it.mode == item.mode && !it.sHudbou && it.filmKoren.isBlank() && it.upravy.isBlank() &&
                it.prompt == item.prompt && it.createdAt <= item.createdAt && it.id != item.id }
            .maxByOrNull { it.createdAt }?.id ?: item.id
    }

    fun korenItem(item: VideoItem, historie: List<VideoItem>): VideoItem {
        val k = koren(item, historie)
        return if (k == item.id) item else historie.firstOrNull { it.id == k } ?: item
    }

    fun jeFilm(mode: String): Boolean = mode == Mode.SBFILM.name || mode == Mode.SCENAR.name

    fun kartaUpravy(item: VideoItem): Mode =
        Mode.entries.firstOrNull { it.name == item.mode && jeFilm(it.name) } ?: Mode.SBFILM

    fun verze(item: VideoItem, historie: List<VideoItem>): List<VideoItem> {
        if (!jeFilm(item.mode)) return listOf(item)
        val k = koren(item, historie)
        return (historie + item).distinctBy { it.id }
            .filter { it.mode == item.mode && koren(it, historie) == k }
            .sortedBy { it.createdAt }
    }

    fun nejnovejsi(item: VideoItem, historie: List<VideoItem>): VideoItem =
        verze(item, historie).lastOrNull { it.filmNaServeru.isNotBlank() } ?: item

    private fun naServeru(item: VideoItem) = jeFilm(item.mode) && item.filmNaServeru.isNotBlank()

    fun jdeRuchy(item: VideoItem): Boolean = naServeru(item) && !ma(item, RUCHY)

    fun jdeHudba(item: VideoItem, historie: List<VideoItem>): Boolean =
        naServeru(item) && naServeru(korenItem(item, historie))

    fun jdeDoostrit(item: VideoItem): Boolean {
        if (!naServeru(item) || OBRAZ.any { ma(item, it) }) return false
        val r = cz.promptlab.h3video.comfy.SbOstreniBuilder.rozmeryNeboNic(item.resolution) ?: return true
        return cz.promptlab.h3video.comfy.SbOstreniBuilder.jdeDoostrit(r.first, r.second)
    }

    fun jdeRegen(item: VideoItem): Boolean {
        if (!naServeru(item) || OBRAZ.any { ma(item, it) }) return false
        val r = cz.promptlab.h3video.comfy.SbOstreniBuilder.rozmeryNeboNic(item.resolution) ?: return true
        return cz.promptlab.h3video.comfy.SbRegenBuilder.jde(r.first, r.second)
    }

    fun jdeAkcniStrih(item: VideoItem, historie: List<VideoItem>): Boolean {
        if (!naServeru(item) || ma(item, AKCE) || ma(item, TITULKY)) return false
        val plan = planDialogu(item, historie) ?: return false

        return SbPlanDialogu.maRepliku(plan)
    }

    fun jdeTitulky(item: VideoItem, historie: List<VideoItem>): Boolean {
        val vstup = predekBezTitulku(item, historie) ?: return false
        if (!naServeru(vstup)) return false
        val plan = planDialogu(item, historie) ?: return false
        return SbPlanDialogu.maRepliku(plan)
    }

    fun predekBezTitulku(item: VideoItem, historie: List<VideoItem>): VideoItem? {
        var v: VideoItem? = item
        val podleId = (historie + item).associateBy { it.id }
        var hloubka = 0
        while (v != null && ma(v, TITULKY) && hloubka++ < 32) v = podleId[v.filmRodic]
        return v
    }

    fun planDialogu(item: VideoItem, historie: List<VideoItem>): JSONObject? =
        korenItem(item, historie).planDialogu.takeIf { it.isNotBlank() }?.let { runCatching { JSONObject(it) }.getOrNull() }

    fun prefix(koren: VideoItem, upravy: String): String {
        val zaklad = koren.filmNaServeru.substringBeforeLast('.').trimEnd('_').ifBlank { "PocketSbFilm" }
        val kroky = upravy.split(',').filter { it.isNotBlank() }.joinToString("_") { PRIPONY[it.substringBefore('-')]?.let { p ->
            if (it.contains('-')) "${p}-${it.substringAfter('-')}" else p } ?: it }
        return if (kroky.isEmpty()) zaklad else "${zaklad}_$kroky"
    }

    private val PRIPONY = mapOf(HUDBA to "hudba", OSTRENI to "ostry", REGEN to "2k", RUCHY to "ruchy", AKCE to "akce", TITULKY to "titulky")

    fun nazev(item: VideoItem): String {
        val k = upravy(item)
        if (k.isEmpty()) return t("Původní")
        return k.joinToString(" · ") { krok ->
            when {
                krok == HUDBA -> t("Hudba")
                krok == RUCHY -> t("Ruchy")
                krok == OSTRENI -> t("Doostřeno")
                krok == REGEN -> t("Regenerováno 2K")
                krok == AKCE -> t("Akční střih")
                krok.startsWith(TITULKY) -> t("Titulky") + " " + t(nazevStylu(krok.substringAfter('-', STYL_VYCHOZI)))
                else -> krok
            }
        }
    }

    fun nazevStylu(styl: String): String = when (styl) {
        "filmove" -> "Filmové"
        "karaoke" -> "Karaoke"
        "komiksova_bublina" -> "Komiksová bublina"
        "pruh_pribehu" -> "Pruh příběhu"
        "slovo_po_slove" -> "Slovo po slově"
        "vyrazne_slovo" -> "Výrazné slovo"
        "akcni_3d" -> "Akční 3D"
        "inter_blue" -> "Inter Blue"
        else -> styl
    }

    fun stitkyGalerie(historie: List<VideoItem>): Map<String, String> {
        val filmy = historie.filter { it.mode == Mode.SBFILM.name }
        val skupiny = filmy.groupBy { koren(it, historie) }.filterValues { it.size > 1 }
        return skupiny.values.flatten().associate { it.id to nazev(it) }
    }

    fun nazvy(verze: List<VideoItem>): List<String> {
        val zaklad = verze.map { nazev(it) }
        val pocty = zaklad.groupingBy { it }.eachCount()
        val poradi = HashMap<String, Int>()
        return zaklad.map { n ->
            if ((pocty[n] ?: 0) < 2) n else "$n ${poradi.merge(n, 1, Int::plus)}"
        }
    }
}
