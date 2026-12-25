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


def _prepinac(argv, jmeno):
    hodnota = None
    argv = [str(a) for a in argv or []]
    for i, a in enumerate(argv):
        klic, rovna, za = a.partition("=")
        if not klic.startswith("--") or klic.count("-") < 3 or not jmeno.startswith(klic):
            if klic != jmeno:
                continue
        if rovna:
            hodnota = za
        elif i + 1 < len(argv):
            hodnota = argv[i + 1]
    return hodnota or None


def comfy_mistni(cfg):
    import urllib.parse
    url = (cfg or {}).get("comfyui_url")
    if not isinstance(url, str) or not url.strip():
        return True
    try:
        return (urllib.parse.urlsplit(url.strip()).hostname or "").lower() in ("127.0.0.1", "localhost", "::1")
    except ValueError:
        return False


def _koren_comfy(cesty):
    uzly = [u for u in (cesty or {}).get("custom_nodes") or [] if isinstance(u, str) and os.path.isabs(u)]
    koreny = [os.path.dirname(os.path.normpath(u)) for u in uzly]
    if len(koreny) == 1:
        return koreny[0]
    return next((k for k in koreny if os.path.isfile(os.path.join(k, "main.py"))), None)


def slozka_vstupu(argv, cesty):
    vstup = _prepinac(argv, "--input-directory")
    if vstup:
        return os.path.normpath(vstup) if os.path.isabs(vstup) else None
    zaklad = _prepinac(argv, "--base-directory")
    if zaklad:
        return os.path.join(os.path.normpath(zaklad), "input") if os.path.isabs(zaklad) else None
    koren = _koren_comfy(cesty)
    return os.path.join(koren, "input") if koren else None


def vlastni_vstupy(argv):
    return bool(_prepinac(argv, "--input-directory") or _prepinac(argv, "--base-directory"))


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
POLE_MODELU = ("ckpt_name", "unet_name", "model_name")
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


def _model_z_grafu(graf):
    if not isinstance(graf, dict):
        return ""

    def poradi(k):
        return (0, int(k)) if str(k).isdigit() else (1, str(k))

    for k in sorted(graf, key=poradi):
        uzel = graf[k]
        if not isinstance(uzel, dict) or not isinstance(uzel.get("inputs"), dict):
            continue
        for pole in POLE_MODELU:
            h = uzel["inputs"].get(pole)
            if isinstance(h, str) and h.strip():
                return h.strip()
    return ""


def metadata_png(cesta):
    vysledek = {"zadani": "", "model": "", "uloha": ""}
    try:
        with open(cesta, "rb") as f:
            if f.read(8) != PNG_HLAVICKA:
                return vysledek
            while True:
                hlava = f.read(8)
                if len(hlava) < 8:
                    return vysledek
                delka = int.from_bytes(hlava[:4], "big")
                typ = hlava[4:8]
                if typ in (b"IDAT", b"IEND") or delka > 50_000_000:
                    return vysledek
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
                        graf = json.loads(text)
                    except ValueError:
                        continue
                    z = _zadani_z_grafu(graf)
                    if z:
                        import hashlib
                        vysledek["zadani"] = z
                        vysledek["model"] = _model_z_grafu(graf)
                        vysledek["uloha"] = hashlib.sha1(text.encode("utf-8")).hexdigest()[:16]
                        return vysledek
                elif klic == b"parameters":
                    vysledek["zadani"] = text.split("Negative prompt:", 1)[0].strip()
                    return vysledek
    except OSError:
        return vysledek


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
                m = metadata_png(cesta)
                z = m["zadani"]
                _zadani_cache[cesta] = (mtime, z, m["model"], m["uloha"])
            if z:
                vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = z[:max_znaku]
    return vysledek


def zadani_z_mezipameti(slozka, max_znaku=400):
    zaklad = os.path.realpath(slozka)
    vysledek = {}
    for cesta, (_, z, *_zbytek) in list(_zadani_cache.items()):
        if z and os.path.commonpath([zaklad, os.path.realpath(cesta)]) == zaklad:
            vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = z[:max_znaku]
    return vysledek


def metadata_z_mezipameti(slozka):
    zaklad = os.path.realpath(slozka)
    vysledek = {}
    for cesta, (_, z, *zbytek) in list(_zadani_cache.items()):
        if not z:
            continue
        try:
            if os.path.commonpath([zaklad, os.path.realpath(cesta)]) != zaklad:
                continue
        except ValueError:
            continue
        model, uloha = (list(zbytek) + ["", ""])[:2]
        vysledek[os.path.relpath(cesta, slozka).replace(os.sep, "/")] = (z, model, uloha)
    return vysledek



OKNO_SADY_S = 600


def ulohy_z_historie(historie):
    vysledek = {}
    if not isinstance(historie, dict):
        return vysledek
    for prompt_id, zaznam in historie.items():
        vystupy = (zaznam or {}).get("outputs") if isinstance(zaznam, dict) else None
        if not isinstance(vystupy, dict):
            continue
        for uzel in vystupy.values():
            if not isinstance(uzel, dict):
                continue
            for hodnota in uzel.values():
                if not isinstance(hodnota, list):
                    continue
                for o in hodnota:
                    if not isinstance(o, dict) or o.get("type") != "output" or not isinstance(o.get("filename"), str):
                        continue
                    sub = (o.get("subfolder") or "").replace("\\", "/").strip("/")
                    vysledek[(sub + "/" if sub else "") + o["filename"]] = str(prompt_id)
    return vysledek


def seskup(polozky, metadata=None, ulohy=None, okno=OKNO_SADY_S):
    metadata = metadata or {}
    ulohy = ulohy or {}
    otevrene = {}
    skupiny = []
    for p in sorted(polozky, key=lambda x: x.get("cas") or 0, reverse=True):
        rel = p["soubor"]
        druh = p.get("druh") or ("video" if p.get("video") else "obrazek")
        z, model, otisk = metadata.get(rel, ("", "", ""))
        uloha = ulohy.get(rel) or (("g:" + otisk) if otisk else "")
        klic_ulohy = ("u", druh, uloha) if uloha else None
        klic_zadani = ("z", druh, z, model) if z else None
        cas = p.get("cas") or 0
        s = otevrene.get(klic_ulohy) if klic_ulohy else None
        if s is None and klic_zadani:
            kandidat = otevrene.get(klic_zadani)
            if kandidat and kandidat["nejstarsi"] - cas <= okno:
                s = kandidat
        if s is None:
            s = {"clenove": [], "nejstarsi": cas}
            skupiny.append(s)
        s["clenove"].append(p)
        s["nejstarsi"] = min(s["nejstarsi"], cas)
        for k in (klic_ulohy, klic_zadani):
            if k:
                otevrene[k] = s
    import hashlib
    for s in skupiny:
        if len(s["clenove"]) < 2:
            s["clenove"][0].pop("skupina", None)
            continue
        sid = "s" + hashlib.sha1(s["clenove"][0]["soubor"].encode("utf-8")).hexdigest()[:12]
        for p in s["clenove"]:
            p["skupina"] = sid
    return polozky



SIRKY_NAHLEDU = (256, 384, 512, 768)
ZAKLADNI_SIRKY = (256, 384, 512)
VERZE_NAHLEDU = "1"


def sirka_nahledu(w):
    try:
        w = int(w)
    except (TypeError, ValueError):
        return 384
    for s in SIRKY_NAHLEDU:
        if w <= s:
            return s
    return SIRKY_NAHLEDU[-1]


def _bez_okna():
    return getattr(__import__("subprocess"), "CREATE_NO_WINDOW", 0) if os.name == "nt" else 0


def _snizit_prioritu_vlakna():
    if os.name != "nt":
        return
    try:
        import ctypes
        k = ctypes.windll.kernel32
        k.SetThreadPriority(k.GetCurrentThread(), -2)
    except Exception:
        pass


class Nahledy:

    def __init__(self, slozka, ffmpeg=None, max_mb=1024, log=None):
        import threading
        self.slozka = slozka
        self.ffmpeg = ffmpeg
        self.max_bajtu = max_mb * 1024 * 1024
        self.log = log or (lambda *_: None)
        self._zamky = {}
        self._zamek = threading.Lock()
        self._soubeh = threading.BoundedSemaphore(3)
        self._nejde = {}
        self._zapisu = 0
        self._vlakno = None
        self._znovu = threading.Event()
        self._konec = threading.Event()
        self.predgenerovano = 0
        os.makedirs(slozka, exist_ok=True)

    @staticmethod
    def klic(rel, st, sirka):
        import hashlib
        return hashlib.sha1(f"{VERZE_NAHLEDU}|{rel}|{st.st_size}|{st.st_mtime_ns}|{sirka}".encode("utf-8")).hexdigest()

    def _cesta_klice(self, klic):
        return os.path.join(self.slozka, klic[:2], klic + ".webp")

    def ffmpeg_cesta(self):
        if self.ffmpeg is None:
            self.ffmpeg = shutil.which("ffmpeg") or ""
        return self.ffmpeg

    def ziskej(self, slozka_vystupu, rel, sirka):
        sirka = sirka_nahledu(sirka)
        zdroj = _uvnitr(slozka_vystupu, rel)
        st = os.stat(zdroj)
        druh = druh_souboru(zdroj)
        if druh not in ("obrazek", "video"):
            raise ValueError("náhled umí jen obrázky a videa")
        rel = os.path.relpath(zdroj, os.path.realpath(slozka_vystupu)).replace(os.sep, "/")
        klic = self.klic(rel, st, sirka)
        cil = self._cesta_klice(klic)
        if os.path.isfile(cil):
            return cil, klic
        if self._nejde.get((zdroj, st.st_mtime_ns)):
            return None
        klic_zdroje = (zdroj, st.st_mtime_ns)
        with self._zamek:
            zamek = self._zamky.setdefault(klic_zdroje, __import__("threading").Lock())
        try:
            with zamek:
                if not os.path.isfile(cil):
                    with self._soubeh:
                        hotove = self._vyrob(zdroj, druh, rel, st, {sirka, *ZAKLADNI_SIRKY})
                    if not hotove:
                        self._nejde[klic_zdroje] = True
                        return None
        finally:
            with self._zamek:
                self._zamky.pop(klic_zdroje, None)
        return (cil, klic) if os.path.isfile(cil) else None

    def ma_vse(self, slozka_vystupu, rel):
        try:
            zdroj = _uvnitr(slozka_vystupu, rel)
            st = os.stat(zdroj)
        except (ValueError, OSError):
            return True
        return all(os.path.isfile(self._cesta_klice(self.klic(rel, st, s))) for s in ZAKLADNI_SIRKY)

    def _snimek_videa(self, zdroj):
        from PIL import Image
        import io
        import subprocess
        ff = self.ffmpeg_cesta()
        if ff:
            for cas in ("1", "0"):
                try:
                    v = subprocess.run([ff, "-v", "error", "-ss", cas, "-i", zdroj, "-frames:v", "1",
                                        "-vf", "scale='min(1024,iw)':-2", "-f", "image2pipe", "-vcodec", "png", "-"],
                                       capture_output=True, timeout=30, creationflags=_bez_okna())
                except (OSError, subprocess.TimeoutExpired):
                    break
                if v.returncode == 0 and v.stdout:
                    try:
                        return Image.open(io.BytesIO(v.stdout)).convert("RGB")
                    except Exception:
                        pass
        try:
            import cv2
            cap = cv2.VideoCapture(zdroj)
            try:
                cap.set(cv2.CAP_PROP_POS_MSEC, 1000)
                ok, snimek = cap.read()
                if not ok:
                    cap.set(cv2.CAP_PROP_POS_FRAMES, 0)
                    ok, snimek = cap.read()
            finally:
                cap.release()
            if ok and snimek is not None:
                return Image.fromarray(cv2.cvtColor(snimek, cv2.COLOR_BGR2RGB))
        except Exception:
            pass
        try:
            import imageio.v3 as iio
            return Image.fromarray(iio.imread(zdroj, index=0))
        except Exception:
            return None

    def _delka_videa(self, zdroj):
        import re
        import subprocess
        ff = self.ffmpeg_cesta()
        if ff:
            try:
                v = subprocess.run([ff, "-hide_banner", "-i", zdroj], capture_output=True, timeout=30,
                                   creationflags=_bez_okna())
                m = re.search(r"Duration: (\d+):(\d+):(\d+(?:\.\d+)?)", v.stderr.decode("utf-8", "replace"))
                if m:
                    return int(m.group(1)) * 3600 + int(m.group(2)) * 60 + float(m.group(3))
            except (OSError, subprocess.TimeoutExpired):
                pass
        try:
            import cv2
            cap = cv2.VideoCapture(zdroj)
            try:
                fps = cap.get(cv2.CAP_PROP_FPS) or 0
                snimku = cap.get(cv2.CAP_PROP_FRAME_COUNT) or 0
            finally:
                cap.release()
            if fps > 0 and snimku > 0:
                return snimku / fps
        except Exception:
            pass
        return None

    def delka(self, slozka_vystupu, rel):
        zdroj = _uvnitr(slozka_vystupu, rel)
        if not os.path.isfile(zdroj) or druh_souboru(zdroj) not in ("video", "zvuk"):
            raise ValueError("délku mají jen videa a nahrávky")
        d = self._delka_videa(zdroj)
        return round(d, 2) if d and d > 0 else None

    def snimek_v_miste(self, slozka_vystupu, rel, cast, sirka=768):
        from PIL import Image
        import io
        import subprocess
        zdroj = _uvnitr(slozka_vystupu, rel)
        if not os.path.isfile(zdroj) or druh_souboru(zdroj) != "video":
            raise ValueError("snímek umí jen videa")
        cast = min(1.0, max(0.0, float(cast)))
        sirka = min(1536, max(128, int(sirka)))
        delka = self._delka_videa(zdroj)
        if not delka or delka <= 0:
            return None
        casy = [max(0.0, min(delka * cast, delka - 0.15))]
        if cast > 0:
            casy += [max(0.0, delka * cast * 0.9), max(0.0, delka * cast * 0.75)]
        im = None
        ff = self.ffmpeg_cesta()
        if ff:
            with self._soubeh:
                for cas in casy:
                    try:
                        v = subprocess.run([ff, "-v", "error", "-ss", f"{cas:.3f}", "-i", zdroj, "-frames:v", "1",
                                            "-vf", f"scale='min({sirka},iw)':-2", "-f", "image2pipe", "-vcodec", "png", "-"],
                                           capture_output=True, timeout=30, creationflags=_bez_okna())
                    except (OSError, subprocess.TimeoutExpired):
                        break
                    if v.returncode == 0 and v.stdout:
                        try:
                            im = Image.open(io.BytesIO(v.stdout)).convert("RGB")
                            break
                        except Exception:
                            pass
        if im is None:
            try:
                import cv2
                cap = cv2.VideoCapture(zdroj)
                try:
                    for cas in casy:
                        cap.set(cv2.CAP_PROP_POS_MSEC, cas * 1000)
                        ok, snimek = cap.read()
                        if ok and snimek is not None:
                            im = Image.fromarray(cv2.cvtColor(snimek, cv2.COLOR_BGR2RGB))
                            break
                finally:
                    cap.release()
            except Exception:
                im = None
        if im is None:
            return None
        im.thumbnail((sirka, sirka), Image.LANCZOS)
        ven = io.BytesIO()
        im.save(ven, "JPEG", quality=85)
        return ven.getvalue()

    def _vyrob(self, zdroj, druh, rel, st, sirky):
        try:
            from PIL import Image, ImageOps
        except ImportError:
            return False
        try:
            if druh == "video":
                im = self._snimek_videa(zdroj)
                if im is None:
                    return False
            else:
                im = Image.open(zdroj)
                nejvetsi = max(sirky)
                im.draft("RGB", (nejvetsi * 2, nejvetsi * 2))
                im = ImageOps.exif_transpose(im)
            if im.mode not in ("RGB", "RGBA"):
                im = im.convert("RGBA" if ("A" in im.mode or "transparency" in im.info) else "RGB")
            vyroba = 0
            zaklad = im
            for sirka in sorted(sirky, reverse=True):
                kratsi = min(zaklad.size)
                meritko = min(1.0, sirka / max(1, kratsi))
                velikost = (max(1, round(zaklad.width * meritko)), max(1, round(zaklad.height * meritko)))
                if max(velikost) > 3 * sirka:
                    k = 3 * sirka / max(velikost)
                    velikost = (max(1, round(velikost[0] * k)), max(1, round(velikost[1] * k)))
                if velikost != zaklad.size:
                    zaklad = zaklad.copy()
                    zaklad.thumbnail(velikost, Image.LANCZOS, reducing_gap=2.0)
                cil = self._cesta_klice(self.klic(rel, st, sirka))
                os.makedirs(os.path.dirname(cil), exist_ok=True)
                docasny = f"{cil}.{os.getpid()}.{uuid.uuid4().hex[:6]}.tmp"
                zaklad.save(docasny, "WEBP", quality=75, method=4)
                os.replace(docasny, cil)
                vyroba += 1
            self._zapisu += vyroba
            if self._zapisu >= 300:
                self._zapisu = 0
                self.uklid()
            return vyroba > 0
        except Exception as e:
            self.log(f"galerie: náhled {rel} nejde vytvořit: {e}")
            return False

    def uklid(self):
        soubory, celkem = [], 0
        for koren, _, jmena in os.walk(self.slozka):
            for j in jmena:
                c = os.path.join(koren, j)
                try:
                    s = os.stat(c)
                except OSError:
                    continue
                soubory.append((s.st_mtime, s.st_size, c))
                celkem += s.st_size
        if celkem <= self.max_bajtu:
            return 0
        smazano = 0
        for _, velikost, c in sorted(soubory):
            if celkem <= self.max_bajtu * 0.8:
                break
            try:
                os.remove(c)
                celkem -= velikost
                smazano += 1
            except OSError:
                pass
        return smazano

    def predgeneruj(self, slozka_vystupu, pocet=300):
        import threading
        self._cil_predgenerovani = (slozka_vystupu, pocet)
        self._znovu.set()
        if self._vlakno and self._vlakno.is_alive():
            return
        self._vlakno = threading.Thread(target=self._smycka_predgenerovani, name="nahledy-galerie", daemon=True)
        self._vlakno.start()

    def _smycka_predgenerovani(self):
        _snizit_prioritu_vlakna()
        while not self._konec.is_set():
            if not self._znovu.wait(timeout=60):
                continue
            self._znovu.clear()
            slozka_vystupu, pocet = self._cil_predgenerovani
            try:
                polozky = [p for p in vypis(slozka_vystupu, pocet) if p["druh"] in ("obrazek", "video")][:pocet]
            except OSError:
                continue
            for p in polozky:
                if self._konec.is_set():
                    return
                if self.ma_vse(slozka_vystupu, p["soubor"]):
                    continue
                try:
                    if self.ziskej(slozka_vystupu, p["soubor"], ZAKLADNI_SIRKY[0]):
                        self.predgenerovano += 1
                except (ValueError, OSError):
                    pass
                time.sleep(0.02)

    def zastav(self):
        self._konec.set()
        self._znovu.set()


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


Z_MOBILU = "pocketcomfy_z_mobilu"
_ZAKAZANE_ZNAKY = re.compile(r'[\x00-\x1f<>:"/\\|?*]')


def jmeno_nahrani(nazev):
    if not isinstance(nazev, str):
        raise ValueError("chybí název")
    jmeno = nazev.replace("\\", "/").rsplit("/", 1)[-1]
    jmeno = _ZAKAZANE_ZNAKY.sub("_", jmeno).strip().strip(".")
    if not jmeno or jmeno in (".", "..") or len(jmeno) > 160:
        raise ValueError("neplatný název")
    if druh_souboru(jmeno) is None:
        raise ValueError("nepodporovaný druh souboru")
    return jmeno


def _sha256(cesta):
    import hashlib
    h = hashlib.sha256()
    with open(cesta, "rb") as f:
        for blok in iter(lambda: f.read(1 << 20), b""):
            h.update(blok)
    return h.hexdigest()


def _varianty(jmeno, pocet=1000):
    koren, pripona = os.path.splitext(jmeno)
    yield jmeno
    for i in range(2, pocet):
        yield f"{koren}_{i}{pripona}"


def najdi_shodny(slozka, nazev, velikost, sha):
    jmeno = jmeno_nahrani(nazev)
    cil = os.path.join(slozka, Z_MOBILU)
    for varianta in _varianty(jmeno):
        cesta = os.path.join(cil, varianta)
        if not os.path.exists(cesta):
            break
        try:
            if os.path.getsize(cesta) == int(velikost) and (not sha or _sha256(cesta) == sha.lower()):
                return Z_MOBILU + "/" + varianta
        except (OSError, ValueError):
            continue
    return None


def uloz_nahrany(slozka, nazev, docasny, sha_ocekavany=None):
    jmeno = jmeno_nahrani(nazev)
    sha = _sha256(docasny)
    if sha_ocekavany and sha != sha_ocekavany.lower():
        os.remove(docasny)
        raise ValueError("soubor dorazil poškozený (sha256 nesouhlasí)")
    velikost = os.path.getsize(docasny)
    shodny = najdi_shodny(slozka, jmeno, velikost, sha)
    if shodny:
        os.remove(docasny)
        return {"stav": "existuje", "soubor": shodny, "sha256": sha}
    cil = os.path.join(slozka, Z_MOBILU)
    os.makedirs(cil, exist_ok=True)
    for varianta in _varianty(jmeno):
        cesta = os.path.join(cil, varianta)
        try:
            os.link(docasny, cesta)
        except FileExistsError:
            continue
        except OSError:
            if os.path.exists(cesta):
                continue
            shutil.copyfile(docasny, cesta)
        os.remove(docasny)
        return {"stav": "nahrano", "soubor": Z_MOBILU + "/" + varianta, "sha256": sha}
    os.remove(docasny)
    raise ValueError("není volné jméno")


def smazane(slozka, od=0.0):
    kos = os.path.join(slozka, KOS)
    vysledek = []
    try:
        davky = os.listdir(kos)
    except OSError:
        davky = []
    for davka in davky:
        try:
            with open(os.path.join(kos, davka, "davka.json"), encoding="utf-8") as f:
                data = json.load(f)
        except (OSError, ValueError):
            continue
        cas = float(data.get("cas") or 0)
        if cas < (od or 0):
            continue
        for rel in data.get("soubory") or []:
            if isinstance(rel, str) and os.path.isfile(os.path.join(kos, davka, rel.replace("/", os.sep))):
                vysledek.append({"soubor": rel, "cas": cas, "davka": davka})
    vysledek.sort(key=lambda x: x["cas"], reverse=True)
    return {"smazane": vysledek, "ted": time.time()}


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
