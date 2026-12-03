package cz.promptlab.h3video.data

import java.io.File

class KnihovnaUloziste(
    val koren: File,

    private val obrazek: (zdroj: File, cil: File) -> Boolean = { z, c -> z.copyTo(c, overwrite = true); true },
) {
    private val seznam get() = File(koren, SOUBOR)

    fun slozka(id: String): File = File(koren, id.takeIf { KnihovnaPostav.bezpecneId(it) } ?: error("id"))

    fun soubor(p: PostavaKnihovny, f: FotkaPostavy): File = File(slozka(p.id), f.soubor)
    fun soubor(id: String, jmeno: String): File = File(slozka(id), jmeno)

    @Synchronized
    fun nacti(): List<PostavaKnihovny> = runCatching { KnihovnaPostav.seznamZJson(seznam.readText()) }.getOrDefault(emptyList())

    @Synchronized
    fun uloz(postavy: List<PostavaKnihovny>) {
        koren.mkdirs()
        val tmp = File(koren, "$SOUBOR.part")
        tmp.writeText(KnihovnaPostav.seznamDoJson(postavy).toString())
        if (!tmp.renameTo(seznam)) { tmp.copyTo(seznam, overwrite = true); tmp.delete() }
    }

    @Synchronized
    fun ulozPostavu(p: PostavaKnihovny, ted: Long = System.currentTimeMillis()): PostavaKnihovny {
        val vsechny = nacti()
        val stara = vsechny.firstOrNull { it.id == p.id }
        val zmena = stara == null || KnihovnaPostav.otisk(stara, null) != KnihovnaPostav.otisk(p, null) ||
            stara.varianty != p.varianty || stara.jmeno != p.jmeno || stara.prezdivky != p.prezdivky || stara.stitek != p.stitek
        val nova = p.copy(
            verze = if (stara == null) 1 else if (zmena) stara.verze + 1 else stara.verze,
            vytvoreno = stara?.vytvoreno ?: ted, upraveno = if (zmena) ted else (stara?.upraveno ?: ted),

            preklady = (stara?.preklady.orEmpty() + p.preklady),
        )
        uloz(if (stara == null) vsechny + nova else vsechny.map { if (it.id == p.id) nova else it })
        uklid(nova)
        return nova
    }

    @Synchronized
    fun pridejPreklady(id: String, preklady: Map<String, String>) {
        if (preklady.isEmpty()) return
        val vsechny = nacti()
        uloz(vsechny.map { if (it.id == id) it.copy(preklady = it.preklady + preklady) else it })
    }

    @Synchronized
    fun smaz(id: String) {
        uloz(nacti().filter { it.id != id })
        runCatching { slozka(id).deleteRecursively() }
    }

    fun uklid(p: PostavaKnihovny) {
        val drzi = (p.fotky.map { it.soubor } + listOfNotNull(p.hlas?.soubor?.takeIf { it.isNotBlank() })).toSet()
        slozka(p.id).listFiles()?.forEach { f -> if (f.isFile && f.name !in drzi) f.delete() }
    }

    fun zahod(id: String) {
        if (nacti().none { it.id == id }) runCatching { slozka(id).deleteRecursively() } else nacti().first { it.id == id }.let(::uklid)
    }

    fun pridejFotku(id: String, zdroj: File, role: RoleFotky, varianta: String?, hotovy: Boolean = false): FotkaPostavy? {
        val d = slozka(id).apply { mkdirs() }
        val tmp = File(d, "novy_${System.nanoTime()}.part")
        return try {

            val ok = if (hotovy) runCatching { zdroj.copyTo(tmp, overwrite = true); true }.getOrDefault(false) else obrazek(zdroj, tmp)
            if (!ok || !tmp.isFile || tmp.length() == 0L) return null
            val sha = KnihovnaPostav.sha(tmp.readBytes())
            val cil = File(d, "${sha.take(16)}.jpg")
            if (cil.exists()) tmp.delete() else if (!tmp.renameTo(cil)) { tmp.copyTo(cil, overwrite = true); tmp.delete() }
            FotkaPostavy(cil.name, sha, role, if (role == RoleFotky.OBLECENI) varianta else null)
        } finally { tmp.delete() }
    }

    fun pridejHlas(id: String, zdroj: File, nazev: String): HlasPostavy? {
        if (!zdroj.isFile) return null
        val d = slozka(id).apply { mkdirs() }
        val ext = zdroj.extension.lowercase().takeIf { it in setOf("wav", "mp3", "flac", "ogg", "m4a") } ?: "wav"
        val sha = KnihovnaPostav.sha(zdroj.readBytes())
        val cil = File(d, "hlas_${sha.take(12)}.$ext")
        if (!cil.exists()) zdroj.copyTo(cil)
        return HlasPostavy(soubor = cil.name, nazev = nazev)
    }

    companion object {
        const val SOUBOR = "postavy.json"
        const val SLOZKA = "postavy"
    }
}
