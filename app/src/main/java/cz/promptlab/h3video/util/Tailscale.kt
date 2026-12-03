package cz.promptlab.h3video.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import cz.promptlab.h3video.comfy.TailnetAdresa
import cz.promptlab.h3video.data.t
import kotlinx.coroutines.delay

object Tailscale {

    const val BALICEK = "com.tailscale.ipn"
    private const val AKCE_ZAPNOUT = "com.tailscale.ipn.CONNECT_VPN"

    const val CEKANI_MS = 20_000L

    enum class Vysledek {

        NIC,

        ZAPNUTO,

        NEPODARILO,
    }

    fun vpnBezi(ctx: Context): Boolean = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val site = buildList {
            cm.activeNetwork?.let { add(it) }
            @Suppress("DEPRECATION")
            addAll(cm.allNetworks)
        }
        site.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }.getOrDefault(false)

    fun nainstalovany(ctx: Context): Boolean = runCatching {
        ctx.packageManager.getPackageInfo(BALICEK, 0); true
    }.getOrElse { it !is PackageManager.NameNotFoundException && it !is RuntimeException }

    fun zapni(ctx: Context): Boolean = runCatching {
        ctx.sendBroadcast(
            Intent(AKCE_ZAPNOUT).setPackage(BALICEK)

                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
        )
        true
    }.getOrDefault(false)

    fun otevriIntent(ctx: Context): Intent? =
        runCatching { ctx.packageManager.getLaunchIntentForPackage(BALICEK) }.getOrNull()

    fun hlaskaNepodarilo(): String =
        t("Tailscale v telefonu je vypnutý a nepodařilo se ho zapnout. Otevři aplikaci Tailscale a zapni ho — pak to pokračuje samo.")

    suspend fun zajisti(ctx: Context, serverUrl: String, hlaska: (String) -> Unit): Vysledek {
        if (!TailnetAdresa.jeTailnet(serverUrl)) return Vysledek.NIC
        if (vpnBezi(ctx)) return Vysledek.NIC
        if (!nainstalovany(ctx)) return Vysledek.NIC
        hlaska(t("V telefonu není zapnutý Tailscale — zapínám ho…"))
        if (!zapni(ctx)) return Vysledek.NEPODARILO
        val od = System.currentTimeMillis()
        while (System.currentTimeMillis() - od < CEKANI_MS) {
            delay(1_000)
            if (vpnBezi(ctx)) {
                hlaska(t("Tailscale běží, připojuji se k počítači…"))

                delay(2_000)
                return Vysledek.ZAPNUTO
            }
        }
        hlaska(hlaskaNepodarilo())
        return Vysledek.NEPODARILO
    }
}
