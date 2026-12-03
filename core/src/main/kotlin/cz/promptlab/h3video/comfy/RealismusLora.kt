package cz.promptlab.h3video.comfy

object RealismusLora {
    const val SOUBOR = "h3-realism-people-t2v-i2v-r2v.safetensors"
    const val TRIDA = "MiniMaxH3TurboLoRA"

    const val TRIGGER = cz.promptlab.h3video.data.H3LoraTriggery.REALISMUS

    private val UZ_MA = Regex("""(?i)(?<![A-Za-z0-9])${TRIGGER}(?![A-Za-z0-9])""")

    fun sTriggerem(text: String): String =
        if (UZ_MA.containsMatchIn(text)) text else "$TRIGGER,\n$text"

    fun pocet(text: String): Int = UZ_MA.findAll(text).count()
}
