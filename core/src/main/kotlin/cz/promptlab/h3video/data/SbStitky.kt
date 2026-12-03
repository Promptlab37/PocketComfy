package cz.promptlab.h3video.data

object SbStitky {

    enum class Druh {

        VYPRAVEC,

        ZVUK,

        HUDBA,

        TEXT,

        DIALOG,

        AUDIO,

        NALADA,

        DEJ,

        KAMERA,

        METADATA,
    }

    fun klic(stitek: String): String =
        java.text.Normalizer.normalize(stitek.trim().lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("""\p{M}"""), "")
            .replace(Regex("""[\s.\-_/'’*#]+"""), "")
            .trimEnd(':')

    private fun mapa(druh: Druh, vararg stitky: String) = stitky.map { klic(it) to druh }

    private val SLOVNIK: Map<String, Druh> = linkedMapOf<String, Druh>().also { m ->
        for ((k, d) in SEZNAM) {
            val byl = m.put(k, d)
            check(byl == null || byl == d) { "štítek „$k“ je ve slovníku jako $byl i $d" }
        }
    }

    private val SEZNAM: List<Pair<String, Druh>> get() =
        mapa(
            Druh.VYPRAVEC,
            "VO", "V.O.", "V. O.", "VO (off)", "Voiceover", "Voice-over", "Voice over", "Voice", "Narrator", "Narration",
            "Vypravěč", "Vypravěčka", "Hlas vypravěče", "Hlas mimo obraz", "Komentář", "Komentátor", "Narátor",
            "Rozprávač", "Rozprávačka", "Hlas rozprávača", "Komentár", "Off", "Hlas off", "Offscreen voice", "Off-screen voice",
        ) + mapa(
            Druh.ZVUK,
            "SFX", "FX", "SND", "Sound", "Sounds", "Sound effect", "Sound effects", "Sound FX", "Zvuk", "Zvuky",
            "Zvukový efekt", "Zvukové efekty", "Ruch", "Ruchy", "Atmo", "Atmosféra", "Ambient", "Zvukový efekt",
        ) + mapa(
            Druh.HUDBA,
            "Music", "MX", "Hudba", "Soundtrack", "Song", "Píseň", "Pieseň", "Hudební podkres", "Hudobný podklad",
        ) + mapa(
            Druh.TEXT,
            "SUPER", "Supers", "Super text", "Text on screen", "On-screen text", "On-screen", "On screen", "Onscreen",
            "OST", "Title card", "Titles", "Lower third", "Titulek", "Titulky", "Titulok", "Titulky na obrazovce",
            "Nápis", "Nápisy", "Text na obrazovce", "Text v obraze", "Text ve videu", "Text vo videu", "Text na obrazovke",
            "Grafika", "Grafický text", "Hook", "Hook text", "CTA",
        ) + mapa(
            Druh.DIALOG,
            "Dialog", "Dialogue", "Dialogy", "Dialogues", "Replika", "Repliky", "Řeč", "Speech", "Lines", "Line",
            "Sound/Dialogue", "Dialogue/Sound", "Dialóg", "Dialógy", "Reč",
        ) + mapa(
            Druh.AUDIO,
            "Audio", "Zvuková stopa", "Audio stopa",
        ) + mapa(
            Druh.NALADA,
            "Emoce", "Emotion", "Emotions", "Nálada", "Mood", "Pocit", "Pocity", "Podání", "Emócia", "Emócie", "Tone", "Tón",
        ) + mapa(
            Druh.DEJ,
            "Děj", "Akce", "Action", "Plot", "Description", "Popis", "Obraz", "Image", "Picture", "Visual", "Visuals", "Vizuál",
            "Video", "Scéna", "Scene", "Akcia", "Dej", "Opis", "Action notes", "Stage direction", "Direction",
        ) + mapa(
            Druh.KAMERA,
            "Kamera", "Camera", "Cam", "Záběr", "Záber", "Shot", "Shot type", "Shot size", "Velikost záběru", "Veľkosť záberu",
            "Pohyb kamery", "Camera move", "Camera movement", "Movement", "Framing", "Angle", "Úhel", "Uhol",
        ) + mapa(
            Druh.METADATA,
            "Duration", "Délka", "Dĺžka", "Trvání", "Trvanie", "Čas", "Time", "Timing", "Časování", "Časovanie", "Slugging",
            "Notes", "Note", "Poznámka", "Poznámky", "Poznámka režie", "Pozn", "Lens", "Objektiv", "Ohnisko", "Focal length",
            "Panel", "Shot number", "Scene number", "Číslo záběru", "Lokace", "Location", "Místo", "Prostředí",
            "Světlo", "Light", "Lighting", "Přechod", "Transition", "Střih", "Cut", "Props", "Rekvizity", "Version", "Verze",
        )

    fun druh(stitek: String): Druh? {
        val k = klic(stitek)
        if (k.isEmpty()) return null
        return SLOVNIK[k]
    }

    fun neniMluvci(stitek: String): Boolean = when (druh(stitek)) {
        null, Druh.VYPRAVEC, Druh.DIALOG, Druh.AUDIO -> false
        else -> true
    }

    private val JMENO_SE_ZAVORKOU = Regex("""(?<![\p{L}\p{N}])([\p{Lu}][\p{L}0-9'’-]*(?:[ \t]+[\p{L}0-9'’-]+){0,2})[ \t]*\(([^()\n]{1,24})\)[ \t]*:""")

    private val TECKOVANE = Regex("""(?<![\p{L}\p{N}])(?:V\.[ \t]?O\.?|O\.[ \t]?S\.?|O\.[ \t]?C\.?)(?=[ \t]*:)""", RegexOption.IGNORE_CASE)

    fun sjednot(text: String): String {
        var t = text
        if (TECKOVANE.containsMatchIn(t)) t = TECKOVANE.replace(t) { m -> m.value.replace(Regex("""[.\s]"""), "").uppercase() }
        if (JMENO_SE_ZAVORKOU.containsMatchIn(t)) t = JMENO_SE_ZAVORKOU.replace(t) { m ->

            m.groupValues[1] + ":"
        }
        return t
    }

    fun cisloZaberu(oznaceni: String): Pair<Int?, String> {
        val t = oznaceni.trim().trim('.', ':', '#', ' ')
        Regex("""^\d{1,3}$""").find(t)?.let { return t.toInt() to "" }
        Regex("""^(?i:shot|záběr|zaber|záber|panel|snímek|snimek|frame|okno|row|řádek|riadok)\s*#?\s*(\d{1,3})$""").find(t)
            ?.let { return it.groupValues[1].toInt() to t }
        return null to t
    }
}
