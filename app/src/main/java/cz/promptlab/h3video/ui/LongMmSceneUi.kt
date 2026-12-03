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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.LongMmPomer
import cz.promptlab.h3video.data.LongMmPozornost
import cz.promptlab.h3video.data.LongMmRezim
import cz.promptlab.h3video.data.LongMmRozliseni
import cz.promptlab.h3video.data.LongMmScene
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.util.jakoBitmap

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LongMmSection(vm: MainViewModel) {
    val scene by vm.longMm.collectAsStateWithLifecycle()
    val latenty by vm.longMmLatenty.collectAsStateWithLifecycle()
    val latentChyba by vm.longMmLatentChyba.collectAsStateWithLifecycle()
    val predchozi by vm.longMmPredchozi.collectAsStateWithLifecycle()
    val sceny by vm.longMmSceny.collectAsStateWithLifecycle()
    val delky by vm.longMmDelky.collectAsStateWithLifecycle()
    val zahozene by vm.longMmZahozene.collectAsStateWithLifecycle()
    val stavPrepisu by vm.rewriteState.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prepisujeSe = (stavPrepisu as? MainViewModel.RewriteState.Busy)?.druh ==
        MainViewModel.PraceNaPromptu.VYLEPSENI

    LaunchedEffect(scene.rezim, predchozi.size, latenty.size, scene.nazev) {

        vm.loadLongMmLatenty()
        if (scene.rezim == LongMmRezim.NAVAZANI) vm.predvyberLongMmZdroj()
    }

    SectionCard(title = t("Co udělat"), subtitle = scene.rezim.popis) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PillRow(
            items = LongMmRezim.entries.toList(),
            selected = scene.rezim,
            label = { it.title },
            onSelect = { vm.setLongMmRezim(it) },
        )

        if (vm.longMmLzeZahodit) OutlineButton(
            text = t("Zahodit poslední záběr a zkusit ho znovu"),
            modifier = Modifier.fillMaxWidth(),
            onClick = { vm.zahodPosledniLongMmZaber() },
        )
        val zahozenoTady = zahozene.count { it.startsWith(vm.longMmNazevSouboru() + "_") }
        if (zahozenoTady > 0) {
            Text(
                t("Zahozeno: %d").format(zahozenoTady),
                style = MaterialTheme.typography.bodySmall, color = Amber,
            )
            OutlineButton(
                text = t("Vrátit zahozené zpět"),
                modifier = Modifier.fillMaxWidth(),
                onClick = { vm.vratZahozeneLongMm() },
            )
        }
      }
    }

    SectionCard(title = t("Model")) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val modely = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.LONGMM,
                cz.promptlab.h3video.data.LongMmModel.entries.toList()) { it.name }
            if (modely.size > 1) PillRow(
                items = modely,
                selected = scene.model,
                label = { it.title },
                onSelect = { vm.setLongMmModel(it) },
            )
            LabeledSlider(
                label = t("Kroky"),
                value = "${scene.kroky}",
                position = scene.kroky.toFloat(),
                range = LongMmScene.MIN_KROKU.toFloat()..LongMmScene.MAX_KROKU.toFloat(),
                onChange = { vm.setLongMmKroky(Math.round(it)) },
            )

            if (scene.model.dvojiPruchod) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    t("Dva průchody"),
                    style = MaterialTheme.typography.labelMedium, color = TextLow,
                )
                Spacer(Modifier.width(12.dp))
                PillRow(
                    items = listOf(false, true),
                    selected = scene.dvaPruchody,
                    label = { if (it) t("Zapnuto") else t("Vypnuto") },
                    onSelect = { vm.setLongMmDvaPruchody(it) },
                )
            }

            LabeledSlider(
                label = t("Ostrost detailů"),
                value = if (scene.ostrost == 0f) t("vyp") else "%+.2f".format(scene.ostrost),
                position = scene.ostrost,
                range = -0.5f..0.5f,
                onChange = { vm.setLongMmOstrost(Math.round(it * 20f) / 20f) },
            )

            LabeledSlider(
                label = t("Síla LoRA"),
                value = if (scene.silaLory <= 0f) t("bez") else "%.2f".format(scene.silaLory),
                position = scene.silaLory,
                range = 0f..1.2f,
                onChange = { vm.setLongMmLoraSila(Math.round(it * 20f) / 20f) },
            )
        }
    }

    if (scene.rezim == LongMmRezim.NAVAZANI) {

        SectionCard(
            title = t("Na kterou scénu se navazuje"),
            subtitle = t("Naváže se na její poslední hotový záběr"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (sceny.isEmpty()) {
                    Text(
                        latentChyba ?: t("Na serveru zatím žádná scéna není. Začni prvním záběrem."),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latentChyba != null) MaterialTheme.colorScheme.error else TextLow,
                    )
                } else {
                    Dropdown(
                        label = t("Scéna"),
                        items = sceny,
                        selected = sceny.firstOrNull { it == scene.nazev.trim() } ?: sceny.first(),
                        render = { it },
                        onSelect = { vm.vyberLongMmScenu(it) },
                    )
                }

                val zaber = vm.longMmZaberSceny(scene.nazev.trim())
                val zTelefonu = scene.zdroj?.name?.startsWith("longmm_zdroj") == true
                Text(
                    when {
                        zTelefonu -> t("Naváže se na video z telefonu: %s").format(scene.zdroj?.name.orEmpty())
                        zaber != null -> t("Naváže se na záběr z %s · %s")
                            .format(cas(zaber.createdAt), delkaText(delky[zaber.id] ?: zaber.seconds))
                        else -> t("K téhle scéně nemám v galerii žádný záběr — vyber video z telefonu.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (zaber == null && !zTelefonu) Amber else TextLow,
                )
                ZdrojVideoRadek(vm, scene, zTelefonu)
                OutlineButton(
                    text = t("Načíst znovu ze serveru"),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.loadLongMmLatenty() },
                )
            }
        }

        SectionCard(
            title = t("Držet podobu z fotek"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = listOf(false, true),
                    selected = scene.referenceVNavazani,
                    label = { if (it) t("Zapnuto") else t("Vypnuto") },
                    onSelect = { vm.setLongMmReferenceVNavazani(it) },
                )

                if (scene.referenceVNavazani) androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    scene.reference.forEachIndexed { i, ref ->
                        RefDlazdicka(
                            thumb = ref.nahled.jakoBitmap(),
                            onPick = { uri -> vm.pickLongMmRef(i, uri) },
                            onRemove = { vm.removeLongMmRef(i) },
                        )
                    }
                    if (scene.reference.size < LongMmScene.MAX_REFERENCI) {
                        RefPridat(LongMmScene.MAX_REFERENCI - scene.reference.size) { uris ->
                            vm.pickLongMmRefs(uris)
                        }
                    }
                }
            }
        }
    } else {
        SectionCard(
            title = t("Podoba"),
            subtitle = t("Fotky, podle kterých model drží postavy a místo (nepovinné)"),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    scene.reference.forEachIndexed { i, ref ->
                        RefDlazdicka(
                            thumb = ref.nahled.jakoBitmap(),
                            onPick = { uri -> vm.pickLongMmRef(i, uri) },
                            onRemove = { vm.removeLongMmRef(i) },
                        )
                    }
                    if (scene.reference.size < LongMmScene.MAX_REFERENCI) {
                        RefPridat(LongMmScene.MAX_REFERENCI - scene.reference.size) { uris ->
                            vm.pickLongMmRefs(uris)
                        }
                    }
                }

                if (scene.reference.isNotEmpty()) {
                    Text(
                        t("Posílat je i do navazujících záběrů"),
                        style = MaterialTheme.typography.labelMedium, color = TextLow,
                    )
                    PillRow(
                        items = listOf(false, true),
                        selected = scene.referenceVNavazani,
                        label = { if (it) t("Zapnuto") else t("Vypnuto") },
                        onSelect = { vm.setLongMmReferenceVNavazani(it) },
                    )
                }
            }
        }

        SectionCard(title = t("Realističtější podání")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = listOf(false, true),
                    selected = scene.realismus,
                    label = { if (it) t("Zapnuto") else t("Vypnuto") },
                    onSelect = { vm.setLongMmRealismus(it) },
                )
                if (scene.realismus) SilaLory(
                    hodnota = scene.realismusSila,
                    onZmena = { vm.setLongMmRealismusSila(it) },
                )
            }
        }

        SectionCard(title = t("Detaily")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = listOf(false, true),
                    selected = scene.detaily,
                    label = { if (it) t("Zapnuto") else t("Vypnuto") },
                    onSelect = { vm.setLongMmDetaily(it) },
                )
                if (scene.detaily) SilaLory(
                    hodnota = scene.detailySila,
                    rozsah = cz.promptlab.h3video.comfy.DetailyLora.MIN..cz.promptlab.h3video.comfy.DetailyLora.MAX,
                    onZmena = { vm.setLongMmDetailySila(it) },
                )
            }
        }

        SectionCard(title = t("Plátno"), subtitle = t("Pro celý řetěz se volí jen teď")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillRow(
                    items = LongMmRozliseni.entries.toList(),
                    selected = scene.rozliseni,
                    label = { it.title },
                    onSelect = { vm.setLongMmRozliseni(it) },
                )
                PillRow(
                    items = LongMmPomer.entries.toList(),
                    selected = scene.pomer,
                    label = { it.title },
                    onSelect = { vm.setLongMmPomer(it) },
                )
            }
        }
    }

    SectionCard(
        title = t("Co se má dít"),
        subtitle = if (scene.rezim == LongMmRezim.PRVNI) t("Popis prvního záběru")
        else t("Popis toho, co se stane dál"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DarkTextField(
                value = scene.prompt,
                onValueChange = { vm.setLongMmPrompt(it) },
                placeholder = if (scene.rezim == LongMmRezim.PRVNI)
                    t("Muž z <Picture 1> stojí u okna a otočí se do místnosti.")
                else t("Přejde ke stolu a posadí se."),
                minHeight = 110.dp,
                onClear = { vm.setLongMmPrompt("") },
            )

            PrekladPromptu(vm, MainViewModel.PromptPole.LONGMM, vylepseni = {
                OutlineButton(
                    text = if (prepisujeSe) t("Přepisuji…") else t("✨ Vylepšit (MiniMax)"),
                    color = Cyan,
                ) { if (!prepisujeSe) vm.vylepsiLongMmPrompt() }
            })
            PrubehPrepisu(vm)
        }
    }

    SectionCard(title = t("Podkresová hudba")) {
        PillRow(
            items = listOf(false, true),
            selected = scene.hudba,
            label = { if (it) t("Zapnuto") else t("Vypnuto") },
            onSelect = { vm.setLongMmHudba(it) },
        )
    }

    SectionCard(title = t("Délka záběru")) {
        LabeledSlider(
            label = t("Sekundy"),
            value = "%d s".format(scene.sekundy),
            position = scene.sekundy.toFloat(),
            range = LongMmScene.MIN_S.toFloat()..LongMmScene.MAX_S.toFloat(),
            onChange = { vm.setLongMmSekundy(Math.round(it)) },
        )
    }

    if (scene.rezim == LongMmRezim.PRVNI) SectionCard(
        title = t("Název scény"),
        subtitle = t("Podle něj se pak navazuje a číslují se latenty"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DarkTextField(
                value = scene.nazev,
                onValueChange = { vm.setLongMmNazev(it) },
                placeholder = t("kuchyne"),
                minHeight = 56.dp,
                onClear = { vm.setLongMmNazev("") },
            )

            OutlineButton(
                text = t("Začít nový řetěz"),
                modifier = Modifier.fillMaxWidth(),
            ) { vm.resetLongMm() }
        }
    }
}

private fun cas(millis: Long): String =
    java.text.SimpleDateFormat("d. M. HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(millis))

private fun delkaText(sekundy: Float): String =
    if (sekundy > 0f) "%.0f s".format(sekundy) else "?"

private fun popisekZaberu(
    item: cz.promptlab.h3video.data.VideoItem,
    zmerena: Float?,
): String {
    val kdy = java.text.SimpleDateFormat("d. M. HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(item.createdAt))

    val sekundy = zmerena ?: item.seconds
    val delka = if (sekundy > 0f) " · %.0f s".format(sekundy) else ""
    return kdy + delka
}

@Composable
private fun ZdrojVideoRadek(
    vm: MainViewModel,
    scene: cz.promptlab.h3video.data.LongMmScene,
    zTelefonu: Boolean,
) {
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> vm.pickLongMmZdroj(uri) }
    val videoOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            .clickable { pick.launch(videoOnly) }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Movie, null, Modifier.size(22.dp), if (zTelefonu) Cyan else TextMid)
        Spacer(Modifier.width(12.dp))
        Text(
            if (zTelefonu) scene.zdroj?.name.orEmpty() else t("Vybrat video z telefonu"),
            style = MaterialTheme.typography.bodyMedium,
            color = if (zTelefonu) TextMid else TextLow,
            modifier = Modifier.weight(1f),
        )
        if (zTelefonu) {
            Icon(
                Icons.Default.Close, t("Odebrat"),
                Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { vm.clearLongMmZdroj() },
                TextMid
            )
        }
    }
}

@Composable
internal fun RefPridat(zbyva: Int, onPick: (List<android.net.Uri>) -> Unit) {
    val vice = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberViceMedii(maxOf(2, zbyva))
    ) { uris -> if (uris.isNotEmpty()) onPick(uris.take(zbyva)) }
    val jedna = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> if (uri != null) onPick(listOf(uri)) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    Box(
        Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            .clickable { if (zbyva >= 2) vice.launch(imageOnly) else jedna.launch(imageOnly) }
    ) {
        Icon(
            Icons.Default.AddPhotoAlternate, null,
            Modifier.align(Alignment.Center).size(22.dp), TextMid
        )
    }
}

@Composable
internal fun RefDlazdicka(
    thumb: android.graphics.Bitmap?,
    onPick: ((android.net.Uri?) -> Unit)?,
    onRemove: () -> Unit,
) {
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> onPick?.invoke(uri) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Box(
        Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            .then(if (onPick != null) Modifier.clickable { pick.launch(imageOnly) } else Modifier)
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().aspectRatio(1f),
            )
            KrizekOdebrat(onClick = { onRemove() }, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(3.dp), velikost = 20.dp, ikona = 12.dp, tvar = RoundedCornerShape(6.dp), pozadi = Color.Black.copy(alpha = .55f), barva = TextMid, roh = Alignment.TopEnd)
        } else {
            Icon(
                Icons.Default.AddPhotoAlternate, null,
                Modifier.align(Alignment.Center).size(22.dp), TextMid
            )
        }
    }
}
