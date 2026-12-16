import hashlib
import json
import os
import re
import shutil
import statistics
import subprocess
import tempfile
import threading
import time

VERZE = 1

DUP_YDIF = 0.02
FREEZE_RUN = 3
DUP_POHYB = 1.5
STOJI_CHYBA = 0.80
STOJI_UPOZORNENI_S = 1.0
FLASH_Y = 6.0
BLIKANI_UPOZORNENI = 0.6
BLIKANI_CHYBA = 1.5
CERNA_YMAX = 20
BRNG_INFO = 2.0
SPICKA_DBTP = -1.0
TICHO_LUFS = -50.0
SCDET_T = 12
KAD_STRIH = 25.0
KAD_OKOLI = 1.2
KAD_POKLES = 0.35
KAD_SKOK = 1.3
KAD_MAX_FPS = 31.0
KAD_OPAKOVANI = 3
Y_NA_SEDOU = 255.0 / 219.0
KAD_ZMENSENI = "crop=iw-1:ih-1:1:1,scale=trunc(iw/2):trunc(ih/2):flags=area,scale=trunc(iw/2):trunc(ih/2):flags=neighbor"

_KV = re.compile(r"^lavfi\.([A-Za-z0-9_.]+)=(.*)$")



def parse_frames(text):
    frames, cur = [], None
    for line in text.splitlines():
        if line.startswith("frame:"):
            cur = {}
            m = re.search(r"pts_time:([0-9.\-]+)", line)
            if m:
                cur["t"] = float(m.group(1))
            frames.append(cur)
            continue
        m = _KV.match(line.strip())
        if m and cur is not None:
            try:
                cur[m.group(1)] = float(m.group(2))
            except ValueError:
                cur[m.group(1)] = m.group(2)
    return frames


def parse_loudness(stderr):
    if "Summary:" not in stderr:
        return None
    tail = stderr[stderr.rfind("Summary:"):]
    i = re.search(r"I:\s*(-?[0-9.]+|-inf)\s*LUFS", tail)
    p = re.search(r"True peak:\s*Peak:\s*(-?[0-9.]+|-inf)\s*dBFS", tail, re.S) or re.search(r"Peak:\s*(-?[0-9.]+|-inf)\s*dBFS", tail)
    if not i:
        return None
    f = lambda m: None if not m or m.group(1) == "-inf" else float(m.group(1))
    return {"lufs": f(i), "peak": f(p)}


def parse_probe(text):
    try:
        d = json.loads(text or "{}")
    except ValueError:
        return {}
    out = {"audio": False}
    for s in d.get("streams") or []:
        if s.get("codec_type") == "audio":
            out["audio"] = True
        elif s.get("codec_type") == "video" and "width" not in out:
            out["width"], out["height"] = s.get("width"), s.get("height")
            for k in ("avg_frame_rate", "r_frame_rate"):
                try:
                    a, b = (s.get(k) or "0/0").split("/")
                    if float(b) > 0 and float(a) > 0:
                        out["fps"] = float(a) / float(b)
                        break
                except ValueError:
                    pass
            try:
                out["frames"] = int(s.get("nb_frames"))
            except (TypeError, ValueError):
                pass
    try:
        out["duration"] = float((d.get("format") or {}).get("duration"))
    except (TypeError, ValueError):
        pass
    return out


def _runs(indexy):
    runs, run = [], []
    for i in indexy:
        if run and i == run[-1] + 1:
            run.append(i)
        else:
            if run:
                runs.append(run)
            run = [i]
    if run:
        runs.append(run)
    return runs


def kadence(d, fps):
    strih = [x > KAD_STRIH for x in d]
    pod = []
    for i in range(1, len(d)):
        if strih[i - 1] or strih[i]:
            continue
        ok = [x for x, s in zip(d[max(0, i - 4):i + 4], strih[max(0, i - 4):i + 4]) if not s]
        okoli = statistics.median(ok) if ok else 0.0
        if okoli > KAD_OKOLI and d[i] < KAD_POKLES * d[i - 1] and d[i - 1] > KAD_SKOK * okoli:
            pod.append(i)
    okno = max(1, int(round(2 * (fps or 24))))
    vzor = [i for i in pod if sum(1 for j in pod if abs(j - i) <= okno) >= KAD_OPAKOVANI]
    return pod, vzor


def rozbor(fr, kad, fps, loud=None, ma_zvuk=False):
    n = len(fr)
    if not fps or fps <= 0:
        fps = ((n - 1) / (fr[-1].get("t", 0) - fr[0].get("t", 0))) if n > 1 and fr[-1].get("t", 0) > fr[0].get("t", 0) else 24.0
    y = [f.get("signalstats.YAVG", 0.0) for f in fr]
    ydif = [f.get("signalstats.YDIF", 0.0) for f in fr]
    cerne = [i for i, f in enumerate(fr) if f.get("signalstats.YMAX", 255) <= CERNA_YMAX]
    cerne_mn = set(cerne)
    flashes = [i for i in range(1, n - 1)
               if (y[i] - y[i - 1]) * (y[i] - y[i + 1]) > 0 and min(abs(y[i] - y[i - 1]), abs(y[i] - y[i + 1])) >= FLASH_Y
               and abs(y[i + 1] - y[i - 1]) <= 0.5 * min(abs(y[i] - y[i - 1]), abs(y[i] - y[i + 1]))
               and i not in cerne_mn]
    zahlti = set(flashes) | {r[0] for r in _runs(cerne) if len(r) <= 2} | {r[-1] for r in _runs(cerne) if len(r) <= 2}
    strihy = [i for i, f in enumerate(fr) if "scd.time" in f and i not in zahlti and (i - 1) not in zahlti]
    strihy_mn = set(strihy)
    same = [k for k in range(1, n) if ydif[k] < DUP_YDIF and k not in cerne_mn]
    runs = _runs(same)
    same_mn = set(same)

    def v_pohybu(i):
        okoli = [ydif[j] for j in range(max(1, i - 4), min(n, i + 5)) if j not in same_mn]
        return bool(okoli) and statistics.median(okoli) >= DUP_POHYB
    dups = [i for r in runs if len(r) < FREEZE_RUN for i in r if v_pohybu(i)]
    zamrzle = [r for r in runs if len(r) >= FREEZE_RUN]
    stoji = sum(len(r) for r in zamrzle)
    nejdelsi = max(zamrzle, key=len) if zamrzle else []
    def u_strihu(i):
        return any(j in strihy_mn for j in (i - 1, i, i + 1, i + 2))
    flick = [abs(y[i] - (y[i - 1] + y[i + 1]) / 2) for i in range(1, n - 1)
             if not u_strihu(i) and not zahlti.intersection((i - 1, i, i + 1))
             and i not in cerne_mn and (i - 1) not in cerne_mn and (i + 1) not in cerne_mn]
    cerne_rady = _runs(cerne)
    cerne_uprostred = [r for r in cerne_rady if r[0] > 0 and r[-1] < n - 1]
    d = [f.get("signalstats.YDIF", 0.0) * Y_NA_SEDOU for f in kad][1:]
    pod, vzor = kadence(d, fps) if fps <= KAD_MAX_FPS else ([], [])
    blur = [f["blur"] for f in fr if isinstance(f.get("blur"), float) and f["blur"] == f["blur"]]
    def t(i):
        if 0 <= i < n and isinstance(fr[i].get("t"), float):
            return round(fr[i]["t"] - (fr[0].get("t") or 0.0), 2)
        return round(i / fps, 2)
    return {
        "snimku": n, "fps": round(fps, 3), "delka_s": round(n / fps, 2) if fps else None,
        "pohyb": round(statistics.median(ydif[1:]), 3) if n > 1 else 0.0,
        "stoji_podil": round(stoji / max(1, n - 1), 3), "stoji_nejdel_s": round(len(nejdelsi) / fps, 2),
        "stoji_od_s": t(nejdelsi[0] - 1) if nejdelsi else None,
        "zdvojene": [t(i) for i in dups],
        "kadence_vzor": sorted({t(i + 1) for i in vzor}), "kadence_podezrele": len(pod),
        "strihy": [t(i) for i in strihy],
        "blikani": round(statistics.fmean(flick), 3) if flick else 0.0,
        "zablesky": [t(i) for i in flashes],
        "cerne_snimky": len(cerne), "cerne_uprostred": [[t(r[0]), len(r)] for r in cerne_uprostred],
        "brng": round(statistics.fmean([f.get("signalstats.BRNG", 0.0) for f in fr] or [0.0]) * 100, 2),
        "ymin": min((f.get("signalstats.YMIN", 255) for f in fr), default=None),
        "ymax": max((f.get("signalstats.YMAX", 0) for f in fr), default=None),
        "ostrost": round(statistics.fmean(blur), 3) if blur else None,
        "zvuk": bool(ma_zvuk), "lufs": (loud or {}).get("lufs"), "spicka_dbtp": (loud or {}).get("peak"),
    }


def _c(x, nd=1, en=False):
    s = f"{x:.{nd}f}".replace("-", "−")
    return s if en else s.replace(".", ",")


def _casy(seznam, en=False, max_n=6):
    return ", ".join(_c(x, 1, en) + " s" for x in seznam[:max_n]) + ((" and more" if en else " a dál") if len(seznam) > max_n else "")


def nalezy(m):
    out = []

    def add(klic, uroven, text, text_en, cas=None):
        out.append({"klic": klic, "uroven": uroven, "text": text, "text_en": text_en, "cas": cas})

    if m.get("snimku", 0) < 2:
        add("cteni", "chyba", "Video nejde přečíst nebo nemá obraz.", "The video cannot be read or has no picture.")
        return out
    if m["stoji_podil"] > STOJI_CHYBA:
        p = round(m["stoji_podil"] * 100)
        add("stoji", "chyba", f"Obraz se nehýbe – stojí {p} % délky videa.", f"The picture does not move – it is still for {p} % of the video.", 0.0)
    elif m["stoji_nejdel_s"] >= STOJI_UPOZORNENI_S:
        add("stoji", "upozorneni", f"Obraz stojí {_c(m['stoji_nejdel_s'])} s v kuse.",
            f"The picture stands still for {_c(m['stoji_nejdel_s'], 1, True)} s.", m.get("stoji_od_s"))
    if m["kadence_vzor"]:
        add("kadence", "chyba", "Pohyb seká (nerovnoměrná kadence snímků – po skoku přijde skoro stejný snímek) v čase "
            + _casy(m["kadence_vzor"]) + ".",
            "Motion stutters (uneven frame cadence – a jump followed by an almost identical frame) at "
            + _casy(m["kadence_vzor"], True) + ".", m["kadence_vzor"][0])
    if len(m["zdvojene"]) >= 2:
        n = len(m["zdvojene"])
        add("zdvojene", "upozorneni", f"Zdvojené snímky ({n}) – pohyb v těch místech cukne: " + _casy(m["zdvojene"]) + ".",
            f"Duplicate frames ({n}) – motion jerks at " + _casy(m["zdvojene"], True) + ".", m["zdvojene"][0])
    if m["zablesky"]:
        add("zablesk", "upozorneni", "Jednosnímkový záblesk (snímek výrazně světlejší nebo tmavší než oba sousední) v čase "
            + _casy(m["zablesky"]) + ".",
            "Single-frame flash (a frame much brighter or darker than both neighbours) at " + _casy(m["zablesky"], True) + ".",
            m["zablesky"][0])
    if m["blikani"] > BLIKANI_UPOZORNENI:
        silne = m["blikani"] > BLIKANI_CHYBA
        add("blikani", "chyba" if silne else "upozorneni",
            f"Obraz {'výrazně ' if silne else ''}bliká (kolísání jasu {_c(m['blikani'], 2)}).",
            f"The picture {'strongly ' if silne else ''}flickers (brightness fluctuation {_c(m['blikani'], 2, True)}).")
    for zacatek, pocet in m["cerne_uprostred"][:4]:
        if pocet <= 2:
            add("cerna", "upozorneni", f"Černý snímek uprostřed videa v čase {_c(zacatek)} s.",
                f"Black frame in the middle of the video at {_c(zacatek, 1, True)} s.", zacatek)
        else:
            d = pocet / m["fps"]
            add("cerna", "info", f"Černá {_c(d)} s od {_c(zacatek)} s (stmívačka?).",
                f"Black for {_c(d, 1, True)} s from {_c(zacatek, 1, True)} s (a fade?).", zacatek)
    if m["strihy"]:
        n = len(m["strihy"])
        add("strih", "info", f"Střih ({n}×) v čase " + _casy(m["strihy"])
            + " – u videa z jednoho záběru zkontrolujte, jestli ho tam model neudělal.",
            f"Cut ({n}×) at " + _casy(m["strihy"], True) + " – in a single-shot video check whether the model made it.",
            m["strihy"][0])
    if m["brng"] > BRNG_INFO:
        add("urovne", "info", f"{_c(m['brng'])} % bodů je mimo televizní rozsah 16–235.",
            f"{_c(m['brng'], 1, True)} % of pixels are outside the TV range 16–235.")
    if m["zvuk"]:
        if m.get("lufs") is None or m["lufs"] < TICHO_LUFS:
            add("zvuk", "upozorneni", "Zvuková stopa je tichá.", "The audio track is silent.")
        else:
            pk = m.get("spicka_dbtp")
            add("hlasitost", "info", f"Hlasitost {_c(m['lufs'])} LUFS" + (f", špička {_c(pk)} dBTP" if pk is not None else "") + ".",
                f"Loudness {_c(m['lufs'], 1, True)} LUFS" + (f", peak {_c(pk, 1, True)} dBTP" if pk is not None else "") + ".")
            if pk is not None and pk > SPICKA_DBTP:
                add("spicka", "upozorneni", f"Špička zvuku {_c(pk)} dBTP je nad −1 dBTP – hrozí zkreslení.",
                    f"Audio peak {_c(pk, 1, True)} dBTP is above −1 dBTP – it may distort.")
    else:
        add("zvuk", "info", "Bez zvukové stopy.", "No audio track.")
    return out


def souhrn(seznam):
    chyb = sum(1 for x in seznam if x["uroven"] == "chyba")
    upoz = sum(1 for x in seznam if x["uroven"] == "upozorneni")
    return {"uroven": "chyba" if chyb else "upozorneni" if upoz else "ok", "chyb": chyb, "upozorneni": upoz}



def _priznaky():
    if os.name != "nt":
        return 0
    return getattr(subprocess, "CREATE_NO_WINDOW", 0) | 0x00004000


def _ffprobe_vedle(ffmpeg):
    d, jmeno = os.path.split(ffmpeg)
    kandidat = os.path.join(d, jmeno.lower().replace("ffmpeg", "ffprobe"))
    return kandidat if d and os.path.isfile(kandidat) else (shutil.which("ffprobe") or "")


def mer(cesta, ffmpeg=None, timeout=1800):
    cesta = os.path.abspath(cesta)
    ff = ffmpeg or shutil.which("ffmpeg") or ""
    if not ff:
        raise RuntimeError("Na počítači chybí ffmpeg – kontrola videa nejde změřit.")
    fp = _ffprobe_vedle(ff)
    info = {}
    if fp:
        p = subprocess.run([fp, "-v", "error", "-show_entries",
                            "stream=codec_type,width,height,avg_frame_rate,r_frame_rate,nb_frames:format=duration",
                            "-of", "json", cesta], capture_output=True, timeout=60, creationflags=_priznaky())
        info = parse_probe(p.stdout.decode("utf-8", "replace"))
    zvuk = bool(info.get("audio"))
    with tempfile.TemporaryDirectory(prefix="kontrola_") as tmp:
        vetev = (f"[0:v:0]split=2[a][b];"
                 f"[a]scale=960:-2:flags=area,format=yuv420p,signalstats,blurdetect=block_pct=80,scdet=t={SCDET_T},"
                 f"metadata=mode=print:file=-[va];"
                 f"[b]{KAD_ZMENSENI},format=yuv444p,signalstats,"
                 f"metadata=mode=print:key=lavfi.signalstats.YDIF:file=kad.txt[vb]")
        vystupy = ["-map", "[va]", "-f", "null", "-", "-map", "[vb]", "-f", "null", "-"]
        if zvuk:
            vetev += ";[0:a:0]ebur128=peak=true:framelog=verbose[aa]"
            vystupy += ["-map", "[aa]", "-f", "null", "-"]
        args = [ff, "-v", "info", "-nostdin", "-hide_banner", "-threads", "4", "-i", cesta,
                "-filter_complex_threads", "2", "-filter_complex", vetev] + vystupy
        p = subprocess.run(args, capture_output=True, timeout=timeout, cwd=tmp, creationflags=_priznaky())
        err = p.stderr.decode("utf-8", "replace")
        if p.returncode != 0:
            radek = next((r for r in reversed(err.strip().splitlines()) if r.strip()), "")
            raise RuntimeError("Video se nepodařilo přečíst: " + radek[-200:])
        fr = parse_frames(p.stdout.decode("utf-8", "replace"))
        try:
            with open(os.path.join(tmp, "kad.txt"), encoding="utf-8", errors="replace") as f:
                kad = parse_frames(f.read())
        except OSError:
            kad = []
    loud = parse_loudness(err) if zvuk else None
    m = rozbor(fr, kad, info.get("fps"), loud, zvuk)
    m["sirka"], m["vyska"] = info.get("width"), info.get("height")
    seznam = nalezy(m)
    return {"mereni": m, "nalezy": seznam, "souhrn": souhrn(seznam)}



class Kontrola:

    def __init__(self, slozka, ffmpeg=None, log=None):
        self.slozka = slozka
        self.ffmpeg = ffmpeg
        self.log = log or (lambda *_: None)
        self._zamek = threading.Lock()
        self._bezi = {}
        self._chyby = {}
        self._fronta = []
        self._vlakno = None
        os.makedirs(slozka, exist_ok=True)

    @staticmethod
    def klic(cesta, st):
        return hashlib.sha1(f"{VERZE}|{os.path.normcase(cesta)}|{st.st_size}|{st.st_mtime_ns}".encode("utf-8")).hexdigest()

    def _soubor(self, klic):
        return os.path.join(self.slozka, klic + ".json")

    def stav(self, cesta, znovu=False):
        st = os.stat(cesta)
        k = self.klic(cesta, st)
        soubor = self._soubor(k)
        with self._zamek:
            if znovu:
                self._chyby.pop(k, None)
                if os.path.isfile(soubor):
                    os.remove(soubor)
            elif os.path.isfile(soubor):
                try:
                    with open(soubor, encoding="utf-8") as f:
                        return {"stav": "hotovo", "vysledek": json.load(f)}
                except (OSError, ValueError):
                    pass
            if k in self._chyby:
                return {"stav": "chyba", "chyba": self._chyby[k]}
            if not self._bezi.get(k):
                self._bezi[k] = True
                self._fronta.append((k, cesta))
                if self._vlakno is None or not self._vlakno.is_alive():
                    self._vlakno = threading.Thread(target=self._smycka, name="kontrola-videa", daemon=True)
                    self._vlakno.start()
        return {"stav": "meri"}

    def _smycka(self):
        while True:
            with self._zamek:
                if not self._fronta:
                    self._vlakno = None
                    return
                k, cesta = self._fronta.pop(0)
            zacatek = time.time()
            try:
                v = mer(cesta, self.ffmpeg)
                v["zmereno"] = int(time.time())
                tmp = self._soubor(k) + ".tmp"
                with open(tmp, "w", encoding="utf-8", newline="\n") as f:
                    json.dump(v, f, ensure_ascii=False)
                os.replace(tmp, self._soubor(k))
                self.log(f"kontrola videa: {os.path.basename(cesta)} {v['souhrn']['uroven']} za {time.time() - zacatek:.0f} s")
            except Exception as e:
                with self._zamek:
                    self._chyby[k] = str(e) or e.__class__.__name__
                self.log(f"kontrola videa: {os.path.basename(cesta)} selhala: {e}")
            finally:
                with self._zamek:
                    self._bezi.pop(k, None)
