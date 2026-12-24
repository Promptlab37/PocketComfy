package cz.promptlab.h3video.doplnek

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import cz.promptlab.h3video.MainViewModel
import cz.promptlab.h3video.comfy.ChybyComfy
import cz.promptlab.h3video.comfy.ComfyClient
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.comfy.H3ImageBuilder
import cz.promptlab.h3video.data.AppSettings
import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.higgs.HiggsLauncher
import cz.promptlab.h3video.sbmistne.SbMistniChyba
import cz.promptlab.h3video.sbmistne.SbMistniKresleni
import cz.promptlab.h3video.sbmistne.SbMistniObraz
import cz.promptlab.h3video.sbmistne.SbMistniOpravaQwen
import cz.promptlab.h3video.engine.PrepisService
import cz.promptlab.h3video.sbmistne.SbMistniRetez
import cz.promptlab.h3video.sbmistne.SbMistniScenar
import cz.promptlab.h3video.sbmistne.SbMistniServer
import cz.promptlab.h3video.sbmistne.SbMistniUloha
import cz.promptlab.h3video.sbmistne.SbMistniZadani
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.random.Random

object SbMistniBeh {
    private const val TAG = "SbMistne"
    private const val PREFS = "sbmistne"
    private const val KLIC_DOSTUPNE = "dostupne"
    private const val KLIC_MISTNE = "zpusob_mistne"

    data class Prubeh(val text: String, val poznamka: String? = null, val od: Long = System.currentTimeMillis())

    data class Dostupnost(val list: Boolean, val oprava: Boolean = true, val duvodOpravy: String = "", val duvod: String = "")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val zapis = Dispatchers.IO.limitedParallelism(1)

    private var app: Application? = null
    private var settings: AppSettings? = null
    private var sklad: SbMistniSklad? = null
    private var job: Job? = null
    private var overuje = false

    private val vlastniUlohy: MutableSet<String> = java.util.Collections.synchronizedSet(LinkedHashSet())

    fun ulohyKresleni(): Set<String> =
        synchronized(vlastniUlohy) { vlastniUlohy.toSet() } + listOfNotNull(_stav.value.rozdelano?.uloha?.takeIf { it.isNotEmpty() })

    private val chod = SbMistniChod()

    private val _stav = MutableStateFlow(SbMistniStav())
    val stav: StateFlow<SbMistniStav> = _stav.asStateFlow()

    private val _nacteno = MutableStateFlow(false)
    val nacteno: StateFlow<Boolean> = _nacteno.asStateFlow()
    private val _prubeh = MutableStateFlow<Prubeh?>(null)
    val prubeh: StateFlow<Prubeh?> = _prubeh.asStateFlow()
    private val _chyba = MutableStateFlow<String?>(null)
    val chyba: StateFlow<String?> = _chyba.asStateFlow()
    private val _zprava = MutableStateFlow<String?>(null)
    val zprava: StateFlow<String?> = _zprava.asStateFlow()
    private val _dostupnost = MutableStateFlow<Dostupnost?>(null)
    val dostupnost: StateFlow<Dostupnost?> = _dostupnost.asStateFlow()

    private val _bezOdpovedi = MutableStateFlow(false)
    val bezOdpovedi: StateFlow<Boolean> = _bezOdpovedi.asStateFlow()

    private val _mistne = MutableStateFlow(false)
    val mistne: StateFlow<Boolean> = _mistne.asStateFlow()

    fun zvolZpusob(mistne: Boolean) {
        if (!_nacteno.value || _mistne.value == mistne) return
        _mistne.value = mistne
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(KLIC_MISTNE, mistne)?.apply()
    }

    val pracuje: Boolean get() = job?.isActive == true

    fun priprav(vm: MainViewModel) {
        if (app != null) return
        val a = vm.getApplication<Application>()
        app = a
        settings = vm.settings
        val s = SbMistniSklad(File(a.filesDir, "sbmistne"))
        sklad = s
        scope.launch {

            val (ulozeny, volby) = withContext(Dispatchers.IO) {
                s.nacti() to a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).let { it.getBoolean(KLIC_DOSTUPNE, false) to it.getBoolean(KLIC_MISTNE, false) }
            }
            val dostupne = volby.first
            _mistne.value = volby.second
            _stav.value = ulozeny

            if (dostupne && _dostupnost.value == null) _dostupnost.value = Dostupnost(list = true)
            _nacteno.value = true
            launch(Dispatchers.IO) { s.uklid(ulozeny) }

            ulozeny.rozdelano?.let { pokracuj(it) }
        }
    }

    fun zmen(zmena: (SbMistniStav) -> SbMistniStav) {
        if (pracuje || !_nacteno.value) return
        zapisStav(zmena)
    }

    private fun zapisStav(zmena: (SbMistniStav) -> SbMistniStav) {

        val pred = _stav.getAndUpdate(zmena)
        if (pred == _stav.value) return
        val s = sklad ?: return
        scope.launch(zapis) { s.uloz(_stav.value) }
    }

    private fun zapisBehu(beh: Int, zmena: (SbMistniStav) -> SbMistniStav) = chod.kdyzPlati(beh) { zapisStav(zmena) }

    fun zavriChybu() { _chyba.value = null }
    fun zavriZpravu() { _zprava.value = null }
    fun oznam(text: String) { _zprava.value = text }

    private fun zaklad(): String = HiggsLauncher(settings!!.higgsUrl).base
    private fun comfy(): ComfyClient = ComfyClient(settings!!.serverUrl)

    private fun maSoubor(nabidka: List<String>, soubor: String): Boolean =
        nabidka.any { it.replace('\\', '/').substringAfterLast('/') == soubor }

    fun overDostupnost() {
        if (overuje || settings == null) return
        overuje = true
        scope.launch {
            try {

                val d = withContext(Dispatchers.IO) { zjistiDostupnost() ?: run { delay(800); zjistiDostupnost() } }
                _bezOdpovedi.value = d == null
                if (d != null) {
                    _dostupnost.value = d
                    app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(KLIC_DOSTUPNE, d.list)?.apply()
                }
            } finally {
                overuje = false
            }
        }
    }

    private suspend fun zjistiDostupnost(): Dostupnost? {
        val o = SbMistniServer(zaklad()).dotazNaStav()
        if (!o.odpovedel) return null
        val naPocitaci = o.stav ?: return Dostupnost(list = false)
        if (!naPocitaci.kDispozici) return Dostupnost(
            list = false,
            duvod = naPocitaci.duvod.ifBlank { t("Na počítači chybí modely pro kreslení storyboardu.") },
        )

        val unety = runCatching { comfy().unetNames() }.getOrNull() ?: return Dostupnost(list = true)
        if (!maSoubor(unety, H3ImageBuilder.UNET)) return Dostupnost(list = false, duvod = t("Na počítači chybí model MiniMax H3 Image."))
        return if (maSoubor(unety, SbMistniOpravaQwen.potrebnyModel)) Dostupnost(list = true)
        else Dostupnost(list = true, oprava = false, duvodOpravy = duvodBezQwenu())
    }

    private fun duvodBezQwenu() = t("Na počítači chybí model Qwen Image 2.1, proto tu políčka nejde opravovat. Stáhneš ho na stránce Modely.")

    private fun spust(rozdelano: SbMistniStav.Rozdelano, akce: suspend (Int) -> Unit) {
        if (pracuje || !_nacteno.value) return
        val a = app ?: return
        val beh = chod.novy()
        _chyba.value = null
        _zprava.value = null
        _prubeh.value = Prubeh(t("Připravuji…"))
        zapisStav { it.copy(rozdelano = rozdelano) }
        val klic = "sbmistne-$beh"
        PrepisService.drz(a, klic, true)
        job = scope.launch {
            try {

                withContext(Dispatchers.Default) { akce(beh) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w(TAG, "akce selhala", e)
                val text = when (e) {
                    is SbMistniChyba -> e.proUzivatele
                    is ComfyException -> e.userMessage
                    is OutOfMemoryError -> t("Telefonu došla paměť při práci s obrázkem. Zavři jiné aplikace a zkus to znovu.")
                    else -> t("Nepovedlo se to: %s").format(e.message ?: e.javaClass.simpleName)
                }
                chod.kdyzPlati(beh) { _chyba.value = text }
            } finally {
                PrepisService.drz(a, klic, false)

                chod.kdyzPlati(beh) {
                    _prubeh.value = null
                    zapisStav { it.copy(rozdelano = null) }
                }
            }
        }
    }

    private fun hlas(beh: Int, text: String, poznamka: String? = null) {
        chod.kdyzPlati(beh) {
            val ted = _prubeh.value

            _prubeh.value = if (ted != null && ted.text == text) ted.copy(poznamka = poznamka) else Prubeh(text, poznamka)
        }
    }

    private fun poznamka(beh: Int, text: String?) {
        chod.kdyzPlati(beh) {
            val ted = _prubeh.value ?: return@kdyzPlati
            if (ted.poznamka != text) _prubeh.value = ted.copy(poznamka = text)
        }
    }

    fun zrus() {
        chod.zrus()
        job?.cancel()
        job = null
        _prubeh.value = null
        zapisStav { it.copy(rozdelano = null) }
    }

    private fun retez(beh: Int): SbMistniRetez = SbMistniRetez(SbMistniServer(zaklad()), Kresleni(comfy()) { poznamka(beh, it) })

    private fun uloha(beh: Int, krok: String, id: String? = null) = SbMistniUloha(
        id = id?.ifEmpty { null },
        zalozena = { cislo -> zapisBehu(beh) { s -> s.copy(rozdelano = s.rozdelano?.copy(krok = krok, uloha = cislo)) } },
        poznamka = { poznamka(beh, it) },
    )

    private fun pokracuj(r: SbMistniStav.Rozdelano) = spust(r) { beh ->
        when (r.akce) {
            SbMistniStav.Rozdelano.NAVRH -> navrh(beh, r)
            SbMistniStav.Rozdelano.KRESLI -> kresli(beh, r.novySeed, r)
            else -> opravPolicko(beh, r)
        }
    }

    fun navrhni() = spust(SbMistniStav.Rozdelano(SbMistniStav.Rozdelano.NAVRH)) { beh -> navrh(beh, null) }

    private suspend fun navrh(beh: Int, r: SbMistniStav.Rozdelano?) {
        val s = _stav.value
        s.coChybi()?.let { throw SbMistniChyba(it) }
        val retez = retez(beh)
        val hlasFaze: (cz.promptlab.h3video.sbmistne.SbMistniFaze) -> Unit = { hlas(beh, it.text) }

        val hotovyScenar = r?.takeIf { it.krok == KROK_PLAN && it.scenar.isNotEmpty() }
            ?.let { runCatching { SbMistniScenar.zJson(JSONObject(it.scenar), s.mrizka.policek) }.getOrNull() }
        val plan = if (hotovyScenar != null) retez.planZeScenare(hotovyScenar, s.mrizka, hlasFaze, uloha(beh, KROK_PLAN, r.uloha))
        else retez.navrhni(
            s.zadani, s.mrizka, s.osoby.map { it.jmeno }, hlasFaze,
            scenarUloha = uloha(beh, KROK_SCENAR, r?.takeIf { it.krok == KROK_SCENAR }?.uloha),
            scenarHotov = { sc -> zapisBehu(beh) { st -> st.copy(rozdelano = st.rozdelano?.copy(krok = KROK_PLAN, uloha = "", scenar = sc.doJson().toString())) } },
            planUloha = uloha(beh, KROK_PLAN),
        )

        val bezProtejsku = s.copy(plan = plan, prirazeni = emptyMap()).bezProtejsku()
        val kreslit = !s.ukazatPlan && bezProtejsku.isEmpty()
        if (!zapisBehu(beh) {
                it.bezPlanu().copy(plan = plan, rozdelano = if (kreslit) SbMistniStav.Rozdelano(SbMistniStav.Rozdelano.KRESLI) else null)
            }) return
        if (kreslit) kresli(beh, novySeed = false, r = null)
        else if (!s.ukazatPlan) chod.kdyzPlati(beh) {
            _zprava.value = t("Scénář pojmenoval postavy jinak než ty. Vyber v plánu, komu patří fotka, a pak dej Nakreslit storyboard.")
        }
    }

    fun nakresli(novySeed: Boolean) =
        spust(SbMistniStav.Rozdelano(SbMistniStav.Rozdelano.KRESLI, novySeed = novySeed)) { beh -> kresli(beh, novySeed, null) }

    private suspend fun kresli(beh: Int, novySeed: Boolean, r: SbMistniStav.Rozdelano?) {
        val retez = retez(beh)
        var s = _stav.value
        var plan = s.plan ?: throw SbMistniChyba(t("Chybí plán storyboardu. Nejdřív ho nech navrhnout."))
        s.coChybiPredKreslenim()?.let { throw SbMistniChyba(it) }
        if (s.prepsane.isNotEmpty()) {
            var cizi: Map<Int, List<String>> = emptyMap()
            plan = retez.prepis(
                plan, s.prepsane, s.mrizka, { hlas(beh, it.text) }, cizi = { cizi = it },
                uloha = uloha(beh, KROK_PREPIS, r?.takeIf { it.krok == KROK_PREPIS }?.uloha),
            )
            val hotovy = plan
            if (!zapisBehu(beh) { it.copy(plan = hotovy, prepsane = emptyMap(), rozdelano = it.rozdelano?.copy(krok = "", uloha = "")) }) return
            s = _stav.value

            if (cizi.isNotEmpty()) throw SbMistniChyba(hlaskaCizi(cizi, plan.people.map { it.name }))
        }
        val client = comfy()

        val rozdelanyList = r?.takeIf { it.krok == KROK_LIST }?.uloha?.ifEmpty { null }
        val lora = if (rozdelanyList != null) "" else {
            zajistiComfy(beh, client)
            withContext(Dispatchers.IO) { SbMistniZadani.najdiLoru(client.loraNames()) }
                ?: throw SbMistniChyba(t("Na počítači chybí LoRA storyboardu (%s). Bez ní místní storyboard nakreslit nejde.").format(SbMistniZadani.LORA_SOUBOR))
        }

        val seed = r?.seed?.takeIf { it != 0L }
            ?: if (novySeed || s.nahodnySeed) Random.nextLong(1, 999_999_999_999_999L) else s.seed.coerceAtLeast(0L)
        zapisBehu(beh) { it.copy(rozdelano = it.rozdelano?.copy(seed = seed, novySeed = novySeed)) }

        val odUzivatele = s.fotkyProPlan()
        val fotky = withContext(Dispatchers.IO) {
            val vse = LinkedHashMap<String, ByteArray>()
            s.reference.forEach { (jmeno, f) -> File(f).takeIf { it.isFile }?.let { vse[jmeno] = it.readBytes() } }
            odUzivatele.forEach { (jmeno, f) -> File(f).takeIf { it.isFile }?.let { vse[jmeno] = it.readBytes() } }
            vse
        }
        val sk = sklad!!
        val v = retez.nakresli(
            plan, s.mrizka, s.format, fotky, seed, lora, s.sila,

            postavaHotova = { jmeno, data ->
                val soubor = sk.novy("postava").also { it.writeBytes(data) }
                zapisBehu(beh) { it.copy(reference = it.reference + (jmeno to soubor.path)) }
            },
            listUloha = uloha(beh, KROK_LIST, rozdelanyList),
            odUzivatele = odUzivatele.keys.toSet(),
        ) { f, _ -> hlas(beh, f.text, _prubeh.value?.poznamka) }
        val soubor = withContext(Dispatchers.IO) { sk.novy("list").also { it.writeBytes(v.list) }.path }
        if (!zapisBehu(beh) { it.copy(list = soubor, listSeed = seed, oprava = null, opraveno = false, rozdelano = null) }) return
        uvolniGrafiku(client)
        scope.launch(Dispatchers.IO) { sk.uklid(_stav.value) }
    }

    internal fun hlaskaCizi(cizi: Map<Int, List<String>>, obsazeni: List<String>): String {
        val kde = cizi.entries.joinToString("; ") { (p, jmena) -> t("políčko %d: %s").format(p, jmena.joinToString(", ")) }
        return t("Přepsaný řádek mluví o postavě, kterou plán nezná (%s). Na listu by chyběla — plán počítá jen s postavami: %s. Novou postavu doplň v zadání a nech storyboard navrhnout znovu, nebo řádek přepiš bez ní. Když ti to nevadí, dej Nakreslit storyboard ještě jednou.")
            .format(kde, obsazeni.joinToString(", "))
    }

    fun oprav(policko: Int, veta: String) {
        val r = SbMistniStav.Rozdelano(SbMistniStav.Rozdelano.OPRAVA, policko = policko, veta = veta, seed = Random.nextLong(1, 999_999_999_999_999L))
        spust(r) { beh -> opravPolicko(beh, r) }
    }

    private suspend fun opravPolicko(beh: Int, r: SbMistniStav.Rozdelano) {
        val s = _stav.value
        if (s.list.isEmpty()) throw SbMistniChyba(t("Není co opravovat — list ještě není nakreslený."))
        val client = comfy()
        val rozdelane = r.takeIf { it.krok == KROK_OPRAVA }?.uloha?.ifEmpty { null }
        if (rozdelane == null) {
            zajistiComfy(beh, client)

            val unety = withContext(Dispatchers.IO) { runCatching { client.unetNames() }.getOrNull() }
            if (unety != null && !maSoubor(unety, SbMistniOpravaQwen.potrebnyModel)) {
                _dostupnost.value = Dostupnost(list = true, oprava = false, duvodOpravy = duvodBezQwenu())
                throw SbMistniChyba(duvodBezQwenu())
            }
        }
        val list = withContext(Dispatchers.IO) { File(s.list).readBytes() }
        val v = retez(beh).oprav(list, s.mrizka, r.policko, r.veta, r.seed, kresleniUloha = uloha(beh, KROK_OPRAVA, rozdelane)) { f, _ ->
            hlas(beh, f.text, _prubeh.value?.poznamka)
        }
        val sk = sklad!!
        val oprava = withContext(Dispatchers.IO) {
            SbMistniStav.Oprava(
                r.policko,
                sk.novy("oprava_pred").also { it.writeBytes(v.pred) }.path,
                sk.novy("oprava_po").also { it.writeBytes(v.po) }.path,
                sk.novy("oprava_list").also { it.writeBytes(v.list) }.path,
            )
        }
        if (!zapisBehu(beh) { it.copy(oprava = oprava, rozdelano = null) }) return
        uvolniGrafiku(client)
    }

    fun pouzijOpravu() {
        val o = _stav.value.oprava ?: return
        zmen { it.copy(list = o.list, oprava = null, opraveno = true) }
        sklad?.let { s -> scope.launch(Dispatchers.IO) { s.uklid(_stav.value) } }
    }

    fun vratOpravu() {
        if (_stav.value.oprava == null) return
        zmen { it.copy(oprava = null) }
        sklad?.let { s -> scope.launch(Dispatchers.IO) { s.uklid(_stav.value) } }
    }

    private suspend fun zajistiComfy(beh: Int, client: ComfyClient) = withContext(Dispatchers.IO) {
        if (client.isAlive() || client.launcherStav() == "running") return@withContext
        val faze = _prubeh.value?.text ?: t("Připravuji…")
        val ts = cz.promptlab.h3video.util.Tailscale.zajisti(app!!, settings!!.serverUrlRaw) { hlas(beh, faze, it) }
        if (ts == cz.promptlab.h3video.util.Tailscale.Vysledek.ZAPNUTO && client.isAlive()) return@withContext
        hlas(beh, faze, t("Zapínám ComfyUI na počítači…"))
        if (!client.requestServerStart() && !client.launcherAlive()) throw SbMistniChyba(
            t("Počítač neodpovídá. Zkontroluj, že je zapnutý a přihlášený a že máš v telefonu zapnutý Tailscale."))
        val od = System.currentTimeMillis()
        while (System.currentTimeMillis() - od < 6 * 60_000L) {
            delay(3000)
            if (client.isAlive()) { hlas(beh, faze, null); return@withContext }
        }
        throw SbMistniChyba(t("ComfyUI se na počítači nerozjelo ani po šesti minutách."))
    }

    private fun uvolniGrafiku(client: ComfyClient) {
        scope.launch(Dispatchers.IO) {
            runCatching { if (ComfyClient.smiUvolnit(client.systemStats())) client.freeMemory() }
        }
    }

    private class Kresleni(private val client: ComfyClient, private val poznamka: (String?) -> Unit) : SbMistniKresleni {
        private val clientId = "sbmistne-" + UUID.randomUUID()

        override suspend fun nahraj(png: ByteArray, jmeno: String): String = withContext(Dispatchers.IO) {
            opakuj { client.uploadImage(png, jmeno) }
        }

        private suspend fun <T> opakuj(pokusu: Int = 4, akce: () -> T): T {
            var posledni: Exception? = null
            repeat(pokusu) { k ->
                try { return akce() } catch (e: java.io.IOException) { posledni = e }
                delay(2000L * (k + 1))
            }
            throw SbMistniChyba(t("Počítač neodpověděl (%s). Zkontroluj spojení a zkus to znovu.").format(posledni?.javaClass?.simpleName ?: "?"), posledni)
        }

        override suspend fun nakresli(graf: JSONObject, uloha: SbMistniUloha, postup: (Float) -> Unit): ByteArray {

            val pid = uloha.id ?: UUID.randomUUID().toString().lowercase()
            vlastniUlohy += pid
            if (uloha.id == null) {

                withContext(Dispatchers.IO) {
                    try {
                        client.queuePrompt(graf, clientId, pid)
                    } catch (e: java.io.IOException) {
                        delay(3000)
                        if (client.promptKnown(pid) != true) opakuj { client.queuePrompt(graf, clientId, pid) }
                    }
                }
                uloha.zalozena(pid)
            }
            suspend fun zrusNaPocitaci() = withContext(NonCancellable + Dispatchers.IO) {
                runCatching { client.deleteFromQueue(pid) }
                runCatching { client.interrupt(pid) }
            }
            try {
                var neznama = 0
                var bezObrazku = 0
                val hlidka = SbMistniHlidka(System.currentTimeMillis())
                while (true) {
                    val h = withContext(Dispatchers.IO) { client.history(pid) }
                    if (h != null) {
                        hlidka.odpovedel(System.currentTimeMillis(), kresli = true)
                        val st = h.optJSONObject("status")
                        if (st?.optString("status_str") == "error") throw SbMistniChyba(
                            ChybyComfy.zeStavu(st) ?: t("ComfyUI ohlásilo chybu při kreslení."))
                        val obrazek = vystup(h)
                        if (obrazek != null) return withContext(Dispatchers.IO) { stahni(obrazek) }

                        if (++bezObrazku >= 3) throw SbMistniChyba(t("Kreslení na počítači doběhlo, ale žádný obrázek neuložilo. Zkus to znovu."))
                    } else {
                        val pred = withContext(Dispatchers.IO) { client.queuePosition(pid) }
                        when {
                            pred > 0 -> {
                                neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = false)
                                poznamka(t("Ve frontě na počítači, před tebou %d").format(pred))
                            }
                            pred == 0 -> { neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = true); poznamka(null) }
                            else -> when (withContext(Dispatchers.IO) { client.promptKnown(pid) }) {
                                true -> { neznama = 0; hlidka.odpovedel(System.currentTimeMillis(), kresli = true) }
                                false -> {
                                    hlidka.odpovedel(System.currentTimeMillis(), kresli = false)
                                    if (++neznama >= 6) throw SbMistniChyba(
                                        t("ComfyUI se na počítači mezitím restartovalo a rozdělaná úloha se ztratila. Spusť to znovu."))
                                }
                                null -> Unit
                            }
                        }
                    }

                    val ticho = try {
                        hlidka.stav(System.currentTimeMillis())
                    } catch (e: SbMistniChyba) {
                        zrusNaPocitaci()
                        throw e
                    }
                    if (ticho != null) poznamka(ticho)
                    postup(0f)
                    delay(1500L)
                }
            } catch (e: CancellationException) {
                zrusNaPocitaci()
                throw e
            }
        }

        private fun vystup(h: JSONObject): Triple<String, String, String>? {
            val vystupy = h.optJSONObject("outputs") ?: return null
            for (id in vystupy.keys()) {
                val obr = vystupy.optJSONObject(id)?.optJSONArray("images") ?: continue
                for (i in 0 until obr.length()) {
                    val o = obr.optJSONObject(i) ?: continue
                    if (o.optString("type") == "output") return Triple(o.optString("filename"), o.optString("subfolder"), "output")
                }
            }
            return null
        }

        private suspend fun stahni(o: Triple<String, String, String>): ByteArray {
            val docasny = File.createTempFile("sbmistne", ".png")
            try {
                opakuj { client.download(client.viewUrl(o.first, o.second, o.third), docasny) { _, _ -> } }
                return docasny.readBytes()
            } finally {
                docasny.delete()
            }
        }

        override fun dekoduj(png: ByteArray): SbMistniObraz {
            val bmp = BitmapFactory.decodeByteArray(png, 0, png.size, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
                ?: throw SbMistniChyba(t("Obrázek z počítače se nepodařilo přečíst."))
            try {
                val body = IntArray(bmp.width * bmp.height)
                bmp.getPixels(body, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                return SbMistniObraz(bmp.width, bmp.height, body)
            } finally {
                bmp.recycle()
            }
        }

        override fun zakoduj(obraz: SbMistniObraz): ByteArray {
            val bmp = Bitmap.createBitmap(obraz.body, obraz.w, obraz.h, Bitmap.Config.ARGB_8888)
            try {
                return ByteArrayOutputStream(obraz.w * obraz.h).also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            } finally {
                bmp.recycle()
            }
        }
    }

    private const val KROK_SCENAR = "scenar"
    private const val KROK_PLAN = "plan"
    private const val KROK_PREPIS = "prepis"
    private const val KROK_LIST = "list"
    private const val KROK_OPRAVA = "oprava"

    fun odhad(faze: String): String? = when {
        faze.startsWith(t("Píšu scénář")) -> t("Obvykle do minuty; poprvé se k tomu čtvrt minuty načítá model.")
        faze.startsWith(t("Píšu plán políček")) -> t("Obvykle minutu až minutu a půl.")

        faze.startsWith(t("Kreslím postavy")) -> t("První postava asi minutu a půl, každá další čtvrt minuty.")
        faze.startsWith(t("Kreslím list")) -> t("Obvykle minutu a čtvrt.")
        faze.startsWith(t("Kreslím opravu")) -> t("Obvykle minutu až minutu a půl.")
        else -> null
    }

    fun pridejFotku(idOsoby: String, uri: android.net.Uri) {
        val a = app ?: return
        val sk = sklad ?: return
        scope.launch {
            val cil = sk.novy("fotka")
            val ok = withContext(Dispatchers.IO) {
                cz.promptlab.h3video.util.ImageUtils.importToApp(a, uri, cil, maxEdge = 2048)?.also { it.recycle() } != null
            }
            if (!ok) { _chyba.value = t("Fotku se nepodařilo načíst. Zkus jinou, nebo ji nejdřív stáhni do telefonu."); return@launch }

            if (pracuje) { _zprava.value = t("Fotku jsem nepřidala — storyboard se zrovna dělá. Přidej ji, až doběhne."); return@launch }

            zmen { s -> s.copy(osoby = s.osoby.map { if (it.id == idOsoby) it.copy(fotka = cil.path) else it }) }
        }
    }

    fun ulozDoGalerie() {
        val a = app ?: return
        val soubor = File(_stav.value.list).takeIf { it.isFile } ?: return
        scope.launch {
            val jmeno = "Storyboard_" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date()) + ".png"
            val ok = withContext(Dispatchers.IO) { runCatching { cz.promptlab.h3video.util.MediaSaver.saveImageToGallery(a, soubor, jmeno) }.getOrDefault(false) }

            if (ok) android.widget.Toast.makeText(a, t("Uloženo do galerie."), android.widget.Toast.LENGTH_SHORT).show()
            else _chyba.value = t("List se nepodařilo uložit do galerie.")
        }
    }

    fun filmMaRozdelane(vm: MainViewModel): Boolean = vm.sbFilm.value.let { it.storyboard != null || it.scenar.isNotBlank() }

    fun pouzijVeFilmu(vm: MainViewModel) {
        val s = _stav.value
        val soubor = File(s.list).takeIf { it.isFile } ?: return
        val sk = sklad ?: return
        scope.launch {
            val cil = withContext(Dispatchers.IO) {
                runCatching { sk.novy("film").also { it.writeBytes(sCisly(soubor, s.mrizka.sloupcu, s.mrizka.radku)) } }.getOrNull()
            }
            if (cil == null) { _chyba.value = t("List se nepodařilo připravit pro film."); return@launch }
            vm.posliListDoStoryboardu(cil, when (s.format) {
                cz.promptlab.h3video.sbmistne.SbMistniFormat.NAVYSKU -> cz.promptlab.h3video.data.LongMmPomer.NAVYSKU
                cz.promptlab.h3video.sbmistne.SbMistniFormat.NASIRKU -> cz.promptlab.h3video.data.LongMmPomer.NASIRKU
                cz.promptlab.h3video.sbmistne.SbMistniFormat.CTVEREC -> cz.promptlab.h3video.data.LongMmPomer.CTVEREC
            }) { ok ->

                if (!ok) _chyba.value = t("List se do Filmu ze storyboardu nepodařilo vložit. Zkus to znovu.")
            }
        }
    }

    private fun sCisly(soubor: File, sloupcu: Int, radku: Int): ByteArray {
        val puvodni = BitmapFactory.decodeFile(soubor.path) ?: error("list nejde přečíst")
        val bmp = puvodni.copy(Bitmap.Config.ARGB_8888, true)
        puvodni.recycle()
        try {
            val platno = android.graphics.Canvas(bmp)
            val rezy = SbMistniObraz.rezy(bmp.width, bmp.height, sloupcu, radku)
            val vyska = (rezy.first().h * 0.085f).coerceAtLeast(28f)
            val stitek = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xE6101014.toInt() }
            val pismo = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt(); textSize = vyska * 0.72f; textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            rezy.forEachIndexed { i, r ->
                val okraj = vyska * 0.25f
                val obdelnik = android.graphics.RectF(r.x0 + okraj, r.y0 + okraj, r.x0 + okraj + vyska * 1.15f, r.y0 + okraj + vyska)
                platno.drawRoundRect(obdelnik, vyska * 0.22f, vyska * 0.22f, stitek)
                platno.drawText((i + 1).toString(), obdelnik.centerX(), obdelnik.centerY() - (pismo.ascent() + pismo.descent()) / 2f, pismo)
            }
            return ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        } finally {
            bmp.recycle()
        }
    }
}
