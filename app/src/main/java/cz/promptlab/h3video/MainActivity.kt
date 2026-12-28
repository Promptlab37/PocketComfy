package cz.promptlab.h3video

import cz.promptlab.h3video.data.t

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import cz.promptlab.h3video.data.AppSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import cz.promptlab.h3video.ui.theme.Ok
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.engine.GenState
import cz.promptlab.h3video.engine.GenerationEngine
import cz.promptlab.h3video.engine.kind
import cz.promptlab.h3video.engine.stageText
import cz.promptlab.h3video.ui.FailureScreen
import cz.promptlab.h3video.ui.GenerateScreen
import cz.promptlab.h3video.ui.HistoryScreen
import cz.promptlab.h3video.ui.ProgressScreen
import cz.promptlab.h3video.ui.ResultScreen
import cz.promptlab.h3video.ui.SettingsScreen
import cz.promptlab.h3video.ui.UpdateDialog
import cz.promptlab.h3video.comfy.Stage
import cz.promptlab.h3video.ui.theme.AccentBrush
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.H3Theme
import cz.promptlab.h3video.ui.theme.pozadiAplikace
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.naServeru

class MainActivity : ComponentActivity() {

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        cz.promptlab.h3video.engine.GenerationService.prevezmiVysledek(intent)
        cz.promptlab.h3video.engine.GenerationService.prevezmiAsistenta(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) cz.promptlab.h3video.engine.GenerationService.prevezmiVysledek(intent)
        if (savedInstanceState == null) cz.promptlab.h3video.engine.GenerationService.prevezmiAsistenta(intent)

        runCatching {
            val s = cz.promptlab.h3video.data.AppSettings(this)
            cz.promptlab.h3video.ui.VyberFotek.zeSouboru = s.vyberZeSouboru
            cz.promptlab.h3video.ui.VyberFotek.hledatNaInternetu = s.hledatNaInternetu
        }

        runCatching {
            val tmava = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = tmava, navigationBarStyle = tmava)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        cz.promptlab.h3video.ui.theme.Vzhled.motiv =
            cz.promptlab.h3video.ui.theme.Motiv.zUlozeneho(cz.promptlab.h3video.data.AppSettings(this).vzhled)
        setContent { H3Theme { Root() } }
    }

    private fun schovejNavigaci() {
        runCatching {
            val app = AppSettings(this)
            val rizeni = WindowCompat.getInsetsController(window, window.decorView)
            rizeni.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (app.skryvatNavigaci) {
                rizeni.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                rizeni.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    override fun onResume() {
        super.onResume()
        schovejNavigaci()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) schovejNavigaci()
    }
}

@Composable
private fun Root(vm: MainViewModel = viewModel()) {

    if (BuildConfig.DEBUG) {
        val aktivita = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
        androidx.compose.runtime.LaunchedEffect(Unit) {
            aktivita?.intent?.getStringExtra("ukazka_sb")?.let { vm.ukazkaSbBehu(it) }
        }
    }

    val serverConfigured by vm.serverConfigured.collectAsStateWithLifecycle()
    if (!serverConfigured) {
        cz.promptlab.h3video.ui.OnboardingScreen(vm)
        return
    }

    val oblibena by vm.oblibena.collectAsStateWithLifecycle()
    androidx.compose.runtime.CompositionLocalProvider(
        cz.promptlab.h3video.ui.LocalOblibenaZadani provides androidx.compose.runtime.remember(oblibena) {
            cz.promptlab.h3video.ui.OblibenaAkce(oblibena, vm::ulozOblibene, vm::smazOblibene, vm::vratOblibene)
        },
    ) { RootObsah(vm) }
}

@Composable
private fun RootObsah(vm: MainViewModel) {

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        vm.synchronizujKarty()
        vm.dotahniVysledkyAsistenta()
    }
    val tab by vm.tab.collectAsStateWithLifecycle()
    val state by GenerationEngine.state.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val historyBytes by vm.historyBytes.collectAsStateWithLifecycle()
    val savingResults by vm.savingResults.collectAsStateWithLifecycle()
    val rucniStahovani by vm.rucniStahovani.collectAsStateWithLifecycle()
    val kontext = androidx.compose.ui.platform.LocalContext.current

    val skryteKarty by vm.skryteKartyUcinne.collectAsStateWithLifecycle()
    val skryteVolby by vm.skryteVolby.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.opravVybraneVolby() }
    val galleryState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val updateState by vm.update.collectAsStateWithLifecycle()
    var opened by remember { mutableStateOf<VideoItem?>(null) }

    var galerieIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val otevritVysledek by vm.otevritVysledek.collectAsStateWithLifecycle()
    LaunchedEffect(otevritVysledek) {
        otevritVysledek?.let { opened = it; vm.vysledekOtevren() }
    }

    val zOznameni by cz.promptlab.h3video.engine.GenerationService.otevritVysledek.collectAsStateWithLifecycle()
    LaunchedEffect(zOznameni, history) {
        val id = zOznameni ?: return@LaunchedEffect
        val polozka = history.firstOrNull { it.id == id }
        if ((state as? GenState.Done)?.item?.id != id && polozka != null) opened = polozka
        if (polozka != null || history.isNotEmpty() || (state as? GenState.Done)?.item?.id == id)
            cz.promptlab.h3video.engine.GenerationService.otevritVysledek.value = null
    }

    val retez by vm.retezUprav.collectAsStateWithLifecycle()
    val mezikrok = retez != null && (state as? GenState.Done)?.let { vm.jeMezikrokRetezu(it.item) } == true
    val bezi = state as? GenState.Running
    var posledniBeh by remember { mutableStateOf<GenState.Running?>(null) }
    LaunchedEffect(bezi) { if (bezi != null) posledniBeh = bezi }
    val running = bezi ?: posledniBeh.takeIf { mezikrok }
    var progressExpanded by remember { mutableStateOf(true) }

    var vysledekOdlozen by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is GenState.Done) {
            vysledekOdlozen = !(progressExpanded && opened == null)
        }
    }

    LaunchedEffect(running?.startedAt) { if (running != null && (retez?.poradi ?: 1) <= 1) progressExpanded = true }

    LaunchedEffect(state) {
        if (state is GenState.Done) vm.refreshHistory()
    }

    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val overlay = running != null || state is GenState.Done ||
        state is GenState.Failed || opened != null
    LaunchedEffect(overlay, tab) {
        if (overlay || tab != Tab.CREATE) {
            focus.clearFocus(force = true)
            keyboard?.hide()
        }
    }

    val modelyOtevreno by vm.modelyOtevreno.collectAsStateWithLifecycle()

    val asistentVm: cz.promptlab.h3video.asistent.AsistentViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val asistentPrefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("h3video", 0)
    var asistentOtevren by rememberSaveable { mutableStateOf(asistentPrefs.getBoolean("asistent_otevren", false)) }
    fun nastavAsistenta(otevren: Boolean) {
        asistentOtevren = otevren
        asistentPrefs.edit().putBoolean("asistent_otevren", otevren).apply()
    }
    val asistentZakazka by asistentVm.zakazka.collectAsStateWithLifecycle()

    val asistentZOznameni by cz.promptlab.h3video.engine.GenerationService.otevritAsistenta.collectAsStateWithLifecycle()
    LaunchedEffect(asistentZOznameni) {
        val id = asistentZOznameni ?: return@LaunchedEffect
        cz.promptlab.h3video.engine.GenerationService.otevritAsistenta.value = null
        nastavAsistenta(true)
        asistentVm.otevri(id)
    }
    val vrstvaNahore = modelyOtevreno != null || opened != null || state is GenState.Done || state is GenState.Failed ||
        (running != null && progressExpanded) || asistentOtevren
    val backUsable = vrstvaNahore || tab != Tab.CREATE
    BackHandler(enabled = backUsable) {
        when {
            modelyOtevreno != null -> vm.zavriModely()
            opened != null -> opened = null

            asistentOtevren -> if (asistentZakazka != null) asistentVm.zpetNaZadani() else nastavAsistenta(false)
            (state is GenState.Done && !mezikrok) || state is GenState.Failed -> GenerationEngine.dismissResult()
            running != null && progressExpanded -> progressExpanded = false
            else -> vm.selectTab(Tab.CREATE)
        }
    }

    val aktivita = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    BackHandler(enabled = !backUsable) { aktivita?.moveTaskToBack(true) }

    var updateDialogClosedFor by rememberSaveable { mutableStateOf("") }
    val updateOffer = updateState.takeIf {
        it is UpdateState.Available || (it is UpdateState.Downloading && !it.tiche) ||
            it is UpdateState.Ready
    }
    val offerVersion = (updateOffer as? UpdateState.Available)?.info?.versionName
        ?: (updateOffer as? UpdateState.Ready)?.takeIf { it.tiche }?.info?.versionName?.let { "ready $it" } ?: "~"
    if (updateOffer != null && updateDialogClosedFor != offerVersion && running == null) {
        UpdateDialog(
            state = updateOffer,
            onDownload = { (updateOffer as? UpdateState.Available)?.let { vm.downloadUpdate(it.info) } },
            onLater = { updateDialogClosedFor = offerVersion },
        )
    }

    val licenceModelu by GenerationEngine.licenceModelu.collectAsStateWithLifecycle()
    licenceModelu?.let { licence ->
        cz.promptlab.h3video.ui.LicenceModeluDialog(
            licence = licence,
            onSouhlas = { GenerationEngine.odpovezLicence(true) },
            onZrusit = { GenerationEngine.odpovezLicence(false) },
        )
    }

    var korenoveSouradnice by remember {
        mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null)
    }
    Box(
        Modifier
            .fillMaxSize()
            .then(Modifier.pozadiAplikace())
            .onGloballyPositioned { korenoveSouradnice = it }
            .pointerInput(Unit) {

                awaitPointerEventScope {
                    var stisk: androidx.compose.ui.geometry.Offset? = null
                    while (true) {
                        val udalost = awaitPointerEvent(PointerEventPass.Initial)
                        val mistni = udalost.changes.firstOrNull()?.position
                        when (udalost.type) {
                            PointerEventType.Press -> stisk = mistni
                            PointerEventType.Move -> {
                                val od = stisk
                                if (od != null && mistni != null &&
                                    (mistni - od).getDistance() > viewConfiguration.touchSlop
                                ) stisk = null
                            }
                            PointerEventType.Release -> {
                                val od = stisk
                                stisk = null
                                if (od != null) {
                                    val vOkne = korenoveSouradnice?.localToWindow(od)
                                    val pole = cz.promptlab.h3video.ui.ZaostrenePole.bounds
                                    if (vOkne == null || pole == null || !pole.contains(vOkne)) {
                                        focus.clearFocus(force = true)
                                        keyboard?.hide()
                                    }
                                }
                            }
                        }
                    }
                }
            }
    ) {

        Column(
            Modifier.fillMaxSize().then(
                if (asistentOtevren) Modifier.clearAndSetSemantics { } else Modifier
            )
        ) {
            Header(tab, vm.versionName, vm.serverStatus.collectAsStateWithLifecycle().value.state,
                asistentBezi = asistentZakazka?.bezi == true, onAsistent = { nastavAsistenta(true) })

            (updateState as? UpdateState.Available)?.let { av ->
                if (tab != Tab.SETTINGS) {
                    UpdateBanner(av.info.versionName) { vm.otevriNastaveni(cz.promptlab.h3video.ui.OblastNastaveni.AKTUALIZACE.name) }
                }
            }
            Box(Modifier.weight(1f)) {
                when (tab) {

                    Tab.CREATE -> Column(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { focus.clearFocus(force = true) })
                            }
                    ) { GenerateScreen(vm, busy = running != null) }

                    Tab.GALLERY -> galleryState.SaveableStateProvider("gallery") {
                        val smazane by vm.smazane.collectAsStateWithLifecycle()

                        var naPocitaci by rememberSaveable { mutableStateOf(false) }
                        val zivotGalerie = androidx.lifecycle.compose.LocalLifecycleOwner.current
                        val stavPocitace by vm.serverStatus.collectAsStateWithLifecycle()

                        LaunchedEffect(zivotGalerie, stavPocitace.state) {
                            zivotGalerie.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                                vm.dotahniVysledkyAsistenta()
                                vm.srovnejGalerii()
                            }
                        }
                        Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !naPocitaci, onClick = { naPocitaci = false },
                                label = { Text(t("V telefonu")) })
                            FilterChip(selected = naPocitaci, onClick = { naPocitaci = true },
                                label = { Text(t("Na počítači")) })
                        }
                        if (naPocitaci) cz.promptlab.h3video.ui.NaPocitaciScreen(vm, Modifier.weight(1f))
                        else HistoryScreen(
                            modifier = Modifier.weight(1f),
                            serverPocket = vm.jeServerPocket,
                            items = history,
                            totalBytes = historyBytes,
                            onOpen = { opened = it },
                            onVisibleChange = { galerieIds = it },
                            onDelete = { vm.delete(it) },
                            onDeleteMany = { vm.deleteMany(it) },
                            onFavorite = { vm.toggleFavorite(it) },
                            onRename = { item, title -> vm.renameResult(item, title) },
                            onCreate = { vm.selectTab(Tab.CREATE) },
                            smazane = smazane,
                            onUndo = { vm.undoDelete() },
                        )
                        }
                    }

                    Tab.SETTINGS -> SettingsScreen(vm, zpetNaMrizku = !vrstvaNahore)
                }
            }

            val imeOtevrena = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            if (running != null && !progressExpanded && !imeOtevrena) {
                MiniProgress(running) { progressExpanded = true }
            }

            (state as? GenState.Done)?.takeIf { vysledekOdlozen && !imeOtevrena && !mezikrok }?.let { s ->
                HotovoPruh(
                    item = s.item,
                    onOpen = { vysledekOdlozen = false },
                    onDismiss = { GenerationEngine.dismissResult() },
                )
            }
            if (!imeOtevrena) BottomBar(
                tab = tab,
                updateWaiting = updateState is UpdateState.Available,
                onSelect = { vm.selectTab(it) }
            )
        }

        AnimatedVisibility(
            visible = running != null && progressExpanded,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 },
        ) {
            running?.let { s ->

                val fokus = LocalFocusManager.current
                androidx.compose.runtime.LaunchedEffect(Unit) { fokus.clearFocus(force = true) }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Ink)
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    val fronta by vm.queue.collectAsStateWithLifecycle()
                    cz.promptlab.h3video.ui.SledovatUlohyPocitace(vm, sHistorii = false)
                    val cizi by vm.ciziFronta.collectAsStateWithLifecycle()
                    ProgressScreen(
                        cizi = cizi,
                        state = s,
                        onMinimize = { progressExpanded = false },
                        onCancel = { vm.zastavBeh() },
                        nadpis = retez?.let { vm.popisRetezu(it) },
                        queueCount = fronta.size,
                        fronta = fronta,
                        onRemoveFromQueue = { vm.removeFromQueue(it) },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state is GenState.Done && !vysledekOdlozen && !mezikrok,
            enter = fadeIn(), exit = fadeOut()
        ) {
            (state as? GenState.Done)?.let { s ->
                val fokus = LocalFocusManager.current
                androidx.compose.runtime.LaunchedEffect(Unit) { fokus.clearFocus(force = true) }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Ink)
                        .clickable(
                            interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                        ) {}
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    val hotovy = history.firstOrNull { it.id == s.item.id } ?: s.item
                    val hudbaUmi by vm.sbHudbaDostupna.collectAsStateWithLifecycle()
                    val ostreniUmi by vm.sbOstreniDostupne.collectAsStateWithLifecycle()
                    val regenUmi by vm.sbRegenDostupne.collectAsStateWithLifecycle()
                    val ruchyUmi by vm.sbRuchyDostupne.collectAsStateWithLifecycle()

                    val verzeFilmu = androidx.compose.runtime.remember(hotovy.id, history) {
                        cz.promptlab.h3video.data.FilmVerze.verze(hotovy, history)
                    }
                    var vybranaId by androidx.compose.runtime.saveable.rememberSaveable(hotovy.id) {
                        mutableStateOf(cz.promptlab.h3video.data.FilmVerze.nejnovejsi(hotovy, history).id)
                    }
                    val vysledek = verzeFilmu.firstOrNull { it.id == vybranaId } ?: hotovy
                    androidx.compose.runtime.LaunchedEffect(vysledek.id) {
                        if (vysledek.filmNaServeru.isNotBlank()) { vm.overSbHudbu(); vm.overSbOstreni(); vm.overSbPostprodukci() }
                    }
                    val hudbaFronta by vm.hudbaVeFronte.collectAsStateWithLifecycle()
                    val ostreniFronta by vm.ostreniVeFronte.collectAsStateWithLifecycle()
                    val postFronta by vm.postVeFronte.collectAsStateWithLifecycle()
                    val akceUmi by vm.sbAkceDostupna.collectAsStateWithLifecycle()
                    val titulkyUmi by vm.sbTitulkyDostupne.collectAsStateWithLifecycle()
                    val rozdelano = vysledek.id in hudbaFronta || vysledek.id in ostreniFronta || vysledek.id in postFronta
                    ResultScreen(
                        item = vysledek,

                        onActionCut = if (akceUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeAkcniStrih(vysledek, history)) {
                            { vm.postprodukce(vysledek, cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_AKCE); GenerationEngine.dismissResult() }
                        } else null,
                        onSubtitles = if (titulkyUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeTitulky(vysledek, history)) {
                            { styl -> vm.postprodukce(vysledek, cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY, styl); GenerationEngine.dismissResult() }
                        } else null,
                        titulkyCasy = cz.promptlab.h3video.ui.titulkyCasyUi(vm, vysledek, history),

                        onVse = if (!rozdelano) { { kroky, hudba, db, styl, akce -> vm.dokoncitVse(vysledek, kroky, hudba, db, styl, akce); GenerationEngine.dismissResult() } } else null,
                        verze = verzeFilmu,
                        onVyberVerze = { vybranaId = it.id },
                        hudbaStyl = cz.promptlab.h3video.data.FilmVerze.korenItem(vysledek, history).hudbaStyl,

                        regenJde = cz.promptlab.h3video.data.jdeRegen(vysledek, regenUmi) && !rozdelano,
                        ruchyJde = ruchyUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeRuchy(vysledek),
                        onSharpen = if (cz.promptlab.h3video.data.jdeDoostrit(vysledek, ostreniUmi) && !rozdelano) {
                            { vm.doostrit(vysledek); GenerationEngine.dismissResult() }
                        } else null,

                        onAddMusic = if (cz.promptlab.h3video.data.jdePridatHudbu(vysledek, hudbaUmi, history) && !rozdelano) {
                            { styl, db -> vm.pridatHudbu(vysledek, styl, db); GenerationEngine.dismissResult() }
                        } else null,
                        hudbaPodReci = vm.hudbaPodReci(),
                        warnings = s.warnings,
                        pouziteZadani = s.pouziteZadani?.takeIf { vysledek.id == s.item.id },
                        naServeru = vysledek.naServeru(kontext),
                        stahovani = rucniStahovani[vysledek.id],
                        onStahnout = { vm.stahnoutVysledek(vysledek) },
                        onClose = { GenerationEngine.dismissResult() },

                        onRedo = cz.promptlab.h3video.data.ZnovuSUpravou.karta(vysledek)?.takeUnless { it in skryteKarty }?.let {
                            { prepsat: Boolean -> vm.znovuSUpravou(vysledek, prepsat).also { ok -> if (ok) GenerationEngine.dismissResult() } }
                        },

                        onSameSeed = cz.promptlab.h3video.data.ZnovuSUpravou.karta(vysledek)?.takeUnless { it in skryteKarty || !vm.znovuStejneJde(vysledek) }?.let {
                            { prepsat: Boolean -> vm.znovuSUpravou(vysledek, prepsat, spustit = true).also { ok -> if (ok) GenerationEngine.dismissResult() } }
                        },
                        nactiPuvod = { vm.puvodVysledku(vysledek, s.pouziteZadani?.takeIf { vysledek.id == s.item.id }) },
                        nactiKontrolu = { znovu -> vm.kontrolaVidea(vysledek, znovu) },
                        zadaniKarty = cz.promptlab.h3video.data.ZnovuSUpravou.karta(vysledek)?.let { vm.zadaniKarty(it) },
                        onAgain = {
                            GenerationEngine.dismissResult()
                            vm.selectTab(Tab.CREATE)
                        },

                        onDiscard = if (s.item.retez.isNotBlank()) {
                            {
                                vm.zahodZaber(s.item)
                                GenerationEngine.dismissResult()
                                vm.selectTab(Tab.CREATE)
                            }
                        } else null,
                        onSave = { vm.saveResult(vysledek) },
                        saving = vysledek.id in savingResults,
                        onFavorite = { vm.toggleFavorite(vysledek) },
                        onRename = { vm.renameResult(vysledek, it) },
                        onUpscale = {
                            GenerationEngine.dismissResult()
                            vm.posliDoZvetseni(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.UPSCALE in skryteKarty },
                        onEdit = {
                            GenerationEngine.dismissResult()
                            vm.posliDoUpravy(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.EDIT in skryteKarty },
                        onExtend = {
                            GenerationEngine.dismissResult()
                            vm.posliDoRozsireni(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.INPAINT in skryteKarty },
                        onInpaint = {
                            GenerationEngine.dismissResult()
                            vm.posliDoDomalovani(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.INPAINT in skryteKarty },
                        onAnimate = {
                            GenerationEngine.dismissResult()
                            vm.posliDoRozhybani(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.ALLINONE in skryteKarty },
                        onStoryboard = {
                            GenerationEngine.dismissResult()
                            vm.posliDoStoryboardu(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.SBFILM in skryteKarty },
                        onUpscaleVideo = {
                            GenerationEngine.dismissResult()
                            vm.posliVideoDoZvetseni(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.VYLEPSENI_VIDEA in skryteKarty || "VYLEPSENI_VIDEA.ZVETSIT" in skryteVolby },
                        onSmoothVideo = {
                            GenerationEngine.dismissResult()
                            vm.posliVideoDoVylepseni(vysledek, cz.promptlab.h3video.data.VylepseniRezim.ZPLYNULIT)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.VYLEPSENI_VIDEA in skryteKarty || "VYLEPSENI_VIDEA.ZPLYNULIT" in skryteVolby },
                        onEditVideo = {
                            GenerationEngine.dismissResult()
                            vm.posliVideoDoUpravy(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.UPRAVA_VIDEA in skryteKarty },
                        onExtendVideo = {
                            GenerationEngine.dismissResult()
                            vm.posliVideoDoProdlouzeni(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.ALLINONE in skryteKarty },
                        onMusicToDance = {
                            GenerationEngine.dismissResult()
                            vm.posliHudbuDoTance(vysledek)
                        }.takeUnless { cz.promptlab.h3video.data.Mode.POHYB in skryteKarty || "POHYB.HUDBA" in skryteVolby },
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state is GenState.Failed,
            enter = fadeIn(), exit = fadeOut()
        ) {
            (state as? GenState.Failed)?.let { s ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Ink)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    FailureScreen(
                        message = s.message,
                        canRetryDownload = s.canRetryDownload,
                        onRetryDownload = { GenerationEngine.retryDownload() },
                        onClose = { GenerationEngine.dismissResult() },
                        onStahnoutModely = { GenerationEngine.dismissResult(); vm.otevriModelyProKartu() },
                    )
                }
            }
        }

        if (asistentOtevren) {
            val fokus = LocalFocusManager.current
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ink)

                    .then(if (modelyOtevreno != null) Modifier.clearAndSetSemantics { } else Modifier)
                    .pointerInput(Unit) { detectTapGestures(onTap = { fokus.clearFocus(force = true) }) }
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) { cz.promptlab.h3video.asistent.AsistentScreen(vm, asistentVm, onClose = { nastavAsistenta(false) }) }
        }

        if (modelyOtevreno != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ink)
                    .clickable(
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) { cz.promptlab.h3video.ui.ModelyScreen(vm, onClose = { vm.zavriModely() }) }
        }

        val otevreny = opened?.let { selected -> history.firstOrNull { it.id == selected.id } ?: selected }
        if (otevreny != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Ink)
                    .statusBarsPadding()
                    .navigationBarsPadding()

                    .pointerInput(otevreny.id, galerieIds) {
                        var dx = 0f
                        val prah = 80.dp.toPx()
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = {
                                val i = galerieIds.indexOf(otevreny.id)
                                val j = when {
                                    i < 0 -> i
                                    dx < -prah -> i + 1
                                    dx > prah -> i - 1
                                    else -> i
                                }
                                if (j != i && j in galerieIds.indices) {
                                    history.firstOrNull { it.id == galerieIds[j] }?.let { opened = it }
                                }
                            },
                        ) { _, d -> dx += d }
                    }
            ) {
                val hudbaUmi by vm.sbHudbaDostupna.collectAsStateWithLifecycle()
                val ostreniUmi by vm.sbOstreniDostupne.collectAsStateWithLifecycle()
                val regenUmi by vm.sbRegenDostupne.collectAsStateWithLifecycle()
                val ruchyUmi by vm.sbRuchyDostupne.collectAsStateWithLifecycle()

                val verzeFilmu = androidx.compose.runtime.remember(otevreny.id, history) {
                    cz.promptlab.h3video.data.FilmVerze.verze(otevreny, history)
                }

                var vybranaId by androidx.compose.runtime.saveable.rememberSaveable(otevreny.id) {
                    mutableStateOf(otevreny.id)
                }
                val open = verzeFilmu.firstOrNull { it.id == vybranaId } ?: otevreny
                androidx.compose.runtime.LaunchedEffect(open.id) {
                    if (open.filmNaServeru.isNotBlank()) { vm.overSbHudbu(); vm.overSbOstreni(); vm.overSbPostprodukci() }
                }
                val hudbaFronta by vm.hudbaVeFronte.collectAsStateWithLifecycle()
                val ostreniFronta by vm.ostreniVeFronte.collectAsStateWithLifecycle()
                val postFronta by vm.postVeFronte.collectAsStateWithLifecycle()
                val akceUmi by vm.sbAkceDostupna.collectAsStateWithLifecycle()
                val titulkyUmi by vm.sbTitulkyDostupne.collectAsStateWithLifecycle()
                val rozdelano = open.id in hudbaFronta || open.id in ostreniFronta || open.id in postFronta
                ResultScreen(
                    item = open,
                    onActionCut = if (akceUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeAkcniStrih(open, history)) {
                        { vm.postprodukce(open, cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_AKCE); opened = null }
                    } else null,
                    onSubtitles = if (titulkyUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeTitulky(open, history)) {
                        { styl -> vm.postprodukce(open, cz.promptlab.h3video.comfy.SbPostprodukceBuilder.DRUH_TITULKY, styl); opened = null }
                    } else null,
                    titulkyCasy = cz.promptlab.h3video.ui.titulkyCasyUi(vm, open, history),

                    onVse = if (!rozdelano) { { kroky, hudba, db, styl, akce -> vm.dokoncitVse(open, kroky, hudba, db, styl, akce); opened = null } } else null,
                    verze = verzeFilmu,
                    onVyberVerze = { vybranaId = it.id },
                    hudbaStyl = cz.promptlab.h3video.data.FilmVerze.korenItem(open, history).hudbaStyl,
                    regenJde = cz.promptlab.h3video.data.jdeRegen(open, regenUmi) && !rozdelano,
                    ruchyJde = ruchyUmi && !rozdelano && cz.promptlab.h3video.data.FilmVerze.jdeRuchy(open),
                    onSharpen = if (cz.promptlab.h3video.data.jdeDoostrit(open, ostreniUmi) && !rozdelano) {
                        { vm.doostrit(open); opened = null }
                    } else null,
                    hudbaPodReci = vm.hudbaPodReci(),
                    onAddMusic = if (cz.promptlab.h3video.data.jdePridatHudbu(open, hudbaUmi, history) && !rozdelano) {
                        { styl, db -> vm.pridatHudbu(open, styl, db); opened = null }
                    } else null,
                    naServeru = open.naServeru(kontext),
                    stahovani = rucniStahovani[open.id],
                    onStahnout = { vm.stahnoutVysledek(open) },
                    onClose = { opened = null },
                    onRedo = cz.promptlab.h3video.data.ZnovuSUpravou.karta(open)?.takeUnless { it in skryteKarty }?.let {
                        { prepsat: Boolean -> vm.znovuSUpravou(open, prepsat).also { ok -> if (ok) opened = null } }
                    },
                    onSameSeed = cz.promptlab.h3video.data.ZnovuSUpravou.karta(open)?.takeUnless { it in skryteKarty || !vm.znovuStejneJde(open) }?.let {
                        { prepsat: Boolean -> vm.znovuSUpravou(open, prepsat, spustit = true).also { ok -> if (ok) opened = null } }
                    },
                    nactiPuvod = { vm.puvodVysledku(open, null) },
                    nactiKontrolu = { znovu -> vm.kontrolaVidea(open, znovu) },
                    zadaniKarty = cz.promptlab.h3video.data.ZnovuSUpravou.karta(open)?.let { vm.zadaniKarty(it) },
                    onAgain = { opened = null; vm.selectTab(Tab.CREATE) },
                    onDiscard = if (open.retez.isNotBlank()) {
                        { vm.zahodZaber(open); opened = null; vm.selectTab(Tab.CREATE) }
                    } else null,
                    onSave = { vm.saveResult(open) },
                    saving = open.id in savingResults,
                    onFavorite = { vm.toggleFavorite(open) },
                    onRename = { vm.renameResult(open, it) },
                    onUpscale = {
                        opened = null
                        vm.posliDoZvetseni(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.UPSCALE in skryteKarty },
                    onEdit = {
                        opened = null
                        vm.posliDoUpravy(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.EDIT in skryteKarty },
                    onExtend = {
                        opened = null
                        vm.posliDoRozsireni(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.INPAINT in skryteKarty },
                    onInpaint = {
                        opened = null
                        vm.posliDoDomalovani(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.INPAINT in skryteKarty },
                    onAnimate = {
                        opened = null
                        vm.posliDoRozhybani(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.ALLINONE in skryteKarty },
                    onStoryboard = {
                        opened = null
                        vm.posliDoStoryboardu(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.SBFILM in skryteKarty },
                    onUpscaleVideo = {
                        opened = null
                        vm.posliVideoDoZvetseni(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.VYLEPSENI_VIDEA in skryteKarty || "VYLEPSENI_VIDEA.ZVETSIT" in skryteVolby },
                    onSmoothVideo = {
                        opened = null
                        vm.posliVideoDoVylepseni(open, cz.promptlab.h3video.data.VylepseniRezim.ZPLYNULIT)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.VYLEPSENI_VIDEA in skryteKarty || "VYLEPSENI_VIDEA.ZPLYNULIT" in skryteVolby },
                    onEditVideo = {
                        opened = null
                        vm.posliVideoDoUpravy(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.UPRAVA_VIDEA in skryteKarty },
                    onExtendVideo = {
                        opened = null
                        vm.posliVideoDoProdlouzeni(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.ALLINONE in skryteKarty },
                    onMusicToDance = {
                        opened = null
                        vm.posliHudbuDoTance(open)
                    }.takeUnless { cz.promptlab.h3video.data.Mode.POHYB in skryteKarty || "POHYB.HUDBA" in skryteVolby },
                )
            }
        }
    }
}

@Composable
private fun Header(tab: Tab, version: String, server: ServerState, asistentBezi: Boolean = false, onAsistent: () -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(50))

                    .background(
                        when (server) {
                            ServerState.ONLINE -> cz.promptlab.h3video.ui.theme.Ok
                            ServerState.OFFLINE -> cz.promptlab.h3video.ui.theme.Amber
                            else -> TextLow
                        }
                    )
            )
            Spacer(Modifier.size(9.dp))

            Column {
                Text(
                    "PocketComfy",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = TextHi,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "by PromptLab",
                    fontFamily = cz.promptlab.h3video.ui.theme.JetBrainsMono,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp,
                    color = cz.promptlab.h3video.ui.theme.Vzhled.motiv.popisekBarva,
                )
            }
            Spacer(Modifier.size(8.dp))
            Spacer(Modifier.weight(1f))

            Text(
                "v$version",
                style = MaterialTheme.typography.bodySmall,
                color = TextLow,
                fontSize = 12.sp
            )
            Spacer(Modifier.size(10.dp))

            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(cz.promptlab.h3video.ui.theme.AccentBrush)
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onAsistent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(androidx.compose.material.icons.Icons.Default.AutoAwesome, null, Modifier.size(16.dp), tint = cz.promptlab.h3video.ui.theme.NaAkcentu)
                Spacer(Modifier.size(6.dp))
                Text(t("Asistent"), style = MaterialTheme.typography.labelLarge, color = cz.promptlab.h3video.ui.theme.NaAkcentu, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (asistentBezi) {
                    Spacer(Modifier.size(6.dp))
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(cz.promptlab.h3video.ui.theme.Ok))
                }
            }
        }
    }
}

@Composable
private fun HotovoPruh(item: VideoItem, onOpen: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, Cyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { onOpen() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.CheckCircle, null, Modifier.size(20.dp), Ok)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    item.isModel3d -> t("3D model je hotový")
                    item.isImage -> t("Obrázek je hotový")
                    item.isAudio -> t("Skladba je hotová")
                    else -> t("Video je hotové")
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                t("Klepni pro zobrazení"),
                style = MaterialTheme.typography.bodySmall, color = TextLow,
            )
        }
        Icon(
            Icons.Default.Close, t("Odklidit"),
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(50))
                .clickable { onDismiss() }
                .padding(6.dp),
            TextMid,
        )
    }
}

@Composable
private fun MiniProgress(state: GenState.Running, onExpand: () -> Unit) {
    val progress by animateFloatAsState(state.overall, label = "mini")
    var ted by androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            ted = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    val uplynulo = ((ted - state.startedAt) / 1000).toInt().coerceAtLeast(0)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(
                Brush.linearGradient(listOf(Violet.copy(alpha = .34f), Cyan.copy(alpha = .20f)))
            )
            .clickable(onClick = onExpand)
    ) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = Cyan,
            trackColor = Outline1,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Row(
            Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize(),
                    color = Cyan,
                    trackColor = Outline1,
                    strokeWidth = 3.dp,
                    gapSize = 0.dp,
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    "${(progress * 100).toInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextHi,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stageText(state.stage, state.kind, state.model),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextHi,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    buildString {
                        if (state.stage == Stage.SAMPLING && state.useku > 1)
                            append(t("úsek %d/%d").format(state.usek.coerceAtLeast(1), state.useku))
                        if (state.stage == Stage.SAMPLING && state.totalSteps > 0) {
                            if (isNotEmpty()) append(" · ")
                            append(t("krok %d/%d").format(state.step, state.totalSteps))
                        }

                        if (isNotEmpty()) append(" · ")
                        append(t("uběhlo %s").format(cz.promptlab.h3video.ui.formatClock(uplynulo)))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMid,
                    maxLines = 1
                )
            }
            Spacer(Modifier.size(8.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Cyan.copy(alpha = .16f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    t("Zobrazit"),
                    style = MaterialTheme.typography.labelMedium,
                    color = Cyan
                )
                Icon(Icons.Default.KeyboardArrowUp, null, Modifier.size(17.dp), Cyan)
            }
        }
    }
}

@Composable
private fun UpdateBanner(versionName: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Violet.copy(alpha = .30f), Cyan.copy(alpha = .18f))))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.NewReleases, null, Modifier.size(19.dp), Cyan)
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t("Je k dispozici %s").format(versionName),
                style = MaterialTheme.typography.bodyMedium,
                color = TextHi,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                t("Klepni pro stažení a instalaci"),
                style = MaterialTheme.typography.bodySmall,
                color = TextLow
            )
        }
        Icon(Icons.Default.ChevronRight, null, Modifier.size(20.dp), Cyan)
    }
}

@Composable
private fun BottomBar(tab: Tab, updateWaiting: Boolean, onSelect: (Tab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface1)
            .navigationBarsPadding()

            .padding(top = 6.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        BarItem(t("Tvořit"), Icons.Default.AutoAwesome, tab == Tab.CREATE) { onSelect(Tab.CREATE) }
        BarItem(t("Galerie"), Icons.Default.VideoLibrary, tab == Tab.GALLERY) { onSelect(Tab.GALLERY) }
        BarItem(t("Nastavení"), Icons.Default.Settings, tab == Tab.SETTINGS, updateWaiting) {
            onSelect(Tab.SETTINGS)
        }
    }
}

@Composable
private fun BarItem(
    label: String,
    icon: ImageVector,
    active: Boolean,
    badge: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            Icon(icon, null, Modifier.size(22.dp), if (active) Cyan else TextLow)
            if (badge) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Cyan)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        cz.promptlab.h3video.ui.TextVesel(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = if (active) TextHi else TextLow,
        )
    }
}
