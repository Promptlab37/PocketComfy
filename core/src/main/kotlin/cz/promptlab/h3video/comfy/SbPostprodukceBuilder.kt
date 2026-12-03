package cz.promptlab.h3video.comfy

import org.json.JSONObject

object SbPostprodukceBuilder {

    const val AKCE_CLASS = "PocketAkcniStrih_v1"
    const val TITULKY_CLASS = "PocketTitulky_v1"

    const val RUCHY_CLASS = "PocketRuchy_v1"
    const val BALIK = "ComfyUI-PocketPostprodukce"

    const val DRUH_AKCE = "akce"
    const val DRUH_TITULKY = "titulky"
    const val DRUH_RUCHY = "ruchy"

    val STYLY = listOf("filmove", "karaoke", "komiksova_bublina", "pruh_pribehu", "slovo_po_slove", "vyrazne_slovo", "akcni_3d", "inter_blue")
    const val STYL_VYCHOZI = "filmove"

    const val N_UZEL = "1"

    fun odhadS(druh: String, sekundyFilmu: Double): Double =
        (when (druh) { DRUH_TITULKY -> 6.0; DRUH_RUCHY -> 8.0; else -> 0.6 }) * sekundyFilmu.coerceAtLeast(1.0) + 5.0

    const val AKCE_NARAZ = "naraz"
    const val AKCE_SWIPE_VLEVO = "swipe_vlevo"
    const val AKCE_SWIPE_VPRAVO = "swipe_vpravo"
    const val AKCE_JEMNY = "jemny"
    val AKCE_STYLY = listOf(AKCE_NARAZ, AKCE_SWIPE_VLEVO, AKCE_SWIPE_VPRAVO, AKCE_JEMNY)

    fun buildAkce(video: String, plan: String, styl: String = AKCE_NARAZ): JSONObject {
        val inputs = JSONObject().put("video", video).put("plan_repliky", plan)
        when (styl) {
            AKCE_SWIPE_VLEVO -> inputs.put("styl", "swipe").put("smer", "vlevo")
            AKCE_SWIPE_VPRAVO -> inputs.put("styl", "swipe").put("smer", "vpravo")
            AKCE_JEMNY -> inputs.put("styl", "jemny")
        }
        return JSONObject().put(N_UZEL, JSONObject()
            .put("class_type", AKCE_CLASS)
            .put("inputs", inputs)
            .put("_meta", JSONObject().put("title", "Akční střih")))
    }

    fun buildTitulky(video: String, styl: String, plan: String, zvukKoren: String): JSONObject {
        require(styl in STYLY) { "neznámý styl $styl" }
        return JSONObject().put(N_UZEL, JSONObject()
            .put("class_type", TITULKY_CLASS)
            .put("inputs", JSONObject().put("video", video).put("styl", styl).put("plan_repliky", plan)
                .put("zvuk_koren", zvukKoren))
            .put("_meta", JSONObject().put("title", "Titulky")))
    }

    fun buildRuchy(video: String, seed: Long, kontext: String = ""): JSONObject = JSONObject().put(N_UZEL, JSONObject()
        .put("class_type", RUCHY_CLASS)
        .put("inputs", JSONObject().put("video", video).put("seed", seed and 0x7FFFFFFFL).put("kontext", kontext))
        .put("_meta", JSONObject().put("title", "Ruchy")))

    private val ZVUK_SCENY = Regex("""overall_soundscape:\s*(.+?)(?=\n\s*\n|non_diegetic_music:|$)""", RegexOption.DOT_MATCHES_ALL)

    fun kontextRuchu(prompt: String): String =
        ZVUK_SCENY.findAll(prompt).map { it.groupValues[1].trim() }.filter { it.isNotBlank() }.distinct().joinToString("\n").take(3000)

    fun stageForClass(cls: String?): Stage = when (cls) {
        AKCE_CLASS, TITULKY_CLASS, RUCHY_CLASS -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun faze(druh: String, podil: Double): String = if (druh == DRUH_RUCHY) "Přidávám ruchy" else if (druh == DRUH_TITULKY) when {
        podil < 0.03 -> "Časuji slova"
        podil < 0.93 -> "Kreslím titulky"
        else -> "Vypaluji do videa"
    } else when {
        podil < 0.15 -> "Hledám střihy a tváře"
        podil < 0.90 -> "Stříhám"
        else -> "Kontroluji"
    }
}
