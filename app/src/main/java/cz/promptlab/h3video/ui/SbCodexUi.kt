package cz.promptlab.h3video.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.SbCodex
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlinx.coroutines.delay

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun SbCodexSekce(
    vm: MainViewModel, zamceno: Boolean,

    zDeje: Boolean = false,
    dej: String = "",
) {
    val vsechny by vm.sbCodex.collectAsStateWithLifecycle()
    val seznam = vsechny?.filter { it.bezObrazku == zDeje }
    val nahledy by vm.sbCodexNahledy.collectAsStateWithLifecycle()
    val pracuje by vm.sbCodexPracuje.collectAsStateWithLifecycle()
    val zprava by vm.sbCodexZprava.collectAsStateWithLifecycle()
    val knihovna by vm.knihovna.collectAsStateWithLifecycle()
    var novy by rememberSaveable { mutableStateOf(false) }
    var napad by rememberSaveable { mutableStateOf("") }
    var vybrane by rememberSaveable { mutableStateOf(listOf<String>()) }
    val profily by vm.sbCodexProfily.collectAsStateWithLifecycle()
    var profil by rememberSaveable { mutableStateOf("") }
    var smazat by remember { mutableStateOf<SbCodex.Polozka?>(null) }

    var opravit by remember { mutableStateOf<SbCodex.Polozka?>(null) }
    var prohlizet by remember { mutableStateOf<SbCodex.Polozka?>(null) }
    var celyList by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(prohlizet) {
        val p = prohlizet ?: return@LaunchedEffect
        celyList = vm.sbCodexListObrazek(p)
        if (celyList == null) { prohlizet = null; vm.oznamSbCodex(t("Storyboard se nepodařilo stáhnout z počítače.")) }
    }
    var starsiOtevrene by rememberSaveable { mutableStateOf(false) }

    val refPostavy by vm.refModPostavy.collectAsStateWithLifecycle()

    var novaPostava by rememberSaveable { mutableStateOf(false) }
    var noveId by rememberSaveable { mutableStateOf("") }
    var cekamNa by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(novy) { if (novy) vm.nactiRefModPostavy() }
    LaunchedEffect(knihovna, cekamNa) {
        val id = cekamNa ?: return@LaunchedEffect
        if (knihovna.any { it.id == id }) {
            cekamNa = null
            if (id !in vybrane && vybrane.size < SbCodex.MAX_POSTAV) vybrane = vybrane + id
        }
    }
    val bezi = seznam.orEmpty().any { it.stav.bezi }
    LaunchedEffect(bezi) {
        while (true) {
            vm.obnovSbCodex()
            delay(if (bezi) 15_000L else 60_000L)
        }
    }
    LaunchedEffect(zprava) {
        if (zprava != null) { delay(8_000L); vm.zavriSbCodexZpravu() }
    }

    if (seznam == null) return

    val obsah: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (zDeje) {

                OutlineButton(
                    if (pracuje) t("Odesílám…") else t("Napsat scénář Codexem"), color = Amber,
                    enabled = !zamceno && !pracuje && dej.trim().length >= SbCodex.MIN_NAPADU, modifier = Modifier.fillMaxWidth(),
                ) { vm.objednejSbCodexZDeje() }
            } else if (!novy) {
                OutlineButton(t("Nový storyboard"), color = Amber, modifier = Modifier.fillMaxWidth()) { novy = true }
            } else {
                DarkTextField(
                    value = napad, onValueChange = { napad = it.take(SbCodex.MAX_NAPADU) },
                    placeholder = t("Nápad: kdo, kde, co se stane a jak to má vyznít"),
                    minHeight = 110.dp, rostouci = true, maxHeight = 260.dp, onClear = { napad = "" },
                )

                if (profily.isNotEmpty()) {
                    Text(t("Kanál"), style = MaterialTheme.typography.labelLarge, color = TextMid)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = profil.isEmpty(), onClick = { profil = "" }, label = { Text(t("Bez kanálu")) })
                        profily.forEach { pr ->
                            FilterChip(selected = profil == pr.kod, onClick = { profil = pr.kod }, label = { Text(pr.nazev) })
                        }
                    }
                }
                Text(t("Postavy"), style = MaterialTheme.typography.labelLarge, color = TextMid)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    knihovna.forEach { p ->
                        val je = p.id in vybrane
                        FilterChip(
                            selected = je,
                            enabled = je || vybrane.size < SbCodex.MAX_POSTAV,
                            onClick = { vybrane = if (je) vybrane - p.id else vybrane + p.id },
                            label = { Text(if (p.stitek.isBlank()) p.jmeno else "${p.jmeno} · ${p.stitek}") },
                        )
                    }

                    refPostavy.orEmpty().forEach { r ->
                        val id = SbCodex.REFMOD_PREFIX + r.nazev
                        val je = id in vybrane
                        FilterChip(
                            selected = je,
                            enabled = je || vybrane.size < SbCodex.MAX_POSTAV,
                            onClick = { vybrane = if (je) vybrane - id else vybrane + id },
                            label = { Text(t("%s · z počítače").format(r.stitek)) },
                        )
                    }
                    FilterChip(
                        selected = false,
                        enabled = vybrane.size < SbCodex.MAX_POSTAV,
                        onClick = { noveId = vm.novaPostavaId(); novaPostava = true },
                        label = { Text(t("Přidat postavu")) },
                        leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) },
                    )
                }
                val zadani = napad
                GradientButton(
                    if (pracuje) t("Odesílám…") else t("Objednat u Codexu"),
                    enabled = !pracuje && zadani.trim().length >= SbCodex.MIN_NAPADU,
                ) {
                    vm.objednejSbCodex(zadani, vybrane, profil.takeIf { k -> profily.any { it.kod == k } }.orEmpty())
                    napad = ""
                    vybrane = emptyList()
                    novy = false
                }

                OutlineButton(t("Zrušit"), color = TextMid, modifier = Modifier.fillMaxWidth(), enabled = !pracuje) {
                    napad = ""
                    vybrane = emptyList()
                    novy = false
                }
            }
            zprava?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Amber) }

            val (nahore, starsi) = SbCodex.rozdelPolicku(seznam.orEmpty())
            nahore.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(color = Outline1)
                PolozkaPolicky(
                    p, nahledy[p.id], zamceno = zamceno || pracuje,
                    onPouzit = { if (zDeje) vm.pouzijSbCodexDej(p) else vm.pouzijSbCodex(p) }, onKopirovat = { vm.kopirujSbCodex(p) }, onSmazat = { smazat = p },
                        onOpravit = { opravit = p }, onProhlizet = { celyList = null; prohlizet = p },
                        nacita = prohlizet?.id == p.id && celyList == null,
                )
            }
            if (starsi.isNotEmpty()) {
                HorizontalDivider(color = Outline1)
                Row(
                    Modifier.fillMaxWidth().clickable { starsiOtevrene = !starsiOtevrene }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (if (zDeje) t("Starší scénáře (%d)") else t("Starší storyboardy (%d)")).format(starsi.size),
                        style = MaterialTheme.typography.labelLarge, color = TextMid, modifier = Modifier.weight(1f),
                    )
                    Icon(
                        if (starsiOtevrene) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        if (starsiOtevrene) t("Sbalit") else t("Rozbalit"), tint = TextMid,
                    )
                }
                if (starsiOtevrene) starsi.forEach { p ->
                    HorizontalDivider(color = Outline1)
                    PolozkaPolicky(
                        p, nahledy[p.id], zamceno = zamceno || pracuje,
                        onPouzit = { if (zDeje) vm.pouzijSbCodexDej(p) else vm.pouzijSbCodex(p) }, onKopirovat = { vm.kopirujSbCodex(p) }, onSmazat = { smazat = p },
                        onOpravit = { opravit = p }, onProhlizet = { celyList = null; prohlizet = p },
                        nacita = prohlizet?.id == p.id && celyList == null,
                    )
                }
            }
        }
    }

    obsah()
    if (novaPostava) KartaPostavyDialog(vm, cz.promptlab.h3video.data.PostavaKnihovny(id = noveId, jmeno = ""), ulozena = false) {
        novaPostava = false
        cekamNa = noveId
    }
    if (prohlizet != null) {
        val bmp = celyList
        if (bmp != null) ZoomovaciObrazek(bmp) { prohlizet = null; celyList = null }
    }
    opravit?.let { p ->
        var poznamka by rememberSaveable(p.id) { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { opravit = null },
            title = { Text(t("Opravit")) },
            text = {
                DarkTextField(
                    value = poznamka, onValueChange = { poznamka = it.take(SbCodex.MAX_POZNAMKY) },
                    placeholder = if (p.bezObrazku) t("Např.: Prostředí: stůl má stát u okna, rekvizita 1 je modrý hrnek.")
                    else t("Např.: Panel 3: na lavičce chybí postava z panelu 2, dej ji tam v jiné poloze."),
                    minHeight = 110.dp, rostouci = true, maxHeight = 260.dp, onClear = { poznamka = "" },
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { vm.opravSbCodex(p, poznamka); opravit = null },
                    enabled = poznamka.trim().length >= SbCodex.MIN_POZNAMKY,
                ) { Text(t("Odeslat")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { opravit = null }) { Text(t("Zrušit")) } },
        )
    }
    smazat?.let { p ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { smazat = null },
            title = { Text(if (zDeje) t("Smazat scénář?") else t("Smazat storyboard?")) },
            text = { Text(p.titulek) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.smazSbCodex(p.id); smazat = null }) { Text(t("Smazat")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { smazat = null }) { Text(t("Zrušit")) } },
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun PolozkaPolicky(
    p: SbCodex.Polozka,
    nahled: java.io.File?,
    zamceno: Boolean,
    onPouzit: () -> Unit,
    onKopirovat: () -> Unit,
    onSmazat: () -> Unit,
    onOpravit: () -> Unit,
    onProhlizet: () -> Unit,

    nacita: Boolean = false,
) {
    val obr = remember(nahled) {
        nahled?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.path)?.asImageBitmap() }.getOrNull() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (obr != null) Box(contentAlignment = Alignment.Center) {
                Image(
                    obr, null, contentScale = ContentScale.Crop,
                    modifier = Modifier.width(72.dp).heightIn(max = 96.dp).clip(RoundedCornerShape(8.dp))

                        .then(if (p.stav == SbCodex.Stav.HOTOVO && !p.bezObrazku && !nacita)
                            Modifier.clickable(onClickLabel = t("Prohlédnout storyboard")) { onProhlizet() } else Modifier),
                )
                if (nacita) CircularProgressIndicator(Modifier.size(28.dp), color = Amber, strokeWidth = 3.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(p.titulek, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                Text(
                    SbCodex.stavText(p, System.currentTimeMillis()),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (p.stav == SbCodex.Stav.CHYBA) MaterialTheme.colorScheme.error else TextLow,
                )
            }
            IconButton(onClick = onSmazat) { Icon(Icons.Filled.Delete, t("Smazat"), tint = TextMid) }
        }
        if (p.stav == SbCodex.Stav.HOTOVO) FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlineButton(t("Použít"), color = Amber, enabled = !zamceno, onClick = onPouzit)

            if (!p.bezObrazku) OutlineButton(
                if (nacita) t("Načítám…") else t("Prohlédnout"), color = TextMid, enabled = !nacita, onClick = onProhlizet,
            )
            OutlineButton(t("Kopírovat text"), color = TextMid, onClick = onKopirovat)
            OutlineButton(t("Opravit"), color = TextMid, enabled = !zamceno, onClick = onOpravit)
        }
    }
}
