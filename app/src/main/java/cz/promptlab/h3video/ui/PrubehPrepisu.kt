package cz.promptlab.h3video.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.MainViewModel.FazePrepisu
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlinx.coroutines.delay

internal fun minSek(s: Long): String = "%d:%02d".format(s / 60, s % 60)

@Composable
fun PrubehPrepisu(
    vm: MainViewModel,
    druh: MainViewModel.PraceNaPromptu = MainViewModel.PraceNaPromptu.VYLEPSENI,
    barva: Color = Cyan,
) {
    val stav by vm.rewriteState.collectAsStateWithLifecycle()
    val busy = (stav as? MainViewModel.RewriteState.Busy)?.takeIf { it.druh == druh } ?: return
    val prubeh by vm.prubehPrepisu.collectAsStateWithLifecycle()
    val napsano by vm.rewriteProgress.collectAsStateWithLifecycle()
    val planVm by vm.planAkce.collectAsStateWithLifecycle()

    val plan = platnyPlan(planVm, busy.od)

    var podilMinule by remember(busy.od) { mutableFloatStateOf(0f) }

    var ted by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(busy.od) {
        while (true) {
            ted = System.currentTimeMillis()
            delay(1000)
        }
    }

    val nadpis = when (prubeh.faze) {
        FazePrepisu.START -> prubeh.poznamka ?: t("Zapínám ComfyUI na počítači")
        FazePrepisu.PRIPRAVA -> t("Posílám zadání na server")
        FazePrepisu.FOTKY -> t("Nahrávám fotku na server")
        FazePrepisu.NEDOSTUPNY -> t("Server neodpovídá, zkouším znovu")
        FazePrepisu.FRONTA -> t("Čekám ve frontě serveru — před tebou %d").format(prubeh.predTebou)
        FazePrepisu.MODEL -> t("Načítám jazykový model")
        FazePrepisu.PSANI -> t("Píšu zadání")
    }
    val krokText = plan?.let { popisKroku(it) }
    val nadpisAkce = if (krokText != null && prubeh.faze != FazePrepisu.FRONTA && prubeh.faze != FazePrepisu.START) {
        if (prubeh.faze == FazePrepisu.MODEL) krokText + " · " + t("načítám model") else krokText
    } else nadpis
    val hotovo = plan?.let { hotoveKroky(it) }
    val detail = buildString {
        hotovo?.takeIf { it.second > 1 }?.let { (h, z) ->
            append(t("hotovo %d/%d").format(h, z))
            append(" · ")
        }
        val krokS = uplynuloKroku(ted, busy.od, plan)
        if (krokS != null && (hotovo?.second ?: 0) > 1) {
            append(t("krok %s").format(minSek(krokS)))
            append(" · ")
            append(t("celkem %s").format(minSek(uplynuloAkce(ted, busy.od))))
        } else {
            append(t("uběhlo %s").format(minSek(uplynuloAkce(ted, busy.od))))
        }
        napsano?.let { (kolik, _) ->
            append(" · ")
            append(t("napsáno %d").format(kolik))
        }
    }
    val podil = hotovo?.takeIf { it.second > 1 }?.let { (h, z) -> maxOf(podilMinule, h.toFloat() / z) }
    podil?.let { p -> SideEffect { podilMinule = p } }

    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        CircularProgressIndicator(Modifier.size(18.dp), color = barva, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(nadpisAkce, style = MaterialTheme.typography.bodySmall, color = TextMid)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = TextLow)
        }

        Text(
            t("Zastavit"),
            style = MaterialTheme.typography.labelLarge,
            color = barva,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable { vm.zastavPrepis() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
    podil?.let { p ->
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { p },
            color = barva,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun platnyPlan(plan: MainViewModel.PlanAkce?, akceOd: Long): MainViewModel.PlanAkce? =
    plan?.takeIf { it.zacatek >= akceOd }

internal fun uplynuloAkce(ted: Long, akceOd: Long): Long = ((ted - akceOd) / 1000).coerceAtLeast(0)

internal fun uplynuloKroku(ted: Long, akceOd: Long, plan: MainViewModel.PlanAkce?): Long? {
    val pl = platnyPlan(plan, akceOd) ?: return null
    if (pl.krokZacatek <= 0L || pl.krokZacatek < akceOd) return null
    if (pl.kroky.getOrNull(pl.k)?.trvaniS != null) return null
    return ((ted - pl.krokZacatek) / 1000).coerceAtLeast(0)
}

internal fun hotoveKroky(pl: MainViewModel.PlanAkce): Pair<Int, Int> {
    val skutecne = pl.kroky.filterNot { it.predpoklad }
    return skutecne.count { it.trvaniS != null } to skutecne.size
}

internal fun popisKroku(pl: MainViewModel.PlanAkce): String? {
    if (pl.kroky.isEmpty()) return null
    val k = if (pl.kroky.getOrNull(pl.k)?.trvaniS != null && pl.k + 1 <= pl.kroky.lastIndex) pl.k + 1 else pl.k
    val krok = pl.kroky.getOrNull(k) ?: return null
    val stejne = pl.kroky.withIndex().filter { it.value.typ == krok.typ && !it.value.predpoklad }
    val poradi = stejne.indexOfFirst { it.index == k } + 1
    val zeStejnych = if (stejne.size > 1) " %d/%d".format(poradi, stejne.size) else ""
    return when (krok.typ) {
        cz.promptlab.h3video.data.TypKroku.CTENI_CELE -> t("Čtu storyboard")

        cz.promptlab.h3video.data.TypKroku.CTENI_RADEK -> t("Čtu podrobnosti storyboardu")
        cz.promptlab.h3video.data.TypKroku.PREPIS_USEKU -> t("Píšu zadání") + zeStejnych
        cz.promptlab.h3video.data.TypKroku.NAVRH -> t("Připravuji záběry")
        else -> if (pl.kroky.size > 1) t("Krok %d z %d").format(k + 1, pl.kroky.size) else null
    }
}
