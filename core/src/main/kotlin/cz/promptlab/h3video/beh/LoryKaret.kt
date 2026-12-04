package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.data.EditLoraFile
import cz.promptlab.h3video.data.EditMotor
import cz.promptlab.h3video.data.H3ImageLoras
import cz.promptlab.h3video.data.H3LoraTriggery
import cz.promptlab.h3video.data.ImageLoras
import cz.promptlab.h3video.data.LoraCompatibility
import cz.promptlab.h3video.data.LoraOdAutora
import cz.promptlab.h3video.data.LoraTrigger
import org.json.JSONObject

object LoryKaret {

    val DRUHY = listOf("uprava", "obrazek", "h3image")

    data class Lora(val soubor: String, val shoda: LoraCompatibility, val spoustec: String?, val popis: String?)

    fun shoda(druh: String, model: String?, f: EditLoraFile): LoraCompatibility? = when (druh) {
        "uprava" -> EditMotor.entries.firstOrNull { it.name == model }?.let { f.compatibility(it) }
        "obrazek" -> ImageLoras.compatibility(T2iModel.zId(model.orEmpty()), f)
        "h3image" -> H3ImageLoras.compatibility(f)
        else -> null
    }

    fun spoustec(jmeno: String, metadata: JSONObject?): String? =
        LoraTrigger.zMetadat(metadata) ?: H3LoraTriggery.pro(jmeno)

    fun nabidka(druh: String, model: String?, jmena: List<String>, metadata: (String) -> JSONObject?): List<Lora> {
        val vse = jmena.map { j ->
            val m = runCatching { metadata(j) }.getOrNull()
            val f = EditLoraFile(j, m)
            Lora(j, shoda(druh, model, f) ?: LoraCompatibility.UNKNOWN, spoustec(j, m), LoraOdAutora.popis(m))
        }
        return vse.filter { it.shoda == LoraCompatibility.MATCH } + vse.filter { it.shoda == LoraCompatibility.UNKNOWN }
    }

    fun spousteceListu(z: ZadaniBehu, metadata: (String) -> JSONObject?): List<String> {
        val jmena = when {
            z.h3ImageScene?.storyboard == true -> H3ImageLoras.aktivni(z.h3ImageScene.loras).map { it.name }
            z.sbListRun -> ImageLoras.selected(z.params).filter { it.name.isNotBlank() && it.strength > 0f }.map { it.name }
            else -> return emptyList()
        }
        return jmena.mapNotNull { j -> spoustec(j, runCatching { metadata(j) }.getOrNull()) }.distinct()
    }
}
