package cz.promptlab.h3video.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.FotkaPostavy
import cz.promptlab.h3video.data.HlasPostavy
import cz.promptlab.h3video.data.KnihovnaPostav
import cz.promptlab.h3video.data.PostavaKnihovny
import cz.promptlab.h3video.data.RoleFotky
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbKnihovnaFilm
import cz.promptlab.h3video.data.VariantaObleceni
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun nahled(soubor: File?): android.graphics.Bitmap? {
    val n by produceState<android.graphics.Bitmap?>(null, soubor?.absolutePath) {
        value = soubor?.takeIf { it.isFile }?.let { f -> withContext(Dispatchers.IO) { cz.promptlab.h3video.util.ImageUtils.loadFileThumb(f) } }
    }
    return n
}

@Composable
private fun NahledTvare(soubor: File?, velikost: Dp, tvar: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp)) {
    val b = nahled(soubor)
    Box(Modifier.size(velikost).clip(tvar).background(Surface2).border(1.dp, Outline1, tvar), contentAlignment = Alignment.Center) {
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(Icons.Default.Person, null, tint = TextLow, modifier = Modifier.size(velikost / 2))
    }
}

@Composable
private fun Hlavicka(nazev: String, onZavrit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(nazev, style = MaterialTheme.typography.titleMedium, color = TextHi, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = onZavrit) { Icon(Icons.Default.Close, t("Zavřít"), tint = TextMid) }
    }
}

@Composable
private fun Popisek(text: String) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = TextLow, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnihovnaPostavDialog(
    vm: MainViewModel,
    onZavrit: () -> Unit,
    vyber: ((PostavaKnihovny) -> Unit)? = null,
    kandidati: List<String> = emptyList(),
) {
    val postavy by vm.knihovna.collectAsStateWithLifecycle()
    val zprava by vm.knihovnaZprava.collectAsStateWithLifecycle()
    val pracuje by vm.knihovnaPracuje.collectAsStateWithLifecycle()
    val naServeru by vm.serverovePostavy.collectAsStateWithLifecycle()
    var hledat by rememberSaveable { mutableStateOf("") }

    var otevrenaId by rememberSaveable { mutableStateOf<String?>(null) }
    var nova by rememberSaveable { mutableStateOf(false) }
    var noveId by rememberSaveable { mutableStateOf(vm.novaPostavaId()) }
    LaunchedEffect(Unit) { if (vyber == null) vm.zjistiServerovePostavy() }
    LaunchedEffect(zprava) { if (zprava != null) { kotlinx.coroutines.delay(4000); vm.zavriKnihovnaZpravu() } }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { vm.exportujKnihovnu(it) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.importujKnihovnu(it) }
    val n = KnihovnaPostav.norm(hledat)
    val zobrazene = postavy
        .filter { p -> n.isBlank() || (listOf(p.jmeno, p.stitek) + p.prezdivky).any { KnihovnaPostav.norm(it).contains(n) } }
        .sortedWith(compareBy({ it.id !in kandidati }, { KnihovnaPostav.norm(it.jmeno) }))

    Dialog(onDismissRequest = onZavrit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Ink).systemBarsPadding().imePadding().padding(horizontal = 16.dp)) {
            Hlavicka(t("Postavy"), onZavrit)
            if (postavy.size >= 9) DarkTextField(
                value = hledat, onValueChange = { hledat = it }, placeholder = t("Hledat"),
                minHeight = 52.dp, singleLine = true, onClear = { hledat = "" },
            )
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(96.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {

                item(key = "nova") {

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { noveId = vm.novaPostavaId(); nova = true }) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(Surface2)
                                .border(1.dp, Outline1, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.PersonAdd, null, tint = TextMid, modifier = Modifier.size(32.dp)) }
                        Text(t("Nová postava"), style = MaterialTheme.typography.labelMedium, color = TextMid, maxLines = 2,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                items(zobrazene, key = { it.id }) { p ->
                    DlazdicePostavy(vm, p, zvyraznena = p.id in kandidati, onUpravit = if (vyber != null) ({ otevrenaId = p.id }) else null) {
                        if (vyber != null) { vyber(p); onZavrit() } else otevrenaId = p.id
                    }
                }
            }
            if (vyber == null) {
                val serverove = naServeru.orEmpty().filter { soubor ->
                    postavy.none { KnihovnaPostav.norm(it.jmeno) == KnihovnaPostav.norm(soubor.removeSuffix(".char").substringAfterLast('/')) }
                }
                if (serverove.isNotEmpty()) {
                    Popisek(t("Na serveru"))

                    FlowRow(
                        Modifier.fillMaxWidth()
                            .heightIn(max = 120.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        serverove.forEach { s ->
                            Pill(s.removeSuffix(".char").substringAfterLast('/'), false) { if (!pracuje) vm.prevezmiZeServeru(s) }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (postavy.isNotEmpty()) OutlineButton(t("Export"), color = TextHi, enabled = !pracuje) { export.launch("postavy.h3postavy") }
                    OutlineButton(t("Import"), color = TextHi, enabled = !pracuje) { import.launch(arrayOf("*/*")) }
                    if (pracuje) androidx.compose.material3.CircularProgressIndicator(Modifier.size(24.dp).align(Alignment.CenterVertically), color = Violet, strokeWidth = 2.dp)
                }
            }
            zprava?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = TextMid, modifier = Modifier.padding(bottom = 12.dp)) }
        }
    }
    var cekamNa by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(postavy, cekamNa) {
        val id = cekamNa ?: return@LaunchedEffect
        postavy.firstOrNull { it.id == id }?.let { p -> cekamNa = null; vyber?.invoke(p); onZavrit() }
    }
    if (nova) KartaPostavyDialog(vm, PostavaKnihovny(id = noveId, jmeno = ""), ulozena = false) {
        nova = false
        if (vyber != null) cekamNa = noveId
    }
    postavy.firstOrNull { it.id == otevrenaId }?.let { p -> KartaPostavyDialog(vm, p, ulozena = true) { otevrenaId = null } }
}

@Composable
private fun DlazdicePostavy(vm: MainViewModel, p: PostavaKnihovny, zvyraznena: Boolean, onUpravit: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val tvar = RoundedCornerShape(14.dp)
            val b = nahled(p.hlavniTvar?.let { vm.souborPostavy(p.id, it.soubor) })
            Box(
                Modifier.fillMaxSize().clip(tvar).background(Surface2).border(if (zvyraznena) 2.dp else 1.dp, if (zvyraznena) Cyan else Outline1, tvar),
                contentAlignment = Alignment.Center,
            ) {
                if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Default.Person, null, tint = TextLow, modifier = Modifier.size(36.dp))
            }
            if (p.hlas != null) Icon(
                Icons.Default.GraphicEq, null, tint = Cyan,
                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)).padding(2.dp),
            )

            if (onUpravit != null) Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(44.dp).clickable(onClick = onUpravit),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Edit, t("Upravit postavu"), tint = TextHi,
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = .6f)).padding(6.dp),
                )
            }
        }
        Text(p.jmeno, style = MaterialTheme.typography.bodyMedium, color = TextHi, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        if (p.stitek.isNotBlank()) Text(p.stitek, style = MaterialTheme.typography.labelSmall, color = TextLow, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FotkaDlazdice(soubor: File, onRemove: () -> Unit) {
    val b = nahled(soubor)
    Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Surface2).border(1.dp, Outline1, RoundedCornerShape(12.dp))) {
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        KrizekOdebrat(onClick = onRemove, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(3.dp), velikost = 20.dp, ikona = 12.dp,
            tvar = RoundedCornerShape(6.dp), pozadi = Color.Black.copy(alpha = .55f), barva = TextMid, roh = Alignment.TopEnd)
    }
}

private val PostavaSaver = androidx.compose.runtime.saveable.Saver<PostavaKnihovny, String>(
    save = { KnihovnaPostav.doJson(it).toString() },
    restore = { KnihovnaPostav.zJson(org.json.JSONObject(it)) },
)

private val PostavaNullSaver = androidx.compose.runtime.saveable.Saver<PostavaKnihovny?, String>(
    save = { p -> p?.let { KnihovnaPostav.doJson(it).toString() } ?: "" },
    restore = { s -> if (s.isEmpty()) null else KnihovnaPostav.zJson(org.json.JSONObject(s)) },
)

internal object KartaPostavyChybi {
    fun text(jmeno: String, maTvar: Boolean): String? = when {
        jmeno.isBlank() && !maTvar -> "Pro uložení doplň jméno a fotku v části Tvář."
        jmeno.isBlank() -> "Pro uložení doplň jméno."
        !maTvar -> "Pro uložení přidej fotku do části Tvář."
        else -> null
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KartaPostavyDialog(vm: MainViewModel, puvodni: PostavaKnihovny, ulozena: Boolean, onZavrit: () -> Unit) {

    var p by rememberSaveable(puvodni.id, stateSaver = PostavaSaver) { mutableStateOf(puvodni) }
    var varianta by rememberSaveable(puvodni.id) { mutableStateOf(puvodni.varianty.first().id) }
    var prezdivky by rememberSaveable(puvodni.id) { mutableStateOf(puvodni.prezdivky.joinToString(", ")) }
    var chybaFotky by remember(puvodni.id) { mutableStateOf(false) }
    var zahodit by remember { mutableStateOf(false) }
    var smazat by remember { mutableStateOf(false) }
    var smazatVariantu by remember { mutableStateOf(false) }
    var vyberHlasu by remember { mutableStateOf(false) }
    val umiServer by vm.serverUmiUlozit.collectAsStateWithLifecycle()
    val prubehPostavy by vm.prubehPostavy.collectAsStateWithLifecycle()
    val chybaPostavy by vm.chybaPostavy.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val hotova = p.copy(prezdivky = prezdivky.split(",").map { it.trim() }.filter { it.isNotBlank() })
    val zmeneno = hotova != puvodni || !ulozena
    val muzeUlozit = hotova.jmeno.isNotBlank() && hotova.tvare().isNotEmpty()
    fun zavrit() { if (zmeneno && (ulozena || hotova.fotky.isNotEmpty() || hotova.jmeno.isNotBlank())) zahodit = true else { vm.zahodUpravyPostavy(p.id); onZavrit() } }
    fun pridej(uris: List<android.net.Uri>, role: RoleFotky, v: String?) {
        scope.launch {
            chybaFotky = false
            uris.forEach { u ->
                val f = vm.pridejFotkuPostavy(p.id, u, role, v)
                if (f != null) p = p.copy(fotky = (p.fotky + f).distinctBy { it.soubor + it.role + it.varianta }) else chybaFotky = true
            }
        }
    }
    val charExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { vm.exportujPostavuChar(p.id, it) }
    val vzorek = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { vm.pridejVzorekPostavy(p.id, uri)?.let { h -> p = p.copy(hlas = h) } }
    }

    Dialog(onDismissRequest = { zavrit() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Ink).systemBarsPadding().imePadding().padding(horizontal = 16.dp)) {
            Hlavicka(p.jmeno.ifBlank { t("Nová postava") }) { zavrit() }
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                item(key = "tvar") {
                    Column {
                        Popisek(t("Tvář"))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            p.tvare().forEach { f -> FotkaDlazdice(vm.souborPostavy(p.id, f.soubor)) { p = p.copy(fotky = p.fotky - f) } }
                            val zbyva = RoleFotky.MAX_TVARI - p.tvare().size
                            if (zbyva > 0) RefPridat(zbyva) { pridej(it, RoleFotky.TVAR, null) }
                        }
                        if (chybaFotky) Text(t("Fotku se nepodařilo načíst. Vyber ji znovu nebo jinou."), style = MaterialTheme.typography.bodySmall, color = Danger, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                item(key = "jmeno") {
                    Column {
                        Popisek(t("Jméno"))
                        DarkTextField(value = p.jmeno, onValueChange = { p = p.copy(jmeno = it.take(80)) }, placeholder = "", minHeight = 52.dp,
                            singleLine = true, onClear = { p = p.copy(jmeno = "") })
                        Popisek(t("Další jména"))
                        DarkTextField(value = prezdivky, onValueChange = { prezdivky = it.take(200) }, placeholder = "", minHeight = 52.dp,
                            singleLine = true, onClear = { prezdivky = "" })
                        Popisek(t("Štítek"))
                        DarkTextField(value = p.stitek, onValueChange = { p = p.copy(stitek = it.take(40)) }, placeholder = "", minHeight = 52.dp,
                            singleLine = true, onClear = { p = p.copy(stitek = "") })
                    }
                }
                item(key = "obleceni") {
                    Column {
                        Popisek(t("Oblečení"))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            p.varianty.forEachIndexed { i, v -> Pill(v.nazev.ifBlank { "${i + 1}" }, v.id == varianta) { varianta = v.id } }
                            if (p.varianty.size < 8) Pill("+", false) {
                                val id = "v" + (1..99).first { k -> p.varianty.none { it.id == "v$k" } }
                                p = p.copy(varianty = p.varianty + VariantaObleceni(id, ""))
                                varianta = id
                            }
                        }
                        val v = p.varianta(varianta)
                        Spacer(Modifier.height(8.dp))
                        DarkTextField(value = v.nazev, onValueChange = { s -> p = p.copy(varianty = p.varianty.map { if (it.id == v.id) it.copy(nazev = s.take(24)) else it }) },
                            placeholder = t("Název"), minHeight = 52.dp, singleLine = true,
                            onClear = { p = p.copy(varianty = p.varianty.map { if (it.id == v.id) it.copy(nazev = "") else it }) })
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            p.obleceni(v.id).forEach { f -> FotkaDlazdice(vm.souborPostavy(p.id, f.soubor)) { p = p.copy(fotky = p.fotky - f) } }
                            val zbyva = RoleFotky.MAX_OBLECENI - p.obleceni(v.id).size
                            if (zbyva > 0) RefPridat(zbyva) { pridej(it, RoleFotky.OBLECENI, v.id) }
                        }
                        Spacer(Modifier.height(8.dp))
                        DarkTextField(value = v.popis, onValueChange = { s -> p = p.copy(varianty = p.varianty.map { if (it.id == v.id) it.copy(popis = s.take(1500)) else it }) },
                            placeholder = t("Popis oblečení"), minHeight = 52.dp, rostouci = true,
                            onClear = { p = p.copy(varianty = p.varianty.map { if (it.id == v.id) it.copy(popis = "") else it }) })
                        if (p.varianty.size >= 2) {
                            Spacer(Modifier.height(8.dp))
                            OutlineButton(t("Smazat variantu"), color = Danger) { smazatVariantu = true }
                        }
                    }
                }
                item(key = "vzhled") {
                    Column {
                        Popisek(t("Vzhled"))
                        DarkTextField(value = p.vzhled, onValueChange = { p = p.copy(vzhled = it.take(1500)) }, placeholder = "", minHeight = 52.dp,
                            rostouci = true, onClear = { p = p.copy(vzhled = "") })
                    }
                }

                item(key = "cela") {
                    Column {
                        Popisek(t("Celá postava"))
                        val c = p.cela()
                        if (c != null) FotkaDlazdice(vm.souborPostavy(p.id, c.soubor)) { p = p.copy(fotky = p.fotky - c) }
                        else RefPridat(1) { pridej(it.take(1), RoleFotky.CELA, null) }

                        Spacer(Modifier.height(8.dp))
                        val kresli = prubehPostavy
                        if (kresli != null && kresli.postavaId == p.id) PrubehKresleniPostavy(kresli)
                        else OutlineButton(t("Vytvořit celou postavu"), color = Cyan, enabled = p.tvare().isNotEmpty() && kresli == null) {
                            vm.vytvorCelouPostavu(hotova, varianta) { nove -> p = p.sVytvorenymiFotkami(nove) }
                        }
                        chybaPostavy?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Danger, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
                item(key = "hlas") {
                    Column {
                        Popisek(t("Hlas"))
                        HlasPostavyRadek(vm, p) { vyberHlasu = true }
                        if (p.hlas != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            UkazkaHlasu(vm, p)
                            IconButton(onClick = { p = p.copy(hlas = null) }) { Icon(Icons.Default.Close, t("Odebrat"), tint = TextMid) }
                        }
                    }
                }
                item(key = "uloz") {
                    Column(Modifier.padding(top = 18.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        KartaPostavyChybi.text(hotova.jmeno, hotova.tvare().isNotEmpty())?.let { Text(t(it), style = MaterialTheme.typography.bodySmall, color = TextMid) }
                        GradientButton(t("Uložit"), enabled = muzeUlozit) { vm.ulozPostavu(hotova); onZavrit() }
                        if (ulozena) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlineButton(t("Uložit soubor postavy"), color = TextHi, enabled = !zmeneno) { charExport.launch(cz.promptlab.h3video.comfy.KnihovnaServer.jmenoSouboru(p.jmeno)) }
                            if (umiServer) OutlineButton(t("Na server"), color = TextHi, enabled = !zmeneno) { vm.posliPostavuNaServer(p.id) }
                            OutlineButton(t("Smazat"), color = Danger) { smazat = true }
                        }
                    }
                }
            }
        }
    }
    if (vyberHlasu) HlasVyberDialog(
        vm = vm,
        vybranyId = p.hlas?.id,
        onVyber = { v -> p = p.copy(hlas = HlasPostavy(id = v.id, nazev = v.name)) },
        onZavrit = { vyberHlasu = false },
        doplnky = { zavritVyber -> OutlineButton(t("Naklonovat ze souboru"), color = TextHi) { zavritVyber(); vzorek.launch(arrayOf("audio/*")) } },
    )
    if (zahodit) AlertDialog(
        onDismissRequest = { zahodit = false },
        title = { Text(t("Zahodit změny?")) },
        confirmButton = { TextButton(onClick = { zahodit = false; vm.zahodUpravyPostavy(p.id); onZavrit() }) { Text(t("Zahodit"), color = Danger) } },
        dismissButton = { TextButton(onClick = { zahodit = false }) { Text(t("Zpět")) } },
    )
    if (smazat) AlertDialog(
        onDismissRequest = { smazat = false },
        icon = { Icon(Icons.Default.DeleteOutline, null, tint = Danger) },
        title = { Text(t("Smazat %s?").format(puvodni.jmeno)) },
        confirmButton = { TextButton(onClick = { smazat = false; vm.smazPostavu(p.id); onZavrit() }) { Text(t("Smazat"), color = Danger) } },
        dismissButton = { TextButton(onClick = { smazat = false }) { Text(t("Zrušit")) } },
    )
    if (smazatVariantu) AlertDialog(
        onDismissRequest = { smazatVariantu = false },
        icon = { Icon(Icons.Default.DeleteOutline, null, tint = Danger) },
        title = { Text(t("Smazat %s?").format(p.varianta(varianta).nazev.ifBlank { t("variantu") })) },
        confirmButton = {
            TextButton(onClick = {
                smazatVariantu = false
                val v = varianta
                p = p.copy(varianty = p.varianty.filter { it.id != v }, fotky = p.fotky.filter { it.varianta != v })
                varianta = p.varianty.first().id
            }) { Text(t("Smazat"), color = Danger) }
        },
        dismissButton = { TextButton(onClick = { smazatVariantu = false }) { Text(t("Zrušit")) } },
    )
}

@Composable
fun KnihovnaPostavTlacitko(vm: MainViewModel, vyber: (PostavaKnihovny) -> Unit = vm::pridejPostavuKObrazku) {
    var otevrena by rememberSaveable { mutableStateOf(false) }
    OutlineButton(t("Knihovna postav"), color = Cyan, modifier = Modifier.fillMaxWidth()) { otevrena = true }
    if (otevrena) KnihovnaPostavDialog(vm, onZavrit = { otevrena = false }, vyber = vyber)
}

@Composable
private fun PrubehKresleniPostavy(pr: MainViewModel.PrubehPostavy) {
    val ted by produceState(System.currentTimeMillis(), pr.od) { while (true) { value = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val s = ((ted - pr.od) / 1000).coerceAtLeast(0)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(pr.faze, style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f))
        Text("%d:%02d".format(s / 60, s % 60), style = MaterialTheme.typography.bodyMedium, color = TextMid)
    }
}

internal fun PostavaKnihovny.sVytvorenymiFotkami(nove: List<cz.promptlab.h3video.data.FotkaPostavy>): PostavaKnihovny {
    var f = fotky
    nove.forEach { n ->
        f = when (n.role) {
            RoleFotky.CELA -> f.filter { it.role != RoleFotky.CELA } + n
            RoleFotky.TVAR -> {
                val tvare = f.filter { it.role == RoleFotky.TVAR }
                if (tvare.any { it.soubor == n.soubor }) f
                else if (tvare.size < RoleFotky.MAX_TVARI) f + n
                else f - tvare.last() + n
            }
            else -> f + n
        }
    }
    return copy(fotky = f.distinctBy { it.soubor + it.role + it.varianta })
}

@Composable
private fun HlasPostavyRadek(vm: MainViewModel, p: PostavaKnihovny, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Surface2).border(1.dp, Outline1, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.GraphicEq, null, tint = if (p.hlas != null) Cyan else TextLow, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(p.hlas?.nazev?.ifBlank { null } ?: p.hlas?.id ?: t("Vybrat hlas"), style = MaterialTheme.typography.bodyMedium, color = TextHi,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun UkazkaHlasu(vm: MainViewModel, p: PostavaKnihovny) {
    val player = remember { cz.promptlab.h3video.util.LinePlayer() }
    var hraje by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { player.stop() } }
    IconButton(onClick = {
        if (hraje) { player.stop(); hraje = false; return@IconButton }
        val h = p.hlas ?: return@IconButton
        scope.launch {
            val f = if (h.jeVzorek) vm.souborPostavy(p.id, h.soubor) else vm.ukazkaHlasu(h.id)
            if (f != null && f.isFile) { hraje = true; player.play(f.absolutePath.hashCode(), f) { hraje = false } }
        }
    }) { Icon(if (hraje) Icons.Default.Stop else Icons.Default.PlayArrow, t("Ukázka hlasu"), tint = TextHi) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnihovnaVeFilmu(vm: MainViewModel, scene: SbFilmScene) {
    val knihovna by vm.knihovna.collectAsStateWithLifecycle()
    var knihovnaOtevrena by rememberSaveable { mutableStateOf(false) }
    var vyberPro by rememberSaveable { mutableStateOf<String?>(null) }
    var pripojit by rememberSaveable { mutableStateOf<String?>(null) }
    var koncept by rememberSaveable(stateSaver = PostavaNullSaver) { mutableStateOf<PostavaKnihovny?>(null) }
    val scope = rememberCoroutineScope()
    val jmena = remember(scene.panely, scene.vzhled, scene.scenar, scene.zdroj, scene.postavyKnihovny) {
        val zFilmu = cz.promptlab.h3video.data.jmenaPostav(scene).filter { KnihovnaPostav.lzeParovat(it) }

        zFilmu.filter { j -> scene.postavyKnihovny.none { u -> u.dalsiJmena.any { it.equals(j, ignoreCase = true) } } }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(t("Knihovna postav"), color = TextHi, icon = { Icon(Icons.Default.People, null, tint = TextMid, modifier = Modifier.size(18.dp)) }) {
                knihovnaOtevrena = true
            }
        }
        if (scene.sKnihovnou) jmena.forEach { jm ->
            val u = scene.postavyKnihovny.firstOrNull { it.je(jm) }
            if (u != null) RadekKnihovniPostavy(vm, scene, u, knihovna)
            else {
                val rucni = scene.postavy.any { scene.jmenoFotky(it.soubor)?.equals(jm, ignoreCase = true) == true }
                val kandidati = KnihovnaPostav.kandidati(jm, knihovna)
                if (knihovna.isEmpty() && !rucni) return@forEach
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val f = scene.postavy.firstOrNull { scene.jmenoFotky(it.soubor)?.equals(jm, ignoreCase = true) == true }?.soubor
                    NahledTvare(f, 56.dp, CircleShape)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextVesel(jm, MaterialTheme.typography.bodyLarge, TextHi)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (knihovna.isNotEmpty() && !rucni) OutlineButton(t("Z knihovny"), color = if (kandidati.size > 1) Amber else TextHi) { vyberPro = jm }
                            if (rucni) OutlineButton(t("Uložit do knihovny"), color = TextHi) { scope.launch { koncept = vm.konceptZFilmu(jm) } }
                        }
                    }
                }
            }
        }
    }

    val volna = jmena.filter { j -> scene.postavyKnihovny.none { it.je(j) } }
    if (knihovnaOtevrena) KnihovnaPostavDialog(vm, onZavrit = { knihovnaOtevrena = false }, vyber = { p ->
        val k = KnihovnaPostav.kamPripojit(p, volna)
        val jm = k.jednoznacne
        if (jm != null) vm.sbPripojPostavu(jm, p.id) else pripojit = p.id
    })
    pripojit?.let { pid ->
        val p = knihovna.firstOrNull { it.id == pid }
        if (p == null) { pripojit = null; return@let }
        val nabidka = KnihovnaPostav.kamPripojit(p, volna).nabidka
        AlertDialog(
            onDismissRequest = { pripojit = null },
            title = { Text(t("Ke které postavě filmu patří %s?").format(p.jmeno)) },
            text = {

                if (nabidka.isEmpty()) Text(
                    if (jmena.isEmpty()) t("Film zatím nemá žádné postavy. Nejdřív nech přečíst storyboard (krok 2).")
                    else t("Všechny postavy filmu už mají postavu z knihovny. Nejdřív některou odpoj.")
                )
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    nabidka.forEach { jm ->
                        TextButton(onClick = { vm.sbPripojPostavu(jm, pid); pripojit = null }, modifier = Modifier.fillMaxWidth()) {
                            Text(jm, color = TextHi, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pripojit = null }) { Text(t("Zrušit")) } },
        )
    }
    vyberPro?.let { jm ->
        KnihovnaPostavDialog(vm, onZavrit = { vyberPro = null }, vyber = { p -> vm.sbPripojPostavu(jm, p.id) },
            kandidati = KnihovnaPostav.kandidati(jm, knihovna).map { it.id })
    }
    koncept?.let { k -> KartaPostavyDialog(vm, k, ulozena = false) { koncept = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadekKnihovniPostavy(vm: MainViewModel, scene: SbFilmScene, u: cz.promptlab.h3video.data.PouzitiPostavy, knihovna: List<PostavaKnihovny>) {
    val p = knihovna.firstOrNull { it.id == u.postavaId }
    Row(verticalAlignment = Alignment.Top) {
        NahledTvare(u.fotky.firstOrNull { it.role == RoleFotky.TVAR }?.soubor, 56.dp, CircleShape)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextVesel(u.jmeno, MaterialTheme.typography.bodyLarge, TextHi, modifier = Modifier.weight(1f))
                if (SbKnihovnaFilm.zastaraly(u, knihovna)) IconButton(onClick = { vm.sbAktualizujPostavu(u.jmeno) }) {
                    Icon(Icons.Default.Sync, t("Aktualizovat"), tint = Amber)
                }
                IconButton(onClick = { vm.sbOdpojPostavu(u.jmeno) }) { Icon(Icons.Default.LinkOff, t("Odpojit"), tint = TextMid) }
            }
            if (p != null && p.varianty.size > 1) PillRow(
                items = p.varianty.map { it.id }, selected = u.variantaId,
                label = { id -> p.varianty.indexOfFirst { it.id == id }.let { i -> p.varianty[i].nazev.ifBlank { "${i + 1}" } } },
                onSelect = { vm.sbVariantaPostavy(u.jmeno, it) },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = u.jenTvar, onCheckedChange = { vm.sbJenTvarPostavy(u.jmeno, it) })
                Spacer(Modifier.width(8.dp))
                Text(t("Z fotky jen tvář"), style = MaterialTheme.typography.bodyMedium, color = TextMid)
            }
        }
    }
}
