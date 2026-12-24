package cz.promptlab.h3video.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.UlohyPocitace
import cz.promptlab.h3video.comfy.UlohyPocitace.Odkud
import cz.promptlab.h3video.comfy.UlohyPocitace.Stav
import cz.promptlab.h3video.comfy.UlohyPocitace.Uloha
import cz.promptlab.h3video.comfy.UlohyPocitace.Vystup
import cz.promptlab.h3video.data.NahravaniNaPc
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.*
import cz.promptlab.h3video.util.MediaSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SledovatUlohyPocitace(vm: MainViewModel, sHistorii: Boolean) {
    val zivot = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(zivot, sHistorii) {
        zivot.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                runCatching { vm.obnovUlohyPocitace(sHistorii) }
                delay(if (sHistorii) 6_000L else 5_000L)
            }
        }
    }
}

fun odkudText(o: Odkud): String = when (o) {
    Odkud.WEB -> t("Z webu na počítači")
    Odkud.MOBIL -> t("Z mobilu")
    Odkud.JINE -> t("Z jiného zařízení")
    Odkud.ASISTENT -> t("Od Asistenta")
}

fun stavText(u: Uloha): String = when (u.stav) {
    Stav.BEZI -> t("běží")
    Stav.FRONTA -> t("%d. ve frontě").format(u.poradi)
    Stav.HOTOVO -> t("hotovo")
    Stav.CHYBA -> if (u.zrusena) t("zrušeno") else t("chyba")
}

fun kartaText(u: Uloha): String = if (u.maPopis) t(u.karta) else t("Jiný nástroj")

fun radekCiziUlohy(u: Uloha): String =
    listOf(odkudText(u.odkud), kartaText(u), u.zadani.take(38)).filter { it.isNotBlank() }.joinToString(" · ") +
        " — " + stavText(u)

private fun ikonaDruhu(druh: String): ImageVector = when (druh) {
    "video" -> Icons.Default.Movie
    "zvuk" -> Icons.Default.MusicNote
    "3d" -> Icons.Default.ViewInAr
    else -> Icons.Default.Image
}

private object NahledyPc {
    val pamet = object : LruCache<String, ImageBitmap>(48) {}
}

private fun slozkaPc(ctx: android.content.Context): File = File(ctx.cacheDir, "pc_vystupy").apply { mkdirs() }

private fun klicVystupu(v: Vystup) = "${v.typ}|${v.podslozka}|${v.soubor}"

private fun bezpecneJmeno(v: Vystup): String =
    Integer.toHexString(klicVystupu(v).hashCode()) + "_" + v.soubor.replace(Regex("[^A-Za-z0-9._-]"), "_").takeLast(80)

fun stahniVystupPc(ctx: android.content.Context, k: ComfyClient, v: Vystup): File? = runCatching {
    val cil = File(slozkaPc(ctx), bezpecneJmeno(v))
    if (!cil.isFile || cil.length() == 0L) k.download(k.viewUrl(v.soubor, v.podslozka, v.typ), cil) { _, _ -> }
    cil.takeIf { it.isFile && it.length() > 0 }
}.getOrNull()

private fun zmensi(bmp: Bitmap?, maxStrana: Int): Bitmap? {
    if (bmp == null) return null
    val m = maxOf(bmp.width, bmp.height)
    if (m <= maxStrana) return bmp
    val k = maxStrana.toFloat() / m
    return Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
}

fun verzeSouboruPc(s: UlohyPocitace.SouborPc): String = s.cas.toString(36) + "-" + s.velikost.toString(36)

private fun nahledZeServeru(ctx: android.content.Context, k: ComfyClient, v: Vystup, maxStrana: Int, verze: String?): Bitmap? {
    if (v.typ != "output" || (v.druh != "obrazek" && v.druh != "video")) return null
    val url = k.nahledUrl(v.cesta, if (maxStrana <= 256) 256 else if (maxStrana <= 384) 384 else 512, verze) ?: return null
    val tmp = File(slozkaPc(ctx), "tmpn_" + bezpecneJmeno(v))
    return try {
        k.download(url, tmp) { _, _ -> }
        zmensi(BitmapFactory.decodeFile(tmp.path), maxStrana)
    } catch (_: Exception) {
        null
    } finally { tmp.delete() }
}

private fun nactiNahled(ctx: android.content.Context, k: ComfyClient, v: Vystup, maxStrana: Int, verze: String? = null): ImageBitmap? = runCatching {
    if (v.druh == "3d") {

        val n = cz.promptlab.h3video.util.ImageUtils.nahled3d(ctx, File(slozkaPc(ctx), bezpecneJmeno(v)))
        return@runCatching n.takeIf { it.isFile && it.length() > 0 }
            ?.let { cz.promptlab.h3video.util.ImageUtils.loadFileThumb(it) }?.asImageBitmap()
    }
    val soubor = File(slozkaPc(ctx), "nahled_${maxStrana}_" + (verze?.let { it + "_" } ?: "") + bezpecneJmeno(v) + ".jpg")
    if (soubor.isFile && soubor.length() > 0) return@runCatching BitmapFactory.decodeFile(soubor.path)?.asImageBitmap()
    val bmp: Bitmap? = nahledZeServeru(ctx, k, v, maxStrana, verze) ?: when (v.druh) {
        "obrazek" -> {
            val tmp = File(slozkaPc(ctx), "tmp_" + bezpecneJmeno(v))
            try {
                k.download(k.viewUrl(v.soubor, v.podslozka, v.typ) + "&preview=webp;70", tmp) { _, _ -> }
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tmp.path, o)
                var vzorek = 1
                while (maxOf(o.outWidth, o.outHeight) / (vzorek * 2) >= maxStrana) vzorek *= 2
                zmensi(BitmapFactory.decodeFile(tmp.path, BitmapFactory.Options().apply { inSampleSize = vzorek }), maxStrana)
            } finally { tmp.delete() }
        }
        "video" -> {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(k.viewUrl(v.soubor, v.podslozka, v.typ), HashMap())
                zmensi(r.getFrameAtTime(0), maxStrana)
            } finally { runCatching { r.release() } }
        }
        else -> null
    }
    bmp?.also { b -> soubor.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 82, it) } }?.asImageBitmap()
}.getOrNull()

@Composable
fun NahledPc(vm: MainViewModel, v: Vystup, modifier: Modifier = Modifier, maxStrana: Int = 360, verze: String? = null, cely: Boolean = false) {
    val ctx = LocalContext.current
    val klic = klicVystupu(v) + "|" + maxStrana + "|" + verze.orEmpty()
    val obr by produceState(NahledyPc.pamet.get(klic), klic) {
        if (value == null && v.druh != "zvuk") {
            value = withContext(Dispatchers.IO) { nactiNahled(ctx, vm.klientPc(), v, maxStrana, verze) }
                ?.also { NahledyPc.pamet.put(klic, it) }
        }
    }
    Box(modifier.background(Surface2), contentAlignment = Alignment.Center) {
        val b = obr
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = if (cely) ContentScale.Fit else ContentScale.Crop)
        else Icon(ikonaDruhu(v.druh), null, Modifier.size(32.dp), TextLow)
        if (v.druh == "video" && b != null) Icon(Icons.Default.PlayCircle, null, Modifier.size(30.dp), TextHi)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NaPocitaciScreen(vm: MainViewModel, modifier: Modifier = Modifier) {
    SledovatUlohyPocitace(vm, sHistorii = true)
    val zivot = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(zivot) {
        zivot.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            vm.obnovGaleriiPc()
            vm.srovnejGalerii()
        }
    }
    val fronta by vm.ciziFronta.collectAsStateWithLifecycle()
    val historie by vm.ciziHistorie.collectAsStateWithLifecycle()
    val soubory by vm.souboryPc.collectAsStateWithLifecycle()
    val nacitani by vm.nacitaniPc.collectAsStateWithLifecycle()
    val smazanoPc by vm.smazanoPc.collectAsStateWithLifecycle()
    val nahravani by NahravaniNaPc.prubeh.collectAsStateWithLifecycle()
    val stav by vm.serverStatus.collectAsStateWithLifecycle()
    var detail by remember { mutableStateOf<Vystup?>(null) }

    var sada by remember { mutableStateOf<Pair<List<Vystup>, Int>?>(null) }
    val ctx = LocalContext.current
    val volby = remember { ctx.getSharedPreferences("galerie_pc", android.content.Context.MODE_PRIVATE) }
    var seskupit by remember { mutableStateOf(volby.getBoolean("seskupit", true)) }
    var vyber by remember { mutableStateOf(setOf<String>()) }
    var potvrdit by remember { mutableStateOf<List<String>?>(null) }
    var zobrazit by remember { mutableIntStateOf(60) }
    val ulohy = fronta + historie.ulohy

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(110.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (smazanoPc > 0) 88.dp else 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (stav.state == cz.promptlab.h3video.ServerState.OFFLINE) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Počítač teď neodpovídá – úlohy a výstupy z něj se ukážou, až se spojí."),
                    style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
            nahravani?.let { p ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(t("Nahrávám do počítače %d/%d").format(p.hotovo + 1, p.celkem),
                        style = MaterialTheme.typography.bodySmall, color = Cyan)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Úlohy na počítači"), style = MaterialTheme.typography.titleSmall, color = TextHi,
                    modifier = Modifier.padding(top = 4.dp))
            }
            if (ulohy.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Z webu ani z jiného zařízení teď nic neběží a za posledních 24 h nic nevzniklo."),
                    style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
            items(ulohy, key = { "u_" + it.promptId + it.stav }, span = { GridItemSpan(maxLineSpan) }) { u ->
                CiziUlohaKarta(vm, u) { v -> detail = v }
            }
            if (historie.bezPopisu > 0) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Další hotové úlohy z jiných nástrojů: %d").format(historie.bezPopisu),
                    style = MaterialTheme.typography.bodySmall, color = TextLow)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Všechny výstupy na počítači"), style = MaterialTheme.typography.titleSmall, color = TextHi,
                        modifier = Modifier.weight(1f))
                    if (nacitani) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    if (vyber.isNotEmpty()) {
                        TextButton(onClick = { vyber = emptySet() }) { Text(t("Zrušit výběr")) }
                        TextButton(onClick = { potvrdit = vyber.toList() }) {
                            Text(t("Smazat (%d)").format(vyber.size), color = Danger)
                        }
                    }
                }
            }
            val vse = soubory
            if (!vm.jeServerPocket) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Výpis všech výstupů z počítače umí jen server PocketComfy na počítači."),
                    style = MaterialTheme.typography.bodySmall, color = TextMid)
            } else if (vse != null && vse.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(t("Na počítači zatím žádné výstupy nejsou."), style = MaterialTheme.typography.bodySmall, color = TextMid)
            } else if (vse != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(true to t("Seskupit"), false to t("Vše jednotlivě")).forEach { (hodnota, popis) ->
                            FilterChip(
                                selected = seskupit == hodnota,
                                onClick = {
                                    seskupit = hodnota
                                    volby.edit().putBoolean("seskupit", hodnota).apply()
                                },
                                label = { Text(popis) },
                            )
                        }
                    }
                }
                val dlazdice = UlohyPocitace.dlazdice(vse, seskupit)
                var den = "?"
                for (d in dlazdice.take(zobrazit)) {
                    val prvni = d.soubory.first()
                    val klicDne = UlohyPocitace.klicDne(prvni.cas)
                    if (klicDne != den) {
                        den = klicDne
                        if (klicDne.isNotEmpty()) item(key = "den_$klicDne", span = { GridItemSpan(maxLineSpan) }) {
                            Text(nazevDnePc(prvni.cas), style = MaterialTheme.typography.labelLarge, color = TextMid,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                    item(key = "s_" + d.klic) {
                        val cesty = d.soubory.map { it.soubor }
                        val vybrano = cesty.all { it in vyber }
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                                .border(if (vybrano) 3.dp else 0.dp, Cyan, RoundedCornerShape(10.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (vyber.isNotEmpty()) vyber = if (vybrano) vyber - cesty.toSet() else vyber + cesty
                                        else if (d.sada) sada = d.soubory.map { vystupZ(it) } to 0
                                        else detail = vystupZ(prvni)
                                    },
                                    onLongClick = { vyber = vyber + cesty },
                                )
                        ) {
                            if (d.sada) {

                                @Composable
                                fun dil(i: Int, m: Modifier) = NahledPc(vm, vystupZ(d.soubory[i]), m, maxStrana = 256,
                                    verze = verzeSouboruPc(d.soubory[i]))
                                Row(Modifier.fillMaxSize().background(Ink), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (d.soubory.size == 2) {
                                        dil(0, Modifier.weight(1f).fillMaxHeight()); dil(1, Modifier.weight(1f).fillMaxHeight())
                                    } else {
                                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            if (d.soubory.size == 3) dil(0, Modifier.weight(1f).fillMaxWidth())
                                            else { dil(0, Modifier.weight(1f).fillMaxWidth()); dil(2, Modifier.weight(1f).fillMaxWidth()) }
                                        }
                                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            dil(1, Modifier.weight(1f).fillMaxWidth())
                                            dil(if (d.soubory.size == 3) 2 else 3, Modifier.weight(1f).fillMaxWidth())
                                        }
                                    }
                                }
                                Row(
                                    Modifier.align(Alignment.TopStart).padding(4.dp).clip(RoundedCornerShape(50))
                                        .background(Ink.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.Collections, null, Modifier.size(12.dp), TextHi)
                                    Spacer(Modifier.width(3.dp))
                                    Text("×" + d.soubory.size, style = MaterialTheme.typography.labelSmall, color = TextHi)
                                }
                            } else NahledPc(vm, vystupZ(prvni), Modifier.fillMaxSize(), maxStrana = 384, verze = verzeSouboruPc(prvni))
                            if (vybrano) Icon(Icons.Default.CheckCircle, null, Modifier.align(Alignment.TopEnd).padding(4.dp), Cyan)
                        }
                    }
                }
                if (dlazdice.size > zobrazit) item(span = { GridItemSpan(maxLineSpan) }) {
                    TextButton(onClick = { zobrazit += 60 }) { Text(t("Zobrazit další (%d)").format(dlazdice.size - zobrazit)) }
                }
            }
        }
        if (smazanoPc > 0) {
            Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                containerColor = Surface2, contentColor = TextHi,
                action = { TextButton(onClick = { vm.undoDelete() }) { Text(t("Vrátit"), color = Cyan) } },
            ) { Text(t("Smazáno z počítače: %d").format(smazanoPc)) }
        }
    }
    potvrdit?.let { cesty ->
        PotvrditSmazaniPc(cesty.size, onZrusit = { potvrdit = null }) {
            vm.smazZPocitace(cesty)
            potvrdit = null; vyber = emptySet(); detail = null; sada = null
        }
    }
    sada?.let { (seznam, i) ->
        val v = seznam[i.coerceIn(0, seznam.lastIndex)]
        DetailVystupuPc(vm, v, onZavrit = { sada = null },
            onSmazat = if (vm.jeServerPocket) ({ potvrdit = listOf(v.cesta) }) else null,
            poradi = t("Sada %d z %d").format(i + 1, seznam.size),
            onPredchozi = if (i > 0) ({ sada = seznam to i - 1 }) else null,
            onDalsi = if (i < seznam.lastIndex) ({ sada = seznam to i + 1 }) else null,
            onSmazatSadu = if (vm.jeServerPocket) ({ potvrdit = seznam.map { it.cesta } }) else null, pocetSady = seznam.size)
    }
    detail?.let { v ->
        DetailVystupuPc(vm, v, onZavrit = { detail = null },
            onSmazat = if (v.typ == "output" && vm.jeServerPocket) ({ potvrdit = listOf(v.cesta) }) else null)
    }
}

private fun vystupZ(s: UlohyPocitace.SouborPc) = Vystup(s.jmeno, s.podslozka, "output", s.druh)

private fun nazevDnePc(casMs: Long): String = when (UlohyPocitace.dniZpet(casMs)) {
    0 -> t("Dnes")
    1 -> t("Včera")
    else -> {
        val styl = if (java.util.Calendar.getInstance().apply { timeInMillis = casMs }.get(java.util.Calendar.YEAR) ==
            java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)) "EEEE d. MMMM" else "EEEE d. MMMM yyyy"
        val jazyk = if (cz.promptlab.h3video.data.Jazyk.anglicky) java.util.Locale.ENGLISH else java.util.Locale("cs")
        java.text.SimpleDateFormat(if (jazyk == java.util.Locale.ENGLISH) styl.replace("d. MMMM", "MMMM d") else styl, jazyk)
            .format(java.util.Date(casMs)).replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun PotvrditSmazaniPc(pocet: Int, onZrusit: () -> Unit, onSmazat: () -> Unit) {
    AlertDialog(onDismissRequest = onZrusit,
        icon = { Icon(Icons.Default.DeleteOutline, null, tint = Danger) },
        title = { Text(if (pocet == 1) t("Smazat výstup?") else t("Smazat vybrané položky?")) },
        text = { Text(t("Smaže se z počítače, z webu i z appky. Kopie uložené do Fotek v telefonu zůstanou.")) },
        confirmButton = { TextButton(onClick = onSmazat) { Text(t("Smazat (%d)").format(pocet), color = Danger) } },
        dismissButton = { TextButton(onClick = onZrusit) { Text(t("Zrušit")) } })
}

@Composable
private fun CiziUlohaKarta(vm: MainViewModel, u: Uloha, onOtevrit: (Vystup) -> Unit) {
    val prvni = u.vystupy.firstOrNull()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            .then(if (prvni != null) Modifier.clickable { onOtevrit(prvni) } else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (prvni != null) {
            NahledPc(vm, prvni, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)), maxStrana = 200)
            Spacer(Modifier.width(10.dp))
        } else {
            Icon(if (u.stav == Stav.BEZI) Icons.Default.HourglassTop else Icons.Default.Schedule, null,
                Modifier.size(28.dp), if (u.stav == Stav.BEZI) Cyan else TextMid)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(kartaText(u) + " · " + stavText(u), style = MaterialTheme.typography.bodyMedium,
                color = if (u.stav == Stav.CHYBA && !u.zrusena) Danger else TextHi, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(odkudText(u.odkud), style = MaterialTheme.typography.bodySmall, color = TextLow, maxLines = 1)
            if (u.zadani.isNotBlank()) Text(u.zadani, style = MaterialTheme.typography.bodySmall, color = TextMid,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (u.vystupy.size > 1) Text(t("Výstupů: %d").format(u.vystupy.size), style = MaterialTheme.typography.bodySmall,
                color = TextLow)
        }

        if (u.stav != Stav.BEZI && u.stav != Stav.FRONTA) {
            IconButton(onClick = { vm.zavriUlohuPc(u.promptId) }) {
                Icon(Icons.Default.Close, t("Zavřít (výsledek zůstává v Galerii)"), tint = TextLow)
            }
        }
    }
}

@Composable
fun DetailVystupuPc(
    vm: MainViewModel, v: Vystup, onZavrit: () -> Unit, onSmazat: (() -> Unit)?,

    poradi: String? = null, onPredchozi: (() -> Unit)? = null, onDalsi: (() -> Unit)? = null,
    onSmazatSadu: (() -> Unit)? = null, pocetSady: Int = 0,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var soubor by remember(v) { mutableStateOf<File?>(null) }
    var chyba by remember(v) { mutableStateOf(false) }
    var ukladam by remember(v) { mutableStateOf(false) }
    LaunchedEffect(v) {
        val f = withContext(Dispatchers.IO) { stahniVystupPc(ctx, vm.klientPc(), v) }
        if (f == null) chyba = true else soubor = f
    }
    Dialog(onDismissRequest = onZavrit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Surface1).systemBarsPadding().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (poradi != null) {
                    IconButton(onClick = { onPredchozi?.invoke() }, enabled = onPredchozi != null) {
                        Icon(Icons.Default.ChevronLeft, t("Předchozí"), tint = if (onPredchozi != null) TextHi else TextLow)
                    }
                    Text(poradi, style = MaterialTheme.typography.labelLarge, color = TextMid)
                    IconButton(onClick = { onDalsi?.invoke() }, enabled = onDalsi != null) {
                        Icon(Icons.Default.ChevronRight, t("Další"), tint = if (onDalsi != null) TextHi else TextLow)
                    }
                }
                Text(v.soubor, style = MaterialTheme.typography.bodyMedium, color = TextHi, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = onZavrit) { Icon(Icons.Default.Close, t("Zavřít"), tint = TextMid) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val f = soubor
                when {
                    chyba -> Text(t("Soubor se z počítače nepodařilo stáhnout."), color = TextMid)
                    f == null -> CircularProgressIndicator()
                    v.druh == "video" -> VideoPlayer(f, Modifier.fillMaxSize())
                    v.druh == "obrazek" -> {
                        val obr by produceState<ImageBitmap?>(null, f) {
                            value = withContext(Dispatchers.IO) {
                                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                BitmapFactory.decodeFile(f.path, o)
                                var vzorek = 1
                                while (maxOf(o.outWidth, o.outHeight) / (vzorek * 2) >= 2048) vzorek *= 2
                                BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = vzorek })?.asImageBitmap()
                            }
                        }
                        obr?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                            ?: CircularProgressIndicator()
                    }

                    v.druh == "3d" -> Model3dPrehlizec(f, Modifier.fillMaxSize())

                    v.druh == "zvuk" -> AudioPrehravac(f, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    else -> Icon(ikonaDruhu(v.druh), null, Modifier.size(64.dp), TextLow)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlineButton(
                    if (ukladam) t("Ukládám…") else t("Uložit do telefonu"),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val f = soubor ?: return@OutlineButton
                        if (ukladam) return@OutlineButton
                        ukladam = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                val jmeno = "H3_pc_" + v.soubor
                                when (v.druh) {
                                    "obrazek" -> MediaSaver.saveImageToGallery(ctx, f, jmeno)
                                    "zvuk" -> MediaSaver.saveAudioToGallery(ctx, f, jmeno)
                                    "3d" -> MediaSaver.save3dToDownloads(ctx, f, jmeno)
                                    else -> MediaSaver.saveToGallery(ctx, f, jmeno)
                                }
                            }
                            ukladam = false
                            android.widget.Toast.makeText(ctx, if (ok) t("Uloženo v telefonu") else t("Uložení se nepovedlo"),
                                android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                )
                if (onSmazat != null) OutlineButton(t("Smazat z počítače"), modifier = Modifier.weight(1f), color = Danger,
                    onClick = onSmazat)
            }

            val f = soubor
            if (f != null && (v.druh == "obrazek" || v.druh == "video")) {
                val vysledek = remember(f) { cz.promptlab.h3video.data.vystupPcJakoVysledek(f) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (v.druh == "obrazek") {
                        OutlineButton(t("Upravit"), modifier = Modifier.weight(1f), onClick = { vm.posliDoUpravy(vysledek); onZavrit() })
                        OutlineButton(t("Zvětšit"), modifier = Modifier.weight(1f), onClick = { vm.posliDoZvetseni(vysledek); onZavrit() })
                        OutlineButton(t("Do videa"), modifier = Modifier.weight(1f), onClick = { vm.posliDoRozhybani(vysledek); onZavrit() })
                    } else {
                        OutlineButton(t("Upravit video"), modifier = Modifier.weight(1f), onClick = { vm.posliVideoDoUpravy(vysledek); onZavrit() })
                        OutlineButton(t("Zvětšit video"), modifier = Modifier.weight(1f), onClick = { vm.posliVideoDoZvetseni(vysledek); onZavrit() })
                    }
                }
            }
            if (onSmazatSadu != null && poradi != null) {
                TextButton(onClick = onSmazatSadu, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(t("Smazat celou sadu (%d)").format(pocetSady), color = Danger)
                }
            }
        }
    }
}
