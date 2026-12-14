import os
import shutil
import zipfile

SLOZKA = "pisatel/llama.cpp"
JMENO = "llama-server.exe" if os.name == "nt" else "llama-server"


def slozky_modelu(cfg):
    cfg = cfg or {}
    dalsi = cfg.get("models_dalsi_dirs")
    vse = [cfg.get("models_dir")] + (dalsi if isinstance(dalsi, list) else [])
    return [d for d in vse if isinstance(d, str) and d.strip()]


def stazeny(cfg):
    for d in slozky_modelu(cfg):
        p = os.path.join(d, *SLOZKA.split("/"), JMENO)
        if os.path.isfile(p):
            return p
    return None


def z_configu(cfg):
    cfg = cfg or {}
    for p in (os.environ.get("POCKETCOMFY_LLAMA_SERVER"), (cfg.get("chat") or {}).get("llama_server") if isinstance(cfg.get("chat"), dict) else None,
              (cfg.get("mistni_pisar") or {}).get("llama_server") if isinstance(cfg.get("mistni_pisar"), dict) else None):
        if p and os.path.isfile(str(p)):
            return str(p)
    return None


def najdi(cfg):
    return z_configu(cfg) or stazeny(cfg) or shutil.which("llama-server")


def rozbal(slozka, zipy):
    cil = os.path.join(slozka, JMENO)
    if os.path.isfile(cil):
        return True
    cesty = [os.path.join(slozka, z) for z in zipy]
    if not all(os.path.isfile(c) for c in cesty):
        return False
    docasna = os.path.join(slozka, "_rozbaluji")
    shutil.rmtree(docasna, ignore_errors=True)
    for c in cesty:
        with zipfile.ZipFile(c) as z:
            z.extractall(docasna)
    program = None
    for koren, _, soubory in os.walk(docasna):
        if JMENO in soubory:
            program = koren
    if program is None:
        shutil.rmtree(docasna, ignore_errors=True)
        raise OSError("v balíku llama.cpp chybí " + JMENO)
    for koren, _, soubory in os.walk(docasna):
        for s in soubory:
            if s != JMENO:
                os.replace(os.path.join(koren, s), os.path.join(slozka, s))
    os.replace(os.path.join(program, JMENO), cil)
    shutil.rmtree(docasna, ignore_errors=True)
    for c in cesty:
        os.remove(c)
    return True
