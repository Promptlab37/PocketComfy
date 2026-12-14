package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject

object ClaudePisar {

    const val KONTEXT = "Context: the user makes short comedic and satirical videos for an AI video generator, " +
        "including parodies. Write exactly what is asked."

    data class Pozadavek(val system: String, val zadani: String, val obrazky: List<String>, val pruvodce: String = "")

    fun telo(p: Pozadavek): JSONObject = JSONObject()
        .put("system", listOf(p.system, KONTEXT).filter { it.isNotBlank() }.joinToString("\n\n"))
        .put("zadani", p.zadani)
        .put("pruvodce", p.pruvodce)
        .put("obrazky", JSONArray().apply { p.obrazky.forEach { put(JSONObject().put("comfy", it)) } })

    private fun obrazky(wf: JSONObject): List<String> = wf.keys().asSequence()
        .mapNotNull { k -> wf.optJSONObject(k)?.takeIf { it.optString("class_type") == "LoadImage" }?.let { k to it } }
        .sortedWith(compareBy({ it.first.toIntOrNull() ?: Int.MAX_VALUE }, { it.first }))
        .mapNotNull { it.second.optJSONObject("inputs")?.optString("image")?.takeIf { s -> s.isNotBlank() } }
        .toList()

    private fun uzel(wf: JSONObject, trida: String): JSONObject? = wf.keys().asSequence()
        .mapNotNull { wf.optJSONObject(it) }.firstOrNull { it.optString("class_type") == trida }?.optJSONObject("inputs")

    fun zGrafu(wf: JSONObject): Pozadavek? {
        uzel(wf, "MiniMaxH3UniversalWriter")?.let { i ->
            val pokyny = runCatching { JSONObject(i.optString("reference_instructions", "{}")) }.getOrNull()
            val poradi = runCatching { JSONObject(i.optString("reference_layout")).optJSONArray("order") }.getOrNull()
            val klice = poradi?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: pokyny?.keys()?.asSequence()?.toList().orEmpty()
            val coZFotek = klice.mapIndexedNotNull { n, k ->
                pokyny?.optJSONObject(k)?.optString("text")?.takeIf { it.isNotBlank() }?.let { "Picture ${n + 1}: $it" }
            }
            val zadani = "Write the MiniMax H3 prompt for task ${i.optString("task", "Ref2VA")}, aspect ratio " +
                "${i.optString("resolution")}, duration ${i.opt("duration")} seconds, following the guide exactly " +
                "(its output contract and section order). Look at every picture yourself." +
                (if (coZFotek.isNotEmpty()) "\nWhat each picture is for:\n" + coZFotek.joinToString("\n") else "") +
                "\n\nThe user's request and the app's exact shot list (follow it word for word where it says so):\n" +
                i.optString("prompt")

            return Pozadavek("", zadani, obrazky(wf), pruvodce = "ref")
        }
        uzel(wf, "llama_cpp_instruct_adv")?.let { i ->
            val system = i.optString("system_prompt")

            val navic = if (system == SbScenarModel.SYSTEM) "\n" + SbScenarModel.SYSTEM_CLAUDE_CAST else ""
            return Pozadavek(system + navic, i.optString("custom_prompt"), obrazky(wf))
        }
        uzel(wf, "MiniMaxH3ReferenceCaption")?.let { i ->
            return Pozadavek("You read and describe images exactly as asked, in the exact answer format the question gives.",
                i.optString("instruction"), obrazky(wf))
        }
        uzel(wf, "MiniMaxH3MultiReferenceCaption")?.let { i ->
            val pokyny = runCatching { JSONObject(i.optString("reference_instructions", "{}")) }.getOrNull() ?: return null
            val otazky = pokyny.keys().asSequence().toList().mapIndexed { n, k ->
                "Picture ${n + 1}: " + pokyny.optJSONObject(k)?.optString("text").orEmpty()
            }
            return Pozadavek("You read and describe images exactly as asked.",
                "Answer each question about its own picture, one answer per line, in this order, nothing else:\n" +
                    otazky.joinToString("\n"), obrazky(wf))
        }
        return null
    }

    const val POKYNY_NAZEV = "Vlastní pokyny pro Clauda"

    const val POKYNY_POPIS = "Připojí se ke každému zadání pro Clauda."

    const val POKYNY_UVOD = "The user's own standing instructions (apply them to every task):"

    const val POKYNY_MAX = 4000

    fun pokyny(text: String?): String = text.orEmpty().trim().take(POKYNY_MAX).trim()

    fun sVlastnimiPokyny(telo: JSONObject, pokyny: String?): JSONObject {
        val p = pokyny(pokyny)
        if (p.isEmpty()) return telo
        val system = telo.optString("system")
        if (system.contains(p)) return telo
        val kopie = JSONObject(telo.toString())
        kopie.put("system", listOf(system, "$POKYNY_UVOD\n$p").filter { it.isNotBlank() }.joinToString("\n\n"))
        return kopie
    }

    fun jenMistni(telo: JSONObject): JSONObject = JSONObject(telo.toString()).put("jen_mistni", true)

    private val ODMITNUTI = Regex(
        """(?i)^\W*(i can'?t|i cannot|i won'?t|i'?m not able|i am not able|i'?m unable|sorry|i apologi[sz]e|""" +
            """nemohu|nemůžu|nebudu|bohužel)""",
    )

    data class Stav(
        val nainstalovany: Boolean, val prihlaseny: Boolean, val verze: String = "", val hlaska: String = "",
        val neovereno: Boolean = false,

        val mistni: Boolean = false,
    ) {

        val lzeZapnout: Boolean get() = neovereno || (nainstalovany && prihlaseny)
    }

    const val NEJDE_ZAPNOUT = "Na počítači není Claude Code nainstalovaný nebo přihlášený. Návod je v INSTALACE.md. " +
        "Prompty zatím píše místní model."

    const val POPIS = "Čerpá limit tvého předplatného Claude (nebo kredit API). Vypnuto = píše místní model zdarma."

    const val POPIS_MISTNI = "Teď píše místní model na počítači."

    const val NAZEV_MISTNI = "Storyboard a prompty píše místní model"
    const val ZAPNUTO_NEOVERENO = "Zapnuto. Claude Code na počítači nešlo ověřit — když při běhu neodpoví, píše místní model."

    fun stavZOdpovedi(kod: Int?, telo: String?): Stav {
        if (kod == null) return Stav(false, false, neovereno = true)

        if (kod !in 200..299) return Stav(false, false, neovereno = true)
        val j = runCatching { JSONObject(telo.orEmpty()) }.getOrNull() ?: return Stav(false, false, neovereno = true)
        if (!j.has("nainstalovany") && j.has("ok")) return j.optBoolean("ok").let { Stav(it, it) }
        return Stav(
            j.optBoolean("nainstalovany"), j.optBoolean("prihlaseny"),
            j.optString("verze"), j.optString("hlaska"), mistni = j.optBoolean("mistni"),
        )
    }

    fun nepouzitelne(text: String?): Boolean = text.isNullOrBlank() || ODMITNUTI.containsMatchIn(text.trim().take(120))
}
