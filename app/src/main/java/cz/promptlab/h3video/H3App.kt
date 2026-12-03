package cz.promptlab.h3video

import android.app.Application
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import cz.promptlab.h3video.engine.GenerationEngine
import cz.promptlab.h3video.engine.GenerationService
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class H3App : Application() {
    override fun onCreate() {
        super.onCreate()

        runCatching { recordCrashes() }

        runCatching { cz.promptlab.h3video.util.ZdrojeAndroid.nainstaluj(this) }

        runCatching {
            cz.promptlab.h3video.data.JazykCompose.nainstaluj()
            cz.promptlab.h3video.data.Jazyk.init(
                cz.promptlab.h3video.data.AppSettings(this).jazyk
            )
        }
        runCatching { GenerationService.ensureChannels(this) }
        runCatching { GenerationEngine.init(this) }

        runCatching { cz.promptlab.h3video.engine.RunQueue.init() }

        runCatching { cz.promptlab.h3video.update.UpdateWorker.naplanuj(this) }
    }

    private fun recordCrashes() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val text = runCatching {
                val stamp = SimpleDateFormat("d. M. yyyy HH:mm:ss", Locale("cs")).format(Date())
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }
                "$stamp · verze ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} " +
                    "(SDK ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL} · " +
                    "vlákno ${thread.name}\n\n$trace"
            }.getOrElse { error.toString() }

            runCatching { File(filesDir, CRASH_FILE).writeText(text) }

            runCatching { writeToDownloads(bezAdres(text)) }

            previous?.uncaughtException(thread, error)
        }
    }

    private fun bezAdres(text: String): String =
        text.replace(Regex("""https?://[^\s"'<>]+"""), "<server>")

    private fun writeToDownloads(text: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, DOWNLOAD_FILE)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        }
        val resolver = contentResolver

        runCatching {
            resolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${MediaStore.Downloads.DISPLAY_NAME} = ?", arrayOf(DOWNLOAD_FILE)
            )
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
    }

    companion object {
        private const val CRASH_FILE = "posledni_pad.txt"
        const val DOWNLOAD_FILE = "H3Video_pad.txt"

        fun lastCrash(app: Application): String? =
            File(app.filesDir, CRASH_FILE).takeIf { it.exists() }?.readText()?.ifBlank { null }

        fun clearLastCrash(app: Application) {
            runCatching { File(app.filesDir, CRASH_FILE).delete() }
        }
    }
}
