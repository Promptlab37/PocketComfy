package cz.promptlab.h3video.asistent

import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.data.Diktat
import cz.promptlab.h3video.data.HlasovyModel
import cz.promptlab.h3video.data.InpaintModel
import cz.promptlab.h3video.data.Mode

class DiktatSkladani(zaklad: String) {
    var zaklad: String = zaklad
        private set

    fun prubezne(castecny: String): String = Diktat.spoj(zaklad, castecny)

    fun potvrd(hotovy: String): String {
        if (hotovy.isBlank()) return zaklad

        zaklad = Diktat.pravidla(Diktat.spoj(zaklad, hotovy))
        return zaklad
    }

    companion object {

        fun napoved(
            nazvyKaret: List<String>, jmenaPostav: List<String>, hlasy: List<String> = emptyList(),
            modely: List<String> = emptyList(), max: Int = 100,
        ): ArrayList<String> {
            val vse = LinkedHashMap<String, String>()

            (jmenaPostav + hlasy.map { it.replace('_', ' ') } + nazvyKaret + modely + STALA).forEach { s ->
                s.trim().replace(MEZERY, " ").takeIf { it.length in 2..40 }?.let { vse.putIfAbsent(it.lowercase(), it) }
            }
            return ArrayList(vse.values.take(max))
        }

        fun nazvyKaret(): List<String> =
            Mode.entries.filter { it != Mode.PROJEKT }.flatMap { listOf(it.title, it.titleCesky) }.distinct()

        fun nazvyModelu(): List<String> =
            (T2iModel.entries.map { it.stitek } + HlasovyModel.entries.map { it.nazev } + InpaintModel.entries.map { it.title }).distinct()

        private val MEZERY = Regex("\\s+")

        private val STALA = listOf("PocketComfy", "storyboard", "LoRA", "Claude", "MiniMax", "Qwen", "FLUX", "Higgs", "ComfyUI")
    }
}
