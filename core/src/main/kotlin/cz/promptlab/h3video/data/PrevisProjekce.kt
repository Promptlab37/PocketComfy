package cz.promptlab.h3video.data

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

object PrevisProjekce {

    enum class Druh { PODLAHA, STENA, STROP, NABYTEK, POSTAVA }

    class Plocha(val xs: FloatArray, val ys: FloatArray, val hloubka: Float, val druh: Druh, val jas: Float, val postava: Int)

    private class V(val x: Float, val y: Float, val z: Float) {
        operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
        operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
        operator fun times(k: Float) = V(x * k, y * k, z * k)
        fun dot(o: V) = x * o.x + y * o.y + z * o.z
        fun cross(o: V) = V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
        fun norm(): V { val n = sqrt(dot(this)).coerceAtLeast(1e-6f); return V(x / n, y / n, z / n) }
    }

    private val SVETLO = V(0.35f, -0.55f, 0.76f).norm()
    private const val NEAR = 0.05f

    fun plochy(s: PrevisScene, t: Float, poměr: Float = pomerPlatna(s)): List<Plocha> {
        val cas = PrevisCas(s)
        val k = cas.kamera(t)
        val oko = V(k.x, k.y, k.z)
        val f = (V(k.tx, k.ty, k.tz) - oko).norm()
        var r = f.cross(V(0f, 0f, 1f))
        if (sqrt(r.dot(r)) < 1e-4f) r = V(1f, 0f, 0f)
        r = r.norm()
        val u = r.cross(f).norm()

        val ohn = s.kamera.ohnisko / 36f
        val sirka = if (poměr >= 1f) 1f else poměr
        val vyska = if (poměr >= 1f) 1f / poměr else 1f

        val out = ArrayList<Plocha>()
        fun pridej(body: List<V>, normala: V, druh: Druh, postava: Int) {

            val c = body.map { p -> val d = p - oko; V(d.dot(r), d.dot(u), d.dot(f)) }
            val oriz = orizni(c)
            if (oriz.size < 3) return

            val stred = body.fold(V(0f, 0f, 0f)) { a, b -> a + b } * (1f / body.size)
            if ((oko - stred).dot(normala) < 0f && druh != Druh.PODLAHA) return
            val xs = FloatArray(oriz.size)
            val ys = FloatArray(oriz.size)
            oriz.forEachIndexed { i, p ->
                xs[i] = 0.5f + p.x / p.z * ohn / sirka
                ys[i] = 0.5f - p.y / p.z * ohn / vyska
            }
            val hloubka = oriz.map { it.z }.average().toFloat()
            val jas = 0.55f + 0.45f * max(0f, normala.norm().dot(SVETLO))
            out += Plocha(xs, ys, hloubka, druh, jas, postava)
        }

        for (kus in s.objekty()) {
            val druh = when {
                kus.konstrukce && kus.sz <= 0.15f && kus.z < 0f -> Druh.PODLAHA
                kus.konstrukce && kus.sz <= 0.15f -> Druh.STROP
                kus.konstrukce && kus.nazevEn == "wall" -> Druh.STENA
                else -> Druh.NABYTEK
            }
            if (druh == Druh.PODLAHA || druh == Druh.STROP) dlazdice(kus, druh, ::pridej)
            else teleso(kus.tvar, kus.x, kus.y, kus.z, kus.sx, kus.sy, kus.sz, kus.rot, druh, -1, ::pridej)
        }

        s.postavy.indices.forEach { i ->
            val st = cas.postava(i, t)
            val h = st.vyska
            val m = h / 1.75f
            val rot = st.smer - 90f
            fun dil(dx: Float, dz: Float, sx: Float, sy: Float, sz: Float, tvar: PrevisTvar = PrevisTvar.KVADR) {
                val a = Math.toRadians(rot.toDouble())
                val px = st.x + (dx * cos(a)).toFloat()
                val py = st.y + (dx * sin(a)).toFloat()
                teleso(tvar, px, py, dz, sx, sy, sz, rot, Druh.POSTAVA, i, ::pridej)
            }
            dil(-0.1f * m, 0f, 0.17f * m, 0.17f * m, 0.88f * m)
            dil(0.1f * m, 0f, 0.17f * m, 0.17f * m, 0.88f * m)
            dil(0f, 0.85f * m, 0.42f * m, 0.26f * m, 0.66f * m)
            dil(-0.27f * m, 0.9f * m, 0.11f * m, 0.11f * m, 0.6f * m)
            dil(0.27f * m, 0.9f * m, 0.11f * m, 0.11f * m, 0.6f * m)
            dil(0f, 1.52f * m, 0.24f * m, 0.24f * m, 0.24f * m, PrevisTvar.VALEC)
        }
        return out.sortedByDescending { it.hloubka }
    }

    private fun dlazdice(kus: PrevisKus, druh: Druh, pridej: (List<V>, V, Druh, Int) -> Unit) {
        val z = if (druh == Druh.PODLAHA) kus.z + kus.sz else kus.z
        val n = if (druh == Druh.PODLAHA) V(0f, 0f, 1f) else V(0f, 0f, -1f)
        val x0 = kus.x - kus.sx / 2; val x1 = kus.x + kus.sx / 2
        val y0 = kus.y - kus.sy / 2; val y1 = kus.y + kus.sy / 2
        val krok = if (kus.sx > 20f) 2f else 1f
        var x = x0
        while (x < x1 - 1e-3f) {
            val xn = minOf(x + krok, x1)
            var y = y0
            while (y < y1 - 1e-3f) {
                val yn = minOf(y + krok, y1)
                pridej(listOf(V(x, y, z), V(xn, y, z), V(xn, yn, z), V(x, yn, z)), n, druh, -1)
                y = yn
            }
            x = xn
        }
    }

    private fun teleso(
        tvar: PrevisTvar, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, rot: Float,
        druh: Druh, postava: Int, pridej: (List<V>, V, Druh, Int) -> Unit,
    ) {
        val a = Math.toRadians(rot.toDouble())
        val ca = cos(a).toFloat(); val sa = sin(a).toFloat()
        fun bod(lx: Float, ly: Float, lz: Float) = V(x + lx * ca - ly * sa, y + lx * sa + ly * ca, z + lz)
        val obrys: List<Pair<Float, Float>> = when (tvar) {
            PrevisTvar.KVADR -> listOf(-sx / 2 to -sy / 2, sx / 2 to -sy / 2, sx / 2 to sy / 2, -sx / 2 to sy / 2)
            else -> (0 until 12).map { i -> val u = 2 * Math.PI * i / 12; (sx / 2 * cos(u)).toFloat() to (sy / 2 * sin(u)).toFloat() }
        }
        val n = obrys.size
        if (tvar == PrevisTvar.KUZEL) {
            val spicka = bod(0f, 0f, sz)
            for (i in 0 until n) {
                val (ax, ay) = obrys[i]; val (bx, by) = obrys[(i + 1) % n]
                val a1 = bod(ax, ay, 0f); val b1 = bod(bx, by, 0f)
                pridej(listOf(a1, b1, spicka), (b1 - a1).cross(spicka - a1), druh, postava)
            }
            return
        }
        for (i in 0 until n) {
            val (ax, ay) = obrys[i]; val (bx, by) = obrys[(i + 1) % n]
            val a0 = bod(ax, ay, 0f); val b0 = bod(bx, by, 0f); val b1 = bod(bx, by, sz); val a1 = bod(ax, ay, sz)
            pridej(listOf(a0, b0, b1, a1), (b0 - a0).cross(a1 - a0), druh, postava)
        }
        pridej(obrys.map { (ox, oy) -> bod(ox, oy, sz) }, V(0f, 0f, 1f), druh, postava)
    }

    private fun orizni(p: List<V>): List<V> {
        val out = ArrayList<V>()
        for (i in p.indices) {
            val a = p[i]; val b = p[(i + 1) % p.size]
            val ain = a.z >= NEAR; val bin = b.z >= NEAR
            if (ain) out += a
            if (ain != bin) {
                val k = (NEAR - a.z) / (b.z - a.z)
                out += a + (b - a) * k
            }
        }
        return out
    }

    fun pomerPlatna(s: PrevisScene): Float {
        val d = cz.promptlab.h3video.comfy.H3ControlNetBuilder.DELSI.toFloat()
        val k = cz.promptlab.h3video.comfy.H3ControlNetBuilder.KRATSI.toFloat()
        return if (s.naVysku) k / d else d / k
    }

    fun bod(s: PrevisScene, t: Float, x: Float, y: Float, z: Float): Pair<Float, Float>? {
        val k = PrevisCas(s).kamera(t)
        val oko = V(k.x, k.y, k.z)
        val f = (V(k.tx, k.ty, k.tz) - oko).norm()
        val r = f.cross(V(0f, 0f, 1f)).norm()
        val u = r.cross(f).norm()
        val d = V(x, y, z) - oko
        val cz = d.dot(f)
        if (cz < NEAR) return null
        val poměr = pomerPlatna(s)
        val ohn = s.kamera.ohnisko / 36f
        val sirka = if (poměr >= 1f) 1f else poměr
        val vyska = if (poměr >= 1f) 1f / poměr else 1f
        return (0.5f + d.dot(r) / cz * ohn / sirka) to (0.5f - d.dot(u) / cz * ohn / vyska)
    }
}
