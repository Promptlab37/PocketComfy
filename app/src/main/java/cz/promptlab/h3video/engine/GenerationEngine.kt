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
import cz.promptlab.h3video.comfy.encoderZPredlohy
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

    private const val RAM_REGEN: Long = 30L * 1024L * 1024L * 1024L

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

    internal fun zapisFrontu(nazvy: List<String>) {
        if (::settings.isInitialized) settings.cekajiciFronta = nazvy.joinToString(", ")
    }

    internal fun nahlasZtracenouFrontu() {
        if (!::settings.isInitialized) return
        val z = settings.cekajiciFronta
        if (z.isBlank()) return
        settings.cekajiciFronta = ""
        runCatching { GenerationService.notifyFailed(app, t("Appka byla mezitím ukončena, úlohy z fronty se ztratily: %s").format(z)) }
    }

    fun pouzijSnimek(s: SnimekVstupu?) { snimekProDalsi = s }

    private fun zdroj(f: File): File = snimekBehu?.mapa?.get(f.absolutePath)?.takeIf { it.exists() } ?: f
    private lateinit var history: HistoryStore

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    @Volatile private var socket: WebSocket? = null

    private val _state = MutableStateFlow<GenState>(GenState.Idle)
    val state: StateFlow<GenState> = _state.asStateFlow()

    @Volatile
    var rodicBehu: String = ""
        private set

    private val clientId = UUID.randomUUID().toString()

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

    @Volatile private var longRun: Boolean = false

    @Volatile private var model3dRun: Boolean = false

    @Volatile private var ltxRun: Boolean = false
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
        ltxRun -> cz.promptlab.h3video.comfy.Ltx25Builder.stageForClass(nodeClasses[node])
        musicRun -> Yue2MusicBuilder.stageForClass(nodeClasses[node])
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
        ltxRun -> cz.promptlab.h3video.comfy.Ltx25Builder.rangeForClass(nodeClasses[node])
        musicRun -> Yue2MusicBuilder.rangeForClass(nodeClasses[node])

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
        ltxRun -> cz.promptlab.h3video.comfy.Ltx25Builder.reportsSteps(nodeClasses[node])
        musicRun -> Yue2MusicBuilder.reportsSteps(nodeClasses[node])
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

        ltxScene: cz.promptlab.h3video.data.LtxScene? = null,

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
    ) {
        if (isRunning) return
        job?.cancel()
        resetRun()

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
        ltxRun = ltxScene != null
        danceRun = danceScene != null
        animateRun = animateScene != null
        interpRun = interpScene != null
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
            !inpaintRun && !longRun && !model3dRun && !ltxRun && !danceRun && !longMmRun && !animateRun && !interpRun && !hlasRun && !scailRun && !cnRun && !berniniRun &&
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
        settings.activeLtx = ltxRun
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
        } else if (ltxScene != null) {
            "LTX 2.5 · " + ltxScene.rezim.title +
                (if (ltxScene.snimku > 0)
                    " · %.1f s".format(ltxScene.snimku / cz.promptlab.h3video.data.LtxScene.FPS.toFloat())
                else "")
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
                " · " + t("%d úseky").format(sbFilmScene.useky.size)
        } else if (talkFilm != null) {
            talkFilm.scena.nazev + " · " + "%.1f s".format(talkFilm.sekundy) +
                " · " + t("%d úseky").format(talkFilm.useky.size)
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
                    longScene, model3dScene, ltxScene, danceScene, longMmScene,
                    animateScene, interpScene, scailScene, cnScene, berniniScene,
                    sbFilmScene, sbHudba, sbOstreni, sbPost, previsScene, hlasScene,
                    talkRefMods = talkRefMods, talkFilm = talkFilm, h3ImageScene = h3ImageScene,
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
            ltxRun = settings.activeLtx
            obnovDruh(settings.activeDruh)
            aioRun = !editRun && !upscaleRun && !t2iRun && !musicRun && !restoreRun && !angleRun &&
                !swapRun && !inpaintRun && !longRun && !model3dRun && !ltxRun && !danceRun &&
                !animateRun && !interpRun && !hlasRun && !scailRun && !cnRun && !berniniRun && !longMmRun && !sbFilmRun && settings.activeAio
            nodeClasses = if (aioRun || editRun || upscaleRun || t2iRun || musicRun ||
                restoreRun || angleRun || swapRun || inpaintRun || longRun || model3dRun || ltxRun ||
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
                                musicRun -> Yue2MusicBuilder.nodeClasses(it)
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
            rozliseni = ""

            publish(Stage.QUEUED, 0.05f, note = t("Navazuji na rozdělané generování"))

            runCatching { GenerationService.start(app) }
                .onFailure { Log.w(TAG, "sluzbu na popredi se nepodarilo spustit", it) }
            runCatching {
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
        ltxRun = settings.activeLtx
        obnovDruh(settings.activeDruh)
        aioRun = !editRun && !upscaleRun && !t2iRun && !musicRun && !restoreRun && !angleRun &&
            !swapRun && !inpaintRun && !longRun && !model3dRun && !ltxRun && !danceRun &&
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
        ltxScene: cz.promptlab.h3video.data.LtxScene? = null,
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

                ltxScene != null ||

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
            ltxScene != null -> null
            animateScene != null -> null
            interpScene != null -> null
            hlasScene != null -> null
            scailScene != null -> null
            cnScene != null -> null
            previsScene != null -> null
            berniniScene != null -> null
            aioScene != null -> aioScene.sablona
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

        val ltxZvuk = ltxScene
            ?.takeIf { it.rezim == cz.promptlab.h3video.data.LtxRezim.ZVUK }?.zvuk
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

        val jedeNaAio = aioScene != null || (params.mode == cz.promptlab.h3video.data.Mode.TALK && talkFilm == null)
        editScene?.selectedLora?.takeIf { it.name.isNotBlank() && it.strength > 0f }?.let { lora ->
            val compatibility = cz.promptlab.h3video.data.EditLoras.compatibility(
                editScene.motor, lora.name, client.loraMetadata(lora.name),
            )
            if (compatibility == cz.promptlab.h3video.data.LoraCompatibility.INCOMPATIBLE ||
                compatibility == cz.promptlab.h3video.data.LoraCompatibility.BUILT_IN
            ) throw ComfyException(t("Vybraná LoRA nepatří k tomuto editačnímu modelu nebo ji již používá základní workflow."))
        }

        val q21 = cz.promptlab.h3video.comfy.T2iModel.QWEN21
        val qwenUprava = editScene?.motor == cz.promptlab.h3video.data.EditMotor.QWEN21 &&
            editScene.qwen21Vylepsit && editScene.prompt.isNotBlank()
        val qwenObrazek = editScene == null && t2i && effective.qwen21Vylepsit &&
            cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == q21 && effective.prompt.isNotBlank()

        val f3 = cz.promptlab.h3video.comfy.T2iModel.FLUX3
        val flux3UpravaOdv = editScene?.motor == cz.promptlab.h3video.data.EditMotor.FLUX3 &&
            editScene.flux3Pup && editScene.prompt.isNotBlank()

        val flux3ObrazekOdv = editScene == null && t2i && effective.flux3Pup &&
            cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == f3 && effective.prompt.isNotBlank()

        val flux3Zadani = editScene?.prompt ?: effective.prompt

        val flux3Preklad = false && cz.promptlab.h3video.comfy.Flux3Pup.potrebujePreklad(flux3Zadani)
        val prekladovyModel: String? = if (!flux3Preklad) null else runCatching {
            val ip = cz.promptlab.h3video.comfy.ImagePromptBuilder
            client.objectInfo(ip.LOADER_CLASS)?.optJSONObject("input")?.optJSONObject("required")
                ?.nabidka("model")?.let { ip.vyberModel(it) }
        }.getOrNull()
        val qwenVylepsovac: Pair<String, String>? = if (!qwenUprava && !qwenObrazek && !flux3UpravaOdv && !flux3ObrazekOdv) null else {
            val ip = cz.promptlab.h3video.comfy.ImagePromptBuilder

            val vstupy = client.objectInfo(ip.LOADER_CLASS)?.optJSONObject("input")?.optJSONObject("required")
            fun nab(k: String) = vstupy?.nabidka(k).orEmpty()
            val model = if (vstupy == null) null else ip.vyberModel(nab("model"))
            if (model == null) {
                preskocVylepseni(if (vstupy == null) VylepseniZadani.PRESKOCENO_UZLY else VylepseniZadani.PRESKOCENO_MODEL)
                null
            } else model to ip.vyberMmproj(model, nab("mmproj"))
        }

        val h3ListPrompt: String? = if (h3ImageScene?.storyboard == true)
            cz.promptlab.h3video.data.SbList.seSpoustecem(navrhniListH3(client, h3ImageScene), sbListSpoustece) else null

        val sensenovaRun = (editScene?.motor == cz.promptlab.h3video.data.EditMotor.SENSENOVA && editScene.sensenovaVylepsit) ||
            (editScene == null && h3ImageScene == null && t2i && !sbListRun &&
                cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) == cz.promptlab.h3video.comfy.T2iModel.SENSENOVA &&
                effective.sensenovaVylepsit)
        val sensenovaPe = if (!sensenovaRun) null else withContext(Dispatchers.IO) {
            runCatching {
                client.objectInfo("CLIPLoader")?.optJSONObject("input")
                    ?.optJSONObject("required")?.nabidka("clip_name")
            }.getOrNull()?.let { cz.promptlab.h3video.comfy.H3ImagePe.odvazanyPe(it) }
        }

        val h3Vylepsene: String? = if (h3ImageScene == null || h3ImageScene.storyboard || !h3ImageScene.vylepsit ||
            h3ImageScene.prompt.isBlank()) null else vylepsiH3PredBehem(client, h3ImageScene, names)
        val ipbV = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val t2iModelV = cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel)
        val t2iPrompt: String = if (editScene == null && h3ImageScene == null && t2i && !sbListRun &&
            effective.obrazekVylepsit && effective.prompt.isNotBlank() &&
            (t2iModelV == cz.promptlab.h3video.comfy.T2iModel.KLEIN || t2iModelV == cz.promptlab.h3video.comfy.T2iModel.ERNIE ||
                t2iModelV == cz.promptlab.h3video.comfy.T2iModel.MING)
        ) {
            val model = llamaModelProVylepseni(client)
            if (model == null) effective.prompt
            else ipbV.ocisti(navrhAPockej(client, ipbV.proObrazek(t2iModelV, effective.prompt, model, Random.nextLong(1, 0xFFFFFFFFL)), 0.04f))
                .takeIf { it.isNotBlank() }?.also { vylepseneZadani = it } ?: effective.prompt
        } else effective.prompt

        val kleinEdit = if ((editScene?.motor == cz.promptlab.h3video.data.EditMotor.KLEIN ||
                editScene?.motor == cz.promptlab.h3video.data.EditMotor.MING) && editScene.vylepsit &&
            editScene.prompt.isNotBlank()) llamaModelProVylepseni(client)?.let { model ->
            val vstupy = withContext(Dispatchers.IO) { client.objectInfo(ipbV.LOADER_CLASS) }
                ?.optJSONObject("input")?.optJSONObject("required")
            val mmproj = vstupy?.nabidka("mmproj")?.let { ipbV.vyberMmproj(model, it) } ?: "None"
            val text = ipbV.drzTvar(ipbV.ocisti(navrhAPockej(client, ipbV.buildUprava(
                editScene.prompt.trim(), model, Random.nextLong(1, 0xFFFFFFFFL), pocetPredloh = names.size,
                mmproj = mmproj, obrazky = if (mmproj == "None") emptyList() else names,
            ), 0.04f)))
            if (text.isNotBlank()) { vylepseneZadani = text; editScene.copy(prompt = text) } else editScene
        } ?: editScene else editScene
        val workflow = when {

            h3ImageScene != null -> cz.promptlab.h3video.comfy.H3ImageBuilder.build(
                h3ImageScene, seed, if (h3ImageScene.storyboard) emptyList() else names,
                zadani = h3ListPrompt ?: h3Vylepsene ?: h3ImageScene.prompt.trim(),
            )

            editScene != null -> when (editScene.motor) {
                cz.promptlab.h3video.data.EditMotor.KLEIN ->
                    cz.promptlab.h3video.comfy.KleinEditBuilder.build(app, kleinEdit ?: editScene, seed, names)
                cz.promptlab.h3video.data.EditMotor.QWEN21 ->
                    cz.promptlab.h3video.comfy.Qwen21EditBuilder.build(app, editScene, seed, names)
                cz.promptlab.h3video.data.EditMotor.FLUX3 ->
                    cz.promptlab.h3video.comfy.Flux3EditBuilder.build(editScene, seed, names,
                        pupSystem = if (editScene.flux3Pup) cz.promptlab.h3video.comfy.Flux3Pup.systemovy(app, "i2i") else null,
                        pupOdvazany = if (flux3UpravaOdv) qwenVylepsovac else null)

                cz.promptlab.h3video.data.EditMotor.H3IMAGE ->
                    cz.promptlab.h3video.comfy.H3ImageBuilder.build(editScene.jakoH3Image(), seed, names)

                cz.promptlab.h3video.data.EditMotor.MING ->
                    cz.promptlab.h3video.comfy.MingBuilder.edit((kleinEdit ?: editScene).prompt.trim(), names, seed)

                cz.promptlab.h3video.data.EditMotor.SENSENOVA ->
                    cz.promptlab.h3video.comfy.SenseNovaBuilder.edit(
                        editScene.prompt.trim(), names, seed,
                        cz.promptlab.h3video.comfy.SenseNovaBuilder.Volby(
                            turbo = editScene.sensenovaTurbo, vylepsit = editScene.sensenovaVylepsit,
                            samooprava = editScene.sensenovaSamooprava, odvazanyPe = sensenovaPe,
                        ),
                    )
            }

            upscaleScene != null -> when (upscaleScene.metoda) {
                cz.promptlab.h3video.data.UpscaleMetoda.DLSS ->
                    DlssBuilder.build(app, upscaleScene, names)
                cz.promptlab.h3video.data.UpscaleMetoda.CHYTRE ->
                    cz.promptlab.h3video.comfy.SmartUpscaleBuilder.build(app, upscaleScene, seed, names)
                cz.promptlab.h3video.data.UpscaleMetoda.REALNA ->
                    cz.promptlab.h3video.comfy.RealFotoBuilder.build(upscaleScene, names)
                cz.promptlab.h3video.data.UpscaleMetoda.KANDINSKY ->
                    cz.promptlab.h3video.comfy.KandinskySrBuilder.build(upscaleScene, names)
                else -> SeedVr2Builder.build(app, upscaleScene, seed, names)
            }

            t2i && sbListRun ->
                ZImageBuilder.buildStoryboard(
                    navrhniList(client, effective),
                    cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.pomerProBeh(effective.aspect), seed,
                    userLoras = cz.promptlab.h3video.data.ImageLoras.selected(effective),
                    kroky = ZImageBuilder.vzorkovani(effective).first,
                    cfg = ZImageBuilder.vzorkovani(effective).second,
                )

            t2i ->
                ZImageBuilder.build(
                    app, t2iPrompt, effective.aspect, seed,
                    model = effective.zimageModel,
                    userLoras = cz.promptlab.h3video.data.ImageLoras.selected(effective),
                    kroky = ZImageBuilder.vzorkovani(effective).first,
                    cfg = ZImageBuilder.vzorkovani(effective).second,
                    qwen2k = effective.qwen21Dvak,
                    qwenDetailer = effective.qwen21Detailer,
                    sensenova = cz.promptlab.h3video.comfy.SenseNovaBuilder.Volby(
                        turbo = effective.sensenovaTurbo, vylepsit = effective.sensenovaVylepsit,
                        samooprava = effective.sensenovaSamooprava, odvazanyPe = sensenovaPe,
                    ),
                    flux3Pup = effective.flux3Pup,
                    flux3PupOdvazany = if (flux3ObrazekOdv) qwenVylepsovac else null,

                    flux3Encoder = if (cz.promptlab.h3video.comfy.T2iModel.zId(effective.zimageModel) != cz.promptlab.h3video.comfy.T2iModel.FLUX3) null
                    else withContext(Dispatchers.IO) {
                        runCatching {

                            client.objectInfo("CLIPLoader")?.optJSONObject("input")
                                ?.optJSONObject("required")?.nabidka("clip_name")
                        }.getOrNull()?.let { ZImageBuilder.odvazanyEncoderFlux3(it) }
                    },
                )

            effective.mode == cz.promptlab.h3video.data.Mode.THREESTEP ->
                cz.promptlab.h3video.comfy.ThreeStepBuilder.build(
                    app, effective.prompt, effective.seconds.toDouble(),
                    effective.aspect, seed,
                    rychlaPozornost = effective.pozornost != cz.promptlab.h3video.data.Pozornost.PLNA,
                    lory = effective.extraLoras,
                    reference = names,
                    nastaveni = cz.promptlab.h3video.comfy.ThreeStepBuilder.Nastaveni.z(effective),
                )

            sbHudba != null -> {

                val dialogySoubor = sbHudba.dialogySoubor.ifBlank { sbHudba.soubor }
                val dialogySlozka = if (sbHudba.dialogySoubor.isBlank()) sbHudba.slozka else sbHudba.dialogySlozka
                for ((soubor, slozka) in listOf(sbHudba.soubor to sbHudba.slozka, dialogySoubor to dialogySlozka)) {
                    val url = client.viewUrl(soubor, slozka, "output")
                    if (withContext(Dispatchers.IO) { client.existuje(url) } == false) throw ComfyException(
                        "film chybi", t("Film už na serveru není."),
                    )
                }

                for (trida in listOf(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS, cz.promptlab.h3video.comfy.SbHudbaBuilder.SPOJ_CLASS)) {
                    if (withContext(Dispatchers.IO) { client.objectInfo(trida) } == null)
                        throw ComfyException("chybi $trida", t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK))
                }
                cz.promptlab.h3video.comfy.SbHudbaBuilder.build(
                    cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(sbHudba.soubor, sbHudba.slozka),
                    cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(dialogySoubor, dialogySlozka),
                    sbHudba.styl, sbHudba.sekundy, sbHudba.podReciDb, sbHudba.seed, sbHudba.prefix,
                )
            }

            talkFilm != null -> {
                if (talkFilm.refMody.isNotEmpty()) {
                    val kontext = withContext(Dispatchers.IO) {
                        runCatching { client.objectInfo("MiniMaxH3EasyContextSegments_SatoDive") }.getOrNull()
                    }
                    if (kontext?.optJSONObject("input")?.optJSONObject("optional")?.has("refmods") != true ||
                        withContext(Dispatchers.IO) { runCatching { client.objectInfo("MiniMaxH3RefModStack") }.getOrNull() } == null
                    ) throw ComfyException("refmods chybi", t("Server neumí postavy z počítače ve filmu. Nahraj na něj záplatu server/patches/Minimax-H3-Latent-Continuation a restartuj ComfyUI."))
                }

                vylepseneZadani = cz.promptlab.h3video.data.NahledZadani.zUseku(talkFilm.zadani)
                val grafFilmu = cz.promptlab.h3video.comfy.SbFilmBuilder.buildFilm(
                    talkFilm.scena, talkFilm.useky, talkFilm.zadani, names,
                    talkFilm.scena.pomer.kod, seed,
                    stopy = sbStopy,
                    pozornost = effective.pozornost, shiftZvuk = effective.shiftAudio.toDouble(),
                    vyrovnatZvuk = withContext(Dispatchers.IO) {
                        runCatching { client.objectInfo(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS) != null }.getOrDefault(false)
                    },
                )

                if (talkFilm.scenar != null) cz.promptlab.h3video.data.ScenarFilm.doGrafu(grafFilmu, talkFilm, sbNahravky)
                else cz.promptlab.h3video.data.TalkFilm.doGrafu(grafFilmu, talkFilm, sbNahravky)
            }

            sbFilmScene != null -> {

                cz.promptlab.h3video.data.SbPromptyTok.rozporyPanelu(sbFilmScene).firstOrNull()?.let {
                    throw ComfyException("prompt nesedi", t("Prompt nesedí se storyboardem — %s Napiš prompty znovu.").format(it))
                }

                if (sbFilmScene.uploadImages.any { it.absolutePath in sbFilmScene.refModFotek }) {
                    val kontext = withContext(Dispatchers.IO) {
                        runCatching { client.objectInfo("MiniMaxH3EasyContextSegments_SatoDive") }.getOrNull()
                    }
                    if (kontext?.optJSONObject("input")?.optJSONObject("optional")?.has("refmods") != true ||
                        withContext(Dispatchers.IO) { runCatching { client.objectInfo("MiniMaxH3RefModStack") }.getOrNull() } == null
                    ) throw ComfyException("refmods chybi", t("Server neumí postavy z počítače ve filmu. Nahraj na něj záplatu server/patches/Minimax-H3-Latent-Continuation a restartuj ComfyUI."))
                }

                val sbScena = if (sbFilmScene.lory.isEmpty()) sbFilmScene else {
                    val naServeru = withContext(Dispatchers.IO) { runCatching { client.loraNames() }.getOrNull() }
                    if (naServeru == null) sbFilmScene
                    else sbFilmScene.copy(lory = cz.promptlab.h3video.data.SbLory.platne(sbFilmScene.lory, naServeru))
                }

                val hlavyListu = hlavyNaListu(sbScena, names)

                vylepseneZadani = cz.promptlab.h3video.data.NahledZadani.zUseku(sbFilmScene.zadaniUseku)
                cz.promptlab.h3video.data.SbDialogy.doplnGraf(
                    cz.promptlab.h3video.comfy.SbFilmBuilder.buildFilm(
                        sbScena, sbFilmScene.useky, sbFilmScene.zadaniUseku, names,
                        sbFilmScene.pomer.kod, seed,
                        stopy = sbStopy,

                        hlavy = hlavyListu,

                        rozmazatTvareNaServeru = hlavyListu.isEmpty() && cz.promptlab.h3video.data.SbTvareListu.plati(sbScena) && withContext(Dispatchers.IO) {
                            runCatching { cz.promptlab.h3video.data.SbTvareListu.UZLY.all { client.objectInfo(it) != null } }.getOrDefault(false)
                        },
                        pozornost = effective.pozornost, shiftZvuk = effective.shiftAudio.toDouble(),

                        vyrovnatZvuk = withContext(Dispatchers.IO) {
                            runCatching { client.objectInfo(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS) != null }.getOrDefault(false)
                        },

                        dvaPruchodyNaServeru = (sbScena.model != cz.promptlab.h3video.data.SbModel.SINGULARITY || withContext(Dispatchers.IO) {
                            runCatching {
                                client.objectInfo(cz.promptlab.h3video.comfy.SbFilmBuilder.REFINE_CLASS)?.getJSONObject("input")
                                    ?.getJSONObject("required")?.nabidka("latent_upscale_model")
                                    ?.contains(cz.promptlab.h3video.comfy.SbFilmBuilder.ZVETSOVAC_LATENTU) == true
                            }.getOrDefault(false)
                        }).also { ok ->
                            if (!ok) throw ComfyException("singularity chybi", t(cz.promptlab.h3video.comfy.SbFilmBuilder.CHYBI_DVA_PRUCHODY))
                        },

                        adalnRef2va = cz.promptlab.h3video.comfy.SbFilmBuilder.drziHlasMoznost(sbScena) && sbScena.drziHlas && withContext(Dispatchers.IO) {
                            runCatching {
                                client.objectInfo(cz.promptlab.h3video.comfy.SbFilmBuilder.ADALN_CLASS)?.getJSONObject("input")
                                    ?.getJSONObject("required")?.nabidka("ref2va")?.contains(cz.promptlab.h3video.comfy.SbFilmBuilder.ADALN_REF2VA) == true
                            }.getOrDefault(false)
                        },
                    ),
                    sbStopy, sbNahravky,
                    cz.promptlab.h3video.comfy.SbFilmBuilder.N_KONTEXT, cz.promptlab.h3video.comfy.SbFilmBuilder.N_MEDIA,
                    zamcena = sbFilmScene.zamcenaStopa,
                    idMluvcich = cz.promptlab.h3video.data.SbFilmPrepis.idMluvcich(sbFilmScene.panely),
                )
            }

            longMmScene != null -> {

                @Suppress("NAME_SHADOWING")
                val longMmScene = longMmScene.copy(
                    pozornost = when (effective.pozornost) {
                        cz.promptlab.h3video.data.Pozornost.SAGE -> cz.promptlab.h3video.data.LongMmPozornost.SAGE
                        cz.promptlab.h3video.data.Pozornost.KITCHEN -> cz.promptlab.h3video.data.LongMmPozornost.KITCHEN
                        cz.promptlab.h3video.data.Pozornost.PLNA -> cz.promptlab.h3video.data.LongMmPozornost.PLNA
                    },
                    shiftZvuk = effective.shiftAudio.toDouble(),
                )
                if (longMmScene.rezim == cz.promptlab.h3video.data.LongMmRezim.PRVNI)
                    cz.promptlab.h3video.comfy.LongMmBuilder.buildPrvni(
                        app, longMmScene, seed, names,
                    )
                else cz.promptlab.h3video.comfy.LongMmBuilder.buildDalsi(
                    app, longMmScene, seed, videoName.orEmpty(), names,
                )
            }

            danceScene != null ->
                cz.promptlab.h3video.comfy.DanceBuilder.build(
                    app, danceScene, seed, names.firstOrNull().orEmpty(), danceHudba,
                )

            berniniScene != null ->
                cz.promptlab.h3video.comfy.BerniniBuilder.build(
                    app, berniniScene, seed, berniniVideo, names.firstOrNull(),
                )

            previsScene != null -> {
                val umi = withContext(Dispatchers.IO) {
                    runCatching { client.objectInfo(cz.promptlab.h3video.comfy.H3ControlNetBuilder.PREVIS_CLASS) != null }.getOrDefault(false)
                }
                if (!umi) throw ComfyException("previs chybi", t(CHYBI_PREVIS))
                cz.promptlab.h3video.comfy.H3ControlNetBuilder.buildPrevis(app, previsScene, seed, names, pozornost = effective.pozornost)
            }

            cnScene != null ->
                cz.promptlab.h3video.comfy.H3ControlNetBuilder.build(app, cnScene, seed, cnVideo, pozornost = effective.pozornost)

            scailScene != null ->
                cz.promptlab.h3video.comfy.ScailBuilder.build(
                    app, scailScene, seed, names.firstOrNull().orEmpty(), scailVideo,
                )

            interpScene != null && interpScene.rezim == cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT ->
                cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.build(interpScene, interpVideo, seed)
            interpScene != null ->
                cz.promptlab.h3video.comfy.InterpolaceBuilder.build(app, interpScene, interpVideo)

            hlasScene != null -> {
                val umi = withContext(Dispatchers.IO) {
                    runCatching { client.objectInfo(cz.promptlab.h3video.comfy.HlasBuilder.CLASS) != null }.getOrDefault(false)
                }
                if (!umi) throw ComfyException("seedvc chybi", t(CHYBI_SEEDVC))
                val umiZvuk = withContext(Dispatchers.IO) {
                    runCatching { client.objectInfo(cz.promptlab.h3video.comfy.HlasBuilder.ZVUK_DO_VIDEA) != null }.getOrDefault(false)
                }
                if (!umiZvuk) throw ComfyException("previs chybi", t(CHYBI_PREVIS))
                cz.promptlab.h3video.comfy.HlasBuilder.build(hlasVideo, hlasUkazka)
            }

            animateScene != null ->
                cz.promptlab.h3video.comfy.AnimateBuilder.build(
                    app, animateScene, seed, names.firstOrNull().orEmpty(), animateVideo,
                )

            ltxScene != null ->
                cz.promptlab.h3video.comfy.Ltx25Builder.build(
                    app, ltxScene, seed, names.firstOrNull().orEmpty(), ltxZvuk,
                )

            musicScene != null -> Yue2MusicBuilder.build(app, musicScene, seed, hudbaPredloha)

            angleScene != null ->
                AngleBuilder.build(
                    app, seed, names,
                    azimut = angleScene.azimut,
                    vyska = angleScene.vyska,
                    odstup = angleScene.odstup,
                )

            restoreScene != null ->
                RestoreBuilder.build(
                    app, seed, names,
                    pokyn = restoreScene.pokyn,
                    doostrit = restoreScene.doostrit,
                    nasobek = restoreScene.doostritNasobek,
                    verne = restoreScene.verne,
                )

            swapScene != null ->
                FaceSwapBuilder.build(
                    app, swapScene.motor, seed, names,
                    telo = swapScene.cast == cz.promptlab.h3video.data.SwapCast.TELO,
                )

            model3dScene != null ->
                Trellis2Builder.build(
                    app, model3dScene, seed, names,

                    uklidVram = serverUmiUklid(client),
                )

            longScene != null ->
                LongVideoBuilder.build(longScene, effective, seed, videoName, names)

            inpaintScene?.rezim == cz.promptlab.h3video.data.InpaintRezim.ODSTRANIT ->
                InpaintBuilder.buildOdstraneni(app, seed, names)

            inpaintScene != null && !inpaintScene.rezim.chceMasku ->
                InpaintBuilder.buildRozsireni(app, inpaintScene, seed, names)

            inpaintScene != null ->
                InpaintBuilder.build(
                    app, inpaintScene.model, inpaintScene.prompt, seed, names,

                    lora = inpaintScene.lora.takeIf {
                        cz.promptlab.h3video.data.loryProModel(inpaintScene.model, listOf(it)).isNotEmpty()
                    }.orEmpty(),
                    loraSila = inpaintScene.loraSila,
                    sila = inpaintScene.sila,
                )

            aioScene != null ->
                AioBuilder.build(templateText!!, effective, aioScene, names, videoName, audios = talkNames)

            params.mode == cz.promptlab.h3video.data.Mode.TALK ->
                AioBuilder.buildTalk(
                    templateText!!, effective,
                    prompt = effective.prompt,
                    frames = effective.frames,
                    images = names,
                    audios = talkNames,
                    refMods = talkRefMods,
                )

            else -> throw ComfyException(t("Tahle karta už v aplikaci není."))
        }

        qwenVylepsovac?.takeIf { qwenUprava || qwenObrazek }?.let { (model, mmproj) ->
            val v = cz.promptlab.h3video.comfy.Qwen21Vylepsovac
            if (qwenUprava) v.zapoj(
                workflow, cz.promptlab.h3video.comfy.Qwen21EditBuilder.N_TEXT, editScene!!.prompt,
                v.system(app, uprava = true), seed, model, mmproj, names.filter { it.isNotBlank() },
            ) else v.zapoj(
                workflow, cz.promptlab.h3video.comfy.ZImageBuilder.N_Q21_TEXT, effective.prompt,
                v.system(app, uprava = false), seed, model, mmproj,
            )
        }
        prekladovyModel?.let { cz.promptlab.h3video.comfy.Flux3Pup.zapojPreklad(workflow, flux3Zadani, it, seed) }

        plannedSteps = when {
            h3ImageScene != null -> cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS
            model3dScene != null -> Trellis2Builder.STEPS_CELKEM
            restoreScene != null -> RestoreBuilder.STEPS
            angleScene != null -> AngleBuilder.STEPS
            editScene?.motor == cz.promptlab.h3video.data.EditMotor.QWEN21 -> editScene.qwen21Steps
            editScene?.motor == cz.promptlab.h3video.data.EditMotor.FLUX3 -> cz.promptlab.h3video.comfy.Flux3EditBuilder.KROKY
            editScene?.motor == cz.promptlab.h3video.data.EditMotor.SENSENOVA ->
                cz.promptlab.h3video.comfy.SenseNovaBuilder.kroky(editScene.sensenovaTurbo)
            editScene?.motor == cz.promptlab.h3video.data.EditMotor.MING -> cz.promptlab.h3video.comfy.MingBuilder.KROKY

            sbFilmScene != null ->
                sbFilmScene.kroky * sbFilmScene.useky.size
            talkFilm != null -> talkFilm.scena.kroky * talkFilm.useky.size
            sbHudba != null -> cz.promptlab.h3video.comfy.SbHudbaBuilder.STEPS
            else -> effective.steps
        }

        runModel = RunModel.zGrafu(workflow)
        if (jedeNaAio) nodeClasses = AioBuilder.nodeClasses(workflow)
        if (editScene != null) nodeClasses = when (editScene.motor) {
            cz.promptlab.h3video.data.EditMotor.KLEIN ->
                cz.promptlab.h3video.comfy.KleinEditBuilder.nodeClasses(workflow)
            cz.promptlab.h3video.data.EditMotor.QWEN21 ->
                cz.promptlab.h3video.comfy.Qwen21EditBuilder.nodeClasses(workflow)

            cz.promptlab.h3video.data.EditMotor.FLUX3 -> cz.promptlab.h3video.comfy.Flux3EditBuilder.nodeClasses(workflow)
            cz.promptlab.h3video.data.EditMotor.H3IMAGE -> cz.promptlab.h3video.comfy.H3ImageBuilder.nodeClasses(workflow)
            cz.promptlab.h3video.data.EditMotor.SENSENOVA, cz.promptlab.h3video.data.EditMotor.MING -> ZImageBuilder.nodeClasses(workflow)
        }
        if (upscaleScene != null) nodeClasses = SeedVr2Builder.nodeClasses(workflow)
        if (t2i) nodeClasses = ZImageBuilder.nodeClasses(workflow)
        if (h3ImageScene != null) nodeClasses = cz.promptlab.h3video.comfy.H3ImageBuilder.nodeClasses(workflow)
        if (musicScene != null) nodeClasses = Yue2MusicBuilder.nodeClasses(workflow)
        if (restoreScene != null) nodeClasses = RestoreBuilder.nodeClasses(workflow)
        if (angleScene != null) nodeClasses = AngleBuilder.nodeClasses(workflow)
        if (swapScene != null) nodeClasses = FaceSwapBuilder.nodeClasses(workflow)
        if (inpaintScene != null) nodeClasses = InpaintBuilder.nodeClasses(workflow)
        if (longScene != null) nodeClasses = LongVideoBuilder.nodeClasses(workflow)
        if (model3dScene != null) nodeClasses = Trellis2Builder.nodeClasses(workflow)
        if (ltxScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.Ltx25Builder.nodeClasses(workflow)
        if (danceScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.DanceBuilder.nodeClasses(workflow)
        if (longMmScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.LongMmBuilder.nodeClasses(workflow)
        if (sbFilmScene != null || talkFilm != null || sbHudba != null) nodeClasses =
            cz.promptlab.h3video.comfy.SbFilmBuilder.nodeClasses(workflow)
        if (animateScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.AnimateBuilder.nodeClasses(workflow)
        if (hlasScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.HlasBuilder.nodeClasses(workflow)
        if (interpScene != null) nodeClasses =
            if (obnovaRun) cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.nodeClasses(workflow)
            else cz.promptlab.h3video.comfy.InterpolaceBuilder.nodeClasses(workflow)
        if (scailScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.ScailBuilder.nodeClasses(workflow)
        if (cnScene != null || previsScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.H3ControlNetBuilder.nodeClasses(workflow)
        if (berniniScene != null) nodeClasses =
            cz.promptlab.h3video.comfy.BerniniBuilder.nodeClasses(workflow)

        val nahled = cz.promptlab.h3video.comfy.NahledQwen21
        if (nahled.jeQwen21(workflow) &&
            nahled.serverUmi(runCatching { client.objectInfo("ModelPreviewOverrideKJ") }.getOrNull())
        ) {
            val pred = workflow.keys().asSequence().toSet()
            nahled.vloz(workflow)
            val nove = workflow.keys().asSequence().filter { it !in pred }.associateWith { "ModelPreviewOverrideKJ" }
            if (nodeClasses.isNotEmpty()) nodeClasses = nodeClasses + nove
        }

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
        val tl = cz.promptlab.h3video.data.SbTvareListu
        if (!settings.claudePise || !tl.plati(s) || names.isEmpty()) return emptyList()
        val fotky = cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(s)

        val pary = fotky.mapIndexedNotNull { i, f -> val soubor = names.getOrNull(i + 1); val jm = f.jmeno?.trim()
            if (soubor != null && !jm.isNullOrEmpty()) soubor to jm else null }
        if (pary.isEmpty()) return emptyList()
        val klic = (listOf(names[0]) + pary.map { it.first + "=" + it.second }).joinToString("|")
        hlavyPamet[klic]?.let { return it }
        val (odpoved, _) = withContext(Dispatchers.IO) {
            HiggsLauncher(settings.higgsUrl).claudePis(cz.promptlab.h3video.data.ClaudePisar.telo(
                cz.promptlab.h3video.data.ClaudePisar.Pozadavek(
                    tl.SYSTEM_HLAVY,
                    tl.zadaniHlav(pary.map { it.second }, cz.promptlab.h3video.data.SbKnihovnaFilm.vzhled(s), s.scenar),
                    listOf(names[0]) + pary.map { it.first },
                ),
            ))
        }
        val hlavy = odpoved?.let { tl.zOdpovedi(it, pary.map { p -> p.second }) }.orEmpty()
        if (hlavy.isNotEmpty()) hlavyPamet[klic] = hlavy
        return hlavy
    }

    private fun doPasmaListu(x: Float): Float = POCATEK_KRESLENI_LISTU + x * (0.90f - POCATEK_KRESLENI_LISTU) / 0.90f

    private const val POCATEK_KRESLENI_LISTU = 0.15f

    private suspend fun llamaModelProVylepseni(client: ComfyClient): String? {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val spec = withContext(Dispatchers.IO) { client.objectInfo(ipb.LOADER_CLASS) }
            ?: return null.also { preskocVylepseni(VylepseniZadani.PRESKOCENO_UZLY) }
        return ipb.vyberModel(spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty())
            ?: return null.also { preskocVylepseni(VylepseniZadani.PRESKOCENO_MODEL) }
    }

    private fun preskocVylepseni(text: String) {
        vylepseniPreskoceno = t(text)
        publish(Stage.ENCODING, 0.03f)
    }

    private suspend fun vylepsiH3PredBehem(
        client: ComfyClient, s: cz.promptlab.h3video.data.H3ImageScene, jmena: List<String>,
    ): String? {
        val pe = cz.promptlab.h3video.comfy.H3ImagePe
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val prompty = cz.promptlab.h3video.comfy.H3ImageBuilder.prompty()
        val zadani = s.prompt.trim()
        val fotky = s.uploadImages
        val pomery = fotky.map { f -> cz.promptlab.h3video.util.ImageUtils.rozmery(f) ?: (0 to 0) }
        val fotkyJmena = jmena.take(fotky.size)
        publish(Stage.ENCODING, 0.03f, note = t("Vylepšuji zadání"))
        val heretic = withContext(Dispatchers.IO) {
            runCatching { client.objectInfo("CLIPLoader")?.optJSONObject("input")?.optJSONObject("required")?.nabidka("clip_name") }
                .getOrNull()?.let { pe.odvazanyPe(it) }
        }
        val vysledek = if (heretic != null) {
            var text: String? = null
            for (pokus in 0 until pe.POKUSU) {
                val wf = pe.grafOficialni(prompty, zadani, pomery, fotkyJmena, heretic, Random.nextLong(1, 0xFFFFFFFFL))
                text = pe.popis(navrhAPockej(client, wf, 0.04f + 0.02f * pokus))
                if (text != null) break
            }
            text
        } else {
            val model = llamaModelProVylepseni(client) ?: return null.also { queuePos = -1 }
            val vstupy = withContext(Dispatchers.IO) { client.objectInfo(ipb.LOADER_CLASS) }
                ?.optJSONObject("input")?.optJSONObject("required")
            val mmproj = if (fotky.isEmpty()) "None" else vstupy?.nabidka("mmproj")?.let { ipb.vyberMmproj(model, it) } ?: "None"
            val wf = ipb.graf(
                pe.zadani(prompty, zadani, pomery), model, Random.nextLong(1, 0xFFFFFFFFL), pe.system(prompty, fotky.isNotEmpty()),
                maxTokens = pe.MAX_TOKENU, teplota = 0.7, mmproj = mmproj,
                obrazky = if (mmproj == "None") emptyList() else fotkyJmena,
                nCtx = if (fotky.isEmpty()) pe.KONTEXT_T2I else pe.KONTEXT_EDIT,
            )
            pe.popis(navrhAPockej(client, wf, 0.04f))
        }
        queuePos = -1
        return vysledek?.also { vylepseneZadani = it }
    }

    private suspend fun navrhniListH3(client: ComfyClient, s: cz.promptlab.h3video.data.H3ImageScene): String {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        val list = cz.promptlab.h3video.data.H3ImageList
        val n = s.panely.pocet
        sbListFaze = t("Krok 1 ze 2: navrhuji %d záběrů z děje").format(n)
        publish(Stage.ENCODING, 0.03f, note = sbListFaze)
        val spec = withContext(Dispatchers.IO) { client.objectInfo(ipb.LOADER_CLASS) } ?: throw ComfyException(
            "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich návrh záběrů nejede."),
        )
        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty()
        val model = ipb.vyberModel(nabidka) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        var prompt: String? = null
        for (pokus in 0 until 3) {
            val wf = ipb.graf(
                list.zadaniNavrhu(s.dej, s.panely), model, Random.nextLong(1, 0xFFFFFFFFL),
                cz.promptlab.h3video.data.SbFilmPlan.SYSTEM_NAVRH, maxTokens = list.maxTokenu(s.panely), teplota = 0.7,
                nCtx = 8192,
            )
            val text = navrhAPockej(client, wf, 0.04f + 0.03f * pokus)
            if (text.contains(cz.promptlab.h3video.data.NezletiliPojistka.ZNACKA)) throw ComfyException(
                "minor refused", cz.promptlab.h3video.data.NezletiliPojistka.HLASKA,
            )
            prompt = list.precti(text, s.panely)?.let { list.prompt(it, s.panely, s.tvarPanelu) }
            if (prompt != null) break
        }
        queuePos = -1
        sbListFaze = t("Krok 2 ze 2: kreslím storyboard")
        return (prompt ?: throw ComfyException(
            "navrh bez $n zaberu", t("Návrh nemá %d záběrů pro storyboard. Zkus to znovu.").format(n),
        )).also { vylepseneZadani = it }
    }

    private suspend fun navrhniList(client: ComfyClient, p: GenParams): String {
        val ipb = cz.promptlab.h3video.comfy.ImagePromptBuilder
        sbListFaze = t("Krok 1 ze 2: navrhuji 9 záběrů z děje")
        publish(Stage.ENCODING, 0.03f, note = sbListFaze)
        val spec = withContext(Dispatchers.IO) { client.objectInfo(ipb.LOADER_CLASS) } ?: throw ComfyException(
            "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich návrh záběrů nejede."),
        )
        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.nabidka("model").orEmpty()
        val model = ipb.vyberModel(nabidka) ?: throw ComfyException(
            "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
        )
        val pomer = cz.promptlab.h3video.comfy.T2iModel.STORYBOARD.pomerProBeh(p.aspect).label
        var prompt: String? = null
        for (pokus in 0 until 2) {
            val text = navrhAPockej(client, ipb.buildNavrhListu(p.prompt, model, Random.nextLong(1, 0xFFFFFFFFL)),
                if (pokus == 0) 0.04f else 0.09f)
            if (text.contains(cz.promptlab.h3video.data.NezletiliPojistka.ZNACKA)) throw ComfyException(
                "minor refused", cz.promptlab.h3video.data.NezletiliPojistka.HLASKA,
            )
            prompt = cz.promptlab.h3video.data.SbList.promptZNavrhu(text, p.prompt, pomer)
                ?.let { cz.promptlab.h3video.data.SbList.seSpoustecem(it, sbListSpoustece) }
            if (prompt != null) break
        }
        queuePos = -1
        sbListFaze = t("Krok 2 ze 2: kreslím storyboard")
        return prompt ?: throw ComfyException(
            "navrh bez 9 zaberu", t("Návrh nemá 9 záběrů pro storyboard. Zkus to znovu."),
        )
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
        val b = cz.promptlab.h3video.comfy.SbOstreniBuilder
        val url = client.viewUrl(z.soubor, z.slozka, "output")
        if (withContext(Dispatchers.IO) { client.existuje(url) } == false) throw ComfyException(
            "film chybi", t("Film už na serveru není."),
        )
        val (w, h) = b.rozmery(z.rozmery)
        val plan = b.naplanuj(w, h, z.sekundy, z.zmereno)
        val potreba = listOf(b.RTX_CLASS, b.ULOZ_CLASS, b.SPOJ_CLASS) + if (plan.poCastech) listOf(b.SLICE_CLASS) else emptyList()
        potreba.forEach { trida ->
            if (withContext(Dispatchers.IO) { runCatching { client.objectInfo(trida) }.getOrNull() } == null) {
                throw ComfyException(
                    "chybi $trida",
                    when (trida) {
                        b.RTX_CLASS -> t("Na serveru chybí uzel RTX Video Super Resolution – nainstaluj balík comfyui_nvidia_rtx_nodes a restartuj ComfyUI.")
                        b.ULOZ_CLASS, b.SPOJ_CLASS -> t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK)
                        else -> t("Na serveru chybí uzel %s – aktualizuj ComfyUI.").format(trida)
                    },
                )
            }
        }
        rozliseni = "${w}×$h → ${plan.vystupSirka}×${plan.vystupVyska}"
        val film = b.zVystupu(z.soubor, z.slozka)
        val prace = plan.casti.map { b.praceCasti(plan, it) }
        ostreniCasti = plan.casti.size
        val effective = params.copy(seed = z.seed)

        if (!plan.poCastech) {
            ostreniCast = 0; ostreniSpojeni = false
            ostreniZbyva = prace.sum()
            zajistiRamProOstreni(client, plan.odhadCasti)
            ostreniCastOd = System.currentTimeMillis()
            odesliHlavni(client, b.buildCely(film, plan.nasobek, z.prefix), effective)
            zapisTempoOstreni(prace.sum())
            finishFromHistory(client, settings.activePromptId ?: return, effective)
            return
        }

        val hotove = mutableListOf<String>()
        plan.casti.forEachIndexed { i, cast ->
            ostreniCast = i; ostreniSpojeni = false
            ostreniZbyva = prace.drop(i).sum()
            val poznamka = t("Doostřuji – část %d ze %d").format(i + 1, plan.casti.size)
            ostreniFaze = poznamka
            zajistiRamProOstreni(client, b.odhadBajtu(w, h, cast.snimku, plan.nasobek), poznamka)
            ostreniCastOd = System.currentTimeMillis()
            val pid = odesliCast(client, b.buildCast(film, cast, plan.nasobek))

            var jmeno: String? = null
            var pokus = 0
            while (jmeno == null && pokus++ < MAX_DOWNLOAD_ATTEMPTS) {
                jmeno = b.ulozenaCast(withContext(Dispatchers.IO) { client.history(pid) })
                if (jmeno == null) delay(2000L)
            }
            hotove += jmeno ?: throw ComfyException(
                "cast chybi", t("Část %d se na serveru neuložila.").format(i + 1),
            )
            zapisTempoOstreni(prace[i])
        }
        ostreniCast = plan.casti.size; ostreniSpojeni = true
        ostreniZbyva = 0.0
        ostreniCastOd = System.currentTimeMillis()
        ostreniFaze = t("Spojuji části")
        publish(Stage.MUXING, 0.86f, note = ostreniFaze)
        odesliHlavni(client, b.buildSpojeni(film, hotove, z.prefix), effective)
        finishFromHistory(client, settings.activePromptId ?: return, effective)
    }

    private suspend fun runRegen(
        client: ComfyClient,
        params: GenParams,
        z: cz.promptlab.h3video.data.SbOstreniZadani,
    ) {
        val b = cz.promptlab.h3video.comfy.SbOstreniBuilder
        val r = cz.promptlab.h3video.comfy.SbRegenBuilder
        val url = client.viewUrl(z.soubor, z.slozka, "output")
        if (withContext(Dispatchers.IO) { client.existuje(url) } == false) throw ComfyException(
            "film chybi", t("Film už na serveru není."),
        )
        val (w, h) = b.rozmery(z.rozmery)
        val potreba = listOf(r.ZVETSOVAC_CLASS, r.ZAMEK_CLASS, r.MATH_CLASS, b.ULOZ_CLASS, b.SPOJ_CLASS, b.SLICE_CLASS)
        potreba.forEach { trida ->
            if (withContext(Dispatchers.IO) { runCatching { client.objectInfo(trida) }.getOrNull() } == null) {
                throw ComfyException(
                    "chybi $trida",
                    when (trida) {
                        b.ULOZ_CLASS, b.SPOJ_CLASS -> t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK)
                        else -> t("Na serveru chybí uzel %s – aktualizuj ComfyUI.").format(trida)
                    },
                )
            }
        }
        val (vw, vh) = r.vystup(w, h)
        rozliseni = "${w}×$h → ${vw}×$vh"
        val film = b.zVystupu(z.soubor, z.slozka)
        val casti = r.casti(z.sekundy, z.zmereno)

        if (casti.size > 1) {
            val spoj = withContext(Dispatchers.IO) { runCatching { client.objectInfo(b.SPOJ_CLASS) }.getOrNull() }
            val umi = spoj?.optJSONObject("input")?.optJSONObject("optional")?.has("prekryv") == true
            if (!umi) throw ComfyException("spoj bez prekryvu", t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK))
        }
        ostreniCasti = casti.size
        val prace = casti.map { vw.toDouble() * vh * it.snimku / 1_000_000.0 }
        val effective = params.copy(seed = z.seed)
        val hotove = mutableListOf<String>()
        casti.forEachIndexed { i, cast ->
            ostreniCast = i; ostreniSpojeni = false
            ostreniZbyva = prace.drop(i).sum()
            val poznamka = if (casti.size > 1) t("Regeneruji 2K – část %d ze %d").format(i + 1, casti.size) else t("Regeneruji 2K")
            ostreniFaze = poznamka
            zajistiRamProOstreni(client, RAM_REGEN, poznamka)
            ostreniCastOd = System.currentTimeMillis()
            val okno = cast.takeIf { casti.size > 1 }
            val pid = odesliCast(client, r.buildCast(film, okno, w, h, r.promptOkna(okno, z.repliky, z.prompt)))
            var jmeno: String? = null
            var pokus = 0
            while (jmeno == null && pokus++ < MAX_DOWNLOAD_ATTEMPTS) {
                jmeno = r.ulozenaCast(withContext(Dispatchers.IO) { client.history(pid) })
                if (jmeno == null) delay(2000L)
            }
            hotove += jmeno ?: throw ComfyException(
                "cast chybi", t("Část %d se na serveru neuložila.").format(i + 1),
            )
            zapisTempoOstreni(prace[i])
        }
        ostreniCast = casti.size; ostreniSpojeni = true
        ostreniZbyva = 0.0
        ostreniCastOd = System.currentTimeMillis()
        ostreniFaze = t("Spojuji části")
        publish(Stage.MUXING, 0.86f, note = ostreniFaze)
        odesliHlavni(client, r.buildSpojeni(film, hotove, z.prefix), effective)
        finishFromHistory(client, settings.activePromptId ?: return, effective)
    }

    private suspend fun odesliCast(client: ComfyClient, wf: JSONObject): String {
        resetRun()
        nodeClasses = cz.promptlab.h3video.comfy.SbOstreniBuilder.nodeClasses(wf)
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
        val b = cz.promptlab.h3video.comfy.SbOstreniBuilder
        while (true) {
            val uloh = withContext(Dispatchers.IO) { client.pocetUloh() }
            if (uloh == 0) break
            publish(Stage.QUEUED, 0.06f, note = t("Čekám, až server dokončí jiné úlohy"))
            delay(5000L)
        }
        var uvolneno = false
        for (pokus in 0 until 3) {
            val stats = withContext(Dispatchers.IO) { runCatching { client.systemStats() }.getOrNull() }
            val volno = stats?.let { ComfyClient.ramZe(it) }?.first
            if (volno != null && b.staci(volno, odhad)) {
                if (poznamka != null) publish(Stage.REFERENCES, progressNow(), note = poznamka)
                return
            }

            if (stats != null && ComfyClient.smiUvolnit(stats) && !uvolneno) {
                publish(Stage.UPLOADING, 0.03f, note = t("Uvolňuji paměť serveru"))
                withContext(Dispatchers.IO) { client.freeMemory() }
                uvolneno = true
            }
            delay(3000L * (pokus + 1))
        }
        val volno = withContext(Dispatchers.IO) {
            runCatching { ComfyClient.ramZe(client.systemStats())?.first }.getOrNull()
        }
        if (volno != null && b.staci(volno, odhad)) return
        throw ComfyException(
            "malo ram",
            if (volno == null) t("Nepodařilo se zjistit volnou paměť počítače, doostření se nespustí.")
            else t("Na počítači je volných jen %s GB RAM, doostření potřebuje %s GB. Zavři, co paměť drží, a zkus to znovu.")
                .format(b.gb(volno), b.gb(b.potreba(odhad))),
        )
    }

    private val verzeBehu by lazy { app.getSharedPreferences("verze_behu", Context.MODE_PRIVATE) }

    private suspend fun runPostprodukce(
        client: ComfyClient,
        params: GenParams,
        z: cz.promptlab.h3video.data.SbPostprodukceZadani,
    ) {
        val b = cz.promptlab.h3video.comfy.SbPostprodukceBuilder
        val url = client.viewUrl(z.soubor, z.slozka, "output")
        if (withContext(Dispatchers.IO) { client.existuje(url) } == false) throw ComfyException(
            "film chybi", t("Film už na serveru není."),
        )
        val trida = when (z.druh) { b.DRUH_TITULKY -> b.TITULKY_CLASS; b.DRUH_RUCHY -> b.RUCHY_CLASS; else -> b.AKCE_CLASS }
        val info = withContext(Dispatchers.IO) { runCatching { client.objectInfo(trida) }.getOrNull() }
            ?: throw ComfyException("chybi $trida", t(CHYBI_POSTPRODUKCE))

        if (z.druh == b.DRUH_AKCE && z.styl in b.AKCE_STYLY && z.styl != b.AKCE_NARAZ &&
            info.optJSONObject("input")?.optJSONObject("optional")?.has("styl") != true
        ) throw ComfyException("akce bez stylu", t(CHYBI_POSTPRODUKCE))
        val video = cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(z.soubor, z.slozka)
        val wf = when (z.druh) {
            b.DRUH_TITULKY -> b.buildTitulky(video, z.styl, z.plan, z.zvukKoren)
            b.DRUH_RUCHY -> b.buildRuchy(video, z.seed, b.kontextRuchu(z.prompt))
            else -> b.buildAkce(video, z.plan, z.styl)
        }
        val effective = params.copy(seed = z.seed)
        postOd = System.currentTimeMillis()
        odesliHlavni(client, wf, effective)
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

    private const val CHYBI_SEEDVC =
        "Na serveru chybí balík ComfyUI_Seed-VC a jeho modely v models/TTS – nainstaluj je a restartuj ComfyUI."

    private const val CHYBI_PREVIS =
        "Na serveru chybí balík ComfyUI-PocketPrevis – nainstaluj ho v ComfyUI a restartuj server."

    private val CHYBI_POSTPRODUKCE: String get() =
        "Na serveru chybí balík ComfyUI-PocketPostprodukce – nainstaluj ho v ComfyUI a restartuj server."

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

    @Volatile private var umiUklid: Boolean? = null

    private suspend fun serverUmiUklid(client: ComfyClient): Boolean {
        umiUklid?.let { return it }
        val zjisteno = withContext(Dispatchers.IO) {
            runCatching {
                client.objectInfo(Trellis2Builder.TRIDA_UKLIDU) != null
            }.getOrDefault(false)
        }
        umiUklid = zjisteno
        return zjisteno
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
                    "upload net", t("Nedaří se spojit se serverem ComfyUI.\n\n" +
                        "Zkontroluj, že počítač běží, ComfyUI je spuštěné s parametrem " +
                        "--listen 0.0.0.0 a že jsi ve stejné síti / na Tailscale.")
                )
                delay(2000L * attempt.coerceAtMost(5))
            }
        }
    }

    private suspend fun submitWithRetry(client: ComfyClient, wf: JSONObject, promptId: String) {
        var attempt = 0
        while (true) {
            try {
                client.queuePrompt(wf, clientId, promptId)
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

            retez = longMmRetez,
            serverFile = if (jenServer) filename else "",
            serverSubfolder = if (jenServer) subfolder else "",
            serverType = if (jenServer) type else "",
            serverBytes = naServeru.coerceAtLeast(0L),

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
        fail(t("Úlohu z fronty se nepodařilo spustit: %s").format(title) + "\n" + detail)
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
