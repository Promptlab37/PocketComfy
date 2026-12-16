package cz.promptlab.h3video.data

object VysledekDoPole {
    fun smi(kartaPriKlepnuti: Mode, kartaTed: Mode, zadaniPriKlepnuti: String, textTed: String): Boolean =
        kartaPriKlepnuti == kartaTed && zadaniPriKlepnuti.trim() == textTed.trim()

    val HLASKA_ZMENA: String get() =
        t("Zadání nebo karta se během vylepšení změnily, proto jsem výsledek nevložil. Spusť to znovu.")
}
