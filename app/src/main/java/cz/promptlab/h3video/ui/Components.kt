package cz.promptlab.h3video.ui

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.foundation.layout.ColumnScope
import cz.promptlab.h3video.ui.theme.TextHi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.runtime.saveable.rememberSaveable
import cz.promptlab.h3video.ui.theme.Cyan
import androidx.compose.foundation.layout.Spacer
import cz.promptlab.h3video.data.t
import androidx.compose.material3.Slider
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.ui.theme.AccentBrush
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet

fun Modifier.plochaFotky(prazdna: Boolean): Modifier =
    if (prazdna) this.height(110.dp) else this.aspectRatio(4f / 3f)

object ZaostrenePole {
    @Volatile
    var bounds: androidx.compose.ui.geometry.Rect? = null
}

@Composable
fun SectionCard(
    title: String,

    @Suppress("UNUSED_PARAMETER") subtitle: String? = null,

    stav: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    cz.promptlab.h3video.ui.theme.nadpisSekce(title),
                    style = cz.promptlab.h3video.ui.theme.nadpisSekceStyl,
                    color = cz.promptlab.h3video.ui.theme.Vzhled.motiv.popisekBarva,
                )
                if (!stav.isNullOrBlank()) {
                    Text(
                        stav,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMid,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            trailing?.invoke()
        }

        Column(Modifier.padding(top = 10.dp)) { content() }
    }
}

@Composable
fun SkladaciSekce(
    title: String,
    souhrn: String,
    klic: String,

    rozbalitelne: Boolean = true,

    otevrit: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var rozbaleno by androidx.compose.runtime.saveable.rememberSaveable(klic) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    androidx.compose.runtime.LaunchedEffect(otevrit) { if (otevrit) rozbaleno = true }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Surface1)
                .border(1.dp, Outline1, RoundedCornerShape(14.dp))
                .then(if (rozbalitelne) Modifier.clickable { rozbaleno = !rozbaleno } else Modifier)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = TextHi)
                Text(
                    souhrn,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLow,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
            if (rozbalitelne) Icon(
                if (rozbaleno) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                if (rozbaleno) t("Sbalit") else t("Rozbalit"),
                Modifier.size(22.dp),
                TextMid
            )
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = rozbalitelne && rozbaleno,
            enter = androidx.compose.animation.fadeIn() +
                androidx.compose.animation.expandVertically(),
            exit = androidx.compose.animation.fadeOut() +
                androidx.compose.animation.shrinkVertically(),
        ) {
            Column(
                Modifier.padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
fun <T> PillRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") pozadi: Color = Surface1,
) {

    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item ->
            Pill(label(item), item == selected) { onSelect(item) }
        }
    }
}

@Composable
fun RychlostRepliky(
    rychlost: cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost,
    onVyber: (cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost) -> Unit,
) {
    PillRow(
        items = cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost.entries,
        selected = rychlost,
        label = {
            when (it) {
                cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost.POMALU -> cz.promptlab.h3video.data.t("Pomalu")
                cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost.NORMALNE -> cz.promptlab.h3video.data.t("Normálně")
                cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost.RYCHLE -> cz.promptlab.h3video.data.t("Rychle")
            }
        },
        onSelect = onVyber,
    )
}

@Composable
private fun OkrajSNaznakem(
    videt: Boolean,
    pozadi: Color,
    doleva: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = videt, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Row(
            Modifier
                .height(38.dp)
                .width(34.dp)
                .background(
                    Brush.horizontalGradient(
                        if (doleva) listOf(pozadi, pozadi.copy(alpha = 0f))
                        else listOf(pozadi.copy(alpha = 0f), pozadi)
                    )
                ),
            horizontalArrangement = if (doleva) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (doleva) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = TextMid,
            )
        }
    }
}

@Composable
fun FrontaPruh(
    fronta: List<cz.promptlab.h3video.engine.QueuedRun>,
    onRemove: (Long) -> Unit,
    modifier: Modifier = Modifier,
    prvni: String? = null,

    cizi: List<cz.promptlab.h3video.comfy.UlohyPocitace.Uloha> = emptyList(),
) {
    if (fronta.isEmpty() && prvni == null && cizi.isEmpty()) return
    var rozbaleno by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(14.dp))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { rozbaleno = !rozbaleno }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.PlaylistPlay, null, Modifier.size(20.dp), Cyan)
            Spacer(Modifier.width(10.dp))
            Text(
                if (fronta.isEmpty() && prvni == null) t(if (cizi.size == 1) "Na počítači: %d úloha z jiného zařízení" else if (cizi.size in 2..4) "Na počítači: %d úlohy z jiných zařízení" else "Na počítači: %d úloh z jiných zařízení").format(cizi.size)
                else (if (fronta.isEmpty()) t("Právě běží") else t("Ve frontě čeká %d").format(fronta.size)) +
                    (if (cizi.isNotEmpty()) " · " + t("na počítači dalších %d").format(cizi.size) else ""),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (rozbaleno) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                if (rozbaleno) t("Sbalit") else t("Zobrazit frontu"),
                Modifier.size(22.dp), TextMid,
            )
        }
        AnimatedVisibility(rozbaleno) {
            Column(Modifier.padding(start = 12.dp, end = 6.dp, bottom = 10.dp)) {
                prvni?.let {
                    Text(
                        t("Běží: %s").format(it),
                        style = MaterialTheme.typography.bodySmall, color = Cyan,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 4.dp, end = 6.dp),
                    )
                }
                cizi.forEach { u ->
                    Text(
                        radekCiziUlohy(u),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (u.stav == cz.promptlab.h3video.comfy.UlohyPocitace.Stav.BEZI) Cyan else TextLow,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 3.dp, horizontal = 0.dp).padding(end = 6.dp),
                    )
                }
                fronta.forEachIndexed { i, run ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${i + 1}. ${run.title}" +
                                (if (run.prompt.isNotBlank()) " · ${run.prompt.take(38)}" else ""),
                            style = MaterialTheme.typography.bodySmall, color = TextMid,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Default.Close, t("Odebrat z fronty"),
                            Modifier
                                .minimumInteractiveComponentSize()
                                .size(28.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onRemove(run.id) }
                                .padding(6.dp),
                            TextLow
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LoraSeznam(
    nadpis: String,
    seznam: List<String>,
    vybrana: String,
    onVybrat: (String) -> Unit,
    modifier: Modifier = Modifier,
    prazdna: String? = null,
    orez: String = "",
) {
    if (seznam.isEmpty()) return
    Column(modifier) {
        Text(nadpis, style = MaterialTheme.typography.labelMedium, color = TextLow)
        Spacer(Modifier.height(6.dp))
        val polozky = (if (prazdna != null) listOf("") else emptyList()) + seznam
        polozky.forEach { lora ->
            val jeVybrana = vybrana == lora
            Text(
                if (lora.isEmpty()) prazdna!!
                else lora.removeSuffix(".safetensors").removePrefix(orez),
                style = MaterialTheme.typography.bodyMedium,
                color = if (jeVybrana) Cyan else TextMid,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (jeVybrana) Cyan.copy(alpha = .12f) else Color.Transparent)
                    .clickable { onVybrat(lora) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
fun SilaLory(
    hodnota: Float,
    popisek: String = "Síla",
    rozsah: ClosedFloatingPointRange<Float> = 0.5f..1.2f,
    onZmena: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(t(popisek), style = MaterialTheme.typography.labelMedium, color = TextLow)
        Slider(
            value = hodnota,
            onValueChange = { v -> onZmena(((v * 20).roundToInt() / 20f).coerceIn(rozsah.start, rozsah.endInclusive)) },
            valueRange = rozsah,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            colors = sliderColors()
        )
        Text(
            "%.2f".format(hodnota),
            style = MaterialTheme.typography.labelMedium, color = TextMid
        )
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) Violet else Outline1, label = "pill")
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (selected) Modifier.background(
                    Brush.linearGradient(listOf(Violet.copy(alpha = .30f), Color.Transparent))
                ) else Modifier
            )
            .border(1.dp, border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onBackground else TextMid
        )
    }
}

@Composable
fun <T> Dropdown(
    label: String,
    items: List<T>,
    selected: T,
    render: (T) -> String,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextLow)
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, Outline1, RoundedCornerShape(14.dp))
                .clickable { open = true }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    render(selected),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ExpandMore, null, tint = TextMid, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(render(item)) },
                        onClick = { onSelect(item); open = false }
                    )
                }
            }
        }
    }
}

@Composable
fun GradientButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,

    barva: Color? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (!enabled) Brush.linearGradient(listOf(Outline1, Outline1))
                else if (barva != null) Brush.linearGradient(listOf(barva, barva)) else AccentBrush,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon?.invoke()
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (!enabled) TextLow else if (barva != null) Color(0xFF1B1308) else cz.promptlab.h3video.ui.theme.NaAkcentu
            )
        }
    }
}

@Composable
fun OutlineButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = TextMid,
    icon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, Outline1), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon?.invoke()
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (enabled) color else TextLow)
        }
    }
}

@Composable
fun TextVesel(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    minMeritko: Float = 0.6f,

    sdilene: androidx.compose.runtime.MutableFloatState? = null,
) {
    val vlastni = androidx.compose.runtime.remember(text, style, fontWeight) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val stav = sdilene ?: vlastni
    var meritko by stav
    var hotovo by androidx.compose.runtime.remember(text, style, fontWeight) { androidx.compose.runtime.mutableStateOf(false) }

    val nejmensi = nejmensiMeritkoTextu(if (style.fontSize.isSp) style.fontSize.value else 0f, minMeritko)
    var dvaRadky by androidx.compose.runtime.remember(text, style, fontWeight) { androidx.compose.runtime.mutableStateOf(false) }
    Text(
        text,
        modifier = modifier.drawWithContent { if (hotovo) drawContent() },
        style = style.copy(fontSize = style.fontSize * meritko.coerceAtLeast(nejmensi)),
        color = color,
        fontWeight = fontWeight,
        maxLines = if (dvaRadky) 2 else 1,
        softWrap = dvaRadky,
        overflow = if (dvaRadky) androidx.compose.ui.text.style.TextOverflow.Ellipsis else androidx.compose.ui.text.style.TextOverflow.Clip,
        onTextLayout = { r ->
            if (!dvaRadky && r.didOverflowWidth && meritko > nejmensi) meritko = (meritko - 0.05f).coerceAtLeast(nejmensi)
            else if (!dvaRadky && r.didOverflowWidth) dvaRadky = true
            else hotovo = true
        },
    )
}

const val NEJMENSI_PISMO_SP = 12f

fun nejmensiMeritkoTextu(velikostSp: Float, minMeritko: Float): Float =
    if (velikostSp <= 0f) minMeritko
    else maxOf(minMeritko, (NEJMENSI_PISMO_SP / velikostSp).coerceAtMost(1f))

@Composable
fun KrizekOdebrat(
    onClick: () -> Unit,
    popis: String?,
    modifier: Modifier = Modifier,
    velikost: androidx.compose.ui.unit.Dp = 28.dp,
    ikona: androidx.compose.ui.unit.Dp = 16.dp,
    tvar: androidx.compose.ui.graphics.Shape = RoundedCornerShape(50),
    pozadi: Color = Color.Transparent,
    barva: Color = TextLow,
    roh: Alignment? = null,
) {
    val plocha = maxOf(48.dp, velikost)
    val navic = (plocha - velikost) / 2
    val posun = when (roh) {
        Alignment.TopEnd -> Modifier.offset(x = navic, y = -navic)
        Alignment.TopStart -> Modifier.offset(x = -navic, y = -navic)
        Alignment.BottomEnd -> Modifier.offset(x = navic, y = navic)
        Alignment.BottomStart -> Modifier.offset(x = -navic, y = navic)
        else -> Modifier
    }
    Box(
        modifier
            .then(posun)
            .size(plocha)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(velikost).clip(tvar).background(pozadi), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Close, popis, Modifier.size(ikona), barva)
        }
    }
}

@Composable
fun VratitPuvodniTlacitko(onClick: () -> Unit) = OutlineButton(
    t("Vrátit původní"),
    color = TextHi,
    icon = {
        Icon(
            androidx.compose.material.icons.Icons.AutoMirrored.Filled.Undo, null,
            Modifier.size(18.dp), tint = TextHi,
        )
    },
    onClick = onClick,
)
