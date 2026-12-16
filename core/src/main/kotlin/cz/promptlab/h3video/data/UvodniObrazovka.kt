package cz.promptlab.h3video.data

object UvodniObrazovka {
    fun pustitDal(ted: Boolean, adresaZadana: Boolean, dokonceno: Boolean): Boolean = when {
        !adresaZadana -> false
        dokonceno -> true
        else -> ted
    }
}
