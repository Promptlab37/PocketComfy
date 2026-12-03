package cz.promptlab.h3video.data

import java.util.Locale

object PrekladZadaniH3 {

    const val VRAM_LIMIT_GB = 12

    fun vramLimit(volneBajty: Long?): Int =
        if (volneBajty != null && volneBajty >= 20L * 1024 * 1024 * 1024) -1 else VRAM_LIMIT_GB

    const val MAX_TOKENU = 700

    const val SYSTEM = "You turn a casual Czech video request into a precise English brief for a video prompt writer.\n" +
        "The Czech may be colloquial, misspelled or written without diacritics (e.g. 'zablaceny' = muddy, " +
        "'nuzkama' = with a bicycle kick, 'pistaciovy' = pistachio green, 'starej deda' = old grandpa).\n" +
        "Rules:\n" +
        "- Translate faithfully. Keep every concrete detail: colours, brands and models, objects, places, " +
        "actions in their exact order, emotions, camera wishes, visual effects and what they mean literally.\n" +
        "- Spoken or sung lines stay EXACTLY in the original Czech, in double quotes, marked as speech or singing.\n" +
        "- Do not add anything the user did not ask for. Do not add music unless asked.\n" +
        "- The person in the reference picture is <Subject 1>; refer to the main person as <Subject 1>.\n" +
        "Output format:\n" +
        "BRIEF: <one faithful English paragraph>\n" +
        "MUST INCLUDE:\n- <each concrete requirement as a short line, in order>\n"

    private const val S_REFERENCI =
        "- The person in the reference picture is <Subject 1>; refer to the main person as <Subject 1>.\n"
    private const val BEZ_REFERENCE =
        "- There is no reference picture: never write <Subject 1> or any other <...> tag; describe the main " +
        "person in plain words (the man, the woman).\n"

    fun system(sReferenci: Boolean): String =
        if (sReferenci) SYSTEM else SYSTEM.replace(S_REFERENCI, BEZ_REFERENCE)

    fun vyberModel(nabidka: List<String>): String? =
        nabidka.firstOrNull {
            val n = it.lowercase(Locale.ROOT)
            n.endsWith(".gguf") && "gemma-4-26b" in n && "mmproj" !in n
        }

    fun vysledek(text: String?): String? {
        val t = text?.trim().orEmpty()
            .replace(Regex("""^```\w*\s*|\s*```$"""), "")
            .trim()
        if (!t.contains("BRIEF:", ignoreCase = true)) return null
        if (t.length < 20) return null

        if (ODPOVED_MIMO.containsMatchIn(t)) return null
        val brief = t.substringAfter("BRIEF:").trimStart('*', ' ', '\n').substringBefore("\n").trim()
        if (brief.length < 15 || brief.startsWith("[") || brief.startsWith("<one")) return null
        return t
    }

    private val ODPOVED_MIMO = Regex(
        """please provide|provide the (czech )?text|once you (send|provide)|i am ready to|i'm ready to|""" +
            """you would like me to|\[the translated""",
        RegexOption.IGNORE_CASE,
    )

    fun repliky(zadani: String): List<String> =
        Regex("""(?:„|"|“|,,)([^„"“”]{2,}?)(?:“|"|”|'')""").findAll(zadani)
            .map { it.groupValues[1].trim().trimEnd(',', '.') }
            .filter { it.split(Regex("\\s+")).size >= 2 }
            .toList()

    fun replikyZachovane(zadani: String, preklad: String): Boolean {
        val p = preklad.lowercase(Locale.ROOT)
        return repliky(zadani).all { it.lowercase(Locale.ROOT).trimEnd('?', '!', '.') in p }
    }
}
