package cz.promptlab.h3video.engine
import cz.promptlab.h3video.data.VylepseniZadani
import cz.promptlab.h3video.util.Soubory
import cz.promptlab.h3video.data.t

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import cz.promptlab.h3video.comfy.AioBuilder
import cz.promptlab.h3video.comfy.EditFaze
import cz.promptlab.h3video.comfy.Yue2MusicBuilder
import cz.promptlab.h3video.comfy.DlssBuilder
import cz.promptlab.h3video.comfy.FaceSwapBuilder
import cz.promptlab.h3video.comfy.InpaintBuilder
import cz.promptlab.h3video.comfy.LongVideoBuilder
import cz.promptlab.h3video.comfy.AngleBuilder
import cz.promptlab.h3video.comfy.RestoreBuilder
import cz.promptlab.h3video.comfy.SeedVr2Builder
import cz.promptlab.h3video.comfy.Trellis2Builder
import cz.promptlab.h3video.comfy.ZImageBuilder
import cz.promptlab.h3video.comfy.nabidka
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.Stage
import cz.promptlab.h3video.comfy.WorkflowBuilder
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.HistoryStore
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.higgs.HiggsLauncher
import cz.promptlab.h3video.util.MediaSaver
import cz.promptlab.h3video.util.Preview
import cz.promptlab.h3video.util.PreviewDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random
import cz.promptlab.h3video.comfy.build
import cz.promptlab.h3video.comfy.buildPrvni
import cz.promptlab.h3video.comfy.buildDalsi
import cz.promptlab.h3video.comfy.buildPrevis
import cz.promptlab.h3video.comfy.buildOdstraneni
import cz.promptlab.h3video.comfy.buildRozsireni
import cz.promptlab.h3video.comfy.systemovy
import cz.promptlab.h3video.comfy.system
import cz.promptlab.h3video.comfy.template
import cz.promptlab.h3video.data.videosDir
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.naServeru

sealed interface GenState {
    data object Idle : GenState

    @androidx.compose.runtime.Immutable
    data class Running(
        val promptId: String?,
        val stage: Stage,
        val overall: Float,
        val step: Int = 0,
        val totalSteps: Int = 0,
        val queuePosition: Int = -1,
        val startedAt: Long,

        val fazeOd: Long = 0L,

        val secondsPerStep: Double = 0.0,

        val krokOd: Long = 0L,

        val usek: Int = 0,
        val useku: Int = 0,

        val filmUseky: Boolean = false,

        val krokySegmentu: Boolean = false,

        val preparing: Boolean = false,

        val transferDone: Long = 0L,
        val transferTotal: Long = 0L,

        val modelyStazeno: Long = 0L,
        val modelyCelkem: Long = 0L,
        val preview: Preview? = null,

        val vylepseneZadani: String? = null,

        val note: String? = null,
        val offline: Boolean = false,
        val label: String = "",

        val rozliseni: String = "",

        val isImage: Boolean = false,

        val isUpscale: Boolean = false,

        val isDlss: Boolean = false,

        val isChytre: Boolean = false,

        val isLong: Boolean = false,

        val isModel3d: Boolean = false,

        val isT2i: Boolean = false,

        val isMusic: Boolean = false,

        val isMusicCover: Boolean = false,

        val isMusicAce: Boolean = false,

        val isRestore: Boolean = false,

        val isAngle: Boolean = false,

        val isSwap: Boolean = false,

        val isSwapQwen: Boolean = false,

        val isInpaint: Boolean = false,

        val isOutpaint: Boolean = false,

        val isOstreni: Boolean = false,

        val isAkce: Boolean = false,
        val isTitulky: Boolean = false,

        val model: String = "",

        val modelSoubor: String = "",
    ) : GenState

    data class Done(
        val item: VideoItem,

        val warnings: List<String> = emptyList(),

        val pouziteZadani: String? = null,
    ) : GenState

    data class Failed(val message: String, val canRetryDownload: Boolean = false) : GenState
}

internal fun zacatekObnovenehoBehu(ulozeno: Long, ted: Long): Long =
    if (ulozeno in 1..ted && ted - ulozeno < 24 * 3_600_000L) ulozeno else ted

object GenerationEngine {

    private const val TAG = "H3Engine"
    private const val MAX_SUBMIT_ATTEMPTS = 10
    private const val MAX_DOWNLOAD_ATTEMPTS = 25

    private const val WATCH_TIMEOUT_MS = 90L * 60_000L

    private const val WATCH_HARD_LIMIT_MS = 6L * 3_600_000L

    private const val LOST_POLLS_LIMIT = 5

    private const val SERVER_WAIT_SECONDS = 360
    private const val TICK_MS = 1000L

    private const val POLL_EVERY_TICKS = 3

    private lateinit var app: Context
    private lateinit var settings: AppSettings

    class SnimekVstupu(val koren: File, val mapa: Map<String, File>)
    @Volatile private var snimekProDalsi: SnimekVstupu? = null
    @Volatile private var snimekBehu: SnimekVstupu? = null

    @Volatile private var zadaniKartyProDalsi: String = ""
    @Volatile private var zadaniKartyBehu: String = ""

    fun pouzijZadaniKarty(snimek: String) { zadaniKartyProDalsi = snimek }

    internal fun zapisFrontu(nazvy: List<String>) {
        if (::settings.isInitialized) settings.cekajiciFronta = nazvy.joinToString(", ")
    }

    internal fun nahlasZtracenouFrontu(obnovene: List<String> = emptyList()) {
        if (!::settings.isInitialized) return
        val z = settings.cekajiciFronta
        if (z.isBlank()) return
        settings.cekajiciFronta = ""
        val zbyle = obnovene.toMutableList()
        val ztracene = z.split(", ").filter { it.isNotBlank() && !zbyle.remove(it) }
        if (ztracene.isEmpty()) return
        runCatching {
            GenerationService.notifyFailed(
                app, t("Appka byla mezitím ukončena, úlohy z fronty se ztratily: %s").format(ztracene.joinToString(", ")),
            )
        }
    }

    class Spusteni(val zadani: cz.promptlab.h3video.beh.ZadaniBehu, val obrazky: List<File>, val zvuky: List<File>)

    private val zachyceni = ThreadLocal<Array<Spusteni?>?>()

    fun zachyt(spust: () -> Unit): Spusteni? {
        val slot = arrayOfNulls<Spusteni>(1)
        zachyceni.set(slot)
        try { spust() } finally { zachyceni.remove() }
        return slot[0]
    }

    fun start(s: Spusteni) = s.zadani.let { z ->
        start(
            z.params, s.obrazky, talkAudios = s.zvuky, aioScene = z.aioScene, editScene = z.editScene,
            upscaleScene = z.upscaleScene, t2i = z.t2i, musicScene = z.musicScene, restoreScene = z.restoreScene,
            angleScene = z.angleScene, swapScene = z.swapScene, inpaintScene = z.inpaintScene, longScene = z.longScene,
            model3dScene = z.model3dScene, danceScene = z.danceScene, longMmScene = z.longMmScene,
            sbFilmScene = z.sbFilmScene, sbHudba = z.sbHudba, sbOstreni = z.sbOstreni, sbPost = z.sbPost,
            animateScene = z.animateScene, interpScene = z.interpScene, scailScene = z.scailScene, cnScene = z.cnScene,
            previsScene = z.previsScene, berniniScene = z.berniniScene, hlasScene = z.hlasScene,
            sbSpoustece = z.sbSpoustece, talkRefMods = z.talkRefMods, talkFilm = z.talkFilm,
            h3ImageScene = z.h3ImageScene, rychlostScene = z.rychlostScene,
        )
    }

    internal val cekaNaNavazani: Boolean get() = ::settings.isInitialized && settings.activePromptId != null && !isRunning

    internal fun navazZnovu() {
        if (job?.isActive == true || _state.value !is GenState.Idle) return
        runCatching { resumeIfPending() }
    }

    internal val kontext: Context get() = app

    fun pouzijSnimek(s: SnimekVstupu?) { snimekProDalsi = s }

    private fun zdroj(f: File): File = snimekBehu?.mapa?.get(f.absolutePath)?.takeIf { it.exists() } ?: f
    private lateinit var history: HistoryStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile private var socket: WebSocket? = null

    private val _state = MutableStateFlow<GenState>(GenState.Idle)
    val state: StateFlow<GenState> = _state.asStateFlow()

    @Volatile private var stahovaniModelu: cz.promptlab.h3video.comfy.ZajisteniModelu.Prubeh? = null

    private val _licenceModelu = MutableStateFlow<List<cz.promptlab.h3video.comfy.ModelyServeru.Licence>?>(null)
    val licenceModelu: StateFlow<List<cz.promptlab.h3video.comfy.ModelyServeru.Licence>?> = _licenceModelu.asStateFlow()
    @Volatile private var odpovedLicence: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    fun odpovezLicence(souhlas: Boolean) {
        odpovedLicence?.complete(souhlas)
    }

    private fun modelyKlient() = cz.promptlab.h3video.comfy.ModelyKlient(
        if (settings.serverPocket) settings.serverUrlRaw else HiggsLauncher(settings.higgsUrl).base,
    )

    private suspend fun zajistiModely(wf: JSONObject) {
        val z = cz.promptlab.h3video.comfy.ZajisteniModelu(modelyKlient())
        val v = try {
            z.zajisti(wf, { licence ->
                publish(Stage.UPLOADING, 0.04f, note = t(cz.promptlab.h3video.comfy.ZajisteniModelu.CEKA_NA_SOUHLAS))
                val d = kotlinx.coroutines.CompletableDeferred<Boolean>()
                odpovedLicence = d
                _licenceModelu.value = licence
                try {
                    d.await()
                } finally {
                    _licenceModelu.value = null
                    odpovedLicence = null
                }
            }) { p ->
                stahovaniModelu = p
                publish(Stage.UPLOADING, 0.04f, note = p.text)
            }
        } finally {
            stahovaniModelu = null
        }
        when (v) {
            cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.Pokracuj -> Unit
            is cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.BezSouhlasu -> throw ComfyException(
                "licence", t(cz.promptlab.h3video.comfy.ZajisteniModelu.BEZ_SOUHLASU),
            )
            is cz.promptlab.h3video.comfy.ZajisteniModelu.Vysledek.Chyba -> throw ComfyException("modely", v.hlaska)
        }
    }

    @Volatile
    var rodicBehu: String = ""
        private set

    @Volatile
    private var clientId = cz.promptlab.h3video.comfy.UlohyPocitace.noveIdKlienta()

    @Volatile private var popisBehu: JSONObject? = null

    @Volatile private var currentNode: String? = null
    @Volatile private var nodeStartedAt: Long = 0L

    @Volatile private var plannedSteps: Int = 0
    @Volatile private var srvStep: Int = 0
    @Volatile private var srvMax: Int = 0
    @Volatile private var queuePos: Int = -1
    @Volatile private var startedAt: Long = 0L
    @Volatile private var preview: Preview? = null

    @Volatile private var vylepseneZadani: String? = null

    @Volatile private var vylepseniPreskoceno: String? = null
    @Volatile private var serverFinished: Boolean = false
    @Volatile private var serverError: String? = null
    @Volatile private var interrupted: Boolean = false
    @Volatile private var lastContactAt: Long = 0L
    @Volatile private var label: String = ""
    @Volatile private var rozliseni: String = ""
    @Volatile private var transferDone: Long = 0L
    @Volatile private var transferTotal: Long = 0L
    @Volatile private var transferStartedAt: Long = 0L

    @Volatile private var logSince: String? = null

    @Volatile private var aioRun: Boolean = false

    @Volatile private var editRun: Boolean = false

    @Volatile private var editKlein: Boolean = false
    @Volatile private var editQwen21: Boolean = false

    @Volatile private var upscaleRun: Boolean = false

    @Volatile private var t2iRun: Boolean = false

    @Volatile private var h3ImageRun: Boolean = false

    private fun senseRun(): Boolean = nodeClasses.values.any { it == "SenseNovaConditioning" }
    @Volatile private var h3ImageUprava: Boolean = false

    @Volatile private var h3ImageMrizka: Pair<Int, Int>? = null

    @Volatile private var sbListRun: Boolean = false

    @Volatile private var sbListSpoustece: List<String> = emptyList()

    @Volatile private var sbListFaze: String? = null

    @Volatile private var musicRun: Boolean = false

    @Volatile private var musicCover: Boolean = false

    @Volatile private var restoreRun: Boolean = false

    @Volatile private var angleRun: Boolean = false
    @Volatile private var swapRun: Boolean = false

    @Volatile private var inpaintRun: Boolean = false
    @Volatile private var outpaintRun: Boolean = false

    @Volatile private var runModel: Pair<String, String> = "" to ""

    @Volatile private var volbaBehu: String = ""

    @Volatile private var longRun: Boolean = false

    @Volatile private var model3dRun: Boolean = false

    @Volatile private var danceRun: Boolean = false
    @Volatile private var animateRun: Boolean = false
    @Volatile private var interpRun: Boolean = false

    @Volatile private var obnovaRun: Boolean = false

    @Volatile private var hlasRun: Boolean = false
    @Volatile private var scailRun: Boolean = false
    @Volatile private var cnRun: Boolean = false
    @Volatile private var berniniRun: Boolean = false

    @Volatile private var longMmRun: Boolean = false

    @Volatile private var longMmRetez: String = ""

    @Volatile private var sbFilmRun: Boolean = false

    private val odpocet = cz.promptlab.h3video.data.OdpocetKotva()
    @Volatile private var sbSledovani: cz.promptlab.h3video.data.SledovaniVidea? = null

    @Volatile private var hudbaRun: Boolean = false

    @Volatile private var ostreniRun: Boolean = false

    @Volatile private var ostreniRegen: Boolean = false
    @Volatile private var ostreniCast: Int = 0
    @Volatile private var ostreniCasti: Int = 1
    @Volatile private var ostreniSpojeni: Boolean = false

    @Volatile private var ostreniPid: String? = null

    @Volatile private var ostreniZbyva: Double = 0.0
    @Volatile private var ostreniCastOd: Long = 0L

    @Volatile private var ostreniFaze: String? = null

    @Volatile private var postDruh: String? = null
    @Volatile private var postSekundy: Double = 0.0
    @Volatile private var postOd: Long = 0L
    private val postRun: Boolean get() = postDruh != null

    @Volatile private var hudbaStylBehu: String = ""

    @Volatile private var nodeClasses: Map<String, String> = emptyMap()

    private fun stageOf(node: String?): Stage = when {
        ostreniRun && ostreniRegen && !ostreniSpojeni -> cz.promptlab.h3video.comfy.SbRegenBuilder.stageForClass(nodeClasses[node])
        ostreniRun -> cz.promptlab.h3video.comfy.SbOstreniBuilder.stageForClass(nodeClasses[node])
        postRun -> cz.promptlab.h3video.comfy.SbPostprodukceBuilder.stageForClass(nodeClasses[node])
        senseRun() -> cz.promptlab.h3video.comfy.SenseNovaBuilder.stageForClass(nodeClasses[node])
        h3ImageRun -> cz.promptlab.h3video.comfy.H3ImageBuilder.stageForClass(nodeClasses[node])
        restoreRun -> RestoreBuilder.stageForClass(nodeClasses[node])
        angleRun -> AngleBuilder.stageForClass(nodeClasses[node])
        swapRun -> FaceSwapBuilder.stageForClass(nodeClasses[node])
        inpaintRun -> InpaintBuilder.stageForClass(nodeClasses[node])
        longRun -> LongVideoBuilder.stageForClass(nodeClasses[node])
        model3dRun -> Trellis2Builder.stageForClass(nodeClasses[node])
        danceRun -> cz.promptlab.h3video.comfy.DanceBuilder.stageForClass(nodeClasses[node])
        animateRun -> cz.promptlab.h3video.comfy.AnimateBuilder.stageForClass(nodeClasses[node])
        obnovaRun -> cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.stageForClass(nodeClasses[node])
        interpRun -> cz.promptlab.h3video.comfy.InterpolaceBuilder.stageForClass(nodeClasses[node])
        hlasRun -> cz.promptlab.h3video.comfy.HlasBuilder.stageForClass(nodeClasses[node])
        scailRun -> cz.promptlab.h3video.comfy.ScailBuilder.stageForClass(nodeClasses[node])
        cnRun -> cz.promptlab.h3video.comfy.H3ControlNetBuilder.stageForClass(nodeClasses[node])
        berniniRun -> cz.promptlab.h3video.comfy.BerniniBuilder.stageForClass(nodeClasses[node])
        longMmRun -> cz.promptlab.h3video.comfy.LongMmBuilder.stageForClass(nodeClasses[node])
        hudbaRun -> Yue2MusicBuilder.stageForClass(nodeClasses[node])
        sbFilmRun -> cz.promptlab.h3video.comfy.SbFilmBuilder.stageForClass(nodeClasses[node])
        musicRun -> cz.promptlab.h3video.comfy.HudbaBuilder.stageForClass(nodeClasses, nodeClasses[node])
        t2iRun -> ZImageBuilder.stageForClass(nodeClasses[node])
        upscaleRun -> cz.promptlab.h3video.comfy.KandinskySrBuilder.stageForClass(nodeClasses[node])
            ?: cz.promptlab.h3video.comfy.RealFotoBuilder.stageForClass(nodeClasses[node])
            ?: DlssBuilder.stageForClass(nodeClasses[node])
            ?: chytreFaze(node)
            ?: SeedVr2Builder.stageForClass(nodeClasses[node])
        editRun -> when {
            editKlein -> cz.promptlab.h3video.comfy.KleinEditBuilder.stageForClass(nodeClasses[node])
            editQwen21 -> cz.promptlab.h3video.comfy.Qwen21EditBuilder.stageForClass(nodeClasses[node])
            else -> EditFaze.stageForClass(nodeClasses[node])
        }
        aioRun -> AioBuilder.stageForClass(nodeClasses[node])
        else -> WorkflowBuilder.stageFor(node)
    }

    private fun chytreBeh(): Boolean =
        cz.promptlab.h3video.comfy.SmartUpscaleBuilder.jeChytre(nodeClasses)

    private fun chytreFaze(node: String?): Stage? =
        if (chytreBeh()) cz.promptlab.h3video.comfy.SmartUpscaleBuilder.stageForClass(nodeClasses[node]) else null

    private fun rangeOf(node: String?): Pair<Float, Float> = when {
        ostreniRun -> cz.promptlab.h3video.comfy.SbOstreniBuilder.rangeForClass(
            nodeClasses[node], ostreniCast, ostreniCasti, ostreniSpojeni,
        )
        postRun -> 0.06f to 0.90f
        senseRun() -> cz.promptlab.h3video.comfy.SenseNovaBuilder.rangeForClass(nodeClasses[node])
        h3ImageRun -> cz.promptlab.h3video.comfy.H3ImageBuilder.rangeForClass(nodeClasses[node])
        restoreRun -> RestoreBuilder.rangeForClass(nodeClasses[node])
        angleRun -> AngleBuilder.rangeForClass(nodeClasses[node])
        swapRun -> FaceSwapBuilder.rangeForClass(nodeClasses[node])
        inpaintRun -> InpaintBuilder.rangeForClass(nodeClasses[node])
        longRun -> LongVideoBuilder.rangeForClass(nodeClasses[node])
        model3dRun -> Trellis2Builder.rangeForClass(nodeClasses[node])
        danceRun -> cz.promptlab.h3video.comfy.DanceBuilder.rangeForClass(nodeClasses[node])
        animateRun -> cz.promptlab.h3video.comfy.AnimateBuilder.rangeForClass(nodeClasses[node])
        obnovaRun -> when (cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.stageForClass(nodeClasses[node])) {
            Stage.MODELS -> 0.00f to 0.10f
            Stage.REFERENCES -> 0.10f to 0.20f
            Stage.SAMPLING -> 0.20f to 0.92f
            else -> 0.92f to 1.00f
        }
        interpRun -> cz.promptlab.h3video.comfy.InterpolaceBuilder.rangeForClass(nodeClasses[node])
        hlasRun -> cz.promptlab.h3video.comfy.HlasBuilder.rangeForClass(nodeClasses[node])
        scailRun -> cz.promptlab.h3video.comfy.ScailBuilder.rangeForClass(nodeClasses[node])
        cnRun -> cz.promptlab.h3video.comfy.H3ControlNetBuilder.rangeForClass(nodeClasses[node])
        berniniRun -> cz.promptlab.h3video.comfy.BerniniBuilder.rangeForNode(node, nodeClasses[node])

        hudbaRun -> Yue2MusicBuilder.rangeForClass(nodeClasses[node])
        sbFilmRun -> cz.promptlab.h3video.comfy.SbFilmBuilder.rangeForNode(node, nodeClasses[node], nodeClasses)
        longMmRun -> cz.promptlab.h3video.comfy.LongMmBuilder.rangeForNode(
            node, nodeClasses[node],
            dvaPruchody = cz.promptlab.h3video.comfy.LongMmBuilder.maDvaPruchody(nodeClasses),
        )
        musicRun -> cz.promptlab.h3video.comfy.HudbaBuilder.rangeForClass(nodeClasses, nodeClasses[node])

        t2iRun && sbListRun -> ZImageBuilder.rangeForClass(nodeClasses[node]).let { (od, po) ->
            doPasmaListu(od) to doPasmaListu(po)
        }
        t2iRun -> ZImageBuilder.rangeForClass(nodeClasses[node])
        upscaleRun -> cz.promptlab.h3video.comfy.KandinskySrBuilder.rangeForClass(nodeClasses[node])
            ?: cz.promptlab.h3video.comfy.RealFotoBuilder.rangeForClass(nodeClasses[node])
            ?: DlssBuilder.rangeForClass(nodeClasses[node])
            ?: (if (chytreBeh()) cz.promptlab.h3video.comfy.SmartUpscaleBuilder.rangeForClass(nodeClasses[node]) else null)
            ?: SeedVr2Builder.rangeForClass(nodeClasses[node])
        editRun -> when {
            editKlein -> cz.promptlab.h3video.comfy.KleinEditBuilder.rangeForClass(nodeClasses[node])
            editQwen21 -> cz.promptlab.h3video.comfy.Qwen21EditBuilder.rangeForClass(nodeClasses[node])
            else -> EditFaze.rangeForClass(nodeClasses[node])
        }
        aioRun -> AioBuilder.rangeForClass(nodeClasses[node])
        else -> WorkflowBuilder.rangeFor(node)
    }

    private fun reportsSteps(node: String?): Boolean = when {
        ostreniRun -> false
        postRun -> false
        senseRun() -> nodeClasses[node] == "KSampler"
        h3ImageRun -> cz.promptlab.h3video.comfy.H3ImageBuilder.reportsSteps(nodeClasses[node])
        restoreRun -> RestoreBuilder.reportsSteps(nodeClasses[node])
        angleRun -> AngleBuilder.reportsSteps(nodeClasses[node])
        swapRun -> FaceSwapBuilder.reportsSteps(nodeClasses[node])
        inpaintRun -> InpaintBuilder.reportsSteps(nodeClasses[node])
        longRun -> LongVideoBuilder.reportsSteps(nodeClasses[node])
        model3dRun -> Trellis2Builder.reportsSteps(nodeClasses[node])
        danceRun -> cz.promptlab.h3video.comfy.DanceBuilder.reportsSteps(nodeClasses[node])
        animateRun -> cz.promptlab.h3video.comfy.AnimateBuilder.reportsSteps(nodeClasses[node])
        obnovaRun -> nodeClasses[node] == "SamplerCustomAdvanced"
        interpRun -> cz.promptlab.h3video.comfy.InterpolaceBuilder.reportsSteps(nodeClasses[node])
        hlasRun -> false
        scailRun -> cz.promptlab.h3video.comfy.ScailBuilder.reportsSteps(nodeClasses[node])
        cnRun -> cz.promptlab.h3video.comfy.H3ControlNetBuilder.reportsSteps(nodeClasses[node])
        berniniRun -> cz.promptlab.h3video.comfy.BerniniBuilder.reportsSteps(nodeClasses[node])
        longMmRun -> cz.promptlab.h3video.comfy.LongMmBuilder.reportsSteps(nodeClasses[node])
        hudbaRun -> Yue2MusicBuilder.reportsSteps(nodeClasses[node])
        sbFilmRun -> cz.promptlab.h3video.comfy.SbFilmBuilder.reportsSteps(nodeClasses[node])
        musicRun -> cz.promptlab.h3video.comfy.HudbaBuilder.reportsSteps(nodeClasses[node])
        t2iRun -> ZImageBuilder.reportsSteps(nodeClasses[node])
        upscaleRun -> if (chytreBeh()) false
            else DlssBuilder.reportsSteps(nodeClasses[node]) ||
                SeedVr2Builder.reportsSteps(nodeClasses[node])
        editRun -> when {
            editKlein -> cz.promptlab.h3video.comfy.KleinEditBuilder.reportsSteps(nodeClasses[node])
            editQwen21 -> cz.promptlab.h3video.comfy.Qwen21EditBuilder.reportsSteps(nodeClasses[node])
            else -> EditFaze.reportsSteps(nodeClasses[node])
        }
        aioRun -> AioBuilder.reportsSteps(nodeClasses[node])
        else -> WorkflowBuilder.reportsSteps(node)
    }

    @Volatile private var lastSrvStep: Int = 0
    @Volatile private var lastStepAt: Long = 0L

    @Volatile private var secPerServerStep: Double = 0.0

    private val zobrazenyPocetKroku: Int
        get() = if (plannedSteps > 0) plannedSteps else srvMax

    private val dvaVzorkovace: Boolean get() = berniniRun && plannedSteps > 1

    private val krokuNaVzorkovac: Int
        get() = if (dvaVzorkovace) plannedSteps / 2 else plannedSteps

    private val hotoveVzorkovace: Int
        get() = if (dvaVzorkovace && currentNode == cz.promptlab.h3video.comfy.BerniniBuilder.N_LOW)
            plannedSteps / 2 else 0

    private val displayedStep: Int
        get() = when {
            srvMax <= 0 -> 0
            plannedSteps > 0 -> hotoveVzorkovace + Math.ceil(srvStep.toDouble() / srvMax * krokuNaVzorkovac)
                .toInt().coerceIn(0, krokuNaVzorkovac)
            else -> srvStep
        }

    private val displayedSecondsPerStep: Double
        get() = when {
            secPerServerStep <= 0 || srvMax <= 0 -> 0.0
            plannedSteps > 0 -> secPerServerStep * srvMax / krokuNaVzorkovac
            else -> secPerServerStep
        }

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        settings = AppSettings(app)
        history = HistoryStore(app)
    }

    val isRunning: Boolean get() = _state.value is GenState.Running

    fun start(
        params: GenParams,
        images: List<File>,

        talkAudios: List<File> = emptyList(),

        aioScene: cz.promptlab.h3video.data.AioScene? = null,

        editScene: cz.promptlab.h3video.data.ImageEditScene? = null,

        upscaleScene: cz.promptlab.h3video.data.UpscaleScene? = null,

        t2i: Boolean = false,

        musicScene: cz.promptlab.h3video.data.MusicScene? = null,

        restoreScene: cz.promptlab.h3video.data.RestoreScene? = null,

        angleScene: cz.promptlab.h3video.data.AngleScene? = null,

        swapScene: cz.promptlab.h3video.data.FaceSwapScene? = null,

        inpaintScene: cz.promptlab.h3video.data.InpaintScene? = null,

        longScene: cz.promptlab.h3video.data.LongScene? = null,

        model3dScene: cz.promptlab.h3video.data.Model3dScene? = null,

        danceScene: cz.promptlab.h3video.data.DanceScene? = null,

        longMmScene: cz.promptlab.h3video.data.LongMmScene? = null,

        sbFilmScene: cz.promptlab.h3video.data.SbFilmScene? = null,

        sbHudba: cz.promptlab.h3video.data.SbHudbaZadani? = null,

        sbOstreni: cz.promptlab.h3video.data.SbOstreniZadani? = null,

        sbPost: cz.promptlab.h3video.data.SbPostprodukceZadani? = null,

        animateScene: cz.promptlab.h3video.data.AnimateScene? = null,

        interpScene: cz.promptlab.h3video.data.VylepseniScene? = null,

        scailScene: cz.promptlab.h3video.data.UpravaScene? = null,

        cnScene: cz.promptlab.h3video.data.UpravaScene? = null,

        previsScene: cz.promptlab.h3video.data.PrevisScene? = null,

        berniniScene: cz.promptlab.h3video.data.UpravaScene? = null,

        hlasScene: cz.promptlab.h3video.data.UpravaScene? = null,

        sbSpoustece: List<String> = emptyList(),

        talkRefMods: List<String> = emptyList(),

        talkFilm: cz.promptlab.h3video.data.TalkFilm.Beh? = null,

        h3ImageScene: cz.promptlab.h3video.data.H3ImageScene? = null,

        rychlostScene: cz.promptlab.h3video.data.UpravaScene? = null,
    ) {
        val zadaniBehu = cz.promptlab.h3video.beh.ZadaniBehu(
            params = params, t2i = t2i, sbSpoustece = sbSpoustece, talkRefMods = talkRefMods,
            aioScene = aioScene, editScene = editScene, upscaleScene = upscaleScene, musicScene = musicScene,
            restoreScene = restoreScene, angleScene = angleScene, swapScene = swapScene,
            inpaintScene = inpaintScene, longScene = longScene, model3dScene = model3dScene,
            danceScene = danceScene, longMmScene = longMmScene, animateScene = animateScene,
            interpScene = interpScene, scailScene = scailScene, cnScene = cnScene, berniniScene = berniniScene,
            sbFilmScene = sbFilmScene, sbHudba = sbHudba, sbOstreni = sbOstreni, sbPost = sbPost,
            previsScene = previsScene, hlasScene = hlasScene, talkFilm = talkFilm, h3ImageScene = h3ImageScene,
            rychlostScene = rychlostScene,
        )

        zachyceni.get()?.let { slot ->
            slot[0] = Spusteni(zadaniBehu, images, talkAudios)
            return
        }
        if (isRunning) return
        job?.cancel()
        resetRun()
        volbaBehu = cz.promptlab.h3video.beh.OdhadCasu.volba(zadaniBehu)
        zadaniKartyBehu = zadaniKartyProDalsi.also { zadaniKartyProDalsi = "" }

        rozliseni = ""
        nodeClasses = emptyMap()
        plannedSteps = 0
        editRun = editScene != null
        editKlein = editScene?.motor == cz.promptlab.h3video.data.EditMotor.KLEIN
        editQwen21 = editScene?.motor == cz.promptlab.h3video.data.EditMotor.QWEN21
        upscaleRun = upscaleScene != null
        t2iRun = t2i
        h3ImageRun = h3ImageScene != null
        h3ImageUprava = h3ImageScene?.uprava == true
        h3ImageMrizka = h3ImageScene?.takeIf { it.storyboard }?.panely?.let { it.sloupcu to it.radku }

        verzeBehu.edit().putString("h3_mrizka", h3ImageMrizka?.let { "${it.first}x${it.second}" } ?: "").apply()
        sbListRun = t2i && cz.promptlab.h3video.comfy.T2iModel.zId(params.zimageModel) ==
            cz.promptlab.h3video.comfy.T2iModel.STORYBOARD
        sbListFaze = null
        sbListSpoustece = sbSpoustece
        musicRun = musicScene != null
        musicCover = musicScene?.predelava == true
        restoreRun = restoreScene != null
        angleRun = angleScene != null
        swapRun = swapScene != null
        inpaintRun = inpaintScene != null
        outpaintRun = inpaintScene?.rezim == cz.promptlab.h3video.data.InpaintRezim.ROZSIRIT
        runModel = "" to ""
        longRun = longScene != null
        model3dRun = model3dScene != null
        danceRun = danceScene != null
        animateRun = animateScene != null

        interpRun = interpScene != null || rychlostScene != null
        obnovaRun = interpScene?.rezim == cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT
        hlasRun = hlasScene != null
        scailRun = scailScene != null
        cnRun = cnScene != null || previsScene != null
        berniniRun = berniniScene != null
        longMmRun = longMmScene != null

        sbFilmRun = sbFilmScene != null || talkFilm != null
        hudbaRun = sbHudba != null
        ostreniRun = sbOstreni != null
        ostreniRegen = sbOstreni?.regen == true
        ostreniCast = 0; ostreniCasti = 1; ostreniSpojeni = false; ostreniPid = null; ostreniFaze = null
        postDruh = sbPost?.druh
        postSekundy = sbPost?.sekundy ?: 0.0
        postOd = 0L
        rodicBehu = sbPost?.zdrojId ?: sbOstreni?.zdrojId ?: sbHudba?.zdrojId ?: ""

        verzeBehu.edit()
            .putString("koren", sbPost?.koren ?: sbOstreni?.koren ?: sbHudba?.koren ?: "")
            .putString("upravy", sbPost?.upravy ?: sbOstreni?.upravy ?: sbHudba?.upravy ?: "")
            .putString("rodic", sbPost?.zdrojId ?: sbOstreni?.zdrojId ?: sbHudba?.zdrojId ?: "")
            .putFloat("post_sekundy", (sbPost?.sekundy ?: 0.0).toFloat())

            .putString("nazev", sbFilmScene?.nazev ?: talkFilm?.scena?.nazev.orEmpty())

            .putString("platno", (sbFilmScene ?: talkFilm?.scena)?.platno?.label ?: sbOstreni?.let { o ->
                cz.promptlab.h3video.comfy.SbOstreniBuilder.rozmeryNeboNic(o.rozmery)?.let { (w, h) ->
                    val k = cz.promptlab.h3video.comfy.SbOstreniBuilder.nasobek(w, h)
                    if (k > 1.0) cz.promptlab.h3video.comfy.SbOstreniBuilder.vystupniRozmer(w, k).toString() + "×" +
                        cz.promptlab.h3video.comfy.SbOstreniBuilder.vystupniRozmer(h, k) else null
                }
            } ?: "")

            .putString("plan", sbFilmScene?.let { sc ->
                runCatching { cz.promptlab.h3video.data.SbPlanDialogu.zmraz(sc) }
                    .onFailure { Log.w(TAG, "plan dialogu se nepodarilo zmrazit", it) }.getOrNull()
            } ?: talkFilm?.scenar?.plan.orEmpty())
            .apply()
        hudbaStylBehu = sbFilmScene?.hudbaStyl.orEmpty()
        longMmRetez = longMmScene
            ?.let { cz.promptlab.h3video.comfy.LongMmBuilder.nazevLatentu(it) }.orEmpty()
        aioRun = !editRun && !upscaleRun && !t2iRun && !musicRun && !restoreRun && !angleRun && !swapRun &&
            !inpaintRun && !longRun && !model3dRun && !danceRun && !longMmRun && !animateRun && !interpRun && !hlasRun && !scailRun && !cnRun && !berniniRun &&
            !sbFilmRun && !hudbaRun && !ostreniRun && !postRun &&
            (aioScene != null || params.mode == cz.promptlab.h3video.data.Mode.TALK)
        settings.activeAio = aioRun
        settings.activeEdit = editRun
        settings.activeUpscale = upscaleRun
        settings.activeT2i = t2iRun
        settings.activeMusic = musicRun
        settings.activeMusicCover = musicCover
        settings.activeRestore = restoreRun
        settings.activeAngle = angleRun
        settings.activeSwap = swapRun
        settings.activeInpaint = inpaintRun
        settings.activeLong = longRun
        settings.activeModel3d = model3dRun
        popisBehu = cz.promptlab.h3video.comfy.UlohyPocitace.popisAppky(
            params.mode.titleCesky,
            aioScene?.prompt?.takeIf { it.isNotBlank() } ?: h3ImageScene?.prompt?.takeIf { it.isNotBlank() } ?: params.prompt,
            mod = params.mode.name,
        )
        settings.activeDruh = when {
            danceRun -> "dance"
            animateRun -> "animate"
            interpRun -> "interp"
            hlasRun -> "hlas"
            scailRun -> "scail"
            cnRun -> "controlnet"
            berniniRun -> "bernini"
            longMmRun -> "longmm"
            ostreniRun -> "sbostreni"
            postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_AKCE -> "sbakce"
            postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY -> "sbtitulky"
            postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_RUCHY -> "sbruchy"
            hudbaRun -> "sbhudba"
            sbFilmRun -> "sbfilm"
            sbListRun -> "sblist"
            h3ImageRun -> "h3image"
            else -> ""
        }
        startedAt = System.currentTimeMillis()

        verzeBehu.edit().putLong("beh_od", startedAt).apply()
        label = if (h3ImageScene != null) {
            "H3 Image · " + when {
                h3ImageScene.storyboard -> t("Storyboard %d panelů").format(h3ImageScene.panely.pocet) + " · " +
                    h3ImageScene.rozmery.let { (w, h) -> "${w}×${h}" }
                h3ImageScene.uprava -> t("úprava") + " · " + h3ImageScene.velikost.label
                else -> h3ImageScene.rozmery.let { (w, h) -> "${w}×${h}" }
            }
        } else if (restoreScene != null) {
            t("Oprava fotky")
        } else if (swapScene != null) {
            t("Výměna tváře")
        } else if (inpaintScene?.rezim == cz.promptlab.h3video.data.InpaintRezim.ODSTRANIT) {
            t("Odstranit předmět") + " · " + inpaintScene.model.title
        } else if (inpaintScene != null) {
            t("Domalovat") + " · " + inpaintScene.model.title
        } else if (danceScene != null) {
            "Dance · " + danceScene.styl.title + " · " + danceScene.sekundy + " s"
        } else if (berniniScene != null) {
            t("Podle zadání") + " · " + "%.1f s".format(cz.promptlab.h3video.comfy.BerniniBuilder.sekund(berniniScene))
        } else if (previsScene != null) {
            t("Režie scény") + " · " + previsScene.sada.title + " · " + "%.0f s".format(previsScene.sekundy)
        } else if (cnScene != null) {
            t("Podle předlohy") + " · " + cnScene.predlohaDruh.title + " · " + "%.0f s".format(cnScene.predlohaDelka)
        } else if (scailScene != null) {
            t("Vyměnit postavu")
        } else if (hlasScene != null) {
            t("Změnit hlas") + " · " + hlasScene.hlasNazev
        } else if (rychlostScene != null) {
            rychlostScene.rychlostPopis
        } else if (interpScene != null) {
            if (interpScene.rezim == cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT) t("Obnovit detaily")
            else t("Zplynulit") + " · " + interpScene.nasobek + "×" + (if (interpScene.zpomalit) " · " + t("zpomaleně") else "")
        } else if (animateScene != null) {
            "Wan Animate · " + "%.1f s".format(animateScene.videoSekund)
        } else if (sbOstreni != null) {
            t("Film ze storyboardu") + " · " + (if (sbOstreni.regen) t("regenerace 2K") else t("doostření"))
        } else if (sbPost != null) {
            t("Film ze storyboardu") + " · " + (if (sbPost.druh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY)
                t("titulky") else t("akční střih"))
        } else if (sbHudba != null) {
            t("Film ze storyboardu") + " · " + t("hudba")
        } else if (sbFilmScene != null) {
            t("Film ze storyboardu") + " · " + "%.1f s".format(sbFilmScene.sekundy) +
                " · " + pocetUseku(sbFilmScene.useky.size)
        } else if (talkFilm != null) {
            talkFilm.scena.nazev + " · " + "%.1f s".format(talkFilm.sekundy) +
                " · " + pocetUseku(talkFilm.useky.size)
        } else if (longMmScene != null) {
            "Long MiniMax · " + longMmScene.rezim.title + " · " + longMmScene.sekundy + " s"
        } else if (musicScene != null) {
            t("Hudba") + " · " + musicScene.motor.title + " · " + musicScene.delka + " s"
        } else if (sbListRun) {

            cz.promptlab.h3video.data.Mode.SBLIST.title + " · " +
                cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.pomerProBeh(params.aspect).label
        } else if (t2i) {
            t("Obrázek") + " · " + params.aspect.label
        } else if (upscaleScene != null) {
            t("Zvětšit") + " · " + upscaleScene.grid
        } else if (editScene != null) {
            params.mode.short + " · " + editScene.resolution.label
        } else {
            (aioScene?.mode?.nazev ?: params.mode.short) + " · " + params.resolution.label +
                " · " + "%.1f".format(aioScene?.let { it.frames / 24f } ?: params.realSeconds) + " s"
        }

        runCatching { GenerationService.start(app) }
            .onFailure { Log.w(TAG, "sluzbu na popredi se nepodarilo spustit", it) }

        val snimek = snimekProDalsi.also { snimekProDalsi = null }
        snimekBehu = snimek
        job = scope.launch {
            runCatching {
                runGeneration(
                    params, images, talkAudios, aioScene, editScene,
                    upscaleScene, t2i, musicScene, restoreScene, angleScene, swapScene,
                    inpaintScene,
                    longScene, model3dScene, danceScene, longMmScene,
                    animateScene, interpScene, scailScene, cnScene, berniniScene,
                    sbFilmScene, sbHudba, sbOstreni, sbPost, previsScene, hlasScene,
                    talkRefMods = talkRefMods, talkFilm = talkFilm, h3ImageScene = h3ImageScene,
                    rychlostScene = rychlostScene,
                )
            }
                .onFailure { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    if (!kotlin.coroutines.coroutineContext.isActive) return@onFailure
                    Log.e(TAG, "generation failed", e)
                    fail((e as? ComfyException)?.userMessage ?: (e.message ?: t("Neznámá chyba")))
                }
        }

        val tentoJob = job
        tentoJob?.invokeOnCompletion {
            if (job === tentoJob) closeSocket()
            uvolniGrafikuPoBehu()

            if (snimek != null) {
                if (snimekBehu === snimek) snimekBehu = null
                runCatching { snimek.koren.deleteRecursively() }
            }
        }

        publish(Stage.UPLOADING, 0.01f)
    }

    private fun obnovDruh(druh: String) {
        danceRun = druh == "dance"
        animateRun = druh == "animate"
        interpRun = druh == "interp"
        hlasRun = druh == "hlas"
        scailRun = druh == "scail"
        cnRun = druh == "controlnet"
        berniniRun = druh == "bernini"
        longMmRun = druh == "longmm"
        sbFilmRun = druh == "sbfilm"
        hudbaRun = druh == "sbhudba"
        sbListRun = druh == "sblist"
        h3ImageRun = druh == "h3image"
        h3ImageUprava = false
        h3ImageMrizka = if (!h3ImageRun) null else verzeBehu.getString("h3_mrizka", "").orEmpty().split('x')
            .mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 }?.let { it[0] to it[1] }
        sbListFaze = null
        ostreniRun = druh == "sbostreni"
        postDruh = when (druh) {
            "sbakce" -> cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_AKCE
            "sbtitulky" -> cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY
            "sbruchy" -> cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_RUCHY
            else -> null
        }
        postSekundy = verzeBehu.getFloat("post_sekundy", 0f).toDouble()
        hudbaStylBehu = ""
    }

    private fun pocetUseku(n: Int): String = t(if (n == 1) "%d úsek" else if (n in 2..4) "%d úseky" else "%d úseků").format(n)

    fun resumeIfPending() {
        if (isRunning) return
        val pid = settings.activePromptId ?: return
        job?.cancel()
        job = scope.launch {

            val client = ComfyClient(settings.serverUrl)
            val known = withContext(Dispatchers.IO) { runCatching { client.promptKnown(pid) }.getOrNull() }
            if (known == false) {

                settings.activePromptId = null
                return@launch
            }

            if (known == null) return@launch
            resetRun()

            editRun = settings.activeEdit
            upscaleRun = settings.activeUpscale
            t2iRun = settings.activeT2i
            musicRun = settings.activeMusic
            musicCover = settings.activeMusicCover
            restoreRun = settings.activeRestore
            angleRun = settings.activeAngle
            swapRun = settings.activeSwap
            inpaintRun = settings.activeInpaint
            longRun = settings.activeLong
            model3dRun = settings.activeModel3d
            obnovDruh(settings.activeDruh)
            aioRun = !editRun && !upscaleRun && !t2iRun && !musicRun && !restoreRun && !angleRun &&
                !swapRun && !inpaintRun && !longRun && !model3dRun && !danceRun &&
                !animateRun && !interpRun && !hlasRun && !scailRun && !cnRun && !berniniRun && !longMmRun && !sbFilmRun && settings.activeAio
            nodeClasses = if (aioRun || editRun || upscaleRun || t2iRun || musicRun ||
                restoreRun || angleRun || swapRun || inpaintRun || longRun || model3dRun ||
                danceRun || animateRun || interpRun || hlasRun || scailRun || cnRun || berniniRun || longMmRun || sbFilmRun ||
                ostreniRun || postRun || hudbaRun || h3ImageRun
            ) {
                withContext(Dispatchers.IO) {
                    runCatching {
                        client.queuedGraph(pid)?.let {
                            when {
                                h3ImageRun -> cz.promptlab.h3video.comfy.H3ImageBuilder.nodeClasses(it)
                                restoreRun -> RestoreBuilder.nodeClasses(it)
                                angleRun -> AngleBuilder.nodeClasses(it)
                                swapRun -> FaceSwapBuilder.nodeClasses(it)
                                inpaintRun -> InpaintBuilder.nodeClasses(it)
                                musicRun -> cz.promptlab.h3video.comfy.HudbaBuilder.nodeClasses(it)
                                t2iRun -> ZImageBuilder.nodeClasses(it)
                                upscaleRun -> DlssBuilder.nodeClasses(it)
                                editRun -> EditFaze.nodeClasses(it)
                                else -> AioBuilder.nodeClasses(it)
                            }
                        }
                    }.getOrNull().orEmpty()
                }
            } else emptyMap()
            h3ImageUprava = h3ImageRun && nodeClasses[cz.promptlab.h3video.comfy.H3ImageBuilder.N_FOTKA] == "LoadImage"

            startedAt = zacatekObnovenehoBehu(verzeBehu.getLong("beh_od", 0L), System.currentTimeMillis())
            label = settings.activeLabel
            rozliseni = verzeBehu.getString("beh_rozliseni", "").orEmpty()

            logSince = if (verzeBehu.contains("beh_log")) verzeBehu.getString("beh_log", "").orEmpty().ifBlank { null }
            else runCatching { withContext(Dispatchers.IO) { client.nodeWarnings().lastOrNull()?.first } }.getOrNull()

            publish(Stage.QUEUED, 0.05f, note = t("Navazuji na rozdělané generování"))

            runCatching { GenerationService.start(app) }
                .onFailure { Log.w(TAG, "sluzbu na popredi se nepodarilo spustit", it) }
            runCatching {

                verzeBehu.getString("beh_klient", "").orEmpty().ifBlank { null }?.let {
                    cz.promptlab.h3video.comfy.UlohyPocitace.prevezmiKlienta(it)
                    clientId = it
                }
                connectSocket(client, pid)
                watch(client, pid)
                finishFromHistory(client, pid, null)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (!kotlin.coroutines.coroutineContext.isActive) return@onFailure
                fail((e as? ComfyException)?.userMessage ?: e.message ?: t("Nepodařilo se navázat na generování"))
            }
        }
        job?.invokeOnCompletion { uvolniGrafikuPoBehu() }
    }

    fun cancel() {
        val pid = (_state.value as? GenState.Running)?.promptId
        job?.cancel()
        scope.launch {
            val client = ComfyClient(settings.serverUrl)
            if (pid != null) {
                client.deleteFromQueue(pid)
                client.interrupt(pid)
            }
        }
        closeSocket()
        settings.activePromptId = null
        _state.value = GenState.Idle
        GenerationService.stop(app)
    }

    fun dismissResult() {
        if (_state.value is GenState.Done || _state.value is GenState.Failed) {
            _state.value = GenState.Idle
        }
    }

    fun retryDownload() {
        val pid = settings.activePromptId ?: return
        if (isRunning) return
        resetRun()

        editRun = settings.activeEdit
        upscaleRun = settings.activeUpscale
        t2iRun = settings.activeT2i
        musicRun = settings.activeMusic
        musicCover = settings.activeMusicCover
        restoreRun = settings.activeRestore
        angleRun = settings.activeAngle
        swapRun = settings.activeSwap
        inpaintRun = settings.activeInpaint
        longRun = settings.activeLong
        model3dRun = settings.activeModel3d
        obnovDruh(settings.activeDruh)
        aioRun = !editRun && !upscaleRun && !t2iRun && !musicRun && !restoreRun && !angleRun &&
            !swapRun && !inpaintRun && !longRun && !model3dRun && !danceRun &&
            !animateRun && !interpRun && !hlasRun && !scailRun && !cnRun && !berniniRun && !longMmRun && !sbFilmRun && settings.activeAio
        label = settings.activeLabel
        rozliseni = ""
        startedAt = System.currentTimeMillis()

        runCatching { GenerationService.start(app) }
            .onFailure { Log.w(TAG, "sluzbu na popredi se nepodarilo spustit", it) }
        job = scope.launch {
            runCatching {
                val client = ComfyClient(settings.serverUrl)
                finishFromHistory(client, pid, null)
            }.onFailure {

                if (it is kotlinx.coroutines.CancellationException) throw it
                if (!kotlin.coroutines.coroutineContext.isActive) return@onFailure
                fail(
                    (it as? ComfyException)?.userMessage ?: it.message ?: t("Stažení se nepovedlo"),
                    canRetryDownload = true,
                )
            }
        }

        publish(Stage.DOWNLOADING, 0.90f)
    }

    private suspend fun runGeneration(
        params: GenParams,
        images: List<File>,
        talkAudios: List<File> = emptyList(),
        aioScene: cz.promptlab.h3video.data.AioScene? = null,
        editScene: cz.promptlab.h3video.data.ImageEditScene? = null,
        upscaleScene: cz.promptlab.h3video.data.UpscaleScene? = null,
        t2i: Boolean = false,
        musicScene: cz.promptlab.h3video.data.MusicScene? = null,
        restoreScene: cz.promptlab.h3video.data.RestoreScene? = null,
        angleScene: cz.promptlab.h3video.data.AngleScene? = null,
        swapScene: cz.promptlab.h3video.data.FaceSwapScene? = null,
        inpaintScene: cz.promptlab.h3video.data.InpaintScene? = null,
        longScene: cz.promptlab.h3video.data.LongScene? = null,
        model3dScene: cz.promptlab.h3video.data.Model3dScene? = null,
        danceScene: cz.promptlab.h3video.data.DanceScene? = null,
        longMmScene: cz.promptlab.h3video.data.LongMmScene? = null,
        animateScene: cz.promptlab.h3video.data.AnimateScene? = null,
        interpScene: cz.promptlab.h3video.data.VylepseniScene? = null,
        scailScene: cz.promptlab.h3video.data.UpravaScene? = null,
        cnScene: cz.promptlab.h3video.data.UpravaScene? = null,
        berniniScene: cz.promptlab.h3video.data.UpravaScene? = null,
        sbFilmScene: cz.promptlab.h3video.data.SbFilmScene? = null,
        sbHudba: cz.promptlab.h3video.data.SbHudbaZadani? = null,
        sbOstreni: cz.promptlab.h3video.data.SbOstreniZadani? = null,
        sbPost: cz.promptlab.h3video.data.SbPostprodukceZadani? = null,
        previsScene: cz.promptlab.h3video.data.PrevisScene? = null,
        hlasScene: cz.promptlab.h3video.data.UpravaScene? = null,
        talkRefMods: List<String> = emptyList(),
        talkFilm: cz.promptlab.h3video.data.TalkFilm.Beh? = null,
        h3ImageScene: cz.promptlab.h3video.data.H3ImageScene? = null,
        rychlostScene: cz.promptlab.h3video.data.UpravaScene? = null,
    ) {
        val client = ComfyClient(settings.serverUrl)

        if (settings.higgsUrl.isNotBlank()) {
            publish(Stage.UPLOADING, 0.015f, note = t("Uvolňuji grafiku po Higgsi"))
            val drziGrafiku = withContext(Dispatchers.IO) {
                val nicNespoustel = runCatching { HiggsLauncher(settings.higgsUrl).stopNicNespoustel() }.getOrNull()

                cz.promptlab.h3video.higgs.HiggsDrzeni.drziGrafiku(
                    settings.higgsUrl, nicNespoustel,
                    bezi = { cz.promptlab.h3video.higgs.HiggsClient(settings.higgsUrl, settings.higgsToken).isAliveRychle() },
                    pauza = { delay(1_500) },
                )
            }

            withContext(Dispatchers.IO) {
                runCatching {
                    val l = HiggsLauncher(settings.higgsUrl)
                    if (l.dramaStav()?.nacteno == true) {
                        publish(Stage.UPLOADING, 0.016f, note = t("Uvolňuji paměť po Dramě"))
                        l.dramaUvolni()
                    }
                }
            }

            fun host(u: String) = u.substringAfter("://").substringBefore('/').substringBefore(':').trim().lowercase()
            if (drziGrafiku && host(settings.higgsUrl) == host(settings.serverUrl)) {

                publish(Stage.UPLOADING, 0.015f, note = t("Higgs dál drží grafiku – video poběží pomalu."))
                delay(2_000)
            }
        }

        awaitServer(client)

        uvolniPametKdyzTreba(
            client,
            vzdycky = model3dScene != null || longScene != null ||

                danceScene != null ||

                animateScene != null ||

                scailScene != null ||

                cnScene != null || previsScene != null ||

                berniniScene != null ||

                longMmScene != null ||
                sbFilmScene != null || talkFilm != null ||
                sbHudba != null ||

                sbListRun ||

                sbOstreni != null ||
                musicScene != null ||

                h3ImageScene != null,
        )

        withContext(Dispatchers.IO) { client.zajistiTempSlozku() }

        if (sbOstreni != null) {
            if (sbOstreni.regen) runRegen(client, params, sbOstreni) else runOstreni(client, params, sbOstreni)
            return
        }

        if (sbPost != null) {
            runPostprodukce(client, params, sbPost)
            return
        }

        val templateName = when {
            editScene != null -> null
            h3ImageScene != null -> null
            upscaleScene != null -> null
            t2i -> null
            musicScene != null -> null
            restoreScene != null -> null
            swapScene != null -> null
            inpaintScene != null -> null
            longScene != null -> null
            longMmScene != null -> null
            sbFilmScene != null -> null
            talkFilm != null -> null
            sbHudba != null -> null
            model3dScene != null -> null
            animateScene != null -> null
            interpScene != null -> null
            hlasScene != null -> null
            rychlostScene != null -> null
            scailScene != null -> null
            cnScene != null -> null
            previsScene != null -> null
            berniniScene != null -> null
            aioScene != null -> aioScene.sablona.takeIf { it.isNotEmpty() }
            params.mode == cz.promptlab.h3video.data.Mode.TALK -> "r2v.json"
            else -> null
        }
        val templateText = templateName?.let { fetchTemplate(client, it) }

        publish(Stage.UPLOADING, 0.02f)

        val vstupy = if (inpaintScene?.rezim == cz.promptlab.h3video.data.InpaintRezim.ODSTRANIT)
            withContext(Dispatchers.IO) {
                runCatching { cz.promptlab.h3video.data.OdstraneniSoubory.priprav(images) }
                    .getOrElse {
                        throw ComfyException(
                            "remove box", t("Začmárej prstem předmět, který má zmizet."),
                        )
                    }
            }
        else images
        val needed = if (params.mode == cz.promptlab.h3video.data.Mode.TALK || talkFilm != null || aioScene != null || previsScene != null) vstupy
        else vstupy.take(params.imageSlots)
        val nactene = needed.map { f ->
            readImage(f) ?: throw ComfyException(
                "image unreadable", t("Obrázek se nepodařilo načíst. Zkus vybrat jiný.")
            )
        }

        val payloads = if (sbFilmScene?.seStoryboardem == true && nactene.isNotEmpty()) {
            val repliky = sbFilmScene.panely.flatMap { p -> cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).map { it.second } }
            listOf(SbBublinyServer.vycisti(client, clientId, nactene[0], repliky) { b ->
                uploadWithRetry(client, b, refName(b), 0.025f)
            }) + nactene.drop(1)
        } else nactene

        val names = payloads.mapIndexed { i, bytes ->
            uploadWithRetry(client, bytes, refName(bytes), 0.03f + 0.02f * i)
        }

        val videoName = (aioScene?.uploadVideo ?: longScene?.uploadVideo
            ?: longMmScene?.uploadVideo)
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }

        val hudbaPredloha = musicScene?.takeIf { it.predelava }?.predloha
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()

        val danceHudba = danceScene?.hudba
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()

        val animateVideo = animateScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val interpVideo = interpScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val hlasVideo = hlasScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val hlasUkazka = hlasScene?.hlasVzorek
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val rychlostVideo = rychlostScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val scailVideo = scailScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val cnVideo = cnScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()
        val berniniVideo = berniniScene?.video
            ?.let { uploadMediaWithRetry(client, it, 0.05f) }.orEmpty()

        val talkNames = talkAudios.mapIndexed { i, f ->
            uploadMediaWithRetry(client, f, 0.05f + 0.005f * i)
        }

        val sbStopy = talkFilm?.stopy ?: sbFilmScene?.let { cz.promptlab.h3video.data.SbDialogy.planuj(it) }.orEmpty()

        val telefonni = sbStopy.flatMap { it.umisteni }.filter { it.telefon }.map { it.soubor }.toSet()
        val sbNahravky = sbStopy.flatMap { it.umisteni }.map { it.soubor }.distinct()
            .associateWith { f ->

                val k = withContext(Dispatchers.IO) {
                    val tel = f in telefonni
                    val cil = File(File(app.cacheDir, "nahravky_h3"), cz.promptlab.h3video.data.SbTelefon.nazevUpravy(f, tel))
                    runCatching { cz.promptlab.h3video.data.SbTelefon.uprav(f, cil, tel) }.getOrDefault(false).let { if (it) cil else f }
                }
                uploadMediaWithRetry(client, k, 0.05f)
            }

        val seed = if (params.randomSeed) Random.nextLong(1, 999_999_999_999_999L) else params.seed
        val effective = params.copy(seed = seed)

        val zadani = cz.promptlab.h3video.beh.ZadaniBehu(
            params = params, t2i = t2i, sbSpoustece = sbListSpoustece, talkRefMods = talkRefMods,
            aioScene = aioScene, editScene = editScene, upscaleScene = upscaleScene, musicScene = musicScene,
            restoreScene = restoreScene, angleScene = angleScene, swapScene = swapScene, inpaintScene = inpaintScene,
            longScene = longScene, model3dScene = model3dScene, danceScene = danceScene,
            longMmScene = longMmScene, animateScene = animateScene, interpScene = interpScene, scailScene = scailScene,
            cnScene = cnScene, berniniScene = berniniScene, sbFilmScene = sbFilmScene, sbHudba = sbHudba,
            sbOstreni = sbOstreni, sbPost = sbPost, previsScene = previsScene, hlasScene = hlasScene,
            talkFilm = talkFilm, h3ImageScene = h3ImageScene, rychlostScene = rychlostScene,
        )
        val nahrane = cz.promptlab.h3video.beh.NahraneSoubory(
            obrazky = names, video = videoName, hudbaPredloha = hudbaPredloha,
            danceHudba = danceHudba, animateVideo = animateVideo, interpVideo = interpVideo, hlasVideo = hlasVideo,
            hlasUkazka = hlasUkazka, scailVideo = scailVideo, cnVideo = cnVideo, berniniVideo = berniniVideo,
            talkZvuky = talkNames, sbNahravky = sbNahravky, rychlostVideo = rychlostVideo,
        )
        val hotovy = withContext(Dispatchers.IO) {
            cz.promptlab.h3video.beh.StavbaGrafu.sestav(
                zadani, effective, nahrane, cz.promptlab.h3video.beh.KomfyUzly(client), platformaBehu(client), templateText,
            )
        }
        val workflow = hotovy.graf
        hotovy.vylepseneZadani?.let { vylepseneZadani = it }
        plannedSteps = hotovy.planovaneKroky

        runModel = RunModel.zGrafu(workflow)
        nodeClasses = hotovy.tridyUzlu
        zajistiModely(workflow)
        val promptId = UUID.randomUUID().toString().lowercase()

        logSince = runCatching { client.nodeWarnings().lastOrNull()?.first }.getOrNull()
        publish(Stage.QUEUED, 0.06f)
        rozliseni = runCatching { cz.promptlab.h3video.comfy.RozliseniGrafu.text(workflow) }.getOrDefault("")
        submitWithRetry(client, workflow, promptId)

        if (!kotlin.coroutines.coroutineContext.isActive) {
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching {
                    client.deleteFromQueue(promptId)
                    client.interrupt(promptId)
                }
            }
            throw kotlinx.coroutines.CancellationException("zruseno behem odeslani")
        }

        settings.activePromptId = promptId
        settings.activeLabel = label
        settings.activePrompt = effective.prompt
        settings.activeSeed = seed
        settings.activeMode = effective.mode.name

        connectSocket(client, promptId)
        watch(client, promptId)

        finishFromHistory(client, promptId, effective)
    }

    private val hlavyPamet = java.util.concurrent.ConcurrentHashMap<String, List<cz.promptlab.h3video.data.SbTvareListu.Hlava>>()

    private suspend fun hlavyNaListu(s: cz.promptlab.h3video.data.SbFilmScene, names: List<String>): List<cz.promptlab.h3video.data.SbTvareListu.Hlava> {
        if (!settings.claudePise || !cz.promptlab.h3video.data.SbTvareListu.plati(s) || names.isEmpty()) return emptyList()

        val klic = cz.promptlab.h3video.beh.PredkrokyFilmu.klicHlav(s, names) ?: return emptyList()
        hlavyPamet[klic]?.let { return it }
        val hlavy = withContext(Dispatchers.IO) {
            cz.promptlab.h3video.beh.PredkrokyFilmu.hlavyNaListu(s, names) { telo -> HiggsLauncher(settings.higgsUrl, claudePokyny = settings.claudePokyny, jenMistni = !settings.claudeZapnuty).claudePis(telo) }
        }
        if (hlavy.isNotEmpty()) hlavyPamet[klic] = hlavy
        return hlavy
    }

    private fun doPasmaListu(x: Float): Float = POCATEK_KRESLENI_LISTU + x * (0.90f - POCATEK_KRESLENI_LISTU) / 0.90f

    private const val POCATEK_KRESLENI_LISTU = 0.15f

    private fun preskocVylepseni(text: String) {
        vylepseniPreskoceno = t(text)
        publish(Stage.ENCODING, 0.03f)
    }

    private fun platformaBehu(client: ComfyClient) = object : cz.promptlab.h3video.beh.PlatformaBehu {
        override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String = navrhAPockej(client, wf, postup)
        override fun faze(poznamka: String?, postup: Float?) {
            sbListFaze = poznamka
            if (postup != null) publish(Stage.ENCODING, postup, note = poznamka)
        }
        override fun konecPredkroku() { queuePos = -1 }
        override fun vylepseniPreskoceno(text: String) = preskocVylepseni(text)
        override fun rozmeryObrazku(f: File): Pair<Int, Int>? = cz.promptlab.h3video.util.ImageUtils.rozmery(f)
        override suspend fun hlavyNaListu(
            scena: cz.promptlab.h3video.data.SbFilmScene, jmena: List<String>,
        ): List<cz.promptlab.h3video.data.SbTvareListu.Hlava> = this@GenerationEngine.hlavyNaListu(scena, jmena)
    }

    private suspend fun navrhAPockej(client: ComfyClient, wf: JSONObject, postup: Float): String {
        val pid = UUID.randomUUID().toString().lowercase()
        submitWithRetry(client, wf, pid)
        try {
            var neznama = 0
            lastContactAt = System.currentTimeMillis()
            while (true) {
                val h = withContext(Dispatchers.IO) { client.history(pid) }
                if (h != null) {
                    lastContactAt = System.currentTimeMillis()
                    queuePos = 0
                    val st = h.optJSONObject("status")
                    if (st?.optString("status_str") == "error") throw ComfyException(
                        "navrh", extractError(st) ?: t("Návrh záběrů na serveru selhal."),
                    )
                    val text = h.optJSONObject("outputs")
                        ?.optJSONObject(cz.promptlab.h3video.comfy.ImagePromptBuilder.N_PREVIEW)?.optJSONArray("text")
                    if (text != null && text.length() > 0) return text.getString(0)
                } else {
                    val pos = withContext(Dispatchers.IO) { client.queuePosition(pid) }
                    if (pos >= 0) {
                        neznama = 0
                        lastContactAt = System.currentTimeMillis()
                        queuePos = pos
                    } else when (withContext(Dispatchers.IO) { client.promptKnown(pid) }) {
                        true -> { neznama = 0; lastContactAt = System.currentTimeMillis() }
                        false -> if (++neznama >= LOST_POLLS_LIMIT) throw ComfyException(
                            "prompt lost",
                            t("Server ComfyUI se mezitím restartoval a rozdělaná " +
                                "úloha se ztratila.\n\nSpusť generování znovu."),
                        )
                        null -> Unit
                    }
                }
                val ticho = System.currentTimeMillis() - lastContactAt > 25_000
                publish(
                    if (queuePos > 0) Stage.QUEUED else Stage.ENCODING, postup,
                    note = if (ticho) t("Telefon je bez spojení se serverem – generování na počítači běží dál.") else sbListFaze,
                    offline = ticho,
                )
                delay(1500L)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            withContext(kotlinx.coroutines.NonCancellable) { runCatching { client.deleteFromQueue(pid) } }
            throw e
        }
    }

    private suspend fun runOstreni(
        client: ComfyClient,
        params: GenParams,
        z: cz.promptlab.h3video.data.SbOstreniZadani,
    ) {

        val krok = cz.promptlab.h3video.beh.VicekrokoveBehy.ostreni(
            z, cz.promptlab.h3video.beh.KomfyUzly(client), castiBehu(client),
        )
        val effective = params.copy(seed = z.seed)
        odesliHlavni(client, krok.wf, effective)
        krok.praceCelkem?.let { zapisTempoOstreni(it) }
        finishFromHistory(client, settings.activePromptId ?: return, effective)
    }

    private suspend fun runRegen(
        client: ComfyClient,
        params: GenParams,
        z: cz.promptlab.h3video.data.SbOstreniZadani,
    ) {
        val krok = cz.promptlab.h3video.beh.VicekrokoveBehy.regen(
            z, cz.promptlab.h3video.beh.KomfyUzly(client), castiBehu(client),
        )
        val effective = params.copy(seed = z.seed)
        odesliHlavni(client, krok.wf, effective)
        finishFromHistory(client, settings.activePromptId ?: return, effective)
    }

    private fun castiBehu(client: ComfyClient) = object : cz.promptlab.h3video.beh.VicekrokoveBehy.CastiBehu {
        override suspend fun odesliCast(wf: JSONObject): String = this@GenerationEngine.odesliCast(client, wf)
        override suspend fun historie(promptId: String): JSONObject? =
            withContext(Dispatchers.IO) { client.history(promptId) }
        override suspend fun zajistiRam(odhad: Long, poznamka: String?) {
            zajistiRamProOstreni(client, odhad, poznamka)
            ostreniCastOd = System.currentTimeMillis()
        }
        override fun stav(cast: Int, casti: Int, spojeni: Boolean, zbyva: Double, poznamka: String?) {
            ostreniCast = cast; ostreniCasti = casti; ostreniSpojeni = spojeni; ostreniZbyva = zbyva
            ostreniCastOd = System.currentTimeMillis()
            if (poznamka != null) ostreniFaze = poznamka
            if (spojeni) publish(Stage.MUXING, 0.86f, note = ostreniFaze)
        }
        override fun hotovaPrace(prace: Double) = zapisTempoOstreni(prace)
        override fun rozliseni(text: String) { rozliseni = text }
    }

    private suspend fun odesliCast(client: ComfyClient, wf: JSONObject): String {
        resetRun()
        nodeClasses = cz.promptlab.h3video.comfy.SbOstreniBuilder.nodeClasses(wf)
        zajistiModely(wf)
        val pid = UUID.randomUUID().toString().lowercase()
        logSince = runCatching { client.nodeWarnings().lastOrNull()?.first }.getOrNull()
        publish(Stage.QUEUED, 0.06f)
        submitWithRetry(client, wf, pid)
        ostreniPid = pid
        if (!kotlin.coroutines.coroutineContext.isActive) {
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { client.deleteFromQueue(pid); client.interrupt(pid) }
            }
            throw kotlinx.coroutines.CancellationException("zruseno behem odeslani")
        }
        closeSocket()
        connectSocket(client, pid)
        watch(client, pid)
        closeSocket()
        return pid
    }

    private suspend fun odesliHlavni(client: ComfyClient, wf: JSONObject, effective: GenParams) {
        resetRun()
        nodeClasses = cz.promptlab.h3video.comfy.SbOstreniBuilder.nodeClasses(wf)
        runModel = "" to ""
        plannedSteps = 0
        zajistiModely(wf)
        val pid = UUID.randomUUID().toString().lowercase()
        logSince = runCatching { client.nodeWarnings().lastOrNull()?.first }.getOrNull()
        publish(Stage.QUEUED, 0.06f)
        submitWithRetry(client, wf, pid)
        if (!kotlin.coroutines.coroutineContext.isActive) {
            withContext(kotlinx.coroutines.NonCancellable) {
                runCatching { client.deleteFromQueue(pid); client.interrupt(pid) }
            }
            throw kotlinx.coroutines.CancellationException("zruseno behem odeslani")
        }
        ostreniPid = null
        settings.activePromptId = pid
        settings.activeLabel = label
        settings.activePrompt = effective.prompt
        settings.activeSeed = effective.seed
        settings.activeMode = effective.mode.name
        closeSocket()
        connectSocket(client, pid)
        watch(client, pid)
    }

    private suspend fun zajistiRamProOstreni(client: ComfyClient, odhad: Long, poznamka: String? = null) {
        cz.promptlab.h3video.beh.VicekrokoveBehy.zajistiRam(client, odhad, poznamka) { text, faze ->
            when (faze) {
                cz.promptlab.h3video.beh.VicekrokoveBehy.FazeRam.FRONTA -> publish(Stage.QUEUED, 0.06f, note = text)
                cz.promptlab.h3video.beh.VicekrokoveBehy.FazeRam.UVOLNUJI -> publish(Stage.UPLOADING, 0.03f, note = text)
                cz.promptlab.h3video.beh.VicekrokoveBehy.FazeRam.STACI -> publish(Stage.REFERENCES, progressNow(), note = text)
            }
        }
    }

    private val verzeBehu by lazy { app.getSharedPreferences("verze_behu", Context.MODE_PRIVATE) }

    private suspend fun runPostprodukce(
        client: ComfyClient,
        params: GenParams,
        z: cz.promptlab.h3video.data.SbPostprodukceZadani,
    ) {
        val krok = cz.promptlab.h3video.beh.VicekrokoveBehy.postprodukce(z, cz.promptlab.h3video.beh.KomfyUzly(client))
        val effective = params.copy(seed = z.seed)
        postOd = System.currentTimeMillis()
        odesliHlavni(client, krok.wf, effective)
        finishFromHistory(client, settings.activePromptId ?: return, effective)
    }

    private fun ulozCasyTitulku(outputs: JSONObject) {
        runCatching {
            val zprava = outputs.optJSONObject(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.N_UZEL)
                ?.optJSONArray("text")?.optString(0)?.takeIf { it.isNotBlank() } ?: return
            val casy = JSONObject(zprava).optJSONArray("casy_replik") ?: return
            val korenId = verzeBehu.getString("koren", "").orEmpty().ifBlank { return }
            val koren = history.all().firstOrNull { it.id == korenId } ?: return
            val plan = koren.planDialogu.takeIf { it.isNotBlank() }?.let { JSONObject(it) } ?: return
            history.update(koren.copy(casyTitulku = cz.promptlab.h3video.data.TitulkyCasy.zeServeru(koren.casyTitulku, plan, casy)))
        }
    }

    private fun postFaze(): String? {
        val druh = postDruh ?: return null
        if (currentNode == null) return null
        return when (druh) {
            cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY -> t("Přidávám titulky")
            cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_RUCHY -> t("Přidávám ruchy")
            else -> t("Stříhám")
        }
    }

    private val odhadyOstreni by lazy { app.getSharedPreferences("odhady_ostreni", Context.MODE_PRIVATE) }

    private fun zapisTempoOstreni(prace: Double) {
        if (prace <= 0.0 || ostreniCastOd <= 0L) return
        val s = (System.currentTimeMillis() - ostreniCastOd) / 1000.0
        if (s <= 0.0) return
        val nove = s / prace
        val klic = if (ostreniRegen) "regen_s_na_mpx" else "s_na_mpx"
        val stare = odhadyOstreni.getFloat(klic, 0f).toDouble()
        val tempo = if (stare <= 0.0) nove else stare * 0.5 + nove * 0.5
        odhadyOstreni.edit().putFloat(klic, tempo.toFloat()).apply()
    }

    private fun uvolniGrafikuPoBehu() {
        scope.launch {
            runCatching {
                val client = ComfyClient(settings.serverUrl)
                val stats = client.systemStats()
                if (!ComfyClient.smiUvolnit(stats)) return@launch
                client.freeMemory()
                Log.i(TAG, "po behu uvolnena pamet grafiky")
            }.onFailure { Log.w(TAG, "uvolneni grafiky po behu se nepodarilo", it) }
        }
    }

    private suspend fun uvolniPametKdyzTreba(client: ComfyClient, vzdycky: Boolean = false) {
        val stats = withContext(Dispatchers.IO) { runCatching { client.systemStats() }.getOrNull() }
            ?: return

        if (ComfyClient.maAimdo(stats) && !ComfyClient.bezPinnedMemory(stats)) {
            Log.i(TAG, "server jede s comfy-aimdo a pinned memory, /free se nevola")
            return
        }
        val pred = ComfyClient.vramZe(stats) ?: return
        val (volnoPred, celkem) = pred
        if (!vzdycky && volnoPred.toDouble() / celkem >= 0.60) return

        publish(Stage.UPLOADING, 0.018f, note = t("Uvolňuji paměť grafiky"))
        val po = withContext(Dispatchers.IO) {
            runCatching {
                client.freeMemory()

                kotlinx.coroutines.delay(1200)
                client.vram()
            }.getOrNull()
        } ?: return
        val (volnoPo, _) = po
        val gb = { b: Long -> b.toDouble() / (1024 * 1024 * 1024) }
        Log.i(
            TAG,
            "VRAM pred %.1f GB, po uvolneni %.1f GB z %.1f GB".format(
                gb(volnoPred), gb(volnoPo), gb(celkem)
            )
        )

        if (volnoPo.toDouble() / celkem < 0.55) {
            publish(
                Stage.UPLOADING, 0.02f,
                note = t("Na grafice je volných jen %.1f z %.1f GB — něco jiného na počítači ji drží. Generování bude pomalejší.").format(
                    gb(volnoPo), gb(celkem)
                ),
            )
        }
    }

    private suspend fun fetchTemplate(client: ComfyClient, jmeno: String): String {
        publish(Stage.UPLOADING, 0.018f, note = t("Stahuji šablonu ze serveru"))
        val cacheFile = File(File(app.filesDir, "templates"), jmeno)
        var lastError: Throwable? = null
        repeat(5) { attempt ->
            val result = withContext(Dispatchers.IO) {
                runCatching { client.workflowTemplate(jmeno) }
            }
            result.onSuccess { text ->
                withContext(Dispatchers.IO) {
                    runCatching {
                        cacheFile.parentFile?.mkdirs()
                        cacheFile.writeText(text)
                    }
                }
                return text
            }.onFailure { e ->
                if (e is ComfyException && e.message?.endsWith(" 404") == true) throw e
                lastError = e
            }
            delay((2000L * (attempt + 1)).coerceAtMost(10_000L))
        }
        val zaloha = withContext(Dispatchers.IO) {
            runCatching { cacheFile.takeIf { it.exists() }?.readText() }.getOrNull()
        }
        if (zaloha != null) {
            publish(
                Stage.UPLOADING, 0.02f,
                note = t("Server šablonu nevydal – použila se poslední známá kopie.")
            )
            return zaloha
        }
        throw ComfyException(
            "template", (lastError as? ComfyException)?.userMessage
                ?: t("Server nevydal šablonu %s. Zkontroluj, že je " +
                    "v ComfyUI nainstalovaný balík ComfyUI-ALLinONE-MinimaxH3.").format(jmeno)
        )
    }

    private suspend fun awaitServer(client: ComfyClient) {
        if (withContext(Dispatchers.IO) { client.isAlive() }) return

        if (withContext(Dispatchers.IO) { client.launcherStav() } == "running") return

        val ts = cz.promptlab.h3video.util.Tailscale.zajisti(app, settings.serverUrlRaw) {
            publish(Stage.STARTING, 0.004f, note = it, offline = true)
        }
        if (ts == cz.promptlab.h3video.util.Tailscale.Vysledek.ZAPNUTO &&
            withContext(Dispatchers.IO) { client.isAlive() }
        ) return
        val zacatekPokusu = System.currentTimeMillis()
        var pauza = 5_000L
        while (true) {
            if (withContext(Dispatchers.IO) { client.isAlive() }) return
            val launched = withContext(Dispatchers.IO) { client.requestServerStart() }
            if (launched || withContext(Dispatchers.IO) { client.launcherAlive() }) break
            if (System.currentTimeMillis() - zacatekPokusu > 240_000) throw ComfyException(
                "launcher offline",
                t("Počítač neodpovídá.\n\n" +
                    "Zkontroluj, že je zapnutý a přihlášený a že máš v telefonu " +
                    "zapnutý Tailscale.\n\nAdresa: %s").format(settings.serverUrlRaw)
            )

            val bezVpn = cz.promptlab.h3video.comfy.TailnetAdresa.jeTailnet(settings.serverUrlRaw) &&
                cz.promptlab.h3video.util.Tailscale.nainstalovany(app) && !cz.promptlab.h3video.util.Tailscale.vpnBezi(app)
            publish(
                Stage.STARTING, 0.004f, offline = true,
                note = if (bezVpn) cz.promptlab.h3video.util.Tailscale.hlaskaNepodarilo()
                else t("Počítač zatím neodpovídá, zkouším to znovu…"),
            )
            delay(pauza)
            pauza = (pauza * 2).coerceAtMost(30_000L)
        }
        publish(
            Stage.STARTING, 0.005f,
            note = t("Zapínám ComfyUI na počítači")
        )

        val startedWaiting = System.currentTimeMillis()
        while (true) {
            val waited = ((System.currentTimeMillis() - startedWaiting) / 1000).toInt()
            if (waited > SERVER_WAIT_SECONDS) throw ComfyException(
                "server offline",
                t("ComfyUI se nerozjelo ani po %d minutách.\n\n" +
                    "Na počítači se podívej do složky s logy spouštěče ComfyUI.\n\n" +
                    "Adresa serveru: %s").format(SERVER_WAIT_SECONDS / 60, settings.serverUrl)
            )
            publish(
                Stage.STARTING,

                0.005f,
                note = t("ComfyUI se na počítači spouští – načítá uzly a modely " +
                    "(%d s). Jakmile bude hotové, generování se rozjede samo.").format(waited)
            )
            delay(3000)
            if (withContext(Dispatchers.IO) { client.isAlive() }) {
                publish(Stage.UPLOADING, 0.02f, note = t("Server je připravený, pokračuji."))
                return
            }
        }
    }

    private fun skutecneRozmery(soubor: File, obrazek: Boolean): String? = runCatching {
        val r = if (obrazek) cz.promptlab.h3video.util.ImageUtils.rozmery(soubor)
        else cz.promptlab.h3video.util.ImageUtils.rozmeryVidea(soubor)
        r?.let { (w, h) -> "${w}×$h" }
    }.getOrNull()

    private fun refName(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest(bytes)
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }

        val ext = if (bytes.size > 4 && bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte()
        ) "png" else "jpg"
        return "ref_$hex.$ext"
    }

    private fun mediaName(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            var r: Int
            while (input.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        val hex = md.digest().take(8).joinToString("") { "%02x".format(it) }
        val ext = file.extension.ifEmpty { "bin" }
        return "ref_$hex.$ext"
    }

    private suspend fun uploadMediaWithRetry(client: ComfyClient, puvodni: File, progress: Float): String {
        val file = zdroj(puvodni)
        if (!file.exists() || file.length() == 0L) throw ComfyException(
            "media unreadable", t("Soubor se nepodařilo načíst. Zkus ho vybrat znovu.")
        )
        val name = withContext(Dispatchers.IO) { mediaName(file) }
        var attempt = 0
        while (true) {
            publish(Stage.UPLOADING, progress, note = if (attempt > 0) NOTE_WAITING else null)
            try {
                return withContext(Dispatchers.IO) { client.uploadMedia(file, name) }
            } catch (e: ComfyException) {
                throw e
            } catch (e: Exception) {
                if (++attempt >= MAX_SUBMIT_ATTEMPTS) throw ComfyException(
                    "media net", t("Nedaří se nahrát soubor na server ComfyUI.")
                )
                delay(2000L * attempt.coerceAtMost(5))
            }
        }
    }

    private suspend fun readImage(file: File): ByteArray? = withContext(Dispatchers.IO) {
        runCatching { zdroj(file).readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private suspend fun uploadWithRetry(
        client: ComfyClient, bytes: ByteArray, name: String, progress: Float
    ): String {
        var attempt = 0
        while (true) {
            publish(Stage.UPLOADING, progress, note = if (attempt > 0) NOTE_WAITING else null)
            try {
                return client.uploadImage(bytes, name)
            } catch (e: ComfyException) {
                throw e
            } catch (e: Exception) {
                if (++attempt >= MAX_SUBMIT_ATTEMPTS) throw ComfyException(
                    "upload net", t("Nedaří se spojit s počítačem.\n\nZkontroluj, že počítač je zapnutý a že na něm " +
                        "i v telefonu běží Tailscale (přihlášený stejným účtem). Samotné ComfyUI " +
                        "bez PocketComfy musí běžet s parametrem --listen 0.0.0.0.")
                )
                delay(2000L * attempt.coerceAtMost(5))
            }
        }
    }

    private suspend fun submitWithRetry(client: ComfyClient, wf: JSONObject, promptId: String) {
        var attempt = 0

        verzeBehu.edit().putString("beh_klient", clientId).putString("beh_log", logSince.orEmpty())
            .putString("beh_rozliseni", rozliseni).apply()
        while (true) {
            try {
                client.queuePrompt(wf, clientId, promptId,
                    cz.promptlab.h3video.comfy.UlohyPocitace.doplnExtra(null, popisBehu))
                return
            } catch (e: ComfyException) {
                throw e
            } catch (e: Exception) {

                if (client.history(promptId) != null || client.queuePosition(promptId) >= 0) return
                if (++attempt >= MAX_SUBMIT_ATTEMPTS) throw ComfyException(
                    "submit net", t("Nedaří se spojit se serverem ComfyUI.")
                )
                publish(Stage.QUEUED, 0.06f, note = NOTE_WAITING)
                delay(2000L * attempt.coerceAtMost(5))
            }
        }
    }

    private suspend fun watch(client: ComfyClient, promptId: String) {
        val softDeadline = System.currentTimeMillis() + WATCH_TIMEOUT_MS
        val hardDeadline = System.currentTimeMillis() + WATCH_HARD_LIMIT_MS
        var tick = 0
        var lostPolls = 0
        lastContactAt = System.currentTimeMillis()

        while (kotlin.coroutines.coroutineContext.isActive) {
            if (serverError != null) throw ComfyException("server", serverError!!)
            if (interrupted) {
                settings.activePromptId = null
                _state.value = GenState.Idle
                GenerationService.stop(app)
                throw kotlinx.coroutines.CancellationException("interrupted")
            }
            if (serverFinished) {
                runCatching { naucVidea() }
                return
            }
            if (System.currentTimeMillis() > hardDeadline) throw ComfyException(
                "watch hard limit",
                t("Generování běží už přes %d hodin – " +
                    "to není normální. Podívej se na počítači, co ComfyUI dělá.").format(WATCH_HARD_LIMIT_MS / 3_600_000)
            )

            if (tick % POLL_EVERY_TICKS == 0) {
                val h = runCatching { client.history(promptId) }.getOrNull()
                if (h != null) {
                    lostPolls = 0
                    lastContactAt = System.currentTimeMillis()
                    val status = h.optJSONObject("status")
                    val str = status?.optString("status_str")
                    if (str == "error") {
                        serverError = extractError(status) ?: t("ComfyUI ohlásilo chybu při generování.")
                        continue
                    }
                    val outputs = h.optJSONObject("outputs")
                    if (outputs != null && outputs.length() > 0) return
                } else {
                    val pos = runCatching { client.queuePosition(promptId) }.getOrDefault(-1)
                    if (pos >= 0) {
                        lostPolls = 0
                        lastContactAt = System.currentTimeMillis()
                        queuePos = pos
                    } else {

                        when (client.promptKnown(promptId)) {
                            true -> { lostPolls = 0; lastContactAt = System.currentTimeMillis() }
                            false -> {
                                lastContactAt = System.currentTimeMillis()
                                if (++lostPolls >= LOST_POLLS_LIMIT) {
                                    settings.activePromptId = null
                                    throw ComfyException(
                                        "prompt lost",
                                        t("Server ComfyUI se mezitím restartoval a rozdělaná " +
                                            "úloha se ztratila.\n\nSpusť generování znovu.")
                                    )
                                }
                            }
                            null -> {  }
                        }
                    }
                }

                if (socket == null) connectSocket(client, promptId)
            }

            emitProgress(longRun = System.currentTimeMillis() > softDeadline)
            tick++

            delay(TICK_MS)
        }
    }

    private fun extractError(status: JSONObject?): String? {
        val messages = status?.optJSONArray("messages") ?: return null
        for (i in 0 until messages.length()) {
            val m = messages.optJSONArray(i) ?: continue
            if (m.optString(0) == "execution_error") {
                val d = m.optJSONObject(1) ?: continue
                val node = d.optString("node_type")
                val msg = d.optString("exception_message")
                return t("Chyba v uzlu %s:").format(node) + "\n" + msg
            }
        }
        return null
    }

    private suspend fun finishFromHistory(
        client: ComfyClient, promptId: String, params: GenParams?,
    ) {
        publish(Stage.DOWNLOADING, 0.90f)

        var record: JSONObject?
        var attempt = 0
        while (true) {
            record = runCatching { client.history(promptId) }.getOrNull()
            val status = record?.optJSONObject("status")
            if (status?.optString("status_str") == "error") {
                throw ComfyException("server", extractError(status) ?: t("ComfyUI ohlásilo chybu."))
            }
            val zatim = record?.optJSONObject("outputs")
            if (zatim != null && zatim.length() > 0) break
            if (++attempt >= MAX_DOWNLOAD_ATTEMPTS) {
                fail(
                    t("Výsledek se nepodařilo najít na serveru. Zkus to znovu, až bude spojení stabilní."),
                    canRetryDownload = true,
                )
                return
            }
            publish(Stage.DOWNLOADING, 0.90f, note = NOTE_WAITING)
            delay(3000L)
        }

        val outputs = record!!.optJSONObject("outputs")
            ?: throw ComfyException("no outputs", t("ComfyUI nevrátilo žádný výstup."))
        if (postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY) ulozCasyTitulku(outputs)

        data class OutFile(val filename: String, val subfolder: String, val type: String)

        fun isPicture(name: String) = name.substringAfterLast('.', "").lowercase() in
            listOf("png", "jpg", "jpeg", "webp")
        fun isSound(name: String) = name.substringAfterLast('.', "").lowercase() in
            listOf("mp3", "flac", "wav", "opus", "ogg", "m4a")
        fun isModel(name: String) = name.substringAfterLast('.', "").lowercase() in
            listOf("glb", "gltf")

        var mainVideo: OutFile? = null
        var mainAudio: OutFile? = null
        var mainModel: OutFile? = null
        val pictures = mutableListOf<OutFile>()

        val grafBehu = record.optJSONArray("prompt")?.optJSONObject(2)

        for (key in VystupyBehu.poradiKlicu(outputs, grafBehu)) {
            if (grafBehu?.optJSONObject(key)?.optString("class_type")?.startsWith("Load") == true) continue
            val o = outputs.optJSONObject(key) ?: continue

            for (arrayKey in listOf("images", "videos", "gifs", "audio", "3d")) {
                val arr = o.optJSONArray(arrayKey) ?: continue
                for (i in 0 until arr.length()) {
                    val f = arr.getJSONObject(i)
                    val out = OutFile(
                        f.optString("filename"),
                        f.optString("subfolder", ""),
                        f.optString("type", "output"),
                    )
                    if (out.filename.isBlank()) continue

                    if (out.type != "output") continue
                    when {
                        isPicture(out.filename) -> pictures += out
                        isSound(out.filename) -> if (mainAudio == null) mainAudio = out

                        isModel(out.filename) -> if (mainModel == null) mainModel = out
                        else -> if (mainVideo == null) mainVideo = out
                    }
                }
            }
        }
        val main: OutFile? = mainVideo ?: mainAudio ?: mainModel

        val jenObrazek = main == null && pictures.isNotEmpty()
        val mainOut = main ?: pictures.firstOrNull()
            ?: throw ComfyException("no file", t("ComfyUI nevrátilo žádný soubor."))
        if (jenObrazek) pictures.removeAt(0)
        val filename = mainOut.filename
        val subfolder = mainOut.subfolder
        val type = mainOut.type

        val pripona = when {
            jenObrazek -> Soubory.bezpecnaPripona(filename, "png")
            isSound(filename) -> Soubory.bezpecnaPripona(filename, "mp3")

            isModel(filename) -> Soubory.bezpecnaPripona(filename, "glb")

            else -> Soubory.bezpecnaPripona(filename, "mp4")
        }
        val target = File(VideoItem.videosDir(app), "$promptId.$pripona")

        if (!Soubory.uvnitr(target, VideoItem.videosDir(app))) throw ComfyException(
            "unsafe target $filename", t("Server vrátil podezřelý název souboru.")
        )
        val url = client.viewUrl(filename, subfolder, type)

        val limit = if (params != null && params.mode != cz.promptlab.h3video.data.Mode.LONGMM &&
            longMmRetez.isBlank() && cz.promptlab.h3video.util.Sit.odlozitVelke(app, settings)
        ) cz.promptlab.h3video.util.Sit.PRAH_VELKYCH else -1L
        var naServeru = -1L

        var dl = 0
        while (true) {
            try {
                transferStartedAt = System.currentTimeMillis()
                naServeru = client.download(url, target, limit, navazat = true) { done, total ->
                    transferDone = done
                    transferTotal = total
                    val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                    publish(Stage.DOWNLOADING, 0.90f + 0.10f * p)
                }
                transferDone = 0L; transferTotal = 0L
                break
            } catch (e: Exception) {
                Log.w(TAG, "prenos videa selhal (pokus $dl)", e)
                transferDone = 0L; transferTotal = 0L
                if (++dl >= MAX_DOWNLOAD_ATTEMPTS) {
                    fail(
                        t("Výsledek je hotový na počítači, ale nejde ho přenést do aplikace.\n" +
                            "Zkus to znovu, až bude spojení v pořádku."),
                        canRetryDownload = true
                    )
                    return
                }
                publish(Stage.DOWNLOADING, 0.90f, note = NOTE_WAITING)
                delay(2500L * dl.coerceAtMost(5))
            }
        }

        var listBezCisel = false
        val mrizkaListu = if (sbListRun) 3 to 3 else h3ImageMrizka
        if (mrizkaListu != null && jenObrazek && naServeru < 0) {
            val ocislovany = File(app.cacheDir, "sblist_$promptId.png")
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    cz.promptlab.h3video.util.SbListObraz.ocisluj(target, ocislovany, radku = mrizkaListu.second, sloupcu = mrizkaListu.first) &&
                        ocislovany.copyTo(target, overwrite = true).exists()
                }.getOrDefault(false)
            }
            ocislovany.delete()
            listBezCisel = !ok
        }

        val createdAt = System.currentTimeMillis()

        var savedPictures = 0
        pictures.forEachIndexed { i, pic ->
            val ok = runCatching {
                val ext = Soubory.bezpecnaPripona(pic.filename, "png")
                val tmp = File(app.cacheDir, "out_${promptId}_$i.$ext")
                client.download(client.viewUrl(pic.filename, pic.subfolder, pic.type), tmp) { _, _ -> }
                val saved = MediaSaver.saveImageToGallery(app, tmp, "H3_list_${createdAt}_${i + 1}.$ext")
                tmp.delete()
                saved
            }.getOrDefault(false)
            if (ok) savedPictures++
        }

        val zvuk = isSound(target.name)
        val jenServer = naServeru >= 0
        val saved = !jenServer && settings.autoSaveToGallery && (
            when {
                jenObrazek -> MediaSaver.saveImageToGallery(app, target, "H3_$createdAt.$pripona")
                zvuk -> MediaSaver.saveAudioToGallery(app, target, "H3_$createdAt.$pripona")
                else -> MediaSaver.saveToGallery(app, target, "H3_$createdAt.$pripona")
            }
            )

        val item = VideoItem(
            id = promptId,
            fileName = target.name,

            prompt = params?.prompt ?: settings.activePrompt,
            createdAt = createdAt,

            seconds = when {
                jenObrazek -> 0f

                jenServer -> params?.realSeconds ?: 0f
                zvuk -> params?.seconds?.toFloat() ?: 0f

                else -> delkaVidea(target) ?: params?.realSeconds ?: 0f
            },

            resolution = (if (jenServer) null else skutecneRozmery(target, jenObrazek))
                ?: (if (sbFilmRun || ostreniRun) verzeBehu.getString("platno", "").orEmpty().ifBlank { null } else null)
                ?: params?.resolution?.label ?: label,
            seed = params?.seed ?: settings.activeSeed,
            twoImages = false,
            inGallery = saved,
            mode = params?.mode?.name ?: settings.activeMode,

            tookSeconds = if (params != null && startedAt > 0)
                ((createdAt - startedAt) / 1000L).toInt().coerceAtLeast(0) else 0,

            volba = if (params != null) volbaBehu else "",

            zadani = if (params != null) zadaniKartyBehu else "",

            retez = longMmRetez,
            serverFile = if (jenServer) filename else "",
            serverSubfolder = if (jenServer) subfolder else "",
            serverType = if (jenServer) type else "",
            serverBytes = naServeru.coerceAtLeast(0L),

            pcZdroj = if (type == "output") (if (subfolder.isBlank()) filename else "$subfolder/$filename") else "",

            filmNaServeru = if ((sbFilmRun || hudbaRun || ostreniRun || postRun) && !jenObrazek) filename else "",
            filmSlozka = if ((sbFilmRun || hudbaRun || ostreniRun || postRun) && !jenObrazek) subfolder else "",
            filmSekundy = if ((sbFilmRun || hudbaRun || ostreniRun || postRun) && !jenServer) delkaVidea(target) ?: 0f else 0f,
            hudbaStyl = if (sbFilmRun && !hudbaRun) hudbaStylBehu else "",
            sHudbou = hudbaRun,
            filmKoren = if (sbFilmRun || hudbaRun || ostreniRun || postRun) verzeBehu.getString("koren", "").orEmpty() else "",
            upravy = if (sbFilmRun || hudbaRun || ostreniRun || postRun) verzeBehu.getString("upravy", "").orEmpty() else "",
            filmRodic = if (hudbaRun || ostreniRun || postRun) verzeBehu.getString("rodic", "").orEmpty() else "",
            planDialogu = if (sbFilmRun) verzeBehu.getString("plan", "").orEmpty() else "",
            title = if (sbFilmRun && !hudbaRun) verzeBehu.getString("nazev", "").orEmpty() else "",
        )

        if (kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]?.isActive == false) throw kotlinx.coroutines.CancellationException("zrušeno")
        history.add(item)
        settings.activePromptId = null
        closeSocket()

        val warnings = withContext(Dispatchers.IO) {
            NodeWarnings.filtruj(
                client.nodeWarnings(logSince)
                    .map { it.second }
                    .filter { it.contains("[WARNING]") || it.contains("[ERROR]") }
                    .map { it.replace("[WARNING]", "").replace("[ERROR]", "").trim() }
                    .distinct()
            ).takeLast(6)
        }
        val poznamky = (if (savedPictures > 0)
            listOf(t("List postavy je uložený v telefonu ve složce Obrázky/H3 Video."))
        else emptyList()) +
            (if (listBezCisel && sbListRun) listOf(t("Na listu se nenašla políčka 3×3 — storyboard je bez čísel."))
            else if (listBezCisel) listOf(t("Na listu se nenašla políčka — storyboard je bez čísel.")) else emptyList())
        val obrazkovyBeh = editRun || t2iRun || h3ImageRun
        _state.value = GenState.Done(
            item, listOfNotNull(vylepseniPreskoceno) + poznamky + warnings,
            pouziteZadani = vylepseneZadani?.takeIf { obrazkovyBeh && it.isNotBlank() && it.trim() != item.prompt.trim() },
        )

        if (!mezikrok(item)) GenerationService.notifyDone(app, item)
        GenerationService.stop(app)
    }

    @Volatile
    var mezikrok: (VideoItem) -> Boolean = { false }

    internal fun reportQueueFailure(title: String, detail: String) {
        val zprava = t("Úlohu z fronty se nepodařilo spustit: %s").format(title) + "\n" + detail

        if (isRunning || job?.isActive == true) {
            runCatching { GenerationService.notifyFailed(app, zprava) }
            return
        }
        fail(zprava)
    }

    private fun fail(message: String, canRetryDownload: Boolean = false) {
        closeSocket()
        if (!canRetryDownload) settings.activePromptId = null
        _state.value = GenState.Failed(message, canRetryDownload)
        GenerationService.notifyFailed(app, message)
        GenerationService.stop(app)
    }

    private fun connectSocket(client: ComfyClient, promptId: String) {
        if (socket != null) return
        socket = runCatching {
            client.openWebSocket(clientId, object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) {
                    lastContactAt = System.currentTimeMillis()
                    runCatching { handleMessage(JSONObject(text), promptId) }
                }

                override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                    lastContactAt = System.currentTimeMillis()
                    runCatching { handlePreview(bytes) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {

                    if (socket === webSocket) socket = null
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (socket === webSocket) socket = null
                }
            })
        }.getOrNull()
    }

    private fun delkaVidea(file: File): Float? = runCatching {
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.takeIf { it > 0 }?.let { it / 1000f }
        } finally {

            runCatching { mmr.release() }
        }
    }.getOrNull()

    private fun closeSocket() {
        runCatching { socket?.close(1000, null) }
        socket = null
    }

    private fun handleMessage(msg: JSONObject, promptId: String) {
        val type = msg.optString("type")
        val data = msg.optJSONObject("data") ?: JSONObject()
        val pid = data.optString("prompt_id", "")
        val mine = pid.isEmpty() || pid == promptId

        when (type) {
            "status" -> {
                val remaining = data.optJSONObject("status")
                    ?.optJSONObject("exec_info")?.optInt("queue_remaining", -1) ?: -1
                if (remaining >= 0 && currentNode == null) queuePos = max(0, remaining - 1)
            }

            "execution_start" -> if (mine) {
                queuePos = 0
                currentNode = null
                nodeStartedAt = System.currentTimeMillis()
                sbSledovaniBehu()?.start(System.currentTimeMillis())
            }

            "kj_preview_override" -> {
                val b64 = data.optString("image")
                if (b64.isNotEmpty()) runCatching {
                    val raw = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)

                    val mime = data.optString("mime").ifBlank { null }
                    val fps = data.optInt("fps", 8).let { if (it > 0) it else 8 }
                    PreviewDecoder.decode(raw, mime, fps)?.let { preview = it }
                }
            }

            "executing" -> if (mine) {
                val node = if (data.isNull("node")) null else data.optString("node")
                if (node == null) {
                    if (pid == promptId) serverFinished = true
                } else {
                    currentNode = node
                    nodeStartedAt = System.currentTimeMillis()
                    queuePos = 0
                    sbSledovaniBehu()?.let { sl ->
                        sl.start(System.currentTimeMillis())
                        if (nodeClasses[node] == "MiniMaxH3EasySegmentDecode_SatoDive" ||
                            nodeClasses[node] == "MiniMaxH3EasySegmentCollect_SatoDive"
                        ) sl.dekodovani(System.currentTimeMillis())
                    }
                }
            }

            "progress" -> if (mine) {
                val node = data.optString("node")
                node.takeIf { it.isNotEmpty() }?.let {
                    if (it != currentNode) { currentNode = it; nodeStartedAt = System.currentTimeMillis() }
                }

                if (reportsSteps(node)) {
                    val (v, m) = celkovyKrok(node, data.optInt("value", srvStep), data.optInt("max", 0))
                    if (m > 0) srvMax = m
                    noteStep(v)
                    sbSledovaniBehu(data.optInt("max", 0))?.krok(System.currentTimeMillis(), v)
                }
            }

            "progress_state" -> if (mine) {
                val nodes = data.optJSONObject("nodes") ?: return
                for (key in nodes.keys()) {
                    val n = nodes.optJSONObject(key) ?: continue
                    if (n.optString("state") == "running") {
                        if (key != currentNode) {
                            currentNode = key
                            nodeStartedAt = System.currentTimeMillis()
                        }
                        queuePos = 0
                        if (reportsSteps(key)) {
                            val v = n.optDouble("value", 0.0)
                            val m = n.optDouble("max", 0.0)
                            if (m > 1.5) {
                                val (cv, cm) = celkovyKrok(key, v.toInt(), m.toInt())
                                srvMax = cm; noteStep(cv)
                                sbSledovaniBehu(m.toInt())?.krok(System.currentTimeMillis(), cv)
                            }
                        }
                    }
                }
            }

            "executed" -> if (pid == promptId) {
                val uzel = if (data.isNull("node")) null else data.optString("node")
                val vystup = data.optJSONObject("output")

                (cz.promptlab.h3video.comfy.Flux3Pup.zadaniZVystupu(uzel, nodeClasses, vystup)
                    ?: cz.promptlab.h3video.comfy.Qwen21Vylepsovac.zadaniZVystupu(uzel, nodeClasses, vystup))
                    ?.let { vylepseneZadani = it }
            }
            "execution_success" -> if (pid == promptId) serverFinished = true
            "execution_interrupted" -> if (pid == promptId) interrupted = true
            "execution_error" -> if (pid == promptId) {
                val node = data.optString("node_type")
                val message = data.optString("exception_message")
                serverError = t("Chyba v uzlu %s:").format(node) + "\n" + message
            }
        }
    }

    private fun celkovyKrok(node: String?, value: Int, max: Int): Pair<Int, Int> =
        if (sbFilmRun) cz.promptlab.h3video.comfy.SbFilmBuilder.globalniKrok(node, nodeClasses, value, max)
        else value to max

    private fun noteStep(value: Int) {
        if (value <= srvStep) { srvStep = value; return }
        val now = System.currentTimeMillis()
        if (lastStepAt > 0L && lastSrvStep > 0) {
            val delta = (now - lastStepAt) / 1000.0 / (value - lastSrvStep)
            if (delta in 0.02..1800.0) {
                secPerServerStep =
                    if (secPerServerStep <= 0.0) delta else secPerServerStep * 0.7 + delta * 0.3
            }
        }
        lastSrvStep = value
        lastStepAt = now
        srvStep = value

        if (secPerServerStep > 0.0 && srvMax > 0) odhadKroku()?.let { odpocet.nastav(now, it, secPerServerStep) }
    }

    private fun sbSledovaniBehu(krokuUseku: Int = 0): cz.promptlab.h3video.data.SledovaniVidea? {
        if (!sbFilmRun) return null
        sbSledovani?.let { return it }
        val useku = nodeClasses.values.count { it == "MiniMaxH3EasySegmentStep_SatoDive" }
        val kroku = if (krokuUseku > 0) krokuUseku else if (plannedSteps > 0 && useku > 0) plannedSteps / useku else 0
        if (useku <= 0 || kroku <= 0) return null
        return cz.promptlab.h3video.data.SledovaniVidea(useku, kroku, naucenoVidea(kroku)).also { sbSledovani = it }
    }

    private val odhadVideaPrefs: android.content.SharedPreferences
        get() = app.getSharedPreferences("odhad_videa", android.content.Context.MODE_PRIVATE)

    private fun naucenoVidea(kroku: Int): cz.promptlab.h3video.data.OdhadVidea.Nauceno {
        val st = cz.promptlab.h3video.data.StatistikaKroku
        val p = odhadVideaPrefs
        fun h(k: String) = st.nacti(p.getString(k, null))
        val krok = h("sb_krok_${rozliseni}_$kroku")
        val prip = h("sb_priprava")
        return cz.promptlab.h3video.data.OdhadVidea.Nauceno(
            pripravaS = prip.takeIf { it.isNotEmpty() }?.let { st.median(it) },
            krokS = krok.takeIf { it.isNotEmpty() }?.let { st.median(it) },
            mezeraS = st.odhad(h("sb_mezera"), cz.promptlab.h3video.data.OdhadVidea.MEZERA_S),
            dekodKroku = st.odhad(h("sb_dekod_kroku"), cz.promptlab.h3video.data.OdhadVidea.DEKOD_KROKU),
        )
    }

    private fun naucVidea() {
        val sl = sbSledovani ?: return
        val m = sl.mereni(System.currentTimeMillis()) ?: return
        val st = cz.promptlab.h3video.data.StatistikaKroku
        val p = odhadVideaPrefs
        val e = p.edit()
        fun pridej(k: String, x: Double?) {
            if (x != null && x.isFinite() && x > 0.0) e.putString(k, st.pridej(p.getString(k, null), x))
        }
        pridej("sb_krok_${rozliseni}_${sl.kroku}", m.krokS)
        pridej("sb_priprava", m.pripravaS)
        pridej("sb_mezera", m.mezeraS)
        pridej("sb_dekod_kroku", m.dekodKroku)
        e.apply()
    }

    private fun handlePreview(bytes: ByteString) {

        if (currentNode == null || queuePos > 0) return
        if (bytes.size < 8) return
        val arr = bytes.toByteArray()
        val event = ((arr[0].toInt() and 0xFF) shl 24) or ((arr[1].toInt() and 0xFF) shl 16) or
            ((arr[2].toInt() and 0xFF) shl 8) or (arr[3].toInt() and 0xFF)
        if (event != 1) return
        val bmp = android.graphics.BitmapFactory
            .decodeByteArray(arr, 8, arr.size - 8) ?: return
        preview = Preview.Frames(listOf(bmp), 1)
    }

    private fun stageForNode(): Stage {
        val s = _state.value
        if (s is GenState.Running && s.stage == Stage.DOWNLOADING) return Stage.DOWNLOADING
        if (queuePos > 0) return Stage.QUEUED
        return stageOf(currentNode ?: return Stage.QUEUED)
    }

    private fun progressNow(): Float {
        val node = currentNode ?: return 0.06f
        val (from, to) = rangeOf(node)

        val inner = if (reportsSteps(node) && srvMax > 0) (srvStep.toFloat() / srvMax).coerceIn(0f, 1f) else 0f
        return (from + (to - from) * inner).coerceIn(0f, 0.99f)
    }

    private val isPreparing: Boolean
        get() = reportsSteps(currentNode) && srvMax <= 0

    private fun odhadKroku(): Double? {
        if (secPerServerStep <= 0.0 || srvMax <= 0) return null

        val zbyvaVzorkovac = if (dvaVzorkovace && currentNode == cz.promptlab.h3video.comfy.BerniniBuilder.N_HIGH) srvMax else 0
        val remaining = (srvMax - srvStep).coerceAtLeast(0) + zbyvaVzorkovac

        val tail = (0.05 * srvMax * secPerServerStep).coerceAtMost(90.0)
        return (remaining * secPerServerStep + tail).coerceIn(0.0, 6.0 * 3600)
    }

    private fun emitProgress(longRun: Boolean = false) {
        val overall = progressNow()
        val quiet = System.currentTimeMillis() - lastContactAt > 25_000
        publish(
            stageForNode(), overall,
            note = when {
                quiet -> t("Telefon je bez spojení se serverem – generování na počítači běží dál.")
                longRun -> t("Trvá to dlouho, ale hlídám to dál – video se objeví, jakmile bude hotové.")
                ostreniRun -> ostreniFaze
                postRun -> postFaze()
                sbListRun || h3ImageMrizka != null -> sbListFaze
                else -> null
            },
            offline = quiet
        )
    }

    @Volatile private var fazeKlic: String? = null
    @Volatile private var fazeZacatek: Long = 0L

    private fun fazeOd(stage: Stage): Long {
        val klic = "$startedAt/$stage/${sbSledovani?.usek ?: 0}"
        if (klic != fazeKlic) {
            fazeKlic = klic
            fazeZacatek = System.currentTimeMillis()
        }
        return fazeZacatek
    }

    private fun publish(
        stage: Stage, overall: Float, note: String? = null, offline: Boolean = false
    ) {

        if (job?.isActive != true) return
        val prev = _state.value as? GenState.Running

        val authoritative = reportsSteps(currentNode) && srvMax > 0
        _state.value = GenState.Running(
            promptId = settings.activePromptId ?: ostreniPid,
            stage = stage,
            overall = if (authoritative) overall else max(overall, prev?.overall ?: 0f),
            step = displayedStep,
            totalSteps = zobrazenyPocetKroku,
            queuePosition = queuePos,
            startedAt = startedAt,
            fazeOd = fazeOd(stage),
            secondsPerStep = displayedSecondsPerStep,
            krokOd = lastStepAt,
            usek = sbSledovani?.usek ?: 0,
            useku = sbSledovani?.useku ?: 0,
            filmUseky = sbFilmRun,
            krokySegmentu = sbFilmRun && currentNode?.let { nodeClasses[it] } == "MiniMaxH3EasySegmentStep_SatoDive",
            preparing = isPreparing,
            transferDone = transferDone,
            transferTotal = transferTotal,
            modelyStazeno = stahovaniModelu?.stazeno ?: 0L,
            modelyCelkem = stahovaniModelu?.celkem ?: 0L,
            preview = preview,
            vylepseneZadani = vylepseneZadani,
            note = note ?: vylepseniPreskoceno,
            offline = offline,
            label = label,
            rozliseni = rozliseni,
            isImage = editRun || upscaleRun || t2iRun || restoreRun || angleRun || swapRun || h3ImageRun,
            isUpscale = upscaleRun,

            isDlss = upscaleRun && DlssBuilder.jeDlss(nodeClasses),
            isChytre = upscaleRun && cz.promptlab.h3video.comfy.SmartUpscaleBuilder.jeChytre(nodeClasses),
            isLong = longRun,
            isModel3d = model3dRun,

            isT2i = t2iRun || (h3ImageRun && !h3ImageUprava),
            isMusic = musicRun,
            isMusicCover = musicRun && musicCover,
            isMusicAce = musicRun && cz.promptlab.h3video.comfy.HudbaBuilder.jeAce(nodeClasses),
            isRestore = restoreRun,
            isAngle = angleRun,
            isSwap = swapRun,
            isSwapQwen = swapRun && FaceSwapBuilder.jeQwen(nodeClasses),
            isInpaint = inpaintRun,
            isOutpaint = outpaintRun,
            isOstreni = ostreniRun,
            isAkce = postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_AKCE,
            isTitulky = postDruh == cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY,
            model = runModel.first,
            modelSoubor = runModel.second,
        )
    }

    private fun resetRun() {
        currentNode = null
        nodeStartedAt = System.currentTimeMillis()
        srvStep = 0
        srvMax = 0
        lastSrvStep = 0
        lastStepAt = 0L
        secPerServerStep = 0.0
        odpocet.zrus()
        sbSledovani = null
        queuePos = -1
        preview = null
        vylepseneZadani = null
        vylepseniPreskoceno = null
        serverFinished = false
        serverError = null
        interrupted = false
        transferDone = 0L
        transferTotal = 0L
        transferStartedAt = 0L
        lastContactAt = System.currentTimeMillis()
    }

    private val NOTE_WAITING: String get() = t("Čekám na spojení – zkouším to dál.")

    fun openIntent(ctx: Context): Intent =
        Intent(ctx, cz.promptlab.h3video.MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
}
