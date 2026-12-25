import base64
import json
import os
import shutil
import signal
import subprocess
import sys
import tempfile
import threading
import time
import urllib.parse
import urllib.request

try:
    import mistni_pis
except ImportError:
    mistni_pis = None

LOG = print
CASOVAC_S = 420
CASOVAC_STAVU_S = 30
PAMET_PISARE_S = 30
PAMET_STAVU_S = 20
MAX_OBRAZKU = 24
MAX_OBRAZEK = 40 * 1024 * 1024
MAX_SOUBEZNE = 2
PRUVODCE_REF = ("minimax_h3_rewriter", "guides", "VIDEO_PROMPT_WRITING_GUIDE_ref_en.md")
NAVOD = "Návod je v INSTALACE.md (oddíl Claude)."

_semafor = threading.BoundedSemaphore(MAX_SOUBEZNE)
_pamet_stavu = {"cas": 0.0, "klic": None, "stav": None, "cislo": 0}
_zamek_stavu = threading.Lock()
_zamek_overeni = threading.Lock()


def kandidati(cfg=None):
    cfg = cfg or {}
    domov = os.path.expanduser("~")
    vysledek = []
    for c in (cfg.get("claude_cesta"), os.environ.get("POCKETCOMFY_CLAUDE")):
        if isinstance(c, str) and c.strip():
            vysledek.append(c.strip())
    if os.name == "nt":
        for jmeno in ("claude.exe", "claude.cmd", "claude"):
            w = shutil.which(jmeno)
            if w:
                vysledek.append(w)
        appdata = os.environ.get("APPDATA") or os.path.join(domov, "AppData", "Roaming")
        lokalni = os.environ.get("LOCALAPPDATA") or os.path.join(domov, "AppData", "Local")
        vysledek += [
            os.path.join(domov, ".local", "bin", "claude.exe"),
            os.path.join(appdata, "npm", "claude.cmd"),
            os.path.join(domov, ".claude", "local", "claude.exe"),
            os.path.join(domov, ".claude", "local", "claude.cmd"),
            os.path.join(lokalni, "Programs", "claude", "claude.exe"),
        ]
    else:
        w = shutil.which("claude")
        if w:
            vysledek.append(w)
        vysledek += [
            os.path.join(domov, ".local", "bin", "claude"),
            os.path.join(domov, ".claude", "local", "claude"),
            os.path.join(domov, ".npm-global", "bin", "claude"),
            "/usr/local/bin/claude",
            "/opt/homebrew/bin/claude",
        ]
    return vysledek


_CONFIG_DIR = None


def najdi(cfg=None):
    global _CONFIG_DIR
    _CONFIG_DIR = str((cfg or {}).get("claude_config_dir") or "").strip() or None
    for c in kandidati(cfg):
        if c and os.path.isfile(c):
            return c
    return None


def _bez_okna():
    return getattr(subprocess, "CREATE_NO_WINDOW", 0) | getattr(subprocess, "CREATE_NEW_PROCESS_GROUP", 0)


def _ukonci_strom(proc):
    if proc.poll() is not None:
        return
    try:
        if os.name == "nt":
            taskkill = os.path.join(os.environ.get("SystemRoot") or "C:/Windows", "System32", "taskkill.exe")
            subprocess.run([taskkill, "/T", "/F", "/PID", str(proc.pid)], capture_output=True, timeout=15,
                           creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        else:
            os.killpg(proc.pid, signal.SIGKILL)
    except Exception:
        pass
    try:
        proc.kill()
    except Exception:
        pass


def spust(argumenty, vstup=None, cwd=None, casovac=None):
    casovac = casovac or CASOVAC_S
    kw = {}
    if os.name == "nt":
        kw["creationflags"] = _bez_okna()
    else:
        kw["start_new_session"] = True
    if _CONFIG_DIR:
        kw["env"] = dict(os.environ, CLAUDE_CONFIG_DIR=_CONFIG_DIR)
    proc = subprocess.Popen(argumenty, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                            cwd=cwd, **kw)
    try:
        out, err = proc.communicate(input=(vstup or "").encode("utf-8"), timeout=casovac)
    except subprocess.TimeoutExpired:
        _ukonci_strom(proc)
        try:
            proc.communicate(timeout=10)
        except Exception:
            pass
        raise TimeoutError(casovac)
    return proc.returncode, out.decode("utf-8", "replace"), err.decode("utf-8", "replace")


def _verze(text):
    prvni = (text or "").strip().splitlines()[:1]
    return prvni[0].split(" ")[0].strip() if prvni else ""


def je_mistni(cfg=None):
    return bool(mistni_pis) and mistni_pis.zapnuty(cfg)


VOLBY_PISARE = ("claude", "mistni")


def volba_pisare(cfg=None):
    v = (cfg or {}).get("pisar")
    return v if v in VOLBY_PISARE else "auto"


def stav_pisare(cfg=None, cerstvy=False):
    if mistni_pis:
        k_dispozici, duvod = mistni_pis.dostupnost(cfg)
    else:
        k_dispozici, duvod = False, "Místní model tahle verze serveru neumí."
    claude = stav_clauda(cfg, cerstvy=cerstvy, pamet_s=PAMET_PISARE_S)
    if je_mistni(cfg):
        pise = "mistni"
    elif volba_pisare(cfg) == "mistni":
        pise = "nikdo"
    elif claude.get("ok"):
        pise = "claude"
    else:
        pise = "nikdo"
    return {"volba": volba_pisare(cfg), "pise": pise, "mistni_k_dispozici": bool(k_dispozici),
            "mistni_duvod": duvod or "", "mistni_stazeny": bool(mistni_pis and mistni_pis.stazeny(cfg)),
            "claude": claude}


def stav(cfg=None, cerstvy=False):
    if je_mistni(cfg):
        return mistni_pis.stav(cfg)
    return stav_clauda(cfg, cerstvy=cerstvy)


def stav_clauda(cfg=None, cerstvy=False, pamet_s=PAMET_STAVU_S):
    claude = najdi(cfg)
    klic = (claude, _CONFIG_DIR)
    with _zamek_stavu:
        pozadano = _pamet_stavu["cislo"]

    def z_pameti(po_cekani=False):
        with _zamek_stavu:
            p = _pamet_stavu
            if p["stav"] is None or p["klic"] != klic:
                return None
            if (po_cekani and p["cislo"] != pozadano) or (not cerstvy and p["stav"].get("ok") and time.time() - p["cas"] < pamet_s):
                return dict(p["stav"])
        return None

    v = z_pameti()
    if v is not None:
        return v
    with _zamek_overeni:
        v = z_pameti(po_cekani=True)
        if v is not None:
            return v
        return _over_clauda(claude, klic)


def _over_clauda(claude, klic):
    if not claude:
        vysledek = {"nainstalovany": False, "prihlaseny": False, "verze": "",
                    "hlaska": "Claude Code na tomto počítači není nainstalovaný. " + NAVOD}
    else:
        verze = ""
        try:
            kod, out, _ = spust([claude, "--version"], casovac=CASOVAC_STAVU_S)
            if kod == 0:
                verze = _verze(out)
        except Exception:
            pass
        prihlaseny = None
        try:
            kod, out, _ = spust([claude, "auth", "status", "--json"], casovac=CASOVAC_STAVU_S)
            j = json.loads(out) if out.strip().startswith("{") else None
            if isinstance(j, dict) and "loggedIn" in j:
                prihlaseny = bool(j.get("loggedIn"))
        except Exception:
            prihlaseny = None
        if prihlaseny:
            hlaska = "Claude Code je připravený."
        elif prihlaseny is False:
            hlaska = "Claude Code je nainstalovaný, ale není přihlášený. Spusť v terminálu „claude“ a přihlas se. " + NAVOD
        else:
            hlaska = ("Přihlášení Claude Code se nepodařilo ověřit (příkaz „claude auth status“). "
                      "Aktualizuj Claude Code a přihlas se. " + NAVOD)
        vysledek = {"nainstalovany": True, "prihlaseny": bool(prihlaseny), "verze": verze, "hlaska": hlaska}
    vysledek["ok"] = vysledek["nainstalovany"] and vysledek["prihlaseny"]
    with _zamek_stavu:
        _pamet_stavu.update(cas=time.time(), klic=klic, stav=dict(vysledek), cislo=_pamet_stavu["cislo"] + 1)
    return vysledek


def _pripona(data):
    if data[:8] == b"\x89PNG\r\n\x1a\n":
        return ".png"
    if data[:3] == b"\xff\xd8\xff":
        return ".jpg"
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        return ".webp"
    if data[:6] in (b"GIF87a", b"GIF89a"):
        return ".gif"
    return ".png"


def _platne_jmeno(jmeno):
    if not isinstance(jmeno, str) or not jmeno.strip() or len(jmeno) > 400:
        return None
    casti = [c for c in jmeno.replace(chr(92), "/").split("/") if c]
    if not casti or jmeno.startswith(("/", chr(92))) or any(c in (".", "..") or ":" in c for c in casti):
        return None
    return casti


def _stahni(url, limit=MAX_OBRAZEK, casovac=60):
    with urllib.request.urlopen(url, timeout=casovac) as r:
        if r.status != 200:
            raise OSError(f"HTTP {r.status}")
        data = r.read(limit + 1)
    if len(data) > limit:
        raise OSError("soubor je příliš velký")
    return data


def obrazek_z_comfy(jmeno, cfg, comfy_url):
    casti = _platne_jmeno(jmeno)
    if casti is None:
        return None
    comfy_dir = (cfg or {}).get("comfyui_dir")
    if comfy_dir:
        vstup = os.path.realpath(os.path.join(comfy_dir, "input"))
        cesta = os.path.realpath(os.path.join(vstup, *casti))
        if cesta.startswith(vstup + os.sep) and os.path.isfile(cesta):
            if os.path.getsize(cesta) > MAX_OBRAZEK:
                return None
            with open(cesta, "rb") as f:
                return f.read()
    if comfy_url:
        q = urllib.parse.urlencode({"filename": casti[-1], "subfolder": "/".join(casti[:-1]), "type": "input"})
        try:
            return _stahni(comfy_url.rstrip("/") + "/view?" + q)
        except Exception:
            return None
    return None


def pruvodce_ref(cfg, comfy_url):
    comfy_dir = (cfg or {}).get("comfyui_dir")
    if comfy_dir:
        for c in (os.path.join(comfy_dir, "user", *PRUVODCE_REF), os.path.join(comfy_dir, "user", "default", *PRUVODCE_REF)):
            if os.path.isfile(c):
                with open(c, encoding="utf-8", errors="replace") as f:
                    return f.read()
    if comfy_url:
        try:
            data = _stahni(comfy_url.rstrip("/") + "/userdata/" + urllib.parse.quote("/".join(PRUVODCE_REF), safe=""),
                           limit=2 * 1024 * 1024, casovac=15)
            return data.decode("utf-8", "replace")
        except Exception:
            return ""
    return ""


def _prikaz(claude, s_nastroji=True):
    p = [claude, "-p", "--output-format", "json", "--allowedTools", "Read", "--strict-mcp-config"]
    if s_nastroji:
        p += ["--tools", "Read"]
    return p


def _neznamy_prepinac(err):
    e = (err or "").lower()
    return "unknown option" in e and ("--tools" in e or "--strict-mcp-config" in e)


def soubor_kontextu():
    return os.path.join(os.path.expanduser("~"), ".pocketcomfy", "claude_kontext.txt")


def s_vlastnim_kontextem(system):
    try:
        with open(soubor_kontextu(), encoding="utf-8") as f:
            vlastni = f.read().strip()
    except OSError:
        return system
    if not vlastni or vlastni in system:
        return system
    return (system + "\n\n" if system else "") + vlastni


def _vstup(zadani, obr=""):
    return ("Your task description is in the file pokyny.md in the current folder - read it first and follow it "
            "exactly." + (("\nPictures:" + obr) if obr else "") + "\n\nThe request:\n" + zadani +
            "\n\nReply with ONLY the requested output text: no preface, no explanation, no Markdown code fences.")


def pis(telo, cfg=None, comfy_url=None):
    if not isinstance(telo, dict):
        return {"ok": False, "chyba": "neplatný požadavek"}
    mistni = je_mistni(cfg)
    jen_mistni = bool(telo.get("jen_mistni"))
    if jen_mistni and not mistni:
        return {"ok": False, "chyba": "místní model na počítači není"}
    if volba_pisare(cfg) == "mistni":
        if not mistni:
            return {"ok": False, "chyba": "V Nastavení je vybraný místní model, ale teď nejde použít "
                                          "(stáhni ho na stránce Modely, nebo vyber Clauda). Claude se nevolá."}
        jen_mistni = True
    claude = None if jen_mistni else najdi(cfg)
    if not claude and not mistni:
        return {"ok": False, "chyba": "Claude Code na tomto počítači není nainstalovaný"}
    obrazky = telo.get("obrazky") or []
    if not isinstance(obrazky, list) or len(obrazky) > MAX_OBRAZKU:
        return {"ok": False, "chyba": f"nejvýš {MAX_OBRAZKU} obrázků"}
    if not _semafor.acquire(timeout=CASOVAC_S):
        return {"ok": False, "chyba": "Claude teď píše jiné zadání, zkus to za chvíli"}
    d = None
    try:
        d = tempfile.mkdtemp(prefix="pocketcomfy_claude_", dir=(cfg or {}).get("claude_prace") or None)
        soubory = []
        for i, o in enumerate(obrazky):
            if not isinstance(o, dict):
                continue
            if o.get("comfy"):
                data = obrazek_z_comfy(str(o["comfy"]), cfg, comfy_url)
                if data is None:
                    return {"ok": False, "chyba": f"obrázek {str(o['comfy'])[:120]} na počítači není"}
            elif o.get("b64"):
                try:
                    data = base64.b64decode(str(o["b64"]), validate=False)
                except Exception:
                    return {"ok": False, "chyba": f"obrázek {i + 1} nejde přečíst"}
                if len(data) > MAX_OBRAZEK:
                    return {"ok": False, "chyba": f"obrázek {i + 1} je příliš velký"}
            else:
                continue
            jmeno = f"obrazek{len(soubory) + 1}{_pripona(data)}"
            with open(os.path.join(d, jmeno), "wb") as f:
                f.write(data)
            soubory.append(jmeno)
        system = str(telo.get("system") or "")
        if telo.get("pruvodce") == "ref":
            pruvodce = pruvodce_ref(cfg, comfy_url)
            if pruvodce:
                system = pruvodce + ("\n\n" + system if system else "")
            else:
                LOG("claude/pis: návod MiniMaxu k promptům na serveru není, píšu bez něj")
        system = s_vlastnim_kontextem(system)
        if mistni:
            data_obrazku = []
            for s in soubory:
                with open(os.path.join(d, s), "rb") as f:
                    data_obrazku.append(f.read())
            r = mistni_pis.pis(system, str(telo.get("zadani") or ""), data_obrazku, telo.get("pruvodce") == "ref", cfg, comfy_url)
            if r.get("ok") or not claude:
                return r
            LOG(f"místní pisatel: {r.get('chyba')} — píše Claude Code")
        with open(os.path.join(d, "pokyny.md"), "w", encoding="utf-8", newline="\n") as f:
            f.write(system)
        obr = "".join(f"\n- Picture {i + 1} = file {s} (open it with the Read tool and look at it)"
                      for i, s in enumerate(soubory))
        vstup = _vstup(str(telo.get("zadani") or ""), obr)
        t0 = time.time()
        try:
            kod, out, err = spust(_prikaz(claude), vstup, cwd=d)
            if kod != 0 and _neznamy_prepinac(err):
                kod, out, err = spust([claude, "-p", "--output-format", "json", "--allowedTools", "Read"], vstup, cwd=d)
        except TimeoutError:
            return {"ok": False, "chyba": f"Claude nestihl odpovědět do {CASOVAC_S} s"}
        except OSError as e:
            LOG(f"claude/pis: Claude Code nejde spustit: {e!r}")
            return {"ok": False, "chyba": "Claude Code nejde spustit"}
        s = round(time.time() - t0, 1)
        try:
            j = json.loads(out)
        except ValueError:
            duvod = (err.strip().splitlines() or [str(kod)])[-1][:200]
            LOG(f"claude/pis: neplatný výstup (kód {kod}): {duvod}")
            return {"ok": False, "chyba": "Claude neodpověděl"}
        if not isinstance(j, dict):
            return {"ok": False, "chyba": "Claude vrátil nečekanou odpověď"}
        if j.get("is_error"):
            return {"ok": False, "chyba": str(j.get("result") or "chyba Claude Code")[:300]}
        text = str(j.get("result") or "").strip()
        if text.startswith("```"):
            text = text.split("\n", 1)[1] if "\n" in text else ""
            text = text.rsplit("```", 1)[0].strip()
        LOG(f"claude/pis: {len(soubory)} obr., {len(text)} znaků za {s} s")
        return {"ok": True, "text": text, "s": s}
    except Exception as e:
        LOG(f"claude/pis: {e!r}")
        return {"ok": False, "chyba": "chyba na počítači"}
    finally:
        _semafor.release()
        if d:
            shutil.rmtree(d, ignore_errors=True)


class Zruseno(Exception):
    pass


def spust_zrusitelne(argumenty, vstup, cwd, casovac, zruseno=None):
    kw = {"creationflags": _bez_okna()} if os.name == "nt" else {"start_new_session": True}
    if _CONFIG_DIR:
        kw["env"] = dict(os.environ, CLAUDE_CONFIG_DIR=_CONFIG_DIR)
    proc = subprocess.Popen(argumenty, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE, cwd=cwd, **kw)
    konec = time.time() + casovac
    data = (vstup or "").encode("utf-8")
    while True:
        try:
            out, err = proc.communicate(input=data, timeout=0.5)
            return proc.returncode, out.decode("utf-8", "replace"), err.decode("utf-8", "replace")
        except subprocess.TimeoutExpired:
            data = None
        zrus = bool(zruseno and zruseno())
        if zrus or time.time() > konec:
            _ukonci_strom(proc)
            try:
                proc.communicate(timeout=10)
            except Exception:
                pass
            raise Zruseno() if zrus else TimeoutError(casovac)


def rozbor_chyby(text):
    text = str(text or "")
    nizky = text.lower()
    if "hit your" in nizky or "usage limit" in nizky:
        return "limit", (text.split("resets", 1)[1].strip()[:60] if "resets" in text else "")
    if "not logged in" in nizky or "/login" in nizky:
        return "neprihlaseny", ""
    return "claude", ""


def napis(system, zadani, cfg=None, zruseno=None, konec=None, pri_startu=None):
    def neuspech(duvod, obnova=""):
        return {"ok": False, "duvod": duvod, "obnova": obnova}

    zrus = zruseno or (lambda: False)
    konec = konec or time.time() + CASOVAC_S
    claude = najdi(cfg)
    if not claude:
        return neuspech("neni")
    while not _semafor.acquire(timeout=0.5):
        if zrus():
            return neuspech("zruseno")
        if time.time() > konec:
            return neuspech("cas")
    d = None
    try:
        if zrus():
            return neuspech("zruseno")
        if pri_startu:
            pri_startu()
        d = tempfile.mkdtemp(prefix="pocketcomfy_claude_", dir=(cfg or {}).get("claude_prace") or None)
        with open(os.path.join(d, "pokyny.md"), "w", encoding="utf-8", newline="\n") as f:
            f.write(s_vlastnim_kontextem(system))
        vstup = _vstup(zadani)
        t0 = time.time()

        def limit():
            return max(1, min(CASOVAC_S, konec - time.time()))
        kod, out, err = spust_zrusitelne(_prikaz(claude), vstup, d, limit(), zrus)
        if kod != 0 and _neznamy_prepinac(err):
            kod, out, err = spust_zrusitelne([claude, "-p", "--output-format", "json", "--allowedTools", "Read"], vstup, d, limit(), zrus)
        try:
            j = json.loads(out)
        except ValueError:
            j = None
        if not isinstance(j, dict) or j.get("is_error"):
            text = str(j.get("result") or "") if isinstance(j, dict) else (out + "\n" + err)
            duvod, obnova = rozbor_chyby(text)
            LOG(f"claude/napis: chyba ({duvod}, kód {kod}): {' '.join(text.split())[-300:]}")
            return neuspech(duvod, obnova)
        text = str(j.get("result") or "").strip()
        s = round(time.time() - t0, 1)
        LOG(f"claude/napis: {len(text)} znaků za {s} s")
        return {"ok": True, "text": text, "s": s}
    except Zruseno:
        return neuspech("zruseno")
    except TimeoutError:
        return neuspech("cas")
    except Exception as e:
        LOG(f"claude/napis: {e!r}")
        return neuspech("claude")
    finally:
        _semafor.release()
        if d:
            shutil.rmtree(d, ignore_errors=True)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    print(json.dumps(stav(cerstvy=True), ensure_ascii=False))
