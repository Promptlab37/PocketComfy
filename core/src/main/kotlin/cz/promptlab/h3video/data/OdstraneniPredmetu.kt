package cz.promptlab.h3video.data

import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Obdelnik(val x0: Int, val y0: Int, val x1: Int, val y1: Int) {
    val sirka: Int get() = x1 - x0
    val vyska: Int get() = y1 - y0

    fun rozsir(o: Int, w: Int, h: Int) =
        Obdelnik(max(0, x0 - o), max(0, y0 - o), min(w, x1 + o), min(h, y1 + o))

    fun prekryva(b: Obdelnik) = x0 < b.x1 && b.x0 < x1 && y0 < b.y1 && b.y0 < y1

    fun spoj(b: Obdelnik) = Obdelnik(min(x0, b.x0), min(y0, b.y0), max(x1, b.x1), max(y1, b.y1))
}

object OdstraneniPredmetu {

    const val CERVENA: Int = 0xFFED1B24.toInt()
    const val BILA: Int = 0xFFFFFFFF.toInt()
    const val CERNA: Int = 0xFF000000.toInt()

    const val MRIZKA = 256

    fun tloustka(w: Int, h: Int): Int = max(3, (max(w, h) * 0.008).roundToInt())

    fun obdelniky(maska: BooleanArray, w: Int, h: Int): List<Obdelnik> {
        require(maska.size == w * h) { "maska ${maska.size} ≠ $w×$h" }
        if (w <= 0 || h <= 0) return emptyList()
        val bunka = max(1, (max(w, h) + MRIZKA - 1) / MRIZKA)
        val gw = (w + bunka - 1) / bunka
        val gh = (h + bunka - 1) / bunka
        val zapnuto = BooleanArray(gw * gh)
        for (y in 0 until h) {
            val gy = y / bunka
            val radek = y * w
            for (x in 0 until w) if (maska[radek + x]) zapnuto[gy * gw + x / bunka] = true
        }
        val navstiveno = BooleanArray(gw * gh)
        val vysledek = mutableListOf<Obdelnik>()
        val fronta = IntArray(gw * gh)
        for (start in zapnuto.indices) {
            if (!zapnuto[start] || navstiveno[start]) continue
            var hlava = 0
            var konec = 0
            fronta[konec++] = start
            navstiveno[start] = true
            var minX = gw; var minY = gh; var maxX = -1; var maxY = -1
            while (hlava < konec) {
                val c = fronta[hlava++]
                val cx = c % gw
                val cy = c / gw
                minX = min(minX, cx); maxX = max(maxX, cx)
                minY = min(minY, cy); maxY = max(maxY, cy)

                for (dy in -2..2) for (dx in -2..2) {
                    val nx = cx + dx
                    val ny = cy + dy
                    if (nx < 0 || ny < 0 || nx >= gw || ny >= gh) continue
                    val n = ny * gw + nx
                    if (zapnuto[n] && !navstiveno[n]) {
                        navstiveno[n] = true
                        fronta[konec++] = n
                    }
                }
            }
            vysledek += Obdelnik(minX * bunka, minY * bunka, min(w, (maxX + 1) * bunka), min(h, (maxY + 1) * bunka))
        }
        val t = tloustka(w, h)
        return spojPrekryvajici(vysledek.map { it.rozsir(t, w, h) }, t, w, h)
    }

    private fun spojPrekryvajici(vstup: List<Obdelnik>, t: Int, w: Int, h: Int): List<Obdelnik> {
        val seznam = vstup.toMutableList()
        var zmena = true
        while (zmena) {
            zmena = false
            loop@ for (i in seznam.indices) for (j in i + 1 until seznam.size) {
                if (seznam[i].rozsir(t, w, h).prekryva(seznam[j].rozsir(t, w, h))) {
                    seznam[i] = seznam[i].spoj(seznam[j])
                    seznam.removeAt(j)
                    zmena = true
                    break@loop
                }
            }
        }
        return seznam.sortedWith(compareBy({ it.y0 }, { it.x0 }))
    }

    fun vyznac(pixely: IntArray, w: Int, h: Int, ramecky: List<Obdelnik>): IntArray {
        require(pixely.size == w * h)
        val out = pixely.copyOf()
        val t = tloustka(w, h)
        ramecky.forEach { r ->
            for (y in r.y0 until r.y1) {
                val radek = y * w
                val okrajY = y < r.y0 + t || y >= r.y1 - t
                for (x in r.x0 until r.x1) {
                    if (okrajY || x < r.x0 + t || x >= r.x1 - t) out[radek + x] = CERVENA
                }
            }
        }
        return out
    }

    fun maska(w: Int, h: Int, ramecky: List<Obdelnik>): IntArray {
        val out = IntArray(w * h) { CERNA }
        val t = tloustka(w, h)
        ramecky.forEach { puvodni ->
            val r = puvodni.rozsir(t, w, h)
            for (y in r.y0 until r.y1) {
                val radek = y * w
                for (x in r.x0 until r.x1) out[radek + x] = BILA
            }
        }
        return out
    }

    fun zacmarano(argb: Int): Boolean = (argb shr 16 and 0xFF) > 127
}
