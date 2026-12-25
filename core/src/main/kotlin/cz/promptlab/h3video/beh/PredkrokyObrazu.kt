package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.SbFilmBuilder
import cz.promptlab.h3video.data.OdstraneniPredmetu
import cz.promptlab.h3video.data.SbBubliny
import cz.promptlab.h3video.data.SbPanelyObrazu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

class Pixely(val w: Int, val h: Int, val px: IntArray)

interface Obrazy {

    fun nacti(bajty: ByteArray): Pixely?

    fun png(p: Pixely): ByteArray

    fun zmen(p: Pixely, w: Int, h: Int): Pixely

    fun zmenHladce(p: Pixely, w: Int, h: Int): Pixely = zmen(p, w, h)
}

class ObrazListu(private val bajty: ByteArray, private val obrazy: Obrazy) : cz.promptlab.h3video.data.SbCteniTok.Obraz {
    private val p: Pixely = obrazy.nacti(bajty) ?: throw IllegalArgumentException("storyboard nejde přečíst")
    override val sirka: Int get() = p.w
    override val vyska: Int get() = p.h
    override fun original(): ByteArray = bajty

    override fun vyrezPng(x0: Int, y0: Int, x1: Int, y1: Int, meritko: Float): ByteArray {
        val bx0 = x0.coerceIn(0, p.w - 1)
        val by0 = y0.coerceIn(0, p.h - 1)
        val bx1 = x1.coerceIn(bx0 + 1, p.w)
        val by1 = y1.coerceIn(by0 + 1, p.h)
        val w = bx1 - bx0
        val h = by1 - by0
        val px = IntArray(w * h)
        for (y in 0 until h) System.arraycopy(p.px, (by0 + y) * p.w + bx0, px, y * w, w)
        val vyrez = Pixely(w, h, px)
        val pruh = if (meritko > 1f) obrazy.zmenHladce(vyrez, (w * meritko).toInt(), (h * meritko).toInt()) else vyrez
        return obrazy.png(pruh)
    }

    private val bunkyPamet by lazy {

        var vzorek = 1
        while (maxOf(p.w, p.h) / (vzorek * 2) >= 1000) vzorek *= 2
        val m = if (vzorek == 1) p else obrazy.zmen(p, p.w / vzorek, p.h / vzorek)
        val sx = p.w.toDouble() / m.w
        val sy = p.h.toDouble() / m.h
        runCatching {
            SbPanelyObrazu.najdiBunky(m.px, m.w, m.h)?.map { b ->
                val o = b.obdelnik
                SbPanelyObrazu.Bunka(SbPanelyObrazu.Obdelnik(
                    (o.x0 * sx).toInt(), (o.y0 * sy).toInt(), minOf(p.w, (o.x1 * sx).toInt()), minOf(p.h, (o.y1 * sy).toInt()),
                ), b.prazdna)
            }
        }.getOrNull()
    }

    override fun bunky(): List<SbPanelyObrazu.Bunka>? = bunkyPamet

    override fun vyskaPisma(panely: List<SbPanelyObrazu.Obdelnik>): Float? =
        runCatching { SbPanelyObrazu.vyskaPisma(p.px, p.w, p.h, panely) }.getOrNull()

    override fun bubliny(): List<SbPanelyObrazu.Obdelnik> = runCatching {
        SbBubliny.kandidati(p.px, p.w, p.h).map { SbPanelyObrazu.Obdelnik(it.x0, it.y0, it.x1, it.y1) }
    }.getOrElse { emptyList() }

    override fun pasyPopisku(panely: List<SbPanelyObrazu.Obdelnik>): List<SbPanelyObrazu.Obdelnik?> =
        runCatching { panely.map { SbPanelyObrazu.pasPopisku(p.px, p.w, p.h, it) } }.getOrElse { panely.map { null } }
}

object PredkrokyObrazu {

    const val PRAZDNA_MASKA = "maska je prázdná"

    class Odstraneni(val fotka: ByteArray, val maska: ByteArray, val ramecku: Int)

    fun odstraneni(fotka: ByteArray, stetec: ByteArray, o: Obrazy): Odstraneni {
        val f = o.nacti(fotka) ?: throw IllegalArgumentException("fotku nejde načíst")
        val m0 = o.nacti(stetec) ?: throw IllegalArgumentException("masku nejde načíst")

        val m = if (m0.w == f.w && m0.h == f.h) m0 else o.zmen(m0, f.w, f.h)
        val ramecky = OdstraneniPredmetu.obdelniky(
            BooleanArray(f.w * f.h) { OdstraneniPredmetu.zacmarano(m.px[it]) }, f.w, f.h,
        )
        require(ramecky.isNotEmpty()) { PRAZDNA_MASKA }
        return Odstraneni(
            o.png(Pixely(f.w, f.h, OdstraneniPredmetu.vyznac(f.px, f.w, f.h, ramecky))),
            o.png(Pixely(f.w, f.h, OdstraneniPredmetu.maska(f.w, f.h, ramecky))),
            ramecky.size,
        )
    }

    private const val CEKANI_BUBLIN_S = 180
    private val PAMET_BUBLIN = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()

    suspend fun bubliny(
        klient: ComfyClient, clientId: String, bajty: ByteArray, repliky: List<String>, o: Obrazy,
        nahraj: suspend (ByteArray) -> String,
        chyba: (Throwable) -> Unit = {},
    ): ByteArray {
        if (repliky.isEmpty()) return bajty
        val klic = otisk(bajty, repliky)
        PAMET_BUBLIN[klic]?.let { return it }
        val vysledek = runCatching { bezBublin(klient, clientId, bajty, repliky, o, nahraj) }
            .onFailure(chyba).getOrNull() ?: bajty
        PAMET_BUBLIN[klic] = vysledek
        return vysledek
    }

    private suspend fun bezBublin(
        klient: ComfyClient, clientId: String, bajty: ByteArray, repliky: List<String>, o: Obrazy,
        nahraj: suspend (ByteArray) -> String,
    ): ByteArray? {
        if (withContext(Dispatchers.IO) { klient.objectInfo(SbFilmBuilder.OCR_CLASS) } == null) return null
        val obr = withContext(Dispatchers.Default) { o.nacti(bajty) } ?: return null
        val w = obr.w; val h = obr.h; val px = obr.px

        val oblasti = withContext(Dispatchers.Default) {
            (SbPanelyObrazu.najdi(px, w, h) ?: listOf(SbPanelyObrazu.Obdelnik(0, 0, w, h))) +
                SbBubliny.kandidati(px, w, h).map { SbPanelyObrazu.Obdelnik(it.x0, it.y0, it.x1, it.y1) }
        }
        val jmeno = nahraj(bajty)
        val wf = SbFilmBuilder.buildOcr(jmeno, SbFilmBuilder.oblastiJson(oblasti))
        val pid = UUID.randomUUID().toString()
        withContext(Dispatchers.IO) { klient.queuePrompt(wf, clientId, pid) }
        var json: String? = null
        for (i in 0 until CEKANI_BUBLIN_S) {
            delay(1000)
            val hist = withContext(Dispatchers.IO) { klient.history(pid) } ?: continue
            if (hist.optJSONObject("status")?.optString("status_str") == "error") return null
            val vystup = hist.optJSONObject("outputs")?.optJSONObject(SbFilmBuilder.N_OCR_VYSTUP) ?: continue
            json = vystup.optJSONArray("text")?.optString(0)
            break
        }
        val (slova, ow, oh) = SbBubliny.slovaZOcr(json ?: return null) ?: return null
        val seminka = SbBubliny.seminka(slova, ow, oh, repliky)
        val maska = withContext(Dispatchers.Default) { SbBubliny.maska(px, w, h, seminka) } ?: return null
        val n = withContext(Dispatchers.Default) { SbBubliny.zacisti(px, w, h, maska) }
        if (n == 0) return null
        return withContext(Dispatchers.Default) { o.png(Pixely(w, h, px)) }
    }

    private fun otisk(bajty: ByteArray, repliky: List<String>): String {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(bajty)
        repliky.forEach { md.update(it.toByteArray(Charsets.UTF_8)); md.update(0) }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun jmenoZObsahu(bajty: ByteArray): String {
        val hex = MessageDigest.getInstance("SHA-1").digest(bajty).take(8).joinToString("") { "%02x".format(it) }
        val ext = if (bajty.size > 4 && bajty[0] == 0x89.toByte() && bajty[1] == 0x50.toByte()) "png" else "jpg"
        return "ref_$hex.$ext"
    }
}
