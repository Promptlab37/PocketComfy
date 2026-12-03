package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class DanceStyl(

    val zadani: String,
    private val titleCs: String,
) {
    LATINA("拉丁舞", "Latina"),
    STREET("街舞", "Street dance"),
    KPOP("韩舞", "K-pop"),
    KLASIKA("古典舞", "Klasický tanec"),
    STEP("踢踏舞", "Step");

    val title: String get() = t(titleCs)
}

enum class DanceRozsah(
    val zadani: String,
    private val titleCs: String,
) {
    MALY("低", "Drobné pohyby"),
    STREDNI("中等", "Střední"),
    VELKY("高", "Výrazné"),
    MAXIMALNI("最大", "Maximální");

    val title: String get() = t(titleCs)
}

enum class DanceKvalita(
    val sirka: Int,
    val vyska: Int,
    private val titleCs: String,

    private val odhadCs: String,
) {
    RYCHLE(480, 832, "480 × 832 — rychlejší", "22 minut"),
    PLNE(720, 1280, "720 × 1280 — jako v předloze", "kolem hodiny");

    val odhad: String get() = t(odhadCs)

    val title: String get() = t(titleCs)
}

@Immutable
data class DanceScene(

    val fotka: File? = null,

    val nahled: Nahled? = null,

    val hudba: File? = null,

    val hudbaSekund: Float = 0f,
    val kvalita: DanceKvalita = DanceKvalita.RYCHLE,
    val styl: DanceStyl = DanceStyl.LATINA,
    val rozsah: DanceRozsah = DanceRozsah.STREDNI,

    val sekundy: Int = SEKUND_NA_USEK,

    val popis: String = "",
) {

    val useku: Int get() = (sekundy / SEKUND_NA_USEK).coerceAtLeast(1)

    val uploadImages: List<File> get() = listOfNotNull(fotka)

    companion object {

        const val SNIMKU_NA_USEK = 149
        const val FPS = 30
        const val SEKUND_NA_USEK = 5

        val DELKY = listOf(5, 10, 15, 20, 25, 30)
    }
}

fun danceProblem(s: DanceScene): String? = when {

    s.fotka == null -> t("Vyber fotku člověka, který má tančit.")
    s.hudba == null -> t("Vyber hudbu, na kterou se bude tančit.")
    s.hudbaSekund > 0f && s.hudbaSekund < s.sekundy ->
        t("Hudba je kratší než zvolená délka videa. Zkrať video nebo vyber delší skladbu.")
    else -> null
}

fun danceHints(s: DanceScene): List<String> {
    val out = mutableListOf<String>()

    if (s.sekundy > DanceScene.SEKUND_NA_USEK) {
        out += t("Zvolená délka je %d úseků po %d s a každý se počítá zvlášť. ")
            .format(s.useku, DanceScene.SEKUND_NA_USEK)
    }
    return out
}
