package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class Model3dKvalita(
    private val nazevCs: String,
    private val popisCs: String,

    val remesh: Int,

    val vyhlazeni: Int,

    val plochy: Int,

    val normaly: Int,

    val krokyStruktura: Int,
    val krokyTvar: Int,
    val krokyZjemneni: Int,
    val krokyTextura: Int,
) {
    RYCHLA(
        "Rychlá",
        "Barvy zapečené do vrcholů sítě. Žádné rozbalování UV ani pečení map — " +
            "hotové řádově dřív, ale v editoru se s tím nedá pracovat.",
        remesh = 512, vyhlazeni = 0, plochy = 200_000, normaly = 1024,
        krokyStruktura = 12, krokyTvar = 20, krokyZjemneni = 12, krokyTextura = 12,
    ),
    PBR(
        "Plné textury",
        "Rozbalí UV a upeče base color, kov, drsnost, normály i stínění. " +
            "Hodnoty jsou ty, které mají uzly jako výchozí.",
        remesh = 512, vyhlazeni = 0, plochy = 200_000, normaly = 1024,
        krokyStruktura = 12, krokyTvar = 20, krokyZjemneni = 12, krokyTextura = 12,
    ),
    MAXIMALNI(
        "Maximální",
        "Jako plné textury, ale s hodnotami z ukázkové šablony ComfyUI: hustší " +
            "remesh, 700 tisíc ploch, vyhlazení a normály 2048. Navíc 20 kroků " +
            "vzorkování ve všech fázích místo 12 — kroky stojí čas, ne paměť. " +
            "Nejdelší běh.",
        remesh = 768, vyhlazeni = 20, plochy = 700_000, normaly = 2048,

        krokyStruktura = 20, krokyTvar = 20, krokyZjemneni = 20, krokyTextura = 20,
    );

    val jePbr: Boolean get() = this != RYCHLA

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)
}

enum class Model3dMotor(
    private val nazevCs: String,
    private val popisCs: String,
    val unet: String,
    val clipVision: String,

    val padFactor: Double,
) {
    TRELLIS(
        "Rychlý",
        "Fotku shrne do jediného otisku a z něj staví tvar. Rychlejší a osvědčené.",
        unet = "trellis_2_int8_convrot.safetensors",
        clipVision = "dino_v3_vit_l.safetensors",
        padFactor = 1.0,
    ),
    PIXAL3D(
        "Přesnější tvar",
        "Kromě otisku dostane i podrobnosti z celé plochy fotky a odhadnutý " +
            "úhel záběru objektivu, takže ví, jak je předmět vůči kameře " +
            "postavený, ne jen jak vypadá. Náročnější na paměť.",
        unet = "pixal3d_int8_convrot.safetensors",
        clipVision = "dino_v3_L_naf_fp32.safetensors",
        padFactor = 1.1,
    ),

    PIXAL3D_MV(
        "Více pohledů",
        "Tvar i povrch skládá z jedné až čtyř fotek z různých stran: zepředu, zleva, zezadu a zprava.",
        unet = "pixal3d_multiview_int8_convrot.safetensors",
        clipVision = "dino_v3_L_naf_fp32.safetensors",
        padFactor = 1.1,
    );

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)

    val technicky: String get() = when (this) {
        TRELLIS -> "TRELLIS.2"
        PIXAL3D -> "Pixal3D"
        PIXAL3D_MV -> "Pixal3D Multi-View"
    }
}

@Immutable
data class Model3dScene(
    val source: File? = null,
    val thumb: Nahled? = null,
    val kvalita: Model3dKvalita = Model3dKvalita.PBR,

    val motor: Model3dMotor = Model3dMotor.TRELLIS,

    val detail: Int = 1024,

    val textura: Int = 2048,

    val pohledy: Map<String, LongMmRef> = emptyMap(),
) {

    val slotyPohledu: List<String>
        get() = if (motor != Model3dMotor.PIXAL3D_MV || source == null) emptyList()
        else listOf("front") + POHLEDY.filter { pohledy[it] != null }

    val uploadImages: List<File>
        get() = listOfNotNull(source) +
            (if (motor == Model3dMotor.PIXAL3D_MV) POHLEDY.mapNotNull { pohledy[it]?.soubor } else emptyList())

    companion object {

        val DETAILY = listOf(1024, 1536)

        val TEXTURY = listOf(1024, 2048, 4096)

        val POHLEDY = listOf("left", "back", "right")

        val NAROCNE_DETAILY = setOf(1536)
        val NAROCNE_TEXTURY = setOf(4096)
    }
}

fun model3dProblem(s: Model3dScene): String? =
    if (s.source == null) t("Vyber fotku předmětu, ze které se má model udělat.") else null

fun model3dHints(@Suppress("UNUSED_PARAMETER") s: Model3dScene): List<String> = emptyList()
