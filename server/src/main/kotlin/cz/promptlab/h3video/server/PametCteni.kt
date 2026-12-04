package cz.promptlab.h3video.server

import cz.promptlab.h3video.beh.JsonKodek
import cz.promptlab.h3video.data.SbCteniTok
import cz.promptlab.h3video.data.SbScenarCteni
import org.json.JSONObject
import java.io.File

class PametCteni(private val soubor: File?) {

    inner class Mapa<K, V : Any>(private val klic: String, private val trida: Class<V>, private val zKlice: (String) -> K) {
        internal val obsah = LinkedHashMap<K, V>()

        operator fun get(k: K): V? = synchronized(this@PametCteni) { obsah[k] }

        operator fun set(k: K, v: V) = synchronized(this@PametCteni) {
            obsah.remove(k)
            obsah[k] = v
            while (obsah.size > MAX) obsah.remove(obsah.keys.first())
            uloz()
        }

        val size: Int get() = synchronized(this@PametCteni) { obsah.size }

        internal fun doJson(): JSONObject = JSONObject().also { o ->
            obsah.forEach { (k, v) -> runCatching { o.put(k.toString(), JsonKodek.naJson(v as Any)) } }
        }

        internal fun zJson(o: JSONObject?) {
            o ?: return
            o.keys().forEach { k ->
                runCatching { obsah[zKlice(k)] = JsonKodek.zJson(o.getJSONObject(k), trida) }
            }
            while (obsah.size > MAX) obsah.remove(obsah.keys.first())
        }

        internal val nazev get() = klic
    }

    val listy = Mapa("listy", SbCteniTok.Vysledek::class.java) { it }
    val scenare = Mapa("scenare", SbScenarCteni::class.java) { it.toInt() }

    init {
        runCatching {
            soubor?.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.let { JSONObject(it) }?.let { o ->
                listy.zJson(o.optJSONObject(listy.nazev))
                scenare.zJson(o.optJSONObject(scenare.nazev))
            }
        }
    }

    private fun uloz() {
        val f = soubor ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp")
            tmp.writeText(JSONObject().put(listy.nazev, listy.doJson()).put(scenare.nazev, scenare.doJson()).toString(), Charsets.UTF_8)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    companion object {
        const val MAX = 8
    }
}
