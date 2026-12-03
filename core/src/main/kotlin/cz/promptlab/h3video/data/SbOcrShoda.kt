package cz.promptlab.h3video.data

import java.text.Normalizer

object SbOcrShoda {

    data class Oprava(val z: String, val na: String)

    data class Porovnani(val text: String, val opravy: List<Oprava>, val neprijate: List<Oprava>)

    fun kostra(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{M}"""), "").replace(Regex("""[^\p{L}\p{N}]"""), "")

    private fun lev(a: String, b: String): Int {
        val d = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = d[0]; d[0] = i
            for (j in 1..b.length) {
                val t = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = t
            }
        }
        return d[b.length]
    }

    fun vzdalenost(a: String, b: String): Int = lev(a, b)

    private fun stejne(a: String, b: String): Boolean {
        val x = kostra(a); val y = kostra(b)
        if (x.isEmpty() || y.isEmpty()) return false
        return x == y || (minOf(x.length, y.length) >= 6 && lev(x, y) <= 1)
    }

    private fun prijmout(v: String, o: String): Boolean {
        if (o.any { it.isLetter() } && o.filter { it.isLetter() }.all { it.isUpperCase() } && o.length > 1 &&
            !v.filter { it.isLetter() }.all { it.isUpperCase() }) return false
        val kv = kostra(v); val ko = kostra(o)
        if (kv.isEmpty() || ko.isEmpty()) return false
        if (v.length == o.length) {

            if (v.indices.any { v[it].isLowerCase() && o[it].isUpperCase() }) return false
        }
        if (kv == ko) return true
        val d = lev(kv, ko)
        if (d == 1 && kv.length != ko.length && minOf(kv.length, ko.length) >= 5) return true
        val prefix = kv.zip(ko).takeWhile { (a, b) -> a == b }.size
        return d <= 2 && prefix >= 3 && prefix >= minOf(kv.length, ko.length) - 2
    }

    private fun ztrataNadVerzalkou(v: String, o: String): Boolean {
        if (v.length != o.length) return false
        var ztrata = false
        for (i in v.indices) {
            if (v[i] == o[i]) continue
            val zaklad = Normalizer.normalize(v[i].toString(), Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "")
            if (v[i].isUpperCase() && zaklad == o[i].toString()) ztrata = true else return false
        }
        return ztrata
    }

    private val SAMOHLASKY = "aeiouy"

    private fun koncovka(v: String, o: String): Boolean {
        val kv = kostra(v); val ko = kostra(o)
        if (kv == ko) return true
        val prefix = kv.zip(ko).takeWhile { (a, b) -> a == b }.size
        val zbV = kv.substring(prefix); val zbO = ko.substring(prefix)
        return zbO.isEmpty() || (zbO.any { it in SAMOHLASKY } && (zbV.isEmpty() || zbV.any { it in SAMOHLASKY }))
    }

    private fun podobne(v: String, o: String): Boolean {
        val kv = kostra(v); val ko = kostra(o)
        if (ko.length < 2 || kv.isEmpty() || ko.any { it.isDigit() }) return false
        val pismena = o.filter { it.isLetter() }
        if (pismena.length > 1 && pismena.all { it.isUpperCase() } && !v.filter { it.isLetter() }.all { it.isUpperCase() }) return false
        return kv[0] == ko[0] || lev(kv, ko) <= 2
    }

    private fun jenIl(a: String, b: String) =
        a.length == b.length && a.zip(b).all { (x, y) -> x == y || setOf(x, y) == setOf('I', 'l') }

    private val SLOVO = Regex("""[\p{L}\p{N}'’]+""")

    fun oprav(text: String, ocr: String): Pair<String, List<Oprava>> = porovnej(text, ocr).let { it.text to it.opravy }

    fun porovnej(
        text: String, ocr: String, jenDiakritika: Boolean = false,

        povolit: ((String, String) -> Boolean)? = null,
    ): Porovnani {
        val v = SLOVO.findAll(text).toList()
        val o = SLOVO.findAll(ocr).map { it.value }.toList()
        if (v.isEmpty() || o.isEmpty()) return Porovnani(text, emptyList(), emptyList())

        val n = v.size; val m = o.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0)
            dp[i][j] = if (stejne(v[i].value, o[j])) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        val par = arrayOfNulls<Int>(n)
        var i = 0; var j = 0
        while (i < n && j < m) {
            if (stejne(v[i].value, o[j]) && dp[i][j] == dp[i + 1][j + 1] + 1) { par[i] = j; i++; j++ }
            else if (dp[i + 1][j] >= dp[i][j + 1]) i++ else j++
        }

        val sparovano = par.count { it != null }
        if (sparovano * 2 < n) return Porovnani(text, emptyList(), emptyList())

        val podleKostry = par.map { it != null }

        val doplneno = BooleanArray(n)
        val ocrRozsahy = SLOVO.findAll(ocr).map { it.range }.toList()
        fun mezi(j1: Int, j2: Int): String = ocr.substring(ocrRozsahy[minOf(j1, j2)].last + 1, ocrRozsahy[maxOf(j1, j2)].first)
        fun okrajSmi(kotva: Int, kandidat: Int): Boolean {
            if (kandidat !in 0 until m) return false
            if (Regex("""[„“”"«»:|]""").containsMatchIn(mezi(kotva, kandidat))) return false

            val za = ocrRozsahy[kandidat].last + 1
            return !(za < ocr.length && ocr[za] == ':')
        }
        val potvrzeno = podleKostry.count { it }
        var k0 = 0
        while (k0 < n) {
            if (par[k0] != null) { k0++; continue }
            var k1 = k0
            while (k1 + 1 < n && par[k1 + 1] == null) k1++
            val delka = k1 - k0 + 1
            val a = if (k0 > 0) par[k0 - 1] else null
            val b = if (k1 < n - 1) par[k1 + 1] else null

            val zbytekOk = potvrzeno >= minOf(2, n - delka)
            if (delka <= 2 && zbytekOk) when {
                a != null && b != null -> if (b - a - 1 == delka) for (k in k0..k1) { par[k] = a + 1 + (k - k0); doplneno[k] = true }
                a == null && b != null && k0 == 0 ->
                    if ((0 until delka).all { okrajSmi(b, b - delka + it) }) for (k in k0..k1) { par[k] = b - delka + (k - k0); doplneno[k] = true }
                a != null && b == null && k1 == n - 1 ->
                    if ((0 until delka).all { okrajSmi(a, a + 1 + it) }) for (k in k0..k1) { par[k] = a + 1 + (k - k0); doplneno[k] = true }
            }
            k0 = k1 + 1
        }
        val opravy = mutableListOf<Oprava>()
        val neprijate = mutableListOf<Oprava>()
        val sb = StringBuilder()
        var pos = 0
        v.forEachIndexed { k, m0 ->
            sb.append(text, pos, m0.range.first)
            val ocrSlovo = par[k]?.let { o[it] }
            val jine = ocrSlovo != null && ocrSlovo != m0.value && !jenIl(m0.value, ocrSlovo) &&

                !(ocrSlovo.equals(m0.value, ignoreCase = true))
            val pravidla = jine && prijmout(m0.value, ocrSlovo!!) && !ztrataNadVerzalkou(m0.value, ocrSlovo) &&
                (!doplneno[k] || koncovka(m0.value, ocrSlovo)) &&
                (!jenDiakritika || kostra(m0.value) == kostra(ocrSlovo))
            val zamitnuto = pravidla && povolit != null && !povolit(m0.value, ocrSlovo!!)
            val prijato = pravidla && !zamitnuto
            val nove = if (prijato) ocrSlovo!!.let { if (m0.value.first().isUpperCase()) it.replaceFirstChar { c -> c.uppercaseChar() } else it }
            else m0.value

            if (nove != m0.value && SbFilmPrepis.opravHacky(m0.value) != SbFilmPrepis.opravHacky(nove)) opravy += Oprava(m0.value, nove)
            else if (!prijato && !zamitnuto && jine && (podleKostry[k] || doplneno[k] && podobne(m0.value, ocrSlovo!!)) &&
                !ztrataNadVerzalkou(m0.value, ocrSlovo!!) &&
                SbFilmPrepis.opravHacky(m0.value) != SbFilmPrepis.opravHacky(ocrSlovo)) neprijate += Oprava(m0.value, ocrSlovo)
            sb.append(nove)
            pos = m0.range.last + 1
        }
        sb.append(text.substring(pos))
        return Porovnani(sb.toString(), opravy, neprijate)
    }

    fun potvrd(text: String, ocr: String, ocrVetsi: String): Porovnani {
        val druhe = porovnej(text, ocrVetsi)
        val shoda = druhe.opravy.map { it.z to it.na }.toSet()
        val jinak = (druhe.opravy + druhe.neprijate).map { it.z }.toSet()
        val prvni = porovnej(text, ocr)
        val vysl = porovnej(text, ocr, povolit = { z, na -> (z to na) in shoda })
        val sporne = prvni.opravy.filter { (it.z to it.na) !in shoda && it.z in jinak }
        return Porovnani(vysl.text, vysl.opravy, vysl.neprijate + sporne)
    }

    fun podilVOcr(text: String, ocr: String): Double {
        val v = SLOVO.findAll(text).map { kostra(it.value) }.filter { it.isNotEmpty() }.toList()
        if (v.isEmpty()) return 0.0
        val o = SLOVO.findAll(ocr).map { it.value }.toList()
        return v.count { w -> o.any { stejne(w, it) } }.toDouble() / v.size
    }

    fun opravRepliky(repliky: String, ocr: String): Pair<String, List<Oprava>> = porovnejRepliky(repliky, ocr).let { it.text to it.opravy }

    fun porovnejRepliky(repliky: String, ocr: String, ocrVetsi: String? = null): Porovnani {
        val r = SbFilmPrepis.repliky(repliky)
        if (r.isEmpty()) return Porovnani(repliky, emptyList(), emptyList())
        val vse = mutableListOf<Oprava>()
        val neprijate = mutableListOf<Oprava>()
        val nove = r.joinToString("; ") { (kdo, co) ->
            val p = if (ocrVetsi == null) porovnej(co, ocr) else potvrd(co, ocr, ocrVetsi)
            vse += p.opravy; neprijate += p.neprijate
            "$kdo: \"${p.text}\""
        }
        return Porovnani(if (vse.isEmpty()) repliky else nove, vse, neprijate)
    }
}
