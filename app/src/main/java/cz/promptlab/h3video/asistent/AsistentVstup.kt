package cz.promptlab.h3video.asistent

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.DarkTextField
import cz.promptlab.h3video.ui.GradientButton
import cz.promptlab.h3video.ui.OutlineButton
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import kotlinx.coroutines.launch

internal fun rolePriloh(druh: String): List<String> = when (druh) {
    "video" -> listOf("Předloha pohybu", "Video k úpravě", "Pozadí")
    "audio" -> listOf("Hlas", "Hudba", "Zvuk k videu")
    else -> listOf("Postava", "Pozadí", "Předloha", "Styl", "První snímek", "Poslední snímek")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DialogPrilohy(p: AsPriloha, poradi: Int, celkem: Int, vm: AsistentViewModel, onZavrit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZavrit, containerColor = Surface1,
        title = { Text(t("Příloha %d").format(poradi), color = TextHi) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(t("K čemu je? Když nic nevybereš, Claude to pozná ze zadání."), color = TextMid, style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("") + rolePriloh(p.druh)).forEach { r ->
                        val vybrano = p.role == r
                        Box(Modifier.clip(RoundedCornerShape(50)).background(if (vybrano) Violet.copy(alpha = 0.25f) else Color.Transparent)
                            .border(1.dp, if (vybrano) Violet else Outline1, RoundedCornerShape(50))
                            .clickable { vm.nastavRoli(p.klic, r) }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(if (r.isEmpty()) t("Bez role") else t(r), color = TextHi, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (celkem > 1) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t("Pořadí"), color = TextMid, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.posunPrilohu(p.klic, -1) }, enabled = poradi > 1) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = t("Posunout přílohu dopředu"), tint = if (poradi > 1) TextHi else TextLow)
                    }
                    Text("$poradi / $celkem", color = TextHi)
                    IconButton(onClick = { vm.posunPrilohu(p.klic, 1) }, enabled = poradi < celkem) {
                        Icon(Icons.Default.ChevronRight, contentDescription = t("Posunout přílohu dozadu"), tint = if (poradi < celkem) TextHi else TextLow)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onZavrit) { Text(t("Hotovo"), color = TextHi) } },
        dismissButton = { TextButton(onClick = { vm.odeberPrilohu(p.klic); onZavrit() }) { Text(t("Odebrat přílohu"), color = TextMid) } },
    )
}

@Composable
internal fun PripojeniClauda(vm: AsistentViewModel, stav: AsStav) {
    val pripojuji by vm.pripojuji.collectAsStateWithLifecycle()
    val okno by vm.oknoPrihlaseni.collectAsStateWithLifecycle()
    val dotazOkno by vm.dotazOkno.collectAsStateWithLifecycle()
    dotazOkno?.let { veta ->
        AlertDialog(
            onDismissRequest = { vm.zrusDotazOkno() },
            containerColor = Surface1,
            title = { Text(t("Otevřít okno na počítači?"), color = TextHi) },
            text = { Text(veta, color = TextMid) },
            confirmButton = { TextButton(onClick = { vm.pripojClauda(potvrzeno = true) }) { Text(t("Otevřít"), color = TextHi) } },
            dismissButton = { TextButton(onClick = { vm.zrusDotazOkno() }) { Text(t("Zrušit"), color = TextMid) } },
        )
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(t("Připoj Clauda"), color = TextHi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(stav.claudeDuvod.ifBlank { t("Asistent potřebuje Claude Code na počítači.") }, color = TextMid, style = MaterialTheme.typography.bodyMedium)
        stav.krokyPripojeni.forEachIndexed { i, k ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Surface2), contentAlignment = Alignment.Center) { Text("${i + 1}", color = TextHi, fontSize = 13.sp) }
                Text(k, color = TextHi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        if (pripojuji) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
            Text(if (okno) t("Na počítači je otevřené okno s přihlášením. Čekám, až se přihlásíš.") else t("Ověřuji připojení Clauda"), color = TextMid, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        }
        if (stav.jdePripojit && !pripojuji) GradientButton(t("Připojit Clauda")) { vm.pripojClauda() }
        OutlineButton(t("Zkontrolovat připojení"), modifier = Modifier.fillMaxWidth()) { vm.obnovStav() }
    }
}

@Composable
internal fun CoVsechnoUmim(onPriklad: (String) -> Unit) {
    var otevreno by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1)) {
        Row(Modifier.fillMaxWidth().clickable { otevreno = !otevreno }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t("Co všechno umím"), color = TextHi, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(if (otevreno) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (otevreno) t("Sbalit") else t("Rozbalit"), tint = TextMid)
        }
        if (otevreno) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(t("Ovládám všechny karty appky. Ťukni na příklad a uprav si ho."), color = TextMid, style = MaterialTheme.typography.bodySmall)
            listOf(
                t("Obrázek") to t("Plakát kavárny s nápisem Dnes otevřeno, na výšku"),
                t("Úprava fotky") to t("Na přiložené fotce změň denní světlo na západ slunce"),
                t("Retuš") to t("Z přiložené fotky odstraň věc, kterou označím"),
                t("Video") to t("Z přiložené fotky udělej pětivteřinové video, jak se postava usměje a zamává"),
                t("Video podle předlohy") to t("Postavu z fotky rozpohybuj podle přiloženého videa"),
                t("Mluvící postava") to t("Postava z fotky řekne: Dobrý den, vítejte u nás"),
                t("Hlas a dialog") to t("Namluv krátký rozhovor dvou lidí o počasí"),
                t("Hudba") to t("Veselá písnička o pondělí, minutu dlouhá"),
                t("Storyboard a film") to t("Nakresli storyboard o psovi, který hledá míček, a udělej z něj krátký film s hudbou a titulky"),
                t("Zvětšení a vylepšení") to t("Přiloženou fotku zvětši na dvojnásobek a zaostři"),
                t("Jiný úhel kamery") to t("Ukaž přiloženou fotku z pohledu zleva"),
                t("3D model") to t("Z přiložené fotky udělej 3D model"),
                t("Z galerie") to t("Vezmi poslední video z galerie a zvětši ho"),
                t("Víc kroků najednou") to t("Vytvoř obrázek robota na pláži, udělej z něj krátké video a přidej k němu hudbu"),
            ).forEach { (oblast, priklad) ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPriklad(priklad) }.padding(vertical = 6.dp)) {
                    Text(oblast, color = Cyan, style = MaterialTheme.typography.labelMedium)
                    Text(priklad, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ObrazekPc(vm: AsistentViewModel, soubor: String, sirka: Int, cast: Float?, modifier: Modifier, popis: String?, orez: Boolean = false) {
    val obr by produceState<Bitmap?>(null, soubor, sirka, cast) { value = vm.obrazekVstupu(soubor, sirka, cast) }
    Box(modifier.background(Surface2), contentAlignment = Alignment.Center) {
        val b = obr
        if (b != null) Image(b.asImageBitmap(), popis, Modifier.fillMaxSize(), contentScale = if (orez) ContentScale.Crop else ContentScale.Fit)
        else CircularProgressIndicator(Modifier.size(20.dp), color = TextMid, strokeWidth = 2.dp)
    }
}

@Composable
internal fun VstupOdCloveka(vm: AsistentViewModel, z: AsZakazka, v: AsVstup, onMaska: (Bitmap) -> Unit) {
    val posilam by vm.posilam.collectAsStateWithLifecycle()
    val rozsah = rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1).border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(t("Potřebuji tvůj vstup"), color = Amber, style = MaterialTheme.typography.labelLarge)
        Text(v.otazka.ifBlank { AsTexty.kdoPracuje(z) }, color = TextHi, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        when (v.druh) {
            "maska" -> {
                var nacitam by remember { mutableStateOf(false) }
                var chyba by remember { mutableStateOf(false) }
                ObrazekPc(vm, v.soubor, 720, null, Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)), t("Fotka, na které označíš místo"))
                Text(t("Otevře se fotka. Prstem začmárej místo, které se má změnit, a potvrď."), color = TextMid, style = MaterialTheme.typography.bodySmall)
                if (chyba) Text(t("Fotku se nepodařilo načíst z počítače. Zkus to znovu."), color = Amber, style = MaterialTheme.typography.bodySmall)
                GradientButton(if (nacitam) t("Načítám fotku…") else if (posilam) t("Posílám…") else t("Označit místo na fotce"), enabled = !nacitam && !posilam) {
                    nacitam = true
                    chyba = false
                    rozsah.launch {
                        val b = vm.obrazekVstupu(v.soubor, 1536)
                        nacitam = false
                        if (b == null) chyba = true else onMaska(b)
                    }
                }
            }
            "fotka" -> {
                val vyber = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.posliFotku(uri) }
                Text(t("Vyber fotku z galerie, zakázka pak bude pokračovat sama."), color = TextMid, style = MaterialTheme.typography.bodySmall)
                GradientButton(if (posilam) t("Posílám…") else t("Přidat fotku"), enabled = !posilam) {
                    vyber.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            else -> VyberZRady(vm, v, posilam)
        }
    }
}

@Composable
private fun VyberZRady(vm: AsistentViewModel, v: AsVstup, posilam: Boolean) {
    var vybrano by rememberSaveable(v.krok) { mutableIntStateOf(0) }
    var slovy by rememberSaveable(v.krok) { mutableStateOf("") }
    val (naslouchani, prepniDiktat) = rememberNaslouchani(vm.ucho)
    if (v.druh == "policko") {
        val obr by produceState<Bitmap?>(null, v.soubor) { value = vm.obrazekVstupu(v.soubor, 1280) }
        val pomer = obr?.let { it.width.toFloat() / it.height.coerceAtLeast(1) } ?: 1f
        Box(Modifier.fillMaxWidth().aspectRatio(pomer).clip(RoundedCornerShape(12.dp)).background(Surface2)) {
            obr?.let { Image(it.asImageBitmap(), t("List s políčky"), Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
                ?: CircularProgressIndicator(Modifier.align(Alignment.Center).size(22.dp), color = TextMid, strokeWidth = 2.dp)
            Column(Modifier.fillMaxSize()) {
                for (r in 0 until v.radku) Row(Modifier.fillMaxWidth().weight(1f)) {
                    for (s in 0 until v.sloupcu) {
                        val n = r * v.sloupcu + s + 1
                        val je = vybrano == n
                        Box(Modifier.weight(1f).fillMaxSize().border(if (je) 3.dp else 1.dp, if (je) Cyan else Color.White.copy(alpha = 0.35f))
                            .background(if (je) Cyan.copy(alpha = 0.18f) else Color.Transparent)
                            .semantics { contentDescription = t("Políčko %d").format(n) }
                            .clickable { vybrano = n; slovy = "" }) {
                            Text("$n", Modifier.padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 7.dp, vertical = 1.dp),
                                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    } else {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in 1..v.pocet.coerceIn(1, 24)) {
                val je = vybrano == n
                Box(Modifier.width(150.dp).height(110.dp).clip(RoundedCornerShape(10.dp)).border(if (je) 3.dp else 1.dp, if (je) Cyan else Outline1, RoundedCornerShape(10.dp))
                    .clickable { vybrano = n; slovy = "" }) {
                    ObrazekPc(vm, v.soubor, 320, (n - 1f) / (v.pocet - 1).coerceAtLeast(1), Modifier.fillMaxSize(), t("Snímek %d").format(n), orez = true)
                    Text("$n", Modifier.padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 7.dp, vertical = 1.dp),
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.weight(1f)) {
            DarkTextField(value = slovy, onValueChange = { slovy = it; if (it.isNotBlank()) vybrano = 0 },
                placeholder = if (naslouchani.bezi) t("Poslouchám…") else t("Nebo to řekni slovy: třetí, poslední…"),
                minHeight = 48.dp, rostouci = true, diktat = false, oblibena = false)
        }
        IconButton(onClick = { vm.zastavRozhovor(); prepniDiktat(slovy, arrayListOf()) { slovy = it; if (it.isNotBlank()) vybrano = 0 } }) {
            Icon(if (naslouchani.bezi) Icons.Default.Stop else Icons.Default.Mic, contentDescription = if (naslouchani.bezi) t("Ukončit diktování") else t("Říct to hlasem"),
                tint = if (naslouchani.bezi) Cyan else TextMid)
        }
    }
    naslouchani.hlaska?.let { Text(it, color = Amber, style = MaterialTheme.typography.bodySmall) }
    val volba = if (vybrano > 0) "$vybrano" else slovy.trim()
    GradientButton(
        when {
            posilam -> t("Posílám…")
            vybrano > 0 && v.druh == "policko" -> t("Vybrat políčko %d").format(vybrano)
            vybrano > 0 -> t("Vybrat snímek %d").format(vybrano)
            else -> t("Potvrdit výběr")
        }, enabled = volba.isNotBlank() && !posilam,
    ) { naslouchani.skonci { vm.posliVolbu(if (vybrano > 0) "$vybrano" else slovy.trim()) } }
    if (volba.isBlank()) Text(if (v.druh == "policko") t("Klepni na políčko, nebo ho řekni slovy.") else t("Klepni na snímek, nebo ho řekni slovy."),
        color = TextMid, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun ZmenaPlanu(vm: AsistentViewModel, onZavrit: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val (naslouchani, prepniDiktat) = rememberNaslouchani(vm.ucho)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t("Co mám na plánu změnit?"), color = TextHi, style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) {
                DarkTextField(value = text, onValueChange = { text = it; naslouchani.rucniOprava(it) },
                    placeholder = if (naslouchani.bezi) t("Poslouchám…") else t("Například: kratší video, na šířku, jiný model"),
                    minHeight = 48.dp, rostouci = true, diktat = false, oblibena = false)
            }
            IconButton(onClick = { vm.zastavRozhovor(); prepniDiktat(text, vm.slovaProDiktat()) { text = it } }) {
                Icon(if (naslouchani.bezi) Icons.Default.Stop else Icons.Default.Mic, contentDescription = if (naslouchani.bezi) t("Ukončit diktování") else t("Říct to hlasem"),
                    tint = if (naslouchani.bezi) Cyan else TextMid)
            }
        }
        naslouchani.hlaska?.let { Text(it, color = Amber, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlineButton(t("Zpět")) { naslouchani.zavri(); onZavrit() }
            GradientButton(t("Upravit plán"), enabled = text.isNotBlank(), modifier = Modifier.weight(1f)) {
                naslouchani.skonci { if (text.isNotBlank()) { vm.zmenPlan(text); onZavrit() } }
            }
        }
    }
}
