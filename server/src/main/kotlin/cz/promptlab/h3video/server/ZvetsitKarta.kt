package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.SmartUpscaleBuilder
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.UpscaleMetoda
import cz.promptlab.h3video.data.UpscaleScene
import org.json.JSONArray
import org.json.JSONObject

object ZvetsitKarta {

    val METODY = listOf(UpscaleMetoda.SEEDVR2, UpscaleMetoda.CHYTRE)

    const val DLAZDICE_PX = 3200

    fun id(m: UpscaleMetoda): String = m.name.lowercase()

    data class Pozadavek(
        val fotka: String,
        val metoda: UpscaleMetoda,
        val mrizka: String,
        val nasobek: Float,
        val seed: Long,
    ) {

        fun scena(): UpscaleScene = UpscaleScene(grid = mrizka, metoda = metoda, chytreNasobek = nasobek)

        companion object {

            fun z(j: JSONObject): Pozadavek {
                val fotka = Spolecne.fotka(j.optString("fotka"))
                if (fotka.isEmpty()) throw ChybaZadani("Vyber fotku, kterou chceš zvětšit (chybí „fotka“).")
                val metodaText = j.optString("metoda", id(UpscaleScene().metoda))
                val metoda = METODY.firstOrNull { id(it) == metodaText }
                    ?: throw ChybaZadani("Neznámá metoda „$metodaText“; nabídka: ${METODY.joinToString { id(it) }}.")
                val mrizka = j.optString("mrizka", UpscaleScene().grid)
                if (mrizka !in UpscaleScene.GRIDS)
                    throw ChybaZadani("Neznámá mřížka „$mrizka“; nabídka: ${UpscaleScene.GRIDS.joinToString()}.")
                val nasobek = j.optDouble("nasobek", UpscaleScene().chytreNasobek.toDouble()).toFloat()
                if (nasobek !in SmartUpscaleBuilder.NASOBKY)
                    throw ChybaZadani("Neznámý násobek „$nasobek“; nabídka: ${SmartUpscaleBuilder.NASOBKY.joinToString()}.")
                return Pozadavek(fotka, metoda, mrizka, nasobek, Spolecne.seed(j))
            }
        }
    }

    data class Vysledek(val graf: JSONObject, val poznamky: List<String>, val seed: Long, val metoda: UpscaleMetoda) {
        fun json(): JSONObject = JSONObject()
            .put("graf", graf)
            .put("poznamky", JSONArray(poznamky))
            .put("seed", seed)
            .put("metoda", id(metoda))
    }

    fun nabidka(): JSONObject {
        val metody = JSONArray()
        METODY.forEach { metody.put(JSONObject().put("id", id(it)).put("title", it.stitek).put("popis", it.popis)) }
        val mrizky = JSONArray()
        UpscaleScene.GRIDS.forEach { g ->
            val n = UpscaleScene(grid = g).tilesPerSide
            mrizky.put(JSONObject().put("id", g).put("strana", n * DLAZDICE_PX))
        }
        return JSONObject()
            .put("title", Mode.UPSCALE.title)
            .put("metody", metody)
            .put("vychoziMetoda", id(UpscaleScene().metoda))
            .put("mrizky", mrizky)
            .put("vychoziMrizka", UpscaleScene().grid)
            .put("nasobky", JSONArray(SmartUpscaleBuilder.NASOBKY.map { it.toDouble() }))
            .put("vychoziNasobek", UpscaleScene().chytreNasobek.toDouble())
    }

    fun graf(p: Pozadavek, uzly: UzlyServeru?): Vysledek {
        val z = ZadaniBehu(GenParams(mode = Mode.UPSCALE, seed = p.seed, randomSeed = false), upscaleScene = p.scena())
        val hotovo = StareCesty.postav(z, NahraneSoubory(obrazky = listOf(p.fotka)), uzly)
        return Vysledek(hotovo.graf, hotovo.poznamky, p.seed, p.metoda)
    }
}
