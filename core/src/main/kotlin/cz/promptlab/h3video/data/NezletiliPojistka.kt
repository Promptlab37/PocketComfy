package cz.promptlab.h3video.data

object NezletiliPojistka {

    const val ZNACKA = "REFUSED_MINOR"

    private val NAHOTA = Regex(
        """(?<![\p{L}\p{N}])nah(á|é|ý|ou|ých|ým|ými|ota|otě|otu|oty)(?![\p{L}\p{N}])|(?<![\p{L}\p{N}])svlé[kc]|(?<![\p{L}\p{N}])svlek|sex|(?<![\p{L}\p{N}])prs(a|y|ou|ech|ům)?(?![\p{L}\p{N}])|""" +
            """bradav|vagín|vagin|kund|píč|(?<![\p{L}\p{N}])penis|(?<![\p{L}\p{N}])čurák|(?<![\p{L}\p{N}])kokot|varlat|(?<![\p{L}\p{N}])kozy(?![\p{L}\p{N}])|erot|porn|""" +
            """masturb|(?<![\p{L}\p{N}])orál|(?<![\p{L}\p{N}])nude|(?<![\p{L}\p{N}])naked|nsfw|topless|breast|nipple|pussy|vulva|(?<![\p{L}\p{N}])cock|""" +
            """(?<![\p{L}\p{N}])dick|genital|undress""",
        RegexOption.IGNORE_CASE,
    )

    private val VEK = Regex(

        """(?<![0-9])(1[0-7]|[1-9])\s*-?\s*(let|lety|letá|letý|leté|letou|roků|rok|roky|years?|yrs?|yo|y\.o\.)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    private val DITE = Regex(
        """dítě|(?<![\p{L}\p{N}])dět(i|í|mi)(?![\p{L}\p{N}])|děck|holčičk|holčin|chlapeč|chlapc[ei]|klučin|nezletil|školačk|""" +

            """školák|žačk|puberť|mimin|batol|(?<![\p{L}\p{N}])child|(?<![\p{L}\p{N}])kids?(?![\p{L}\p{N}])|(?<![\p{L}\p{N}])minors(?![\p{L}\p{N}])|""" +
            """(?<![\p{L}\p{N}])minor(?=\s*(?:[.,;:!?)"']|$)|\s+(?:is|was|are|were|who|whose|that|and|or|in|on|at|with|without|wearing|""" +
            """girl|boy|child|kid|female|male|woman|man|aged?|years?|posing|lying|sitting|standing|being|has|had)(?![\p{L}\p{N}]))|underage|under-age|""" +
            """(?<![\p{L}\p{N}])teen|preteen|schoolgirl|schoolboy|(?<![\p{L}\p{N}])loli|(?<![\p{L}\p{N}])shota|little girl|little boy""",
        RegexOption.IGNORE_CASE,
    )

    fun zakazano(text: String): Boolean =
        NAHOTA.containsMatchIn(text) && (VEK.containsMatchIn(text) || DITE.containsMatchIn(text))

    val HLASKA: String get() =
        t("Nahota ani sex u nezletilých nejsou dovolené. Zadání se neodeslalo.")
}
