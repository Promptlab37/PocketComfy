package cz.promptlab.h3video.comfy

object WorkflowBuilder {

    const val N_UNET_FL2VA = "8"
    const val N_CLIP = "12"
    const val N_VAE_VIDEO = "14"
    const val N_VAE_AUDIO = "16"
    const val N_WIDTH = "26"
    const val N_HEIGHT = "27"
    const val N_DURATION = "28"
    const val N_SEED = "30"
    const val N_SAMPLER = "31"
    const val N_SCHEDULER = "32"
    const val N_VIDEO_OUT = "1980"
    const val N_LORA = "1981"
    const val N_COND = "1983"
    const val N_RESOLUTION = "1987"
    const val N_SAGE = "1990"
    const val N_SHIFT = "2000:1988"
    const val N_SPECTRUM = "2000:1989"
    const val N_DECODE_VIDEO = "2057:2050"
    const val N_SAMPLING = "2057:2051"
    const val N_DECODE_AUDIO = "2057:2052"
    const val N_GUIDER = "2057:2053"
    const val N_FRAMES = "2057:2054"
    const val N_SWITCH_W = "2057:2055"
    const val N_SWITCH_H = "2057:2056"

    const val N_TEACACHE = "3080"

    fun reportsSteps(node: String?): Boolean = node == N_SAMPLING

    fun stageFor(node: String?): Stage = when (node) {
        null -> Stage.FINISHING
        N_UNET_FL2VA, N_CLIP, N_VAE_VIDEO, N_VAE_AUDIO -> Stage.MODELS
        N_LORA, N_SAGE, N_SHIFT, N_SPECTRUM, N_TEACACHE -> Stage.MODELS
        N_WIDTH, N_HEIGHT, N_DURATION, N_FRAMES, N_RESOLUTION,
        N_SWITCH_W, N_SWITCH_H -> Stage.REFERENCES
        N_COND -> Stage.ENCODING
        N_SCHEDULER, N_GUIDER, N_SEED, N_SAMPLER -> Stage.ENCODING
        N_SAMPLING -> Stage.SAMPLING
        N_DECODE_AUDIO, N_DECODE_VIDEO -> Stage.DECODING
        N_VIDEO_OUT -> Stage.MUXING
        else -> Stage.SAMPLING
    }

    fun rangeFor(node: String?): Pair<Float, Float> = when (node) {
        N_UNET_FL2VA, N_CLIP, N_VAE_VIDEO, N_VAE_AUDIO -> 0.00f to 0.03f
        N_LORA, N_SAGE, N_SHIFT, N_SPECTRUM, N_TEACACHE -> 0.03f to 0.04f
        N_WIDTH, N_HEIGHT, N_DURATION, N_FRAMES, N_RESOLUTION,
        N_SWITCH_W, N_SWITCH_H -> 0.05f to 0.055f
        N_COND -> 0.055f to 0.075f
        N_SCHEDULER, N_GUIDER, N_SEED, N_SAMPLER -> 0.075f to 0.08f
        N_SAMPLING -> 0.08f to 0.86f

        N_DECODE_AUDIO -> 0.86f to 0.87f
        N_DECODE_VIDEO -> 0.87f to 0.89f
        N_VIDEO_OUT -> 0.89f to 0.90f
        else -> 0.08f to 0.86f
    }
}

enum class Stage(val title: String, val detail: String) {

    STARTING("Probouzím ComfyUI", "Server na počítači ještě naskakuje"),
    UPLOADING("Odesílám obrázky", "Nahrávám podklady do ComfyUI"),
    QUEUED("Ve frontě", "Čekám, až se uvolní grafická karta"),
    MODELS("Načítám modely", "MiniMax H3 + textový enkodér"),
    REFERENCES("Připravuji podklady", "Načítám obrázky a rozměry"),
    ENCODING("Zpracovávám prompt", "Model si čte zadání"),
    SAMPLING("Generuji video", "Nejdelší část – obraz i zvuk najednou"),
    DECODING("Dekóduji obraz a zvuk", "Převádím latentní data na snímky"),
    MUXING("Skládám video", "Spojuji obraz se zvukem"),

    DOWNLOADING("Přebírám video", "Přenáším ho z počítače do Galerie aplikace"),
    FINISHING("Dokončuji", "Ještě chvilku"),
}
