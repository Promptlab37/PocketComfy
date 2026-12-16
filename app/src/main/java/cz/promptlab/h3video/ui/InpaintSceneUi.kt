package cz.promptlab.h3video.ui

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import cz.promptlab.h3video.data.InpaintScene
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.InpaintModel
import androidx.compose.foundation.layout.FlowRow
import cz.promptlab.h3video.comfy.InpaintBuilder
import cz.promptlab.h3video.data.InpaintRezim
import cz.promptlab.h3video.data.Smer
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import cz.promptlab.h3video.util.jakoBitmap

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InpaintSection(vm: MainViewModel) {
    val ulozena by vm.inpaint.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshInpaintLoras() }
    val vsechnyLory by vm.inpaintLoras.collectAsStateWithLifecycle()

    val scene = ulozena.ucinna(vsechnyLory)
    val odstranit = scene.rezim == InpaintRezim.ODSTRANIT

    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> vm.pickInpaintImage(uri) }

    var maluje by remember { mutableStateOf(false) }
    val masku = scene.rezim.chceMasku

    SectionCard(title = t("Co udělat")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillRow(
                items = cz.promptlab.h3video.data.inpaintRezimy(scene.model, vsechnyLory),
                selected = scene.rezim,
                label = { it.title },
                onSelect = { vm.setInpaintRezim(it) },
            )
        }
    }

    SectionCard(
        title = if (odstranit) t("Fotka")
        else if (masku) t("Fotka, do které se maluje") else t("Fotka, která se rozšíří"),
        subtitle = if (!masku)
            t("Štětec tady není potřeba — nové místo si graf označí sám. Ťuknutím na fotku vybereš jinou.")
        else if (scene.maskPainted)
            t("Maska je namalovaná — klepnutím na štětec ji předěláš")
        else if (odstranit) t("Vyber fotku a pak prstem začmárej předmět")
        else t("Vyber fotku a pak prstem začmárej místo, které se má přemalovat")
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .plochaFotky(prazdna = scene.source == null)
                .clip(RoundedCornerShape(14.dp))
                .background(Surface2)
                .border(
                    1.dp,
                    if (masku && scene.maskPainted) Ok.copy(alpha = .5f) else Outline1,
                    RoundedCornerShape(14.dp)
                )
                .clickable {
                    if (scene.source == null) pick.launch(imageOnly)
                    else if (masku) maluje = true

                    else pick.launch(imageOnly)
                }
        ) {
            val thumb = scene.thumb.jakoBitmap()
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = t("Fotka k domalování"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (odstranit) RameckyOdstraneni(scene.mask)
                Row(
                    Modifier.align(Alignment.TopEnd).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                    if (masku) Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Surface2)
                            .clickable { maluje = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Brush, t("Malovat masku"),
                            Modifier.size(16.dp),
                            if (scene.maskPainted) Ok else Cyan
                        )
                    }
                    KrizekOdebrat(onClick = { vm.clearInpaintImage() }, popis = t("Odebrat"), modifier = Modifier, velikost = 28.dp, ikona = 16.dp, tvar = RoundedCornerShape(8.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
                }
            } else {
                Icon(
                    Icons.Default.AddPhotoAlternate, t("Vybrat fotku"),
                    Modifier.align(Alignment.Center).size(34.dp), TextMid
                )
            }
        }
    }

    if (!masku) SectionCard(title = t("Kam a o kolik")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Smer.entries.forEach { smer ->
                    val zvoleny = smer in scene.smery
                    OutlineButton(
                        (if (zvoleny) "✓ " else "") + smer.title,
                        color = if (zvoleny) Cyan else TextMid,
                    ) { vm.prepniInpaintSmer(smer) }
                }
            }

            Smer.entries.filter { it in scene.smery }.forEach { smer ->
                LabeledSlider(
                    label = smer.title,
                    value = "%d %%".format(scene.procento(smer)),
                    position = scene.procento(smer).toFloat(),
                    range = InpaintScene.PROCENT_MIN.toFloat()..InpaintBuilder.ROZSIRENI_MAX.toFloat(),
                    onChange = { vm.setInpaintProcent(smer, it.roundToInt()) },
                )
            }
            if (scene.smery.isNotEmpty() && scene.sirka > 0 && scene.vyska > 0) {
                SchemaRozsireni(scene)
            }
        }
    }

    if (scene.rezim.chceZadani) SectionCard(
        title = if (masku) t("Co má na tom místě být")
        else t("Co má na přilepeném místě být (nepovinné)"),

        subtitle = if (!masku)
            t("Můžeš nechat prázdné — model scénu dotáhne podle fotky")
        else if (scene.model == InpaintModel.FILL)
            t("Popiš to jako výsledný obraz, ne jako příkaz")
        else t("Tenhle model poslouchá příkazy — napiš, co se s tím místem má stát")
    ) {
        Column {
            DarkTextField(
                value = scene.prompt,
                onValueChange = { vm.setInpaintPrompt(it) },
                placeholder = if (!masku)
                    t("celá postava, nohy v džínách a botách, dlážděný chodník")
                else if (scene.model == InpaintModel.FILL)
                    t("dřevěná lavička pod stromem, dopolední světlo")
                else t("posaď ho na dřevěnou lavičku pod stromem"),
                minHeight = 100.dp,
                onClear = { vm.setInpaintPrompt("") },
            )

            ZadaniVylepsovac(vm, MainViewModel.PromptPole.DOMALOVAT)
        }
    }

    val lory = vm.inpaintLoraNabidka(scene.model, vsechnyLory)

    val loryRozsireni = vm.inpaintLoraNabidka(InpaintModel.QWEN21, vsechnyLory)

    @Composable
    fun LoraKarta(nabidka: List<String>) = SectionCard(
        title = t("Doplňková LoRA"),
        stav = if (nabidka.isEmpty()) t("Na serveru není žádná LoRA pro tenhle model") else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LoraRozbalovaci(
                popisek = t("LoRA"),
                volby = nabidka.map { LoraVolba(it) },
                vybrana = scene.lora.takeIf { it in nabidka }.orEmpty(),
                onVybrat = { vm.setInpaintLora(it) },
                otevreno = { vm.refreshInpaintLoras() },
            )
            if (scene.lora.isNotBlank() && scene.lora in nabidka) {
                LabeledSlider(
                    label = t("Síla LoRA"),
                    value = "%.2f".format(scene.loraSila),
                    position = scene.loraSila,
                    range = 0.2f..1.4f,
                    onChange = { vm.setInpaintLoraSila((it * 20).roundToInt() / 20f) },
                    note = t("Kolem 0,8–1,0 bývá nejjistější; víc už deformuje okolí."),
                )
            }
        }
    }
    if (!masku) LoraKarta(loryRozsireni)

    if (masku && !odstranit) SkladaciSekce(
        title = t("Nastavení"),
        souhrn = scene.model.title +

            (if (!odstranit && scene.lora in lory) " · LoRA" else "") +
            (if (scene.model == InpaintModel.FILL && scene.sila < 1f)
                t(" · síla %.2f").format(scene.sila) else ""),
        klic = "nastaveni-inpaint",
    ) {
        val modely = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.INPAINT, InpaintModel.entries.toList()) { it.name }
        if (modely.size > 1) SectionCard(
            title = t("Čím domalovat"),
            subtitle = t("Když se výsledek nepovede, zkus jiný model — každý kreslí jinak")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = modely,
                    selected = scene.model,
                    label = { it.title },
                    onSelect = { vm.setInpaintModel(it) },
                )
            }
        }

        if (!odstranit) LoraKarta(lory)

        if (scene.model == InpaintModel.FILL) {
            SectionCard(
                title = t("Síla přemalování"),
                subtitle = t("Kolik z původního místa se smí zahodit")
            ) {
                LabeledSlider(
                    label = t("Síla"),
                    value = "%.2f".format(scene.sila),
                    position = scene.sila,
                    range = 0.3f..1f,
                    onChange = { vm.setInpaintSila((it * 20).roundToInt() / 20f) },
                    note = t("1,00 = pod maskou vzniká všechno znovu. Na dokreslení " +
                        "detailu (ne výměnu obsahu) zkus 0,50–0,70 — tvar a póza zůstanou."),
                )
            }
        }
    }

    if (maluje) {
        val file = scene.source

        var bmp by remember(file?.path) {
            mutableStateOf<android.graphics.Bitmap?>(null)
        }
        LaunchedEffect(file?.path) {
            bmp = withContext(Dispatchers.IO) {
                file?.let {
                    runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
                        .getOrNull()
                }
            }
        }
        bmp?.let { podklad ->
            MaskEditor(
                bitmap = podklad,
                onDone = { vysledek ->
                    vm.ulozInpaintMasku(vysledek)
                    maluje = false
                },
                onClose = { maluje = false },
                titulek = if (odstranit) t("Začmárej předmět, který zmizí")
                else t("Začmárej místo, které se přemaluje"),
                podtitulek = if (odstranit) t("Dvěma prsty přiblížíš na detaily.")
                else t("Maluj s malým přesahem — okraje se prolnou samy. ") +
                    t("Dvěma prsty přiblížíš na detaily."),
                vyzva = if (odstranit) t("Nejdřív začmárej předmět") else t("Nejdřív začmárej místo"),
            )
        }
    }

    Spacer(Modifier.height(2.dp))
}

@Composable
private fun RameckyOdstraneni(maska: java.io.File?) {
    val zmena = maska?.lastModified() ?: 0L
    var ramecky by remember(maska?.path, zmena) {
        mutableStateOf<Pair<androidx.compose.ui.unit.IntSize, List<cz.promptlab.h3video.data.Obdelnik>>?>(null)
    }
    LaunchedEffect(maska?.path, zmena) {
        ramecky = if (maska == null || !maska.exists()) null else withContext(Dispatchers.IO) {
            runCatching {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(maska.absolutePath, o)
                var vzorek = 1
                while (maxOf(o.outWidth, o.outHeight) / (vzorek * 2) >= 512) vzorek *= 2
                val b = android.graphics.BitmapFactory.decodeFile(
                    maska.absolutePath,
                    android.graphics.BitmapFactory.Options().apply { inSampleSize = vzorek },
                ) ?: return@runCatching null
                val w = b.width
                val h = b.height
                val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
                b.recycle()
                androidx.compose.ui.unit.IntSize(w, h) to cz.promptlab.h3video.data.OdstraneniPredmetu.obdelniky(
                    BooleanArray(w * h) { cz.promptlab.h3video.data.OdstraneniPredmetu.zacmarano(px[it]) }, w, h,
                )
            }.getOrNull()
        }
    }
    val (rozmer, seznam) = ramecky ?: return
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val m = minOf(size.width / rozmer.width, size.height / rozmer.height)
        val dx = (size.width - rozmer.width * m) / 2f
        val dy = (size.height - rozmer.height * m) / 2f
        seznam.forEach { r ->
            drawRect(
                color = androidx.compose.ui.graphics.Color(cz.promptlab.h3video.data.OdstraneniPredmetu.CERVENA),
                topLeft = androidx.compose.ui.geometry.Offset(dx + r.x0 * m, dy + r.y0 * m),
                size = androidx.compose.ui.geometry.Size(r.sirka * m, r.vyska * m),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
private fun SchemaRozsireni(scene: InpaintScene) {
    val l = scene.pridano(Smer.VLEVO).toFloat()
    val r = scene.pridano(Smer.VPRAVO).toFloat()
    val tp = scene.pridano(Smer.NAHORU).toFloat()
    val b = scene.pridano(Smer.DOLU).toFloat()
    val fotoW = scene.sirka.toFloat()
    val fotoH = scene.vyska.toFloat()
    val celkW = fotoW * (1f + l + r)
    val celkH = fotoH * (1f + tp + b)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val maxW = maxWidth
        val maxH = 140.dp
        val meritko = minOf(maxW.value / celkW, maxH.value / celkH)
        val w = (celkW * meritko).dp
        val h = (celkH * meritko).dp
        Box(
            Modifier
                .size(w, h)
                .clip(RoundedCornerShape(6.dp))
                .background(TextLow.copy(alpha = .35f))
                .border(1.dp, Outline1, RoundedCornerShape(6.dp))
        ) {
            Box(
                Modifier
                    .offset(x = (fotoW * l * meritko).dp, y = (fotoH * tp * meritko).dp)
                    .size((fotoW * meritko).dp, (fotoH * meritko).dp)
                    .background(Surface2)
            ) {
                scene.thumb.jakoBitmap()?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
