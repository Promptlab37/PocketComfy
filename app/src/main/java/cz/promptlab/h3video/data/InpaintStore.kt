package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class InpaintStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "inpaint").also { it.mkdirs() }

    fun sourceFile(): File = File(dir(), "fotka.png")

    fun maskFile(): File = File(dir(), "maska.png")

    fun load(): InpaintScene {
        val source = sourceFile().takeIf { it.exists() && it.length() > 0 }
        val mask = if (source != null) {
            maskFile().takeIf { it.exists() && it.length() > 0 }
        } else null

        if (!sp.getBoolean("inpaintMig298", false)) {
            val stare = sp.getString("inpaintScene", "") ?: ""
            val opravene = runCatching {
                org.json.JSONObject(stare).put("model", InpaintModel.FILL.name).toString()
            }.getOrDefault(stare)

            sp.edit().putBoolean("inpaintMig298", true)
                .putString("inpaintScene", opravene).apply()
        }
        val raw = sp.getString("inpaintScene", "") ?: ""
        val ulozene = runCatching { org.json.JSONObject(raw) }.getOrNull()
        return InpaintScene(
            source = source,
            mask = mask,
            prompt = ulozene?.optString("prompt").orEmpty(),
            model = runCatching { InpaintModel.valueOf(ulozene?.optString("model").orEmpty()) }
                .getOrDefault(InpaintModel.FILL),
            lora = ulozene?.optString("lora").orEmpty(),
            loraSila = (ulozene?.optDouble("loraSila", 0.9) ?: 0.9).toFloat(),
            sila = (ulozene?.optDouble("sila", 1.0) ?: 1.0).toFloat(),
            rezim = runCatching { InpaintRezim.valueOf(ulozene?.optString("rezim").orEmpty()) }
                .getOrDefault(InpaintRezim.MASKA),
            smery = ulozene?.optJSONArray("smery")?.let { pole ->
                (0 until pole.length()).mapNotNull { i ->
                    runCatching { Smer.valueOf(pole.getString(i)) }.getOrNull()
                }.toSet()
            } ?: setOf(Smer.DOLU),
            procenta = nactiProcenta(ulozene),
        ).let { s -> rozmerObrazku(source).let { (w, h) -> s.copy(sirka = w, vyska = h) } }
    }

    private fun nactiProcenta(ulozene: org.json.JSONObject?): Map<Smer, Int> {
        val stary = ulozene?.optInt("procent", InpaintScene.PROCENT_VYCHOZI) ?: InpaintScene.PROCENT_VYCHOZI
        val mapa = ulozene?.optJSONObject("procenta")
        return Smer.entries.associateWith { smer ->
            (mapa?.optInt(smer.name, stary) ?: stary)
                .coerceIn(InpaintScene.PROCENT_MIN, cz.promptlab.h3video.comfy.InpaintBuilder.ROZSIRENI_MAX)
        }
    }

    fun save(s: InpaintScene) {
        sp.edit().putString(
            "inpaintScene",
            org.json.JSONObject()
                .put("prompt", s.prompt)
                .put("model", s.model.name)
                .put("lora", s.lora)
                .put("loraSila", s.loraSila.toDouble())
                .put("sila", s.sila.toDouble())
                .put("rezim", s.rezim.name)
                .put("smery", org.json.JSONArray(s.smery.map { it.name }))
                .put("procenta", org.json.JSONObject().also { j ->
                    Smer.entries.forEach { j.put(it.name, s.procento(it)) }
                })
                .toString()
        ).apply()
    }
}
