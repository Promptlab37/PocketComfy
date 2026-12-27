package cz.promptlab.h3video.asistent

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.comfy.UlohyPocitace.Vystup
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.DarkTextField
import cz.promptlab.h3video.ui.DetailVystupuPc
import cz.promptlab.h3video.ui.GradientButton
import cz.promptlab.h3video.ui.MaskEditor
import cz.promptlab.h3video.ui.NahledPc
import cz.promptlab.h3video.ui.OutlineButton
import cz.promptlab.h3video.ui.VyberViceMedii
import cz.promptlab.h3video.ui.theme.AccentBrush
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.JetBrainsMono
import cz.promptlab.h3video.ui.theme.NaAkcentu
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun vystup(s: AsSoubor): Vystup = Vystup(
    s.soubor, s.podslozka, s.typ,
    when {
        s.jeObrazek -> "obrazek"
        s.jeVideo -> "video"
        s.jeZvuk -> "zvuk"
        s.druh == "model" || s.druh == "3d" -> "3d"
        else -> s.druh
    },
)

@Composable
fun AsistentScreen(hlavni: MainViewModel, vm: AsistentViewModel, onClose: () -> Unit) {
    val zakazka by vm.zakazka.collectAsStateWithLifecycle()
    var nastaveni by rememberSaveable { mutableStateOf(false) }
    var detail by remember { mutableStateOf<Vystup?>(null) }

    var podMasku by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(Unit) { vm.naObrazovce() }
    DisposableEffect(Unit) { onDispose { vm.zObrazovky() } }

    LaunchedEffect(zakazka?.vstup?.krok, zakazka?.stav) { if (zakazka?.stav != "CEKA_NA_VSTUP") podMasku = null }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (zakazka != null) vm.zpetNaZadani() else onClose() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (zakazka != null) t("Zpět na zadání") else t("Zavřít Asistenta"), tint = TextHi)
            }
            Icon(Icons.Default.AutoAwesome, null, Modifier.size(20.dp), tint = Violet)
            Spacer(Modifier.width(8.dp))
            Text(t("Asistent"), style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = TextHi,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { nastaveni = true }) {
                Icon(Icons.Default.Tune, contentDescription = t("Nastavení Asistenta"), tint = TextMid)
            }
        }
        val z = zakazka
        if (z == null) Zadani(hlavni, vm, onDetail = { detail = it })
        else Zakazka(hlavni, vm, z, onDetail = { detail = it }, onMaska = { podMasku = it }, onClose = onClose)
    }
    if (nastaveni) NastaveniAsistenta(vm) { nastaveni = false }
    podMasku?.let { fotka ->
        MaskEditor(
            bitmap = fotka, onDone = { maska -> podMasku = null; vm.posliMasku(maska) }, onClose = { podMasku = null },
            titulek = zakazka?.vstup?.otazka?.takeIf { it.isNotBlank() } ?: t("Začmárej místo, které se má změnit"),
            podtitulek = "", vyzva = t("Nejdřív začmárej místo na fotce"),
        )
    }
    detail?.let { v -> DetailVystupuPc(hlavni, v, onZavrit = { detail = null }, onSmazat = null) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Zadani(hlavni: MainViewModel, vm: AsistentViewModel, onDetail: (Vystup) -> Unit) {
    val text by vm.text.collectAsStateWithLifecycle()
    val prilohy by vm.prilohy.collectAsStateWithLifecycle()
    val odesilam by vm.odesilam.collectAsStateWithLifecycle()
    val hlaska by vm.hlaska.collectAsStateWithLifecycle()
    val stav by vm.stav.collectAsStateWithLifecycle()
    val zjisten by vm.stavZjisten.collectAsStateWithLifecycle()
    val seznam by vm.seznam.collectAsStateWithLifecycle()
    val navazuje by vm.navazuje.collectAsStateWithLifecycle()
    val (naslouchani, prepniDiktat) = rememberNaslouchani(vm.ucho)
    val vyber = rememberLauncherForActivityResult(VyberViceMedii(AsistentViewModel.MAX_PRILOH)) { uris -> vm.pridejSoubory(uris) }
    val vyberZvuku = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> vm.pridejSoubory(uris) }
    var dialogPrilohy by remember { mutableStateOf<String?>(null) }
    val nejdePocitac = if (zjisten) AsistentKlient.procNejde(stav) else null
    val chybiClaude = zjisten && stav?.umi == true && stav?.claude == false

    val procNe = remember(text, prilohy, odesilam, stav, zjisten) { vm.procNejdeOdeslat() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (chybiClaude) {

            stav?.let { PripojeniClauda(vm, it) }
        } else if (nejdePocitac != null) {
            Upozorneni(nejdePocitac, Amber) { TextButton(onClick = { vm.obnovStav() }) { Text(t("Zkusit znovu"), color = TextHi) } }
        } else if (stav?.hrajeSe == true) {
            Upozorneni(t("Na počítači se právě hraje. Plán vznikne hned, práce na grafice počká, až hra skončí."), Cyan)
        }
        Text(if (navazuje != null) t("Co mám na výsledku změnit?") else t("Co mám vytvořit?"),
            style = MaterialTheme.typography.headlineSmall, color = TextHi, fontWeight = FontWeight.SemiBold)
        if (navazuje != null) {
            val puvodni = seznam.firstOrNull { it.id == navazuje }
            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Surface2).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Upravuji: %s").format(puvodni?.shrnuti?.ifBlank { puvodni.text } ?: t("předchozí výsledek")),
                    color = TextMid, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { vm.zrusNavazani() }) { Icon(Icons.Default.Close, contentDescription = t("Zrušit navázání, začít nové zadání"), tint = TextMid) }
            }
        } else {
            Text(t("Napiš nebo nadiktuj to vlastními slovy. Můžeš přiložit fotky, video nebo zvuk. Claude na počítači sestaví plán a počítač ho provede."),
                color = TextMid, style = MaterialTheme.typography.bodyMedium)
        }

        DarkTextField(

            value = text, onValueChange = { vm.napsano(it) },
            placeholder = if (naslouchani.bezi) t("Poslouchám…") else t("Například: z téhle fotky udělej krátké video, jak se otočí a zamává"),
            minHeight = 120.dp, rostouci = true, diktat = false, oblibena = false,
            onClear = { vm.napsano("") },
        )

        if (prilohy.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                prilohy.forEachIndexed { i, p ->
                    NahledPrilohy(p, i + 1, onZnovu = { vm.nahrajZnovu(p.klic) }, onOdebrat = { vm.odeberPrilohu(p.klic) }, onOtevrit = { dialogPrilohy = p.klic })
                }
            }
            prilohy.firstOrNull { it.chyba != null }?.let { Text(it.chyba!!, color = Danger, style = MaterialTheme.typography.bodySmall) }
                ?: Text(if (prilohy.size > 1) t("Ťukni na přílohu a řekni, k čemu je, nebo změň pořadí.") else t("Ťukni na přílohu a řekni, k čemu je."),
                    color = TextLow, style = MaterialTheme.typography.bodySmall)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Mikrofon(naslouchani.bezi, naslouchani.hlasitost) {
                prepniDiktat(text, vm.slovaProDiktat()) { vm.nastavText(it) }
            }
            Text(if (naslouchani.bezi) t("Poslouchám. Ťukni znovu, až domluvíš.") else t("Ťukni a mluv"),
                color = if (naslouchani.bezi) Cyan else TextMid, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        naslouchani.hlaska?.let { Text(it, color = Amber, style = MaterialTheme.typography.bodySmall) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(t("Fotky"), icon = { Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp), tint = TextMid) }) {
                naslouchani.hlaska = null
                vyber.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            OutlineButton(t("Video"), icon = { Icon(Icons.Default.Movie, null, Modifier.size(18.dp), tint = TextMid) }) {
                naslouchani.hlaska = null
                vyber.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }
            OutlineButton(t("Zvuk"), icon = { Icon(Icons.Default.MusicNote, null, Modifier.size(18.dp), tint = TextMid) }) {
                naslouchani.hlaska = null
                vyberZvuku.launch("audio/*")
            }
        }

        if (text.isBlank() && navazuje == null && !naslouchani.bezi) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(t("Obrázek lišky ve sněhu, na výšku"), t("Krátké video východu slunce nad horami"), t("Veselá písnička o pondělí")).forEach { p ->
                    Box(Modifier.clip(RoundedCornerShape(50)).border(1.dp, Outline1, RoundedCornerShape(50)).clickable { vm.nastavText(p) }
                        .padding(horizontal = 14.dp, vertical = 9.dp)) { Text(p, color = TextMid, style = MaterialTheme.typography.bodySmall) }
                }
            }
            CoVsechnoUmim { vm.nastavText(it) }
        }

        hlaska?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodyMedium) }
        GradientButton(
            text = if (odesilam) t("Odesílám…") else if (navazuje != null) t("Upravit výsledek") else t("Vytvořit"),
            enabled = procNe == null,
            icon = { Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp), tint = if (procNe == null) NaAkcentu else TextLow) },

        ) { vm.odesli() }

        if (procNe != null && procNe != nejdePocitac) {
            Text(procNe, color = TextMid, style = MaterialTheme.typography.bodySmall)
        }
        Text(t("Zadání, přiložené fotky a jména z tvé knihovny jdou ke Claudovi do cloudu. Obrázky, videa a zvuk vznikají na tvém počítači."),
            color = TextLow, style = MaterialTheme.typography.bodySmall)
        dialogPrilohy?.let { klic ->
            val i = prilohy.indexOfFirst { it.klic == klic }
            if (i < 0) dialogPrilohy = null else DialogPrilohy(prilohy[i], i + 1, prilohy.size, vm) { dialogPrilohy = null }
        }

        if (seznam.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(t("Zakázky"), style = MaterialTheme.typography.titleMedium, color = TextHi, fontWeight = FontWeight.SemiBold)
            seznam.take(30).forEach { s -> RadekZakazky(hlavni, s, onOtevrit = { vm.otevri(s.id) }, onSkryt = { vm.skryj(s.id) }, onDetail = onDetail) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Dvojice(vedlejsi: @Composable () -> Unit, hlavni: @Composable (Modifier) -> Unit) {
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { hlavni(Modifier.fillMaxWidth()); vedlejsi() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            vedlejsi(); hlavni(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Upozorneni(text: String, barva: Color, akce: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(barva.copy(alpha = 0.14f)).border(1.dp, barva.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
        .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = TextHi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        akce?.invoke()
    }
}

@Composable
private fun Mikrofon(bezi: Boolean, hlasitost: Float, maly: Boolean = false, popis: String? = null, onClick: () -> Unit) {
    val sila by animateFloatAsState(if (bezi) 0.25f + hlasitost * 0.75f else 0f, tween(120), label = "hlasitost")
    val pulz by rememberInfiniteTransition(label = "pulz").animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "pulz")
    val akcent = Cyan
    Box(Modifier.size(if (maly) 60.dp else 72.dp).semantics { contentDescription = popis ?: if (bezi) t("Ukončit diktování") else t("Diktovat zadání") }
        .clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            if (bezi) {
                drawCircle(akcent.copy(alpha = 0.22f * (1f - pulz)), radius = r * (0.72f + 0.28f * pulz))
                drawCircle(akcent.copy(alpha = 0.30f), radius = r * (0.70f + 0.30f * sila))
            }
        }
        Box(Modifier.size(if (maly) 44.dp else 52.dp).clip(CircleShape).background(if (bezi) Brush2(akcent) else AccentBrush), contentAlignment = Alignment.Center) {
            Icon(if (bezi) Icons.Default.Stop else Icons.Default.Mic, null, Modifier.size(26.dp), tint = NaAkcentu)
        }
    }
}

private fun Brush2(c: Color) = androidx.compose.ui.graphics.Brush.linearGradient(listOf(c, c))

@Composable
private fun NahledPrilohy(p: AsPriloha, poradi: Int, onZnovu: () -> Unit, onOdebrat: () -> Unit, onOtevrit: () -> Unit) {
    val obr = remember(p.nahled) {
        p.nahled?.let { f -> runCatching { BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = if (p.druh == "image") 4 else 1 })?.asImageBitmap() }.getOrNull() }
    }
    val popis = when (p.druh) {
        "video" -> t("Přiložené video %d").format(poradi)
        "audio" -> t("Přiložený zvuk %d").format(poradi)
        else -> t("Přiložená fotka %d").format(poradi)
    }
    Box(Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(Surface2).clickable(onClickLabel = t("Role a pořadí přílohy"), onClick = onOtevrit)) {
        if (obr != null) Image(obr, popis, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Column(Modifier.fillMaxSize().semantics { contentDescription = popis }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(if (p.druh == "audio") Icons.Default.MusicNote else Icons.Default.Movie, null, Modifier.size(26.dp), tint = Cyan)
            if (p.nazev.isNotBlank()) Text(p.nazev, color = TextMid, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (p.druh == "video" && obr != null) Icon(Icons.Default.Movie, null, Modifier.align(Alignment.Center).size(26.dp), tint = Color.White.copy(alpha = 0.85f))

        if (p.role.isNotBlank()) Text(t(p.role), Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Violet.copy(alpha = 0.85f)).padding(horizontal = 6.dp),
            color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        when {
            p.chyba != null -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(onClick = onZnovu), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Refresh, contentDescription = t("Nahrát přílohu znovu"), tint = Danger)
            }
            p.nahrava -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(22.dp), color = TextHi, strokeWidth = 2.dp)
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)).clickable(onClick = onOdebrat),
            contentAlignment = Alignment.Center) { Icon(Icons.Default.Close, contentDescription = t("Odebrat přílohu %d").format(poradi), Modifier.size(15.dp), tint = Color.White) }
        Text("$poradi", Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp),
            color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun RadekZakazky(hlavni: MainViewModel, s: AsSouhrn, onOtevrit: () -> Unit, onSkryt: () -> Unit, onDetail: (Vystup) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1).clickable(onClick = onOtevrit).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val prvni = s.vysledek.firstOrNull()
        if (prvni != null) MalyNahled(hlavni, prvni, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)), maxStrana = 200)
        else Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(Surface2), contentAlignment = Alignment.Center) {
            if (s.ziva) CircularProgressIndicator(Modifier.size(20.dp), color = Cyan, strokeWidth = 2.dp)
            else Icon(Icons.Default.AutoAwesome, null, Modifier.size(22.dp), tint = TextLow)
        }
        Column(Modifier.weight(1f)) {
            Text(s.shrnuti.ifBlank { s.text }, color = TextHi, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(stavSeznamu(s), casSlovy(s.zalozeno)).filter { it.isNotBlank() }.joinToString(" · "),
                color = barvaStavu(s.stav), style = MaterialTheme.typography.bodySmall)
        }
        if (!s.ziva) IconButton(onClick = onSkryt) { Icon(Icons.Default.Close, contentDescription = t("Odebrat zakázku ze seznamu"), tint = TextLow) }
    }
}

private fun stavSeznamu(s: AsSouhrn): String = when (s.stav) {
    "HOTOVO" -> t("hotovo")
    "CHYBA" -> t("nepovedlo se")
    "ZRUSENO" -> t("zastaveno")
    "OTAZKA" -> t("čeká na tvou odpověď")
    "CEKA_SCHVALENI" -> t("čeká na potvrzení")
    "CEKA_NA_VSTUP" -> t("čeká na tvůj vstup")
    "CEKA_NA_CLAUDA" -> t("čeká na Clauda")
    "BEZI", "KONTROLA", "CEKA_NA_GRAFIKU" -> if (s.kroku > 0) t("běží, krok %d z %d").format((s.hotovych + 1).coerceAtMost(s.kroku), s.kroku) else t("běží")
    else -> t("plánuje se")
}

private fun barvaStavu(stav: String): Color = when (stav) {
    "HOTOVO" -> Ok
    "CHYBA" -> Danger
    "ZRUSENO" -> TextLow
    "OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_VSTUP" -> Amber
    else -> Cyan
}

private fun casSlovy(unixS: Double): String {
    if (unixS <= 0) return ""
    val ms = (unixS * 1000).toLong()
    val stari = System.currentTimeMillis() - ms
    return when {
        stari < 60_000 -> t("právě teď")
        stari < 3_600_000 -> t("před %d min").format(stari / 60_000)
        stari < 24 * 3_600_000L -> SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(ms))
        else -> SimpleDateFormat("d. M. H:mm", Locale.getDefault()).format(Date(ms))
    }
}

@Composable
private fun Zakazka(
    hlavni: MainViewModel, vm: AsistentViewModel, z: AsZakazka, onDetail: (Vystup) -> Unit,
    onMaska: (android.graphics.Bitmap) -> Unit, onClose: () -> Unit,
) {
    val pripojeno by vm.pripojeno.collectAsStateWithLifecycle()
    val hlaska by vm.hlaska.collectAsStateWithLifecycle()
    val mluvi by vm.mluvi.collectAsStateWithLifecycle()
    val posilam by vm.posilam.collectAsStateWithLifecycle()
    var podrobne by rememberSaveable(z.id) { mutableStateOf(false) }
    var potvrditStop by remember { mutableStateOf(false) }
    var jakVzniklo by rememberSaveable(z.id) { mutableStateOf(false) }
    var zmena by rememberSaveable(z.id, z.verze) { mutableStateOf(false) }

    LaunchedEffect(z.id, z.stav, z.verze, z.otazkyVerze, z.vstup?.krok) { vm.promluvKeStavu() }

    Column(Modifier.fillMaxSize()) {

        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) { KdoPracuje(hlavni, z, onDetail) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!pripojeno && z.bezi) Upozorneni(t("Navazuji spojení s počítačem. Práce na počítači běží dál."), Amber)
            hlaska?.let { h ->
                Upozorneni(h, Danger) { if (!pripojeno) TextButton(onClick = { vm.nactiZnovu() }) { Text(t("Zkusit znovu"), color = TextHi) } }
            }

            when {
                z.stav == "HOTOVO" -> Vysledek(hlavni, vm, z, onDetail, onClose)
                z.stav == "CHYBA" || z.stav == "ZRUSENO" -> Konec(hlavni, vm, z, onClose)
                z.stav == "OTAZKA" && z.otazky.isNotEmpty() -> Otazky(vm, z, mluvi)
                z.stav == "CEKA_NA_VSTUP" -> z.vstup?.let { v -> VstupOdCloveka(vm, z, v, onMaska) }
                z.stav == "CEKA_SCHVALENI" && z.zvolil.isNotEmpty() -> Rozhodnuti(z)
            }

            var cele by rememberSaveable(z.id) { mutableStateOf(false) }
            if (z.text.isNotBlank()) {
                Text("„" + z.text + "“", color = TextMid, style = MaterialTheme.typography.bodyMedium, maxLines = if (cele) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { cele = !cele })
            }

            val maPostup = z.kroky.isNotEmpty() || z.zaznam.isNotEmpty()
            if (z.hotova && maPostup) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1).clickable { jakVzniklo = !jakVzniklo }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Jak to vzniklo"), color = TextHi, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(if (jakVzniklo) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (jakVzniklo) t("Sbalit") else t("Rozbalit"), tint = TextMid)
                }
            }
            if (!z.hotova || jakVzniklo) {
                if (maPostup) Prepinac(podrobne) { podrobne = it }
                if (podrobne) Podrobne(z)
                else Plan(hlavni, z, onDetail)
            }
            Spacer(Modifier.height(8.dp))
        }

        when {
            z.stav == "CEKA_SCHVALENI" -> Column(Modifier.fillMaxWidth().background(Surface1).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (zmena) ZmenaPlanu(vm) { zmena = false }
                else {
                    Text(z.odhadS?.let { t("Zabere to %s. Spustit?").format(AsTexty.doba(it)) } ?: t("Dobu předem odhadnout nejde. Spustit?"),
                        color = TextHi, style = MaterialTheme.typography.bodyLarge)
                    GradientButton(if (posilam) t("Posílám…") else t("Spustit"), enabled = !posilam) { vm.schval() }
                    PodSebouNeboVedle {
                        OutlineButton(t("Změnit plán"), enabled = !posilam) { vm.zastavRozhovor(); zmena = true }
                        OutlineButton(t("Zrušit"), enabled = !posilam) { vm.zastav() }
                    }
                }
            }
            z.bezi -> Row(Modifier.fillMaxWidth().background(Surface1).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (z.stav in AsZakazka.CEKA_NA_TEBE) t("Zakázka počká, až se vrátíš.") else t("Můžeš odejít, na počítači to poběží dál."),
                    color = TextMid, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                OutlineButton(t("Zastavit"), color = Danger, icon = { Icon(Icons.Default.Stop, null, Modifier.size(18.dp), tint = Danger) }) { potvrditStop = true }
            }
        }
    }
    if (potvrditStop) AlertDialog(
        onDismissRequest = { potvrditStop = false }, containerColor = Surface1,
        title = { Text(t("Zastavit zakázku?"), color = TextHi) },
        text = { Text(t("Rozdělaný krok se zahodí. Hotové kroky zůstanou a zakázku půjde spustit znovu od místa, kde skončila."), color = TextMid) },
        confirmButton = { TextButton(onClick = { potvrditStop = false; vm.zastav() }) { Text(t("Zastavit"), color = Danger) } },
        dismissButton = { TextButton(onClick = { potvrditStop = false }) { Text(t("Nechat běžet"), color = TextHi) } },
    )
}

@Composable
private fun KdoPracuje(hlavni: MainViewModel, z: AsZakazka, onDetail: (Vystup) -> Unit) {
    val barva = barvaStavu(z.stav)

    val ted by androidx.compose.runtime.produceState(System.currentTimeMillis(), z.stav) {
        while (z.stav == "BEZI" || z.stav == "CEKA_NA_GRAFIKU") { kotlinx.coroutines.delay(1_000); value = System.currentTimeMillis() }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                z.kdo == "claude" && z.bezi -> ZivaTecka(Violet)
                z.kdo == "pocitac" && z.bezi -> Icon(Icons.Default.Computer, null, Modifier.size(20.dp), tint = Cyan)
                else -> Box(Modifier.size(12.dp).clip(CircleShape).background(barva))
            }
            Column(Modifier.weight(1f)) {
                Text(AsTexty.kdoPracuje(z), color = TextHi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val bezici = z.kroky.firstOrNull { it.stav == "bezi" }
                val podtitul = when {
                    z.stav == "BEZI" -> z.aktualni?.let { k -> t("Krok %d z %d: %s").format(z.kroky.indexOf(k) + 1, z.kroky.size, k.prubeh) } ?: z.stavText
                    z.stav == "PLANUJE" || z.stav == "KONTROLA" -> z.zaznam.lastOrNull { it.kdo == "claude" }?.text ?: z.stavText
                    z.stav == "HOTOVO" && z.shrnuti.isNotBlank() -> z.shrnuti
                    z.stav == "CEKA_NA_GRAFIKU" || z.stav == "CEKA_NA_CLAUDA" -> z.stavText
                    else -> ""
                }
                if (podtitul.isNotBlank()) Text(podtitul, color = TextMid, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)

                if (z.stav == "BEZI" && bezici != null) {
                    val bezi = bezici.zacatek?.let { zac -> ((ted / 1000.0) - zac).toInt().coerceAtLeast(0) }
                    val radek = listOfNotNull(
                        bezi?.let { t("běží %d:%02d").format(it / 60, it % 60) },
                        bezici.poznamka.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    if (radek.isNotBlank()) Text(radek, color = Cyan, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (z.bezi) z.kroky.lastOrNull { it.stav == "hotovo" && it.vysledky.isNotEmpty() }?.vysledky?.firstOrNull()?.let { s ->
                val v = vystup(s)
                MalyNahled(hlavni, s, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = t("Otevřít, co už je hotové")) { onDetail(v) }, maxStrana = 200)
            }
        }
        if (z.stav == "BEZI" && z.kroky.isNotEmpty()) {
            val p by animateFloatAsState(z.postup, tween(400), label = "postup")
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = Cyan, trackColor = Surface2)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PodSebouNeboVedle(obsah: @Composable () -> Unit) {
    if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { obsah() }
    else FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { obsah() }
}

@Composable
private fun Rozhodnuti(z: AsZakazka) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("Co Claude zvolil za tebe"), color = Amber, style = MaterialTheme.typography.labelLarge)
        z.zvolil.forEach { v ->
            Column {
                Text(v.co + ": " + v.hodnota, color = TextHi, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (v.proc.isNotBlank()) Text(v.proc, color = TextMid, style = MaterialTheme.typography.bodySmall)
            }
        }
        Text(t("Nesedí něco? Dej Změnit plán a napiš, co má být jinak."), color = TextLow, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ZivaTecka(barva: Color) {
    val a by rememberInfiniteTransition(label = "tecka").animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "tecka")
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(12.dp).clip(CircleShape).background(barva.copy(alpha = a))) }
}

@Composable
private fun Prepinac(podrobne: Boolean, onZmena: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2).padding(4.dp)) {
        listOf(false to t("Plán"), true to t("Podrobně")).forEach { (hodnota, nazev) ->
            val vybrano = podrobne == hodnota
            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (vybrano) Surface1 else Color.Transparent)
                .clickable(role = androidx.compose.ui.semantics.Role.Tab) { onZmena(hodnota) }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(nazev, color = if (vybrano) TextHi else TextMid, style = MaterialTheme.typography.labelLarge, fontWeight = if (vybrano) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun Plan(hlavni: MainViewModel, z: AsZakazka, onDetail: (Vystup) -> Unit) {
    if (z.kroky.isEmpty()) {
        if (z.stav == "PLANUJE") Text(t("Plán se připravuje. Obvykle to trvá do půl minuty."), color = TextMid, style = MaterialTheme.typography.bodyMedium)
        return
    }
    var volby by rememberSaveable(z.id) { mutableStateOf(false) }
    Column {
        if (z.duvod.isNotBlank()) {
            Text(t("Plán, verze %d: %s").format(z.verze, z.duvod), color = Amber, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
        }
        UzelOsy(stav = "hotovo", prvni = true, posledni = false, postup = null, hotovoPod = true) {
            Text(t("Tvoje zadání"), color = TextMid, style = MaterialTheme.typography.labelLarge)
            if (z.shrnuti.isNotBlank()) Text(z.shrnuti, color = TextHi, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        }
        z.kroky.forEachIndexed { i, k ->
            val hotovoPod = k.stav == "hotovo"
            UzelOsy(stav = k.stav, prvni = false, posledni = false, postup = k.postup, hotovoPod = hotovoPod) {
                KartaKroku(hlavni, i + 1, k, onDetail)
            }
        }
        UzelOsy(stav = if (z.hotova) "hotovo" else "ceka", prvni = false, posledni = true, postup = null, hotovoPod = false, cil = true) {
            Text(t("Výsledek"), color = if (z.hotova) Ok else TextMid, style = MaterialTheme.typography.labelLarge)
            val posledni = z.kroky.lastOrNull()
            if (!z.hotova && z.odhadS != null) Text(t("Celkem %s").format(AsTexty.doba(z.odhadS!!)), color = TextLow, style = MaterialTheme.typography.bodySmall)
            else if (!z.hotova && posledni != null) Text(t("Dobu předem odhadnout nejde."), color = TextLow, style = MaterialTheme.typography.bodySmall)
        }

        if (z.zvolil.isNotEmpty() && z.stav != "CEKA_SCHVALENI") {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { volby = !volby }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Co Claude zvolil za tebe (%d)").format(z.zvolil.size), color = TextMid, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Icon(if (volby) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (volby) t("Sbalit") else t("Rozbalit"), tint = TextMid)
            }
            if (volby) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                z.zvolil.forEach { v ->
                    Column {
                        Text(v.co + ": " + v.hodnota, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                        if (v.proc.isNotBlank()) Text(v.proc, color = TextLow, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun UzelOsy(
    stav: String, prvni: Boolean, posledni: Boolean, postup: Float?, hotovoPod: Boolean, cil: Boolean = false,
    obsah: @Composable () -> Unit,
) {
    val barvaHotovo = Ok
    val barvaBezi = Cyan
    val barvaCeka = Outline1
    val barvaChyba = Danger
    val otoceni by rememberInfiniteTransition(label = "uzel").animateFloat(0f, 360f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "uzel")
    val p by animateFloatAsState((postup ?: 0f).coerceIn(0f, 1f), tween(400), label = "postupUzlu")
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Canvas(Modifier.width(34.dp).fillMaxHeight()) {
            val x = size.width / 2
            val yUzlu = 15.dp.toPx()
            val r = 10.dp.toPx()
            val sila = 2.dp.toPx()
            val teckovana = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx()))
            val hotovyUzel = stav == "hotovo"

            if (!prvni) drawLine(if (hotovyUzel || stav == "bezi") barvaHotovo else barvaCeka, Offset(x, 0f), Offset(x, yUzlu - r),
                strokeWidth = sila, pathEffect = if (hotovyUzel || stav == "bezi") null else teckovana)
            if (!posledni) drawLine(if (hotovoPod) barvaHotovo else barvaCeka, Offset(x, yUzlu + r), Offset(x, size.height),
                strokeWidth = sila, pathEffect = if (hotovoPod) null else teckovana)
            when (stav) {
                "hotovo" -> {
                    drawCircle(barvaHotovo, r, Offset(x, yUzlu))
                    if (cil) drawCircle(Color.White, r * 0.35f, Offset(x, yUzlu))
                    else {

                        val w = 2.2.dp.toPx()
                        drawLine(Color.White, Offset(x - r * 0.45f, yUzlu), Offset(x - r * 0.1f, yUzlu + r * 0.35f), w, StrokeCap.Round)
                        drawLine(Color.White, Offset(x - r * 0.1f, yUzlu + r * 0.35f), Offset(x + r * 0.5f, yUzlu - r * 0.35f), w, StrokeCap.Round)
                    }
                }
                "bezi" -> {
                    val obdelnik = Size(r * 2, r * 2)
                    val roh = Offset(x - r, yUzlu - r)
                    drawCircle(barvaBezi.copy(alpha = 0.18f), r, Offset(x, yUzlu))
                    drawArc(barvaCeka, 0f, 360f, false, roh, obdelnik, style = Stroke(sila))

                    if (postup != null && p > 0f) drawArc(barvaBezi, -90f, 360f * p, false, roh, obdelnik, style = Stroke(sila * 1.6f, cap = StrokeCap.Round))
                    else drawArc(barvaBezi, otoceni, 90f, false, roh, obdelnik, style = Stroke(sila * 1.6f, cap = StrokeCap.Round))
                    drawCircle(barvaBezi, r * 0.3f, Offset(x, yUzlu))
                }
                "chyba" -> {
                    drawCircle(barvaChyba, r, Offset(x, yUzlu))
                    val w = 2.2.dp.toPx()
                    drawLine(Color.White, Offset(x - r * 0.35f, yUzlu - r * 0.35f), Offset(x + r * 0.35f, yUzlu + r * 0.35f), w, StrokeCap.Round)
                    drawLine(Color.White, Offset(x + r * 0.35f, yUzlu - r * 0.35f), Offset(x - r * 0.35f, yUzlu + r * 0.35f), w, StrokeCap.Round)
                }
                else -> drawCircle(barvaCeka, r, Offset(x, yUzlu), style = Stroke(sila))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f).padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { obsah() }
    }
}

@Composable
private fun KartaKroku(hlavni: MainViewModel, poradi: Int, k: AsKrok, onDetail: (Vystup) -> Unit) {
    val bezi = k.stav == "bezi"
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (bezi) Surface2 else Surface1)
        .border(1.dp, if (bezi) Cyan.copy(alpha = 0.6f) else if (k.stav == "chyba") Danger.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(14.dp))
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (bezi) k.prubeh.ifBlank { k.popis } else k.popis, color = TextHi, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        val stitky = listOfNotNull(
            t("krok %d").format(poradi),
            k.nazev.takeIf { it.isNotBlank() }?.let { t(it) },
            when {
                k.stav == "ceka" && k.odhadS != null && k.odhadS!! >= 10 -> AsTexty.doba(k.odhadS!!)
                k.stav != "ceka" -> AsTexty.stavKroku(k)
                else -> null
            },
        )
        Text(stitky.joinToString(" · "), color = if (k.stav == "chyba") Danger else if (bezi) Cyan else TextLow, style = MaterialTheme.typography.bodySmall)
        if (bezi) {
            val detail = listOfNotNull(k.poznamka.takeIf { it.isNotBlank() })
            if (detail.isNotEmpty()) Text(detail.joinToString(" · "), color = TextMid, style = MaterialTheme.typography.bodySmall)
        }
        if (k.chyba.isNotBlank()) Text(k.chyba, color = Danger, style = MaterialTheme.typography.bodySmall)
        if (k.vysledky.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                k.vysledky.take(6).forEach { s ->
                    val v = vystup(s)
                    MalyNahled(hlavni, s, Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).clickable { onDetail(v) }, maxStrana = 200)
                }
            }
        }
    }
}

@Composable
private fun Podrobne(z: AsZakazka) {
    if (z.zaznam.isEmpty()) { Text(t("Zatím žádný záznam."), color = TextMid); return }
    val rozbalene = remember(z.id) { mutableStateListOf<Int>() }
    val schranka = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {

        if (z.duvod.isNotBlank() || z.zvolil.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Surface2).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(t("Důležitá rozhodnutí"), color = TextHi, style = MaterialTheme.typography.labelLarge)
                if (z.duvod.isNotBlank()) Text(t("Plán, verze %d: %s").format(z.verze, z.duvod), color = Amber, style = MaterialTheme.typography.bodySmall)
                z.zvolil.forEach { v ->
                    Text(v.co + ": " + v.hodnota + (if (v.proc.isBlank()) "" else " (" + v.proc + ")"), color = TextMid, style = MaterialTheme.typography.bodySmall)
                }
                if (z.volani > 0 && z.stropVolani > 0) Text(t("Claude volán %d× z nejvýš %d.").format(z.volani, z.stropVolani), color = TextLow, style = MaterialTheme.typography.bodySmall)
            }
        }
        z.zaznam.forEachIndexed { i, r ->
            val maDetail = r.detail.isNotBlank()
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Surface1)
                .then(if (maDetail) Modifier.clickable { if (i in rozbalene) rozbalene.remove(i) else rozbalene.add(i) } else Modifier).padding(10.dp)) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(SimpleDateFormat("H:mm:ss", Locale.getDefault()).format(Date((r.cas * 1000).toLong())), color = TextLow, fontFamily = JetBrainsMono, fontSize = 12.sp)
                    Text(when (r.kdo) { "claude" -> "Claude"; "ty" -> t("Ty"); else -> t("Počítač") }, color = when (r.kdo) { "claude" -> Violet; "ty" -> Amber; else -> Cyan }, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(r.text, color = TextHi, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    if (maDetail) Icon(if (i in rozbalene) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (i in rozbalene) t("Sbalit") else t("Rozbalit"), Modifier.size(18.dp), tint = TextLow)
                }
                if (maDetail && i in rozbalene) {
                    SelectionContainer { Text(r.detail, color = TextMid, fontFamily = JetBrainsMono, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                    TextButton(onClick = { schranka.setText(AnnotatedString(r.detail)) }) { Text(t("Kopírovat"), color = TextMid) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Otazky(vm: AsistentViewModel, z: AsZakazka, mluvi: Boolean) {

    val odpovedi by vm.odpovedi.collectAsStateWithLifecycle()
    val aktualni by vm.otazka.collectAsStateWithLifecycle()
    val rozhovor by vm.rozhovor.collectAsStateWithLifecycle()
    val slysim by vm.slysim.collectAsStateWithLifecycle()
    val posilam by vm.posilam.collectAsStateWithLifecycle()
    val ucho = vm.ucho
    val n = z.otazky.size
    val i = aktualni.coerceIn(0, n - 1)
    val o = z.otazky[i]
    val odpoved = odpovedi.getOrElse(i) { o.doporucena }
    val posloucham = ucho.bezi && rozhovor != null
    val poslechni = rememberZadostOMikrofon(ucho) { vm.poslechni(i) }
    DisposableEffect(z.id) { onDispose { vm.zastavRozhovor() } }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (n == 1) t("Claude se ptá") else t("Claude se ptá: otázka %d z %d").format(i + 1, n),
                color = Amber, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = { if (mluvi || rozhovor != null) vm.zastavRozhovor() else vm.polozOtazku(i, vynutit = true) }) {
                Icon(if (mluvi || rozhovor != null) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (mluvi || rozhovor != null) t("Ukončit hlasový rozhovor") else t("Přečíst otázku nahlas a poslouchat odpověď"), tint = TextMid)
            }
        }

        z.otazky.forEachIndexed { j, oj ->
            if (j < i) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Surface2)
                .clickable(onClickLabel = t("Změnit tuhle odpověď")) { vm.ukazOtazku(j) }.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(oj.otazka, color = TextMid, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(odpovedi.getOrElse(j) { oj.doporucena }.ifBlank { oj.doporucena }, color = TextHi, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(o.otazka, color = TextHi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            o.moznosti.forEach { m ->
                val vybrano = odpoved == m || (odpoved.isBlank() && m == o.doporucena)
                Box(Modifier.clip(RoundedCornerShape(50)).background(if (vybrano) Violet.copy(alpha = 0.25f) else Color.Transparent)
                    .border(1.dp, if (vybrano) Violet else Outline1, RoundedCornerShape(50))
                    .clickable { vm.nastavOdpoved(i, m) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(if (m == o.doporucena) t("%s (doporučeno)").format(m) else m, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) {
                DarkTextField(value = if (odpoved in o.moznosti) "" else odpoved, onValueChange = { vm.nastavOdpoved(i, it) },
                    placeholder = if (posloucham) t("Poslouchám…") else t("Nebo odpověz vlastními slovy"),
                    minHeight = 48.dp, rostouci = true, diktat = false, oblibena = false)
            }

            Mikrofon(posloucham, ucho.hlasitost, maly = true, popis = if (posloucham) t("Ukončit poslech") else t("Odpovědět hlasem")) {
                if (ucho.bezi) ucho.skonci() else poslechni()
            }
        }
        when {
            posloucham && slysim.isNotBlank() -> Text(slysim, color = Cyan, style = MaterialTheme.typography.bodyMedium)
            posloucham -> Text(if (rozhovor == n) t("Mám to tak odeslat? Řekni ano, nebo ne.") else t("Poslouchám. Řekni odpověď, nebo třeba „druhou“."), color = Cyan, style = MaterialTheme.typography.bodySmall)
            mluvi -> Text(t("Čtu otázku. Až dočtu, poslouchám odpověď."), color = TextMid, style = MaterialTheme.typography.bodySmall)
        }
        ucho.hlaska?.let { Text(it, color = Amber, style = MaterialTheme.typography.bodySmall) }
        if (i < n - 1) Text(t("Další: %s").format(z.otazky[i + 1].otazka), color = TextLow, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Dvojice({ OutlineButton(t("Rozhodni sám"), enabled = !posilam) { ucho.zavri(); vm.odpovez(null) } }) { m ->

            if (i < n - 1) GradientButton(t("Další otázka"), modifier = m) { ucho.skonci { if (vm.otazka.value == i) vm.dalsiOtazka() } }

            else GradientButton(if (posilam) t("Posílám…") else t("Odpovědět"), modifier = m, enabled = !posilam) { ucho.skonci { vm.odpovez(vm.odpovedi.value) } }
        }
    }
}

@Composable
private fun MalyNahled(hlavni: MainViewModel, s: AsSoubor, modifier: Modifier, maxStrana: Int) {
    if (!s.jeZvuk) {
        NahledPc(hlavni, vystup(s), modifier, maxStrana = maxStrana)
        return
    }
    Column(
        modifier.background(Surface2).semantics { contentDescription = t("Nahrávka %s").format(s.soubor) }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Default.MusicNote, null, Modifier.size(24.dp), tint = Cyan)
        if (s.delka.isNotBlank()) Text(s.delka, color = TextMid, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun Vysledek(hlavni: MainViewModel, vm: AsistentViewModel, z: AsZakazka, onDetail: (Vystup) -> Unit, onClose: () -> Unit) {
    val schranka = LocalClipboardManager.current
    val posilam by vm.posilam.collectAsStateWithLifecycle()
    val historie by hlavni.history.collectAsStateWithLifecycle()
    val stahuje by hlavni.ukladamAsistenta.collectAsStateWithLifecycle()
    val uklada by hlavni.savingResults.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(z.id, z.verze, z.vysledek) {
        if (z.stav == "HOTOVO") hlavni.vysledekAsistentaDoGalerie(z.vysledek, z.shrnuti, z.text)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        z.vysledek.firstOrNull()?.let { s ->
            val v = vystup(s)
            val vGalerii = historie.firstOrNull { it.cestaNaPc == s.cesta && it.file(ctx).isFile }
            if (s.jeZvuk && vGalerii != null) {

                Text(vGalerii.displayTitle, color = TextHi, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                cz.promptlab.h3video.ui.AudioPrehravac(vGalerii.file(ctx))
            } else if (s.jeZvuk) {

                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
                        .clickable(onClickLabel = t("Přehrát nahrávku")) { onDetail(v) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MusicNote, null, Modifier.size(26.dp), tint = Cyan)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(s.soubor, color = TextHi, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (s.delka.isBlank()) t("Nahrávka") else t("Nahrávka · %s").format(s.delka),
                            color = TextMid, style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).clickable { onDetail(v) }) {
                    NahledPc(hlavni, v, Modifier.fillMaxSize(), maxStrana = 720, cely = true)
                    if (s.jeVideo && s.delka.isNotBlank()) {
                        Text(s.delka, color = TextHi, style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(6.dp))
                                .background(Ink.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            if (vGalerii != null) {
                Dvojice({
                    OutlineButton(t("Sdílet")) {
                        runCatching {
                            ctx.startActivity(android.content.Intent.createChooser(
                                cz.promptlab.h3video.util.MediaSaver.shareIntent(ctx, vGalerii.file(ctx)), null))
                        }
                    }
                }) { m ->
                    OutlineButton(when {
                        vGalerii.inGallery -> t("Uloženo v telefonu")
                        vGalerii.id in uklada -> t("Ukládám…")
                        else -> t("Uložit do telefonu")
                    }, modifier = m) { hlavni.saveResult(vGalerii) }
                }
                Text(t("Výsledek najdeš i v Galerii."), color = TextLow, style = MaterialTheme.typography.bodySmall)
            } else Text(when {
                s.cesta in stahuje -> t("Stahuji výsledek z počítače do Galerie…")
                s.jeVideo -> t("Ťukni na náhled: video se přehraje a půjde uložit do telefonu.")
                s.jeZvuk -> t("Ťukni na náhled: nahrávka se přehraje a půjde uložit do telefonu.")
                else -> t("Ťukni na náhled: otevře se celý a půjde uložit do telefonu.")
            }, color = TextLow, style = MaterialTheme.typography.bodySmall)
        }
        if (z.vysledek.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                z.vysledek.drop(1).take(8).forEach { s ->
                    val v = vystup(s)
                    MalyNahled(hlavni, s, Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)).clickable { onDetail(v) }, maxStrana = 256)
                }
            }
        }
        if (z.vysledekText.isNotBlank() && z.vysledek.isEmpty()) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1).padding(12.dp)) {
                SelectionContainer { Text(z.vysledekText, color = TextHi, style = MaterialTheme.typography.bodyMedium) }
                TextButton(onClick = { schranka.setText(AnnotatedString(z.vysledekText)) }) { Text(t("Kopírovat"), color = TextMid) }
            }
        }

        if (z.vysledek.isEmpty() && z.vysledekText.isBlank()) {
            Text(if (z.vysledekKoncept.isNotBlank()) t("Karta je připravená. Otevři ji a pokračuj v ní.") else t("Hotovo. Tahle zakázka nevytvořila žádný soubor."),
                color = TextHi, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1).padding(12.dp))
        }
        z.kontrola?.let { k ->
            Upozorneni((if (k.sedi) t("Claude výsledek zkontroloval: ") else t("Claude si při kontrole všiml: ")) + k.text, if (k.sedi) Ok else Amber)
        }
        Dvojice({ OutlineButton(t("Zadat něco nového")) { vm.zpetNaZadani() } }) { m -> GradientButton(t("Uprav to"), modifier = m) { vm.upravTo() } }
        OtevritVKarte(hlavni, vm, z, posilam, onClose)
    }
}

@Composable
private fun OtevritVKarte(hlavni: MainViewModel, vm: AsistentViewModel, z: AsZakazka, posilam: Boolean, onClose: () -> Unit) {
    val k = z.krokDoKarty ?: return
    val dotaz by vm.dotazPrepsat.collectAsStateWithLifecycle()
    val otevri = { prepsat: Boolean ->
        vm.doKarty(prepsat) { karta, prevzit ->
            hlavni.otevriRozpracovane(cz.promptlab.h3video.data.Koncepty.Shrnuti(karta, 0L, cz.promptlab.h3video.data.Koncepty.ZDROJ_ASISTENT, "", ""), prevzit)
            onClose()
        }
    }
    OutlineButton(
        if (k.nazev.isBlank()) t("Otevřít v kartě") else t("Otevřít v kartě %s").format(t(k.nazev)),
        modifier = Modifier.fillMaxWidth(), enabled = !posilam,
        icon = { Icon(Icons.Default.Tune, null, Modifier.size(18.dp), tint = TextMid) },
    ) { otevri(false) }

    dotaz?.let { veta ->
        AlertDialog(
            onDismissRequest = { vm.zrusDotazPrepsat() },
            title = { Text(t("Přepsat rozdělanou kartu?")) },
            text = { Text(veta) },
            confirmButton = { TextButton(onClick = { otevri(true) }) { Text(t("Přepsat")) } },
            dismissButton = { TextButton(onClick = { vm.zrusDotazPrepsat() }) { Text(t("Zrušit")) } },
        )
    }
}

@Composable
private fun Konec(hlavni: MainViewModel, vm: AsistentViewModel, z: AsZakazka, onClose: () -> Unit) {
    val posilam by vm.posilam.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        z.chyba?.takeIf { z.stav == "CHYBA" }?.let { ch ->
            Upozorneni(ch.text, Danger)

            if (ch.akce == "modely") {
                GradientButton(t("Otevřít chybějící model")) {
                    hlavni.otevriModely(ch.karta.lowercase().ifBlank { null })
                }
                Text(t("Až se model stáhne, vrať se do Asistenta a pokračuj od místa, kde to skončilo."), color = TextMid, style = MaterialTheme.typography.bodySmall)
            }

            if (ch.akce == "hlas") {
                var vyberHlasu by rememberSaveable { mutableStateOf(false) }
                GradientButton(t("Vybrat hlas z knihovny"), enabled = !posilam) { vyberHlasu = true }
                Text(t("Vyber hlas a Asistent s ním bude pokračovat."), color = TextMid, style = MaterialTheme.typography.bodySmall)
                if (vyberHlasu) cz.promptlab.h3video.ui.HlasVyberDialog(
                    vm = hlavni, vybranyId = null,
                    onVyber = { h -> vyberHlasu = false; vm.zopakujSHlasem(h.id, h.name) },
                    onZavrit = { vyberHlasu = false },
                )
            }
        }
        if (z.stav == "ZRUSENO") Text(t("Zakázka je zastavená. Hotové kroky zůstaly."), color = TextMid, style = MaterialTheme.typography.bodyMedium)
        Dvojice({ OutlineButton(t("Zadat něco nového")) { vm.zpetNaZadani() } }) { m ->
            if (z.stav == "ZRUSENO" || z.chyba?.opakovat != false) {
                GradientButton(if (posilam) t("Posílám…") else if (z.hotovychKroku > 0) t("Pokračovat od místa, kde to skončilo") else t("Zkusit znovu"),
                    modifier = m, enabled = !posilam) { vm.zopakuj() }
            }
        }
        if (z.kroky.isNotEmpty()) OtevritVKarte(hlavni, vm, z, posilam, onClose)
    }
}

@Composable
private fun NastaveniAsistenta(vm: AsistentViewModel, onZavrit: () -> Unit) {
    val potvrzovat by vm.potvrzovat.collectAsStateWithLifecycle()
    val cti by vm.ctiOtazky.collectAsStateWithLifecycle()
    val cistit by vm.cistit.collectAsStateWithLifecycle()
    val stav by vm.stav.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onZavrit, containerColor = Surface1,
        title = { Text(t("Nastavení Asistenta"), color = TextHi) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(t("Ptát se před spuštěním"), color = TextHi, style = MaterialTheme.typography.titleSmall)
                listOf("dlouhe" to t("Jen u delší práce (nad 3 minuty)"), "vzdy" to t("Vždy ukázat plán a počkat"), "nikdy" to t("Nikdy, rovnou spustit")).forEach { (h, nazev) ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.nastavPotvrzovat(h) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (potvrzovat == h) Violet else Outline1, CircleShape), contentAlignment = Alignment.Center) {
                            if (potvrzovat == h) Box(Modifier.size(9.dp).clip(CircleShape).background(Violet))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(nazev, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Mluvit nahlas"), color = TextHi, style = MaterialTheme.typography.bodyMedium)
                        Text(t("Otázky, shrnutí plánu a hotovo řekne hlas, který máš v telefonu nastavený jako výchozí. Po otázce sám poslouchá odpověď. Ztlumený telefon mlčí."),
                            color = TextLow, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = cti, onCheckedChange = { vm.nastavCtiOtazky(it) })
                }
                if (stav?.cistic == true) Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Opravit přeřeknutí po diktování"), color = TextHi, style = MaterialTheme.typography.bodyMedium)
                        Text(t("Před odesláním text projde modelem na počítači. Význam nemění, trvá pár sekund."), color = TextLow, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = cistit, onCheckedChange = { vm.nastavCistit(it) })
                }
                stav?.limit?.let { l ->
                    Text(t("Limit Clauda využitý z %d %%.").format((l * 100).toInt()), color = TextLow, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = onZavrit) { Text(t("Hotovo"), color = TextHi) } },
    )
}
