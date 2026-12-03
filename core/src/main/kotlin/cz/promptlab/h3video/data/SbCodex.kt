package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject

object SbCodex {

    enum class Stav(val kod: String) {
        CEKA("ceka"), KRESLI("kresli"), KONTROLA("kontrola"), HOTOVO("hotovo"), CHYBA("chyba");

        val bezi: Boolean get() = this == CEKA || this == KRESLI || this == KONTROLA

        companion object {
            fun zKodu(k: String?): Stav = entries.firstOrNull { it.kod == k } ?: CHYBA
        }
    }

    data class Polozka(
        val id: String,
        val napad: String,
        val format: String,
        val stav: Stav,
        val zprava: String,
        val vytvoreno: Long,
        val nazev: String,
        val panelu: Int,
        val sekund: Int,
        val rev: String,

        val bezObrazku: Boolean = false,

        val prostredi: Boolean = false,

        val rekvizit: Int = 0,
    ) {

        val titulek: String get() = nazev.ifBlank { zkrat(napad.lineSequence().firstOrNull().orEmpty().trim(), 60) }
    }

    data class Profil(val kod: String, val nazev: String)

    fun profily(json: String): List<Profil> = runCatching {
        val a = JSONObject(json).optJSONArray("profily") ?: return@runCatching emptyList()
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val kod = o.optString("kod")
            if (!Regex("^[a-z0-9_-]{1,40}$").matches(kod)) null else Profil(kod, o.optString("nazev").ifBlank { kod })
        }
    }.getOrDefault(emptyList())

    data class Postava(val jmeno: String, val vzhled: String, val fotky: List<ByteArray>)

    fun zkrat(s: String, max: Int): String {
        if (s.length <= max) return s
        val rez = s.take(max)
        val mezera = rez.lastIndexOf(' ')
        return (if (mezera > max / 2) rez.take(mezera) else rez).trimEnd(' ', ',', '.', ';') + "…"
    }

    const val REFMOD_PREFIX = "refmod:"

    const val MAX_POSTAV = 4
    const val MAX_FOTEK = 3
    const val MIN_NAPADU = 5
    const val MAX_NAPADU = 4000

    const val MIN_POZNAMKY = 5
    const val MAX_POZNAMKY = 2000

    fun obrazkyDeje(p: Polozka): List<String> =
        (if (p.prostredi) listOf("prostredi") else emptyList()) + (1..p.rekvizit.coerceIn(0, SbMistoDeje.MAX_REKVIZIT)).map { "rekvizita$it" }

    fun popisyDeje(json: String): Map<String, String> = runCatching {
        val o = JSONObject(json)
        fun popis(x: JSONObject?) = x?.let { it.optString("anglicky").ifBlank { it.optString("popis").ifBlank { it.optString("nazev") } } }
            ?.replace(Regex("""\s+"""), " ")?.trim()?.trimEnd('.')?.takeIf { it.isNotBlank() }
        val out = LinkedHashMap<String, String>()
        popis(o.optJSONObject("prostredi"))?.let { out["prostredi"] = it }
        val r = o.optJSONArray("rekvizity") ?: JSONArray()
        for (i in 0 until minOf(r.length(), SbMistoDeje.MAX_REKVIZIT)) popis(r.optJSONObject(i))?.let { out["rekvizita${i + 1}"] = it }
        out
    }.getOrDefault(emptyMap())

    private val ID = Regex("""^sb_\d{8}_\d{6}_[a-z0-9]{4}$""")
    fun platneId(id: String): Boolean = ID.matches(id)
    private val REV = Regex("^[0-9]{1,12}$")

    fun seznam(json: String): List<Polozka>? = runCatching {
        val a = JSONObject(json).getJSONArray("storyboardy")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val id = o.optString("id")
            if (!platneId(id)) return@mapNotNull null
            Polozka(
                id = id,
                napad = o.optString("napad"),
                format = o.optString("format", "16:9"),
                stav = Stav.zKodu(o.optString("stav")),
                zprava = o.optString("zprava"),
                vytvoreno = o.optLong("vytvoreno") * 1000L,
                nazev = o.optString("nazev"),
                panelu = o.optInt("panelu"),
                sekund = o.optInt("sekund"),

                rev = o.optString("rev").takeIf { REV.matches(it) } ?: "0",
                bezObrazku = o.optBoolean("bez_obrazku"),
                prostredi = o.optBoolean("prostredi"),
                rekvizit = o.optInt("rekvizit").coerceIn(0, SbMistoDeje.MAX_REKVIZIT),
            )
        }
    }.getOrNull()

    fun objednavka(
        napad: String, format: String, postavy: List<Postava>, profil: String = "",

        bezObrazku: Boolean = false,
        base64: (ByteArray) -> String,
    ): String =
        JSONObject()
            .also { if (bezObrazku) it.put("bez_obrazku", true) }
            .put("napad", napad.trim())
            .put("profil", profil)
            .put("format", if (format == "9:16") "9:16" else "16:9")
            .put("zdroj", "appka")
            .put("postavy", JSONArray().apply {
                postavy.take(MAX_POSTAV).forEach { p ->
                    put(JSONObject().put("jmeno", p.jmeno.trim()).put("vzhled", p.vzhled.trim())
                        .put("fotky", JSONArray().apply { p.fotky.take(MAX_FOTEK).forEach { put(base64(it)) } }))
                }
            })
            .toString()

    fun vzhledBezZaporu(v: String): String =
        v.split(',').map { it.trim() }
            .filter { it.isNotEmpty() && !ZAPOR_VZHLEDU.containsMatchIn(it.lowercase()) }
            .joinToString(", ")

    private val ZAPOR_VZHLEDU = Regex("""^(?:a\s+|and\s+)?(?:bez|žádn\p{L}*|nemá|nenosí|without|no|not)(?![\p{L}\p{N}])""")

    fun cteniZDat(json: String): String? = runCatching {
        val o = JSONObject(json)
        val panely = o.getJSONArray("panely")
        if (panely.length() == 0) return@runCatching null
        val sloupcu = if (o.optString("format") == "9:16") 3 else 2
        val radku = (panely.length() + sloupcu - 1) / sloupcu
        fun cisty(s: String) = s.replace('|', '/').replace(Regex("\\s+"), " ").trim()
        val postavy = o.optJSONArray("postavy") ?: JSONArray()
        val vzhled = (0 until postavy.length()).mapNotNull { i ->
            val p = postavy.optJSONObject(i) ?: return@mapNotNull null
            val j = cisty(p.optString("jmeno")).replace(";", ",").replace("=", "-")
            val v = vzhledBezZaporu(cisty(p.optString("vzhled")).replace(";", ","))
            if (j.isBlank() || v.isBlank()) null else "$j = $v"
        }
        val hlava = buildString {
            append("TITLE: ").append(cisty(o.optString("nazev")).ifBlank { "none" })
            append(" | GRID: ${radku}x$sloupcu")
            if (vzhled.isNotEmpty()) append(" | LOOKS: ").append(vzhled.joinToString("; "))
            cisty(o.optString("kontinuita")).takeIf { it.isNotBlank() }?.let { append(" | CONTINUITY: ").append(it) }
        }
        val radky = (0 until panely.length()).map { i ->
            val p = panely.getJSONObject(i)
            val repl = p.optJSONArray("repliky") ?: JSONArray()
            val repliky = (0 until repl.length()).mapNotNull { k ->
                val r = repl.optJSONObject(k) ?: return@mapNotNull null
                val kdo = cisty(r.optString("mluvci"))
                val text = cisty(r.optString("text"))
                if (kdo.isBlank() || text.isBlank()) null else "$kdo: „$text“"
            }
            "PANEL ${p.optInt("cislo", i + 1)} | ${p.optInt("od")}-${p.optInt("do")} s | ${velikostZaberu(p.optString("obraz"))} | static | " +
                cisty(p.optString("dej")).ifBlank { cisty(p.optString("obraz")) } + " | " + repliky.joinToString("; ").ifBlank { "none" }
        }
        (listOf(hlava) + radky).joinToString("\n")
    }.getOrNull()

    fun porovnej(json: String, panely: List<SbPanel>): List<String> = runCatching {
        val j = JSONObject(json).getJSONArray("panely")
        val out = mutableListOf<String>()
        if (j.length() != panely.size) out += t("Plán má %d panelů, storyboard od Codexu %d.").format(panely.size, j.length())
        for (i in 0 until minOf(j.length(), panely.size)) {
            val o = j.getJSONObject(i)
            val p = panely[i]
            val r = o.optJSONArray("repliky") ?: JSONArray()
            val data = (0 until r.length()).map { k -> r.getJSONObject(k).let { it.optString("mluvci").trim() to it.optString("text").trim() } }
            val plan = SbFilmPrepis.repliky(p.repliky).map { it.first.trim() to it.second.trim() }
            if (data != plan) out += t("Panel %d: repliky nesedí na storyboard od Codexu.").format(i + 1)
            val podani = (0 until r.length()).joinToString(";") { r.getJSONObject(it).optString("podani").trim() }
            if (r.length() > 0 && podani != p.podani.trim()) out += t("Panel %d: podání nesedí na storyboard od Codexu.").format(i + 1)
        }
        out
    }.getOrElse { listOf(t("Data storyboardu od Codexu nejdou přečíst.")) }

    fun jmenaPostav(json: String): List<String> = runCatching {
        val o = JSONObject(json)
        val out = LinkedHashSet<String>()
        val p = o.optJSONArray("postavy") ?: JSONArray()
        for (i in 0 until p.length()) p.optJSONObject(i)?.optString("jmeno")?.trim()?.takeIf { it.isNotEmpty() }?.let { out += it }
        val panely = o.optJSONArray("panely") ?: JSONArray()
        for (i in 0 until panely.length()) {
            val r = panely.optJSONObject(i)?.optJSONArray("repliky") ?: continue
            for (k in 0 until r.length()) r.optJSONObject(k)?.optString("mluvci")?.trim()?.takeIf { it.isNotEmpty() }?.let { out += it }
        }
        out.toList()
    }.getOrDefault(emptyList())

    fun velikostZaberu(obraz: String): String {
        val o = obraz.lowercase()
        return when {
            Regex("""(?<![\p{L}])(velk[ýé] detail|detail)""").containsMatchIn(o) && !o.contains("polodetail") -> "close-up"
            o.contains("polodetail") || o.contains("polocelek") -> "medium"
            o.contains("celek") -> "wide"
            else -> "medium"
        }
    }

    fun format(pomer: LongMmPomer): String = if (pomer == LongMmPomer.NAVYSKU) "9:16" else "16:9"

    const val VIDET_HOTOVYCH = 2

    fun rozdelPolicku(seznam: List<Polozka>): Pair<List<Polozka>, List<Polozka>> {
        val serazene = seznam.sortedByDescending { it.vytvoreno }
        val bezi = serazene.filter { it.stav.bezi }
        val ostatni = serazene.filterNot { it.stav.bezi }
        return (bezi + ostatni.take(VIDET_HOTOVYCH)) to ostatni.drop(VIDET_HOTOVYCH)
    }

    fun poOdeslaniOpravy(seznam: List<Polozka>?, id: String, ted: Long): List<Polozka>? =
        seznam?.map { if (it.id == id) it.copy(stav = Stav.CEKA, zprava = "", vytvoreno = ted) else it }

    fun stavText(p: Polozka, ted: Long): String = when (p.stav) {
        Stav.HOTOVO -> buildString {

            append(p.zprava.trim().takeIf { it.isNotEmpty() && it != "Hotovo" }?.let { t(it) } ?: t("Hotovo"))
            if (p.panelu > 0) append(" · ").append(t("%d panelů").format(p.panelu))
            if (p.sekund > 0) append(" · ").append("${p.sekund} s")
        }
        Stav.CHYBA -> p.zprava.trim().ifBlank { "Chyba" }.let { t(it) }
        else -> {
            val min = ((ted - p.vytvoreno) / 60_000L).coerceAtLeast(0)
            when (p.stav) {
                Stav.CEKA -> t("Čeká ve frontě")

                Stav.KONTROLA -> if (p.bezObrazku) t("Kontrola scénáře") else t("Kontrola storyboardu")

                else -> if (p.bezObrazku) t("Codex píše scénář a kreslí prostředí") else t("Codex kreslí panely")
            } + " · " + t("%d min").format(min)
        }
    }
}
