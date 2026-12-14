package cz.promptlab.h3video.beh

import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.data.AioScene
import cz.promptlab.h3video.data.AngleScene
import cz.promptlab.h3video.data.AnimateScene
import cz.promptlab.h3video.data.DanceScene
import cz.promptlab.h3video.data.FaceSwapScene
import cz.promptlab.h3video.data.GenParams
import cz.promptlab.h3video.data.H3ImageScene
import cz.promptlab.h3video.data.ImageEditScene
import cz.promptlab.h3video.data.InpaintScene
import cz.promptlab.h3video.data.LongMmScene
import cz.promptlab.h3video.data.LongScene
import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.Model3dScene
import cz.promptlab.h3video.data.MusicScene
import cz.promptlab.h3video.data.PrevisScene
import cz.promptlab.h3video.data.RestoreScene
import cz.promptlab.h3video.data.SbDialogy
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbHudbaZadani
import cz.promptlab.h3video.data.SbOstreniZadani
import cz.promptlab.h3video.data.SbPostprodukceZadani
import cz.promptlab.h3video.data.SbTvareListu
import cz.promptlab.h3video.data.TalkFilm
import cz.promptlab.h3video.data.UpravaScene
import cz.promptlab.h3video.data.UpscaleScene
import cz.promptlab.h3video.data.VylepseniScene
import org.json.JSONObject
import java.io.File

data class ZadaniBehu(
    val params: GenParams,

    val t2i: Boolean = false,

    val sbSpoustece: List<String> = emptyList(),

    val talkRefMods: List<String> = emptyList(),
    val aioScene: AioScene? = null,
    val editScene: ImageEditScene? = null,
    val upscaleScene: UpscaleScene? = null,
    val musicScene: MusicScene? = null,
    val restoreScene: RestoreScene? = null,
    val angleScene: AngleScene? = null,
    val swapScene: FaceSwapScene? = null,
    val inpaintScene: InpaintScene? = null,
    val longScene: LongScene? = null,
    val model3dScene: Model3dScene? = null,
    val danceScene: DanceScene? = null,
    val longMmScene: LongMmScene? = null,
    val animateScene: AnimateScene? = null,
    val interpScene: VylepseniScene? = null,
    val scailScene: UpravaScene? = null,
    val cnScene: UpravaScene? = null,
    val berniniScene: UpravaScene? = null,
    val sbFilmScene: SbFilmScene? = null,
    val sbHudba: SbHudbaZadani? = null,
    val sbOstreni: SbOstreniZadani? = null,
    val sbPost: SbPostprodukceZadani? = null,
    val previsScene: PrevisScene? = null,
    val hlasScene: UpravaScene? = null,
    val talkFilm: TalkFilm.Beh? = null,
    val h3ImageScene: H3ImageScene? = null,

    val rychlostScene: UpravaScene? = null,
) {

    val sbListRun: Boolean
        get() = t2i && cz.promptlab.h3video.comfy.T2iModel.zId(params.zimageModel) ==
            cz.promptlab.h3video.comfy.T2iModel.STORYBOARD

    val sablonaBalicku: String?
        get() = when {
            editScene != null || h3ImageScene != null || upscaleScene != null || t2i || musicScene != null ||
                restoreScene != null || swapScene != null || inpaintScene != null || longScene != null ||
                longMmScene != null || sbFilmScene != null || talkFilm != null || sbHudba != null ||
                model3dScene != null || animateScene != null || interpScene != null ||
                hlasScene != null || scailScene != null || cnScene != null || previsScene != null ||
                berniniScene != null || rychlostScene != null -> null
            aioScene != null -> aioScene.sablona.takeIf { it.isNotEmpty() }
            params.mode == Mode.TALK -> "r2v.json"
            else -> null
        }

    val jedeNaAio: Boolean get() = aioScene != null || (params.mode == Mode.TALK && talkFilm == null)

    val celaKarta: Boolean
        get() = model3dScene != null || longScene != null || danceScene != null ||
            animateScene != null || scailScene != null || cnScene != null || previsScene != null ||
            berniniScene != null || longMmScene != null || sbFilmScene != null || talkFilm != null ||
            sbHudba != null || sbListRun || sbOstreni != null || musicScene != null || h3ImageScene != null

    fun stopy(existuje: (File) -> Boolean = { it.exists() }): List<SbDialogy.Stopa> =
        talkFilm?.stopy ?: sbFilmScene?.let { SbDialogy.planuj(it, existuje = existuje) }.orEmpty()
}

data class NahraneSoubory(

    val obrazky: List<String> = emptyList(),

    val video: String? = null,
    val hudbaPredloha: String = "",
    val danceHudba: String = "",
    val animateVideo: String = "",
    val interpVideo: String = "",
    val hlasVideo: String = "",
    val hlasUkazka: String = "",
    val scailVideo: String = "",
    val cnVideo: String = "",
    val berniniVideo: String = "",

    val talkZvuky: List<String> = emptyList(),

    val sbNahravky: Map<File, String> = emptyMap(),

    val rychlostVideo: String = "",
)

class HotovyGraf(
    val graf: JSONObject,
    val seed: Long,

    val planovaneKroky: Int,

    val tridyUzlu: Map<String, String>,

    val vylepseneZadani: String?,
)

interface UzlyServeru {

    fun objectInfo(trida: String): JSONObject?
    fun loraNames(): List<String>
    fun loraMetadata(jmeno: String): JSONObject?

    fun existuje(url: String): Boolean?
    fun viewUrl(soubor: String, slozka: String, typ: String): String
}

class KomfyUzly(val klient: ComfyClient) : UzlyServeru {
    override fun objectInfo(trida: String): JSONObject? = klient.objectInfo(trida)
    override fun loraNames(): List<String> = klient.loraNames()
    override fun loraMetadata(jmeno: String): JSONObject? = klient.loraMetadata(jmeno)
    override fun existuje(url: String): Boolean? = klient.existuje(url)
    override fun viewUrl(soubor: String, slozka: String, typ: String): String = klient.viewUrl(soubor, slozka, typ)
}

interface PlatformaBehu {

    suspend fun navrhAPockej(wf: JSONObject, postup: Float): String

    fun faze(poznamka: String?, postup: Float?)

    fun konecPredkroku() {}

    fun vylepseniPreskoceno(text: String) {}

    fun rozmeryObrazku(f: File): Pair<Int, Int>?

    suspend fun hlavyNaListu(scena: SbFilmScene, jmena: List<String>): List<SbTvareListu.Hlava> = emptyList()
}
