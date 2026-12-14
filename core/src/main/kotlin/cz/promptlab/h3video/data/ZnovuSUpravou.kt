package cz.promptlab.h3video.data

import org.json.JSONObject
import java.io.File

object ZnovuSUpravou {

    const val VERZE = 1

    const val MAX_ZNAKU = 40_000

    const val MISTNI = "mistni/"

    const val SNIMKU_V_HISTORII = 30

    fun jenUNejnovejsich(historie: List<VideoItem>): List<VideoItem> {
        val seSnimkem = historie.filter { it.zadani.isNotEmpty() }
        if (seSnimkem.size <= SNIMKU_V_HISTORII) return historie
        val nechat = seSnimkem.sortedByDescending { it.createdAt }.take(SNIMKU_V_HISTORII).map { it.id }.toSet()
        return historie.map { if (it.zadani.isEmpty() || it.id in nechat) it else it.copy(zadani = "") }
    }

    data class Snimek(
        val karta: Mode,
        val pole: JSONObject,

        val mistni: Map<String, String>,
    )

    fun klic(f: File): String = "${f.absolutePath}|${f.length()}|${f.lastModified()}"

    fun mistniSoubor(klic: String?): File? {
        val k = klic ?: return null
        val cas = k.substringAfterLast('|', "").toLongOrNull() ?: return null
        val zbytek = k.substringBeforeLast('|')
        val velikost = zbytek.substringAfterLast('|', "").toLongOrNull() ?: return null
        val f = File(zbytek.substringBeforeLast('|'))
        return f.takeIf { it.isFile && it.length() == velikost && it.lastModified() == cas && velikost > 0 }
    }

    fun snimek(m: Mode, s: Koncepty.StavKaret, naPc: (File) -> String?): String {
        val mistni = LinkedHashMap<String, String>()
        val pole = Koncepty.naPole(m, s) { f ->
            if (!f.isFile) null else {
                val k = klic(f)
                val jmeno = naPc(f)?.takeIf { it.isNotBlank() && !it.startsWith(MISTNI) }
                    ?: mistni.entries.firstOrNull { it.value == k && it.key.startsWith(MISTNI) }?.key
                    ?: (MISTNI + mistni.size + "." + f.extension.lowercase().filter { it.isLetterOrDigit() }.take(5).ifEmpty { "bin" })
                mistni[jmeno] = k
                jmeno
            }
        } ?: return ""
        val json = JSONObject().put("v", VERZE).put("karta", m.name).put("pole", pole)
            .put("mistni", JSONObject().also { o -> mistni.forEach { (jmeno, k) -> o.put(jmeno, k) } }).toString()
        return if (json.length > MAX_ZNAKU) "" else json
    }

    fun rozeber(raw: String): Snimek? {
        if (raw.isBlank()) return null
        val j = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val karta = Mode.entries.firstOrNull { it.name == j.optString("karta") }?.takeIf { Koncepty.umi(it) } ?: return null
        val pole = j.optJSONObject("pole") ?: return null
        val mistni = j.optJSONObject("mistni")?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty()
        return Snimek(karta, pole, mistni)
    }

    fun karta(item: VideoItem): Mode? {
        if (item.sHudbou || item.upravy.isNotBlank()) return null
        rozeber(item.zadani)?.let { return it.karta }
        return Mode.entries.firstOrNull { it.name == item.mode }?.nahradniKarta?.takeIf { it.nabizena }
    }

    fun jmenaPodle(s: Snimek): (File) -> String? = { f ->
        val k = klic(f)
        s.mistni.entries.firstOrNull { it.value == k }?.key ?: "?"
    }

    fun jine(vlastni: JSONObject?, vracene: JSONObject?): Boolean =
        vlastni != null && !Koncepty.prazdne(vlastni) && (vracene == null || !Koncepty.stejne(vlastni, vracene))

    fun textDoStavu(m: Mode, text: String, s: Koncepty.StavKaret): Koncepty.StavKaret? {
        if (text.isBlank()) return null
        return when (m) {

            Mode.IMAGE, Mode.SBLIST, Mode.THREESTEP ->
                Koncepty.prevezmi(m, JSONObject().put("params", JSONObject().put("prompt", text)), s).first
            Mode.EDIT -> s.copy(edit = s.edit.copy(prompt = text))
            Mode.ALLINONE -> s.copy(aio = s.aio.copy(prompt = text))
            Mode.INPAINT -> if (text == cz.promptlab.h3video.comfy.InpaintBuilder.SPOUSTEC_ODSTRANENI) null
                else s.copy(inpaint = s.inpaint.copy(prompt = text))
            Mode.MUSIC -> s.copy(music = s.music.copy(styl = text))
            else -> null
        }
    }
}
