package cz.promptlab.h3video.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.data.OblibenaZadani
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextMid

class OblibenaAkce(
    val seznam: List<OblibenaZadani.Polozka>,
    val uloz: (nazev: String, text: String) -> Unit,
    val smaz: (id: String) -> Unit,
    val vrat: (OblibenaZadani.Polozka, misto: Int) -> Unit,
)

val LocalOblibenaZadani = compositionLocalOf<OblibenaAkce?> { null }

@Composable
fun OblibenaTlacitko(hodnota: String, naVlozeni: (String) -> Unit) {
    val akce = LocalOblibenaZadani.current ?: return
    var otevreno by remember { mutableStateOf(false) }
    var pojmenovat by remember { mutableStateOf(false) }

    var smazana by remember { mutableStateOf<Pair<OblibenaZadani.Polozka, Int>?>(null) }

    IconButton(onClick = { smazana = null; otevreno = true }) {
        Icon(Icons.Default.StarBorder, contentDescription = t("Oblíbená zadání"), modifier = Modifier.size(20.dp), tint = TextMid)
    }
    DropdownMenu(
        expanded = otevreno, onDismissRequest = { otevreno = false },
        modifier = Modifier.widthIn(min = 260.dp, max = 320.dp).heightIn(max = 440.dp),
    ) {
        Text(
            t("Oblíbená zadání"), style = MaterialTheme.typography.labelMedium, color = TextMid,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        DropdownMenuItem(
            text = { Text(t("Uložit jako oblíbené"), color = if (hodnota.isBlank()) TextMid else Cyan) },
            enabled = hodnota.isNotBlank(),
            onClick = { otevreno = false; pojmenovat = true },
        )
        HorizontalDivider()
        Text(
            t("Vložit oblíbené"), style = MaterialTheme.typography.labelMedium, color = TextMid,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        smazana?.let { (p, misto) ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t("Smazáno"), style = MaterialTheme.typography.bodyMedium, color = TextMid, modifier = Modifier.weight(1f))
                TextButton(onClick = { akce.vrat(p, misto); smazana = null }) { Text(t("Vrátit"), color = Cyan) }
            }
        }
        if (akce.seznam.isEmpty() && smazana == null) Text(
            t("Zatím nic uloženého."), style = MaterialTheme.typography.bodyMedium, color = TextMid,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
        akce.seznam.forEachIndexed { i, p ->
            DropdownMenuItem(
                text = {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(p.nazev, style = MaterialTheme.typography.bodyMedium, color = TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.text, style = MaterialTheme.typography.bodySmall, color = TextMid, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                onClick = { otevreno = false; naVlozeni(p.text) },
                trailingIcon = {
                    IconButton(onClick = { smazana = p to i; akce.smaz(p.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = t("Smazat"), modifier = Modifier.size(20.dp), tint = TextMid)
                    }
                },
            )
        }
    }

    if (pojmenovat) {
        var nazev by remember { mutableStateOf(OblibenaZadani.navrhNazvu(hodnota)) }
        AlertDialog(
            onDismissRequest = { pojmenovat = false },
            title = { Text(t("Uložit jako oblíbené")) },
            text = {
                DarkTextField(
                    value = nazev, onValueChange = { nazev = it.take(OblibenaZadani.MAX_NAZEV) },
                    placeholder = t("Název"), minHeight = 48.dp, singleLine = true, onClear = { nazev = "" },
                )
            },
            confirmButton = { TextButton(onClick = { akce.uloz(nazev, hodnota); pojmenovat = false }) { Text(t("Uložit")) } },
            dismissButton = { TextButton(onClick = { pojmenovat = false }) { Text(t("Zrušit")) } },
        )
    }
}
