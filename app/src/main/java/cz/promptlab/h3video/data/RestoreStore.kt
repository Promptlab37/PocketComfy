package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class RestoreStore(private val ctx: Context) {

    fun dir(): File = File(ctx.filesDir, "restore").also { it.mkdirs() }

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun load(): RestoreScene {
        val zaklad = RestoreScene(
            pokyn = sp.getString(KEY_POKYN, "") ?: "",
            doostrit = sp.getBoolean(KEY_DOOSTRIT, true),
            doostritNasobek = sp.getString(KEY_NASOBEK, "1x") ?: "1x",
            verne = sp.getBoolean(KEY_VERNE, true),
        )
        val name = sp.getString(KEY, null) ?: return zaklad
        val f = File(dir(), name)
        return if (f.exists() && f.length() > 0) zaklad.copy(source = f) else zaklad
    }

    fun save(s: RestoreScene) {
        sp.edit()
            .putString(KEY, s.source?.name)
            .putString(KEY_POKYN, s.pokyn)
            .putBoolean(KEY_DOOSTRIT, s.doostrit)
            .putString(KEY_NASOBEK, s.doostritNasobek)
            .putBoolean(KEY_VERNE, s.verne)
            .apply()
    }

    private companion object {
        const val KEY = "restoreScene"
        const val KEY_POKYN = "restorePokyn"
        const val KEY_DOOSTRIT = "restoreDoostrit"
        const val KEY_NASOBEK = "restoreDoostritNasobek"
        const val KEY_VERNE = "restoreVerne"
    }
}
