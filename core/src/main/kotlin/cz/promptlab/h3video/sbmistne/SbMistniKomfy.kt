package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.comfy.ChybyComfy
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.data.t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

class SbMistniHlidka(zacatek: Long) {
    private var odpovedelV = zacatek
    private var kresliOd = 0L

    fun odpovedel(ted: Long, kresli: Boolean) {
        odpovedelV = ted
        if (!kresli) kresliOd = 0L else if (kresliOd == 0L) kresliOd = ted
    }

    fun stav(ted: Long): String? {
        val ticho = ted - odpovedelV
        if (ticho > BEZ_ODPOVEDI_MS) throw SbMistniChyba(
            t("Počítač už pět minut neodpovídá. Zkontroluj, že běží a je připojený; rozdělané kreslení na něm mohlo doběhnout — zkus to znovu."))
        if (kresliOd != 0L && ted - kresliOd > STROP_MS) throw SbMistniChyba(
            t("Kreslení trvá přes čtvrt hodiny, což není normální, proto jsem ho ukončila. Zkus to znovu."))
        return if (ticho > TICHO_MS) t("Počítač neodpovídá, zkouším to dál…") else null
    }

    companion object {
        const val TICHO_MS = 20_000L
        const val BEZ_ODPOVEDI_MS = 5 * 60_000L
        const val STROP_MS = 15 * 60_000L
    }
}

abstract class SbMistniKomfy(
    private val client: ComfyClient,
    private val clientId: String = "sbmistne-" + UUID.randomUUID(),
    private val extraData: JSONObject? = null,
    private val poslano: (String) -> Unit = {},
    private val stazeno: (Triple<String, String, String>) -> Unit = {},
    private val poznamka: (String?) -> Unit = {},
) : SbMistniKresleni {

    override suspend fun nahraj(png: ByteArray, jmeno: String): String = withContext(Dispatchers.IO) {
        opakuj { client.uploadImage(png, jmeno) }
    }

    private suspend fun <T> opakuj(pokusu: Int = 4, akce: () -> T): T {
        var posledni: Exception? = null
        repeat(pokusu) { k ->
            try { return akce() } catch (e: java.io.IOException) { posledni = e }
            delay(2000L * (k + 1))
        }
        throw SbMistniChyba(t("Počítač neodpověděl (%s). Zkontroluj spojení a zkus to znovu.").format(posledni?.javaClass?.simpleName ?: "?"), posledni)
    }

    override suspend fun nakresli(graf: JSONObject, uloha: SbMistniUloha, postup: (Float) -> Unit): ByteArray {

        val pid = uloha.id ?: UUID.randomUUID().toString().lowercase()
        poslano(pid)
        if (uloha.id == null) {

            withContext(Dispatchers.IO) {
                try {
                    client.queuePrompt(graf, clientId, pid, extraData)
                } catch (e: java.io.IOException) {
                    delay(3000)
                    if (client.promptKnown(pid) != true) opakuj { client.queuePrompt(graf, clientId, pid, extraData) }
                }
            }
            uloha.zalozena(pid)
        }
        suspend fun zrusNaPocitaci() = withContext(NonCancellable + Dispatchers.IO) {
            runCatching { client.deleteFromQueue(pid) }
            runCatching { client.interrupt(pid) }
        }
        try {
            var neznama = 0
            var bezObrazku = 0
            val hlidka = SbMistniHlidka(System.currentTimeMillis())
            while (true) {
                val h = withContext(Dispatchers.IO) { client.history(pid) }
                if (h != null) {
                    hlidka.odpovedel(System.currentTimeMillis(), kresli = true)
                    val st = h.optJSONObject("status")
                    if (st?.optString("status_str") == "error") throw SbMistniChyba(
                        ChybyComfy.zeStavu(st) ?: t("ComfyUI ohlásilo chybu při kreslení."))
                    val obrazek = vystup(h)
                    if (obrazek != null) return withContext(Dispatchers.IO) { stahni(obrazek) }.also { stazeno(obrazek) }

                    if (++bezObrazku >= 3) throw SbMistniChyba(t("Kreslení na počítači doběhlo, ale žádný obrázek neuložilo. Zkus to znovu."))
                } else {
                    val pred = withContext(Dispatchers.IO) { client.queuePosition(pid) }
                    when {
                        pred > 0 -> {
                            neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = false)
                            poznamka(t("Ve frontě na počítači, před tebou %d").format(pred))
                        }
                        pred == 0 -> { neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = true); poznamka(null) }
                        else -> when (withContext(Dispatchers.IO) { client.promptKnown(pid) }) {
                            true -> { neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = true) }
                            false -> {
                                hlidka.odpovedel(System.currentTimeMillis(), kresli = false)
                                if (++neznama >= 6) throw SbMistniChyba(
                                    t("ComfyUI se na počítači mezitím restartovalo a rozdělaná úloha se ztratila. Spusť to znovu."))
                            }
                            null -> Unit
                        }
                    }
                }

                val ticho = try {
                    hlidka.stav(System.currentTimeMillis())
                } catch (e: SbMistniChyba) {
                    zrusNaPocitaci()
                    throw e
                }
                if (ticho != null) poznamka(ticho)
                postup(0f)
                delay(1500L)
            }
        } catch (e: CancellationException) {
            zrusNaPocitaci()
            throw e
        }
    }

    private fun vystup(h: JSONObject): Triple<String, String, String>? {
        val vystupy = h.optJSONObject("outputs") ?: return null
        for (id in vystupy.keys()) {
            val obr = vystupy.optJSONObject(id)?.optJSONArray("images") ?: continue
            for (i in 0 until obr.length()) {
                val o = obr.optJSONObject(i) ?: continue
                if (o.optString("type") == "output") return Triple(o.optString("filename"), o.optString("subfolder"), "output")
            }
        }
        return null
    }

    private suspend fun stahni(o: Triple<String, String, String>): ByteArray {
        val docasny = File.createTempFile("sbmistne", ".png")
        try {
            opakuj { client.download(client.viewUrl(o.first, o.second, o.third), docasny) { _, _ -> } }
            return docasny.readBytes()
        } finally {
            docasny.delete()
        }
    }
}
