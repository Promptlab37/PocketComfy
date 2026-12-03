package cz.promptlab.h3video.data

object PrerusitPrepis {
    fun bezpecne(tridy: Set<String>): Boolean =
        tridy.isNotEmpty() && tridy.none { it.contains("llama", ignoreCase = true) || it.contains("PromptWriter8B") }
}
