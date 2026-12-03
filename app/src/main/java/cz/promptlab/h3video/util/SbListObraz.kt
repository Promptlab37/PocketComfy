package cz.promptlab.h3video.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import cz.promptlab.h3video.data.SbList
import java.io.File

object SbListObraz {

    private const val PRACOVNI = 900

    fun ocisluj(zdroj: File, cil: File, radku: Int = SbList.RADKU, sloupcu: Int = SbList.SLOUPCU): Boolean {

        val volby = BitmapFactory.Options().apply { inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bmp = BitmapFactory.decodeFile(zdroj.absolutePath, volby) ?: return false
        try {
            val meritko = minOf(1.0, PRACOVNI.toDouble() / maxOf(bmp.width, bmp.height))
            val maly = Bitmap.createScaledBitmap(bmp, maxOf(1, (bmp.width * meritko).toInt()), maxOf(1, (bmp.height * meritko).toInt()), true)
            val px = IntArray(maly.width * maly.height)
            maly.getPixels(px, 0, maly.width, 0, 0, maly.width, maly.height)
            val mrizka = SbList.mrizka(px, maly.width, maly.height, radku, sloupcu)
            if (maly !== bmp) maly.recycle()
            if (mrizka == null) return false
            val canvas = Canvas(bmp)
            val stitek = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val okraj = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE }
            val pismo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            mrizka.forEach { p0 ->
                val p = SbList.Policko(p0.cislo, (p0.x0 / meritko).toInt(), (p0.y0 / meritko).toInt(),
                    (p0.x1 / meritko).toInt(), (p0.y1 / meritko).toInt())
                val v = SbList.velikostStitku(p).toFloat()
                val x = p.x0 + v * 0.35f
                val y = p.y0 + v * 0.35f
                val r = RectF(x, y, x + v, y + v)
                canvas.drawRoundRect(r, v * 0.18f, v * 0.18f, stitek)
                okraj.strokeWidth = maxOf(2f, v * 0.05f)
                canvas.drawRoundRect(r, v * 0.18f, v * 0.18f, okraj)
                pismo.textSize = v * 0.72f
                val stredY = r.centerY() - (pismo.descent() + pismo.ascent()) / 2f
                canvas.drawText(p.cislo.toString(), r.centerX(), stredY, pismo)
            }
            cil.parentFile?.mkdirs()
            cil.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return true
        } finally {
            bmp.recycle()
        }
    }
}
