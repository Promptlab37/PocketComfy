package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.TextMid

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PolePodkladu(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onClear: (() -> Unit)? = null,
    tlacitka: @Composable () -> Unit = {},
) {
    var celaObrazovka by rememberSaveable { mutableStateOf(false) }
    val hustota = LocalDensity.current

    val radek = with(hustota) { 20.sp.toDp() }
    val min = radek * RADKU_MIN + 32.dp
    val max = (LocalConfiguration.current.screenHeightDp * PODIL_VYSKY).dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DarkTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            minHeight = min,
            onClear = onClear,
            rostouci = true,
            maxHeight = max,
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlineButton(t("Celá obrazovka"), color = TextMid) { celaObrazovka = true }
            tlacitka()
        }
    }
    if (celaObrazovka) UpravaNaCelouObrazovku(
        text = value,
        placeholder = placeholder,
        onHotovo = { onValueChange(it); celaObrazovka = false },
        onZpet = { celaObrazovka = false },
    )
}

const val RADKU_MIN = 11

const val PODIL_VYSKY = 0.6f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpravaNaCelouObrazovku(
    text: String,
    placeholder: String,
    onHotovo: (String) -> Unit,
    onZpet: () -> Unit,
) {
    var upraveny by rememberSaveable { mutableStateOf(text) }
    val fokus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onZpet,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlineButton(t("Zpět"), color = TextMid) { onZpet() }
                GradientButton(t("Hotovo")) { onHotovo(upraveny) }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                DarkTextField(
                    value = upraveny,
                    onValueChange = { upraveny = it },
                    placeholder = placeholder,
                    minHeight = 0.dp,
                    onClear = { upraveny = "" },
                    vyplnit = true,
                    focusRequester = fokus,
                )
            }
        }
        LaunchedEffect(Unit) { runCatching { fokus.requestFocus() } }
    }
}
