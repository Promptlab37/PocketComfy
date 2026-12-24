package cz.promptlab.h3video.asistent

class ChybyRozpoznavani(private val maxKlienta: Int = 3, private val maxZaneprazdnen: Int = 2) {
    private var klienta = 0
    private var zaneprazdnen = 0

    fun slysim() {
        klienta = 0
        zaneprazdnen = 0
    }

    fun chybaKlienta(): Boolean = ++klienta < maxKlienta

    fun zaneprazdneno(): Long? = if (++zaneprazdnen > maxZaneprazdnen) null else 400L * zaneprazdnen
}
