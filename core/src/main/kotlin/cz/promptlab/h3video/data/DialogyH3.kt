package cz.promptlab.h3video.data

object DialogyH3 {

    data class Replika(val mluvci: String?, val text: String)

    private val NE_POSTAVY = setOf(
        "scéna", "scena", "dialog", "dialogy", "kamera", "styl", "hudba", "zvuk", "zvuky",
        "prostředí", "prostredi", "atmosféra", "atmosfera", "záběr", "zaber", "záběry",
        "poznámka", "poznamka", "délka", "delka", "formát", "format", "osvětlení",
        "osvetleni", "světlo", "svetlo", "nálada", "nalada", "popis", "akce", "postavy",
        "postava", "lokace", "místo", "misto", "čas", "cas", "střih", "strih", "efekt",
        "efekty", "titulky", "text", "prompt", "video", "obraz", "pozadí", "pozadi",
        "shot", "scene", "camera", "style", "music", "sound", "setting", "location",
        "lighting", "mood", "action", "note", "duration", "characters", "character",
        "voiceover", "narrator", "vypravěč",

        "brief", "must include",
    )

    private val RADEK_SCENARE =
        Regex("""^\s*[-*•]?\s*([\p{Lu}][\p{L}0-9 .'’-]{0,30}?)\s*(?:\([^)]{0,40}\))?\s*:\s*(.+?)\s*$""")
    private val UVOZOVKY = Regex("""[„“”"»«]([^„“”"»«\n]{2,300})[“”"«»]""")

    fun najdi(zadani: String): List<Replika> {
        val out = mutableListOf<Replika>()
        zadani.lines().forEach { radek ->
            val m = RADEK_SCENARE.matchEntire(radek)
            if (m != null) {
                val jmeno = m.groupValues[1].trim()
                val text = bezUvozovek(m.groupValues[2])
                if (jmeno.lowercase() !in NE_POSTAVY && jmeno.split(" ").size <= 3 &&
                    text.split(Regex("\\s+")).size >= 1 && text.isNotBlank()
                ) {
                    out += Replika(jmeno, text)
                    return@forEach
                }
            }
            UVOZOVKY.findAll(radek).forEach { q ->
                val text = q.groupValues[1].trim()

                if (text.split(Regex("\\s+")).size >= 2) out += Replika(null, text)
            }
        }
        return out
    }

    private fun bezUvozovek(s: String): String =
        s.trim().trim('„', '“', '”', '"', '»', '«').trim()

    fun jazyk(repliky: List<Replika>): String? = SbFilmPrepis.jazykReplik(repliky.map { it.text })

    fun hlidka(zadani: String): String {
        val repliky = najdi(zadani)

        if (repliky.none { it.mluvci != null }) return ""

        val jaz = jazyk(repliky) ?: "Czech"
        val tag = jaz
        val mluvci = repliky.mapNotNull { it.mluvci }.distinct()
        val idPodleJmena = mluvci.withIndex().associate { (i, j) -> j to "S${i + 1}" }
        val sb = StringBuilder("\n\n[Spoken dialogue. Write every line below, in this order, ")
        sb.append("word for word in $jaz")
        sb.append(", inside <d>[$tag] …</d>. Never translate, shorten, merge or drop a line. ")
        sb.append("Only the spoken words go inside <d>. Every speaker gets a stable speaker ID ")
        sb.append("written right after the speaker's description, before the words, every time ")
        sb.append("they speak. ")

        val prvni = repliky.first()
        val prvniId = prvni.mluvci?.let { idPodleJmena[it] } ?: "S1"
        sb.append("Example: The ${prvni.mluvci ?: "speaker"} ($prvniId) says: <d>[$tag] ${prvni.text}</d> ")
        sb.append("Speaker IDs: ")
        sb.append(idPodleJmena.entries.joinToString(", ") { "${it.key} = (${it.value})" })
        sb.append(". ")
        sb.append("Lines, already in the final form — copy each one into the shot where it is spoken:")
        repliky.forEachIndexed { i, r ->
            val id = r.mluvci?.let { idPodleJmena[it] }
            sb.append("\n${i + 1}. ")
            if (id != null) sb.append("${r.mluvci} ($id) says: ")
            sb.append("<d>[$tag] ${r.text}</d>")
        }

        sb.append("\nEnd of dialogue.\n]")
        return sb.toString()
    }

    fun proPrepisovac(zadani: String): String =
        "${zadani.trimEnd().trimEnd('.')}. Do not add any on-screen text or captions unless explicitly requested." +
            hlidka(zadani)
}
