package cz.promptlab.h3video.data

object SbRezie {

    const val SYSTEM = """You are the director of a short AI film made with the MiniMax H3 video model. Nothing has been written yet.
Read the whole film before any prompt exists: the storyboard picture, the character photos, the screenplay, the shot list with the measured speech times. Resolve every problem now and write one binding plan that the prompt writer of every part will follow.

Check every shot against the story, as a director, then against these rules:
1. Story: what the viewer must experience, what happens first and later, what each cut is for. A shot that should be one continuous take stays one take.
2. Who is on screen. Each person in the shot is named. A voice from a phone or off screen has no face and no visible lips. A person who speaks is visible, mouth free, nothing covering it.
3. Staging and gaze. Say where each person stands relative to the other and where the camera is. Someone speaking to a person looks at that person: use a profile or an over-the-shoulder angle, never both facing the viewer. Compare with the storyboard pose: a raised or turned head in the panel beats words, so state the pose you want explicitly.
4. Place. Every shot of a person with a photo names the place behind them, otherwise the photo background appears.
5. Clothes and looks. One exact outfit and look per person for the whole film, unless the screenplay changes it. No negatives, never "without glasses".
6. Cuts. Two shots of the same people in the same place must differ by a full shot size or a reverse angle, otherwise there is no cut. A part that starts with a cut must not continue a gesture from the previous part ("still", "remains", "keeps"). A shot whose first line belongs to a different speaker than the last line before it starts with a cut.
7. Time. Use the measured speech times. A shot begins before its line and the line ends inside the shot. An action that reacts to a line happens after that line ends. Too much action for a short shot: keep the one action that matters.
8. Movement. Running towards a goal means the goal is ahead of the runner; check the direction against the camera. A silent journey shows one part at natural speed, never sped up.
9. Text and objects the screenplay requires are present and readable; nothing is invented.

Answer in English, plain text, short, with no introduction:
CHARACTERS: one line per person, the exact outfit and look.
SHOTS: one line per panel, in order: panel number, cut or continuation, shot size and angle, who is visible and where, the place, gaze, the one main action, and when it happens relative to the line.
Keep every spoken line, panel number and time exactly as given: you decide how it looks, not what is said or when.
If something cannot be solved without the user, add one line per problem, in Czech, starting FOR_USER: and naming the panel. Do not write FOR_USER lines for things you solved, nor for end titles, black screens, music or subtitles: those are added after generation."""

    private fun cas(t: Double) = String.format(java.util.Locale.ROOT, "%.2f", t)

    fun zadani(s: SbFilmScene, useky: List<SbPromptyTok.Usek>): String = buildString {
        if (s.scenar.isNotBlank()) append("SCREENPLAY:\n").append(s.scenar.trim()).append("\n\n")
        val fotky = SbPromptyTok.jmenaFotek(s)
        if (fotky.isNotEmpty()) {
            val prvni = if (s.seStoryboardem) 2 else 1
            if (s.seStoryboardem) append("Picture 1 is the storyboard.\n")
            fotky.forEachIndexed { i, j -> append("Picture ${i + prvni} is a photo of $j.\n") }
            append("\n")
        }
        val vzhled = SbKnihovnaFilm.vzhled(s)
        if (vzhled.isNotEmpty()) append("LOOKS:\n").append(vzhled.entries.joinToString("\n") { "${it.key}: ${it.value}" }).append("\n\n")
        SbPromptyTok.kontinuitaHlidky(s).takeIf { it.isNotBlank() }?.let { append("CONTINUITY: ").append(it).append("\n\n") }
        append("SHOT LIST, ${useky.size} parts generated one after another:\n")
        useky.forEach { x ->
            append("\nPart ${x.k + 1}, ${cas(x.u.sekundy)} s:\n")
            var t = 0.0
            x.u.panely.forEach { p ->
                append("Panel ${p.cislo}, ${cas(t)}-${cas(t + p.sekundy)} s: ${p.popis}")
                SbFilmPrepis.repliky(p.repliky).forEach { (kdo, text) -> append("\n  $kdo says: $text") }
                append("\n")
                t += p.sekundy
            }
            x.stopy.flatMap { st -> st.umisteni.map { m -> st to m } }.forEach { (st, m) ->
                append("  Measured: \"${m.text}\" ${m.kdo} speaks from ${cas(m.startS + m.odS - st.predponaS)} s of this part, ${cas(m.delkaS)} s recording.\n")
            }
        }
    }

    data class Plan(val text: String, val proUzivatele: List<String>)

    fun zOdpovedi(odpoved: String?): Plan? {
        if (ClaudePisar.nepouzitelne(odpoved)) return null
        val radky = odpoved!!.lines()
        val pro = radky.filter { it.trim().startsWith("FOR_USER:") }.map { it.trim().removePrefix("FOR_USER:").trim() }.filter { it.isNotEmpty() }
        val text = radky.filterNot { it.trim().startsWith("FOR_USER:") }.joinToString("\n").trim()
        if (!text.contains("SHOTS:")) return null
        return Plan(text, pro)
    }

    fun doZadani(plan: String): String =
        if (plan.isBlank()) "" else "\n\nThe director's plan for the whole film. It is binding for how every shot looks, and the same in every part. " +
            "Spoken lines and times stay as in the app's shot list:\n" + plan
}
