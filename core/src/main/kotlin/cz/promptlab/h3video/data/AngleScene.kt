package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.comfy.AngleBuilder
import cz.promptlab.h3video.util.Nahled
import java.io.File

@Immutable
data class AngleScene(
    val source: File? = null,
    val thumb: Nahled? = null,

    val azimut: Int = 0,

    val vyska: Int = 1,

    val odstup: Int = 1,
) {
    val uploadImages: List<File> get() = listOfNotNull(source)

    val zadani: String get() = AngleBuilder.prompt(azimut, vyska, odstup)

    val popis: String get() = AngleBuilder.popis(azimut, vyska, odstup)
}

fun angleProblem(s: AngleScene): String? =
    if (s.source == null) t("Vyber fotku, ze které se má udělat jiný úhel.") else null
