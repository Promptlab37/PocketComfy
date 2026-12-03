package cz.promptlab.h3video.data

import cz.promptlab.h3video.higgs.HiggsEmoce

enum class HlasovyModel(val klic: String, val nazev: String) {
    HIGGS("higgs", "Higgs"), DRAMA("drama", "Drama 3");

    companion object {
        fun z(klic: String?): HlasovyModel = entries.firstOrNull { it.klic == klic } ?: HIGGS
    }
}

object DramaPodani {

    private val SLOVNIK: List<Pair<String, String>> = listOf(
        "s klidnou ironii" to "calm, dry irony",
        "v panice" to "panicked, breathless",
        "s ulevou" to "relieved",
        "pobaven" to "amused",
        "vtipn" to "playful, witty",
        "hrav" to "playful",
        "skadliv" to "teasing",
        "ironick" to "ironic, dry",
        "sarkastick" to "sarcastic",
        "vycitav" to "reproachful",
        "urazen" to "offended",
        "radostn" to "joyful",
        "vesel" to "cheerful",
        "nadsen" to "excited",
        "natesen" to "eager",
        "hrde" to "proud",
        "sebevedom" to "confident",
        "odhodlan" to "determined",
        "rozhodn" to "firm, decisive",
        "velitelsk" to "commanding",
        "nastvan" to "annoyed, irritated",
        "vztekl" to "furious",
        "nevrl" to "grumpy",
        "krici" to "shouting",
        "septem" to "whispering",
        "septa" to "whispering",
        "vydesen" to "frightened",
        "nervozn" to "nervous",
        "prekvapen" to "surprised",
        "zaskocen" to "taken aback",
        "ohromen" to "astonished",
        "zmaten" to "confused",
        "nechapav" to "puzzled",
        "smutn" to "sad",
        "plactiv" to "tearful",
        "zklaman" to "disappointed",
        "zoufal" to "desperate",
        "bezmocn" to "helpless",
        "klidn" to "calm",
        "spokojen" to "content",
        "nezn" to "tender, warm",
        "zamyslen" to "thoughtful",
        "zasnen" to "dreamy",
        "znechucen" to "disgusted",
        "zahanben" to "ashamed",
        "provinil" to "guilty",
        "unaven" to "tired",
        "pohrdav" to "contemptuous",
        "posmesn" to "mocking",
        "hork" to "bitter",
        "suse" to "dry, deadpan",
    )

    private val EMOCE: Map<String, String> = mapOf(
        "elation" to "elated", "amusement" to "amused", "enthusiasm" to "enthusiastic", "determination" to "determined",
        "pride" to "proud", "contentment" to "content", "affection" to "affectionate", "relief" to "relieved",
        "contemplation" to "thoughtful", "confusion" to "confused", "surprise" to "surprised", "awe" to "in awe",
        "longing" to "longing", "arousal" to "excited", "anger" to "angry", "fear" to "afraid", "disgust" to "disgusted",
        "bitterness" to "bitter", "sadness" to "sad", "shame" to "ashamed", "helplessness" to "helpless",
    )

    private val ZAVORKY = Regex("""\[([^\[\]]{1,80})]""")

    private fun bez(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("""\p{M}+"""), "")

    fun smer(podaniText: String?, podani: HiggsEmoce.Podani): String {
        val text = podaniText.orEmpty()
        val casti = mutableListOf<String>()
        ZAVORKY.findAll(text).forEach { casti += it.groupValues[1].trim() }
        val holy = bez(ZAVORKY.replace(text, " "))
        SLOVNIK.forEach { (k, v) -> if (Regex("""(?<!\p{L})$k""").containsMatchIn(holy)) casti += v }
        if (casti.isEmpty()) podani.emoce?.let { EMOCE[it] }?.let { casti += it }
        when (podani.styl) {
            "shouting" -> casti += "shouting"
            "whispering" -> casti += "whispering"
        }
        when (podani.prozodie) {
            "expressive_high" -> casti += "intense"
            "expressive_low" -> casti += "understated"
        }
        when (HiggsEmoce.rychlost(podani)) {
            HiggsEmoce.Rychlost.RYCHLE -> casti += "fast"
            HiggsEmoce.Rychlost.POMALU -> casti += "slow"
            HiggsEmoce.Rychlost.NORMALNE -> {}
        }
        return casti.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ").take(MAX_POKYN)
    }

    const val MAX_POKYN = 120

    fun seed(text: String, hlas: String, pokus: Int): Long =
        ((text + "|" + hlas + "|drama").hashCode().toLong() and 0x7fffffff) % HiggsEmoce.SEED_MAX + pokus * 1000L
}
