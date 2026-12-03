package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

object TitulkyCasy {
    const val KROK_S = 0.1
    const val MIN_DELKA_S = 0.1

    data class Radek(
        val index: Int, val text: String, val kdo: String,
        val od: Double, val doS: Double,

        val rucne: Boolean,
    )

    enum class Druh { CHYBA, VAROVANI }

    data class Problem(val index: Int, val druh: Druh, val zprava: String)

    data class Ulozene(
        val server: List<Pair<Double, Double>?> = emptyList(),
        val rucne: Map<Int, Pair<Double, Double>> = emptyMap(),
    )

    private fun r3(x: Double) = Math.round(x * 1000.0) / 1000.0

    fun dekoduj(s: String): Ulozene {
        if (s.isBlank()) return Ulozene()
        return runCatching {
            val j = JSONObject(s)
            val server = j.optJSONArray("server")?.let { a ->
                (0 until a.length()).map { i -> a.optJSONArray(i)?.let { p -> p.getDouble(0) to p.getDouble(1) } }
            } ?: emptyList()
            val rucne = j.optJSONObject("rucne")?.let { o ->
                o.keys().asSequence().mapNotNull { k ->
                    val p = o.optJSONArray(k) ?: return@mapNotNull null
                    k.toIntOrNull()?.let { it to (p.getDouble(0) to p.getDouble(1)) }
                }.toMap()
            } ?: emptyMap()
            Ulozene(server, rucne)
        }.getOrDefault(Ulozene())
    }

    fun zakoduj(u: Ulozene): String {
        if (u.server.isEmpty() && u.rucne.isEmpty()) return ""
        val j = JSONObject()
        if (u.server.isNotEmpty()) j.put("server", JSONArray().apply {
            u.server.forEach { p -> put(if (p == null) JSONObject.NULL else JSONArray().put(r3(p.first)).put(r3(p.second))) }
        })
        if (u.rucne.isNotEmpty()) j.put("rucne", JSONObject().apply {
            u.rucne.toSortedMap().forEach { (i, p) -> put(i.toString(), JSONArray().put(r3(p.first)).put(r3(p.second))) }
        })
        return j.toString()
    }

    private fun repliky(plan: JSONObject): List<JSONObject> {
        val a = plan.optJSONArray("repliky") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun radky(plan: JSONObject, ulozene: String): List<Radek> {
        val u = dekoduj(ulozene)
        return repliky(plan).mapIndexed { i, r ->
            val rucne = u.rucne[i]
            val cas = rucne ?: u.server.getOrNull(i) ?: (r.optDouble("od", 0.0) to r.optDouble("do", 0.0))
            Radek(i, r.optString("text"), r.optString("kdo"), cas.first, cas.second, rucne != null)
        }
    }

    fun sRucnim(ulozene: String, index: Int, od: Double, doS: Double): String {
        val u = dekoduj(ulozene)
        return zakoduj(u.copy(rucne = u.rucne + (index to (r3(od) to r3(doS)))))
    }

    fun bezRucnich(ulozene: String): String = zakoduj(dekoduj(ulozene).copy(rucne = emptyMap()))

    private fun norm(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    fun zeServeru(ulozene: String, plan: JSONObject, casyReplik: JSONArray): String {
        val rep = repliky(plan)
        val server = MutableList<Pair<Double, Double>?>(rep.size) { null }
        var j = 0
        rep.forEachIndexed { i, r ->
            var k = j
            while (k < casyReplik.length()) {
                val c = casyReplik.optJSONObject(k)
                if (c != null && norm(c.optString("text")) == norm(r.optString("text"))) {
                    val od = c.optDouble("od", Double.NaN)
                    val doS = c.optDouble("do", Double.NaN)
                    if (od.isFinite() && doS.isFinite() && doS > od) server[i] = od to doS
                    j = k + 1
                    break
                }
                k++
            }
        }
        return zakoduj(dekoduj(ulozene).copy(server = if (server.all { it == null }) emptyList() else server))
    }

    fun kontrola(radky: List<Radek>, delkaFilmu: Double = 0.0): List<Problem> {
        val out = mutableListOf<Problem>()
        radky.forEachIndexed { k, r ->
            when {
                r.doS - r.od < MIN_DELKA_S - 1e-9 -> out += Problem(r.index, Druh.CHYBA, "Konec musí být po začátku.")
                r.od < -1e-9 -> out += Problem(r.index, Druh.CHYBA, "Začátek nesmí být před začátkem filmu.")
                delkaFilmu > 0 && r.od >= delkaFilmu -> out += Problem(r.index, Druh.CHYBA, "Začátek je za koncem filmu.")
            }
            val p = radky.getOrNull(k - 1) ?: return@forEachIndexed
            if (r.od < p.od - 1e-9) out += Problem(r.index, Druh.CHYBA, "Titulek začíná před předchozím.")

            else if (r.od < p.doS - MIN_DELKA_S - 1e-9) out += Problem(r.index, Druh.VAROVANI, "Překrývá se s předchozím titulkem.")
        }
        return out
    }

    fun maChybu(problemy: List<Problem>) = problemy.any { it.druh == Druh.CHYBA }

    fun posun(s: Double, krok: Double): Double = r3(maxOf(0.0, s + krok))

    fun planProUzel(plan: JSONObject, radky: List<Radek>): JSONObject {
        if (radky.none { it.rucne }) return plan
        val kopie = JSONObject(plan.toString())
        val a = kopie.optJSONArray("repliky") ?: return kopie
        radky.filter { it.rucne }.forEach { r ->
            val o = a.optJSONObject(r.index) ?: return@forEach
            o.put("od", r3(r.od)).put("do", r3(r.doS)).put("pevny", true)
        }
        return kopie
    }

    fun srt(radky: List<Radek>): String = radky.filter { it.text.isNotBlank() && it.doS > it.od }
        .sortedBy { it.od }
        .mapIndexed { n, r -> "${n + 1}\n${SbScenar.casSrt(r.od)} --> ${SbScenar.casSrt(r.doS)}\n${r.text.trim()}\n" }
        .joinToString("\n")

    fun cas(s: Double): String {
        val cs = (maxOf(0.0, s) * 100).roundToInt()
        return "%d:%02d.%02d".format(cs / 6000, (cs / 100) % 60, cs % 100)
    }
}
