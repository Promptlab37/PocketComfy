package cz.promptlab.h3video.comfy

import java.net.URI

object TailnetAdresa {

    fun jeTailnet(url: String): Boolean {
        val host = runCatching { URI(url.trim()).host }.getOrNull()?.trim('[', ']') ?: return false
        return jeTailnetHost(host)
    }

    fun jeTailnetHost(host: String): Boolean {
        val h = host.lowercase()
        if (h.endsWith(".ts.net")) return true
        if (h.startsWith("fd7a:115c:a1e0:")) return true
        val casti = h.split('.')
        if (casti.size != 4) return false
        val c = casti.map { it.toIntOrNull() ?: return false }
        if (c.any { it !in 0..255 }) return false

        return c[0] == 100 && c[1] in 64..127
    }
}
