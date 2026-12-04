package cz.promptlab.h3video.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.comfy.ModelyServeru
import cz.promptlab.h3video.comfy.ZajisteniModelu
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextMid

@Composable
fun LicenceModeluDialog(
    licence: List<ModelyServeru.Licence>,
    onSouhlas: () -> Unit,
    onZrusit: () -> Unit,
) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onZrusit,
        title = { Text(t(ZajisteniModelu.LICENCE_NADPIS)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(t(ZajisteniModelu.LICENCE_TEXT), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                licence.forEach { l ->
                    Spacer(Modifier.height(12.dp))
                    Text(t(l.nazev), color = TextHi, style = MaterialTheme.typography.titleSmall)
                    if (l.mimoUzemi.isNotEmpty()) Text(
                        t(ModelyServeru.NEPLATI_V).format(l.mimoUzemi.joinToString(", ")), color = Amber,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (l.odkaz.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri(l.odkaz) } }) {
                        Text(t(ModelyServeru.TEXT_LICENCE), color = Cyan)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSouhlas) { Text(t(ZajisteniModelu.SOUHLASIM_A_STAHNOUT)) } },
        dismissButton = { TextButton(onClick = onZrusit) { Text(t(ModelyServeru.ZRUSIT)) } },
    )
}
