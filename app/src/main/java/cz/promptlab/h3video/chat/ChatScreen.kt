package cz.promptlab.h3video.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.DarkTextField
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.JetBrainsMono
import cz.promptlab.h3video.ui.theme.NaAkcentu
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid

@Composable
fun ChatScreen(modifier: Modifier = Modifier, vm: ChatViewModel = viewModel()) {
    val konverzace by vm.konverzace.collectAsStateWithLifecycle()
    val aktivni by vm.aktivni.collectAsStateWithLifecycle()
    val model by vm.model.collectAsStateWithLifecycle()
    val premyslet by vm.premyslet.collectAsStateWithLifecycle()
    val webZap by vm.web.collectAsStateWithLifecycle()
    val system by vm.system.collectAsStateWithLifecycle()
    val pise by vm.pise.collectAsStateWithLifecycle()
    val hlaska by vm.hlaska.collectAsStateWithLifecycle()
    val stav by vm.stav.collectAsStateWithLifecycle()
    val cte by vm.cte.collectAsStateWithLifecycle()
    val tempo by vm.tempo.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.obnovStav(); vm.priprav() }

    var rozepsane by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    val klicZpravy = aktivni.orEmpty()
    val zprava = rozepsane[klicZpravy].orEmpty()
    val nastavZpravu: (String) -> Unit = { rozepsane = if (it.isEmpty()) rozepsane - klicZpravy else rozepsane + (klicZpravy to it) }
    var keSmazani by remember { mutableStateOf<String?>(null) }
    var historie by remember { mutableStateOf(false) }
    var pokyny by remember { mutableStateOf(false) }
    val zpravy = konverzace.firstOrNull { it.id == aktivni }?.zpravy.orEmpty()

    Column(modifier.fillMaxSize()) {

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Surface1).border(1.dp, Outline1, RoundedCornerShape(50)).padding(3.dp),
            ) {
                MODELY.forEach { (id, nazev) ->
                    val vybrany = model == id
                    Box(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (vybrany) Cyan else Color.Transparent)
                            .clickable(enabled = !pise) { vm.nastavModel(id) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(t(nazev), color = if (vybrany) NaAkcentu else TextMid, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { pokyny = true }) { Icon(Icons.Default.Tune, t("Nastavení chatu"), tint = TextMid) }
            IconButton(onClick = { historie = true }) { Icon(Icons.Default.History, t("Rozhovory"), tint = TextMid) }
            IconButton(onClick = { vm.nova(); rozepsane = rozepsane - "" }, enabled = !pise) { Icon(Icons.Default.Add, t("Nový rozhovor"), tint = TextMid) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                MODELY.firstOrNull { it.first == model }?.let { t(it.third) }.orEmpty() +
                    if (stav?.bezi == model) " · " + t("běží") else "",
                color = TextLow, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f).padding(end = 10.dp),
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )

            Prepinac(t("Přemýšlet"), premyslet, enabled = !pise) { vm.nastavPremyslet(it) }
            Spacer(Modifier.width(6.dp))
            Prepinac(t("Internet"), webZap, enabled = !pise) { vm.nastavWeb(it) }
        }

        val seznam = rememberLazyListState()
        val posledni = zpravy.lastOrNull()

        val jeDole = {
            val info = seznam.layoutInfo
            val posledniVidet = info.visibleItemsInfo.lastOrNull()
            posledniVidet == null || (posledniVidet.index == info.totalItemsCount - 1 &&
                posledniVidet.offset + posledniVidet.size - info.viewportEndOffset <= 120)
        }

        var dolePredOdchodem by remember { mutableStateOf(false) }
        val zivot = androidx.lifecycle.compose.LocalLifecycleOwner.current
        androidx.compose.runtime.DisposableEffect(zivot) {
            val pozorovatel = androidx.lifecycle.LifecycleEventObserver { _, udalost ->
                if (udalost == androidx.lifecycle.Lifecycle.Event.ON_STOP) dolePredOdchodem = jeDole()
            }
            zivot.lifecycle.addObserver(pozorovatel)
            onDispose { zivot.lifecycle.removeObserver(pozorovatel) }
        }
        val dokonceSeznam = suspend {
            seznam.scrollToItem(zpravy.lastIndex, Int.MAX_VALUE / 2)

            androidx.compose.runtime.withFrameNanos { }
            seznam.scrollToItem(zpravy.lastIndex, Int.MAX_VALUE / 2)
        }
        LaunchedEffect(zpravy.size) {
            if (zpravy.isNotEmpty()) seznam.scrollToItem(zpravy.lastIndex, Int.MAX_VALUE / 2)
        }

        LaunchedEffect(posledni?.obsah?.length, posledni?.mysleni?.length, posledni?.web?.size, pise) {
            if (zpravy.isEmpty() || seznam.isScrollInProgress) return@LaunchedEffect
            if (dolePredOdchodem) { dolePredOdchodem = false; dokonceSeznam(); return@LaunchedEffect }
            if (jeDole()) dokonceSeznam()
        }
        if (zpravy.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    t("Zeptej se na cokoli. Model běží na tvém počítači, bez cenzury, a rozhovor zůstává jen v telefonu."),
                    color = TextLow, style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(
                state = seznam,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(zpravy.size) { i ->
                    val z = zpravy[i]
                    val klic = "$aktivni:$i"
                    Bublina(
                        z, piseSe = pise && i == zpravy.lastIndex, cte = cte == klic,
                        onPrecti = { vm.precti(klic, z.obsah) }, onZastavCteni = { vm.zastavCteni() },
                    )
                }
            }
        }

        hlaska?.let {
            Text(
                it, color = if (pise) TextMid else cz.promptlab.h3video.ui.theme.Amber,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(Modifier.weight(1f)) {
                DarkTextField(
                    value = zprava, onValueChange = nastavZpravu,
                    placeholder = t("Napiš zprávu…"), minHeight = 52.dp,
                    rostouci = true, maxHeight = 180.dp,
                )
            }
            Spacer(Modifier.width(8.dp))
            val muze = pise || zprava.isNotBlank()
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(if (muze) Cyan else Surface2)
                    .clickable(enabled = muze) {
                        if (pise) vm.zastavit() else { vm.posli(zprava); nastavZpravu("") }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (pise) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                    if (pise) t("Zastavit") else t("Odeslat"),
                    tint = if (muze) NaAkcentu else TextLow,
                )
            }
        }
    }

    if (historie) {
        AlertDialog(
            onDismissRequest = { historie = false },
            title = { Text(t("Rozhovory")) },
            text = {
                if (konverzace.isEmpty()) Text(t("Zatím žádný rozhovor."), color = TextMid)
                else LazyColumn(Modifier.height(420.dp)) {
                    items(konverzace, key = { it.id }) { k ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (k.id == aktivni) Surface2 else Color.Transparent)
                                .clickable(enabled = !pise) { vm.otevri(k.id); historie = false }
                                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(k.nazev.ifBlank { t("Bez názvu") }, color = TextHi, maxLines = 2, modifier = Modifier.weight(1f))
                            IconButton(onClick = { keSmazani = k.id }) { Icon(Icons.Default.Delete, t("Smazat"), tint = TextLow) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historie = false }) { Text(t("Zavřít")) } },
        )
    }

    keSmazani?.let { id ->
        val nazev = konverzace.firstOrNull { it.id == id }?.nazev.orEmpty().ifBlank { t("Bez názvu") }
        AlertDialog(
            onDismissRequest = { keSmazani = null },
            title = { Text(t("Smazat %s?").format(nazev), maxLines = 3, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = { vm.smaz(id); rozepsane = rozepsane - id; keSmazani = null }) { Text(t("Smazat")) }
            },
            dismissButton = { TextButton(onClick = { keSmazani = null }) { Text(t("Zrušit")) } },
        )
    }

    if (pokyny) {
        var navrh by remember { mutableStateOf(system) }
        AlertDialog(
            onDismissRequest = { pokyny = false },
            title = { Text(t("Nastavení chatu")) },
            text = {
                Column {
                    Text(
                        t("Platí pro každý rozhovor: kdo model je, jak má odpovídat, jakým tónem. Prázdné = bez pokynů."),
                        color = TextMid, style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    DarkTextField(value = navrh, onValueChange = { navrh = it }, placeholder = t("Např. Odpovídej stručně a s humorem."), minHeight = 140.dp)
                    Spacer(Modifier.height(14.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Rychlost předčítání"), color = TextHi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(Speaker.popisTempa(tempo), color = Cyan, style = MaterialTheme.typography.bodyMedium)
                    }
                    androidx.compose.material3.Slider(
                        value = tempo,
                        onValueChange = { vm.nastavTempo(Math.round(it * 4) / 4f) },
                        valueRange = 0.5f..2.5f, steps = 7,
                        colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan),
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { vm.vypniModel(); pokyny = false }) {
                        Text(t("Vypnout model na počítači"), color = TextMid)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { vm.nastavSystem(navrh.trim()); pokyny = false }) { Text(t("Uložit")) } },
            dismissButton = { TextButton(onClick = { pokyny = false }) { Text(t("Zrušit")) } },
        )
    }
}

@Composable
private fun Prepinac(text: String, zapnuto: Boolean, enabled: Boolean, onZmena: (Boolean) -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (zapnuto) Cyan else Surface1)
            .border(1.dp, if (zapnuto) Color.Transparent else Outline1, RoundedCornerShape(50))
            .clickable(enabled = enabled) { onZmena(!zapnuto) }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text, color = if (zapnuto) NaAkcentu else TextMid, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun WebZaznam(radky: List<String>) {
    Column(Modifier.padding(bottom = 6.dp)) {
        radky.forEach { r ->
            val (druh, popis) = r.split("|", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            val text = if (druh == "hledat") t("Hledal: %s").format(popis)
            else t("Četl: %s").format(popis.substringAfter("://").substringBefore('/').removePrefix("www."))
            Text(text, color = TextLow, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

private val MODELY = listOf(
    Triple("gemma", "Gemma", "Gemma 4 26B — rychlá, nejlepší čeština"),
)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Bublina(z: ChatZpravaUi, piseSe: Boolean, cte: Boolean, onPrecti: () -> Unit, onZastavCteni: () -> Unit) {
    val uzivatel = z.role == "user"

    val kopiruj = rememberKopirovani(z.obsah)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val haptika = androidx.compose.ui.platform.LocalHapticFeedback.current
    var nabidka by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (uzivatel) Arrangement.End else Arrangement.Start) {
      Box {
        androidx.compose.material3.DropdownMenu(expanded = nabidka, onDismissRequest = { nabidka = false }) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (cte) t("Zastavit čtení") else t("Přečíst nahlas")) },
                leadingIcon = { Icon(if (cte) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp, null) },
                onClick = { nabidka = false; if (cte) onZastavCteni() else onPrecti() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(t("Kopírovat")) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                onClick = { nabidka = false; kopiruj() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(t("Sdílet")) },
                leadingIcon = { Icon(Icons.Default.Share, null) },
                onClick = {
                    nabidka = false
                    val posli = android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, z.obsah)
                    ctx.startActivity(android.content.Intent.createChooser(posli, null))
                },
            )
        }
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (uzivatel) Surface2 else Surface1)
                .border(1.dp, if (uzivatel) Color.Transparent else Outline1, RoundedCornerShape(16.dp))
                .combinedClickable(
                    enabled = z.obsah.isNotEmpty() && !piseSe,
                    onClick = {},
                    onLongClick = {
                        haptika.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        nabidka = true
                    },
                    onLongClickLabel = t("Nabídka zprávy"),
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                )

                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (z.web.isNotEmpty()) WebZaznam(z.web)
            if (z.mysleni.isNotBlank()) Mysleni(z.mysleni, otevrene = piseSe && z.obsah.isEmpty())
            if (uzivatel) {
                Text(z.obsah, color = TextHi, style = MaterialTheme.typography.bodyLarge)
            } else if (z.obsah.isEmpty()) {
                Text(if (piseSe) "…" else "", color = TextLow, style = MaterialTheme.typography.bodyLarge)
            } else {
                Markdown(z.obsah)
                if (!piseSe) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (z.tokS > 0) Text(
                            "${MODELY.firstOrNull { it.first == z.model }?.second ?: z.model} · %.0f tok/s".format(z.tokS),
                            color = TextLow, style = MaterialTheme.typography.labelSmall,
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { if (cte) onZastavCteni() else onPrecti() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                if (cte) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                if (cte) t("Zastavit čtení") else t("Přečíst nahlas"),
                                tint = if (cte) Cyan else TextLow, modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = kopiruj, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ContentCopy, t("Kopírovat"), tint = TextLow, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
      }
    }
}

@Composable
private fun rememberKopirovani(text: String): () -> Unit {
    val schranka = androidx.compose.ui.platform.LocalClipboardManager.current
    val haptika = androidx.compose.ui.platform.LocalHapticFeedback.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return {
        schranka.setText(AnnotatedString(text))
        haptika.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        if (android.os.Build.VERSION.SDK_INT < 33) {
            android.widget.Toast.makeText(ctx, t("Zkopírováno"), android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun Mysleni(text: String, otevrene: Boolean) {
    var rozbaleno by remember { mutableStateOf(false) }
    val ukaz = rozbaleno || otevrene
    Row(
        Modifier.clickable { rozbaleno = !rozbaleno }.padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (otevrene) t("Přemýšlí…") else t("Myšlení"), color = TextLow, style = MaterialTheme.typography.labelMedium)
        Icon(if (ukaz) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = TextLow, modifier = Modifier.size(16.dp))
    }
    if (ukaz) {
        Text(
            text.trim(), color = TextLow, style = MaterialTheme.typography.bodySmall,
            maxLines = if (otevrene) 6 else Int.MAX_VALUE,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

@Composable
private fun Markdown(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        var kod: StringBuilder? = null
        val bloky = mutableListOf<Pair<String, String>>()
        for (radek in text.lines()) {
            if (radek.trimStart().startsWith("```")) {
                if (kod == null) kod = StringBuilder() else { bloky += "kod" to kod.toString().trimEnd(); kod = null }
                continue
            }
            if (kod != null) { kod.append(radek).append('\n'); continue }
            bloky += "radek" to radek
        }
        kod?.let { bloky += "kod" to it.toString().trimEnd() }
        for ((druh, obsah) in bloky) {
            if (druh == "kod") {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Surface2)
                        .horizontalScroll(rememberScrollState()).padding(10.dp),
                ) { Text(obsah, color = TextHi, fontFamily = JetBrainsMono, fontSize = 13.sp) }
                continue
            }
            val r = obsah.trimEnd()
            when {
                r.isBlank() -> Spacer(Modifier.height(2.dp))
                r.startsWith("#") -> Text(
                    inline(r.trimStart('#').trim()), color = TextHi, fontWeight = FontWeight.Bold,
                    style = if (r.startsWith("###")) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                )
                Regex("""^\s*([-*•]|\d+[.)])\s+""").containsMatchIn(r) -> {
                    val m = Regex("""^(\s*)([-*•]|\d+[.)])\s+(.*)$""").find(r)!!
                    val odsazeni = (m.groupValues[1].length / 2).coerceAtMost(3)
                    val znak = m.groupValues[2].let { if (it in setOf("-", "*", "•")) "•" else it }
                    Row(Modifier.padding(start = (odsazeni * 14).dp)) {
                        Text(znak, color = TextMid, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.width(22.dp))
                        Text(inline(m.groupValues[3]), color = TextHi, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                else -> Text(inline(r), color = TextHi, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`]+)`|(?<![*\w])\*(?!\s)(.+?)(?<!\s)\*(?![*\w])""")

private fun inline(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    for (m in INLINE.findAll(text)) {
        append(text.substring(i, m.range.first))
        when {
            m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
            m.groups[2] != null -> withStyle(SpanStyle(fontFamily = JetBrainsMono, background = Surface2)) { append(m.groupValues[2]) }
            else -> withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(m.groupValues[3]) }
        }
        i = m.range.last + 1
    }
    append(text.substring(i))
}
