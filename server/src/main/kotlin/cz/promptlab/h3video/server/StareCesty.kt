package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.HotovyGraf
import cz.promptlab.h3video.beh.NahraneSoubory
import cz.promptlab.h3video.beh.PlatformaBehu
import cz.promptlab.h3video.beh.StavbaGrafu
import cz.promptlab.h3video.beh.UzlyServeru
import cz.promptlab.h3video.beh.ZadaniBehu
import cz.promptlab.h3video.comfy.ComfyException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

internal object StareCesty {

    const val KOD_PREDKROK = "predkrok"

    private val BEZ_VYLEPSOVACE = setOf("llama uzel chybi", "zadny model")

    const val POZNAMKA_BEZ_COMFY =
        "ComfyUI neodpovídá (nebo služba běží bez něj): graf je bez údajů ze serveru, s výchozími hodnotami šablon."

    class Postaveno(val hotovy: HotovyGraf, val poznamky: List<String>) {
        val graf: JSONObject get() = hotovy.graf
    }

    class TolerantniUzly(private val zaklad: UzlyServeru?) : UzlyServeru {
        @Volatile var neodpovida: Boolean = false
            private set

        private fun <T> zkus(vychozi: T, f: (UzlyServeru) -> T): T {
            val z = zaklad ?: run { neodpovida = true; return vychozi }
            return try {
                f(z)
            } catch (e: Exception) {
                neodpovida = true
                vychozi
            }
        }

        override fun objectInfo(trida: String): JSONObject? = zkus(null) { it.objectInfo(trida) }
        override fun loraNames(): List<String> = zkus(emptyList()) { it.loraNames() }
        override fun loraMetadata(jmeno: String): JSONObject? = zkus(null) { it.loraMetadata(jmeno) }
        override fun existuje(url: String): Boolean? = zkus(null) { it.existuje(url) }
        override fun viewUrl(soubor: String, slozka: String, typ: String): String =
            zaklad?.viewUrl(soubor, slozka, typ) ?: soubor
    }

    object BezPredkroku : PlatformaBehu {
        override suspend fun navrhAPockej(wf: JSONObject, postup: Float): String = throw ChybaZadani(
            "Tahle volba potřebuje předkrok s jazykovým modelem (vylepšení zadání / návrh záběrů), " +
                "který stará cesta /karty/*/graf neumí. Vypni ji, nebo použij POST /beh.",
            KOD_PREDKROK,
        )
        override fun faze(poznamka: String?, postup: Float?) {}
        override fun rozmeryObrazku(f: File): Pair<Int, Int>? = null
    }

    fun bezVylepseni(z: ZadaniBehu): ZadaniBehu = z.copy(
        params = z.params.copy(qwen21Vylepsit = false, flux3Pup = false, obrazekVylepsit = false),
        editScene = z.editScene?.copy(qwen21Vylepsit = false, flux3Pup = false, vylepsit = false),
        h3ImageScene = z.h3ImageScene?.copy(vylepsit = false),
    )

    fun postav(
        z: ZadaniBehu,
        n: NahraneSoubory,
        uzly: UzlyServeru?,
        platforma: PlatformaBehu = BezPredkroku,
    ): Postaveno {
        val tol = TolerantniUzly(uzly)
        val poznamky = ArrayList<String>()

        val sledovana = object : PlatformaBehu by platforma {
            override fun vylepseniPreskoceno(text: String) {
                val duvod = if (tol.neodpovida) "Vylepšení zadání vynecháno: ComfyUI neodpovídá, jazykový model na něm nejde najít."
                else "Vylepšení zadání vynecháno: ${cz.promptlab.h3video.data.t(text)}"
                if (duvod !in poznamky) poznamky += duvod
                platforma.vylepseniPreskoceno(text)
            }
        }
        val hotovy = try {
            sestav(z, n, tol, sledovana)
        } catch (e: ComfyException) {
            if (e.message !in BEZ_VYLEPSOVACE) throw ChybaZadani(e.userMessage, "stavba")
            poznamky += if (tol.neodpovida) "Vylepšení zadání vynecháno: ComfyUI neodpovídá, jazykový model na něm nejde najít."
            else "Vylepšení zadání vynecháno: ${e.userMessage}"
            try {
                sestav(bezVylepseni(z), n, tol, platforma)
            } catch (e2: ComfyException) {
                throw ChybaZadani(e2.userMessage, "stavba")
            }
        }
        if (tol.neodpovida) poznamky.add(0, POZNAMKA_BEZ_COMFY)
        return Postaveno(hotovy, poznamky)
    }

    private fun sestav(z: ZadaniBehu, n: NahraneSoubory, uzly: UzlyServeru, platforma: PlatformaBehu): HotovyGraf =
        runBlocking { StavbaGrafu.sestav(z, z.params, n, uzly, platforma) }
}
