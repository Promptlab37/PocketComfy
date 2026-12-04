package cz.promptlab.h3video.engine

import android.util.Log
import cz.promptlab.h3video.comfy.ComfyClient

object SbBublinyServer {

    private const val TAG = "SbBubliny"

    suspend fun vycisti(
        client: ComfyClient, clientId: String, bytes: ByteArray, repliky: List<String>,
        nahraj: suspend (ByteArray) -> String,
    ): ByteArray = cz.promptlab.h3video.beh.PredkrokyObrazu.bubliny(
        client, clientId, bytes, repliky, cz.promptlab.h3video.data.AndroidObrazy, nahraj,
    ) { Log.w(TAG, "bubliny se nepodařilo vyčistit: ${it.message}") }
}
