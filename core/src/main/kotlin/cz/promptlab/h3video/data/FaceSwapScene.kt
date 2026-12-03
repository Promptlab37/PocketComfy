package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class SwapMotor(private val titleCs: String) {

    QWEN21("Qwen Image 2.1"),

    FLUX("Flux Fill");

    val title: String get() = t(titleCs)
}

enum class SwapCast(private val titleCs: String) {
    HLAVA("Hlava"),
    TELO("Celé tělo");

    val title: String get() = t(titleCs)
}

fun teloDostupne(motor: SwapMotor, loryNaServeru: List<String>): Boolean =
    motor == SwapMotor.QWEN21 && cz.promptlab.h3video.comfy.FaceSwapBuilder.LORA_TELO in loryNaServeru

@Immutable
data class FaceSwapScene(

    val target: File? = null,
    val targetThumb: Nahled? = null,

    val mask: File? = null,

    val face: File? = null,
    val faceThumb: Nahled? = null,
    val motor: SwapMotor = SwapMotor.QWEN21,
    val cast: SwapCast = SwapCast.HLAVA,
) {
    val maskPainted: Boolean get() = mask != null

    fun ucinna(loryNaServeru: List<String>): FaceSwapScene =
        if (cast == SwapCast.TELO && !teloDostupne(motor, loryNaServeru)) copy(cast = SwapCast.HLAVA)
        else this

    val chceMasku: Boolean get() = motor == SwapMotor.FLUX

    val uploadImages: List<File>
        get() = if (chceMasku) listOfNotNull(target, face, mask) else listOfNotNull(target, face)
}

fun faceSwapProblem(s: FaceSwapScene): String? = when {
    s.target == null -> t("Vyber fotku, ve které se má vyměnit tvář.")
    s.chceMasku && !s.maskPainted -> t("Začmárej prstem obličej, který se má vyměnit.")
    s.face == null -> if (s.cast == SwapCast.TELO) t("Vyber fotku s novou postavou.")
    else t("Vyber fotku s novou tváří.")
    else -> null
}

fun faceSwapHints(s: FaceSwapScene): List<String> {
    val out = mutableListOf<String>()
    if (s.face != null) {
    }
    return out
}
