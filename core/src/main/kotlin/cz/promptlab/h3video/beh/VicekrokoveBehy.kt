package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.SbHudbaBuilder
import cz.promptlab.h3video.comfy.SbOstreniBuilder
import cz.promptlab.h3video.comfy.SbPostprodukceBuilder
import cz.promptlab.h3video.comfy.SbRegenBuilder
import cz.promptlab.h3video.data.SbOstreniZadani
import cz.promptlab.h3video.data.SbPostprodukceZadani
import cz.promptlab.h3video.data.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

object VicekrokoveBehy {

    const val MAX_POKUSU_HISTORIE = 25

    const val RAM_REGEN: Long = 30L * 1024L * 1024L * 1024L

    const val CHYBI_POSTPRODUKCE =
        "Na serveru chybí balík ComfyUI-PocketPostprodukce – nainstaluj ho v ComfyUI a restartuj server."

    interface CastiBehu {

        suspend fun odesliCast(wf: JSONObject): String

        suspend fun historie(promptId: String): JSONObject?

        suspend fun zajistiRam(odhad: Long, poznamka: String?)

        fun stav(cast: Int, casti: Int, spojeni: Boolean, zbyva: Double, poznamka: String?)

        fun hotovaPrace(prace: Double) {}

        fun rozliseni(text: String) {}
    }

    class HlavniKrok(val wf: JSONObject, val praceCelkem: Double? = null)

    private suspend fun filmExistuje(uzly: UzlyServeru, soubor: String, slozka: String) {
        val url = uzly.viewUrl(soubor, slozka, "output")
        if (withContext(Dispatchers.IO) { uzly.existuje(url) } == false) throw ComfyException(
            "film chybi", t("Film už na serveru není."),
        )
    }

    private suspend fun info(uzly: UzlyServeru, trida: String): JSONObject? =
        withContext(Dispatchers.IO) { runCatching { uzly.objectInfo(trida) }.getOrNull() }

    private suspend fun jmenoCasti(c: CastiBehu, pid: String, cteni: (JSONObject?) -> String?, cislo: Int): String {
        var jmeno: String? = null
        var pokus = 0
        while (jmeno == null && pokus++ < MAX_POKUSU_HISTORIE) {
            jmeno = cteni(c.historie(pid))
            if (jmeno == null) delay(2000L)
        }
        return jmeno ?: throw ComfyException("cast chybi", t("Část %d se na serveru neuložila.").format(cislo))
    }

    suspend fun ostreni(z: SbOstreniZadani, uzly: UzlyServeru, c: CastiBehu): HlavniKrok {
        val b = SbOstreniBuilder
        filmExistuje(uzly, z.soubor, z.slozka)
        val (w, h) = b.rozmery(z.rozmery)
        val plan = b.naplanuj(w, h, z.sekundy, z.zmereno)
        val potreba = listOf(b.RTX_CLASS, b.ULOZ_CLASS, b.SPOJ_CLASS) + if (plan.poCastech) listOf(b.SLICE_CLASS) else emptyList()
        potreba.forEach { trida ->
            if (info(uzly, trida) == null) throw ComfyException(
                "chybi $trida",
                when (trida) {
                    b.RTX_CLASS -> t("Na serveru chybí uzel RTX Video Super Resolution – nainstaluj balík comfyui_nvidia_rtx_nodes a restartuj ComfyUI.")
                    b.ULOZ_CLASS, b.SPOJ_CLASS -> t(SbHudbaBuilder.CHYBI_BALIK)
                    else -> t("Na serveru chybí uzel %s – aktualizuj ComfyUI.").format(trida)
                },
            )
        }
        c.rozliseni("${w}×$h → ${plan.vystupSirka}×${plan.vystupVyska}")
        val film = b.zVystupu(z.soubor, z.slozka)
        val prace = plan.casti.map { b.praceCasti(plan, it) }
        if (!plan.poCastech) {
            c.stav(0, plan.casti.size, false, prace.sum(), null)
            c.zajistiRam(plan.odhadCasti, null)
            return HlavniKrok(b.buildCely(film, plan.nasobek, z.prefix), prace.sum())
        }
        val hotove = mutableListOf<String>()
        plan.casti.forEachIndexed { i, cast ->
            val poznamka = t("Doostřuji – část %d ze %d").format(i + 1, plan.casti.size)
            c.stav(i, plan.casti.size, false, prace.drop(i).sum(), poznamka)
            c.zajistiRam(b.odhadBajtu(w, h, cast.snimku, plan.nasobek), poznamka)
            val pid = c.odesliCast(b.buildCast(film, cast, plan.nasobek))
            hotove += jmenoCasti(c, pid, b::ulozenaCast, i + 1)
            c.hotovaPrace(prace[i])
        }
        c.stav(plan.casti.size, plan.casti.size, true, 0.0, t("Spojuji části"))
        return HlavniKrok(b.buildSpojeni(film, hotove, z.prefix))
    }

    suspend fun regen(z: SbOstreniZadani, uzly: UzlyServeru, c: CastiBehu): HlavniKrok {
        val b = SbOstreniBuilder
        val r = SbRegenBuilder
        filmExistuje(uzly, z.soubor, z.slozka)
        val (w, h) = b.rozmery(z.rozmery)
        val potreba = listOf(r.ZVETSOVAC_CLASS, r.ZAMEK_CLASS, r.MATH_CLASS, b.ULOZ_CLASS, b.SPOJ_CLASS, b.SLICE_CLASS)
        potreba.forEach { trida ->
            if (info(uzly, trida) == null) throw ComfyException(
                "chybi $trida",
                when (trida) {
                    b.ULOZ_CLASS, b.SPOJ_CLASS -> t(SbHudbaBuilder.CHYBI_BALIK)
                    else -> t("Na serveru chybí uzel %s – aktualizuj ComfyUI.").format(trida)
                },
            )
        }
        val (vw, vh) = r.vystup(w, h)
        c.rozliseni("${w}×$h → ${vw}×$vh")
        val film = b.zVystupu(z.soubor, z.slozka)
        val casti = r.casti(z.sekundy, z.zmereno)

        if (casti.size > 1) {
            val umi = info(uzly, b.SPOJ_CLASS)?.optJSONObject("input")?.optJSONObject("optional")?.has("prekryv") == true
            if (!umi) throw ComfyException("spoj bez prekryvu", t(SbHudbaBuilder.CHYBI_BALIK))
        }
        val prace = casti.map { vw.toDouble() * vh * it.snimku / 1_000_000.0 }
        val hotove = mutableListOf<String>()
        casti.forEachIndexed { i, cast ->
            val poznamka = if (casti.size > 1) t("Regeneruji 2K – část %d ze %d").format(i + 1, casti.size) else t("Regeneruji 2K")
            c.stav(i, casti.size, false, prace.drop(i).sum(), poznamka)
            c.zajistiRam(RAM_REGEN, poznamka)
            val okno = cast.takeIf { casti.size > 1 }
            val pid = c.odesliCast(r.buildCast(film, okno, w, h, r.promptOkna(okno, z.repliky, z.prompt)))
            hotove += jmenoCasti(c, pid, r::ulozenaCast, i + 1)
            c.hotovaPrace(prace[i])
        }
        c.stav(casti.size, casti.size, true, 0.0, t("Spojuji části"))
        return HlavniKrok(r.buildSpojeni(film, hotove, z.prefix))
    }

    suspend fun postprodukce(z: SbPostprodukceZadani, uzly: UzlyServeru): HlavniKrok {
        val b = SbPostprodukceBuilder
        filmExistuje(uzly, z.soubor, z.slozka)
        val trida = when (z.druh) { b.DRUH_TITULKY -> b.TITULKY_CLASS; b.DRUH_RUCHY -> b.RUCHY_CLASS; else -> b.AKCE_CLASS }
        val info = info(uzly, trida) ?: throw ComfyException("chybi $trida", t(CHYBI_POSTPRODUKCE))

        if (z.druh == b.DRUH_AKCE && z.styl in b.AKCE_STYLY && z.styl != b.AKCE_NARAZ &&
            info.optJSONObject("input")?.optJSONObject("optional")?.has("styl") != true
        ) throw ComfyException("akce bez stylu", t(CHYBI_POSTPRODUKCE))
        val video = SbHudbaBuilder.zVystupu(z.soubor, z.slozka)
        return HlavniKrok(when (z.druh) {
            b.DRUH_TITULKY -> b.buildTitulky(video, z.styl, z.plan, z.zvukKoren)
            b.DRUH_RUCHY -> b.buildRuchy(video, z.seed, b.kontextRuchu(z.prompt))
            else -> b.buildAkce(video, z.plan, z.styl)
        })
    }

    suspend fun zajistiRam(
        klient: ComfyClient,
        odhad: Long,
        poznamka: String?,
        hlas: (text: String?, faze: FazeRam) -> Unit,
    ) {
        val b = SbOstreniBuilder
        while (true) {
            val uloh = withContext(Dispatchers.IO) { klient.pocetUloh() }
            if (uloh == 0) break
            hlas(t("Čekám, až server dokončí jiné úlohy"), FazeRam.FRONTA)
            delay(5000L)
        }
        var uvolneno = false
        for (pokus in 0 until 3) {
            val stats = withContext(Dispatchers.IO) { runCatching { klient.systemStats() }.getOrNull() }
            val volno = stats?.let { ComfyClient.ramZe(it) }?.first
            if (volno != null && b.staci(volno, odhad)) {
                if (poznamka != null) hlas(poznamka, FazeRam.STACI)
                return
            }

            if (stats != null && ComfyClient.smiUvolnit(stats) && !uvolneno) {
                hlas(t("Uvolňuji paměť serveru"), FazeRam.UVOLNUJI)
                withContext(Dispatchers.IO) { klient.freeMemory() }
                uvolneno = true
            }
            delay(3000L * (pokus + 1))
        }
        val volno = withContext(Dispatchers.IO) {
            runCatching { ComfyClient.ramZe(klient.systemStats())?.first }.getOrNull()
        }
        if (volno != null && b.staci(volno, odhad)) return
        throw ComfyException(
            "malo ram",
            if (volno == null) t("Nepodařilo se zjistit volnou paměť počítače, doostření se nespustí.")
            else t("Na počítači je volných jen %s GB RAM, doostření potřebuje %s GB. Zavři, co paměť drží, a zkus to znovu.")
                .format(b.gb(volno), b.gb(b.potreba(odhad))),
        )
    }

    enum class FazeRam { FRONTA, UVOLNUJI, STACI }
}
