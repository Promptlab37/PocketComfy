package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Immutable
data class Zaber(
    val id: Long,

    val nazev: String = "",

    val popis: String = "",

    val karta: Mode? = null,

    val vysledek: String? = null,

    val poznamka: String = "",
) {
    val jeHotovy: Boolean get() = vysledek != null
}

@Immutable
data class Projekt(
    val id: Long,
    val nazev: String = "",
    val zabery: List<Zaber> = emptyList(),
) {
    val hotovych: Int get() = zabery.count { it.jeHotovy }

    fun presun(zaberId: Long, kam: Int): Projekt {
        val i = zabery.indexOfFirst { it.id == zaberId }
        if (i < 0) return this
        val j = i + kam
        if (j !in zabery.indices) return this
        val novy = zabery.toMutableList()
        novy.add(j, novy.removeAt(i))
        return copy(zabery = novy)
    }

    fun uprav(zaberId: Long, zmena: (Zaber) -> Zaber): Projekt =
        copy(zabery = zabery.map { if (it.id == zaberId) zmena(it) else it })

    fun smaz(zaberId: Long): Projekt = copy(zabery = zabery.filterNot { it.id == zaberId })
}

@Immutable
data class ProjektScene(
    val projekty: List<Projekt> = emptyList(),
    val otevreny: Long? = null,

    val cekaZaber: Long? = null,
) {
    val projekt: Projekt? get() = projekty.firstOrNull { it.id == otevreny }
}

fun projektProblem(@Suppress("UNUSED_PARAMETER") s: ProjektScene): String? = null

val KARTY_PRO_ZABER: List<Mode> get() = NABIZENE_KARTY.filter { it != Mode.PROJEKT && it != Mode.CHAT }
