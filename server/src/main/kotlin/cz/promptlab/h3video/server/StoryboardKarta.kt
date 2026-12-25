package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.PlatformaBehu
import cz.promptlab.h3video.beh.StavbaGrafu
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.ImagePromptBuilder
import cz.promptlab.h3video.comfy.SbListBuilder
import cz.promptlab.h3video.comfy.T2iModel
import cz.promptlab.h3video.comfy.ZImageBuilder
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.EditLora
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.SbList
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.runBlocking
import java.io.File

object StoryboardKarta {

    private val MODEL = T2iModel.STORYBOARD

    const val KOD_NAVRH_BEZ_ZABERU = "navrh_bez_zaberu"

    data class PozadavekNavrhu(val dej: String) {
        companion object {
            fun z(j: JSONObject): PozadavekNavrhu {
                val dej = j.optString("dej").trim()
                if (dej.isEmpty()) throw ChybaZadani("Napiš děj, ze kterého má storyboard vzniknout.")
                return PozadavekNavrhu(dej)
            }
        }
    }

    data class Pozadavek(
        val dej: String,

        val navrh: String,
        val pomer: Aspect,
        val seed: Long,
        val kroky: Int = 0,
        val cfg: Float = 0f,
        val lory: List<EditLora> = emptyList(),
    ) {
        companion object {
            fun z(j: JSONObject): Pozadavek {
                val dej = j.optString("dej").trim()
                if (dej.isEmpty()) throw ChybaZadani("Napiš děj, ze kterého má storyboard vzniknout.")
                val navrh = j.optString("navrh").trim()
                if (navrh.isEmpty()) throw ChybaZadani("Chybí „navrh“ (text návrhu záběrů z kroku 1).")
                val pomerText = j.optString("pomer", MODEL.pomerProBeh(GenParams().aspect).label)
                val pomer = MODEL.pomery.firstOrNull { it.label == pomerText }
                    ?: throw ChybaZadani("Neznámý poměr „$pomerText“; nabídka: ${MODEL.pomery.joinToString { it.label }}.")
                val lory = (j.optJSONArray("lory") ?: JSONArray()).let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        EditLora(it.optString("name"), it.optDouble("strength", 0.8).toFloat())
                    }
                }
                return Pozadavek(
                    dej = dej,
                    navrh = navrh,
                    pomer = pomer,
                    seed = Spolecne.seed(j),
                    kroky = j.optInt("kroky", 0).coerceIn(0, ZImageBuilder.KROKY_MAX),
                    cfg = j.optDouble("cfg", 0.0).toFloat().coerceIn(0f, ZImageBuilder.CFG_MAX),
                    lory = lory,
                )
            }
        }
    }

    data class Vysledek(
        val graf: JSONObject, val prompt: String, val seed: Long, val kroky: Int, val sirka: Int, val vyska: Int,
    ) {
        fun json(): JSONObject = JSONObject()
            .put("graf", graf)
            .put("poznamky", JSONArray())
            .put("prompt", prompt)
            .put("seed", seed)
            .put("kroky", kroky)
            .put("sirka", sirka)
            .put("vyska", vyska)
    }

    fun nabidka(): JSONObject {
        val pomery = JSONArray()
        MODEL.pomery.forEach { a ->
            val (w, h) = ZImageBuilder.rozmery(MODEL, a)
            pomery.put(JSONObject().put("id", a.label).put("title", a.comfyValue).put("sirka", w).put("vyska", h))
        }
        return JSONObject()
            .put("title", Mode.SBLIST.title)
            .put("popis", Mode.SBLIST.detail)
            .put("pomery", pomery)
            .put("vychoziPomer", MODEL.pomerProBeh(GenParams().aspect).label)
            .put("policek", SbList.POLICEK)
            .put("kroky", MODEL.kroky)
            .put("cfg", MODEL.cfg.toDouble())
            .put("cfgSLorou", ZImageBuilder.STORYBOARD_CFG_S_LORA.toDouble())
    }

    private class Zachyceno(val graf: JSONObject) : RuntimeException()

    fun navrh(p: PozadavekNavrhu, uzly: UzlyServeru?): JSONObject {
        val tol = StareCesty.TolerantniUzly(uzly)
        val zachyt = object : PlatformaBehu {
            override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String = throw Zachyceno(wf)
            override fun faze(poznamka: String?, postup: Float?) {}
            override fun rozmeryObrazku(f: File): Pair<Int, Int>? = null
        }
        val graf = try {
            runBlocking { StavbaGrafu.navrhniList(tol, zachyt, params(p.dej, MODEL.pomerProBeh(GenParams().aspect), 0L), emptyList()) }
            throw ChybaZadani("Návrh záběrů se nepodařilo připravit.")
        } catch (e: Zachyceno) {
            e.graf
        } catch (e: ComfyException) {
            if (tol.neodpovida) throw ChybaZadani("ComfyUI neodpovídá — návrh záběrů teď nejde připravit.")
            throw ChybaZadani(e.userMessage)
        }
        val llm = graf.getJSONObject(ImagePromptBuilder.N_LLM).getJSONObject("inputs")
        return JSONObject()
            .put("graf", graf)
            .put("uzelTextu", ImagePromptBuilder.N_PREVIEW)
            .put("model", graf.getJSONObject(ImagePromptBuilder.N_LOADER).getJSONObject("inputs").getString("model"))
            .put("seed", llm.getLong("seed"))
    }

    fun params(dej: String, pomer: Aspect, seed: Long, kroky: Int = 0, cfg: Float = 0f, lory: List<EditLora> = emptyList()) =
        GenParams(
            mode = Mode.SBLIST, prompt = dej, aspect = pomer, seed = seed, randomSeed = false,
            zimageModel = MODEL.id, zimageKroky = kroky, zimageCfg = cfg, imageLoras = mapOf(MODEL.id to lory),
        )

    private class NavrhHotovy(private val zaklad: UzlyServeru) : UzlyServeru by zaklad {
        override fun objectInfo(trida: String): JSONObject? = zaklad.objectInfo(trida)
            ?: if (trida == ImagePromptBuilder.LOADER_CLASS) JSONObject().put("input", JSONObject().put("required",
                JSONObject().put("model", JSONArray().put(JSONArray().put("navrh-z-kroku-1.gguf"))))) else null
    }

    fun graf(p: Pozadavek, uzly: UzlyServeru?): Vysledek {
        val params = params(p.dej, p.pomer, p.seed, p.kroky, p.cfg, p.lory)
        val z = ZadaniBehu(params, t2i = true)
        val navrh = object : PlatformaBehu {
            override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String = p.navrh
            override fun faze(poznamka: String?, postup: Float?) {}
            override fun rozmeryObrazku(f: File): Pair<Int, Int>? = null
        }
        val hotovo = try {
            StareCesty.postav(z, NahraneSoubory(), NavrhHotovy(StareCesty.TolerantniUzly(uzly)), navrh)
        } catch (e: ChybaZadani) {

            if (e.message?.contains("${SbList.POLICEK} záběrů") == true) throw ChybaZadani(e.message!!, KOD_NAVRH_BEZ_ZABERU)
            throw ChybaZadani(e.message ?: "Špatné zadání.")
        }
        val prompt = hotovo.graf.getJSONObject(SbListBuilder.N_TEXT).getJSONObject("inputs").getString("prompt")
        val pomer = MODEL.pomerProBeh(params.aspect)
        val (w, h) = ZImageBuilder.rozmery(MODEL, pomer)

        return Vysledek(hotovo.graf, prompt, p.seed, ZImageBuilder.vzorkovani(params).first, w, h)
    }
}
