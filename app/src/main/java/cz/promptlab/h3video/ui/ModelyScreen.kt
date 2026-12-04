package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.comfy.ModelyServeru
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet

@Composable
fun ModelyScreen(vm: MainViewModel, onClose: () -> Unit) {
    val otevreno by vm.modelyOtevreno.collectAsStateWithLifecycle()
    val vysledek by vm.modely.collectAsStateWithLifecycle()
    val zprava by vm.modelyZprava.collectAsStateWithLifecycle()
    val pracuje by vm.modelyPracuje.collectAsStateWithLifecycle()
    val vybrana = otevreno?.ifBlank { null }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, t(ModelyServeru.ZAVRIT), tint = TextHi) }
            Text(t(ModelyServeru.NAZEV), style = MaterialTheme.typography.titleLarge, color = TextHi)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val v = vysledek) {
                null -> Text(t(ModelyServeru.NACITA), color = TextLow)
                is ModelyServeru.Vysledek.StarsiServer -> Ramecek(Amber) { Text(t(ModelyServeru.STARSI_SERVER), color = Amber) }
                is ModelyServeru.Vysledek.Vypnuto -> Ramecek(Amber) { Text(t(ModelyServeru.VYPNUTO), color = Amber) }
                is ModelyServeru.Vysledek.Nedostupny -> Ramecek(Danger) {
                    Text(t(ModelyServeru.NEDOSTUPNY), color = TextHi)
                    Spacer(Modifier.height(10.dp))
                    OutlineButton(t(ModelyServeru.OBNOVIT), color = Cyan) { vm.otevriModely(vybrana) }
                }
                is ModelyServeru.Vysledek.Ok -> Prehled(vm, v.prehled, vybrana, pracuje)
            }
            zprava?.let { Ramecek(Amber) { Text(it, color = Amber, style = MaterialTheme.typography.bodySmall) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Ramecek(barva: Color, obsah: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .border(1.dp, barva.copy(alpha = .55f), RoundedCornerShape(16.dp)).padding(14.dp),
    ) { obsah() }
}

@Composable
private fun Prehled(vm: MainViewModel, p: ModelyServeru.Prehled, vybrana: String?, pracuje: Boolean) {

    Text(t(ModelyServeru.VOLNO).format(ModelyServeru.gb(p.volno)), color = TextMid, style = MaterialTheme.typography.bodyMedium)
    if (p.fronta.isNotEmpty()) Fronta(vm, p, pracuje)

    val keSchvaleni = p.licenceKeSchvaleni().filterKeys { vybrana == null || it in p.bezSouhlasu(vybrana) }
    if (keSchvaleni.isNotEmpty()) {
        Ramecek(Amber) {
            Text(t(ModelyServeru.LICENCE_NADPIS), color = TextHi, style = MaterialTheme.typography.titleSmall)
            Text(t(ModelyServeru.LICENCE_POPIS), color = TextMid, style = MaterialTheme.typography.bodySmall)
            keSchvaleni.forEach { (lic, karty) ->
                val l = p.licence[lic]
                val uri = LocalUriHandler.current
                Spacer(Modifier.height(10.dp))
                Text(t(l?.nazev ?: lic), color = TextHi, style = MaterialTheme.typography.bodyMedium)
                Text(karty.joinToString(", ") { t(it) }, color = TextLow, style = MaterialTheme.typography.bodySmall)
                if (!l?.mimoUzemi.isNullOrEmpty()) Text(
                    t(ModelyServeru.NEPLATI_V).format(l!!.mimoUzemi.joinToString(", ")), color = Amber,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!l?.odkaz.isNullOrBlank()) OutlineButton(t(ModelyServeru.TEXT_LICENCE), Modifier.weight(1f), color = Cyan) {
                        runCatching { uri.openUri(l!!.odkaz) }
                    }
                    GradientButton(t(ModelyServeru.SOUHLASIM), enabled = !pracuje, modifier = Modifier.weight(1f)) {
                        vm.modelyAkce { it.souhlas(lic) }
                    }
                }
            }
        }
    }

    if (vybrana != null) {
        OutlineButton(t(ModelyServeru.VSECHNY_KARTY), Modifier.fillMaxWidth()) { vm.vyberKartuModelu(null) }
        p.karta(vybrana)?.let { RadekKarty(vm, p, it, pracuje, rozbalenaVychozi = true) }
    } else {
        val (viditelne, ostatni) = p.karty.partition { !it.skryta }
        (viditelne + ostatni).forEach { RadekKarty(vm, p, it, pracuje, rozbalenaVychozi = false) }
    }
}

@Composable
private fun Fronta(vm: MainViewModel, p: ModelyServeru.Prehled, pracuje: Boolean) {
    Ramecek(Outline1) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t(ModelyServeru.FRONTA), color = TextHi, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (p.pozastaveno) OutlineButton(t(ModelyServeru.POKRACOVAT), color = Cyan, enabled = !pracuje) { vm.modelyAkce { it.pokracovat() } }
            else if (p.zije) OutlineButton(t(ModelyServeru.POZASTAVIT), enabled = !pracuje) { vm.modelyAkce { it.pozastavit() } }
        }
        p.fronta.forEach { f ->
            Spacer(Modifier.height(10.dp))
            val pct = if (f.stav == "hotovo") 100 else ModelyServeru.procenta(f.stazeno, f.celkem)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.soubor.substringAfterLast(':'), color = TextHi, style = MaterialTheme.typography.bodySmall)
                    Text(
                        t(ModelyServeru.stavSlovy(f.stav)) + (if (f.stav in setOf("bezi", "pauza", "overuje")) " $pct %" else "") +
                            " · ${ModelyServeru.gb(f.stazeno)} / ${ModelyServeru.gb(f.celkem)}",
                        color = if (f.stav == "chyba") Danger else if (f.stav == "hotovo") Ok else TextMid,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (f.stav in setOf("ceka", "bezi", "pauza")) {
                    OutlineButton(t(ModelyServeru.ZRUSIT), color = Danger, enabled = !pracuje) { vm.modelyAkce { it.zrusit(f.soubor) } }
                }
            }
            LinearProgressIndicator(
                progress = { pct / 100f }, color = if (f.stav == "chyba") Danger else Violet, trackColor = Surface2,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
            f.chyba?.let { Text(it, color = Danger, style = MaterialTheme.typography.bodySmall) }
        }
        if (p.fronta.any { it.stav == "hotovo" || it.stav == "chyba" }) {
            Spacer(Modifier.height(10.dp))
            OutlineButton(t(ModelyServeru.VYCISTIT), enabled = !pracuje) { vm.modelyAkce { it.vycistit() } }
        }
    }
}

@Composable
private fun RadekKarty(vm: MainViewModel, p: ModelyServeru.Prehled, k: ModelyServeru.Karta, pracuje: Boolean, rozbalenaVychozi: Boolean) {
    var rozbalena by rememberSaveable(k.id) { mutableStateOf(rozbalenaVychozi) }
    var volitelne by rememberSaveable(k.id + ".vol") { mutableStateOf(false) }
    val bezSouhlasu = p.bezSouhlasu(k.id)
    val keStazeni = p.keStazeni(k.id, volitelne)
    val maloMista = p.maloMista(k.id, volitelne)
    val chybiGb = if (volitelne) k.gbChybiVse else k.gbChybiNutne
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Surface1)
            .border(1.dp, Outline1, RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth().clickable { rozbalena = !rozbalena }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (k.hotova) Ok else Amber))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t(k.nazev), color = TextHi, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${k.nutneHotovo}/${k.nutneCelkem} · ${ModelyServeru.gb((k.gbNutne * 1e9).toLong())}" +
                        if (chybiGb > 0) " · " + t("chybí %s").format(ModelyServeru.gb((chybiGb * 1e9).toLong())) else "",
                    color = TextMid, style = MaterialTheme.typography.bodySmall,
                )
            }
            Icon(if (rozbalena) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = TextLow)
        }
        if (!rozbalena) return@Column
        Spacer(Modifier.height(10.dp))
        if (k.hotova && keStazeni.isEmpty()) Text(t(ModelyServeru.VSE_STAZENO), color = Ok, style = MaterialTheme.typography.bodySmall)
        if (bezSouhlasu.isNotEmpty()) Text(
            t(ModelyServeru.CEKA_NA_SOUHLAS).format(bezSouhlasu.joinToString(", ") { t(p.licence[it]?.nazev ?: it) }),
            color = Amber, style = MaterialTheme.typography.bodySmall,
        )
        if (maloMista) Text(
            t(ModelyServeru.MALO_MISTA).format(ModelyServeru.gb((chybiGb * 1e9).toLong()), ModelyServeru.gb(p.volno)),
            color = Danger, style = MaterialTheme.typography.bodySmall,
        )
        p.souboryKarty(k.id).forEach { m ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.soubor, color = TextHi, style = MaterialTheme.typography.bodySmall)
                    val stav = when (m.stav) {
                        "bezi", "pauza" -> t(ModelyServeru.stavSlovy(m.stav)) + " ${ModelyServeru.procenta(m.stazeno, m.velikost)} %"
                        "soukromy" -> t(ModelyServeru.DODAT_RUCNE).format(m.slozka)
                        else -> t(ModelyServeru.stavSlovy(m.stav))
                    }
                    Text(
                        listOfNotNull(
                            if (m.karty[k.id] == "volitelny") t(ModelyServeru.VOLITELNY) else null,
                            ModelyServeru.gb(m.velikost), stav,
                        ).joinToString(" · "),
                        color = when (m.stav) { "chyba" -> Danger; "hotovo" -> Ok; else -> TextMid },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (m.stav == "chybi" || m.stav == "chyba") {
                    OutlineButton(t(ModelyServeru.STAHNOUT), color = Cyan, enabled = !pracuje) {
                        vm.modelyAkce { it.stahnout(modely = listOf(m.soubor)) }
                    }
                }
            }
        }
        if (k.gbChybiVse > k.gbChybiNutne) {
            Spacer(Modifier.height(10.dp))
            PillRow(
                items = listOf(false, true), selected = volitelne,
                label = { if (it) t(ModelyServeru.VCETNE_VOLITELNYCH) else t("jen nutné") },
                onSelect = { volitelne = it },
            )
        }
        if (keStazeni.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            GradientButton(
                t(ModelyServeru.STAHNOUT_VSE) + " (" + ModelyServeru.gb((chybiGb * 1e9).toLong()) + ")",
                enabled = !pracuje && bezSouhlasu.isEmpty() && !maloMista,
            ) { vm.modelyAkce { it.stahnout(karty = listOf(k.id), volitelne = volitelne) } }
        }
    }
}
