package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.Normalizer

enum class RoleFotky(val kod: String) {

    TVAR("face"),

    CELA("body"),

    OBLECENI("outfit");

    companion object {
        fun zKodu(k: String?): RoleFotky = entries.firstOrNull { it.kod == k } ?: TVAR
        const val MAX_TVARI = 3
        const val MAX_CELA = 1
        const val MAX_OBLECENI = 2
    }
}

data class FotkaPostavy(val soubor: String, val sha: String, val role: RoleFotky, val varianta: String? = null)

data class VariantaObleceni(val id: String, val nazev: String, val popis: String = "")

data class HlasPostavy(val id: String = "", val soubor: String = "", val nazev: String = "") {
    val jeVzorek: Boolean get() = soubor.isNotBlank()
}

data class PostavaKnihovny(
    val id: String,
    val jmeno: String,

    val prezdivky: List<String> = emptyList(),

    val stitek: String = "",

    val vzhled: String = "",
    val fotky: List<FotkaPostavy> = emptyList(),

    val varianty: List<VariantaObleceni> = listOf(VariantaObleceni(VYCHOZI_VARIANTA, "")),
    val hlas: HlasPostavy? = null,

    val preklady: Map<String, String> = emptyMap(),

    val verze: Int = 1,
    val vytvoreno: Long = 0L,
    val upraveno: Long = 0L,
) {
    fun tvare(): List<FotkaPostavy> = fotky.filter { it.role == RoleFotky.TVAR }
    fun cela(): FotkaPostavy? = fotky.firstOrNull { it.role == RoleFotky.CELA }
    fun obleceni(varianta: String): List<FotkaPostavy> = fotky.filter { it.role == RoleFotky.OBLECENI && it.varianta == varianta }
    fun varianta(id: String?): VariantaObleceni = varianty.firstOrNull { it.id == id } ?: varianty.first()
    val hlavniTvar: FotkaPostavy? get() = tvare().firstOrNull()

    companion object {
        const val VYCHOZI_VARIANTA = "v1"
    }
}

object KnihovnaPostav {

    const val VERZE_FORMATU = 1

    fun doJson(p: PostavaKnihovny): JSONObject = JSONObject()
        .put("id", p.id).put("jmeno", p.jmeno)
        .put("prezdivky", JSONArray(p.prezdivky))
        .put("stitek", p.stitek).put("vzhled", p.vzhled)
        .put("fotky", JSONArray().also { a ->
            p.fotky.forEach { f ->
                a.put(JSONObject().put("soubor", f.soubor).put("sha", f.sha).put("role", f.role.kod)
                    .apply { f.varianta?.let { put("varianta", it) } })
            }
        })
        .put("varianty", JSONArray().also { a ->
            p.varianty.forEach { v -> a.put(JSONObject().put("id", v.id).put("nazev", v.nazev).put("popis", v.popis)) }
        })
        .apply {
            p.hlas?.let { h -> put("hlas", JSONObject().put("id", h.id).put("soubor", h.soubor).put("nazev", h.nazev)) }
        }
        .put("preklady", JSONObject().also { j -> p.preklady.forEach { (k, v) -> j.put(k, v) } })
        .put("verze", p.verze).put("vytvoreno", p.vytvoreno).put("upraveno", p.upraveno)

    fun zJson(j: JSONObject): PostavaKnihovny? = runCatching {
        val id = j.getString("id").takeIf { bezpecneId(it) } ?: return null
        val varianty = (0 until (j.optJSONArray("varianty")?.length() ?: 0)).mapNotNull { i ->
            j.getJSONArray("varianty").optJSONObject(i)?.let { v ->
                VariantaObleceni(v.optString("id").ifBlank { return@let null }, v.optString("nazev"), v.optString("popis"))
            }
        }.distinctBy { it.id }.ifEmpty { listOf(VariantaObleceni(PostavaKnihovny.VYCHOZI_VARIANTA, "")) }
        val fotky = (0 until (j.optJSONArray("fotky")?.length() ?: 0)).mapNotNull { i ->
            j.getJSONArray("fotky").optJSONObject(i)?.let { f ->
                val soubor = f.optString("soubor").takeIf { bezpecneJmeno(it) } ?: return@let null
                FotkaPostavy(soubor, f.optString("sha"), RoleFotky.zKodu(f.optString("role")),
                    f.optString("varianta").takeIf { it.isNotBlank() })
            }
        }
        val hlas = j.optJSONObject("hlas")?.let { h ->
            HlasPostavy(h.optString("id"), h.optString("soubor").takeIf { bezpecneJmeno(it) }.orEmpty(), h.optString("nazev"))
        }?.takeIf { it.id.isNotBlank() || it.soubor.isNotBlank() }
        PostavaKnihovny(
            id = id,
            jmeno = j.optString("jmeno").trim(),
            prezdivky = (0 until (j.optJSONArray("prezdivky")?.length() ?: 0)).map { j.getJSONArray("prezdivky").optString(it).trim() }
                .filter { it.isNotBlank() },
            stitek = j.optString("stitek").trim(),
            vzhled = j.optString("vzhled"),
            fotky = fotky,
            varianty = varianty,
            hlas = hlas,
            preklady = j.optJSONObject("preklady")?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty()
                .filterValues { it.isNotBlank() },
            verze = j.optInt("verze", 1).coerceAtLeast(1),
            vytvoreno = j.optLong("vytvoreno"),
            upraveno = j.optLong("upraveno"),
        )
    }.getOrNull()

    fun seznamDoJson(postavy: List<PostavaKnihovny>): JSONObject = JSONObject()
        .put("format", VERZE_FORMATU)
        .put("postavy", JSONArray().also { a -> postavy.forEach { a.put(doJson(it)) } })

    fun seznamZJson(text: String): List<PostavaKnihovny> = runCatching {
        val j = JSONObject(text)
        val a = j.optJSONArray("postavy") ?: return emptyList()
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::zJson) }.distinctBy { it.id }
    }.getOrDefault(emptyList())

    fun bezpecneId(id: String) = Regex("""[A-Za-z0-9_-]{1,64}""").matches(id)
    fun bezpecneJmeno(jmeno: String) = Regex("""[A-Za-z0-9_.-]{1,96}""").matches(jmeno) && !jmeno.startsWith(".") && ".." !in jmeno

    fun sha(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    fun sha(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    fun otisk(p: PostavaKnihovny, varianta: String?): String {
        val v = p.varianta(varianta)
        return sha(listOf(
            "postava1", p.id,
            p.fotky.filter { it.role != RoleFotky.OBLECENI || it.varianta == v.id }.joinToString("|") { "${it.role.kod}:${it.sha}" },
            p.vzhled.trim(), v.id, v.popis.trim(),
            p.hlas?.let { "${it.id}:${it.soubor}" }.orEmpty(),
        ).joinToString("\u0001"))
    }

    fun vzhledVeVariante(p: PostavaKnihovny, varianta: String?): String {
        val v = p.varianta(varianta)
        return listOf(p.vzhled.trim().trimEnd('.', ',', ';'), v.popis.trim().trimEnd('.', ',', ';'))
            .filter { it.isNotBlank() }.joinToString(", ")
    }

    fun klicPrekladu(cesky: String): String = sha("preklad1\u0001" + cesky.trim().replace(Regex("""\s+"""), " ")).take(24)

    fun anglicky(p: PostavaKnihovny, cesky: String): String? {
        if (cesky.isBlank()) return ""
        p.preklady[klicPrekladu(cesky)]?.let { return it }
        return cesky.takeIf { jeAnglicky(it) }
    }

    fun jeAnglicky(t: String) = t.none { it.code > 0x7F && it.isLetter() }

    private val OBECNE = setOf(
        "muz", "zena", "divka", "chlapec", "kluk", "holka", "dite", "deti", "mluvci", "vypravec", "vypravecka", "hlas",
        "postava", "osoba", "clovek", "pan", "pani", "slecna", "starec", "stareny", "babicka", "dedecek", "maminka", "tatinek",
        "mama", "tata", "syn", "dcera", "man", "woman", "girl", "boy", "child", "kid", "speaker", "narrator", "voice", "person",
        "character", "lady", "guy", "old man", "old woman", "young man", "young woman",
    )

    fun norm(t: String): String = Normalizer.normalize(t.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("""\p{Mn}+"""), "")
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim()

    fun lzeParovat(jmeno: String): Boolean {
        val n = norm(jmeno)
        if (n.isBlank() || n in OBECNE) return false
        if (Regex("""s\d{1,2}""").matches(n)) return false

        val bezCisel = n.split(' ').filter { w -> w.none { it.isDigit() } }.joinToString(" ")
        if (bezCisel.isBlank() || bezCisel in OBECNE) return false
        return SbFilmPrepis.jePostava(jmeno)
    }

    private fun jmenaPostavy(p: PostavaKnihovny) = (listOf(p.jmeno) + p.prezdivky).filter { it.isNotBlank() }

    private fun jinyZapis(filmu: String, knihovny: String): Boolean {
        if (!SbScenar.stejnaPostava(filmu, knihovny)) return false
        val a = norm(filmu).split(' '); val b = norm(knihovny).split(' ')
        if (a.size != b.size) return false
        return a.zip(b).all { (x, y) -> x == y || jistyTvar(x, y) }
    }

    private fun jistyTvar(x: String, y: String): Boolean {
        val (k, d) = if (x.length <= y.length) x to y else y to x
        if (k.length < 4) return false

        val navic = if (d.startsWith(k)) d.removePrefix(k) else null
        if (navic != null && (navic == "a" || navic == "ova" || navic == "ova" || navic.endsWith("ova"))) return false
        if (k.endsWith("el") && d == k.dropLast(2) + "la") return false
        if (navic != null && navic.length in 1..3) return true
        return k.length == d.length && k.length >= 6 && k.dropLast(1) == d.dropLast(1)
    }

    fun sparuj(jmeno: String, knihovna: List<PostavaKnihovny>): PostavaKnihovny? = kandidati(jmeno, knihovna).singleOrNull()

    fun kandidati(jmeno: String, knihovna: List<PostavaKnihovny>): List<PostavaKnihovny> {
        if (!lzeParovat(jmeno)) return emptyList()
        val n = norm(jmeno)
        val presne = knihovna.filter { p -> jmenaPostavy(p).any { norm(it) == n } }
        if (presne.isNotEmpty()) return presne.distinctBy { it.id }
        val vsechna = knihovna.flatMap { p -> jmenaPostavy(p).filter { lzeParovat(it) }.map { it to p } }
        val znama = SbFilmPrepis.znamaPostava(jmeno, vsechna.map { it.first })
        if (znama != null) {
            val k = vsechna.filter { it.first.equals(znama, ignoreCase = true) }.map { it.second }.distinctBy { it.id }
            if (k.isNotEmpty()) return k
        }
        return vsechna.filter { (j, _) ->
            j.none { it.isDigit() } && jmeno.none { it.isDigit() } && jinyZapis(jmeno, j)
        }.map { it.second }.distinctBy { it.id }
    }

    data class Pripojeni(val jednoznacne: String?, val nabidka: List<String>)

    fun kamPripojit(p: PostavaKnihovny, volnaJmena: List<String>): Pripojeni {
        val shoda = volnaJmena.filter { j -> kandidati(j, listOf(p)).isNotEmpty() }
        return Pripojeni(shoda.singleOrNull(), shoda + volnaJmena.filter { it !in shoda })
    }
}
