package cz.promptlab.h3video.data

import cz.promptlab.h3video.higgs.Voice
import kotlin.math.abs
import kotlin.math.ln

object ObsazeniHlasu {

    enum class Auto { ANO, JMENEM, NIKDY }

    data class Postava(val jmeno: String, val popis: String = "", val vzhled: String = "", val replik: Int = 1)

    data class Pamet(val hlasId: String, val rucne: Boolean)

    data class Vstup(
        val postavy: List<Postava>,
        val hlasy: List<Voice>,

        val jazyk: String? = null,

        val kontext: String = "",

        val pevne: Map<String, String> = emptyMap(),

        val ponechat: Map<String, String> = emptyMap(),

        val pamet: Map<String, Pamet> = emptyMap(),

        val spolu: Set<Pair<String, String>> = emptySet(),
    )

    data class Pozadavek(
        val zena: Boolean?,
        val vek: String?,
        val role: Set<String>,
        val barva: Set<String>,

        val barvaPrani: Set<String> = emptySet(),
        val vypravec: Boolean = false,

        val let: Int? = null,

        val vekSlaby: String? = null,
        val archetyp: String? = null,
        val film: Film = Film(null),
    )

    data class Profil(
        val id: String,
        val zena: Boolean?,
        val vek: String?,
        val jazyk: String,
        val typ: String,
        val auto: Auto,
        val role: Set<String>,
        val barva: Set<String>,
        val f0: Double?,
        val nazevTokeny: List<String>,

        val celaJmena: List<List<String>>,

        val let: Int? = null,
    ) {
        val charakterni: Boolean get() = role.any { it in CHARAKTERNI } || (typ == HlasyKategorie.TYP_POSTAVA && role.isEmpty())

        val vysokaZena: Boolean get() = zena == true && ("vysoky" in barva || "zvonivy" in barva || (f0 ?: 0.0) > 215.0)
    }

    const val VYPRAVEC = "vypravec"
    const val HLASATEL = "hlasatel"

    private fun slova(vararg w: String) = Regex("""(?<![a-z0-9])(${w.joinToString("|")})(?![a-z0-9])""")

    private val ROLE: List<Pair<String, Regex>> = listOf(
        VYPRAVEC to slova("vypravec\\w*", "narrator\\w*", "narration", "predcita\\w*", "pruvodk\\w*", "pruvodce", "audiokni\\w*", "voice ?over"),
        HLASATEL to slova("hlasatel\\w*", "moderator\\w*", "reporter\\w*", "newsreader", "announcer", "news anchor", "zpravar\\w*"),
        "velitel" to slova("velitel\\w*", "kapitan\\w*", "general\\w*", "serzant\\w*", "commander", "captain", "sergeant", "drill"),
        "carodejnice" to slova("carodej\\w*", "witch\\w*", "jezibab\\w*", "cernokneznik\\w*", "wizard\\w*", "kouzelni\\w*", "sorcer\\w*"),
        "obr" to slova("obr", "obra", "obrem", "obre", "obri", "obrovi", "giant\\w*", "troll\\w*"),
        "robot" to slova("robot\\w*", "android\\w*", "kyborg\\w*", "cyborg\\w*", "droid\\w*"),
        "duch" to slova("duch", "ducha", "duchem", "duchu", "duchove", "duchy", "ghost\\w*", "prizrak\\w*", "strasidl\\w*", "spirit"),
        "pirat" to slova("pirat\\w*", "pirate\\w*"),
        "monstrum" to slova("monstr\\w*", "monster\\w*", "demon\\w*", "prisera", "prisery", "priseru", "priserou", "drak\\w*", "dragon\\w*",
            "zombie\\w*", "upir\\w*", "vampir\\w*", "cert", "certa", "certem", "certik\\w*", "devil\\w*", "creature"),
        "skritek" to slova("skritek", "skritk\\w*", "trpaslik\\w*", "elf\\w*", "gnome\\w*", "goblin\\w*", "vila", "vily", "fairy"),
        "mimozemstan" to slova("mimozem\\w*", "alien\\w*", "ufon\\w*"),
        "zvire" to slova("pes", "psa", "psem", "pejsek", "pejska", "kocka", "kocku", "kocour", "kocoura", "kote", "kotatko", "dog", "puppy",
            "cat", "kitten", "liska", "zajic", "medved\\w*", "vlk", "papousek", "parrot", "bear", "wolf", "fox", "rabbit", "kralik", "mys", "mouse"),
        "kral" to slova("kral", "krale", "kralem", "kralovna", "kralovny", "king", "queen", "princ\\w*", "cisar\\w*", "emperor"),
    )

    val CHARAKTERNI = setOf("carodejnice", "obr", "robot", "duch", "pirat", "monstrum", "skritek", "mimozemstan", "zvire")

    private val BARVA: List<Pair<String, Regex>> = listOf(
        "hluboky" to slova("deep\\w*", "low", "lower", "bass", "baritone", "dark", "hlubok\\w*", "nizk\\w*", "bas", "basem", "baryton\\w*"),
        "vysoky" to slova("high", "higher", "high-pitched", "light", "thin", "soprano", "vysok\\w*", "tenk\\w*", "soprán", "spran"),
        "chraplavy" to slova("raspy", "husky", "gravelly", "hoarse", "rough", "gruff", "croaky", "cracked", "chraplav\\w*", "zastren\\w*", "drsn\\w*",
            "skrehotav\\w*", "praskav\\w*"),
        "zvonivy" to slova("ringing", "bright", "crisp", "clear", "squeaky", "shrill", "zvoniv\\w*", "jasn\\w*", "piskav\\w*"),
        "septavy" to slova("whisper\\w*", "breathy", "septa\\w*", "sept", "sepot\\w*", "sepotem"),
        "jemny" to slova("soft", "gentle", "quiet", "tender", "jemn\\w*", "tich\\w*", "nezn\\w*", "mekk\\w*"),
        "vrely" to slova("warm", "kind", "friendly", "vrel\\w*", "laskav\\w*", "hrej\\w*", "prateln\\w*", "mily", "mila", "milym", "milou"),
        "klidny" to slova("calm", "steady", "measured", "relaxed", "klidn\\w*", "rozvazn\\w*", "vyrovnan\\w*", "neutraln\\w*"),
        "energicky" to slova("lively", "cheerful", "energetic", "bubbly", "excited", "upbeat", "energ\\w*", "zivy", "ziva", "zive", "zivym", "zivou",
            "vesel\\w*", "nadsen\\w*", "temperament\\w*"),
        "prisny" to slova("stern", "firm", "strict", "authoritative", "commanding", "sharp", "prisn\\w*", "rozhodn\\w*", "autoritativ\\w*", "velitelsk\\w*",
            "ostr\\w*"),
        "silny" to slova("booming", "resonant", "loud", "powerful", "strong", "hromov\\w*", "silny", "silnym", "silnou", "zvucn\\w*", "mohutn\\w*", "rezonu\\w*"),
        "smyslny" to slova("sultry", "sensual", "smoky", "seductive", "velvety", "smysln\\w*", "svudn\\w*", "sametov\\w*", "sexy"),
        "hrozivy" to slova("menacing", "sinister", "growling", "threatening", "eerie", "creepy", "hroziv\\w*", "desiv\\w*", "vrciv\\w*", "zlovestn\\w*",
            "strasideln\\w*", "temn\\w*"),
        "nosovy" to slova("nasal", "nosov\\w*", "fanav\\w*"),
    )

    private val ZVLASTNI_BARVA = setOf("septavy", "smyslny", "hrozivy")

    private val OPAKY = listOf("hluboky" to "vysoky", "hluboky" to "zvonivy", "jemny" to "silny", "klidny" to "energicky", "septavy" to "silny")

    private val SENIOR_SLOVA = slova("deda", "dedecek", "dedy", "dedo", "babicka", "babi", "babicko", "starec", "starenka", "duchodce\\w*",
        "grandpa", "grandfather", "grandma", "grandmother", "elderly", "old")
    private val DITE_SLOVA = slova("holcicka", "holcicko", "chlapecek", "chlapec", "dite", "miminko", "batole", "vnoucek", "child", "kid", "little boy", "little girl")
    private val GENERICKA = Regex("""^(s\d+|muz( \d+)?|zena( \d+)?|mluvci( \d+)?|hlas|vsichni|oba|obe|speaker( \d+)?|man|woman|host|dav)$""")

    data class Film(val zanr: String?, val detske: Boolean = false)

    const val POHADKA = "pohadka"
    const val KOMEDIE = "komedie"
    const val HOROR = "horor"
    const val REKLAMA = "reklama"
    const val DOKUMENT = "dokument"
    const val DRAMA = "drama"
    const val SCIFI = "scifi"
    const val AKCE = "akce"

    private val ZANRY: List<Pair<String, Regex>> = listOf(
        REKLAMA to slova("reklam\\w*", "spot\\w*", "slogan\\w*", "logo", "vyzva", "sleva", "slevy", "slevou", "nabidk\\w*", "kupte", "objednejte",
            "eshop\\w*", "packshot", "commercial", "advert\\w*", "tvc", "brand\\w*", "kc", "jingle"),
        POHADKA to slova("pohad\\w*", "fairy ?tale\\w*", "fairytale", "bylo nebylo", "once upon", "kouzeln\\w*", "carodej\\w*", "princezn\\w*", "princ",
            "kralovstvi", "drak\\w*", "skritek", "skritk\\w*", "vila", "vily", "bedtime", "whimsical", "magical", "celesta", "lullaby", "uspavank\\w*"),
        HOROR to slova("horor\\w*", "horror", "strasidel\\w*", "strasidl\\w*", "duch", "ducha", "prizrak\\w*", "upir\\w*", "zombie\\w*", "krvav\\w*",
            "desiv\\w*", "hruz\\w*", "creepy", "eerie", "ominous", "sinister", "haunted", "dread", "drones?"),
        SCIFI to slova("sci-?fi", "vesmir\\w*", "raket\\w*", "robot\\w*", "android\\w*", "mimozem\\w*", "planet\\w*", "mars\\w*", "futur\\w*",
            "budoucnost\\w*", "kosmick\\w*", "space\\w*", "spaceship", "alien\\w*", "cyberpunk", "synth\\w*", "hvezdn\\w*"),
        DOKUMENT to slova("dokument\\w*", "documentary", "reportaz\\w*", "minidokument\\w*", "interview", "narrated"),
        AKCE to slova("akcni film", "akcni scen\\w*", "honick\\w*", "prestrelk\\w*", "vybuch\\w*", "bitv\\w*", "souboj\\w*", "pronasled\\w*",
            "action", "chase", "explosion\\w*", "fight\\w*", "epic", "driving drums", "heist"),
        KOMEDIE to slova("komedi\\w*", "komick\\w*", "vtipn\\w*", "humor\\w*", "legrac\\w*", "skec\\w*", "parodi\\w*", "satir\\w*", "comedy",
            "comedic", "funny", "playful", "quirky", "goofy", "slapstick"),
        DRAMA to slova("drama\\w*", "dramat\\w*", "smutek", "smutn\\w*", "slz\\w*", "plac", "place", "placu", "placici", "rozplak\\w*", "pohreb\\w*", "rozchod\\w*",
            "nemocnic\\w*", "emotional", "melanchol\\w*","tragic\\w*", "somber", "poignant", "tender piano"),
    )
    private val DETSKE = slova("pro deti", "detsk\\w* (porad|film|pohad\\w*|serial|publikum)", "for children", "for kids", "kids",
        "uspavank\\w*", "vecernicek")

    fun rozborFilmu(kontext: String): Film {
        val t = n(kontext)
        if (t.isBlank()) return Film(null)
        val zasahy = ZANRY.map { (z, r) -> z to r.findAll(t).count() }
        val nej = zasahy.maxOf { it.second }
        val zanr = if (nej == 0) null else zasahy.first { it.second == nej }.first
        return Film(zanr, zanr == POHADKA || DETSKE.containsMatchIn(t))
    }

    const val HRDINA = "hrdina"
    const val PADOUCH = "padouch"
    const val KOMIK = "komik"
    const val AUTORITA = "autorita"
    const val RODIC = "rodic"
    const val PRARODIC = "prarodic"
    const val DITE = "dite"

    private val PADOUCH_SLOVA = slova("padouch\\w*", "zly", "zla", "zle", "zleho", "zlou", "zlocin\\w*", "zlodej\\w*", "lupic\\w*", "bandit\\w*", "vrah\\w*",
        "zradc\\w*", "tyran\\w*", "mafi\\w*", "unosc\\w*", "villain\\w*", "evil", "thief", "robber", "killer", "kidnapper", "darebak\\w*")
    private val KOMIK_SLOVA = slova("komick\\w*", "vtipal\\w*", "sasek", "saska", "klaun\\w*", "legracn\\w*", "popleta", "nesika", "nemehlo", "sibal\\w*",
        "comic", "clown\\w*", "goofy", "clumsy", "joker")
    private val AUTORITA_SLOVA = slova("sef", "sefova", "reditel\\w*", "ucitel\\w*", "policist\\w*", "strazn\\w*", "strazmistr\\w*", "lekar\\w*",
        "doktor\\w*", "mudr", "velitel\\w*", "kapitan\\w*", "general\\w*", "kral", "kralovna", "prezident\\w*", "starost\\w*", "trener\\w*", "soudce",
        "soudkyne", "profesor\\w*", "vedouci", "boss", "teacher", "officer", "chief", "detektiv\\w*", "inspektor\\w*")
    private val RODIC_SLOVA = slova("mama", "mamka", "maminka", "matka", "tata", "tatka", "tatinek", "otec", "mother", "father", "mom", "mum", "dad")
    private val PRARODIC_SLOVA = slova("deda", "dedecek", "babicka", "babi", "grandma", "grandpa", "grandmother", "grandfather")

    fun archetypy(postavy: List<Postava>, film: Film): Map<String, String?> {
        val hraci = postavy.filter { !jeVypravecP(it) }
        val nejvic = hraci.maxOfOrNull { it.replik } ?: 0
        val hlavni = hraci.filter { it.replik == nejvic }.singleOrNull()?.jmeno?.takeIf { hraci.size >= 2 }
        return postavy.associate { p ->
            val jm = n(p.jmeno)
            val zacatek = n(p.vzhled).split(',', ';', '.').first()
            val text = "$jm ${n(p.vzhled)} ${n(p.popis)}"
            val role = tagy(ROLE, "$jm ${n(p.popis)} $zacatek")
            val a = when {
                jeVypravecP(p) -> VYPRAVEC
                PADOUCH_SLOVA.containsMatchIn(text) -> PADOUCH
                film.zanr in setOf(POHADKA, HOROR, SCIFI) && role.any { it in setOf("carodejnice", "monstrum", "duch") } -> PADOUCH
                KOMIK_SLOVA.containsMatchIn(text) -> KOMIK
                PRARODIC_SLOVA.containsMatchIn(jm) -> PRARODIC
                RODIC_SLOVA.containsMatchIn(jm) -> RODIC
                AUTORITA_SLOVA.containsMatchIn(jm) || AUTORITA_SLOVA.containsMatchIn(zacatek) -> AUTORITA
                pozadavek(p).vek == "dite" -> DITE
                p.jmeno == hlavni -> HRDINA
                else -> null
            }
            p.jmeno to a
        }
    }

    private fun jeVypravecP(p: Postava) = SbFilmPrepis.jeVypravec(p.jmeno) || n(p.jmeno).startsWith("vypravec")

    private val PRANI_ARCHETYPU = mapOf(
        PADOUCH to setOf("hluboky", "chraplavy", "hrozivy", "prisny"),
        HRDINA to setOf("vrely", "zvonivy", "energicky"),
        KOMIK to setOf("energicky", "vysoky", "nosovy"),
        AUTORITA to setOf("prisny", "klidny", "hluboky", "silny"),
        RODIC to setOf("vrely", "klidny"),
        PRARODIC to setOf("vrely", "jemny"),
    )

    private val PRANI_ZANRU_VYPRAVEC = mapOf(
        POHADKA to setOf("vrely", "jemny"), HOROR to setOf("hrozivy", "septavy"), REKLAMA to setOf(HLASATEL, "energicky", "zvonivy"),
        DOKUMENT to setOf("klidny", "hluboky"), KOMEDIE to setOf("energicky", "vrely"), DRAMA to setOf("klidny", "jemny"),
        SCIFI to setOf("klidny", "hluboky"), AKCE to setOf("silny", "hluboky"),
    )
    private val PRANI_ZANRU_POSTAVY = mapOf(
        POHADKA to setOf("vrely", "energicky"), KOMEDIE to setOf("energicky"), REKLAMA to setOf("zvonivy", "energicky"),
        DOKUMENT to setOf("klidny"), DRAMA to setOf("klidny"), AKCE to setOf("silny"),
    )

    private val STITEK_ZANRU = mapOf(POHADKA to "pohádka", KOMEDIE to "komedie", HOROR to "horor", REKLAMA to "reklama",
        DOKUMENT to "dokument", DRAMA to "drama", SCIFI to "sci-fi", AKCE to "akce")
    private val STITEK_ARCHETYPU = mapOf(VYPRAVEC to "vypravěč", HRDINA to "hrdina", PADOUCH to "padouch", KOMIK to "komik",
        AUTORITA to "autorita", RODIC to "rodič", PRARODIC to "prarodič")
    private val STITEK_ROLE = mapOf("carodejnice" to "čarodějnice", "obr" to "obr", "robot" to "robot", "duch" to "duch", "pirat" to "pirát",
        "monstrum" to "monstrum", "skritek" to "skřítek", "mimozemstan" to "mimozemšťan", "zvire" to "zvíře")

    fun stitky(v: Vstup): Map<String, List<String>> {
        val film = rozborFilmu(v.kontext)
        val arch = archetypy(v.postavy, film)
        return v.postavy.associate { p ->
            val r = pozadavek(p, v.kontext, arch[p.jmeno], film)
            val vekRod = when (r.vek) {
                "dite" -> when (r.zena) { true -> "dívka"; false -> "chlapec"; null -> "dítě" }
                "mlady" -> when (r.zena) { true -> "mladá žena"; false -> "mladý muž"; null -> null }
                "senior" -> when (r.zena) { true -> "starší žena"; false -> "starší muž"; null -> null }
                else -> when (r.zena) { true -> "žena"; false -> "muž"; null -> null }
            }
            p.jmeno to listOfNotNull(
                film.zanr?.let(STITEK_ZANRU::get),
                r.role.firstNotNullOfOrNull { STITEK_ROLE[it] },
                arch[p.jmeno]?.let(STITEK_ARCHETYPU::get),
                vekRod,
            ).distinct()
        }
    }

    fun pozadavek(p: Postava, kontext: String = "", archetyp: String? = null, film: Film = rozborFilmu(kontext)): Pozadavek {
        val jm = n(p.jmeno)
        val popis = n(p.popis)
        val vzhled = n(p.vzhled)

        val vse = "$jm $popis " + vzhled.split(',', ';', '.').first()
        val vypravec = SbFilmPrepis.jeVypravec(p.jmeno) || jm.startsWith("vypravec") || Regex("""\bnarrator\b""").containsMatchIn(popis)
        val zena0 = if (MUZSKE_NA_A.containsMatchIn(jm)) false else rodZPopisu(popis) ?: rodCesky(vzhled) ?: when {
            vypravec -> if (Regex("""vypravecka|hlasatelka|pruvodkyne""").containsMatchIn(jm)) true else null
            else -> SbScenar.zena(p.jmeno, p.vzhled)
        }
        val let = Regex("""of about (\d{1,3})""").find(popis)?.groupValues?.get(1)?.toInt() ?: SbScenar.vek(popis) ?: SbScenar.vek(p.vzhled)
        val vek = vekZPopisu(popis) ?: let?.let(HlasyKategorie::pasmoVeku) ?: when {
            DITE_SLOVA.containsMatchIn(jm) -> "dite"
            SENIOR_SLOVA.containsMatchIn(jm) -> "senior"
            else -> vekCesky(jm) ?: vekCesky(vzhled)
        }

        val vekSlaby = if (vek != null) null
            else if (Regex("""(icek|inka|anek|ousek|uska)$""").containsMatchIn(jm.trim()) && !Regex("""maminka|mamka""").containsMatchIn(jm)) "dite"
            else "dospely"
        val role = tagy(ROLE, vse).toMutableSet()
        if (vypravec) role += VYPRAVEC

        val vlastniVzhled = vzhled.takeIf { "hlas" in it || "voice" in it }.orEmpty() + " " + n(SbScenar.barvaHlasu(p.vzhled).orEmpty())
        val barvaPopisu = Regex("""with an? (.+?) voice""").find(popis)?.groupValues?.get(1)?.trim()
        val synteticka = barvaPopisu != null && barvaPopisu in SYNTETICKE
        val barva = tagy(BARVA, vlastniVzhled) + if (synteticka) emptySet() else tagy(BARVA, popis)
        val slaba = if (synteticka) tagy(BARVA, popis) else emptySet()

        val zena = if (role.any { it in CHARAKTERNI && it != "zvire" } && synteticka && rodCesky(vzhled) == null && rodCesky(jm) == null) null else zena0
        val zanrPrani = film.zanr?.let { (if (vypravec) PRANI_ZANRU_VYPRAVEC else PRANI_ZANRU_POSTAVY)[it] }.orEmpty()
        val prani = zanrPrani + PRANI_ARCHETYPU[archetyp].orEmpty() + slaba
        return Pozadavek(zena, vek, role, barva, prani - barva, vypravec, let, vekSlaby, archetyp, film)
    }

    private val MUZSKE_NA_A = Regex("""(?<![a-z])(bandita|kolega|sluha|predseda|vevoda|hrdina|starosta|zbojnik|kapitan|tata|deda|strejda|pan)(?![a-z])""")

    private val SYNTETICKE = setOf(
        "warm, natural, medium-pitched", "deep, resonant", "bright, clear tenor", "slightly husky, gravelly",
        "smooth, calm baritone", "light, slightly nasal", "rough, low", "soft, gentle", "bright, clear", "low, smoky",
        "crisp, energetic", "light, airy", "slightly husky", "soft, gentle, slightly husky", "warm, mature",
        "light, high child's", "light, youthful", "warm, clear", "calm, deep",
    )

    private fun rodCesky(t: String): Boolean? = when {
        Regex("""(?<![a-z])(zensk\w*|zena|zeny|vypravecka|divk\w*|holk\w*)(?![a-z])""").containsMatchIn(t) -> true
        Regex("""(?<![a-z])(muzsk\w*|muz|muze|chlap\w*|kluk\w*)(?![a-z])""").containsMatchIn(t) -> false
        else -> null
    }

    private fun vekCesky(t: String): String? = when {

        Regex("""(?<![a-z])(dite|ditete|batole|miminko)(?![a-z])""").containsMatchIn(t) -> "dite"
        Regex("""(?<![a-z])(star[yae]|starsi|postarsi|duchod\w*|stareck\w*)(?![a-z])""").containsMatchIn(t) -> "senior"
        Regex("""(?<![a-z])(mlad\w*|dospivajic\w*|student\w*)(?![a-z])""").containsMatchIn(t) -> "mlady"
        else -> null
    }

    private fun rodZPopisu(popis: String): Boolean? {
        val m = Regex("""(?<![a-z])(woman|girl|lady|female|her|she|mother|grandma|grandmother|man|boy|male|his|he|father|grandpa|grandfather)(?![a-z])""")
            .find(popis) ?: return null
        return m.groupValues[1] in setOf("woman", "girl", "lady", "female", "her", "she", "mother", "grandma", "grandmother")
    }

    private val DESITKY = mapOf("twenties" to 25, "thirties" to 35, "forties" to 45, "fifties" to 55, "sixties" to 65, "seventies" to 75, "eighties" to 85)

    private fun vekZPopisu(popis: String): String? {
        Regex("""of about (\d{1,3})""").find(popis)?.let { return HlasyKategorie.pasmoVeku(it.groupValues[1].toInt()) }
        Regex("""(?:early|mid-?|late)?\s*(\d)0s""").find(popis)?.let { return HlasyKategorie.pasmoVeku(it.groupValues[1].toInt() * 10 + 5) }

        SbScenar.vek(popis)?.let { return HlasyKategorie.pasmoVeku(it) }

        DESITKY.entries.firstOrNull { popis.contains(it.key) }?.let { return HlasyKategorie.pasmoVeku(it.value) }
        return when {
            Regex("""\b(child|child's|kid)\b""").containsMatchIn(popis) -> "dite"
            Regex("""\b(teenage|teen|teenager|youthful)\b""").containsMatchIn(popis) -> "mlady"
            Regex("""\b(elderly|old|senior|aged)\b""").containsMatchIn(popis) -> "senior"
            Regex("""\byoung\b""").containsMatchIn(popis) -> "mlady"
            else -> null
        }
    }

    fun profil(v: Voice): Profil {

        val k = HlasyKategorie.zakladni(v)
        val o = v.obsazeni

        val popis = n(v.description).split(Regex("""\b(zdroj|source|vzorek z|licence|license)\b""")).first()
        val text = n(v.name).replace('_', ' ') + " " + popis
        val role = (o?.role?.map(::n)?.toSet().orEmpty()) + tagy(ROLE, text)
        var barva = (o?.barva?.map(::n)?.toSet().orEmpty()) + tagy(BARVA, text)
        val f0 = o?.f0Hz ?: Regex("""f0\s*~?\s*(\d{2,3})\s*hz""").find(n(v.description))?.groupValues?.get(1)?.toDouble()
        val zena = when (k.pohlavi) { "zena" -> true; "muz" -> false; else -> null }
        when (o?.vyska) {
            "nizka" -> barva = barva + "hluboky"
            "vysoka" -> barva = barva + "vysoky"
        }
        val auto = when (o?.auto) {
            "ano" -> Auto.ANO
            "jmenem" -> Auto.JMENEM
            "nikdy" -> Auto.NIKDY
            else -> autoPodleTypu(k.typ, v.description)
        }
        val nazevTokeny = tokeny(v.name)
        val zPopisu = Regex("""\(([^,)]+)""").find(v.description)?.groupValues?.get(1)?.trim().orEmpty()
            .takeIf { c -> c.split(Regex("""\s+""")).let { w -> w.size >= 2 && w.all { it.firstOrNull()?.isUpperCase() == true } } }
            ?.let(::tokeny)
        val celaJmena = listOfNotNull(o?.celeJmeno?.takeIf { it.isNotBlank() }?.let(::tokeny), zPopisu, nazevTokeny)
            .map { j -> j.filter { it.length > 1 } }.filter { it.size >= 2 }.distinct()
        val let = Regex("""(\d{1,2})\s*let""").find(n(v.name) + " " + popis)?.groupValues?.get(1)?.toIntOrNull()
        return Profil(v.id, zena, k.vek.ifEmpty { null }, k.jazyk, k.typ, auto, role, barva, f0, nazevTokeny, celaJmena, let)
    }

    private val VEREJNA = Regex("""(?i)(politi[kc]|historick|podnikatel|youtube|zdroj:)""")

    fun autoPodleTypu(typ: String, popis: String): Auto = when (typ) {
        HlasyKategorie.TYP_OBECNY, HlasyKategorie.TYP_POSTAVA, HlasyKategorie.TYP_PRESET -> Auto.ANO
        HlasyKategorie.TYP_OSOBA -> if (VEREJNA.containsMatchIn(popis)) Auto.JMENEM else Auto.NIKDY
        else -> Auto.NIKDY
    }

    private val VEKY = listOf("dite", "mlady", "dospely", "senior")

    fun splnuje(r: Pozadavek, h: Profil): Boolean =
        !(r.zena != null && h.zena != null && r.zena != h.zena && r.vek != "dite") && vekBody(r, h) > -100

    private fun vekBody(r: Pozadavek, h: Profil): Int {

        val rv = r.vek ?: return if (h.vek == "dite") (if (r.vekSlaby == "dite") -20 else -100) else 0
        val hv = h.vek ?: return if (rv == "dite") -80 else 0
        if (rv == hv) return 30
        if (rv == "dite") return when {
            hv == "mlady" -> -10
            hv == "dospely" && h.vysokaZena -> -40
            else -> -150
        }
        if (hv == "dite") return if (rv == "mlady") -60 else -150
        return if (abs(VEKY.indexOf(rv) - VEKY.indexOf(hv)) == 1) 5 else -40
    }

    fun skore(r: Pozadavek, h: Profil, jazyk: String): Int {
        var b = 0
        b += when {
            r.zena == null -> 0
            h.zena == null -> -8
            r.zena == h.zena -> 40
            r.vek == "dite" -> -30
            else -> -200
        }
        b += vekBody(r, h)
        if (r.vek == null && r.vekSlaby != null && h.vek != null) b += when {
            h.vek == r.vekSlaby -> 15
            abs(VEKY.indexOf(h.vek) - VEKY.indexOf(r.vekSlaby)) == 1 -> 5
            else -> 0
        }
        if (r.let != null && h.let != null) b += when (abs(r.let - h.let)) { in 0..3 -> 8; in 4..7 -> 4; else -> 0 }

        if (r.let != null && r.let >= 20 && h.let != null && h.let < 18) b -= 30
        val spolecne = r.role.intersect(h.role)
        if (spolecne.isNotEmpty()) b += (if (spolecne.any { it in CHARAKTERNI }) 70 else 45) + 10 * (spolecne.size - 1)
        else if (r.vypravec && HLASATEL in h.role) b += 25
        val chceCharakter = r.role.any { it in CHARAKTERNI }

        val padouchSCharakterem = r.archetyp == PADOUCH && r.film.zanr in setOf(POHADKA, HOROR, SCIFI) &&
            h.role.any { it in setOf("monstrum", "carodejnice", "duch", "mimozemstan", "robot") }
        if (!chceCharakter && h.charakterni) b -= if (padouchSCharakterem) 10 else 35

        if (r.archetyp == RODIC && r.vek != "mlady" && h.vek == "mlady") b -= 25

        if (r.film.detske && "smyslny" in h.barva) b -= 30
        if (r.film.detske && "hrozivy" in h.barva && r.archetyp != PADOUCH) b -= 10

        if (chceCharakter && spolecne.none { it in CHARAKTERNI }) b -= if (h.charakterni) 30 else 10

        val zvlastni = h.barva.filter { it in ZVLASTNI_BARVA } - r.barva - r.barvaPrani
        if (zvlastni.isNotEmpty()) b -= 15
        if ("velitel" in h.role && "velitel" !in r.role && "prisny" !in r.barva) b -= 10

        if (!r.vypravec && HLASATEL !in r.role && (VYPRAVEC in h.role || HLASATEL in h.role)) b -= 5
        if (r.vypravec && HLASATEL in r.barvaPrani && HLASATEL in h.role) b += 15
        b += 10 * minOf(3, r.barva.intersect(h.barva).size)
        b += 5 * minOf(3, r.barvaPrani.intersect(h.barva).size)
        b -= 15 * OPAKY.count { (a, c) -> (a in r.barva && c in h.barva) || (c in r.barva && a in h.barva) }
        val f0 = h.f0
        if (f0 != null && h.zena != null) {
            val nizko = if (h.zena) f0 < 185 else f0 < 110
            val vysoko = if (h.zena) f0 > 215 else f0 > 140
            if ("hluboky" in r.barva) b += if (nizko) 10 else if (vysoko) -10 else 0
            if ("vysoky" in r.barva) b += if (vysoko) 10 else if (nizko) -10 else 0
        }
        if (h.jazyk.isEmpty()) b -= 20 else if (h.jazyk != jazyk) b -= 60
        return b
    }

    fun kontrast(h: Profil, o: Profil, spolu: Boolean): Int = kontrast(h, o, if (spolu) 1.0 else 0.5)

    fun kontrast(h: Profil, o: Profil, vaha: Double): Int {
        if (h.id == o.id) return -1000
        if (h.zena == null || o.zena == null || h.zena != o.zena) return 0
        val f1 = h.f0
        val f2 = o.f0
        val trest = if (f1 != null && f2 != null) {
            val pt = abs(12 * ln(f1 / f2) / ln(2.0))
            when { pt < 2.0 -> 30; pt < 3.5 -> 12; else -> 0 }
        } else if (h.vek == o.vek && h.barva == o.barva) 15 else 0
        return -(trest * vaha).toInt()
    }

    fun obsad(v: Vstup): Map<String, String> {
        val profily = v.hlasy.associate { it.id to profil(it) }
        val jazyk = v.jazyk ?: "cs"
        val seed = seedFilmu(v)
        val obsazeno = linkedMapOf<String, Profil?>()

        v.pevne.forEach { (jm, id) -> obsazeno[jm] = profily[id] }
        val vysledek = linkedMapOf<String, String>()
        val poradi = v.postavy.filter { p -> v.pevne.keys.none { it.equals(p.jmeno, ignoreCase = true) } }
            .sortedWith(compareByDescending<Postava> { it.replik }.thenBy { n(it.jmeno) })
        val film = rozborFilmu(v.kontext)
        val arch = archetypy(v.postavy, film)
        val pozadavky = poradi.associate { it.jmeno to pozadavek(it, v.kontext, arch[it.jmeno], film) }

        poradi.forEach { p ->
            val id = v.ponechat.entries.firstOrNull { it.key.equals(p.jmeno, ignoreCase = true) }?.value ?: return@forEach
            val h = profily[id] ?: return@forEach
            val r = pozadavky.getValue(p.jmeno)
            val smi = h.auto == Auto.ANO || (h.auto == Auto.JMENEM && shodaJmena(p.jmeno, h, v.kontext) > 0)
            val uzMa = obsazeno.values.any { it?.id == id }
            if (smi && !uzMa && splnuje(r, h)) { obsazeno[p.jmeno] = h; vysledek[p.jmeno] = id }
        }

        poradi.filter { it.jmeno !in vysledek }.forEach { p ->
            if (jmenovana(p, profily.values, seed, v.kontext) != null) return@forEach
            val h = zPameti(p, pozadavky.getValue(p.jmeno), v, profily, obsazeno) ?: return@forEach
            obsazeno[p.jmeno] = h; vysledek[p.jmeno] = h.id
        }
        poradi.filter { it.jmeno !in vysledek }.forEach { p ->
            val h = stejneJmeno(p.jmeno, pozadavky.getValue(p.jmeno), profily.values, jazyk) ?: return@forEach
            if (obsazeno.values.none { it?.id == h.id }) { obsazeno[p.jmeno] = h; vysledek[p.jmeno] = h.id }
        }

        poradi.filter { it.jmeno !in vysledek }.forEach { p ->
            val r = pozadavky.getValue(p.jmeno)
            val volba = jmenovana(p, profily.values, seed, v.kontext)
                ?: zPameti(p, r, v, profily, obsazeno)
                ?: poradiKandidatu(p, r, profily.values, obsazeno, v, jazyk, seed, arch).firstOrNull()
            if (volba != null) { obsazeno[p.jmeno] = volba; vysledek[p.jmeno] = volba.id }
        }
        return vysledek
    }

    fun kandidati(v: Vstup, jmeno: String, ostatni: Map<String, String>): List<String> {
        val p = v.postavy.firstOrNull { it.jmeno.equals(jmeno, ignoreCase = true) } ?: Postava(jmeno)
        val profily = v.hlasy.associate { it.id to profil(it) }
        val film = rozborFilmu(v.kontext)
        val arch = archetypy(v.postavy, film)
        val r = pozadavek(p, v.kontext, arch[p.jmeno], film)
        val obsazeno = linkedMapOf<String, Profil?>()
        ostatni.filterKeys { !it.equals(jmeno, ignoreCase = true) }.forEach { (jm, id) -> obsazeno[jm] = profily[id] }
        val jmenem = listOfNotNull(stejneJmeno(p.jmeno, r, profily.values, v.jazyk ?: "cs")?.id) +
            profily.values.filter { it.auto == Auto.JMENEM && shodaJmena(p.jmeno, it, v.kontext) > 0 }.map { it.id }
        val dalsi = poradiKandidatu(p, r, profily.values, obsazeno, v, v.jazyk ?: "cs", seedFilmu(v), arch)
            .filter { h -> splnuje(r, h) && obsazeno.values.none { it?.id == h.id } }.map { it.id }
        return (jmenem + dalsi).distinct()
    }

    private fun poradiKandidatu(
        p: Postava, r: Pozadavek, profily: Collection<Profil>, obsazeno: Map<String, Profil?>,
        v: Vstup, jazyk: String, seed: Long, arch: Map<String, String?> = emptyMap(),
    ): List<Profil> = profily.filter { it.auto == Auto.ANO }
        .map { h ->
            val k = obsazeno.entries.sumOf { (jm, o) -> if (o == null) 0 else kontrast(h, o, vahaKontrastu(v, p.jmeno, jm, arch)) }
            h to (skore(r, h, jazyk) + k) + nahoda(seed, p.jmeno, h.id)
        }
        .sortedWith(compareByDescending<Pair<Profil, Double>> { it.second }.thenBy { it.first.id })
        .map { it.first }

    fun stejneJmeno(jmeno: String, profily: Collection<Profil>): Profil? {
        val k = klicPameti(jmeno) ?: return null
        return profily.filter { it.auto == Auto.ANO && it.nazevTokeny.joinToString(" ") == k }.minByOrNull { it.id }
    }

    fun stejneJmeno(jmeno: String, r: Pozadavek, profily: Collection<Profil>, jazyk: String): Profil? {
        val k = klicPameti(jmeno) ?: return null
        return profily.filter {
            it.auto == Auto.ANO && it.nazevTokeny.joinToString(" ") == k && splnuje(r, it) && (it.jazyk.isEmpty() || it.jazyk == jazyk)
        }.minByOrNull { it.id }
    }

    private fun jmenovana(p: Postava, profily: Collection<Profil>, seed: Long, kontext: String = ""): Profil? =

        profily.filter { it.auto == Auto.JMENEM && vekBody(pozadavek(p, kontext), it) > -100 }
            .map { it to shodaJmena(p.jmeno, it, kontext) }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<Profil, Int>> { it.second }.thenBy { nahoda(seed, p.jmeno, it.first.id) })
            ?.first

    fun shodaJmena(jmeno: String, h: Profil, kontext: String = ""): Int {
        val t = tokeny(jmeno)
        if (t.isEmpty()) return 0
        val text = tokeny(kontext)
        return h.celaJmena.filter { cele ->
            obsahujeSouvisle(t, cele) ||
                (cele.any { c -> t.any { shodaTvaru(it, c) } } && obsahujeSouvisle(text, cele))
        }.maxOfOrNull { it.size } ?: 0
    }

    private fun obsahujeSouvisle(text: List<String>, jmeno: List<String>): Boolean =
        jmeno.isNotEmpty() && (0..text.size - jmeno.size).any { i -> jmeno.indices.all { k -> shodaTvaru(text[i + k], jmeno[k]) } }

    fun shodaTvaru(slovo: String, zaklad: String): Boolean {
        if (slovo == zaklad) return true
        if (zaklad.length < 3 || slovo.length < 3) return false
        val spolecny = slovo.zip(zaklad).takeWhile { (a, b) -> a == b }.size
        return spolecny >= maxOf(3, zaklad.length - 2) && slovo.length in (zaklad.length - 2)..(zaklad.length + 3)
    }

    private fun zPameti(p: Postava, r: Pozadavek, v: Vstup, profily: Map<String, Profil>, obsazeno: Map<String, Profil?>): Profil? {
        val klic = klicPameti(p.jmeno) ?: return null
        val z = v.pamet[klic] ?: return null
        val h = profily[z.hlasId] ?: return null

        if (!z.rucne && h.auto != Auto.ANO) return null
        if (!splnuje(r, h) || obsazeno.values.any { it?.id == h.id }) return null
        return h
    }

    fun klicPameti(jmeno: String): String? {
        val k = tokeny(jmeno).joinToString(" ")
        return k.takeIf { it.isNotEmpty() && !GENERICKA.matches(it) }
    }

    private fun vahaKontrastu(v: Vstup, a: String, b: String, arch: Map<String, String?>): Double {
        val x = arch.entries.firstOrNull { it.key.equals(a, ignoreCase = true) }?.value
        val y = arch.entries.firstOrNull { it.key.equals(b, ignoreCase = true) }?.value
        return when {
            setOf(x, y) == setOf(HRDINA, PADOUCH) -> 1.5

            x == VYPRAVEC || y == VYPRAVEC || SbFilmPrepis.jeVypravec(a) || SbFilmPrepis.jeVypravec(b) -> 1.0
            jsouSpolu(v, a, b) -> 1.0
            else -> 0.5
        }
    }

    private fun jsouSpolu(v: Vstup, a: String, b: String): Boolean {
        if (v.spolu.isEmpty()) return true
        val x = n(a).trim()
        val y = n(b).trim()
        return (if (x < y) x to y else y to x) in v.spolu
    }

    fun dvojice(skupiny: List<Collection<String>>): Set<Pair<String, String>> = skupiny.flatMap { g ->
        val m = g.map { n(it).trim() }.distinct().sorted()
        m.indices.flatMap { i -> (i + 1 until m.size).map { j -> m[i] to m[j] } }
    }.toSet()

    fun pametZJson(s: String): Map<String, Pamet> = runCatching {
        val j = org.json.JSONObject(s.ifBlank { return emptyMap() })
        j.keys().asSequence().mapNotNull { k ->
            val o = j.optJSONObject(k) ?: return@mapNotNull null
            val id = o.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            k to Pamet(id, o.optBoolean("rucne", false))
        }.toMap()
    }.getOrDefault(emptyMap())

    fun pametDoJson(p: Map<String, Pamet>): String = org.json.JSONObject().also { j ->
        p.toSortedMap().forEach { (k, v) -> j.put(k, org.json.JSONObject().put("id", v.hlasId).put("rucne", v.rucne)) }
    }.toString()

    fun zapamatuj(p: Map<String, Pamet>, jmeno: String, hlasId: String, rucne: Boolean): Map<String, Pamet> {
        val k = klicPameti(jmeno) ?: return p
        val dosud = p[k]
        if (!rucne && dosud?.rucne == true) return p
        if (dosud == Pamet(hlasId, rucne)) return p
        return p + (k to Pamet(hlasId, rucne))
    }

    fun zapomen(p: Map<String, Pamet>, jmeno: String): Map<String, Pamet> =
        klicPameti(jmeno)?.let { k -> if (p[k]?.rucne == true) p - k else p } ?: p

    private fun seedFilmu(v: Vstup): Long = fnv(v.postavy.map { n(it.jmeno) }.sorted().joinToString("|"))

    private fun nahoda(seed: Long, jmeno: String, id: String): Double =
        (fnv("$seed|${n(jmeno)}|$id") ushr 11).toDouble() / (1L shl 53).toDouble()

    fun fnv(s: String): Long {
        var h = -0x340d631b7bdddcdbL
        for (b in s.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toLong() and 0xff)
            h *= 0x100000001b3L
        }
        return h
    }

    private fun n(s: String) = HlasyKategorie.norm(s)
    private fun tokeny(s: String) = n(s).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
    private fun tagy(slovnik: List<Pair<String, Regex>>, text: String): Set<String> =
        slovnik.filter { it.second.containsMatchIn(text) }.map { it.first }.toSet()

    fun kodJazyka(jazyk: String?): String? = jazyk?.let { HlasyKategorie.kodJazyka(it) }?.ifEmpty { null }
}
