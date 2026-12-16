package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class ScenarPrechod(private val titleCs: String) {

    STRIH("Střih"),

    PLYNULE("Napojit na latent");

    val title: String get() = t(titleCs)

    companion object {
        fun z(s: String?): ScenarPrechod = entries.firstOrNull { it.name == s } ?: STRIH
    }
}

enum class ScenarPoloha(private val titleCs: String, val en: String) {
    KDEKOLI("Kdekoli", ""),
    VLEVO("Vlevo", " on the left"),
    UPROSTRED("Uprostřed", " in the middle"),
    VPRAVO("Vpravo", " on the right");

    val title: String get() = t(titleCs)

    companion object {
        fun z(s: String?): ScenarPoloha = entries.firstOrNull { it.name == s } ?: KDEKOLI
    }
}

@Immutable
data class ScenarPostava(
    val key: Int,
    val jmeno: String = "",
    val image: File? = null,
    val thumb: Nahled? = null,
    val refmod: RefModPostava? = null,

    val popis: String = "",

    val hlas: VoiceSource? = null,

    val naFotce: Boolean = false,

    val zena: Boolean? = null,
    val poloha: ScenarPoloha = ScenarPoloha.KDEKOLI,
) {
    val maPodobu: Boolean get() = refmod != null || image != null || naFotce
    val nazev: String get() = jmeno.trim().ifEmpty { refmod?.stitek?.trim().orEmpty() }

    val popisNaFotce: String get() = when (zena) {
        true -> "the woman"
        false -> "the man"
        null -> "the person"
    } + poloha.en
}

@Immutable
data class ScenarMisto(
    val key: Int,
    val nazev: String = "",
    val image: File? = null,
    val thumb: Nahled? = null,
    val popis: String = "",
)

typealias ScenarReplika = Line

@Immutable
data class ScenarScena(
    val key: Int,

    val sObrazkem: Boolean = true,
    val obrazek: File? = null,
    val obrazekThumb: Nahled? = null,

    val popis: String = "",
    val sekundy: Double = 6.0,
    val postavy: List<Int> = emptyList(),
    val misto: Int? = null,
    val repliky: List<ScenarReplika> = emptyList(),

    val prechod: ScenarPrechod = ScenarPrechod.STRIH,

    val naMluvciho: Boolean = false,
) {

    val obrazekFilmu: File? get() = if (sObrazkem) obrazek else null
}

@Immutable
data class ObrazkovyScenar(
    val postavy: List<ScenarPostava> = emptyList(),
    val mista: List<ScenarMisto> = emptyList(),
    val sceny: List<ScenarScena> = listOf(ScenarScena(key = 1)),

    val preklady: Map<String, String> = emptyMap(),
) {
    fun postava(key: Int): ScenarPostava? = postavy.firstOrNull { it.key == key }
    fun misto(key: Int?): ScenarMisto? = key?.let { k -> mista.firstOrNull { it.key == k } }
    fun dalsiKlic(): Int = (postavy.map { it.key } + mista.map { it.key } + sceny.map { it.key } +
        sceny.flatMap { s -> s.repliky.map { it.key } }).maxOrNull()?.plus(1) ?: 1

    fun replika(key: Int): ScenarReplika? = sceny.firstNotNullOfOrNull { c -> c.repliky.firstOrNull { it.key == key } }

    fun maHlas(r: ScenarReplika): Boolean = postava(r.speakerKey)?.hlas != null || (r.spokenVoice == VLASTNI_ZVUK && r.audio != null)

    fun hlasPlati(r: ScenarReplika): Boolean {
        if (!r.voiceCurrent || r.spokenPodani != r.podani) return false
        val hlas = r.spokenVoice
        return hlas.isEmpty() || hlas == VLASTNI_ZVUK || hlas == postava(r.speakerKey)?.hlas?.klic
    }
}

object ScenarFilm {

    const val MAX_SCEN = 12
    const val MIN_SEKUND = 3.0
    const val VYCHOZI_SEKUND = 6.0

    fun maxSekund(k: Int): Double = if (k == 0) 362 / 24.0 else SbFilmPlan.MAX_USEK_S

    private const val SLOV_ZA_S = 2.3

    fun naMrizku(sekundy: Double, k: Int): Double {
        val s = sekundy.coerceIn(MIN_SEKUND, maxSekund(k))
        val bloky = Math.floor((s * 24.0 - 5.0) / 17.0 + 1e-9).toInt().coerceAtLeast(1)
        return Math.floor((bloky * 17 + 5) / 24.0 * 1000.0) / 1000.0
    }

    private fun zaokrouhli(s: Double) = Math.round(s * 1000.0) / 1000.0

    fun pouzitePostavy(s: ObrazkovyScenar): List<ScenarPostava> {
        val klice = s.sceny.flatMap { it.postavy + it.repliky.map { r -> r.speakerKey } }.toSet()
        return s.postavy.filter { it.key in klice && it.maPodobu }
    }

    fun pouzitaMista(s: ObrazkovyScenar): List<ScenarMisto> {
        val klice = s.sceny.mapNotNull { it.misto }.toSet()
        return s.mista.filter { it.key in klice && (it.image != null || it.popis.isNotBlank()) }
    }

    fun obrazky(s: ObrazkovyScenar): List<File> =

        (s.sceny.mapNotNull { it.obrazekFilmu } +
            pouzitePostavy(s).filter { it.refmod == null }.mapNotNull { it.image } +
            pouzitaMista(s).mapNotNull { it.image }).distinct()

    private fun cisloObrazku(s: ObrazkovyScenar, f: File?): Int? = f?.let { obrazky(s).indexOf(it).takeIf { i -> i >= 0 }?.plus(1) }

    fun fotkaPostavy(s: ObrazkovyScenar, p: ScenarPostava): File? =
        s.sceny.firstOrNull { c -> c.obrazekFilmu != null && (p.key in c.postavy || c.repliky.any { it.speakerKey == p.key }) }?.obrazekFilmu
            ?: s.sceny.firstNotNullOfOrNull { it.obrazekFilmu }

    fun znackaPostavy(s: ObrazkovyScenar, p: ScenarPostava): String {
        if (p.refmod == null && p.image == null && p.naFotce) return "<Picture ${cisloObrazku(s, fotkaPostavy(s, p))}>"
        if (p.refmod == null) return "<Picture ${cisloObrazku(s, p.image)}>"
        val sRefModem = pouzitePostavy(s).filter { it.refmod != null }
        var obrazek = obrazky(s).size
        var video = 0
        sRefModem.forEach { q ->
            val z = if (q.refmod!!.jeVideo) "<Video ${++video}>" else "<Picture ${++obrazek}>"
            if (q.key == p.key) return z
        }
        return ""
    }

    fun refMody(s: ObrazkovyScenar): Map<Int, RefModPostava> =
        pouzitePostavy(s).mapNotNull { it.refmod }.withIndex().associate { (i, r) -> i to r }

    private fun popisy(s: ObrazkovyScenar): List<String> =
        (s.sceny.map { it.popis } + pouzitePostavy(s).map { it.popis } + pouzitaMista(s).map { it.popis })
            .map { it.trim() }.filter { it.isNotEmpty() }

    fun kPrekladu(s: ObrazkovyScenar): List<String> =
        popisy(s).filter { it !in s.preklady && SbFilmPrepis.jazykReplik(listOf(it)) != "English" }.distinct()

    fun anglicky(s: ObrazkovyScenar, text: String): String = s.preklady[text.trim()]?.takeIf { it.isNotBlank() } ?: text.trim()

    data class Cas(val replika: ScenarReplika, val startS: Double, val delkaS: Double, val nahrana: Boolean)

    fun odhadRepliky(text: String): Double = Regex("""[\p{L}\p{N}']+""").findAll(text).count() / SLOV_ZA_S + 0.3

    fun casy(s: ObrazkovyScenar, k: Int): List<Cas> {
        val out = mutableListOf<Cas>()
        var t = 0.0
        var pred: Int? = null
        s.sceny[k].repliky.filter { it.text.isNotBlank() }.forEach { r ->
            val nahrana = s.maHlas(r) && s.hlasPlati(r) && r.audioSeconds > 0f
            val d = if (nahrana) r.audioSeconds.toDouble() else odhadRepliky(r.text)
            val start = t + when {
                pred == null -> if (k == 0) SbDialogy.NASTUP_CELEK_S else SbDialogy.NASTUP_S
                pred == r.speakerKey -> SbDialogy.MEZERA_STEJNY_S
                else -> SbDialogy.MEZERA_STRIDANI_S
            }
            out += Cas(r, zaokrouhli(start), d, nahrana)
            t = start + d
            pred = r.speakerKey
        }
        return out
    }

    fun potrebaS(s: ObrazkovyScenar, k: Int): Double {
        val posledni = casy(s, k).lastOrNull() ?: return 0.0
        val dozvuk = if (k == s.sceny.lastIndex) SbDialogy.DOZVUK_FILM_S + SbFilmPlan.REZERVA_KONCE_S else SbDialogy.DOZVUK_USEK_S
        return posledni.startS + posledni.delkaS + dozvuk
    }

    fun delka(s: ObrazkovyScenar, k: Int): Double {
        val nastavena = naMrizku(s.sceny[k].sekundy, k)
        val potreba = potrebaS(s, k)
        return if (potreba <= nastavena) nastavena else TalkFilm.naMrizku(potreba)
    }

    fun prodlouzena(s: ObrazkovyScenar, k: Int): Boolean = delka(s, k) > naMrizku(s.sceny[k].sekundy, k)

    fun scenySHlasem(s: ObrazkovyScenar): List<Int> = s.sceny.indices.filter { k -> casy(s, k).any { it.nahrana } }

    fun kNamluveni(s: ObrazkovyScenar): List<ScenarReplika> =
        s.sceny.flatMap { it.repliky }.filter { it.text.isNotBlank() && s.postava(it.speakerKey)?.hlas != null && !s.hlasPlati(it) }

    fun problem(s: ObrazkovyScenar): String? {
        if (s.sceny.isEmpty()) return t("Přidej aspoň jednu scénu.")
        if (s.sceny.size > MAX_SCEN) return t("Scénář má nejvýš %d scén.").format(MAX_SCEN)
        s.sceny.forEachIndexed { i, sc ->
            val n = i + 1
            if (sc.sObrazkem && sc.obrazek == null) return t("Scéna %d: vyber obrázek, nebo ji přepni na „Jen text“.").format(n)
            if (!sc.sObrazkem && sc.popis.isBlank()) return t("Scéna %d: napiš, co se v ní děje.").format(n)
            sc.repliky.filter { it.text.isNotBlank() }.firstOrNull { r -> s.postava(r.speakerKey)?.maPodobu != true }?.let {
                return t("Scéna %d: replika patří postavě bez fotky – vyber postavu s fotkou.").format(n)
            }
        }

        val zFotky = pouzitePostavy(s).filter { it.refmod == null && it.image == null && it.naFotce }
        if (zFotky.isNotEmpty() && s.sceny.none { it.obrazekFilmu != null })
            return t("Postavy z fotky potřebují obrázek – vyber ho ve scéně 1.")
        zFotky.groupBy { it.popisNaFotce }.values.firstOrNull { it.size > 1 }?.let { stejne ->
            return t("%s: na fotce je nejde rozlišit – u každé vyber, jestli je to muž, nebo žena, a kde stojí.")
                .format(stejne.joinToString(" a ") { it.nazev.ifEmpty { t("postava") } })
        }
        kNamluveni(s).firstOrNull()?.let {
            return if (it.audio == null) t("Nech repliky namluvit.") else t("Replika se změnila – nech ji namluvit znovu.")
        }
        s.sceny.indices.firstOrNull { delka(s, it) > maxSekund(it) + 1e-6 }?.let { i ->
            return t("Scéna %d: repliky zaberou %.1f s, do jedné scény se vejde nejvýš %.0f s. Rozděl je do dvou scén.")
                .format(i + 1, potrebaS(s, i), maxSekund(i))
        }
        if (scenySHlasem(s).size > SbDialogy.MAX_NA_FILM) return t("Hlasy z Higgse jdou nejvýš do %d scén.").format(SbDialogy.MAX_NA_FILM)
        return null
    }

    fun postavyVeScene(s: ObrazkovyScenar, sc: ScenarScena): List<ScenarPostava> {
        val klice = (sc.postavy + sc.repliky.filter { it.text.isNotBlank() }.map { it.speakerKey }).distinct()
        return pouzitePostavy(s).filter { it.key in klice }
    }

    private fun subjPostavy(s: ObrazkovyScenar, p: ScenarPostava) = "<Subject ${pouzitePostavy(s).indexOf(p) + 1}>"
    private fun cisloPostavy(s: ObrazkovyScenar, p: ScenarPostava) = pouzitePostavy(s).indexOf(p) + 1
    private fun subjMista(s: ObrazkovyScenar, m: ScenarMisto) = "<Subject ${pouzitePostavy(s).size + pouzitaMista(s).indexOf(m) + 1}>"

    fun plynule(s: ObrazkovyScenar, k: Int): Boolean = k > 0 && s.sceny[k].prechod == ScenarPrechod.PLYNULE

    val OBECNI_MLUVCI = setOf("muž", "žena", "muz", "zena", "pán", "paní", "pan", "pani", "chlap", "chlapec", "kluk",
        "holka", "dívka", "divka", "man", "woman", "on", "ona", "mluvčí 1", "mluvčí 2", "osoba 1", "osoba 2")

    fun mluvciNaZaber(s: ObrazkovyScenar, k: Int): ScenarPostava? {
        val sc = s.sceny[k]
        if (k == 0 || !sc.naMluvciho || plynule(s, k)) return null
        val lide = postavyVeScene(s, sc)
        return sc.repliky.filter { it.text.isNotBlank() }.mapNotNull { r -> s.postava(r.speakerKey)?.takeIf { it in lide } }
            .distinct().singleOrNull()
    }

    fun zadani(s: ObrazkovyScenar, k: Int): String {
        val sc = s.sceny[k]
        val lide = postavyVeScene(s, sc)
        val misto = s.misto(sc.misto)?.takeIf { it in pouzitaMista(s) }
        val obr = cisloObrazku(s, sc.obrazekFilmu)?.let { "<Picture $it>" }
        val jazyk = SbFilmPrepis.jazykReplik(s.sceny.flatMap { c -> c.repliky.map { it.text } }.filter { it.isNotBlank() }) ?: "Czech"
        val plynule = plynule(s, k)
        val mistoSubj = misto?.let { subjMista(s, it) }

        val naKoho = mluvciNaZaber(s, k)

        val definice = buildString {
            lide.forEach { p ->
                val popis = anglicky(s, p.popis)
                val kdo = listOf(p.nazev, popis).filter { it.isNotBlank() }.joinToString(", ").ifBlank { "a person" }
                when {
                    p.refmod != null -> appendLine("${subjPostavy(s, p)} is $kdo; the face and hair come from ${znackaPostavy(s, p)}.")
                    p.image == null && p.naFotce -> {

                        val jmeno = p.nazev.takeUnless { it.lowercase() in OBECNI_MLUVCI }.orEmpty()
                        append("${subjPostavy(s, p)} is ${p.popisNaFotce} in ${znackaPostavy(s, p)}")
                        if (jmeno.isNotEmpty()) append(", called $jmeno")
                        if (popis.isNotBlank()) append(", $popis")
                        appendLine(".")
                    }
                    else -> appendLine("${subjPostavy(s, p)} is $kdo from ${znackaPostavy(s, p)}.")
                }
            }
            if (misto != null) {
                val obrMista = cisloObrazku(s, misto.image)?.let { " in <Picture $it>" }.orEmpty()
                val popisMista = anglicky(s, misto.popis).takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                appendLine("$mistoSubj is the place$obrMista$popisMista, where this scene takes place.")
            }
            if (obr != null && naKoho != null) appendLine("$obr shows the place, the light and the people of this scene; this shot is closer than the picture.")
            else if (obr != null) appendLine("$obr shows how this scene looks: the place, the composition and anyone who is in it.")
        }.trimEnd().ifEmpty { "N/A" }

        val dej = anglicky(s, sc.popis).trimEnd('.', ' ')
        val kde = if (mistoSubj != null) " inside $mistoSubj" else ""
        val shrnuti = buildString {
            append(if (obr != null || lide.isNotEmpty() || misto != null) "[reference generation] " else "")
            append(when {
                plynule -> "The same continuous live-action shot$kde goes on from the previous moment"
                naKoho != null -> "A medium close-up live-action shot$kde"
                else -> "A live-action shot$kde"
            })
            val mluvci = sc.repliky.filter { it.text.isNotBlank() }.mapNotNull { r -> s.postava(r.speakerKey)?.takeIf { it in lide } }.distinct()
            if (mluvci.isNotEmpty()) {
                append(": first ").append(mluvci.joinToString(" and ") { subjPostavy(s, it) })
                append(if (mluvci.size == 1) " speaks" else " talk")
                if (dej.isNotEmpty()) append(", then ").append(dej.replaceFirstChar { it.lowercase() })
            } else if (dej.isNotEmpty()) append(": ").append(dej)
            append('.')
        }

        val retence = buildString {
            lide.forEach { p ->
                append("${subjPostavy(s, p)}: fully_preserved - ")
                appendLine(when {
                    p.refmod == null && p.image == null && p.naFotce ->
                        "the face, hair and clothing stay identical to ${p.popisNaFotce} in ${znackaPostavy(s, p)}."
                    p.refmod == null -> "the face, hair and clothing stay identical."
                    p.popis.isNotBlank() -> "the face and hair stay identical; the clothing follows the description."
                    else -> "the face and hair stay identical."
                })
            }
            if (misto != null) appendLine("$mistoSubj: fully_preserved - the place, its furniture and its light are retained.")
            if (obr != null && naKoho != null) appendLine("$obr: partially_preserved - the place, the light and the clothes follow this picture; the framing is a closer shot.")
            else if (obr != null) appendLine("$obr: fully_preserved - the place and the composition of this scene follow this picture.")
        }.trimEnd().ifEmpty { "N/A" }

        val text = StringBuilder()
        text.append("The video has a realistic, cinematic look with natural light and skin tones.\n")

        val strihPoPredpone = k > 0 && !plynule
        if (strihPoPredpone) text.append("[Shot 1] ").append(cz.promptlab.h3video.comfy.SbFilmBuilder.PREDPONA_OBECNE).append("\n[Shot 2] ")
        else text.append("[Shot 1] ")
        when {
            plynule -> {
                text.append("The same shot continues without a cut")
                if (obr != null) text.append(" and smoothly develops into the view of $obr")
                text.append('.')
            }
            else -> {
                if (k > 0) text.append("At ").append(SbFilmPlan.casH3(cz.promptlab.h3video.comfy.SbFilmBuilder.skrytaPredponaS(k))).append(", ")
                val naKoho = mluvciNaZaber(s, k)
                when {

                    naKoho != null -> {
                        text.append("a new shot is a medium close-up of ${subjPostavy(s, naKoho)}")
                        if (obr != null) text.append(" in the place of $obr")
                        if (mistoSubj != null) text.append(" inside $mistoSubj")
                        text.append(", who speaks in this shot with the face and lips clearly visible; the others only listen at the " +
                            "edge of the frame; the same place, light and clothes")
                    }
                    obr != null -> text.append(if (k > 0) "a new shot shows the view of $obr" else "The shot shows the view of $obr")
                    else -> text.append(if (k > 0) "a new shot" else "A shot")
                }
                if (naKoho == null && mistoSubj != null) text.append(" inside $mistoSubj")
                text.append('.')
            }
        }

        val maRepliky = sc.repliky.any { r -> r.text.isNotBlank() && s.postava(r.speakerKey) in lide }
        if (dej.isNotEmpty() && !maRepliky) text.append(' ').append(dej).append('.')
        var predchozi: Int? = null
        var emocePred: String? = null
        sc.repliky.filter { it.text.isNotBlank() }.forEach { r ->
            val p = s.postava(r.speakerKey)?.takeIf { it in lide } ?: return@forEach
            val sloveso = when (predchozi) {
                null -> "says"
                p.key -> "goes on and says"
                else -> "answers and says"
            }

            val emoceTed = cz.promptlab.h3video.higgs.HiggsEmoce.zPodani(r.podani).emoce?.replace('_', ' ')
            val emoce = emoceTed?.takeIf { predchozi == null || it != emocePred }
            emocePred = emoceTed
            text.append(if (predchozi == null) " " else " Then ")
            if (emoce != null) text.append(if (predchozi == null) "Showing " else "showing ").append(emoce).append(", ")
            text.append(subjPostavy(s, p)).append(" (S").append(cisloPostavy(s, p)).append(") ").append(sloveso)
                .append(" <d>[").append(jazyk).append("] ").append(r.text.trim()).append("</d>")
            predchozi = p.key
        }
        if (predchozi != null) {
            text.append(" The lips move clearly with every spoken word, and nothing covers the mouth while talking.")
            if (dej.isNotEmpty()) text.append(" Only after the last word: ").append(dej).append('.')
            text.append(" After the last word nobody else speaks.")
        }

        val maRec = predchozi != null
        val zvuk = buildString {
            append(if (maRec) "Clear speech with the natural sound of the place" else "The natural sound of the place")
            if (mistoSubj != null) append(" in ").append(mistoSubj)
            append(if (maRec) ". Nobody speaks except the lines written above." else ". Nobody speaks.")
        }

        return buildString {
            append("subject_definitions:\n").append(definice).append("\n\n")
            append("summary:\n").append(shrnuti).append("\n\n")
            append("retention_analysis:\n").append(retence).append("\n\n")
            append("detailed_description:\n").append(text.toString().trim()).append("\n\n")
            append("overall_soundscape:\n").append(zvuk).append("\n\n")
            append("non_diegetic_music:\nN/A")
        }
    }

    fun planDialogu(s: ObrazkovyScenar, beh: TalkFilm.Beh): String {
        val b = cz.promptlab.h3video.comfy.SbFilmBuilder
        val sekundy = beh.useky.map { b.sekundyProUzel(it.sekundy).toDouble() }
        fun r3(x: Double) = Math.round(x * 1000.0) / 1000.0
        val poradi = LinkedHashMap<Int, Int>()
        val repliky = org.json.JSONArray()
        val panely = org.json.JSONArray()
        s.sceny.forEachIndexed { k, sc ->
            val od = b.zacatekUsekuS(sekundy, k)
            val konec = b.zacatekUsekuS(sekundy, k + 1)
            panely.put(org.json.JSONObject().put("cislo", k + 1).put("od", r3(od)).put("do", r3(konec)).put("popis", sc.popis.trim()))
            casy(s, k).forEach { c ->
                val p = s.postava(c.replika.speakerKey) ?: return@forEach
                val S = poradi.getOrPut(p.key) { poradi.size + 1 }
                repliky.put(org.json.JSONObject()
                    .put("od", r3(od + c.startS)).put("do", r3(minOf(od + c.startS + c.delkaS, konec)))
                    .put("kdo", jmenoMluvciho(s, p)).put("S", "S$S")
                    .put("text", c.replika.text.trim()).put("panel", k + 1).put("pointa", false))
            }
        }
        if (repliky.length() > 0) repliky.getJSONObject(repliky.length() - 1).put("pointa", true)
        return org.json.JSONObject()
            .put("verze", SbPlanDialogu.VERZE).put("fps", b.FPS)
            .put("delka", r3(b.zacatekUsekuS(sekundy, sekundy.size)))
            .put("pomer", beh.scena.pomer.kod).put("digital_human", false)
            .put("repliky", repliky).put("panely", panely).toString()
    }

    fun jmenoMluvciho(s: ObrazkovyScenar, p: ScenarPostava): String {
        val n = cisloPostavy(s, p)
        val jmeno = p.nazev.ifEmpty { return "Speaker $n" }
        return if (pouzitePostavy(s).count { it.nazev.equals(jmeno, ignoreCase = true) } > 1) "$jmeno $n" else jmeno
    }

    fun idMluvcich(s: ObrazkovyScenar): Map<String, String> =
        pouzitePostavy(s).associate { jmenoMluvciho(s, it) to "S${cisloPostavy(s, it)}" }

    fun stopy(s: ObrazkovyScenar, sekundy: List<Double>): List<SbDialogy.Stopa> {
        var cislo = 0
        return s.sceny.indices.mapNotNull { k ->
            val nahrane = casy(s, k).filter { it.nahrana }
            if (nahrane.isEmpty()) return@mapNotNull null
            val predpona = cz.promptlab.h3video.comfy.SbFilmBuilder.skrytaPredponaS(k)
            val kdo = { c: Cas -> s.postava(c.replika.speakerKey)?.let { jmenoMluvciho(s, it) }.orEmpty() }
            SbDialogy.Stopa(
                usek = k, mluvci = nahrane.map(kdo).distinct(), cislo = ++cislo, delkaUsekuS = sekundy[k],
                umisteni = nahrane.map { c ->
                    SbDialogy.Umisteni(soubor = c.replika.audio!!, startS = zaokrouhli(predpona + c.startS), delkaS = c.delkaS,
                        text = c.replika.text.trim(), kdo = kdo(c), panel = k + 1)
                },
                predponaS = predpona,
            )
        }
    }

    data class Uprava(

        val prvniSnimek: Boolean,

        val plan: String = "",
    )

    fun orientace(p: GenParams, rozmeryPrvni: Pair<Int, Int>?): LongMmPomer {
        val (w, h) = rozmeryPrvni ?: return TalkFilm.pomer(p.aspect)
        val r = kotlin.math.ln(w.toDouble() / h)
        return LongMmPomer.entries.minBy { o ->
            val (a, b) = o.kod.split(':').map { it.toDouble() }
            kotlin.math.abs(kotlin.math.ln(a / b) - r)
        }
    }

    fun beh(s: ObrazkovyScenar, p: GenParams, rozmeryPrvni: Pair<Int, Int>? = null): TalkFilm.Beh {
        val sekundy = s.sceny.indices.map { delka(s, it) }
        val sFotkou = rozmeryPrvni?.takeIf { s.sceny.firstOrNull()?.obrazekFilmu != null && it.first > 0 && it.second > 0 }
        val scena = SbFilmScene(
            zdroj = SbZdroj.DEJ,
            nazev = Mode.SCENAR.title,
            pomer = orientace(p, sFotkou),
            presnyPomer = sFotkou,
            megapixely = p.megapixels,
            model = if (p.turboLoraOn) SbModel.TURBO else SbModel.KVALITA,
            krokyKvalita = p.steps,
            detaily = p.detaily,
            detailySila = p.detailySila,
            vernostReferenci = if (p.refImageSize == "max") SbFilmScene.REF_MAX else SbFilmScene.REF_VYVAZENE,

            lory = SbLory.zNastaveni(p.extraLoras),
        )
        val beh = TalkFilm.Beh(
            scena = scena,
            useky = sekundy.mapIndexed { k, d -> SbUsek(listOf(SbPanel(cislo = k + 1, popis = "", sekundy = zaokrouhli(d)))) },
            zadani = s.sceny.indices.map { SbLory.sTriggery(zadani(s, it), scena.lory) },
            stopy = stopy(s, sekundy),
            idMluvcich = idMluvcich(s),
            obrazky = obrazky(s),
            refMody = refMody(s),
            scenar = Uprava(prvniSnimek = s.sceny.firstOrNull()?.obrazekFilmu != null),
        )
        val maRepliky = s.sceny.any { c -> c.repliky.any { it.text.isNotBlank() } }
        return if (!maRepliky) beh else beh.copy(scenar = beh.scenar!!.copy(plan = planDialogu(s, beh)))
    }

    fun doGrafu(wf: org.json.JSONObject, beh: TalkFilm.Beh, nazvyNahravek: Map<File, String> = emptyMap()): org.json.JSONObject {
        val b = cz.promptlab.h3video.comfy.SbFilmBuilder
        val useky = wf.keys().asSequence().toList()
            .filter { wf.optJSONObject(it)?.optString("class_type") == "MiniMaxH3EasySegmentStep_SatoDive" }
            .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
        require(useky.size == beh.zadani.size) { "úseky a zadání nesedí" }
        useky.forEachIndexed { k, id -> wf.getJSONObject(id).getJSONObject("inputs").put("prompt_override", beh.zadani[k]) }
        val kontext = wf.getJSONObject(b.N_KONTEXT).getJSONObject("inputs")
        if (beh.refMody.isNotEmpty()) {
            wf.put(b.N_REFMODY, org.json.JSONObject().put("class_type", "MiniMaxH3RefModStack")
                .put("inputs", org.json.JSONObject().put("stack_state", SbRefModFilm.stackState(beh.refMody)))
                .put("_meta", org.json.JSONObject().put("title", "Postavy z počítače")))
            kontext.put("refmods", org.json.JSONArray().put(b.N_REFMODY).put(0))
        }
        if (beh.scenar?.prvniSnimek == true) {
            val prvni = b.N_OBRAZEK_PRVNI.toString()
            require(wf.optJSONObject(prvni)?.optString("class_type") == "LoadImage") { "obrázek první scény chybí" }
            kontext.put("first_frame", org.json.JSONArray().put(prvni).put(0))
            kontext.put("keyframe_role", "first")
        }

        SbDialogy.doplnGraf(wf, beh.stopy, nazvyNahravek, b.N_KONTEXT, b.N_MEDIA, zamcena = false, idMluvcich = beh.idMluvcich)
        return wf
    }
}
