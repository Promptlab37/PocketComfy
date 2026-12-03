package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.HlasFiltr
import cz.promptlab.h3video.data.HlasOsa
import cz.promptlab.h3video.data.HlasyKategorie
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.Voice
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.nadpisSekce
import cz.promptlab.h3video.ui.theme.nadpisSekceStyl
import cz.promptlab.h3video.util.LinePlayer
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HlasVyberDialog(
    vm: MainViewModel,
    vybranyId: String?,
    onVyber: (Voice) -> Unit,
    onZavrit: () -> Unit,
    doplnky: @Composable ColumnScope.(zavrit: () -> Unit) -> Unit = {},
) {
    val hlasy by vm.voices.collectAsStateWithLifecycle()
    val oblibene by vm.hlasyOblibene.collectAsStateWithLifecycle()
    val naposledy by vm.hlasyNaposledy.collectAsStateWithLifecycle()
    val obnova by vm.hlasyObnova.collectAsStateWithLifecycle()
    val obnovuji by vm.hlasyObnovuji.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.loadVoices(startIfNeeded = vm.voices.value.isEmpty()) }

    var hledat by rememberSaveable { mutableStateOf("") }
    var vyber by remember { mutableStateOf<Map<HlasOsa, String>>(emptyMap()) }
    val filtr = HlasFiltr(vyber, hledat)
    val nabidka = remember(hlasy, filtr) { HlasyKategorie.nabidka(hlasy, filtr) }
    val sekce = remember(hlasy, filtr, oblibene, naposledy) { HlasyKategorie.sekce(hlasy, filtr, oblibene, naposledy) }
    val vicJazyku = remember(hlasy) { hlasy.map { HlasyKategorie.kategorie(it).jazyk }.toSet().size > 1 }

    val player = remember { LinePlayer() }
    var hraje by remember { mutableStateOf<String?>(null) }
    var nacita by remember { mutableStateOf<String?>(null) }
    var chybaUkazky by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { player.stop() } }
    fun prehraj(id: String) {
        if (hraje == id || nacita == id) { player.stop(); hraje = null; nacita = null; return }
        player.stop(); hraje = null; nacita = id; chybaUkazky = null
        scope.launch {
            val f = vm.ukazkaHlasu(id)
            if (nacita != id) return@launch
            nacita = null
            if (f != null) { hraje = id; player.play(id.hashCode(), f) { if (hraje == id) hraje = null } }
            else chybaUkazky = id
        }
    }
    val zavrit = { player.stop(); onZavrit() }

    Dialog(onDismissRequest = zavrit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Ink).systemBarsPadding().imePadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t("Vybrat hlas"), style = MaterialTheme.typography.titleMedium, color = TextHi,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = zavrit) { Icon(Icons.Default.Close, t("Zavřít"), tint = TextMid) }
            }
            DarkTextField(
                value = hledat,
                onValueChange = { hledat = it },
                placeholder = t("Hledat hlas"),
                minHeight = 52.dp,
                singleLine = true,
                onClear = { hledat = "" },
            )

            Spacer(Modifier.height(8.dp))
            TagChip(
                text = if (obnovuji) t("Načítám hlasy z počítače…") else t("Načíst hlasy znovu z počítače"),
                active = false,
            ) { if (!obnovuji) vm.obnovHlasy() }
            obnova?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Amber, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                nabidka.forEach { (osa, volby) ->
                    item(key = "filtr_${osa.name}") {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            volby.forEach { v ->
                                Pill("%s %d".format(t(HlasyKategorie.popisek(osa, v.kod)), v.pocet), vyber[osa] == v.kod) {
                                    vyber = filtr.prepni(osa, v.kod).vyber
                                }
                            }
                        }
                    }
                }
                if (hlasy.isEmpty()) item {
                    Text(
                        t("Načítám hlasy z počítače…"), style = MaterialTheme.typography.bodySmall, color = TextMid,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else if (sekce.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t("Žádný hlas"), style = MaterialTheme.typography.bodyMedium, color = TextMid)
                        Spacer(Modifier.height(10.dp))
                        OutlineButton(t("Zrušit filtry"), color = TextHi) { hledat = ""; vyber = emptyMap() }
                    }
                }
                sekce.forEach { s ->
                    if (s.nazevCs.isNotEmpty()) item(key = "nadpis_${s.nazevCs}") {
                        Text(
                            nadpisSekce(t(s.nazevCs)), style = nadpisSekceStyl, color = TextMid,
                            modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                        )
                    }
                    items(s.hlasy, key = { "${s.nazevCs}_${it.id}" }) { v ->
                        HlasRadek(
                            v = v,
                            vybrany = v.id == vybranyId,
                            oblibeny = v.id in oblibene,
                            vicJazyku = vicJazyku,
                            hraje = hraje == v.id,
                            nacita = nacita == v.id,
                            chyba = chybaUkazky == v.id,
                            onPrehraj = { prehraj(v.id) },
                            onOblibeny = { vm.prepniOblibenyHlas(v.id) },
                            onVyber = {
                                player.stop()
                                vm.zapisPouzityHlas(v.id)
                                onVyber(v)
                                onZavrit()
                            },
                        )
                    }
                }
            }

            if (!WindowInsets.isImeVisible) Column(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { doplnky(zavrit) }
        }
    }
}

@Composable
private fun HlasRadek(
    v: Voice,
    vybrany: Boolean,
    oblibeny: Boolean,
    vicJazyku: Boolean,
    hraje: Boolean,
    nacita: Boolean,
    chyba: Boolean,
    onPrehraj: () -> Unit,
    onOblibeny: () -> Unit,
    onVyber: () -> Unit,
) {
    val k = HlasyKategorie.kategorie(v)
    val podtitul = listOfNotNull(
        k.pohlavi.takeIf { it.isNotEmpty() }?.let { t(HlasyKategorie.popisek(HlasOsa.POHLAVI, it)) },
        k.vek.takeIf { it.isNotEmpty() }?.let { t(HlasyKategorie.popisek(HlasOsa.VEK, it)) },
        k.jazyk.takeIf { vicJazyku && it.isNotEmpty() }?.uppercase(),
    ).joinToString(" · ")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (vybrany) Modifier.background(Cyan.copy(alpha = .12f)) else Modifier)
            .clickable(onClick = onVyber)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrehraj) {
            if (nacita) CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
            else Icon(if (hraje) Icons.Default.Stop else Icons.Default.PlayArrow, t("Přehrát"), tint = if (hraje) Cyan else TextMid)
        }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                v.name, style = MaterialTheme.typography.bodyMedium, color = if (vybrany) Cyan else TextHi,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (podtitul.isNotEmpty()) Text(podtitul, style = MaterialTheme.typography.labelSmall, color = TextLow, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (v.description.isNotBlank()) Text(v.description.trim(), style = MaterialTheme.typography.labelSmall, color = TextMid, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (chyba) Text(t("Ukázku se nepodařilo přehrát."), style = MaterialTheme.typography.labelSmall, color = Amber, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onOblibeny) {
            Icon(
                if (oblibeny) Icons.Default.Star else Icons.Default.StarBorder,
                if (oblibeny) t("Odebrat z oblíbených") else t("Přidat do oblíbených"),
                tint = if (oblibeny) Amber else TextLow,
            )
        }
    }
}
