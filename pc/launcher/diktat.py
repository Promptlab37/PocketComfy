import json
import os
import re
import subprocess
import tempfile
import threading
import time
import urllib.request
import wave

MODEL_GPU = "large-v3"
MODEL_CPU = "large-v3-turbo"
MIN_VRAM_GB = 3.0
DRZET_S = 120
MAX_SEKUND = 120

_lock = threading.Lock()
_model = None
_naposledy = 0.0
_uvolnovac = None


def _log(msg):
    if LOG is not None:
        try:
            LOG("diktat: " + msg)
            return
        except Exception:
            pass
    print("diktat:", msg)


def _volna_vram_gb():
    try:
        out = subprocess.run(["nvidia-smi", "--query-gpu=memory.free", "--format=csv,noheader,nounits"],
                             capture_output=True, text=True, timeout=10, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        return int(out.stdout.strip().splitlines()[0]) / 1024
    except Exception:
        return None


def _comfy_generuje(port=8188):
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{port}/queue", timeout=3) as r:
            d = json.loads(r.read())
            return bool(d.get("queue_running")) or bool(d.get("queue_pending"))
    except Exception:
        return True


def _vyber_zarizeni():
    vram = _volna_vram_gb()
    if vram is not None and vram >= MIN_VRAM_GB and not _comfy_generuje():
        return MODEL_GPU, "cuda", "float16"
    return MODEL_CPU, "cpu", "int8"


def _nacti_model(jmeno, zarizeni, presnost, cache):
    global _model
    if _model and _model[0] == jmeno and _model[1] == zarizeni:
        return _model[2]
    uvolni()
    from faster_whisper import WhisperModel
    t0 = time.time()
    m = WhisperModel(jmeno, device=zarizeni, compute_type=presnost, download_root=cache or None)
    _model = (jmeno, zarizeni, m)
    _log(f"model {jmeno} na {zarizeni}/{presnost} nahrán za {time.time() - t0:.1f} s")
    return m


def uvolni():
    global _model
    if _model:
        _log(f"model {_model[0]} ({_model[1]}) uvolněn")
        _model = None
        try:
            import gc
            gc.collect()
        except Exception:
            pass


def _naplanuj_uvolneni():
    global _uvolnovac

    def _hlidac():
        while True:
            time.sleep(10)
            with _lock:
                if _model is None:
                    return
                if time.time() - _naposledy >= DRZET_S:
                    uvolni()
                    return

    if _uvolnovac is None or not _uvolnovac.is_alive():
        _uvolnovac = threading.Thread(target=_hlidac, name="diktat-uvolneni", daemon=True)
        _uvolnovac.start()


def priprav(cache=None):
    def _beh():
        jmeno, zarizeni, presnost = _vyber_zarizeni()
        with _lock:
            try:
                _nacti_model(jmeno, zarizeni, presnost, cache)
                global _naposledy
                _naposledy = time.time()
            except Exception as e:
                _log(f"předehřátí selhalo: {e}")
        _naplanuj_uvolneni()
    threading.Thread(target=_beh, name="diktat-priprav", daemon=True).start()


LOG = None


CTENI_ZPEVU = (None, (20, 16), (12, 10))
STROP_ZPEVU_S = 240


def zpev(audio_bytes, pripona, ffmpeg, verse, cache=None, max_s=600):
    global _naposledy
    import numpy as np
    from asistent_pisen import neslysene
    t0 = time.time()
    with tempfile.TemporaryDirectory(prefix="diktat_") as d:
        src = os.path.join(d, "pisen" + (pripona or ".mp3"))
        with open(src, "wb") as f:
            f.write(audio_bytes)
        with wave.open(_na_wav(src, ffmpeg, max_s), "rb") as w:
            zvuk = np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(np.float32) / 32768.0
    jmeno, zarizeni, presnost = _vyber_zarizeni()
    texty, chybi, jazyk = [], list(verse), None
    with _lock:
        model = _nacti_model(jmeno, zarizeni, presnost, cache)
        for okno in CTENI_ZPEVU:
            if texty and (not chybi or time.time() - t0 > STROP_ZPEVU_S / 2):
                break
            useky = [zvuk] if okno is None else [zvuk[int(t * 16000):int((t + okno[0]) * 16000)]
                                                 for t in range(0, max(1, int(len(zvuk) / 16000) - 1), okno[1])]
            casti = []
            for u in useky:
                s, info = model.transcribe(u, language=jazyk, beam_size=5, condition_on_previous_text=False, temperature=0.0,
                                           vad_filter=okno is None)
                casti += [x.text.strip() for x in s]
                jazyk = jazyk or getattr(info, "language", None)
            texty.append(" ".join(casti))
            chybi = [v for v in chybi if v in neslysene([v], texty[-1])]
        _naposledy = time.time()
    _naplanuj_uvolneni()
    _log(f"zpěv: {len(texty)} čtení ({zarizeni}), neslyšených veršů {len(chybi)} z {len(verse)}, {time.time() - t0:.0f} s")
    return {"text": texty[0], "chybi": chybi, "cteni": len(texty)}


def _na_wav(vstup, ffmpeg, max_s=None):
    vystup = vstup + ".16k.wav"
    subprocess.run([ffmpeg, "-y", "-loglevel", "error", "-i", vstup, "-ac", "1", "-ar", "16000", "-t", str(max_s or MAX_SEKUND), vystup],
                   check=True, timeout=120, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    return vystup


MIN_RMS = 0.002
MIN_SPICKA = 0.03

_HALUCINACE_FRAZE = re.compile(
    r"welcome to my channel|subscribe to (my|the) channel|bell icon|thanks? (you )?for watching|"
    r"see you in the next video|odebírejte|děkuji za pozornost|titulky vytvořil|zvonečk",
    re.IGNORECASE,
)


def _hlasitost(wav):
    try:
        import array, math, wave
        with wave.open(wav, "rb") as w:
            data = array.array("h", w.readframes(w.getnframes()))
        if not data:
            return 0.0, 0.0
        return math.sqrt(sum(x * x for x in data) / len(data)) / 32768.0, max(abs(x) for x in data) / 32768.0
    except Exception:
        return 1.0, 1.0


def _halucinace(text, rms):
    try:
        import sys
        app = os.environ.get("POCKETCOMFY_HIGGS_APP")
        if not app and os.environ.get("POCKETCOMFY_HIGGS_ROOT"):
            app = os.path.join(os.environ["POCKETCOMFY_HIGGS_ROOT"], "app")
        if not app:
            app = getattr(sys.modules.get("__main__"), "APP", None) or getattr(sys.modules.get("higgs_launcher"), "APP", None)
        if not app:
            return False
        if app not in sys.path:
            sys.path.insert(0, app)
        from asr import is_hallucination
        return bool(is_hallucination(text, rms))
    except Exception:
        return False


def prepis(audio_bytes, pripona, ffmpeg, jazyk="auto", jmena=(), cache=None, max_s=None):
    global _naposledy
    t0 = time.time()
    with tempfile.TemporaryDirectory(prefix="diktat_") as d:
        src = os.path.join(d, "nahravka" + (pripona or ".m4a"))
        with open(src, "wb") as f:
            f.write(audio_bytes)
        wav = _na_wav(src, ffmpeg, max_s)
        rms, spicka = _hlasitost(wav)
        if rms < MIN_RMS and spicka < MIN_SPICKA:
            _log(f"ticho (rms {rms:.4f}, špička {spicka:.3f}) — přepis přeskočen")
            return {"text": "", "jazyk": None, "pravdepodobnost": 0.0, "sekundy": 0.0, "model": "", "zarizeni": "",
                    "trvani_s": round(time.time() - t0, 2), "jmena": list(jmena), "ticho": True}
        jmeno, zarizeni, presnost = _vyber_zarizeni()
        with _lock:
            try:
                model = _nacti_model(jmeno, zarizeni, presnost, cache)
            except Exception as e:
                if zarizeni == "cuda":
                    _log(f"GPU model selhal ({e}), zkouším CPU")
                    jmeno, zarizeni, presnost = MODEL_CPU, "cpu", "int8"
                    model = _nacti_model(jmeno, zarizeni, presnost, cache)
                else:
                    raise
            hot = " ".join(j for j in jmena if j)
            segments, info = model.transcribe(
                wav,
                language=None if jazyk in ("", "auto") else jazyk,
                beam_size=5,
                condition_on_previous_text=False,
                vad_filter=False,
                hotwords=hot or None,
                temperature=0.0,
            )
            casti = [s for s in segments]
            _naposledy = time.time()
        _naplanuj_uvolneni()
        dobre = []
        for s in casti:
            if s.no_speech_prob > 0.6 and s.avg_logprob < -1.0:
                _log(f"úsek bez řeči zahozen: {s.text.strip()[:60]!r}")
                continue
            if s.compression_ratio > 2.4:
                _log(f"opakující se úsek zahozen: {s.text.strip()[:60]!r}")
                continue
            dobre.append(s)
        text = " ".join(s.text.strip() for s in dobre).strip()
        if text and (_halucinace(text, rms) or _HALUCINACE_FRAZE.search(text)):
            _log(f"halucinace zahozena: {text[:60]!r}")
            text = ""
        return {
            "text": text,
            "jazyk": getattr(info, "language", None),
            "pravdepodobnost": round(float(getattr(info, "language_probability", 0) or 0), 3),
            "sekundy": round(float(getattr(info, "duration", 0) or 0), 2),
            "model": jmeno, "zarizeni": zarizeni,
            "trvani_s": round(time.time() - t0, 2),
            "jmena": list(jmena),
        }
