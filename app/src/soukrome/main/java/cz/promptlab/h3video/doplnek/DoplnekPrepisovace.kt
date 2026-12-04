package cz.promptlab.h3video.doplnek

import cz.promptlab.h3video.data.DoplnkovyPrepisovac

object DoplnekPrepisovace : DoplnkovyPrepisovac.Zdroj {

    const val SOUBOR_MODELU = "SbWriter-v6-Q6_K.gguf"
    const val SOUBOR_MODELU_V5 = "SbWriter-v5-Q6_K.gguf"
    const val SOUBOR_MODELU_V3 = "SbWriter-v3-Q6_K.gguf"
    const val SOUBOR_MODELU_V2 = "SbWriter-v2-Q6_K.gguf"
    const val RESOURCE = "system_sbwriter_v2.txt"

    val systemPrompt: String by lazy {
        val s = DoplnekPrepisovace::class.java.getResourceAsStream(RESOURCE)
            ?: error("chybí resource $RESOURCE")
        s.use { it.readBytes().toString(Charsets.UTF_8) }.replace("\r\n", "\n")
    }

    override fun volba() = DoplnkovyPrepisovac.Volba(listOf(SOUBOR_MODELU), systemPrompt)
}
