package cz.promptlab.h3video.doplnek

class SbMistniChod {
    private var cislo = 0

    @Synchronized fun novy(): Int = ++cislo

    @Synchronized fun zrus() { cislo++ }

    @Synchronized fun plati(beh: Int): Boolean = beh == cislo

    @Synchronized fun kdyzPlati(beh: Int, zapis: () -> Unit): Boolean {
        if (beh != cislo) return false
        zapis()
        return true
    }
}
