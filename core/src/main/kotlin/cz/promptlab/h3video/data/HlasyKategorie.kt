package cz.promptlab.h3video.data

import cz.promptlab.h3video.higgs.Voice
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

enum class HlasOsa { TYP, POHLAVI, VEK, JAZYK }

data class HlasKategorie(
    val jazyk: String,
    val typ: String,
    val pohlavi: String,
    val vek: String,
) {
    fun hodnota(osa: HlasOsa): String = when (osa) {
        HlasOsa.TYP -> typ
        HlasOsa.POHLAVI -> pohlavi
        HlasOsa.VEK -> vek
        HlasOsa.JAZYK -> jazyk
    }
}

data class HlasFiltr(
    val vyber: Map<HlasOsa, String> = emptyMap(),
    val hledat: String = "",
) {
    val aktivni: Boolean get() = vyber.isNotEmpty() || hledat.isNotBlank()

    fun prepni(osa: HlasOsa, kod: String): HlasFiltr =
        copy(vyber = if (vyber[osa] == kod) vyber - osa else vyber + (osa to kod))
}

data class HlasVolba(val osa: HlasOsa, val kod: String, val pocet: Int)

data class HlasSekce(val nazevCs: String, val hlasy: List<Voice>)

object HlasyKategorie {

    const val TYP_OSOBA = "osoba"
    const val TYP_POSTAVA = "postava"
    const val TYP_OBECNY = "obecny"
    const val TYP_PRESET = "preset"

    const val TYP_H3 = "h3"

    val TYPY = listOf(TYP_OSOBA, TYP_H3, TYP_POSTAVA, TYP_OBECNY, TYP_PRESET)

    private val Z_H3 = Regex("vzorek z minimax h3")

    fun zH3(v: Voice): Boolean =
        norm(v.kategorie.mapKeys { it.key.lowercase() }["typ"].orEmpty()) == TYP_H3 || Z_H3.containsMatchIn(norm(v.description))
    val POHLAVI = listOf("muz", "zena")
    val VEKY = listOf("dite", "mlady", "dospely", "senior")

    const val NAPOSLEDY_PAMATOVAT = 8
    const val NAPOSLEDY_UKAZAT = 5

    fun kategorie(v: Voice): HlasKategorie {
        val z = zakladni(v)
        return if (!v.isPreset && zH3(v)) z.copy(typ = TYP_H3) else z
    }

    fun zakladni(v: Voice): HlasKategorie {
        val k = v.kategorie.mapKeys { it.key.lowercase() }
        val odvozene = odvod(v.name, v.description, v.isPreset, v.language)
        val typ = norm(k["typ"].orEmpty()).takeIf { it in TYPY && it != TYP_H3 } ?: odvozene.typ
        val polePohlavi = norm(k["pohlavi"].orEmpty())

        val pohlavi = polePohlavi.takeIf { it in POHLAVI } ?: odvozene.pohlavi
        val vek = norm(k["vek"].orEmpty()).takeIf { it in VEKY }
            ?: if (polePohlavi == "dite") "dite" else odvozene.vek
        val jazyk = kodJazyka(k["jazyk"].orEmpty()).ifBlank { odvozene.jazyk }
        return HlasKategorie(jazyk = jazyk, typ = typ, pohlavi = pohlavi, vek = vek)
    }

    fun odvod(name: String, description: String, isPreset: Boolean, language: String): HlasKategorie {
        val tokNazev = tokeny(name)
        val tok = tokNazev + tokeny(description)
        val pohlavi = tok.firstNotNullOfOrNull { s ->
            when (s) {
                in SLOVA_ZENA -> "zena"
                in SLOVA_MUZ -> "muz"
                else -> null
            }
        } ?: ""
        val vekZCisla = (VEK_LET.find(norm(name))?.groupValues?.get(1)
            ?: VEK_LET.find(norm(description))?.groupValues?.get(1)
            ?: tokNazev.firstOrNull { it.all(Char::isDigit) && it.length <= 2 })
            ?.toIntOrNull()?.let(::pasmoVeku)
        val vek = vekZCisla ?: tok.firstNotNullOfOrNull { s ->
            when (s) {
                in SLOVA_DITE -> "dite"
                in SLOVA_SENIOR -> "senior"
                in SLOVA_MLADY -> "mlady"
                else -> null
            }
        } ?: ""
        val typ = when {
            isPreset -> TYP_PRESET
            tok.any { it in SLOVA_POSTAVA } -> TYP_POSTAVA

            tokNazev.any { it in SLOVA_ZENA || it in SLOVA_MUZ || it in SLOVA_DITE } ||
                VEK_LET.containsMatchIn(norm(name)) ||
                tokNazev.any { it.all(Char::isDigit) && it.length <= 2 } -> TYP_OBECNY
            else -> ""
        }
        val jazyk = kodJazyka(language).ifBlank { tokNazev.lastOrNull()?.takeIf { it in ZNAME_JAZYKY }.orEmpty() }
        return HlasKategorie(jazyk = jazyk, typ = typ, pohlavi = pohlavi, vek = vek)
    }

    fun pasmoVeku(let: Int): String = when {
        let <= 12 -> "dite"
        let <= 29 -> "mlady"
        let <= 59 -> "dospely"
        else -> "senior"
    }

    fun kodJazyka(s: String): String {
        val n = norm(s).trim()
        return when (n) {
            "" -> ""
            "czech", "cestina", "cesky", "cz" -> "cs"
            "english", "anglictina" -> "en"
            "slovak", "slovencina", "slovenstina" -> "sk"
            "german", "nemcina" -> "de"
            "russian", "rustina" -> "ru"
            "polish", "polstina" -> "pl"
            else -> n
        }
    }

    fun popisek(osa: HlasOsa, kod: String): String = if (kod.isEmpty()) "Ostatní" else when (osa) {
        HlasOsa.TYP -> when (kod) {
            TYP_OSOBA -> "Lidé"
            TYP_H3 -> "Z MiniMax H3"
            TYP_POSTAVA -> "Postavy"
            TYP_OBECNY -> "Obecné"
            TYP_PRESET -> "Presety"
            else -> "Ostatní"
        }
        HlasOsa.POHLAVI -> if (kod == "zena") "Žena" else "Muž"
        HlasOsa.VEK -> when (kod) {
            "dite" -> "Dítě"
            "mlady" -> "Mladý"
            "dospely" -> "Dospělý"
            else -> "Senior"
        }
        HlasOsa.JAZYK -> when (kod) {
            "cs" -> "Čeština"
            "en" -> "Angličtina"
            "sk" -> "Slovenština"
            "de" -> "Němčina"
            "ru" -> "Ruština"
            "pl" -> "Polština"
            else -> kod.uppercase()
        }
    }

    fun shoda(v: Voice, dotaz: String): Boolean {
        val slova = norm(dotaz).split(Regex("\\s+")).filter { it.isNotBlank() }
        if (slova.isEmpty()) return true
        val k = kategorie(v)
        val kde = norm(
            listOf(v.name, v.description, v.id,
                popisek(HlasOsa.TYP, k.typ), popisek(HlasOsa.POHLAVI, k.pohlavi).takeIf { k.pohlavi.isNotEmpty() }.orEmpty(),
                popisek(HlasOsa.VEK, k.vek).takeIf { k.vek.isNotEmpty() }.orEmpty(),
                popisek(HlasOsa.JAZYK, k.jazyk)).joinToString(" ")
        )
        return slova.all { it in kde }
    }

    fun filtruj(hlasy: List<Voice>, filtr: HlasFiltr, krome: HlasOsa? = null): List<Voice> = hlasy.filter { v ->
        val k = kategorie(v)
        filtr.vyber.all { (osa, kod) -> osa == krome || k.hodnota(osa) == kod } && shoda(v, filtr.hledat)
    }

    fun nabidka(hlasy: List<Voice>, filtr: HlasFiltr): List<Pair<HlasOsa, List<HlasVolba>>> {
        val kat = hlasy.associate { it.id to kategorie(it) }
        return HlasOsa.entries.mapNotNull { osa ->
            val vsechny = kat.values.map { it.hodnota(osa) }.toSet()
            if (vsechny.size < 2) return@mapNotNull null
            val zaklad = filtruj(hlasy, filtr, krome = osa)
            val pocty = zaklad.groupingBy { kat.getValue(it.id).hodnota(osa) }.eachCount()
            val vybrano = filtr.vyber[osa]
            val kody = poradi(osa, vsechny, pocty).filter { (pocty[it] ?: 0) > 0 || it == vybrano }
            osa to kody.map { HlasVolba(osa, it, pocty[it] ?: 0) }
        }.filter { it.second.isNotEmpty() }
    }

    private fun poradi(osa: HlasOsa, kody: Set<String>, pocty: Map<String, Int>): List<String> {
        val pevne = when (osa) {
            HlasOsa.TYP -> TYPY
            HlasOsa.POHLAVI -> POHLAVI
            HlasOsa.VEK -> VEKY
            HlasOsa.JAZYK -> listOf("cs") + kody.filter { it != "cs" && it.isNotEmpty() }
                .sortedWith(compareByDescending<String> { pocty[it] ?: 0 }.thenBy { it })
        }
        return pevne.filter { it in kody } + kody.filter { it !in pevne && it.isNotEmpty() }.sorted() +
            listOfNotNull("".takeIf { it in kody })
    }

    private val abeceda: Comparator<Voice> by lazy {
        val c = Collator.getInstance(Locale.forLanguageTag("cs"))
        Comparator { a, b -> c.compare(a.name, b.name).takeIf { it != 0 } ?: a.id.compareTo(b.id) }
    }

    fun vekLet(v: Voice): Int {
        VEK_LET.find(norm(v.name))?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        VEK_LET.find(norm(v.description))?.groupValues?.get(1)?.toIntOrNull()?.let { return it }
        return when (kategorie(v).vek) {
            "dite" -> 8
            "mlady" -> 20
            "dospely" -> 40
            "senior" -> 70
            else -> BEZ_VEKU
        }
    }

    private const val BEZ_VEKU = 999

    private val podleVeku: Comparator<Voice> by lazy { compareBy<Voice> { vekLet(it) }.then(abeceda) }

    fun serad(hlasy: List<Voice>, oblibene: Set<String>, naposledy: List<String>): List<Voice> {
        val obl = hlasy.filter { it.id in oblibene }.sortedWith(podleVeku)
        val podleId = hlasy.associateBy { it.id }
        val nap = naposledy.distinct().mapNotNull { podleId[it] }.filter { it.id !in oblibene }
        val uz = (obl + nap).map { it.id }.toSet()
        return obl + nap + hlasy.filter { it.id !in uz }.sortedWith(podleVeku)
    }

    fun sekce(hlasy: List<Voice>, filtr: HlasFiltr, oblibene: Set<String>, naposledy: List<String>): List<HlasSekce> {
        val vysledek = filtruj(hlasy, filtr)
        if (filtr.aktivni) {
            return if (vysledek.isEmpty()) emptyList() else listOf(HlasSekce("", serad(vysledek, oblibene, naposledy)))
        }
        val podleId = hlasy.associateBy { it.id }
        val obl = hlasy.filter { it.id in oblibene }.sortedWith(podleVeku)
        val nap = naposledy.distinct().mapNotNull { podleId[it] }.filter { it.id !in oblibene }.take(NAPOSLEDY_UKAZAT)
        val podleTypu = hlasy.groupBy { kategorie(it).typ }
        return buildList {
            add(HlasSekce("Oblíbené", obl))
            add(HlasSekce("Naposledy použité", nap))
            (TYPY + "").forEach { typ -> add(HlasSekce(popisek(HlasOsa.TYP, typ), podleTypu[typ].orEmpty().sortedWith(podleVeku))) }
        }.filter { it.hlasy.isNotEmpty() }
    }

    fun pridejNaposledy(naposledy: List<String>, id: String): List<String> =
        (listOf(id) + naposledy.filter { it != id }).take(NAPOSLEDY_PAMATOVAT)

    fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

    private fun tokeny(s: String): List<String> = norm(s).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

    private val VEK_LET = Regex("(\\d{1,2})\\s*(?:let|roku|rok|years?|y\\.?o\\.?)\\b")
    private val SLOVA_ZENA = setOf(
        "zena", "zenska", "zensky", "divka", "holcicka", "holka", "babicka", "maminka", "matka",
        "carodejnice", "female", "woman", "girl",
    )
    private val SLOVA_MUZ = setOf(
        "muz", "muzsky", "chlapec", "chlapecek", "kluk", "deda", "dedecek", "tatinek", "otec",
        "male", "man", "boy",
    )
    private val SLOVA_DITE = setOf("dite", "deti", "detsky", "chlapecek", "holcicka", "child", "kid", "boy", "girl")
    private val SLOVA_SENIOR = setOf("senior", "starecky", "stara", "stary", "babicka", "deda", "dedecek", "old", "elderly")
    private val SLOVA_MLADY = setOf("mlady", "mlada", "young", "teen", "teenager")
    private val SLOVA_POSTAVA = setOf("postava", "character", "monstrum")
    private val ZNAME_JAZYKY = setOf("cs", "en", "sk", "de", "ru", "pl", "fr", "es", "it", "uk")
}
