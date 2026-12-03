package cz.promptlab.h3video.comfy

import android.content.Context
import cz.promptlab.h3video.data.AnimateScene
import cz.promptlab.h3video.data.Aspect
import cz.promptlab.h3video.data.DanceScene
import cz.promptlab.h3video.data.EditLora
import cz.promptlab.h3video.data.ImageEditScene
import cz.promptlab.h3video.data.InpaintModel
import cz.promptlab.h3video.data.InpaintScene
import cz.promptlab.h3video.data.LongMmScene
import cz.promptlab.h3video.data.LoraEntry
import cz.promptlab.h3video.data.LtxRezim
import cz.promptlab.h3video.data.LtxScene
import cz.promptlab.h3video.data.Model3dScene
import cz.promptlab.h3video.data.MusicScene
import cz.promptlab.h3video.data.Pozornost
import cz.promptlab.h3video.data.PrevisScene
import cz.promptlab.h3video.data.SwapMotor
import cz.promptlab.h3video.data.UpravaScene
import cz.promptlab.h3video.data.UpscaleScene
import cz.promptlab.h3video.data.VylepseniScene
import cz.promptlab.h3video.data.rozmerObrazku
import org.json.JSONObject

@Suppress("UNUSED_PARAMETER")
fun AngleBuilder.build(
    ctx: Context, seed: Long, images: List<String>,
    azimut: Int, vyska: Int, odstup: Int, sila: Float = 1f,
): JSONObject = build(seed, images, azimut, vyska, odstup, sila)

@Suppress("UNUSED_PARAMETER")
fun AnimateBuilder.build(ctx: Context, scene: AnimateScene, seed: Long, fotka: String, video: String): JSONObject =
    build(scene, seed, fotka, video)

@Suppress("UNUSED_PARAMETER")
fun BerniniBuilder.build(ctx: Context, scene: UpravaScene, seed: Long, video: String, reference: String?): JSONObject =
    build(scene, seed, video, reference)

@Suppress("UNUSED_PARAMETER")
fun DanceBuilder.build(ctx: Context, scene: DanceScene, seed: Long, fotka: String, hudba: String): JSONObject =
    build(scene, seed, fotka, hudba)

@Suppress("UNUSED_PARAMETER")
fun DlssBuilder.build(ctx: Context, scene: UpscaleScene, images: List<String>): JSONObject = build(scene, images)

@Suppress("UNUSED_PARAMETER")
fun FaceSwapBuilder.build(
    ctx: Context, motor: SwapMotor, seed: Long, images: List<String>, telo: Boolean = false,
): JSONObject = build(motor, seed, images, telo)

@Suppress("UNUSED_PARAMETER")
fun Flux3Pup.systemovy(ctx: Context, klic: String): String = systemovy(klic)

@Suppress("UNUSED_PARAMETER")
fun H3ControlNetBuilder.build(
    ctx: Context, scene: UpravaScene, seed: Long, video: String, pozornost: Pozornost = Pozornost.SAGE,
): JSONObject = build(scene, seed, video, pozornost)

@Suppress("UNUSED_PARAMETER")
fun H3ControlNetBuilder.buildPrevis(
    ctx: Context, scene: PrevisScene, seed: Long, fotky: List<String>, pozornost: Pozornost = Pozornost.SAGE,
): JSONObject = buildPrevis(scene, seed, fotky, pozornost)

@Suppress("UNUSED_PARAMETER")
fun InpaintBuilder.build(
    ctx: Context, model: InpaintModel, prompt: String, seed: Long, images: List<String>,
    lora: String = "", loraSila: Float = 0.9f, sila: Float = 1f,
): JSONObject = build(model, prompt, seed, images, lora, loraSila, sila)

@Suppress("UNUSED_PARAMETER")
fun InpaintBuilder.buildOdstraneni(ctx: Context, seed: Long, images: List<String>): JSONObject =
    buildOdstraneni(seed, images)

@Suppress("UNUSED_PARAMETER")
fun InpaintBuilder.buildRozsireni(ctx: Context, scene: InpaintScene, seed: Long, images: List<String>): JSONObject {
    val (w, h) = rozmerObrazku(scene.source)
    return buildRozsireni(scene, seed, images, w, h)
}

@Suppress("UNUSED_PARAMETER")
fun InterpolaceBuilder.build(ctx: Context, scene: VylepseniScene, video: String): JSONObject = build(scene, video)

@Suppress("UNUSED_PARAMETER")
fun KleinEditBuilder.build(ctx: Context, scene: ImageEditScene, seed: Long, images: List<String>): JSONObject =
    build(scene, seed, images)

@Suppress("UNUSED_PARAMETER")
fun LongMmBuilder.buildPrvni(ctx: Context, scene: LongMmScene, seed: Long, reference: List<String>): JSONObject =
    buildPrvni(scene, seed, reference)

@Suppress("UNUSED_PARAMETER")
fun LongMmBuilder.buildDalsi(
    ctx: Context, scene: LongMmScene, seed: Long, zdroj: String, reference: List<String>,
): JSONObject = buildDalsi(scene, seed, zdroj, reference)

@Suppress("UNUSED_PARAMETER")
fun Ltx25Builder.build(ctx: Context, scene: LtxScene, seed: Long, obrazek: String, zvuk: String): JSONObject =
    build(scene, seed, obrazek, zvuk)

@Suppress("UNUSED_PARAMETER")
fun Ltx25Builder.encoderZPredlohy(ctx: Context, rezim: LtxRezim): String = encoderZPredlohy(rezim)

@Suppress("UNUSED_PARAMETER")
fun Qwen21EditBuilder.build(ctx: Context, scene: ImageEditScene, seed: Long, images: List<String>): JSONObject =
    build(scene, seed, images)

@Suppress("UNUSED_PARAMETER")
fun Qwen21Vylepsovac.system(ctx: Context, uprava: Boolean): String = system(uprava)

@Suppress("UNUSED_PARAMETER")
fun RestoreBuilder.build(
    ctx: Context, seed: Long, images: List<String>, pokyn: String = "",
    doostrit: Boolean = false, nasobek: String = "1x", verne: Boolean = true,
): JSONObject = build(seed, images, pokyn, doostrit, nasobek, verne)

@Suppress("UNUSED_PARAMETER")
fun ScailBuilder.build(ctx: Context, scene: UpravaScene, seed: Long, fotka: String, video: String): JSONObject =
    build(scene, seed, fotka, video)

@Suppress("UNUSED_PARAMETER")
fun SeedVr2Builder.build(ctx: Context, scene: UpscaleScene, seed: Long, images: List<String>): JSONObject =
    build(scene, seed, images)

@Suppress("UNUSED_PARAMETER")
fun ThreeStepBuilder.template(ctx: Context): String = template()

@Suppress("UNUSED_PARAMETER")
fun ThreeStepBuilder.build(
    ctx: Context, prompt: String, sekundy: Double, aspect: Aspect, seed: Long,
    rychlaPozornost: Boolean = true, lory: List<LoraEntry> = emptyList(),
    reference: List<String> = emptyList(), nastaveni: ThreeStepBuilder.Nastaveni = ThreeStepBuilder.Nastaveni(),
): JSONObject = build(prompt, sekundy, aspect, seed, rychlaPozornost, lory, reference, nastaveni)

@Suppress("UNUSED_PARAMETER")
fun Trellis2Builder.build(
    ctx: Context, scene: Model3dScene, seed: Long, images: List<String>, uklidVram: Boolean = false,
): JSONObject = build(scene, seed, images, uklidVram)

@Suppress("UNUSED_PARAMETER")
fun Yue2MusicBuilder.build(ctx: Context, scene: MusicScene, seed: Long, predloha: String = ""): JSONObject =
    build(scene, seed, predloha)

@Suppress("UNUSED_PARAMETER")
fun SmartUpscaleBuilder.build(ctx: Context, scene: UpscaleScene, seed: Long, images: List<String>): JSONObject =
    build(scene, seed, images)

@Suppress("UNUSED_PARAMETER")
fun ZImageBuilder.build(
    ctx: Context, prompt: String, aspect: Aspect, seed: Long,
    model: String = "",
    userLoras: List<EditLora> = emptyList(), kroky: Int = 0, cfg: Float = 0f,
    qwen2k: Boolean = false, qwenDetailer: Boolean = false, flux3Pup: Boolean = false,
    flux3Encoder: String? = null, flux3PupOdvazany: Pair<String, String>? = null,
    sensenova: SenseNovaBuilder.Volby = SenseNovaBuilder.Volby(),
): JSONObject = build(
    prompt, aspect, seed, model,
    userLoras, kroky, cfg, qwen2k, qwenDetailer, flux3Pup, flux3Encoder, flux3PupOdvazany, sensenova,
)
