package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

class ZajisteniModelu(
    private val klient: ModelyKlient,

    private val interval: Long = 2_000,

    private val maxVypadku: Int = 15,
) {

    data class Prubeh(val stazeno: Long, val celkem: Long, val souboru: Int) {
        val podil: Float get() = if (celkem <= 0) 0f else (stazeno.toFloat() / celkem).coerceIn(0f, 1f)

        val text: String get() = t(STAHUJI).format(gbCislo(stazeno), gbCislo(celkem))
    }

    sealed interface Vysledek {

        data object Pokracuj : Vysledek

        data class BezSouhlasu(val licence: List<ModelyServeru.Licence>) : Vysledek

        data class Chyba(val hlaska: String) : Vysledek
    }

    suspend fun zajisti(
        graf: JSONObject,
        souhlas: suspend (List<ModelyServeru.Licence>) -> Boolean,
        prubeh: (Prubeh) -> Unit,
    ): Vysledek {
        val k0 = io { klient.kontrola(graf) } ?: return Vysledek.Pokracuj

        val chybi = k0.chybi.filter { !it.soukromy && it.stav != "soukromy" }
        if (chybi.isEmpty()) return Vysledek.Pokracuj

        val bezSouhlasu = chybi.filter { it.stav == "souhlas" }.mapNotNull { it.licence }.distinct()
        val prehled = (io { klient.prehled() } as? ModelyServeru.Vysledek.Ok)?.prehled
        if (bezSouhlasu.isNotEmpty()) {
            val licence = bezSouhlasu.map { id -> prehled?.licence?.get(id) ?: ModelyServeru.Licence(id, id, true, "", emptyList()) }
            if (!souhlas(licence)) return Vysledek.BezSouhlasu(licence)
            for (id in bezSouhlasu) {
                val a = io { klient.souhlas(id) }
                if (!a.ok) return Vysledek.Chyba(a.chyba?.let { t(it) } ?: t(NESTAHNE))
            }
        }
        val keStazeni = chybi.filter { it.stav in ZARADIT }.map { it.soubor }

        val sledovane = chybi.filter { it.stav in AKTIVNI }.map { it.soubor }.toMutableSet()
        if (keStazeni.isNotEmpty()) {
            val a = io { klient.stahnout(modely = keStazeni) }
            if (!a.ok) return Vysledek.Chyba(a.chyba?.let { t(it) } ?: t(NESTAHNE))
            sledovane += a.zarazeno?.pridano ?: keStazeni

            a.zarazeno?.preskoceno?.filterValues { "front" in it }?.keys?.let { sledovane += it }
        }
        if (sledovane.isEmpty()) return Vysledek.Pokracuj

        if (prehled?.pozastaveno == true) io { klient.pokracovat() }

        val velikost = chybi.filter { it.soubor in sledovane }.associate { it.soubor to (it.velikost ?: 0L) }
        val celkem = velikost.values.sum()
        var stazeno = chybi.filter { it.soubor in velikost }.sumOf { it.stazeno.coerceAtMost(it.velikost ?: Long.MAX_VALUE) }
        prubeh(Prubeh(stazeno, celkem, velikost.size))
        var vypadky = 0
        while (true) {
            delay(interval)
            val k = io { klient.kontrola(graf) }
            if (k == null) {

                if (++vypadky >= maxVypadku) return Vysledek.Pokracuj
                continue
            }
            vypadky = 0
            val zbyva = k.chybi.filter { it.soubor in velikost }
            zbyva.firstOrNull { it.stav == "chyba" }?.let { s ->
                return Vysledek.Chyba(t(SELHALO).format(s.soubor, s.chyba?.let { t(it) } ?: "?"))
            }

            zbyva.firstOrNull { it.stav == "chybi" || it.stav == "souhlas" }?.let { s ->
                return Vysledek.Chyba(t(ZRUSENO).format(s.soubor))
            }
            stazeno = velikost.entries.sumOf { (soubor, v) ->
                zbyva.firstOrNull { it.soubor == soubor }?.stazeno?.coerceAtMost(if (v > 0) v else Long.MAX_VALUE) ?: v
            }
            prubeh(Prubeh(stazeno, celkem, velikost.size))
            if (zbyva.none { it.stav in AKTIVNI }) return Vysledek.Pokracuj
        }
    }

    private suspend fun <T> io(blok: () -> T): T = withContext(Dispatchers.IO) { blok() }

    companion object {

        val ZARADIT = setOf("chybi", "chyba", "souhlas")

        val AKTIVNI = ModelyServeru.AKTIVNI

        const val STAHUJI = "Stahuji modely pro kartu… %s / %s GB"
        const val LICENCE_NADPIS = "Licence modelu"
        const val LICENCE_TEXT = "Karta potřebuje model s licencí, se kterou je potřeba souhlasit. Bez souhlasu se model nestáhne."
        const val SOUHLASIM_A_STAHNOUT = "Souhlasím a stáhnout"
        const val BEZ_SOUHLASU = "Bez souhlasu s licencí se model nestáhne a karta se nespustí."
        const val NESTAHNE = "Model se nepodařilo zařadit ke stažení."
        const val SELHALO = "Stažení modelu %s selhalo: %s"
        const val ZRUSENO = "Stahování modelu %s bylo zrušeno."
        const val CEKA_NA_SOUHLAS = "Čekám na souhlas s licencí modelu"

        fun gbCislo(bajty: Long): String = String.format(java.util.Locale.ROOT, "%.1f", bajty / 1e9)
    }
}
