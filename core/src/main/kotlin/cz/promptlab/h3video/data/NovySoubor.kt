package cz.promptlab.h3video.data

import java.io.File

object NovySoubor {
    fun nahrad(novy: File, cil: File, stare: List<File>): File? {
        if (!novy.isFile || novy.length() <= 0) return null
        if (cil != novy && !novy.renameTo(cil)) {

            if (!(cil.delete() && novy.renameTo(cil))) { novy.delete(); return null }
        }
        stare.filter { it != cil && it.exists() }.forEach { it.delete() }
        return cil
    }
}
