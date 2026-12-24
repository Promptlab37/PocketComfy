import base64
import json
import os
import re
import subprocess
import threading
import time
import urllib.error
import urllib.request

import llama_program

try:
    import psutil
except ImportError:
    psutil = None

LOG = print
NECINNOST_S = 12
NABEH_S = 240
ODPOVED_S = 420
MAX_TOKENU = 12000
VOLNO_MIB = 20500
SLOZKA = "pisatel"
MODEL = "Qwen3.8-27B-UD-Q4_K_XL.gguf"
MMPROJ = "Qwen3.8-27B-mmproj-F16.gguf"
_karta = {}
POKUSU_JSON = 4
REZERVA_ADAPTERU_MIB = 256
PAMET_KRATCE_S = 60
HRA_PROCESY = ()
HRA_HLASKA = "na počítači běží hra, místní model se teď nespustí (grafiku má hra)"
STAV_DIR = None
SOUBOR_PID = "mistni_pisar.json"
SOUBOR_LOGU = "mistni_pisar.log"

_zamek = threading.Lock()
_beh = {"proc": None, "naposledy": 0.0, "pracuje": False, "comfy": None, "adapter": False, "log": None, "zrus": None}

SYSTEM_ROZBOR = "You turn a film screenplay"
POCET_OKEN = ('{\n  "panels_on_sheet": how many numbered panels the storyboard sheet has - count them first,\n  "title":')
PRAVIDLA_ROZBORU = """- Number of windows: when the screenplay has as many numbered parts as the sheet has panels, or more parts, every numbered part
  is one window - never join two numbered parts. When the screenplay has fewer parts than the sheet has panels, one part covers
  several consecutive panels: split it, look who is in each panel and who speaks, and give every line and sentence to the panel
  that shows it, so that there are exactly "panels_on_sheet" windows.
- A line is "dialogue" only when a person of the film says it in that window. Quoted words inside a note, a description, a
  title or an instruction for the editor (for example a passage to be added from an interview) are not dialogue.
- Character names: the name written in front of the spoken line (NOVAK -> Novak, even when the cast list says Petr Novak)."""
SYSTEM_NAVRH = "You are a film director writing a shot list"
PRAVIDLA_NAVRHU = (
    "\nOrder: go through the story sentence by sentence and keep exactly its order of events and lines. Nobody talks to a person "
    "who has not arrived yet, a question comes before its answer, and a reaction comes after the thing it reacts to. Keep each spoken "
    "line in the shot where the story puts it. The title is in the language of the story.")
UDALOSTI = (
    "\n\nDo not write the shot list yet. First write only the order of events of the story as a short numbered list, one event per line, in the "
    "order in which they really happen: who arrives, who asks what, who answers (with the exact spoken line when the story gives one), who "
    "notices what, who reacts. When the story only reports that somebody asks or says something without a quotation, give it as an event "
    "without a line. Last line: TITLE = a short title in the language of the story.")
CISLA_LISTU = ("It is a layout plan, not a frame of the video: the panel numbers printed in the corners and the borders between "
               "the panels are left out, and every shot fills the whole clean frame.")
DODATEK_PROMPTU = (
    "\n\nBefore you answer, check every spoken line in detailed_description: the words right before <d> name the speaker with "
    "both tags, `<Subject K> (Sx) ... says, <d>[Language] ...</d>` (for a voice without a subject `the voice (Sx) says, <d>`), "
    "in every shot and for every line. No quotation marks anywhere outside <d>. Describe sounds in English. Never write "
    "\"until the shot ends\" or \"until the cut\".\n"
    "Direct every shot that has a line like this: the speaker starts the line right at the beginning of the shot, so write the "
    "line first; a bow, a step, a laugh or the reaction of the others comes while the line is spoken or after it. Someone who talks to another person in "
    "the shot is turned toward that person and seen in three-quarter profile: write `in three-quarter profile, turned to "
    "<Subject K>, eyes on <Subject K>`. Only a line that the screenplay addresses to the audience is spoken to the camera.")


def nastaveni(cfg):
    n = (cfg or {}).get("mistni_pisar")
    n = dict(n) if isinstance(n, dict) else {}
    for d in llama_program.slozky_modelu(cfg):
        for klic, jmeno in (("model", MODEL), ("mmproj", MMPROJ)):
            p = os.path.join(d, SLOZKA, jmeno)
            if not n.get(klic) and os.path.isfile(p):
                n[klic] = p
    if n.get("adapter_storyboard_pouzit") is not True and str(n.get("adapter_storyboard_pouzit")).strip().lower() not in ("1", "true", "ano"):
        n["adapter_storyboard"] = ""
    if not n.get("llama_server"):
        n["llama_server"] = llama_program.stazeny(cfg) or llama_program.najdi(cfg)
    return n


def _pamet_karty(potreba=VOLNO_MIB):
    kdy = _karta.get("kdy")
    if "mib" in _karta and (kdy is None or time.time() - kdy < PAMET_KRATCE_S):
        return _karta["mib"]
    mib = _nvidia("memory.total")
    _karta["mib"] = mib
    if mib is None or mib < potreba:
        _karta["kdy"] = time.time()
    else:
        _karta.pop("kdy", None)
    return mib


def zapnuty(cfg):
    if (cfg or {}).get("pisar") == "claude":
        return False
    return dostupnost(cfg)[0]


def stazeny(cfg):
    n = nastaveni(cfg)
    return all(os.path.isfile(str(n.get(k) or "")) for k in ("llama_server", "model", "mmproj"))


def dostupnost(cfg):
    n = nastaveni(cfg)
    if not all(os.path.isfile(str(n.get(k) or "")) for k in ("model", "mmproj")):
        return False, "Místní model není stažený. Stáhni ho na stránce Modely (Pisatel filmu)."
    if not os.path.isfile(str(n.get("llama_server") or "")):
        return False, "Chybí program llama-server. Stáhni Pisatele filmu znovu na stránce Modely."
    potreba = int(n.get("volno_mib") or VOLNO_MIB)
    mib = _pamet_karty(potreba)
    if mib is None:
        return False, DUVOD_PAMET_NEZNAMA
    if mib < potreba:
        return False, DUVOD_PAMET % (mib // 1024, round(potreba / 1024))
    return True, ""


DUVOD_PAMET = "Grafická karta má málo paměti (%d GB, model potřebuje asi %d GB)."
DUVOD_PAMET_NEZNAMA = "Paměť grafické karty nejde zjistit (chybí nvidia-smi), místní model se nezapne."


def stav(cfg):
    jmeno = os.path.splitext(os.path.basename(str(nastaveni(cfg).get("model") or "")))[0]
    return {"nainstalovany": True, "prihlaseny": True, "verze": jmeno, "ok": True, "mistni": True,
            "hlaska": "Píše místní model na tvé grafice (" + jmeno + ")."}


def _volna_grafika():
    return _nvidia("memory.free")


def _nvidia(udaj):
    try:
        r = subprocess.run(["nvidia-smi", "--query-gpu=" + udaj, "--format=csv,noheader,nounits"], capture_output=True,
                           text=True, timeout=15, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        return max(int(x) for x in r.stdout.split())
    except Exception:
        return None


def _comfy_pracuje(url):
    if not url:
        return False
    try:
        with urllib.request.urlopen(url.rstrip("/") + "/queue", timeout=4) as r:
            q = json.load(r)
        return bool(q.get("queue_running") or q.get("queue_pending"))
    except Exception:
        return False


def _uvolni_comfy(url):
    try:
        telo = json.dumps({"unload_models": True, "free_memory": True}).encode()
        urllib.request.urlopen(urllib.request.Request(url.rstrip("/") + "/free", telo, {"Content-Type": "application/json"}), timeout=15).read()
    except Exception:
        pass


def _stav_dir():
    return STAV_DIR or os.environ.get("POCKETCOMFY_STAV_DIR") or os.path.join(os.path.expanduser("~"), ".pocketcomfy")


def _zapis_pid(proc, prikaz):
    pid = getattr(proc, "pid", None)
    if not isinstance(pid, int):
        return
    try:
        od = psutil.Process(pid).create_time() if psutil else 0
        os.makedirs(_stav_dir(), exist_ok=True)
        with open(os.path.join(_stav_dir(), SOUBOR_PID), "w", encoding="utf-8") as f:
            json.dump({"pid": pid, "prikaz": [str(x) for x in prikaz], "od": od}, f)
    except Exception as e:
        LOG(f"místní pisatel: číslo procesu se nepodařilo zapsat ({e!r})")


def _smaz_pid():
    try:
        os.remove(os.path.join(_stav_dir(), SOUBOR_PID))
    except OSError:
        pass


def uklid_po_padu():
    cesta = os.path.join(_stav_dir(), SOUBOR_PID)
    try:
        with open(cesta, encoding="utf-8") as f:
            z = json.load(f)
    except (OSError, ValueError):
        return False
    vlastni = _beh["proc"]
    if vlastni is not None and getattr(vlastni, "pid", None) == z.get("pid"):
        return False
    ukonceno = False
    try:
        if psutil and isinstance(z.get("pid"), int) and isinstance(z.get("prikaz"), list) and z["prikaz"]:
            p = psutil.Process(z["pid"])
            if p.cmdline() == z["prikaz"] and abs(p.create_time() - float(z.get("od") or 0)) < 2:
                p.kill()
                p.wait(timeout=15)
                ukonceno = True
                LOG(f"místní pisatel: po minulém běhu serveru zůstal model (PID {z['pid']}), ukončen, grafika volná")
            else:
                LOG(f"místní pisatel: PID {z['pid']} ze záznamu už patří jinému procesu, nechávám ho být")
    except Exception as e:
        if psutil is None or not isinstance(e, psutil.NoSuchProcess):
            LOG(f"místní pisatel: osiřelý proces nejde ověřit ({e!r}), nechávám ho být")
    _smaz_pid()
    return ukonceno


def _hra_bezi(n):
    soubor = str(n.get("hra_soubor") or os.environ.get("POCKETCOMFY_HRA_SOUBOR") or "")
    if soubor and os.path.exists(soubor):
        return True
    procesy = n.get("hra_procesy") if isinstance(n.get("hra_procesy"), list) else HRA_PROCESY
    jmena = {str(x).lower() for x in procesy if x}
    if not jmena or psutil is None:
        return False
    try:
        return any((p.info.get("name") or "").lower() in jmena for p in psutil.process_iter(["name"]))
    except Exception:
        return False


def _konec_logu(radku=12):
    try:
        with open(os.path.join(_stav_dir(), SOUBOR_LOGU), "rb") as f:
            f.seek(0, os.SEEK_END)
            f.seek(max(0, f.tell() - 6000))
            text = f.read().decode("utf-8", "replace")
        return " | ".join(x.strip() for x in text.splitlines()[-radku:] if x.strip())
    except OSError:
        return ""


def vypni():
    p = _beh["proc"]
    _beh["proc"] = None
    if p is not None and p.poll() is None:
        p.kill()
        try:
            p.wait(timeout=15)
        except Exception:
            pass
        LOG("místní pisatel: model vypnutý, grafika volná")
    if p is not None:
        _smaz_pid()
    log, _beh["log"] = _beh.get("log"), None
    if log is not None:
        try:
            log.close()
        except Exception:
            pass


def uvolni(cekat_s=20):
    if not _zamek.acquire(timeout=cekat_s):
        return False
    try:
        vypni()
    finally:
        _zamek.release()
    return True


def prerus(zruseno):
    p = _beh["proc"]
    if _beh.get("zrus") is zruseno and _beh["pracuje"] and p is not None and p.poll() is None:
        p.kill()
        LOG("místní model: dotaz zrušen, model vypnutý")
        return True
    return False


def _hlidka(proc):
    while _beh["proc"] is proc and proc.poll() is None:
        if not _beh["pracuje"] and (time.time() - _beh["naposledy"] > NECINNOST_S or _comfy_pracuje(_beh["comfy"])):
            with _zamek:
                if not _beh["pracuje"] and _beh["proc"] is proc:
                    vypni()
            return
        time.sleep(1)


def _zivy(port):
    try:
        with urllib.request.urlopen(f"http://127.0.0.1:{port}/health", timeout=2) as r:
            return r.status == 200
    except Exception:
        return False


def adapter(cfg):
    p = str(nastaveni(cfg).get("adapter_storyboard") or "")
    return p if p and os.path.isfile(p) else ""


def _prikaz(n, port, s_adapterem=False):
    p = [n["llama_server"], "-m", n["model"], "--mmproj", n["mmproj"], "-ngl", "999", "-c", str(int(n.get("kontext") or 32768)),
         "-np", "1", "--jinja", "-fa", "on", "--host", "127.0.0.1", "--port", str(port)]
    if s_adapterem:
        p += ["--lora", str(n["adapter_storyboard"]), "--lora-init-without-apply"]
    return p


def _nahod(n, comfy_url, adapter=False):
    port = int(n.get("port") or 8415)
    if adapter and not os.path.isfile(str(n.get("adapter_storyboard") or "")):
        return "na počítači chybí adaptér místního modelu"
    if _beh["proc"] is not None and _beh["proc"].poll() is None and _zivy(port) and (_beh.get("adapter") or not adapter):
        return None
    vypni()
    if _hra_bezi(n):
        return HRA_HLASKA
    if _comfy_pracuje(comfy_url):
        return "grafika teď generuje v ComfyUI"
    potreba = _potreba(n, adapter)
    volno = _volna_grafika()
    if volno is not None and volno < potreba and comfy_url:
        _uvolni_comfy(comfy_url)
        for _ in range(20):
            time.sleep(1)
            volno = _volna_grafika()
            if volno is None or volno >= potreba:
                break
    if volno is not None and volno < potreba:
        return f"na grafice je volných jen {volno / 1024:.1f} GB, model potřebuje {potreba / 1024:.1f} GB"
    prikaz = _prikaz(n, port, adapter)
    log = _otevri_log()
    proc = subprocess.Popen(
        prikaz, stdin=subprocess.DEVNULL, stdout=log or subprocess.DEVNULL, stderr=subprocess.STDOUT if log else subprocess.DEVNULL,
        creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    _beh.update(proc=proc, naposledy=time.time(), adapter=bool(adapter), log=log)
    _zapis_pid(proc, prikaz)
    konec = time.time() + NABEH_S
    while time.time() < konec:
        if proc.poll() is not None:
            vypni()
            LOG("místní pisatel: model se nenačetl" + (" s adaptérem" if adapter else "") + "; konec výpisu llama-serveru: "
                + (_konec_logu() or "(prázdný)"))
            return "místní model se nepodařilo načíst"
        if _zivy(port):
            threading.Thread(target=_hlidka, args=(proc,), daemon=True).start()
            return None
        time.sleep(0.5)
    vypni()
    LOG("místní pisatel: model nenaběhl včas; konec výpisu llama-serveru: " + (_konec_logu() or "(prázdný)"))
    return "místní model nenaběhl včas"


def _potreba(n, adapter=False):
    potreba = int(n.get("volno_mib") or VOLNO_MIB)
    if adapter:
        try:
            potreba += -(-os.path.getsize(str(n.get("adapter_storyboard") or "")) // (1024 * 1024)) + REZERVA_ADAPTERU_MIB
        except OSError:
            pass
    return potreba


def _otevri_log():
    try:
        os.makedirs(_stav_dir(), exist_ok=True)
        return open(os.path.join(_stav_dir(), SOUBOR_LOGU), "wb")
    except OSError:
        return None


def uprav_system(system):
    if system.lstrip().startswith(SYSTEM_NAVRH):
        return system + PRAVIDLA_NAVRHU
    if not system.lstrip().startswith(SYSTEM_ROZBOR):
        return system
    system = system.replace('{\n  "title":', POCET_OKEN, 1)
    return system.replace("\nRules:\n", "\nRules:\n" + PRAVIDLA_ROZBORU + "\n", 1)


SYSTEM_HLAVY = "Picture 1 is a storyboard sheet with numbered panels."
TVAR_HLAV = re.compile(r'\{"heads": \[.*?\]\}\s*x, y = .*?\(0\.\.1\)\.', re.S)


def system_hlav(system):
    return TVAR_HLAV.sub('{"heads": [{"panel": 1, "name": "the character\'s name exactly as given", "bbox_2d": [x1, y1, x2, y2]}]}\n\n'
                         "bbox_2d = a box around the WHOLE head (hair, face, beard, glasses, ears) on Picture 1: left, top, right, bottom "
                         "in the 0-1000 coordinates of the whole storyboard picture. Go panel by panel, in panel order, and list every clearly "
                         "visible head. The sheet also shows people who are NOT among the named characters (a reporter, an interviewer, a "
                         "king, soldiers, a crowd): for them write \"name\": \"other\". First read in the screenplay who is in that panel and "
                         "who speaks; a similar beard or hair colour is not enough.", system, count=1)


def hlavy_pro_appku(text):
    hlavy = []
    for m in re.finditer(r'"panel":\s*(\d+)\s*,\s*"name":\s*"([^"]+)"\s*,\s*"bbox_2d":\s*\[\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)', text):
        x1, y1, x2, y2 = (min(1.0, int(v) / 1000) for v in m.groups()[2:])
        if x2 > x1 and y2 > y1:
            hlavy.append({"panel": int(m.group(1)), "name": m.group(2), "x": round(x1, 4), "y": round(y1, 4), "w": round(x2 - x1, 4), "h": round(y2 - y1, 4)})
    return json.dumps({"heads": hlavy}, ensure_ascii=False) if hlavy else text


def _cista(t):
    return " ".join(re.sub(r"^\s*\[[^\]]+\]\s*", "", t).split())


def repliky_zadani(zadani):
    mluvci = {}
    for radek in zadani.splitlines():
        for m in re.finditer(r"\((S\d+)\)(?:(?!\(S\d+\)).)*?<d>(.*?)</d>", radek):
            mluvci.setdefault(_cista(m.group(2)), m.group(1))
    return mluvci


def oprav_prompt(text, zadani):
    mluvci = repliky_zadani(zadani)
    casti = re.split(r"(<d>.*?</d>)", text, flags=re.S)
    subjekt = {}
    for m in re.finditer(r"(<Subject \d+>) \((S\d+)\)", text):
        subjekt.setdefault(m.group(2), m.group(1))
    for i in range(1, len(casti), 2):
        sx = mluvci.get(_cista(casti[i][3:-4]))
        if not sx:
            continue
        pred = casti[i - 1]
        zacatek = max(pred.rfind("[Shot "), 0)
        usek = pred[zacatek:]
        posledni = re.findall(r"\((S\d+)\)", usek)
        if posledni and posledni[-1] == sx:
            continue
        osoby = list(re.finditer(r"<Subject \d+>(?! \(S\d+\))", usek))
        spravna = [o for o in osoby if o.group(0) == subjekt.get(sx)]
        if spravna:
            k = zacatek + spravna[-1].end()
            novy = pred[:k] + f" ({sx})" + pred[k:]
            if re.findall(r"\((S\d+)\)", novy[zacatek:])[-1] == sx:
                casti[i - 1] = novy
                continue
        kdo = subjekt.get(sx) or (osoby[-1].group(0) if osoby and not subjekt else "")
        casti[i - 1] = pred.rstrip() + " " + (f"{kdo} ({sx}) says: " if kdo else f"({sx}) ")
    for i in range(0, len(casti), 2):
        casti[i] = re.sub(r"[“”„«»]", "", re.sub(r"(?<![\w\d])\"([^\"\n]{1,200})\"", r"\1", casti[i]))
        casti[i] = re.sub(r"\b(?:9:16|16:9|1:1)\b", lambda p: {"9:16": "vertical", "16:9": "horizontal", "1:1": "square"}[p.group(0)],
                          re.sub(r",?\s+in an? (?:9:16|16:9|1:1) (?:aspect ratio|format|frame)", "", casti[i]))
    text = "".join(casti)
    if CISLA_LISTU not in text:
        text = re.sub(r"(?m)^(<Picture 1> (?:is|shows|serves)[^\n]*storyboard[^\n]*?)[ \t]*$", r"\1 " + CISLA_LISTU, text, count=1)
    return re.sub(r",?\s+until the (?:end of the )?(?:shot|cut)(?: ends)?(?=[.,;])", "", text)


def pocet_casti(zadani):
    cisla = [int(x) for x in re.findall(r"(?im)^\W*(?:OKNO|SC[ÉE]NA|PANEL|Z[ÁA]B[ĚE]R|SHOT|SCENE|WINDOW)\s+(\d{1,2})\b", zadani)]
    return len(cisla) if cisla and cisla == list(range(1, len(cisla) + 1)) else 0


def _okna(text):
    try:
        return len(json.loads(text[text.index("{"):text.rindex("}") + 1])["windows"])
    except Exception:
        return -1


def _mime(data):
    return "image/png" if data[:4] == b"\x89PNG" else "image/webp" if data[8:12] == b"WEBP" else "image/jpeg"


def _zeptej(port, zpravy):
    telo = {"messages": zpravy, "temperature": 0, "max_tokens": MAX_TOKENU, "chat_template_kwargs": {"enable_thinking": False}}
    req = urllib.request.Request(f"http://127.0.0.1:{port}/v1/chat/completions", json.dumps(telo).encode(), {"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=ODPOVED_S) as r:
        o = json.load(r)["choices"][0]
    return re.sub(r"<think>.*?</think>", "", o["message"].get("content") or "", flags=re.S).strip(), o.get("finish_reason")


def _zeptej_json(port, telo, limit_s=ODPOVED_S):
    req = urllib.request.Request(f"http://127.0.0.1:{port}/v1/chat/completions", json.dumps(telo).encode(), {"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=limit_s) as r:
        o = json.load(r)["choices"][0]
    return o["message"].get("content") or "", o.get("finish_reason")


class KonecnaVyhrada(str):
    pass


def _neuspech(duvod, chyba, **dalsi):
    return dict({"ok": False, "duvod": duvod, "chyba": chyba}, **dalsi)


def json_dotaz(system, obsah, schema, cfg, comfy_url, adapter=False, max_tokenu=6000, kontrola=None, nacti_adapter=False,
               zruseno=None, konec=None, pri_startu=None):
    n = nastaveni(cfg)
    zrus = zruseno or (lambda: False)

    def zbyva():
        return None if konec is None else konec - time.time()

    while not _zamek.acquire(timeout=0.5):
        if zrus():
            return _neuspech("zruseno", "zrušeno")
        if konec is not None and zbyva() <= 0:
            return _neuspech("cas", "místní model je zaneprázdněný jinou prací déle, než je časový strop kroku")
    try:
        _beh.update(pracuje=True, comfy=comfy_url, zrus=zruseno)
        try:
            if zrus():
                return _neuspech("zruseno", "zrušeno")
            if pri_startu:
                pri_startu()
            ma_adapter = os.path.isfile(str(n.get("adapter_storyboard") or ""))
            chyba = _nahod(n, comfy_url, adapter=adapter or (nacti_adapter and ma_adapter))
            if chyba:
                return _neuspech("grafika", chyba)
            t0 = time.time()
            port = int(n.get("port") or 8415)
            vyhrada = "odpověď není platný JSON"
            for k in range(POKUSU_JSON):
                if zrus():
                    return _neuspech("zruseno", "zrušeno")
                limit = ODPOVED_S
                if konec is not None:
                    if zbyva() < 5:
                        LOG(f"místní model: časový strop kroku vypršel před pokusem {k + 1} (poslední výhrada: {vyhrada})")
                        return _neuspech("cas", "místní model nestihl odpovědět v časovém stropu kroku")
                    limit = min(ODPOVED_S, zbyva())
                telo = {"messages": [{"role": "system", "content": system}, {"role": "user", "content": obsah}],
                        "temperature": 0.25 * k, "seed": 7 + k, "max_tokens": int(max_tokenu),
                        "chat_template_kwargs": {"enable_thinking": False},
                        "response_format": {"type": "json_schema", "json_schema": {"name": "o", "strict": True, "schema": schema}}}
                if _beh.get("adapter"):
                    telo["lora"] = [{"id": 0, "scale": 1.0 if adapter else 0.0}]
                text, _ = _zeptej_json(port, telo, limit)
                try:
                    data = json.loads(text)
                except (ValueError, TypeError):
                    vyhrada = "odpověď není platný JSON"
                    LOG(f"místní model: neúplný JSON, pokus {k + 1}")
                    continue
                vyhrada = kontrola(data) if kontrola else None
                if not vyhrada:
                    s = round(time.time() - t0, 1)
                    LOG(f"místní model: JSON ({len(text)} znaků) za {s} s, pokus {k + 1}")
                    return {"ok": True, "data": data, "s": s}
                LOG(f"místní model: {vyhrada}, pokus {k + 1}")
                if isinstance(vyhrada, KonecnaVyhrada):
                    break
            return _neuspech("kontrola", f"místní model nedal použitelnou odpověď ({vyhrada})", vyhrada=vyhrada)
        except urllib.error.HTTPError as e:
            if zrus():
                vypni()
                return _neuspech("zruseno", "zrušeno")
            try:
                odpoved = e.read()[:2000].decode("utf-8", "replace")
            except Exception:
                odpoved = ""
            LOG(f"místní model: llama-server odmítl požadavek, HTTP {e.code}: {' '.join(odpoved.split())}; konec výpisu: {_konec_logu(6)}")
            return _neuspech("model", f"místní model požadavek odmítl (HTTP {e.code})")
        except Exception as e:
            if zrus():
                vypni()
                return _neuspech("zruseno", "zrušeno")
            if konec is not None and zbyva() <= 1:
                LOG(f"místní model: časový strop kroku vypršel uprostřed odpovědi ({e!r})")
                return _neuspech("cas", "místní model nestihl odpovědět v časovém stropu kroku")
            LOG(f"místní model: {e!r}; konec výpisu llama-serveru: {_konec_logu(6)}")
            return _neuspech("model", f"místní model neodpověděl ({e.__class__.__name__})")
        finally:
            _beh.update(pracuje=False, naposledy=time.time(), zrus=None)
    finally:
        _zamek.release()


def pis(system, zadani, obrazky, psani_promptu, cfg, comfy_url):
    n = nastaveni(cfg)
    with _zamek:
        _beh.update(pracuje=True, comfy=comfy_url)
        try:
            chyba = _nahod(n, comfy_url)
            if chyba:
                return {"ok": False, "chyba": chyba}
            t0 = time.time()
            obsah = []
            for i, data in enumerate(obrazky, 1):
                obsah += [{"type": "text", "text": f"Picture {i}:"},
                          {"type": "image_url", "image_url": {"url": f"data:{_mime(data)};base64," + base64.b64encode(data).decode()}}]
            konec = "\n\nReply with ONLY the requested output text: no preface, no explanation, no Markdown code fences."
            obsah.append({"type": "text", "text": zadani + (DODATEK_PROMPTU if psani_promptu else "") + konec})
            hledat_hlavy = system.lstrip().startswith(SYSTEM_HLAVY)
            zpravy = [{"role": "system", "content": system_hlav(system) if hledat_hlavy else uprav_system(system)},
{"role": "user", "content": obsah}]
            port = int(n.get("port") or 8415)
            if system.lstrip().startswith(SYSTEM_NAVRH):
                puvodni = obsah[-1]["text"]
                obsah[-1]["text"] = puvodni[:-len(konec)] + UDALOSTI
                osnova, _ = _zeptej(port, zpravy)
                obsah[-1]["text"] = puvodni[:-len(konec)] + "\n\nOrder of events and lines (follow it exactly):\n" + osnova + konec
            text, duvod = _zeptej(port, zpravy)
            rozbor =system.lstrip().startswith(SYSTEM_ROZBOR)
            ma_byt = pocet_casti(zadani) if rozbor else 0
            if rozbor and (_okna(text) < 0 or 0 <= _okna(text) < ma_byt):
                LOG(f"místní pisatel: oken {_okna(text)}, scénář má {ma_byt} — ptám se znovu")
                zpravy[1]["content"][-1]["text"] += (f"\n\nThe screenplay has {ma_byt} numbered windows: return exactly {ma_byt} windows, "
                                                     "one for each, even when the sheet shows fewer panels." if ma_byt else "")
                druhy, d2 = _zeptej(port, zpravy)
                if _okna(druhy) > _okna(text):
                    text, duvod = druhy, d2
            if not text or duvod == "length":
                return {"ok": False, "chyba": "místní model odpověď nedopsal"}
            if text.startswith("```"):
                text = (text.split("\n", 1)[1] if "\n" in text else "").rsplit("```", 1)[0].strip()
            if hledat_hlavy:
                text = hlavy_pro_appku(text)
            if psani_promptu:
                text = oprav_prompt(text, zadani)
            s = round(time.time() - t0, 1)
            LOG(f"místní pisatel: {len(obrazky)} obr., {len(text)} znaků za {s} s")
            return {"ok": True, "text": text, "s": s}
        except Exception as e:
            LOG(f"místní pisatel: {e!r}")
            return {"ok": False, "chyba": f"místní model neodpověděl ({e.__class__.__name__})"}
        finally:
            _beh.update(pracuje=False, naposledy=time.time())
