package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.data.t
import org.json.JSONArray
import org.json.JSONObject

enum class SbMistniMrizka(val sloupcu: Int, val radku: Int) {
    M2X2(2, 2), M2X3(2, 3), M3X3(3, 3);

    val policek: Int get() = sloupcu * radku
    val label: String get() = "$sloupcu×$radku"
}

enum class SbMistniFormat(val w: Int, val h: Int) {
    NAVYSKU(9, 16), NASIRKU(16, 9), CTVEREC(1, 1);

    val tvar: Double get() = w.toDouble() / h
    val label: String get() = "$w:$h"
}

data class SbMistniPostava(
    val name: String,
    val look: String = "",
    val outfitStart: String = "",
    val marks: String = "",
) {
    fun doJson(): JSONObject = JSONObject().put("name", name).put("look", look).put("outfit_start", outfitStart).put("marks", marks)

    companion object {
        fun zJson(j: JSONObject) = SbMistniPostava(
            j.optString("name").trim(), j.optString("look"), j.optString("outfit_start"), j.optString("marks"),
        )
    }
}

data class SbMistniScenar(
    val people: List<SbMistniPostava>,
    val panels: List<String>,

    val layout: String = "[]",

    val objects: String = "[]",
) {
    fun doJson(): JSONObject = JSONObject()
        .put("people", JSONArray(people.map { it.doJson() }))
        .put("panels", JSONArray(panels))
        .put("layout", pole(layout))
        .put("objects", pole(objects))

    companion object {

        const val MAX_ZADANI = 12000

        fun zJson(j: JSONObject, policek: Int): SbMistniScenar? {
            val lide = j.optJSONArray("people").objekty().map { SbMistniPostava.zJson(it) }.filter { it.name.isNotEmpty() }
            val radky = j.optJSONArray("panels").texty().map { it.trim() }
            if (radky.size != policek || radky.any { it.isEmpty() }) return null
            return SbMistniScenar(lide.distinctBy { it.name }, radky, poleText(j.optJSONArray("layout")), poleText(j.optJSONArray("objects")))
        }

        internal fun poleText(a: JSONArray?): String = a?.toString() ?: "[]"
        internal fun pole(text: String): JSONArray = runCatching { JSONArray(text) }.getOrDefault(JSONArray())
    }
}

data class SbMistniPolicko(
    val number: Int,
    val shot: String,
    val visible: List<String>,
    val action: String,
    val staging: String,
    val gaze: String,
    val hands: String,
    val outfit: String,
    val props: String,
) {

    var cizi: List<String> = emptyList()
        private set

    fun doJson(): JSONObject = JSONObject()
        .put("number", number).put("shot", shot).put("visible", JSONArray(visible)).put("action", action)
        .put("staging", staging).put("gaze", gaze).put("hands", hands).put("outfit", outfit).put("props", props)

    companion object {
        fun zJson(j: JSONObject, number: Int, jmena: List<String>): SbMistniPolicko {
            val napsana = j.optJSONArray("visible").texty().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return SbMistniPolicko(
                number = number,
                shot = j.optString("shot"),

                visible = napsana.filter { it in jmena },
                action = j.optString("action"), staging = j.optString("staging"), gaze = j.optString("gaze"),
                hands = j.optString("hands"), outfit = j.optString("outfit"), props = j.optString("props"),
            ).also { p ->

                p.cizi = (j.optJSONArray("cizi").texty().map { it.trim() }.filter { it.isNotEmpty() } + napsana.filter { it !in jmena }).distinct()
            }
        }
    }
}

data class SbMistniPlan(
    val place: String,
    val people: List<SbMistniPostava>,
    val scenar: List<String>,
    val panels: List<SbMistniPolicko>,

    val layout: String = "[]",
    val objects: String = "[]",

    val napsal: String = "",
) {
    fun doJson(): JSONObject = JSONObject()
        .put("place", place)
        .put("people", JSONArray(people.map { it.doJson() }))
        .put("scenar", JSONArray(scenar))
        .put("panels", JSONArray(panels.map { it.doJson() }))
        .put("layout", SbMistniScenar.pole(layout))
        .put("objects", SbMistniScenar.pole(objects))
        .also { if (napsal.isNotEmpty()) it.put("napsal", napsal) }

    fun jakoScenar(): SbMistniScenar = SbMistniScenar(people, scenar, layout, objects)

    fun sPrepsanymi(novy: SbMistniPlan, indexy: Set<Int>): SbMistniPlan {
        require(novy.panels.size == panels.size) { "nový plán má ${novy.panels.size} políček, původní ${panels.size}" }
        return copy(
            scenar = scenar.mapIndexed { i, r -> if (i in indexy) novy.scenar.getOrElse(i) { r } else r },
            panels = panels.mapIndexed { i, p -> if (i in indexy) novy.panels[i].copy(number = i + 1) else p },

            napsal = if (napsal.isEmpty()) "" else (napsal.split(',') + novy.napsal.split(',')).filter { it.isNotEmpty() }.distinct().joinToString(","),
        )
    }

    companion object {

        fun zJson(j: JSONObject, policek: Int): SbMistniPlan? {
            val znaky = j.optJSONArray("cast").objekty().associate { it.optString("name").trim() to it.optString("marks") }
            val lide = j.optJSONArray("people").objekty().map { SbMistniPostava.zJson(it) }.filter { it.name.isNotEmpty() }
                .distinctBy { it.name }
                .map { if (it.marks.isBlank()) it.copy(marks = znaky[it.name].orEmpty()) else it }
            val jmena = lide.map { it.name }
            val pol = j.optJSONArray("panels").objekty()
            if (pol.size != policek) return null
            val radky = j.optJSONArray("scenar").texty().let { r -> List(policek) { r.getOrElse(it) { "" } } }
            return SbMistniPlan(
                place = j.optString("place"), people = lide, scenar = radky,
                panels = pol.mapIndexed { i, p -> SbMistniPolicko.zJson(p, i + 1, jmena) },
                layout = SbMistniScenar.poleText(j.optJSONArray("layout")),
                objects = SbMistniScenar.poleText(j.optJSONArray("objects")),

                napsal = j.optString("napsal").ifEmpty { j.optString("pise") },
            )
        }

        fun velikostCesky(shot: String): String {
            val s = shot.lowercase()
            fun ma(vararg co: String) = co.any { it in s }
            return t(when {
                ma("over the shoulder", "over-the-shoulder") -> "Přes rameno"
                ma("insert") -> "Detail předmětu"
                ma("extreme close", "macro") -> "Velký detail"
                ma("medium close") -> "Polodetail"
                ma("close-up", "close up", "closeup", "close shot") -> "Detail"
                ma("extreme wide", "very wide", "establishing") -> "Velký celek"
                ma("medium wide", "medium long", "full shot", "full-body", "full body") -> "Polocelek"
                ma("wide", "long shot") -> "Celek"
                ma("two-shot", "two shot") -> "Dvojzáběr"
                ma("medium") -> "Polocelek"
                else -> "Záběr"
            })
        }
    }
}

internal fun JSONArray?.objekty(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

internal fun JSONArray?.texty(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { optString(it) }
