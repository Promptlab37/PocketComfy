package cz.promptlab.h3video.util

import android.content.Context
import android.os.Looper
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Texty jádra z res/raw. Systémové prompty vylepšovačů Qwen-Image 2.1 a MiniMax H3 Image mají licence,
 * které nedovolují je přibalit do aplikace; aplikace si je proto při prvním použití stáhne z oficiálního
 * zdroje autorů a uloží do svých souborů v telefonu.
 */
class ZdrojeAndroid(ctx: Context) : Zdroje {
    private val app = ctx.applicationContext
    private val cache = HashMap<String, String>()
    private val slozka = File(app.filesDir, "oficialni_prompty")

    override fun text(nazev: String): String = synchronized(cache) {
        cache.getOrPut(nazev) {
            if (nazev in STAHOVANE) stazeny(nazev)
            else {
                val id = app.resources.getIdentifier(nazev, "raw", app.packageName)
                check(id != 0) { "Chybí zdroj res/raw/$nazev." }
                app.resources.openRawResource(id).bufferedReader().use { it.readText() }
            }
        }
    }

    private fun stazeny(nazev: String): String {
        val soubor = File(slozka, nazev)
        if (soubor.isFile && soubor.length() > 0) return soubor.readText()
        val text = if (Looper.myLooper() == Looper.getMainLooper()) {
            val ex = Executors.newSingleThreadExecutor()
            try { ex.submit<String> { stahni(nazev) }.get(60, TimeUnit.SECONDS) } finally { ex.shutdown() }
        } else stahni(nazev)
        slozka.mkdirs()
        val docasny = File(slozka, "$nazev.novy")
        docasny.writeText(text)
        docasny.renameTo(soubor)
        return text
    }

    private fun stahni(nazev: String): String = try {
        when (nazev) {
            "qwen21_pe_system_t2i" -> nacti("$QWEN/system_prompt_t2i.txt")
            "qwen21_pe_system_i2i" -> nacti("$QWEN/system_prompt_edit.txt")
            "h3image_pe_prompty" -> {
                val system = nacti("$MINIMAX/t2i/system_prompt.txt").trim()
                val t2i = nacti("$MINIMAX/t2i/task_prompt.txt").replace("input_text: {}", "input_text: {input text}")
                val edit = nacti("$MINIMAX/edit/task_prompt.txt").trimEnd('\n') + "\nUser input: {input text}\noutput_text:\n"
                JSONObject()
                    .put("t2i_system", system).put("t2i_sablona", t2i)
                    .put("edit_system", system).put("edit_sablona", edit)
                    .toString()
            }
            else -> error(nazev)
        }
    } catch (e: Exception) {
        throw IllegalStateException(
            "Nepodařilo se stáhnout oficiální pokyny vylepšovače ($nazev). Zkontroluj připojení k internetu a zkus to znovu.", e,
        )
    }

    private fun nacti(adresa: String): String {
        val c = URL(adresa).openConnection() as HttpURLConnection
        c.connectTimeout = 20_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            val text = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            check(text.isNotBlank()) { "prázdný soubor" }
            return text
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val QWEN = "https://raw.githubusercontent.com/QwenLM/Qwen-Image-2.1/main/prompt_rewrite/prompts"
        private const val MINIMAX = "https://huggingface.co/MiniMaxAI/MiniMax-H3-Image-PE/resolve/main/prompt"
        private val STAHOVANE = setOf("qwen21_pe_system_t2i", "qwen21_pe_system_i2i", "h3image_pe_prompty")

        fun nainstaluj(ctx: Context) {
            ZdrojeRegistr.zdroje = ZdrojeAndroid(ctx)
        }
    }
}
