package cz.promptlab.h3video.asistent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import cz.promptlab.h3video.data.Jazyk
import cz.promptlab.h3video.data.t

class Naslouchani(private val ctx: Context) {

    var bezi by mutableStateOf(false)
        private set

    var hlasitost by mutableFloatStateOf(0f)
        private set

    var hlaska by mutableStateOf<String?>(null)

    private var rozpoznavac: SpeechRecognizer? = null
    private var skladani: DiktatSkladani? = null
    private var naText: (String) -> Unit = {}
    private var napoved: ArrayList<String> = arrayListOf()
    private var prazdnych = 0
    private var neco = false
    private val hlavni = Handler(Looper.getMainLooper())
    private var pojistka: Runnable? = null
    private var jenJednou = false
    private var poKonci: ((String) -> Unit)? = null
    private var poSkonceni: (() -> Unit)? = null
    private var dobiha: Runnable? = null
    private var restart: Runnable? = null
    private var zahodit = false

    private val chyby = ChybyRozpoznavani()

    private var beh = 0

    fun maOpravneni(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun zacni(
        vychozi: String, slova: ArrayList<String>,

        jednou: Boolean = false,

        naKonec: ((String) -> Unit)? = null,
        naZmenu: (String) -> Unit,
    ) {
        if (bezi) return
        hlaska = null
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            hlaska = t("Hlasové zadávání v telefonu není k dispozici. Zapni v telefonu službu rozpoznávání řeči.")
            naKonec?.invoke("")
            return
        }
        if (dobiha != null) dokonci()
        beh++
        skladani = DiktatSkladani(vychozi)
        naText = naZmenu
        napoved = slova
        jenJednou = jednou
        poKonci = naKonec
        prazdnych = 0
        neco = false
        zahodit = false
        chyby.slysim()
        bezi = true
        poslouchej()
    }

    fun skonci(pak: (() -> Unit)? = null) {
        if (!bezi) {
            if (dobiha != null && pak != null) { val dalsi = poSkonceni; poSkonceni = { dalsi?.invoke(); pak() } }
            else pak?.invoke()
            return
        }
        bezi = false
        hlasitost = 0f
        zrusPojistku()

        val odpoved = poKonci
        poKonci = null
        poSkonceni = if (odpoved == null) pak else { -> odpoved(skladani?.zaklad.orEmpty()); pak?.invoke() }
        runCatching { rozpoznavac?.stopListening() }

        dobiha = Runnable { dobiha = null; if (!bezi) dokonci() }.also { hlavni.postDelayed(it, 1500) }
    }

    private fun dokonci() {
        dobiha?.let { hlavni.removeCallbacks(it) }
        dobiha = null
        zavri()
        val pak = poSkonceni
        poSkonceni = null
        pak?.invoke()
    }

    fun rucniOprava(text: String) {
        if (!bezi) return
        skladani = DiktatSkladani(text)
        zahodit = true
        zrusPojistku()
        runCatching { rozpoznavac?.cancel() }
        restart?.let { hlavni.removeCallbacks(it) }

        restart = Runnable { restart = null; if (bezi) { zahodit = false; poslouchej() } }.also { hlavni.postDelayed(it, 900) }
    }

    fun zavri() {
        bezi = false
        hlasitost = 0f
        zrusPojistku()
        restart?.let { hlavni.removeCallbacks(it) }
        restart = null
        poKonci = null
        runCatching { rozpoznavac?.cancel() }
        runCatching { rozpoznavac?.destroy() }
        rozpoznavac = null
    }

    private fun zrusPojistku() {
        pojistka?.let { hlavni.removeCallbacks(it) }
        pojistka = null
    }

    private fun natahniPojistku(s: Int) {
        zrusPojistku()
        pojistka = Runnable {
            if (bezi) konec(if (neco) null else t("Nic nebylo slyšet. Ťukni na mikrofon a zkus to znovu."))
        }.also { hlavni.postDelayed(it, s * 1000L) }
    }

    private fun poslouchej() {
        runCatching { rozpoznavac?.destroy() }
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        rozpoznavac = r
        val muj = beh
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { if (muj == beh && bezi) natahniPojistku(12) }
            override fun onBeginningOfSpeech() { if (muj == beh && bezi) { chyby.slysim(); natahniPojistku(30) } }
            override fun onRmsChanged(rmsdB: Float) { if (muj == beh && bezi) hlasitost = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { if (muj == beh && bezi) { hlasitost = 0f; natahniPojistku(8) } }
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val kus = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (kus.isBlank() || !bezi || muj != beh || zahodit || r !== rozpoznavac) return
                natahniPojistku(30)
                skladani?.let { naText(it.prubezne(kus)) }
            }

            override fun onResults(results: Bundle?) {
                if (muj != beh || r !== rozpoznavac) return
                if (zahodit) return
                val kus = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                chyby.slysim()
                if (kus.isNotBlank()) {
                    neco = true
                    prazdnych = 0
                    skladani?.let { naText(it.potvrd(kus)) }
                } else {
                    prazdnych++
                    skladani?.let { naText(it.zaklad) }
                }
                dalsi()
            }

            override fun onError(error: Int) {
                if (muj != beh || r !== rozpoznavac || zahodit) return

                skladani?.let { naText(it.zaklad) }
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> { prazdnych++; dalsi() }

                    SpeechRecognizer.ERROR_CLIENT -> when {
                        !bezi -> dokonci()
                        chyby.chybaKlienta() -> dalsi()
                        else -> konec(t("Rozpoznávání řeči se nepodařilo spustit."))
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> konec(t("Appka nemá povolený mikrofon. Povol ho v nastavení telefonu."))
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                        konec(t("Rozpoznávání řeči se nepřipojilo. Zkontroluj internet v telefonu."))

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        val cekat = if (bezi) chyby.zaneprazdneno() else null
                        if (cekat == null) konec(t("Mikrofon právě používá jiná aplikace."))
                        else hlavni.postDelayed({ if (muj == beh && bezi && r === rozpoznavac) poslouchej() }, cekat)
                    }
                    SpeechRecognizer.ERROR_AUDIO -> konec(t("Mikrofon se nepodařilo zapnout."))
                    else -> konec(t("Rozpoznávání řeči skončilo chybou (%d).").format(error))
                }
            }
        })
        val jazyk = if (Jazyk.anglicky) "en-US" else "cs-CZ"
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, jazyk)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
            if (Build.VERSION.SDK_INT >= 33) {

                putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
                putExtra(RecognizerIntent.EXTRA_HIDE_PARTIAL_TRAILING_PUNCTUATION, true)

                if (napoved.isNotEmpty()) putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, napoved)
            }
        }
        natahniPojistku(12)
        runCatching { r.startListening(i) }.onFailure { konec(t("Rozpoznávání řeči se nepodařilo spustit.")) }
    }

    private fun dalsi() {
        if (!bezi) { dokonci(); return }

        if (jenJednou && (neco || prazdnych >= 1)) { konec(null); return }
        if (prazdnych >= 2) {
            konec(if (neco) null else t("Nic nebylo slyšet. Ťukni na mikrofon a zkus to znovu."))
            return
        }
        poslouchej()
    }

    private fun konec(duvod: String?) {
        val pak = poKonci
        val text = skladani?.zaklad.orEmpty()
        zavri()
        if (duvod != null) hlaska = duvod
        pak?.invoke(text)
    }
}

@Composable
fun rememberNaslouchani(sdilene: Naslouchani? = null): Pair<Naslouchani, (String, ArrayList<String>, (String) -> Unit) -> Unit> {
    val ctx = LocalContext.current
    val n = remember(sdilene) { sdilene ?: Naslouchani(ctx.applicationContext) }
    var cekajici by remember { mutableStateOf<Triple<String, ArrayList<String>, (String) -> Unit>?>(null) }
    val aktualni by rememberUpdatedState(cekajici)
    val zadost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { povoleno ->
        val c = aktualni
        cekajici = null
        if (povoleno && c != null) n.zacni(c.first, c.second, naZmenu = c.third)
        else if (!povoleno) n.hlaska = t("Bez mikrofonu diktovat nejde. Povol ho appce v nastavení telefonu, nebo zadání napiš.")
    }
    DisposableEffect(n) { onDispose { n.zavri() } }
    val prepni: (String, ArrayList<String>, (String) -> Unit) -> Unit = { vychozi, slova, naZmenu ->
        when {
            n.bezi -> n.skonci()
            n.maOpravneni() -> n.zacni(vychozi, slova, naZmenu = naZmenu)
            else -> { cekajici = Triple(vychozi, slova, naZmenu); zadost.launch(Manifest.permission.RECORD_AUDIO) }
        }
    }
    return n to prepni
}

@Composable
fun rememberZadostOMikrofon(n: Naslouchani, pak: () -> Unit): () -> Unit {
    val aktualni by rememberUpdatedState(pak)
    val zadost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { povoleno ->
        if (povoleno) aktualni()
        else n.hlaska = t("Bez mikrofonu diktovat nejde. Povol ho appce v nastavení telefonu, nebo zadání napiš.")
    }
    return { if (n.maOpravneni()) aktualni() else zadost.launch(Manifest.permission.RECORD_AUDIO) }
}
