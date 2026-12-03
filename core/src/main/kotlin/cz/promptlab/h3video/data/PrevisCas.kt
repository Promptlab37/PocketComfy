package cz.promptlab.h3video.data

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class PrevisCas(private val s: PrevisScene) {

    data class StavPostavy(
        val x: Float, val y: Float,

        val smer: Float,

        val usla: Float,
        val jde: Boolean,
        val vyska: Float,
    )

    data class StavKamery(val x: Float, val y: Float, val z: Float, val tx: Float, val ty: Float, val tz: Float)

    private val konec: Float get() = (s.snimku - 1) / PrevisScene.FPS.toFloat()

    fun dojde(i: Int): Float {
        val p = s.postavy.getOrNull(i) ?: return 0f
        if (!p.hybeSe) return 0f
        return hypot(p.cilX - p.startX, p.cilY - p.startY) / p.akce.rychlost
    }

    fun postava(i: Int, t: Float): StavPostavy {
        val p = s.postavy[i]
        val vyska = p.vyska.metry
        if (p.hybeSe) {
            val d = hypot(p.cilX - p.startX, p.cilY - p.startY)
            val usla = min(d, p.akce.rychlost * max(0f, t))
            val k = usla / d
            val x = p.startX + (p.cilX - p.startX) * k
            val y = p.startY + (p.cilY - p.startY) * k
            val jde = usla < d - 1e-3f
            val smer = if (jde) uhel(p.cilX - p.startX, p.cilY - p.startY) else pohled(i, x, y, t, uhel(p.cilX - p.startX, p.cilY - p.startY))
            return StavPostavy(x, y, smer, usla, jde, vyska)
        }
        return StavPostavy(p.startX, p.startY, pohled(i, p.startX, p.startY, t, -90f), 0f, false, vyska)
    }

    private fun pohled(i: Int, x: Float, y: Float, t: Float, nahradni: Float): Float {
        val p = s.postavy[i]
        val cil = p.divaSe
        if (cil in s.postavy.indices && cil != i) {
            val o = polohaBezPohledu(cil, t)
            if (hypot(o.first - x, o.second - y) > 0.05f) return uhel(o.first - x, o.second - y)
        }
        if (cil == -1) {
            val k = kameraPoloha(t)
            if (hypot(k.first - x, k.second - y) > 0.05f) return uhel(k.first - x, k.second - y)
        }
        return nahradni
    }

    private fun polohaBezPohledu(i: Int, t: Float): Pair<Float, Float> {
        val p = s.postavy[i]
        if (!p.hybeSe) return p.startX to p.startY
        val d = hypot(p.cilX - p.startX, p.cilY - p.startY)
        val k = min(d, p.akce.rychlost * max(0f, t)) / d
        return (p.startX + (p.cilX - p.startX) * k) to (p.startY + (p.cilY - p.startY) * k)
    }

    fun cil(t: Float): Triple<Float, Float, Float> {
        val k = s.kamera
        val vyskaCile = k.zaber.vyskaCile
        if (s.postavy.isEmpty()) return Triple(k.x, k.y + 3f, 1.2f)
        val indexy = if (k.na in s.postavy.indices) listOf(k.na) else s.postavy.indices.toList()

        val body = indexy.map { i ->
            val p = s.postavy[i]
            if (k.pohyb == PrevisPohyb.STATICKA && p.hybeSe) ((p.startX + p.cilX) / 2) to ((p.startY + p.cilY) / 2)
            else polohaBezPohledu(i, t)
        }
        val z = indexy.map { s.postavy[it].vyska.metry * vyskaCile }.average().toFloat()
        return Triple(body.map { it.first }.average().toFloat(), body.map { it.second }.average().toFloat(), z)
    }

    fun vyskaKamery(): Float {
        val strop = if (s.sada.interier) s.sada.vyskaStropu - 0.25f else 6f
        val oci = s.postavy.getOrNull(s.kamera.na)?.vyska?.metry ?: s.postavy.firstOrNull()?.vyska?.metry ?: 1.75f
        return when (s.kamera.vyska) {
            PrevisVyskaKamery.ZABI -> 0.45f
            PrevisVyskaKamery.OCNI -> if (s.kamera.zaber == PrevisZaber.PRES_RAMENO) oci * 0.85f else oci * 0.92f
            PrevisVyskaKamery.NADHLED -> min(2.4f, strop)
        }
    }

    private fun kameraPoloha(t: Float): Pair<Float, Float> = kamera(t).let { it.x to it.y }

    fun kamera(t: Float): StavKamery {
        val k = s.kamera
        val tt = if (konec > 0f) (t / konec).coerceIn(0f, 1f) else 0f
        val e = tt * tt * (3 - 2 * tt)
        val c0 = cil(0f)
        val ct = if (k.pohyb == PrevisPohyb.STATICKA) c0 else cil(t)
        var x = k.x
        var y = k.y
        val dx = c0.first - k.x
        val dy = c0.second - k.y
        val d = hypot(dx, dy).coerceAtLeast(0.01f)
        val ux = dx / d
        val uy = dy / d
        var tx = ct.first
        var ty = ct.second
        when (k.pohyb) {
            PrevisPohyb.NAJEZD -> {
                val o = k.mira.coerceIn(0f, 1f) * max(0f, d - 0.9f) * e
                x += ux * o; y += uy * o
            }
            PrevisPohyb.ODJEZD -> {
                val o = k.mira.coerceIn(0f, 1f) * 3f * e
                x -= ux * o; y -= uy * o
            }
            PrevisPohyb.JIZDA -> {

                val o = k.mira.coerceIn(-1f, 1f) * 3f * e
                x += uy * o; y += -ux * o
                tx += uy * o; ty += -ux * o
            }
            else -> Unit
        }
        val (ox, oy) = s.sada.omez(x, y)
        return StavKamery(ox, oy, vyskaKamery(), tx, ty, ct.third)
    }

    fun zabery(): Pair<PrevisZaber, PrevisZaber> {
        if (s.kamera.zaber == PrevisZaber.PRES_RAMENO) return PrevisZaber.PRES_RAMENO to PrevisZaber.PRES_RAMENO
        fun v(t: Float): PrevisZaber {
            val k = kamera(t)
            val d = sqrt((k.tx - k.x) * (k.tx - k.x) + (k.ty - k.y) * (k.ty - k.y) + (k.tz - k.z) * (k.tz - k.z))
            return PrevisZaber.podleVzdalenosti(d, s.kamera.ohnisko, s.naVysku)
        }
        return v(0f) to v(konec)
    }

    companion object {
        fun uhel(dx: Float, dy: Float): Float = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

        fun vzdalenost(zaber: PrevisZaber, ohnisko: Int, naVysku: Boolean): Float =
            zaber.vyskaVyrezu * ohnisko / PrevisKamera.senzorVyska(naVysku)

        fun srovnejKameru(s: PrevisScene): PrevisKamera {
            val k = s.kamera
            if (s.postavy.isEmpty()) return k
            if (k.zaber == PrevisZaber.PRES_RAMENO) {
                val na = k.na.coerceIn(0, s.postavy.lastIndex)
                val druha = s.postavy.indices.firstOrNull { it != na } ?: return k.copy(zaber = PrevisZaber.POLOCELEK)
                val a = s.postavy[na]
                val b = s.postavy[druha]
                val dx = a.startX - b.startX
                val dy = a.startY - b.startY
                val d = hypot(dx, dy).coerceAtLeast(0.01f)
                val ux = dx / d
                val uy = dy / d

                val x = b.startX - ux * 1.0f + uy * 0.55f
                val y = b.startY - uy * 1.0f - ux * 0.55f
                val (ox, oy) = s.sada.omez(x, y)
                return k.copy(x = ox, y = oy, na = na, pohyb = if (k.pohyb == PrevisPohyb.SLEDUJE) k.pohyb else PrevisPohyb.STATICKA)
            }
            val c = PrevisCas(s.copy(kamera = k.copy(pohyb = PrevisPohyb.STATICKA))).cil(0f)
            var dx = k.x - c.first
            var dy = k.y - c.second
            var d = hypot(dx, dy)
            if (d < 0.05f) { dx = 0f; dy = -1f; d = 1f }
            val chci = vzdalenost(k.zaber, k.ohnisko, s.naVysku)
            val (ox, oy) = s.sada.omez(c.first + dx / d * chci, c.second + dy / d * chci)
            return k.copy(x = ox, y = oy)
        }

        fun strana(k: StavKamery, x: Float, y: Float): Float {
            val fx = k.tx - k.x
            val fy = k.ty - k.y
            val n = hypot(fx, fy).coerceAtLeast(1e-3f)
            return ((x - k.x) * fy - (y - k.y) * fx) / n
        }

        fun vpredu(k: StavKamery, x: Float, y: Float): Float {
            val fx = k.tx - k.x
            val fy = k.ty - k.y
            val n = hypot(fx, fy).coerceAtLeast(1e-3f)
            return ((x - k.x) * fx + (y - k.y) * fy) / n
        }

        fun abs1(v: Float) = abs(v)
    }
}
