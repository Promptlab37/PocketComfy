package cz.promptlab.h3video.server

import cz.promptlab.h3video.util.ZdrojeRegistr
import java.io.File

const val PORT = 8195
const val COMFY = "http://127.0.0.1:8188"

fun verzeSluzby(): String = runCatching {
    object {}.javaClass.getResourceAsStream("/pocketcomfy-verze.txt")?.bufferedReader()?.use { it.readText().trim() }
}.getOrNull()?.ifBlank { null } ?: "?"

fun argumenty(args: Array<String>): Map<String, String> {
    val m = HashMap<String, String>()
    var i = 0
    while (i < args.size) {
        val k = args[i]
        require(k.startsWith("--") && i + 1 < args.size) { "Čekám dvojice --klic hodnota, dostal jsem „$k“." }
        m[k.removePrefix("--")] = args[i + 1]
        i += 2
    }
    val znam = setOf("zdroje", "port", "comfy", "higgs", "claude", "data", "modely")
    (m.keys - znam).firstOrNull()?.let { error("Neznámý přepínač --$it (umím ${znam.joinToString { "--$it" }}).") }
    return m
}

fun main(args: Array<String>) {
    val a = try {
        argumenty(args)
    } catch (e: IllegalArgumentException) {
        System.err.println(e.message)
        System.err.println("Použití: java -jar pocketcomfy-core-server.jar [--zdroje <složka res/raw>] [--port $PORT] [--comfy $COMFY|none]")
        kotlin.system.exitProcess(2)
    } catch (e: IllegalStateException) {
        System.err.println(e.message)
        kotlin.system.exitProcess(2)
    }
    val slozka = a["zdroje"]?.let { File(it) } ?: ZdrojeSoubory.vychoziSlozka()
    if (slozka == null || !slozka.isDirectory) {
        System.err.println("Složka zdrojů nenalezena${slozka?.let { " (${it.absolutePath})" } ?: ""}; zadej --zdroje <cesta k app/src/main/res/raw>.")
        kotlin.system.exitProcess(2)
    }
    val zdroje = ZdrojeSoubory(slozka)
    ZdrojeRegistr.zdroje = zdroje

    cz.promptlab.h3video.data.SbDialogy.emoceVHlasu = true
    val port = a["port"]?.toIntOrNull() ?: PORT
    val comfy = (a["comfy"] ?: COMFY).takeUnless { it.equals("none", ignoreCase = true) }
    val claude = a["claude"]?.let { it.lowercase() in setOf("ano", "on", "true", "1") } ?: true
    val data = a["data"]?.let { File(it) } ?: File(System.getProperty("user.home"), ".pocketcomfy/jadro")
    val higgs = a["higgs"] ?: PredkrokySluzba.HIGGS

    val modely = (a["modely"] ?: cz.promptlab.h3video.higgs.HiggsLauncher(higgs).base).takeUnless { it.equals("none", ignoreCase = true) }
    ClaudeVolba.napojPc(higgs)
    val sluzba = HttpSluzba(port, zdroje, comfy?.let { KomfyMost(it) }, verzeSluzby(), higgs, claude, data, modely)
    sluzba.start()
    println("pocketcomfy-core ${sluzba.verze}: http://127.0.0.1:${sluzba.skutecnyPort}  zdroje=${slozka.absolutePath}  comfy=${comfy ?: "bez ComfyUI"}")
    Runtime.getRuntime().addShutdownHook(Thread { sluzba.stop() })

    Thread.currentThread().join()
}
