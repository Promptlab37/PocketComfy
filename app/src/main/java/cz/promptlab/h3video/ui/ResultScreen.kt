package cz.promptlab.h3video.ui

import cz.promptlab.h3video.data.t

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.data.KontrolaVidea
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Ink
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.naServeru

@Composable
fun ResultScreen(
    item: VideoItem,
    onClose: () -> Unit,
    onAgain: () -> Unit,
    onSave: () -> Unit = {},
    saving: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    onRename: ((String) -> Unit)? = null,

    onUpscale: (() -> Unit)? = null,

    onEdit: (() -> Unit)? = null,

    onExtend: (() -> Unit)? = null,

    onInpaint: (() -> Unit)? = null,

    onAnimate: (() -> Unit)? = null,

    onStoryboard: (() -> Unit)? = null,

    onUpscaleVideo: (() -> Unit)? = null,

    onSmoothVideo: (() -> Unit)? = null,

    onEditVideo: (() -> Unit)? = null,

    onExtendVideo: (() -> Unit)? = null,

    onAddMusic: ((styl: String, podReciDb: Int) -> Unit)? = null,

    hudbaPodReci: Int = cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_VYCHOZI,

    onSharpen: (() -> Unit)? = null,

    regenJde: Boolean = false,

    ruchyJde: Boolean = false,

    verze: List<VideoItem> = emptyList(),
    onVyberVerze: ((VideoItem) -> Unit)? = null,

    hudbaStyl: String = item.hudbaStyl,

    onActionCut: (() -> Unit)? = null,

    onSubtitles: ((styl: String) -> Unit)? = null,

    onVse: ((Set<String>, String, Int, String, String) -> Unit)? = null,

    titulkyCasy: TitulkyCasyUi? = null,

    onMusicToDance: (() -> Unit)? = null,

    onDiscard: (() -> Unit)? = null,

    warnings: List<String> = emptyList(),

    pouziteZadani: String? = null,

    naServeru: Boolean = false,
    stahovani: cz.promptlab.h3video.engine.RucniStahovani.Stav? = null,
    onStahnout: () -> Unit = {},

    onRedo: ((prepsat: Boolean) -> Boolean)? = null,

    onSameSeed: ((prepsat: Boolean) -> Boolean)? = null,

    nactiPuvod: (suspend () -> cz.promptlab.h3video.data.PuvodVysledku.Puvod?)? = null,

    zadaniKarty: String? = null,

    nactiKontrolu: (suspend (znovu: Boolean) -> cz.promptlab.h3video.data.KontrolaVidea.Stav)? = null,
) {
    val ctx = LocalContext.current
    val saved = item.inGallery
    var rename by remember(item.id) { mutableStateOf(false) }
    var prepsatDotaz by remember(item.id) { mutableStateOf(false) }

    var dotazSpusti by remember(item.id) { mutableStateOf(false) }
    val potvrdit = if (dotazSpusti) onSameSeed else onRedo
    if (prepsatDotaz && potvrdit != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { prepsatDotaz = false },
        title = { Text(t("Přepsat rozpracované zadání?")) },
        text = { Text(t("V kartě máš rozepsané jiné zadání. Nahradí ho zadání tohoto výsledku.")) },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { prepsatDotaz = false; potvrdit(true) }) { Text(t("Přepsat")) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { prepsatDotaz = false }) { Text(t("Zrušit")) } },
    )

    var poziceMs by remember(item.id) { androidx.compose.runtime.mutableLongStateOf(-1L) }

    var skok by remember(item.id) { mutableStateOf<SkokVidea?>(null) }
    val storagePermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onSave() }
    if (rename && onRename != null) RenameResultDialog(item, { rename = false }, {
        onRename(it); rename = false
    })

    Box(Modifier.fillMaxSize().background(Ink)) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(26.dp))
        Icon(Icons.Default.CheckCircle, null, Modifier.size(40.dp), Ok)
        NodeWarnings(warnings)
        Spacer(Modifier.height(10.dp))
        Text(
            when {
                item.isImage -> t("Obrázek je hotový")
                item.isAudio -> t("Skladba je hotová")
                item.isModel3d -> t("3D model je hotový")
                else -> t("Video je hotové")
            },
            style = MaterialTheme.typography.headlineSmall, color = TextHi
        )
        Text(

            (if (item.isModel3d) {
                val f = item.fileName.substringAfterLast('.', "glb").uppercase()
                val mb = (if (naServeru) item.serverBytes else item.file(ctx).length()) / (1024.0 * 1024.0)
                "%s · %.1f MB".format(f, mb)
            } else if (item.seconds > 0f) "%.1f s · %s".format(item.seconds, item.resolution)
            else item.resolution) +
                if (item.tookSeconds > 0)
                    t(" · hotovo za ") +
                        cz.promptlab.h3video.engine.GenerationService.formatEta(item.tookSeconds)
                else "",
            style = MaterialTheme.typography.bodySmall, color = TextLow
        )

        Text(
            buildString {
                val m = runCatching { cz.promptlab.h3video.data.Mode.valueOf(item.mode) }.getOrNull()
                if (m != null) append(m.title).append(" · ")
                else if (item.twoImages) append(t("2 reference · "))
                append("seed ${item.seed}")
            },
            style = MaterialTheme.typography.bodySmall, color = TextLow,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                    val text = if (item.prompt.isNotBlank())
                        "${item.prompt}\nseed: ${item.seed}" else "${item.seed}"
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("PocketComfy", text))

                    if (android.os.Build.VERSION.SDK_INT < 33) {
                        Toast.makeText(ctx, t("Zkopírováno"), Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        if (!pouziteZadani.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            PouziteZadani(pouziteZadani, item.prompt)
        }

        Spacer(Modifier.height(18.dp))
        if (onRename != null || onFavorite != null) Row(
            Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.TextButton(onClick = { rename = true },
                enabled = onRename != null, modifier = Modifier.weight(1f)) {
                Text(item.title.ifBlank { t("Pojmenovat výstup") }, color = Cyan)
            }
            if (onFavorite != null) FavoriteButton(item, onFavorite)
        }
        if (naServeru) {
            NaServeruKarta(item, stahovani, onStahnout)
        } else

        if (item.isImage) {

            var bmp by remember(item.id) { mutableStateOf<android.graphics.Bitmap?>(null) }
            LaunchedEffect(item.id) {
                bmp = withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val cesta = item.file(ctx).absolutePath
                        val hranice = android.graphics.BitmapFactory.Options()
                            .apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(cesta, hranice)
                        var vzorek = 1

                        while (maxOf(hranice.outWidth, hranice.outHeight) / vzorek > 4096) vzorek *= 2
                        val opts = android.graphics.BitmapFactory.Options()
                            .apply { inSampleSize = vzorek }
                        android.graphics.BitmapFactory.decodeFile(cesta, opts)?.let { b ->
                            if (b.byteCount < 90_000_000) b
                            else {
                                val k = kotlin.math.sqrt(90_000_000.0 / b.byteCount)
                                android.graphics.Bitmap.createScaledBitmap(b, (b.width * k).toInt(), (b.height * k).toInt(), true)
                                    .also { if (it != b) b.recycle() }
                            }
                        }
                    }.getOrNull()
                }
            }
            var naCelou by remember(item.id) { mutableStateOf(false) }
            bmp?.let {
                androidx.compose.foundation.Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = t("Upravený obrázek – klepnutím zvětšíš"),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { naCelou = true },
                )
                if (naCelou) ZoomovaciObrazek(it) { naCelou = false }
            }
        } else if (item.isModel3d) {

            Model3dPrehlizec(item.file(ctx))
        } else if (item.isAudio) {

            AudioPrehravac(item.file(ctx))
        } else {
            VideoPlayer(item.file(ctx), Modifier.fillMaxWidth(), onPozice = { poziceMs = it }, skok = skok)
        }

        Spacer(Modifier.height(18.dp))

        val konf = androidx.compose.ui.platform.LocalConfiguration.current
        val podSebe = konf.fontScale > 1.15f || konf.screenWidthDp < 360
        val ulozit: @Composable (Modifier) -> Unit = { mod ->
            OutlineButton(
                when {
                    saving -> t("Ukládám…")

                    item.isModel3d && saved -> t("Uloženo do Stažených")
                    item.isModel3d -> t("Uložit .%s do Stažených")
                        .format(item.fileName.substringAfterLast('.', "glb").uppercase())
                    saved -> t("V galerii telefonu")
                    else -> t("Uložit do galerie")
                },
                modifier = mod,
                enabled = !saving && !saved,
                color = if (saved) Ok else TextMid,
                icon = {
                    Icon(
                        Icons.Default.Download, null, Modifier.size(18.dp),
                        if (saved) Ok else TextMid
                    )
                }
            ) {
                if (android.os.Build.VERSION.SDK_INT < 29 &&
                    androidx.core.content.ContextCompat.checkSelfPermission(ctx,
                        android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else onSave()
            }
        }
        val sdilet: @Composable (Modifier) -> Unit = { mod ->
            OutlineButton(
                t("Sdílet"),
                modifier = mod,
                icon = { Icon(Icons.Default.Share, null, Modifier.size(18.dp), TextMid) }
            ) {
                val intent = cz.promptlab.h3video.util.MediaSaver.shareIntent(ctx, item.file(ctx))
                ctx.startActivity(
                    Intent.createChooser(
                        intent,
                        when {
                            item.isAudio -> t("Sdílet skladbu")
                            item.isImage -> t("Sdílet obrázek")
                            item.isModel3d -> t("Sdílet 3D model")
                            else -> t("Sdílet video")
                        }
                    )
                )
            }
        }

        if (naServeru) Unit
        else if (podSebe) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ulozit(Modifier.fillMaxWidth())
                sdilet(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ulozit(Modifier.weight(1f).fillMaxHeight())
                sdilet(Modifier.weight(1f).fillMaxHeight())
            }
        }

        if (nactiKontrolu != null && item.isVideoFile) {
            Spacer(Modifier.height(16.dp))
            KontrolaKvality(item, nactiKontrolu, onSkok = if (naServeru) null else { s -> skok = SkokVidea((s * 1000).toLong()) })
        }

        Spacer(Modifier.height(16.dp))
        SkladaciSekce(t("Jak to vzniklo"), "seed ${item.seed}", "result-${item.id}") {
            JakToVzniklo(item, pouziteZadani, nactiPuvod, zadaniKarty,
                onSameSeed?.let { f -> { if (!f(false)) { dotazSpusti = true; prepsatDotaz = true } } })
            Spacer(Modifier.height(10.dp))
            SectionCard(title = t("Původní zadání")) {
                if (item.prompt.isNotBlank()) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(item.prompt, style = MaterialTheme.typography.bodyMedium, color = TextHi)
                    }
                    androidx.compose.material3.TextButton(onClick = { copyResultText(ctx, item.prompt) }) {
                        Text(t("Kopírovat zadání"), color = Cyan)
                    }
                } else Text(t("Bez textového zadání"), color = TextMid)
                androidx.compose.material3.TextButton(onClick = { copyResultText(ctx, item.seed.toString()) }) {
                    Text(t("Kopírovat seed") + " · ${item.seed}", color = Cyan)
                }
                Text(item.fileName, style = MaterialTheme.typography.bodySmall, color = TextLow)
            }
        }

        val videoAkce = listOfNotNull(
            onUpscaleVideo?.let { t("Zvětšit video") to it },
            onSmoothVideo?.let { t("Zplynulit") to it },
            onEditVideo?.let { t("Upravit video") to it },
            onExtendVideo?.let { t("Prodloužit") to it },
        )
        if (!naServeru && item.isVideoFile && videoAkce.isNotEmpty()) AkceRada(t("Pokračuj s videem"), videoAkce)

        val hudbaAkce = listOfNotNull(
            onMusicToDance?.let { t("Tanec na hudbu") to it },
        )
        if (!naServeru && item.isAudio && hudbaAkce.isNotEmpty()) AkceRada(t("Pokračuj s hudbou"), hudbaAkce)

        if (!naServeru && item.isImage &&
            (onAnimate != null || onEdit != null || onExtend != null || onInpaint != null ||
                onUpscale != null || onStoryboard != null)
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                t("Pokračuj s obrázkem"),
                style = MaterialTheme.typography.labelMedium,
                color = TextLow,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onAnimate != null) {
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    t("Rozhýbat"),
                    modifier = Modifier.fillMaxWidth(),
                    color = Cyan,
                    onClick = onAnimate,
                )
            }
            if (onEdit != null) {
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    t("Upravit obrázek"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onEdit,
                )
            }

            if (onInpaint != null || onExtend != null) {
                Spacer(Modifier.height(8.dp))
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    Modifier.fillMaxWidth(), maxItemsInEachRow = 2,
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onInpaint != null) OutlineButton(
                        t("Domalovat"),
                        modifier = Modifier.weight(1f),
                        onClick = onInpaint,
                    )
                    if (onExtend != null) OutlineButton(
                        t("Rozšířit"),
                        modifier = Modifier.weight(1f),
                        onClick = onExtend,
                    )
                }
            }

            if (onUpscale != null) {
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    t("Zvětšit / doostřit"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onUpscale,
                )
            }

            if (onStoryboard != null) {
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    t("Do Filmu ze storyboardu"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onStoryboard,
                )
            }
        }

        if (verze.size > 1 && onVyberVerze != null) SeznamVerzi(verze, item, onVyberVerze)

        if (onAddMusic != null || ruchyJde || onSharpen != null || regenJde || onActionCut != null || onSubtitles != null) {
            Spacer(Modifier.height(16.dp))
            FilmAkce(item, hudbaStyl, hudbaPodReci, onAddMusic != null, ruchyJde, onSharpen != null, regenJde, onActionCut != null, onSubtitles != null, titulkyCasy,
                if (!naServeru && !item.isImage && !item.isAudio && !item.isModel3d) ({ poziceMs.coerceAtLeast(0L) / 1000.0 }) else null,
                onVse)
        }

        Spacer(Modifier.height(16.dp))
        GradientButton(t("Generovat další"), onClick = onAgain)
        if (onRedo != null) {
            Spacer(Modifier.height(10.dp))
            OutlineButton(
                t("Znovu s úpravou"),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                color = Cyan,
                onClick = { if (!onRedo(false)) { dotazSpusti = false; prepsatDotaz = true } },
            )
        }
        if (onDiscard != null) {
            Spacer(Modifier.height(10.dp))
            OutlineButton(
                t("Zahodit tenhle záběr a zkusit ho znovu"),
                modifier = Modifier.fillMaxWidth(),
                color = Amber,
                onClick = onDiscard,
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlineButton(t("Zavřít"), modifier = Modifier.fillMaxWidth(), onClick = onClose)
        Spacer(Modifier.height(26.dp))
    }

    KrizekOdebrat(onClick = { onClose() }, popis = t("Zavřít"), modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp), velikost = 44.dp, ikona = 24.dp, tvar = RoundedCornerShape(50), pozadi = Surface1.copy(alpha = 0.85f), barva = TextHi, roh = Alignment.TopEnd)
    }
}

fun radaKChybe(message: String): String? {
    val m = message.lowercase()

    val doslaPamet = cz.promptlab.h3video.comfy.ChybyComfy.druh(message) == cz.promptlab.h3video.comfy.ChybyComfy.Druh.PAMET
    if (!doslaPamet) return cz.promptlab.h3video.comfy.ChybyComfy.radaK(message)
        ?.takeUnless { message.startsWith(it) || it in message }
    val uTvaru = "vaedecodeshapetrellis" in m || "trellis" in m

    val uSite = listOf("remeshmesh", "decimatemesh", "unwrapmesh", "meshsmoothnormals", "bake")
        .any { it in m }
    return buildString {
        append(t("Grafické kartě došla paměť."))
        append(' ')
        if (uSite) {
            append(t("Spadlo to při dodělávání sítě — hustý remesh je druhý paměťový vrchol běhu."))
            append(' ')
            append(t("Přepni Kvalitu z Maximální na Plné textury; remesh klesne ze 768 na 512."))
            append(' ')
        } else if (uTvaru) {
            append(t("U 3D modelu spadl převod tvaru na síť — to je paměťový vrchol celého běhu."))
            append(' ')
            append(t("Sniž na kartě Jemnost tvaru na 1024."))
            append(' ')
        }
        append(t("Zavři ostatní aplikace, které používají grafiku (hry, prohlížeč s videem) a zkus to znovu."))
    }
}

@Composable
fun FailureScreen(
    message: String,
    canRetryDownload: Boolean,
    onRetryDownload: () -> Unit,
    onClose: () -> Unit,

    onStahnoutModely: (() -> Unit)? = null,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(60.dp))
        Icon(Icons.Default.ErrorOutline, null, Modifier.size(44.dp), Danger)
        Spacer(Modifier.height(12.dp))
        Text(t("Nepovedlo se"), style = MaterialTheme.typography.headlineSmall, color = TextHi)
        Spacer(Modifier.height(12.dp))

        radaKChybe(message)?.let { rada ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Surface1)
                    .border(1.dp, Amber, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(rada, style = MaterialTheme.typography.bodyMedium, color = Amber)
            }
            Spacer(Modifier.height(12.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Surface1)
                .border(1.dp, Outline1, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMid,
                textAlign = TextAlign.Start
            )
        }
        Spacer(Modifier.height(20.dp))
        if (canRetryDownload) {
            GradientButton(
                t("Zkusit přenos znovu"),
                icon = {
                    Icon(
                        Icons.Default.Refresh, null, Modifier.size(18.dp),
                        androidx.compose.ui.graphics.Color.White
                    )
                },
                onClick = onRetryDownload
            )
            Spacer(Modifier.height(10.dp))
        }
        val chybiModely = androidx.compose.runtime.remember(message) { cz.promptlab.h3video.comfy.ModelyServeru.chybejiciVChybe(message) }
        if (onStahnoutModely != null && chybiModely.isNotEmpty()) {
            Text(
                t("Na počítači chybí: %s").format(chybiModely.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium, color = Amber,
            )
            Spacer(Modifier.height(10.dp))
            GradientButton(t(cz.promptlab.h3video.comfy.ModelyServeru.NABIDKA_CHYBI), onClick = onStahnoutModely)
            Spacer(Modifier.height(10.dp))
        }
        OutlineButton(t("Zpět na zadání"), modifier = Modifier.fillMaxWidth(), color = Cyan, onClick = onClose)
    }
}

@Composable
private fun NodeWarnings(warnings: List<String>) {
    if (warnings.isEmpty()) return
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, Amber.copy(alpha = .45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            t("Co k tomu řekly uzly"),
            style = MaterialTheme.typography.labelMedium,
            color = Amber
        )
        warnings.forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = TextMid)
        }
    }
}

@Composable
internal fun ZoomovaciObrazek(bmp: android.graphics.Bitmap, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {

        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var box by remember { mutableStateOf(IntSize.Zero) }

        fun srovnej(s: Float, o: Offset): Offset = ProhlizecMatika.srovnej(
            o, box.width, box.height, bmp.width, bmp.height, s,
        )

        fun priblizNa(bod: Offset, noveMeritko: Float) {
            val cil = noveMeritko.coerceIn(ProhlizecMatika.MIN, ProhlizecMatika.MAX)
            val posun = ProhlizecMatika.posunPriZvetseni(
                bod, Offset(box.width / 2f, box.height / 2f), offset, scale, cil,
            )
            offset = srovnej(cil, posun)
            scale = cil
            if (cil <= ProhlizecMatika.MIN) offset = Offset.Zero
        }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { box = it }
                .pointerInput(Unit) {
                    detectTapGestures(

                        onTap = { if (scale <= 1f) onClose() },

                        onDoubleTap = { bod ->
                            if (scale > 1f) {
                                scale = 1f; offset = Offset.Zero
                            } else priblizNa(bod, 2.5f)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { stredDoteku, posun, priblizeni, _ ->
                        if (priblizeni != 1f) {
                            val cil = (scale * priblizeni)
                                .coerceIn(ProhlizecMatika.MIN, ProhlizecMatika.MAX)
                            offset = ProhlizecMatika.posunPriZvetseni(
                                stredDoteku, Offset(box.width / 2f, box.height / 2f),
                                offset, scale, cil,
                            )
                            scale = cil
                        }

                        offset =
                            if (scale > ProhlizecMatika.MIN) srovnej(scale, offset + posun)
                            else Offset.Zero
                    }
                }
        ) {
            androidx.compose.foundation.Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = t("Obrázek na celou obrazovku"),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    },
            )

            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 12.dp, end = 12.dp)
                    .size(48.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, t("Zavřít"), Modifier.size(26.dp), Color.White)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AkceRada(nadpis: String, akce: List<Pair<String, () -> Unit>>) {
    Spacer(Modifier.height(16.dp))
    Text(
        nadpis,
        style = MaterialTheme.typography.labelMedium,
        color = TextLow,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        akce.forEachIndexed { i, (popisek, akce) ->
            OutlineButton(popisek, color = if (i == 0) Cyan else TextMid, onClick = akce)
        }
    }
}

@Composable
private fun NaServeruKarta(
    item: VideoItem,
    stav: cz.promptlab.h3video.engine.RucniStahovani.Stav?,
    onStahnout: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Default.CloudQueue, null, Modifier.size(40.dp), Cyan)
        Spacer(Modifier.height(8.dp))
        Text(
            if (item.serverBytes > 0) t("Na serveru · %.0f MB").format(item.serverBytes / (1024.0 * 1024.0))
            else t("Na serveru"),
            style = MaterialTheme.typography.bodyMedium, color = TextHi,
        )
        Spacer(Modifier.height(12.dp))
        val prubeh = stav?.prubeh
        if (prubeh != null) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { prubeh }, modifier = Modifier.fillMaxWidth(), color = Cyan,
            )
            Spacer(Modifier.height(6.dp))
            Text(t("Stahuji… %d %%").format((prubeh * 100).toInt()),
                style = MaterialTheme.typography.bodySmall, color = TextMid)
        } else {
            stav?.chyba?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Danger, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
            }
            if (stav?.chybi != true) OutlineButton(
                t("Stáhnout do telefonu"),
                modifier = Modifier.fillMaxWidth(),
                color = Cyan,
                icon = { Icon(Icons.Default.Download, null, Modifier.size(18.dp), Cyan) },
                onClick = onStahnout,
            )
        }
    }
}

@Composable
private fun FilmAkce(
    item: VideoItem,
    hudbaStyl: String,
    vychoziPodReci: Int,
    hudbaJde: Boolean,
    ruchyJde: Boolean,
    ostreniJde: Boolean,
    regenJde: Boolean,
    akceJde: Boolean,
    titulkyJdou: Boolean,
    titulkyCasy: TitulkyCasyUi? = null,
    poziceS: (() -> Double)? = null,
    onDokoncit: ((Set<String>, String, Int, String, String) -> Unit)?,
) {
    if (onDokoncit == null) return
    val v = cz.promptlab.h3video.data.FilmVerze

    val nabidka = listOfNotNull(
        v.HUDBA.takeIf { hudbaJde }, v.RUCHY.takeIf { ruchyJde }, v.OSTRENI.takeIf { ostreniJde }, v.REGEN.takeIf { regenJde },
        v.AKCE.takeIf { akceJde }, v.TITULKY.takeIf { titulkyJdou },
    )
    if (nabidka.isEmpty()) return
    var vybrane by androidx.compose.runtime.saveable.rememberSaveable(item.id) {
        androidx.compose.runtime.mutableStateOf(listOf<String>())
    }
    var styl by androidx.compose.runtime.saveable.rememberSaveable(item.id) { androidx.compose.runtime.mutableStateOf(hudbaStyl) }
    var podReci by androidx.compose.runtime.saveable.rememberSaveable(item.id) {
        androidx.compose.runtime.mutableIntStateOf(vychoziPodReci)
    }
    var stylTitulku by androidx.compose.runtime.saveable.rememberSaveable(item.id) {
        androidx.compose.runtime.mutableStateOf(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.STYL_VYCHOZI)
    }
    var stylAkce by androidx.compose.runtime.saveable.rememberSaveable(item.id) {
        androidx.compose.runtime.mutableStateOf(cz.promptlab.h3video.comfy.SbPostprodukceBuilder.AKCE_NARAZ)
    }
    var casy by androidx.compose.runtime.saveable.rememberSaveable(item.id) { androidx.compose.runtime.mutableStateOf(false) }

    val jina = v.upravy(item).contains(v.HUDBA)
    fun nazev(k: String) = when (k) {
        v.HUDBA -> if (jina) t("Jiná hudba") else t("Přidat hudbu")
        v.OSTRENI -> t("Doostřit")
        v.REGEN -> t("Regenerovat 2K")
        v.RUCHY -> t("Přidat ruchy")
        v.AKCE -> t("Akční střih")
        else -> t("Titulky")
    }
    val souhrn = if (vybrane.isEmpty()) nabidka.joinToString(" · ") { nazev(it) } else vybrane.joinToString(" → ") { nazev(it) }
    SkladaciSekce(t("Dokončení filmu"), souhrn, "dokonceni-${item.id}") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            nabidka.forEach { k ->
                val je = k in vybrane

                val jineZvetseni = when (k) { v.OSTRENI -> v.REGEN; v.REGEN -> v.OSTRENI; else -> null }
                val prepni = { vybrane = if (je) vybrane - k else nabidka.filter { (it in vybrane && it != jineZvetseni) || it == k } }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable(onClick = prepni),
                    ) {
                        androidx.compose.material3.Checkbox(checked = je, onCheckedChange = { prepni() })
                        Text(nazev(k), color = TextHi, style = MaterialTheme.typography.bodyLarge)
                    }

                    if (je && k == v.HUDBA) HudbaNastaveni(styl, { styl = it }, podReci) { podReci = it }
                    if (je && k == v.AKCE) VyberStyluAkce(stylAkce) { stylAkce = it }
                    if (je && k == v.TITULKY) {
                        VyberStyluTitulku(item, stylTitulku) { stylTitulku = it }
                        if (titulkyCasy != null && titulkyCasy.radky.isNotEmpty()) {
                            if (casy) TitulkyCasyEditor(titulkyCasy, poziceS)
                            else OutlineButton(t("Časy titulků"), modifier = Modifier.fillMaxWidth(), color = TextMid) { casy = true }
                        }
                    }
                }
            }
            val casyChyba = v.TITULKY in vybrane && titulkyCasy != null &&
                cz.promptlab.h3video.data.TitulkyCasy.maChybu(titulkyCasy.problemy)
            GradientButton(
                if (vybrane.size > 1) t("Spustit vše") else t("Spustit"),
                enabled = vybrane.isNotEmpty() && !casyChyba,
            ) {
                onDokoncit(vybrane.toSet(), styl, podReci, stylTitulku, stylAkce)
                vybrane = emptyList()
            }
        }
    }
}

@Composable
private fun SeznamVerzi(verze: List<VideoItem>, vybrana: VideoItem, onVyber: (VideoItem) -> Unit) {
    val nazvy = cz.promptlab.h3video.data.FilmVerze.nazvy(verze)
    Spacer(Modifier.height(16.dp))
    Text(t("Verze"), style = MaterialTheme.typography.labelMedium, color = TextLow, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        verze.forEachIndexed { i, v ->
            val zvolena = v.id == vybrana.id
            val sekundy = if (v.filmSekundy > 0f) v.filmSekundy else v.seconds
            val udaje = listOfNotNull(
                v.resolution.takeIf { it.isNotBlank() },
                if (sekundy > 0f) "%.1f s".format(sekundy) else null,
            ).joinToString(" · ")
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .background(if (zvolena) Cyan.copy(alpha = 0.16f) else Surface1)
                    .border(1.dp, if (zvolena) Cyan else Outline1, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .clickable { onVyber(v) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(nazvy[i], style = MaterialTheme.typography.bodyMedium, color = if (zvolena) TextHi else TextMid)
                if (udaje.isNotBlank()) Text(udaje, style = MaterialTheme.typography.bodySmall, color = TextLow)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun VyberStyluAkce(styl: String, onStyl: (String) -> Unit) {
    val b = cz.promptlab.h3video.comfy.SbPostprodukceBuilder
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(
            b.AKCE_NARAZ to t("Náraz"), b.AKCE_SWIPE_VLEVO to t("Swipe doleva"),
            b.AKCE_SWIPE_VPRAVO to t("Swipe doprava"), b.AKCE_JEMNY to t("Jemný"),
        ).forEach { (k, nazev) ->
            androidx.compose.material3.FilterChip(selected = styl == k, onClick = { onStyl(k) }, label = { Text(nazev) })
        }
    }
}

@Composable
private fun HudbaNastaveni(styl: String, onStyl: (String) -> Unit, podReci: Int, onPodReci: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DarkTextField(
            value = styl,
            onValueChange = onStyl,
            placeholder = cz.promptlab.h3video.comfy.SbHudbaBuilder.STYL_VYCHOZI,
            onClear = { onStyl("") },
            minHeight = 70.dp,
            rostouci = true,
        )
        LabeledSlider(
            label = t("Hudba pod řečí"),
            value = "$podReci dB",
            position = podReci.toFloat(),
            range = cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MIN.toFloat()..
                cz.promptlab.h3video.comfy.SbHudbaBuilder.POD_RECI_MAX.toFloat(),
            onChange = { onPodReci(Math.round(it)) },
        )
    }
}

@Composable
private fun JakToVzniklo(
    item: cz.promptlab.h3video.data.VideoItem,
    pouziteZadani: String?,
    nactiPuvod: (suspend () -> cz.promptlab.h3video.data.PuvodVysledku.Puvod?)?,
    zadaniKarty: String?,
    onSameSeed: (() -> Unit)?,
) {
    val ctx = LocalContext.current
    val pv = cz.promptlab.h3video.data.PuvodVysledku
    var puvod by remember(item.id) { mutableStateOf<cz.promptlab.h3video.data.PuvodVysledku.Puvod?>(null) }
    var nacteno by remember(item.id) { mutableStateOf(nactiPuvod == null) }
    LaunchedEffect(item.id) {
        if (nactiPuvod != null) { puvod = runCatching { nactiPuvod() }.getOrNull(); nacteno = true }
    }

    val p = puvod ?: cz.promptlab.h3video.data.PuvodVysledku.Puvod(emptyList(), emptyList(), item.seed.takeIf { it > 0L }, listOfNotNull(item.prompt.takeIf { it.isNotBlank() }),
        pouziteZadani?.takeIf { it.isNotBlank() }, emptyList())
    SectionCard(title = t("Jak to vzniklo")) {
        @Composable
        fun radek(nazev: String, hodnota: String) {
            Text(nazev, style = MaterialTheme.typography.labelMedium, color = TextLow)
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(hodnota, style = MaterialTheme.typography.bodyMedium, color = TextHi)
            }
            Spacer(Modifier.height(6.dp))
        }
        if (!nacteno) Text(t("Načítám…"), style = MaterialTheme.typography.bodySmall, color = TextLow)
        else if (puvod == null && nactiPuvod != null) Text(
            t("Podrobnosti už počítač nepamatuje (po restartu ComfyUI). Ukazuji, co si pamatuje appka."),
            style = MaterialTheme.typography.bodySmall, color = TextMid,
        )
        if (p.modely.isNotEmpty()) radek(t("Model"), p.modely.joinToString("\n"))
        if (p.lory.isNotEmpty()) radek("LoRA", p.lory.joinToString("\n"))
        p.seed?.let { radek("Seed", it.toString()) }
        p.vysledneZadani?.let { radek(t("Výsledné zadání (po vylepšovači)").takeIf { _ -> p.vylepsene != null } ?: t("Zadání, se kterým se generovalo"), it) }
        if (p.reference.isNotEmpty()) radek(t("Reference"), p.reference.joinToString("\n"))
        androidx.compose.material3.TextButton(onClick = { copyResultText(ctx, pv.text(p)) }) {
            Text(t("Kopírovat"), color = Cyan)
        }
        if (onSameSeed != null) {
            if (zadaniKarty != null && pv.zadaniZmeneno(item.prompt, zadaniKarty)) Text(
                t("Zadání v kartě se od té doby změnilo. Tlačítko pustí původní zadání tohoto výsledku."),
                style = MaterialTheme.typography.bodySmall, color = Amber,
            )
            Spacer(Modifier.height(6.dp))
            OutlineButton(
                t("Znovu se stejným seedem"),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                color = Cyan,
                onClick = onSameSeed,
            )
        }
    }
}

@Composable
private fun KontrolaKvality(
    item: cz.promptlab.h3video.data.VideoItem,
    nacti: suspend (znovu: Boolean) -> KontrolaVidea.Stav,
    onSkok: ((Double) -> Unit)?,
) {
    val kv = cz.promptlab.h3video.data.KontrolaVidea
    var stav by remember(item.id) { mutableStateOf<KontrolaVidea.Stav>(KontrolaVidea.Stav.Meri) }
    var mereni by remember(item.id) { androidx.compose.runtime.mutableIntStateOf(0) }
    var rozbaleno by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(item.id, mereni) {
        var znovu = mereni > 0

        repeat(800) {
            val s = runCatching { nacti(znovu) }.getOrDefault(KontrolaVidea.Stav.Neumi)
            znovu = false
            stav = s
            if (s != KontrolaVidea.Stav.Meri) return@LaunchedEffect
            kotlinx.coroutines.delay(3000)
        }
    }
    if (stav == KontrolaVidea.Stav.Neumi) return
    val hotovo = stav as? KontrolaVidea.Stav.Hotovo
    val barva = when (hotovo?.vysledek?.uroven) {
        KontrolaVidea.Uroven.CHYBA -> Danger
        KontrolaVidea.Uroven.UPOZORNENI -> Amber
        KontrolaVidea.Uroven.OK, KontrolaVidea.Uroven.INFO -> Ok
        null -> if (stav is KontrolaVidea.Stav.Chyba) Danger else TextLow
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(14.dp)),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = stav != KontrolaVidea.Stav.Meri) { rozbaleno = !rozbaleno }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(barva))
            Spacer(Modifier.size(10.dp))
            Text(kv.stitek(stav), style = MaterialTheme.typography.bodyMedium, color = TextHi, modifier = Modifier.weight(1f))
            if (stav != KontrolaVidea.Stav.Meri) Icon(
                if (rozbaleno) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                if (rozbaleno) t("Sbalit") else t("Rozbalit"), Modifier.size(22.dp), TextMid,
            )
        }
        if (rozbaleno && stav != KontrolaVidea.Stav.Meri) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
            (stav as? KontrolaVidea.Stav.Chyba)?.let {
                Text(it.text, style = MaterialTheme.typography.bodySmall, color = TextMid)
            }
            hotovo?.let { h ->
                val nalezy = kv.serazene(h.vysledek)
                if (nalezy.none { it.uroven == KontrolaVidea.Uroven.CHYBA || it.uroven == KontrolaVidea.Uroven.UPOZORNENI })
                    Text(t("Nic podezřelého."), style = MaterialTheme.typography.bodySmall, color = TextMid)
                nalezy.forEach { n ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.padding(top = 6.dp).size(8.dp).clip(RoundedCornerShape(50)).background(
                                when (n.uroven) {
                                    KontrolaVidea.Uroven.CHYBA -> Danger
                                    KontrolaVidea.Uroven.UPOZORNENI -> Amber
                                    else -> TextLow
                                },
                            ),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(n.popis, style = MaterialTheme.typography.bodySmall, color = TextHi, modifier = Modifier.weight(1f))
                        val cas = n.cas
                        if (cas != null && onSkok != null) androidx.compose.material3.TextButton(
                            onClick = { onSkok(cas) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text(kv.casText(cas), color = Cyan) }
                    }
                }
                if (onSkok != null && nalezy.any { it.cas != null })
                    Text(t("Klepnutím na čas video přeskočí na to místo."), style = MaterialTheme.typography.labelSmall, color = TextLow)
            }
            Text(t("Video měří počítač na procesoru, generování to nebrzdí."), style = MaterialTheme.typography.labelSmall, color = TextLow)
            androidx.compose.material3.TextButton(
                onClick = { stav = KontrolaVidea.Stav.Meri; rozbaleno = false; mereni++ },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(t("Změřit znovu"), color = Cyan) }
        }
    }
}
