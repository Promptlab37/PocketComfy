package cz.promptlab.h3video.data

object SbHudbaVeVideu {

    private val SEKCE = Regex("""(?m)^[ \t]*non_diegetic_music:""")
    private val DALSI = Regex("""(?m)^[ \t]*(subject_definitions|summary|retention_analysis|detailed_description|overall_soundscape):""")
    private val NASTROJ = Regex(
        """(?i)\b(?:(?:solo|grand|soft|gentle|tender|light|delicate|tinkling|warm|lone|single)\s+)*""" +
            """(?:piano|klav[íi]r\p{L}*|keys|celesta|glockenspiel|music\s+box|xylophone|chimes?|bells?)(?![\p{L}])""")
    private val ZDVOJENE = Regex("""(?i)\bsoft strings(?:\s*(?:,|and|with|&)\s*(?:soft\s+)?strings)+\b""")

    fun bezHudbyVeViceUsecich(text: String, useku: Int): String {
        if (useku < 2) return text
        val m = SEKCE.find(text) ?: return text
        val od = m.range.last + 1
        val konec = DALSI.find(text, od)?.range?.first ?: text.length
        val zbytek = text.substring(konec)
        return text.substring(0, od) + " N/A" + (if (zbytek.isEmpty()) "" else "\n\n" + zbytek.trimStart())
    }

    fun bezKlaviru(text: String): String {
        val m = SEKCE.find(text) ?: return text
        val od = m.range.last + 1
        val konec = DALSI.find(text, od)?.range?.first ?: text.length
        val hudba = text.substring(od, konec)
        if (!NASTROJ.containsMatchIn(hudba)) return text
        val nova = ZDVOJENE.replace(NASTROJ.replace(hudba, "soft strings"), "soft strings")
        return text.substring(0, od) + nova + text.substring(konec)
    }
}
