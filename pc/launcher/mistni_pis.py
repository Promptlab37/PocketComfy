import base64
import json
import os
import re
import subprocess
import threading
import time
import urllib.request

import llama_program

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

_zamek = threading.Lock()
_beh = {"proc": None, "naposledy": 0.0, "pracuje": False, "comfy": None}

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
    if not n.get("llama_server"):
        n["llama_server"] = llama_program.stazeny(cfg) or llama_program.najdi(cfg)
    return n


def _pamet_karty():
    if "mib" not in _karta:
        _karta["mib"] = _nvidia("memory.total")
    return _karta["mib"]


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
    mib = _pamet_karty()
    potreba = int(n.get("volno_mib") or VOLNO_MIB)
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


def _nahod(n, comfy_url):
    port = int(n.get("port") or 8415)
    if _beh["proc"] is not None and _beh["proc"].poll() is None and _zivy(port):
        return None
    vypni()
    if _comfy_pracuje(comfy_url):
        return "grafika teď generuje v ComfyUI"
    potreba = int(n.get("volno_mib") or VOLNO_MIB)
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
    proc = subprocess.Popen(
        [n["llama_server"], "-m", n["model"], "--mmproj", n["mmproj"], "-ngl", "999", "-c", str(int(n.get("kontext") or 32768)),
         "-np", "1", "--jinja", "-fa", "on", "--host", "127.0.0.1", "--port", str(port)],
        stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    _beh.update(proc=proc, naposledy=time.time())
    konec = time.time() + NABEH_S
    while time.time() < konec:
        if proc.poll() is not None:
            _beh["proc"] = None
            return "místní model se nepodařilo načíst"
        if _zivy(port):
            threading.Thread(target=_hlidka, args=(proc,), daemon=True).start()
            return None
        time.sleep(0.5)
    vypni()
    return "místní model nenaběhl včas"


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
