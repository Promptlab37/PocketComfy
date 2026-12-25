package cz.promptlab.h3video.beh

import java.io.File

interface PomocneVstupy {

    fun predNahranim(jmeno: String)

    fun nahrano(jmeno: String, soubor: File)
}
