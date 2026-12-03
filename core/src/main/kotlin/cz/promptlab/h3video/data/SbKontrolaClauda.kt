package cz.promptlab.h3video.data

object SbKontrolaClauda {

    private const val BARVA = "red|ginger|auburn|blond|blonde|brown|black|grey|gray|white|silver|dark|light|fair|chestnut"
    private const val TVAR = "short|long|curly|wavy|straight|thinning|receding|tousled|messy|slicked|cropped|shaved|full|trimmed|thick|neat|bushy|shaggy"

    private val VZHLED = Regex(
        """\b(?:(?:$BARVA|$TVAR)[ -]+(?:(?:$BARVA|$TVAR)[ -]+)?(?:hair|beard|moustache|mustache|stubble|goatee|sideburns)""" +
            """|(?:$BARVA|$TVAR)-haired|(?:$BARVA)-bearded|bald|balding|bearded|clean-shaven|freckled|freckles|wrinkled|wrinkles""" +
            """|bespectacled|glasses|spectacles|eyeglasses)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val SUBJEKT = Regex("""<Subject\s+(\d+)>""")
    private val VETY =Regex("""(?<=[.!?])\s+|\n""")
    private val CAS = Regex("""\b\d{1,2}:\d{2}(?:\.\d+)?\b""")
    private val CAS_ZABERU = Regex("""\[Shot\s+\d+]\s*At\s+$""", RegexOption.IGNORE_CASE)

    fun zkontroluj(prompt: String, sFotkou: Collection<String>): List<String> {
        val nalezy = mutableListOf<String>()
        val vety = prompt.split(VETY).map { it.trim() }.filter { it.isNotEmpty() }
        for (jm in sFotkou.filter { it.isNotBlank() }.distinctBy { it.lowercase() }) {
            val subjekt = SbDefinicePostav.subjektPostavy(prompt, jm)
            val znacka = subjekt?.let { Regex("""<Subject\s+$it>""") }
            val jmenoVzor = Regex("""(?<![\p{L}\p{N}])${Regex.escape(jm)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

            val spatne = vety.filter { v ->
                (jmenoVzor.containsMatchIn(v) || znacka?.containsMatchIn(v) == true) && !v.contains("<Picture") &&
                    SUBJEKT.findAll(v).map { it.groupValues[1].toInt() }.all { it == subjekt } && VZHLED.containsMatchIn(v)
            }.flatMap { v -> VZHLED.findAll(v).map { it.value }.toList() }.distinctBy { it.lowercase() }
            if (spatne.isNotEmpty()) nalezy += t("postava %s má referenční fotku, ale prompt popisuje její hlavu (%s) — tvář, vlasy, vousy a brýle jen „exactly as in <Picture N>“, popsat smíš jen oblečení")
                .format(jm, spatne.take(4).joinToString(", "))
        }
        val casy = CAS.findAll(prompt).filter { m -> !CAS_ZABERU.containsMatchIn(prompt.substring(0, m.range.first)) }
            .map { it.value }.distinct().toList()
        if (casy.isNotEmpty()) nalezy += t("čas %s stojí mimo značku záběru — pro H3 je každý čas střih; časy piš jen jako „[Shot N] At MM:SS.mmm“ a děj uvnitř záběru spoj slovy (then, while, after the line)")
            .format(casy.take(4).joinToString(", "))
        return nalezy
    }

    fun pravidla(sFotkou: Collection<String>): String {
        val kdo = sFotkou.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        return (if (kdo.isEmpty()) "" else "\n\nCharacters with their own reference picture (${kdo.joinToString(", ")}): never describe their face, " +
            "hair, beard, glasses, age or build anywhere in the prompt, not even when the storyboard draws them differently — write " +
            "only \"exactly as in <Picture N>\" for the head and describe just their clothing. The storyboard is the source of the " +
            "place, framing, poses and clothing, never of these characters' heads.") +
            "\n\nA timestamp (MM:SS) may stand only right after a shot tag, as in \"[Shot 2] At 00:05.250\": the video model reads every " +
            "other timestamp as a cut. Inside a shot, order the action with words (then, while, after the line), never with times."
    }
}
