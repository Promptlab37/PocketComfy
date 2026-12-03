package cz.promptlab.h3video.chat

object Speech {

    private val BLOK_KODU = Regex("(?s)```.*?```")
    private val ODSAZENY_KOD = Regex("(?m)^(?: {4}|\t)\\S.*$")
    private val TABULKA = Regex("(?m)^\\s*\\|.*$")
    private val INLINE_KOD = Regex("`[^`]*`")
    private val ODKAZ = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val URL = Regex("""\b(?:https?://|www\.)\S+""")
    private val WIN_CESTA = Regex("""\b[A-Za-z]:[\\/][^\s,;)]+""")

    private val UNIX_CESTA = Regex(
        """(?<![\p{L}\d])(?:~/[\w./-]+|/(?:mnt|root|home|usr|etc|tmp|var|opt|dev|proc|srv|bin|sbin|lib|Users)(?:/[\w./-]+)*)"""
    )
    private val SOUBOR = Regex(
        """\b[\w.-]+\.(?:kt|kts|sh|bat|cmd|json|jsonl|md|xml|py|ts|tsx|js|apk|log|conf|gradle|yml|yaml|txt|csv)\b""",
        RegexOption.IGNORE_CASE
    )
    private val HASH = Regex("\\b[0-9a-f]{7,40}\\b")
    private val TMUX_ID = Regex("(?<!\\w)@\\d+\\b")

    private val ZAVORKA_S_KODEM = Regex(
        """\([^)]*(?:\b[0-9a-f]{7,40}\b|[A-Za-z]:[\\/]|[\w.-]+\.(?:kt|kts|sh|bat|json|jsonl|md|py|ts|js|apk|log)\b)[^)]*\)""",
        RegexOption.IGNORE_CASE
    )

    private val KOD_JAKO_SLOVO = Regex("^[\\w-]{1,24}$")

    private val PRAZDNA_ZAVORKA = Regex("\\(\\s*[\\p{Punct}\\s]*\\s*\\)")
    private val NADPIS = Regex("(?m)^\\s*#{1,6}\\s*")
    private val ODRAZKA = Regex("(?m)^\\s*(?:[-*+•>]|\\d{1,2}[.)])\\s+")
    private val ZVYRAZNENI = Regex("\\*{1,3}|__|~~")
    private val SYMBOLY = Regex("[\\u2190-\\u21FF\\u2300-\\u23FF\\u2500-\\u27BF\\u2B00-\\u2BFF\\uFE0F]")
    private val EMOJI = Regex("[\\uD800-\\uDBFF][\\uDC00-\\uDFFF]")

    private val JEN_CISLA = Regex("(?m)^[\\s\\d.,:;/x×+%-]*$")

    private val PRIBLIZNE = Regex("""[~≈]\s?(?=\d)""")
    private val VLNOVKA = Regex("""[~≈]""")

    private val SIPKA = Regex("""\s*(?:[\u2190-\u21FF\u27F5-\u27FF]|->|=>|-->)\s*""")

    private val ODDELOVAC = Regex("""\s*[·•|]\s*""")

    private val LOMITKO_SLOV = Regex("""(?<=[\p{L}])/(?=[\p{L}])""")
    private val LOMITKO_PRED_NEBO = Regex("""(?<=[\p{L}])/(?=(?:a?nebo|či)(?![\p{L}]))""", RegexOption.IGNORE_CASE)
    private val LOMITKO_ZA = Regex("""(?<=[\p{L}])/(?=\p{L}(?![\p{L}]))""")

    private val AMPERSAND = Regex("""\s*&\s*""")
    private val PLUS_SLOV = Regex("""(?<=[\p{L})])\s+\+\s+(?=[\p{L}(])""")

    private val PODTRZITKO = Regex("""(?<=[\p{L}\d])_(?=[\p{L}\d])""")

    private val MRIZKA_CISLO = Regex("""#(?=\d)""")

    private val KRAT = Regex("""(?<![\d.,])\b(\d{1,2})\s?[x×](?![\p{L}\d])(?!\s?\d)""")

    private val STUPNE = Regex("""\s?°\s?C\b|\s?°""")

    private val VELKE_SLOVO = Regex("""(?<![\p{L}\d])\p{Lu}{2,}(?![\p{L}\d])""")
    private val SAMOHLASKA = Regex("""[AEIOUYÁÉĚÍÓÚŮÝ]""")

    private val ZKRATKY_SLOVEM = mapOf(
        "OK" to "okej", "JSON" to "džejson", "RAM" to "ram", "LED" to "led",
        "GIF" to "gif", "PIN" to "pin", "SIM" to "sim", "WIFI" to "wifi",
        "NASA" to "nasa", "BIOS" to "bajos", "OLED" to "oled", "AMOLED" to "amoled",
        "LAN" to "lan", "CAPTCHA" to "kepča"
    )

    private val ZKRATKY_HLASKOVAT = setOf(
        "UUID", "JPEG", "MPEG", "UEFI", "SSID", "OAUTH", "ASCII", "IEEE", "AVIF", "WEBP",
        "HEVC", "NVME", "UTF", "OIDC", "ACPI", "SATA", "VRAM", "LLM", "GPT"
    )

    private val KRATKA_SLOVA = setOf(
        "NE", "ANO", "JE", "TO", "SE", "NA", "ZA", "PO", "DO", "OD", "JEN", "UŽ", "TEĎ",
        "NIC", "VŠE", "CO", "KDE", "JAK", "MÁM", "MÁŠ", "BEZ", "PRO", "ALE", "TAK", "TU",
        "TAM", "SÁM", "JÁ", "TY", "MY", "VY", "ONI", "NEJ", "DNES", "HNED", "NIKDY", "VŽDY"
    )

    internal fun vyslovnost(vstup: String): String {
        var t = vstup
        t = PRIBLIZNE.replace(t, "zhruba ")
        t = VLNOVKA.replace(t, " ")
        t = SIPKA.replace(t, ", ")
        t = ODDELOVAC.replace(t, ", ")

        t = LOMITKO_ZA.replace(t, " za ")

        t = LOMITKO_PRED_NEBO.replace(t, " ")
        t = LOMITKO_SLOV.replace(t, " nebo ")
        t = AMPERSAND.replace(t, " a ")
        t = PLUS_SLOV.replace(t, " a ")
        t = PODTRZITKO.replace(t, " ")
        t = MRIZKA_CISLO.replace(t, "číslo ")
        t = KRAT.replace(t) { m ->
            val n = m.groupValues[1].toLong()
            if (n == 1L) "jednou" else Cisla.cislovka(n) + "krát"
        }
        t = STUPNE.replace(t) { m -> if (m.value.contains('C')) " stupňů Celsia" else " stupňů" }
        t = VELKE_SLOVO.replace(t) { m ->
            val w = m.value
            when {
                ZKRATKY_SLOVEM.containsKey(w) -> ZKRATKY_SLOVEM.getValue(w)
                w in ZKRATKY_HLASKOVAT -> w
                w in KRATKA_SLOVA -> w.lowercase()

                w.length >= 4 && SAMOHLASKA.containsMatchIn(w) -> w.lowercase()
                else -> w
            }
        }
        return t
    }

    fun fromAnswer(answer: String, maxChars: Int = 20000): String {
        if (answer.isBlank()) return ""

        var t = answer
        t = BLOK_KODU.replace(t, " ")
        t = TABULKA.replace(t, " ")
        t = ODSAZENY_KOD.replace(t, " ")

        t = INLINE_KOD.replace(t) { m ->
            val obsah = m.value.trim('`').trim()
            if (KOD_JAKO_SLOVO.matches(obsah)) obsah else " "
        }
        t = ZAVORKA_S_KODEM.replace(t, " ")
        t = ODKAZ.replace(t, "$1")
        t = URL.replace(t, " ")
        t = WIN_CESTA.replace(t, " ")
        t = UNIX_CESTA.replace(t, " ")
        t = SOUBOR.replace(t, " ")
        t = HASH.replace(t, " ")
        t = TMUX_ID.replace(t, " ")
        t = NADPIS.replace(t, "")
        t = ODRAZKA.replace(t, "")
        t = ZVYRAZNENI.replace(t, "")
        t = vyslovnost(t)
        t = EMOJI.replace(t, " ")
        t = SYMBOLY.replace(t, " ")

        val vety = t.lines()
            .map { it.replace(Regex("\\s{2,}"), " ").trim() }
            .filter { it.isNotBlank() && !JEN_CISLA.matches(it) && it.length > 1 }
            .map { if (it.last() in ".!?:;,") it else "$it." }

        val cely = PRAZDNA_ZAVORKA.replace(vety.joinToString(" "), " ")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("\\.{2,}"), ".")
            .replace(Regex("\\s+([,.;:])"), "$1")
            .replace(Regex("\\(\\s+"), "(")
            .replace(Regex("\\s+\\)"), ")")
            .trim()

        if (cely.length <= maxChars) return Cisla.normalizuj(cely)

        val orez = cely.take(maxChars)
        val konec = orez.lastIndexOfAny(charArrayOf('.', '!', '?'))
        return Cisla.normalizuj(if (konec > maxChars / 3) orez.take(konec + 1) else orez.trimEnd())
    }
}
