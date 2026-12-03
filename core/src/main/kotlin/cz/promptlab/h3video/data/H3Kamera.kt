package cz.promptlab.h3video.data

object H3Kamera {

    fun najeti(koho: String, konec: String) =
        "Slow dolly in. Movement: the camera moves physically forward in a straight line toward $koho. " +
            "Speed: slow and constant for the whole shot. End: it finishes on $konec."

    fun odjezd(koho: String, konec: String) =
        "Slow dolly out. Movement: the camera moves physically backward in a straight line away from $koho. " +
            "Speed: slow and constant for the whole shot. End: it finishes on $konec."

    fun zoom(koho: String, konec: String) =
        "Slow zoom in. Movement: the camera stays in place while the lens zooms gradually toward $koho. " +
            "Speed: slow and constant for the whole shot. End: it finishes on $konec."

    fun jizda(doprava: Boolean, konec: String) =
        "Truck ${if (doprava) "right" else "left"}. Movement: the camera slides sideways to the ${if (doprava) "right" else "left"} " +
            "parallel to the scene. Speed: slow and constant for the whole shot. Framing: same distance and height. End: it finishes on $konec."

    const val STATICKA = "Locked-off static shot. Movement: the camera holds one fixed position for the whole shot. " +
        "Speed: still and steady. End: it finishes with the same framing."

    const val DRZI_KONEC = "The camera holds the framing reached at the end of the previous part, steady and continuous."
}

enum class TalkKamera(private val titleCs: String) {
    STATICKA("Statická"),
    NAJETI("Pomalé najetí"),
    ODJEZD("Pomalý odjezd");

    val title: String get() = t(titleCs)

    companion object {
        fun z(nazev: String?): TalkKamera = entries.firstOrNull { it.name == nazev } ?: STATICKA
    }
}
