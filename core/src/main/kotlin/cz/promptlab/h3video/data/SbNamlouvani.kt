package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.ReplikaZvuk
import java.io.File

object SbNamlouvani {

    data class Prubeh(val hotovo: Int, val celkem: Int, val od: Long, val replika: String = "")

    fun faze(p: Prubeh): String =
        t("Namlouvám repliky %d/%d").format((p.hotovo + 1).coerceAtMost(p.celkem).coerceAtLeast(1), p.celkem)

    fun podil(p: Prubeh): Float = if (p.celkem <= 0) 0f else (p.hotovo.toFloat() / p.celkem).coerceIn(0f, 1f)

    fun fronta(
        s: SbFilmScene, cislo: Int? = null, index: Int? = null,
        existuje: (File) -> Boolean = { it.exists() },
    ): List<SbDialogy.Replika> =
        SbDialogy.chybejici(s, existuje).filter { cislo == null || (it.panel == cislo && it.index == index) }
            .ifEmpty {
                if (cislo == null || index == null) emptyList()
                else s.panely.firstOrNull { it.cislo == cislo }?.let { p ->
                    SbFilmPrepis.repliky(p.repliky).getOrNull(index)
                        ?.let { (kdo, text) -> listOf(SbDialogy.Replika(cislo, index, kdo.trim(), text)) }
                }.orEmpty()
            }

    fun uloz(
        s: SbFilmScene, cislo: Int, index: Int, n: SbDialogy.Nahravka,
        existuje: (File) -> Boolean = { it.exists() },
    ): SbFilmScene {
        val s2 = s.copy(
            delkyStoryboardu = s.panely.associate { it.cislo to it.sekundy } + s.delkyStoryboardu,
            nahravky = s.nahravky + (SbDialogy.klic(cislo, index) to SbDialogy.zakoduj(n)),
        )
        return s2.copy(panely = SbDialogy.upravPanely(s2, existuje))
    }

    suspend fun namluv(
        fronta: List<SbDialogy.Replika>,
        scena: () -> SbFilmScene,
        nahraj: suspend (SbDialogy.Replika, VoiceSource) -> SbDialogy.Nahravka,
        ulozit: suspend (SbDialogy.Replika, SbDialogy.Nahravka) -> Boolean,
        stav: (String, String?) -> Unit,
        prubeh: (Prubeh?) -> Unit,
        chyba: (Throwable) -> String = { it.message ?: t("Namluvení se nepovedlo.") },
        ted: () -> Long = System::currentTimeMillis,
        existuje: (File) -> Boolean = { it.exists() },
    ): Int {
        val od = ted()
        var nepovedlo = 0
        try {
            fronta.forEachIndexed { i, r ->
                val klic = SbDialogy.klic(r.panel, r.index)
                prubeh(Prubeh(i, fronta.size, od, "${r.kdo}: „${r.text}“"))
                val hlas = SbDialogy.hlasMluvciho(scena(), r.kdo)
                if (hlas == null) {
                    stav(klic, t("Vyber hlas pro %s.").format(r.kdo)); nepovedlo++
                    return@forEachIndexed
                }
                if (hlas is VoiceSource.Sample && !existuje(hlas.file)) {
                    stav(klic, t("Vzorek hlasu pro %s chybí, vyber ho znovu.").format(r.kdo)); nepovedlo++
                    return@forEachIndexed
                }
                stav(klic, t("Namlouvám…"))
                val n = try {
                    nahraj(r, hlas)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    stav(klic, chyba(e)); nepovedlo++
                    return@forEachIndexed
                }
                if (!ulozit(r, n)) {
                    stav(klic, t("Podklady se změnily, nahrávka se neuložila.")); nepovedlo++
                    return@forEachIndexed
                }
                stav(klic, null)
            }
        } finally {
            prubeh(null)
        }
        return nepovedlo
    }

    fun zmerNahravku(
        soubor: File, text: String, hlas: String, pokus: Int, zHiggse: Boolean, delkaS: (File) -> Double,
    ): SbDialogy.Nahravka? {
        val orez = ReplikaZvuk.orez(soubor, File(soubor.parentFile, soubor.nameWithoutExtension + "_rec.wav"))
        if (orez != null && orez.recDelkaS > 0.0) return SbDialogy.Nahravka(orez.soubor, text, hlas, orez.recDelkaS, orez.recOdS, pokus)
        if (zHiggse) return null
        val d = delkaS(soubor)
        return if (d > 0.0) SbDialogy.Nahravka(soubor, text, hlas, d, pokus = pokus) else null
    }

    enum class Druh { NAMLUVENO, BEZI, BEZ_NAHRAVKY }

    data class Radek(
        val cislo: Int,
        val index: Int,
        val kdo: String,
        val text: String,
        val nahravka: SbDialogy.Nahravka?,
        val stav: String,
        val druh: Druh,
    )

    fun radky(
        s: SbFilmScene, behy: Map<String, String> = emptyMap(),
        existuje: (File) -> Boolean = { it.exists() },
    ): List<Radek> = s.panely.flatMap { p ->
        SbFilmPrepis.repliky(p.repliky).mapIndexed { i, (kdo, text) ->
            val n = SbDialogy.platna(s, p, i, kdo, text, existuje)
            val beh = behy[SbDialogy.klic(p.cislo, i)]

            val zmeneno = n == null && SbDialogy.nahravkaZ(s.nahravky[SbDialogy.klic(p.cislo, i)])?.let { st ->
                existuje(st.soubor) && st.hlas == SbDialogy.hlasMluvciho(s, kdo)?.klic &&
                    st.tagy != SbDialogy.ocekavaneTagy(s, p, i, kdo, text)
            } == true
            Radek(
                p.cislo, i, kdo.trim(), text, n,
                stav = beh ?: n?.let { t("namluveno · %s").format("%.1f s".format(it.delkaS)) }
                    ?: if (zmeneno) t("přednes změněn · namluvit znovu") else t("bez nahrávky"),
                druh = when {
                    beh != null -> Druh.BEZI
                    n != null -> Druh.NAMLUVENO
                    else -> Druh.BEZ_NAHRAVKY
                },
            )
        }
    }

    fun souhrn(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): String {
        val r = radky(s, existuje = existuje)
        return t("namluveno %d / %d").format(r.count { it.nahravka != null }, r.size)
    }
}
