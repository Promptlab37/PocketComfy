package cz.promptlab.h3video.data

import org.json.JSONObject

object SbTvareListu {

    const val CLIPSEG = "CLIPSeg Masking"
    const val PRAH_UZEL = "ThresholdMask"
    const val ROZSIRENI_UZEL = "GrowMaskWithBlur"
    val UZLY = listOf(CLIPSEG, PRAH_UZEL, ROZSIRENI_UZEL)

    const val HLEDEJ = "human head with hair and face"
    const val PRAH = 0.4
    const val ROZSIRENI_PX = 18
    const val ROZOSTRENI_MASKY = 8.0
    const val ROZMAZANI = 31
    const val ROZMAZANI_SIGMA = 10.0

    const val VETA = " The heads of the characters who have their own picture are blurred out in it on purpose: every " +
        "face, hairstyle, beard and pair of glasses of such a character comes only from that character's own picture, " +
        "never from the storyboard."

    fun jmenaSFotkou(s: SbFilmScene): List<String> =
        SbKnihovnaFilm.fotky(s).mapNotNull { it.jmeno?.trim()?.takeIf { j -> j.isNotEmpty() } }.distinctBy { KnihovnaPostav.norm(it) }

    fun plati(s: SbFilmScene): Boolean =
        s.seStoryboardem && s.panely.isNotEmpty() && !SbBezListu.plati(s) && jmenaSFotkou(s).isNotEmpty()

    data class Hlava(val jmeno: String, val x: Double, val y: Double, val w: Double, val h: Double)

    const val SYSTEM_HLAVY = """Picture 1 is a storyboard sheet with numbered panels. The other pictures are photos of named
characters of the film. Find, in every panel of the storyboard, the head of each of those named characters.

Answer with ONE JSON object and nothing else:
{"heads": [{"panel": 1, "name": "the character's name exactly as given", "x": 0.0, "y": 0.0, "w": 0.0, "h": 0.0}]}

x, y = top-left corner of a box around the WHOLE head (hair, face, beard, glasses, ears); w, h = its size. All four are
fractions of the whole storyboard picture's width and height (0..1). One entry per visible head of a named character per
panel, also when the head is seen from behind, in profile or cropped by the panel edge. Decide who is who from the
screenplay roles, the clothes and the place in the panel, not from the drawn face: the storyboard often draws the
face differently from the photo. Never list a person who is not one of the named characters. Make each box tight but
complete and never include a neighbour's head."""

    fun zadaniHlav(jmenaFotek: List<String>, vzhled: Map<String, String>, scenar: String): String {
        val fotky = jmenaFotek.mapIndexed { i, j -> "Picture ${i + 2}: $j" }.joinToString("\n")
        val kdo = jmenaFotek.distinct().mapNotNull { j ->
            vzhled.entries.firstOrNull { it.key.equals(j, ignoreCase = true) }?.value?.takeIf { it.isNotBlank() }?.let { "$j: $it" }
        }
        return "The named characters and their photos:\n$fotky" +
            (if (kdo.isNotEmpty()) "\n\nHow the screenplay describes them:\n" + kdo.joinToString("\n") else "") +
            (if (scenar.isNotBlank()) "\n\nThe screenplay (who appears in which panel):\n" + scenar.trim() else "") +
            "\n\nList the heads of these characters on the storyboard."
    }

    fun zOdpovedi(odpoved: String, jmena: List<String>): List<Hlava>? {
        val a = odpoved.indexOf('{')
        val b = odpoved.lastIndexOf('}')
        if (a < 0 || b <= a) return null
        val pole = runCatching { JSONObject(odpoved.substring(a, b + 1)).optJSONArray("heads") }.getOrNull() ?: return null
        val znama = jmena.associateBy { KnihovnaPostav.norm(it) }
        val vys = (0 until pole.length()).mapNotNull { i ->
            val o = pole.optJSONObject(i) ?: return@mapNotNull null
            val jm = znama[KnihovnaPostav.norm(o.optString("name"))] ?: return@mapNotNull null
            val x = o.optDouble("x"); val y = o.optDouble("y"); val w = o.optDouble("w"); val h = o.optDouble("h")
            if (listOf(x, y, w, h).any { it.isNaN() } || w <= 0.005 || h <= 0.005) return@mapNotNull null
            val x0 = x.coerceIn(0.0, 1.0); val y0 = y.coerceIn(0.0, 1.0)
            val x1 = (x + w).coerceIn(0.0, 1.0); val y1 = (y + h).coerceIn(0.0, 1.0)
            if (x1 - x0 <= 0.005 || y1 - y0 <= 0.005 || (x1 - x0) * (y1 - y0) > 0.34) return@mapNotNull null
            Hlava(jm, x0, y0, x1 - x0, y1 - y0)
        }
        return vys.takeIf { it.isNotEmpty() }
    }

    const val REZERVA_X = 0.12
    const val REZERVA_Y = 0.10

    const val PLATNO = 1024
}
