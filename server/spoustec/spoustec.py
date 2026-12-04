
import hashlib
import json
import os
import re
import shutil
import subprocess
import threading
import time
import urllib.parse
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import sys

import drama_sluzba as drama
import zabezpeceni

MAX_TELO = 40 * 1024 * 1024
MAX_TELO_DIKTATU = 8 * 1024 * 1024
MAX_TELO_OPRAVY = 32 * 1024
BLOK_SOUBORU = 256 * 1024




_CFG = zabezpeceni.nacti_config()
_CFG_HIGGS = _CFG.get("higgs") if isinstance(_CFG.get("higgs"), dict) else {}
ROOT = (os.environ.get("POCKETCOMFY_HIGGS_ROOT") or _CFG_HIGGS.get("root")
        or os.path.join(os.path.dirname(_CFG.get("comfyui_dir") or os.path.dirname(os.path.abspath(__file__))), "higgs"))
APP = os.environ.get("POCKETCOMFY_HIGGS_APP") or _CFG_HIGGS.get("app_dir") or os.path.join(ROOT, "app")
PYTHON = os.environ.get("POCKETCOMFY_HIGGS_PYTHON") or _CFG_HIGGS.get("python") or _CFG.get("python") or sys.executable
HOSTY = zabezpeceni.PovoleneHosty(_CFG.get("povolene_hosty") or ())
_odmitnuti = {}
PORT = int(os.environ.get("POCKETCOMFY_HIGGS_PORT") or 8191)
HIGGS_PORT = int(os.environ.get("POCKETCOMFY_HIGGS_STUDIO_PORT") or 7860)
HEALTH = f"http://127.0.0.1:{HIGGS_PORT}/api/status"
LOG_DIR = os.path.join(ROOT, "logs_launcher")
VOICES_DIR = os.path.join(ROOT, "voices")


SAMPLE_CACHE_DIR = os.path.join(ROOT, "ukazky_cache")



SAMPLE_VETA_DIR = os.path.join(ROOT, "ukazky_vety")

FFMPEG_FALLBACK = os.environ.get("POCKETCOMFY_FFMPEG") or _CFG.get("ffmpeg") or ""
SAMPLE_BITRATE = "80k"
VOICES_API = 1


VOICE_FIELDS = ("id", "name", "language", "is_preset", "duration_s",
                "description", "kategorie", "created", "obsazeni")
_ID_RE = re.compile(r"^[A-Za-z0-9_.-]{1,80}$")
_sample_lock = threading.Lock()

_lock = threading.Lock()
_child = None
_started_at = 0.0


def log(msg):
    os.makedirs(LOG_DIR, exist_ok=True)
    line = f"[{time.strftime('%Y-%m-%d %H:%M:%S')}] {msg}\n"
    with open(os.path.join(LOG_DIR, "launcher.log"), "a", encoding="utf-8") as f:
        f.write(line)


def higgs_status(timeout=3):
    try:
        with urllib.request.urlopen(HEALTH, timeout=timeout) as r:
            if r.status != 200:
                return False, False
            data = json.loads(r.read().decode("utf-8"))
            return True, bool(data.get("engine_loaded"))
    except Exception:
        return False, False


def child_alive():
    return _child is not None and _child.poll() is None


def state():
    responds, loaded = higgs_status()
    if loaded:
        return "running"
    if responds or child_alive():
        return "starting"
    return "stopped"


def start_higgs():
    global _child, _started_at
    with _lock:
        responds, loaded = higgs_status()
        if loaded:
            return True, "Higgs uz bezi"
        if responds or child_alive():
            return True, "Higgs se prave spousti"

        env = os.environ.copy()
        env["PYTHONUTF8"] = "1"
        env["PYTHONIOENCODING"] = "utf-8"
        env["PYTHONUNBUFFERED"] = "1"



        env["HIGGS_QUANTIZE"] = "int8"


        env["HIGGS_NO_PHONE"] = "1"

        os.makedirs(LOG_DIR, exist_ok=True)
        stamp = time.strftime("%Y%m%d_%H%M%S")
        out = open(os.path.join(LOG_DIR, f"higgs_{stamp}.log"), "w", encoding="utf-8", errors="replace")

        _child = subprocess.Popen(
            [PYTHON, "run.py", "--no-browser"],
            cwd=APP, env=env, stdout=out, stderr=subprocess.STDOUT,
            creationflags=subprocess.CREATE_NO_WINDOW,
        )
        _started_at = time.time()
        log(f"Higgs spusten na zadost, PID {_child.pid}")
        return True, f"Higgs se spousti (PID {_child.pid})"


def stop_higgs():
    global _child
    with _lock:
        if not child_alive():
            return False, "Nic jsem nespoustel - neni co ukoncovat"
        pid = _child.pid
        _child.terminate()
        try:
            _child.wait(timeout=25)
        except subprocess.TimeoutExpired:
            _child.kill()
        log(f"Higgs PID {pid} ukoncen na zadost")
        _child = None
        return True, f"Higgs (PID {pid}) ukoncen, grafika volna"






def valid_voice_id(voice_id):
    return (isinstance(voice_id, str) and bool(_ID_RE.match(voice_id))
            and ".." not in voice_id and voice_id != ".")


def _voice_dir(voice_id, voices_dir=None):
    voices_dir = voices_dir or VOICES_DIR
    if not valid_voice_id(voice_id):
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


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def _send(self, obj, code=200):
        body = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _info(self, **extra):
        st = state()
        data = {
            "higgs": st,
            "pid": _child.pid if child_alive() else 0,
            "since": int(time.time() - _started_at) if _started_at and st != "stopped" else 0,
            "mine": child_alive(),
            "voices_api": VOICES_API,
            "drama_api": 1,
            "chat_api": 1,
        }
        data.update(extra)
        return data

    def _send_file(self, path, ctype, ver):

        try:
            f = open(path, "rb")
        except OSError:
            self._send({"error": "ukazka neni k dispozici"}, 404)
            return
        with f:
            try:
                delka = os.fstat(f.fileno()).st_size
            except OSError:
                self._send({"error": "ukazka neni k dispozici"}, 404)
                return
            self.send_response(200)
            self.send_header("Content-Type", ctype)
            self.send_header("Content-Length", str(delka))
            self.send_header("X-Voice-Ver", ver)
            self.end_headers()
            zbyva = delka
            try:
                while zbyva > 0:
                    blok = f.read(min(BLOK_SOUBORU, zbyva))
                    if not blok:
                        break
                    self.wfile.write(blok)
                    zbyva -= len(blok)
            except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError):
                self.close_connection = True
                return
            if zbyva > 0:
                self.close_connection = True

    def _chat_proud(self, posli):
        self.close_connection = True
        self.send_response(200)
        self.send_header("Content-Type", "application/x-ndjson; charset=utf-8")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Connection", "close")
        self.end_headers()

        def zapis(radek):
            self.wfile.write((json.dumps(radek, ensure_ascii=False) + "\n").encode("utf-8"))
            self.wfile.flush()
        try:
            posli(zapis)
        except (BrokenPipeError, ConnectionResetError, ConnectionAbortedError, OSError):
            log("chat: appka se odpojila (odpověď běží dál)")

    def _delka_tela(self):
        try:
            delka = int(self.headers.get("Content-Length") or 0)
        except (TypeError, ValueError):
            return None
        return delka if delka >= 0 else None

    def _povoleno(self):
        ok, duvod = zabezpeceni.zkontroluj(self.command, self.path.split("?")[0], self.headers, HOSTY, cesty_multipart=())
        if ok:
            return True
        self.close_connection = True
        if time.time() - _odmitnuti.get(duvod, 0) > 60:
            _odmitnuti[duvod] = time.time()
            log(f"HTTP 403 {self.command} {self.path.split('?')[0][:80]} - {duvod} "
                f"(Host {(self.headers.get('Host') or '')[:80]!r}, Origin {(self.headers.get('Origin') or '')[:80]!r})")
        self._send({"error": duvod}, 403)
        return False

    def do_GET(self):
        if not self._povoleno():
            return
        path = self.path.split("?")[0]
        if path in ("/status", "/"):
            self._send(self._info())
        elif path == "/chat/stav":
            import chat
            self._send(chat.stav())
        elif path.startswith("/chat/uloha/"):

            import chat
            uid = path[len("/chat/uloha/"):]
            q = dict(p.split("=", 1) for p in (self.path.split("?")[1] if "?" in self.path else "").split("&") if "=" in p)
            try:
                od = int(q.get("od") or 0)
            except ValueError:
                od = 0
            if uid not in chat._ulohy:
                self._send({"error": "odpoved uz na pocitaci neni"}, 404)
                return
            self._chat_proud(lambda zapis: chat.cti_ulohu(uid, od, zapis))
        elif path == "/drama/stav":
            self._send(drama.stav())
        elif path.startswith("/drama/jobs/") and path.endswith("/audio"):
            cesta = drama.soubor(path[len("/drama/jobs/"):-len("/audio")])
            if cesta and os.path.isfile(cesta):
                self._send_file(cesta, "audio/wav", "0")
            else:
                self._send({"error": "nahravka neni hotova"}, 404)
        elif path.startswith("/drama/jobs/"):
            u = drama.uloha(path[len("/drama/jobs/"):])
            self._send(u if u else {"error": "neznama uloha"}, 200 if u else 404)
        elif path == "/voices":
            voices, rev = list_voices()
            self._send({"voices": voices, "rev": rev})
        elif path.startswith("/voices/") and path.endswith("/reference"):


            voice_id = path[len("/voices/"):-len("/reference")]
            d = _voice_dir(voice_id)
            wav = os.path.join(d, "audio.wav") if d else None
            if not wav or not os.path.isfile(wav) or not os.path.isfile(os.path.join(d, "meta.json")):
                self._send({"error": "neznamy hlas"}, 404)
            else:
                self._send_file(wav, "audio/wav", audio_ver(wav))
        elif path.startswith("/voices/") and path.endswith("/sample"):


            voice_id = path[len("/voices/"):-len("/sample")]
            res = voice_sample(voice_id)
            if res is None:
                self._send({"error": "neznamy hlas"}, 404)
            else:
                self._send_file(*res)
        else:
            self._send({"error": "neznamy endpoint"}, 404)

    def do_POST(self):
        if not self._povoleno():
            return
        path = self.path.split("?")[0]
        query = self.path.split("?")[1] if "?" in self.path else ""
        if path == "/start":
            if "dry=1" in query:
                self._send(self._info(dry=True, would_start=state() == "stopped"))
                return
            ok, msg = start_higgs()
            self._send(self._info(ok=ok, message=msg))
        elif path == "/drama/generate":
            delka = self._delka_tela()
            if delka is None or delka == 0 or delka > 64 * 1024:
                self._send({"error": "prilis velky nebo prazdny pozadavek"}, 413)
                return
            try:
                payload = json.loads(self.rfile.read(delka).decode("utf-8"))
                job = drama.zaloz(payload)
                self._send({"job_id": job["id"], "seed": job["seed"]})
            except (ValueError, UnicodeDecodeError) as e:
                self._send({"error": str(e)}, 400)
        elif path.startswith("/drama/jobs/") and path.endswith("/cancel"):
            self._send({"ok": drama.zrus(path[len("/drama/jobs/"):-len("/cancel")])})
        elif path == "/drama/uvolni":
            try:
                self._send(drama.uvolni())
            except Exception as e:
                self._send({"error": f"ComfyUI neodpovida: {e}"}, 502)
        elif path == "/stop":
            ok, msg = stop_higgs()
            self._send(self._info(ok=ok, message=msg))
        elif path == "/chat/stop":
            import chat
            chat.zastav("appka")
            self._send({"ok": True})
        elif path == "/chat/zprava":


            delka = self._delka_tela()
            if delka is None or delka <= 0 or delka > MAX_TELO_DIKTATU:
                self.close_connection = delka is None
                self._send({"error": "chybi nebo prilis velke telo"}, 400)
                return
            try:
                telo = json.loads(self.rfile.read(delka).decode("utf-8"))
                if not isinstance(telo, dict):
                    raise ValueError
            except Exception:
                self._send({"error": "telo neni JSON"}, 400)
                return
            import chat
            chat.LOG = log

            uid = chat.zaloz_ulohu(telo)
            self._chat_proud(lambda zapis: (zapis({"uloha": uid}), chat.cti_ulohu(uid, 0, zapis)))
        elif path == "/chat/priprav":
            delka = self._delka_tela()
            try:
                telo = json.loads(self.rfile.read(delka).decode("utf-8")) if delka else {}
            except Exception:
                telo = {}
            import chat
            chat.LOG = log
            chat.priprav(str((telo or {}).get("model") or "gemma"))
            self._send({"ok": True})
        elif path.startswith("/chat/uloha/") and path.endswith("/zrusit"):
            import chat
            chat.zrus_ulohu(path[len("/chat/uloha/"):-len("/zrusit")])
            self._send({"ok": True})
        else:
            self._send({"error": "neznamy endpoint"}, 404)

    def log_message(self, fmt, *args):
        pass

    def send_error(self, code, message=None, explain=None):


        log(f"HTTP {code} {getattr(self, 'command', '?')} {getattr(self, 'path', '?')} {message or ''} "
            f"(od {self.client_address[0] if self.client_address else '?'})")
        super().send_error(code, message, explain)


if __name__ == "__main__":
    log(f"=== PocketComfy spoustec (Higgs, Drama 3, Chat) startuje na 127.0.0.1:{PORT} ===")
    HOSTY.spust_obnovu()

    try:
        import chat
        chat.LOG = log
        chat.spust_hlidace()
    except Exception as e:
        log(f"chat hlidac se nespustil: {e!r}")
    drama.LOG = log
    drama.STOP_HIGGS = stop_higgs
    drama.FFMPEG = find_ffmpeg()
    try:
        import comfy_spoustec
        comfy_spoustec.spust_na_pozadi(log)
    except Exception as e:
        log(f"spoustec ComfyUI (8190) se nespustil: {e!r}")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
