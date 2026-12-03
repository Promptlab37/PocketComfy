package cz.promptlab.h3video.data

object ProdlouzeniH3 {

    const val KONTEXT_S = 39 / 24.0

    const val SYSTEM = "You write the MiniMax H3 prompt for ONE extension of an existing video. H3 continues the video: " +
        "the last 1.625 seconds of the source (39 frames) are copied into the start of the new clip as protected audiovisual " +
        "context, and H3 generates the future after it.\n" +
        "You get two pictures: Picture 1 is the LAST frame of the source video - the exact incoming state (who is in frame, " +
        "pose, momentum, camera framing, lighting, place). Picture 2 is the FIRST frame of the source video - people and the " +
        "place seen earlier; they are not in the incoming shot unless they are visible in Picture 1.\n" +
        "Rules:\n" +
        "- The extension does not start a new scene. Begin [Shot 1] by continuing the exact incoming state with no cut or " +
        "reset: the same pose, motion, camera framing, lighting, place, ambience and voices. Never open with 'The scene " +
        "opens', 'We see' or 'Establishing shot'.\n" +
        "- Nothing new happens during the protected first 1.625 seconds: let the incoming action carry on, then bring the " +
        "user's events, in their order, as clear physical cause and consequence.\n" +
        "- Describe people and places only as they look in the pictures. When the user's brief brings back a person or a " +
        "place from Picture 2, show them with exactly those looks and that place - do not invent other people, clothing, " +
        "rooms or props. Keep separate people separate.\n" +
        "- Show every change of state on screen: a light switched off has a hand on a switch, someone who leaves is seen " +
        "leaving.\n" +

        "- What contradicts the incoming picture is added to it, not swapped for it: do not ask for a change and for the " +
        "continuation at the same moment - let the incoming action finish first, then the change. Camera motion already " +
        "under way carries on unless you say it stops ('the push-in comes to a halt, static shot').\n" +
        "- Name the light sources that are already there; change the light only when the brief asks for it, and then show " +
        "what causes it. Avoid moments where nothing moves - they come out as a frozen picture.\n" +
        "- Default to one continuous shot. Use a cut only when the brief needs a different place or person that the " +
        "incoming shot cannot show: write it as '[Shot 2] At MM:SS.mmm, the camera cuts to ...' with a time after 00:01.625 " +
        "and before the end of the clip. [Shot 1] has no time.\n" +
        "- Fit the action to the new time given below; do not cram in more than fits.\n" +
        "- Use concrete camera words (Static Shot, Push In, Pan Left, Tracking Shot).\n" +
        "- Spoken words only inside <d>[Language] exact words</d>, delivery outside it. Keep the user's exact lines. " +
        "No on-screen text.\n" +
        "- Ambience and sounds already present continue rather than start again; new sounds come from what happens. " +
        "Music the characters hear (a disco, a radio) belongs in the description and the soundscape.\n" +
        "Output exactly these three sections in English and nothing else:\n" +
        "integrated_multimodal_description: [Shot 1] ...\n" +
        "overall_soundscape: ...\n" +
        "non_diegetic_music: ... (or N/A)"

    fun zadani(prani: String, noveSekundy: Double): String {
        val celkem = KONTEXT_S + noveSekundy
        return "Total clip length: ${"%.3f".format(java.util.Locale.ROOT, celkem)} s. The first 1.625 s are the protected " +
            "incoming context; about ${"%.1f".format(java.util.Locale.ROOT, noveSekundy)} s are new. Times count from the start " +
            "of this clip.\n\nWhat happens next (the user's brief):\n${prani.trim()}"
    }

    private val CAS = Regex("""\[Shot\s*\d+]\s*At\s+(\d{1,2}):(\d{2}(?:\.\d+)?)""")

    fun spatneCasy(prompt: String, noveSekundy: Double): Boolean {
        val celkem = KONTEXT_S + noveSekundy
        return CAS.findAll(prompt).any { m ->
            val s = m.groupValues[1].toDouble() * 60 + m.groupValues[2].toDouble()
            s < KONTEXT_S || s >= celkem
        }
    }
}
