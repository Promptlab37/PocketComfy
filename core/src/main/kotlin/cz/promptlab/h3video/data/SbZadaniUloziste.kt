package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SbZadaniUloziste(private val koren: File, private val pracovni: File) {

    data class Polozka(val id: String, val nazev: String, val cas: Long)

    data class Nahrane(val stav: JSONObject, val cteniPlati: Boolean, val zadaniPlati: Boolean)

    private fun slozka(id: String) = File(koren, id)

    fun seznam(): List<Polozka> = (koren.listFiles() ?: emptyArray()).filter { it.isDirectory }.mapNotNull { d ->
        runCatching {
            val m = JSONObject(File(d, META).readText())
            Polozka(d.name, m.optString("nazev"), m.optLong("cas"))
        }.getOrNull()
    }.sortedByDescending { it.cas }

    fun uloz(
        nazev: String, stav: JSONObject, cteniPlati: Boolean, zadaniPlati: Boolean,
        ted: Long = System.currentTimeMillis(),
    ): Polozka {
        var t = ted
        while (slozka("z$t").exists()) t++
        val id = "z$t"
        val d = slozka(id).apply { mkdirs() }
        val jmeno = nazev.trim().ifBlank { VYCHOZI_NAZEV }
        try {
            var n = 0
            val kopie = HashMap<String, File>()
            val jmena = JSONObject()
            val prepsany = prepis(stav) { f ->
                kopie.getOrPut(f.absolutePath) {
                    File(d, "${n++}_${f.name}").also { f.copyTo(it, overwrite = true); jmena.put(it.name, f.name) }
                }
            } as JSONObject
            File(d, META).writeText(
                JSONObject().put("nazev", jmeno).put("cas", t)
                    .put("cteniPlati", cteniPlati).put("zadaniPlati", zadaniPlati)
                    .put("jmena", jmena).put("stav", prepsany).toString(),
            )
        } catch (e: Exception) {
            d.deleteRecursively()
            throw e
        }
        return Polozka(id, jmeno, t)
    }

    fun nacti(id: String, ted: Long = System.currentTimeMillis()): Nahrane? = runCatching {
        val m = JSONObject(File(slozka(id), META).readText())
        val stav = m.getJSONObject("stav")
        val jmena = m.optJSONObject("jmena")
        var t = ted
        while (File(pracovni, "zadani_$t").exists()) t++
        val cil = File(pracovni, "zadani_$t")
        val kopie = HashMap<String, File>()
        val novy = prepis(stav) { f ->
            kopie.getOrPut(f.absolutePath) {

                var c = File(cil, jmena?.optString(f.name)?.takeIf { it.isNotBlank() } ?: puvodniJmeno(f.name)); var i = 1
                while (c.exists()) c = File(File(cil, "${i++}"), c.name)
                c.parentFile?.mkdirs()
                f.copyTo(c)
            }
        } as JSONObject
        Nahrane(novy, m.optBoolean("cteniPlati"), m.optBoolean("zadaniPlati"))
    }.getOrNull()

    fun smaz(id: String) { slozka(id).deleteRecursively() }

    private fun prepis(v: Any?, mapa: (File) -> File): Any? = when (v) {

        is JSONObject -> JSONObject().also { o ->
            v.keys().forEach { k -> o.put(if (jeCesta(k) && File(k).isFile) mapa(File(k)).absolutePath else k, prepis(v.opt(k), mapa)) }
        }
        is JSONArray -> JSONArray().also { a -> for (i in 0 until v.length()) a.put(prepis(v.opt(i), mapa)) }
        is String -> {
            val t = v.trim()
            when {
                jeCesta(t) && File(t).isFile -> mapa(File(t)).absolutePath
                t.startsWith("{") -> runCatching { JSONObject(t) }.getOrNull()?.let { j ->
                    if (obsahujeSoubor(j)) (prepis(j, mapa) as JSONObject).toString() else v
                } ?: v
                t.startsWith("[") -> runCatching { JSONArray(t) }.getOrNull()?.let { j ->
                    if (obsahujeSoubor(j)) (prepis(j, mapa) as JSONArray).toString() else v
                } ?: v
                else -> v
            }
        }
        else -> v
    }

    private fun obsahujeSoubor(v: Any?): Boolean = when (v) {
        is JSONObject -> v.keys().asSequence().any { (jeCesta(it) && File(it).isFile) || obsahujeSoubor(v.opt(it)) }
        is JSONArray -> (0 until v.length()).any { obsahujeSoubor(v.opt(it)) }
        is String -> v.trim().let { t ->
            (jeCesta(t) && File(t).isFile) ||
                (t.startsWith("{") && runCatching { JSONObject(t) }.getOrNull()?.let(::obsahujeSoubor) == true) ||
                (t.startsWith("[") && runCatching { JSONArray(t) }.getOrNull()?.let(::obsahujeSoubor) == true)
        }
        else -> false
    }

    private fun jeCesta(t: String) = t.length < 1024 && !t.contains('\n') &&
        (t.startsWith("/") || Regex("""^[A-Za-z]:[\\/]""").containsMatchIn(t))

    companion object {
        const val META = "zadani.json"
        const val VYCHOZI_NAZEV = "Zadání"

        fun puvodniJmeno(n: String) = n.replaceFirst(Regex("""^\d+_"""), "").ifBlank { n }
    }
}
