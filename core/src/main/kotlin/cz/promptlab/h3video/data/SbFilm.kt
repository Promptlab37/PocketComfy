package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class SingularityVystup(val prvni: String, val stitek: String, private val popisCs: String) {
    SD540("360P", "540P", "Singularity: 360P a druhý průchod na ~540P"),
    HD("480P", "HD", "Singularity: 480P a druhý průchod na HD"),

    STRED("416P", "624P", "Singularity: 416P a druhý průchod na ~624P");

    val popis: String get() = t(popisCs)

    companion object {

        val NABIDKA = listOf(SD540, STRED, HD)
    }
}

enum class SbZdroj(private val titleCs: String) {
    STORYBOARD("Mám storyboard"),
    DEJ("Vytvořit z děje"),

    SCENAR("Storyboard + scénář");

    val title: String get() = t(titleCs)
}

enum class SbModel(private val titleCs: String) {
    TURBO("Rychlé"),
    KVALITA("Kvalitní"),
    TRIPLUSDVA("Ostřejší (dva průchody)"),

    SINGULARITY("Ostré HD");

    companion object {

        val NABIDKA: List<SbModel> = listOf(TURBO, KVALITA, TRIPLUSDVA, SINGULARITY)
    }

    val title: String get() = t(titleCs)
}

enum class SbRozliseni(val kod: String, private val titleCs: String) {
    R480("480P", "480p"),

    R540("540P", "540p"),
    R720("720P", "720p"),

    R768("768P", "768p");

    val title: String get() = t(titleCs)
}

@Immutable
data class SbPanel(
    val cislo: Int,

    val popis: String,

    val typ: String = "",

    val kamera: String = "",

    val sekundy: Double,

    val repliky: String = "",

    val podani: String = "",

    val zvuk: String = "",

    val obrazovka: Boolean = false,

    val oznaceni: String = "",

    val jeKus: Boolean = false,
    val prvniReplika: Int = 0,
)

data class SbCteni(
    val nazev: String?,
    val celkemVepsano: Double?,
    val zaberuVepsano: Int?,
    val panely: List<SbPrecteny>,

    val radku: Int? = null,
    val sloupcu: Int? = null,

    val hlasy: Map<String, String> = emptyMap(),

    val vzhled: Map<String, String> = emptyMap(),

    val hudbaStyl: String? = null,

    val kontinuita: String? = null,

    val radkyMrizky: List<Int>? = null,

    val celkemDo: Double? = null,

    val celkemPribliz: Boolean = false,
)

data class SbPrecteny(
    val cislo: Int,
    val od: Double?,
    val doS: Double?,
    val typ: String,
    val kamera: String,
    val popis: String,
    val repliky: String = "",

    val oznaceni: String = "",

    val texty: List<String> = emptyList(),
)

data class SbPlan(
    val panely: List<SbPanel>,
    val zeStoryboardu: Boolean,
    val hlasy: Map<String, String> = emptyMap(),
    val vzhled: Map<String, String> = emptyMap(),
    val hudbaStyl: String? = null,
)

data class SbUsek(val panely: List<SbPanel>) {
    val sekundy: Double get() = panely.sumOf { it.sekundy }
}

object SbFilmPlan {

    const val MAX_USEK_S = 14.0

    const val MAX_PRVNI_USEK_S = 15.0

    const val SEV_V_POKRACOVANI_S = 1.0
    const val MIN_PANEL_S = 2.0
    const val MAX_PANEL_S = 8.0

    const val MAX_CELKEM_S = 45.0
    const val MAX_PANELU = 12

    const val OTAZKA_CTENI =
        "This image is a film storyboard. Answer in plain lines only, no other text.\n" +
            "First line: TITLE: <the title printed on the sheet, or none> | TOTAL: <the total " +
            "duration printed on the sheet in seconds, or none> | SHOTS: <the number of shots " +
            "printed on the sheet, or none> | GRID: <rows>x<columns> of the shot panels | VOICES: <for " +
            "every speaker who has a line: Name = age, gender and voice in plain English words (pitch, " +
            "timbre), for example Anna = a woman in her 30s with a warm, low voice; separated by ;. Always " +
            "give a voice for every speaker, guessed from how they look> | LOOKS: <for every person and " +
            "animal who appears in more than one panel: Name = how they look in the panel where they first " +
            "appear (hair, face, body, clothing and footwear with colours for people, including glasses, beard " +
            "and unusual proportions; breed and fur colour for animals), for " +
            "example Anna = long red hair, green raincoat, black boots; Dog = golden retriever with golden fur; separated " +
            "by ;. Use the printed speaker names where there are any> | MUSIC: <a short style for " +
            "instrumental background music that fits this story: genre, mood, instruments and tempo, for " +
            "example cinematic, tense, low strings and piano, 80 BPM> | CONTINUITY: <the continuity note " +
            "printed on the sheet outside the panels (for example Kontinuita: … or Continuity: …), translated " +
            "into English, or none>\n" +
            "Then one line per numbered shot panel, in the panel order: PANEL <number> | <the time " +
            "range exactly as printed on that panel, for example 00-04s, or none> | <shot size: " +
            "wide, medium, close-up, extreme close-up, insert or detail> | <camera movement, or " +
            "static> | <what happens in the panel, at most 10 words> | <every spoken line " +
            "printed with that panel, copied word for word in its original language, as " +
            "Speaker: \"line\", separated by ; — or none>\n" +
            "Text labelled as action, plot, description, emotion, mood or a note (for example DĚJ, AKCE, " +
            "POPIS, EMOCE, ACTION, MOOD, NOTE) is not a spoken line: put it into the action field, never " +
            "into the lines. A panel with no printed line gets none; each line belongs only to the panel " +
            "it is printed in.\n" +
            "Skip boxes that are only colour, texture or environment swatches. Do not invent " +
            "panels, times or lines that are not on the sheet: if no time is printed, write none."

    private val CISLO = Regex("""\d+(?:[.,]\d+)?""")

    private val PRIBLIZNE = Regex("""(?i)~|≈|\bcca\b|\bca\.|\basi\b|\bpřibližně\b|\bpriblizne\b|\bzhruba\b|\bmax\b|\bmaximálně\b|\bnejvýš\b|\babout\b|\bapprox|\baround\b|\bup to\b|\d\s*\+""")
    private val CAS = Regex("""(\d{1,2})(?::(\d{2}(?:[.,]\d+)?))?\s*s?\s*[-–—]\s*(\d{1,2})(?::(\d{2}(?:[.,]\d+)?))?\s*s?""")

    fun precti(text: String): SbCteni {
        var nazev: String? = null
        var celkem: Double? = null
        var celkemDo: Double? = null
        var celkemPribliz = false
        var zaberu: Int? = null
        var radku: Int? = null
        var sloupcu: Int? = null
        val hlasy = linkedMapOf<String, String>()
        val vzhled = linkedMapOf<String, String>()
        var hudbaStyl: String? = null
        var kontinuita: String? = null
        var radkyMrizky: List<Int>? = null
        val panely = mutableListOf<SbPrecteny>()

        val kody = mutableListOf<String>()

        val radky = text.replace(Regex("""(?i)\s*(?=\b(?:PANEL\s*(?:\d|(?:SC|SCENE|SCÉNA|SH|SHOT|ZÁBĚR|ZÁBER|ROW|FRAME|SNÍMEK)\b)|TITLE\s*:))"""), "\n")
        radky.lines().map { it.trim().trim('*', '-', '•').trim() }.forEach { radek ->
            val velky = radek.uppercase()
            when {
                velky.startsWith("TITLE") -> {
                    radek.split("|").forEach { cast ->
                        val (k, v) = cast.split(":", limit = 2).let {
                            it[0].trim().uppercase() to it.getOrElse(1) { "" }.trim()
                        }
                        if (v.isBlank() || v.equals("none", true)) return@forEach
                        when (k) {
                            "TITLE" -> nazev = v

                            "TOTAL" -> {
                                val r = rozsah(v)
                                celkem = r?.first ?: CISLO.find(v)?.value?.replace(',', '.')?.toDoubleOrNull()
                                celkemDo = r?.second
                                celkemPribliz = r != null || PRIBLIZNE.containsMatchIn(v)
                            }
                            "SHOTS" -> zaberu = CISLO.find(v)?.value?.toIntOrNull()
                            "GRID" -> {
                                Regex("""(\d+)\s*[x×X]\s*(\d+)""").find(v)?.let {
                                    radku = it.groupValues[1].toIntOrNull()
                                    sloupcu = it.groupValues[2].toIntOrNull()
                                }
                                radkyMrizky = nepravidelnaMrizka(v)
                            }
                            "VOICES" -> v.split(";").forEach { h ->
                                val (kdo, jak) = h.split("=", limit = 2).let {
                                    it[0].trim() to it.getOrElse(1) { "" }.trim().trimEnd('.')
                                }
                                if (kdo.isNotBlank() && jak.isNotBlank() && SbFilmPrepis.jeMluvci(kdo))
                                    hlasy[SbFilmPrepis.opravMluvciho(kdo)] = jak
                            }
                            "MUSIC" -> hudbaStyl = v.trim().trimEnd('.')
                            "CONTINUITY" -> kontinuita = v.trim().trimEnd('.')
                            "LOOKS" -> v.split(";").forEach { h ->
                                val (kdo, jak) = h.split("=", limit = 2).let {
                                    it[0].trim() to it.getOrElse(1) { "" }.trim().trimEnd('.')
                                }
                                if (kdo.isNotBlank() && jak.isNotBlank() && !jak.equals("none", true))
                                    vzhled[SbFilmPrepis.opravMluvciho(kdo)] = jak
                            }
                        }
                    }
                }
                velky.startsWith("PANEL") -> {
                    val casti = radek.split("|").map { it.trim() }
                    val kod = casti[0].replaceFirst(Regex("""(?i)^PANEL"""), "").trim()
                    kody += kod

                    val cislo = if (jeKodZaberu(kod)) SbStitky.cisloZaberu(kod).first ?: 0
                    else CISLO.find(casti[0])?.value?.toIntOrNull() ?: (panely.size + 1)
                    val cas = casti.getOrNull(1)?.let { rozsah(it) }
                    panely += SbPrecteny(
                        cislo = cislo,
                        od = cas?.first, doS = cas?.second,
                        typ = casti.getOrNull(2).orEmpty().takeUnless { it.equals("none", true) }.orEmpty(),
                        kamera = casti.getOrNull(3).orEmpty().takeUnless { it.equals("none", true) }.orEmpty(),

                        popis = (if (casti.size >= 6) casti[4] else casti.drop(4).joinToString(" | "))
                            .ifBlank { casti.lastOrNull().orEmpty() },

                        repliky = if (casti.size >= 6) casti.drop(5).filterNot { SbFilmPrepis.prazdnaReplika(it) }
                            .joinToString(" | ") { SbFilmPrepis.vnitrniUvozovky(it) } else "",
                    ).let { p ->

                        val (popisBezTextu, textyPopisu) = SbFilmPrepis.oddelTexty(p.popis)
                        val (popis, vypraveni) = SbFilmPrepis.oddelVypraveni(popisBezTextu)

                        val (bezTextu, textyReplik) = SbFilmPrepis.oddelTexty(p.repliky)

                        val (repliky, dej) = SbFilmPrepis.oddelDej(bezTextu)
                        p.copy(
                            repliky = sMluvcimVUvozovkach(listOf(repliky, vypraveni).filter { it.isNotBlank() }.joinToString("; ")),
                            popis = listOf(popis, dej).filter { it.isNotBlank() }.joinToString(" "),
                            texty = (textyReplik + textyPopisu).distinct(),
                        )
                    }
                }
            }
        }
        return SbCteni(nazev, celkem, zaberu, precisluj(panely, kody, zaberu), radku, sloupcu, hlasy, vzhled, hudbaStyl, kontinuita, radkyMrizky,
            celkemDo = celkemDo, celkemPribliz = celkemPribliz)
    }

    fun jeKodZaberu(kod: String): Boolean =
        Regex("""(?<![\p{L}])\d{1,3}[A-Za-z](?![\p{L}])|\d{1,3}[./]\d{1,3}|^\s*\(\d{1,3}\)\s*$|""" +
            """(?i:(?<![\p{L}])(?:sc|scene|scéna|scena|sh|shot|záběr|zaber|záber|snímek|snimek|frame|row|escena|plano)\b[^|]{0,32}?\d)""" +
            """|^\s*[A-Z]\s*\d{1,3}\s*$""")
            .containsMatchIn(kod)

    fun precisluj(panely: List<SbPrecteny>, kody: List<String>, pocetZaberu: Int? = null): List<SbPrecteny> {
        if (kody.size != panely.size) return panely
        val cisla = panely.map { it.cislo }
        val spravnePoradi = cisla == (1..panely.size).toList()

        if (kody.none { jeKodZaberu(it) }) {
            val radaScen = panely.size >= 2 && pocetZaberu == panely.size && cisla.firstOrNull() != 1 &&
                cisla.zipWithNext().all { (a, b) -> b == a + 1 }
            if (spravnePoradi || !radaScen) return panely
            return panely.mapIndexed { i, p -> p.copy(cislo = i + 1, oznaceni = kody[i].ifBlank { p.oznaceni }) }
        }
        val jenSlovoACislo = kody.all { k -> !jeKodZaberu(k) || SbStitky.cisloZaberu(k).first != null }

        if (jenSlovoACislo && spravnePoradi)
            return panely.mapIndexed { i, p -> p.copy(oznaceni = if (jeKodZaberu(kody[i])) kody[i] else "") }
        return panely.mapIndexed { i, p -> p.copy(cislo = i + 1, oznaceni = kody[i].ifBlank { p.oznaceni }) }
    }

    fun nepravidelnaMrizka(v: String): List<Int>? {
        val dvojice = Regex("""(\d+)\s*[x×X]\s*(\d+)""").findAll(v).toList()
        if (dvojice.size < 2) return null
        val radky = dvojice.flatMap { m ->
            val r = m.groupValues[1].toIntOrNull() ?: return null
            val s = m.groupValues[2].toIntOrNull() ?: return null
            if (r !in 1..6 || s !in 1..6) return null
            List(r) { s }
        }
        return radky.takeIf { it.size in 2..8 }
    }

    fun otazkaRadku(prvni: Int, posledni: Int): String =
        "This image is one row of a film storyboard: the shot panels numbered $prvni to $posledni, " +
            "left to right. Transcribe all the text printed in the caption under each panel, exactly as " +
            "printed, letter by letter, in its original language, keeping every label before a colon " +
            "(for example a speaker's name, EMOCE, ZVUK, MOOD or SOUND) and every quotation mark. Start each " +
            "panel with a line PANEL <number>, then one line for every printed line of the caption. " +
            "Do not translate or correct anything: copy the printed characters exactly as they appear, even where " +
            "a word looks colloquial, misspelled or ungrammatical — never change a word ending, never add or remove " +
            "a letter or a diacritic mark. No other text."

    fun otazkaRadkuTabulky(cislo: Int): String =
        "This image is one row of a two-column storyboard table (VIDEO | AUDIO): shot $cislo. Start with a line " +
            "PANEL $cislo, then transcribe all the text printed in this row exactly as printed, letter by letter, in its " +
            "original language: first VIDEO: and the text of the VIDEO column (picture description and any SUPER or " +
            "on-screen text), then AUDIO: and the text of the AUDIO column. Keep every label before a colon (for example " +
            "VO, SFX, MUSIC, HUDBA, SUPER or a speaker's name) and every quotation mark. Do not translate or correct " +
            "anything. No other text."

    fun jeAvTabulka(odpoved: String, cteni: SbCteni): Boolean {
        val n = cteni.panely.size
        if (n < 2 || cteni.radku != n) return false
        val radky = odpoved.replace(Regex("""(?i)\s*(?=\b(?:PANEL\s*(?:\d|(?:SC|SCENE|SCÉNA|SH|SHOT|ZÁBĚR|ZÁBER|ROW|FRAME|SNÍMEK)\b)|TITLE\s*:))"""), "\n").lines()
            .filter { it.trim().uppercase().startsWith("PANEL") }
        val av = setOf("vo", "sfx", "fx", "music", "hudba", "mx", "super", "video", "audio", "ost", "onscreen", "onscreentext", "textonscreen")
        val sAv = radky.count { r ->
            Regex("""([\p{L}][\p{L}.\- ]{0,20}?)\s*:""").findAll(r.substringAfter("|")).any { SbStitky.klic(it.groupValues[1].trim().split(Regex("""\s+""")).last()) in av }
        }
        return sAv * 2 >= n
    }

    fun precislujPrepis(text: String, od: Int): String {
        var k = 0
        return Regex("""(?i)\bPANEL\b\s*(?:(?:SC|SCENE|SCÉNA|SH|SHOT|ZÁBĚR|ZÁBER)\.?\s*\d{1,3}[A-Za-z]?\s*[/,|–-]?\s*)*(?:\d{1,3}[A-Za-z]?(?![\p{L}]))?[.:]?""")
            .replace(text) { "PANEL ${od + k++} " }
    }

    fun otazkaHlasu(jmena: List<String>): String =
        "This image is a film storyboard. These characters speak in it: ${jmena.joinToString(", ")}. " +
            "Answer two lines per character, exactly as VOICE Name = age, gender and voice in plain English words " +
            "(pitch, timbre), guessed from how they look, and LOOK Name = how they look where they first appear " +
            "(hair, face, body, clothing and footwear with colours), for example VOICE Anna = a woman in her 30s with a warm, " +
            "low voice and LOOK Anna = long red hair, green raincoat, black boots. No other text."

    const val OTAZKA_POSTAV =
        "This image is a film storyboard. List every person, animal or creature who speaks in its panels (has a " +
            "speech bubble or a spoken line); do not list a narrator. Give each a short English name by how they look " +
            "(for example Woman, Man, Old man, Old woman, Boy, Girl, Dog; two alike as Woman 1 and Woman 2). Answer two " +
            "lines per character, exactly as VOICE Name = age, gender and voice in plain English words (pitch, timbre) " +
            "and LOOK Name = how they look (hair, face, clothing with colours). No other text."

    fun prectiPostavy(text: String): Map<String, Pair<String, String>> {
        val out = linkedMapOf<String, Pair<String, String>>()

        Regex("""\b(VOICE|LOOK)\s+([^=\n]{1,40}?)\s*=\s*(.+?)(?=\s*(?:\n|\b(?:VOICE|LOOK)\s+[^=\n]{1,40}?\s*=|$))""").findAll(text).forEach { m ->
            val jmeno = m.groupValues[2].trim().trim('*', '-', ':').trim()
            val co = m.groupValues[3].trim().trimEnd('.', ';').trim()
            if (jmeno.isBlank() || co.isBlank() || !SbFilmPrepis.jePostava(jmeno)) return@forEach
            val klic = out.keys.firstOrNull { it.equals(jmeno, true) } ?: jmeno
            val (h, v) = out[klic] ?: ("" to "")
            out[klic] = if (m.groupValues[1] == "VOICE") co to v else h to co
        }
        return out
    }

    fun otazkaPrekladu(
        zvuky: Map<Int, String>, nalady: Map<Int, String>, deje: Map<Int, String> = emptyMap(),

        nadpisy: Map<Int, String> = emptyMap(),

        hudba: Map<Int, String> = emptyMap(),
    ): String =
        "This image is a film storyboard. Translate these notes printed on its panels into short English: " +
            "SOUND as a short description of what is heard, MOOD as a short emotion for the actor (read a " +
            "misprinted word as it is printed on the storyboard)" +
            (if (deje.isEmpty()) "" else ", ACTION as one faithful English sentence of what happens, translated " +
                "word for word without adding anything from the picture (Czech film terms: odjezd kamery = the camera " +
                "pulls back, záběr se rozšíří or oddálí = the shot widens as the camera pulls back, záběr se přiblíží = " +
                "the camera pushes in, " +
                "nájezd or příjezd kamery = the camera pushes in, švenk = pan, jízda = tracking shot, " +
                "detail = close-up, celek = wide shot; words written on signs, labels, screens or inscriptions stay exactly as " +
                "printed, untranslated)") +
            (if (nadpisy.isEmpty()) "" else ", TITLE as the short English title of the panel, word for word") +
            (if (hudba.isEmpty()) "" else ", MUSIC as a short English style of instrumental music: genre, mood, instruments and tempo") +
            ". Answer one line per note, exactly as SOUND <number> = <English>, MOOD <number> = <English>" +
            (if (deje.isEmpty()) "" else " or ACTION <number> = <English>; after every ACTION add CAMERA <number> = " +
                "<the camera movement that ACTION note names, for example pull back, push in, pan left, tilt up, " +
                "orbit or handheld, or none when it names no camera movement>") +
            (if (nadpisy.isEmpty()) "" else "; TITLE <number> = <English>") +
            (if (hudba.isEmpty()) "" else "; MUSIC <number> = <English>") +
            ". No other text.\n" +
            (zvuky.toSortedMap().map { "SOUND ${it.key}: ${it.value}" } + nalady.toSortedMap().map { "MOOD ${it.key}: ${it.value}" } +
                deje.toSortedMap().map { "ACTION ${it.key}: ${it.value}" } + nadpisy.toSortedMap().map { "TITLE ${it.key}: ${it.value}" } +
                hudba.toSortedMap().map { "MUSIC ${it.key}: ${it.value}" })
                .joinToString("\n")

    private val NE_NAPIS = setOf(
        "DETAIL", "CELEK", "POLOCELEK", "POLODETAIL", "ZÁBĚR", "KAMERA", "SFX", "VO", "OS", "SUPER", "CUT", "PAN", "ZOOM",
        "CLOSE-UP", "TV", "OK", "POV", "ECU", "CU", "MS", "WS", "LS", "MCU", "INT", "EXT",
    )
    private val SLOVO_VELKYMI = Regex("""(?<![\p{L}\p{N}])\p{Lu}[\p{Lu}\p{N}-]*\p{Lu}(?![\p{L}\p{N}])""")
    private val V_UVOZOVKACH = Regex("""„([^“”"]+)[“”"]|“([^”“]+)[”“]|"([^"]+)"|«([^»]+)»""")

    private val STITEK_CS = Regex("""Nápisy v obraze:\s*(.+?)\s*\.?\s*$""", RegexOption.DOT_MATCHES_ALL)
    private val STITEK_EN = Regex(
        """(?i)\b(?:on-?\s?screen text|text on screen|inscriptions?(?: in the (?:image|picture|frame))?|signs? in the (?:image|picture|frame)|""" +
            """text in the (?:image|picture|frame)|labels? in the (?:image|picture|frame)|captions? in the (?:image|picture|frame))\s*:\s*""",
    )

    private val USEK_VELKYMI = Regex(
        """(?<![\p{L}\p{N}])\p{Lu}[\p{Lu}\p{N}+&-]*(?:(?:\s*[/,&+]\s*|\s+)(?:\p{Lu}[\p{Lu}\p{N}+&-]*|\p{N}(?:[\p{N}+]|[.,]\p{N})*))*(?![\p{L}\p{N}])""",
    )

    fun napisyZaStitkem(cesky: String, anglicky: String): String {
        val napisy = STITEK_CS.find(cesky)?.groupValues?.get(1)?.trim()?.trimEnd('.')?.trim() ?: return anglicky
        if (napisy.isEmpty()) return anglicky
        val m = STITEK_EN.findAll(anglicky).lastOrNull() ?: return anglicky
        val zbytek = anglicky.substring(m.range.last + 1)

        val konec = Regex("""\.(?:\s|$)""").find(zbytek)?.range?.first ?: zbytek.length
        return anglicky.substring(0, m.range.last + 1) + napisy + zbytek.substring(konec)
    }

    private fun useky(cesky: String, anglicky: String): String {
        fun napisove(t: String) = USEK_VELKYMI.findAll(t).toList().filter { m ->
            val slova = m.value.split(Regex("""[\s/,&+]+""")).filter { it.isNotBlank() }
            slova.any { it.count(Char::isLetter) >= 2 } && slova.none { it in NE_NAPIS }
        }
        val cs = napisove(cesky)
        val en = napisove(anglicky)
        if (cs.isEmpty() || cs.size != en.size) return anglicky
        var out = anglicky
        for (i in en.indices.reversed()) {
            val c = cs[i].value
            if (en[i].value != c) out = out.replaceRange(en[i].range, c)
        }
        return out
    }

    fun zachovejNapisy(cesky: String, anglicky: String): String {
        if (cesky.isBlank() || anglicky.isBlank()) return anglicky
        var out = napisyZaStitkem(cesky, anglicky)
        out = useky(cesky, out)
        val cs = SLOVO_VELKYMI.findAll(cesky).map { it.value }.filter { it !in NE_NAPIS }.toList()
        val en = SLOVO_VELKYMI.findAll(out).toList().filter { it.value !in NE_NAPIS }
        if (cs.isNotEmpty() && cs.size == en.size) {

            for (i in en.indices.reversed()) {
                val m = en[i]
                if (m.value != cs[i] && m.value !in cs) out = out.replaceRange(m.range, cs[i])
            }
        }
        fun obsah(m: MatchResult) = m.groupValues.drop(1).first { it.isNotEmpty() }
        val qcs = V_UVOZOVKACH.findAll(cesky).map { obsah(it) }.toList()
        val qen = V_UVOZOVKACH.findAll(out).toList()
        if (qcs.isNotEmpty() && qcs.size == qen.size) {
            for (i in qen.indices.reversed()) {
                val m = qen[i]
                val g = m.groups.drop(1).first { it != null && it.value.isNotEmpty() }!!
                if (g.value != qcs[i]) out = out.replaceRange(g.range, qcs[i])
            }
        }
        return out
    }

    fun prectiPreklad(text: String, druh: String, panely: Set<Int>): Map<Int, String> =

        text.replace(Regex("""(?i)\s*(?=\b(?:(?:SOUND|MOOD|ACTION|CAMERA|TITLE)\s*\d|MUSIC\s*\d+\s*[=:]))"""), "\n").lines().mapNotNull { r ->
            val m = Regex("""(?i)^\s*(SOUND|MOOD|ACTION|CAMERA|TITLE|MUSIC)\s*(\d+)\s*[=:]\s*(.+)$""").find(r.trim()) ?: return@mapNotNull null
            if (!m.groupValues[1].equals(druh, ignoreCase = true)) return@mapNotNull null
            val n = m.groupValues[2].toInt()
            val en = m.groupValues[3].trim().trim('"', '„', '“', '”').trim().trimEnd('.')

                .let { t -> Regex("""^([\p{L}.]{1,8})\s*:\s*(.+)$""").find(t)?.takeIf { (druh.equals("SOUND", true) || druh.equals("MUSIC", true)) && SbStitky.druh(it.groupValues[1]) != null }?.groupValues?.get(2) ?: t }

            if (n in panely && en.isNotBlank() && !en.equals("none", true)) n to en else null
        }.toMap()

    private fun prectiPole(text: String, jmena: List<String>, pole: String): Map<String, String> {
        val jm = jmena.joinToString("|") { Regex.escape(it) }
        val vzor = Regex("""(?i)(?:\b(VOICE|LOOK)\s+)?($jm)\s*=\s*(.+?)(?=\s*(?:\n|;|\b(?:VOICE|LOOK)\s+(?:$jm)\s*=|$))""")
        return vzor.findAll(text).mapNotNull { m ->
            val druh = m.groupValues[1].uppercase().ifEmpty { "VOICE" }
            if (druh != pole) return@mapNotNull null
            val jmeno = jmena.firstOrNull { it.equals(m.groupValues[2], ignoreCase = true) } ?: return@mapNotNull null
            val co = m.groupValues[3].trim().trimEnd('.').trim()
            if (co.isBlank()) null else jmeno to co
        }.toMap()
    }

    fun prectiHlasy(text: String, jmena: List<String>): Map<String, String> = prectiPole(text, jmena, "VOICE")

    fun prectiVzhled(text: String, jmena: List<String>): Map<String, String> = prectiPole(text, jmena, "LOOK")

    fun otazkaVzhledu(jmeno: String): String =
        "This is one panel of a film storyboard. Describe how $jmeno looks in it, in one line exactly as LOOK $jmeno = " +
            "hair, facial hair, then each piece of clothing with its exact colour shade and garment type (for example knit " +
            "sweater, button-up shirt, T-shirt, hoodie, blazer). No other text."

    fun nahradVzhled(cteni: String, vzhled: Map<String, String>): String {
        if (vzhled.isEmpty()) return cteni
        val pole = Regex("""(?i)LOOKS\s*:\s*([^|]*)""")
        val m = pole.find(cteni) ?: return cteni
        val stare = m.groupValues[1].trim().let { if (it.equals("none", true)) "" else it }
        val polozky = stare.split(";").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        vzhled.forEach { (jm, v) ->
            val i = polozky.indexOfFirst { it.substringBefore("=").trim().equals(jm, ignoreCase = true) }
            val nova = "$jm = ${v.trim().trimEnd('.')}"
            if (i >= 0) polozky[i] = nova else polozky += nova
        }
        return cteni.replaceRange(m.range, "LOOKS: ${polozky.joinToString("; ")} ")
    }

    fun doplnVzhled(cteni: String, vzhled: Map<String, String>): String = doplnPole(cteni, "LOOKS", vzhled)

    fun doplnHlasy(cteni: String, hlasy: Map<String, String>): String = doplnPole(cteni, "VOICES", hlasy)

    fun prejmenujMluvciho(cteni: String, jmena: Set<String>, na: String): String {
        val male = jmena.map { SbFilmPrepis.opravMluvciho(it).trim().lowercase() }.toSet()
        if (male.isEmpty()) return cteni
        return Regex("""(?i)\b(VOICES|LOOKS)\s*:\s*([^|\n]*)""").replace(cteni) { m ->
            var ma = false
            val polozky = m.groupValues[2].split(";").map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { h ->
                val kdo = h.substringBefore("=").trim()
                when {
                    !h.contains("=") || SbFilmPrepis.opravMluvciho(kdo).trim().lowercase() !in male && !kdo.equals(na, true) -> h
                    ma -> null
                    else -> { ma = true; "$na = " + h.substringAfter("=").trim() }
                }
            }
            "${m.groupValues[1]}: ${polozky.joinToString("; ").ifEmpty { "none" }} "
        }
    }

    fun prejmenujPostavy(text: String, mapa: Map<String, String>): String =
        mapa.entries.sortedByDescending { it.key.length }.fold(text) { t, (z, na) ->
            if (z == na) t
            else Regex("""(?i)(?<![\p{L}\p{N}])${Regex.escape(z)}(?=\s*[:=])""").replace(t) { na }
        }

    fun neutralniJmeno(jmeno: String, hlas: String): String? {
        val t = " " + (jmeno + " " + hlas).lowercase().replace(Regex("""[^\p{L}]+"""), " ") + " "
        fun je(vararg slova: String) = slova.any { t.contains(" $it ") }
        val stary = je("elderly", "old", "older", "senior", "aged", "starší", "starý", "stará")
        val clovek = je("woman", "lady", "mother", "mom", "wife", "žena", "paní", "man", "guy", "gentleman", "father", "dad",
            "husband", "muž", "pán", "person", "vendor", "owner")
        return when {
            je("grandma", "grandmother", "granny", "babička", "babi") || stary && je("woman", "lady", "female", "žena") -> "Babička"
            je("grandpa", "grandfather", "děda", "dědeček") || stary && je("man", "male", "gentleman", "muž") -> "Děda"
            je("boy", "son", "chlapec", "kluk") -> "Chlapec"
            je("girl", "daughter", "dívka", "holka", "holčička") -> "Dívka"
            je("child", "kid", "toddler", "baby", "dítě") -> "Dítě"

            !clovek && je("dog", "puppy", "pes", "pejsek") -> "Pes"
            !clovek && je("cat", "kitten", "kočka", "kocour") -> "Kočka"
            je("woman", "lady", "female", "mother", "mom", "wife", "žena", "paní") -> "Žena"
            je("man", "male", "guy", "gentleman", "father", "dad", "husband", "muž", "pán") -> "Muž"
            else -> null
        }
    }

    fun otazkaMluvcich(postavy: List<Pair<String, String>>, repliky: List<String>): String =
        "This image is one shot panel of a film storyboard. These characters appear in it: " +
            postavy.mapIndexed { i, (_, popis) -> "${pismeno(i)} = ${popis.ifBlank { "a person" }}" }.joinToString("; ") +
            ". Every speech bubble belongs to the character its tail points to. For each line below, say who says it, " +
            "exactly as LINE <number> = <letter>. No other text.\n" +
            repliky.mapIndexed { i, r -> "LINE ${i + 1}: „$r“" }.joinToString("\n")

    private fun pismeno(i: Int) = ('A' + i).toString()

    fun prectiMluvci(odpoved: String, pocet: Int, stitky: List<String>): List<String>? {
        val m = Regex("""(?i)LINE\s*(\d+)\s*[=:]\s*([A-Z])\b""").findAll(odpoved)
            .associate { it.groupValues[1].toInt() to it.groupValues[2].uppercase()[0] - 'A' }
        return (1..pocet).map { k -> m[k]?.let { stitky.getOrNull(it) } ?: return null }
    }

    private fun doplnPole(cteni: String, nazev: String, co: Map<String, String>): String {
        if (co.isEmpty()) return cteni
        val nove = co.entries.joinToString("; ") { "${it.key} = ${it.value}" }
        val pole = Regex("""(?i)$nazev\s*:\s*([^|]*)""")
        val m = pole.find(cteni) ?: return cteni
        val stare = m.groupValues[1].trim()
        val hodnota = if (stare.isEmpty() || stare.equals("none", true)) nove else "$stare; $nove"
        return cteni.replaceRange(m.range, "$nazev: $hodnota ")
    }

    private val STARY_TVAR = Regex("""(?i)PANEL\s*\d+\s*\|[^|\n]*\|\s*MOOD""")
    private val UVOZOVKY = Regex("""„[^“”"]*[“”"]|“[^”“]*[”“]|"[^"]*"|«[^»]*»|»[^«]*«""")
    private val ST_NALADA = setOf("emoce", "emotion", "emotions", "nálada", "nalada", "mood", "pocit", "pocity", "podání", "podani")
    private val ST_ZVUK = setOf("zvuk", "zvuky", "sound", "sounds", "sfx", "hudba", "music", "ruch", "ruchy")
    private val ST_POPIS = setOf(
        "obraz", "image", "picture", "visual", "vizuál", "vizual", "děj", "dej", "akce", "popis", "poznámka",
        "poznamka", "scéna", "scena", "záběr", "zaber", "kamera", "titulek", "text", "nápis", "napis", "střih",
        "strih", "čas", "cas", "time", "délka", "delka", "duration", "action", "plot", "description", "note",
        "notes", "scene", "shot", "camera", "caption", "panel", "lokace", "location", "místo", "misto",
        "prostředí", "prostredi", "světlo", "svetlo", "light", "lighting", "přechod", "prechod", "transition",
        "direction", "stage direction", "pohyb", "movement", "framing", "angle", "úhel", "uhel",
    )

    private val ST_DEJ = setOf(
        "obraz", "image", "picture", "visual", "vizuál", "vizual", "děj", "dej", "akce", "popis", "scéna", "scena",
        "záběr", "zaber", "kamera", "action", "plot", "description", "scene", "shot", "camera", "pohyb", "movement",
    )

    fun prevedPrepis(text0: String, uvozovkyNaListu: Boolean = false): String {
        if (STARY_TVAR.containsMatchIn(text0)) return text0

        val text = SbStitky.sjednot(text0)
        val znacky = Regex("""(?i)\bPANEL\s*(\d+)""").findAll(text).toList()
        if (znacky.isEmpty()) return text
        val uvozovky = uvozovkyNaListu || maUvozovky(text)
        return znacky.mapIndexed { i, m ->
            val usek = text.substring(m.range.last + 1, znacky.getOrNull(i + 1)?.range?.first ?: text.length)
            "PANEL ${m.groupValues[1]} | " + roztrid(usek, uvozovky)
        }.joinToString("\n")
    }

    private val NAPISY_NA_ZACATKU = Regex("""^\s*((?:[\p{Lu}\d][\p{Lu}\d+&.-]*(?:\s*/\s*|\s+)){1,12}?[\p{Lu}\d][\p{Lu}\d+&.-]*)\s+(?=\p{Lu}\p{Ll})""")
    private val SCENA_HLAVICKA = setOf("EXT", "INT", "EXT.", "INT.", "DEN", "NOC", "DAY", "NIGHT", "SC", "SH")

    fun napisyNaKonec(dej: String): String {
        val m = NAPISY_NA_ZACATKU.find(dej) ?: return dej
        val napisy = m.groupValues[1].trim()
        val slova = napisy.split(Regex("""[\s/]+""")).filter { it.any(Char::isLetter) }
        if (slova.size < 2 || napisy.count(Char::isLetter) < 6 || slova.any { it.uppercase() in SCENA_HLAVICKA }) return dej
        val zbytek = dej.substring(m.range.last + 1).trim()
        return zbytek.trimEnd().let { if (it.endsWith(".") || it.endsWith("!") || it.endsWith("?")) it else "$it." } +
            " Nápisy v obraze: $napisy."
    }

    fun maUvozovky(text: String): Boolean = UVOZOVKY.containsMatchIn(text)

    private fun bezUvozovek(t: String) = t.replace(Regex("""\s+"""), " ").trim().trim('"', '„', '“', '”', '«', '»').trim()

    fun bezSymbolu(t: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < t.length) {
            val cp = t.codePointAt(i)
            val typ = Character.getType(cp)
            val symbol = typ == Character.OTHER_SYMBOL.toInt() || cp == 0xFE0F || cp == 0x200D || cp in 0x1F000..0x1FFFF
            if (!symbol) sb.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return sb.toString().replace(Regex("""\s+"""), " ").trim()
    }

    private fun roztrid(usek0: String, uvozovkyJinde: Boolean = false): String {

        val mKod = KOD_NA_ZACATKU.find(usek0)
        val kod = mKod?.groupValues?.get(1)?.trim().orEmpty()
        val usek = if (mKod != null) " " + usek0.substring(mKod.range.last + 1) else usek0
        val vUvozovkach = UVOZOVKY.findAll(usek).map { it.range }.toList()

        val stitky = Regex(""":(?=\s|[„“"«»]|$)""").findAll(usek).mapNotNull { d ->
            val k = d.range.first
            if (vUvozovkach.any { k in it }) return@mapNotNull null
            val pred = usek.substring(0, k)
            val hranice = pred.lastIndexOfAny(charArrayOf('.', '!', '?', '|', '\n', '“', '”', '"', '»', '«', ':', ';'))
            var slova = pred.substring(hranice + 1).trim().split(Regex("""\s+""")).filter { it.isNotBlank() }.takeLast(3)
            while (slova.isNotEmpty() && !slova.first().first().isUpperCase()) slova = slova.drop(1)
            if (slova.isEmpty()) return@mapNotNull null

            if (slova.size >= 2 && !znamyStitek(slova.joinToString(" "))) {

                if (slova.size >= 3 && znamyStitek(slova.takeLast(2).joinToString(" "))) slova = slova.takeLast(2)
                else if (znamyStitek(slova.last())) slova = listOf(slova.last())
            }
            val stitek = slova.joinToString(" ")
            Triple(pred.lastIndexOf(stitek), k + 1, stitek)
        }.toList()
        val repliky = mutableListOf<String>()
        var nalada = ""
        var zvuk = ""
        var dej = ""
        var zaber = ""

        val texty = mutableListOf<String>()
        var hudba = ""
        val maUvozovky = vUvozovkach.isNotEmpty() || uvozovkyJinde

        val predPrvnim0 = usek.substring(0, stitky.firstOrNull()?.first ?: usek.length)
        UVOZOVKY.findAll(predPrvnim0).forEach { repliky += "\"" + bezUvozovek(it.value) + "\"" }

        val mNadpis = NADPIS.find(predPrvnim0)?.takeIf { m -> vUvozovkach.none { m.range.first in it } }
        val nadpis = mNadpis?.groupValues?.get(1)?.trim()?.trimEnd(',', ';', '–', '—', '-')?.trim()
            ?.takeIf { n -> n.any(Char::isLetter) && n.split(Regex("""\s+""")).size <= 5 && !n.endsWith(".") }.orEmpty()
        val predPrvnim = if (nadpis.isEmpty()) predPrvnim0 else predPrvnim0.replaceRange(mNadpis!!.groups[1]!!.range, " ")

        val uvod = Regex("""\(([^()]*)\)""").replace(predPrvnim) { m ->
            val pred = predPrvnim.substring(0, m.range.first).trimEnd()
            val za = predPrvnim.substring(m.range.last + 1).trimStart()
            val uReplikyZavorka = pred.endsWith("“") || pred.endsWith("\"") || pred.endsWith("”") || pred.endsWith(":") ||
                za.startsWith("„") || za.startsWith("\"") || za.startsWith("“") || za.startsWith(":")
            if (!uReplikyZavorka && m.groupValues[1].trim().length >= 2 && pred.any(Char::isLetter) && za.any(Char::isLetter))
                m.value else " "
        }.let { UVOZOVKY.replace(it, " ") }
            .replace(Regex("""\d+(?:[.,]\d+)?\s*s?\s*[-–—]\s*\d+(?:[.,]\d+)?\s*s\b"""), " ")
            .replace(Regex("""(?<![\p{L}])\d+(?![\p{L}])"""), " ").replace("|", " ").trim().trimStart('.', ' ').trim()
        if (uvod.split(Regex("""\s+""")).count { it.any(Char::isLetter) } >= 3) dej = napisyNaKonec(uvod)

        val zaStitkemPopisu = mutableListOf<IntRange>()
        stitky.forEachIndexed { i, (_, od, stitek) ->
            val cela = usek.substring(od, stitky.getOrNull(i + 1)?.first ?: usek.length).trim()
            val klic = klicStitku(stitek)
            val druh = SbStitky.druh(stitek)
            val popisny = druh != null && druh != SbStitky.Druh.VYPRAVEC && druh != SbStitky.Druh.DIALOG && druh != SbStitky.Druh.AUDIO
            if (klic in ST_NALADA || klic in ST_ZVUK || klic in ST_POPIS || klic in ST_DEJ || popisny)
                zaStitkemPopisu += od until (stitky.getOrNull(i + 1)?.first ?: usek.length)

            val zlom = if (klic in ST_NALADA || klic in ST_ZVUK || klic in ST_POPIS ||
                (popisny && druh != SbStitky.Druh.TEXT && druh != SbStitky.Druh.HUDBA))
                Regex("""\n\s*[„“"«»]""").find(cela)?.range?.first else null
            val hodnota = if (zlom != null) cela.substring(0, zlom).trim() else cela
            if (zlom != null) UVOZOVKY.findAll(cela.substring(zlom)).forEach { repliky += "\"" + bezUvozovek(it.value) + "\"" }
            fun vety(h: String) = UVOZOVKY.findAll(h).map { bezUvozovek(it.value) }.filter { it.isNotBlank() }.toList()
                .ifEmpty { listOf(bezUvozovek(h)) }.map { bezSymbolu(it).replace("\"", "") }
                .filter { v -> v.any { it.isLetter() } && !v.equals("none", true) }
            when {
                klic in ST_NALADA -> nalada = (nalada + " " + bezUvozovek(hodnota)).trim()

                druh == SbStitky.Druh.HUDBA -> hudba = (hudba + " " + bezUvozovek(hodnota)).trim()
                klic in ST_ZVUK -> zvuk = (zvuk + " " + bezUvozovek(hodnota)).trim()

                druh == SbStitky.Druh.TEXT -> bezUvozovek(hodnota).replace("|", " ").trim()
                    .takeIf { t -> t.any { it.isLetterOrDigit() } && !t.equals("none", true) }?.let { texty += it }

                klic in ST_KAMERA && velikostZaberu(hodnota) != null -> zaber = velikostZaberu(hodnota)!!
                klic in ST_DEJ -> dej = (dej + " " + bezUvozovek(hodnota).replace("|", " ")).trim()
                klic in ST_POPIS -> Unit

                druh == SbStitky.Druh.ZVUK -> zvuk = (zvuk + " " + bezUvozovek(hodnota)).trim()
                druh == SbStitky.Druh.NALADA -> nalada = (nalada + " " + bezUvozovek(hodnota)).trim()
                druh == SbStitky.Druh.KAMERA && velikostZaberu(hodnota) != null -> zaber = velikostZaberu(hodnota)!!
                druh == SbStitky.Druh.DEJ || druh == SbStitky.Druh.KAMERA -> dej = (dej + " " + bezUvozovek(hodnota).replace("|", " ")).trim()
                druh == SbStitky.Druh.METADATA -> Unit

                SbFilmPrepis.jeVypravec(stitek) -> bezUvozovek(hodnota).let { bezSymbolu(it) }.replace("\"", "")
                    .takeIf { v -> v.any { it.isLetter() } && !v.equals("none", true) }
                    ?.let { repliky += "${SbFilmPrepis.JMENO_VYPRAVECE}: \"$it\"" }

                druh == SbStitky.Druh.DIALOG -> vety(hodnota).forEach { repliky += "\"" + it + "\"" }

                druh == SbStitky.Druh.AUDIO -> vety(hodnota).forEach { repliky += "${SbFilmPrepis.JMENO_VYPRAVECE}: \"$it\"" }

                maUvozovky && UVOZOVKY.findAll(hodnota).none() -> dej = (dej + " " + stitek + ": " + bezUvozovek(hodnota).replace("|", " ")).trim()
                hodnota.isNotBlank() && !hodnota.equals("none", true) -> {
                    val vety = UVOZOVKY.findAll(hodnota).map { bezUvozovek(it.value) }.filter { it.isNotBlank() }.toList()
                        .ifEmpty { listOf(bezUvozovek(hodnota)) }
                    vety.map { bezSymbolu(it) }.filter { it.isNotBlank() }.forEach { repliky += "$stitek: \"" + it.replace("\"", "") + "\"" }

                    UVOZOVKY.findAll(hodnota).lastOrNull()?.let { posl ->
                        val zbytek = hodnota.substring(posl.range.last + 1).replace("|", " ").trim().trimStart('.', ',', ';', ' ').trim()
                        if (zbytek.split(Regex("""\s+""")).count { w -> w.any(Char::isLetter) } >= 3 && zbytek.first().isUpperCase())
                            dej = (dej + " " + zbytek).trim()
                    }
                }
            }
        }

        val naladaZavorky = mutableListOf<String>()
        var sbor = false
        Regex("""\(([^()]{2,})\)""").findAll(usek)
            .filter { m -> vUvozovkach.none { m.range.first in it } && zaStitkemPopisu.none { m.range.first in it } }.forEach { m ->
            val obsah = m.groupValues[1].trim()
            if (SBOR.matches(obsah.trim('.', '!', ',', ' '))) { sbor = true; return@forEach }
            val pred = vUvozovkach.lastOrNull { it.last < m.range.first }
            val zaReplikou = pred != null && Regex("""^[\s,.;:–—-]*$""").matches(usek.substring(pred.last + 1, m.range.first))
            val dalsi = vUvozovkach.firstOrNull { it.first > m.range.last }
            val predReplikou = dalsi != null && Regex("""^\s*:?\s*$""").matches(usek.substring(m.range.last + 1, dalsi.first))
            if (zaReplikou || predReplikou) naladaZavorky += obsah

            else if (!dej.contains("(${m.groupValues[1]})")) dej = (dej + " " + bezUvozovek(obsah)).trim()
        }
        if (nalada.isEmpty()) nalada = naladaZavorky.joinToString("; ")
        return repliky.joinToString("; ").ifEmpty { "none" } +
            " | MOOD: " + nalada.ifEmpty { "none" } + " | SOUND: " + zvuk.ifEmpty { "none" } +
            (if (dej.isNotEmpty()) " | ACTION: $dej" else "") +
            (if (nadpis.isNotEmpty()) " | TITLE: $nadpis" else "") +
            (if (sbor) " | TOGETHER: yes" else "") +
            (if (zaber.isNotEmpty()) " | SHOT: $zaber" else "") +
            (if (texty.isNotEmpty()) " | ONSCREEN: " + texty.joinToString(" / ") else "") +
            (if (hudba.isNotEmpty()) " | MUSIC: $hudba" else "") +
            (if (kod.isNotEmpty()) " | CODE: $kod" else "")
    }

    private fun znamyStitek(s: String): Boolean = klicStitku(s) in ZNAME_STITKY || SbStitky.druh(s) != null

    private val KOD_NA_ZACATKU = Regex(
        """^[\s.:)\-–]*((?i:sc|scene|scéna|scena)\.?\s*\d{1,3}[A-Za-z]?\s*[/,|–-]\s*(?i:sh|shot|záběr|zaber|záber)\.?\s*\d{1,3}[A-Za-z]?""" +
            """|(?i:scene|scena|scéna|escena)\b[^:\n]{0,32}?(?i:shot|sh|frame|panel|plano)\b[^:\n]{0,16}?\d{1,3}(?:[/.-]\d{1,3}|[A-Za-z])?""" +
            """|(?i:shot|záběr|zaber|záber|snímek|snimek|frame)\s*#?\s*\d{1,3}[A-Za-z]?(?![\p{L}])""" +
            """|\d{1,3}[A-Z](?![\p{L}])|\d{1,3}[./]\d{1,3}|\(\d{1,3}\)|[A-Z]\s*\d{1,3})[\s.:]*""",
    )

    private fun poleZa(text: String, pole: Regex): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val v = casti.drop(1).firstOrNull { pole.containsMatchIn(it) }?.substringAfter(":")
                ?.trim()?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to v
        }.toMap()
    }

    fun prectiTexty(text: String): Map<Int, List<String>> =
        poleZa(text, Regex("""(?i)^\s*ONSCREEN\s*:""")).mapValues { (_, v) -> v.split(" / ").map { it.trim() }.filter { it.isNotEmpty() } }

    fun prectiHudbu(text: String): Map<Int, String> = poleZa(text, Regex("""(?i)^\s*MUSIC\s*:"""))

    fun prectiKody(text: String): Map<Int, String> = poleZa(text, Regex("""(?i)^\s*CODE\s*:"""))

    private val ST_KAMERA = setOf("kamera", "camera", "záběr", "zaber", "shot", "velikost záběru", "velikost zaberu")

    private val ZNAME_STITKY: Set<String> by lazy {
        ST_NALADA + ST_ZVUK + ST_POPIS + ST_DEJ + ST_KAMERA + setOf("vypravěč", "vypravěčka", "vypravec", "narrator", "voiceover")
    }

    private fun klicStitku(stitek: String): String {
        val k = stitek.lowercase()
        val vse = ST_NALADA + ST_ZVUK + ST_POPIS + ST_DEJ + ST_KAMERA
        if (k in vse) return k
        val bez = java.text.Normalizer.normalize(k, java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")
        return if (bez in vse) bez else k
    }

    fun velikostZaberu(text: String): String? {
        val t = java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("""\p{M}"""), "").replace(Regex("""[^a-z ]"""), " ").trim().replace(Regex("""\s+"""), " ")
        if (t.isEmpty() || t.split(' ').size > 3) return null
        return when {
            t.startsWith("velky detail") || t.startsWith("extreme close") -> "extreme close-up"
            t.startsWith("polodetail") || t.startsWith("medium close") -> "medium close-up"
            t.startsWith("detail") || t.startsWith("close") -> "close-up"
            t.startsWith("americk") -> "medium long shot"
            t.startsWith("polo") || t.startsWith("medium") -> "medium shot"
            t.startsWith("velky cel") || t.startsWith("extreme wide") -> "extreme wide shot"
            t.startsWith("cel") || t.startsWith("wide") -> "wide shot"
            else -> null
        }
    }

    private val ZABER_POLE = Regex("""(?i)^\s*SHOT\s*:""")

    fun prectiZabery(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val z = casti.drop(1).firstOrNull { ZABER_POLE.containsMatchIn(it) }?.substringAfter(":")
                ?.trim()?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to z
        }.toMap()
    }

    private val NADPIS = Regex("""\d+(?:[.,]\d+)?\s*s?\s*[-–—]\s*\d+(?:[.,]\d+)?\s*s\b\s*\|\s*([^|„“"«»()\n]+)""")

    private val SBOR = Regex(
        """(?iu)společně|všichni|všichni společně|všichni najednou|sborově|sborem|unisono|spolu|dohromady|""" +
            """together|all together|everyone|in unison|chorus""",
    )

    fun panelyObrazku(s: SbFilmScene): Int =
        s.panelyObrazku.takeIf { it > 0 } ?: maxOf(s.panely.maxOfOrNull { it.cislo } ?: 0, s.panely.size)

    fun zvetseniRadku(sirka: Int, panelu: Int = 2, panelPx: Float = 700f): Float =
        if (sirka <= 0) 1f
        else minOf(panelPx * panelu.coerceAtLeast(1) / sirka, MAX_SIRKA_RADKU / sirka).coerceIn(1f, 3f)

    fun zvetseniPanelu(sirka: Int, panelPx: Float): Float = if (sirka <= 0) 1f else (panelPx / sirka).coerceIn(1f, 3f)

    const val MAX_SIRKA_RADKU = 2300f

    fun prectiRepliky(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (casti.size < 2 || !casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null

            val repliky = casti[1].takeUnless { NALADA_POLE.containsMatchIn(it) || ZVUK_POLE.containsMatchIn(it) }.orEmpty()
                .takeUnless { it.equals("none", true) }.orEmpty().trim()
            n to repliky
        }.toMap()
    }

    fun sMluvcim(repliky: String, vychozi: String): String {
        if (repliky.isBlank()) return repliky
        return repliky.split(Regex("""\s*;\s*(?=[^„“"]*(?:$|[„“"\p{L}]))""")).filter { it.isNotBlank() }.joinToString("; ") { kus ->
            val k = kus.trim()
            when {
                Regex("""^[^„“":]{1,40}:\s*[„“"]""").containsMatchIn(k) -> k
                Regex("""^[^„“":]{1,40}:\s*\S""").containsMatchIn(k) ->
                    k.substringBefore(':').trim() + ": „" + k.substringAfter(':').trim().trim('"', '„', '“', '”') + "“"
                else -> "$vychozi: „" + k.trim('"', '„', '“', '”') + "“"
            }
        }
    }

    fun sMluvcimVUvozovkach(repliky: String): String {
        if (repliky.isBlank() || SbFilmPrepis.repliky(repliky).isNotEmpty()) return repliky
        val vety = UVOZOVKY.findAll(repliky).map { bezUvozovek(it.value) }.filter { t -> t.any { it.isLetter() } }.toList()
        if (vety.isEmpty()) return repliky

        if (UVOZOVKY.replace(repliky, " ").any { it.isLetterOrDigit() }) return repliky
        return vety.joinToString("; ") { "$VYCHOZI_MLUVCI: „$it“" }
    }

    const val VYCHOZI_MLUVCI = "Mluvčí"

    private val ZVUK_POLE = Regex("""(?i)^\s*(SOUND|ZVUK|SFX)\s*:""")
    private val DEJ_POLE = Regex("""(?i)^\s*ACTION\s*:""")

    fun prectiDeje(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val dej = casti.drop(1).firstOrNull { DEJ_POLE.containsMatchIn(it) }?.substringAfter(":")
                ?.trim()?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to dej
        }.toMap()
    }

    private val NADPIS_POLE = Regex("""(?i)^\s*TITLE\s*:""")
    private val SBOR_POLE = Regex("""(?i)^\s*TOGETHER\s*:\s*yes""")

    fun prectiNadpisy(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val nadpis = casti.drop(1).firstOrNull { NADPIS_POLE.containsMatchIn(it) }?.substringAfter(":")
                ?.trim()?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to nadpis
        }.toMap()
    }

    fun prectiSbor(text: String): Set<Int> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            n.takeIf { casti.drop(1).any { SBOR_POLE.containsMatchIn(it) } }
        }.toSet()
    }

    const val PODANI_SBOR = "together with the others in the shot, all in unison"

    fun doplnNadpis(popis: String, nadpis: String?): String {
        if (nadpis.isNullOrBlank() || popis.contains("Title:", ignoreCase = true)) return popis
        return popis.trimEnd() + " Title: " + nadpis.trim().trimEnd('.') + "."
    }

    fun prectiZvuky(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val zvuk = casti.drop(1).firstOrNull { ZVUK_POLE.containsMatchIn(it) }?.substringAfter(":")
                ?.trim()?.trim('"', '„', '“', '”')?.trim()
                ?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to zvuk
        }.toMap()
    }

    fun doplnZvuk(popis: String, zvuk: String?): String {
        if (zvuk.isNullOrBlank() || popis.contains("Sound:", ignoreCase = true)) return popis
        return popis.trimEnd() + " Sound: " + zvuk.trimEnd('.') + "."
    }

    private val NALADA_POLE = Regex("""(?i)^\s*MOOD\s*:""")

    fun prectiNalady(text: String): Map<Int, String> {
        val radky = text.replace(Regex("""(?i)\s*(?=\bPANEL\s*\d)"""), "\n")
        return radky.lines().mapNotNull { r ->
            val casti = r.trim().split("|").map { it.trim() }
            if (!casti[0].uppercase().startsWith("PANEL")) return@mapNotNull null
            val n = CISLO.find(casti[0])?.value?.toIntOrNull() ?: return@mapNotNull null
            val pole = casti.drop(1).firstOrNull { NALADA_POLE.containsMatchIn(it) }
                ?.substringAfter(":") ?: casti.getOrNull(2)?.takeUnless { ZVUK_POLE.containsMatchIn(it) }
            val nalada = pole?.trim()?.trim('"', '„', '“', '”')?.trim()
                ?.takeUnless { it.isEmpty() || it.equals("none", true) } ?: return@mapNotNull null
            n to nalada
        }.toMap()
    }

    fun doplnNaladu(popis: String, nalada: String?): String {
        if (nalada.isNullOrBlank() || popis.contains("Mood:", ignoreCase = true)) return popis
        return popis.trimEnd() + " Mood: " + nalada.trimEnd('.') + "."
    }

    fun rozsah(text: String): Pair<Double, Double>? {
        val m = CAS.find(text) ?: return null
        fun cas(a: String, b: String): Double {
            val x = a.toDouble()
            return if (b.isEmpty()) x else x * 60 + b.replace(',', '.').toDouble()
        }
        val od = cas(m.groupValues[1], m.groupValues[2])
        val doS = cas(m.groupValues[3], m.groupValues[4])
        return if (doS > od) od to doS else null
    }

    fun naplanuj(cteni: SbCteni, maxPanelu: Int = MAX_PANELU): SbPlan {
        val zdroj = cteni.panely.sortedBy { it.cislo }.take(maxPanelu)
        if (zdroj.isEmpty()) return SbPlan(emptyList(), false)
        val vepsane = vepsaneDelky(cteni, zdroj)

        val reci = zdroj.map { delkaReci(it.repliky)?.coerceAtMost(MAX_PANEL_S) }
        var delky = vepsane?.mapIndexed { i, d -> maxOf(d, reci[i] ?: 0.0) }
            ?: zdroj.mapIndexed { i, p -> reci[i] ?: odhadTicha(p.typ, p.kamera) }

        if (vepsane == null && delky.sum() > MAX_CELKEM_S) {

            delky = rozlozCas(delky, reci, MAX_CELKEM_S)
            if (delky.sum() > MAX_CELKEM_S + 1e-9) {
                val k = MAX_CELKEM_S / delky.sum()
                delky = delky.map { kotlin.math.floor(it * k * 10) / 10 }
            }
        }

        val cislaSedi = zdroj.map { it.cislo }.distinct().size == zdroj.size
        val panely = zdroj.mapIndexed { i, p ->
            SbPanel(
                cislo = if (cislaSedi) p.cislo else i + 1,
                popis = p.popis,
                typ = p.typ,
                kamera = p.kamera,
                sekundy = zaokrouhli(delky[i]),
                repliky = p.repliky,
                oznaceni = p.oznaceni,
            )
        }
        return SbPlan(panely, vepsane != null, SbScenar.rozlisHlasy(cteni.hlasy), cteni.vzhled, cteni.hudbaStyl)
    }

    private fun vepsaneDelky(cteni: SbCteni, panely: List<SbPrecteny>): List<Double>? {
        if (panely.any { it.od == null || it.doS == null }) return null
        val delky = mutableListOf<Double>()
        for (i in panely.indices) {
            val p = panely[i]
            val d = p.doS!! - p.od!!
            if (d < 1.0 || d > 20.0) return null
            if (i > 0) {
                val dira = p.od - panely[i - 1].doS!!
                if (dira < -0.5 || dira > 0.5) return null

                if (dira > 0) delky[i - 1] = delky[i - 1] + dira
            }
            delky += d
        }
        val soucet = delky.sum()

        cteni.celkemVepsano?.let { od ->
            val doS = cteni.celkemDo ?: od
            val sedi = soucet >= od - 1.0 && soucet <= doS + 1.0
            val odNuly = kotlin.math.abs(panely.first().od!!) <= 0.5
            if (!sedi && !(cteni.celkemPribliz && odNuly)) return null
        }
        cteni.zaberuVepsano?.let { if (it != panely.size) return null }
        return delky
    }

    fun odhad(typ: String, kamera: String): Double {
        val t = typ.lowercase()
        val zaklad = when {
            "extreme" in t || "insert" in t || "detail" in t -> 2.5
            "close" in t -> 3.0
            "medium" in t -> 3.5
            "wide" in t || "establish" in t || "long" in t -> 4.0
            else -> 3.5
        }
        val k = kamera.lowercase()
        val pohyb = k.isNotBlank() && "static" !in k && "none" !in k
        return (if (pohyb) maxOf(zaklad, 4.5) else zaklad).coerceIn(MIN_PANEL_S, MAX_PANEL_S)
    }

    const val SLABIK_ZA_S = 5.5
    const val NASTUP_S = 0.3
    const val DOZVUK_S = 0.5

    const val REZERVA_KONCE_S = 0.5

    fun slabiky(text: String): Int {
        val t = text.lowercase()
        val sam = Regex("ou|au|eu|[aeiouyáéíóúůýě]").findAll(t).count()
        val sou = "bcčdďfghjkmnňpqřsštťvwxzž"

        val rl = Regex("(?<=[$sou])[rl](?=[$sou])").findAll(t).count()
        return maxOf(1, sam + rl)
    }

    fun delkaReci(repliky: String): Double? {
        val r = SbFilmPrepis.repliky(repliky)
        if (r.isEmpty()) return null
        val s = r.sumOf { (_, co) -> NASTUP_S + slabiky(co) / SLABIK_ZA_S + 0.2 * co.count { it == ',' } + DOZVUK_S } +
            0.3 * (r.size - 1)
        return maxOf(MIN_PANEL_S, s)
    }

    fun odhadTicha(typ: String, kamera: String): Double {
        val k = kamera.lowercase()
        val pohyb = k.isNotBlank() && "static" !in k && "none" !in k
        val t = typ.lowercase()
        return when {
            pohyb -> 3.5
            "wide" in t || "establish" in t || "long" in t -> 2.5
            else -> MIN_PANEL_S
        }
    }

    fun rozlozCas(delky: List<Double>, reci: List<Double?>, cil: Double, strop: Double = MAX_USEK_S): List<Double> {
        val d = delky.map { zaokrouhli(it) }.toMutableList()
        var rozdil = zaokrouhli(cil - d.sum())
        val krok = 0.1
        fun kandidat(pridat: Boolean): Int? {
            val idx = d.indices
            return if (pridat) {
                idx.filter { reci[it] == null && d[it] + krok <= 6.0 + 1e-9 }.minByOrNull { d[it] }
                    ?: idx.filter { reci[it] != null && d[it] + krok <= reci[it]!! + 0.8 + 1e-9 }.minByOrNull { d[it] - reci[it]!! }
                    ?: idx.filter { d[it] + krok <= strop + 1e-9 }.minByOrNull { d[it] }
            } else {
                idx.filter { reci[it] == null && d[it] - krok >= MIN_PANEL_S - 1e-9 }.maxByOrNull { d[it] }
                    ?: idx.filter { reci[it] != null && d[it] - krok >= reci[it]!! - 1e-9 }.maxByOrNull { d[it] - reci[it]!! }
            }
        }
        var pojistka = 5000
        while (kotlin.math.abs(rozdil) >= 0.05 && pojistka-- > 0) {
            val pridat = rozdil > 0
            val i = kandidat(pridat) ?: break
            d[i] = zaokrouhli(d[i] + if (pridat) krok else -krok)
            rozdil = zaokrouhli(rozdil - if (pridat) krok else -krok)
        }
        return d
    }

    private fun zaokrouhli(s: Double): Double = (s * 10).roundToInt() / 10.0

    fun rozdel(panely: List<SbPanel>): List<SbUsek> = rozdelBezRezervy(panely).map(::sRezervou)

    @Volatile var vyvazeneDeleni: Boolean = false

    fun rozdel(panely: List<SbPanel>, hranice: List<List<Int>>): List<SbUsek> {
        val volne = rozdel(panely)
        if (hranice.isEmpty() || hranice.size != volne.size || hranice.flatten() != panely.map { it.cislo }) return volne
        if (hranice.any { it.isEmpty() } || panely.any { it.sekundy > MAX_USEK_S }) return volne
        var i = 0
        val skupiny = hranice.map { g -> SbUsek(panely.subList(i, i + g.size)).also { i += g.size } }
        if (skupiny.any { it.sekundy > MAX_USEK_S + 1e-9 }) return volne
        return skupiny.map(::sRezervou)
    }

    private fun sRezervou(u: SbUsek): SbUsek {
        val posledni = u.panely.lastOrNull()

        val navic = minOf(REZERVA_KONCE_S, 15.0 - u.sekundy)
        if (posledni == null || delkaReci(posledni.repliky) == null || navic < 0.05) return u
        val nove = generateSequence(zaokrouhli(posledni.sekundy + navic)) { it - 0.1 }.take(3)
            .firstOrNull { u.sekundy - posledni.sekundy + it <= 15.0 + 1e-9 && it > posledni.sekundy } ?: return u
        return SbUsek(u.panely.dropLast(1) + posledni.copy(sekundy = nove))
    }

    private fun rozdelBezRezervy(panely: List<SbPanel>): List<SbUsek> {
        if (panely.isEmpty()) return emptyList()
        val kusy = panely.flatMap { p ->
            if (p.sekundy <= MAX_USEK_S) listOf(p)
            else {
                val n = ceil(p.sekundy / MAX_USEK_S).toInt()
                List(n) { p.copy(sekundy = zaokrouhli(p.sekundy / n)) }
            }
        }
        val celkem = kusy.sumOf { it.sekundy }

        if (celkem <= MAX_PRVNI_USEK_S + 1e-9) return listOf(SbUsek(kusy))
        if (vyvazeneDeleni) {
            var pocet = maxOf(1, ceil(celkem / MAX_USEK_S - 1e-9).toInt())
            while (pocet <= kusy.size) {
                val rez = rozdelNa(kusy, pocet)
                if (rez != null && rez.all { it.sekundy <= MAX_USEK_S + 1e-9 }) return rez
                pocet++
            }
            return kusy.map { SbUsek(listOf(it)) }
        }

        val useky = mutableListOf<SbUsek>()
        var akt = mutableListOf<SbPanel>()
        var strop = MAX_PRVNI_USEK_S
        for (k in kusy) {
            if (akt.isNotEmpty() && akt.sumOf { it.sekundy } + k.sekundy > strop + 1e-9) {
                useky += SbUsek(akt)
                akt = mutableListOf()
                strop = MAX_USEK_S
            }
            akt += k
        }
        if (akt.isNotEmpty()) useky += SbUsek(akt)
        return useky
    }

    private fun rozdelNa(kusy: List<SbPanel>, k: Int): List<SbUsek>? {
        val n = kusy.size
        if (k > n) return null
        val pref = DoubleArray(n + 1).also { for (i in 0 until n) it[i + 1] = it[i] + kusy[i].sekundy }
        val inf = Double.MAX_VALUE
        val dp = Array(k + 1) { DoubleArray(n + 1) { inf } }
        val odkud = Array(k + 1) { IntArray(n + 1) }

        val pokracuje = BooleanArray(n) { m -> m > 0 && SbNavaznost.jePokracovani(kusy[m], kusy[m - 1]) }
        dp[0][0] = 0.0
        for (j in 1..k) for (i in j..n) for (m in (j - 1) until i) {
            if (dp[j - 1][m] == inf) continue
            val v = maxOf(dp[j - 1][m], pref[i] - pref[m] + if (pokracuje[m]) SEV_V_POKRACOVANI_S else 0.0)
            if (v < dp[j][i]) { dp[j][i] = v; odkud[j][i] = m }
        }
        if (dp[k][n] == inf) return null
        val hranice = mutableListOf<Int>()
        var i = n
        for (j in k downTo 1) { hranice += i; i = odkud[j][i] }
        hranice += 0
        hranice.reverse()
        return (0 until k).map { SbUsek(kusy.subList(hranice[it], hranice[it + 1])) }
    }

    fun planovaciText(useky: List<SbUsek>, znacky: String): String {
        var zacatek = 0.0
        return useky.mapIndexed { i, u ->
            val text = if (i == 0) "$znacky Part 1."
            else "[Shot 1] At ${casH3(zacatek)}, $znacky Part ${i + 1}."
            zacatek += u.sekundy
            text
        }.joinToString("\n---\n")
    }

    fun panelyNaDelku(sekundy: Int): Int = (sekundy / 3.5).roundToInt().coerceIn(3, MAX_PANELU)

    const val SYSTEM_NAVRH_PRAVIDLA =
        "Describe every action literally in plain English, exactly as the story says it. Never replace an " +
            "action with a different one and add no event the story does not have. The action field is English " +
            "only: translate every Czech word and never copy a Czech word into it; Czech stays only in the " +
            "spoken lines.\n" +
            "Continuity: every shot shows the state the story has reached at that moment. Clothing follows the " +
            "story order: a character stays dressed as described until the story changes " +
            "their clothes. Use only the places and props the story gives; never invent another setting, " +
            "room or floor.\n" +
            "Every scene of the story gets at least one shot, in story order, up to and including the last " +
            "scene. Never drop, merge away or reorder a scene. Every PANEL line has all six fields; write none " +
            "when nobody speaks."

    const val SYSTEM_NAVRH =
        "You are a film director writing a shot list for a short AI video. Answer in plain lines " +
            "only, no other text. First line: TITLE: <a short title> | TOTAL: <total seconds> | " +
            "SHOTS: <number of shots> | VOICES: <for every speaker who has a line: Name = age, gender " +
            "and voice in plain English words (pitch, timbre), separated by ;, or none> | MUSIC: <a short style " +
            "for instrumental background music that fits the story: genre, mood, instruments and tempo>. Then one line " +
            "per shot, in story order: PANEL <number> | " +
            "<start-end seconds, for example 00-04s> | <shot size: wide, medium, close-up, extreme " +
            "close-up, insert or detail> | <camera movement, or static> | <what happens in the shot, " +
            "one short sentence of visible action> | <the spoken lines of that shot as Speaker: " +
            "\"line\", separated by ;, in their original language, or none>. The shots follow each " +
            "other without gaps and add up to the total. Each shot shows one clear moment and never " +
            "repeats an earlier action. Spoken lines given in the story are copied word for word.\n" +
            SYSTEM_NAVRH_PRAVIDLA

    const val DELKA_AUTO = 0

    fun zadaniNavrhu(
        dej: String, sekundy: Int, pocetPostav: Int,

        jmenaFotek: List<String> = emptyList(),
    ): String {
        val postavy = when {
            pocetPostav > 0 && jmenaFotek.size == pocetPostav ->
                " The attached photos show: " + jmenaFotek.mapIndexed { i, j -> "photo ${i + 1} = $j" }.joinToString("; ") +
                    ". Characters without a photo are described only by the story."
            pocetPostav > 0 -> " The characters are the people in the attached photos (photo 1 = character 1, and so on); " +
                "refer to them by what they look like."
            else -> ""
        }
        val scen = pocetScen(dej)
        val sceny = if (scen >= 2) " The story has $scen scenes; every scene gets at least one shot, in order, " +
            "including the last one." else ""
        if (sekundy == DELKA_AUTO) {
            return "Story: ${dej.trim()}\nNumber of shots: as many as the story needs, from ${minPaneluAuto(scen)} to " +
                "${maxPaneluAuto(scen)}: one shot for each story beat. The whole film lasts at most " +
                "${stropAuto(scen).toInt()} seconds.$sceny$postavy$VZHLED_A_MISTO"
        }

        val panelu = maxOf(panelyNaDelku(sekundy), minOf(scen, MAX_PANELU))
        return "Story: ${dej.trim()}\nTotal length: $sekundy seconds. Number of shots: $panelu.$sceny$postavy$VZHLED_A_MISTO"
    }

    const val VZHLED_A_MISTO = "\nAdd to the first line: | LOOKS: <for every person in the story: Name = age, gender, " +
        "face, hair and clothing in plain English words, separated by ;> | CONTINUITY: <one sentence: the one place " +
        "of the whole film, its light and its colour look, in plain English>. Every PANEL happens in that one place " +
        "and names no other place. When people talk to each other, the speaker looks at the person they talk to, " +
        "never into the camera."

    private val MLUVCI_DEJE = Regex("""(?m)^[\s*#_>•\-]*(\p{Lu}\p{L}+(?:[ \-]\p{Lu}\p{L}+){0,2})\s*(?:\([^)\n]*\))?\s*:""")
    private val NE_MLUVCI = setOf(
        "scéna", "scena", "scene", "střih", "strih", "konec", "poznámka", "poznamka", "kamera", "hudba", "zvuk", "titulek",
        "název", "nazev", "nápis", "napis", "text", "děj", "dej", "popis", "místo", "misto", "prostředí", "prostredi",
        "záběr", "zaber", "obraz", "interiér", "interier", "exteriér", "exterier", "int", "ext", "vypravěč", "vypravec",
        "story", "title", "music", "sound", "camera", "note", "narrator", "voiceover", "vo",
    )

    fun jmenaZDeje(dej: String): List<String> = MLUVCI_DEJE.findAll(dej).map { it.groupValues[1].trim() }
        .filter { it.lowercase() !in NE_MLUVCI }
        .map { j -> if (j == j.uppercase()) j.split(' ', '-').joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } } else j }
        .distinctBy { it.lowercase() }.toList()

    const val MAX_PANELU_AUTO = 24

    const val MAX_CELKEM_AUTO_S = 90.0

    const val AUTO_S_NA_SCENU = 10.0

    private val NADPIS_SCENY = Regex("""(?im)^[\s*#_>\-]*(?:scéna|scena|scene|sc\.)\s*\d+""")

    fun pocetScen(dej: String): Int {
        val nadpisy = NADPIS_SCENY.findAll(dej).count()
        if (nadpisy >= 1) return nadpisy
        return maxOf(1, dej.split(Regex("""\n\s*\n""")).count { it.isNotBlank() })
    }

    fun minPaneluAuto(scen: Int): Int = maxOf(3, minOf(scen, MAX_PANELU_AUTO))
    fun maxPaneluAuto(scen: Int): Int = (3 * scen).coerceIn(MAX_PANELU, MAX_PANELU_AUTO)
    fun stropAuto(scen: Int): Double = (AUTO_S_NA_SCENU * scen).coerceIn(MAX_CELKEM_S, MAX_CELKEM_AUTO_S)

    const val AUTO_SLOV_ZDARMA = 6

    const val AUTO_S_ZA_SLOVO = 0.2

    const val AUTO_UVODNI_CELEK_S = 3.0

    const val AUTO_MAX_TICHO_S = 6.0

    private val CITACE_V_POPISU = Regex("""["„“”«»]([^"„“”«»]{2,})["„“”«»]""")

    fun odhadZaberuZDeje(p: SbPanel, prvni: Boolean): Double {
        val reci = reciZaberu(p)
        if (reci != null) return zaokrouhli(reci.coerceIn(MIN_PANEL_S, MAX_USEK_S - REZERVA_KONCE_S))
        val slov = p.popis.split(Regex("\\s+")).count { w -> w.any { it.isLetterOrDigit() } }
        var s = odhadTicha(p.typ, p.kamera) + maxOf(0, slov - AUTO_SLOV_ZDARMA) * AUTO_S_ZA_SLOVO
        val t = p.typ.lowercase()
        if (prvni && ("wide" in t || "establish" in t || "long" in t)) s = maxOf(s, AUTO_UVODNI_CELEK_S)
        return zaokrouhli(s.coerceIn(MIN_PANEL_S, AUTO_MAX_TICHO_S))
    }

    private fun reciZaberu(p: SbPanel): Double? {
        delkaReci(p.repliky)?.let { return it }
        val citace: List<String> = CITACE_V_POPISU.findAll(p.popis).map { m -> m.groupValues[1].trim() }
            .filter { c -> c.any { ch -> ch.isLetter() } }.toList()
        if (citace.isEmpty()) return null
        val s = citace.sumOf { c: String -> NASTUP_S + slabiky(c) / SLABIK_ZA_S + 0.2 * c.count { ch -> ch == ',' } + DOZVUK_S } +
            0.3 * (citace.size - 1)
        return maxOf(MIN_PANEL_S, s)
    }

    fun delkaAuto(panely: List<SbPanel>, strop: Double = MAX_CELKEM_S): List<Double> {
        val delky = panely.mapIndexed { i, p -> odhadZaberuZDeje(p, i == 0) }
        if (delky.sum() <= strop + 1e-9) return delky
        val reci = panely.map { reciZaberu(it)?.let { r -> minOf(r, MAX_USEK_S - REZERVA_KONCE_S) } }
        return rozlozCas(delky, reci, strop)
    }

    fun spojTicheSReplikami(panely: List<SbPanel>): List<SbPanel> {
        if (panely.none { it.repliky.isNotBlank() }) return panely
        val out = mutableListOf<SbPanel>()
        val cekajici = mutableListOf<String>()
        for (p in panely) {
            if (p.repliky.isBlank()) { cekajici += p.popis.trim().trimEnd('.'); continue }
            val popis = (cekajici + p.popis.trim()).filter { it.isNotBlank() }.joinToString(". ")
            out += p.copy(popis = popis)
            cekajici.clear()
        }
        if (cekajici.isNotEmpty() && out.isNotEmpty()) {
            val l = out.removeAt(out.lastIndex)
            out += l.copy(popis = (listOf(l.popis.trim().trimEnd('.')) + cekajici).joinToString(". "))
        }
        return out.mapIndexed { i, p -> p.copy(cislo = i + 1) }
    }

    fun replikyDeje(dej: String): List<Pair<String, String>> =
        Regex("""(?m)^[\s*#_>•\-]*(\p{Lu}\p{L}+(?:[ \-]\p{Lu}\p{L}+){0,2})\s*(?:\([^)\n]*\))?\s*:\s*(.+?)\s*$""").findAll(dej)
            .filter { it.groupValues[1].lowercase() !in NE_MLUVCI }
            .map { it.groupValues[1] to it.groupValues[2].trim().trim('„', '“', '”', '"', '«', '»').trim() }
            .filter { it.second.isNotBlank() }.toList()

    fun replikyPodleDeje(panely: List<SbPanel>, dej: String): List<SbPanel> {
        val zDeje = replikyDeje(dej)
        if (zDeje.isEmpty()) return panely
        val vNavrhu = panely.flatMap { p -> SbFilmPrepis.repliky(p.repliky) }
        fun n(s: String) = java.text.Normalizer.normalize(s.trim().lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "")
        if (vNavrhu.size != zDeje.size || vNavrhu.zip(zDeje).any { (a, b) -> n(a.first) != n(b.first) }) return panely
        var i = 0
        return panely.map { p ->
            val r = SbFilmPrepis.repliky(p.repliky)
            if (r.isEmpty()) p
            else p.copy(repliky = r.joinToString("; ") { (kdo, _) -> "$kdo: „${zDeje[i++].second}“" })
        }
    }

    fun naplanujNavrh(text: String, cilSekund: Int, dej: String = ""): SbPlan {
        val cteni0 = precti(spojRozdeleneRepliky(text))
        val cteni = cteni0.copy(panely = cteni0.panely.let { pp ->
            val nove = replikyPodleDeje(pp.map { SbPanel(cislo = it.cislo, popis = it.popis, sekundy = 1.0, repliky = it.repliky) }, dej)
            pp.zip(nove).map { (a, b) -> a.copy(repliky = b.repliky) }
        })
        if (cilSekund == DELKA_AUTO) {

            val scen = pocetScen(dej)
            val plan0 = naplanuj(cteni.copy(celkemVepsano = null, zaberuVepsano = null), maxPaneluAuto(scen))
            val plan = if (SbNavaznost.jedenZaber(dej)) plan0.copy(panely = spojTicheSReplikami(plan0.panely)) else plan0
            if (plan.panely.isEmpty()) return plan
            val delky = delkaAuto(plan.panely, stropAuto(scen))
            return plan.copy(panely = plan.panely.mapIndexed { i, p -> p.copy(sekundy = delky[i], popis = slangDoAnglictiny(p.popis)) }, zeStoryboardu = false)
        }
        val plan0 = naplanuj(cteni.copy(celkemVepsano = null, zaberuVepsano = null))
        val plan = if (SbNavaznost.jedenZaber(dej)) plan0.copy(panely = spojTicheSReplikami(plan0.panely)) else plan0
        if (plan.panely.isEmpty()) return plan

        val reci = plan.panely.map { delkaReci(it.repliky) }
        val delky = rozlozCas(plan.panely.map { it.sekundy }, reci, cilSekund.toDouble())
        val panely = plan.panely
        return SbPlan(panely.mapIndexed { i, p -> p.copy(sekundy = delky[i], popis = slangDoAnglictiny(p.popis)) }, false, plan.hlasy, plan.vzhled, plan.hudbaStyl)
    }

    private val REPLIKA_NA_RADKU = Regex("""^\s*[\p{L}][\p{L} .'-]{0,30}:\s*["„“”«»]""")

    fun spojRozdeleneRepliky(text: String): String {
        val radky = mutableListOf<String>()
        for (r in text.lines()) {
            val posledni = radky.indexOfLast { it.isNotBlank() }
            if (posledni >= 0 && radky[posledni].trimStart().startsWith("PANEL", ignoreCase = true) &&
                REPLIKA_NA_RADKU.containsMatchIn(r)
            ) {
                val p = radky[posledni].trimEnd()
                radky[posledni] = if (p.endsWith("| none", ignoreCase = true)) p.dropLast(4) + r.trim()
                else "$p; ${r.trim()}"
            } else radky += r
        }
        return radky.joinToString("\n")
    }

    private val SLANG_VZDY: List<Pair<Regex, String>> = emptyList()

    private val SLANG_SEX: List<Pair<Regex, String>> = emptyList()

    private val SEX_KONTEXT = Regex("x^")

    fun slangDoAnglictiny(popis: String): String {
        var s = SLANG_VZDY.fold(popis) { acc, (r, en) -> r.replace(acc, en) }
        if (SEX_KONTEXT.containsMatchIn(popis)) s = SLANG_SEX.fold(s) { acc, (r, en) -> r.replace(acc, en) }
        return s
    }

    fun casH3(s: Double): String {
        val ms = (s * 1000).roundToInt()
        return "%02d:%02d.%03d".format(ms / 60000, (ms / 1000) % 60, ms % 1000)
    }
}

@Immutable
data class SbFilmScene(
    val storyboard: File? = null,
    val storyboardNahled: Nahled? = null,

    val postavy: List<LongMmRef> = emptyList(),

    val refModFotek: Map<String, RefModPostava> = emptyMap(),

    val dej: String = "",

    val pomer: LongMmPomer = LongMmPomer.NASIRKU,

    val megapixely: Float = SbPlatno.VYCHOZI_MP,

    val presnyPomer: Pair<Int, Int>? = null,

    val zdroj: SbZdroj = SbZdroj.STORYBOARD,

    val cilSekund: Int = SbFilmPlan.DELKA_AUTO,

    val panely: List<SbPanel> = emptyList(),
    val nazev: String = "",

    val casyZeStoryboardu: Boolean = false,

    val zadaniUseku: List<String> = emptyList(),

    val hlasy: Map<String, String> = emptyMap(),

    val vzhled: Map<String, String> = emptyMap(),

    val hudbaStyl: String = "",

    val hudbaPodReci: Int = cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_VYCHOZI,
    val model: SbModel = SbModel.TURBO,

    val krokyKvalita: Int = KVALITA_KROKY,

    val scenar: String = "",

    val kontinuita: String = "",

    val strih: List<SbTextStrihu> = emptyList(),

    val scenarOdhadem: Boolean = false,

    val panelyObrazku: Int = 0,

    val oknaScenare: Int = 0,

    val scenarPlanu: Int = 0,

    val nalezy: List<SbNalez> = emptyList(),

    val radku: Int = 0,
    val sloupcu: Int = 0,

    val jmenaFotek: Map<String, String> = emptyMap(),

    val jenTvar: Set<String> = emptySet(),

    val dialogyHiggs: Boolean = false,

    val zamcenaStopa: Boolean = false,

    val drziHlas: Boolean = false,

    val singularityVystup: SingularityVystup = SingularityVystup.HD,

    val hlasyMluvcich: Map<String, String> = emptyMap(),

    val hlasovyModel: String = HlasovyModel.HIGGS.klic,

    val modelReplik: Map<String, String> = emptyMap(),

    val nahravky: Map<String, String> = emptyMap(),

    val delkyStoryboardu: Map<Int, Double> = emptyMap(),

    val pametPromptu: List<SbPametPromptu> = emptyList(),

    val hraniceUseku: List<List<Int>> = emptyList(),

    val vernostReferenci: String = REF_MAX,

    val realismus: Boolean = false,

    val realismusSila: Float = REALISMUS_VYCHOZI,

    val detaily: Boolean = false,

    val detailySila: Float = cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI,

    val lory: List<SbLora> = emptyList(),

    val herectvi: SbHerectvi = SbHerectvi.AUTO,

    val otiskCteni: String = "",

    val otiskZadani: String = "",

    val puvodniVzhled: Map<String, String>? = null,

    val postavyKnihovny: List<PouzitiPostavy> = emptyList(),

    val knihovnaOdmitnute: Set<String> = emptySet(),

    val hlasKnihovnyOdmitnut: Set<String> = emptySet(),

    val vzhledListu: Map<String, String> = emptyMap(),

    val kreslitList: Boolean = false,

    val prostredi: LongMmRef? = null,

    val prostrediDeje: LongMmRef? = null,

    val rekvizityDeje: List<LongMmRef> = emptyList(),

    val popisyDeje: Map<String, String> = emptyMap(),

    val dejMista: String = "",
) {

    val kroky: Int
        get() = when (model) {
            SbModel.SINGULARITY -> SINGULARITY_KROKY
            SbModel.TURBO -> TURBO_KROKY
            SbModel.TRIPLUSDVA -> TRIPLUSDVA_KROKY
            SbModel.KVALITA -> krokyKvalita.coerceIn(KVALITA_MIN_KROKU, KVALITA_MAX_KROKU)
        }

    val platno: Resolution get() = SbPlatno.platno(pomer, megapixely)

    val useky: List<SbUsek> get() = SbFilmPlan.rozdel(SbDialogy.kusyPanelu(this), hraniceUseku)
    val sekundy: Double get() = panely.sumOf { it.sekundy }

    val seStoryboardem: Boolean get() = zdroj != SbZdroj.DEJ && storyboard != null

    val jedenZaber: Boolean get() = SbNavaznost.jedenZaber(kontinuita) || (zdroj == SbZdroj.DEJ && SbNavaznost.jedenZaber(dej)) ||

        SbNavaznost.celyFilmPokracuje(panely.map { it.popis })

    val sKnihovnou: Boolean get() = seStoryboardem

    fun jmenoFotky(f: File): String? =

        (jmenaFotek[f.absolutePath] ?: jmenaFotek[f.path.replace('\\', '/')] ?: jmenaFotek[f.name])?.takeIf { it.isNotBlank() }

    val uploadImages: List<File>
        get() = listOfNotNull(storyboard.takeIf { seStoryboardem }) + SbKnihovnaFilm.fotky(this).map { it.soubor } +
            SbMistoDeje.obrazky(this)

    val souboryMistaDeje: List<File> get() = listOfNotNull(prostrediDeje?.soubor) + rekvizityDeje.map { it.soubor }

    companion object {
        const val MAX_POSTAV = 3

        const val REF_MAX = "max"
        const val REF_VYVAZENE = "match"
        val REF_VOLBY = listOf(REF_VYVAZENE, REF_MAX)

        val DELKY = listOf(15, 30, 45)

        val DELKY_VOLBY = listOf(SbFilmPlan.DELKA_AUTO) + DELKY

        const val REALISMUS_MIN = 0.3f
        const val REALISMUS_MAX = 1.0f
        const val REALISMUS_KROK = 0.05f
        const val REALISMUS_VYCHOZI = 0.7f

        const val TURBO_KROKY = 8

        const val SINGULARITY_KROKY = 12

        const val TRIPLUSDVA_KROKY = 3

        const val KVALITA_KROKY = 10
        const val KVALITA_MIN_KROKU = 10
        const val KVALITA_MAX_KROKU = 30
    }
}

data class SbHudbaZadani(
    val zdrojId: String,

    val koren: String = "",
    val upravy: String = "",

    val dialogySoubor: String = "",
    val dialogySlozka: String = "",

    val prefix: String = cz.promptlab.h3video.comfy.SbHudbaBuilder.PREFIX,
    val soubor: String,
    val slozka: String,
    val styl: String,

    val podReciDb: Int,
    val sekundy: Double,
    val seed: Long,
    val prompt: String = "",
)

fun jdePridatHudbu(item: VideoItem, serverUmi: Boolean, historie: List<VideoItem> = emptyList()): Boolean =
    serverUmi && FilmVerze.jdeHudba(item, historie)

data class SbOstreniZadani(
    val zdrojId: String,

    val koren: String = "",
    val upravy: String = "",

    val prefix: String = "PocketSbFilm_ostry",
    val soubor: String,
    val slozka: String,

    val rozmery: String,
    val sekundy: Double,

    val zmereno: Boolean,
    val prompt: String = "",
    val seed: Long = 0L,

    val regen: Boolean = false,

    val repliky: List<cz.promptlab.h3video.comfy.SbRegenBuilder.Replika> = emptyList(),
)

fun jdeRegen(item: VideoItem, serverUmi: Boolean): Boolean =
    serverUmi && FilmVerze.jdeRegen(item)

fun jdeDoostrit(item: VideoItem, serverUmi: Boolean): Boolean =
    serverUmi && FilmVerze.jdeDoostrit(item)

data class SbPostprodukceZadani(

    val druh: String,

    val zdrojId: String,
    val soubor: String,
    val slozka: String,

    val koren: String,
    val upravy: String,

    val plan: String,

    val zvukKoren: String = "",
    val styl: String = cz.promptlab.h3video.comfy.SbPostprodukceBuilder.STYL_VYCHOZI,

    val sekundy: Double,
    val prompt: String = "",
    val seed: Long = 0L,
)

fun delkaProHudbu(item: VideoItem): Double =
    (if (item.filmSekundy > 0f) item.filmSekundy else item.seconds).toDouble()

fun sbLzePripravit(s: SbFilmScene): Boolean = when (s.zdroj) {
    SbZdroj.STORYBOARD -> s.storyboard != null
    SbZdroj.SCENAR -> s.storyboard != null && s.scenar.isNotBlank()
    SbZdroj.DEJ -> s.dej.isNotBlank() && s.postavy.isNotEmpty()
}

fun sbPripraveno(s: SbFilmScene): Boolean =
    s.zadaniUseku.isNotEmpty() && s.zadaniUseku.size == s.useky.size &&
        (s.zdroj != SbZdroj.SCENAR || otiskScenare(s.scenar) == s.scenarPlanu) &&

        SbPodklady.zadaniPlati(s)

fun sbTlacitkoPripravit(s: SbFilmScene): Boolean = sbHlavniKrok(s) != null

enum class SbKrok { PRIPRAVIT, NAPSAT, POKRACOVAT, NAMLUVIT }

fun sbHlavniKrok(s: SbFilmScene): SbKrok? = when {
    !sbLzePripravit(s) || sbPripraveno(s) -> null
    s.panely.isEmpty() || (s.zdroj == SbZdroj.SCENAR && otiskScenare(s.scenar) != s.scenarPlanu) ||
        !SbPodklady.cteniPlati(s) -> SbKrok.PRIPRAVIT
    fotkyProblem(s) != null -> null

    s.dialogyHiggs && SbDialogy.bezHlasu(s).isNotEmpty() -> null
    !SbKrokyKarty.hlasyHotove(s) -> SbKrok.NAMLUVIT
    s.nalezy.isNotEmpty() -> SbKrok.POKRACOVAT
    else -> SbKrok.NAPSAT
}

fun otiskScenare(t: String): Int = t.trim().hashCode()

fun sbFilmProblem(s: SbFilmScene): String? = when (s.zdroj) {
    SbZdroj.STORYBOARD -> when {
        s.storyboard == null -> t("Vyber obrázek se storyboardem.")
        s.panely.isEmpty() || !SbPodklady.cteniPlati(s) -> t("Nejdřív připrav film.")
        else -> fotkyProblem(s) ?: hlasyProblem(s) ?: scenarProblem(s)
    }

    SbZdroj.DEJ -> when {
        s.postavy.isEmpty() -> t("Přidej aspoň jednu fotku postavy.")
        s.dej.isBlank() && s.panely.isEmpty() -> t("Nejdřív napiš aspoň pár slov o tom, co se má dít.")
        s.panely.isEmpty() || !SbPodklady.cteniPlati(s) -> t("Nejdřív připrav film.")
        else -> fotkyProblem(s) ?: hlasyProblem(s) ?: scenarProblem(s)
    }
    SbZdroj.SCENAR -> when {
        s.storyboard == null -> t("Vyber obrázek se storyboardem.")
        s.scenar.isBlank() -> t("Vlož scénář.")
        s.panely.isEmpty() -> t("Nejdřív připrav film.")
        otiskScenare(s.scenar) != s.scenarPlanu -> t("Scénář se změnil. Připrav film znovu.")
        !SbPodklady.cteniPlati(s) -> t("Nejdřív připrav film.")
        else -> fotkyProblem(s) ?: hlasyProblem(s) ?: scenarProblem(s)
    }
}

private fun hlasyProblem(s: SbFilmScene): String? = when {
    SbKrokyKarty.hlasyHotove(s) -> null
    else -> SbDialogy.bezHlasu(s).firstOrNull()?.let { t("Vyber hlas pro %s.").format(it) }
        ?: SbDialogy.chybejici(s).firstOrNull()?.let { t("Namluv repliku „%s“.").format(it.text.take(40)) }
}

fun fotkyProblem(s: SbFilmScene): String? = when {
    s.postavy.none { s.jmenoFotky(it.soubor) == null } -> null
    s.zdroj == SbZdroj.DEJ && jmenaPostav(s).isEmpty() -> null
    else -> t("Urči, kdo je na fotce.")
}

fun jmenaPostav(s: SbFilmScene): List<String> {
    val zPlanu = s.panely.flatMap { SbFilmPrepis.repliky(it.repliky).map { r -> r.first } } + s.vzhled.keys

    val zeScenare = if (s.zdroj == SbZdroj.SCENAR && s.panely.isEmpty()) SbScenar.rozeber(s.scenar)?.let { c ->
        c.postavy.keys + c.okna.flatMap { o -> o.repliky.map { it.kdo } }
    }.orEmpty() else emptyList()

    val zDeje = if (s.zdroj == SbZdroj.DEJ) SbFilmPlan.jmenaZDeje(s.dej) else emptyList()
    return (zeScenare + zDeje + zPlanu).map { it.trim() }.filter { it.isNotBlank() && it != "Vypravěč" }
        .distinctBy { it.lowercase() }
}

private fun scenarProblem(s: SbFilmScene): String? = when {
    s.zadaniUseku.size != s.useky.size -> if (s.nalezy.isNotEmpty()) t("Zkontroluj záběry.") else t("Nejdřív napiš prompty.")
    s.zadaniUseku.any { it.isBlank() } -> t("Doplň prompty.")

    !SbPodklady.zadaniPlati(s) -> t("Nejdřív napiš prompty.")

    else -> SbPromptyTok.rozporyPanelu(s).firstOrNull()?.let { t("Prompt nesedí se storyboardem — %s Napiš prompty znovu.").format(it) }

        ?: SbStrihyPodleReci.problemy(s).firstOrNull()
}

val sbZdrojVolby: List<SbZdroj> = listOf(SbZdroj.STORYBOARD, SbZdroj.DEJ)

fun sbZdrojVolba(s: SbFilmScene): SbZdroj = if (s.zdroj == SbZdroj.SCENAR) SbZdroj.STORYBOARD else s.zdroj

fun sbZdrojProText(text: String): SbZdroj = if (text.isBlank()) SbZdroj.STORYBOARD else SbZdroj.SCENAR

fun sbJenPokyn(text: String): Boolean {
    val t = text.trim()
    if (t.length > SB_POKYN_MAX_ZNAKU) return false

    if (t.lines().any { Regex("""^\s*[\p{Lu}][\p{L} .'-]{0,30}:\s*\S""").containsMatchIn(it) }) return false
    return SbScenar.rozeber(t) == null
}

const val SB_POKYN_MAX_ZNAKU = 600

fun sbPrechodSeScenarem(z: SbZdroj, v: SbZdroj): Boolean =
    z != v && (z == SbZdroj.SCENAR || v == SbZdroj.SCENAR)

fun sbBezPlanuScenare(s: SbFilmScene): SbFilmScene =
    if (s.zdroj != SbZdroj.SCENAR) s
    else s.copy(hlasy = emptyMap(), vzhled = emptyMap(), kontinuita = "", strih = emptyList(),
        scenarOdhadem = false, panelyObrazku = 0, oknaScenare = 0, scenarPlanu = 0)

fun sbPrepniZdroj(s: SbFilmScene, v: SbZdroj): SbFilmScene =
    if (s.zdroj == v) s
    else s.copy(zdroj = v, panely = emptyList(), nazev = "", casyZeStoryboardu = false, zadaniUseku = emptyList()).let { n ->

        if (!sbPrechodSeScenarem(s.zdroj, v)) n
        else sbBezPlanuScenare(n.copy(zdroj = SbZdroj.SCENAR, nalezy = emptyList()))
            .copy(zdroj = v, hlasy = emptyMap(), vzhled = emptyMap(), kontinuita = "", strih = emptyList())
    }

fun sbVyberVolbu(s: SbFilmScene, v: SbZdroj): SbFilmScene =
    sbPrepniZdroj(s, if (v == SbZdroj.DEJ) SbZdroj.DEJ else sbZdrojProText(s.scenar))

fun sbNastavScenar(s: SbFilmScene, text: String): SbFilmScene = when {
    s.zdroj == SbZdroj.DEJ -> s.copy(scenar = text)

    s.zdroj == SbZdroj.STORYBOARD && text.isNotBlank() && sbJenPokyn(text) -> s.copy(scenar = text)
    else -> sbPrepniZdroj(s, sbZdrojProText(text)).copy(scenar = text)
}

fun sbCistaKarta(s: SbFilmScene): SbFilmScene = SbFilmScene(

    pomer = s.pomer, megapixely = s.megapixely, zdroj = if (s.zdroj == SbZdroj.SCENAR) SbZdroj.STORYBOARD else s.zdroj,
    cilSekund = s.cilSekund,
    model = s.model, krokyKvalita = s.krokyKvalita, hudbaPodReci = s.hudbaPodReci,
    vernostReferenci = s.vernostReferenci, realismus = s.realismus, realismusSila = s.realismusSila,
    detaily = s.detaily, detailySila = s.detailySila, herectvi = s.herectvi,
    lory = s.lory, dialogyHiggs = s.dialogyHiggs, zamcenaStopa = s.zamcenaStopa, drziHlas = s.drziHlas,
    singularityVystup = s.singularityVystup, hlasovyModel = s.hlasovyModel,
)

fun sbNormalizujZdroj(s: SbFilmScene): SbFilmScene = when {
    s.zdroj == SbZdroj.DEJ -> s

    s.zdroj == SbZdroj.STORYBOARD && s.scenar.isNotBlank() && !sbJenPokyn(s.scenar) -> s.copy(scenar = "")
    else -> sbPrepniZdroj(s, sbZdrojProText(s.scenar))
}

fun nactiMegapixely(j: org.json.JSONObject): Float {
    if (j.has("megapixely")) return j.optDouble("megapixely", SbPlatno.VYCHOZI_MP.toDouble()).toFloat()
    val pomer = runCatching { LongMmPomer.valueOf(j.optString("pomer")) }.getOrDefault(LongMmPomer.NASIRKU)
    val r = runCatching { SbRozliseni.valueOf(j.optString("rozliseni")) }.getOrDefault(SbRozliseni.R540)
        .let { if (!j.has("rozliseni_541") && it == SbRozliseni.R480) SbRozliseni.R540 else it }
    return SbPlatno.zRozliseni(r, pomer)
}

object SbFilmPrepis {

    private val REPLIKA_V_UVOZOVKACH = Regex("""(?<![\p{L}0-9])([\p{L}][\p{L}0-9 .'’-]{0,40}?)\s*:\s*[„"“«»]([^„“”"«»]+)[“”"«»]""")

    private val REPLIKA = Regex("""(?<![\p{L}0-9])([\p{L}][\p{L}0-9 .'’-]{0,40}?)\s*:\s*([^;]+?)\s*(?:;|$)""")

    private val EMOCE = setOf("emoce", "emotion", "emotions", "nálada", "nalada", "mood", "pocit", "pocity")

    private val TICHO = setOf("ticho", "silence", "none", "nikdo", "nobody", "no one", "n/a", "-", "—", "–")

    private val NE_MLUVCI = setOf(
        "děj", "dej", "akce", "popis", "poznámka", "poznamka", "scéna", "scena", "záběr", "zaber",
        "kamera", "titulek", "střih", "strih", "zvuk", "hudba", "ruch", "ruchy",
        "action", "plot", "description", "note", "notes", "scene", "shot", "camera", "caption",
        "direction", "stage direction", "sfx", "sound", "music",

        "text", "nápis", "napis", "sign",
    ) + EMOCE + TICHO

    fun jeMluvci(jmeno: String): Boolean =
        jmeno.trim().lowercase() !in NE_MLUVCI && !SbStitky.neniMluvci(jmeno) && SbFilmPlan.velikostZaberu(jmeno) == null

    private val VYPRAVEC = setOf(
        "vypravěč", "vypravěčka", "vypravec", "vypravecka", "narrator", "narration", "voiceover", "voice-over",
        "voice over", "vo", "v.o.", "rozprávač", "rozpravac", "hlas vypravěče", "komentář", "komentar",
    )

    const val JMENO_VYPRAVECE = "Vypravěč"

    fun jeVypravec(jmeno: String): Boolean =
        jmeno.trim().lowercase() in VYPRAVEC || SbStitky.druh(jmeno) == SbStitky.Druh.VYPRAVEC

    fun jePostava(jmeno: String): Boolean =
        jmeno.isNotBlank() && jeMluvci(jmeno) && !jeVypravec(jmeno) && !jmeno.trim().equals(SbFilmPlan.VYCHOZI_MLUVCI, ignoreCase = true) &&
            podaniMistoJmena(jmeno).let { it == null || it.first != null }

    private val SLOVESA_RECI = setOf(
        "říká", "řekne", "odpoví", "odpovídá", "dodá", "dodává", "zeptá", "ptá", "pronese", "prohodí", "opakuje",
        "šeptá", "zašeptá", "šeptne", "pošeptá", "špitne", "mumlá", "zamumlá", "brouká", "broukne", "zabrouká",
        "pobrukuje", "bručí", "zabručí", "mručí", "zamručí", "vrčí", "zavrčí", "zpívá", "zazpívá", "prozpěvuje",
        "notuje", "zanotuje", "křičí", "zakřičí", "vykřikne", "vykřikuje", "řve", "zařve", "volá", "zavolá", "zvolá",
        "ječí", "zaječí", "vzdychne", "vzdychá", "povzdechne", "hlesne", "sykne", "syčí", "zasyčí", "huhlá",
        "zahuhlá", "koktá", "zakoktá", "vyhrkne", "nadává", "zakleje", "směje", "zasměje", "naříká", "zanaříká",
        "kňučí", "zakňučí", "pípne", "drmolí", "breptá", "recituje", "přemýšlí", "myslí",
        "says", "asks", "replies", "answers", "whispers", "hums", "mutters", "murmurs", "mumbles", "shouts", "yells",
        "screams", "sings", "sighs", "laughs", "cries", "calls", "exclaims", "chants", "thinks",
        "whispering", "humming", "muttering", "murmuring", "mumbling", "shouting", "yelling", "singing", "sighing",
        "laughing", "calling", "chanting", "thinking",
    )

    private val SLOVESA_BEZ_PODANI = setOf("říká", "řekne", "says")

    private val PODANI_SAMO = setOf(
        "tiše", "potichu", "nahlas", "šeptem", "polohlasem", "hlasitě", "zpěvem", "softly", "quietly", "loudly", "whispered",
    )
    private val PODANI_DROBNA = setOf("si", "se", "pro", "sebe", "sám", "sama", "to", "a", "and", "himself", "herself", "to")

    private fun jePrislovce(slovo: String): Boolean =
        slovo.length >= 4 && (slovo.endsWith("ě") || slovo.endsWith("e") || slovo.endsWith("ky") || slovo.endsWith("ly") ||
            slovo.endsWith("em") || slovo in PODANI_SAMO)

    fun podaniMistoJmena(stitek: String, znami: Collection<String> = emptyList()): Pair<String?, String>? {
        val slova = stitek.trim().trim(':').trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (slova.isEmpty() || slova.size > 5) return null
        val male = slova.map { it.lowercase().trim(',', '.', '(', ')') }
        fun podani(z: List<String>): Boolean {
            if (z.isEmpty()) return false
            val sloveso = z.any { it in SLOVESA_RECI }
            if (!z.all { it in SLOVESA_RECI || it in PODANI_DROBNA || jePrislovce(it) }) return false
            return sloveso || (z.size == 1 && z[0] in PODANI_SAMO)
        }

        val znamy = znami.map { it.trim() }.filter { it.isNotBlank() }.sortedByDescending { it.length }
            .firstOrNull { z -> stitek.trim().lowercase().startsWith(z.lowercase() + " ") }
        val delkaJmena = when {
            znamy != null -> znamy.split(Regex("""\s+""")).size
            podani(male) -> 0

            slova.size >= 2 && slova[0].first().isUpperCase() && !jePrislovce(male[0]) && male[0] !in SLOVESA_RECI -> 1
            else -> return null
        }
        val zbytek = male.drop(delkaJmena)
        if (!podani(zbytek)) return null
        val jmeno = if (delkaJmena > 0) slova.take(delkaJmena).joinToString(" ") else null
        val text = zbytek.filterNot { it in SLOVESA_BEZ_PODANI }.joinToString(" ")
        return jmeno to text
    }

    fun podaniDoMluvciho(repliky: String, podani: String, popis: String, znami: Collection<String>): Pair<String, String> {
        val r = repliky(repliky)
        val nalezy = r.map { podaniMistoJmena(it.first, znami) }
        if (nalezy.all { it == null }) return repliky to podani
        val postavy = znami.map { it.trim() }.filter { it.isNotBlank() && podaniMistoJmena(it) == null }.distinctBy { it.lowercase() }
        val vPopisu = postavy.filter { z -> Regex("""(?iu)(?<![\p{L}])${Regex.escape(z)}(?![\p{L}])""").containsMatchIn(popis) }
        val postavaPanelu = vPopisu.singleOrNull() ?: postavy.singleOrNull() ?: SbFilmPlan.VYCHOZI_MLUVCI
        val puvodni = if (podani.isBlank()) emptyList() else podani.split(";").map { it.trim() }
        val nove = r.mapIndexed { i, (kdo, co) ->
            val n = nalezy[i]
            val p0 = puvodni.getOrNull(i).orEmpty()
            if (n == null) Triple(kdo, co, p0)
            else Triple(n.first ?: postavaPanelu, co, listOf(p0, n.second).filter { it.isNotBlank() }.joinToString(", "))
        }
        return nove.joinToString("; ") { (kdo, co, _) -> "$kdo: „$co“" } to
            (if (nove.all { it.third.isBlank() }) "" else nove.joinToString(";") { it.third })
    }

    fun vnitrniUvozovky(pole: String): String {
        if (pole.count { it in "\"„“”" } <= 2) return pole
        var zmena = false
        val kusy = pole.split(Regex("""(?<=["“”])\s*;\s*(?=(?:[^"„“”;:|]{1,40}:\s*)?["„“])""")).map { kus ->
            val m = Regex("""^(\s*(?:[^"„“”;:|]{1,40}:\s*)?)["„“](.*)["“”](\s*)$""").find(kus) ?: return@map kus
            val uvnitr = m.groupValues[2]

            if (uvnitr.count { it in "\"„“”" } % 2 == 0) kus
            else { zmena = true; m.groupValues[1] + "\"" + uvnitr.replace(Regex("""["„“”]"""), "'") + "\"" + m.groupValues[3] }
        }
        return if (zmena) kusy.joinToString("; ") else pole
    }

    fun prazdnaReplika(kus: String): Boolean {
        val t = kus.trim().trim('"', '„', '“', '”').trim()
        if (t.isEmpty() || t.lowercase() in TICHO) return true
        val m = Regex("""^([^:„“"«»]{1,40}):\s*(.*)$""").find(t) ?: return false
        val co = m.groupValues[2].trim().trim('"', '„', '“', '”', '(', ')').trim().trimEnd('.').lowercase()
        return co.isEmpty() || co in TICHO
    }

    private val CITACE = Regex("""[„“"«»][^„“”"«»]*(?:[“”"«»]|$)""")

    private val DALSI_STITEK = Regex("""(?<=[.!?…])\s+(?=[\p{Lu}][\p{L}0-9.'’-]*(?: [\p{L}0-9.'’-]+){0,2}\s*:\s)""")

    private val ZKRATKY_PRED_JMENEM = setOf("mr", "mrs", "ms", "dr", "st", "jr", "sr", "prof", "ing", "mgr", "mudr", "bc", "sv", "p", "pí")

    private fun bezUvozovek(text: String, citace: List<IntRange>, posun: Int = 0): List<Pair<Int, Pair<String, String>>> {

        val t = DALSI_STITEK.replace(text.replace('|', ';')) { m ->

            val predchozi = text.substring(0, m.range.first).substringAfterLast(' ')
            if (citace.any { (m.range.first + posun) in it } || predchozi.trimEnd('.').lowercase() in ZKRATKY_PRED_JMENEM) m.value
            else ";" + " ".repeat(m.value.length - 1)
        }
        return REPLIKA.findAll(t).filter { m -> citace.none { (m.groups[1]!!.range.first + posun) in it } }
            .map { m -> (m.range.first + posun) to (m.groupValues[1].trim() to m.groupValues[2].trim()) }.toList()
    }

    private fun vsechnyRepliky(text0: String): List<Pair<String, String>> {

        val text = SbStitky.sjednot(java.text.Normalizer.normalize(text0, java.text.Normalizer.Form.NFC))
        val shody = REPLIKA_V_UVOZOVKACH.findAll(text).toList()
        val vUvozovkach = shody.map { it.range.first to (it.groupValues[1].trim() to it.groupValues[2].trim()) }

        val citace = CITACE.findAll(text).map { it.range }.toList()
        val vysledek = if (vUvozovkach.isEmpty()) bezUvozovek(text, citace)
        else {

            val zbytky = mutableListOf<Pair<Int, Pair<String, String>>>()
            var od = 0
            for (m in shody + null) {
                val konec = m?.range?.first ?: text.length
                if (konec > od) {
                    val kus = text.substring(od, konec)
                    zbytky += bezUvozovek(kus, citace, od)
                        .filter { (_, p) -> !jeMluvci(p.first) || jeVypravec(p.first) }
                }
                od = m?.range?.last?.plus(1) ?: od
            }
            (vUvozovkach + zbytky).sortedBy { it.first }
        }
        return vysledek.map { it.second }
            .map { (kdo, co) ->

                val vnoreny = Regex("""^([\p{L}][\p{L} ]{0,20}?)\s*:\s*(.*)$""").find(co.trim())
                if (vnoreny != null && !jeMluvci(vnoreny.groupValues[1]) && vnoreny.groupValues[2].isNotBlank())
                    vnoreny.groupValues[1].trim() to vnoreny.groupValues[2].trim()
                else kdo to co
            }
            .filter { it.second.isNotBlank() && it.second.trim().trimEnd('.').lowercase() !in TICHO }
            .map { (kdo, co) -> opravMluvciho(kdo) to co }
    }

    fun repliky(text: String): List<Pair<String, String>> =
        vsechnyRepliky(text).filter { jeMluvci(it.first) }

    fun oddelDej(text0: String): Pair<String, String> {
        val text = SbStitky.sjednot(text0)
        val vse = vsechnyRepliky(text)
        val dej = vse.filterNot { jeMluvci(it.first) }
        if (dej.isEmpty()) return text to ""
        val sJmenem = vse.filter { jeMluvci(it.first) }

        val bezJmena = if (sJmenem.isNotEmpty()) emptyList() else {
            val zbytek = dej.fold(text) { t, (kdo, _) -> t.replace(Regex("""(?i)(?<![\p{L}])${Regex.escape(kdo)}\s*:\s*[^;|]*"""), " ") }
            Regex("""„[^“”"]*[“”"]|“[^”“]*[”“]|"[^"]*"|«[^»]*»|»[^«]*«""").findAll(zbytek)
                .map { it.value.trim('"', '„', '“', '”', '«', '»').trim() }.filter { t -> t.any { it.isLetter() } }.toList()
        }
        val repliky = (sJmenem.map { (kdo, co) -> "$kdo: „$co“" } + bezJmena.map { "\"$it\"" }).joinToString("; ")
        return repliky to dej.joinToString(" ") { (kdo, co) ->
            if (kdo.trim().lowercase() in EMOCE) "Mood: ${co.trimEnd('.')}." else co
        }
    }

    fun oddelTexty(text0: String): Pair<String, List<String>> {
        val text = SbStitky.sjednot(text0)
        val texty = vsechnyRepliky(text).filter { SbStitky.druh(it.first) == SbStitky.Druh.TEXT }
        if (texty.isEmpty()) return text0 to emptyList()
        var zbytek = text
        val stitky = texty.map { it.first }.distinct().sortedByDescending { it.length }
        for (st in stitky) {

            zbytek = Regex("""(?i)(?<![\p{L}\p{N}])${Regex.escape(st)}\s*:\s*(?:„[^“”"]*[“”"]|"[^"]*"|“[^”“]*[”“]|«[^»]*»|[^;|]*)\s*[;|]?""")
                .replace(zbytek, " ")
        }
        zbytek = zbytek.replace(Regex("""\s+"""), " ").trim().trim(';', '|').trim()
        return zbytek to texty.map { it.second.trim().trim('"', '„', '“', '”', '«', '»').trim() }.filter { it.isNotBlank() }
    }

    fun oddelVypraveni(text0: String): Pair<String, String> {
        val text = SbStitky.sjednot(text0)
        val vypraveni = vsechnyRepliky(text).filter { jeVypravec(it.first) }
        if (vypraveni.isEmpty()) return text0 to ""
        var zbytek = text

        val stitky = Regex("""(?<![\p{L}\p{N}])([\p{L}.\- ]{1,30})\s*:""").findAll(text)
            .map { it.groupValues[1].trim() }.filter { jeVypravec(it) }.distinct().toList()
        stitky.sortedByDescending { it.length }.forEach { st ->
            zbytek = Regex("""(?i)(?<![\p{L}\p{N}])${Regex.escape(st)}\s*:\s*(?:„[^“”"]*[“”"]|"[^"]*"|“[^”“]*[”“]|«[^»]*»|[^;|]*)\s*[;|]?""")
                .replace(zbytek, " ")
        }
        zbytek = zbytek.replace(Regex("""\s+"""), " ").trim().trim(';', '|').trim()
        val repliky = vypraveni.joinToString("; ") { (_, co) -> "$JMENO_VYPRAVECE: „${co.trim()}“" }
        return zbytek to repliky
    }

    fun sloucit(zCelku: String, zRadku: String, znama: Collection<String> = emptyList()): String {
        val a0 = repliky(zCelku)

        val vsechna0 = (znama + a0.map { it.first }).filter { it.isNotBlank() && it != SbFilmPlan.VYCHOZI_MLUVCI }.distinct()

        val vsechna = vsechna0.map { plneJmeno(it, vsechna0) ?: it }.distinctBy { it.lowercase() }

        val jmena = vsechna.filter { j -> vsechna.none { z -> z.length < j.length && znamaPostava(j, listOf(z)) != null } }
        val a = a0.map { (kdo, co) -> (znamaPostava(kdo, jmena) ?: kdo) to co }
        val b = if (zRadku.isBlank()) emptyList() else repliky(SbFilmPlan.sMluvcim(zRadku, SbFilmPlan.VYCHOZI_MLUVCI))
            .map { (kdo, co) -> (znamaPostava(kdo, jmena) ?: kdo) to co }
        if (b.isEmpty()) return if (a == a0) zCelku else a.joinToString("; ") { (kdo, co) -> "$kdo: „$co“" }

        val spojene = if (a.size == b.size) a.zip(b).map { (x, y) ->

            (if (y.first != SbFilmPlan.VYCHOZI_MLUVCI && (x.first == SbFilmPlan.VYCHOZI_MLUVCI || jmena.any { it.equals(y.first, ignoreCase = true) })) y.first else x.first) to y.second
        } else b
        return spojene.joinToString("; ") { (kdo, co) -> "$kdo: „${opravHacky(co)}“" }
    }

    fun znamaPostava(stitek: String, znama: Collection<String>): String? {
        val s = stitek.trim()
        plneJmeno(s, znama)?.let { return it }
        znama.firstOrNull { it.equals(s, ignoreCase = true) }?.let { return it }
        val slova = s.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (slova.size < 2) return null
        return znama.filter { z ->
            val zs = z.trim().split(Regex("""\s+"""))

            val zbytek = if (slova.take(zs.size).map { it.lowercase() } == zs.map { it.lowercase() }) slova.drop(zs.size) else slova.dropLast(zs.size)
            zbytek.none { w -> w.all { it.isDigit() } } &&
            zs.size < slova.size && (
                slova.take(zs.size).map { it.lowercase() } == zs.map { it.lowercase() } ||
                    slova.takeLast(zs.size).map { it.lowercase() } == zs.map { it.lowercase() })
        }.maxByOrNull { it.length }
    }

    private fun plneJmeno(stitek: String, znama: Collection<String>): String? {
        val kratke = stitek.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (kratke.isEmpty()) return null
        fun stejne(a: List<String>, b: List<String>) = a.map { it.lowercase() } == b.map { it.lowercase() }
        val kandidati = znama.filter { z ->
            val cele = z.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
            cele.size > kratke.size && cele.none { w -> w.any { it.isDigit() } } &&
                cele.all { w -> w.firstOrNull { it.isLetter() }?.isUpperCase() == true } &&
                (stejne(cele.take(kratke.size), kratke) || stejne(cele.takeLast(kratke.size), kratke))
        }.distinctBy { it.lowercase() }
        return kandidati.singleOrNull()
    }

    private fun normalizuj(t: String) = t.lowercase()
        .replace(Regex("""[„“”"«»‚‘’']"""), "").replace("…", "...")
        .replace(Regex("""\s+"""), " ").trim()

    fun slucCteni(
        panely: List<SbPrecteny>, radky: Map<Int, String>,

        postavy: Collection<String> = emptyList(),
    ): List<SbPrecteny> = panely.map { p ->
        val r = radky[p.cislo] ?: return@map p
        val znama = postavy + panely.flatMap { q -> repliky(q.repliky).map { it.first } }
        if (r.isNotBlank()) return@map p.copy(repliky = sloucit(p.repliky, r, znama.distinct()))
        val celek = repliky(p.repliky).map { normalizuj(it.second) }
        val uSouseda = radky.filterKeys { it != p.cislo }.values
            .flatMap { repliky(it) }.map { normalizuj(it.second) }
        if (celek.isNotEmpty() && celek.all { it in uSouseda }) p.copy(repliky = "") else p
    }

    fun opravObrazky(text: String, pocetObrazku: Int): String =
        Regex("""<Picture (\d+)>""").replace(text) { m ->
            if ((m.groupValues[1].toIntOrNull() ?: 0) in 1..maxOf(1, pocetObrazku)) m.value else "<Picture 1>"
        }

    private val CIZI_STOPA = Regex("""<(Audio|Video)\s*\d+>""")
    private val ODKAZ_ZABERU = Regex("""\[Shot (\d+)]""")
    private val REPLIKA_D = Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)

    fun vadnyPrepis(text: String, pocetZaberu: Int): Boolean =
        CIZI_STOPA.containsMatchIn(text) ||
            ODKAZ_ZABERU.findAll(text).any { (it.groupValues[1].toIntOrNull() ?: 0) > pocetZaberu }

    private fun ciziZaber(t: String, n: Int) =
        ODKAZ_ZABERU.findAll(t).any { (it.groupValues[1].toIntOrNull() ?: 0) > n }

    fun odstranCitaceReplik(text: String): String {
        val repliky = REPLIKA_D.findAll(text)
            .map { it.value.removePrefix("<d>").removeSuffix("</d>").replace(Regex("""^\s*\[[^\]]*]\s*"""), "").trim() }
            .filter { it.length >= 4 }.toSet()
        if (repliky.isEmpty()) return text
        fun cisti(usek: String): String = repliky.fold(usek) { acc, r ->
            val konec = if (r.last() in ".?!…") "." else ""
            Regex("""[,:]?\s*[“"„«]\s*""" + Regex.escape(r) + """\s*[”"“»]""").replace(acc, konec)
        }
        val out = StringBuilder()
        var od = 0
        REPLIKA_D.findAll(text).forEach { m ->
            out.append(cisti(text.substring(od, m.range.first))).append(m.value)
            od = m.range.last + 1
        }
        out.append(cisti(text.substring(od)))
        return out.toString()
    }

    fun bezUvozovekMimoD(text: String): String {
        val vUv = Regex("""[“„"«]([^“”"„«»<>\n]{1,120})[”“"»]""")
        val out = StringBuilder()
        var od = 0
        REPLIKA_D.findAll(text).forEach { m ->
            out.append(vUv.replace(text.substring(od, m.range.first)) { it.groupValues[1] }).append(m.value)
            od = m.range.last + 1
        }
        out.append(vUv.replace(text.substring(od)) { it.groupValues[1] })
        return out.toString()
    }

    private fun vety(t: String): List<String> {
        val chranene = REPLIKA_D.findAll(t).map { it.range }.toList()
        val out = mutableListOf<String>()
        var od = 0
        Regex("""(?<=[.!?])\s+""").findAll(t).forEach { m ->
            if (chranene.none { m.range.first in it }) {
                out += t.substring(od, m.range.last + 1)
                od = m.range.last + 1
            }
        }
        out += t.substring(od)
        return out
    }

    fun replikaNaZacatek(text: String): String = text.split("\n").joinToString("\n") { r ->
        if (!Regex("""^\s*\[Shot \d+]""").containsMatchIn(r)) return@joinToString r
        val v = vety(r).map { it.trim() }.filter { it.isNotEmpty() }
        val i = v.indexOfFirst { REPLIKA_D.containsMatchIn(it) }
        if (i < 2) return@joinToString r
        val presun = mutableListOf(i)
        if (i + 1 < v.size && !REPLIKA_D.containsMatchIn(v[i + 1]) && Regex("""(?i)\blips\b""").containsMatchIn(v[i + 1])) presun += i + 1
        val cast = presun.map { v[it].replace(Regex("""(?i),?\s+(as|when|until) the shot ends(?=[.!?]?$)"""), "") }
        val zbytek = v.filterIndexed { k, _ -> k !in presun }
        (listOf(zbytek[0]) + cast + zbytek.drop(1)).joinToString(" ")
    }

    fun ocistiPrepis(puvodni: String, pocetZaberu: Int): String {
        val text = odstranCitaceReplik(puvodni)
        if (!vadnyPrepis(text, pocetZaberu)) return text
        val radky = text.split("\n").mapNotNull { r ->
            val bezD = REPLIKA_D.replace(r, "")

            val zacatek = Regex("""^\s*\[Shot (\d+)]""").find(r)?.groupValues?.get(1)?.toIntOrNull()
            if (zacatek != null && zacatek > pocetZaberu && bezD == r) return@mapNotNull null

            if (Regex("""^\s*<(Audio|Video)\s*\d+>""").containsMatchIn(r)) return@mapNotNull null
            if (!CIZI_STOPA.containsMatchIn(bezD) && !ciziZaber(bezD, pocetZaberu)) return@mapNotNull r

            var s = Regex("""\(appears in ([^)]*)\)""").replace(r) { m ->
                val zbyle = ODKAZ_ZABERU.findAll(m.groupValues[1]).map { it.groupValues[1].toInt() }
                    .filter { it <= pocetZaberu }.toList()
                if (zbyle.isEmpty()) "" else "(appears in ${zbyle.joinToString(", ") { "[Shot $it]" }})"
            }.replace(Regex("""\s+:"""), ":")

            s = vety(s).filter { v ->
                val vBezD = REPLIKA_D.replace(v, "")
                vBezD != v || (!CIZI_STOPA.containsMatchIn(vBezD) && !ciziZaber(vBezD, pocetZaberu))
            }.joinToString("").trimEnd()
            s.ifBlank { null }
        }

        val out = mutableListOf<String>()
        radky.forEachIndexed { i, r ->
            out += r
            val pole = Regex("""^[a-z_]+:$""").matches(r.trim())
            val dalsi = radky.getOrNull(i + 1)
            if (pole && (dalsi == null || dalsi.isBlank() || Regex("""^[a-z_]+:$""").matches(dalsi.trim()))) out += "N/A"
        }
        return out.joinToString("\n")
    }

    fun opravHacky(text: String): String =
        text.replace(Regex("""t[’'ʼ´`](?=\s|[.,!?…“”"]|$)"""), "ť").replace(Regex("""d[’'ʼ´`](?=\s|[.,!?…“”"]|$)"""), "ď")

            .replace(Regex("""(?<![\p{L}])([Oo]d)?([Tt])ěď(?![\p{L}])""")) { it.groupValues[1] + it.groupValues[2] + "eď" }

    fun opravMluvciho(jmeno: String): String = when {
        jmeno == "Al" -> "AI"

        jmeno.trim().lowercase() in ZAJMENA -> SbFilmPlan.VYCHOZI_MLUVCI

        jeVypravec(jmeno) -> JMENO_VYPRAVECE

        SbStitky.druh(jmeno) == SbStitky.Druh.DIALOG -> SbFilmPlan.VYCHOZI_MLUVCI

        SbStitky.druh(jmeno) == SbStitky.Druh.AUDIO -> JMENO_VYPRAVECE
        else -> jmeno
    }

    private val ZAJMENA = setOf(
        "já", "ja", "ty", "my", "vy", "mluvčí",
        "i", "you", "we", "they", "speaker", "unknown", "?",
    )

    fun chybejiciRepliky(prompt: String, usek: SbUsek): List<String> {
        fun n(t: String) = t.lowercase().replace(Regex("""[„“”"«».,!?…:;–—\-]"""), " ").replace(Regex("""\s+"""), " ").trim()

        val i = prompt.indexOf("detailed_description:")
        val zabery = if (i >= 0) prompt.substring(i) else prompt
        val d = Regex("""<d>(.*?)</d>""", RegexOption.DOT_MATCHES_ALL).findAll(zabery)
            .map { n(it.groupValues[1].replace(Regex("""^\s*\[[^\]]*]\s*"""), "")) }.toList()
        val spojene = d.indices.flatMap { i -> (i until minOf(d.size, i + 3)).map { j -> d.subList(i, j + 1).joinToString(" ") } }
        fun je(r: String): Boolean {
            val x = n(r)
            if (x.isEmpty()) return true
            return spojene.any { it == x || Regex("""(?<![\p{L}])""" + Regex.escape(x) + """(?![\p{L}])""").containsMatchIn(it) }
        }
        return usek.panely.flatMap { repliky(it.repliky) }.map { it.second }.filterNot { je(it) }
    }

    fun doplnD(text: String, usek: SbUsek, jazyk: String?, idMluvcich: Map<String, String>): String {
        var out = text
        val jazykD = jazyk ?: jazykFilmu(usek.panely) ?: "Czech"
        val chybi = chybejiciRepliky(out, usek).toSet()
        if (chybi.isEmpty()) return out
        usek.panely.flatMap { repliky(it.repliky) }.filter { it.second in chybi }.forEach { (kdo, r) ->
            val cista = r.trim()
            val vD = REPLIKA_D.findAll(out).map { it.range }.toList()
            val od = out.indexOf("detailed_description:").takeIf { it >= 0 } ?: 0
            val kandidati = listOf(cista, cista.trimEnd('.', '!', '?', '…').trim()).filter { it.length >= 2 }.distinct()
            val nalez = kandidati.firstNotNullOfOrNull { k ->
                Regex("""[“„"«»]?""" + Regex.escape(k) + """[.!?…]*[”“"»]?""").findAll(out)
                    .filter { m -> vD.none { m.range.first in it } }
                    .sortedBy { if (it.range.first >= od) 0 else 1 }
                    .firstOrNull()
            } ?: return@forEach
            val pred = out.substring(maxOf(0, nalez.range.first - 24), nalez.range.first)
            val id = idMluvcich[kdo]?.takeIf { !pred.contains("($it)") }?.let { "($it) " }.orEmpty()
            out = out.replaceRange(nalez.range, "$id<d>[$jazykD] $cista</d>")
        }
        return out
    }

    fun doplnIdMluvciho(text: String, idMluvcich: Map<String, String>): String {
        val id = idMluvcich.values.distinct().singleOrNull() ?: return text
        val sb = StringBuilder()
        var od = 0
        REPLIKA_D.findAll(text).forEach { m ->
            val pred = text.substring(od, m.range.first)
            sb.append(pred)
            if (!text.substring(maxOf(0, m.range.first - 40), m.range.first).contains(Regex("""\(S\d+\)"""))) sb.append("($id) ")
            sb.append(m.value)
            od = m.range.last + 1
        }
        return sb.append(text.substring(od)).toString()
    }

    fun bezDuplicitD(text: String): String {
        val i = text.indexOf("detailed_description:")
        if (i < 0) return text
        fun obsah(d: String) = d.removePrefix("<d>").removeSuffix("</d>").replace(Regex("""^\s*\[[^\]]*]\s*"""), "").trim()
        val vZaberech = REPLIKA_D.findAll(text.substring(i)).map { obsah(it.value) }.toSet()
        val hlava = REPLIKA_D.replace(text.substring(0, i)) { m -> if (obsah(m.value) in vZaberech) "the line" else m.value }
        return hlava + text.substring(i)
    }

    private val SOUCASNE_VETA = Regex("""\b(Simultaneously|At the same time|Meanwhile|Concurrently)\b,?""")
    private val SOUCASNE = Regex("""\b(simultaneously|at the same time|meanwhile|concurrently)\b""")

    fun postupneRepliky(text: String): String {
        val i = text.indexOf("detailed_description:")
        if (i < 0) return text
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, i) }.filter { it > 0 }.minOrNull() ?: text.length
        val dd = text.substring(i, konec)
        val znacky = SbZnackaZaberu.ZNACKA.findAll(dd).map { it.range.first }.toList()
        if (znacky.isEmpty()) return text
        val sb = StringBuilder(text.substring(0, i)).append(dd.substring(0, znacky.first()))
        znacky.forEachIndexed { k, od ->
            val zaber = dd.substring(od, znacky.getOrNull(k + 1) ?: dd.length)
            if (REPLIKA_D.findAll(zaber).count() < 2) { sb.append(zaber); return@forEachIndexed }
            fun oprav(kus: String) = SOUCASNE.replace(SOUCASNE_VETA.replace(kus, "Then, after the previous line ends,"), "then")
            var p = 0
            REPLIKA_D.findAll(zaber).forEach { m ->
                sb.append(oprav(zaber.substring(p, m.range.first))).append(m.value)
                p = m.range.last + 1
            }
            sb.append(oprav(zaber.substring(p)))
        }
        return sb.append(text.substring(konec)).toString()
    }

    private val HOLA_ZNACKA = Regex("""(?<![<\w])Subject\s+(\d+)(?!\s*>)""")

    private val POZADI_FOTKY = Regex(
        """,?\s*(?:(?:standing|sitting|posed|shown|photographed)\s+(?:in\s+profile\s+)?)?""" +
            """(?:against|on|in\s+front\s+of|before)\s+(?:a|an|the)\s+""" +
            """(?:[\w-]+\s+){0,4}(?:background|backdrop)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun opravZnackyAPozadi(text: String): String {
        fun oprav(kus: String) = HOLA_ZNACKA.replace(kus) { "<Subject ${it.groupValues[1]}>" }.split("\n").joinToString("\n") { r ->
            if (r.trimStart().startsWith("<Subject")) POZADI_FOTKY.replace(r, "").replace(Regex("""\s+([,.])"""), "$1") else r
        }
        val sb = StringBuilder()
        var od = 0
        REPLIKA_D.findAll(text).forEach { m ->
            sb.append(oprav(text.substring(od, m.range.first))).append(m.value)
            od = m.range.last + 1
        }
        return sb.append(oprav(text.substring(od))).toString()
    }

    fun hlidkaSNahravkami(hlidka: String, mluvci: List<String>, herectvi: SbHerectvi = SbHerectvi.AUTO): String {
        if (mluvci.isEmpty()) return hlidka

        val pokyn = if (herectvi == SbHerectvi.AUTO) "The spoken lines of ${mluvci.joinToString(", ")} come with recorded voices supplied separately: " +
            "never describe their voice, pitch or tone — write only the facial expression and delivery before each line."
        else "The spoken lines of ${mluvci.joinToString(", ")} come with recorded voices supplied separately: " +
            "never describe the timbre, natural pitch or age of their voice (deep, high, husky, young), but before each line " +
            "always write the full acting direction — the emotion, how loud and how fast, how the voice rises, drops or breaks " +
            "and the stressed word (for example \"leans in and says slowly in a mock-sweet drawl, stressing the word 'passive'\" " +
            "or \"slams the table and says, shouting furiously, his voice cracking on the last word\")."

        var bezPodani = hlidka
        for (kdo in mluvci) {
            bezPodani = Regex("""((?:spoken|sung) right as this shot begins: ${Regex.escape(kdo)} \(S\d+\)), [^\n<]*?,( says| \w)""")
                .replace(bezPodani) { it.groupValues[1] + it.groupValues[2] }
        }
        val konec = bezPodani.lastIndexOf(']')
        return if (konec < 0) "$bezPodani $pokyn" else bezPodani.substring(0, konec).trimEnd() + "\n$pokyn\n" + bezPodani.substring(konec)
    }

    fun jazykFilmu(panely: List<SbPanel>): String? =
        jazykReplik(panely.flatMap { repliky(it.repliky) }.filter { !jeVypravec(it.first) }.map { it.second })

            ?: jazykReplik(panely.flatMap { repliky(it.repliky) }.map { it.second })

    private val CS_SK_PISMENA = "áäčďéěíĺľňóôŕřšťúůýžÁÄČĎÉĚÍĹĽŇÓÔŔŘŠŤÚŮÝŽ"
    private val SLOVENSKE_ZNAKY = Regex("[ôäľĺŕÔÄĽĹŔ]")

    private val CESKA_SLOVA = setOf(
        "jsem", "jsi", "jsme", "jste", "jsou", "není", "nejsem", "také", "taky", "tady", "teď", "když", "proč", "jak",
        "něco", "nic", "ještě", "jen", "protože", "mě", "mně", "bude", "budu", "který", "která", "které",
        "tohle", "tenhle", "vždycky", "děkuju", "děkuji", "dobře", "ano", "kdo", "co", "se",

        "pojď", "pojd", "pojďme", "pojdme", "sem", "tam", "kam", "odkud", "děláš", "delas", "máš", "mas",
        "mám", "mam", "můžeš", "muzes", "můžeme", "muzeme", "chci", "nechci", "musím", "musim", "musíš", "musis",
        "počkej", "pockej", "jdeme", "jdu", "jdeš", "jdes", "vidíš", "vidis", "slyšíš", "slysis", "prosím", "prosim",
    )

    private val SLOVENSKE_SLOVA = setOf(
        "som", "sme", "ste", "sú", "nie", "aj", "ešte", "tiež", "len", "čo", "ako", "keď", "prečo", "teraz", "veľmi",
        "ďakujem", "áno", "ideme", "pešo", "ktorý", "ktorá", "ktoré", "sa", "môžem", "môžeš", "bývam", "poďme", "kto",
    )

    private val ANGLICKA_SLOVA = setOf(
        "the", "you", "your", "i", "i'm", "it", "it's", "is", "are", "was", "were", "what", "why", "where", "who", "how",
        "ready", "maybe", "yes", "again", "still", "try", "almost", "check", "gone", "worth", "absolutely", "okay", "ok",
        "please", "thanks", "thank", "hello", "hi", "don't", "can't", "let's", "we", "they", "this", "that", "here",
        "there", "now", "come", "go", "look", "wait", "stop", "help", "good", "great", "nice", "sorry", "me", "my", "our",
        "with", "for", "and", "of", "in", "at", "not", "have", "has", "will", "would", "can", "could", "all", "just",
        "so", "too", "very", "one", "two", "locked", "pull", "push", "open", "years", "training", "genius", "cookie",
    )

    fun jazykReplik(texty: List<String>): String? {
        if (texty.isEmpty()) return null
        val t = texty.joinToString(" ")
        if (t.any { it.isLetter() && it.code > 127 && it !in CS_SK_PISMENA }) return null
        val slova = Regex("""[\p{L}']+""").findAll(t.replace('’', '\'').lowercase()).map { it.value }.toList()
        val sk = slova.count { it in SLOVENSKE_SLOVA } + if (SLOVENSKE_ZNAKY.containsMatchIn(t)) 2 else 0
        val cs = slova.count { it in CESKA_SLOVA } + if (Regex("[ěřůĚŘŮ]").containsMatchIn(t)) 2 else 0
        if (sk > cs) return "Slovak"
        if (cs > 0 || t.any { it in CS_SK_PISMENA }) return if (sk > 0 && cs == 0) "Slovak" else "Czech"
        val en = slova.count { it in ANGLICKA_SLOVA }
        return if (en >= 1 && en * 4 >= slova.size) "English" else null
    }

    fun jazykFilmu(s: SbFilmScene): String? = jazykFilmu(s.panely)
        ?: if (s.zdroj == SbZdroj.SCENAR && s.panely.any { repliky(it.repliky).isNotEmpty() })
            jazykReplik(listOf(s.scenar))
        else null

    fun idMluvcich(panely: List<SbPanel>): Map<String, String> {
        val mluvci = panely.flatMap { repliky(it.repliky).map { r -> r.first } }.distinct()

        val vlastni = mluvci.filter { Regex("""S\d{1,2}""").matches(it) }.associateWith { it }
        val volna = generateSequence(1) { it + 1 }.map { "S$it" }.filter { it !in vlastni.values }.iterator()
        return mluvci.associateWith { vlastni[it] ?: volna.next() }
    }

    fun zadani(scene: SbFilmScene, k: Int, n: Int): String {
        val dej = scene.dej.trim()
        val cast = if (n > 1) "Part ${k + 1} of $n of one continuous film" else "A short film"
        return when {
            scene.zdroj == SbZdroj.SCENAR -> "$cast, told by the storyboard in <Picture 1>."
            dej.isNotEmpty() -> "$cast. The whole story: $dej"
            scene.seStoryboardem -> "$cast, told by the storyboard in <Picture 1>."
            else -> "$cast."
        }
    }

    fun jenTvar(jenTvarFotek: List<Boolean>, prvniPostava: Int, jmena: List<String>, seStoryboardem: Boolean = true): String {
        val obr = jenTvarFotek.withIndex().filter { it.value }.map { it.index }
        if (obr.isEmpty()) return ""

        if (!seStoryboardem) return obr.joinToString("") { i ->
            val kdo = jmena.getOrNull(i) ?: "this character"
            " Exception for <Picture ${prvniPostava + i}>: it gives only $kdo's face (face shape, eyes, nose, mouth and " +
                "eyebrows); $kdo's body, build, hair and clothing are as the story and the shot descriptions say, and " +
                "in retention_analysis mark <Picture ${prvniPostava + i}> as attribute_transfer - the facial identity is " +
                "transferred onto $kdo."
        }
        return obr.joinToString("") { i ->
            val kdo = jmena.getOrNull(i) ?: "this character"

            " Exception for <Picture ${prvniPostava + i}>: define $kdo in subject_definitions as the character whose " +
                "body, build, skin and its texture, hair, fur and clothing come from the storyboard in <Picture 1> and " +
                "whose face (face shape, eyes, nose, mouth and eyebrows) comes from <Picture ${prvniPostava + i}>; in " +
                "retention_analysis mark <Picture ${prvniPostava + i}> as attribute_transfer - the facial identity is " +
                "transferred onto $kdo."
        }
    }

    private val ZVUK_V_POPISU = Regex("""\s*Sound:\s*([^\n]+?)\s*$""")
    private val OBECNE = listOf(
        "old woman", "old man", "young woman", "young man", "little girl", "little boy",
        "woman", "man", "girl", "boy", "lady", "guy", "person", "creature", "monster", "figure", "character",
    )

    fun jedinaPostava(
        popisy: List<String>, mluvci: Collection<String>, fotky: List<String>, vzhled: Collection<String>,
    ): Pair<Regex, String>? {
        val jmena = (mluvci + fotky).map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
        if (jmena.size != 1 || vzhled.any { v -> !v.equals(jmena[0], ignoreCase = true) }) return null
        val jmeno = jmena[0]
        val vzor = Regex("""\b[Tt]he (${OBECNE.joinToString("|")})\b""")
        val pouzite = popisy.flatMap { p -> vzor.findAll(p).map { it.groupValues[1].lowercase() }.toList() }.toSet()
        if (pouzite.size != 1) return null
        return Regex("""\b[Tt]he ${Regex.escape(pouzite.first())}\b""") to jmeno
    }

    fun knihovnaVZadani(
        jmenaFotek: List<String>, jenTvarFotek: List<Boolean>, prvniPostava: Int,
        knihovna: List<SbKnihovnaFilm.Skupina>, seStoryboardem: Boolean, idMluvcich: Map<String, String>,
    ): String {
        fun obr(n: Int) = "<Picture $n>"
        fun vycet(x: List<String>) = if (x.size <= 1) x.joinToString() else x.dropLast(1).joinToString(", ") + " and " + x.last()
        val knihovni = knihovna.flatMap { g -> g.obrazky.map { it.first } }.toSet()
        val rucni = jmenaFotek.indices.filter { (prvniPostava + it) !in knihovni }
        val sb = StringBuilder(" ")
        val kdo = rucni.map { "${obr(prvniPostava + it)} is ${jmenaFotek[it]}" } + knihovna.map { g ->
            val o = g.obrazky.map { obr(it.first) }
            if (o.size == 1) "${o[0]} is ${g.jmeno}" else "${vycet(o)} all show ${g.jmeno}"
        }
        sb.append(kdo.joinToString(", "))
        sb.append(": define each of them in subject_definitions as ONE <Subject K> taken from all of their own pictures, ")
        sb.append("never as separate subjects, and keep them identical in every shot.")
        val celeRucni = rucni.filter { !jenTvarFotek.getOrElse(it) { false } }
        if (celeRucni.isNotEmpty()) sb.append(" ").append(vycet(celeRucni.map { obr(prvniPostava + it) }))
            .append(if (celeRucni.size == 1) " gives" else " give").append(" the face, hair, body and clothing.")
        knihovna.filter { !it.jenTvar }.forEach { g ->
            fun role(r: RoleFotky) = g.obrazky.filter { it.second == r }.map { "Picture ${it.first}" }
            val casti = listOf(
                RoleFotky.TVAR to "the face and hair", RoleFotky.CELA to "the body and build",
                RoleFotky.OBLECENI to "the outfit (clothing only, never the face, hair, body or pose of anyone wearing it)",
            ).mapNotNull { (r, co) -> role(r).takeIf { it.isNotEmpty() }?.let { it to co } }
            casti.forEachIndexed { i, (o, co) ->
                sb.append(if (i == 0) " For ${g.jmeno}, " else ", ").append(vycet(o)).append(" ")
                if (i == 0) sb.append(if (o.size == 1) "gives " else "give ")
                sb.append(co)
            }
            if (casti.isNotEmpty()) sb.append(".")
        }
        if (seStoryboardem) {
            sb.append(" Their pictures give only the person; the setting, props, poses and framing of every shot come from ")
            sb.append("the storyboard in <Picture 1>.")
            val cele = knihovna.filter { !it.jenTvar }.map { it.jmeno }
            if (cele.isNotEmpty()) sb.append(" The storyboard drawing gives ${vycet(cele)} only the place, pose and framing ")
                .append("in each shot; the face, hair, body and clothing come only from their own pictures and their looks below.")
        }

        val jenTvarVse = jmenaFotek.indices.map { i ->
            jenTvarFotek.getOrElse(i) { false } || knihovna.any { g -> g.jenTvar && g.obrazky.any { it.first == prvniPostava + i } }
        }
        sb.append(jenTvar(jenTvarVse, prvniPostava, jmenaFotek, seStoryboardem))

        val mluvci = idMluvcich.entries.sortedBy { it.value.drop(1).toIntOrNull() ?: Int.MAX_VALUE }.map { it.key }
        val lide = (mluvci + jmenaFotek).distinctBy { it.lowercase() }
        val radky = lide.mapIndexed { i, jm ->
            val sk = idMluvcich.entries.firstOrNull { it.key.equals(jm, ignoreCase = true) }?.value?.let { " ($it)" }.orEmpty()
            val o = jmenaFotek.indices.filter { jmenaFotek[it].equals(jm, ignoreCase = true) }.map { obr(prvniPostava + it) }
            "$jm = <Subject ${i + 1}>$sk" + (if (o.isEmpty()) "" else " from ${vycet(o)}")
        }
        sb.append(" Subject numbers for the whole film, the same in every part: ").append(radky.joinToString(", "))
        sb.append(". Start each subject_definitions line exactly like this (\"<Subject K> is NAME from <Picture N>\") ")
        sb.append("and give each character only the looks of its own name.")
        return sb.toString()
    }

    fun tabulkaSubjektu(jmenaFotek: List<String>, prvniPostava: Int, idMluvcich: Map<String, String>): String {
        if (jmenaFotek.isEmpty()) return ""
        val mluvci = idMluvcich.entries.sortedBy { it.value.drop(1).toIntOrNull() ?: Int.MAX_VALUE }.map { it.key }
        val lide = (mluvci + jmenaFotek).distinctBy { it.lowercase() }
        if (lide.size < 2) return ""
        val radky = lide.mapIndexed { i, jm ->
            val sk = idMluvcich.entries.firstOrNull { it.key.equals(jm, ignoreCase = true) }?.value?.let { " ($it)" }.orEmpty()
            val obr = jmenaFotek.indexOfFirst { it.equals(jm, ignoreCase = true) }.takeIf { it >= 0 }
                ?.let { " from <Picture ${prvniPostava + it}>" }.orEmpty()
            "$jm = <Subject ${i + 1}>$sk$obr"
        }

        val bezFotky = lide.filter { jm -> jmenaFotek.none { it.equals(jm, ignoreCase = true) } }
        val bezVeta = if (bezFotky.isEmpty()) "" else " " + bezFotky.joinToString(" and ") +
            (if (bezFotky.size == 1) " has" else " have") + " no picture: describe them only in words and never connect them to any <Picture N>."
        return " Subject numbers for the whole film, the same in every part: " + radky.joinToString(", ") +
            ". Start each subject_definitions line exactly like this (\"<Subject K> is NAME from <Picture N>\") " +
            "and give each character only the looks of its own name." + bezVeta
    }

    const val SUBJEKTY_JEN_POSTAVY = "\nOnly the characters are <Subject K> entries in subject_definitions: the setting, the furniture and " +
        "props, the storyboard sheet and the camera are described in the shots but are never a <Subject K>. " +
        "Lettering drawn in the panels (signs, labels, captions) is not part of the video: describe the object, " +
        "not the words on it, and put no readable text anywhere in the shots."

    val KONEC_DO_CERNE = Regex("""(?iu)do\s+čern|cut\s+to\s+black|fade\s+(?:out|to\s+black)|stmívačka""")
    private val KONCETINY_PANELU = Regex("""(?i)\b(?:hands?|arms|legs|feet|foot)\b""")

    private val VIC_KONCETIN = Regex(
        """(?i)\b(?:(?:three|four|five|six|seven|eight|many|extra|additional|multiple|third|second|fourth)\s+(?:pairs?\s+of\s+)?(?:hands|arms|legs)|""" +
            """(?:hands|arms|legs|feet)\s+(?:also|too)\b|all (?:his|her|their) (?:hands|arms) and (?:legs|feet))""",
    )

    fun zpivaneRepliky(p: SbPanel): List<String> {
        val podani = if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() }
        return repliky(p.repliky).mapIndexedNotNull { r, (_, text) ->
            text.takeIf { SbZpev.jeZpev(podani.getOrNull(r)?.takeIf { it.isNotBlank() }, text) }
        }
    }

    fun hlidka(
        pocetObrazku: Int, usek: SbUsek, k: Int, n: Int, seStoryboardem: Boolean = true,
        idMluvcich: Map<String, String> = idMluvcich(usek.panely),

        jazykFilmu: String? = jazykFilmu(usek.panely),

        hlasy: Map<String, String> = emptyMap(),

        predchozi: SbPanel? = null,

        vzhled: Map<String, String> = emptyMap(),

        kontinuita: String = "",

        jmenaFotek: List<String> = emptyList(),

        vzhledSeMeni: Boolean = false,

        jenTvarFotek: List<Boolean> = emptyList(),

        zeScenare: Boolean = false,

        popisyFilmu: List<String> = emptyList(),

        knihovna: List<SbKnihovnaFilm.Skupina> = emptyList(),

        herectvi: SbHerectvi = SbHerectvi.AUTO,

        jedenZaberNavic: Boolean = false,

        misto: SbMistoDeje.Misto? = null,

        postavyMista: List<SbMistoDeje.Postava> = emptyList(),

        tvareRozmazane: Boolean = false,
    ): String {

        val jedina = if (zeScenare) null else jedinaPostava(popisyFilmu, idMluvcich.keys, jmenaFotek, vzhled.keys)

        val jedenZaber = SbNavaznost.jedenZaber(kontinuita) || jedenZaberNavic

        val akceFilmu = popisyFilmu.isEmpty() || popisyFilmu.any { SbNavaznost.jeRychlaAkce(it) }
        fun popisPanelu(p: SbPanel): Pair<String, String> {
            val popis0 = jedina?.let { (obecne, jmeno) -> obecne.replace(p.popis, Regex.escapeReplacement(jmeno)) } ?: p.popis

            val popis = if (!seStoryboardem) SbDejPravidla.pohledNaDruheho(popis0, idMluvcich.keys.toList()) else popis0

            if (zeScenare || p.zvuk.isNotBlank()) return popis to p.zvuk
            val z = ZVUK_V_POPISU.find(popis) ?: return popis to ""
            return popis.removeRange(z.range).trim() to z.groupValues[1].trim()
        }
        val sb = StringBuilder("\n\n[There are exactly $pocetObrazku reference images and nothing else: ")
        sb.append((1..pocetObrazku).joinToString(", ") { "<Picture $it>" }).append(". ")
        val prvniPostava = if (seStoryboardem) 2 else 1

        val obrazkuPostav = pocetObrazku - (misto?.pocet ?: 0)
        if (seStoryboardem && jedenZaber) {

            sb.append("<Picture 1> is a storyboard reference: it shows the character, the places, the route and the look of the film. ")

            if (akceFilmu)
                sb.append("The camera follows the action in one continuous tracking shot instead of reproducing the framing of each panel. ")
            else sb.append("The scene plays as one continuous shot instead of reproducing the framing of each panel. ")
            sb.append("It is not a frame of the video.")
        } else if (seStoryboardem) {
            sb.append("<Picture 1> is a storyboard reference: it defines the viewpoint, subject placement ")
            sb.append("and look of these shots. It is not a frame of the video.")
            if (tvareRozmazane) sb.append(SbTvareListu.VETA)
        }
        if (knihovna.isNotEmpty() && obrazkuPostav >= prvniPostava && jmenaFotek.size == obrazkuPostav - prvniPostava + 1) {
            sb.append(knihovnaVZadani(jmenaFotek, jenTvarFotek, prvniPostava, knihovna, seStoryboardem, idMluvcich))
        } else if (obrazkuPostav >= prvniPostava && jmenaFotek.size == obrazkuPostav - prvniPostava + 1) {
            sb.append(" ").append(jmenaFotek.mapIndexed { i, j -> "<Picture ${prvniPostava + i}> is $j" }.joinToString(", "))

            val cele = jmenaFotek.indices.filter { !jenTvarFotek.getOrElse(it) { false } }
            if (cele.size == jmenaFotek.size) {
                sb.append(": define each of them in subject_definitions as a <Subject K> with the face, hair, body and ")
                sb.append("clothing from their picture, and keep them identical in every shot.")
            } else {
                sb.append(": define each of them in subject_definitions as a <Subject K> and keep them identical in every shot.")
                if (cele.isNotEmpty()) sb.append(" ").append(cele.joinToString(", ") { "<Picture ${prvniPostava + it}>" })
                    .append(" give the face, hair, body and clothing.")
            }

            if (seStoryboardem) sb.append(" Their pictures give only the person; the setting, props, poses and ")
                .append("framing of every shot come from the storyboard in <Picture 1>.")
            sb.append(jenTvar(jenTvarFotek, prvniPostava, jmenaFotek, seStoryboardem))
            sb.append(tabulkaSubjektu(jmenaFotek, prvniPostava, idMluvcich))
        } else if (obrazkuPostav >= prvniPostava) {
            sb.append(" ").append((prvniPostava..obrazkuPostav).joinToString(", ") { "<Picture $it>" })
            sb.append(" show the characters: define each one in subject_definitions as a <Subject K> ")
            sb.append("taken from its picture and keep them identical in every shot.")
        }

        if (misto != null) {
            val lidi = (idMluvcich.keys + jmenaFotek + postavyMista.map { it.jmeno }).distinctBy { it.lowercase() }.size
            sb.append(SbMistoDeje.hlidka(misto, lidi, postavyMista))
        }

        if (k > 0 && SbStrihUseku.zacinaStrihem(usek.panely.firstOrNull(), predchozi, jedenZaber)) {
            sb.append(SbStrihUseku.hlidka(predchozi?.let { popisPanelu(it).first }.orEmpty()))
        } else if (k > 0) {
            sb.append(" This part continues directly from the previous part: the first moment picks up ")
            sb.append("the motion of the previous shot before the first cut.")
            predchozi?.let { popisPanelu(it).first }?.takeIf { it.isNotBlank() }?.let {
                sb.append(" The previous part ended with: ").append(it.trim().trimEnd('.')).append(".")
            }        }
        sb.append(" Write exactly these ${usek.panely.size} timed shots, in this order, one per line of ")
        sb.append("the list, with these start times, and nothing after the last one:")
        var t = 0.0
        usek.panely.forEachIndexed { i, p ->
            sb.append("\n[Shot ${i + 1}]")
            if (i > 0) sb.append(" At ${SbFilmPlan.casH3(t)},")
            sb.append(if (seStoryboardem) " storyboard panel ${p.cislo}" else " shot ${p.cislo} of the film")

            if (seStoryboardem && p.oznaceni.isNotBlank()) sb.append(" (printed as ${p.oznaceni})")
            if (p.typ.isNotBlank()) sb.append(", ${p.typ}")

            val navazuje = SbNavaznost.jePokracovani(p, usek.panely.getOrNull(i - 1), jedenZaber)

            val kamera = SbNavaznost.kameraProZadani(p, navazuje, jedenZaber, akceFilmu).takeUnless { KONEC_DO_CERNE.containsMatchIn(it) }.orEmpty()
            if (kamera.isNotBlank()) sb.append(", camera $kamera")
            val (popisP, zvukP) = popisPanelu(p)
            sb.append(": $popisP")
            if (navazuje) sb.append("\n    ").append(SbNavaznost.pokynProPrepisovac(p, jedenZaber, akceFilmu))
            if (SbNavaznost.jeRychlaAkce(p)) sb.append("\n    ").append(SbNavaznost.REALNA_RYCHLOST)
            val repl = repliky(p.repliky)
            val podani = if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() }
            repl.forEachIndexed { r, (kdo, text) ->

                val tag = jazykFilmu ?: this.jazykFilmu(usek.panely) ?: "Czech"

                val podaniR = podani.getOrNull(r)?.takeIf { it.isNotBlank() }
                if (SbZpev.jeZpev(podaniR, text)) {

                    val jakZ = podaniR?.let(SbZpev::podaniBezZpevu)?.takeIf { it.isNotBlank() }?.let { ", $it," }.orEmpty()
                    sb.append("\n    sung right as this shot begins: $kdo (${idMluvcich[kdo] ?: "S?"})$jakZ ${SbZpev.ZPEV_H3}, ")
                    sb.append("<d>[$tag] ${SbZpev.bezNot(text)}</d>")
                } else {
                    val jak = podaniR?.let { ", $it," }.orEmpty()
                    sb.append("\n    spoken right as this shot begins: $kdo (${idMluvcich[kdo] ?: "S?"})$jak says <d>[$tag] $text</d>")
                }
            }

            if (!seStoryboardem && repl.size == 1) SbDejPravidla.kompozice(repl[0].first, idMluvcich.keys, jedenZaber)
                .takeIf { it.isNotBlank() }?.let { sb.append("\n    ").append(it) }

            if (zeScenare) {
                val lide = (vzhled.keys + idMluvcich.keys).distinct()
                SbScenar.jenZminene(p.popis, lide).takeIf { it.isNotEmpty() }?.let { z ->
                    val kdo = z.joinToString(" and ")
                    sb.append("\n    $kdo ${if (z.size > 1) "are" else "is"} only mentioned here and not in this shot; ")
                    sb.append("any other person in this panel is someone else (for example a shopkeeper or a passer-by), not $kdo.")
                }
            }

            if (zvukP.isNotBlank()) {

                if (zeScenare || p.zvuk.isNotBlank()) sb.append("\n    sound in this shot: ")
                else sb.append("\n    sound in this shot (write it in English in your own words, in this shot and in overall_soundscape, without quotation marks): ")
                sb.append(zvukP.trim().trimEnd('.')).append(".")
            }

            if (p.obrazovka) {

                sb.append("\n    pictures and video on the phone screen play as described; any text or app interface on it ")
                sb.append("is only soft colour blocks and simple shapes, and any person seen on the screen is a picture on the display.")
            }

            if (repl.isEmpty()) {
                sb.append("\n    SILENT SHOT — nobody speaks. If the action above mentions calling, shouting or ")
                sb.append("saying something, show it only as a silent look or ")
                sb.append("small gesture and quote no words.")
            }
            t += p.sekundy
        }

        if (kontinuita.isNotBlank()) {
            sb.append("\nContinuity for the whole film, keep it in every shot: ").append(kontinuita.trim().trimEnd('.')).append(".")

            if (!seStoryboardem) sb.append(SbDejPravidla.JEDNO_MISTO)
        }
        if (!seStoryboardem) sb.append(SbDejPravidla.vetaPohledu(idMluvcich.keys.toList()))

        @Suppress("NAME_SHADOWING")

        val jenTvarJmena = jmenaFotek.filterIndexed { i, _ -> jenTvarFotek.getOrElse(i) { false } }

        val knihovniJmena = knihovna.filter { !it.jenTvar }.map { it.jmeno }
        val vzhled0 = vzhled.filterKeys { k ->
            jmenaFotek.none { it.equals(k, ignoreCase = true) } || jenTvarJmena.any { it.equals(k, ignoreCase = true) } ||
                knihovniJmena.any { it.equals(k, ignoreCase = true) }
        }

        val panelyUseku = usek.panely.map { it.cislo }
        val vUseku = if (vzhledSeMeni) vzhled0.mapValues { (_, v) -> SbScenar.vzhledProPanely(v, panelyUseku) } else emptyMap()
        val menene = vzhled0.filterValues { SbScenar.vzhledSeMeni(mapOf("" to it)) }.keys
        val vyreseno = vzhledSeMeni && menene.isNotEmpty() && menene.all { vUseku[it] != null }

        val vzhled = (if (vyreseno) vzhled0.mapValues { (k, v) -> if (k in menene) vUseku.getValue(k)!! else v } else vzhled0)
            .filterValues { it.isNotBlank() }
        if (vzhled.isNotEmpty()) {
            sb.append("\nCharacters for the whole film: define each of them in subject_definitions as a ")
            sb.append("<Subject K> with exactly these looks, and keep the looks identical in every shot unless ")
            if (vyreseno) sb.append("a look below names the shots it belongs to — then use it exactly in those shots and nowhere else: ")
            else if (vzhledSeMeni) sb.append("a shot's action or the look itself says it changes from a certain window (window N = ")
                .append("storyboard panel N) — then use the look that belongs to that panel: ")
            else sb.append("a shot's action says they change clothes: ")
            sb.append(vzhled.entries.joinToString("; ") { "${it.key} — ${it.value}" }).append(".")
        }

        sb.append(SUBJEKTY_JEN_POSTAVY)

        val panelySKoncetinami = usek.panely.any { KONCETINY_PANELU.containsMatchIn(it.popis) }
        if (panelySKoncetinami && (popisyFilmu + usek.panely.map { it.popis }).any { VIC_KONCETIN.containsMatchIn(it) }) {
            val postavy = (idMluvcich.keys + vzhled.keys + jmenaFotek).filter { jePostava(it) }.distinctBy { it.lowercase() }
            val kdo = postavy.singleOrNull()
            if (kdo != null) sb.append("\nAll the extra hands, arms, legs and feet in these shots are part of $kdo's own body: in ")
                .append("subject_definitions they are not a separate <Subject K>, and in the shots they are always $kdo's hands and feet.")
            else sb.append("\nAll the extra hands, arms, legs and feet in these shots are part of the body of the character they ")
                .append("belong to: in subject_definitions they are not a separate <Subject K>, and in the shots they are that character's hands and feet.")
        }
        if (usek.panely.any { repliky(it.repliky).isNotEmpty() }) {
            sb.append("\nEvery spoken line listed above goes into its shot word for word, in its original ")
            sb.append("language, inside <d>; never translate, shorten or drop a line. The speaker ")
            sb.append("description and the speaker ID stay outside <d>. Speaker IDs for the whole film: ")
            sb.append(idMluvcich.entries.joinToString(", ") { "${it.key} = (${it.value})" }).append(".")

            fun hlasPro(kdo: String) = hlasy.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value
            val znameHlasy = idMluvcich.keys.filter { !hlasPro(it).isNullOrBlank() }
            if (znameHlasy.isNotEmpty()) {
                sb.append(" Voices for the whole film, use these exact words: ")
                sb.append(znameHlasy.joinToString("; ") {
                    "$it (${idMluvcich[it]}) — ${hlasPro(it)}, speaking at a lively, natural pace"
                }).append(".")
            }

            sb.append("\nActing (only in shots with a listed line): the first time a speaker talks, name ")
            if (znameHlasy.isNotEmpty()) sb.append("their voice with the words given above; in their later ")
            else sb.append("their voice in plain words from how they look (age, gender, pitch, timbre); in their later ")
            sb.append("lines, repeat it as \"in the same ... voice\" with those same words. ")

            sb.append(SbHerectvi.rezie(herectvi))

            sb.append("Every spoken line stays inside <d>[Language] ...</d> exactly as ")
            sb.append("listed, and its words appear nowhere else. Each line starts right as its shot begins, at a ")
            sb.append("lively, natural conversational pace, and the next speaker answers right away, like a real ")
            sb.append("quick exchange. ")

            sb.append("While a line is spoken, the speaker's lips move clearly with every word, even for a quiet or ")
            sb.append("subdued line. The facial expression shows only the delivery given for that line, and the posture from ")
            sb.append("the panel's action (such as a lowered head) holds while they speak; a smile or grin only when the ")
            sb.append("delivery asks for one. ")

            if (usek.panely.any { p -> zpivaneRepliky(p).isNotEmpty() }) {
                sb.append("A sung line is sung as a light melodic hum with its words kept, at an unhurried pace, the mouth opening ")
                sb.append("clearly on every word. ")
            }

            if (herectvi == SbHerectvi.AUTO) {

                sb.append("After the line the speaker closes their lips with a brief natural reaction until ")
                sb.append("this shot ends; add no new action, laughter or sound. The setting, characters and actions stay exactly ")
            } else {
                sb.append("After the line the speaker closes their lips with a brief reaction that fits the emotion until ")
                sb.append("this shot ends; besides the speaker's own short laugh, sigh or scoff where it fits the line, add no new action ")
                sb.append("or sound. The setting, characters and actions stay exactly ")
            }
            sb.append("as listed above.")

            sb.append(" A speaker who is off-screen, or who is a faceless object such as a speaker or phone, ")
            sb.append("still has their line inside <d>, spoken over the shot with no face and no mouth movement ")
            sb.append("to animate — never drop a listed line for this reason.")
        }

        sb.append("\nA SILENT SHOT has no voice at all: never write calling, shouting, talking or an ")
        sb.append("off-screen voice in it, and never put quoted words outside <d> anywhere — the video ")
        sb.append("speaks every quoted or described utterance, and without an exact <d> line it invents the words.")
        sb.append("\nEach shot shows only the action of its own panel. Never repeat an action from an ")
        sb.append("earlier shot or an earlier part, and do not use storyboard panels that are not in ")
        sb.append("this list — they are either in another part or cut from the film.")

        val n = usek.panely.size
        sb.append("\nTotal ${"%.1f".format(java.util.Locale.ROOT, usek.sekundy)} seconds. The task is ")
        sb.append("[reference generation] only: the voices and sounds are generated together with the picture, ")
        sb.append("so the only labels are ")
        sb.append(if (pocetObrazku == 1) "<Picture 1> and the <Subject K> defined from it."
        else "<Picture 1> to <Picture $pocetObrazku> and the <Subject K> defined from them.")
        sb.append(" This part has $n ${if (n == 1) "shot, [Shot 1]" else "shots, [Shot 1] to [Shot $n]"}")
        sb.append(", and every field refers only to them.\n]")
        return sb.toString()
    }
}
