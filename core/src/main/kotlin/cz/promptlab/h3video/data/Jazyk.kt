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

    private val sablony: List<Pair<Regex, String>> by lazy {
        Slovnik.EN.entries.mapNotNull { (cs, en) ->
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
        for ((vzor, en) in sablony) {
            val m = vzor.matchEntire(cesky) ?: continue
            var i = 1
            return Regex("%[ds]").replace(en) { m.groupValues[i++] }
        }
        return null
    }
}

fun t(cesky: String): String = Jazyk.t(cesky)
