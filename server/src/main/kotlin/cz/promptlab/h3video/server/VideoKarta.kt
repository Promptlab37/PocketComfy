package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.ThreeStepBuilder
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.LoraEntry
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.Pozornost
import org.json.JSONArray
import org.json.JSONObject

object VideoKarta {

    data class Pozadavek(
        val zadani: String,
        val sekundy: Double,
        val pomer: Aspect,
        val seed: Long,
        val rychlaPozornost: Boolean = true,
        val lory: List<LoraEntry> = emptyList(),
        val reference: List<String> = emptyList(),
    ) {
        companion object {

            fun z(j: JSONObject): Pozadavek {
                val zadani = j.optString("zadani").trim()
                if (zadani.isEmpty()) throw ChybaZadani("Napiš, co se má ve videu dít (chybí „zadani“).")
                val sekundy = j.optDouble("sekundy", GenParams().seconds.toDouble())
                if (sekundy.isNaN() || sekundy < ThreeStepBuilder.MIN_SEKUND || sekundy > ThreeStepBuilder.MAX_SEKUND)
                    throw ChybaZadani("Délka musí být ${ThreeStepBuilder.MIN_SEKUND.toInt()}–${ThreeStepBuilder.MAX_SEKUND.toInt()} s.")
                val pomerText = j.optString("pomer", GenParams().aspect.label)
                val pomer = Aspect.entries.firstOrNull { it.label == pomerText }
                    ?: throw ChybaZadani("Neznámý poměr „$pomerText“; nabídka: ${Aspect.entries.joinToString { it.label }}.")
                val seed = Spolecne.seed(j)
                val lory = (j.optJSONArray("lory") ?: JSONArray()).let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        LoraEntry(name = it.optString("name"), strength = it.optDouble("strength", 0.8).toFloat())
                    }
                }
                val reference = (j.optJSONArray("reference") ?: JSONArray()).let { a ->
                    (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
                }
                if (reference.size > ThreeStepBuilder.MAX_REFERENCI)
                    throw ChybaZadani("Nejvýš ${ThreeStepBuilder.MAX_REFERENCI} fotky.")
                if (reference.any { it.contains("..") || it.startsWith("/") || it.contains('\\') })
                    throw ChybaZadani("Fotka musí být jméno souboru ve vstupní složce ComfyUI.")
                return Pozadavek(
                    zadani = zadani,
                    sekundy = sekundy,
                    pomer = pomer,
                    seed = seed,
                    rychlaPozornost = j.optBoolean("rychlaPozornost", GenParams().pozornost != Pozornost.PLNA),
                    lory = lory,
                    reference = reference,
                )
            }
        }
    }

    data class Vysledek(
        val graf: JSONObject, val poznamky: List<String>, val seed: Long, val sekundy: Double, val sirka: Int, val vyska: Int,
    ) {
        fun json(): JSONObject = JSONObject()
            .put("graf", graf)
            .put("poznamky", JSONArray(poznamky))
            .put("seed", seed)
            .put("sekundy", sekundy)
            .put("sirka", sirka)
            .put("vyska", vyska)
    }

    fun nabidka(): JSONObject {
        val n = ThreeStepBuilder.Nastaveni()
        val pomery = JSONArray()
        Aspect.entries.forEach { a ->
            val (_, konec) = ThreeStepBuilder.rozmery(a, n)
            pomery.put(JSONObject().put("id", a.label).put("title", a.comfyValue).put("sirka", konec.first).put("vyska", konec.second))
        }
        return JSONObject()
            .put("title", Mode.THREESTEP.title)
            .put("popis", Mode.THREESTEP.detail)
            .put("pomery", pomery)
            .put("vychoziPomer", GenParams().aspect.label)
            .put("sekundyMin", ThreeStepBuilder.MIN_SEKUND)
            .put("sekundyMax", ThreeStepBuilder.MAX_SEKUND)
            .put("vychoziSekundy", GenParams().seconds)
            .put("maxReferenci", ThreeStepBuilder.MAX_REFERENCI)
    }

    fun params(p: Pozadavek): GenParams = GenParams(
        mode = Mode.THREESTEP,
        prompt = p.zadani,
        seconds = Math.round(p.sekundy).toInt(),
        aspect = p.pomer,
        seed = p.seed,
        randomSeed = false,
        pozornost = if (p.rychlaPozornost) GenParams().pozornost.takeIf { it != Pozornost.PLNA } ?: Pozornost.KITCHEN
        else Pozornost.PLNA,
        extraLoras = p.lory,
    )

    fun graf(p: Pozadavek, uzly: UzlyServeru?): Vysledek {
        val params = params(p)
        val hotovo = StareCesty.postav(ZadaniBehu(params), NahraneSoubory(obrazky = p.reference), uzly)
        val (_, konec) = ThreeStepBuilder.rozmery(p.pomer, ThreeStepBuilder.Nastaveni.z(params))
        return Vysledek(hotovo.graf, hotovo.poznamky, p.seed, params.seconds.toDouble(), konec.first, konec.second)
    }
}
