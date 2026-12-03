package cz.promptlab.h3video.data

object ScenarDialog {

    data class Replika(val kdo: String, val text: String)

    data class Blok(val kdo: String, val repliky: List<String>, val dej: String)

    data class Rozbor(val dejPred: String, val bloky: List<Blok>)

    private val RADEK = Regex("""^\s*(?:[-–—•*]\s*)?([\p{L}][\p{L}\p{N}.'’-]*(?:\s+[\p{L}\p{N}.'’-]+){0,2})\s*(?:\([^)]{0,60}\))?\s*:\s*(.*)$""")
    private val OTEVRENO = "„“\"«»‚'"
    private val ZAVRENO = "“”\"»«‘'"

    private fun bezUvozovek(t: String): String {
        var x = t.trim()
        while (x.isNotEmpty() && x.first() in OTEVRENO) x = x.drop(1).trimStart()
        while (x.isNotEmpty() && x.last() in ZAVRENO) x = x.dropLast(1).trimEnd()
        return x
    }

    private fun neuzavrena(t: String): Boolean {
        val s = t.trim()
        val otevrene = s.count { it == '„' } + s.count { it == '«' }
        val zavrene = s.count { it == '“' } + s.count { it == '»' }
        if (otevrene > zavrene) return true
        return s.count { it == '"' } % 2 == 1
    }

    private fun jeJmeno(kdo: String): Boolean =
        kdo.isNotBlank() && kdo.length <= 32 && SbFilmPrepis.jeMluvci(kdo) && !kdo.any { it.isDigit() && kdo.length < 3 }

    fun rozeber(text: String): Rozbor? {
        val radky = text.replace("\r", "").split('\n')
        val repliky = mutableListOf<Pair<Replika?, String>>()
        var i = 0
        while (i < radky.size) {
            val r = radky[i].trim()
            i++
            if (r.isEmpty()) continue
            val m = RADEK.find(r)
            val kdo = m?.groupValues?.get(1)?.trim().orEmpty()
            if (m != null && jeJmeno(kdo) && m.groupValues[2].isNotBlank()) {
                var co = m.groupValues[2]

                while (neuzavrena(co) && i < radky.size && RADEK.find(radky[i].trim())?.let { jeJmeno(it.groupValues[1].trim()) } != true) {
                    co += " " + radky[i].trim()
                    i++
                }
                val cista = bezUvozovek(co).replace(Regex("""\s+"""), " ")
                if (cista.any { it.isLetter() }) repliky += Replika(kdo, cista) to ""
            } else {
                repliky += null to r
            }
        }
        if (repliky.none { it.first != null }) return null

        val pred = StringBuilder()
        val bloky = mutableListOf<Blok>()
        repliky.forEach { (rep, dej) ->
            when {
                rep == null && bloky.isEmpty() -> pred.append(' ').append(dej)
                rep == null -> bloky[bloky.lastIndex] = bloky.last().let { b -> b.copy(dej = (b.dej + " " + dej).trim()) }

                bloky.isNotEmpty() && bloky.last().kdo.equals(rep.kdo, ignoreCase = true) && bloky.last().dej.isEmpty() ->
                    bloky[bloky.lastIndex] = bloky.last().let { b -> b.copy(repliky = b.repliky + rep.text) }
                else -> bloky += Blok(rep.kdo, listOf(rep.text), "")
            }
        }
        return Rozbor(pred.toString().trim(), bloky)
    }

    fun vloz(s: ObrazkovyScenar, text: String): Pair<ObrazkovyScenar?, String?> {
        val rozbor = rozeber(text) ?: return null to t("V textu nejsou repliky. Piš je jako „Muž: …“, „Žena: …“ – každou na nový řádek.")
        if (rozbor.bloky.size > ScenarFilm.MAX_SCEN) return null to
            t("Dialog má %d střídání mluvčích, scénář unese nejvýš %d scén. Zkrať ho, nebo ho rozděl do dvou filmů.")
                .format(rozbor.bloky.size, ScenarFilm.MAX_SCEN)
        val prvni = s.sceny.firstOrNull()
        val foto = prvni?.obrazekFilmu ?: return null to t("Nejdřív vyber ve scéně 1 fotku lidí, kteří spolu mluví.")

        var klic = s.dalsiKlic()
        val postavy = s.postavy.toMutableList()
        val jmena = rozbor.bloky.map { it.kdo }.distinctBy { it.lowercase() }
        val klicPostavy = jmena.associateWith { jm ->
            postavy.firstOrNull { it.nazev.equals(jm, ignoreCase = true) }?.key ?: run {
                val jehoRepliky = rozbor.bloky.filter { it.kdo.equals(jm, ignoreCase = true) }.flatMap { it.repliky }

                val zeSlova = SbScenar.zena(jm, "")
                val rod = if (jm.lowercase() in ScenarFilm.OBECNI_MLUVCI) zeSlova else SbScenar.rodZReplik(jehoRepliky) ?: zeSlova
                ScenarPostava(key = klic++, jmeno = jm, naFotce = true, zena = rod).also { postavy += it }.key
            }
        }
        fun k(jm: String) = klicPostavy.entries.first { it.key.equals(jm, ignoreCase = true) }.value
        val vsichni = jmena.map { k(it) }
        val sceny = rozbor.bloky.mapIndexed { i, b ->
            val repliky = b.repliky.map { ScenarReplika(klic++, k(b.kdo), it) }
            ScenarScena(
                key = klic++,
                sObrazkem = true,
                obrazek = foto,
                obrazekThumb = prvni.obrazekThumb,
                popis = listOf(if (i == 0) rozbor.dejPred else "", b.dej).filter { it.isNotBlank() }.joinToString(" "),
                sekundy = ScenarFilm.VYCHOZI_SEKUND,
                postavy = vsichni,
                misto = prvni.misto,
                repliky = repliky,
                prechod = ScenarPrechod.STRIH,

                naMluvciho = i > 0 && b.dej.isBlank(),
            )
        }
        return s.copy(postavy = postavy, sceny = sceny) to null
    }
}
