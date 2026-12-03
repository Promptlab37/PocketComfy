package cz.promptlab.h3video.data

enum class TypKroku(

    val teplyS: Double,
    val studenyS: Double,

    val tokeny: Boolean,

    val nacteniS: Double = 0.0,

    val poNahraniS: Double = 0.0,
) {

    CTENI_CELE(45.0, 125.0, false),

    CTENI_RADEK(24.0, 100.0, false),

    PREPIS_USEKU(81.0, 140.0, false, nacteniS = 25.0, poNahraniS = 60.0),

    NAVRH(30.0, 60.0, false),

    ODVAZANY(12.0, 60.0, false),
    ODVAZANY_FOTO(28.0, 77.0, false),

    VYLEPSENI_H3(57.0, 117.0, false),

    VYLEPSENI_MINIMAX(35.0, 90.0, false),

    QWEN_PE(120.0, 150.0, false),
    ;

    companion object {

        fun proGraf(wf: org.json.JSONObject): TypKroku? {
            val tridy = wf.keys().asSequence().mapNotNull { wf.optJSONObject(it)?.optString("class_type") }.toSet()
            val sFotkou = "LoadImage" in tridy
            return when {
                "llama_cpp_instruct_adv" in tridy -> if (sFotkou) ODVAZANY_FOTO else ODVAZANY
                "MiniMaxH3UniversalWriter" in tridy -> VYLEPSENI_H3
                "MiniMaxH3PromptWriter8B" in tridy -> VYLEPSENI_MINIMAX
                "TextGenerate" in tridy || "TextGenerateV2" in tridy || "TextGenerateLTX2Prompt" in tridy -> QWEN_PE
                else -> null
            }
        }
    }
}

data class KrokAkce(
    val typ: TypKroku,
    val studeny: Boolean = false,

    val pocet: Int = 1,

    val trvaniS: Double? = null,

    val nacteni: Boolean = false,

    val hotovoDotazu: Int = 0,
    val castecneS: Double = 0.0,

    val nahranoPoS: Double? = null,

    val predpoklad: Boolean = false,
)

data class Ocekavani(
    val teply: Double,
    val studeny: Double,
    val nacteni: Double = 0.0,
    val rozptyl: Double = 0.0,

    val poNahrani: Double = 0.0,
)

object StatistikaKroku {
    const val PAMET = 12

    fun nacti(text: String?): List<Double> =
        text.orEmpty().split(';').mapNotNull { it.trim().toDoubleOrNull() }.filter { it >= 0.0 && it.isFinite() }

    fun pridej(text: String?, x: Double): String =
        (nacti(text) + x).takeLast(PAMET).joinToString(";") { "%.1f".format(java.util.Locale.ROOT, it) }

    fun kvantil(v: List<Double>, p: Double): Double {
        if (v.isEmpty()) return 0.0
        val s = v.sorted()
        val i = (s.size - 1) * p
        val lo = i.toInt()
        val hi = minOf(lo + 1, s.size - 1)
        return s[lo] + (s[hi] - s[lo]) * (i - lo)
    }

    fun median(v: List<Double>): Double = kvantil(v, 0.5)

    fun odhad(v: List<Double>, vychozi: Double): Double = when {
        v.isEmpty() -> vychozi
        v.size < 3 -> kvantil(v + vychozi, KVANTIL)
        else -> kvantil(v, KVANTIL)
    }

    const val KVANTIL = 0.75

    fun rozptyl(v: List<Double>): Double = if (v.size < 3) 0.0 else (kvantil(v, 0.9) - kvantil(v, KVANTIL)).coerceAtLeast(0.0)
}

object OdhadAkce {

    const val STROP_PODILU = 0.97f

    data class Vysledek(

        val zbyvaS: Long?,

        val podil: Float,

        val dobiha: Boolean = false,
    )

    const val TEMPO_MIN = 0.5
    const val TEMPO_MAX = 3.0

    const val TEMPO_OD_S = 8.0

    const val TEMPO_CIZI = 0.5

    const val REZERVA_MIN_S = 5.0

    const val REZERVA_PODIL = 0.10

    fun zbytekKroku(ocekavanoS: Double, uplynuloS: Double, rezervaS: Double): Double {
        val r = rezervaS.coerceAtLeast(1.0)
        val zbyva = ocekavanoS - uplynuloS.coerceAtLeast(0.0)
        return if (zbyva >= r) zbyva else r * r / (r + (r - zbyva))
    }

    fun rezerva(ocekavanoS: Double, rozptylS: Double): Double =
        maxOf(REZERVA_MIN_S, REZERVA_PODIL * ocekavanoS, rozptylS)

    fun delka(krok: KrokAkce, casy: (TypKroku) -> Ocekavani): Double =
        casy(krok.typ).let { o ->
            (if (krok.studeny) o.studeny else o.teply) * krok.pocet.coerceAtLeast(1) +
                (if (krok.nacteni && !krok.studeny) o.nacteni else 0.0)
        }

    fun delkaSFazemi(krok: KrokAkce, predtim: List<KrokAkce>, casy: (TypKroku) -> Ocekavani): Double? {
        val o = casy(krok.typ)
        if (o.poNahrani <= 0.0 || krok.studeny) return null
        val drive = predtim.filter { it.typ == krok.typ && it.trvaniS != null && it.nahranoPoS != null }
        var w = 1.0
        var suma = 0.0
        var vahy = 0.0
        for (k in drive) {
            suma += w * (k.trvaniS!! - k.nahranoPoS!!).coerceAtLeast(0.0)
            vahy += w
            w *= 2.0
        }
        val navic = if (krok.nacteni) o.nacteni else 0.0
        val po = (if (vahy > 0.0) suma / vahy else o.poNahrani) + navic

        if (krok.nahranoPoS == null && vahy == 0.0) return null
        val nahrani = krok.nahranoPoS ?: (o.teply - o.poNahrani).coerceAtLeast(0.0)
        return nahrani + po
    }

    private fun pomer(hotove: List<KrokAkce>, casy: (TypKroku) -> Ocekavani): Double? {
        var skut = 0.0
        var ocek = 0.0
        var vahaOcek = 0.0
        var w = 1.0
        for (k in hotove) {
            val o = delka(k, casy)
            skut += w * k.trvaniS!!
            ocek += w * o
            vahaOcek += o
            w *= 2.0
        }
        if (vahaOcek < TEMPO_OD_S || ocek <= 0.0) return null
        return skut / ocek
    }

    fun tempo(kroky: List<KrokAkce>, casy: (TypKroku) -> Ocekavani, typ: TypKroku? = null): Double {
        val hotove = kroky.filter { it.trvaniS != null }
        if (typ == null) return (pomer(hotove, casy) ?: 1.0).coerceIn(TEMPO_MIN, TEMPO_MAX)
        val stejne = pomer(hotove.filter { it.typ == typ }, casy)
        val r = stejne ?: pomer(hotove, casy)?.let { 1.0 + (it - 1.0) * TEMPO_CIZI } ?: 1.0
        return r.coerceIn(TEMPO_MIN, TEMPO_MAX)
    }

    fun spocitej(
        kroky: List<KrokAkce>,
        casy: (TypKroku) -> Ocekavani,
        k: Int,
        vKrokuS: Double?,
        ubehloS: Double,
        tokenZbyvaS: Double? = null,
        predchoziPodil: Float = 0f,
    ): Vysledek {
        if (kroky.isEmpty() || k !in kroky.indices) return Vysledek(null, predchoziPodil)

        val hotovy = kroky[k].trvaniS != null
        val i = if (hotovy) k + 1 else k
        if (i > kroky.lastIndex) return Vysledek(null, predchoziPodil)
        val vKroku = if (hotovy) null else vKrokuS
        val predtim = kroky.take(i)
        val krok = kroky[i]
        val pocet = krok.pocet.coerceAtLeast(1)
        val ocekavanyKrok = delkaSFazemi(krok, predtim, casy) ?: (delka(krok, casy) * tempo(predtim, casy, krok.typ))

        val hotovo = krok.hotovoDotazu.coerceIn(0, pocet - 1)
        val ted = if (!hotovy && hotovo > 0 && krok.castecneS > 0.0)
            krok.castecneS + (pocet - hotovo) * (krok.castecneS / hotovo)
        else ocekavanyKrok
        val zbytek = kroky.drop(i + 1).sumOf { delkaSFazemi(it, predtim, casy) ?: (delka(it, casy) * tempo(predtim, casy, it.typ)) }
        val rozptyl = casy(krok.typ).rozptyl * pocet
        val tento: Double = when {
            vKroku == null -> ted
            tokenZbyvaS != null && !hotovy -> tokenZbyvaS
            else -> zbytekKroku(ted, vKroku, rezerva(ted, rozptyl))
        }
        val dobiha = vKroku != null && tokenZbyvaS == null && vKroku > ted
        val zbyva = tento + zbytek
        if (zbyva <= 0.0) return Vysledek(null, predchoziPodil)
        val podil = if (ubehloS + zbyva > 0) (ubehloS / (ubehloS + zbyva)).toFloat() else 0f
        return Vysledek(
            Math.round(zbyva),
            maxOf(predchoziPodil, podil.coerceIn(0f, STROP_PODILU)),
            dobiha,
        )
    }

    fun navicNacteni(trvaniS: Double, zakladS: Double): Double = (trvaniS - zakladS).coerceAtLeast(0.0)

    fun epocha(kroky: List<KrokAkce>, i: Int): Any =
        listOf(i, kroky.count { it.trvaniS != null }, kroky.getOrNull(i)?.hotovoDotazu ?: 0, kroky.getOrNull(i)?.nahranoPoS != null)

    fun ocekavani(typ: TypKroku, cti: (String) -> String?): Ocekavani {
        val teple = StatistikaKroku.nacti(cti("hist_${typ.name}_teply"))
        return Ocekavani(
            StatistikaKroku.odhad(teple, typ.teplyS),
            StatistikaKroku.odhad(StatistikaKroku.nacti(cti("hist_${typ.name}_studeny")), typ.studenyS),
            StatistikaKroku.odhad(StatistikaKroku.nacti(cti("hist_${typ.name}_nacteni")), typ.nacteniS),
            StatistikaKroku.rozptyl(teple),
            if (typ.poNahraniS > 0.0)
                StatistikaKroku.odhad(StatistikaKroku.nacti(cti("hist_${typ.name}_po_nahrani")), typ.poNahraniS)
            else 0.0,
        )
    }

    fun mereniKroku(krok: KrokAkce, trvaniS: Double, o: Ocekavani): List<Pair<String, Double>> {
        if (trvaniS <= 0) return emptyList()

        val po = krok.nahranoPoS?.takeIf { krok.typ.poNahraniS > 0.0 && !krok.studeny && !krok.nacteni && it < trvaniS }
            ?.let { listOf("hist_${krok.typ.name}_po_nahrani" to trvaniS - it) }.orEmpty()
        return po + listOfNotNull(mereniCelku(krok, trvaniS, o))
    }

    private fun mereniCelku(krok: KrokAkce, trvaniS: Double, o: Ocekavani): Pair<String, Double>? {
        val pocet = krok.pocet.coerceAtLeast(1)
        if (krok.nacteni && !krok.studeny) return "hist_${krok.typ.name}_nacteni" to navicNacteni(trvaniS, o.teply * pocet)

        val kos = if (krok.studeny) "studeny" else "teply"
        return "hist_${krok.typ.name}_$kos" to trvaniS / pocet
    }

    fun souborPisatele(wf: org.json.JSONObject): String? {
        for (id in wf.keys()) {
            val v = wf.optJSONObject(id)?.optJSONObject("inputs")?.optString("writer_model").orEmpty()
            if (v.isNotBlank()) return v.removePrefix("on disk:").trim().substringBefore(" [").trim().ifBlank { null }
        }
        return null
    }

    fun pisatelVPameti(historie: org.json.JSONObject?, soubor: String?): Boolean {
        if (historie == null || soubor.isNullOrBlank()) return false
        var nejnovejsi: org.json.JSONObject? = null
        var cislo = Double.NEGATIVE_INFINITY
        for (id in historie.keys()) {
            val e = historie.optJSONObject(id) ?: continue
            val c = e.optJSONArray("prompt")?.optDouble(0) ?: continue
            if (c > cislo) { cislo = c; nejnovejsi = e }
        }
        val graf = nejnovejsi?.optJSONArray("prompt")?.optJSONObject(2) ?: return false
        for (id in graf.keys()) {
            val vstupy = graf.optJSONObject(id)?.optJSONObject("inputs") ?: continue
            for (k in vstupy.keys()) {
                val v = vstupy.opt(k)
                if (v is String && v.contains(soubor)) return true
            }
        }
        return false
    }

    val TEXTOVE_TRIDY = setOf(
        "LoadImage", "PreviewAny", "ImageScaleToMaxDimension",
        "MiniMaxH3ReferenceCaption", "MiniMaxH3MultiReferenceCaption", "MiniMaxH3UniversalWriter", "MiniMaxH3RewriterOptions",
        "MiniMaxH3PromptWriter8B",
        "llama_cpp_model_loader", "llama_cpp_instruct_adv", "llama_cpp_parameters",
    )

    fun jeStudeny(historie: org.json.JSONObject?): Boolean {
        if (historie == null || historie.length() == 0) return true
        var nejnovejsi: org.json.JSONObject? = null
        var cislo = Double.NEGATIVE_INFINITY
        for (id in historie.keys()) {
            val e = historie.optJSONObject(id) ?: continue
            val c = e.optJSONArray("prompt")?.optDouble(0) ?: continue
            if (c > cislo) { cislo = c; nejnovejsi = e }
        }
        val graf = nejnovejsi?.optJSONArray("prompt")?.optJSONObject(2) ?: return true
        val tridy = graf.keys().asSequence()
            .mapNotNull { graf.optJSONObject(it)?.optString("class_type") }.toSet()
        return tridy.isEmpty() || !TEXTOVE_TRIDY.containsAll(tridy)
    }
}

class OdpocetZobrazeni {
    private var epocha: Any? = null
    private var minule: Long? = null

    fun zobraz(epocha: Any?, hodnota: Long?): Long? {
        if (epocha != this.epocha) {
            this.epocha = epocha
            minule = hodnota
            return hodnota
        }
        val m = minule
        val v = if (hodnota == null) m else if (m == null) hodnota else minOf(m, hodnota)
        minule = v
        return v
    }
}
