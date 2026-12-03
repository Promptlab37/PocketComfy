package cz.promptlab.h3video.data

object SbVzhledPostav {

    private const val PRED = """(?<![\p{L}\p{N}_-])"""
    private const val KONEC = """(?![\p{L}\p{N}_])"""

    private val BARVY = mapOf(
        "black" to """čern|black|ebony|jet-black""",
        "white" to """bíl|běl|white|snow-white|snowy""",
        "grey" to """šed[ýáéoíěy]|šediv|stříbr|grey|gray|silver""",
        "brown" to """hněd|kaštan|čokolád|brown|chocolate|chestnut|brunett?e""",
        "orange" to """zrzav|oranž|rezav|ginger|orange|auburn|copper|redhead|red-haired""",
        "red" to """červen|rud[ýáéoí]|vínov|red\b|crimson|scarlet|burgundy|maroon""",
        "blue" to """modr|tyrkys|blue|navy|azure|turquoise|teal""",
        "green" to """zelen|olivov|green|emerald|olive""",
        "yellow" to """žlut|zlat|jantar|plavovlas|yellow|gold|amber|blond|honey""",
        "pink" to """růžov|lososov|pink|salmon""",
        "purple" to """fialov|purple|violet|lilac|lavender""",
        "cream" to """krémov|béžov|cream|beige|ivory""",
        "dark" to """tmav|dark""",
    )
    private val VZORY = mapOf(
        "spots" to """skvrn|flek|puntík|tečk|spots?\b|spotted|patch|patches|patchy|dots?\b|dotted|dalmat|leopard""",
        "stripes" to """pruh|proužk|mourovat|tygrovan|žíhan|stripes?\b|striped|tabby|tiger|brindle""",
        "tricolor" to """tříbarev|trojbarev|tribarev|kaliko|calico|tri-?colou?r|tortoiseshell|želvovin""",
        "rings" to """kroužk|rings?\b|ringed|banded""",
        "hetero" to """heterochrom|různobar|dvoubar|odd-eyed|odd-colou?red|different-colou?red|two different""",
        "checks" to """kostkovan|károvan|plaid|checkered|tartan""",
    )

    private val IMPLIKACE = mapOf(
        "tricolor" to setOf("black", "orange", "white", "spots"),
        "stripes" to setOf("rings"),
        "rings" to setOf("stripes"),
    )
    private val CASTI = mapOf(
        "eyes" to """oč[iíe]|očim|oko\b|oka\b|okem|eyes?\b|eyed\b|iris|irises|duhovk""",
        "hair" to """vlas|účes|ofin|culík|copán|kader|kudrn|hair|haired|braids?\b|ponytail|bangs|curls|fringe""",
        "beard" to """vous|knír|strniš|beard|mustache|moustache|stubble|goatee""",
        "fur" to """srst|kožíš|kožich|fur\b|furred|furry|pelt|peří|feathers?\b|plumage|šupin|scales\b|mane\b|hřív|""" +
            """ocas|ocás|tails?\b|tlap|pacičk|pack[ay]|paws?\b|kocour|kočk|kotě|koťát|psík|fena\b|štěn|""" +
            """cat\b|cats\b|tomcat|kitten|dog\b|puppy|hřbet|záda|zádech|bok[uy]?\b|bocích|bříš|břich|""" +
            """back\b|sides\b|flanks?\b|belly|muzzle|čenich|čumák|ears?\b|uši\b|ouška""",
        "shirt" to """košil|tričk|triko|blůz|tílk|shirt|t-shirt|tee\b|blouse|polo\b|tank top|tunic|tunik""",
        "sweater" to """mikin|svetr|rolák|hoodie|sweater|jumper|cardigan|sweatshirt|pullover|fleece""",
        "jacket" to """bund|sak[oau]\b|kabát|plášť|vest\b|vest[aui]\b|vestou|jacket|blazer|overcoat|trench|parka|""" +
            """raincoat|windbreaker|cape\b|cloak""",
        "trousers" to """kalhot|džín|rifl|tepl[aá]k|kraťas|legín|trousers|pants|jeans|slacks|shorts|leggings|chinos|overalls""",
        "skirt" to """sukn|skirt""",
        "dress" to """šaty|šatů|šatech|dress\b|gown|sundress""",
        "suit" to """oblek|suit\b|tuxedo|smoking""",
        "shoes" to """bot[yaáu]?\b|botk|botách|botami|tenisk|obuv|lodičk|sandál|shoes?\b|boots?\b|sneakers?\b|sandals?\b|""" +
            """heels\b|loafers""",
        "hat" to """čepic|kšiltovk|klobouk|baret|helm[ayu]\b|přilb|hat\b|cap\b|beanie|helmet|beret""",
        "scarf" to """šál\b|šál[eu]|šát[ek]|scarf|bandana|shawl""",
        "tie" to """kravat|motýlek|necktie|bow tie""",
        "glasses" to """brýl|glasses|spectacles|goggles""",
        "gloves" to """rukavic|gloves?\b""",
        "apron" to """zástěr|apron""",
    )

    private fun re(alt: String) = Regex(PRED + "(?:" + alt.replace("\\b", KONEC) + ")")
    private val RE_B = BARVY.mapValues { re(it.value) }
    private val RE_V = VZORY.mapValues { re(it.value) }
    private val RE_C = CASTI.mapValues { re(it.value) }
    private val KUS = Regex("""[,;:(){}\[\]—–]|\.(?:\s|$)""")
    private val SPOJKA = Regex("""\s(?:a|an|and|with|se|s|ve?|in|wearing|na|on|plus|but|ale|včetně|its|his|her|their)\s""")
    private val CARKA = Regex(""",(?![^(]*\))""")
    private val ZNACKA = Regex("""<(?:Subject|Picture)\s*\d+>""")
    private val RADEK = Regex("""^(\s*<Subject\s*(\d+)>)(.*)$""")

    fun pojmy(t0: String): Set<String> {
        val t = t0.lowercase()
        val out = (RE_B.filterValues { it.containsMatchIn(t) }.keys + RE_V.filterValues { it.containsMatchIn(t) }.keys).toMutableSet()
        out.toList().forEach { out += IMPLIKACE[it].orEmpty() }
        return out
    }

    fun casti(t: String): Set<String> = RE_C.filterValues { it.containsMatchIn(t.lowercase()) }.keys

    fun vazby(text: String, dedit: Boolean = true): Set<Pair<String, String>> {
        val out = mutableSetOf<Pair<String, String>>()
        var predchozi = emptySet<String>()
        for (kus in KUS.split(" " + text.lowercase() + " ")) {
            val kousky = SPOJKA.split(" $kus ").map { " $it " }
            val cs = kousky.map { casti(it) }
            kousky.forEachIndexed { i, k ->
                val p = pojmy(k)
                if (p.isEmpty()) return@forEachIndexed
                var c = cs[i].ifEmpty { null }
                    ?: (i + 1 until cs.size).map { cs[it] }.firstOrNull { it.isNotEmpty() }
                    ?: (i - 1 downTo 0).map { cs[it] }.firstOrNull { it.isNotEmpty() }
                    ?: emptySet()
                if (c.isEmpty() && dedit) c = predchozi
                c.forEach { x -> p.forEach { y -> out += x to y } }
            }
            if (cs.any { it.isNotEmpty() }) predchozi = cs.flatten().toSet()
        }

        if (out.filter { it.first == "eyes" && it.second in BARVY }.map { it.second }.distinct().size >= 2) out += "eyes" to "hetero"
        return out
    }

    fun ciziKusy(popis: String, ja: String, vzhled: Map<String, String>): Set<Int> {
        val muj = vzhled[ja] ?: return emptySet()
        val moje = vazby(muj)
        val mojePojmy = pojmy(muj)
        val mojeCasti = moje.map { it.first }.toSet()
        val cizi = vzhled.filterKeys { it != ja }.mapValues { vazby(it.value) }
        val jmena = vzhled.keys.filter { it.length >= 2 }.map { Regex("""(?<![\p{L}\p{N}])${Regex.escape(it)}(?![\p{L}\p{N}])""") }
        val out = mutableSetOf<Int>()
        popis.split(CARKA).forEachIndexed { i, kus ->
            if (i == 0) return@forEachIndexed
            if (ZNACKA.containsMatchIn(kus) || jmena.any { it.containsMatchIn(kus) }) return@forEachIndexed
            if ((pojmy(kus) intersect mojePojmy).isNotEmpty()) return@forEachIndexed
            val ciziVazba = vazby(kus, dedit = false).any { v ->
                v.first in mojeCasti && v !in moje && cizi.values.any { v in it }
            }
            if (ciziVazba) out += i
        }
        return out
    }

    fun oprav(text: String, vzhled0: Map<String, String>, idMluvcich: Map<String, String>): String {
        val vzhled = vzhled0.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        if (vzhled.size < 2) return text
        val iSd = text.indexOf("subject_definitions:")
        if (iSd < 0) return text
        val konec = SbKontrolaPromptu.POLE.drop(1).map { text.indexOf("$it:", iSd) }.filter { it > iSd }.minOrNull() ?: text.length
        val iDd = text.indexOf("detailed_description:")
        val dd = if (iDd >= 0) text.substring(iDd) else ""

        val subjektySk = Regex("""<Subject\s*(\d+)>\s*\((S\d+)\)""").findAll(dd).groupBy({ it.groupValues[2] }, { it.groupValues[1] })
            .mapValues { it.value.distinct().singleOrNull() }
        val blok = text.substring(iSd, konec)
        var zmena = false
        val novy = blok.split('\n').joinToString("\n") { radek ->
            val m = RADEK.find(radek) ?: return@joinToString radek
            val ja = postava(radek, m.groupValues[2], vzhled, idMluvcich, subjektySk) ?: return@joinToString radek
            val popis = m.groupValues[3]
            val pryc = ciziKusy(popis, ja, vzhled)
            if (pryc.isEmpty()) return@joinToString radek
            zmena = true
            val kusy = popis.split(CARKA)
            var nove = kusy.filterIndexed { i, _ -> i !in pryc }.joinToString(",").trimEnd()
            val tecka = popis.trimEnd().endsWith(".")
            if (tecka && !nove.endsWith(".")) nove = nove.trimEnd(',', ';', ':', ' ') + "."
            m.groupValues[1] + nove + radek.substring(radek.trimEnd().length)
        }
        return if (zmena) text.substring(0, iSd) + novy + text.substring(konec) else text
    }

    private fun postava(
        radek: String, cislo: String, vzhled: Map<String, String>, id: Map<String, String>, subjektySk: Map<String, String?>,
    ): String? {
        fun vzhledove(jm: String) = vzhled.keys.firstOrNull { it.equals(jm, ignoreCase = true) }
        val kdoSk = id.entries.groupBy({ it.value }, { it.key })
        val kandidati = mutableSetOf<String>()
        Regex("""\((S\d+)\)""").findAll(radek).map { it.groupValues[1] }.toSet().singleOrNull()?.let { sk ->
            kdoSk[sk]?.singleOrNull()?.let { kandidati += it }
        }
        val hlava = radek.substringAfter('>').split(CARKA).first()
        vzhled.keys.filter { !Regex("""S\d+""").matches(it) }
            .filter { Regex("""(?<![\p{L}\p{N}])${Regex.escape(it)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE).containsMatchIn(hlava) }
            .forEach { kandidati += it }
        if (kandidati.isEmpty()) {
            subjektySk.filterValues { it == cislo }.keys.singleOrNull()?.let { sk -> kdoSk[sk]?.singleOrNull()?.let { kandidati += it } }
        }
        return kandidati.mapNotNull { vzhledove(it) ?: it }.distinctBy { it.lowercase() }.singleOrNull()?.let { vzhledove(it) }
    }
}
