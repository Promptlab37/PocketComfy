package cz.promptlab.h3video.data

import java.io.File

object SbRefModFilm {

    private val OBRAZEK = Regex("""<Picture (\d+)>""")

    fun mapa(s: SbFilmScene, obrazky: List<File>): Map<Int, RefModPostava> =
        obrazky.withIndex().mapNotNull { (i, f) -> s.refModFotek[f.absolutePath]?.let { i to it } }.toMap()

    fun znacky(celkem: Int, mapa: Map<Int, RefModPostava>): Map<Int, String> {
        val zbyle = (0 until celkem).filter { it !in mapa }
        val out = HashMap<Int, String>()
        zbyle.forEachIndexed { k, i -> out[i + 1] = "<Picture ${k + 1}>" }
        var video = 0
        var obrazek = zbyle.size
        mapa.keys.sorted().forEach { i ->
            out[i + 1] = if (mapa.getValue(i).jeVideo) "<Video ${++video}>" else "<Picture ${++obrazek}>"
        }
        return out
    }

    fun uprav(text: String, celkem: Int, mapa: Map<Int, RefModPostava>): String {
        if (mapa.isEmpty()) return text
        val z = znacky(celkem, mapa)
        return OBRAZEK.replace(text) { m -> z[m.groupValues[1].toInt()] ?: m.value }
    }

    fun stackState(mapa: Map<Int, RefModPostava>): String {
        val picks = org.json.JSONArray()
        mapa.keys.sorted().forEach { i ->
            picks.put(org.json.JSONObject().put("visual", org.json.JSONObject().put("file", mapa.getValue(i).nazev).put("w", 1.0)))
        }
        return org.json.JSONObject().put("picks", picks).toString()
    }
}
