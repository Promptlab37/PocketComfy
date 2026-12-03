package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object KnihovnaZip {

    const val MANIFEST = "knihovna.json"
    const val CHAR_MANIFEST = "manifest.json"
    const val CHAR_MAGIC = "INLINECHAR"
    const val CHAR_FORMAT = 1
    private val CHAR_PODPIS = "{\"magic\":\"$CHAR_MAGIC\",\"format_version\":"

    const val MAX_POLOZEK = 400
    const val MAX_SOUBOR = 30L * 1024 * 1024
    const val MAX_CELKEM = 300L * 1024 * 1024
    const val MAX_MANIFEST = 1024 * 1024
    const val MAX_POPIS = 4000
    private val PRIPONY = setOf("jpg", "jpeg", "png", "webp", "wav", "mp3", "flac", "ogg", "m4a")

    class ChybaImportu(zprava: String) : Exception(zprava)

    fun precti(vstup: InputStream): Map<String, ByteArray> {
        val out = LinkedHashMap<String, ByteArray>()
        var celkem = 0L
        ZipInputStream(vstup.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                if (out.size >= MAX_POLOZEK) throw ChybaImportu(t("Archiv má příliš mnoho souborů."))
                val jmeno = e.name.replace('\\', '/')
                if (jmeno in out) throw ChybaImportu(t("Archiv je poškozený."))
                val buf = java.io.ByteArrayOutputStream()
                val b = ByteArray(64 * 1024)
                var n: Int
                var soubor = 0L
                while (zip.read(b).also { n = it } > 0) {
                    soubor += n; celkem += n
                    if (soubor > MAX_SOUBOR || celkem > MAX_CELKEM) throw ChybaImportu(t("Archiv je příliš velký."))
                    buf.write(b, 0, n)
                }
                out[jmeno] = buf.toByteArray()
            }
        }
        return out
    }

    fun jeChar(polozky: Map<String, ByteArray>): Boolean =
        polozky[CHAR_MANIFEST]?.let { String(it.copyOfRange(0, minOf(it.size, 64)), Charsets.UTF_8).startsWith(CHAR_PODPIS) } == true

    fun cistyPopis(t: String): String = t
        .replace(Regex("""<\s*/?\s*(?:Subject|Picture|Audio|Video|d)\b[^>]*>""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""\[\s*Shot\s*\d+\s*]""", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("""[ \t]+"""), " ").trim().take(MAX_POPIS)

    private fun pripona(cesta: String) = cesta.substringAfterLast('.', "").lowercase()

    data class Prichozi(
        val postava: PostavaKnihovny,
        val fotky: List<Triple<RoleFotky, String?, ByteArray>>,
        val hlas: Pair<ByteArray, String>?,
    )

    fun zH3postavy(polozky: Map<String, ByteArray>): List<Prichozi> {
        val manifest = polozky[MANIFEST] ?: throw ChybaImportu(t("Soubor není knihovna postav."))
        if (manifest.size > MAX_MANIFEST) throw ChybaImportu(t("Archiv je poškozený."))
        val postavy = KnihovnaPostav.seznamZJson(String(manifest, Charsets.UTF_8))
        return postavy.map { p ->
            fun data(jmeno: String) = polozky["${KnihovnaUloziste.SLOZKA}/${p.id}/$jmeno"]?.takeIf { pripona(jmeno) in PRIPONY }
            val fotky = p.fotky.mapNotNull { f -> data(f.soubor)?.let { Triple(f.role, f.varianta, it) } }
            val hlas = p.hlas?.soubor?.takeIf { it.isNotBlank() }?.let { j -> data(j)?.let { it to pripona(j) } }
            Prichozi(
                p.copy(
                    jmeno = p.jmeno.take(80), vzhled = cistyPopis(p.vzhled), prezdivky = p.prezdivky.map { it.take(80) },
                    varianty = p.varianty.map { it.copy(nazev = it.nazev.take(40), popis = cistyPopis(it.popis)) },
                    preklady = p.preklady.mapValues { cistyPopis(it.value) },
                ),
                fotky, hlas,
            )
        }
    }

    fun zChar(polozky: Map<String, ByteArray>): Prichozi {
        val raw = polozky[CHAR_MANIFEST] ?: throw ChybaImportu(t("Soubor není postava .char."))
        if (raw.size > 256 * 1024 || !jeChar(polozky)) throw ChybaImportu(t("Soubor není postava .char."))
        val m = runCatching { JSONObject(String(raw, Charsets.UTF_8)) }.getOrNull() ?: throw ChybaImportu(t("Soubor není postava .char."))
        if (m.optInt("format_version", 0) > CHAR_FORMAT) throw ChybaImportu(t("Postava .char je v novějším formátu."))
        fun clen(cesta: String): ByteArray? {
            if (cesta.isBlank() || cesta.startsWith("/") || ".." in cesta) return null
            return polozky[cesta]?.takeIf { d -> !(d.size >= 4 && d[0] == 'P'.code.toByte() && d[1] == 'K'.code.toByte() && d[2] == 3.toByte() && d[3] == 4.toByte()) }
        }
        val refs = m.optJSONArray("refs") ?: JSONArray()
        val pocty = mutableMapOf<RoleFotky, Int>()
        val fotky = (0 until refs.length()).mapNotNull { i ->
            val r = refs.optJSONObject(i) ?: return@mapNotNull null
            if ((r.optString("origin").ifBlank { "original" }) != "original") return@mapNotNull null
            val role = when (r.optString("role").ifBlank { "face" }) { "body" -> RoleFotky.CELA; "cloth" -> RoleFotky.OBLECENI; else -> RoleFotky.TVAR }
            val max = when (role) { RoleFotky.TVAR -> RoleFotky.MAX_TVARI; RoleFotky.CELA -> RoleFotky.MAX_CELA; RoleFotky.OBLECENI -> RoleFotky.MAX_OBLECENI }
            if ((pocty[role] ?: 0) >= max) return@mapNotNull null
            val cesta = r.optString("path")
            if (pripona(cesta) !in PRIPONY) return@mapNotNull null
            val d = clen(cesta) ?: return@mapNotNull null
            pocty[role] = (pocty[role] ?: 0) + 1
            Triple(role, if (role == RoleFotky.OBLECENI) PostavaKnihovny.VYCHOZI_VARIANTA else null, d)
        }
        val popis = m.optJSONObject("text")?.optString("path")?.let(::clen)?.let { cistyPopis(String(it, Charsets.UTF_8)) }.orEmpty()

        val hlas = m.optJSONObject("reserved")?.optJSONObject("voice")?.let { v ->
            val cesty = listOfNotNull(v.optJSONObject("payload")?.optString("path"),
                v.optJSONArray("samples")?.optJSONObject(0)?.optString("path"))
            cesty.filter { it.startsWith("voice/") && ".." !in it && pripona(it) == "wav" }.firstNotNullOfOrNull { c -> clen(c)?.let { it to "wav" } }
        }
        val id = m.optString("char_id").takeIf { KnihovnaPostav.bezpecneId(it) } ?: java.util.UUID.randomUUID().toString()
        if (fotky.none { it.first == RoleFotky.TVAR } && fotky.isEmpty()) throw ChybaImportu(t("Postava .char nemá žádnou fotku."))
        return Prichozi(
            PostavaKnihovny(
                id = id, jmeno = m.optString("name").trim().take(80).ifBlank { "Postava" },
                vzhled = popis,

                preklady = if (popis.isNotBlank()) mapOf(KnihovnaPostav.klicPrekladu(popis) to popis) else emptyMap(),
                vytvoreno = m.optLong("created_at") * 1000, upraveno = m.optLong("modified_at") * 1000,
            ),
            fotky, hlas,
        )
    }

    fun importuj(vstup: InputStream): List<Prichozi> {
        val p = try { precti(vstup) } catch (e: ChybaImportu) { throw e } catch (e: Exception) {
            throw ChybaImportu(t("Soubor nejde přečíst."))
        }
        return when {
            jeChar(p) -> listOf(zChar(p))
            MANIFEST in p -> zH3postavy(p)
            else -> throw ChybaImportu(t("Soubor není knihovna postav ani postava .char."))
        }
    }

    fun uloz(prichozi: List<Prichozi>, ul: KnihovnaUloziste, docasne: File): List<PostavaKnihovny> = prichozi.mapNotNull { x ->
        docasne.mkdirs()
        val id = x.postava.id

        val fotky = x.fotky.mapIndexedNotNull { i, (role, varianta, data) ->
            val tmp = File(docasne, "import_${System.nanoTime()}_$i")
            try { tmp.writeBytes(data); ul.pridejFotku(id, tmp, role, varianta) } finally { tmp.delete() }
        }
        val hlas = x.hlas?.let { (data, ext) ->
            val tmp = File(docasne, "hlas_import_${System.nanoTime()}.$ext")
            try { tmp.writeBytes(data); ul.pridejHlas(id, tmp, x.postava.hlas?.nazev?.ifBlank { null } ?: t("vlastní vzorek")) } finally { tmp.delete() }
        } ?: x.postava.hlas?.takeIf { !it.jeVzorek }
        val varianty = x.postava.varianty.ifEmpty { listOf(VariantaObleceni(PostavaKnihovny.VYCHOZI_VARIANTA, "")) }
        val platneVarianty = varianty.map { it.id }.toSet()
        val p = x.postava.copy(
            fotky = fotky.filter { it.role != RoleFotky.OBLECENI || it.varianta in platneVarianty }.distinctBy { it.soubor + it.role + it.varianta },
            hlas = hlas, varianty = varianty,
        )
        if (p.fotky.isEmpty() && p.hlas == null && p.vzhled.isBlank()) null else ul.ulozPostavu(p)
    }

    fun exportuj(postavy: List<PostavaKnihovny>, ul: KnihovnaUloziste, vystup: OutputStream) {
        ZipOutputStream(vystup.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(KnihovnaPostav.seznamDoJson(postavy).toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            postavy.forEach { p ->
                val soubory = p.fotky.map { it.soubor } + listOfNotNull(p.hlas?.soubor?.takeIf { it.isNotBlank() })
                soubory.distinct().forEach { j ->
                    val f = ul.soubor(p.id, j)
                    if (!f.isFile) return@forEach
                    zip.putNextEntry(ZipEntry("${KnihovnaUloziste.SLOZKA}/${p.id}/$j"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    fun exportujChar(
        p: PostavaKnihovny, ul: KnihovnaUloziste, vystup: OutputStream,
        rozmery: (File) -> Pair<Int, Int>?, ted: Long = System.currentTimeMillis(),
    ) {
        val v = p.varianty.first()
        val poradi = p.tvare() + listOfNotNull(p.cela()) + p.obleceni(v.id)
        val cleny = LinkedHashMap<String, ByteArray>()
        val refs = StringBuilder("[")
        poradi.forEachIndexed { i, f ->
            val soubor = ul.soubor(p, f)
            if (!soubor.isFile) return@forEachIndexed
            val data = soubor.readBytes()
            val (w, h) = rozmery(soubor) ?: (0 to 0)
            val cesta = "refs/%03d.jpg".format(cleny.size)
            cleny[cesta] = data
            val role = when (f.role) { RoleFotky.TVAR -> "face"; RoleFotky.CELA -> "body"; RoleFotky.OBLECENI -> "cloth" }
            if (refs.length > 1) refs.append(",")
            refs.append("{\"path\":${q(cesta)},\"sha256\":${q(KnihovnaPostav.sha(data))},\"width\":$w,\"height\":$h,\"origin\":\"original\",\"role\":\"$role\"}")
        }
        refs.append("]")
        val cesky = KnihovnaPostav.vzhledVeVariante(p, v.id)
        val popis = (KnihovnaPostav.anglicky(p, cesky) ?: cesky).trim()
        val text = if (popis.isBlank()) "{}" else {
            val d = popis.toByteArray(Charsets.UTF_8)
            cleny["text/description.md"] = d
            "{\"path\":\"text/description.md\",\"sha256\":${q(KnihovnaPostav.sha(d))}}"
        }
        val hlas = p.hlas?.takeIf { it.jeVzorek }?.let { ul.soubor(p.id, it.soubor) }?.takeIf { it.isFile }?.readBytes()
            ?.takeIf { wavMonoOk(it) }
        val reserved = StringBuilder("{\"adapters\":{},\"video_payloads\":{},\"members\":[]")
        if (hlas != null) {
            cleny["voice/samples/000.wav"] = hlas
            cleny["voice/payload/000.wav"] = hlas
            val sha = KnihovnaPostav.sha(hlas)
            val (sek, rate) = wavInfo(hlas)!!
            reserved.append(",\"voice\":{\"version\":1,\"samples\":[{\"path\":\"voice/samples/000.wav\",\"sha256\":${q(sha)},")
                .append("\"source_name\":\"voice.wav\",\"bytes\":${hlas.size}}],\"payload\":{\"payload_version\":1,\"type\":\"voice\",")
                .append("\"encoder\":{\"id\":\"h3-voice-wav\",\"version\":\"sdk-1\"},\"source_sha256\":${q(sha)},\"path\":\"voice/payload/000.wav\",")
                .append("\"sha256\":${q(sha)},\"sample_rate\":$rate,\"channels\":1,\"seconds\":${"%.3f".format(java.util.Locale.ROOT, sek)}},\"scoring\":{}}")
        }
        reserved.append("}")
        val s = ted / 1000
        val manifest = CHAR_PODPIS + CHAR_FORMAT +
            ",\"char_id\":${q(p.id)},\"name\":${q(p.jmeno)},\"created_at\":${(p.vytvoreno / 1000).takeIf { it > 0 } ?: s}," +
            "\"modified_at\":$s,\"app\":\"h3video\",\"app_version\":\"\",\"refs\":$refs,\"derived\":[],\"text\":$text," +
            "\"payloads\":{},\"scoring\":{},\"hints\":[],\"apply\":{},\"reserved\":$reserved}"
        ZipOutputStream(vystup.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(CHAR_MANIFEST)); zip.write(manifest.toByteArray(Charsets.US_ASCII)); zip.closeEntry()
            cleny.keys.sorted().forEach { k -> zip.putNextEntry(ZipEntry(k)); zip.write(cleny.getValue(k)); zip.closeEntry() }
        }
    }

    private fun q(t: String): String {
        val sb = StringBuilder("\"")
        t.forEach { c ->
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c.code < 0x20 || c.code > 0x7E -> sb.append("\\u%04x".format(c.code))
                else -> sb.append(c)
            }
        }
        return sb.append("\"").toString()
    }

    fun wavInfo(d: ByteArray): Pair<Double, Int>? = runCatching {
        if (d.size < 44 || String(d, 0, 4, Charsets.US_ASCII) != "RIFF" || String(d, 8, 4, Charsets.US_ASCII) != "WAVE") return null
        fun le16(i: Int) = (d[i].toInt() and 0xFF) or ((d[i + 1].toInt() and 0xFF) shl 8)
        fun le32(i: Int) = le16(i) or (le16(i + 2) shl 16)
        var i = 12
        var kanaly = 0; var rate = 0; var bity = 0; var data = -1
        while (i + 8 <= d.size) {
            val id = String(d, i, 4, Charsets.US_ASCII); val n = le32(i + 4)
            if (id == "fmt ") { if (le16(i + 8) != 1) return null; kanaly = le16(i + 10); rate = le32(i + 12); bity = le16(i + 22) }
            if (id == "data") { data = n; break }
            i += 8 + n + (n and 1)
        }
        if (bity != 16 || kanaly != 1 || rate !in 8000..192000 || data <= 0) return null
        (data / 2.0 / rate) to rate
    }.getOrNull()

    fun wavMonoOk(d: ByteArray): Boolean = wavInfo(d)?.first?.let { it in 3.0..30.5 } == true
}
