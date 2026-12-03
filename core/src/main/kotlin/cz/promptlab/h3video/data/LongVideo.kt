package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.comfy.LongVideoBuilder
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class LongStart(private val nazevCs: String, private val popisCs: String) {
    EXISTING_VIDEO(
        "Navázat na video",
        "Vezme hotové video a plynule na jeho konec naváže další úseky"
    ),
    GENERATED(
        "Začít od nuly",
        "První záběr vznikne z popisu a další úseky na něj navážou"
    );

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)
}

@Immutable
data class LongUsek(
    val key: Int,
    val prompt: String = "",
    val seconds: Float = 7f,

    val lora: String = "",
    val loraSila: Float = 1f,
)

@Immutable
data class LongScene(
    val zacatek: LongStart = LongStart.EXISTING_VIDEO,

    val sourceVideo: File? = null,
    val sourceThumb: Nahled? = null,

    val startPrompt: String = "",
    val startSeconds: Float = 7f,

    val rychlyZacatek: Boolean = false,

    val refs: List<AioSlot> = emptyList(),

    val spolecnaLora: String = "",
    val spolecnaLoraSila: Float = 1f,
    val useky: List<LongUsek> = listOf(LongUsek(key = 1)),
) {

    val aktivniUseky: List<LongUsek> get() = useky.filter { it.prompt.isNotBlank() }

    val canAddUsek: Boolean get() = useky.size < LongVideoBuilder.MAX_USEKU

    val refsWithImage: List<AioSlot> get() = refs.filter { it.image != null }

    val uploadImages: List<File> get() = refsWithImage.mapNotNull { it.image }

    val uploadVideo: File?
        get() = if (zacatek == LongStart.EXISTING_VIDEO) sourceVideo else null

    val odhadSekund: Float
        get() {
            val kontext = LongVideoBuilder.CONTEXT_FRAMES / LongVideoBuilder.FPS.toFloat()
            val zaklad = if (zacatek == LongStart.GENERATED) startSeconds else 0f
            return zaklad + aktivniUseky.sumOf { (it.seconds - kontext).toDouble() }.toFloat()
        }
}

fun longProblem(s: LongScene): String? = when {
    s.zacatek == LongStart.EXISTING_VIDEO && s.sourceVideo == null ->
        t("Vyber video, na které se má navázat.")
    s.zacatek == LongStart.GENERATED && s.startPrompt.isBlank() ->
        t("Napiš, co má být v prvním záběru.")
    s.aktivniUseky.isEmpty() -> t("Vyplň zadání aspoň u jednoho úseku.")
    else -> null
}

fun longHints(s: LongScene): List<String> {
    val out = mutableListOf<String>()
    val n = s.aktivniUseky.size
    if (n >= 4) {
        out += t(
            "Úseků je %d — každý je vlastní vzorkování, takže běh potrvá zhruba %d× dýl než jedno video."
        ).format(n, n)
    }
    if (s.useky.size > n) {
        out += t("Úseky bez zadání se přeskočí — do videa se nedostanou.")
    }
    if (s.zacatek == LongStart.EXISTING_VIDEO && s.refsWithImage.isEmpty()) {
        out += t(
            "Bez referencí drží podobu jen kontext z videa. U delších řetězů se postava " +
                "postupně rozjíždí — pomůže přidat její fotku."
        )
    }
    return out
}
