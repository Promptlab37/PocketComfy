package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.data.t
import org.json.JSONObject

class SbMistniChyba(val proUzivatele: String, pricina: Throwable? = null) : Exception(proUzivatele, pricina)

class SbMistniUloha(
    val id: String? = null,
    val zalozena: (String) -> Unit = {},
    val poznamka: (String?) -> Unit = {},
) {
    companion object {
        val NOVA = SbMistniUloha()
    }
}

interface SbMistniPocitac {
    suspend fun scenar(text: String, policek: Int, jmena: List<String>, uloha: SbMistniUloha = SbMistniUloha.NOVA): SbMistniScenar
    suspend fun plan(scenar: SbMistniScenar, uloha: SbMistniUloha = SbMistniUloha.NOVA): SbMistniPlan
    suspend fun preklad(veta: String, uloha: SbMistniUloha = SbMistniUloha.NOVA): String

    suspend fun uvolni() {}
}

interface SbMistniKresleni {

    suspend fun nahraj(png: ByteArray, jmeno: String): String

    suspend fun nakresli(graf: JSONObject, uloha: SbMistniUloha = SbMistniUloha.NOVA, postup: (Float) -> Unit): ByteArray

    fun dekoduj(png: ByteArray): SbMistniObraz
    fun zakoduj(obraz: SbMistniObraz): ByteArray
}

sealed class SbMistniFaze {
    object Scenar : SbMistniFaze()
    object Plan : SbMistniFaze()
    data class Postavy(val kolikata: Int, val z: Int) : SbMistniFaze()
    object Arch : SbMistniFaze()
    object Preklad : SbMistniFaze()
    data class Oprava(val policko: Int) : SbMistniFaze()

    val text: String
        get() = when (this) {
            Scenar -> t("Píšu scénář")
            Plan -> t("Píšu plán políček")
            is Postavy -> t("Kreslím postavy %d/%d").format(kolikata, z)
            Arch -> t("Kreslím list")
            Preklad -> t("Překládám opravu")
            is Oprava -> t("Kreslím opravu políčka %d").format(policko)
        }
}

class SbMistniRetez(
    private val pocitac: SbMistniPocitac,
    private val kresleni: SbMistniKresleni,
    private val oprava: SbMistniOprava = SbMistniOpravaQwen,
) {

    class Nakresleno(val list: ByteArray, val fotky: Map<String, ByteArray>, val zadani: String, val w: Int, val h: Int)

    class Opraveno(val pred: ByteArray, val po: ByteArray, val list: ByteArray, val pokyn: String)

    suspend fun navrhni(
        zadani: String, mrizka: SbMistniMrizka, jmena: List<String>, hlas: (SbMistniFaze) -> Unit,
        scenarUloha: SbMistniUloha = SbMistniUloha.NOVA, scenarHotov: (SbMistniScenar) -> Unit = {},
        planUloha: SbMistniUloha = SbMistniUloha.NOVA,
    ): SbMistniPlan {
        if (zadani.trim().length > SbMistniScenar.MAX_ZADANI) throw SbMistniChyba(
            t("Zadání je moc dlouhé (%d znaků). Nejvýš jich smí být %d, zkrať ho prosím.").format(zadani.trim().length, SbMistniScenar.MAX_ZADANI))
        hlas(SbMistniFaze.Scenar)
        val scenar = pocitac.scenar(zadani.trim(), mrizka.policek, jmena.map { it.trim() }.filter { it.isNotEmpty() }.distinct(), scenarUloha)
        scenarHotov(scenar)
        return planZeScenare(scenar, mrizka, hlas, planUloha)
    }

    suspend fun planZeScenare(
        scenar: SbMistniScenar, mrizka: SbMistniMrizka, hlas: (SbMistniFaze) -> Unit, planUloha: SbMistniUloha = SbMistniUloha.NOVA,
    ): SbMistniPlan {
        if (scenar.panels.size != mrizka.policek) throw SbMistniChyba(
            t("Scénář má %d políček místo %d. Zkus to znovu.").format(scenar.panels.size, mrizka.policek))
        if (scenar.people.isEmpty()) throw SbMistniChyba(t("Ve scénáři není žádná postava. Napiš, kdo v příběhu je."))
        hlas(SbMistniFaze.Plan)
        return overPlan(pocitac.plan(scenar, planUloha), mrizka)
    }

    suspend fun prepis(
        plan: SbMistniPlan, prepsane: Map<Int, String>, mrizka: SbMistniMrizka, hlas: (SbMistniFaze) -> Unit,
        cizi: (Map<Int, List<String>>) -> Unit = {}, uloha: SbMistniUloha = SbMistniUloha.NOVA,
    ): SbMistniPlan {
        val zmeny = prepsane.filter { (i, r) -> i in plan.scenar.indices && r.trim().isNotEmpty() && r.trim() != plan.scenar[i].trim() }
        if (zmeny.isEmpty()) return plan
        hlas(SbMistniFaze.Plan)
        val scenar = SbMistniScenar(
            plan.people.map { it.copy(marks = "") },
            plan.scenar.mapIndexed { i, r -> zmeny[i]?.trim() ?: r },

            layout = plan.layout, objects = "",
        )
        val novy = overPlan(pocitac.plan(scenar, uloha), mrizka)
        zmeny.keys.sorted().mapNotNull { i -> novy.panels[i].cizi.takeIf { it.isNotEmpty() }?.let { i + 1 to it } }.toMap()
            .takeIf { it.isNotEmpty() }?.let(cizi)

        return plan.sPrepsanymi(novy.copy(scenar = scenar.panels), zmeny.keys)
    }

    private fun overPlan(plan: SbMistniPlan, mrizka: SbMistniMrizka): SbMistniPlan {
        if (plan.panels.size != mrizka.policek) throw SbMistniChyba(
            t("Plán má %d políček místo %d. Zkus to znovu.").format(plan.panels.size, mrizka.policek))
        return plan
    }

    suspend fun nakresli(
        plan: SbMistniPlan, mrizka: SbMistniMrizka, format: SbMistniFormat, fotky: Map<String, ByteArray>,
        seed: Long, lora: String, sila: Float,

        postavaHotova: (String, ByteArray) -> Unit = { _, _ -> },

        listUloha: SbMistniUloha = SbMistniUloha.NOVA,

        odUzivatele: Set<String> = emptySet(),
        hlas: (SbMistniFaze, Float) -> Unit,
    ): Nakresleno {
        overPlan(plan, mrizka)
        val klice = odUzivatele.map { klicJmena(it) }.toSet()
        val zadani = SbMistniZadani.ucitel(
            mrizka, format, plan, plan.people.map { it.name },
            bezPopisu = plan.people.map { it.name }.filter { klicJmena(it) in klice }.toSet(),
        )
        val (w, h) = SbMistniZadani.platno(mrizka, format)
        val vse = LinkedHashMap<String, ByteArray>()
        if (listUloha.id != null) {
            plan.people.forEach { p -> fotkaPro(p.name, fotky)?.let { vse[p.name] = it } }
            hlas(SbMistniFaze.Arch, 0f)
            val list = kresleni.nakresli(JSONObject(), listUloha) { hlas(SbMistniFaze.Arch, it) }
            return Nakresleno(list, vse, zadani, w, h)
        }

        uvolniModel()
        val chybi = plan.people.filter { fotkaPro(it.name, fotky) == null }
        var kolikata = 0
        plan.people.forEachIndexed { k, p ->
            val hotova = fotkaPro(p.name, fotky)
            vse[p.name] = hotova ?: run {
                kolikata++
                val faze = SbMistniFaze.Postavy(kolikata, chybi.size)
                hlas(faze, 0f)
                kresleni.nakresli(
                    SbMistniZadani.graf(SbMistniZadani.promptPostavy(p), SbMistniZadani.POSTAVA_W, SbMistniZadani.POSTAVA_H,
                        SbMistniZadani.seedPostavy(k), emptyList()),
                ) { hlas(faze, it) }.also { postavaHotova(p.name, it) }
            }
        }
        hlas(SbMistniFaze.Arch, 0f)

        val jmena = plan.people.map { p -> vse.getValue(p.name).let { kresleni.nahraj(it, jmenoPodleObsahu(it)) } }
        val list = kresleni.nakresli(SbMistniZadani.graf(zadani, w, h, seed, jmena, lora, sila), listUloha) { hlas(SbMistniFaze.Arch, it) }
        return Nakresleno(list, vse, zadani, w, h)
    }

    private suspend fun uvolniModel() {
        try {
            pocitac.uvolni()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {

        }
    }

    suspend fun oprav(
        list: ByteArray, mrizka: SbMistniMrizka, policko: Int, veta: String, seed: Long,

        kresleniUloha: SbMistniUloha = SbMistniUloha.NOVA,
        hlas: (SbMistniFaze, Float) -> Unit,
    ): Opraveno {
        require(policko in 1..mrizka.policek) { "políčko $policko na listu není" }
        if (veta.isBlank() && kresleniUloha.id == null) throw SbMistniChyba(t("Napiš, co se má v políčku změnit."))
        val obraz = kresleni.dekoduj(list)
        val rez = SbMistniObraz.rezy(obraz.w, obraz.h, mrizka.sloupcu, mrizka.radku)[policko - 1]
        val pred = obraz.vyrez(rez)
        val faze = SbMistniFaze.Oprava(policko)
        val (pokyn, nakreslene) = if (kresleniUloha.id != null) {
            hlas(faze, 0f)
            "" to kresleni.nakresli(JSONObject(), kresleniUloha) { hlas(faze, it) }
        } else {
            hlas(SbMistniFaze.Preklad, 0f)
            val pokyn = oprava.pokyn(pocitac.preklad(veta.trim()))
            uvolniModel()
            hlas(faze, 0f)
            val (w, h) = oprava.vstup(pred.w, pred.h)
            val vstup = kresleni.zakoduj(pred.naVelikost(w, h))
            val nahrany = kresleni.nahraj(vstup, jmenoPodleObsahu(vstup, "sbmistne_oprava_"))
            pokyn to kresleni.nakresli(oprava.graf(nahrany, pokyn, seed), kresleniUloha) { hlas(faze, it) }
        }
        val po = kresleni.dekoduj(nakreslene).naVelikost(pred.w, pred.h)
        return Opraveno(kresleni.zakoduj(pred), kresleni.zakoduj(po), kresleni.zakoduj(obraz.sVlozenym(rez, po)), pokyn)
    }

    companion object {

        fun jmenoPodleObsahu(data: ByteArray, predpona: String = "sbmistne_"): String =
            predpona + java.security.MessageDigest.getInstance("SHA-1").digest(data).take(10).joinToString("") { "%02x".format(it) } + ".png"

        fun klicJmena(jmeno: String): String = jmeno.trim().lowercase()

        fun fotkaPro(jmeno: String, fotky: Map<String, ByteArray>): ByteArray? =
            fotky[jmeno] ?: fotky.entries.firstOrNull { klicJmena(it.key) == klicJmena(jmeno) }?.value
    }
}
