package cz.promptlab.h3video.data

class OdpocetKotva {
    private var kotvaMs = 0L
    private var zbytekPoS = 0.0
    private var jednotkaS = 0.0
    private var rezervaS = OdhadAkce.REZERVA_MIN_S

    var platny = false
        private set

    fun nastav(tedMs: Long, zbyvaS: Double, jednotkaS: Double, rozptylS: Double = 0.0) {
        val z = zbyvaS.coerceAtLeast(0.0)
        val j = jednotkaS.coerceIn(0.0, z)
        kotvaMs = tedMs
        zbytekPoS = z - j
        this.jednotkaS = j
        rezervaS = OdhadAkce.rezerva(j, rozptylS)
        platny = true
    }

    fun zbyvaS(tedMs: Long): Double? =
        if (!platny) null else zbytekPoS + OdhadAkce.zbytekKroku(jednotkaS, (tedMs - kotvaMs) / 1000.0, rezervaS)

    fun dobiha(tedMs: Long): Boolean = platny && (tedMs - kotvaMs) / 1000.0 > jednotkaS

    fun zrus() { platny = false }
}

object OdhadVidea {

    data class Nauceno(

        val pripravaS: Double? = null,

        val krokS: Double? = null,

        val mezeraS: Double = MEZERA_S,

        val dekodKroku: Double = DEKOD_KROKU,
    )

    const val MEZERA_S = 33.0
    const val DEKOD_KROKU = 1.0

    fun poKroku(useku: Int, kroku: Int, hotovo: Int, krokS: Double, n: Nauceno): Pair<Double, Double> {
        val celkem = useku * kroku
        val dekod = useku * n.dekodKroku * krokS
        if (hotovo >= celkem) return dekod to dekod
        val s = hotovo / kroku
        val novyUsek = hotovo % kroku == 0 && hotovo > 0

        val jednotka = if (novyUsek) n.mezeraS + krokS else krokS
        val mezery = (useku - 1 - s) + (if (novyUsek) 1 else 0)
        return ((celkem - hotovo) * krokS + mezery * n.mezeraS + dekod) to jednotka
    }

    fun predPrvnimKrokem(useku: Int, kroku: Int, uplynuloS: Double, n: Nauceno): Pair<Double, Double>? {
        val krok = n.krokS ?: return null
        val priprava = n.pripravaS ?: return null
        val (zbytek, _) = poKroku(useku, kroku, 0, krok, n)
        val jednotka = (priprava - uplynuloS).coerceAtLeast(0.0) + krok
        return (jednotka - krok + zbytek) to jednotka
    }
}

class SledovaniVidea(
    val useku: Int,
    val kroku: Int,
    private val nauceno: OdhadVidea.Nauceno,
) {
    val odpocet = OdpocetKotva()
    private var startMs: Long? = null
    private var posledniMs: Long? = null
    private var hotovo = 0
    private var prvniKrokMs: Long? = null
    private var dekodOdMs: Long? = null

    private val kroky = mutableMapOf<Int, MutableList<Double>>()

    private val prvni = mutableMapOf<Int, Double>()

    val usek: Int get() = if (hotovo == 0) 0 else minOf(hotovo / kroku + 1, useku)

    fun start(tedMs: Long) {
        if (startMs != null) return
        startMs = tedMs
        OdhadVidea.predPrvnimKrokem(useku, kroku, 0.0, nauceno)?.let { (z, j) -> odpocet.nastav(tedMs, z, j) }
    }

    private fun krokUseku(s: Int): Double? {
        for (p in s downTo 0) kroky[p]?.takeIf { it.isNotEmpty() }?.let { return StatistikaKroku.median(it) }
        return null
    }

    private fun vsechnyKroky(): List<Double> = kroky.values.flatten()

    fun krok(tedMs: Long, hotovoCelkem: Int) {
        if (hotovoCelkem <= hotovo) return
        if (startMs == null) start(tedMs)
        val prvniVBehu = hotovo == 0
        val delta = (tedMs - (posledniMs ?: startMs ?: tedMs)) / 1000.0 / (hotovoCelkem - hotovo)
        val s = (hotovoCelkem - 1) / kroku
        val prvniVUseku = (hotovoCelkem - 1) % kroku == 0
        when {
            prvniVBehu -> prvniKrokMs = tedMs
            prvniVUseku -> prvni[s] = delta
            else -> kroky.getOrPut(s) { mutableListOf() }.add(delta)
        }
        hotovo = hotovoCelkem
        posledniMs = tedMs

        val tempo = krokUseku(s)
            ?: nauceno.krokS
            ?: if (prvniVBehu) (delta - (nauceno.pripravaS ?: 0.0)).coerceIn(delta * 0.3, 600.0) else delta
        val (z, j) = OdhadVidea.poKroku(useku, kroku, hotovo, tempo, nauceno)
        odpocet.nastav(tedMs, z, j)
    }

    fun dekodovani(tedMs: Long) {
        if (dekodOdMs != null) return
        dekodOdMs = tedMs
        val krok = vsechnyKroky().takeIf { it.isNotEmpty() }?.let { StatistikaKroku.median(it) } ?: nauceno.krokS ?: 60.0
        val d = useku * nauceno.dekodKroku * krok
        odpocet.nastav(tedMs, d, d)
    }

    fun zbyvaS(tedMs: Long): Double? = odpocet.zbyvaS(tedMs)

    fun mereni(konecMs: Long): OdhadVidea.Nauceno? {
        val vse = vsechnyKroky().takeIf { it.isNotEmpty() } ?: return null
        val k1 = kroky[0]?.takeIf { it.isNotEmpty() }?.let { StatistikaKroku.median(it) } ?: return null
        val prvniKrok = prvniKrokMs ?: return null
        val start = startMs ?: return null
        val priprava = ((prvniKrok - start) / 1000.0 - k1).coerceAtLeast(0.0)
        val mezery = prvni.mapNotNull { (s, d) -> krokUseku(s)?.let { d - it } }
        val dekod = dekodOdMs?.takeIf { konecMs > it }?.let { (konecMs - it) / 1000.0 / useku }
        return OdhadVidea.Nauceno(
            pripravaS = priprava,
            krokS = k1,
            mezeraS = if (mezery.isEmpty()) Double.NaN else StatistikaKroku.median(mezery).coerceAtLeast(0.0),
            dekodKroku = dekod?.let { it / StatistikaKroku.median(vse) } ?: Double.NaN,
        )
    }
}
