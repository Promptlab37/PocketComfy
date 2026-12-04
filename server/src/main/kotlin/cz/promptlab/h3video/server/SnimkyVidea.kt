package cz.promptlab.h3video.server

import java.io.File
import java.util.concurrent.TimeUnit

object SnimkyVidea {
    private val program: String get() = System.getenv("FFMPEG")?.takeIf { it.isNotBlank() } ?: "ffmpeg"

    fun konecAZacatek(video: File): Pair<ByteArray?, ByteArray?> = snimek(video, posledni = true) to snimek(video, posledni = false)

    fun snimek(video: File, posledni: Boolean): ByteArray? = runCatching {
        val ven = File.createTempFile("snimek_", ".png")
        try {
            val prikaz = if (posledni) listOf(program, "-v", "error", "-y", "-sseof", "-0.3", "-i", video.absolutePath,
                "-update", "1", "-frames:v", "1000", ven.absolutePath)
            else listOf(program, "-v", "error", "-y", "-i", video.absolutePath, "-frames:v", "1", ven.absolutePath)
            val p = ProcessBuilder(prikaz).redirectErrorStream(true).start()
            p.inputStream.bufferedReader().use { it.readText() }
            if (!p.waitFor(120, TimeUnit.SECONDS)) { p.destroy(); return null }
            if (p.exitValue() != 0 || ven.length() == 0L) null else ven.readBytes()
        } finally {
            ven.delete()
        }
    }.getOrNull()
}
