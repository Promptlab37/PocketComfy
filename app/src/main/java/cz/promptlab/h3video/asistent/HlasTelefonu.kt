package cz.promptlab.h3video.asistent

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

class HlasTelefonu(private val ctx: Context, private val naMluvi: (Boolean) -> Unit = {}) {
    private val hlavni = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var pripraven = false
    private var selhal = false
    private var ceka: Pair<String, (Boolean) -> Unit>? = null
    private var poDomluveni: ((Boolean) -> Unit)? = null
    private var cislo = 0

    fun smiMluvit(): Boolean {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        return am.getStreamVolume(AudioManager.STREAM_MUSIC) > 0
    }

    fun mluv(text: String, pak: (Boolean) -> Unit = {}): Boolean {
        stop()
        if (text.isBlank() || selhal || !smiMluvit()) { hlavni.post { pak(false) }; return false }
        val t = tts
        if (t == null) {
            ceka = text to pak
            tts = TextToSpeech(ctx.applicationContext) { stav ->
                hlavni.post {
                    if (stav != TextToSpeech.SUCCESS) {
                        selhal = true
                        ceka?.second?.invoke(false)
                        ceka = null
                        return@post
                    }
                    pripraven = true
                    tts?.setOnUtteranceProgressListener(posluchac)
                    ceka?.let { (co, potom) -> ceka = null; rekni(co, potom) }
                }
            }
            return true
        }
        if (!pripraven) { ceka = text to pak; return true }
        rekni(text, pak)
        return true
    }

    private fun rekni(text: String, pak: (Boolean) -> Unit) {
        poDomluveni = pak
        cislo++
        naMluvi(true)

        val strop = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
        val kusy = ArrayList<String>()
        var zbytek = text.trim()
        while (zbytek.length > strop) {
            val rez = zbytek.lastIndexOfAny(charArrayOf('.', '?', '!', ',', ' '), strop - 1).takeIf { it > strop / 2 } ?: (strop - 1)
            kusy += zbytek.substring(0, rez + 1)
            zbytek = zbytek.substring(rez + 1).trim()
        }
        if (zbytek.isNotEmpty()) kusy += zbytek
        val t = tts ?: return
        kusy.forEachIndexed { i, kus ->
            val id = "as-$cislo-" + (if (i == kusy.lastIndex) "konec" else "$i")
            val vysledek = t.speak(kus, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
            if (vysledek != TextToSpeech.SUCCESS) { domluveno(false); return }
        }
    }

    private val posluchac = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) {
            if (utteranceId == "as-$cislo-konec") hlavni.post { domluveno(true) }
        }
        @Deprecated("Starší podpis; novější onError(id, kód) volá tenhle.")
        override fun onError(utteranceId: String?) {
            if (utteranceId?.startsWith("as-$cislo-") == true) hlavni.post { domluveno(false) }
        }
        override fun onStop(utteranceId: String?, interrupted: Boolean) {
            if (utteranceId?.startsWith("as-$cislo-") == true) hlavni.post { domluveno(false) }
        }
    }

    private fun domluveno(cele: Boolean) {
        val pak = poDomluveni ?: return
        poDomluveni = null
        naMluvi(false)
        pak(cele)
    }

    fun stop() {
        ceka?.let { (_, pak) -> ceka = null; hlavni.post { pak(false) } }
        if (poDomluveni != null) {
            cislo++
            runCatching { tts?.stop() }
            domluveno(false)
        }
    }

    fun zavri() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        pripraven = false
    }
}
