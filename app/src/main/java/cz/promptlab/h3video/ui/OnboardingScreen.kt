package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextMid

@Composable
fun OnboardingScreen(vm: MainViewModel) {
    val server by vm.server.collectAsStateWithLifecycle()
    val check by vm.check.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            t("Vítej v PocketComfy"),
            style = MaterialTheme.typography.headlineSmall,
            color = TextHi,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))
        Text(
            t("Appka je ovládání pro tvůj počítač — všechno se generuje na ") +
                t("tvé grafické kartě, nikam jinam se nic neposílá.") + "\n\n" +
                t("1. Na počítači s grafikou NVIDIA nainstaluj PocketComfy ") +
                t("(návod: github.com/Promptlab37/PocketComfy).") + "\n" +
                t("2. Na počítači i v telefonu zapni Tailscale přihlášený stejným ") +
                t("účtem — pak appka funguje doma i na cestách.") + "\n" +
                t("3. Sem vlož adresu pro appku. Najdeš ji na počítači ve webu ") +
                t("PocketComfy (http://127.0.0.1:8197) v Nastavení; stačí i samotná IP ") +
                t("z Tailscale, port appka dohledá."),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMid
        )
        Spacer(Modifier.height(24.dp))
        DarkTextField(
            value = server,
            onValueChange = { vm.setServer(it) },
            placeholder = "http://100.x.y.z:8197",
            minHeight = 58.dp,
            singleLine = true,
        )
        Spacer(Modifier.height(14.dp))
        GradientButton(
            if (check.checking) t("Zkouším spojení…") else t("Otestovat spojení"),
            enabled = !check.checking && server.isNotBlank(),
            onClick = { vm.testServer() }
        )

        if (check.checking) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                Text(
                    t("  Připojuji se…"),
                    style = MaterialTheme.typography.bodySmall, color = TextMid
                )
            }
        }
        check.ok?.let { ok ->
            Spacer(Modifier.height(14.dp))
            VysledekRamecek(ok = ok, text = check.message)
        }

        Spacer(Modifier.height(24.dp))
        if (check.ok == true) {
            GradientButton(t("Vstoupit do appky"), onClick = { vm.finishOnboarding() })
        } else {

            OutlineButton(
                t("Pokračovat bez testu"),
                modifier = Modifier.fillMaxWidth(),
                enabled = server.isNotBlank(),
                onClick = { if (server.isNotBlank()) vm.finishOnboarding() }
            )
        }
    }
}
