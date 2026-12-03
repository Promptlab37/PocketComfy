package cz.promptlab.h3video.data

object NahledZadani {

    private val ODDILY = listOf(
        "subject_definitions:", "summary:", "retention_analysis:", "detailed_description:",
        "overall_soundscape:", "non_diegetic_music:",
    )

    fun popis(zadani: String): String {
        val od = zadani.indexOf("detailed_description:")
        if (od < 0) return zadani.trim()
        val zbytek = zadani.substring(od + "detailed_description:".length)
        val konec = ODDILY.mapNotNull { o -> zbytek.indexOf(o).takeIf { it >= 0 } }.minOrNull() ?: zbytek.length
        return zbytek.substring(0, konec).trim()
    }

    fun zUseku(zadani: List<String>): String? {
        val casti = zadani.map(::popis).filter { it.isNotBlank() }
        if (casti.isEmpty()) return null
        if (casti.size == 1) return casti[0]
        return casti.mapIndexed { i, c -> t("Úsek %d").format(i + 1) + "\n" + c }.joinToString("\n\n")
    }
}
