package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.data.obrazovyBeh

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import kotlin.math.roundToInt
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.ServerState
import cz.promptlab.h3video.ServerStatus
import cz.promptlab.h3video.data.AioMode
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.MAX_SECONDS
import cz.promptlab.h3video.data.sizeStepsFor
import cz.promptlab.h3video.data.MIN_SECONDS
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.viditelne
import cz.promptlab.h3video.data.Profile
import cz.promptlab.h3video.data.Resolution
import cz.promptlab.h3video.data.SAMPLERS
import cz.promptlab.h3video.data.SCHEDULERS
import cz.promptlab.h3video.data.TURBO
import cz.promptlab.h3video.util.CameraCapture
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import cz.promptlab.h3video.util.jakoBitmap

@Composable
private fun ServerBanner(status: ServerStatus, onRetry: () -> Unit) {
    if (status.state != ServerState.OFFLINE) return
    val offline = status.state == ServerState.OFFLINE
    val color = when (status.state) {
        ServerState.ONLINE -> Ok
        ServerState.OFFLINE -> Amber
        ServerState.UNKNOWN -> TextLow
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (offline) Amber.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(enabled = offline) { onRetry() }
            .padding(horizontal = if (offline) 12.dp else 2.dp, vertical = if (offline) 10.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    status.state == ServerState.ONLINE -> t("Počítač je připravený")
                    status.state == ServerState.OFFLINE && status.duringRun ->
                        t("Telefon je bez spojení s počítačem")

                    status.state == ServerState.OFFLINE -> t("ComfyUI je vypnuté")
                    else -> t("Zjišťuji stav počítače…")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (offline) TextHi else TextLow,
                fontWeight = if (offline) FontWeight.SemiBold else FontWeight.Normal
            )
            if (offline) {
                Text(
                    if (status.duringRun)
                        t("Generování na počítači běží dál – appka se připojí sama, ") +
                            t("jakmile bude spojení zpátky.")
                    else
                        t("Grafika je volná. Až dáš Generovat, appka ho zapne sama – ") +
                            t("náběh trvá asi tři minuty."),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMid
                )
            }
        }
    }
}

@Composable
private fun ProfilePicker(
    selected: Profile,
    referencniCesta: Boolean,
    singularityJde: Boolean = false,
    onSelect: (Profile) -> Unit,
) {

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Profile.entries.chunked(2).forEach { dvojice ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                dvojice.forEach { p ->
                    val active = p == selected

                    val nejde = (referencniCesta && p.bezReferenci) || (p.jenReference && !singularityJde)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (active) Violet.copy(alpha = .22f) else Color.Transparent)
                            .clickable(enabled = !nejde) { onSelect(p) }
                            .alpha(if (nejde) 0.4f else 1f)
                            .padding(vertical = 9.dp, horizontal = 10.dp)
                    ) {
                        Text(
                            p.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (active) TextHi else TextMid,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            if (nejde && p.jenReference) t("Jen v Referenci a Dialozích")
                            else if (nejde) t("Nejde s referencemi") else p.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (active) TextMid else TextLow
                        )
                    }
                }

                if (dvojice.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun GenerateScreen(vm: MainViewModel, busy: Boolean = false, modifier: Modifier = Modifier) {
    val params by vm.params.collectAsStateWithLifecycle()
    val advanced by vm.advancedOpen.collectAsStateWithLifecycle()

    val talkScene by vm.scene.collectAsStateWithLifecycle()
    val aioScene by vm.aio.collectAsStateWithLifecycle()

    val editScene by vm.edit.collectAsStateWithLifecycle()
    val upscaleScene by vm.upscale.collectAsStateWithLifecycle()
    val musicScene by vm.music.collectAsStateWithLifecycle()
    val restoreScene by vm.restore.collectAsStateWithLifecycle()
    val swapScene by vm.swap.collectAsStateWithLifecycle()
    val inpaintScene by vm.inpaint.collectAsStateWithLifecycle()
    val inpaintLory by vm.inpaintLoras.collectAsStateWithLifecycle()
    val longScene by vm.long.collectAsStateWithLifecycle()
    val model3dScene by vm.model3d.collectAsStateWithLifecycle()
    val longMmScene by vm.longMm.collectAsStateWithLifecycle()

    val aioAvailable by vm.aioAvailable.collectAsStateWithLifecycle()

    val problem by vm.problem.collectAsStateWithLifecycle()

    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val hints by vm.hints.collectAsStateWithLifecycle()
    val mode = params.mode

    if (mode == Mode.CHAT) {
        Column(modifier.fillMaxSize().imePadding()) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                val skryteKarty by vm.skryteKartyUcinne.collectAsStateWithLifecycle()
                ModeTabs(mode, skryteKarty) { vm.setMode(it) }
            }
            cz.promptlab.h3video.chat.ChatScreen(Modifier.weight(1f))
        }
        return
    }

    Column(modifier.fillMaxSize().imePadding()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        ServerBanner(
            status = vm.serverStatus.collectAsStateWithLifecycle().value,
            onRetry = { vm.refreshServerStatus() }
        )

        val frontaNahore by vm.queue.collectAsStateWithLifecycle()
        if (frontaNahore.isNotEmpty()) {
            FrontaPruh(frontaNahore, onRemove = { vm.removeFromQueue(it) })
            Spacer(Modifier.height(12.dp))
        }

        val skryteKarty by vm.skryteKartyUcinne.collectAsStateWithLifecycle()
        ModeTabs(mode, skryteKarty) { vm.setMode(it) }

        val ovlada = cz.promptlab.h3video.data.ovladaProKartu(
            mode, aioScene.mode,
            dlouheNavazuje = longScene.zacatek ==
                cz.promptlab.h3video.data.LongStart.EXISTING_VIDEO,
            upravaRezim = vm.uprava.collectAsStateWithLifecycle().value.rezim,
            postavaMotor = vm.uprava.collectAsStateWithLifecycle().value.motorPostavy,
        )

        val upravaRef = vm.uprava.collectAsStateWithLifecycle().value
        val referencniCesta = cz.promptlab.h3video.data.jeReferencniCesta(
            mode, aioScene.mode.usesRefWeights, upravaRef.rezim, upravaRef.motorPostavy)

        if (mode == Mode.TALK) {
            TalkSceneSection(vm)
        }

        if (mode == Mode.SCENAR) {
            ScenarSection(vm)
        }

        if (mode == Mode.LONG) {
            LongVideoSection(vm)
        }

        if (mode == Mode.EDIT) {
            ImageEditSection(vm)
        }

        if (mode == Mode.MODEL3D) {
            Model3dSection(vm)
        }

        if (mode == Mode.UPSCALE) {
            UpscaleSection(vm)
        }

        if (mode == Mode.THREESTEP) {
            ThreeStepSection(vm, params)
        }

        if (mode == Mode.IMAGE) {

            KnihovnaPostavTlacitko(vm)
            TxtImageSection(vm, params)
        }

        if (mode == Mode.H3IMAGE) {
            H3ImageSection(vm, cz.promptlab.h3video.data.H3ImageRezim.OBRAZEK)
        }

        if (mode == Mode.SBLIST) {
            SbListSection(vm, params)
        }

        if (mode == Mode.PROJEKT) {
            ProjektSection(vm)
        }

        if (mode == Mode.MUSIC) {
            MusicSection(vm)
        }

        if (mode == Mode.LTXAUDIO) {
            LtxSection(vm)
        }

        if (mode == Mode.DANCE) {
            DanceSection(vm)
        }

        if (mode == Mode.ANIMATE) {
            AnimateSection(vm)
        }

        if (mode == Mode.POHYB) {
            PohybSection(vm)
        }
        if (mode == Mode.UPRAVA_VIDEA) {
            UpravaVideaSection(vm)
        }
        if (mode == Mode.VYLEPSENI_VIDEA) {
            VylepseniVideaSection(vm)
        }

        if (mode == Mode.LONGMM) {
            LongMmSection(vm)
        }
        if (mode == Mode.SBFILM) {
            SbFilmSection(vm)
        }
        if (mode == Mode.PREVIS) {
            PrevisSection(vm)
        }

        if (mode == Mode.RESTORE) {
            RestoreSection(vm)
        }

        if (mode == Mode.ANGLE) {
            AngleSection(vm)
        }

        if (mode == Mode.FACESWAP) {
            FaceSwapSection(vm)
        }

        if (mode == Mode.INPAINT) {
            InpaintSection(vm)
        }

        if (mode == Mode.ALLINONE) {
            AllInOneSection(vm)
        }

        val up = vm.uprava.collectAsStateWithLifecycle().value
        val upAio = mode == Mode.UPRAVA_VIDEA && (up.rezim == cz.promptlab.h3video.data.UpravaRezim.PREMALOVAT ||
            (up.rezim == cz.promptlab.h3video.data.UpravaRezim.POSTAVA && up.motorPostavy == cz.promptlab.h3video.data.PostavaMotor.H3))
        val upPredloha = mode == Mode.UPRAVA_VIDEA && up.rezim == cz.promptlab.h3video.data.UpravaRezim.PREDLOHA
        if (mode in setOf(Mode.ALLINONE, Mode.TALK, Mode.SCENAR, Mode.LONG, Mode.THREESTEP, Mode.LONGMM, Mode.SBFILM) ||
            upAio || upPredloha || mode == Mode.PREVIS
        ) {
            val lm by vm.longMm.collectAsStateWithLifecycle()
            KvalitaVideaRadek(
                vm, params,

                sTeaCache = mode == Mode.ALLINONE || upAio,

                sShiftem = when (mode) {
                    Mode.LONGMM -> lm.dvaPruchody
                    Mode.UPRAVA_VIDEA -> upAio
                    Mode.PREVIS -> false
                    else -> true
                },
            )
        }
        if (mode.isVideo && ovlada.neco) SkladaciSekce(
            title = t("Nastavení"),
            souhrn = if (mode == Mode.THREESTEP) params.tkSouhrn()
            else if (params.profile == Profile.SINGULARITY)
                params.profile.title + " · " + cz.promptlab.h3video.comfy.AioBuilder.rozliseniPrvni(params).label + " → ×1,5"
            else params.profile.title + " · " + params.resolution.label,
            klic = "nastaveni-" + mode.name,
        ) {

            if (mode == Mode.THREESTEP) {
                val refy by vm.threeStepRefs.collectAsStateWithLifecycle()
                TriKrokyNastaveni(vm, params, sReferencemi = refy.isNotEmpty())
            }

            if (ovlada.profil) ProfilePicker(params.profile, referencniCesta,
                cz.promptlab.h3video.data.singularityJde(mode, aioScene.mode)) { vm.setProfile(it) }

            val upravaStav = vm.uprava.collectAsStateWithLifecycle().value
            val pomerPlatna = if (!ovlada.pomer && upravaStav.videoSirka > 0 && upravaStav.videoVyska > 0)
                Aspect.nejblizsi(upravaStav.videoSirka, upravaStav.videoVyska) ?: params.aspect
            else params.aspect
            if (ovlada.rozliseni) SectionCard(
                title = t("Rozlišení"),
                subtitle = t("Megapixely × poměr stran, zaokrouhleno na násobek 32"),
                trailing = {
                    Text(

                        if (params.profile == Profile.SINGULARITY)
                            cz.promptlab.h3video.comfy.AioBuilder.rozliseniPrvni(params).label + " → ×1,5"
                        else Resolution.of(pomerPlatna, params.megapixels).label,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (params.aboveNative) Amber else Cyan
                    )
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (ovlada.pomer) Column {
                        Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                        Spacer(Modifier.height(8.dp))
                        PillRow(
                            items = Aspect.entries.toList(),
                            selected = params.aspect,
                            label = { it.label },
                            onSelect = { v -> vm.update { it.copy(aspect = v) } }
                        )

                        val vstupniFotka = if (mode == Mode.ALLINONE) {
                            when (aioScene.mode) {
                                AioMode.IMAGE -> aioScene.first.thumb.jakoBitmap()
                                AioMode.KEYFRAMES -> aioScene.keys.firstOrNull { it.thumb != null }?.thumb.jakoBitmap()
                                AioMode.REFERENCE -> aioScene.refs.singleOrNull { it.thumb != null }?.thumb.jakoBitmap()
                                    ?.takeIf { aioScene.refVideo == null }
                                else -> null
                            }
                        } else null
                        vstupniFotka?.let { fotka ->
                            val sedici = Aspect.nejblizsi(fotka.width, fotka.height)
                            if (sedici != null && sedici != params.aspect) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    t("Fotka má poměr %s. Ve vybraném ji model roztáhne — klepni sem a srovnej to.")
                                        .format(sedici.label),
                                    style = MaterialTheme.typography.bodySmall, color = Amber,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { vm.update { it.copy(aspect = sedici) } }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Column {
                        Text(t("Velikost"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                        Spacer(Modifier.height(8.dp))

                        val nativni = if (pomerPlatna == params.aspect) params.nativeResolution
                        else params.copy(aspect = pomerPlatna).nativeResolution
                        PillRow(
                            items = sizeStepsFor(pomerPlatna),
                            selected = params.megapixels,
                            label = { mp ->
                                val r = Resolution.of(pomerPlatna, mp)
                                if (r == nativni) t("%s • nativní").format(r.label) else r.label
                            },
                            onSelect = { v -> vm.update { it.copy(megapixels = v) } }
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(

                            t("Plátno modelu %s").format(nativni.label),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (params.aboveNative) Amber else TextLow
                        )
                    }
                }
            }

            if (ovlada.model && mode == Mode.ALLINONE && !cz.promptlab.h3video.comfy.AioBuilder.vlastniModelPlati(aioScene.mode)) {
                SectionCard(title = t("Model"), stav = t("MiniMax H3 fl2va — pro video z obrázku vždy")) {}
            } else if (ovlada.model) ModelCard(vm, params, referencniCesta)

            val qwen21 = params.mode == Mode.IMAGE &&
                T2iModel.zId(params.zimageModel).jeQwen21
            if (ovlada.lora && !qwen21) LoraCard(vm, params)

            val onWorkflowDefaults = remember(params) {
                if (mode == Mode.THREESTEP) true
                else vm.matchesWorkflow(params)
            }
            SectionCard(
                title = t("Pokročilé"),
                stav = if (advanced) null else
                    if (onWorkflowDefaults) t("Nastaveno podle workflow")
                    else t("Změněno oproti workflow"),
                trailing = {
                    Icon(
                        Icons.Default.Tune, null,
                        Modifier
                            .size(22.dp)
                            .clickable { vm.toggleAdvanced() },
                        tint = if (advanced) Violet else TextMid
                    )
                }
            ) {
                Column {
                    if (!advanced) OutlineButton(t("Zobrazit pokročilé volby")) { vm.toggleAdvanced() }
                    AnimatedVisibility(
                        visible = advanced,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (!onWorkflowDefaults) {
                                OutlineButton(
                                    t("Vrátit hodnoty z workflow"),
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Amber,
                                    onClick = { vm.resetToWorkflowDefaults() }
                                )
                            }

                            if (mode == Mode.TALK || mode == Mode.SCENAR ||
                                (mode == Mode.ALLINONE && aioScene.mode == AioMode.REFERENCE)
                            ) {
                                Column {
                                    Text(
                                        t("Věrnost referencí"),
                                        style = MaterialTheme.typography.labelMedium, color = TextLow
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    PillRow(
                                        items = listOf("match", "max"),
                                        selected = params.refImageSize,
                                        label = { if (it == "match") t("Vyvážené") else t("Maximální detail") },
                                        onSelect = { v -> vm.update { it.copy(refImageSize = v) } }
                                    )
                                }
                            }

                            if (ovlada.kroky && params.profile == Profile.SINGULARITY) {
                                Text(
                                    t("Kroky: 8 + 4 ve dvou průchodech (beta), mezi nimi zvětšení ×1,5"),
                                    style = MaterialTheme.typography.bodyMedium, color = TextMid
                                )
                                Dropdown("Sampler", SAMPLERS, params.sampler, { it }) { v ->
                                    vm.update { it.copy(sampler = v) }
                                }
                            } else if (ovlada.kroky) {
                                LabeledSlider(
                                    label = t("Počet kroků"), value = "${params.steps}",
                                    position = params.steps.toFloat(), range = 4f..40f,
                                    onChange = { v -> vm.update { it.copy(steps = v.toInt()) } },
                                    note = t("Workflow používá 8 s Turbo LoRA.")
                                )

                                Dropdown("Sampler", SAMPLERS, params.sampler, { it }) { v ->
                                    vm.update { it.copy(sampler = v) }
                                }
                                Dropdown(t("Plánovač (scheduler)"), SCHEDULERS, params.scheduler, { it }) { v ->
                                    vm.update { it.copy(scheduler = v) }
                                }
                            }

                            if (ovlada.shift) {
                                LabeledSlider(
                                    label = t("Sigma shift – obraz"),
                                    value = "%.2f".format(params.shiftVideo),
                                    position = params.shiftVideo, range = 1f..20f,
                                    onChange = { v -> vm.update { it.copy(shiftVideo = v) } },
                                    note = t("Hodnota z workflow je 12,19.")
                                )
                            }

                            ToggleRow(
                                t("Živý náhled"),
                                t("Rozpracované snímky během generování; vypnutí šetří grafiku"),
                                params.livePreview
                            ) { v -> vm.update { it.copy(livePreview = v) } }

                            Column {
                                ToggleRow(
                                    t("Náhodný seed"),
                                    t("Vypni, když chceš stejné zadání zopakovat beze změny"),
                                    params.randomSeed
                                ) { v -> vm.update { it.copy(randomSeed = v) } }
                                AnimatedVisibility(!params.randomSeed) {
                                    Column(Modifier.padding(top = 10.dp)) {
                                        DarkTextField(
                                            value = params.seed.toString(),
                                            onValueChange = { v ->
                                                val n = v.filter { c -> c.isDigit() }.take(18)
                                                vm.update { it.copy(seed = n.toLongOrNull() ?: 0L) }
                                            },
                                            placeholder = "seed",
                                            minHeight = 56.dp,
                                            singleLine = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (hints.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Amber.copy(alpha = .08f))
                    .border(1.dp, Amber.copy(alpha = .25f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hints.forEach { h ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Info, null, Modifier.size(18.dp), Amber)
                        Text(h, style = MaterialTheme.typography.bodySmall, color = TextMid)
                    }
                }
            }
        }

            Spacer(Modifier.height(6.dp))
        }

        if (mode != Mode.PROJEKT) Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {

        val fronta by vm.queue.collectAsStateWithLifecycle()

        val sbScena by vm.sbFilm.collectAsStateWithLifecycle()
        val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()
        val sbAkce by vm.sbAkce.collectAsStateWithLifecycle()
        val natocitPo by vm.natocitPoPromptech.collectAsStateWithLifecycle()
        val sbPripravuje = stavPrepisu is MainViewModel.RewriteState.Busy && mode == Mode.SBFILM
        val sbKrok = cz.promptlab.h3video.data.sbHlavniKrok(sbScena)
        val sbPripravit = mode == Mode.SBFILM && !busy && (sbPripravuje || sbKrok != null)

        val prekladaKarta = mode == Mode.TALK || mode == Mode.SCENAR
        val talkPreklada = prekladaKarta && (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh == MainViewModel.PraceNaPromptu.PREKLAD
        val talkChyba = (stavPrepisu as? MainViewModel.RewriteState.Fail)
            ?.takeIf { prekladaKarta && it.druh == MainViewModel.PraceNaPromptu.PREKLAD }?.message
        val chybi = if (sbPripravit) null else problem ?: talkChyba?.let { t("Překlad popisů se nepovedl: %s").format(it) }

        val sbNamlouva by vm.sbNamlouva.collectAsStateWithLifecycle()
        val namlouva = sbKrok == cz.promptlab.h3video.data.SbKrok.NAMLUVIT && sbNamlouva > 0
        val sbNamlouvaniPrubeh by vm.sbNamlouvaniPrubeh.collectAsStateWithLifecycle()
        val blocked = if (sbPripravit) sbPripravuje || namlouva || stavPrepisu is MainViewModel.RewriteState.Busy
            else problem != null || talkPreklada

        val sbBeh = if (mode == Mode.SBFILM) sbBehKarty(vm) else null
        val klavesnice = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
        if (sbBeh != null) {
            SbPrubehPanel(vm, sbBeh, kompaktni = klavesnice)
        } else {
        if (mode == Mode.SBFILM && !klavesnice) SbVysledekRadek(vm)

        if (chybi != null) {
            Text(
                chybi,
                style = MaterialTheme.typography.bodySmall,
                color = TextMid,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            )
        }

        val dveAkce = sbPripravit && !blocked && (sbKrok == cz.promptlab.h3video.data.SbKrok.NAPSAT ||
            sbKrok == cz.promptlab.h3video.data.SbKrok.POKRACOVAT)
        val pisatelClaude by vm.claudePise.collectAsStateWithLifecycle()
        if (dveAkce) Text(
            if (pisatelClaude) t("Prompty píše: Claude, nejdřív zkontroluje celý film") else t("Prompty píše: místní model"),
            style = MaterialTheme.typography.labelMedium, color = cz.promptlab.h3video.ui.theme.TextMid,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        if (dveAkce) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GradientButton(
                text = t("Jen napsat"),
                modifier = Modifier.weight(1f),
                barva = cz.promptlab.h3video.ui.theme.Amber,
                icon = { Icon(Icons.Default.Edit, null, Modifier.size(18.dp), androidx.compose.ui.graphics.Color(0xFF1B1308)) },
                onClick = { focus.clearFocus(force = true); keyboard?.hide(); vm.pripravitSbPrompty() },
            )
            GradientButton(
                text = t("Napsat a natočit"),
                modifier = Modifier.weight(1.35f),
                icon = { Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp), cz.promptlab.h3video.ui.theme.NaAkcentu) },
                onClick = { focus.clearFocus(force = true); keyboard?.hide(); vm.napsatANatocit() },
            )
        } else GradientButton(
            text = when {
                sbPripravit -> when {

                    sbPripravuje && sbAkce == MainViewModel.SbAkce.NATOCENI && sbNamlouvaniPrubeh != null -> t("Namlouvám repliky…")
                    sbPripravuje && sbAkce == MainViewModel.SbAkce.NATOCENI && natocitPo -> t("Píšu prompty, pak natočím…")
                    sbPripravuje && sbAkce == MainViewModel.SbAkce.NATOCENI -> t("Píšu prompty…")
                    sbPripravuje && sbAkce == MainViewModel.SbAkce.NAVRH -> t("Připravuji film…")
                    sbPripravuje && sbScena.zdroj == cz.promptlab.h3video.data.SbZdroj.SCENAR -> t("Čtu storyboard a scénář…")
                    sbPripravuje -> t("Čtu storyboard…")
                    namlouva -> t("Namlouvám…")
                    sbKrok == cz.promptlab.h3video.data.SbKrok.NAMLUVIT -> t("Namluvit repliky")
                    sbKrok == cz.promptlab.h3video.data.SbKrok.NAPSAT -> t("Napsat prompty")
                    sbKrok == cz.promptlab.h3video.data.SbKrok.POKRACOVAT -> t("Pokračovat – napsat prompty")

                    sbScena.zdroj == cz.promptlab.h3video.data.SbZdroj.DEJ -> t("Navrhnout záběry")
                    sbScena.zdroj == cz.promptlab.h3video.data.SbZdroj.SCENAR -> t("Přečíst storyboard a scénář")
                    else -> t("Přečíst storyboard")
                }
                talkPreklada -> t("Překládám popisy, pak se spustí…")
                busy -> t("Přidat do fronty") +
                    (if (fronta.isNotEmpty()) t(" (čeká %d)").format(fronta.size) else "")
                mode == Mode.EDIT -> t("Upravit obrázek")
                mode == Mode.UPSCALE -> t("Zvětšit fotku")
                mode == Mode.UPRAVA_VIDEA ->
                    if (vm.uprava.collectAsStateWithLifecycle().value.rezim ==
                        cz.promptlab.h3video.data.UpravaRezim.HLAS
                    ) t("Změnit hlas") else t("Upravit video")
                mode == Mode.PREVIS -> t("Natočit scénu")
                mode == Mode.VYLEPSENI_VIDEA -> when (vm.vylepseni.collectAsStateWithLifecycle().value.rezim) {
                    cz.promptlab.h3video.data.VylepseniRezim.ZPLYNULIT -> t("Zplynulit video")
                    cz.promptlab.h3video.data.VylepseniRezim.OBNOVIT -> t("Obnovit detaily")
                    cz.promptlab.h3video.data.VylepseniRezim.ZVETSIT -> t("Zvětšit video")
                }
                mode == Mode.IMAGE -> t("Vygenerovat obrázek")
                mode == Mode.H3IMAGE -> vm.h3image.collectAsStateWithLifecycle().value.let { h ->
                    when {
                        h.storyboard -> t("Nakreslit storyboard")
                        h.uprava -> t("Upravit obrázek")
                        else -> t("Vygenerovat obrázek")
                    }
                }
                mode == Mode.SBLIST -> t("Nakreslit storyboard")
                mode == Mode.THREESTEP -> t("Vygenerovat video")
                mode == Mode.MUSIC -> t("Vygenerovat skladbu")
                mode == Mode.LTXAUDIO -> t("Vygenerovat video ze zvuku")
                mode == Mode.RESTORE -> t("Opravit fotku")
                mode == Mode.ANGLE -> t("Otočit pohled")
                mode == Mode.FACESWAP ->
                    if (swapScene.ucinna(inpaintLory).cast ==
                        cz.promptlab.h3video.data.SwapCast.TELO
                    ) t("Vyměnit postavu") else t("Vyměnit tvář")
                mode == Mode.INPAINT -> when (inpaintScene.ucinna(inpaintLory).rezim) {
                    cz.promptlab.h3video.data.InpaintRezim.MASKA -> t("Domalovat do masky")
                    cz.promptlab.h3video.data.InpaintRezim.ROZSIRIT -> t("Rozšířit obrázek")
                    cz.promptlab.h3video.data.InpaintRezim.ODSTRANIT -> t("Odstranit předmět")
                }

                mode == Mode.MODEL3D -> t("Postavit 3D model")
                mode == Mode.LONG -> t("Vygenerovat dlouhé video")
                mode == Mode.SBFILM -> t("Natočit film")
                mode == Mode.LONGMM ->
                    if (longMmScene.rezim == cz.promptlab.h3video.data.LongMmRezim.PRVNI)
                        t("Vygenerovat první záběr") else t("Navázat další záběr")
                else -> t("Vygenerovat video")
            },
            enabled = !blocked,

            barva = if (sbPripravit) cz.promptlab.h3video.ui.theme.Amber else null,
            icon = {
                if (talkPreklada) androidx.compose.material3.CircularProgressIndicator(
                    Modifier.size(18.dp), color = TextMid, strokeWidth = 2.dp,
                )
                else if (!blocked) Icon(
                    if (busy) Icons.Default.PlaylistAdd else Icons.Default.AutoAwesome,
                    null, Modifier.size(20.dp),
                    if (sbPripravit) androidx.compose.ui.graphics.Color(0xFF1B1308) else cz.promptlab.h3video.ui.theme.NaAkcentu
                )
            },
            onClick = {

                focus.clearFocus(force = true)
                keyboard?.hide()
                when {
                    !sbPripravit -> vm.start()
                    sbKrok == cz.promptlab.h3video.data.SbKrok.PRIPRAVIT -> vm.pripravitFilm()
                    sbKrok == cz.promptlab.h3video.data.SbKrok.NAMLUVIT -> vm.namluvSbRepliky()

                    else -> vm.pripravitSbPrompty()
                }
            }
        )
        }
        if (busy) {
        }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ThreeStepSection(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams) {
    SectionCard(
        title = t("Rychlé video"),
        subtitle = t("Tři kroky na malém rozlišení, zvětšení v latentu, dva kroky navrch")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DarkTextField(
                value = params.prompt,
                onValueChange = { v -> vm.update { it.copy(prompt = v) } },
                placeholder = t("Popiš, co se má ve videu dít — jednoduše a bez záporů"),
                minHeight = 120.dp,
                onClear = { vm.update { it.copy(prompt = "") } },
            )

            val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()
            val puvodni = vm.puvodniPrompty.collectAsStateWithLifecycle().value[MainViewModel.PromptPole.OBRAZEK]
            val bezi = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                MainViewModel.PraceNaPromptu.VYLEPSENI
            val beziPreklad = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                MainViewModel.PraceNaPromptu.PREKLAD
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlineButton(
                    if (bezi) t("Přepisuji…") else t("✨ Vylepšit (MiniMax)"),
                    color = cz.promptlab.h3video.ui.theme.Amber,
                ) { if (!bezi && !beziPreklad) vm.vylepsi3KrokyPrompt() }
                OutlineButton(
                    if (beziPreklad) t("Překládám…") else t("🌐 Přeložit"),
                    color = cz.promptlab.h3video.ui.theme.Violet,
                ) {
                    if (!bezi && !beziPreklad) vm.prelozPrompt(MainViewModel.PromptPole.OBRAZEK)
                }
            }
            PrubehPrepisu(vm, barva = cz.promptlab.h3video.ui.theme.Amber)
            PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.PREKLAD, cz.promptlab.h3video.ui.theme.Violet)
            if (!bezi && !beziPreklad && puvodni != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    run {
                        VratitPuvodniTlacitko { vm.vratPuvodniPromptObrazku() }
                    }
                }
            }
            (stavPrepisu as? MainViewModel.RewriteState.Fail)?.let {
                Text(it.message, style = MaterialTheme.typography.bodySmall, color = Danger)
            }

            val refy by vm.threeStepRefs.collectAsStateWithLifecycle()
            Column {
                Text(t("Podoba"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    refy.forEachIndexed { i, ref ->
                        cz.promptlab.h3video.ui.RefDlazdicka(
                            thumb = ref.nahled.jakoBitmap(),
                            onPick = { uri -> vm.pickThreeStepRef(i, uri) },
                            onRemove = { vm.removeThreeStepRef(i) },
                        )
                    }
                    if (refy.size < cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI) {
                        cz.promptlab.h3video.ui.RefPridat(
                            cz.promptlab.h3video.comfy.ThreeStepBuilder.MAX_REFERENCI - refy.size,
                        ) { uris -> vm.pickThreeStepRefs(uris) }
                    }
                }
            }

            Column {
                Text(t("Délka"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))

                PillRow(
                    items = listOf(3, 5, 7, 9, 12, 15),
                    selected = params.seconds,
                    label = { "$it s" },
                    onSelect = { v -> vm.update { it.copy(seconds = v) } }
                )
            }

            Column {
                Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = Aspect.entries.toList(),
                    selected = params.aspect,
                    label = { it.label },
                    onSelect = { v -> vm.update { it.copy(aspect = v) } }
                )
            }

        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun TxtImageSection(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams) {

    val vybranyModel = T2iModel.zId(params.zimageModel)

    if (vybranyModel == T2iModel.H3IMAGE) {
        SectionCard(title = t("Model"), subtitle = t(vybranyModel.podtitul)) {
            PillRow(
                items = nabidkaVoleb(vm, Mode.IMAGE, T2iModel.NABIDKA) { it.name },
                selected = vybranyModel,
                label = { t(it.stitek) },
                onSelect = { m -> vm.setImageModel(m.id) },
            )
        }
        H3ImageSection(vm, cz.promptlab.h3video.data.H3ImageRezim.OBRAZEK)
        return
    }
    SectionCard(
        title = t("Nový obrázek"),
        subtitle = t(vybranyModel.stitek) + " — " + t(vybranyModel.podtitul),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DarkTextField(
                value = params.prompt,
                onValueChange = { v -> vm.update { it.copy(prompt = v) } },
                placeholder = t("Popiš, co má na obrázku být — jednoduše a bez záporů"),
                minHeight = 120.dp,
                onClear = { vm.update { it.copy(prompt = "") } },
            )
            Column {
                Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = vybranyModel.pomery,
                    selected = vybranyModel.pomerProBeh(params.aspect),
                    label = { it.label },
                    onSelect = { v -> vm.update { it.copy(aspect = v) } }
                )

                val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()
                val puvodni = vm.puvodniPrompty.collectAsStateWithLifecycle().value[MainViewModel.PromptPole.OBRAZEK]
                val bezi = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                    MainViewModel.PraceNaPromptu.VYLEPSENI

                val beziPreklad = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                    MainViewModel.PraceNaPromptu.PREKLAD
                Spacer(Modifier.height(8.dp))
                val jeQwen21 = vybranyModel == T2iModel.QWEN21

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {

                    OutlineButton(
                        if (beziPreklad) t("Překládám…") else t("🌐 Přeložit"),
                        color = cz.promptlab.h3video.ui.theme.Violet,
                    ) {
                        if (!bezi && !beziPreklad) {
                            vm.prelozPrompt(MainViewModel.PromptPole.OBRAZEK)
                        }
                    }
                }
                PrubehPrepisu(vm)
                PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.PREKLAD, cz.promptlab.h3video.ui.theme.Violet)

                if (vybranyModel == T2iModel.FLUX3) {
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(t("Vylepšit zadání při generování"), "", params.flux3Pup) { v -> vm.update { it.copy(flux3Pup = v) } }
                }
                if (vybranyModel == T2iModel.KLEIN || vybranyModel == T2iModel.ERNIE || vybranyModel == T2iModel.MING) {
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(t("Vylepšit zadání při generování"), "", params.obrazekVylepsit) { v -> vm.update { it.copy(obrazekVylepsit = v) } }
                }
                if (jeQwen21) {
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(t("Vylepšit zadání při generování"), "", params.qwen21Vylepsit) { v -> vm.update { it.copy(qwen21Vylepsit = v) } }
                }
                if (vybranyModel == T2iModel.SENSENOVA) {
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(t("Vylepšit zadání při generování"), "", params.sensenovaVylepsit) { v -> vm.update { it.copy(sensenovaVylepsit = v) } }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(
                        t("Samooprava textu v obrázku"),
                        t("Model si obrázek po vygenerování přečte a chybné nápisy opraví. Delší běh."),
                        params.sensenovaSamooprava,
                    ) { v -> vm.update { it.copy(sensenovaSamooprava = v) } }
                }
                if (!bezi && !beziPreklad && puvodni != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        run {
                            VratitPuvodniTlacitko { vm.vratPuvodniPromptObrazku() }
                        }
                    }
                }
                if (jeQwen21) {
                }
                (stavPrepisu as? MainViewModel.RewriteState.Fail)?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        it.message,
                        style = MaterialTheme.typography.bodySmall, color = Danger
                    )
                }

                Spacer(Modifier.height(6.dp))
                val (w, h) = cz.promptlab.h3video.comfy.ZImageBuilder.rozmery(vybranyModel, params.aspect, params.qwen21Dvak)
                Text(
                    t("Vyjde %d×%d px.")
                        .format(w, h),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLow
                )
            }
            Column {
                val model = vybranyModel
                val modely = nabidkaVoleb(vm, Mode.IMAGE, T2iModel.NABIDKA) { it.name }
                if (modely.size > 1) {
                    Text(t("Model"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = modely,
                        selected = model,
                        label = { t(it.stitek) },
                        onSelect = { m -> vm.setImageModel(m.id) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(10.dp))

                if (model == T2iModel.SENSENOVA) ToggleRow(
                    t("Turbo"),
                    t("8 kroků místo 50 — asi dvakrát rychlejší, méně detailu."),
                    params.sensenovaTurbo,
                ) { v -> vm.update { it.copy(sensenovaTurbo = v) } }
                else if (model != T2iModel.MING) VzorkovaniObrazku(vm, params)

                if (model == T2iModel.QWEN21) {
                    Spacer(Modifier.height(10.dp))
                    ToggleRow(
                        t("Generovat ve 2K"),
                        t("Čtyřnásobek pixelů a výrazně víc paměti i času. " +
                            "Vypnuto = okolo 1 megapixelu jako ostatní modely karty."),
                        params.qwen21Dvak,
                    ) { v -> vm.update { it.copy(qwen21Dvak = v) } }
                }
            }

            if (vybranyModel != T2iModel.SENSENOVA && vybranyModel != T2iModel.MING) ImageLoraSection(vm, params)
            if (vybranyModel == T2iModel.QWEN21) SectionCard(title = t("LoRA Detailer")) {
                ToggleRow(
                    t("LoRA Detailer"),
                    "",
                    params.qwen21Detailer,
                ) { v -> vm.update { it.copy(qwen21Detailer = v) } }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SbListSection(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams) {

    val modely = nabidkaVoleb(vm, Mode.SBLIST, listOf(T2iModel.STORYBOARD, T2iModel.H3IMAGE)) { it.name }
    val h3 = params.sbListModel == T2iModel.H3IMAGE.id && T2iModel.H3IMAGE in modely
    if (modely.size > 1) SectionCard(title = t("Model")) {
        PillRow(
            items = modely,
            selected = if (h3) T2iModel.H3IMAGE else T2iModel.STORYBOARD,
            label = { if (it == T2iModel.H3IMAGE) "MiniMax H3 Image" else "Qwen Image 2.1" },
            onSelect = { m -> vm.update { it.copy(sbListModel = if (m == T2iModel.H3IMAGE) T2iModel.H3IMAGE.id else "qwen21") } },
        )
    }
    if (h3) {
        H3ImageSection(vm, cz.promptlab.h3video.data.H3ImageRezim.STORYBOARD)
        return
    }
    val list = params.obrazovyBeh()
    val model = T2iModel.STORYBOARD
    SectionCard(title = t("Děj")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DarkTextField(
                value = params.prompt,
                onValueChange = { v -> vm.update { it.copy(prompt = v) } },
                placeholder = t("Vězeň v železné masce je osvobozen a ukáže se, že je to král"),
                minHeight = 120.dp,
                onClear = { vm.update { it.copy(prompt = "") } },
            )

            val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()
            val puvodni = vm.puvodniPrompty.collectAsStateWithLifecycle().value[MainViewModel.PromptPole.STORYBOARD]
            val bezi = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                MainViewModel.PraceNaPromptu.VYLEPSENI
            val beziPreklad = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
                MainViewModel.PraceNaPromptu.PREKLAD
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlineButton(
                    if (bezi) t("Přepisuji…") else t("✨ Vylepšit"),
                    color = Cyan,
                ) { if (!bezi) vm.vylepsiObrazovyPrompt() }
                OutlineButton(
                    if (beziPreklad) t("Překládám…") else t("🌐 Přeložit"),
                    color = cz.promptlab.h3video.ui.theme.Violet,
                ) {
                    if (!bezi && !beziPreklad) vm.prelozPrompt(MainViewModel.PromptPole.STORYBOARD)
                }
                if (!bezi && !beziPreklad && puvodni != null) {
                    VratitPuvodniTlacitko { vm.vratPuvodni(MainViewModel.PromptPole.STORYBOARD) }
                }
            }
            PrubehPrepisu(vm)
            PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.PREKLAD, cz.promptlab.h3video.ui.theme.Violet)
            (stavPrepisu as? MainViewModel.RewriteState.Fail)?.let {
                Text(it.message, style = MaterialTheme.typography.bodySmall, color = Danger)
            }
            Column {
                Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))

                PillRow(
                    items = model.pomery,
                    selected = model.pomerProBeh(params.aspect),
                    label = { it.label },
                    onSelect = { v -> vm.update { it.copy(aspect = v) } }
                )
                Spacer(Modifier.height(6.dp))
                val (w, h) = cz.promptlab.h3video.comfy.ZImageBuilder.rozmery(model, params.aspect)
                Text(t("Vyjde %d×%d px.").format(w, h), style = MaterialTheme.typography.bodySmall, color = TextLow)
            }
            VzorkovaniObrazku(vm, list)
            ImageLoraSection(vm, list)
        }
    }
}

@Composable
private fun LoraCard(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams) {
    val available by vm.availableLoras.collectAsStateWithLifecycle()
    val loraError by vm.loraError.collectAsStateWithLifecycle()

    val popisy by vm.loraPopisy.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.loadLoras() }

    val active = params.extraLoras.count { it.enabled }

    val singularita = params.profile == Profile.SINGULARITY
    val turbo = params.mode != Mode.THREESTEP && !singularita
    SectionCard(
        title = "LoRA",
        stav = when {
            singularita && active == 0 -> t("Singularity: ref2v turbo 4step")
            singularita -> t("Singularity: ref2v turbo 4step + %d další").format(active)
            !turbo && active == 0 -> t("Jen zrychlovací z workflow")
            !turbo -> t("Zrychlovací z workflow + %d další").format(active)
            !params.turboLoraOn && active == 0 -> t("Žádná – model jede na plno")
            !params.turboLoraOn -> t("%d bez Turba").format(active)
            active == 0 -> "Turbo"
            else -> t("Turbo + %d další").format(active)
        },
    ) {
        Column {

            if (params.mode == Mode.ALLINONE || params.mode == Mode.TALK || params.mode == Mode.SCENAR) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Detaily"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = params.detaily, onCheckedChange = { vm.setAioDetaily(it) }, colors = switchColors())
                }
                if (params.detaily) SilaLory(
                    hodnota = params.detailySila,
                    rozsah = cz.promptlab.h3video.comfy.DetailyLora.MIN..cz.promptlab.h3video.comfy.DetailyLora.MAX,
                    onZmena = { vm.setAioDetailySila(it) },
                )
                Spacer(Modifier.height(8.dp))
            }

            if (turbo) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Turbo LoRA", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (params.turboLoraOn && params.profile == cz.promptlab.h3video.data.Profile.TURBO &&
                            params.turboLora == cz.promptlab.h3video.data.REF2V_TURBO8)

                            t("lightx2v 8step v1.0 (768p) — podle karty")
                        else if (params.turboLoraOn)
                            TURBO.profileFor(params.turboLora)?.label
                                ?: params.turboLora.removeSuffix(".safetensors")
                        else t("Vypnutá"),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (params.turboLoraOn) TextLow else Amber,
                        maxLines = 2
                    )
                }
                Switch(
                    checked = params.turboLoraOn,
                    onCheckedChange = { vm.setTurboLoraOn(it) },
                    colors = switchColors()
                )
            }
            AnimatedVisibility(turbo && params.turboLoraOn) {
                Column {
                    Slider(
                        value = params.turboLoraStrength,
                        onValueChange = { vm.setTurboLoraStrength(it) },
                        valueRange = 0f..2f,
                        colors = sliderColors()
                    )
                    Text(
                        t("Síla %.2f").format(java.util.Locale.US, params.turboLoraStrength),
                        style = MaterialTheme.typography.bodySmall, color = TextLow
                    )
                    Spacer(Modifier.height(8.dp))

                    LoraRozbalovaci(
                        popisek = t("Turbo LoRA"),
                        volby = TURBO.KNOWN.map { known ->
                            val onServer = available.isEmpty() || available.contains(known.file)
                            LoraVolba(
                                known.file,
                                nazev = known.label,
                                poznamka = if (onServer)
                                    t("%d kroků · shift %.2f").format(
                                        java.util.Locale.US, known.steps, known.shiftVideo
                                    )
                                else t("Na serveru není – nejdřív ji stáhni do models/loras"),
                                varovani = !onServer,
                                povoleno = onServer,
                            )
                        },
                        vybrana = params.turboLora,
                        onVybrat = { vm.setTurboLora(it) },
                        prazdna = null,
                        otevreno = { vm.loadLoras() },
                    )
                }
            }

            params.extraLoras.forEach { l ->
                Spacer(Modifier.height(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                l.name.removeSuffix(".safetensors"),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2
                            )
                            LaunchedEffect(l.name) { vm.nactiPopisLory(l.name) }
                            popisy[l.name]?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = TextMid)
                            }
                            Text(
                                if (l.enabled) t("Síla %.2f").format(java.util.Locale.US, l.strength)
                                else t("Vypnuto"),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (l.enabled) TextLow else Amber
                            )
                        }
                        Switch(
                            checked = l.enabled,
                            onCheckedChange = { vm.setLoraEnabled(l.name, it) },
                            colors = switchColors()
                        )
                        Spacer(Modifier.size(4.dp))
                        KrizekOdebrat(onClick = { vm.removeLora(l.name) }, popis = t("Odebrat"), modifier = Modifier, velikost = 34.dp, ikona = 16.dp, tvar = RoundedCornerShape(50), barva = TextLow)
                    }
                    AnimatedVisibility(l.enabled) {
                        Slider(
                            value = l.strength,
                            onValueChange = { vm.setLoraStrength(l.name, it) },
                            valueRange = 0f..2f,
                            colors = sliderColors()
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val volne = available.filterNot { it == params.turboLora }
                .filterNot { n -> params.extraLoras.any { it.name == n } }
            val proH3 = volne.filter { cz.promptlab.h3video.data.SbLory.jeH3(it) }
            val ostatni = volne - proH3.toSet()
            LoraRozbalovaci(
                popisek = t("Přidat LoRA"),
                volby = proH3.map { LoraVolba(it, poznamka = popisy[it].orEmpty()) } + ostatni.mapIndexed { i, n ->
                    LoraVolba(n, poznamka = t("jiný model než H3"), varovani = true, oddelit = i == 0)
                },
                vybrana = "",
                onVybrat = { if (it.isNotEmpty()) vm.addLora(it) },
                prazdna = null,
                otevreno = { vm.loadLoras() },
            )
            loraError?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = Amber)
            }
        }
    }
}

@Composable
private fun ModeTabs(selected: Mode, skryte: Set<Mode>, onSelect: (Mode) -> Unit) {
    val skupina = selected.skupina ?: cz.promptlab.h3video.data.Skupina.VIDEO
    val karty = skupina.viditelne(skryte, selected)

    val konfigurace = androidx.compose.ui.platform.LocalConfiguration.current
    val meritkoSkupin = remember(konfigurace.screenWidthDp, konfigurace.fontScale) {
        androidx.compose.runtime.mutableFloatStateOf(1f)
    }

    val posledni = androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(mapOf<String, String>())
    }
    LaunchedEffect(selected) {
        selected.skupina?.let { posledni.value = posledni.value + (it.name to selected.name) }
    }
    Column {

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Surface1)
                .border(1.dp, Outline1, RoundedCornerShape(16.dp))
                .padding(4.dp)
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            cz.promptlab.h3video.data.viditelneSkupiny(skryte, selected).forEach { sk ->
                val active = sk == skupina
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (active) Modifier.background(cz.promptlab.h3video.ui.theme.AccentBrush)
                            else Modifier
                        )
                        .clickable {
                            val nabidka = sk.viditelne(skryte)
                            val karta = posledni.value[sk.name]
                                ?.let { jmeno -> nabidka.firstOrNull { it.name == jmeno } }
                                ?: nabidka.firstOrNull() ?: sk.karty.first()
                            onSelect(karta)
                        }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TextVesel(
                        sk.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) cz.promptlab.h3video.ui.theme.NaAkcentu else TextMid,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        sdilene = meritkoSkupin,
                    )
                }
            }
        }
        if (karty.size > 1) {
            Spacer(Modifier.height(6.dp))
            PasKaret(
                polozky = karty,
                vybrana = selected,
                popisek = { it.short },
                onVyber = onSelect,
            )
        }
    }
}

@Composable
private fun <T> PasKaret(
    polozky: List<T>,
    vybrana: T,
    popisek: (T) -> String,
    onVyber: (T) -> Unit,
) {
    val stav = rememberLazyListState()
    val index = polozky.indexOf(vybrana)

    LaunchedEffect(index) {
        stav.animateScrollToItem((index - 1).coerceAtLeast(0))
    }

    var vyskaPasu by remember { mutableStateOf(0) }
    val hustota = androidx.compose.ui.platform.LocalDensity.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(16.dp))
    ) {
        LazyRow(
            state = stav,
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { vyskaPasu = it.height },

            contentPadding = PaddingValues(start = 4.dp, end = 30.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(polozky.size) { i ->
                val p = polozky[i]
                val active = p == vybrana
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (active) Modifier.background(
                                cz.promptlab.h3video.ui.theme.AccentBrush
                            ) else Modifier
                        )
                        .clickable { onVyber(p) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        popisek(p),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) cz.promptlab.h3video.ui.theme.NaAkcentu else TextMid,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = stav.canScrollBackward,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            OkrajPasu(doleva = true, vyska = with(hustota) { vyskaPasu.toDp() })
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = stav.canScrollForward,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            OkrajPasu(doleva = false, vyska = with(hustota) { vyskaPasu.toDp() })
        }
    }
}

@Composable
private fun OkrajPasu(doleva: Boolean, vyska: androidx.compose.ui.unit.Dp) {

    val barvy = listOf(Surface1, Surface1, Surface1.copy(alpha = 0f))
    Box(
        Modifier
            .width(30.dp)
            .height(vyska.coerceAtLeast(48.dp))
            .background(
                if (doleva) Brush.horizontalGradient(barvy)
                else Brush.horizontalGradient(barvy.reversed())
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (doleva) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
            contentDescription = if (doleva) t("Další karty vlevo") else t("Další karty vpravo"),
            modifier = Modifier.size(20.dp),
            tint = Cyan,
        )
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: String,
    position: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    note: String? = null,
) {
    Column {

        Row {
            Text(
                label, style = MaterialTheme.typography.labelMedium,
                color = TextLow, modifier = Modifier.weight(1f),
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                value, style = MaterialTheme.typography.labelMedium, color = Cyan,
                maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp).widthIn(max = 160.dp),
            )
        }
        Slider(
            value = position.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = sliderColors()
        )

    }
}

@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (detail.isNotBlank()) {
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}

@Composable
fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Violet,
    uncheckedTrackColor = Surface2,
    uncheckedBorderColor = Outline1,
)

@Composable
fun sliderColors() = SliderDefaults.colors(
    thumbColor = Cyan,
    activeTrackColor = Violet,
    inactiveTrackColor = Surface2,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
fun TagChip(text: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Ok.copy(alpha = .18f) else Violet.copy(alpha = .16f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) Ok else Cyan
        )
    }
}

@Composable
fun rememberCameraShot(onPhoto: (Uri) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val uri = pending?.let(Uri::parse)
        pending = null

        if (taken && uri != null) onPhoto(uri)
    }
    return {
        val uri = CameraCapture.newPhotoUri(ctx)
        if (uri == null) {
            Toast.makeText(ctx, t("Nepodařilo se připravit soubor pro fotku"), Toast.LENGTH_SHORT).show()
        } else {
            pending = uri.toString()

            runCatching { camera.launch(uri) }.onFailure {
                pending = null
                Toast.makeText(ctx, t("V telefonu není žádná aplikace fotoaparátu"), Toast.LENGTH_SHORT).show()
            }
        }
    }
}

const val PODIL_VYSKY_ZADANI = 0.25f

@Composable
fun DarkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    minHeight: androidx.compose.ui.unit.Dp,
    singleLine: Boolean = false,

    onClear: (() -> Unit)? = null,

    secret: Boolean = false,

    rostouci: Boolean = false,

    maxHeight: androidx.compose.ui.unit.Dp? = null,

    vyplnit: Boolean = false,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,

    diktat: Boolean = !singleLine && !secret,
) {
    val focus = LocalFocusManager.current
    Column {

    var maFokus by remember { mutableStateOf(false) }
    var souradnice by remember {
        mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null)
    }

    val meritkoPisma = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)

    val nejvys = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * PODIL_VYSKY_ZADANI).dp

    var pole by remember {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length)))
    }
    val zvenku = remember { arrayOf(value) }
    if (value != zvenku[0]) {
        zvenku[0] = value
        if (value != pole.text) {
            pole = androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
        }
    }
    CompositionLocalProvider(
        LocalTextSelectionColors provides TextSelectionColors(Cyan, Cyan.copy(alpha = .35f))
    ) {
        OutlinedTextField(
            value = pole,
            onValueChange = { nove ->
                val jinyText = nove.text != pole.text
                pole = nove
                if (jinyText) onValueChange(nove.text)
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        vyplnit -> Modifier.fillMaxHeight()
                        rostouci && maxHeight != null -> Modifier.heightIn(min = minHeight, max = maxOf(minHeight, maxHeight))
                        singleLine || rostouci -> Modifier.heightIn(min = minHeight)
                        else -> Modifier.heightIn(min = minHeight * meritkoPisma, max = maxOf(minHeight * meritkoPisma, nejvys))
                    }
                )
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onGloballyPositioned {
                    souradnice = it
                    if (maFokus) ZaostrenePole.bounds = it.boundsInWindow()
                }
                .onFocusChanged { stav ->
                    maFokus = stav.isFocused
                    ZaostrenePole.bounds =
                        if (stav.isFocused) souradnice?.boundsInWindow() else null
                },
            placeholder = {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = TextLow)
            },
            trailingIcon = if (diktat || (onClear != null && value.isNotEmpty())) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (diktat) {
                            DiktatTlacitko(hodnota = value, naZmenu = onValueChange)
                        }
                        if (onClear != null && value.isNotEmpty()) {
                            IconButton(onClick = onClear) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = t("Vymazat text"),
                                    modifier = Modifier.size(20.dp),
                                    tint = TextMid
                                )
                            }
                        }
                    }
                }
            } else null,
            singleLine = singleLine,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,

            keyboardOptions = if (singleLine) {
                KeyboardOptions(
                    imeAction = ImeAction.Done,
                    keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text,
                )
            } else {
                KeyboardOptions.Default
            },
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus(force = true) }),
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextHi,
                unfocusedTextColor = TextHi,
                focusedBorderColor = Violet,
                unfocusedBorderColor = Outline1,
                focusedContainerColor = Surface2,
                unfocusedContainerColor = Surface2,
                cursorColor = Cyan,
            )
        )
    }
    }
}

@Composable
private fun VzorkovaniObrazku(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

        val model = T2iModel.zId(params.zimageModel)

        val storyboard = model == T2iModel.STORYBOARD
        val jeQwen21 = model == T2iModel.QWEN21
        val (ucinneKroky, ucinneCfg) = cz.promptlab.h3video.comfy.ZImageBuilder.vzorkovani(params)
        LabeledSlider(
            label = t("Počet kroků"), value = "$ucinneKroky",
            position = ucinneKroky.toFloat(),
            range = cz.promptlab.h3video.comfy.ZImageBuilder.KROKY_MIN.toFloat()..
                cz.promptlab.h3video.comfy.ZImageBuilder.KROKY_MAX.toFloat(),
            onChange = { v -> vm.setImageModelKroky(v.toInt()) },
            note = if (storyboard) null else if (jeQwen21) {
                t("Oficiální předloha Qwenu má 25. Víc kroků = víc detailu a času.")
            } else {
                t("Víc kroků = víc detailu a času.")
            },
        )
        LabeledSlider(
            label = t("Vedení promptem (cfg)"), value = "%.1f".format(ucinneCfg),
            position = ucinneCfg,
            range = 1f..cz.promptlab.h3video.comfy.ZImageBuilder.CFG_MAX,
            onChange = { v -> vm.setImageModelCfg(v) },
            note = if (storyboard) null else if (jeQwen21) {
                t("Qwen 2.1 je na cfg 1 stavěný a zadání na ní drží. Zvyšovat není potřeba.")
            } else {
                t("Na 1 si model zadání vykládá po svém. Kolem 2 začne poslouchat pózu a kompozici.")
            },
        )
    }
}

@Composable
private fun ModelCard(vm: MainViewModel, params: cz.promptlab.h3video.data.GenParams, referencniCesta: Boolean) {

    val referencni = params.mode.usesRefModel || referencniCesta
    if (params.profile == Profile.SINGULARITY) {
        SectionCard(title = t("Model"), stav = t("Singularity V2 (prořezaný, int8)")) {}
        return
    }

    if (referencni) return
    SectionCard(
        title = t("Model"),
        stav = if (params.unetFl2va.isBlank()) t("Z workflow (výchozí)") else params.unetFl2va
    ) {
        UnetPicker(vm, params)
    }
}

@Composable
private fun UnetPicker(
    vm: MainViewModel,
    params: cz.promptlab.h3video.data.GenParams,
) {
    val modely by vm.availableUnets.collectAsStateWithLifecycle()
    val unetError by vm.unetError.collectAsStateWithLifecycle()
    var otevreno by remember { mutableStateOf(false) }
    var vsechny by remember { mutableStateOf(false) }

    val h3 = modely.filter { it.contains("h3", ignoreCase = true) && cz.promptlab.h3video.data.unetJenFl2va(it).isNotEmpty() }
    val ostatni = modely.filter { it !in h3 && !it.contains("h3", ignoreCase = true) }
    val nabidka = if (vsechny) h3 + ostatni else h3

    LaunchedEffect(Unit) { vm.loadUnets() }

    Column {
        OutlineButton(
            text = params.unetFl2va.ifBlank { t("Z workflow (výchozí)") },
            modifier = Modifier.fillMaxWidth(),
            onClick = { otevreno = !otevreno; if (otevreno) vm.loadUnets() }
        )
        if (otevreno) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PickRow(t("Z workflow (výchozí)"), params.unetFl2va.isBlank()) {
                    vm.setUnet(""); otevreno = false
                }
                nabidka.forEach { jmeno ->
                    PickRow(jmeno, params.unetFl2va == jmeno) {
                        vm.setUnet(jmeno); otevreno = false
                    }
                }
                when {

                    unetError != null -> Text(
                        unetError!!, style = MaterialTheme.typography.bodySmall, color = Amber
                    )
                    modely.isEmpty() -> Text(
                        t("Seznam se načítá ze serveru…"),
                        style = MaterialTheme.typography.bodySmall, color = TextLow
                    )
                    !vsechny && ostatni.isNotEmpty() -> OutlineButton(
                        t("Zobrazit i ostatní modely (%d)").format(ostatni.size),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vsechny = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun PickRow(text: String, vybrano: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (vybrano) Violet.copy(alpha = .16f) else Surface2)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (vybrano) Cyan else TextMid,
            maxLines = 2,
        )
    }
}
