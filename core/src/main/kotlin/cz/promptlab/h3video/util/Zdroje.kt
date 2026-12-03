package cz.promptlab.h3video.util

interface Zdroje {

    fun text(nazev: String): String
}

object ZdrojeRegistr {
    @Volatile
    var zdroje: Zdroje = object : Zdroje {
        override fun text(nazev: String): String =
            error("Zdroje jádra nejsou nastavené (ZdrojeRegistr.zdroje), chybí „$nazev“.")
    }

    fun text(nazev: String): String = zdroje.text(nazev)
}
