package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.UpravaScene
import cz.promptlab.h3video.util.ZdrojeRegistr
import org.json.JSONArray
import org.json.JSONObject

object RychlostBuilder {

    const val CLASS = "PocketRychlost_v1"
    const val N_RYCHLOST = "921"

    const val NASOBEK = 2
    const val PREFIX = "PocketRychlost"

    const val CHYBI_BALIK =
        "Na serveru chybí balík ComfyUI-PocketPostprodukce s uzlem Rychlost pohybu – nainstaluj ho v ComfyUI a restartuj server."

    private var cached: String? = null

    private fun template(): String = cached ?: ZdrojeRegistr.text("workflow_interpolace").also { cached = it }

    fun build(scene: UpravaScene, video: String): JSONObject = build(template(), scene, video)

    fun build(template: String, scene: UpravaScene, video: String): JSONObject {
        val wf = JSONObject(template)
        wf.getJSONObject(InterpolaceBuilder.N_VIDEO).getJSONObject("inputs").put("file", video)
        wf.getJSONObject(InterpolaceBuilder.N_INTERPOLACE).getJSONObject("inputs").put("multiplier", NASOBEK)

        wf.remove(InterpolaceBuilder.N_FPS)
        wf.remove(InterpolaceBuilder.N_VIDEO_VYSTUP)
        wf.remove(InterpolaceBuilder.N_ULOZ)
        wf.put(N_RYCHLOST, JSONObject()
            .put("class_type", CLASS)
            .put("_meta", JSONObject().put("title", "Rychlost pohybu"))
            .put("inputs", JSONObject()
                .put("snimky", JSONArray().put(InterpolaceBuilder.N_INTERPOLACE).put(0))
                .put("video", video)
                .put("nasobek", NASOBEK)
                .put("rychlost", scene.rychlostPlatna.toString().toDouble())

                .put("od", if (scene.rychlostJenCast) scene.rychlostZacatek.toString().toDouble() else 0.0)
                .put("do", if (scene.rychlostJenCast) scene.rychlostKonec.toString().toDouble() else 0.0)
                .put("nabeh", scene.rychlostNabeh.coerceIn(0f, 5f).toString().toDouble())
                .put("filename_prefix", PREFIX)))
        return wf
    }
}
