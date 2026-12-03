package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object SbPlanDialogu {
    const val VERZE = 1

    const val REAKCE_DO_S = 3.0

    private fun r3(x: Double) = Math.round(x * 1000.0) / 1000.0

    fun zmraz(
        s: SbFilmScene,
        stopy: List<SbDialogy.Stopa> = SbDialogy.planuj(s),
        existuje: (File) -> Boolean = { it.exists() },
    ): String {
        val useky = s.useky
        val sekundy = useky.map { cz.promptlab.h3video.comfy.SbFilmBuilder.sekundyProUzel(it.sekundy).toDouble() }
        val fps = cz.promptlab.h3video.comfy.SbFilmBuilder.FPS

        val panely = mutableListOf<Triple<SbPanel, Double, Double>>()
        useky.forEachIndexed { k, u ->
            var t = cz.promptlab.h3video.comfy.SbFilmBuilder.zacatekUsekuS(sekundy, k)
            u.panely.forEach { p ->
                val vScene = s.panely.firstOrNull { it.cislo == p.cislo } ?: p
                panely += Triple(vScene, t, t + p.sekundy)
                t += p.sekundy
            }
        }

        val repl = SbDialogy.stopaFilmu(stopy, sekundy).sortedBy { it.startS + it.odS }
        val poradi = LinkedHashMap<String, Int>()
        repl.forEach { poradi.getOrPut(it.kdo.lowercase()) { poradi.size + 1 } }

        val kandidati = mutableListOf<Int>()
        repl.forEachIndexed { i, u ->
            val p = panely.firstOrNull { it.first.cislo == u.panel }?.first
            if (p != null && SbDialogy.obsahuje(p, SbDialogy.POINTA)) kandidati += i
        }
        panely.filter { (p, _, _) -> SbFilmPrepis.repliky(p.repliky).isEmpty() && SbDialogy.obsahuje(p, SbDialogy.POINTA) }
            .forEach { (_, od, _) ->
                val i = repl.indexOfLast { u -> val konec = u.startS + u.delkaS; konec <= od + 1e-6 && od - konec <= REAKCE_DO_S }
                if (i >= 0) kandidati += i
            }
        val pointa = kandidati.maxByOrNull { repl[it].startS } ?: repl.indices.lastOrNull()

        val jRepliky = JSONArray()
        repl.forEachIndexed { i, u ->
            val od = u.startS + u.odS
            jRepliky.put(JSONObject()
                .put("od", r3(od)).put("do", r3(od + (u.delkaS - u.odS)))
                .put("kdo", u.kdo).put("S", "S" + (poradi[u.kdo.lowercase()] ?: 1))
                .put("text", u.text).put("panel", u.panel).put("pointa", i == pointa))
        }
        val jPanely = JSONArray()
        panely.forEach { (p, od, `do`) ->
            jPanely.put(JSONObject().put("cislo", p.cislo).put("od", r3(od)).put("do", r3(`do`)).put("popis", p.popis))
        }
        val vsechnyRepliky = s.panely.sumOf { SbFilmPrepis.repliky(it.repliky).size }

        val digitalHuman = s.dialogyHiggs && s.zamcenaStopa && vsechnyRepliky > 0 &&
            SbDialogy.chybejici(s, existuje).isEmpty() && repl.size == vsechnyRepliky
        return JSONObject()
            .put("verze", VERZE)
            .put("fps", fps)
            .put("delka", r3(cz.promptlab.h3video.comfy.SbFilmBuilder.zacatekUsekuS(sekundy, sekundy.size)))
            .put("pomer", s.pomer.kod)
            .put("digital_human", digitalHuman)
            .put("repliky", jRepliky)
            .put("panely", jPanely)
            .toString()
    }

    fun spolehlivy(plan: JSONObject): Boolean = plan.optBoolean("digital_human")

    fun maRepliku(plan: JSONObject): Boolean = (plan.optJSONArray("repliky")?.length() ?: 0) > 0

    fun proUzel(plan: JSONObject): String = plan.toString()
}
