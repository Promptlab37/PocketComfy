package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import org.json.JSONObject
import cz.promptlab.h3video.util.Nahled

enum class LtxRezim(

    val sablona: String,
    private val titleCs: String,
    private val detailCs: String,
) {
    TEXT(
        sablona = "workflow_ltx25_t2v",
        titleCs = "Z textu",
        detailCs = "Jen z popisu. Zvuk k tomu model vymyslí sám",
    ),
    OBRAZEK(
        sablona = "workflow_ltx25_i2v",
        titleCs = "Z obrázku",
        detailCs = "Rozhýbe fotku a dodá k ní zvuk",
    ),
    ZVUK(
        sablona = "workflow_ltx25_audio",
        titleCs = "Ze zvuku",
        detailCs = "Fotka mluví na tvůj zvuk — délka sedí přesně na něj",
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)

    val chceObrazek: Boolean get() = this != TEXT

    val zadavaSeDelka: Boolean get() = this != ZVUK
}

enum class LtxPomer(

    val hodnota: String,
    private val titleCs: String,
) {
    NA_VYSKU("9:16 (Portrait Widescreen)", "Na výšku (9:16)"),
    NA_SIRKU("16:9 (Widescreen)", "Na šířku (16:9)"),
    CTVEREC("1:1 (Square)", "Čtverec (1:1)"),
    PORTRET("3:4 (Portrait Standard)", "Na výšku (3:4)");

    val title: String get() = t(titleCs)
}

@Immutable
data class LtxScene(

    val rezim: LtxRezim = LtxRezim.OBRAZEK,

    val obrazek: java.io.File? = null,

    val nahled: Nahled? = null,

    val zvuk: java.io.File? = null,

    val zvukSekund: Float = 0f,

    val popis: String = "",

    val pomer: LtxPomer = LtxPomer.NA_VYSKU,

    val sekundy: Float = 5f,

    val lora: EditLora = EditLora(),

    val dalsiLory: List<EditLora> = emptyList(),
) {

    val vsechnyLory: List<EditLora> get() = (listOf(lora) + dalsiLory).filter { it.name.isNotBlank() }

    fun loraNa(slot: Int): EditLora = if (slot == 0) lora else dalsiLory.getOrElse(slot - 1) { EditLora() }

    val mistLor: Int get() = minOf(MAX_LOR, vsechnyLory.size + 1)

    val snimku: Int get() {
        val delka = if (rezim == LtxRezim.ZVUK) zvukSekund else sekundy
        return if (delka > 0f) Math.round(FPS * delka) + 1 else 0
    }

    companion object {

        const val MAX_LOR = 4

        const val FPS = 25

        const val ROZUMNY_STROP_S = 20f

        const val MIN_SEKUND = 2f
        const val MAX_SEKUND = 20f
    }
}

fun ltxProblem(s: LtxScene): String? = when {
    s.rezim.chceObrazek && s.obrazek?.exists() != true ->
        t("Vyber fotku, ze které video začne.")
    s.rezim == LtxRezim.ZVUK && s.zvuk?.exists() != true ->
        t("Vyber zvuk, na který se bude mluvit.")
    s.popis.isBlank() -> t("Popiš scénu — kdo je v záběru a co dělá.")
    else -> null
}

fun ltxHints(s: LtxScene): List<String> {
    val out = mutableListOf<String>()
    if (s.rezim == LtxRezim.ZVUK) {
        if (s.zvukSekund > LtxScene.ROZUMNY_STROP_S) {
            out += t("Zvuk je delší než 20 s. Běh poroste do desítek minut, ") +
                t("protože se model nevejde do paměti grafiky celý.")
        }
    } else {

    }
    return out
}
