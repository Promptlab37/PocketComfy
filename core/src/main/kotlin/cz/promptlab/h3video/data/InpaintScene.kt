package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class InpaintModel(
    private val titleCs: String,
    private val detailCs: String,
) {

    FILL(
        titleCs = "Flux Fill",
        detailCs = "Domaluje do masky to, co popíšeš — na tohle je trénovaný",
    ),

    KLEIN(
        titleCs = "FLUX.2 Klein",
        detailCs = "Rychlejší (4 kroky), ale poslouchá příkazy — „dej mu plnovous“",
    ),

    QWEN21(
        titleCs = "Qwen Image 2.1",
        detailCs = "Nejlíp drží podobu lidí, ale je nejpomalejší (25 kroků)",
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)
}

enum class InpaintRezim(
    private val titleCs: String,
    private val detailCs: String,
) {

    MASKA(
        titleCs = "Domalovat do masky",
        detailCs = "Začmáráš místo a model ho přemaluje podle věty",
    ),

    ROZSIRIT(
        titleCs = "Rozšířit obrázek",
        detailCs = "Přilepí k fotce nové místo a domaluje, co tam chybí",
    ),

    ODSTRANIT(
        titleCs = "Odstranit předmět",
        detailCs = "Začmáráš předmět a zmizí",
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)

    val chceMasku: Boolean get() = this != ROZSIRIT

    val chceZadani: Boolean get() = this != ODSTRANIT
}

fun odstraneniDostupne(model: InpaintModel, loryNaServeru: List<String>): Boolean =
    model == InpaintModel.QWEN21 &&
        cz.promptlab.h3video.comfy.InpaintBuilder.ODSTRANENI_LORA in loryNaServeru

fun inpaintRezimy(model: InpaintModel, loryNaServeru: List<String>): List<InpaintRezim> =
    InpaintRezim.entries.filter { it != InpaintRezim.ODSTRANIT || odstraneniDostupne(model, loryNaServeru) }

enum class Smer(private val titleCs: String) {
    DOLU("Dolů"),
    NAHORU("Nahoru"),
    VLEVO("Vlevo"),
    VPRAVO("Vpravo");

    val title: String get() = t(titleCs)
}

@Immutable
data class InpaintScene(

    val source: File? = null,
    val thumb: Nahled? = null,

    val sirka: Int = 0,
    val vyska: Int = 0,

    val mask: File? = null,

    val prompt: String = "",
    val model: InpaintModel = InpaintModel.FILL,

    val lora: String = "",
    val loraSila: Float = 0.9f,

    val sila: Float = 1.0f,

    val rezim: InpaintRezim = InpaintRezim.MASKA,

    val smery: Set<Smer> = setOf(Smer.DOLU),

    val procenta: Map<Smer, Int> = emptyMap(),
) {
    val maskPainted: Boolean get() = mask != null

    fun ucinna(loryNaServeru: List<String>): InpaintScene =
        if (rezim == InpaintRezim.ODSTRANIT && !odstraneniDostupne(model, loryNaServeru))
            copy(rezim = InpaintRezim.MASKA)
        else this

    val uploadImages: List<File> get() =
        if (rezim.chceMasku) listOfNotNull(source, mask) else listOfNotNull(source)

    fun procento(smer: Smer): Int = procenta[smer] ?: PROCENT_VYCHOZI

    private fun dil(smer: Smer): Double = if (smer in smery) procento(smer) / 100.0 else 0.0

    val podilFotky: Int get() {
        val w = 1.0 + dil(Smer.VLEVO) + dil(Smer.VPRAVO)
        val h = 1.0 + dil(Smer.NAHORU) + dil(Smer.DOLU)
        return kotlin.math.floor(100.0 / (w * h) + 1e-9).toInt()
    }

    fun pridano(smer: Smer): Double = dil(smer)

    companion object {
        const val PROCENT_VYCHOZI = 40
        const val PROCENT_MIN = 10
        const val PROCENT_KROK = 5

        const val PODIL_VAROVANI = 45
    }
}

fun loryProModel(model: InpaintModel, vse: List<String>): List<String> {
    val flux2Znaky = listOf("klein", "flux2", "flux.2", "f2k")
    return when (model) {
        InpaintModel.KLEIN -> vse.filter { jmeno ->
            flux2Znaky.any { jmeno.contains(it, ignoreCase = true) }
        }
        InpaintModel.FILL -> vse.filter { jmeno ->
            val flux = jmeno.contains("flux", true) || jmeno.contains("-f1", true)
            flux && flux2Znaky.none { jmeno.contains(it, ignoreCase = true) }
        }

        InpaintModel.QWEN21 -> vse.filter { Qwen21Lora.soubor(it) }
    }.sorted()
}

fun inpaintProblem(s: InpaintScene): String? = when {
    s.source == null -> if (s.rezim.chceMasku)
        t("Vyber fotku, do které se má domalovávat.")
    else t("Vyber fotku, kterou chceš rozšířit.")
    s.rezim == InpaintRezim.ODSTRANIT && !s.maskPainted ->
        t("Začmárej prstem předmět, který má zmizet.")
    s.rezim.chceMasku && !s.maskPainted ->
        t("Začmárej prstem místo, které se má přemalovat.")
    !s.rezim.chceMasku && s.smery.isEmpty() ->
        t("Vyber aspoň jeden směr, kam se má fotka rozšířit.")

    s.rezim.chceMasku && s.rezim.chceZadani && s.prompt.isBlank() ->
        t("Napiš, co má na zamaskovaném místě být.")
    else -> null
}

fun inpaintHints(s: InpaintScene): List<String> {
    val out = mutableListOf<String>()
    if (!s.rezim.chceMasku) {

        if (s.prompt.isBlank()) {
        }
        if (s.smery.isNotEmpty() && s.podilFotky < InpaintScene.PODIL_VAROVANI) {
            out += t("Fotka zabere jen %d %% obrázku. Spolehlivější je rozšířit dvakrát.")
                .format(s.podilFotky)
        }
        return out
    }
    if (s.maskPainted) {
    }

    if (s.lora.isBlank()) {
    }
    return out
}
