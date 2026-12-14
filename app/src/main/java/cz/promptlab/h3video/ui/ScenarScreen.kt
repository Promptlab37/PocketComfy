package cz.promptlab.h3video.ui

import android.net.Uri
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import cz.promptlab.h3video.data.ScenarReplika
import cz.promptlab.h3video.data.VLASTNI_ZVUK
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.VoiceStatus
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.util.LinePlayer
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.ObrazkovyScenar
import cz.promptlab.h3video.data.ScenarFilm
import cz.promptlab.h3video.data.ScenarMisto
import cz.promptlab.h3video.data.ScenarPoloha
import cz.promptlab.h3video.data.ScenarPostava
import cz.promptlab.h3video.data.ScenarPrechod
import cz.promptlab.h3video.data.ScenarScena
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import cz.promptlab.h3video.util.Nahled
import cz.promptlab.h3video.util.jakoBitmap

@Composable
fun ScenarSection(vm: MainViewModel) {
    val s by vm.scenar.collectAsStateWithLifecycle()

    var cistit by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    SectionCard(title = t("Zadání")) {
        OutlineButton(t("Nové zadání"), color = TextMid) { cistit = true }
    }
    if (cistit) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { cistit = false },
            title = { Text(t("Nové zadání?")) },
            text = { Text(t("Smaže postavy, prostředí, scény i repliky z karty.")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.vycistiScenar(); cistit = false }) { Text(t("Začít znovu")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { cistit = false }) { Text(t("Zrušit")) } },
        )
    }

    SectionCard(title = t("Postavy"), subtitle = t("Kdo ve filmu hraje – fotka nebo postava z počítače")) {
        Column {
            s.postavy.forEachIndexed { i, p ->
                key(p.key) { ScenarPostavaRadek(p, i + 1, vm, replik = s.sceny.sumOf { c -> c.repliky.count { it.speakerKey == p.key } }) }
                Spacer(Modifier.height(12.dp))
            }
            OutlineButton(
                text = t("Přidat postavu"),
                icon = { Icon(Icons.Default.PersonAdd, null, Modifier.size(18.dp), TextMid) },
                onClick = { vm.pridejScenarPostavu() },
            )
        }
    }

    SectionCard(title = t("Prostředí"), subtitle = t("Kde se to odehrává – fotka místa nebo popis")) {
        Column {
            s.mista.forEachIndexed { i, m ->
                key(m.key) { ScenarMistoRadek(m, i + 1, vm) }
                Spacer(Modifier.height(12.dp))
            }
            OutlineButton(
                text = t("Přidat prostředí"),
                icon = { Icon(Icons.Default.Place, null, Modifier.size(18.dp), TextMid) },
                onClick = { vm.pridejScenarMisto() },
            )
        }
    }

    val celkem = s.sceny.indices.sumOf { ScenarFilm.delka(s, it) }

    val prehravac = remember { LinePlayer() }
    var hraje by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(Unit) { onDispose { prehravac.stop() } }

    var zvukPro by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Int?>(null) }
    val vyberZvuk = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        zvukPro?.let { k -> vm.pickScenarReplikaZvuk(k, it) }
        zvukPro = null
    }
    val prehraj: (ScenarReplika) -> Unit = { r ->
        if (hraje == r.key) { prehravac.stop(); hraje = null }
        else r.audio?.let { f -> prehravac.play(r.key, f) { hraje = null }; hraje = r.key }
    }
    SectionCard(title = t("Scény"), subtitle = t("Jdou za sebou v tomto pořadí"), stav = t("Film bude mít %.1f s").format(celkem)) {
        Column {
            s.sceny.forEachIndexed { i, c ->
                key(c.key) {
                    ScenaKarta(s, c, i, vm, hraje, prehraj) { k -> zvukPro = k; vyberZvuk.launch("audio/*") }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (s.sceny.size < ScenarFilm.MAX_SCEN) OutlineButton(
                text = t("Přidat scénu"),
                icon = { Icon(Icons.Default.Movie, null, Modifier.size(18.dp), TextMid) },
                onClick = { vm.pridejScenu() },
            )
            val zbyva = ScenarFilm.kNamluveni(s).count { it.status != VoiceStatus.RUNNING }
            if (zbyva > 0) {
                Spacer(Modifier.height(12.dp))
                OutlineButton(
                    text = if (zbyva == 1) t("Namluvit repliku") else t("Namluvit všechny (%d)").format(zbyva),
                    icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), Cyan) },
                    onClick = { vm.namluvScenarVse() },
                )
            }
            val higgs by vm.higgs.collectAsStateWithLifecycle()
            val higgsNote by vm.higgsNote.collectAsStateWithLifecycle()
            if (higgs == "starting" || higgsNote.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (higgs == "starting") {
                        CircularProgressIndicator(Modifier.size(14.dp), color = Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(higgsNote.ifBlank { t("Zapínám Higgs Audio na počítači…") }, style = MaterialTheme.typography.bodySmall,
                        color = if (higgs == null) Amber else TextMid)
                }
                PrestatCekatNaPocitac(vm)
            }
        }
    }
}

@Composable
private fun VyberObrazku(
    nahled: Nahled?,
    bitmapa: android.graphics.Bitmap? = null,
    popisek: String,
    pomer: Float,
    modifier: Modifier,
    onUri: (Uri?) -> Unit,
) {
    val vyber = rememberLauncherForActivityResult(VyberMedii()) { onUri(it) }
    val vyfotit = rememberCameraShot { uri: Uri -> onUri(uri) }
    val obr = bitmapa ?: nahled.jakoBitmap()
    Box(
        modifier
            .aspectRatio(pomer)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface2)
            .border(1.dp, if (obr != null) Violet.copy(alpha = .6f) else Outline1, RoundedCornerShape(14.dp))
            .clickable { vyber.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    ) {
        if (obr != null) {
            Image(obr.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(22.dp), TextMid)
                Spacer(Modifier.height(4.dp))
                Text(popisek, style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).size(44.dp).clickable(onClick = vyfotit), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(26.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .62f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.PhotoCamera, t("Vyfotit"), Modifier.size(15.dp), Color.White) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenarPostavaRadek(p: ScenarPostava, cislo: Int, vm: MainViewModel, replik: Int = 0) {
    var refModOpen by remember { mutableStateOf(false) }
    val refNahledy by vm.refModNahledy.collectAsStateWithLifecycle()

    var odebrat by remember { mutableStateOf(false) }
    if (odebrat) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { odebrat = false },
            title = { Text(t("Smazat %s?").format(p.nazev.ifEmpty { t("Postava %d").format(cislo) })) },
            text = { Text(t("Smažou se i její repliky (%d).").format(replik)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.smazScenarPostavu(p.key); odebrat = false }) { Text(t("Smazat")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { odebrat = false }) { Text(t("Zrušit")) } },
        )
    }
    Column(Modifier.fillMaxWidth().border(1.dp, Outline1, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VyberObrazku(
                nahled = if (p.refmod == null) p.thumb else null,
                bitmapa = p.refmod?.let { refNahledy[it.nazev] },

                popisek = if (p.naFotce) t("Z fotky scény") else t("Fotka"), pomer = 0.82f, modifier = Modifier.width(88.dp),
            ) { vm.pickScenarPostavaFoto(p.key, it) }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Postava %d").format(cislo), style = MaterialTheme.typography.bodyMedium, color = TextHi,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    KrizekOdebrat(onClick = { if (replik > 0) odebrat = true else vm.smazScenarPostavu(p.key) }, popis = t("Odebrat postavu"),
                        velikost = 28.dp, ikona = 14.dp, pozadi = Surface2, barva = TextMid)
                }
                Spacer(Modifier.height(8.dp))
                DarkTextField(value = p.jmeno, onValueChange = { vm.setScenarPostava(p.key, jmeno = it) },
                    placeholder = t("Jméno (Eva, Tomáš…)"), minHeight = 48.dp, singleLine = true,
                    onClear = { vm.setScenarPostava(p.key, jmeno = "") })
                if (p.naFotce && p.image == null && p.refmod == null) {

                    Spacer(Modifier.height(8.dp))
                    Text(t("Na fotce scény"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Volba(t("Muž"), p.zena == false) { vm.setScenarPostavaNaFotce(p.key, zena = false) }
                        Volba(t("Žena"), p.zena == true) { vm.setScenarPostavaNaFotce(p.key, zena = true) }
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScenarPoloha.entries.forEach { o -> Volba(o.title, p.poloha == o) { vm.setScenarPostavaNaFotce(p.key, poloha = o) } }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface2)
                        .border(1.dp, if (p.refmod != null) Violet.copy(alpha = .5f) else Outline1, RoundedCornerShape(12.dp))
                        .clickable { vm.nactiRefModPostavy(); refModOpen = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Person, null, Modifier.size(18.dp), if (p.refmod != null) Violet else TextMid)
                    Spacer(Modifier.width(8.dp))
                    Text(p.refmod?.let { t("Postava z počítače: %s").format(it.stitek) } ?: t("Postava z počítače"),
                        style = MaterialTheme.typography.bodySmall, color = if (p.refmod != null) TextHi else TextMid, maxLines = 1)
                }
                if (refModOpen) RefModVyberDialog(
                    vm = vm, vybrany = p.refmod?.nazev,
                    onVyber = { vm.setScenarPostavaRefMod(p.key, it); refModOpen = false },
                    onZavrit = { refModOpen = false },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        DarkTextField(value = p.popis, onValueChange = { vm.setScenarPostava(p.key, popis = it) },
            placeholder = t("Vzhled, oblečení (nepovinné)"), minHeight = 48.dp,
            onClear = { vm.setScenarPostava(p.key, popis = "") })
        Spacer(Modifier.height(8.dp))
        ScenarHlasRadek(p, cislo, vm)
    }
}

@Composable
private fun ScenarHlasRadek(p: ScenarPostava, cislo: Int, vm: MainViewModel) {
    var otevreno by remember { mutableStateOf(false) }
    var doKnihovny by remember { mutableStateOf(false) }
    var poVyberuDoKnihovny by remember { mutableStateOf(false) }
    val ukladani by vm.ukladaniHlasu.collectAsStateWithLifecycle()
    val vyberVzorek = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        vm.pickScenarPostavaVzorek(p.key, it)
        if (it != null && poVyberuDoKnihovny) doKnihovny = true
        poVyberuDoKnihovny = false
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface2)
            .border(1.dp, if (p.hlas != null) Violet.copy(alpha = .5f) else Outline1, RoundedCornerShape(12.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clickable { otevreno = true }.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.GraphicEq, null, Modifier.size(16.dp), Cyan)
            Spacer(Modifier.width(8.dp))
            Text(
                when (val v = p.hlas) {
                    is VoiceSource.Library -> v.voiceName
                    is VoiceSource.Sample -> v.label
                    null -> t("Hlas z Higgse (bez něj mluví H3 sám)")
                },
                style = MaterialTheme.typography.bodySmall, color = if (p.hlas != null) TextHi else TextMid,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
        }
        if (p.hlas is VoiceSource.Sample && ukladani == null) Box(
            Modifier.size(40.dp).clickable { doKnihovny = true }, contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.LibraryAdd, t("Uložit do knihovny Higgse"), Modifier.size(18.dp), Cyan) }
        if (p.hlas != null) Box(
            Modifier.size(40.dp).clickable { vm.setScenarPostavaHlas(p.key, null) }, contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Close, t("Odebrat hlas"), Modifier.size(16.dp), TextMid) }
    }
    if (otevreno) HlasVyberDialog(
        vm = vm,
        vybranyId = (p.hlas as? VoiceSource.Library)?.voiceId,
        onVyber = { v -> vm.setScenarPostavaHlas(p.key, VoiceSource.Library(v.id, v.name)) },
        onZavrit = { otevreno = false },
    ) { zavrit ->
        RecordVoiceButton { file ->
            vm.setScenarPostavaVzorek(p.key, file, t("vlastní nahrávka"))
            zavrit()
        }
        Spacer(Modifier.height(8.dp))
        OutlineButton(text = t("Naklonovat ze zvukového souboru"), modifier = Modifier.fillMaxWidth(),
            onClick = { zavrit(); vyberVzorek.launch("audio/*") })
        Spacer(Modifier.height(8.dp))
        OutlineButton(text = t("Uložit hlas do knihovny ze souboru"), modifier = Modifier.fillMaxWidth(),
            onClick = { poVyberuDoKnihovny = true; zavrit(); vyberVzorek.launch("audio/*") })
    }
    ukladani?.takeIf { it.first == "scenar:${p.key}" }?.let { (_, zprava) ->
        Text(zprava, style = MaterialTheme.typography.labelSmall, color = TextMid,
            modifier = Modifier.padding(top = 6.dp).clickable { vm.zavriUkladaniHlasu() })
    }
    if (doKnihovny) UlozitDoKnihovnyDialog(
        vychozi = p.nazev.ifBlank { t("Postava %d").format(cislo) },
        onZavrit = { doKnihovny = false },
    ) { nazev ->
        (vm.scenar.value.postava(p.key)?.hlas as? VoiceSource.Sample)?.let { v ->
            vm.ulozHlasDoKnihovny("scenar:${p.key}", v.file, nazev) { lib -> vm.setScenarPostavaHlas(p.key, lib) }
        }
        doKnihovny = false
    }
}

@Composable
private fun ScenarMistoRadek(m: ScenarMisto, cislo: Int, vm: MainViewModel) {
    Column(Modifier.fillMaxWidth().border(1.dp, Outline1, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Prostředí %d").format(cislo), style = MaterialTheme.typography.bodyMedium, color = TextHi,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (m.image != null) OutlineButton(text = t("Bez fotky"), onClick = { vm.smazScenarMistoFoto(m.key) })
            Spacer(Modifier.width(8.dp))
            KrizekOdebrat(onClick = { vm.smazScenarMisto(m.key) }, popis = t("Odebrat prostředí"),
                velikost = 28.dp, ikona = 14.dp, pozadi = Surface2, barva = TextMid)
        }
        Spacer(Modifier.height(8.dp))
        VyberObrazku(nahled = m.thumb, popisek = t("Fotka místa"), pomer = 2.4f, modifier = Modifier.fillMaxWidth()) {
            vm.pickScenarMistoFoto(m.key, it)
        }
        Spacer(Modifier.height(8.dp))
        DarkTextField(value = m.nazev, onValueChange = { vm.setScenarMisto(m.key, nazev = it) },
            placeholder = t("Název (kuchyně, park…)"), minHeight = 48.dp, singleLine = true,
            onClear = { vm.setScenarMisto(m.key, nazev = "") })
        Spacer(Modifier.height(8.dp))
        DarkTextField(value = m.popis, onValueChange = { vm.setScenarMisto(m.key, popis = it) },
            placeholder = t("Popis místa (nepovinné)"), minHeight = 48.dp,
            onClear = { vm.setScenarMisto(m.key, popis = "") })
    }
}

private fun nazevPostavy(p: ScenarPostava, s: ObrazkovyScenar): String =
    p.nazev.ifEmpty { t("Postava %d").format(s.postavy.indexOf(p) + 1) }

private fun nazevMista(m: ScenarMisto, s: ObrazkovyScenar): String =
    m.nazev.trim().ifEmpty { t("Prostředí %d").format(s.mista.indexOf(m) + 1) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScenaKarta(
    s: ObrazkovyScenar, c: ScenarScena, i: Int, vm: MainViewModel,
    hraje: Int?, prehraj: (ScenarReplika) -> Unit, vlastniZvuk: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().border(1.dp, Outline1, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("Scéna %d").format(i + 1), style = MaterialTheme.typography.titleSmall, color = TextHi,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))

            if (i > 0) Box(Modifier.size(48.dp).clickable { vm.posunScenu(c.key, -1) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ArrowUpward, t("Posunout výš"), Modifier.size(18.dp), TextMid)
            }
            if (i < s.sceny.lastIndex) Box(Modifier.size(48.dp).clickable { vm.posunScenu(c.key, 1) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ArrowDownward, t("Posunout níž"), Modifier.size(18.dp), TextMid)
            }
            if (s.sceny.size > 1) KrizekOdebrat(onClick = { vm.smazScenu(c.key) }, popis = t("Odebrat scénu"),
                velikost = 28.dp, ikona = 14.dp, pozadi = Surface2, barva = TextMid)
        }

        if (i > 0) {
            Spacer(Modifier.height(8.dp))
            Text(t("Přechod z předchozí scény"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(6.dp))
            PillRow(items = ScenarPrechod.entries.toList(), selected = c.prechod, label = { it.title },
                onSelect = { vm.setScenaPrechod(c.key, it) })

            val mluvci = c.repliky.filter { it.text.isNotBlank() }.map { it.speakerKey }.distinct()
            if (c.prechod == ScenarPrechod.STRIH && mluvci.size == 1) {
                Spacer(Modifier.height(8.dp))
                Volba(t("Záběr zblízka na toho, kdo mluví"), c.naMluvciho) { vm.setScenaNaMluvciho(c.key, !c.naMluvciho) }
            }
        }

        Spacer(Modifier.height(10.dp))
        PillRow(items = listOf(true, false), selected = c.sObrazkem,
            label = { if (it) t("Z obrázku") else t("Jen text") }, onSelect = { vm.setScenaSObrazkem(c.key, it) })
        if (c.sObrazkem) {
            Spacer(Modifier.height(10.dp))
            VyberObrazku(nahled = c.obrazekThumb, popisek = t("Obrázek scény"), pomer = 16f / 10f, modifier = Modifier.fillMaxWidth()) {
                vm.pickScenaObrazek(c.key, it)
            }
            if (i == 0 && c.obrazek != null) {
                Spacer(Modifier.height(4.dp))
                Text(t("Film začne přesně tímto obrázkem a bude mít jeho tvar."), style = MaterialTheme.typography.bodySmall, color = TextLow)
            }
            if (i == 0) {

                Spacer(Modifier.height(10.dp))
                VlozitDialogTlacitko(vm, maScenyNavic = s.sceny.size > 1 || c.repliky.isNotEmpty())
            }
        }

        Spacer(Modifier.height(10.dp))
        DarkTextField(value = c.popis, onValueChange = { vm.setScenaPopis(c.key, it) },
            placeholder = if (c.sObrazkem) t("Co se ve scéně děje, svými slovy") else t("Co je ve scéně a co se v ní děje, svými slovy"),
            minHeight = 88.dp, onClear = { vm.setScenaPopis(c.key, "") })

        Spacer(Modifier.height(10.dp))

        val max = Math.floor(ScenarFilm.maxSekund(i))
        val delka = ScenarFilm.delka(s, i)
        Text(
            if (ScenarFilm.prodlouzena(s, i)) t("Délka scény: %.1f s (prodlouženo kvůli replikám)").format(delka)
            else t("Délka scény: %.1f s").format(delka),
            style = MaterialTheme.typography.labelMedium, color = TextMid,
        )
        Slider(
            value = c.sekundy.coerceIn(ScenarFilm.MIN_SEKUND, max).toFloat(),
            onValueChange = { vm.setScenaSekundy(c.key, Math.round(it).toDouble()) },
            valueRange = ScenarFilm.MIN_SEKUND.toFloat()..max.toFloat(),
            steps = (max - ScenarFilm.MIN_SEKUND).toInt() - 1,
            colors = SliderDefaults.colors(thumbColor = Violet, activeTrackColor = Violet),
        )

        val sPodobou = s.postavy.filter { it.maPodobu }
        if (sPodobou.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(t("Kdo je ve scéně"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sPodobou.forEach { p ->
                    Volba(nazevPostavy(p, s), p.key in c.postavy) { vm.prepniScenaPostavu(c.key, p.key) }
                }
            }
        }
        if (s.mista.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(t("Kde"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Volba(t("Nezáleží"), c.misto == null) { vm.setScenaMisto(c.key, null) }
                s.mista.forEach { m -> Volba(nazevMista(m, s), c.misto == m.key) { vm.setScenaMisto(c.key, m.key) } }
            }
        }

        if (sPodobou.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(t("Repliky"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            c.repliky.forEach { r ->
                key(r.key) {
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface2).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                val nabidka = sPodobou.filter { it.key in c.postavy || it.key == r.speakerKey }.ifEmpty { sPodobou }
                                nabidka.forEach { p ->
                                    Volba(nazevPostavy(p, s), r.speakerKey == p.key) { vm.setReplika(c.key, r.key, postava = p.key) }
                                }
                            }
                            KrizekOdebrat(onClick = { vm.smazRepliku(c.key, r.key) }, popis = t("Odebrat repliku"),
                                velikost = 28.dp, ikona = 14.dp, barva = TextMid)
                        }
                        Spacer(Modifier.height(8.dp))
                        DarkTextField(value = r.text, onValueChange = { vm.setReplika(c.key, r.key, text = it) },
                            placeholder = t("Co řekne"), minHeight = 48.dp, onClear = { vm.setReplika(c.key, r.key, text = "") })
                        ReplikaHlas(s, r, vm, hraje == r.key, { prehraj(r) }, { vlastniZvuk(r.key) })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton(
                text = t("Přidat repliku"),
                icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), Cyan) },
                onClick = { vm.pridejRepliku(c.key) },
            )
        }
    }
}

@Composable
private fun ReplikaHlas(
    s: ObrazkovyScenar, r: ScenarReplika, vm: MainViewModel, hraje: Boolean, onPrehraj: () -> Unit, onVlastniZvuk: () -> Unit,
) {
    val postava = s.postava(r.speakerKey)
    val plati = s.hlasPlati(r)
    val vlastni = plati && r.spokenVoice == VLASTNI_ZVUK
    if (!vlastni) {
        Spacer(Modifier.height(8.dp))
        Dropdown(
            label = t("Emoce"),
            items = listOf("") + cz.promptlab.h3video.higgs.HiggsEmoce.NABIDKA_EMOCI,
            selected = cz.promptlab.h3video.higgs.HiggsEmoce.bezRychlosti(r.podani),
            render = { if (it.isEmpty()) t("bez podání") else it },
            onSelect = { vm.setScenarReplikaPodani(r.key, cz.promptlab.h3video.higgs.HiggsEmoce.sEmoci(it, r.podani)) },
        )
        Spacer(Modifier.height(6.dp))
        RychlostRepliky(
            rychlost = cz.promptlab.h3video.higgs.HiggsEmoce.rychlost(cz.promptlab.h3video.higgs.HiggsEmoce.zPodani(r.podani)),
            onVyber = { vm.setScenarReplikaPodani(r.key, cz.promptlab.h3video.higgs.HiggsEmoce.sRychlosti(r.podani, it)) },
        )
    }
    if (r.text.isBlank()) return
    Spacer(Modifier.height(8.dp))
    if (postava?.hlas == null && !vlastni) {
        Text(t("Bez hlasu z Higgse – repliku namluví H3 sám."), style = MaterialTheme.typography.bodySmall, color = TextLow)
    } else Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(if (plati) Ok.copy(alpha = .18f) else Cyan.copy(alpha = .16f))
                .clickable(enabled = r.status != VoiceStatus.RUNNING) { if (plati) onPrehraj() else vm.namluvScenarRepliku(r.key) },
            contentAlignment = Alignment.Center,
        ) {
            when {
                r.status == VoiceStatus.RUNNING -> CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                hraje -> Icon(Icons.Default.Stop, t("Zastavit"), Modifier.size(18.dp), Ok)
                plati -> Icon(Icons.Default.PlayArrow, t("Přehrát repliku"), Modifier.size(18.dp), Ok)
                else -> Icon(Icons.Default.RecordVoiceOver, t("Namluvit"), Modifier.size(18.dp), Cyan)
            }
        }
        if (plati && r.status != VoiceStatus.RUNNING && postava?.hlas != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Outline1.copy(alpha = .4f))
                    .clickable { vm.namluvScenarRepliku(r.key) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Refresh, t("Namluvit znovu"), Modifier.size(18.dp), TextMid) }
        }
        Spacer(Modifier.width(10.dp))
        val higgsNote by vm.higgsNote.collectAsStateWithLifecycle()
        val (zprava, barva) = when {
            r.status == VoiceStatus.FAILED && r.error.isNotBlank() -> r.error to Amber
            r.status == VoiceStatus.RUNNING -> higgsNote.ifBlank { t("Namlouvám…") } to TextMid
            plati -> t("Hlas je hotový (%.1f s)").format(r.audioSeconds) to Ok
            r.audio != null -> t("Text se změnil – namluv znovu") to Amber
            else -> t("Ťukni pro namluvení") to TextLow
        }
        Text(zprava, style = MaterialTheme.typography.bodySmall, color = barva)
    }
    if (r.status == VoiceStatus.RUNNING) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { r.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth(),
            color = Cyan, trackColor = Outline1, gapSize = 0.dp, drawStopIndicator = {},
        )
    }
    Spacer(Modifier.height(6.dp))
    TagChip(text = if (plati) t("Vyměnit za vlastní zvuk") else t("Vložit vlastní zvuk"), active = false) { onVlastniZvuk() }
}

@Composable
private fun VlozitDialogTlacitko(vm: MainViewModel, maScenyNavic: Boolean) {
    var otevreno by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val chyba by vm.scenarDialogChyba.collectAsStateWithLifecycle()
    OutlineButton(
        text = t("Vložit dialog k této fotce"),
        icon = { Icon(Icons.Default.RecordVoiceOver, null, Modifier.size(18.dp), Cyan) },
        modifier = Modifier.fillMaxWidth(),
        onClick = { vm.zavriScenarDialogChybu(); otevreno = true },
    )
    if (!otevreno) return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { otevreno = false },
        title = { Text(t("Vložit dialog")) },
        text = {
            Column {
                Text(t("Každou repliku na nový řádek jako „Muž: …“ nebo „Žena: …“. Co se má stát, napiš na samostatný řádek – stane se po replice nad ním."),
                    style = MaterialTheme.typography.bodySmall, color = TextMid)
                if (maScenyNavic) {
                    Spacer(Modifier.height(6.dp))
                    Text(t("Vložení nahradí současné scény."), style = MaterialTheme.typography.bodySmall, color = Amber)
                }
                Spacer(Modifier.height(10.dp))
                DarkTextField(value = text, onValueChange = { text = it; vm.zavriScenarDialogChybu() },
                    placeholder = t("Muž: „…“\nŽena: „…“"), minHeight = 180.dp, rostouci = true, maxHeight = 360.dp,
                    onClear = { text = "" }, oblibena = false)
                chyba?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Amber)
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(enabled = text.isNotBlank(), onClick = {
                if (vm.vlozScenarDialog(text)) { otevreno = false; text = "" }
            }) { Text(t("Vložit")) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { otevreno = false }) { Text(t("Zrušit")) } },
    )
}

@Composable
private fun Volba(text: String, vybrano: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (vybrano) Violet.copy(alpha = .22f) else Surface2)
            .border(1.dp, if (vybrano) Violet else Outline1, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (vybrano) TextHi else TextMid, maxLines = 1)
    }
}
