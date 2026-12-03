package cz.promptlab.h3video.chat

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class Speaker(
    context: Context,

    enginePkg: String = "",

    private val onProgress: (Int, Int) -> Unit = { _, _ -> },
    private val onSpeaking: (Boolean) -> Unit
) {

    data class VoiceOption(
        val name: String,
        val label: String,
        val network: Boolean,
        val quality: Int,

        val speaker: String
    )

    data class EngineOption(val pkg: String, val label: String)

    private val main = Handler(Looper.getMainLooper())

    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
    private val atributy = android.media.AudioAttributes.Builder()
        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val fokus = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(atributy)

        .setOnAudioFocusChangeListener { zmena ->
            if (zmena < 0) mamZvuk = false
        }
        .build()
    @Volatile private var mamZvuk = false

    private fun vezmiZvuk() {

        mamZvuk = try {
            audio.requestAudioFocus(fokus) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Exception) { false }
    }

    private fun pustZvuk() {
        if (!mamZvuk) return
        try { audio.abandonAudioFocusRequest(fokus) } catch (_: Exception) {}
        mamZvuk = false
    }
    private var tts: TextToSpeech? = null

    @Volatile private var ready = false

    @Volatile private var pending: List<String>? = null

    @Volatile private var sekce: List<Int> = emptyList()

    @Volatile private var chunks: List<String> = emptyList()
    @Volatile private var current: Int = 0
    @Volatile private var offset: Int = 0
    @Volatile private var mluvi: Boolean = false

    @Volatile private var prefixy: List<Int> = emptyList()

    @Volatile private var posledniId: String? = null

    @Volatile var textCely: String = ""
        private set

    val isSpeaking: Boolean get() = mluvi

    @Volatile var status: String? = null
        private set

    @Volatile var volume: Float = 1.0f
        set(value) { field = value.coerceIn(0.1f, 1.0f) }

    private fun parametry(): android.os.Bundle = android.os.Bundle().apply {
        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume)
    }

    fun changeVolume(nova: Float): Float {
        volume = nova
        if (mluvi && chunks.isNotEmpty()) {
            try { tts?.stop() } catch (_: Exception) {}
            val i = current.coerceIn(0, chunks.lastIndex)
            speakFrom(i, offset.coerceIn(0, chunks[i].length))
        }
        return volume
    }

    @Volatile var rate: Float = 1.0f
        set(value) {
            field = value.coerceIn(RATE_MIN, RATE_MAX)
            try { tts?.setSpeechRate(field) } catch (_: Exception) {}
        }

    @Volatile var voiceName: String? = null
        set(value) {
            field = value?.ifBlank { null }
            applyVoice()
        }

    init {
        val init = TextToSpeech.OnInitListener { code ->
            if (code == TextToSpeech.SUCCESS) {
                selectCzechVoice()
                try { tts?.setSpeechRate(rate) } catch (_: Exception) {}
                ready = true
                pending?.let { p -> pending = null; speakSections(p) }
            } else {
                status = "Předčítání v tomhle telefonu není dostupné"

                pending = null
                mluvi = false
                main.post { onSpeaking(false) }
            }
        }

        tts = if (enginePkg.isBlank()) TextToSpeech(context.applicationContext, init)
        else TextToSpeech(context.applicationContext, init, enginePkg)
        try { tts?.setAudioAttributes(atributy) } catch (_: Exception) {}

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                vezmiZvuk()
                indexZId(utteranceId)?.let { current = it }
                offset = zacatekZId(utteranceId)
                mluvi = true
                main.post { onSpeaking(true) }
                hlasPozici(utteranceId, 0, 0)
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                indexZId(utteranceId)?.let { current = it }
                offset = zacatekZId(utteranceId) + start
                hlasPozici(utteranceId, start, end)
            }

            override fun onDone(utteranceId: String?) {

                if (utteranceId != null && utteranceId == posledniId) {
                    mluvi = false
                    pustZvuk()
                    main.post { onSpeaking(false) }
                }
            }

            @Deprecated("povinne v UtteranceProgressListener")
            override fun onError(utteranceId: String?) {
                mluvi = false
                pustZvuk()
                main.post { onSpeaking(false) }
            }
        })
    }

    private fun selectCzechVoice() {
        val t = tts ?: return
        status = when (t.setLanguage(Locale("cs", "CZ"))) {
            TextToSpeech.LANG_MISSING_DATA ->
                "Chybí česká data hlasu – doinstaluj je v Nastavení → Usnadnění → Převod textu na řeč"
            TextToSpeech.LANG_NOT_SUPPORTED -> {
                t.language = Locale.getDefault()
                "Čeština v TTS chybí, čtu výchozím jazykem telefonu"
            }
            else -> null
        }
        applyVoice()
    }

    private fun applyVoice() {
        val t = tts ?: return
        try {
            val vsechny = t.voices.orEmpty().filter { it.locale?.language == "cs" && !chybi(it) }
            val chtenty = voiceName?.let { jmeno -> vsechny.firstOrNull { it.name == jmeno } }
            val vybrany = chtenty ?: vsechny.firstOrNull { !it.isNetworkConnectionRequired } ?: vsechny.firstOrNull()
            if (vybrany != null) t.voice = vybrany
        } catch (_: Exception) {

        }
    }

    private fun chybi(v: android.speech.tts.Voice): Boolean =
        v.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)

    fun czechVoices(): List<VoiceOption> = try {
        tts?.voices.orEmpty()
            .filter { it.locale?.language == "cs" && !chybi(it) }
            .sortedWith(compareByDescending<android.speech.tts.Voice> { it.quality }.thenBy { it.name })
            .mapIndexed { i, v ->
                VoiceOption(
                    name = v.name,
                    label = "Hlas ${i + 1}",
                    network = v.isNetworkConnectionRequired,
                    quality = v.quality,
                    speaker = v.name.substringBefore('#').removeSuffix("-local").removeSuffix("-network")
                )
            }
    } catch (_: Exception) {
        emptyList()
    }

    fun engines(): List<EngineOption> = try {
        tts?.engines.orEmpty().map { EngineOption(it.name, it.label ?: it.name) }
    } catch (_: Exception) {
        emptyList()
    }

    val engine: String? get() = try { tts?.defaultEngine } catch (_: Exception) { null }

    fun speak(text: String) = speakSections(listOf(text))

    fun speakSections(parts: List<String>) {
        val casti = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (casti.isEmpty()) { status = "Není co číst"; return }
        val t = tts
        if (!ready || t == null) {

            pending = casti
            sekce = casti.indices.toList()
            pripravCasti(casti)
            mluvi = true
            onSpeaking(true)
            return
        }

        val max = (TextToSpeech.getMaxSpeechInputLength() - 1).coerceAtLeast(200).coerceAtMost(320)
        val vse = ArrayList<String>()
        val zacatky = ArrayList<Int>(casti.size)
        for (c in casti) {

            zacatky.add(vse.size)
            vse.addAll(chunk(c, max))
        }
        sekce = zacatky
        pripravCasti(vse)
        current = 0
        offset = 0
        mluvi = true
        onSpeaking(true)
        speakFrom(0)
    }

    val sectionCount: Int get() = sekce.size

    val sectionIndex: Int get() {
        val s = sekce
        if (s.isEmpty()) return 0
        var i = 0
        for ((k, zacatek) in s.withIndex()) if (current >= zacatek) i = k
        return i
    }

    fun nextSection(): Boolean = jumpSection(sectionIndex + 1)

    fun prevSection(): Boolean = jumpSection(sectionIndex - 1)

    private fun jumpSection(i: Int): Boolean {
        val s = sekce
        if (i < 0 || i >= s.size) return false
        try { tts?.stop() } catch (_: Exception) {}
        current = s[i]
        offset = 0
        speakFrom(s[i])
        return true
    }

    private fun speakFrom(from: Int, startChar: Int = 0) {
        val t = tts ?: return
        try { t.setSpeechRate(rate) } catch (_: Exception) {}

        val kusy = ArrayList<Triple<Int, Int, String>>()
        for (i in from until chunks.size) {
            val base = if (i == from) startChar.coerceIn(0, chunks[i].length) else 0
            val text = if (base > 0) chunks[i].substring(base) else chunks[i]
            if (text.isBlank()) continue
            kusy.add(Triple(i, base, text))
        }
        if (kusy.isEmpty()) {
            mluvi = false
            main.post { onSpeaking(false) }
            return
        }
        kusy.forEachIndexed { poradi, (i, base, text) ->
            val mode = if (poradi == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val id = "cast-$i-$base" + if (poradi == kusy.lastIndex) "-konec" else ""
            if (poradi == kusy.lastIndex) posledniId = id
            t.speak(text, mode, parametry(), id)
        }
    }

    fun addSection(text: String): Boolean {
        val novy = text.trim()
        if (novy.isEmpty()) return false
        val t = tts

        if (!ready || t == null) {
            pending = (pending.orEmpty()) + novy
            return true
        }

        if (!mluvi || chunks.isEmpty()) {
            speakSections(listOf(novy))
            return true
        }
        val max = (TextToSpeech.getMaxSpeechInputLength() - 1).coerceAtLeast(200).coerceAtMost(320)
        val nove = chunk(novy, max)
        if (nove.isEmpty()) return false
        val zacatek = chunks.size
        sekce = sekce + zacatek
        pripravCasti(chunks + nove)

        nove.forEachIndexed { k, kus ->
            val id = "cast-${zacatek + k}-0" + if (k == nove.lastIndex) "-konec" else ""
            if (k == nove.lastIndex) posledniId = id
            t.speak(kus, TextToSpeech.QUEUE_ADD, parametry(), id)
        }
        return true
    }

    private fun hlasPozici(utteranceId: String?, start: Int, end: Int) {
        val i = indexZId(utteranceId) ?: return
        val zaklad = (prefixy.getOrNull(i) ?: return) + zacatekZId(utteranceId)
        main.post { onProgress(zaklad + start, zaklad + end) }
    }

    private fun pripravCasti(casti: List<String>) {
        chunks = casti
        val sb = StringBuilder()
        val pref = ArrayList<Int>(casti.size)
        for (c in casti) {
            if (sb.isNotEmpty()) sb.append(' ')
            pref.add(sb.length)
            sb.append(c)
        }
        prefixy = pref
        textCely = sb.toString()
    }

    private fun indexZId(id: String?): Int? =
        id?.split('-')?.getOrNull(1)?.toIntOrNull()

    private fun zacatekZId(id: String?): Int =
        id?.split('-')?.getOrNull(2)?.toIntOrNull() ?: 0

    fun changeRate(novy: Float): Float {
        rate = novy
        if (mluvi && chunks.isNotEmpty()) {
            try { tts?.stop() } catch (_: Exception) {}
            val i = current.coerceIn(0, chunks.lastIndex)

            speakFrom(i, offset.coerceIn(0, chunks[i].length))
        }
        return rate
    }

    fun preview(text: String = "Takhle budu předčítat, co Claude udělal.") {
        sekce = listOf(0)
        pripravCasti(listOf(text))
        current = 0
        offset = 0
        mluvi = true
        onSpeaking(true)
        speakFrom(0)
    }

    private fun chunk(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text)
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        for (s in text.split(Regex("(?<=[.!?:;])\\s+"))) {
            if (sb.isNotEmpty() && sb.length + s.length + 1 > max) { out.add(sb.toString()); sb.setLength(0) }
            if (s.length > max) {

                s.chunked(max).forEach { out.add(it) }
            } else {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(s)
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    fun stop() {
        try { tts?.stop() } catch (_: Exception) {}
        pustZvuk()
        mluvi = false
        onSpeaking(false)
    }

    fun shutdown() {
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        pustZvuk()
        tts = null
        ready = false
        mluvi = false
    }

    companion object {
        const val RATE_MIN = 0.5f
        const val RATE_MAX = 3.0f

        val KROKY = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f)

        fun popisTempa(r: Float): String {
            val s = if (r % 1f == 0f) r.toInt().toString() else r.toString().trimEnd('0').trimEnd('.')
            return s.replace('.', ',') + "×"
        }
    }
}
