package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.data.TitulkyCasy
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid

class TitulkyCasyUi(
    val radky: List<TitulkyCasy.Radek>,

    val delkaFilmu: Double,
    val onZmena: (index: Int, od: Double, doS: Double) -> Unit,
    val onVratit: () -> Unit,
    val onUlozitSrt: () -> Unit,
) {
    val problemy: List<TitulkyCasy.Problem> get() = TitulkyCasy.kontrola(radky, delkaFilmu)
}

fun titulkyCasyUi(
    vm: cz.promptlab.h3video.MainViewModel,
    item: cz.promptlab.h3video.data.VideoItem,
    historie: List<cz.promptlab.h3video.data.VideoItem>,
): TitulkyCasyUi? {
    val plan = cz.promptlab.h3video.data.FilmVerze.planDialogu(item, historie) ?: return null
    val koren = cz.promptlab.h3video.data.FilmVerze.korenItem(item, historie)
    val delka = (if (koren.filmSekundy > 0f) koren.filmSekundy else koren.seconds).toDouble()
    return TitulkyCasyUi(
        radky = TitulkyCasy.radky(plan, koren.casyTitulku),
        delkaFilmu = delka,
        onZmena = { i, od, doS -> vm.setCasTitulku(item, i, od, doS) },
        onVratit = { vm.vratCasyTitulku(item) },
        onUlozitSrt = { vm.ulozTitulkyFilmuSrt(item) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TitulkyCasyEditor(ui: TitulkyCasyUi, poziceS: (() -> Double)?) {
    val problemy = ui.problemy
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ui.radky.forEach { r ->
            val moje = problemy.filter { it.index == r.index }
            val chyba = moje.any { it.druh == TitulkyCasy.Druh.CHYBA }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Surface1)
                    .border(1.dp, if (chyba) Danger else if (moje.isNotEmpty()) Amber else Outline1, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    (if (r.kdo.isNotBlank()) "${r.kdo}: " else "") + r.text,
                    style = MaterialTheme.typography.bodySmall, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                RadekCasu(t("Začátek"), r.od, r.rucne, poziceS,
                    { ui.onZmena(r.index, it, r.doS) })
                RadekCasu(t("Konec"), r.doS, r.rucne, poziceS,
                    { ui.onZmena(r.index, r.od, it) })
                moje.forEach {
                    Text(t(it.zprava), style = MaterialTheme.typography.bodySmall,
                        color = if (it.druh == TitulkyCasy.Druh.CHYBA) Danger else Amber)
                }
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlineButton(t("Uložit titulky (.srt)"), color = TextMid, onClick = ui.onUlozitSrt)
            if (ui.radky.any { it.rucne }) OutlineButton(t("Vrátit původní"), color = TextMid, onClick = ui.onVratit)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadekCasu(
    nazev: String,
    cas: Double,
    rucne: Boolean,
    poziceS: (() -> Double)?,
    onCas: (Double) -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(nazev, style = MaterialTheme.typography.labelMedium, color = TextLow,
            modifier = Modifier.align(Alignment.CenterVertically).widthIn(min = 64.dp))
        MaleTlacitko(t("−0,1")) { onCas(TitulkyCasy.posun(cas, -TitulkyCasy.KROK_S)) }
        Text(
            TitulkyCasy.cas(cas),
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = if (rucne) Cyan else TextHi,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.CenterVertically).widthIn(min = 64.dp),
        )
        MaleTlacitko(t("+0,1")) { onCas(TitulkyCasy.posun(cas, TitulkyCasy.KROK_S)) }
        if (poziceS != null) MaleTlacitko(t("= teď")) { onCas(TitulkyCasy.posun(poziceS(), 0.0)) }
    }
}

@Composable
private fun MaleTlacitko(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 40.dp)
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Surface2)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = Cyan, maxLines = 1)
    }
}
