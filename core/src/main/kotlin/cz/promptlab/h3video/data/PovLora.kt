package cz.promptlab.h3video.data

import java.util.Locale

object PovLora {

    const val VYCHOZI_SILA = 0.7f

    enum class Druh(val spoustec: String, val kdo: String) {
        ZENA("fpov, first-person perspective pov video", "I am a woman"),
        MUZ("mpov, first-person perspective pov video", "I am a man"),
    }

    fun druh(soubor: String): Druh? {
        val jmeno = soubor.substringAfterLast('/').substringAfterLast('\\').lowercase(Locale.ROOT)
        return when {
            jmeno.startsWith("mmh3-fpov") -> Druh.ZENA
            jmeno.startsWith("mmh3-mpov") -> Druh.MUZ
            else -> null
        }
    }

    fun zapnuta(lory: List<LoraEntry>): Druh? =
        lory.firstOrNull { it.enabled && it.strength != 0f && druh(it.name) != null }?.let { druh(it.name) }

    fun pokyn(d: Druh): String =
        "FIRST-PERSON POV VIDEO. The camera is my own eyes (${d.kdo}). Write every sentence about me in the " +
            "first person with \"I\" and \"my\", never \"she\", \"he\", \"her\", \"his\" or \"the narrator\". " +
            "Never show my face or whole body. One continuous shot, no cuts. Style example: \"[Shot 1] Cinematic, " +
            "first-person POV shot from a high angle. I am sitting on the edge of a roof, my legs hang down and my " +
            "hands rest on the concrete. I look down, then I slowly stand up. High angle, only my hands and legs are visible.\""

    fun proPrepisovac(zadani: String, lory: List<LoraEntry>): String {
        val d = zapnuta(lory) ?: return zadani
        return "${pokyn(d)}\n\n${zadani.trim()}"
    }

    fun sSpoustecem(prompt: String, lory: List<LoraEntry>): String {
        val d = zapnuta(lory) ?: return prompt
        var text = prompt.trim()
        if (text.contains(d.spoustec, ignoreCase = true)) return text
        val castecny = "first-person perspective pov video"
        if (text.lowercase(Locale.ROOT).startsWith(castecny)) text = text.substring(castecny.length).trimStart(',', ' ')

        val pole = "integrated_multimodal_description:"
        val i = text.indexOf(pole)
        if (i >= 0) {
            val za = i + pole.length
            return text.substring(0, za) + " " + d.spoustec + ", " + text.substring(za).trimStart()
        }
        return if (text.isEmpty()) d.spoustec else "${d.spoustec}, $text"
    }
}
