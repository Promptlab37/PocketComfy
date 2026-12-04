package cz.promptlab.h3video.data

import cz.promptlab.h3video.beh.Obrazy
import cz.promptlab.h3video.beh.Pixely
import cz.promptlab.h3video.beh.PredkrokyObrazu
import java.io.File

object AndroidObrazy : Obrazy {
    override fun nacti(bajty: ByteArray): Pixely? {
        val b = android.graphics.BitmapFactory.decodeByteArray(bajty, 0, bajty.size) ?: return null
        val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        return Pixely(b.width, b.height, px).also { b.recycle() }
    }

    override fun png(p: Pixely): ByteArray {
        val b = android.graphics.Bitmap.createBitmap(p.px, p.w, p.h, android.graphics.Bitmap.Config.ARGB_8888)
        return java.io.ByteArrayOutputStream().use { o ->
            b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o)
            b.recycle()
            o.toByteArray()
        }
    }

    override fun zmen(p: Pixely, w: Int, h: Int): Pixely {
        val b = android.graphics.Bitmap.createBitmap(p.px, p.w, p.h, android.graphics.Bitmap.Config.ARGB_8888)
        val s = android.graphics.Bitmap.createScaledBitmap(b, w, h, false)
        val px = IntArray(w * h).also { s.getPixels(it, 0, w, 0, 0, w, h) }
        if (s !== b) s.recycle()
        b.recycle()
        return Pixely(w, h, px)
    }
}

object OdstraneniSoubory {

    fun priprav(vstup: List<File>): List<File> {
        val fotka = vstup.getOrNull(0) ?: error("chybí fotka")
        val stetec = vstup.getOrNull(1) ?: error("chybí maska")
        val v = PredkrokyObrazu.odstraneni(fotka.readBytes(), stetec.readBytes(), AndroidObrazy)
        val dir = fotka.parentFile ?: error("bez složky")
        val vyznacena = File(dir, "odstranit_fotka.png").apply { writeBytes(v.fotka) }
        val maska = File(dir, "odstranit_maska.png").apply { writeBytes(v.maska) }
        return listOf(vyznacena, maska)
    }
}
