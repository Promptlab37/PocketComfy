package cz.promptlab.h3video.data

import cz.promptlab.h3video.comfy.H3RefWriteBuilder

object DoplnkovyPrepisovac {

    data class Volba(val souboryModelu: List<String>, val systemPrompt: String) {
        constructor(souborModelu: String, systemPrompt: String) : this(listOf(souborModelu), systemPrompt)
    }

    fun interface Zdroj {
        fun volba(): Volba
    }

    const val TRIDA_ZDROJE = "cz.promptlab.h3video.doplnek.DoplnekPrepisovace"

    @Volatile var zapnuto: Boolean = false

    val volba: Volba? by lazy { nacti() }

    fun nacti(trida: String = TRIDA_ZDROJE): Volba? = runCatching {
        val c = Class.forName(trida)
        (c.getField("INSTANCE").get(null) as Zdroj).volba()
    }.getOrNull()

    fun aktivni(): Volba? = if (zapnuto) volba else null

    fun polozka(nabidka: List<String>, volba: Volba): String? =
        volba.souboryModelu.firstNotNullOfOrNull { soubor -> nabidka.firstOrNull { it.startsWith("on disk: $soubor [") } }

    data class Pisatel(val writer: String?, val systemPrompt: String?)

    fun pisatel(nabidka: List<String>, volba: Volba?): Pisatel {
        val model = volba?.let { polozka(nabidka, it) }
        return if (volba != null && model != null) Pisatel(model, volba.systemPrompt)
        else Pisatel(H3RefWriteBuilder.vyberOdblokovany(nabidka, H3RefWriteBuilder.WRITER_ODVAZANY), null)
    }
}
