package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.DialogAio
import cz.promptlab.h3video.beh.PredkrokyHlasu
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.higgs.HiggsClient
import cz.promptlab.h3video.higgs.HiggsLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

class NamlouvaniHiggs(
    private val higgsUrl: String,
    private val stahni: suspend (jmeno: String, cil: File) -> Unit,
) : DialogAio.Namlouvani {

    override suspend fun namluv(text: String, hlas: VoiceSource, podani: String, pokus: Int, cil: File) {
        val k = HiggsClient(higgsUrl)
        zajisti(k)
        val vzorek = (hlas as? VoiceSource.Sample)?.let { s ->
            val jmeno = Spolecne.fotka(s.file.path.replace(File.separatorChar, '/'))
            File.createTempFile("vzorek_", "." + jmeno.substringAfterLast('.', "wav")).also { stahni(jmeno, it) }
        }
        try {
            withContext(Dispatchers.IO) {
                PredkrokyHlasu.higgs(
                    k, text, (hlas as? VoiceSource.Library)?.voiceId, vzorek, klicHlasu = hlas.klic, pokus = pokus,
                    cil = cil, podani = podani,
                )
            }
        } catch (e: IllegalStateException) {
            throw ComfyException("higgs", e.message ?: "Namluvení se nepovedlo.")
        } finally {
            vzorek?.delete()
        }
    }

    private suspend fun zajisti(k: HiggsClient) {
        if (withContext(Dispatchers.IO) { runCatching { k.modelReady() }.getOrDefault(false) }) return
        withContext(Dispatchers.IO) { runCatching { HiggsLauncher(higgsUrl).start() } }
        repeat(150) {
            delay(2_000)
            if (withContext(Dispatchers.IO) { runCatching { k.modelReady() }.getOrDefault(false) }) return
        }
        throw ComfyException("higgs", "Higgs se na počítači nepodařilo spustit. Zkus to znovu, případně PocketComfy na počítači restartuj.")
    }
}
