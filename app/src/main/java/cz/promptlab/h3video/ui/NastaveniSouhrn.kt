package cz.promptlab.h3video.ui

import cz.promptlab.h3video.ServerState

object NastaveniSouhrn {

    enum class Uroven { NORMAL, NOVINKA, POZOR, CHYBA }

    data class Souhrn(val text: String, val uroven: Uroven = Uroven.NORMAL)

    fun host(url: String): String = url.trim()
        .substringAfter("://")
        .substringBefore('/')
        .let { if (it.startsWith("[")) it.substringBefore(']') + "]" else it.substringBefore(':') }

    fun pripojeni(stav: ServerState, url: String, tr: (String) -> String = { it }): Souhrn {
        val h = host(url)
        if (h.isBlank()) return Souhrn(tr("Adresa počítače chybí"), Uroven.POZOR)
        return when (stav) {
            ServerState.ONLINE -> Souhrn(tr("Připojeno · %s").format(h))
            ServerState.OFFLINE -> Souhrn(tr("Neodpovídá · %s").format(h), Uroven.POZOR)
            ServerState.UNKNOWN -> Souhrn(h)
        }
    }

    fun data(velkeNaDatech: Boolean, ukladatVse: Boolean, tr: (String) -> String = { it }): Souhrn = Souhrn(
        listOf(
            tr(if (velkeNaDatech) "Velké i přes data" else "Velké jen na Wi-Fi"),
            tr(if (ukladatVse) "ukládá vše" else "ukládáš ručně"),
        ).joinToString(" · ")
    )

    fun aktualizace(
        verze: String, nova: String?, stahuje: Boolean, aktualni: Boolean, spadla: Boolean,
        tr: (String) -> String = { it },
    ): Souhrn = when {
        spadla -> Souhrn(tr("Appka spadla · výpis pro vývojáře"), Uroven.CHYBA)
        stahuje -> Souhrn(tr("Stahuji novou verzi…"), Uroven.NOVINKA)
        nova != null -> Souhrn(tr("Nová verze %s").format(nova), Uroven.NOVINKA)
        aktualni -> Souhrn(tr("Verze %s · aktuální").format(verze))
        else -> Souhrn(tr("Verze %s").format(verze))
    }

    fun aplikace(jazyk: String, vzhled: String): Souhrn = Souhrn(listOf(jazyk, vzhled).filter { it.isNotBlank() }.joinToString(" · "))

    fun modely(model: String, chybi: Boolean?, tr: (String) -> String = { it }): Souhrn = when (chybi) {
        true -> Souhrn(tr("Serveru něco chybí"), Uroven.POZOR)
        false -> Souhrn(tr("Server má vše"))
        null -> Souhrn(model.substringAfterLast('/').substringAfterLast('\\').ifBlank { tr("Model z workflow") })
    }

    fun kartaLzeTuknout(pracuje: Boolean, nedostupna: Boolean, overitPriTuknuti: Boolean, vybrana: Boolean, auto: Boolean): Boolean =
        !pracuje && (!nedostupna || overitPriTuknuti) && (!vybrana || auto)

    fun pocitac(vram: String, tr: (String) -> String = { it }): Souhrn =
        Souhrn(vram.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: tr("Grafika a její paměť"))
}
