package cz.promptlab.h3video.higgs

import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket

object HiggsDostupnost {

    enum class Sonda { ODPOVIDA, NEDOSTUPNY }

    const val CEKANI_MS = 5 * 60_000L

    const val LHUTA_SPOUSTECE_MS = 60_000L

    const val SONDA_MS = 3_000

    fun sonda(host: String, port: Int, timeoutMs: Int = SONDA_MS): Sonda = try {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        Sonda.ODPOVIDA
    } catch (e: ConnectException) {

        if (odmitnuto(e.message)) Sonda.ODPOVIDA else Sonda.NEDOSTUPNY
    } catch (e: Exception) {

        Sonda.NEDOSTUPNY
    }

    fun odmitnuto(zprava: String?): Boolean = zprava?.contains("refused", ignoreCase = true) == true

    fun hostPort(url: String): Pair<String, Int>? = runCatching {
        val u = java.net.URI(url.trim())
        val host = u.host ?: return null
        val port = when {
            u.port in 1..65535 -> u.port
            u.scheme.equals("https", ignoreCase = true) -> 443
            else -> 80
        }
        host to port
    }.getOrNull()

    fun cas(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
