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

    @Volatile var mistniNaPc: () -> Boolean = { false }

    fun napojPc(higgsUrl: String) {
        val launcher = HiggsLauncher(higgsUrl)
        var kdy = 0L
        var stav = false
        mistniNaPc = {
            synchronized(launcher) {
                if (System.currentTimeMillis() - kdy > PAMET_MS) {
                    launcher.pisarMistni()?.let { stav = it }
                    kdy = System.currentTimeMillis()
                }
                stav
            }
        }
    }

    private const val PAMET_MS = 10_000L

    fun zTela(telo: JSONObject?): Boolean =
        if (telo != null && telo.has("claude")) telo.optBoolean("claude", vychozi) else vychozi

    fun proPozadavek(claude: ClaudePisatel?, telo: JSONObject?): ClaudePisatel? {

        val chce = zTela(telo)
        if (!chce && !mistniNaPc()) return null
        val c = claude?.let { p -> if (chce) p else ClaudePisatel { t -> p.pis(ClaudePisar.jenMistni(t)) } } ?: return null
        val pokyny = ClaudePisar.pokyny(telo?.optString("claudePokyny"))
        if (pokyny.isEmpty()) return c
        return ClaudePisatel { t -> c.pis(ClaudePisar.sVlastnimiPokyny(t, pokyny)) }
    }

    fun pisatel(higgsUrl: String): ClaudePisatel = ClaudePisatel { telo ->
        withContext(Dispatchers.IO) { HiggsLauncher(higgsUrl).claudePis(telo) }
    }
}
