package cz.promptlab.h3video.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.SbDialogy
import cz.promptlab.h3video.data.SbFilmPrepis
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbNamlouvani
import cz.promptlab.h3video.data.VoiceSource
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.util.LinePlayer
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SbDialogySekce(vm: MainViewModel, scene: SbFilmScene) {
    val repliky = scene.panely.flatMap { p -> SbFilmPrepis.repliky(p.repliky).mapIndexed { i, (kdo, text) -> Triple(p, i, kdo.trim() to text) } }

    if (repliky.isEmpty() && scene.panely.isNotEmpty()) return
    val stavy by vm.sbNamlouvani.collectAsStateWithLifecycle()
    val prubeh by vm.sbNamlouvaniPrubeh.collectAsStateWithLifecycle()

    val behOd by vm.sbBehOd.collectAsStateWithLifecycle()
    val namlouva by vm.sbNamlouva.collectAsStateWithLifecycle()
    val volno = prubeh == null && behOd == 0L && namlouva == 0
    val player = remember { LinePlayer() }
    var hraje by remember { mutableStateOf<Int?>(null) }

    var chybaUkazky by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { player.stop() } }

    LaunchedEffect(scene.dialogyHiggs) { if (scene.dialogyHiggs && vm.voices.value.isEmpty()) vm.loadVoices(startIfNeeded = false) }

    var vzorekPro by rememberSaveable { mutableStateOf<String?>(null) }

    var doKnihovnyPro by remember { mutableStateOf<String?>(null) }

    var vzorekDoKnihovny by rememberSaveable { mutableStateOf(false) }

    val vyberVzorek = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        vzorekPro?.let { kdo ->

            val doKnihovny = vzorekDoKnihovny
            vm.setSbVzorekMluvciho(kdo, uri) { if (doKnihovny) doKnihovnyPro = kdo }
        }
        vzorekPro = null; vzorekDoKnihovny = false
    }
    val ukladaniHlasu by vm.sbUkladaniHlasu.collectAsStateWithLifecycle()
    var zvukPro by rememberSaveable { mutableStateOf<Pair<Int, Int>?>(null) }
    val vyberZvuk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        zvukPro?.let { (c, i) -> vm.setSbZvukRepliky(c, i, uri) }
        zvukPro = null
    }

    SkladaciSekce(
        title = t("Dialogy"),
        souhrn = if (!scene.dialogyHiggs) t("vypnuto")
        else if (repliky.isEmpty()) t("zapnuto")
        else SbNamlouvani.souhrn(scene),
        klic = "sbfilm_dialogy",

        otevrit = prubeh != null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = scene.dialogyHiggs, onCheckedChange = { vm.setSbDialogyHiggs(it) })
            Spacer(Modifier.width(8.dp))
            Text(t("Zapnout"), style = MaterialTheme.typography.bodyMedium, color = TextMid)
        }
        if (!scene.dialogyHiggs) return@SkladaciSekce

        val modelFilmu = cz.promptlab.h3video.data.HlasovyModel.z(scene.hlasovyModel)
        Spacer(Modifier.size(4.dp))
        Dropdown(
            label = t("Hlasový model"),
            items = cz.promptlab.h3video.data.HlasovyModel.entries.toList(),
            selected = modelFilmu,
            render = { it.nazev },
            onSelect = { vm.setSbHlasovyModel(it) },
        )

        val emoceVHlasu by vm.emoceVHlasu.collectAsStateWithLifecycle()
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Switch(checked = emoceVHlasu, onCheckedChange = { vm.setEmoceVHlasu(it) })
            Spacer(Modifier.width(8.dp))
            Text(t("Emoce z podání do hlasu"), style = MaterialTheme.typography.bodyMedium, color = TextMid)
        }

        if (emoceVHlasu) Text(
            t("Slova jako vyděšeně, naštvaně, ironicky, šeptem nebo křičí se pošlou Higgsu jako emoce. Hlas zní výrazněji, ale může být vyšší než vzorek. Repliky se změněným podáním se namluví znovu."),
            style = MaterialTheme.typography.bodySmall, color = TextLow,
        )

        Text(t("Repliky přesně na čas (bez ruchů)"), style = MaterialTheme.typography.labelMedium, color = TextLow)
        PillRow(
            items = listOf(false, true),
            selected = scene.zamcenaStopa,
            label = { if (it) t("Zapnuto") else t("Vypnuto") },
            onSelect = { vm.setSbZamcenaStopa(it) },
        )
        PrestatCekatNaPocitac(vm)

        val mluvci = repliky.map { it.third.first }.distinctBy { it.lowercase() }
        val hlasyKnihovny by vm.voices.collectAsStateWithLifecycle()
        val stitky = remember(scene.panely, scene.hlasy, scene.vzhled, scene.scenar, scene.nazev, scene.hudbaStyl) {
            SbDialogy.stitkyObsazeni(scene)
        }
        mluvci.forEachIndexed { poradi, kdo ->
            var otevreno by remember(kdo) { mutableStateOf(false) }
            val hlas = SbDialogy.hlasMluvciho(scene, kdo)
            val auto = hlas != null && SbDialogy.jeAuto(scene, kdo)

            val vzorekChybi = hlas is VoiceSource.Sample && !hlas.file.isFile
            val kodUkazky = -(poradi + 1)
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {

                    TextVesel(kdo, MaterialTheme.typography.labelLarge, Amber, modifier = Modifier.width(96.dp))
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .clickable { otevreno = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (auto) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                            if (auto) t("Vybráno automaticky") else null, Modifier.size(16.dp), Cyan)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                vzorekChybi && SbDialogy.hlasZKnihovnyPostav(scene, kdo) -> t("Hlas postavy chybí")
                                vzorekChybi -> t("vzorek chybí")
                                hlas is VoiceSource.Library -> hlas.voiceName
                                hlas is VoiceSource.Sample -> hlas.label
                                else -> t("Vybrat hlas")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (vzorekChybi) Amber else if (hlas != null) TextHi else TextMid,
                        )
                    }
                }

                val stitkyPostavy = stitky.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value.orEmpty()
                if (auto && stitkyPostavy.isNotEmpty()) Text(
                    stitkyPostavy.joinToString(" · ") { t(it) },
                    style = MaterialTheme.typography.labelSmall, color = TextLow,
                    modifier = Modifier.padding(start = 96.dp),
                )
                FlowRow(Modifier.padding(start = 96.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {

                    if (hlas != null && !vzorekChybi) IconButton(onClick = {
                        if (hraje == kodUkazky) { player.stop(); hraje = null }
                        else scope.launch {
                            chybaUkazky = null
                            val f = when (hlas) {
                                is VoiceSource.Library -> vm.ukazkaHlasu(hlas.voiceId)
                                is VoiceSource.Sample -> hlas.file.takeIf { it.isFile }
                            }
                            if (f == null) { chybaUkazky = kodUkazky; return@launch }
                            hraje = kodUkazky
                            player.play(kodUkazky, f) { if (hraje == kodUkazky) hraje = null }
                        }
                    }) {
                        Icon(if (hraje == kodUkazky) Icons.Default.Stop else Icons.Default.PlayArrow, t("Ukázka hlasu"), tint = TextHi)
                    }
                    if (hlas is VoiceSource.Sample && !vzorekChybi && ukladaniHlasu == null) IconButton(onClick = { doKnihovnyPro = kdo }) {
                        Icon(Icons.Default.LibraryAdd, t("Uložit do knihovny Higgse"), tint = Cyan)
                    }
                    if (hlasyKnihovny.isNotEmpty()) IconButton(onClick = { vm.dalsiSbHlas(kdo) }) {
                        Icon(Icons.Default.Autorenew, t("Jiný hlas"), tint = Cyan)
                    }
                    if (hlas != null && !auto) IconButton(onClick = { vm.setSbHlasMluvciho(kdo, null) }) {
                        Icon(Icons.Default.Close, t("Odebrat hlas"), Modifier.size(16.dp), TextMid)
                    }
                }
                if (chybaUkazky == kodUkazky) Text(
                    t("Ukázku se nepodařilo přehrát."), style = MaterialTheme.typography.labelSmall, color = Amber,
                    modifier = Modifier.padding(start = 96.dp),
                )
                ukladaniHlasu?.takeIf { it.first.equals(kdo, ignoreCase = true) }?.let { (_, zprava) ->
                    Text(zprava, style = MaterialTheme.typography.labelSmall, color = TextMid,
                        modifier = Modifier.padding(start = 96.dp).clickable { vm.zavriSbUkladaniHlasu() })
                }
                if (otevreno) HlasVyberDialog(
                    vm = vm,
                    vybranyId = (hlas as? VoiceSource.Library)?.voiceId,
                    onVyber = { v -> vm.setSbHlasMluvciho(kdo, VoiceSource.Library(v.id, v.name)) },
                    onZavrit = { otevreno = false },
                ) { zavrit ->
                    OutlineButton(t("Naklonovat ze zvukového souboru"), color = TextMid, modifier = Modifier.fillMaxWidth()) {
                        vzorekPro = kdo; zavrit(); vyberVzorek.launch(TYPY_ZVUKU)
                    }
                    OutlineButton(t("Uložit hlas do knihovny ze souboru"), color = TextMid, modifier = Modifier.fillMaxWidth()) {
                        vzorekPro = kdo; vzorekDoKnihovny = true; zavrit(); vyberVzorek.launch(TYPY_ZVUKU)
                    }
                }
            }
        }

        doKnihovnyPro?.let { kdo ->
            var nazev by remember(kdo) { mutableStateOf(kdo) }
            AlertDialog(
                onDismissRequest = { doKnihovnyPro = null },
                title = { Text(t("Uložit do knihovny Higgse")) },
                text = {
                    OutlinedTextField(value = nazev, onValueChange = { nazev = it }, singleLine = true,
                        label = { Text(t("Jméno hlasu")) })
                },
                confirmButton = {
                    TextButton(enabled = nazev.isNotBlank(), onClick = {
                        vm.ulozSbVzorekDoKnihovny(kdo, nazev); doKnihovnyPro = null
                    }) { Text(t("Uložit")) }
                },
                dismissButton = { TextButton(onClick = { doKnihovnyPro = null }) { Text(t("Zrušit")) } },
            )
        }

        SbNamlouvani.radky(scene, stavy).forEach { r ->
            val nahravka = r.nahravka
            val kod = r.cislo * 100 + r.index
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("${r.cislo} · ${r.kdo}: „${r.text}“", style = MaterialTheme.typography.bodySmall, color = TextHi)
                Text(
                    r.stav,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (r.druh == SbNamlouvani.Druh.NAMLUVENO) Cyan else TextLow,
                )

                val panel = scene.panely.firstOrNull { it.cislo == r.cislo }
                val celePodani = panel?.podani?.takeIf { it.isNotBlank() }?.split(";")?.getOrNull(r.index)?.trim().orEmpty()
                if (emoceVHlasu) {
                    val ted = cz.promptlab.h3video.higgs.HiggsEmoce.bezRychlosti(celePodani)
                    val nabidka = listOf("") + (if (ted.isNotEmpty() && ted !in cz.promptlab.h3video.higgs.HiggsEmoce.NABIDKA_EMOCI) listOf(ted) else emptyList()) +
                        cz.promptlab.h3video.higgs.HiggsEmoce.NABIDKA_EMOCI
                    Spacer(Modifier.size(4.dp))
                    Dropdown(
                        label = t("Emoce"),
                        items = nabidka,
                        selected = ted,
                        render = { if (it.isEmpty()) t("bez podání") else it },
                        onSelect = { vm.setSbPodaniRepliky(r.cislo, r.index, cz.promptlab.h3video.higgs.HiggsEmoce.sEmoci(it, celePodani)) },
                    )
                }

                val vlastni = scene.modelReplik[SbDialogy.klic(r.cislo, r.index)]?.let { cz.promptlab.h3video.data.HlasovyModel.z(it) }
                Spacer(Modifier.size(4.dp))
                Dropdown(
                    label = t("Model"),
                    items = listOf<cz.promptlab.h3video.data.HlasovyModel?>(null) + cz.promptlab.h3video.data.HlasovyModel.entries,
                    selected = vlastni,
                    render = { it?.nazev ?: t("jako film (%s)").format(modelFilmu.nazev) },
                    onSelect = { vm.setSbModelRepliky(r.cislo, r.index, it) },
                )

                val replika = SbDialogy.Replika(r.cislo, r.index, r.kdo, r.text)
                Spacer(Modifier.size(6.dp))
                RychlostRepliky(
                    rychlost = cz.promptlab.h3video.higgs.HiggsEmoce.rychlost(SbDialogy.podaniKNamluveni(scene, replika)),
                    onVyber = { vm.setSbPodaniRepliky(r.cislo, r.index, SbDialogy.sRychlosti(scene, replika, it)) },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { vm.namluvSbRepliky(r.cislo, r.index) }, enabled = volno) {
                        Icon(Icons.Default.Mic, t("Namluvit"), tint = if (volno) Cyan else TextLow)
                    }
                    if (nahravka != null) IconButton(onClick = {
                        if (hraje == kod) { player.stop(); hraje = null }
                        else { hraje = kod; player.play(kod, nahravka.soubor) { hraje = null } }
                    }) {
                        Icon(if (hraje == kod) Icons.Default.Stop else Icons.Default.PlayArrow, t("Přehrát"), tint = TextHi)
                    }
                    IconButton(onClick = { zvukPro = r.cislo to r.index; vyberZvuk.launch(TYPY_ZVUKU) }) {
                        Icon(Icons.Default.AudioFile, t("Zvukový soubor"), tint = TextMid)
                    }
                    if (nahravka != null) IconButton(onClick = { vm.smazSbNahravku(r.cislo, r.index) }) {
                        Icon(Icons.Default.Close, t("Odebrat"), tint = TextLow)
                    }
                }
            }
        }
        if (prubeh == null && SbDialogy.chybejici(scene).isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            OutlineButton(t("Namluvit repliky"), color = Cyan, modifier = Modifier.fillMaxWidth(), enabled = volno) { vm.namluvSbRepliky() }
        }

        SbPrubehUKroku(vm, 3)
    }
}

private val TYPY_ZVUKU = arrayOf("audio/*", "application/ogg", "video/mp4")
