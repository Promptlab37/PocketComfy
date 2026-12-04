package cz.promptlab.h3video.server

import cz.promptlab.h3video.util.Zdroje
import java.io.File

class ZdrojeSoubory(val slozka: File) : Zdroje {

    init {
        check(slozka.isDirectory) { "Složka zdrojů neexistuje: ${slozka.absolutePath}" }
    }

    fun soubor(nazev: String): File? = PRIPONY.asSequence()
        .map { File(slozka, "$nazev.$it") }
        .firstOrNull { it.isFile }

    override fun text(nazev: String): String {
        val f = soubor(nazev)
            ?: error("Zdroj „$nazev“ není ve složce ${slozka.absolutePath} (hledáno ${PRIPONY.joinToString { "$nazev.$it" }}).")
        return f.readText(Charsets.UTF_8)
    }

    fun sablony(): List<String> = slozka.listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("workflow_") && it.name.endsWith(".json") }
        .map { it.name.removeSuffix(".json") }
        .sorted()

    companion object {
        val PRIPONY = listOf("json", "txt")

        fun vychoziSlozka(): File? {
            val kandidati = ArrayList<File>()
            runCatching {
                val jar = File(ZdrojeSoubory::class.java.protectionDomain.codeSource.location.toURI())
                val odJaru = if (jar.isFile) jar.parentFile else jar
                kandidati += File(odJaru, "../app/src/main/res/raw")
                kandidati += File(odJaru, "../../../app/src/main/res/raw")
                kandidati += File(odJaru, "../../../../app/src/main/res/raw")
            }
            val cwd = File(System.getProperty("user.dir"))
            kandidati += File(cwd, "app/src/main/res/raw")
            kandidati += File(cwd, "../app/src/main/res/raw")
            return kandidati.map { it.canonicalFile }.firstOrNull { it.isDirectory }
        }
    }
}
