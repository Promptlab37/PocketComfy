package cz.promptlab.h3video.data

object SbScenarModel {

    data class Jednotka(val id: Int, val text: String)

    enum class Druh { TITLE, FORMAT, CAST, SETTING, CONTINUITY, WINDOW, WINDOWTITLE, PICTURE, ACTION, EMOTION, CAMERA, DIALOGUE, SOUND, MUSIC, ONSCREEN, CTA, NOTE }

    data class Stitek(val druh: Druh, val okno: Int, val kdo: String, val jak: String)

    fun jednotky(scenar: String): List<Jednotka> {
        var id = 0
        var text = SbScenar.uprav(scenar)

        if (SbScenar.ZNACKA.findAll(text).count() < 2) {
            val rozdeleny = text.replace(ZNACKA_V_RADKU, "\n")
            if (SbScenar.ZNACKA.findAll(rozdeleny).count() >= 2) text = rozdeleny
        }

        val cislovane = SbScenar.ZNACKA.findAll(text).count() < 2 && SbScenar.ZNACKA_CISLO.findAll(text).count() >= 2
        return text.lines().map { it.trim() }.filter { it.isNotBlank() }
            .flatMap { r ->
                val m = if (cislovane) SbScenar.ZNACKA_CISLO.find(r)?.takeIf { it.range.first == 0 } else null
                val zbytek = if (m == null) "" else r.substring(m.range.last + 1).trim()

                if (m == null || zbytek.isBlank() || SbScenar.cas(zbytek) != null || SbScenar.jeNadpis(zbytek)) listOf(r)
                else listOf(r.substring(0, m.range.last + 1).trim(), zbytek)
            }
            .flatMap { r -> oddelZahlavi(r) }
            .flatMap { r -> if (jeRadekRepliky(r)) listOf(r) else vetyMimoUvozovky(r).ifEmpty { listOf(r) } }
            .map { Jednotka(++id, it) }
    }

    private fun jeRadekRepliky(r: String): Boolean {
        val m = SbScenar.RADEK_MLUVCI.find(r) ?: return false
        val jm = m.groupValues[1].trim()
        return jm.length >= 2 && jm == jm.uppercase() && jm.any { it.isLetter() } && !r.contains('„') && !r.contains('"') &&
            jm.lowercase() !in SbScenar.STITKY_JMENA
    }

    private val ZNACKA_V_RADKU = Regex(
        """(?<![\p{L}\d])(?=\[?(?:OKNO|PANEL|ZÁBĚR|ZABER|SCÉNA|SCENA|SHOT|SCENE|WINDOW|Okno|Panel|Záběr|Scéna|Shot|Scene)\s+\d{1,2}(?![\d:.,]\d))""",
    )

    private fun oddelZahlavi(r: String): List<String> {
        val m = SbScenar.ZNACKA.find(r)?.takeIf { it.range.first == 0 } ?: return listOf(r)
        val zbytek = r.substring(m.range.last + 1)

        val konec = zbytek.indexOf(']').takeIf { it >= 0 && !zbytek.substring(0, it).contains('„') }
            ?: SbScenar.CAS.find(zbytek)?.let { c ->
                val za = Regex("""^[ \t]*\)?[ \t]*[:.]?""").find(zbytek.substring(c.range.last + 1))?.value?.length ?: 0
                c.range.last + za
            }
            ?: return listOf(r)
        val hlav = r.substring(0, m.range.last + 1 + konec + 1).trim()
        val obsah = zbytek.substring(konec + 1).trim().trimStart(':', '.', '–', '—', '-').trim()

        return if (obsah.isBlank() || SbScenar.jeNadpis(obsah)) listOf(r) else listOf(hlav, obsah)
    }

    fun vetyMimoUvozovky(r: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var uvnitr = false
        var i = 0
        while (i < r.length) {
            val ch = r[i]
            sb.append(ch)
            var zavrena = false
            when (ch) {
                '„', '«' -> uvnitr = true
                '“', '”', '»' -> if (uvnitr) { uvnitr = false; zavrena = true } else if (ch == '“') uvnitr = true
                '"' -> { if (uvnitr) zavrena = true; uvnitr = !uvnitr }
            }
            val inicialy = ch == '.' && i >= 1 && r[i - 1].isUpperCase() && (i < 2 || !r[i - 2].isLetter())
            val poradi = ch == '.' && sb.toString().trim().matches(Regex("""\d{1,2}\."""))

            val titul = ch == '.' && Regex("""(?iu)(?<![\p{L}])(mudr|mvdr|judr|phdr|rndr|paeddr|thdr|ing|mgr|bc|dr|prof|doc|dipl|arch)$""")
                .containsMatchIn(sb.substring(0, sb.length - 1))
            val konecVety = !uvnitr && !inicialy && !poradi && !titul && (ch in ".!?…" || zavrena) &&
                i + 1 < r.length && r[i + 1].isWhitespace()
            if (konecVety) {
                var j = i + 1
                while (j < r.length && r[j].isWhitespace()) j++
                if (j < r.length && (r[j].isUpperCase() || r[j].isDigit() || r[j] in "„“\"")) {
                    out += sb.toString().trim(); sb.clear(); i = j; continue
                }
            }
            i++
        }
        if (sb.isNotBlank()) out += sb.toString().trim()
        return out
    }

    const val SYSTEM =
        "You label the parts of a film screenplay written in any language and any layout. Every input line starts " +
            "with an ID like U12. Answer with exactly one output line per input line, in the same order, nothing else:\n" +
            "ID | KIND | SPEAKER | DELIVERY\n" +
            "KIND is one of: TITLE (title of the film), FORMAT (aspect ratio or length), CAST (describes a character or a " +
            "prop), SETTING (place and time of the whole film), CONTINUITY (a rule for the whole film), WINDOW (the heading that " +
            "starts a new window, shot, scene or panel: its number, maybe with a name and a time), WINDOWTITLE (a " +
            "separate line with only the name of a window, without a number), PICTURE (what we see), ACTION " +
            "(what happens), EMOTION (feelings or mood), CAMERA (camera or shot size), DIALOGUE (a line that a character " +
            "says aloud), SOUND (sound effects), MUSIC (music), ONSCREEN (text shown on screen or added in the edit: captions, titulky, titles, overlays, slogans), CTA " +
            "(closing call to action), NOTE (instruction for the editor or anything else).\n" +
            "SPEAKER and DELIVERY only for DIALOGUE: who says it, exactly as named in the screenplay, and " +
            "how (the delivery words as written, for example quietly); otherwise -. Never copy or translate the text " +
            "of the lines."

    const val SYSTEM_CLAUDE_CAST =
        "For a CAST line that describes a character, SPEAKER is that character's name exactly as the screenplay names " +
            "them in the dialogue (for example PRODAVAČ); a CAST line that describes a prop has SPEAKER -. Never treat " +
            "words of a description (hair, colours, clothes) as names."

    fun castSeJmenem(kdo: String, text: String): SbScenar.Postava? {
        val k = kdo.trim().trim('"', '„', '“', '*').takeIf { it.length in 2..40 && it.any(Char::isLetter) } ?: return null
        val jm = SbScenar.jmeno(k)
        val popis = text.trim()
            .replace(Regex("""^(?iu)\s*(?:postav\p{L}*|characters?|cast)\s*:\s*"""), "")
            .replace(Regex("""^(?iu)\s*""" + Regex.escape(k) + """(?:\s*\([^)]*\))?\s*(?:[:–—-]|\s(?:má|mají|je|jsou|nosí|vypadá|has|is|wears|looks)\s)\s*"""), "")
            .trim().trimEnd('.').trim()
        return SbScenar.Postava(jm, popis, SbScenar.zena(jm, popis))
    }

    fun zadani(j: List<Jednotka>): String = j.joinToString("\n") { "U${it.id}: ${it.text}" }

    val ZADANI_CHATGPT_CS = """
        Přepiš můj obrázkový storyboard z přílohy do textu přesně v tomto tvaru. Odpověz jen tímto textem v jednom bloku kódu, nic před ním ani za ním:

        STORYBOARD – <název ze storyboardu, jinak krátký název>
        Formát: <9:16 nebo 16:9 podle obrázku>
        Postavy:
        <Jméno>: <věk> let, <vzhled od hlavy k patě: vlasy, vousy, brýle, oblečení a jeho barvy, kalhoty nebo sukně, obuv>
        Kontinuita: <text patičky „Kontinuita:“ ze storyboardu doslova>

        [OKNO 1 | 0–4 s] <název panelu, když ho storyboard má>
        Obraz: <co je vidět>
        Děj: <co se děje>
        Emoce: <emoce a nálada>
        <Jméno> (<jak to říká>): „<replika>“
        Zvuk: <zvuky>
        Text na videu: „<nápis, který má být na videu>“

        Pravidla:
        1. Jedno okno = jeden panel, v pořadí čtení (zleva doprava, shora dolů); číslo okna = číslo panelu.
        2. Repliky opiš písmeno po písmenu, jak jsou natištěné, včetně hovorových a nespisovných tvarů (např. „celej“, „Rozsviť“) a interpunkce. Nic neopravuj, nezkracuj ani nepřeformuluj. Uvozovky uvnitř repliky ponech; dvojité uvnitř změň na jednoduché ‚…‘.
        3. Jméno mluvčího piš přesně jako u repliky ve storyboardu (i VELKÝMI písmeny), stejně i v Postavách. Jmenovky a cedulky uvnitř kresby a emoji vynech.
        4. Natištěný čas panelu opiš přesně do hlavičky okna. Když storyboard časy nemá, napiš jen „[OKNO 1]“.
        5. Natištěný děj, obraz, emoce a zvuk opiš na řádek se stejným štítkem; emoce v závorce u repliky patří do závorky za jméno. Panel bez textu popiš jednou krátkou větou na řádku „Obraz:“.
        6. Patičku „Kontinuita:“ opiš doslova; když ji storyboard nemá, napiš, co musí zůstat v celém filmu stejné.
        7. Repliky jen ty natištěné, každá na vlastním řádku se jménem. Řádky, které okno nemá, vynech.
        8. Do závorky za jméno u KAŽDÉ repliky napiš jedno nebo dvě slova podání z tohoto seznamu, která nejlépe sedí na emoci okna a smysl repliky: vyděšeně, nervózně, v panice, naštvaně, vztekle, nevrle, radostně, vesele, nadšeně, natěšeně, pobaveně, vtipně, hravě, škádlivě, ironicky, s klidnou ironií, vyčítavě, uraženě, sarkasticky, smutně, plačtivě, zklamaně, zoufale, bezmocně, překvapeně, zaskočeně, ohromeně, zmateně, nechápavě, klidně, spokojeně, něžně, hrdě, pyšně, odhodlaně, rozhodně, velitelsky, zamyšleně, zasněně, s úlevou, znechuceně, zahanbeně, provinile, šeptem, křičí, unaveně, pomalu, rychle. Natištěnou emoci repliky převeď na nejbližší slovo ze seznamu.

        Než odpovíš, zkontroluj:
        1. Oken je stejně jako panelů na obrázku.
        2. Každá replika je znak po znaku stejná jako na obrázku.
        3. Každá replika je ve svém okně u správného mluvčího.
        4. Časy oken jsou přesně ty natištěné, nebo žádné.
        5. Odpověď je jen blok v tvaru výše.
        6. Každá replika má za jménem v závorce slovo podání ze seznamu.
    """.trimIndent()

    val ZADANI_CHATGPT_EN = """
        Transcribe my picture storyboard from the attachment into text in exactly this layout. Answer only with this text in one code block, nothing before or after it:

        STORYBOARD – <title from the storyboard, otherwise a short title>
        Format: <9:16 or 16:9 according to the picture>
        Characters:
        <Name>: <age> years, <look from head to toe: hair, beard, glasses, clothes and their colours, trousers or skirt, shoes>
        Continuity: <the "Continuity:" footer of the storyboard word for word>

        [WINDOW 1 | 0–4 s] <panel title, when the storyboard has one>
        Visual: <what we see>
        Action: <what happens>
        Emotion: <emotions and mood>
        <Name> (<how they say it>): "<line>"
        Sound: <sounds>
        On-screen text: "<text that should appear on the video>"

        Rules:
        1. One window = one panel, in reading order (left to right, top to bottom); window number = panel number.
        2. Copy the lines letter by letter as printed, including colloquial and non-standard forms and punctuation. Never correct, shorten or rephrase them. Keep quotes inside a line; change inner double quotes to single ones '…'.
        3. Write the speaker's name exactly as printed with the line (also in CAPITALS), the same in Characters. Leave out name badges inside the drawings and emoji.
        4. Copy a printed panel time exactly into the window heading. When the storyboard has no times, write only "[WINDOW 1]".
        5. Copy printed action, visual, emotion and sound onto the line with the same label; an emotion in brackets with a line goes into the brackets after the name. Describe a panel without text in one short sentence on the "Visual:" line.
        6. Copy the "Continuity:" footer word for word; when the storyboard has none, write what must stay the same in the whole film.
        7. Only the printed lines, each on its own line with the name. Leave out lines a window doesn't have.
        8. In the brackets after the name of EVERY line write one or two delivery words from this list that best fit the window's emotion and the meaning of the line: scared, nervously, angrily, irritated, happily, cheerfully, excitedly, eagerly, amused, funny, playfully, teasingly, ironically, reproachfully, sarcastically, sadly, tearfully, desperately, helplessly, surprised, amazed, confused, calmly, tenderly, proudly, determined, firmly, thoughtfully, dreamily, with relief, disgusted, ashamed, whispering, shouting, tired, slowly, quickly. Turn a printed emotion of the line into the closest word from the list.

        Before answering, check:
        1. There are as many windows as panels in the picture.
        2. Every line is character for character the same as in the picture.
        3. Every line is in its own window with the right speaker.
        4. The window times are exactly the printed ones, or none.
        5. The answer is only the block in the layout above.
        6. Every line has a delivery word from the list in brackets after the name.
    """.trimIndent()

    fun stitky(odpoved: String, j: List<Jednotka>): Map<Int, Stitek>? {
        val out = mutableMapOf<Int, Stitek>()
        odpoved.replace(Regex("""\s*(?=\bU\d+\s*\|)"""), "\n").lines().forEach { r ->
            val c = r.split("|").map { it.trim() }
            if (c.size < 2) return@forEach
            val id = Regex("""^U(\d+)$""").find(c[0])?.groupValues?.get(1)?.toIntOrNull() ?: return@forEach

            val druh = runCatching { Druh.valueOf(c[1].uppercase()) }.getOrNull()
                ?: when (c[1].uppercase().trim()) {
                    "", "-" -> return@forEach
                    "REQUISITE", "REQUISITES", "PROP", "PROPS", "OBJECT", "OBJECTS", "ITEM", "ITEMS" -> Druh.SETTING
                    else -> Druh.NOTE
                }

            val pole = c.drop(2).filterNot { it.isBlank() || it == "-" || it.equals("none", true) || it.all { ch -> ch.isDigit() } }
            out[id] = Stitek(druh, 0, pole.getOrNull(0).orEmpty(), pole.getOrNull(1).orEmpty())
        }

        val chybi = j.filter { it.id !in out }
        if (chybi.size in 1..3) chybi.forEach { u ->
            val pred = j.lastOrNull { it.id < u.id && it.id in out }?.let { out[it.id] }
            val za = j.firstOrNull { it.id > u.id && it.id in out }?.let { out[it.id] }
            val druh = if (pred != null && za != null && pred.druh == za.druh && pred.druh != Druh.WINDOW && pred.druh != Druh.DIALOGUE)
                pred.druh else Druh.NOTE
            out[u.id] = Stitek(druh, 0, "", "")
        }

        var okno = 0
        j.forEach { u ->
            val s = out[u.id] ?: return@forEach

            val maCislo = Regex("""\d""").containsMatchIn(u.text) &&
                !Regex("""(?iu)^\s*(v|ve|od|do|po|in|from|at|after|until)\s+(okn|panel|záběr|zaber|scén|scen|window|shot|scene)""").containsMatchIn(u.text) &&
                (SbScenar.ZNACKA.find(u.text)?.range?.first?.let { u.text.substring(0, it).isBlank() } == true ||
                    u.text.trim().split(Regex("""\s+""")).size <= 10 || SbScenar.cas(u.text) != null)
            val zacatek = (s.druh == Druh.WINDOW || s.druh == Druh.WINDOWTITLE) && maCislo
            if (zacatek) okno++
            val druh = when {
                zacatek -> Druh.WINDOW
                s.druh == Druh.WINDOW -> if (okno == 0) Druh.CAST else Druh.ACTION
                else -> s.druh
            }
            out[u.id] = s.copy(druh = druh, okno = okno)
        }

        var narade: String? = null
        j.forEach { u ->
            val st = out[u.id] ?: return@forEach
            val t = u.text.trim()
            val bezUvozovek = !Regex("""[„“”"«»]""").containsMatchIn(t)
            val jmenoNaRadku = bezUvozovek && t.length in 2..40 && t.any { it.isLetter() } &&
                t.filter { it.isLetter() }.all { it.isUpperCase() } && Regex("""^[\p{Lu}\d .'’()-]+$""").matches(t)
            val poznamkaVZavorce = bezUvozovek && Regex("""^\([^)]{1,40}\)$""").matches(t)
            when {
                st.druh == Druh.DIALOGUE && jmenoNaRadku -> {
                    narade = SbScenar.jmeno(t.replace(Regex("""\s*\([^)]*\)"""), "").trim())
                    out[u.id] = st.copy(druh = Druh.NOTE, kdo = "", jak = "")
                }
                st.druh == Druh.DIALOGUE && poznamkaVZavorce -> out[u.id] = st.copy(druh = Druh.NOTE, kdo = "", jak = "")

                st.druh == Druh.DIALOGUE && narade != null ->
                    out[u.id] = st.copy(kdo = narade!!)
                st.druh != Druh.DIALOGUE && st.druh != Druh.NOTE -> narade = null
            }
        }

        j.forEach { u ->
            val st = out[u.id] ?: return@forEach
            val bezUvozovek = !Regex("""[„“”"«»]""").containsMatchIn(u.text)
            if (st.druh == Druh.DIALOGUE && bezUvozovek && BEZ_REPLIKY.containsMatchIn(u.text))
                out[u.id] = st.copy(druh = Druh.NOTE, kdo = "", jak = "")

            if ((st.druh == Druh.ONSCREEN || st.druh == Druh.CTA) && Regex("""(?i)^\s*(fade (out|in|to black)|cut to|dissolve to|smash cut( to)?|the end|konec|stmívačka|střih)\s*[.:]?\s*$""").matches(u.text))
                out[u.id] = st.copy(druh = Druh.NOTE, kdo = "", jak = "")
            if (st.druh == Druh.ONSCREEN && bezUvozovek && Regex("""(?iu)^\s*titul""").containsMatchIn(u.text) &&
                Regex("""(?iu)přepis|replik|doplněn|při střihu|ve střihu""").containsMatchIn(u.text))
                out[u.id] = st.copy(druh = Druh.NOTE, kdo = "", jak = "")
        }

        j.zipWithNext().forEach { (a, b) ->
            val sa = out[a.id] ?: return@forEach
            val sb = out[b.id] ?: return@forEach
            if (sa.druh == Druh.WINDOW && sb.druh == Druh.DIALOGUE && kratkyNazevOkna(b.text))
                out[b.id] = sb.copy(druh = Druh.WINDOWTITLE, kdo = "", jak = "")
        }

        if (j.any { it.id !in out }) return null
        var posledni = 0
        j.forEach { u -> val o = out.getValue(u.id).okno; if (o < posledni) return null; posledni = o }
        return out
    }

    private val NADPIS_ODDILU = Regex(
        """(?iu)^(postavy a rekvizity|postavy|rekvizity|rekvizita|characters|cast|props|obsazení|hrají|účinkují|kdo v příběhu je|""" +
            """kdo v příběhu hraje|kdo hraje|hrdinové|hrdinky|osoby|herci|výbava|věci|veci|předměty|predmety|co používají|""" +
            """co potřebujeme|objekty)\s*:?$""",
    )

    private val BEZ_REPLIKY = Regex("""(?iu)(?<![\p{L}])(bez (repliky|replik|dialogu|řeči|slov|mluvení)|beze slov|žádná replika|nikdo nemluví|no dialogue|no lines|without dialogue)(?![\p{L}])""")

    private fun kratkyNazevOkna(t: String): Boolean {
        val x = t.trim()
        return x.split(Regex("""\s+""")).size <= 4 && !Regex("""[„“”"«»:]""").containsMatchIn(x)
    }

    private val STITEK_NA_ZACATKU = Regex("""^[\p{L}][\p{L} ]{1,40}?(?:\s*[–—-][^:]{1,40})?\s*:\s*""")
    private fun bezStitku(t: String) = t.replace(STITEK_NA_ZACATKU, "").trim()

    private fun castBezStitku(t: String) = when {
        Regex("""(?iu)^\s*(rekvizit\p{L}*|props?|předmět\p{L}*)\s*:""").containsMatchIn(t) -> t.trim()

        jmenoPredDvojteckou(t) != null -> t.trim()
        else -> bezStitku(t)
    }

    private val NADPIS_POSTAV = Regex(
        """(?iu)^(postav\p{L}*|characters?|cast|obsazení|role|osoby|herci|účinkující|lidé|people|prostředí|místo|lokace|scéna|setting|location|styl|style|vzhled|look)$""",
    )

    private fun jmenoPredDvojteckou(t: String): String? {
        val m = Regex("""^\s*(\p{Lu}[\p{L}'’-]+(?:\s+[\p{L}'’-]{1,30}){0,3})\s*:\s*\S""").find(t) ?: return null
        val jm = m.groupValues[1]
        return jm.takeUnless { j -> j.split(Regex("""\s+""")).any { NADPIS_POSTAV.matches(it) } }
    }
    private fun bezUvozovek(t: String) = t.replace(Regex("""[„“”"«»]"""), "").trim()

    fun cteni(j: List<Jednotka>, st: Map<Int, Stitek>): SbScenarCteni {
        var nazev = ""
        var pomer: LongMmPomer? = null
        var celkem: Double? = null
        val postavy = linkedMapOf<String, String>()
        val zeny = linkedMapOf<String, Boolean>()
        val kontinuita = mutableListOf<String>()
        data class O(val cislo: Int, var od: Double? = null, var doS: Double? = null, val obraz: MutableList<String> = mutableListOf(),
            val akce: MutableList<String> = mutableListOf(), val emoce: MutableList<String> = mutableListOf(),
            val kamera: MutableList<String> = mutableListOf(), val zvuk: MutableList<String> = mutableListOf(),
            val texty: MutableList<String> = mutableListOf(), val vyzva: MutableList<String> = mutableListOf(),
            val poznamky: MutableList<String> = mutableListOf(), val repliky: MutableList<SbReplika> = mutableListOf())
        val okna = linkedMapOf<Int, O>()
        val uvod = mutableListOf<String>()
        val uvodRepliky = mutableListOf<Pair<Jednotka, Stitek>>()
        fun okno(n: Int) = okna.getOrPut(n) { O(n) }

        var navazat = false
        j.forEach { u ->
            val s = st.getValue(u.id)
            val t = u.text
            val jeDialog = s.druh == Druh.DIALOGUE
            if (!jeDialog) navazat = false

            if (s.druh == Druh.CAST && NADPIS_ODDILU.matches(t.trim())) return@forEach
            if (s.okno == 0) when (s.druh) {
                Druh.TITLE -> if (nazev.isNotEmpty()) kontinuita += t else nazev = t.replace(Regex("""(?iu)^(storyboard|scénář|script)\s*[–—:-]\s*"""), "").trim()
                Druh.FORMAT -> { pomer = pomer ?: SbScenar.pomerZ(t) ?: SbScenar.pomerVHlavicce(t); celkem = celkem ?: Regex("""(\d{1,3})\s*(?:s|sek)""").find(t)?.groupValues?.get(1)?.toDoubleOrNull() }
                Druh.CAST -> (castSeJmenem(s.kdo, t)?.let { listOf(it) } ?: SbScenar.postavyZ(castBezStitku(t)))
                    .forEach { p -> postavy[p.jmeno] = p.popis; p.zena?.let { zeny[p.jmeno] = it } }
                Druh.SETTING, Druh.CONTINUITY, Druh.PICTURE, Druh.ACTION -> kontinuita += t

                Druh.DIALOGUE -> uvodRepliky += u to s

                else -> uvod += t
            } else {
                val o = okno(s.okno)
                when (s.druh) {
                    Druh.WINDOW -> SbScenar.cas(t)?.let { o.od = it.first; o.doS = it.second }
                    Druh.WINDOWTITLE, Druh.TITLE -> o.poznamky += t
                    Druh.FORMAT -> {}
                    Druh.PICTURE -> o.obraz += bezUvozovek(bezStitku(t))
                    Druh.ACTION -> o.akce += bezUvozovek(bezStitku(t))
                    Druh.EMOTION -> o.emoce += bezStitku(t)
                    Druh.CAMERA -> o.kamera += bezStitku(t)
                    Druh.SOUND -> o.zvuk += bezStitku(t)
                    Druh.MUSIC, Druh.NOTE -> o.poznamky += t
                    Druh.ONSCREEN -> o.texty += bezUvozovek(bezStitku(t))
                    Druh.CTA -> o.vyzva += bezUvozovek(bezStitku(t))
                    Druh.CAST -> (castSeJmenem(s.kdo, t)?.let { listOf(it) } ?: SbScenar.postavyZ(castBezStitku(t)))
                        .forEach { p -> postavy[p.jmeno] = p.popis }
                    Druh.SETTING, Druh.CONTINUITY -> kontinuita += t
                    Druh.DIALOGUE -> {

                        val zaDvojteckou = t.substringAfter(':', t).trim()
                        val kusy = (if (zaDvojteckou.isEmpty() || zaDvojteckou.first() in "„“\"«»" || Regex("""[:–—]\s*[„“"«]""").containsMatchIn(t))
                            Regex("""[„“"«]([^„“"«»”\n]{1,300})[“”"»]""").findAll(t).map { it.groupValues[1].trim() }.toList() else emptyList())

                            .ifEmpty { listOf(t.substringAfter(':').trim()) }.filter { it.isNotBlank() }

                        val zavorka = Regex("""\s*\(([^)]*)\)""").find(s.kdo)?.groupValues?.get(1)?.trim().orEmpty()
                        val kdo = SbScenar.jmeno(s.kdo.replace(Regex("""\s*\([^)]*\)"""), "").trim().ifBlank { "Vypravěč" })

                        val jak = s.jak.substringBefore(':').substringBefore('„').substringBefore('"').trim()
                            .ifBlank { zavorka }.takeIf { it.length <= 40 }.orEmpty()
                        val bezUv = !Regex("""[„“”"«»]""").containsMatchIn(t)
                        val posledni = o.repliky.lastOrNull()
                        if (bezUv && navazat && !t.contains(':') && posledni != null && posledni.kdo == kdo)
                            o.repliky[o.repliky.size - 1] = posledni.copy(text = posledni.text + " " + t.trim())
                        else kusy.forEach { o.repliky += SbReplika(kdo, jak, it) }
                        navazat = bezUv
                    }
                }
            }
        }
        if (uvodRepliky.isNotEmpty()) {
            val prvni = okna.values.minByOrNull { it.cislo }
            uvodRepliky.forEach { (u, st2) ->
                val kusy = Regex("""[„“"«]([^„“"«»”
]{1,300})[“”"»]""").findAll(u.text).map { it.groupValues[1].trim() }.toList()
                    .ifEmpty { listOf(u.text.substringAfter(':').trim()) }
                kusy.forEach { prvni?.repliky?.add(0, SbReplika(SbScenar.jmeno(st2.kdo.ifBlank { "Vypravěč" }), st2.jak, it)) }
            }
        }

        fun sjednot(k: String) = postavy.keys.firstOrNull { it.lowercase().take(4) == k.lowercase().take(4) }
            ?: postavy.keys.filter { SbScenar.stejnaPostava(it, k) }.singleOrNull() ?: k
        val vysledna = okna.values.sortedBy { it.cislo }.mapIndexed { i, o ->
            SbOkno(
                cislo = i + 1, od = o.od, doS = o.doS, typ = SbScenar.typZ(o.kamera.joinToString(" ")),
                obraz = o.obraz.joinToString(" "), akce = o.akce.joinToString(" "), emoce = o.emoce.joinToString(" "),
                kamera = o.kamera.joinToString(" "), repliky = o.repliky.map { it.copy(kdo = sjednot(it.kdo)) },
                zvuk = o.zvuk.joinToString(" "), texty = o.texty, vyzva = o.vyzva.joinToString(" "),
                poznamky = (if (i == 0) uvod else emptyList()) + o.poznamky,
            )
        }
        return SbScenarCteni(nazev = nazev, pomer = pomer, celkem = celkem, postavy = postavy, zeny = zeny,
            kontinuita = kontinuita.joinToString(" "), okna = vysledna, odhadem = true)
    }

    private fun bezZavorky(kdo: String) = kdo.replace(Regex("""\s*\([^)]*\)"""), "").trim().ifBlank { kdo }

    private fun norm(t: String) = t.lowercase().replace(Regex("""[„“”"«».,!?…:;–—-]"""), " ").replace(Regex("""\s+"""), " ").trim()

    fun rozdily(a: SbScenarCteni, b: SbScenarCteni): List<String> {
        val out = mutableListOf<String>()
        if (a.okna.size != b.okna.size) {
            out += t("Počet oken: rozbor %d, model %d.").format(a.okna.size, b.okna.size)
            return out
        }
        a.okna.zip(b.okna).forEach { (x, y) ->

            val stejne = x.repliky.size == y.repliky.size && x.repliky.zip(y.repliky).all { (p, q) ->
                norm(p.text) == norm(q.text) && SbScenar.stejnaPostava(bezZavorky(p.kdo), bezZavorky(q.kdo))
            }
            if (!stejne) out += t("Okno %d, repliky: rozbor %s, model %s.").format(
                x.cislo, x.repliky.joinToString("; ") { "${it.kdo}: „${it.text}“" }.ifBlank { "—" },
                y.repliky.joinToString("; ") { "${it.kdo}: „${it.text}“" }.ifBlank { "—" },
            )
            val tx = (x.texty + x.vyzva).map { norm(it) }.filter { it.isNotBlank() }.toSet()
            val ty = (y.texty + y.vyzva).map { norm(it) }.filter { it.isNotBlank() }.toSet()
            if (tx != ty) out += t("Okno %d, texty na videu se liší.").format(x.cislo)
        }
        return out
    }

    fun vyber(rozbor: SbScenarCteni?, model: SbScenarCteni?): SbScenarCteni? {
        if (rozbor == null) return model
        if (model == null) return rozbor
        fun repliky(c: SbScenarCteni) = c.okna.sumOf { it.repliky.size }
        return if (repliky(model) > repliky(rozbor)) model else rozbor
    }
}
