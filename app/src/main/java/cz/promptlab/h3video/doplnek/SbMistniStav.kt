package cz.promptlab.h3video.doplnek

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.sbmistne.SbMistniFormat
import cz.promptlab.h3video.sbmistne.SbMistniMrizka
import cz.promptlab.h3video.sbmistne.SbMistniPlan
import cz.promptlab.h3video.sbmistne.SbMistniRetez
import cz.promptlab.h3video.sbmistne.SbMistniScenar
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class SbMistniStav(
    val zadani: String = "",
    val mrizka: SbMistniMrizka = SbMistniMrizka.M3X3,
    val format: SbMistniFormat = SbMistniFormat.NAVYSKU,
    val osoby: List<Osoba> = emptyList(),
    val ukazatPlan: Boolean = true,
    val nahodnySeed: Boolean = true,
    val seed: Long = 101L,
    val sila: Float = 1.0f,
    val plan: SbMistniPlan? = null,

    val prepsane: Map<Int, String> = emptyMap(),

    val reference: Map<String, String> = emptyMap(),

    val list: String = "",
    val listSeed: Long = 0L,
    val oprava: Oprava? = null,

    val opraveno: Boolean = false,

    val prirazeni: Map<String, String> = emptyMap(),

    val rozdelano: Rozdelano? = null,
) {

    data class Osoba(val id: String, val jmeno: String = "", val fotka: String = "")

    data class Oprava(
        val policko: Int, val pred: String, val po: String, val list: String,

        val prelozil: String = "",
    )

    data class Rozdelano(
        val akce: String, val krok: String = "", val uloha: String = "", val scenar: String = "",
        val policko: Int = 0, val veta: String = "", val seed: Long = 0L, val novySeed: Boolean = false,

        val pise: String = "",
    ) {
        fun doJson(): JSONObject = JSONObject().put("akce", akce).put("krok", krok).put("uloha", uloha).put("scenar", scenar)
            .put("policko", policko).put("veta", veta).put("seed", seed).put("novySeed", novySeed)
            .put("pise", pise)

        companion object {
            const val NAVRH = "navrh"
            const val KRESLI = "kresli"
            const val OPRAVA = "oprava"

            fun zJson(j: JSONObject): Rozdelano? = Rozdelano(
                j.optString("akce"), j.optString("krok"), j.optString("uloha"), j.optString("scenar"),
                j.optInt("policko"), j.optString("veta"), j.optLong("seed"), j.optBoolean("novySeed"),
                j.optString("pise"),
            ).takeIf { it.akce in setOf(NAVRH, KRESLI, OPRAVA) }
        }
    }

    enum class Krok { ZADANI, PLAN, LIST }

    val krok: Krok
        get() = when {
            list.isNotEmpty() -> Krok.LIST
            plan != null -> Krok.PLAN
            else -> Krok.ZADANI
        }

    fun radek(i: Int): String = prepsane[i] ?: plan?.scenar?.getOrNull(i).orEmpty()

    fun bezPlanu(): SbMistniStav = copy(
        plan = null, prepsane = emptyMap(), reference = emptyMap(), list = "", listSeed = 0L, oprava = null,
        opraveno = false, prirazeni = emptyMap(),
    )

    fun coChybi(): String? {
        val jmena = osoby.map { SbMistniRetez.klicJmena(it.jmeno) }
        val navic = zadani.trim().length - SbMistniScenar.MAX_ZADANI
        return when {
            zadani.isBlank() -> t("Napiš, co se má ve storyboardu stát.")
            navic > 0 -> t("Zadání je o %d znaků delší, než počítač zvládne (nejvýš %d). Zkrať ho.").format(navic, SbMistniScenar.MAX_ZADANI)
            jmena.any { it.isEmpty() } -> t("Doplň jméno postavy, nebo ji odeber.")
            jmena.distinct().size != jmena.size -> t("Dvě postavy mají stejné jméno.")
            else -> null
        }
    }

    private fun jmenoVPlanu(o: Osoba): String? {
        val lide = plan?.people.orEmpty().map { it.name }
        prirazeni[o.id]?.let { rucni -> return lide.firstOrNull { it == rucni } }
        return lide.firstOrNull { SbMistniRetez.klicJmena(it) == SbMistniRetez.klicJmena(o.jmeno) }
    }

    fun bezProtejsku(): List<Osoba> =
        if (plan == null) emptyList() else osoby.filter { it.fotka.isNotEmpty() && prirazeni[it.id] != "" && jmenoVPlanu(it) == null }

    fun volnaJmena(pro: Osoba): List<String> {
        val obsazena = osoby.filter { it.id != pro.id && it.fotka.isNotEmpty() }.mapNotNull { jmenoVPlanu(it) }.toSet()
        return plan?.people.orEmpty().map { it.name }.filter { it !in obsazena }
    }

    fun fotkyProPlan(): Map<String, String> {
        val v = LinkedHashMap<String, String>()
        osoby.filter { it.fotka.isNotEmpty() }.forEach { o -> jmenoVPlanu(o)?.let { if (it !in v) v[it] = o.fotka } }
        return v
    }

    fun coChybiPredKreslenim(): String? = bezProtejsku().firstOrNull()?.let {
        t("Vyber v plánu, komu patří fotka postavy %s — scénář ji pojmenoval jinak.").format(it.jmeno.trim())
    }

    fun doJson(): JSONObject = JSONObject()
        .put("zadani", zadani).put("mrizka", mrizka.name).put("format", format.name)
        .put("osoby", JSONArray(osoby.map { JSONObject().put("id", it.id).put("jmeno", it.jmeno).put("fotka", it.fotka) }))
        .put("ukazatPlan", ukazatPlan).put("nahodnySeed", nahodnySeed).put("seed", seed).put("sila", sila.toDouble())
        .put("plan", plan?.doJson() ?: JSONObject.NULL)
        .put("prepsane", JSONObject().also { j -> prepsane.forEach { (i, r) -> j.put(i.toString(), r) } })
        .put("reference", JSONObject().also { j -> reference.forEach { (jmeno, f) -> j.put(jmeno, f) } })
        .put("list", list).put("listSeed", listSeed)
        .put("oprava", oprava?.let { JSONObject().put("policko", it.policko).put("pred", it.pred).put("po", it.po).put("list", it.list).put("prelozil", it.prelozil) } ?: JSONObject.NULL)
        .put("opraveno", opraveno)
        .put("prirazeni", JSONObject().also { j -> prirazeni.forEach { (id, jmeno) -> j.put(id, jmeno) } })
        .put("rozdelano", rozdelano?.doJson() ?: JSONObject.NULL)

    companion object {
        const val MAX_OSOB = 4
        const val SILA_MIN = 0.5f
        const val SILA_MAX = 1.2f

        fun zJson(text: String, existuje: (String) -> Boolean = { File(it).isFile }): SbMistniStav = runCatching {
            val j = JSONObject(text)
            val mrizka = SbMistniMrizka.entries.firstOrNull { it.name == j.optString("mrizka") } ?: SbMistniMrizka.M3X3
            val plan = j.optJSONObject("plan")?.let { SbMistniPlan.zJson(it, mrizka.policek) }
            val list = j.optString("list").takeIf { plan != null && it.isNotEmpty() && existuje(it) }.orEmpty()
            val osoby = j.optJSONArray("osoby")?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                    Osoba(o.optString("id"), o.optString("jmeno"), o.optString("fotka").takeIf { f -> f.isNotEmpty() && existuje(f) }.orEmpty())
                }.filter { it.id.isNotEmpty() }
            }.orEmpty()
            SbMistniStav(
                zadani = j.optString("zadani"), mrizka = mrizka,
                format = SbMistniFormat.entries.firstOrNull { it.name == j.optString("format") } ?: SbMistniFormat.NAVYSKU,
                osoby = osoby.take(MAX_OSOB),
                ukazatPlan = j.optBoolean("ukazatPlan", true), nahodnySeed = j.optBoolean("nahodnySeed", true),
                seed = j.optLong("seed", 101L), sila = j.optDouble("sila", 1.0).toFloat().coerceIn(SILA_MIN, SILA_MAX),
                plan = plan,
                prepsane = if (plan == null) emptyMap() else j.optJSONObject("prepsane")?.let { p ->
                    p.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.takeIf { it in 0 until mrizka.policek }?.let { it to p.optString(k) } }.toMap()
                }.orEmpty(),
                reference = if (plan == null) emptyMap() else j.optJSONObject("reference")?.let { r ->
                    r.keys().asSequence().map { it to r.optString(it) }.filter { existuje(it.second) }.toMap()
                }.orEmpty(),
                list = list, listSeed = j.optLong("listSeed"),
                oprava = j.optJSONObject("oprava")?.takeIf { list.isNotEmpty() }?.let { o ->
                    Oprava(o.optInt("policko"), o.optString("pred"), o.optString("po"), o.optString("list"), o.optString("prelozil"))
                        .takeIf { it.policko in 1..mrizka.policek && existuje(it.pred) && existuje(it.po) && existuje(it.list) }
                },
                opraveno = list.isNotEmpty() && j.optBoolean("opraveno"),
                prirazeni = if (plan == null) emptyMap() else j.optJSONObject("prirazeni")?.let { p ->
                    val znama = osoby.map { it.id }.toSet()
                    p.keys().asSequence().filter { it in znama }.associateWith { p.optString(it) }
                }.orEmpty(),

                rozdelano = j.optJSONObject("rozdelano")?.let { Rozdelano.zJson(it) }?.takeIf { r ->
                    when (r.akce) {
                        Rozdelano.KRESLI -> plan != null
                        Rozdelano.OPRAVA -> list.isNotEmpty() && r.policko in 1..mrizka.policek
                        else -> true
                    }
                },
            )
        }.getOrDefault(SbMistniStav())
    }
}

class SbMistniSklad(private val slozka: File) {
    private val soubor = File(slozka, "stav.json")

    fun nacti(): SbMistniStav = runCatching { SbMistniStav.zJson(soubor.readText()) }.getOrDefault(SbMistniStav())

    fun uloz(stav: SbMistniStav) {
        runCatching {
            slozka.mkdirs()
            val docasny = File(slozka, "stav.json.part")
            docasny.writeText(stav.doJson().toString())
            if (!docasny.renameTo(soubor)) { docasny.copyTo(soubor, overwrite = true); docasny.delete() }
        }
    }

    fun novy(predpona: String, pripona: String = "png"): File {
        slozka.mkdirs()
        return File(slozka, "${predpona}_${cz.promptlab.h3video.util.jedinecnyCas()}.$pripona")
    }

    fun uklid(stav: SbMistniStav) {
        val drzi = buildSet {
            add(soubor.path)
            stav.osoby.forEach { add(it.fotka) }
            addAll(stav.reference.values)
            add(stav.list)
            stav.oprava?.let { add(it.pred); add(it.po); add(it.list) }
        }
        slozka.listFiles()?.forEach { f -> if (f.isFile && f.path !in drzi && System.currentTimeMillis() - f.lastModified() > 60_000) runCatching { f.delete() } }
    }
}
