package cz.promptlab.h3video.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object ZmenyHistorie {
    private val _pocet = MutableStateFlow(0L)
    val pocet: StateFlow<Long> = _pocet.asStateFlow()

    fun zapsano(predtim: String?, potom: String) {
        if (predtim != potom) _pocet.update { it + 1 }
    }
}
