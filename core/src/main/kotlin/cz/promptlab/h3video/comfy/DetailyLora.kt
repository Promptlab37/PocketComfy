package cz.promptlab.h3video.comfy

object DetailyLora {
    const val SOUBOR = "Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors"
    const val TRIDA = "MiniMaxH3TurboLoRA"
    const val ODKAZ =
        "https://huggingface.co/Jacob121294/h3-restore-enhance-improve-lora/resolve/main/$SOUBOR"

    const val MIN = 0.3f
    const val MAX = 1.5f
    const val VYCHOZI = 1.0f

    fun sila(v: Float): Double = Math.round(v.coerceIn(MIN, MAX) * 100.0) / 100.0
}
