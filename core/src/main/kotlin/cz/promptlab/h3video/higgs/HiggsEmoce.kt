package cz.promptlab.h3video.higgs

import org.json.JSONObject
import java.security.MessageDigest
import java.text.Normalizer

object HiggsEmoce {

    const val TEPLOTA = 0.8

    const val SEED_MAX = 2_000_000_000L

    val NABIDKA = listOf(
        "pobaveně", "vtipně", "hravě", "škádlivě", "ironicky", "s klidnou ironií", "sarkasticky", "vyčítavě", "uraženě",
        "radostně", "vesele", "nadšeně", "natěšeně", "hrdě", "sebevědomě", "odhodlaně", "rozhodně", "velitelsky",
        "naštvaně", "vztekle", "nevrle", "křičí", "šeptem", "vyděšeně", "nervózně", "v panice",
        "překvapeně", "zaskočeně", "ohromeně", "zmateně", "nechápavě", "smutně", "plačtivě", "zklamaně", "zoufale",
        "bezmocně", "klidně", "spokojeně", "něžně", "zamyšleně", "zasněně", "s úlevou", "znechuceně", "zahanbeně",
        "provinile", "unaveně", "pomalu", "rychle",
    )

    val NABIDKA_EMOCI = NABIDKA - listOf("pomalu", "rychle")

    enum class Rychlost(val tempo: Double) { POMALU(0.85), NORMALNE(1.0), RYCHLE(1.2) }

    private const val SLOVO_NORMALNE = "normálním tempem"
    private val VOLBA = Regex("""(?<!\p{L})(pomalu|rychle|normalnim tempem)(?!\p{L})""")
    private val VOLBA_V_TEXTU = Regex("""(?<!\p{L})(pomalu|rychle|normálním tempem)(?!\p{L})""", RegexOption.IGNORE_CASE)

    fun volbaRychlosti(podani: String?): Rychlost? {
        if (podani.isNullOrBlank()) return null
        return when (VOLBA.findAll(bezDiakritiky(podani)).lastOrNull()?.value) {
            "pomalu" -> Rychlost.POMALU
            "rychle" -> Rychlost.RYCHLE
            "normalnim tempem" -> Rychlost.NORMALNE
            else -> null
        }
    }

    fun rychlost(p: Podani): Rychlost = when {
        p.tempo < 1.0 -> Rychlost.POMALU
        p.tempo > 1.0 -> Rychlost.RYCHLE
        p.prozodie == "speed_slow" || p.prozodie == "speed_very_slow" -> Rychlost.POMALU
        p.prozodie == "speed_fast" || p.prozodie == "speed_very_fast" -> Rychlost.RYCHLE
        else -> Rychlost.NORMALNE
    }

    fun bezRychlosti(podani: String): String =
        podani.replace(VOLBA_V_TEXTU, "").split(",").map { it.trim().removePrefix("a ").trim() }
            .filter { it.isNotEmpty() }.joinToString(", ")

    fun sRychlosti(podani: String, r: Rychlost, nalada: String? = null): String {
        val zaklad = bezRychlosti(podani)
        val slovo = when (r) {
            Rychlost.POMALU -> "pomalu"
            Rychlost.RYCHLE -> "rychle"
            Rychlost.NORMALNE -> SLOVO_NORMALNE.takeIf { rychlost(proRepliku(zaklad, nalada, true)) != Rychlost.NORMALNE }
        }
        return listOfNotNull(zaklad.ifBlank { null }, slovo).joinToString(", ")
    }

    fun sEmoci(emoce: String, stare: String): String = listOfNotNull(
        emoce.trim().ifBlank { null },
        when (volbaRychlosti(stare)) {
            Rychlost.POMALU -> "pomalu"
            Rychlost.RYCHLE -> "rychle"
            Rychlost.NORMALNE -> SLOVO_NORMALNE
            null -> null
        },
    ).joinToString(", ")

    fun jenVolbaRychlosti(podani: String?): Podani = Podani(tempo = volbaRychlosti(podani)?.tempo ?: 1.0)

    data class Podani(val emoce: String? = null, val styl: String? = null, val prozodie: String? = null, val tempo: Double = 1.0) {
        val prazdne: Boolean get() = emoce == null && styl == null && prozodie == null && tempo == 1.0

        fun otisk(): String = tagy() + if (tempo == 1.0) "" else "|tempo=$tempo"

        fun tagy(): String = buildString {
            emoce?.let { append("<|emotion:$it|>") }
            styl?.takeIf { it != "singing" }?.let { append("<|style:$it|>") }
            prozodie?.let { append("<|prosody:$it|>") }
        }

        fun omezNa(s: HiggsSchopnosti): Podani = Podani(
            emoce = emoce?.takeIf { it in s.emoce },
            styl = styl?.takeIf { it in s.styly },
            prozodie = prozodie?.takeIf { it in s.prozodie },
            tempo = tempo,
        )
    }

    data class Nastaveni(val tagy: String, val teplota: Double, val seed: Long, val tempo: Double = 1.0)

    private class Emoce(val token: String, val prozodie: String?, val klice: List<String>)

    private val EMOCE = listOf(

        Emoce("anger", "expressive_high", listOf(
            "nastvan", "vztek", "zlostn", "zlost=", "se zlosti", "zuriv", "rozzlob", "rozcilen", "rozcil",
            "nazloben", "rozhorcen", "podrazden", "nevrl", "rozezlen",
            "angry", "angrily", "anger=", "furious", "furiously", "rage=", "enraged", "annoyed", "irritated", "irate",
        )),
        Emoce("enthusiasm", "expressive_high", listOf(
            "nadsen", "s nadsenim", "natesen", "zapalen", "horliv",
            "excited", "excitedly", "enthusiastic", "enthusiastically", "eager", "eagerly",
        )),
        Emoce("elation", null, listOf(
            "radostn", "s radosti", "stastn", "jasav", "jasa=", "vesel", "rozjasan",
            "happy", "happily", "joyful", "joyfully", "joyous", "elated", "cheerful", "cheerfully", "delighted", "overjoyed",
        )),

        Emoce("amusement", "expressive_low", listOf(
            "ironi", "s ironii", "ironic", "ironically", "wryly", "wry=", "dryly", "drily",
        )),
        Emoce("amusement", null, listOf(
            "pobaven", "se smichem", "smeje", "hrave", "skadliv", "zertem", "zertovn", "v zertu", "posmesn",
            "vtipn", "legrac", "srandovn", "komick", "rozverne",
            "funny", "humorously", "jokey", "comically",
            "amused", "amusedly", "laughing", "playful", "playfully", "teasing", "teasingly", "jokingly", "giggling",
        )),
        Emoce("bitterness", null, listOf(
            "horce=", "zahorkl", "trpce", "vycitav", "jizliv", "ustepacn", "sarkastick", "sarkasm", "kousav",
            "urazen", "dotcen",
            "bitter", "bitterly", "reproachful", "reproachfully", "resentful", "resentfully", "sarcastic", "sarcastically", "snide",
        )),
        Emoce("sadness", null, listOf(
            "smutn", "smutek", "posmutn", "plactiv", "place=", "plac=", "s placem", "v slzach", "se slzami", "uplakan",
            "vzlyk", "sklicen", "zdrcen", "zklaman", "nestastn", "zarmoucen", "melancholick",
            "sad=", "sadly", "sorrowful", "sorrowfully", "tearful", "tearfully", "in tears", "crying", "cries", "sobbing",
            "heartbroken", "melancholic", "mournful", "mournfully", "grieving",
        )),
        Emoce("fear", null, listOf(
            "vydesen", "vystrasen", "ustrasen", "se strachem", "strach", "bojacn", "zdesen", "v panice", "panick",
            "nervozn", "uzkostn", "vylekan", "polekan", "poplasen", "vyplasen",
            "scared", "afraid", "frightened", "terrified", "fearful", "fearfully", "fear=", "panicked", "panicky",
            "in panic", "nervous", "nervously", "anxious", "anxiously",
        )),
        Emoce("surprise", null, listOf(
            "prekvapen", "udiven", "zaskocen", "sokovan", "v soku",
            "surprised", "astonished", "shocked", "startled", "taken aback",
        )),
        Emoce("awe", null, listOf(
            "ohromen", "uzasl", "s uzasem", "uchvacen", "fascinovan",
            "in awe", "awed", "awestruck", "amazed", "fascinated",
        )),
        Emoce("confusion", null, listOf(
            "zmaten", "nechapav", "zarazen", "nejist", "rozpacit",
            "confused", "confusedly", "puzzled", "bewildered", "unsure", "uncertain", "hesitant", "hesitantly",
        )),
        Emoce("contemplation", null, listOf(
            "zamysle", "premyslav", "zadumane", "zadumany", "zadumana",
            "thoughtful", "thoughtfully", "pensive", "pensively", "musing", "reflective",
        )),
        Emoce("contentment", null, listOf(
            "klidn", "v klidu", "spokojen", "uvolnen", "vyrovnan", "pohodov",
            "calm=", "calmly", "content=", "contented", "contentedly", "serene", "serenely", "relaxed",
        )),
        Emoce("affection", null, listOf(
            "nezne=", "nezny=", "nezna=", "s laskou", "laskypln", "mazliv", "vrele=", "s nehou",
            "tender", "tenderly", "affectionate", "affectionately", "lovingly", "fondly",
        )),
        Emoce("relief", null, listOf(
            "s ulevou", "ulevou", "ulehcen", "ulevne",
            "relieved", "with relief",
        )),
        Emoce("pride", null, listOf(
            "hrde=", "hrdy=", "hrda=", "hrdost", "pysne=", "pysny=", "pysna=",
            "sebeved", "sebejist",
            "self-assured", "confident", "confidently",
            "proud", "proudly",
        )),
        Emoce("determination", null, listOf(
            "odhodlan", "velitelsk", "panovacn",
            "rozhodne=", "rozhodny=", "rozhodna=", "neustupn", "rezolutn", "pevnym hlasem",
            "determined", "resolute", "resolutely", "firmly", "decisively",
        )),
        Emoce("disgust", null, listOf(
            "znechucen", "s odporem", "zhnusen", "s hnusem",
            "disgusted", "disgust=", "repulsed", "revolted",
        )),
        Emoce("shame", null, listOf(
            "zahanben", "stydliv", "stydi", "provinil",
            "ashamed", "embarrassed", "sheepish", "sheepishly", "guiltily", "shamefully",
        )),
        Emoce("longing", null, listOf(
            "touzebn", "nostalgick", "se steskem", "steskem", "zasnen",
            "longing", "wistful", "wistfully", "nostalgic", "nostalgically", "yearning", "dreamily",
        )),
        Emoce("helplessness", null, listOf(
            "zoufal", "bezmocn", "beznadejn", "odevzdan",
            "desperate", "desperately", "helpless", "helplessly", "hopeless", "hopelessly", "despairing",
        )),
    )

    private val STYLY = listOf(

        "shouting" to listOf(
            "kric", "krik=", "krikem", "zakric", "zarv", "rve=", "rvou", "rvouc", "vykrik",
            "shout", "shouting", "shouts", "shouted", "yell", "yells", "yelling", "yelled", "scream", "screams", "screaming",
        ),
        "whispering" to listOf(
            "sept", "sepot", "zasept", "sepkem",
            "whisper", "whispers", "whispering", "whispered",
        ),
    )

    private val PROZODIE = listOf(
        "speed_slow" to listOf(
            "unaven", "znaven", "vycerpan", "ospal", "malatn", "pomalu", "rozvlacn",
            "tired", "tiredly", "exhausted", "weary", "wearily", "sleepy", "sleepily", "slowly",
        ),
        "speed_fast" to listOf(
            "rychle=", "spechem", "zbrkle", "prekotne",
            "quickly", "hurriedly", "hurried", "rapidly", "fast=",
        ),
    )

    private val ZAPOR = setOf("ne", "bez", "nijak", "vubec", "nikoli", "not", "without", "no", "never", "hardly")

    private data class Nalez(val hodnota: String, val pozice: Int, val delka: Int)

    private fun bezDiakritiky(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "").lowercase()

    private val VZORY = HashMap<String, Regex>()

    private fun vzor(klic: String): Regex = synchronized(VZORY) {
        VZORY.getOrPut(klic) {
            val cele = klic.endsWith("=")
            val k = Regex.escape(klic.removeSuffix("="))
            Regex("""(?<![\p{L}\p{N}])$k""" + if (cele) """(?![\p{L}\p{N}])""" else "")
        }
    }

    private fun popreno(text: String, od: Int): Boolean {
        val pred = text.substring(0, od).trimEnd().split(Regex("""[^\p{L}]+""")).lastOrNull { it.isNotEmpty() }
        return pred != null && pred in ZAPOR
    }

    private fun prvni(text: String, klice: List<String>): Pair<Int, Int>? {
        var nej: Pair<Int, Int>? = null
        for (k in klice) {
            for (m in vzor(k).findAll(text)) {
                if (popreno(text, m.range.first)) continue
                val kand = m.range.first to m.value.length
                if (nej == null || kand.first < nej.first || (kand.first == nej.first && kand.second > nej.second)) nej = kand
                break
            }
        }
        return nej
    }

    private fun <T> nejdriv(text: String, skupiny: List<Pair<T, List<String>>>): T? =
        skupiny.mapNotNull { (h, klice) -> prvni(text, klice)?.let { Triple(h, it.first, it.second) } }
            .minWithOrNull(compareBy<Triple<T, Int, Int>> { it.second }.thenByDescending { it.third })?.first

    fun zPodani(text: String?): Podani {
        if (text.isNullOrBlank()) return Podani()
        val t = bezDiakritiky(text)

        val emoce = nejdriv(t, EMOCE.filter { it.token != "contentment" }.map { it to it.klice })
            ?: nejdriv(t, EMOCE.filter { it.token == "contentment" }.map { it to it.klice })
        val styl = nejdriv(t, STYLY)
        val zEmoce = emoce?.prozodie

            ?: "expressive_high".takeIf { styl == "shouting" }

        val volba = volbaRychlosti(text)
        val prozodie = if (volba != null) zEmoce else nejdriv(t, PROZODIE) ?: zEmoce
        return Podani(emoce?.token, styl, prozodie, volba?.tempo ?: 1.0)
    }

    fun naladaZPopisu(popis: String): String? =
        Regex("""(?i)\bMood:\s*([^\n]*?)(?:\.\s|\.$|$|\s(?:Sound|Title):)""").find(popis)
            ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

    fun proRepliku(podani: String?, nalada: String?, jedinyMluvci: Boolean, text: String? = null): Podani {
        val vlastni = zPodani(podani)

        val volba = volbaRychlosti(podani)
        if (volba == null) return if (!vlastni.prazdne || !jedinyMluvci) vlastni else zPodani(nalada)

        if (!jedinyMluvci || vlastni.emoce != null || vlastni.styl != null) return vlastni
        val zNalady = zPodani(nalada)
        return zNalady.copy(prozodie = zNalady.prozodie?.takeUnless { it.startsWith("speed_") }, tempo = volba.tempo)
    }

    private fun textProSeed(text: String) = text.trim().replace(Regex("""\s+"""), " ")

    fun seed(text: String, hlas: String, pokus: Int = 0): Long {
        val vstup = textProSeed(text) + "\u0000" + hlas + if (pokus > 0) "\u0000$pokus" else ""
        val h = MessageDigest.getInstance("SHA-256").digest(vstup.toByteArray(Charsets.UTF_8))
        var v = 0L
        for (i in 0 until 8) v = (v shl 8) or (h[i].toLong() and 0xFF)
        return Math.floorMod(v, SEED_MAX) + 1
    }

    @Suppress("UNUSED_PARAMETER")
    fun nastaveni(
        text: String,
        hlas: String,
        podani: Podani,
        pokus: Int,
        schopnosti: HiggsSchopnosti?,
        emoce: Boolean = false,
    ): Nastaveni = Nastaveni(if (emoce) podani.tagy() else "", TEPLOTA, seed(text, hlas, pokus), if (emoce) podani.tempo else 1.0)

    fun generate(text: String, voiceId: String, n: Nastaveni?): JSONObject {
        val j = JSONObject().put("text", text).put("voice_id", voiceId)

        if (n != null && n.tagy.isNotEmpty()) j.put("control_prefix", n.tagy)

        if (n != null) j.put("temperature", n.teplota)
        if (n != null && n.tempo != 1.0) j.put("tempo", n.tempo)
        return j
    }

    fun clonePole(n: Nastaveni?): List<Pair<String, String>> = buildList {
        if (n == null) return@buildList
        if (n.tagy.isNotEmpty()) add("control_prefix" to n.tagy)
        add("temperature" to n.teplota.toString())
        if (n.tempo != 1.0) add("tempo" to n.tempo.toString())
    }
}

data class HiggsSchopnosti(val emoce: Set<String>, val styly: Set<String>, val prozodie: Set<String>) {
    val v3: Boolean get() = emoce.isNotEmpty()

    companion object {
        fun zMeta(json: String): HiggsSchopnosti? = runCatching {
            val j = JSONObject(json)
            fun mnozina(k: String): Set<String> = j.optJSONArray(k)?.let { a ->
                (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.toSet()
            }.orEmpty()
            HiggsSchopnosti(mnozina("emotions"), mnozina("styles"), mnozina("prosody")).takeIf { it.v3 }
        }.getOrNull()
    }
}
