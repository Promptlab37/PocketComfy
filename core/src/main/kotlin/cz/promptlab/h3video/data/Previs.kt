package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import org.json.JSONArray
import org.json.JSONObject
import cz.promptlab.h3video.util.Nahled
import java.io.File
import kotlin.math.hypot
import kotlin.random.Random

enum class PrevisTvar { KVADR, VALEC, KUZEL }

@Immutable
data class PrevisKus(
    val id: Int,
    val nazevCs: String,
    val nazevEn: String,
    val tvar: PrevisTvar,
    val x: Float,
    val y: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val z: Float = 0f,
    val rot: Float = 0f,
    val konstrukce: Boolean = false,
) {
    val nazev: String get() = t(nazevCs)

    fun json(): JSONObject = JSONObject()
        .put("tvar", when (tvar) { PrevisTvar.KVADR -> "kvadr"; PrevisTvar.VALEC -> "valec"; PrevisTvar.KUZEL -> "kuzel" })
        .put("x", x.toDouble()).put("y", y.toDouble()).put("z", z.toDouble())
        .put("sx", sx.toDouble()).put("sy", sy.toDouble()).put("sz", sz.toDouble())
        .put("r", (sx / 2f).toDouble()).put("rot", rot.toDouble())
}

enum class PrevisSada(
    private val titleCs: String,
    val promptEn: String,

    val interier: Boolean,
    val sirka: Float,
    val hloubka: Float,
    val vyskaStropu: Float,
) {
    OBYVAK("Obývák", "a cozy living room", true, 6f, 5f, 2.6f),
    KANCELAR("Kancelář", "an open-plan office", true, 8f, 6f, 2.8f),
    KUCHYN("Kuchyň", "a home kitchen", true, 5f, 4.4f, 2.6f),
    KAVARNA("Kavárna", "a small café", true, 8f, 6f, 3.0f),
    STUDIO("Studio", "a bright photo studio", true, 10f, 8f, 4.0f),
    ULICE("Ulice", "a city street", false, 30f, 30f, 0f),
    LES("Les", "a forest", false, 30f, 30f, 0f);

    val title: String get() = t(titleCs)

    val rozsah: PrevisRozsah
        get() = if (interier) PrevisRozsah(-sirka / 2 - 0.4f, sirka / 2 + 0.4f, -hloubka / 2 - 0.4f, hloubka / 2 + 0.4f)
        else PrevisRozsah(-8f, 8f, -8f, 8f)

    fun omez(x: Float, y: Float, okraj: Float = 0.3f): Pair<Float, Float> {
        val r = if (interier) PrevisRozsah(-sirka / 2 + okraj, sirka / 2 - okraj, -hloubka / 2 + okraj, hloubka / 2 - okraj) else rozsah
        return x.coerceIn(r.xOd, r.xDo) to y.coerceIn(r.yOd, r.yDo)
    }

    fun konstrukce(): List<PrevisKus> {
        if (!interier) return listOf(PrevisKus(-1, "Zem", "ground", PrevisTvar.KVADR, 0f, 0f, 80f, 80f, 0.1f, z = -0.1f, konstrukce = true))
        val w = sirka; val d = hloubka; val h = vyskaStropu; val tl = 0.12f
        return listOf(
            PrevisKus(-1, "Podlaha", "floor", PrevisTvar.KVADR, 0f, 0f, w + 0.4f, d + 0.4f, 0.1f, z = -0.1f, konstrukce = true),
            PrevisKus(-2, "Strop", "ceiling", PrevisTvar.KVADR, 0f, 0f, w + 0.4f, d + 0.4f, 0.1f, z = h, konstrukce = true),
            PrevisKus(-3, "Stěna", "wall", PrevisTvar.KVADR, 0f, d / 2 + tl / 2, w + 0.4f, tl, h, konstrukce = true),
            PrevisKus(-4, "Stěna", "wall", PrevisTvar.KVADR, 0f, -d / 2 - tl / 2, w + 0.4f, tl, h, konstrukce = true),
            PrevisKus(-5, "Stěna", "wall", PrevisTvar.KVADR, -w / 2 - tl / 2, 0f, tl, d + 0.4f, h, konstrukce = true),
            PrevisKus(-6, "Stěna", "wall", PrevisTvar.KVADR, w / 2 + tl / 2, 0f, tl, d + 0.4f, h, konstrukce = true),
        )
    }

    fun nabytek(): List<PrevisKus> {
        var id = 0
        fun k(cs: String, en: String, x: Float, y: Float, sx: Float, sy: Float, sz: Float, rot: Float = 0f, z: Float = 0f, tvar: PrevisTvar = PrevisTvar.KVADR) =
            PrevisKus(++id, cs, en, tvar, x, y, sx, sy, sz, z, rot)
        return when (this) {
            OBYVAK -> listOf(
                k("Gauč", "sofa", -1.0f, 1.95f, 2.2f, 0.9f, 0.85f),
                k("Konferenční stolek", "coffee table", -1.0f, 0.85f, 1.1f, 0.6f, 0.45f),
                k("Křeslo", "armchair", 1.6f, 1.2f, 0.9f, 0.9f, 0.9f, rot = -30f),
                k("Knihovna", "bookcase", 2.45f, 2.25f, 1.0f, 0.4f, 2.0f),
                k("Lampa", "floor lamp", -2.6f, 2.1f, 0.35f, 0.35f, 1.6f, tvar = PrevisTvar.VALEC),
            )
            KANCELAR -> buildList {
                for ((x, y) in listOf(-2.2f to 0.4f, 2.2f to 0.4f, -2.2f to 1.9f, 2.2f to 1.9f)) {
                    add(k("Stůl", "desk", x, y, 1.6f, 0.8f, 0.75f))
                    add(k("Židle", "office chair", x, y - 0.65f, 0.55f, 0.55f, 0.95f))
                }
                add(k("Skříň", "cabinet", 3.45f, 2.6f, 1.0f, 0.6f, 2.0f))
                add(k("Regál", "shelf", 0f, 2.75f, 2.4f, 0.4f, 1.8f))
            }
            KUCHYN -> listOf(
                k("Linka", "kitchen counter", -0.3f, 1.9f, 3.6f, 0.6f, 0.9f),
                k("Horní skříňky", "wall cabinets", -0.3f, 2.02f, 3.6f, 0.35f, 0.7f, z = 1.5f),
                k("Lednice", "fridge", 2.05f, 1.85f, 0.7f, 0.7f, 1.9f),
                k("Stůl", "dining table", 0f, -0.2f, 1.2f, 0.8f, 0.75f),
                k("Židle", "chair", -0.85f, -0.2f, 0.45f, 0.45f, 0.9f),
                k("Židle", "chair", 0.85f, -0.2f, 0.45f, 0.45f, 0.9f),
            )
            KAVARNA -> buildList {
                add(k("Pult", "counter", -1.6f, 2.3f, 3.0f, 0.7f, 1.05f))
                for ((x, y) in listOf(-2.4f to 0.2f, 0.4f to 0.2f, 2.6f to 1.2f, 2.6f to -1.0f)) {
                    add(k("Stolek", "café table", x, y, 0.8f, 0.8f, 0.75f, tvar = PrevisTvar.VALEC))
                    add(k("Židle", "chair", x - 0.65f, y, 0.45f, 0.45f, 0.9f))
                    add(k("Židle", "chair", x + 0.65f, y, 0.45f, 0.45f, 0.9f))
                }
            }
            STUDIO -> listOf(
                k("Stolička", "stool", 0f, 1.2f, 0.45f, 0.45f, 0.65f, tvar = PrevisTvar.VALEC),
            )
            ULICE -> buildList {
                add(k("Chodník", "sidewalk", 0f, 5f, 60f, 3f, 0.15f))
                val vysky = listOf(9f, 14f, 7f, 18f, 11f, 8f, 15f, 10f)
                vysky.forEachIndexed { i, h -> add(k("Dům", "building", -21f + i * 6f, 10f, 5.6f, 7f, h)) }
                for (i in -2..2) add(k("Lampa", "street lamp", i * 6f + 3f, 3.8f, 0.16f, 0.16f, 4.5f, tvar = PrevisTvar.VALEC))
                add(k("Auto", "parked car", 4.5f, 2.6f, 4.2f, 1.8f, 1.4f))
                add(k("Lavička", "bench", -3f, 4.6f, 1.6f, 0.5f, 0.45f))
            }
            LES -> emptyList()
        }
    }

    fun stromy(volno: List<Pair<Float, Float>>): List<PrevisKus> {
        if (this != LES) return emptyList()
        val rnd = Random(7)
        val out = ArrayList<PrevisKus>()
        var id = 1000
        var pokusu = 0
        while (out.size < 140 && pokusu < 5000) {
            pokusu++
            val x = rnd.nextFloat() * 32f - 16f
            val y = rnd.nextFloat() * 26f - 8f
            if (volno.any { (vx, vy) -> hypot(vx - x, vy - y) < 1.4f }) continue
            val r = 0.14f + rnd.nextFloat() * 0.16f
            val h = 7f + rnd.nextFloat() * 5f
            out += PrevisKus(id++, "Strom", "tree", PrevisTvar.VALEC, x, y, 2 * r, 2 * r, h)
            out += PrevisKus(id++, "Koruna", "tree crown", PrevisTvar.KUZEL, x, y, 2.8f + rnd.nextFloat() * 2f, 2.8f, h * 0.6f, z = h * 0.45f, konstrukce = true)
        }
        return out
    }
}

data class PrevisRozsah(val xOd: Float, val xDo: Float, val yOd: Float, val yDo: Float)

enum class PrevisAkce(private val titleCs: String, val json: String, val rychlost: Float) {
    STOJI("Stojí", "stoji", 0f),
    JDE("Jde", "chuze", 1.4f),
    BEZI("Běží", "beh", 3.5f),
    MLUVI("Mluví", "mluvi", 0f);

    val title: String get() = t(titleCs)
    val hybeSe: Boolean get() = rychlost > 0f
}

enum class PrevisVyska(private val titleCs: String, val metry: Float) {
    DITE("Dítě", 1.2f),
    DOSPELY("Dospělý", 1.75f),
    VYSOKY("Vysoký", 1.92f);

    val title: String get() = t(titleCs)
}

@Immutable
data class PrevisPostava(
    val startX: Float,
    val startY: Float,
    val cilX: Float,
    val cilY: Float,
    val akce: PrevisAkce = PrevisAkce.JDE,

    val fotka: File? = null,

    val nahled: Nahled? = null,
    val jmeno: String = "",

    val knihovnaId: String = "",
    val vzhledEn: String = "",
    val vyska: PrevisVyska = PrevisVyska.DOSPELY,

    val divaSe: Int = -1,
) {
    val hybeSe: Boolean get() = akce.hybeSe && hypot(cilX - startX, cilY - startY) > 0.05f

    fun zGalerie(soubor: File, nahled: Nahled?): PrevisPostava =
        copy(fotka = soubor, nahled = nahled, jmeno = if (knihovnaId.isNotBlank()) "" else jmeno, knihovnaId = "", vzhledEn = "")
}

enum class PrevisZaber(private val titleCs: String, val promptEn: String, val vyskaVyrezu: Float, val vyskaCile: Float) {
    CELEK("Celek", "wide shot", 2.4f, 0.55f),
    POLOCELEK("Polocelek", "medium shot", 1.25f, 0.78f),
    DETAIL("Detail", "close-up", 0.45f, 0.93f),
    PRES_RAMENO("Přes rameno", "over-the-shoulder shot", 0.9f, 0.93f);

    val title: String get() = t(titleCs)

    companion object {

        fun podleVzdalenosti(d: Float, ohnisko: Int, naVysku: Boolean): PrevisZaber {
            val vyska = d * PrevisKamera.senzorVyska(naVysku) / ohnisko
            return listOf(CELEK, POLOCELEK, DETAIL).minBy { kotlin.math.abs(kotlin.math.ln(vyska / it.vyskaVyrezu)) }
        }
    }
}

enum class PrevisVyskaKamery(private val titleCs: String, val promptEn: String) {
    ZABI("Podhled", "low angle"),
    OCNI("Oči", "eye level"),
    NADHLED("Nadhled", "high angle");

    val title: String get() = t(titleCs)
}

enum class PrevisPohyb(private val titleCs: String) {
    STATICKA("Statická"),
    NAJEZD("Nájezd"),
    ODJEZD("Odjezd"),
    JIZDA("Jízda"),
    SLEDUJE("Sleduje");

    val title: String get() = t(titleCs)

    val sMirou: Boolean get() = this == NAJEZD || this == ODJEZD || this == JIZDA
}

@Immutable
data class PrevisKamera(
    val x: Float = 0f,
    val y: Float = -2f,
    val vyska: PrevisVyskaKamery = PrevisVyskaKamery.OCNI,
    val ohnisko: Int = 35,
    val zaber: PrevisZaber = PrevisZaber.POLOCELEK,

    val na: Int = 0,
    val pohyb: PrevisPohyb = PrevisPohyb.STATICKA,

    val mira: Float = 0.5f,
) {
    companion object {
        val OBJEKTIVY = listOf(24, 35, 50, 85)

        fun senzorVyska(naVysku: Boolean): Float = if (naVysku) 36f else 36f * 9f / 16f
        fun senzorSirka(naVysku: Boolean): Float = if (naVysku) 36f * 9f / 16f else 36f
    }
}

@Immutable
data class PrevisScene(
    val sada: PrevisSada = PrevisSada.OBYVAK,

    val kusy: List<PrevisKus> = PrevisSada.OBYVAK.nabytek(),
    val postavy: List<PrevisPostava> = emptyList(),
    val kamera: PrevisKamera = PrevisKamera(),
    val sablona: PrevisSablona? = null,
    val sekundy: Float = 6f,
    val naVysku: Boolean = false,
    val popis: String = "",
    val rychle: Boolean = true,
) {
    val fotky: List<File> get() = postavy.mapNotNull { it.fotka }
    val canAddPostava: Boolean get() = postavy.size < MAX_POSTAV
    val snimku: Int get() = cz.promptlab.h3video.comfy.H3ControlNetBuilder.snimku(sekundy)

    fun objekty(): List<PrevisKus> = sada.konstrukce() + kusy + sada.stromy(volno())

    private fun volno(): List<Pair<Float, Float>> = buildList {
        add(kamera.x to kamera.y)
        postavy.forEach { p ->
            val d = hypot(p.cilX - p.startX, p.cilY - p.startY)
            val n = maxOf(1, (d / 0.5f).toInt())
            for (i in 0..n) add((p.startX + (p.cilX - p.startX) * i / n) to (p.startY + (p.cilY - p.startY) * i / n))
        }
        val c = PrevisCas(this@PrevisScene).kamera(0f)
        for (i in 0..10) add((c.x + (c.tx - c.x) * i / 10f) to (c.y + (c.ty - c.y) * i / 10f))
    }

    fun scenaJson(sirka: Int, vyska: Int, snimku: Int): String {
        val cas = PrevisCas(this)
        val snimky = JSONArray()
        for (f in 0 until snimku) {
            val t = f / FPS.toFloat()
            val k = cas.kamera(t)
            val pp = JSONArray()
            postavy.indices.forEach { i ->
                val s = cas.postava(i, t)
                pp.put(JSONArray().put(r(s.x)).put(r(s.y)).put(r(s.smer)).put(r(s.usla)).put(if (s.jde) (if (postavy[i].akce == PrevisAkce.BEZI) 2 else 1) else 0))
            }
            snimky.put(JSONObject()
                .put("k", JSONArray().put(r(k.x)).put(r(k.y)).put(r(k.z)).put(r(k.tx)).put(r(k.ty)).put(r(k.tz)))
                .put("p", pp))
        }
        return JSONObject()
            .put("verze", 2)
            .put("snimku", snimku)
            .put("fps", FPS)
            .put("sirka", sirka)
            .put("vyska", vyska)
            .put("ohnisko", kamera.ohnisko)
            .put("objekty", JSONArray().apply { objekty().forEach { put(it.json()) } })
            .put("postavy", JSONArray().apply { postavy.forEach { put(JSONObject().put("vyska", it.vyska.metry.toDouble())) } })
            .put("snimky", snimky)
            .toString()
    }

    private fun r(v: Float): Double = Math.round(v * 1000.0) / 1000.0

    companion object {
        const val MAX_POSTAV = 3
        const val FPS = 24
        const val MIN_S = 5f
        const val MAX_S = 15f
    }
}

fun previsProblem(s: PrevisScene): String? = when {
    s.postavy.isEmpty() -> t("Přidej aspoň jednu postavu.")
    else -> null
}
