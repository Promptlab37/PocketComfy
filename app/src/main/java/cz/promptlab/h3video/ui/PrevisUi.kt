package cz.promptlab.h3video.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.PrevisAkce
import cz.promptlab.h3video.data.PrevisCas
import cz.promptlab.h3video.data.PrevisKamera
import cz.promptlab.h3video.data.PrevisKus
import cz.promptlab.h3video.data.PrevisPohyb
import cz.promptlab.h3video.data.PrevisProjekce
import cz.promptlab.h3video.data.PrevisSablona
import cz.promptlab.h3video.data.PrevisSada
import cz.promptlab.h3video.data.PrevisScene
import cz.promptlab.h3video.data.PrevisVyska
import cz.promptlab.h3video.data.PrevisVyskaKamery
import cz.promptlab.h3video.data.PrevisZaber
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Rose
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import cz.promptlab.h3video.util.jakoBitmap

private fun barvaPostavy(i: Int): Color = when (i) {
    0 -> Cyan
    1 -> Rose
    else -> Amber
}

private sealed interface Vyber {
    data class Postava(val i: Int) : Vyber
    data object Kamera : Vyber
    data class Kus(val id: Int) : Vyber
}

private sealed interface Uchyt {
    data class Start(val i: Int) : Uchyt
    data class Cil(val i: Int) : Uchyt
    data object Kamera : Uchyt
    data class Kus(val id: Int, val dx: Float, val dy: Float) : Uchyt
}

private fun jmenoPostavy(s: PrevisScene, i: Int): String =
    s.postavy.getOrNull(i)?.jmeno?.takeIf { it.isNotBlank() } ?: t("Postava %d").format(i + 1)

@Composable
fun PrevisSection(vm: MainViewModel) {
    val s by vm.previs.collectAsStateWithLifecycle()
    var vyber by remember { mutableStateOf<Vyber?>(null) }
    var cas by remember { mutableFloatStateOf(0f) }
    var hraje by remember { mutableStateOf(false) }
    var knihovnaPro by remember { mutableStateOf<Int?>(null) }
    val delka = (s.snimku - 1) / PrevisScene.FPS.toFloat()
    if (cas > delka) cas = delka

    val vyberPlatny = when (val v = vyber) {
        is Vyber.Postava -> v.i in s.postavy.indices
        is Vyber.Kus -> s.kusy.any { it.id == v.id }
        else -> true
    }
    if (!vyberPlatny) vyber = null

    LaunchedEffect(hraje) {
        if (!hraje) return@LaunchedEffect
        if (cas >= delka - 0.01f) cas = 0f
        var posledni = System.nanoTime()
        while (hraje) {
            androidx.compose.runtime.withFrameNanos { nyni ->
                cas = (cas + (nyni - posledni) / 1e9f).coerceAtMost(delka)
                posledni = nyni
            }
            if (cas >= delka) hraje = false
        }
    }

    SectionCard(title = t("Záběr")) {
        SablonyZaberu(s) { vm.pouzijPrevisSablonu(it); vyber = null; cas = 0f }
    }

    SectionCard(title = t("Kamera")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PohledKamery(s, cas)
            CasovaLista(cas, delka, hraje, onCas = { hraje = false; cas = it }, onHraj = { hraje = !hraje })
            NahledHloubky(vm)
        }
    }

    SectionCard(title = t("Půdorys")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NastrojePudorysu(vm, s, onPostava = { knihovnaPro = if (s.canAddPostava) -1 else -2 })
            Pudorys(vm, s, cas, vyber) { vyber = it }
        }
    }

    Inspektor(vm, s, vyber, onKnihovna = { knihovnaPro = it }, onZrusit = { vyber = null })

    SectionCard(title = t("Popis scény")) {
        Column {
            DarkTextField(
                value = s.popis,
                onValueChange = { vm.setPrevisPopis(it) },
                placeholder = t("Večer, teplé světlo lampy, déšť na oknech"),
                minHeight = 90.dp,
                onClear = { vm.setPrevisPopis("") },
            )

            ZadaniVylepsovac(vm, cz.promptlab.h3video.MainViewModel.PromptPole.PREVIS)
        }
    }

    SectionCard(title = t("Prostředí")) {
        PillRow(
            items = PrevisSada.entries.toList(),
            selected = s.sada,
            label = { it.title },
            onSelect = { vm.setPrevisSada(it); vyber = null },
        )
    }

    SectionCard(title = t("Nastavení")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabeledSlider(
                label = t("Délka"),
                value = "%.0f s".format(s.sekundy),
                position = s.sekundy,
                range = PrevisScene.MIN_S..PrevisScene.MAX_S,
                onChange = { vm.setPrevisSekundy(it.roundToInt().toFloat()) },
            )
            PillRow(
                items = listOf(false, true),
                selected = s.naVysku,
                label = { if (it) t("Na výšku") else t("Na šířku") },
                onSelect = { vm.setPrevisNaVysku(it) },
            )
            PillRow(
                items = listOf(true, false),
                selected = s.rychle,
                label = { if (it) t("Rychle") else t("Kvalitně") },
                onSelect = { vm.setPrevisRychle(it) },
            )
        }
    }

    knihovnaPro?.let { kdo ->
        KnihovnaPostavDialog(
            vm = vm,
            onZavrit = { knihovnaPro = null },
            vyber = if (kdo == -2) null else { p ->
                vm.pridejPrevisPostavu(p, kdo.takeIf { it >= 0 })
                knihovnaPro = null
                if (kdo < 0) vyber = Vyber.Postava(s.postavy.size)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SablonyZaberu(s: PrevisScene, onVyber: (PrevisSablona) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(), maxItemsInEachRow = 3,
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrevisSablona.entries.forEach { sab ->
            val vybrana = s.sablona == sab
            val ukazka = remember(sab, s.sada, s.naVysku) {
                sab.pouzij(PrevisScene(sada = s.sada, kusy = s.sada.nabytek(), naVysku = s.naVysku))
            }
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = 120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Surface2)
                    .border(if (vybrana) 2.dp else 1.dp, if (vybrana) Violet else Outline1, RoundedCornerShape(12.dp))
                    .clickable { onVyber(sab) }
                    .padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1.4f)) { kresliMiniPlan(ukazka) }
                Text(
                    sab.title, style = MaterialTheme.typography.labelSmall,
                    color = if (vybrana) TextHi else TextMid, minLines = 2, maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private fun DrawScope.kresliMiniPlan(s: PrevisScene) {
    val body = s.postavy.flatMap { listOf(it.startX to it.startY, it.cilX to it.cilY) } + listOf(s.kamera.x to s.kamera.y)
    val xOd = body.minOf { it.first } - 1.2f; val xDo = body.maxOf { it.first } + 1.2f
    val yOd = body.minOf { it.second } - 1f; val yDo = body.maxOf { it.second } + 1f
    val m = min(size.width / (xDo - xOd), size.height / (yDo - yOd))
    val ox = (size.width - (xDo - xOd) * m) / 2; val oy = (size.height - (yDo - yOd) * m) / 2
    fun b(x: Float, y: Float) = Offset(ox + (x - xOd) * m, oy + (yDo - y) * m)
    val k = PrevisCas(s).kamera(0f)
    val pol = atan(PrevisKamera.senzorSirka(s.naVysku) / 2f / s.kamera.ohnisko)
    val smer = kotlin.math.atan2(k.ty - k.y, k.tx - k.x)
    val dosah = hypot(k.tx - k.x, k.ty - k.y) + 1f
    val o = b(k.x, k.y)
    val l = b(k.x + dosah * cos(smer - pol), k.y + dosah * sin(smer - pol))
    val p = b(k.x + dosah * cos(smer + pol), k.y + dosah * sin(smer + pol))
    val u = density
    drawPath(Path().apply { moveTo(o.x, o.y); lineTo(l.x, l.y); lineTo(p.x, p.y); close() }, Violet.copy(alpha = 0.18f))
    s.postavy.forEachIndexed { i, pp ->
        val c = barvaPostavy(i)
        if (pp.hybeSe) {
            drawLine(c, b(pp.startX, pp.startY), b(pp.cilX, pp.cilY), 1.5f * u)
            sipka(b(pp.startX, pp.startY), b(pp.cilX, pp.cilY), c, 5f * u)
        }
        drawCircle(c, 4f * u, b(pp.startX, pp.startY))
    }
    drawCircle(Violet, 3.5f * u, o)
}

private fun DrawScope.sipka(a: Offset, b: Offset, c: Color, vel: Float) {
    val d = (b - a)
    val n = d.getDistance().coerceAtLeast(1e-3f)
    val u = Offset(d.x / n, d.y / n)
    val kolmo = Offset(-u.y, u.x)
    val p = Path().apply {
        moveTo(b.x, b.y)
        lineTo(b.x - u.x * vel + kolmo.x * vel * 0.6f, b.y - u.y * vel + kolmo.y * vel * 0.6f)
        lineTo(b.x - u.x * vel - kolmo.x * vel * 0.6f, b.y - u.y * vel - kolmo.y * vel * 0.6f)
        close()
    }
    drawPath(p, c)
}

@Composable
private fun PohledKamery(s: PrevisScene, cas: Float) {
    val tm = rememberTextMeasurer()
    val pomer = PrevisProjekce.pomerPlatna(s)
    val plochy = remember(s, cas) { PrevisProjekce.plochy(s, cas) }
    val casPostav = remember(s) { PrevisCas(s) }
    val (a, z) = remember(s) { casPostav.zabery() }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier
                .then(if (s.naVysku) Modifier.heightIn(max = 300.dp).aspectRatio(pomer) else Modifier.fillMaxWidth().aspectRatio(pomer))
                .clip(RoundedCornerShape(10.dp))
                .background(if (s.sada.interier) Color(0xFF1B1D20) else Color(0xFF8FA6BF))
        ) {
            val w = size.width; val h = size.height
            for (pl in plochy) {
                val zaklad = when (pl.druh) {
                    PrevisProjekce.Druh.PODLAHA -> Color(0xFF6B655D)
                    PrevisProjekce.Druh.STENA -> Color(0xFFC9C3BA)
                    PrevisProjekce.Druh.STROP -> Color(0xFFB4AFA7)
                    PrevisProjekce.Druh.NABYTEK -> Color(0xFF8C7865)
                    PrevisProjekce.Druh.POSTAVA -> barvaPostavy(pl.postava)
                }
                val c = Color(zaklad.red * pl.jas, zaklad.green * pl.jas, zaklad.blue * pl.jas)
                val p = Path()
                for (i in pl.xs.indices) {
                    val x = pl.xs[i] * w; val y = pl.ys[i] * h
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, c)
                if (pl.druh == PrevisProjekce.Druh.PODLAHA) drawPath(p, Color.Black.copy(alpha = 0.12f), style = Stroke(1f))
            }

            s.postavy.indices.forEach { i ->
                val st = casPostav.postava(i, cas)
                val b = PrevisProjekce.bod(s, cas, st.x, st.y, st.vyska + 0.15f) ?: return@forEach
                if (b.first !in -0.1f..1.1f || b.second !in -0.1f..1.1f) return@forEach
                stitek(tm, jmenoPostavy(s, i), Offset(b.first * w, b.second * h), barvaPostavy(i), nad = true)
            }
        }

        Text(
            (if (a == z) a.title else a.title + " → " + z.title) + " · " + s.kamera.ohnisko + " mm",
            style = MaterialTheme.typography.labelSmall, color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun CasovaLista(cas: Float, delka: Float, hraje: Boolean, onCas: (Float) -> Unit, onHraj: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onHraj) {
            Icon(if (hraje) Icons.Default.Pause else Icons.Default.PlayArrow, if (hraje) t("Zastavit") else t("Přehrát"), tint = TextHi)
        }
        Slider(
            value = cas, onValueChange = onCas, valueRange = 0f..max(0.1f, delka),
            colors = sliderColors(), modifier = Modifier.weight(1f),
        )
        Text(
            "%.1f / %.0f s".format(cas, delka + 1f / PrevisScene.FPS),
            style = MaterialTheme.typography.labelSmall, color = TextMid, maxLines = 1,
            modifier = Modifier.padding(start = 6.dp).widthIn(min = 64.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NahledHloubky(vm: MainViewModel) {
    val snimky by vm.previsHloubka.collectAsStateWithLifecycle()
    val bezi by vm.previsHloubkaBezi.collectAsStateWithLifecycle()
    val chyba by vm.previsHloubkaChyba.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(t("Náhled hloubky"), color = TextHi, enabled = !bezi) { vm.nactiPrevisHloubku() }
            if (bezi) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Cyan)
        }
        chyba?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        snimky?.let { obr ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                obr.forEach { b ->
                    Image(
                        b.asImageBitmap(), null, contentScale = ContentScale.Fit,
                        modifier = Modifier.width(96.dp).clip(RoundedCornerShape(6.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun NastrojePudorysu(vm: MainViewModel, s: PrevisScene, onPostava: () -> Unit) {
    val (zpet, znovu) = vm.previsZpet.collectAsStateWithLifecycle().value

    OutlineButton(
        if (s.canAddPostava) t("Přidat postavu") else t("Knihovna postav"), color = Cyan, modifier = Modifier.fillMaxWidth(),
        icon = { Icon(Icons.Default.PersonAdd, null, tint = Cyan, modifier = Modifier.size(18.dp)) },
    ) { onPostava() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.previsZpet() }, enabled = zpet) {
            Icon(Icons.AutoMirrored.Filled.Undo, t("Zpět"), tint = if (zpet) TextHi else TextLow.copy(alpha = 0.4f))
        }
        IconButton(onClick = { vm.previsZnovu() }, enabled = znovu) {
            Icon(Icons.AutoMirrored.Filled.Redo, t("Znovu"), tint = if (znovu) TextHi else TextLow.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun Pudorys(vm: MainViewModel, s: PrevisScene, cas: Float, vyber: Vyber?, onVyber: (Vyber?) -> Unit) {
    val r = s.sada.rozsah
    val sirkaM = r.xDo - r.xOd
    val vyskaM = r.yDo - r.yOd
    val scena by rememberUpdatedState(s)
    val vybrano by rememberUpdatedState(vyber)
    val dosah = with(LocalDensity.current) { 28.dp.toPx() }
    val slop = with(LocalDensity.current) { 8.dp.toPx() }
    val tm = rememberTextMeasurer()
    val tvare = remember(s.postavy.map { it.nahled }) { s.postavy.map { it.nahled.jakoBitmap()?.asImageBitmap() } }
    val objekty = remember(s.sada, s.kusy, s.postavy, s.kamera) { s.objekty() }
    val casPostav = remember(s) { PrevisCas(s) }

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(sirkaM / vyskaM)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            .pointerInput(s.sada) {
                val m = size.width / sirkaM
                fun naMetry(o: Offset) = (r.xOd + o.x / m) to (r.yDo - o.y / m)
                fun naObraz(x: Float, y: Float) = Offset((x - r.xOd) * m, (r.yDo - y) * m)
                awaitEachGesture {
                    val dolu = awaitFirstDown(requireUnconsumed = false)
                    val sc = scena
                    val kandidati = buildList {
                        add(Uchyt.Kamera to naObraz(sc.kamera.x, sc.kamera.y))
                        sc.postavy.forEachIndexed { i, p ->
                            if (p.hybeSe) add(Uchyt.Cil(i) to naObraz(p.cilX, p.cilY))
                            add(Uchyt.Start(i) to naObraz(p.startX, p.startY))
                        }
                    }
                    val blizko = kandidati.minByOrNull { (it.second - dolu.position).getDistance() }
                        ?.takeIf { (it.second - dolu.position).getDistance() <= dosah }?.first
                    val (mx, my) = naMetry(dolu.position)

                    val vybranyKus = (vybrano as? Vyber.Kus)?.let { v -> sc.kusy.firstOrNull { it.id == v.id } }
                        ?.takeIf { obsahuje(it, mx, my) }
                    val uchyt: Uchyt? = blizko ?: vybranyKus?.let { Uchyt.Kus(it.id, mx - it.x, my - it.y) }
                    if (uchyt != null) {
                        dolu.consume()
                        vm.previsZacniUpravu()
                        onVyber(when (uchyt) {
                            is Uchyt.Start -> Vyber.Postava(uchyt.i)
                            is Uchyt.Cil -> Vyber.Postava(uchyt.i)
                            Uchyt.Kamera -> Vyber.Kamera
                            is Uchyt.Kus -> Vyber.Kus(uchyt.id)
                        })
                        drag(dolu.id) { zmena ->
                            zmena.consume()
                            val (x, y) = naMetry(zmena.position)
                            val xx = (x * 10).roundToInt() / 10f
                            val yy = (y * 10).roundToInt() / 10f
                            when (uchyt) {
                                is Uchyt.Start -> vm.posunPrevisStart(uchyt.i, xx, yy)
                                is Uchyt.Cil -> vm.posunPrevisCil(uchyt.i, xx, yy)
                                Uchyt.Kamera -> vm.posunPrevisKameru(xx, yy)
                                is Uchyt.Kus -> vm.posunPrevisKus(uchyt.id, ((x - uchyt.dx) * 10).roundToInt() / 10f, ((y - uchyt.dy) * 10).roundToInt() / 10f)
                            }
                        }
                        return@awaitEachGesture
                    }

                    var posun = 0f
                    while (true) {
                        val ev = awaitPointerEvent()
                        val z = ev.changes.firstOrNull { it.id == dolu.id } ?: break
                        posun = max(posun, (z.position - dolu.position).getDistance())
                        if (!z.pressed) {
                            if (posun < slop && !z.isConsumed) {
                                val kus = sc.kusy.lastOrNull { obsahuje(it, mx, my) }
                                onVyber(kus?.let { Vyber.Kus(it.id) })
                            }
                            break
                        }
                        if (posun > slop) break
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val m = size.width / sirkaM
            fun b(x: Float, y: Float) = Offset((x - r.xOd) * m, (r.yDo - y) * m)

            var gx = kotlin.math.ceil(r.xOd)
            while (gx <= r.xDo) { drawLine(Outline1.copy(alpha = 0.3f), b(gx, r.yOd), b(gx, r.yDo), 1f); gx += 1f }
            var gy = kotlin.math.ceil(r.yOd)
            while (gy <= r.yDo) { drawLine(Outline1.copy(alpha = 0.3f), b(r.xOd, gy), b(r.xDo, gy), 1f); gy += 1f }

            for (k in objekty) {
                if (k.konstrukce && k.nazevEn != "wall") continue
                if (k.nazevEn == "tree") { drawCircle(TextLow.copy(alpha = 0.5f), max(k.sx / 2, 0.12f) * m, b(k.x, k.y)); continue }
                val vybrany = (vyber as? Vyber.Kus)?.id == k.id
                kresliKus(k, m, ::b, vybrany)
            }
            for (k in objekty) {
                if (k.konstrukce || k.nazevEn == "tree") continue
                if (k.sx * m < 8f * density && k.sy * m < 8f * density) continue
                stitek(tm, k.nazev, b(k.x, k.y), TextLow, maly = true)
            }

            kresliKameru(s, ::b, vyber == Vyber.Kamera, tm)

            s.postavy.forEachIndexed { i, p ->
                val c = barvaPostavy(i)
                val a = b(p.startX, p.startY)
                if (p.hybeSe) {
                    val z = b(p.cilX, p.cilY)
                    val u = density * 0.75f
                    drawLine(c.copy(alpha = 0.85f), a, z, 4f * u,
                        pathEffect = if (p.akce == PrevisAkce.BEZI) PathEffect.dashPathEffect(floatArrayOf(9f * density, 4f * density)) else null)
                    val d = (z - a).getDistance()
                    var kde = 44f * u
                    while (kde < d - 24f * u) { sipka(a, a + (z - a) * (kde / d), c, 10f * u); kde += max(m, 40f * u) }
                    drawCircle(c, 11f * u, z, style = Stroke(4f * u))
                    val dojde = casPostav.dojde(i)
                    val delka = (s.snimku - 1) / PrevisScene.FPS.toFloat()
                    stitek(tm, "%.1f s".format(dojde), z + Offset(0f, 26f * u), if (dojde > delka + 0.05f) Amber else c, maly = true)
                }
                val st = casPostav.postava(i, cas)
                if (cas > 0.01f && p.hybeSe) drawCircle(c.copy(alpha = 0.45f), 7f * density, b(st.x, st.y))
                avatar(a, c, tvare.getOrNull(i), p.vyska, (vyber as? Vyber.Postava)?.i == i, casPostav.postava(i, 0f).smer)
                stitek(tm, jmenoPostavy(s, i), a + Offset(0f, 34f * density), c)
            }
        }
    }
}

private fun obsahuje(k: PrevisKus, x: Float, y: Float): Boolean {
    val a = Math.toRadians(-k.rot.toDouble())
    val dx = x - k.x; val dy = y - k.y
    val lx = (dx * cos(a) - dy * sin(a)).toFloat()
    val ly = (dx * sin(a) + dy * cos(a)).toFloat()
    return kotlin.math.abs(lx) <= max(k.sx / 2, 0.25f) && kotlin.math.abs(ly) <= max(k.sy / 2, 0.25f)
}

private fun DrawScope.kresliKus(k: PrevisKus, m: Float, b: (Float, Float) -> Offset, vybrany: Boolean) {
    val u = density
    val stred = b(k.x, k.y)
    val wpx = k.sx * m; val hpx = k.sy * m
    rotate(-k.rot, stred) {
        if (k.nazevEn == "wall") {
            drawRect(TextLow.copy(alpha = 0.85f), Offset(stred.x - wpx / 2, stred.y - hpx / 2), Size(wpx, hpx))
        } else if (k.tvar == cz.promptlab.h3video.data.PrevisTvar.KVADR) {
            drawRoundRect(TextLow.copy(alpha = 0.22f), Offset(stred.x - wpx / 2, stred.y - hpx / 2), Size(wpx, hpx), CornerRadius(2.5f * u))
            drawRoundRect(if (vybrany) Color.White else TextLow, Offset(stred.x - wpx / 2, stred.y - hpx / 2), Size(wpx, hpx),
                CornerRadius(2.5f * u), style = Stroke(if (vybrany) 1.6f * u else 0.8f * u))
        } else {
            drawCircle(TextLow.copy(alpha = 0.22f), wpx / 2, stred)
            drawCircle(if (vybrany) Color.White else TextLow, wpx / 2, stred, style = Stroke(if (vybrany) 1.6f * u else 0.8f * u))
        }
    }
}

private fun DrawScope.kresliKameru(s: PrevisScene, b: (Float, Float) -> Offset, vybrana: Boolean, tm: TextMeasurer) {
    val cas = PrevisCas(s)
    val k0 = cas.kamera(0f)
    val delka = (s.snimku - 1) / PrevisScene.FPS.toFloat()
    val k1 = cas.kamera(delka)
    val pol = atan(PrevisKamera.senzorSirka(s.naVysku) / 2f / s.kamera.ohnisko)
    fun vysek(k: PrevisCas.StavKamery, alfa: Float) {
        val smer = kotlin.math.atan2(k.ty - k.y, k.tx - k.x)
        val dosah = hypot(k.tx - k.x, k.ty - k.y) + 2f
        val o = b(k.x, k.y)
        val l = b(k.x + dosah * cos(smer - pol), k.y + dosah * sin(smer - pol))
        val p = b(k.x + dosah * cos(smer + pol), k.y + dosah * sin(smer + pol))
        val path = Path().apply { moveTo(o.x, o.y); lineTo(l.x, l.y); lineTo(p.x, p.y); close() }
        drawPath(path, Violet.copy(alpha = 0.14f * alfa))
        drawLine(Violet.copy(alpha = 0.6f * alfa), o, l, 0.8f * density)
        drawLine(Violet.copy(alpha = 0.6f * alfa), o, p, 0.8f * density)
    }
    vysek(k0, 1f)
    val pohne = hypot(k1.x - k0.x, k1.y - k0.y) > 0.1f
    if (pohne) {
        vysek(k1, 0.5f)
        drawLine(Violet.copy(alpha = 0.8f), b(k0.x, k0.y), b(k1.x, k1.y), 2f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * density, 3f * density)))
        sipka(b(k0.x, k0.y), b(k1.x, k1.y), Violet, 10f * density)
        ikonaKamery(b(k1.x, k1.y), kotlin.math.atan2(k1.ty - k1.y, k1.tx - k1.x), obrys = true, vybrana = false)
    }

    val u = density * 0.75f
    val c = b(k0.tx, k0.ty)
    drawCircle(Violet, 9f * u, c, style = Stroke(2.5f * u))
    drawLine(Violet, c - Offset(14f * u, 0f), c + Offset(14f * u, 0f), 2f * u)
    drawLine(Violet, c - Offset(0f, 14f * u), c + Offset(0f, 14f * u), 2f * u)
    ikonaKamery(b(k0.x, k0.y), kotlin.math.atan2(k0.ty - k0.y, k0.tx - k0.x), obrys = false, vybrana = vybrana)
    stitek(tm, "${s.kamera.ohnisko} mm · ${"%.1f".format(k0.z)} m", b(k0.x, k0.y) + Offset(0f, 34f * u), Violet, maly = true)
}

private fun DrawScope.ikonaKamery(stred: Offset, smer: Float, obrys: Boolean, vybrana: Boolean) {
    val uhel = Math.toDegrees(-smer.toDouble()).toFloat()
    val u = density * 0.75f
    rotate(uhel, stred) {
        val telo = Rect(stred.x - 22f * u, stred.y - 14f * u, stred.x + 8f * u, stred.y + 14f * u)
        val objektiv = Path().apply {
            moveTo(stred.x + 8f * u, stred.y - 7f * u); lineTo(stred.x + 22f * u, stred.y - 14f * u)
            lineTo(stred.x + 22f * u, stred.y + 14f * u); lineTo(stred.x + 8f * u, stred.y + 7f * u); close()
        }
        if (obrys) {
            drawRoundRect(Violet.copy(alpha = 0.7f), telo.topLeft, telo.size, CornerRadius(5f),
                style = Stroke(1.2f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * density, 2.5f * density))))
            drawPath(objektiv, Violet.copy(alpha = 0.7f), style = Stroke(1.2f * density))
        } else {
            if (vybrana) drawCircle(Color.White, 34f * u, stred, style = Stroke(3f * u))
            drawRoundRect(Violet, telo.topLeft, telo.size, CornerRadius(5f))
            drawPath(objektiv, Violet)
            drawCircle(Color.White.copy(alpha = 0.85f), 5f * u, Offset(stred.x - 7f * u, stred.y))
        }
    }
}

private fun DrawScope.avatar(stred: Offset, c: Color, tvar: ImageBitmap?, vyska: PrevisVyska, vybrana: Boolean, smerStupne: Float) {
    val u = density * 0.75f
    val rad = (if (vyska == PrevisVyska.DITE) 21f else 26f) * u
    val a = Math.toRadians(smerStupne.toDouble())
    val nos = Offset(cos(a).toFloat(), (-sin(a)).toFloat())
    val spicka = stred + nos * (rad + 15f * u)
    val kolmo = Offset(-nos.y, nos.x)
    drawPath(Path().apply {
        moveTo(spicka.x, spicka.y)
        val z1 = stred + nos * (rad - 2f * u) + kolmo * 10f * u
        val z2 = stred + nos * (rad - 2f * u) - kolmo * 10f * u
        lineTo(z1.x, z1.y); lineTo(z2.x, z2.y); close()
    }, c)
    if (vybrana) drawCircle(Color.White, rad + 9f * u, stred, style = Stroke(3f * u))
    drawCircle(Color(0xFF22262B), rad, stred)
    if (tvar != null) {
        val kruh = Path().apply { addOval(Rect(stred, rad - 3f * u)) }
        clipPath(kruh) {
            val strana = (rad * 2).roundToInt()
            drawImage(tvar, srcOffset = IntOffset.Zero, srcSize = IntSize(tvar.width, tvar.height),
                dstOffset = IntOffset((stred.x - rad).roundToInt(), (stred.y - rad).roundToInt()), dstSize = IntSize(strana, strana))
        }
    } else {
        drawCircle(c.copy(alpha = 0.35f), rad - 3f * u, stred)
    }
    drawCircle(c, rad, stred, style = Stroke(4f * u))
}

private fun DrawScope.stitek(tm: TextMeasurer, text: String, kde: Offset, c: Color, maly: Boolean = false, nad: Boolean = false) {
    val styl = TextStyle(fontSize = if (maly) 10.sp else 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    val l = tm.measure(text, styl)
    val px = 6.dp.toPx(); val py = 2.dp.toPx()
    val w = l.size.width + 2 * px
    val h = l.size.height + 2 * py
    val x = (kde.x - w / 2).coerceIn(0f, max(0f, size.width - w))
    val y = (if (nad) kde.y - h - py * 2 else kde.y - h / 2).coerceIn(0f, max(0f, size.height - h))
    drawRoundRect(c.copy(alpha = if (maly) 0.55f else 0.85f), Offset(x, y), Size(w, h), CornerRadius(h / 2))
    drawText(l, topLeft = Offset(x + px, y + py))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Inspektor(vm: MainViewModel, s: PrevisScene, vyber: Vyber?, onKnihovna: (Int) -> Unit, onZrusit: () -> Unit) {
    when (vyber) {
        is Vyber.Postava -> InspektorPostavy(vm, s, vyber.i, onKnihovna, onZrusit)
        is Vyber.Kus -> {
            val k = s.kusy.firstOrNull { it.id == vyber.id } ?: return
            SectionCard(title = k.nazev) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { vm.otocPrevisKus(k.id, 15f) }) { Icon(Icons.Default.RotateLeft, t("Otočit doleva"), tint = TextHi) }
                    IconButton(onClick = { vm.otocPrevisKus(k.id, -15f) }) { Icon(Icons.Default.RotateRight, t("Otočit doprava"), tint = TextHi) }
                    OutlineButton(t("Odebrat"), color = Rose) { vm.smazPrevisKus(k.id); onZrusit() }
                }
            }
        }
        else -> InspektorKamery(vm, s)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InspektorPostavy(vm: MainViewModel, s: PrevisScene, i: Int, onKnihovna: (Int) -> Unit, onZrusit: () -> Unit) {
    val p = s.postavy.getOrNull(i) ?: return
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val vyberFotky = rememberLauncherForActivityResult(VyberMedii()) { vm.pickPrevisFotka(i, it) }
    SectionCard(title = jmenoPostavy(s, i)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(Surface2)
                        .border(3.dp, barvaPostavy(i), CircleShape).clickable { onKnihovna(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    val n = p.nahled.jakoBitmap()
                    if (n != null) Image(n.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Default.PersonAdd, t("Knihovna postav"), tint = TextMid)
                }
                Box(Modifier.weight(1f))
                IconButton(onClick = { vyberFotky.launch(imageOnly) }) { Icon(Icons.Default.AddPhotoAlternate, t("Vybrat fotku"), tint = TextMid) }
                IconButton(onClick = { vm.odeberPrevisPostavu(i); onZrusit() }) { Icon(Icons.Default.Delete, t("Odebrat postavu"), tint = Rose) }
            }
            Popisek(t("Akce"))
            PillRow(PrevisAkce.entries.toList(), if (p.hybeSe || !p.akce.hybeSe) p.akce else PrevisAkce.STOJI, { it.title }, { vm.setPrevisAkce(i, it) })
            Popisek(t("Výška"))
            PillRow(PrevisVyska.entries.toList(), p.vyska, { it.title }, { vm.setPrevisVyska(i, it) })
            Popisek(t("Dívá se"))
            val moznosti = listOf(-1) + s.postavy.indices.filter { it != i }
            PillRow(moznosti, p.divaSe.takeIf { it in moznosti } ?: -1, { if (it < 0) t("Do kamery") else jmenoPostavy(s, it) }, { vm.setPrevisDivaSe(i, it) })
        }
    }
}

@Composable
private fun InspektorKamery(vm: MainViewModel, s: PrevisScene) {
    val k = s.kamera
    SectionCard(title = t("Nastavení kamery")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Popisek(t("Velikost záběru"))
            val zabery = PrevisZaber.entries.filter { it != PrevisZaber.PRES_RAMENO || s.postavy.size >= 2 }
            PillRow(zabery, k.zaber, { it.title }, { vm.setPrevisZaber(it) })
            if (s.postavy.size > 1) {
                Popisek(t("Na koho"))
                val komu = (if (k.zaber == PrevisZaber.PRES_RAMENO) emptyList() else listOf(-1)) + s.postavy.indices
                PillRow(komu, if (k.na in s.postavy.indices) k.na else -1, { if (it < 0) t("Všichni") else jmenoPostavy(s, it) }, { vm.setPrevisNa(it) })
            }
            Popisek(t("Pohyb"))
            PillRow(PrevisPohyb.entries.toList(), k.pohyb, { it.title }, { vm.setPrevisPohyb(it) })
            if (k.pohyb.sMirou) {
                val jizda = k.pohyb == PrevisPohyb.JIZDA
                LabeledSlider(
                    label = t("O kolik"),
                    value = if (jizda) (if (k.mira < 0) "← " else "→ ") + "%.1f m".format(kotlin.math.abs(k.mira) * 3f)
                    else "%.0f %%".format(k.mira * 100),
                    position = k.mira,
                    range = if (jizda) -1f..1f else 0.1f..1f,
                    onChange = { vm.setPrevisMira((it * 20).roundToInt() / 20f) },
                )
            }
            Popisek(t("Objektiv"))
            PillRow(PrevisKamera.OBJEKTIVY, k.ohnisko, { "$it mm" }, { vm.setPrevisObjektiv(it) })
            Popisek(t("Výška kamery"))
            PillRow(PrevisVyskaKamery.entries.toList(), k.vyska, { it.title }, { vm.setPrevisVyskaKamery(it) })
        }
    }
}

@Composable
private fun Popisek(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = TextLow)
}
