package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.JsonKodek
import cz.promptlab.h3video.data.GenParams
import org.json.JSONObject
import java.io.File

class Nastaveni(private val soubor: File?) {

    @Volatile private var params: JSONObject = nacti()

    private fun nacti(): JSONObject = runCatching {
        soubor?.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.let { JSONObject(it).optJSONObject("params") }
    }.getOrNull() ?: JSONObject()

    fun params(): JSONObject = synchronized(this) { JSONObject(params.toString()) }

    fun doplnParams(pozadavek: JSONObject) {
        val v = cz.promptlab.h3video.beh.PrevodZadani.sNastavenim(pozadavek, params())
        v.keys().forEach { pozadavek.put(it, v.get(it)) }
    }

    fun uloz(zmena: JSONObject): JSONObject = synchronized(this) {
        val nove = JSONObject(params.toString())
        val znamo = JsonKodek.popisTridy(GenParams::class.java).optJSONArray("pole")
            ?.let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("jmeno") }.toSet() }
        zmena.keys().forEach { k ->
            if (k == "mode") return@forEach
            if (znamo != null && k !in znamo) throw ChybaZadani("Neznámé nastavení „$k“ (pole GenParams).", "nastaveni")
            if (zmena.isNull(k)) nove.remove(k) else nove.put(k, zmena.get(k))
        }
        try {
            JsonKodek.zJson(JSONObject(nove.toString()), GenParams::class.java)
        } catch (e: JsonKodek.KodekChyba) {
            throw ChybaZadani("Nastavení: ${e.message}", "nastaveni")
        }
        soubor?.let { f ->
            f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp")
            tmp.writeText(JSONObject().put("params", nove).toString(2), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
        params = nove
        params()
    }
}
