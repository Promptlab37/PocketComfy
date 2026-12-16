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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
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
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbKrokyKarty
import cz.promptlab.h3video.data.SbStavKroku
import cz.promptlab.h3video.data.SbPlatno
import cz.promptlab.h3video.data.SbZdroj
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import kotlin.math.roundToInt
import cz.promptlab.h3video.util.jakoBitmap

@Composable
@OptIn(ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
fun SbFilmSection(vm: MainViewModel) {
    val scene by vm.sbFilm.collectAsStateWithLifecycle()
    val stav by vm.rewriteState.collectAsStateWithLifecycle()
    val bezi = (stav as? MainViewModel.RewriteState.Busy)?.druh == MainViewModel.PraceNaPromptu.VYLEPSENI
    val chyba = (stav as? MainViewModel.RewriteState.Fail)
        ?.takeIf { it.druh == MainViewModel.PraceNaPromptu.VYLEPSENI }?.message
    val akce by vm.sbAkce.collectAsStateWithLifecycle()
    val cte = bezi && akce == MainViewModel.SbAkce.CTENI
    val navrhuje = bezi && akce == MainViewModel.SbAkce.NAVRH

    val historie by vm.history.collectAsStateWithLifecycle()
    val film = androidx.compose.runtime.remember(scene.zadaniUseku, historie) { SbKrokyKarty.natocenyFilm(scene, historie) }
    val stavy = SbKrokyKarty.stavy(scene, natoceno = film != null)
    val kNapsani = androidx.compose.runtime.remember(scene) { vm.sbUsekuKNapsani() }
    fun stavKroku(krok: Int): String {
        val st = stavy[krok - 1]
        val text = SbKrokyKarty.nazevStavu(st)
        return when {

            krok == 4 && st == SbStavKroku.TED && kNapsani != null && kNapsani < scene.useky.size ->
                "$text · %d / %d".format(kNapsani, scene.useky.size)
            else -> text
        }
    }

    val lzePripravit = cz.promptlab.h3video.data.sbLzePripravit(scene)
    val pripraveno = cz.promptlab.h3video.data.sbPripraveno(scene)
    val pripravuje = bezi && (akce == MainViewModel.SbAkce.CTENI || akce == MainViewModel.SbAkce.NAVRH)

    SbUlozenaZadani(vm, scene, pracuje = bezi)

    val namlouvaCodex by vm.sbNamlouva.collectAsStateWithLifecycle()

    SectionCard(title = "1 · " + t("Podklady"), stav = stavKroku(1)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

            PillRow(
                items = cz.promptlab.h3video.data.sbZdrojVolby,
                selected = cz.promptlab.h3video.data.sbZdrojVolba(scene),
                label = { it.title },
                onSelect = { vm.setSbZdroj(it) },
            )
            if (scene.zdroj != SbZdroj.DEJ) {
                StoryboardPole(scene, onPick = { vm.pickSbStoryboard(it) }, onClear = { vm.clearSbStoryboard() })

                val vyberSouboru = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { vm.nactiSbScenar(it) }

                val kontext = androidx.compose.ui.platform.LocalContext.current
                PolePodkladu(
                    value = scene.scenar,
                    onValueChange = { vm.setSbScenar(it) },
                    placeholder = t("Scénář nebo co se má stát"),
                    onClear = { vm.setSbScenar("") },
                ) {
                    OutlineButton(t("Zadání pro ChatGPT"), color = TextMid) {
                        copyResultText(
                            kontext,
                            if (cz.promptlab.h3video.data.Jazyk.anglicky) cz.promptlab.h3video.data.SbScenarModel.ZADANI_CHATGPT_EN
                            else cz.promptlab.h3video.data.SbScenarModel.ZADANI_CHATGPT_CS,
                        )
                    }
                    OutlineButton(t("Vložit"), color = TextMid) { vm.vlozSbScenarZeSchranky() }
                    OutlineButton(t("Načíst ze souboru"), color = TextMid) {
                        vyberSouboru.launch(arrayOf(
                            "text/plain", "text/markdown", "text/x-markdown", "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        ))
                    }
                }
                SbCodexSekce(vm, zamceno = bezi || namlouvaCodex > 0)
            }
            if (scene.zdroj == SbZdroj.DEJ) {
                PolePodkladu(
                    value = scene.dej,
                    onValueChange = { vm.setSbDej(it) },
                    placeholder = t("Vězeň v železné masce je osvobozen a ukáže se, že je to král"),
                    onClear = { vm.setSbDej("") },
                )

                val odhad = scene.panely.sumOf { it.sekundy }.roundToInt()
                PillRow(
                    items = SbFilmScene.DELKY_VOLBY,
                    selected = scene.cilSekund,
                    label = {
                        when {
                            it != cz.promptlab.h3video.data.SbFilmPlan.DELKA_AUTO -> "$it s"
                            scene.cilSekund == it && odhad > 0 -> t("Automaticky") + " · ≈ $odhad s"
                            else -> t("Automaticky")
                        }
                    },
                    onSelect = { vm.setSbCil(it) },
                )
            }

            if (scene.zdroj == SbZdroj.DEJ) {

                FotkyPostav(vm, scene)

                if (scene.postavy.size < SbFilmScene.MAX_POSTAV) {
                    var zKnihovny by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                    var zPocitace by remember { mutableStateOf(false) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlineButton(t("Z knihovny"), color = TextMid) { zKnihovny = true }
                        OutlineButton(t("Z počítače"), color = TextMid) { vm.nactiRefModPostavy(); zPocitace = true }
                    }
                    if (zKnihovny) KnihovnaPostavDialog(vm, onZavrit = { zKnihovny = false }, vyber = { p -> vm.addSbPostavaZKnihovny(p) })
                    if (zPocitace) RefModVyberDialog(
                        vm = vm, vybrany = null,
                        onVyber = { r -> if (r != null) vm.addSbPostavaZPocitace(r); zPocitace = false },
                        onZavrit = { zPocitace = false },
                    )
                }

                if (scene.prostrediDeje != null || scene.rekvizityDeje.isNotEmpty()) {
                    Text(t("Prostředí a rekvizity"), style = MaterialTheme.typography.labelLarge, color = TextMid)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        scene.prostrediDeje?.let { RefDlazdicka(thumb = it.nahled.jakoBitmap(), onPick = null, onRemove = { vm.removeSbProstrediDeje() }) }
                        scene.rekvizityDeje.forEachIndexed { i, r ->
                            RefDlazdicka(thumb = r.nahled.jakoBitmap(), onPick = null, onRemove = { vm.removeSbRekvizituDeje(i) })
                        }
                    }
                }

                SbCodexSekce(vm, zamceno = bezi || namlouvaCodex > 0, zDeje = true, dej = scene.dej)
            }
        }
    }

    SectionCard(title = "2 · " + (if (scene.zdroj == SbZdroj.DEJ) t("Záběry") else t("Přečíst")), stav = stavKroku(2)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!pripravuje && scene.panely.isNotEmpty()) OutlineButton(
                if (scene.zdroj == SbZdroj.DEJ) t("Navrhnout znovu") else t("Přečíst znovu"),
                color = TextMid,
                enabled = lzePripravit,
                modifier = Modifier.fillMaxWidth(),
            ) { if (!bezi) vm.pripravitFilm() }

            SbPrubehUKroku(vm, 2)

            if (scene.panely.isNotEmpty() && !pripravuje) {
                Text(souhrnFilmu(scene), style = MaterialTheme.typography.labelLarge, color = TextHi)
            }

            val claudeZprava by vm.claudeZprava.collectAsStateWithLifecycle()
            claudeZprava?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Amber) }

            if (!pripravuje && scene.nalezy.isNotEmpty()) UpozorneniNalezu(scene)

            val neshoda by vm.sbNeshoda.collectAsStateWithLifecycle()
            if (!pripravuje && neshoda && scene.nalezy.isNotEmpty() && vm.sbLzeCteniModelem()) {
                OutlineButton(t("Použít čtení modelem"), color = TextMid, modifier = Modifier.fillMaxWidth()) {
                    if (!bezi) vm.pouzijCteniModelem()
                }
            }

            if (scene.panely.isNotEmpty()) Zabery(vm, scene)
        }
    }

    SectionCard(title = "3 · " + t("Postavy a hlasy"), stav = stavKroku(3)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

            if (scene.zdroj != SbZdroj.DEJ) KnihovnaVeFilmu(vm, scene)
            if (scene.zdroj != SbZdroj.DEJ && scene.postavy.isEmpty()) {
                SkladaciSekce(title = t("Skutečné tváře"), souhrn = t("volitelné"), klic = "sbfilm_tvare") {
                    RefPridat(SbFilmScene.MAX_POSTAV) { uris -> uris.forEach { vm.addSbPostava(it) } }
                }
            } else if (scene.zdroj != SbZdroj.DEJ) {
                FotkyPostav(vm, scene)
            }

            if (scene.zdroj == SbZdroj.STORYBOARD) VzhledPostav(vm, scene)

            SbDialogySekce(vm, scene)
        }
    }

    Prompty(vm, scene, bezi, akce, chyba, stavKroku(4), lzePsat = stavy[3] != SbStavKroku.CEKA ||

        cz.promptlab.h3video.data.sbHlavniKrok(scene) == cz.promptlab.h3video.data.SbKrok.NAMLUVIT) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PillRow(
                items = LongMmPomer.entries.toList(),
                selected = scene.pomer,
                label = { it.title },
                onSelect = { vm.setSbPomer(it) },
            )

            val nabidka = SbPlatno.nabidka(scene.pomer)
            val nativni = SbPlatno.nativni(scene.pomer)

            if (scene.model == cz.promptlab.h3video.data.SbModel.SINGULARITY) {
                PillRow(
                    items = cz.promptlab.h3video.data.SingularityVystup.NABIDKA,
                    selected = scene.singularityVystup,
                    label = { it.stitek },
                    onSelect = { vm.setSbSingularityVystup(it) },
                )
                Text(scene.singularityVystup.popis, style = MaterialTheme.typography.bodySmall, color = TextMid)
            } else PillRow(
                items = nabidka,
                selected = SbPlatno.vybrane(scene.pomer, scene.megapixely),
                label = { mp ->
                    val r = SbPlatno.platno(scene.pomer, mp)
                    if (r == nativni) t("%s • nativní").format(r.label) else r.label
                },
                onSelect = { vm.setSbMegapixely(it) },
            )
        }
    }

    SectionCard(title = "5 · " + t("Video"), stav = stavKroku(5)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PillRow(
                items = cz.promptlab.h3video.data.SbModel.NABIDKA,
                selected = scene.model,
                label = { it.title },
                onSelect = { vm.setSbModel(it) },
            )

            if (scene.uploadImages.isNotEmpty()) {
                Column {
                    Text(
                        t("Věrnost referencí"),
                        style = MaterialTheme.typography.labelMedium, color = TextLow
                    )
                    Spacer(Modifier.height(8.dp))
                    PillRow(
                        items = SbFilmScene.REF_VOLBY,
                        selected = scene.vernostReferenci,
                        label = { if (it == SbFilmScene.REF_VYVAZENE) t("Vyvážené") else t("Maximální detail") },
                        onSelect = { vm.setSbVernostReferenci(it) },
                    )
                }
            }

            val kvalita = scene.model == cz.promptlab.h3video.data.SbModel.KVALITA
            SkladaciSekce(
                title = t("Nastavení modelu"),
                souhrn = (if (scene.kroky in 2..4) t("%d kroky") else t("%d kroků")).format(scene.kroky) +
                    (if (scene.realismus) " · " + t("realismus") + " " + "%.2f".format(scene.realismusSila) else "") +
                    (if (scene.detaily) " · " + t("detaily") + " " + "%.2f".format(scene.detailySila) else "") +
                    (if (scene.lory.isNotEmpty()) " · LoRA ${scene.lory.size}" else ""),
                klic = "sbfilm_model_nastaveni",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (kvalita) LabeledSlider(
                        label = t("Kroky"),
                        value = "${scene.kroky}",
                        position = scene.kroky.toFloat(),
                        range = SbFilmScene.KVALITA_MIN_KROKU.toFloat()..SbFilmScene.KVALITA_MAX_KROKU.toFloat(),
                        onChange = { vm.setSbKrokyKvalita(Math.round(it)) },
                    )
                    Text(
                        t("Realističtější podání"),
                        style = MaterialTheme.typography.labelMedium, color = TextLow
                    )
                    PillRow(
                        items = listOf(false, true),
                        selected = scene.realismus,
                        label = { if (it) t("Zapnuto") else t("Vypnuto") },
                        onSelect = { vm.setSbRealismus(it) },
                    )
                    if (scene.realismus) SilaLory(
                        hodnota = scene.realismusSila,
                        rozsah = SbFilmScene.REALISMUS_MIN..SbFilmScene.REALISMUS_MAX,
                        onZmena = { vm.setSbRealismusSila(it) },
                    )
                    Text(
                        t("Detaily"),
                        style = MaterialTheme.typography.labelMedium, color = TextLow
                    )
                    PillRow(
                        items = listOf(false, true),
                        selected = scene.detaily,
                        label = { if (it) t("Zapnuto") else t("Vypnuto") },
                        onSelect = { vm.setSbDetaily(it) },
                    )
                    if (scene.detaily) SilaLory(
                        hodnota = scene.detailySila,
                        rozsah = cz.promptlab.h3video.comfy.DetailyLora.MIN..cz.promptlab.h3video.comfy.DetailyLora.MAX,
                        onZmena = { vm.setSbDetailySila(it) },
                    )
                    SbVlastniLory(vm, scene)

                    if (cz.promptlab.h3video.comfy.SbFilmBuilder.drziHlasMoznost(scene)) {
                        Text(
                            t("Singularity drží hlas"),
                            style = MaterialTheme.typography.labelMedium, color = TextLow
                        )
                        PillRow(
                            items = listOf(false, true),
                            selected = scene.drziHlas,
                            label = { if (it) t("Zapnuto") else t("Vypnuto") },
                            onSelect = { vm.setSbDrziHlas(it) },
                        )
                    }
                }
            }
        }
    }

    SectionCard(title = "6 · " + t("Dokončení"), stav = stavKroku(6)) {
        if (film != null) OutlineButton(t("Otevřít film"), color = Cyan, modifier = Modifier.fillMaxWidth()) { vm.otevriSbFilm() }
    }

}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun FotkyPostav(vm: MainViewModel, scene: SbFilmScene) {
    val jmena = androidx.compose.runtime.remember(scene.panely, scene.vzhled, scene.scenar, scene.zdroj, scene.dej) {
        cz.promptlab.h3video.data.jmenaPostav(scene)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        scene.postavy.forEachIndexed { i, p ->
            val jmeno = scene.jmenoFotky(p.soubor)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RefDlazdicka(thumb = p.nahled.jakoBitmap(), onPick = null, onRemove = { vm.removeSbPostava(i) })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (jmena.isNotEmpty() && jmeno == null) Text(
                        t("Kdo je na fotce?"), style = MaterialTheme.typography.labelMedium, color = Cyan,
                    )
                    if (jmena.isNotEmpty()) PillRow(
                        items = jmena,
                        selected = jmeno.orEmpty(),
                        label = { it },
                        onSelect = { vm.setSbFotkaJmeno(i, if (it.equals(jmeno, ignoreCase = true)) "" else it) },
                    )

                    if (scene.seStoryboardem) Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Switch(
                            checked = p.soubor.absolutePath in scene.jenTvar,
                            onCheckedChange = { vm.setSbJenTvar(i, it) },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(t("Z fotky jen tvář"), style = MaterialTheme.typography.bodyMedium, color = TextMid)
                    }
                }
            }
        }
        val zbyva = SbFilmScene.MAX_POSTAV - scene.postavy.size
        if (zbyva > 0) RefPridat(zbyva) { uris -> uris.forEach { vm.addSbPostava(it) } }
    }
}

@Composable
private fun VzhledPostav(vm: MainViewModel, scene: SbFilmScene) {
    val jmena = androidx.compose.runtime.remember(scene.panely, scene.vzhled, scene.scenar, scene.zdroj) {
        cz.promptlab.h3video.data.jmenaPostav(scene)
    }

    val zKnihovny = cz.promptlab.h3video.data.SbKnihovnaFilm.aktivni(scene).filter { !it.jenTvar }
    val vlastni = jmena.filter { j -> zKnihovny.none { it.je(j) } }
    if (vlastni.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        vlastni.forEach { jmeno ->
            val klic = scene.vzhled.keys.firstOrNull { it.equals(jmeno, ignoreCase = true) } ?: jmeno
            Text(t("Vzhled") + " · " + jmeno, style = MaterialTheme.typography.labelMedium, color = TextLow)
            DarkTextField(
                value = scene.vzhled[klic].orEmpty(),
                onValueChange = { vm.setSbVzhled(klic, it) },
                placeholder = "",
                minHeight = 48.dp,
                onClear = { vm.setSbVzhled(klic, "") },
                rostouci = true,
            )
        }
    }
}

@Composable
private fun StoryboardPole(
    scene: SbFilmScene,
    onPick: (android.net.Uri?) -> Unit,
    onClear: () -> Unit,
) {
    val pick = rememberLauncherForActivityResult(VyberMedii()) { uri -> onPick(uri) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Surface2)
            .border(1.dp, Outline1, RoundedCornerShape(16.dp))
            .clickable { pick.launch(imageOnly) },
        contentAlignment = Alignment.Center,
    ) {
        val nahled = scene.storyboardNahled.jakoBitmap()
        if (nahled != null) {

            Image(nahled.asImageBitmap(), t("Storyboard"), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            KrizekOdebrat(onClick = onClear, popis = t("Odebrat obrázek"), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp), velikost = 28.dp, ikona = 15.dp, pozadi = Color.Black.copy(alpha = .55f), barva = TextMid, roh = Alignment.TopEnd)
        } else {
            Icon(Icons.Default.AddPhotoAlternate, t("Storyboard"), Modifier.size(28.dp), TextMid)
        }
    }
}

@Composable
private fun PanelRadek(
    cislo: Int,
    popis: String,
    sekundy: Double,
    repliky: String,
    podani: String = "",
    zvuk: String = "",

    oznaceni: String = "",

    postavy: List<String> = emptyList(),

    odhadReci: cz.promptlab.h3video.data.SbOdhadReci.Odhad? = null,
    onPodani: (String) -> Unit = {},
    onZvuk: (String) -> Unit = {},
    onRepliky: (String) -> Unit,
    onPopis: (String) -> Unit,
    onSekundy: (Double) -> Unit,
    onSmazat: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$cislo", style = MaterialTheme.typography.labelLarge, color = Amber, modifier = Modifier.width(24.dp))

            TextVesel(
                "%.1f s".format(sekundy),
                style = MaterialTheme.typography.labelLarge, color = TextHi,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onSekundy(sekundy - 0.5) }) {
                Icon(Icons.Default.Remove, t("Kratší"), Modifier.size(18.dp), TextMid)
            }
            IconButton(onClick = { onSekundy(sekundy + 0.5) }) {
                Icon(Icons.Default.Add, t("Delší"), Modifier.size(18.dp), TextMid)
            }

            IconButton(onClick = onSmazat) {
                Icon(Icons.Default.Delete, t("Smazat panel"), Modifier.size(18.dp), TextLow)
            }
        }
        if (oznaceni.isNotBlank()) Text(
            oznaceni, style = MaterialTheme.typography.labelMedium, color = TextMid,
            modifier = Modifier.padding(start = 24.dp, bottom = 4.dp),
        )
        DarkTextField(
            value = popis,
            onValueChange = onPopis,
            placeholder = "",
            minHeight = 56.dp,
            onClear = { onPopis("") },
            rostouci = true,
        )

        Spacer(Modifier.height(4.dp))
        DarkTextField(
            value = repliky,
            onValueChange = onRepliky,
            placeholder = t("Repliky"),
            minHeight = 56.dp,
            onClear = { onRepliky("") },
            rostouci = true,
        )
        if (odhadReci != null) {
            val duvod = cz.promptlab.h3video.data.SbOdhadReci.duvod(odhadReci)
            Text(
                cz.promptlab.h3video.data.SbOdhadReci.stitek(odhadReci),
                style = MaterialTheme.typography.labelMedium,
                color = if (duvod != null) MaterialTheme.colorScheme.error else TextMid,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (duvod != null) Text(duvod, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (repliky.isNotBlank()) {

            val r = cz.promptlab.h3video.data.SbFilmPrepis.repliky(repliky)
            if (postavy.size >= 2 && r.isNotEmpty()) r.forEachIndexed { k, (kdo, co) ->
                if (cz.promptlab.h3video.data.SbFilmPrepis.jeVypravec(kdo)) return@forEachIndexed
                Spacer(Modifier.height(4.dp))
                Text(
                    "„" + co.take(48) + (if (co.length > 48) "…" else "") + "“",
                    style = MaterialTheme.typography.bodySmall, color = TextMid,
                )
                PillRow(
                    items = postavy,
                    selected = postavy.firstOrNull { it.equals(kdo, ignoreCase = true) } ?: kdo,
                    label = { it },
                    onSelect = { nova ->
                        onRepliky(r.mapIndexed { i, (k0, c) -> (if (i == k) nova else k0) to c }
                            .joinToString("; ") { (k1, c) -> "$k1: „$c“" })
                    },
                )
            }
        }

        for ((hodnota, zmena) in listOf(podani to onPodani, zvuk to onZvuk)) {
            val jePodani = zmena === onPodani
            if (hodnota.isNotBlank() || (jePodani && repliky.isNotBlank())) {
                Spacer(Modifier.height(4.dp))
                DarkTextField(
                    value = hodnota,
                    onValueChange = zmena,
                    placeholder = if (jePodani) t("Podání, třeba ironicky") else "",
                    minHeight = 48.dp,
                    onClear = { zmena("") },
                    rostouci = true,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private fun pocet(n: Int, jeden: String, dva: String, pet: String): String =
    t(when { n == 1 -> jeden; n in 2..4 -> dva; else -> pet }).format(n)

private fun casStrihu(s: Double): String {
    val d = (s * 10).toInt()
    val sek = d / 10
    return "%d:%02d".format(sek / 60, sek % 60) + if (d % 10 != 0) ".${d % 10}" else ""
}

private fun souhrnFilmu(scene: SbFilmScene): String {
    val repliky = scene.panely.flatMap { cz.promptlab.h3video.data.SbFilmPrepis.repliky(it.repliky) }
    val mluvci = repliky.map { it.first }.distinct()
    return listOfNotNull(
        scene.nazev.takeIf { it.isNotBlank() },
        "%.0f s".format(scene.sekundy),
        pocet(scene.useky.size, "%d úsek", "%d úseky", "%d úseků"),
        pocet(repliky.size, "%d replika", "%d repliky", "%d replik"),
        mluvci.joinToString(", ").takeIf { it.isNotBlank() },
    ).joinToString(" · ")
}

@Composable
private fun Zabery(vm: MainViewModel, scene: SbFilmScene) {
    val useky = scene.useky
    SkladaciSekce(
        title = t("Záběry"),
        souhrn = listOfNotNull(
            "%.1f s".format(scene.sekundy),
            pocet(useky.size, "%d úsek", "%d úseky", "%d úseků"),
            pocet(scene.panely.size, "%d panel", "%d panely", "%d panelů"),
            (if (scene.zdroj == SbZdroj.SCENAR) t("časy ze scénáře") else t("časy ze storyboardu"))
                .takeIf { scene.casyZeStoryboardu },
            t("okna rozdělena odhadem").takeIf { scene.scenarOdhadem },
        ).joinToString(" · "),
        klic = "sbscenar_zabery",
    ) {
        var index = 0

        val postavy = androidx.compose.runtime.remember(scene.panely, scene.hlasy, scene.vzhled) {
            (scene.panely.flatMap { p -> cz.promptlab.h3video.data.SbFilmPrepis.repliky(p.repliky).map { it.first } } +
                scene.hlasy.keys + scene.vzhled.keys)
                .map { it.trim() }
                .filter { cz.promptlab.h3video.data.SbFilmPrepis.jePostava(it) && !cz.promptlab.h3video.data.SbFilmPrepis.jeVypravec(it) }
                .distinctBy { it.lowercase() }
        }

        val odhady = androidx.compose.runtime.remember(scene.panely, scene.dialogyHiggs, scene.zamcenaStopa, scene.nahravky) {
            cz.promptlab.h3video.data.SbOdhadReci.panely(scene).associateBy { it.cislo }
        }
        useky.forEachIndexed { u, usek ->
            if (u > 0) HorizontalDivider(color = Amber.copy(alpha = .5f), modifier = Modifier.padding(vertical = 4.dp))
            usek.panely.forEach { _ ->
                val i = index++
                scene.panely.getOrNull(i)?.let { p ->

                    val sb = scene.storyboard
                    if (sb != null && scene.seStoryboardem) {

                        VyrezPanelu(sb, scene.radku, scene.sloupcu, p.cislo - 1,
                            cz.promptlab.h3video.data.SbFilmPlan.panelyObrazku(scene))
                    }
                    scene.nalezy.filter { it.cislo == p.cislo }.forEach { n ->
                        Text(n.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    PanelRadek(
                        cislo = p.cislo, popis = p.popis, sekundy = p.sekundy,
                        repliky = p.repliky, podani = p.podani, zvuk = p.zvuk, oznaceni = p.oznaceni, postavy = postavy,
                        odhadReci = odhady[p.cislo],
                        onPodani = { vm.setSbPanelPodani(i, it) },
                        onZvuk = { vm.setSbPanelZvuk(i, it) },
                        onRepliky = { vm.setSbPanelRepliky(i, it) },
                        onPopis = { vm.setSbPanelPopis(i, it) },
                        onSekundy = { vm.setSbPanelSekundy(i, it) },
                        onSmazat = { vm.smazSbPanel(i) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Prompty(
    vm: MainViewModel,
    scene: SbFilmScene,
    bezi: Boolean,
    akce: MainViewModel.SbAkce?,
    chyba: String?,
    stav: String,
    lzePsat: Boolean,
    platno: @Composable () -> Unit,
) {
    val useky = scene.useky

    val promptyHotove = scene.zadaniUseku.size == useky.size && useky.isNotEmpty() &&
        cz.promptlab.h3video.data.SbPodklady.zadaniPlati(scene)
    SectionCard(title = "4 · " + t("Prompty"), stav = stav) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            platno()
            if (scene.strih.isNotEmpty()) SkladaciSekce(
                title = t("Texty do střihu"),
                souhrn = "${scene.strih.size}",
                klic = "sbscenar_strih",
            ) {
                val casy = cz.promptlab.h3video.data.SbScenar.casyPanelu(scene.panely, scene.hraniceUseku)
                scene.strih.forEach { r ->
                    val cas = cz.promptlab.h3video.data.SbScenar.casPro(casy, r.cislo)
                        ?.let { (od, doS) -> "${casStrihu(od)}–${casStrihu(doS)}" } ?: "${r.cislo}"
                    val poznamka = r.druh == cz.promptlab.h3video.data.SbTextStrihu.Druh.POZNAMKA
                    Row {

                        Text(
                            cas, style = MaterialTheme.typography.labelMedium, color = Amber,
                            softWrap = false, maxLines = 1, modifier = Modifier.widthIn(min = 84.dp).padding(end = 6.dp),
                        )
                        TextVesel(
                            r.text, style = MaterialTheme.typography.bodySmall,
                            color = if (poznamka) TextLow else TextHi, modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (scene.strih.any { it.druh != cz.promptlab.h3video.data.SbTextStrihu.Druh.POZNAMKA }) {
                    OutlineButton(t("Uložit titulky (.srt)"), color = TextMid, modifier = Modifier.fillMaxWidth()) {
                        vm.ulozSbTitulky()
                    }
                }
            }
            if (promptyHotove) SkladaciSekce(
                title = t("Prompty"),
                souhrn = pocet(useky.size, "%d úsek", "%d úseky", "%d úseků"),
                klic = "sbscenar_prompty",
            ) {
                scene.zadaniUseku.forEachIndexed { k, text ->
                    Text(
                        t("Úsek %d · %s").format(k + 1, "%.1f s".format(useky[k].sekundy)),
                        style = MaterialTheme.typography.labelLarge, color = Amber,
                    )
                    DarkTextField(
                        value = text,
                        onValueChange = { vm.setSbZadaniUseku(k, it) },
                        placeholder = "",
                        onClear = { vm.setSbZadaniUseku(k, "") },
                        minHeight = 120.dp,
                        rostouci = true,
                    )
                }
            }

            val pise = bezi && akce == MainViewModel.SbAkce.NATOCENI
            val namlouvani by vm.sbNamlouvaniPrubeh.collectAsStateWithLifecycle()
            val claudePise by vm.claudePise.collectAsStateWithLifecycle()
            val pisarMistni by vm.pisarMistni.collectAsStateWithLifecycle()
            androidx.compose.runtime.LaunchedEffect(lzePsat) { if (lzePsat) vm.overPisare() }
            if (lzePsat) Text(
                if (claudePise && !pisarMistni) t("Prompty píše: Claude, nejdřív zkontroluje celý film") else t("Prompty píše: místní model"),
                color = TextMid, fontSize = 13.sp,
            )
            if (lzePsat && (!promptyHotove || pise)) {
                OutlineButton(
                    if (pise && namlouvani != null) t("Namlouvám repliky…")
                    else if (pise) t("Píšu prompty…")
                    else if (scene.nalezy.isNotEmpty()) t("Pokračovat – napsat prompty") else t("Napsat prompty"),
                    color = Amber,
                    modifier = Modifier.fillMaxWidth(),
                ) { if (!bezi) vm.pripravitSbPrompty() }
            }

            if (lzePsat && promptyHotove && !pise) {
                OutlineButton(t("Napsat prompty znovu"), color = TextMid, modifier = Modifier.fillMaxWidth()) {
                    if (!bezi) vm.napsatSbPromptyZnovu()
                }
            }

            SbPrubehUKroku(vm, 4)
        }
    }
}

@Composable
private fun VyrezPanelu(soubor: java.io.File, radku: Int, sloupcu: Int, poradi: Int, pocet: Int) {
    val bmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, soubor, radku, sloupcu, poradi, pocet) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (poradi < 0) return@runCatching null

                val nalezene = cz.promptlab.h3video.util.PanelyStoryboardu.podlePoctu(soubor, pocet)
                val rect = nalezene?.getOrNull(poradi)?.let { android.graphics.Rect(it.x0, it.y0, it.x1, it.y1) } ?: run {

                    if (radku <= 0 || sloupcu <= 0) return@runCatching null
                    val r = poradi / sloupcu
                    val c = poradi % sloupcu
                    if (r >= radku) return@runCatching null
                    val meze = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(soubor.absolutePath, meze)
                    val w = meze.outWidth / sloupcu
                    val h = meze.outHeight / radku
                    android.graphics.Rect(c * w, r * h, (c + 1) * w, (r + 1) * h)
                }
                @Suppress("DEPRECATION")
                val dek = if (android.os.Build.VERSION.SDK_INT >= 31) android.graphics.BitmapRegionDecoder.newInstance(soubor.absolutePath)
                else android.graphics.BitmapRegionDecoder.newInstance(soubor.absolutePath, false)
                val opt = android.graphics.BitmapFactory.Options().apply { inSampleSize = maxOf(1, rect.width() / 720) }
                dek?.decodeRegion(rect, opt).also { dek?.recycle() }
            }.getOrNull()
        }
    }
    bmp?.let {
        Image(
            it.asImageBitmap(), null,
            Modifier.fillMaxWidth().padding(bottom = 4.dp).clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.FillWidth,
        )
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SbVlastniLory(vm: MainViewModel, scene: SbFilmScene) {
    val katalog by vm.editLoras.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.refreshEditLoras() }
    androidx.compose.runtime.LaunchedEffect(katalog.files, katalog.loading, katalog.error) {
        if (!katalog.loading && !katalog.error && katalog.files.isNotEmpty()) vm.prociSbLory(katalog.files.map { it.name })
    }
    Text("LoRA", style = MaterialTheme.typography.labelMedium, color = TextLow)
    if (scene.lory.isNotEmpty()) FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        scene.lory.forEach { l ->
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Surface2)
                    .border(1.dp, Outline1, RoundedCornerShape(50))
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    cz.promptlab.h3video.data.SbLory.kratkeJmeno(l.soubor),
                    style = MaterialTheme.typography.labelLarge, color = TextHi, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,

                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 220.dp),
                )
                KrizekOdebrat(onClick = { vm.removeSbLora(l.soubor) }, popis = t("Odebrat"), velikost = 30.dp)
            }
        }
    }
    scene.lory.forEach { l ->
        SilaLory(
            hodnota = l.sila,
            popisek = cz.promptlab.h3video.data.SbLory.kratkeJmeno(l.soubor).take(14),
            rozsah = cz.promptlab.h3video.data.SbLory.MIN_SILA..cz.promptlab.h3video.data.SbLory.MAX_SILA,
            onZmena = { vm.setSbLoraSila(l.soubor, it) },
        )
    }
    if (scene.lory.size < cz.promptlab.h3video.data.SbLory.MAX) LoraRozbalovaci(
        popisek = t("Přidat LoRA"),
        volby = cz.promptlab.h3video.data.SbLory.nabidka(katalog.files, scene.lory).map {
            LoraVolba(it.name, poznamka = cz.promptlab.h3video.data.LoraOdAutora.popis(it.metadata).orEmpty())
        },
        vybrana = "",
        onVybrat = { vm.addSbLora(it) },
        prazdna = null,
        otevreno = { vm.refreshEditLoras() },
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SbUlozenaZadani(vm: MainViewModel, scene: SbFilmScene, pracuje: Boolean) {
    val seznam by vm.sbZadani.collectAsStateWithLifecycle()
    val namlouva by vm.sbNamlouva.collectAsStateWithLifecycle()
    val zamceno = pracuje || namlouva > 0
    var ukladam by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var nahravam by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var cistit by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    var smazat by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<cz.promptlab.h3video.data.SbZadaniUloziste.Polozka?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.obnovSbZadani() }
    SectionCard(title = t("Uložená zadání")) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlineButton(t("Uložit zadání"), color = Amber) { ukladam = true }
            OutlineButton(
                t("Nahrát zadání") + if (seznam.isNotEmpty()) " (${seznam.size})" else "",
                color = TextMid, enabled = !zamceno && seznam.isNotEmpty(),
            ) { vm.obnovSbZadani(); nahravam = true }
            OutlineButton(t("Nové zadání"), color = TextMid, enabled = !zamceno) { cistit = true }
        }
    }
    if (ukladam) {
        var nazev by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableStateOf(scene.nazev.ifBlank { t("Zadání") })
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { ukladam = false },
            title = { Text(t("Uložit zadání")) },
            text = {
                DarkTextField(value = nazev, onValueChange = { nazev = it.take(80) }, placeholder = t("Název zadání"),
                    minHeight = 48.dp, singleLine = true, onClear = { nazev = "" })
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.ulozSbZadani(nazev); ukladam = false }) { Text(t("Uložit")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { ukladam = false }) { Text(t("Zrušit")) } },
        )
    }
    if (nahravam) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { nahravam = false },
            title = { Text(t("Nahrát zadání")) },
            text = {
                Column(
                    Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (seznam.isEmpty()) Text(t("Zatím žádné uložené zadání."), color = TextLow)
                    seznam.forEach { z ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !zamceno) { vm.nactiSbZadani(z.id); nahravam = false },
                        ) {
                            Column(Modifier.weight(1f).padding(vertical = 6.dp, horizontal = 4.dp)) {
                                Text(z.nazev, color = TextHi, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    java.text.SimpleDateFormat("d. M. yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(z.cas)),
                                    color = TextLow, style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            IconButton(onClick = { smazat = z }) { Icon(Icons.Filled.Delete, t("Smazat"), tint = TextMid) }
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { nahravam = false }) { Text(t("Zavřít")) } },
        )
    }
    if (cistit) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { cistit = false },
            title = { Text(t("Nové zadání?")) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.vycistiSbKartu(); cistit = false }) { Text(t("Začít znovu")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { cistit = false }) { Text(t("Zrušit")) } },
        )
    }
    smazat?.let { z ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { smazat = null },
            title = { Text(t("Smazat zadání?")) },
            text = { Text(z.nazev) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { vm.smazSbZadani(z.id); smazat = null }) { Text(t("Smazat")) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { smazat = null }) { Text(t("Zrušit")) } },
        )
    }
}

@Composable
private fun UpozorneniNalezu(scene: SbFilmScene) {
    var otevreno by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val brani = cz.promptlab.h3video.data.SbFilmKontrola.nalezyBrani(scene)
    val barva = if (brani) MaterialTheme.colorScheme.error else TextMid
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { otevreno = !otevreno }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                t("Upozornění (%d)").format(scene.nalezy.size) + if (brani) " · " + t("brání natočení") else "",
                style = MaterialTheme.typography.labelMedium, color = barva, modifier = Modifier.weight(1f),
            )
            Icon(
                if (otevreno) Icons.Filled.KeyboardArrowUp
                else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (otevreno) t("Sbalit") else t("Rozbalit"), tint = barva,
            )
        }
        if (otevreno) scene.nalezy.forEach { n ->
            Text(
                if (n.cislo > 0) "${n.cislo} · ${n.text}" else n.text,
                style = MaterialTheme.typography.bodySmall, color = if (brani) MaterialTheme.colorScheme.error else TextMid,
            )
        }
    }
}
