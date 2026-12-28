package cz.promptlab.h3video.asistent

import cz.promptlab.h3video.data.Jazyk
import cz.promptlab.h3video.data.t
import org.json.JSONArray
import org.json.JSONObject

data class AsSoubor(
    val soubor: String, val podslozka: String, val typ: String, val druh: String,

    val delkaS: Double? = null,
) {

    val delka: String get() = delkaS?.takeIf { it > 0 }?.let { s ->
        val cele = Math.round(s).toInt().coerceAtLeast(1)
        "%d:%02d".format(cele / 60, cele % 60)
    }.orEmpty()

    val cesta: String get() = if (podslozka.isBlank()) soubor else "$podslozka/$soubor"
    val jeObrazek: Boolean get() = druh == "obrazek" || druh == "image"
    val jeVideo: Boolean get() = druh == "video"
    val jeZvuk: Boolean get() = druh == "zvuk" || druh == "audio"
}

data class AsKrok(
    val id: String,
    val typ: String = "uloha",
    val karta: String = "",

    val nazev: String = "",

    val popis: String = "",

    val prubeh: String = "",

    val odhadS: Int? = null,

    val stav: String = "ceka",
    val postup: Float? = null,
    val poznamka: String = "",
    val zbyvaS: Int? = null,
    val vysledky: List<AsSoubor> = emptyList(),
    val text: String = "",
    val chyba: String = "",

    val zacatek: Double? = null,
)

data class AsZvolil(val co: String, val hodnota: String, val proc: String)

data class AsOtazka(val otazka: String, val moznosti: List<String>, val doporucena: String)

data class AsZaznam(val cas: Double, val kdo: String, val text: String, val detail: String = "")

data class AsChyba(val text: String, val kod: String, val opakovat: Boolean, val akce: String = "", val karta: String = "")

data class AsKontrola(val sedi: Boolean, val text: String)

data class AsVstup(val krok: String, val druh: String, val soubor: String, val pocet: Int, val mrizka: String, val otazka: String) {
    val sloupcu: Int get() = mrizka.substringBefore('x').toIntOrNull()?.coerceIn(1, 6) ?: 3
    val radku: Int get() = mrizka.substringAfter('x', "").toIntOrNull()?.coerceIn(1, 6) ?: 3
}

data class AsPrilohaZakazky(val soubor: String, val druh: String, val role: String)

data class AsZakazka(
    val id: String,
    val text: String = "",

    val stav: String = "PLANUJE",

    val kdo: String = "claude",
    val stavText: String = "",
    val verze: Int = 0,
    val shrnuti: String = "",
    val zvolil: List<AsZvolil> = emptyList(),
    val kroky: List<AsKrok> = emptyList(),
    val odhadS: Int? = null,

    val duvod: String = "",
    val otazky: List<AsOtazka> = emptyList(),

    val kPotvrzeni: Int = 0,
    val zaznam: List<AsZaznam> = emptyList(),
    val vysledek: List<AsSoubor> = emptyList(),
    val vysledekText: String = "",
    val kontrola: AsKontrola? = null,
    val chyba: AsChyba? = null,

    val udalosti: Int = 0,

    val konec: Boolean = false,
    val zalozeno: Double = 0.0,

    val otazkyVerze: Int = 0,

    val vstup: AsVstup? = null,

    val volani: Int = 0,
    val stropVolani: Int = 0,

    val vysledekKoncept: String = "",
    val prilohy: List<AsPrilohaZakazky> = emptyList(),
) {
    val hotova: Boolean get() = stav == "HOTOVO"

    val krokDoKarty: AsKrok? get() = kroky.lastOrNull { it.karta.isNotBlank() && it.typ in setOf("uloha", "koncept") }
    val bezi: Boolean get() = stav in ZIVE

    val aktualni: AsKrok? get() = kroky.firstOrNull { it.stav == "bezi" } ?: kroky.firstOrNull { it.stav == "ceka" }
    val hotovychKroku: Int get() = kroky.count { it.stav == "hotovo" }

    val postup: Float get() {
        if (kroky.isEmpty()) return 0f
        val zname = kroky.mapNotNull { it.odhadS?.takeIf { s -> s > 0 } }
        val prumer = if (zname.isEmpty()) 1f else zname.sum().toFloat() / zname.size
        var hotovo = 0f
        var celkem = 0f
        for (k in kroky) {
            val vaha = k.odhadS?.takeIf { it > 0 }?.toFloat() ?: prumer
            celkem += vaha
            hotovo += when (k.stav) {
                "hotovo" -> vaha
                "bezi" -> vaha * (k.postup ?: 0f).coerceIn(0f, 1f)
                else -> 0f
            }
        }
        return if (celkem <= 0f) 0f else (hotovo / celkem).coerceIn(0f, 1f)
    }

    fun prijmi(u: JSONObject): AsZakazka {

        if (u.optString("typ") == "znovu") return AsZakazka(id = id, text = text, zalozeno = zalozeno, prilohy = prilohy)
        val n = u.optInt("n", udalosti)
        if (n < udalosti) return this
        val z = copy(udalosti = n + 1)
        return when (u.optString("typ")) {
            "stav" -> z.copy(
                stav = u.optString("stav", stav), kdo = u.optString("kdo", kdo), stavText = veta(u, "text"),

                konec = false,
                chyba = if (u.optString("stav") in ZIVE) null else z.chyba,
                kPotvrzeni = if (u.optString("stav") == "CEKA_SCHVALENI") z.kPotvrzeni else 0,
                otazky = if (u.optString("stav") == "OTAZKA") z.otazky else emptyList(),
                vstup = if (u.optString("stav") == "CEKA_NA_VSTUP") z.vstup else null,
            )
            "vstup" -> z.copy(vstup = AsVstup(
                krok = u.optString("krok"), druh = u.optString("druh"), soubor = text(u, "soubor"),
                pocet = u.optInt("pocet", 1), mrizka = text(u, "mrizka"), otazka = text(u, "otazka"),
            ))
            "spotreba" -> z.copy(volani = u.optInt("volani", volani), stropVolani = u.optInt("strop", stropVolani))
            "plan" -> z.copy(
                verze = u.optInt("verze", verze), shrnuti = u.optString("shrnuti"), duvod = veta(u, "duvod"),
                odhadS = if (u.isNull("odhad_s")) null else u.optInt("odhad_s"),
                zvolil = pole(u.optJSONArray("zvolil")) { AsZvolil(it.optString("co"), it.optString("hodnota"), it.optString("proc")) },
                kroky = pole(u.optJSONArray("kroky")) {
                    AsKrok(
                        id = it.optString("id"), typ = it.optString("typ", "uloha"), karta = text(it, "karta"),
                        nazev = text(it, "nazev"), popis = it.optString("popis"), prubeh = it.optString("prubeh"),
                        odhadS = if (it.isNull("odhad_s")) null else it.optInt("odhad_s"),
                    )
                },
            )
            "otazky" -> z.copy(otazkyVerze = u.optInt("verze", 0), otazky = pole(u.optJSONArray("otazky")) {
                AsOtazka(it.optString("otazka"), retezce(it.optJSONArray("moznosti")), it.optString("doporucena"))
            })
            "schvaleni" -> z.copy(kPotvrzeni = u.optInt("verze"), odhadS = if (u.isNull("odhad_s")) odhadS else u.optInt("odhad_s"))
            "krok" -> z.copy(kroky = kroky.map { k ->
                if (k.id != u.optString("id")) k else k.copy(
                    stav = u.optString("stav", k.stav),
                    postup = if (u.isNull("postup")) null else u.optDouble("postup").toFloat(),

                    poznamka = veta(u, "poznamka").replace(BEZ_ODHADU, "").trim(), chyba = veta(u, "chyba"), text = text(u, "text"),
                    zbyvaS = if (u.isNull("zbyva_s")) null else u.optInt("zbyva_s"),
                    zacatek = if (u.isNull("zacatek")) k.zacatek else u.optDouble("zacatek").takeIf { d -> !d.isNaN() && d > 0 },
                    vysledky = if (u.isNull("vysledky")) k.vysledky else soubory(u.optJSONArray("vysledky")),
                )
            })
            "zaznam" -> z.copy(zaznam = zaznam + AsZaznam(u.optDouble("cas", 0.0), u.optString("kdo"), veta(u, "text"), text(u, "detail")))
            "vysledek" -> z.copy(vysledek = soubory(u.optJSONArray("soubory")), vysledekText = text(u, "text"),
                vysledekKoncept = text(u, "koncept"))
            "kontrola" -> z.copy(kontrola = AsKontrola(u.optBoolean("sedi"), u.optString("text")))
            "chyba" -> z.copy(chyba = AsChyba(veta(u, "text"), u.optString("kod"), u.optBoolean("opakovat"), text(u, "akce"), text(u, "karta")))
            "konec" -> z.copy(konec = true)
            else -> z
        }
    }

    companion object {

        val ZIVE = setOf("ZALOZENA", "PLANUJE", "OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_GRAFIKU", "BEZI", "KONTROLA",
            "CEKA_NA_CLAUDA", "CEKA_NA_VSTUP")

        val CEKA_NA_TEBE = setOf("OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_VSTUP")

        private fun text(o: JSONObject, klic: String): String = if (o.isNull(klic)) "" else o.optString(klic)

        private val BEZ_ODHADU = Regex("""\s*·?\s*(zbývá asi [^·]*|about [^·]* left)""")

        fun veta(o: JSONObject, klic: String): String {
            val cesky = text(o, klic)
            return if (Jazyk.anglicky) text(o, klic + "_en").ifBlank { cesky } else cesky
        }

        private fun <T> pole(a: JSONArray?, f: (JSONObject) -> T): List<T> =
            if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(f) }

        private fun retezce(a: JSONArray?): List<String> =
            if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }

        fun soubory(a: JSONArray?): List<AsSoubor> = pole(a) {
            AsSoubor(it.optString("soubor"), text(it, "podslozka"), it.optString("typ", "output"), it.optString("druh"),
                it.optDouble("delka_s").takeIf { d -> !d.isNaN() && d > 0 })
        }.filter { it.soubor.isNotBlank() }

        fun zOdpovedi(j: JSONObject): AsZakazka {
            var z = AsZakazka(id = j.optString("id"), text = j.optString("text"), zalozeno = j.optDouble("zalozeno", 0.0),
                prilohy = pole(j.optJSONArray("prilohy_seznam")) { AsPrilohaZakazky(it.optString("soubor"), it.optString("druh"), text(it, "role")) })
            val u = j.optJSONArray("udalosti_seznam") ?: JSONArray()
            for (i in 0 until u.length()) u.optJSONObject(i)?.let { z = z.prijmi(it) }

            return if (z.stav !in ZIVE && !z.konec) z.copy(konec = true) else z
        }
    }
}

data class AsSouhrn(
    val id: String,
    val text: String,
    val stav: String,
    val shrnuti: String,
    val stavText: String,
    val zalozeno: Double,
    val zdroj: String,
    val vysledek: List<AsSoubor>,
    val kroku: Int,
    val hotovych: Int,
) {
    val ziva: Boolean get() = stav in AsZakazka.ZIVE

    companion object {

        fun doGalerie(seznam: List<AsSouhrn>): List<AsSouhrn> =
            seznam.filter { it.stav == "HOTOVO" && it.zdroj == "appka" && it.vysledek.isNotEmpty() }

        fun zJson(j: JSONObject): AsSouhrn = AsSouhrn(
            id = j.optString("id"), text = j.optString("text"), stav = j.optString("stav"),
            shrnuti = j.optString("shrnuti"), stavText = AsZakazka.veta(j, "stav_text"),
            zalozeno = j.optDouble("zalozeno", 0.0), zdroj = j.optString("zdroj"),
            vysledek = AsZakazka.soubory(j.optJSONObject("vysledek")?.optJSONArray("soubory")),
            kroku = j.optInt("kroku"), hotovych = j.optInt("hotovych"),
        )
    }
}

data class AsStav(

    val umi: Boolean,
    val claude: Boolean,
    val claudeDuvod: String,
    val mcp: Boolean,
    val hrajeSe: Boolean,

    val limit: Double?,
    val hranicePotvrzeniS: Int = 180,

    val cistic: Boolean = false,

    val krokyPripojeni: List<String> = emptyList(),

    val jdePripojit: Boolean = false,
) {
    companion object {
        fun zJson(j: JSONObject): AsStav {
            val c = j.optJSONObject("claude")
            val l = j.optJSONObject("limit")
            val kroky = c?.optJSONArray(if (Jazyk.anglicky) "kroky_en" else "kroky") ?: c?.optJSONArray("kroky")
            return AsStav(
                krokyPripojeni = (0 until (kroky?.length() ?: 0)).map { kroky!!.optString(it) }.filter { it.isNotBlank() },
                jdePripojit = c?.optBoolean("jde_pripojit") == true,
                umi = true,
                claude = c?.optBoolean("ok") == true,
                claudeDuvod = c?.let { AsZakazka.veta(it, "hlaska") }.orEmpty(),
                mcp = j.optBoolean("mcp", true), hrajeSe = j.optBoolean("hraje_se"),
                limit = l?.optDouble("vyuziti")?.takeIf { !it.isNaN() },
                hranicePotvrzeniS = j.optInt("hranice_potvrzeni_s", 180),
                cistic = j.optBoolean("cistic"),
            )
        }
    }
}

object AsOznameni {
    data class Zprava(val titulek: String, val text: String)

    fun poZmene(pred: AsZakazka?, po: AsZakazka): Zprava? {
        if (pred != null && pred.stav == po.stav) return null
        val oCem = po.shrnuti.ifBlank { po.text }.trim().take(160)
        return when (po.stav) {
            "HOTOVO" -> Zprava(t("Asistent má hotovo"), oCem)
            "CHYBA" -> Zprava(t("Asistentovi se to nepovedlo"), po.chyba?.text?.takeIf { it.isNotBlank() } ?: oCem)
            "OTAZKA" -> Zprava(t("Claude se potřebuje zeptat"), po.otazky.firstOrNull()?.otazka?.takeIf { it.isNotBlank() } ?: oCem)
            "CEKA_SCHVALENI" -> Zprava(t("Plán čeká na tvé potvrzení"), oCem)
            "CEKA_NA_VSTUP" -> Zprava(t("Asistent potřebuje tvůj vstup"), po.vstup?.otazka?.takeIf { it.isNotBlank() } ?: oCem)

            else -> null
        }
    }

    fun hlidat(z: AsZakazka?): Boolean = z != null && z.stav !in setOf("HOTOVO", "CHYBA", "ZRUSENO")
}

object AsRozhovor {
    private fun holy(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        .replace(Regex("[^a-z0-9 ]"), " ").replace(Regex(" +"), " ").trim()

    private val PORADI = listOf(
        listOf("prvni", "prvou", "jedna", "jednicka", "jednicku", "first", "one"),
        listOf("druha", "druhou", "druhy", "druhe", "dve", "dvojka", "dvojku", "second", "two"),
        listOf("treti", "tri", "trojka", "trojku", "third", "three"),
        listOf("ctvrta", "ctvrtou", "ctvrty", "ctvrte", "ctyri", "ctyrka", "ctyrku", "fourth", "four"),
    )
    private val JEDNO = listOf("je mi to jedno", "to je jedno", "jedno", "nevim", "rozhodni sam", "rozhodni", "vyber sam", "doporucenou",
        "doporucena", "doporucene", "you decide", "decide yourself", "i do not care", "i don t care", "recommended", "whatever")
    private val ANO = setOf("ano", "jo", "jasne", "ok", "okej", "dobre", "spust", "spustit", "odesli", "odeslat", "posli", "souhlasim",
        "muzes", "yes", "yeah", "yep", "sure", "send", "run", "start", "go")
    private val NE = setOf("ne", "nee", "nechci", "pockej", "stop", "zrus", "no", "nope", "wait", "cancel")

    fun odpoved(o: AsOtazka, receno: String): String {
        val r = holy(receno)
        if (r.isEmpty()) return ""
        if (JEDNO.any { r == it || r.startsWith("$it ") || r.endsWith(" $it") }) return o.doporucena.ifBlank { o.moznosti.firstOrNull().orEmpty() }

        o.moznosti.sortedByDescending { it.length }.firstOrNull { m -> holy(m).let { h -> h.isNotEmpty() && (r == h || " $r ".contains(" $h ")) } }?.let { return it }
        val slova = r.split(' ')

        if (slova.size <= 3) PORADI.forEachIndexed { i, tvary -> if (i < o.moznosti.size && slova.any { it in tvary }) return o.moznosti[i] }

        o.moznosti.firstOrNull { m -> holy(m).split(' ').any { w -> w.length >= 4 && w in slova } }?.let { return it }
        return receno.trim()
    }

    fun jeAno(receno: String): Boolean = holy(receno).split(' ').let { s -> s.isNotEmpty() && s.first() in ANO && s.none { it in NE } }
    fun jeNe(receno: String): Boolean = holy(receno).split(' ').any { it in NE }

    fun oprava(receno: String, otazek: Int): Int? {
        val slova = holy(receno).split(' ')
        if (slova.none { it in setOf("oprav", "opravit", "zmen", "zmenit", "znovu", "change", "fix", "redo") }) return null
        PORADI.forEachIndexed { i, tvary -> if (i < otazek && slova.any { it in tvary }) return i }
        return if (otazek == 1) 0 else null
    }

    fun nahlas(o: AsOtazka, poradi: Int, celkem: Int): String {
        val uvod = if (celkem > 1) t("Otázka %d z %d.").format(poradi + 1, celkem) + " " else ""
        val moznosti = if (o.moznosti.isEmpty()) "" else " " + t("Možnosti:") + " " + o.moznosti.joinToString(", ") + "."
        return uvod + o.otazka + moznosti
    }

    fun planNahlas(z: AsZakazka): String {
        val kroku = z.kroky.size
        val co = z.shrnuti.ifBlank { z.text }.take(200)
        val kroky = when {
            kroku == 1 -> t("Plán má jeden krok.")
            else -> t("Plán má %d kroků.").format(kroku)
        }
        val doba = z.odhadS?.let { t("Zabere to %s.").format(AsTexty.doba(it)) } ?: t("Dobu předem odhadnout nejde.")
        return "$co. $kroky $doba " + t("Mám to spustit? Řekni ano, nebo ne.")
    }
}

object AsTexty {

    fun vetaOHlasu(id: String, jmeno: String): String =
        "Use the voice lib:$id from the voice library" + (if (jmeno.isBlank()) "" else " (its name: ${jmeno.take(80)})") +
            " for every spoken line that has no voice yet. Change nothing else."

    fun doba(s: Int): String = when {
        s < 90 -> t("asi %d s").format(((s + 5) / 10 * 10).coerceAtLeast(10))
        s < 3600 -> t("asi %d min").format((s + 30) / 60)
        else -> t("asi %d h %d min").format(s / 3600, (s % 3600) / 60)
    }

    fun kdoPracuje(z: AsZakazka): String = when (z.stav) {
        "PLANUJE" -> t("Claude sestavuje plán")
        "OTAZKA" -> t("Claude se potřebuje zeptat")
        "CEKA_SCHVALENI" -> t("Plán čeká na tvé potvrzení")
        "CEKA_NA_GRAFIKU" -> t("Čeká na grafiku, na počítači se hraje")
        "CEKA_NA_CLAUDA" -> t("Čeká, až Claude dokončí jinou zakázku")
        "CEKA_NA_VSTUP" -> when (z.vstup?.druh) {
            "maska" -> t("Čeká na tebe: označ místo na fotce")
            "policko" -> t("Čeká na tebe: vyber políčko")
            "snimek" -> t("Čeká na tebe: vyber snímek videa")
            "fotka" -> t("Čeká na tebe: přidej fotku")
            else -> t("Čeká na tvůj vstup")
        }
        "BEZI" -> t("Počítač pracuje")
        "KONTROLA" -> t("Claude kontroluje výsledek")
        "HOTOVO" -> t("Hotovo")
        "ZRUSENO" -> t("Zastaveno")
        "CHYBA" -> t("Nepovedlo se")
        else -> ""
    }

    fun stavKroku(k: AsKrok): String = when (k.stav) {
        "bezi" -> t("běží")
        "hotovo" -> t("hotovo")
        "chyba" -> t("chyba")
        "zruseno" -> t("zastaveno")
        else -> t("čeká")
    }
}
