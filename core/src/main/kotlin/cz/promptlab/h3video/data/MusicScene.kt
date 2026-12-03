package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import org.json.JSONObject

enum class MusicMotor(
    private val titleCs: String,
    private val detailCs: String,
) {

    YUE2(
        titleCs = "YuE2 3B",
        detailCs = "Muzikálnější — nejdřív si napíše noty. Zpívá anglicky a čínsky, běh je delší",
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

    val plan: MusicPlan = MusicPlan.FULL,

    val rezim: MusicRezim = MusicRezim.NOVA,

    val predloha: java.io.File? = null,

    val predlohaAkordy: Boolean = false,
) {

    val delka: Int get() = maxSeconds.coerceAtMost(YUE2_MAX_SECONDS)

    val predelava: Boolean get() = rezim == MusicRezim.PREDELAT

    val predlohaMode: String get() = if (predlohaAkordy) "full" else "melody"

    companion object {

        const val YUE2_MIN_SECONDS = 30
        const val YUE2_MAX_SECONDS = 360
    }
}

fun musicProblem(s: MusicScene): String? = when {
    s.styl.isBlank() -> t("Popiš styl skladby — žánr, nástroje, náladu.")
    s.predelava && s.predloha?.exists() != true ->
        t("Vyber nahrávku, ze které se má vzít melodie.")
    else -> null
}

fun musicHints(s: MusicScene): List<String> {
    val out = mutableListOf<String>()
    if (s.text.isBlank()) {
        out += t("Bez textu písně vyjde instrumentálka. Text piš po slokách, ") + t("anglicky.")
    }
    if (s.predelava) {
        if (s.text.isNotBlank()) {
        }
        return out
    }
    return out
}
