package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.promptlab.h3video.comfy.Stage
import cz.promptlab.h3video.engine.GenState
import cz.promptlab.h3video.engine.RunKind
import cz.promptlab.h3video.engine.firstPhaseTitle
import cz.promptlab.h3video.engine.kind
import cz.promptlab.h3video.engine.mainPhaseTitle
import cz.promptlab.h3video.engine.stageDetailText
import cz.promptlab.h3video.engine.stageText
import cz.promptlab.h3video.util.Preview
import cz.promptlab.h3video.ui.theme.AccentSweep
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class Phase(val title: String, val stages: Set<Stage>)

private fun phases() = listOf(
    Phase(t("Spojení a odeslání referencí"), setOf(Stage.STARTING, Stage.UPLOADING)),
    Phase(t("Fronta a modely"), setOf(Stage.QUEUED, Stage.MODELS, Stage.REFERENCES)),
    Phase(t("Čtení zadání"), setOf(Stage.ENCODING)),
    Phase(t("Generování obrazu a zvuku"), setOf(Stage.SAMPLING)),
    Phase(t("Dokončení a přenos do aplikace"), setOf(Stage.DECODING, Stage.MUXING, Stage.DOWNLOADING, Stage.FINISHING)),
)

internal const val MAX_KROKU_V_PRUHU = 80

internal fun krokyUseku(kroku: Int, useku: Int): List<Int> {
    if (useku <= 0 || kroku !in 2..MAX_KROKU_V_PRUHU) return emptyList()
    val us = useku.coerceAtMost(kroku)
    return List(us) { u -> kroku / us + if (u < kroku % us) 1 else 0 }
}

internal fun dilkyPruhu(kroku: Int, useku: Int, hotovo: Int, krokySegmentu: Boolean): List<Int> =
    if (!krokySegmentu || hotovo > kroku) emptyList() else krokyUseku(kroku, useku)

internal fun vahaVzorkovani(filmUseky: Boolean): Float = if (filmUseky) 2.6f else 1f

private val RING_COMPACT = 108.dp

@Composable
fun ProgressScreen(
    state: GenState.Running,
    onMinimize: () -> Unit,
    onCancel: () -> Unit,
    queueCount: Int = 0,

    fronta: List<cz.promptlab.h3video.engine.QueuedRun> = emptyList(),
    onRemoveFromQueue: (Long) -> Unit = {},

    cizi: List<cz.promptlab.h3video.comfy.UlohyPocitace.Uloha> = emptyList(),

    nadpis: String? = null,
) {
    val progress by animateFloatAsState(
        targetValue = state.overall,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "progress"
    )

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val elapsed = ((now - state.startedAt) / 1000).toInt().coerceAtLeast(0)
    val activePhase = phases().indexOfFirst { state.stage in it.stages }.coerceAtLeast(0)

    val preview = state.preview
    val note = state.note

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                t("GENERUJI"),
                style = MaterialTheme.typography.labelMedium,
                color = TextLow,
                letterSpacing = 4.sp
            )

            Column(Modifier.weight(1f).padding(start = 12.dp), horizontalAlignment = Alignment.End) {
                if (state.label.isNotEmpty()) Text(
                    state.label, style = MaterialTheme.typography.bodySmall, color = TextLow, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (state.rozliseni.isNotEmpty()) Text(
                    state.rozliseni,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = Cyan, maxLines = 1,
                )
            }
        }
        if (!nadpis.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                nadpis, style = MaterialTheme.typography.titleSmall, color = TextHi, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProgressRing(
                progress,
                indeterminate = state.preparing || state.stage in setOf(Stage.STARTING, Stage.QUEUED, Stage.MODELS),
                size = RING_COMPACT,
            )
            Column(Modifier.weight(1f)) {

                TextVesel(
                    when {
                        state.preparing -> t("Načítám model")

                        state.stage == Stage.SAMPLING && state.useku > 1 ->
                            t("Generuji úsek %d/%d").format(state.usek.coerceAtLeast(1), state.useku)
                        else -> stageText(state.stage, state.kind, state.model)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextHi,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    when {
                        state.preparing -> ""
                        state.stage == Stage.QUEUED && state.queuePosition > 0 ->
                            t("Před tebou ve frontě: %d").format(state.queuePosition)
                        else -> stageDetailText(state.stage, state.kind, state.modelSoubor)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMid,
                    minLines = 3,
                    maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Surface1)
                .border(1.dp, Outline1, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {

            val zadani = state.vylepseneZadani

            var rucne by remember(state.startedAt) { mutableStateOf<Boolean?>(null) }
            val ukazZadani = zadani != null && (preview == null || rucne == true)
            val viditelnost by animateFloatAsState(
                if (ukazZadani) 1f else 0f, tween(if (ukazZadani) 600 else 900, easing = FastOutSlowInEasing), label = "zadaniViditelnost",
            )
            if (preview != null) LivePreview(preview, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - viditelnost })
            if (zadani != null && viditelnost > 0.01f) {
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier.fillMaxSize().graphicsLayer { alpha = viditelnost },
                    contentAlignment = Alignment.Center,
                ) {
                    ZadaniPozadi(Modifier.fillMaxSize())
                    VylepseneZadani(
                        zadani, false,
                        Modifier
                            .fillMaxWidth()

                            .heightIn(max = maxHeight - 28.dp)
                            .padding(14.dp)
                            .graphicsLayer {

                                val s = 1f + (1f - viditelnost) * .06f
                                scaleX = s; scaleY = s
                            },
                    )
                }
            }
            if (zadani != null && preview != null) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = .45f))
                        .padding(3.dp),
                ) {
                    PrepinacNahledu(t("Náhled obrázku"), !ukazZadani) { rucne = false }
                    Spacer(Modifier.width(3.dp))
                    PrepinacNahledu(t("Text od vylepšovače"), ukazZadani) { rucne = true }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Surface2, Surface1)))
                .border(1.dp, Outline1, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
        Row(

            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {

            StatTile(t("Uplynulo"), formatClock(elapsed), Modifier.weight(1f))
            Oddelovac()
            val fazeS = ((now - (state.fazeOd.takeIf { it > 0L } ?: state.startedAt)) / 1000).toInt().coerceAtLeast(0)

            val odpocet = if (state.stage == Stage.SAMPLING) cz.promptlab.h3video.data.OdpocetFaze.spocitej(
                state.step, state.totalSteps, state.usek, state.useku,
                state.secondsPerStep, state.krokOd, state.fazeOd, now,
            ) else null
            if (odpocet != null) StatTile(
                t("Zbývá (fáze)"),
                formatClock(odpocet.zbyvaS),
                Modifier.weight(1f),
                hint = if (odpocet.dobiha) t("dokončuji krok") else t("fáze %s").format(formatClock(fazeS)),
            ) else StatTile(
                t("Tato fáze"),
                formatClock(fazeS),
                Modifier.weight(1f)
            )
            Oddelovac()

            if (state.modelyCelkem > 0) {

                StatTile(
                    t("Modely"),
                    "%.1f GB".format(java.util.Locale.ROOT, state.modelyStazeno / 1e9),
                    Modifier.weight(1f),
                    hint = t("z %.1f GB").format(java.util.Locale.ROOT, state.modelyCelkem / 1e9)
                )
            } else if (state.stage == Stage.DOWNLOADING && state.transferTotal > 0) {
                StatTile(
                    t("Přeneseno"),
                    "%.1f MB".format(state.transferDone / 1_048_576f),
                    Modifier.weight(1f),
                    hint = t("z %.1f MB").format(state.transferTotal / 1_048_576f)
                )
            } else {
                StatTile(
                    t("Krok"),
                    if (state.stage == Stage.SAMPLING && state.totalSteps > 0)
                        "${state.step}/${state.totalSteps}" else "—",
                    Modifier.weight(1f),

                    hint = if (state.secondsPerStep > 0)
                        t("%.0f s / krok").format(state.secondsPerStep) else null
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        PhaseStrip(
            activePhase, state.kind,
            kroku = if (state.stage == Stage.SAMPLING) state.totalSteps else 0,

            hotovo = state.step, useku = state.useku,
            filmUseky = state.filmUseky, krokySegmentu = state.krokySegmentu,

            uvnitr = when {
                state.modelyCelkem > 0 -> (state.modelyStazeno.toFloat() / state.modelyCelkem).coerceIn(0f, 1f)
                state.stage == Stage.SAMPLING && state.totalSteps > 0 -> state.step.toFloat() / state.totalSteps
                state.stage == Stage.DOWNLOADING && state.transferTotal > 0 -> state.transferDone.toFloat() / state.transferTotal
                else -> null
            },
        )
        }

        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Amber.copy(alpha = .08f))
                    .border(1.dp, Amber.copy(alpha = .22f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudOff, null, Modifier.size(16.dp), Amber)
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMid,
                    maxLines = 3
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        var potvrditZruseni by remember { mutableStateOf(false) }
        LaunchedEffect(potvrditZruseni) {
            if (potvrditZruseni) {
                kotlinx.coroutines.delay(4000)
                potvrditZruseni = false
            }
        }

        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(), maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlineButton(
                t("Skrýt"),
                modifier = Modifier.weight(1f),
                color = Cyan,
                onClick = onMinimize
            )
            OutlineButton(
                if (potvrditZruseni) t("Opravdu zrušit?") else t("Zrušit"),
                modifier = Modifier.weight(1f),
                color = if (potvrditZruseni) Danger else TextMid,
                onClick = {
                    if (potvrditZruseni) onCancel() else potvrditZruseni = true
                }
            )
        }

        Spacer(Modifier.height(10.dp))
        if (fronta.isNotEmpty() || cizi.isNotEmpty()) {

            FrontaPruh(
                fronta,
                onRemove = onRemoveFromQueue,
                modifier = Modifier.padding(horizontal = 4.dp),
                prvni = state.label.ifBlank { null },
                cizi = cizi,
            )
        }
        }
}

private fun barvyPrubehu(): List<Color> = listOf(Violet, Cyan)

@Composable
private fun ProgressRing(progress: Float, indeterminate: Boolean, size: Dp) {
    val anim = rememberInfiniteTransition(label = "prstenec")
    val tep by anim.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "tep"
    )

    val toceni by anim.animateFloat(
        0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "toceni"
    )
    val barvy = barvyPrubehu()
    val p = progress.coerceIn(0f, 1f)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val tloustka = 5.dp.toPx()
            val tecka = 3.5.dp.toPx()

            val okraj = tecka * 1.4f + 10.dp.toPx()
            val prumer = this.size.minDimension - okraj * 2
            val tl = Offset(okraj, okraj)
            val rozmer = Size(prumer, prumer)

            run {
                val stredR = Offset(this.size.width / 2, this.size.height / 2)

                val vnejsi = prumer / 2 + 8.dp.toPx()
                val tlV = Offset(stredR.x - vnejsi, stredR.y - vnejsi)
                val kometa = Brush.sweepGradient(
                    0f to Color.Transparent, 0.55f to barvy[0].copy(alpha = .15f),

                    0.92f to barvy[1].copy(alpha = if (indeterminate) .85f else .6f), 1f to Color.Transparent, center = stredR,
                )
                rotate(toceni, stredR) {

                    drawArc(kometa, 0f, 360f, false, tlV, Size(vnejsi * 2, vnejsi * 2), alpha = .3f,
                        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(kometa, 0f, 360f, false, tlV, Size(vnejsi * 2, vnejsi * 2),
                        style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    val hlava = Offset(stredR.x + vnejsi * kotlin.math.cos(Math.toRadians(-8.0)).toFloat(),
                        stredR.y + vnejsi * kotlin.math.sin(Math.toRadians(-8.0)).toFloat())
                    drawCircle(barvy[1].copy(alpha = .25f), 4.dp.toPx(), hlava)
                    drawCircle(barvy[1].copy(alpha = .8f), 1.8.dp.toPx(), hlava)
                }
            }

            drawArc(Outline1, 0f, 360f, false, tl, rozmer, style = Stroke(tloustka))

            val stred = Offset(this.size.width / 2, this.size.height / 2)
            val prechod = Brush.sweepGradient(0f to barvy[0], 1f to barvy[1], center = stred)
            rotate(-90f, stred) {
                if (p > 0f) {

                    drawArc(prechod, 0f, 360f * p, false, tl, rozmer, alpha = .12f,
                        style = Stroke(tloustka * 1.8f, cap = StrokeCap.Round))
                    drawArc(prechod, 0f, 360f * p, false, tl, rozmer,
                        style = Stroke(tloustka, cap = StrokeCap.Round))
                }
            }

            val uhel = Math.toRadians((-90.0 + 360.0 * p))
            val r = prumer / 2
            val bod = Offset(stred.x + (r * kotlin.math.cos(uhel)).toFloat(), stred.y + (r * kotlin.math.sin(uhel)).toFloat())

            if (p <= 0.001f || p in 0.02f..0.92f) {
                drawCircle(barvy[1].copy(alpha = .25f * (1f - tep) + .1f), tecka * (1.6f + tep), bod)
                drawCircle(barvy[1], tecka * (1f + .3f * tep), bod)
            }
        }
        val hustota = androidx.compose.ui.platform.LocalDensity.current

        val velke = with(hustota) { (size * 0.27f).toSp() }
        val male = with(hustota) { (size * 0.14f).toSp() }
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("${(p * 100).roundToInt()}")
                pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = male, color = TextLow, fontWeight = FontWeight.Medium))
                append("%")
                pop()
            },
            fontSize = velke,
            fontWeight = FontWeight.SemiBold,
            color = TextHi,
            maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun PhaseStrip(
    activePhase: Int, kind: RunKind = RunKind.VIDEO, uvnitr: Float? = null, kroku: Int = 0,

    hotovo: Int = 0, useku: Int = 0,

    filmUseky: Boolean = false, krokySegmentu: Boolean = false,
) {
    val anim = rememberInfiniteTransition(label = "pruh")
    val odlesk by anim.animateFloat(
        -0.4f, 1.4f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "odlesk"
    )
    val blik by anim.animateFloat(
        .35f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "blik"
    )
    val plneni by animateFloatAsState((uvnitr ?: 0f).coerceIn(0f, 1f), tween(600, easing = FastOutSlowInEasing), label = "plneni")
    val barvy = barvyPrubehu()
    val pocet = phases().size

    val dilky = dilkyPruhu(kroku, useku, hotovo, krokySegmentu)

    val fazeVzorkovani = phases().indexOfFirst { Stage.SAMPLING in it.stages }
    val vahaBezici = vahaVzorkovani(filmUseky)
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(14.dp)) {
            val vyska = 8.dp.toPx()
            val mezera = 4.dp.toPx()
            val y = (size.height - vyska) / 2
            val vahy = List(pocet) { i -> if (i == fazeVzorkovani) vahaBezici else 1f }
            val jednotka = (size.width - mezera * (pocet - 1)) / vahy.sum()
            val roh = androidx.compose.ui.geometry.CornerRadius(vyska / 2)

            val prechod = Brush.horizontalGradient(barvy, startX = 0f, endX = size.width)
            var x = 0f
            for (i in 0 until pocet) {
                val sirka = jednotka * vahy[i]
                drawRoundRect(Outline1, Offset(x, y), Size(sirka, vyska), roh)

                if (i == activePhase) drawRoundRect(barvy[0].copy(alpha = .22f), Offset(x, y), Size(sirka, vyska), roh)
                if (i == activePhase && dilky.isNotEmpty()) {

                    val mezeraUseku = 3.dp.toPx()
                    val mezeraKroku = if (kroku > 30) 0.6.dp.toPx() else 1.dp.toPx()
                    val sirkaUseku = (sirka - mezeraUseku * (dilky.size - 1)) / dilky.size
                    var k = 0
                    dilky.forEachIndexed { u, vUseku ->
                        val ux = x + u * (sirkaUseku + mezeraUseku)
                        val sk = (sirkaUseku - mezeraKroku * (vUseku - 1)) / vUseku
                        for (j in 0 until vUseku) {
                            val kx = ux + j * (sk + mezeraKroku)
                            when {
                                k < hotovo -> drawRect(prechod, Offset(kx, y), Size(sk, vyska))
                                k == hotovo -> drawRect(barvy[1].copy(alpha = blik), Offset(kx, y), Size(sk, vyska))
                            }
                            k++
                        }
                    }
                    x += sirka + mezera
                    continue
                }
                val podil = when {
                    i < activePhase -> 1f
                    i == activePhase -> plneni
                    else -> 0f
                }
                if (podil > 0f) {
                    val w = (sirka * podil).coerceAtLeast(vyska)

                    drawRoundRect(prechod, Offset(x, y - 2.dp.toPx()), Size(w, vyska + 4.dp.toPx()),
                        androidx.compose.ui.geometry.CornerRadius(vyska), alpha = .18f)
                    drawRoundRect(prechod, Offset(x, y), Size(w, vyska), roh)
                }
                if (i == activePhase && kroku in 2..8) {

                    for (k in 1 until kroku) {
                        val zx = x + sirka * k / kroku
                        if (zx < x + sirka * podil) drawLine(Surface1, Offset(zx, y), Offset(zx, y + vyska), 1.5.dp.toPx())
                    }
                }
                if (i == activePhase) {

                    val rozsah = if (uvnitr != null) (sirka * podil).coerceAtLeast(vyska) else sirka
                    val stredOdlesku = x + rozsah * odlesk
                    val polomer = sirka * 0.35f
                    clipRect(x, y, x + rozsah, y + vyska) {
                        drawRoundRect(
                            Brush.horizontalGradient(

                                if (uvnitr != null) listOf(Color.Transparent, Color.White.copy(alpha = .45f), Color.Transparent)
                                else listOf(Color.Transparent, barvy[1].copy(alpha = .95f), Color.Transparent),
                                startX = stredOdlesku - polomer, endX = stredOdlesku + polomer,
                            ),
                            Offset(x, y), Size(rozsah, vyska), roh,
                        )
                    }
                }
                x += sirka + mezera
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("Fáze %d z %d").format(activePhase + 1, pocet),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = TextLow
            )
            Spacer(Modifier.width(12.dp))

            Text(
                when (activePhase) {
                    0 -> firstPhaseTitle(kind)
                    3 -> mainPhaseTitle(kind)
                    else -> phases()[activePhase].title
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextMid,

                minLines = 2,
                maxLines = 2,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Oddelovac() {
    Box(Modifier.width(1.dp).height(44.dp).background(Outline1))
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Column(
        modifier
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {

        TextVesel(value, style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = TextHi)
        TextVesel(label, style = MaterialTheme.typography.bodySmall, color = TextLow)

        val styl = MaterialTheme.typography.bodySmall

        val mereni = androidx.compose.ui.text.rememberTextMeasurer()
        val vyska = with(androidx.compose.ui.platform.LocalDensity.current) {
            androidx.compose.runtime.remember(styl, this.fontScale, this.density) {
                mereni.measure("Ag\nAg", styl).size.height.toDp()
            }
        }
        Box(Modifier.fillMaxWidth().height(vyska), contentAlignment = Alignment.TopCenter) {
            if (hint != null) Text(
                hint, style = styl, color = Cyan, maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

fun formatClock(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return "%d:%02d".format(m, s)
}

private const val HROT_PSANI = 14

@Composable
private fun PrepinacNahledu(text: String, aktivni: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (aktivni) Cyan.copy(alpha = .28f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (aktivni) TextHi else TextMid, maxLines = 1)
    }
}

@Composable
private fun ZadaniPozadi(modifier: Modifier = Modifier) {

    val plyti = rememberInfiniteTransition(label = "zadaniPozadi")
    val f by plyti.animateFloat(
        0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse), label = "zadaniPozadiF",
    )
    val a = Cyan.copy(alpha = .16f)
    val b = Violet.copy(alpha = .18f)
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width
        val h = size.height
        val r = maxOf(w, h) * .7f
        drawRect(Brush.radialGradient(listOf(a, Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * (.2f + .5f * f), h * .25f), radius = r))
        drawRect(Brush.radialGradient(listOf(b, Color.Transparent), center = androidx.compose.ui.geometry.Offset(w * (.85f - .55f * f), h * .8f), radius = r))
    }
}

@Composable
private fun VylepseneZadani(text: String, sbaleno: Boolean, modifier: Modifier = Modifier) {
    var rozbaleno by remember(text) { mutableStateOf(false) }
    var preteka by remember(text) { mutableStateOf(false) }
    var odkryto by remember(text) { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(text) {
        val krok = (text.length / 120).coerceAtLeast(1)
        while (odkryto < text.length) {
            delay(16)
            odkryto = (odkryto + krok).coerceAtMost(text.length)
        }
    }

    var ukazano by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { ukazano = true }
    val prichod by animateFloatAsState(if (ukazano) 1f else 0f, tween(450, easing = FastOutSlowInEasing), label = "zadaniPrichod")

    val pise = odkryto < text.length
    val jiskra = rememberInfiniteTransition(label = "zadaniJiskra")
    val svit by jiskra.animateFloat(
        .45f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "zadaniSvit",
    )
    val hi = TextHi
    val akcent = Cyan
    val obsah = androidx.compose.ui.text.buildAnnotatedString {
        val hrot = (odkryto - HROT_PSANI).coerceAtLeast(0)
        withStyle(androidx.compose.ui.text.SpanStyle(color = hi)) { append(text, 0, hrot) }
        for (i in hrot until odkryto) {

            val f = (i - hrot + 1f) / HROT_PSANI
            val barva = androidx.compose.ui.graphics.lerp(hi, akcent, f).copy(alpha = 1f - .6f * f)
            withStyle(androidx.compose.ui.text.SpanStyle(color = barva)) { append(text[i]) }
        }
        withStyle(androidx.compose.ui.text.SpanStyle(color = Color.Transparent)) { append(text, odkryto, text.length) }
    }
    val radku = when {
        rozbaleno -> Int.MAX_VALUE
        sbaleno -> 2
        else -> 6
    }
    val lzeRozbalit = preteka || rozbaleno
    val tvar = RoundedCornerShape(14.dp)

    Column(
        modifier
            .graphicsLayer { alpha = prichod; translationY = (1f - prichod) * 24.dp.toPx() }
            .clip(tvar)
            .background(Brush.verticalGradient(listOf(Surface2, Surface1)))
            .border(1.dp, Brush.linearGradient(listOf(akcent.copy(alpha = .45f), Violet.copy(alpha = .2f))), tvar)
            .then(if (lzeRozbalit) Modifier.clickable { rozbaleno = !rozbaleno } else Modifier)
            .animateContentSize(tween(500, easing = FastOutSlowInEasing))
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.AutoAwesome, null,
                Modifier.size(15.dp).graphicsLayer { alpha = if (pise) svit else 1f },
                tint = akcent,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                t("Vylepšené zadání").uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = akcent,
                letterSpacing = 2.sp,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (lzeRozbalit) Icon(
                if (rozbaleno) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                if (rozbaleno) t("Sbalit") else t("Rozbalit"),
                Modifier.size(18.dp),
                tint = TextLow,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .weight(1f, fill = false)
                .then(if (rozbaleno) Modifier.verticalScroll(rememberScrollState()) else Modifier)

                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (preteka && !rozbaleno) drawRect(
                        Brush.verticalGradient(
                            0f to Color.Black, .55f to Color.Black, 1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            Text(
                obsah,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = radku,
                overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
                onTextLayout = { if (!rozbaleno) preteka = it.hasVisualOverflow },
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun LivePreview(preview: Preview, modifier: Modifier = Modifier) {
    when (preview) {
        is Preview.Frames -> {
            val frames = preview.frames
            var index by androidx.compose.runtime.remember(frames) {
                androidx.compose.runtime.mutableIntStateOf(0)
            }

            if (frames.size > 1) {
                LaunchedEffect(frames) {
                    val step = (1000L / preview.fps).coerceAtLeast(40L)
                    while (true) {
                        kotlinx.coroutines.delay(step)
                        index = (index + 1) % frames.size
                    }
                }
            }
            Image(
                bitmap = frames[index.coerceIn(0, frames.lastIndex)].asImageBitmap(),
                contentDescription = null,
                modifier = modifier,
                contentScale = ContentScale.Fit
            )
        }

        is Preview.Animated -> androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                android.widget.ImageView(ctx).apply {
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                }
            },
            update = { view ->
                view.setImageDrawable(preview.drawable)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    (preview.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.start()
                }
            },
            modifier = modifier
        )
    }
}
