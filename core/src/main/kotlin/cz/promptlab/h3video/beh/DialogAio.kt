package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.Line
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.t
import java.io.File

object DialogAio {

    fun interface Namlouvani {
        suspend fun namluv(text: String, hlas: VoiceSource, podani: String, pokus: Int, cil: File)
    }

    fun potrebneSekundy(s: AioScene): Float? = if (!s.sDialogem) null else s.dialog.neededSeconds?.toFloat()

    fun sDelkou(s: AioScene): AioScene = potrebneSekundy(s)?.takeIf { it != s.seconds }?.let { s.copy(seconds = it) } ?: s

    class Pripraveno(val scena: AioScene, val zvuky: List<String>, val docasne: List<File>)

    suspend fun priprav(
        s: AioScene,
        slozka: File,
        stahni: suspend (jmeno: String, cil: File) -> Unit,
        nahraj: suspend (File) -> String,
        namluv: Namlouvani?,
        hlas: (String) -> Unit = {},
    ): Pripraveno {
        if (!s.sDialogem) return Pripraveno(s, emptyList(), emptyList())
        slozka.mkdirs()
        val docasne = ArrayList<File>()
        val jmena = HashMap<String, String>()
        val d = s.dialog
        val psane = s.repliky.filter { it.text.isNotBlank() }
        val nove = s.repliky.map { line ->
            if (line.text.isBlank()) return@map line
            val text = line.text.trim()
            val zvuk = line.audio
            if (zvuk != null) {
                val jmeno = zvuk.path.replace(File.separatorChar, '/')
                val mistni = File(slozka, "r${line.key}_" + jmeno.substringAfterLast('/'))
                stahni(jmeno, mistni)
                docasne += mistni
                jmena[mistni.absolutePath] = jmeno
                val sekundy = line.audioSeconds.takeIf { it > 0f } ?: (wavSekundy(mistni)?.toFloat() ?: 0f)

                return@map line.copy(
                    audio = mistni, audioSeconds = sekundy,
                    spokenText = line.spokenText.ifBlank { text },
                    spokenPodani = if (line.spokenText.isBlank()) line.podani else line.spokenPodani,
                )
            }
            val zdroj = d.speakerOf(line)?.voice ?: throw ComfyException(
                "aio hlas", t("Replika „%s“: reference nemá vybraný hlas.").format(text.take(40)),
            )
            val n = namluv ?: throw ComfyException("aio hlas", t("Namluv repliku „%s“.").format(text.take(40)))
            hlas(t("Namlouvám repliku %d ze %d").format(psane.indexOf(line) + 1, psane.size))
            val cil = File(slozka, "replika_${line.key}.wav")
            n.namluv(text, zdroj, line.podani, line.pokus, cil)
            docasne += cil
            jmena[cil.absolutePath] = nahraj(cil)
            line.copy(
                audio = cil, audioSeconds = wavSekundy(cil)?.toFloat() ?: 0f, spokenText = text,
                spokenVoice = zdroj.klic, spokenPodani = line.podani,
            )
        }
        val scena = sDelkou(s.copy(repliky = nove))
        val zvuky = scena.dialog.voiced.mapNotNull { l -> l.audio?.let { jmena[it.absolutePath] } }
        return Pripraveno(scena, zvuky, docasne)
    }

    fun wavSekundy(f: File): Double? {
        val b = runCatching { f.readBytes() }.getOrNull() ?: return null
        if (b.size < 44 || String(b, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        fun le32(i: Int) = (b[i].toLong() and 0xff) or ((b[i + 1].toLong() and 0xff) shl 8) or
            ((b[i + 2].toLong() and 0xff) shl 16) or ((b[i + 3].toLong() and 0xff) shl 24)
        var i = 12
        var bajtuZaSek = 0L
        while (i + 8 <= b.size) {
            val id = String(b, i, 4, Charsets.US_ASCII)
            val delka = le32(i + 4)
            if (id == "fmt ") bajtuZaSek = le32(i + 8 + 8)
            if (id == "data") return if (bajtuZaSek > 0) delka.toDouble() / bajtuZaSek else null
            i += 8 + delka.toInt() + (delka.toInt() and 1)
        }
        return null
    }
}
