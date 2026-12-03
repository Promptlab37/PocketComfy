package cz.promptlab.h3video.data

import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object OdstraneniSoubory {

    fun priprav(vstup: List<File>): List<File> {
        val fotka = vstup.getOrNull(0) ?: error("chybí fotka")
        val stetec = vstup.getOrNull(1) ?: error("chybí maska")
        val bmp = android.graphics.BitmapFactory.decodeFile(fotka.absolutePath)
            ?: error("fotku nejde načíst")
        val w = bmp.width
        val h = bmp.height
        val pixely = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
        bmp.recycle()
        val m = android.graphics.BitmapFactory.decodeFile(stetec.absolutePath)
            ?: error("masku nejde načíst")

        val ms = if (m.width == w && m.height == h) m
        else android.graphics.Bitmap.createScaledBitmap(m, w, h, false)
        val mp = IntArray(w * h).also { ms.getPixels(it, 0, w, 0, 0, w, h) }
        if (ms !== m) ms.recycle()
        m.recycle()
        val ramecky = OdstraneniPredmetu.obdelniky(
            BooleanArray(w * h) { OdstraneniPredmetu.zacmarano(mp[it]) }, w, h,
        )
        require(ramecky.isNotEmpty()) { "maska je prázdná" }
        val dir = fotka.parentFile ?: error("bez složky")
        val vyznacena = File(dir, "odstranit_fotka.png")
        val maska = File(dir, "odstranit_maska.png")
        uloz(OdstraneniPredmetu.vyznac(pixely, w, h, ramecky), w, h, vyznacena)
        uloz(OdstraneniPredmetu.maska(w, h, ramecky), w, h, maska)
        return listOf(vyznacena, maska)
    }

    private fun uloz(px: IntArray, w: Int, h: Int, f: File) {
        val b = android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888)
        f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
    }
}
