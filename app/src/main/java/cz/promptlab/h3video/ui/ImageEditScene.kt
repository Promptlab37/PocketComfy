package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.data.EditMotor
import cz.promptlab.h3video.data.Qwen21CacheDevice
import cz.promptlab.h3video.data.Qwen21CachePrecision
import cz.promptlab.h3video.data.Qwen21Resolution
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.ImageEditScene
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlin.math.roundToInt
import cz.promptlab.h3video.util.jakoBitmap

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ImageEditSection(vm: MainViewModel) {
    val scene by vm.edit.collectAsStateWithLifecycle()

    var pickFor by remember { mutableStateOf<String?>(null) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> pickFor?.let { vm.pickEditImage(it, uri) }; pickFor = null }

    SectionCard(
        title = t("Fotka k úpravě"),
        subtitle = when (scene.motor) {
            EditMotor.QWEN21 -> t("Obrázek 1 je vždy ten, který se upravuje")
            EditMotor.H3IMAGE -> t("<Picture 1> je vždy ta, která se upravuje")
            else -> t("Z ní se bere podoba i scéna")
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EditSlot(
                thumb = scene.thumb.jakoBitmap(),
                popisek = when (scene.motor) {
                    EditMotor.QWEN21 -> t("Obrázek 1 — upravovaný")
                    EditMotor.H3IMAGE -> "<Picture 1>"
                    else -> t("Upravovaná fotka")
                },
                modifier = Modifier.weight(1f),
                onPick = { pickFor = "source"; pick.launch(imageOnly) },
                onClear = { vm.clearEditImage("source") },
            )
            if (!scene.viceReferenci) {
                EditSlot(
                    thumb = scene.personThumb.jakoBitmap(),
                    popisek = t("Osoba navíc (nepovinné)"),
                    modifier = Modifier.weight(1f),
                    onPick = { pickFor = "person"; pick.launch(imageOnly) },
                    onClear = { vm.clearEditImage("person") },
                )
            } else Spacer(Modifier.weight(1f))
        }
    }

    if (scene.viceReferenci) SectionCard(
        title = t("Další předlohy"),
        subtitle = if (scene.motor == EditMotor.H3IMAGE) t("Až 5 předloh navíc; v zadání je označ <Picture 2> až <Picture 6>")
            else if (scene.motor == EditMotor.SENSENOVA) t("Až 3 předlohy navíc (osoba, oblečení, předmět); v zadání je popiš slovy")
            else if (scene.motor == EditMotor.MING) t("Až 7 předloh navíc; v zadání je popiš slovy")
            else t("Až 9 referencí navíc; v zadání je označ <image2> až <image10>")
    ) {

        val refs = scene.references.take(scene.maxReferenci)
        val slots = buildList {
            refs.forEachIndexed { index, ref -> add(Triple(index, ref.thumb.jakoBitmap(), true)) }
            if (scene.references.size < scene.maxReferenci) add(Triple(refs.size, null, false))
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            slots.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (index, thumb, filled) ->
                        val kind = "reference${index + 2}"
                        EditSlot(
                            thumb = thumb,
                            popisek = if (scene.motor == EditMotor.H3IMAGE) "<Picture ${index + 2}>"
                                else t("Obrázek %d").format(index + 2),
                            modifier = Modifier.weight(1f),
                            onPick = { pickFor = kind; pick.launch(imageOnly) },
                            onClear = { vm.clearEditImage(kind) },
                        )
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    SectionCard(
        title = t("Co se má změnit"),
        subtitle = t("Napiš to jednoduše, běžnou větou")
    ) {
        Column {
            DarkTextField(
                value = scene.prompt,
                onValueChange = { vm.setEditPrompt(it) },
                placeholder = if (scene.motor == EditMotor.QWEN21 && scene.references.isNotEmpty()) {
                    t("Ponech člověka z <image1> a obleč mu bundu z <image2>")
                } else if (scene.motor == EditMotor.H3IMAGE) {
                    t("Vyměň auto na <Picture 1> za růžový zmrzlinový vůz")
                } else t("Dej jí červenou bundu a přesaď je na zasněženou horskou cestu"),
                minHeight = 110.dp,
                onClear = { vm.setEditPrompt("") },
            )
            Spacer(Modifier.height(10.dp))

            PrekladPromptu(vm, cz.promptlab.h3video.MainViewModel.PromptPole.UPRAVA)

            if (scene.motor == EditMotor.H3IMAGE || scene.motor == EditMotor.KLEIN) {
                Spacer(Modifier.height(8.dp))
                EditToggleRow(t("Vylepšit zadání při generování"), "", scene.vylepsit) { vm.setEditVylepsit(it) }
            }

            if (scene.motor == EditMotor.QWEN21) {
                Spacer(Modifier.height(8.dp))
                EditToggleRow(t("Vylepšit zadání při generování"), "", scene.qwen21Vylepsit) { vm.setEditQwen21Vylepsit(it) }
            }

            if (scene.motor == EditMotor.SENSENOVA) {
                Spacer(Modifier.height(8.dp))
                EditToggleRow(t("Vylepšit zadání při generování"), "", scene.sensenovaVylepsit) { vm.setEditSensenovaVylepsit(it) }
                EditToggleRow(
                    t("Samooprava textu v obrázku"),
                    t("Model si obrázek po vygenerování přečte a chybné nápisy opraví. Delší běh."),
                    scene.sensenovaSamooprava,
                ) { vm.setEditSensenovaSamooprava(it) }
            }
            if (scene.motor == EditMotor.FLUX3) {
                Spacer(Modifier.height(8.dp))
                EditToggleRow(t("Vylepšit zadání při generování"), "", scene.flux3Pup) { vm.setEditFlux3Pup(it) }            }
        }
    }

    val motory = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.EDIT, EditMotor.entries.toList()) { it.name }
    if (motory.size > 1) SectionCard(
        title = t("Čím upravit"),
        subtitle = t("Vyberte model podle požadované úpravy")
    ) {
        Column {
            PillRow(
                items = motory,
                selected = scene.motor,
                label = { it.nazev },
                onSelect = { vm.setEditMotor(it) },
            )
        }
    }

    if (scene.motor != EditMotor.SENSENOVA && scene.motor != EditMotor.MING) EditLoraSection(vm, scene)
    if (scene.motor == EditMotor.SENSENOVA) SectionCard(
        title = t("Rozlišení"),
        trailing = { Text(t("podle fotky · 4 Mpx"), style = MaterialTheme.typography.titleMedium, color = Cyan) },
    ) {
        EditToggleRow(
            t("Turbo"),
            t("8 kroků místo 50 — asi dvakrát rychlejší, méně detailu."),
            scene.sensenovaTurbo,
        ) { vm.setEditSensenovaTurbo(it) }
    }

    if (scene.motor == EditMotor.QWEN21) SectionCard(title = t("LoRA Detailer")) {
        EditToggleRow(
            t("LoRA Detailer"),
            "",
            scene.qwen21Detailer,
        ) { vm.setEditQwen21Detailer(it) }
    }

    if (scene.motor == EditMotor.QWEN21) SectionCard(
        title = t("Qwen Image 2.1"),
        subtitle = t("Nativní 2K, více předloh a průhledné RGBA")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LabeledSlider(
                label = t("Počet kroků"),
                value = t("%d kroků").format(scene.qwen21Steps),
                position = scene.qwen21Steps.toFloat(),
                range = 10f..50f,
                onChange = { vm.setEditQwen21Steps(it.roundToInt()) },
                note = t("Oficiální workflow začíná na 25. Pro maximum detailu použij 40–50."),
            )
            Column {
                Text(t("Velikost referencí"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = Qwen21Resolution.entries.toList(),
                    selected = scene.qwen21Resolution,
                    label = { it.label },
                    onSelect = { vm.setEditQwen21Resolution(it) },
                )
            }
            EditToggleRow(
                t("Průhledné pozadí (RGBA)"),
                t("Přidá do zadání výslovný pokyn k alfa kanálu. Výsledek zůstane PNG."),
                scene.qwen21Transparent,
            ) { vm.setEditQwen21Transparent(it) }
        }
    }

    if (scene.motor == EditMotor.H3IMAGE) SectionCard(
        title = t("Rozlišení"),
        trailing = {
            Text(
                t("podle fotky · %s").format(scene.h3Velikost.label),
                style = MaterialTheme.typography.titleMedium, color = Cyan,
            )
        },
    ) {
        Column {
            Text(t("Velikost"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(8.dp))
            PillRow(
                items = cz.promptlab.h3video.data.H3ImageVelikost.entries.toList(),
                selected = scene.h3Velikost,
                label = { it.label },
                onSelect = { vm.setEditH3Velikost(it) },
            )
        }
    }

    if (scene.motor != EditMotor.H3IMAGE && scene.motor != EditMotor.SENSENOVA && scene.motor != EditMotor.MING) SkladaciSekce(
        title = t("Nastavení"),

        souhrn = if (scene.motor == EditMotor.QWEN21) {
            t("cache %s · %s").format(scene.qwen21CacheDevice.label, scene.qwen21CachePrecision.label)
        } else if (scene.motor == EditMotor.FLUX3) {
            t("rozměry podle předlohy")
        } else scene.resolution.label,
        klic = "nastaveni-edit",
    ) {
        if (scene.motor != EditMotor.QWEN21) SectionCard(
            title = t("Rozlišení"),
            subtitle = t("Kolem 1 MP je u tohohle modelu nejjistější"),
            trailing = {
                Text(
                    scene.resolution.label,
                    style = MaterialTheme.typography.titleMedium, color = Cyan
                )
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                if (scene.motor != EditMotor.FLUX3) Column {
                    Text(t("Poměr stran"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = listOf(
                            Aspect.SQUARE_1_1, Aspect.PORTRAIT_9_16, Aspect.LANDSCAPE_16_9,
                            Aspect.PORTRAIT_3_4, Aspect.LANDSCAPE_4_3,
                        ),
                        selected = scene.aspect,
                        label = { it.label },
                        onSelect = { vm.setEditAspect(it) },
                    )
                }
                LabeledSlider(
                    label = t("Velikost"),
                    value = "%.1f MP".format(scene.megapixels),
                    position = scene.megapixels,
                    range = 0.4f..ImageEditScene.MAX_MEGAPIXELS,
                    onChange = { vm.setEditMegapixels((it * 10).roundToInt() / 10f) },
                    note = t("Nad 1 MP se u dvou lidí začíná rozpadat podoba."),
                )
            }
        }

        if (scene.motor == EditMotor.QWEN21) SectionCard(
            title = t("KV cache"),
            subtitle = t("Qwen si reference spočítá jednou a používá je ve všech krocích")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Text(t("Kam uložit cache"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = Qwen21CacheDevice.entries.toList(),
                        selected = scene.qwen21CacheDevice,
                        label = { it.label },
                        onSelect = { vm.setEditQwen21CacheDevice(it) },
                    )
                }
                Column {
                    Text(t("Přesnost cache"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = Qwen21CachePrecision.entries.toList(),
                        selected = scene.qwen21CachePrecision,
                        label = { it.label },
                        onSelect = { vm.setEditQwen21CachePrecision(it) },
                    )
                }
            }
        }

    }
}

@Composable
internal fun EditToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (detail.isNotBlank()) {
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = switchColors())
    }
}

@Composable
internal fun EditSlot(
    thumb: android.graphics.Bitmap?,
    popisek: String,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Surface2)
                .border(1.dp, Outline1, RoundedCornerShape(14.dp))
                .clickable { onPick() }
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = popisek,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                KrizekOdebrat(onClick = { onClear() }, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), velikost = 28.dp, ikona = 16.dp, tvar = RoundedCornerShape(8.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
            } else {
                Icon(
                    Icons.Default.AddPhotoAlternate, popisek,
                    Modifier.align(Alignment.Center).size(30.dp), TextMid
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(popisek, style = MaterialTheme.typography.bodySmall, color = TextLow)
    }
}
