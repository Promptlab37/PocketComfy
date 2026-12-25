package cz.promptlab.h3video.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ChatZpravaUi(
    val role: String,
    val obsah: String,
    val mysleni: String = "",
    val model: String = "",
    val tokS: Double = 0.0,

    val web: List<String> = emptyList(),
)

data class Konverzace(val id: String, val nazev: String, val zpravy: List<ChatZpravaUi>, val upraveno: Long)

class ChatViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = AppSettings(app)
    private val sp = app.getSharedPreferences("h3video", 0)
    private val soubor = File(File(app.filesDir, "chat").apply { mkdirs() }, "konverzace.json")

    private val _konverzace = MutableStateFlow(nacti())
    val konverzace: StateFlow<List<Konverzace>> = _konverzace.asStateFlow()

    private val _aktivni = MutableStateFlow(_konverzace.value.maxByOrNull { it.upraveno }?.id)
    val aktivni: StateFlow<String?> = _aktivni.asStateFlow()

    private val _model = MutableStateFlow((sp.getString("chat_model", "gemma") ?: "gemma").let { if (it == "qwen") "gemma" else it })
    val model: StateFlow<String> = _model.asStateFlow()

    private val _premyslet = MutableStateFlow(sp.getBoolean("chat_premyslet", false))
    val premyslet: StateFlow<Boolean> = _premyslet.asStateFlow()

    private val _web = MutableStateFlow(sp.getBoolean("chat_web", true))
    val web: StateFlow<Boolean> = _web.asStateFlow()
    fun nastavWeb(v: Boolean) { _web.value = v; sp.edit().putBoolean("chat_web", v).apply() }

    private val _system = MutableStateFlow(sp.getString("chat_system", "") ?: "")
    val system: StateFlow<String> = _system.asStateFlow()

    private val _pise = MutableStateFlow(false)
    val pise: StateFlow<Boolean> = _pise.asStateFlow()

    private val _hlaska = MutableStateFlow<String?>(null)
    val hlaska: StateFlow<String?> = _hlaska.asStateFlow()

    private val _stav = MutableStateFlow<ChatStav?>(null)
    val stav: StateFlow<ChatStav?> = _stav.asStateFlow()

    private var beh: Job? = null
    @Volatile private var volani: Call? = null

    private val _cte = MutableStateFlow<String?>(null)
    val cte: StateFlow<String?> = _cte.asStateFlow()

    private val _tempo = MutableStateFlow(sp.getFloat("chat_tempo", 1.0f))
    val tempo: StateFlow<Float> = _tempo.asStateFlow()

    private val predcitac: Speaker by lazy {
        Speaker(app) { mluvi -> if (!mluvi) _cte.value = null }.also { it.rate = _tempo.value }
    }

    fun precti(klic: String, text: String) {
        val cisty = Speech.fromAnswer(text)
        if (cisty.isBlank()) return
        _cte.value = klic
        predcitac.speak(cisty)
    }

    fun zastavCteni() {
        if (_cte.value != null) predcitac.stop()
        _cte.value = null
    }

    fun nastavTempo(v: Float) {
        val t = v.coerceIn(Speaker.RATE_MIN, Speaker.RATE_MAX)
        _tempo.value = t
        sp.edit().putFloat("chat_tempo", t).apply()
        predcitac.changeRate(t)
    }

    override fun onCleared() {

        if (_pise.value) { opusteno = true; volani?.cancel() }
        runCatching { predcitac.shutdown() }
        super.onCleared()
    }

    private fun klient() = ChatKlient(HiggsLauncher(settings.higgsUrl).base)

    fun obnovStav() {
        viewModelScope.launch(Dispatchers.IO) { _stav.value = klient().stav() }
    }

    fun nastavModel(id: String) { _model.value = id; sp.edit().putString("chat_model", id).apply(); priprav() }

    fun priprav() {
        val m = _model.value
        viewModelScope.launch(Dispatchers.IO) { klient().priprav(m) }
    }
    fun nastavPremyslet(v: Boolean) { _premyslet.value = v; sp.edit().putBoolean("chat_premyslet", v).apply() }
    fun nastavSystem(v: String) { _system.value = v; sp.edit().putString("chat_system", v).apply() }

    fun nova() {
        if (_pise.value) return
        _aktivni.value = null
        _hlaska.value = null
    }

    fun otevri(id: String) {
        if (_pise.value) return
        _aktivni.value = id
        _hlaska.value = null
    }

    fun smaz(id: String) {
        if (_pise.value && id == _aktivni.value) return
        _konverzace.value = _konverzace.value.filter { it.id != id }
        if (_aktivni.value == id) _aktivni.value = null
        uloz()
    }

    fun vypniModel() {
        viewModelScope.launch(Dispatchers.IO) { klient().zastav(); _stav.value = klient().stav() }
    }

    @Volatile private var zruseno = false
    @Volatile private var uloha: String? = null
    @Volatile private var opusteno = false

    fun zastavit() {
        zruseno = true

        uloha?.let { u -> viewModelScope.launch(Dispatchers.IO) { klient().zrus(u) } }
        volani?.cancel()
    }

    fun posli(text: String) {
        val zadani = text.trim()
        if (zadani.isEmpty() || _pise.value) return
        val id = _aktivni.value ?: UUID.randomUUID().toString().also { _aktivni.value = it }
        val stara = _konverzace.value.firstOrNull { it.id == id }
        val zpravy = (stara?.zpravy ?: emptyList()) + ChatZpravaUi("user", zadani) +
            ChatZpravaUi("assistant", "", model = _model.value)
        aktualizuj(id, zpravy, stara?.nazev ?: nazevZ(zadani))

        uloz()
        val modelId = _model.value
        val historie = zpravy.dropLast(1).map { ChatZprava(it.role, it.obsah) }
        val system = _system.value
        val premyslet = _premyslet.value
        val web = _web.value
        ctiOdpoved(id, modelId, null) { k, pripraveno, zrus, naRadek ->
            k.posli(modelId, historie, system, premyslet, web, pripraveno = pripraveno, zruseno = zrus,
                naUlohu = { u -> uloha = u; zapamatujBeh(id, u, modelId) }, naRadek = naRadek)
        }
    }

    private fun ctiOdpoved(
        id: String, modelId: String, obnovUlohu: String?,
        volej: (ChatKlient, (Call) -> Unit, () -> Boolean, (JSONObject) -> Unit) -> Unit,
    ) {
        _pise.value = true
        _hlaska.value = null
        zruseno = false
        opusteno = false
        uloha = obnovUlohu
        val drzKlic = "chat#" + UUID.randomUUID()
        val puvodni = if (obnovUlohu != null) _konverzace.value.firstOrNull { it.id == id }?.zpravy?.lastOrNull() else null
        beh = viewModelScope.launch {
            val text = StringBuilder()
            val mysl = StringBuilder()
            var tokS = 0.0
            val webLog = mutableListOf<String>()
            var posledniUi = 0L
            cz.promptlab.h3video.engine.PrepisService.drz(getApplication(), drzKlic, true)
            try {
                withContext(Dispatchers.IO) {

                    cz.promptlab.h3video.util.Tailscale.zajisti(getApplication(), settings.higgsUrl) { _hlaska.value = it }
                    volej(klient(), { volani = it }, { zruseno || opusteno }) { r ->
                        when {
                            r.optString("stav") == "navazuji" ->
                                if (r.optInt("pokus") > 10) _hlaska.value = t("Počítač teď neodpovídá — odpověď dočtu, jakmile se ozve.")
                            r.has("stav") -> _hlaska.value = t("Spouštím model na počítači… %d s").format(r.optInt("s"))
                            r.has("r") -> { mysl.append(r.optString("r")); _hlaska.value = null }
                            r.has("t") -> { text.append(r.optString("t")); _hlaska.value = null }
                            r.has("konec") -> { tokS = r.optDouble("tok_s", 0.0); _hlaska.value = null }
                            r.has("chyba") -> _hlaska.value = cz.promptlab.h3video.data.VetaServeru.z(r, "chyba")
                            r.has("nastroj") -> {
                                webLog += r.optString("nastroj") + "|" + r.optString("popis")
                                _hlaska.value = if (r.optString("nastroj") == "hledat") t("Hledám na internetu…") else t("Čtu stránku…")
                            }
                        }
                        val ted = System.currentTimeMillis()
                        if (ted - posledniUi > 80 || r.has("konec")) {
                            posledniUi = ted
                            nahradPosledni(id, ChatZpravaUi("assistant", text.toString(), mysl.toString(), modelId, tokS, webLog.toList()))
                        }
                    }
                }
            } catch (e: Exception) {
                if (!zruseno && !opusteno) {
                    _hlaska.value = t("Chat selhal: %s").format(e.message ?: t("počítač neodpovídá"))
                }
            } finally {
                cz.promptlab.h3video.engine.PrepisService.drz(getApplication(), drzKlic, false)
                volani = null

                if (opusteno) return@launch
                sp.edit().remove("chat_beh").apply()
                nahradPosledni(id, ChatZpravaUi("assistant", text.toString(), mysl.toString(), modelId, tokS, webLog.toList()))

                if (text.isEmpty() && mysl.isEmpty()) {
                    val k = _konverzace.value.firstOrNull { it.id == id }
                    if (k != null) {
                        if (puvodni != null && (puvodni.obsah.isNotEmpty() || puvodni.mysleni.isNotEmpty())) nahradPosledni(id, puvodni)
                        else aktualizuj(id, k.zpravy.dropLast(1), k.nazev)
                    }
                }
                _pise.value = false
                uloz()
                obnovStav()
            }
        }
    }

    private fun zapamatujBeh(id: String, u: String, modelId: String) {
        val pocet = _konverzace.value.firstOrNull { it.id == id }?.zpravy?.size ?: 0
        sp.edit().putString("chat_beh", JSONObject().put("id", id).put("uloha", u).put("model", modelId).put("pocet", pocet).toString()).apply()
    }

    private fun obnovBeh() {
        val j = runCatching { JSONObject(sp.getString("chat_beh", null) ?: return) }.getOrNull()
        val id = j?.optString("id").orEmpty()
        val u = j?.optString("uloha").orEmpty()
        val k = _konverzace.value.firstOrNull { it.id == id }

        if (u.isEmpty() || k == null || k.zpravy.lastOrNull()?.role != "assistant" || k.zpravy.size != j!!.optInt("pocet", -1)) {
            sp.edit().remove("chat_beh").apply()
            return
        }
        _aktivni.value = id
        ctiOdpoved(id, j!!.optString("model").ifEmpty { k.zpravy.last().model }, u) { kl, pripraveno, zrus, naRadek ->
            kl.napoj(u, pripraveno, zrus, naRadek)
        }
    }

    private fun nahradPosledni(id: String, z: ChatZpravaUi) {
        val k = _konverzace.value.firstOrNull { it.id == id } ?: return
        aktualizuj(id, k.zpravy.dropLast(1) + z, k.nazev)
    }

    private fun aktualizuj(id: String, zpravy: List<ChatZpravaUi>, nazev: String) {
        val nova = Konverzace(id, nazev, zpravy, System.currentTimeMillis())
        _konverzace.value = listOf(nova) + _konverzace.value.filter { it.id != id }
    }

    private fun nazevZ(text: String): String =
        text.lineSequence().firstOrNull().orEmpty().trim().let { if (it.length > 40) it.take(40).trimEnd() + "…" else it }

    private fun nacti(): List<Konverzace> = runCatching {
        val a = JSONArray(soubor.readText())
        (0 until a.length()).map { i ->
            val k = a.getJSONObject(i)
            val z = k.getJSONArray("zpravy")
            Konverzace(
                k.getString("id"), k.optString("nazev"),
                (0 until z.length()).map { j ->
                    val m = z.getJSONObject(j)
                    ChatZpravaUi(m.optString("role"), m.optString("obsah"), m.optString("mysleni"), m.optString("model"), m.optDouble("tok_s", 0.0),
                        m.optJSONArray("web")?.let { w -> (0 until w.length()).map { w.optString(it) } } ?: emptyList())
                },
                k.optLong("upraveno"),
            )
        }
    }.getOrDefault(emptyList())

    private fun uloz() {
        val a = JSONArray()
        _konverzace.value.forEach { k ->
            a.put(JSONObject().put("id", k.id).put("nazev", k.nazev).put("upraveno", k.upraveno).put("zpravy", JSONArray().apply {
                k.zpravy.forEach { put(JSONObject().put("role", it.role).put("obsah", it.obsah).put("mysleni", it.mysleni).put("model", it.model).put("tok_s", it.tokS).put("web", JSONArray(it.web))) }
            }))
        }
        runCatching {
            val part = File(soubor.parentFile, soubor.name + ".part")
            part.writeText(a.toString())
            if (!part.renameTo(soubor)) { soubor.delete(); part.renameTo(soubor) }
        }
    }

    init { obnovBeh() }
}
