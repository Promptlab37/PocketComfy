package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.KomfyUzly
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.comfy.ComfyClient
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class KomfyMost(val adresa: String) {

    val klient = ComfyClient(adresa)

    val uzly: UzlyServeru = KomfyUzly(klient)

    fun zije(): Boolean = klient.isAlive()

    fun odeslat(graf: JSONObject, clientId: String, extraData: JSONObject? = null): String {
        val promptId = UUID.randomUUID().toString().lowercase()
        return klient.queuePrompt(graf, clientId, promptId, extraData)
    }

    fun get(cesta: String): Pair<Int, String> {
        val spojeni = URL(adresa.trimEnd('/') + cesta).openConnection() as HttpURLConnection
        spojeni.requestMethod = "GET"
        spojeni.connectTimeout = 5_000
        spojeni.readTimeout = 30_000
        try {
            val kod = spojeni.responseCode
            val proud = if (kod in 200..299) spojeni.inputStream else spojeni.errorStream
            val telo = proud?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return kod to telo
        } finally {
            spojeni.disconnect()
        }
    }
}
