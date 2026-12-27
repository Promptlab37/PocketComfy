import hashlib
import json
import os
import re
import shutil
import subprocess
import threading

VOICES_DIR = ""
SAMPLE_CACHE_DIR = ""
SAMPLE_VETA_DIR = ""
FFMPEG_FALLBACK = ""
SAMPLE_BITRATE = "80k"
VOICES_API = 1
VOICE_FIELDS = ("id", "name", "language", "is_preset", "duration_s",
                "description", "kategorie", "created", "obsazeni")
_ID_RE = re.compile(r"^[A-Za-z0-9_.-]{1,80}$")
_sample_lock = threading.Lock()
LOG = None


def log(msg):
    if LOG is not None:
        LOG(msg)


def nastav(root, ffmpeg="", log_funkce=None):
    global VOICES_DIR, SAMPLE_CACHE_DIR, SAMPLE_VETA_DIR, FFMPEG_FALLBACK, LOG
    VOICES_DIR = os.path.join(root, "voices") if root else ""
    SAMPLE_CACHE_DIR = os.path.join(root, "ukazky_cache") if root else ""
    SAMPLE_VETA_DIR = os.path.join(root, "ukazky_vety") if root else ""
    FFMPEG_FALLBACK = ffmpeg or ""
    LOG = log_funkce



def valid_voice_id(voice_id):
    return (isinstance(voice_id, str) and bool(_ID_RE.match(voice_id))
            and ".." not in voice_id and voice_id != ".")


def _voice_dir(voice_id, voices_dir=None):
    voices_dir = voices_dir or VOICES_DIR
    if not voices_dir or not valid_voice_id(voice_id):
        return None
    root = os.path.realpath(voices_dir)
    d = os.path.realpath(os.path.join(root, voice_id))
    if os.path.normcase(os.path.dirname(d)) != os.path.normcase(root):
        return None
    return d


def audio_ver(audio_path):
    try:
        st = os.stat(audio_path)
    except OSError:
        return ""
    return f"{st.st_mtime_ns:x}-{st.st_size:x}"


def _veta_path(voice_id, ver, veta_dir=None):
    veta_dir = veta_dir or SAMPLE_VETA_DIR
    if not ver or not valid_voice_id(voice_id):
        return None
    p = os.path.join(veta_dir, f"{voice_id}.mp3")
    idx = os.path.join(veta_dir, "index.json")
    if not os.path.isfile(p) or not os.path.isfile(idx):
        return None
    try:
        with open(idx, encoding="utf-8") as f:
            data = json.load(f)
        if (data.get(voice_id) or {}).get("ver") == ver:
            return p
    except Exception:
        pass
    return None


def list_voices(voices_dir=None, veta_dir=None):
    voices_dir = voices_dir or VOICES_DIR
    out = []
    h = hashlib.sha1()
    try:
        entries = sorted(os.listdir(voices_dir))
    except OSError:
        entries = []
    for name in entries:
        d = os.path.join(voices_dir, name)
        meta_path = os.path.join(d, "meta.json")
        if not os.path.isdir(d) or not os.path.isfile(meta_path):
            continue
        try:
            with open(meta_path, encoding="utf-8") as f:
                meta = json.load(f)
            if not isinstance(meta, dict):
                raise ValueError("meta.json neni objekt")
        except Exception as exc:
            log(f"Vadny meta.json {meta_path}: {exc}")
            continue
        v = {k: meta[k] for k in VOICE_FIELDS if k in meta}
        v.setdefault("id", name)
        ver = audio_ver(os.path.join(d, "audio.wav"))
        v["ver"] = ver
        v["sample_kind"] = "veta" if _veta_path(str(v["id"]), ver, veta_dir) else "reference"
        try:
            meta_m = os.stat(meta_path).st_mtime_ns
        except OSError:
            meta_m = 0
        h.update(f"{name}|{ver}|{meta_m}|{v['sample_kind']}\n".encode("utf-8"))
        out.append(v)
    out.sort(key=lambda v: (not v.get("is_preset", False), -(v.get("created") or 0)))
    return out, h.hexdigest()[:16]


def find_ffmpeg():
    ff = shutil.which("ffmpeg")
    if ff:
        return ff
    if FFMPEG_FALLBACK and os.path.isfile(FFMPEG_FALLBACK):
        return FFMPEG_FALLBACK
    try:
        import imageio_ffmpeg
        ff = imageio_ffmpeg.get_ffmpeg_exe()
        return ff if ff and os.path.isfile(ff) else None
    except Exception:
        return None


def _transcode_mp3(wav, dst, ffmpeg):
    tmp = dst + ".tmp.mp3"
    try:
        r = subprocess.run(
            [ffmpeg, "-y", "-v", "error", "-i", wav, "-ac", "1",
             "-c:a", "libmp3lame", "-b:a", SAMPLE_BITRATE, tmp],
            stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, timeout=60,
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        if r.returncode != 0 or not os.path.isfile(tmp) or os.path.getsize(tmp) == 0:
            log(f"ffmpeg selhal pro {wav}: {r.stderr.decode('utf-8', 'replace')[:300]}")
            return False
        os.replace(tmp, dst)
        return True
    except Exception as exc:
        log(f"ffmpeg vyjimka pro {wav}: {exc}")
        return False
    finally:
        try:
            if os.path.exists(tmp):
                os.remove(tmp)
        except OSError:
            pass


def _drop_old_samples(cache_dir, voice_id, keep):
    pat = re.compile(re.escape(voice_id) + r"\.[0-9a-f]+-[0-9a-f]+\.mp3$")
    try:
        names = os.listdir(cache_dir)
    except OSError:
        return
    for n in names:
        p = os.path.join(cache_dir, n)
        if pat.match(n) and os.path.normcase(p) != os.path.normcase(keep):
            try:
                os.remove(p)
            except OSError:
                pass


def voice_sample(voice_id, voices_dir=None, cache_dir=None, veta_dir=None, ffmpeg="auto"):
    cache_dir = cache_dir or SAMPLE_CACHE_DIR
    d = _voice_dir(voice_id, voices_dir)
    if d is None:
        return None
    wav = os.path.join(d, "audio.wav")
    if not os.path.isfile(wav) or not os.path.isfile(os.path.join(d, "meta.json")):
        return None
    ver = audio_ver(wav)
    veta = _veta_path(voice_id, ver, veta_dir)
    if veta:
        return veta, "audio/mpeg", ver
    cached = os.path.join(cache_dir, f"{voice_id}.{ver}.mp3")
    if os.path.isfile(cached):
        return cached, "audio/mpeg", ver
    ff = find_ffmpeg() if ffmpeg == "auto" else ffmpeg
    if ff:
        with _sample_lock:
            if not os.path.isfile(cached):
                os.makedirs(cache_dir, exist_ok=True)
                if _transcode_mp3(wav, cached, ff):
                    _drop_old_samples(cache_dir, voice_id, keep=cached)
        if os.path.isfile(cached):
            return cached, "audio/mpeg", ver
    return wav, "audio/wav", ver

