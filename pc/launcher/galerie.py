import json
import os
import re
import shutil
import time
import unicodedata
import uuid

KOS = "_kos"
OBRAZEK = re.compile(r"\.(png|jpe?g|webp)$", re.I)
VIDEO = re.compile(r"\.(mp4|webm|mov|mkv)$", re.I)
ZVUK = re.compile(r"\.(mp3|wav|flac|ogg|m4a|opus)$", re.I)
MODEL_3D = re.compile(r"\.(glb|gltf|obj|ply|fbx)$", re.I)


def druh_souboru(nazev):
    if VIDEO.search(nazev):
        return "video"
    if OBRAZEK.search(nazev):
        return "obrazek"
    if ZVUK.search(nazev):
        return "zvuk"
    if MODEL_3D.search(nazev):
        return "3d"
    return None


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
            druh = druh_souboru(nazev)
            if druh is None:
                continue
            video = druh == "video"
            cesta = os.path.join(koren, nazev)
            try:
                st = os.stat(cesta)
            except OSError:
                continue
            rel = os.path.relpath(cesta, slozka).replace(os.sep, "/")
            polozky.append({"soubor": rel, "video": video, "druh": druh, "velikost": st.st_size, "cas": st.st_mtime})
    polozky.sort(key=lambda p: p["cas"], reverse=True)
    vybrane, pocet = [], {}
    for p in polozky:
        pocet[p["druh"]] = pocet.get(p["druh"], 0) + 1
        if pocet[p["druh"]] <= limit:
            vybrane.append(p)
    return vybrane


def pocty(slozka):
    vysledek = {}
    for koren, slozky, soubory in os.walk(slozka):
        slozky[:] = [s for s in slozky if s != KOS and not s.startswith(".")]
        for nazev in soubory:
            druh = druh_souboru(nazev)
            if druh:
                vysledek[druh] = vysledek.get(druh, 0) + 1
    return vysledek


PNG_HLAVICKA = b"\x89PNG\r\n\x1a\n"
POLE_ZADANI = ("text", "prompt", "prompt_override", "custom_prompt")
_zadani_cache = {}


def _zadani_z_grafu(graf):
    nej = ""
    if not isinstance(graf, dict):
        return nej
    for uzel in graf.values():
        if not isinstance(uzel, dict) or not isinstance(uzel.get("inputs"), dict):
            continue
        titulek = f"{(uzel.get('_meta') or {}).get('title', '')} {uzel.get('class_type', '')}"
        if re.search(r"negativ", titulek, re.I):
            continue
        for pole in POLE_ZADANI:
            h = uzel["inputs"].get(pole)
            if isinstance(h, str) and len(h.strip()) > len(nej):
                nej = h.strip()
    return nej


def zadani_png(cesta):
    try:
        with open(cesta, "rb") as f:
            if f.read(8) != PNG_HLAVICKA:
                return ""
            while True:
                hlava = f.read(8)
                if len(hlava) < 8:
                    return ""
                delka = int.from_bytes(hlava[:4], "big")
                typ = hlava[4:8]
                if typ in (b"IDAT", b"IEND") or delka > 50_000_000:
                    return ""
                data = f.read(delka)
                f.read(4)
                if typ not in (b"tEXt", b"iTXt"):
                    continue
                klic, _, hodnota = data.partition(b"\x00")
                if typ == b"iTXt":
                    hodnota = hodnota[2:].split(b"\x00", 2)[-1]
                text = hodnota.decode("utf-8", "replace")
                if klic == b"prompt":
                    try:
                        z = _zadani_z_grafu(json.loads(text))
                    except ValueError:
                        z = ""
                    if z:
                        return z
                elif klic == b"parameters":
                    return text.split("Negative prompt:", 1)[0].strip()
    except OSError:
        return ""


def zadani(slozka, max_znaku=400):
    vysledek = {}
    for koren, slozky, soubory in os.walk(slozka):
        slozky[:] = [s for s in slozky if s != KOS and not s.startswith(".")]
        for nazev in soubory:
            if not nazev.lower().endswith(".png"):
                continue
            cesta = os.path.join(koren, nazev)
            try:
                mtime = os.stat(cesta).st_mtime
            except OSError:
                continue
            ulozene = _zadani_cache.get(cesta)
            if ulozene and ulozene[0] == mtime:
                z = ulozene[1]
            else:
                z = zadani_png(cesta)
                _zadani_cache[cesta] = (mtime, z)
            if z:
                vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = z[:max_znaku]
    return vysledek


def zadani_z_mezipameti(slozka, max_znaku=400):
    zaklad = os.path.realpath(slozka)
    vysledek = {}
    for cesta, (_, z) in list(_zadani_cache.items()):
        if z and os.path.commonpath([zaklad, os.path.realpath(cesta)]) == zaklad:
            vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = z[:max_znaku]
    return vysledek


def _bez_diakritiky(text):
    return "".join(z for z in unicodedata.normalize("NFKD", text.lower()) if not unicodedata.combining(z))


def hledej(slozka, limit=2000, hledat="", od=None, zadani_mapa=None, druhy=("obrazek", "video", "zvuk")):
    zadani_mapa = zadani_mapa or {}
    slova = _bez_diakritiky(hledat or "").split()
    nalezene, znamo, celkem = [], 0, 0
    for koren, slozky, soubory in os.walk(slozka):
        slozky[:] = [s for s in slozky if s != KOS and not s.startswith(".")]
        for nazev in soubory:
            druh = druh_souboru(nazev)
            if druh not in druhy:
                continue
            cesta = os.path.join(koren, nazev)
            try:
                st = os.stat(cesta)
            except OSError:
                continue
            if od is not None and st.st_mtime < od:
                continue
            rel = os.path.relpath(cesta, slozka).replace(os.sep, "/")
            z = zadani_mapa.get(rel)
            celkem += 1
            if z:
                znamo += 1
            if slova:
                text = _bez_diakritiky(f"{z or ''} {rel}")
                if not all(s in text for s in slova):
                    continue
            p = {"soubor": rel, "video": druh == "video", "druh": druh, "velikost": st.st_size, "cas": st.st_mtime}
            if z:
                p["zadani"] = z
            nalezene.append(p)
    nalezene.sort(key=lambda p: p["cas"], reverse=True)
    pocty_vysledku, vybrane, pocet = {}, [], {}
    for p in nalezene:
        pocty_vysledku[p["druh"]] = pocty_vysledku.get(p["druh"], 0) + 1
        pocet[p["druh"]] = pocet.get(p["druh"], 0) + 1
        if pocet[p["druh"]] <= limit:
            vybrane.append(p)
    return {"soubory": vybrane, "pocty": pocty_vysledku, "zadani_znamo": znamo, "celkem": celkem}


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
