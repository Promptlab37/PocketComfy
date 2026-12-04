import json
import os
import re
import shutil
import time
import uuid

KOS = "_kos"
OBRAZEK = re.compile(r"\.(png|jpe?g|webp)$", re.I)
VIDEO = re.compile(r"\.(mp4|webm|mov|mkv)$", re.I)


def slozka_vystupu(argv, cesty):
    argv = argv or []
    for i, a in enumerate(argv):
        hodnota = argv[i + 1] if a == "--output-directory" and i + 1 < len(argv) else (
            a.split("=", 1)[1] if a.startswith("--output-directory=") else None)
        if hodnota and os.path.isabs(hodnota):
            return hodnota
    uzly = (cesty or {}).get("custom_nodes") or []
    if uzly and isinstance(uzly[0], str) and os.path.isabs(uzly[0]):
        return os.path.join(os.path.dirname(os.path.normpath(uzly[0])), "output")
    return None


def vypis(slozka, limit=2000):
    polozky = []
    for koren, slozky, soubory in os.walk(slozka):
        slozky[:] = [s for s in slozky if s != KOS and not s.startswith(".")]
        for nazev in soubory:
            video = bool(VIDEO.search(nazev))
            if not video and not OBRAZEK.search(nazev):
                continue
            cesta = os.path.join(koren, nazev)
            try:
                st = os.stat(cesta)
            except OSError:
                continue
            rel = os.path.relpath(cesta, slozka).replace(os.sep, "/")
            polozky.append({"soubor": rel, "video": video, "velikost": st.st_size, "cas": st.st_mtime})
    polozky.sort(key=lambda p: p["cas"], reverse=True)
    return polozky[:limit]


def _uvnitr(slozka, rel):
    if not isinstance(rel, str) or not rel.strip() or "\x00" in rel:
        raise ValueError("prázdná cesta")
    zaklad = os.path.realpath(slozka)
    cesta = os.path.realpath(os.path.join(zaklad, rel.replace("/", os.sep)))
    if os.path.commonpath([zaklad, cesta]) != zaklad or cesta == zaklad:
        raise ValueError("mimo složku výstupů")
    prvni = os.path.relpath(cesta, zaklad).split(os.sep)[0]
    if prvni == KOS:
        raise ValueError("soubor v koši")
    return cesta


def smaz(slozka, soubory):
    davka = time.strftime("%Y%m%d-%H%M%S") + "-" + uuid.uuid4().hex[:6]
    cil_davky = os.path.join(slozka, KOS, davka)
    presunuto, chyby = [], []
    for rel in soubory or []:
        try:
            zdroj = _uvnitr(slozka, rel)
            if not os.path.isfile(zdroj):
                raise ValueError("soubor neexistuje")
            cil = os.path.join(cil_davky, os.path.relpath(zdroj, os.path.realpath(slozka)))
            os.makedirs(os.path.dirname(cil), exist_ok=True)
            shutil.move(zdroj, cil)
            presunuto.append(rel)
        except (ValueError, OSError) as e:
            chyby.append({"soubor": rel, "chyba": str(e)})
    if presunuto:
        with open(os.path.join(cil_davky, "davka.json"), "w", encoding="utf-8") as f:
            json.dump({"cas": time.time(), "soubory": presunuto}, f, ensure_ascii=False)
    return {"davka": davka if presunuto else None, "presunuto": presunuto, "chyby": chyby}


def obnov(slozka, davka):
    if not isinstance(davka, str) or not re.fullmatch(r"[0-9]{8}-[0-9]{6}-[0-9a-f]{6}", davka):
        raise ValueError("neplatná dávka")
    kos = os.path.join(slozka, KOS, davka)
    try:
        with open(os.path.join(kos, "davka.json"), encoding="utf-8") as f:
            soubory = json.load(f).get("soubory") or []
    except OSError:
        raise ValueError("dávka v koši není")
    obnoveno, chyby = [], []
    for rel in soubory:
        try:
            cil = _uvnitr(slozka, rel)
            zdroj = os.path.join(kos, os.path.relpath(cil, os.path.realpath(slozka)))
            if os.path.exists(cil):
                raise ValueError("na místě už je jiný soubor")
            os.makedirs(os.path.dirname(cil), exist_ok=True)
            shutil.move(zdroj, cil)
            obnoveno.append(rel)
        except (ValueError, OSError) as e:
            chyby.append({"soubor": rel, "chyba": str(e)})
    if not chyby:
        shutil.rmtree(kos, ignore_errors=True)
    return {"obnoveno": obnoveno, "chyby": chyby}
