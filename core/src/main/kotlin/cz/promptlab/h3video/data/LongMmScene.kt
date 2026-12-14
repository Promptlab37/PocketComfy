package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class LongMmRezim(private val titleCs: String, private val popisCs: String) {
    PRVNI("První záběr", "Založí nový řetěz a uloží jeho latent"),
    NAVAZANI("Navázat", "Přidá další kus k hotovému videu");

    val title: String get() = t(titleCs)
    val popis: String get() = t(popisCs)
}

enum class LongMmRozliseni(val kod: String, private val titleCs: String) {
    R480("480P", "480p"),

    R540("540P", "540p · 0,5 MP"),
    R640("640P", "640p"),
    R720("720P", "720p"),

    R768("768P", "768p · 1 MP");

    val title: String get() = t(titleCs)

    val megapixely: Double get() = when (this) {
        R480 -> 0.4
        R540 -> 0.5
        R640 -> 0.7
        R720 -> 0.9
        R768 -> 1.0
    }

    val nizkeProDvaPruchody: String get() = when (this) {
        R480 -> "360P"
        R540 -> "360P"
        R640 -> "416P"
        R720 -> "480P"
        R768 -> "480P"
    }

    val nasobekPlochy: Float get() = when (this) {
        R480 -> 1f
        R540 -> 1.25f
        R640 -> 1.78f
        R720 -> 2.25f
        R768 -> 2.5f
    }
}

enum class LongMmPomer(val kod: String, private val titleCs: String) {
    NASIRKU("16:9", "Na šířku"),
    NAVYSKU("9:16", "Na výšku"),
    CTVEREC("1:1", "Čtverec");

    val title: String get() = t(titleCs)
}

enum class LongMmPozornost(private val titleCs: String, private val popisCs: String) {

    SAGE("Sage", ""),

    KITCHEN("Comfy Kitchen INT8", ""),

    SERVER("Nechat na serveru", ""),

    PLNA("Bez Sage", "");

    val title: String get() = t(titleCs)
    val popis: String get() = t(popisCs)
}

private const val SLOZKA = '\\'

enum class LongMmModel(
    val unet: String,
    val lora: String,

    val silaPrvni: Float,
    val silaDalsi: Float,

    val kroky: Int,

    val nacitac: String = "MiniMaxH3TurboLoRA",

    val krokyNahore: Int = 0,

    val sampler: String = "",
    private val titleCs: String,
    private val popisCs: String,
) {

    TURBO(
        unet = "minimax_h3_fl2va_pruned_int8_convrot.safetensors",
        lora = "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
        silaPrvni = 0.8f, silaDalsi = 0.75f, kroky = 7,

        titleCs = "Rychlé",
        popisCs = "",
    ),

    FASTVIDEO(
        unet = "minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors",

        lora = "h3" + SLOZKA + "TaoMate-H3-3step-ComfyUI.safetensors",
        silaPrvni = 1.0f, silaDalsi = 1.0f, kroky = 4,
        titleCs = "Nejrychlejší",
        popisCs = "Čtyřkrokový model, k němu LoRA TaoMate",
    ),

    EROS(
        unet = "10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors",
        lora = "10Eros_Max_H3_test2_pruned_r128.safetensors",
        silaPrvni = 0.5f, silaDalsi = 0.5f, kroky = 10,
        nacitac = "LoraLoaderModelOnly",
        titleCs = "Kvalitní s detaily",
        popisCs = "Eros model i Eros LoRA",
    ),

    TRIPLUSDVA(
        unet = "minimax_h3_fl2va_pruned_int8_convrot.safetensors",
        lora = "h3" + SLOZKA + "TaoMate-H3-3step-ComfyUI.safetensors",
        silaPrvni = 1.0f, silaDalsi = 1.0f, kroky = 3, krokyNahore = 2,
        titleCs = "Ostřejší (dva průchody)",
        popisCs = "Tři kroky dole, zvětšení latentu, dva nahoře",
    ),

    EROSTURBO(
        unet = "10Eros_Max_h3_TURBO-hybrid_beta5_int8.safetensors",
        lora = "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
        silaPrvni = 0f, silaDalsi = 0f, kroky = 6,
        sampler = "res_multistep",
        titleCs = "Rychlé s detaily",
        popisCs = "",
    ),

    SINGULARITY(
        unet = "Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors",
        lora = "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
        silaPrvni = 1.0f, silaDalsi = 1.0f, kroky = 8,
        titleCs = "Ostré HD",
        popisCs = "",
    ),

    V2KVALITA(
        unet = "minimax_h3_ref2va_pruned_int8_convrot.safetensors",
        lora = "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
        silaPrvni = 0f, silaDalsi = 0f, kroky = 20,
        sampler = "res_multistep",
        titleCs = "Nejvěrnější",
        popisCs = "",
    );

    val dvojiPruchod: Boolean get() = krokyNahore > 0

    val title: String get() = t(titleCs)
    val popis: String get() = t(popisCs)
}

@Immutable
data class LongMmRef(val soubor: File, val nahled: Nahled? = null)

@Immutable
data class LongMmScene(
    val rezim: LongMmRezim = LongMmRezim.PRVNI,

    val prompt: String = "",

    val sekundy: Int = 5,
    val rozliseni: LongMmRozliseni = LongMmRozliseni.R540,
    val pomer: LongMmPomer = LongMmPomer.NASIRKU,

    val referenceVNavazani: Boolean = false,

    val model: LongMmModel = LongMmModel.TURBO,

    val kroky: Int = LongMmModel.TURBO.kroky,

    val loraSila: Float = -1f,

    val dvaPruchodyVolba: Int = -1,

    val krokyNahore: Int = -1,

    val pozornost: LongMmPozornost = LongMmPozornost.SAGE,

    val shiftZvuk: Double = cz.promptlab.h3video.comfy.LongMmBuilder.SHIFT_AUDIO,

    val ostrost: Float = 0f,

    val realismus: Boolean = false,
    val realismusSila: Float = 0.7f,

    val detaily: Boolean = false,
    val detailySila: Float = cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI,

    val hudba: Boolean = true,

    val reference: List<LongMmRef> = emptyList(),

    val zdroj: File? = null,
    val zdrojNahled: Nahled? = null,

    val latent: String = "",

    val nazev: String = "zaber",
) {

    val uploadImages: List<File> get() = reference.map { it.soubor }

    val dvaPruchody: Boolean
        get() = model.dvojiPruchod && dvaPruchodyVolba != 0

    val krokyNahoreEfektivni: Int
        get() = (if (krokyNahore > 0) krokyNahore else model.krokyNahore)
            .coerceIn(1, (kroky - 1).coerceAtLeast(1))

    val silaLory: Float
        get() = if (loraSila >= 0f) loraSila
        else if (rezim == LongMmRezim.PRVNI) model.silaPrvni else model.silaDalsi

    val uploadVideo: File? get() = zdroj.takeIf { rezim == LongMmRezim.NAVAZANI }

    val latentSediNaRetez: Boolean
        get() {
            val jmeno = nazev.trim().replace(' ', '_')
                .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .ifBlank { "zaber" }
            return latent.isBlank() || latent.startsWith(jmeno + "_")
        }

    companion object {

        const val MAX_REFERENCI = 4

        const val MIN_S = 2
        const val MAX_S = 30

        const val MIN_KROKU = 2
        const val MAX_KROKU = 30

        const val VODITKO_S = 8.0

        const val KONTEXT_SNIMKU = 22
    }
}

fun longMmProblem(s: LongMmScene): String? = when {
    s.prompt.isBlank() -> t("Napiš, co se má v záběru dít.")
    s.nazev.isBlank() -> t("Pojmenuj řetěz — podle toho se latenty na serveru číslují.")
    s.rezim == LongMmRezim.NAVAZANI && s.zdroj == null ->
        t("Vyber video, na které se má navázat.")
    s.rezim == LongMmRezim.NAVAZANI && s.latent.isBlank() ->
        t("Vyber latent záběru, ze kterého se pokračuje. Nabídku plní server.")

    s.rezim == LongMmRezim.NAVAZANI && !s.latentSediNaRetez ->
        t("Vybraný latent patří k jinému řetězu než „%s“. Vyber latent, který začíná tímhle jménem, nebo řetěz přejmenuj.")
            .format(s.nazev.trim())
    else -> null
}

fun longMmHints(s: LongMmScene): List<String> = buildList {
    if (s.rezim == LongMmRezim.PRVNI) {

        if (s.rozliseni != LongMmRozliseni.R480) {
        }
        if (s.reference.isNotEmpty()) {
            add(t("Na fotky se v zadání odkazuje značkami <Picture 1>, <Picture 2>… Bez zmínky si jich model nemusí všimnout."))
        }
    } else {
    }
}
