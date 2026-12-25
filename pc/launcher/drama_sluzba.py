import ctypes, json, os, re, shutil, subprocess, threading, time, urllib.request, uuid
import galerie
import hlasky
import zabezpeceni
from hlasky import hl

_CFG = zabezpeceni.nacti_config()
_CFG_HIGGS = _CFG.get("higgs") if isinstance(_CFG.get("higgs"), dict) else {}

COMFY = os.environ.get("POCKETCOMFY_COMFY_URL") or _CFG.get("comfyui_url") or "http://127.0.0.1:8188"
COMFY_DIR = os.environ.get("POCKETCOMFY_COMFY_DIR") or _CFG.get("comfyui_dir") or ""
VOICES_DIR = os.path.join(os.environ.get("POCKETCOMFY_HIGGS_ROOT") or _CFG_HIGGS.get("root") or "", "voices")
MODEL = "drama3_w4a8experts_bf16.safetensors"
CODEC = "drama3_codec.safetensors"
EXPERT_CACHE_GB = 10.0
RAM_MIN_GB = 28.0
MAX_NOTE = 120
MAX_TEXT = 1200
JOB_TIMEOUT_S = 900
LOG = print
STOP_HIGGS = None
FFMPEG = None

_ID_RE = re.compile(r"^[A-Za-z0-9_.-]{1,80}$")
_jobs = {}
_jobs_lock = threading.Lock()
_fronta_lock = threading.Lock()
_nacteno = {"ano": False}


class _MEM(ctypes.Structure):
    _fields_ = [("dwLength", ctypes.c_ulong), ("dwMemoryLoad", ctypes.c_ulong), ("ullTotalPhys", ctypes.c_ulonglong),
                ("ullAvailPhys", ctypes.c_ulonglong), ("ullTotalPageFile", ctypes.c_ulonglong),
                ("ullAvailPageFile", ctypes.c_ulonglong), ("ullTotalVirtual", ctypes.c_ulonglong),
                ("ullAvailVirtual", ctypes.c_ulonglong), ("ullAvailExtendedVirtual", ctypes.c_ulonglong)]


def volna_ram_gb():
    m = _MEM(); m.dwLength = ctypes.sizeof(_MEM)
    ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(m))
    return round(m.ullAvailPhys / 2 ** 30, 1)


def _comfy(path, data=None, timeout=20):
    req = urllib.request.Request(COMFY + path, data=None if data is None else json.dumps(data).encode("utf-8"),
                                 headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        raw = r.read()
    return json.loads(raw.decode("utf-8")) if raw else {}


def stav():
    out = {"comfy": False, "uzly": False, "vahy": False, "ram_gb": volna_ram_gb(), "ram_min_gb": RAM_MIN_GB,
           "nacteno": _nacteno["ano"]}
    try:
        info = _comfy("/object_info/Drama3Loader", timeout=8).get("Drama3Loader")
        out["comfy"] = True
        if info:
            out["uzly"] = True
            volby = info["input"]["required"]["model_name"]
            seznam = volby[1].get("options", []) if len(volby) > 1 and isinstance(volby[1], dict) else volby[0]
            out["vahy"] = MODEL in seznam
    except Exception:
        pass
    return out


def text_repliky(text, smer):
    text = re.sub(r"\s+", " ", (text or "")).strip()[:MAX_TEXT]
    smer = re.sub(r"[\[\]<>|\r\n]", " ", smer or "")
    smer = re.sub(r"\s+", " ", smer).strip()[:MAX_NOTE]
    if not smer:
        return "<|speaker:1|> " + text
    vety = [v for v in re.split(r"(?<=[.!?…])\s+", text) if v]
    return "<|speaker:1|> Direction: " + smer + "\nLine: " + " ".join(f"[{smer}] {v}" for v in vety)


def _slozky():
    argv, cesty = [], {}
    if galerie.comfy_mistni(_CFG):
        try:
            argv = (_comfy("/system_stats", timeout=5).get("system") or {}).get("argv") or []
            cesty = _comfy("/internal/folder_paths", timeout=5)
        except Exception as e:
            LOG(f"drama: složky ComfyUI podle configu ({e!r})")
    vstupy = _CFG.get("vstupy_dir") or galerie.slozka_vstupu(argv, cesty)
    if not vstupy and COMFY_DIR and not galerie.vlastni_vstupy(argv):
        vstupy = os.path.join(COMFY_DIR, "input")
    if not vstupy and galerie.vlastni_vstupy(argv):
        raise hlasky.Chyba("vstupy_neznam")
    vystupy = galerie.slozka_vystupu(argv, cesty) or (os.path.join(COMFY_DIR, "output") if COMFY_DIR else None)
    if not vstupy or not vystupy or not os.path.isdir(os.path.dirname(os.path.normpath(vstupy))):
        raise hlasky.Chyba("drama_comfy")
    return vstupy, vystupy


def _hlas(voice_id):
    d = os.path.realpath(os.path.join(VOICES_DIR, voice_id))
    if not _ID_RE.match(voice_id or "") or ".." in voice_id or not d.startswith(os.path.realpath(VOICES_DIR)):
        raise hlasky.Chyba("hlas_neni")
    audio, meta = os.path.join(d, "audio.wav"), os.path.join(d, "meta.json")
    if not (os.path.isfile(audio) and os.path.isfile(meta)):
        raise hlasky.Chyba("hlas_neni")
    try:
        with open(meta, encoding="utf-8-sig") as f:
            prepis = str((json.load(f) or {}).get("reference_text") or "").strip()
    except (ValueError, OSError, AttributeError) as e:
        LOG(f"drama: hlas {voice_id} má vadný popis ({e!r})")
        raise hlasky.Chyba("hlas_neni") from None
    if not prepis:
        raise hlasky.Chyba("drama_prepis")
    return audio, prepis


def _reference(voice_id, vstupy):
    audio, prepis = _hlas(voice_id)
    ver = str(int(os.path.getmtime(audio)))
    cil_dir = os.path.join(vstupy, "drama3_hlasy")
    os.makedirs(cil_dir, exist_ok=True)
    jmeno = f"{voice_id}_{ver}.wav"
    if not os.path.isfile(os.path.join(cil_dir, jmeno)):
        shutil.copyfile(audio, os.path.join(cil_dir, jmeno))
    return f"drama3_hlasy/{jmeno}", prepis


def graf(ref, prepis, text, seed, prefix):
    return {
        "1": {"class_type": "Drama3Loader", "inputs": {"model_name": MODEL, "experts": "in RAM", "expert_cache_gb": EXPERT_CACHE_GB,
                                                       "second_gpu": "none", "split_layer": 0, "pin_experts": True}},
        "2": {"class_type": "Drama3CodecLoader", "inputs": {"codec_name": CODEC}},
        "3": {"class_type": "Drama3LoadReferenceAudio", "inputs": {"audio": ref, "trim": True, "length": "20 s"}},
        "4": {"class_type": "Drama3EncodeVoice", "inputs": {"codec": ["2", 0], "audio": ["3", 0], "transcript": prepis}},
        "5": {"class_type": "Drama3Generate", "inputs": {"model": ["1", 0], "text": text, "voices.voice1": ["4", 0], "seed": seed,
                                                         "temperature": 1.0, "top_p": 0.9, "top_k": 0, "max_frames": 0,
                                                         "split_long_text": True, "speakers": "one take per line",
                                                         "voice_guidance": 0.0}},
        "6": {"class_type": "Drama3Decode", "inputs": {"codec": ["2", 0], "codes": ["5", 0], "shorten_long_pauses": True}},
        "7": {"class_type": "SaveAudio", "inputs": {"audio": ["6", 0], "filename_prefix": prefix}},
    }


def _beh(job):
    try:
        with _fronta_lock:
            job["status"] = "running"
            if STOP_HIGGS:
                try:
                    STOP_HIGGS()
                except Exception as e:
                    LOG(f"drama: stop Higgs selhal {e!r}")
            ram = volna_ram_gb()
            if not _nacteno["ano"] and ram < RAM_MIN_GB:
                raise hlasky.Chyba("drama_ram", ma=round(ram), chce=round(RAM_MIN_GB))
            vstupy, vystupy = _slozky()
            ref, prepis = _reference(job["voice_id"], vstupy)
            text = text_repliky(job["text"], job["smer"])
            job["poslany_text"] = text
            _nacteno["ano"] = True
            pid = _comfy("/prompt", {"prompt": graf(ref, prepis, text, job["seed"], f"drama3_app/{job['id']}")})["prompt_id"]
            t0 = time.time()
            while True:
                if job.get("zrusit"):
                    try:
                        _comfy("/queue", {"delete": [pid]})
                    except Exception:
                        pass
                    raise hlasky.Chyba("drama_zruseno")
                h = _comfy("/history/" + pid).get(pid)
                if h:
                    st = h.get("status", {})
                    if st.get("status_str") != "success":
                        chyba = next((m[1].get("exception_message", "") for m in st.get("messages", []) if m[0] == "execution_error"), "")
                        duvod = (chyba.strip().splitlines() or [""])[0][:300]
                        LOG(f"drama: ComfyUI úlohu {job['id']} nedokončilo: {duvod}")
                        raise hlasky.Chyba("drama_selhala")
                    a = next(x for o in h["outputs"].values() for x in o.get("audio", []) if x.get("type") == "output")
                    src = os.path.join(vystupy, a.get("subfolder", ""), a["filename"])
                    break
                if time.time() - t0 > JOB_TIMEOUT_S:
                    raise hlasky.Chyba("drama_pomala")
                time.sleep(1.0)
            wav = src.rsplit(".", 1)[0] + ".wav"
            subprocess.run([FFMPEG or "ffmpeg", "-v", "error", "-y", "-i", src, "-ac", "1", "-ar", "44100", "-c:a", "pcm_s16le", wav],
                           check=True, timeout=120, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
            job.update(status="completed", soubor=wav, trvani_s=round(time.time() - t0, 1))
            LOG(f"drama: hotovo {job['id']} za {job['trvani_s']} s ({job['voice_id']})")
    except Exception as e:
        if isinstance(e, hlasky.Chyba):
            text = e.text
        elif isinstance(e, urllib.error.URLError) and not isinstance(e, urllib.error.HTTPError):
            text = hl("comfy_neodpovida")
        elif isinstance(e, FileNotFoundError) and os.path.basename(str(e.filename or "ffmpeg")).startswith("ffmpeg"):
            text = hl("drama_ffmpeg")
        else:
            text = hl("drama_selhala")
        job.update(status="failed", error=str(text), error_en=text.en)
        LOG(f"drama: chyba {job['id']}: {e!r}")


def zaloz(payload):
    if not isinstance(payload, dict):
        raise hlasky.Chyba("json")
    voice_id = str(payload.get("voice_id") or "")
    text = str(payload.get("text") or "").strip()
    if not text:
        raise hlasky.Chyba("drama_prazdna")
    _hlas(voice_id)
    seed = payload.get("seed")
    seed = int(seed) if isinstance(seed, (int, float)) and seed >= 0 else int.from_bytes(os.urandom(4), "little")
    job = {"id": uuid.uuid4().hex[:16], "voice_id": voice_id, "text": text, "smer": str(payload.get("smer") or ""),
           "seed": seed, "status": "queued", "vytvoreno": time.time()}
    with _jobs_lock:
        for k in [k for k, j in _jobs.items() if time.time() - j["vytvoreno"] > 6 * 3600]:
            _jobs.pop(k, None)
        _jobs[job["id"]] = job
    threading.Thread(target=_beh, args=(job,), daemon=True).start()
    return job


def uloha(job_id):
    with _jobs_lock:
        j = _jobs.get(job_id)
    if not j:
        return None
    return {k: j.get(k) for k in ("id", "status", "error", "error_en", "seed", "trvani_s", "poslany_text")}


def soubor(job_id):
    with _jobs_lock:
        j = _jobs.get(job_id)
    return j.get("soubor") if j and j.get("status") == "completed" else None


def zrus(job_id):
    with _jobs_lock:
        j = _jobs.get(job_id)
    if j:
        j["zrusit"] = True
    return bool(j)


def uvolni():
    with _fronta_lock:
        _comfy("/free", {"unload_models": True, "free_memory": True})
        _nacteno["ano"] = False
    return {"ok": True, "ram_gb": volna_ram_gb()}
