package cz.promptlab.h3video.data

object SbCteniTok {

    interface Obraz {
        val sirka: Int
        val vyska: Int

        fun original(): ByteArray

        fun vyrezPng(x0: Int, y0: Int, x1: Int, y1: Int, meritko: Float): ByteArray

        fun bunky(): List<SbPanelyObrazu.Bunka>?

        fun vyskaPisma(panely: List<SbPanelyObrazu.Obdelnik>): Float? = null

        fun bubliny(): List<SbPanelyObrazu.Obdelnik> = emptyList()

        fun pasyPopisku(panely: List<SbPanelyObrazu.Obdelnik>): List<SbPanelyObrazu.Obdelnik?> = panely.map { null }
    }

    interface Model {

        suspend fun nahraj(png: ByteArray, nazev: String): String

        suspend fun precti(jmeno: String, otazka: String, krok: Int): String

        suspend fun prectiVic(dotazy: List<Pair<String, String>>, krok: Int): List<String> =
            dotazy.map { (jmeno, otazka) -> precti(jmeno, otazka, krok) }

        suspend fun ocr(jmeno: String, oblasti: List<SbPanelyObrazu.Obdelnik>, krok: Int): List<String>? = null

        suspend fun ocrVetsi(jmeno: String, oblasti: List<SbPanelyObrazu.Obdelnik>, krok: Int): List<String>? = null
    }

    interface Prubeh {

        fun radku(pocet: Int) {}
        fun krokNavic(): Int

        fun davka(pocet: Int): Int = krokNavic()
    }

    data class Vysledek(

        val text: String,
        val repliky: Map<Int, String>,
        val nalady: Map<Int, String>,
        val zvuky: Map<Int, String>,
        val deje: Map<Int, String>,
        val kamery: Map<Int, String>,
        val poRadcich: Boolean,

        val naladyOpis: Map<Int, String> = emptyMap(),
        val dejeOpis: Map<Int, String> = emptyMap(),

        val nejiste: Set<Int> = emptySet(),

        val sporne: Map<Int, String> = emptyMap(),

        val ocrOpravy: Map<Int, String> = emptyMap(),

        val nadpisy: Map<Int, String> = emptyMap(),

        val nadpisyOpis: Map<Int, String> = emptyMap(),

        val sbor: Set<Int> = emptySet(),

        val jedenMluvci: Boolean = false,

        val zabery: Map<Int, String> = emptyMap(),

        val bezReplik: Set<Int> = emptySet(),

        val texty: Map<Int, List<String>> = emptyMap(),

        val hudba: Map<Int, String> = emptyMap(),

        val oznaceni: Map<Int, String> = emptyMap(),

        val bublinyBezJmen: Set<Int> = emptySet(),

        val panelyZObrazu: Boolean = false,
    )

    fun podlePoctu(bunky: List<SbPanelyObrazu.Bunka>?, pocet: Int): List<SbPanelyObrazu.Obdelnik>? {
        val vse = bunky ?: return null
        val plne = vse.filter { !it.prazdna }
        return when (pocet) {
            plne.size -> plne.map { it.obdelnik }
            vse.size -> vse.map { it.obdelnik }
            else -> null
        }
    }

    data class Nastaveni(
        val panelPx: Float = 500f,

        val dvaPohledy: Boolean = false,
        val druhePomer: Float = 0.85f,

        val pismoPx: Float = 30f,
    )

    private class Opis(
        val repliky: Map<Int, String>,
        val nalady: Map<Int, String>,
        val zvuky: Map<Int, String>,
        val deje: Map<Int, String>,
        val nadpisy: Map<Int, String>,
        val sbor: Set<Int>,
        val zabery: Map<Int, String>,
        val texty: Map<Int, List<String>>,
        val hudba: Map<Int, String>,
        val kody: Map<Int, String>,
    ) {
        companion object {
            fun z(t: String) = Opis(
                SbFilmPlan.prectiRepliky(t), SbFilmPlan.prectiNalady(t), SbFilmPlan.prectiZvuky(t), SbFilmPlan.prectiDeje(t),
                SbFilmPlan.prectiNadpisy(t), SbFilmPlan.prectiSbor(t), SbFilmPlan.prectiZabery(t),
                SbFilmPlan.prectiTexty(t), SbFilmPlan.prectiHudbu(t), SbFilmPlan.prectiKody(t),
            )
        }
    }

    fun jedenMluvciBezJmena(cteni: SbCteni, radky: Map<Int, String>): Boolean {
        val vRadcich = radky.values.filter { it.isNotBlank() }

        if (vRadcich.isEmpty() || vRadcich.any { r -> SbFilmPrepis.repliky(r).any { !SbFilmPrepis.jeVypravec(it.first) } }) return false
        val jmena = cteni.panely.flatMap { SbFilmPrepis.repliky(it.repliky).map { r -> r.first } }
            .filter { SbFilmPrepis.jePostava(it) }.map { it.lowercase() }.distinct()
        val hlasy = cteni.hlasy.keys.filter { SbFilmPrepis.jePostava(it) }
        val vzhled = cteni.vzhled.keys.filter { SbFilmPrepis.jePostava(it) }

        if (jmena.isEmpty() && hlasy.size >= 2) return false
        return jmena.size <= 1 || hlasy.size == 1 || vzhled.size == 1
    }

    fun zvukovyEfekt(text: String): Boolean {
        val t = text.trim()
        val pismena = t.filter { it.isLetter() }
        return t.endsWith("!") && pismena.length >= 3 && pismena.all { it.isUpperCase() } &&
            t.split(Regex("""\s+""")).count { s -> s.any { it.isLetter() } } <= 2
    }

    private fun maJmeno(r: String) = SbFilmPrepis.repliky(r).any { !SbFilmPrepis.jeVypravec(it.first) }

    fun pravopisJmen(cteni: SbCteni, radky: List<Pair<Int, List<String>>>, ocr: Map<Int, List<String>>): Map<String, String> {
        val postavy = (cteni.panely.flatMap { SbFilmPrepis.repliky(it.repliky).map { r -> r.first } } + cteni.hlasy.keys + cteni.vzhled.keys)
            .filter { SbFilmPrepis.jePostava(it) }.distinct()
        if (postavy.isEmpty()) return emptyMap()
        val celek = cteni.panely.associate { p -> p.cislo to SbFilmPrepis.repliky(p.repliky).map { it.first }.filter { SbFilmPrepis.jePostava(it) } }
        fun stitkyOcr(t: String) = Regex("""(?<![\p{L}])([\p{Lu}][\p{L}-]{1,20})\s*:""").findAll(t).map { it.groupValues[1] }
            .filter { SbFilmPrepis.jePostava(it) }.toList()
        val ocrPanelu = ocr.mapValues { (_, t) -> t.flatMap { stitkyOcr(it) } }
        fun kostra(s: String) = SbOcrShoda.kostra(s)
        fun podobne(a: String, b: String): Boolean {
            val x = kostra(a); val y = kostra(b)
            if (x.isEmpty() || y.isEmpty()) return false
            return x == y || (minOf(x.length, y.length) >= 4 && x[0] == y[0] && SbOcrShoda.vzdalenost(x, y) <= 2)
        }

        fun m(s: String) = s.lowercase()

        val varianty = mutableMapOf<String, MutableSet<String>>()
        fun dukaz(n: Int, jmena: List<String>) {
            val cele = celek[n]?.map { m(it) } ?: return
            val tady = jmena.map { m(it) }
            for (v in tady.distinct()) {
                if (v in cele || postavy.any { m(it) == v }) continue
                cele.filter { p -> p !in tady && podobne(v, p) }.distinct().singleOrNull()?.let { p -> varianty.getOrPut(p) { mutableSetOf() } += v }
            }
        }
        radky.forEach { (n, j) -> dukaz(n, j.filter { SbFilmPrepis.jePostava(it) }) }
        ocrPanelu.forEach { (n, j) -> dukaz(n, j) }
        val radkova = radky.flatMap { it.second }
        val ocrVse = ocrPanelu.values.flatten()
        val mapa = linkedMapOf<String, String>()
        for ((p, vs) in varianty) {
            val vse = listOf(p) + vs.toList()

            fun nadVerzalkou(o: String) = vse.any { w -> w != m(o) && w.length == o.length &&
                o.indices.all { i -> w[i] == m(o)[i] || (o[i].isUpperCase() && kostra(w[i].toString()) == kostra(o[i].toString())) } }
            val zOcr = vse.associateWith { v -> ocrVse.count { m(it) == v && !nadVerzalkou(it) } }
            val zRadku = vse.associateWith { v -> radkova.count { m(it) == v } + if (v == p) 1 else 0 }
            val vitez = if (zOcr.values.any { it > 0 }) vse.maxWith(compareBy<String> { zOcr.getValue(it) }.thenBy { zRadku.getValue(it) })
            else vse.maxWith(compareBy<String> { zRadku.getValue(it) }.thenBy { if (it == p) 1 else 0 })

            val tvar = postavy.firstOrNull { m(it) == vitez }
                ?: (radkova + ocrVse).filter { m(it) == vitez }.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
            (postavy + radkova + ocrVse).filter { m(it) in vse && m(it) != vitez }.distinct().forEach { mapa[it] = tvar }
        }
        return mapa
    }

    const val PANEL_MLUVCI_PX = 900f

    fun neutralniStitky(cteni: SbCteni, vytistene: String): Map<String, String> {
        val zPanelu = cteni.panely.flatMap { SbFilmPrepis.repliky(it.repliky).map { r -> r.first } }
            .filter { SbFilmPrepis.jePostava(it) }.distinctBy { it.lowercase() }

        val zHlasu = if (zPanelu.size >= 2) emptyList()
        else cteni.hlasy.keys.filter { h -> SbFilmPrepis.jePostava(h) && zPanelu.none { it.equals(h, true) } }
        val jmena = zPanelu + zHlasu
        if (jmena.size < 2) return emptyMap()
        val text = vytistene.lowercase()

        if (jmena.any { j -> Regex("""(?<![\p{L}\p{N}])${Regex.escape(j.lowercase())}\s*:""").containsMatchIn(text) }) return emptyMap()
        val stitky = linkedMapOf<String, String>()
        for (j in jmena) {
            val hlas = cteni.hlasy.entries.firstOrNull { it.key.equals(j, true) }?.value.orEmpty()
            val zaklad = SbFilmPlan.neutralniJmeno(j, hlas) ?: j
            var s = zaklad
            var k = 2
            while (stitky.values.any { it.equals(s, true) }) s = "$zaklad ${k++}"
            stitky[j] = s
        }
        return stitky
    }

    fun zVerzalek(t: String): String {
        val pismena = t.filter { it.isLetter() }
        if (pismena.length < 4 || !pismena.all { it.isUpperCase() }) return t
        val sb = StringBuilder(t.lowercase())
        var zacatek = true
        for (i in sb.indices) {
            val c = sb[i]
            when {
                c.isLetter() -> { if (zacatek) sb.setCharAt(i, c.uppercaseChar()); zacatek = false }
                c in ".!?…" && (i + 1 >= sb.length || sb[i + 1].isWhitespace()) && sb.substring(0, i).any { it.isLetter() } -> zacatek = true
            }
        }
        return sb.toString()
    }

    fun mluvciZPopisu(popis: String, jmena: Map<String, List<String>>): String? {
        val slovesa = "says|asks|tells|replies|responds|answers|insists|shouts|yells|whispers|explains|complains|admits|" +
            "suggests|protests|corrects|announces|wonders|exclaims|remarks|adds|retorts|claims|denies|agrees|refuses"
        val nalezy = jmena.mapNotNull { (stitek, vsechna) ->
            vsechna.mapNotNull { j ->
                Regex("""(?i)(?<![\p{L}])${Regex.escape(j)}(?![\p{L}])(?:\s+\p{L}+){0,2}?\s+(?:$slovesa)\b""").find(popis)?.range?.first
            }.minOrNull()?.let { stitek to it }
        }
        if (nalezy.isEmpty()) return null
        val prvni = nalezy.minOf { it.second }
        return nalezy.filter { it.second == prvni }.singleOrNull()?.first
    }

    fun jedenZaber(text: String): String {

        val radky = text.replace(Regex("""\s*(?=\bPANEL\s*\d+\s*\|)"""), "\n").lines()
        val hlava = radky.filterNot { it.trimStart().startsWith("PANEL", ignoreCase = true) }.filter { it.isNotBlank() }
        val panely = radky.filter { it.trimStart().startsWith("PANEL", ignoreCase = true) }.map { r -> r.split("|").map { it.trim() } }
        if (panely.size < 2) return text
        val prvni = panely.first()
        val deje = panely.mapNotNull { it.getOrNull(4)?.takeIf { d -> d.isNotBlank() && !d.equals("none", true) } }
        val repliky = panely.flatMap { it.drop(5) }.filter { it.isNotBlank() && !it.equals("none", true) }
        val panel = listOf("PANEL 1", "none", prvni.getOrNull(2) ?: "none", prvni.getOrNull(3) ?: "none",
            deje.joinToString(" ") { d -> d.trimEnd().let { if (it.last() in ".!?") it else "$it." } }.ifBlank { "none" }) +
            repliky.ifEmpty { listOf("none") }
        return (hlava + panel.joinToString(" | ")).joinToString("\n")
    }

    private fun sloucene(cteni: SbCteni, radky: Map<Int, String>, jedenMluvci: Boolean, bezReplik: Set<Int> = emptySet()): List<SbPrecteny> =
        SbFilmPrepis.slucCteni(
            cteni.panely.map { if (it.cislo in bezReplik) it.copy(repliky = "") else it }, radky,
            cteni.hlasy.keys + cteni.vzhled.keys,
        ).map { p ->

            val r = SbFilmPrepis.opravHacky(p.repliky).replace(Regex("([„\"])([^“\"]*)([“\"])")) {
                it.groupValues[1] + zVerzalek(it.groupValues[2]) + it.groupValues[3]
            }
            if (!jedenMluvci) p.copy(repliky = r)
            else p.copy(repliky = SbFilmPrepis.repliky(r).joinToString("; ") { (kdo, co) ->

                "${if (SbFilmPrepis.jeVypravec(kdo)) kdo else SbFilmPlan.VYCHOZI_MLUVCI}: „$co“"
            })
        }

    suspend fun precti(obraz: Obraz, model: Model, prubeh: Prubeh, nastaveni: Nastaveni = Nastaveni()): Vysledek {
        val jmeno = model.nahraj(obraz.original(), "sbfilm_storyboard.png")
        var prvni = model.precti(jmeno, SbFilmPlan.OTAZKA_CTENI, 0)
        var cteni = SbFilmPlan.precti(prvni)

        val bunkyObrazu = obraz.bunky()
        val jednaFotka = (bunkyObrazu?.count { !it.prazdna } ?: 0) <= 1
        if (jednaFotka && cteni.panely.size >= 2 && cteni.radku == null && cteni.sloupcu == null) {
            prvni = jedenZaber(prvni)
            cteni = SbFilmPlan.precti(prvni)
        }

        val avTabulka = SbFilmPlan.jeAvTabulka(prvni, cteni) || (cteni.radku == 1 && cteni.sloupcu == cteni.panely.size &&
            obraz.vyska > obraz.sirka * 1.2 && SbFilmPlan.jeAvTabulka(prvni, cteni.copy(radku = cteni.panely.size)))

        val sKody = cteni.panely.any { it.oznaceni.isNotBlank() }
        val sloupcu = if (avTabulka) 1 else cteni.sloupcu ?: 0

        val radku = (if (avTabulka) cteni.panely.size else cteni.radku ?: 0).let { r ->
            val n = cteni.panely.size
            if (sloupcu >= 1 && n > 0 && r * sloupcu >= n + sloupcu) (n + sloupcu - 1) / sloupcu else r
        }
        val opravene = mutableMapOf<Int, String>()
        val nalady = mutableMapOf<Int, String>()
        val zvuky = mutableMapOf<Int, String>()
        val deje = mutableMapOf<Int, String>()
        val kamery = mutableMapOf<Int, String>()
        val nadpisy = mutableMapOf<Int, String>()
        val sbor = mutableSetOf<Int>()
        val zabery = mutableMapOf<Int, String>()

        val textyRadku = mutableMapOf<Int, List<String>>()
        val hudba = mutableMapOf<Int, String>()
        val kody = mutableMapOf<Int, String>()

        val radkyVsechny = podlePoctu(bunkyObrazu, cteni.panely.size)?.let { SbPanelyObrazu.radky(it) }
        val jednaRadaSPopisky = radkyVsechny?.size == 1 && cteni.panely.size >= 2 &&
            obraz.pasyPopisku(radkyVsechny[0]).all { it != null }
        val radkyObrazu = radkyVsechny?.takeIf { it.size >= 2 || jednaRadaSPopisky }

        val panelyObrazu: List<SbPanelyObrazu.Obdelnik>? = radkyObrazu?.flatten()
            ?: podlePoctu(bunkyObrazu, cteni.panely.size)
            ?: if (jednaFotka && cteni.panely.size == 1) listOf(SbPanelyObrazu.Obdelnik(0, 0, obraz.sirka, obraz.vyska)) else null

        val nepravidelne = cteni.radkyMrizky?.takeIf { radkyObrazu == null && !avTabulka && it.sum() == cteni.panely.size }
        val poRadcich = radkyObrazu != null || nepravidelne != null || (radku >= 2 && sloupcu >= 1 && radku * sloupcu >= cteni.panely.size)
        val skutecne = radkyObrazu?.size ?: nepravidelne?.size ?: if (poRadcich) radku else 0
        prubeh.radku(skutecne)
        val nejiste = mutableSetOf<Int>()
        val sporne = mutableMapOf<Int, String>()

        val pismo = radkyObrazu?.let { obraz.vyskaPisma(it.flatten()) }
        fun meritko(pomer: Float, sirkaVyrezu: Int, panelu: Int): Float =
            if (pismo != null && pismo > 0f) (nastaveni.pismoPx * pomer / pismo).coerceIn(1f, 3f)
            else SbFilmPlan.zvetseniRadku(sirkaVyrezu, panelu, nastaveni.panelPx * pomer)

        class Radek(val od: Int, val doP: Int, val obr: List<SbPanelyObrazu.Obdelnik>?, val a: String, val b: String?)
        val prepisyRadku = mutableListOf<Radek>()
        if (poRadcich) {

            class Pruh(val r: Int, val y0: Int, val y1: Int, val od: Int, val doP: Int, val obr: List<SbPanelyObrazu.Obdelnik>?, val otazka: String, val vRadku: Int)
            val pruhy = mutableListOf<Pruh>()
            var prvniVRadku = 1
            for (r in 0 until skutecne) {
                val v = obraz.vyska / skutecne
                val presah = v / 20

                val radekObr = radkyObrazu?.get(r)
                val y0 = if (radekObr != null) (radekObr.minOf { it.y0 } - presah / 2).coerceAtLeast(0)
                else (r * v - presah).coerceAtLeast(0)
                val y1 = if (radekObr != null) (radekObr.maxOf { it.y1 } + presah / 2).coerceAtMost(obraz.vyska)
                else ((r + 1) * v + presah).coerceAtMost(obraz.vyska)
                val vRadkuNep = nepravidelne?.get(r)
                val odPanelu = if (radekObr != null || vRadkuNep != null) prvniVRadku else r * sloupcu + 1
                val doPanelu = if (radekObr != null) prvniVRadku + radekObr.size - 1
                else if (vRadkuNep != null) prvniVRadku + vRadkuNep - 1 else (r + 1) * sloupcu
                prvniVRadku += radekObr?.size ?: vRadkuNep ?: 0
                val vRadku = doPanelu - odPanelu + 1
                val otazka = if (avTabulka && odPanelu == doPanelu) SbFilmPlan.otazkaRadkuTabulky(odPanelu)
                else SbFilmPlan.otazkaRadku(odPanelu, doPanelu)
                pruhy += Pruh(r, y0, y1, odPanelu, doPanelu, radekObr, otazka, vRadku)
            }
            fun precisluj(t: String, od: Int) = if (sKody) SbFilmPlan.precislujPrepis(t, od) else t
            if (!nastaveni.dvaPohledy) {

                val dotazy = pruhy.map { p ->
                    model.nahraj(obraz.vyrezPng(0, p.y0, obraz.sirka, p.y1, meritko(1f, obraz.sirka, p.vRadku)), "sbfilm_radek${p.r + 1}.png") to p.otazka
                }
                val texty = if (dotazy.isEmpty()) emptyList() else model.prectiVic(dotazy, 1)
                pruhy.forEachIndexed { i, p -> prepisyRadku += Radek(p.od, p.doP, p.obr, precisluj(texty[i], p.od), null) }
            } else for (p in pruhy) {
                suspend fun cti(meritko: Float, nazev: String, krok: Int): String {
                    val jm = model.nahraj(obraz.vyrezPng(0, p.y0, obraz.sirka, p.y1, meritko), nazev)
                    return precisluj(model.precti(jm, p.otazka, krok), p.od)
                }

                val a = cti(meritko(1f, obraz.sirka, p.vRadku), "sbfilm_radek${p.r + 1}.png", 1)

                val pasy = p.obr?.let { obraz.pasyPopisku(it) }?.takeIf { q -> q.all { it != null } }?.filterNotNull()
                val b = if (pasy != null) {
                    val m = meritko(1f, obraz.sirka, p.vRadku)
                    val py0 = (pasy.minOf { it.y0 } - 4).coerceAtLeast(0)
                    val py1 = (pasy.maxOf { it.y1 } + 4).coerceAtMost(obraz.vyska)
                    val jm = model.nahraj(obraz.vyrezPng(0, py0, obraz.sirka, py1, m), "sbfilm_radek${p.r + 1}b.png")
                    precisluj(model.precti(jm, p.otazka, prubeh.krokNavic()), p.od)
                } else cti(meritko(nastaveni.druhePomer, obraz.sirka, p.vRadku), "sbfilm_radek${p.r + 1}b.png", prubeh.krokNavic())
                prepisyRadku += Radek(p.od, p.doP, p.obr, a, b)
            }
        }
        val uvozovkyNaListu = prepisyRadku.any { SbFilmPlan.maUvozovky(it.a) || it.b?.let(SbFilmPlan::maUvozovky) == true }

        var radkyMajiJmena = false

        val jmenaVRadcich = mutableListOf<Pair<Int, List<String>>>()

        val ocrTexty = mutableListOf<Pair<Int, String>>()

        val vytistene = StringBuilder()
        prepisyRadku.forEach { vytistene.append(it.a).append('\n').append(it.b.orEmpty()).append('\n') }
        val opisy = prepisyRadku.map { radek ->
            Opis.z(SbFilmPlan.prevedPrepis(radek.a, uvozovkyNaListu)) to radek.b?.let { Opis.z(SbFilmPlan.prevedPrepis(it, uvozovkyNaListu)) }
        }

        val samostatne = mutableListOf<Pair<Int, Pair<String, String>>>()
        prepisyRadku.forEachIndexed { i, radek ->
            val radekObr = radek.obr ?: return@forEachIndexed
            val (a, b) = opisy[i]
            for (n in radek.od..radek.doP) {
                val celeRepl = cteni.panely.firstOrNull { it.cislo == n }?.repliky
                if (SbShoda.vyber(listOfNotNull(a.repliky[n], b?.repliky?.get(n), celeRepl)) != null) continue
                val o = radekObr[n - radek.od]
                val jm = model.nahraj(obraz.vyrezPng(o.x0, o.y0, o.x1, o.y1, meritko(1f, o.sirka, 1)), "sbfilm_panel$n.png")
                samostatne += n to (jm to if (avTabulka) SbFilmPlan.otazkaRadkuTabulky(n) else SbFilmPlan.otazkaRadku(n, n))
            }
        }
        val panelSam: Map<Int, String> = if (samostatne.isEmpty()) emptyMap()
        else samostatne.map { it.first }.zip(model.prectiVic(samostatne.map { it.second }, prubeh.davka(samostatne.size))).toMap()
        for ((iRadku, radek) in prepisyRadku.withIndex()) {
            val (a, b) = opisy[iRadku]
            if (listOfNotNull(a, b).any { o -> o.repliky.values.any { maJmeno(it) } }) radkyMajiJmena = true
            listOfNotNull(a, b).forEach { o -> o.repliky.forEach { (n, r) -> jmenaVRadcich += n to SbFilmPrepis.repliky(r).map { it.first } } }
            val radekObr = radek.obr
            val odPanelu = radek.od
            for (n in radek.od..radek.doP) {
                val celeRepl = cteni.panely.firstOrNull { it.cislo == n }?.repliky
                val kandidati = listOfNotNull(a.repliky[n], b?.repliky?.get(n), celeRepl)
                var volba = SbShoda.vyber(kandidati)
                val vsechna = kandidati.toMutableList()

                if (volba == null && radekObr != null) {
                    val t = panelSam.getValue(n)
                        .let { if (sKody) SbFilmPlan.precislujPrepis(it, n) else it }
                    vytistene.append(t).append('\n')
                    val c = Opis.z(SbFilmPlan.prevedPrepis(t, uvozovkyNaListu))
                    if (c.repliky.values.any { maJmeno(it) }) radkyMajiJmena = true
                    c.repliky.forEach { (m, r) -> jmenaVRadcich += m to SbFilmPrepis.repliky(r).map { it.first } }
                    c.repliky[n]?.let { vsechna += it }
                    volba = SbShoda.vyber(vsechna)
                    if (volba == null) nejiste += n
                }
                if (n !in nejiste) SbShoda.sporna(vsechna)?.let { sporne[n] = it }

                (volba ?: a.repliky[n] ?: b?.repliky?.get(n))?.let { opravene[n] = it }
                (SbShoda.vyber(listOfNotNull(a.nalady[n], b?.nalady?.get(n))) ?: a.nalady[n] ?: b?.nalady?.get(n))?.let { nalady[n] = it }
                (SbShoda.vyber(listOfNotNull(a.zvuky[n], b?.zvuky?.get(n))) ?: a.zvuky[n] ?: b?.zvuky?.get(n))?.let { zvuky[n] = it }
                (SbShoda.vyber(listOfNotNull(a.deje[n], b?.deje?.get(n))) ?: a.deje[n] ?: b?.deje?.get(n))?.let { deje[n] = it }
                (SbShoda.vyber(listOfNotNull(a.nadpisy[n], b?.nadpisy?.get(n))) ?: a.nadpisy[n] ?: b?.nadpisy?.get(n))?.let { nadpisy[n] = it }
                if (n in a.sbor || b?.sbor?.contains(n) == true) sbor += n
                (a.zabery[n] ?: b?.zabery?.get(n))?.let { zabery[n] = it }
                (a.texty[n] ?: b?.texty?.get(n))?.let { textyRadku[n] = it }
                (a.hudba[n] ?: b?.hudba?.get(n))?.let { hudba[n] = it }
                (a.kody[n] ?: b?.kody?.get(n))?.let { kody[n] = it }
            }
        }

        val bublinyBezJmen = mutableSetOf<Int>()

        val komiks = !uvozovkyNaListu && !radkyMajiJmena &&
            cteni.panely.none { SbFilmPrepis.repliky(it.repliky).isNotEmpty() || SbFilmPlan.maUvozovky(it.repliky) }
        if (komiks) for (p in cteni.panely) {
            val n = p.cislo
            if (!opravene[n].isNullOrBlank()) continue
            val w = holaReplika(p.repliky) ?: continue
            if (!poRadcich) {
                opravene[n] = "${SbFilmPlan.VYCHOZI_MLUVCI}: „$w“"
                bublinyBezJmen += n
                continue
            }
            val d = deje[n]?.takeIf { it.isNotBlank() } ?: continue
            if (SbOcrShoda.podilVOcr(w, d) < 0.5) continue
            opravene[n] = "${SbFilmPlan.VYCHOZI_MLUVCI}: „${d.trim().trim('"', '„', '“', '”')}“"
            deje.remove(n)
            bublinyBezJmen += n
        }

        val ocrOpravy = mutableMapOf<Int, String>()

        val ocrPopisku = mutableMapOf<Int, String>()
        if (radkyObrazu != null) {
            val panely = radkyObrazu.flatten()
            val pasy = obraz.pasyPopisku(panely)
            val oblasti = panely.mapIndexed { i, p -> pasy.getOrNull(i) ?: p }
            val texty = runCatching { model.ocr(jmeno, oblasti, prubeh.krokNavic()) }.getOrNull()
            val porovnani = mutableMapOf<Int, SbOcrShoda.Porovnani>()
            if (texty != null && texty.size == panely.size) texty.forEachIndexed { i, ocrText ->
                val n = i + 1
                ocrPopisku[n] = ocrText
                ocrTexty += n to ocrText
                vytistene.append(ocrText).append('\n')

                deje[n]?.let { d -> if (SbOcrShoda.podilVOcr(d, ocrText) >= 0.5) deje[n] = SbOcrShoda.porovnej(d, ocrText, jenDiakritika = true).text }
                val repl = opravene[n] ?: return@forEachIndexed
                porovnani[n] = SbOcrShoda.porovnejRepliky(repl, ocrText)
            }

            val potvrdit = porovnani.filterValues { it.opravy.isNotEmpty() }.keys.sorted()
            val vetsi = if (potvrdit.isEmpty()) null
            else runCatching { model.ocrVetsi(jmeno, potvrdit.map { oblasti[it - 1] }, prubeh.krokNavic()) }.getOrNull()
                ?.takeIf { it.size == potvrdit.size }
            vetsi?.let { t -> potvrdit.zip(t).forEach { (n, t3) -> porovnani[n] = SbOcrShoda.porovnejRepliky(opravene.getValue(n), ocrPopisku.getValue(n), t3) } }
            for ((n, por) in porovnani.toSortedMap()) {
                val ocrText = ocrPopisku.getValue(n)
                if (por.opravy.isNotEmpty()) {
                    opravene[n] = por.text
                    ocrOpravy[n] = por.opravy.joinToString(", ") { "${it.z} → ${it.na}" }
                }

                val text = SbFilmPrepis.repliky(opravene[n] ?: "").joinToString(" ") { it.second }
                if (text.isNotBlank() && SbOcrShoda.kostra(ocrText).contains(SbOcrShoda.kostra(text)) &&
                    normDiakritika(ocrText).contains(normDiakritika(text))) sporne.remove(n)

                if (por.neprijate.isNotEmpty()) sporne[n] = listOfNotNull(
                    sporne[n], por.neprijate.joinToString("; ") { "${it.z} / ${it.na}" },
                ).joinToString("; ")
            }
        }

        val bezReplik = mutableSetOf<Int>()
        val jenZCelku = cteni.panely.filter { p -> SbFilmPrepis.repliky(p.repliky).isNotEmpty() && opravene[p.cislo].isNullOrBlank() }

        val overit = mutableMapOf<Int, List<Pair<String, String>>>()
        for (p in jenZCelku) {
            val (efekty, repl) = SbFilmPrepis.repliky(p.repliky).partition { zvukovyEfekt(it.second) }
            efekty.forEach { (_, co) -> zvuky[p.cislo] = listOfNotNull(zvuky[p.cislo], co).joinToString(" ") }
            if (repl.isEmpty()) bezReplik += p.cislo else overit[p.cislo] = repl
            if (efekty.isNotEmpty() && repl.isNotEmpty()) opravene[p.cislo] = repl.joinToString("; ") { (k, c) -> "$k: „$c“" }
        }

        val dejBezOcr = deje.filter { (n, d) -> ocrPopisku[n]?.let { SbOcrShoda.podilVOcr(d, it) >= 0.5 } != true }.keys
        if (radkyObrazu != null && (overit.isNotEmpty() || dejBezOcr.isNotEmpty())) {
            val panely = radkyObrazu.flatten()
            val cisla = (overit.keys + dejBezOcr).filter { it in 1..panely.size }.sorted()
            val texty = if (cisla.isEmpty()) null
            else runCatching { model.ocr(jmeno, cisla.map { panely[it - 1] }, prubeh.krokNavic()) }.getOrNull()
            if (texty != null && texty.size == cisla.size) {
                val ocrPanelu = cisla.zip(texty).toMap().toMutableMap()
                texty.forEach { vytistene.append(it).append('\n') }
                cisla.zip(texty).forEach { ocrTexty += it }
                for (n in dejBezOcr) {
                    val d = deje[n] ?: continue
                    val t = ocrPanelu[n] ?: continue
                    if (SbOcrShoda.podilVOcr(d, t) >= 0.5) deje[n] = SbOcrShoda.porovnej(d, t, jenDiakritika = true).text
                }
                fun jinde(n: Int, co: String): Boolean =
                    opravene.any { (m, r) -> m != n && SbFilmPrepis.repliky(r).any { normRepl(it.second) == normRepl(co) } } ||
                        ocrPanelu.any { (m, t) -> m != n && m in overit && SbOcrShoda.podilVOcr(co, t) >= 0.75 }

                fun tichy(m: Int) = m in 1..panely.size && m !in overit && opravene[m].isNullOrBlank() &&
                    cteni.panely.none { it.cislo == m && SbFilmPrepis.repliky(it.repliky).isNotEmpty() }
                val bezOcrSvehoPanelu = cisla.filter { it in overit }.filter { n ->
                    overit.getValue(n).any { (_, co) -> SbOcrShoda.podilVOcr(co, ocrPanelu.getValue(n)) < 0.5 && !jinde(n, co) }
                }
                val sousede = bezOcrSvehoPanelu.flatMap { listOf(it - 1, it + 1) }.filter { tichy(it) && it !in ocrPanelu }.distinct().sorted()
                if (sousede.isNotEmpty()) {
                    val t = runCatching { model.ocr(jmeno, sousede.map { panely[it - 1] }, prubeh.krokNavic()) }.getOrNull()
                    if (t != null && t.size == sousede.size) sousede.zip(t).forEach { (m, x) ->
                        ocrPanelu[m] = x; vytistene.append(x).append('\n')
                    }
                }
                fun kamPatri(n: Int, co: String): Int? = listOf(n - 1, n + 1)
                    .filter { tichy(it) && ocrPanelu[it]?.let { t -> SbOcrShoda.podilVOcr(co, t) >= 0.75 } == true }
                    .maxByOrNull { SbOcrShoda.podilVOcr(co, ocrPanelu.getValue(it)) }
                val presunute = mutableMapOf<Int, MutableList<Pair<String, String>>>()

                val potvrditPanely = cisla.filter { it in overit }.filter { n ->
                    overit.getValue(n).any { (_, co) ->
                        SbOcrShoda.podilVOcr(co, ocrPanelu.getValue(n)) >= 0.5 && SbOcrShoda.porovnej(co, ocrPanelu.getValue(n)).opravy.isNotEmpty()
                    }
                }
                val vetsiPanelu = if (potvrditPanely.isEmpty()) emptyMap()
                else runCatching { model.ocrVetsi(jmeno, potvrditPanely.map { panely[it - 1] }, prubeh.krokNavic()) }.getOrNull()
                    ?.takeIf { it.size == potvrditPanely.size }?.let { potvrditPanely.zip(it).toMap() } ?: emptyMap()
                for (n in cisla.filter { it in overit }) {
                    val ocrText = ocrPanelu.getValue(n)
                    val potvrzene = mutableListOf<Pair<String, String>>()
                    var nejiste = false
                    val opravy = mutableListOf<SbOcrShoda.Oprava>()
                    val sporna = mutableListOf<SbOcrShoda.Oprava>()
                    for ((kdo, co) in overit.getValue(n)) {
                        val kam = kamPatri(n, co)
                        when {
                            SbOcrShoda.podilVOcr(co, ocrText) >= 0.5 -> {
                                val por = vetsiPanelu[n]?.let { SbOcrShoda.potvrd(co, ocrText, it) } ?: SbOcrShoda.porovnej(co, ocrText)
                                potvrzene += kdo to por.text
                                opravy += por.opravy; sporna += por.neprijate
                            }
                            jinde(n, co) -> Unit
                            kam != null -> presunute.getOrPut(kam) { mutableListOf() } += kdo to co
                            else -> { potvrzene += kdo to co; nejiste = true }
                        }
                    }
                    if (opravy.isNotEmpty()) ocrOpravy[n] = opravy.joinToString(", ") { "${it.z} → ${it.na}" }
                    if (sporna.isNotEmpty()) sporne[n] = sporna.joinToString("; ") { "${it.z} / ${it.na}" }
                    when {
                        potvrzene.isEmpty() -> bezReplik += n

                        nejiste && potvrzene.size == overit.getValue(n).size -> Unit
                        else -> opravene[n] = potvrzene.joinToString("; ") { (k, c) -> "$k: „$c“" }
                    }
                }
                presunute.forEach { (m, r) -> opravene[m] = r.joinToString("; ") { (k, c) -> "$k: „$c“" } }
            }
        }

        fun replikaPanelu(n: Int): String = opravene[n]?.takeIf { it.isNotBlank() }
            ?: cteni.panely.firstOrNull { it.cislo == n }?.repliky.orEmpty()
        val bublinyVObraze = deje.filter { (n, d) ->
            val r = SbFilmPrepis.repliky(replikaPanelu(n)).joinToString(" ") { it.second }
            r.isNotBlank() && SbOcrShoda.podilVOcr(d, r) >= 0.8 && SbOcrShoda.podilVOcr(r, d) >= 0.8
        }.keys.sorted()
        bublinyVObraze.forEach { deje.remove(it) }

        val opravitPanely = (bublinyVObraze + if (radkyObrazu == null) (1..(panelyObrazu?.size ?: 0)).toList() else emptyList())
            .distinct().filter { it !in ocrOpravy && SbFilmPrepis.repliky(replikaPanelu(it)).isNotEmpty() }

        val bublinyObrazu = if (panelyObrazu == null || opravitPanely.isEmpty()) emptyList()
        else runCatching { obraz.bubliny() }.getOrElse { emptyList() }
        if (panelyObrazu != null && bublinyObrazu.isNotEmpty() && opravitPanely.isNotEmpty()) {
            val vPanelu = LinkedHashMap<Int, List<SbPanelyObrazu.Obdelnik>>()
            for (n in opravitPanely) {
                val p = panelyObrazu.getOrNull(n - 1) ?: continue
                val b = bublinyObrazu.filter { o -> (o.x0 + o.x1) / 2 in p.x0 until p.x1 && (o.y0 + o.y1) / 2 in p.y0 until p.y1 }
                    .sortedWith(compareBy({ it.y0 }, { it.x0 }))
                if (b.isNotEmpty()) vPanelu[n] = b
            }
            fun poPanelech(texty: List<String>, panely: Collection<Int>): Map<Int, String> {
                var i = 0
                return panely.associateWith { n -> vPanelu.getValue(n).joinToString("\n") { texty[i++] } }
            }
            val obl = vPanelu.values.flatten()
            val texty = if (obl.isEmpty()) null
            else runCatching { model.ocr(jmeno, obl, prubeh.krokNavic()) }.getOrNull()?.takeIf { it.size == obl.size }
            if (texty != null) {
                val ocrBublin = poPanelech(texty, vPanelu.keys)
                ocrBublin.forEach { (n, t) -> vytistene.append(t).append('\n'); ocrTexty += n to t }
                val kandidati = ocrBublin.filter { (n, t) -> SbOcrShoda.porovnejRepliky(replikaPanelu(n), t).opravy.isNotEmpty() }
                val obl2 = kandidati.keys.flatMap { vPanelu.getValue(it) }
                val vetsi = if (obl2.isEmpty()) null
                else runCatching { model.ocrVetsi(jmeno, obl2, prubeh.krokNavic()) }.getOrNull()?.takeIf { it.size == obl2.size }
                    ?.let { poPanelech(it, kandidati.keys) }
                for ((n, t) in kandidati) {
                    val t3 = vetsi?.get(n) ?: continue
                    val por = SbOcrShoda.porovnejRepliky(replikaPanelu(n), t, t3)
                    if (por.opravy.isNotEmpty()) {
                        opravene[n] = por.text
                        ocrOpravy[n] = por.opravy.joinToString(", ") { "${it.z} → ${it.na}" }
                    }
                    if (por.neprijate.isNotEmpty()) sporne[n] = listOfNotNull(
                        sporne[n], por.neprijate.joinToString("; ") { "${it.z} / ${it.na}" },
                    ).joinToString("; ")
                }
            }
        }

        val doplnit = mutableMapOf<Int, List<Pair<String, String>>>()
        if (radkyObrazu != null) for (p in cteni.panely) {
            val r = opravene[p.cislo]?.takeIf { it.isNotBlank() } ?: continue
            if (p.cislo in overit || p.cislo !in 1..radkyObrazu.flatten().size) continue
            val radkove = SbFilmPrepis.repliky(SbFilmPlan.sMluvcim(r, SbFilmPlan.VYCHOZI_MLUVCI))
            val navic = SbFilmPrepis.repliky(p.repliky).filter { (_, co) ->
                !zvukovyEfekt(co) && radkove.none { SbOcrShoda.podilVOcr(co, it.second) >= 0.5 || SbOcrShoda.podilVOcr(it.second, co) >= 0.5 } &&
                    opravene.none { (m, x) -> m != p.cislo && SbFilmPrepis.repliky(x).any { SbOcrShoda.podilVOcr(co, it.second) >= 0.75 } }
            }
            if (navic.isNotEmpty()) doplnit[p.cislo] = navic
        }
        if (doplnit.isNotEmpty()) {
            val panely = radkyObrazu!!.flatten()
            val cisla = doplnit.keys.sorted()
            val texty = runCatching { model.ocr(jmeno, cisla.map { panely[it - 1] }, prubeh.krokNavic()) }.getOrNull()
            if (texty != null && texty.size == cisla.size) cisla.zip(texty).forEach { (n, ocrText) ->
                vytistene.append(ocrText).append('\n')
                ocrTexty += n to ocrText
                val cele = SbFilmPrepis.repliky(cteni.panely.first { it.cislo == n }.repliky)
                val radkove = SbFilmPrepis.repliky(SbFilmPlan.sMluvcim(opravene.getValue(n), SbFilmPlan.VYCHOZI_MLUVCI)).toMutableList()
                val pridat = doplnit.getValue(n).filter { (_, co) -> SbOcrShoda.podilVOcr(co, ocrText) >= 0.75 }
                if (pridat.isEmpty()) return@forEach

                for (w in pridat) {
                    val i = cele.indexOf(w)
                    val pred = cele.take(i).lastOrNull { c -> radkove.any { SbOcrShoda.podilVOcr(c.second, it.second) >= 0.5 } }
                    val kam = pred?.let { c -> radkove.indexOfFirst { SbOcrShoda.podilVOcr(c.second, it.second) >= 0.5 } + 1 } ?: 0
                    radkove.add(kam, w)
                }
                opravene[n] = radkove.joinToString("; ") { (k, c) -> "$k: „$c“" }
            }
        }

        if (radkyMajiJmena) {
            val pravopis = pravopisJmen(cteni, jmenaVRadcich, ocrTexty.groupBy({ it.first }, { it.second }))
            if (pravopis.isNotEmpty()) {
                prvni = SbFilmPlan.prejmenujPostavy(prvni, pravopis)
                opravene.replaceAll { _, r -> SbFilmPlan.prejmenujPostavy(r, pravopis) }
            }
        }
        cteni = SbFilmPlan.precti(prvni)

        if (!radkyMajiJmena && radkyObrazu != null &&
            cteni.panely.none { p -> SbFilmPrepis.repliky(p.repliky).any { SbFilmPrepis.jePostava(it.first) } } &&
            cteni.hlasy.keys.count { SbFilmPrepis.jePostava(it) } < 2 &&
            opravene.values.any { r -> SbFilmPrepis.repliky(SbFilmPlan.sMluvcim(r, SbFilmPlan.VYCHOZI_MLUVCI)).count { !SbFilmPrepis.jeVypravec(it.first) } >= 2 }
        ) {
            val postavy = SbFilmPlan.prectiPostavy(model.precti(jmeno, SbFilmPlan.OTAZKA_POSTAV, prubeh.krokNavic()))
                .filterKeys { k -> cteni.hlasy.keys.none { it.equals(k, true) } }
            if (cteni.hlasy.keys.count { SbFilmPrepis.jePostava(it) } + postavy.size >= 2) {
                prvni = SbFilmPlan.doplnHlasy(prvni, postavy.mapValues { it.value.first }.filterValues { it.isNotBlank() })
                prvni = SbFilmPlan.doplnVzhled(prvni, postavy.mapValues { it.value.second }.filterValues { it.isNotBlank() })
                cteni = SbFilmPlan.precti(prvni)
            }
        }

        val jedenMluvci = jedenMluvciBezJmena(cteni, opravene)
        if (jedenMluvci) {
            val vymyslena = cteni.panely.flatMap { SbFilmPrepis.repliky(it.repliky).map { r -> r.first } }
                .filter { !SbFilmPrepis.jeVypravec(it) }.toMutableSet()

            val osoby = (cteni.hlasy.keys + cteni.vzhled.keys).filter { SbFilmPrepis.jePostava(it) }.distinctBy { it.lowercase() }
            if (osoby.size == 1) vymyslena += osoby
            prvni = SbFilmPlan.prejmenujMluvciho(prvni, vymyslena, SbFilmPlan.VYCHOZI_MLUVCI)
        }

        val stitky = if (jedenMluvci || panelyObrazu == null || radkyMajiJmena) emptyMap()
        else neutralniStitky(cteni, vytistene.toString())
        if (stitky.isNotEmpty()) {
            prvni = SbFilmPlan.prejmenujPostavy(prvni, stitky)
            opravene.replaceAll { _, r -> SbFilmPlan.prejmenujPostavy(r, stitky) }
            val cteniS = SbFilmPlan.precti(prvni)
            val postavy = stitky.values.distinct().map { s -> s to listOfNotNull(cteniS.hlasy[s], cteniS.vzhled[s]).joinToString(" — ") }
            val panely = panelyObrazu!!

            class Dotaz(val cislo: Int, val r: List<Pair<String, String>>, val ptat: List<Int>, val jm: String, val popis: String)
            val dotazy = mutableListOf<Dotaz>()
            for (p in sloucene(cteniS, opravene, false, bezReplik)) {
                val r = SbFilmPrepis.repliky(p.repliky)

                val ptat = r.indices.filter { !SbFilmPrepis.jeVypravec(r[it].first) }
                if (ptat.isEmpty() || p.cislo !in 1..panely.size) continue
                val o = panely[p.cislo - 1]
                val jm = model.nahraj(obraz.vyrezPng(o.x0, o.y0, o.x1, o.y1, SbFilmPlan.zvetseniPanelu(o.sirka, PANEL_MLUVCI_PX)), "sbfilm_mluvci${p.cislo}.png")
                dotazy += Dotaz(p.cislo, r, ptat, jm, p.popis)
            }
            val odpovedi = if (dotazy.isEmpty()) emptyList()
            else model.prectiVic(dotazy.map { d -> d.jm to SbFilmPlan.otazkaMluvcich(postavy, d.ptat.map { d.r[it].second }) }, prubeh.davka(dotazy.size))
            val vysledky = dotazy.zip(odpovedi).mapNotNull { (d, odp) -> SbFilmPlan.prectiMluvci(odp, d.ptat.size, postavy.map { it.first })?.let { d to it.toMutableList() } }

            val jmenaStitku = stitky.entries.groupBy({ it.value }, { it.key }).mapValues { (s, puvodni) -> puvodni + s }
            val spor = vysledky.mapNotNull { (d, kdo) ->
                if (d.ptat.size != 1) return@mapNotNull null
                val zPopisu = mluvciZPopisu(d.popis, jmenaStitku) ?: return@mapNotNull null
                if (zPopisu == kdo[0]) null else Triple(d, kdo, zPopisu)
            }
            if (spor.isNotEmpty()) {
                val dotazy2 = spor.map { (d, _, _) ->
                    val o = panely[d.cislo - 1]
                    model.nahraj(obraz.vyrezPng(o.x0, o.y0, o.x1, o.y1, SbFilmPlan.zvetseniPanelu(o.sirka, PANEL_MLUVCI_PX * 1.6f)), "sbfilm_mluvci${d.cislo}b.png") to
                        SbFilmPlan.otazkaMluvcich(postavy, d.ptat.map { d.r[it].second })
                }
                val odp2 = model.prectiVic(dotazy2, prubeh.davka(dotazy2.size))
                for ((s, o2) in spor.zip(odp2)) {
                    val (_, kdo, zPopisu) = s
                    val druhy = SbFilmPlan.prectiMluvci(o2, 1, postavy.map { it.first })?.firstOrNull()
                    if (druhy == zPopisu) kdo[0] = zPopisu
                }
            }
            for ((d, kdo) in vysledky) {
                opravene[d.cislo] = d.r.mapIndexed { i, (k0, co) -> (d.ptat.indexOf(i).takeIf { it >= 0 }?.let { kdo[it] } ?: k0) to co }
                    .joinToString("; ") { (k, c) -> "$k: „$c“" }
            }
        }

        val cteniH = if (jedenMluvci || stitky.isNotEmpty()) SbFilmPlan.precti(prvni) else cteni
        val slouceneH = sloucene(cteniH, opravene, jedenMluvci, bezReplik)

        val znamiH = znamePostavy(cteniH.hlasy.keys + cteniH.vzhled.keys, slouceneH.map { it.repliky })
        val mluvci = slouceneH
            .flatMap { p -> SbFilmPrepis.repliky(SbFilmPrepis.podaniDoMluvciho(p.repliky, "", p.popis, znamiH).first).map { it.first } }
            .distinctBy { it.lowercase() }
            .filter { m -> cteniH.hlasy.keys.none { it.equals(m, ignoreCase = true) } || cteniH.vzhled.keys.none { it.equals(m, ignoreCase = true) } }

        val prekladat = zvuky.isNotEmpty() || nalady.isNotEmpty() || deje.isNotEmpty() || nadpisy.isNotEmpty() || hudba.isNotEmpty()

        val vzhledPanely = if (panelyObrazu == null) emptyList() else {
            val panelyObr = panelyObrazu
            val postavyV = (cteniH.vzhled.keys + mluvci).filter { SbFilmPrepis.jePostava(it) && !SbFilmPrepis.jeVypravec(it) }
                .distinctBy { it.lowercase() }.take(SbFilmScene.MAX_POSTAV)
            postavyV.mapNotNull { jm ->
                val vzor = Regex("""(?<![\p{L}\p{N}])${Regex.escape(jm)}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
                val cislo = slouceneH.firstOrNull { vzor.containsMatchIn(it.popis) || vzor.containsMatchIn(it.repliky) }?.cislo
                    ?: slouceneH.firstOrNull()?.cislo?.takeIf { postavyV.size == 1 } ?: return@mapNotNull null
                if (cislo !in 1..panelyObr.size) null else jm to cislo
            }
        }
        val nahraneVzhledu = HashMap<Int, String>()
        for ((_, cislo) in vzhledPanely) if (cislo !in nahraneVzhledu) {
            val o = panelyObrazu!![cislo - 1]
            nahraneVzhledu[cislo] = model.nahraj(obraz.vyrezPng(o.x0, o.y0, o.x1, o.y1, SbFilmPlan.zvetseniPanelu(o.sirka, PANEL_MLUVCI_PX)), "sbfilm_vzhled$cislo.png")
        }
        val dotazHlasu = if (mluvci.isNotEmpty()) jmeno to SbFilmPlan.otazkaHlasu(mluvci) else null
        val dotazPrekladu = if (prekladat) jmeno to SbFilmPlan.otazkaPrekladu(zvuky.toSortedMap(), nalady.toSortedMap(), deje.toSortedMap(), nadpisy.toSortedMap(), hudba.toSortedMap())
            else null
        val zaver = listOfNotNull(dotazHlasu, dotazPrekladu) + vzhledPanely.map { (jm, cislo) -> nahraneVzhledu.getValue(cislo) to SbFilmPlan.otazkaVzhledu(jm) }
        val zaverOdp = if (zaver.isEmpty()) emptyList() else model.prectiVic(zaver, prubeh.davka(zaver.size))
        if (mluvci.isNotEmpty()) {
            val odp = zaverOdp.first()
            val bezHlasu = mluvci.filter { m -> cteniH.hlasy.keys.none { it.equals(m, ignoreCase = true) } }
            val bezVzhledu = mluvci.filter { m -> cteniH.vzhled.keys.none { it.equals(m, ignoreCase = true) } }
            prvni = SbFilmPlan.doplnHlasy(prvni, SbFilmPlan.prectiHlasy(odp, bezHlasu))
            prvni = SbFilmPlan.doplnVzhled(prvni, SbFilmPlan.prectiVzhled(odp, bezVzhledu))
        }
        val prvniVzhled = listOfNotNull(dotazHlasu, dotazPrekladu).size
        val vzhledZPanelu = vzhledPanely.withIndex().mapNotNull { (i, v) ->
            val odp = zaverOdp.getOrNull(prvniVzhled + i).orEmpty()
            SbFilmPlan.prectiVzhled(odp, listOf(v.first))[v.first]?.takeIf { SbVzhledPostav.casti(it).isNotEmpty() }?.let { v.first to it }
        }.toMap()
        prvni = SbFilmPlan.nahradVzhled(prvni, vzhledZPanelu)
        val naladyOpis = nalady.toMap()
        val dejeOpis = deje.toMap()
        val nadpisyOpis = nadpisy.toMap()

        if (prekladat) {
            val odp = zaverOdp[listOfNotNull(dotazHlasu).size]

            hudba.putAll(SbFilmPlan.prectiPreklad(odp, "MUSIC", hudba.keys.toSet()))
            zvuky.putAll(SbFilmPlan.prectiPreklad(odp, "SOUND", zvuky.keys.toSet()))
            nalady.putAll(SbFilmPlan.prectiPreklad(odp, "MOOD", nalady.keys.toSet()))

            val dejeEn = SbFilmPlan.prectiPreklad(odp, "ACTION", deje.keys.toSet())
                .mapValues { (n, en) -> SbFilmPlan.zachovejNapisy(dejeOpis[n].orEmpty(), en) }
            deje.clear(); deje.putAll(dejeEn)
            kamery.putAll(SbFilmPlan.prectiPreklad(odp, "CAMERA", dejeEn.keys))

            val nadpisyEn = SbFilmPlan.prectiPreklad(odp, "TITLE", nadpisy.keys.toSet())
            nadpisy.clear(); nadpisy.putAll(nadpisyEn)
        }

        val texty = cteni.panely.filter { it.texty.isNotEmpty() }.associate { it.cislo to it.texty } + textyRadku
        return Vysledek(
            prvni, opravene, nalady, zvuky, deje, kamery, poRadcich, naladyOpis, dejeOpis, nejiste, sporne, ocrOpravy,
            nadpisy, nadpisyOpis, sbor, jedenMluvci, zabery, bezReplik, texty, hudba, kody, bublinyBezJmen,
            panelyZObrazu = panelyObrazu?.size == cteni.panely.size,
        )
    }

    fun holaReplika(pole: String): String? {
        val t = pole.trim()
        if (t.isEmpty() || SbFilmPrepis.prazdnaReplika(t) || SbFilmPrepis.repliky(t).isNotEmpty()) return null

        if (Regex("""^[\p{L}][\p{L} ]{0,20}:""").containsMatchIn(t)) return null

        if (t.trim('"', '„', '“', '”', ' ').let { it.startsWith("(") && it.endsWith(")") }) return null
        val v = t.trim('"', '„', '“', '”', '«', '»').replace(Regex("""\s+"""), " ").trim()
        return v.takeIf { s -> s.count { it.isLetter() } >= 2 && !s.equals("none", true) }
    }

    private fun normRepl(t: String) = t.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    private fun normDiakritika(t: String) = t.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    data class Sestaveno(
        val cteni: SbCteni, val plan: SbPlan, val nalezy: List<SbNalez>,

        val strih: List<SbTextStrihu> = emptyList(),
    )

    const val PODANI_VYPRAVECE = "off-screen voice"

    fun znamePostavy(zCteni: Collection<String>, repliky: List<String>): List<String> =
        (zCteni + repliky.flatMap { SbFilmPrepis.repliky(it).map { r -> r.first } })
            .map { it.trim() }.filter { SbFilmPrepis.jePostava(it) }.distinctBy { it.lowercase() }

    fun sestav(v: Vysledek): Sestaveno {
        val cele = SbFilmPlan.precti(v.text)

        val cteni = cele.copy(vzhled = cele.vzhled.filterKeys { !SbFilmPrepis.jeVypravec(it) }, panely = sloucene(cele, v.repliky, v.jedenMluvci, v.bezReplik).map { p ->

            val dej = v.deje[p.cislo]?.let { if (it.endsWith(".") || it.endsWith("!") || it.endsWith("?")) it else "$it." }
            p.copy(
                popis = SbFilmPlan.doplnZvuk(
                    SbFilmPlan.doplnNaladu(SbFilmPlan.doplnNadpis(dej ?: p.popis, v.nadpisy[p.cislo]), v.nalady[p.cislo]),
                    v.zvuky[p.cislo],
                ),
                kamera = v.kamery[p.cislo] ?: p.kamera,

                typ = v.zabery[p.cislo] ?: p.typ,

                oznaceni = p.oznaceni.ifBlank { v.oznaceni[p.cislo].orEmpty() },
            )
        })

        val hudbaVytistena = v.hudba.toSortedMap().values.map { it.trim().trimEnd('.') }.filter { it.isNotBlank() }.distinct()
        val plan0 = SbFilmPlan.naplanuj(cteni).let { pl ->
            if (hudbaVytistena.isEmpty()) pl else pl.copy(hudbaStyl = hudbaVytistena.joinToString(", "))
        }

        val znami = znamePostavy(cteni.hlasy.keys + cteni.vzhled.keys, plan0.panely.map { it.repliky })
        val plan = plan0.copy(panely = plan0.panely.map { p0 ->
            val (rep, pod) = SbFilmPrepis.podaniDoMluvciho(p0.repliky, p0.podani, p0.popis, znami)
            val p = if (rep == p0.repliky && pod == p0.podani) p0 else p0.copy(repliky = rep, podani = pod)
            val r = SbFilmPrepis.repliky(p.repliky)
            when {
                r.isEmpty() || p.podani.isNotBlank() -> p
                p.cislo in v.sbor -> p.copy(podani = r.joinToString(";") { (kdo, _) ->
                    if (SbFilmPrepis.jeVypravec(kdo)) PODANI_VYPRAVECE else SbFilmPlan.PODANI_SBOR
                })
                r.any { SbFilmPrepis.jeVypravec(it.first) } ->
                    p.copy(podani = r.joinToString(";") { (kdo, _) -> if (SbFilmPrepis.jeVypravec(kdo)) PODANI_VYPRAVECE else "" })
                else -> p
            }
        })

        val nalezy = SbFilmKontrola.storyboard(cele.panely, v.repliky, cteni.radku.takeUnless { v.panelyZObrazu }, cteni.sloupcu,
            v.poRadcich, plan.panely) +
            v.nejiste.sorted().map { SbNalez(it, t("Repliku se nepodařilo přečíst jistě — zkontroluj ji proti storyboardu.")) } +
            v.sporne.toSortedMap().map { (n, slova) -> SbNalez(n, t("Nejisté slovo v replice: %s — zkontroluj proti storyboardu.").format(slova)) }

        val cislaPlanu = plan.panely.map { it.cislo }.toSet()

        val texty = linkedMapOf<Int, MutableList<String>>()
        cele.panely.forEach { p -> texty.getOrPut(p.cislo) { mutableListOf() } += p.texty }
        v.texty.forEach { (n, ts) -> texty.getOrPut(n) { mutableListOf() } += ts }
        val strih = texty.toSortedMap().filterKeys { it in cislaPlanu }
            .flatMap { (n, ts) -> ts.distinct().map { SbTextStrihu(n, it, SbTextStrihu.Druh.TEXT) } }
        return Sestaveno(cteni, plan, nalezy, strih)
    }
}
