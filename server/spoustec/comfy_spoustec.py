"""Zapínání a vypínání ComfyUI z aplikace (port 8190).

GET  /status  -> {"comfyui": "running|starting|stopped", "pid": N}
POST /start   -> spustí ComfyUI, když neběží (?dry=1 jen ohlásí záměr)
POST /stop    -> ukončí jen ComfyUI, které tahle služba sama spustila; když ve frontě něco běží, jen s ?force=1

Cesty bere z config.json spouštěče: comfyui_dir (složka s main.py), python (Python ComfyUI),
comfyui_parametry (další parametry ComfyUI, seznam). Poslouchá jen na 127.0.0.1.
"""
import json
import os
import socket
import subprocess
import sys
import threading
import time
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import zabezpeceni

PORT = int(os.environ.get("POCKETCOMFY_COMFY_LAUNCHER_PORT") or 8190)

_cfg = zabezpeceni.nacti_config()
COMFY_DIR = _cfg.get("comfyui_dir") or ""
PYTHON = _cfg.get("comfyui_python") or _cfg.get("python") or sys.executable
_url = (_cfg.get("comfyui_url") or "http://127.0.0.1:8188").rstrip("/")
COMFY_PORT = int(_url.rsplit(":", 1)[-1]) if _url.rsplit(":", 1)[-1].isdigit() else 8188
PARAMETRY = [str(p) for p in (_cfg.get("comfyui_parametry") or []) if isinstance(p, str) and p.strip()]
HOSTY = zabezpeceni.PovoleneHosty(_cfg.get("povolene_hosty") or ())

_lock = threading.Lock()
_child = None
_started_at = 0.0
LOG = print


def _odpovida(cesta, timeout=3):
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{COMFY_PORT}{cesta}", timeout=timeout) as r:
            return r.status == 200, r.read()
    except Exception:
        return False, b""


def comfy_responds():
    return _odpovida("/system_stats")[0]


def port_obsazeny():
    for host in ("0.0.0.0", "127.0.0.1"):
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            try:
                s.bind((host, COMFY_PORT))
            finally:
                s.close()
        except OSError:
            return True
    return False


def child_alive():
    return _child is not None and _child.poll() is None


def fronta_bezi():
    ok, telo = _odpovida("/queue")
    if not ok:
        return False
    try:
        d = json.loads(telo.decode("utf-8"))
        return bool(d.get("queue_running")) or bool(d.get("queue_pending"))
    except Exception:
        return False


def state():
    if comfy_responds():
        return "running"
    if child_alive():
        return "starting"
    return "stopped"


def start_comfy():
    global _child, _started_at
    with _lock:
        if comfy_responds():
            return True, "ComfyUI uz bezi"
        if child_alive():
            return True, "ComfyUI se prave spousti"
        if port_obsazeny():
            return True, "Na portu ComfyUI uz neco bezi - druhou instanci nespoustim"
        if not COMFY_DIR or not os.path.isfile(os.path.join(COMFY_DIR, "main.py")):
            return False, "V config.json chybi comfyui_dir (slozka s main.py)"
        log_dir = os.path.join(os.path.dirname(os.path.abspath(__file__)), "logy")
        os.makedirs(log_dir, exist_ok=True)
        out = open(os.path.join(log_dir, time.strftime("comfyui_%Y%m%d_%H%M%S.log")), "w", encoding="utf-8", errors="replace")
        env = os.environ.copy()
        env["PYTHONUNBUFFERED"] = "1"
        env["PYTHONIOENCODING"] = "utf-8"
        flags = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
        _child = subprocess.Popen(
            [PYTHON, "main.py", "--listen", "0.0.0.0", "--port", str(COMFY_PORT)] + PARAMETRY,
            cwd=COMFY_DIR, env=env, stdout=out, stderr=subprocess.STDOUT, creationflags=flags,
        )
        _started_at = time.time()
        LOG(f"ComfyUI spusteno na zadost, PID {_child.pid}")
        return True, f"ComfyUI se spousti (PID {_child.pid})"


def stop_comfy(force=False):
    global _child
    with _lock:
        if not child_alive():
            return False, "ComfyUI jsem nespoustel ja - neukoncuji ho"
        if not force and fronta_bezi():
            return False, "Ve fronte ComfyUI neco bezi - neukoncuji ho"
        pid = _child.pid
        _child.terminate()
        try:
            _child.wait(timeout=20)
        except subprocess.TimeoutExpired:
            _child.kill()
        _child = None
        LOG(f"ComfyUI PID {pid} ukonceno na zadost")
        return True, f"ComfyUI (PID {pid}) ukonceno, grafika volna"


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
        d = {"comfyui": st, "pid": _child.pid if child_alive() else 0,
             "since": int(time.time() - _started_at) if _started_at and st != "stopped" else 0}
        d.update(extra)
        return d

    def _povoleno(self):
        ok, duvod = zabezpeceni.zkontroluj(self.command, self.path.split("?")[0], self.headers, HOSTY, cesty_multipart=())
        if not ok:
            self.close_connection = True
            self._send({"error": duvod}, 403)
        return ok

    def do_GET(self):
        if not self._povoleno():
            return
        if self.path.split("?")[0] in ("/status", "/"):
            self._send(self._info())
        else:
            self._send({"error": "neznamy endpoint"}, 404)

    def do_POST(self):
        if not self._povoleno():
            return
        cesta, _, dotaz = self.path.partition("?")
        if cesta == "/start":
            if "dry=1" in dotaz:
                self._send(self._info(dry=True, would_start=state() == "stopped"))
                return
            ok, msg = start_comfy()
            self._send(self._info(ok=ok, message=msg))
        elif cesta == "/stop":
            ok, msg = stop_comfy(force="force=1" in dotaz)
            self._send(self._info(ok=ok, message=msg))
        else:
            self._send({"error": "neznamy endpoint"}, 404)

    def log_message(self, fmt, *args):
        pass


def spust_na_pozadi(log=print):
    global LOG
    LOG = log
    HOSTY.spust_obnovu()
    srv = ThreadingHTTPServer(("127.0.0.1", PORT), Handler)
    threading.Thread(target=srv.serve_forever, daemon=True, name="comfy-spoustec").start()
    LOG(f"Spoustec ComfyUI posloucha na 127.0.0.1:{PORT}")
    return srv
