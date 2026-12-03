package cz.promptlab.h3video.chat

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsClient
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatModel(val id: String, val nazev: String, val popis: String, val naPocitaci: Boolean)

data class ChatStav(val modely: List<ChatModel>, val bezi: String?, val pocitacGeneruje: Boolean)

data class ChatZprava(val role: String, val obsah: String)

class ChatKlient(private val base: String) {

    private val http: OkHttpClient get() = PROUD

    fun stav(): ChatStav? = runCatching {
        HiggsClient.SDILENY_LAUNCHER.newCall(Request.Builder().url("$base/chat/stav").build()).execute().use { r ->
            if (!r.isSuccessful) return null
            parseStav(JSONObject(r.body?.string().orEmpty()))
        }
    }.getOrNull()

    fun zastav() {
        runCatching {
            HiggsClient.SDILENY_LAUNCHER.newCall(
                Request.Builder().url("$base/chat/stop").post("{}".toRequestBody(JSON)).build(),
            ).execute().close()
        }
    }

    fun posli(
        model: String, zpravy: List<ChatZprava>, system: String, premyslet: Boolean, web: Boolean = true,
        pripraveno: (Call) -> Unit = {}, zruseno: () -> Boolean = { false }, naUlohu: (String) -> Unit = {},
        naRadek: (JSONObject) -> Unit,
    ) {
        val telo = telo(model, zpravy, system, premyslet, web)
        cti(null, pripraveno, zruseno, naUlohu, naRadek) {
            http.newCall(Request.Builder().url("$base/chat/zprava").post(telo.toString().toRequestBody(JSON)).build())
        }
    }

    fun napoj(
        uloha: String, pripraveno: (Call) -> Unit = {}, zruseno: () -> Boolean = { false },
        naRadek: (JSONObject) -> Unit,
    ) = cti(uloha, pripraveno, zruseno, {}, naRadek, null)

    private fun cti(
        uloha0: String?, pripraveno: (Call) -> Unit, zruseno: () -> Boolean, naUlohu: (String) -> Unit,
        naRadek: (JSONObject) -> Unit, prvni: (() -> Call)?,
    ) {

        var uloha: String? = uloha0
        var od = 0
        var konec = false
        fun ctiRadky(call: Call) {
            pripraveno(call)
            call.execute().use { r ->
                if (r.code == 404) throw if (uloha == null) IOException(t("Počítač chat ještě neumí — aktualizuj spouštěč na počítači."))
                else ZtracenaOdpoved()
                if (!r.isSuccessful) throw IOException(t("Počítač odpověděl chybou %d.").format(r.code))
                val zdroj = r.body?.source() ?: throw IOException(t("Počítač neposlal odpověď."))
                while (true) {
                    val radek = zdroj.readUtf8Line() ?: break
                    if (radek.isBlank()) continue
                    val j = runCatching { JSONObject(radek) }.getOrNull() ?: continue
                    when {
                        j.has("uloha") -> { val u = j.optString("uloha"); uloha = u; naUlohu(u) }
                        j.has("ping") -> Unit
                        else -> {
                            od++
                            if (j.has("konec") || j.has("chyba")) konec = true
                            naRadek(j)
                        }
                    }
                }
            }
        }
        if (prvni != null) {
            try {
                ctiRadky(prvni())
            } catch (e: IOException) {
                if (zruseno() || uloha == null || e is ZtracenaOdpoved) throw e
            }
        }

        var pokus = 0
        val zacatek = System.currentTimeMillis()
        while (!konec && uloha != null && !zruseno()) {
            if (System.currentTimeMillis() - zacatek > NAPOJOVAT_MS) throw IOException(t("Spojení s počítačem se nepodařilo obnovit."))
            if (pokus++ > 0) Thread.sleep(if (pokus < 20) 3000 else 10_000)
            if (zruseno()) break
            naRadek(JSONObject().put("stav", "navazuji").put("pokus", pokus))
            try {
                ctiRadky(http.newCall(Request.Builder().url("$base/chat/uloha/$uloha?od=$od").build()))
            } catch (e: IOException) {
                if (zruseno() || e is ZtracenaOdpoved) throw e
            }
        }
    }

    fun zrus(uloha: String) {
        runCatching {
            HiggsClient.SDILENY_LAUNCHER.newCall(
                Request.Builder().url("$base/chat/uloha/$uloha/zrusit").post("{}".toRequestBody(JSON)).build(),
            ).execute().close()
        }
    }

    fun priprav(model: String) {
        runCatching {
            HiggsClient.SDILENY_LAUNCHER.newCall(
                Request.Builder().url("$base/chat/priprav").post(JSONObject().put("model", model).toString().toRequestBody(JSON)).build(),
            ).execute().close()
        }
    }

    class ZtracenaOdpoved : IOException(t("Odpověď se na počítači ztratila (počítač se restartoval). Pošli zprávu znovu."))

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
        const val NAPOJOVAT_MS = 2L * 3600 * 1000

        val PROUD: OkHttpClient by lazy {
            HiggsClient.SDILENY_LAUNCHER.newBuilder()
                .readTimeout(45, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.MILLISECONDS)
                .build()
        }

        fun telo(model: String, zpravy: List<ChatZprava>, system: String, premyslet: Boolean, web: Boolean = true): JSONObject =
            JSONObject()
                .put("model", model)
                .put("system", system)
                .put("premyslet", premyslet)
                .put("web", web)
                .put("zpravy", JSONArray().apply {
                    zpravy.forEach { put(JSONObject().put("role", it.role).put("obsah", it.obsah)) }
                })

        fun parseStav(j: JSONObject): ChatStav {
            val a = j.optJSONArray("modely") ?: JSONArray()
            val modely = (0 until a.length()).map { i ->
                val m = a.getJSONObject(i)
                ChatModel(m.optString("id"), m.optString("nazev"), m.optString("popis"), m.optBoolean("na_pocitaci"))
            }
            return ChatStav(modely, j.optString("bezi").takeIf { it.isNotBlank() && it != "null" }, j.optBoolean("pocitac_generuje"))
        }
    }
}
