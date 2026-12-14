package cz.promptlab.h3video.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import cz.promptlab.h3video.comfy.AngleBuilder
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.util.jakoBitmap

@Composable
fun AngleSection(vm: MainViewModel) {
    val scene by vm.angle.collectAsStateWithLifecycle()

    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val pick = rememberLauncherForActivityResult(
        cz.promptlab.h3video.ui.VyberMedii()
    ) { uri -> vm.pickAngleImage(uri) }

    SectionCard(
        title = t("Fotka"),
        subtitle = t("Postava nebo předmět, na který se chceš podívat z jiné strany")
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
                    contentDescription = t("Fotka pro nový úhel"),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                KrizekOdebrat(onClick = { vm.clearAngleImage() }, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), velikost = 28.dp, ikona = 16.dp, tvar = RoundedCornerShape(8.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
            } else {
                Icon(
                    Icons.Default.AddPhotoAlternate, t("Vybrat fotku"),
                    Modifier.align(Alignment.Center).size(34.dp), TextMid
                )
            }
        }
    }

    SectionCard(
        title = t("Kde má být kamera"),
        subtitle = t("Táhni kamerou kolem objektu — blíž je detail, dál celek")
    ) {
        Column {
            PudorysKamery(
                smer = scene.azimut,
                odstup = scene.odstup,
            ) { smer, odstup ->
                vm.updateAngle { it.copy(azimut = smer, odstup = odstup) }
            }

            Spacer(Modifier.height(10.dp))
            Text(t("Směr"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(6.dp))
            PillRow(
                items = AngleBuilder.AZIMUTY.indices.toList(),
                selected = scene.azimut,
                label = { t(AngleBuilder.AZIMUTY[it].second) },
                onSelect = { v -> vm.updateAngle { it.copy(azimut = v) } },
            )
            Spacer(Modifier.height(10.dp))
            Text(t("Odstup"), style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(6.dp))
            PillRow(
                items = AngleBuilder.ODSTUPY.indices.toList(),
                selected = scene.odstup,
                label = { t(AngleBuilder.ODSTUPY[it].second) },
                onSelect = { v -> vm.updateAngle { it.copy(odstup = v) } },
            )
        }
    }

    SectionCard(
        title = t("Jak vysoko"),
        subtitle = t("Táhni kamerou od podhledu po nadhled")
    ) {
        Column {
            BokorysKamery(scene.vyska) { v -> vm.updateAngle { it.copy(vyska = v) } }

            Spacer(Modifier.height(10.dp))
            PillRow(
                items = AngleBuilder.VYSKY.indices.toList(),
                selected = scene.vyska,
                label = { t(AngleBuilder.VYSKY[it].second) },
                onSelect = { v -> vm.updateAngle { it.copy(vyska = v) } },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                scene.popis,
                style = MaterialTheme.typography.bodyMedium, color = TextMid
            )

        }
    }
}
