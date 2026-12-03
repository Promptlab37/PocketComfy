package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

@Immutable
data class UpscaleScene(
    val source: File? = null,
    val thumb: Nahled? = null,

    val grid: String = "2x2",

    val metoda: UpscaleMetoda = UpscaleMetoda.SEEDVR2,

    val dlssNasobek: String = "1x",

    val dlssStyl: DlssStyl = DlssStyl.PRIROZENY,

    val dlssSila: Float = 1f,

    val dlssPlet: Boolean = true,

    val chytreNasobek: Float = 2f,

    val realSila: Float = 1f,

    val kandinskyNasobek: String = "4",

    val kandinskyKreativita: Int = 4,
) {
    val uploadImages: List<File> get() = listOfNotNull(source)

    val tilesPerSide: Int get() = grid.substringBefore('x').toIntOrNull() ?: 2

    companion object {

        val GRIDS = listOf("2x2", "3x3", "4x4")

        val DLSS_NASOBKY = listOf("1x", "1.5x", "2x", "3x")
    }
}

enum class UpscaleMetoda(val stitek: String, val popis: String) {
    SEEDVR2(
        "SeedVR2 (gigapixel)",
        "Difuzní model dokreslí detaily, které v předloze nejsou. Minuty až desítky minut."
    ),
    DLSS(
        "DLSS 5 (rychlé)",
        "NVIDIA Neural Rendering rekonstruuje, co ve fotce je. Sekundy, ale nic si nevymýšlí."
    ),
    CHYTRE(
        "Chytré zvětšení",
        "Vidoucí model napíše prompt každé dlaždici a Qwen Image 2.1 ji přegeneruje s novým detailem. Minuty."
    ),
    KANDINSKY(
        "Kandinsky ImageSR",
        "Jednokrokový difuzní model zvětší fotku 2× nebo 4× a dokreslí ostré detaily. Sekundy až pár minut."
    ),
    REALNA(
        "Realistická fotka",
        "Podle hloubky obrazu přidá rozostření pozadí, filmové zrno, opar a vady objektivu, aby obrázek působil jako skutečná fotka. Nezvětšuje. Pár sekund."
    ),
}

enum class DlssStyl(val uzel: String, val stitek: String) {
    VYCHOZI("Default", "Výchozí"),
    PRIROZENY("Natural", "Přirozený"),
    FILMOVY("Cinematic", "Filmový"),
}

fun upscaleProblem(s: UpscaleScene): String? =
    if (s.source == null) t("Vyber fotku, kterou chceš zvětšit.") else null

fun upscaleHints(s: UpscaleScene): List<String> {
    val out = mutableListOf<String>()
    if (s.metoda == UpscaleMetoda.DLSS) {
        if (s.dlssNasobek == "3x") {
            out += t(
                "Zvětšení 3× je „Ultra Performance\" — DLSS má na rekonstrukci nejmíň " +
                    "podkladu a výsledek bývá měkčí než při 2×."
            )
        }
        return out
    }
    if (s.metoda == UpscaleMetoda.REALNA) return out
    if (s.metoda == UpscaleMetoda.KANDINSKY) {
        if (s.kandinskyKreativita >= 6) out += t(
            "Vysoká kreativita dovolí modelu víc měnit předlohu — u tváří a drobného písma se může odchýlit od originálu."
        )
        return out
    }
    if (s.tilesPerSide >= 3) {
        out += t(
            "Mřížka %s znamená %d dlaždic — výsledek kolem %d tisíc pixelů, ale poběží to " +
                "násobně déle než 2×2."
        ).format(s.grid, s.tilesPerSide * s.tilesPerSide, s.tilesPerSide * 3)
    }
    return out
}
