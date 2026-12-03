package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object HlasBuilder {

    const val CLASS = "SeedVCRun"
    const val BALIK = "ComfyUI_Seed-VC"
    const val ZVUK_Z_VIDEA = "PocketZvukZVidea_v1"
    const val ZVUK_DO_VIDEA = "PocketZvukDoVidea_v1"
    const val N_ZVUK = "1"
    const val N_UKAZKA = "3"
    const val N_PREVOD = "4"
    const val N_ULOZ = "5"
    const val KROKY = 30

    fun build(video: String, ukazka: String): JSONObject {
        val wf = JSONObject()
        fun uzel(id: String, cls: String, titulek: String, vstupy: JSONObject) =
            wf.put(id, JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", vstupy))
        fun odkaz(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
        uzel(N_ZVUK, ZVUK_Z_VIDEA, "Zvuk z videa", JSONObject().put("video", video))
        uzel(N_UKAZKA, "LoadAudio", "Ukázka hlasu", JSONObject().put("audio", ukazka))
        uzel(N_PREVOD, CLASS, "Změna hlasu", JSONObject()
            .put("source_audio", odkaz(N_ZVUK)).put("ref_audio", odkaz(N_UKAZKA))
            .put("steps", KROKY).put("speed", 1.0).put("inference_cfg_rate", 0.7)
            .put("f0_condition", false).put("auto_f0_adjust", true).put("pitch_shift", 0)
            .put("unload_model", true))
        uzel(N_ULOZ, ZVUK_DO_VIDEA, "Video s novým hlasem", JSONObject()
            .put("video", video).put("zvuk", odkaz(N_PREVOD)).put("filename_prefix", "PocketHlas"))
        return wf
    }

    fun stageForClass(cls: String?): Stage = when (cls) {
        ZVUK_Z_VIDEA, "LoadAudio" -> Stage.REFERENCES
        CLASS -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun rangeForClass(cls: String?): Pair<Float, Float> = when (stageForClass(cls)) {
        Stage.REFERENCES -> 0.00f to 0.15f
        Stage.SAMPLING -> 0.15f to 0.85f
        else -> 0.85f to 1.00f
    }

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
