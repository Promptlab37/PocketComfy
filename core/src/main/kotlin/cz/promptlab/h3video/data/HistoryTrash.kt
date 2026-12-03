package cz.promptlab.h3video.data

import java.io.File

object HistoryTrash {
    fun move(source: File, target: File): Boolean = runCatching {
        source.isFile && !target.exists() && source.renameTo(target)
    }.getOrDefault(false)
}
