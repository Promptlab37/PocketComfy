package cz.promptlab.h3video.util

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

object ReplikaZvuk {

    data class Pcm(val sr: Int, val vzorky: FloatArray)

    data class Rec(val odS: Double, val doS: Double) {
        val delkaS: Double get() = doS - odS
    }

    data class Orez(val soubor: File, val recOdS: Double, val recDelkaS: Double, val delkaSouboruS: Double)

    const val OKNO_S = 0.01
    const val PRED_S = 0.03

    const val ZA_S = 0.25

    const val MOST_S = 0.20

    const val SLABIKA_DB = 32.0

    const val KONEC_DB = 42.0

    const val MIN_SLABIKA_S = 0.06
    const val NABEH_S = 0.005
    const val DOBEH_S = 0.015

    fun nactiWav(f: File): Pcm? = runCatching {
        val b = f.readBytes()
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        if (String(b, 0, 4) != "RIFF" || String(b, 8, 4) != "WAVE") return null
        var i = 12
        var kanaly = 0; var sr = 0; var bity = 0; var format = 0
        var data: Pair<Int, Int>? = null
        while (i + 8 <= b.size) {
            val id = String(b, i, 4)
            val delka = bb.getInt(i + 4)
            if (id == "fmt ") {
                format = bb.getShort(i + 8).toInt() and 0xffff
                kanaly = bb.getShort(i + 10).toInt()
                sr = bb.getInt(i + 12)
                bity = bb.getShort(i + 22).toInt()
            } else if (id == "data") {
                data = i + 8 to minOf(delka, b.size - i - 8)
                break
            }
            i += 8 + delka + (delka and 1)
        }
        val (od, n) = data ?: return null
        if (format != 1 || bity != 16 || kanaly < 1 || sr <= 0) return null
        val ramcu = n / (2 * kanaly)
        val out = FloatArray(ramcu)
        for (r in 0 until ramcu) {
            var s = 0f
            for (c in 0 until kanaly) s += bb.getShort(od + (r * kanaly + c) * 2) / 32768f
            out[r] = s / kanaly
        }
        Pcm(sr, out)
    }.getOrNull()

    private fun horniPropust(x: FloatArray, fc: Double, sr: Int): DoubleArray {
        val w0 = 2 * PI * fc / sr; val a = sin(w0) / (2 * 0.7071); val c = cos(w0)
        val a0 = 1 + a
        val b0 = (1 + c) / 2 / a0; val b1 = -(1 + c) / a0; val b2 = (1 + c) / 2 / a0
        val a1 = -2 * c / a0; val a2 = (1 - a) / a0
        val y = DoubleArray(x.size)
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val v = x[i].toDouble()
            val o = b0 * v + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = v; y2 = y1; y1 = o; y[i] = o
        }
        return y
    }

    private fun dbOken(x: DoubleArray, w: Int): DoubleArray {
        val n = x.size / w
        return DoubleArray(n) { k ->
            var e = 0.0
            for (i in k * w until (k + 1) * w) e += x[i] * x[i]
            10 * log10(e / w + 1e-12)
        }
    }

    private fun percentil(a: DoubleArray, od: Int, doI: Int, p: Double): Double {
        val s = a.copyOfRange(od, doI).sorted()
        if (s.isEmpty()) return -120.0
        val pos = (s.size - 1) * p / 100.0
        val lo = pos.toInt(); val hi = minOf(lo + 1, s.size - 1)
        return s[lo] + (s[hi] - s[lo]) * (pos - lo)
    }

    fun zmerRec(pcm: Pcm): Rec? {
        val w = maxOf(1, (pcm.sr * OKNO_S).roundToInt())
        val lo = dbOken(horniPropust(pcm.vzorky, 120.0, pcm.sr), w)
        val hi = dbOken(horniPropust(pcm.vzorky, 3000.0, pcm.sr), w)
        val n = lo.size - 4
        if (n < 4) return null
        val pLo = (0 until n).maxOf { lo[it] }
        val pHi = (0 until n).maxOf { hi[it] }
        if (pLo < -50 && pHi < -50) return null
        val loOn = pLo - 24; val loOff = pLo - 30
        val hiOn = max(max(pHi - 36, -60.0), percentil(hi, 0, n, 10.0) + 12); val hiOff = hiOn - 6
        fun on(i: Int) = i in 0 until n && (lo[i] > loOn || hi[i] > hiOn)
        fun off(i: Int) = i in 0 until n && (lo[i] > loOff || hi[i] > hiOff)
        var s = (0 until n - 1).firstOrNull { on(it) && on(it + 1) } ?: return null
        var e = (n - 2 downTo 0).first { on(it) && on(it + 1) } + 2
        while (s > 0 && off(s - 1)) s--
        while (e < n && off(e)) e++

        val most = (MOST_S / OKNO_S).roundToInt()
        val minSlabika = (MIN_SLABIKA_S / OKNO_S).roundToInt()
        while (true) {
            val j = (e until minOf(n, e + most)).firstOrNull { lo[it] > pLo - SLABIKA_DB } ?: break
            var k = j
            while (k < n && lo[k] > pLo - KONEC_DB) k++
            if (k >= n || k - j < minSlabika) break
            e = k
        }
        val rec = Rec(s * OKNO_S, e * OKNO_S)
        return rec.takeIf { it.delkaS >= 0.2 }
    }

    fun orez(vstup: File, cil: File): Orez? {
        val pcm = nactiWav(vstup) ?: return null
        val rec = zmerRec(pcm) ?: return null
        val sr = pcm.sr
        val a = max(0, ((rec.odS - PRED_S) * sr).roundToInt())
        val b = minOf(pcm.vzorky.size, ((rec.doS + ZA_S) * sr).roundToInt())
        if (b - a < sr / 5) return null
        val y = pcm.vzorky.copyOfRange(a, b)
        val nab = (NABEH_S * sr).roundToInt().coerceAtMost(y.size)
        val dob = (DOBEH_S * sr).roundToInt().coerceAtMost(y.size)
        for (i in 0 until nab) y[i] *= i.toFloat() / nab
        for (i in 0 until dob) { val k = (dob - 1 - i).toFloat() / dob; y[y.size - dob + i] *= k * k }
        zapisWav(cil, sr, y)
        return Orez(cil, rec.odS - a.toDouble() / sr, rec.delkaS, y.size.toDouble() / sr)
    }

    const val MAX_REFERENCE_S = 20.0

    fun orezVzorek(vstup: File, cil: File, maxS: Double = MAX_REFERENCE_S): Orez? {
        val pcm = nactiWav(vstup) ?: return null
        val sr = pcm.sr
        val max = (maxS * sr).roundToInt()
        if (pcm.vzorky.size <= max) return null
        val rec = zmerRec(pcm)
        val a = if (rec == null) 0 else max(0, ((rec.odS - PRED_S) * sr).roundToInt())
        val konecReci = if (rec == null) pcm.vzorky.size else minOf(pcm.vzorky.size, ((rec.doS + ZA_S) * sr).roundToInt())
        val b = minOf(a + max, konecReci, pcm.vzorky.size)
        if (b - a < sr / 5) return null
        val y = pcm.vzorky.copyOfRange(a, b)
        val nab = (NABEH_S * sr).roundToInt().coerceAtMost(y.size)
        val dob = (DOBEH_S * sr).roundToInt().coerceAtMost(y.size)
        for (i in 0 until nab) y[i] *= i.toFloat() / nab
        for (i in 0 until dob) { val k = (dob - 1 - i).toFloat() / dob; y[y.size - dob + i] *= k * k }
        zapisWav(cil, sr, y)
        val od = rec?.let { maxOf(0.0, it.odS - a.toDouble() / sr) } ?: 0.0
        return Orez(cil, od, y.size.toDouble() / sr - od, y.size.toDouble() / sr)
    }

    fun zapisWav(f: File, sr: Int, y: FloatArray) {
        val data = ByteBuffer.allocate(y.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (v in y) data.putShort((v * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + y.size * 2).put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
        h.put("data".toByteArray()).putInt(y.size * 2)
        RandomAccessFile(f, "rw").use { it.setLength(0); it.write(h.array()); it.write(data.array()) }
    }

    const val ZPEV_ROZSAH_ST = 7.0

    fun rozsahTonuSt(pcm: Pcm): Double? {
        val sr = pcm.sr

        val krok = maxOf(1, sr / 16000)
        val x = FloatArray(pcm.vzorky.size / krok) { pcm.vzorky[it * krok] }
        val fs = sr.toDouble() / krok
        val okno = (0.04 * fs).toInt(); val posun = (0.01 * fs).toInt().coerceAtLeast(1)
        val minLag = (fs / 500).toInt().coerceAtLeast(2); val maxLag = (fs / 60).toInt()
        if (x.size < okno + maxLag + 1) return null

        val energie = ArrayList<Double>()
        var o = 0
        while (o + okno + maxLag < x.size) {
            var e = 0.0
            for (k in 0 until okno) e += x[o + k].toDouble() * x[o + k]
            energie += e / okno
            o += posun
        }
        val maxE = energie.maxOrNull() ?: return null
        if (maxE <= 0.0) return null
        val prah = maxE * Math.pow(10.0, -25.0 / 10)
        val tony = ArrayList<Double>()
        val d = DoubleArray(maxLag + 1)
        for ((idx, e) in energie.withIndex()) {
            if (e < prah) continue
            val start = idx * posun
            for (lag in 1..maxLag) {
                var s = 0.0
                for (k in 0 until okno) { val r = (x[start + k] - x[start + k + lag]).toDouble(); s += r * r }
                d[lag] = s
            }

            var suma = 0.0
            var nalez = -1
            for (lag in 1..maxLag) {
                suma += d[lag]
                val cm = if (suma > 0) d[lag] * lag / suma else 1.0
                d[lag] = cm
            }
            var lag = minLag
            while (lag <= maxLag) {
                if (d[lag] < 0.15) {
                    while (lag + 1 <= maxLag && d[lag + 1] < d[lag]) lag++
                    nalez = lag; break
                }
                lag++
            }
            if (nalez > 0) tony += 12 * Math.log(fs / nalez / 100.0) / Math.log(2.0)
        }
        if (tony.size < 20) return null
        tony.sort()
        fun p(q: Double) = tony[((tony.size - 1) * q).roundToInt()]
        return p(0.95) - p(0.05)
    }

    fun zpivana(f: File): Boolean? = nactiWav(f)?.let(::rozsahTonuSt)?.let { it >= ZPEV_ROZSAH_ST }
}
