package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.UUID

object UlohyPocitace {
    const val PREDPONA_APPKY = "appka-"
    const val PREDPONA_WEBU = "web-"
    const val KLIC = "pocketcomfy"
    const val MAX_ZADANI = 300

    const val OKNO_HISTORIE_MS = 24L * 3600 * 1000
    const val MAX_HISTORIE = 20

    private val moje: MutableSet<String> = Collections.synchronizedSet(HashSet())

    fun noveIdKlienta(): String = (PREDPONA_APPKY + UUID.randomUUID().toString()).also { moje += it }

    fun prevezmiKlienta(clientId: String) { moje += clientId }

    fun jeMojeKlient(clientId: String?): Boolean = clientId != null && clientId in moje

    fun popis(zdroj: String, karta: String, zadani: String, od: Long = System.currentTimeMillis()): JSONObject =
        JSONObject()
            .put("zdroj", zdroj)
            .put("karta", karta)
            .put("zadani", zadani.trim().take(MAX_ZADANI))
            .put("od", od)

    fun popisAppky(karta: String, zadani: String, od: Long = System.currentTimeMillis(), mod: String = ""): JSONObject =
        popis("appka", karta, zadani, od).apply { if (mod.isNotBlank()) put("mod", mod) }

    fun doplnExtra(extra: JSONObject?, popis: JSONObject?): JSONObject? {
        if (popis == null) return extra
        val kopie = if (extra == null) JSONObject() else JSONObject(extra.toString())
        if (!kopie.has(KLIC)) kopie.put(KLIC, JSONObject(popis.toString()))
        return kopie
    }

    enum class Odkud { WEB, MOBIL, JINE, ASISTENT }
    enum class Stav { FRONTA, BEZI, HOTOVO, CHYBA }

    data class Vystup(val soubor: String, val podslozka: String, val typ: String, val druh: String) {

        val cesta: String get() = if (podslozka.isBlank()) soubor else "$podslozka/$soubor"
    }

    data class Uloha(
        val promptId: String,
        val odkud: Odkud,

        val karta: String,
        val zadani: String,
        val stav: Stav,

        val poradi: Int,

        val od: Long,
        val vystupy: List<Vystup> = emptyList(),

        val pomocny: Boolean = false,

        val zrusena: Boolean = false,
    ) {
        val maPopis: Boolean get() = karta.isNotBlank() && !pomocny
    }

    data class Historie(val ulohy: List<Uloha>,  val bezPopisu: Int)

    fun odkud(extra: JSONObject?): Odkud {
        when (extra?.optJSONObject(KLIC)?.optString("zdroj")) {
            "web" -> return Odkud.WEB
            "appka" -> return Odkud.MOBIL
            "asistent" -> return Odkud.ASISTENT
        }
        val cid = extra?.optString("client_id").orEmpty()
        return when {
            cid.startsWith(PREDPONA_WEBU) -> Odkud.WEB
            cid.startsWith(PREDPONA_APPKY) -> Odkud.MOBIL
            else -> Odkud.JINE
        }
    }

    private fun zakladUlohy(polozka: JSONArray, stav: Stav, poradi: Int): Uloha {
        val extra = polozka.optJSONObject(3)
        val p = extra?.optJSONObject(KLIC)
        return Uloha(
            promptId = polozka.optString(1),
            odkud = odkud(extra),
            karta = p?.optString("karta").orEmpty().trim(),
            zadani = p?.optString("zadani").orEmpty().trim().take(MAX_ZADANI),
            stav = stav,
            poradi = poradi,
            od = p?.optLong("od")?.takeIf { it > 0 } ?: extra?.optLong("create_time") ?: 0L,
            pomocny = p?.optBoolean("pomocny") == true,
        )
    }

    private fun jeMoje(polozka: JSONArray, mojePromptId: Set<String>, mojeKlient: (String?) -> Boolean): Boolean {
        val extra = polozka.optJSONObject(3)
        return polozka.optString(1) in mojePromptId || mojeKlient(extra?.optString("client_id"))
    }

    fun zFronty(
        fronta: JSONObject,
        mojePromptId: Set<String> = emptySet(),
        mojeKlient: (String?) -> Boolean = ::jeMojeKlient,
    ): List<Uloha> {
        val bezi = fronta.optJSONArray("queue_running") ?: JSONArray()
        val ceka = fronta.optJSONArray("queue_pending") ?: JSONArray()
        val vysledek = ArrayList<Uloha>()
        for (i in 0 until bezi.length()) {
            val u = bezi.optJSONArray(i) ?: continue
            if (!jeMoje(u, mojePromptId, mojeKlient)) vysledek += zakladUlohy(u, Stav.BEZI, 0)
        }
        val cekajici = (0 until ceka.length()).mapNotNull { ceka.optJSONArray(it) }.sortedBy { it.optDouble(0) }
        cekajici.forEachIndexed { i, u ->

            if (!jeMoje(u, mojePromptId, mojeKlient)) vysledek += zakladUlohy(u, Stav.FRONTA, i + 1)
        }
        return vysledek
    }

    fun zHistorie(
        historie: JSONObject,
        ted: Long = System.currentTimeMillis(),
        mojePromptId: Set<String> = emptySet(),
        mojeKlient: (String?) -> Boolean = ::jeMojeKlient,
        okno: Long = OKNO_HISTORIE_MS,
        max: Int = MAX_HISTORIE,
    ): Historie {
        val ulohy = ArrayList<Uloha>()
        var bezPopisu = 0
        for (pid in historie.keys()) {
            val zaznam = historie.optJSONObject(pid) ?: continue
            val polozka = zaznam.optJSONArray("prompt") ?: continue
            if (jeMoje(polozka, mojePromptId, mojeKlient)) continue
            val status = zaznam.optJSONObject("status")

            val zrusena = jePrerusena(status)
            val chyba = status?.optString("status_str") == "error"
            if (!zrusena && !chyba && status?.optBoolean("completed") != true) continue
            val konec = konecUlohy(status)
            val zaklad = zakladUlohy(polozka, if (zrusena || chyba) Stav.CHYBA else Stav.HOTOVO, 0)
                .let { if (it.promptId.isBlank()) it.copy(promptId = pid) else it }
                .copy(zrusena = zrusena)
            val cas = konec.takeIf { it > 0 } ?: zaklad.od
            if (cas > 0 && ted - cas > okno) continue
            if (!zaklad.maPopis) { bezPopisu++; continue }
            ulohy += zaklad.copy(od = cas, vystupy = vystupy(zaznam.optJSONObject("outputs")))
        }
        ulohy.sortByDescending { it.od }
        return Historie(ulohy.take(max), bezPopisu)
    }

    private fun jePrerusena(status: JSONObject?): Boolean {
        val zpravy = status?.optJSONArray("messages") ?: return false
        return (0 until zpravy.length()).any { zpravy.optJSONArray(it)?.optString(0) == "execution_interrupted" }
    }

    private fun konecUlohy(status: JSONObject?): Long {
        val zpravy = status?.optJSONArray("messages") ?: return 0L
        var nej = 0L
        for (i in 0 until zpravy.length()) {
            val z = zpravy.optJSONArray(i) ?: continue
            val cas = z.optJSONObject(1)?.optLong("timestamp") ?: 0L
            if (cas > nej) nej = cas
        }
        return nej
    }

    fun vystupy(outputs: JSONObject?): List<Vystup> {
        if (outputs == null) return emptyList()
        val vse = ArrayList<Vystup>()

        val uzly = outputs.keys().asSequence().toList().sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
        for (uzel in uzly) {
            val o = outputs.optJSONObject(uzel) ?: continue
            for (klic in o.keys()) {
                val pole = o.opt(klic) as? JSONArray ?: continue
                for (i in 0 until pole.length()) {
                    val f = pole.optJSONObject(i) ?: continue
                    val jmeno = f.optString("filename")
                    if (jmeno.isBlank()) continue
                    val druh = druhSouboru(jmeno) ?: continue
                    val v = Vystup(jmeno, f.optString("subfolder"), f.optString("type").ifBlank { "output" }, druh)
                    if (v !in vse) vse += v
                }
            }
        }
        val trvale = vse.filter { it.typ == "output" }
        return trvale.ifEmpty { vse }
    }

    fun druhSouboru(jmeno: String): String? {
        val p = jmeno.substringAfterLast('.', "").lowercase()
        return when (p) {
            "png", "jpg", "jpeg", "webp", "gif" -> "obrazek"
            "mp4", "webm", "mov", "mkv" -> "video"
            "mp3", "wav", "flac", "ogg", "m4a", "opus" -> "zvuk"
            "glb", "gltf", "obj", "ply", "fbx" -> "3d"
            else -> null
        }
    }

    data class SouborPc(

        val soubor: String,
        val druh: String,
        val velikost: Long,

        val cas: Long,

        val skupina: String? = null,
    ) {
        val jmeno: String get() = soubor.substringAfterLast('/')
        val podslozka: String get() = if ('/' in soubor) soubor.substringBeforeLast('/') else ""
    }

    fun souboryGalerie(odpoved: JSONObject): List<SouborPc> {
        val pole = odpoved.optJSONArray("soubory") ?: return emptyList()
        return (0 until pole.length()).mapNotNull { i ->
            val o = pole.optJSONObject(i) ?: return@mapNotNull null
            val s = o.optString("soubor").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val druh = o.optString("druh").ifBlank { if (o.optBoolean("video")) "video" else druhSouboru(s) ?: "obrazek" }
            SouborPc(s, druh, o.optLong("velikost"), (o.optDouble("cas", 0.0) * 1000).toLong(),
                o.optString("skupina").takeIf { it.isNotBlank() })
        }
    }

    data class DlazdicePc(val klic: String, val soubory: List<SouborPc>) {
        val sada: Boolean get() = soubory.size > 1
    }

    fun dlazdice(soubory: List<SouborPc>, seskupit: Boolean): List<DlazdicePc> {
        val vysledek = ArrayList<DlazdicePc>()
        val sady = HashMap<String, Int>()
        val clenove = ArrayList<MutableList<SouborPc>>()
        for (s in soubory) {
            val g = s.skupina
            if (seskupit && g != null) {
                val i = sady[g]
                if (i != null) { clenove[i].add(s); continue }
                sady[g] = clenove.size
            }
            clenove.add(mutableListOf(s))
        }
        for (c in clenove) vysledek.add(DlazdicePc(c.first().skupina?.takeIf { seskupit && c.size > 1 }?.let { "sada:$it" } ?: c.first().soubor, c))
        return vysledek
    }

    fun klicDne(casMs: Long, zona: java.util.TimeZone = java.util.TimeZone.getDefault()): String {
        if (casMs <= 0) return ""
        val c = java.util.Calendar.getInstance(zona).apply { timeInMillis = casMs }
        return "${c.get(java.util.Calendar.YEAR)}-${c.get(java.util.Calendar.DAY_OF_YEAR)}"
    }

    fun dniZpet(casMs: Long, ted: Long = System.currentTimeMillis(), zona: java.util.TimeZone = java.util.TimeZone.getDefault()): Int {
        fun pulnoc(ms: Long) = java.util.Calendar.getInstance(zona).apply {
            timeInMillis = ms; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        return Math.round((pulnoc(ted) - pulnoc(casMs)) / 86_400_000.0).toInt()
    }

    data class MistniPolozka(
        val id: String,

        val cesta: String,
        val jmeno: String,

        val velikost: Long,
    )

    data class PlanSouladu(val smazat: List<String>, val priradit: Map<String, String>, val nahrat: List<String>)

    fun planSouladu(mistni: List<MistniPolozka>, naPc: List<SouborPc>, smazaneNaPc: Collection<String>): PlanSouladu {
        val cestyPc = naPc.mapTo(HashSet()) { it.soubor }
        val podleJmena = naPc.groupBy { it.jmeno to it.velikost }
        val vKosi = smazaneNaPc.toHashSet()
        val jmenaVKosi = smazaneNaPc.mapTo(HashSet()) { it.substringAfterLast('/') }
        val smazat = ArrayList<String>()
        val priradit = LinkedHashMap<String, String>()
        val nahrat = ArrayList<String>()
        for (m in mistni) {
            if (m.cesta.isNotBlank()) {
                when {
                    m.cesta in cestyPc -> Unit
                    m.cesta in vKosi -> smazat += m.id
                    m.velikost >= 0 -> nahrat += m.id
                }
                continue
            }
            if (m.velikost < 0) continue
            val shoda = podleJmena[m.jmeno to m.velikost]?.firstOrNull()
            when {
                shoda != null -> priradit[m.id] = shoda.soubor

                m.jmeno in jmenaVKosi -> Unit
                else -> nahrat += m.id
            }
        }
        return PlanSouladu(smazat, priradit, nahrat)
    }

    fun smazaneCesty(odpoved: JSONObject): List<String> {
        val pole = odpoved.optJSONArray("smazane") ?: return emptyList()
        return (0 until pole.length()).mapNotNull { pole.optJSONObject(it)?.optString("soubor")?.takeIf { s -> s.isNotBlank() } }
    }
}
