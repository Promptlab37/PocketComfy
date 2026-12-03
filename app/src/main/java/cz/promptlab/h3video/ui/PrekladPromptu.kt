package cz.promptlab.h3video.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PrekladPromptu(
    vm: MainViewModel,
    pole: MainViewModel.PromptPole,
    popisek: String = t("🌐 Přeložit"),

    vylepseni: (@Composable () -> Unit)? = null,
) {
    val stav by vm.rewriteState.collectAsStateWithLifecycle()
    val puvodni = vm.puvodniPrompty.collectAsStateWithLifecycle().value[pole]

    val bezi = (stav as? MainViewModel.RewriteState.Busy)?.druh ==
        MainViewModel.PraceNaPromptu.PREKLAD

    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        vylepseni?.invoke()
        OutlineButton(
            if (bezi) t("Překládám…") else popisek,
            color = Violet,
        ) { if (!bezi) vm.prelozPrompt(pole) }
        if (!bezi && puvodni != null) {
            VratitPuvodniTlacitko { vm.vratPuvodni(pole) }
        }
    }
    PrubehPrepisu(vm, MainViewModel.PraceNaPromptu.PREKLAD, Violet)
    (stav as? MainViewModel.RewriteState.Fail)
        ?.takeIf { it.druh == MainViewModel.PraceNaPromptu.PREKLAD }?.let {
        Spacer(Modifier.height(4.dp))
        Text(it.message, style = MaterialTheme.typography.bodySmall, color = Danger)
    }
}
