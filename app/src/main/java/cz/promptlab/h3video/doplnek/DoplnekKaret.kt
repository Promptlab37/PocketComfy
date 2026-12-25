package cz.promptlab.h3video.doplnek

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.ui.OutlineButton
import cz.promptlab.h3video.ui.PillRow
import cz.promptlab.h3video.ui.SectionCard
import cz.promptlab.h3video.ui.theme.Amber
import cz.promptlab.h3video.ui.theme.Cyan
import cz.promptlab.h3video.ui.theme.TextLow

object DoplnekKaret {

    const val KARTA_MODELU = "sbmistne"

    const val KARTA_PISATELE = "pisatel"

    enum class Obsah {

        DOSAVADNI,

        NACITA,

        MISTNE,

        CHYBI,

        STARY_SERVER,

        NEODPOVIDA,

        ZJISTUJE,
    }

    fun obsah(nacteno: Boolean, mistne: Boolean, dostupnost: SbMistniBeh.Dostupnost?, bezOdpovedi: Boolean): Obsah = when {
        !nacteno -> Obsah.NACITA
        !mistne -> Obsah.DOSAVADNI
        dostupnost?.list == true -> Obsah.MISTNE
        dostupnost != null && dostupnost.duvod.isNotBlank() -> Obsah.CHYBI
        dostupnost != null -> Obsah.STARY_SERVER
        bezOdpovedi -> Obsah.NEODPOVIDA
        else -> Obsah.ZJISTUJE
    }

    @Composable
    private fun obsah(vm: MainViewModel): Obsah {
        SbMistniBeh.priprav(vm)
        val dostupnost by SbMistniBeh.dostupnost.collectAsStateWithLifecycle()
        val nacteno by SbMistniBeh.nacteno.collectAsStateWithLifecycle()
        val mistne by SbMistniBeh.mistne.collectAsStateWithLifecycle()
        val bezOdpovedi by SbMistniBeh.bezOdpovedi.collectAsStateWithLifecycle()
        return obsah(nacteno, mistne, dostupnost, bezOdpovedi)
    }

    @Composable
    fun prevzal(vm: MainViewModel): Boolean = obsah(vm) != Obsah.DOSAVADNI

    @Composable
    fun Volba(vm: MainViewModel) {
        SbMistniBeh.priprav(vm)
        val nacteno by SbMistniBeh.nacteno.collectAsStateWithLifecycle()
        val mistne by SbMistniBeh.mistne.collectAsStateWithLifecycle()
        val prubeh by SbMistniBeh.prubeh.collectAsStateWithLifecycle()
        if (!nacteno) return

        val modely by vm.modelyOtevreno.collectAsStateWithLifecycle()
        val modelyZavrene = modely == null
        LaunchedEffect(mistne, modelyZavrene) { if (mistne && modelyZavrene) SbMistniBeh.overDostupnost() }
        SectionCard(title = t("Způsob kreslení")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillRow(
                    items = listOf(false, true),
                    selected = mistne,
                    label = { if (it) t("Místně na počítači") + " · " + t("Experimentální") else t("Dosavadní způsob") },

                    onSelect = { if (prubeh == null) SbMistniBeh.zvolZpusob(it) },
                )
                Text(
                    if (mistne) t("Napíšeš příběh a počítač sám navrhne políčka i postavy a nakreslí celý list.")
                    else t("Popíšeš děj nebo políčka a list nakreslí model, který si vybereš."),
                    style = MaterialTheme.typography.labelMedium, color = TextLow,
                )
            }
        }
    }

    @Composable
    fun Karta(vm: MainViewModel) {
        when (obsah(vm)) {
            Obsah.DOSAVADNI -> Unit
            Obsah.NACITA -> Text(t("Načítám…"), style = MaterialTheme.typography.bodyMedium, color = TextLow)
            Obsah.MISTNE -> SbMistniKarta(vm)
            else -> Nedostupne(vm)
        }
    }

    @Composable
    fun Akce(vm: MainViewModel) {
        if (obsah(vm) == Obsah.MISTNE) SbMistniAkce(vm)
    }

    @Composable
    fun Nedostupne(vm: MainViewModel) {
        val stav = obsah(vm)
        val dostupnost by SbMistniBeh.dostupnost.collectAsStateWithLifecycle()
        SectionCard(title = t("Storyboard z příběhu na počítači"), trailing = { StitekExperimentalni() }) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    t("Napíšeš příběh a počítač z něj sám nakreslí celý storyboard. Zkušební funkce: některá políčka můžou vyjít s chybou, jdou opravit jednotlivě."),
                    style = MaterialTheme.typography.bodyMedium, color = TextLow,
                )
                when (stav) {
                    Obsah.CHYBI -> {
                        Text(dostupnost?.duvod.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Amber)
                        OutlineButton(t("Stáhnout, co chybí"), Modifier.fillMaxWidth(), color = Cyan) { vm.otevriModely(KARTA_MODELU) }
                    }
                    Obsah.STARY_SERVER -> {
                        Text(
                            t("PocketComfy na počítači tuhle funkci ještě neumí. Aktualizuj ho na počítači a zkus to znovu."),
                            style = MaterialTheme.typography.bodyMedium, color = Amber,
                        )
                        OutlineButton(t("Zkusit znovu"), Modifier.fillMaxWidth(), color = Cyan) { SbMistniBeh.overDostupnost() }
                    }
                    Obsah.NEODPOVIDA -> {
                        Text(
                            t("Počítač teď neodpovídá, takže nejde zjistit, jestli má všechno potřebné."),
                            style = MaterialTheme.typography.bodyMedium, color = Amber,
                        )
                        OutlineButton(t("Zkusit znovu"), Modifier.fillMaxWidth(), color = Cyan) { SbMistniBeh.overDostupnost() }
                    }
                    else -> Text(t("Zjišťuji, jestli má počítač všechno potřebné…"), style = MaterialTheme.typography.bodyMedium, color = TextLow)
                }
            }
        }
    }
}
