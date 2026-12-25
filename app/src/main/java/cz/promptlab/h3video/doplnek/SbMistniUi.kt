package cz.promptlab.h3video.doplnek

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.delay
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.sbmistne.SbMistniFormat
import cz.promptlab.h3video.sbmistne.SbMistniMrizka
import cz.promptlab.h3video.sbmistne.SbMistniObraz
import cz.promptlab.h3video.sbmistne.SbMistniPisatel
import cz.promptlab.h3video.sbmistne.SbMistniPlan
import cz.promptlab.h3video.sbmistne.SbMistniScenar
import cz.promptlab.h3video.sbmistne.SbMistniZadani
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import cz.promptlab.h3video.ui.DarkTextField
import cz.promptlab.h3video.ui.EditToggleRow
import cz.promptlab.h3video.ui.GradientButton
import cz.promptlab.h3video.ui.KnihovnaPostavDialog
import cz.promptlab.h3video.ui.KrizekOdebrat
import cz.promptlab.h3video.ui.OutlineButton
import cz.promptlab.h3video.ui.PillRow
import cz.promptlab.h3video.ui.SectionCard
import cz.promptlab.h3video.ui.SilaLory
import cz.promptlab.h3video.ui.SkladaciSekce
import cz.promptlab.h3video.ui.VyberMedii
import cz.promptlab.h3video.ui.ZoomovaciObrazek
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SbMistniKarta(vm: MainViewModel) {
    val stav by SbMistniBeh.stav.collectAsStateWithLifecycle()
    val prubeh by SbMistniBeh.prubeh.collectAsStateWithLifecycle()
    val chyba by SbMistniBeh.chyba.collectAsStateWithLifecycle()
    val zprava by SbMistniBeh.zprava.collectAsStateWithLifecycle()
    val nabidka by SbMistniBeh.nabidkaMistniho.collectAsStateWithLifecycle()
    val nacteno by SbMistniBeh.nacteno.collectAsStateWithLifecycle()
    val pracuje = prubeh != null
    if (!nacteno) {
        Text(t("Načítám…"), style = MaterialTheme.typography.bodyMedium, color = TextLow)
        return
    }

    val zamceno = pracuje && stav.krok != SbMistniStav.Krok.LIST
    val fokus = LocalFocusManager.current
    LaunchedEffect(pracuje) { if (pracuje) fokus.clearFocus(force = true) }
    val naHlasku = remember { BringIntoViewRequester() }
    LaunchedEffect(chyba, zprava) {
        if (chyba != null || zprava != null) {
            delay(250)
            runCatching { naHlasku.bringIntoView() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StitekExperimentalni()
                Text(t("Kreslí MiniMax H3 Image"), style = MaterialTheme.typography.labelMedium, color = TextMid)
            }
            if (stav.krok == SbMistniStav.Krok.ZADANI) Text(
                t("Zkušební funkce: některá políčka můžou vyjít s chybou, jdou opravit jednotlivě."),
                style = MaterialTheme.typography.labelMedium, color = TextLow,
            )
        }

        if (chyba != null || zprava != null) Column(Modifier.bringIntoViewRequester(naHlasku), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            chyba?.let {
                Hlaska(it, Danger) { SbMistniBeh.zavriChybu() }

                if (nabidka && !pracuje) OutlineButton(t("Přepnout na místní model"), Modifier.fillMaxWidth(), color = Cyan) { SbMistniBeh.prepniNaMistni() }
            }
            zprava?.let { Hlaska(it, Cyan) { SbMistniBeh.zavriZpravu() } }
        }
        if (zamceno) Text(t("Storyboard se právě dělá — zadání teď nejde měnit. Zrušit ho můžeš dole."), style = MaterialTheme.typography.labelMedium, color = Amber)
        Box {
            Column(Modifier.alpha(if (zamceno) 0.55f else 1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (stav.krok) {
                    SbMistniStav.Krok.ZADANI -> Zadani(vm, stav, pracuje)
                    SbMistniStav.Krok.PLAN -> NahledPlanu(vm, stav, pracuje)
                    SbMistniStav.Krok.LIST -> HotovyList(vm, stav, pracuje)
                }
            }
            if (zamceno) Box(
                Modifier.matchParentSize().clearAndSetSemantics { }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
            )
        }
    }
}

@Composable
internal fun StitekExperimentalni() {
    Text(
        t("Experimentální"), style = MaterialTheme.typography.labelMedium, color = Amber,
        modifier = Modifier.border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun Hlaska(text: String, barva: Color, onZavrit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface1).border(1.dp, barva, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f))
        KrizekOdebrat(onClick = onZavrit, popis = t("Zavřít"))
    }
}

@Composable
private fun Zadani(vm: MainViewModel, stav: SbMistniStav, pracuje: Boolean) {
    SectionCard(title = t("Co se má stát?")) {
        DarkTextField(
            value = stav.zadani,
            onValueChange = { v -> SbMistniBeh.zmen { it.copy(zadani = v) } },
            placeholder = t("Popiš česky příběh nebo vlož hotový scénář…"),
            minHeight = 150.dp, rostouci = true, maxHeight = 320.dp,
            onClear = { SbMistniBeh.zmen { it.copy(zadani = "") } },

            oblibena = false,
        )

        val znaku = stav.zadani.trim().length
        if (znaku > SbMistniScenar.MAX_ZADANI * 8 / 10) Text(
            t("%d z %d znaků").format(znaku, SbMistniScenar.MAX_ZADANI), style = MaterialTheme.typography.labelMedium,
            color = if (znaku > SbMistniScenar.MAX_ZADANI) Danger else TextLow, modifier = Modifier.padding(top = 6.dp),
        )
    }

    VolbaPisatele(vm, t("Kdo napíše plán?"), pracuje)

    SectionCard(title = t("Kolik políček?")) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SbMistniMrizka.entries.forEach { m ->
                Dlazdice(stav.mrizka == m, !pracuje, Modifier.weight(1f), { SbMistniBeh.zmen { it.copy(mrizka = m) } }) {
                    Mrizka(m.sloupcu, m.radku, Modifier.size(width = 34.dp, height = 44.dp), if (stav.mrizka == m) Cyan else TextLow)
                    Text("${m.sloupcu}×${m.radku}", style = MaterialTheme.typography.titleSmall, color = TextHi)
                    Text((if (m.policek in 2..4) t("%d políčka") else t("%d políček")).format(m.policek), style = MaterialTheme.typography.labelSmall, color = TextLow, maxLines = 1)
                }
            }
        }
    }

    SectionCard(title = t("Formát filmu")) {
        val (w, h) = remember(stav.mrizka, stav.format) { SbMistniZadani.platno(stav.mrizka, stav.format) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SbMistniFormat.entries.forEach { f ->
                    Dlazdice(stav.format == f, !pracuje, Modifier.weight(1f), { SbMistniBeh.zmen { it.copy(format = f) } }) {
                        Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.height(if (f.h >= f.w) 34.dp else 19.dp).aspectRatio(f.w.toFloat() / f.h)
                                    .border(1.5.dp, if (stav.format == f) Cyan else TextLow, RoundedCornerShape(3.dp)),
                            )
                        }
                        Text("${f.w}:${f.h}", style = MaterialTheme.typography.titleSmall, color = TextHi)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    val pomer = w.toFloat() / h
                    Mrizka(
                        stav.mrizka.sloupcu, stav.mrizka.radku,
                        (if (pomer >= 1f) Modifier.width(64.dp) else Modifier.height(64.dp)).aspectRatio(pomer), TextMid,
                    )
                }
                Text(t("List bude %d × %d bodů.").format(w, h), style = MaterialTheme.typography.labelMedium, color = TextLow)
            }
        }
    }

    Postavy(vm, stav, pracuje)

    SectionCard(title = t("Postup")) {
        EditToggleRow(
            title = t("Nejdřív mi ukázat plán"),
            detail = t("Před kreslením uvidíš políčka a můžeš je přepsat."),
            checked = stav.ukazatPlan,
            onChange = { v -> SbMistniBeh.zmen { it.copy(ukazatPlan = v) } },
        )
    }

    Pokrocile(stav)
}

@Composable
private fun VolbaPisatele(vm: MainViewModel, nadpis: String, pracuje: Boolean) {
    val pise by SbMistniBeh.pise.collectAsStateWithLifecycle()
    val dostupnost by SbMistniBeh.dostupnost.collectAsStateWithLifecycle()
    SectionCard(title = nadpis) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PillRow(
                items = listOf(SbMistniPisatel.CLAUDE, SbMistniPisatel.MISTNI), selected = pise, label = { it.label },
                onSelect = { if (!pracuje) SbMistniBeh.zvolPisatele(it) },
            )
            Text(
                if (pise == SbMistniPisatel.CLAUDE) t("Scénář, plán políček a opravy napíše Claude přes internet. Čerpá limit tvého předplatného Claude. List vždy kreslí počítač.")
                else t("Scénář, plán políček a opravy napíše model na tvém počítači, bez internetu. List vždy kreslí počítač."),
                style = MaterialTheme.typography.labelMedium, color = TextLow,
            )
            dostupnost?.duvodPisatele(pise)?.let { duvod ->
                Text(duvod, style = MaterialTheme.typography.bodyMedium, color = Amber)
                if (pise == SbMistniPisatel.CLAUDE) OutlineButton(t("Přepnout na místní model"), Modifier.fillMaxWidth(), enabled = !pracuje, color = Cyan) { SbMistniBeh.zvolPisatele(SbMistniPisatel.MISTNI) }
                else {
                    OutlineButton(t("Stáhnout místní model"), Modifier.fillMaxWidth(), enabled = !pracuje, color = Cyan) { vm.otevriModely(DoplnekKaret.KARTA_PISATELE) }
                    if (dostupnost?.claude?.jde == true) OutlineButton(t("Přepnout na Clauda"), Modifier.fillMaxWidth(), enabled = !pracuje) { SbMistniBeh.zvolPisatele(SbMistniPisatel.CLAUDE) }
                }
            }
        }
    }
}

@Composable
private fun KdoNapsal(plan: SbMistniPlan?) {
    plan?.let { SbMistniPisatel.kdoNapsalPlan(it.napsal) }?.let {
        Text(it, style = MaterialTheme.typography.labelMedium, color = TextMid)
    }
}

@Composable
private fun Pokrocile(stav: SbMistniStav) {
    val souhrn = (if (stav.nahodnySeed) t("náhodný seed") else t("seed %d").format(stav.seed)) + " · " + t("LoRA %.2f").format(stav.sila)
    SkladaciSekce(title = t("Pokročilé"), souhrn = souhrn, klic = "sbmistne_pokrocile") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EditToggleRow(
                title = t("Náhodný seed"), detail = t("Každé kreslení dá jiný list."),
                checked = stav.nahodnySeed, onChange = { v -> SbMistniBeh.zmen { it.copy(nahodnySeed = v) } },
            )
            if (!stav.nahodnySeed) DarkTextField(
                value = stav.seed.toString(),
                onValueChange = { v -> SbMistniBeh.zmen { it.copy(seed = v.filter(Char::isDigit).take(15).toLongOrNull() ?: 0L) } },
                placeholder = t("Seed"), minHeight = 48.dp, singleLine = true,
            )
            SilaLory(stav.sila, t("Síla LoRA"), SbMistniStav.SILA_MIN..SbMistniStav.SILA_MAX) { v -> SbMistniBeh.zmen { it.copy(sila = v) } }
        }
    }
}

@Composable
private fun Dlazdice(vybrana: Boolean, povolena: Boolean, modifier: Modifier, onClick: () -> Unit, obsah: @Composable () -> Unit) {
    val tvar = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(tvar).background(if (vybrana) Surface2 else Surface1).border(if (vybrana) 2.dp else 1.dp, if (vybrana) Cyan else Outline1, tvar)
            .clickable(enabled = povolena, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { obsah() }
}

@Composable
private fun Mrizka(sloupcu: Int, radku: Int, modifier: Modifier, barva: Color) {
    Canvas(modifier) {
        val mezera = size.minDimension * 0.07f
        val bw = (size.width - mezera * (sloupcu - 1)) / sloupcu
        val bh = (size.height - mezera * (radku - 1)) / radku
        for (r in 0 until radku) for (s in 0 until sloupcu) drawRect(
            barva, Offset(s * (bw + mezera), r * (bh + mezera)), androidx.compose.ui.geometry.Size(bw, bh),
        )
    }
}

@Composable
private fun Postavy(vm: MainViewModel, stav: SbMistniStav, pracuje: Boolean) {

    var vybira by rememberSaveable { mutableStateOf("") }
    var zKnihovny by rememberSaveable { mutableStateOf("") }
    val vyber = rememberLauncherForActivityResult(VyberMedii()) { uri: Uri? ->
        if (uri != null && vybira.isNotEmpty()) SbMistniBeh.pridejFotku(vybira, uri)
    }
    SectionCard(title = t("Postavy"), stav = t("Nepovinné")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            stav.osoby.forEach { o ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Nahled(o.fotka, 56.dp)
                        Box(Modifier.weight(1f)) {
                            DarkTextField(
                                value = o.jmeno,
                                onValueChange = { v -> SbMistniBeh.zmen { s -> s.copy(osoby = s.osoby.map { if (it.id == o.id) it.copy(jmeno = v.take(40)) else it }) } },
                                placeholder = t("Jméno postavy"), minHeight = 48.dp, singleLine = true,
                            )
                        }
                        KrizekOdebrat(onClick = { SbMistniBeh.zmen { s -> s.copy(osoby = s.osoby.filter { it.id != o.id }) } }, popis = t("Odebrat postavu"))
                    }
                    if (o.fotka.isEmpty()) Text(t("Bez fotky: vzhled vymyslí appka podle příběhu."), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton(t("Knihovna postav"), Modifier.weight(1f), enabled = !pracuje) { zKnihovny = o.id }
                        OutlineButton(t("Z telefonu"), Modifier.weight(1f), enabled = !pracuje) {
                            vybira = o.id
                            vyber.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    }
                    if (o.fotka.isNotEmpty()) TextButton(onClick = { SbMistniBeh.zmen { s -> s.copy(osoby = s.osoby.map { if (it.id == o.id) it.copy(fotka = "") else it }) } }) {
                        Text(t("Odebrat fotku"), color = TextMid)
                    }
                }
            }
            val plno = stav.osoby.size >= SbMistniStav.MAX_OSOB
            OutlineButton(t("Přidat postavu"), Modifier.fillMaxWidth(), enabled = !plno && !pracuje) {
                SbMistniBeh.zmen { it.copy(osoby = it.osoby + SbMistniStav.Osoba(UUID.randomUUID().toString())) }
            }
            if (plno) Text(t("Nejvýš %d postavy s vlastní fotkou.").format(SbMistniStav.MAX_OSOB), style = MaterialTheme.typography.labelMedium, color = TextLow)
            else if (stav.osoby.isEmpty()) Text(t("Bez postav tady: jména i vzhled vezme appka z příběhu."), style = MaterialTheme.typography.labelMedium, color = TextLow)
        }
    }
    if (zKnihovny.isNotEmpty()) KnihovnaPostavDialog(vm, onZavrit = { zKnihovny = "" }, vyber = { p ->
        val id = zKnihovny
        zKnihovny = ""
        SbMistniBeh.zmen { s -> s.copy(osoby = s.osoby.map { if (it.id == id) it.copy(jmeno = p.jmeno.take(40)) else it }) }
        val fotka = (p.cela() ?: p.hlavniTvar)?.let { vm.souborPostavy(p.id, it.soubor) }
        if (fotka != null && fotka.isFile) SbMistniBeh.pridejFotku(id, Uri.fromFile(fotka))
        else SbMistniBeh.oznam(t("Postava v knihovně nemá fotku — jméno jsem doplnila, vzhled vymyslí appka."))
    })
}

@Composable
private fun bitmapa(cesta: String, nejdelsi: Int): Bitmap? {
    val b by produceState<Bitmap?>(null, cesta, nejdelsi) {
        value = if (cesta.isEmpty()) null else withContext(Dispatchers.IO) { nacti(File(cesta), nejdelsi) }
    }
    return b
}

private fun nacti(soubor: File, nejdelsi: Int): Bitmap? = runCatching {
    if (!soubor.isFile) return null
    val meze = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(soubor.path, meze)
    var vzorek = 1
    while (maxOf(meze.outWidth, meze.outHeight) / (vzorek * 2) >= nejdelsi) vzorek *= 2
    BitmapFactory.decodeFile(soubor.path, BitmapFactory.Options().apply { inSampleSize = vzorek })
}.getOrNull()

@Composable
private fun Nahled(cesta: String, velikost: Dp) {
    val b = bitmapa(cesta, 256)
    val tvar = RoundedCornerShape(12.dp)
    Box(Modifier.size(velikost).clip(tvar).background(Surface1).border(1.dp, Outline1, tvar), contentAlignment = Alignment.Center) {
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Default.Person, null, tint = TextLow, modifier = Modifier.size(velikost / 2))
    }
}

@Composable
private fun NahledPlanu(vm: MainViewModel, stav: SbMistniStav, pracuje: Boolean) {
    val plan = stav.plan ?: return
    var upravuje by rememberSaveable { mutableStateOf(-1) }
    var text by rememberSaveable { mutableStateOf("") }
    var zpet by remember { mutableStateOf(false) }

    PrirazeniFotek(stav, pracuje)

    SectionCard(title = t("Plán storyboardu"), stav = (if (plan.panels.size in 2..4) t("%d políčka · %s") else t("%d políček · %s")).format(plan.panels.size, plan.people.joinToString(", ") { it.name })) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            KdoNapsal(plan)
            Text(t("Klepnutím na políčko jeho řádek přepíšeš."), style = MaterialTheme.typography.labelMedium, color = TextLow)
            plan.panels.forEachIndexed { i, p ->
                val prepsano = stav.prepsane.containsKey(i)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2)
                        .clickable(enabled = !pracuje, role = androidx.compose.ui.semantics.Role.Button) { text = stav.radek(i); upravuje = i }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(Surface1), contentAlignment = Alignment.Center) {
                        Text((i + 1).toString(), style = MaterialTheme.typography.titleSmall, color = TextHi)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stav.radek(i), style = MaterialTheme.typography.bodyMedium, color = TextHi)
                        if (prepsano) Text(t("Přepsáno — plán políčka se napíše znovu při kreslení."), style = MaterialTheme.typography.labelMedium, color = Amber)
                        else Text(SbMistniPlan.velikostCesky(p.shot), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    }
                }
            }
            OutlineButton(t("Upravit zadání"), Modifier.fillMaxWidth(), enabled = !pracuje) { zpet = true }
        }
    }

    if (stav.prepsane.isNotEmpty()) VolbaPisatele(vm, t("Kdo napíše přepsaná políčka?"), pracuje)

    if (upravuje >= 0) AlertDialog(
        onDismissRequest = { upravuje = -1 },
        title = { Text(t("Políčko %d").format(upravuje + 1)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DarkTextField(
                    value = text, onValueChange = { text = it.take(600) }, placeholder = t("Co je v políčku vidět"),
                    minHeight = 110.dp, rostouci = true, maxHeight = 240.dp, oblibena = false,
                )

                Text(
                    t("Plán počítá jen s postavami: %s. Novou postavu takhle nepřidáš — doplň ji v zadání a nech storyboard navrhnout znovu.")
                        .format(plan.people.joinToString(", ") { it.name }),
                    style = MaterialTheme.typography.labelMedium, color = TextLow,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                val i = upravuje
                val novy = text.trim()

                SbMistniBeh.zmen { s -> s.copy(prepsane = if (novy == s.plan?.scenar?.getOrNull(i)?.trim()) s.prepsane - i else s.prepsane + (i to novy)) }
                upravuje = -1
            }) { Text(if (text.isBlank()) t("Napiš text políčka") else t("Uložit")) }
        },
        dismissButton = { TextButton(onClick = { upravuje = -1 }) { Text(t("Zrušit")) } },
    )
    if (zpet) Potvrzeni(
        t("Zpět k zadání?"), t("Plán i přepsané řádky se zahodí. Zadání, postavy a volby zůstanou."), t("Zpět k zadání"),
        { zpet = false },
    ) { SbMistniBeh.zmen { it.bezPlanu() } }
}

@Composable
private fun PrirazeniFotek(stav: SbMistniStav, pracuje: Boolean) {
    val ceka = stav.bezProtejsku()
    val rozhodnuto = stav.osoby.filter { it.fotka.isNotEmpty() && stav.prirazeni.containsKey(it.id) && it !in ceka }
    if (ceka.isEmpty() && rozhodnuto.isEmpty()) return
    SectionCard(title = t("Komu patří fotka?")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ceka.forEach { o ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Nahled(o.fotka, 56.dp)
                        Text(
                            t("Postavu „%s“ scénář pojmenoval jinak. Vyber, komu v plánu tahle fotka patří.").format(o.jmeno.trim()),
                            style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f),
                        )
                    }
                    stav.volnaJmena(o).forEach { jmeno ->
                        OutlineButton(jmeno, Modifier.fillMaxWidth(), enabled = !pracuje) {
                            SbMistniBeh.zmen { it.copy(prirazeni = it.prirazeni + (o.id to jmeno)) }
                        }
                    }
                    TextButton(enabled = !pracuje, onClick = { SbMistniBeh.zmen { it.copy(prirazeni = it.prirazeni + (o.id to "")) } }) {
                        Text(t("Fotku nepoužít"), color = TextMid)
                    }
                }
            }
            rozhodnuto.forEach { o ->
                val komu = stav.prirazeni[o.id].orEmpty()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Nahled(o.fotka, 40.dp)
                    Text(
                        if (komu.isEmpty()) t("Fotka postavy „%s“ se nepoužije.").format(o.jmeno.trim())
                        else t("Fotka postavy „%s“ patří postavě %s.").format(o.jmeno.trim(), komu),
                        style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = !pracuje, onClick = { SbMistniBeh.zmen { it.copy(prirazeni = it.prirazeni - o.id) } }) { Text(t("Změnit")) }
                }
            }
        }
    }
}

@Composable
private fun Potvrzeni(nadpis: String, text: String, ano: String, onZavrit: () -> Unit, onAno: () -> Unit) {
    AlertDialog(
        onDismissRequest = onZavrit, title = { Text(nadpis) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = { onZavrit(); onAno() }) { Text(ano) } },
        dismissButton = { TextButton(onClick = onZavrit) { Text(t("Zrušit")) } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HotovyList(vm: MainViewModel, stav: SbMistniStav, pracuje: Boolean) {
    val dostupnost by SbMistniBeh.dostupnost.collectAsStateWithLifecycle()
    val bmp = bitmapa(stav.list, 2400)
    var vybrane by rememberSaveable(stav.list) { mutableStateOf(0) }
    var veta by rememberSaveable(stav.list) { mutableStateOf("") }
    var zvetsit by remember { mutableStateOf(false) }
    var novy by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf(false) }
    var znovu by remember { mutableStateOf(false) }
    val smiOpravit = dostupnost?.oprava != false
    val oprava = stav.oprava

    SectionCard(title = t("Storyboard")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (bmp == null) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { Text(t("Načítám list…"), color = TextLow) }
            } else {
                Image(
                    bmp.asImageBitmap(), t("Hotový storyboard"), contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().aspectRatio(bmp.width.toFloat() / bmp.height).clip(RoundedCornerShape(10.dp))
                        .pointerInput(stav.list, pracuje, oprava == null) {
                            detectTapGestures { kde ->
                                if (pracuje || oprava != null) return@detectTapGestures

                                SbMistniObraz.polickoNa(kde.x.toInt(), kde.y.toInt(), size.width, size.height, stav.mrizka.sloupcu, stav.mrizka.radku)
                                    ?.let { if (it != vybrane) veta = ""; vybrane = it }
                            }
                        },
                )
                KdoNapsal(stav.plan)
                Text(
                    if (smiOpravit) t("Klepnutím na políčko ho opravíš.") else dostupnost?.duvodOpravy.orEmpty(),
                    style = MaterialTheme.typography.labelMedium, color = if (smiOpravit) TextLow else Amber,
                )
                OutlineButton(t("Přiblížit"), Modifier.fillMaxWidth()) { zvetsit = true }
            }
        }
    }

    val naKartu = remember { BringIntoViewRequester() }
    LaunchedEffect(vybrane, oprava?.policko) {
        if (oprava != null || vybrane > 0) {
            delay(250)
            runCatching { naKartu.bringIntoView() }
        }
    }

    if (oprava != null) Box(Modifier.bringIntoViewRequester(naKartu)) {
        SectionCard(title = t("Oprava políčka %d").format(oprava.policko)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Porovnani(t("Původní"), oprava.pred, Modifier.weight(1f))
                    Porovnani(t("Nové"), oprava.po, Modifier.weight(1f))
                }
                SbMistniPisatel.kdoPrelozil(oprava.prelozil)?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = TextMid) }
                Text(t("Dole vyber Použít, nebo Vrátit."), style = MaterialTheme.typography.labelMedium, color = TextLow)
            }
        }
    } else if (bmp != null && vybrane in 1..stav.mrizka.policek) Box(Modifier.bringIntoViewRequester(naKartu)) {
        SectionCard(title = t("Políčko %d").format(vybrane), trailing = { KrizekOdebrat(onClick = { vybrane = 0 }, popis = t("Zavřít políčko")) }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val vyrez = remember(bmp, vybrane) {
                    val r = SbMistniObraz.rezy(bmp.width, bmp.height, stav.mrizka.sloupcu, stav.mrizka.radku)[vybrane - 1]
                    runCatching { Bitmap.createBitmap(bmp, r.x0, r.y0, r.w, r.h) }.getOrNull()
                }
                if (vyrez != null) Image(
                    vyrez.asImageBitmap(), t("Políčko %d").format(vybrane), contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().aspectRatio(vyrez.width.toFloat() / vyrez.height).clip(RoundedCornerShape(10.dp)),
                )
                if (smiOpravit) {
                    DarkTextField(
                        value = veta, onValueChange = { veta = it.take(500) },
                        placeholder = t("Co chceš v políčku %d změnit?").format(vybrane),
                        minHeight = 90.dp, rostouci = true, maxHeight = 200.dp, onClear = { veta = "" }, oblibena = false,
                    )
                    if (veta.isBlank()) Text(t("Napiš, co se má v políčku změnit."), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    GradientButton(t("Opravit políčko %d").format(vybrane), enabled = veta.isNotBlank() && !pracuje) { SbMistniBeh.oprav(vybrane, veta) }
                } else {
                    Text(dostupnost?.duvodOpravy.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Amber)
                }
            }
        }
    }

    if (oprava == null && smiOpravit && vybrane in 1..stav.mrizka.policek) VolbaPisatele(vm, t("Kdo přeloží větu opravy?"), pracuje)

    if (oprava == null) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {

            OutlineButton(t("Nakreslit znovu"), Modifier.weight(1f), enabled = !pracuje) {
                if (stav.opraveno) znovu = true else SbMistniBeh.nakresli(novySeed = true)
            }
            OutlineButton(t("Uložit"), Modifier.weight(1f), enabled = !pracuje) { SbMistniBeh.ulozDoGalerie() }
        }
        Text(t("Nakreslit znovu: stejný plán, nový seed. Seed tohoto listu: %d").format(stav.listSeed), style = MaterialTheme.typography.labelMedium, color = TextLow)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(t("Zpět k plánu"), Modifier.weight(1f), enabled = !pracuje) { plan = true }
            OutlineButton(t("Nový storyboard"), Modifier.weight(1f), enabled = !pracuje) { novy = true }
        }

        if (!pracuje) Pokrocile(stav)
    }

    if (zvetsit && bmp != null) ZoomovaciObrazek(bmp) { zvetsit = false }
    if (znovu) Potvrzeni(
        t("Nakreslit celý list znovu?"),
        t("Tenhle list má opravená políčka. Nové kreslení udělá celý list znovu a opravy zmizí. Chceš-li list mít, nejdřív ho ulož."),
        t("Nakreslit znovu"), { znovu = false },
    ) { SbMistniBeh.nakresli(novySeed = true) }
    if (plan) Potvrzeni(t("Zpět k plánu?"), t("Tenhle list zmizí; plán zůstane a můžeš ho přepsat a nakreslit znovu. Chceš-li list mít, nejdřív ho ulož."), t("Zpět k plánu"), { plan = false }) {
        SbMistniBeh.zmen { it.copy(list = "", listSeed = 0L, oprava = null, opraveno = false) }
    }

    if (novy) Potvrzeni(
        t("Začít nový storyboard?"),
        t("Tenhle list i plán zmizí; zadání, postavy a volby zůstanou a můžeš je upravit. Chceš-li list mít, nejdřív ho ulož."),
        t("Začít nový"), { novy = false },
    ) { SbMistniBeh.zmen { it.bezPlanu() } }
}

@Composable
private fun Porovnani(popisek: String, cesta: String, modifier: Modifier) {
    val b = bitmapa(cesta, 1200)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (b != null) Image(
            b.asImageBitmap(), popisek, contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().aspectRatio(b.width.toFloat() / b.height).clip(RoundedCornerShape(10.dp)),
        ) else Box(Modifier.fillMaxWidth().height(120.dp))
        Text(popisek, style = MaterialTheme.typography.labelMedium, color = TextMid)
    }
}

@Composable
internal fun SbMistniAkce(vm: MainViewModel) {
    val stav by SbMistniBeh.stav.collectAsStateWithLifecycle()
    val prubeh by SbMistniBeh.prubeh.collectAsStateWithLifecycle()
    val nacteno by SbMistniBeh.nacteno.collectAsStateWithLifecycle()
    var prepsatFilm by remember { mutableStateOf(false) }
    if (!nacteno) return
    val p = prubeh
    if (p != null) {
        Prubeh(p)
        return
    }

    when (stav.krok) {
        SbMistniStav.Krok.ZADANI -> {
            val chybi = stav.coChybi()
            if (chybi != null) Text(chybi, style = MaterialTheme.typography.labelMedium, color = Amber, modifier = Modifier.padding(bottom = 6.dp))
            GradientButton(if (stav.ukazatPlan) t("Navrhnout storyboard") else t("Nakreslit storyboard"), enabled = chybi == null) { SbMistniBeh.navrhni() }
        }
        SbMistniStav.Krok.PLAN -> {
            val chybi = stav.coChybiPredKreslenim()
            if (chybi != null) Text(chybi, style = MaterialTheme.typography.labelMedium, color = Amber, modifier = Modifier.padding(bottom = 6.dp))
            GradientButton(t("Nakreslit storyboard"), enabled = chybi == null) { SbMistniBeh.nakresli(novySeed = false) }
        }
        SbMistniStav.Krok.LIST ->
            if (stav.oprava != null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlineButton(t("Vrátit"), Modifier.weight(1f)) { SbMistniBeh.vratOpravu() }
                GradientButton(t("Použít"), modifier = Modifier.weight(1f)) { SbMistniBeh.pouzijOpravu() }
            } else GradientButton(t("Použít ve filmu")) {

                if (SbMistniBeh.filmMaRozdelane(vm)) prepsatFilm = true else SbMistniBeh.pouzijVeFilmu(vm)
            }
    }
    if (prepsatFilm) Potvrzeni(
        t("Nahradit rozdělaný film?"),
        t("Ve Filmu ze storyboardu už máš rozdělaný storyboard nebo scénář. Vložením tohoto listu se nahradí."),
        t("Vložit do filmu"), { prepsatFilm = false },
    ) { SbMistniBeh.pouzijVeFilmu(vm) }
}

@Composable
private fun Prubeh(p: SbMistniBeh.Prubeh) {
    var ted by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(p.od) {
        while (true) { ted = System.currentTimeMillis(); delay(1000) }
    }
    val s = ((ted - p.od) / 1000).coerceAtLeast(0)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.text + "…", style = MaterialTheme.typography.titleSmall, color = TextHi, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("%d:%02d".format(s / 60, s % 60), style = MaterialTheme.typography.labelMedium, color = TextMid)
        }
        LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = Cyan, trackColor = Surface2)

        Text(
            p.poznamka ?: SbMistniBeh.odhad(p.text).orEmpty(), style = MaterialTheme.typography.labelMedium, color = TextLow,
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        OutlineButton(t("Zrušit"), Modifier.fillMaxWidth(), color = Danger) { SbMistniBeh.zrus() }
    }
    Spacer(Modifier.height(2.dp))
}
