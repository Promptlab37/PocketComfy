package cz.promptlab.h3video.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.Koncepty
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.*

internal fun textPred(zmeneno: Long, ted: Long = System.currentTimeMillis()): String {
    val min = ((ted - zmeneno) / 60_000L).coerceAtLeast(0L)
    return when {
        min < 1 -> t("právě teď")
        min < 60 -> t("před %d min").format(min)
        min < 48 * 60 -> t("před %d h").format(min / 60)
        else -> t("před %d dny").format(min / (24 * 60))
    }
}

@Composable
fun RozpracovaneKarty(vm: MainViewModel) {
    val nabidka by vm.konceptNabidka.collectAsStateWithLifecycle()
    val naposledy by vm.konceptyNaposledy.collectAsStateWithLifecycle()
    val params by vm.params.collectAsStateWithLifecycle()

    val prevzata = params.mode == cz.promptlab.h3video.data.Mode.SBLIST && cz.promptlab.h3video.doplnek.DoplnekKaret.prevzal(vm)
    nabidka?.takeIf { it.karta == params.mode.name && !prevzata }?.let { k -> PruhKonceptu(k, vm) }

    val chyba by vm.konceptChyba.collectAsStateWithLifecycle()

    val znovu by vm.znovuZprava.collectAsStateWithLifecycle()
    listOfNotNull(
        chyba?.let { it to { vm.zavriKonceptChybu() } },
        znovu?.let { it to { vm.zavriZnovuZpravu() } },
    ).forEach { (text, zavri) ->
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Amber.copy(alpha = 0.10f))
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text, style = MaterialTheme.typography.bodySmall, color = TextHi,
                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
            )
            KrizekOdebrat(onClick = zavri, popis = t("Zavřít"), barva = TextMid)
        }
    }
    val jine = naposledy.filter { it.karta != params.mode.name }
    if (jine.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, null, Modifier.size(14.dp), TextMid)
                Text(t("Naposledy rozpracované"), style = MaterialTheme.typography.labelMedium, color = TextMid)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in jine) {
                    val mode = Mode.entries.firstOrNull { it.name == s.karta } ?: continue
                    Row(
                        Modifier
                            .widthIn(max = 260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(BorderStroke(1.dp, Outline1), RoundedCornerShape(14.dp))
                            .background(Surface1)
                            .clickable { vm.otevriRozpracovane(s) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(ikonaZdroje(s.zdroj), null, Modifier.size(16.dp), Cyan)
                        Column {
                            Text(
                                mode.title + " · " + textPred(s.zmeneno),
                                style = MaterialTheme.typography.labelMedium, color = TextHi, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (s.popis.isNotBlank()) Text(
                                s.popis, style = MaterialTheme.typography.bodySmall, color = TextMid,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ikonaZdroje(zdroj: String) = when (zdroj) {
    Koncepty.ZDROJ_WEB -> Icons.Default.Computer
    Koncepty.ZDROJ_ASISTENT -> Icons.Default.AutoAwesome
    else -> Icons.Default.PhoneAndroid
}

private fun vetaPruhu(zdroj: String): String = when (zdroj) {
    Koncepty.ZDROJ_WEB -> t("Pokračovat v tom, co jsi dělal na počítači (%s)?")
    Koncepty.ZDROJ_ASISTENT -> t("Pokračovat v zadání, které připravil Asistent (%s)?")
    else -> t("Pokračovat v tom, co jsi dělal na jiném telefonu (%s)?")
}

@Composable
private fun PruhKonceptu(k: Koncepty.Koncept, vm: MainViewModel) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, Amber.copy(alpha = 0.5f)), RoundedCornerShape(16.dp))
            .background(Surface1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(ikonaZdroje(k.zdroj), null, Modifier.size(18.dp), Amber)
            Column(Modifier.weight(1f)) {
                Text(
                    vetaPruhu(k.zdroj).format(textPred(k.zmeneno)),
                    style = MaterialTheme.typography.bodyMedium, color = TextHi,
                )
                if (k.popis.isNotBlank()) Text(
                    "„" + k.popis + "“", style = MaterialTheme.typography.bodySmall, color = TextMid,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(t("Pokračovat"), modifier = Modifier.weight(1f), color = TextHi, onClick = { vm.pokracovatKoncept() })
            OutlineButton(t("Zahodit"), modifier = Modifier.weight(1f), onClick = { vm.zahoditKoncept() })
        }
    }
}
