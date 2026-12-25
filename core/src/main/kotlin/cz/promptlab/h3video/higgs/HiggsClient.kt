package cz.promptlab.h3video.higgs

import cz.promptlab.h3video.data.VetaServeru
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.comfy.ComfyException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class Voice(
    val id: String,
    val name: String,
    val language: String,
    val isPreset: Boolean,
    val seconds: Float,
    val description: String = "",

    val kategorie: Map<String, String> = emptyMap(),

    val ver: String = "",

    val obsazeni: VoiceObsazeni? = null,
) {

    fun doJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("language", language)
        .put("is_preset", isPreset)
        .put("duration_s", seconds.toDouble())
        .put("description", description)
        .put("kategorie", JSONObject(kategorie))
        .put("ver", ver)
        .also { j -> obsazeni?.let { j.put("obsazeni", it.doJson()) } }

    companion object {

        fun zJson(v: JSONObject): Voice = Voice(
            id = v.getString("id"),
            name = v.optString("name", v.getString("id")),
            language = v.optString("language", ""),
            isPreset = v.optBoolean("is_preset", false),
            seconds = v.optDouble("duration_s", 0.0).toFloat(),
            description = v.optString("description", ""),
            kategorie = v.optJSONObject("kategorie")?.let { k ->
                k.keys().asSequence().associateWith { k.optString(it, "") }
            }.orEmpty(),
            ver = v.optString("ver", ""),
            obsazeni = v.optJSONObject("obsazeni")?.let(VoiceObsazeni::zJson),
        )
    }
}

data class VoiceJob(
    val id: String,
    val status: String,
    val progress: Float,
    val message: String,
    val error: String,

    val transcript: String,
) {
    val done: Boolean get() = status == "done"
    val failed: Boolean get() = status == "error" || error.isNotBlank()
    val running: Boolean get() = !done && !failed
}

class HiggsClient(baseUrl: String, private val token: String = "") {

    val base: String = baseUrl.trimEnd('/')

    private val http: OkHttpClient get() = SDILENY_HTTP
    private val pingClient: OkHttpClient get() = SDILENY_PING

    fun modelReady(): Boolean = runCatching {
        pingClient.newCall(build("$base/api/status").build()).execute().use { r ->
            if (!r.isSuccessful) return false
            JSONObject(r.body!!.string()).optBoolean("engine_loaded", false)
        }
    }.getOrDefault(false)

    fun kodStavu(): Int? = runCatching {
        pingClient.newCall(build("$base/api/status").build()).execute().use { it.code }
    }.getOrNull()

    fun isAlive(): Boolean = runCatching {
        pingClient.newCall(build("$base/api/status").build()).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun isAliveRychle(): Boolean = runCatching {
        SDILENY_PING_RYCHLY.newCall(build("$base/api/status").build()).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    fun voices(): List<Voice> {
        get("/api/voices").use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "voices ${r.code}",
                t("Nepodařilo se načíst seznam hlasů (HTTP %d).").format(r.code)
            )
            val arr = JSONObject(r.body!!.string()).getJSONArray("voices")
            return (0 until arr.length()).map { i -> Voice.zJson(arr.getJSONObject(i)) }
        }
    }

    fun idHlasu(nazev: String): Set<String> = voices().filter { it.name == nazev }.map { it.id }.toSet()

    fun createVoice(nazev: String, sample: File, jazyk: String = "cs", pred: Set<String>? = null): String {
        var chyba: java.io.IOException? = null
        for (pokus in 0 until 2) {

            if (pred != null) runCatching { idHlasu(nazev) }.getOrNull()?.firstOrNull { it !in pred }?.let { return it }
            try {
                return createVoiceJednou(nazev, sample, jazyk)
            } catch (e: java.io.IOException) {
                chyba = e
            }
        }
        throw chyba ?: java.io.IOException("voice create")
    }

    private fun createVoiceJednou(nazev: String, sample: File, jazyk: String): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("name", nazev)
            .addFormDataPart("audio", sample.name, sample.asRequestBody(mimeFor(sample.name).toMediaType()))
            .addFormDataPart("language", jazyk)
            .addFormDataPart("auto_transcribe", "true")
            .build()
        SDILENY_HLAS.newCall(build("$base/api/voices").post(body).build()).execute().use { r ->
            val txt = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw ComfyException(
                "voice create ${r.code}",
                t("Hlas se nepodařilo uložit do knihovny (HTTP %d).").format(r.code)
            )
            return JSONObject(txt).optString("id").ifBlank {
                throw ComfyException("voice create bez id", t("Higgs nevrátil id nového hlasu."))
            }
        }
    }

    fun downloadVoiceSample(voiceId: String, target: File) {
        http.newCall(build("$base/api/voices/$voiceId/audio").build()).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "voice audio ${r.code}",
                t("Ukázku hlasu se nepodařilo stáhnout (HTTP %d).").format(r.code)
            )
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".part")
            tmp.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun schopnosti(): HiggsSchopnosti? {
        SCHOPNOSTI[base]?.let { return it }
        val s = runCatching {
            pingClient.newCall(build("$base/api/meta").build()).execute().use { r ->
                if (!r.isSuccessful) null else HiggsSchopnosti.zMeta(r.body!!.string())
            }
        }.getOrNull()
        if (s != null) SCHOPNOSTI[base] = s
        return s
    }

    fun speak(text: String, voiceId: String, nastaveni: HiggsEmoce.Nastaveni? = null): String {
        val payload = HiggsEmoce.generate(text, voiceId, nastaveni)
        val req = build("$base/api/generate")
            .post(payload.toString().toRequestBody(JSON))
            .build()
        return jobIdFrom(req, "namluvení")
    }

    fun clone(text: String, sample: File, nastaveni: HiggsEmoce.Nastaveni? = null, jazyk: String = "cs"): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("text", text)
            .addFormDataPart(
                "audio", sample.name,
                sample.asRequestBody(mimeFor(sample.name).toMediaType())
            )
            .addFormDataPart("auto_transcribe", "true")
            .addFormDataPart("language", jazyk)
            .apply { HiggsEmoce.clonePole(nastaveni).forEach { (k, v) -> addFormDataPart(k, v) } }
            .build()
        val req = build("$base/api/clone").post(body).build()
        return jobIdFrom(req, "klonování hlasu")
    }

    fun job(id: String): VoiceJob {
        get("/api/jobs/$id").use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "job ${r.code}",
                t("Higgs o úloze neví (HTTP %d).").format(r.code)
            )
            val j = JSONObject(r.body!!.string())
            return VoiceJob(
                id = j.optString("id", id),
                status = j.optString("status", ""),
                progress = j.optDouble("progress", 0.0).toFloat(),
                message = j.optString("message", ""),
                error = j.optString("error", "").takeIf { it != "null" } ?: "",
                transcript = j.optString("transcript", ""),
            )
        }
    }

    fun cancel(id: String) {
        runCatching {
            http.newCall(
                build("$base/api/jobs/$id/cancel").post(ByteArray(0).toRequestBody(null)).build()
            ).execute().close()
        }
    }

    fun downloadAudio(id: String, target: File) {
        http.newCall(build("$base/api/jobs/$id/audio?format=wav").build()).execute().use { r ->
            if (!r.isSuccessful) throw ComfyException(
                "job audio ${r.code}",
                t("Hotový hlas se nepodařilo stáhnout (HTTP %d).").format(r.code)
            )
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".part")
            tmp.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        }
    }

    private fun jobIdFrom(req: Request, what: String): String {
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (r.code == 503) throw ComfyException(
                "higgs 503: $text",
                t("Higgs se ještě rozjíždí, model se načítá. Zkus to za chvíli.")
            )
            if (!r.isSuccessful) throw ComfyException(
                "higgs $what ${r.code}: $text",
                describeError(text, r.code, what)
            )
            return JSONObject(text).optString("job_id").ifBlank {
                throw ComfyException("higgs $what bez job_id", t("Higgs nevrátil úlohu k %s.").format(t(what)))
            }
        }
    }

    private fun describeError(text: String, code: Int, what: String): String = runCatching {
        val detail = JSONObject(text).optString("detail")
        if (detail.isNotBlank()) detail else t("Higgs odmítl %s (HTTP %d).").format(t(what), code)
    }.getOrDefault(t("Higgs odmítl %s (HTTP %d).").format(t(what), code))

    private fun build(url: String): Request.Builder {
        val b = Request.Builder().url(url).header("User-Agent", "H3Video")
        if (token.isNotBlank()) b.header("x-higgs-token", token)
        return b
    }

    private fun get(path: String): Response =
        http.newCall(build("$base$path").build()).execute()

    private fun mimeFor(name: String) = when (name.substringAfterLast('.', "").lowercase()) {
        "wav" -> "audio/wav"
        "mp3" -> "audio/mpeg"
        "m4a", "aac" -> "audio/mp4"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        else -> "application/octet-stream"
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun jazykProHiggs(kod: String?): String =
            kod?.trim()?.lowercase()?.takeIf { Regex("[a-z]{2,3}").matches(it) } ?: "cs"

        private val SCHOPNOSTI = java.util.concurrent.ConcurrentHashMap<String, HiggsSchopnosti>()

        private val SDILENY_HTTP: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(120, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build()
        }

        private val SDILENY_HLAS: OkHttpClient by lazy {
            SDILENY_HTTP.newBuilder()
                .readTimeout(300, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        private val SDILENY_PING: OkHttpClient by lazy {
            SDILENY_HTTP.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        private val SDILENY_PING_RYCHLY: OkHttpClient by lazy {
            SDILENY_HTTP.newBuilder()
                .connectTimeout(1500, TimeUnit.MILLISECONDS)
                .readTimeout(1500, TimeUnit.MILLISECONDS)
                .callTimeout(1500, TimeUnit.MILLISECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        val SDILENY_LAUNCHER: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(40, TimeUnit.SECONDS)
                .retryOnConnectionFailure(false)
                .build()
        }

        val OBJEDNAVKA: OkHttpClient by lazy {
            SDILENY_LAUNCHER.newBuilder().writeTimeout(120, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
        }

        val DIKTAT: OkHttpClient by lazy {
            SDILENY_LAUNCHER.newBuilder().writeTimeout(60, TimeUnit.SECONDS).readTimeout(180, TimeUnit.SECONDS).build()
        }

        val CLAUDE: OkHttpClient by lazy {
            SDILENY_LAUNCHER.newBuilder().writeTimeout(60, TimeUnit.SECONDS).readTimeout(480, TimeUnit.SECONDS).build()
        }

        const val LAUNCHER_PORT = 8191
    }
}

class HiggsLauncher(
    higgsUrl: String,
    port: Int = HiggsClient.LAUNCHER_PORT,

    private val claudePokyny: String = "",

    private val jenMistni: Boolean = false,
) {

    private val host = higgsUrl.trimEnd('/').substringAfter("://").substringBefore('/').substringBefore(':')

    val base: String = higgsUrl.trimEnd('/').let { if (it.endsWith("/studio")) it.removeSuffix("/studio") + "/higgs" else "http://$host:$port" }

    private val http: OkHttpClient get() = HiggsClient.SDILENY_LAUNCHER

    private val STAHNOUT = setOf("obrazek", "nahled", "scenar", "data", "prostredi") +
        (1..cz.promptlab.h3video.data.SbMistoDeje.MAX_REKVIZIT).map { "rekvizita$it" }

    fun state(): String? = runCatching {
        http.newCall(Request.Builder().url("$base/status").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            JSONObject(r.body!!.string()).optString("higgs").ifBlank { null }
        }
    }.getOrNull()

    fun start(): Boolean = post("/start")

    fun voices(): HlasySeznam.ZeSpoustece? = runCatching {
        http.newCall(Request.Builder().url("$base/voices").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            HlasySeznam.zeSpoustece(r.body!!.string())
        }
    }.getOrNull()

    fun sample(voiceId: String, verZeSeznamu: String, slozka: File): File? = runCatching {
        val id = HlasySeznam.bezpecne(voiceId)
        if (id != voiceId) return null
        http.newCall(Request.Builder().url("$base/voices/$id/sample").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val ver = r.header("X-Voice-Ver").orEmpty().ifBlank { verZeSeznamu }.ifBlank { "0" }
            val cil = File(slozka, HlasySeznam.jmenoUkazky(voiceId, ver, HlasySeznam.pripona(r.header("Content-Type"))))
            slozka.mkdirs()
            val tmp = File(slozka, cil.name + ".part")
            tmp.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            if (tmp.length() == 0L) { tmp.delete(); return null }
            if (cil.exists()) cil.delete()
            if (!tmp.renameTo(cil)) {
                tmp.copyTo(cil, overwrite = true)
                tmp.delete()
            }
            HlasySeznam.stareVerze(slozka, voiceId, cil).forEach { it.delete() }
            cil
        }
    }.getOrNull()

    fun reference(voiceId: String, cil: File): File? = runCatching {
        val id = HlasySeznam.bezpecne(voiceId)
        if (id != voiceId) return null
        http.newCall(Request.Builder().url("$base/voices/$id/reference").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            cil.parentFile?.mkdirs()
            val tmp = File(cil.path + ".part")
            tmp.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            if (tmp.length() == 0L) { tmp.delete(); return null }
            if (cil.exists()) cil.delete()
            if (!tmp.renameTo(cil)) { tmp.copyTo(cil, overwrite = true); tmp.delete() }
            cil
        }
    }.getOrNull()

    fun stop(): Boolean = post("/stop")

    fun claudePis(telo: JSONObject): Pair<String?, String?> {
        val odeslat = cz.promptlab.h3video.data.ClaudePisar.sVlastnimiPokyny(telo, claudePokyny)
            .let { if (jenMistni) cz.promptlab.h3video.data.ClaudePisar.jenMistni(it) else it }
        return try {
            HiggsClient.CLAUDE.newCall(
                Request.Builder().url("$base/claude/pis")
                    .post(odeslat.toString().toRequestBody("application/json".toMediaType())).build()
            ).execute().use { r: Response ->
                if (r.code == 404) Pair<String?, String?>(null, "spouštěč na počítači je starší (bez Clauda)")
                else {
                    val j = JSONObject(r.body!!.string())
                    if (j.optBoolean("ok")) Pair<String?, String?>(j.optString("text"), null)
                    else Pair<String?, String?>(null, cz.promptlab.h3video.data.VetaServeru.z(j, "chyba")?.ifBlank { null } ?: "chyba Clauda")
                }
            }
        } catch (e: Exception) {
            null to "počítač neodpověděl (${e.javaClass.simpleName})"
        }
    }

    fun pisarMistni(): Boolean? = try {
        http.newCall(Request.Builder().url("$base/claude/stav?jen_mistni=1").build()).execute().use { r ->
            if (r.isSuccessful) JSONObject(r.body?.string().orEmpty()).optBoolean("mistni") else if (r.code == 404) false else null
        }
    } catch (e: Exception) {
        null
    }

    fun claudeStav(znovu: Boolean = true): cz.promptlab.h3video.data.ClaudePisar.Stav = try {
        val klient = HiggsClient.CLAUDE.newBuilder().readTimeout(75, TimeUnit.SECONDS).build()
        val url = "$base/claude/stav" + if (znovu) "?znovu=1" else ""
        val (kod, telo) = klient.newCall(Request.Builder().url(url).build()).execute().use { r -> r.code to r.body?.string() }

        val (kod2, telo2) = if (kod !in 200..299) klient.newCall(
            Request.Builder().url(url).post("{}".toRequestBody("application/json".toMediaType())).build()
        ).execute().use { r -> r.code to r.body?.string() } else kod to telo
        cz.promptlab.h3video.data.ClaudePisar.stavZOdpovedi(kod2, telo2)
    } catch (e: Exception) {
        cz.promptlab.h3video.data.ClaudePisar.stavZOdpovedi(null, null)
    }

    fun pisarVolba(znovu: Boolean = false): cz.promptlab.h3video.data.ClaudePisar.PisarStav = try {
        val klient = HiggsClient.CLAUDE.newBuilder().readTimeout(75, TimeUnit.SECONDS).build()
        val url = "$base/claude/pisar" + if (znovu) "?znovu=1" else ""
        klient.newCall(Request.Builder().url(url).build()).execute().use { r ->
            cz.promptlab.h3video.data.ClaudePisar.pisarZOdpovedi(r.code, r.body?.string())
        }
    } catch (e: Exception) {
        cz.promptlab.h3video.data.ClaudePisar.pisarZOdpovedi(null, null)
    }

    fun nastavPisare(volba: String): cz.promptlab.h3video.data.ClaudePisar.PisarStav = try {
        val klient = HiggsClient.CLAUDE.newBuilder().readTimeout(75, TimeUnit.SECONDS).build()
        val telo = JSONObject().put("volba", volba).toString().toRequestBody("application/json".toMediaType())
        klient.newCall(Request.Builder().url("$base/claude/pisar").post(telo).build()).execute().use { r ->
            cz.promptlab.h3video.data.ClaudePisar.pisarZOdpovedi(r.code, r.body?.string())
        }
    } catch (e: Exception) {
        cz.promptlab.h3video.data.ClaudePisar.pisarZOdpovedi(null, null)
    }

    fun diktatPriprav(): Boolean = post("/diktat/priprav")

    data class Diktat(val text: String, val jazyk: String?, val sekundy: Double, val model: String, val zarizeni: String, val trvaniS: Double)

    fun diktat(soubor: File, jmena: List<String>, jazyk: String = "auto", format: String = "m4a"): Diktat? {
        val q = buildString {
            append("?format=").append(format).append("&jazyk=").append(jazyk)
            if (jmena.isNotEmpty()) append("&jmena=").append(jmena.joinToString(",") { java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") })
        }
        val req = Request.Builder().url("$base/diktat$q").post(soubor.asRequestBody("application/octet-stream".toMediaType())).build()
        return HiggsClient.DIKTAT.newCall(req).execute().use { r ->
            val telo = r.body?.string().orEmpty()
            if (r.code == 404) return null
            val j = runCatching { JSONObject(telo) }.getOrNull()
            if (!r.isSuccessful || j == null) throw ComfyException("diktat ${r.code}", VetaServeru.z(j, "error") ?: t("Přepis na počítači selhal (%d).").format(r.code))
            Diktat(j.optString("text"), j.optString("jazyk").ifBlank { null }, j.optDouble("sekundy", 0.0),
                j.optString("model"), j.optString("zarizeni"), j.optDouble("trvani_s", 0.0))
        }
    }

    fun stopNicNespoustel(): Boolean? = runCatching {
        http.newCall(
            Request.Builder().url("$base/stop").post(ByteArray(0).toRequestBody(null)).build()
        ).execute().use { r -> if (!r.isSuccessful) null else HiggsDrzeni.nicNespoustel(r.body?.string().orEmpty()) }
    }.getOrNull()

    data class DramaStav(val comfy: Boolean, val uzly: Boolean, val vahy: Boolean, val ramGb: Double, val ramMinGb: Double, val nacteno: Boolean) {
        val pripraveno: Boolean get() = comfy && uzly && vahy
    }

    fun dramaStav(): DramaStav? = runCatching {
        http.newCall(Request.Builder().url("$base/drama/stav").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val j = JSONObject(r.body!!.string())
            DramaStav(j.optBoolean("comfy"), j.optBoolean("uzly"), j.optBoolean("vahy"), j.optDouble("ram_gb", 0.0),
                j.optDouble("ram_min_gb", 28.0), j.optBoolean("nacteno"))
        }
    }.getOrNull()

    fun dramaGenerate(voiceId: String, text: String, smer: String, seed: Long): String {
        val telo = JSONObject().put("voice_id", voiceId).put("text", text).put("smer", smer).put("seed", seed).toString()
        return http.newCall(
            Request.Builder().url("$base/drama/generate").post(telo.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        ).execute().use { r ->
            val o = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
            if (r.code == 404 && o?.has("job_id") != true) throw ComfyException("drama 404", t("Spouštěč na počítači je starší, Drama neumí (potřebuje v8)."))
            if (!r.isSuccessful) throw ComfyException("drama ${r.code}", VetaServeru.z(o, "error") ?: t("Drama: počítač odmítl požadavek (%d).").format(r.code))
            o?.optString("job_id")?.ifBlank { null } ?: throw ComfyException("drama", t("Drama: počítač nevrátil úlohu."))
        }
    }

    fun dramaJob(id: String): Pair<String, String>? = runCatching {
        http.newCall(Request.Builder().url("$base/drama/jobs/$id").build()).execute().use { r ->
            val j = JSONObject(r.body?.string().orEmpty())
            if (!r.isSuccessful) "failed" to (VetaServeru.z(j, "error") ?: t("Namluvení Dramou se nepovedlo."))
            else j.optString("status") to VetaServeru.z(j, "error").orEmpty()
        }
    }.getOrNull()

    fun dramaAudio(id: String, cil: File): Boolean = runCatching {
        http.newCall(Request.Builder().url("$base/drama/jobs/$id/audio").build()).execute().use { r ->
            if (!r.isSuccessful) return false
            cil.parentFile?.mkdirs()
            cil.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
            cil.length() > 44
        }
    }.getOrDefault(false)

    fun dramaZrus(id: String): Boolean = post("/drama/jobs/$id/cancel")

    fun dramaUvolni(): Boolean = post("/drama/uvolni")

    fun storyboardy(): List<cz.promptlab.h3video.data.SbCodex.Polozka>? = storyboardyAProfily()?.first

    fun storyboardyAProfily(): Pair<List<cz.promptlab.h3video.data.SbCodex.Polozka>, List<cz.promptlab.h3video.data.SbCodex.Profil>>? = runCatching {
        http.newCall(Request.Builder().url("$base/storyboardy").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            val telo = r.body!!.string()
            val seznam = cz.promptlab.h3video.data.SbCodex.seznam(telo) ?: return null
            seznam to cz.promptlab.h3video.data.SbCodex.profily(telo)
        }
    }.getOrNull()

    fun objednejStoryboard(json: String): String {
        val r: Response = HiggsClient.OBJEDNAVKA.newCall(
            Request.Builder().url("$base/storyboardy")
                .post(json.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        ).execute()
        val (kod, telo) = r.use { it.code to it.body?.string().orEmpty() }
        val o = runCatching { JSONObject(telo) }.getOrNull()
        if (kod !in 200..299) throw java.io.IOException(VetaServeru.z(o, "error") ?: t("Počítač odpověděl chybou %d.").format(kod))
        return o?.optString("id")?.takeIf { cz.promptlab.h3video.data.SbCodex.platneId(it) }
            ?: throw java.io.IOException("HTTP $kod")
    }

    fun stahniStoryboard(id: String, co: String, cil: File): File? = runCatching {
        if (!cz.promptlab.h3video.data.SbCodex.platneId(id) || co !in STAHNOUT) return null
        http.newCall(Request.Builder().url("$base/storyboardy/$id/$co").build()).execute().use { r ->
            if (!r.isSuccessful) return null

            val delka = r.body!!.contentLength()
            if (delka > MAX_STAZENI) return null
            cil.parentFile?.mkdirs()
            val tmp = File(cil.path + ".part")
            val vejde = tmp.outputStream().use { out -> kopirujSeStropem(r.body!!.byteStream(), out, MAX_STAZENI) }
            if (!vejde || tmp.length() == 0L) { tmp.delete(); return null }
            if (cil.exists()) cil.delete()
            if (!tmp.renameTo(cil)) { tmp.copyTo(cil, overwrite = true); tmp.delete() }
            cil
        }
    }.getOrNull()

    fun smazStoryboard(id: String): Boolean =
        cz.promptlab.h3video.data.SbCodex.platneId(id) && post("/storyboardy/$id/smazat")

    fun opravStoryboard(id: String, poznamka: String) {

        if (!cz.promptlab.h3video.data.SbCodex.platneId(id)) throw java.io.IOException(t("Neplatné označení storyboardu."))
        val json = JSONObject().put("poznamka", poznamka).toString()
        val r: Response = http.newCall(
            Request.Builder().url("$base/storyboardy/$id/oprav")
                .post(json.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
        ).execute()
        val (kod, telo) = r.use { it.code to it.body?.string().orEmpty() }
        if (kod !in 200..299) throw java.io.IOException(
            VetaServeru.z(runCatching { JSONObject(telo) }.getOrNull(), "error")
                ?: t("Počítač odpověděl chybou %d.").format(kod)
        )
    }

    private fun post(path: String): Boolean = runCatching {
        http.newCall(
            Request.Builder().url("$base$path").post(ByteArray(0).toRequestBody(null)).build()
        ).execute().use { it.isSuccessful }
    }.getOrDefault(false)
}

const val MAX_STAZENI: Long = 40L * 1024 * 1024

fun kopirujSeStropem(vstup: java.io.InputStream, vystup: java.io.OutputStream, strop: Long): Boolean {
    val buf = ByteArray(64 * 1024)
    var celkem = 0L
    while (true) {
        val n = vstup.read(buf)
        if (n < 0) return true
        celkem += n
        if (celkem > strop) return false
        vystup.write(buf, 0, n)
    }
}

object HiggsDrzeni {

    fun nicNespoustel(telo: String): Boolean? = runCatching {
        val o = org.json.JSONObject(telo)
        if (!o.has("ok")) return null
        !o.getBoolean("ok") && !o.optBoolean("mine", false)
    }.getOrNull()

    suspend fun drziGrafiku(adresa: String, nicNespoustel: Boolean?, bezi: () -> Boolean, pauza: suspend () -> Unit): Boolean {
        if (adresa.isBlank() || nicNespoustel != true) return false
        fun odpovida() = runCatching { bezi() }.getOrDefault(false)
        if (!odpovida()) return false
        pauza()
        return odpovida()
    }
}
