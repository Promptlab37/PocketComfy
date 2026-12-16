package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

const val MAX_SPEAKERS = 9
const val MAX_LINES = 3

const val MAX_REPLIK_FILMU = 40

const val VLASTNI_ZVUK = "vlastni"

private const val PAUSE_SECONDS = 0.6f

private const val TAIL_SECONDS = 0.8f

sealed interface VoiceSource {

    val klic: String

    @Immutable
    data class Library(val voiceId: String, val voiceName: String) : VoiceSource {
        override val klic: String get() = "lib:$voiceId"
    }

    @Immutable
    data class Sample(val file: File, val label: String) : VoiceSource {
        override val klic: String get() = "sample:${file.name}"
    }
}

enum class VoiceStatus { NONE, RUNNING, READY, FAILED }

@Immutable
data class RefModPostava(
    val nazev: String,
    val stitek: String,
    val vzhled: String = "",

    val jeVideo: Boolean = true,
) {
    companion object {

        fun platnyNazev(n: String): Boolean =
            Regex("""^[A-Za-z0-9_\-. ]{1,64}(/[A-Za-z0-9_\-. ]{1,64}){0,3}$""").matches(n) && n.split('/').none { it == ".." || it == "." }
    }
}

fun refModyZJson(json: String): List<RefModPostava> = runCatching {
    val a = org.json.JSONObject(json).optJSONArray("items") ?: return@runCatching emptyList()
    (0 until a.length()).mapNotNull { i ->
        val o = a.optJSONObject(i) ?: return@mapNotNull null
        val v = o.optJSONObject("visual") ?: return@mapNotNull null
        val soubor = v.optString("file")
        if (!RefModPostava.platnyNazev(soubor)) return@mapNotNull null
        RefModPostava(
            nazev = soubor,
            stitek = o.optString("subject_name").ifBlank { o.optString("label") }.ifBlank { soubor.substringAfterLast('/') },
            vzhled = o.optString("appearance").replace(Regex("""\s+"""), " ").trim().take(600),
            jeVideo = v.optString("kind") != "image",
        )
    }.sortedBy { it.stitek.lowercase() }
}.getOrDefault(emptyList())

@Immutable
data class Speaker(
    val key: Int,
    val image: File? = null,
    val thumb: Nahled? = null,

    val look: String = "",
    val voice: VoiceSource? = null,

    val refmod: RefModPostava? = null,
) {

    val maPodobu: Boolean get() = refmod != null || image != null
}

@Immutable
data class Line(
    val key: Int,

    val speakerKey: Int,
    val text: String = "",

    val audio: File? = null,
    val status: VoiceStatus = VoiceStatus.NONE,
    val progress: Float = 0f,
    val error: String = "",

    val spokenText: String = "",

    val audioSeconds: Float = 0f,

    val spokenVoice: String = "",

    val pokus: Int = 0,

    val podani: String = "",

    val spokenPodani: String = "",
) {

    val voiceCurrent: Boolean
        get() = audio != null && audio.exists() && spokenText == text.trim()
}

@Immutable
data class TalkScene(
    val speakers: List<Speaker> = listOf(Speaker(key = 1)),
    val lines: List<Line> = listOf(Line(key = 1, speakerKey = 1)),

    val sceneNote: String = "",

    val prompt: String = "",
    val promptEdited: Boolean = false,

    val prostredi: File? = null,
    val prostrediThumb: Nahled? = null,

    val preklady: Map<String, String> = emptyMap(),

    val kamera: TalkKamera = TalkKamera.STATICKA,
) {

    val withImage: List<Speaker> get() = speakers.filter { it.refmod == null && it.image != null }

    val sRefModem: List<Speaker> get() = speakers.filter { it.refmod != null }

    val viditelne: List<Speaker> get() = speakers.filter { it.maPodobu }

    val voiced: List<Line> get() = lines.filter { hlasPlati(it) }

    fun lzePrehrat(line: Line): Boolean = hlasPlati(line) && line.audio != null
    fun lzeNamluvit(line: Line): Boolean = speakerOf(line)?.voice != null

    fun hlasPlati(line: Line): Boolean {
        if (!line.voiceCurrent) return false
        if (line.spokenPodani != line.podani) return false
        val hlas = line.spokenVoice
        return hlas.isEmpty() || hlas == VLASTNI_ZVUK || hlas == speakerOf(line)?.voice?.klic
    }

    val written: List<Line> get() = lines.filter { it.text.isNotBlank() }

    val canAddSpeaker: Boolean get() = speakers.size < MAX_SPEAKERS
    val canAddLine: Boolean get() = lines.size < MAX_LINES

    val canAddLineFilmu: Boolean get() = lines.size < MAX_REPLIK_FILMU

    fun speakerOf(line: Line): Speaker? = speakers.firstOrNull { it.key == line.speakerKey }

    val neededSeconds: Int?
        get() {
            val parts = voiced.map { it.audioSeconds }.filter { it > 0f }
            if (parts.isEmpty()) return null
            val total = parts.sum() + PAUSE_SECONDS * (parts.size - 1) + TAIL_SECONDS
            return kotlin.math.ceil(total).toInt().coerceIn(MIN_SECONDS, MAX_SECONDS)
        }

    fun fitsInto(seconds: Int): Boolean = (neededSeconds ?: 0) <= seconds
}

private fun casovaZnacka(seconds: Float): String {
    val celkem = seconds.coerceAtLeast(0f)
    val minuty = (celkem / 60).toInt()
    val zbytek = celkem - minuty * 60
    return "%02d:%06.3f".format(java.util.Locale.US, minuty, zbytek)
}

fun composePrompt(scene: TalkScene): String {

    val pictures = scene.viditelne
    val voiced = scene.voiced
    if (pictures.isEmpty()) return ""

    val subjectOf = pictures.withIndex().associate { (i, s) -> s.key to i + 1 }
    val fotkaOf = scene.withImage.withIndex().associate { (i, s) -> s.key to i + 1 }

    val refVideo = scene.sRefModem.filter { it.refmod?.jeVideo == true }
    val refObr = scene.sRefModem.filter { it.refmod?.jeVideo == false }
    val refModOf = refVideo.withIndex().associate { (i, s) -> s.key to "<Video ${i + 1}>" } +
        refObr.withIndex().associate { (i, s) -> s.key to "<Picture ${fotkaOf.size + i + 1}>" }
    fun reference(s: Speaker): String = refModOf[s.key] ?: "<Picture ${fotkaOf.getValue(s.key)}>"
    val audioOf = voiced.withIndex().associate { (i, l) -> l.key to i + 1 }

    val definitions = buildString {
        pictures.forEach { s ->
            val n = subjectOf.getValue(s.key)
            val look = s.look.trim().ifBlank { s.refmod?.vzhled?.trim().orEmpty() }.ifBlank { "the person" }
            appendLine(
                "<Subject $n> (S$n) is $look from ${reference(s)}, preserving face, " +
                    "hairstyle, clothing and jewelry."
            )
        }
        voiced.forEach { line ->
            val a = audioOf.getValue(line.key)
            val n = subjectOf[line.speakerKey] ?: return@forEach
            appendLine("<Audio $a> is the voice-timbre reference for <Subject $n> (S$n).")
        }
    }.trimEnd()

    val kdo = pictures.joinToString(" and ") { "<Subject ${subjectOf.getValue(it.key)}>" }
    val summary = buildString {
        append("[reference generation")
        if (voiced.isNotEmpty()) append(" + audio reference")
        append("] The target video shows $kdo in one continuous live-action scene. ")
        append(if (scene.sRefModem.isEmpty()) "Identity comes from the reference pictures" else "Identity comes from the references")
        if (voiced.isNotEmpty()) {
            append(" and the voice timbre of each spoken line from its audio reference")
        }
        append("; the characters speak exactly the lines written below.")
    }

    val retention = buildString {
        pictures.forEach { s ->
            val n = subjectOf.getValue(s.key)
            appendLine(
                "<Subject $n>: fully_preserved - identity, face, hairstyle and clothing " +
                    "stay consistent for the whole video."
            )
        }
        voiced.forEach { line ->
            val a = audioOf.getValue(line.key)
            val n = subjectOf[line.speakerKey] ?: return@forEach
            appendLine(
                "<Audio $a>: reference - guides the voice timbre and delivery of " +
                    "<Subject $n> (S$n) without copying the original recording."
            )
        }
    }.trimEnd()

    val action = StringBuilder()
    var first = true
    var at = 0f
    scene.written.forEach { line ->
        val n = subjectOf[line.speakerKey] ?: return@forEach
        val audioNumber = audioOf[line.key]
        val cas = if (line.audioSeconds > 0f || at > 0f) "At ${casovaZnacka(at)}, " else ""
        val lead = if (first) "[Shot 1] Live-action, cinematic. $cas<Subject $n> (S$n)"
        else "$cas<Subject $n> (S$n)"
        val verb = if (first) "looks into the camera and says" else "answers"
        if (audioNumber != null) {
            action.append("$lead $verb, heard in <Audio $audioNumber>: <d>[Czech] ${line.text.trim()}</d>\n")
        } else {
            action.append("$lead $verb: <d>[Czech] ${line.text.trim()}</d>\n")
        }
        if (line.audioSeconds > 0f) at += line.audioSeconds + PAUSE_SECONDS
        first = false
    }

    pictures.filter { s -> scene.written.none { it.speakerKey == s.key } }.forEach { s ->
        action.append("<Subject ${subjectOf.getValue(s.key)}> is present in the shot.\n")
    }
    scene.sceneNote.trim().takeIf { it.isNotEmpty() }?.let { action.append(it).append("\n") }
    if (voiced.isNotEmpty()) {
        action.append(
            "After the last spoken line the characters remain silent and simply " +
                "hold the scene until the end of the video.\n"
        )
    }

    val soundscape = if (voiced.isEmpty())
        "Natural room tone."
    else
        "Clear spoken dialogue, natural room tone, no background music. " +
            "Nobody speaks except the lines written above: no additional, improvised " +
            "or background dialogue. After the last line the characters stop talking " +
            "and only quiet room tone remains until the end."

    return buildString {
        append("subject_definitions:\n").append(definitions).append("\n\n")
        append("summary:\n").append(summary).append("\n\n")
        append("retention_analysis:\n").append(retention).append("\n\n")
        append("detailed_description:\n").append(action.toString().trimEnd()).append("\n\n")
        append("overall_soundscape:\n").append(soundscape).append("\n\n")

        append("non_diegetic_music:\nN/A")
    }
}
