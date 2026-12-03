package cz.promptlab.h3video.data

object SbScenarPokryti {

    private val FORMA: Set<String> = (
        SbScenar.STITKY.flatMap { it.first.split(Regex("""[\s-]+""")) } + listOf(
            "okno", "okna", "panel", "záběr", "zaber", "scéna", "scena", "shot", "scene", "window", "postavy",
            "rekvizity", "kontinuita", "důležitá", "formát", "format", "prostředí", "styl", "style", "tón", "tone",
            "cíl", "goal", "délka", "length", "duration", "obsazení", "místo", "děje", "setting", "cast", "props",
            "characters", "character", "continuity", "the", "and", "with", "pro", "při", "jako", "nebo", "než", "ale",
            "aby", "které", "který", "která", "jsou", "jeho", "její", "jejich", "sekund", "přibližně", "about",
            "seconds", "doplnit", "střihu", "videu", "videa", "obrazovce", "none", "žádný", "žádná", "žádné", "nic",
            "bez", "dialogu", "zvuku",
        )
        ).map { it.lowercase() }.filter { it.length >= 3 }.toSet()

    private fun slova(t: String): List<String> =
        Regex("""\p{L}{3,}""").findAll(t.lowercase()).map { it.value }.filter { it !in FORMA }.toList()

    private fun norm(t: String) = t.lowercase().replace(Regex("""[„“”"«».,!?…:;–—-]"""), " ").replace(Regex("""\s+"""), " ").trim()

    private fun pytelFilmu(c: SbScenarCteni): Set<String> =
        (listOf(c.nazev, c.kontinuita) + c.postavy.flatMap { (k, v) -> listOf(k, v) }).flatMap { slova(it) }.toSet()

    private fun pytelOkna(o: SbOkno): Set<String> {
        val casti = mutableListOf(o.obraz, o.akce, o.emoce, o.kamera, o.zvuk, o.vyzva, o.typ)
        casti += o.texty
        casti += o.poznamky
        o.repliky.forEach { r -> casti += r.kdo; casti += r.podani; casti += r.text }
        return casti.flatMap { slova(it) }.toSet()
    }

    fun nepokryte(vstup: String, c: SbScenarCteni): List<String> {
        val radky = SbScenar.uprav(vstup).lines()

        var blok = 0
        val bloky = radky.map { r ->
            if (SbScenar.ZNACKA.find(r)?.let { m -> r.substring(0, m.range.first).isBlank() } == true) ++blok else blok
        }
        val poOknech = blok == c.okna.size && blok > 0
        val filmu = pytelFilmu(c)
        val vse = filmu + c.okna.flatMap { pytelOkna(it) }
        val out = mutableListOf<String>()
        val prvniNeprazdny = radky.indexOfFirst { it.isNotBlank() }
        radky.forEachIndexed { i, r0 ->
            var r = r0.trim()
            if (r.isEmpty()) return@forEachIndexed

            if (SbScenar.PRAZDNE_POLE.containsMatchIn(r) || (r.contains(':') && SbScenar.jeNic(r.substringAfter(':')))) return@forEachIndexed

            (SbScenar.ZNACKA.find(r) ?: SbScenar.ZNACKA_CISLO.find(r))?.takeIf { it.range.first == 0 }?.let { m ->
                val zbytek = r.substring(m.range.last + 1)
                val za = zbytek.substringAfter(']', zbytek)
                r = if (SbScenar.jeNadpis(za)) "" else za
            }
            if (r.isBlank()) return@forEachIndexed
            if (r.none { it.isLowerCase() }) return@forEachIndexed

            if (Regex("""(?iu)^(postavy a rekvizity|postavy|rekvizity|rekvizita|characters|cast|props|obsazení|hrají|účinkují|prostor|prostředí|lokace|místo děje|setting|location|kdo v příběhu je|kdo v příběhu hraje|kdo hraje|hrdinové|hrdinky|osoby|herci|výbava|věci|veci|předměty|predmety|co používají|co potřebujeme|objekty|návaznost|navaznost|stálost kresby|kontinuita|continuity)\s*:?$""").matches(r)) return@forEachIndexed
            if (i == prvniNeprazdny && !r.contains(':')) return@forEachIndexed
            if (Regex("""(?iu)^(formát|format|délka|length|duration)\s*:""").containsMatchIn(r)) return@forEachIndexed

            if (Regex("""(?iu)^(poměr|pomer|formát|format|stránka|technický list|ratio|aspect)""").containsMatchIn(r) &&
                SbScenar.pomerVHlavicce(r) != null) return@forEachIndexed
            val okno = if (poOknech && bloky[i] > 0) c.okna[bloky[i] - 1] else null
            val pytel = if (okno != null) filmu + pytelOkna(okno) else vse
            SbScenarModel.vetyMimoUvozovky(r).forEach { v ->

                if (v.none { it.isLowerCase() }) return@forEach
                if (Regex("""(?iu)^(mrs|mr|ms|dr|ing|mudr|mgr|bc|judr|phdr|prof|doc|st|sv)\.?$""").matches(v.trim())) return@forEach

                if (SbScenar.cas(v) != null &&
                    v.replace(Regex("""[\d:.,–—\-()]+"""), " ").trim().split(Regex("""\s+""")).filter { it != "s" }.size <= 4
                ) return@forEach
                val s = slova(v)
                if (s.isNotEmpty() && s.count { it !in pytel } * 2 > s.size) { out += v.trim(); return@forEach }

                if (okno != null) {
                    val vyslovene = (okno.repliky.map { it.text } + okno.texty + okno.vyzva).map { norm(it) }
                    Regex("""(?<![\p{L}\d])\p{Lu}[\p{L}\d]{1,20}[^„“"«\n:]{0,40}[:–—-]\s*[„“"«]([^„“"«»”\n]{2,300})[“”"»]""").findAll(v)
                        .filterNot { Regex("""(?iu)^(na|v|ve|u|do|z|ze|od|po|při|za|před|pod|nad|detail|nápis|cedule)\b""").containsMatchIn(it.value) }.forEach { m ->
                        val q = norm(m.groupValues[1])
                        if (vyslovene.none { it == q || (q.length > 3 && it.contains(q)) }) out += v.trim()
                    }
                }
            }
        }
        return out.distinct()
    }
}
