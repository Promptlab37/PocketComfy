package cz.promptlab.h3video.engine

import cz.promptlab.h3video.beh.JsonKodek
import cz.promptlab.h3video.beh.ZadaniBehu
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TrvalaFronta(private val slozka: File, private val korenSouboru: File) {

    fun uloz(run: QueuedRun, s: GenerationEngine.Spusteni, snimek: File?): File? = runCatching {
        slozka.mkdirs()
        val j = JSONObject()
            .put("id", run.id).put("title", run.title).put("prompt", run.prompt)
            .put("zadani", JsonKodek.naJson(s.zadani))
            .put("obrazky", JSONArray(s.obrazky.map { it.path }))
            .put("zvuky", JSONArray(s.zvuky.map { it.path }))
        if (snimek != null) j.put("snimek", snimek.path)
        val cil = File(slozka, "${run.id}.json")
        val docasny = File(slozka, "${run.id}.json.part")
        docasny.writeText(j.toString())
        if (!docasny.renameTo(cil)) { docasny.delete(); return@runCatching null }
        cil
    }.getOrNull()

    class Zapis(
        val soubor: File, val id: Long, val title: String, val prompt: String,
        val spusteni: GenerationEngine.Spusteni, val snimek: GenerationEngine.SnimekVstupu?,
    )

    fun nacti(): List<Zapis> {
        val soubory = slozka.listFiles { f -> f.isFile && f.name.endsWith(".json") }.orEmpty()
        slozka.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
        return soubory.mapNotNull { f ->
            runCatching {
                val j = JSONObject(f.readText())
                val snimek = j.optString("snimek").takeIf { it.isNotEmpty() }?.let { cesta ->
                    val koren = File(cesta)
                    check(koren.isDirectory) { "snímek souborů chybí" }
                    GenerationEngine.SnimekVstupu(koren, mapaSnimku(koren))
                }
                Zapis(
                    f, j.getLong("id"), j.getString("title"), j.getString("prompt"),
                    GenerationEngine.Spusteni(
                        JsonKodek.zJson<ZadaniBehu>(j.getJSONObject("zadani")),
                        cesty(j.getJSONArray("obrazky")), cesty(j.getJSONArray("zvuky")),
                    ),
                    snimek,
                )
            }.getOrElse { f.delete(); null }
        }.sortedBy { it.id }
    }

    private fun cesty(a: JSONArray): List<File> = (0 until a.length()).map { File(a.getString(it)) }

    private fun mapaSnimku(koren: File): Map<String, File> =
        koren.walkTopDown().filter { it.isFile }
            .associateBy { File(korenSouboru, it.relativeTo(koren).path).absolutePath }
}
