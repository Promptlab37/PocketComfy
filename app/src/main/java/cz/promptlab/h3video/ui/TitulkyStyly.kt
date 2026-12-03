package cz.promptlab.h3video.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.promptlab.h3video.comfy.SbPostprodukceBuilder
import cz.promptlab.h3video.data.FilmVerze
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextMid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import cz.promptlab.h3video.data.file
import cz.promptlab.h3video.data.naServeru

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VyberStyluTitulku(item: VideoItem, styl: String, onStyl: (String) -> Unit) {
    val ctx = LocalContext.current
    var snimek by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.id) {
        snimek = withContext(Dispatchers.IO) {
            runCatching {
                val f = item.file(ctx)
                if (!f.isFile) return@runCatching null
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(f.absolutePath)
                    val delka = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    mmr.getScaledFrameAtTime(delka * 1000L / 3, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 360, 360)
                } finally {
                    runCatching { mmr.release() }
                }
            }.getOrNull()
        }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sirka = (maxWidth - 18.dp) / 3
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3,
        ) {
            SbPostprodukceBuilder.STYLY.forEach { s ->
                val zvoleny = s == styl
                Column(
                    Modifier
                        .width(sirka)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(if (zvoleny) 2.dp else 1.dp, if (zvoleny) Cyan else Outline1, RoundedCornerShape(10.dp))
                        .clickable { onStyl(s) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(8.dp))) {
                        val b = snimek
                        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A4A56), Color(0xFF1B2228)))))

                        val nahled = nahledStylu(s)
                        if (nahled != null) Image(
                            androidx.compose.ui.res.painterResource(nahled), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                        ) else UkazkaStylu(s)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t(FilmVerze.nazevStylu(s)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (zvoleny) TextHi else TextMid,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun nahledStylu(styl: String): Int? = when (styl) {
    "filmove" -> cz.promptlab.h3video.R.drawable.titulky_nahled_filmove
    "karaoke" -> cz.promptlab.h3video.R.drawable.titulky_nahled_karaoke
    "pruh_pribehu" -> cz.promptlab.h3video.R.drawable.titulky_nahled_pruh_pribehu
    "vyrazne_slovo" -> cz.promptlab.h3video.R.drawable.titulky_nahled_vyrazne_slovo
    "slovo_po_slove" -> cz.promptlab.h3video.R.drawable.titulky_nahled_slovo_po_slove
    "komiksova_bublina" -> cz.promptlab.h3video.R.drawable.titulky_nahled_komiksova_bublina
    "akcni_3d" -> cz.promptlab.h3video.R.drawable.titulky_nahled_akcni_3d
    "inter_blue" -> cz.promptlab.h3video.R.drawable.titulky_nahled_inter_blue
    else -> null
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.UkazkaStylu(styl: String) {
    val jantar = Color(0xFFFFD23F)
    val stin = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 4f)
    val veta = t("Ahoj, jak se máš?")
    val prvni = veta.substringBefore(' ')

    val hustota = androidx.compose.ui.platform.LocalDensity.current
    fun pevne(v: Float) = with(hustota) { v.dp.toSp() }
    when (styl) {
        "filmove" -> Text(
            veta, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp, start = 4.dp, end = 4.dp),
            color = Color.White, fontSize = pevne(9f), lineHeight = pevne(9f * 1.25f), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(shadow = stin),
        )
        "karaoke" -> Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = jantar)); append(prvni); pop()
                append(veta.removePrefix(prvni))
            },
            Modifier.align(Alignment.Center).padding(top = 30.dp, start = 4.dp, end = 4.dp),
            color = Color.White, fontSize = pevne(10f), lineHeight = pevne(10f * 1.25f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(shadow = stin),
        )
        "komiksova_bublina" -> Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(50)).background(Color(0xFFFFF8E1))
                .padding(horizontal = 6.dp, vertical = 4.dp),
        ) { Text(prvni, color = Color.Black, fontSize = pevne(9f), lineHeight = pevne(9f * 1.25f), fontWeight = FontWeight.Bold) }
        "pruh_pribehu" -> Text(
            androidx.compose.ui.text.buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = jantar)); append("▎"); pop(); append(" $veta")
            },
            Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).background(Color(0xCC111111))
                .padding(horizontal = 4.dp, vertical = 3.dp),
            color = Color.White, fontSize = pevne(8f), lineHeight = pevne(8f * 1.25f),
        )
        "slovo_po_slove" -> Text(
            prvni.trimEnd(',').uppercase(), Modifier.align(Alignment.Center).padding(top = 30.dp), color = Color.White,
            fontSize = pevne(15f), lineHeight = pevne(15f * 1.25f), fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelSmall.copy(shadow = stin),
        )
        "akcni_3d" -> Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(prvni.trimEnd(',').uppercase() + " ")
                pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFFFA228))); append(t("jak").uppercase()); pop()
            },
            Modifier.align(Alignment.Center).padding(top = 30.dp, start = 4.dp, end = 4.dp), color = Color.White,
            fontSize = pevne(12f), lineHeight = pevne(12f * 1.25f), fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black,
                offset = androidx.compose.ui.geometry.Offset(2f, 3f), blurRadius = 0f)),
        )

        "inter_blue" -> Text(
            veta, Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp, start = 4.dp, end = 4.dp),
            color = Color.White, fontSize = pevne(9f), lineHeight = pevne(9f * 1.25f), fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(
                shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF1A178F), blurRadius = 3f),
            ),
        )
        else -> Text(
            veta.uppercase(), Modifier.align(Alignment.Center).padding(top = 30.dp, start = 4.dp, end = 4.dp), color = jantar,
            fontSize = pevne(11f), lineHeight = pevne(11f * 1.25f), fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(shadow = stin),
        )
    }
}
