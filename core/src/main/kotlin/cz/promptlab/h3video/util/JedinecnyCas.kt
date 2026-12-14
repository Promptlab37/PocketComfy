package cz.promptlab.h3video.util

import java.util.concurrent.atomic.AtomicLong

private val posledni = AtomicLong(0L)

fun jedinecnyCas(): Long {
    val ted = System.currentTimeMillis()
    return posledni.updateAndGet { maxOf(ted, it + 1) }
}
