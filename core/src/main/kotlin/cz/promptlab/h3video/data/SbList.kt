package cz.promptlab.h3video.data

object SbList {

    const val RADKU = 3
    const val SLOUPCU = 3
    const val POLICEK = RADKU * SLOUPCU

    private val POZICE = listOf(
        "top left", "top middle", "top right",
        "middle left", "center", "middle right",
        "bottom left", "bottom middle", "bottom right",
    )

    data class Postava(val jmeno: String, val vzhled: String, val obrazek: Int?)

    private fun pomerSlovy(kod: String): String = when (kod) {
        "9:16" -> "vertical 9:16"
        "1:1" -> "square"
        else -> "widescreen 16:9"
    }

    private fun veta(s: String): String = s.trim().trimEnd('.', ' ', ';', ',')

    fun prompt(zabery: List<SbPanel>, postavy: List<Postava>, pomer: String, prostredi: Int?, misto: String = ""): String {
        require(zabery.size == POLICEK) { "list má $POLICEK políček, záběrů je ${zabery.size}" }
        val b = StringBuilder()
        b.append("A storyboard sheet: a grid of nine equal ${pomerSlovy(pomer)} film stills in three rows and three ")
            .append("columns, separated by thin straight black gutters, read from left to right and top to bottom. ")
            .append("All nine stills are moments of one continuous film scene, with the same people, clothing, places, ")
            .append("light and colour style.")
        if (prostredi != null) {
            b.append(" The place of the scene is the place shown in <image$prostredi>: its layout, furniture, colours and ")
                .append("light stay the same in every still where this place is seen.")
        } else if (veta(misto).isNotEmpty()) {

            b.append(" The place of the scene: ${veta(misto)}, the same in every still where it is seen.")
        }
        if (postavy.isNotEmpty()) {
            b.append("\n\nThe people:")
            postavy.forEach { p ->
                val vzhled = veta(p.vzhled)
                b.append(" ").append(p.jmeno.trim())
                if (p.obrazek != null) b.append(" is the person from <image${p.obrazek}>")
                if (vzhled.isNotEmpty()) b.append(if (p.obrazek != null) ", " else " is ").append(vzhled)
                b.append(", with the same face, hair and clothing in every still.")
            }
        } else {
            b.append(" Every person keeps the same face, hair and clothing in every still.")
        }

        b.append(" In wide and medium stills every person is seen whole, with a natural pose and a clearly readable body; ")
            .append("a close-up shows the face and shoulders.")
        b.append("\n")
        zabery.forEachIndexed { i, z ->
            val velikost = veta(z.typ).lowercase()
            b.append("\nIn the ${POZICE[i]} still: ")
            if (velikost.isNotEmpty()) b.append("a $velikost shot. ")
            b.append(veta(z.popis)).append(".")

            val mluvci = SbFilmPrepis.repliky(z.repliky).map { it.first.trim() }.filter { it.isNotEmpty() }.distinct()
            if (mluvci.isNotEmpty()) b.append(" ").append(mluvci.joinToString(" and ")).append(if (mluvci.size > 1) " face" else " faces")
                .append(" the camera.")
        }
        b.append("\n\nPhotorealistic cinematic film stills with natural light, real materials and consistent colour grading. ")
            .append("No text, no letters, no numbers, no captions and no speech bubbles anywhere on the sheet.")
        return b.toString()
    }

    data class Policko(val cislo: Int, val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    const val PRAH_MEZERY = 60.0

    const val OKNO_MEZERY = 0.04

    fun mrizka(argb: IntArray, w: Int, h: Int, radku: Int = RADKU, sloupcu: Int = SLOUPCU): List<Policko>? {
        if (radku < 1 || sloupcu < 1) return null
        if (w < 30 || h < 30 || argb.size < w * h) return null
        fun jas(p: Int) = ((p shr 16 and 255) * 299 + (p shr 8 and 255) * 587 + (p and 255) * 114) / 1000.0
        fun sloupec(x: Int): Double { var s = 0.0; for (y in 0 until h) s += jas(argb[y * w + x]); return s / h }
        fun radek(y: Int): Double { var s = 0.0; for (x in 0 until w) s += jas(argb[y * w + x]); return s / w }
        fun najdi(delka: Int, prumer: (Int) -> Double, podil: Double): Int? {
            val stred = (delka * podil).toInt()
            val okno = maxOf(2, (delka * OKNO_MEZERY).toInt())
            val nej = (maxOf(1, stred - okno)..minOf(delka - 2, stred + okno)).minByOrNull { prumer(it) } ?: return null
            return nej.takeIf { prumer(it) < PRAH_MEZERY }
        }
        val xs = (1 until sloupcu).map { k -> najdi(w, ::sloupec, k.toDouble() / sloupcu) ?: return null }
        val ys = (1 until radku).map { k -> najdi(h, ::radek, k.toDouble() / radku) ?: return null }
        val hraniceX = listOf(0) + xs + listOf(w)
        val hraniceY = listOf(0) + ys + listOf(h)
        return (0 until radku * sloupcu).map { i ->
            val r = i / sloupcu
            val s = i % sloupcu
            Policko(i + 1, hraniceX[s], hraniceY[r], hraniceX[s + 1], hraniceY[r + 1])
        }
    }

    fun velikostStitku(p: Policko): Int = maxOf(28, (minOf(p.x1 - p.x0, p.y1 - p.y0) * 0.13).toInt())

    const val MAX_REFERENCI = 4

    fun platno(pomer: String): Pair<Int, Int> = when (pomer) {
        "9:16" -> 1152 to 2048
        "1:1" -> 1536 to 1536
        else -> 2048 to 1152
    }

    data class Reference(val soubor: java.io.File, val jmeno: String?)

    fun reference(s: SbFilmScene): List<Reference> {
        val r = mutableListOf<Reference>()
        s.prostredi?.let { r += Reference(it.soubor, null) }
        val jmena = mutableSetOf<String>()
        s.postavy.forEach { p ->
            val jm = s.jmenoFotky(p.soubor) ?: return@forEach
            if (jmena.add(jm.trim().lowercase())) r += Reference(p.soubor, jm)
        }
        s.postavyKnihovny.forEach { u ->
            if (u.vsechnaJmena.any { it.trim().lowercase() in jmena }) return@forEach
            val f = u.fotky.firstOrNull { it.role == RoleFotky.CELA } ?: u.fotky.firstOrNull { it.role == RoleFotky.TVAR }
                ?: u.fotky.firstOrNull() ?: return@forEach
            jmena.add(u.jmeno.trim().lowercase())
            r += Reference(f.soubor, u.jmeno)
        }
        return r.take(MAX_REFERENCI)
    }

    fun postavy(s: SbFilmScene, reference: List<Reference>): List<Postava> {
        val jmena = (s.vzhled.keys + reference.mapNotNull { it.jmeno }).distinctBy { it.trim().lowercase() }
        return jmena.map { jm ->
            val i = reference.indexOfFirst { it.jmeno?.equals(jm, ignoreCase = true) == true }
            val knihovna = s.postavyKnihovny.firstOrNull { it.je(jm) }?.let { SbKnihovnaFilm.vzhledProZadani(it) }
            val vzhled = s.vzhled.entries.firstOrNull { it.key.equals(jm, ignoreCase = true) }?.value ?: knihovna.orEmpty()
            Postava(jm, vzhled, if (i >= 0) i + 1 else null)
        }
    }

    fun prompt(s: SbFilmScene): String {
        val ref = reference(s)
        return prompt(s.panely, postavy(s, ref), s.pomer.kod, if (s.prostredi != null) 1 else null)
    }

    fun otisk(s: SbFilmScene): String {
        fun soubor(f: java.io.File?) = f?.let { "${it.absolutePath}:${it.length()}" } ?: "-"
        val casti = listOf(
            "list1", s.pomer.kod,
            s.panely.joinToString("\u0002") { "${it.typ}\u0003${it.popis}" },
            s.vzhled.entries.sortedBy { it.key }.joinToString("\u0002") { "${it.key}=${it.value}" },
            reference(s).joinToString("\u0002") { "${soubor(it.soubor)}=${it.jmeno.orEmpty()}" },
            soubor(s.prostredi?.soubor),
        )
        return java.security.MessageDigest.getInstance("SHA-256").digest(casti.joinToString("\u0001").toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun doplnekNavrhu(pocetFotek: Int, policek: Int = POLICEK): String =
        "\nThis film is drawn as one storyboard sheet of exactly $policek shots, so write exactly $policek PANEL lines. " +
            "Add to the first line: | LOOKS: <for every person: Name = age, gender, face, hair and clothing in plain " +
            "English words, separated by ;> | PLACE: <the one place of the whole scene: the location, the light, the " +
            "main colours and the main props in plain English words>" +
            (if (pocetFotek > 0) " | CAST: <photo 1 = Name; photo 2 = Name … for every attached photo>" else "") +
            ". In every PANEL line call each person by their name from LOOKS, also in place of he, she, him, her and " +
            "they, for example: Anna pushes Tom onto the bed. " +
            "In wide and medium shots every person is seen whole; a close-up shows the face and shoulders. " +
            "The person who speaks faces the camera."

    fun zadaniNavrhu(dej: String, sekundy: Int, pocetFotek: Int, policek: Int = POLICEK): String {
        val delka = if (sekundy == SbFilmPlan.DELKA_AUTO) "" else "Total length: $sekundy seconds. "
        val postavy = if (pocetFotek > 0)
            " The characters are the people in the attached photos (photo 1 = character 1, and so on)."
        else ""
        return "Story: ${dej.trim()}\n${delka}Number of shots: exactly $policek.$postavy" + doplnekNavrhu(pocetFotek, policek)
    }

    fun delkaProList(cilSekund: Int): Int = if (cilSekund in 1 until 18) SbFilmPlan.DELKA_AUTO else cilSekund

    val CIL_OBRAZKU: Int get() = delkaProList(SbFilmScene().cilSekund)

    fun zadaniObrazku(dej: String): String = zadaniNavrhu(dej, CIL_OBRAZKU, pocetFotek = 0)

    fun scenaZNavrhu(text: String, dej: String, pomer: String): SbFilmScene? {
        val spojeny = spojPoleNavrhu(text)
        val plan = SbFilmPlan.naplanujNavrh(spojeny, CIL_OBRAZKU, dej)
        if (plan.panely.size != POLICEK) return null
        return SbFilmScene(
            zdroj = SbZdroj.DEJ, kreslitList = true, dej = dej, cilSekund = CIL_OBRAZKU,
            nazev = SbFilmPlan.precti(spojeny).nazev.orEmpty(),
            panely = plan.panely, vzhled = plan.vzhled, hlasy = plan.hlasy,
            pomer = LongMmPomer.entries.firstOrNull { it.kod == pomer } ?: LongMmPomer.NASIRKU,
        )
    }

    fun promptZNavrhu(text: String, dej: String, pomer: String): String? = scenaZNavrhu(text, dej, pomer)?.let {
        prompt(it.panely, postavy(it, emptyList()), it.pomer.kod, null, misto(text))
    }

    fun seSpoustecem(prompt: String, spoustece: List<String>): String {
        val slova = spoustece.map { it.trim().trimEnd('.', ',') }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.filterNot { prompt.contains(it, ignoreCase = true) }
        return if (slova.isEmpty()) prompt else slova.joinToString(", ") + ". " + prompt
    }

    private val POLE_NAVRHU = Regex("""(?i)^[\s*\-•|]*(LOOKS|PLACE|CAST)\s*\**\s*:""")

    fun spojPoleNavrhu(text: String): String {
        val pole = mutableListOf<String>()
        val zbytek = mutableListOf<String>()
        text.lines().forEach { r ->
            val m = POLE_NAVRHU.find(r)
            if (m == null) zbytek += r
            else pole += m.groupValues[1].uppercase() + ":" + r.substring(m.range.last + 1).replace("*", "").trimEnd()
        }
        if (pole.isEmpty()) return text
        val doplnek = pole.joinToString("") { " | $it" }
        val i = zbytek.indexOfFirst { it.trim().trim('*', '-', '•').trim().startsWith("TITLE", ignoreCase = true) }
        if (i < 0) return (listOf("TITLE: none$doplnek") + zbytek).joinToString("\n")
        zbytek[i] = zbytek[i].trimEnd() + doplnek
        return zbytek.joinToString("\n")
    }

    private val MISTO = Regex("""(?i)\bPLACE\s*\**\s*:\s*([^|\n]*)""")

    fun misto(text: String): String {
        val v = MISTO.find(text)?.groupValues?.get(1)?.replace("*", "")?.trim()?.trimEnd('.', ' ', ';', ',').orEmpty()
        return if (v.equals("none", ignoreCase = true)) "" else v
    }

    private val CAST = Regex("""(?i)\bCAST\s*:\s*([^|\n]*)""")
    private val FOTKA = Regex("""(?i)photo\s*(\d+)\s*[=:–-]\s*([^;]+)""")

    fun obsazeni(text: String): Map<Int, String> {
        val pole = CAST.find(text)?.groupValues?.get(1) ?: return emptyMap()
        return FOTKA.findAll(pole).mapNotNull { m ->
            val jm = m.groupValues[2].trim().trim('"', '„', '“', '.', ' ')
            m.groupValues[1].toIntOrNull()?.takeIf { jm.isNotEmpty() && !jm.equals("none", true) }?.let { it to jm }
        }.toMap()
    }
}
