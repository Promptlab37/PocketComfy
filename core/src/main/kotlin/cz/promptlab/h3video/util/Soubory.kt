package cz.promptlab.h3video.util

import java.io.File

object Soubory {

    private val PRIPONA = Regex("^[a-z0-9]{1,5}$")

    fun bezpecnaPripona(nazev: String, vychozi: String): String {
        val p = nazev.substringAfterLast('.', "").lowercase()
        return if (PRIPONA.matches(p)) p else vychozi
    }

    fun uvnitr(cil: File, slozka: File): Boolean {
        val koren = slozka.canonicalFile.path + File.separator
        return cil.canonicalFile.path.startsWith(koren)
    }
}
