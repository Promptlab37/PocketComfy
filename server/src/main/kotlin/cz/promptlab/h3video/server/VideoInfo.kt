package cz.promptlab.h3video.server

import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class VideoInfo(
    val sirka: Int, val vyska: Int, val fps: Double, val snimku: Int, val sekundy: Double,

    val maZvuk: Boolean = true,
) {

    fun json(): JSONObject = JSONObject().put("sirka", sirka).put("vyska", vyska).put("fps", fps)
        .put("snimku", snimku).put("sekundy", sekundy).put("maZvuk", maZvuk)

    companion object {
        private val program: String get() = System.getenv("FFPROBE")?.takeIf { it.isNotBlank() } ?: "ffprobe"

        fun zmer(f: File): VideoInfo? = runCatching {

            val p = ProcessBuilder(program, "-v", "error", "-count_packets",
                "-show_entries", "stream=codec_type,width,height,r_frame_rate,nb_read_packets:format=duration",
                "-of", "json", f.absolutePath).redirectErrorStream(false).start()
            val text = p.inputStream.bufferedReader().use { it.readText() }
            if (!p.waitFor(60, TimeUnit.SECONDS)) { p.destroy(); return null }
            if (p.exitValue() != 0) return null
            zJsonu(JSONObject(text))
        }.getOrNull()

        fun zJsonu(j: JSONObject): VideoInfo? {
            val stopy = j.optJSONArray("streams")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()

            val sDruhem = stopy.any { it.has("codec_type") }
            val s = (if (sDruhem) stopy.firstOrNull { it.optString("codec_type") == "video" } else stopy.firstOrNull()) ?: return null
            val maZvuk = !sDruhem || stopy.any { it.optString("codec_type") == "audio" }
            val fps = s.optString("r_frame_rate").split('/').let { c ->
                val a = c.getOrNull(0)?.toDoubleOrNull() ?: return null
                val b = c.getOrNull(1)?.toDoubleOrNull() ?: 1.0
                if (b == 0.0) return null else a / b
            }
            val sekundy = j.optJSONObject("format")?.optString("duration")?.toDoubleOrNull() ?: 0.0
            val snimku = s.optString("nb_read_packets").toIntOrNull() ?: Math.round(sekundy * fps).toInt()
            return VideoInfo(s.optInt("width"), s.optInt("height"), fps, snimku, sekundy, maZvuk)
        }
    }
}
