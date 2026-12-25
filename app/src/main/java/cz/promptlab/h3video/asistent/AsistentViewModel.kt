package cz.promptlab.h3video.asistent

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.Jazyk
import cz.promptlab.h3video.data.KnihovnaUloziste
import cz.promptlab.h3video.data.RoleFotky
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.engine.PrepisService
import cz.promptlab.h3video.higgs.HiggsLauncher
import cz.promptlab.h3video.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

data class AsPriloha(
    val klic: String, val zdroj: File, val nahled: File? = zdroj, val druh: String = "image", val role: String = "",
    val nazev: String = "", val naPocitaci: String? = null, val chyba: String? = null,
) {
    val nahrava: Boolean get() = naPocitaci == null && chyba == null
}

class AsistentViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = AppSettings(app)
    private val sp = app.getSharedPreferences("h3video", 0)
    private val slozka = File(app.cacheDir, "asistent").apply { mkdirs() }

    private fun klicAdresy() = settings.serverUrlRaw + "|" + settings.higgsUrlRaw

    private fun zaklad(): String? = sp.getString("asistent_zaklad", null)
        ?.takeIf { it.isNotBlank() && sp.getString("asistent_zaklad_pro", null) == klicAdresy() }

    private fun staryspoustec(): String = HiggsLauncher(settings.higgsUrlRaw.ifBlank { settings.serverUrlRaw }).base

    private val zamekZjisteni = Mutex()

    private suspend fun zjisti(): AsistentPripojeni.Vysledek = zamekZjisteni.withLock {
        val klic = klicAdresy()
        val v = AsistentPripojeni.zjisti(settings.serverUrlRaw, staryspoustec(), zaklad(), AsistentPripojeni::sitovaSonda)
        if (v.zaklad != null && klic == klicAdresy())
            sp.edit().putString("asistent_zaklad", v.zaklad).putString("asistent_zaklad_pro", klic).apply()

        if (v.pocket == true && !settings.serverPocket && klic == klicAdresy()) settings.serverPocket = true
        v
    }

    private fun klient() = AsistentKlient(zaklad() ?: throw IOException(t("Počítač neodpovídá. Zkus to znovu.")))

    private val _stav = MutableStateFlow<AsStav?>(null)

    val stav: StateFlow<AsStav?> = _stav.asStateFlow()
    private val _stavZjisten = MutableStateFlow(false)
    val stavZjisten: StateFlow<Boolean> = _stavZjisten.asStateFlow()

    private val _text = MutableStateFlow(sp.getString("asistent_text", "") ?: "")
    val text: StateFlow<String> = _text.asStateFlow()

    private val _prilohy = MutableStateFlow<List<AsPriloha>>(nactiPrilohy())
    val prilohy: StateFlow<List<AsPriloha>> = _prilohy.asStateFlow()

    private val _zakazka = MutableStateFlow<AsZakazka?>(null)
    val zakazka: StateFlow<AsZakazka?> = _zakazka.asStateFlow()

    private val _seznam = MutableStateFlow<List<AsSouhrn>>(emptyList())
    val seznam: StateFlow<List<AsSouhrn>> = _seznam.asStateFlow()

    private val _odesilam = MutableStateFlow(false)
    val odesilam: StateFlow<Boolean> = _odesilam.asStateFlow()

    private val _hlaska = MutableStateFlow<String?>(null)
    val hlaska: StateFlow<String?> = _hlaska.asStateFlow()

    private val _pripojeno = MutableStateFlow(true)
    val pripojeno: StateFlow<Boolean> = _pripojeno.asStateFlow()

    private val _navazuje = MutableStateFlow<String?>(sp.getString("asistent_navazuje", null)?.takeIf { it.isNotBlank() })
    val navazuje: StateFlow<String?> = _navazuje.asStateFlow()

    private fun nastavNavazani(id: String?) {
        _navazuje.value = id
        sp.edit().putString("asistent_navazuje", id.orEmpty()).apply()
    }

    private val _posilam = MutableStateFlow(false)
    val posilam: StateFlow<Boolean> = _posilam.asStateFlow()

    private val _potvrzovat = MutableStateFlow(sp.getString("asistent_potvrzovat", "dlouhe") ?: "dlouhe")
    val potvrzovat: StateFlow<String> = _potvrzovat.asStateFlow()
    private val _ctiOtazky = MutableStateFlow(sp.getBoolean("asistent_cti_otazky", true))

    val ctiOtazky: StateFlow<Boolean> = _ctiOtazky.asStateFlow()
    private val _cistit = MutableStateFlow(sp.getBoolean("asistent_cistit", false))
    val cistit: StateFlow<Boolean> = _cistit.asStateFlow()

    fun nastavPotvrzovat(v: String) { _potvrzovat.value = v; sp.edit().putString("asistent_potvrzovat", v).apply() }
    fun nastavCtiOtazky(v: Boolean) { _ctiOtazky.value = v; sp.edit().putBoolean("asistent_cti_otazky", v).apply(); if (!v) zastavRozhovor() }
    fun nastavCistit(v: Boolean) { _cistit.value = v; sp.edit().putBoolean("asistent_cistit", v).apply() }

    private var cteni: Job? = null
    private var hlidac: Job? = null
    @Volatile private var volani: Call? = null
    @Volatile private var ctenaId: String? = null
    @Volatile private var naObrazovceTed = false

    private val _mluvi = MutableStateFlow(false)
    val mluvi: StateFlow<Boolean> = _mluvi.asStateFlow()

    private val hlas = HlasTelefonu(app) { m -> _mluvi.value = m }

    val ucho = Naslouchani(app)

    private val _odpovedi = MutableStateFlow<List<String>>(emptyList())
    val odpovedi: StateFlow<List<String>> = _odpovedi.asStateFlow()
    private var odpovediPro = ""

    private val _rozhovor = MutableStateFlow<Int?>(null)
    val rozhovor: StateFlow<Int?> = _rozhovor.asStateFlow()

    private val _slysim = MutableStateFlow("")
    val slysim: StateFlow<String> = _slysim.asStateFlow()

    private val _otazka = MutableStateFlow(0)
    val otazka: StateFlow<Int> = _otazka.asStateFlow()
    fun ukazOtazku(i: Int) { zastavRozhovor(); _otazka.value = i }

    private var promluveno = ""
    private var videnyStav: Pair<String, String>? = null

    private fun klicOtazek(z: AsZakazka) = z.id + ":" + z.otazkyVerze + ":" + z.otazky.size

    private fun pripravOdpovedi(z: AsZakazka) {
        val klic = klicOtazek(z)
        if (odpovediPro == klic && _odpovedi.value.size == z.otazky.size) return
        odpovediPro = klic
        val ulozene = runCatching {
            val j = JSONObject(sp.getString("asistent_odpovedi", "{}") ?: "{}")
            if (j.optString("klic") != klic) null
            else j.optJSONArray("odpovedi")?.let { a -> (0 until a.length()).map { a.optString(it) } }
        }.getOrNull()
        _odpovedi.value = z.otazky.mapIndexed { i, o -> ulozene?.getOrNull(i)?.takeIf { it.isNotBlank() } ?: o.doporucena }
        _otazka.value = runCatching { JSONObject(sp.getString("asistent_odpovedi", "{}") ?: "{}") }.getOrNull()
            ?.takeIf { it.optString("klic") == klic }?.optInt("otazka", 0)?.coerceIn(0, (z.otazky.size - 1).coerceAtLeast(0)) ?: 0
    }

    private fun ulozOdpovedi() {
        sp.edit().putString("asistent_odpovedi", JSONObject().put("klic", odpovediPro)
            .put("odpovedi", JSONArray(_odpovedi.value)).put("otazka", _otazka.value).toString()).apply()
    }

    fun nastavOdpoved(i: Int, text: String, rucne: Boolean = true) {
        if (rucne) zastavRozhovor()
        _odpovedi.update { o -> o.mapIndexed { j, s -> if (j == i) text else s } }
        ulozOdpovedi()
    }

    fun dalsiOtazka() {
        val n = _zakazka.value?.otazky?.size ?: return
        zastavRozhovor()
        if (_otazka.value < n - 1) polozOtazku(_otazka.value + 1)
    }

    fun zastavRozhovor() {
        _rozhovor.value = null
        _slysim.value = ""
        hlas.stop()
        if (ucho.bezi) ucho.zavri()
    }

    fun umlkni() = zastavRozhovor()

    fun promluvKeStavu() {
        val z = _zakazka.value ?: return
        if (z.stav == "OTAZKA" && z.otazky.isNotEmpty()) pripravOdpovedi(z)
        val pred = videnyStav?.takeIf { it.first == z.id }?.second
        videnyStav = z.id to z.stav
        val klic = z.id + ":" + z.stav + ":" + z.verze + ":" + z.otazkyVerze + ":" + (z.vstup?.krok ?: "")
        if (promluveno == klic) return
        promluveno = klic
        if (z.stav !in setOf("OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_VSTUP", "HOTOVO")) { if (_rozhovor.value != null || _mluvi.value) zastavRozhovor(); return }
        if (!_ctiOtazky.value || !naObrazovceTed) return
        when (z.stav) {
            "OTAZKA" -> if (z.otazky.isNotEmpty()) polozOtazku(_otazka.value.coerceIn(0, z.otazky.size - 1))
            "CEKA_SCHVALENI" -> prectiPlan()
            "CEKA_NA_VSTUP" -> z.vstup?.let { v -> hlas.mluv(v.otazka.ifBlank { AsTexty.kdoPracuje(z) }) }

            "HOTOVO" -> if (pred != null && pred != "HOTOVO") hlas.mluv(t("Hotovo.") + " " + z.shrnuti.take(160))
        }
    }

    fun polozOtazku(i: Int, vynutit: Boolean = false) {
        val z = _zakazka.value?.takeIf { it.stav == "OTAZKA" && it.otazky.isNotEmpty() } ?: return
        val n = z.otazky.size
        hlas.stop()
        if (ucho.bezi) ucho.zavri()
        _slysim.value = ""
        if (i < n) { _otazka.value = i; ulozOdpovedi() }

        if (!_ctiOtazky.value && !vynutit) { _rozhovor.value = null; return }
        _rozhovor.value = i
        val veta = if (i < n) AsRozhovor.nahlas(z.otazky[i], i, n)
        else t("Rozumím:") + " " + _odpovedi.value.joinToString(". ") + ". " + t("Mám to tak odeslat? Řekni ano, nebo ne.")
        val mluvim = hlas.mluv(veta) { cele -> if (cele && _rozhovor.value == i) poslechni(i) }

        if (!mluvim) _rozhovor.value = null
    }

    fun poslechni(i: Int) {
        val z = _zakazka.value?.takeIf { it.stav == "OTAZKA" } ?: return
        if (!ucho.maOpravneni()) { _rozhovor.value = null; return }
        hlas.stop()
        _rozhovor.value = i
        _slysim.value = ""
        ucho.zacni("", slovaProDiktat(), jednou = true, naKonec = { receno -> zpracujOdpoved(z, i, receno) }) { _slysim.value = it }
    }

    private fun zpracujOdpoved(z: AsZakazka, i: Int, receno: String) {
        if (_rozhovor.value != i || _zakazka.value?.id != z.id || _zakazka.value?.stav != "OTAZKA") return
        _slysim.value = ""
        val n = z.otazky.size
        if (receno.isBlank()) {
            _rozhovor.value = null
            ucho.hlaska = t("Nic nebylo slyšet. Odpověz ťuknutím, nebo ťukni na mikrofon.")
            return
        }
        AsRozhovor.oprava(receno, n)?.let { polozOtazku(it); return }
        if (i < n) {
            nastavOdpoved(i, AsRozhovor.odpoved(z.otazky[i], receno), rucne = false)
            polozOtazku(i + 1)
            return
        }
        when {
            AsRozhovor.jeAno(receno) -> odpovez(_odpovedi.value)
            else -> { _rozhovor.value = null; if (AsRozhovor.jeNe(receno)) hlas.mluv(t("Dobře. Odpovědi můžeš upravit a odeslat ručně.")) }
        }
    }

    private fun prectiPlan() {
        val z = _zakazka.value?.takeIf { it.stav == "CEKA_SCHVALENI" } ?: return
        _rozhovor.value = PLAN
        val mluvim = hlas.mluv(AsRozhovor.planNahlas(z)) { cele ->
            if (!cele || _rozhovor.value != PLAN || !ucho.maOpravneni()) { if (_rozhovor.value == PLAN) _rozhovor.value = null; return@mluv }
            ucho.zacni("", arrayListOf(), jednou = true, naKonec = { receno ->
                _slysim.value = ""
                if (_rozhovor.value == PLAN) {
                    _rozhovor.value = null
                    val ted = _zakazka.value
                    if (ted?.id == z.id && ted.stav == "CEKA_SCHVALENI" && ted.kPotvrzeni == z.kPotvrzeni) when {
                        AsRozhovor.jeAno(receno) -> schval()
                        AsRozhovor.jeNe(receno) -> hlas.mluv(t("Dobře, plán počká. Můžeš ho změnit, nebo zrušit."))
                    }
                }
            }) { _slysim.value = it }
        }
        if (!mluvim) _rozhovor.value = null
    }

    fun obnovStav() {
        viewModelScope.launch(Dispatchers.IO) {

            var v = zjisti()
            if (v.druh == AsistentPripojeni.Druh.NEODPOVIDA) { delay(1_500); v = zjisti() }
            _stav.value = v.proObrazovku
            _stavZjisten.value = true
            if (v.druh == AsistentPripojeni.Druh.PRIPRAVEN) {

                if (_seznam.value.isEmpty()) nactiSeznam()
                nactiSlova()
            }
        }
    }

    private val _pripojuji = MutableStateFlow(false)

    val pripojuji: StateFlow<Boolean> = _pripojuji.asStateFlow()

    private val _oknoPrihlaseni = MutableStateFlow(false)

    val oknoPrihlaseni: StateFlow<Boolean> = _oknoPrihlaseni.asStateFlow()

    private val _dotazOkno = MutableStateFlow<String?>(null)

    val dotazOkno: StateFlow<String?> = _dotazOkno.asStateFlow()
    fun zrusDotazOkno() { _dotazOkno.value = null }

    fun pripojClauda(potvrzeno: Boolean = false) {
        if (_pripojuji.value) return
        _pripojuji.value = true
        _oknoPrihlaseni.value = false
        _dotazOkno.value = null
        _hlaska.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val hotovo = runCatching { klient().pripojClauda(potvrzeno) }.onFailure { e ->
                if (e is AsistentKlient.Odmitnuto && e.kod == AsistentKlient.KOD_OKNO) _dotazOkno.value = e.message.orEmpty()
                else _hlaska.value = (e as? AsistentKlient.Odmitnuto)?.message ?: t("Počítač neodpovídá. Zkus to znovu.")
            }.getOrNull()
            if (hotovo == false) {
                _oknoPrihlaseni.value = true

                for (pokus in 0 until 24) {
                    delay(5_000)
                    val v = zjisti()
                    _stav.value = v.proObrazovku
                    if (v.proObrazovku?.claude == true) break
                }
            } else obnovStav()
            _pripojuji.value = false
            _oknoPrihlaseni.value = false
        }
    }

    @Volatile private var jmenaZPocitace: Pair<List<String>, List<String>> = runCatching {
        val j = JSONObject(sp.getString("asistent_slova_pc", "{}") ?: "{}")
        fun pole(klic: String) = j.optJSONArray(klic)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        pole("postavy") to pole("hlasy")
    }.getOrDefault(emptyList<String>() to emptyList())
    @Volatile private var slovaNactena = 0L

    private fun nactiSlova() {
        if (System.currentTimeMillis() - slovaNactena < 5 * 60_000L) return
        runCatching {
            val k = klient()
            val nove = k.jmenaPostav() to k.nazvyHlasu()
            slovaNactena = System.currentTimeMillis()
            if (nove.first.isEmpty() && nove.second.isEmpty()) return
            jmenaZPocitace = nove
            sp.edit().putString("asistent_slova_pc",
                JSONObject().put("postavy", JSONArray(nove.first)).put("hlasy", JSONArray(nove.second)).toString()).apply()
        }
    }

    fun slovaProDiktat(): ArrayList<String> = DiktatSkladani.napoved(
        nazvyKaret = DiktatSkladani.nazvyKaret(), jmenaPostav = jmenaPostav() + jmenaZPocitace.first,
        hlasy = jmenaZPocitace.second, modely = DiktatSkladani.nazvyModelu(),
    )

    fun procNejde(): String? = if (!_stavZjisten.value) null else AsistentKlient.procNejde(_stav.value)

    fun nastavText(v: String) {
        _text.value = v
        sp.edit().putString("asistent_text", v).apply()
        if (_hlaska.value != null) _hlaska.value = null
    }

    fun napsano(v: String) {
        if (v == _text.value) return
        nastavText(v)
        ucho.rucniOprava(v)
    }

    private fun nactiPrilohy(): List<AsPriloha> = runCatching {
        val a = JSONArray(sp.getString("asistent_prilohy", "[]"))
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)

            val zdroj = File(o.optString("zdroj").ifBlank { o.getString("nahled") })
            val nahled = o.optString("nahled").takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }

            val pc = o.optString("pc").takeIf { it.isNotBlank() && o.optString("server", settings.serverUrl) == settings.serverUrl }
            if (zdroj.exists()) AsPriloha(o.getString("klic"), zdroj, nahled, o.optString("druh").ifBlank { "image" }, o.optString("role"),
                o.optString("nazev"), pc) else null
        }
    }.getOrDefault(emptyList())

    private fun ulozPrilohy() {
        val a = JSONArray()
        _prilohy.value.forEach {
            a.put(JSONObject().put("klic", it.klic).put("zdroj", it.zdroj.absolutePath).put("nahled", it.nahled?.absolutePath.orEmpty())
                .put("druh", it.druh).put("role", it.role).put("nazev", it.nazev).put("pc", it.naPocitaci.orEmpty())
                .put("server", settings.serverUrl))
        }
        sp.edit().putString("asistent_prilohy", a.toString()).apply()
    }

    fun pridejSoubory(uris: List<Uri>) {
        if (uris.isEmpty()) return
        ucho.hlaska = null
        val volno = MAX_PRILOH - _prilohy.value.size
        if (volno <= 0) { _hlaska.value = t("K zadání jde přiložit nejvýš %d příloh.").format(MAX_PRILOH); return }
        if (uris.size > volno) _hlaska.value = t("K zadání jde přiložit nejvýš %d příloh.").format(MAX_PRILOH)
        viewModelScope.launch(Dispatchers.IO) {
            val cr = getApplication<Application>().contentResolver
            for (uri in uris.take(volno)) {
                val typ = runCatching { cr.getType(uri) }.getOrNull().orEmpty()
                val nova = when {
                    typ.startsWith("video/") || typ.startsWith("audio/") -> runCatching { zkopirujMedium(uri, typ) }.getOrNull()
                        ?: run { _hlaska.value = t("Soubor se nepodařilo načíst."); null }
                    else -> {
                        val bmp = runCatching { ImageUtils.loadUpright(getApplication(), uri) }.getOrNull()
                        if (bmp == null) { _hlaska.value = t("Fotku se nepodařilo načíst."); null }
                        else {
                            val jpeg = ImageUtils.toJpeg(bmp)
                            val klic = otisk(jpeg)
                            AsPriloha(klic, File(slozka, "p_$klic.jpg").also { it.writeBytes(jpeg) })
                        }
                    }
                } ?: continue
                if (_prilohy.value.any { it.klic == nova.klic }) continue
                _prilohy.update { it + nova }
                ulozPrilohy()
                nahraj(nova.klic)
            }
        }
    }

    private fun zkopirujMedium(uri: Uri, typ: String): AsPriloha? {
        val cr = getApplication<Application>().contentResolver
        var jmeno = ""
        var velikost = -1L
        runCatching {
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) { jmeno = c.getString(0).orEmpty(); velikost = if (c.isNull(1)) -1L else c.getLong(1) }
            }
        }
        if (velikost > MAX_MEDIUM) { _hlaska.value = t("Soubor je moc velký (nejvýš %d MB).").format(MAX_MEDIUM / 1_000_000); return null }
        val video = typ.startsWith("video/")
        val pripona = jmeno.substringAfterLast('.', "").lowercase().takeIf { it.length in 2..4 && it.all(Char::isLetterOrDigit) }
            ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(typ) ?: if (video) "mp4" else "mp3"
        val docasny = File(slozka, "kopie_" + UUID.randomUUID() + ".part")
        val md = MessageDigest.getInstance("SHA-256")
        var celkem = 0L
        cr.openInputStream(uri)?.use { vstup ->
            docasny.outputStream().use { vystup ->
                val b = ByteArray(1 shl 16)
                while (true) {
                    val n = vstup.read(b)
                    if (n < 0) break
                    celkem += n
                    if (celkem > MAX_MEDIUM) break
                    if (celkem <= (4L shl 20)) md.update(b, 0, n)
                    vystup.write(b, 0, n)
                }
            }
        } ?: return null
        if (celkem > MAX_MEDIUM || celkem == 0L) {
            docasny.delete()
            if (celkem > 0) _hlaska.value = t("Soubor je moc velký (nejvýš %d MB).").format(MAX_MEDIUM / 1_000_000)
            return null
        }
        md.update(celkem.toString().toByteArray())
        val klic = md.digest().take(8).joinToString("") { "%02x".format(it) }
        val cil = File(slozka, "p_$klic.$pripona")
        if (cil.exists()) docasny.delete() else if (!docasny.renameTo(cil)) { docasny.delete(); return null }
        val nahled = if (!video) null else runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(cil.absolutePath)
                r.getFrameAtTime(0)?.let { snimek ->
                    val mensi = if (maxOf(snimek.width, snimek.height) <= 512) snimek
                        else Bitmap.createScaledBitmap(snimek, snimek.width * 512 / maxOf(snimek.width, snimek.height), snimek.height * 512 / maxOf(snimek.width, snimek.height), true)
                    File(slozka, "n_$klic.jpg").also { it.writeBytes(ImageUtils.toJpeg(mensi, 85)) }
                }
            } finally { runCatching { r.release() } }
        }.getOrNull()
        return AsPriloha(klic, cil, nahled, if (video) "video" else "audio", nazev = jmeno)
    }

    private val nahravane = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun nahraj(klic: String) {
        val p = _prilohy.value.firstOrNull { it.klic == klic } ?: return
        if (p.naPocitaci != null || !nahravane.add(klic)) return
        try {
            val vysledek = runCatching {
                val comfy = ComfyClient(settings.serverUrl)
                if (p.druh == "image") comfy.uploadImage(p.zdroj.readBytes(), "asistent_$klic.jpg")
                else comfy.uploadMedia(p.zdroj, "asistent_$klic." + p.zdroj.extension)
            }
            _prilohy.update { vse ->
                vse.map {
                    if (it.klic != klic) it
                    else vysledek.fold({ jmeno -> it.copy(naPocitaci = jmeno, chyba = null) },
                        { _ -> it.copy(chyba = t("Přílohu se nepodařilo nahrát na počítač.")) })
                }
            }
            ulozPrilohy()
        } finally {
            nahravane.remove(klic)
        }
    }

    private fun nahrajVseZnovu(): Boolean {
        _prilohy.update { vse -> vse.map { it.copy(naPocitaci = null, chyba = null) } }
        _prilohy.value.forEach { nahraj(it.klic) }
        return _prilohy.value.all { it.naPocitaci != null }
    }

    fun nahrajZnovu(klic: String) {
        _prilohy.update { vse -> vse.map { if (it.klic == klic) it.copy(chyba = null) else it } }
        viewModelScope.launch(Dispatchers.IO) { nahraj(klic) }
    }

    fun odeberPrilohu(klic: String) {
        _prilohy.update { vse -> vse.filterNot { it.klic == klic } }
        ulozPrilohy()
    }

    fun nastavRoli(klic: String, role: String) {
        _prilohy.update { vse -> vse.map { if (it.klic == klic) it.copy(role = role) else it } }
        ulozPrilohy()
    }

    fun posunPrilohu(klic: String, o: Int) {
        _prilohy.update { vse ->
            val i = vse.indexOfFirst { it.klic == klic }
            val j = i + o
            if (i < 0 || j !in vse.indices) vse else vse.toMutableList().apply { add(j, removeAt(i)) }
        }
        ulozPrilohy()
    }

    fun procNejdeOdeslat(): String? = when {
        _odesilam.value -> t("Odesílám zadání na počítač…")
        _text.value.isBlank() -> t("Napiš nebo nadiktuj, co chceš vytvořit.")
        _prilohy.value.any { it.nahrava } -> t("Počkej, až se přílohy nahrají na počítač.")
        _prilohy.value.any { it.chyba != null } -> t("Některou přílohu se nepodařilo nahrát. Zkus ji nahrát znovu, nebo ji odeber.")
        else -> procNejde()
    }

    fun odesli(poNahrani: Boolean = false) {
        if (_odesilam.value) return
        if (ucho.bezi) {
            _odesilam.value = true
            ucho.skonci { _odesilam.value = false; odesli() }
            return
        }
        if (procNejdeOdeslat() != null) return
        val text = _text.value.trim()
        val prilohy = _prilohy.value.filter { it.naPocitaci != null }
        val navazuje = _navazuje.value
        val otiskZadani = otisk((text + "|" + prilohy.joinToString(",") { it.naPocitaci + ":" + it.role } + "|" + navazuje.orEmpty()
            + "|" + _potvrzovat.value).toByteArray())
        val klientId = sp.getString("asistent_klient_id", null)?.takeIf { sp.getString("asistent_klient_otisk", null) == otiskZadani }
            ?: UUID.randomUUID().toString().also {
                sp.edit().putString("asistent_klient_id", it).putString("asistent_klient_otisk", otiskZadani).apply()
            }
        _odesilam.value = true
        _hlaska.value = null
        viewModelScope.launch(Dispatchers.IO) {
            posliKnihovnu()
            val vysledek = runCatching {
                val k = klient()
                val cisty = if (_cistit.value) k.vycisti(text) ?: text else text
                k.zaloz(klientId, cisty, prilohy.map { it.naPocitaci!! }, navazuje, _potvrzovat.value, Jazyk.anglicky, prilohy.map { it.role }) to cisty
            }

            if (!poNahrani && (vysledek.exceptionOrNull() as? AsistentKlient.Odmitnuto)?.kod == "priloha") {
                _hlaska.value = t("Nahrávám přílohy na počítač znovu…")
                val nahrano = nahrajVseZnovu()
                _odesilam.value = false
                if (nahrano) { _hlaska.value = null; withContext(Dispatchers.Main) { odesli(poNahrani = true) } }
                else _hlaska.value = t("Některou přílohu se nepodařilo nahrát. Zkus ji nahrát znovu, nebo ji odeber.")
                return@launch
            }
            _odesilam.value = false
            vysledek.onSuccess { (id, cisty) ->
                sp.edit().remove("asistent_klient_id").remove("asistent_klient_otisk").remove("asistent_text").remove("asistent_prilohy").apply()
                _text.value = ""
                _prilohy.value = emptyList()
                nastavNavazani(null)
                _zakazka.value = AsZakazka(id = id, text = cisty, stavText = t("Čtu zadání"))
                otevri(id)
            }.onFailure { e ->
                _hlaska.value = (e as? AsistentKlient.Odmitnuto)?.message
                    ?: t("Zadání se nepodařilo odeslat. Počítač neodpovídá. Zadání zůstalo tady, zkus to znovu.")
                obnovStav()
            }
        }
    }

    fun otevri(id: String) {
        if (ctenaId == id && cteni?.isActive == true) return
        zavriCteni()
        ctenaId = id
        sp.edit().putString("asistent_aktivni", id).apply()
        if (_zakazka.value?.id != id) _zakazka.value = AsZakazka(id = id)
        _pripojeno.value = true

        AsistentNaPozadi.pust(getApplication())
        cteni = viewModelScope.launch(Dispatchers.IO) {
            PrepisService.drz(getApplication(), "asistent", true)
            try {

                if (zaklad() == null) zjisti()
                val k = klient()

                runCatching { k.zakazka(id) }.onSuccess { z ->
                    if (z == null) {
                        _hlaska.value = t("Zakázka už na počítači není.")
                        zpetNaZadani()
                        return@launch
                    }
                    if (ctenaId == id) _zakazka.value = z
                }

                if (_zakazka.value?.takeIf { it.id == id }?.konec == true) return@launch
                k.cti(
                    id, _zakazka.value?.udalosti ?: 0,
                    pripraveno = { volani = it }, zruseno = { ctenaId != id },
                    naSpojeni = { if (ctenaId == id) _pripojeno.value = it },
                    ziva = { _zakazka.value?.takeIf { it.id == id }?.bezi != false },
                ) { u ->
                    if (ctenaId == id) {
                        val pred = _zakazka.value?.takeIf { it.id == id }
                        _zakazka.update { z -> z?.takeIf { it.id == id }?.prijmi(u) ?: z }

                        _zakazka.value?.takeIf { it.id == id }?.let { po -> AsistentNaPozadi.oznam(getApplication(), pred, po) }
                    }
                }
            } catch (e: Exception) {
                if (ctenaId == id) {
                    _pripojeno.value = false
                    _hlaska.value = e.message ?: t("Spojení s počítačem se nepodařilo obnovit.")
                }
            } finally {
                PrepisService.drz(getApplication(), "asistent", false)
            }
        }
    }

    fun nactiZnovu() {
        val id = _zakazka.value?.id ?: return
        _hlaska.value = null
        ctenaId = null
        otevri(id)
    }

    private fun zavriCteni() {
        ctenaId = null
        volani?.cancel()
        cteni?.cancel()
        cteni = null
    }

    fun zpetNaZadani() {
        zavriCteni()
        zastavRozhovor()
        _zakazka.value = null
        nastavNavazani(null)
        _hlaska.value = null
        sp.edit().remove("asistent_aktivni").apply()
        nactiSeznam()
    }

    fun upravTo() {
        val z = _zakazka.value ?: return
        zavriCteni()
        zastavRozhovor()
        _zakazka.value = null
        nastavNavazani(z.id)
        nactiSeznam()
        sp.edit().remove("asistent_aktivni").apply()
    }

    fun zrusNavazani() = nastavNavazani(null)

    private fun akce(poUspechu: (() -> Unit)? = null, co: (AsistentKlient, String) -> Unit) {
        val id = _zakazka.value?.id ?: return
        if (_posilam.value) return
        _posilam.value = true
        _hlaska.value = null
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { co(klient(), id) }.onFailure { e ->
                val odmitnuto = e as? AsistentKlient.Odmitnuto
                _hlaska.value = odmitnuto?.message ?: t("Počítač neodpovídá. Zkus to znovu.")

                if (odmitnuto?.kod in setOf("odpovezeno", "verze", "vstup")) { ctenaId = null; withContext(Dispatchers.Main) { otevri(id) } }
            }.onSuccess {
                poUspechu?.invoke()

                if (cteni?.isActive != true) { ctenaId = null; withContext(Dispatchers.Main) { otevri(id) } }
            }
            _posilam.value = false
        }
    }

    fun schval() { val v = _zakazka.value?.kPotvrzeni ?: return; zastavRozhovor(); akce { k, id -> k.schval(id, v) } }

    fun odpovez(odpovedi: List<String>?) {
        val z = _zakazka.value ?: return
        zastavRozhovor()
        val doplnene = odpovedi?.mapIndexed { i, o -> o.trim().ifBlank { z.otazky.getOrNull(i)?.doporucena.orEmpty() } }
        akce({ sp.edit().remove("asistent_odpovedi").apply() }) { k, id -> k.odpovez(id, doplnene, z.otazkyVerze) }
    }

    fun zastav() { zastavRozhovor(); akce { k, id -> k.zastav(id) } }
    fun zopakuj() = akce { k, id -> k.zopakuj(id) }

    fun zopakujSHlasem(idHlasu: String, jmeno: String) {
        if (idHlasu.isBlank()) return
        akce { k, id -> k.zopakuj(id, AsTexty.vetaOHlasu(idHlasu, jmeno)) }
    }

    fun zmenPlan(text: String) {
        val v = _zakazka.value?.kPotvrzeni ?: return
        if (text.isBlank()) return
        zastavRozhovor()
        akce { k, id -> k.zmenPlan(id, text.trim(), v) }
    }

    suspend fun obrazekVstupu(soubor: String, sirka: Int, cast: Float? = null): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val k = klient()
            val url = if (cast == null) k.nahled(soubor, "input", sirka) else k.snimek(soubor, "input", cast, sirka)
            k.bajty(url)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        }.getOrNull()
    }

    fun posliVolbu(hodnota: String) {
        val v = _zakazka.value?.vstup ?: return
        if (hodnota.isBlank()) return
        zastavRozhovor()
        akce { k, id -> k.dejVstup(id, v.krok, hodnota = hodnota.trim()) }
    }

    fun posliFotku(uri: Uri) {
        val v = _zakazka.value?.vstup ?: return
        zastavRozhovor()
        akce { k, id ->
            val bmp = runCatching { ImageUtils.loadUpright(getApplication(), uri) }.getOrNull()
                ?: throw AsistentKlient.Odmitnuto(t("Fotku se nepodařilo načíst."), "upload")
            val jmeno = try {
                ComfyClient(settings.serverUrl).uploadImage(ImageUtils.toJpeg(bmp), "asistent_fotka_${id}_${v.krok}.jpg")
            } catch (e: Exception) {
                throw AsistentKlient.Odmitnuto(t("Fotku se nepodařilo nahrát na počítač. Zkus to znovu."), "upload")
            }
            k.dejVstup(id, v.krok, soubor = jmeno)
        }
    }

    fun posliMasku(maska: Bitmap) {
        val z = _zakazka.value ?: return
        val v = z.vstup ?: return
        zastavRozhovor()
        akce { k, id ->
            val png = ByteArrayOutputStream().also { maska.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            val jmeno = try {
                ComfyClient(settings.serverUrl).uploadImage(png, "asistent_maska_${id.take(12)}_${v.krok}.png")
            } catch (e: Exception) {
                throw AsistentKlient.Odmitnuto(t("Masku se nepodařilo nahrát na počítač. Zkus to znovu."), "upload")
            }
            k.dejVstup(id, v.krok, soubor = jmeno)
        }
    }

    fun doKarty(prepsat: Boolean = false, naKartu: (String, Boolean) -> Unit) {
        val id = _zakazka.value?.id ?: return
        if (_posilam.value) return
        _posilam.value = true
        _hlaska.value = null
        _dotazPrepsat.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val v = runCatching { klient().doKarty(id, null, prepsat) }.onFailure { e ->
                val dotaz = AsistentKlient.dotazPrepsat(e)
                if (dotaz != null) _dotazPrepsat.value = dotaz
                else _hlaska.value = (e as? AsistentKlient.Odmitnuto)?.message ?: t("Počítač neodpovídá. Zkus to znovu.")
            }.getOrNull()
            _posilam.value = false
            if (v != null && v.karta.isNotBlank()) withContext(Dispatchers.Main) { naKartu(v.karta, v.prepsano) }
        }
    }

    private val _dotazPrepsat = MutableStateFlow<String?>(null)
    val dotazPrepsat: StateFlow<String?> = _dotazPrepsat.asStateFlow()
    fun zrusDotazPrepsat() { _dotazPrepsat.value = null }

    fun nactiSeznam() {
        viewModelScope.launch(Dispatchers.IO) {

            runCatching { klient().seznam() }.onSuccess { vse ->
                _seznam.value = vse.sortedWith(compareBy<AsSouhrn> {
                    when { it.stav in AsZakazka.CEKA_NA_TEBE -> 0; it.ziva -> 1; else -> 2 }
                }.thenByDescending { it.zalozeno })
            }
        }
    }

    fun skryj(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { klient().skryj(id) }
            nactiSeznam()
        }
    }

    private fun zarizeni(): String = sp.getString("asistent_zarizeni", null) ?: ("tel-" + UUID.randomUUID().toString().take(8)).also {
        sp.edit().putString("asistent_zarizeni", it).apply()
    }

    private fun posliKnihovnu() {
        runCatching {
            val uloziste = KnihovnaUloziste(File(getApplication<Application>().filesDir, KnihovnaUloziste.SLOZKA))
            val postavy = uloziste.nacti()
            val k = klient()
            val ja = zarizeni()
            val otiskKnihovny = otisk((postavy.joinToString("|") { "${it.id}:${it.verze}:${it.upraveno}" } + "@" + settings.serverUrl).toByteArray())
            val naPocitaci = k.knihovna()?.optJSONObject("zarizeni")?.optJSONObject(ja)
            if (naPocitaci?.optString("otisk") == otiskKnihovny) return
            if (postavy.isEmpty() && naPocitaci == null) return
            val nahrane = JSONObject(sp.getString("asistent_knihovna_fotky", "{}"))
            val comfy = ComfyClient(settings.serverUrl)
            val pole = JSONArray()
            var uplne = true
            postavy.forEachIndexed { poradi, p ->
                val fotky = JSONArray()
                for (f in (p.tvare().take(2) + listOfNotNull(p.cela()))) {
                    val klicFotky = f.sha.ifBlank { p.id + "_" + f.soubor } + "@" + settings.serverUrl
                    var jmeno = nahrane.optString(klicFotky)
                    if (jmeno.isBlank()) {
                        val soubor = uloziste.soubor(p, f)
                        if (!soubor.exists()) continue
                        _hlaska.value = t("Posílám knihovnu postav na počítač (%d z %d)…").format(poradi + 1, postavy.size)

                        jmeno = runCatching {
                            comfy.uploadImage(soubor.readBytes(), "postava_${f.sha.take(16).ifBlank { otisk(soubor.readBytes()) }}.jpg")
                        }.getOrNull().orEmpty()
                        if (jmeno.isBlank()) { uplne = false; continue }
                        nahrane.put(klicFotky, jmeno)

                        sp.edit().putString("asistent_knihovna_fotky", nahrane.toString()).apply()
                    }
                    fotky.put(JSONObject().put("soubor", jmeno).put("role", if (f.role == RoleFotky.TVAR) "face" else "body"))
                }
                pole.put(JSONObject().put("id", p.id).put("jmeno", p.jmeno).put("prezdivky", JSONArray(p.prezdivky))
                    .put("vzhled", p.vzhled).put("fotky", fotky)
                    .put("hlas", p.hlas?.takeIf { it.id.isNotBlank() }?.let { "lib:" + it.id }.orEmpty()))
            }
            k.posliKnihovnu(JSONObject().put("zmeneno", System.currentTimeMillis()).put("zarizeni", ja)
                .put("otisk", if (uplne) otiskKnihovny else "").put("postavy", pole))
        }
        _hlaska.value = null
    }

    fun jmenaPostav(): List<String> = runCatching {
        KnihovnaUloziste(File(getApplication<Application>().filesDir, KnihovnaUloziste.SLOZKA)).nacti().flatMap { listOf(it.jmeno) + it.prezdivky }
    }.getOrDefault(emptyList())

    fun naObrazovce() {
        naObrazovceTed = true
        cz.promptlab.h3video.engine.GenerationService.zrusOznameniAsistenta(getApplication())
        obnovStav()
        nactiSeznam()
        val id = _zakazka.value?.id ?: sp.getString("asistent_aktivni", null)
        if (id != null && (cteni?.isActive != true)) { ctenaId = null; otevri(id) }
        _prilohy.value.filter { it.nahrava }.forEach { p -> viewModelScope.launch(Dispatchers.IO) { nahraj(p.klic) } }
        if (hlidac?.isActive == true) return
        hlidac = viewModelScope.launch {

            var odPosledni = 0
            while (true) {
                delay(5_000L)
                odPosledni += 5
                if (_stav.value == null || odPosledni >= 60) { odPosledni = 0; obnovStav() }

                if (_zakazka.value == null && odPosledni % 15 == 0) nactiSeznam()

                val otevrena = _zakazka.value
                if (otevrena != null && otevrena.stav in setOf("CHYBA", "ZRUSENO") && cteni?.isActive != true && odPosledni % 10 == 0) {
                    val zije = withContext(Dispatchers.IO) {
                        runCatching { klient().seznam().firstOrNull { it.id == otevrena.id }?.ziva == true }.getOrDefault(false)
                    }
                    if (zije && _zakazka.value?.id == otevrena.id) { ctenaId = null; otevri(otevrena.id) }
                }
            }
        }
    }

    fun zObrazovky() {
        naObrazovceTed = false
        zastavRozhovor()
        hlidac?.cancel()
        hlidac = null
    }

    override fun onCleared() {

        val z = _zakazka.value
        val adresa = zaklad()
        if (adresa != null && z != null && ctenaId == z.id && AsOznameni.hlidat(z)) AsistentNaPozadi.prevezmi(getApplication(), adresa, z)
        zavriCteni()
        runCatching { ucho.zavri() }
        runCatching { hlas.zavri() }
        PrepisService.drz(getApplication(), "asistent", false)
        super.onCleared()
    }

    private fun otisk(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).take(8).joinToString("") { "%02x".format(it) }

    companion object {
        const val MAX_PRILOH = 12

        const val MAX_MEDIUM = 400L * 1000 * 1000

        const val PLAN = -2
    }
}
