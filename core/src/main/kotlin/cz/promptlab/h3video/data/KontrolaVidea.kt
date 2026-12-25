package cz.promptlab.h3video.data

import org.json.JSONObject

object KontrolaVidea {

    enum class Uroven { OK, INFO, UPOZORNENI, CHYBA }

    data class Nalez(
        val klic: String,
        val uroven: Uroven,
        val text: String,
        val textEn: String,

        val cas: Double?,
    ) {

        val popis: String get() = if (Jazyk.anglicky && textEn.isNotBlank()) textEn else text
    }

    data class Vysledek(
        val uroven: Uroven,
        val chyb: Int,
        val upozorneni: Int,
        val nalezy: List<Nalez>,

        val zmereno: Long,
    )

    sealed interface Stav {

        data object Meri : Stav
        data class Hotovo(val vysledek: Vysledek) : Stav
        data class Chyba(val text: String) : Stav

        data object Neumi : Stav
    }

    private fun uroven(s: String?): Uroven = when (s) {
        "chyba" -> Uroven.CHYBA
        "upozorneni" -> Uroven.UPOZORNENI
        "info" -> Uroven.INFO
        else -> Uroven.OK
    }

    fun zOdpovedi(j: JSONObject?): Stav {
        if (j == null) return Stav.Neumi
        return when (j.optString("stav")) {
            "meri" -> Stav.Meri
            "chyba" -> Stav.Chyba(VetaServeru.z(j, "chyba") ?: t("Kontrolu se nepodařilo dokončit."))
            "hotovo" -> j.optJSONObject("vysledek")?.let { Stav.Hotovo(vysledek(it)) } ?: Stav.Neumi
            else -> if (j.has("chyba")) Stav.Chyba(VetaServeru.z(j, "chyba").orEmpty()) else Stav.Neumi
        }
    }

    fun vysledek(v: JSONObject): Vysledek {
        val pole = v.optJSONArray("nalezy")
        val nalezy = (0 until (pole?.length() ?: 0)).mapNotNull { i ->
            val n = pole!!.optJSONObject(i) ?: return@mapNotNull null
            Nalez(
                klic = n.optString("klic"),
                uroven = uroven(n.optString("uroven")),
                text = n.optString("text"),
                textEn = n.optString("text_en"),
                cas = if (n.isNull("cas") || !n.has("cas")) null else n.optDouble("cas").takeUnless { it.isNaN() },
            )
        }
        val s = v.optJSONObject("souhrn")

        val chyb = s?.optInt("chyb", -1)?.takeIf { it >= 0 } ?: nalezy.count { it.uroven == Uroven.CHYBA }
        val upoz = s?.optInt("upozorneni", -1)?.takeIf { it >= 0 } ?: nalezy.count { it.uroven == Uroven.UPOZORNENI }
        val ur = when {
            chyb > 0 || nalezy.any { it.uroven == Uroven.CHYBA } -> Uroven.CHYBA
            upoz > 0 -> Uroven.UPOZORNENI
            else -> Uroven.OK
        }
        return Vysledek(ur, chyb, upoz, nalezy, v.optLong("zmereno", 0L))
    }

    fun stitek(stav: Stav): String = when (stav) {
        Stav.Meri -> t("Kontrola: měřím…")
        Stav.Neumi -> ""
        is Stav.Chyba -> t("Kontrola: nejde změřit")
        is Stav.Hotovo -> when (stav.vysledek.uroven) {
            Uroven.CHYBA -> t("Kontrola: chyba")
            Uroven.UPOZORNENI -> upozorneni(stav.vysledek.upozorneni)
            else -> t("Kontrola: v pořádku")
        }
    }

    private fun upozorneni(n: Int): String =
        if (Jazyk.anglicky) "Check: $n " + (if (n == 1) "warning" else "warnings") else "Kontrola: $n upozornění"

    fun casText(s: Double): String {
        val c = s.coerceAtLeast(0.0).toInt()
        return "%d:%02d".format(c / 60, c % 60)
    }

    fun serazene(v: Vysledek): List<Nalez> = v.nalezy.sortedBy {
        when (it.uroven) { Uroven.CHYBA -> 0; Uroven.UPOZORNENI -> 1; Uroven.INFO -> 2; Uroven.OK -> 3 }
    }
}
