package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.ceil

object SbOstreniBuilder {

    const val RTX_CLASS = "RTXVideoSuperResolution"
    const val SLICE_CLASS = "Video Slice"
    const val ULOZ_CLASS = "PocketUlozObraz_v1"
    const val SPOJ_CLASS = "PocketSpojVideo_v1"
    const val KVALITA = "ULTRA"
    const val FPS_FILMU = 24.0

    const val CRF = 16
    const val PRESET = "slow"

    const val CIL_KRATSI = 1080

    const val MAX_NASOBEK = 4.0

    private const val CELE_DVA = 2.0

    const val PREFIX_CASTI = "pocket_doostreni/cast"

    private const val GIB = 1024L * 1024L * 1024L

    const val ROZPOCET_CASTI: Long = 16L * GIB

    const val REZERVA_RAM: Long = 8L * GIB

    const val MIN_VOLNA_RAM: Long = 25L * GIB

    const val REZIE = 1.10

    const val NEJVETSI_SIRKA = 1344
    const val NEJVETSI_VYSKA = 768

    fun nasobek(sirka: Int, vyska: Int): Double {
        val kratsi = minOf(sirka, vyska)
        if (kratsi <= 0 || kratsi >= CIL_KRATSI) return 0.0
        val k = CIL_KRATSI.toDouble() / kratsi
        if (k >= MAX_NASOBEK) return MAX_NASOBEK
        if (k >= 1.95 && k < CELE_DVA) return CELE_DVA
        return Math.round(k * 100.0) / 100.0
    }

    fun jdeDoostrit(sirka: Int, vyska: Int): Boolean = nasobek(sirka, vyska) > 1.0

    fun vystupniRozmer(px: Int, nasobek: Double): Int =
        maxOf(8, Math.rint(((px * nasobek).toInt()) / 8.0).toInt() * 8)

    fun bajtuNaSnimek(w: Int, h: Int, nasobek: Double): Long =
        w.toLong() * h * 12L + vystupniRozmer(w, nasobek).toLong() * vystupniRozmer(h, nasobek) * 12L

    fun odhadBajtu(w: Int, h: Int, snimku: Int, nasobek: Double): Long =
        Math.ceil(bajtuNaSnimek(w, h, nasobek) * REZIE * snimku).toLong()

    fun snimkuNaCast(w: Int, h: Int, nasobek: Double, rozpocet: Long = ROZPOCET_CASTI): Int =
        maxOf(1, (rozpocet / (bajtuNaSnimek(w, h, nasobek) * REZIE)).toInt())

    data class Cast(val start: Double, val delka: Double, val snimku: Int)

    data class Plan(
        val sirka: Int,
        val vyska: Int,
        val nasobek: Double,

        val snimku: Int,
        val fps: Double,
        val casti: List<Cast>,
    ) {
        val poCastech: Boolean get() = casti.size > 1

        val odhadCasti: Long get() = odhadBajtu(sirka, vyska, casti.maxOf { it.snimku }, nasobek)
        val vystupSirka: Int get() = vystupniRozmer(sirka, nasobek)
        val vystupVyska: Int get() = vystupniRozmer(vyska, nasobek)
    }

    fun naplanuj(
        sirka: Int, vyska: Int, sekundy: Double, zmereno: Boolean,
        fps: Double = FPS_FILMU, rozpocet: Long = ROZPOCET_CASTI,
    ): Plan {
        val k = nasobek(sirka, vyska).takeIf { it > 0.0 } ?: 1.0
        val rezerva = if (zmereno) 0.5 else 2.0
        val snimku = ceil((sekundy.coerceAtLeast(0.1) + rezerva) * fps).toInt()
        val naCast = snimkuNaCast(sirka, vyska, k, rozpocet)
        val odhadPoctu = ceil(snimku.toDouble() / naCast).toInt().coerceAtLeast(1)
        if (odhadPoctu == 1) return Plan(sirka, vyska, k, snimku, fps, listOf(Cast(0.0, 0.0, snimku)))
        val delka = ceil(snimku.toDouble() / odhadPoctu).toInt()

        val pocet = ceil(snimku.toDouble() / delka).toInt()
        val casti = (0 until pocet).map { i ->
            val od = i * delka
            val start = if (i == 0) 0.0 else (od - 0.5) / fps
            val konec = (od + delka - 0.5) / fps
            if (i == pocet - 1) Cast(zaokrouhli(start), 0.0, snimku - od)
            else Cast(zaokrouhli(start), zaokrouhli(konec - start), delka)
        }
        return Plan(sirka, vyska, k, snimku, fps, casti)
    }

    private fun zaokrouhli(s: Double) = Math.round(s * 1_000_000.0) / 1_000_000.0

    fun rozmeryNeboNic(text: String): Pair<Int, Int>? {
        val m = Regex("""(\d{2,5})\s*[×x]\s*(\d{2,5})""").find(text) ?: return null
        val w = m.groupValues[1].toIntOrNull() ?: return null
        val h = m.groupValues[2].toIntOrNull() ?: return null
        return if (w in 64..8192 && h in 64..8192) w to h else null
    }

    fun rozmery(text: String): Pair<Int, Int> = rozmeryNeboNic(text) ?: (NEJVETSI_SIRKA to NEJVETSI_VYSKA)

    fun staci(volnoBajtu: Long, odhad: Long): Boolean =
        volnoBajtu >= maxOf(odhad + REZERVA_RAM, MIN_VOLNA_RAM)

    fun potreba(odhad: Long): Long = maxOf(odhad + REZERVA_RAM, MIN_VOLNA_RAM)

    fun gb(b: Long): String = "%.1f".format(Locale.ROOT, b.toDouble() / GIB)

    const val N_VIDEO = "1"
    const val N_VYREZ = "2"
    const val N_CASTI = "3"
    const val N_RTX = "4"

    const val N_ULOZ = "5"

    const val N_SPOJ = "6"

    private fun rtx(obrazky: JSONArray, nasobek: Double) = uzel(RTX_CLASS, "RTX Video Super Resolution", JSONObject()
        .put("images", obrazky)
        .put("resize_type", "scale by multiplier")
        .put("resize_type.scale", nasobek)
        .put("quality", KVALITA)
        .put("strength", 1.0)
        .put("image_encoding", "8-bit RGB"))

    private fun ulozObraz(prefix: String) = uzel(ULOZ_CLASS, "Uložit obraz", JSONObject()
        .put("images", odkaz(N_RTX)).put("fps", odkaz(N_CASTI, 2))
        .put("filename_prefix", prefix).put("crf", CRF).put("preset", PRESET))

    fun buildCely(film: String, nasobek: Double, prefix: String): JSONObject {
        val wf = JSONObject()
        wf.put(N_VIDEO, uzel("LoadVideo", "Film", JSONObject().put("file", film)))
        wf.put(N_CASTI, uzel("GetVideoComponents", "Snímky", JSONObject().put("video", odkaz(N_VIDEO))))
        wf.put(N_RTX, rtx(odkaz(N_CASTI, 0), nasobek))
        wf.put(N_ULOZ, ulozObraz(PREFIX_CASTI))
        wf.put(N_SPOJ, uzel(SPOJ_CLASS, "Obraz + původní zvuk", JSONObject()
            .put("obraz", odkaz(N_ULOZ)).put("filename_prefix", prefix)
            .put("zvuk_ze_souboru", film).put("snimky_jako", film)))
        return wf
    }

    fun buildCast(film: String, cast: Cast, nasobek: Double): JSONObject {
        val wf = JSONObject()
        wf.put(N_VIDEO, uzel("LoadVideo", "Film", JSONObject().put("file", film)))
        wf.put(N_VYREZ, uzel(SLICE_CLASS, "Část filmu", JSONObject()
            .put("video", odkaz(N_VIDEO)).put("start_time", cast.start).put("duration", cast.delka)
            .put("strict_duration", false)))
        wf.put(N_CASTI, uzel("GetVideoComponents", "Snímky", JSONObject().put("video", odkaz(N_VYREZ))))
        wf.put(N_RTX, rtx(odkaz(N_CASTI, 0), nasobek))
        wf.put(N_ULOZ, ulozObraz(PREFIX_CASTI))
        return wf
    }

    fun buildSpojeni(film: String, casti: List<String>, prefix: String): JSONObject {
        require(casti.isNotEmpty())
        return JSONObject().put(N_SPOJ, uzel(SPOJ_CLASS, "Spojení částí + původní zvuk", JSONObject()
            .put("obraz", casti.joinToString("\n")).put("filename_prefix", prefix)
            .put("zvuk_ze_souboru", film).put("snimky_jako", film)))
    }

    fun zVystupu(filename: String, subfolder: String): String = SbHudbaBuilder.zVystupu(filename, subfolder)

    fun ulozenaCast(historie: JSONObject?): String? {
        val o = historie?.optJSONObject("outputs")?.optJSONObject(N_ULOZ) ?: return null
        for (klic in listOf("images", "videos", "gifs")) {
            val f = o.optJSONArray(klic)?.optJSONObject(0) ?: continue
            val jmeno = f.optString("filename").takeIf { it.isNotBlank() } ?: continue
            if (f.optString("type", "output") != "output") continue
            return zVystupu(jmeno, f.optString("subfolder"))
        }
        return null
    }

    fun nodeClasses(wf: JSONObject): Map<String, String> = SbFilmBuilder.nodeClasses(wf)

    fun stageForClass(cls: String?): Stage = when (cls) {
        "LoadVideo", "LoadAudio", SLICE_CLASS, "GetVideoComponents" -> Stage.REFERENCES
        RTX_CLASS -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun rangeForClass(cls: String?, cast: Int, casti: Int, spojeni: Boolean): Pair<Float, Float> {
        val (od, `do`) = when {
            casti <= 1 -> 0.06f to 0.90f
            spojeni -> 0.86f to 0.90f
            else -> {
                val krok = 0.80f / casti
                (0.06f + krok * cast) to (0.06f + krok * (cast + 1))
            }
        }
        val (a, b) = when (stageForClass(cls)) {
            Stage.REFERENCES -> 0.00f to 0.15f
            Stage.SAMPLING -> 0.15f to 0.80f
            else -> 0.80f to 1.00f
        }
        return (od + (`do` - od) * a) to (od + (`do` - od) * b)
    }

    fun praceCasti(plan: Plan, cast: Cast): Double =
        plan.vystupSirka.toDouble() * plan.vystupVyska * cast.snimku / 1_000_000.0

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls).put("inputs", vstupy).put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)
}
