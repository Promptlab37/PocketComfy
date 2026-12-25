package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.PomocneVstupy
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.security.MessageDigest

object SlozkaVstupu {

    const val PROMENNA = "POCKETCOMFY_VSTUPY"

    private fun prepinac(argv: List<String>, jmeno: String): String? {
        var hodnota: String? = null
        argv.forEachIndexed { i, a ->
            if (a == jmeno && i + 1 < argv.size) hodnota = argv[i + 1]
            else if (a.startsWith("$jmeno=")) hodnota = a.substringAfter('=')
        }
        return hodnota?.ifBlank { null }
    }

    fun podle(argv: List<String>, uzly: List<String>): File? {
        prepinac(argv, "--input-directory")?.let { d -> return File(d).takeIf { it.isAbsolute } }
        prepinac(argv, "--base-directory")?.let { d -> return File(d).takeIf { it.isAbsolute }?.let { File(it, "input") } }
        return uzly.firstOrNull()?.let { File(it) }?.takeIf { it.isAbsolute }?.absoluteFile?.normalize()?.parentFile?.let { File(it, "input") }
    }

    fun mistni(url: String): Boolean = runCatching { URI(url).host }.getOrNull()
        ?.trim('[', ']')?.lowercase() in setOf("127.0.0.1", "localhost", "::1")

    fun zjisti(most: KomfyMost): File? {
        if (!mistni(most.adresa)) return null
        System.getenv(PROMENNA)?.ifBlank { null }?.let { d -> return File(d).takeIf { it.isDirectory } }
        return runCatching {
            val (kod, stav) = most.get("/system_stats")
            if (kod != 200) return null
            val argv = JSONObject(stav).optJSONObject("system")?.optJSONArray("argv").retezce()
            val (kod2, cesty) = most.get("/internal/folder_paths")
            val uzly = if (kod2 == 200) JSONObject(cesty).optJSONArray("custom_nodes").retezce() else emptyList()
            podle(argv, uzly)?.takeIf { it.isDirectory }
        }.getOrNull()
    }

    private fun JSONArray?.retezce(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { optString(it) }.filter { it.isNotBlank() }
}

class UklidVstupu(

    private val slozka: () -> File?,

    private val fronta: () -> String?,
) {
    private class Zaznam(val velikost: Long, val cas: Long, val otisk: String)

    private val zamek = Any()

    private val nase = HashMap<String, Zaznam>()

    private val drzi = HashMap<String, Int>()
    private var slozkaPamet: File? = null
    private var slozkaDo = 0L

    private fun slozkaTed(): File? {
        val ted = System.currentTimeMillis()
        synchronized(zamek) { if (ted < slozkaDo) return slozkaPamet }
        val d = slozka()
        synchronized(zamek) {
            slozkaPamet = d
            slozkaDo = ted + if (d != null) 600_000 else 60_000
        }
        return d
    }

    private fun soubor(d: File, jmeno: String): File? {
        if (jmeno.isBlank() || jmeno.contains("..") || jmeno.contains(':') || jmeno.startsWith("/")) return null
        return File(d, jmeno).takeIf { it.canonicalPath.startsWith(d.canonicalPath + File.separator) }
    }

    inner class Beh : PomocneVstupy {
        private val moje = LinkedHashSet<String>()

        override fun predNahranim(jmeno: String) {
            val d = slozkaTed() ?: return
            val f = soubor(d, jmeno) ?: return
            synchronized(zamek) {
                if (moje.add(jmeno)) drzi[jmeno] = (drzi[jmeno] ?: 0) + 1
                if (!f.exists()) return

                val z = nase[jmeno]
                if (z == null || z.velikost != f.length() || z.cas != f.lastModified()) {
                    nase.remove(jmeno)
                    cizi += jmeno
                }
            }
        }

        override fun nahrano(jmeno: String, soubor: File) {
            val d = slozkaTed() ?: return
            val f = soubor(d, jmeno) ?: return
            val otisk = runCatching { otisk(soubor) }.getOrNull() ?: return
            synchronized(zamek) {

                if (jmeno !in moje || jmeno in cizi || !f.isFile || f.length() != soubor.length()) return
                nase[jmeno] = Zaznam(f.length(), f.lastModified(), otisk)
            }
        }

        fun konec() = synchronized(zamek) {
            moje.forEach { j ->
                val n = (drzi[j] ?: 1) - 1
                if (n > 0) drzi[j] = n else { drzi.remove(j); cizi -= j }
            }
            moje.clear()
        }
    }

    private val cizi = HashSet<String>()

    fun beh(): Beh = Beh()

    fun uklid(): Int {
        if (synchronized(zamek) { nase.keys.none { it !in drzi } }) return 0
        val d = slozkaTed()
        val vefronte = fronta()
        synchronized(zamek) {
            val volne = nase.keys.filter { it !in drzi }
            if (d == null || vefronte == null) return volne.size
            var zbyva = 0
            for (j in volne) {
                if (vefronte.contains(j) || vefronte.contains(jsonAscii(j))) { zbyva++; continue }
                val z = nase.getValue(j)
                val f = soubor(d, j)
                val porad = f != null && f.isFile && f.length() == z.velikost && f.lastModified() == z.cas &&
                    runCatching { otisk(f) }.getOrNull() == z.otisk

                if (!porad || f!!.delete()) nase.remove(j) else zbyva++
            }
            return zbyva
        }
    }

    private fun jsonAscii(s: String): String = buildString {
        s.forEach { c -> if (c.code < 128) append(c) else append(92.toChar()).append('u').append("%04x".format(c.code)) }
    }

    private fun otisk(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { v ->
            val b = ByteArray(1 shl 16)
            while (true) {
                val n = v.read(b)
                if (n < 0) break
                md.update(b, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {

        fun nad(most: KomfyMost) = UklidVstupu({ SlozkaVstupu.zjisti(most) }) {
            runCatching { most.get("/queue") }.getOrNull()?.takeIf { it.first == 200 }?.second
        }
    }
}
