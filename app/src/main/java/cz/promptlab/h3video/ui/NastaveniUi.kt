package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.data.ClaudePisar
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.NastaveniSouhrn.Souhrn
import cz.promptlab.h3video.ui.NastaveniSouhrn.Uroven
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet

enum class OblastNastaveni(val nazevCs: String, val ikona: ImageVector, val barva: Color) {
    PRIPOJENI("Připojení", Icons.Rounded.Lan, Color(0xFF5B9DFF)),
    PSANI("Psaní a AI", Icons.Rounded.AutoAwesome, Color(0xFFB794FF)),
    MODELY("Modely a server", Icons.Rounded.Inventory2, Color(0xFF2DD4BF)),
    POCITAC("Počítač", Icons.Rounded.Memory, Color(0xFFFF9F5A)),
    KVALITA("Kvalita videa", Icons.Rounded.Tune, Color(0xFFF472B6)),
    APLIKACE("Aplikace", Icons.Rounded.Widgets, Color(0xFF818CF8)),
    DATA("Data a ukládání", Icons.Rounded.DataUsage, Color(0xFF34D399)),
    AKTUALIZACE("Aktualizace", Icons.Rounded.SystemUpdate, Color(0xFF94A3B8)),
    ;

    val nazev: String get() = t(nazevCs)
}

private val TVAR_DLAZDICE = RoundedCornerShape(20.dp)
private val TVAR_IKONY = RoundedCornerShape(12.dp)

private fun barvaUrovne(u: Uroven): Color = when (u) {
    Uroven.NORMAL -> TextMid
    Uroven.NOVINKA -> Cyan
    Uroven.POZOR -> Amber
    Uroven.CHYBA -> Danger
}

@Composable
private fun IkonaOblasti(o: OblastNastaveni, ikona: ImageVector = o.ikona, barva: Color = o.barva, velikost: Int = 40) {
    Box(
        Modifier.size(velikost.dp).clip(TVAR_IKONY).background(barva.copy(alpha = .16f)),
        contentAlignment = Alignment.Center,
    ) { Icon(ikona, contentDescription = null, tint = barva, modifier = Modifier.size((velikost * 0.55f).dp)) }
}

@Composable
fun MrizkaNastaveni(
    souhrn: (OblastNastaveni) -> Souhrn,
    onOpen: (OblastNastaveni) -> Unit,
    paticka: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pismo = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    ) {
        Text(
            t("Nastavení"),
            style = MaterialTheme.typography.headlineSmall,
            color = TextHi,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp).semantics { heading() },
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {

            val naPismo = maxWidth / pismo
            val sloupcu = when {
                naPismo >= 600.dp -> 3
                naPismo >= 270.dp -> 2
                else -> 1
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OblastNastaveni.entries.chunked(sloupcu).forEach { radek ->
                    Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        radek.forEach { o ->
                            val m = Modifier.weight(1f).fillMaxHeight()
                            if (sloupcu == 1) RadekOblasti(o, souhrn(o), m) { onOpen(o) }
                            else DlazdiceOblasti(o, souhrn(o), m) { onOpen(o) }
                        }
                        repeat(sloupcu - radek.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        paticka()
    }
}

@Composable
private fun DlazdiceOblasti(o: OblastNastaveni, s: Souhrn, modifier: Modifier, onClick: () -> Unit) {
    val upozorneni = s.uroven == Uroven.POZOR || s.uroven == Uroven.CHYBA
    Column(
        modifier
            .heightIn(min = 120.dp)
            .clip(TVAR_DLAZDICE)
            .background(Surface1)
            .border(1.dp, if (upozorneni) barvaUrovne(s.uroven).copy(alpha = .45f) else Outline1, TVAR_DLAZDICE)
            .clickable(role = Role.Button, onClickLabel = t("Otevřít"), onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (s.uroven == Uroven.CHYBA) IkonaOblasti(o, Icons.Rounded.ReportProblem, Danger) else IkonaOblasti(o)
            Spacer(Modifier.weight(1f))
            if (s.uroven != Uroven.NORMAL) Box(
                Modifier.padding(top = 4.dp).size(10.dp).clip(CircleShape).background(barvaUrovne(s.uroven))
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            o.nazev, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextHi,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            s.text, style = MaterialTheme.typography.bodySmall,
            color = if (s.uroven == Uroven.NORMAL) TextLow else barvaUrovne(s.uroven),
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RadekOblasti(o: OblastNastaveni, s: Souhrn, modifier: Modifier, onClick: () -> Unit) {
    val upozorneni = s.uroven == Uroven.POZOR || s.uroven == Uroven.CHYBA
    Row(
        modifier
            .heightIn(min = 72.dp)
            .clip(TVAR_DLAZDICE)
            .background(Surface1)
            .border(1.dp, if (upozorneni) barvaUrovne(s.uroven).copy(alpha = .45f) else Outline1, TVAR_DLAZDICE)
            .clickable(role = Role.Button, onClickLabel = t("Otevřít"), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (s.uroven == Uroven.CHYBA) IkonaOblasti(o, Icons.Rounded.ReportProblem, Danger) else IkonaOblasti(o)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(o.nazev, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextHi)
            Text(
                s.text, style = MaterialTheme.typography.bodySmall,
                color = if (s.uroven == Uroven.NORMAL) TextLow else barvaUrovne(s.uroven),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextLow)
    }
}

@Composable
fun PodstrankaNastaveni(
    o: OblastNastaveni,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    obsah: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = t("Zpět na Nastavení"), tint = TextHi)
            }
            IkonaOblasti(o, velikost = 32)
            Spacer(Modifier.width(12.dp))
            Text(
                o.nazev, style = MaterialTheme.typography.titleLarge, color = TextHi,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            obsah()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun VolbaPisatele(
    stav: ClaudePisar.PisarStav?,
    vybrana: String?,
    pisatel: ClaudePisar.Pisatel,
    pracuje: Boolean,
    pisarMistniZnamy: Boolean,
    onVyber: (String) -> Unit,
    onStahnout: () -> Unit,
) {
    val pismo = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(18.dp)).padding(14.dp),
    ) {
        Text(
            cz.promptlab.h3video.ui.theme.nadpisSekce(t(ClaudePisar.VOLBA_NAZEV)),
            style = cz.promptlab.h3video.ui.theme.nadpisSekceStyl,
            color = cz.promptlab.h3video.ui.theme.Vzhled.motiv.popisekBarva,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val vedleSebe = maxWidth / pismo >= 330.dp
            val claude: @Composable (Modifier) -> Unit = { m ->
                KartaPisatele(
                    nazev = t(ClaudePisar.VOLBA_CLAUDE), stitek = t(ClaudePisar.STITEK_PLACENY),
                    popis = t(ClaudePisar.VOLBA_CLAUDE_POPIS), vybrana = vybrana == ClaudePisar.CLAUDE,
                    nedostupna = ClaudePisar.claudeNedostupny(stav)?.let { t(it) }, pracuje = pracuje,

                    overitPriTuknuti = true, auto = stav?.auto == true,
                    akce = null, modifier = m,
                ) { onVyber(ClaudePisar.CLAUDE) }
            }
            val mistni: @Composable (Modifier) -> Unit = { m ->
                KartaPisatele(
                    nazev = t(ClaudePisar.VOLBA_MISTNI), stitek = t(ClaudePisar.STITEK_ZDARMA),
                    popis = t(ClaudePisar.VOLBA_MISTNI_POPIS), vybrana = vybrana == ClaudePisar.MISTNI,
                    nedostupna = ClaudePisar.mistniNedostupny(stav, pisarMistniZnamy)?.let { ClaudePisar.prelozDuvod(it) { d -> t(d) } },
                    pracuje = pracuje, auto = stav?.auto == true,
                    akce = if (ClaudePisar.nabidnoutStazeni(stav)) (t(ClaudePisar.STAHNOUT_V_MODELY) to onStahnout) else null,
                    modifier = m,
                ) { onVyber(ClaudePisar.MISTNI) }
            }
            if (vedleSebe) Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                claude(Modifier.weight(1f).fillMaxHeight())
                mistni(Modifier.weight(1f).fillMaxHeight())
            } else Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                claude(Modifier.fillMaxWidth())
                mistni(Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (pracuje || stav == null) {
                CircularProgressIndicator(Modifier.size(14.dp), color = Cyan, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(t("Zjišťuji na počítači…"), style = MaterialTheme.typography.bodySmall, color = TextMid)
            } else {
                val barva = if (stav.neovereno || pisatel == ClaudePisar.Pisatel.ZALOZNI) Amber else Ok
                Box(Modifier.size(8.dp).clip(CircleShape).background(barva))
                Spacer(Modifier.width(8.dp))
                Text(t(ClaudePisar.tedPise(pisatel, stav)), style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
        }
        if (stav?.auto == true && !pracuje) {
            Spacer(Modifier.height(4.dp))
            Text(t(ClaudePisar.AUTO_POPIS), style = MaterialTheme.typography.bodySmall, color = TextLow)
        }
    }
}

@Composable
private fun KartaPisatele(
    nazev: String,
    stitek: String,
    popis: String,
    vybrana: Boolean,
    nedostupna: String?,
    pracuje: Boolean,
    akce: Pair<String, () -> Unit>?,
    modifier: Modifier,

    overitPriTuknuti: Boolean = false,

    auto: Boolean = false,
    onClick: () -> Unit,
) {
    val tvar = RoundedCornerShape(16.dp)
    val lze = NastaveniSouhrn.kartaLzeTuknout(pracuje, nedostupna != null, overitPriTuknuti, vybrana, auto)
    val sede = nedostupna != null && !vybrana
    Column(
        modifier
            .heightIn(min = 96.dp)
            .clip(tvar)
            .background(if (vybrana) Violet.copy(alpha = .14f) else Surface2)
            .border(if (vybrana) 2.dp else 1.dp, if (vybrana) Violet else Outline1, tvar)
            .selectable(selected = vybrana, enabled = lze || vybrana, role = Role.RadioButton, onClick = { if (lze) onClick() })
            .semantics { if (nedostupna != null) stateDescription = nedostupna }
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (vybrana) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (vybrana) Violet else TextLow,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                nazev, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = if (sede) TextLow else TextHi, modifier = Modifier.weight(1f),
            )
            Text(
                stitek,
                style = MaterialTheme.typography.labelSmall,
                color = if (sede) TextLow else TextMid,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Outline1.copy(alpha = .6f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(popis, style = MaterialTheme.typography.bodySmall, color = if (sede) TextLow else TextMid)
        if (nedostupna != null) {
            Spacer(Modifier.height(8.dp))
            Text(nedostupna, style = MaterialTheme.typography.bodySmall, color = Amber)
        }
        if (akce != null) {
            Spacer(Modifier.height(10.dp))
            OutlineButton(akce.first, modifier = Modifier.fillMaxWidth(), color = Cyan) { akce.second() }
        }
    }
}
