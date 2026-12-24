package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.Mode
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Modifier
import java.lang.reflect.ParameterizedType

object KartyBehu {

    data class Karta(
        val mode: Mode,

        val sceny: List<String>,

        val t2i: Boolean = false,

        val generuje: Boolean = true,

        val predkroky: List<String> = emptyList(),
    )

    val DOKONCENI = listOf("sbHudba", "sbOstreni", "sbPost")

    val karty: List<Karta> = listOf(
        Karta(Mode.PROJEKT, emptyList(), generuje = false),
        Karta(Mode.ALLINONE, listOf("aioScene")),
        Karta(Mode.TALK, listOf("talkFilm", "talkScene") + DOKONCENI, predkroky = listOf("namluveni replik (predkrok namluvit)")),
        Karta(Mode.LONG, listOf("longScene")),
        Karta(Mode.THREESTEP, emptyList()),
        Karta(Mode.IMAGE, emptyList(), t2i = true),
        Karta(Mode.H3IMAGE, listOf("h3ImageScene")),
        Karta(Mode.SBLIST, emptyList(), t2i = true),
        Karta(Mode.EDIT, listOf("editScene", "h3ImageScene")),
        Karta(Mode.ANGLE, listOf("angleScene")),
        Karta(Mode.RESTORE, listOf("restoreScene")),
        Karta(Mode.FACESWAP, listOf("swapScene")),
        Karta(Mode.INPAINT, listOf("inpaintScene"), predkroky = listOf("maska / ramecek odstraneni (obrazek kresli klient)")),
        Karta(Mode.MODEL3D, listOf("model3dScene")),
        Karta(Mode.UPSCALE, listOf("upscaleScene")),
        Karta(Mode.MUSIC, listOf("musicScene")),
        Karta(Mode.DANCE, listOf("danceScene")),
        Karta(Mode.ANIMATE, listOf("animateScene")),
        Karta(Mode.LONGMM, listOf("longMmScene")),
        Karta(Mode.SBFILM, listOf("sbFilmScene") + DOKONCENI,
            predkroky = listOf("cteni storyboardu", "namluveni replik", "zadani useku (prepisovac/Claude)")),
        Karta(Mode.SCENAR, listOf("talkFilm", "obrazkovyScenar") + DOKONCENI, predkroky = listOf("namluveni replik (predkrok namluvit)")),
        Karta(Mode.PREVIS, listOf("previsScene"), predkroky = listOf("hloubka z Blenderu (previs.json)")),
        Karta(Mode.POHYB, listOf("danceScene", "animateScene")),
        Karta(Mode.UPRAVA_VIDEA, listOf("scailScene", "cnScene", "berniniScene", "hlasScene", "rychlostScene")),
        Karta(Mode.VYLEPSENI_VIDEA, listOf("interpScene")),
        Karta(Mode.CHAT, emptyList(), generuje = false),
    )

    fun karta(mode: Mode): Karta = karty.first { it.mode == mode }

    fun vyplneneSceny(z: ZadaniBehu): List<String> = ZadaniBehu::class.java.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) && (it.name.endsWith("Scene") || it.name in SCENY_JINAK) }
        .filter { it.isAccessible = true; it.get(z) != null }
        .map { it.name }

    private val SCENY_JINAK = setOf("sbHudba", "sbOstreni", "sbPost", "talkFilm")

    val SCENY_KARET: Map<String, Class<*>> = mapOf(
        "talkScene" to cz.promptlab.h3video.data.TalkScene::class.java,
        "obrazkovyScenar" to cz.promptlab.h3video.data.ObrazkovyScenar::class.java,
    )

    fun chybaZadani(k: Karta, z: ZadaniBehu): String? {
        if (!k.generuje) return "Karta ${k.mode.name} nic negeneruje."
        val vyplnene = vyplneneSceny(z)
        if (vyplnene.size > 1) return "Zadání má víc scén najednou (${vyplnene.joinToString()})."
        vyplnene.firstOrNull()?.let { if (it !in k.sceny) return "Scéna „$it“ nepatří ke kartě ${k.mode.name} (čekám ${k.sceny.joinToString().ifEmpty { "žádnou" }})." }
        if (k.t2i != z.t2i) return "Karta ${k.mode.name} má t2i=${k.t2i}."
        return null
    }

    fun popis(): JSONObject {
        val sceny = JSONObject()
        val typy = ZadaniBehu::class.java.declaredFields.associateBy { it.name }
        for (jmeno in karty.flatMap { it.sceny }.distinct()) {
            val f = typy[jmeno] ?: continue
            sceny.put(jmeno, JsonKodek.popisTridy(f.type))
        }

        SCENY_KARET.forEach { (jmeno, cls) -> sceny.put(jmeno, JsonKodek.popisTridy(cls)) }
        return JSONObject()
            .put("karty", JSONArray(karty.map { k ->
                JSONObject().put("id", k.mode.name).put("nazev", k.mode.title).put("sceny", JSONArray(k.sceny))
                    .put("t2i", k.t2i).put("generuje", k.generuje).put("predkroky", JSONArray(k.predkroky))
                    .put("ovlada", ovladaJson(k.mode))
            }))
            .put("params", JsonKodek.popisTridy(GenParams::class.java))
            .put("vstupy", JsonKodek.popisTridy(NahraneSoubory::class.java))
            .put("sceny", sceny)
            .put("nabidky", nabidky())

            .put("recepty", ReceptyKaret.json())
    }

    fun ovladaJson(mode: Mode): JSONObject {
        fun o(x: cz.promptlab.h3video.data.Ovlada) = JSONObject().put("rozliseni", x.rozliseni).put("kroky", x.kroky)
            .put("lora", x.lora).put("model", x.model).put("shift", x.shift).put("profil", x.profil).put("pomer", x.pomer)
            .put("samplerPlanovac", x.samplerPlanovac).put("krokyJenKvalita", x.krokyJenKvalita).put("turboPevne", x.turboPevne)
            .put("neco", x.neco)
        val vychozi = cz.promptlab.h3video.data.ovladaProKartu(mode)
        val varianty = JSONObject()
        when (mode) {
            Mode.ALLINONE -> cz.promptlab.h3video.data.AioMode.entries.forEach {
                varianty.put("aioScene.mode=${it.name}", o(cz.promptlab.h3video.data.ovladaProKartu(mode, aioRezim = it)))
            }
            Mode.UPRAVA_VIDEA -> cz.promptlab.h3video.data.UpravaRezim.entries.forEach { r ->
                if (r == cz.promptlab.h3video.data.UpravaRezim.POSTAVA) cz.promptlab.h3video.data.PostavaMotor.entries.forEach { m ->
                    varianty.put("scailScene.rezim=${r.name},motorPostavy=${m.name}",
                        o(cz.promptlab.h3video.data.ovladaProKartu(mode, upravaRezim = r, postavaMotor = m)))
                } else varianty.put("scailScene.rezim=${r.name}", o(cz.promptlab.h3video.data.ovladaProKartu(mode, upravaRezim = r)))
            }
            Mode.LONG -> varianty.put("longScene.zacatek=EXISTING_VIDEO", o(cz.promptlab.h3video.data.ovladaProKartu(mode, dlouheNavazuje = true)))
            else -> {}
        }
        return o(vychozi).put("varianty", varianty)
    }

    fun rozmerObrazku(p: GenParams): Pair<Int, Int>? {
        val model = when (p.mode) {
            Mode.IMAGE -> cz.promptlab.h3video.comfy.T2iModel.zId(p.zimageModel)
            Mode.SBLIST -> cz.promptlab.h3video.comfy.T2iModel.STORYBOARD
            else -> return null
        }
        if (model == cz.promptlab.h3video.comfy.T2iModel.H3IMAGE) return null
        return cz.promptlab.h3video.comfy.ZImageBuilder.rozmery(model, p.aspect, p.qwen21Dvak)
    }

    fun nabidky(): JSONObject = JSONObject()
        .put("samplery", JSONArray(cz.promptlab.h3video.data.SAMPLERS))
        .put("planovace", JSONArray(cz.promptlab.h3video.data.SCHEDULERS))
        .put("turbo", JSONArray(cz.promptlab.h3video.data.TURBO.KNOWN.map {
            JSONObject().put("soubor", it.file).put("popis", it.label).put("kroky", it.steps).put("shiftVideo", it.shiftVideo.toDouble())
        }))
        .put("profily", JSONArray(cz.promptlab.h3video.data.Profile.entries.map { pr ->
            JSONObject().put("id", pr.name)
                .put("params", JsonKodek.naJson(pr.applyTo(GenParams(profile = pr))))
        }))
        .put("previs", PredkrokyRezie.nabidka())
}
