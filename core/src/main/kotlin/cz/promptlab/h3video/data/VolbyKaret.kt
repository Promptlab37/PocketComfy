package cz.promptlab.h3video.data

import cz.promptlab.h3video.comfy.T2iModel

class Volba(
    val karta: Mode,

    val jmeno: String,
    private val nazev: () -> String,
    val sablony: List<String> = emptyList(),
    val soubory: List<String> = emptyList(),
) {
    val klic: String get() = VolbyKaret.klic(karta, jmeno)
    val title: String get() = nazev()
}

object VolbyKaret {

    fun klic(karta: Mode, jmeno: String): String = "${karta.name}.$jmeno"

    val VSECHNY: List<Volba> by lazy {
        buildList {
            MusicMotor.entries.forEach { m ->
                add(Volba(Mode.MUSIC, m.name, { m.title }, listOf(
                    when (m) {
                        MusicMotor.YUE2 -> "workflow_yue2_music"
                        MusicMotor.ACE_FLASH -> "workflow_ace_music_flash"
                    }
                )))
            }
            SwapMotor.entries.forEach { m ->
                add(Volba(Mode.FACESWAP, m.name, { m.title }, listOf(
                    if (m == SwapMotor.QWEN21) "workflow_qwen21_faceswap" else "workflow_ace_faceswap"
                )))
            }
            EditMotor.entries.forEach { m ->

                if (m == EditMotor.H3IMAGE) add(Volba(Mode.EDIT, m.name, { m.nazev }, soubory = listOf(
                    cz.promptlab.h3video.comfy.H3ImageBuilder.UNET,
                    cz.promptlab.h3video.comfy.H3ImageBuilder.CLIP,
                    cz.promptlab.h3video.comfy.H3ImageBuilder.VAE,
                )))
                else add(Volba(Mode.EDIT, m.name, { m.nazev }, listOf(
                    when (m) {
                        EditMotor.QWEN21 -> "workflow_qwen21_edit"
                        EditMotor.KLEIN -> "workflow_flux2_klein_edit"

                        EditMotor.FLUX3 -> "workflow_flux3_klein_t2i"
                        EditMotor.H3IMAGE -> error("H3 Image nemá šablonu")
                        EditMotor.SENSENOVA -> "workflow_sensenova_edit"
                        EditMotor.MING -> "workflow_ming_edit"
                    }
                )))
            }
            T2iModel.NABIDKA.filter { it != T2iModel.H3IMAGE }.forEach { m ->
                val sablona = when (m) {
                    T2iModel.QWEN21 -> "workflow_qwen21_t2i"
                    T2iModel.FLUX3 -> "workflow_flux3_klein_t2i"
                    T2iModel.KLEIN -> "workflow_flux2_klein_t2i"
                    T2iModel.ERNIE -> "workflow_ernie_t2i"
                    T2iModel.SENSENOVA -> "workflow_sensenova_t2i"
                    T2iModel.MING -> "workflow_ming_t2i"
                    T2iModel.H3IMAGE -> error("H3 Image nemá šablonu")

                    T2iModel.STORYBOARD -> error("Storyboard není v nabídce karty Obrázek")
                }
                add(Volba(Mode.IMAGE, m.name, { t(m.stitek) }, listOf(sablona)))
            }

            add(Volba(Mode.SBLIST, T2iModel.STORYBOARD.name, { t(T2iModel.STORYBOARD.stitek) }, soubory = listOf(
                cz.promptlab.h3video.comfy.SbListBuilder.UNET,
                cz.promptlab.h3video.comfy.SbListBuilder.CLIP,
                cz.promptlab.h3video.comfy.SbListBuilder.VAE,
            )))

            val h3Soubory = listOf(
                cz.promptlab.h3video.comfy.H3ImageBuilder.UNET,
                cz.promptlab.h3video.comfy.H3ImageBuilder.CLIP,
                cz.promptlab.h3video.comfy.H3ImageBuilder.VAE,
            )
            add(Volba(Mode.IMAGE, T2iModel.H3IMAGE.name, { "MiniMax H3 Image" }, soubory = h3Soubory))
            add(Volba(Mode.SBLIST, T2iModel.H3IMAGE.name, { "MiniMax H3 Image" }, soubory = h3Soubory))
            InpaintModel.entries.forEach { m ->
                add(Volba(Mode.INPAINT, m.name, { m.title }, listOf(
                    when (m) {
                        InpaintModel.FILL -> "workflow_inpaint_fill"
                        InpaintModel.KLEIN -> "workflow_inpaint_klein"
                        InpaintModel.QWEN21 -> "workflow_inpaint_qwen21"
                    }
                )))
            }
            UpscaleMetoda.entries.forEach { m ->
                add(Volba(Mode.UPSCALE, m.name, { t(m.stitek) }, listOf(
                    when (m) {
                        UpscaleMetoda.SEEDVR2 -> "workflow_seedvr2_upscale"
                        UpscaleMetoda.DLSS -> "workflow_dlss_enhance"
                        UpscaleMetoda.CHYTRE -> "workflow_smart_upscale"
                        UpscaleMetoda.REALNA -> "workflow_realfoto"
                        UpscaleMetoda.KANDINSKY -> "workflow_kandinsky_sr"
                    }
                ), when (m) {
                    UpscaleMetoda.REALNA -> listOf("depth_anything_3_mono_large.safetensors")
                    UpscaleMetoda.KANDINSKY -> listOf("kandinsky_imagesr_2.0.safetensors", "ae.safetensors")
                    else -> emptyList()
                }))
            }
            Model3dMotor.entries.forEach { m ->

                add(Volba(Mode.MODEL3D, m.name, { m.nazev }, listOf("workflow_trellis2"),
                    if (m != Model3dMotor.TRELLIS) listOf(m.unet, m.clipVision).filter { it.isNotBlank() }
                    else emptyList()))
            }

            add(Volba(Mode.UPRAVA_VIDEA, UPRAVA_PREMALOVAT, { UpravaRezim.PREMALOVAT.title }))
            add(Volba(Mode.UPRAVA_VIDEA, UPRAVA_POSTAVA_SCAIL,
                { UpravaRezim.POSTAVA.title + " · " + PostavaMotor.SCAIL.title }, listOf("workflow_scail_postava")))
            add(Volba(Mode.UPRAVA_VIDEA, UPRAVA_POSTAVA_H3,
                { UpravaRezim.POSTAVA.title + " · " + PostavaMotor.H3.title },
                soubory = listOf(UpravaScene.SWAP_LORA)))
            add(Volba(Mode.UPRAVA_VIDEA, UpravaRezim.PREDLOHA.name, { UpravaRezim.PREDLOHA.title }, listOf("workflow_h3_controlnet")))
            add(Volba(Mode.UPRAVA_VIDEA, UpravaRezim.ZADANI.name, { UpravaRezim.ZADANI.title }, listOf("workflow_bernini_edit")))
            add(Volba(Mode.UPRAVA_VIDEA, UpravaRezim.HLAS.name, { UpravaRezim.HLAS.title }))

            add(Volba(Mode.UPRAVA_VIDEA, UpravaRezim.RYCHLOST.name, { UpravaRezim.RYCHLOST.title }, listOf("workflow_interpolace")))
            VylepseniRezim.entries.forEach { r ->
                add(Volba(Mode.VYLEPSENI_VIDEA, r.name, { r.title },
                    if (r == VylepseniRezim.ZPLYNULIT) listOf("workflow_interpolace") else emptyList(),
                    soubory = if (r == VylepseniRezim.OBNOVIT) listOf(
                        cz.promptlab.h3video.comfy.ObnovaDetailuBuilder.TURBO_LORA, cz.promptlab.h3video.comfy.DetailyLora.SOUBOR,
                    ) else emptyList()))
            }
            PohybRezim.entries.forEach { r ->
                add(Volba(Mode.POHYB, r.name, { r.title },
                    listOf(if (r == PohybRezim.HUDBA) "workflow_dance_wan" else "workflow_wan_animate2")))
            }
            LongMmModel.entries.forEach { m ->
                add(Volba(Mode.LONGMM, m.name, { m.title }, soubory = listOfNotNull(
                    m.unet.takeIf { it.isNotBlank() }, m.lora.takeIf { it.isNotBlank() }
                )))
            }
        }
    }

    const val UPRAVA_PREMALOVAT = "PREMALOVAT"
    const val UPRAVA_POSTAVA_SCAIL = "POSTAVA_SCAIL"
    const val UPRAVA_POSTAVA_H3 = "POSTAVA_H3"

    fun proKartu(karta: Mode): List<Volba> = VSECHNY.filter { it.karta == karta }

    fun ucinneSkryte(skryteKarty: Set<Mode>, skryteVolby: Set<String>): Set<Mode> =
        skryteKarty + VSECHNY.groupBy { it.karta }
            .filter { (_, volby) -> volby.all { it.klic in skryteVolby } }.keys

    fun jeSkryta(karta: Mode, jmeno: String, skryteVolby: Set<String>): Boolean =
        klic(karta, jmeno) in skryteVolby

    fun <T> viditelne(karta: Mode, vse: List<T>, skryteVolby: Set<String>, jmeno: (T) -> String): List<T> =
        vse.filter { !jeSkryta(karta, jmeno(it), skryteVolby) }

    fun upravaRezimy(skryteVolby: Set<String>): List<UpravaRezim> = UpravaRezim.entries.filter { r ->
        when (r) {
            UpravaRezim.POSTAVA -> postavaMotory(skryteVolby).isNotEmpty()
            else -> !jeSkryta(Mode.UPRAVA_VIDEA, r.name, skryteVolby)
        }
    }

    fun postavaMotory(skryteVolby: Set<String>): List<PostavaMotor> = PostavaMotor.entries.filter { m ->
        !jeSkryta(Mode.UPRAVA_VIDEA, if (m == PostavaMotor.SCAIL) UPRAVA_POSTAVA_SCAIL else UPRAVA_POSTAVA_H3, skryteVolby)
    }
}
