
import json
import os
import subprocess
import threading
import time
import urllib.request

LOG = print

import shutil as _shutil
import zabezpeceni as _zabezpeceni
_CFG = _zabezpeceni.nacti_config()
_CFG_CHAT = _CFG.get("chat") if isinstance(_CFG.get("chat"), dict) else {}
LLAMA = (os.environ.get("POCKETCOMFY_LLAMA_SERVER") or _CFG_CHAT.get("llama_server")
         or _shutil.which("llama-server") or "")
MODELY_DIR = (os.environ.get("POCKETCOMFY_LLM_DIR") or _CFG_CHAT.get("modely_dir")
              or (os.path.join(_CFG["models_dir"], "LLM") if _CFG.get("models_dir") else ""))
COMFY = (os.environ.get("POCKETCOMFY_COMFY_URL") or _CFG.get("comfyui_url")
         or "http://127.0.0.1:%d" % int((_CFG.get("porty") or {}).get("comfyui", 8188))).rstrip("/")
PORT = int(os.environ.get("POCKETCOMFY_CHAT_PORT") or 8414)
LOG_SOUBOR = (os.environ.get("POCKETCOMFY_CHAT_LOG") or _CFG_CHAT.get("log")
              or os.path.join(_CFG.get("logy") or os.path.join(os.path.dirname(os.path.abspath(__file__)), "logs"),
                              "chat_llama.log"))
ZAKLAD_POKYNU = (
    "Odpovídej ve stejném jazyce, ve kterém píše uživatel. Text psaný česky, i bez háčků a čárek "
    "(např. „napis kratky pribeh“), je čeština — odpovídej spisovnou češtinou se správnou diakritikou."
)
POKYN_WEB = (
    "Dnes je {datum}. Máš přístup na internet přes nástroje web_hledat (vyhledávání) a otevri_stranku (přečte "
    "stránku). Použij je, když otázka potřebuje aktuální informace (zprávy, počasí, ceny, nové verze, události po "
    "tvém tréninku) nebo když si nejsi jistý fakty; na obecné věci a tvůrčí psaní je nepoužívej. Po hledání si "
    "otevři 1–2 nejlepší stránky, odpověz z nich a na konci uveď zdroje jako odkazy."
)
NASTROJE = [
    {"type": "function", "function": {
        "name": "web_hledat",
        "description": "Vyhledá na internetu a vrátí výsledky (název, adresa, úryvek).",
        "parameters": {"type": "object", "properties": {"dotaz": {"type": "string", "description": "co hledat"}},
                       "required": ["dotaz"]},
    }},
    {"type": "function", "function": {
        "name": "otevri_stranku",
        "description": "Stáhne webovou stránku a vrátí její čitelný text.",
        "parameters": {"type": "object", "properties": {"url": {"type": "string", "description": "adresa stránky"}},
                       "required": ["url"]},
    }},
]
KOL_NASTROJU = 6


NECINNOST_S = 0
KONTEXT = 16384
MAX_TOKENU = 4096

MODELY = {
    "gemma": {
        "nazev": "Gemma 4 26B",
        "popis": "Rychlá, nejlepší čeština",
        "soubor": _CFG_CHAT.get("model") or "gemma-4-26B-heretic/gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf",
    },
}
for _id, _m in ((_CFG_CHAT.get("modely") or {}).items() if isinstance(_CFG_CHAT.get("modely"), dict) else ()):
    if isinstance(_id, str) and isinstance(_m, dict) and isinstance(_m.get("soubor"), str) and _m["soubor"].strip():
        MODELY[_id] = {"nazev": str(_m.get("nazev") or _id), "popis": str(_m.get("popis") or ""), "soubor": _m["soubor"]}

_zamek = threading.RLock()
_proc = None
_model = None
_karta = None
_nacita = None
_nacita_od = 0.0
_posledni = 0.0
_hlidac = None


def _cesta(model_id):
    return os.path.join(MODELY_DIR, MODELY[model_id]["soubor"])


def _bezi():
    return _proc is not None and _proc.poll() is None






HRA_SOUBOR = os.environ.get("POCKETCOMFY_HRA_SOUBOR") or _CFG_CHAT.get("hra_soubor") or ""
_druha = None


def hra_bezi():
    return os.path.exists(HRA_SOUBOR)


def druha_karta():
    global _druha
    if _druha is None:
        try:
            out = subprocess.run(["nvidia-smi", "--query-gpu=pci.bus_id,name", "--format=csv,noheader"],
                                 capture_output=True, text=True, timeout=10,
                                 creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0)).stdout
            radky = sorted(r for r in out.strip().splitlines() if r.strip())
            _druha = len(radky) > 1
        except Exception:
            _druha = False
    return _druha


def chtena_karta():
    return "CUDA1" if druha_karta() and not hra_bezi() else None


def konflikt():
    return comfy_pocita() if chtena_karta() is None else False


def comfy_pocita():
    try:
        with urllib.request.urlopen(COMFY + "/queue", timeout=3) as r:
            q = json.load(r)
        return bool(q.get("queue_running") or q.get("queue_pending"))
    except Exception:
        return False


def _zdravy():
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{PORT}/health", timeout=2) as r:
            return json.load(r).get("status") == "ok"
    except Exception:
        return False


def zastav(duvod="na pokyn"):
    global _proc, _model
    with _zamek:
        if _bezi():
            LOG(f"chat: vypínám {_model} (PID {_proc.pid}) — {duvod}")
            _proc.terminate()
            try:
                _proc.wait(timeout=15)
            except subprocess.TimeoutExpired:
                _proc.kill()
                _proc.wait(timeout=10)
        _proc = None
        _model = None


def spust(model_id, limit_s=600):
    global _nacita, _nacita_od
    if model_id not in MODELY:
        return False, "neznámý model"
    with _zamek:
        _nacita, _nacita_od = model_id, time.time()
        try:
            return _spust(model_id, limit_s)
        finally:
            _nacita = None


def priprav(model_id):
    if model_id not in MODELY or konflikt() or (_bezi() and _model == model_id) or _nacita:
        return
    threading.Thread(target=spust, args=(model_id,), name="chat-priprav", daemon=True).start()


def _spust(model_id, limit_s):
    global _proc, _model, _posledni, _karta
    if True:
        _posledni = time.time()
        karta = chtena_karta()
        if _bezi() and _model == model_id and _karta == karta and _zdravy():
            return True, "běží"
        zastav("přepnutí modelu" if _model != model_id else "přepnutí karty")
        cesta = _cesta(model_id)
        if not LLAMA or not os.path.isfile(LLAMA):
            return False, ("Na počítači chybí llama-server (llama.cpp) — nastav ho v configu serveru "
                           "(chat.llama_server) nebo ho dej do PATH.")
        if not MODELY_DIR or not os.path.isfile(cesta):
            return False, (f"Model {MODELY[model_id]['nazev']} na počítači není — stáhni ho do složky modelů chatu "
                           "(config chat.modely_dir, výchozí <models>/LLM).")
        args = [LLAMA, "-m", cesta, "-ngl", "999", "--cpu-moe", "-c", str(KONTEXT),
                "--port", str(PORT), "--host", "127.0.0.1", "--jinja", "-fa", "on", "--parallel", "1"]
        if karta:
            args += ["--device", karta]
        env = dict(os.environ, CUDA_DEVICE_ORDER="PCI_BUS_ID")
        os.makedirs(os.path.dirname(LOG_SOUBOR), exist_ok=True)
        log = open(LOG_SOUBOR, "ab")
        _proc = subprocess.Popen(args, stdout=log, stderr=subprocess.STDOUT, env=env,
                                 creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        _model, _karta = model_id, karta
        LOG(f"chat: spouštím {model_id} (PID {_proc.pid}, karta {karta or 'výchozí'})")
        konec = time.time() + limit_s
        while time.time() < konec:
            if not _bezi():
                _proc, _model = None, None
                return False, "model se nespustil (málo paměti?)"
            if _zdravy():
                LOG(f"chat: {model_id} připraven")
                _posledni = time.time()
                return True, "spuštěn"
            time.sleep(1)
        zastav("nenaběhl včas")
        return False, "model se nenačetl včas"


def stav():
    return {
        "modely": [{"id": k, "nazev": v["nazev"], "popis": v["popis"], "na_pocitaci": os.path.isfile(_cesta(k))}
                   for k, v in MODELY.items()],
        "bezi": _model if _bezi() else None,
        "pocitac_generuje": konflikt(),
    }


def _hlidej():
    while True:
        time.sleep(5)
        try:
            if not _bezi():
                continue
            if _karta and hra_bezi():
                zastav("hra běží, uvolňuji druhou kartu")
            elif _karta is None and comfy_pocita():
                zastav("ComfyUI generuje, uvolňuji grafiku")
            elif NECINNOST_S and time.time() - _posledni > NECINNOST_S:
                zastav("nečinnost")
        except Exception as e:
            LOG(f"chat: hlídač {e!r}")


def spust_hlidace():
    global _hlidac
    if _hlidac is None:
        _hlidac = threading.Thread(target=_hlidej, name="chat-hlidac", daemon=True)
        _hlidac.start()







class Uloha:
    def __init__(self):
        self.radky = []
        self.hotovo = False
        self.zrusit = False
        self.cas = time.time()
        self.podminka = threading.Condition()

    def pridej(self, radek):
        if self.zrusit:
            raise InterruptedError("zrušeno")
        with self.podminka:
            self.radky.append(radek)
            self.podminka.notify_all()

    def dokonci(self):
        with self.podminka:
            self.hotovo = True
            self.cas = time.time()
            self.podminka.notify_all()


_ulohy = {}
_ulohy_zamek = threading.Lock()
ULOHA_DRZET_S = 2 * 3600


def zaloz_ulohu(telo):
    uid = f"u{int(time.time() * 1000)}_{os.getpid() % 1000}"
    u = Uloha()
    with _ulohy_zamek:
        for k in [k for k, v in _ulohy.items() if v.hotovo and time.time() - v.cas > ULOHA_DRZET_S]:
            del _ulohy[k]
        _ulohy[uid] = u

    def beh():
        try:
            odpovez(telo, u.pridej)
        except InterruptedError:
            LOG("chat: odpověď zrušena")
        except Exception as e:
            LOG(f"chat CHYBA: {e!r}")
            try:
                u.radky.append({"chyba": f"chat selhal: {e}"[:300]})
            except Exception:
                pass
        finally:
            u.dokonci()
    threading.Thread(target=beh, name=f"chat-{uid}", daemon=True).start()
    return uid


def cti_ulohu(uid, od, zapis):
    u = _ulohy.get(uid)
    if u is None:
        return False
    i = max(0, od)
    while True:
        with u.podminka:
            while i >= len(u.radky) and not u.hotovo:
                u.podminka.wait(15)
                if i >= len(u.radky) and not u.hotovo:
                    break
            nove = u.radky[i:]
            hotovo = u.hotovo and i + len(nove) >= len(u.radky)
        if not nove and not hotovo:
            zapis({"ping": True})
        for r in nove:
            zapis(r)
        i += len(nove)
        if hotovo:
            return True


def zrus_ulohu(uid):
    u = _ulohy.get(uid)
    if u is not None and not u.hotovo:
        u.zrusit = True


def odpovez(telo, zapis):
    global _posledni
    model_id = telo.get("model") if telo.get("model") in MODELY else "gemma"
    zpravy = []

    system = (ZAKLAD_POKYNU + "\n\n" + str(telo.get("system") or "").strip()[:8000]).strip()
    zpravy.append({"role": "system", "content": system})
    for z in (telo.get("zpravy") or [])[-60:]:
        role = z.get("role")
        obsah = str(z.get("obsah") or "")
        if role in ("user", "assistant") and obsah:
            zpravy.append({"role": role, "content": obsah[:40000]})
    if not zpravy or zpravy[-1]["role"] != "user":
        zapis({"chyba": "chybí zpráva"})
        return
    if konflikt():
        zapis({"chyba": "Počítač právě generuje obrázek nebo video. Chat počká, až doběhne."})
        return
    if not (_bezi() and _model == model_id and not _nacita):
        zapis({"stav": "spoustim", "model": model_id, "s": 0})

        hotovo = threading.Event()
        vysledek = {}

        def nacti():
            vysledek["ok"], vysledek["zprava"] = spust(model_id)
            hotovo.set()
        threading.Thread(target=nacti, name="chat-nacti", daemon=True).start()
        zacatek = time.time()
        while not hotovo.wait(3):
            zapis({"stav": "spoustim", "model": model_id, "s": int(time.time() - zacatek)})
        ok, zprava = vysledek["ok"], vysledek["zprava"]
    else:
        ok, zprava = spust(model_id)
    if not ok:
        zapis({"chyba": zprava})
        return
    web = telo.get("web", True) is not False
    if web:
        zpravy[0]["content"] += "\n\n" + POKYN_WEB.format(datum=time.strftime("%d. %m. %Y"))
    data = {
        "messages": zpravy, "stream": True, "max_tokens": MAX_TOKENU,
        "temperature": float(telo.get("teplota") or 0.8),
        "chat_template_kwargs": {"enable_thinking": bool(telo.get("premyslet"))},
        "timings_per_token": False,
    }
    if web:
        data["tools"] = NASTROJE
    tok_s = 0.0


    for kolo in range(KOL_NASTROJU + 1):
        if kolo == KOL_NASTROJU:
            data.pop("tools", None)
        text, volani, tok_s = _jedno_kolo(data, zapis, tok_s)
        if not volani:
            break
        zpravy.append({"role": "assistant", "content": text or None, "tool_calls": [
            {"id": v["id"], "type": "function", "function": {"name": v["jmeno"], "arguments": v["argumenty"]}}
            for v in volani]})
        for v in volani:
            zpravy.append({"role": "tool", "tool_call_id": v["id"], "content": _proved(v, zapis)})
    _posledni = time.time()
    zapis({"konec": True, "tok_s": tok_s, "model": model_id})


def _jedno_kolo(data, zapis, tok_s):
    global _posledni
    req = urllib.request.Request(f"http://127.0.0.1:{PORT}/v1/chat/completions", json.dumps(data).encode("utf-8"),
                                 {"Content-Type": "application/json"})
    text = []
    volani = {}
    with urllib.request.urlopen(req, timeout=600) as r:
        for radek in r:
            _posledni = time.time()
            radek = radek.decode("utf-8", "replace").strip()
            if not radek.startswith("data:"):
                continue
            obsah = radek[5:].strip()
            if obsah == "[DONE]":
                break
            try:
                kus = json.loads(obsah)
            except ValueError:
                continue
            if kus.get("timings"):
                tok_s = round(kus["timings"].get("predicted_per_second") or 0.0, 1)
            for volba in kus.get("choices") or []:
                d = volba.get("delta") or {}
                if d.get("reasoning_content"):
                    zapis({"r": d["reasoning_content"]})
                if d.get("content"):
                    text.append(d["content"])
                    zapis({"t": d["content"]})
                for tc in d.get("tool_calls") or []:
                    v = volani.setdefault(tc.get("index", 0), {"id": "", "jmeno": "", "argumenty": ""})
                    v["id"] = tc.get("id") or v["id"]
                    f = tc.get("function") or {}
                    v["jmeno"] = f.get("name") or v["jmeno"]
                    v["argumenty"] += f.get("arguments") or ""
    seznam = [v for _, v in sorted(volani.items()) if v["jmeno"]]
    for i, v in enumerate(seznam):
        v["id"] = v["id"] or f"nastroj_{int(time.time())}_{i}"
    return "".join(text), seznam, tok_s


def _proved(v, zapis):
    import web_hledani
    try:
        arg = json.loads(v["argumenty"] or "{}")
    except ValueError:
        arg = {}
    try:
        if v["jmeno"] == "web_hledat":
            dotaz = str(arg.get("dotaz") or arg.get("query") or "").strip()
            zapis({"nastroj": "hledat", "popis": dotaz})
            LOG(f"chat: hledám „{dotaz}“")
            vysledky = web_hledani.hledej(dotaz)
            return json.dumps({"vysledky": vysledky} if vysledky else {"vysledky": [], "poznamka": "nic nenalezeno"},
                              ensure_ascii=False)
        if v["jmeno"] == "otevri_stranku":
            url = str(arg.get("url") or "").strip()
            zapis({"nastroj": "cist", "popis": url})
            LOG(f"chat: čtu {url}")
            return json.dumps(web_hledani.stranka(url), ensure_ascii=False)
        return json.dumps({"chyba": f"neznámý nástroj {v['jmeno']}"}, ensure_ascii=False)
    except Exception as e:
        return json.dumps({"chyba": f"{e}"[:300]}, ensure_ascii=False)
