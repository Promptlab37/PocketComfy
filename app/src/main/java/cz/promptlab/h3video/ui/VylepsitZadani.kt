package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.Violet

typealias VylepsitZadaniTexty = cz.promptlab.h3video.data.VylepseniZadani

@Composable
fun VylepsitZadaniPrepinac(
    zapnuto: Boolean,
    popis: String = t(VylepsitZadaniTexty.POPIS_AUTO),
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = zapnuto, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.AutoAwesome, null, Modifier.size(20.dp), tint = Cyan)
        Column(Modifier.weight(1f)) {
            Text(t(VylepsitZadaniTexty.NAZEV_AUTO), style = MaterialTheme.typography.bodyMedium)
            Text(popis, style = MaterialTheme.typography.bodySmall, color = TextLow)
        }

        Switch(checked = zapnuto, onCheckedChange = null, colors = switchColors())
    }
}

@Composable
fun VylepsitZadaniTlacitko(bezi: Boolean, enabled: Boolean = true, onClick: () -> Unit) = OutlineButton(
    if (bezi) t(VylepsitZadaniTexty.NAZEV_BEZI) else t(VylepsitZadaniTexty.NAZEV),
    color = Cyan,
    enabled = enabled,
    icon = { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(18.dp), tint = if (enabled) Cyan else TextLow) },
    onClick = onClick,
)

@Composable
private fun JenPrelozitAkce(bezi: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Translate, null, Modifier.size(16.dp), tint = if (enabled) Violet else TextLow)
        Text(
            if (bezi) t(VylepsitZadaniTexty.PREKLADAM) else t(VylepsitZadaniTexty.JEN_PRELOZIT),
            style = MaterialTheme.typography.labelLarge, color = if (enabled) Violet else TextLow,
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ZadaniVylepsovac(
    vm: MainViewModel,
    pole: MainViewModel.PromptPole,

    vylepsit: (() -> Unit)? = null,

    prepinac: Pair<Boolean, (Boolean) -> Unit>? = null,
    popis: String = t(VylepsitZadaniTexty.POPIS),

    dalsiPole: List<MainViewModel.PromptPole> = emptyList(),

    jenPrelozit: Boolean = true,

    mezera: androidx.compose.ui.unit.Dp = 10.dp,
    vratit: () -> Unit = { vm.vratPuvodni(listOf(pole) + dalsiPole) },
) {
    val stav by vm.rewriteState.collectAsStateWithLifecycle()
    val vsechnaPole = listOf(pole) + dalsiPole
    val puvodniMapa = vm.puvodniPrompty.collectAsStateWithLifecycle().value
    val puvodni = vsechnaPole.firstNotNullOfOrNull { puvodniMapa[it] }

    val pracePole by vm.pracePole.collectAsStateWithLifecycle()
    val moje = pracePole.isEmpty() || pracePole.any { it in vsechnaPole }
    val druh = (stav as? MainViewModel.RewriteState.Busy)?.druh
    val beziVylepseni = moje && druh == MainViewModel.PraceNaPromptu.VYLEPSENI
    val beziPreklad = moje && druh == MainViewModel.PraceNaPromptu.PREKLAD
    val volno = druh == null
    val jenPreklad = vylepsit == null && prepinac == null
    val prelozit = { vm.prelozPrompty(vsechnaPole) }

    Column(Modifier.fillMaxWidth().padding(top = mezera)) {
        if (prepinac != null) {
            VylepsitZadaniPrepinac(prepinac.first, t(VylepsitZadaniTexty.POPIS_AUTO), prepinac.second)
            Spacer(Modifier.height(4.dp))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {

            when {
                vylepsit != null -> {
                    VylepsitZadaniTlacitko(beziVylepseni, enabled = volno) {
                        vm.oznacPracePole(vsechnaPole)
                        vylepsit()
                    }
                    if (jenPrelozit) JenPrelozitAkce(beziPreklad, volno, prelozit)
                }
                jenPreklad -> OutlineButton(
                    when {
                        beziPreklad -> t(VylepsitZadaniTexty.PREKLADAM)
                        dalsiPole.isNotEmpty() -> t(VylepsitZadaniTexty.PRELOZIT_VSE)
                        else -> t(VylepsitZadaniTexty.PRELOZIT)
                    },
                    color = Violet,
                    enabled = volno,
                    icon = { Icon(Icons.Filled.Translate, null, Modifier.size(18.dp), tint = if (volno) Violet else TextLow) },
                    onClick = prelozit,
                )

                prepinac?.first == false && jenPrelozit -> JenPrelozitAkce(beziPreklad, volno, prelozit)
            }
            if (volno && puvodni != null) VratitPuvodniTlacitko(vratit)
        }
        if (vylepsit != null) {
            Text(popis, style = MaterialTheme.typography.bodySmall, color = TextLow, modifier = Modifier.padding(top = 6.dp))
        }
        if (moje) {
            PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.VYLEPSENI, Cyan)
            PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.PREKLAD, Violet)
        }
        (stav as? MainViewModel.RewriteState.Fail)?.takeIf { moje }?.let {
            Spacer(Modifier.height(4.dp))
            Text(it.message, style = MaterialTheme.typography.bodySmall, color = Danger)
        }
    }
}

@Composable
fun PouziteZadani(vylepsene: String, puvodni: String, modifier: Modifier = Modifier) {
    var otevreno by androidx.compose.runtime.saveable.rememberSaveable(vylepsene) { androidx.compose.runtime.mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(14.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { otevreno = !otevreno }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {

            Icon(Icons.Filled.Description, null, Modifier.size(18.dp), tint = TextLow)
            Text(t(VylepsitZadaniTexty.POUZITE_ZADANI), style = MaterialTheme.typography.labelLarge, color = TextHi, modifier = Modifier.weight(1f))
            Icon(
                if (otevreno) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                null, Modifier.size(20.dp), tint = TextLow,
            )
        }
        if (otevreno) Column(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ZadaniSKopirovanim(t(VylepsitZadaniTexty.VYLEPSENE), vylepsene)
            if (puvodni.isNotBlank()) ZadaniSKopirovanim(t(VylepsitZadaniTexty.PUVODNI), puvodni)
        }
    }
}

@Composable
private fun ZadaniSKopirovanim(nadpis: String, text: String) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nadpis, style = MaterialTheme.typography.labelMedium, color = TextLow, modifier = Modifier.weight(1f))
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) {
                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("PocketComfy", text))

                        if (android.os.Build.VERSION.SDK_INT < 33) {
                            android.widget.Toast.makeText(ctx, t(VylepsitZadaniTexty.ZKOPIROVANO), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp), tint = Cyan)
                Text(t(VylepsitZadaniTexty.KOPIROVAT), style = MaterialTheme.typography.labelMedium, color = Cyan)
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextMid)
    }
}
