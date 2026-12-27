
import argparse
import asyncio
import ctypes
import json
import os
import shutil
import socket
import subprocess
import sys
import threading
import time
import urllib.parse
from collections import deque

try:
    import aiohttp
    from aiohttp import web
except ImportError:
    sys.stderr.write("Chybí aiohttp — spouštěj pythonem z prostředí ComfyUI (<Root>\\env\\Scripts\\python.exe).\n")
    sys.exit(2)

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from stahovac import Stahovac, _hf_token as stahovac_hf
import galerie
import hlasky
from hlasky import hl
import kontrola_videa
import mcp_pocketcomfy
import sdilene
import koncepty
import lory_info
import spoustec_sluzby
import zabezpeceni

SERVER_VERZE = "0.19"
PORT_SERVER = 8197
PORT_COMFY = 8188
PORT_CORE = 8195
PORT_KOMPAT_COMFY = 8190
PORT_KOMPAT_HIGGS = 8191
PARAMETRY_COMFY = ["--vram-headroom", "3", "--disable-pinned-memory", "--disable-fast-disk",
                   "--preview-method", "latent2rgb", "--use-sage-attention"]
HLAVICKY_NEPOSILAT = {"host", "connection", "keep-alive", "proxy-authenticate", "proxy-authorization", "te",
                      "trailers", "transfer-encoding", "upgrade", "content-length", "origin",
                      "x-pocketcomfy-token"}
HLAVICKY_ODPOVEDI_NEPOSILAT = {"connection", "keep-alive", "transfer-encoding", "upgrade", "content-length"}
BLOK = 256 * 1024
MAX_TELO = 512 * 1024 * 1024
HOP_INTERVAL = 10
DOBEH_SPOJENI_S = 2.0
DOBEH_VLAKEN_S = 3.0
MAX_RESTARTU = 5


def ted():
    return time.strftime("%Y-%m-%d %H:%M:%S")


class Log:

    def __init__(self, soubor):
        self.soubor = soubor
        os.makedirs(os.path.dirname(soubor), exist_ok=True)

    def __call__(self, zprava):
        radek = f"[{ted()}] {zprava}"
        try:
            with open(self.soubor, "a", encoding="utf-8") as f:
                f.write(radek + "\n")
        except OSError:
            pass
        try:
            sys.stderr.write(radek + "\n")
            sys.stderr.flush()
        except (OSError, ValueError):
            pass



class _IO_COUNTERS(ctypes.Structure):
    _fields_ = [(n, ctypes.c_ulonglong) for n in ("ReadOperationCount", "WriteOperationCount", "OtherOperationCount",
                                                   "ReadTransferCount", "WriteTransferCount", "OtherTransferCount")]


class _JOBOBJECT_BASIC_LIMIT_INFORMATION(ctypes.Structure):
    _fields_ = [("PerProcessUserTimeLimit", ctypes.c_longlong), ("PerJobUserTimeLimit", ctypes.c_longlong),
                ("LimitFlags", ctypes.c_uint32), ("MinimumWorkingSetSize", ctypes.c_size_t),
                ("MaximumWorkingSetSize", ctypes.c_size_t), ("ActiveProcessLimit", ctypes.c_uint32),
                ("Affinity", ctypes.c_size_t), ("PriorityClass", ctypes.c_uint32), ("SchedulingClass", ctypes.c_uint32)]


class _JOBOBJECT_EXTENDED_LIMIT_INFORMATION(ctypes.Structure):
    _fields_ = [("BasicLimitInformation", _JOBOBJECT_BASIC_LIMIT_INFORMATION), ("IoInfo", _IO_COUNTERS),
                ("ProcessMemoryLimit", ctypes.c_size_t), ("JobMemoryLimit", ctypes.c_size_t),
                ("PeakProcessMemoryUsed", ctypes.c_size_t), ("PeakJobMemoryUsed", ctypes.c_size_t)]


class JobObjekt:

    def __init__(self, log):
        self.handle = None
        if os.name != "nt":
            return
        try:
            k32 = ctypes.windll.kernel32
            k32.CreateJobObjectW.restype = ctypes.c_void_p
            k32.CreateJobObjectW.argtypes = [ctypes.c_void_p, ctypes.c_wchar_p]
            k32.SetInformationJobObject.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_void_p, ctypes.c_uint32]
            k32.AssignProcessToJobObject.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
            h = k32.CreateJobObjectW(None, None)
            if not h:
                raise OSError("CreateJobObjectW selhalo")
            info = _JOBOBJECT_EXTENDED_LIMIT_INFORMATION()
            info.BasicLimitInformation.LimitFlags = 0x2000
            if not k32.SetInformationJobObject(h, 9, ctypes.byref(info), ctypes.sizeof(info)):
                raise OSError("SetInformationJobObject selhalo")
            self.handle = h
        except Exception as e:
            log(f"Job objekt nejde vytvořit ({e}); podprocesy bez automatického úklidu.")

    def prirad(self, proc, log):
        if not self.handle:
            return
        try:
            if not ctypes.windll.kernel32.AssignProcessToJobObject(self.handle, int(proc._handle)):
                raise OSError(ctypes.get_last_error() or ctypes.windll.kernel32.GetLastError())
        except Exception as e:
            log(f"PID {proc.pid} nejde přiřadit do Job objektu ({e}).")



def port_obsazen(port):
    for host in ("0.0.0.0", "127.0.0.1"):
        s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        try:
            s.bind((host, port))
        except OSError:
            return True
        finally:
            s.close()
    return False


class Sluzba:

    def __init__(self, nazev, prikaz, cwd, env, log_soubor, zdravi_url, port, autostart=True, obnovovat=True):
        self.nazev = nazev
        self.obnovovat = obnovovat
        self.prikaz = prikaz
        self.cwd = cwd
        self.env = env
        self.log_soubor = log_soubor
        self.zdravi_url = zdravi_url
        self.port = port
        self.autostart = autostart
        self.proc = None
        self.od = 0.0
        self.chteno = False
        self.restarty = deque()
        self.pauza_do = 0.0
        self.posledni_kod = None
        self.posledni_chyba = ""
        self.zije = False
        self.zije_od = 0.0
        self._log_f = None

    def bezi(self):
        return self.proc is not None and self.proc.poll() is None

    def start(self, log):
        if self.bezi():
            return True, f"{self.nazev} už běží (PID {self.proc.pid})"
        if self.port and port_obsazen(self.port):
            self.posledni_chyba = f"port {self.port} je obsazený — druhou instanci nespouštím"
            log(f"{self.nazev}: {self.posledni_chyba}")
            return False, self.posledni_chyba
        try:
            os.makedirs(os.path.dirname(self.log_soubor), exist_ok=True)
            if os.path.exists(self.log_soubor):
                prev = self.log_soubor[:-4] + ".prev.log" if self.log_soubor.endswith(".log") else self.log_soubor + ".prev"
                try:
                    os.replace(self.log_soubor, prev)
                except OSError:
                    pass
            self._log_f = open(self.log_soubor, "w", encoding="utf-8", errors="replace")
            flags = subprocess.CREATE_NO_WINDOW | subprocess.CREATE_NEW_PROCESS_GROUP if os.name == "nt" else 0
            self.proc = subprocess.Popen(self.prikaz, cwd=self.cwd, env=self.env, stdout=self._log_f,
                                         stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, creationflags=flags)
        except OSError as e:
            self.posledni_chyba = str(e)
            log(f"{self.nazev}: start selhal: {e}")
            return False, f"start selhal: {e}"
        self.od = time.time()
        self.chteno = True
        self.posledni_chyba = ""
        log(f"{self.nazev}: spuštěno, PID {self.proc.pid}: {' '.join(self.prikaz)}")
        return True, f"{self.nazev} se spouští (PID {self.proc.pid})"

    def stop(self, log):
        self.chteno = False
        if not self.bezi():
            self._uklid()
            return False, f"{self.nazev} neběží (nic jsem nespouštěl)"
        pid = self.proc.pid
        self.proc.terminate()
        try:
            self.proc.wait(timeout=20)
        except subprocess.TimeoutExpired:
            self.proc.kill()
            self.proc.wait(timeout=10)
        self._uklid()
        log(f"{self.nazev}: PID {pid} ukončen")
        return True, f"{self.nazev} (PID {pid}) ukončen"

    def _uklid(self):
        if self._log_f:
            try:
                self._log_f.close()
            except OSError:
                pass
            self._log_f = None
        if self.proc is not None and self.proc.poll() is not None:
            self.posledni_kod = self.proc.returncode
        self.zije = False

    def hlidej(self, log):
        if not self.chteno or self.bezi():
            return
        self._uklid()
        if not self.obnovovat:
            self.chteno = False
            log(f"{self.nazev}: skončilo s kódem {self.posledni_kod} (znovu se spustí až na vyžádání)")
            return
        if time.time() < self.pauza_do:
            return
        teď = time.time()
        while self.restarty and teď - self.restarty[0] > 600:
            self.restarty.popleft()
        if len(self.restarty) >= MAX_RESTARTU:
            self.pauza_do = teď + 300
            self.restarty.clear()
            self.posledni_chyba = f"opakovaně padá (kód {self.posledni_kod}), čekám 5 minut — viz log"
            log(f"{self.nazev}: {self.posledni_chyba}")
            return
        self.restarty.append(teď)
        log(f"{self.nazev}: skončilo s kódem {self.posledni_kod}, spouštím znovu ({len(self.restarty)}. pokus)")
        self.start(log)

    def tail(self, radky):
        try:
            with open(self.log_soubor, "rb") as f:
                f.seek(0, os.SEEK_END)
                velikost = f.tell()
                f.seek(max(0, velikost - 512 * 1024))
                data = f.read()
        except OSError:
            return []
        text = data.decode("utf-8", errors="replace")
        return text.splitlines()[-radky:]

    def stav(self, plne=True):
        s = self._stav_plny()
        if not plne:
            s.pop("prikaz", None)
            s["pid"] = 0
            if s.get("posledni_chyba") and not s["posledni_chyba"].startswith(("port ", "opakovaně padá")):
                s["posledni_chyba"] = "start selhal — podrobnosti v logu na počítači se serverem"
        return s

    def _stav_plny(self):
        return {
            "bezi": self.bezi(),
            "pid": self.proc.pid if self.bezi() else 0,
            "od": time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(self.od)) if self.bezi() else None,
            "sekund": int(time.time() - self.od) if self.bezi() else 0,
            "zije": self.zije,
            "port": self.port,
            "chteno": self.chteno,
            "restarty": len(self.restarty),
            "posledni_kod": self.posledni_kod,
            "posledni_chyba": self.posledni_chyba or None,
            "prikaz": self.prikaz,
        }



def nacti_config(cesta):
    with open(cesta, encoding="utf-8") as f:
        return json.load(f)


def precti_verzi(cfg, argument, core_jar):
    if argument:
        return argument
    kandidati = []
    if cfg.get("verze_soubor"):
        kandidati.append(cfg["verze_soubor"])
    if core_jar:
        kandidati.append(os.path.join(os.path.dirname(core_jar), "VERZE"))
    kandidati.append(os.path.join(os.path.dirname(os.path.abspath(__file__)), "VERZE"))
    for k in kandidati:
        try:
            with open(k, encoding="utf-8") as f:
                v = f.read().strip()
            if v:
                return v
        except OSError:
            continue
    return "?"


def env_pro_python(env_root):
    env = os.environ.copy()
    env["PYTHONUNBUFFERED"] = "1"
    env["PYTHONIOENCODING"] = "utf-8"
    if env_root:
        env["VIRTUAL_ENV"] = env_root
        env["CONDA_PREFIX"] = env_root
        cesty = [env_root, os.path.join(env_root, "Scripts"), os.path.join(env_root, "bin"),
                 os.path.join(env_root, "Library", "bin"), os.path.join(env_root, "Library", "mingw-w64", "bin"),
                 os.path.join(env_root, "Library", "usr", "bin")]
        env["PATH"] = os.pathsep.join(cesty) + os.pathsep + env.get("PATH", "")
    return env


def seznam_retezcu(hodnota):
    return [x for x in hodnota if isinstance(x, str)] if isinstance(hodnota, list) else []


def adresa_comfy(cfg):
    port = int((cfg.get("porty") or {}).get("comfyui", PORT_COMFY))
    url = cfg.get("comfyui_url")
    if not isinstance(url, str) or not url.strip():
        return f"http://127.0.0.1:{port}", port, True
    url = url.strip()
    try:
        u = urllib.parse.urlsplit(url)
        port_url = u.port
    except ValueError:
        u, port_url = None, None
    if u is None or u.scheme not in ("http", "https") or not u.hostname or u.query or u.fragment or u.username:
        raise ValueError("config `comfyui_url` není adresa ComfyUI (čekám např. http://127.0.0.1:8188)")
    port_url = port_url or (443 if u.scheme == "https" else 80)
    return f"{u.scheme}://{u.netloc}{u.path.rstrip('/')}", port_url, u.hostname.lower() in zabezpeceni.LOKALNI_HOSTY


def proc_nespravuje_comfy(cfg):
    adresa, _, mistni = adresa_comfy(cfg)
    if not mistni:
        return f"ComfyUI běží na jiném počítači ({adresa}) — tento server se k němu jen připojuje, spustit ani zastavit ho neumí."
    if not adresa.startswith("http://"):
        return f"ComfyUI na {adresa} tento server nespouští (spouštět umí jen http://127.0.0.1) — jen se k němu připojuje."
    if not cfg.get("comfyui_dir"):
        return "V configu chybí `comfyui_dir` — tento server se k ComfyUI jen připojuje, spustit ani zastavit ho neumí."
    if not cfg.get("python"):
        return "V configu chybí `python` — tento server se k ComfyUI jen připojuje, spustit ani zastavit ho neumí."
    return None


def prikaz_comfy(cfg, port_comfy):
    parametry = seznam_retezcu(cfg["comfyui_parametry"]) if cfg.get("comfyui_parametry") is not None else list(PARAMETRY_COMFY)
    return ([cfg["python"]] + seznam_retezcu(cfg.get("python_parametry"))
            + [os.path.join(cfg["comfyui_dir"], "main.py"), "--listen", "127.0.0.1", "--port", str(port_comfy),
               "--disable-auto-launch", "--dont-print-server"]
            + parametry + seznam_retezcu(cfg.get("comfyui_dalsi_parametry")))


def sestav_sluzby(cfg, logy, adresa_serveru=None):
    porty = cfg.get("porty") or {}
    comfy_url, port_comfy, _ = adresa_comfy(cfg)
    port_core = int(porty.get("core", PORT_CORE))
    sluzby = {}

    comfy_dir = cfg.get("comfyui_dir")
    python = cfg.get("python")
    if proc_nespravuje_comfy(cfg) is None:
        sluzby["comfyui"] = Sluzba("comfyui", prikaz_comfy(cfg, port_comfy), comfy_dir, env_pro_python(cfg.get("env_root")),
                                   os.path.join(logy, "comfyui.log"), comfy_url + "/system_stats",
                                   port_comfy, autostart=cfg.get("comfyui_autostart", True))

    java = cfg.get("java")
    core_jar = cfg.get("core_jar")
    zdroje = cfg.get("zdroje")
    if java and core_jar:
        prikaz = [java, "-Dfile.encoding=UTF-8", "-jar", core_jar, "--port", str(port_core),
                  "--comfy", comfy_url]
        if zdroje:
            prikaz += ["--zdroje", zdroje]
        if adresa_serveru:
            prikaz += ["--modely", adresa_serveru, "--higgs", adresa_serveru + "/studio"]
        env = os.environ.copy()
        if cfg.get("vstupy_dir"):
            env["POCKETCOMFY_VSTUPY"] = str(cfg["vstupy_dir"])
        sluzby["core"] = Sluzba("core", prikaz, os.path.dirname(core_jar) or None, env,
                                os.path.join(logy, "core.log"), f"http://127.0.0.1:{port_core}/status",
                                port_core, autostart=cfg.get("core_autostart", True))

    higgs = cfg.get("higgs") if isinstance(cfg.get("higgs"), dict) else {}
    app_higgs = spoustec_sluzby.higgs_app(cfg)
    python_higgs = higgs.get("python") or python
    if python_higgs and app_higgs and (higgs.get("spoustet") or os.path.isfile(os.path.join(app_higgs, "run.py"))):
        env = env_pro_python(higgs.get("env_root") or (None if higgs.get("python") else cfg.get("env_root")))
        env.update({"PYTHONUTF8": "1",
                    "HIGGS_QUANTIZE": "int8",
                    "HIGGS_NO_PHONE": "1"})
        if higgs.get("model_dir"):
            env["HIGGS_MODEL_DIR"] = higgs["model_dir"]
        port_studia = int(higgs.get("studio_port") or 7860)
        sluzby["higgs"] = Sluzba("higgs", [python_higgs, "run.py", "--no-browser"], app_higgs, env,
                                 os.path.join(logy, "higgs_studio.log"), f"http://127.0.0.1:{port_studia}/api/status",
                                 port_studia, autostart=False, obnovovat=False)
    return sluzby, port_comfy, port_core



class Server:
    def __init__(self, cfg, verze, listen, port, bez_startu, log, config_cesta=None, hosty=None):
        self.cfg = cfg
        self.config_cesta = config_cesta
        self.hosty = hosty or zabezpeceni.PovoleneHosty(cfg.get("povolene_hosty") or ())
        originy = cfg.get("povolene_originy") or ()
        self.povolene_originy = [o for o in originy if isinstance(o, str)] if isinstance(originy, list) else []
        self.token = zabezpeceni.zajisti_token(cfg, config_cesta, log)
        self._odmitnuti = {}
        self.verze = verze
        self.listen = listen
        self.port = port
        self.bez_startu = bez_startu
        self.log = log
        self.od = time.time()
        logy = cfg.get("logy") or os.path.join(os.path.dirname(os.path.abspath(log.soubor)))
        _host = "127.0.0.1" if listen in ("0.0.0.0", "::", "", "127.0.0.1", "localhost") else listen
        _host = f"[{_host}]" if ":" in _host else _host
        self.sluzby, self.port_comfy, self.port_core = sestav_sluzby(cfg, logy, f"http://{_host}:{port}")
        self.comfy_url = adresa_comfy(cfg)[0]
        _u = urllib.parse.urlsplit(self.comfy_url)
        self.comfy_origin = f"{_u.scheme}://{_u.netloc}"
        self.comfy_nespravuje = proc_nespravuje_comfy(cfg)
        self.core_url = f"http://127.0.0.1:{self.port_core}"
        self.web_dist = cfg.get("web_dist")
        self.job = JobObjekt(log)
        self.session = None
        self.stahovac = None
        self.models_dir = cfg.get("models_dir")
        self.manifest_modely = cfg.get("manifest_modely") or os.path.join(
            os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "manifest", "modely.json")
        higgs = cfg.get("higgs") if isinstance(cfg.get("higgs"), dict) else {}
        self.higgs_proxy = (higgs.get("proxy_url") or "").rstrip("/") or None
        self.spoustec = spoustec_sluzby.SpoustecSluzby(cfg, log, self.comfy_url, self.sluzby.get("higgs"), self.spust_sluzbu,
                                                       config_cesta=config_cesta)
        try:
            import asistent
            self.spoustec.asistent = asistent.zapoj(self.spoustec, cfg, log, f"http://{_host}:{port}", self.token, config_cesta)
        except Exception as e:
            log(f"asistent se nenačetl ({e!r})")
        self.sdilene = sdilene.Uloziste(sdilene.cesta_souboru(cfg, config_cesta, logy))
        self.nahledy = galerie.Nahledy(
            cfg.get("nahledy_dir") or os.path.join(os.path.dirname(os.path.normpath(logy)), "nahledy_galerie"),
            ffmpeg=cfg.get("ffmpeg") or None, max_mb=int(cfg.get("nahledy_max_mb") or 1024), log=log)
        self.kontrola = kontrola_videa.Kontrola(
            cfg.get("kontrola_dir") or os.path.join(os.path.dirname(os.path.normpath(logy)), "kontrola_videa"),
            ffmpeg=cfg.get("ffmpeg") or None, log=log)
        self.koncepty = koncepty.Uloziste(koncepty.cesta_slozky(cfg, config_cesta, logy))
        self.app = web.Application(client_max_size=MAX_TELO, middlewares=[self._ochrana])
        self._konec = asyncio.Event()
        r = self.app.router
        r.add_get("/api/nastaveni/pristupovy-token", self.h_pristupovy_token)
        r.add_get("/status", self.h_status)
        r.add_post("/vypnout", self.h_vypnout)
        r.add_post("/sluzby/{nazev}/{akce}", self.h_sluzba)
        r.add_get("/sluzby/{nazev}/log", self.h_log)
        r.add_get("/api/nastaveni", self.h_nastaveni)
        r.add_post("/api/nastaveni/tokeny", self.h_nastaveni_tokeny)
        for _cesta in ("/nastaveni/sdilene", "/api/nastaveni/sdilene"):
            r.add_get(_cesta, self.h_sdilene)
            r.add_put(_cesta, self.h_sdilene_zapis)
            r.add_post(_cesta, self.h_sdilene_zapis)
        for _cesta in ("/koncepty", "/api/koncepty"):
            r.add_get(_cesta, self.h_koncepty)
            r.add_get(_cesta + "/{karta}", self.h_koncept)
            r.add_put(_cesta + "/{karta}", self.h_koncept_zapis)
            r.add_post(_cesta + "/{karta}", self.h_koncept_zapis)
        self.lory_info = lory_info.LoryInfo(lory_info.cesta_cache(cfg, config_cesta or os.path.abspath("config.json")), self.comfy_url, cfg, log)
        self.skryte_cesta = os.path.join(os.path.dirname(os.path.abspath(config_cesta or "config.json")), "skryte_ulohy.json")
        self.skryte = self._nacti_skryte()
        for _cesta in ("/ulohy/skryte", "/api/ulohy/skryte"):
            r.add_get(_cesta, self.h_skryte)
            r.add_post(_cesta, self.h_skryte_pridat)
        for _cesta in ("/lory/info", "/api/lory/info"):
            r.add_get(_cesta, self.h_lory_info)
        r.add_get("/modely", self.h_modely)
        r.add_post("/modely/{akce}", self.h_modely_akce)
        r.add_route("*", "/core", self.h_core)
        r.add_route("*", "/core/{tail:.*}", self.h_core)
        if self.higgs_proxy:
            r.add_route("*", "/higgs", self.h_higgs)
            r.add_route("*", "/higgs/{tail:.*}", self.h_higgs)
        else:
            self.spoustec.routy(r, "/higgs")
        r.add_route("*", "/studio/{tail:.*}", self.h_studio)
        r.add_get("/galerie/soubory", self.h_galerie_soubory)
        r.add_get("/galerie/zadani", self.h_galerie_zadani)
        r.add_get("/galerie/smazane", self.h_galerie_smazane)
        r.add_get("/galerie/nahled", self.h_galerie_nahled)
        r.add_get("/galerie/snimek", self.h_galerie_snimek)
        r.add_get("/galerie/delka", self.h_galerie_delka)
        r.add_post("/galerie/nahrat", self.h_galerie_nahrat)
        r.add_get("/galerie/kontrola", self.h_galerie_kontrola)
        r.add_post("/galerie/kontrola", self.h_galerie_kontrola)
        r.add_post("/galerie/{akce}", self.h_galerie_akce)
        r.add_get("/spoustec/status", self.h_spoustec_status)
        r.add_post("/spoustec/{akce}", self.h_spoustec_akce)
        r.add_get("/comfy/ws", self.h_comfy_ws)
        r.add_route("*", "/comfy", self.h_comfy)
        r.add_route("*", "/comfy/{tail:.*}", self.h_comfy)
        mcp_pocketcomfy.zapoj(self)
        r.add_get("/{tail:.*}", self.h_web)
        self.app.on_startup.append(self._on_startup)
        self.app.on_cleanup.append(self._on_cleanup)
        porty = cfg.get("porty") or {}
        self.kompat = []
        if cfg.get("kompatibilni_porty", True) is not False:
            a = web.Application(client_max_size=64 * 1024 * 1024, middlewares=[self._ochrana])
            a.router.add_get("/", self.h_spoustec_status)
            a.router.add_get("/status", self.h_spoustec_status)
            a.router.add_post("/start", self.h_kompat_start)
            a.router.add_post("/stop", self.h_kompat_stop)
            a.router.add_route("*", "/{tail:.*}", self.spoustec.h_nezname)
            self.kompat.append(("spouštěč ComfyUI", int(porty.get("comfyui_launcher") or PORT_KOMPAT_COMFY), a))
            if not self.higgs_proxy:
                a = web.Application(client_max_size=64 * 1024 * 1024, middlewares=[self._ochrana])
                a.router.add_get("/modely", self.h_modely)
                a.router.add_post("/modely/{akce}", self.h_modely_akce)
                a.router.add_get("/nastaveni/sdilene", self.h_sdilene)
                a.router.add_put("/nastaveni/sdilene", self.h_sdilene_zapis)
                a.router.add_post("/nastaveni/sdilene", self.h_sdilene_zapis)
                a.router.add_get("/koncepty", self.h_koncepty)
                a.router.add_get("/koncepty/{karta}", self.h_koncept)
                a.router.add_put("/koncepty/{karta}", self.h_koncept_zapis)
                a.router.add_post("/koncepty/{karta}", self.h_koncept_zapis)
                self.spoustec.routy(a.router, "")
                self.kompat.append(("spouštěč Higgs/Drama/Chat", int(porty.get("higgs_launcher") or PORT_KOMPAT_HIGGS), a))
        self.listen_kompat = cfg.get("listen_kompat") or "127.0.0.1"
        self._kompat_bezi = set()
        self._kompat_runnery = []

    def spust_sluzbu(self, s):
        ok, zprava = s.start(self.log)
        if ok and s.bezi():
            self.job.prirad(s.proc, self.log)
        return ok, zprava

    MAX_SKRYTYCH = 3000

    def _nacti_skryte(self) -> list:
        try:
            with open(self.skryte_cesta, encoding="utf-8") as f:
                d = json.load(f)
            return [x for x in d if isinstance(x, str)][-self.MAX_SKRYTYCH:] if isinstance(d, list) else []
        except (OSError, ValueError):
            return []

    async def h_skryte(self, request):
        return self._json({"ids": self.skryte})

    async def h_skryte_pridat(self, request):
        try:
            data = await request.json()
        except Exception:
            return self._json({"chyba": "čekám JSON"}, 400)
        nove = [x for x in (data.get("ids") or []) if isinstance(x, str) and 0 < len(x) <= 120][:500]
        if nove:
            znama = set(self.skryte)
            self.skryte = (self.skryte + [x for x in nove if x not in znama])[-self.MAX_SKRYTYCH:]
            docasny = self.skryte_cesta + ".tmp"
            with open(docasny, "w", encoding="utf-8") as f:
                json.dump(self.skryte, f)
            os.replace(docasny, self.skryte_cesta)
        return self._json({"ids": self.skryte})

    async def h_lory_info(self, request):
        if self.session:
            self.lory_info.spust(self.session)
        return self._json({"lory": self.lory_info.verejne()})

    async def _lory_info_po_startu(self):
        for _ in range(120):
            await asyncio.sleep(30)
            try:
                async with self.session.get(self.comfy_url + "/queue", timeout=aiohttp.ClientTimeout(total=5)) as r:
                    q = await r.json() if r.status == 200 else None
            except Exception:
                q = None
            if q and not q.get("queue_running") and not q.get("queue_pending"):
                self.lory_info.spust(self.session)
                return

    async def _on_startup(self, app):
        self.session = aiohttp.ClientSession(auto_decompress=False, timeout=aiohttp.ClientTimeout(total=None, sock_connect=10))
        self.hosty.spust_obnovu()
        self.spoustec.spust_pozadi()
        if not self.bez_startu:
            for s in self.sluzby.values():
                if s.autostart:
                    ok, zprava = s.start(self.log)
                    if ok and s.bezi():
                        self.job.prirad(s.proc, self.log)
        app["hlidac"] = asyncio.create_task(self._hlidac())
        app["nahledy"] = asyncio.create_task(self._predgeneruj_nahledy())
        app["lory_info"] = asyncio.create_task(self._lory_info_po_startu())
        if self.models_dir and os.path.isfile(self.manifest_modely):
            try:
                self.stahovac = Stahovac(self.manifest_modely, self.models_dir, self.cfg, self.log)
                self.stahovac.start()
                self.log(f"stahovač: manifest {self.manifest_modely}, modely {self.models_dir}, ve frontě {len(self.stahovac.fronta)}")
            except Exception as e:
                self.log(f"stahovač se nespustil: {e}")
        else:
            self.log("stahovač vypnutý (config nemá models_dir nebo chybí manifest/modely.json)")

    async def _on_cleanup(self, app):
        app["hlidac"].cancel()
        app["nahledy"].cancel()
        self.nahledy.zastav()
        if self.stahovac:
            await self.stahovac.zavri()
        for s in self.sluzby.values():
            if s.bezi():
                s.stop(self.log)
        self.spoustec.zavri()
        if self.session:
            await self.session.close()

    async def _hlidac(self):
        while True:
            try:
                await asyncio.sleep(HOP_INTERVAL)
                for s in self.sluzby.values():
                    bezelo = s.bezi()
                    s.hlidej(self.log)
                    if not bezelo and s.bezi():
                        self.job.prirad(s.proc, self.log)
                await self._over_zdravi()
            except asyncio.CancelledError:
                raise
            except Exception as e:
                self.log(f"hlídač: {e}")

    async def _comfy_zije_mimo(self):
        if await self._zije(self.comfy_url + "/system_stats", cekat=8):
            self._comfy_naposled = time.time()
            return True
        return time.time() - getattr(self, "_comfy_naposled", 0) < 45

    def _comfy_startuje_mimo(self):
        if "comfyui" in self.sluzby:
            return False
        d = self.cfg.get("comfyui_dir")
        if not d:
            return False
        try:
            casy = [os.path.getmtime(os.path.join(d, "user", f)) for f in os.listdir(os.path.join(d, "user"))
                    if f.startswith("comfyui") and f.endswith(".log") and ".prev" not in f]
        except OSError:
            return False
        return bool(casy) and time.time() - max(casy) < 60

    async def _zije(self, url, cekat=4):
        try:
            async with self.session.get(url, timeout=aiohttp.ClientTimeout(total=cekat)) as r:
                return r.status == 200
        except Exception:
            return False

    async def _over_zdravi(self):
        vysledky = await asyncio.gather(*(self._zije(s.zdravi_url) for s in self.sluzby.values()))
        for s, z in zip(self.sluzby.values(), vysledky):
            if z and not s.zije:
                s.zije_od = time.time()
                self.log(f"{s.nazev}: odpovídá na {s.zdravi_url}" + (f" (naskakovalo {int(time.time() - s.od)} s)" if s.bezi() else ""))
            s.zije = z

    @staticmethod
    def _json(data, kod=200):
        if isinstance(data, dict) and isinstance(data.get("chyba"), hlasky.Txt):
            data = {**data, **hlasky.obe("chyba", data["chyba"])}
        return web.json_response(data, status=kod, dumps=lambda o: json.dumps(o, ensure_ascii=False))

    @web.middleware
    async def _ochrana(self, request, handler):
        ok, kod, duvod = zabezpeceni.zkontroluj_s_kodem(request.method, request.path, request.headers, self.hosty,
                                                        self.povolene_originy)
        if not ok:
            self._zapis_odmitnuti(request, duvod)
            return self._json({"chyba": duvod, "kod": kod}, 403)
        return await handler(request)

    def _zapis_odmitnuti(self, request, duvod):
        ted_s = time.time()
        if ted_s - self._odmitnuti.get(duvod, 0) < 60:
            return
        self._odmitnuti[duvod] = ted_s
        popis = lambda h: repr((request.headers.get(h) or "")[:80])
        self.log(f"odmítnuto 403: {request.method} {request.path[:80]} — {duvod} (Host {popis('Host')}, Origin {popis('Origin')})")

    def _mistni(self, request):
        return zabezpeceni.je_mistni(request.remote, request.headers)

    def _smi_nebezpecne(self, request):
        return zabezpeceni.smi_nebezpecne(request.remote, request.headers, self.token)

    def _odmitni_nebezpecne(self, request):
        if self._smi_nebezpecne(request):
            return None
        self._zapis_odmitnuti(request, "nebezpečná akce bez přístupového tokenu")
        return self._json({"chyba": hl("jen_na_pc", port=self.port), "kod": zabezpeceni.KOD_JEN_Z_PC}, 403)

    async def h_pristupovy_token(self, request):
        if not self._mistni(request):
            return self._json({"chyba": hl("jen_na_pc", port=self.port), "kod": zabezpeceni.KOD_JEN_Z_PC}, 403)
        odpoved = self._json({"token": self.token, "hlavicka": zabezpeceni.HLAVICKA_TOKENU})
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_status(self, request):
        await self._over_zdravi()
        higgs = self.cfg.get("higgs") or {}
        plne = self._mistni(request)
        return self._json({
            "server": "pocketcomfy",
            "verze_serveru": SERVER_VERZE,
            "verze": self.verze,
            "port": self.port,
            "od": time.strftime("%Y-%m-%d %H:%M:%S", time.localtime(self.od)),
            "sekund": int(time.time() - self.od),
            "mistni": self._smi_nebezpecne(request),
            "comfyui": {"spravuje": self.comfy_nespravuje is None, "proc": self.comfy_nespravuje},
            "sluzby": {n: s.stav(plne) for n, s in self.sluzby.items()},
            "higgs": {"nakonfigurovano": bool(higgs), "spousti": "higgs" in self.sluzby,
                      "port": self.spoustec.studio_port,
                      "zije": self.sluzby["higgs"].zije if "higgs" in self.sluzby else None,
                      "spoustec": "proxy" if self.higgs_proxy else "vestaveny"},
            "kompatibilni_porty": {n: {"port": p, "bezi": p in self._kompat_bezi} for n, p, _ in self.kompat},
            "comfy": self.comfy_url,
            "comfyZije": self.sluzby["comfyui"].zije if "comfyui" in self.sluzby else await self._comfy_zije_mimo(),
            "comfyStartuje": self._comfy_startuje_mimo(),
            "jadro": self.core_url,
            "jadroZije": self.sluzby["core"].zije if "core" in self.sluzby else await self._zije(self.core_url + "/status"),
            "web": bool(self.web_dist and os.path.isfile(os.path.join(self.web_dist, "index.html"))),
            "modely": self._modely_kratce(),
        })

    def _modely_kratce(self):
        if not self.stahovac:
            return {"zapnuto": False}
        f = self.stahovac.fronta
        return {"zapnuto": True, "ve_fronte": sum(1 for p in f if p["stav"] in ("ceka", "bezi", "pauza", "overuje")),
                "chyb": sum(1 for p in f if p["stav"] == "chyba"),
                "stahuje": next((p["soubor"] for p in f if p["stav"] in ("bezi", "overuje")), None),
                "pozastaveno": not self.stahovac._pauza.is_set()}

    def _zapis_povolen(self, request):
        if not self._smi_nebezpecne(request):
            return False, hl("jen_na_pc", port=self.port)
        if not request.content_type.startswith("application/json"):
            return False, "Tělo musí být JSON."
        return True, ""

    def _odkud_hf(self):
        if self.cfg.get("hf_token"):
            return "config"
        if os.environ.get("HF_TOKEN"):
            return "prostredi"
        try:
            with open(os.path.expanduser("~/.cache/huggingface/token"), encoding="utf-8") as f:
                return "huggingface-cli" if f.read().strip() else None
        except OSError:
            return None

    def _tailscale(self):
        ted_s = time.time()
        if getattr(self, "_ts_cache", None) and ted_s - self._ts_cache[0] < 300:
            return self._ts_cache[1]
        exe = shutil.which("tailscale")
        if not exe:
            k = os.path.join(os.environ.get("ProgramFiles", "C:/Program Files"), "Tailscale", "tailscale.exe")
            exe = k if os.path.isfile(k) else None
        info = {"nainstalovany": bool(exe), "ip": None, "jmeno": None, "serve": False}
        if exe:
            def json_z(*argy):
                try:
                    v = subprocess.run([exe, *argy], capture_output=True, timeout=4, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
                    return json.loads(v.stdout.decode("utf-8", "replace") or "null") if v.returncode == 0 else None
                except (OSError, subprocess.TimeoutExpired, ValueError):
                    return None
            st = json_z("status", "--json") or {}
            ja = st.get("Self") or {}
            ips = [i for i in (ja.get("TailscaleIPs") or []) if ":" not in i]
            info["ip"] = ips[0] if ips else None
            info["jmeno"] = (ja.get("DNSName") or "").rstrip(".") or None
            info["online"] = st.get("BackendState") == "Running"
            serve = json_z("serve", "status", "--json") or {}
            info["serve"] = str(self.port) in ((serve.get("TCP") or {}) if isinstance(serve, dict) else {})
        self._ts_cache = (ted_s, info)
        return info

    def _adresy_lan(self):
        try:
            with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
                s.connect(("192.0.2.1", 9))
                ip = s.getsockname()[0]
        except OSError:
            return []
        return [] if ip.startswith(("127.", "169.254.", "0.")) else [ip]

    async def h_nastaveni(self, request):
        loop = asyncio.get_running_loop()
        ts = await loop.run_in_executor(None, self._tailscale)
        lan = await loop.run_in_executor(None, self._adresy_lan)
        vsude = self.listen in ("0.0.0.0", "::", "")
        adresy = []
        if ts.get("ip"):
            adresy.append({"druh": "tailnet", "adresa": f"http://{ts['ip']}:{self.port}",
                           "dosazitelna": vsude or self.listen == ts["ip"] or ts.get("serve", False)})
        for ip in lan:
            if ip == ts.get("ip") or ip.startswith("100.") and ts.get("ip"):
                continue
            adresy.append({"druh": "lan", "adresa": f"http://{ip}:{self.port}", "dosazitelna": vsude or self.listen == ip})
        return self._json({
            "tokeny": {"hf": bool(stahovac_hf(self.cfg)), "hf_odkud": self._odkud_hf(), "civitai": bool(self.cfg.get("civitai_token"))},
            "zapis": self._smi_nebezpecne(request), "mistni": self._mistni(request),
            "listen": self.listen, "port": self.port, "tailscale": ts, "adresy": adresy,
        })

    async def h_nastaveni_tokeny(self, request):
        ok, proc = self._zapis_povolen(request)
        if not ok:
            kod = zabezpeceni.KOD_JEN_Z_PC if not self._smi_nebezpecne(request) else zabezpeceni.KOD_TYP
            return self._json({"chyba": proc, "kod": kod}, 403)
        try:
            telo = await request.json()
        except ValueError:
            return self._json({"chyba": "tělo není JSON"}, 400)
        zmeny = {}
        for klic, pole in (("hf", "hf_token"), ("civitai", "civitai_token")):
            if klic not in telo:
                continue
            t = str(telo[klic] or "").strip()
            if t and not (8 <= len(t) <= 300 and all(c.isalnum() or c in "-_." for c in t)):
                return self._json({"chyba": hl("token_tvar", sluzba="Hugging Face" if klic == "hf" else "Civitai")}, 400)
            zmeny[pole] = t
        if not zmeny:
            return self._json({"chyba": "nic ke změně"}, 400)
        overeni = {}
        if zmeny.get("hf_token"):
            try:
                async with self.session.get("https://huggingface.co/api/whoami-v2", headers={"Authorization": "Bearer " + zmeny["hf_token"]},
                                            timeout=aiohttp.ClientTimeout(total=15)) as r:
                    if r.status == 401:
                        return self._json({"chyba": hl("token_hf")}, 400)
                    overeni["hf"] = r.status == 200
            except (aiohttp.ClientError, asyncio.TimeoutError):
                overeni["hf"] = None
        cesta = getattr(self, "config_cesta", None)
        if not cesta:
            return self._json({"chyba": "server nezná cestu ke configu"}, 500)
        try:
            zabezpeceni.uloz_do_configu(cesta, {pole: (t or None) for pole, t in zmeny.items()})
        except (OSError, ValueError) as e:
            return self._json({"chyba": f"config nejde zapsat: {e.__class__.__name__}"}, 500)
        for pole, t in zmeny.items():
            if t:
                self.cfg[pole] = t
            else:
                self.cfg.pop(pole, None)
        self.log("nastavení: změněny tokeny " + ", ".join(f"{p}={'nastaven' if t else 'smazán'}" for p, t in zmeny.items()))
        return self._json({"ok": True, "overeno": overeni,
                           "tokeny": {"hf": bool(stahovac_hf(self.cfg)), "hf_odkud": self._odkud_hf(), "civitai": bool(self.cfg.get("civitai_token"))}})

    async def h_sdilene(self, request):
        stav = await asyncio.get_running_loop().run_in_executor(None, self.sdilene.cti)
        odpoved = self._json(stav)
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_sdilene_zapis(self, request):
        try:
            telo = await request.json()
        except ValueError:
            return self._json({"chyba": "tělo není JSON"}, 400)
        try:
            stav, ulozeno = await asyncio.get_running_loop().run_in_executor(None, self.sdilene.zapis, telo)
        except sdilene.ChybaTvaru as e:
            return self._json({"chyba": str(e)}, 400)
        except OSError as e:
            return self._json({"chyba": f"sdílené nastavení nejde zapsat: {e.__class__.__name__}"}, 500)
        if ulozeno:
            self.log("sdílené nastavení: schovaných karet %d, oblíbených zadání %d" % (len(stav["skryte_karty"]), len(stav["oblibena"])))
        odpoved = self._json(dict(stav, ulozeno=ulozeno))
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_koncepty(self, request):
        seznam = await asyncio.get_running_loop().run_in_executor(None, self.koncepty.seznam)
        odpoved = self._json({"koncepty": seznam})
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_koncept(self, request):
        try:
            k = await asyncio.get_running_loop().run_in_executor(None, self.koncepty.cti, request.match_info["karta"])
        except koncepty.ChybaTvaru as e:
            return self._json({"chyba": str(e)}, 400)
        odpoved = self._json(k) if k else self._json({"chyba": "karta nemá rozpracovaný koncept"}, 404)
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_koncept_zapis(self, request):
        if request.content_length is not None and request.content_length > koncepty.MAX_BAJTU + 4096:
            return self._json({"chyba": "Koncept je větší než %d kB." % (koncepty.MAX_BAJTU // 1024)}, 413)
        try:
            telo = await request.json()
        except ValueError:
            return self._json({"chyba": "tělo není JSON"}, 400)
        karta = request.match_info["karta"]
        try:
            k, ulozeno = await asyncio.get_running_loop().run_in_executor(None, self.koncepty.zapis, karta, telo)
        except koncepty.PrilisVelky as e:
            return self._json({"chyba": str(e)}, 413)
        except koncepty.ChybaTvaru as e:
            return self._json({"chyba": str(e)}, 400)
        except OSError as e:
            return self._json({"chyba": f"koncept nejde zapsat: {e.__class__.__name__}"}, 500)
        if ulozeno:
            self.log("koncept: %s (%s)" % (karta, k["zdroj"]))
        odpoved = self._json(dict(k, ulozeno=ulozeno))
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_modely(self, request):
        if not self.stahovac:
            return self._json({"chyba": "stahovač vypnutý — config nemá models_dir nebo chybí manifest/modely.json"}, 503)
        return self._json(self.stahovac.prehled())

    async def h_modely_akce(self, request):
        if not self.stahovac:
            return self._json({"chyba": "stahovač vypnutý"}, 503)
        akce = request.match_info["akce"]
        try:
            telo = await request.json() if request.can_read_body else {}
        except ValueError:
            return self._json({"chyba": "tělo není JSON"}, 400)
        s = self.stahovac
        try:
            if akce == "stahnout":
                v = s.zarad(telo.get("modely") or [], telo.get("karty") or [], bool(telo.get("volitelne")))
                if telo.get("karty"):
                    s.vyber_karty(telo["karty"])
                return self._json({"ok": True, **v})
            if akce == "souhlas":
                s.souhlas(telo.get("licence", ""))
                return self._json({"ok": True, "souhlasy": sorted(s.souhlasy)})
            if akce == "pozastavit":
                s.pozastav(); return self._json({"ok": True})
            if akce == "pokracovat":
                s.pokracuj(); return self._json({"ok": True})
            if akce == "vycistit":
                s.vycisti(); return self._json({"ok": True, "fronta": s.fronta})
            if akce == "zrusit":
                return self._json({"ok": s.zrus(telo.get("soubor", ""))})
            if akce == "overit":
                if telo.get("soubor") not in s.modely:
                    return self._json({"chyba": "neznámý soubor"}, 404)
                return self._json(await s.over(telo["soubor"]))
            if akce == "sluzba":
                return self._json({"ok": True, **(await s.zarad_sluzbu(telo.get("sluzba", "")))})
            if akce == "kontrola":
                return self._json(s.kontrola_grafu(telo.get("graf") or telo.get("prompt") or {}))
            if akce == "karty":
                if telo.get("odebrat"):
                    odmitnuti = self._odmitni_nebezpecne(request)
                    if odmitnuti is not None:
                        return odmitnuti
                s.vyber_karty(telo.get("vybrat") or [])
                smazane = {k: s.odeber_kartu(k) for k in (telo.get("odebrat") or [])}
                return self._json({"ok": True, "vybrane": sorted(s.vybrane_karty), "smazane": smazane})
        except ValueError as e:
            return self._json({"chyba": str(e)}, 400)
        return self._json({"chyba": f"neznámá akce „{akce}“"}, 404)

    async def _slozka_vystupu(self):
        if self.cfg.get("vystupy_dir"):
            return self.cfg["vystupy_dir"]
        if self.cfg.get("comfyui_dir"):
            return os.path.join(self.cfg["comfyui_dir"], "output")
        if getattr(self, "_vystupy_z_comfy", None):
            return self._vystupy_z_comfy
        try:
            limit = aiohttp.ClientTimeout(total=5)
            async with self.session.get(self.comfy_url + "/system_stats", timeout=limit) as r:
                argv = ((await r.json()).get("system") or {}).get("argv") or []
            async with self.session.get(self.comfy_url + "/internal/folder_paths", timeout=limit) as r:
                cesty = await r.json() if r.status == 200 else {}
        except Exception:
            return None
        self._vystupy_z_comfy = galerie.slozka_vystupu(argv, cesty)
        if self._vystupy_z_comfy:
            self.log(f"galerie: složka výstupů ComfyUI {self._vystupy_z_comfy}")
        return self._vystupy_z_comfy

    def _soubor_nejde(self, request, e):
        self.log(f"{request.path}: {e!r}")
        return self._json({"chyba": hl("soubor_neni")}, 404)

    async def _slozka_medii(self, request):
        if request.query.get("typ") != "input":
            return await self._slozka_vystupu()
        return await self._slozka_vstupu()

    async def _slozka_vstupu(self):
        if self.cfg.get("vstupy_dir"):
            return self.cfg["vstupy_dir"]
        ulozena = getattr(self, "_vstupy_z_comfy", None)
        if ulozena and time.time() < ulozena[1]:
            return ulozena[0]
        try:
            limit = aiohttp.ClientTimeout(total=5)
            async with self.session.get(self.comfy_url + "/system_stats", timeout=limit) as r:
                argv = ((await r.json()).get("system") or {}).get("argv") or []
            async with self.session.get(self.comfy_url + "/internal/folder_paths", timeout=limit) as r:
                cesty = await r.json() if r.status == 200 else {}
            slozka = galerie.slozka_vstupu(argv, cesty) if galerie.comfy_mistni(self.cfg) else None
            if slozka or galerie.vlastni_vstupy(argv):
                self._vstupy_z_comfy = (slozka, time.time() + 600)
                return slozka
        except Exception:
            if ulozena:
                return ulozena[0]
        vystupy = await self._slozka_vystupu()
        return os.path.join(os.path.dirname(os.path.abspath(vystupy)), "input") if vystupy else None

    async def h_galerie_soubory(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        try:
            limit = max(1, min(20000, int(request.query.get("max", "2000"))))
        except ValueError:
            limit = 2000
        smycka = asyncio.get_running_loop()
        hledat = request.query.get("hledat", "").strip()[:200]
        try:
            od = float(request.query["od"]) if request.query.get("od") else None
        except ValueError:
            od = None
        if hledat or od is not None:
            hotovo = self._spust_cteni_zadani(slozka)
            mapa = galerie.zadani_z_mezipameti(slozka)
            vysledek = await smycka.run_in_executor(None, lambda: galerie.hledej(slozka, limit, hledat, od, mapa))
            await self._seskup(slozka, vysledek["soubory"])
            return self._json({**vysledek, "filtr": True, "zadani_hotovo": hotovo})
        polozky = await smycka.run_in_executor(None, galerie.vypis, slozka, limit)
        pocty = await smycka.run_in_executor(None, galerie.pocty, slozka)
        await self._seskup(slozka, polozky)
        self.nahledy.predgeneruj(slozka, 300)
        return self._json({"soubory": polozky, "pocty": pocty})

    async def _ulohy_z_historie(self):
        ted = time.time()
        ulozene = getattr(self, "_historie_galerie", None)
        if ulozene and ted - ulozene[0] < 20:
            return ulozene[1]
        mapa = {}
        try:
            async with self.session.get(self.comfy_url + "/history?max_items=300",
                                        timeout=aiohttp.ClientTimeout(total=4)) as r:
                if r.status == 200:
                    mapa = galerie.ulohy_z_historie(await r.json(content_type=None))
        except Exception:
            mapa = ulozene[1] if ulozene else {}
        self._historie_galerie = (ted, mapa)
        return mapa

    async def _seskup(self, slozka, polozky):
        self._spust_cteni_zadani(slozka)
        uloha = getattr(self, "_zadani_uloha", None)
        if uloha is not None and uloha.done() and time.time() - getattr(self, "_zadani_start", 0) > 30:
            self._zadani_start = time.time()
            self._zadani_uloha = asyncio.get_running_loop().run_in_executor(None, galerie.zadani, slozka)
        ulohy = await self._ulohy_z_historie()
        meta = galerie.metadata_z_mezipameti(slozka)
        galerie.seskup(polozky, meta, ulohy)
        return polozky

    async def _predgeneruj_nahledy(self):
        await asyncio.sleep(5)
        while True:
            try:
                slozka = await self._slozka_vystupu()
                if slozka and os.path.isdir(slozka):
                    self.nahledy.predgeneruj(slozka, 300)
            except asyncio.CancelledError:
                raise
            except Exception as e:
                self.log(f"náhledy galerie: {e}")
            await asyncio.sleep(60)

    async def h_galerie_nahled(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        rel = request.query.get("soubor", "")
        try:
            v = await asyncio.get_running_loop().run_in_executor(
                None, self.nahledy.ziskej, slozka, rel, request.query.get("w", "384"))
        except (ValueError, OSError) as e:
            return self._soubor_nejde(request, e)
        if not v:
            return self._json({"chyba": hl("nahled_nejde")}, 404)
        return web.FileResponse(v[0], headers={
            "Content-Type": "image/webp",
            "Cache-Control": "public, max-age=31536000, immutable" if request.query.get("v") else "no-cache"})

    async def h_galerie_snimek(self, request):
        slozka = await self._slozka_medii(request)
        if not slozka or not os.path.isdir(slozka):
            zjisteno = getattr(self, "_vstupy_z_comfy", None)
            vstupy = request.query.get("typ") == "input" and zjisteno and not zjisteno[0]
            return self._json({"chyba": hl("vstupy_neznam") if vstupy else hl("vystupy_neznam")}, 503)
        try:
            cast = float(request.query.get("cast", "0.5"))
            sirka = int(request.query.get("w", "768"))
        except ValueError:
            return self._json({"chyba": "cast je číslo 0–1, w šířka v pixelech"}, 400)
        try:
            data = await asyncio.get_running_loop().run_in_executor(
                None, self.nahledy.snimek_v_miste, slozka, request.query.get("soubor", ""), cast, sirka)
        except (ValueError, OSError) as e:
            return self._soubor_nejde(request, e)
        if not data:
            return self._json({"chyba": hl("nahled_nejde")}, 404)
        return web.Response(body=data, content_type="image/jpeg", headers={"Cache-Control": "no-store"})

    async def h_galerie_delka(self, request):
        slozka = await self._slozka_medii(request)
        if not slozka or not os.path.isdir(slozka):
            zjisteno = getattr(self, "_vstupy_z_comfy", None)
            vstupy = request.query.get("typ") == "input" and zjisteno and not zjisteno[0]
            return self._json({"chyba": hl("vstupy_neznam") if vstupy else hl("vystupy_neznam")}, 503)
        try:
            delka = await asyncio.get_running_loop().run_in_executor(
                None, self.nahledy.delka, slozka, request.query.get("soubor", ""))
        except (ValueError, OSError) as e:
            return self._soubor_nejde(request, e)
        return self._json({"delka_s": delka})

    def _spust_cteni_zadani(self, slozka):
        uloha = getattr(self, "_zadani_uloha", None)
        if uloha is None or (uloha.done() and getattr(self, "_zadani_slozka", None) != slozka):
            self._zadani_slozka = slozka
            self._zadani_uloha = asyncio.get_running_loop().run_in_executor(None, galerie.zadani, slozka)
            return getattr(self, "_zadani_precteno", None) == slozka
        if uloha.done() and uloha.exception() is None:
            self._zadani_precteno = slozka
        return getattr(self, "_zadani_precteno", None) == slozka

    async def h_galerie_zadani(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        uloha = getattr(self, "_zadani_uloha", None)
        if uloha is None or (uloha.done() and getattr(self, "_zadani_slozka", None) != slozka):
            self._zadani_slozka = slozka
            uloha = self._zadani_uloha = asyncio.get_running_loop().run_in_executor(None, galerie.zadani, slozka)
        if uloha.done():
            if uloha.exception() is None:
                vysledek = uloha.result()
                self._zadani_precteno = slozka
                self._zadani_uloha = asyncio.get_running_loop().run_in_executor(None, galerie.zadani, slozka)
                return self._json({"zadani": vysledek, "hotovo": True})
            self._zadani_uloha = None
            return self._json({"chyba": str(uloha.exception())}, 500)
        return self._json({"zadani": galerie.zadani_z_mezipameti(slozka), "hotovo": False})

    async def h_galerie_smazane(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        try:
            od = float(request.query.get("od") or 0)
        except ValueError:
            od = 0.0
        v = await asyncio.get_running_loop().run_in_executor(None, galerie.smazane, slozka, od)
        return self._json(v)

    async def h_galerie_nahrat(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        nazev = urllib.parse.unquote(request.headers.get("X-Nazev", ""))
        sha = (request.headers.get("X-Sha256") or "").strip().lower() or None
        try:
            galerie.jmeno_nahrani(nazev)
            if request.query.get("overit"):
                velikost = int(request.headers.get("X-Velikost") or -1)
                shodny = await asyncio.get_running_loop().run_in_executor(
                    None, galerie.najdi_shodny, slozka, nazev, velikost, sha)
                return self._json({"stav": "existuje", "soubor": shodny} if shodny else {"stav": "chybi"})
        except ValueError as e:
            return self._json({"chyba": str(e)}, 400)
        docasna = os.path.join(slozka, galerie.KOS, "_nahravani")
        os.makedirs(docasna, exist_ok=True)
        docasny = os.path.join(docasna, f"{time.time_ns()}-{os.getpid()}.part")
        try:
            with open(docasny, "wb") as f:
                async for blok in request.content.iter_chunked(1 << 20):
                    f.write(blok)
            v = await asyncio.get_running_loop().run_in_executor(None, galerie.uloz_nahrany, slozka, nazev, docasny, sha)
        except ValueError as e:
            return self._json({"chyba": str(e)}, 400)
        finally:
            if os.path.exists(docasny):
                os.remove(docasny)
        self.log(f"galerie: z mobilu {v['stav']} {v['soubor']}")
        return self._json(v)

    async def h_galerie_kontrola(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        znovu = request.method == "POST"
        rel = request.query.get("soubor", "")
        if znovu:
            try:
                rel = (await request.json()).get("soubor") or rel
            except (ValueError, AttributeError):
                return self._json({"chyba": "tělo není JSON"}, 400)
        try:
            cesta = galerie._uvnitr(slozka, rel)
            if galerie.druh_souboru(cesta) != "video":
                return self._json({"chyba": "kontrola je jen pro video"}, 400)
            if not os.path.isfile(cesta):
                return self._json({"chyba": hl("soubor_neni")}, 404)
            v = await asyncio.get_running_loop().run_in_executor(None, lambda: self.kontrola.stav(cesta, znovu))
        except (ValueError, OSError) as e:
            return self._soubor_nejde(request, e)
        odpoved = self._json(v)
        odpoved.headers["Cache-Control"] = "no-store"
        return odpoved

    async def h_galerie_akce(self, request):
        slozka = await self._slozka_vystupu()
        if not slozka or not os.path.isdir(slozka):
            return self._json({"chyba": hl("vystupy_neznam")}, 503)
        try:
            telo = await request.json()
        except ValueError:
            return self._json({"chyba": "tělo není JSON"}, 400)
        akce = request.match_info["akce"]
        smycka = asyncio.get_running_loop()
        try:
            if akce == "smazat":
                v = await smycka.run_in_executor(None, galerie.smaz, slozka, list(telo.get("soubory") or []))
                self.log(f"galerie: do koše {len(v['presunuto'])} souborů (dávka {v['davka']}), chyb {len(v['chyby'])}")
                return self._json(v)
            if akce == "obnovit":
                v = await smycka.run_in_executor(None, galerie.obnov, slozka, telo.get("davka"))
                self.log(f"galerie: z koše vráceno {len(v['obnoveno'])} souborů, chyb {len(v['chyby'])}")
                return self._json(v)
        except ValueError as e:
            return self._json({"chyba": str(e)}, 400)
        return self._json({"chyba": f"neznámá akce „{akce}“"}, 404)

    async def h_vypnout(self, request):
        odmitnuti = self._odmitni_nebezpecne(request)
        if odmitnuti is not None:
            return odmitnuti
        self.log("požadavek /vypnout — ukončuji podprocesy a končím")
        self._naplanuj_konec()
        return self._json({"ok": True, "zprava": "server končí"})

    def _naplanuj_konec(self):
        asyncio.get_running_loop().call_later(0.2, self._konec.set)

    async def h_sluzba(self, request):
        nazev, akce = request.match_info["nazev"], request.match_info["akce"]
        s = self.sluzby.get(nazev)
        if akce not in ("start", "stop", "restart"):
            return self._json({"chyba": f"neznámá akce „{akce}“ (start|stop|restart)"}, 404)
        if s is None and nazev == "comfyui":
            return self._json({"ok": False, "chyba": self.comfy_nespravuje or "ComfyUI tento server nespouští.",
                               "kod": "comfyui_nespravuje"}, 409)
        if s is None:
            return self._json({"chyba": f"neznámá služba „{nazev}“ (umím {', '.join(self.sluzby) or 'nic — zkontroluj config'})"}, 404)
        force = request.query.get("force") == "1"
        if akce in ("stop", "restart") and nazev == "comfyui" and not force and await self._fronta_bezi():
            return self._json({"ok": False, "chyba": "ve frontě ComfyUI něco běží — neukončuji (přidej ?force=1)"}, 409)
        zpravy = []
        smycka = asyncio.get_running_loop()
        if nazev == "higgs":
            if akce in ("stop", "restart"):
                zpravy.append((await smycka.run_in_executor(None, self.spoustec.higgs_stop))[1])
            if akce in ("start", "restart"):
                zpravy.append((await smycka.run_in_executor(None, self.spoustec.higgs_start))[1])
            return self._json({"ok": True, "zprava": "; ".join(zpravy), "sluzba": s.stav(self._mistni(request))})
        if akce in ("stop", "restart"):
            zpravy.append(s.stop(self.log)[1])
        if akce in ("start", "restart"):
            zpravy.append(self.spust_sluzbu(s)[1])
        return self._json({"ok": True, "zprava": "; ".join(zpravy), "sluzba": s.stav(self._mistni(request))})

    async def _fronta_bezi(self):
        try:
            async with self.session.get(self.comfy_url + "/queue", timeout=aiohttp.ClientTimeout(total=4)) as r:
                d = await r.json()
                return bool(d.get("queue_running")) or bool(d.get("queue_pending"))
        except Exception:
            return False

    async def h_log(self, request):
        odmitnuti = self._odmitni_nebezpecne(request)
        if odmitnuti is not None:
            return odmitnuti
        s = self.sluzby.get(request.match_info["nazev"])
        if s is None:
            return self._json({"chyba": "neznámá služba"}, 404)
        try:
            radky = max(1, min(5000, int(request.query.get("radky", "200"))))
        except ValueError:
            radky = 200
        return self._json({"sluzba": s.nazev, "soubor": os.path.basename(s.log_soubor), "radky": s.tail(radky)})

    async def h_core(self, request):
        tail = request.match_info.get("tail", "")
        if tail == "status" and request.method == "GET" and self.session is not None:
            try:
                async with self.session.get(f"{self.core_url}/status", timeout=aiohttp.ClientTimeout(total=15)) as r:
                    data = json.loads(await r.read())
                    if isinstance(data, dict) and isinstance(data.get("zdroje"), str):
                        data["zdroje"] = os.path.basename(data["zdroje"].rstrip("/\\")) or data["zdroje"]
                    return self._json(data, r.status)
            except aiohttp.ClientConnectionError as e:
                self.log(f"jádro na {self.core_url} neodpovídá: {e!r}")
                return self._json({"chyba": hl("sluzba_neodpovida")}, 502)
            except (ValueError, asyncio.TimeoutError):
                pass
        return await self._proxy(request, self.core_url, tail, origin=None)

    async def h_studio(self, request):
        port = int((self.cfg.get("higgs") or {}).get("studio_port") or 7860)
        return await self._proxy(request, f"http://127.0.0.1:{port}", request.match_info.get("tail", ""), origin=None)

    def _spoustec_info(self, **extra):
        s = self.sluzby.get("comfyui")
        if s is None:
            stav = "running" if self.sluzby.get("comfyui") is None and extra.get("zije") else "stopped"
        elif s.zije:
            stav = "running"
        elif s.bezi():
            stav = "starting"
        else:
            stav = "stopped"
        info = {"comfyui": stav, "pid": s.proc.pid if s and s.bezi() and s.proc else 0,
                "since": int(time.time() - s.od) if s and s.bezi() else 0, "server": "pocketcomfy"}
        info.update({k: v for k, v in extra.items() if k != "zije"})
        return info

    async def h_spoustec_status(self, request):
        zije = await self._zije(self.comfy_url + "/system_stats")
        if "comfyui" not in self.sluzby:
            return self._json({"comfyui": "running" if zije else "stopped", "pid": 0, "since": 0, "server": "pocketcomfy"})
        s = self.sluzby["comfyui"]
        if zije and not s.zije:
            s.zije_od = time.time()
        s.zije = zije
        return self._json(self._spoustec_info())

    async def h_kompat_start(self, request):
        return await self._spoustec_akce(request, "start")

    async def h_kompat_stop(self, request):
        return await self._spoustec_akce(request, "stop")

    async def h_spoustec_akce(self, request):
        return await self._spoustec_akce(request, request.match_info["akce"])

    async def _spoustec_akce(self, request, akce):
        s = self.sluzby.get("comfyui")
        if s is None:
            return self._json({"comfyui": "stopped", "ok": False, "spravuje": False,
                               "message": self.comfy_nespravuje or "ComfyUI tento server nespouští."}, 404)
        if akce == "start":
            zije = await self._zije(self.comfy_url + "/system_stats")
            if request.query.get("dry") == "1":
                return self._json(self._spoustec_info(dry=True, would_start=not s.bezi() and not zije))
            if zije and not s.bezi():
                s.zije = True
                return self._json(self._spoustec_info(ok=True, message="ComfyUI už běží"))
            ok, zprava = self.spust_sluzbu(s)
            return self._json(self._spoustec_info(ok=ok, message=zprava))
        if akce == "stop":
            if await self._fronta_bezi() and request.query.get("force") != "1":
                return self._json(self._spoustec_info(ok=False, message="ve frontě ComfyUI něco běží — neukončuji"), 409)
            ok, zprava = s.stop(self.log)
            return self._json(self._spoustec_info(ok=ok, message=zprava))
        return self._json({"error": "neznamy endpoint"}, 404)

    async def h_higgs(self, request):
        casti = [c for c in request.match_info.get("tail", "").split("/") if c]
        if (request.method not in zabezpeceni.BEZPECNE_METODY and casti[:1] == ["storyboardy"]
                and (len(casti) == 1 or casti[-1] == "oprav") and not zabezpeceni.pravda(self.cfg.get("codex_povolen"))):
            return self._json({"error": "Storyboardy od Codexu jsou na tomto serveru vypnuté (config codex_povolen).",
                               "chyba": "Storyboardy od Codexu jsou na tomto serveru vypnuté (config codex_povolen).",
                               "kod": "codex_vypnut"}, 403)
        return await self._proxy(request, self.higgs_proxy, request.match_info.get("tail", ""), origin=None)

    async def h_comfy(self, request):
        return await self._proxy(request, self.comfy_url, request.match_info.get("tail", ""), origin=self.comfy_origin)

    async def _proxy(self, request, zaklad, tail, origin):
        if self.session is None:
            return self._json({"chyba": hl("server_startuje")}, 503)
        url = f"{zaklad}/{tail}"
        if request.query_string:
            url += "?" + request.query_string
        hlavicky = {k: v for k, v in request.headers.items() if k.lower() not in HLAVICKY_NEPOSILAT}
        if origin:
            hlavicky["Origin"] = origin
        telo = None
        if request.can_read_body:
            telo = await request.read()
        try:
            async with self.session.request(request.method, url, headers=hlavicky, data=telo, allow_redirects=False) as r:
                odpoved = web.StreamResponse(status=r.status, reason=r.reason)
                for k, v in r.headers.items():
                    if k.lower() not in HLAVICKY_ODPOVEDI_NEPOSILAT:
                        odpoved.headers.add(k, v)
                if r.headers.get("Content-Length"):
                    odpoved.content_length = int(r.headers["Content-Length"])
                await odpoved.prepare(request)
                async for blok in r.content.iter_chunked(BLOK):
                    await odpoved.write(blok)
                await odpoved.write_eof()
                return odpoved
        except aiohttp.ClientConnectionError as e:
            self.log(f"proxy {request.method} {request.path}: {zaklad} neodpovídá ({e.__class__.__name__})")
            return self._json({"chyba": hl("comfy_neodpovida" if zaklad == self.comfy_url else "sluzba_neodpovida")}, 502)
        except (ConnectionResetError, asyncio.CancelledError):
            raise
        except Exception as e:
            self.log(f"proxy {request.method} {request.path}: {e}")
            return self._json({"chyba": hl("sluzba_neodpovida")}, 502)

    async def h_comfy_ws(self, request):
        ws_klient = web.WebSocketResponse(max_msg_size=0, autoping=True, heartbeat=25)
        await ws_klient.prepare(request)
        url = self.comfy_url + "/ws" + ("?" + request.query_string if request.query_string else "")
        try:
            ws_comfy = await self.session.ws_connect(url, headers={"Origin": self.comfy_origin}, max_msg_size=0, autoping=True)
        except Exception as e:
            self.log(f"websocket ComfyUI: {e}")
            await ws_klient.close(code=aiohttp.WSCloseCode.TRY_AGAIN_LATER, message=b"ComfyUI neodpovida")
            return ws_klient

        async def pumpa(zdroj, cil):
            async for zprava in zdroj:
                if zprava.type == aiohttp.WSMsgType.TEXT:
                    await cil.send_str(zprava.data)
                elif zprava.type == aiohttp.WSMsgType.BINARY:
                    await cil.send_bytes(zprava.data)
                elif zprava.type in (aiohttp.WSMsgType.CLOSE, aiohttp.WSMsgType.CLOSING, aiohttp.WSMsgType.CLOSED, aiohttp.WSMsgType.ERROR):
                    break

        ulohy = [asyncio.create_task(pumpa(ws_klient, ws_comfy)), asyncio.create_task(pumpa(ws_comfy, ws_klient))]
        try:
            await asyncio.wait(ulohy, return_when=asyncio.FIRST_COMPLETED)
        finally:
            for u in ulohy:
                u.cancel()
            await asyncio.gather(*ulohy, return_exceptions=True)
            if not ws_comfy.closed:
                await ws_comfy.close()
            if not ws_klient.closed:
                await ws_klient.close()
        return ws_klient

    async def h_web(self, request):
        if not self.web_dist or not os.path.isdir(self.web_dist):
            return self._json({"server": "pocketcomfy", "verze": self.verze,
                               "chyba": "web UI není nainstalované (config web_dist) — API: /status, /core/*, /comfy/*"}, 404)
        koren = os.path.realpath(self.web_dist)
        tail = request.match_info.get("tail", "")
        cesta = os.path.realpath(os.path.join(koren, *[c for c in tail.split("/") if c and c not in (".", "..")]))
        if tail and os.path.isfile(cesta) and cesta.startswith(koren + os.sep):
            return web.FileResponse(cesta)
        if "." in os.path.basename(tail):
            return self._json({"chyba": "soubor není"}, 404)
        if self.cfg.get("web_schovat_vysledky") is True:
            with open(os.path.join(koren, "index.html"), encoding="utf-8") as f:
                stranka = f.read().replace("<html ", "<html data-schovat-vysledky ", 1)
            return web.Response(text=stranka, content_type="text/html", headers={"Cache-Control": "no-cache"})
        return web.FileResponse(os.path.join(koren, "index.html"), headers={"Cache-Control": "no-cache"})

    async def spust(self):
        runner = web.AppRunner(self.app, access_log=None, shutdown_timeout=DOBEH_SPOJENI_S)
        await runner.setup()
        site = web.TCPSite(runner, self.listen, self.port, reuse_address=False)
        await site.start()
        self.log(f"=== pocketcomfy_server {SERVER_VERZE} (jádro {self.verze}) na http://{self.listen}:{self.port} — "
                 f"ComfyUI {self.comfy_url}, jádro {self.core_url}, web {self.web_dist or 'bez webu'} ===")
        await self._spust_kompat()
        try:
            await self._konec.wait()
        finally:
            try:
                self.spoustec.ukonci_proudy()
            except Exception as e:
                self.log(f"proudy se nepodařilo zavřít: {e!r}")
            for r in self._kompat_runnery:
                await r.cleanup()
            await runner.cleanup()
            self.log("server ukončen")

    async def _spust_kompat(self):
        for nazev, port, app in self.kompat:
            if port == self.port:
                continue
            runner = web.AppRunner(app, access_log=None, shutdown_timeout=DOBEH_SPOJENI_S)
            await runner.setup()
            try:
                await web.TCPSite(runner, self.listen_kompat, port, reuse_address=False).start()
            except OSError as e:
                await runner.cleanup()
                self.log(f"{nazev}: port {port} nejde otevřít ({e.__class__.__name__}) — nejspíš na něm běží jiný "
                         f"spouštěč; starší appky ho najdou tam, nové chodí přes port {self.port}")
                continue
            self._kompat_runnery.append(runner)
            self._kompat_bezi.add(port)
            self.log(f"{nazev}: kompatibilní port http://{self.listen_kompat}:{port}")


def main():
    ap = argparse.ArgumentParser(description="Spouštěč serveru PocketComfy (ComfyUI + jádro + web na jednom portu).")
    ap.add_argument("--config", default=os.environ.get("POCKETCOMFY_CONFIG") or os.path.join(os.path.dirname(os.path.abspath(__file__)), "config.json"))
    ap.add_argument("--port", type=int, help="port serveru (jinak porty.server z configu, výchozí %d)" % PORT_SERVER)
    ap.add_argument("--listen", help="adresa (jinak `listen` z configu, výchozí 127.0.0.1)")
    ap.add_argument("--verze", help="verze jádra do /status (jinak soubor VERZE)")
    ap.add_argument("--bez-startu", action="store_true", help="podprocesy nespouštět automaticky (jen API)")
    a = ap.parse_args()
    try:
        cfg = nacti_config(a.config)
    except (OSError, ValueError) as e:
        sys.stderr.write(f"Config {a.config} nejde načíst: {e}\n")
        sys.exit(2)
    porty = cfg.get("porty") or {}
    port = a.port or int(porty.get("server", PORT_SERVER))
    listen = a.listen or cfg.get("listen") or "127.0.0.1"
    logy = cfg.get("logy") or os.path.join(os.path.dirname(cfg.get("comfyui_dir") or os.path.dirname(os.path.abspath(a.config))), "logs_server")
    cfg["logy"] = logy
    log = Log(os.path.join(logy, "server.log"))
    verze = precti_verzi(cfg, a.verze, cfg.get("core_jar"))
    os.environ["POCKETCOMFY_CONFIG"] = os.path.abspath(a.config)
    try:
        server = Server(cfg, verze, listen, port, a.bez_startu, log, config_cesta=os.path.abspath(a.config))
    except ValueError as e:
        log(f"config {a.config}: {e}")
        sys.exit(2)
    if server.comfy_nespravuje:
        log(f"ComfyUI: {server.comfy_nespravuje}")
    if not server.sluzby:
        log("config nemá ani ComfyUI (python + comfyui_dir), ani jádro (java + core_jar) — běžím jen jako web/proxy.")
    try:
        asyncio.run(server.spust())
    except KeyboardInterrupt:
        pass
    pojistka_konce()


def pojistka_konce(po_s=None):
    casovac = threading.Timer(DOBEH_VLAKEN_S if po_s is None else po_s, os._exit, args=(0,))
    casovac.daemon = True
    casovac.start()
    return casovac


if __name__ == "__main__":
    main()
