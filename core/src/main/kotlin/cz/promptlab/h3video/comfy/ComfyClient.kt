package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.VetaServeru
import cz.promptlab.h3video.data.t
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

open class ComfyException(message: String, val userMessage: String = message) : Exception(message)

class ComfyClient(baseUrl: String) {

    val base: String = baseUrl.trimEnd('/')

    val launcherBase: String = if (base.endsWith("/comfy")) base.removeSuffix("/comfy") + "/spoustec"
        else "http://" + base.substringAfter("://").substringBefore('/').substringBefore(':') + ":$LAUNCHER_PORT"

    private val http: OkHttpClient get() = SDILENY_HTTP
    private val pingClient: OkHttpClient get() = SDILENY_PING
    private val socketClient: OkHttpClient get() = SDILENY_SOCKET

    fun systemStats(): JSONObject = get("/system_stats").use { r ->
        if (!r.isSuccessful) throw ComfyException("system_stats ${r.code}")
        JSONObject(r.body!!.string())
    }

    fun vram(): Pair<Long, Long>? = runCatching { vramZe(systemStats()) }.getOrNull()

    fun dynamickaVram(): Boolean = runCatching { maAimdo(systemStats()) }.getOrDefault(false)

    fun freeMemory(): Boolean = runCatching {
        val payload = JSONObject()
            .put("unload_models", true)
            .put("free_memory", true)
        http.newCall(
            Request.Builder().url("$base/free")
                .post(payload.toString().toRequestBody(JSON)).build()
        ).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun isAlive(): Boolean = runCatching {
        val req = Request.Builder().url("$base/system_stats").build()
        pingClient.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun requestServerStart(): Boolean = runCatching {
        val req = Request.Builder()
            .url("$launcherBase/start")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        pingClient.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun requestServerStop(): Boolean = runCatching {
        val req = Request.Builder()
            .url("$launcherBase/stop")
            .post(ByteArray(0).toRequestBody(null))
            .build()
        pingClient.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun launcherStav(): String? = runCatching {
        val req = Request.Builder().url("$launcherBase/status").build()
        pingClient.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@runCatching null
            JSONObject(r.body!!.string()).optString("comfyui").ifBlank { null }
        }
    }.getOrNull()

    fun launcherAlive(): Boolean = runCatching {
        val req = Request.Builder().url("$launcherBase/status").build()
        pingClient.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun jePocketServer(): Boolean = runCatching {
        val req = Request.Builder().url("$base/status").build()
        pingClient.newCall(req).execute().use { r ->
            r.isSuccessful && JSONObject(r.body!!.string()).optString("server") == "pocketcomfy"
        }
    }.getOrDefault(false)

    fun probe(): String {
        val j = systemStats()
        val sys = j.optJSONObject("system")
        val ver = sys?.optString("comfyui_version") ?: "?"
        val devices = j.optJSONArray("devices")
        val gpu = if (devices != null && devices.length() > 0)
            devices.getJSONObject(0).optString("name") else t("neznámé GPU")
        return "ComfyUI $ver\n$gpu"
    }

    fun uploadImage(bytes: ByteArray, fileName: String): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", fileName, bytes.toRequestBody("image/jpeg".toMediaType()))
            .addFormDataPart("type", "input")
            .addFormDataPart("subfolder", UPLOAD_SUBFOLDER)
            .addFormDataPart("overwrite", "true")
            .build()
        val req = Request.Builder().url("$base/upload/image").post(body).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "upload ${r.code}",
                t("Server odmítl obrázek (HTTP %d).").format(r.code)
            )
            val j = JSONObject(r.body!!.string())
            val name = j.getString("name")
            val sub = j.optString("subfolder", "")
            return if (sub.isEmpty()) name else "$sub/$name"
        }
    }

    fun uploadVystup(bytes: ByteArray, fileName: String): Triple<String, String, String> {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", fileName, bytes.toRequestBody("image/png".toMediaType()))
            .addFormDataPart("type", "output")
            .addFormDataPart("overwrite", "true")
            .build()
        http.newCall(Request.Builder().url("$base/upload/image").post(body).build()).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException("upload ${r.code}", t("Server odmítl obrázek (HTTP %d).").format(r.code))
            val j = JSONObject(r.body!!.string())
            return Triple(j.getString("name"), j.optString("subfolder", ""), j.optString("type", "output"))
        }
    }

    fun uploadDoKonceptu(file: java.io.File, name: String): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", name, file.asRequestBody("application/octet-stream".toMediaType()))
            .addFormDataPart("type", "input")
            .addFormDataPart("subfolder", cz.promptlab.h3video.data.Koncepty.PODSLOZKA)
            .addFormDataPart("overwrite", "true")
            .build()
        val req = Request.Builder().url("$base/upload/image").post(body).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "upload koncept ${r.code}",
                t("Server odmítl soubor (HTTP %d).").format(r.code)
            )
            val j = JSONObject(r.body!!.string())
            val n = j.getString("name")
            val sub = j.optString("subfolder", "")
            return if (sub.isEmpty()) n else "$sub/$n"
        }
    }

    fun uploadMedia(file: java.io.File, name: String): String {
        val mime = when (name.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a", "aac" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            else -> "application/octet-stream"
        }
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", name, file.asRequestBody(mime.toMediaType()))
            .addFormDataPart("type", "input")
            .addFormDataPart("overwrite", "true")
            .build()
        val req = Request.Builder().url("$base/upload/image").post(body).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "upload media ${r.code}",
                t("Server odmítl soubor (HTTP %d).").format(r.code)
            )
            val j = JSONObject(r.body!!.string())
            val n = j.getString("name")
            val sub = j.optString("subfolder", "")
            return if (sub.isEmpty()) n else "$sub/$n"
        }
    }

    fun zajistiTempSlozku() {
        runCatching {

            val png = byteArrayOf(
                0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15.toByte(), 0xC4.toByte(),
                0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
                0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
                0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00,
                0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(),
                0x42, 0x60, 0x82.toByte(),
            )
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "image", "h3app_temp.png",
                    png.toRequestBody("image/png".toMediaType()),
                )
                .addFormDataPart("type", "temp")
                .addFormDataPart("overwrite", "true")
                .build()
            http.newCall(Request.Builder().url("$base/upload/image").post(body).build())
                .execute().close()
        }
    }

    fun objectInfo(cls: String): JSONObject? {
        val enc = java.net.URLEncoder.encode(cls, "UTF-8").replace("+", "%20")
        get("/object_info/$enc").use { r ->
            if (!r.isSuccessful) throw ComfyException("object_info $cls ${r.code}")
            val j = JSONObject(r.body!!.string())
            return if (j.has(cls)) j.getJSONObject(cls) else null
        }
    }

    fun loraMetadata(name: String): JSONObject? = runCatching {
        val url = "$base/view_metadata/loras".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("filename", name)?.build() ?: return null
        pingClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) null else response.body?.string()?.let { JSONObject(it) }
        }
    }.getOrNull()

    fun loraNames(): List<String> {
        get("/object_info/LoraLoaderModelOnly").use { r ->
            if (!r.isSuccessful) throw ComfyException("lora list ${r.code}")
            val arr = JSONObject(r.body!!.string())
                .getJSONObject("LoraLoaderModelOnly")
                .getJSONObject("input").getJSONObject("required")
                .nabidkaArr("lora_name")
            return (0 until arr.length()).map { arr.getString(it) }
        }
    }

    fun refModPostavy(): List<cz.promptlab.h3video.data.RefModPostava>? {
        get("/minimax_h3/refmods").use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw ComfyException("refmods ${r.code}")
            return cz.promptlab.h3video.data.refModyZJson(r.body!!.string())
        }
    }

    fun refModNahled(nazev: String): ByteArray? {
        val q = java.net.URLEncoder.encode(nazev, "UTF-8")
        get("/minimax_h3/refmods/preview?name=$q").use { r -> return if (r.isSuccessful) r.body?.bytes() else null }
    }

    fun unetNames(): List<String> {
        get("/object_info/UNETLoader").use { r ->
            if (!r.isSuccessful) throw ComfyException("unet list ${r.code}")
            val arr = JSONObject(r.body!!.string())
                .getJSONObject("UNETLoader")
                .getJSONObject("input").getJSONObject("required")
                .nabidkaArr("unet_name")
            return (0 until arr.length()).map { arr.getString(it) }
        }
    }

    fun unetGgufNames(): List<String> = runCatching {
        val spec = objectInfo("UnetLoaderGGUF") ?: return emptyList()
        val arr = spec.getJSONObject("input").getJSONObject("required")
            .nabidkaArr("unet_name")
        (0 until arr.length()).map { arr.getString(it) }
    }.getOrDefault(emptyList())

    fun latentNames(): List<String> = runCatching {
        val spec = objectInfo("MiniMaxH3EasyLoadLatent_SatoDive") ?: return emptyList()
        val arr = spec.getJSONObject("input").getJSONObject("required")
            .nabidkaArr("latent_file")

        (0 until arr.length()).map { arr.getString(it) }.filterNot { it.startsWith("(") }
    }.getOrDefault(emptyList())

    fun workflowTemplate(name: String): String {
        get("/h3one/workflow/$name").use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "template $name ${r.code}",
                if (r.code == 404)
                    t("Server šablonu „%s\" nezná. Zkontroluj, že je v ComfyUI nainstalovaný " +
                        "a načtený balík ComfyUI-ALLinONE-MinimaxH3.").format(name)
                else t("Server nevydal šablonu „%s\" (HTTP %d).").format(name, r.code)
            )
            return r.body!!.string()
        }
    }

    fun queuedGraph(promptId: String): JSONObject? = runCatching {
        get("/queue").use { r ->
            if (!r.isSuccessful) return null
            val j = JSONObject(r.body!!.string())
            for (key in listOf("queue_running", "queue_pending")) {
                val arr = j.optJSONArray(key) ?: continue
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONArray(i)
                    if (item.optString(1) == promptId) return item.optJSONObject(2)
                }
            }
            null
        }
    }.getOrNull()

    fun hasAllInOne(): Boolean = runCatching {
        pingClient.newCall(Request.Builder().url("$base/h3one/workflow/t2v.json").build())
            .execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun queuePrompt(workflow: JSONObject, clientId: String, promptId: String, extraData: JSONObject? = null): String {
        val payload = JSONObject()
            .put("prompt", workflow)
            .put("client_id", clientId)
            .put("prompt_id", promptId)

        val vychozi = if (clientId.startsWith(UlohyPocitace.PREDPONA_APPKY)) vychoziPopis?.let { runCatching { it() }.getOrNull() } else null
        val extra = UlohyPocitace.doplnExtra(extraData, vychozi)
        if (extra != null) payload.put("extra_data", extra)
        val req = Request.Builder()
            .url("$base/prompt")
            .post(payload.toString().toRequestBody(JSON))
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ComfyException(
                "prompt ${r.code}: $text",
                describeValidationError(text, r.code)
            )
            return JSONObject(text).optString("prompt_id", promptId)
        }
    }

    fun predTebou(promptId: String): Int = runCatching {
        get("/queue").use { r ->
            if (!r.isSuccessful) return -1
            val j = JSONObject(r.body!!.string())
            val bezi = j.optJSONArray("queue_running") ?: org.json.JSONArray()
            val ceka = j.optJSONArray("queue_pending") ?: org.json.JSONArray()
            for (i in 0 until bezi.length())
                if (bezi.getJSONArray(i).optString(1) == promptId) return 0
            var moje = -1.0
            for (i in 0 until ceka.length()) {
                val u = ceka.getJSONArray(i)
                if (u.optString(1) == promptId) moje = u.optDouble(0)
            }
            if (moje < 0) return -1
            var pred = bezi.length()
            for (i in 0 until ceka.length())
                if (ceka.getJSONArray(i).optDouble(0) < moje) pred++
            pred
        }
    }.getOrDefault(-1)

    fun pocetUloh(): Int? = runCatching {
        get("/queue").use { r ->
            if (!r.isSuccessful) return null
            val j = JSONObject(r.body!!.string())
            (j.optJSONArray("queue_running")?.length() ?: 0) + (j.optJSONArray("queue_pending")?.length() ?: 0)
        }
    }.getOrNull()

    fun queuePosition(promptId: String): Int = runCatching {
        get("/queue").use { r ->
            if (!r.isSuccessful) return -1
            val j = JSONObject(r.body!!.string())
            j.optJSONArray("queue_running")?.let { arr ->
                for (i in 0 until arr.length())
                    if (arr.getJSONArray(i).optString(1) == promptId) return 0
            }
            j.optJSONArray("queue_pending")?.let { arr ->
                var pos = 1
                for (i in 0 until arr.length()) {
                    if (arr.getJSONArray(i).optString(1) == promptId) return pos
                    pos++
                }
            }
            -1
        }
    }.getOrDefault(-1)

    fun promptKnown(promptId: String): Boolean? = runCatching {
        get("/history/$promptId").use { r ->
            if (!r.isSuccessful) return@runCatching null
            if (JSONObject(r.body!!.string()).has(promptId)) return@runCatching true
        }
        get("/queue").use { r ->
            if (!r.isSuccessful) return@runCatching null
            val j = JSONObject(r.body!!.string())
            for (key in listOf("queue_running", "queue_pending")) {
                val arr = j.optJSONArray(key) ?: continue
                for (i in 0 until arr.length())
                    if (arr.getJSONArray(i).optString(1) == promptId) return@runCatching true
            }
            false
        }
    }.getOrNull()

    private fun describeValidationError(text: String, code: Int): String = runCatching {
        val j = JSONObject(text)
        val err = j.optJSONObject("error")
        val head = err?.optString("message") ?: t("Server workflow nepřijal (HTTP %d)").format(code)
        val details = StringBuilder()
        val nodeErrors = j.optJSONObject("node_errors")
        nodeErrors?.keys()?.forEach { k ->
            val errs = nodeErrors.getJSONObject(k).optJSONArray("errors")
            if (errs != null) for (i in 0 until errs.length()) {
                details.append("\n• ").append(t("uzel %s:").format(k)).append(' ').append(errs.getJSONObject(i).optString("message"))
            }
        }
        head + details.toString()
    }.getOrDefault(t("Server workflow nepřijal (HTTP %d)").format(code))

    fun history(promptId: String): JSONObject? = runCatching {
        get("/history/$promptId").use { r ->
            if (!r.isSuccessful) return null
            val j = JSONObject(r.body!!.string())
            if (j.has(promptId)) j.getJSONObject(promptId) else null
        }
    }.getOrNull()

    fun existuje(url: String): Boolean? = runCatching {
        http.newCall(Request.Builder().url(url).head().build()).execute().use { it.isSuccessful }
    }.getOrNull()

    fun posledniUloha(): JSONObject? = runCatching {
        get("/history?max_items=1").use { r ->
            if (!r.isSuccessful) return null
            JSONObject(r.body!!.string())
        }
    }.getOrNull()

    fun interrupt(promptId: String?) {
        runCatching {
            val payload = JSONObject()
            if (promptId != null) payload.put("prompt_id", promptId)
            http.newCall(
                Request.Builder().url("$base/interrupt")
                    .post(payload.toString().toRequestBody(JSON)).build()
            ).execute().close()
        }
    }

    fun deleteFromQueue(promptId: String) {
        runCatching {
            val payload = JSONObject().put("delete", listOf(promptId).toJsonArray())
            http.newCall(
                Request.Builder().url("$base/queue")
                    .post(payload.toString().toRequestBody(JSON)).build()
            ).execute().close()
        }
    }

    fun nodeWarnings(since: String? = null): List<Pair<String, String>> = runCatching {
        get("/internal/logs/raw").use { r ->
            val body = r.body?.string() ?: return emptyList()
            val entries = JSONObject(body).optJSONArray("entries") ?: return emptyList()
            (0 until entries.length()).mapNotNull { i ->
                val o = entries.getJSONObject(i)
                val t = o.optString("t")
                if (since != null && t <= since) return@mapNotNull null

                val m = o.optString("m").replace(Regex("\u001B\\[[0-9;]*m"), "").trim()
                if (m.isEmpty()) null else t to m
            }
        }
    }.getOrDefault(emptyList())

    fun viewUrl(filename: String, subfolder: String, type: String): String {
        val url = "$base/view".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("filename", filename)
            .addQueryParameter("subfolder", subfolder)
            .addQueryParameter("type", type)
            .build()
        return url.toString()
    }

    fun download(
        url: String, target: File, maxBytes: Long = -1L,

        navazat: Boolean = false,
        onProgress: (done: Long, total: Long) -> Unit,
    ): Long {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".part")
        if (!navazat) tmp.delete()
        val uz = if (tmp.isFile) tmp.length() else 0L
        val req = Request.Builder().url(url).apply {
            if (uz > 0) header("Range", "bytes=$uz-")
        }.build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException("download ${r.code}")
            val bodyStream = r.body!!.byteStream()
            val navazuje = r.code == 206 && uz > 0
            val total = r.body!!.contentLength().let { if (it >= 0 && navazuje) it + uz else it }
            if (maxBytes > 0 && total > maxBytes) return total
            java.io.FileOutputStream(tmp, navazuje).use { out ->
                val buf = ByteArray(64 * 1024)
                var read: Int
                var done = if (navazuje) uz else 0L
                var lastReport = 0L
                while (bodyStream.read(buf).also { read = it } != -1) {
                    out.write(buf, 0, read)
                    done += read

                    val now = System.currentTimeMillis()
                    if (now - lastReport > 50) { onProgress(done, total); lastReport = now }
                }
                onProgress(done, total)
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
        return -1L
    }

    fun frontaJson(): JSONObject? = runCatching {
        get("/queue").use { r -> if (r.isSuccessful) JSONObject(r.body!!.string()) else null }
    }.getOrNull()

    fun historieJson(max: Int): JSONObject? = runCatching {
        get("/history?max_items=$max").use { r -> if (r.isSuccessful) JSONObject(r.body!!.string()) else null }
    }.getOrNull()

    val korenPocket: String? get() = if (base.endsWith("/comfy")) base.removeSuffix("/comfy") else null

    private fun pocket(cesta: String): String =
        (korenPocket ?: throw ComfyException("bez pocketcomfy", t("Tohle umí jen server PocketComfy na počítači."))) + cesta

    private fun jsonOdpoved(r: Response): JSONObject {
        val text = r.body?.string().orEmpty()
        val j = runCatching { JSONObject(text) }.getOrNull()
        if (!r.isSuccessful || j == null) throw ComfyException(
            "galerie ${r.code}: ${text.take(200)}",
            VetaServeru.z(j, "chyba") ?: t("Server odpověděl %d.").format(r.code),
        )
        return j
    }

    fun nahledUrl(cesta: String, sirka: Int, verze: String? = null): String? {
        val koren = korenPocket ?: return null
        val b = "$koren/galerie/nahled".toHttpUrlOrNull()?.newBuilder() ?: return null
        b.addQueryParameter("soubor", cesta).addQueryParameter("w", sirka.toString())
        if (!verze.isNullOrBlank()) b.addQueryParameter("v", verze)
        return b.build().toString()
    }

    fun galerieSoubory(max: Int = 2000): JSONObject? = runCatching {
        http.newCall(Request.Builder().url(pocket("/galerie/soubory?max=$max")).build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body!!.string()) else null
        }
    }.getOrNull()

    fun galerieSmazane(odSekund: Double): JSONObject? = runCatching {
        http.newCall(Request.Builder().url(pocket("/galerie/smazane?od=$odSekund")).build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body!!.string()) else null
        }
    }.getOrNull()

    fun kontrolaVidea(cesta: String, znovu: Boolean = false): JSONObject? = runCatching {
        val koren = korenPocket ?: return null
        val pozadavek = if (znovu) {
            Request.Builder().url("$koren/galerie/kontrola")
                .post(JSONObject().put("soubor", cesta).toString().toRequestBody(JSON)).build()
        } else {
            val url = "$koren/galerie/kontrola".toHttpUrlOrNull()?.newBuilder()?.addQueryParameter("soubor", cesta)?.build()
                ?: return null
            Request.Builder().url(url).build()
        }
        http.newCall(pozadavek).execute().use { r ->
            val text = r.body?.string().orEmpty()
            val j = runCatching { JSONObject(text) }.getOrNull()
            when {
                r.isSuccessful -> j

                j != null && j.has("chyba") && r.code != 404 -> JSONObject().put("stav", "chyba").put("chyba", VetaServeru.z(j, "chyba").orEmpty())
                else -> null
            }
        }
    }.getOrNull()

    fun skryteUlohy(): Set<String> = runCatching {
        http.newCall(Request.Builder().url(pocket("/ulohy/skryte")).build()).execute().use { r ->
            if (!r.isSuccessful) return@use emptySet()
            val pole = JSONObject(r.body!!.string()).optJSONArray("ids") ?: return@use emptySet()
            (0 until pole.length()).mapNotNull { pole.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        }
    }.getOrDefault(emptySet())

    fun skryjUlohy(ids: List<String>): Boolean = runCatching {
        val telo = JSONObject().put("ids", ids.toJsonArray())
        http.newCall(Request.Builder().url(pocket("/ulohy/skryte")).post(telo.toString().toRequestBody(JSON)).build())
            .execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun galerieSmazat(soubory: List<String>): JSONObject {
        val telo = JSONObject().put("soubory", soubory.toJsonArray())
        return http.newCall(Request.Builder().url(pocket("/galerie/smazat")).post(telo.toString().toRequestBody(JSON)).build())
            .execute().use { jsonOdpoved(it) }
    }

    fun galerieObnovit(davka: String): JSONObject {
        val telo = JSONObject().put("davka", davka)
        return http.newCall(Request.Builder().url(pocket("/galerie/obnovit")).post(telo.toString().toRequestBody(JSON)).build())
            .execute().use { jsonOdpoved(it) }
    }

    fun galerieNahraj(soubor: File, nazev: String, sha256: String): String {
        fun pozadavek(overit: Boolean) = Request.Builder()
            .url(pocket("/galerie/nahrat" + if (overit) "?overit=1" else ""))
            .header("X-Nazev", java.net.URLEncoder.encode(nazev, "UTF-8").replace("+", "%20"))
            .header("X-Velikost", soubor.length().toString())
            .header("X-Sha256", sha256)
            .post(if (overit) ByteArray(0).toRequestBody(OKTETY) else soubor.asRequestBody(OKTETY))
            .build()
        val over = http.newCall(pozadavek(true)).execute().use { jsonOdpoved(it) }
        if (over.optString("stav") == "existuje" && over.optString("soubor").isNotBlank()) return over.optString("soubor")
        val v = http.newCall(pozadavek(false)).execute().use { jsonOdpoved(it) }
        return v.optString("soubor").takeIf { it.isNotBlank() }
            ?: throw ComfyException("nahrani bez cesty", t("Server soubor nepřijal."))
    }

    fun openWebSocket(clientId: String, listener: WebSocketListener): WebSocket {
        val wsBase = base.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
        val req = Request.Builder().url("$wsBase/ws?clientId=$clientId").build()
        return socketClient.newWebSocket(req, listener)
    }

    private fun get(path: String): Response =
        http.newCall(Request.Builder().url("$base$path").build()).execute()

    companion object {
        private val SDILENY_HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(120, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }

        private val SDILENY_PING: OkHttpClient by lazy {
            SDILENY_HTTP.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        private val SDILENY_SOCKET: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .pingInterval(20, TimeUnit.SECONDS)
                .build()
        }

        fun vramZe(stats: JSONObject): Pair<Long, Long>? {
            val d = stats.optJSONArray("devices")?.optJSONObject(0) ?: return null
            val volno = d.optLong("vram_free", 0L)
            val celkem = d.optLong("vram_total", 0L)
            return if (celkem <= 0L) null else volno to celkem
        }

        fun ramZe(stats: JSONObject): Pair<Long, Long>? {
            val s = stats.optJSONObject("system") ?: return null
            val celkem = s.optLong("ram_total", 0L)
            if (celkem <= 0L || !s.has("ram_free")) return null
            return s.optLong("ram_free", 0L) to celkem
        }

        fun maAimdo(stats: JSONObject): Boolean {
            val bal = stats.optJSONObject("system")?.optJSONArray("comfy_package_versions")
                ?: return false
            return (0 until bal.length()).any {
                bal.optJSONObject(it)?.optString("name") == "comfy-aimdo"
            }
        }

        fun bezPinnedMemory(stats: JSONObject): Boolean {
            val argv = stats.optJSONObject("system")?.optJSONArray("argv") ?: return false
            return (0 until argv.length()).any { argv.optString(it) == "--disable-pinned-memory" }
        }

        fun smiUvolnit(stats: JSONObject): Boolean = !maAimdo(stats) || bezPinnedMemory(stats)

        const val LAUNCHER_PORT = 8190
        const val UPLOAD_SUBFOLDER = "h3app"
        private val JSON = "application/json; charset=utf-8".toMediaType()
        private val OKTETY = "application/octet-stream".toMediaType()

        @Volatile var vychoziPopis: (() -> JSONObject?)? = null

        private fun List<String>.toJsonArray() =
            org.json.JSONArray().also { a -> forEach { a.put(it) } }
    }
}
