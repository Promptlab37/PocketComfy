package cz.promptlab.h3video.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.H3ImagePanely
import cz.promptlab.h3video.data.H3ImageRezim
import cz.promptlab.h3video.data.H3ImageScene
import cz.promptlab.h3video.data.H3ImageTvar
import cz.promptlab.h3video.data.H3ImageVelikost
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.util.jakoBitmap

@Composable
fun H3ImageSection(vm: MainViewModel, rezim: H3ImageRezim) {
    val scene by vm.h3image.collectAsStateWithLifecycle()
    val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(rezim) {
        vm.updateH3Image { if (it.rezim != rezim || it.fotky.isNotEmpty()) it.copy(rezim = rezim, fotky = emptyList()) else it }
    }

    SectionCard(title = if (scene.storyboard) t("Děj storyboardu") else t("Zadání obrázku")) {
        Column {
            DarkTextField(
                value = scene.zadaniKarty,
                onValueChange = { v -> vm.updateH3Image { if (it.storyboard) it.copy(dej = v) else it.copy(prompt = v) } },
                placeholder = when {
                    scene.storyboard -> t("Pes najde v lese ztracenou holčičku a dovede ji domů")
                    scene.uprava -> t("Vyměň auto na <Picture 1> za růžový zmrzlinový vůz")
                    else -> t("Liška v zasněženém lese, ranní světlo")
                },
                minHeight = 110.dp,
                onClear = { vm.updateH3Image { if (it.storyboard) it.copy(dej = "") else it.copy(prompt = "") } },
            )

            if (scene.storyboard) ZadaniVylepsovac(
                vm, MainViewModel.PromptPole.H3DEJ,
                vylepsit = { vm.vylepsiH3ImagePrompt() },
                popis = t(VylepsitZadaniTexty.POPIS_DEJ),
                jenPrelozit = false,
            ) else {
                val par by vm.params.collectAsStateWithLifecycle()
                ZadaniVylepsovac(
                    vm, MainViewModel.PromptPole.H3IMAGE,
                    prepinac = par.obrazekVylepsit to { v -> vm.update { it.copy(obrazekVylepsit = v) } },
                )
            }
        }
    }

    H3ImageLoraSection(vm, scene)

    SectionCard(
        title = t("Rozlišení"),
        trailing = {
            Text(
                if (scene.uprava) t("podle fotky · %s").format(scene.velikost.label)
                else scene.rozmery.let { (w, h) -> "${w}×${h}" },
                style = MaterialTheme.typography.titleMedium, color = Cyan,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (scene.storyboard) {

                Column {
                    Text(t("Počet panelů"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = H3ImagePanely.entries.toList(),
                        selected = scene.panely,
                        label = { it.label },
                        onSelect = { v -> vm.updateH3Image { it.copy(panely = v) } },
                    )
                }
                Column {
                    Text(t("Tvar panelu"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = H3ImageTvar.entries.toList(),
                        selected = scene.tvarPanelu,
                        label = { it.title },
                        onSelect = { v -> vm.updateH3Image { it.copy(tvarPanelu = v) } },
                    )
                }
            } else {

                if (!scene.uprava) Column {
                    Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = H3ImageScene.POMERY,
                        selected = scene.aspect,
                        label = { it.label },
                        onSelect = { v -> vm.updateH3Image { it.copy(aspect = v) } },
                    )
                }
                Column {
                    Text(t("Velikost"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = H3ImageVelikost.entries.toList(),
                        selected = scene.velikost,
                        label = { it.label },
                        onSelect = { v -> vm.updateH3Image { it.copy(velikost = v) } },
                    )
                }
            }
        }
    }

    SectionCard(title = t("Seed")) {
        Column {
            EditToggleRow(t("Náhodný seed"), "", scene.nahodnySeed) { v -> vm.updateH3Image { it.copy(nahodnySeed = v) } }
            AnimatedVisibility(!scene.nahodnySeed) {
                Column(Modifier.padding(top = 10.dp)) {
                    DarkTextField(
                        value = scene.seed.toString(),
                        onValueChange = { v ->
                            val n = v.filter { c -> c.isDigit() }.take(18)
                            vm.updateH3Image { it.copy(seed = n.toLongOrNull() ?: 0L) }
                        },
                        placeholder = "seed",
                        minHeight = 56.dp,
                        singleLine = true,
                    )
                }
            }
        }
    }
}
