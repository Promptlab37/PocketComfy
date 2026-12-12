package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import org.json.JSONObject

enum class MusicMotor(
    private val titleCs: String,
    private val detailCs: String,

    val minSeconds: Int,
    val maxSeconds: Int,

    val delkaJeStrop: Boolean,

    val umiPredelat: Boolean,

    val plany: List<MusicPlan>,
) {

    YUE2(
        titleCs = "YuE2 3B",
        detailCs = "Muzikálnější — nejdřív si napíše noty. Zpívá anglicky a čínsky, běh je delší",
        minSeconds = 30,
        maxSeconds = 360,
        delkaJeStrop = true,
        umiPredelat = true,
        plany = listOf(MusicPlan.NONE, MusicPlan.MELODY, MusicPlan.FULL),
    ),

    ACE_FLASH(
        titleCs = "ACE Music v1 Flash",
        detailCs = "Zpívá česky i v dalších jazycích (celkem 30), celá píseň až 10 minut",
        minSeconds = 30,
        maxSeconds = 600,
        delkaJeStrop = false,
        umiPredelat = false,
        plany = listOf(MusicPlan.NONE, MusicPlan.FULL),
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)
}

enum class MusicPlan(

    val mode: String,
    private val titleCs: String,
    private val detailCs: String,
) {
    NONE(
        mode = "full",
        titleCs = "Bez plánu",
        detailCs = "Rovnou zpívá — nejrychlejší, ale melodie bývá rozvolněná",
    ),
    MELODY(
        mode = "melody",
        titleCs = "Melodie",
        detailCs = "Nejdřív si napíše melodii, pak podle ní zpívá",
    ),
    FULL(
        mode = "full",
        titleCs = "Melodie a akordy",
        detailCs = "Napíše si melodii i doprovod — nejmuzikálnější, ale nejdelší běh",
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)

    val piseNoty: Boolean get() = this != NONE
}

enum class MusicRezim(
    private val titleCs: String,
    private val detailCs: String,
) {
    NOVA(
        titleCs = "Nová skladba",
        detailCs = "Model si napíše noty i zpěv sám podle stylu a textu",
    ),
    PREDELAT(
        titleCs = "Předělat nahrávku",
        detailCs = "Přepíše melodii z tvé nahrávky do not a zahraje ji v jiném stylu",
    );

    val title: String get() = t(titleCs)
    val detail: String get() = t(detailCs)
}

@Immutable
data class MusicScene(

    val motor: MusicMotor = MusicMotor.YUE2,

    val styl: String = "",

    val text: String = "",

    val maxSeconds: Int = 240,

    val aceSeconds: Int = 180,

    val plan: MusicPlan = MusicPlan.FULL,

    val rezim: MusicRezim = MusicRezim.NOVA,

    val predloha: java.io.File? = null,

    val predlohaAkordy: Boolean = false,
) {

    val delka: Int get() = when (motor) {
        MusicMotor.YUE2 -> maxSeconds
        MusicMotor.ACE_FLASH -> aceSeconds
    }.coerceIn(motor.minSeconds, motor.maxSeconds)

    fun sDelkou(sekundy: Int): MusicScene {
        val s = sekundy.coerceIn(motor.minSeconds, motor.maxSeconds)
        return when (motor) {
            MusicMotor.YUE2 -> copy(maxSeconds = s)
            MusicMotor.ACE_FLASH -> copy(aceSeconds = s)
        }
    }

    val predelava: Boolean get() = rezim == MusicRezim.PREDELAT && motor.umiPredelat

    val ucinnyPlan: MusicPlan get() = if (plan in motor.plany) plan else MusicPlan.FULL

    val kroky: Int get() = when (motor) {
        MusicMotor.YUE2 -> 32
        MusicMotor.ACE_FLASH -> 15
    }

    val predlohaMode: String get() = if (predlohaAkordy) "full" else "melody"

    companion object {

        const val YUE2_MIN_SECONDS = 30
        const val YUE2_MAX_SECONDS = 360

        const val ACE_VYCHOZI_SECONDS = 180

        const val ACE_MAX_ZNAKU = 4096
    }
}

fun musicProblem(s: MusicScene): String? = when {
    s.styl.isBlank() -> t("Popiš styl skladby — žánr, nástroje, náladu.")
    s.predelava && s.predloha?.exists() != true ->
        t("Vyber nahrávku, ze které se má vzít melodie.")
    s.motor == MusicMotor.ACE_FLASH && s.styl.length + s.text.length > MusicScene.ACE_MAX_ZNAKU ->
        t("Styl a text písně mají dohromady víc než 4096 znaků — tolik ACE Music nepřijme. Zkrať je.")
    else -> null
}

fun musicHints(s: MusicScene): List<String> {
    val out = mutableListOf<String>()
    if (s.text.isBlank()) {
        out += if (s.motor == MusicMotor.ACE_FLASH)
            t("Bez textu písně vyjde instrumentálka. Text piš po slokách v jazyce písně, styl anglicky — a když se nezpívá anglicky, napiš do stylu, v jakém jazyce.")
        else t("Bez textu písně vyjde instrumentálka. Text piš po slokách, ") + t("anglicky.")
    } else if (s.motor == MusicMotor.ACE_FLASH) {
        out += t("Když se nezpívá anglicky, napiš do stylu, v jakém jazyce — ACE Music podle toho zpívá.")    }
    if (s.predelava) {
        if (s.text.isNotBlank()) {
        }
        return out
    }
    return out
}
