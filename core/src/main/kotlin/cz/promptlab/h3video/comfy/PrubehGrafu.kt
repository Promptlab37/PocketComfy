package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import org.json.JSONObject

class PrubehGrafu(

    private val tridy: Map<String, String>,

    private val planovane: Map<String, Int> = emptyMap(),
    private val ted: () -> Long = System::currentTimeMillis,
) {

    val vzorkovace: List<String> = tridy.filterValues(::jeVzorkovac).keys
        .sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))

    private val maxUzlu = HashMap<String, Int>()
    private val hotovoUzlu = HashMap<String, Int>()
    private var nejvys = 0
    private var uzel: String? = null
    private var posledniKrokAt = 0L
    private var posledniUzel: String? = null
    private val delky = ArrayDeque<Double>()

    val celkem: Int
        get() = vzorkovace.sumOf { maxUzlu[it] ?: planovane[it] ?: maxUzlu.values.maxOrNull() ?: 0 }
            .let { if (it > 0) it else maxUzlu.values.sum() }

    val krok: Int get() = nejvys.coerceAtMost(celkem.takeIf { it > 0 } ?: nejvys)

    val podil: Float? get() = celkem.takeIf { it > 0 }?.let { (krok.toFloat() / it).coerceIn(0f, 1f) }

    fun uzel(id: String?) { uzel = id }

    fun krok(id: String?, value: Int, max: Int) {
        val u = id ?: uzel
        if (u != null) uzel = u
        if (max <= 0) return
        val klic = u?.takeIf { it in vzorkovace } ?: return pridejMimoVzorkovac(value, max)
        maxUzlu[klic] = max
        val predchozi = hotovoUzlu[klic] ?: 0
        hotovoUzlu[klic] = maxOf(predchozi, value)
        val offset = vzorkovace.takeWhile { it != klic }.sumOf { maxUzlu[it] ?: planovane[it] ?: max }
        val globalni = offset + value.coerceAtMost(max)
        zaznamenejTempo(klic, value, predchozi)
        if (globalni > nejvys) nejvys = globalni
    }

    private fun pridejMimoVzorkovac(value: Int, max: Int) {

        if (vzorkovace.isNotEmpty()) return
        val u = uzel ?: "?"
        maxUzlu.putIfAbsent(u, max)
        zaznamenejTempo(u, value, hotovoUzlu[u] ?: 0)
        hotovoUzlu[u] = value
        nejvys = maxOf(nejvys, value)
    }

    private fun zaznamenejTempo(klic: String, value: Int, predchozi: Int) {
        val now = ted()

        if (posledniUzel == klic && value > predchozi && predchozi >= 1 && posledniKrokAt > 0L) {
            val s = (now - posledniKrokAt) / 1000.0 / (value - predchozi)
            if (s in 0.005..3600.0) {
                delky.addLast(s)
                while (delky.size > OKNO) delky.removeFirst()
            }
        }
        if (value > predchozi || posledniUzel != klic) {
            posledniKrokAt = now
            posledniUzel = klic
        }
    }

    val sekundNaKrok: Double? get() = delky.takeIf { it.isNotEmpty() }?.average()

    fun zbyvaS(): Double? {
        val s = sekundNaKrok ?: return null
        val c = celkem
        if (c <= 0) return null
        return ((c - krok).coerceAtLeast(0) * s)
    }

    fun faze(): String? {
        val u = uzel ?: return null
        val trida = tridy[u] ?: return null
        val i = vzorkovace.indexOf(u)
        return when {
            i >= 0 && vzorkovace.size > 1 -> t("Úsek %d z %d").format(i + 1, vzorkovace.size)
            i >= 0 -> t("Generuji")
            jeZvuk(trida) -> t("Zvuk")
            "Decode" in trida -> t("Dekóduji")
            "Loader" in trida || trida.startsWith("Load") && "Image" !in trida && "Audio" !in trida && "Video" !in trida ->
                t("Načítám model")
            "Encode" in trida || "Writer" in trida || "Prompt" in trida -> t("Připravuji zadání")
            trida.startsWith("Save") || "Combine" in trida || "CreateVideo" in trida -> t("Ukládám výsledek")
            else -> null
        }
    }

    fun popis(): String? {
        val casti = ArrayList<String>()
        faze()?.let { casti += it }
        if (celkem > 0 && krok > 0) casti += t("krok %d/%d").format(krok, celkem)
        zbyvaS()?.let { casti += t("zbývá asi %s").format(cas(it)) }
        return casti.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    companion object {

        const val OKNO = 8

        fun jeVzorkovac(trida: String): Boolean = SbFilmBuilder.reportsSteps(trida) || "Select" !in trida &&

            (trida.startsWith("KSampler") || trida.startsWith("SamplerCustom") || trida.endsWith("Sampler"))

        private fun jeZvuk(trida: String): Boolean =
            listOf("Audio", "TTS", "Higgs", "Drama", "Foley", "Music", "Speech").any { it in trida } && !trida.startsWith("Load")

        fun planovaneKroky(graf: JSONObject): Map<String, Int> = graf.keySet().mapNotNull { k ->
            val u = graf.optJSONObject(k) ?: return@mapNotNull null
            if (!jeVzorkovac(u.optString("class_type"))) return@mapNotNull null
            (u.optJSONObject("inputs")?.opt("steps") as? Number)?.toInt()?.takeIf { it > 0 }?.let { k to it }
        }.toMap()

        fun tridy(graf: JSONObject): Map<String, String> =
            graf.keySet().mapNotNull { k -> graf.optJSONObject(k)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { k to it } }.toMap()

        fun cas(s: Double): String {
            val sek = s.toLong().coerceAtLeast(1)
            return when {
                sek < 60 -> "$sek s"
                sek < 3600 -> "${(sek + 30) / 60} min"
                else -> "${sek / 3600} h ${(sek % 3600 + 30) / 60} min"
            }
        }
    }
}
