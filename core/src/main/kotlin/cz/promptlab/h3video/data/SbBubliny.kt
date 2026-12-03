package cz.promptlab.h3video.data

import org.json.JSONArray
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

object SbBubliny {

    data class Slovo(val text: String, val x: Int, val y: Int, val w: Int, val h: Int, val conf: Double)

    data class Seminko(val x0: Double, val y0: Double, val x1: Double, val y1: Double)

    const val MIN_JISTOTA = 30.0

    const val MIN_DELKA_SLOVA = 3

    fun slovaZOcr(json: String): Triple<List<Slovo>, Int, Int>? = runCatching {
        val strany = JSONArray(json)
        if (strany.length() == 0) return@runCatching null
        val s0 = strany.getJSONObject(0)
        val w = s0.optInt("sirka"); val h = s0.optInt("vyska")
        val out = mutableListOf<Slovo>()
        val obl = s0.getJSONArray("oblasti")
        for (i in 0 until obl.length()) {
            val sl = obl.getJSONObject(i).optJSONArray("slova") ?: continue
            for (j in 0 until sl.length()) {
                val o = sl.getJSONObject(j)
                val b = o.optJSONArray("box") ?: continue
                out += Slovo(o.optString("text"), b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3), o.optDouble("conf", 0.0))
            }
        }
        if (w <= 0 || h <= 0) null else Triple(out.toList(), w, h)
    }.getOrNull()

    fun klic(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{Mn}+"""), "")
            .lowercase().replace(Regex("""[^\p{L}\p{N}]+"""), "")

    fun slovaReplik(repliky: List<String>): Set<String> =
        repliky.flatMap { it.split(Regex("""[\s/]+""")) }.map(::klic).filter { it.length >= MIN_DELKA_SLOVA }.toSet()

    fun seminka(slova: List<Slovo>, w: Int, h: Int, repliky: List<String>): List<Seminko> {
        val hledana = slovaReplik(repliky)
        if (hledana.isEmpty() || w <= 0 || h <= 0) return emptyList()
        return slova.filter { it.conf >= MIN_JISTOTA && it.w > 0 && it.h > 0 }
            .filter { s -> klic(s.text).let { k -> k.length >= MIN_DELKA_SLOVA && k in hledana } }
            .map { Seminko(it.x.toDouble() / w, it.y.toDouble() / h, (it.x + it.w).toDouble() / w, (it.y + it.h).toDouble() / h) }
    }

    data class Oblast(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    fun kandidati(px: IntArray, w: Int, h: Int, nejvic: Int = 16): List<Oblast> {
        if (w < 32 || h < 32) return emptyList()
        val stitek = IntArray(w * h)
        val fronta = IntArray(w * h)
        val out = mutableListOf<Pair<Int, Oblast>>()
        val minPlocha = w.toLong() * h * 2 / 1000
        val maxPlocha = w.toLong() * h * 15 / 100
        var id = 0
        for (start in 0 until w * h) {
            if (stitek[start] != 0 || !svetly(px[start])) continue
            id++
            var hlava = 0; var konec = 0
            stitek[start] = id; fronta[konec++] = start
            var bx0 = w; var by0 = h; var bx1 = -1; var by1 = -1
            while (hlava < konec) {
                val i = fronta[hlava++]
                val x = i % w; val y = i / w
                bx0 = min(bx0, x); by0 = min(by0, y); bx1 = max(bx1, x); by1 = max(by1, y)
                if (x > 0 && stitek[i - 1] == 0 && svetly(px[i - 1])) { stitek[i - 1] = id; fronta[konec++] = i - 1 }
                if (x < w - 1 && stitek[i + 1] == 0 && svetly(px[i + 1])) { stitek[i + 1] = id; fronta[konec++] = i + 1 }
                if (y > 0 && stitek[i - w] == 0 && svetly(px[i - w])) { stitek[i - w] = id; fronta[konec++] = i - w }
                if (y < h - 1 && stitek[i + w] == 0 && svetly(px[i + w])) { stitek[i + w] = id; fronta[konec++] = i + w }
            }
            val pocet = konec.toLong()
            if (pocet < minPlocha || pocet > maxPlocha) continue

            if (bx0 == 0 || by0 == 0 || bx1 == w - 1 || by1 == h - 1) continue
            val bw = bx1 - bx0 + 1; val bh = by1 - by0 + 1
            if (bw < 24 || bh < 16) continue

            if (pocet * 100 < bw.toLong() * bh * 40) continue

            var tmave = 0L
            for (y in by0..by1) for (x in bx0..bx1) { val i = y * w + x; if (stitek[i] != id && tmavy(px[i])) tmave++ }
            val podil = tmave * 1000 / (bw.toLong() * bh)
            if (podil < 15 || podil > 450) continue
            val o = 4
            out += pocet.toInt() to Oblast(max(0, bx0 - o), max(0, by0 - o), min(w, bx1 + 1 + o), min(h, by1 + 1 + o))
        }
        return out.sortedByDescending { it.first }.take(nejvic).map { it.second }
    }

    private fun r(c: Int) = (c shr 16) and 255
    private fun g(c: Int) = (c shr 8) and 255
    private fun b(c: Int) = c and 255
    private fun jas(c: Int) = (r(c) * 299 + g(c) * 587 + b(c) * 114) / 1000

    private fun svetly(c: Int): Boolean {
        val mx = max(r(c), max(g(c), b(c))); val mn = min(r(c), min(g(c), b(c)))
        return mn >= 200 && mx - mn <= 40
    }

    private fun tmavy(c: Int) = jas(c) < 140

    @Volatile var duvod: String = ""
        private set

    fun maska(px: IntArray, w: Int, h: Int, seminka: List<Seminko>): BooleanArray? {
        if (seminka.isEmpty() || w < 8 || h < 8) return null
        val maska = BooleanArray(w * h)
        val pouzite = BooleanArray(w * h)
        var neco = false

        for (s in seminka) {
            val x0 = (s.x0 * w).toInt().coerceIn(0, w - 1); val y0 = (s.y0 * h).toInt().coerceIn(0, h - 1)
            val x1 = (s.x1 * w).toInt().coerceIn(x0 + 1, w); val y1 = (s.y1 * h).toInt().coerceIn(y0 + 1, h)
            if (pouzite[y0 * w + x0] && pouzite[(y1 - 1) * w + (x1 - 1)]) continue
            val oblast = bublina(px, w, h, x0, y0, x1, y1) ?: continue
            for (i in oblast.indices) if (oblast[i]) { maska[i] = true; pouzite[i] = true }
            neco = true
        }
        if (!neco) return null
        pridejOcasek(px, w, h, maska)

        val obrys = pridejObrys(px, w, h, maska, max(3, max(w, h) / 80))
        return rozsir(obrys, w, h, max(2, max(w, h) / 400))
    }

    private fun bublina(px: IntArray, w: Int, h: Int, x0: Int, y0: Int, x1: Int, y1: Int): BooleanArray? {

        val strop = (w.toLong() * h * 15 / 100).toInt()
        val plocha = BooleanArray(w * h)
        val fronta = IntArray(w * h)
        var hlava = 0; var konec = 0
        val okraj = 3
        for (y in max(0, y0 - okraj) until min(h, y1 + okraj)) for (x in max(0, x0 - okraj) until min(w, x1 + okraj)) {
            val i = y * w + x
            if (!plocha[i] && svetly(px[i])) { plocha[i] = true; fronta[konec++] = i }
        }
        if (konec == 0) { duvod = "u slova nic světlého"; return null }
        while (hlava < konec) {
            val i = fronta[hlava++]
            val x = i % w; val y = i / w
            if (konec > strop) { duvod = "plocha přetekla"; return null }
            if (x > 0) { val j = i - 1; if (!plocha[j] && svetly(px[j])) { plocha[j] = true; fronta[konec++] = j } }
            if (x < w - 1) { val j = i + 1; if (!plocha[j] && svetly(px[j])) { plocha[j] = true; fronta[konec++] = j } }
            if (y > 0) { val j = i - w; if (!plocha[j] && svetly(px[j])) { plocha[j] = true; fronta[konec++] = j } }
            if (y < h - 1) { val j = i + w; if (!plocha[j] && svetly(px[j])) { plocha[j] = true; fronta[konec++] = j } }
        }
        val vyplnena = vyplnDiry(plocha, w, h, fronta, konec)
        var bx0 = w; var by0 = h; var bx1 = -1; var by1 = -1; var pocet = 0
        for (i in vyplnena.indices) if (vyplnena[i]) {
            val x = i % w; val y = i / w
            pocet++; bx0 = min(bx0, x); by0 = min(by0, y); bx1 = max(bx1, x); by1 = max(by1, y)
        }
        val slovoPlocha = (x1 - x0) * (y1 - y0)

        if (pocet < slovoPlocha * 3) { duvod = "plocha jen u písmen"; return null }

        if (bx1 - bx0 > w * 80 / 100 || by1 - by0 > h * 45 / 100) { duvod = "plocha moc velká"; return null }

        var hranice = 0; var tmave = 0
        for (y in by0..by1) for (x in bx0..bx1) {
            val i = y * w + x
            if (!vyplnena[i]) continue
            fun venku(xx: Int, yy: Int): Int {
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) return 0
                val j = yy * w + xx
                if (vyplnena[j]) return -1
                return if (tmavy(px[j])) 2 else 1
            }
            val sousede = intArrayOf(venku(x - 1, y), venku(x + 1, y), venku(x, y - 1), venku(x, y + 1))
            if (sousede.any { it >= 0 }) {
                hranice++
                if (sousede.any { it == 2 }) tmave++
            }
        }
        if (hranice == 0 || tmave * 100 < hranice * 50) { duvod = "plocha není uzavřená obrysem"; return null }
        duvod = ""
        return vyplnena
    }

    private fun vyplnDiry(plocha: BooleanArray, w: Int, h: Int, fronta: IntArray, pocet: Int): BooleanArray {
        var bx0 = w; var by0 = h; var bx1 = -1; var by1 = -1
        for (k in 0 until pocet) { val i = fronta[k]; val x = i % w; val y = i / w
            bx0 = min(bx0, x); by0 = min(by0, y); bx1 = max(bx1, x); by1 = max(by1, y) }
        val bw = bx1 - bx0 + 1; val bh = by1 - by0 + 1
        val venku = BooleanArray(bw * bh)
        val f = IntArray(bw * bh)
        var hl = 0; var kn = 0
        fun pridej(x: Int, y: Int) {
            val l = y * bw + x
            if (!venku[l] && !plocha[(y + by0) * w + (x + bx0)]) { venku[l] = true; f[kn++] = l }
        }
        for (x in 0 until bw) { pridej(x, 0); pridej(x, bh - 1) }
        for (y in 0 until bh) { pridej(0, y); pridej(bw - 1, y) }
        while (hl < kn) {
            val l = f[hl++]; val x = l % bw; val y = l / bw
            if (x > 0) pridej(x - 1, y); if (x < bw - 1) pridej(x + 1, y)
            if (y > 0) pridej(x, y - 1); if (y < bh - 1) pridej(x, y + 1)
        }
        val out = plocha.copyOf()
        for (y in 0 until bh) for (x in 0 until bw) if (!venku[y * bw + x]) out[(y + by0) * w + (x + bx0)] = true
        return out
    }

    private fun pridejOcasek(px: IntArray, w: Int, h: Int, maska: BooleanArray) {
        var bx0 = w; var by0 = h; var bx1 = -1; var by1 = -1; var plocha = 0
        for (i in maska.indices) if (maska[i]) { val x = i % w; val y = i / w; plocha++
            bx0 = min(bx0, x); by0 = min(by0, y); bx1 = max(bx1, x); by1 = max(by1, y) }
        if (plocha == 0) return
        val dx = bx1 - bx0; val dy = by1 - by0
        val ox0 = max(0, bx0 - dx); val oy0 = max(0, by0 - dy); val ox1 = min(w - 1, bx1 + dx); val oy1 = min(h - 1, by1 + dy)
        val navstiveno = BooleanArray(w * h)
        val fronta = IntArray((ox1 - ox0 + 1) * (oy1 - oy0 + 1))
        for (y in oy0..oy1) for (x in ox0..ox1) {
            val s = y * w + x
            if (navstiveno[s] || maska[s] || !bileCiste(px[s])) continue
            var hl = 0; var kn = 0
            navstiveno[s] = true; fronta[kn++] = s
            var cx0 = x; var cy0 = y; var cx1 = x; var cy1 = y; var pres = false
            while (hl < kn) {
                val i = fronta[hl++]; val xx = i % w; val yy = i / w
                cx0 = min(cx0, xx); cy0 = min(cy0, yy); cx1 = max(cx1, xx); cy1 = max(cy1, yy)
                for (j in intArrayOf(if (xx > ox0) i - 1 else -1, if (xx < ox1) i + 1 else -1, if (yy > oy0) i - w else -1, if (yy < oy1) i + w else -1)) {
                    if (j < 0) { pres = true; continue }
                    if (navstiveno[j] || maska[j] || !bileCiste(px[j])) continue
                    if (kn >= fronta.size) { pres = true; continue }
                    navstiveno[j] = true; fronta[kn++] = j
                }
            }
            if (pres || kn * 100 > plocha * 15 || kn < 12) continue
            val sirka = cx1 - cx0 + 1; val vyska = cy1 - cy0 + 1

            if (kn * 100 < sirka * vyska * 55 || max(sirka, vyska) > 3 * min(sirka, vyska)) continue

            var hr = 0; var tm = 0
            for (k in 0 until kn) {
                val i = fronta[k]; val xx = i % w; val yy = i / w
                var hranicni = false; var tmavySoused = false
                for ((ax, ay) in arrayOf(xx - 1 to yy, xx + 1 to yy, xx to yy - 1, xx to yy + 1)) {
                    if (ax < 0 || ay < 0 || ax >= w || ay >= h) continue
                    val j = ay * w + ax
                    if (navstiveno[j] && bileCiste(px[j])) continue
                    hranicni = true
                    if (tmavy(px[j])) tmavySoused = true
                }
                if (hranicni) { hr++; if (tmavySoused) tm++ }
            }
            if (hr == 0 || tm * 100 < hr * 50) continue
            for (k in 0 until kn) maska[fronta[k]] = true
        }
    }

    private fun pridejObrys(px: IntArray, w: Int, h: Int, maska: BooleanArray, kroky: Int): BooleanArray {
        var m = maska

        var prvni = 0
        repeat(kroky) {
            val n = m.copyOf()
            var pridano = 0
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (m[i] || jas(px[i]) >= 70) continue
                if ((x > 0 && m[i - 1]) || (x < w - 1 && m[i + 1]) || (y > 0 && m[i - w]) || (y < h - 1 && m[i + w])) { n[i] = true; pridano++ }
            }
            if (pridano == 0) return m
            if (prvni == 0) prvni = pridano
            else if (pridano * 4 < prvni) return m
            m = n
        }
        return m
    }

    private fun bileCiste(c: Int): Boolean = svetly(c) && min(r(c), min(g(c), b(c))) >= 225

    private fun rozsir(maska: BooleanArray, w: Int, h: Int, polomer: Int): BooleanArray {
        var m = maska
        repeat(polomer) {
            val n = m.copyOf()
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                if (m[i]) continue
                if ((x > 0 && m[i - 1]) || (x < w - 1 && m[i + 1]) || (y > 0 && m[i - w]) || (y < h - 1 && m[i + w])) n[i] = true
            }
            m = n
        }
        return m
    }

    fun zacisti(px: IntArray, w: Int, h: Int, maska: BooleanArray): Int {
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1; var n = 0
        for (i in maska.indices) if (maska[i]) { val x = i % w; val y = i / w; n++
            x0 = min(x0, x); y0 = min(y0, y); x1 = max(x1, x); y1 = max(y1, y) }
        if (n == 0) return 0

        x0 = max(0, x0 - 2); y0 = max(0, y0 - 2); x1 = min(w - 1, x1 + 2); y1 = min(h - 1, y1 + 2)
        val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
        val kan = Array(3) { FloatArray(bw * bh) }
        val m = BooleanArray(bw * bh)
        var sr = 0.0; var sg = 0.0; var sb = 0.0; var ns = 0
        for (y in 0 until bh) for (x in 0 until bw) {
            val gi = (y + y0) * w + (x + x0); val l = y * bw + x
            m[l] = maska[gi]
            val c = px[gi]
            kan[0][l] = r(c).toFloat(); kan[1][l] = g(c).toFloat(); kan[2][l] = b(c).toFloat()
            if (!m[l]) { sr += r(c); sg += g(c); sb += b(c); ns++ }
        }
        if (ns == 0) return 0

        for (l in m.indices) if (m[l]) { kan[0][l] = (sr / ns).toFloat(); kan[1][l] = (sg / ns).toFloat(); kan[2][l] = (sb / ns).toFloat() }
        var krok = Integer.highestOneBit(max(1, max(bw, bh) / 4))
        while (krok >= 1) {
            val opakovani = if (krok == 1) 3 * max(bw, bh) / 2 + 20 else 40
            repeat(opakovani) {
                for (y in 0 until bh) for (x in 0 until bw) {
                    val l = y * bw + x
                    if (!m[l]) continue
                    for (k in 0..2) {
                        val c = kan[k]
                        var s = 0f; var p = 0
                        if (x >= krok) { s += c[l - krok]; p++ }
                        if (x + krok < bw) { s += c[l + krok]; p++ }
                        if (y >= krok) { s += c[l - krok * bw]; p++ }
                        if (y + krok < bh) { s += c[l + krok * bw]; p++ }
                        if (p > 0) c[l] = s / p
                    }
                }
            }
            krok /= 2
        }
        for (y in 0 until bh) for (x in 0 until bw) {
            val l = y * bw + x
            if (!m[l]) continue
            val gi = (y + y0) * w + (x + x0)
            val a = px[gi] and (0xFF shl 24)
            px[gi] = a or (kan[0][l].toInt().coerceIn(0, 255) shl 16) or (kan[1][l].toInt().coerceIn(0, 255) shl 8) or kan[2][l].toInt().coerceIn(0, 255)
        }
        return n
    }

    fun podilV(maska: BooleanArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int): Double {
        var p = 0; var c = 0
        for (y in y0 until y1) for (x in x0 until x1) { c++; if (maska[y * w + x]) p++ }
        return if (c == 0) 0.0 else p.toDouble() / c
    }

}
