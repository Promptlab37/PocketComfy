package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class UpravaRezim(private val titleCs: String) {
    PREMALOVAT("Přemalovat"),
    POSTAVA("Vyměnit postavu"),
    PREDLOHA("Podle předlohy"),
    ZADANI("Podle zadání"),
    HLAS("Změnit hlas"),

    RYCHLOST("Rychlost pohybu");

    val title: String get() = t(titleCs)
}

enum class PredlohaDruh(private val titleCs: String) {
    OBRYSY("Obrysy"),
    POZA("Póza");

    val title: String get() = t(titleCs)
}

enum class PostavaMotor(private val titleCs: String, private val delkaCs: String) {
    SCAIL("SCAIL-2", "celé video"),
    H3("MiniMax H3", "do 20 s");

    val title: String get() = t(titleCs)
    val delka: String get() = t(delkaCs)
}

enum class VylepseniRezim(private val titleCs: String) {
    ZVETSIT("Zvětšit"),
    ZPLYNULIT("Zplynulit"),

    OBNOVIT("Obnovit detaily");

    val title: String get() = t(titleCs)
}

enum class PohybRezim(private val titleCs: String, val karta: Mode) {
    HUDBA("Podle hudby", Mode.DANCE),
    VIDEO("Podle videa", Mode.ANIMATE);

    val title: String get() = t(titleCs)
}

@Immutable
data class UpravaScene(
    val video: File? = null,
    val rezim: UpravaRezim = UpravaRezim.PREMALOVAT,

    val popis: String = "",

    val maskTarget: String = "",
    val maskObjects: Int = 1,

    val refs: List<AioSlot> = listOf(AioSlot(key = 1)),

    val sekundy: Float = 5f,

    val postava: File? = null,
    val postavaNahled: Nahled? = null,

    val kohoVymenit: String = "",

    val naVysku: Boolean = true,

    val videoSekund: Float = 0f,
    val motorPostavy: PostavaMotor = PostavaMotor.SCAIL,

    val postavaOd: Float = 0f,
    val postavaDo: Float = 0f,

    val predlohaDruh: PredlohaDruh = PredlohaDruh.POZA,
    val predlohaRychle: Boolean = true,

    val predlohaSekundy: Float = PREDLOHA_MIN_S,

    val zadaniRychle: Boolean = true,

    val zadaniReference: File? = null,
    val zadaniReferenceNahled: Nahled? = null,

    val videoSirka: Int = 0,
    val videoVyska: Int = 0,
    val videoSnimku: Int = 0,

    val videoMaZvuk: Boolean = true,

    val hlasId: String = "",
    val hlasNazev: String = "",
    val hlasVzorek: File? = null,

    val rychlost: Float = 1.5f,

    val rychlostCast: Boolean = false,

    val rychlostOd: Float = 0f,
    val rychlostDo: Float = 0f,

    val rychlostNabeh: Float = 0.5f,
) {
    val refsWithImage: List<AioSlot> get() = refs.filter { it.image != null }
    val canAddRef: Boolean get() = refs.size < AioScene.MAX_REFS

    val uploadImages: List<File>
        get() = when (rezim) {
            UpravaRezim.PREMALOVAT -> doAio().uploadImages
            UpravaRezim.POSTAVA -> listOfNotNull(postava)
            UpravaRezim.PREDLOHA -> emptyList()

            UpravaRezim.ZADANI -> listOfNotNull(zadaniReference)

            UpravaRezim.HLAS -> emptyList()
            UpravaRezim.RYCHLOST -> emptyList()
        }

    companion object {

        const val RYCHLOST_MIN = 0.5f
        const val RYCHLOST_MAX = 3.0f

        const val RYCHLOST_MIN_USEK_S = 0.2f

        const val KOHO_VYCHOZI = "human"

        const val KOHO_VYCHOZI_H3 = "person"

        const val H3_MAX_S = 15f

        const val H3_POSTAVA_MAX_S = 20f
        const val SWAP_LORA = "h3_character_swap_pro4500_1000.safetensors"

        const val PREDLOHA_MIN_S = 5f
        const val PREDLOHA_MAX_S = 15f
    }

    val postavaMax: Float
        get() = if (motorPostavy == PostavaMotor.H3) H3_POSTAVA_MAX_S else Float.MAX_VALUE

    private val celkem: Float get() = if (videoSekund > 0f) videoSekund else 5f

    val postavaZacatek: Float get() = postavaOd.coerceIn(0f, maxOf(0f, celkem - 2f))

    val postavaKonec: Float
        get() {
            val strop = minOf(celkem, postavaZacatek + postavaMax)
            val k = if (postavaDo <= 0f) strop else postavaDo.coerceIn(postavaZacatek, strop)
            return maxOf(k, minOf(celkem, postavaZacatek + 2f))
        }

    val postavaDelka: Float get() = postavaKonec - postavaZacatek

    val postavaOrez: Boolean
        get() = videoSekund > 0f && (postavaZacatek > 0.05f || postavaKonec < videoSekund - 0.05f)

    val predlohaMax: Float
        get() = if (videoSekund > 0f) videoSekund.coerceIn(PREDLOHA_MIN_S, PREDLOHA_MAX_S) else PREDLOHA_MAX_S

    val predlohaDelka: Float get() = predlohaSekundy.coerceIn(PREDLOHA_MIN_S, predlohaMax)

    fun bezVidea(): UpravaScene = copy(
        video = null, videoSekund = 0f, videoSirka = 0, videoVyska = 0, videoSnimku = 0, videoMaZvuk = true,
        postavaOd = 0f, postavaDo = 0f, rychlostCast = false, rychlostOd = 0f, rychlostDo = 0f,
    )

    fun sUsekyZ(puvodni: UpravaScene): UpravaScene = copy(
        postavaOd = puvodni.postavaOd, postavaDo = puvodni.postavaDo,
        rychlostCast = puvodni.rychlostCast, rychlostOd = puvodni.rychlostOd, rychlostDo = puvodni.rychlostDo,
    )

    val rychlostPlatna: Float
        get() = Math.round(rychlost.coerceIn(RYCHLOST_MIN, RYCHLOST_MAX) * 10f) / 10f

    val rychlostJenCast: Boolean get() = rychlostCast && videoSekund > 0f

    val rychlostZacatek: Float
        get() = if (rychlostJenCast) rychlostOd.coerceIn(0f, videoSekund) else 0f
    val rychlostKonec: Float
        get() = when {
            !rychlostJenCast -> maxOf(videoSekund, 0f)
            rychlostDo <= 0f -> videoSekund
            else -> rychlostDo.coerceIn(0f, videoSekund)
        }

    val rychlostVysledekS: Float?
        get() {
            if (videoSekund <= 0f) return null
            val usek = (rychlostKonec - rychlostZacatek).coerceAtLeast(0f)
            return videoSekund - usek + usek / rychlostPlatna
        }

    val rychlostPopis: String get() = t("Rychlost pohybu") + " " + "%.1f×".format(rychlostPlatna)

    fun doSwapAio(): AioScene {
        val koho = kohoVymenit.trim().ifEmpty { KOHO_VYCHOZI_H3 }
        val zadani = buildString {
            append("Replace only the $koho in <Video 1> with the character in <Picture 1>. ")
            append("Keep the motion, pose and timing from <Video 1>. ")
            append("Preserve the source video's camera, background, lighting and other people.")
            popis.trim().takeIf { it.isNotEmpty() }?.let { append(" ").append(it) }
        }
        return AioScene(
            mode = AioMode.REFERENCE,
            prompt = zadani,
            seconds = (if (videoSekund > 0f) postavaDelka else 5f).coerceIn(2f, H3_POSTAVA_MAX_S),
            refs = listOf(AioSlot(key = 1, image = postava)),
            refVideo = video,

            refVideoAudio = videoMaZvuk,
            zvukZeZdroje = videoMaZvuk,

            refVideoOd = if (postavaOrez) postavaZacatek else 0f,
            refVideoSekund = if (postavaOrez) postavaDelka else 0f,
            kotva = false,
        )
    }

    fun doAio(): AioScene = AioScene(
        mode = AioMode.MASK,
        prompt = popis,
        seconds = sekundy,
        refs = refs,
        sourceVideo = video,
        maskTarget = maskTarget,
        maskObjects = maskObjects,
    )
}

@Immutable
data class VylepseniScene(
    val video: File? = null,
    val rezim: VylepseniRezim = VylepseniRezim.ZVETSIT,
    val upscaler: Upscaler = Upscaler.SEEDVR2,
    val upscaleResolution: Int = 1080,
    val upscaleMultiplier: Int = 2,

    val nasobek: Int = 2,

    val zpomalit: Boolean = false,

    val sirka: Int = 0,
    val vyska: Int = 0,
    val snimku: Int = 0,

    val sekund: Float = 0f,
    val maZvuk: Boolean = true,
) {

    fun bezVidea(): VylepseniScene = copy(video = null, sirka = 0, vyska = 0, snimku = 0, sekund = 0f, maZvuk = true)

    fun pametGb(nasobek: Int): Double {
        if (sirka <= 0 || vyska <= 0 || snimku <= 0) return 0.0
        val bod = sirka.toDouble() * vyska * 3 * 4
        val vystup = (snimku - 1).toDouble() * nasobek + 1
        return bod * (snimku + vystup) / (1L shl 30)
    }

    val nasobkyKtereSeVejdou: List<Int>
        get() = if (snimku <= 0) listOf(2) else NASOBKY.filter { pametGb(it) <= PAMET_GB }

    data class Vysledek(val sekund: Float, val fps: Float, val zvuk: Boolean)

    fun vysledekZplynuleni(): Vysledek? {
        if (sekund <= 0f) return null
        val n = nasobek.coerceAtLeast(1)

        val fps = if (snimku > 1) snimku / sekund else 0f
        val pomer = if (snimku > 1) ((snimku - 1).toFloat() * n + 1f) / snimku else n.toFloat()
        return if (zpomalit) Vysledek(sekund * pomer, fps, zvuk = false)
        else Vysledek(sekund * pomer / n, fps * n, zvuk = maZvuk)
    }

    fun doAio(): AioScene = AioScene(
        mode = AioMode.UPSCALE,
        sourceVideo = video,
        upscaler = upscaler,
        upscaleResolution = upscaleResolution,
        upscaleMultiplier = upscaleMultiplier,
    )

    companion object {
        val NASOBKY = listOf(2, 3, 4)

        const val PAMET_GB = 24.0
    }
}

fun upravaProblem(s: UpravaScene): String? = when {
    s.video == null -> t("Vyber video, které se má upravit.")
    else -> when (s.rezim) {
        UpravaRezim.PREMALOVAT -> aioProblem(s.doAio())
        UpravaRezim.POSTAVA -> when {
            s.postava == null -> t("Vyber fotku nové postavy.")
            else -> null
        }
        UpravaRezim.PREDLOHA -> when {
            s.videoSekund in 0.01f..(UpravaScene.PREDLOHA_MIN_S - 0.05f) -> t("Video je kratší než 5 s.")
            s.popis.isBlank() -> t("Napiš, co má ve videu být.")
            else -> null
        }
        UpravaRezim.ZADANI ->
            if (s.popis.isBlank()) t("Napiš, co se má ve videu změnit.") else null
        UpravaRezim.HLAS -> when {
            !s.videoMaZvuk -> t("Video nemá zvuk.")
            s.hlasVzorek == null -> t("Vyber hlas z knihovny.")
            else -> null
        }
        UpravaRezim.RYCHLOST -> when {
            s.rychlostJenCast && s.rychlostKonec - s.rychlostZacatek < UpravaScene.RYCHLOST_MIN_USEK_S ->
                t("Začátek úseku musí být před jeho koncem.")

            VylepseniScene(sirka = s.videoSirka, vyska = s.videoVyska, snimku = s.videoSnimku)
                .pametGb(cz.promptlab.h3video.comfy.RychlostBuilder.NASOBEK) > VylepseniScene.PAMET_GB ->
                t("Video je na změnu rychlosti moc dlouhé nebo velké. Zkrať ho nebo zmenši.")
            else -> null
        }
    }
}

fun vylepseniProblem(s: VylepseniScene): String? = when {
    s.video == null -> t("Vyber video, které se má vylepšit.")
    s.rezim == VylepseniRezim.ZPLYNULIT && s.nasobkyKtereSeVejdou.isEmpty() ->
        t("Video je na zplynulení moc dlouhé nebo velké. Zkrať ho nebo zmenši.")
    s.rezim == VylepseniRezim.ZPLYNULIT && s.nasobek !in s.nasobkyKtereSeVejdou ->
        t("Tenhle násobek se do paměti nevejde. Vyber menší.")
    s.rezim == VylepseniRezim.OBNOVIT && s.sekund > cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.MAX_SEKUND + 0.05f ->
        t("Obnovit detaily zvládne video do %d s. Zkrať ho.").format(cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.MAX_SEKUND)
    else -> null
}
