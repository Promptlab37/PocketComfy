package cz.promptlab.h3video.asistent

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import cz.promptlab.h3video.engine.GenerationService
import cz.promptlab.h3video.engine.PrepisService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Call

object AsistentNaPozadi {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var prace: Job? = null
    @Volatile private var volani: Call? = null
    @Volatile private var hlidana: String? = null

    private fun jeVidet(): Boolean =
        runCatching { ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) }.getOrDefault(true)

    fun oznam(ctx: Context, pred: AsZakazka?, po: AsZakazka): Boolean {
        val zprava = AsOznameni.poZmene(pred, po) ?: return false
        if (jeVidet()) return false
        GenerationService.notifyAsistent(ctx.applicationContext, po.id, zprava.titulek, zprava.text)
        return true
    }

    @Synchronized
    fun prevezmi(ctx: Context, zaklad: String, z: AsZakazka) {
        val app = ctx.applicationContext
        zastav()
        hlidana = z.id

        PrepisService.drz(app, KLIC, true)
        prace = scope.launch {
            var stav = z
            try {
                AsistentKlient(zaklad).cti(
                    z.id, z.udalosti, pripraveno = { volani = it }, zruseno = { hlidana != z.id },
                ) { u ->
                    if (hlidana != z.id) return@cti
                    val pred = stav
                    stav = stav.prijmi(u)

                    if (AsOznameni.poZmene(pred, stav) != null) {
                        oznam(app, pred, stav)
                        hlidana = null
                        volani?.cancel()
                    } else if (!AsOznameni.hlidat(stav)) {
                        hlidana = null
                        volani?.cancel()
                    }
                }
            } catch (_: Exception) {

            } finally {

                val jina = hlidana != null && hlidana != z.id
                if (hlidana == z.id) hlidana = null
                if (!jina) PrepisService.drz(app, KLIC, false)
            }
        }
    }

    @Synchronized
    fun pust(ctx: Context) {
        zastav()
        PrepisService.drz(ctx.applicationContext, KLIC, false)
    }

    private fun zastav() {
        hlidana = null
        volani?.cancel()
        prace?.cancel()
        prace = null
    }

    private const val KLIC = "asistent_pozadi"
}
