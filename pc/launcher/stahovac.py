
import asyncio
import hashlib
import json
import os
import shutil
import time

import aiohttp

import hlasky
import llama_program

REZERVA_DISKU = 2 * 1024 ** 3
BLOK = 1024 * 1024
POKUSY = 3
ODSTUPY = (5, 15, 45)
STALL = 30
HF = "https://huggingface.co"


STEJNE_SLOZKY = {"text_encoders": ("clip",), "clip": ("text_encoders",),
                 "diffusion_models": ("unet",), "unet": ("diffusion_models",)}


def _hf_token(cfg):
    t = cfg.get("hf_token") or os.environ.get("HF_TOKEN")
    if t:
        return t
    p = os.path.expanduser("~/.cache/huggingface/token")
    try:
        return open(p, encoding="utf-8").read().strip()
    except OSError:
        return ""


def _url_zdroje(z):
    if z.get("typ") == "hf":
        return f"{HF}/{z['repo']}/resolve/{z.get('rev') or 'main'}/{z['cesta']}"
    return z.get("url", "")


class Stahovac:
    def __init__(self, manifest_cesta, models_dir, cfg, log):
        self.cfg = cfg
        self.log = log
        self.models_dir = models_dir
        dalsi = cfg.get("models_dalsi_dirs")
        self.dalsi_dirs = []
        for d in (dalsi if isinstance(dalsi, list) else []):
            if isinstance(d, str) and d.strip() and not self._stejna_slozka(d, models_dir) \
                    and not any(self._stejna_slozka(d, x) for x in self.dalsi_dirs):
                self.dalsi_dirs.append(d.strip())
        self.stavova_stara = os.path.join(models_dir, ".pocketcomfy")
        sluzby_dir = cfg.get("sluzby_dir")
        self.stavova = os.path.join(sluzby_dir, ".pocketcomfy") if isinstance(sluzby_dir, str) and sluzby_dir.strip() \
            else self.stavova_stara
        os.makedirs(self.stavova, exist_ok=True)
        self._prevzato = []
        with open(manifest_cesta, encoding="utf-8") as f:
            self.manifest = json.load(f)
        self.modely = self.manifest["modely"]
        self.karty = self.manifest["karty"]
        self.licence = self.manifest.get("licence", {})
        self.fronta = self._nacti("fronta.json", [])
        self.souhlasy = set(self._nacti("souhlasy.json", []))
        self.vybrane_karty = set(self._nacti("vybrane_karty.json", []))
        self.koren_sluzeb = cfg.get("sluzby_dir") or os.path.dirname(models_dir.rstrip("\\/"))
        self.higgs_root = ((cfg.get("higgs") or {}).get("root") or "").strip() or None
        self.sluzby = self.manifest.get("sluzby", {})
        for j, m in self._nacti("sluzby_modely.json", {}).items():
            self.modely.setdefault(j, m)
        self._uloha = None
        self._pauza = asyncio.Event()
        self._pauza.set()
        self._zrusit = set()
        self._session = None
        self._rychlost = {}
        for p in self.fronta:
            if p["stav"] in ("bezi", "pauza", "overuje"):
                p["stav"] = "ceka"
                part = self.cesta(p["soubor"]) + ".part" if p["soubor"] in self.modely else None
                p["stazeno"] = os.path.getsize(part) if part and os.path.isfile(part) else 0
        self._uloz()
        if self._prevzato:
            self.log(f"stahovač: stav ({', '.join(self._prevzato)}) převzat z {self.stavova_stara}, dál se ukládá do {self.stavova}")

    @staticmethod
    def _stejna_slozka(a, b):
        norm = lambda c: os.path.normcase(os.path.normpath(os.path.abspath(c.strip())))
        return norm(a) == norm(b)

    def _nacti(self, jmeno, vychozi):
        slozky = [self.stavova] + ([self.stavova_stara] if self.stavova_stara != self.stavova else [])
        for slozka in slozky:
            cesta = os.path.join(slozka, jmeno)
            if not os.path.isfile(cesta):
                continue
            try:
                with open(cesta, encoding="utf-8") as f:
                    data = json.load(f)
            except (OSError, ValueError):
                return vychozi
            if slozka != self.stavova:
                self._prevzato.append(jmeno)
            return data
        return vychozi

    def _uloz(self):
        sluzby_modely = {j: m for j, m in self.modely.items() if m.get("sluzba")}
        for jmeno, data in (("fronta.json", self.fronta), ("souhlasy.json", sorted(self.souhlasy)),
                            ("vybrane_karty.json", sorted(self.vybrane_karty)), ("sluzby_modely.json", sluzby_modely)):
            tmp = os.path.join(self.stavova, jmeno + ".tmp")
            with open(tmp, "w", encoding="utf-8") as f:
                json.dump(data, f, ensure_ascii=False, indent=1)
            os.replace(tmp, os.path.join(self.stavova, jmeno))

    def cesta(self, soubor):
        m = self.modely[soubor]
        koren = m.get("koren") or self.models_dir
        return os.path.join(koren, m["slozka"].replace("/", os.sep), m.get("soubor") or soubor)

    def _mozne_cesty(self, soubor):
        m = self.modely[soubor]
        cesty = [self.cesta(soubor)]
        for p in (self.cfg.get("mistni_pisar") or {}).values() if isinstance(self.cfg.get("mistni_pisar"), dict) else ():
            if isinstance(p, str) and m.get("sha256") and os.path.basename(p) in (m.get("soubor") or soubor, m.get("jinak")):
                cesty.append(p)
        if not m.get("koren"):
            jmeno = m.get("soubor") or soubor
            casti = m["slozka"].split("/")
            slozky = [m["slozka"]] + ["/".join([s] + casti[1:]) for s in STEJNE_SLOZKY.get(casti[0], ())]
            for i, sl in enumerate(slozky):
                rel = os.path.join(sl.replace("/", os.sep), jmeno)
                if i > 0:
                    cesty.append(os.path.join(self.models_dir, rel))
                for d in self.dalsi_dirs:
                    cesty += [os.path.join(d, rel), os.path.join(d, "models", rel)]
        return cesty

    def _sedi_velikost(self, soubor, cesta):
        vel = self.modely[soubor].get("velikost")
        if vel is None:
            return True
        return abs(os.path.getsize(cesta) - vel) <= vel // 1000

    def kde_je(self, soubor):
        if self.modely[soubor].get("program") == "llama":
            p = llama_program.z_configu(self.cfg) or llama_program.stazeny(self.cfg)
            if p:
                return p
        for c in self._mozne_cesty(soubor):
            try:
                if os.path.isfile(c) and self._sedi_velikost(soubor, c):
                    return c
            except OSError:
                continue
        return None

    def _vypis_repa(self, repo):
        import urllib.request
        hl = {"User-Agent": "PocketComfy"}
        t = _hf_token(self.cfg)
        if t:
            hl["Authorization"] = "Bearer " + t
        req = urllib.request.Request(f"{HF}/api/models/{repo}?blobs=true", headers=hl)
        d = json.loads(urllib.request.urlopen(req, timeout=60).read())
        return d.get("id") or repo, d.get("sha"), bool(d.get("gated")), d.get("siblings", [])

    async def zarad_sluzbu(self, sid):
        s = self.sluzby.get(sid)
        if not s:
            raise ValueError(f"neznámá služba {sid}")
        lic = s.get("licence")
        if lic and self.licence.get(lic, {}).get("souhlas") and lic not in self.souhlasy:
            return {"pridano": [], "preskoceno": {sid: "čeká na souhlas s licencí " + lic}}
        jmena = []
        for z in s.get("zdroje", []):
            if z.get("typ") != "hf":
                continue
            repo_id, rev, gated, soubory = await asyncio.get_running_loop().run_in_executor(None, self._vypis_repa, z["repo"])
            for sb in soubory:
                cesta = sb["rfilename"]
                if cesta.startswith(".git"):
                    continue
                klic = f"sluzba:{sid}:{cesta}"
                m = {"soubor": os.path.basename(cesta), "slozka": os.path.dirname(cesta), "koren": self.cil_sluzby(s),
                     "sluzba": sid, "popis": s["nazev"], "licence": lic, "soukromy": False,
                     "zdroje": [{"typ": "hf", "repo": repo_id, "cesta": cesta, "rev": rev, "gated": gated}]}
                if sb.get("size"):
                    m["velikost"] = sb["size"]
                if (sb.get("lfs") or {}).get("sha256"):
                    m["sha256"] = sb["lfs"]["sha256"]
                self.modely[klic] = m
                jmena.append(klic)
        self._uloz()
        return self.zarad(jmena)

    def cil_sluzby(self, s):
        cil = s["cil"]
        if self.higgs_root and cil.startswith("higgs/"):
            return os.path.join(self.higgs_root, *cil[len("higgs/"):].split("/"))
        return os.path.join(self.koren_sluzeb, *cil.split("/"))

    def stav_sluzby(self, sid):
        s = self.sluzby[sid]
        soubory = [j for j, m in self.modely.items() if m.get("sluzba") == sid]
        hotovo = [j for j in soubory if self.na_disku(j)]
        ve_fronte = [j for j in soubory if (self.polozka_fronty(j) or {}).get("stav") in ("ceka", "bezi", "pauza", "overuje")]
        cil = self.cil_sluzby(s)
        rucne = None
        if not any(z.get("typ") == "hf" for z in s.get("zdroje", [])):
            rucne = next((z.get("url") for z in s.get("zdroje", []) if z.get("url")), None)
            if os.path.isdir(cil) and os.listdir(cil):
                return {"id": sid, "nazev": s["nazev"], "velikost": s.get("velikost"), "licence": s.get("licence"), "cil": cil,
                        "znamo_souboru": 0, "hotovo": 0, "ve_fronte": 0, "stav": "hotovo", "stazeno_gb": 0, "rucne": rucne}
        if not soubory and os.path.isdir(cil) and os.listdir(cil):
            return {"id": sid, "rucne": rucne, "nazev": s["nazev"], "velikost": s.get("velikost"), "licence": s.get("licence"), "cil": cil,
                    "znamo_souboru": 0, "hotovo": 0, "ve_fronte": 0, "stav": "hotovo", "stazeno_gb": 0}
        return {"id": sid, "rucne": rucne, "nazev": s["nazev"], "velikost": s.get("velikost"), "licence": s.get("licence"), "cil": cil,
                "znamo_souboru": len(soubory), "hotovo": len(hotovo), "ve_fronte": len(ve_fronte),
                "stav": "hotovo" if soubory and len(hotovo) == len(soubory) else ("stahuje" if ve_fronte else ("castecne" if hotovo else "chybi")),
                "stazeno_gb": round(sum(self.modely[j].get("velikost", 0) for j in hotovo) / 1e9, 2)}

    def na_disku(self, soubor):
        return self.kde_je(soubor) is not None

    def polozka_fronty(self, soubor):
        return next((p for p in self.fronta if p["soubor"] == soubor), None)

    def stav_souboru(self, soubor):
        m = self.modely[soubor]
        p = self.polozka_fronty(soubor)
        if self.na_disku(soubor):
            stav = "hotovo"
        elif p:
            stav = p["stav"]
        elif m.get("soukromy"):
            stav = "soukromy"
        elif self._chybi_souhlas(soubor):
            stav = "souhlas"
        else:
            stav = "chybi"
        part = self.cesta(soubor) + ".part"
        rozdelano = os.path.getsize(part) if os.path.isfile(part) else 0
        return {"soubor": soubor, "slozka": m["slozka"], "velikost": m.get("velikost"), "licence": m.get("licence"),
                "soukromy": bool(m.get("soukromy")), "stav": stav, "stazeno": (p or {}).get("stazeno", rozdelano),
                "chyba": (p or {}).get("chyba"), "chyba_en": (p or {}).get("chyba_en"), "rychlost": self._rychlost.get(soubor), "karty": m.get("karty", {})}

    def _chybi_souhlas(self, soubor):
        lic = self.modely[soubor].get("licence")
        return bool(lic and self.licence.get(lic, {}).get("souhlas") and lic not in self.souhlasy)

    def prehled(self):
        modely = {s: self.stav_souboru(s) for s in self.modely}
        karty = []
        for kid, k in self.karty.items():
            nutne = [s["soubor"] for s in k["soubory"] if s["nutny"]]
            vsechny = [s["soubor"] for s in k["soubory"]]
            chybi_nutne = [s for s in nutne if modely[s]["stav"] != "hotovo"]
            chybi_vse = [s for s in vsechny if modely[s]["stav"] != "hotovo"]
            karty.append({
                "id": kid, "nazev": k["nazev"], "vychozi": k.get("vychozi", False), "skryta": k.get("skryta", False),
                "vybrana": kid in self.vybrane_karty, "sluzby": k.get("sluzby", []),
                "nutne_celkem": len(nutne), "nutne_hotovo": len(nutne) - len(chybi_nutne),
                "volitelne_celkem": len(vsechny) - len(nutne),
                "volitelne_hotovo": sum(1 for s in vsechny if s not in nutne and modely[s]["stav"] == "hotovo"),
                "gb_nutne": round(sum(self.modely[s].get("velikost", 0) for s in nutne) / 1e9, 1),
                "gb_chybi_nutne": round(sum(self.modely[s].get("velikost", 0) for s in chybi_nutne) / 1e9, 1),
                "gb_chybi_vse": round(sum(self.modely[s].get("velikost", 0) for s in chybi_vse) / 1e9, 1),
                "soukrome_chybi": [s for s in chybi_nutne if self.modely[s].get("soukromy")],
                "licence": sorted({self.modely[s].get("licence") for s in vsechny
                                   if self.licence.get(self.modely[s].get("licence"), {}).get("souhlas")}),
            })
        try:
            volno = shutil.disk_usage(self.models_dir).free
        except OSError:
            volno = None
        return {"models_dir": self.models_dir, "volno": volno, "karty": karty, "modely": modely,
                "fronta": self.fronta, "souhlasy": sorted(self.souhlasy), "licence": self.licence,
                "sluzby": {sid: self.stav_sluzby(sid) for sid in self.sluzby},
                "bezi": bool(self._uloha and not self._uloha.done()), "pozastaveno": not self._pauza.is_set()}

    def souhlas(self, lic):
        if lic not in self.licence:
            raise ValueError(f"neznámá licence {lic}")
        self.souhlasy.add(lic)
        self._uloz()

    def vyber_karty(self, karty, vybrat=True):
        for k in karty:
            if k not in self.karty:
                raise ValueError(f"neznámá karta {k}")
            (self.vybrane_karty.add if vybrat else self.vybrane_karty.discard)(k)
        self._uloz()

    def zarad(self, soubory=(), karty=(), volitelne=False):
        chtene = list(soubory)
        for kid in karty:
            if kid not in self.karty:
                raise ValueError(f"neznámá karta {kid}")
            chtene += [s["soubor"] for s in self.karty[kid]["soubory"] if s["nutny"] or volitelne]
        pridano, preskoceno = [], {}
        for s in dict.fromkeys(chtene):
            if s not in self.modely:
                preskoceno[s] = "není v manifestu"; continue
            if self.na_disku(s):
                preskoceno[s] = "už je na disku"; continue
            if self.modely[s].get("soukromy") or not self.modely[s].get("zdroje"):
                preskoceno[s] = "bez veřejného zdroje — dodat ručně"; continue
            if self._chybi_souhlas(s):
                preskoceno[s] = "čeká na souhlas s licencí " + self.modely[s]["licence"]; continue
            p = self.polozka_fronty(s)
            if p and p["stav"] in ("ceka", "bezi", "pauza"):
                preskoceno[s] = "už je ve frontě"; continue
            if p:
                self.fronta.remove(p)
            self.fronta.append({"soubor": s, "stav": "ceka", "stazeno": 0, "celkem": self.modely[s].get("velikost"),
                                "chyba": None, "od": None})
            pridano.append(s)
        self._uloz()
        self.start()
        return {"pridano": pridano, "preskoceno": preskoceno}

    def zrus(self, soubor):
        p = self.polozka_fronty(soubor)
        if not p:
            return False
        if p["stav"] == "bezi":
            self._zrusit.add(soubor)
        else:
            self.fronta.remove(p)
            part = self.cesta(soubor) + ".part"
            if os.path.isfile(part):
                os.remove(part)
            self._uloz()
        return True

    def pozastav(self):
        self._pauza.clear()

    def pokracuj(self):
        self._pauza.set()
        self.start()

    def vycisti(self):
        self.fronta = [p for p in self.fronta if p["stav"] in ("ceka", "bezi", "pauza")]
        self._uloz()

    async def over(self, soubor):
        m = self.modely[soubor]
        c = self.kde_je(soubor) or self.cesta(soubor)
        if not os.path.isfile(c):
            return {"soubor": soubor, "ok": False, "chyba": "není na disku"}
        if not m.get("sha256"):
            return {"soubor": soubor, "ok": None, "chyba": "manifest sha256 nezná"}
        h = (await asyncio.get_running_loop().run_in_executor(None, self._sha_souboru, c, None)).hexdigest()
        return {"soubor": soubor, "ok": h == m["sha256"], "sha256": h}

    def kontrola_grafu(self, graf):
        pripony = (".safetensors", ".gguf", ".sft", ".pt", ".pth", ".ckpt", ".onnx")
        jmena = set()
        for uzel in (graf or {}).values():
            if not isinstance(uzel, dict):
                continue
            for v in (uzel.get("inputs") or {}).values():
                if isinstance(v, str) and v.lower().endswith(pripony):
                    jmena.add(v.replace("\\", "/").split("/")[-1])
        chybi, neznam = [], []
        for j in sorted(jmena):
            if j in self.modely:
                s = self.stav_souboru(j)
                if s["stav"] != "hotovo":
                    chybi.append(s)
            else:
                neznam.append(j)
        return {"ok": not chybi, "chybi": chybi, "neznam": neznam,
                "gb_chybi": round(sum(self.modely[s["soubor"]].get("velikost", 0) for s in chybi) / 1e9, 1)}

    def odeber_kartu(self, kid):
        if kid not in self.karty:
            raise ValueError(f"neznámá karta {kid}")
        self.vybrane_karty.discard(kid)
        stazene = {k for k, karta in self.karty.items()
                   if k != kid and karta["soubory"] and all(self.na_disku(x["soubor"]) for x in karta["soubory"] if x["nutny"])}
        drzi = {s["soubor"] for k in (self.vybrane_karty | stazene) if k != kid for s in self.karty[k]["soubory"]}
        smazane = []
        for s in self.karty[kid]["soubory"]:
            soubor = s["soubor"]
            if soubor in drzi or self.modely[soubor].get("soukromy"):
                continue
            self.zrus(soubor)
            c = self.cesta(soubor)
            if os.path.isfile(c):
                os.remove(c)
                smazane.append(soubor)
        self._uloz()
        return smazane

    def start(self):
        if self._uloha is None or self._uloha.done():
            self._uloha = asyncio.get_running_loop().create_task(self._beh())

    async def zavri(self):
        self._pauza.set()
        if self._uloha and not self._uloha.done():
            self._uloha.cancel()
            try:
                await self._uloha
            except (asyncio.CancelledError, Exception):
                pass
        if self._session:
            await self._session.close()
            self._session = None

    async def _beh(self):
        try:
            while True:
                await self._pauza.wait()
                p = next((p for p in self.fronta if p["stav"] == "ceka"), None)
                if not p:
                    return
                p["stav"] = "bezi"
                p["od"] = time.strftime("%Y-%m-%d %H:%M:%S")
                p["chyba"] = p["chyba_en"] = None
                self._uloz()
                try:
                    await self._stahni(p)
                    p["stav"] = "hotovo"
                    self.log(f"stahovač: hotovo {p['soubor']}")
                except asyncio.CancelledError:
                    p["stav"] = "ceka"
                    self._uloz()
                    raise
                except _Zruseno:
                    self.fronta.remove(p)
                    part = self.cesta(p["soubor"]) + ".part"
                    if os.path.isfile(part):
                        os.remove(part)
                    self.log(f"stahovač: zrušeno {p['soubor']}")
                except Exception as e:
                    p["stav"] = "chyba"
                    v = e.args[0] if isinstance(e, _ChybaStahovani) else hlasky.hl("stah_selhalo")
                    p["chyba"], p["chyba_en"] = str(v)[:300], hlasky.en(v)[:300]
                    self.log(f"stahovač: CHYBA {p['soubor']}: {e}")
                finally:
                    self._rychlost.pop(p["soubor"], None)
                    self._uloz()
        finally:
            if self._session:
                await self._session.close()
                self._session = None

    def _hlavicky(self, z):
        h = {"User-Agent": "PocketComfy"}
        if z.get("typ") == "hf":
            t = _hf_token(self.cfg)
            if t:
                h["Authorization"] = "Bearer " + t
        elif "civitai.com" in z.get("url", "") and self.cfg.get("civitai_token"):
            h["Authorization"] = "Bearer " + self.cfg["civitai_token"]
        return h

    @staticmethod
    def _sha_souboru(cesta, limit):
        h = hashlib.sha256()
        zbyva = limit
        with open(cesta, "rb") as f:
            while True:
                n = BLOK if zbyva is None else min(BLOK, zbyva)
                if n <= 0:
                    break
                blok = f.read(n)
                if not blok:
                    break
                h.update(blok)
                if zbyva is not None:
                    zbyva -= len(blok)
        return h

    async def _stahni(self, p):
        soubor = p["soubor"]
        m = self.modely[soubor]
        cil = self.cesta(soubor)
        part = cil + ".part"
        os.makedirs(os.path.dirname(cil), exist_ok=True)
        if self._session is None:
            self._session = aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=None, sock_connect=30, sock_read=STALL))
        posledni = None
        pokus = 0
        while pokus < POKUSY:
            for z in m["zdroje"]:
                url = _url_zdroje(z)
                if not url:
                    continue
                try:
                    await self._stahni_z(url, self._hlavicky(z), m, p, part)
                    if await self._dokonci(m, p, part, cil):
                        return
                except _Zruseno:
                    raise
                except _Pauza:
                    await self._pauza.wait()
                    p["stav"] = "bezi"
                    pokus = -1
                    break
                except (aiohttp.ClientError, asyncio.TimeoutError, OSError, _ChybaStahovani) as e:
                    posledni = e
                    if isinstance(e, _ChybaStahovani) and e.konec:
                        raise
                    self.log(f"stahovač: {soubor} pokus {pokus + 1}/{POKUSY} ({type(e).__name__}: {str(e)[:120]})")
            pokus += 1
            if 0 < pokus < POKUSY:
                await asyncio.sleep(ODSTUPY[pokus - 1])
        self.log(f"stahovač: {soubor} nestaženo po {POKUSY} pokusech: {posledni!r}")
        raise _ChybaStahovani(hlasky.hl("stah_pokusy", n=POKUSY))

    async def _stahni_z(self, url, hlavicky, m, p, part):
        celkem = m.get("velikost")
        mam = os.path.getsize(part) if os.path.isfile(part) else 0
        if celkem and mam > celkem:
            os.remove(part)
            mam = 0
        if celkem and mam == celkem:
            return
        volno = shutil.disk_usage(os.path.dirname(part)).free
        if celkem and volno < (celkem - mam) + REZERVA_DISKU:
            raise _ChybaStahovani(hlasky.hl("stah_misto", volno=f"{volno / 1e9:.1f}", chce=f"{(celkem - mam + REZERVA_DISKU) / 1e9:.1f}"), konec=True)
        if mam:
            hlavicky = dict(hlavicky, Range=f"bytes={mam}-")
        async with self._session.get(url, headers=hlavicky, allow_redirects=True) as r:
            if r.status == 416:
                return
            if r.status == 429:
                cekat = r.headers.get("Retry-After") or r.headers.get("RateLimit-Reset") or "60"
                try:
                    cekat = min(int(float(cekat)), 600)
                except ValueError:
                    cekat = 60
                self.log(f"stahovač: 429 od {r.host}, čekám {cekat} s")
                await asyncio.sleep(cekat)
                raise _ChybaStahovani("limit požadavků (429)")
            if r.status in (401, 403):
                raise _ChybaStahovani(hlasky.hl("stah_pristup"), konec=True)
            if r.status == 404:
                raise _ChybaStahovani(hlasky.hl("stah_neni"), konec=True)
            if r.status not in (200, 206):
                raise _ChybaStahovani(f"HTTP {r.status}")
            if mam and r.status == 200:
                mam = 0
            delka = r.headers.get("Content-Length")
            if r.status == 200 and delka and celkem is None:
                celkem = p["celkem"] = int(delka)
            rezim = "ab" if (mam and r.status == 206) else "wb"
            t0 = time.time()
            od_t0 = mam
            with open(part, rezim) as f:
                if rezim == "wb":
                    f.truncate(0)
                async for blok in r.content.iter_chunked(BLOK):
                    if p["soubor"] in self._zrusit:
                        self._zrusit.discard(p["soubor"])
                        raise _Zruseno()
                    if not self._pauza.is_set():
                        f.flush()
                        self.log(f"stahovač: pauza u {p['soubor']} ({mam / 1e9:.2f} GB)")
                        p["stav"] = "pauza"
                        self._uloz()
                        raise _Pauza()
                    f.write(blok)
                    mam += len(blok)
                    p["stazeno"] = mam
                    dt = time.time() - t0
                    if dt > 1:
                        self._rychlost[p["soubor"]] = int((mam - od_t0) / dt)

    async def _dokonci(self, m, p, part, cil):
        if not os.path.isfile(part):
            return False
        vel = os.path.getsize(part)
        if m.get("velikost") and vel != m["velikost"]:
            if vel < m["velikost"]:
                raise _ChybaStahovani(f"přenos skončil předčasně ({vel} z {m['velikost']} B)")
            os.remove(part)
            self.log(f"stahovač: {p['soubor']} je větší než v manifestu ({vel} > {m['velikost']} B)")
            raise _ChybaStahovani(hlasky.hl("stah_jiny"), konec=True)
        if m.get("sha256"):
            p["stav"] = "overuje"
            h = (await asyncio.get_running_loop().run_in_executor(None, self._sha_souboru, part, None)).hexdigest()
            p["stav"] = "bezi"
            if h != m["sha256"]:
                os.remove(part)
                p["stazeno"] = 0
                self.log(f"stahovač: {p['soubor']} sha256 nesedí ({h[:12]}… ≠ {m['sha256'][:12]}…), smazáno")
                raise _ChybaStahovani(hlasky.hl("stah_jiny"), konec=True)
        os.replace(part, cil)
        if m.get("program") == "llama":
            zipy = [x.get("soubor") or j for j, x in self.modely.items() if x.get("program") == "llama"]
            await asyncio.get_running_loop().run_in_executor(None, llama_program.rozbal, os.path.dirname(cil), zipy)
        p["stazeno"] = vel
        return True


class _ChybaStahovani(Exception):
    def __init__(self, zprava, konec=False):
        super().__init__(zprava)
        self.konec = konec


class _Zruseno(Exception):
    pass


class _Pauza(Exception):
    pass
