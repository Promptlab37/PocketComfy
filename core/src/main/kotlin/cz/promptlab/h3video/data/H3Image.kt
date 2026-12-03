package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class H3ImageFotka(val file: File, val thumb: Nahled? = null)

enum class H3ImageVelikost(val mpx: Int) {
    MP4(4), MP9(9), MP16(16);

    val label: String get() = "$mpx Mpx"
}

enum class H3ImageRezim(private val titleCs: String) {
    OBRAZEK("Obrázek"), STORYBOARD("Storyboard");

    val title: String get() = t(titleCs)
}

enum class H3ImagePanely(val sloupcu: Int, val radku: Int) {
    P4(2, 2), P6(3, 2), P9(3, 3), P12(4, 3), P16(4, 4);

    val pocet: Int get() = sloupcu * radku
    val label: String get() = "$pocet (${sloupcu}×${radku})"
}

enum class H3ImageTvar(private val titleCs: String, val w: Int, val h: Int, val slovy: String) {
    NASIRKU("Na šířku", 16, 9, "widescreen"),
    NAVYSKU("Na výšku", 9, 16, "vertical"),
    CTVEREC("Čtverec", 1, 1, "square");

    val title: String get() = t(titleCs)
}

@Immutable
data class H3ImageScene(

    val fotky: List<H3ImageFotka> = emptyList(),

    val prompt: String = "",

    val dej: String = "",

    val aspect: Aspect = Aspect.SQUARE_1_1,
    val velikost: H3ImageVelikost = H3ImageVelikost.MP4,
    val nahodnySeed: Boolean = true,
    val seed: Long = 42L,
    val rezim: H3ImageRezim = H3ImageRezim.OBRAZEK,
    val panely: H3ImagePanely = H3ImagePanely.P9,
    val tvarPanelu: H3ImageTvar = H3ImageTvar.NASIRKU,

    val loras: List<EditLora> = emptyList(),

    val vylepsit: Boolean = true,
) {
    val storyboard: Boolean get() = rezim == H3ImageRezim.STORYBOARD

    val zadaniKarty: String get() = if (storyboard) dej else prompt

    val uprava: Boolean get() = !storyboard && fotky.isNotEmpty()
    val uploadImages: List<File> get() = if (storyboard) emptyList() else fotky.map { it.file }

    val rozmery: Pair<Int, Int>
        get() = if (storyboard) H3ImageList.platno(panely, tvarPanelu) else H3ImageRozmery.spocitej(aspect, velikost.mpx)

    companion object {

        const val MAX_FOTEK = 16
        const val MAX_FOTEK_KARTA = 6

        val POMERY: List<Aspect> = listOf(
            Aspect.SQUARE_1_1, Aspect.LANDSCAPE_4_3, Aspect.PORTRAIT_3_4, Aspect.LANDSCAPE_3_2,
            Aspect.PORTRAIT_2_3, Aspect.LANDSCAPE_16_9, Aspect.PORTRAIT_9_16, Aspect.ULTRAWIDE_21_9,
        )
    }
}

object H3ImageRozmery {
    const val NASOBEK = 32

    fun spocitej(aspect: Aspect, mpx: Int): Pair<Int, Int> = spocitej(aspect.w.toDouble(), aspect.h.toDouble(), mpx.toDouble())

    fun spocitej(w: Double, h: Double, mpx: Double): Pair<Int, Int> {
        val plocha = mpx * 1024.0 * 1024.0
        val k = sqrt(plocha / (w * h))
        fun zaokrouhli(x: Double) = (x / NASOBEK).roundToInt() * NASOBEK
        return zaokrouhli(w * k) to zaokrouhli(h * k)
    }
}

fun h3ImageProblem(s: H3ImageScene): String? = when {
    s.storyboard -> if (s.dej.isBlank()) t("Napiš, o čem má storyboard být.") else null
    s.prompt.isBlank() && s.uprava -> t("Napiš, co se má na fotce změnit.")
    s.prompt.isBlank() -> t("Napiš, co má na obrázku být.")
    else -> null
}
