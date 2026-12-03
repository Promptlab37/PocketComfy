package cz.promptlab.h3video.data

enum class SbHerectvi(val kod: String, val nazev: String, val pokyn: String, val doRepliky: String) {
    AUTO("auto", "Podle scénáře",
        "Take the emotion of each line from the story and play it one level stronger than the script describes it.",
        "acting it out like a screen actor, the emotion big and clearly audible"),
    VTIPNE("vtipne", "Vtipně",
        "The whole film is a comedy: play every line big and comic — exaggerated pride, surprise, panic or glee, " +
            "with comic timing and a short beat before the punchline.",
        "playing it big like a comedy actor, loud, exaggerated and full of comic energy"),
    SARKASTICKY("sarkasticky", "Sarkasticky",
        "The whole film is sarcastic: play the lines with heavy, obvious sarcasm — drawn-out mock-sweet or deadpan words, " +
            "a strongly stressed ironic word, rolled eyes and a dry scoff after the punchline.",
        "dripping with heavy, exaggerated sarcasm, drawing out the ironic words"),
    VAZNE("vazne", "Vážně",
        "The whole film is serious: play the lines with weight and tension — firm, controlled voices, a deliberate pause " +
            "before the key words and real feeling underneath, without jokes.",
        "with intense, heavy seriousness and audible tension, pausing before the key words"),
    DRAMATICKY("dramaticky", "Dramaticky",
        "The whole film is a drama: play the lines at full emotional intensity — raised or breaking voices, shaky breath, " +
            "pleading, anger or despair that is unmistakable in the voice.",
        "with raw emotion at full intensity, breathing hard, the words shaking");

    companion object {
        fun z(kod: String?): SbHerectvi = entries.firstOrNull { it.kod == kod } ?: AUTO

        private val D = Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)

        private val TLUMI = Regex("""(?i)\b(?:slightly|somewhat|mildly|faintly|(?:a little|a bit)(?=\s+\p{L}+(?:ly|er|ed|ing)\b))\s+""")
        private val MLUVENA = Regex("""\bsays\b""")
        private val ZPEV = Regex("""(?i)\b(?:sings|sung|hums|humming|singing)\b""")

        fun zesil(prompt: String, styl: SbHerectvi): String {

            if (styl == AUTO) return prompt
            val iDd = prompt.indexOf("detailed_description:")
            if (iDd < 0) return prompt
            var text = prompt

            D.findAll(prompt).filter { it.range.first > iDd }.toList().asReversed().forEach { d ->
                val zac = maxOf(
                    text.lastIndexOf('.', d.range.first - 1), text.lastIndexOf('\n', d.range.first - 1),
                    text.lastIndexOf("</d>", d.range.first - 1).let { if (it < 0) -1 else it + 3 },
                    iDd + "detailed_description:".length - 1,
                ) + 1
                val veta = text.substring(zac, d.range.first)
                if (!MLUVENA.containsMatchIn(veta) || ZPEV.containsMatchIn(veta) || veta.contains(styl.doRepliky)) return@forEach
                val nova = TLUMI.replace(veta, "").trimEnd().removeSuffix(",") + ", " + styl.doRepliky + ", "
                text = text.substring(0, zac) + nova + text.substring(d.range.first)
            }
            return text
        }

        fun rezie(styl: SbHerectvi): String =

            if (styl == AUTO) "Before each line, add a few words of delivery that fit this moment of the story (emotion, tone) " +
                "and the facial expression while speaking. "
            else "Before each line, direct it like a film director directing a skilled screen actor: first a short physical " +
                "beat that shows the emotion, then the speaker says the line with a clearly audible vocal performance — " +
                "how loud (whispering, raising the voice, shouting), how fast (slowly, quickly, clipped), how the voice " +
                "moves (rising, dropping at the end, cracking, trembling) and which one word is stressed. Every emotion is " +
                "big and unmistakable in the voice, never flat: use strong words and never weaken them with " +
                "\"slightly\", \"a little\" or \"a bit\"; a mild word such as calm, dryly, satisfied, neutral or " +
                "self-assured is never enough on its own. ${styl.pokyn} "
    }
}
