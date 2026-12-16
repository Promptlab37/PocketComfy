package cz.promptlab.h3video.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.data.volba
import cz.promptlab.h3video.AuditState
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.UpdateState
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.update.UpdateChecker
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextHi
import cz.promptlab.h3video.ui.theme.Danger
import cz.promptlab.h3video.ui.theme.Ok
import cz.promptlab.h3video.ui.theme.Outline1
import cz.promptlab.h3video.ui.theme.Surface1
import cz.promptlab.h3video.ui.theme.Surface2
import cz.promptlab.h3video.ui.theme.TextLow
import cz.promptlab.h3video.ui.theme.TextMid
import cz.promptlab.h3video.ui.theme.Violet
import androidx.compose.ui.graphics.Color

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    modifier: Modifier = Modifier,

    zpetNaMrizku: Boolean = true,
) {
    var otevrena by rememberSaveable { mutableStateOf<String?>(null) }
    val oblast = otevrena?.let { k -> OblastNastaveni.entries.firstOrNull { it.name == k } }
    BackHandler(enabled = oblast != null && zpetNaMrizku) { otevrena = null }
    val pozadavek by vm.nastaveniOblast.collectAsStateWithLifecycle()
    LaunchedEffect(pozadavek) { pozadavek?.let { otevrena = it; vm.nastaveniOblastPrevzata() } }

    val server by vm.server.collectAsStateWithLifecycle()

    LaunchedEffect(server) { vm.overPisare() }
    if (cz.promptlab.h3video.data.DoplnkovyPrepisovac.volba != null) {
        LaunchedEffect(server) { vm.overDoplnkovyPrepisovac() }
    }

    androidx.compose.animation.AnimatedContent(
        targetState = oblast,
        transitionSpec = {
            val dopredu = targetState != null
            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(220)) { w -> if (dopredu) w / 10 else -w / 10 }) togetherWith
                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120))
        },
        label = "nastaveni",
        modifier = modifier.fillMaxSize(),
    ) { o ->
        if (o == null) {
            val souhrn = souhrnyNastaveni(vm)
            MrizkaNastaveni(
                souhrn = souhrn,
                onOpen = { otevrena = it.name },
                paticka = {
                    Spacer(Modifier.height(8.dp))
                    PodpisPromptLab()
                },
            )
        } else PodstrankaNastaveni(o, onBack = { otevrena = null }) {
            when (o) {
                OblastNastaveni.PRIPOJENI -> OblastPripojeni(vm)
                OblastNastaveni.PSANI -> OblastPsani(vm)
                OblastNastaveni.MODELY -> OblastModely(vm)
                OblastNastaveni.POCITAC -> OblastPocitac(vm)
                OblastNastaveni.KVALITA -> KvalitaVideaNastaveni(vm)
                OblastNastaveni.APLIKACE -> OblastAplikace(vm)
                OblastNastaveni.DATA -> OblastData(vm)
                OblastNastaveni.AKTUALIZACE -> OblastAktualizace(vm)
            }
        }
    }
}

@Composable
private fun souhrnyNastaveni(vm: MainViewModel): (OblastNastaveni) -> NastaveniSouhrn.Souhrn {
    val server by vm.server.collectAsStateWithLifecycle()
    val serverStav by vm.serverStatus.collectAsStateWithLifecycle()
    val pisatel by vm.pisatel.collectAsStateWithLifecycle()
    val pisarStav by vm.pisarStav.collectAsStateWithLifecycle()
    val params by vm.params.collectAsStateWithLifecycle()
    val audit by vm.audit.collectAsStateWithLifecycle()
    val vram by vm.vramStav.collectAsStateWithLifecycle()
    val autoSave by vm.autoSave.collectAsStateWithLifecycle()
    val velke by vm.velkeNaDatech.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val crash by vm.crash.collectAsStateWithLifecycle()
    val jazyk = when (cz.promptlab.h3video.data.Jazyk.volba) {
        cz.promptlab.h3video.data.Jazyk.Volba.SYSTEM -> t("Jazyk podle telefonu")
        cz.promptlab.h3video.data.Jazyk.Volba.CS -> t("Čeština")
        cz.promptlab.h3video.data.Jazyk.Volba.EN -> t("Angličtina")
    }
    val tr: (String) -> String = { t(it) }
    return { o ->
        when (o) {
            OblastNastaveni.PRIPOJENI -> NastaveniSouhrn.pripojeni(serverStav.state, server, tr)
            OblastNastaveni.PSANI -> cz.promptlab.h3video.data.ClaudePisar.souhrnPise(pisatel, pisarStav).let { (text, pozor) ->

                NastaveniSouhrn.Souhrn(t(text), if (pozor) NastaveniSouhrn.Uroven.POZOR else NastaveniSouhrn.Uroven.NORMAL)
            }
            OblastNastaveni.MODELY -> NastaveniSouhrn.modely(
                params.unetFl2va, (audit as? AuditState.Done)?.report?.ok?.not(), tr,
            )
            OblastNastaveni.POCITAC -> NastaveniSouhrn.pocitac(vram, tr)
            OblastNastaveni.KVALITA -> NastaveniSouhrn.Souhrn(souhrnKvality(params))
            OblastNastaveni.APLIKACE -> NastaveniSouhrn.aplikace(jazyk, cz.promptlab.h3video.ui.theme.Vzhled.motiv.nazev)
            OblastNastaveni.DATA -> NastaveniSouhrn.data(velke, autoSave, tr)
            OblastNastaveni.AKTUALIZACE -> NastaveniSouhrn.aktualizace(
                verze = vm.versionName,
                nova = (update as? UpdateState.Available)?.info?.versionName
                    ?: (update as? UpdateState.Ready)?.info?.versionName,
                stahuje = update is UpdateState.Downloading,
                aktualni = update is UpdateState.UpToDate,
                spadla = crash != null,
                tr = tr,
            )
        }
    }
}

@Composable
private fun OblastPripojeni(vm: MainViewModel) {
    val server by vm.server.collectAsStateWithLifecycle()
    val check by vm.check.collectAsStateWithLifecycle()
    SectionCard(
        title = t("Server ComfyUI"),
        subtitle = t("Adresa počítače, na kterém běží generování")
    ) {
        Column {
            DarkTextField(
                value = server,
                onValueChange = { vm.setServer(it) },
                placeholder = AppSettings.DEFAULT_SERVER
                    .ifBlank { "http://100.x.y.z:8197" },
                minHeight = 58.dp,
                singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                t("Adresu pro appku najdeš na počítači ve webu PocketComfy (http://127.0.0.1:8197) v Nastavení."),
                style = MaterialTheme.typography.bodySmall, color = TextLow
            )

            if (AppSettings.SUGGESTED.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(t("Rychlá volba"), style = MaterialTheme.typography.labelMedium, color = TextLow)
                Spacer(Modifier.height(8.dp))
                PillRow(
                    items = AppSettings.SUGGESTED,
                    selected = AppSettings.SUGGESTED.firstOrNull { it.first == server }
                        ?: (server to ""),
                    label = { it.second.ifEmpty { t("vlastní") } },
                    onSelect = { vm.setServer(it.first) }
                )
            }
            Spacer(Modifier.height(14.dp))
            GradientButton(
                if (check.checking) t("Zkouším spojení…") else t("Uložit a otestovat"),
                enabled = !check.checking,
                onClick = { vm.testServer() }
            )

            if (check.checking) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                    Spacer(Modifier.height(0.dp))
                    Text(
                        t("  Připojuji se…"),
                        style = MaterialTheme.typography.bodySmall, color = TextMid
                    )
                }
            }

            check.ok?.let { ok ->
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background((if (ok) Ok else Danger).copy(alpha = .08f))
                        .border(
                            1.dp, (if (ok) Ok else Danger).copy(alpha = .25f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(13.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        null, Modifier.size(18.dp), if (ok) Ok else Danger
                    )
                    Text(
                        check.message,
                        style = MaterialTheme.typography.bodySmall, color = TextMid
                    )
                }
            }
        }
    }
    SectionCard(
        title = "Higgs Audio",
        subtitle = t("Namlouvání replik pro kartu Dialogy")
    ) {
        val higgsServer by vm.higgsServer.collectAsStateWithLifecycle()
        val higgsCode by vm.higgsCode.collectAsStateWithLifecycle()
        Column {
            DarkTextField(
                value = higgsServer,
                onValueChange = { vm.setHiggsServer(it) },
                placeholder = "http://192.168.1.23:7860",
                minHeight = 58.dp,
                singleLine = true,
            )
            Spacer(Modifier.height(10.dp))
            DarkTextField(
                value = higgsCode,
                onValueChange = { vm.setHiggsCode(it) },
                placeholder = t("Přístupový kód (jen když si ho Higgs vyžádá)"),
                minHeight = 58.dp,
                singleLine = true,
                secret = true,
            )
            Spacer(Modifier.height(12.dp))
            OutlineButton(t("Uložit"), modifier = Modifier.fillMaxWidth(), color = Cyan, onClick = { vm.saveHiggs() })
        }
    }
}

@Composable
private fun OblastPsani(vm: MainViewModel) {

    val stav by vm.pisarStav.collectAsStateWithLifecycle()
    val pisatel by vm.pisatel.collectAsStateWithLifecycle()
    val pracuje by vm.pisarPracuje.collectAsStateWithLifecycle()
    val claudeZapnuty by vm.claudeZapnuty.collectAsStateWithLifecycle()
    val pisarMistni by vm.pisarMistni.collectAsStateWithLifecycle()
    val vybrana = cz.promptlab.h3video.data.ClaudePisar.vybranaVolba(stav, claudeZapnuty, pisarMistni)
    VolbaPisatele(
        stav = stav,
        vybrana = vybrana,
        pisatel = pisatel,
        pracuje = pracuje,
        pisarMistniZnamy = pisarMistni,
        onVyber = { vm.vyberPisatele(it) },
        onStahnout = { vm.otevriModely("pisatel") },
    )

    if (vybrana == cz.promptlab.h3video.data.ClaudePisar.CLAUDE) {
        val claudePokyny by vm.claudePokyny.collectAsStateWithLifecycle()
        SectionCard(
            title = t(cz.promptlab.h3video.data.ClaudePisar.POKYNY_NAZEV),
            stav = t(cz.promptlab.h3video.data.ClaudePisar.POKYNY_POPIS),
        ) {
            DarkTextField(
                value = claudePokyny,
                onValueChange = { vm.setClaudePokyny(it) },
                placeholder = t(cz.promptlab.h3video.data.ClaudePisar.POKYNY_NAZEV),
                minHeight = 96.dp,
                rostouci = true,
                maxHeight = 220.dp,
                onClear = { vm.setClaudePokyny("") },
                diktat = false,
            )
        }
    }

    val doplnekNaServeru by vm.doplnkovyPrepisovacNaServeru.collectAsStateWithLifecycle()
    if (doplnekNaServeru) {
        val doplnekZapnuto by vm.doplnkovyPrepisovac.collectAsStateWithLifecycle()
        SectionCard(
            title = t("Přepisovač LoRA"),
            trailing = {
                Switch(
                    checked = doplnekZapnuto,
                    onCheckedChange = { vm.setDoplnkovyPrepisovac(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Violet,
                        uncheckedTrackColor = Surface2,
                        uncheckedBorderColor = Outline1,
                    )
                )
            }
        ) {}
    }
}

@Composable
private fun OblastModely(vm: MainViewModel) {
    SectionCard(
        title = t("Co serveru chybí"),
        subtitle = t("Nody a modely, které karty appky potřebují")
    ) {
        val audit by vm.audit.collectAsStateWithLifecycle()
        Column {
            OutlineButton(
                if (audit is AuditState.Running) t("Porovnávám…") else t("Zkontrolovat server"),
                modifier = Modifier.fillMaxWidth(),
                color = Cyan,
                enabled = audit !is AuditState.Running,
                onClick = { vm.runServerAudit() }
            )
            when (val a = audit) {
                AuditState.Idle -> {}
                AuditState.Running -> {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                        Text(
                            t("  Čtu definice uzlů ze serveru…"),
                            style = MaterialTheme.typography.bodySmall, color = TextMid
                        )
                    }
                }
                is AuditState.Failed -> {
                    Spacer(Modifier.height(12.dp))
                    VysledekRamecek(ok = false, text = a.message)
                }
                is AuditState.Done -> {
                    Spacer(Modifier.height(12.dp))
                    val r = a.report

                    val zprava = remember(r) { cz.promptlab.h3video.comfy.ServerAudit.zprava(r) }
                    VysledekRamecek(ok = r.ok, text = zprava)
                    if (!r.ok) {
                        Spacer(Modifier.height(10.dp))
                        val ctx = LocalContext.current
                        OutlineButton(
                            t("Zkopírovat seznam"),
                            modifier = Modifier.fillMaxWidth(),
                            color = Cyan,
                        ) {
                            val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                            cm.setPrimaryClip(
                                android.content.ClipData.newPlainText("PocketComfy", zprava)
                            )

                            if (android.os.Build.VERSION.SDK_INT < 33) {
                                Toast.makeText(ctx, t("Zkopírováno"), Toast.LENGTH_SHORT).show()
                            }
                        }

                        if (r.missingModels.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            OutlineButton(
                                t(cz.promptlab.h3video.comfy.ModelyServeru.NABIDKA_CHYBI),
                                modifier = Modifier.fillMaxWidth(),
                                color = Cyan,
                            ) { vm.otevriModely() }
                        }
                    }
                }
            }
        }
    }

    SectionCard(
        title = t("Model"),
        subtitle = t("Který MiniMax H3 se použije pro video z textu")
    ) {
        val params by vm.params.collectAsStateWithLifecycle()
        val modely by vm.availableUnets.collectAsStateWithLifecycle()
        var otevreno by remember { mutableStateOf(false) }

        Column {
            OutlineButton(
                params.unetFl2va.ifBlank { t("Z workflow (výchozí)") },
                modifier = Modifier.fillMaxWidth(),
            ) { otevreno = !otevreno; if (otevreno) vm.loadUnets() }

            if (otevreno) {
                Spacer(Modifier.height(8.dp))
                if (modely.isEmpty()) {
                    Text(
                        t("Seznam se načítá ze serveru… když se neobjeví, ") +
                            t("ComfyUI neodpovídá."),
                        style = MaterialTheme.typography.bodySmall, color = TextLow
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {

                    val nabidka = listOf("") + modely.filter {
                        it.contains("h3", ignoreCase = true) &&
                            cz.promptlab.h3video.data.unetJenFl2va(it).isNotEmpty()
                    }
                    nabidka.forEach { jmeno ->
                        val vybrano = params.unetFl2va == jmeno
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (vybrano) Violet.copy(alpha = .16f) else Surface2)
                                .clickable { vm.setUnet(jmeno); otevreno = false }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                jmeno.ifBlank { t("Z workflow (výchozí)") },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (vybrano) Cyan else TextMid,
                            )
                        }
                    }
                }
            }
        }
    }

    SectionCard(
        title = t(cz.promptlab.h3video.comfy.ModelyServeru.NAZEV),
        stav = t(cz.promptlab.h3video.comfy.ModelyServeru.POPIS_NASTAVENI),
    ) {
        OutlineButton(t("Otevřít"), modifier = Modifier.fillMaxWidth(), color = Cyan) { vm.otevriModely() }
    }
}

@Composable
private fun OblastPocitac(vm: MainViewModel) {
    SectionCard(
        title = t("Grafická karta"),
        subtitle = t("ComfyUI se zapíná samo při generování")
    ) {
        val ctx = LocalContext.current
        Column {
            OutlineButton(
                t("Vypnout ComfyUI a uvolnit grafiku"),
                modifier = Modifier.fillMaxWidth(),
                color = Amber,
            ) {
                vm.stopServer { msg ->
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlineButton(
                t("Vypnout Higgs Audio"),
                modifier = Modifier.fillMaxWidth(),
                color = Amber,
            ) {
                vm.stopHiggs { msg ->
                    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val vramStav by vm.vramStav.collectAsStateWithLifecycle()
    val vramPracuje by vm.vramPracuje.collectAsStateWithLifecycle()
    SectionCard(
        title = t("Paměť grafiky"),
        subtitle = t("Když je plná, generování se táhne")
    ) {
        Column {
            Text(
                if (vramStav.isBlank())
                    ""
                else vramStav,
                style = MaterialTheme.typography.bodySmall, color = TextMid
            )
            Spacer(Modifier.height(10.dp))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(), maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlineButton(
                    if (vramPracuje) t("Zjišťuji…") else t("Zjistit stav"),
                    modifier = Modifier.weight(1f),
                ) { if (!vramPracuje) vm.zjistiVram(uvolnit = false) }
                OutlineButton(
                    t("Uvolnit paměť"),
                    modifier = Modifier.weight(1f),
                ) { if (!vramPracuje) vm.zjistiVram(uvolnit = true) }
            }
        }
    }
}

@Composable
private fun OblastAplikace(vm: MainViewModel) {

    SectionCard(
        title = t("Jazyk"),
        subtitle = t("Jazyk rozhraní; nepřeložené části zůstanou česky.")
    ) {
        PillRow(
            items = cz.promptlab.h3video.data.Jazyk.Volba.entries.toList(),
            selected = cz.promptlab.h3video.data.Jazyk.volba,
            label = {
                when (it) {
                    cz.promptlab.h3video.data.Jazyk.Volba.SYSTEM -> t("Podle telefonu")
                    cz.promptlab.h3video.data.Jazyk.Volba.CS -> t("Čeština")
                    cz.promptlab.h3video.data.Jazyk.Volba.EN -> t("Angličtina")
                }
            },
            onSelect = { vm.setJazyk(it) },
        )
    }

    VolbaVzhledu(vm)

    KartyVAplikaci(vm)

    val zeSouboru by vm.vyberZeSouboru.collectAsStateWithLifecycle()
    SectionCard(
        title = t("Výběr fotek"),
        subtitle = if (zeSouboru) t("Ze souborů — naposledy upravené jsou nahoře")
        else t("Systémový výběr — řazení podle data pořízení"),
    ) {
        PillRow(
            items = listOf(false, true),
            selected = zeSouboru,
            label = { if (it) t("Soubory") else t("Galerie") },
            onSelect = { vm.setVyberZeSouboru(it) },
        )
    }

    val hledat by vm.hledatNaInternetu.collectAsStateWithLifecycle()
    SectionCard(
        title = t("Hledat obrázky na internetu"),
        trailing = {
            Switch(
                checked = hledat,
                onCheckedChange = { vm.setHledatNaInternetu(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Violet,
                    uncheckedTrackColor = Surface2,
                    uncheckedBorderColor = Outline1,
                )
            )
        }
    ) {}

    val kontext = androidx.compose.ui.platform.LocalContext.current
    var skryvat by remember {
        mutableStateOf(cz.promptlab.h3video.data.AppSettings(kontext).skryvatNavigaci)
    }
    SectionCard(
        title = t("Schovat navigační tlačítka"),
        subtitle = t("Víc místa na obrazovce; vytáhneš je přejetím zespodu"),
        trailing = {
            Switch(
                checked = skryvat,
                onCheckedChange = { zapnuto ->
                    skryvat = zapnuto
                    cz.promptlab.h3video.data.AppSettings(kontext).skryvatNavigaci = zapnuto

                    (kontext as? android.app.Activity)?.let { a ->
                        val rizeni = androidx.core.view.WindowCompat
                            .getInsetsController(a.window, a.window.decorView)
                        rizeni.systemBarsBehavior = androidx.core.view
                            .WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        val lista = androidx.core.view.WindowInsetsCompat.Type.navigationBars()
                        if (zapnuto) rizeni.hide(lista) else rizeni.show(lista)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Violet,
                    uncheckedTrackColor = Surface2,
                    uncheckedBorderColor = Outline1,
                )
            )
        }
    ) {
    }
}

@Composable
private fun OblastData(vm: MainViewModel) {
    val autoSave by vm.autoSave.collectAsStateWithLifecycle()
    val velkeNaDatech by vm.velkeNaDatech.collectAsStateWithLifecycle()
    SectionCard(
        title = t("Velké výsledky přes mobilní data"),
        trailing = {
            Switch(
                checked = velkeNaDatech,
                onCheckedChange = { vm.setVelkeNaDatech(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Violet,
                    uncheckedTrackColor = Surface2,
                    uncheckedBorderColor = Outline1,
                )
            )
        }
    ) {}

    SectionCard(
        title = t("Ukládat vše do telefonu"),
        subtitle = t("Normálně vypnuté – stahuješ si jen to, co chceš"),
        trailing = {
            Switch(
                checked = autoSave,
                onCheckedChange = { vm.autoSaveToGallery = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Violet,
                    uncheckedTrackColor = Surface2,
                    uncheckedBorderColor = Outline1,
                )
            )
        }
    ) {
        Spacer(Modifier.height(10.dp))

        var dohrano by remember { mutableStateOf<Int?>(null) }
        OutlineButton(t("Doplnit chybějící výstupy do telefonu")) {
            vm.saveAllToGallery { dohrano = it }
        }
        dohrano?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                if (it == 0) t("Nic nechybělo.")
                else t("Uloženo: %d").format(it),
                style = MaterialTheme.typography.bodySmall, color = Ok
            )
        }
    }
}

@Composable
private fun OblastAktualizace(vm: MainViewModel) {

    val crash by vm.crash.collectAsStateWithLifecycle()
    crash?.let { text ->
        SectionCard(
            title = t("Appka naposledy spadla"),
            subtitle = t("Tohle pošli vývojáři, je v tom příčina")
        ) {
            Column {
                Text(
                    text.take(1500),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMid,
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                )
                Spacer(Modifier.height(12.dp))
                OutlineButton(t("Zahodit výpis"), modifier = Modifier.fillMaxWidth()) {
                    vm.clearCrash()
                }
            }
        }
    }

    UpdateCard(vm)
}

@Composable
fun VysledekRamecek(ok: Boolean, text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background((if (ok) Ok else Danger).copy(alpha = .08f))
            .border(1.dp, (if (ok) Ok else Danger).copy(alpha = .25f), RoundedCornerShape(14.dp))
            .padding(13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            null, Modifier.size(18.dp), if (ok) Ok else Danger
        )
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextMid)
    }
}

@Composable
private fun UpdateCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    val state by vm.update.collectAsStateWithLifecycle()
    val poznamka by vm.updatePoznamka.collectAsStateWithLifecycle()

    val token by vm.token.collectAsStateWithLifecycle()
    var showToken by remember { mutableStateOf(false) }

    SectionCard(
        title = t("Aktualizace"),
        stav = t("Verze %s (sestavení %d)").format(vm.versionName, vm.versionCode)
    ) {
        Column {
            if (showToken || token.isNotBlank()) {
                DarkTextField(
                    value = token,
                    onValueChange = { vm.setToken(it) },
                    placeholder = "GitHub token",
                    minHeight = 58.dp,
                    singleLine = true,
                    secret = true,
                )
                Spacer(Modifier.height(10.dp))
                GradientButton(t("Uložit a zkontrolovat")) { vm.saveToken(); showToken = false }
                Spacer(Modifier.height(14.dp))
            }

            when (val s = state) {
                is UpdateState.Available -> Column {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Cyan.copy(alpha = .08f))
                            .border(1.dp, Cyan.copy(alpha = .25f), RoundedCornerShape(14.dp))
                            .padding(13.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.NewReleases, null, Modifier.size(18.dp), Cyan)
                        Column {
                            Text(
                                t("Je k dispozici %s").format(s.info.versionName),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (s.info.notes.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    s.info.notes,
                                    style = MaterialTheme.typography.bodySmall, color = TextMid
                                )
                            }
                            if (s.info.sizeBytes > 0) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "%.1f MB".format(s.info.sizeBytes / 1_048_576f),
                                    style = MaterialTheme.typography.bodySmall, color = TextLow
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    GradientButton(t("Stáhnout a nainstalovat")) { vm.downloadUpdate(s.info) }
                }

                is UpdateState.Downloading -> Column {
                    Text(
                        t("Stahuji… %d %%").format((s.progress * 100).toInt()),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { s.progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = Cyan,
                        trackColor = Outline1,
                    )
                }

                is UpdateState.Ready -> Column {
                    Text(
                        t("Staženo. Android se teď zeptá na potvrzení instalace."),
                        style = MaterialTheme.typography.bodySmall, color = TextMid
                    )
                    Spacer(Modifier.height(12.dp))
                    GradientButton(t("Nainstalovat %s").format(s.info.versionName)) {
                        if (UpdateChecker.canInstall(ctx)) {
                            ctx.startActivity(UpdateChecker.installIntent(ctx, s.apk))
                        } else {

                            ctx.startActivity(UpdateChecker.unknownSourcesIntent(ctx))
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    poznamka?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = TextMid)
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlineButton(t("Zkontrolovat znovu"), modifier = Modifier.fillMaxWidth()) {
                        vm.checkUpdate()
                    }
                }

                is UpdateState.Failed -> Column {
                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = Danger)
                    Spacer(Modifier.height(12.dp))
                    OutlineButton(t("Zkusit znovu"), modifier = Modifier.fillMaxWidth()) {
                        vm.checkUpdate()
                    }
                }

                UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                    Text(
                        t("  Hledám novou verzi…"),
                        style = MaterialTheme.typography.bodySmall, color = TextMid
                    )
                }

                UpdateState.UpToDate -> Column {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, null, Modifier.size(18.dp), Ok)
                        Text(
                            t("Máš nejnovější verzi."),
                            style = MaterialTheme.typography.bodySmall, color = TextMid
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlineButton(t("Zkontrolovat znovu"), modifier = Modifier.fillMaxWidth()) {
                        vm.checkUpdate()
                    }
                }

                UpdateState.Idle -> OutlineButton(
                    t("Zkontrolovat aktualizace"),
                    modifier = Modifier.fillMaxWidth()
                ) { vm.checkUpdate() }
            }

            if (token.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    t("Přejít na veřejná vydání"),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextLow,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clickable { vm.setToken(""); vm.saveToken(); showToken = false }
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun Step(number: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(50))
                .background(Surface1)
                .border(1.dp, Outline1, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.labelMedium, color = Cyan)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextMid)
    }
}

@Composable
private fun KartyVAplikaci(vm: MainViewModel) {
    val skryteKarty by vm.skryteKarty.collectAsStateWithLifecycle()
    val skryteVolby by vm.skryteVolby.collectAsStateWithLifecycle()
    val ucinne by vm.skryteKartyUcinne.collectAsStateWithLifecycle()
    val stav by vm.stavVoleb.collectAsStateWithLifecycle()
    val kontroluje by vm.kontrolaVoleb.collectAsStateWithLifecycle()
    val chyba by vm.kontrolaVolebChyba.collectAsStateWithLifecycle()
    SkladaciSekce(
        title = t("Karty v aplikaci"),
        souhrn = cz.promptlab.h3video.data.Nastroj.entries.let { k ->
            t("Zobrazeno %d z %d").format(k.count { it.viditelne(ucinne).isNotEmpty() }, k.size)
        },
        klic = "nastaveni-karty",
    ) {

        if (vm.settings.serverPocket) {
            Text(
                t("Výběr karet je společný pro appku i web na tomto počítači."),
                style = MaterialTheme.typography.bodySmall, color = TextLow,
            )
        }
        cz.promptlab.h3video.data.Skupina.entries.forEach { sk ->
            SectionCard(title = sk.title) {
                Column {
                    sk.nastroje.forEach { n ->

                        if (n.karty.size > 1) Text(
                            n.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextMid,
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp),
                        )
                        n.karty.forEach { karta ->
                            RadekKarty(vm, karta, skryteKarty, skryteVolby, ucinne, stav)
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineButton(
                if (kontroluje) t("Zjišťuji modely na serveru…") else t("Zkontrolovat modely na serveru"),
                modifier = Modifier.fillMaxWidth(),
                color = Cyan,
                enabled = !kontroluje,
            ) { vm.zkontrolujVolby() }
            chyba?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Amber) }
            val chybiViditelne = stav?.filter { (k, v) -> !v.naServeru && k !in skryteVolby }.orEmpty()
            if (chybiViditelne.isNotEmpty()) {
                OutlineButton(
                    t("Nechat jen to, co server má"),
                    modifier = Modifier.fillMaxWidth(),
                ) { vm.nechatJenCoServerMa() }
            }
            if (skryteKarty.isNotEmpty() || skryteVolby.isNotEmpty()) {
                OutlineButton(t("Zobrazit všechny"), modifier = Modifier.fillMaxWidth()) {
                    vm.zobrazitVsechnyKarty()
                }
            }
        }
    }
}

@Composable
private fun RadekKarty(
    vm: MainViewModel,
    karta: cz.promptlab.h3video.data.Mode,
    skryteKarty: Set<cz.promptlab.h3video.data.Mode>,
    skryteVolby: Set<String>,
    ucinne: Set<cz.promptlab.h3video.data.Mode>,
    stav: Map<String, MainViewModel.StavVolby>?,
) {
    val volby = cz.promptlab.h3video.data.VolbyKaret.proKartu(karta)
    var rozbaleno by androidx.compose.runtime.saveable.rememberSaveable(karta.name) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val zapnute = volby.count { it.klic !in skryteVolby }
    val stavKarty = when {
        karta in ucinne -> androidx.compose.ui.state.ToggleableState.Off
        volby.isNotEmpty() && zapnute < volby.size -> androidx.compose.ui.state.ToggleableState.Indeterminate
        else -> androidx.compose.ui.state.ToggleableState.On
    }

    val zapnout = stavKarty != androidx.compose.ui.state.ToggleableState.On
    val jdeZmenit = zapnout || cz.promptlab.h3video.data.lzeSkryt(ucinne, karta)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                if (volby.isNotEmpty()) rozbaleno = !rozbaleno
                else if (jdeZmenit) vm.nastavViditelnostKarty(karta, zapnout)
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.TriStateCheckbox(
            state = stavKarty,
            onClick = { if (jdeZmenit) vm.nastavViditelnostKarty(karta, zapnout) },
            enabled = jdeZmenit,
        )
        Column(Modifier.weight(1f)) {
            Text(
                karta.volba,
                style = MaterialTheme.typography.bodyLarge,
                color = if (karta in ucinne) TextMid else TextHi,
            )
            if (volby.isNotEmpty()) Text(
                t("%d z %d").format(if (karta in skryteKarty) 0 else zapnute, volby.size),
                style = MaterialTheme.typography.bodySmall,
                color = TextLow,
            )
        }
        if (volby.isNotEmpty()) Icon(
            if (rozbaleno) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (rozbaleno) t("Sbalit") else t("Rozbalit"),
            tint = TextMid,
            modifier = Modifier.padding(end = 8.dp),
        )
    }
    if (rozbaleno) volby.forEach { v ->
        val zapnuta = v.klic !in skryteVolby && karta !in skryteKarty
        val jdeVypnout = !zapnuta || run {
            val nove = cz.promptlab.h3video.data.VolbyKaret.ucinneSkryte(skryteKarty, skryteVolby + v.klic)
            !cz.promptlab.h3video.data.NABIZENE_KARTY.all { it in nove }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 32.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = jdeVypnout) { vm.nastavVolbu(v, !zapnuta) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Checkbox(
                checked = zapnuta,
                onCheckedChange = { vm.nastavVolbu(v, it) },
                enabled = jdeVypnout,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    v.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (zapnuta) TextHi else TextMid,
                )
                stav?.get(v.klic)?.let { st ->
                    val (text, barva) = when {
                        st.naServeru -> t("na serveru") to Ok
                        st.chybiSoubory.isEmpty() -> t("chybí doplněk ComfyUI") to Amber
                        st.gb > 0.0 -> t("chybí %s GB").format(
                            (if (st.gb >= 10) "%.0f" else "%.1f").format(st.gb) + if (st.neznamaVelikost) "+" else ""
                        ) to Amber
                        else -> t("chybí %d souborů").format(st.chybiSoubory.size) to Amber
                    }
                    Text(text, style = MaterialTheme.typography.bodySmall, color = barva)
                }
            }
        }
    }
}

@Composable
private fun VolbaVzhledu(vm: MainViewModel) {
    val ted = cz.promptlab.h3video.ui.theme.Vzhled.motiv
    SectionCard(title = t("Vzhled"), stav = ted.nazev) {

        androidx.compose.foundation.layout.BoxWithConstraints {
            val sloupcu = if (maxWidth < 330.dp) 2 else 3
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cz.promptlab.h3video.ui.theme.Motiv.entries.chunked(sloupcu).forEach { radek ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        radek.forEach { m -> VzorekVzhledu(vm, m, m == ted, Modifier.weight(1f)) }
                        repeat(sloupcu - radek.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VzorekVzhledu(
    vm: MainViewModel,
    m: cz.promptlab.h3video.ui.theme.Motiv,
    vybrany: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                if (vybrany) 2.dp else 1.dp,
                if (vybrany) m.primary else Outline1,
                RoundedCornerShape(14.dp),
            )
            .clickable { vm.nastavVzhled(m) }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(m.bg)
                .padding(6.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(m.surface1)
                    .border(1.dp, m.outline, RoundedCornerShape(5.dp))
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(m.cta))
            )
        }

        if (' ' in m.nazev) Text(
            m.nazev,
            style = MaterialTheme.typography.labelMedium,
            color = if (vybrany) TextHi else TextMid,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        ) else TextVesel(
            m.nazev,
            style = MaterialTheme.typography.labelMedium,
            color = if (vybrany) TextHi else TextMid,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
fun PodpisPromptLab() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("PocketComfy", style = MaterialTheme.typography.titleLarge, color = TextHi)
        Text(
            t("vytvořil PromptLab"),
            fontFamily = cz.promptlab.h3video.ui.theme.JetBrainsMono,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            color = cz.promptlab.h3video.ui.theme.Vzhled.motiv.popisekBarva,
        )
        androidx.compose.material3.TextButton(onClick = {
            runCatching {
                ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://promptlab.cz"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }) { Text("promptlab.cz", color = Cyan) }
    }
}
