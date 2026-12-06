import asyncio
import hashlib
import json
import os
import re
import time
import urllib.parse

import aiohttp

CIVITAI = "https://civitai.com/api/v1/model-versions/by-hash/"
VERZE_CACHE = 1


def rodina_ze_zakladu(zaklad: str) -> str | None:
    z = (zaklad or "").lower().replace("_", " ").replace("-", " ")
    if not z:
        return None
    pravidla = [
        ("qwen image 2.1", "QWEN21"), ("qwen image 21", "QWEN21"), ("qwen21", "QWEN21"),
        ("qwen", "QWEN"),
        ("klein 9b", "KLEIN9B"), ("klein9b", "KLEIN9B"), ("klein 4b", "KLEIN4B"), ("klein4b", "KLEIN4B"),
        ("flux.2", "FLUX2"), ("flux 2", "FLUX2"), ("flux2", "FLUX2"),
        ("flux.3", "FLUX3"), ("flux 3", "FLUX3"), ("flux3", "FLUX3"),
        ("flux", "FLUX1"),
        ("h3 image", "H3IMAGE"), ("h3image", "H3IMAGE"),
        ("minimax", "H3"), ("h3", "H3"),
        ("wan", "WAN"), ("ltx", "LTX"), ("hunyuan", "HUNYUAN"),
        ("z image", "ZIMAGE"), ("zimage", "ZIMAGE"), ("ernie", "ERNIE"), ("krea", "KREA2"),
        ("sdxl", "SDXL"), ("stable diffusion xl", "SDXL"), ("pony", "SDXL"), ("illustrious", "SDXL"), ("noobai", "SDXL"),
        ("sd 1.5", "SD15"), ("sd 1", "SD15"), ("sd15", "SD15"), ("stable diffusion v1", "SD15"),
    ]
    for vzor, r in pravidla:
        if vzor in z:
            return r
    return None


NESMYSL = re.compile(r"^(lora|last|output|model|my_first_lora.*|training_.*|.*\d{8,}.*|untitled.*)$", re.I)


def citelny_nazev(z: dict, jmeno: str) -> str | None:
    n = (z.get("nazev") or "").strip()
    if not n or (z.get("zdroj") != "civitai" and NESMYSL.match(n)):
        return None
    return n


def _z_metadat(m: dict) -> dict:
    nazev = (m.get("modelspec.title") or m.get("ss_output_name") or "").strip()
    zaklad = (m.get("modelspec.architecture") or m.get("ss_base_model_version") or "").strip()
    slova = []
    for klic in ("modelspec.trigger_phrase", "ss_trigger_words"):
        hodnota = m.get(klic)
        if isinstance(hodnota, str) and hodnota.strip():
            slova += [s.strip() for s in re.split(r"[,;]", hodnota) if s.strip()]
    otisk = (m.get("modelspec.hash_sha256") or m.get("sshs_model_hash") or "").strip().lower()
    otisk = otisk[2:] if otisk.startswith("0x") else otisk
    return {"nazev": nazev, "zaklad": zaklad, "slova": slova[:8], "otisk": otisk if re.fullmatch(r"[0-9a-f]{10,64}", otisk) else ""}


class LoryInfo:
    def __init__(self, cesta_cache: str, comfy_url: str, cfg: dict, log):
        self.cesta = cesta_cache
        self.comfy = comfy_url.rstrip("/")
        self.cfg = cfg
        self.log = log
        self.data: dict = {}
        self._uloha: asyncio.Task | None = None
        try:
            with open(self.cesta, encoding="utf-8") as f:
                d = json.load(f)
            if d.get("verze") == VERZE_CACHE:
                self.data = d.get("lory", {})
        except (OSError, ValueError):
            pass

    def _uloz(self):
        docasny = self.cesta + ".tmp"
        try:
            with open(docasny, "w", encoding="utf-8", newline="\n") as f:
                json.dump({"verze": VERZE_CACHE, "lory": self.data}, f, ensure_ascii=False)
            os.replace(docasny, self.cesta)
        except OSError as e:
            self.log(f"lory_info: nejde uložit ({e})")

    def verejne(self) -> dict:
        vystup = {}
        for jmeno, z in self.data.items():
            zaklad = z.get("zaklad") or ""
            vystup[jmeno] = {"nazev": citelny_nazev(z, jmeno), "verze": z.get("verze") or None, "zaklad": zaklad or None,
                             "rodina": rodina_ze_zakladu(zaklad), "slova": z.get("slova") or [], "zdroj": z.get("zdroj")}
        return vystup

    def spust(self, session: aiohttp.ClientSession):
        if self._uloha and not self._uloha.done():
            return
        self._uloha = asyncio.ensure_future(self._prochazej(session))

    async def _prochazej(self, session: aiohttp.ClientSession):
        try:
            async with session.get(self.comfy + "/models/loras", timeout=aiohttp.ClientTimeout(total=20)) as r:
                jmena = await r.json() if r.status == 200 else []
        except Exception as e:
            self.log(f"lory_info: seznam LoRA nejde načíst ({e.__class__.__name__})")
            return
        hotovo = 0
        for jmeno in jmena:
            if not isinstance(jmeno, str):
                continue
            klic = await self._klic(session, jmeno)
            stary = self.data.get(jmeno)
            if stary and stary.get("klic") == klic and klic:
                continue
            z = await self._zjisti(session, jmeno)
            z["klic"] = klic
            self.data[jmeno] = z
            hotovo += 1
            if hotovo % 20 == 0:
                self._uloz()
            await asyncio.sleep(0.4)
        for jmeno in [j for j in self.data if j not in jmena]:
            del self.data[jmeno]
        self._uloz()
        if hotovo:
            self.log(f"lory_info: zjištěno {hotovo} LoRA, celkem {len(self.data)}")

    async def _klic(self, session, jmeno: str) -> str:
        d = self.cfg.get("comfyui_dir")
        if d:
            cesta = os.path.join(d, "models", "loras", *jmeno.replace("\\", "/").split("/"))
            try:
                st = os.stat(cesta)
                return f"{st.st_size}:{int(st.st_mtime)}"
            except OSError:
                pass
        return jmeno

    async def _zjisti(self, session, jmeno: str) -> dict:
        z = {"nazev": "", "verze": "", "zaklad": "", "slova": [], "zdroj": None}
        try:
            url = self.comfy + "/view_metadata/loras?filename=" + urllib.parse.quote(jmeno)
            async with session.get(url, timeout=aiohttp.ClientTimeout(total=20)) as r:
                m = await r.json(content_type=None) if r.status == 200 else None
        except Exception:
            m = None
        meta = _z_metadat(m) if isinstance(m, dict) else {"nazev": "", "zaklad": "", "slova": [], "otisk": ""}
        if meta["nazev"] or meta["zaklad"]:
            z.update(nazev=meta["nazev"], zaklad=meta["zaklad"], slova=meta["slova"], zdroj="soubor")
        cesta = self._cesta(jmeno)
        if cesta:
            await self._pockej_na_klid(session)
            otisk = await asyncio.to_thread(_sha256, cesta)
            if otisk:
                z["sha256"] = otisk
                c = await self._civitai(session, otisk)
                if c:
                    z.update(c)
        return z

    def _cesta(self, jmeno: str) -> str | None:
        d = self.cfg.get("comfyui_dir")
        if not d:
            return None
        cesta = os.path.join(d, "models", "loras", *jmeno.replace("\\", "/").split("/"))
        return cesta if os.path.isfile(cesta) else None

    async def _pockej_na_klid(self, session):
        for _ in range(360):
            try:
                async with session.get(self.comfy + "/queue", timeout=aiohttp.ClientTimeout(total=5)) as r:
                    q = await r.json() if r.status == 200 else {}
                if not q.get("queue_running") and not q.get("queue_pending"):
                    return
            except Exception:
                pass
            await asyncio.sleep(10)

    async def _civitai(self, session, otisk: str) -> dict | None:
        hlavicky = {"User-Agent": "PocketComfy"}
        token = self.cfg.get("civitai_token")
        if token:
            hlavicky["Authorization"] = "Bearer " + token
        try:
            async with session.get(CIVITAI + otisk, headers=hlavicky, timeout=aiohttp.ClientTimeout(total=20)) as r:
                if r.status == 429:
                    await asyncio.sleep(30)
                    return None
                if r.status != 200:
                    return None
                d = await r.json(content_type=None)
        except Exception:
            return None
        model = (d.get("model") or {}).get("name") or ""
        if not model:
            return None
        slova = [s.strip() for s in (d.get("trainedWords") or []) if isinstance(s, str) and s.strip()]
        return {"nazev": model.strip(), "verze": (d.get("name") or "").strip(), "zaklad": (d.get("baseModel") or "").strip(),
                "slova": slova[:8], "zdroj": "civitai"}


def _sha256(cesta: str) -> str | None:
    h = hashlib.sha256()
    try:
        with open(cesta, "rb") as f:
            while True:
                kus = f.read(8 * 1024 * 1024)
                if not kus:
                    break
                h.update(kus)
                time.sleep(0.005)
    except OSError:
        return None
    return h.hexdigest()


def cesta_cache(cfg: dict, config_cesta: str) -> str:
    return os.path.join(os.path.dirname(os.path.abspath(config_cesta)), "lory_info.json")


__all__ = ["LoryInfo", "rodina_ze_zakladu", "cesta_cache", "_z_metadat", "time"]
