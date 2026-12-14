package cz.promptlab.h3video.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.VoiceStatus
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import cz.promptlab.h3video.util.LinePlayer
import cz.promptlab.h3video.util.jakoBitmap

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AioZvukSekce(vm: MainViewModel, scene: AioScene) {
    val higgs by vm.higgs.collectAsStateWithLifecycle()
    val higgsNote by vm.higgsNote.collectAsStateWithLifecycle()
    val player = remember { LinePlayer() }
    var hraje by remember { mutableStateOf<Int?>(null) }
    var hlasPro by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(Unit) { onDispose { player.stop() } }

    var vzorekPro by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }

    var doKnihovnyPro by remember { mutableStateOf<Int?>(null) }
    var vzorekDoKnihovny by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val ukladani by vm.ukladaniHlasu.collectAsStateWithLifecycle()
    val vyberVzorek = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vzorekPro?.let {
            vm.pickAioVzorekRef(it, uri)
            if (uri != null && vzorekDoKnihovny) doKnihovnyPro = it
        }
        vzorekPro = null; vzorekDoKnihovny = false
    }
    var zvukPro by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    val vyberZvuk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        zvukPro?.let { vm.pickAioReplikaZvuk(it, uri) }
        zvukPro = null
    }

    SectionCard(title = t("Zvuk")) {
        Column {
            PillRow(
                items = listOf(false, true),
                selected = scene.dialogHiggs,
                label = { if (it) t("Dialog přes Higgs") else t("Zvuk od MiniMaxu") },
                onSelect = { vm.setAioDialogHiggs(it) },
            )
            if (!scene.dialogHiggs) return@Column
            val refy = scene.refsWithImage
            if (refy.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(t("Přidej fotku reference, která má mluvit."), style = MaterialTheme.typography.bodySmall, color = Amber)
                return@Column
            }
            val d = scene.dialog

            Spacer(Modifier.height(14.dp))
            refy.forEach { r ->
                val hlas = scene.hlasyRef[r.key]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { hlasPro = r.key }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Surface2)) {
                        r.thumb.jakoBitmap()?.let {
                            Image(it.asImageBitmap(), null, Modifier.size(44.dp), contentScale = ContentScale.Crop)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t("Reference %d").format(scene.refs.indexOf(r) + 1), style = MaterialTheme.typography.bodyMedium, color = TextHi)
                        Text(
                            when (hlas) {
                                is VoiceSource.Library -> hlas.voiceName
                                is VoiceSource.Sample -> hlas.label
                                null -> t("Vybrat hlas")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hlas != null) TextMid else Cyan,
                            maxLines = 1,
                        )
                    }

                    if (hlas is VoiceSource.Sample && ukladani == null) Box(
                        Modifier.size(40.dp).clickable { doKnihovnyPro = r.key },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.LibraryAdd, t("Uložit do knihovny Higgse"), Modifier.size(18.dp), Cyan) }
                    if (hlas != null) Box(
                        Modifier.size(40.dp).clickable { vm.setAioHlasRef(r.key, null) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Close, t("Odebrat hlas"), Modifier.size(16.dp), TextMid) }
                }
                ukladani?.takeIf { it.first == "aio:${r.key}" }?.let { (_, zprava) ->
                    Text(zprava, style = MaterialTheme.typography.labelSmall, color = TextMid,
                        modifier = Modifier.padding(start = 54.dp).clickable { vm.zavriUkladaniHlasu() })
                }
            }

            scene.repliky.forEachIndexed { index, line ->
                val mluvci = d.speakerOf(line)
                val plati = d.hlasPlati(line)
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .border(1.dp, Outline1, RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t("%d. replika").format(index + 1), style = MaterialTheme.typography.bodyMedium,
                            color = TextHi, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                        )
                        if (scene.repliky.size > 1) KrizekOdebrat(
                            onClick = { vm.removeAioReplika(line.key) }, popis = t("Odebrat repliku"), modifier = Modifier,
                            velikost = 28.dp, ikona = 14.dp, tvar = RoundedCornerShape(50), pozadi = Surface2, barva = TextMid,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        refy.forEach { r ->
                            val aktivni = r.key == line.speakerKey
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (aktivni) Violet.copy(alpha = .28f) else Surface2)
                                    .clickable { vm.setAioReplikaMluvci(line.key, r.key) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(t("Reference %d").format(scene.refs.indexOf(r) + 1), style = MaterialTheme.typography.labelMedium,
                                    color = if (aktivni) TextHi else TextMid, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    DarkTextField(
                        value = line.text,
                        onValueChange = { vm.setAioReplikaText(line.key, it) },
                        placeholder = t("Co má říct…"),
                        minHeight = 80.dp,
                        onClear = { vm.setAioReplikaText(line.key, "") },
                    )
                    if (line.text.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (plati) Ok.copy(alpha = .18f) else Cyan.copy(alpha = .16f))
                                    .clickable(enabled = mluvci?.voice != null && line.status != VoiceStatus.RUNNING) {
                                        if (plati) {
                                            if (hraje == line.key) { player.stop(); hraje = null }
                                            else line.audio?.let { f -> player.play(line.key, f) { hraje = null }; hraje = line.key }
                                        } else vm.namluvAioRepliku(line.key)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    line.status == VoiceStatus.RUNNING ->
                                        CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                                    hraje == line.key -> Icon(Icons.Default.Stop, t("Zastavit"), Modifier.size(18.dp), Ok)
                                    plati -> Icon(Icons.Default.PlayArrow, t("Přehrát repliku"), Modifier.size(18.dp), Ok)
                                    else -> Icon(Icons.Default.RecordVoiceOver, t("Namluvit"), Modifier.size(18.dp), Cyan)
                                }
                            }
                            if (plati && line.status != VoiceStatus.RUNNING) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Surface2)
                                        .clickable { vm.namluvAioRepliku(line.key) },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Default.Refresh, t("Namluvit znovu"), Modifier.size(18.dp), TextMid) }
                            }
                            Spacer(Modifier.width(10.dp))
                            val (text, barva) = when {
                                line.status == VoiceStatus.FAILED && line.error.isNotBlank() -> line.error to Amber

                                line.status == VoiceStatus.RUNNING -> higgsNote.ifBlank { t("Namlouvám…") } to TextMid
                                plati -> t("Hlas je hotový (%.1f s)").format(line.audioSeconds) to Ok
                                line.audio != null -> t("Text se změnil – namluv znovu") to Amber
                                mluvci?.voice == null -> t("Reference nemá vybraný hlas.") to Amber
                                else -> t("Ťukni pro namluvení") to TextLow
                            }
                            Text(text, style = MaterialTheme.typography.bodySmall, color = barva)
                        }

                        Spacer(Modifier.height(6.dp))
                        TagChip(text = if (plati) t("Vyměnit za vlastní zvuk") else t("Vložit vlastní zvuk"), active = false) {
                            zvukPro = line.key; vyberZvuk.launch(TYPY_ZVUKU_AIO)
                        }
                        if (line.status == VoiceStatus.RUNNING) {
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { line.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = Cyan, trackColor = Outline1, gapSize = 0.dp, drawStopIndicator = {},
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (scene.canAddReplika) {
                OutlineButton(
                    text = t("Přidat repliku"),
                    icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), TextMid) },
                    onClick = { vm.addAioReplika() },
                )
            }
            val zbyva = scene.repliky.count { it.text.isNotBlank() && !d.hlasPlati(it) && d.speakerOf(it)?.voice != null }
            if (zbyva > 1) {
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    text = t("Namluvit všechny (%d)").format(zbyva),
                    icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), Cyan) },
                    onClick = { vm.namluvAioVse() },
                )
            }
            d.neededSeconds?.let { s ->
                Spacer(Modifier.height(10.dp))
                Text(t("Dialog trvá %s s – délka videa se podle něj nastavila sama.").format(s),
                    style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
            if (higgs == "starting" || higgsNote.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (higgs == "starting") {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(higgsNote.ifBlank { t("Zapínám Higgs Audio na počítači…") },
                        style = MaterialTheme.typography.bodySmall, color = if (higgs == null) Amber else TextMid)
                }
                PrestatCekatNaPocitac(vm)
            }
        }
    }

    hlasPro?.let { k ->
        HlasVyberDialog(
            vm = vm,
            vybranyId = (scene.hlasyRef[k] as? VoiceSource.Library)?.voiceId,
            onVyber = { v -> vm.setAioHlasRef(k, VoiceSource.Library(v.id, v.name)) },
            onZavrit = { hlasPro = null },
        ) { zavrit ->
            RecordVoiceButton { file ->
                vm.setAioVzorekRef(k, file, t("vlastní nahrávka"))
                zavrit()
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton(
                text = t("Naklonovat ze zvukového souboru"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { vzorekPro = k; zavrit(); vyberVzorek.launch(TYPY_ZVUKU_AIO) },
            )
            Spacer(Modifier.height(8.dp))
            OutlineButton(
                text = t("Uložit hlas do knihovny ze souboru"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { vzorekPro = k; vzorekDoKnihovny = true; zavrit(); vyberVzorek.launch(TYPY_ZVUKU_AIO) },
            )
        }
    }

    doKnihovnyPro?.let { k ->
        UlozitDoKnihovnyDialog(
            vychozi = t("Reference %d").format(scene.refs.indexOfFirst { it.key == k } + 1),
            onZavrit = { doKnihovnyPro = null },
        ) { nazev ->

            (vm.aio.value.hlasyRef[k] as? VoiceSource.Sample)?.let { v ->
                vm.ulozHlasDoKnihovny("aio:$k", v.file, nazev) { lib -> vm.setAioHlasRef(k, lib) }
            }
            doKnihovnyPro = null
        }
    }
}

@Composable
internal fun PrestatCekatNaPocitac(vm: MainViewModel) {
    val ceka by vm.cekaNaPocitac.collectAsStateWithLifecycle()
    if (!ceka) return
    Spacer(Modifier.height(8.dp))
    OutlineButton(text = t("Přestat čekat"), onClick = { vm.prestatCekatNaPocitac() })
}

@Composable
internal fun UlozitDoKnihovnyDialog(vychozi: String, onZavrit: () -> Unit, onUlozit: (String) -> Unit) {
    var nazev by remember { mutableStateOf(vychozi) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onZavrit,
        title = { Text(t("Uložit do knihovny Higgse")) },
        text = {
            androidx.compose.material3.OutlinedTextField(value = nazev, onValueChange = { nazev = it }, singleLine = true,
                label = { Text(t("Jméno hlasu")) })
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = nazev.isNotBlank(), onClick = { onUlozit(nazev) }) { Text(t("Uložit")) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onZavrit) { Text(t("Zrušit")) } },
    )
}

private val TYPY_ZVUKU_AIO = arrayOf("audio/*", "application/ogg", "video/mp4")
