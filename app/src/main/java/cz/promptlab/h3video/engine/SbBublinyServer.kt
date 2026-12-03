package cz.promptlab.h3video.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.SbFilmBuilder
import cz.promptlab.h3video.data.SbBubliny
import cz.promptlab.h3video.data.SbPanelyObrazu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.UUID

object SbBublinyServer {

    private const val TAG = "SbBubliny"
    private const val CEKANI_S = 180

    private val PAMET = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()

    suspend fun vycisti(
        client: ComfyClient, clientId: String, bytes: ByteArray, repliky: List<String>,
        nahraj: suspend (ByteArray) -> String,
    ): ByteArray {
        if (repliky.isEmpty()) return bytes
        val klic = otisk(bytes, repliky)
        PAMET[klic]?.let { return it }
        val vysledek = runCatching { zpracuj(client, clientId, bytes, repliky, nahraj) }
            .onFailure { Log.w(TAG, "bubliny se nepodařilo vyčistit: ${it.message}") }
            .getOrNull() ?: bytes
        PAMET[klic] = vysledek
        return vysledek
    }

    private suspend fun zpracuj(
        client: ComfyClient, clientId: String, bytes: ByteArray, repliky: List<String>,
        nahraj: suspend (ByteArray) -> String,
    ): ByteArray? {
        if (withContext(Dispatchers.IO) { client.objectInfo(SbFilmBuilder.OCR_CLASS) } == null) return null
        val bmp = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } ?: return null
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)

        val oblasti = withContext(Dispatchers.Default) {
            (SbPanelyObrazu.najdi(px, w, h) ?: listOf(SbPanelyObrazu.Obdelnik(0, 0, w, h))) +
                SbBubliny.kandidati(px, w, h).map { SbPanelyObrazu.Obdelnik(it.x0, it.y0, it.x1, it.y1) }
        }
        val jmeno = nahraj(bytes)
        val wf = SbFilmBuilder.buildOcr(jmeno, SbFilmBuilder.oblastiJson(oblasti))
        val pid = UUID.randomUUID().toString()
        withContext(Dispatchers.IO) { client.queuePrompt(wf, clientId, pid) }
        var json: String? = null
        for (i in 0 until CEKANI_S) {
            delay(1000)
            val hist = withContext(Dispatchers.IO) { client.history(pid) } ?: continue
            val stav = hist.optJSONObject("status")
            if (stav?.optString("status_str") == "error") return null
            val vystup = hist.optJSONObject("outputs")?.optJSONObject(SbFilmBuilder.N_OCR_VYSTUP) ?: continue
            json = vystup.optJSONArray("text")?.optString(0)
            break
        }
        val (slova, ow, oh) = SbBubliny.slovaZOcr(json ?: return null) ?: return null
        val seminka = SbBubliny.seminka(slova, ow, oh, repliky)
        val maska = withContext(Dispatchers.Default) { SbBubliny.maska(px, w, h, seminka) } ?: return null
        val n = withContext(Dispatchers.Default) { SbBubliny.zacisti(px, w, h, maska) }
        if (n == 0) return null
        Log.i(TAG, "bubliny vymazány: $n bodů")
        val ven = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
        return withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { o -> ven.compress(Bitmap.CompressFormat.PNG, 100, o); o.toByteArray() }
        }
    }

    private fun otisk(bytes: ByteArray, repliky: List<String>): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(bytes)
        repliky.forEach { md.update(it.toByteArray(Charsets.UTF_8)); md.update(0) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
