package cz.promptlab.h3video.data

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.UlohyPocitace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class GaleriePc(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("galerie_pc", Context.MODE_PRIVATE)
    private val settings = AppSettings(ctx)
    private val history = HistoryStore(ctx)

    fun klient(): ComfyClient? =
        if (settings.serverConfigured && settings.serverPocket) ComfyClient(settings.serverUrl) else null

    private fun cekajici(): Set<String> = sp.getStringSet(CEKA_SMAZANI, emptySet())!!.toSet()

    private fun ulozCekajici(cesty: Set<String>) { sp.edit().putStringSet(CEKA_SMAZANI, cesty).apply() }

    fun smazNaPc(cesty: List<String>): String? {
        val c = cesty.filter { it.isNotBlank() }.distinct()
        if (c.isEmpty()) return null
        val k = klient() ?: run { if (settings.serverPocket) ulozCekajici(cekajici() + c); return null }
        return runCatching { k.galerieSmazat(c).optString("davka").takeIf { it.isNotBlank() && it != "null" } }
            .onFailure { Log.w(TAG, "smazani na PC se nepovedlo, dodela se pozdeji", it); ulozCekajici(cekajici() + c) }
            .getOrNull()
    }

    fun obnovNaPc(davka: String?, cesty: List<String>) {
        if (cesty.isNotEmpty()) ulozCekajici(cekajici() - cesty.toSet())
        if (davka != null) runCatching { klient()?.galerieObnovit(davka) }
            .onFailure { Log.w(TAG, "vraceni na PC se nepovedlo", it) }
    }

    fun dokonciCekajici(k: ComfyClient) {
        val c = cekajici()
        if (c.isEmpty()) return
        runCatching { k.galerieSmazat(c.toList()) }.onSuccess { ulozCekajici(cekajici() - c) }
    }

    data class Soulad(val smazano: Int, val prirazeno: Int, val kNahrani: Int)

    fun srovnej(): Soulad? {
        val k = klient() ?: return null
        dokonciCekajici(k)
        val naPc = k.galerieSoubory(MAX_VYPISU)?.let(UlohyPocitace::souboryGalerie) ?: return null

        val smazane = k.galerieSmazane(0.0)?.let(UlohyPocitace::smazaneCesty)
        val slozka = VideoItem.videosDir(ctx)
        val mistni = history.all().map { item ->
            val f = item.file(slozka)
            UlohyPocitace.MistniPolozka(item.id, item.cestaNaPc, item.fileName, if (f.isFile) f.length() else -1L)
        }
        val plan = UlohyPocitace.planSouladu(mistni, naPc, smazane.orEmpty())
        val smazano = if (smazane != null) history.odeberSoubory(plan.smazat.toSet()).size else 0
        history.nastavPcZdroj(plan.priradit)
        val nahrat = if (smazane != null) plan.nahrat else emptyList()
        sp.edit().putStringSet(K_NAHRANI, nahrat.toSet()).apply()
        if (nahrat.isNotEmpty()) NahravaniNaPcWorker.naplanuj(ctx)
        return Soulad(smazano, plan.priradit.size, nahrat.size)
    }

    internal fun kNahrani(): Set<String> = sp.getStringSet(K_NAHRANI, emptySet())!!.toSet()
    internal fun nahrano(id: String) { sp.edit().putStringSet(K_NAHRANI, kNahrani() - id).apply() }

    companion object {
        private const val TAG = "GaleriePc"
        private const val CEKA_SMAZANI = "ceka_smazani"
        private const val K_NAHRANI = "k_nahrani"
        const val MAX_VYPISU = 20000

        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { vstup ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = vstup.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

object NahravaniNaPc {
    data class Prubeh(val hotovo: Int, val celkem: Int)

    private val _prubeh = MutableStateFlow<Prubeh?>(null)
    val prubeh: StateFlow<Prubeh?> = _prubeh.asStateFlow()
    internal fun nastav(p: Prubeh?) { _prubeh.value = p }
}

class NahravaniNaPcWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ctx = applicationContext
        val g = GaleriePc(ctx)
        val k = g.klient() ?: return@withContext Result.success()
        val history = HistoryStore(ctx)
        val slozka = VideoItem.videosDir(ctx)
        val ids = g.kNahrani()
        val polozky = history.all().filter { it.id in ids && it.file(slozka).isFile }
        if (polozky.isEmpty()) { NahravaniNaPc.nastav(null); return@withContext Result.success() }
        val od = System.currentTimeMillis()
        var chyba = false
        try {
            polozky.forEachIndexed { i, item ->
                if (isStopped) return@withContext Result.retry()
                if (System.currentTimeMillis() - od > LIMIT_BEHU_MS) {
                    naplanuj(ctx, navazat = true)
                    return@withContext Result.success()
                }
                NahravaniNaPc.nastav(NahravaniNaPc.Prubeh(i, polozky.size))
                val f = item.file(slozka)
                runCatching { k.galerieNahraj(f, item.fileName, GaleriePc.sha256(f)) }
                    .onSuccess { cesta -> history.nastavPcZdroj(mapOf(item.id to cesta)); g.nahrano(item.id) }
                    .onFailure { chyba = true; Log.w("NahravaniNaPc", "nahrani se nepovedlo", it) }
            }
        } finally {
            NahravaniNaPc.nastav(null)
        }
        if (chyba) Result.retry() else Result.success()
    }

    companion object {
        private const val PRACE = "nahravani_vystupu_na_pc"
        private const val LIMIT_BEHU_MS = 7L * 60 * 1000

        fun naplanuj(ctx: Context, navazat: Boolean = false) {
            val podminky = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresBatteryNotLow(true)
                .build()
            val prace = OneTimeWorkRequestBuilder<NahravaniNaPcWorker>().setConstraints(podminky).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(PRACE,
                if (navazat) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, prace)
        }
    }
}
