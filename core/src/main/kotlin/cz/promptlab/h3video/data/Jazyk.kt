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
}

fun t(cesky: String): String = Jazyk.t(cesky)
