import asyncio
import json
import os
import threading
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

from aiohttp import web

import claude_pis
import drama_sluzba as drama
import hlasky
import hlasy
from hlasky import hl

MAX_TELO_CHATU = 8 * 1024 * 1024
MAX_TELO_DIKTATU = 8 * 1024 * 1024
MAX_TELO_OPRAVY_DIKTATU = 256 * 1024
MAX_TELO_DRAMY = 64 * 1024
MAX_TELO_CLAUDA = 60 * 1024 * 1024
BLOK_SOUBORU = 256 * 1024
_KONEC = object()


def higgs_koren(cfg):
    h = cfg.get("higgs") if isinstance(cfg.get("higgs"), dict) else {}
    if h.get("root"):
        return h["root"]
    if cfg.get("comfyui_dir"):
        return os.path.join(os.path.dirname(os.path.normpath(cfg["comfyui_dir"])), "higgs")
    return ""


def higgs_app(cfg):
    h = cfg.get("higgs") if isinstance(cfg.get("higgs"), dict) else {}
    koren = higgs_koren(cfg)
    return h.get("app_dir") or (os.path.join(koren, "app") if koren else "")


class SpoustecSluzby:
    def __init__(self, cfg, log, comfy_url, studio=None, spust_sluzbu=None, config_cesta=None):
        self.cfg = cfg
        self.config_cesta = config_cesta
        self.log = log
        self.comfy_url = comfy_url.rstrip("/")
        self.studio = studio
        self._spust_sluzbu = spust_sluzbu or (lambda s: s.start(log))
        h = cfg.get("higgs") if isinstance(cfg.get("higgs"), dict) else {}
        self.studio_port = int(h.get("studio_port") or 7860)
        self.health = f"http://127.0.0.1:{self.studio_port}/api/status"
        self.koren = higgs_koren(cfg)
        self._zamek = threading.Lock()
        self._vlakna = ThreadPoolExecutor(max_workers=16, thread_name_prefix="spoustec")
        self._proudy = set()
        hlasy.nastav(self.koren, os.environ.get("POCKETCOMFY_FFMPEG") or cfg.get("ffmpeg") or "", log)
        self.ffmpeg = hlasy.find_ffmpeg()
        drama.COMFY = self.comfy_url
        drama.COMFY_DIR = cfg.get("comfyui_dir") or ""
        drama.VOICES_DIR = hlasy.VOICES_DIR
        drama.LOG = log
        drama.FFMPEG = self.ffmpeg
        drama.STOP_HIGGS = self.higgs_stop
        import chat
        chat.LOG = log
        chat.COMFY = self.comfy_url
        self.chat = chat
        try:
            import diktat_cistic
            diktat_cistic.LOG = log
            self.cistic = diktat_cistic
        except ImportError:
            self.cistic = None
        self.sb_mistne = None
        try:
            import storyboard_mistne_cesty
            self.sb_mistne = storyboard_mistne_cesty.Cesty(cfg, log, self)
        except ImportError as e:
            log(f"storyboard na počítači se nenačetl ({e})")
        self.asistent = None
        self.vlastnik = None
        try:
            import vlastnik
            if vlastnik.aktivni(cfg):
                self.vlastnik = vlastnik.Vlastnik(cfg, log, self.koren, self)
        except ImportError:
            pass

    def spust_pozadi(self):
        try:
            self.chat.spust_hlidace()
        except Exception as e:
            self.log(f"chat: hlídač se nespustil: {e!r}")
        pisatel = getattr(claude_pis, "mistni_pis", None)
        if pisatel is not None and self.config_cesta:
            pisatel.STAV_DIR = os.path.dirname(os.path.abspath(self.config_cesta))
            threading.Thread(target=self._uklid_pisatele, args=(pisatel,), daemon=True).start()
        if self.vlastnik is not None:
            self.vlastnik.spust()

    def _uklid_pisatele(self, pisatel):
        try:
            pisatel.uklid_po_padu()
        except Exception as e:
            self.log(f"místní pisatel: úklid po minulém běhu selhal: {e!r}")

    def ukonci_proudy(self):
        asistent = getattr(getattr(self, "asistent", None), "a", None)
        if asistent is not None:
            asistent.zavri()
        for fronta in list(self._proudy):
            fronta.put_nowait(_KONEC)

    def zavri(self):
        try:
            self.chat.zastav("server končí")
        except Exception:
            pass
        try:
            pisatel = getattr(claude_pis, "mistni_pis", None)
            if pisatel is not None:
                pisatel.vypni()
        except Exception:
            pass
        self._vlakna.shutdown(wait=False, cancel_futures=True)

    @staticmethod
    def json(data, kod=200):
        return web.json_response(data, status=kod, dumps=lambda o: json.dumps(o, ensure_ascii=False))

    def chyba(self, text, kod):
        return self.json({**hlasky.obe("error", text), **hlasky.obe("chyba", text)}, kod)

    async def vlakno(self, funkce):
        return await asyncio.get_running_loop().run_in_executor(self._vlakna, funkce)

    def soubor(self, cesta, ctype, ver):
        if not os.path.isfile(cesta):
            return self.chyba(hl("hlas_ukazka"), 404)
        return web.FileResponse(cesta, chunk_size=BLOK_SOUBORU,
                                headers={"Content-Type": ctype, "X-Voice-Ver": ver or "0"})

    async def telo(self, request, limit, prazdne=False):
        delka = request.content_length
        if delka is None and request.can_read_body:
            return None, self.chyba(hl("velky"), 400)
        delka = delka or 0
        if delka > limit or (delka == 0 and not prazdne):
            return None, self.chyba(hl("velky"), 413)
        return (await request.read()) if delka else b"", None

    async def telo_json(self, request, limit):
        data, chyba = await self.telo(request, limit)
        if chyba is not None:
            return None, chyba
        try:
            return json.loads(data.decode("utf-8")), None
        except (ValueError, UnicodeDecodeError):
            return None, self.chyba(hl("json"), 400)

    def _higgs_status(self, timeout=3):
        try:
            with urllib.request.urlopen(self.health, timeout=timeout) as r:
                if r.status != 200:
                    return False, False
                return True, bool(json.loads(r.read().decode("utf-8")).get("engine_loaded"))
        except Exception:
            return False, False

    def _muj(self):
        return self.studio is not None and self.studio.bezi()

    def higgs_stav(self):
        odpovida, nacteno = self._higgs_status()
        if nacteno:
            return "running"
        if odpovida or self._muj():
            return "starting"
        return "stopped"

    def higgs_start(self):
        with self._zamek:
            odpovida, nacteno = self._higgs_status()
            if nacteno:
                return True, hl("higgs_bezi")
            if odpovida or self._muj():
                return True, hl("higgs_startuje")
            if self.studio is None:
                self.log("higgs: Studio není nastavené (config higgs.root / higgs.app_dir — složka se souborem run.py)")
                return False, hl("higgs_neni")
            ok, zprava = self._spust_sluzbu(self.studio)
            self.log(f"higgs: {zprava}")
            return ok, hl("higgs_startuje") if ok else hl("higgs_nejde")

    def higgs_stop(self):
        with self._zamek:
            if not self._muj():
                if self.studio is not None:
                    self.studio.chteno = False
                return False, hl("higgs_cizi")
            ok, zprava = self.studio.stop(self.log)
            return ok, hl("higgs_vypnut") if ok else zprava

    def _info(self, **extra):
        stav = self.higgs_stav()
        muj = self._muj()
        data = {
            "higgs": stav,
            "pid": self.studio.proc.pid if muj else 0,
            "since": int(time.time() - self.studio.od) if muj and stav != "stopped" else 0,
            "mine": muj,
            "voices_api": hlasy.VOICES_API,
            "drama_api": 1,
            "chat_api": 1,
            "diktat_api": 2 if self.cistic is not None else 1,
            "claude_api": 2,
        }
        if getattr(self, "sb_mistne", None) is not None:
            data.update(self.sb_mistne.info())
        if getattr(self, "asistent", None) is not None:
            data.update(self.asistent.info())
        if self.vlastnik is not None:
            data.update(self.vlastnik.info())
        data.update(extra)
        return data

    def routy(self, router, predpona=""):
        def pridej(metoda, cesta, handler):
            router.add_route(metoda, predpona + cesta, handler)

        pridej("GET", "/status", self.h_status)
        pridej("GET", "/", self.h_status)
        if predpona:
            router.add_route("GET", predpona, self.h_status)
        pridej("POST", "/start", self.h_start)
        pridej("POST", "/stop", self.h_stop)
        pridej("GET", "/voices", self.h_voices)
        pridej("GET", "/voices/{id}/sample", self.h_sample)
        pridej("GET", "/voices/{id}/reference", self.h_reference)
        pridej("GET", "/drama/stav", self.h_drama_stav)
        pridej("POST", "/drama/generate", self.h_drama_generate)
        pridej("POST", "/drama/uvolni", self.h_drama_uvolni)
        pridej("GET", "/drama/jobs/{id}", self.h_drama_uloha)
        pridej("GET", "/drama/jobs/{id}/audio", self.h_drama_audio)
        pridej("POST", "/drama/jobs/{id}/cancel", self.h_drama_zrus)
        pridej("GET", "/chat/stav", self.h_chat_stav)
        pridej("POST", "/chat/zprava", self.h_chat_zprava)
        pridej("POST", "/chat/priprav", self.h_chat_priprav)
        pridej("POST", "/chat/stop", self.h_chat_stop)
        pridej("GET", "/chat/uloha/{id}", self.h_chat_uloha)
        pridej("POST", "/chat/uloha/{id}/zrusit", self.h_chat_zrusit)
        pridej("POST", "/diktat", self.h_diktat)
        pridej("POST", "/diktat/priprav", self.h_diktat_priprav)
        pridej("GET", "/claude/stav", self.h_claude_stav)
        pridej("POST", "/claude/stav", self.h_claude_stav)
        pridej("POST", "/claude/pis", self.h_claude_pis)
        pridej("GET", "/claude/pisar", self.h_claude_pisar)
        pridej("POST", "/claude/pisar", self.h_claude_pisar_nastav)
        if self.cistic is not None:
            pridej("POST", "/diktat/vycistit", self.h_diktat_vycistit)
        if getattr(self, "sb_mistne", None) is not None:
            self.sb_mistne.routy(pridej)
        if getattr(self, "asistent", None) is not None:
            self.asistent.routy(pridej)
        if self.vlastnik is not None:
            self.vlastnik.routy(pridej)
        pridej("*", "/{tail:.*}", self.h_nezname)

    async def h_nezname(self, request):
        return self.chyba(hl("neznama_cesta"), 404)

    async def h_status(self, request):
        return self.json(await self.vlakno(self._info))

    async def h_start(self, request):
        if request.query.get("dry") == "1":
            return self.json(await self.vlakno(lambda: self._info(dry=True, would_start=self.higgs_stav() == "stopped")))
        ok, zprava = await self.vlakno(self.higgs_start)
        return self.json(await self.vlakno(lambda: self._info(ok=ok, **hlasky.obe("message", zprava))))

    async def h_stop(self, request):
        ok, zprava = await self.vlakno(self.higgs_stop)
        return self.json(await self.vlakno(lambda: self._info(ok=ok, **hlasky.obe("message", zprava))))

    async def h_voices(self, request):
        hlasy_seznam, rev = await self.vlakno(hlasy.list_voices)
        return self.json({"voices": hlasy_seznam, "rev": rev})

    async def h_sample(self, request):
        vysledek = await self.vlakno(lambda: hlasy.voice_sample(request.match_info["id"]))
        if vysledek is None:
            return self.chyba(hl("hlas_neni"), 404)
        return self.soubor(*vysledek)

    async def h_reference(self, request):
        d = hlasy._voice_dir(request.match_info["id"])
        wav = os.path.join(d, "audio.wav") if d else None
        if not wav or not os.path.isfile(wav) or not os.path.isfile(os.path.join(d, "meta.json")):
            return self.chyba(hl("hlas_neni"), 404)
        return self.soubor(wav, "audio/wav", hlasy.audio_ver(wav))

    async def h_drama_stav(self, request):
        return self.json(await self.vlakno(drama.stav))

    async def h_drama_generate(self, request):
        payload, chyba = await self.telo_json(request, MAX_TELO_DRAMY)
        if chyba is not None:
            return chyba
        try:
            uloha = await self.vlakno(lambda: drama.zaloz(payload))
        except hlasky.Chyba as e:
            return self.chyba(e.text, 400)
        return self.json({"job_id": uloha["id"], "seed": uloha["seed"]})

    async def h_drama_uloha(self, request):
        u = drama.uloha(request.match_info["id"])
        return self.json(u) if u else self.chyba(hl("drama_uloha"), 404)

    async def h_drama_audio(self, request):
        cesta = drama.soubor(request.match_info["id"])
        if cesta and os.path.isfile(cesta):
            return self.soubor(cesta, "audio/wav", "0")
        return self.chyba(hl("drama_ceka"), 404)

    async def h_drama_zrus(self, request):
        return self.json({"ok": drama.zrus(request.match_info["id"])})

    async def h_drama_uvolni(self, request):
        try:
            return self.json(await self.vlakno(drama.uvolni))
        except Exception as e:
            self.log(f"drama: uvolnění paměti selhalo: {e!r}")
            return self.chyba(hl("comfy_neodpovida"), 502)

    async def h_chat_stav(self, request):
        return self.json(await self.vlakno(self.chat.stav))

    async def h_chat_stop(self, request):
        await self.vlakno(lambda: self.chat.zastav("appka"))
        return self.json({"ok": True})

    async def h_chat_priprav(self, request):
        data, _ = await self.telo(request, MAX_TELO_CHATU, prazdne=True)
        try:
            telo = json.loads(data.decode("utf-8")) if data else {}
        except (ValueError, UnicodeDecodeError, AttributeError):
            telo = {}
        model = str((telo if isinstance(telo, dict) else {}).get("model") or "gemma")
        await self.vlakno(lambda: self.chat.priprav(model))
        return self.json({"ok": True})

    async def h_chat_zrusit(self, request):
        self.chat.zrus_ulohu(request.match_info["id"])
        return self.json({"ok": True})

    async def h_chat_zprava(self, request):
        telo, chyba = await self.telo_json(request, MAX_TELO_CHATU)
        if chyba is not None:
            return chyba
        if not isinstance(telo, dict):
            return self.chyba(hl("json"), 400)
        uid = self.chat.zaloz_ulohu(telo)
        return await self._proud(request, lambda zapis: (zapis({"uloha": uid}), self.chat.cti_ulohu(uid, 0, zapis)))

    async def h_chat_uloha(self, request):
        uid = request.match_info["id"]
        try:
            od = int(request.query.get("od") or 0)
        except ValueError:
            od = 0
        if uid not in self.chat._ulohy:
            return self.chyba(hl("chat_ztracena"), 404)
        return await self._proud(request, lambda zapis: self.chat.cti_ulohu(uid, od, zapis))

    async def _proud(self, request, posli):
        odpoved = web.StreamResponse(status=200, headers={"Content-Type": "application/x-ndjson; charset=utf-8",
                                                          "Cache-Control": "no-cache"})
        odpoved.force_close()
        await odpoved.prepare(request)
        smycka = asyncio.get_running_loop()
        fronta = asyncio.Queue()
        odpojeno = threading.Event()

        def zapis(radek):
            if odpojeno.is_set():
                raise ConnectionResetError("klient se odpojil")
            try:
                smycka.call_soon_threadsafe(fronta.put_nowait, radek)
            except RuntimeError as e:
                raise ConnectionResetError(str(e)) from e

        def beh():
            try:
                posli(zapis)
            except (ConnectionResetError, OSError):
                self.log("chat: klient se odpojil (odpověď běží dál)")
            except Exception as e:
                self.log(f"chat: čtení odpovědi selhalo: {e!r}")
            finally:
                try:
                    smycka.call_soon_threadsafe(fronta.put_nowait, _KONEC)
                except RuntimeError:
                    pass

        smycka.run_in_executor(self._vlakna, beh)
        self._proudy.add(fronta)
        try:
            while True:
                radek = await fronta.get()
                if radek is _KONEC:
                    break
                await odpoved.write((json.dumps(radek, ensure_ascii=False) + "\n").encode("utf-8"))
            await odpoved.write_eof()
        except (ConnectionResetError, asyncio.CancelledError):
            odpojeno.set()
            raise
        finally:
            odpojeno.set()
            self._proudy.discard(fronta)
        return odpoved

    def _cache_whisperu(self):
        if os.environ.get("HIGGS_ASR_CACHE"):
            return os.environ["HIGGS_ASR_CACHE"]
        d = self.cfg.get("diktat") if isinstance(self.cfg.get("diktat"), dict) else {}
        if d.get("cache_dir"):
            return d["cache_dir"]
        if self.koren:
            return os.path.join(self.koren, "models", "whisper")
        return os.path.join(self.cfg["models_dir"], "whisper") if self.cfg.get("models_dir") else None

    async def h_claude_stav(self, request):
        if request.query.get("jen_mistni") == "1":
            return self.json({"mistni": await self.vlakno(lambda: claude_pis.je_mistni(self.cfg))})
        return self.json(await self.vlakno(lambda: claude_pis.stav(self.cfg, cerstvy=request.query.get("znovu") == "1")))

    async def h_claude_pis(self, request):
        telo, chyba = await self.telo_json(request, MAX_TELO_CLAUDA)
        if chyba is not None:
            return chyba
        return self.json(await self.vlakno(lambda: claude_pis.pis(telo, self.cfg, self.comfy_url)))

    async def h_claude_pisar(self, request):
        return self.json(await self.vlakno(lambda: claude_pis.stav_pisare(self.cfg, cerstvy=request.query.get("znovu") == "1")))

    async def h_claude_pisar_nastav(self, request):
        telo, chyba = await self.telo_json(request, 4096)
        if chyba is not None:
            return chyba
        volba = telo.get("volba") if isinstance(telo, dict) else None
        if volba not in claude_pis.VOLBY_PISARE + ("auto",):
            return self.chyba(hl("pisar_volba"), 400)
        hodnota = None if volba == "auto" else volba

        def nastav():
            if hodnota is None:
                self.cfg.pop("pisar", None)
            else:
                self.cfg["pisar"] = hodnota
            ulozeno = False
            if self.config_cesta:
                try:
                    import zabezpeceni
                    zabezpeceni.uloz_do_configu(self.config_cesta, {"pisar": hodnota})
                    ulozeno = True
                except (OSError, ValueError) as e:
                    self.log(f"claude/pisar: volbu se nepodařilo uložit do configu: {e!r}")
            self.log(f"claude/pisar: kdo píše = {volba}" + ("" if ulozeno else " (jen do restartu serveru)"))
            v = claude_pis.stav_pisare(self.cfg)
            v["ulozeno"] = ulozeno
            return v
        return self.json(await self.vlakno(nastav))

    async def h_diktat_priprav(self, request):
        def priprav():
            try:
                import diktat
                diktat.LOG = self.log
                diktat.priprav(cache=self._cache_whisperu())
            except Exception as e:
                self.log(f"diktat/priprav: {e!r}")
        await self.vlakno(priprav)
        return self.json({"ok": True})

    async def h_diktat(self, request):
        audio, chyba = await self.telo(request, MAX_TELO_DIKTATU)
        if chyba is not None:
            return chyba
        q = request.query
        jazyk = q.get("jazyk", "auto")
        jmena = [urllib.parse.unquote_plus(j).strip() for j in q.get("jmena", "").split(",") if j.strip()]
        pripona = "." + (q.get("format") or "m4a").strip(".").lower()[:5]
        if not self.ffmpeg:
            return self.chyba(hl("diktat_ffmpeg"), 500)

        def prepis():
            import diktat
            diktat.LOG = self.log
            v = diktat.prepis(audio, pripona, self.ffmpeg, jazyk=jazyk, jmena=jmena, cache=self._cache_whisperu())
            self.log(f"diktat: {v['sekundy']} s audia, {v['model']}/{v['zarizeni']} za {v['trvani_s']} s, "
                     f"jazyk {v['jazyk']}, {len(v['text'])} znaku")
            if self.cistic is not None and q.get("vycistit") in ("1", "true", "ano") and v["text"]:
                profil = q.get("profil", "h3") if q.get("profil") in ("h3", "relay") else "h3"
                oprava = self.cistic.vycisti(v["text"], jmena=jmena, profil=profil)
                v.update(oprava)
                v["trvani_s"] = round(v["trvani_s"] + oprava["cisteni_s"], 2)
            return v
        try:
            return self.json(await self.vlakno(prepis))
        except Exception as e:
            self.log(f"diktat CHYBA: {e!r}")
            return self.chyba(hl("diktat_prepis"), 500)

    async def h_diktat_vycistit(self, request):
        telo, chyba = await self.telo_json(request, MAX_TELO_OPRAVY_DIKTATU)
        if chyba is not None:
            return chyba
        text = str((telo or {}).get("text") or "").strip() if isinstance(telo, dict) else ""
        if not text:
            return self.chyba(hl("text_prazdny"), 400)
        jmena = [str(j).strip() for j in (telo.get("jmena") or []) if str(j).strip()][:30]
        profil = telo.get("profil") if telo.get("profil") in ("h3", "relay") else "h3"
        try:
            return self.json(await self.vlakno(lambda: self.cistic.vycisti(text, jmena=jmena, profil=profil)))
        except Exception as e:
            self.log(f"diktat/vycistit CHYBA: {e!r}")
            return self.chyba(hl("diktat_oprava"), 500)
