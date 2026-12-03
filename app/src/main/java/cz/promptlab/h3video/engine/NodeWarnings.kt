package cz.promptlab.h3video.engine

object NodeWarnings {

    private val NESKODNE = listOf(
        Regex("""lora .*img_in\.weight shape .* is invalid for input of size""", RegexOption.IGNORE_CASE),
        Regex("""clip missing: \['text_projection\.weight'\]""", RegexOption.IGNORE_CASE),
        Regex("""Missing weight for layer model\.lm_head""", RegexOption.IGNORE_CASE),
        Regex("""No VAE weights detected, VAE not initalized""", RegexOption.IGNORE_CASE),
        Regex("""unet missing: \['__ming_image__'\]""", RegexOption.IGNORE_CASE),
    )

    fun jeNeskodna(hlaska: String): Boolean = NESKODNE.any { it.containsMatchIn(hlaska) }

    fun filtruj(hlasky: List<String>): List<String> = hlasky.filterNot { jeNeskodna(it) }
}
