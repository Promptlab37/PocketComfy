package cz.promptlab.h3video

import cz.promptlab.h3video.comfy.nabidka
import cz.promptlab.h3video.comfy.nabidkaArr
import cz.promptlab.h3video.data.EditLora
import cz.promptlab.h3video.data.ImageLoras
import cz.promptlab.h3video.data.obrazovyBeh

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.higgs.HlasySeznam
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.comfy.H3RefWriteBuilder
import cz.promptlab.h3video.comfy.ImagePromptBuilder
import cz.promptlab.h3video.comfy.PromptRewriteBuilder
import cz.promptlab.h3video.comfy.Qwen21PeBuilder
import cz.promptlab.h3video.comfy.ZImageBuilder
import cz.promptlab.h3video.data.AioMode
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.AioSlot
import cz.promptlab.h3video.data.AioStore
import cz.promptlab.h3video.data.Upscaler
import cz.promptlab.h3video.data.aioHints
import cz.promptlab.h3video.data.aioProblem
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.HistoryStore
import cz.promptlab.h3video.data.ImageEditScene
import cz.promptlab.h3video.data.ImageEditStore
import cz.promptlab.h3video.data.imageEditHints
import cz.promptlab.h3video.data.imageEditProblem
import cz.promptlab.h3video.data.FaceSwapScene
import cz.promptlab.h3video.data.FaceSwapStore
import cz.promptlab.h3video.data.faceSwapHints
import cz.promptlab.h3video.data.faceSwapProblem
import cz.promptlab.h3video.data.InpaintModel
import cz.promptlab.h3video.data.InpaintScene
import cz.promptlab.h3video.data.InpaintStore
import cz.promptlab.h3video.data.inpaintHints
import cz.promptlab.h3video.data.inpaintProblem
import cz.promptlab.h3video.data.LongScene
import cz.promptlab.h3video.data.LongStart
import cz.promptlab.h3video.data.LongStore
import cz.promptlab.h3video.data.LongUsek
import cz.promptlab.h3video.data.longHints
import cz.promptlab.h3video.data.longProblem
import cz.promptlab.h3video.data.Model3dScene
import cz.promptlab.h3video.data.Model3dStore
import cz.promptlab.h3video.data.model3dHints
import cz.promptlab.h3video.data.model3dProblem
import cz.promptlab.h3video.data.MusicScene
import cz.promptlab.h3video.data.MusicStore
import cz.promptlab.h3video.data.musicHints
import cz.promptlab.h3video.data.musicProblem
import cz.promptlab.h3video.data.AngleScene
import cz.promptlab.h3video.data.AngleStore
import cz.promptlab.h3video.data.angleProblem
import cz.promptlab.h3video.data.RestoreScene
import cz.promptlab.h3video.data.RestoreStore
import cz.promptlab.h3video.data.restoreProblem
import cz.promptlab.h3video.data.UpscaleScene
import cz.promptlab.h3video.data.UpscaleStore
import cz.promptlab.h3video.data.upscaleHints
import cz.promptlab.h3video.data.upscaleProblem
import cz.promptlab.h3video.data.LoraEntry
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.NATIVE_SHORT_EDGE
import cz.promptlab.h3video.data.Profile
import cz.promptlab.h3video.data.Line
import cz.promptlab.h3video.data.Speaker
import cz.promptlab.h3video.data.TURBO
import cz.promptlab.h3video.data.TalkScene
import cz.promptlab.h3video.data.TalkStore
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.data.videosDir
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.VoiceStatus
import cz.promptlab.h3video.data.MAX_SECONDS
import cz.promptlab.h3video.data.MIN_SECONDS
import cz.promptlab.h3video.data.composePrompt
import cz.promptlab.h3video.engine.GenState
import cz.promptlab.h3video.engine.GenerationEngine
import cz.promptlab.h3video.engine.QueuedRun
import cz.promptlab.h3video.engine.RunQueue
import cz.promptlab.h3video.higgs.HiggsClient
import cz.promptlab.h3video.higgs.HiggsLauncher
import cz.promptlab.h3video.higgs.Voice
import cz.promptlab.h3video.update.UpdateChecker
import cz.promptlab.h3video.update.UpdateInfo
import cz.promptlab.h3video.util.ImageUtils
import cz.promptlab.h3video.util.MediaSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import cz.promptlab.h3video.data.EditLoraFile
import cz.promptlab.h3video.data.LoraCompatibility
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.naServeru
import cz.promptlab.h3video.comfy.build
import cz.promptlab.h3video.comfy.system
import cz.promptlab.h3video.comfy.systemovy

enum class Tab { CREATE, GALLERY, SETTINGS }

data class ServerCheck(
    val checking: Boolean = false,
    val ok: Boolean? = null,
    val message: String = "",
)

enum class ServerState { UNKNOWN, ONLINE, OFFLINE }

private const val MAX_GALERIE_PC = 2000

data class ServerStatus(
    val state: ServerState = ServerState.UNKNOWN,

    val offlineSeconds: Int = 0,

    val duringRun: Boolean = false,
)

sealed interface AuditState {
    data object Idle : AuditState
    data object Running : AuditState
    data class Done(val report: cz.promptlab.h3video.comfy.AuditReport) : AuditState
    data class Failed(val message: String) : AuditState
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState

    data class Downloading(val info: UpdateInfo, val progress: Float, val tiche: Boolean = false) : UpdateState

    data class Ready(val info: UpdateInfo, val apk: File, val tiche: Boolean = false) : UpdateState
    data class Failed(val message: String) : UpdateState
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    val settings = AppSettings(app)
    private val historyStore = HistoryStore(app)

    private val _skryteKarty = MutableStateFlow(
        settings.skryteKarty.mapNotNull { jmeno -> Mode.entries.firstOrNull { it.name == jmeno } }
            .filter { it.nabizena }.toSet()
    )

    val skryteKarty: StateFlow<Set<Mode>> = _skryteKarty.asStateFlow()

    private val _skryteVolby = MutableStateFlow(settings.skryteVolby)
    val skryteVolby: StateFlow<Set<String>> = _skryteVolby.asStateFlow()

    val skryteKartyUcinne: StateFlow<Set<Mode>> =
        kotlinx.coroutines.flow.combine(_skryteKarty, _skryteVolby) { k, v ->
            cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(k, v)
        }.stateIn(
            viewModelScope, kotlinx.coroutines.flow.SharingStarted.Eagerly,
            cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(_skryteKarty.value, _skryteVolby.value),
        )

    private fun ucinneTed(): Set<Mode> =
        cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(_skryteKarty.value, _skryteVolby.value)

    private val _tab = MutableStateFlow(Tab.CREATE)
    val tab: StateFlow<Tab> = _tab.asStateFlow()

    private val _params = MutableStateFlow(
        settings.load().let { p ->
            if (p.mode.nabizena) p
            else {

                pohybRezimPro(p.mode)?.let {
                    cz.promptlab.h3video.data.VideoKartyStore(app).savePohyb(it)
                }
                p.copy(mode = p.mode.nahradniKarta)
            }
        }.let { p ->

            val ucinne = cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(_skryteKarty.value, _skryteVolby.value)
            if (p.mode in ucinne) p.copy(mode = cz.promptlab.h3video.data.prvniViditelna(ucinne))
            else p
        }
    )

    fun nastavViditelnostKarty(karta: Mode, viditelna: Boolean) {
        if (!viditelna && !cz.promptlab.h3video.data.lzeSkryt(ucinneTed(), karta)) return
        if (viditelna) {

            _skryteKarty.value = _skryteKarty.value - karta
            _skryteVolby.value = _skryteVolby.value -
                cz.promptlab.h3video.data.VolbyKaret.proKartu(karta).map { it.klic }.toSet()
        } else {
            _skryteKarty.value = _skryteKarty.value + karta
        }
        ulozViditelnost()
    }

    fun nastavVolbu(volba: cz.promptlab.h3video.data.Volba, zapnuta: Boolean) {
        if (zapnuta) {
            _skryteVolby.value = _skryteVolby.value - volba.klic
            _skryteKarty.value = _skryteKarty.value - volba.karta
        } else {
            val nove = _skryteVolby.value + volba.klic
            val ucinne = cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(_skryteKarty.value, nove)
            if (cz.promptlab.h3video.data.NABIZENE_KARTY.all { it in ucinne }) return
            _skryteVolby.value = nove
        }
        ulozViditelnost()
    }

    fun nastavVzhled(m: cz.promptlab.h3video.ui.theme.Motiv) {
        cz.promptlab.h3video.ui.theme.Vzhled.motiv = m
        settings.vzhled = m.name
    }

    fun zobrazitVsechnyKarty() {
        _skryteKarty.value = emptySet()
        _skryteVolby.value = emptySet()
        ulozViditelnost()
    }

    fun nechatJenCoServerMa() {
        val stav = _stavVoleb.value ?: return
        val chybi = stav.filterValues { !it.naServeru }.keys
        val nove = _skryteVolby.value + chybi
        val ucinne = cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(_skryteKarty.value, nove)
        if (cz.promptlab.h3video.data.NABIZENE_KARTY.all { it in ucinne }) return
        _skryteVolby.value = nove
        ulozViditelnost()
    }

    private fun ulozViditelnost(mistni: Boolean = true) {
        val pred = cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(
            settings.skryteKarty.mapNotNull { j -> Mode.entries.firstOrNull { it.name == j } }.toSet(), settings.skryteVolby,
        )
        val predVolby = settings.skryteVolby
        settings.skryteKarty = _skryteKarty.value.map { it.name }.toSet()
        settings.skryteVolby = _skryteVolby.value
        val ucinne = ucinneTed()

        if (_params.value.mode in ucinne) setMode(cz.promptlab.h3video.data.prvniViditelna(ucinne))
        opravVybraneVolby()

        if (mistni && (ucinne != pred || _skryteVolby.value != predVolby)) {
            sdileneKartyVerze++
            settings.sdileneKartyZmeneno = cz.promptlab.h3video.data.SdileneKarty.casZmeny(
                System.currentTimeMillis(), settings.sdileneKartyServer,
            )
            settings.sdileneKartyCeka = true
            synchronizujKarty(hned = true)
        }
    }

    private var sdileneKartyVerze = 0
    private var sdileneKartyNaposled = 0L
    private val sdileneKartyZamek = kotlinx.coroutines.sync.Mutex()

    fun synchronizujKarty(hned: Boolean = false) {
        if (!settings.serverConfigured || !settings.serverPocket) return
        val ted = android.os.SystemClock.elapsedRealtime()
        if (!hned && sdileneKartyNaposled != 0L && ted - sdileneKartyNaposled < 3_000) return
        sdileneKartyNaposled = ted

        synchronizujKoncept()
        synchronizujOblibena()
        viewModelScope.launch {
            sdileneKartyZamek.withLock {

                repeat(3) { if (srovnejKarty()) return@withLock }
            }
        }
    }

    private suspend fun srovnejKarty(): Boolean {
        val verze = sdileneKartyVerze
        val mistni = cz.promptlab.h3video.data.SdileneKarty.Mistni(
            cz.promptlab.h3video.data.SdileneKarty.kOdeslani(ucinneTed(), settings.sdileneKartyCizi), settings.sdileneKartyZmeneno, settings.sdileneKartyCeka,

            prvni = settings.sdileneKartyServer == 0L,

            volby = cz.promptlab.h3video.data.SdileneKarty.volbyKOdeslani(_skryteVolby.value),
            volbyPrvni = !settings.sdileneVolbyZname,
        )
        val klient = cz.promptlab.h3video.data.SdileneKartyKlient(settings.serverUrlRaw)
        val server = withContext(Dispatchers.IO) { klient.nacti() } ?: return true
        if (verze != sdileneKartyVerze) return false
        when (val krok = cz.promptlab.h3video.data.SdileneKarty.sluc(mistni, server, System.currentTimeMillis())) {
            cz.promptlab.h3video.data.SdileneKarty.Krok.Nic -> {
                settings.sdileneKartyServer = server.zmeneno
                settings.sdileneKartyCeka = false
            }
            is cz.promptlab.h3video.data.SdileneKarty.Krok.Prevzit -> {
                prevezmiKarty(krok.skryte, krok.zmeneno, krok.volby)

                if (server.volby != null && krok.volby == null) return false
            }
            is cz.promptlab.h3video.data.SdileneKarty.Krok.Zapsat -> {
                val po = withContext(Dispatchers.IO) { klient.zapis(krok.skryte, krok.zmeneno, krok.volby) } ?: return true
                if (verze != sdileneKartyVerze) return false

                if (po.skryte != krok.skryte || (krok.volby != null && po.volby != null && po.volby != krok.volby)) {
                    prevezmiKarty(po.skryte, po.zmeneno, po.volby)
                } else {
                    settings.sdileneKartyServer = po.zmeneno
                    settings.sdileneKartyCeka = false
                }
            }
        }
        if (server.volby != null) settings.sdileneVolbyZname = true
        return true
    }

    private fun prevezmiKarty(zeServeru: Set<String>, zmeneno: Long, volbyServeru: Set<String>? = null) {
        val p = cz.promptlab.h3video.data.SdileneKarty.prevezmi(zeServeru, _skryteVolby.value, volbyServeru)
        settings.sdileneKartyCizi = cz.promptlab.h3video.data.SdileneKarty.cizi(zeServeru)
        settings.sdileneKartyServer = zmeneno
        settings.sdileneKartyZmeneno = zmeneno
        settings.sdileneKartyCeka = false
        if (p.karty == _skryteKarty.value && p.volby == _skryteVolby.value) return
        _skryteKarty.value = p.karty
        _skryteVolby.value = p.volby
        ulozViditelnost(mistni = false)
    }

    fun opravVybraneVolby() {
        val s = _skryteVolby.value
        fun <T> oprav(karta: Mode, vse: List<T>, ted: T, jmeno: (T) -> String, nastav: (T) -> Unit) {
            if (cz.promptlab.h3video.data.VolbyKaret.jeSkryta(karta, jmeno(ted), s)) {
                cz.promptlab.h3video.data.VolbyKaret.viditelne(karta, vse, s, jmeno).firstOrNull()?.let(nastav)
            }
        }
        oprav(Mode.MUSIC, cz.promptlab.h3video.data.MusicMotor.entries, _music.value.motor, { it.name }) { setMusicMotor(it) }
        oprav(Mode.FACESWAP, cz.promptlab.h3video.data.SwapMotor.entries, _swap.value.motor, { it.name }) { setSwapMotor(it) }
        oprav(Mode.EDIT, cz.promptlab.h3video.data.EditMotor.entries, _edit.value.motor, { it.name }) { setEditMotor(it) }
        oprav(Mode.IMAGE, cz.promptlab.h3video.comfy.T2iModel.NABIDKA,
            cz.promptlab.h3video.comfy.T2iModel.zId(_params.value.zimageModel), { it.name }) { setImageModel(it.id) }
        oprav(Mode.INPAINT, InpaintModel.entries, _inpaint.value.model, { it.name }) { setInpaintModel(it) }
        oprav(Mode.UPSCALE, cz.promptlab.h3video.data.UpscaleMetoda.entries, _upscale.value.metoda, { it.name }) { setUpscaleMetoda(it) }
        oprav(Mode.MODEL3D, cz.promptlab.h3video.data.Model3dMotor.entries, _model3d.value.motor, { it.name }) { setModel3dMotor(it) }
        oprav(Mode.VYLEPSENI_VIDEA, cz.promptlab.h3video.data.VylepseniRezim.entries, _vylepseni.value.rezim, { it.name }) { setVylepseniRezim(it) }
        oprav(Mode.POHYB, cz.promptlab.h3video.data.PohybRezim.entries, _pohyb.value, { it.name }) { setPohybRezim(it) }
        oprav(Mode.LONGMM, cz.promptlab.h3video.data.LongMmModel.entries, _longMm.value.model, { it.name }) { setLongMmModel(it) }
        val u = _uprava.value
        val rezimy = cz.promptlab.h3video.data.VolbyKaret.upravaRezimy(s)
        if (u.rezim !in rezimy) rezimy.firstOrNull()?.let { setUpravaRezim(it) }
        val motory = cz.promptlab.h3video.data.VolbyKaret.postavaMotory(s)
        if (u.motorPostavy !in motory) motory.firstOrNull()?.let { setUpravaMotorPostavy(it) }
    }

    data class StavVolby(val chybiSoubory: List<String>, val chybiUzly: List<String>, val gb: Double, val neznamaVelikost: Boolean) {
        val naServeru: Boolean get() = chybiSoubory.isEmpty() && chybiUzly.isEmpty()
    }

    private val _stavVoleb = MutableStateFlow<Map<String, StavVolby>?>(null)
    val stavVoleb: StateFlow<Map<String, StavVolby>?> = _stavVoleb.asStateFlow()
    private val _kontrolaVoleb = MutableStateFlow(false)
    val kontrolaVoleb: StateFlow<Boolean> = _kontrolaVoleb.asStateFlow()
    private val _kontrolaVolebChyba = MutableStateFlow<String?>(null)
    val kontrolaVolebChyba: StateFlow<String?> = _kontrolaVolebChyba.asStateFlow()

    fun zkontrolujVolby() {
        if (_kontrolaVoleb.value) return
        _kontrolaVoleb.value = true
        _kontrolaVolebChyba.value = null
        viewModelScope.launch { drzNazivu("volby") {
            val vysledek = withContext(Dispatchers.IO) {
                runCatching {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                    spocitejStavVoleb(client)
                }
            }
            vysledek.onSuccess { _stavVoleb.value = it }
                .onFailure { _kontrolaVolebChyba.value = t("Server neodpovídá — zkus to znovu, až poběží.") }
            _kontrolaVoleb.value = false
        }
}
    }

    private fun spocitejStavVoleb(client: ComfyClient): Map<String, StavVolby> {
        val app = getApplication<Application>()
        val cache = HashMap<String, org.json.JSONObject?>()
        fun spec(cls: String) = cache.getOrPut(cls) { client.objectInfo(cls) }
        val pripony = listOf(".safetensors", ".sft", ".gguf", ".pt", ".pth", ".ckpt", ".bin", ".onnx")
        fun jeModel(v: String) = pripony.any { v.lowercase().endsWith(it) }
        val out = mutableMapOf<String, StavVolby>()
        cz.promptlab.h3video.data.VolbyKaret.VSECHNY.forEach { v ->
            val soubory = linkedSetOf<String>()
            val uzly = linkedSetOf<String>()
            v.sablony.forEach { jmeno ->
                @Suppress("DiscouragedApi")
                val id = app.resources.getIdentifier(jmeno, "raw", app.packageName)
                if (id == 0) return@forEach
                val text = app.resources.openRawResource(id).bufferedReader().use { it.readText() }
                cz.promptlab.h3video.comfy.ServerAudit.collect(listOf(text)).forEach { (cls, vstupy) ->
                    val sp = spec(cls)
                    if (sp == null) { uzly += cls; return@forEach }
                    vstupy.distinct().forEach { (k, hodnota) ->
                        if (!jeModel(hodnota)) return@forEach
                        val moznosti = cz.promptlab.h3video.comfy.ServerAudit.options(sp, k)
                        if (!moznosti.isNullOrEmpty() && hodnota !in moznosti) soubory += hodnota
                    }
                }
            }
            v.soubory.forEach { f ->
                val (cls, k) = nacitacPro(f) ?: return@forEach
                val sp = spec(cls) ?: return@forEach
                val moznosti = cz.promptlab.h3video.comfy.ServerAudit.options(sp, k)
                if (moznosti != null && f !in moznosti) soubory += f
            }
            val velikosti = soubory.map { velikostGb(it) }
            out[v.klic] = StavVolby(soubory.toList(), uzly.toList(), velikosti.sumOf { it ?: 0.0 }, velikosti.any { it == null })
        }
        return out
    }

    private fun nacitacPro(soubor: String): Pair<String, String>? {
        if (soubor.lowercase().endsWith(".gguf")) return "UnetLoaderGGUF" to "unet_name"
        val slozka = cz.promptlab.h3video.comfy.Katalog.soubor(soubor)?.slozka ?: return null
        return when {
            "loras" in slozka -> "LoraLoaderModelOnly" to "lora_name"
            "diffusion_models" in slozka || "unet" in slozka -> "UNETLoader" to "unet_name"
            "text_encoders" in slozka -> "CLIPLoader" to "clip_name"
            "clip_vision" in slozka -> "CLIPVisionLoader" to "clip_name"
            "vae" in slozka -> "VAELoader" to "vae_name"
            "checkpoints" in slozka -> "CheckpointLoaderSimple" to "ckpt_name"
            "model_patches" in slozka -> "ModelPatchLoader" to "name"
            else -> null
        }
    }

    private fun velikostGb(soubor: String): Double? {
        val popis = cz.promptlab.h3video.comfy.Katalog.soubor(soubor)?.karta ?: return null
        val m = Regex("""\(([0-9]+(?:,[0-9]+)?)\s*(GB|MB)""").find(popis) ?: return null
        val cislo = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        return if (m.groupValues[2] == "MB") cislo / 1024 else cislo
    }

    private fun pohybRezimPro(m: Mode): cz.promptlab.h3video.data.PohybRezim? = when (m) {
        Mode.DANCE -> cz.promptlab.h3video.data.PohybRezim.HUDBA
        Mode.ANIMATE -> cz.promptlab.h3video.data.PohybRezim.VIDEO
        else -> null
    }
    val params: StateFlow<GenParams> = _params.asStateFlow()

    private val _history = MutableStateFlow(historyStore.all())
    val history: StateFlow<List<VideoItem>> = _history.asStateFlow()

    private val _server = MutableStateFlow(settings.serverUrlRaw)
    val server: StateFlow<String> = _server.asStateFlow()

    private val _serverConfigured = MutableStateFlow(settings.serverConfigured)
    val serverConfigured: StateFlow<Boolean> = _serverConfigured.asStateFlow()

    private val _check = MutableStateFlow(ServerCheck())
    val check: StateFlow<ServerCheck> = _check.asStateFlow()

    private val _serverStatus = MutableStateFlow(ServerStatus())
    val serverStatus: StateFlow<ServerStatus> = _serverStatus.asStateFlow()

    private val _aioAvailable = MutableStateFlow<Boolean?>(null)
    val aioAvailable: StateFlow<Boolean?> = _aioAvailable.asStateFlow()

    private val _advancedOpen = MutableStateFlow(false)
    val advancedOpen: StateFlow<Boolean> = _advancedOpen.asStateFlow()

    private val _update = MutableStateFlow<UpdateState>(UpdateState.Idle)

    private val _updatePoznamka = MutableStateFlow<String?>(null)
    val updatePoznamka: StateFlow<String?> = _updatePoznamka.asStateFlow()
    val update: StateFlow<UpdateState> = _update.asStateFlow()

    val versionName: String get() = UpdateChecker.currentVersionName(getApplication())
    val versionCode: Int get() = UpdateChecker.currentVersionCode(getApplication())

    init {
        safely("engine") { GenerationEngine.init(app) }

        cz.promptlab.h3video.comfy.ComfyClient.vychoziPopis = {
            cz.promptlab.h3video.comfy.UlohyPocitace.popisAppky(_params.value.mode.titleCesky, "", mod = _params.value.mode.name)
        }
        safely("update") { checkUpdate(silent = true) }
        safely("server") { watchServer() }
        safely("typ serveru") { zjistiTypServeru() }
        safely("foreground") { watchForegroundUpdates() }
        safely("resume") { resumeIfServerConfirms() }
    }

    private inline fun safely(what: String, block: () -> Unit) {
        runCatching(block).onFailure {
            android.util.Log.w("H3App", "start: krok \"$what\" selhal", it)
        }
    }

    private fun resumeIfServerConfirms() {
        if (settings.activePromptId == null) return
        viewModelScope.launch {
            runCatching {
                delay(1_500)
                GenerationEngine.resumeIfPending()
            }.onFailure { android.util.Log.w("H3App", "navazani selhalo", it) }
        }
    }

    private fun watchForegroundUpdates() {
        viewModelScope.launch {
            runCatching {
            val lifecycle = androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle
            val state = androidx.lifecycle.Lifecycle.State.STARTED
            var lastCheck = System.currentTimeMillis()
            while (true) {
                lifecycle.currentStateFlow.first { !it.isAtLeast(state) }
                lifecycle.currentStateFlow.first { it.isAtLeast(state) }
                if (System.currentTimeMillis() - lastCheck > 15 * 60_000L) {
                    lastCheck = System.currentTimeMillis()
                    checkUpdate(silent = true)
                }
            }
            }.onFailure { android.util.Log.w("H3App", "hlidani aktualizaci skoncilo", it) }
        }
    }

    private fun watchServer() {
        viewModelScope.launch {
            runCatching {
            val lifecycle = androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle
            var offlineSince = 0L
            while (true) {

                lifecycle.currentStateFlow.first { it.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) }

                val running = GenerationEngine.state.value as? GenState.Running
                if (running != null) {
                    _serverStatus.value =
                        if (running.offline) ServerStatus(ServerState.OFFLINE, duringRun = true)
                        else ServerStatus(ServerState.ONLINE)
                    offlineSince = 0L
                    delay(5_000)
                    continue
                }
                val alive = withContext(Dispatchers.IO) {
                    runCatching { ComfyClient(settings.serverUrl).isAlive() }.getOrDefault(false)
                }
                if (alive) {

                    if (offlineSince != 0L && settings.activePromptId != null &&
                        GenerationEngine.state.value !is GenState.Running
                    ) runCatching { GenerationEngine.resumeIfPending() }
                    offlineSince = 0L
                    _serverStatus.value = ServerStatus(ServerState.ONLINE)

                    if (_aioAvailable.value == null) {
                        _aioAvailable.value = withContext(Dispatchers.IO) {
                            runCatching { ComfyClient(settings.serverUrl).hasAllInOne() }
                                .getOrNull()
                        }
                    }
                } else {
                    _aioAvailable.value = null
                    if (offlineSince == 0L) offlineSince = System.currentTimeMillis()
                    _serverStatus.value = ServerStatus(
                        ServerState.OFFLINE,
                        ((System.currentTimeMillis() - offlineSince) / 1000).toInt()
                    )
                }

                delay(if (alive) 30_000L else 8_000L)
            }
            }.onFailure { android.util.Log.w("H3App", "hlidani serveru skoncilo", it) }
        }
    }

    fun stopServer(onDone: (String) -> Unit) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).requestServerStop() }
                    .getOrDefault(false)
            }
            _serverStatus.value = ServerStatus(if (ok) ServerState.OFFLINE else ServerState.UNKNOWN)
            onDone(
                if (ok) t("ComfyUI vypnuto, grafika je volná")
                else t("Nepovedlo se – běží na počítači spouštěč?")
            )
        }
    }

    fun refreshServerStatus() {
        viewModelScope.launch {
            val alive = withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).isAlive() }.getOrDefault(false)
            }
            if (alive) _serverStatus.value = ServerStatus(ServerState.ONLINE)
        }
    }

    private var updateCheckJob: kotlinx.coroutines.Job? = null

    fun checkUpdate(silent: Boolean = false) {
        if (_update.value is UpdateState.Downloading) return

        (_update.value as? UpdateState.Ready)?.let { pripravena ->
            if (updateCheckJob?.isActive == true) return

            if (!silent) _updatePoznamka.value = t("  Hledám novou verzi…").trim()
            updateCheckJob = viewModelScope.launch {
                val vysledek = withContext(Dispatchers.IO) {
                    runCatching { UpdateChecker.check(getApplication(), settings.githubToken) }
                }
                val info = vysledek.getOrNull()
                if (_update.value === pripravena && UpdateChecker.nahraditPripravenou(pripravena.info, info)) {
                    val nova = info!!
                    _updatePoznamka.value = null

                    runCatching { pripravena.apk.delete() }
                    _update.value = UpdateState.Available(nova)
                    if (!UpdateChecker.meritkovaSit(getApplication())) downloadUpdate(nova, tiche = pripravena.tiche)
                } else if (!silent) {
                    _updatePoznamka.value = if (vysledek.isFailure) t("Aktualizaci se nepodařilo ověřit") else t("Máš nejnovější verzi.")
                }
            }
            return
        }
        _updatePoznamka.value = null

        if (silent && updateCheckJob?.isActive == true) return
        updateCheckJob?.cancel()
        if (!silent) _update.value = UpdateState.Checking
        updateCheckJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { UpdateChecker.check(getApplication(), settings.githubToken) }
            }
            result.fold(
                onSuccess = { info ->
                    _update.value = when {
                        info != null -> UpdateState.Available(info)
                        silent -> UpdateState.Idle
                        else -> UpdateState.UpToDate
                    }

                    if (info != null && silent && !UpdateChecker.meritkovaSit(getApplication())) downloadUpdate(info, tiche = true)
                },

                onFailure = {
                    _update.value =
                        UpdateState.Failed(it.message ?: t("Aktualizaci se nepodařilo ověřit"))
                }
            )
        }
    }

    fun downloadUpdate(info: UpdateInfo, tiche: Boolean = false) {
        if (!tiche) updateCheckJob?.cancel()

        (_update.value as? UpdateState.Downloading)?.let { d ->
            if (d.tiche && !tiche) _update.value = d.copy(tiche = false)
            return
        }

        UpdateChecker.stazeno(getApplication(), info)?.let { apk ->
            _update.value = UpdateState.Ready(info, apk, tiche)
            if (tiche) UpdateChecker.oznamPripraveno(getApplication(), info, apk)
            return
        }
        _update.value = UpdateState.Downloading(info, 0f, tiche)
        viewModelScope.launch { drzNazivu("aktualizace") {

            val nejnovejsi = withContext(Dispatchers.IO) {
                runCatching { UpdateChecker.check(getApplication(), settings.githubToken) }
                    .getOrNull()
            } ?: info

            fun jeTiche() = (_update.value as? UpdateState.Downloading)?.tiche ?: tiche
            _update.value = UpdateState.Downloading(nejnovejsi, 0f, jeTiche())
            val result = withContext(Dispatchers.IO) {
                val postup: (Float) -> Unit = { p -> _update.value = UpdateState.Downloading(nejnovejsi, p, jeTiche()) }

                runCatching {
                    if (tiche) UpdateChecker.download(getApplication(), nejnovejsi, settings.githubToken, postup)
                    else UpdateChecker.downloadSystemem(getApplication(), nejnovejsi, settings.githubToken, postup)
                }
                    .recoverCatching { e ->
                        if (e is IllegalStateException && e.message?.contains("kontrolnímu součtu") == true) throw e
                        UpdateChecker.download(getApplication(), nejnovejsi, settings.githubToken, postup)
                    }
            }
            val bylTiche = jeTiche()
            _update.value = result.fold(
                onSuccess = { UpdateState.Ready(nejnovejsi, it, bylTiche) },

                onFailure = {
                    if (bylTiche) UpdateState.Available(nejnovejsi)
                    else UpdateState.Failed(t("Stažení se nepovedlo: %s").format(it.message))
                }
            )
            result.getOrNull()?.let { if (bylTiche) UpdateChecker.oznamPripraveno(getApplication(), nejnovejsi, it) }
        }
}
    }

    fun dismissUpdate() { _update.value = UpdateState.Idle }

    private val _crash = MutableStateFlow(H3App.lastCrash(app))
    val crash: StateFlow<String?> = _crash.asStateFlow()

    fun clearCrash() {
        H3App.clearLastCrash(getApplication())
        _crash.value = null
    }

    private val _token = MutableStateFlow(settings.githubTokenRaw)
    val token: StateFlow<String> = _token.asStateFlow()

    fun setToken(v: String) { _token.value = v }

    fun saveToken() {
        settings.githubToken = _token.value
        _token.value = settings.githubTokenRaw
        checkUpdate()
    }

    fun selectTab(t: Tab) { _tab.value = t }

    private val _nastaveniOblast = MutableStateFlow<String?>(null)
    val nastaveniOblast: StateFlow<String?> = _nastaveniOblast.asStateFlow()
    fun otevriNastaveni(oblast: String) { _nastaveniOblast.value = oblast; _tab.value = Tab.SETTINGS }
    fun nastaveniOblastPrevzata() { _nastaveniOblast.value = null }

    fun toggleAdvanced() { _advancedOpen.value = !_advancedOpen.value }

    private val _availableLoras = MutableStateFlow<List<String>>(emptyList())
    val availableLoras: StateFlow<List<String>> = _availableLoras.asStateFlow()

    private val _loraError = MutableStateFlow<String?>(null)
    val loraError: StateFlow<String?> = _loraError.asStateFlow()

    fun loadLoras() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).loraNames() }
            }
            res.fold(
                onSuccess = { _availableLoras.value = it; _loraError.value = null; nactiPopisyLor(it) },
                onFailure = { _loraError.value = t("Seznam LoRA se nepodařilo načíst — server neodpovídá.") }
            )
        }
    }

    private val _refModPostavy = MutableStateFlow<List<cz.promptlab.h3video.data.RefModPostava>?>(null)
    val refModPostavy: StateFlow<List<cz.promptlab.h3video.data.RefModPostava>?> = _refModPostavy.asStateFlow()
    private val _refModChyba = MutableStateFlow<String?>(null)
    val refModChyba: StateFlow<String?> = _refModChyba.asStateFlow()
    private val _refModNahledy = MutableStateFlow<Map<String, android.graphics.Bitmap>>(emptyMap())
    val refModNahledy: StateFlow<Map<String, android.graphics.Bitmap>> = _refModNahledy.asStateFlow()

    fun nactiRefModPostavy() {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val c = ComfyClient(settings.serverUrl)
                    val seznam = c.refModPostavy()
                    val nahledy = seznam.orEmpty().filter { it.nazev !in _refModNahledy.value }.mapNotNull { r ->
                        runCatching { c.refModNahled(r.nazev) }.getOrNull()
                            ?.let { b -> android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) }?.let { r.nazev to it }
                    }.toMap()
                    seznam to nahledy
                }
            }
            res.fold(
                onSuccess = { (seznam, nahledy) ->
                    _refModPostavy.value = seznam.orEmpty()
                    _refModNahledy.value = _refModNahledy.value + nahledy
                    _refModChyba.value = if (seznam == null) t("Na počítači chybí balík pro postavy (RefMod).") else null
                },
                onFailure = { _refModChyba.value = t("Seznam postav se nepodařilo načíst — server neodpovídá.") },
            )
        }
    }

    fun setSpeakerRefMod(key: Int, r: cz.promptlab.h3video.data.RefModPostava?) = updateSpeaker(key) { it.copy(refmod = r) }

    private val _availableUnets = MutableStateFlow<List<String>>(emptyList())
    val availableUnets: StateFlow<List<String>> = _availableUnets.asStateFlow()

    private val _unetError = MutableStateFlow<String?>(null)
    val unetError: StateFlow<String?> = _unetError.asStateFlow()

    fun loadUnets() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).unetNames() }
            }.fold(
                onSuccess = { _availableUnets.value = it; _unetError.value = null },
                onFailure = { _unetError.value = t("Seznam modelů se nepodařilo načíst — server neodpovídá.") }
            )
        }
    }

    fun setUnet(name: String) = update { it.copy(unetFl2va = name) }

    fun setImageModelKroky(kroky: Int) = update {
        val v = kroky.coerceIn(ZImageBuilder.KROKY_MIN, ZImageBuilder.KROKY_MAX)
        if (it.mode == Mode.SBLIST) it.copy(sbListKroky = v) else it.copy(zimageKroky = v)
    }

    fun setImageModelCfg(cfg: Float) = update {
        val v = cfg.coerceIn(1f, ZImageBuilder.CFG_MAX)
        if (it.mode == Mode.SBLIST) it.copy(sbListCfg = v) else it.copy(zimageCfg = v)
    }

    fun setImageModel(id: String) = update {

        val m = cz.promptlab.h3video.comfy.T2iModel.zId(id)
        it.copy(zimageModel = id, zimageKroky = 0, zimageCfg = 0f, aspect = m.pomerProBeh(it.aspect))
    }

    fun addLora(name: String) {
        update { p ->
            if (p.extraLoras.any { it.name == name }) p
            else p.copy(extraLoras = p.extraLoras + LoraEntry(
                name,

                strength = if (cz.promptlab.h3video.data.PovLora.druh(name) != null) cz.promptlab.h3video.data.PovLora.VYCHOZI_SILA else 1f,
            ))
        }

        if (cz.promptlab.h3video.data.PovLora.druh(name) == null) upravZadaniOSpoustec(name, pridat = true)

        viewModelScope.launch {
            val sila = cz.promptlab.h3video.data.LoraOdAutora.sila(metaLory(name)) ?: return@launch
            update { p ->
                p.copy(extraLoras = p.extraLoras.map { if (it.name == name && it.strength == 1f) it.copy(strength = sila) else it })
            }
        }
    }

    private val metaCache = mutableMapOf<String, org.json.JSONObject?>()
    private val _loraPopisy = MutableStateFlow<Map<String, String>>(emptyMap())

    val loraPopisy: StateFlow<Map<String, String>> = _loraPopisy.asStateFlow()

    private suspend fun metaLory(name: String): org.json.JSONObject? {
        if (name.isBlank()) return null
        if (metaCache.containsKey(name)) return metaCache[name]
        val meta = _editLoras.value.files.firstOrNull { it.name == name }?.metadata
            ?: withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).loraMetadata(name) }.getOrNull()
            }

        if (meta != null) {
            metaCache[name] = meta
            cz.promptlab.h3video.data.LoraOdAutora.popis(meta)?.let { popis -> _loraPopisy.value = _loraPopisy.value + (name to popis) }
        }
        return meta
    }

    private var popisyJob: kotlinx.coroutines.Job? = null

    private fun nactiPopisyLor(jmena: List<String>) {
        if (popisyJob?.isActive == true) return
        val chybi = jmena.filter { cz.promptlab.h3video.data.SbLory.jeH3(it) && !metaCache.containsKey(it) }
        if (chybi.isEmpty()) return
        popisyJob = viewModelScope.launch { for (j in chybi) metaLory(j) }
    }

    fun nactiPopisLory(name: String) {
        if (name.isBlank() || metaCache.containsKey(name)) return
        viewModelScope.launch { metaLory(name) }
    }

    fun removeLora(name: String) {
        update { p -> p.copy(extraLoras = p.extraLoras.filterNot { it.name == name }) }

        upravZadaniOSpoustec(name, pridat = false)
    }

    private val spoustecCache = mutableMapOf<String, String?>()

    private fun upravZadaniOSpoustec(name: String, pridat: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val slovo = zjistiSpoustec(name) ?: return@launch
            update { p ->
                p.copy(
                    prompt = cz.promptlab.h3video.data.LoraTrigger.dosad(
                        p.prompt,
                        stary = if (pridat) null else slovo,
                        novy = if (pridat) slovo else null,
                    )
                )
            }
        }
    }

    private suspend fun zjistiSpoustec(name: String): String? {
        if (spoustecCache.containsKey(name)) return spoustecCache[name]
        spoustec(name)?.let { spoustecCache[name] = it; return it }
        val meta = metaLory(name)

        val slovo = cz.promptlab.h3video.data.LoraTrigger.zMetadat(meta)
            ?: cz.promptlab.h3video.data.H3LoraTriggery.pro(name)
        spoustecCache[name] = slovo
        return slovo
    }

    fun setLoraEnabled(name: String, on: Boolean) = update { p ->
        p.copy(extraLoras = p.extraLoras.map { if (it.name == name) it.copy(enabled = on) else it })
    }

    fun setLoraStrength(name: String, strength: Float) = update { p ->
        p.copy(extraLoras = p.extraLoras.map { if (it.name == name) it.copy(strength = strength) else it })
    }

    fun resetToWorkflowDefaults() {
        update {

            it.profile.applyTo(it)
        }
    }

    fun matchesWorkflow(p: GenParams): Boolean {
        val prof = p.profile
        return p.steps == prof.steps && p.sampler == prof.sampler &&
            p.scheduler == prof.scheduler && p.shiftVideo == prof.shiftVideo &&
            p.turboLoraOn == prof.useLora
    }

    fun setProfile(profile: Profile) {
        if (profile == _params.value.profile) return

        update { profile.applyTo(it) }
    }

    private fun hlidejProfilKCeste() {
        val p = _params.value

        if (p.profile.jenReference) {
            if (!cz.promptlab.h3video.data.singularityJde(p.mode, _aio.value.mode)) update { Profile.TURBO.applyTo(it) }
            return
        }
        if (!p.profile.bezReferenci) return
        val referencni = cz.promptlab.h3video.data.jeReferencniCesta(
            p.mode, _aio.value.mode.usesRefWeights, _uprava.value.rezim, _uprava.value.motorPostavy)
        if (referencni) update { Profile.TURBO.applyTo(it) }
    }

    fun setTurboLoraOn(on: Boolean) = update { it.copy(turboLoraOn = on) }

    fun setTurboLoraStrength(s: Float) = update { it.copy(turboLoraStrength = s) }

    fun setAioDetaily(on: Boolean) = update { it.copy(detaily = on) }
    fun setAioDetailySila(v: Float) = update {
        it.copy(detailySila = v.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX))
    }

    fun setTurboLora(file: String) = update { p ->
        val known = TURBO.profileFor(file)
        p.copy(
            turboLora = file,
            turboLoraOn = true,
            steps = known?.steps ?: p.steps,
            shiftVideo = known?.shiftVideo ?: p.shiftVideo,
        )
    }

    private val _jazykTextu = MutableStateFlow(cz.promptlab.h3video.data.Jazyk.volba)

    fun setJazyk(v: cz.promptlab.h3video.data.Jazyk.Volba) {
        cz.promptlab.h3video.data.Jazyk.nastav(v)
        settings.jazyk = v.kod
        _jazykTextu.value = v
    }

    fun setMode(mode: Mode) {
        if (mode == _params.value.mode) return

        if (pevnySeedPristiBeh?.karta != mode) pevnySeedPristiBeh = null
        prepniKartu(mode)
        synchronizujKoncept()
    }

    private fun prepniKartu(mode: Mode) {

        val opoustena = _params.value.mode
        if (konceptyZapnute() && cz.promptlab.h3video.data.Koncepty.umi(opoustena) && !konceptPrebira) {
            val stav = stavKaretProKoncept()
            viewModelScope.launch { konceptyZamek.withLock { ulozKoncept(opoustena, stav) } }
        }

        val next = _params.value.copy(
            mode = mode, prompt = settings.promptFor(mode),
            aspect = settings.aspectFor(mode) ?: _params.value.aspect,
        )
        _params.value = next
        settings.save(next)
        hlidejProfilKCeste()
    }

    fun update(block: (GenParams) -> GenParams) {
        val next = block(_params.value)
        _params.value = next
        settings.save(next)
    }

    private fun mediaDir() = File(getApplication<Application>().filesDir, "refs").apply { mkdirs() }

    private suspend fun importMedia(uri: Uri, baseName: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            val display = resolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) c.getString(i) else null
            }
            val ext = display?.substringAfterLast('.', "")?.takeIf { it.isNotEmpty() }
                ?: android.webkit.MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(resolver.getType(uri))
                ?: "bin"

            val docasny = File(mediaDir(), "$baseName.$ext.part")
            val nacteno = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    docasny.outputStream().use { input.copyTo(it) }
                } != null && docasny.length() > 0
            }.getOrDefault(false)
            if (!nacteno) { docasny.delete(); return@runCatching null }

            mediaDir().listFiles { f -> f != docasny && f.nameWithoutExtension == baseName }?.forEach { it.delete() }
            val target = File(mediaDir(), "$baseName.$ext")
            if (!docasny.renameTo(target)) { docasny.delete(); return@runCatching null }
            target
        }.getOrNull()
    }

    fun validation(p: GenParams): String? {

        val zadaniKarty = makeRunner(p).prompt +
            (if (p.mode == Mode.RESTORE) " " + _restore.value.pokyn else "")
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadaniKarty))
            return cz.promptlab.h3video.data.NezletiliPojistka.HLASKA

        val naAio = p.mode == Mode.ALLINONE ||
            (p.mode == Mode.UPRAVA_VIDEA &&
                (_uprava.value.rezim == cz.promptlab.h3video.data.UpravaRezim.PREMALOVAT ||
                    _uprava.value.motorPostavy == cz.promptlab.h3video.data.PostavaMotor.H3)) ||
            (p.mode == Mode.VYLEPSENI_VIDEA &&
                _vylepseni.value.rezim == cz.promptlab.h3video.data.VylepseniRezim.ZVETSIT)
        if (naAio && _aioAvailable.value == false) {
            return t("Na serveru chybí balík ComfyUI-ALLinONE-MinimaxH3 – nainstaluj ho " +
                "v ComfyUI a restartuj server.")
        }

        val referencni = cz.promptlab.h3video.data.jeReferencniCesta(
            p.mode, _aio.value.mode.usesRefWeights, _uprava.value.rezim, _uprava.value.motorPostavy)
        if (referencni && p.profile.bezReferenci) {
            return t("Profil %s nejde použít s referencemi – přepni profil.").format(p.profile.title)
        }
        if (p.profile.jenReference && !cz.promptlab.h3video.data.singularityJde(p.mode, _aio.value.mode)) {
            return t("Profil %s jde jen v Referenci All in One – přepni profil.").format(p.profile.title)
        }
        return when (p.mode) {
            Mode.PROJEKT, Mode.CHAT -> null
            Mode.TALK -> validateScene(_scene.value)
            Mode.SCENAR -> cz.promptlab.h3video.data.ScenarFilm.problem(_scenar.value)
            Mode.LONG -> longProblem(_long.value)
            Mode.ALLINONE -> aioProblem(_aio.value)
            Mode.EDIT -> imageEditProblem(_edit.value)
            Mode.UPSCALE -> upscaleProblem(_upscale.value)
            Mode.MODEL3D -> model3dProblem(_model3d.value)

            Mode.IMAGE -> if (jeH3Obrazek(p)) cz.promptlab.h3video.data.h3ImageProblem(h3Scena(p))
                else if (p.prompt.isBlank()) t("Napiš, co má na obrázku být.") else null
            Mode.H3IMAGE -> cz.promptlab.h3video.data.h3ImageProblem(_h3image.value)

            Mode.SBLIST -> if (jeH3Obrazek(p)) cz.promptlab.h3video.data.h3ImageProblem(h3Scena(p))
                else if (p.prompt.isBlank()) t("Napiš, o čem má storyboard být.") else null
            Mode.THREESTEP ->
                if (p.prompt.isBlank()) t("Napiš, co se má ve videu dít.") else null
            Mode.MUSIC -> musicProblem(_music.value)
            Mode.DANCE -> cz.promptlab.h3video.data.danceProblem(_dance.value)
            Mode.ANIMATE -> cz.promptlab.h3video.data.animateProblem(_animate.value)
            Mode.POHYB -> when (_pohyb.value) {
                cz.promptlab.h3video.data.PohybRezim.HUDBA ->
                    cz.promptlab.h3video.data.danceProblem(_dance.value)
                cz.promptlab.h3video.data.PohybRezim.VIDEO ->
                    cz.promptlab.h3video.data.animateProblem(_animate.value)
            }
            Mode.UPRAVA_VIDEA -> cz.promptlab.h3video.data.upravaProblem(_uprava.value)
            Mode.VYLEPSENI_VIDEA -> cz.promptlab.h3video.data.vylepseniProblem(_vylepseni.value)
            Mode.LONGMM -> cz.promptlab.h3video.data.longMmProblem(_longMm.value)
            Mode.SBFILM -> cz.promptlab.h3video.data.sbFilmProblem(_sbFilm.value)
            Mode.PREVIS -> cz.promptlab.h3video.data.previsProblem(_previs.value)
            Mode.RESTORE -> restoreProblem(_restore.value)
            Mode.ANGLE -> angleProblem(_angle.value)
            Mode.FACESWAP -> faceSwapProblem(_swap.value.ucinna(_inpaintLoras.value))
            Mode.INPAINT -> inpaintProblem(_inpaint.value.ucinna(_inpaintLoras.value))
        }
    }

    fun validateScene(s: TalkScene): String? = cz.promptlab.h3video.data.TalkFilm.kontrola(s)

    private val vsechnySceny: List<StateFlow<Any?>> get() = listOf(
        _params, _scene, _aio, _edit, _upscale, _music,
        _restore, _angle, _swap, _inpaint, _long, _model3d, _dance, _animate, _longMm, _sbFilm,
        _uprava, _vylepseni, _pohyb, _previs, _scenar, _h3image,
        _aioAvailable, _inpaintLoras, _jazykTextu,
    )

    val problem: StateFlow<String?> by lazy {
        combine(vsechnySceny) { validation(_params.value) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    val hints: StateFlow<List<String>> by lazy {
        combine(vsechnySceny) { hints(_params.value) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val odhadCasu: StateFlow<String?> by lazy {

        combine(vsechnySceny + _history) { }
            .debounce(300)
            .map { odhadCasu(_params.value) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    private fun odhadCasu(p: GenParams): String? {
        val odhad = cz.promptlab.h3video.beh.OdhadCasu
        val behy = _history.value.filter { it.volba.isNotBlank() && it.tookSeconds > 0 }.ifEmpty { return null }
        val karta = if (p.mode == Mode.POHYB) _pohyb.value.karta else p.mode

        val z = when {

            karta == Mode.TALK || karta == Mode.SCENAR -> cz.promptlab.h3video.beh.ZadaniBehu(p.copy(mode = karta))

            else -> runCatching {
                GenerationEngine.zachyt(makeRunner(if (jeH3Obrazek(p)) p.copy(mode = Mode.H3IMAGE) else p).spust)?.zadani
            }.getOrNull()
        } ?: return null
        return odhad.odhad(odhad.behy(behy, odhad.volba(z)), odhad.delka(z))?.let(odhad::text)
    }

    fun hints(p: GenParams): List<String> {
        val out = mutableListOf<String>()

        if (p.mode == Mode.ALLINONE) return aioHints(_aio.value, p)

        if (p.mode == Mode.EDIT) return imageEditHints(_edit.value)
        if (p.mode == Mode.UPSCALE) return upscaleHints(_upscale.value)

        if (p.mode == Mode.IMAGE || p.mode == Mode.SBLIST || p.mode == Mode.H3IMAGE) return emptyList()
        if (p.mode == Mode.MUSIC) return musicHints(_music.value)
        if (p.mode == Mode.DANCE) return cz.promptlab.h3video.data.danceHints(_dance.value)
        if (p.mode == Mode.ANIMATE) return emptyList()
        if (p.mode == Mode.POHYB) return hints(p.copy(mode = _pohyb.value.karta))
        if (p.mode == Mode.UPRAVA_VIDEA) return when (_uprava.value.rezim) {
            cz.promptlab.h3video.data.UpravaRezim.PREMALOVAT -> aioHints(_uprava.value.doAio(), p)
            cz.promptlab.h3video.data.UpravaRezim.POSTAVA -> emptyList()
            cz.promptlab.h3video.data.UpravaRezim.PREDLOHA -> emptyList()
            cz.promptlab.h3video.data.UpravaRezim.ZADANI -> emptyList()
            cz.promptlab.h3video.data.UpravaRezim.HLAS -> emptyList()
            cz.promptlab.h3video.data.UpravaRezim.RYCHLOST -> emptyList()
        }
        if (p.mode == Mode.VYLEPSENI_VIDEA) return emptyList()

        if (p.mode == Mode.PREVIS) return emptyList()
        if (p.mode == Mode.LONGMM) return cz.promptlab.h3video.data.longMmHints(_longMm.value)
        if (p.mode == Mode.RESTORE) return emptyList()

        if (p.mode == Mode.MODEL3D) return emptyList()

        if (p.mode == Mode.ANGLE) return emptyList()
        if (p.mode == Mode.FACESWAP) return faceSwapHints(_swap.value)
        if (p.mode == Mode.INPAINT) return inpaintHints(_inpaint.value)

        val refCesta = p.mode.usesRefModel
        if (refCesta && p.turboLoraOn) {
        }
        if (refCesta && p.refImageSize != "max") {
        }
        if (p.shiftVideo != p.profile.shiftVideo) {
            out += t("Sigma shift je %.2f, workflow má u tohoto profilu %.2f. Odchylka mění celý průběh vzorkování.")
                .format(p.shiftVideo, p.profile.shiftVideo)
        }

        if (refCesta && p.resolution.pixels < p.nativeResolution.pixels) {
            out += t("Rozlišení %s je pod plátnem modelu " +
                "(%s) – obraz bývá měkčí a tváře méně přesné.").format(p.resolution.label, p.nativeResolution.label)
        }
        if (p.mode == Mode.TALK) {
            val s = _scene.value
            if (s.speakers.size > s.viditelne.size) {
                out += t("Postava bez fotky se do videa nedostane – model nemá podle čeho ji vytvořit.")
            }
        }
        if (p.frames < cz.promptlab.h3video.data.TRAINED_MIN_FRAMES) {
            out += t("Délka pod 5 s je mimo trénovaný rozsah modelu – výsledek bývá horší.")
        }
        if (p.aboveNative) {
            out += t("Rozlišení %s je o %d %% víc bodů než " +
                "plátno modelu (%s). Generovat se to dá, jen to trvá " +
                "déle a detaily bývají měkčí – ostřejší HD spíš vyjde z nativu a zvětšení " +
                "v kartě Upravit video.").format(p.resolution.label, p.nativeOverhead, p.nativeResolution.label)
        }
        return out
    }

    val queue: StateFlow<List<QueuedRun>> get() = RunQueue.queue

    fun removeFromQueue(id: Long) {
        RunQueue.remove(id)
        upravyVeFronte.remove(id)?.let { filmId -> uvolniZnackyFilmu(filmId) }
    }

    private val upravyVeFronte = java.util.concurrent.ConcurrentHashMap<Long, String>()

    private fun zaradUpravuFilmu(filmId: String, run: QueuedRun) {
        upravyVeFronte[run.id] = filmId
        RunQueue.add(run.copy(spust = {
            upravyVeFronte.remove(run.id)
            run.spust()
        }))
    }

    private fun uvolniZnackyFilmu(filmId: String) {
        _hudbaVeFronte.value = _hudbaVeFronte.value - filmId
        _ostreniVeFronte.value = _ostreniVeFronte.value - filmId
        _postVeFronte.value = _postVeFronte.value - filmId
    }

    fun start() {
        val p = _params.value
        if (validation(p) != null) return

        if (p.mode == Mode.SBFILM) { natocitSbFilm(); return }

        if (p.mode == Mode.TALK && cz.promptlab.h3video.data.TalkFilm.kPrekladu(_scene.value).isNotEmpty()) { prelozPopisyDialogu(); return }

        if (p.mode == Mode.SCENAR && cz.promptlab.h3video.data.ScenarFilm.kPrekladu(_scenar.value).isNotEmpty()) {
            prelozPopisy(cz.promptlab.h3video.data.ScenarFilm.kPrekladu(_scenar.value)) { pr -> updateScenar { it.copy(preklady = it.preklady + pr) } }
            return
        }

        cilMaskyKPrekladu(p)?.let { (cil, zapis) ->
            oznacPracePole(listOf(if (p.mode == Mode.ALLINONE) PromptPole.AIO else PromptPole.VIDEO_POPIS))
            prelozPopisy(listOf(cil), priChybe = { prelozeneCileMasky += cil }) { pr ->
                val en = pr[cil].orEmpty().ifBlank { cil }
                prelozeneCileMasky += en
                zapis(en)
            }
            return
        }
        settings.save(p)

        val pevny = cz.promptlab.h3video.data.PevnySeed.proBeh(pevnySeedPristiBeh, p.mode, if (p.mode == Mode.POHYB) _pohyb.value.karta else null)
        if (pevny != null) pevnySeedPristiBeh = null
        val pb = cz.promptlab.h3video.data.PevnySeed.params(p, pevny)

        val cekaVeFronte = GenerationEngine.isRunning || RunQueue.queue.value.isNotEmpty()
        val karta = if (pb.mode == Mode.POHYB) _pohyb.value.karta else pb.mode

        val zadaniKarty = snimekKarty(pb.mode)
        if (cekaVeFronte && karta in KARTY_SE_SOUBORY) {

            val zachycene = zachytSceny(karta)
            val pKarty = if (pb.mode == Mode.POHYB) pb.copy(mode = karta) else pb
            viewModelScope.launch {
                zarazeniDoFronty.withLock {
                    val zmrazene = withContext(Dispatchers.IO) { runCatching { zmrazSoubory(zachycene) }.getOrNull() }
                    if (zmrazene == null) {
                        val hlaska = t("Nepodařilo se připravit soubory pro čekající úlohu. Zkus ji zařadit znovu.")

                        if (GenerationEngine.isRunning)
                            android.widget.Toast.makeText(getApplication(), hlaska, android.widget.Toast.LENGTH_LONG).show()
                        GenerationEngine.reportQueueFailure(karta.title, hlaska)
                        return@withLock
                    }
                    RunQueue.add(seZadanimKarty(RunQueue.trvale(makeRunner(pKarty, zmrazene, pevny), null), zadaniKarty))
                }
            }
            return
        }
        if (cekaVeFronte) {

            val beh = makeRunner(pb, pevnySeed = pevny)
            viewModelScope.launch {
                zarazeniDoFronty.withLock {
                    val snimek = withContext(Dispatchers.IO) { snimekVstupu() }
                    RunQueue.add(seZadanimKarty(seSnimkem(RunQueue.trvale(beh, snimek), snimek), zadaniKarty))
                }
            }
            return
        }
        RunQueue.add(seZadanimKarty(makeRunner(pb, pevnySeed = pevny), zadaniKarty))
    }

    private fun snimekKarty(m: Mode): String = runCatching {
        cz.promptlab.h3video.data.ZnovuSUpravou.snimek(m, stavKaretProKoncept()) { f -> konceptySoubory[klicSouboru(f)] }
    }.getOrDefault("")

    private fun seZadanimKarty(run: QueuedRun, snimek: String): QueuedRun =
        if (snimek.isEmpty()) run else run.copy(spust = {
            GenerationEngine.pouzijZadaniKarty(snimek)
            try { run.spust() } finally { GenerationEngine.pouzijZadaniKarty("") }
        })

    private fun snimekVstupu(): GenerationEngine.SnimekVstupu? = runCatching {
        val koren = getApplication<Application>().filesDir
        val cil = File(frontaDir(), "snimek_" + System.nanoTime())
        val mapa = HashMap<String, File>()
        koren.walkTopDown()
            .onEnter { it == koren || it.name !in SNIMEK_VYNECHAT }
            .filter { it.isFile && !it.name.endsWith(".part") }
            .forEach { f ->
                val n = File(cil, f.relativeTo(koren).path)
                n.parentFile?.mkdirs()
                if (runCatching { android.system.Os.link(f.absolutePath, n.absolutePath) }.isSuccess) mapa[f.absolutePath] = n
            }
        GenerationEngine.SnimekVstupu(cil, mapa)
    }.getOrNull()

    private fun seSnimkem(run: QueuedRun, snimek: GenerationEngine.SnimekVstupu?): QueuedRun =
        if (snimek == null) run else run.copy(spust = {
            GenerationEngine.pouzijSnimek(snimek)
            try { run.spust() } finally { GenerationEngine.pouzijSnimek(null) }
        })

    private val SNIMEK_VYNECHAT = setOf("videos", "templates", "nahledy3d")

    private val KARTY_SE_SOUBORY = setOf(Mode.UPRAVA_VIDEA, Mode.VYLEPSENI_VIDEA, Mode.ANIMATE, Mode.DANCE, Mode.PREVIS)

    private data class ZmrazeneSceny(
        val uprava: cz.promptlab.h3video.data.UpravaScene? = null,
        val vylepseni: cz.promptlab.h3video.data.VylepseniScene? = null,
        val animate: cz.promptlab.h3video.data.AnimateScene? = null,
        val dance: cz.promptlab.h3video.data.DanceScene? = null,
        val previs: cz.promptlab.h3video.data.PrevisScene? = null,
    )

    private fun frontaDir(): File = File(getApplication<Application>().cacheDir, "fronta").apply { mkdirs() }

    private fun kopieProFrontu(f: File?, znacka: Long): File? = f?.takeIf { it.exists() }?.let {
        val cil = File(frontaDir(), "${znacka}_${it.name}")
        it.copyTo(cil, overwrite = true)
    }

    private val zarazeniDoFronty = kotlinx.coroutines.sync.Mutex()

    private fun zachytSceny(karta: Mode): ZmrazeneSceny = when (karta) {
        Mode.UPRAVA_VIDEA -> ZmrazeneSceny(uprava = _uprava.value)
        Mode.VYLEPSENI_VIDEA -> ZmrazeneSceny(vylepseni = _vylepseni.value)
        Mode.ANIMATE -> ZmrazeneSceny(animate = _animate.value)
        Mode.DANCE -> ZmrazeneSceny(dance = _dance.value)
        Mode.PREVIS -> ZmrazeneSceny(previs = _previs.value)
        else -> ZmrazeneSceny()
    }

    private fun zmrazSoubory(zachycene: ZmrazeneSceny): ZmrazeneSceny {
        val z = System.nanoTime()
        return when {
            zachycene.uprava != null -> zachycene.uprava.let { s ->
                ZmrazeneSceny(uprava = s.copy(
                    video = kopieProFrontu(s.video, z),
                    refs = s.refs.map { r -> r.copy(image = kopieProFrontu(r.image, z)) },
                    postava = kopieProFrontu(s.postava, z),
                    zadaniReference = kopieProFrontu(s.zadaniReference, z),
                    hlasVzorek = kopieProFrontu(s.hlasVzorek, z),
                ))
            }
            zachycene.vylepseni != null -> zachycene.vylepseni.let { s ->
                ZmrazeneSceny(vylepseni = s.copy(video = kopieProFrontu(s.video, z)))
            }
            zachycene.animate != null -> zachycene.animate.let { s ->
                ZmrazeneSceny(animate = s.copy(fotka = kopieProFrontu(s.fotka, z), video = kopieProFrontu(s.video, z)))
            }
            zachycene.dance != null -> zachycene.dance.let { s ->
                ZmrazeneSceny(dance = s.copy(fotka = kopieProFrontu(s.fotka, z), hudba = kopieProFrontu(s.hudba, z)))
            }
            zachycene.previs != null -> zachycene.previs.let { s ->
                ZmrazeneSceny(previs = s.copy(postavy = s.postavy.map { p -> p.copy(fotka = kopieProFrontu(p.fotka, z)) }))
            }
            else -> ZmrazeneSceny()
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.flow.combine(GenerationEngine.state, RunQueue.queue) { st, q ->
                q.isEmpty() && st !is GenState.Running
            }.collect { volno ->
                if (!volno) return@collect
                kotlinx.coroutines.delay(5_000)
                if (RunQueue.queue.value.isNotEmpty() || GenerationEngine.isRunning || RunQueue.maZapsane()) return@collect
                val mez = System.currentTimeMillis() - 2 * 60_000L
                frontaDir().listFiles()?.filter { it.lastModified() < mez }
                    ?.forEach { f -> runCatching { if (f.isDirectory) f.deleteRecursively() else f.delete() } }
            }
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {

            if (RunQueue.maZapsane()) { RunQueue.obnov(); return@launch }
            val mez = System.currentTimeMillis() - 2 * 24 * 3600 * 1000L
            frontaDir().listFiles()?.filter { it.lastModified() < mez }?.forEach { it.delete() }

            if (RunQueue.queue.value.isEmpty() && !GenerationEngine.isRunning) {
                frontaDir().listFiles { f -> f.isDirectory && f.name.startsWith("snimek_") }
                    ?.forEach { runCatching { it.deleteRecursively() } }
            }
        }
    }

    private fun jeH3Obrazek(p: GenParams): Boolean = when (p.mode) {
        Mode.IMAGE -> cz.promptlab.h3video.comfy.T2iModel.zId(p.zimageModel) == cz.promptlab.h3video.comfy.T2iModel.H3IMAGE

        Mode.SBLIST -> cz.promptlab.h3video.data.VolbyKaret.sbListH3(p.sbListModel, _skryteVolby.value)
        else -> false
    }

    private fun h3Scena(p: GenParams): cz.promptlab.h3video.data.H3ImageScene = _h3image.value.let {
        when (p.mode) {
            Mode.IMAGE -> it.copy(rezim = cz.promptlab.h3video.data.H3ImageRezim.OBRAZEK, fotky = emptyList(), vylepsit = p.obrazekVylepsit)
            Mode.SBLIST -> it.copy(rezim = cz.promptlab.h3video.data.H3ImageRezim.STORYBOARD)
            else -> it
        }
    }

    private fun makeRunner(p: GenParams, zmrazene: ZmrazeneSceny? = null, pevnySeed: Long? = null): QueuedRun {
        val id = System.nanoTime()
        return when (p.mode) {

            Mode.PROJEKT, Mode.CHAT -> QueuedRun(id, p.mode.title, "") { }
            Mode.TALK -> {

                val beh = cz.promptlab.h3video.data.TalkFilm.beh(_scene.value, p)

                QueuedRun(id, p.mode.title, beh.zadani.joinToString("\n\n")) {
                    GenerationEngine.start(
                        p.copy(prompt = beh.zadani.firstOrNull().orEmpty()),
                        beh.obrazky,
                        talkFilm = beh,
                    )
                }
            }

            Mode.SCENAR -> {

                val rozmery = _scenar.value.sceny.firstOrNull()?.obrazekFilmu?.let { ImageUtils.rozmery(it) }
                val beh = cz.promptlab.h3video.data.ScenarFilm.beh(_scenar.value, p, rozmery)
                QueuedRun(id, p.mode.title, beh.zadani.joinToString("\n\n")) {
                    GenerationEngine.start(
                        p.copy(prompt = beh.zadani.firstOrNull().orEmpty()),
                        beh.obrazky,
                        talkFilm = beh,
                    )
                }
            }

            Mode.POHYB -> makeRunner(p.copy(mode = _pohyb.value.karta), zmrazene, pevnySeed)

            Mode.UPRAVA_VIDEA -> {
                val s = zmrazene?.uprava ?: _uprava.value
                when (s.rezim) {
                    cz.promptlab.h3video.data.UpravaRezim.PREMALOVAT -> {
                        val aio = s.doAio()
                        QueuedRun(id, p.mode.title, aio.prompt) {
                            GenerationEngine.start(p.copy(prompt = aio.prompt), aio.uploadImages, aioScene = aio)
                        }
                    }
                    cz.promptlab.h3video.data.UpravaRezim.ZADANI ->
                        QueuedRun(id, p.mode.title, s.popis) {
                            GenerationEngine.start(
                                p.copy(prompt = s.popis, steps = cz.promptlab.h3video.comfy.BerniniBuilder.kroky(s)),
                                s.uploadImages, berniniScene = s,
                            )
                        }

                    cz.promptlab.h3video.data.UpravaRezim.HLAS ->
                        QueuedRun(id, p.mode.title, s.hlasNazev) {
                            GenerationEngine.start(
                                p.copy(prompt = s.hlasNazev, steps = cz.promptlab.h3video.comfy.HlasBuilder.KROKY),
                                emptyList(), hlasScene = s,
                            )
                        }

                    cz.promptlab.h3video.data.UpravaRezim.RYCHLOST ->
                        QueuedRun(id, p.mode.title, s.rychlostPopis) {
                            GenerationEngine.start(p.copy(prompt = s.rychlostPopis, steps = 1), emptyList(), rychlostScene = s)
                        }
                    cz.promptlab.h3video.data.UpravaRezim.PREDLOHA ->
                        QueuedRun(id, p.mode.title, s.popis) {
                            GenerationEngine.start(
                                p.copy(prompt = s.popis, steps = cz.promptlab.h3video.comfy.H3ControlNetBuilder.kroky(s)),
                                emptyList(), cnScene = s,
                            )
                        }
                    cz.promptlab.h3video.data.UpravaRezim.POSTAVA -> when (s.motorPostavy) {
                        cz.promptlab.h3video.data.PostavaMotor.SCAIL ->
                            QueuedRun(id, p.mode.title, s.popis) {
                                GenerationEngine.start(
                                    p.copy(prompt = s.popis, steps = cz.promptlab.h3video.comfy.ScailBuilder.STEPS),
                                    s.uploadImages, scailScene = s,
                                )
                            }

                        cz.promptlab.h3video.data.PostavaMotor.H3 -> {
                            val aio = s.doSwapAio().let { a ->

                                if (s.videoSirka > 0 && s.videoVyska > 0)
                                    a.copy(platno = cz.promptlab.h3video.data.presnePlatno(s.videoSirka, s.videoVyska, p.resolution.pixels))
                                else a
                            }
                            val lora = LoraEntry(cz.promptlab.h3video.data.UpravaScene.SWAP_LORA, true, 1f)
                            QueuedRun(id, p.mode.title, aio.prompt) {
                                GenerationEngine.start(
                                    p.copy(
                                        prompt = aio.prompt,
                                        extraLoras = p.extraLoras.filterNot { it.name == lora.name } + lora,
                                        aspect = cz.promptlab.h3video.data.Aspect.nejblizsi(s.videoSirka, s.videoVyska)
                                            ?: if (s.naVysku) cz.promptlab.h3video.data.Aspect.PORTRAIT_9_16
                                            else cz.promptlab.h3video.data.Aspect.LANDSCAPE_16_9,
                                    ),
                                    aio.uploadImages, aioScene = aio,
                                )
                            }
                        }
                    }
                }
            }

            Mode.PREVIS -> {
                val s = zmrazene?.previs ?: _previs.value
                val zadani = cz.promptlab.h3video.data.PrevisZadani.prompt(s)
                QueuedRun(id, p.mode.title, zadani) {
                    GenerationEngine.start(
                        p.copy(prompt = zadani, steps = cz.promptlab.h3video.comfy.H3ControlNetBuilder.kroky(s)),
                        s.fotky, previsScene = s,
                    )
                }
            }

            Mode.VYLEPSENI_VIDEA -> {
                val s = zmrazene?.vylepseni ?: _vylepseni.value
                when (s.rezim) {
                    cz.promptlab.h3video.data.VylepseniRezim.ZVETSIT -> {
                        val aio = s.doAio()
                        QueuedRun(id, p.mode.title, "") {
                            GenerationEngine.start(p.copy(prompt = ""), emptyList(), aioScene = aio)
                        }
                    }
                    cz.promptlab.h3video.data.VylepseniRezim.ZPLYNULIT ->
                        QueuedRun(id, p.mode.title, "") {
                            GenerationEngine.start(p.copy(prompt = "", steps = 1), emptyList(), interpScene = s)
                        }

                    cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT ->
                        QueuedRun(id, p.mode.title, "") {
                            GenerationEngine.start(
                                p.copy(prompt = "", steps = cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.KROKY),
                                emptyList(), interpScene = s,
                            )
                        }
                }
            }

            Mode.ALLINONE -> {
                val s = _aio.value
                QueuedRun(id, p.mode.title, s.prompt) {

                    GenerationEngine.start(p.copy(prompt = s.prompt), s.uploadImages, talkAudios = s.uploadAudios, aioScene = s)
                }
            }

            Mode.MODEL3D -> {
                val s = _model3d.value
                QueuedRun(id, p.mode.title, "") {
                    GenerationEngine.start(p, s.uploadImages, model3dScene = s)
                }
            }

            Mode.LONG -> {
                val s = _long.value

                val popis = s.aktivniUseky.firstOrNull()?.prompt.orEmpty()
                QueuedRun(id, p.mode.title, popis) {
                    GenerationEngine.start(
                        p.copy(prompt = popis),
                        s.uploadImages,
                        longScene = s,
                    )
                }
            }

            Mode.EDIT -> {
                val s = _edit.value

                if (s.motor == cz.promptlab.h3video.data.EditMotor.H3IMAGE) {
                    val h3 = s.jakoH3Image()
                    QueuedRun(id, p.mode.title, s.prompt) {
                        GenerationEngine.start(
                            p.copy(prompt = h3.prompt, steps = cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS),
                            h3.uploadImages,
                            h3ImageScene = h3,
                        )
                    }
                } else

                QueuedRun(id, p.mode.title, s.prompt) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.prompt, aspect = s.aspect, megapixels = s.megapixels,

                            steps = cz.promptlab.h3video.comfy.EditFaze.STEPS,
                        ),
                        s.uploadImages,
                        editScene = s,
                    )
                }
            }

            Mode.H3IMAGE -> {
                val s = h3Scena(p)

                val spoustece = if (!s.storyboard) emptyList()
                else cz.promptlab.h3video.data.H3ImageLoras.aktivni(s.loras).mapNotNull { spoustec(it.name) }

                QueuedRun(id, p.mode.title, s.zadaniKarty) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.zadaniKarty, aspect = s.aspect,

                            randomSeed = if (pevnySeed != null) false else s.nahodnySeed, seed = pevnySeed ?: s.seed,
                            steps = cz.promptlab.h3video.comfy.H3ImageBuilder.STEPS,
                        ),
                        s.uploadImages,
                        h3ImageScene = s,
                        sbSpoustece = spoustece,
                    )
                }
            }

            Mode.UPSCALE -> {
                val s = _upscale.value
                QueuedRun(id, p.mode.title, "") {

                    GenerationEngine.start(
                        p.copy(prompt = "", steps = 0), s.uploadImages, upscaleScene = s
                    )
                }
            }

            Mode.IMAGE, Mode.SBLIST -> if (jeH3Obrazek(p)) {

                updateH3Image { h3Scena(p) }
                makeRunner(p.copy(mode = Mode.H3IMAGE), zmrazene, pevnySeed)
            } else if (p.mode == Mode.SBLIST) {
                val q = p.obrazovyBeh()
                val spoustece = ImageLoras.selected(q)
                    .filter { it.name.isNotBlank() && it.strength.isFinite() && it.strength > 0f }
                    .mapNotNull { spoustec(it.name) }
                QueuedRun(id, p.mode.title, p.prompt) {
                    GenerationEngine.start(
                        q.copy(steps = ZImageBuilder.vzorkovani(q).first),
                        emptyList(),
                        t2i = true,
                        sbSpoustece = spoustece,
                    )
                }
            } else QueuedRun(id, p.mode.title, p.prompt) {
                GenerationEngine.start(
                    p.copy(steps = ZImageBuilder.vzorkovani(p).first),
                    emptyList(),
                    t2i = true,
                )
            }

            Mode.THREESTEP -> {
                val refy = _threeStepRefs.value.map { it.soubor }
                QueuedRun(id, p.mode.title, p.prompt) {
                    GenerationEngine.start(p, refy)
                }
            }

            Mode.MUSIC -> {
                val s = _music.value

                QueuedRun(id, p.mode.title, s.styl) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.styl,

                            seconds = s.delka,
                            steps = s.kroky,
                        ),
                        emptyList(),
                        musicScene = s,
                    )
                }
            }

            Mode.RESTORE -> {
                val s = _restore.value
                QueuedRun(id, p.mode.title, "") {
                    GenerationEngine.start(
                        p.copy(
                            prompt = t("Oprava staré fotky"),
                            steps = cz.promptlab.h3video.comfy.RestoreBuilder.STEPS,
                        ),
                        s.uploadImages,
                        restoreScene = s,
                    )
                }
            }

            Mode.ANGLE -> {
                val s = _angle.value
                QueuedRun(id, p.mode.title, s.popis) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.popis,
                            steps = cz.promptlab.h3video.comfy.AngleBuilder.STEPS,
                        ),
                        s.uploadImages,
                        angleScene = s,
                    )
                }
            }

            Mode.FACESWAP -> {

                val s = _swap.value.ucinna(_inpaintLoras.value)
                QueuedRun(id, p.mode.title, "") {
                    GenerationEngine.start(
                        p.copy(
                            prompt = t("Výměna tváře"),
                            steps = cz.promptlab.h3video.comfy.FaceSwapBuilder.kroky(s.motor),
                        ),
                        s.uploadImages,
                        swapScene = s,
                    )
                }
            }

            Mode.DANCE -> {
                val s = zmrazene?.dance ?: _dance.value
                QueuedRun(id, p.mode.title, s.styl.title) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.popis,
                            steps = cz.promptlab.h3video.comfy.DanceBuilder.STEPS,
                        ),
                        s.uploadImages,
                        danceScene = s,
                    )
                }
            }

            Mode.ANIMATE -> {
                val s = zmrazene?.animate ?: _animate.value
                val zadani = listOf(s.zadani, s.pohyb.trim()).filter { it.isNotEmpty() }
                    .joinToString(" ")
                QueuedRun(id, p.mode.title, zadani) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = zadani,
                            steps = cz.promptlab.h3video.comfy.AnimateBuilder.STEPS,
                        ),
                        s.uploadImages,
                        animateScene = s,
                    )
                }
            }

            Mode.SBFILM -> {
                val s = _sbFilm.value
                QueuedRun(id, p.mode.title, s.nazev.ifBlank { s.zadaniUseku.firstOrNull().orEmpty() }) {
                    GenerationEngine.start(
                        p.copy(prompt = s.zadaniUseku.joinToString("\n---\n")),
                        s.uploadImages,
                        sbFilmScene = s,
                    )
                }
            }

            Mode.LONGMM -> {
                val s = _longMm.value
                QueuedRun(id, p.mode.title, s.prompt) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = s.prompt,
                            steps = s.kroky,
                        ),
                        s.uploadImages,
                        longMmScene = s,
                    )
                }
            }

            Mode.INPAINT -> {

                val s = _inpaint.value.ucinna(_inpaintLoras.value)
                val zadani = if (s.rezim.chceZadani) s.prompt
                else cz.promptlab.h3video.comfy.InpaintBuilder.SPOUSTEC_ODSTRANENI
                QueuedRun(id, p.mode.title, zadani) {
                    GenerationEngine.start(
                        p.copy(
                            prompt = zadani,

                            steps = if (s.rezim.chceMasku && s.rezim.chceZadani)
                                cz.promptlab.h3video.comfy.InpaintBuilder.stepsFor(s.model)
                            else cz.promptlab.h3video.comfy.InpaintBuilder.QWEN21_STEPS,
                        ),
                        s.uploadImages,
                        inpaintScene = s,
                    )
                }
            }
        }
    }

    private val talkStore = TalkStore(app)

    private val _scene = MutableStateFlow(TalkScene())
    val scene: StateFlow<TalkScene> = _scene.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { talkStore.load() }

            if (restored.speakers.any { it.maPodobu } || restored.lines.any { it.text.isNotBlank() }) {
                _scene.value = restored
            }
        }
    }

    private val scenarStore = cz.promptlab.h3video.data.ScenarStore(app)
    private val _scenar = MutableStateFlow(cz.promptlab.h3video.data.ObrazkovyScenar())
    val scenar: StateFlow<cz.promptlab.h3video.data.ObrazkovyScenar> = _scenar.asStateFlow()

    init {
        viewModelScope.launch {
            val obnoveny = withContext(Dispatchers.IO) { scenarStore.load().also { scenarStore.uklid(it) } }
            _scenar.value = obnoveny
        }
    }

    private fun updateScenar(block: (cz.promptlab.h3video.data.ObrazkovyScenar) -> cz.promptlab.h3video.data.ObrazkovyScenar) {
        val next = block(_scenar.value)
        _scenar.value = next
        scenarStore.save(next)
    }

    private fun updateScena(key: Int, block: (cz.promptlab.h3video.data.ScenarScena) -> cz.promptlab.h3video.data.ScenarScena) =
        updateScenar { s -> s.copy(sceny = s.sceny.map { if (it.key == key) block(it) else it }) }

    fun vycistiScenar() {
        updateScenar { cz.promptlab.h3video.data.ObrazkovyScenar() }
        viewModelScope.launch(Dispatchers.IO) { runCatching { scenarStore.uklid(_scenar.value) } }
    }

    fun pridejScenu() = updateScenar { s ->
        if (s.sceny.size >= cz.promptlab.h3video.data.ScenarFilm.MAX_SCEN) s
        else s.copy(sceny = s.sceny + cz.promptlab.h3video.data.ScenarScena(key = s.dalsiKlic(),

            postavy = s.sceny.lastOrNull()?.postavy.orEmpty(), misto = s.sceny.lastOrNull()?.misto))
    }

    fun smazScenu(key: Int) = updateScenar { s ->
        s.copy(sceny = s.sceny.filter { it.key != key }.ifEmpty { listOf(cz.promptlab.h3video.data.ScenarScena(key = s.dalsiKlic())) })
    }

    fun posunScenu(key: Int, smer: Int) = updateScenar { s ->
        val i = s.sceny.indexOfFirst { it.key == key }
        val j = i + smer
        if (i < 0 || j !in s.sceny.indices) s
        else s.copy(sceny = s.sceny.toMutableList().also { l -> val x = l[i]; l[i] = l[j]; l[j] = x })
    }

    fun setScenaPopis(key: Int, text: String) = updateScena(key) { it.copy(popis = text) }
    fun setScenaSekundy(key: Int, s: Double) = updateScena(key) { it.copy(sekundy = s) }
    fun setScenaSObrazkem(key: Int, ano: Boolean) = updateScena(key) { it.copy(sObrazkem = ano) }
    fun setScenaPrechod(key: Int, p: cz.promptlab.h3video.data.ScenarPrechod) = updateScena(key) { it.copy(prechod = p) }
    fun setScenaMisto(key: Int, misto: Int?) = updateScena(key) { it.copy(misto = misto) }
    fun prepniScenaPostavu(key: Int, postava: Int) = updateScena(key) { c ->
        c.copy(postavy = if (postava in c.postavy) c.postavy - postava else c.postavy + postava)
    }

    fun pridejRepliku(scena: Int) = updateScenar { s ->
        val k = s.dalsiKlic()
        s.copy(sceny = s.sceny.map { c ->
            if (c.key != scena) c else {

                val lide = c.postavy.ifEmpty { s.postavy.filter { it.maPodobu }.map { it.key } }
                val posledni = c.repliky.lastOrNull()?.speakerKey
                val kdo = lide.firstOrNull { it != posledni } ?: lide.firstOrNull() ?: 0
                c.copy(repliky = c.repliky + cz.promptlab.h3video.data.ScenarReplika(k, kdo))
            }
        })
    }

    fun setReplika(scena: Int, replika: Int, text: String? = null, postava: Int? = null) = updateScena(scena) { c ->
        c.copy(repliky = c.repliky.map { r ->
            if (r.key != replika) r else r.copy(text = text ?: r.text, speakerKey = postava ?: r.speakerKey)
        })
    }

    fun smazRepliku(scena: Int, replika: Int) = updateScena(scena) { c -> c.copy(repliky = c.repliky.filter { it.key != replika }) }

    fun pickScenaObrazek(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = scenarStore.novyObrazek("scena", key)
            val nahled = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, cil) } ?: return@launch
            updateScena(key) { it.copy(obrazek = cil, obrazekThumb = nahled, sObrazkem = true) }
        }
    }

    fun pridejScenarPostavu() = updateScenar { s ->
        s.copy(postavy = s.postavy + cz.promptlab.h3video.data.ScenarPostava(key = s.dalsiKlic()))
    }

    fun smazScenarPostavu(key: Int) = updateScenar { s ->
        s.copy(
            postavy = s.postavy.filter { it.key != key },
            sceny = s.sceny.map { c -> c.copy(postavy = c.postavy - key, repliky = c.repliky.filter { it.speakerKey != key }) },
        )
    }

    fun setScenarPostava(key: Int, jmeno: String? = null, popis: String? = null) = updateScenar { s ->
        s.copy(postavy = s.postavy.map { if (it.key == key) it.copy(jmeno = jmeno ?: it.jmeno, popis = popis ?: it.popis) else it })
    }

    fun setScenarPostavaNaFotce(key: Int, zena: Boolean? = null, poloha: cz.promptlab.h3video.data.ScenarPoloha? = null) = updateScenar { s ->
        s.copy(postavy = s.postavy.map {
            if (it.key != key) it else it.copy(naFotce = true, zena = zena ?: it.zena, poloha = poloha ?: it.poloha)
        })
    }

    fun setScenaNaMluvciho(key: Int, ano: Boolean) = updateScena(key) { it.copy(naMluvciho = ano) }

    private val _scenarDialogChyba = MutableStateFlow<String?>(null)
    val scenarDialogChyba: StateFlow<String?> = _scenarDialogChyba.asStateFlow()
    fun zavriScenarDialogChybu() { _scenarDialogChyba.value = null }

    fun vlozScenarDialog(text: String): Boolean {
        val (novy, chyba) = cz.promptlab.h3video.data.ScenarDialog.vloz(_scenar.value, text)
        _scenarDialogChyba.value = chyba
        if (novy == null) return false
        updateScenar { novy }
        return true
    }

    fun setScenarPostavaRefMod(key: Int, r: cz.promptlab.h3video.data.RefModPostava?) = updateScenar { s ->
        s.copy(postavy = s.postavy.map {
            if (it.key != key) it

            else it.copy(refmod = r, jmeno = it.jmeno.ifBlank { r?.stitek.orEmpty() })
        })
    }

    fun pickScenarPostavaFoto(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = scenarStore.novyObrazek("postava", key)
            val nahled = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, cil) } ?: return@launch
            updateScenar { s -> s.copy(postavy = s.postavy.map { if (it.key == key) it.copy(image = cil, thumb = nahled, refmod = null) else it }) }
        }
    }

    fun pridejScenarMisto() = updateScenar { s ->
        s.copy(mista = s.mista + cz.promptlab.h3video.data.ScenarMisto(key = s.dalsiKlic()))
    }

    fun smazScenarMisto(key: Int) = updateScenar { s ->
        s.copy(mista = s.mista.filter { it.key != key }, sceny = s.sceny.map { c -> if (c.misto == key) c.copy(misto = null) else c })
    }

    fun setScenarMisto(key: Int, nazev: String? = null, popis: String? = null) = updateScenar { s ->
        s.copy(mista = s.mista.map { if (it.key == key) it.copy(nazev = nazev ?: it.nazev, popis = popis ?: it.popis) else it })
    }

    fun pickScenarMistoFoto(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = scenarStore.novyObrazek("misto", key)
            val nahled = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, cil) } ?: return@launch
            updateScenar { s -> s.copy(mista = s.mista.map { if (it.key == key) it.copy(image = cil, thumb = nahled) else it }) }
        }
    }

    fun smazScenarMistoFoto(key: Int) = updateScenar { s ->
        s.copy(mista = s.mista.map { if (it.key == key) it.copy(image = null, thumb = null) else it })
    }

    fun setScenarPostavaHlas(key: Int, hlas: VoiceSource?) = updateScenar { s ->
        s.copy(postavy = s.postavy.map { if (it.key == key) it.copy(hlas = hlas) else it })
    }

    fun setScenarPostavaVzorek(key: Int, file: File, label: String) {
        viewModelScope.launch {
            val ulozeny = withContext(Dispatchers.IO) {
                scenarStore.ulozVzorek(key, file).also { runCatching { file.delete() } }
            } ?: return@launch
            setScenarPostavaHlas(key, VoiceSource.Sample(ulozeny, label))
        }
    }

    fun pickScenarPostavaVzorek(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val f = importMedia(uri, "scenar_sample_$key") ?: return@launch
            val jmeno = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (i >= 0 && c.moveToFirst()) c.getString(i) else null
                    }
                }.getOrNull()
            }
            setScenarPostavaVzorek(key, f, jmeno ?: f.name)
        }
    }

    private fun updateScenarReplika(key: Int, block: (cz.promptlab.h3video.data.ScenarReplika) -> cz.promptlab.h3video.data.ScenarReplika) =
        updateScenar { s -> s.copy(sceny = s.sceny.map { c -> c.copy(repliky = c.repliky.map { if (it.key == key) block(it) else it }) }) }

    fun setScenarReplikaPodani(key: Int, podani: String) = updateScenarReplika(key) { it.copy(podani = podani) }

    fun pickScenarReplikaZvuk(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val hotovo = withContext(Dispatchers.IO) {
                runCatching {
                    val cil = scenarStore.novaNahravka(key)
                    getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .use { vstup -> cil.outputStream().use { vstup.copyTo(it) } }
                    cil to audioSeconds(cil)
                }.getOrNull()
            } ?: return@launch
            val (soubor, delka) = hotovo
            updateScenarReplika(key) { l ->
                l.copy(audio = soubor, spokenText = l.text.trim(), spokenVoice = cz.promptlab.h3video.data.VLASTNI_ZVUK,
                    spokenPodani = l.podani, status = VoiceStatus.READY, audioSeconds = delka, error = "")
            }
        }
    }

    fun namluvScenarRepliku(key: Int) {
        viewModelScope.launch { drzNazivu("namlouvani") { namluvScenarReplikuTed(key) } }
    }

    fun namluvScenarVse() {
        val klice = cz.promptlab.h3video.data.ScenarFilm.kNamluveni(_scenar.value)
            .filter { it.status != VoiceStatus.RUNNING }.map { it.key }
        if (klice.isEmpty()) return
        klice.forEach { k -> updateScenarReplika(k) { it.copy(status = VoiceStatus.RUNNING, progress = 0f, error = "") } }
        viewModelScope.launch {
            drzNazivu("namlouvani") {
                for ((i, k) in klice.withIndex()) {
                    if (!namluvScenarReplikuTed(k)) {
                        klice.drop(i + 1).forEach { z -> updateScenarReplika(z) { it.copy(status = if (it.audio != null) VoiceStatus.READY else VoiceStatus.NONE) } }
                        break
                    }
                }
            }
        }
    }

    private suspend fun namluvScenarReplikuTed(key: Int): Boolean {
        val s = _scenar.value
        val line = s.replika(key) ?: return true
        val text = line.text.trim()
        if (text.isEmpty()) {
            updateScenarReplika(key) { it.copy(status = if (it.audio != null) VoiceStatus.READY else VoiceStatus.NONE, progress = 0f) }
            return true
        }
        val voice = s.postava(line.speakerKey)?.hlas
        if (voice == null) {
            updateScenarReplika(key) { it.copy(status = VoiceStatus.FAILED, error = t("Postava nemá vybraný hlas.")) }
            return true
        }
        val klicHlasu = voice.klic
        val podani = line.podani
        val pokus = if (line.voiceCurrent && line.spokenVoice == klicHlasu) line.pokus + 1 else 0
        updateScenarReplika(key) { it.copy(status = VoiceStatus.RUNNING, progress = 0f, error = "") }
        if (!ensureHiggs()) {
            updateScenarReplika(key) { it.copy(status = VoiceStatus.FAILED, error = _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") }) }
            return false
        }
        val vysledek = withContext(Dispatchers.IO) {
            runCatching {
                namluvHiggs(text, voice, pokus, scenarStore.novaNahravka(key), podani) { pr -> updateScenarReplika(key) { l -> l.copy(progress = pr) } }
            }
        }
        vysledek.fold(
            onSuccess = { file ->
                val sekundy = withContext(Dispatchers.IO) { audioSeconds(file) }
                updateScenarReplika(key) {
                    it.copy(audio = file, status = VoiceStatus.READY, progress = 1f, error = "", spokenText = text,
                        audioSeconds = sekundy, spokenVoice = klicHlasu, pokus = pokus, spokenPodani = podani)
                }
            },
            onFailure = { e ->
                updateScenarReplika(key) {
                    it.copy(status = VoiceStatus.FAILED,
                        error = (e as? cz.promptlab.h3video.comfy.ComfyException)?.userMessage ?: (e.message ?: t("Namluvení se nepovedlo.")))
                }
            },
        )
        return true
    }

    private val _voices = MutableStateFlow<List<Voice>>(emptyList())
    val voices: StateFlow<List<Voice>> = _voices.asStateFlow()

    private val _hlasyOblibene = MutableStateFlow(settings.hlasyOblibene)
    val hlasyOblibene: StateFlow<Set<String>> = _hlasyOblibene.asStateFlow()
    private val _hlasyNaposledy = MutableStateFlow(settings.hlasyNaposledy)
    val hlasyNaposledy: StateFlow<List<String>> = _hlasyNaposledy.asStateFlow()

    fun prepniOblibenyHlas(id: String) {
        val s = _hlasyOblibene.value
        _hlasyOblibene.value = if (id in s) s - id else s + id
        settings.hlasyOblibene = _hlasyOblibene.value
    }

    fun zapisPouzityHlas(id: String) {
        _hlasyNaposledy.value = cz.promptlab.h3video.data.HlasyKategorie.pridejNaposledy(_hlasyNaposledy.value, id)
        settings.hlasyNaposledy = _hlasyNaposledy.value
    }

    suspend fun ukazkaHlasu(id: String): java.io.File? = withContext(Dispatchers.IO) {
        runCatching {
            val slozka = java.io.File(getApplication<Application>().cacheDir, "hlasy_ukazky")
            val ver = _voices.value.firstOrNull { it.id == id }?.ver.orEmpty()
            HlasySeznam.ulozenaUkazka(slozka, id, ver)?.let { return@runCatching it }
            higgsLauncher().sample(id, ver, slozka)?.let { return@runCatching it }
            val f = java.io.File(slozka, HlasySeznam.jmenoUkazky(id, ""))
            if (!f.isFile || f.length() == 0L) higgsClient().downloadVoiceSample(id, f)
            f
        }.getOrNull()
    }

    private val _higgs = MutableStateFlow<String?>(null)
    val higgs: StateFlow<String?> = _higgs.asStateFlow()

    private val _higgsNote = MutableStateFlow("")
    val higgsNote: StateFlow<String> = _higgsNote.asStateFlow()

    private fun higgsClient() = HiggsClient(settings.higgsUrl, settings.higgsToken)
    private fun higgsLauncher() = HiggsLauncher(settings.higgsUrl, claudePokyny = settings.claudePokyny, jenMistni = !settings.claudeZapnuty)

    private val _higgsServer = MutableStateFlow(settings.higgsUrlRaw)
    val higgsServer: StateFlow<String> = _higgsServer.asStateFlow()

    private val _higgsCode = MutableStateFlow(settings.higgsToken)
    val higgsCode: StateFlow<String> = _higgsCode.asStateFlow()

    fun setHiggsServer(v: String) { _higgsServer.value = v }
    fun setHiggsCode(v: String) { _higgsCode.value = v }

    fun saveHiggs() {
        settings.higgsUrl = _higgsServer.value
        settings.higgsToken = _higgsCode.value
        _higgsServer.value = settings.higgsUrlRaw
        _higgsCode.value = settings.higgsToken
        _voices.value = emptyList()
        voicesRev = ""
    }

    private fun updateScene(block: (TalkScene) -> TalkScene) {
        val next = block(_scene.value).let { s ->

            s
        }
        _scene.value = next
        talkStore.save(next)
    }

    private fun updateSpeaker(key: Int, block: (Speaker) -> Speaker) =
        updateScene { s -> s.copy(speakers = s.speakers.map { if (it.key == key) block(it) else it }) }

    private fun updateLine(key: Int, block: (Line) -> Line) =
        updateScene { s -> s.copy(lines = s.lines.map { if (it.key == key) block(it) else it }) }

    fun addSpeaker() = updateScene { s ->
        if (!s.canAddSpeaker) s
        else s.copy(speakers = s.speakers + Speaker(key = (s.speakers.maxOfOrNull { it.key } ?: 0) + 1))
    }

    fun removeSpeaker(key: Int) {
        talkStore.forgetSpeaker(key)
        updateScene { s ->
            val left = s.speakers.filterNot { it.key == key }
            if (left.isEmpty()) return@updateScene s

            s.copy(
                speakers = left,
                lines = s.lines.map {
                    if (it.speakerKey == key) it.copy(speakerKey = left.first().key) else it
                },
            )
        }
    }

    fun setSpeakerLook(key: Int, look: String) = updateSpeaker(key) { it.copy(look = look) }

    fun setSpeakerVoice(key: Int, voice: VoiceSource?) = updateSpeaker(key) { it.copy(voice = voice) }

    fun clearSpeakerVoice(key: Int) {
        setSpeakerVoice(key, null)
        viewModelScope.launch(Dispatchers.IO) { talkStore.smazVzorky(key) }
    }

    private val fotkaPostavyTah = mutableMapOf<Int, Int>()

    fun clearSpeakerImage(key: Int) {
        fotkaPostavyTah[key] = (fotkaPostavyTah[key] ?: 0) + 1
        updateSpeaker(key) { it.copy(image = null, thumb = null) }
        viewModelScope.launch(Dispatchers.IO) { runCatching { talkStore.imageFile(key).delete() } }
    }

    fun addLine() = updateScene { s ->
        if (!s.canAddLineFilmu) s
        else {
            val last = s.lines.lastOrNull()?.speakerKey
            val next = s.speakers.firstOrNull { it.key != last }?.key ?: s.speakers.first().key
            s.copy(lines = s.lines + Line(key = (s.lines.maxOfOrNull { it.key } ?: 0) + 1, speakerKey = next))
        }
    }

    fun removeLine(key: Int) {
        talkStore.forgetLine(key)
        updateScene { s ->
            val left = s.lines.filterNot { it.key == key }
            s.copy(lines = left.ifEmpty { listOf(Line(key = 1, speakerKey = s.speakers.first().key)) })
        }
    }

    fun setLineText(key: Int, text: String) = updateLine(key) { it.copy(text = text) }

    fun setLineSpeaker(key: Int, speakerKey: Int) = updateLine(key) { it.copy(speakerKey = speakerKey) }

    fun setSceneNote(note: String) = updateScene { it.copy(sceneNote = note) }

    fun setTalkKamera(k: cz.promptlab.h3video.data.TalkKamera) = updateScene { it.copy(kamera = k) }

    private var prostrediTah = 0

    fun pickTalkProstredi(uri: Uri?) {
        if (uri == null) return
        val tah = ++prostrediTah
        viewModelScope.launch {
            val target = talkStore.prostrediFile()
            val thumb = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, target) } ?: return@launch
            if (prostrediTah != tah) return@launch
            updateScene { it.copy(prostredi = target, prostrediThumb = thumb) }
        }
    }

    fun clearTalkProstredi() {
        prostrediTah++
        updateScene { it.copy(prostredi = null, prostrediThumb = null) }
    }

    private val prelozeneCileMasky = mutableSetOf<String>()

    private fun cilMaskyKPrekladu(p: GenParams): Pair<String, (String) -> Unit>? {
        val vz = cz.promptlab.h3video.data.VylepseniZadani
        val (cil, zapis) = when {
            p.mode == Mode.UPRAVA_VIDEA && _uprava.value.rezim == cz.promptlab.h3video.data.UpravaRezim.PREMALOVAT ->
                _uprava.value.maskTarget to { v: String -> setUpravaMaskTarget(v) }

            p.mode == Mode.UPRAVA_VIDEA && _uprava.value.rezim == cz.promptlab.h3video.data.UpravaRezim.POSTAVA &&
                _uprava.value.kohoVymenit.isNotBlank() ->
                _uprava.value.kohoVymenit to { v: String -> setUpravaKoho(v) }
            p.mode == Mode.ALLINONE && _aio.value.mode == cz.promptlab.h3video.data.AioMode.MASK ->
                _aio.value.maskTarget to { v: String -> setAioMaskTarget(v) }
            else -> return null
        }
        return if (vz.cilMaskyKPrekladu(cil, prelozeneCileMasky)) cil.trim() to zapis else null
    }

    private fun prelozPopisyDialogu() =
        prelozPopisy(cz.promptlab.h3video.data.TalkFilm.kPrekladu(_scene.value)) { pr -> updateScene { it.copy(preklady = it.preklady + pr) } }

    private fun prelozPopisy(
        texty: List<String>,

        priChybe: (() -> Unit)? = null,
        ulozit: (Map<String, String>) -> Unit,
    ) {
        if (_rewriteState.value is RewriteState.Busy) return
        if (texty.isEmpty()) { start(); return }

        val rezimPriKlepnuti = _params.value.mode
        fun spustPoPrekladu() {
            if (_params.value.mode == rezimPriKlepnuti) start()
            else _rewriteState.value = RewriteState.Fail(
                t("Překlad je hotový, ale mezitím ses přepnul na jinou kartu. Vrať se a spusť to znovu."),
                PraceNaPromptu.PREKLAD,
            )
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.PREKLAD)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                    val nabidka = client.objectInfo(ImagePromptBuilder.LOADER_CLASS)
                        ?.optJSONObject("input")?.optJSONObject("required")?.nabidkaArr("model")
                        ?: throw ComfyException("chybi uzel", t("Na serveru chybí balík ComfyUI-llama-cpp_vlm — bez něj překladač nepojede."))
                    val model = ImagePromptBuilder.vyberModel((0 until nabidka.length()).map { nabidka.getString(it) })
                        ?: throw ComfyException("zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo překládat."))
                    texty.associateWith { text ->
                        val wf = ImagePromptBuilder.buildPreklad(text = text, model = model, seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL))

                        ImagePromptBuilder.ocisti(spustPrepisAPockej(client, wf, ImagePromptBuilder.N_PREVIEW)).ifBlank { text }
                    }
                }
            }
            vysledek.onSuccess { preklady ->
                ulozit(preklady)
                _rewriteState.value = RewriteState.Idle
                spustPoPrekladu()
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Překlad se nepovedl."),
                    PraceNaPromptu.PREKLAD,
                )
                priChybe?.let { it(); if (_params.value.mode == rezimPriKlepnuti) start() }
            }
        }
    }

    fun setTalkPrompt(prompt: String) {
        val next = _scene.value.copy(prompt = prompt, promptEdited = true)
        _scene.value = next
        talkStore.save(next)
    }

    fun recomposeTalkPrompt() {
        val base = _scene.value.copy(promptEdited = false)
        val next = base.copy(prompt = composePrompt(base))
        _scene.value = next
        talkStore.save(next)
    }

    fun pickSpeakerImage(key: Int, uri: Uri?) {
        if (uri == null) return
        val tah = (fotkaPostavyTah[key] ?: 0) + 1
        fotkaPostavyTah[key] = tah
        viewModelScope.launch {
            val target = talkStore.imageFile(key)
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch

            if (fotkaPostavyTah[key] != tah) return@launch

            updateSpeaker(key) { it.copy(image = target, thumb = thumb, refmod = null) }
        }
    }

    fun setSpeakerSample(key: Int, file: File, label: String) {
        viewModelScope.launch {
            val ulozeny = withContext(Dispatchers.IO) {
                talkStore.ulozVzorek(key, file).also { runCatching { file.delete() } }
            } ?: return@launch
            setSpeakerVoice(key, VoiceSource.Sample(ulozeny, label))
        }
    }

    fun pickSpeakerSample(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val f = importMedia(uri, "sample_$key") ?: return@launch

            val jmeno = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (i >= 0 && c.moveToFirst()) c.getString(i) else null
                    }
                }.getOrNull()
            }
            setSpeakerSample(key, f, jmeno ?: f.name)
        }
    }

    fun loadVoices(startIfNeeded: Boolean = true) {
        viewModelScope.launch { drzNazivu("hlasy") {

            nactiUlozeneHlasy()
            val zeSpoustece = withContext(Dispatchers.IO) { higgsLauncher().voices() }
            if (zeSpoustece != null) {
                if (zeSpoustece.hlasy.isNotEmpty()) prevezmiHlasy(zeSpoustece.hlasy, zeSpoustece.rev)
                return@launch
            }

            val start = startIfNeeded && _voices.value.isEmpty()

            if (start && !higgsClient().isAlive()) withContext(Dispatchers.IO) {
                runCatching { uklidPredPrepisem(ComfyClient(settings.serverUrl)) }
            }

            val ok = if (start) ensureHiggs(needModel = false, cekat = false) else higgsClient().isAlive()
            if (!ok) return@launch
            val list = withContext(Dispatchers.IO) {
                runCatching { higgsClient().voices() }.getOrDefault(emptyList())
            }
            if (list.isNotEmpty()) prevezmiHlasy(list, "")
        }
}
    }

    private val _hlasyObnova = MutableStateFlow<String?>(null)
    val hlasyObnova: StateFlow<String?> = _hlasyObnova.asStateFlow()
    private val _hlasyObnovuji = MutableStateFlow(false)
    val hlasyObnovuji: StateFlow<Boolean> = _hlasyObnovuji.asStateFlow()

    fun obnovHlasy() {
        if (_hlasyObnovuji.value) return
        viewModelScope.launch { drzNazivu("hlasy") {
            _hlasyObnovuji.value = true
            _hlasyObnova.value = null
            try {
                val ze = withContext(Dispatchers.IO) { higgsLauncher().voices() }
                if (ze != null && ze.hlasy.isNotEmpty()) { prevezmiHlasy(ze.hlasy, ""); return@drzNazivu }
                suspend fun zHiggse() = withContext(Dispatchers.IO) { runCatching { higgsClient().voices() } }
                var r = zHiggse()
                if (r.isFailure && !higgsClient().isAlive() && ze != null) {

                    if (ensureHiggs(needModel = false)) r = zHiggse()
                }
                r.onSuccess { list ->
                    if (list.isNotEmpty()) prevezmiHlasy(list, "")
                    else _hlasyObnova.value = t("Higgs vrátil prázdnou knihovnu hlasů.")
                }.onFailure { e ->
                    _hlasyObnova.value = when {
                        e is cz.promptlab.h3video.comfy.ComfyException && e.userMessage.contains("403") ->
                            t("Higgs na počítači odmítá připojení z mobilu (HTTP 403) — je spuštěný jen pro tento počítač.")
                        e is cz.promptlab.h3video.comfy.ComfyException -> e.userMessage
                        else -> t("Higgs na %s neodpovídá. Zapni Higgs Studio na počítači a zkus to znovu.").format(settings.higgsUrl)
                    }
                }
            } finally { _hlasyObnovuji.value = false }
        } }
    }

    @Volatile private var voicesRev: String = ""

    private fun souborSeznamuHlasu() =
        java.io.File(getApplication<Application>().filesDir, HlasySeznam.SOUBOR_SEZNAMU)

    private suspend fun nactiUlozeneHlasy() {
        if (_voices.value.isNotEmpty()) return
        val u = withContext(Dispatchers.IO) { HlasySeznam.nacti(souborSeznamuHlasu(), settings.higgsUrl) } ?: return
        if (_voices.value.isEmpty()) { _voices.value = u.hlasy; voicesRev = u.rev }
    }

    private suspend fun prevezmiHlasy(list: List<Voice>, rev: String) {
        if (rev.isNotEmpty() && rev == voicesRev && _voices.value.isNotEmpty()) return
        _voices.value = list
        voicesRev = rev
        val adresa = settings.higgsUrl
        withContext(Dispatchers.IO) { HlasySeznam.uloz(souborSeznamuHlasu(), HlasySeznam.Ulozeny(adresa, rev, list)) }
    }

    private suspend fun ensureHiggs(
        needModel: Boolean = true,

        cekat: Boolean = true,

        prubeh: ((String) -> Unit)? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val od = System.currentTimeMillis()
        val launcher = higgsLauncher()
        val client = higgsClient()
        val predtim = _higgs.value
        fun ready() = if (needModel) client.modelReady() else client.isAlive()
        fun hotovo(): Boolean {
            if (needModel) _higgs.value = "running"
            else if (_higgs.value == "starting") _higgs.value = predtim.takeUnless { it == "starting" }
            _higgsNote.value = ""
            return true
        }

        val zrcadlo = prubeh?.let { p ->
            launch {
                var prvni = true
                _higgsNote.collect { if (prvni) prvni = false else if (it.isNotBlank()) p(it) }
            }
        }
        try {

            if (_higgs.value != "starting" && !_cekaNaPocitac.value) _higgsNote.value = t("Spojuji se s počítačem…")

            var poProbuzeni = false
            if (!pocitacZije()) {
                if (!cekat) {
                    _higgsNote.value = t("Počítač neodpovídá (spí, je vypnutý, nemá spojení přes Tailscale, nebo na něm neběží ComfyUI ani Higgs).")
                    return@withContext false
                }
                _higgs.value = "starting"
                if (!sdileneCekaniNaPocitac(od).await()) {
                    _higgs.value = null
                    return@withContext false
                }
                poProbuzeni = true
            }
            if (ready()) return@withContext hotovo()

            higgsStart.withLock {
                if (ready()) return@withContext hotovo()

                startSelhal?.takeIf { it.first >= od }?.let { (_, hlaska) ->
                    _higgsNote.value = hlaska
                    _higgs.value = null
                    return@withContext false
                }
                _higgsNote.value = t("Zapínám Higgs Audio na počítači…")
                _higgs.value = "starting"
                var spoustec = launcher.state() != null
                if (!spoustec && poProbuzeni) {

                    _higgsNote.value = t("Počítač se ozval, čekám na spouštěč Higgse…")
                    val konec = System.currentTimeMillis() + cz.promptlab.h3video.higgs.HiggsDostupnost.LHUTA_SPOUSTECE_MS
                    while (!spoustec && System.currentTimeMillis() < konec) {
                        delay(2_000)
                        if (ready()) return@withContext hotovo()
                        spoustec = launcher.state() != null
                    }
                    if (spoustec) _higgsNote.value = t("Zapínám Higgs Audio na počítači…")
                }
                if (!spoustec) {

                    _higgsNote.value = when (client.kodStavu()) {
                        403 -> t("Higgs na %s odmítá připojení z mobilu (HTTP 403) — zpřístupni ho přes Tailscale serve, nebo spusť spouštěč Higgse (port 8191).")
                            .format(settings.higgsUrl)
                        401 -> t("Higgs chce přístupový kód — vyplň ho v Nastavení.")
                        null -> t("Higgs na %s neodpovídá a na počítači není spouštěč (port 8191). Zapni Higgs Studio a zpřístupni ho z mobilu.")
                            .format(settings.higgsUrl)
                        else -> t("Na počítači neodpovídá spouštěč Higgse (port 8191).")
                    }
                    startSelhal = System.currentTimeMillis() to _higgsNote.value
                    _higgs.value = null
                    return@withContext false
                }
                launcher.start()

                repeat(90) {
                    delay(2_000)
                    if (ready()) return@withContext hotovo()
                }
                _higgsNote.value = t("Higgs se nerozjel ani za tři minuty. Zkus to znovu.")
                startSelhal = System.currentTimeMillis() to _higgsNote.value
                _higgs.value = "stopped"
                false
            }
        } catch (e: kotlinx.coroutines.CancellationException) {

            if (_higgs.value == "starting") _higgs.value = predtim.takeUnless { it == "starting" }
            throw e
        } finally {
            zrcadlo?.cancel()
        }
    }

    private val higgsStart = kotlinx.coroutines.sync.Mutex()

    @Volatile private var startSelhal: Pair<Long, String>? = null

    private var cekaniNaPocitac: kotlinx.coroutines.Deferred<Boolean>? = null
    private val _cekaNaPocitac = MutableStateFlow(false)

    val cekaNaPocitac: StateFlow<Boolean> = _cekaNaPocitac.asStateFlow()
    @Volatile private var zrusitCekani = false

    fun prestatCekatNaPocitac() { zrusitCekani = true }

    private suspend fun pocitacZije(): Boolean {
        val hd = cz.promptlab.h3video.higgs.HiggsDostupnost
        val (host, port) = hd.hostPort(settings.higgsUrl) ?: return true
        val porty = linkedSetOf(port, cz.promptlab.h3video.higgs.HiggsClient.LAUNCHER_PORT, 8188, 8189, 8190)
        hd.hostPort(settings.serverUrl)?.takeIf { it.first == host }?.let { porty += it.second }
        val odpovida = cz.promptlab.h3video.higgs.HiggsDostupnost.Sonda.ODPOVIDA

        val vysledek = kotlinx.coroutines.CompletableDeferred<Boolean>()
        val zbyva = java.util.concurrent.atomic.AtomicInteger(porty.size)
        porty.forEach { p ->
            viewModelScope.launch(Dispatchers.IO) {
                if (hd.sonda(host, p) == odpovida) vysledek.complete(true)
                else if (zbyva.decrementAndGet() == 0) vysledek.complete(false)
            }
        }
        return vysledek.await()
    }

    @Synchronized
    private fun sdileneCekaniNaPocitac(od: Long): kotlinx.coroutines.Deferred<Boolean> =
        cekaniNaPocitac?.takeIf { it.isActive }
            ?: viewModelScope.async(Dispatchers.IO) { cekejNaPocitac(od) }.also { cekaniNaPocitac = it }

    private suspend fun cekejNaPocitac(od: Long): Boolean {
        val hd = cz.promptlab.h3video.higgs.HiggsDostupnost
        zrusitCekani = false
        _cekaNaPocitac.value = true

        var sonda: kotlinx.coroutines.Deferred<Boolean>? = null
        try {

            cz.promptlab.h3video.util.Tailscale.zajisti(getApplication(), settings.higgsUrl) { _higgsNote.value = it }
            while (true) {
                val ceka = System.currentTimeMillis() - od
                val konec: Boolean? = when {
                    zrusitCekani -> {
                        _higgsNote.value = t("Čekání na počítač zrušeno.")
                        false
                    }
                    ceka >= hd.CEKANI_MS -> {
                        _higgsNote.value = t("Počítač se neozval ani za %s min. Probuď ho, nebo zkontroluj Tailscale v telefonu, a zkus to znovu.")
                            .format(hd.CEKANI_MS / 60_000)
                        false
                    }
                    else -> {
                        _higgsNote.value = t("Počítač neodpovídá (spí, je vypnutý, nemá spojení přes Tailscale, nebo na něm neběží ComfyUI ani Higgs). Čekám, až se ozve (%s)…")
                            .format(hd.cas(ceka))
                        val s = sonda ?: viewModelScope.async(Dispatchers.IO) { pocitacZije() }.also { sonda = it }
                        when {
                            !s.isCompleted -> null
                            s.await() -> true
                            else -> { sonda = null; null }
                        }
                    }
                }
                if (konec != null) return konec
                delay(1_000)
            }
        } finally {
            sonda?.cancel()
            _cekaNaPocitac.value = false

            synchronized(this) { cekaniNaPocitac = null }
        }
    }

    fun stopHiggs(onDone: (String) -> Unit = {}) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { higgsLauncher().stop() }
            _higgs.value = if (ok) "stopped" else _higgs.value
            onDone(if (ok) t("Higgs vypnutý, grafika je volná") else t("Higgs jsem nespouštěl, není co vypínat"))
        }
    }

    fun pickLineAudio(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val hotovo = withContext(Dispatchers.IO) {
                runCatching {
                    val target = talkStore.audioTake(key)
                    getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .use { vstup -> target.outputStream().use { vstup.copyTo(it) } }
                    val delka = android.media.MediaMetadataRetriever().let { r ->
                        try {
                            r.setDataSource(target.absolutePath)
                            (r.extractMetadata(
                                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
                            )?.toLongOrNull() ?: 0L) / 1000f
                        } finally {
                            runCatching { r.release() }
                        }
                    }
                    target to delka
                }.getOrNull()
            } ?: return@launch

            val (soubor, delka) = hotovo
            updateScene { s ->
                s.copy(lines = s.lines.map { l ->
                    if (l.key != key) l
                    else l.copy(
                        audio = soubor,

                        spokenText = l.text.trim(),
                        spokenVoice = cz.promptlab.h3video.data.VLASTNI_ZVUK,
                        spokenPodani = l.podani,
                        status = VoiceStatus.READY,
                        audioSeconds = delka,
                        error = "",
                    )
                })
            }
        }
    }

    fun speakLine(key: Int) {
        viewModelScope.launch { drzNazivu("namlouvani") { namluvReplikuScene(key) } }
    }

    private suspend fun namluvReplikuScene(key: Int): Boolean {
        val scene = _scene.value
        val line = scene.lines.firstOrNull { it.key == key } ?: return true
        val text = line.text.trim()
        if (text.isEmpty()) {

            updateLine(key) { it.copy(status = if (it.audio != null) VoiceStatus.READY else VoiceStatus.NONE, progress = 0f) }
            return true
        }
        val voice = scene.speakerOf(line)?.voice
        if (voice == null) {
            updateLine(key) { it.copy(status = VoiceStatus.FAILED, error = t("Postava nemá vybraný hlas.")) }
            return true
        }

        val klicHlasu = voice.klic
        val podani = line.podani

        val pokus = if (line.voiceCurrent && line.spokenVoice == klicHlasu) line.pokus + 1 else 0
        updateLine(key) { it.copy(status = VoiceStatus.RUNNING, progress = 0f, error = "") }
        if (!ensureHiggs()) {
            updateLine(key) {
                it.copy(
                    status = VoiceStatus.FAILED,
                    error = _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") }
                )
            }
            return false
        }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                namluvHiggs(text, voice, pokus, talkStore.audioTake(key), podani) { pr -> updateLine(key) { l -> l.copy(progress = pr) } }
            }
        }
        result.fold(
            onSuccess = { file ->
                val seconds = withContext(Dispatchers.IO) { audioSeconds(file) }
                updateLine(key) {
                    it.copy(
                        audio = file, status = VoiceStatus.READY,
                        progress = 1f, error = "", spokenText = text,
                        audioSeconds = seconds, spokenVoice = klicHlasu, pokus = pokus, spokenPodani = podani,
                    )
                }
                fitLengthToLines()
            },
            onFailure = { e ->
                updateLine(key) {
                    it.copy(
                        status = VoiceStatus.FAILED,
                        error = (e as? cz.promptlab.h3video.comfy.ComfyException)?.userMessage
                            ?: (e.message ?: t("Namluvení se nepovedlo."))
                    )
                }
            }
        )
        return true
    }

    fun setLinePodani(key: Int, podani: String) = updateLine(key) { it.copy(podani = podani) }

    private fun namluvHiggs(
        text: String, voice: VoiceSource, pokus: Int, cil: File,

        podani: String = "",
        prubeh: (Float) -> Unit,
    ): File {

        return cz.promptlab.h3video.beh.PredkrokyHlasu.higgs(
            higgsClient(), text,
            hlasId = (voice as? VoiceSource.Library)?.voiceId,
            vzorek = (voice as? VoiceSource.Sample)?.file,
            klicHlasu = voice.klic, pokus = pokus, cil = cil, podani = podani, jazyk = "cs", prubeh = prubeh,
        )
    }

    private fun updateAioReplika(key: Int, block: (Line) -> Line) =
        updateAio { s -> s.copy(repliky = s.repliky.map { if (it.key == key) block(it) else it }) }

    fun setAioDialogHiggs(on: Boolean) {
        updateAio { s ->

            val prvni = s.refsWithImage.firstOrNull()?.key ?: 1
            s.copy(dialogHiggs = on, repliky = s.repliky.map { l ->
                if (s.refsWithImage.any { it.key == l.speakerKey }) l else l.copy(speakerKey = prvni)
            })
        }
        if (on && voices.value.isEmpty()) loadVoices(startIfNeeded = false)
        prizpusobDelkuAio()
    }

    fun setAioHlasRef(refKey: Int, voice: VoiceSource?) = updateAio { s ->
        s.copy(hlasyRef = if (voice == null) s.hlasyRef - refKey else s.hlasyRef + (refKey to voice))
    }

    fun addAioReplika() = updateAio { s ->
        if (!s.canAddReplika) s
        else s.copy(repliky = s.repliky + Line(
            key = (s.repliky.maxOfOrNull { it.key } ?: 0) + 1,

            speakerKey = s.refsWithImage.map { it.key }.let { k ->
                val i = k.indexOf(s.repliky.lastOrNull()?.speakerKey)
                k.getOrNull((i + 1) % k.size.coerceAtLeast(1)) ?: k.firstOrNull() ?: 1
            },
        ))
    }

    fun removeAioReplika(key: Int) {
        runCatching { aioReplikaSoubor(key).delete() }
        updateAio { s -> s.copy(repliky = s.repliky.filterNot { it.key == key }.ifEmpty { listOf(Line(key = 1, speakerKey = s.refsWithImage.firstOrNull()?.key ?: 1)) }) }
        prizpusobDelkuAio()
    }

    fun setAioReplikaText(key: Int, text: String) = updateAioReplika(key) { it.copy(text = text) }

    fun setAioReplikaMluvci(key: Int, refKey: Int) = updateAioReplika(key) { it.copy(speakerKey = refKey) }

    private fun aioReplikaSoubor(key: Int) = File(File(getApplication<Application>().filesDir, "aio").apply { mkdirs() }, "replika_$key.wav")

    private fun prizpusobDelkuAio() {

        val needed = cz.promptlab.h3video.beh.DialogAio.potrebneSekundy(_aio.value) ?: return
        if (_aio.value.seconds != needed) updateAio { it.copy(seconds = needed) }
    }

    fun namluvAioRepliku(key: Int) {
        val s = _aio.value
        val line = s.repliky.firstOrNull { it.key == key } ?: return
        val text = line.text.trim()
        if (text.isEmpty()) return
        val voice = s.dialog.speakerOf(line)?.voice
        if (voice == null) {
            updateAioReplika(key) { it.copy(status = VoiceStatus.FAILED, error = t("Reference nemá vybraný hlas.")) }
            return
        }
        val klicHlasu = voice.klic

        val pokus = if (line.voiceCurrent && line.spokenVoice == klicHlasu) line.pokus + 1 else 0
        viewModelScope.launch { drzNazivu("namlouvani") {
            updateAioReplika(key) { it.copy(status = VoiceStatus.RUNNING, progress = 0f, error = "") }
            if (!ensureHiggs()) {
                updateAioReplika(key) {
                    it.copy(status = VoiceStatus.FAILED, error = _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") })
                }
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                runCatching { namluvHiggs(text, voice, pokus, aioReplikaSoubor(key)) { pr -> updateAioReplika(key) { l -> l.copy(progress = pr) } } }
            }
            result.fold(
                onSuccess = { file ->
                    val seconds = withContext(Dispatchers.IO) { audioSeconds(file) }
                    updateAioReplika(key) {
                        it.copy(audio = file, status = VoiceStatus.READY, progress = 1f, error = "", spokenText = text,
                            audioSeconds = seconds, spokenVoice = klicHlasu, pokus = pokus)
                    }
                    prizpusobDelkuAio()
                },
                onFailure = { e ->
                    updateAioReplika(key) {
                        it.copy(status = VoiceStatus.FAILED,
                            error = (e as? cz.promptlab.h3video.comfy.ComfyException)?.userMessage ?: (e.message ?: t("Namluvení se nepovedlo.")))
                    }
                },
            )
        } }
    }

    private fun kopirujZvukAio(uri: Uri, nazev: String): File? = runCatching {
        val ctx = getApplication<Application>()
        val pripona = ctx.contentResolver.getType(uri)?.substringAfter('/')?.let {
            when (it) { "mpeg" -> "mp3"; "x-wav", "wave", "vnd.wave" -> "wav"; "mp4", "x-m4a" -> "m4a"; else -> it }
        } ?: "wav"
        val cil = File(aioStore.dir(), "${nazev}_${cz.promptlab.h3video.util.jedinecnyCas()}.$pripona")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> cil.outputStream().use { i.copyTo(it) } }
        cil.takeIf { it.length() > 0 }
    }.getOrNull()

    private fun jmenoSouboru(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) c.getString(i) else null
        }
    }.getOrNull()

    fun setAioVzorekRef(refKey: Int, file: File, label: String) {
        viewModelScope.launch {
            val ulozeny = withContext(Dispatchers.IO) {
                runCatching {
                    val cil = File(aioStore.dir(), "vzorek_ref${refKey}_${cz.promptlab.h3video.util.jedinecnyCas()}.${file.extension.ifBlank { "wav" }}")
                    if (file.parentFile == aioStore.dir()) file.renameTo(cil).let { if (!it) file.copyTo(cil, overwrite = true) }
                    else { file.copyTo(cil, overwrite = true); file.delete() }

                    aioStore.dir().listFiles { f -> f.name.startsWith("vzorek_ref${refKey}_") && f != cil }?.forEach { it.delete() }
                    cil
                }.getOrNull()
            } ?: return@launch
            setAioHlasRef(refKey, VoiceSource.Sample(ulozeny, label))
        }
    }

    fun pickAioVzorekRef(refKey: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) { kopirujZvukAio(uri, "vzorek_tmp$refKey") } ?: return@launch
            setAioVzorekRef(refKey, f, withContext(Dispatchers.IO) { jmenoSouboru(uri) } ?: f.name)
        }
    }

    fun pickAioReplikaZvuk(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val soubor = withContext(Dispatchers.IO) { kopirujZvukAio(uri, "vlastni_replika_$key") } ?: return@launch
            val delka = withContext(Dispatchers.IO) { audioSeconds(soubor) }
            updateAioReplika(key) { l ->
                l.audio?.takeIf { it != soubor && it.name.startsWith("vlastni_replika_") }?.delete()
                l.copy(audio = soubor, spokenText = l.text.trim(), spokenVoice = cz.promptlab.h3video.data.VLASTNI_ZVUK,
                    status = VoiceStatus.READY, audioSeconds = delka, error = "")
            }
            prizpusobDelkuAio()
        }
    }

    fun namluvAioVse() {
        val s = _aio.value
        val d = s.dialog
        s.repliky.filter { it.text.isNotBlank() && !d.hlasPlati(it) && d.speakerOf(it)?.voice != null }
            .forEach { namluvAioRepliku(it.key) }
    }

    private fun vylepseniServer(client: ComfyClient) =
        cz.promptlab.h3video.beh.VylepseniTlacitkem.nadKlientem(client) { wf, uzel -> spustPrepisAPockej(client, wf, uzel) }

    private fun snimekPng(video: File, ms: Long?): ByteArray? = runCatching {
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(video.absolutePath)
            val delka = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val kdy = (ms ?: (delka - 60L)).coerceAtLeast(0L) * 1000L
            val bmp = mmr.getFrameAtTime(kdy, android.media.MediaMetadataRetriever.OPTION_CLOSEST)
                ?: mmr.getFrameAtTime(kdy, android.media.MediaMetadataRetriever.OPTION_PREVIOUS_SYNC)
                ?: return@runCatching null
            java.io.ByteArrayOutputStream().use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                bmp.recycle()
                out.toByteArray()
            }
        } finally { mmr.release() }
    }.getOrNull()

    private fun audioSeconds(file: File): Float = runCatching {
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { ms -> ms / 1000f } ?: 0f
        } finally { mmr.release() }
    }.getOrDefault(0f)

    private fun fitLengthToLines() {
        val needed = _scene.value.neededSeconds ?: return
        if (_params.value.seconds == needed) return

        update { it.copy(seconds = needed) }
    }

    fun speakAll() {
        val scene = _scene.value
        val klice = scene.lines

            .filter { it.text.isNotBlank() && !scene.hlasPlati(it) && scene.speakerOf(it)?.voice != null && it.status != VoiceStatus.RUNNING }
            .map { it.key }
        if (klice.isEmpty()) return
        klice.forEach { k -> updateLine(k) { it.copy(status = VoiceStatus.RUNNING, progress = 0f, error = "") } }
        viewModelScope.launch {
            drzNazivu("namlouvani") {
                for ((i, k) in klice.withIndex()) {
                    if (!namluvReplikuScene(k)) {

                        klice.drop(i + 1).forEach { z -> updateLine(z) { it.copy(status = if (it.audio != null) VoiceStatus.READY else VoiceStatus.NONE) } }
                        break
                    }
                }
            }
        }
    }

    fun refreshHistory() {
        _history.value = historyStore.all()
        _historyBytes.value = historyStore.totalBytes()
    }

    fun renameResult(item: VideoItem, title: String) {
        historyStore.rename(item.id, title)
        refreshHistory()
    }

    fun toggleFavorite(item: VideoItem) {
        historyStore.toggleFavorite(item.id)
        refreshHistory()
    }

    private val _savingResults = MutableStateFlow<Set<String>>(emptySet())
    val savingResults: StateFlow<Set<String>> = _savingResults.asStateFlow()

    fun saveResult(item: VideoItem) {
        if (item.id in _savingResults.value || _history.value.any { it.id == item.id && it.inGallery }) return
        _savingResults.value += item.id
        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    MediaSaver.saveItem(getApplication(), item).also { if (it) historyStore.markInGallery(item.id) }
                }
                refreshHistory()
                android.widget.Toast.makeText(getApplication(),
                    if (!saved) t("Uložení se nepovedlo") else if (item.isAudio) t("Uloženo v telefonu: Hudba, složka H3 Video")
                    else t("Uloženo v telefonu"),
                    if (item.isAudio) android.widget.Toast.LENGTH_LONG else android.widget.Toast.LENGTH_SHORT).show()
            } finally { _savingResults.value -= item.id }
        }
    }

    private val _ukladamAsistenta = MutableStateFlow<Set<String>>(emptySet())

    val ukladamAsistenta: StateFlow<Set<String>> = _ukladamAsistenta.asStateFlow()

    fun vysledekAsistentaDoGalerie(
        soubory: List<cz.promptlab.h3video.asistent.AsSoubor>, nazev: String, zadani: String, vznikloMs: Long? = null,
    ) {
        val sp = getApplication<Application>().getSharedPreferences("asistent_galerie", android.content.Context.MODE_PRIVATE)
        val hotove = sp.getStringSet("cesty", emptySet())!!.toSet()
        val nove = soubory.filter { s ->
            s.typ == "output" && s.cesta !in hotove && s.cesta !in _ukladamAsistenta.value &&
                _history.value.none { it.cestaNaPc == s.cesta }
        }
        if (nove.isEmpty()) return
        _ukladamAsistenta.value += nove.map { it.cesta }
        viewModelScope.launch(Dispatchers.IO) {
            for (s in nove) {
                try {
                    val slozka = VideoItem.videosDir(getApplication()).apply { mkdirs() }
                    val id = "asistent_" + java.util.UUID.nameUUIDFromBytes(s.cesta.toByteArray()).toString()
                    val cil = java.io.File(slozka, id + "." + s.soubor.substringAfterLast('.', "bin").lowercase())
                    klientPc().download(klientPc().viewUrl(s.soubor, s.podslozka, s.typ), cil) { _, _ -> }
                    if (!cil.isFile || cil.length() == 0L) continue
                    historyStore.add(VideoItem(
                        id = id, fileName = cil.name, prompt = zadani, createdAt = vznikloMs ?: System.currentTimeMillis(),
                        seconds = s.delkaS?.toFloat() ?: 0f, resolution = "", seed = 0L, twoImages = false,
                        title = nazev.trim().take(120), pcZdroj = s.cesta,
                    ))
                    sp.edit().putStringSet("cesty", sp.getStringSet("cesty", emptySet())!!.toSet() + s.cesta).apply()
                    refreshHistory()
                } catch (e: Exception) {
                    android.util.Log.w("H3App", "vysledek Asistenta se do Galerie nestahl", e)

                    if (e is cz.promptlab.h3video.comfy.ComfyException && e.message == "download 404")
                        sp.edit().putStringSet("cesty", sp.getStringSet("cesty", emptySet())!!.toSet() + s.cesta).apply()
                } finally { _ukladamAsistenta.value -= s.cesta }
            }
        }
    }

    @Volatile private var asistentNaposled = 0L

    fun dotahniVysledkyAsistenta() {
        if (!settings.serverConfigured) return
        val ted = android.os.SystemClock.elapsedRealtime()
        if (asistentNaposled != 0L && ted - asistentNaposled < 5_000) return
        asistentNaposled = ted
        viewModelScope.launch {

            val hotove = (1..3).firstNotNullOfOrNull { pokus -> if (pokus > 1) delay(700); withContext(Dispatchers.IO) {
                runCatching {
                    val spoustec = cz.promptlab.h3video.higgs.HiggsLauncher(settings.higgsUrlRaw.ifBlank { settings.serverUrlRaw }).base
                    cz.promptlab.h3video.asistent.AsistentPripojeni.zjisti(settings.serverUrlRaw, spoustec, null,
                        cz.promptlab.h3video.asistent.AsistentPripojeni::sitovaSonda).zaklad
                        ?.let { cz.promptlab.h3video.asistent.AsSouhrn.doGalerie(cz.promptlab.h3video.asistent.AsistentKlient(it).seznam()) }
                }.onFailure { android.util.Log.w("H3App", "zakazky Asistenta nejdou nacist", it) }.getOrNull()
            } }
            if (hotove == null) { asistentNaposled = 0L; return@launch }
            hotove.forEach { z ->
                vysledekAsistentaDoGalerie(z.vysledek, z.shrnuti, z.text, (z.zalozeno * 1000).toLong().takeIf { it > 0 })
            }
        }
    }

    private val _historyBytes = MutableStateFlow(historyStore.totalBytes())
    val historyBytes: StateFlow<Long> = _historyBytes.asStateFlow()

    init {
        viewModelScope.launch { HistoryStore.zmeny.collect { refreshHistory() } }
    }

    private val _smazane = MutableStateFlow<List<VideoItem>>(emptyList())
    val smazane: StateFlow<List<VideoItem>> = _smazane.asStateFlow()
    private var smazaniJob: kotlinx.coroutines.Job? = null
    private var deletingHistory = false

    private fun kosFile(item: VideoItem) =
        File(getApplication<android.app.Application>().cacheDir, "kos_${item.fileName}")

    fun delete(item: VideoItem) = deleteMany(listOf(item))

    private val galeriePc = cz.promptlab.h3video.data.GaleriePc(app)

    @Volatile private var posledniPc: Pair<String?, List<String>>? = null
    private val _smazanoPc = MutableStateFlow(0)

    val smazanoPc: StateFlow<Int> = _smazanoPc.asStateFlow()

    private val _ciziFronta = MutableStateFlow<List<cz.promptlab.h3video.comfy.UlohyPocitace.Uloha>>(emptyList())

    val ciziFronta: StateFlow<List<cz.promptlab.h3video.comfy.UlohyPocitace.Uloha>> = _ciziFronta.asStateFlow()
    private val _ciziHistorie = MutableStateFlow(cz.promptlab.h3video.comfy.UlohyPocitace.Historie(emptyList(), 0))

    val ciziHistorie: StateFlow<cz.promptlab.h3video.comfy.UlohyPocitace.Historie> = _ciziHistorie.asStateFlow()
    private val _souboryPc = MutableStateFlow<List<cz.promptlab.h3video.comfy.UlohyPocitace.SouborPc>?>(null)

    val souboryPc: StateFlow<List<cz.promptlab.h3video.comfy.UlohyPocitace.SouborPc>?> = _souboryPc.asStateFlow()
    private val _nacitaniPc = MutableStateFlow(false)
    val nacitaniPc: StateFlow<Boolean> = _nacitaniPc.asStateFlow()

    val jeServerPocket: Boolean get() = settings.serverPocket

    fun klientPc(): ComfyClient = ComfyClient(settings.serverUrl)

    suspend fun obnovUlohyPocitace(sHistorii: Boolean) {
        if (!settings.serverConfigured || _serverStatus.value.state != ServerState.ONLINE) return
        withContext(Dispatchers.IO) {
            val k = ComfyClient(settings.serverUrl)

            if (settings.serverPocket) skryteUlohyPc = k.skryteUlohy() + skryteUlohyPc

            val moje = setOfNotNull(settings.activePromptId) + skryteUlohyPc + cz.promptlab.h3video.doplnek.SbMistniBeh.ulohyKresleni()
            k.frontaJson()?.let { _ciziFronta.value = cz.promptlab.h3video.comfy.UlohyPocitace.zFronty(it, moje) }
            if (sHistorii) k.historieJson(64)?.let {
                _ciziHistorie.value = cz.promptlab.h3video.comfy.UlohyPocitace.zHistorie(it, mojePromptId = moje)
            }
        }
    }

    @Volatile private var skryteUlohyPc: Set<String> = emptySet()

    fun zavriUlohuPc(promptId: String) {
        skryteUlohyPc = skryteUlohyPc + promptId
        _ciziHistorie.value = _ciziHistorie.value.let { h -> h.copy(ulohy = h.ulohy.filter { it.promptId != promptId }) }
        if (settings.serverPocket) viewModelScope.launch(Dispatchers.IO) { ComfyClient(settings.serverUrl).skryjUlohy(listOf(promptId)) }
    }

    fun obnovGaleriiPc() {
        if (!settings.serverPocket) { _souboryPc.value = null; return }
        viewModelScope.launch(Dispatchers.IO) {
            _nacitaniPc.value = true
            try {
                ComfyClient(settings.serverUrl).galerieSoubory(MAX_GALERIE_PC)
                    ?.let { _souboryPc.value = cz.promptlab.h3video.comfy.UlohyPocitace.souboryGalerie(it) }
            } finally { _nacitaniPc.value = false }
        }
    }

    @Volatile private var posledniSoulad = 0L

    fun srovnejGalerii(hned: Boolean = false) {
        if (!settings.serverPocket || _serverStatus.value.state != ServerState.ONLINE) return
        val ted = System.currentTimeMillis()
        if (!hned && ted - posledniSoulad < 30_000L) return
        posledniSoulad = ted
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { galeriePc.srovnej() }
                .onSuccess { if (it != null && (it.smazano > 0 || it.prirazeno > 0)) refreshHistory() }
                .onFailure { android.util.Log.w("H3App", "srovnani galerie s PC selhalo", it) }
        }
    }

    fun smazZPocitace(soubory: List<String>) {
        if (soubory.isEmpty()) return
        val cesty = soubory.toSet()
        deleteMany(_history.value.filter { it.cestaNaPc in cesty }, pcNavic = soubory)
    }

    fun deleteMany(items: List<VideoItem>, pcNavic: List<String> = emptyList()) {
        if (deletingHistory || (items.isEmpty() && pcNavic.isEmpty())) return
        deletingHistory = true
        smazaniJob?.cancel()
        val previous = _smazane.value
        _smazane.value = emptyList()
        viewModelScope.launch {
            try {
                val (removed, jenZaznamu) = withContext(Dispatchers.IO) {
                    previous.forEach { runCatching { kosFile(it).delete() } }
                    val ids = items.map { it.id }.toSet()
                    val candidates = historyStore.all().filter { it.id in ids }

                    val bezSouboru = candidates.filter {
                        cz.promptlab.h3video.data.HistoryTrash.jenZaznam(it.naServeru(getApplication()), it.file(getApplication()))
                    }
                    val moved = (candidates - bezSouboru.toSet()).filter {
                        it.naServeru(getApplication()) ||
                            cz.promptlab.h3video.data.HistoryTrash.move(it.file(getApplication()), kosFile(it))
                    }
                    historyStore.removeEntries((moved + bezSouboru).map { it.id }.toSet())

                    val cesty = ((moved + bezSouboru).map { it.cestaNaPc } + pcNavic).filter { it.isNotBlank() }.distinct()
                    posledniPc = if (cesty.isEmpty()) null else galeriePc.smazNaPc(cesty) to cesty
                    moved to bezSouboru.size
                }
                _smazane.value = removed
                _smazanoPc.value = posledniPc?.second?.size ?: 0
                if (pcNavic.isNotEmpty()) obnovGaleriiPc()
                refreshHistory()
                if (removed.size + jenZaznamu < items.distinctBy { it.id }.size) {
                    android.widget.Toast.makeText(getApplication(), t("Některé položky se nepodařilo odstranit."),
                        android.widget.Toast.LENGTH_LONG).show()
                }
                smazaniJob = viewModelScope.launch {
                    delay(6000)
                    _smazane.value = emptyList()
                    _smazanoPc.value = 0
                    posledniPc = null
                    withContext(Dispatchers.IO) { removed.forEach { runCatching { kosFile(it).delete() } } }
                }
            } finally { deletingHistory = false }
        }
    }

    fun undoDelete() {
        if (deletingHistory) return
        val items = _smazane.value
        val pc = posledniPc
        if (items.isEmpty() && pc == null) return
        deletingHistory = true
        smazaniJob?.cancel()
        viewModelScope.launch {
            try {
                val restored = withContext(Dispatchers.IO) {
                    val moved = items.filter {
                        (it.serverFile.isNotBlank() && !kosFile(it).isFile) ||
                            cz.promptlab.h3video.data.HistoryTrash.move(kosFile(it), it.file(getApplication()))
                    }
                    historyStore.restoreEntries(moved)
                    if (pc != null) galeriePc.obnovNaPc(pc.first, pc.second)
                    moved
                }
                posledniPc = null
                _smazanoPc.value = 0
                if (pc != null) obnovGaleriiPc()
                _smazane.value = items.filterNot { item -> restored.any { it.id == item.id } }
                refreshHistory()
                if (_smazane.value.isNotEmpty()) {
                    android.widget.Toast.makeText(getApplication(), t("Některé položky se nepodařilo obnovit. Zkuste Vrátit znovu."),
                        android.widget.Toast.LENGTH_LONG).show()
                }
            } finally { deletingHistory = false }
        }
    }

    fun saveAllToGallery(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch { drzNazivu("galerie") {
            val missing = _history.value.filterNot { it.inGallery || it.naServeru(getApplication()) }
            var ok = 0
            withContext(Dispatchers.IO) {
                missing.forEach { item ->
                    val saved = MediaSaver.saveItem(getApplication(), item)
                    if (saved) {
                        historyStore.markInGallery(item.id); ok++
                    }
                }
            }
            refreshHistory()
            onDone(ok)
        }
}
    }

    fun markSaved(item: VideoItem) {
        historyStore.markInGallery(item.id)
        refreshHistory()
    }

    var autoSaveToGallery: Boolean
        get() = settings.autoSaveToGallery
        set(v) { settings.autoSaveToGallery = v; _autoSave.value = v }

    private val _velkeNaDatech = MutableStateFlow(settings.velkeNaDatech)
    val velkeNaDatech: StateFlow<Boolean> = _velkeNaDatech.asStateFlow()

    fun setVelkeNaDatech(v: Boolean) {
        settings.velkeNaDatech = v
        _velkeNaDatech.value = v
    }

    val rucniStahovani = cz.promptlab.h3video.engine.RucniStahovani.stav

    fun stahnoutVysledek(item: VideoItem) {
        if (item.serverFile.isBlank()) return
        val rs = cz.promptlab.h3video.engine.RucniStahovani
        if (!rs.zaber(item.id)) return
        val app = getApplication<Application>()
        rs.scope.launch { drzNazivu("stahovani") {
            val client = ComfyClient(settings.serverUrl)
            val vysledek = runCatching {

                if (!client.isAlive() && client.launcherStav() != "running") cekejNaComfy(client)
                val cil = item.file(app)
                val url = client.viewUrl(item.serverFile, item.serverSubfolder, item.serverType.ifBlank { "output" })
                var pokus = 0
                while (true) {
                    try {
                        client.download(url, cil, navazat = true) { hotovo, celkem ->
                            if (celkem > 0) rs.nastav(item.id, cz.promptlab.h3video.engine.RucniStahovani.Stav(
                                prubeh = (hotovo.toFloat() / celkem).coerceIn(0f, 1f)))
                        }
                        break
                    } catch (e: Exception) {
                        if ((e as? ComfyException)?.message == "download 404") throw e
                        if (++pokus >= 3) throw e
                        kotlinx.coroutines.delay(2500L * pokus)
                    }
                }
                cil
            }
            vysledek.onSuccess { cil ->
                val rozmery = runCatching {
                    val r = if (item.isImage) cz.promptlab.h3video.util.ImageUtils.rozmery(cil)
                    else if (item.isVideoFile) cz.promptlab.h3video.util.ImageUtils.rozmeryVidea(cil) else null
                    r?.let { (w, h) -> "${w}×$h" }
                }.getOrNull()
                var novy = item.copy(
                    seconds = if (item.isVideoFile) delkaVidea(cil) ?: item.seconds else item.seconds,
                    resolution = rozmery ?: item.resolution,
                )
                if (settings.autoSaveToGallery && MediaSaver.saveItem(app, novy)) novy = novy.copy(inGallery = true)
                historyStore.update(novy)
                rs.nastav(item.id, null)
                withContext(Dispatchers.Main) { refreshHistory() }
            }.onFailure { e ->
                val chybi = (e as? ComfyException)?.message == "download 404"
                val zprava = when {
                    chybi -> t("Na serveru už soubor není.")
                    e is ComfyException && !e.userMessage.startsWith("download") -> e.userMessage
                    else -> t("Stažení se nepovedlo. Zkus to znovu.")
                }
                rs.nastav(item.id, cz.promptlab.h3video.engine.RucniStahovani.Stav(chyba = zprava, chybi = chybi))
            }
        }
}
    }

    private val _vyberZeSouboru = MutableStateFlow(settings.vyberZeSouboru)
    val vyberZeSouboru: StateFlow<Boolean> = _vyberZeSouboru.asStateFlow()

    fun setVyberZeSouboru(v: Boolean) {
        settings.vyberZeSouboru = v
        cz.promptlab.h3video.ui.VyberFotek.zeSouboru = v
        _vyberZeSouboru.value = v
    }

    private val _emoceVHlasu = MutableStateFlow(settings.emoceVHlasu)
        .also { cz.promptlab.h3video.data.SbDialogy.emoceVHlasu = it.value }
    val emoceVHlasu: StateFlow<Boolean> = _emoceVHlasu.asStateFlow()

    fun setEmoceVHlasu(v: Boolean) {
        settings.emoceVHlasu = v
        cz.promptlab.h3video.data.SbDialogy.emoceVHlasu = v
        _emoceVHlasu.value = v

        updateSbFilm { prepoctiZadani(it) }
    }

    private val _doplnkovyPrepisovac = MutableStateFlow(settings.doplnkovyPrepisovac)
        .also { cz.promptlab.h3video.data.DoplnkovyPrepisovac.zapnuto = it.value }
    val doplnkovyPrepisovac: StateFlow<Boolean> = _doplnkovyPrepisovac.asStateFlow()

    private val _claudePise = MutableStateFlow(settings.claudePise)
    val claudePise: StateFlow<Boolean> = _claudePise.asStateFlow()

    private val _pisarMistni = MutableStateFlow(settings.pisarMistni)
    val pisarMistni: StateFlow<Boolean> = _pisarMistni.asStateFlow()

    private val _claudeZapnuty = MutableStateFlow(settings.claudeZapnuty)
    val claudeZapnuty: StateFlow<Boolean> = _claudeZapnuty.asStateFlow()

    private val _pisarStav = MutableStateFlow<cz.promptlab.h3video.data.ClaudePisar.PisarStav?>(null)
    val pisarStav: StateFlow<cz.promptlab.h3video.data.ClaudePisar.PisarStav?> = _pisarStav.asStateFlow()

    private val _pisarPracuje = MutableStateFlow(false)
    val pisarPracuje: StateFlow<Boolean> = _pisarPracuje.asStateFlow()

    val pisatel: StateFlow<cz.promptlab.h3video.data.ClaudePisar.Pisatel> =
        combine(_pisarStav, _claudeZapnuty, _pisarMistni) { st, zap, mistni ->
            cz.promptlab.h3video.data.ClaudePisar.pisatelVAppce(st, zap, mistni)
        }.stateIn(
            viewModelScope, SharingStarted.Eagerly,
            cz.promptlab.h3video.data.ClaudePisar.pisatelVAppce(null, settings.claudeZapnuty, settings.pisarMistni),
        )

    private fun pouzijPisare(st: cz.promptlab.h3video.data.ClaudePisar.PisarStav) {
        _pisarStav.value = st
        if (!st.podporovano || st.neovereno) return
        settings.pisarMistni = st.pise == cz.promptlab.h3video.data.ClaudePisar.MISTNI
        _pisarMistni.value = settings.pisarMistni
        when (st.volba) {
            cz.promptlab.h3video.data.ClaudePisar.CLAUDE -> settings.claudeZapnuty = true
            cz.promptlab.h3video.data.ClaudePisar.MISTNI -> settings.claudeZapnuty = false
        }
        _claudeZapnuty.value = settings.claudeZapnuty
        _claudePise.value = settings.claudePise
    }

    private val poradiPisare = cz.promptlab.h3video.data.ClaudePisar.Poradi()

    fun overPisare() {
        viewModelScope.launch {
            val cteni = poradiPisare.cteni()
            val st = withContext(Dispatchers.IO) { higgsLauncher().pisarVolba() }

            if (!poradiPisare.platiCteni(cteni)) return@launch
            if (!st.podporovano) {

                _pisarStav.value = st
                val mistni = withContext(Dispatchers.IO) { higgsLauncher().pisarMistni() } ?: return@launch
                if (!poradiPisare.platiCteni(cteni)) return@launch
                settings.pisarMistni = mistni
                _pisarMistni.value = mistni
                _claudePise.value = settings.claudePise
                return@launch
            }
            pouzijPisare(st)
        }
    }

    fun vyberPisatele(volba: String) {
        if (_pisarPracuje.value) return
        _pisarPracuje.value = true
        poradiPisare.zapis()
        viewModelScope.launch {
            try {
                val l = higgsLauncher()
                val claude = volba == cz.promptlab.h3video.data.ClaudePisar.CLAUDE
                val pred = withContext(Dispatchers.IO) { l.pisarVolba(znovu = claude) }
                if (pred.neovereno) {
                    _pisarStav.value = pred
                    toast(t(cz.promptlab.h3video.data.ClaudePisar.NEDOSTUPNY_POCITAC))
                    return@launch
                }
                val novy = pred.podporovano
                if (novy) _pisarStav.value = pred
                if (claude) {
                    val c = if (novy) pred.claude else withContext(Dispatchers.IO) { l.claudeStav() }
                    if (!c.lzeZapnout || c.neovereno) {
                        toast(t(cz.promptlab.h3video.data.ClaudePisar.NEJDE_ZAPNOUT))
                        return@launch
                    }
                } else {
                    cz.promptlab.h3video.data.ClaudePisar.mistniNedostupny(if (novy) pred else _pisarStav.value, settings.pisarMistni)
                        ?.let { toast(cz.promptlab.h3video.data.ClaudePisar.prelozDuvod(it) { d -> t(d) }); return@launch }
                }
                if (novy) {
                    val po = withContext(Dispatchers.IO) { l.nastavPisare(volba) }
                    if (!po.podporovano || po.neovereno) {
                        toast(t(cz.promptlab.h3video.data.ClaudePisar.VOLBU_NEULOZIL))
                        return@launch
                    }
                    pouzijPisare(po)
                    if (po.ulozeno == false) toast(t(cz.promptlab.h3video.data.ClaudePisar.JEN_DO_RESTARTU))
                } else {

                    settings.claudeZapnuty = claude
                    _claudeZapnuty.value = claude
                    _claudePise.value = settings.claudePise
                }
            } finally {
                poradiPisare.zapisHotov()
                _pisarPracuje.value = false
            }
        }
    }

    private fun toast(text: String) =
        android.widget.Toast.makeText(getApplication(), text, android.widget.Toast.LENGTH_LONG).show()

    private val _modelyOtevreno = MutableStateFlow<String?>(null)
    val modelyOtevreno: StateFlow<String?> = _modelyOtevreno.asStateFlow()
    private val _modely = MutableStateFlow<cz.promptlab.h3video.comfy.ModelyServeru.Vysledek?>(null)
    val modely: StateFlow<cz.promptlab.h3video.comfy.ModelyServeru.Vysledek?> = _modely.asStateFlow()

    private val _modelyZprava = MutableStateFlow<String?>(null)
    val modelyZprava: StateFlow<String?> = _modelyZprava.asStateFlow()
    private val _modelyPracuje = MutableStateFlow(false)
    val modelyPracuje: StateFlow<Boolean> = _modelyPracuje.asStateFlow()
    private var modelyHlidka: kotlinx.coroutines.Job? = null

    private fun modelyKlient() = cz.promptlab.h3video.comfy.ModelyKlient(
        if (settings.serverPocket) settings.serverUrlRaw else higgsLauncher().base,
    )

    fun otevriModely(karta: String? = null) {
        _modelyOtevreno.value = karta.orEmpty()
        _modelyZprava.value = null
        modelyHlidka?.cancel()

        modelyHlidka = viewModelScope.launch {
            while (_modelyOtevreno.value != null) {
                val v = withContext(Dispatchers.IO) { modelyKlient().prehled() }
                _modely.value = v
                val zije = (v as? cz.promptlab.h3video.comfy.ModelyServeru.Vysledek.Ok)?.prehled?.zije == true
                kotlinx.coroutines.delay(if (zije) 2_000 else 10_000)
            }
        }
    }

    fun otevriModelyProKartu() = otevriModely(cz.promptlab.h3video.comfy.ModelyServeru.kartaProMode(_params.value.mode))

    fun vyberKartuModelu(karta: String?) { if (_modelyOtevreno.value != null) _modelyOtevreno.value = karta.orEmpty() }

    fun zavriModely() {
        _modelyOtevreno.value = null
        modelyHlidka?.cancel()
        modelyHlidka = null
    }

    fun modelyAkce(akce: (cz.promptlab.h3video.comfy.ModelyKlient) -> cz.promptlab.h3video.comfy.ModelyKlient.Akce) {
        if (_modelyPracuje.value) return
        _modelyPracuje.value = true
        viewModelScope.launch {
            try {
                val k = modelyKlient()
                val a = withContext(Dispatchers.IO) { akce(k) }
                val z = a.zarazeno
                _modelyZprava.value = when {
                    !a.ok -> a.chyba?.let { t(it) } ?: t("Nepovedlo se")
                    z != null && z.pridano.isEmpty() && z.preskoceno.isNotEmpty() ->
                        z.preskoceno.entries.joinToString("\n") { (s, proc) -> "$s: $proc" }
                    else -> null
                }
                _modely.value = withContext(Dispatchers.IO) { k.prehled() }
            } finally {
                _modelyPracuje.value = false
            }
        }
    }

    private val _claudePokyny = MutableStateFlow(settings.claudePokyny)
    val claudePokyny: StateFlow<String> = _claudePokyny.asStateFlow()

    fun setClaudePokyny(v: String) {
        val text = v.take(cz.promptlab.h3video.data.ClaudePisar.POKYNY_MAX)
        settings.claudePokyny = text
        _claudePokyny.value = text
    }

    private val _claudeZprava = MutableStateFlow<String?>(null)
    val claudeZprava: StateFlow<String?> = _claudeZprava.asStateFlow()

    @Volatile private var claudeKarta = false

    private suspend fun <T> sClaudem(blok: suspend () -> T): T {
        val predtim = claudeKarta
        claudeKarta = _claudePise.value
        if (claudeKarta) _claudeZprava.value = null
        try { return blok() } finally { claudeKarta = predtim }
    }

    private suspend fun zkusClauda(wf: org.json.JSONObject, krok: Int?, novyKrok: Boolean, konecKroku: Boolean): String? {
        val poz = cz.promptlab.h3video.data.ClaudePisar.zGrafu(wf) ?: return null
        val zacatek = System.currentTimeMillis()
        if (krok != null && novyKrok) upravPlan { p -> p.copy(k = krok, krokOd = zacatek, krokZacatek = zacatek) }
        prepisBezi(FazePrepisu.PSANI)
        val (text, chyba) = withContext(Dispatchers.IO) {
            higgsLauncher().claudePis(cz.promptlab.h3video.data.ClaudePisar.telo(poz))
        }
        if (text == null || cz.promptlab.h3video.data.ClaudePisar.nepouzitelne(text)) {
            val proc = when {
                text != null -> t("Claude to odmítl napsat")
                else -> chyba ?: t("Claude na počítači neodpověděl")
            }
            _claudeZprava.value = t("Claude nepsal (%s) — psal místní model.").format(proc)
            return null
        }
        if (krok != null && konecKroku) _planAkce.value?.kroky?.getOrNull(krok)?.let { k0 ->
            val s = (System.currentTimeMillis() - zacatek) / 1000.0
            upravPlan { pl -> pl.copy(kroky = pl.kroky.mapIndexed { i, x -> if (i == krok) x.copy(trvaniS = s, castecneS = s, hotovoDotazu = 1) else x }) }
        }
        return text
    }

    private fun cteniServer(client: ComfyClient) = object : cz.promptlab.h3video.beh.PredkrokyCteni.Server {
        override fun objectInfo(trida: String): org.json.JSONObject? = client.objectInfo(trida)
        override suspend fun nahraj(png: ByteArray, nazev: String): String = client.uploadImage(png, nazev)
        override suspend fun spust(
            wf: org.json.JSONObject, uzel: String, krok: Int,
            novyKrok: Boolean, konecKroku: Boolean, dotazu: Int, extra: org.json.JSONObject?,
        ): String = spustPrepisAPockej(client, wf, uzel, krok = krok, extra = extra, novyKrok = novyKrok, konecKroku = konecKroku, dotazu = dotazu)
        override val claude: Boolean get() = claudeKarta
        override suspend fun zkusClauda(wf: org.json.JSONObject, krok: Int, novyKrok: Boolean, konecKroku: Boolean): String? =
            this@MainViewModel.zkusClauda(wf, krok, novyKrok, konecKroku)
        override suspend fun claudePis(telo: org.json.JSONObject): Pair<String?, String?> =
            withContext(Dispatchers.IO) { higgsLauncher().claudePis(telo) }
    }

    fun setDoplnkovyPrepisovac(v: Boolean) {
        settings.doplnkovyPrepisovac = v
        cz.promptlab.h3video.data.DoplnkovyPrepisovac.zapnuto = v
        _doplnkovyPrepisovac.value = v
    }

    private val _doplnkovyPrepisovacNaServeru = MutableStateFlow(false)
    val doplnkovyPrepisovacNaServeru: StateFlow<Boolean> = _doplnkovyPrepisovacNaServeru.asStateFlow()

    fun overDoplnkovyPrepisovac() {
        val volba = cz.promptlab.h3video.data.DoplnkovyPrepisovac.volba ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val nabidka = ComfyClient(settings.serverUrl).objectInfo(H3RefWriteBuilder.NODE_CLASS)
                    ?.optJSONObject("input")?.optJSONObject("required")?.nabidka("writer_model").orEmpty()
                _doplnkovyPrepisovacNaServeru.value = cz.promptlab.h3video.data.DoplnkovyPrepisovac.polozka(nabidka, volba) != null
            }
        }
    }

    private val _hledatNaInternetu = MutableStateFlow(settings.hledatNaInternetu)
    val hledatNaInternetu: StateFlow<Boolean> = _hledatNaInternetu.asStateFlow()

    fun setHledatNaInternetu(v: Boolean) {
        settings.hledatNaInternetu = v
        cz.promptlab.h3video.ui.VyberFotek.hledatNaInternetu = v
        _hledatNaInternetu.value = v
    }

    private val _autoSave = MutableStateFlow(settings.autoSaveToGallery)
    val autoSave: StateFlow<Boolean> = _autoSave.asStateFlow()

    private val aioStore = AioStore(app)

    private val _aio = MutableStateFlow(AioScene())
    val aio: StateFlow<AioScene> = _aio.asStateFlow()

    init {
        viewModelScope.launch {

            _aio.value = withContext(Dispatchers.IO) { aioStore.load() }
                .let { if (it.mode in AioMode.VKARTE) it else it.copy(mode = AioMode.TEXT) }
        }
    }

    private fun updateAio(block: (AioScene) -> AioScene) {
        val next = block(_aio.value)
        _aio.value = next
        aioStore.save(next)
    }

    enum class PraceNaPromptu { PREKLAD, VYLEPSENI }

    sealed interface RewriteState {
        data object Idle : RewriteState

        data class Busy(
            val druh: PraceNaPromptu,
            val od: Long = System.currentTimeMillis(),
        ) : RewriteState
        data class Fail(val message: String, val druh: PraceNaPromptu) : RewriteState
    }

    fun RewriteState.bezi(druh: PraceNaPromptu) = this is RewriteState.Busy && this.druh == druh

    private val _rewriteProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val rewriteProgress: StateFlow<Pair<Int, Int>?> = _rewriteProgress.asStateFlow()

    enum class FazePrepisu { START, PRIPRAVA, FOTKY, NEDOSTUPNY, FRONTA, MODEL, PSANI }

    data class PrubehPrepisu(
        val faze: FazePrepisu = FazePrepisu.PRIPRAVA,
        val predTebou: Int = 0,

        val beziOd: Long = 0L,

        val prvniTokenOd: Long = 0L,
        val prvniHodnota: Int = 0,

        val obvykleTokeny: Int = 0,
        val obvyklaRychlost: Double = 0.0,
        val obvykleNacitaniS: Int = 0,

        val obvykleCelkemS: Int = 0,

        val predVypadkem: FazePrepisu = FazePrepisu.PRIPRAVA,

        val poznamka: String? = null,
    )

    private fun vypadekServeru(ano: Boolean) {
        val p = _prubehPrepisu.value
        if (ano && p.faze != FazePrepisu.NEDOSTUPNY) _prubehPrepisu.value = p.copy(faze = FazePrepisu.NEDOSTUPNY, predVypadkem = p.faze)
        else if (!ano && p.faze == FazePrepisu.NEDOSTUPNY) _prubehPrepisu.value = p.copy(faze = p.predVypadkem)
    }

    private fun nahravamFotky() {
        _prubehPrepisu.value = _prubehPrepisu.value.copy(faze = FazePrepisu.FOTKY)
    }

    private val _prubehPrepisu = MutableStateFlow(PrubehPrepisu())
    val prubehPrepisu: StateFlow<PrubehPrepisu> = _prubehPrepisu.asStateFlow()

    data class PlanAkce(
        val kroky: List<cz.promptlab.h3video.data.KrokAkce>,
        val k: Int = 0,

        val krokOd: Long = 0L,
        val zacatek: Long = System.currentTimeMillis(),

        val krokZacatek: Long = 0L,
    )

    private val _planAkce = MutableStateFlow<PlanAkce?>(null)
    val planAkce: StateFlow<PlanAkce?> = _planAkce.asStateFlow()

    fun ocekavani(typ: cz.promptlab.h3video.data.TypKroku): cz.promptlab.h3video.data.Ocekavani =
        cz.promptlab.h3video.data.OdhadAkce.ocekavani(typ) { trvaniPrepisu.getString(it, null) }

    private fun naucKrok(krok: cz.promptlab.h3video.data.KrokAkce, trvaniS: Double) {
        val e = trvaniPrepisu.edit()
        for ((klic, x) in cz.promptlab.h3video.data.OdhadAkce.mereniKroku(krok, trvaniS, ocekavani(krok.typ))) {
            e.putString(klic, cz.promptlab.h3video.data.StatistikaKroku.pridej(trvaniPrepisu.getString(klic, null), x))
        }
        e.apply()
    }

    private fun upravPlan(zmena: (PlanAkce) -> PlanAkce) {
        _planAkce.value?.let { _planAkce.value = zmena(it) }
    }

    private suspend fun zajistiComfy(client: ComfyClient) {
        if (client.isAlive()) return

        if (client.launcherStav() == "running") return
        _prubehPrepisu.value = PrubehPrepisu(faze = FazePrepisu.START)
        try {
            cekejNaComfy(client)
        } finally {
            _prubehPrepisu.value = PrubehPrepisu()
        }
    }

    private suspend fun cekejNaComfy(client: ComfyClient) {

        val ts = cz.promptlab.h3video.util.Tailscale.zajisti(getApplication(), settings.serverUrlRaw) {
            _prubehPrepisu.value = _prubehPrepisu.value.copy(poznamka = it)
        }
        if (ts == cz.promptlab.h3video.util.Tailscale.Vysledek.ZAPNUTO && client.isAlive()) return
        if (!client.requestServerStart() && !client.launcherAlive()) throw ComfyException(
            "launcher offline",
            t("Počítač neodpovídá. Zkontroluj, že je zapnutý a přihlášený a že máš v telefonu zapnutý Tailscale."),
        )
        val od = System.currentTimeMillis()
        while (System.currentTimeMillis() - od < SPUSTENI_MAX_MS) {
            kotlinx.coroutines.delay(3000)
            if (client.isAlive()) return
        }
        throw ComfyException(
            "server offline",
            t("ComfyUI se na počítači nerozjelo ani po šesti minutách."),
        )
    }

    private val NEDOSTUPNY_MAX_MS = 20 * 60_000L

    @Volatile private var prepisZarazen = false

    private suspend fun zaradPrepis(
        client: ComfyClient, wf: org.json.JSONObject, clientId: String, promptId: String,
        extra: org.json.JSONObject? = null,
    ) {
        val od = android.os.SystemClock.elapsedRealtime()
        while (true) {
            val chyba = runCatching { client.queuePrompt(wf, clientId, promptId, extra) }.exceptionOrNull()
            if (chyba == null || client.promptKnown(promptId) == true) {
                prepisZarazen = true
                return
            }

            if (client.isAlive() ||
                android.os.SystemClock.elapsedRealtime() - od > NEDOSTUPNY_MAX_MS
            ) throw chyba
            vypadekServeru(true)
            kotlinx.coroutines.delay(5000)
        }
    }

    private suspend fun <T> odolne(blok: suspend () -> T): Result<T> {
        val od = android.os.SystemClock.elapsedRealtime()
        prepisZarazen = false
        while (true) {
            val vysledek = try {
                Result.success(blok())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            if (vysledek.isSuccess || prepisZarazen) return vysledek
            val client = ComfyClient(settings.serverUrl)

            if (client.isAlive() || client.launcherStav() != null) return vysledek
            if (android.os.SystemClock.elapsedRealtime() - od > NEDOSTUPNY_MAX_MS) return vysledek
            vypadekServeru(true)
            kotlinx.coroutines.delay(5000)
        }
    }

    private val SPUSTENI_MAX_MS = 360_000L

    private fun prepisBezi(faze: FazePrepisu) {
        val p = _prubehPrepisu.value
        val od = if (p.beziOd == 0L) System.currentTimeMillis() else p.beziOd
        _prubehPrepisu.value = p.copy(
            faze = if (p.faze == FazePrepisu.PSANI) p.faze else faze,
            predTebou = 0,
            beziOd = od,
        )

        upravPlan { if (it.krokOd == 0L) it.copy(krokOd = od) else it }
    }

    private fun klicTrvani(wf: org.json.JSONObject): String {
        val casti = sortedSetOf<String>()
        for (id in wf.keys()) {
            val u = wf.optJSONObject(id) ?: continue
            casti.add(u.optString("class_type"))
            val ins = u.optJSONObject("inputs") ?: continue
            for (k in listOf("model", "model_name", "clip_name", "unet_name")) {
                (ins.opt(k) as? String)?.let { casti.add(it) }
            }
        }
        return "prepis_s_" + casti.joinToString("|").hashCode()
    }

    private val trvaniPrepisu by lazy {
        getApplication<android.app.Application>()
            .getSharedPreferences("prepis_trvani", android.content.Context.MODE_PRIVATE)
    }

    private val _rewriteState = MutableStateFlow<RewriteState>(RewriteState.Idle)
    val rewriteState: StateFlow<RewriteState> = _rewriteState.asStateFlow()

    private val drzeniCitac = java.util.concurrent.atomic.AtomicInteger()

    private inline fun <T> drzNazivu(nazev: String, blok: () -> T): T {
        val klic = nazev + "#" + drzeniCitac.incrementAndGet()
        cz.promptlab.h3video.engine.PrepisService.drz(getApplication(), klic, true)
        try {
            return blok()
        } finally {
            cz.promptlab.h3video.engine.PrepisService.drz(getApplication(), klic, false)
        }
    }

    init {
        viewModelScope.launch {
            _rewriteState.collect { st ->
                cz.promptlab.h3video.engine.PrepisService.nastav(getApplication(), st is RewriteState.Busy)

                if (st !is RewriteState.Busy) _planAkce.value = null
            }
        }
    }

    private val _puvodniPrompty = MutableStateFlow<Map<PromptPole, String>>(emptyMap())
    val puvodniPrompty: StateFlow<Map<PromptPole, String>> = _puvodniPrompty.asStateFlow()

    private fun ulozPuvodni(pole: PromptPole, text: String) {
        _puvodniPrompty.value = _puvodniPrompty.value + (pole to text)
    }

    fun vratPuvodniPrompt() {
        vratPuvodni(PromptPole.AIO)
    }

    private suspend fun uklidPredPrepisem(client: ComfyClient, cekatNaFrontu: Boolean = false) {
        withContext(Dispatchers.IO) {
            if (cekatNaFrontu) cekejNaPrazdnouFrontu(client)
            runCatching {
                val stats = client.systemStats() ?: return@runCatching
                if (!ComfyClient.smiUvolnit(stats)) return@runCatching
                client.freeMemory()

                val cil = PREPIS_VOLNA_VRAM_B
                var minule = -1L
                for (i in 0 until 20) {
                    kotlinx.coroutines.delay(500)
                    val volno = client.vram()?.first ?: break
                    if (volno >= cil || (i >= 2 && volno == minule)) break
                    minule = volno
                }
            }
        }
    }

    private suspend fun cekejNaPrazdnouFrontu(client: ComfyClient) {
        while (true) {
            val pocet = client.pocetUloh() ?: return
            if (pocet <= 0) return
            _prubehPrepisu.value = _prubehPrepisu.value.copy(faze = FazePrepisu.FRONTA, predTebou = pocet)
            kotlinx.coroutines.delay(2000)
        }
    }

    @Volatile private var prepisJob: kotlinx.coroutines.Job? = null
    @Volatile private var prepisNaServeru: Pair<ComfyClient, String>? = null

    fun zastavPrepis() {
        if (_rewriteState.value !is RewriteState.Busy) return
        if (_sbBehOd.value > 0L) sbZastaveno = true
        val naServeru = prepisNaServeru
        val tridy = prepisTridy
        prepisNaServeru = null
        prepisJob?.cancel()
        prepisJob = null
        _rewriteState.value = RewriteState.Idle
        _rewriteProgress.value = null
        if (naServeru != null) viewModelScope.launch(Dispatchers.IO) {
            naServeru.first.deleteFromQueue(naServeru.second)

            if (cz.promptlab.h3video.data.PrerusitPrepis.bezpecne(tridy)) runCatching {
                naServeru.first.interrupt(naServeru.second)
                naServeru.first.freeMemory()
            }
        }
    }

    @Volatile private var prepisTridy: Set<String> = emptySet()

    private fun chybaPrepisu(status: org.json.JSONObject): String {
        val zpravy = status.optJSONArray("messages")
        if (zpravy != null) for (i in 0 until zpravy.length()) {
            val m = zpravy.optJSONArray(i) ?: continue
            if (m.optString(0) != "execution_error") continue
            val d = m.optJSONObject(1) ?: continue
            val vyjimka = d.optString("exception_message").trim()
                .lines().filter { it.isNotBlank() }.take(4).joinToString("\n").take(400)
            if (vyjimka.isNotEmpty()) {
                return t("Přepis na serveru selhal (%s):").format(d.optString("node_type")) + "\n" + vyjimka
            }
        }
        return t("Přepis na serveru selhal — mrkni do logu ComfyUI.")
    }

    private suspend fun spustPrepisAPockej(
        client: ComfyClient,
        wf: org.json.JSONObject,
        uzelNahledu: String,

        krok: Int? = null,

        extra: org.json.JSONObject? = null,

        novyKrok: Boolean = true,
        konecKroku: Boolean = true,

        dotazu: Int = 1,
    ): String {

        if (_rewriteState.value !is RewriteState.Busy) {
            throw kotlinx.coroutines.CancellationException("přepis zastaven")
        }
        prepisJob = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]

        if (claudeKarta) zkusClauda(wf, krok, novyKrok, konecKroku)?.let { return it }

        uklidPredPrepisem(client, cekatNaFrontu = true)
        val promptId = java.util.UUID.randomUUID().toString()
        val clientId = cz.promptlab.h3video.comfy.UlohyPocitace.noveIdKlienta()
        _rewriteProgress.value = null

        val akceOd = (_rewriteState.value as? RewriteState.Busy)?.od ?: 0L
        val platnyPlan = _planAkce.value?.takeIf { it.zacatek >= akceOd }
        val samostatnyTyp = if (krok == null && platnyPlan == null) cz.promptlab.h3video.data.TypKroku.proGraf(wf) else null
        if (samostatnyTyp != null) _planAkce.value = PlanAkce(listOf(cz.promptlab.h3video.data.KrokAkce(samostatnyTyp)))
        @Suppress("NAME_SHADOWING")
        val krok = if (samostatnyTyp != null) 0 else krok
        val planKrok = krok?.let { _planAkce.value?.kroky?.getOrNull(it) }
        if (krok != null && planKrok != null && novyKrok) {

            val psani = cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU
            val prvniPsani = planKrok.typ == psani &&
                _planAkce.value?.kroky?.take(krok)?.none { it.typ == psani } == true
            val posledni = if (krok == 0 || prvniPsani) client.posledniUloha() else null

            val studeny = krok == 0 && cz.promptlab.h3video.data.OdhadAkce.jeStudeny(posledni)
            val nacteni = prvniPsani && !studeny && !cz.promptlab.h3video.data.OdhadAkce.pisatelVPameti(
                posledni, cz.promptlab.h3video.data.OdhadAkce.souborPisatele(wf),
            )
            upravPlan { p ->
                p.copy(k = krok, krokOd = 0L, krokZacatek = System.currentTimeMillis(), kroky = p.kroky.mapIndexed { i, x ->
                    if (i == krok) x.copy(
                        studeny = studeny || x.studeny, nacteni = nacteni || x.nacteni,
                        hotovoDotazu = 0, castecneS = 0.0, nahranoPoS = null,
                    ) else x
                })
            }
        }

        val tokenovyKrok = planKrok?.typ?.tokeny
        val maxTokenu = wf.keys().asSequence().mapNotNull {
            wf.optJSONObject(it)?.optJSONObject("inputs")?.takeIf { i -> i.has("max_new_tokens") }?.optInt("max_new_tokens")
        }.firstOrNull() ?: 0

        val klic = if (planKrok != null) "prepis_s_krok_" + planKrok.typ.name else klicTrvani(wf)
        _prubehPrepisu.value = PrubehPrepisu(
            obvykleTokeny = trvaniPrepisu.getInt(klic + "_tokeny", 0),
            obvyklaRychlost = trvaniPrepisu.getFloat(klic + "_rychlost", 0f).toDouble(),
            obvykleNacitaniS = trvaniPrepisu.getInt(klic + "_nacitani", 0),
            obvykleCelkemS = trvaniPrepisu.getInt(klic, 0),
        )
        val zivot = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())
        val ws = runCatching {
            client.openWebSocket(clientId, object : okhttp3.WebSocketListener() {
                override fun onMessage(webSocket: okhttp3.WebSocket, text: String) {
                    val zprava = runCatching { org.json.JSONObject(text) }.getOrNull() ?: return
                    val data = zprava.optJSONObject("data") ?: return
                    if (data.optString("prompt_id").isNotEmpty() &&
                        data.optString("prompt_id") != promptId
                    ) return
                    zivot.set(System.currentTimeMillis())
                    when (zprava.optString("type")) {
                        "progress" -> {
                            val max = data.optInt("max", 0)
                            val hodnota = data.optInt("value", 0)

                            if (krok != null && planKrok != null && planKrok.typ.poNahraniS > 0.0) upravPlan { pl ->
                                val k0 = pl.kroky.getOrNull(krok)
                                if (pl.k != krok || pl.krokOd <= 0L || k0 == null || k0.nahranoPoS != null) pl
                                else pl.copy(kroky = pl.kroky.mapIndexed { i, x ->
                                    if (i == krok) x.copy(nahranoPoS = (System.currentTimeMillis() - pl.krokOd) / 1000.0) else x
                                })
                            }

                            if (tokenovyKrok == false) {
                                prepisBezi(if (max == 1000) FazePrepisu.MODEL else FazePrepisu.PSANI)
                                return
                            }
                            if (tokenovyKrok == true && max != maxTokenu) {
                                prepisBezi(FazePrepisu.MODEL)
                                return
                            }
                            if (max > 0) _rewriteProgress.value = hodnota to max
                            prepisBezi(FazePrepisu.PSANI)
                            val p = _prubehPrepisu.value
                            _prubehPrepisu.value = p.copy(
                                faze = FazePrepisu.PSANI,
                                prvniTokenOd = if (p.prvniTokenOd == 0L) System.currentTimeMillis() else p.prvniTokenOd,
                                prvniHodnota = if (p.prvniTokenOd == 0L) hodnota else p.prvniHodnota,
                            )
                        }

                        "executing" -> {
                            val uzel = data.optString("node")
                            if (uzel.isEmpty() || uzel == "null") return
                            val trida = wf.optJSONObject(uzel)?.optString("class_type").orEmpty()
                            val nacita = "Load" in trida && trida != "LoadImage"
                            prepisBezi(if (nacita) FazePrepisu.MODEL else FazePrepisu.PSANI)
                            if (!nacita) _prubehPrepisu.value =
                                _prubehPrepisu.value.copy(faze = FazePrepisu.PSANI)
                        }
                    }
                }
            })
        }.getOrNull()
        try {
            prepisNaServeru = client to promptId
            prepisTridy = wf.keys().asSequence().mapNotNull { wf.optJSONObject(it)?.optString("class_type") }.toSet()
            val odeslano = System.currentTimeMillis()
            zaradPrepis(client, wf, clientId, promptId, extra)

            var neznama = 0
            var nedostupnyOd = 0L
            var kolo = 0
            var cekal = false
            var prerovnano = false
            while (true) {

                if (cekal && !prerovnano && krok != null && _prubehPrepisu.value.beziOd > 0L) {
                    prerovnano = true
                    if (cz.promptlab.h3video.data.OdhadAkce.jeStudeny(client.posledniUloha())) upravPlan { p ->
                        p.copy(kroky = p.kroky.mapIndexed { i, x -> if (i == krok) x.copy(studeny = true) else x })
                    }
                }
                val h = client.history(promptId)
                if (h != null) {
                    val status = h.optJSONObject("status")

                    if (status?.optString("status_str") == "error") throw ComfyException(
                        "rewrite error",
                        chybaPrepisu(status),
                    )
                    val text = h.optJSONObject("outputs")
                        ?.optJSONObject(uzelNahledu)
                        ?.optJSONArray("text")
                    if (text != null && text.length() > 0) {

                        val p = _prubehPrepisu.value
                        val napsano = _rewriteProgress.value?.first ?: 0
                        val konec = System.currentTimeMillis()
                        val ed = trvaniPrepisu.edit()
                        if (napsano > 0) ed.putInt(klic + "_tokeny", napsano)
                        if (p.prvniTokenOd > 0L) {
                            val s = (konec - p.prvniTokenOd) / 1000.0
                            val pribylo = napsano - p.prvniHodnota
                            if (s >= cz.promptlab.h3video.data.OdhadPrepisu.MIN_SEKUND &&
                                pribylo >= cz.promptlab.h3video.data.OdhadPrepisu.MIN_TOKENU
                            ) ed.putFloat(klic + "_rychlost", (pribylo / s).toFloat())
                            if (p.beziOd > 0L) ed.putInt(klic + "_nacitani", ((p.prvniTokenOd - p.beziOd) / 1000).toInt())
                        }
                        if (p.beziOd > 0L) ed.putInt(klic, ((konec - p.beziOd) / 1000).toInt())
                        ed.apply()

                        if (krok != null) _planAkce.value?.kroky?.getOrNull(krok)?.let { k0 ->
                            val beh = (konec - (if (p.beziOd > 0L) p.beziOd else odeslano)) / 1000.0
                            val celkem = (if (novyKrok) 0.0 else k0.castecneS) + beh
                            val hotovo = (if (novyKrok) 0 else k0.hotovoDotazu) + dotazu
                            upravPlan { pl ->
                                pl.copy(kroky = pl.kroky.mapIndexed { i, x ->
                                    if (i != krok) x
                                    else if (konecKroku) x.copy(trvaniS = celkem, castecneS = celkem, hotovoDotazu = hotovo)
                                    else x.copy(castecneS = celkem, hotovoDotazu = hotovo)
                                })
                            }
                            if (konecKroku) naucKrok(k0, celkem)
                        }
                        val hotovy = text.getString(0)
                        if (hotovy.contains(cz.promptlab.h3video.data.NezletiliPojistka.ZNACKA))
                            throw ComfyException(
                                "minor refused", cz.promptlab.h3video.data.NezletiliPojistka.HLASKA,
                            )
                        return hotovy
                    }
                    neznama = 0
                    nedostupnyOd = 0L
                    vypadekServeru(false)
                } else if (kolo % 2 == 0) {

                    val pred = client.predTebou(promptId)
                    when {
                        pred > 0 -> {
                            neznama = 0; nedostupnyOd = 0L
                            vypadekServeru(false)
                            cekal = true
                            if (_prubehPrepisu.value.beziOd == 0L) _prubehPrepisu.value =
                                _prubehPrepisu.value.copy(faze = FazePrepisu.FRONTA, predTebou = pred)
                        }
                        pred == 0 -> {
                            neznama = 0; nedostupnyOd = 0L
                            vypadekServeru(false)
                            prepisBezi(FazePrepisu.MODEL)
                        }
                        else -> when (client.promptKnown(promptId)) {
                            true -> { neznama = 0; nedostupnyOd = 0L; vypadekServeru(false) }

                            false -> if (++neznama >= 5) throw ComfyException(
                                "rewrite lost",
                                t("Server přepis ztratil (nejspíš se ComfyUI restartovalo). Zkus to znovu."),
                            )

                            null -> {
                                vypadekServeru(true)
                                if (nedostupnyOd == 0L) nedostupnyOd = android.os.SystemClock.elapsedRealtime()
                                else if (android.os.SystemClock.elapsedRealtime() - nedostupnyOd > NEDOSTUPNY_MAX_MS)
                                    throw ComfyException(
                                        "rewrite offline",
                                        t("Server je přes dvacet minut nedostupný. Zkontroluj počítač a Tailscale."),
                                    )
                            }
                        }
                    }
                }
                kolo++
                kotlinx.coroutines.delay(1000)
            }
        } finally {
            ws?.cancel()
            _rewriteProgress.value = null
            _prubehPrepisu.value = PrubehPrepisu()
            if (samostatnyTyp != null) _planAkce.value = null

            if (prepisNaServeru?.second == promptId) {
                prepisNaServeru = null
                prepisJob = null
            }
        }
    }

    enum class PromptPole {
        OBRAZEK, STORYBOARD, RYCHLE_VIDEO, AIO, UPRAVA, DOMALOVAT, LONGMM, H3IMAGE, H3DEJ,
        OPRAVA, VIDEO_POPIS, VIDEO_KOHO, DANCE, ANIMATE_POSTAVA, ANIMATE_PROSTREDI, ANIMATE_POHYB, PREVIS, HUDBA_STYL,
        LONG_START, LONG_USEK_1, LONG_USEK_2, LONG_USEK_3, LONG_USEK_4, LONG_USEK_5, LONG_USEK_6;

        companion object {

            val LONG_USEKY = listOf(LONG_USEK_1, LONG_USEK_2, LONG_USEK_3, LONG_USEK_4, LONG_USEK_5, LONG_USEK_6)
        }
    }

    private fun textPole(pole: PromptPole): String = when (pole) {
        PromptPole.OBRAZEK, PromptPole.STORYBOARD, PromptPole.RYCHLE_VIDEO -> _params.value.prompt
        PromptPole.AIO -> _aio.value.prompt
        PromptPole.UPRAVA -> _edit.value.prompt
        PromptPole.DOMALOVAT -> _inpaint.value.prompt
        PromptPole.LONGMM -> _longMm.value.prompt
        PromptPole.H3IMAGE -> _h3image.value.prompt
        PromptPole.H3DEJ -> _h3image.value.dej
        PromptPole.OPRAVA -> _restore.value.pokyn
        PromptPole.VIDEO_POPIS -> _uprava.value.popis
        PromptPole.VIDEO_KOHO -> _uprava.value.kohoVymenit
        PromptPole.DANCE -> _dance.value.popis
        PromptPole.ANIMATE_POSTAVA -> _animate.value.postava
        PromptPole.ANIMATE_PROSTREDI -> _animate.value.prostredi
        PromptPole.ANIMATE_POHYB -> _animate.value.pohyb
        PromptPole.PREVIS -> _previs.value.popis
        PromptPole.HUDBA_STYL -> _music.value.styl
        PromptPole.LONG_START -> _long.value.startPrompt
        else -> _long.value.useky.getOrNull(PromptPole.LONG_USEKY.indexOf(pole))?.prompt.orEmpty()
    }

    private fun zapisPole(pole: PromptPole, text: String) = when (pole) {
        PromptPole.OBRAZEK, PromptPole.STORYBOARD, PromptPole.RYCHLE_VIDEO -> update { it.copy(prompt = text) }
        PromptPole.AIO -> setAioPrompt(text)
        PromptPole.UPRAVA -> setEditPrompt(text)
        PromptPole.DOMALOVAT -> setInpaintPrompt(text)
        PromptPole.LONGMM -> setLongMmPrompt(text)
        PromptPole.H3IMAGE -> updateH3Image { it.copy(prompt = text) }
        PromptPole.H3DEJ -> updateH3Image { it.copy(dej = text) }
        PromptPole.OPRAVA -> updateRestore { it.copy(pokyn = text) }
        PromptPole.VIDEO_POPIS -> setUpravaPopis(text)
        PromptPole.VIDEO_KOHO -> setUpravaKoho(text)
        PromptPole.DANCE -> setDancePopis(text)
        PromptPole.ANIMATE_POSTAVA -> setAnimatePostava(text)
        PromptPole.ANIMATE_PROSTREDI -> setAnimateProstredi(text)
        PromptPole.ANIMATE_POHYB -> setAnimatePohyb(text)
        PromptPole.PREVIS -> setPrevisPopis(text)
        PromptPole.HUDBA_STYL -> setMusicStyl(text)
        PromptPole.LONG_START -> setLongStartPrompt(text)
        else -> _long.value.useky.getOrNull(PromptPole.LONG_USEKY.indexOf(pole))?.let { setLongUsekPrompt(it.key, text) } ?: Unit
    }

    fun vratPuvodni(pole: PromptPole) {
        _puvodniPrompty.value[pole]?.let { zapisPole(pole, it) }
        _puvodniPrompty.value = _puvodniPrompty.value - pole
    }

    private val _pracePole = MutableStateFlow<Set<PromptPole>>(emptySet())
    val pracePole: StateFlow<Set<PromptPole>> = _pracePole.asStateFlow()

    fun oznacPracePole(pole: Collection<PromptPole>) { _pracePole.value = pole.toSet() }

    fun vratPuvodni(pole: List<PromptPole>) = pole.forEach { vratPuvodni(it) }

    fun prelozPrompt(pole: PromptPole) = prelozPrompty(listOf(pole))

    fun prelozPrompty(pole: List<PromptPole>) {
        if (_rewriteState.value is RewriteState.Busy) return
        oznacPracePole(pole)
        val zadani = pole.associateWith { textPole(it).trim() }.filterValues { it.isNotBlank() }
        if (zadani.isEmpty()) {
            _rewriteState.value = RewriteState.Fail(t("Nejdřív něco napiš, ať je co překládat."), PraceNaPromptu.PREKLAD)
            return
        }
        if (zadani.values.any { cz.promptlab.h3video.data.NezletiliPojistka.zakazano(it) }) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.PREKLAD)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.PREKLAD)

        val kartaPriKlepnuti = _params.value.mode
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val sp = vylepseniServer(client)
                    zadani.mapValues { (_, text) -> cz.promptlab.h3video.beh.VylepseniTlacitkem.preklad(sp, text) }
                }
            }
            vysledek.onSuccess { preklady ->

                var zmeneno = false
                preklady.forEach { (p, text) ->
                    val sdilene = p == PromptPole.OBRAZEK || p == PromptPole.STORYBOARD || p == PromptPole.RYCHLE_VIDEO
                    val stejne = textPole(p).trim() == zadani.getValue(p) &&
                        (!sdilene || _params.value.mode == kartaPriKlepnuti)
                    if (!stejne) { zmeneno = true; return@forEach }
                    ulozPuvodni(p, zadani.getValue(p))
                    zapisPole(p, ImagePromptBuilder.ocisti(text))
                }
                _rewriteState.value = if (zmeneno) RewriteState.Fail(
                    t("Zadání se během překladu změnilo, proto jsem překlad nevložil. Spusť ho znovu."),
                    PraceNaPromptu.PREKLAD,
                ) else RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Překlad se nepovedl."),
                    PraceNaPromptu.PREKLAD,
                )
            }
        }
    }

    fun vratPuvodniPromptObrazku() {
        vratPuvodni(PromptPole.OBRAZEK)
    }

    fun vylepsiObrazovyPrompt() {
        if (_rewriteState.value is RewriteState.Busy) return
        val zadani = _params.value.prompt.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(
                t("Nejdřív napiš aspoň pár slov o tom, co chceš."),
                PraceNaPromptu.VYLEPSENI,
            )
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }

        val obrazovy = cz.promptlab.h3video.comfy.T2iModel.zId(_params.value.obrazovyBeh().zimageModel)
        val pole = if (_params.value.mode == Mode.SBLIST) PromptPole.STORYBOARD else PromptPole.OBRAZEK
        val kartaPriKlepnuti = _params.value.mode
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    cz.promptlab.h3video.beh.VylepseniTlacitkem.obrazek(vylepseniServer(client), obrazovy, zadani)
                }
            }
            vysledek.onSuccess { text ->

                if (!cz.promptlab.h3video.data.VysledekDoPole.smi(kartaPriKlepnuti, _params.value.mode, zadani, _params.value.prompt)) {
                    _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.VysledekDoPole.HLASKA_ZMENA, PraceNaPromptu.VYLEPSENI)
                    return@onSuccess
                }
                ulozPuvodni(pole, zadani)
                update { it.copy(prompt = ImagePromptBuilder.ocisti(text)) }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    fun vylepsiUpravuOdvazane() {
        if (_rewriteState.value is RewriteState.Busy) return
        val zadani = _edit.value.prompt.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(
                t("Nejdřív napiš aspoň pár slov o tom, co chceš."),
                PraceNaPromptu.VYLEPSENI,
            )
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                    val spec = client.objectInfo(ImagePromptBuilder.LOADER_CLASS)
                        ?: throw ComfyException(
                            "llama uzel chybi",
                            t("Server nemá uzly llama.cpp — bez nich prompt vylepšit nejde."),
                        )
                    val nabidka = spec.getJSONObject("input").getJSONObject("required")
                        .nabidkaArr("model")
                    val model = ImagePromptBuilder.vyberModel(
                        (0 until nabidka.length()).map { nabidka.getString(it) }
                    ) ?: throw ComfyException(
                        "zadny model",
                        t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
                    )

                    val mmprojNabidka = spec.getJSONObject("input").getJSONObject("required")
                        .nabidkaArr("mmproj")
                    val mmproj = ImagePromptBuilder.vyberMmproj(
                        model,
                        (0 until mmprojNabidka.length()).map { mmprojNabidka.getString(it) },
                    )
                    val fotky = if (mmproj == "None") emptyList() else {
                        nahravamFotky()
                        _edit.value.uploadImages.map { f ->
                            client.uploadImage(f.readBytes(), f.name)
                        }
                    }
                    val wf = ImagePromptBuilder.buildUprava(
                        zadani = zadani,
                        model = model,
                        seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL),
                        pocetPredloh = _edit.value.uploadImages.size,
                        mmproj = mmproj,
                        obrazky = fotky,
                    )
                    spustPrepisAPockej(client, wf, ImagePromptBuilder.N_PREVIEW)
                }
            }
            vysledek.onSuccess { text ->
                ulozPuvodni(PromptPole.UPRAVA, zadani)
                _edit.value = _edit.value.copy(prompt = ImagePromptBuilder.drzTvar(ImagePromptBuilder.ocisti(text)))
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    fun vylepsiQwen21Prompt(proUpravu: Boolean) {
        if (_rewriteState.value is RewriteState.Busy) return
        val zadani = (if (proUpravu) _edit.value.prompt else _params.value.prompt).trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(
                t("Nejdřív napiš aspoň pár slov o tom, co chceš."),
                PraceNaPromptu.VYLEPSENI,
            )
            return
        }
        val fotky = if (proUpravu) _edit.value.uploadImages else emptyList<java.io.File>()
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                    if (client.objectInfo(Qwen21PeBuilder.NODE_CLASS) == null) throw ComfyException(
                        "TextGenerate chybi",
                        t("Server je starší než ComfyUI 0.37 — chybí uzel na přepis zadání."),
                    )
                    val model =
                        if (proUpravu) Qwen21PeBuilder.MODEL_I2I else Qwen21PeBuilder.MODEL_T2I
                    val system = cz.promptlab.h3video.util.ZdrojeRegistr.text(
                        if (proUpravu) "qwen21_pe_system_i2i" else "qwen21_pe_system_t2i"
                    )
                    if (fotky.isNotEmpty()) nahravamFotky()
                    val jmena = fotky.map { f ->
                        client.uploadImage(f.readBytes(), f.name)
                    }
                    val wf = Qwen21PeBuilder.build(
                        system = system,
                        zadani = zadani,
                        model = model,
                        obrazky = jmena,
                        maxTokenu = Qwen21PeBuilder.MAX_TOKENU_RYCHLE,
                        seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL),
                    )
                    val syrove = spustPrepisAPockej(client, wf, Qwen21PeBuilder.N_PREVIEW)

                    uklidPredPrepisem(client)
                    Qwen21PeBuilder.parse(syrove) ?: throw ComfyException(
                        "prepis bez JSON",
                        if (Qwen21PeBuilder.jeOdmitnuti(syrove)) {
                            t("Qwenův přepisovač tohle zadání odmítl. " +
                                "Zkus ✨ Vylepšit (odvázaně) — ten nic nepřepisuje.")
                        } else {
                            t("Přepisovač nevrátil použitelný výsledek. Zkus to znovu.")
                        },
                    )
                }
            }
            vysledek.onSuccess { v ->
                ulozPuvodni(if (proUpravu) PromptPole.UPRAVA else PromptPole.OBRAZEK, zadani)
                if (proUpravu) {
                    _edit.value = _edit.value.copy(prompt = ImagePromptBuilder.drzTvar(v.prompt))
                } else {
                    update { it.copy(prompt = v.prompt) }

                    v.rozmer?.let { (w, h) -> nastavPomerPodleModelu(w, h) }
                }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    private fun nastavPomerPodleModelu(w: Int, h: Int) {
        val cil = w.toFloat() / h.toFloat()
        val nej = cz.promptlab.h3video.data.Aspect.entries.minByOrNull { a ->
            kotlin.math.abs(a.w.toFloat() / a.h.toFloat() - cil)
        } ?: return
        update { it.copy(aspect = nej) }
    }

    private suspend fun prepisSReferencemi(
        client: ComfyClient,
        s: cz.promptlab.h3video.data.AioScene,
        zadani: String,
    ): String = prepisSReferencemi(

        client, s.uploadImages, s.frames / 24.0,
        zadani + cz.promptlab.h3video.data.aioRoleVety(s).let { if (it.isEmpty()) "" else "\n\n$it" } +
            cz.promptlab.h3video.data.aioDialogDoZadani(s),

        doplnek = null,
        roleOtazky = cz.promptlab.h3video.data.aioRoleOtazky(s),
    )

    private suspend fun prepisSReferencemi(
        client: ComfyClient,
        fotky: List<java.io.File>,
        sekundy: Double,
        zadani: String,
        storyboard: Boolean = false,
        hlidka: String? = null,
        pomer: String? = null,

        hlidatDialogy: Boolean = true,

        krok: Int? = null,

        jenTvar: Set<Int> = emptySet(),

        doplnek: cz.promptlab.h3video.data.DoplnkovyPrepisovac.Volba? = null,

        roleOtazky: Map<Int, String> = emptyMap(),
    ): String = cz.promptlab.h3video.beh.PredkrokyFilmu.prepisSReferencemi(
        cz.promptlab.h3video.beh.KomfyUzly(client),
        { i, f, jmeno ->

            val data = if (f.isFile) f.readBytes() else ByteArray(0)
            if (data.size < 100) throw ComfyException(
                "prazdna reference",
                t("Fotka %s je prázdná nebo chybí — vyber ji znovu.").format(f.name),
            )
            client.uploadImage(data, jmeno)
        },
        { wf, uzel, k -> spustPrepisAPockej(client, wf, uzel, krok = k) },
        fotky, sekundy, zadani, vychoziPomer = _params.value.aspect.label,
        storyboard = storyboard, hlidka = hlidka, pomer = pomer, hlidatDialogy = hlidatDialogy, krok = krok,
        jenTvar = jenTvar, doplnek = doplnek, roleOtazky = roleOtazky,
    )

    fun vylepsi3KrokyPrompt() {
        if (_rewriteState.value is RewriteState.Busy) return
        val p = _params.value
        val zadani = p.prompt.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(
                t("Nejdřív napiš aspoň pár slov o tom, co se má dít."),
                PraceNaPromptu.VYLEPSENI,
            )
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                    val zadaniH3 = prelozProH3(client, zadani, sReferenci = _threeStepRefs.value.any { it.soubor.exists() })
                    val refy = _threeStepRefs.value.map { it.soubor }.filter { it.exists() }
                    if (refy.isNotEmpty()) {
                        return@odolne prepisSReferencemi(
                            client, refy, p.seconds.toDouble(), zadaniH3,
                        )
                    }
                    cz.promptlab.h3video.beh.VylepseniTlacitkem.prepisovacH3(vylepseniServer(client),
                        cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zadaniH3), p.aspect.label, p.seconds)
                }
            }
            vysledek.onSuccess { text ->
                if (!cz.promptlab.h3video.data.VysledekDoPole.smi(p.mode, _params.value.mode, zadani, _params.value.prompt)) {
                    _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.VysledekDoPole.HLASKA_ZMENA, PraceNaPromptu.VYLEPSENI)
                    return@onSuccess
                }
                ulozPuvodni(PromptPole.RYCHLE_VIDEO, zadani)
                val hotovy = cz.promptlab.h3video.beh.VylepseniTlacitkem.doPole(text, _params.value.rewriteHudba)
                update { it.copy(prompt = hotovy) }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    fun vylepsiAioPrompt() {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _aio.value
        val p = _params.value
        val zadani = s.prompt.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(t("Nejdřív napiš aspoň pár slov o tom, co chceš."), PraceNaPromptu.VYLEPSENI)
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val zdrojProdlouzeni = s.sourceVideo
                    if (s.mode == AioMode.EXTEND && zdrojProdlouzeni != null) {
                        return@odolne cz.promptlab.h3video.beh.VylepseniTlacitkem.prodlouzeniKarty(
                            vylepseniServer(client), zadani, s.seconds, p.extraLoras,
                        ) { snimekPng(zdrojProdlouzeni, null) to snimekPng(zdrojProdlouzeni, 0L) }
                    }

                    val zadaniH3 = prelozProH3(client, zadani, sReferenci = s.mode == AioMode.REFERENCE && s.uploadImages.isNotEmpty())

                    val zadaniPov = cz.promptlab.h3video.data.PovLora.proPrepisovac(zadaniH3, p.extraLoras)

                    if (s.mode == AioMode.REFERENCE && s.uploadImages.isNotEmpty()) {
                        return@odolne prepisSReferencemi(client, s, zadaniPov)
                    }

                    var first: String? = null
                    var last: String? = null
                    if (s.mode == AioMode.IMAGE) {
                        s.first.image?.let {
                            first = client.uploadImage(it.readBytes(), "rw_first.png")
                        }
                        if (s.useLastFrame) s.last.image?.let {
                            last = client.uploadImage(it.readBytes(), "rw_last.png")
                        }
                    } else if (s.mode == AioMode.KEYFRAMES) {
                        s.keys.firstOrNull { it.image != null }?.image?.let {
                            first = client.uploadImage(it.readBytes(), "rw_first.png")
                        }
                    }

                    cz.promptlab.h3video.beh.VylepseniTlacitkem.prepisovacH3(vylepseniServer(client),
                        cz.promptlab.h3video.data.DialogyH3.proPrepisovac(zadaniPov), p.aspect.label,
                        Math.round(s.frames / 24f), first, last)
                }
            }
            vysledek.onSuccess { text ->
                ulozPuvodni(PromptPole.AIO, zadani)

                val hotovy = cz.promptlab.h3video.beh.VylepseniTlacitkem.doPole(text, _params.value.rewriteHudba)
                setAioPrompt(hotovy)
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    private suspend fun prelozProH3(client: ComfyClient, zadani: String, sReferenci: Boolean): String =
        cz.promptlab.h3video.beh.VylepseniTlacitkem.prelozProH3(vylepseniServer(client), zadani, sReferenci)

    fun setAioMode(mode: AioMode) {
        if (mode !in AioMode.VKARTE) return
        updateAio { it.copy(mode = mode) }
        hlidejProfilKCeste()
        doplnReferencniZnacky()
        prevezmiPomerJedineReference()
    }

    private fun prevezmiPomerJedineReference() {
        val s = _aio.value
        if (s.mode != AioMode.REFERENCE) return
        val jedina = s.refs.singleOrNull { it.image != null }?.image ?: return
        prevezmiPomerZeVstupu("ref", jedina, video = false)
    }

    private fun doplnReferencniZnacky() {
        val s = _aio.value
        if (s.mode != AioMode.REFERENCE) return
        val pocet = s.refs.count { it.image != null }
        if (pocet == 0) return
        val chybejici = (1..pocet).map { "<Picture $it>" }.filterNot { s.prompt.contains(it) }
        if (chybejici.isEmpty()) return
        val prefix = chybejici.joinToString(" ")
        val novy = if (s.prompt.isBlank()) "$prefix " else "$prefix ${s.prompt}"
        updateAio { it.copy(prompt = novy) }
    }

    fun setAioPrompt(text: String) = updateAio { it.copy(prompt = text) }

    fun setAioSeconds(seconds: Float) = updateAio { it.copy(seconds = seconds) }

    fun setAioMaskTarget(text: String) = updateAio { it.copy(maskTarget = text) }

    fun setAioMaskObjects(n: Int) = updateAio { it.copy(maskObjects = n) }

    fun setAioUseLastFrame(on: Boolean) = updateAio { it.copy(useLastFrame = on) }

    fun setAioRefVideoAudio(on: Boolean) = updateAio { it.copy(refVideoAudio = on) }

    fun setAioRoleRef(refKey: Int, role: cz.promptlab.h3video.data.RoleReference) = updateAio { s ->
        s.copy(roleRef = if (role == cz.promptlab.h3video.data.RoleReference.POSTAVA) s.roleRef - refKey else s.roleRef + (refKey to role))
    }

    val maOdvazanyPrepisovac: Boolean get() = cz.promptlab.h3video.data.DoplnkovyPrepisovac.volba != null

    fun setAioZacitFotkou(on: Boolean) {
        updateAio { it.copy(zacitFotkou = on) }
        if (on) prevezmiPomerJedineReference()
    }

    fun setAioUpscaler(u: Upscaler) = updateAio { it.copy(upscaler = u) }

    fun setAioUpscaleResolution(px: Int) = updateAio { it.copy(upscaleResolution = px) }

    fun setAioUpscaleMultiplier(x: Int) = updateAio { it.copy(upscaleMultiplier = x) }

    fun setAioSheetPanels(panels: Int) = updateAio { it.copy(sheetPanels = panels) }

    fun setAioSheetPhotoreal(on: Boolean) = updateAio { it.copy(sheetPhotoreal = on) }

    fun addAioRef() = updateAio { s ->
        if (!s.canAddRef) s
        else s.copy(refs = s.refs + AioSlot(key = (s.refs.maxOfOrNull { it.key } ?: 0) + 1))
    }

    fun removeAioRef(key: Int) = updateAio { s ->
        runCatching { aioStore.imageFile("ref", key).delete() }

        cz.promptlab.h3video.data.aioOdeberReferenci(s, key)
    }.also { prevezmiPomerJedineReference() }

    fun addAioKey() = updateAio { s ->
        if (!s.canAddKey) s
        else {

            val posice = (s.keys.maxOfOrNull { it.position } ?: 1)
            s.copy(
                keys = s.keys + AioSlot(
                    key = (s.keys.maxOfOrNull { it.key } ?: 0) + 1,
                    position = minOf(s.frames, posice + s.frames / 2),
                )
            )
        }
    }

    fun removeAioKey(key: Int) = updateAio { s ->
        runCatching { aioStore.imageFile("key", key).delete() }
        val left = s.keys.filterNot { it.key == key }
        s.copy(keys = left.ifEmpty { listOf(AioSlot(key = 1)) })
    }

    fun setAioKeyPosition(key: Int, position: Int) = updateAio { s ->
        s.copy(keys = s.keys.map {
            if (it.key == key) it.copy(position = position.coerceIn(1, s.frames)) else it
        })
    }

    fun posliDoRozhybani(item: VideoItem) {
        viewModelScope.launch {
            val zdroj = item.file(getApplication())
            val target = aioStore.imageFile("first", 1)
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), Uri.fromFile(zdroj), target)
            } ?: return@launch
            updateAio {
                it.copy(
                    mode = AioMode.IMAGE,
                    first = it.first.copy(image = target, thumb = thumb),
                )
            }

            prevezmiPomerZeVstupu("first", target, video = false)
            hlidejProfilKCeste()
            setMode(Mode.ALLINONE)
            selectTab(Tab.CREATE)
        }
    }

    fun pickAioImage(druh: String, key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = aioStore.imageFile(druh, key)
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            updateAio { s ->
                when (druh) {
                    "first" -> s.copy(first = s.first.copy(image = target, thumb = thumb))
                    "last" -> s.copy(
                        last = s.last.copy(image = target, thumb = thumb),
                        useLastFrame = true,
                    )
                    "ref" -> s.copy(refs = s.refs.map {
                        if (it.key == key) it.copy(image = target, thumb = thumb) else it
                    })
                    else -> s.copy(keys = s.keys.map {
                        if (it.key == key) it.copy(image = target, thumb = thumb) else it
                    })
                }
            }

            if (druh == "ref") doplnReferencniZnacky()

            prevezmiPomerZeVstupu(
                if (druh in setOf("first", "last", "ref")) druh else "key",
                target, video = false,
            )
        }
    }

    private fun prevezmiPomerZeVstupu(druh: String, soubor: java.io.File, video: Boolean) {
        if (!cz.promptlab.h3video.data.vstupUrcujePomer(druh, _aio.value)) return

        val karta = _params.value.mode
        viewModelScope.launch {
            val rozmery = withContext(Dispatchers.IO) {
                if (video) ImageUtils.rozmeryVidea(soubor) else ImageUtils.rozmery(soubor)
            } ?: return@launch
            val novy = cz.promptlab.h3video.data.Aspect.nejblizsi(rozmery.first, rozmery.second)
                ?: return@launch

            if (_params.value.mode != karta) return@launch
            update { if (it.aspect == novy) it else it.copy(aspect = novy) }
        }
    }

    fun clearAioImage(druh: String, key: Int) {
        runCatching { aioStore.imageFile(druh, key).delete() }
        updateAio { s ->
            when (druh) {
                "first" -> s.copy(first = s.first.copy(image = null, thumb = null))
                "last" -> s.copy(last = s.last.copy(image = null, thumb = null))
                "ref" -> s.copy(refs = s.refs.map {
                    if (it.key == key) it.copy(image = null, thumb = null) else it
                })
                else -> s.copy(keys = s.keys.map {
                    if (it.key == key) it.copy(image = null, thumb = null) else it
                })
            }
        }
        if (druh == "ref") prevezmiPomerJedineReference()
    }

    fun posliVideoDoZvetseni(item: VideoItem) =
        posliVideoDoVylepseni(item, cz.promptlab.h3video.data.VylepseniRezim.ZVETSIT)

    fun pickAioVideo(druh: String, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val file = importMedia(uri, "aio_$druh") ?: return@launch
            updateAio { s ->
                if (druh == "refvideo") s.copy(refVideo = file) else s.copy(sourceVideo = file)
            }
            prevezmiPomerZeVstupu(druh, file, video = true)
        }
    }

    fun clearAioVideo(druh: String) = updateAio { s ->
        if (druh == "refvideo") {
            s.refVideo?.delete(); s.copy(refVideo = null)
        } else {
            s.sourceVideo?.delete(); s.copy(sourceVideo = null)
        }
    }

    private val model3dStore = Model3dStore(app)

    private val _model3d = MutableStateFlow(Model3dScene())
    val model3d: StateFlow<Model3dScene> = _model3d.asStateFlow()

    init {
        viewModelScope.launch {
            _model3d.value = withContext(Dispatchers.IO) { model3dStore.load() }
        }
    }

    private fun updateModel3d(block: (Model3dScene) -> Model3dScene) {
        val next = block(_model3d.value)
        _model3d.value = next
        model3dStore.save(next)
    }

    fun setModel3dKvalita(k: cz.promptlab.h3video.data.Model3dKvalita) =
        updateModel3d { it.copy(kvalita = k) }

    fun setModel3dMotor(m: cz.promptlab.h3video.data.Model3dMotor) =
        updateModel3d { it.copy(motor = m) }

    fun setModel3dDetail(v: Int) = updateModel3d { it.copy(detail = v) }

    fun setModel3dTextura(v: Int) = updateModel3d { it.copy(textura = v) }

    fun pickModel3dImage(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = model3dStore.imageFile()
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            updateModel3d { it.copy(source = target, thumb = thumb) }
        }
    }

    fun clearModel3dImage() = updateModel3d { s ->
        s.source?.delete(); s.copy(source = null, thumb = null)
    }

    fun pickModel3dPohled(slot: String, uri: Uri?) {
        if (uri == null || slot !in cz.promptlab.h3video.data.Model3dScene.POHLEDY) return
        viewModelScope.launch {
            val target = model3dStore.pohledFile(slot)
            val thumb = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, target) } ?: return@launch
            updateModel3d { it.copy(pohledy = it.pohledy + (slot to cz.promptlab.h3video.data.LongMmRef(target, thumb))) }
        }
    }

    fun clearModel3dPohled(slot: String) = updateModel3d { s ->
        s.pohledy[slot]?.soubor?.delete(); s.copy(pohledy = s.pohledy - slot)
    }

    private val longStore = LongStore(app)

    private val _long = MutableStateFlow(LongScene())
    val long: StateFlow<LongScene> = _long.asStateFlow()

    init {
        viewModelScope.launch {
            _long.value = withContext(Dispatchers.IO) { longStore.load() }
        }
    }

    private fun updateLong(block: (LongScene) -> LongScene) {
        val next = block(_long.value)
        _long.value = next
        longStore.save(next)
    }

    fun setLongStart(z: LongStart) = updateLong { it.copy(zacatek = z) }

    fun setLongStartPrompt(text: String) = updateLong { it.copy(startPrompt = text) }

    fun setLongStartSeconds(v: Float) = updateLong { it.copy(startSeconds = v) }

    fun setLongRychlyZacatek(on: Boolean) = updateLong { it.copy(rychlyZacatek = on) }

    fun setLongSpolecnaLora(name: String) = updateLong { it.copy(spolecnaLora = name) }

    fun setLongSpolecnaLoraSila(v: Float) = updateLong { it.copy(spolecnaLoraSila = v) }

    fun setLongUsekPrompt(key: Int, text: String) = updateLong { s ->
        s.copy(useky = s.useky.map { if (it.key == key) it.copy(prompt = text) else it })
    }

    fun setLongUsekSeconds(key: Int, v: Float) = updateLong { s ->
        s.copy(useky = s.useky.map { if (it.key == key) it.copy(seconds = v) else it })
    }

    fun setLongUsekLora(key: Int, name: String) = updateLong { s ->
        s.copy(useky = s.useky.map { if (it.key == key) it.copy(lora = name) else it })
    }

    fun setLongUsekLoraSila(key: Int, v: Float) = updateLong { s ->
        s.copy(useky = s.useky.map { if (it.key == key) it.copy(loraSila = v) else it })
    }

    fun addLongUsek() = updateLong { s ->
        if (!s.canAddUsek) s
        else s.copy(useky = s.useky + LongUsek(key = (s.useky.maxOfOrNull { it.key } ?: 0) + 1))
    }

    fun removeLongUsek(key: Int) = updateLong { s ->
        if (s.useky.size <= 1) s else s.copy(useky = s.useky.filterNot { it.key == key })
    }

    fun pickLongVideo(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val file = importMedia(uri, "long_zdroj") ?: return@launch
            updateLong { it.copy(sourceVideo = file) }
        }
    }

    fun clearLongVideo() = updateLong { s ->
        s.sourceVideo?.delete(); s.copy(sourceVideo = null, sourceThumb = null)
    }

    fun addLongRef() = updateLong { s ->
        if (s.refs.size >= AioScene.MAX_REFS) s
        else s.copy(refs = s.refs + AioSlot(key = (s.refs.maxOfOrNull { it.key } ?: 0) + 1))
    }

    fun removeLongRef(key: Int) = updateLong { s ->
        s.refs.firstOrNull { it.key == key }?.image?.delete()
        s.copy(refs = s.refs.filterNot { it.key == key })
    }

    fun pickLongRef(key: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = longStore.imageFile(key)
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            updateLong { s ->
                s.copy(refs = s.refs.map {
                    if (it.key == key) it.copy(image = target, thumb = thumb) else it
                })
            }
        }
    }

    fun setServer(url: String) { _server.value = url }

    fun saveServer() {
        val normalized = AppSettings.normalizeUrl(_server.value)
        settings.serverUrl = normalized
        _server.value = settings.serverUrlRaw
        _serverConfigured.value = cz.promptlab.h3video.data.UvodniObrazovka.pustitDal(_serverConfigured.value, settings.serverConfigured, dokonceno = false)
        zjistiTypServeru()
    }

    private fun zjistiTypServeru() {
        if (!settings.serverConfigured) return
        viewModelScope.launch(Dispatchers.IO) {
            val pocket = ComfyClient(settings.serverUrlRaw).jePocketServer()
            if (pocket != settings.serverPocket) settings.serverPocket = pocket
            if (pocket) withContext(Dispatchers.Main) { synchronizujKarty() }
        }
    }

    fun finishOnboarding() {
        saveServer()

        _serverConfigured.value = cz.promptlab.h3video.data.UvodniObrazovka.pustitDal(_serverConfigured.value, settings.serverConfigured, dokonceno = true)
    }

    fun testServer() {
        val zadano = _server.value
        saveServer()
        _check.value = ServerCheck(checking = true)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {

                var adresa = settings.serverUrlRaw
                var pocket = false
                if (AppSettings.bezPortu(zadano)) {
                    val sPocket = AppSettings.sPortemPocket(zadano)
                    if (sPocket.isNotEmpty() && ComfyClient(sPocket).jePocketServer()) {
                        adresa = sPocket; pocket = true
                    }
                }
                if (!pocket) pocket = ComfyClient(adresa).jePocketServer()

                settings.serverUrl = adresa
                settings.serverPocket = pocket
                val popis = runCatching { ComfyClient(settings.serverUrl).probe() }
                Triple(settings.serverUrlRaw, pocket, popis)
            }
            val (adresa, pocket, popis) = vysledek
            _server.value = adresa
            _serverConfigured.value = cz.promptlab.h3video.data.UvodniObrazovka.pustitDal(_serverConfigured.value, settings.serverConfigured, dokonceno = false)

            if (pocket) synchronizujKarty(hned = true)
            _check.value = popis.fold(
                onSuccess = {
                    ServerCheck(false, true, (if (pocket) t("PocketComfy na počítači odpovídá.") + "\n" else "") + it)
                },
                onFailure = {
                    if (pocket) {

                        ServerCheck(
                            false, true,
                            t("PocketComfy na počítači odpovídá. ComfyUI se teprve zapíná " +
                                "(po zapnutí počítače to trvá pár minut) – appka na něj při " +
                                "první úloze počká sama.")
                        )
                    } else {
                        ServerCheck(
                            false, false,
                            t("Počítač neodpovídá.\n\nZkontroluj, že počítač je zapnutý a že na " +
                                "něm i v telefonu běží Tailscale (přihlášený stejným účtem). " +
                                "Adresu pro appku najdeš na počítači ve webu PocketComfy " +
                                "(http://127.0.0.1:8197) v Nastavení. Používáš samotné ComfyUI " +
                                "bez PocketComfy? Musí běžet s parametrem --listen 0.0.0.0.")
                        )
                    }
                }
            )
        }
    }

    private val _audit = MutableStateFlow<AuditState>(AuditState.Idle)
    val audit: StateFlow<AuditState> = _audit.asStateFlow()

    fun runServerAudit() {
        if (_audit.value is AuditState.Running) return
        _audit.value = AuditState.Running
        viewModelScope.launch { drzNazivu("audit") {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val res = getApplication<android.app.Application>().resources
                    val templates = listOf(
                        R.raw.workflow_qwen21_edit,
                        R.raw.workflow_qwen21_t2i,
                        R.raw.workflow_seedvr2_upscale,
                        R.raw.workflow_h3_3step,
                        R.raw.workflow_dlss_enhance,
                        R.raw.workflow_realfoto,
                        R.raw.workflow_kandinsky_sr,
                        R.raw.workflow_recavsr,
                        R.raw.workflow_trellis2,
                        R.raw.workflow_yue2_music,
                        R.raw.workflow_ace_music_flash,
                        R.raw.workflow_ace_faceswap,
                        R.raw.workflow_inpaint_fill,

                        R.raw.workflow_longmm_start,
                        R.raw.workflow_longmm_dalsi,
                        R.raw.workflow_wan_animate2,
                        R.raw.workflow_interpolace,
                        R.raw.workflow_scail_postava,
                        R.raw.workflow_h3_controlnet,
                        R.raw.workflow_bernini_edit,
                        R.raw.workflow_qwen21_faceswap,
                        R.raw.workflow_dance_wan,
                        R.raw.workflow_flux3_klein_t2i,
                        R.raw.workflow_inpaint_qwen21,
                        R.raw.workflow_outpaint_qwen21,
                        R.raw.workflow_sensenova_t2i,
                        R.raw.workflow_sensenova_edit,
                        R.raw.workflow_qwen_angle,
                        R.raw.workflow_smart_upscale,
                        R.raw.workflow_yue2_cover,
                    ).map { id ->
                        res.openRawResource(id).bufferedReader().use { it.readText() }
                    }
                    cz.promptlab.h3video.comfy.ServerAudit.run(
                        ComfyClient(settings.serverUrl), templates
                    )
                }
            }
            _audit.value = result.fold(
                onSuccess = { AuditState.Done(it) },
                onFailure = {
                    AuditState.Failed(
                        t("Kontrola se nedokončila — server neodpovídá. " +
                            "Zkontroluj spojení tlačítkem výš a zkus to znovu.")
                    )
                }
            )
        }
}
    }

    private val editStore = ImageEditStore(app)

    private val _edit = MutableStateFlow(ImageEditScene())
    val edit: StateFlow<ImageEditScene> = _edit.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { editStore.load() }
            _edit.value = restored
        }
    }

    private fun updateEdit(block: (ImageEditScene) -> ImageEditScene) {
        val next = block(_edit.value)
        _edit.value = next
        editStore.save(next)
    }

    fun setEditPrompt(text: String) = updateEdit { it.copy(prompt = text) }

    fun setEditMegapixels(mp: Float) = updateEdit { it.copy(megapixels = mp) }

    fun setEditAspect(a: cz.promptlab.h3video.data.Aspect) = updateEdit { it.copy(aspect = a) }

    fun setEditMotor(m: cz.promptlab.h3video.data.EditMotor) = updateEdit { it.copy(motor = m) }

    fun setEditQwen21Steps(v: Int) = updateEdit { it.copy(qwen21Steps = v.coerceIn(10, 50)) }

    fun setEditQwen21Resolution(v: cz.promptlab.h3video.data.Qwen21Resolution) =
        updateEdit { it.copy(qwen21Resolution = v) }

    fun setEditH3Velikost(v: cz.promptlab.h3video.data.H3ImageVelikost) = updateEdit { it.copy(h3Velikost = v) }

    fun setEditQwen21CacheDevice(v: cz.promptlab.h3video.data.Qwen21CacheDevice) =
        updateEdit { it.copy(qwen21CacheDevice = v) }

    fun setEditQwen21CachePrecision(v: cz.promptlab.h3video.data.Qwen21CachePrecision) =
        updateEdit { it.copy(qwen21CachePrecision = v) }

    fun setEditQwen21Transparent(v: Boolean) = updateEdit { it.copy(qwen21Transparent = v) }
    fun setEditQwen21Detailer(v: Boolean) = updateEdit { it.copy(qwen21Detailer = v) }
    fun setEditQwen21Vylepsit(v: Boolean) = updateEdit { it.copy(qwen21Vylepsit = v) }
    fun setEditFlux3Pup(v: Boolean) = updateEdit { it.copy(flux3Pup = v) }
    fun setEditFlux3PupOdvazany(v: Boolean) = updateEdit { it.copy(flux3PupOdvazany = v) }
    fun setEditSensenovaTurbo(v: Boolean) = updateEdit { it.copy(sensenovaTurbo = v) }
    fun setEditSensenovaVylepsit(v: Boolean) = updateEdit { it.copy(sensenovaVylepsit = v) }
    fun setEditVylepsit(v: Boolean) = updateEdit { it.copy(vylepsit = v) }
    fun setEditSensenovaSamooprava(v: Boolean) = updateEdit { it.copy(sensenovaSamooprava = v) }

    data class EditLoraCatalog(
        val files: List<EditLoraFile> = emptyList(), val loading: Boolean = false,
        val error: Boolean = false, val server: String = "",
    )
    private val _editLoras = MutableStateFlow(EditLoraCatalog())
    val editLoras: StateFlow<EditLoraCatalog> = _editLoras.asStateFlow()
    private var editLorasJob: kotlinx.coroutines.Job? = null

    fun refreshEditLoras(force: Boolean = false) {
        val server = settings.serverUrl
        val current = _editLoras.value
        if (current.server == server && !force && (current.loading || (current.files.isNotEmpty() && !current.error))) return
        editLorasJob?.cancel()
        _editLoras.value = EditLoraCatalog(loading = true, server = server)
        editLorasJob = viewModelScope.launch { drzNazivu("lora") {
            try {
                val client = ComfyClient(server)
                val files = withContext(Dispatchers.IO) { client.loraNames().distinct().sorted().map { EditLoraFile(it) } }
                _editLoras.value = EditLoraCatalog(files, loading = true, server = server)

                for (batch in files.chunked(4)) {
                    val enriched = withContext(Dispatchers.IO) {
                        batch.map { file -> async { file.copy(metadata = client.loraMetadata(file.name)) } }.awaitAll()
                    }.associateBy { it.name }
                    _editLoras.value = _editLoras.value.copy(files = _editLoras.value.files.map { enriched[it.name] ?: it })
                }
                _editLoras.value = _editLoras.value.copy(loading = false)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _editLoras.value = _editLoras.value.copy(loading = false, error = true)
            }
        }
}
    }

    fun setEditUserLora(name: String, confirmedUnknown: Boolean = false) {
        if (name.isNotBlank()) {
            val file = _editLoras.value.files.firstOrNull { it.name == name } ?: return
            when (file.compatibility(_edit.value.motor)) {
                LoraCompatibility.MATCH -> Unit
                LoraCompatibility.UNKNOWN -> if (!confirmedUnknown) return
                else -> return
            }
        }
        updateEdit {
            val puvodni = it.selectedLora.name
            it.withLora(it.selectedLora.copy(name = name)).copy(
                prompt = cz.promptlab.h3video.data.LoraTrigger.dosad(
                    it.prompt, spoustec(puvodni), spoustec(name),
                ),
            )
        }
    }

    fun setEditUserLoraStrength(value: Float) {
        if (value.isFinite()) updateEdit { it.withLora(it.selectedLora.copy(strength = value.coerceIn(0f, 2f))) }
    }

    private fun spoustec(name: String): String? =
        cz.promptlab.h3video.data.LoraTrigger.prosoubor(
            _editLoras.value.files.firstOrNull { it.name == name }
        )

    fun setImageLora(slot: Int, name: String, confirmedUnknown: Boolean = false) {
        if (slot !in 0..1) return
        update { p ->

            val model = cz.promptlab.h3video.comfy.T2iModel.zId(p.obrazovyBeh().zimageModel)
            if (name.isNotBlank()) {
                val file = _editLoras.value.files.firstOrNull { it.name == name } ?: return@update p
                val compatibility = ImageLoras.compatibility(model, file)
                if (compatibility != LoraCompatibility.MATCH &&
                    !(compatibility == LoraCompatibility.UNKNOWN && confirmedUnknown)) return@update p
            }
            val selected = ImageLoras.selected(p.obrazovyBeh())
            val choices = MutableList(2) { selected.getOrElse(it) { EditLora() } }
            val puvodni = choices[slot].name
            choices[slot] = choices[slot].copy(name = name)
            if (name.isNotBlank() && choices[1 - slot].name == name) choices[1 - slot] = EditLora()
            p.copy(
                imageLoras = p.imageLoras + (model.id to choices),

                prompt = if (p.mode == Mode.SBLIST) p.prompt else cz.promptlab.h3video.data.LoraTrigger.dosad(
                    p.prompt, spoustec(puvodni), spoustec(name),
                ),
            )
        }
    }

    fun setImageLoraStrength(slot: Int, value: Float) {
        if (slot !in 0..1 || !value.isFinite()) return
        update { p ->
            val q = p.obrazovyBeh()
            val selected = ImageLoras.selected(q)
            val choices = MutableList(2) { selected.getOrElse(it) { EditLora() } }
            choices[slot] = choices[slot].copy(strength = value.coerceIn(0f, 2f))
            p.copy(imageLoras = p.imageLoras + (cz.promptlab.h3video.comfy.T2iModel.zId(q.zimageModel).id to choices))
        }
    }

    fun pickEditImage(druh: String, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val refIndex = when {
                druh == "person" -> 0
                druh.startsWith("reference") -> druh.removePrefix("reference").toIntOrNull()?.minus(2)
                else -> null
            }
            val target = if (refIndex != null) editStore.newReferenceFile() else editStore.imageFile(druh)
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            updateEdit {
                if (refIndex != null) {
                    val refs = it.references.toMutableList()
                    if (refIndex !in 0..refs.size || refIndex >= cz.promptlab.h3video.data.ImageEditScene.MAX_QWEN21_REFERENCES) {
                        target.delete()
                        it
                    } else {
                        val old = refs.getOrNull(refIndex)?.file
                        val item = cz.promptlab.h3video.data.EditReference(target, thumb)
                        if (refIndex == refs.size) refs += item else refs[refIndex] = item
                        if (old != null && old != target) runCatching { old.delete() }
                        it.withReferences(refs)
                    }
                } else it.copy(source = target, thumb = thumb)
            }
        }
    }

    fun posliDoUpravy(item: VideoItem) {
        viewModelScope.launch {
            val zdroj = item.file(getApplication())
            val target = editStore.imageFile("source")
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), Uri.fromFile(zdroj), target)
            } ?: return@launch

            updateEdit { it.copy(source = target, thumb = thumb, motor = cz.promptlab.h3video.data.EditMotor.QWEN21) }
            setMode(Mode.EDIT)
            selectTab(Tab.CREATE)
        }
    }

    fun pridejFotkuKObrazku(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = editStore.imageFile("source")
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            val model = cz.promptlab.h3video.comfy.T2iModel.zId(_params.value.zimageModel)
            val jeH3 = model == cz.promptlab.h3video.comfy.T2iModel.H3IMAGE
            val zadani = if (jeH3) _h3image.value.prompt else _params.value.prompt
            val stejnyMotor = cz.promptlab.h3video.data.EditMotor.entries.firstOrNull { m -> m.name == model.name }

            val lora = if (stejnyMotor == null) null
                else if (jeH3) cz.promptlab.h3video.data.H3ImageLoras.aktivni(_h3image.value.loras).firstOrNull()
                else cz.promptlab.h3video.data.ImageLoras.selected(_params.value).firstOrNull()
            updateEdit {
                it.zTextuSFotkou(target, thumb, stejnyMotor ?: cz.promptlab.h3video.data.EditMotor.QWEN21, zadani, lora)
            }
            setMode(Mode.EDIT)
        }
    }

    fun pridejPostavuKObrazku(p: cz.promptlab.h3video.data.PostavaKnihovny) {
        val zdroj = (p.cela() ?: p.hlavniTvar)?.let { souborPostavy(p.id, it.soubor) }?.takeIf { it.isFile }
        if (zdroj == null) {
            android.widget.Toast.makeText(getApplication(), t("Postava nemá fotku."), android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (_params.value.mode != Mode.EDIT) { pridejFotkuKObrazku(Uri.fromFile(zdroj)); return }
        viewModelScope.launch {
            val ted = _edit.value
            val target = if (ted.source == null) editStore.imageFile("source") else editStore.newReferenceFile()
            val thumb = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), Uri.fromFile(zdroj), target) } ?: return@launch
            var plno = false
            updateEdit { s -> s.sFotkouPostavy(target, thumb) ?: s.also { plno = true } }
            if (plno) {
                runCatching { target.delete() }
                android.widget.Toast.makeText(getApplication(), t("Víc předloh tenhle model nebere."), android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun clearEditImage(druh: String) {
        updateEdit {
            val refIndex = when {
                druh == "person" -> 0
                druh.startsWith("reference") -> druh.removePrefix("reference").toIntOrNull()?.minus(2)
                else -> null
            }
            if (refIndex != null) {
                val refs = it.references.toMutableList()
                refs.getOrNull(refIndex)?.file?.let { file -> runCatching { file.delete() } }
                if (refIndex in refs.indices) refs.removeAt(refIndex)
                it.withReferences(refs)
            } else {
                it.source?.let { file -> runCatching { file.delete() } }
                it.copy(source = null, thumb = null)
            }
        }
    }

    private val musicStore = MusicStore(app)

    private val _music = MutableStateFlow(MusicScene())
    val music: StateFlow<MusicScene> = _music.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { musicStore.load() }
            if (restored != MusicScene()) _music.value = restored
        }
    }

    private fun updateMusic(block: (MusicScene) -> MusicScene) {
        val next = block(_music.value)
        _music.value = next
        musicStore.save(next)
    }

    private val danceStore = cz.promptlab.h3video.data.DanceStore(app)

    private val _dance = MutableStateFlow(cz.promptlab.h3video.data.DanceScene())
    val dance: StateFlow<cz.promptlab.h3video.data.DanceScene> = _dance.asStateFlow()

    init {
        viewModelScope.launch {
            val obnovene = withContext(Dispatchers.IO) { danceStore.load() }
            if (obnovene == cz.promptlab.h3video.data.DanceScene()) return@launch

            val nahled = obnovene.fotka?.let {
                withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(it) }
            }
            _dance.value = obnovene.copy(nahled = nahled)
        }
    }

    private fun updateDance(block: (cz.promptlab.h3video.data.DanceScene) -> cz.promptlab.h3video.data.DanceScene) {
        val next = block(_dance.value)
        _dance.value = next
        danceStore.save(next)
    }

    fun setDanceKvalita(v: cz.promptlab.h3video.data.DanceKvalita) = updateDance { it.copy(kvalita = v) }
    fun setDanceStyl(v: cz.promptlab.h3video.data.DanceStyl) = updateDance { it.copy(styl = v) }
    fun setDanceRozsah(v: cz.promptlab.h3video.data.DanceRozsah) = updateDance { it.copy(rozsah = v) }
    fun setDancePopis(v: String) = updateDance { it.copy(popis = v) }
    fun setDanceSekundy(v: Int) = updateDance {
        it.copy(sekundy = v.coerceIn(
            cz.promptlab.h3video.data.DanceScene.DELKY.first(),
            cz.promptlab.h3video.data.DanceScene.DELKY.last(),
        ))
    }

    fun pickDanceFotku(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = danceStore.fotkaFile()
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateDance { it.copy(fotka = cil, nahled = nahled) }
        }
    }

    fun clearDanceFotku() = updateDance {
        it.fotka?.let { f -> runCatching { f.delete() } }
        it.copy(fotka = null, nahled = null)
    }

    private val _danceHudbaChyba = MutableStateFlow<String?>(null)
    val danceHudbaChyba: StateFlow<String?> = _danceHudbaChyba.asStateFlow()

    fun pickDanceHudbu(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val soubor = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val jmeno = nazevSouboru(uri) ?: "hudba.mp3"

                    val tmp = java.io.File(app.filesDir, "dance_novy" + System.nanoTime() + "_" + bezpecnyNazev(jmeno))
                    app.contentResolver.openInputStream(uri)!!
                        .use { vstup -> tmp.outputStream().use { vstup.copyTo(it) } }
                    if (tmp.length() > 0) tmp else { tmp.delete(); null }
                }.getOrNull()
            } ?: run {
                _danceHudbaChyba.value = t("Hudbu se nepodařilo načíst. Zkus jiný soubor.")
                return@launch
            }
            val sekund = withContext(Dispatchers.IO) { delkaZvuku(soubor) }
            if (sekund <= 0f) {
                soubor.delete()
                _danceHudbaChyba.value =
                    t("Z toho souboru nejde přečíst délka zvuku. Zkus MP3 nebo WAV.")
                return@launch
            }
            val hotova = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val cil = java.io.File(app.filesDir, "dance_hudba_" + soubor.name.removePrefix("dance_novy").substringAfter('_'))
                cz.promptlab.h3video.data.NovySoubor.nahrad(soubor, cil, app.filesDir.listFiles().orEmpty().filter { it.name.startsWith("dance_hudba_") })
            }
            if (hotova == null) {
                _danceHudbaChyba.value = t("Hudbu se nepodařilo načíst. Zkus jiný soubor.")
                return@launch
            }
            _danceHudbaChyba.value = null
            updateDance { it.copy(hudba = hotova, hudbaSekund = sekund) }
        }
    }

    fun clearDanceHudbu() = updateDance {
        it.hudba?.let { f -> runCatching { f.delete() } }
        it.copy(hudba = null, hudbaSekund = 0f)
    }

    private val animateStore = cz.promptlab.h3video.data.AnimateStore(app)

    private val _animate = MutableStateFlow(cz.promptlab.h3video.data.AnimateScene())
    val animate: StateFlow<cz.promptlab.h3video.data.AnimateScene> = _animate.asStateFlow()

    private val _animateVideoChyba = MutableStateFlow<String?>(null)
    val animateVideoChyba: StateFlow<String?> = _animateVideoChyba.asStateFlow()

    init {
        viewModelScope.launch {
            val obnovene = withContext(Dispatchers.IO) { animateStore.load() }
            if (obnovene == cz.promptlab.h3video.data.AnimateScene()) return@launch
            val nahled = obnovene.fotka?.let {
                withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(it) }
            }
            _animate.value = obnovene.copy(nahled = nahled)
        }
    }

    private fun updateAnimate(block: (cz.promptlab.h3video.data.AnimateScene) -> cz.promptlab.h3video.data.AnimateScene) {
        val next = block(_animate.value)
        _animate.value = next
        animateStore.save(next)
    }

    fun setAnimatePostava(v: String) = updateAnimate { it.copy(postava = v) }
    fun setAnimateProstredi(v: String) = updateAnimate { it.copy(prostredi = v) }
    fun setAnimatePohyb(v: String) = updateAnimate { it.copy(pohyb = v) }

    fun pickAnimateFotku(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = animateStore.fotkaFile()
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateAnimate { it.copy(fotka = cil, nahled = nahled) }
        }
    }

    fun clearAnimateFotku() = updateAnimate {
        it.fotka?.let { f -> runCatching { f.delete() } }
        it.copy(fotka = null, nahled = null)
    }

    fun pickAnimateVideo(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val soubor = importMedia(uri, "animate_video") ?: run {
                _animateVideoChyba.value = t("Video se nepodařilo načíst. Zkus jiný soubor.")
                return@launch
            }
            val info = withContext(Dispatchers.IO) { infoVidea(soubor) }
            if (info == null) {
                soubor.delete()
                _animateVideoChyba.value = t("Z toho souboru nejde přečíst video. Zkus MP4.")
                return@launch
            }
            _animateVideoChyba.value = null
            updateAnimate {
                it.copy(
                    video = soubor, videoSekund = info.sekund, videoSnimku = info.snimku,
                    naVysku = info.vyska >= info.sirka,
                )
            }
        }
    }

    fun clearAnimateVideo() = updateAnimate {
        it.video?.let { f -> runCatching { f.delete() } }
        it.copy(video = null, videoSekund = 0f, videoSnimku = 0)
    }

    private class InfoVidea(val sirka: Int, val vyska: Int, val sekund: Float, val snimku: Int, val zvuk: Boolean = true)

    private fun infoVidea(file: java.io.File): InfoVidea? = runCatching {
        val (w, h) = ImageUtils.rozmeryVidea(file) ?: return null
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            fun cislo(klic: Int) = mmr.extractMetadata(klic)?.toLongOrNull() ?: 0L
            val ms = cislo(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            val snimku = cislo(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
            val zvuk = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            InfoVidea(w, h, ms / 1000f, snimku.toInt(), zvuk)
        } finally {

            runCatching { mmr.release() }
        }
    }.getOrNull()

    private val videoKartyStore = cz.promptlab.h3video.data.VideoKartyStore(app)

    private val _uprava = MutableStateFlow(cz.promptlab.h3video.data.UpravaScene())
    val uprava: StateFlow<cz.promptlab.h3video.data.UpravaScene> = _uprava.asStateFlow()

    private val _vylepseni = MutableStateFlow(cz.promptlab.h3video.data.VylepseniScene())
    val vylepseni: StateFlow<cz.promptlab.h3video.data.VylepseniScene> = _vylepseni.asStateFlow()

    private val _pohyb = MutableStateFlow(videoKartyStore.loadPohyb())
    val pohyb: StateFlow<cz.promptlab.h3video.data.PohybRezim> = _pohyb.asStateFlow()

    private val _previs = MutableStateFlow(cz.promptlab.h3video.data.PrevisScene())
    val previs: StateFlow<cz.promptlab.h3video.data.PrevisScene> = _previs.asStateFlow()

    private val _videoKartyChyba = MutableStateFlow<String?>(null)
    val videoKartyChyba: StateFlow<String?> = _videoKartyChyba.asStateFlow()

    init {
        viewModelScope.launch {
            val u = withContext(Dispatchers.IO) {
                videoKartyStore.loadUprava().let { s ->
                    s.copy(
                        refs = s.refs.map { slot ->
                            slot.copy(thumb = slot.image?.let { ImageUtils.loadFileThumb(it) })
                        },
                        postavaNahled = s.postava?.let { ImageUtils.loadFileThumb(it) },
                        zadaniReferenceNahled = s.zadaniReference?.let { ImageUtils.loadFileThumb(it) },
                    )
                }
            }
            _uprava.value = u
            _vylepseni.value = withContext(Dispatchers.IO) { videoKartyStore.loadVylepseni() }
            _previs.value = withContext(Dispatchers.IO) {
                videoKartyStore.loadPrevis().let { s ->

                    s.copy(postavy = s.postavy.map { p -> p.copy(nahled = p.fotka?.takeIf { it.isFile }?.let { ImageUtils.loadFileThumb(it) }) })
                }
            }
        }
    }

    private val _previsHloubka = MutableStateFlow<List<android.graphics.Bitmap>?>(null)
    val previsHloubka: StateFlow<List<android.graphics.Bitmap>?> = _previsHloubka.asStateFlow()
    private val _previsHloubkaBezi = MutableStateFlow(false)
    val previsHloubkaBezi: StateFlow<Boolean> = _previsHloubkaBezi.asStateFlow()
    private val _previsHloubkaChyba = MutableStateFlow<String?>(null)
    val previsHloubkaChyba: StateFlow<String?> = _previsHloubkaChyba.asStateFlow()

    private val historiePrevis = ArrayDeque<cz.promptlab.h3video.data.PrevisScene>()
    private val znovuPrevis = ArrayDeque<cz.promptlab.h3video.data.PrevisScene>()
    private val _previsZpet = MutableStateFlow(false to false)

    val previsZpet: StateFlow<Pair<Boolean, Boolean>> = _previsZpet.asStateFlow()

    private fun obnovZpet() { _previsZpet.value = historiePrevis.isNotEmpty() to znovuPrevis.isNotEmpty() }

    fun previsZacniUpravu() {
        historiePrevis.addLast(_previs.value)
        while (historiePrevis.size > 50) historiePrevis.removeFirst()
        znovuPrevis.clear()
        obnovZpet()
    }

    fun previsZpet() {
        val p = historiePrevis.removeLastOrNull() ?: return
        znovuPrevis.addLast(_previs.value)
        _previs.value = p
        videoKartyStore.savePrevis(p)
        _previsHloubka.value = null
        obnovZpet()
    }

    fun previsZnovu() {
        val p = znovuPrevis.removeLastOrNull() ?: return
        historiePrevis.addLast(_previs.value)
        _previs.value = p
        videoKartyStore.savePrevis(p)
        _previsHloubka.value = null
        obnovZpet()
    }

    private fun updatePrevis(block: (cz.promptlab.h3video.data.PrevisScene) -> cz.promptlab.h3video.data.PrevisScene) {
        previsZacniUpravu()
        prubeznePrevis(block)
    }

    private fun prubeznePrevis(block: (cz.promptlab.h3video.data.PrevisScene) -> cz.promptlab.h3video.data.PrevisScene) {
        val next = block(_previs.value)
        _previs.value = next
        videoKartyStore.savePrevis(next)
        _previsHloubka.value = null
    }

    private fun srovnej(s: cz.promptlab.h3video.data.PrevisScene) =
        s.copy(kamera = cz.promptlab.h3video.data.PrevisCas.srovnejKameru(s))

    private fun updatePostavu(i: Int, srovnat: Boolean = false, block: (cz.promptlab.h3video.data.PrevisPostava) -> cz.promptlab.h3video.data.PrevisPostava) =
        updatePrevis { s ->
            if (i !in s.postavy.indices) s
            else s.copy(postavy = s.postavy.mapIndexed { j, p -> if (j == i) block(p) else p }).let { if (srovnat) srovnej(it) else it }
        }

    fun pouzijPrevisSablonu(sab: cz.promptlab.h3video.data.PrevisSablona) =
        updatePrevis { cz.promptlab.h3video.beh.PredkrokyRezie.sablona(it, sab) }

    fun setPrevisSada(v: cz.promptlab.h3video.data.PrevisSada) =
        updatePrevis { cz.promptlab.h3video.beh.PredkrokyRezie.sada(it, v) }

    fun setPrevisSekundy(v: Float) = updatePrevis {
        it.copy(sekundy = v.coerceIn(cz.promptlab.h3video.data.PrevisScene.MIN_S, cz.promptlab.h3video.data.PrevisScene.MAX_S))
    }
    fun setPrevisNaVysku(v: Boolean) = updatePrevis { srovnej(it.copy(naVysku = v)) }
    fun setPrevisPopis(v: String) = prubeznePrevis { it.copy(popis = v) }
    fun setPrevisRychle(v: Boolean) = updatePrevis { it.copy(rychle = v) }

    fun setPrevisAkce(i: Int, v: cz.promptlab.h3video.data.PrevisAkce) = updatePostavu(i) {
        when {
            !v.hybeSe -> it.copy(akce = v, cilX = it.startX, cilY = it.startY)
            !it.hybeSe -> {
                val (x, y) = _previs.value.sada.omez(it.startX + 2.5f, it.startY)
                it.copy(akce = v, cilX = x, cilY = y)
            }
            else -> it.copy(akce = v)
        }
    }
    fun setPrevisVyska(i: Int, v: cz.promptlab.h3video.data.PrevisVyska) = updatePostavu(i, srovnat = true) { it.copy(vyska = v) }
    fun setPrevisDivaSe(i: Int, v: Int) = updatePostavu(i) { it.copy(divaSe = v) }

    fun posunPrevisStart(i: Int, x: Float, y: Float) = prubeznePrevis { s ->
        if (i !in s.postavy.indices) return@prubeznePrevis s
        val (ox, oy) = s.sada.omez(x, y)
        s.copy(postavy = s.postavy.mapIndexed { j, p ->
            if (j != i) p else if (p.hybeSe) p.copy(startX = ox, startY = oy) else p.copy(startX = ox, startY = oy, cilX = ox, cilY = oy)
        })
    }

    fun posunPrevisCil(i: Int, x: Float, y: Float) = prubeznePrevis { s ->
        if (i !in s.postavy.indices) return@prubeznePrevis s
        val (ox, oy) = s.sada.omez(x, y)
        s.copy(postavy = s.postavy.mapIndexed { j, p -> if (j == i) p.copy(cilX = ox, cilY = oy) else p })
    }

    fun posunPrevisKameru(x: Float, y: Float) = prubeznePrevis { s ->
        val (ox, oy) = s.sada.omez(x, y)
        s.copy(kamera = s.kamera.copy(x = ox, y = oy))
    }

    fun posunPrevisKus(id: Int, x: Float, y: Float) = prubeznePrevis { s ->
        s.copy(kusy = s.kusy.map { if (it.id == id) it.copy(x = x, y = y) else it })
    }

    fun otocPrevisKus(id: Int, o: Float) = updatePrevis { s ->
        s.copy(kusy = s.kusy.map { if (it.id == id) it.copy(rot = ((it.rot + o) % 360f + 360f) % 360f) else it })
    }

    fun smazPrevisKus(id: Int) = updatePrevis { s -> s.copy(kusy = s.kusy.filterNot { it.id == id }) }

    fun odeberPrevisPostavu(i: Int) = updatePrevis { s ->
        if (i !in s.postavy.indices) return@updatePrevis s
        val zbyle = s.postavy.filterIndexed { j, _ -> j != i }.map { p ->
            p.copy(divaSe = when { p.divaSe == i -> -1; p.divaSe > i -> p.divaSe - 1; else -> p.divaSe })
        }
        val k = s.kamera
        val na = when { k.na == i -> 0; k.na > i -> k.na - 1; else -> k.na }
        val zaber = if (k.zaber == cz.promptlab.h3video.data.PrevisZaber.PRES_RAMENO && zbyle.size < 2)
            cz.promptlab.h3video.data.PrevisZaber.POLOCELEK else k.zaber
        srovnej(s.copy(postavy = zbyle, kamera = k.copy(na = if (zbyle.isEmpty()) 0 else na.coerceAtMost(zbyle.lastIndex), zaber = zaber)))
    }

    fun pridejPrevisPostavu(p: cz.promptlab.h3video.data.PostavaKnihovny?, i: Int? = null, poPridani: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val tvar = p?.hlavniTvar?.let { souborPostavy(p.id, it.soubor) }
            val zdroj = p?.cela()?.let { souborPostavy(p.id, it.soubor) } ?: tvar
            val cilIndex = i ?: _previs.value.postavy.size
            val cela = withContext(Dispatchers.IO) {
                zdroj?.takeIf { it.isFile }?.let { z ->
                    val c = videoKartyStore.previsFotka(cilIndex)
                    runCatching { z.copyTo(c, overwrite = true); c }.getOrNull()
                }
            }
            val nahled = withContext(Dispatchers.IO) { tvar?.takeIf { it.isFile }?.let { ImageUtils.loadFileThumb(it) } }
            val vzhled = p?.let { k ->
                val kp = cz.promptlab.h3video.data.KnihovnaPostav
                kp.anglicky(k, k.vzhled.trim()) ?: ""
            }.orEmpty()
            var pridana: Int? = null
            updatePrevis { s ->
                fun podoba(x: cz.promptlab.h3video.data.PrevisPostava) = if (p == null) x else
                    x.copy(fotka = cela, nahled = nahled, jmeno = p.jmeno, knihovnaId = p.id, vzhledEn = vzhled)
                if (i != null && i in s.postavy.indices) {
                    pridana = i
                    s.copy(postavy = s.postavy.mapIndexed { j, x -> if (j == i) podoba(x) else x })
                } else if (s.canAddPostava) {
                    pridana = s.postavy.size
                    val c = cz.promptlab.h3video.data.PrevisCas(s).kamera(0f)
                    val dx = c.tx - c.x; val dy = c.ty - c.y
                    val d = kotlin.math.hypot(dx, dy).coerceAtLeast(0.01f)
                    val posun = 0.7f * s.postavy.size
                    val (x, y) = s.sada.omez(c.x + dx / d * 1.8f + dy / d * posun, c.y + dy / d * 1.8f - dx / d * posun)
                    s.copy(postavy = s.postavy + podoba(cz.promptlab.h3video.data.PrevisPostava(x, y, x, y, cz.promptlab.h3video.data.PrevisAkce.STOJI)))
                } else s
            }
            pridana?.let(poPridani)
        }
    }

    fun pickPrevisFotka(i: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = videoKartyStore.previsFotka(i)
            val nahled = withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, cil) } ?: return@launch
            updatePostavu(i) { it.zGalerie(cil, nahled) }
        }
    }

    fun clearPrevisFotka(i: Int) = updatePostavu(i) { it.copy(fotka = null, nahled = null, jmeno = "", knihovnaId = "", vzhledEn = "") }

    fun setPrevisZaber(v: cz.promptlab.h3video.data.PrevisZaber) = updatePrevis { srovnej(it.copy(kamera = it.kamera.copy(zaber = v))) }
    fun setPrevisNa(v: Int) = updatePrevis { srovnej(it.copy(kamera = it.kamera.copy(na = v))) }
    fun setPrevisObjektiv(v: Int) = updatePrevis { srovnej(it.copy(kamera = it.kamera.copy(ohnisko = v))) }
    fun setPrevisVyskaKamery(v: cz.promptlab.h3video.data.PrevisVyskaKamery) = updatePrevis { it.copy(kamera = it.kamera.copy(vyska = v)) }
    fun setPrevisPohyb(v: cz.promptlab.h3video.data.PrevisPohyb) = updatePrevis {
        val mira = when (v) {
            cz.promptlab.h3video.data.PrevisPohyb.JIZDA -> if (it.kamera.mira in -1f..1f && it.kamera.mira != 0f) it.kamera.mira else 0.5f
            else -> it.kamera.mira.coerceIn(0.1f, 1f)
        }
        it.copy(kamera = it.kamera.copy(pohyb = v, mira = mira))
    }
    fun setPrevisMira(v: Float) = prubeznePrevis { it.copy(kamera = it.kamera.copy(mira = v)) }

    fun nactiPrevisHloubku() {
        if (_previsHloubkaBezi.value) return

        if (GenerationEngine.isRunning) {
            _previsHloubkaChyba.value = t("Teď se generuje – náhled půjde, až běh skončí.")
            return
        }
        val scena = _previs.value
        _previsHloubkaBezi.value = true
        _previsHloubkaChyba.value = null
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                runCatching {
                    val c = ComfyClient(settings.serverUrl)
                    zajistiComfy(c)
                    if (c.objectInfo(cz.promptlab.h3video.comfy.H3ControlNetBuilder.PREVIS_CLASS) == null)
                        throw ComfyException("previs", t("Na serveru chybí balík ComfyUI-PocketPrevis – nainstaluj ho v ComfyUI a restartuj server."))
                    val wf = cz.promptlab.h3video.comfy.H3ControlNetBuilder.buildPrevisNahled(scena)
                    val pid = java.util.UUID.randomUUID().toString()
                    c.queuePrompt(wf, cz.promptlab.h3video.comfy.UlohyPocitace.noveIdKlienta(), pid)
                    var vystupy: org.json.JSONObject? = null
                    val konec = System.currentTimeMillis() + 3 * 60_000L
                    try {
                        while (vystupy == null && System.currentTimeMillis() < konec) {
                            kotlinx.coroutines.delay(1000)
                            val h = c.history(pid) ?: continue
                            val st = h.optJSONObject("status")
                            if (st?.optString("status_str") == "error") throw ComfyException("previs", t("Náhled se nepodařilo vykreslit."))
                            if (st == null || st.optBoolean("completed", true)) vystupy = h.optJSONObject("outputs") ?: org.json.JSONObject()
                        }
                    } finally {

                        if (vystupy == null) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                            runCatching { c.deleteFromQueue(pid) }
                        }
                    }
                    val obrazky = vystupy?.optJSONObject(cz.promptlab.h3video.comfy.H3ControlNetBuilder.N_NAHLED_ULOZ)?.optJSONArray("images")
                        ?: throw ComfyException("previs", t("Náhled se nepodařilo vykreslit."))
                    val dir = java.io.File(getApplication<Application>().cacheDir, "previs_nahled").apply { mkdirs() }
                    (0 until obrazky.length()).mapNotNull { n ->
                        val img = obrazky.getJSONObject(n)
                        val f = java.io.File(dir, "h_$n.png")
                        c.download(c.viewUrl(img.getString("filename"), img.optString("subfolder"), img.optString("type", "output")), f) { _, _ -> }
                        android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                    }
                }
            }
            _previsHloubkaBezi.value = false
            vysledek.onSuccess { if (_previs.value == scena) _previsHloubka.value = it }
                .onFailure { e -> _previsHloubkaChyba.value = (e as? ComfyException)?.userMessage ?: e.message }
        }
    }

    private fun updateUprava(block: (cz.promptlab.h3video.data.UpravaScene) -> cz.promptlab.h3video.data.UpravaScene) {
        val next = block(_uprava.value)
        _uprava.value = next
        videoKartyStore.saveUprava(next)
    }

    private fun updateVylepseni(block: (cz.promptlab.h3video.data.VylepseniScene) -> cz.promptlab.h3video.data.VylepseniScene) {
        val next = block(_vylepseni.value)
        _vylepseni.value = next
        videoKartyStore.saveVylepseni(next)
    }

    fun setPohybRezim(r: cz.promptlab.h3video.data.PohybRezim) {
        _pohyb.value = r
        videoKartyStore.savePohyb(r)
    }

    fun setUpravaRezim(r: cz.promptlab.h3video.data.UpravaRezim) = updateUprava { it.copy(rezim = r) }
    fun setUpravaPopis(v: String) = updateUprava { it.copy(popis = v) }
    fun setUpravaMaskTarget(v: String) = updateUprava { it.copy(maskTarget = v) }
    fun setUpravaMaskObjects(v: Int) = updateUprava { it.copy(maskObjects = v.coerceIn(1, 3)) }
    fun setUpravaSekundy(v: Float) = updateUprava { it.copy(sekundy = v.coerceIn(2f, 15f)) }
    fun setUpravaKoho(v: String) = updateUprava { it.copy(kohoVymenit = v) }
    fun setUpravaMotorPostavy(v: cz.promptlab.h3video.data.PostavaMotor) = updateUprava { it.copy(motorPostavy = v) }
    fun setUpravaPredlohaDruh(v: cz.promptlab.h3video.data.PredlohaDruh) = updateUprava { it.copy(predlohaDruh = v) }
    fun setUpravaPredlohaRychle(v: Boolean) = updateUprava { it.copy(predlohaRychle = v) }
    fun setUpravaZadaniRychle(v: Boolean) = updateUprava { it.copy(zadaniRychle = v) }
    fun setUpravaPostavaUsek(od: Float, doS: Float) = updateUprava { it.copy(postavaOd = od, postavaDo = doS) }

    fun setUpravaRychlost(v: Float) = updateUprava {
        it.copy(rychlost = Math.round(v.coerceIn(
            cz.promptlab.h3video.data.UpravaScene.RYCHLOST_MIN, cz.promptlab.h3video.data.UpravaScene.RYCHLOST_MAX) * 10f) / 10f)
    }

    fun setUpravaRychlostCast(v: Boolean) = updateUprava { s ->
        if (v && s.videoSekund > 0f && (s.rychlostDo <= 0f || s.rychlostDo > s.videoSekund || s.rychlostOd >= s.rychlostDo))
            s.copy(rychlostCast = true, rychlostOd = Math.round(s.videoSekund * 2.5f) / 10f, rychlostDo = Math.round(s.videoSekund * 7.5f) / 10f)
        else s.copy(rychlostCast = v)
    }
    fun setUpravaRychlostUsek(od: Float, doS: Float) = updateUprava { it.copy(rychlostOd = od, rychlostDo = doS) }

    private val _rychlostDostupna = MutableStateFlow<Boolean?>(null)
    val rychlostDostupna: StateFlow<Boolean?> = _rychlostDostupna.asStateFlow()

    fun overRychlostPohybu() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                _rychlostDostupna.value =
                    ComfyClient(settings.serverUrl).objectInfo(cz.promptlab.h3video.comfy.RychlostBuilder.CLASS) != null
            }
        }
    }

    fun setUpravaPredlohaSekundy(v: Float) = updateUprava {
        it.copy(predlohaSekundy = v.coerceIn(cz.promptlab.h3video.data.UpravaScene.PREDLOHA_MIN_S, it.predlohaMax))
    }

    private val _hlasNacita = MutableStateFlow<String?>(null)
    val hlasNacita: StateFlow<String?> = _hlasNacita.asStateFlow()
    private val _hlasChyba = MutableStateFlow<String?>(null)
    val hlasChyba: StateFlow<String?> = _hlasChyba.asStateFlow()
    private var hlasJob: kotlinx.coroutines.Job? = null

    fun setUpravaHlas(v: cz.promptlab.h3video.higgs.Voice) {

        hlasJob?.cancel()
        _hlasChyba.value = null
        _hlasNacita.value = v.name
        hlasJob = viewModelScope.launch {

            val cil = runCatching {
                val wav = videoKartyStore.hlasVzorekFile("wav")
                withContext(Dispatchers.IO) { higgsLauncher().reference(v.id, wav) } ?: run {
                    val ukazka = ukazkaHlasu(v.id)
                    if (ukazka == null || !ukazka.isFile || ukazka.length() == 0L) null
                    else videoKartyStore.hlasVzorekFile(ukazka.extension.ifBlank { "wav" }).also { f ->
                        withContext(Dispatchers.IO) { ukazka.copyTo(f, overwrite = true) }
                    }
                }
            }.getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; null }
            _hlasNacita.value = null
            if (cil == null) {
                _hlasChyba.value = t("Ukázku hlasu se nepodařilo stáhnout.")
                return@launch
            }
            updateUprava { s ->

                if (!GenerationEngine.isRunning) s.hlasVzorek?.takeIf { it != cil }?.let { f -> runCatching { f.delete() } }
                s.copy(hlasId = v.id, hlasNazev = v.name, hlasVzorek = cil)
            }
        }
    }

    fun pickUpravaPostava(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = videoKartyStore.postavaFile()
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateUprava { it.copy(postava = cil, postavaNahled = nahled) }
        }
    }

    fun clearUpravaPostava() = updateUprava {
        it.postava?.let { f -> runCatching { f.delete() } }
        it.copy(postava = null, postavaNahled = null)
    }

    fun pickUpravaReference(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = videoKartyStore.zadaniReferenceFile()
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateUprava { it.copy(zadaniReference = cil, zadaniReferenceNahled = nahled) }
        }
    }

    fun clearUpravaReference() = updateUprava {
        it.zadaniReference?.let { f -> runCatching { f.delete() } }
        it.copy(zadaniReference = null, zadaniReferenceNahled = null)
    }

    fun setVylepseniRezim(r: cz.promptlab.h3video.data.VylepseniRezim) = updateVylepseni { it.copy(rezim = r) }
    fun setVylepseniUpscaler(v: Upscaler) = updateVylepseni { it.copy(upscaler = v) }
    fun setVylepseniRozliseni(v: Int) = updateVylepseni { it.copy(upscaleResolution = v.coerceIn(720, 2160)) }
    fun setVylepseniNasobekRtx(v: Int) = updateVylepseni { it.copy(upscaleMultiplier = v.coerceIn(2, 4)) }
    fun setVylepseniNasobek(v: Int) = updateVylepseni { it.copy(nasobek = v) }
    fun setVylepseniZpomalit(v: Boolean) = updateVylepseni { it.copy(zpomalit = v) }

    private suspend fun sNovymVideem(f: File): (cz.promptlab.h3video.data.UpravaScene) -> cz.promptlab.h3video.data.UpravaScene {
        val info = withContext(Dispatchers.IO) { infoVidea(f) }
        val sekund = info?.sekund?.takeIf { it > 0f } ?: withContext(Dispatchers.IO) { delkaVidea(f) } ?: 0f
        return { s ->
            s.copy(
                video = f,
                naVysku = info?.let { it.vyska >= it.sirka } ?: true,
                videoSekund = sekund,

                postavaOd = 0f, postavaDo = 0f,
                rychlostCast = false, rychlostOd = 0f, rychlostDo = 0f,
                videoSirka = info?.sirka ?: 0,
                videoVyska = info?.vyska ?: 0,
                videoSnimku = info?.snimku ?: 0,
                videoMaZvuk = info?.zvuk ?: true,
            )
        }
    }

    private suspend fun videoDoKarty(uri: Uri, jmeno: String): File? {

        val f = drzNazivu("video") { importMedia(uri, jmeno) }
        val cte = f != null && withContext(Dispatchers.IO) { ImageUtils.rozmeryVidea(f) } != null
        if (!cte) {
            f?.delete()
            _videoKartyChyba.value = t("Z toho souboru nejde přečíst video. Zkus MP4.")
            return null
        }
        _videoKartyChyba.value = null
        return f
    }

    fun pickUpravaVideo(uri: Uri?, zachovatUsek: Boolean = false) {
        if (uri == null) return
        viewModelScope.launch {
            val f = videoDoKarty(uri, "uprava_video") ?: return@launch
            val zmena = sNovymVideem(f)
            updateUprava { s -> if (zachovatUsek) zmena(s).sUsekyZ(s) else zmena(s) }
        }
    }

    fun clearUpravaVideo() = updateUprava { s ->
        s.video?.takeIf { it.name.startsWith("uprava_video") }?.let { runCatching { it.delete() } }
        _videoKartyChyba.value = null
        s.bezVidea()
    }

    fun pickVylepseniVideo(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val f = videoDoKarty(uri, "vylepseni_video") ?: return@launch
            nastavVylepseniVideo(f, null)
        }
    }

    private suspend fun nastavVylepseniVideo(
        f: File, rezim: cz.promptlab.h3video.data.VylepseniRezim?,
    ) {
        val info = withContext(Dispatchers.IO) { infoVidea(f) }
        _videoKartyChyba.value = null
        updateVylepseni { s ->
            val snimku = info?.snimku?.takeIf { it > 0 }
                ?: info?.let { (it.sekund * 30).toInt() } ?: 0
            val nove = s.copy(
                video = f, rezim = rezim ?: s.rezim,
                sirka = info?.sirka ?: 0, vyska = info?.vyska ?: 0, snimku = snimku,
                sekund = info?.sekund ?: 0f, maZvuk = info?.zvuk ?: true,
            )

            val vejde = nove.nasobkyKtereSeVejdou
            if (nove.nasobek in vejde || vejde.isEmpty()) nove else nove.copy(nasobek = vejde.last())
        }
    }

    fun clearVylepseniVideo() = updateVylepseni { s ->
        s.video?.takeIf { it.name.startsWith("vylepseni_video") }?.let { runCatching { it.delete() } }
        _videoKartyChyba.value = null
        s.bezVidea()
    }

    fun pickUpravaRefs(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            for (uri in uris) {
                val s = _uprava.value
                val volny = s.refs.firstOrNull { it.image == null }
                if (volny == null && !s.canAddRef) break
                val key = volny?.key ?: ((s.refs.maxOfOrNull { it.key } ?: 0) + 1)
                val cil = videoKartyStore.refFile(key)
                val nahled = withContext(Dispatchers.IO) {
                    ImageUtils.importToApp(getApplication(), uri, cil)
                } ?: continue
                updateUprava { st ->
                    val slot = AioSlot(key = key, image = cil, thumb = nahled)
                    val refs = if (st.refs.any { it.key == key })
                        st.refs.map { if (it.key == key) slot else it }
                    else st.refs + slot
                    st.copy(refs = refs)
                }
            }
        }
    }

    fun clearUpravaRef(key: Int) = updateUprava { s ->
        runCatching { videoKartyStore.refFile(key).delete() }
        val zbyle = s.refs.filterNot { it.key == key }
        s.copy(refs = zbyle.ifEmpty { listOf(AioSlot(key = 1)) })
    }

    private suspend fun kopieVysledku(item: VideoItem, jmeno: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val zdroj = item.file(getApplication())
            val ext = item.fileName.substringAfterLast('.', "mp4")
            mediaDir().listFiles { f -> f.nameWithoutExtension == jmeno }?.forEach { it.delete() }
            val cil = File(mediaDir(), "$jmeno.$ext")
            zdroj.copyTo(cil, overwrite = true)
            cil
        }.getOrNull()
    }

    private fun otevriKartu(m: Mode) {
        setMode(m)
        selectTab(Tab.CREATE)
    }

    fun posliVideoDoVylepseni(item: VideoItem, rezim: cz.promptlab.h3video.data.VylepseniRezim) {
        viewModelScope.launch {
            val f = kopieVysledku(item, "vylepseni_video") ?: return@launch
            nastavVylepseniVideo(f, rezim)
            otevriKartu(Mode.VYLEPSENI_VIDEA)
        }
    }

    fun posliVideoDoUpravy(item: VideoItem) {
        viewModelScope.launch {
            val f = kopieVysledku(item, "uprava_video") ?: return@launch
            _videoKartyChyba.value = null
            val zmena = sNovymVideem(f)
            updateUprava(zmena)
            otevriKartu(Mode.UPRAVA_VIDEA)
        }
    }

    fun posliVideoDoProdlouzeni(item: VideoItem) {
        viewModelScope.launch {
            val f = kopieVysledku(item, "aio_source") ?: return@launch
            updateAio { it.copy(mode = AioMode.EXTEND, sourceVideo = f) }
            prevezmiPomerZeVstupu("source", f, video = true)
            otevriKartu(Mode.ALLINONE)
        }
    }

    fun posliHudbuDoTance(item: VideoItem) {
        viewModelScope.launch {
            val f = kopieVysledku(item, "dance_hudba_vysledek") ?: return@launch
            val sekund = withContext(Dispatchers.IO) { delkaZvuku(f) }
            if (sekund <= 0f) {
                f.delete()
                _danceHudbaChyba.value = t("Z toho souboru nejde přečíst délka zvuku. Zkus MP3 nebo WAV.")
            } else {
                _danceHudbaChyba.value = null
                updateDance { it.copy(hudba = f, hudbaSekund = sekund) }
            }
            setPohybRezim(cz.promptlab.h3video.data.PohybRezim.HUDBA)
            otevriKartu(Mode.POHYB)
        }
    }

    private val sbFilmStore = cz.promptlab.h3video.data.SbFilmStore(app)
    private val _sbFilm = MutableStateFlow(cz.promptlab.h3video.data.SbFilmScene())
    val sbFilm: StateFlow<cz.promptlab.h3video.data.SbFilmScene> = _sbFilm.asStateFlow()

    init {
        viewModelScope.launch {
            val s = withContext(Dispatchers.IO) { sbFilmStore.load() }

            if (_sbFilm.value != cz.promptlab.h3video.data.SbFilmScene()) return@launch
            _sbFilm.value = s.copy(
                storyboardNahled = s.storyboard?.let { ImageUtils.loadFileThumb(it) },
                postavy = s.postavy.map { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
                prostrediDeje = s.prostrediDeje?.let { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
                rekvizityDeje = s.rekvizityDeje.map { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
            )
        }
    }

    init {

        viewModelScope.launch(Dispatchers.Main) {

            combine(_sbFilm, _voices, _sbNamlouva, _sbBehOd) { s, v, n, b -> Triple(s, v, n > 0 || b > 0L) }
                .collect { (s, v, pracuje) -> if (!pracuje) obsadSbHlasy(s, v) }
        }
    }

    enum class SbAkce { CTENI, NAVRH, NATOCENI }
    private val _sbAkce = MutableStateFlow<SbAkce?>(null)
    val sbAkce: StateFlow<SbAkce?> = _sbAkce.asStateFlow()

    private val _sbBehOd = MutableStateFlow(0L)
    val sbBehOd: StateFlow<Long> = _sbBehOd.asStateFlow()
    private val _sbVysledek = MutableStateFlow<cz.promptlab.h3video.data.SbBehKarty.Vysledek?>(null)
    val sbVysledek: StateFlow<cz.promptlab.h3video.data.SbBehKarty.Vysledek?> = _sbVysledek.asStateFlow()
    @Volatile private var sbVidelBusy = false
    @Volatile private var sbZastaveno = false
    @Volatile private var sbBusyOd = 0L

    fun zavriSbVysledek() { _sbVysledek.value = null }

    fun druhSbBehu(): cz.promptlab.h3video.data.SbBehKarty.Druh? = when (_sbAkce.value) {
        SbAkce.CTENI -> cz.promptlab.h3video.data.SbBehKarty.Druh.CTENI
        SbAkce.NAVRH -> cz.promptlab.h3video.data.SbBehKarty.Druh.NAVRH
        SbAkce.NATOCENI -> cz.promptlab.h3video.data.SbBehKarty.Druh.PROMPTY
        null -> null
    }

    private fun zacniSbBeh(akce: SbAkce) {

        if (_rewriteState.value is RewriteState.Fail) _rewriteState.value = RewriteState.Idle
        _sbAkce.value = akce
        _sbVysledek.value = null
        sbVidelBusy = false
        sbZastaveno = false
        sbBusyOd = 0L
        _sbBehOd.value = System.currentTimeMillis()
    }

    fun ukazkaSbBehu(kroky: String) {
        if (!BuildConfig.DEBUG) return

        val zaneprazdneno = RewriteState::Busy
        viewModelScope.launch {
            val ted = System.currentTimeMillis()
            for (k in kroky.split(",").map { it.trim() }) when (k) {
                "cteni", "prompty" -> {
                    zacniSbBeh(if (k == "cteni") SbAkce.CTENI else SbAkce.NATOCENI)
                    _prubehPrepisu.value = PrubehPrepisu(faze = FazePrepisu.PSANI)
                    _rewriteState.value = zaneprazdneno(PraceNaPromptu.VYLEPSENI, ted - 83_000)
                    _planAkce.value = PlanAkce(
                        if (k == "cteni") listOf(
                            cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_CELE, trvaniS = 40.0),
                            cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = 2),
                        ) else List(2) { cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU, trvaniS = if (it == 0) 80.0 else null) },
                        k = if (k == "cteni") 1 else 0, krokOd = ted - 3_000, zacatek = ted - 83_000,
                    )
                }
                "namlouvani" -> _sbNamlouvaniPrubeh.value = cz.promptlab.h3video.data.SbNamlouvani.Prubeh(1, 3, ted - 21_000, "Všechno zvládám…")
                "konec" -> {
                    kotlinx.coroutines.delay(1500)
                    _planAkce.value = null
                    _sbNamlouvaniPrubeh.value = null
                    _rewriteState.value = RewriteState.Idle
                }
                "chyba" -> {
                    kotlinx.coroutines.delay(1500)
                    _planAkce.value = null
                    _rewriteState.value = RewriteState.Fail(t("Server neodpovídá."), PraceNaPromptu.VYLEPSENI)
                }
            }
        }
    }

    init {

        viewModelScope.launch {
            _rewriteState.collect { st ->
                val od = _sbBehOd.value
                if (od == 0L) return@collect
                if (st is RewriteState.Busy) { sbVidelBusy = true; sbBusyOd = st.od; return@collect }
                if (st is RewriteState.Idle && !sbVidelBusy) return@collect
                val druh = druhSbBehu() ?: cz.promptlab.h3video.data.SbBehKarty.Druh.PROMPTY
                _sbVysledek.value = cz.promptlab.h3video.data.SbBehKarty.vysledek(
                    druh, _sbFilm.value, (st as? RewriteState.Fail)?.message, sbZastaveno,
                    (System.currentTimeMillis() - (if (sbVidelBusy && sbBusyOd > 0L) minOf(od, sbBusyOd) else od)) / 1000,
                )
                _sbBehOd.value = 0L
            }
        }
    }

    private fun updateSbFilm(
        block: (cz.promptlab.h3video.data.SbFilmScene) -> cz.promptlab.h3video.data.SbFilmScene,
    ) {
        val pred = _sbFilm.value

        val next = cz.promptlab.h3video.data.SbPodklady.poZmene(pred, block(pred))
        if (cz.promptlab.h3video.data.SbPodklady.cteni(pred) != cz.promptlab.h3video.data.SbPodklady.cteni(next)) {
            sbObrazekCteni = null
            _sbNeshoda.value = false
        }
        _sbFilm.value = next
        sbFilmStore.save(next)
    }

    private val sbZadaniStore = cz.promptlab.h3video.data.SbZadaniUloziste(
        java.io.File(app.filesDir, "sbzadani"), java.io.File(app.filesDir, "sbfilm"),
    )
    private val _sbZadani = MutableStateFlow<List<cz.promptlab.h3video.data.SbZadaniUloziste.Polozka>>(emptyList())
    val sbZadani: StateFlow<List<cz.promptlab.h3video.data.SbZadaniUloziste.Polozka>> = _sbZadani.asStateFlow()

    fun sbKartaPracuje(): Boolean = _rewriteState.value is RewriteState.Busy || _sbNamlouva.value > 0

    fun obnovSbZadani() {
        viewModelScope.launch(Dispatchers.IO) { _sbZadani.value = runCatching { sbZadaniStore.seznam() }.getOrDefault(emptyList()) }
    }

    fun ulozSbZadani(nazev: String) {
        val s = _sbFilm.value
        val stav = cz.promptlab.h3video.data.SbFilmStore.json(s)
        val cteni = cz.promptlab.h3video.data.SbPodklady.cteniPlati(s)
        val zadani = cz.promptlab.h3video.data.SbPodklady.zadaniPlati(s)
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching { sbZadaniStore.uloz(nazev, stav, cteni, zadani) }.isSuccess
            _sbZadani.value = runCatching { sbZadaniStore.seznam() }.getOrDefault(emptyList())
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(getApplication(),
                    if (ok) t("Zadání uloženo") else t("Zadání se nepodařilo uložit"), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun nactiSbZadani(id: String) {
        if (sbKartaPracuje()) return
        viewModelScope.launch {
            val s = withContext(Dispatchers.IO) {
                sbZadaniStore.nacti(id)?.let { n ->
                    cz.promptlab.h3video.data.SbFilmStore.nactiZadani(n.stav, n.cteniPlati, n.zadaniPlati)
                }?.let { s ->
                    s.copy(
                        storyboardNahled = s.storyboard?.let { ImageUtils.loadFileThumb(it) },
                        postavy = s.postavy.map { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
                        prostrediDeje = s.prostrediDeje?.let { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
                        rekvizityDeje = s.rekvizityDeje.map { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) },
                    )
                }
            }
            if (s == null) {
                android.widget.Toast.makeText(getApplication(), t("Zadání se nepodařilo nahrát"), android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (sbKartaPracuje()) return@launch
            nahradSbKartu(s)
        }
    }

    fun vycistiSbKartu() {
        if (sbKartaPracuje()) return
        nahradSbKartu(cz.promptlab.h3video.data.sbCistaKarta(_sbFilm.value))
    }

    private fun nahradSbKartu(s: cz.promptlab.h3video.data.SbFilmScene) {
        val pred = _sbFilm.value
        sbObrazekCteni = null
        sbCteniModelem = null
        _sbNeshoda.value = false

        _sbNamlouvani.value = emptyMap()
        _sbVysledek.value = null
        if (_rewriteState.value is RewriteState.Fail) _rewriteState.value = RewriteState.Idle
        _sbFilm.value = s
        sbFilmStore.save(s)

        val nove = (listOfNotNull(s.storyboard) + s.postavy.map { it.soubor } + s.souboryMistaDeje).map { it.absolutePath }.toSet()
        (listOfNotNull(pred.storyboard) + pred.postavy.map { it.soubor } + pred.souboryMistaDeje)
            .filter { it.absolutePath !in nove }
            .forEach { runCatching { it.delete() } }
    }

    private val knihovnaUl by lazy {
        cz.promptlab.h3video.data.KnihovnaUloziste(java.io.File(getApplication<Application>().filesDir, cz.promptlab.h3video.data.KnihovnaUloziste.SLOZKA)) { zdroj, cil ->
            ImageUtils.importToApp(getApplication(), Uri.fromFile(zdroj), cil) != null
        }
    }
    private val _knihovna = MutableStateFlow<List<cz.promptlab.h3video.data.PostavaKnihovny>>(emptyList())
    val knihovna: StateFlow<List<cz.promptlab.h3video.data.PostavaKnihovny>> = _knihovna.asStateFlow()

    private val _knihovnaZprava = MutableStateFlow<String?>(null)
    val knihovnaZprava: StateFlow<String?> = _knihovnaZprava.asStateFlow()
    fun zavriKnihovnaZpravu() { _knihovnaZprava.value = null }

    private val _knihovnaPracuje = MutableStateFlow(false)
    val knihovnaPracuje: StateFlow<Boolean> = _knihovnaPracuje.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) { _knihovna.value = runCatching { knihovnaUl.nacti() }.getOrDefault(emptyList()) }
    }

    init {

        viewModelScope.launch(Dispatchers.Main) {
            combine(_sbFilm, _knihovna) { s, k -> s to k }.collect { (s, k) -> pripojKnihovnu(s, k) }
        }
    }

    private fun obnovKnihovnu() { _knihovna.value = runCatching { knihovnaUl.nacti() }.getOrDefault(_knihovna.value) }

    private fun slozkaKnihovnyFilmu() = sbFilmStore.soubor("knihovna").apply { mkdirs() }

    private fun kopieDoFilmu(f: java.io.File): java.io.File {
        val sha = cz.promptlab.h3video.data.KnihovnaPostav.sha(f.readBytes()).take(16)
        val pref = if (f.name.startsWith("hlas_")) "hlas_" else ""
        val cil = java.io.File(slozkaKnihovnyFilmu(), "$pref$sha.${f.extension.ifBlank { "jpg" }}")

        if (!cil.isFile || cil.length() != f.length()) {
            val tmp = java.io.File(cil.path + ".part")
            f.copyTo(tmp, overwrite = true)
            if (!tmp.renameTo(cil)) { tmp.copyTo(cil, overwrite = true); tmp.delete() }
        }
        return cil
    }

    private fun opravKopieKnihovny() {
        _sbFilm.value.postavyKnihovny.forEach { u ->
            u.fotky.forEach { fv ->
                val f = fv.soubor
                if (f.isFile && f.length() > 0L) return@forEach
                val orig = knihovnaUl.soubor(u.postavaId, f.name)
                if (orig.isFile && orig.length() > 0L) runCatching { kopieDoFilmu(orig) }
            }
        }
    }

    private fun hlasProFilm(p: cz.promptlab.h3video.data.PostavaKnihovny): String? {
        val h = p.hlas ?: return null
        return if (h.jeVzorek) {
            val nazev = h.nazev.ifBlank { t("vlastní vzorek") }
            val f = knihovnaUl.soubor(p.id, h.soubor)
            val vzorek = if (f.isFile) vzorekProHiggs(kopieDoFilmu(f)) else f
            cz.promptlab.h3video.data.SbDialogy.zakoduj(VoiceSource.Sample(vzorek, nazev))
        } else cz.promptlab.h3video.data.SbDialogy.zakoduj(VoiceSource.Library(h.id, h.nazev.ifBlank { h.id }))
    }

    private fun snimekProFilm(
        p: cz.promptlab.h3video.data.PostavaKnihovny, varianta: String?, jmeno: String, dalsi: List<String>, jenTvar: Boolean = false,
    ) = cz.promptlab.h3video.data.SbKnihovnaFilm.snimek(
        p, varianta, jmeno, soubor = { knihovnaUl.soubor(p, it) }, kopie = ::kopieDoFilmu, hlas = hlasProFilm(p),
        jenTvar = jenTvar, dalsiJmena = dalsi,
    )

    private fun pripojKnihovnu(s: cz.promptlab.h3video.data.SbFilmScene, k: List<cz.promptlab.h3video.data.PostavaKnihovny>) {
        if (!s.sKnihovnou) return
        if (s.postavyKnihovny.isEmpty() && k.isEmpty()) return
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) {
                runCatching {
                    cz.promptlab.h3video.data.SbKnihovnaFilm.sparuj(s, k) { p, jm, dalsi -> snimekProFilm(p, null, jm, dalsi) }
                }.getOrDefault(s)
            }
            val sH = if (n.dialogyHiggs) cz.promptlab.h3video.data.SbKnihovnaFilm.sHlasy(n) else n
            if (sH == s) return@launch
            updateSbFilm { cur ->
                if (cur !== s) return@updateSbFilm cur
                if (sH.hlasyMluvcich == cur.hlasyMluvcich) sH
                else zapamatujDelky(sH).let { prepoctiZadani(it.copy(panely = cz.promptlab.h3video.data.SbDialogy.upravPanely(it))) }
            }
        }
    }

    private fun upravKnihovnuFilmu(blok: (cz.promptlab.h3video.data.SbFilmScene) -> cz.promptlab.h3video.data.SbFilmScene) =
        updateSbFilm { s ->
            val n = blok(s)
            if (n == s) return@updateSbFilm s
            val sH = if (n.dialogyHiggs) cz.promptlab.h3video.data.SbKnihovnaFilm.sHlasy(n) else n
            val s2 = if (sH.hlasyMluvcich == s.hlasyMluvcich) sH
                else zapamatujDelky(sH).let { it.copy(panely = cz.promptlab.h3video.data.SbDialogy.upravPanely(it)) }
            prepoctiZadani(s2)
        }

    fun sbPripojPostavu(jmeno: String, postavaId: String) {
        val p = _knihovna.value.firstOrNull { it.id == postavaId } ?: return
        viewModelScope.launch {
            val u = withContext(Dispatchers.IO) { runCatching { snimekProFilm(p, null, jmeno, emptyList()) }.getOrNull() } ?: return@launch
            val kp = cz.promptlab.h3video.data.KnihovnaPostav
            upravKnihovnuFilmu { s ->
                s.copy(
                    postavyKnihovny = s.postavyKnihovny.filter { !it.je(jmeno) && it.postavaId != postavaId } + u,
                    knihovnaOdmitnute = s.knihovnaOdmitnute.filterNot { kp.norm(it) == kp.norm(jmeno) }.toSet(),

                    hlasKnihovnyOdmitnut = s.hlasKnihovnyOdmitnut.filterNot { kp.norm(it) == kp.norm(jmeno) }.toSet(),
                )
            }
        }
    }

    fun sbOdpojPostavu(jmeno: String) = upravKnihovnuFilmu { s ->
        val u = s.postavyKnihovny.firstOrNull { it.je(jmeno) } ?: return@upravKnihovnuFilmu s
        s.copy(postavyKnihovny = s.postavyKnihovny - u, knihovnaOdmitnute = s.knihovnaOdmitnute + u.vsechnaJmena)
    }

    fun sbAktualizujPostavu(jmeno: String) = zmenSnimek(jmeno) { u, p -> snimekProFilm(p, u.variantaId, u.jmeno, u.dalsiJmena, u.jenTvar) }

    fun sbVariantaPostavy(jmeno: String, variantaId: String) =
        zmenSnimek(jmeno) { u, p -> snimekProFilm(p, variantaId, u.jmeno, u.dalsiJmena, u.jenTvar) }

    fun sbJenTvarPostavy(jmeno: String, zapnuto: Boolean) =
        upravKnihovnuFilmu { s -> s.copy(postavyKnihovny = s.postavyKnihovny.map { if (it.je(jmeno)) it.copy(jenTvar = zapnuto) else it }) }

    private fun zmenSnimek(
        jmeno: String,
        novy: (cz.promptlab.h3video.data.PouzitiPostavy, cz.promptlab.h3video.data.PostavaKnihovny) -> cz.promptlab.h3video.data.PouzitiPostavy,
    ) {
        val u = _sbFilm.value.postavyKnihovny.firstOrNull { it.je(jmeno) } ?: return
        val p = _knihovna.value.firstOrNull { it.id == u.postavaId } ?: return
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { runCatching { novy(u, p) }.getOrNull() } ?: return@launch
            upravKnihovnuFilmu { s -> s.copy(postavyKnihovny = s.postavyKnihovny.map { if (it.postavaId == u.postavaId) n else it }) }
        }
    }

    fun novaPostavaId(): String = java.util.UUID.randomUUID().toString()

    fun souborPostavy(id: String, jmeno: String): java.io.File = knihovnaUl.soubor(id, jmeno)

    suspend fun pridejFotkuPostavy(
        id: String, uri: Uri, role: cz.promptlab.h3video.data.RoleFotky, varianta: String?,
    ): cz.promptlab.h3video.data.FotkaPostavy? = withContext(Dispatchers.IO) {
        val tmp = java.io.File(getApplication<Application>().cacheDir, "postava_${System.nanoTime()}.jpg")
        try {
            if (ImageUtils.importToApp(getApplication(), uri, tmp) == null) null
            else knihovnaUl.pridejFotku(id, tmp, role, varianta, hotovy = true)
        } catch (e: Exception) { null } finally { tmp.delete() }
    }

    data class PrubehPostavy(val postavaId: String, val faze: String, val od: Long = System.currentTimeMillis())
    private val _prubehPostavy = MutableStateFlow<PrubehPostavy?>(null)
    val prubehPostavy: StateFlow<PrubehPostavy?> = _prubehPostavy.asStateFlow()
    private val _chybaPostavy = MutableStateFlow<String?>(null)
    val chybaPostavy: StateFlow<String?> = _chybaPostavy.asStateFlow()
    fun zavriChybuPostavy() { _chybaPostavy.value = null }

    fun vytvorCelouPostavu(p: cz.promptlab.h3video.data.PostavaKnihovny, varianta: String, hotovo: (List<cz.promptlab.h3video.data.FotkaPostavy>) -> Unit) {
        if (_prubehPostavy.value != null) return
        val tvar = p.tvare().firstOrNull() ?: return
        val kp = cz.promptlab.h3video.data.KnihovnaPostav
        val vzhledCs = p.vzhled.trim()
        val obleceniCs = p.varianta(varianta).popis.trim()
        val vzhled = kp.anglicky(p, vzhledCs) ?: vzhledCs
        val obleceni = kp.anglicky(p, obleceniCs) ?: obleceniCs
        _chybaPostavy.value = null
        _prubehPostavy.value = PrubehPostavy(p.id, t("Připravuji"))
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                drzNazivu("postava") {
                    runCatching {
                        val c = ComfyClient(settings.serverUrl)
                        zajistiComfy(c)
                        _prubehPostavy.value = PrubehPostavy(p.id, t("Nahrávám fotky"))
                        fun nahraj(soubor: String, druh: String) = souborPostavy(p.id, soubor).let { f ->
                            c.uploadImage(f.readBytes(), "postava_${druh}_${f.nameWithoutExtension.take(12)}.jpg")
                        }
                        val tvarNaServeru = nahraj(tvar.soubor, "tvar")
                        val obleceniNaServeru = p.obleceni(varianta).take(2).mapIndexed { i, f -> nahraj(f.soubor, "obleceni$i") }
                        val wf = cz.promptlab.h3video.comfy.PostavaBuilder.graf(tvarNaServeru, obleceniNaServeru, vzhled, obleceni,
                            kotlin.random.Random.nextLong(1, 1L shl 48))
                        val pid = java.util.UUID.randomUUID().toString()
                        c.queuePrompt(wf, cz.promptlab.h3video.comfy.UlohyPocitace.noveIdKlienta(), pid)
                        var vystupy: org.json.JSONObject? = null
                        val konec = System.currentTimeMillis() + 30 * 60_000L
                        while (vystupy == null && System.currentTimeMillis() < konec) {
                            kotlinx.coroutines.delay(2000)
                            val h = c.history(pid)
                            if (h != null) {
                                val st = h.optJSONObject("status")
                                if (st?.optString("status_str") == "error") throw ComfyException("postava", t("Server postavu nenakreslil."))
                                if (st == null || st.optBoolean("completed", true)) { vystupy = h.optJSONObject("outputs") ?: org.json.JSONObject(); break }
                            }
                            val pozice = c.queuePosition(pid)
                            val faze = when {
                                pozice > 0 -> t("Ve frontě serveru: %d před tebou").format(pozice)
                                else -> t("Kreslím celou postavu a tvář")
                            }
                            if (_prubehPostavy.value?.faze != faze) _prubehPostavy.value = _prubehPostavy.value?.copy(faze = faze)
                        }
                        val out = vystupy ?: throw ComfyException("postava", t("Server neodpověděl včas."))
                        _prubehPostavy.value = _prubehPostavy.value?.copy(faze = t("Ukládám do postavy"))
                        val tmpDir = java.io.File(getApplication<Application>().cacheDir, "postava_vysledek").apply { mkdirs() }
                        fun stahni(uzel: String, role: cz.promptlab.h3video.data.RoleFotky): cz.promptlab.h3video.data.FotkaPostavy? {
                            val img = out.optJSONObject(uzel)?.optJSONArray("images")?.optJSONObject(0) ?: return null
                            val tmp = java.io.File(tmpDir, "${uzel}_${System.nanoTime()}.png")
                            return try {
                                c.download(c.viewUrl(img.getString("filename"), img.optString("subfolder"), img.optString("type", "output")), tmp) { _, _ -> }
                                knihovnaUl.pridejFotku(p.id, tmp, role, null)
                            } finally { tmp.delete() }
                        }
                        val pb = cz.promptlab.h3video.comfy.PostavaBuilder
                        listOfNotNull(stahni(pb.N_SAVE_CELA, cz.promptlab.h3video.data.RoleFotky.CELA),
                            stahni(pb.N_SAVE_TVAR, cz.promptlab.h3video.data.RoleFotky.TVAR))
                            .also { if (it.isEmpty()) throw ComfyException("postava", t("Server nevrátil žádný obrázek.")) }
                    }
                }
            }
            _prubehPostavy.value = null
            vysledek.onSuccess(hotovo).onFailure { e ->
                _chybaPostavy.value = (e as? ComfyException)?.userMessage ?: e.message ?: t("Postavu se nepodařilo vytvořit.")
            }
        }
    }

    suspend fun pridejVzorekPostavy(id: String, uri: Uri): cz.promptlab.h3video.data.HlasPostavy? = withContext(Dispatchers.IO) {
        val f = kopirujZvuk(uri, "hlas") ?: return@withContext null
        try { knihovnaUl.pridejHlas(id, f, t("vlastní vzorek")) } finally { f.delete() }
    }

    fun ulozPostavu(p: cz.promptlab.h3video.data.PostavaKnihovny) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { knihovnaUl.ulozPostavu(p.copy(jmeno = p.jmeno.trim(), prezdivky = p.prezdivky.map { it.trim() }.filter { it.isNotBlank() })) }
            obnovKnihovnu()
        }
    }

    fun zahodUpravyPostavy(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { knihovnaUl.zahod(id) } }
    }

    fun smazPostavu(id: String) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { knihovnaUl.smaz(id) }; obnovKnihovnu() }
    }

    suspend fun konceptZFilmu(jmeno: String): cz.promptlab.h3video.data.PostavaKnihovny = withContext(Dispatchers.IO) {
        val s = _sbFilm.value
        val id = novaPostavaId()
        val fotky = s.postavy.filter { s.jmenoFotky(it.soubor)?.equals(jmeno, ignoreCase = true) == true }.mapNotNull { r ->
            runCatching { knihovnaUl.pridejFotku(id, r.soubor, cz.promptlab.h3video.data.RoleFotky.TVAR, null, hotovy = true) }.getOrNull()
        }
        val hlas = cz.promptlab.h3video.data.SbDialogy.hlasMluvciho(s, jmeno)?.let { v ->
            when (v) {
                is VoiceSource.Library -> cz.promptlab.h3video.data.HlasPostavy(id = v.voiceId, nazev = v.voiceName)
                is VoiceSource.Sample -> runCatching { knihovnaUl.pridejHlas(id, v.file, v.label) }.getOrNull()
            }
        }
        val vzhled = s.vzhled.entries.firstOrNull { it.key.equals(jmeno, ignoreCase = true) }?.value.orEmpty()
        cz.promptlab.h3video.data.PostavaKnihovny(id = id, jmeno = jmeno, vzhled = vzhled, fotky = fotky, hlas = hlas)
    }

    fun exportujKnihovnu(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _knihovnaPracuje.value = true
            val ok = withContext(Dispatchers.IO) {
                drzNazivu("knihovna") {
                    runCatching {
                        getApplication<Application>().contentResolver.openOutputStream(uri)!!.use {
                            cz.promptlab.h3video.data.KnihovnaZip.exportuj(_knihovna.value, knihovnaUl, it)
                        }
                    }.isSuccess
                }
            }
            _knihovnaPracuje.value = false
            _knihovnaZprava.value = if (ok) t("Knihovna uložena") else t("Knihovnu se nepodařilo uložit")
        }
    }

    fun exportujPostavuChar(id: String, uri: Uri?) {
        if (uri == null) return
        val p = _knihovna.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)!!.use {
                        cz.promptlab.h3video.data.KnihovnaZip.exportujChar(p, knihovnaUl, it, { f -> ImageUtils.rozmery(f) })
                    }
                }.isSuccess
            }
            _knihovnaZprava.value = if (ok) t("Postava uložena") else t("Postavu se nepodařilo uložit")
        }
    }

    fun importujKnihovnu(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _knihovnaPracuje.value = true
            val vysledek = withContext(Dispatchers.IO) {
                drzNazivu("knihovna") {
                    runCatching {
                        val prichozi = getApplication<Application>().contentResolver.openInputStream(uri)!!.use {
                            cz.promptlab.h3video.data.KnihovnaZip.importuj(it)
                        }
                        cz.promptlab.h3video.data.KnihovnaZip.uloz(prichozi, knihovnaUl, java.io.File(getApplication<Application>().cacheDir, "import_postav"))
                    }
                }
            }
            withContext(Dispatchers.IO) { obnovKnihovnu() }
            _knihovnaPracuje.value = false
            _knihovnaZprava.value = vysledek.fold(
                { t("Načteno postav: %d").format(it.size) },
                { (it as? cz.promptlab.h3video.data.KnihovnaZip.ChybaImportu)?.message ?: t("Soubor nejde přečíst.") },
            )
        }
    }

    private val _serverovePostavy = MutableStateFlow<List<String>?>(null)
    val serverovePostavy: StateFlow<List<String>?> = _serverovePostavy.asStateFlow()
    private val _serverUmiUlozit = MutableStateFlow(false)
    val serverUmiUlozit: StateFlow<Boolean> = _serverUmiUlozit.asStateFlow()

    fun zjistiServerovePostavy() {
        viewModelScope.launch(Dispatchers.IO) {
            val ks = cz.promptlab.h3video.comfy.KnihovnaServer
            val c = ComfyClient(settings.serverUrl)
            if (!c.isAlive()) { _serverovePostavy.value = null; _serverUmiUlozit.value = false; return@launch }
            _serverovePostavy.value = runCatching { ks.seznam(c.objectInfo(ks.LOAD)) }.getOrNull()
            _serverUmiUlozit.value = runCatching { ks.umiUlozit(c.objectInfo(ks.ENCODE), c.objectInfo(ks.SAVE)) }.getOrDefault(false)
        }
    }

    private suspend fun spustKnihovniGraf(c: ComfyClient, wf: org.json.JSONObject): org.json.JSONObject {
        val pid = java.util.UUID.randomUUID().toString()
        c.queuePrompt(wf, cz.promptlab.h3video.comfy.UlohyPocitace.noveIdKlienta(), pid)
        repeat(240) {
            val h = c.history(pid)
            if (h != null) {
                val st = h.optJSONObject("status")
                if (st?.optString("status_str") == "error") throw ComfyException("char", t("Server postavu nezpracoval."))
                if (st == null || st.optBoolean("completed", true)) return h.optJSONObject("outputs") ?: org.json.JSONObject()
            }
            kotlinx.coroutines.delay(1000)
        }
        throw ComfyException("char", t("Server neodpověděl včas."))
    }

    fun prevezmiZeServeru(jmeno: String) {
        viewModelScope.launch {
            _knihovnaPracuje.value = true
            val v = withContext(Dispatchers.IO) {
                drzNazivu("knihovna") {
                    runCatching {
                        val ks = cz.promptlab.h3video.comfy.KnihovnaServer
                        val c = ComfyClient(settings.serverUrl)
                        val prvni = spustKnihovniGraf(c, ks.grafPrevzeti(jmeno, listOf(0)))
                        val pocet = (ks.text(prvni, ks.N_POCET)?.trim()?.toIntOrNull() ?: 1).coerceIn(1, 9)
                        val popis = cz.promptlab.h3video.data.KnihovnaZip.cistyPopis(ks.text(prvni, ks.N_POPIS).orEmpty())
                        val dalsi = if (pocet > 1) spustKnihovniGraf(c, ks.grafPrevzeti(jmeno, (1 until pocet).toList())) else org.json.JSONObject()
                        val vystupy = (0 until pocet).map { i -> if (i == 0) prvni else dalsi }
                        val role = vystupy.mapIndexed { i, o -> ks.role(ks.text(o, ks.nRole(i))) }
                        val id = novaPostavaId()
                        val tmpDir = java.io.File(getApplication<Application>().cacheDir, "char_server").apply { mkdirs() }
                        val fotky = ks.vyber(role).mapNotNull { i ->
                            val (fn, sub, typ) = ks.obrazek(vystupy[i], ks.nObrazek(i)) ?: return@mapNotNull null
                            val tmp = java.io.File(tmpDir, "ref_$i.png")
                            try {
                                c.download(c.viewUrl(fn, sub, typ), tmp) { _, _ -> }
                                knihovnaUl.pridejFotku(id, tmp, role[i],
                                    if (role[i] == cz.promptlab.h3video.data.RoleFotky.OBLECENI) cz.promptlab.h3video.data.PostavaKnihovny.VYCHOZI_VARIANTA else null)
                            } finally { tmp.delete() }
                        }
                        if (fotky.isEmpty()) throw ComfyException("char", t("Postava .char nemá žádnou fotku."))
                        val nazev = jmeno.removeSuffix(".char").substringAfterLast('/').substringAfterLast('\\')
                        knihovnaUl.ulozPostavu(cz.promptlab.h3video.data.PostavaKnihovny(
                            id = id, jmeno = nazev, vzhled = popis, fotky = fotky,
                            preklady = if (popis.isNotBlank()) mapOf(cz.promptlab.h3video.data.KnihovnaPostav.klicPrekladu(popis) to popis) else emptyMap(),
                        ))
                    }
                }
            }
            withContext(Dispatchers.IO) { obnovKnihovnu() }
            _knihovnaPracuje.value = false
            _knihovnaZprava.value = v.fold({ t("Načteno postav: %d").format(1) }, { (it as? ComfyException)?.userMessage ?: t("Postavu se nepodařilo převzít.") })
        }
    }

    fun posliPostavuNaServer(id: String) {
        val p = _knihovna.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            _knihovnaPracuje.value = true
            val v = withContext(Dispatchers.IO) {
                drzNazivu("knihovna") {
                    runCatching {
                        val ks = cz.promptlab.h3video.comfy.KnihovnaServer
                        val c = ComfyClient(settings.serverUrl)
                        val obrazky = ks.fotkyKOdeslani(p.fotky, p.varianty.first().id).mapNotNull { f ->
                            val soubor = knihovnaUl.soubor(p, f).takeIf { it.isFile } ?: return@mapNotNull null
                            c.uploadImage(soubor.readBytes(), "ref_${f.sha.take(16)}.jpg") to f.role
                        }
                        val cesky = cz.promptlab.h3video.data.KnihovnaPostav.vzhledVeVariante(p, p.varianty.first().id)
                        val popis = cz.promptlab.h3video.data.KnihovnaPostav.anglicky(p, cesky) ?: cesky
                        spustKnihovniGraf(c, ks.grafOdeslani(p.jmeno, popis, obrazky))
                    }
                }
            }
            _knihovnaPracuje.value = false
            _knihovnaZprava.value = if (v.isSuccess) t("Postava je na serveru")
                else (v.exceptionOrNull() as? ComfyException)?.userMessage ?: t("Postavu se nepodařilo odeslat.")
            if (v.isSuccess) zjistiServerovePostavy()
        }
    }

    private suspend fun prelozKnihovnuSb(): String? {
        val kp = cz.promptlab.h3video.data.KnihovnaPostav
        val chybi = cz.promptlab.h3video.data.SbKnihovnaFilm.aktivni(_sbFilm.value)
            .filter { !it.jenTvar && it.vzhled.isNotBlank() && it.vzhledEn.isBlank() }
        if (chybi.isEmpty()) return null
        for (u in chybi) {
            val p = _knihovna.value.firstOrNull { it.id == u.postavaId }
            val hotovy = p?.let { kp.anglicky(it, u.vzhled) } ?: u.vzhled.takeIf { kp.jeAnglicky(it) }
            val en = hotovy ?: run {
                val v = withContext(Dispatchers.IO) {
                    odolne {
                        val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }
                        val spec = client.objectInfo(ImagePromptBuilder.LOADER_CLASS)
                            ?: throw ComfyException("chybi uzel", t("Na serveru chybí balík ComfyUI-llama-cpp_vlm — bez něj překladač nepojede."))
                        val nabidka = spec.optJSONObject("input")?.optJSONObject("required")?.nabidkaArr("model")
                            ?: throw ComfyException("chybi model", t("Uzel nenabízí žádný model."))
                        val model = ImagePromptBuilder.vyberModel((0 until nabidka.length()).map { nabidka.getString(it) })
                            ?: throw ComfyException("zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo překládat."))

                        spustPrepisAPockej(client, ImagePromptBuilder.buildPreklad(u.vzhled, model, seed = 4242L), ImagePromptBuilder.N_PREVIEW)
                    }
                }
                v.getOrNull()?.let { ImagePromptBuilder.ocisti(it).trim() }?.takeIf { it.isNotBlank() && kp.jeAnglicky(it) }
                    ?: return t("Vzhled postavy %s se nepodařilo přeložit do angličtiny.").format(u.jmeno)
            }
            if (p != null && hotovy == null) withContext(Dispatchers.IO) { runCatching { knihovnaUl.pridejPreklady(p.id, mapOf(kp.klicPrekladu(u.vzhled) to en)) } }
            updateSbFilm { s -> s.copy(postavyKnihovny = s.postavyKnihovny.map { if (it.postavaId == u.postavaId && it.vzhled == u.vzhled) it.copy(vzhledEn = en) else it }) }
        }
        withContext(Dispatchers.IO) { obnovKnihovnu() }
        return null
    }

    fun smazSbZadani(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            sbZadaniStore.smaz(id)
            _sbZadani.value = runCatching { sbZadaniStore.seznam() }.getOrDefault(emptyList())
        }
    }

    fun pickSbStoryboard(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch { nastavSbStoryboard(uri) }
    }

    fun posliDoStoryboardu(item: VideoItem) {
        viewModelScope.launch {
            val zdroj = item.file(getApplication())
            if (!zdroj.exists()) return@launch

            updateSbFilm {
                prepniSbZdroj(it, cz.promptlab.h3video.data.sbPrepniZdroj(it, cz.promptlab.h3video.data.SbZdroj.STORYBOARD))
                    .copy(scenar = "")
            }
            if (!nastavSbStoryboard(Uri.fromFile(zdroj))) return@launch
            setMode(Mode.SBFILM)
            selectTab(Tab.CREATE)
        }
    }

    fun posliListDoStoryboardu(
        soubor: java.io.File, pomer: cz.promptlab.h3video.data.LongMmPomer? = null,

        vysledek: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            if (!soubor.exists()) { vysledek(false); return@launch }
            updateSbFilm {
                prepniSbZdroj(it, cz.promptlab.h3video.data.sbPrepniZdroj(it, cz.promptlab.h3video.data.SbZdroj.STORYBOARD))
                    .copy(scenar = "")
            }
            if (!nastavSbStoryboard(Uri.fromFile(soubor))) { vysledek(false); return@launch }
            if (pomer != null) setSbPomer(pomer)
            setMode(Mode.SBFILM)
            selectTab(Tab.CREATE)
            vysledek(true)
        }
    }

    private val _sbCodex = MutableStateFlow<List<cz.promptlab.h3video.data.SbCodex.Polozka>?>(null)
    val sbCodex: StateFlow<List<cz.promptlab.h3video.data.SbCodex.Polozka>?> = _sbCodex.asStateFlow()

    private val _sbCodexNahledy = MutableStateFlow<Map<String, java.io.File>>(emptyMap())
    val sbCodexNahledy: StateFlow<Map<String, java.io.File>> = _sbCodexNahledy.asStateFlow()

    private val _sbCodexProfily = MutableStateFlow<List<cz.promptlab.h3video.data.SbCodex.Profil>>(emptyList())
    val sbCodexProfily: StateFlow<List<cz.promptlab.h3video.data.SbCodex.Profil>> = _sbCodexProfily.asStateFlow()

    private val _sbCodexPracuje = MutableStateFlow(false)
    val sbCodexPracuje: StateFlow<Boolean> = _sbCodexPracuje.asStateFlow()

    private val _sbCodexZprava = MutableStateFlow<String?>(null)
    val sbCodexZprava: StateFlow<String?> = _sbCodexZprava.asStateFlow()
    fun zavriSbCodexZpravu() { _sbCodexZprava.value = null }
    fun oznamSbCodex(text: String) { _sbCodexZprava.value = text }

    private fun sbCodexSlozka() = java.io.File(getApplication<Application>().cacheDir, "sbcodex").also { it.mkdirs() }

    private var sbCodexNeuspechu = 0

    fun obnovSbCodex() {
        viewModelScope.launch(Dispatchers.IO) {
            val odpoved = higgsLauncher().storyboardyAProfily()
            val seznam = odpoved?.first

            if (seznam == null && _sbCodex.value != null && ++sbCodexNeuspechu < 3) return@launch
            if (seznam != null) sbCodexNeuspechu = 0
            _sbCodex.value = seznam
            if (odpoved != null) _sbCodexProfily.value = odpoved.second
            if (seznam == null) return@launch
            val slozka = sbCodexSlozka()
            val nahledy = mutableMapOf<String, java.io.File>()
            seznam.filter { it.stav == cz.promptlab.h3video.data.SbCodex.Stav.HOTOVO }.forEach { p ->
                val f = java.io.File(slozka, "${p.id}_${p.rev}.jpg")
                if (f.exists() || higgsLauncher().stahniStoryboard(p.id, "nahled", f) != null) nahledy[p.id] = f
            }

            slozka.listFiles()?.filter { it.name.endsWith(".jpg") && it !in nahledy.values }?.forEach { it.delete() }

            val platne = seznam.map { "${it.id}_${it.rev}_cely.png" }.toSet()
            slozka.listFiles()?.filter { it.name.endsWith("_cely.png") && it.name !in platne }?.forEach { it.delete() }
            _sbCodexNahledy.value = nahledy
        }
    }

    suspend fun sbCodexListObrazek(p: cz.promptlab.h3video.data.SbCodex.Polozka): android.graphics.Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val f = java.io.File(sbCodexSlozka(), "${p.id}_${p.rev}_cely.png")
                val soubor = if (f.exists() && f.length() > 0) f else higgsLauncher().stahniStoryboard(p.id, "obrazek", f)
                soubor?.let { s ->
                    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(s.path, o)
                    var vzorek = 1
                    while (maxOf(o.outWidth, o.outHeight) / vzorek > 4096) vzorek *= 2
                    android.graphics.BitmapFactory.decodeFile(s.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = vzorek })
                }
            }.getOrNull()
        }

    fun opravSbCodex(p: cz.promptlab.h3video.data.SbCodex.Polozka, poznamka: String) {
        val text = poznamka.trim()
        if (text.length < cz.promptlab.h3video.data.SbCodex.MIN_POZNAMKY) { _sbCodexZprava.value = t("Napiš, co se má opravit."); return }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { higgsLauncher().opravStoryboard(p.id, text.take(cz.promptlab.h3video.data.SbCodex.MAX_POZNAMKY)) }
                .onSuccess {

                    _sbCodex.value = cz.promptlab.h3video.data.SbCodex.poOdeslaniOpravy(_sbCodex.value, p.id, System.currentTimeMillis())
                    _sbCodexZprava.value = t("Oprava odeslána. Až bude hotová, přijde notifikace.")
                }
                .onFailure { _sbCodexZprava.value = t("Oprava se neodeslala: %s").format(it.message ?: t("počítač neodpovídá")) }
            obnovSbCodex()
        }
    }

    private fun fotkaProCodex(f: java.io.File): ByteArray? = runCatching {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, o)
        var vzorek = 1
        while (maxOf(o.outWidth, o.outHeight) / (vzorek * 2) >= 1024) vzorek *= 2
        val bmp = android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = vzorek })
            ?: return null
        val m = maxOf(bmp.width, bmp.height)
        val maly = if (m > 1024) android.graphics.Bitmap.createScaledBitmap(bmp, bmp.width * 1024 / m, bmp.height * 1024 / m, true) else bmp
        java.io.ByteArrayOutputStream().also { maly.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }.getOrNull()

    private fun jpegProCodex(b: ByteArray): ByteArray? = runCatching {
        val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return null
        val m = maxOf(bmp.width, bmp.height)
        val maly = if (m > 1024) android.graphics.Bitmap.createScaledBitmap(bmp, bmp.width * 1024 / m, bmp.height * 1024 / m, true) else bmp
        java.io.ByteArrayOutputStream().also { maly.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }.getOrNull()

    fun objednejSbCodexZDeje() {
        val s = _sbFilm.value
        val kp = cz.promptlab.h3video.data.KnihovnaPostav
        val ids = s.postavy.mapNotNull { f ->
            val cesta = f.soubor.absolutePath
            s.refModFotek[cesta]?.let { return@mapNotNull cz.promptlab.h3video.data.SbCodex.REFMOD_PREFIX + it.nazev }
            val jm = s.jmenaFotek[cesta]?.let { kp.norm(it) } ?: return@mapNotNull null
            _knihovna.value.firstOrNull { p -> kp.norm(p.jmeno) == jm || p.prezdivky.any { kp.norm(it) == jm } }?.id
        }.distinct()
        objednejSbCodex(s.dej, ids, bezObrazku = true)
    }

    fun objednejSbCodex(napad: String, postavyIds: List<String>, profil: String = "", bezObrazku: Boolean = false) {
        val text = napad.trim()
        if (text.length < cz.promptlab.h3video.data.SbCodex.MIN_NAPADU) {
            _sbCodexZprava.value = if (bezObrazku) t("Napiš děj.") else t("Napiš, o čem má storyboard být.")
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(text)) {
            _sbCodexZprava.value = cz.promptlab.h3video.data.NezletiliPojistka.HLASKA
            return
        }
        if (_sbCodexPracuje.value) return
        _sbCodexPracuje.value = true
        val knihovna = _knihovna.value
        val refPostavy = (_refModPostavy.value.orEmpty() + _sbFilm.value.refModFotek.values).distinctBy { it.nazev }
        val format = cz.promptlab.h3video.data.SbCodex.format(_sbFilm.value.pomer)
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val postavy = postavyIds.take(cz.promptlab.h3video.data.SbCodex.MAX_POSTAV).mapNotNull { id ->

                    if (id.startsWith(cz.promptlab.h3video.data.SbCodex.REFMOD_PREFIX)) {
                        val r = refPostavy.firstOrNull { cz.promptlab.h3video.data.SbCodex.REFMOD_PREFIX + it.nazev == id }
                            ?: return@mapNotNull null
                        val fotka = runCatching { ComfyClient(settings.serverUrl).refModNahled(r.nazev) }.getOrNull()
                            ?.let { jpegProCodex(it) }
                        return@mapNotNull cz.promptlab.h3video.data.SbCodex.Postava(r.stitek, r.vzhled, listOfNotNull(fotka))
                    }
                    val p = knihovna.firstOrNull { it.id == id } ?: return@mapNotNull null
                    val vzhled = listOf(p.vzhled, p.varianty.first().popis).filter { it.isNotBlank() }.joinToString(", ")
                    val fotky = p.tvare().take(cz.promptlab.h3video.data.SbCodex.MAX_FOTEK)
                        .mapNotNull { f -> fotkaProCodex(knihovnaUl.soubor(p, f)) }
                    cz.promptlab.h3video.data.SbCodex.Postava(p.jmeno, vzhled, fotky)
                }
                val json = cz.promptlab.h3video.data.SbCodex.objednavka(text, format, postavy, profil, bezObrazku) {
                    java.util.Base64.getEncoder().encodeToString(it)
                }
                higgsLauncher().objednejStoryboard(json)
                _sbCodexZprava.value = if (bezObrazku) t("Objednáno. Až bude scénář hotový, přijde notifikace.") else t("Objednáno. Až bude storyboard hotový, přijde notifikace.")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _sbCodexZprava.value = t("Objednávka se neodeslala: %s").format(e.message ?: t("počítač neodpovídá"))
            } finally {
                _sbCodexPracuje.value = false
                obnovSbCodex()
            }
        }
    }

    fun pouzijSbCodex(p: cz.promptlab.h3video.data.SbCodex.Polozka) {
        if (_sbCodexPracuje.value || sbKartaPracuje()) return
        _sbCodexPracuje.value = true
        viewModelScope.launch {
            try {
                val slozka = sbCodexSlozka()
                val (obr, scenar) = withContext(Dispatchers.IO) {
                    val l = higgsLauncher()
                    val o = l.stahniStoryboard(p.id, "obrazek", java.io.File(slozka, "${p.id}_list.png"))
                    val s = l.stahniStoryboard(p.id, "scenar", java.io.File(slozka, "${p.id}_scenar.txt"))?.readText()
                    o to s
                }
                if (obr == null || scenar.isNullOrBlank()) {
                    _sbCodexZprava.value = t("Storyboard se nepodařilo stáhnout z počítače.")
                    return@launch
                }
                updateSbFilm { prepniSbZdroj(it, cz.promptlab.h3video.data.sbPrepniZdroj(it, cz.promptlab.h3video.data.SbZdroj.STORYBOARD)) }
                if (!nastavSbStoryboard(Uri.fromFile(obr))) {
                    _sbCodexZprava.value = t("Storyboard se nepodařilo stáhnout z počítače.")
                    return@launch
                }
                setSbScenar(scenar)

                setSbPomer(if (p.format == "9:16") cz.promptlab.h3video.data.LongMmPomer.NAVYSKU else cz.promptlab.h3video.data.LongMmPomer.NASIRKU)
                obr.delete()

                val data = withContext(Dispatchers.IO) {
                    higgsLauncher().stahniStoryboard(p.id, "data", java.io.File(slozka, "${p.id}_data.json"))
                        ?.let { f -> f.readText().also { f.delete() } }
                }
                val cteni = data?.let { cz.promptlab.h3video.data.SbCodex.cteniZDat(it) }
                val rozbor = cz.promptlab.h3video.data.SbScenar.rozeber(scenar)
                if (cteni != null && rozbor != null && _rewriteState.value !is RewriteState.Busy) {
                    sbObrazekCteni = cteni
                    _sbNeshoda.value = false
                    pouzijScenar(scenar, rozbor, cteni, emptyList(), 0, cz.promptlab.h3video.data.SbPodklady.cteni(_sbFilm.value))

                    val rozdily = cz.promptlab.h3video.data.SbCodex.porovnej(data.orEmpty(), _sbFilm.value.panely)
                    if (rozdily.isNotEmpty()) updateSbFilm { s ->
                        s.copy(nalezy = s.nalezy + rozdily.map { cz.promptlab.h3video.data.SbNalez(0, it) })
                    }
                    pripravPostavyCodexu(data.orEmpty())
                }
            } finally {
                _sbCodexPracuje.value = false
            }
        }
    }

    fun pouzijSbCodexDej(p: cz.promptlab.h3video.data.SbCodex.Polozka) {
        if (_sbCodexPracuje.value || sbKartaPracuje()) return
        _sbCodexPracuje.value = true

        viewModelScope.launch { drzNazivu("codex-dej") {
            try {
                val slozka = sbCodexSlozka()
                val (data, scenar) = withContext(Dispatchers.IO) {
                    val l = higgsLauncher()
                    val d = l.stahniStoryboard(p.id, "data", java.io.File(slozka, "${p.id}_data.json"))?.let { f -> f.readText().also { f.delete() } }
                    val s = l.stahniStoryboard(p.id, "scenar", java.io.File(slozka, "${p.id}_scenar.txt"))?.let { f -> f.readText().also { f.delete() } }
                    d to s
                }
                val cteni = data?.let { cz.promptlab.h3video.data.SbCodex.cteniZDat(it) }
                val rozbor = scenar?.let { cz.promptlab.h3video.data.SbScenar.rozeber(it) }
                if (data == null || scenar.isNullOrBlank() || cteni == null || rozbor == null) {
                    _sbCodexZprava.value = t("Scénář se nepodařilo stáhnout z počítače.")
                    return@launch
                }
                if (_sbFilm.value.zdroj != cz.promptlab.h3video.data.SbZdroj.DEJ) {
                    updateSbFilm { prepniSbZdroj(it, cz.promptlab.h3video.data.sbPrepniZdroj(it, cz.promptlab.h3video.data.SbZdroj.DEJ)) }
                }

                if (_sbFilm.value.dej.trim() != p.napad.trim()) setSbDej(p.napad)
                setSbPomer(if (p.format == "9:16") cz.promptlab.h3video.data.LongMmPomer.NAVYSKU else cz.promptlab.h3video.data.LongMmPomer.NASIRKU)
                pripravPostavyCodexuDej(data)
                nastavMistoDeje(p, data)
                if (_rewriteState.value !is RewriteState.Busy) {
                    sbObrazekCteni = cteni
                    _sbNeshoda.value = false
                    pouzijScenar(scenar, rozbor, cteni, emptyList(), 0, cz.promptlab.h3video.data.SbPodklady.cteni(_sbFilm.value))
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _sbCodexZprava.value = t("Scénář se nepodařilo stáhnout z počítače.")
            } finally {
                _sbCodexPracuje.value = false
            }
        } }
    }

    private fun jeStaraNeboBezRefModu(cesta: String, nase: Set<String>, refMody: List<cz.promptlab.h3video.data.RefModPostava>, bezJmenaPryc: Boolean): Boolean {
        val kp = cz.promptlab.h3video.data.KnihovnaPostav

        val jm = _sbFilm.value.jmenaFotek[cesta]?.let { kp.norm(it) } ?: return bezJmenaPryc
        if (jm !in nase) return true
        return cesta !in _sbFilm.value.refModFotek && refMody.any { kp.norm(it.stitek) == jm }
    }

    private suspend fun nastavMistoDeje(p: cz.promptlab.h3video.data.SbCodex.Polozka, data: String) {
        val popisy = cz.promptlab.h3video.data.SbCodex.popisyDeje(data)
        val chci = cz.promptlab.h3video.data.SbCodex.obrazkyDeje(p)
        val stazene = withContext(Dispatchers.IO) {
            chci.mapNotNull { co ->
                val tmp = sbFilmStore.soubor("misto_${co}_${cz.promptlab.h3video.util.jedinecnyCas()}.part")
                val f = higgsLauncher().stahniStoryboard(p.id, co, tmp) ?: return@mapNotNull null
                val hlava = runCatching { f.inputStream().use { s -> ByteArray(4).also { s.read(it) } } }.getOrNull()
                val ext = if (hlava != null && hlava[0] == 0xFF.toByte() && hlava[1] == 0xD8.toByte()) "jpg" else "png"
                val cil = sbFilmStore.soubor("misto_${co}_${cz.promptlab.h3video.util.jedinecnyCas()}.$ext")
                if (!f.renameTo(cil)) { f.copyTo(cil, overwrite = true); f.delete() }
                val nahled = ImageUtils.loadFileThumb(cil) ?: run { cil.delete(); return@mapNotNull null }
                co to cz.promptlab.h3video.data.LongMmRef(cil, nahled)
            }
        }
        if (stazene.size < chci.size) {
            withContext(Dispatchers.IO) { stazene.forEach { runCatching { it.second.soubor.delete() } } }
            _sbCodexZprava.value = t("Prostředí a rekvizity se stáhly jen zčásti (%d z %d). Zkus Použít znovu.").format(stazene.size, chci.size)
            return
        }
        val stare = _sbFilm.value.souboryMistaDeje
        updateSbFilm { s ->
            s.copy(
                prostrediDeje = stazene.firstOrNull { it.first == "prostredi" }?.second,
                rekvizityDeje = stazene.filter { it.first.startsWith("rekvizita") }.map { it.second },
                popisyDeje = stazene.mapNotNull { (co, r) -> popisy[co]?.let { r.soubor.absolutePath to it } }.toMap(),
                dejMista = if (stazene.isEmpty()) "" else p.napad,
                zadaniUseku = emptyList(),
            )
        }
        withContext(Dispatchers.IO) { stare.forEach { runCatching { it.delete() } } }
    }

    fun removeSbProstrediDeje() = updateSbFilm { s ->
        val f = s.prostrediDeje?.soubor ?: return@updateSbFilm s
        runCatching { f.delete() }
        s.copy(prostrediDeje = null, popisyDeje = s.popisyDeje - f.absolutePath, zadaniUseku = emptyList())
    }

    fun removeSbRekvizituDeje(index: Int) = updateSbFilm { s ->
        val f = s.rekvizityDeje.getOrNull(index)?.soubor ?: return@updateSbFilm s
        runCatching { f.delete() }
        s.copy(rekvizityDeje = s.rekvizityDeje.filterIndexed { i, _ -> i != index }, popisyDeje = s.popisyDeje - f.absolutePath,
            zadaniUseku = emptyList())
    }

    private suspend fun pripravPostavyCodexuDej(data: String) {
        val jmena = cz.promptlab.h3video.data.SbCodex.jmenaPostav(data)
        if (jmena.isEmpty()) return
        val kp = cz.promptlab.h3video.data.KnihovnaPostav
        val nase = jmena.map { kp.norm(it) }.toSet()
        val refMody = withContext(Dispatchers.IO) { runCatching { ComfyClient(settings.serverUrl).refModPostavy() }.getOrNull() }.orEmpty()
        val stare = _sbFilm.value.postavy.filter { f -> jeStaraNeboBezRefModu(f.soubor.absolutePath, nase, refMody, bezJmenaPryc = false) }
        if (stare.isNotEmpty()) {
            val pryc = stare.map { it.soubor.absolutePath }.toSet()
            updateSbFilm { s ->
                s.copy(postavy = s.postavy.filter { it.soubor.absolutePath !in pryc }, zadaniUseku = emptyList(),
                    jmenaFotek = s.jmenaFotek - pryc, jenTvar = s.jenTvar - pryc, refModFotek = s.refModFotek - pryc)
            }
            withContext(Dispatchers.IO) { stare.forEach { runCatching { it.soubor.delete() } } }
        }
        val sFotkou = _sbFilm.value.jmenaFotek.values.map { kp.norm(it) }.toSet()
        val chybi = jmena.filter { kp.norm(it) !in sFotkou }
        if (chybi.isEmpty()) return
        val knihovna = _knihovna.value
        for (jm in chybi) {
            val r = refMody.firstOrNull { kp.norm(it.stitek) == kp.norm(jm) }
            if (r != null) {
                pridejSbPostavuTed(r.stitek, r) { cil ->
                    val b = ComfyClient(settings.serverUrl).refModNahled(r.nazev) ?: return@pridejSbPostavuTed false
                    val j = jpegProCodex(b) ?: return@pridejSbPostavuTed false
                    cil.writeBytes(j); true
                }
                continue
            }
            val k = knihovna.firstOrNull { q -> kp.norm(q.jmeno) == kp.norm(jm) || q.prezdivky.any { kp.norm(it) == kp.norm(jm) } } ?: continue
            val tvar = k.hlavniTvar ?: continue
            pridejSbPostavuTed(k.jmeno, null) { cil -> knihovnaUl.soubor(k, tvar).copyTo(cil, overwrite = true); true }
        }
    }

    private suspend fun pripravPostavyCodexu(data: String) {
        val jmena = cz.promptlab.h3video.data.SbCodex.jmenaPostav(data)
        if (jmena.isEmpty()) return
        val kp = cz.promptlab.h3video.data.KnihovnaPostav
        val nase = jmena.map { kp.norm(it) }.toSet()
        val refMody = withContext(Dispatchers.IO) { runCatching { ComfyClient(settings.serverUrl).refModPostavy() }.getOrNull() }.orEmpty()
        val stare = _sbFilm.value.postavy.filter { f -> jeStaraNeboBezRefModu(f.soubor.absolutePath, nase, refMody, bezJmenaPryc = true) }
        if (stare.isNotEmpty()) {
            updateSbFilm { s ->
                val pryc = stare.map { it.soubor.absolutePath }.toSet()
                s.copy(
                    postavy = s.postavy.filter { it.soubor.absolutePath !in pryc }, zadaniUseku = emptyList(),
                    jmenaFotek = s.jmenaFotek - pryc, jenTvar = s.jenTvar - pryc, refModFotek = s.refModFotek - pryc,
                )
            }
            withContext(Dispatchers.IO) { stare.forEach { runCatching { it.soubor.delete() } } }
        }
        val knihovna = _knihovna.value
        fun vKnihovne(jm: String) = knihovna.any { p -> kp.norm(p.jmeno) == kp.norm(jm) || p.prezdivky.any { kp.norm(it) == kp.norm(jm) } }
        val sFotkou = _sbFilm.value.jmenaFotek.values.map { kp.norm(it) }.toSet()
        val chybi = jmena.filter { !vKnihovne(it) && kp.norm(it) !in sFotkou }
        if (chybi.isEmpty()) return
        chybi.forEach { jm -> refMody.firstOrNull { kp.norm(it.stitek) == kp.norm(jm) }?.let { addSbPostavaZPocitace(it) } }
    }

    fun kopirujSbCodex(p: cz.promptlab.h3video.data.SbCodex.Polozka) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                higgsLauncher().stahniStoryboard(p.id, "scenar", java.io.File(sbCodexSlozka(), "${p.id}_scenar.txt"))?.readText()
            }
            val app = getApplication<Application>()
            if (text.isNullOrBlank()) {
                _sbCodexZprava.value = t("Storyboard se nepodařilo stáhnout z počítače.")
                return@launch
            }
            app.getSystemService(android.content.ClipboardManager::class.java)
                ?.setPrimaryClip(android.content.ClipData.newPlainText("PocketComfy", text))
            if (android.os.Build.VERSION.SDK_INT < 33)
                android.widget.Toast.makeText(app, t("Zkopírováno"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun smazSbCodex(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            higgsLauncher().smazStoryboard(id)
            obnovSbCodex()
        }
    }

    private suspend fun nastavSbStoryboard(uri: Uri): Boolean {
        val cil = sbFilmStore.soubor("storyboard_${cz.promptlab.h3video.util.jedinecnyCas()}.jpg")
        val thumb = withContext(Dispatchers.IO) {
            ImageUtils.importToApp(getApplication(), uri, cil)
        } ?: return false

        val pomerPanelu = withContext(Dispatchers.IO) {
            cz.promptlab.h3video.util.PanelyStoryboardu.bunky(cil)
                ?.filter { !it.prazdna }?.map { it.obdelnik }
                ?.let { cz.promptlab.h3video.data.SbPlatno.pomerPanelu(it) }
        }

        updateSbFilm {
            it.storyboard?.delete()
            val s = bezPlanuScenare(it.copy(storyboard = cil, storyboardNahled = thumb, panely = emptyList(),
                nazev = "", zadaniUseku = emptyList()))
            if (pomerPanelu == null || pomerPanelu == s.pomer) s
            else s.copy(pomer = pomerPanelu,
                megapixely = cz.promptlab.h3video.data.SbPlatno.prepni(s.pomer, pomerPanelu, s.megapixely))
        }
        return true
    }

    fun clearSbStoryboard() = updateSbFilm {
        it.storyboard?.delete()
        bezPlanuScenare(it.copy(storyboard = null, storyboardNahled = null, panely = emptyList(), nazev = "", zadaniUseku = emptyList()))
    }

    private fun bezPlanuScenare(s0: cz.promptlab.h3video.data.SbFilmScene): cz.promptlab.h3video.data.SbFilmScene {

        sbObrazekCteni = null
        _sbNeshoda.value = false
        return bezPlanuScenare2(s0.copy(nalezy = emptyList()))
    }

    private fun bezPlanuScenare2(s: cz.promptlab.h3video.data.SbFilmScene) =

        cz.promptlab.h3video.data.sbBezPlanuScenare(s).copy(hraniceUseku = emptyList())

    private fun prepniSbZdroj(
        s: cz.promptlab.h3video.data.SbFilmScene,
        n: cz.promptlab.h3video.data.SbFilmScene,
    ): cz.promptlab.h3video.data.SbFilmScene {
        if (cz.promptlab.h3video.data.sbPrechodSeScenarem(s.zdroj, n.zdroj)) {
            sbObrazekCteni = null
            _sbNeshoda.value = false
        }
        return n
    }

    private val ukladaniPostav = kotlinx.coroutines.sync.Mutex()

    fun addSbPostava(uri: Uri?) {
        if (uri == null || _sbFilm.value.postavy.size >= cz.promptlab.h3video.data.SbFilmScene.MAX_POSTAV) return
        viewModelScope.launch {
            ukladaniPostav.lock()
            try {
            val cil = sbFilmStore.soubor("postava_${cz.promptlab.h3video.util.jedinecnyCas()}.jpg")
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateSbFilm {
                if (it.postavy.size >= cz.promptlab.h3video.data.SbFilmScene.MAX_POSTAV) it
                else it.copy(postavy = it.postavy + cz.promptlab.h3video.data.LongMmRef(cil, thumb), zadaniUseku = emptyList())
            }
            } finally { ukladaniPostav.unlock() }
        }
    }

    private fun pridejSbPostavuSouborem(
        jmeno: String,

        refMod: cz.promptlab.h3video.data.RefModPostava? = null,
        nacti: (File) -> Boolean,
    ) {
        viewModelScope.launch { pridejSbPostavuTed(jmeno, refMod, nacti) }
    }

    private suspend fun pridejSbPostavuTed(
        jmeno: String, refMod: cz.promptlab.h3video.data.RefModPostava?, nacti: (File) -> Boolean,
    ): Boolean {
        if (_sbFilm.value.postavy.size >= cz.promptlab.h3video.data.SbFilmScene.MAX_POSTAV) return false
        val cil = sbFilmStore.soubor("postava_${cz.promptlab.h3video.util.jedinecnyCas()}.jpg")
        val thumb = withContext(Dispatchers.IO) {
            if (runCatching { nacti(cil) }.getOrDefault(false) && cil.length() > 0) ImageUtils.loadFileThumb(cil) else null
        } ?: run { cil.delete(); return false }
        updateSbFilm {
            if (it.postavy.size >= cz.promptlab.h3video.data.SbFilmScene.MAX_POSTAV) it
            else it.copy(
                postavy = it.postavy + cz.promptlab.h3video.data.LongMmRef(cil, thumb), zadaniUseku = emptyList(),
                jmenaFotek = it.jmenaFotek + (cil.absolutePath to jmeno.trim()).takeIf { jmeno.isNotBlank() }.let { p -> listOfNotNull(p) },
                refModFotek = if (refMod != null) it.refModFotek + (cil.absolutePath to refMod) else it.refModFotek,
            )
        }
        return true
    }

    fun addSbPostavaZKnihovny(p: cz.promptlab.h3video.data.PostavaKnihovny) {
        val tvar = p.hlavniTvar ?: return
        pridejSbPostavuSouborem(p.jmeno) { cil -> knihovnaUl.soubor(p, tvar).copyTo(cil, overwrite = true); true }
    }

    fun addSbPostavaZPocitace(r: cz.promptlab.h3video.data.RefModPostava) {
        viewModelScope.launch {
            val ok = pridejSbPostavuTed(r.stitek, r) { cil ->
                val b = ComfyClient(settings.serverUrl).refModNahled(r.nazev) ?: return@pridejSbPostavuTed false
                val j = jpegProCodex(b) ?: return@pridejSbPostavuTed false
                cil.writeBytes(j); true
            }

            if (!ok) hlaska(
                if (_sbFilm.value.postavy.size >= cz.promptlab.h3video.data.SbFilmScene.MAX_POSTAV)
                    t("Film už má nejvíc postav, kolik jde.")
                else t("Postavu z počítače se nepodařilo načíst. Zkontroluj, že počítač běží.")
            )
        }
    }

    fun removeSbPostava(index: Int) = updateSbFilm {
        val f = it.postavy.getOrNull(index)?.soubor
        f?.delete()
        it.copy(postavy = it.postavy.filterIndexed { i, _ -> i != index }, zadaniUseku = emptyList(),
            jmenaFotek = it.jmenaFotek - (f?.absolutePath ?: ""), jenTvar = it.jenTvar - (f?.absolutePath ?: ""),
            refModFotek = it.refModFotek - (f?.absolutePath ?: ""))
    }

    fun setSbDej(text: String) {

        val stare = _sbFilm.value.souboryMistaDeje
        updateSbFilm { cz.promptlab.h3video.data.SbMistoDeje.poZmeneDeje(it, text).copy(zadaniUseku = emptyList()) }
        val smazat = stare - _sbFilm.value.souboryMistaDeje.toSet()
        if (smazat.isNotEmpty()) viewModelScope.launch(Dispatchers.IO) { smazat.forEach { runCatching { it.delete() } } }
    }

    fun setSbScenar(text: String) = updateSbFilm {

        prepniSbZdroj(it, cz.promptlab.h3video.data.sbNastavScenar(it, text))
    }

    fun vlozSbScenarZeSchranky() {
        val app = getApplication<Application>()
        val text = runCatching {
            app.getSystemService(android.content.ClipboardManager::class.java)?.primaryClip
                ?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(app)?.toString()
        }.getOrNull()
        if (text.isNullOrBlank()) {
            android.widget.Toast.makeText(app, t("Ve schránce není text."), android.widget.Toast.LENGTH_SHORT).show()
        } else {
            setSbScenar(text)
        }
    }

    fun nactiSbScenar(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) { cz.promptlab.h3video.util.TextZeSouboru.nacti(getApplication(), uri) }
            if (text.isNullOrBlank()) {
                android.widget.Toast.makeText(getApplication(), t("V souboru není text."), android.widget.Toast.LENGTH_SHORT).show()
            } else {
                setSbScenar(text)
            }
        }
    }

    fun setSbPomer(v: cz.promptlab.h3video.data.LongMmPomer) = updateSbFilm {
        if (it.pomer == v) it
        else it.copy(pomer = v, zadaniUseku = emptyList(),
            megapixely = cz.promptlab.h3video.data.SbPlatno.prepni(it.pomer, v, it.megapixely))
    }

    fun setSbMegapixely(v: Float) = updateSbFilm { it.copy(megapixely = v) }
    fun setSbModel(v: cz.promptlab.h3video.data.SbModel) = updateSbFilm { it.copy(model = v) }
    fun setSbVernostReferenci(v: String) = updateSbFilm { it.copy(vernostReferenci = v) }
    fun setSbRealismus(v: Boolean) = updateSbFilm { it.copy(realismus = v) }

    fun setSbZamcenaStopa(v: Boolean) = updateSbFilm { s ->
        val s2 = s.copy(zamcenaStopa = v)
        if (!s2.dialogyHiggs || s2.nahravky.isEmpty() || s.zamcenaStopa == v) s2
        else zapamatujDelky(s2).let { prepoctiZadani(it.copy(panely = cz.promptlab.h3video.data.SbDialogy.upravPanely(it))) }
    }
    fun setSbDrziHlas(v: Boolean) = updateSbFilm { it.copy(drziHlas = v) }

    fun setSbHlasovyModel(m: cz.promptlab.h3video.data.HlasovyModel) = updateSbFilm { it.copy(hlasovyModel = m.klic) }

    fun setSbModelRepliky(cislo: Int, index: Int, m: cz.promptlab.h3video.data.HlasovyModel?) = updateSbFilm { s ->
        val k = cz.promptlab.h3video.data.SbDialogy.klic(cislo, index)
        s.copy(modelReplik = if (m == null) s.modelReplik - k else s.modelReplik + (k to m.klic))
    }
    fun setSbSingularityVystup(v: cz.promptlab.h3video.data.SingularityVystup) = updateSbFilm { it.copy(singularityVystup = v) }
    fun setSbRealismusSila(v: Float) {
        if (v.isFinite()) updateSbFilm {
            it.copy(realismusSila = v.coerceIn(
                cz.promptlab.h3video.data.SbFilmScene.REALISMUS_MIN,
                cz.promptlab.h3video.data.SbFilmScene.REALISMUS_MAX,
            ))
        }
    }

    fun setSbDetaily(v: Boolean) = updateSbFilm { it.copy(detaily = v) }
    fun setSbDetailySila(v: Float) {
        if (v.isFinite()) updateSbFilm {
            it.copy(detailySila = v.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX))
        }
    }

    fun addSbLora(soubor: String) {
        if (soubor.isBlank()) return
        val sc = _sbFilm.value
        if (sc.lory.size >= cz.promptlab.h3video.data.SbLory.MAX || sc.lory.any { it.soubor == soubor }) return
        val meta = _editLoras.value.files.firstOrNull { it.name == soubor }?.metadata
        val slovo = (cz.promptlab.h3video.data.LoraTrigger.zMetadat(meta)
            ?: cz.promptlab.h3video.data.H3LoraTriggery.pro(soubor)).orEmpty()
        updateSbFilm { it.copy(lory = it.lory + cz.promptlab.h3video.data.SbLora(soubor, spoustec = slovo)) }
        viewModelScope.launch {

            cz.promptlab.h3video.data.LoraOdAutora.sila(metaLory(soubor))?.let { sila ->
                val v = sila.coerceIn(cz.promptlab.h3video.data.SbLory.MIN_SILA, cz.promptlab.h3video.data.SbLory.MAX_SILA)
                updateSbFilm { s ->
                    s.copy(lory = s.lory.map {
                        if (it.soubor == soubor && it.sila == cz.promptlab.h3video.data.SbLory.VYCHOZI) it.copy(sila = v) else it
                    })
                }
            }
            if (meta != null) return@launch
            val zjisteno = zjistiSpoustec(soubor) ?: return@launch
            updateSbFilm { s ->
                s.copy(lory = s.lory.map { if (it.soubor == soubor && it.spoustec.isBlank()) it.copy(spoustec = zjisteno) else it })
            }
        }
    }

    fun removeSbLora(soubor: String) = updateSbFilm { s -> s.copy(lory = s.lory.filterNot { it.soubor == soubor }) }

    fun setSbLoraSila(soubor: String, v: Float) {
        if (v.isFinite()) updateSbFilm { s ->
            s.copy(lory = s.lory.map {
                if (it.soubor == soubor) it.copy(sila = v.coerceIn(
                    cz.promptlab.h3video.data.SbLory.MIN_SILA, cz.promptlab.h3video.data.SbLory.MAX_SILA,
                )) else it
            })
        }
    }

    fun prociSbLory(naServeru: List<String>) {
        val sc = _sbFilm.value
        val platne = cz.promptlab.h3video.data.SbLory.platne(sc.lory, naServeru)
        if (platne.size != sc.lory.size) updateSbFilm { it.copy(lory = platne) }
    }

    fun pridatHudbu(item: VideoItem, styl: String, podReciDb: Int) {
        val historie = _history.value
        if (!cz.promptlab.h3video.data.jdePridatHudbu(item, true, historie)) return

        if (_sbHudbaUzel.value == false || _sbSpojUzel.value == false) {
            android.widget.Toast.makeText(
                getApplication(), t(cz.promptlab.h3video.comfy.SbHudbaBuilder.CHYBI_BALIK), android.widget.Toast.LENGTH_LONG,
            ).show()
            return
        }

        if (item.id in _hudbaVeFronte.value) return
        _hudbaVeFronte.value = _hudbaVeFronte.value + (item.id to (item.prompt to System.currentTimeMillis()))

        trvaniPrepisu.edit().putInt("hudba_pod_reci", podReciDb).apply()
        android.widget.Toast.makeText(getApplication(), t("Hudba je ve frontě."), android.widget.Toast.LENGTH_SHORT).show()

        val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, historie)
        val upravy = cz.promptlab.h3video.data.FilmVerze.upravyPo(item, cz.promptlab.h3video.data.FilmVerze.HUDBA)
        val zadani = cz.promptlab.h3video.data.SbHudbaZadani(
            zdrojId = item.id,
            koren = koren.id,
            upravy = upravy,
            dialogySoubor = koren.filmNaServeru,
            dialogySlozka = koren.filmSlozka,
            prefix = cz.promptlab.h3video.data.FilmVerze.prefix(koren, upravy),
            soubor = item.filmNaServeru,
            slozka = item.filmSlozka,
            styl = styl.trim(),
            podReciDb = podReciDb.coerceIn(
                cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MIN,
                cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MAX,
            ),
            sekundy = cz.promptlab.h3video.data.delkaProHudbu(koren),
            seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL),
            prompt = item.prompt,
        )
        val p = _params.value.copy(mode = cz.promptlab.h3video.data.FilmVerze.kartaUpravy(item), prompt = item.prompt)
        zaradUpravuFilmu(item.id, QueuedRun(System.nanoTime(), t("Podkresová hudba"), item.displayTitle) {
            GenerationEngine.start(p, emptyList(), sbHudba = zadani)
        })
    }

    private val _hudbaVeFronte = MutableStateFlow<Map<String, Pair<String, Long>>>(emptyMap())
    val hudbaVeFronte: StateFlow<Map<String, Pair<String, Long>>> = _hudbaVeFronte.asStateFlow()

    init {
        viewModelScope.launch {
            _history.collect { h ->
                val ted = System.currentTimeMillis()
                val zbyle = _hudbaVeFronte.value.filter { (_, v) ->
                    val (prompt, kdy) = v
                    ted - kdy < 3_600_000L && h.none { it.sHudbou && it.prompt == prompt && it.createdAt >= kdy }
                }
                if (zbyle.size != _hudbaVeFronte.value.size) _hudbaVeFronte.value = zbyle
            }
        }
    }

    fun hudbaPodReci(): Int = trvaniPrepisu.getInt("hudba_pod_reci", cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_VYCHOZI)
        .coerceIn(cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MIN, cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MAX)

    private val _sbHudbaDostupna = MutableStateFlow(false)
    val sbHudbaDostupna: StateFlow<Boolean> = _sbHudbaDostupna.asStateFlow()
    private val _sbHudbaUzel = MutableStateFlow<Boolean?>(null)

    private val _sbSpojUzel = MutableStateFlow<Boolean?>(null)

    fun overSbHudbu() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val c = ComfyClient(settings.serverUrl)
                fun nabidka(trida: String, pole: String) = c.objectInfo(trida)?.optJSONObject("input")
                    ?.optJSONObject("required")?.nabidka(pole).orEmpty()
                _sbHudbaDostupna.value =
                    cz.promptlab.h3video.comfy.SbHudbaBuilder.LORA in nabidka("LoraLoader", "lora_name") &&
                        cz.promptlab.h3video.comfy.SbHudbaBuilder.CKPT in nabidka("CheckpointLoaderSimple", "ckpt_name")
                _sbHudbaUzel.value = c.objectInfo(cz.promptlab.h3video.comfy.SbHudbaBuilder.DUCK_CLASS) != null
                _sbSpojUzel.value = c.objectInfo(cz.promptlab.h3video.comfy.SbHudbaBuilder.SPOJ_CLASS) != null
            }
        }
    }

    fun doostrit(item: VideoItem, regen: Boolean = false) {
        if (regen && !cz.promptlab.h3video.data.jdeRegen(item, true)) return
        if (!regen && !cz.promptlab.h3video.data.jdeDoostrit(item, true)) return
        if (item.id in _ostreniVeFronte.value) return
        _ostreniVeFronte.value = _ostreniVeFronte.value + (item.id to System.currentTimeMillis())
        android.widget.Toast.makeText(getApplication(),
            if (regen) t("Regenerace 2K je ve frontě.") else t("Doostření je ve frontě."), android.widget.Toast.LENGTH_SHORT).show()
        val zmereno = item.filmSekundy > 0f
        val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, _history.value)
        val upravy = cz.promptlab.h3video.data.FilmVerze.upravyPo(item,
            if (regen) cz.promptlab.h3video.data.FilmVerze.REGEN else cz.promptlab.h3video.data.FilmVerze.OSTRENI)
        val zadani = cz.promptlab.h3video.data.SbOstreniZadani(
            zdrojId = item.id,
            koren = koren.id,
            upravy = upravy,
            prefix = cz.promptlab.h3video.data.FilmVerze.prefix(koren, upravy),
            soubor = item.filmNaServeru,
            slozka = item.filmSlozka,
            rozmery = item.resolution,
            sekundy = (if (zmereno) item.filmSekundy else item.seconds).toDouble(),
            zmereno = zmereno,
            prompt = item.prompt,
            seed = item.seed,
            regen = regen,
            repliky = if (!regen) emptyList() else
                cz.promptlab.h3video.data.FilmVerze.planDialogu(item, _history.value)?.let { plan ->
                    cz.promptlab.h3video.data.TitulkyCasy.radky(plan, koren.casyTitulku)
                        .map { cz.promptlab.h3video.comfy.SbRegenBuilder.Replika(it.od, it.doS, it.kdo, it.text) }
                }.orEmpty(),
        )
        val p = _params.value.copy(mode = cz.promptlab.h3video.data.FilmVerze.kartaUpravy(item), prompt = item.prompt)
        zaradUpravuFilmu(item.id, QueuedRun(System.nanoTime(), if (regen) t("Regenerace 2K") else t("Doostření filmu"), item.displayTitle) {
            GenerationEngine.start(p, emptyList(), sbOstreni = zadani)
        })
    }

    private val _ostreniVeFronte = MutableStateFlow<Map<String, Long>>(emptyMap())
    val ostreniVeFronte: StateFlow<Map<String, Long>> = _ostreniVeFronte.asStateFlow()

    init {
        viewModelScope.launch {
            _history.collect { h ->
                val ted = System.currentTimeMillis()
                val zbyle = _ostreniVeFronte.value.filter { (id, kdy) ->
                    val zdroj = h.firstOrNull { it.id == id }
                    val koren = zdroj?.let { cz.promptlab.h3video.data.FilmVerze.koren(it, h) }
                    ted - kdy < 7_200_000L &&
                        h.none { it.doostreno && it.createdAt >= kdy && (koren == null || it.filmKoren == koren) }
                }
                if (zbyle.size != _ostreniVeFronte.value.size) _ostreniVeFronte.value = zbyle
            }
        }
    }

    private val _sbOstreniDostupne = MutableStateFlow(false)
    val sbOstreniDostupne: StateFlow<Boolean> = _sbOstreniDostupne.asStateFlow()

    private val _sbRegenDostupne = MutableStateFlow(false)
    val sbRegenDostupne: StateFlow<Boolean> = _sbRegenDostupne.asStateFlow()

    fun overSbOstreni() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val c = ComfyClient(settings.serverUrl)
                _sbOstreniDostupne.value =
                    c.objectInfo(cz.promptlab.h3video.comfy.SbOstreniBuilder.RTX_CLASS) != null &&
                        c.objectInfo(cz.promptlab.h3video.comfy.SbOstreniBuilder.ULOZ_CLASS) != null &&
                        c.objectInfo(cz.promptlab.h3video.comfy.SbOstreniBuilder.SPOJ_CLASS) != null

                val r = cz.promptlab.h3video.comfy.SbRegenBuilder
                val lory = c.objectInfo("LoraLoaderModelOnly")?.optJSONObject("input")
                    ?.optJSONObject("required")?.nabidka("lora_name").orEmpty()
                _sbRegenDostupne.value = r.loraVNabidce(lory) &&
                    listOf(r.ZVETSOVAC_CLASS, r.ZAMEK_CLASS, r.MATH_CLASS,
                        cz.promptlab.h3video.comfy.SbOstreniBuilder.ULOZ_CLASS,
                        cz.promptlab.h3video.comfy.SbOstreniBuilder.SPOJ_CLASS).all { c.objectInfo(it) != null }
            }
        }
    }

    fun postprodukce(item: VideoItem, druh: String, styl: String = cz.promptlab.h3video.comfy.SbPostprodukceBuilder.STYL_VYCHOZI) {
        val b = cz.promptlab.h3video.comfy.SbPostprodukceBuilder
        val v = cz.promptlab.h3video.data.FilmVerze
        val historie = _history.value
        val titulky = druh == b.DRUH_TITULKY
        if (titulky && !v.jdeTitulky(item, historie)) return
        if (!titulky && !v.jdeAkcniStrih(item, historie)) return
        val vstup = if (titulky) v.predekBezTitulku(item, historie) ?: return else item
        if (vstup.id in _postVeFronte.value) return
        val plan = v.planDialogu(item, historie) ?: return
        val koren = v.korenItem(item, historie)
        _postVeFronte.value = _postVeFronte.value + (vstup.id to System.currentTimeMillis())
        android.widget.Toast.makeText(
            getApplication(), if (titulky) t("Titulky jsou ve frontě.") else t("Akční střih je ve frontě."),
            android.widget.Toast.LENGTH_SHORT,
        ).show()
        val krok = if (titulky) "${v.TITULKY}-$styl" else v.AKCE
        val zadani = cz.promptlab.h3video.data.SbPostprodukceZadani(
            druh = druh,
            zdrojId = vstup.id,
            soubor = vstup.filmNaServeru,
            slozka = vstup.filmSlozka,
            koren = koren.id,
            upravy = v.upravyPo(vstup, krok),

            plan = cz.promptlab.h3video.data.SbPlanDialogu.proUzel(
                if (titulky) cz.promptlab.h3video.data.TitulkyCasy.planProUzel(
                    plan, cz.promptlab.h3video.data.TitulkyCasy.radky(plan, koren.casyTitulku),
                ) else plan,
            ),
            zvukKoren = if (koren.filmNaServeru.isNotBlank())
                cz.promptlab.h3video.comfy.SbHudbaBuilder.zVystupu(koren.filmNaServeru, koren.filmSlozka) else "",
            styl = styl,
            sekundy = (if (vstup.filmSekundy > 0f) vstup.filmSekundy else vstup.seconds).toDouble(),
            prompt = vstup.prompt,
            seed = vstup.seed,
        )
        val p = _params.value.copy(mode = cz.promptlab.h3video.data.FilmVerze.kartaUpravy(vstup), prompt = vstup.prompt)
        zaradUpravuFilmu(vstup.id, QueuedRun(System.nanoTime(), if (titulky) t("Titulky") else t("Akční střih"), vstup.displayTitle) {
            GenerationEngine.start(p, emptyList(), sbPost = zadani)
        })
    }

    fun pridatRuchy(item: VideoItem) {
        val v = cz.promptlab.h3video.data.FilmVerze
        if (!v.jdeRuchy(item) || item.id in _postVeFronte.value) return
        val koren = v.korenItem(item, _history.value)
        _postVeFronte.value = _postVeFronte.value + (item.id to System.currentTimeMillis())
        android.widget.Toast.makeText(getApplication(), t("Ruchy jsou ve frontě."), android.widget.Toast.LENGTH_SHORT).show()
        val zadani = cz.promptlab.h3video.data.SbPostprodukceZadani(
            druh = cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_RUCHY,
            zdrojId = item.id, soubor = item.filmNaServeru, slozka = item.filmSlozka,
            koren = koren.id, upravy = v.upravyPo(item, v.RUCHY), plan = "",
            sekundy = (if (item.filmSekundy > 0f) item.filmSekundy else item.seconds).toDouble(),
            prompt = item.prompt, seed = item.seed,
        )
        val p = _params.value.copy(mode = v.kartaUpravy(item), prompt = item.prompt)
        zaradUpravuFilmu(item.id, QueuedRun(System.nanoTime(), t("Ruchy"), item.displayTitle) {
            GenerationEngine.start(p, emptyList(), sbPost = zadani)
        })
    }

    fun setCasTitulku(item: VideoItem, index: Int, od: Double, doS: Double) {
        val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, _history.value)
        historyStore.update(koren.copy(
            casyTitulku = cz.promptlab.h3video.data.TitulkyCasy.sRucnim(koren.casyTitulku, index, od, doS),
        ))
        refreshHistory()
    }

    fun vratCasyTitulku(item: VideoItem) {
        val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, _history.value)
        historyStore.update(koren.copy(casyTitulku = cz.promptlab.h3video.data.TitulkyCasy.bezRucnich(koren.casyTitulku)))
        refreshHistory()
    }

    fun ulozTitulkyFilmuSrt(item: VideoItem) {
        val historie = _history.value
        val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, historie)
        val plan = cz.promptlab.h3video.data.FilmVerze.planDialogu(item, historie) ?: return
        val srt = cz.promptlab.h3video.data.TitulkyCasy.srt(cz.promptlab.h3video.data.TitulkyCasy.radky(plan, koren.casyTitulku))
        if (srt.isBlank()) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val zaklad = (koren.title.ifBlank { koren.filmNaServeru.substringBeforeLast('.') })
                        .replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(40).ifBlank { "film" }
                    val jmeno = zaklad + "_titulky_v1.srt"
                    val f = java.io.File(getApplication<Application>().cacheDir, jmeno)
                    f.writeText(srt)
                    cz.promptlab.h3video.util.MediaSaver.save3dToDownloads(getApplication(), f, jmeno).also { f.delete() }
                }.getOrDefault(false)
            }
            android.widget.Toast.makeText(
                getApplication(),
                if (ok) t("Titulky jsou ve Stažených souborech.") else t("Titulky se nepodařilo uložit."),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private val _postVeFronte = MutableStateFlow<Map<String, Long>>(emptyMap())
    val postVeFronte: StateFlow<Map<String, Long>> = _postVeFronte.asStateFlow()

    private val _retez = MutableStateFlow<RetezUprav?>(null)
    val retezUprav: StateFlow<RetezUprav?> = _retez.asStateFlow()

    init {
        viewModelScope.launch {
            _history.collect { h ->
                val ted = System.currentTimeMillis()
                val zbyle = _postVeFronte.value.filter { (id, kdy) ->
                    ted - kdy < 7_200_000L && h.none { it.filmRodic == id && it.createdAt >= kdy }
                }
                if (zbyle.size != _postVeFronte.value.size) _postVeFronte.value = zbyle
            }
        }

        GenerationEngine.mezikrok = { jeMezikrokRetezu(it) }
        viewModelScope.launch {
            GenerationEngine.state.collect { st ->
                if (st is GenState.Done) dalsiKrokRetezu(st.item)
                if (st !is GenState.Failed) return@collect

                if (_retez.value?.zdrojId == GenerationEngine.rodicBehu) _retez.value = null
                val id = GenerationEngine.rodicBehu.takeIf { it.isNotBlank() } ?: return@collect
                _hudbaVeFronte.value = _hudbaVeFronte.value - id
                _ostreniVeFronte.value = _ostreniVeFronte.value - id
                _postVeFronte.value = _postVeFronte.value - id
            }
        }
    }

    data class RetezUprav(
        val zdrojId: String, val kroky: List<String>, val hudbaStyl: String, val podReciDb: Int, val stylTitulku: String,
        val stylAkce: String = cz.promptlab.h3video.comfy.SbPostprodukceBuilder.AKCE_NARAZ,

        val krok: String = "", val poradi: Int = 1, val celkem: Int = 1,
    )

    private var retezFronta: Set<Long> = emptySet()

    fun popisRetezu(r: RetezUprav): String {
        val v = cz.promptlab.h3video.data.FilmVerze
        val nazev = when (r.krok) {
            v.HUDBA -> t("Podkresová hudba")
            v.RUCHY -> t("Ruchy")
            v.OSTRENI -> t("Doostření filmu")
            v.REGEN -> t("Regenerace 2K")
            v.AKCE -> t("Akční střih")
            v.TITULKY -> t("Titulky")
            else -> ""
        }
        return t("Dokončení filmu – krok %d ze %d").format(r.poradi, r.celkem) + if (nazev.isNotBlank()) ": $nazev" else ""
    }

    fun jeMezikrokRetezu(item: VideoItem): Boolean {
        val r = _retez.value ?: return false
        if (r.zdrojId == item.id) return true
        if (item.filmRodic != r.zdrojId) return false
        return zbyvajiciKroky(_history.value.firstOrNull { it.id == item.id } ?: item, r).isNotEmpty()
    }

    private fun zbyvajiciKroky(item: VideoItem, r: RetezUprav): List<String> {
        val historie = _history.value
        val v = cz.promptlab.h3video.data.FilmVerze
        return r.kroky.dropWhile { k ->
            when (k) {
                v.OSTRENI -> !cz.promptlab.h3video.data.jdeDoostrit(item, _sbOstreniDostupne.value)
                v.REGEN -> !cz.promptlab.h3video.data.jdeRegen(item, _sbRegenDostupne.value)
                v.RUCHY -> !(_sbRuchyDostupne.value && v.jdeRuchy(item))
                v.AKCE -> !v.jdeAkcniStrih(item, historie)
                v.TITULKY -> !v.jdeTitulky(item, historie)
                else -> false
            }
        }
    }

    fun zastavBeh() {
        val id = GenerationEngine.rodicBehu

        retezFronta.forEach { RunQueue.remove(it) }
        retezFronta = emptySet()
        GenerationEngine.cancel()
        _retez.value = null
        if (id.isNotBlank()) {
            _hudbaVeFronte.value = _hudbaVeFronte.value - id
            _ostreniVeFronte.value = _ostreniVeFronte.value - id
            _postVeFronte.value = _postVeFronte.value - id
        }
    }

    fun dokoncitVse(item: VideoItem, kroky: Set<String>, hudbaStyl: String, podReciDb: Int, stylTitulku: String, stylAkce: String) {
        val v = cz.promptlab.h3video.data.FilmVerze
        val poradi = listOf(v.HUDBA, v.RUCHY, v.OSTRENI, v.REGEN, v.AKCE, v.TITULKY).filter { it in kroky }
        if (poradi.isEmpty()) return

        if (_retez.value != null) {
            if (GenerationEngine.isRunning || RunQueue.queue.value.isNotEmpty()) {
                android.widget.Toast.makeText(getApplication(), t("Dokončení filmu ještě běží. Počkej, až doběhne, nebo ho zastav."), android.widget.Toast.LENGTH_LONG).show()
                return
            }
            _retez.value = null
        }
        val r = RetezUprav(item.id, poradi.drop(1), hudbaStyl, podReciDb, stylTitulku, stylAkce,
            krok = poradi.first(), poradi = 1, celkem = poradi.size)
        _retez.value = r
        spustKrok(item, poradi.first(), r)
    }

    private fun spustKrok(item: VideoItem, krok: String, r: RetezUprav) {
        val pred = RunQueue.queue.value.map { it.id }.toSet()
        try { spustKrokUvnitr(item, krok, r) } finally {
            retezFronta = RunQueue.queue.value.map { it.id }.toSet() - pred
        }
    }

    private fun spustKrokUvnitr(item: VideoItem, krok: String, r: RetezUprav) {
        val v = cz.promptlab.h3video.data.FilmVerze
        val b = cz.promptlab.h3video.comfy.SbPostprodukceBuilder
        when (krok) {
            v.HUDBA -> pridatHudbu(item, r.hudbaStyl, r.podReciDb)
            v.OSTRENI -> doostrit(item)
            v.REGEN -> doostrit(item, regen = true)
            v.RUCHY -> pridatRuchy(item)
            v.AKCE -> postprodukce(item, b.DRUH_AKCE, r.stylAkce)
            v.TITULKY -> postprodukce(item, b.DRUH_TITULKY, r.stylTitulku)
        }
    }

    private fun dalsiKrokRetezu(hotovo: VideoItem) {
        val r = _retez.value ?: return
        if (hotovo.filmRodic != r.zdrojId) return
        val item = _history.value.firstOrNull { it.id == hotovo.id } ?: hotovo
        val zbyva = zbyvajiciKroky(item, r)
        retezFronta = emptySet()
        if (zbyva.isEmpty()) { _retez.value = null; return }
        val preskoceno = r.kroky.size - zbyva.size
        val dalsi = r.copy(zdrojId = item.id, kroky = zbyva.drop(1), krok = zbyva.first(),
            poradi = r.poradi + 1, celkem = r.celkem - preskoceno)
        _retez.value = dalsi
        spustKrok(item, zbyva.first(), dalsi)
    }

    private val _sbAkceDostupna = MutableStateFlow(false)
    val sbAkceDostupna: StateFlow<Boolean> = _sbAkceDostupna.asStateFlow()
    private val _sbTitulkyDostupne = MutableStateFlow(false)
    val sbTitulkyDostupne: StateFlow<Boolean> = _sbTitulkyDostupne.asStateFlow()

    private val _sbRuchyDostupne = MutableStateFlow(false)
    val sbRuchyDostupne: StateFlow<Boolean> = _sbRuchyDostupne.asStateFlow()

    fun overSbPostprodukci() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val c = ComfyClient(settings.serverUrl)
                _sbAkceDostupna.value = c.objectInfo(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.AKCE_CLASS) != null
                _sbTitulkyDostupne.value = c.objectInfo(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.TITULKY_CLASS) != null
                _sbRuchyDostupne.value = c.objectInfo(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.RUCHY_CLASS) != null
            }
        }
    }

    fun setSbKrokyKvalita(v: Int) = updateSbFilm {
        it.copy(krokyKvalita = v.coerceIn(
            cz.promptlab.h3video.data.SbFilmScene.KVALITA_MIN_KROKU,
            cz.promptlab.h3video.data.SbFilmScene.KVALITA_MAX_KROKU,
        ))
    }

    fun setSbZdroj(v: cz.promptlab.h3video.data.SbZdroj) = updateSbFilm {

        prepniSbZdroj(it, cz.promptlab.h3video.data.sbVyberVolbu(it, v))
    }

    fun setSbCil(sekundy: Int) = updateSbFilm { it.copy(cilSekund = sekundy) }

    fun navrhnoutSbZabery(pokracovat: Boolean = false) {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _sbFilm.value
        zacniSbBeh(SbAkce.NAVRH)
        if (s.dej.isBlank()) {
            _rewriteState.value = RewriteState.Fail(t("Napiš, o čem má film být."), PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)

        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(s)
        _planAkce.value = PlanAkce(listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.NAVRH)) +
            (if (pokracovat) List(odhadUseku()) { cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU) } else emptyList()))
        viewModelScope.launch { try {
            val vysledek = withContext(Dispatchers.IO) {
                sClaudem { odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    var text = ""
                    cz.promptlab.h3video.beh.PredkrokyFilmu.navrhZaberu(
                        s, cz.promptlab.h3video.beh.KomfyUzly(client),
                        { _, f, jmeno -> client.uploadImage(f.readBytes(), jmeno) },
                        { wf, uzel, k -> spustPrepisAPockej(client, wf, uzel, krok = k).also { text = it } },
                    )
                    text
                } }
            }
            vysledek.onSuccess { text ->
                if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otisk)) {
                    _rewriteState.value = RewriteState.Idle
                    return@onSuccess
                }
                val plan = cz.promptlab.h3video.data.SbFilmPlan.naplanujNavrh(text, s.cilSekund, s.dej)
                if (plan.panely.isEmpty()) {
                    _rewriteState.value = RewriteState.Fail(
                        t("Záběry se nepodařilo navrhnout. Zkus to znovu."), PraceNaPromptu.VYLEPSENI,
                    )
                } else {
                    updateSbFilm {
                        cz.promptlab.h3video.data.SbPodklady.poCteni(it.copy(panely = plan.panely, delkyStoryboardu = emptyMap(),
                            nazev = cz.promptlab.h3video.data.SbFilmPlan.precti(text).nazev.orEmpty(),
                            casyZeStoryboardu = false, zadaniUseku = emptyList(), hlasy = plan.hlasy, vzhled = plan.vzhled,
                            hudbaStyl = plan.hudbaStyl ?: it.hudbaStyl, nalezy = emptyList(),

                            kontinuita = cz.promptlab.h3video.data.SbFilmPlan.precti(text).kontinuita.orEmpty()
                                .takeUnless { k -> cz.promptlab.h3video.data.SbNavaznost.jedenZaber(k) }.orEmpty()), otisk)
                    }
                    if (pokracovat) dopisPromptySb(1) else _rewriteState.value = RewriteState.Idle
                }
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
                )
            }
        } finally { _planAkce.value = null } }
    }

    fun setSbPanelSekundy(index: Int, sekundy: Double) = updateSbFilm { s ->
        val cislo = s.panely.getOrNull(index)?.cislo
        s.copy(

            delkyStoryboardu = if (cislo != null && s.delkyStoryboardu.containsKey(cislo))
                s.delkyStoryboardu + (cislo to sekundy.coerceIn(
                    cz.promptlab.h3video.data.SbFilmPlan.MIN_PANEL_S, cz.promptlab.h3video.data.SbFilmPlan.MAX_USEK_S,
                )) else s.delkyStoryboardu,
            panely = s.panely.mapIndexed { i, p ->
                if (i == index) p.copy(sekundy = sekundy.coerceIn(
                    cz.promptlab.h3video.data.SbFilmPlan.MIN_PANEL_S,
                    cz.promptlab.h3video.data.SbFilmPlan.MAX_USEK_S,
                )) else p
            },

            zadaniUseku = emptyList(), hraniceUseku = emptyList(),
        )
    }

    fun setSbPanelRepliky(index: Int, text: String) = updateSbFilm { s ->
        s.copy(panely = s.panely.mapIndexed { i, p ->
            if (i != index) p
            else {

                val stejne = cz.promptlab.h3video.data.SbFilmPrepis.repliky(text).size ==
                    cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).size
                p.copy(repliky = text, podani = if (stejne) p.podani else "")
            }
        }, zadaniUseku = emptyList()).let { n -> bezNalezu(n, index) }
    }

    fun setSbPanelPodani(index: Int, text: String) = updateSbFilm { s ->
        s.copy(panely = s.panely.mapIndexed { i, p -> if (i == index) p.copy(podani = text) else p }, zadaniUseku = emptyList())
    }

    fun setSbPodaniRepliky(cislo: Int, index: Int, text: String) = updateSbFilm { s ->
        s.copy(panely = s.panely.map { p ->
            if (p.cislo != cislo) p else {
                val n = cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).size.coerceAtLeast(index + 1)
                val pod = (if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() })
                    .let { it + List((n - it.size).coerceAtLeast(0)) { "" } }.toMutableList()
                pod[index] = text.trim()
                p.copy(podani = if (pod.all { it.isBlank() }) "" else pod.joinToString("; "))
            }
        }, zadaniUseku = emptyList())
    }

    fun setSbPanelZvuk(index: Int, text: String) = updateSbFilm { s ->
        s.copy(panely = s.panely.mapIndexed { i, p -> if (i == index) p.copy(zvuk = text) else p }, zadaniUseku = emptyList())
    }

    fun ulozSbTitulky() {
        val s = _sbFilm.value
        val srt = cz.promptlab.h3video.data.SbScenar.srt(s.panely, s.strih, s.hraniceUseku)
        if (srt.isBlank()) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val jmeno = s.nazev.ifBlank { "film" }.replace(Regex("""[^\p{L}\p{N}]+"""), "_").trim('_').take(40)
                        .ifBlank { "film" } + "_texty_v1.srt"
                    val f = java.io.File(getApplication<Application>().cacheDir, jmeno)
                    f.writeText(srt)
                    cz.promptlab.h3video.util.MediaSaver.save3dToDownloads(getApplication(), f, jmeno).also { f.delete() }
                }.getOrDefault(false)
            }
            android.widget.Toast.makeText(
                getApplication(),
                if (ok) t("Titulky jsou ve Stažených souborech.") else t("Titulky se nepodařilo uložit."),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun precistSbScenar() {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _sbFilm.value
        val obr = s.storyboard ?: return
        zacniSbBeh(SbAkce.CTENI)
        if (s.scenar.isBlank()) {
            _rewriteState.value = RewriteState.Fail(t("Vlož scénář."), PraceNaPromptu.VYLEPSENI)
            return
        }
        val rozbor = cz.promptlab.h3video.data.SbScenar.rozeber(s.scenar)
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)

        val otisk = cz.promptlab.h3video.data.otiskScenare(s.scenar)
        val otiskPodkladu = cz.promptlab.h3video.data.SbPodklady.cteni(s)
        val zPameti = sbCteniModelem.takeIf { it?.first == otisk }?.second
        val krokCteni = listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_CELE)) +
            (if (zPameti == null) listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.NAVRH)) else emptyList())

        _planAkce.value = PlanAkce(krokCteni)
        val nerozdeleno = t("Scénář se nepodařilo rozdělit na okna. Očísluj je (OKNO 1, OKNO 2…).")
        var claudeCteni: cz.promptlab.h3video.data.SbScenarCteni? = null
        viewModelScope.launch { try {
            val vysledek = withContext(Dispatchers.IO) {
                sClaudem { odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val v = cz.promptlab.h3video.beh.PredkrokyCteni.prectiScenar(s.scenar, obr.readBytes(), cteniServer(client), zPameti)
                    v.claudeZprava?.let { _claudeZprava.value = it }
                    claudeCteni = v.claude
                    Triple(v.text, rozbor, v.modelem)
                } }
            }
            vysledek.onSuccess { (text, rozborA, modelemB) ->
                if (modelemB != null) sbCteniModelem = cz.promptlab.h3video.data.otiskScenare(s.scenar) to modelemB

                if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otiskPodkladu)) {
                    _rewriteState.value = RewriteState.Idle
                    return@onSuccess
                }

                val scenar = claudeCteni ?: cz.promptlab.h3video.data.SbScenarModel.vyber(rozborA, modelemB)
                if (scenar == null) {
                    _rewriteState.value = RewriteState.Fail(nerozdeleno, PraceNaPromptu.VYLEPSENI)
                    return@onSuccess
                }

                val rozdily = if (rozborA != null && modelemB != null && scenar === rozborA)
                    cz.promptlab.h3video.data.SbScenarModel.rozdily(rozborA, modelemB) else emptyList()
                sbObrazekCteni = text
                _sbNeshoda.value = rozdily.isNotEmpty() && scenar === rozborA
                pouzijScenar(s.scenar, scenar, text, rozdily.map { cz.promptlab.h3video.data.SbNalez(0, it) }, krokCteni.size, otiskPodkladu)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
                )
            }
        } finally { _planAkce.value = null } }
    }

    private fun precistSbStoryboardClaudem() {
        val s = _sbFilm.value
        val obr = s.storyboard ?: return
        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(s)
        val pokyn = s.scenar.trim().takeIf { it.isNotBlank() && cz.promptlab.h3video.data.sbJenPokyn(it) }
        zacniSbBeh(SbAkce.CTENI)
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        val kroky = listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_CELE),
            cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.NAVRH))
        _planAkce.value = PlanAkce(kroky)
        var duvod: String? = null
        viewModelScope.launch { try {
            val vysledek = withContext(Dispatchers.IO) {
                sClaudem { odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val v = cz.promptlab.h3video.beh.PredkrokyCteni.prectiListClaudem(obr.readBytes(), pokyn, cteniServer(client)) {
                        upravPlan { p -> p.copy(k = 1, krokOd = System.currentTimeMillis(), krokZacatek = System.currentTimeMillis()) }
                    }
                    val cteniListu = v.cteni
                    val celek = v.celek
                    if (celek == null || cteniListu == null) { duvod = v.duvod ?: _claudeZprava.value; return@odolne null }
                    celek to cteniListu
                } }
            }
            vysledek.onSuccess { par ->
                if (par == null) {
                    _claudeZprava.value = t("Claude list nepřečetl (%s) — četla ho appka.").format(duvod ?: t("neodpověděl"))
                    _rewriteState.value = RewriteState.Idle
                    _planAkce.value = null
                    precistSbStoryboard(bezClauda = true)
                    return@onSuccess
                }
                val (celek, cteni) = par
                sbObrazekCteni = celek
                _sbNeshoda.value = false

                pouzijScenar("", cteni, celek, emptyList(), kroky.size, otisk)
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
                )
            }
        } finally { if (_rewriteState.value !is RewriteState.Busy) _planAkce.value = null } }
    }

    private var sbCteniModelem: Pair<Int, cz.promptlab.h3video.data.SbScenarCteni>? = null
    private var sbObrazekCteni: String? = null

    private var sbPosledniCteni: Pair<String, cz.promptlab.h3video.data.SbCteniTok.Vysledek>? = null

    private suspend fun pouzijScenar(
        textScenare: String, scenar: cz.promptlab.h3video.data.SbScenarCteni, cteniObrazku: String,
        dalsiNalezy: List<cz.promptlab.h3video.data.SbNalez>, krokOd: Int,

        otiskPodkladu: String,
    ) {
        if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otiskPodkladu)) {
            _rewriteState.value = RewriteState.Idle
            return
        }

        val cteni = cz.promptlab.h3video.beh.PredkrokyCteni
        if (cteni.pouzijScenar(_sbFilm.value, textScenare, scenar, cteniObrazku, dalsiNalezy, otiskPodkladu) == null) {
            _rewriteState.value = RewriteState.Fail(cteni.NEROZDELENO, PraceNaPromptu.VYLEPSENI)
            return
        }
        updateSbFilm { cteni.pouzijScenar(it, textScenare, scenar, cteniObrazku, dalsiNalezy, otiskPodkladu) ?: it }

        if (krokOd >= 0) _rewriteState.value = RewriteState.Idle
    }

    private val _sbNeshoda = MutableStateFlow(false)
    val sbNeshoda: StateFlow<Boolean> = _sbNeshoda.asStateFlow()

    fun sbLzeCteniModelem(): Boolean {
        val s = _sbFilm.value
        return _sbNeshoda.value && s.zdroj == cz.promptlab.h3video.data.SbZdroj.SCENAR && sbObrazekCteni != null &&
            sbCteniModelem?.first == cz.promptlab.h3video.data.otiskScenare(s.scenar)
    }

    fun pouzijCteniModelem() {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _sbFilm.value
        val b = sbCteniModelem?.takeIf { it.first == cz.promptlab.h3video.data.otiskScenare(s.scenar) }?.second ?: return
        val obraz = sbObrazekCteni ?: return
        zacniSbBeh(SbAkce.CTENI)
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        _planAkce.value = null
        _sbNeshoda.value = false
        viewModelScope.launch { try {

            withContext(Dispatchers.IO) { odolne { zajistiComfy(ComfyClient(settings.serverUrl)) } }
            pouzijScenar(s.scenar, b, obraz, emptyList(), 0, cz.promptlab.h3video.data.SbPodklady.cteni(s))
        } finally { _planAkce.value = null } }
    }

    fun setSbPanelPopis(index: Int, text: String) = updateSbFilm { s ->
        s.copy(panely = s.panely.mapIndexed { i, p -> if (i == index) p.copy(popis = text) else p }, zadaniUseku = emptyList())
    }

    private fun bezNalezu(s: cz.promptlab.h3video.data.SbFilmScene, index: Int) =
        s.panely.getOrNull(index)?.cislo?.let { c -> s.copy(nalezy = s.nalezy.filterNot { it.cislo == c }) } ?: s

    fun smazSbPanel(index: Int) = updateSbFilm { s0 ->
        val s = bezNalezu(s0, index)
        s.copy(

            panely = s.panely.filterIndexed { i, _ -> i != index },
            zadaniUseku = emptyList(),
        )
    }

    private fun kroRadku(pocet: Int): List<cz.promptlab.h3video.data.KrokAkce> =
        if (pocet <= 0) emptyList()
        else listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = pocet))

    fun precistSbStoryboard(pokracovat: Boolean = false, bezClauda: Boolean = false) {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _sbFilm.value
        val obr = s.storyboard ?: return
        if (_claudePise.value && !bezClauda && !pokracovat) { precistSbStoryboardClaudem(); return }

        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(s)

        val pokyn = s.scenar.trim().takeIf { it.isNotBlank() && cz.promptlab.h3video.data.sbJenPokyn(it) }
        val otiskListu = cz.promptlab.h3video.data.SbPodklady.cteni(s.copy(scenar = ""))
        val zPameti = sbPosledniCteni?.takeIf { pokyn != null && it.first == otiskListu }?.second
        zacniSbBeh(SbAkce.CTENI)
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)

        val minuleRadku = trvaniPrepisu.getInt("odhad_posledni_radky", 2)

        val minuleNavic = trvaniPrepisu.getInt("odhad_posledni_navic", 4)
        val predpoklad = if (minuleNavic > 0) listOf(
            cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = minuleNavic, predpoklad = true),
        ) else emptyList()

        val prompty = if (pokracovat) List(odhadUseku()) { cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU) } else emptyList()
        _planAkce.value = PlanAkce(

            if (zPameti != null) listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = 1, predpoklad = true)) + prompty
            else listOf(cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_CELE)) + kroRadku(minuleRadku) + predpoklad + prompty,
        )
        viewModelScope.launch { try {
            val vysledek = withContext(Dispatchers.IO) {
                sClaudem { odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val prubeh = object : cz.promptlab.h3video.data.SbCteniTok.Prubeh {
                        override fun radku(pocet: Int) {
                            trvaniPrepisu.edit().putInt("odhad_posledni_radky", pocet).apply()
                            upravPlan { it.copy(kroky = it.kroky.take(1) + kroRadku(pocet) + it.kroky.filter { k -> k.predpoklad } + prompty) }
                        }
                        override fun krokNavic(): Int = davka(1)
                        override fun davka(pocet: Int): Int {

                            val pl = _planAkce.value
                            val p = pl?.kroky?.indexOfFirst { it.predpoklad } ?: -1
                            if (pl != null && p >= 0) {
                                val zbyva = pl.kroky[p].pocet - pocet
                                val novy = cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = pocet)
                                upravPlan {
                                    it.copy(kroky = it.kroky.take(p) + novy +
                                        (if (zbyva > 0) listOf(it.kroky[p].copy(pocet = zbyva)) else emptyList()) + it.kroky.drop(p + 1))
                                }
                                return p
                            }
                            val k = _planAkce.value?.kroky?.count { it.typ != cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU } ?: 0
                            upravPlan { it.copy(kroky = it.kroky.take(k) + cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.CTENI_RADEK, pocet = pocet) + it.kroky.drop(k)) }
                            return k
                        }
                    }
                    val cteni = cz.promptlab.h3video.beh.PredkrokyCteni.prectiStoryboard(
                        cz.promptlab.h3video.util.ObrazStoryboardu(obr), cteniServer(client), prubeh, pokyn, zPameti,
                    )
                    sbPosledniCteni = otiskListu to cteni.v0
                    cteni.v
                } }
            }

            _planAkce.value?.let { pl ->
                if (vysledek.isSuccess && zPameti == null) trvaniPrepisu.edit().putInt(
                    "odhad_posledni_navic",
                    pl.kroky.drop(2).filter { it.typ == cz.promptlab.h3video.data.TypKroku.CTENI_RADEK && !it.predpoklad && it.trvaniS != null }
                        .sumOf { it.pocet.coerceAtLeast(1) },
                ).apply()
                upravPlan { it.copy(kroky = it.kroky.filterNot { k -> k.predpoklad }) }
            }
            vysledek.onSuccess { v ->
                val sestaveno = cz.promptlab.h3video.data.SbCteniTok.sestav(v)
                val (cteni, plan, nalezy) = sestaveno
                val poRadcich = v.poRadcich
                if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otisk)) {
                    _rewriteState.value = RewriteState.Idle
                } else if (plan.panely.isEmpty()) {
                    _rewriteState.value = RewriteState.Fail(
                        t("Storyboard se nepodařilo přečíst. Zkus to znovu."), PraceNaPromptu.VYLEPSENI,
                    )
                } else {

                    updateSbFilm { cz.promptlab.h3video.beh.PredkrokyCteni.poCteniStoryboardu(it, v, otisk) ?: it }

                    if (pokracovat) dopisPromptySb(_planAkce.value?.kroky?.count { it.typ != cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU }
                        ?: (1 + (if (poRadcich && (cteni.radku ?: 0) > 0) 1 else 0)))
                    else _rewriteState.value = RewriteState.Idle
                }
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
                )
            }
        } finally { _planAkce.value = null } }
    }

    private fun natocitSbFilm() {
        val s = _sbFilm.value
        if (_rewriteState.value is RewriteState.Busy) return
        if (cz.promptlab.h3video.data.sbFilmProblem(s) != null) return
        val p = _params.value
        settings.save(p)
        val pevny = cz.promptlab.h3video.data.PevnySeed.proBeh(pevnySeedPristiBeh, p.mode)
        if (pevny != null) pevnySeedPristiBeh = null
        val pb = cz.promptlab.h3video.data.PevnySeed.params(p, pevny)
        val zadaniKarty = snimekKarty(p.mode)
        if (GenerationEngine.isRunning || RunQueue.queue.value.isNotEmpty()) {
            viewModelScope.launch {
                val snimek = withContext(Dispatchers.IO) { snimekVstupu() }
                RunQueue.add(seZadanimKarty(seSnimkem(RunQueue.trvale(makeRunner(pb), snimek), snimek), zadaniKarty))
            }
            return
        }
        RunQueue.add(seZadanimKarty(makeRunner(pb), zadaniKarty))
    }

    fun setSbZadaniUseku(index: Int, text: String) = updateSbFilm { s ->
        val s2 = s.copy(zadaniUseku = s.zadaniUseku.mapIndexed { i, z -> if (i == index) text else z })

        val x = runCatching { cz.promptlab.h3video.data.SbPromptyTok.useky(s2, stopyPromptu(s2), kontextPrepisu(s2), settings.claudePise).getOrNull(index) }.getOrNull()
        if (x == null || text.isBlank()) s2
        else s2.copy(pametPromptu = cz.promptlab.h3video.data.SbPametPromptu.pridej(
            s2.pametPromptu, cz.promptlab.h3video.data.SbPametPromptu(x.klic, x.nahrani.toSet(), text),
        ))
    }

    fun pripravitFilm() = when (_sbFilm.value.zdroj.also {

        if (_rewriteState.value !is RewriteState.Busy) updateSbFilm { it.copy(pametPromptu = emptyList(), hraniceUseku = emptyList()) }
    }) {

        cz.promptlab.h3video.data.SbZdroj.STORYBOARD -> precistSbStoryboard(pokracovat = false)
        cz.promptlab.h3video.data.SbZdroj.DEJ -> navrhnoutSbZabery(pokracovat = false)
        cz.promptlab.h3video.data.SbZdroj.SCENAR ->

            if (_sbFilm.value.scenar.isBlank() || cz.promptlab.h3video.data.sbJenPokyn(_sbFilm.value.scenar)) {
                updateSbFilm { prepniSbZdroj(it, cz.promptlab.h3video.data.sbPrepniZdroj(it, cz.promptlab.h3video.data.SbZdroj.STORYBOARD)) }
                precistSbStoryboard(pokracovat = false)
            } else precistSbScenar()
    }

    private suspend fun dopisPromptySb(krokOd: Int) {
        prepoctiDelkySb()
        val scena = _sbFilm.value

        if (cz.promptlab.h3video.data.fotkyProblem(scena) != null && scena.nalezy.none { it.text == t("Urči, kdo je na fotce.") }) {
            updateSbFilm { it.copy(nalezy = it.nalezy + cz.promptlab.h3video.data.SbNalez(0, t("Urči, kdo je na fotce."))) }
        }

        if (_sbFilm.value.nalezy.isNotEmpty() || scena.useky.isEmpty() || !cz.promptlab.h3video.data.SbKrokyKarty.hlasyHotove(scena)) {
            _rewriteState.value = RewriteState.Idle
            return
        }
        trvaniPrepisu.edit().putInt("odhad_posledni_useky", scena.useky.size).apply()
        val otisk = cz.promptlab.h3video.data.SbPodklady.prompty(scena)
        val napsat = pocetKNapsani(scena)
        upravPlan { p -> p.copy(kroky = p.kroky.take(krokOd) + List(napsat) {
            cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU)
        }) }
        nalezyPrepisu.clear()
        val prompty = withContext(Dispatchers.IO) {
            odolne { napisPromptySb(scena, krokOd = krokOd) }
        }
        prompty.onSuccess { v ->

            updateSbFilm {
                if (cz.promptlab.h3video.data.SbPodklady.promptySeZmenily(it, otisk)) it
                else cz.promptlab.h3video.data.SbPodklady.sPrompty(
                    it.copy(pametPromptu = v.pamet, hraniceUseku = cz.promptlab.h3video.data.SbPromptyTok.hranice(scena), nalezy = it.nalezy + nalezyPrepisu.toList()),
                    v.zadani,
                )
            }
            _rewriteState.value = RewriteState.Idle
        }.onFailure { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            _rewriteState.value = RewriteState.Fail(
                (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
            )
        }
    }

    private fun odhadUseku() = trvaniPrepisu.getInt("odhad_posledni_useky", 2).coerceIn(1, 4)

    private val _sbNamlouvani = MutableStateFlow<Map<String, String>>(emptyMap())
    val sbNamlouvani: StateFlow<Map<String, String>> = _sbNamlouvani.asStateFlow()

    private val _sbNamlouva = MutableStateFlow(0)
    val sbNamlouva: StateFlow<Int> = _sbNamlouva.asStateFlow()

    private val _otevritVysledek = MutableStateFlow<VideoItem?>(null)
    val otevritVysledek: StateFlow<VideoItem?> = _otevritVysledek.asStateFlow()

    fun otevriSbFilm() {
        val h = _history.value
        val film = cz.promptlab.h3video.data.SbKrokyKarty.natocenyFilm(_sbFilm.value, h) ?: return
        _otevritVysledek.value = cz.promptlab.h3video.data.FilmVerze.nejnovejsi(film, h)
    }

    fun vysledekOtevren() { _otevritVysledek.value = null }

    private fun stavRepliky(klic: String, text: String?) {

        _sbNamlouvani.update { if (text == null) it - klic else it + (klic to text) }
    }

    fun setSbDialogyHiggs(zapnuto: Boolean) {
        updateSbFilm { s ->
            val s2 = zapamatujDelky(s).copy(dialogyHiggs = zapnuto)

            prepoctiZadani(s2.copy(panely = if (zapnuto) cz.promptlab.h3video.data.SbDialogy.upravPanely(s2) else s2.panely.map { p -> p.copy(sekundy = cz.promptlab.h3video.data.SbDialogy.puvodniDelka(s2, p)) }))
        }

        if (zapnuto && _voices.value.isEmpty()) loadVoices()
    }

    fun setSbHlasMluvciho(kdo: String, hlas: VoiceSource?) {

        val dlg = cz.promptlab.h3video.data.ObsazeniHlasu
        ulozPametObsazeni(when (hlas) {
            is VoiceSource.Library -> dlg.zapamatuj(obsazeniPamet, kdo, hlas.voiceId, rucne = true)
            null -> dlg.zapomen(obsazeniPamet, kdo)
            else -> obsazeniPamet
        })
        nastavSbHlas(kdo, hlas)
    }

    private fun nastavSbHlas(kdo: String, hlas: VoiceSource?) = updateSbFilm { s ->
        val h = s.hlasyMluvcich.filterKeys { !it.equals(kdo, ignoreCase = true) }

        val odmitnut = cz.promptlab.h3video.data.SbKnihovnaFilm.poOdebraniHlasu(s, kdo, hlas == null)

        val s2 = zapamatujDelky(s).copy(
            hlasyMluvcich = if (hlas == null) h else h + (kdo to cz.promptlab.h3video.data.SbDialogy.zakoduj(hlas)),
            hlasKnihovnyOdmitnut = odmitnut,
        )
        prepoctiZadani(s2.copy(panely = cz.promptlab.h3video.data.SbDialogy.upravPanely(s2)))
    }

    @Volatile private var obsazeniPamet: Map<String, cz.promptlab.h3video.data.ObsazeniHlasu.Pamet> =
        cz.promptlab.h3video.data.ObsazeniHlasu.pametZJson(settings.obsazeniPamet)

    private fun ulozPametObsazeni(p: Map<String, cz.promptlab.h3video.data.ObsazeniHlasu.Pamet>) {
        if (p == obsazeniPamet) return
        obsazeniPamet = p
        settings.obsazeniPamet = cz.promptlab.h3video.data.ObsazeniHlasu.pametDoJson(p)
    }

    private fun obsadSbHlasy(s: cz.promptlab.h3video.data.SbFilmScene, hlasy: List<cz.promptlab.h3video.higgs.Voice>) {
        if (!s.dialogyHiggs || hlasy.isEmpty() || s.panely.isEmpty()) return

        if (_sbNamlouva.value > 0 || _sbBehOd.value > 0L) return
        val dlg = cz.promptlab.h3video.data.SbDialogy

        val n = dlg.sObsazenim(cz.promptlab.h3video.data.SbKnihovnaFilm.sHlasy(s), hlasy, obsazeniPamet)
        if (n == s) return
        var p = obsazeniPamet
        n.hlasyMluvcich.forEach { (kdo, kod) ->
            val v = dlg.dekoduj(kod) as? VoiceSource.Library ?: return@forEach
            if (dlg.jeAuto(n, kdo)) p = cz.promptlab.h3video.data.ObsazeniHlasu.zapamatuj(p, kdo, v.voiceId, rucne = false)
        }
        ulozPametObsazeni(p)
        updateSbFilm { cur ->
            if (cur !== s) return@updateSbFilm cur
            val s2 = zapamatujDelky(cur).copy(hlasyMluvcich = n.hlasyMluvcich)
            prepoctiZadani(s2.copy(panely = dlg.upravPanely(s2)))
        }
    }

    fun dalsiSbHlas(kdo: String) {
        val s = _sbFilm.value
        val hlasy = _voices.value
        if (hlasy.isEmpty()) return
        val dlg = cz.promptlab.h3video.data.SbDialogy
        val vstup = dlg.vstupObsazeni(s, hlasy, obsazeniPamet)
        val ostatni = s.hlasyMluvcich.mapNotNull { (jm, kod) -> (dlg.dekoduj(kod) as? VoiceSource.Library)?.let { jm to it.voiceId } }.toMap()
        val kandidati = cz.promptlab.h3video.data.ObsazeniHlasu.kandidati(vstup, kdo, ostatni)
        if (kandidati.isEmpty()) return
        val ted = (dlg.hlasMluvciho(s, kdo) as? VoiceSource.Library)?.voiceId
        val dalsi = kandidati[(kandidati.indexOf(ted) + 1).mod(kandidati.size)]
        val v = hlasy.firstOrNull { it.id == dalsi } ?: return
        setSbHlasMluvciho(kdo, VoiceSource.Library(v.id, v.name))
    }

    fun setSbVzorekMluvciho(kdo: String, uri: Uri?, poImportu: () -> Unit = {}) {
        if (uri == null) return
        viewModelScope.launch {
            val soubor = withContext(Dispatchers.IO) { kopirujZvuk(uri, "hlas")?.let(::vzorekProHiggs) }
                ?: return@launch hlaska(t("Zvuk se nepodařilo načíst. Zkus jiný soubor."))
            setSbHlasMluvciho(kdo, VoiceSource.Sample(soubor, t("vlastní vzorek")))
            poImportu()
        }
    }

    private fun hlaska(text: String) {
        android.widget.Toast.makeText(getApplication(), text, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun vzorekProHiggs(f: File): File {
        if (f.name.endsWith("_ref.wav")) return f
        val cil = File(f.parentFile, f.nameWithoutExtension + "_ref.wav")
        if (cil.isFile && cil.length() > 0) return cil
        return runCatching { cz.promptlab.h3video.util.ReplikaZvuk.orezVzorek(f, cil)?.soubor }.getOrNull() ?: f
    }

    @Volatile private var sbHlasPredUlozenim: Pair<String, Set<String>>? = null

    private val _sbUkladaniHlasu = MutableStateFlow<Pair<String, String>?>(null)
    val sbUkladaniHlasu: StateFlow<Pair<String, String>?> = _sbUkladaniHlasu.asStateFlow()

    fun ulozSbVzorekDoKnihovny(kdo: String, nazev: String) {
        val vzorek = cz.promptlab.h3video.data.SbDialogy.hlasMluvciho(_sbFilm.value, kdo) as? VoiceSource.Sample ?: return
        if (_sbUkladaniHlasu.value != null || nazev.isBlank()) return
        _sbUkladaniHlasu.value = kdo to t("Ukládám do knihovny…")
        viewModelScope.launch {
            try {
                drzNazivu("hlas_do_knihovny") {

                    if (!higgsClient().isAlive()) withContext(Dispatchers.IO) { runCatching { uklidPredPrepisem(ComfyClient(settings.serverUrl)) } }
                    if (!ensureHiggs(needModel = false, prubeh = { _sbUkladaniHlasu.value = kdo to it })) {
                        _sbUkladaniHlasu.value = kdo to _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") }
                        return@drzNazivu
                    }
                    _sbUkladaniHlasu.value = kdo to t("Ukládám do knihovny…")
                    val jmeno = nazev.trim()
                    val jazyk = cz.promptlab.h3video.higgs.HiggsClient.jazykProHiggs(
                        cz.promptlab.h3video.data.ObsazeniHlasu.kodJazyka(cz.promptlab.h3video.data.SbFilmPrepis.jazykFilmu(_sbFilm.value)),
                    )
                    val id = withContext(Dispatchers.IO) {
                        val c = higgsClient()

                        val pred = sbHlasPredUlozenim?.takeIf { it.first == jmeno }?.second
                            ?: runCatching { c.idHlasu(jmeno) }.getOrNull()?.also { sbHlasPredUlozenim = jmeno to it }
                        c.createVoice(jmeno, vzorek.file, jazyk, pred)
                    }
                    sbHlasPredUlozenim = null
                    loadVoices(startIfNeeded = false)
                    setSbHlasMluvciho(kdo, VoiceSource.Library(id, nazev.trim()))
                    _sbUkladaniHlasu.value = null
                }
            } catch (e: Exception) {
                _sbUkladaniHlasu.value = kdo to ((e as? ComfyException)?.userMessage ?: (e.message ?: t("Hlas se nepodařilo uložit do knihovny.")))
            }
        }
    }

    private val _ukladaniHlasu = MutableStateFlow<Pair<String, String>?>(null)
    val ukladaniHlasu: StateFlow<Pair<String, String>?> = _ukladaniHlasu.asStateFlow()
    fun zavriUkladaniHlasu() { _ukladaniHlasu.value = null }

    fun ulozHlasDoKnihovny(klic: String, vzorek: File, nazev: String, hotovo: (VoiceSource.Library) -> Unit) {
        val jmeno = nazev.trim()
        if (_ukladaniHlasu.value?.second == t("Ukládám do knihovny…") || jmeno.isBlank() || !vzorek.exists()) return
        _ukladaniHlasu.value = klic to t("Ukládám do knihovny…")
        viewModelScope.launch {
            try {
                drzNazivu("hlas_do_knihovny") {
                    if (!higgsClient().isAlive()) withContext(Dispatchers.IO) { runCatching { uklidPredPrepisem(ComfyClient(settings.serverUrl)) } }
                    if (!ensureHiggs(needModel = false, prubeh = { _ukladaniHlasu.value = klic to it })) {
                        _ukladaniHlasu.value = klic to _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") }
                        return@drzNazivu
                    }
                    _ukladaniHlasu.value = klic to t("Ukládám do knihovny…")
                    val id = withContext(Dispatchers.IO) {
                        val c = higgsClient()
                        val pred = runCatching { c.idHlasu(jmeno) }.getOrNull()
                        c.createVoice(jmeno, vzorek, "cs", pred)
                    }
                    loadVoices(startIfNeeded = false)
                    hotovo(VoiceSource.Library(id, jmeno))
                    _ukladaniHlasu.value = null
                }
            } catch (e: Exception) {
                _ukladaniHlasu.value = klic to ((e as? ComfyException)?.userMessage ?: (e.message ?: t("Hlas se nepodařilo uložit do knihovny.")))
            }
        }
    }

    fun zavriSbUkladaniHlasu() { _sbUkladaniHlasu.value = null }

    fun setSbZvukRepliky(cislo: Int, index: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(_sbFilm.value)
            val soubor = withContext(Dispatchers.IO) { kopirujZvuk(uri, "replika_${cislo}_$index") }
                ?: return@launch hlaska(t("Zvuk se nepodařilo načíst. Zkus jiný soubor."))
            val s = _sbFilm.value
            if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(s, otisk)) return@launch
            val p = s.panely.firstOrNull { it.cislo == cislo } ?: return@launch
            val (_, text) = cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).getOrNull(index) ?: return@launch
            ulozNahravku(cislo, index, soubor, text, cz.promptlab.h3video.data.VLASTNI_ZVUK, otisk)
        }
    }

    fun smazSbNahravku(cislo: Int, index: Int) = updateSbFilm { s ->
        val s2 = zapamatujDelky(s).copy(nahravky = s.nahravky - cz.promptlab.h3video.data.SbDialogy.klic(cislo, index))
        prepoctiZadani(s2.copy(panely = cz.promptlab.h3video.data.SbDialogy.upravPanely(s2)))
    }

    private fun kopirujZvuk(uri: Uri, nazev: String): File? = runCatching {
        val ctx = getApplication<Application>()
        val pripona = ctx.contentResolver.getType(uri)?.substringAfter('/')?.let {
            when (it) { "mpeg" -> "mp3"; "x-wav", "wave", "vnd.wave" -> "wav"; "mp4", "x-m4a" -> "m4a"; else -> it }
        } ?: "wav"
        val cil = File(File(ctx.filesDir, "sbfilm").apply { mkdirs() }, "${nazev}_${cz.promptlab.h3video.util.jedinecnyCas()}.$pripona")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> cil.outputStream().use { i.copyTo(it) } }
        cil.takeIf { it.length() > 0 }
    }.getOrNull()

    private suspend fun ulozNahravku(cislo: Int, index: Int, soubor: File, text: String, hlas: String, otisk: String) {
        val klic = cz.promptlab.h3video.data.SbDialogy.klic(cislo, index)

        val n = withContext(Dispatchers.IO) { zmerNahravku(soubor, text, hlas, zHiggse = false) }
        if (n == null) { stavRepliky(klic, t("Zvukový soubor nejde přečíst.")); return }
        if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otisk)) return

        updateSbFilm { prepoctiZadani(cz.promptlab.h3video.data.SbNamlouvani.uloz(it, cislo, index, n)) }
        stavRepliky(klic, null)
    }

    private fun zmerNahravku(soubor: File, text: String, hlas: String, pokus: Int = 0, zHiggse: Boolean): cz.promptlab.h3video.data.SbDialogy.Nahravka? =
        cz.promptlab.h3video.data.SbNamlouvani.zmerNahravku(soubor, text, hlas, pokus, zHiggse) { audioSeconds(it).toDouble() }

    private fun prepoctiDelkySb(): Boolean {
        var rozdeleno = false
        updateSbFilm { c0 ->
            if (!c0.dialogyHiggs || c0.panely.isEmpty()) return@updateSbFilm c0

            val c = runCatching { cz.promptlab.h3video.data.SbDlouheRepliky.uprav(c0) }.getOrNull()
                ?.also { rozdeleno = it.rozdelene.isNotEmpty() }?.scena ?: c0
            val panely = runCatching { cz.promptlab.h3video.data.SbDialogy.upravPanely(c) }.getOrNull() ?: return@updateSbFilm c
            if (panely == c.panely && c === c0) c else prepoctiZadani(c.copy(panely = panely))
        }
        return rozdeleno
    }

    private fun zapamatujDelky(s: cz.promptlab.h3video.data.SbFilmScene) =
        s.copy(delkyStoryboardu = s.panely.associate { it.cislo to it.sekundy } + s.delkyStoryboardu)

    private fun prepoctiZadani(s: cz.promptlab.h3video.data.SbFilmScene): cz.promptlab.h3video.data.SbFilmScene =
        cz.promptlab.h3video.beh.PredkrokyFilmu.prepoctiZadani(s, claude = settings.claudePise)

    private fun kontextPrepisu(s: cz.promptlab.h3video.data.SbFilmScene) = cz.promptlab.h3video.beh.PredkrokyFilmu.kontextPrepisu(s)

    private fun stopyPromptu(s: cz.promptlab.h3video.data.SbFilmScene): List<cz.promptlab.h3video.data.SbDialogy.Stopa> =
        cz.promptlab.h3video.beh.PredkrokyFilmu.stopyPromptu(s)

    fun sbUsekuKNapsani(): Int? = _sbFilm.value.let { s ->
        if (s.useky.isEmpty()) null
        else runCatching { cz.promptlab.h3video.data.SbPromptyTok.kNapsani(s, stopyPromptu(s), s.pametPromptu, kontextPrepisu(s), settings.claudePise).size }.getOrNull()
    }

    private fun pocetKNapsani(s: cz.promptlab.h3video.data.SbFilmScene): Int = runCatching {
        cz.promptlab.h3video.data.SbPromptyTok.kNapsani(s, stopyPromptu(s), s.pametPromptu, kontextPrepisu(s), settings.claudePise).size
    }.getOrDefault(s.useky.size)

    private val _sbNamlouvaniPrubeh = MutableStateFlow<cz.promptlab.h3video.data.SbNamlouvani.Prubeh?>(null)
    val sbNamlouvaniPrubeh: StateFlow<cz.promptlab.h3video.data.SbNamlouvani.Prubeh?> = _sbNamlouvaniPrubeh.asStateFlow()

    fun namluvSbRepliky(cislo: Int? = null, index: Int? = null) {

        if (_sbNamlouva.value > 0 || _sbBehOd.value > 0L) return
        val fronta = cz.promptlab.h3video.data.SbNamlouvani.fronta(_sbFilm.value, cislo, index)
        if (fronta.isEmpty()) return
        val otisk = cz.promptlab.h3video.data.SbPodklady.cteni(_sbFilm.value)
        _sbNamlouva.value += 1
        _sbVysledek.value = null
        val od = System.currentTimeMillis()
        viewModelScope.launch { try {
            val nepovedlo = drzNazivu("namlouvani") { namluvFrontu(fronta, otisk) }
            _sbVysledek.value = cz.promptlab.h3video.data.SbBehKarty.vysledek(
                cz.promptlab.h3video.data.SbBehKarty.Druh.NAMLOUVANI, _sbFilm.value, null, false,
                (System.currentTimeMillis() - od) / 1000, namluveno = (fronta.size - nepovedlo) to fronta.size,

                duvod = fronta.firstNotNullOfOrNull { _sbNamlouvani.value[cz.promptlab.h3video.data.SbDialogy.klic(it.panel, it.index)] },
            )
        } finally { _sbNamlouva.value -= 1 } }
    }

    private suspend fun namluvFrontu(
        frontaVstup: List<cz.promptlab.h3video.data.SbDialogy.Replika>,

        otisk: String,
    ): Int {
        val dlg = cz.promptlab.h3video.data.SbDialogy
        val drama = cz.promptlab.h3video.data.HlasovyModel.DRAMA
        fun jeDrama(r: cz.promptlab.h3video.data.SbDialogy.Replika) = dlg.modelRepliky(_sbFilm.value, r.panel, r.index) == drama

        val fronta = frontaVstup.sortedBy { if (jeDrama(it)) 1 else 0 }
        val sDramou = fronta.filter(::jeDrama).map { dlg.klic(it.panel, it.index) }.toSet()
        val sHiggsem = fronta.size > sDramou.size
        fronta.forEach { stavRepliky(dlg.klic(it.panel, it.index), t("Čeká…")) }
        _sbNamlouvaniPrubeh.value = cz.promptlab.h3video.data.SbNamlouvani.Prubeh(0, fronta.size, System.currentTimeMillis())

        withContext(Dispatchers.IO) { runCatching { uklidPredPrepisem(ComfyClient(settings.serverUrl)) } }

        if (sHiggsem && !ensureHiggs(prubeh = { msg -> fronta.forEach { stavRepliky(dlg.klic(it.panel, it.index), msg) } })) {
            val chyba = _higgsNote.value.ifBlank { t("Higgs se nepodařilo spustit.") }
            fronta.forEach { stavRepliky(dlg.klic(it.panel, it.index), chyba) }
            _sbNamlouvaniPrubeh.value = null
            return fronta.size
        }
        fronta.forEach { stavRepliky(dlg.klic(it.panel, it.index), t("Čeká…")) }
        val client = higgsClient()
        val spoustec = higgsLauncher()

        val dramaChyba: String? = if (sDramou.isEmpty()) null else withContext(Dispatchers.IO) {
            cz.promptlab.h3video.beh.PredkrokyHlasu.chybaDramy(spoustec)
        }
        try { return cz.promptlab.h3video.data.SbNamlouvani.namluv(
            fronta = fronta,
            scena = { _sbFilm.value },
            nahraj = { r, hlas ->
                val klic = dlg.klic(r.panel, r.index)

                val sNyni = _sbFilm.value
                val pokus = dlg.pokusRepliky(sNyni, r, hlas.klic)
                val podani = dlg.podaniKNamluveni(sNyni, r)

                val textHiggs = cz.promptlab.h3video.data.SbZpev.bezNot(r.text)

                val jazyk = cz.promptlab.h3video.higgs.HiggsClient.jazykProHiggs(
                    cz.promptlab.h3video.data.ObsazeniHlasu.kodJazyka(cz.promptlab.h3video.data.SbFilmPrepis.jazykFilmu(sNyni)),
                )
                if (dlg.modelRepliky(sNyni, r.panel, r.index) == drama) return@namluv withContext(Dispatchers.IO) {
                    dramaChyba?.let { throw IllegalStateException(it) }
                    val lib = hlas as? VoiceSource.Library
                        ?: throw IllegalStateException(t("Drama umí jen hlasy z knihovny (k vlastnímu vzorku chybí přepis). Vyber hlas z knihovny, nebo repliku namluv Higgsem."))
                    val smer = dlg.dramaSmer(sNyni, r)
                    val cil = File(File(getApplication<Application>().filesDir, "sbfilm").apply { mkdirs() },
                        "drama_${r.panel}_${r.index}_${cz.promptlab.h3video.util.jedinecnyCas()}.wav")
                    cz.promptlab.h3video.beh.PredkrokyHlasu.drama(
                        spoustec, lib.voiceId, textHiggs, smer,
                        cz.promptlab.h3video.data.DramaPodani.seed(r.text, hlas.klic, pokus), cil,
                    ) { sek -> stavRepliky(klic, t("Drama namlouvá… %d s").format(sek)) }
                    zmerNahravku(cil, r.text, hlas.klic, pokus, zHiggse = true)
                        ?.copy(tagy = dlg.otiskDramy(smer), model = drama.klic, teplota = 1.0)
                        ?: throw IllegalStateException(t("Drama vrátila nahrávku bez řeči, namluv znovu."))
                }
                withContext(Dispatchers.IO) {
                    fun nahrajJednou(text: String, p: cz.promptlab.h3video.higgs.HiggsEmoce.Podani, take: Int): File {

                        val nastaveni = cz.promptlab.h3video.higgs.HiggsEmoce.nastaveni(
                            r.text, hlas.klic, p, take, null, emoce = true,
                        )
                        val id = when (hlas) {
                            is VoiceSource.Library -> client.speak(text, hlas.voiceId, nastaveni)
                            is VoiceSource.Sample -> client.clone(text, hlas.file, nastaveni, jazyk)
                        }
                        for (krok in 0 until 450) {
                            val j = client.job(id)
                            if (j.failed) throw IllegalStateException(j.error.ifBlank { t("Namluvení se nepovedlo.") })
                            if (j.done) {
                                val cil = File(File(getApplication<Application>().filesDir, "sbfilm").apply { mkdirs() },
                                    "higgs_${r.panel}_${r.index}_${cz.promptlab.h3video.util.jedinecnyCas()}.wav")
                                client.downloadAudio(id, cil)
                                return cil
                            }
                            stavRepliky(klic, t("Namlouvám… %d %%").format((j.progress * 100).toInt().coerceIn(0, 99)))
                            Thread.sleep(1_000)
                        }
                        throw IllegalStateException(t("Namlouvání trvá neúměrně dlouho, zkus kratší text."))
                    }

                    zmerNahravku(nahrajJednou(textHiggs, podani, pokus), r.text, hlas.klic, pokus, zHiggse = true)
                        ?.copy(tagy = podani.otisk())
                        ?: throw IllegalStateException(t("Higgs vrátil nahrávku bez řeči, namluv znovu."))
                }
            },
            ulozit = { r, n ->

                if (cz.promptlab.h3video.data.SbPodklady.cteniSeZmenilo(_sbFilm.value, otisk)) false
                else { updateSbFilm { prepoctiZadani(cz.promptlab.h3video.data.SbNamlouvani.uloz(it, r.panel, r.index, n)) }; true }
            },
            stav = ::stavRepliky,
            prubeh = { _sbNamlouvaniPrubeh.value = it },
            chyba = { e -> (e as? ComfyException)?.userMessage ?: (e.message ?: t("Namluvení se nepovedlo.")) },
        ) } finally {

            if (sDramou.isNotEmpty()) withContext(NonCancellable + Dispatchers.IO) { runCatching { spoustec.dramaUvolni() } }
        }
    }

    fun setSbJenTvar(index: Int, zapnuto: Boolean) = updateSbFilm { s ->
        val f = s.postavy.getOrNull(index)?.soubor?.absolutePath ?: return@updateSbFilm s
        s.copy(jenTvar = if (zapnuto) s.jenTvar + f else s.jenTvar - f, zadaniUseku = emptyList())
    }

    fun setSbVzhled(jmeno: String, vzhled: String) = updateSbFilm { s ->
        s.copy(vzhled = s.vzhled + (jmeno to vzhled), zadaniUseku = emptyList())
    }

    fun setSbFotkaJmeno(index: Int, jmeno: String) = updateSbFilm { s ->
        val f = s.postavy.getOrNull(index)?.soubor ?: return@updateSbFilm s
        val jmena = s.jmenaFotek.toMutableMap()

        if (jmeno.isNotBlank()) jmena.entries.removeAll { it.value.equals(jmeno, ignoreCase = true) }
        if (jmeno.isBlank()) jmena.remove(f.absolutePath) else jmena[f.absolutePath] = jmeno
        s.copy(jmenaFotek = jmena, zadaniUseku = emptyList(), nalezy = s.nalezy.filterNot { it.text == t("Urči, kdo je na fotce.") })
    }

    private suspend fun napisPromptySb(s: cz.promptlab.h3video.data.SbFilmScene, krokOd: Int): cz.promptlab.h3video.data.SbPromptyTok.Vysledek {

        val stopy = stopyPromptu(s)

        var client: ComfyClient? = null
        suspend fun klient(): ComfyClient = client ?: run {

            if (s.dialogyHiggs) withContext(Dispatchers.IO) { runCatching { higgsLauncher().stop() } }
            ComfyClient(settings.serverUrl).also { zajistiComfy(it); client = it }
        }

        val doplnek = cz.promptlab.h3video.data.DoplnkovyPrepisovac.aktivni()

        val rezie = if (settings.claudePise && cz.promptlab.h3video.data.SbPromptyTok.kNapsani(s, stopy, s.pametPromptu, kontextPrepisu(s), true).isNotEmpty())
            rezieFilmu(s, stopy, klient()) else ""
        val v = sClaudem { cz.promptlab.h3video.data.SbPromptyTok.napis(s, { sekundy, zadani, hlidka, jenTvar, krok ->
            prepisSReferencemi(
                klient(), s.uploadImages, sekundy, zadani,
                storyboard = s.seStoryboardem, hlidka = hlidka,
                hlidatDialogy = false, pomer = s.pomer.kod, krok = krok, jenTvar = jenTvar,
                doplnek = doplnek,

                roleOtazky = cz.promptlab.h3video.data.SbMistoDeje.roleOtazky(s),
            )
        }, stopy, krokOd, s.pametPromptu, kontextPrepisu(s), claude = settings.claudePise, rezie = rezie) }
        nalezyPrepisu += v.nalezy
        return v
    }

    private suspend fun rezieFilmu(s: cz.promptlab.h3video.data.SbFilmScene, stopy: List<cz.promptlab.h3video.data.SbDialogy.Stopa>, client: ComfyClient): String {
        prepisBezi(FazePrepisu.PSANI)

        val r = withContext(Dispatchers.IO) {
            cz.promptlab.h3video.beh.PredkrokyFilmu.rezie(s, stopy, { telo -> higgsLauncher().claudePis(telo) }) { i, f ->
                if (f.isFile) client.uploadImage(f.readBytes(), "rw_ref${i + 1}.png") else null
            }
        }
        r.chyba?.let { _claudeZprava.value = it; return "" }
        r.nalezy.forEach { nalezyPrepisu += cz.promptlab.h3video.data.SbNalez(0, it) }
        return r.text
    }

    private val nalezyPrepisu = java.util.Collections.synchronizedList(mutableListOf<cz.promptlab.h3video.data.SbNalez>())

    fun napsatSbPromptyZnovu() {
        if (_rewriteState.value is RewriteState.Busy || _sbNamlouva.value > 0) return
        updateSbFilm { it.copy(pametPromptu = emptyList(), zadaniUseku = emptyList()) }
        pripravitSbPrompty()
    }

    fun pripravitSbPrompty() {
        if (_rewriteState.value is RewriteState.Busy) return
        if (_sbFilm.value.useky.isEmpty()) return

        if (_sbNamlouva.value > 0) return
        zacniSbBeh(SbAkce.NATOCENI)

        updateSbFilm { it.copy(nalezy = emptyList()) }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)

        prepoctiDelkySb()

        val s0 = _sbFilm.value
        val namluvit = if (s0.dialogyHiggs && cz.promptlab.h3video.data.SbDialogy.bezHlasu(s0).isEmpty())
            cz.promptlab.h3video.data.SbNamlouvani.fronta(s0) else emptyList()

        val otiskCteni = cz.promptlab.h3video.data.SbPodklady.cteni(s0)
        _planAkce.value = null
        viewModelScope.launch { try {
            withContext(Dispatchers.IO) { opravKopieKnihovny() }
            if (namluvit.isNotEmpty()) {
                _sbNamlouva.value += 1
                val nepovedlo = try { namluvFrontu(namluvit, otiskCteni) } finally { _sbNamlouva.value -= 1 }

                withContext(Dispatchers.IO) { runCatching { higgsLauncher().stop() } }
                if (nepovedlo > 0) {
                    val r = cz.promptlab.h3video.data.SbDialogy.chybejici(_sbFilm.value).firstOrNull()
                    _rewriteState.value = RewriteState.Fail(
                        r?.let { t("Namluv repliku „%s“.").format(it.text.take(40)) } ?: t("Namluvení se nepovedlo."),
                        PraceNaPromptu.VYLEPSENI,
                    )
                    return@launch
                }
            }

            prelozKnihovnuSb()?.let { chyba ->
                _rewriteState.value = RewriteState.Fail(chyba, PraceNaPromptu.VYLEPSENI)
                return@launch
            }

            var kolo = 0
            while (prepoctiDelkySb() && kolo++ < 2) {
                val dalsi = cz.promptlab.h3video.data.SbNamlouvani.fronta(_sbFilm.value)
                if (dalsi.isEmpty()) break
                _sbNamlouva.value += 1
                val nepovedlo = try { namluvFrontu(dalsi, otiskCteni) } finally { _sbNamlouva.value -= 1 }
                withContext(Dispatchers.IO) { runCatching { higgsLauncher().stop() } }
                if (nepovedlo > 0) break
            }
            val s = _sbFilm.value

            val napsat = pocetKNapsani(s)

            val otisk = cz.promptlab.h3video.data.SbPodklady.prompty(s)
            _planAkce.value = if (napsat == 0) null else PlanAkce(List(napsat) {
                cz.promptlab.h3video.data.KrokAkce(cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU)
            })
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    nalezyPrepisu.clear()

                    if (napsat > 0) zajistiComfy(ComfyClient(settings.serverUrl))
                    napisPromptySb(s, krokOd = 0)
                }
            }
            vysledek.onSuccess { v ->
                updateSbFilm {
                    if (cz.promptlab.h3video.data.SbPodklady.promptySeZmenily(it, otisk)) it
                    else cz.promptlab.h3video.data.SbPodklady.sPrompty(
                        it.copy(pametPromptu = v.pamet, hraniceUseku = cz.promptlab.h3video.data.SbPromptyTok.hranice(s), nalezy = it.nalezy + nalezyPrepisu.toList()),
                        v.zadani,
                    )
                }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: (e.message ?: t("Chyba")), PraceNaPromptu.VYLEPSENI,
                )
            }
        } finally { _planAkce.value = null } }
    }

    private val _natocitPoPromptech = MutableStateFlow(false)
    val natocitPoPromptech: StateFlow<Boolean> = _natocitPoPromptech.asStateFlow()

    fun napsatANatocit() {
        pripravitSbPrompty()
        if (_rewriteState.value is RewriteState.Busy && _sbAkce.value == SbAkce.NATOCENI) _natocitPoPromptech.value = true
    }

    init {

        viewModelScope.launch {
            _rewriteState.collect { st ->
                if (!_natocitPoPromptech.value) return@collect
                when (st) {
                    is RewriteState.Busy -> Unit
                    is RewriteState.Fail -> _natocitPoPromptech.value = false
                    else -> {
                        _natocitPoPromptech.value = false
                        val s = _sbFilm.value
                        if (cz.promptlab.h3video.data.sbPripraveno(s) && s.nalezy.isEmpty()) start()
                    }
                }
            }
        }
    }

    private val longMmStore = cz.promptlab.h3video.data.LongMmStore(app)

    private val _longMm = MutableStateFlow(cz.promptlab.h3video.data.LongMmScene())
    val longMm: StateFlow<cz.promptlab.h3video.data.LongMmScene> = _longMm.asStateFlow()

    private val _longMmLatenty = MutableStateFlow<List<String>>(emptyList())
    val longMmLatenty: StateFlow<List<String>> = _longMmLatenty.asStateFlow()

    private val _longMmLatentChyba = MutableStateFlow<String?>(null)
    val longMmLatentChyba: StateFlow<String?> = _longMmLatentChyba.asStateFlow()

    init {
        viewModelScope.launch {
            val obnovene = withContext(Dispatchers.IO) { longMmStore.load() }
            if (obnovene == cz.promptlab.h3video.data.LongMmScene()) return@launch

            val refy = withContext(Dispatchers.IO) {
                obnovene.reference.map { it.copy(nahled = ImageUtils.loadFileThumb(it.soubor)) }
            }
            _longMm.value = obnovene.copy(reference = refy)
        }
    }

    private fun updateLongMm(
        block: (cz.promptlab.h3video.data.LongMmScene) -> cz.promptlab.h3video.data.LongMmScene,
    ) {
        val next = block(_longMm.value)
        _longMm.value = next
        longMmStore.save(next)
    }

    fun setLongMmRezim(v: cz.promptlab.h3video.data.LongMmRezim) = updateLongMm { it.copy(rezim = v) }
    fun setLongMmPrompt(v: String) = updateLongMm { it.copy(prompt = v) }
    fun setLongMmNazev(v: String) = updateLongMm { it.copy(nazev = v) }
    fun setLongMmLatent(v: String) = updateLongMm { it.copy(latent = v) }
    fun setLongMmReferenceVNavazani(v: Boolean) =
        updateLongMm { it.copy(referenceVNavazani = v) }

    fun setLongMmModel(v: cz.promptlab.h3video.data.LongMmModel) =
        updateLongMm { it.copy(model = v, kroky = v.kroky, loraSila = -1f) }

    fun setLongMmKroky(v: Int) = updateLongMm {
        it.copy(kroky = v.coerceIn(
            cz.promptlab.h3video.data.LongMmScene.MIN_KROKU,
            cz.promptlab.h3video.data.LongMmScene.MAX_KROKU,
        ))
    }

    fun setLongMmLoraSila(v: Float) {
        if (v.isFinite()) updateLongMm { it.copy(loraSila = v.coerceIn(0f, 1.5f)) }
    }

    fun setLongMmOstrost(x: Float) {
        if (x.isFinite()) updateLongMm { it.copy(ostrost = x.coerceIn(-1f, 1f)) }
    }

    fun setLongMmDvaPruchody(v: Boolean) =
        updateLongMm { it.copy(dvaPruchodyVolba = if (v) 1 else 0) }

    fun setLongMmKrokyNahore(v: Int) = updateLongMm { it.copy(krokyNahore = v) }

    fun setLongMmPozornost(v: cz.promptlab.h3video.data.LongMmPozornost) =
        updateLongMm { it.copy(pozornost = v) }
    fun setLongMmRealismus(v: Boolean) = updateLongMm { it.copy(realismus = v) }
    fun setLongMmRealismusSila(v: Float) {
        if (v.isFinite()) updateLongMm { it.copy(realismusSila = v.coerceIn(0f, 1.5f)) }
    }

    fun setLongMmDetaily(v: Boolean) = updateLongMm { it.copy(detaily = v) }
    fun setLongMmDetailySila(v: Float) {
        if (v.isFinite()) updateLongMm {
            it.copy(detailySila = v.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX))
        }
    }

    fun setLongMmHudba(v: Boolean) {
        updateLongMm { it.copy(hudba = v) }
    }
    fun setLongMmRozliseni(v: cz.promptlab.h3video.data.LongMmRozliseni) =
        updateLongMm { it.copy(rozliseni = v) }
    fun setLongMmPomer(v: cz.promptlab.h3video.data.LongMmPomer) = updateLongMm { it.copy(pomer = v) }
    fun setLongMmSekundy(v: Int) = updateLongMm {
        it.copy(sekundy = v.coerceIn(
            cz.promptlab.h3video.data.LongMmScene.MIN_S,
            cz.promptlab.h3video.data.LongMmScene.MAX_S,
        ))
    }

    fun longMmNazevSouboru(): String =
        cz.promptlab.h3video.comfy.LongMmBuilder.nazevLatentu(_longMm.value)

    private val _longMmZahozene = MutableStateFlow(longMmStore.zahozene())
    val longMmZahozene: StateFlow<Set<String>> = _longMmZahozene.asStateFlow()

    val longMmLzeZahodit: Boolean
        get() = posledniZaberSceny() != null

    private fun posledniZaberSceny(): Pair<String?, String?>? {
        val jmeno = cz.promptlab.h3video.comfy.LongMmBuilder.nazevLatentu(_longMm.value)
        val latent = _longMmLatenty.value
            .filterNot { it in _longMmZahozene.value }
            .firstOrNull { it.startsWith(jmeno + "_") }
        val video = longMmPredchozi.value
            .filterNot { it.id in _longMmZahozene.value }
            .firstOrNull { it.retez == jmeno }?.id
        return if (latent == null && video == null) null else latent to video
    }

    fun zahodPosledniLongMmZaber() {
        val (latent, video) = posledniZaberSceny() ?: return
        val klice = listOfNotNull(latent, video)
        longMmStore.zahod(klice)
        _longMmZahozene.value = _longMmZahozene.value + klice

        loadLongMmLatenty()
        predvyberLongMmZdroj()
    }

    fun zahodZaber(item: VideoItem) {
        val jmeno = item.retez.ifBlank { return }
        val latent = _longMmLatenty.value
            .filterNot { it in _longMmZahozene.value }
            .firstOrNull { it.startsWith(jmeno + "_") }
        val klice = listOfNotNull(item.id, latent)
        longMmStore.zahod(klice)
        _longMmZahozene.value = _longMmZahozene.value + klice
        loadLongMmLatenty()
        predvyberLongMmZdroj()
    }

    fun vratZahozeneLongMm() {
        val jmeno = cz.promptlab.h3video.comfy.LongMmBuilder.nazevLatentu(_longMm.value)
        val moje = _longMmZahozene.value.filter {
            it.startsWith(jmeno + "_") ||
                longMmPredchozi.value.any { v -> v.id == it && v.retez == jmeno }
        }
        if (moje.isEmpty()) return
        longMmStore.vratZahozene(moje)
        _longMmZahozene.value = _longMmZahozene.value - moje.toSet()
        loadLongMmLatenty()
        predvyberLongMmZdroj()
    }

    fun loadLongMmLatenty() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).latentNames() }
            }.fold(
                onSuccess = { seznam ->
                    _longMmLatenty.value = seznam
                    _longMmLatentChyba.value = null

                    val vybrany = cz.promptlab.h3video.beh.RetezUseku
                        .vyberLatent(seznam, _longMm.value, _longMmZahozene.value).orEmpty()
                    if (_longMm.value.latent != vybrany) {
                        updateLongMm { it.copy(latent = vybrany) }
                    }
                },
                onFailure = {
                    _longMmLatentChyba.value =
                        t("Seznam latentů se nepodařilo načíst — server neodpovídá.")
                },
            )
        }
    }

    private suspend fun prepisNavazani(client: ComfyClient, zadani: String): String =
        cz.promptlab.h3video.beh.VylepseniTlacitkem.navazani(vylepseniServer(client), zadani)

    private fun threeStepRefFile(i: Int): java.io.File =
        java.io.File(java.io.File(getApplication<Application>().filesDir, "3kroky").also { it.mkdirs() }, "ref$i.png")

    private val _threeStepRefs = MutableStateFlow(
        (0 until cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI)
            .map { threeStepRefFile(it) }
            .takeWhile { it.exists() }
            .map { cz.promptlab.h3video.data.LongMmRef(it, android.graphics.BitmapFactory.decodeFile(it.absolutePath)) }
    )
    val threeStepRefs: StateFlow<List<cz.promptlab.h3video.data.LongMmRef>> = _threeStepRefs.asStateFlow()

    fun pickThreeStepRef(index: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = threeStepRefFile(index)
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            val refy = _threeStepRefs.value.toMutableList()
            val novy = cz.promptlab.h3video.data.LongMmRef(cil, nahled)
            if (index < refy.size) refy[index] = novy else refy.add(novy)
            _threeStepRefs.value = refy.take(cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI)
        }
    }

    fun pickThreeStepRefs(uris: List<Uri>) {
        viewModelScope.launch {
            for (uri in uris) {
                val index = _threeStepRefs.value.size
                if (index >= cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI) break
                val cil = threeStepRefFile(index)
                val nahled = withContext(Dispatchers.IO) {
                    ImageUtils.importToApp(getApplication(), uri, cil)
                } ?: continue
                _threeStepRefs.value = _threeStepRefs.value +
                    cz.promptlab.h3video.data.LongMmRef(cil, nahled)
            }
        }
    }

    fun removeThreeStepRef(index: Int) {
        viewModelScope.launch {
            val zbyle = _threeStepRefs.value.toMutableList()
            if (index !in zbyle.indices) return@launch
            zbyle.removeAt(index)
            val presunute = withContext(Dispatchers.IO) {
                val docasne = zbyle.map { it to it.soubor.readBytes() }
                (0 until cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI)
                    .forEach { runCatching { threeStepRefFile(it).delete() } }
                docasne.mapIndexed { i, (ref, bajty) ->
                    val cil = threeStepRefFile(i)
                    cil.writeBytes(bajty)
                    ref.copy(soubor = cil)
                }
            }
            _threeStepRefs.value = presunute
        }
    }

    fun pickLongMmRefs(uris: List<Uri>) {
        viewModelScope.launch {
            for (uri in uris) {
                val index = _longMm.value.reference.size
                if (index >= cz.promptlab.h3video.data.LongMmScene.MAX_REFERENCI) break
                val cil = longMmStore.refFile(index)
                val nahled = withContext(Dispatchers.IO) {
                    ImageUtils.importToApp(getApplication(), uri, cil)
                } ?: continue
                updateLongMm { s ->
                    s.copy(reference = (s.reference + cz.promptlab.h3video.data.LongMmRef(cil, nahled))
                        .take(cz.promptlab.h3video.data.LongMmScene.MAX_REFERENCI))
                }
            }
        }
    }

    fun pickLongMmRef(index: Int, uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val cil = longMmStore.refFile(index)
            val nahled = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, cil)
            } ?: return@launch
            updateLongMm { s ->
                val novy = cz.promptlab.h3video.data.LongMmRef(cil, nahled)
                val refy = s.reference.toMutableList()
                if (index < refy.size) refy[index] = novy else refy.add(novy)
                s.copy(reference = refy.take(cz.promptlab.h3video.data.LongMmScene.MAX_REFERENCI))
            }
        }
    }

    fun removeLongMmRef(index: Int) {
        viewModelScope.launch {
            val zbyle = _longMm.value.reference.toMutableList()
            if (index !in zbyle.indices) return@launch
            zbyle.removeAt(index)
            val presunute = withContext(Dispatchers.IO) {
                zbyle.mapIndexed { i, ref ->
                    val cil = longMmStore.refFile(i)
                    if (ref.soubor.absolutePath != cil.absolutePath) {
                        runCatching { ref.soubor.copyTo(cil, overwrite = true) }
                        ref.copy(soubor = cil)
                    } else ref
                }
            }

            withContext(Dispatchers.IO) {
                for (i in presunute.size until cz.promptlab.h3video.data.LongMmScene.MAX_REFERENCI) {
                    runCatching { longMmStore.refFile(i).delete() }
                }
            }
            updateLongMm { it.copy(reference = presunute) }
        }
    }

    fun resetLongMm() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                for (i in 0 until cz.promptlab.h3video.data.LongMmScene.MAX_REFERENCI) {
                    runCatching { longMmStore.refFile(i).delete() }
                }
                _longMm.value.zdroj?.takeIf { it.name.startsWith("longmm_zdroj") }
                    ?.let { f -> runCatching { f.delete() } }
            }
            updateLongMm { cz.promptlab.h3video.data.LongMmScene() }
        }
    }

    fun pickLongMmZdroj(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val file = importMedia(uri, "longmm_zdroj") ?: return@launch
            updateLongMm { it.copy(zdroj = file) }
        }
    }

    fun clearLongMmZdroj() = updateLongMm { s ->
        s.zdroj?.takeIf { it.name.startsWith("longmm_zdroj") }
            ?.let { f -> runCatching { f.delete() } }
        s.copy(zdroj = null, zdrojNahled = null)
    }

    val longMmPredchozi: StateFlow<List<VideoItem>> = _history
        .map { seznam ->
            seznam.filter { it.mode == Mode.LONGMM.name && !it.isImage }
                .sortedByDescending { it.createdAt }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _longMmDelky = MutableStateFlow<Map<String, Float>>(emptyMap())
    val longMmDelky: StateFlow<Map<String, Float>> = _longMmDelky.asStateFlow()

    init {
        viewModelScope.launch {
            longMmPredchozi.collectLatest { seznam ->
                val chybi = seznam.filterNot { it.id in _longMmDelky.value }
                if (chybi.isEmpty()) return@collectLatest
                val zmerene = withContext(Dispatchers.IO) {
                    chybi.mapNotNull { item ->
                        delkaVidea(item.file(getApplication()))?.let { item.id to it }
                    }
                }
                if (zmerene.isNotEmpty()) _longMmDelky.value = _longMmDelky.value + zmerene
            }
        }
    }

    init {
        viewModelScope.launch {
            val zmerene = withContext(Dispatchers.IO) {
                historyStore.all()
                    .filterNot { it.isImage || it.isAudio || it.isModel3d }
                    .mapNotNull { item -> delkaVidea(item.file(getApplication()))?.let { item.id to it } }
                    .toMap()
            }
            if (zmerene.isNotEmpty() && withContext(Dispatchers.IO) { historyStore.opravDelky(zmerene) }) {
                _history.value = historyStore.all()
            }
        }
    }

    private fun delkaVidea(file: java.io.File): Float? = runCatching {
        if (!file.exists()) return null
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.takeIf { it > 0 }?.let { it / 1000f }
        } finally {

            runCatching { mmr.release() }
        }
    }.getOrNull()

    val longMmSceny: StateFlow<List<String>> = kotlinx.coroutines.flow.combine(
        longMmLatenty, longMmPredchozi,
    ) { latenty, zabery ->
        val zLatentu = latenty.mapNotNull { jmenoRetezu(it) }
        val zGalerie = zabery.mapNotNull { it.retez.takeIf { r -> r.isNotBlank() } }
        (zLatentu + zGalerie).distinct()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun jmenoRetezu(soubor: String): String? =
        Regex("""^(.+)_\d{5}\.h3latent""").find(soubor)?.groupValues?.get(1)

    fun longMmZaberSceny(jmeno: String): VideoItem? =
        longMmPredchozi.value.firstOrNull { it.retez == jmeno }

    fun vyberLongMmScenu(jmeno: String) {
        val latent = longMmLatenty.value.firstOrNull { jmenoRetezu(it) == jmeno }.orEmpty()
        val zaber = longMmZaberSceny(jmeno)
        updateLongMm { s ->
            s.copy(
                nazev = jmeno,
                latent = latent,
                zdroj = zaber?.file(getApplication()) ?: s.zdroj
                    ?.takeIf { it.name.startsWith("longmm_zdroj") && it.exists() },
                zdrojNahled = null,
            )
        }
    }

    fun setLongMmZdrojZGalerie(item: VideoItem) {
        val soubor = item.file(getApplication())
        if (!soubor.exists()) return
        updateLongMm { it.copy(zdroj = soubor, zdrojNahled = null) }
    }

    fun predvyberLongMmZdroj() {
        val s = _longMm.value

        val vlastniZdroj = s.zdroj
        if (vlastniZdroj != null && vlastniZdroj.name.startsWith("longmm_zdroj") && vlastniZdroj.exists()) return
        val jmeno = cz.promptlab.h3video.comfy.LongMmBuilder.nazevLatentu(s)

        val zive = longMmPredchozi.value.filterNot { it.id in _longMmZahozene.value }
        val posledni = zive.firstOrNull { it.retez == jmeno }
            ?: zive.firstOrNull { it.retez.isBlank() }
            ?: return
        if (posledni.file(getApplication()) == s.zdroj) return
        setLongMmZdrojZGalerie(posledni)
    }

    fun vylepsiLongMmPrompt() {
        if (_rewriteState.value is RewriteState.Busy) return
        val s = _longMm.value
        val zadani = s.prompt.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(
                t("Nejdřív napiš aspoň pár slov o tom, co se má dít."),
                PraceNaPromptu.VYLEPSENI,
            )
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    if (s.rezim == cz.promptlab.h3video.data.LongMmRezim.NAVAZANI) {
                        return@odolne prepisNavazani(client, zadani)
                    }
                    val fotka = s.reference.firstOrNull()?.soubor?.takeIf { it.exists() }
                        ?.takeIf { s.rezim == cz.promptlab.h3video.data.LongMmRezim.PRVNI }
                    val nahrana = fotka?.let { client.uploadImage(it.readBytes(), "rw_longmm.png") }

                    cz.promptlab.h3video.beh.VylepseniTlacitkem.prepisovacH3(vylepseniServer(client),
                        cz.promptlab.h3video.data.DialogyH3.proPrepisovac(prelozProH3(client, zadani, sReferenci = false)),
                        s.pomer.kod, s.sekundy, nahrana)
                }
            }
            vysledek.onSuccess { text ->
                ulozPuvodni(PromptPole.LONGMM, zadani)
                updateLongMm { it.copy(prompt = ImagePromptBuilder.ocisti(text)) }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

        fun setMusicMotor(v: cz.promptlab.h3video.data.MusicMotor) = updateMusic { it.copy(motor = v) }
    fun setMusicStyl(v: String) = updateMusic { it.copy(styl = v) }
    fun setMusicText(v: String) = updateMusic { it.copy(text = v) }

    fun setMusicMaxSeconds(v: Int) = updateMusic { it.sDelkou(v) }
    fun setMusicPlan(v: cz.promptlab.h3video.data.MusicPlan) = updateMusic { it.copy(plan = v) }

    private val _predlohaChyba = MutableStateFlow<String?>(null)
    val musicPredlohaChyba: StateFlow<String?> = _predlohaChyba.asStateFlow()

    fun setMusicRezim(v: cz.promptlab.h3video.data.MusicRezim) = updateMusic { it.copy(rezim = v) }

    fun setMusicPredlohaAkordy(v: Boolean) = updateMusic { it.copy(predlohaAkordy = v) }

    fun pickMusicPredloha(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val soubor = withContext(Dispatchers.IO) {
                runCatching {
                    val app = getApplication<Application>()
                    val jmeno = nazevSouboru(uri) ?: "predloha.mp3"
                    val cil = java.io.File(app.filesDir, "hudba_predloha_" + bezpecnyNazev(jmeno))
                    app.filesDir.listFiles()
                        ?.filter { it.name.startsWith("hudba_predloha_") && it != cil }
                        ?.forEach { it.delete() }
                    app.contentResolver.openInputStream(uri)!!
                        .use { vstup -> cil.outputStream().use { vstup.copyTo(it) } }
                    cil.takeIf { it.length() > 0 }
                }.getOrNull()
            } ?: run {
                _predlohaChyba.value = t("Nahrávku se nepodařilo načíst. Zkus jinou.")
                return@launch
            }
            _predlohaChyba.value = null
            updateMusic { it.copy(predloha = soubor) }
        }
    }

    private fun delkaZvuku(f: java.io.File): Float = runCatching {
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(f.absolutePath)
            mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { ms -> ms / 1000f } ?: 0f
        } finally {

            mmr.release()
        }
    }.getOrDefault(0f)

    fun clearMusicPredloha() {
        _predlohaChyba.value = null
        updateMusic { it.copy(predloha = null) }
    }

    private fun nazevSouboru(uri: Uri): String? = runCatching {
        getApplication<Application>().contentResolver.query(uri, null, null, null, null)
            ?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) c.getString(i) else null
            }
    }.getOrNull()

    private fun bezpecnyNazev(jmeno: String): String =
        java.text.Normalizer.normalize(jmeno, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .ifBlank { "predloha.mp3" }
            .take(80)

    private val h3ImageStore = cz.promptlab.h3video.data.H3ImageStore(app)

    private val _h3image = MutableStateFlow(cz.promptlab.h3video.data.H3ImageScene())
    val h3image: StateFlow<cz.promptlab.h3video.data.H3ImageScene> = _h3image.asStateFlow()

    init {
        viewModelScope.launch {
            val nacteno = withContext(Dispatchers.IO) { h3ImageStore.load() }
            _h3image.value = nacteno
        }
    }

    fun updateH3Image(zmena: (cz.promptlab.h3video.data.H3ImageScene) -> cz.promptlab.h3video.data.H3ImageScene) {
        val dalsi = zmena(_h3image.value)
        _h3image.value = dalsi
        h3ImageStore.save(dalsi)
    }

    fun setH3ImageLora(slot: Int, name: String, confirmedUnknown: Boolean = false) {
        if (slot !in 0 until cz.promptlab.h3video.data.H3ImageLoras.MAX) return
        if (name.isNotBlank()) {
            val file = _editLoras.value.files.firstOrNull { it.name == name } ?: return
            val c = cz.promptlab.h3video.data.H3ImageLoras.compatibility(file)
            if (c != LoraCompatibility.MATCH && !(c == LoraCompatibility.UNKNOWN && confirmedUnknown)) return
        }
        updateH3Image { s ->
            val volby = MutableList(cz.promptlab.h3video.data.H3ImageLoras.MAX) {
                s.loras.getOrElse(it) { EditLora(strength = cz.promptlab.h3video.data.H3ImageLoras.VYCHOZI_SILA) }
            }
            val puvodni = volby[slot].name

            val odAutora = cz.promptlab.h3video.data.LoraOdAutora.sila(_editLoras.value.files.firstOrNull { it.name == name }?.metadata)
            volby[slot] = if (puvodni.isBlank() || odAutora != null) EditLora(name, odAutora ?: cz.promptlab.h3video.data.H3ImageLoras.VYCHOZI_SILA)
            else volby[slot].copy(name = name)
            val druhy = 1 - slot
            if (name.isNotBlank() && volby[druhy].name == name) volby[druhy] = EditLora(strength = cz.promptlab.h3video.data.H3ImageLoras.VYCHOZI_SILA)
            s.copy(
                loras = volby,
                prompt = cz.promptlab.h3video.data.LoraTrigger.dosad(s.prompt, spoustec(puvodni), spoustec(name)),
            )
        }
    }

    fun setH3ImageLoraStrength(slot: Int, value: Float) {
        if (slot !in 0 until cz.promptlab.h3video.data.H3ImageLoras.MAX || !value.isFinite()) return
        updateH3Image { s ->
            val volby = MutableList(cz.promptlab.h3video.data.H3ImageLoras.MAX) {
                s.loras.getOrElse(it) { EditLora(strength = cz.promptlab.h3video.data.H3ImageLoras.VYCHOZI_SILA) }
            }
            volby[slot] = volby[slot].copy(strength = value.coerceIn(0f, 2f))
            s.copy(loras = volby)
        }
    }

    private val _h3ImageNacita = MutableStateFlow(false)
    val h3ImageNacita: StateFlow<Boolean> = _h3ImageNacita.asStateFlow()

    private val _h3ImageChyba = MutableStateFlow<String?>(null)
    val h3ImageChyba: StateFlow<String?> = _h3ImageChyba.asStateFlow()

    fun pickH3ImageFotka(index: Int, uri: Uri?) {
        if (uri == null) return
        _h3ImageChyba.value = null
        _h3ImageNacita.value = true
        viewModelScope.launch {
            val cil = h3ImageStore.novyNazev()
            val nahled = drzNazivu("h3image_fotka") {
                withContext(Dispatchers.IO) { ImageUtils.importToApp(getApplication(), uri, cil, maxEdge = 4096) }
            }
            _h3ImageNacita.value = false
            if (nahled == null) {
                runCatching { cil.delete() }
                _h3ImageChyba.value = t("Fotku se nepodařilo načíst. Když je jen v cloudu, stáhni ji nejdřív do telefonu.")
                return@launch
            }
            var stary: File? = null
            updateH3Image { s ->
                val f = s.fotky.toMutableList()
                val nova = cz.promptlab.h3video.data.H3ImageFotka(cil, nahled)
                when {
                    index in f.indices -> { stary = f[index].file; f[index] = nova }
                    f.size < cz.promptlab.h3video.data.H3ImageScene.MAX_FOTEK -> f += nova
                    else -> { runCatching { cil.delete() }; return@updateH3Image s }
                }
                s.copy(fotky = f)
            }
            stary?.let { runCatching { it.delete() } }
        }
    }

    fun odeberH3ImageFotku(index: Int) {
        var stary: File? = null
        updateH3Image { s ->
            if (index !in s.fotky.indices) return@updateH3Image s
            stary = s.fotky[index].file
            s.copy(fotky = s.fotky.filterIndexed { i, _ -> i != index })
        }
        stary?.let { runCatching { it.delete() } }
    }

    fun vylepsiH3ImagePrompt(proUpravu: Boolean = false) {
        if (_rewriteState.value is RewriteState.Busy) return
        val scena = if (proUpravu) _edit.value.jakoH3Image() else _h3image.value
        val zadani = scena.zadaniKarty.trim()
        if (zadani.isBlank()) {
            _rewriteState.value = RewriteState.Fail(t("Nejdřív napiš aspoň pár slov o tom, co chceš."), PraceNaPromptu.VYLEPSENI)
            return
        }
        if (cz.promptlab.h3video.data.NezletiliPojistka.zakazano(zadani)) {
            _rewriteState.value = RewriteState.Fail(cz.promptlab.h3video.data.NezletiliPojistka.HLASKA, PraceNaPromptu.VYLEPSENI)
            return
        }
        _rewriteState.value = RewriteState.Busy(PraceNaPromptu.VYLEPSENI)
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                odolne {
                    val client = ComfyClient(settings.serverUrl).also { zajistiComfy(it) }

                    val heretic = if (scena.storyboard) null else client.objectInfo("CLIPLoader")
                        ?.optJSONObject("input")?.optJSONObject("required")?.nabidka("clip_name")
                        ?.let { cz.promptlab.h3video.comfy.H3ImagePe.odvazanyPe(it) }
                    if (heretic != null) {
                        val pe = cz.promptlab.h3video.comfy.H3ImagePe
                        val fotky = scena.uploadImages
                        val jmena = if (fotky.isEmpty()) emptyList() else {
                            nahravamFotky()
                            fotky.map { f -> client.uploadImage(f.readBytes(), f.name) }
                        }
                        val pomery = fotky.map { f -> ImageUtils.rozmery(f) ?: (0 to 0) }

                        repeat(pe.POKUSU) {
                            val seedPe = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL)
                            val wfPe = pe.grafOficialni(cz.promptlab.h3video.comfy.H3ImageBuilder.prompty(), zadani, pomery, jmena, heretic, seedPe)
                            pe.popis(spustPrepisAPockej(client, wfPe, ImagePromptBuilder.N_PREVIEW))?.let { return@odolne it }
                        }
                        throw ComfyException("prazdny popis", t("Vylepšovač ani na třetí pokus nevrátil použitelný popis — zadání zůstalo beze změny."))
                    }
                    val spec = client.objectInfo(ImagePromptBuilder.LOADER_CLASS) ?: throw ComfyException(
                        "llama uzel chybi", t("Server nemá uzly llama.cpp — bez nich prompt vylepšit nejde."),
                    )
                    val vstupy = spec.getJSONObject("input").getJSONObject("required")
                    val model = ImagePromptBuilder.vyberModel(vstupy.nabidka("model")) ?: throw ComfyException(
                        "zadny model", t("V models/LLM není žádný GGUF model, ze kterého by šlo psát."),
                    )
                    val seed = kotlin.random.Random.nextLong(1, 0xFFFFFFFFL)
                    if (scena.storyboard) {
                        val text = spustPrepisAPockej(client, ImagePromptBuilder.buildDej(zadani, model, seed), ImagePromptBuilder.N_PREVIEW)
                        ImagePromptBuilder.ocisti(text).takeIf { it.isNotBlank() }
                    } else {
                        val pe = cz.promptlab.h3video.comfy.H3ImagePe
                        val prompty = cz.promptlab.h3video.comfy.H3ImageBuilder.prompty()
                        val fotky = scena.uploadImages
                        val mmproj = if (fotky.isEmpty()) "None" else ImagePromptBuilder.vyberMmproj(model, vstupy.nabidka("mmproj"))
                        val jmena = if (mmproj == "None") emptyList() else {
                            nahravamFotky()
                            fotky.map { f -> client.uploadImage(f.readBytes(), f.name) }
                        }
                        val pomery = fotky.map { f -> ImageUtils.rozmery(f) ?: (0 to 0) }
                        val wf = ImagePromptBuilder.graf(
                            pe.zadani(prompty, zadani, pomery), model, seed, pe.system(prompty, fotky.isNotEmpty()),
                            maxTokens = pe.MAX_TOKENU, teplota = 0.7, mmproj = mmproj, obrazky = jmena,
                            nCtx = if (fotky.isEmpty()) pe.KONTEXT_T2I else pe.KONTEXT_EDIT,
                        )
                        pe.popis(spustPrepisAPockej(client, wf, ImagePromptBuilder.N_PREVIEW))
                    } ?: throw ComfyException("prazdny popis", t("Vylepšovač nevrátil použitelný popis — zadání zůstalo beze změny."))
                }
            }
            vysledek.onSuccess { text ->
                if (proUpravu) {
                    ulozPuvodni(PromptPole.UPRAVA, zadani)
                    setEditPrompt(text)
                } else {
                    ulozPuvodni(if (scena.storyboard) PromptPole.H3DEJ else PromptPole.H3IMAGE, zadani)

                    updateH3Image { if (scena.storyboard) it.copy(dej = text) else it.copy(prompt = text) }
                }
                _rewriteState.value = RewriteState.Idle
            }.onFailure { e ->
                _rewriteState.value = RewriteState.Fail(
                    (e as? ComfyException)?.userMessage ?: e.message ?: t("Přepis se nepovedl."),
                    PraceNaPromptu.VYLEPSENI,
                )
            }
        }
    }

    private val restoreStore = RestoreStore(app)

    private val _restore = MutableStateFlow(RestoreScene())
    val restore: StateFlow<RestoreScene> = _restore.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                val s = restoreStore.load()
                s.source?.let { s.copy(thumb = ImageUtils.loadFileThumb(it)) } ?: s
            }
            if (restored.source != null) _restore.value = restored
        }
    }

    fun updateRestore(zmena: (RestoreScene) -> RestoreScene) {
        _restore.value = zmena(_restore.value)
        restoreStore.save(_restore.value)
    }

    private val _restoreNacita = MutableStateFlow(false)
    val restoreNacita: StateFlow<Boolean> = _restoreNacita.asStateFlow()

    private val _restoreChyba = MutableStateFlow<String?>(null)
    val restoreChyba: StateFlow<String?> = _restoreChyba.asStateFlow()

    fun pickRestoreImage(uri: Uri?) {
        if (uri == null) return
        _restoreChyba.value = null
        _restoreNacita.value = true
        viewModelScope.launch {
            val app = getApplication<android.app.Application>()
            fun kopie(): File? = runCatching {
                val resolver = app.contentResolver
                val ext = (android.webkit.MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(resolver.getType(uri)) ?: "").lowercase()
                if (ext !in setOf("png", "jpg", "jpeg", "webp")) return@runCatching null
                val target = File(restoreStore.dir(), "zdroj.$ext.tmp")
                resolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { input.copyTo(it) }
                } ?: return@runCatching null
                target.takeIf { it.length() > 0 && ImageUtils.loadFileThumb(it) != null }
            }.getOrNull()

            fun prekodovani(): File? = runCatching {
                val bmp = ImageUtils.loadUpright(app, uri, 4096) ?: return@runCatching null
                val target = File(restoreStore.dir(), "zdroj.jpg.tmp")
                target.outputStream().use {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
                }
                target.takeIf { it.length() > 0 }
            }.getOrNull()

            val docasny = withContext(Dispatchers.IO) {
                kopie() ?: prekodovani() ?: run {

                    kotlinx.coroutines.delay(1500)
                    kopie() ?: prekodovani()
                }
            }
            if (docasny == null) {
                _restoreNacita.value = false
                _restoreChyba.value = t(
                    "Fotku se nepodařilo načíst. Když je jen v cloudu, stáhni ji nejdřív do telefonu."
                )
                return@launch
            }
            val (vysledek, thumb) = withContext(Dispatchers.IO) {

                restoreStore.dir().listFiles()?.forEach { if (it != docasny) it.delete() }
                val cil = File(restoreStore.dir(), docasny.name.removeSuffix(".tmp"))
                docasny.renameTo(cil)
                cil to ImageUtils.loadFileThumb(cil)
            }

            _restore.value = _restore.value.copy(source = vysledek, thumb = thumb)
            restoreStore.save(_restore.value)
            _restoreNacita.value = false
        }
    }

    fun clearRestoreImage() {
        runCatching { restoreStore.dir().listFiles()?.forEach { it.delete() } }
        _restore.value = _restore.value.copy(source = null, thumb = null)
        restoreStore.save(_restore.value)
    }

    private val angleStore = AngleStore(app)

    private val _angle = MutableStateFlow(AngleScene())
    val angle: StateFlow<AngleScene> = _angle.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                val s = angleStore.load()
                s.source?.let { s.copy(thumb = ImageUtils.loadFileThumb(it)) } ?: s
            }

            _angle.value = restored
        }
    }

    fun updateAngle(zmena: (AngleScene) -> AngleScene) {
        _angle.value = zmena(_angle.value)
        angleStore.save(_angle.value)
    }

    fun pickAngleImage(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<android.app.Application>().contentResolver
                    val ext = (android.webkit.MimeTypeMap.getSingleton()
                        .getExtensionFromMimeType(resolver.getType(uri)) ?: "png").lowercase()
                    angleStore.dir().listFiles()?.forEach { it.delete() }
                    if (ext in setOf("png", "jpg", "jpeg", "webp")) {
                        val target = File(angleStore.dir(), "zdroj.$ext")
                        resolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { input.copyTo(it) }
                        } ?: return@runCatching null
                        target.takeIf { it.length() > 0 }
                    } else {

                        val bmp = ImageUtils.loadUpright(getApplication(), uri, 4096)
                            ?: return@runCatching null
                        val target = File(angleStore.dir(), "zdroj.jpg")
                        target.outputStream().use {
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
                        }
                        target
                    }
                }.getOrNull()
            } ?: return@launch
            val thumb = withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(vysledek) }

            _angle.value = _angle.value.copy(source = vysledek, thumb = thumb)
            angleStore.save(_angle.value)
        }
    }

    fun clearAngleImage() {
        runCatching { angleStore.dir().listFiles()?.forEach { it.delete() } }
        _angle.value = _angle.value.copy(source = null, thumb = null)
        angleStore.save(_angle.value)
    }

    private val swapStore = FaceSwapStore(app)

    private fun zapisNovySoubor(cil: File, zapis: (java.io.OutputStream) -> Unit) {
        val docasny = File(cil.parentFile, cil.name + ".zapis")
        docasny.outputStream().use(zapis)
        if (!docasny.renameTo(cil)) { cil.delete(); if (!docasny.renameTo(cil)) { docasny.copyTo(cil, overwrite = true); docasny.delete() } }
    }

    private val _swap = MutableStateFlow(FaceSwapScene())
    val swap: StateFlow<FaceSwapScene> = _swap.asStateFlow()

    init {
        viewModelScope.launch {

            val restored = withContext(Dispatchers.IO) {
                val s = swapStore.load()
                s.copy(
                    targetThumb = s.target?.let { ImageUtils.loadFileThumb(it) },
                    faceThumb = s.face?.let { ImageUtils.loadFileThumb(it) },
                )
            }
            _swap.value = restored
        }
    }

    private fun updateSwap(block: (FaceSwapScene) -> FaceSwapScene) {
        val next = block(_swap.value)
        _swap.value = next
        swapStore.save(next)
    }

    fun pickSwapTarget(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = withContext(Dispatchers.IO) {
                runCatching {

                    val bmp = ImageUtils.loadUpright(getApplication(), uri, 2560)
                        ?: return@runCatching null
                    val f = swapStore.targetFile()
                    zapisNovySoubor(f) {
                        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    f
                }.getOrNull()
            } ?: return@launch
            val thumb = withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(target) }

            withContext(Dispatchers.IO) { runCatching { swapStore.maskFile().delete() } }
            updateSwap { it.copy(target = target, targetThumb = thumb, mask = null) }
        }
    }

    fun pickSwapFace(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val target = swapStore.faceFile()
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), uri, target)
            } ?: return@launch
            updateSwap { it.copy(face = target, faceThumb = thumb) }
        }
    }

    fun clearSwap(druh: String) {
        if (druh == "face") {
            runCatching { swapStore.faceFile().delete() }
            updateSwap { it.copy(face = null, faceThumb = null) }
        } else {
            runCatching { swapStore.targetFile().delete() }
            runCatching { swapStore.maskFile().delete() }
            updateSwap { it.copy(target = null, targetThumb = null, mask = null) }
        }
    }

    fun setSwapMotor(m: cz.promptlab.h3video.data.SwapMotor) = updateSwap { it.copy(motor = m) }
    fun setSwapCast(c: cz.promptlab.h3video.data.SwapCast) = updateSwap { it.copy(cast = c) }

    fun ulozSwapMasku(maska: android.graphics.Bitmap) {
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    val soubor = swapStore.maskFile()
                    zapisNovySoubor(soubor) {
                        maska.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    soubor.takeIf { it.length() > 0 }
                }.getOrNull()
            } ?: return@launch
            updateSwap { it.copy(mask = f) }
        }
    }

    private val inpaintStore = InpaintStore(app)

    private val _inpaint = MutableStateFlow(InpaintScene())
    val inpaint: StateFlow<InpaintScene> = _inpaint.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                val s = inpaintStore.load()
                s.copy(thumb = s.source?.let { ImageUtils.loadFileThumb(it) })
            }
            if (restored.source != null || restored.prompt.isNotBlank()) _inpaint.value = restored
        }
    }

    private fun updateInpaint(block: (InpaintScene) -> InpaintScene) {
        val next = block(_inpaint.value)
        _inpaint.value = next
        inpaintStore.save(next)
    }

    fun setInpaintPrompt(text: String) = updateInpaint { it.copy(prompt = text) }
    fun setInpaintModel(model: InpaintModel) = updateInpaint {

        it.copy(model = model, lora = "")
    }
    fun setInpaintLora(lora: String) = updateInpaint { it.copy(lora = lora) }
    fun setInpaintLoraSila(v: Float) = updateInpaint { it.copy(loraSila = v) }
    fun setInpaintSila(v: Float) = updateInpaint { it.copy(sila = v) }

    fun setInpaintRezim(rezim: cz.promptlab.h3video.data.InpaintRezim) =
        updateInpaint { it.copy(rezim = rezim) }

    fun prepniInpaintSmer(smer: cz.promptlab.h3video.data.Smer) = updateInpaint {
        it.copy(smery = if (smer in it.smery) it.smery - smer else it.smery + smer)
    }

    fun setInpaintProcent(smer: cz.promptlab.h3video.data.Smer, v: Int) = updateInpaint {
        val krok = cz.promptlab.h3video.data.InpaintScene.PROCENT_KROK
        val hodnota = (Math.round(v.toFloat() / krok) * krok).coerceIn(
            cz.promptlab.h3video.data.InpaintScene.PROCENT_MIN,
            cz.promptlab.h3video.comfy.InpaintBuilder.ROZSIRENI_MAX,
        )
        it.copy(procenta = it.procenta + (smer to hodnota))
    }

    fun posliDoDomalovani(item: VideoItem) = posliDoInpaintu(item, cz.promptlab.h3video.data.InpaintRezim.MASKA)

    fun posliDoRozsireni(item: VideoItem) = posliDoInpaintu(item, cz.promptlab.h3video.data.InpaintRezim.ROZSIRIT)

    private fun posliDoInpaintu(item: VideoItem, rezim: cz.promptlab.h3video.data.InpaintRezim) {
        viewModelScope.launch {
            val zdroj = item.file(getApplication())
            val target = inpaintStore.sourceFile()
            val thumb = withContext(Dispatchers.IO) {
                ImageUtils.importToApp(getApplication(), Uri.fromFile(zdroj), target)
            } ?: return@launch
            withContext(Dispatchers.IO) { runCatching { inpaintStore.maskFile().delete() } }
            val (w, h) = withContext(Dispatchers.IO) { cz.promptlab.h3video.data.rozmerObrazku(target) }
            updateInpaint {
                it.copy(
                    source = target, thumb = thumb, mask = null, sirka = w, vyska = h,
                    rezim = rezim, model = InpaintModel.QWEN21,
                )
            }
            setMode(Mode.INPAINT)
            selectTab(Tab.CREATE)
        }
    }

    private val _inpaintLoras = MutableStateFlow<List<String>>(emptyList())

    val inpaintLoras: StateFlow<List<String>> = _inpaintLoras.asStateFlow()

    fun inpaintLoraNabidka(model: InpaintModel, vse: List<String>): List<String> =
        cz.promptlab.h3video.data.loryProModel(model, vse)

    private val _vramStav = MutableStateFlow("")
    val vramStav: StateFlow<String> = _vramStav.asStateFlow()

    private val _vramPracuje = MutableStateFlow(false)
    val vramPracuje: StateFlow<Boolean> = _vramPracuje.asStateFlow()

    fun zjistiVram(uvolnit: Boolean = false) {
        if (_vramPracuje.value) return
        _vramPracuje.value = true
        viewModelScope.launch { drzNazivu("vram") {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val client = ComfyClient(settings.serverUrl)
                    if (uvolnit) {
                        client.freeMemory()
                        kotlinx.coroutines.delay(1200)
                    }
                    val (volno, celkem) = client.vram()
                        ?: return@runCatching t("Server o paměti grafiky nic neřekl.")
                    val gb = { b: Long -> b.toDouble() / (1024 * 1024 * 1024) }
                    val podil = volno.toDouble() / celkem
                    val zaklad = t("Volných %.1f z %.1f GB.")
                        .format(gb(volno), gb(celkem))
                    zaklad + " " + when {
                        podil >= 0.75 -> t("Grafika je volná, generování poběží naplno.")
                        podil >= 0.55 -> t("Na obrázky to stačí; u videa se může model dohrávat z RAM.")
                        else -> t("Málo místa — něco jiného na počítači grafiku drží. " +
                            "Zavři hru nebo prohlížeč a zkus uvolnit znovu.")
                    }
                }.getOrElse { t("Nepodařilo se zeptat serveru na paměť grafiky.") }
            }
            _vramStav.value = text
            _vramPracuje.value = false
        }
}
    }

    fun refreshInpaintLoras() {
        if (_inpaintLoras.value.isNotEmpty()) return
        viewModelScope.launch {
            val nalezene = withContext(Dispatchers.IO) {
                runCatching { ComfyClient(settings.serverUrl).loraNames() }
                    .getOrDefault(emptyList())
            }
            if (nalezene.isNotEmpty()) _inpaintLoras.value = nalezene
        }
    }

    fun pickInpaintImage(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val source = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = ImageUtils.loadUpright(getApplication(), uri, 2560)
                        ?: return@runCatching null
                    val f = inpaintStore.sourceFile()
                    zapisNovySoubor(f) {
                        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    f
                }.getOrNull()
            } ?: return@launch
            val thumb = withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(source) }

            withContext(Dispatchers.IO) { runCatching { inpaintStore.maskFile().delete() } }
            val (w, h) = withContext(Dispatchers.IO) { cz.promptlab.h3video.data.rozmerObrazku(source) }
            updateInpaint { it.copy(source = source, thumb = thumb, mask = null, sirka = w, vyska = h) }
        }
    }

    fun clearInpaintImage() {
        runCatching { inpaintStore.sourceFile().delete() }
        runCatching { inpaintStore.maskFile().delete() }
        updateInpaint { it.copy(source = null, thumb = null, mask = null, sirka = 0, vyska = 0) }
    }

    fun ulozInpaintMasku(maska: android.graphics.Bitmap) {
        viewModelScope.launch {
            val f = withContext(Dispatchers.IO) {
                runCatching {
                    val soubor = inpaintStore.maskFile()
                    zapisNovySoubor(soubor) {
                        maska.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                    }
                    soubor.takeIf { it.length() > 0 }
                }.getOrNull()
            } ?: return@launch
            updateInpaint { it.copy(mask = f) }
        }
    }

    private val upscaleStore = UpscaleStore(app)

    private val _upscale = MutableStateFlow(UpscaleScene())
    val upscale: StateFlow<UpscaleScene> = _upscale.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) { upscaleStore.load() }
            if (restored.source != null) _upscale.value = restored
        }
    }

    private fun updateUpscale(block: (UpscaleScene) -> UpscaleScene) {
        val next = block(_upscale.value)
        _upscale.value = next
        upscaleStore.save(next)
    }

    fun setUpscaleGrid(grid: String) = updateUpscale { it.copy(grid = grid) }

    fun setUpscaleMetoda(m: cz.promptlab.h3video.data.UpscaleMetoda) =
        updateUpscale { it.copy(metoda = m) }

    fun setDlssNasobek(n: String) = updateUpscale { it.copy(dlssNasobek = n) }

    fun setChytreNasobek(n: Float) = updateUpscale { it.copy(chytreNasobek = n) }

    fun setDlssStyl(s: cz.promptlab.h3video.data.DlssStyl) = updateUpscale { it.copy(dlssStyl = s) }

    fun setDlssSila(v: Float) = updateUpscale { it.copy(dlssSila = v) }

    fun setDlssPlet(v: Boolean) = updateUpscale { it.copy(dlssPlet = v) }

    fun setRealSila(v: Float) = updateUpscale { it.copy(realSila = v) }

    fun setKandinskyNasobek(v: String) = updateUpscale { it.copy(kandinskyNasobek = v) }

    fun setKandinskyKreativita(v: Int) = updateUpscale { it.copy(kandinskyKreativita = v) }

    fun pickUpscaleImage(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<android.app.Application>().contentResolver
                    val ext = (android.webkit.MimeTypeMap.getSingleton()
                        .getExtensionFromMimeType(resolver.getType(uri)) ?: "png").lowercase()
                    upscaleStore.dir().listFiles()?.forEach { it.delete() }
                    if (ext in setOf("png", "jpg", "jpeg", "webp")) {
                        val target = File(upscaleStore.dir(), "zdroj.$ext")
                        resolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { input.copyTo(it) }
                        } ?: return@runCatching null
                        target.takeIf { it.length() > 0 }
                    } else {

                        val bmp = ImageUtils.loadUpright(getApplication(), uri, 4096)
                            ?: return@runCatching null
                        val target = File(upscaleStore.dir(), "zdroj.jpg")
                        target.outputStream().use {
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it)
                        }
                        target
                    }
                }.getOrNull()
            } ?: return@launch
            val thumb = withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(vysledek) }
            updateUpscale { it.copy(source = vysledek, thumb = thumb) }
        }
    }

    fun clearUpscaleImage() {
        runCatching { upscaleStore.dir().listFiles()?.forEach { it.delete() } }
        updateUpscale { it.copy(source = null, thumb = null) }
    }

    fun posliDoZvetseni(
        item: VideoItem,

        metoda: cz.promptlab.h3video.data.UpscaleMetoda? = null,
    ) {
        viewModelScope.launch {
            val vysledek = withContext(Dispatchers.IO) {
                runCatching {
                    val zdroj = item.file(getApplication())
                    val ext = item.fileName.substringAfterLast('.', "png")
                    upscaleStore.dir().listFiles()?.forEach { it.delete() }
                    val target = File(upscaleStore.dir(), "zdroj.$ext")
                    zdroj.copyTo(target, overwrite = true)
                    target
                }.getOrNull()
            } ?: return@launch
            val thumb = withContext(Dispatchers.IO) { ImageUtils.loadFileThumb(vysledek) }
            updateUpscale { it.copy(source = vysledek, thumb = thumb, metoda = metoda ?: it.metoda) }
            setMode(Mode.UPSCALE)
            selectTab(Tab.CREATE)
        }
    }

    private val konceptyPrefs by lazy {
        getApplication<Application>().getSharedPreferences("koncepty_karet", android.content.Context.MODE_PRIVATE)
    }
    private val konceptyZamek = kotlinx.coroutines.sync.Mutex()

    private val konceptyServer = mutableMapOf<String, org.json.JSONObject>()

    private val konceptySoubory = java.util.concurrent.ConcurrentHashMap<String, String>()

    @Volatile private var konceptPrebira = false

    private val _konceptNabidka = MutableStateFlow<cz.promptlab.h3video.data.Koncepty.Koncept?>(null)

    val konceptNabidka: StateFlow<cz.promptlab.h3video.data.Koncepty.Koncept?> = _konceptNabidka.asStateFlow()

    private val _konceptChyba = MutableStateFlow<String?>(null)

    val konceptChyba: StateFlow<String?> = _konceptChyba.asStateFlow()
    fun zavriKonceptChybu() { _konceptChyba.value = null }

    private val _konceptyNaposledy = MutableStateFlow<List<cz.promptlab.h3video.data.Koncepty.Shrnuti>>(emptyList())

    val konceptyNaposledy: StateFlow<List<cz.promptlab.h3video.data.Koncepty.Shrnuti>> = _konceptyNaposledy.asStateFlow()

    private fun konceptyZapnute() = settings.serverConfigured && settings.serverPocket

    private fun zarizeniKonceptu(): String {
        konceptyPrefs.getString("zarizeni", null)?.takeIf { it.startsWith("appka-") }?.let { return it }
        val nove = "appka-" + java.util.UUID.randomUUID().toString().replace("-", "").take(12)
        konceptyPrefs.edit().putString("zarizeni", nove).apply()
        return nove
    }

    private fun mistniKonceptu(karta: String) = cz.promptlab.h3video.data.Koncepty.Mistni(
        konceptyPrefs.getLong("znamy_$karta", 0L), konceptyPrefs.getBoolean("ceka_$karta", false),
    )

    private fun ulozMistniKonceptu(karta: String, znamy: Long? = null, ceka: Boolean? = null, odeslano: org.json.JSONObject? = null) {
        konceptyPrefs.edit().apply {
            if (znamy != null) putLong("znamy_$karta", znamy)
            if (ceka != null) putBoolean("ceka_$karta", ceka)
            if (odeslano != null) putString("odeslano_$karta", odeslano.toString())
        }.apply()
    }

    private fun odeslanoKonceptu(karta: String): org.json.JSONObject? =
        konceptyPrefs.getString("odeslano_$karta", null)?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }

    private fun stavKaretProKoncept() = cz.promptlab.h3video.data.Koncepty.StavKaret(
        params = _params.value, edit = _edit.value, aio = _aio.value, upscale = _upscale.value,
        inpaint = _inpaint.value, music = _music.value, uprava = _uprava.value, sbFilm = _sbFilm.value,
        talk = _scene.value, threeStepRefs = _threeStepRefs.value.map { it.soubor }, h3image = _h3image.value,
    )

    private fun klicSouboru(f: File) = "${f.absolutePath}|${f.length()}|${f.lastModified()}"

    private fun otiskSouboru(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { vstup ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = vstup.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun poleKonceptu(m: Mode, s: cz.promptlab.h3video.data.Koncepty.StavKaret = stavKaretProKoncept()): org.json.JSONObject? {
        val soubory = mutableListOf<File>()
        cz.promptlab.h3video.data.Koncepty.naPole(m, s) { f -> soubory += f; "" } ?: return null
        val klient = ComfyClient(settings.serverUrl)
        for (f in soubory.distinct()) {
            if (!f.isFile) continue
            val k = klicSouboru(f)
            if (konceptySoubory[k] != null) continue
            val jmeno = runCatching {
                klient.uploadDoKonceptu(f, cz.promptlab.h3video.data.Koncepty.jmenoSouboru(otiskSouboru(f), f.extension))
            }.getOrNull() ?: return null
            konceptySoubory[k] = jmeno
        }
        return cz.promptlab.h3video.data.Koncepty.naPole(m, s) { f -> konceptySoubory[klicSouboru(f)] }
    }

    private suspend fun ulozKoncept(m: Mode, stav: cz.promptlab.h3video.data.Koncepty.StavKaret? = null) {
        if (!konceptyZapnute() || !cz.promptlab.h3video.data.Koncepty.umi(m) || konceptPrebira) return
        val karta = m.name
        val pole = withContext(Dispatchers.IO) { if (stav != null) poleKonceptu(m, stav) else poleKonceptu(m) }
        if (pole == null) {
            ulozMistniKonceptu(karta, ceka = true)
            return
        }
        val odeslano = odeslanoKonceptu(karta)
        if (odeslano != null && cz.promptlab.h3video.data.Koncepty.stejne(pole, odeslano)) {
            ulozMistniKonceptu(karta, ceka = false)
            return
        }

        if (odeslano == null && cz.promptlab.h3video.data.Koncepty.prazdne(pole)) {
            ulozMistniKonceptu(karta, odeslano = pole)
            return
        }
        ulozMistniKonceptu(karta, ceka = true)
        val ja = zarizeniKonceptu()

        val cizi = withContext(Dispatchers.IO) { cz.promptlab.h3video.data.KonceptyKlient(settings.serverUrlRaw).nacti(karta) }
            ?: return
        val krok = cz.promptlab.h3video.data.Koncepty.rozhodni(cizi.koncept, ja, mistniKonceptu(karta), false)
        if (krok is cz.promptlab.h3video.data.Koncepty.Krok.Nabidnout) {
            if (_params.value.mode == m) _konceptNabidka.value = krok.k
            return
        }
        val k = cz.promptlab.h3video.data.Koncepty.Koncept(
            karta = karta, verze = cz.promptlab.h3video.data.Koncepty.VERZE,
            zmeneno = cz.promptlab.h3video.data.Koncepty.casZapisu(System.currentTimeMillis(), mistniKonceptu(karta).znamy),
            zdroj = cz.promptlab.h3video.data.Koncepty.ZDROJ_APPKA, zarizeni = ja,
            popis = cz.promptlab.h3video.data.Koncepty.popis(pole),
            pole = cz.promptlab.h3video.data.Koncepty.sluc(konceptyServer[karta], pole),
        )
        val po = withContext(Dispatchers.IO) {
            cz.promptlab.h3video.data.KonceptyKlient(settings.serverUrlRaw).zapis(k)
        } ?: return
        konceptyServer[karta] = po.first.pole
        when {
            po.second -> ulozMistniKonceptu(karta, znamy = po.first.zmeneno, ceka = false, odeslano = pole)

            po.first.zarizeni != ja -> if (_params.value.mode == m) _konceptNabidka.value = po.first
            else -> ulozMistniKonceptu(karta, znamy = po.first.zmeneno)
        }
    }

    fun synchronizujKoncept(prevzit: Boolean = false) {
        overPisare()
        if (!konceptyZapnute()) return
        val m = _params.value.mode
        viewModelScope.launch {
            konceptyZamek.withLock {
                val klient = cz.promptlab.h3video.data.KonceptyKlient(settings.serverUrlRaw)
                withContext(Dispatchers.IO) { klient.seznam() }?.let { seznam ->
                    _konceptyNaposledy.value = cz.promptlab.h3video.data.Koncepty.naposledy(
                        seznam, zarizeniKonceptu(), cz.promptlab.h3video.data.Koncepty.KARTY.map { it.name }.toSet(),
                        System.currentTimeMillis(),
                    )
                }
                if (!cz.promptlab.h3video.data.Koncepty.umi(m)) {
                    _konceptNabidka.value = null
                    return@withLock
                }
                val karta = m.name
                val nacteno = withContext(Dispatchers.IO) { klient.nacti(karta) } ?: return@withLock
                if (_params.value.mode != m) return@withLock
                val server = nacteno.koncept
                if (server != null) konceptyServer[karta] = server.pole
                val ja = zarizeniKonceptu()
                if (prevzit && server != null && server.zarizeni != ja) {
                    pouzijKoncept(m, server)
                    return@withLock
                }
                val mistni = mistniKonceptu(karta)
                val vlastni = withContext(Dispatchers.Default) {
                    cz.promptlab.h3video.data.Koncepty.naPole(m, stavKaretProKoncept()) { "x" }
                } ?: return@withLock
                when (val krok = cz.promptlab.h3video.data.Koncepty.rozhodni(server, ja, mistni,
                    cz.promptlab.h3video.data.Koncepty.prazdne(vlastni))) {
                    is cz.promptlab.h3video.data.Koncepty.Krok.Prevzit -> pouzijKoncept(m, krok.k)
                    is cz.promptlab.h3video.data.Koncepty.Krok.Nabidnout -> _konceptNabidka.value = krok.k
                    cz.promptlab.h3video.data.Koncepty.Krok.Nic -> {
                        _konceptNabidka.value = null
                        if (mistni.ceka) ulozKoncept(m)
                    }
                }
            }
        }
    }

    fun pokracovatKoncept() {
        val k = _konceptNabidka.value ?: return
        val m = Mode.entries.firstOrNull { it.name == k.karta } ?: return
        viewModelScope.launch { konceptyZamek.withLock { pouzijKoncept(m, k) } }
    }

    fun zahoditKoncept() {
        val k = _konceptNabidka.value ?: return
        ulozMistniKonceptu(k.karta, znamy = maxOf(mistniKonceptu(k.karta).znamy, k.zmeneno))
        _konceptNabidka.value = null
        synchronizujKoncept()
    }

    fun otevriRozpracovane(s: cz.promptlab.h3video.data.Koncepty.Shrnuti, prevzit: Boolean = true) {
        val m = Mode.entries.firstOrNull { it.name == s.karta } ?: return

        if (_params.value.mode != m) prepniKartu(m)
        selectTab(Tab.CREATE)
        synchronizujKoncept(prevzit = prevzit)
    }

    private suspend fun pouzijKoncept(m: Mode, k: cz.promptlab.h3video.data.Koncepty.Koncept) {
        _konceptNabidka.value = null
        konceptPrebira = true
        try {
            konceptyServer[k.karta] = k.pole
            val sloty = cz.promptlab.h3video.data.Koncepty.prevezmi(m, k.pole, stavKaretProKoncept()).second

            _konceptChyba.value = null
            val klient = ComfyClient(settings.serverUrl)
            val slozka = File(getApplication<Application>().cacheDir, "koncepty").apply { mkdirs() }
            val stazene = ArrayList<Pair<cz.promptlab.h3video.data.Koncepty.Slot, File>>()

            for (slot in sloty.sortedBy { if (it.kam == "inpaint.mask") 1 else 0 }) {
                val jmeno = slot.jmeno.substringAfterLast('/')
                val podslozka = slot.jmeno.substringBeforeLast('/', "")
                val cil = File(slozka, jmeno.filter { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }.ifEmpty { "soubor" })
                val f = withContext(Dispatchers.IO) {
                    runCatching {
                        if (!cil.isFile || cil.length() == 0L) klient.download(klient.viewUrl(jmeno, podslozka, "input"), cil) { _, _ -> }
                        cil.takeIf { it.isFile && it.length() > 0 }
                    }.getOrNull()
                }
                if (f == null) {
                    _konceptChyba.value = t("Rozpracovanou verzi se nepodařilo stáhnout celou. Tvoje zadání zůstalo beze změny, zkus to znovu.")
                    if (_params.value.mode == m) _konceptNabidka.value = k
                    return
                }
                stazene += slot to f
            }
            val (n, kVlozeni) = prevezmiCerstve(m, k.pole, sloty, stazene)
            vlozPrevzate(m, n, kVlozeni)

            val po = withContext(Dispatchers.IO) { poleKonceptu(m) }
            ulozMistniKonceptu(k.karta, znamy = k.zmeneno, ceka = false, odeslano = po ?: k.pole)
        } finally {
            konceptPrebira = false
        }
    }

    private fun prevezmiCerstve(
        m: Mode, pole: org.json.JSONObject, sloty: List<cz.promptlab.h3video.data.Koncepty.Slot>,
        pripravene: List<Pair<cz.promptlab.h3video.data.Koncepty.Slot, File>>,
    ): Pair<cz.promptlab.h3video.data.Koncepty.StavKaret, List<Pair<cz.promptlab.h3video.data.Koncepty.Slot, File>>> {
        val (n, nove) = cz.promptlab.h3video.data.Koncepty.prevezmi(m, pole, stavKaretProKoncept())

        if (nove.size != sloty.size) return n to pripravene
        val podle = sloty.zip(nove).toMap()
        return n to pripravene.map { (slot, f) -> (podle[slot] ?: slot) to f }
    }

    private suspend fun vlozPrevzate(
        m: Mode, n: cz.promptlab.h3video.data.Koncepty.StavKaret,
        stazene: List<Pair<cz.promptlab.h3video.data.Koncepty.Slot, File>>,
    ) {

        val otevrena = _params.value.mode == m
        when (m) {
            Mode.IMAGE, Mode.SBLIST -> {
                if (otevrena) update { n.params.copy(mode = it.mode) }
                updateH3Image { n.h3image }
            }
            Mode.THREESTEP -> {
                if (otevrena) update { n.params.copy(mode = it.mode) }
                _threeStepRefs.value.forEach { r -> runCatching { r.soubor.delete() } }
                _threeStepRefs.value = emptyList()
            }
            Mode.EDIT -> updateEdit { n.edit }
            Mode.ALLINONE -> updateAio { n.aio }
            Mode.UPSCALE -> updateUpscale { n.upscale }
            Mode.INPAINT -> updateInpaint { n.inpaint }
            Mode.SBFILM -> updateSbFilm { n.sbFilm }
            Mode.TALK -> updateScene { n.talk }
            Mode.MUSIC -> updateMusic { n.music }
            Mode.UPRAVA_VIDEA -> updateUprava { n.uprava }
            else -> Unit
        }
        for ((slot, f) in stazene) {
            val pred = stavKaretProKoncept()
            if (!vlozSlotKonceptu(slot, f)) continue

            var cekej = 0
            while (stavKaretProKoncept() == pred && cekej < 75) {
                kotlinx.coroutines.delay(200)
                cekej++
            }
        }

        if (m == Mode.ALLINONE) updateAio { it.copy(useLastFrame = n.aio.useLastFrame) }

        if (m == Mode.UPRAVA_VIDEA && n.uprava.hlasId.isNotBlank() && n.uprava.hlasVzorek == null) {
            setUpravaHlas(cz.promptlab.h3video.higgs.Voice(
                id = n.uprava.hlasId, name = n.uprava.hlasNazev.ifBlank { n.uprava.hlasId },
                language = "", isPreset = false, seconds = 0f,
            ))
        }
    }

    private var pevnySeedPristiBeh: cz.promptlab.h3video.data.PevnySeed? = null

    private val _znovuZprava = MutableStateFlow<String?>(null)

    val znovuZprava: StateFlow<String?> = _znovuZprava.asStateFlow()
    fun zavriZnovuZpravu() { _znovuZprava.value = null }

    private fun stavProKartu(m: Mode): cz.promptlab.h3video.data.Koncepty.StavKaret = stavKaretProKoncept().let { s ->
        if (s.params.mode == m) s
        else s.copy(params = s.params.copy(mode = m, prompt = settings.promptFor(m), aspect = settings.aspectFor(m) ?: s.params.aspect))
    }

    fun znovuSUpravou(item: VideoItem, prepsat: Boolean = false, spustit: Boolean = false): Boolean {
        val zs = cz.promptlab.h3video.data.ZnovuSUpravou
        val koncepty = cz.promptlab.h3video.data.Koncepty
        val m = zs.karta(item) ?: return true
        val snimek = zs.rozeber(item.zadani)
        val stav = stavProKartu(m)

        val stare = if (snimek == null) zs.textDoStavu(m, item.prompt, stav) else null
        if (!prepsat) {
            val jmena: (File) -> String? = snimek?.let(zs::jmenaPodle) ?: { "x" }
            val vracene = snimek?.pole ?: stare?.let { koncepty.naPole(m, it, jmena) }
            if (vracene != null && zs.jine(koncepty.naPole(m, stav, jmena), vracene)) return false
        }
        _znovuZprava.value = null
        setMode(m)
        selectTab(Tab.CREATE)
        viewModelScope.launch {
            konceptyZamek.withLock {
                if (snimek != null) pouzijSnimekKarty(m, snimek)
                else if (stare != null) {

                    update { stare.params.copy(mode = it.mode) }
                    updateH3Image { it.copy(prompt = stare.h3image.prompt, dej = stare.h3image.dej) }
                    updateEdit { it.copy(prompt = stare.edit.prompt) }
                    updateAio { it.copy(prompt = stare.aio.prompt) }
                    updateInpaint { it.copy(prompt = stare.inpaint.prompt) }
                    updateMusic { it.copy(styl = stare.music.styl) }
                }

                pevnySeedPristiBeh = if (item.seed > 0L) cz.promptlab.h3video.data.PevnySeed(m, item.seed) else null
            }

            if (spustit) {
                val chyba = validation(_params.value)
                if (chyba != null) _znovuZprava.value = t("Zadání se nedá rovnou spustit: %s").format(chyba) else start()
            }
        }
        return true
    }

    fun znovuStejneJde(item: VideoItem): Boolean {
        val zs = cz.promptlab.h3video.data.ZnovuSUpravou
        val m = zs.karta(item) ?: return false
        return zs.rozeber(item.zadani) != null || zs.textDoStavu(m, item.prompt, stavProKartu(m)) != null
    }

    suspend fun puvodVysledku(item: VideoItem, vylepsene: String?): cz.promptlab.h3video.data.PuvodVysledku.Puvod? =
        withContext(Dispatchers.IO) {
            runCatching {
                ComfyClient(settings.serverUrl).history(item.id)?.let { cz.promptlab.h3video.data.PuvodVysledku.zHistorie(it, vylepsene) }
            }.getOrNull()?.takeUnless { it.prazdny }
        }

    suspend fun kontrolaVidea(item: VideoItem, znovu: Boolean): cz.promptlab.h3video.data.KontrolaVidea.Stav =
        withContext(Dispatchers.IO) {
            val cesta = item.cestaNaPc
            if (cesta.isBlank() || !item.isVideoFile) cz.promptlab.h3video.data.KontrolaVidea.Stav.Neumi
            else cz.promptlab.h3video.data.KontrolaVidea.zOdpovedi(
                runCatching { ComfyClient(settings.serverUrl).kontrolaVidea(cesta, znovu) }.getOrNull(),
            )
        }

    fun zadaniKarty(m: Mode): String {
        val s = stavProKartu(m)
        return when (m) {
            Mode.H3IMAGE -> s.h3image.prompt
            Mode.IMAGE -> if (jeH3Obrazek(s.params)) s.h3image.prompt else s.params.prompt
            Mode.EDIT -> s.edit.prompt
            Mode.ALLINONE -> s.aio.prompt
            Mode.INPAINT -> s.inpaint.prompt
            Mode.MUSIC -> s.music.styl
            else -> s.params.prompt
        }
    }

    private suspend fun pouzijSnimekKarty(m: Mode, snimek: cz.promptlab.h3video.data.ZnovuSUpravou.Snimek) {
        val zs = cz.promptlab.h3video.data.ZnovuSUpravou
        konceptPrebira = true
        try {
            val sloty = cz.promptlab.h3video.data.Koncepty.prevezmi(m, snimek.pole, stavKaretProKoncept()).second

            val klient = ComfyClient(settings.serverUrl)
            val slozka = File(getApplication<Application>().cacheDir, "koncepty").apply { mkdirs() }
            val pripravene = ArrayList<Pair<cz.promptlab.h3video.data.Koncepty.Slot, File>>()
            var chybi = 0
            for ((i, slot) in sloty.sortedBy { if (it.kam == "inpaint.mask") 1 else 0 }.withIndex()) {
                val jmeno = slot.jmeno.substringAfterLast('/')
                val cisty = jmeno.filter { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }.ifEmpty { "soubor" }
                val f = withContext(Dispatchers.IO) {
                    runCatching {
                        val mistni = zs.mistniSoubor(snimek.mistni[slot.jmeno])
                        when {
                            mistni != null -> mistni.copyTo(File(slozka, "znovu_${i}_$cisty"), overwrite = true)
                            slot.jmeno.startsWith(zs.MISTNI) || !konceptyZapnute() -> null
                            else -> File(slozka, cisty).also { cil ->
                                if (!cil.isFile || cil.length() == 0L)
                                    klient.download(klient.viewUrl(jmeno, slot.jmeno.substringBeforeLast('/', ""), "input"), cil) { _, _ -> }
                            }
                        }?.takeIf { it.isFile && it.length() > 0 }
                    }.getOrNull()
                }
                if (f == null) chybi++ else pripravene += slot to f
            }
            val (n, kVlozeni) = prevezmiCerstve(m, snimek.pole, sloty, pripravene)
            vlozPrevzate(m, n, kVlozeni)
            if (chybi > 0) _znovuZprava.value =
                t("Zadání je zpátky v kartě. Některé soubory už nejsou k dispozici (%d) — vlož je znovu.").format(chybi)
        } finally {
            konceptPrebira = false
        }
    }

    private fun vlozNahravkuKonceptu(key: Int, f: File) {
        viewModelScope.launch {
            val soubor = withContext(Dispatchers.IO) {
                runCatching { talkStore.audioTake(key).also { f.copyTo(it, overwrite = true) } }.getOrNull()
            } ?: return@launch
            updateScene { s ->
                s.copy(lines = s.lines.map { l ->
                    if (l.key != key) l else l.copy(audio = soubor, status = VoiceStatus.READY, error = "")
                })
            }
        }
    }

    private fun vlozSlotKonceptu(slot: cz.promptlab.h3video.data.Koncepty.Slot, f: File): Boolean {
        val uri = Uri.fromFile(f)
        when (slot.kam) {
            "edit.source" -> pickEditImage("source", uri)
            "edit.person" -> pickEditImage("person", uri)
            "edit.ref" -> pickEditImage("reference${slot.klic + 3}", uri)
            "aio.first" -> pickAioImage("first", slot.klic, uri)
            "aio.last" -> pickAioImage("last", slot.klic, uri)
            "aio.ref" -> pickAioImage("ref", slot.klic, uri)
            "aio.key" -> pickAioImage("key", slot.klic, uri)
            "aio.refvideo" -> pickAioVideo("refvideo", uri)
            "aio.source" -> pickAioVideo("source", uri)
            "upscale.source" -> pickUpscaleImage(uri)
            "inpaint.source" -> pickInpaintImage(uri)
            "inpaint.mask" -> {
                val bmp = android.graphics.BitmapFactory.decodeFile(f.absolutePath) ?: return false
                ulozInpaintMasku(bmp)
            }
            "sbfilm.storyboard" -> pickSbStoryboard(uri)
            "sbfilm.postava" -> addSbPostava(uri)
            "talk.speaker" -> pickSpeakerImage(slot.klic, uri)
            "talk.prostredi" -> pickTalkProstredi(uri)
            "talk.line" -> vlozNahravkuKonceptu(slot.klic, f)
            "music.predloha" -> pickMusicPredloha(uri)
            "uprava.video" -> pickUpravaVideo(uri, zachovatUsek = true)
            "uprava.postava" -> pickUpravaPostava(uri)
            "uprava.ref" -> pickUpravaRefs(listOf(uri))
            "uprava.reference" -> pickUpravaReference(uri)
            "threestep.ref" -> pickThreeStepRef(_threeStepRefs.value.size, uri)
            else -> return false
        }
        return true
    }

    private val oblibenaPrefs by lazy {
        getApplication<Application>().getSharedPreferences("oblibena_zadani", android.content.Context.MODE_PRIVATE)
    }
    private val oblibenaZamek = kotlinx.coroutines.sync.Mutex()
    private val _oblibenaStav by lazy {
        MutableStateFlow(cz.promptlab.h3video.data.OblibenaZadani.stavZJson(oblibenaPrefs.getString("stav", null)))
    }
    private val _oblibena by lazy { MutableStateFlow(_oblibenaStav.value.seznam) }

    val oblibena: StateFlow<List<cz.promptlab.h3video.data.OblibenaZadani.Polozka>> by lazy { _oblibena.asStateFlow() }

    private fun zapisOblibena(s: cz.promptlab.h3video.data.OblibenaZadani.Stav) {
        if (s == _oblibenaStav.value) return
        _oblibenaStav.value = s
        _oblibena.value = s.seznam
        oblibenaPrefs.edit().putString("stav", cz.promptlab.h3video.data.OblibenaZadani.stavNaJson(s).toString()).apply()
    }

    fun ulozOblibene(nazev: String, text: String) {
        val id = "a" + java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        zapisOblibena(cz.promptlab.h3video.data.OblibenaZadani.pridej(_oblibenaStav.value, id, nazev, text))
        synchronizujOblibena()
    }

    fun smazOblibene(id: String) {
        zapisOblibena(cz.promptlab.h3video.data.OblibenaZadani.smaz(_oblibenaStav.value, id))
        synchronizujOblibena()
    }

    fun vratOblibene(p: cz.promptlab.h3video.data.OblibenaZadani.Polozka, misto: Int) {
        zapisOblibena(cz.promptlab.h3video.data.OblibenaZadani.vrat(_oblibenaStav.value, p, misto))
        synchronizujOblibena()
    }

    fun synchronizujOblibena() {
        if (!settings.serverConfigured || !settings.serverPocket) return
        val adresa = settings.serverUrlRaw
        viewModelScope.launch {
            oblibenaZamek.withLock {
                val oz = cz.promptlab.h3video.data.OblibenaZadani
                val klient = cz.promptlab.h3video.data.OblibenaZadaniKlient(adresa)

                repeat(2) {

                    val mistni = _oblibenaStav.value
                    val pred = if (oblibenaPrefs.getString("server", null) == adresa) mistni
                        else mistni.copy(smazane = emptySet(), znama = emptySet())
                    val server = withContext(Dispatchers.IO) { klient.nacti() } ?: return@withLock
                    val krok = oz.sluc(pred, server)
                    val po = if (!krok.zapsat) krok.stav
                    else oz.poZapisu(withContext(Dispatchers.IO) { klient.zapis(krok.stav.seznam) } ?: return@withLock)
                    oblibenaPrefs.edit().putString("server", adresa).apply()
                    if (_oblibenaStav.value != mistni) {

                        zapisOblibena(oz.poSoubehu(mistni, _oblibenaStav.value, po.seznam))
                        return@repeat
                    }
                    zapisOblibena(po)
                    return@withLock
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    private fun hlidejKoncepty() {
        val zmeny: List<kotlinx.coroutines.flow.Flow<Any?>> = listOf(
            _params, _edit, _aio, _upscale, _inpaint, _music, _uprava, _sbFilm, _scene, _threeStepRefs, _h3image,
        )
        viewModelScope.launch {
            combine(zmeny) { it.toList() }
                .drop(1)
                .debounce(1_500)
                .collectLatest {
                    if (!konceptyZapnute() || konceptPrebira) return@collectLatest
                    konceptyZamek.withLock { ulozKoncept(_params.value.mode) }
                }
        }
    }

    init {
        hlidejKoncepty()
    }
}

private const val PREPIS_VOLNA_VRAM_B = 11L * 1024 * 1024 * 1024
