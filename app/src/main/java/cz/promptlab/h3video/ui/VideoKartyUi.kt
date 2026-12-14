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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.PohybRezim
import cz.promptlab.h3video.data.UpravaRezim
import cz.promptlab.h3video.data.Upscaler
import cz.promptlab.h3video.data.VylepseniRezim
import cz.promptlab.h3video.data.VylepseniScene
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import java.io.File
import kotlin.math.roundToInt
import cz.promptlab.h3video.util.jakoBitmap

@Composable
fun PohybSection(vm: MainViewModel) {
    val rezim by vm.pohyb.collectAsStateWithLifecycle()
    val rezimy = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.POHYB, PohybRezim.entries.toList()) { it.name }
    if (rezimy.size > 1) SectionCard(title = t("Podle čeho se hýbe")) {
        PillRow(
            items = rezimy,
            selected = rezim,
            label = { it.title },
            onSelect = { vm.setPohybRezim(it) },
        )
    }
    when (rezim) {
        PohybRezim.HUDBA -> DanceSection(vm)
        PohybRezim.VIDEO -> AnimateSection(vm)
    }
}

@Composable
fun UpravaVideaSection(vm: MainViewModel) {
    val s by vm.uprava.collectAsStateWithLifecycle()
    val chyba by vm.videoKartyChyba.collectAsStateWithLifecycle()

    SectionCard(title = t("Video")) {
        VideoVyber(s.video, chyba, { vm.pickUpravaVideo(it) }, { vm.clearUpravaVideo() })
    }
    val skryteVolby by vm.skryteVolby.collectAsStateWithLifecycle()

    val rychlostUmi by vm.rychlostDostupna.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.overRychlostPohybu() }
    val rezimyUpravy = cz.promptlab.h3video.data.VolbyKaret.upravaRezimy(skryteVolby)
        .filter { it != UpravaRezim.RYCHLOST || rychlostUmi == true || s.rezim == UpravaRezim.RYCHLOST }
    if (rezimyUpravy.size > 1) {
        SectionCard(title = t("Co udělat")) {
            PillRow(
                items = rezimyUpravy,
                selected = s.rezim,
                label = { it.title },
                onSelect = { vm.setUpravaRezim(it) },
            )
        }
    }
    when (s.rezim) {
        UpravaRezim.PREDLOHA -> {
            SectionCard(title = t("Co z videa vzít")) {
                PillRow(
                    items = cz.promptlab.h3video.data.PredlohaDruh.entries.toList(),
                    selected = s.predlohaDruh,
                    label = { it.title },
                    onSelect = { vm.setUpravaPredlohaDruh(it) },
                )
            }
            SectionCard(title = t("Popis scény")) {
                Column {
                    DarkTextField(
                        value = s.popis,
                        onValueChange = { vm.setUpravaPopis(it) },
                        placeholder = t("Rytíř ve stříbrné zbroji tančí v mlhavém lese"),
                        minHeight = 100.dp,
                        onClear = { vm.setUpravaPopis("") },
                    )
                    ZadaniVylepsovac(vm, MainViewModel.PromptPole.VIDEO_POPIS)
                }
            }
            SectionCard(title = t("Nastavení")) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                    if (s.predlohaMax >= cz.promptlab.h3video.data.UpravaScene.PREDLOHA_MIN_S + 1f) LabeledSlider(
                        label = t("Sekundy"),
                        value = t("prvních %.0f s videa").format(s.predlohaDelka),
                        position = s.predlohaDelka,
                        range = cz.promptlab.h3video.data.UpravaScene.PREDLOHA_MIN_S..s.predlohaMax,
                        onChange = { vm.setUpravaPredlohaSekundy(Math.round(it).toFloat()) },
                    )
                    PillRow(
                        items = listOf(true, false),
                        selected = s.predlohaRychle,
                        label = { if (it) t("Rychle") else t("Kvalitně") },
                        onSelect = { vm.setUpravaPredlohaRychle(it) },
                    )
                }
            }
        }

        UpravaRezim.HLAS -> {
            val vyberHlasu = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            val nacita by vm.hlasNacita.collectAsStateWithLifecycle()
            val chybaHlasu by vm.hlasChyba.collectAsStateWithLifecycle()
            SectionCard(title = t("Hlas")) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlineButton(
                            nacita ?: s.hlasNazev.ifBlank { t("Vybrat hlas") },
                            color = if (s.hlasVzorek != null) TextHi else Cyan,
                            modifier = Modifier.weight(1f),
                        ) { vyberHlasu.value = true }
                        if (nacita != null) androidx.compose.material3.CircularProgressIndicator(
                            Modifier.size(22.dp), color = Cyan, strokeWidth = 2.dp)
                    }
                    chybaHlasu?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                }
            }
            if (vyberHlasu.value) HlasVyberDialog(
                vm = vm,
                vybranyId = s.hlasId.ifBlank { null },
                onVyber = { v -> vm.setUpravaHlas(v) },
                onZavrit = { vyberHlasu.value = false },
            )
        }

        UpravaRezim.RYCHLOST -> {
            val r = s.rychlostPlatna
            SectionCard(title = t("Rychlost")) {
                LabeledSlider(
                    label = t("Rychlost pohybu"),
                    value = when {
                        r > 1.04f -> t("%.1f× rychleji").format(r)
                        r < 0.96f -> t("%.1f× pomaleji").format(r)
                        else -> t("beze změny")
                    },
                    position = r,
                    range = cz.promptlab.h3video.data.UpravaScene.RYCHLOST_MIN..cz.promptlab.h3video.data.UpravaScene.RYCHLOST_MAX,
                    onChange = { vm.setUpravaRychlost(it) },
                    note = t("Pohyb se zrychlí nebo zpomalí plynule a zvuk se přizpůsobí."),
                )
            }

            if (s.videoSekund >= 1f) SectionCard(title = t("Úsek videa")) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillRow(
                        items = listOf(false, true),
                        selected = s.rychlostJenCast,
                        label = { if (it) t("Jen část") else t("Celé video") },
                        onSelect = { vm.setUpravaRychlostCast(it) },
                    )
                    if (s.rychlostJenCast) {
                        Text(
                            t("%.1f s – %.1f s").format(s.rychlostZacatek, s.rychlostKonec),
                            style = MaterialTheme.typography.labelLarge, color = TextHi,
                        )
                        androidx.compose.material3.RangeSlider(
                            value = s.rychlostZacatek..s.rychlostKonec,
                            onValueChange = { u ->
                                vm.setUpravaRychlostUsek(Math.round(u.start * 10f) / 10f, Math.round(u.endInclusive * 10f) / 10f)
                            },
                            valueRange = 0f..s.videoSekund,
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = cz.promptlab.h3video.ui.theme.Violet,
                                activeTrackColor = cz.promptlab.h3video.ui.theme.Violet,
                            ),
                        )
                    }
                    s.rychlostVysledekS?.let {
                        Text(t("Výsledek: %.1f s").format(it), style = MaterialTheme.typography.bodySmall, color = TextMid)
                    }
                }
            }
        }
        UpravaRezim.ZADANI -> {
            val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            val vyberFotky = rememberLauncherForActivityResult(VyberMedii()) { vm.pickUpravaReference(it) }
            SectionCard(title = t("Co změnit")) {
                Column {
                    DarkTextField(
                        value = s.popis,
                        onValueChange = { vm.setUpravaPopis(it) },
                        placeholder = t("Vyměň pozadí za rušnou ulici v noci"),
                        minHeight = 100.dp,
                        onClear = { vm.setUpravaPopis("") },
                    )
                    ZadaniVylepsovac(vm, MainViewModel.PromptPole.VIDEO_POPIS)
                }
            }
            SectionCard(title = t("Reference")) {
                UpravaFotka(s.zadaniReferenceNahled.jakoBitmap(), t("Reference"), { vyberFotky.launch(imageOnly) }, { vm.clearUpravaReference() })
            }
            SectionCard(
                title = t("Nastavení"),
                stav = t("prvních %.1f s videa").format(cz.promptlab.h3video.comfy.BerniniBuilder.sekund(s)),
            ) {
                PillRow(
                    items = listOf(true, false),
                    selected = s.zadaniRychle,
                    label = { if (it) t("Rychle") else t("Kvalitně") },
                    onSelect = { vm.setUpravaZadaniRychle(it) },
                )
            }
        }
        UpravaRezim.POSTAVA -> {
            val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            val vyberFotky = rememberLauncherForActivityResult(VyberMedii()) { vm.pickUpravaPostava(it) }
            val motory = cz.promptlab.h3video.data.VolbyKaret.postavaMotory(skryteVolby)
            if (motory.size > 1) SectionCard(title = t("Čím")) {
                PillRow(
                    items = motory,
                    selected = s.motorPostavy,
                    label = { it.title + " · " + it.delka },
                    onSelect = { vm.setUpravaMotorPostavy(it) },
                )
            }
            SectionCard(title = t("Nová postava")) {
                UpravaFotka(s.postavaNahled.jakoBitmap(), t("Nová postava"), { vyberFotky.launch(imageOnly) }, { vm.clearUpravaPostava() })
            }

            if (s.videoSekund >= 3f) SectionCard(title = t("Úsek videa")) {
                Column {
                    Text(
                        "%s – %s · %.0f s".format(cas(s.postavaZacatek), cas(s.postavaKonec), s.postavaDelka),
                        style = MaterialTheme.typography.labelLarge, color = TextHi,
                    )
                    androidx.compose.material3.RangeSlider(
                        value = s.postavaZacatek..s.postavaKonec,
                        onValueChange = { r ->
                            vm.setUpravaPostavaUsek(Math.round(r.start).toFloat(), Math.round(r.endInclusive).toFloat())
                        },
                        valueRange = 0f..s.videoSekund,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = cz.promptlab.h3video.ui.theme.Violet,
                            activeTrackColor = cz.promptlab.h3video.ui.theme.Violet,
                        ),
                    )
                }
            }
            SectionCard(title = t("Popis")) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t("Koho ve videu vyměnit"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    DarkTextField(
                        value = s.kohoVymenit,
                        onValueChange = { vm.setUpravaKoho(it) },
                        placeholder = if (s.motorPostavy == cz.promptlab.h3video.data.PostavaMotor.H3)
                            cz.promptlab.h3video.data.UpravaScene.KOHO_VYCHOZI_H3
                        else cz.promptlab.h3video.data.UpravaScene.KOHO_VYCHOZI,
                        minHeight = 52.dp,
                        singleLine = true,
                        onClear = { vm.setUpravaKoho("") },
                    )
                    Text(t("Scéna"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    DarkTextField(
                        value = s.popis,
                        onValueChange = { vm.setUpravaPopis(it) },
                        placeholder = t("Žena v červených šatech tančí na slunné terase"),
                        minHeight = 90.dp,
                        onClear = { vm.setUpravaPopis("") },
                    )
                    ZadaniVylepsovac(
                        vm, MainViewModel.PromptPole.VIDEO_POPIS,
                        dalsiPole = listOf(MainViewModel.PromptPole.VIDEO_KOHO),
                        mezera = 0.dp,
                    )
                }
            }
        }
        UpravaRezim.PREMALOVAT -> {
            SectionCard(title = t("Co ve videu sledovat")) {
                Column {
                    DarkTextField(
                        value = s.maskTarget,
                        onValueChange = { vm.setUpravaMaskTarget(it) },
                        placeholder = t("hlava"),
                        minHeight = 52.dp,
                        singleLine = true,
                        onClear = { vm.setUpravaMaskTarget("") },
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(t("Kolik objektů"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                    Spacer(Modifier.height(6.dp))
                    PillRow(
                        items = listOf(1, 2, 3),
                        selected = s.maskObjects,
                        label = { it.toString() },
                        onSelect = { vm.setUpravaMaskObjects(it) },
                    )
                }
            }
            SectionCard(title = t("Čím to nahradit (nepovinné)")) {
                RefsRada(vm, s.refs.filter { it.image != null }, s.canAddRef || s.refs.any { it.image == null })
            }
            SectionCard(title = t("Popis scény")) {
                Column {
                    DarkTextField(
                        value = s.popis,
                        onValueChange = { vm.setUpravaPopis(it) },
                        placeholder = t("Muž v lesklé stříbrné astronautské helmě"),
                        minHeight = 100.dp,
                        onClear = { vm.setUpravaPopis("") },
                    )
                    ZadaniVylepsovac(vm, MainViewModel.PromptPole.VIDEO_POPIS)
                }
            }
            SectionCard(title = t("Kolik videa zpracovat")) {
                LabeledSlider(
                    label = t("Sekundy"),
                    value = t("prvních %.0f s videa").format(s.sekundy),
                    position = s.sekundy,
                    range = 2f..15f,
                    onChange = { vm.setUpravaSekundy(it.roundToInt().toFloat()) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RefsRada(vm: MainViewModel, plne: List<cz.promptlab.h3video.data.AioSlot>, lzePridat: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        plne.forEach { slot ->
            Box(
                Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Surface2)
                    .border(1.dp, Outline1, RoundedCornerShape(12.dp))
            ) {
                slot.thumb.jakoBitmap()?.let {
                    Image(
                        it.asImageBitmap(), null,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                    )
                }
                KrizekOdebrat(onClick = { vm.clearUpravaRef(slot.key) }, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), velikost = 22.dp, ikona = 14.dp, tvar = RoundedCornerShape(6.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
            }
        }
        if (lzePridat) {
            RefPridat(zbyva = AioScene.MAX_REFS - plne.size) { vm.pickUpravaRefs(it) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VylepseniVideaSection(vm: MainViewModel) {
    val s by vm.vylepseni.collectAsStateWithLifecycle()
    val chyba by vm.videoKartyChyba.collectAsStateWithLifecycle()

    SectionCard(title = t("Video")) {
        VideoVyber(s.video, chyba, { vm.pickVylepseniVideo(it) }, { vm.clearVylepseniVideo() })
    }
    val rezimyVylepseni = nabidkaVoleb(vm, cz.promptlab.h3video.data.Mode.VYLEPSENI_VIDEA, VylepseniRezim.entries.toList()) { it.name }
    if (rezimyVylepseni.size > 1) SectionCard(title = t("Co udělat")) {
        PillRow(
            items = rezimyVylepseni,
            selected = s.rezim,
            label = { it.title },
            onSelect = { vm.setVylepseniRezim(it) },
        )
    }
    when (s.rezim) {
        VylepseniRezim.ZVETSIT -> SectionCard(title = t("Zvětšovač")) {
            Column {
                PillRow(
                    items = Upscaler.entries.toList(),
                    selected = s.upscaler,
                    label = { it.nazev },
                    onSelect = { vm.setVylepseniUpscaler(it) },
                )
                Spacer(Modifier.height(14.dp))
                when (s.upscaler) {
                    Upscaler.SEEDVR2 -> LabeledSlider(
                        label = t("Kratší hrana výsledku"),
                        value = "${s.upscaleResolution} px",
                        position = s.upscaleResolution.toFloat(),
                        range = 720f..2160f,
                        onChange = { vm.setVylepseniRozliseni((it / 120f).roundToInt() * 120) },
                    )
                    Upscaler.RTX -> LabeledSlider(
                        label = t("Kolikrát zvětšit"),
                        value = "${s.upscaleMultiplier}×",
                        position = s.upscaleMultiplier.toFloat(),
                        range = 2f..4f,
                        onChange = { vm.setVylepseniNasobekRtx(it.roundToInt()) },
                    )
                    Upscaler.RECAVSR -> LabeledSlider(
                        label = t("Kolikrát zvětšit"),
                        value = "${s.upscaleMultiplier}×",
                        position = s.upscaleMultiplier.toFloat(),
                        range = 2f..4f,
                        onChange = { vm.setVylepseniNasobekRtx(it.roundToInt()) },
                        note = t("Full HD 2× = 4K. Video s víc záběry zvětšuj po záběrech – po střihu se obraz chvíli vlní."),
                    )
                }
            }
        }
        VylepseniRezim.ZPLYNULIT -> SectionCard(title = t("Plynulost")) {
            Column {

                if (s.nasobkyKtereSeVejdou.size > 1 || s.nasobek !in s.nasobkyKtereSeVejdou) {
                    PillRow(
                        items = s.nasobkyKtereSeVejdou,
                        selected = s.nasobek,
                        label = { "$it×" },
                        onSelect = { vm.setVylepseniNasobek(it) },
                    )
                    Spacer(Modifier.height(10.dp))
                }

                PillRow(
                    items = listOf(false, true),
                    selected = s.zpomalit,
                    label = {
                        if (it) t("Zpomalený pohyb %d× (bez zvuku)").format(s.nasobek)
                        else t("Plynulejší pohyb (stejná délka)")
                    },
                    onSelect = { vm.setVylepseniZpomalit(it) },
                )
                s.vysledekZplynuleni()?.let { v ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            s.zpomalit -> t("Výsledek: %.1f s bez zvuku").format(v.sekund)
                            v.fps > 0f -> t("Výsledek: %.1f s, %.0f snímků/s").format(v.sekund, v.fps)
                            else -> t("Výsledek: %.1f s").format(v.sekund)
                        },
                        style = MaterialTheme.typography.bodySmall, color = TextMid,
                    )
                }
            }
        }

        VylepseniRezim.OBNOVIT -> Unit
    }
}

@Composable
internal fun VideoVyber(
    video: File?,
    chyba: String?,
    onPick: (android.net.Uri?) -> Unit,
    onClear: () -> Unit,
) {
    val videoOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
    val vyber = rememberLauncherForActivityResult(VyberMedii()) { onPick(it) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Surface2)
                .border(1.dp, Outline1, RoundedCornerShape(12.dp))
                .clickable { vyber.launch(videoOnly) }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Movie, null, Modifier.size(22.dp), if (video != null) Cyan else TextMid)
            Spacer(Modifier.width(12.dp))
            Text(
                video?.name ?: t("Vybrat video z telefonu"),
                style = MaterialTheme.typography.bodyMedium,
                color = if (video != null) TextMid else TextLow,
                modifier = Modifier.weight(1f),
            )
            if (video != null) {
                KrizekOdebrat(onClick = onClear, popis = t("Odebrat"), velikost = 20.dp, ikona = 20.dp, tvar = RoundedCornerShape(6.dp), barva = TextMid)
            }
        }
        if (chyba != null) {
            Text(chyba, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun UpravaFotka(
    nahledFotky: android.graphics.Bitmap?,
    popisek: String,
    onPick: () -> Unit,
    onClear: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .plochaFotky(prazdna = nahledFotky == null)
            .clip(RoundedCornerShape(14.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(14.dp))
            .clickable { onPick() }
    ) {
        val nahled = nahledFotky
        if (nahled != null) {
            Image(
                nahled.asImageBitmap(), popisek,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
            )
            KrizekOdebrat(onClick = onClear, popis = t("Odebrat"), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), velikost = 28.dp, ikona = 16.dp, tvar = RoundedCornerShape(8.dp), pozadi = Surface2, barva = TextMid, roh = Alignment.TopEnd)
        } else {
            Icon(
                Icons.Default.AddPhotoAlternate, t("Vybrat fotku"),
                Modifier.align(Alignment.Center).size(30.dp), TextMid
            )
        }
    }
}

private fun cas(sekundy: Float): String {
    val c = Math.round(sekundy)
    return "%d:%02d".format(c / 60, c % 60)
}
