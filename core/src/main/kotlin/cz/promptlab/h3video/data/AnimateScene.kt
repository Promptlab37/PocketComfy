package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

@Immutable
data class AnimateScene(

    val fotka: File? = null,

    val nahled: Nahled? = null,

    val video: File? = null,

    val videoSekund: Float = 0f,

    val videoSnimku: Int = 0,

    val naVysku: Boolean = true,

    val postava: String = "",

    val prostredi: String = "",

    val pohyb: String = "",
) {
    val sirka: Int get() = if (naVysku) KRATSI else DELSI
    val vyska: Int get() = if (naVysku) DELSI else KRATSI

    val useku: Int
        get() = if (videoSnimku < 2) 1 else (videoSnimku - 2) / (SNIMKU_NA_USEK - 1) + 1

    val zadani: String
        get() = listOfNotNull(
            postava.trim().takeIf { it.isNotEmpty() }?.let { "Character Description: $it" },
            prostredi.trim().takeIf { it.isNotEmpty() }?.let { "Background description: $it" },
        ).joinToString("\n")

    val uploadImages: List<File> get() = listOfNotNull(fotka)

    companion object {

        const val SNIMKU_NA_USEK = 81

        const val KRATSI = 480
        const val DELSI = 832
    }
}

fun animateProblem(s: AnimateScene): String? = when {
    s.fotka == null -> t("Vyber fotku postavy.")
    s.video == null -> t("Vyber video s pohybem.")
    else -> null
}
