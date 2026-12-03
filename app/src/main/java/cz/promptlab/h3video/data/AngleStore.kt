package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import cz.promptlab.h3video.comfy.AngleBuilder
import java.io.File

class AngleStore(private val ctx: Context) {

    fun dir(): File = File(ctx.filesDir, "angle").also { it.mkdirs() }

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun load(): AngleScene {
        val zaklad = AngleScene(
            azimut = sp.getInt(KEY_AZIMUT, 0),
            vyska = sp.getInt(KEY_VYSKA, 1),
            odstup = sp.getInt(KEY_ODSTUP, 1),
        )
        val name = sp.getString(KEY, null) ?: return zaklad
        val f = File(dir(), name)
        return if (f.exists() && f.length() > 0) zaklad.copy(source = f) else zaklad
    }

    fun save(s: AngleScene) {
        sp.edit()
            .putString(KEY, s.source?.name)
            .putInt(KEY_AZIMUT, s.azimut)
            .putInt(KEY_VYSKA, s.vyska)
            .putInt(KEY_ODSTUP, s.odstup)
            .apply()
    }

    private companion object {
        const val KEY = "angleScene"
        const val KEY_AZIMUT = "angleAzimut"
        const val KEY_VYSKA = "angleVyska"
        const val KEY_ODSTUP = "angleOdstup"
    }
}
