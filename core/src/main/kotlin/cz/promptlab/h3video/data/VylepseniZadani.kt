package cz.promptlab.h3video.data

import cz.promptlab.h3video.comfy.T2iModel

object VylepseniZadani {

    const val NAZEV = "Vylepšit zadání"
    const val NAZEV_BEZI = "Vylepšuji…"
    const val POPIS = "Přeloží zadání do angličtiny a doplní podrobnosti."

    const val NAZEV_AUTO = "Automaticky vylepšit zadání"
    const val POPIS_AUTO = "Při generování přeloží zadání do angličtiny a doplní podrobnosti."

    const val POPIS_DEJ = "Rozvede děj a doplní podrobnosti."
    const val JEN_PRELOZIT = "Jen přeložit"
    const val PRELOZIT = "Přeložit do angličtiny"

    const val PRELOZIT_VSE = "Přeložit vše do angličtiny"
    const val PREKLADAM = "Překládám…"
    const val POUZITE_ZADANI = "Použité zadání"
    const val VYLEPSENE = "Vylepšené"
    const val PUVODNI = "Původní"
    const val KOPIROVAT = "Kopírovat"
    const val ZKOPIROVANO = "Zkopírováno"
    const val PRESKOCENO_MODEL = "Vylepšení zadání přeskočeno – na serveru chybí model pro vylepšení (models/LLM)."
    const val PRESKOCENO_UZLY = "Vylepšení zadání přeskočeno – na serveru chybí uzly llama.cpp."

    val TEXTY: List<String> = listOf(
        NAZEV, NAZEV_BEZI, POPIS, NAZEV_AUTO, POPIS_AUTO, POPIS_DEJ, JEN_PRELOZIT, PRELOZIT, PRELOZIT_VSE, PREKLADAM,
        POUZITE_ZADANI, VYLEPSENE, PUVODNI, KOPIROVAT, ZKOPIROVANO, PRESKOCENO_MODEL, PRESKOCENO_UZLY,
    )

    enum class Podoba { PREPINAC, TLACITKO, PREKLAD }

    data class Karta(
        val karta: String,
        val rezim: String,
        val podoba: Podoba,
        val cim: String,
        val overenoZive: Boolean = true,
    )

    fun obrazek(@Suppress("UNUSED_PARAMETER") model: T2iModel): Podoba = Podoba.PREPINAC

    fun uprava(@Suppress("UNUSED_PARAMETER") motor: EditMotor): Podoba = Podoba.PREPINAC

    fun allInOne(rezim: AioMode): Podoba? = when (rezim) {
        AioMode.UPSCALE -> null
        AioMode.CHARSHEET -> Podoba.PREKLAD
        else -> Podoba.TLACITKO
    }

    fun upravaVidea(rezim: UpravaRezim): Podoba? = if (rezim == UpravaRezim.HLAS) null else Podoba.PREKLAD

    fun cilMaskyKPrekladu(text: String, uzPrelozene: Set<String> = emptySet()): Boolean {
        val c = text.trim()
        if (c.isBlank() || c in uzPrelozene) return false
        return SbFilmPrepis.jazykReplik(listOf(c)) != "English"
    }

    val KARTY: List<Karta> = listOf(
        Karta("Obrázek", "Qwen Image 2.1", Podoba.PREPINAC, "Odvázaný jazykový model z models/LLM (llama.cpp) v grafu, pokyn vylepšovače Qwen 2.1"),
        Karta("Obrázek", "FLUX 3 Klein", Podoba.PREPINAC, "Odvázaný model z models/LLM s oficiálním systémovým promptem pupu FLUX 3"),
        Karta("Obrázek", "SenseNova U1.6", Podoba.PREPINAC, "Odvázaný PE (Qwen3.5 9B Heretic), bez něj oficiální PE šablony"),
        Karta("Obrázek", "FLUX.2 Klein / ERNIE / Ming-Image", Podoba.PREPINAC, "Odvázaný model z models/LLM před během (ImagePromptBuilder)"),
        Karta("Obrázek", "MiniMax H3 Image", Podoba.PREPINAC, "Oficiální pokyn H3 Image (Heretic), bez něj odvázaný model z models/LLM"),
        Karta("Úprava obrázku", "Qwen Image 2.1", Podoba.PREPINAC, "Odvázaný model z models/LLM v grafu, pokyn vylepšovače Qwen 2.1 pro úpravy"),
        Karta("Úprava obrázku", "FLUX.2 Klein", Podoba.PREPINAC, "Odvázaný model z models/LLM před během, pokyn pro úpravy (vidí fotky)"),
        Karta("Úprava obrázku", "FLUX 3 Klein", Podoba.PREPINAC, "Odvázaný pup FLUX 3 (oficiální systémový prompt)"),
        Karta("Úprava obrázku", "MiniMax H3 Image", Podoba.PREPINAC, "Oficiální pokyn H3 Image (Heretic), vidí fotky"),
        Karta("Úprava obrázku", "SenseNova U1.6", Podoba.PREPINAC, "Odvázaný PE (Qwen3.5 9B Heretic), bez něj oficiální PE šablony"),
        Karta("Úprava obrázku", "Ming-Image 0.2", Podoba.PREPINAC,
            "Odvázaný model z models/LLM před během, týž pokyn pro úpravy jako FLUX.2 Klein", overenoZive = false),
        Karta("H3 Image", "Obrázek / Úprava", Podoba.PREPINAC, "Oficiální pokyn H3 Image (Heretic), bez něj odvázaný model z models/LLM"),
        Karta("H3 Image", "Storyboard (děj)", Podoba.TLACITKO, "Odvázaný model z models/LLM rozvede děj (stejný pokyn jako karta Storyboard)"),
        Karta("Storyboard", "Děj", Podoba.TLACITKO, "Odvázaný model z models/LLM rozvede děj"),
        Karta("Rychlé video", "", Podoba.TLACITKO, "Oficiální přepisovač MiniMax H3"),
        Karta("All in One", "Z textu / Z obrázku / Klíčové snímky / Prodloužit / Přemalovat", Podoba.TLACITKO,
            "Oficiální přepisovač MiniMax H3"),
        Karta("All in One", "Reference", Podoba.TLACITKO, "Oficiální přepisovač MiniMax H3 s popisem fotek"),
        Karta("All in One", "List postavy", Podoba.PREKLAD, "Překlad (odvázaný model z models/LLM)"),
        Karta("Long MiniMax", "", Podoba.TLACITKO, "Oficiální přepisovač MiniMax H3"),
        Karta("LTX 2.5", "", Podoba.TLACITKO, "Odvázaný model z models/LLM s pravidly promptování LTX"),
        Karta("Dlouhé video", "První záběr a úseky", Podoba.PREKLAD, "Překlad všech polí karty najednou", overenoZive = false),
        Karta("Domalovat", "", Podoba.PREKLAD, "Překlad (odvázaný model z models/LLM)"),
        Karta("Oprava fotky", "Cílená oprava", Podoba.PREKLAD, "Překlad", overenoZive = false),
        Karta("Upravit video", "Přemalovat / Vyměnit postavu / Podle předlohy / Podle zadání", Podoba.PREKLAD,
            "Překlad; cíl pro SAM 3 se před během přeloží sám", overenoZive = false),
        Karta("Pohyb postavy", "Dance", Podoba.PREKLAD, "Překlad", overenoZive = false),
        Karta("Pohyb postavy", "Wan Animate (postava, prostředí, pohyb)", Podoba.PREKLAD, "Překlad všech tří polí", overenoZive = false),
        Karta("Režie scény", "", Podoba.PREKLAD, "Překlad", overenoZive = false),
        Karta("Hudba", "Styl", Podoba.PREKLAD, "Překlad", overenoZive = false),
    )
}
