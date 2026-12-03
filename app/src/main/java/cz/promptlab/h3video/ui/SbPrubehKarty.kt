package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.MainViewModel.FazePrepisu
import cz.promptlab.h3video.data.SbBehKarty
import cz.promptlab.h3video.data.SbNamlouvani
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlinx.coroutines.delay

@Composable
fun sbBehKarty(vm: MainViewModel): SbBehKarty.Beh? {
    val stav by vm.rewriteState.collectAsStateWithLifecycle()
    val behOd by vm.sbBehOd.collectAsStateWithLifecycle()
    val akce by vm.sbAkce.collectAsStateWithLifecycle()
    val plan by vm.planAkce.collectAsStateWithLifecycle()
    val prubeh by vm.prubehPrepisu.collectAsStateWithLifecycle()
    val namlouvani by vm.sbNamlouvaniPrubeh.collectAsStateWithLifecycle()
    val busy = (stav as? MainViewModel.RewriteState.Busy)?.takeIf { it.druh == MainViewModel.PraceNaPromptu.VYLEPSENI }

    val druh = if (busy != null && behOd > 0L && akce != null) vm.druhSbBehu() else null
    val krokText = plan?.let { popisKroku(it) }
    val nadpis = when (prubeh.faze) {
        FazePrepisu.START -> prubeh.poznamka ?: t("Zapínám ComfyUI na počítači")
        FazePrepisu.NEDOSTUPNY -> t("Server neodpovídá, zkouším znovu")
        FazePrepisu.FRONTA -> t("Čekám ve frontě serveru — před tebou %d").format(prubeh.predTebou)
        FazePrepisu.MODEL -> krokText?.let { it + " · " + t("načítám model") } ?: t("Načítám jazykový model")
        else -> krokText
    }
    return SbBehKarty.beh(druh, busy?.od ?: behOd, plan?.kroky, nadpis, namlouvani)
}

@Composable
private fun rememberTed(od: Long): Long {
    var ted by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(od) {
        while (true) {
            ted = System.currentTimeMillis()
            delay(1000)
        }
    }
    return ted
}

@Composable
fun SbPrubehPanel(vm: MainViewModel, beh: SbBehKarty.Beh, kompaktni: Boolean) {
    val ted = rememberTed(beh.od)
    val detail = SbBehKarty.detail(beh, ted)
    val tvar = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(tvar)
            .background(Surface2)
            .border(1.dp, Amber.copy(alpha = .55f), tvar)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = if (kompaktni) 8.dp else 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Amber, strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {

                Text(
                    if (kompaktni) beh.nadpis + " · " + detail else beh.nadpis,
                    style = MaterialTheme.typography.bodyMedium, color = TextHi,
                    maxLines = if (kompaktni) 1 else 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (!kompaktni) Text(detail, style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
            if (beh.zastavit) Text(
                t("Zastavit"),
                style = MaterialTheme.typography.labelLarge,
                color = Amber,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { vm.zastavPrepis() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) else Spacer(Modifier.width(10.dp))
        }
        if (!kompaktni) SbBehKarty.podil(beh)?.let { podil ->
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { podil },
                color = Amber,
                trackColor = Outline1,
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
            )
        }
    }
}

private fun barva(u: SbBehKarty.Uroven): Color = when (u) {
    SbBehKarty.Uroven.OK -> Ok
    SbBehKarty.Uroven.POZOR -> Amber
    SbBehKarty.Uroven.CHYBA -> Danger
}

@Composable
fun SbVysledekRadek(vm: MainViewModel) {
    val v by vm.sbVysledek.collectAsStateWithLifecycle()
    val vysledek = v ?: return
    val b = barva(vysledek.uroven)
    val tvar = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(tvar)
            .background(Surface2)
            .border(1.dp, b.copy(alpha = .6f), tvar)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when (vysledek.uroven) {
                SbBehKarty.Uroven.OK -> Icons.Default.CheckCircle
                SbBehKarty.Uroven.POZOR -> Icons.Default.Warning
                SbBehKarty.Uroven.CHYBA -> Icons.Default.ErrorOutline
            },
            null, Modifier.size(18.dp), b,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            vysledek.text,
            style = MaterialTheme.typography.bodySmall,
            color = if (vysledek.uroven == SbBehKarty.Uroven.CHYBA) Danger else TextHi,

            modifier = Modifier.weight(1f)
                .heightIn(max = 160.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(onClick = { vm.zavriSbVysledek() }) {
            Icon(Icons.Default.Close, t("Zavřít"), Modifier.size(18.dp), TextMid)
        }
    }
}

@Composable
fun SbPrubehUKroku(vm: MainViewModel, krok: Int) {
    val beh = sbBehKarty(vm)
    val namlouvani by vm.sbNamlouvaniPrubeh.collectAsStateWithLifecycle()
    val vysledek by vm.sbVysledek.collectAsStateWithLifecycle()

    val text = when {
        beh != null && beh.druh.krokKarty == krok -> beh.nadpis
        krok == 3 && namlouvani != null -> namlouvani?.let { SbNamlouvani.faze(it) }
        else -> null
    }
    if (text != null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            CircularProgressIndicator(Modifier.size(14.dp), color = Amber, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = TextMid)
        }
        return
    }
    val v = vysledek?.takeIf { beh == null && it.druh.krokKarty == krok } ?: return
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Icon(
            when (v.uroven) {
                SbBehKarty.Uroven.OK -> Icons.Default.CheckCircle
                SbBehKarty.Uroven.POZOR -> Icons.Default.Warning
                SbBehKarty.Uroven.CHYBA -> Icons.Default.ErrorOutline
            },
            null, Modifier.size(14.dp), barva(v.uroven),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            v.text, style = MaterialTheme.typography.bodySmall,
            color = if (v.uroven == SbBehKarty.Uroven.CHYBA) MaterialTheme.colorScheme.error else TextLow,
        )
    }
}
