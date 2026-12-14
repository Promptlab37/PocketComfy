package cz.promptlab.h3video.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class QueuedRun(
    val id: Long,
    val title: String,
    val prompt: String,

    val trvale: java.io.File? = null,
    val spust: () -> Unit,
)

class QueueCore(
    private val stav: StateFlow<GenState>,
    private val bezi: () -> Boolean,
    private val zavriVysledek: () -> Unit,
    private val scope: CoroutineScope,
    private val onStartFailed: (QueuedRun, Exception) -> Unit,

    private val prodlevaPoHotovoMs: Long = 1500,
) {
    private val _queue = MutableStateFlow<List<QueuedRun>>(emptyList())
    val queue: StateFlow<List<QueuedRun>> = _queue.asStateFlow()

    private var hlidac: Job? = null

    fun start() {
        if (hlidac?.isActive == true) return
        hlidac = scope.launch {
            combine(stav, _queue) { state, _ -> state }.collectLatest { s ->
                when {

                    s is GenState.Done && _queue.value.isNotEmpty() -> {
                        delay(prodlevaPoHotovoMs)
                        zavriVysledek()
                        dalsi()
                    }
                    s is GenState.Idle && _queue.value.isNotEmpty() -> {
                        delay(300)
                        dalsi()
                    }
                }
            }
        }
    }

    fun add(run: QueuedRun) {
        _queue.value = _queue.value + run
        if (stav.value is GenState.Idle && !bezi()) dalsi()
    }

    fun remove(id: Long) {
        _queue.value.filter { it.id == id }.forEach { it.trvale?.delete() }
        _queue.value = _queue.value.filterNot { it.id == id }
    }

    private fun dalsi() {
        if (bezi() || stav.value !is GenState.Idle) return
        val next = _queue.value.firstOrNull() ?: return
        _queue.value = _queue.value.drop(1)
        next.trvale?.delete()
        try {
            next.spust()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {

            onStartFailed(next, error)
        }
    }
}

internal suspend fun cekejNaNavazani(ceka: () -> Boolean, zkus: () -> Unit, krokMs: Long = 500, zkusPo: Int = 60) {
    var kroku = 0
    while (ceka()) {
        delay(krokMs)
        if (++kroku % zkusPo == 0 && ceka()) zkus()
    }
}

object RunQueue {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val jadro by lazy {
        QueueCore(
            stav = GenerationEngine.state,
            bezi = { GenerationEngine.isRunning },
            zavriVysledek = { GenerationEngine.dismissResult() },
            scope = scope,
            onStartFailed = { run, error -> GenerationEngine.reportQueueFailure(run.title, error.message.orEmpty()) },
        ).also { it.start() }
    }

    val queue: StateFlow<List<QueuedRun>> get() = jadro.queue
    fun add(run: QueuedRun) = jadro.add(run)
    fun remove(id: Long) = jadro.remove(id)

    fun init() {

        kObnove = runCatching { trvala().nacti() }.getOrDefault(emptyList())
        GenerationEngine.nahlasZtracenouFrontu(kObnove.map { it.title })
        jadro
        scope.launch { jadro.queue.collect { q -> GenerationEngine.zapisFrontu(q.map { it.title }) } }
    }

    private var kObnove: List<TrvalaFronta.Zapis> = emptyList()

    private fun trvala() = GenerationEngine.kontext.let {
        TrvalaFronta(java.io.File(it.filesDir, "fronta_trvala"), it.filesDir)
    }

    fun maZapsane(): Boolean = runCatching {
        java.io.File(GenerationEngine.kontext.filesDir, "fronta_trvala").list()?.any { it.endsWith(".json") } == true
    }.getOrDefault(false)

    fun trvale(run: QueuedRun, snimek: GenerationEngine.SnimekVstupu?): QueuedRun {
        val s = runCatching { GenerationEngine.zachyt(run.spust) }.getOrNull() ?: return run
        return run.copy(trvale = runCatching { trvala().uloz(run, s, snimek?.koren) }.getOrNull())
    }

    fun obnov() {
        val zapisy = kObnove.ifEmpty { return }
        kObnove = emptyList()
        scope.launch {
            cekejNaNavazani({ GenerationEngine.cekaNaNavazani }, { GenerationEngine.navazZnovu() })
            zapisy.forEach { z ->
                jadro.add(QueuedRun(z.id, z.title, z.prompt, z.soubor) {
                    GenerationEngine.pouzijSnimek(z.snimek)
                    try { GenerationEngine.start(z.spusteni) } finally { GenerationEngine.pouzijSnimek(null) }
                })
            }
        }
    }
}
