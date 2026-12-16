package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

@Immutable

enum class EditMotor(private val nazevCs: String, private val popisCs: String) {
    QWEN21(
        "Qwen Image 2.1",
        "Nový 7B model pro přesné úpravy, text a věrnost lidí i výrobků. Umí až " +
            "10 obrázků a průhledné RGBA, ale potřebuje nejnovější ComfyUI. " +
            "Výzkumná licence dovoluje bez zvláštního souhlasu jen nekomerční použití.",
    ),

    FLUX3(
        "FLUX 3 Klein",
        "Nejnovější FLUX. Na předlohy se v zadání odkazuje <ref_image_0> a <ref_image_1>.",
    ),

    H3IMAGE(
        "MiniMax H3 Image",
        "Velké rozlišení (4–16 Mpx), ostrý detail a nápisy. Na předlohy se v zadání odkazuje " +
            "<Picture 1>, <Picture 2>… Podobu tváře drží hůř než Qwen Image 2.1.",
    ),

    SENSENOVA(
        "SenseNova U1.6",
        "Ostrý drobný text a samooprava nápisů, výsledek ve 4 Mpx podle tvaru fotky. Až 3 předlohy navíc.",
    );

    companion object {

        fun zUlozeneho(jmeno: String?): EditMotor = entries.firstOrNull { it.name == jmeno } ?: QWEN21
    }

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)
}

enum class Qwen21Resolution(val pixels: Int, private val labelCs: String) {
    ORIGINAL(0, "Původní velikost"),
    STANDARD(1024, "1024 px — doporučeno"),
    NATIVE_2K(2048, "2048 px — maximum");

    val label: String get() = t(labelCs)
}

enum class Qwen21CacheDevice(val value: String, private val labelCs: String) {
    AUTO("auto", "Automaticky"),
    GPU("gpu", "Grafická karta"),
    CPU("cpu", "Operační paměť"),
    OFF("off", "Vypnout cache");

    val label: String get() = t(labelCs)
}

enum class Qwen21CachePrecision(val value: String, private val labelCs: String) {
    DEFAULT("default", "Plná přesnost"),
    INT8("int8", "INT8 — poloviční cache"),
    INT4("int4", "INT4 — čtvrtinová cache");

    val label: String get() = t(labelCs)
}

data class EditReference(val file: File, val thumb: Nahled?)

data class ImageEditScene(

    val motor: EditMotor = EditMotor.QWEN21,

    val source: File? = null,
    val thumb: Nahled? = null,

    val person: File? = null,
    val personThumb: Nahled? = null,

    val moreReferences: List<EditReference> = emptyList(),

    val prompt: String = "",

    val qwen21Steps: Int = 25,

    val qwen21Resolution: Qwen21Resolution = Qwen21Resolution.STANDARD,

    val qwen21CacheDevice: Qwen21CacheDevice = Qwen21CacheDevice.AUTO,
    val qwen21CachePrecision: Qwen21CachePrecision = Qwen21CachePrecision.DEFAULT,

    val qwen21Transparent: Boolean = false,

    val qwen21Detailer: Boolean = false,

    val flux3Pup: Boolean = true,

    val flux3PupOdvazany: Boolean = true,

    val qwen21Vylepsit: Boolean = true,

    val sensenovaTurbo: Boolean = false,
    val sensenovaVylepsit: Boolean = true,
    val sensenovaSamooprava: Boolean = true,

    val vylepsit: Boolean = true,

    val modelLoras: Map<EditMotor, EditLora> = emptyMap(),

    val megapixels: Float = 1f,
    val aspect: Aspect = Aspect.SQUARE_1_1,

    val h3Velikost: H3ImageVelikost = H3ImageVelikost.MP4,
) {
    val selectedLora: EditLora get() = modelLoras[motor] ?: EditLora()

    val viceReferenci: Boolean get() = motor == EditMotor.QWEN21 || motor == EditMotor.H3IMAGE || motor == EditMotor.SENSENOVA

    val maxReferenci: Int
        get() = when (motor) {
            EditMotor.QWEN21 -> MAX_QWEN21_REFERENCES
            EditMotor.H3IMAGE -> MAX_H3_REFERENCES
            EditMotor.SENSENOVA -> MAX_SENSENOVA_REFERENCES
            else -> 1
        }

    fun jakoH3Image(): H3ImageScene = H3ImageScene(
        fotky = uploadImages.map { H3ImageFotka(it) },
        prompt = prompt.trim(),
        velikost = h3Velikost,
        loras = listOfNotNull(selectedLora.takeIf { it.name.isNotBlank() }),
        vylepsit = vylepsit,
    )

    fun withLora(lora: EditLora): ImageEditScene = copy(modelLoras = modelLoras + (motor to lora))

    val resolution: Resolution get() = Resolution.of(aspect, megapixels)

    val hasPerson: Boolean get() = person != null

    val references: List<EditReference>
        get() = listOfNotNull(person?.let { EditReference(it, personThumb) }) + moreReferences

    fun withReferences(items: List<EditReference>): ImageEditScene {
        val refs = items.take(MAX_QWEN21_REFERENCES)
        return copy(
            person = refs.firstOrNull()?.file,
            personThumb = refs.firstOrNull()?.thumb,
            moreReferences = refs.drop(1),
        )
    }

    fun sFotkouPostavy(f: File, nahled: Nahled?): ImageEditScene? = when {
        source == null -> copy(source = f, thumb = nahled)
        references.size < maxReferenci -> withReferences(references + EditReference(f, nahled))
        else -> null
    }

    fun zTextuSFotkou(f: File, nahled: Nahled?, novyMotor: EditMotor, zadani: String, lora: EditLora?): ImageEditScene {
        val s = copy(source = f, thumb = nahled, motor = novyMotor, prompt = zadani.ifBlank { prompt })
        val l = lora?.takeIf { it.name.isNotBlank() && it.strength.isFinite() && it.strength > 0f } ?: return s
        return s.withLora(l)
    }

    val qwen21Prompt: String
        get() = buildString {
            append(prompt.trim())
            if (qwen21Transparent) {
                if (isNotEmpty()) append(" ")
                append("The output must be an RGBA image with alpha channel and a transparent background.")
            }
        }

    val uploadImages: List<File>
        get() = if (viceReferenci) {
            listOfNotNull(source) + references.take(maxReferenci).map { it.file }
        } else {
            listOfNotNull(source, person)
        }

    companion object {

        const val MAX_MEGAPIXELS = 2f

        const val MAX_QWEN21_REFERENCES = 9

        const val MAX_H3_REFERENCES = H3ImageScene.MAX_FOTEK_KARTA - 1

        const val MAX_SENSENOVA_REFERENCES = 3
    }
}

fun imageEditProblem(s: ImageEditScene): String? = when {
    s.source == null -> t("Vyber fotku, kterou chceš upravit.")
    s.prompt.isBlank() -> t("Napiš, co se má na fotce změnit.")
    else -> null
}

fun imageEditHints(s: ImageEditScene): List<String> {
    val out = mutableListOf<String>()
    val text = s.prompt.lowercase()
    if (s.motor == EditMotor.QWEN21) {

        if (!s.qwen21Vylepsit && s.references.isNotEmpty() && !Regex("<image\\d+>").containsMatchIn(s.prompt)) {
            out += t("Vylepšovač je vypnutý: u více předloh napiš do zadání <image1>, <image2>…, ať model ví, z které má co převzít.")
        }
        if (s.qwen21Resolution == Qwen21Resolution.NATIVE_2K) {
            out += t("Kódování referencí ve 2K bere výrazně víc paměti. Když dojde VRAM nebo RAM, vrať 1024 px a cache dej na INT8.")
        }
        return out
    }
    if (s.motor == EditMotor.H3IMAGE) {
        if (!s.vylepsit && s.references.isNotEmpty() && !Regex("<Picture \\d+>").containsMatchIn(s.prompt)) {
            out += t("Vylepšovač je vypnutý: u více předloh napiš do zadání <Picture 1>, <Picture 2>…, ať model ví, z které má co převzít.")
        }
        return out
    }
    if (listOf("odeber", "smaž", "smaz", "vymaž", "vymaz", "remove", "delete", "erase")
            .any { it in text }
    ) {
        out += t("Mazání věcí z obrázku tenhle model spolehlivě neumí — je to jeho ") +
            t("nejslabší úloha. Zkus místo mazání popsat, co má být na tom místě místo toho.")
    }
    if (s.hasPerson) {
        out += t("Obě předlohy jdou do modelu naráz: první je scéna, druhá vkládaná osoba. ") +
            t("U dvou lidí drž rozlišení kolem 1 MP, výš se podoba rozpadá.")
    }
    if (s.megapixels > 1.2f) {
        out += t("Nad zhruba 1 MP se u tohohle modelu začíná obsah zdvojovat. ") +
            t("Radši uprav v menším a zvětši potom v kartě Vylepšit fotku.")
    }
    return out
}
