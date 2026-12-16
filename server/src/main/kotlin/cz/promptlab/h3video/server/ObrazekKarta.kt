package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.comfy.ZImageBuilder
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.EditLora
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Mode
import org.json.JSONArray
import org.json.JSONObject

class ChybaZadani(zprava: String, val kod: String? = null) : IllegalArgumentException(zprava)

object ObrazekKarta {

    val ODEBRANE_MODELY = setOf("klein", "ernie", "ming")

    data class Pozadavek(
        val zadani: String,
        val model: T2iModel,
        val pomer: Aspect,
        val seed: Long,
        val kroky: Int = 0,
        val cfg: Float = 0f,
        val lory: List<EditLora> = emptyList(),
        val flux3Pup: Boolean = true,
        val qwen21Vylepsit: Boolean = true,
        val qwen21Dvak: Boolean = false,
        val qwen21Detailer: Boolean = false,
        val obrazekVylepsit: Boolean = false,
    ) {

        fun params(): GenParams = GenParams(
            mode = Mode.IMAGE,
            prompt = zadani,
            aspect = pomer,
            seed = seed,
            randomSeed = false,
            zimageModel = model.id,
            zimageKroky = kroky,
            zimageCfg = cfg,
            imageLoras = mapOf(model.id to lory),
            flux3Pup = flux3Pup,
            qwen21Vylepsit = qwen21Vylepsit,
            qwen21Dvak = qwen21Dvak,
            qwen21Detailer = qwen21Detailer,
            obrazekVylepsit = obrazekVylepsit,
        )

        fun zadaniBehu(): ZadaniBehu = ZadaniBehu(params(), t2i = true)

        companion object {

            fun z(j: JSONObject): Pozadavek {
                val zadani = j.optString("zadani").trim()
                if (zadani.isEmpty()) throw ChybaZadani("Chybí „zadani“ (text zadání obrázku).")

                val modelId = j.optString("model", GenParams().zimageModel)
                    .let { if (it in ODEBRANE_MODELY) GenParams().zimageModel else it }
                val model = T2iModel.NABIDKA.firstOrNull { it.id == modelId }
                    ?: throw ChybaZadani("Neznámý model „$modelId“; nabídka: ${T2iModel.NABIDKA.joinToString { it.id }}.")
                val pomerText = j.optString("pomer", Aspect.LANDSCAPE_16_9.label)
                val pomer = Aspect.entries.firstOrNull { it.label == pomerText }
                    ?: throw ChybaZadani("Neznámý poměr „$pomerText“; nabídka: ${Aspect.entries.joinToString { it.label }}.")
                val lory = (j.optJSONArray("lory") ?: JSONArray()).let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        EditLora(it.optString("name"), it.optDouble("strength", 0.8).toFloat())
                    }
                }
                return Pozadavek(
                    zadani = zadani,
                    model = model,
                    pomer = pomer,
                    seed = Spolecne.seed(j),
                    kroky = j.optInt("kroky", 0).coerceAtLeast(0),
                    cfg = j.optDouble("cfg", 0.0).toFloat().coerceAtLeast(0f),
                    lory = lory,
                    flux3Pup = j.optBoolean("flux3Pup", true),
                    qwen21Vylepsit = j.optBoolean("qwen21Vylepsit", true),
                    qwen21Dvak = j.optBoolean("qwen21Dvak", false),
                    qwen21Detailer = j.optBoolean("qwen21Detailer", false),
                    obrazekVylepsit = j.optBoolean("obrazekVylepsit", false),
                )
            }
        }
    }

    data class Vysledek(val graf: JSONObject, val poznamky: List<String>, val seed: Long, val kroky: Int, val cfg: Float) {
        fun json(): JSONObject = JSONObject()
            .put("graf", graf)
            .put("poznamky", JSONArray(poznamky))
            .put("seed", seed)
            .put("kroky", kroky)
            .put("cfg", cfg.toDouble())
    }

    fun nabidka(): JSONObject {
        val modely = JSONArray()
        T2iModel.NABIDKA.forEach { m ->
            modely.put(JSONObject()
                .put("id", m.id)
                .put("title", m.stitek)
                .put("popis", m.popis)
                .put("podtitul", m.podtitul)
                .put("soubor", m.soubor)
                .put("kroky", m.kroky)
                .put("cfg", m.cfg.toDouble())
                .put("pomery", JSONArray(m.pomery.map { it.label })))
        }
        val pomery = JSONArray()
        Aspect.entries.forEach { a ->
            val (w, h) = ZImageBuilder.sizeFor(a)
            pomery.put(JSONObject().put("id", a.label).put("title", a.comfyValue).put("sirka", w).put("vyska", h))
        }
        return JSONObject()
            .put("modely", modely)
            .put("vychozi", GenParams().zimageModel)
            .put("pomery", pomery)
            .put("krokyMax", ZImageBuilder.KROKY_MAX)
            .put("cfgMax", ZImageBuilder.CFG_MAX.toDouble())
    }

    fun graf(p: Pozadavek, uzly: UzlyServeru?): Vysledek {
        val z = p.zadaniBehu()
        val hotovo = StareCesty.postav(z, NahraneSoubory(), uzly)

        val (kroky, cfg) = ZImageBuilder.vzorkovani(z.params)
        return Vysledek(hotovo.graf, hotovo.poznamky, p.seed, kroky, cfg)
    }
}
