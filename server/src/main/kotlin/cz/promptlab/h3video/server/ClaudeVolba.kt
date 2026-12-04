package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.ClaudePisatel
import cz.promptlab.h3video.data.ClaudePisar
import cz.promptlab.h3video.higgs.HiggsLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object ClaudeVolba {
    val vychozi: Boolean
        get() = false

    fun zTela(telo: JSONObject?): Boolean =
        if (telo != null && telo.has("claude")) telo.optBoolean("claude", vychozi) else vychozi

    fun proPozadavek(claude: ClaudePisatel?, telo: JSONObject?): ClaudePisatel? {
        val c = claude?.takeIf { zTela(telo) } ?: return null
        val pokyny = ClaudePisar.pokyny(telo?.optString("claudePokyny"))
        if (pokyny.isEmpty()) return c
        return ClaudePisatel { t -> c.pis(ClaudePisar.sVlastnimiPokyny(t, pokyny)) }
    }

    fun pisatel(higgsUrl: String): ClaudePisatel = ClaudePisatel { telo ->
        withContext(Dispatchers.IO) { HiggsLauncher(higgsUrl).claudePis(telo) }
    }
}
