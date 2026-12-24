package cz.promptlab.h3video.sbmistne

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class SbMistniObraz(val w: Int, val h: Int, val body: IntArray) {
    init {
        require(w > 0 && h > 0 && body.size == w * h) { "obraz ${w}×${h} nemá ${w * h} bodů (má ${body.size})" }
    }

    data class Rez(val x0: Int, val y0: Int, val x1: Int, val y1: Int) {
        val w: Int get() = x1 - x0
        val h: Int get() = y1 - y0
        fun obsahuje(x: Int, y: Int): Boolean = x in x0 until x1 && y in y0 until y1
    }

    fun vyrez(r: Rez): SbMistniObraz {
        require(r.x0 >= 0 && r.y0 >= 0 && r.x1 <= w && r.y1 <= h && r.w > 0 && r.h > 0) { "výřez $r je mimo obraz ${w}×${h}" }
        val o = IntArray(r.w * r.h)
        for (y in 0 until r.h) System.arraycopy(body, (r.y0 + y) * w + r.x0, o, y * r.w, r.w)
        return SbMistniObraz(r.w, r.h, o)
    }

    fun sVlozenym(r: Rez, nove: SbMistniObraz): SbMistniObraz {
        require(nove.w == r.w && nove.h == r.h) { "vkládaný obraz ${nove.w}×${nove.h} nemá rozměr políčka ${r.w}×${r.h}" }
        require(r.x0 >= 0 && r.y0 >= 0 && r.x1 <= w && r.y1 <= h) { "políčko $r je mimo obraz ${w}×${h}" }
        val o = body.copyOf()
        for (y in 0 until r.h) System.arraycopy(nove.body, y * r.w, o, (r.y0 + y) * w + r.x0, r.w)
        return SbMistniObraz(w, h, o)
    }

    fun naVelikost(nw: Int, nh: Int): SbMistniObraz {
        require(nw > 0 && nh > 0)
        if (nw == w && nh == h) return SbMistniObraz(w, h, body.copyOf())

        val vahyX = vahy(w, nw)
        val mezi = FloatArray(nw * h * 3)
        for (y in 0 until h) {
            val radek = y * w
            for (x in 0 until nw) {
                val v = vahyX[x]
                var r = 0f; var g = 0f; var b = 0f
                for (i in v.vahy.indices) {
                    val c = body[radek + v.od + i]
                    val k = v.vahy[i]
                    r += k * ((c shr 16) and 0xFF); g += k * ((c shr 8) and 0xFF); b += k * (c and 0xFF)
                }
                val p = (y * nw + x) * 3
                mezi[p] = r; mezi[p + 1] = g; mezi[p + 2] = b
            }
        }
        val vahyY = vahy(h, nh)
        val o = IntArray(nw * nh)
        for (y in 0 until nh) {
            val v = vahyY[y]
            for (x in 0 until nw) {
                var r = 0f; var g = 0f; var b = 0f
                for (i in v.vahy.indices) {
                    val p = ((v.od + i) * nw + x) * 3
                    val k = v.vahy[i]
                    r += k * mezi[p]; g += k * mezi[p + 1]; b += k * mezi[p + 2]
                }
                o[y * nw + x] = (0xFF shl 24) or (kanal(r) shl 16) or (kanal(g) shl 8) or kanal(b)
            }
        }
        return SbMistniObraz(nw, nh, o)
    }

    private class Vahy(val od: Int, val vahy: FloatArray)

    companion object {

        const val SEDA: Int = (0xFF shl 24) or (128 shl 16) or (128 shl 8) or 128

        fun rezy(w: Int, h: Int, sloupcu: Int, radku: Int): List<Rez> {
            val m = max(3, w / 250)
            return (0 until radku).flatMap { b ->
                (0 until sloupcu).map { a ->
                    Rez(a * w / sloupcu + m, b * h / radku + m, (a + 1) * w / sloupcu - m, (b + 1) * h / radku - m)
                }
            }
        }

        fun polickoNa(x: Int, y: Int, w: Int, h: Int, sloupcu: Int, radku: Int): Int? {
            if (x !in 0 until w || y !in 0 until h) return null
            return (y * radku / h).coerceAtMost(radku - 1) * sloupcu + (x * sloupcu / w).coerceAtMost(sloupcu - 1) + 1
        }

        private fun kanal(x: Float): Int = x.roundToInt().coerceIn(0, 255)

        private fun lanczos(x: Double): Double {
            if (x == 0.0) return 1.0
            if (abs(x) >= 3.0) return 0.0
            val px = PI * x
            return 3.0 * sin(px) * sin(px / 3.0) / (px * px)
        }

        private fun vahy(zdroj: Int, cil: Int): Array<Vahy> {
            val meritko = zdroj.toDouble() / cil
            val roztazeni = max(meritko, 1.0)
            val dosah = 3.0 * roztazeni
            return Array(cil) { i ->
                val stred = (i + 0.5) * meritko
                val od = max(0, floor(stred - dosah).toInt())
                val po = min(zdroj, ceil(stred + dosah).toInt())
                val v = DoubleArray(max(1, po - od)) { k -> lanczos((od + k + 0.5 - stred) / roztazeni) }
                val soucet = v.sum()
                if (soucet == 0.0) Vahy(min(zdroj - 1, max(0, stred.toInt())), floatArrayOf(1f))
                else Vahy(od, FloatArray(v.size) { (v[it] / soucet).toFloat() })
            }
        }
    }
}
