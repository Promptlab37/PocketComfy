package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.LongMmBuilder
import cz.promptlab.h3video.data.AioMode
import cz.promptlab.h3video.data.LongMmRezim
import cz.promptlab.h3video.data.LongMmScene
import cz.promptlab.h3video.data.LongStart
import cz.promptlab.h3video.data.t

object RetezUseku {

    data class Krok(val zadani: ZadaniBehu, val vstupy: NahraneSoubory = NahraneSoubory(), val vylepsit: Boolean = false)

    interface Most {

        suspend fun spust(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu): VysledekBehu

        suspend fun doVstupu(v: VystupBehu): String

        suspend fun latenty(): List<String>

        suspend fun vylepsi(z: ZadaniBehu, n: NahraneSoubory, h: HlaseniBehu): ZadaniBehu = z
    }

    fun umiNavazat(z: ZadaniBehu): Boolean =
        z.aioScene?.mode == AioMode.EXTEND || z.longScene != null || z.longMmScene != null

    fun chybaKroku(z: ZadaniBehu, prvni: Boolean): String? = when {

        prvni && z.aioScene != null -> if (z.aioScene.mode == AioMode.CHARSHEET) t("List postavy je obrázek — navázat na něj nejde.") else null
        z.aioScene != null && z.aioScene.mode != AioMode.EXTEND -> t("Tahle karta na předchozí úsek navázat neumí. Použij kartu Video: Všechny možnosti › Prodloužit, nebo Navazující záběry.")
        !umiNavazat(z) -> t("Tahle karta na předchozí úsek navázat neumí. Použij kartu Video: Všechny možnosti › Prodloužit, nebo Navazující záběry.")
        else -> null
    }

    fun vyberLatent(seznam: List<String>, scene: LongMmScene, zahozene: Set<String> = emptySet(), jenScena: Boolean = false): String? {
        val muj = LongMmBuilder.nazevLatentu(scene) + "_"
        val zive = seznam.filterNot { it in zahozene }
        return zive.firstOrNull { it.startsWith(muj) } ?: if (jenScena) null else zive.firstOrNull()
    }

    fun videoKroku(v: VysledekBehu): VystupBehu? {
        val videa = v.vystupy.filter { it.druh == "video" && it.typ == "output" }
        return videa.lastOrNull { !it.soubor.contains("preview", ignoreCase = true) } ?: videa.lastOrNull()
    }

    fun navaz(
        z: ZadaniBehu, n: NahraneSoubory, video: String, latenty: List<String>, predchozi: LongMmScene? = null,
    ): Pair<ZadaniBehu, NahraneSoubory> {
        z.aioScene?.let { s ->
            if (s.mode != AioMode.EXTEND) throw ComfyException("retez", t("Tahle karta na předchozí úsek navázat neumí. Použij kartu Video: Všechny možnosti › Prodloužit, nebo Navazující záběry."))
            return z to n.copy(video = video)
        }
        z.longScene?.let { s ->
            return z.copy(longScene = s.copy(zacatek = LongStart.EXISTING_VIDEO)) to n.copy(video = video)
        }
        z.longMmScene?.let { s ->
            val zdroj = predchozi ?: s
            val latent = vyberLatent(latenty, zdroj, jenScena = true) ?: throw ComfyException(
                "retez latent", t("Na předchozí záběr scény „%s“ nejde navázat, chybí jeho uložená data. Vygeneruj ho znovu.").format(LongMmBuilder.nazevLatentu(zdroj)),
            )
            return z.copy(longMmScene = s.copy(rezim = LongMmRezim.NAVAZANI, latent = latent)) to n.copy(video = video)
        }
        throw ComfyException("retez", t("Tahle karta na předchozí úsek navázat neumí. Použij kartu Video: Všechny možnosti › Prodloužit, nebo Navazující záběry."))
    }

    class Vysledek(val kroky: List<VysledekBehu>)

    suspend fun spust(kroky: List<Krok>, most: Most, hlaseni: HlaseniBehu): Vysledek {
        require(kroky.isNotEmpty()) { "Řetěz bez kroků." }
        val hotove = ArrayList<VysledekBehu>()
        var video: String? = null
        kroky.forEachIndexed { i, krok ->
            val nazev = t("Úsek %d ze %d").format(i + 1, kroky.size)
            val dil = object : HlaseniBehu {
                override fun stav(faze: FazeBehu, postup: Float, poznamka: String?) {
                    val pod = (i + postup.coerceIn(0f, 1f)) / kroky.size
                    hlaseni.stav(faze, pod, if (poznamka.isNullOrBlank()) nazev else "$nazev · $poznamka")
                }
                override fun odeslano(promptId: String, graf: org.json.JSONObject) = hlaseni.odeslano(promptId, graf)
            }
            var (z, n) = if (i == 0) krok.zadani to krok.vstupy
            else navaz(krok.zadani, krok.vstupy, video!!, if (krok.zadani.longMmScene != null) most.latenty() else emptyList(),
                kroky[i - 1].zadani.longMmScene)
            if (krok.vylepsit) z = most.vylepsi(z, n, dil)
            val v = most.spust(z, n, dil)
            hotove += v
            if (i < kroky.lastIndex) {
                val vystup = videoKroku(v) ?: throw ComfyException(
                    "retez bez videa", t("Úsek %d nevrátil video — další úsek nemá na co navázat.").format(i + 1),
                )
                video = most.doVstupu(vystup)
            }
        }
        return Vysledek(hotove)
    }
}
