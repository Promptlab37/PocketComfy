package cz.promptlab.h3video.data

object SbStrihUseku {

    fun jedenZaber(s: SbFilmScene): Boolean = s.jedenZaber || SbNavaznost.jedenZaber(SbPromptyTok.kontinuitaHlidky(s))

    fun zacinaStrihem(s: SbFilmScene, k: Int): Boolean {
        val useky = s.useky
        if (k <= 0 || k >= useky.size) return false
        return zacinaStrihem(useky[k].panely.firstOrNull(), useky[k - 1].panely.lastOrNull(), jedenZaber(s))
    }

    fun zacinaStrihem(prvni: SbPanel?, predchozi: SbPanel?, jedenZaber: Boolean): Boolean =
        prvni != null && predchozi != null && !SbNavaznost.jePokracovani(prvni, predchozi, jedenZaber)

    fun hlidka(konecPredchoziho: String): String {
        val sb = StringBuilder(" This part starts with a hard cut: [Shot 1] is a new camera setup, and each person's ")
        sb.append("place in the frame, pose and gesture in it come only from its own line below.")
        konecPredchoziho.trim().trimEnd('.').takeIf { it.isNotBlank() }?.let {
            sb.append(" Already shown in the previous part (do not show it again): ").append(it).append(".")
        }
        return sb.toString()
    }

    private val RUKA = """(?:hand|hands|arm|arms|finger|fingers|palm|palms)"""
    private val NAVAZANI = Regex(
        """\b(?:still|remains?|stays?)\s+(?:raised|lifted|extended|outstretched|mid-\p{L}+|gesturing|pointing)\b|""" +
            """\b$RUKA\s+(?:is\s+|are\s+)?still\b|""" +

            """\bkeeps?\s+(?:his|her|their)\s+$RUKA\s+(?:raised|lifted|extended|outstretched|up)\b|""" +
            """\bwith\s+(?:his|her|their)\s+$RUKA\s+(?:still\s+)?(?:raised|lifted|extended|outstretched)\b|""" +
            """\bcontinues?\s+(?:to\s+gesture|gesturing|to\s+point|pointing)\b""",
        RegexOption.IGNORE_CASE,
    )

    fun bezNavazani(text: String): String {
        val iDd = text.indexOf("detailed_description:")
        if (iDd < 0) return text
        val z1 = text.indexOf("[Shot 1]", iDd).takeIf { it >= 0 } ?: return text
        val konec = (listOf("[Shot 2]", "overall_soundscape:", "non_diegetic_music:").map { text.indexOf(it, z1) } +
            text.indexOf("\n", z1)).filter { it > z1 }.minOrNull() ?: text.length
        var blok = text.substring(z1, konec)
        var od = 0
        while (true) {
            val m = NAVAZANI.find(blok, od) ?: break
            val zacVety = blok.lastIndexOf(". ", m.range.first).let { if (it < 0) blok.indexOf(']') + 1 else it + 1 }
            val konVety = blok.indexOf(". ", m.range.last).let { if (it < 0) blok.trimEnd().length else it + 1 }
            val veta = blok.substring(zacVety, konVety)
            val carkaPred = blok.lastIndexOf(',', m.range.first).takeIf { it >= zacVety }
            val carkaZa = blok.indexOf(',', m.range.last).takeIf { it in 0 until konVety }
            if (veta.contains("<d>") || veta.contains("</d>")) {

                val usek = carkaPred?.let { it until (carkaZa ?: (konVety - 1)) }
                if (usek == null || blok.substring(usek.first, usek.last + 1).let { "<d>" in it || "</d>" in it } ||
                    blok.lastIndexOf("<d>", usek.first) > blok.lastIndexOf("</d>", usek.first)) {
                    od = m.range.last + 1
                    continue
                }
                blok = blok.removeRange(usek.first, usek.last + 1)
                od = usek.first
                continue
            }
            blok = if (carkaPred != null) {

                blok.removeRange(carkaPred, carkaZa ?: (konVety - 1))
            } else blok.removeRange(zacVety, konVety)
            od = minOf(od, blok.length)
        }
        blok = blok.replace(Regex(""" {2,}"""), " ").replace(" .", ".")
        return text.substring(0, z1) + blok + text.substring(konec)
    }
}
