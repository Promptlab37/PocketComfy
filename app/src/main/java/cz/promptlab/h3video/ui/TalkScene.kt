package cz.promptlab.h3video.ui

import androidx.compose.foundation.layout.offset
import cz.promptlab.h3video.data.t

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.Line
import cz.promptlab.h3video.data.Speaker
import cz.promptlab.h3video.data.TalkScene
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.VoiceStatus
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
import cz.promptlab.h3video.util.VoiceRecorder
import cz.promptlab.h3video.util.jakoBitmap

@Composable
fun TalkSceneSection(vm: MainViewModel) {
    val scene by vm.scene.collectAsStateWithLifecycle()
    val higgs by vm.higgs.collectAsStateWithLifecycle()
    val higgsNote by vm.higgsNote.collectAsStateWithLifecycle()

    var pickAudioFor by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf<Int?>(null)
    }
    val pickLineAudio = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        pickAudioFor?.let { key -> vm.pickLineAudio(key, it) }
        pickAudioFor = null
    }
    val player = remember { LinePlayer() }
    var playingKey by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(Unit) { onDispose { player.stop() } }

    SectionCard(
        title = t("Postavy"),
        subtitle = t("Fotka drží podobu, hlas namluví repliky. Každá postava může mluvit vícekrát.")
    ) {
        Column {
            scene.speakers.forEachIndexed { index, speaker ->

                key(speaker.key) {
                    SpeakerRow(
                        speaker = speaker,
                        number = index + 1,
                        canRemove = scene.speakers.size > 1,
                        vm = vm,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            if (scene.canAddSpeaker) {
                OutlineButton(
                    text = t("Přidat postavu"),
                    icon = { Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp), TextMid) },
                    onClick = { vm.addSpeaker() }
                )
            }
        }
    }

    ProstrediSekce(scene, vm)

    SectionCard(
        title = t("Dialog"),
        subtitle = t("Repliky jdou po sobě v tomto pořadí. U každé vyber, kdo ji říká.")
    ) {
        Column {
            scene.lines.forEachIndexed { index, line ->
                LineCard(
                    line = line,
                    number = index + 1,
                    scene = scene,
                    canRemove = scene.lines.size > 1,
                    vm = vm,
                    playing = playingKey == line.key,
                    onTogglePlay = {
                        if (playingKey == line.key) {
                            player.stop(); playingKey = null
                        } else line.audio?.let { f ->
                            player.play(line.key, f) { playingKey = null }
                            playingKey = line.key
                        }
                    },
                    onPickAudio = {
                        pickAudioFor = line.key
                        pickLineAudio.launch("audio/*")
                    },
                )
                Spacer(Modifier.height(12.dp))
            }

            if (scene.canAddLineFilmu) {
                OutlineButton(
                    text = t("Přidat repliku"),
                    icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), TextMid) },
                    onClick = { vm.addLine() }
                )
            }

            val plan = remember(scene) { cz.promptlab.h3video.data.TalkFilm.plan(scene) }
            if (plan.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Cyan.copy(alpha = .10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.GraphicEq, null, Modifier.size(16.dp), Cyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (plan.size == 1) t("Film bude mít %.1f s.").format(plan.sumOf { it.sekundy })
                        else if (plan.size < 5) t("Film bude mít %.1f s (%d navazující úseky).").format(plan.sumOf { it.sekundy }, plan.size)
                        else t("Film bude mít %.1f s (%d navazujících úseků).").format(plan.sumOf { it.sekundy }, plan.size),
                        style = MaterialTheme.typography.bodySmall, color = TextMid
                    )
                }
            }

            val pending = scene.lines.count {
                it.text.isNotBlank() && !scene.hlasPlati(it) && scene.speakerOf(it)?.voice != null
            }
            if (pending > 0) {
                Spacer(Modifier.height(12.dp))
                OutlineButton(
                    text = if (pending == 1) t("Namluvit repliku") else t("Namluvit všechny (%d)").format(pending),
                    icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), Cyan) },
                    onClick = { vm.speakAll() }
                )
            }

            if (higgs == "starting" || higgsNote.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (higgs == "starting") {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        higgsNote.ifBlank { t("Zapínám Higgs Audio na počítači…") },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (higgs == null) Amber else TextMid
                    )
                }
                PrestatCekatNaPocitac(vm)
            }
        }
    }
}

@Composable
private fun ProstrediSekce(scene: TalkScene, vm: MainViewModel) {
    val pickImage = rememberLauncherForActivityResult(cz.promptlab.h3video.ui.VyberMedii()) { vm.pickTalkProstredi(it) }
    val shoot = rememberCameraShot { uri: Uri -> vm.pickTalkProstredi(uri) }
    SectionCard(title = t("Prostředí"), subtitle = t("Kde se to odehrává – fotka místa nebo popis, nepovinné")) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2.4f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface2)
                    .border(1.dp, if (scene.prostredi != null) Violet.copy(alpha = .6f) else Outline1, RoundedCornerShape(14.dp))
                    .clickable { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            ) {
                val thumb = scene.prostrediThumb.jakoBitmap()
                if (thumb != null) {
                    Image(
                        bitmap = thumb.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                } else {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(22.dp), TextMid)
                        Spacer(Modifier.height(4.dp))
                        Text(t("Fotka místa"), style = MaterialTheme.typography.bodySmall, color = TextMid)
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .clickable(onClick = shoot),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = .62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoCamera, t("Vyfotit"), Modifier.size(16.dp), Color.White)
                    }
                }
                if (scene.prostredi != null) Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickable { vm.clearTalkProstredi() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Surface2),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, t("Odebrat fotku místa"), Modifier.size(14.dp), TextMid)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            DarkTextField(
                value = scene.sceneNote,
                onValueChange = { vm.setSceneNote(it) },
                placeholder = t("Kavárna, měkké odpolední světlo…"),
                minHeight = 72.dp,
                onClear = { vm.setSceneNote("") },
            )

            Spacer(Modifier.height(10.dp))
            Dropdown(
                label = t("Kamera"),
                items = cz.promptlab.h3video.data.TalkKamera.entries.toList(),
                selected = scene.kamera,
                render = { it.title },
                onSelect = { vm.setTalkKamera(it) },
            )
        }
    }
}

@Composable
private fun SpeakerRow(
    speaker: Speaker,
    number: Int,
    canRemove: Boolean,
    vm: MainViewModel,
) {
    val pickImage = rememberLauncherForActivityResult(cz.promptlab.h3video.ui.VyberMedii()) {
        vm.pickSpeakerImage(speaker.key, it)
    }

    var doKnihovny by remember { mutableStateOf(false) }
    var poVyberuDoKnihovny by remember { mutableStateOf(false) }
    val ukladani by vm.ukladaniHlasu.collectAsStateWithLifecycle()
    val pickSample = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        vm.pickSpeakerSample(speaker.key, it)
        if (it != null && poVyberuDoKnihovny) doKnihovny = true
        poVyberuDoKnihovny = false
    }
    val shoot = rememberCameraShot { uri: Uri -> vm.pickSpeakerImage(speaker.key, uri) }
    var voicesOpen by remember { mutableStateOf(false) }

    var refModOpen by remember { mutableStateOf(false) }
    val refNahledy by vm.refModNahledy.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Outline1, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .width(96.dp)
                    .aspectRatio(0.82f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface2)
                    .border(
                        1.dp,
                        if (speaker.maPodobu) Violet.copy(alpha = .6f) else Outline1,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable {
                        pickImage.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                val refmod = speaker.refmod
                val thumb = if (refmod != null) refNahledy[refmod.nazev] else speaker.thumb.jakoBitmap()
                if (thumb != null) {
                    Image(
                        bitmap = thumb.asImageBitmap(), contentDescription = null,
                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop
                    )
                } else {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(22.dp), TextMid)
                        Spacer(Modifier.height(4.dp))
                        Text(t("Fotka"), style = MaterialTheme.typography.bodySmall, color = TextMid)
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(40.dp)
                        .clickable(onClick = shoot),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = .62f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PhotoCamera, t("Vyfotit"), Modifier.size(15.dp), Color.White)
                    }
                }
                if (speaker.maPodobu) Box(
                    Modifier
                        .align(Alignment.TopEnd)

                        .offset(x = 4.dp, y = (-4).dp)
                        .size(48.dp)
                        .clickable {

                            if (speaker.refmod != null) vm.setSpeakerRefMod(speaker.key, null)
                            vm.clearSpeakerImage(speaker.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Surface2),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, t("Odebrat fotku"), Modifier.size(14.dp), TextMid)
                    }
                }
            }

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        t("Postava %d").format(number),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextHi, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (canRemove) {
                        KrizekOdebrat(onClick = { vm.removeSpeaker(speaker.key) }, popis = t("Odebrat postavu"), modifier = Modifier, velikost = 28.dp, ikona = 14.dp, tvar = RoundedCornerShape(50), pozadi = Surface2, barva = TextMid)
                    }
                }
                Spacer(Modifier.height(8.dp))
                DarkTextField(
                    value = speaker.look,
                    onValueChange = { vm.setSpeakerLook(speaker.key, it) },
                    placeholder = t("muž v obleku (nepovinné)"),
                    minHeight = 56.dp,
                    singleLine = true,
                    onClear = { vm.setSpeakerLook(speaker.key, "") },
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2)
                        .border(1.dp, if (speaker.refmod != null) Violet.copy(alpha = .5f) else Outline1, RoundedCornerShape(12.dp))
                        .clickable { vm.nactiRefModPostavy(); refModOpen = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Person, null, Modifier.size(18.dp), if (speaker.refmod != null) Violet else TextMid)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        speaker.refmod?.let { t("Postava z počítače: %s").format(it.stitek) } ?: t("Postava z počítače"),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (speaker.refmod != null) TextHi else TextMid,
                        maxLines = 1,
                    )
                }
                if (refModOpen) RefModVyberDialog(
                    vm = vm,
                    vybrany = speaker.refmod?.nazev,
                    onVyber = { vm.setSpeakerRefMod(speaker.key, it); refModOpen = false },
                    onZavrit = { refModOpen = false },
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Surface2)
                        .border(
                            1.dp,
                            if (speaker.voice != null) Violet.copy(alpha = .5f) else Outline1,
                            RoundedCornerShape(12.dp)
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Row(
                        Modifier
                            .weight(1f)
                            .clickable { voicesOpen = true }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.GraphicEq, null, Modifier.size(16.dp), Cyan)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (val v = speaker.voice) {
                                is VoiceSource.Library -> v.voiceName
                                is VoiceSource.Sample -> v.label
                                null -> t("Vybrat hlas")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (speaker.voice != null) TextHi else TextMid,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (speaker.voice is VoiceSource.Sample && ukladani == null) Box(
                        Modifier.size(40.dp).clickable { doKnihovny = true },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.LibraryAdd, t("Uložit do knihovny Higgse"), Modifier.size(18.dp), Cyan) }
                    if (speaker.voice != null) Box(
                        Modifier
                            .size(40.dp)
                            .clickable {
                                voicesOpen = false
                                vm.clearSpeakerVoice(speaker.key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Close, t("Odebrat hlas"), Modifier.size(16.dp), TextMid)
                    }
                }
            }
        }

        if (voicesOpen) HlasVyberDialog(
            vm = vm,
            vybranyId = (speaker.voice as? VoiceSource.Library)?.voiceId,
            onVyber = { v -> vm.setSpeakerVoice(speaker.key, VoiceSource.Library(v.id, v.name)) },
            onZavrit = { voicesOpen = false },
        ) { zavrit ->
            RecordVoiceButton { file ->
                vm.setSpeakerSample(speaker.key, file, t("vlastní nahrávka"))
                zavrit()
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton(
                text = t("Naklonovat ze zvukového souboru"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { zavrit(); pickSample.launch("audio/*") }
            )
            Spacer(Modifier.height(8.dp))
            OutlineButton(
                text = t("Uložit hlas do knihovny ze souboru"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { poVyberuDoKnihovny = true; zavrit(); pickSample.launch("audio/*") }
            )
        }
        ukladani?.takeIf { it.first == "talk:${speaker.key}" }?.let { (_, zprava) ->
            Text(zprava, style = MaterialTheme.typography.labelSmall, color = TextMid,
                modifier = Modifier.padding(top = 6.dp).clickable { vm.zavriUkladaniHlasu() })
        }
        if (doKnihovny) UlozitDoKnihovnyDialog(
            vychozi = speaker.look.trim().ifBlank { t("Postava %d").format(number) },
            onZavrit = { doKnihovny = false },
        ) { nazev ->

            (vm.scene.value.speakers.firstOrNull { it.key == speaker.key }?.voice as? VoiceSource.Sample)?.let { v ->
                vm.ulozHlasDoKnihovny("talk:${speaker.key}", v.file, nazev) { lib -> vm.setSpeakerVoice(speaker.key, lib) }
            }
            doKnihovny = false
        }
    }
}

@Composable
private fun LineCard(
    line: Line,
    number: Int,
    scene: TalkScene,
    canRemove: Boolean,
    vm: MainViewModel,
    playing: Boolean,
    onTogglePlay: () -> Unit,

    onPickAudio: () -> Unit,
) {
    val speaker = scene.speakerOf(line)
    val hlasPlati = scene.hlasPlati(line)

    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, Outline1, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("%d. replika").format(number),
                style = MaterialTheme.typography.bodyMedium,
                color = TextHi, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (canRemove) {
                KrizekOdebrat(onClick = { vm.removeLine(line.key) }, popis = t("Odebrat repliku"), modifier = Modifier, velikost = 28.dp, ikona = 14.dp, tvar = RoundedCornerShape(50), pozadi = Surface2, barva = TextMid)
            }
        }

        Spacer(Modifier.height(8.dp))
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            scene.speakers.forEachIndexed { i, s ->
                val active = s.key == line.speakerKey
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (active) Violet.copy(alpha = .28f) else Surface2)
                        .clickable { vm.setLineSpeaker(line.key, s.key) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        s.look.trim().ifBlank { s.refmod?.stitek?.takeIf { it.isNotBlank() } ?: t("Postava %d").format(i + 1) },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) TextHi else TextMid,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        DarkTextField(
            value = line.text,
            onValueChange = { vm.setLineText(line.key, it) },
            placeholder = t("Co má říct…"),
            minHeight = 92.dp,
            onClear = { vm.setLineText(line.key, "") },
            oblibena = false,
        )

        if (line.spokenVoice != cz.promptlab.h3video.data.VLASTNI_ZVUK || !hlasPlati) {
            Spacer(Modifier.height(8.dp))
            Dropdown(
                label = t("Emoce"),
                items = listOf("") + cz.promptlab.h3video.higgs.HiggsEmoce.NABIDKA_EMOCI,
                selected = cz.promptlab.h3video.higgs.HiggsEmoce.bezRychlosti(line.podani),
                render = { if (it.isEmpty()) t("bez podání") else it },
                onSelect = { vm.setLinePodani(line.key, cz.promptlab.h3video.higgs.HiggsEmoce.sEmoci(it, line.podani)) },
            )
            Spacer(Modifier.height(6.dp))
            RychlostRepliky(
                rychlost = cz.promptlab.h3video.higgs.HiggsEmoce.rychlost(cz.promptlab.h3video.higgs.HiggsEmoce.zPodani(line.podani)),
                onVyber = { vm.setLinePodani(line.key, cz.promptlab.h3video.higgs.HiggsEmoce.sRychlosti(line.podani, it)) },
            )
        }

        if (line.text.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (hlasPlati) Ok.copy(alpha = .18f) else Cyan.copy(alpha = .16f))

                        .clickable(
                            enabled = line.status != VoiceStatus.RUNNING &&
                                (scene.lzePrehrat(line) || scene.lzeNamluvit(line)),
                        ) {
                            if (hlasPlati) onTogglePlay() else vm.speakLine(line.key)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        line.status == VoiceStatus.RUNNING ->
                            CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                        playing -> Icon(Icons.Default.Stop, t("Zastavit"), Modifier.size(18.dp), Ok)
                        hlasPlati ->
                            Icon(Icons.Default.PlayArrow, t("Přehrát repliku"), Modifier.size(18.dp), Ok)
                        else -> Icon(Icons.Default.RecordVoiceOver, t("Namluvit"), Modifier.size(18.dp), Cyan)
                    }
                }
                if (hlasPlati && line.status != VoiceStatus.RUNNING && scene.lzeNamluvit(line)) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2)
                            .clickable { vm.speakLine(line.key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Refresh, t("Namluvit znovu"), Modifier.size(18.dp), TextMid)
                    }
                }
                Spacer(Modifier.width(10.dp))
                val higgsNote by vm.higgsNote.collectAsStateWithLifecycle()
                val note = when {
                    line.status == VoiceStatus.FAILED && line.error.isNotBlank() -> line.error to Amber

                    line.status == VoiceStatus.RUNNING -> higgsNote.ifBlank { t("Namlouvám…") } to TextMid
                    hlasPlati -> t("Hlas je hotový (%.1f s)").format(line.audioSeconds) to Ok
                    line.audio != null -> t("Text se změnil – namluv znovu") to Amber
                    speaker?.voice == null -> t("Postava nemá vybraný hlas") to Amber
                    else -> t("Ťukni pro namluvení") to TextLow
                }
                Text(note.first, style = MaterialTheme.typography.bodySmall, color = note.second)
            }

            Spacer(Modifier.height(6.dp))
            TagChip(
                text = if (hlasPlati) t("Vyměnit za vlastní zvuk") else t("Vložit vlastní zvuk"),
                active = false,
            ) { onPickAudio() }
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

@Composable
internal fun RecordVoiceButton(onRecorded: (java.io.File) -> Unit) {
    val ctx = LocalContext.current
    val recorder = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }

    DisposableEffect(recorder) {
        onDispose { if (recording) recorder.stop()?.delete() }
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { recorder.start(); recording = true }
    }

    OutlineButton(
            text = if (recording) t("Zastavit nahrávání") else t("Nahrát vlastní hlas mikrofonem"),
            icon = {
                Icon(
                    if (recording) Icons.Default.Stop else Icons.Default.Mic,
                    null, Modifier.size(18.dp), if (recording) Amber else Cyan
                )
            },
            onClick = {
                if (recording) {
                    recording = false
                    recorder.stop()?.let(onRecorded)
                } else {
                    val granted = ContextCompat.checkSelfPermission(
                        ctx, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) { recorder.start(); recording = true }
                    else askMic.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )
}

@Composable
internal fun RefModVyberDialog(
    vm: MainViewModel,
    vybrany: String?,
    onVyber: (cz.promptlab.h3video.data.RefModPostava?) -> Unit,
    onZavrit: () -> Unit,
) {
    val postavy by vm.refModPostavy.collectAsStateWithLifecycle()
    val chyba by vm.refModChyba.collectAsStateWithLifecycle()
    val nahledy by vm.refModNahledy.collectAsStateWithLifecycle()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onZavrit,
        title = { Text(t("Postava z počítače")) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val seznam = postavy
                when {
                    chyba != null -> Text(chyba!!, style = MaterialTheme.typography.bodySmall, color = Amber)
                    seznam == null -> CircularProgressIndicator(Modifier.size(24.dp), color = Violet, strokeWidth = 2.dp)
                    seznam.isEmpty() -> Text(t("Na počítači zatím žádná postava není."), style = MaterialTheme.typography.bodySmall, color = TextMid)
                }
                seznam.orEmpty().forEach { r ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Surface2)
                            .border(1.dp, if (r.nazev == vybrany) Violet else Outline1, RoundedCornerShape(12.dp))
                            .clickable { onVyber(r) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(Outline1),
                            contentAlignment = Alignment.Center,
                        ) {
                            nahledy[r.nazev]?.let {
                                Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } ?: Icon(Icons.Default.Person, null, Modifier.size(24.dp), TextMid)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(r.stitek, style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onZavrit) { Text(t("Zavřít")) }
        },
        dismissButton = {
            if (vybrany != null) androidx.compose.material3.TextButton(onClick = { onVyber(null) }) { Text(t("Zpět na fotku")) }
        },
    )
}
