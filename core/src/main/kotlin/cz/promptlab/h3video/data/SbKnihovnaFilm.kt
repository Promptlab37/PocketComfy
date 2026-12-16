package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class FotkaVeFilmu(val soubor: File, val role: RoleFotky)

data class PouzitiPostavy(

    val jmeno: String,
    val postavaId: String,
    val variantaId: String,
    val verze: Int,

    val otisk: String,

    val fotky: List<FotkaVeFilmu>,

    val vzhled: String,

    val vzhledEn: String = "",

    val hlas: String? = null,

    val jenTvar: Boolean = false,

    val dalsiJmena: List<String> = emptyList(),

    val nazevVarianty: String = "",

    val stitek: String = "",
) {
    val vsechnaJmena: List<String> get() = listOf(jmeno) + dalsiJmena
    fun je(kdo: String): Boolean = vsechnaJmena.any { it.equals(kdo.trim(), ignoreCase = true) }
}

data class FotkaFilmu(val soubor: File, val jmeno: String?, val role: RoleFotky?, val jenTvar: Boolean)

object SbKnihovnaFilm {

    const val MAX_FOTEK = 6

    fun doJson(p: PouzitiPostavy): JSONObject = JSONObject()
        .put("jmeno", p.jmeno).put("postavaId", p.postavaId).put("variantaId", p.variantaId)
        .put("verze", p.verze).put("otisk", p.otisk)
        .put("fotky", JSONArray().also { a -> p.fotky.forEach { a.put(JSONObject().put("soubor", it.soubor.absolutePath).put("role", it.role.kod)) } })
        .put("vzhled", p.vzhled).put("vzhledEn", p.vzhledEn)
        .apply { p.hlas?.let { put("hlas", it) } }
        .put("jenTvar", p.jenTvar)
        .put("dalsiJmena", JSONArray(p.dalsiJmena))
        .put("nazevVarianty", p.nazevVarianty).put("stitek", p.stitek)

    fun zJson(j: JSONObject): PouzitiPostavy? = runCatching {
        PouzitiPostavy(
            jmeno = j.getString("jmeno"),
            postavaId = j.getString("postavaId"),
            variantaId = j.optString("variantaId", PostavaKnihovny.VYCHOZI_VARIANTA),
            verze = j.optInt("verze", 1),
            otisk = j.optString("otisk"),
            fotky = (0 until (j.optJSONArray("fotky")?.length() ?: 0)).mapNotNull { i ->
                j.getJSONArray("fotky").optJSONObject(i)?.let { f ->
                    File(f.optString("soubor").ifBlank { return@let null }).takeIf { it.isFile }
                        ?.let { FotkaVeFilmu(it, RoleFotky.zKodu(f.optString("role"))) }
                }
            },
            vzhled = j.optString("vzhled"),
            vzhledEn = j.optString("vzhledEn"),
            hlas = j.optString("hlas").takeIf { it.isNotBlank() },
            jenTvar = j.optBoolean("jenTvar"),
            dalsiJmena = (0 until (j.optJSONArray("dalsiJmena")?.length() ?: 0)).map { j.getJSONArray("dalsiJmena").optString(it) }
                .filter { it.isNotBlank() },
            nazevVarianty = j.optString("nazevVarianty"),
            stitek = j.optString("stitek"),
        )
    }.getOrNull()?.takeIf { it.fotky.isNotEmpty() || it.hlas != null || it.vzhled.isNotBlank() }

    fun seznamDoJson(l: List<PouzitiPostavy>): JSONArray = JSONArray().also { a -> l.forEach { a.put(doJson(it)) } }
    fun seznamZJson(a: JSONArray?): List<PouzitiPostavy> =
        (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it)?.let(::zJson) }.distinctBy { it.postavaId }

    fun snimek(
        p: PostavaKnihovny, varianta: String?, jmeno: String,
        soubor: (FotkaPostavy) -> File?, kopie: (File) -> File, hlas: String?,
        jenTvar: Boolean = false, dalsiJmena: List<String> = emptyList(),
    ): PouzitiPostavy {
        val v = p.varianta(varianta)
        val poradi = p.tvare() + listOfNotNull(p.cela()) + p.obleceni(v.id)
        val cesky = KnihovnaPostav.vzhledVeVariante(p, v.id)
        return PouzitiPostavy(
            jmeno = jmeno, postavaId = p.id, variantaId = v.id, verze = p.verze,
            otisk = KnihovnaPostav.otisk(p, v.id),
            fotky = poradi.mapNotNull { f -> soubor(f)?.takeIf { it.isFile }?.let { FotkaVeFilmu(kopie(it), f.role) } },
            vzhled = cesky,
            vzhledEn = KnihovnaPostav.anglicky(p, cesky).orEmpty(),
            hlas = hlas, jenTvar = jenTvar, dalsiJmena = dalsiJmena,
            nazevVarianty = v.nazev, stitek = p.stitek,
        )
    }

    fun zastaraly(u: PouzitiPostavy, knihovna: List<PostavaKnihovny>): Boolean =
        knihovna.firstOrNull { it.id == u.postavaId }?.let { KnihovnaPostav.otisk(it, u.variantaId) != u.otisk } ?: false

    fun poradi(s: SbFilmScene): List<PouzitiPostavy> {
        if (s.postavyKnihovny.isEmpty()) return emptyList()
        val id = SbFilmPrepis.idMluvcich(s.panely)
        fun cislo(u: PouzitiPostavy): Int = u.vsechnaJmena.mapNotNull { j ->
            id.entries.firstOrNull { it.key.equals(j, ignoreCase = true) }?.value?.drop(1)?.toIntOrNull()
        }.minOrNull() ?: Int.MAX_VALUE
        return s.postavyKnihovny.withIndex().sortedWith(compareBy({ cislo(it.value) }, { it.index })).map { it.value }
    }

    fun rozpocet(postavy: List<PouzitiPostavy>, volno: Int): List<List<FotkaVeFilmu>> {
        val vybrane = postavy.map { mutableSetOf<Int>() }
        var zbyva = volno.coerceAtLeast(0)
        fun kolo(vyber: (PouzitiPostavy) -> List<Int>) {
            postavy.forEachIndexed { i, u ->
                if (u.jenTvar && vyber != KOLA.first()) return@forEachIndexed
                vyber(u).firstOrNull { it !in vybrane[i] }?.let { if (zbyva > 0) { vybrane[i] += it; zbyva-- } }
            }
        }
        KOLA.forEach { kolo(it) }
        return postavy.mapIndexed { i, u -> u.fotky.filterIndexed { k, _ -> k in vybrane[i] } }
    }

    private fun indexy(u: PouzitiPostavy, role: RoleFotky) = u.fotky.withIndex().filter { it.value.role == role }.map { it.index }
    private val KOLA: List<(PouzitiPostavy) -> List<Int>> = listOf(
        { u -> indexy(u, RoleFotky.TVAR).take(1) },
        { u -> indexy(u, RoleFotky.OBLECENI).take(1) },
        { u -> indexy(u, RoleFotky.CELA).take(1) },
        { u -> indexy(u, RoleFotky.TVAR).drop(1).take(1) },
        { u -> indexy(u, RoleFotky.TVAR).drop(2).take(1) },
        { u -> indexy(u, RoleFotky.OBLECENI).drop(1).take(1) },
    )

    fun aktivni(s: SbFilmScene): List<PouzitiPostavy> {
        if (!s.sKnihovnou) return emptyList()
        val rucne = s.jmenaFotek.values.map { it.trim().lowercase() }.toSet()
        return poradi(s).filter { u -> u.vsechnaJmena.none { it.trim().lowercase() in rucne } }
    }

    fun fotky(s: SbFilmScene): List<FotkaFilmu> {
        val rucni = s.postavy.map { FotkaFilmu(it.soubor, s.jmenoFotky(it.soubor), null, it.soubor.absolutePath in s.jenTvar) }
        val akt = aktivni(s)
        if (akt.isEmpty()) return rucni
        val vybrane = rozpocet(akt, MAX_FOTEK - rucni.size)
        return rucni + akt.zip(vybrane).flatMap { (u, f) -> f.map { FotkaFilmu(it.soubor, u.jmeno, it.role, u.jenTvar) } }
    }

    data class Skupina(val jmeno: String, val obrazky: List<Pair<Int, RoleFotky>>, val jenTvar: Boolean, val vzhled: String)

    fun skupiny(s: SbFilmScene): List<Skupina> {
        val akt = aktivni(s)
        if (akt.isEmpty()) return emptyList()
        val prvni = if (s.seStoryboardem) 2 else 1
        val f = fotky(s)
        return akt.mapNotNull { u ->
            val obr = f.withIndex().filter { it.value.role != null && it.value.jmeno == u.jmeno }.map { (prvni + it.index) to it.value.role!! }
            if (obr.isEmpty()) null else Skupina(u.jmeno, obr, u.jenTvar, vzhledProZadani(u))
        }
    }

    fun vzhledProZadani(u: PouzitiPostavy): String = u.vzhledEn.ifBlank { u.vzhled }.trim().trimEnd('.')

    fun vzhled(s: SbFilmScene): Map<String, String> {
        val akt = aktivni(s).filter { !it.jenTvar }
        if (akt.isEmpty()) return s.vzhled
        val pryc = akt.flatMap { it.vsechnaJmena }.map { it.lowercase() }.toSet()
        return s.vzhled.filterKeys { it.lowercase() !in pryc } +
            akt.mapNotNull { u -> vzhledProZadani(u).takeIf { it.isNotBlank() }?.let { u.jmeno to it } }
    }

    fun sparuj(
        s: SbFilmScene, knihovna: List<PostavaKnihovny>,
        snimek: (PostavaKnihovny, String, List<String>) -> PouzitiPostavy,
    ): SbFilmScene {
        if (!s.sKnihovnou || s.panely.isEmpty() && s.zdroj != SbZdroj.SCENAR) return s
        val jmena = jmenaPostav(s).filter { KnihovnaPostav.lzeParovat(it) }
        val jmenaN = jmena.map { it.lowercase() }.toSet()

        val zustava = if (jmena.isEmpty()) s.postavyKnihovny else s.postavyKnihovny.filter { u -> u.vsechnaJmena.any { it.lowercase() in jmenaN } }
        val obsazene = zustava.flatMap { it.vsechnaJmena }.map { it.lowercase() }.toMutableSet()
        val rucne = s.jmenaFotek.values.map { it.trim().lowercase() }.toSet()
        val odmitnute = s.knihovnaOdmitnute.map { KnihovnaPostav.norm(it) }.toSet()
        val nove = mutableListOf<PouzitiPostavy>()
        val podleId = LinkedHashMap<String, MutableList<String>>()
        jmena.forEach { jm ->
            if (jm.lowercase() in obsazene || jm.trim().lowercase() in rucne || KnihovnaPostav.norm(jm) in odmitnute) return@forEach
            val p = KnihovnaPostav.sparuj(jm, knihovna) ?: return@forEach
            if (zustava.any { it.postavaId == p.id }) return@forEach
            podleId.getOrPut(p.id) { mutableListOf() } += jm
        }
        podleId.forEach { (pid, jm) ->
            val p = knihovna.first { it.id == pid }

            val mluvci = SbFilmPrepis.idMluvcich(s.panely).keys
            val hlavni = jm.firstOrNull { j -> mluvci.any { it.equals(j, ignoreCase = true) } } ?: jm.first()
            nove += snimek(p, hlavni, jm.filter { it != hlavni })
        }
        val vysledek = zustava + nove
        return if (vysledek == s.postavyKnihovny) s else s.copy(postavyKnihovny = vysledek)
    }

    fun poOdebraniHlasu(s: SbFilmScene, kdo: String, odebrano: Boolean): Set<String> {
        val bez = s.hlasKnihovnyOdmitnut.filterNot { it.equals(kdo.trim(), ignoreCase = true) }.toSet()
        if (!odebrano) return bez
        val ted = s.hlasyMluvcich.entries.firstOrNull { it.key.equals(kdo.trim(), ignoreCase = true) }?.value
        return if (SbDialogy.knihovnaHlasu(ted) != null) bez + kdo.trim() else bez
    }

    fun sHlasy(s: SbFilmScene): SbFilmScene {
        val akt = poradi(s)
        val mluvci = SbDialogy.mluvci(s).map { it.first }
        val nove = LinkedHashMap(s.hlasyMluvcich)

        s.hlasyMluvcich.forEach { (kdo, kod) ->
            val pid = SbDialogy.knihovnaHlasu(kod) ?: return@forEach
            val u = akt.firstOrNull { it.postavaId == pid && it.je(kdo) }
            if (u?.hlas == null) nove.remove(kdo)
        }

        val odmitnut = s.hlasKnihovnyOdmitnut.map { it.trim().lowercase() }.toSet()
        mluvci.forEach { kdo ->
            if (kdo.trim().lowercase() in odmitnut) return@forEach
            val u = akt.firstOrNull { it.je(kdo) } ?: return@forEach
            val hlas = u.hlas?.let(SbDialogy::dekoduj) ?: return@forEach
            val klic = nove.keys.firstOrNull { it.equals(kdo, ignoreCase = true) }
            val ted = klic?.let { nove[it] }

            if (ted != null && !SbDialogy.jeAutoKod(ted) && SbDialogy.knihovnaHlasu(ted) == null) return@forEach
            val kod = SbDialogy.zakoduj(hlas, knihovna = u.postavaId)
            if (ted != kod) { klic?.let { nove.remove(it) }; nove[kdo] = kod }
        }
        return if (nove == s.hlasyMluvcich) s else s.copy(hlasyMluvcich = nove)
    }

    private val RADEK = Regex("""(?m)^[ \t]*<Subject\s*(\d+)>[^\n]*""")
    private val OBR_RADEK = Regex("""(?m)^[ \t]*<Picture\s*(\d+)>[^\n]*\n?""")
    private val ZNACKA = Regex("""<Subject\s*(\d+)>""")

    private fun pole(text: String, nazev: String): IntRange? {
        val i = text.indexOf("$nazev:")
        if (i < 0) return null
        val konec = SbKontrolaPromptu.POLE.map { text.indexOf("$it:", i + nazev.length) }.filter { it > i }.minOrNull() ?: text.length
        return i until konec
    }

    private fun vycet(x: List<String>) = if (x.size <= 1) x.joinToString() else x.dropLast(1).joinToString(", ") + " and " + x.last()

    fun puvod(g: Skupina): String {
        fun obr(r: RoleFotky) = g.obrazky.filter { it.second == r }.map { "<Picture ${it.first}>" }
        val casti = listOfNotNull(
            obr(RoleFotky.TVAR).takeIf { it.isNotEmpty() }?.let { "whose face and hair come from ${vycet(it)}" },
            obr(RoleFotky.CELA).takeIf { it.isNotEmpty() }?.let { "whose body and build come from ${vycet(it)}" },
            obr(RoleFotky.OBLECENI).takeIf { it.isNotEmpty() }?.let { "whose outfit comes from ${vycet(it)}" },
        )
        return if (casti.size <= 1) casti.joinToString() else casti.dropLast(1).joinToString(", ") + " and " + casti.last()
    }

    private fun zachovano(g: Skupina): String {
        fun obr(r: RoleFotky) = g.obrazky.filter { it.second == r }.map { "<Picture ${it.first}>" }
        val casti = listOfNotNull(
            obr(RoleFotky.TVAR).takeIf { it.isNotEmpty() }?.let { "the face and hair of ${vycet(it)}" },
            obr(RoleFotky.CELA).takeIf { it.isNotEmpty() }?.let { "the body and build of ${vycet(it)}" },
            obr(RoleFotky.OBLECENI).takeIf { it.isNotEmpty() }?.let { "the outfit of ${vycet(it)}" },
        )
        return vycet(casti)
    }

    fun oprav(text: String, skupiny: List<Skupina>, id: Map<String, String>): Pair<String, List<String>> {
        if (skupiny.isEmpty()) return text to emptyList()
        var out = text
        val chybi = mutableListOf<String>()
        val vsechnyObr = skupiny.flatMap { it.obrazky.map { o -> o.first } }.toSet()
        skupiny.filter { !it.jenTvar }.forEach { g ->
            val mojeObr = g.obrazky.map { it.first }.toSet()
            val k = SbDefinicePostav.subjektPostavy(out, g.jmeno) ?: run {

                val r = pole(out, "subject_definitions") ?: return@run null
                RADEK.findAll(out.substring(r.first, r.last + 1)).filter { m ->
                    Regex("""<Picture\s*(\d+)>""").findAll(m.value).any { it.groupValues[1].toInt() in mojeObr } &&
                        skupiny.none { o -> o !== g && Regex("""(?i)(?<![\p{L}])${Regex.escape(o.jmeno)}(?![\p{L}])""").containsMatchIn(m.value) }
                }.map { ZNACKA.find(it.value)!!.groupValues[1].toInt() }.distinct().toList().singleOrNull()
            } ?: run {

                val sx = id.entries.firstOrNull { it.key.equals(g.jmeno, ignoreCase = true) }?.value ?: return@run null
                Regex("""<Subject\s*(\d+)>\s*\(${Regex.escape(sx)}\)""").findAll(out).map { it.groupValues[1].toInt() }.distinct().toList().singleOrNull()
                    ?.takeIf { k -> skupiny.none { o -> o !== g && SbDefinicePostav.subjektPostavy(out, o.jmeno) == k } }
            } ?: run {

                doplnRadek(out, g.jmeno)?.let { (t2, k2) -> out = t2; k2 }
            }
            if (k == null) { chybi += g.jmeno; return@forEach }

            if (!vZaberech(out, k)) return@forEach
            val sk =id.entries.firstOrNull { it.key.equals(g.jmeno, ignoreCase = true) }?.value?.let { " ($it)" }.orEmpty()
            val r = pole(out, "subject_definitions") ?: return@forEach
            val blok = out.substring(r.first, r.last + 1)
            val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k } ?: return@forEach
            val odsazeni = radek.value.takeWhile { it == ' ' || it == '\t' }
            val vzhled = g.vzhled.takeIf { it.isNotBlank() && KnihovnaPostav.jeAnglicky(it) }
                ?: zbytek(radek.value, g.jmeno).takeIf { it.isNotBlank() }
            val novy = "$odsazeni<Subject $k> is ${g.jmeno}$sk, ${puvod(g)}" + (vzhled?.let { "; $it" } ?: "") + "."
            out = out.substring(0, r.first) + blok.replaceRange(radek.range, novy) + out.substring(r.last + 1)
            out = retence(out, k, g)
        }

        listOf("subject_definitions", "retention_analysis").forEach { nazev ->
            val r = pole(out, nazev) ?: return@forEach
            val blok = out.substring(r.first, r.last + 1)
            val novy = OBR_RADEK.replace(blok) { m -> if (m.groupValues[1].toInt() in vsechnyObr && skupiny.any { g -> !g.jenTvar && g.obrazky.any { it.first == m.groupValues[1].toInt() } }) "" else m.value }
            if (novy != blok) out = out.substring(0, r.first) + novy + out.substring(r.last + 1)
        }
        return out to chybi
    }

    private fun zbytek(radek: String, jmeno: String): String {
        val bezHlavy = radek.trim().replaceFirst(ZNACKA, "").trim().removePrefix("is").trim()

        val kusy = bezHlavy.trimEnd('.').split(Regex("""(?<=[.!?])\s+""")).flatMap { veta ->
            veta.trimEnd('.').split(Regex(""",(?![^(]*\))|;""")).map { k ->
                if (k.contains("<Picture") && k.contains(':')) k.substringAfterLast(':') else k
            }
        }
        return kusy.drop(1).map { it.trim() }.filter { k ->
            k.isNotBlank() && !k.contains("<Picture") && !k.contains(jmeno, ignoreCase = true)
        }.joinToString(", ").removePrefix("with ").trim()
    }

    private fun zabery(text: String): IntRange? {
        val i = text.indexOf("detailed_description:")
        if (i < 0) return null
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, i) }.filter { it > i }.minOrNull() ?: text.length
        return i until konec
    }

    private fun jmenoVzor(jmeno: String) =
        Regex("""(?<![\p{L}\p{N}<])${Regex.escape(jmeno.trim())}(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)

    private val CITACE = Regex("""<d>.*?</d>|"[^"\n]*"|„[^“\n]*“""")

    fun jmenoVZaberech(text: String, jmeno: String): Boolean {
        val z = zabery(text) ?: return false
        return jmenoVzor(jmeno).containsMatchIn(CITACE.replace(text.substring(z.first, z.last + 1), " "))
    }

    fun doplnRadek(text: String, jmeno: String): Pair<String, Int>? {
        if (jmeno.isBlank() || !jmenoVZaberech(text, jmeno)) return null
        val r = pole(text, "subject_definitions") ?: return null
        val z = zabery(text) ?: return null
        val k = (ZNACKA.findAll(text).map { it.groupValues[1].toInt() }.maxOrNull() ?: 0) + 1

        val zab = text.substring(z.first, z.last + 1)
        val vzor = jmenoVzor(jmeno)
        val sb = StringBuilder()
        var od = 0
        CITACE.findAll(zab).forEach { c ->
            sb.append(vzor.replace(zab.substring(od, c.range.first), "<Subject $k>")).append(c.value)
            od = c.range.last + 1
        }
        sb.append(vzor.replace(zab.substring(od), "<Subject $k>"))
        var out = text.substring(0, z.first) + sb + text.substring(z.last + 1)

        val r2 = if (z.first > r.first) r else pole(out, "subject_definitions") ?: return null
        val blok = out.substring(r2.first, r2.last + 1)
        val posledni = RADEK.findAll(blok).lastOrNull()
        val odsazeni = posledni?.value?.takeWhile { it == ' ' || it == '\t' }.orEmpty()
        val novy = "$odsazeni<Subject $k> is ${jmeno.trim()}."
        val novyBlok = if (posledni != null) blok.substring(0, posledni.range.last + 1) + "\n" + novy + blok.substring(posledni.range.last + 1)
        else blok.replaceFirst("subject_definitions:", "subject_definitions:\n$novy")
        out = out.substring(0, r2.first) + novyBlok + out.substring(r2.last + 1)
        return out to k
    }

    fun vZaberech(text: String, k: Int): Boolean {
        val i = text.indexOf("detailed_description:")
        if (i < 0) return true
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, i) }.filter { it > i }.minOrNull() ?: text.length
        return Regex("""<Subject\s*$k>""").containsMatchIn(text.substring(i, konec))
    }

    private fun retence(text: String, k: Int, g: Skupina): String {
        val r = pole(text, "retention_analysis") ?: return text
        val blok = text.substring(r.first, r.last + 1)
        val radek = RADEK.findAll(blok).firstOrNull { ZNACKA.find(it.value)!!.groupValues[1].toInt() == k }
        val zabery = radek?.value?.let { Regex("""\(appears in [^)]*\)""").find(it)?.value }
            ?: Regex("""\[Shot\s*(\d+)]""").findAll(text.substring(text.indexOf("detailed_description:").coerceAtLeast(0)))
                .map { it.groupValues[1].toInt() }.distinct().sorted().toList()
                .let { z -> if (z.isEmpty()) "(appears in every shot)" else "(appears in ${z.joinToString(", ") { "[Shot $it]" }})" }
        val odsazeni = radek?.value?.takeWhile { it == ' ' || it == '\t' }.orEmpty()
        val novy = "$odsazeni<Subject $k> $zabery: fully_preserved - ${zachovano(g)} stay identical in every shot."
        val novyBlok = if (radek != null) blok.replaceRange(radek.range, novy) else {
            val hlava = "retention_analysis:"
            blok.replaceFirst(hlava, "$hlava\n$novy").replace("$novy\n\n", "$novy\n")
        }
        return text.substring(0, r.first) + novyBlok + text.substring(r.last + 1)
    }
}
