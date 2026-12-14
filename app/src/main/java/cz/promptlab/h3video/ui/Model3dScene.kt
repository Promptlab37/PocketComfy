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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import cz.promptlab.h3video.data.Model3dMotor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.Model3dKvalita
import cz.promptlab.h3video.data.Model3dScene
import cz.promptlab.h3video.data.model3dHints
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.util.jakoBitmap

@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun Model3dSection(vm: MainViewModel) {
    val scene by vm.model3d.collectAsStateWithLifecycle()

    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> vm.pickModel3dImage(uri) }

    SectionCard(
        title = t("Fotka předmětu"),
        subtitle = t("Pozadí odstraní server sám — stačí běžná fotka z telefonu")
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .plochaFotky(prazdna = scene.thumb == null)
                .clip(RoundedCornerShape(14.dp))
                .background(Surface2)
                .border(1.dp, Outline1, RoundedCornerShape(14.dp))
                .clickable { pick.launch(imageOnly) }
        ) {
            val thumb = scene.thumb.jakoBitmap()
            if (thumb != null) {
                Image(
                    bitmap = thumb.asImageBitmap(),
                    contentDescription = t("Fotka předmětu"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                KrizekOdebrat(onClick = { vm.clearModel3dImage() }, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), velikost = 28.dp, ikona = 16.dp, tvar = RoundedCornerShape(8.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
            } else {
                Icon(
                    Icons.Default.AddPhotoAlternate, t("Vybrat fotku"),
                    Modifier.align(Alignment.Center).size(34.dp), TextMid
                )
            }
        }
    }

    if (scene.motor == Model3dMotor.PIXAL3D_MV) {
        SectionCard(title = t("Další pohledy")) {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf("left" to t("Zleva"), "back" to t("Zezadu"), "right" to t("Zprava")).forEach { (slot, popisek) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val p = scene.pohledy[slot]
                        if (p != null) RefDlazdicka(thumb = p.nahled.jakoBitmap(), onPick = { vm.pickModel3dPohled(slot, it) }, onRemove = { vm.clearModel3dPohled(slot) })
                        else RefPridat(1) { uris -> vm.pickModel3dPohled(slot, uris.firstOrNull()) }
                        Spacer(Modifier.height(4.dp))
                        Text(popisek, style = MaterialTheme.typography.labelMedium, color = TextLow)
                    }
                }
            }
        }
    }

    SectionCard(
        title = t("Kvalita"),
    ) {
        Column {
            PillRow(
                items = Model3dKvalita.entries.toList(),
                selected = scene.kvalita,
                label = { it.nazev },
                onSelect = { vm.setModel3dKvalita(it) },
            )
        }
    }

    val motory = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.MODEL3D, Model3dMotor.entries.toList()) { it.name }
    if (motory.size > 1) SectionCard(title = t("Model")) {
        Column {
            PillRow(
                items = motory,
                selected = scene.motor,
                label = { it.nazev },
                onSelect = { vm.setModel3dMotor(it) },
            )

            Spacer(Modifier.height(8.dp))
            Text(
                scene.motor.technicky + " · " + scene.motor.popis,
                style = MaterialTheme.typography.bodySmall, color = TextMid,
            )
        }
    }

    SkladaciSekce(
        title = t("Pokročilé"),
        souhrn = if (scene.kvalita.jePbr) "${scene.detail} · ${scene.textura}×${scene.textura}" else "${scene.detail}",
        klic = "pokrocile-3d",
    ) {
        SectionCard(title = t("Detail")) { Column {

            if (Model3dScene.DETAILY.size > 1) {
                Text(t("Jemnost tvaru"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = Model3dScene.DETAILY,
                    selected = scene.detail,

                    label = { if (it in Model3dScene.NAROCNE_DETAILY) t("%d • náročné").format(it) else "$it" },
                    onSelect = { vm.setModel3dDetail(it) },
                )
            }

            if (scene.kvalita.jePbr) {
                Spacer(Modifier.height(14.dp))
                Text(t("Textura"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = Model3dScene.TEXTURY,
                    selected = scene.textura,
                    label = {
                        if (it in Model3dScene.NAROCNE_TEXTURY) t("%d×%d • náročné").format(it, it)
                        else "${it}×$it"
                    },
                    onSelect = { vm.setModel3dTextura(it) },
                )
            }
        } }
    }
}
