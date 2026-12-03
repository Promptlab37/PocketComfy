package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

@Immutable
data class RestoreScene(
    val source: File? = null,
    val thumb: Nahled? = null,

    val pokyn: String = "",

    val doostrit: Boolean = true,

    val doostritNasobek: String = "1x",

    val verne: Boolean = true,
) {
    val uploadImages: List<File> get() = listOfNotNull(source)
}

fun restoreProblem(s: RestoreScene): String? =
    if (s.source == null) t("Vyber fotku, kterou chceš opravit.") else null
