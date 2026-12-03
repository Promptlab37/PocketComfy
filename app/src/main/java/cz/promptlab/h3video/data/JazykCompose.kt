package cz.promptlab.h3video.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object JazykCompose : Jazyk.Drzak {
    override var volba: Jazyk.Volba by mutableStateOf(Jazyk.Volba.SYSTEM)

    fun nainstaluj() {
        Jazyk.drzak = this
    }
}
