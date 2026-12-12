package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.MusicRezim
import cz.promptlab.h3video.data.MusicScene
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextLow

@Composable
private fun PredlohaSekce(vm: MainViewModel, scene: MusicScene) {
    val chyba by vm.musicPredlohaChyba.collectAsStateWithLifecycle()
    val vyber = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        vm.pickMusicPredloha(it)
    }
    SectionCard(
        title = t("Nahrávka"),
        stav = scene.predloha?.name
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(
                text = if (scene.predloha == null) t("Vybrat nahrávku")
                else t("Vybrat jinou"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { vyber.launch("audio/*") },
            )
            if (scene.predloha != null) {
                OutlineButton(
                    text = t("Odebrat nahrávku"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.clearMusicPredloha() },
                )
            }
            chyba?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Amber)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        t("Převzít i akordy"),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Switch(
                    checked = scene.predlohaAkordy,
                    onCheckedChange = { vm.setMusicPredlohaAkordy(it) },
                    colors = switchColors(),
                )
            }
        }
    }
}

@Composable
fun MusicSection(vm: MainViewModel) {
    val scene by vm.music.collectAsStateWithLifecycle()

    val motory = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.MUSIC,
        cz.promptlab.h3video.data.MusicMotor.entries.toList()) { it.name }
    if (motory.size > 1) SectionCard(title = t("Model")) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillRow(
                items = motory,
                selected = scene.motor,
                label = { it.title },
                onSelect = { vm.setMusicMotor(it) },
            )
            Text(scene.motor.detail, style = MaterialTheme.typography.bodySmall, color = TextLow)
        }
    }

    if (scene.motor == cz.promptlab.h3video.data.MusicMotor.ACE_FLASH) {
        val odkazy = androidx.compose.ui.platform.LocalUriHandler.current
        Text(
            "ACE Music",
            style = MaterialTheme.typography.bodyMedium.copy(
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
            ),
            color = Cyan,
            modifier = Modifier
                .clickable { runCatching { odkazy.openUri("https://acemusic.ai") } }
                .padding(vertical = 4.dp),
        )
    }

    if (scene.motor.umiPredelat) run {
        SectionCard(
            title = t("Odkud vzít melodii"),
            subtitle = t("Buď si ji model vymyslí, nebo ji vezme z nahrávky, kterou mu dáš")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = MusicRezim.entries.toList(),
                    selected = scene.rezim,
                    label = { it.title },
                    onSelect = { vm.setMusicRezim(it) },
                )
            }
        }
        if (scene.predelava) PredlohaSekce(vm, scene)
    }

    SectionCard(
        title = t("Skladba"),
        subtitle = null
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(t("Styl"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                DarkTextField(
                    value = scene.styl,
                    onValueChange = { vm.setMusicStyl(it) },
                    placeholder = t("Žánr, nástroje, nálada, hlas zpěváka…"),
                    minHeight = 90.dp,
                    onClear = { vm.setMusicStyl("") },
                )

                ZadaniVylepsovac(vm, cz.promptlab.h3video.MainViewModel.PromptPole.HUDBA_STYL)
            }
            Column {
                Text(
                    t("Text písně (nepovinný)"),
                    style = MaterialTheme.typography.labelMedium, color = TextLow
                )
                Spacer(Modifier.height(8.dp))

                PolePodkladu(
                    value = scene.text,
                    onValueChange = { vm.setMusicText(it) },
                    placeholder = if (scene.motor == cz.promptlab.h3video.data.MusicMotor.ACE_FLASH)
                        t("Sloky a refrén v jazyce písně; prázdné = instrumentálka")
                    else t("Sloky a refrén anglicky; prázdné = instrumentálka"),
                    onClear = { vm.setMusicText("") },
                )
            }
        }
    }

    run {

        val presna = !scene.motor.delkaJeStrop
        SectionCard(
            title = if (presna) t("Délka písně") else t("Délka (nejvýše)"),
            trailing = {
                Text(
                    "${scene.delka} s",
                    style = MaterialTheme.typography.titleMedium, color = Cyan
                )
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Slider(
                    value = scene.delka.toFloat(),
                    onValueChange = { vm.setMusicMaxSeconds(it.toInt()) },
                    valueRange = scene.motor.minSeconds.toFloat()..scene.motor.maxSeconds.toFloat(),
                    colors = sliderColors()
                )
                if (presna) Text(
                    t("Píseň bude mít přesně tuhle délku — text jí má odpovídat. Tříminutová píseň ≈ dvě sloky, předrefrén, dva až tři refrény a bridge. Na krátký text model opakuje, na dlouhý ho přeskakuje."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!scene.predelava) SkladaciSekce(
            title = t("Plán skladby"),
            souhrn = scene.ucinnyPlan.title,
            klic = "plan-yue2",
        ) {

            PillRow(
                items = scene.motor.plany,
                selected = scene.ucinnyPlan,
                label = { it.title },
                onSelect = { vm.setMusicPlan(it) },
            )
        }
    }
}
