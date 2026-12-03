package cz.promptlab.h3video.data

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

object SbTelefon {

    private val TELEFON = Regex(
        """(?iu)(telefon|mobil|sluchátk|reproduktor|handsfree|hands-free|vysílačk|walkie|interkom|""" +
            """over the phone|on the phone|phone call|through the phone|from the phone|speakerphone|loudspeaker|""" +
            """radio voice|intercom)""",
    )

    fun jeTelefon(podani: String?): Boolean = !podani.isNullOrBlank() && TELEFON.containsMatchIn(podani)

    const val OD_HZ = 300.0
    const val DO_HZ = 3400.0

    const val BUZENI = 1.6

    fun nazev(puvodni: File): String = puvodni.nameWithoutExtension + "_telefon_v1.wav"

    fun prefiltruj(vstup: File, vystup: File): Boolean {
        val w = cti(vstup.readBytes()) ?: return false
        val y = filtr(w.vzorky, w.sr)
        vystup.parentFile?.mkdirs()
        vystup.writeBytes(zapis(y, w.sr))
        return true
    }

    const val CIL_LUFS = -17.0

    const val MAX_SPICKA = 0.89

    fun nazevUpravy(puvodni: File, telefon: Boolean): String =
        puvodni.nameWithoutExtension + (if (telefon) "_telefon_v2.wav" else "_hlasitost_v1.wav")

    fun uprav(vstup: File, vystup: File, telefon: Boolean): Boolean {
        val w = cti(vstup.readBytes()) ?: return false
        var y = srovnej(w.vzorky, w.sr)
        if (telefon) y = srovnej(filtr(y, w.sr), w.sr)
        vystup.parentFile?.mkdirs()
        vystup.writeBytes(zapis(y, w.sr))
        return true
    }

    fun hlasitost(x: DoubleArray, sr: Int): Double {
        if (x.isEmpty()) return -99.0
        var y = x
        for (q in doubleArrayOf(0.5412, 1.3066)) y = biquad(y, sr, 60.0, q, horni = true)
        val blok = (0.4 * sr).toInt().coerceAtLeast(1)
        val krok = (blok / 4).coerceAtLeast(1)
        val energie = mutableListOf<Double>()
        var i = 0
        while (i + blok <= y.size) {
            var s = 0.0
            for (k in i until i + blok) s += y[k] * y[k]
            energie += s / blok
            i += krok
        }
        if (energie.isEmpty()) energie += y.sumOf { it * it } / y.size
        fun l(e: Double) = -0.691 + 10 * kotlin.math.log10(e + 1e-12)
        val abs = energie.filter { l(it) > -70 }
        if (abs.isEmpty()) return -99.0
        val rel = l(abs.average()) - 10
        val brana = abs.filter { l(it) > rel }.ifEmpty { abs }
        return l(brana.average())
    }

    fun srovnej(x: DoubleArray, sr: Int, cil: Double = CIL_LUFS): DoubleArray {
        val l = hlasitost(x, sr)
        if (l < -60) return x
        var g = Math.pow(10.0, (cil - l) / 20)
        val spicka = x.maxOf { abs(it) } * g
        if (spicka > MAX_SPICKA) g *= MAX_SPICKA / spicka
        return DoubleArray(x.size) { x[it] * g }
    }

    class Wav(val sr: Int, val vzorky: DoubleArray)

    fun cti(b: ByteArray): Wav? {
        if (b.size < 44 || String(b, 0, 4, Charsets.US_ASCII) != "RIFF" || String(b, 8, 4, Charsets.US_ASCII) != "WAVE") return null
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        var p = 12
        var format = 0; var kanaly = 1; var sr = 0; var bity = 0
        while (p + 8 <= b.size) {
            val id = String(b, p, 4, Charsets.US_ASCII)
            val del = bb.getInt(p + 4)
            val obsah = p + 8
            if (id == "fmt ") {
                format = bb.getShort(obsah).toInt() and 0xFFFF
                kanaly = bb.getShort(obsah + 2).toInt()
                sr = bb.getInt(obsah + 4)
                bity = bb.getShort(obsah + 14).toInt()
            } else if (id == "data") {
                val konec = minOf(b.size, obsah + del)
                val bajtu = bity / 8
                if (sr <= 0 || kanaly <= 0 || bajtu <= 0) return null
                val n = (konec - obsah) / (bajtu * kanaly)
                val out = DoubleArray(n)
                for (i in 0 until n) {
                    var s = 0.0
                    for (k in 0 until kanaly) {
                        val o = obsah + (i * kanaly + k) * bajtu
                        s += when {
                            (format == 1 || format == 0xFFFE) && bity == 16 -> bb.getShort(o) / 32768.0
                            (format == 3 || format == 0xFFFE) && bity == 32 -> bb.getFloat(o).toDouble()
                            else -> return null
                        }
                    }
                    out[i] = s / kanaly
                }
                return Wav(sr, out)
            }
            p = obsah + del + (del and 1)
        }
        return null
    }

    fun zapis(y: DoubleArray, sr: Int): ByteArray {
        val bb = ByteBuffer.allocate(44 + y.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray(Charsets.US_ASCII)).putInt(36 + y.size * 2).put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII)).putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
        bb.put("data".toByteArray(Charsets.US_ASCII)).putInt(y.size * 2)
        y.forEach { bb.putShort((it.coerceIn(-1.0, 1.0) * 32767).toInt().toShort()) }
        return bb.array()
    }

    fun filtr(x: DoubleArray, sr: Int): DoubleArray {
        if (x.isEmpty()) return x
        var y = x

        for (q in doubleArrayOf(0.5412, 1.3066)) y = biquad(y, sr, OD_HZ, q, horni = true)
        if (DO_HZ < sr / 2.0 - 100) for (q in doubleArrayOf(0.5412, 1.3066)) y = biquad(y, sr, DO_HZ, q, horni = false)
        val spicka = y.maxOf { abs(it) }.takeIf { it > 1e-9 } ?: return y
        val z = DoubleArray(y.size) { tanh(BUZENI * y[it] / spicka) }
        val puvodni = x.maxOf { abs(it) }
        val novaSpicka = z.maxOf { abs(it) }.takeIf { it > 1e-9 } ?: return z
        return DoubleArray(z.size) { z[it] / novaSpicka * puvodni }
    }

    private fun biquad(x: DoubleArray, sr: Int, f: Double, q: Double, horni: Boolean): DoubleArray {
        val w = 2 * PI * f / sr
        val a = sin(w) / (2 * q)
        val c = cos(w)
        val b0: Double; val b1: Double; val b2: Double
        if (horni) { b0 = (1 + c) / 2; b1 = -(1 + c); b2 = (1 + c) / 2 } else { b0 = (1 - c) / 2; b1 = 1 - c; b2 = (1 - c) / 2 }
        val a0 = 1 + a; val a1 = -2 * c; val a2 = 1 - a
        val y = DoubleArray(x.size)
        var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in x.indices) {
            val v = (b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0
            x2 = x1; x1 = x[i]; y2 = y1; y1 = v
            y[i] = v
        }
        return y
    }

    fun amplituda(x: DoubleArray, sr: Int, f: Double): Double {
        var re = 0.0; var im = 0.0
        for (i in x.indices) { val u = 2 * PI * f * i / sr; re += x[i] * cos(u); im -= x[i] * sin(u) }
        return sqrt(re * re + im * im) / x.size
    }
}
