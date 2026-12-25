package cz.promptlab.h3video.data

import java.util.Locale

object Jazyk {

    enum class Volba(val kod: String) {

        SYSTEM("system"),
        CS("cs"),
        EN("en"),
    }

    interface Drzak {
        var volba: Volba
    }

    private class ProstyDrzak : Drzak {
        @Volatile
        override var volba: Volba = Volba.SYSTEM
    }

    @Volatile
    var drzak: Drzak = ProstyDrzak()

    private var systemAnglicky = false

    var volba: Volba
        get() = drzak.volba
        private set(v) {
            drzak.volba = v
        }

    val anglicky: Boolean
        get() = when (volba) {
            Volba.CS -> false
            Volba.EN -> true
            Volba.SYSTEM -> systemAnglicky
        }

    fun init(ulozena: String?) {
        systemAnglicky = !Locale.getDefault().language.equals("cs", ignoreCase = true)
        volba = Volba.entries.firstOrNull { it.kod == ulozena } ?: Volba.SYSTEM
    }

    fun nastav(v: Volba) {
        volba = v
    }

    fun t(cesky: String): String =
        if (anglicky) Slovnik.EN[cesky] ?: cesky else cesky

    private const val ODDELOVAC = " · "

    private val sablony: List<Pair<Regex, String>> by lazy {

        Slovnik.EN.entries.sortedByDescending { (cs, _) -> cs.replace("%d", "").replace("%s", "").length }.mapNotNull { (cs, en) ->
            val zastupne = Regex("%[ds]").findAll(cs).map { it.value }.toList()

            if (zastupne.isEmpty() || '%' in cs.replace("%d", "").replace("%s", "") ||
                zastupne != Regex("%[ds]").findAll(en).map { it.value }.toList() || '%' in en.replace("%d", "").replace("%s", "")) null
            else {
                val vzor = StringBuilder()
                cs.split(Regex("%[ds]")).forEachIndexed { i, kus ->
                    vzor.append(Regex.escape(kus))
                    if (i < zastupne.size) vzor.append(if (zastupne[i] == "%d") "(-?[0-9]+)" else "(.+?)")
                }
                Regex(vzor.toString()) to en
            }
        }
    }

    fun anglickaVerze(cesky: String?): String? {
        if (cesky.isNullOrBlank()) return null
        Slovnik.EN[cesky]?.let { return it }

        if (ODDELOVAC in cesky) {
            podleSablony(cesky) { ODDELOVAC in it }?.let { return it }
            val casti = cesky.split(ODDELOVAC)
            val en = casti.map { anglickaVerze(it) }
            if (en.any { it != null }) return casti.indices.joinToString(ODDELOVAC) { en[it] ?: casti[it] }
        }
        return podleSablony(cesky) { true } ?: zDuvodu(cesky)
    }

    private fun zDuvodu(veta: String): String? {
        if (!veta[0].isUpperCase() || !veta.endsWith('.') || veta.length < 3) return null
        val duvod = veta.dropLast(1).replaceFirstChar { it.lowercaseChar() }
        return (Slovnik.EN[duvod] ?: podleSablony(duvod) { true })?.let { it.replaceFirstChar { z -> z.uppercaseChar() } + "." }
    }

    private fun podleSablony(cesky: String, bere: (String) -> Boolean): String? {
        for ((vzor, en) in sablony) {
            if (!bere(en)) continue
            val m = vzor.matchEntire(cesky) ?: continue
            var i = 1

            return Regex("%[ds]").replace(en) { misto ->
                val g = m.groupValues[i++]
                val citace = misto.range.first > 0 && en[misto.range.first - 1] in "“„\""
                if (citace || g.isEmpty() || (' ' !in g && !g[0].isLowerCase())) g else anglickaVerze(g) ?: g
            }
        }
        return null
    }
}

fun t(cesky: String): String = Jazyk.t(cesky)
