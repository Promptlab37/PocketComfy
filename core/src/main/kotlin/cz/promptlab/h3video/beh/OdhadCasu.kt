package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.VideoItem
import cz.promptlab.h3video.data.t

object OdhadCasu {

    const val MAX_BEHU = 5
    const val MIN_BEHU = 2

    data class Beh(val sekund: Int, val delka: Float = 0f)

    fun volba(z: ZadaniBehu): String {
        val p = z.params
        val volba = when {
            z.musicScene != null -> z.musicScene.motor.name
            z.swapScene != null -> z.swapScene.motor.name
            z.editScene != null -> z.editScene.motor.name
            z.h3ImageScene != null -> "H3IMAGE"
            z.inpaintScene != null -> z.inpaintScene.model.name + "." + z.inpaintScene.rezim.name
            z.upscaleScene != null -> z.upscaleScene.metoda.name
            z.model3dScene != null -> z.model3dScene.motor.name
            z.longMmScene != null -> z.longMmScene.model.name
            z.sbFilmScene != null -> z.sbFilmScene.model.name
            z.interpScene != null -> z.interpScene.rezim.name
            z.scailScene != null -> "SCAIL"
            z.cnScene != null -> "PREDLOHA"
            z.berniniScene != null -> "ZADANI"
            z.hlasScene != null -> "HLAS"
            z.rychlostScene != null -> "RYCHLOST"
            z.aioScene != null -> p.profile.name + "." + z.aioScene.mode.name
            z.t2i -> p.zimageModel
            z.restoreScene != null || z.angleScene != null || z.danceScene != null || z.animateScene != null ||
                z.longScene != null || z.previsScene != null || z.sbHudba != null || z.sbOstreni != null ||
                z.sbPost != null -> ""
            else -> p.profile.name
        }
        return p.mode.name + "|" + volba
    }

    fun delka(z: ZadaniBehu): Float = when {
        z.musicScene != null -> z.params.seconds.toFloat()
        z.aioScene != null && z.params.mode == Mode.ALLINONE -> z.aioScene.seconds
        z.params.mode == Mode.THREESTEP -> z.params.realSeconds
        else -> 0f
    }

    fun behy(historie: List<VideoItem>, volba: String): List<Beh> =
        if (volba.isBlank()) emptyList()
        else historie.asSequence()
            .filter { it.volba == volba && it.tookSeconds > 0 }
            .sortedByDescending { it.createdAt }
            .take(MAX_BEHU)
            .map { Beh(it.tookSeconds, if (it.isImage) 0f else it.seconds) }
            .toList()

    fun odhad(behy: List<Beh>, delka: Float = 0f): Int? {
        val posledni = behy.filter { it.sekund > 0 }.take(MAX_BEHU)
        if (posledni.size < MIN_BEHU) return null
        val skalovat = delka > 0f && posledni.all { it.delka > 0f }
        val casy = posledni.map { if (skalovat) it.sekund * (delka / it.delka).toDouble() else it.sekund.toDouble() }.sorted()
        val n = casy.size
        val median = if (n % 2 == 1) casy[n / 2] else (casy[n / 2 - 1] + casy[n / 2]) / 2.0
        return Math.round(median).toInt().coerceAtLeast(1)
    }

    fun text(sekund: Int): String =
        if (sekund < 90) t("Obvykle asi %d s").format(maxOf(5, Math.round(sekund / 5.0).toInt() * 5))
        else t("Obvykle asi %d min").format(Math.round(sekund / 60.0).toInt())
}
