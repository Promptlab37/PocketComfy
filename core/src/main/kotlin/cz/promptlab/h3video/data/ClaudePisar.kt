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

    const val CLAUDE = "claude"
    const val MISTNI = "mistni"
    const val AUTO = "auto"
    const val NIKDO = "nikdo"

    data class PisarStav(
        val volba: String = AUTO,
        val pise: String = NIKDO,
        val mistniKDispozici: Boolean = false,
        val mistniDuvod: String = "",

        val mistniStazeny: Boolean = false,
        val claude: Stav = Stav(false, false, neovereno = true),
        val neovereno: Boolean = false,
        val podporovano: Boolean = true,

        val ulozeno: Boolean? = null,
    ) {

        val auto: Boolean get() = podporovano && !neovereno && volba == AUTO
    }

    fun pisarZOdpovedi(kod: Int?, telo: String?): PisarStav {
        if (kod == null) return PisarStav(neovereno = true)
        if (kod == 404 || kod == 405) return PisarStav(podporovano = false)
        if (kod !in 200..299) return PisarStav(neovereno = true)
        val j = runCatching { JSONObject(telo.orEmpty()) }.getOrNull() ?: return PisarStav(podporovano = false)
        if (!j.has("pise")) return PisarStav(podporovano = false)
        val c = j.optJSONObject("claude")
        return PisarStav(
            volba = j.optString("volba").takeIf { it == CLAUDE || it == MISTNI } ?: AUTO,
            pise = j.optString("pise").takeIf { it == CLAUDE || it == MISTNI } ?: NIKDO,
            mistniKDispozici = j.optBoolean("mistni_k_dispozici"),
            mistniDuvod = j.optString("mistni_duvod"),
            mistniStazeny = j.optBoolean("mistni_stazeny"),
            claude = stavZOdpovedi(if (c != null) 200 else null, c?.toString()),
            ulozeno = if (j.has("ulozeno")) j.optBoolean("ulozeno") else null,
        )
    }

    class Poradi {
        private var zapisu = 0
        private var bezi = 0

        @Synchronized fun cteni(): Int = if (bezi > 0) -1 else zapisu

        @Synchronized fun zapis() { zapisu++; bezi++ }

        @Synchronized fun zapisHotov() { if (bezi > 0) bezi-- }

        @Synchronized fun platiCteni(cislo: Int): Boolean = bezi == 0 && cislo == zapisu
    }

    enum class Pisatel { CLAUDE, MISTNI, ZALOZNI }

    fun pisatelVAppce(stav: PisarStav?, claudeZapnuty: Boolean, pisarMistniZnamy: Boolean): Pisatel {
        val znamy = stav != null && stav.podporovano && !stav.neovereno
        val mistni = if (znamy) stav!!.pise == MISTNI else pisarMistniZnamy
        return when {
            mistni -> Pisatel.MISTNI
            !claudeZapnuty -> Pisatel.ZALOZNI
            !znamy -> Pisatel.CLAUDE
            stav!!.pise == CLAUDE -> Pisatel.CLAUDE
            else -> Pisatel.ZALOZNI
        }
    }

    fun radekPise(p: Pisatel): String = when (p) {
        Pisatel.CLAUDE -> "Prompty píše: Claude, nejdřív zkontroluje celý film"
        Pisatel.MISTNI -> "Prompty píše: místní model"
        Pisatel.ZALOZNI -> "Prompty píše: záložní model v ComfyUI"
    }

    fun vybranaVolba(stav: PisarStav?, claudeZapnuty: Boolean, pisarMistniZnamy: Boolean): String? {
        if (stav != null && stav.podporovano && !stav.neovereno && stav.volba != AUTO) return stav.volba
        return when (pisatelVAppce(stav, claudeZapnuty, pisarMistniZnamy)) {
            Pisatel.MISTNI -> MISTNI
            Pisatel.CLAUDE -> CLAUDE
            Pisatel.ZALOZNI -> if (claudeZapnuty) CLAUDE else null
        }
    }

    fun claudeNedostupny(stav: PisarStav?): String? {
        if (stav == null || !stav.podporovano) return null
        if (stav.neovereno) return NEDOSTUPNY_POCITAC
        val c = stav.claude
        return when {
            c.neovereno || c.lzeZapnout -> null
            !c.nainstalovany -> NEDOSTUPNY_CLAUDE_CHYBI
            else -> NEDOSTUPNY_CLAUDE_PRIHLASIT
        }
    }

    fun mistniNedostupny(stav: PisarStav?, pisarMistniZnamy: Boolean): String? = when {
        stav == null -> if (pisarMistniZnamy) null else NEDOSTUPNY_NEZNAMO
        stav.neovereno -> NEDOSTUPNY_POCITAC
        !stav.podporovano -> if (pisarMistniZnamy) null else NEDOSTUPNY_STARY_SERVER
        stav.mistniKDispozici -> null
        else -> stav.mistniDuvod.ifBlank { NEDOSTUPNY_MISTNI }
    }

    fun nabidnoutStazeni(stav: PisarStav?): Boolean =
        stav != null && stav.podporovano && !stav.neovereno && !stav.mistniKDispozici && !stav.mistniStazeny

    fun tedPise(p: Pisatel, stav: PisarStav?): String = if (stav != null && stav.neovereno) TED_NEOVERENO else when (p) {
        Pisatel.CLAUDE -> TED_CLAUDE
        Pisatel.MISTNI -> TED_MISTNI
        Pisatel.ZALOZNI -> if (stav != null && stav.neovereno) TED_NEOVERENO else TED_ZALOZNI
    }

    fun souhrnPise(p: Pisatel, stav: PisarStav?): Pair<String, Boolean> = when {
        stav != null && stav.neovereno -> NEDOSTUPNY_POCITAC to true
        p == Pisatel.CLAUDE -> "Píše Claude" to false
        p == Pisatel.MISTNI -> "Píše místní model" to false
        else -> "Píše záložní model" to true
    }

    private val DUVOD_PAMETI = Regex("""^Grafická karta má málo paměti \((\d+) GB, model potřebuje asi (\d+) GB\)\.$""")

    fun prelozDuvod(duvod: String, tr: (String) -> String): String =
        DUVOD_PAMETI.find(duvod)?.let { m -> tr(DUVOD_PAMETI_SABLONA).format(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }
            ?: tr(duvod)

    const val DUVOD_PAMETI_SABLONA = "Grafická karta má málo paměti (%d GB, model potřebuje asi %d GB)."
    const val AUTO_POPIS = "Vybráno automaticky podle počítače. Ťuknutím na kartu volbu uložíš."
    const val JEN_DO_RESTARTU = "Volba platí jen do restartu serveru, na počítači se nepodařilo zapsat nastavení."

    const val VOLBA_NAZEV = "Kdo píše storyboard a prompty"
    const val VOLBA_CLAUDE = "Claude"
    const val VOLBA_CLAUDE_POPIS = "Nejlepší výsledek. Čerpá tvé předplatné Claude."
    const val VOLBA_MISTNI = "Místní model"
    const val VOLBA_MISTNI_POPIS = "Zdarma, běží na tvém počítači."
    const val STITEK_PLACENY = "Placený"
    const val STITEK_ZDARMA = "Zdarma"
    const val STAHNOUT_V_MODELY = "Stáhnout v Modely"
    const val NEDOSTUPNY_CLAUDE_CHYBI = "Claude Code na počítači není. Návod je v INSTALACE.md."
    const val NEDOSTUPNY_CLAUDE_PRIHLASIT = "Claude Code není přihlášený. Na počítači spusť „claude“ a přihlas se."
    const val NEDOSTUPNY_MISTNI = "Místní model teď nejde použít."
    const val NEDOSTUPNY_POCITAC = "Počítač neodpovídá."
    const val NEDOSTUPNY_NEZNAMO = "Zjišťuji na počítači…"
    const val NEDOSTUPNY_STARY_SERVER = "Na počítači je starší PocketComfy. Aktualizuj ho, pak půjde vybrat."
    const val TED_CLAUDE = "Teď píše: Claude"
    const val TED_MISTNI = "Teď píše: místní model"
    const val TED_ZALOZNI = "Teď píše: nikdo z nich, prompty napíše jednodušší záložní model v ComfyUI."
    const val TED_NEOVERENO = "Počítač neodpovídá, kdo píše, se ukáže po připojení."
    const val VOLBU_NEULOZIL = "Volbu se nepodařilo uložit na počítači. Zkus to znovu."

    fun nepouzitelne(text: String?): Boolean = text.isNullOrBlank() || ODMITNUTI.containsMatchIn(text.trim().take(120))
}
