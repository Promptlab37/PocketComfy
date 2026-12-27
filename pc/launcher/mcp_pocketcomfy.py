
import argparse
import base64
import io
import json
import mimetypes
import os
import re
import secrets
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

VERZE_MCP = "1.0"
HLAVICKA_TOKENU = "X-PocketComfy-Token"
MAX_CEKANI_S = 55
MAX_TEXT = 20000
MAX_NAHLEDU = 4
NAHLED_PX = 768
MAX_SOUBOR_BEZ_PIL = 1_500_000
MAX_NAHRANI = 512 * 1024 * 1024
KONCEPT_DNI = 14
TOKEN_RADA = ("On the PC with the server open http://127.0.0.1:8197/api/nastaveni/pristupovy-token (it is shown only "
              "there), or read the key `pristupovy_token` in the server's config.json.")

STAVY = {"CEKA": "waiting", "PRIPRAVA": "preparing", "PREDKROK": "pre-step (language model)", "FRONTA": "queued",
         "BEZI": "running", "HOTOVO": "done", "CHYBA": "error", "ZRUSENO": "cancelled"}
KONEC = {"HOTOVO", "CHYBA", "ZRUSENO"}
STAVY_ASISTENTA = {"ZALOZENA": "planning", "PLANUJE": "planning", "OTAZKA": "question", "CEKA_SCHVALENI": "waiting for approval",
                   "CEKA_NA_VSTUP": "waiting for input", "CEKA_NA_GRAFIKU": "waiting for the graphics card", "BEZI": "running",
                   "KONTROLA": "checking the result", "HOTOVO": "done", "CHYBA": "error", "ZRUSENO": "cancelled"}
ASISTENT_CEKA_NA_CLOVEKA = KONEC | {"OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_VSTUP"}
SYNC_KROKY = {"repliky": "/core/predkroky/repliky", "previs": "/core/predkroky/previs"}
PRIPONY_OBRAZKU = (".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp")

INSTRUKCE = """PocketComfy runs image, video, music and voice generation on the user's own PC (ComfyUI + PocketComfy core).
Every feature of the PocketComfy web app is a "card" (IMAGE, EDIT, SBFILM, ALLINONE, MUSIC, UPSCALE …).

Typical use:
1. get_status → is the PC/ComfyUI up, is the queue busy.
2. list_cards → pick a card; describe_card(card) → its fields and defaults (only change what you need).
3. upload_file for every input photo/video/audio → you get a file name; pass names in `inputs` or in the scene.
4. start_job(card, task, inputs) → job_id. Generation takes seconds (image) to many minutes (video).
   Poll get_job(job_id, wait_seconds=…) — a wait that ends before the job is done is NOT an error.
5. get_job of a finished job returns result files with URLs and small image previews; get_output shows any file.

Multi-step cards (Film from storyboard SBFILM, Dialogues TALK, Picture screenplay SCENAR, Scene direction PREVIS) keep
their intermediate state in a draft: create_draft → run_step(...) (result is written into the draft) → get_draft →
update_draft (your/user's edits) → … → start_job(draft_id=…). Read the resource pocketcomfy://guide for the exact
step order of each card.

Whole productions (an ad, a film with dialogue, "make me a video about …"): assistant_start(request). The PocketComfy
Assistant plans, makes, checks and finishes it on the PC; follow with assistant_status, correct with assistant_reply.
Use single cards yourself for one image, one clip or when the user wants to control every step.

Generating uses the user's GPU. Do not start jobs the user did not ask for, and never cancel or delete a job or output
you did not create unless the user asks. Field names and enum values are the PocketComfy core's own (often Czech):
copy them exactly from describe_card."""

INSTRUKCE_CTENI = """PocketComfy runs image, video, music and voice generation on the user's own PC. Every feature is a "card".
This connection is READ-ONLY: list_cards, describe_card(card), list_options(kind) and get_status. Nothing can be
started, changed or deleted from here. Field names and enum values are the PocketComfy core's own (often Czech):
copy them exactly from describe_card."""

PRUVODCE = """# PocketComfy — workflows for AI assistants

All names of cards, scene fields and enum values come from `describe_card` / `list_cards`; copy them exactly.
File names are names in the ComfyUI input folder returned by `upload_file`.

## Simple cards (one call)
- IMAGE (text → image): start_job("IMAGE", task={"params": {"prompt": "…", "zimageModel": "qwen21", "aspect": "LANDSCAPE_16_9"}})
  Models: describe_card("IMAGE") → params.zimageModel. Optional ✨ enhance: params.obrazekVylepsit (default on).
- EDIT (edit a photo): upload → start_job("EDIT", task={"editScene": {"motor": "QWEN21", "prompt": "…"}}, inputs={"obrazky": ["photo.png"]})
- H3IMAGE, ANGLE, RESTORE, FACESWAP, UPSCALE, MODEL3D, MUSIC: one scene each (see list_cards → scenes) + inputs.obrazky.
- THREESTEP (quick video): task={"params": {"prompt": "…", "seconds": 5}}, optional inputs.obrazky (reference).
- ALLINONE (MiniMax H3 video): task={"aioScene": {"mode": "TEXT"|"IMAGE"|"KEYFRAMES"|"REFERENCE"|"EXTEND"|…, …}}.
- INPAINT › remove object: upload photo + mask (white = remove) → inputs={"obrazky": [photo, mask]}.
- UPRAVA_VIDEA / VYLEPSENI_VIDEA: one of the listed scenes + the video in the matching inputs field
  (scailVideo, cnVideo, berniniVideo, hlasVideo + hlasUkazka, rychlostVideo, interpVideo; repaint/upscale via H3 → inputs.video).
  Motion speed: task={"rychlostScene": {"rezim": "RYCHLOST", "rychlost": 1.6, "rychlostCast": true, "rychlostOd": 2, "rychlostDo": 6,
  "videoSekund": 8}}, inputs={"rychlostVideo": "clip.mp4"} (rychlost 0.5–3.0; without videoSekund the part is ignored).
  Smoother motion: task={"interpScene": {"rezim": "ZPLYNULIT", "nasobek": 2}}, inputs={"interpVideo": "clip.mp4"}. Without the
  frame count in the scene (snimku) only nasobek 2 is accepted; a higher nasobek needs snimku, sirka and vyska, otherwise 400.
- Prompt enhancement like the ✨ button: run_step("vylepsit", input={"druh": "h3"|"reference"|"obrazek"|"preklad"|…, "zadani": "…"}) → result.text.

## Chains (one job, several segments)
All in One › Extend, LONG, LONGMM: start_job(card, task, inputs, chain=[{"task": {…}, "enhance": true}, …]).
Each next segment takes the previous video automatically. Max 7 segments.

## Film from storyboard (SBFILM, scene field sbFilmScene) — same order as the web
1. upload_file: the storyboard sheet and one photo per character.
2. create_draft(card="SBFILM", scene_field="sbFilmScene", scene={"zdroj": "STORYBOARD", "storyboard": "<sheet>",
   "postavy": [{"soubor": "<photo>"}], "jmenaFotek": {"<photo>": "Eva"}, "nazev": "Title"})
   Without a sheet: "zdroj": "DEJ", "dej": "<story>", photos as above. With a screenplay: "zdroj": "SCENAR", "scenar": "…".
3. run_step("cteni", draft_id)  — or run_step("navrh-zaberu", draft_id) without a sheet. Panels land in the draft.
4. get_draft(draft_id) → check panels (cislo, popis, sekundy, repliky, podani). Fix with update_draft
   (changing panels clears written prompts, as in the web).
5. run_step("obsadit-hlasy", draft_id) → voices per character (scene.hlasyMluvcich; voices: list_options("voices")).
6. run_step("repliky", draft_id) → lines and whether each has a valid recording;
   for each line without one: run_step("namluvit", draft_id, input={"panel": P, "index": I}).
7. optional run_step("plan", draft_id) → durations/cuts check without a language model.
8. run_step("napsat-prompty", draft_id, input={"krokOd": 1}) → segment prompts (scene.zadaniUseku).
9. start_job(draft_id=…) → the film (inputs.obrazky = sheet + character photos is filled in from the draft).

## Dialogues (TALK, talkScene) and Picture screenplay (SCENAR, obrazkovyScenar)
create_draft → for each line run_step("namluvit", input={"text": "…", "model": "higgs"|"drama", "hlas": "<voice id>",
"podani": "", "pokus": 1}) → result.jmeno (WAV in the input folder) → update_draft set the line's "audio" = jmeno,
"spokenText" = text, "spokenVoice" = "lib:<voice id>" → start_job(draft_id=…).

## Scene direction (PREVIS, previsScene)
create_draft → run_step("previs", draft_id, input={"sada": "<id>"} or {"sablona": "<id>"}) (sets/templates:
list_options("previs")) → start_job(draft_id=…, inputs={"obrazky": [depth + character photos]}).

## Results
get_job → results [{file, kind, url}]; images also come back as previews. list_outputs searches the whole gallery,
get_output(file) shows one file, delete_outputs moves files to the trash (restore_outputs brings them back).
If a job waits for a model licence, ask the user to accept it on the Models page of the PocketComfy web.
"""



def anglicky(odpoved):
    return {cil: odpoved[zdroj] for cil, zdroj in (("note_en", "poznamka_en"), ("error_en", "chyba_en")) if odpoved.get(zdroj)}


class ChybaApi(Exception):
    opravit = True

    def __init__(self, zprava="", opravit=True):
        super().__init__(zprava)
        self.opravit = opravit


class Api:

    def __init__(self, zaklad, token=None, timeout=30):
        self.zaklad = (zaklad or "http://127.0.0.1:8197").rstrip("/")
        self.token = token or None
        self.timeout = timeout

    def _hlavicky(self, extra=None):
        h = {"Accept": "application/json"}
        if self.token:
            h[HLAVICKA_TOKENU] = self.token
        if extra:
            h.update(extra)
        return h

    def pozadavek(self, metoda, cesta, telo=None, hlavicky=None, timeout=None):
        data = None
        h = self._hlavicky(hlavicky)
        if telo is not None and not isinstance(telo, (bytes, bytearray)):
            data = json.dumps(telo, ensure_ascii=False).encode("utf-8")
            h["Content-Type"] = "application/json; charset=utf-8"
        elif telo is not None:
            data = bytes(telo)
        req = urllib.request.Request(self.zaklad + cesta, data=data, method=metoda, headers=h)
        try:
            with urllib.request.urlopen(req, timeout=timeout or self.timeout) as r:
                return r.status, r.read(), dict(r.headers)
        except urllib.error.HTTPError as e:
            return e.code, e.read() or b"", dict(e.headers or {})
        except (urllib.error.URLError, OSError) as e:
            raise ChybaApi(f"PocketComfy server at {self.zaklad} is not reachable ({getattr(e, 'reason', e)}). "
                           "Is the PC on and the PocketComfy server running? (start it from the PC or its tray icon)", opravit=False)

    def json(self, metoda, cesta, telo=None, timeout=None, ok=(200, 201, 202)):
        status, data, _ = self.pozadavek(metoda, cesta, telo, timeout=timeout)
        try:
            j = json.loads(data.decode("utf-8")) if data else {}
        except ValueError:
            j = None
        if status not in ok:
            zprava = (j or {}).get("chyba") if isinstance(j, dict) else None
            if status == 403:
                raise ChybaApi(f"PocketComfy refused access (403): {zprava or 'forbidden'}. Over the network the MCP "
                               f"client needs the access token: {TOKEN_RADA}")
            if status == 404 and not zprava:
                zprava = "not found"
            raise ChybaApi(f"PocketComfy answered {status}: {zprava or data[:300].decode('utf-8', 'replace')}")
        if j is None:
            raise ChybaApi(f"PocketComfy answered with non-JSON data on {cesta}.")
        return j

    def get(self, cesta, timeout=None):
        return self.json("GET", cesta, timeout=timeout)

    def post(self, cesta, telo=None, timeout=None):
        return self.json("POST", cesta, telo if telo is not None else {}, timeout=timeout)

    def bajty(self, cesta, timeout=60):
        status, data, h = self.pozadavek("GET", cesta, timeout=timeout)
        if status != 200:
            raise ChybaApi(f"Could not download {cesta} ({status}).")
        return data, h.get("Content-Type") or h.get("content-type") or ""

    def nahraj(self, jmeno, data, mime=None):
        hranice = "----pocketcomfy" + secrets.token_hex(12)
        mime = mime or mimetypes.guess_type(jmeno)[0] or "application/octet-stream"
        bezpecne = re.sub(r'["\r\n]', "_", jmeno)
        casti = [
            f"--{hranice}\r\nContent-Disposition: form-data; name=\"image\"; filename=\"{bezpecne}\"\r\n"
            f"Content-Type: {mime}\r\n\r\n".encode("utf-8"), data, b"\r\n",
            f"--{hranice}\r\nContent-Disposition: form-data; name=\"type\"\r\n\r\ninput\r\n".encode("utf-8"),
            f"--{hranice}--\r\n".encode("utf-8"),
        ]
        telo = b"".join(casti)
        status, odpoved, _ = self.pozadavek("POST", "/comfy/upload/image", telo,
                                            hlavicky={"Content-Type": f"multipart/form-data; boundary={hranice}"},
                                            timeout=300)
        if status != 200:
            raise ChybaApi(f"Upload to ComfyUI failed ({status}): {odpoved[:300].decode('utf-8', 'replace')}. "
                           "Is ComfyUI running? (get_status)")
        j = json.loads(odpoved.decode("utf-8"))
        return f"{j['subfolder']}/{j['name']}" if j.get("subfolder") else j["name"]

    def radky(self, metoda, cesta, telo, do_kdy):
        data = json.dumps(telo, ensure_ascii=False).encode("utf-8") if telo is not None else None
        h = self._hlavicky({"Content-Type": "application/json; charset=utf-8"} if data else None)
        req = urllib.request.Request(self.zaklad + cesta, data=data, method=metoda, headers=h)
        vysledek = []
        try:
            zbyva = max(1.0, do_kdy - time.time())
            with urllib.request.urlopen(req, timeout=zbyva + 20) as r:
                while time.time() < do_kdy:
                    radek = r.readline()
                    if not radek:
                        return vysledek, True
                    radek = radek.strip()
                    if not radek:
                        continue
                    try:
                        vysledek.append(json.loads(radek.decode("utf-8")))
                    except ValueError:
                        continue
                    if vysledek[-1].get("konec") or vysledek[-1].get("chyba"):
                        return vysledek, True
            return vysledek, False
        except urllib.error.HTTPError as e:
            raise ChybaApi(f"Chat answered {e.code}: {(e.read() or b'')[:300].decode('utf-8', 'replace')}")
        except (urllib.error.URLError, OSError) as e:
            if vysledek:
                return vysledek, False
            raise ChybaApi(f"Chat on the PC is not reachable ({getattr(e, 'reason', e)}).")



class Koncepty:

    def __init__(self, slozka):
        self.slozka = slozka

    def _cesta(self, kid):
        if not re.fullmatch(r"d_[A-Za-z0-9_-]{8,40}", kid or ""):
            raise ChybaApi(f"Unknown draft id {kid!r}. Drafts look like 'd_…'; list them with get_draft() without an id.")
        return os.path.join(self.slozka, kid + ".json")

    def uklid(self):
        try:
            for f in os.listdir(self.slozka):
                p = os.path.join(self.slozka, f)
                if f.endswith(".json") and time.time() - os.path.getmtime(p) > KONCEPT_DNI * 86400:
                    os.remove(p)
        except OSError:
            pass

    def zaloz(self, data):
        os.makedirs(self.slozka, exist_ok=True)
        self.uklid()
        kid = "d_" + secrets.token_urlsafe(12)
        data = dict(data, id=kid, created=int(time.time()), updated=int(time.time()), steps=[])
        self.uloz(data)
        return data

    def nacti(self, kid):
        p = self._cesta(kid)
        if not os.path.isfile(p):
            raise ChybaApi(f"Draft {kid} does not exist or expired ({KONCEPT_DNI} days). Create a new one with create_draft.")
        with open(p, encoding="utf-8") as f:
            return json.load(f)

    def uloz(self, data):
        os.makedirs(self.slozka, exist_ok=True)
        data["updated"] = int(time.time())
        p = self._cesta(data["id"])
        docasny = p + ".novy"
        with open(docasny, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, ensure_ascii=False, indent=1)
        os.replace(docasny, p)

    def seznam(self):
        self.uklid()
        vysledek = []
        try:
            soubory = sorted(os.listdir(self.slozka), key=lambda f: -os.path.getmtime(os.path.join(self.slozka, f)))
        except OSError:
            return []
        for f in soubory:
            if not f.endswith(".json"):
                continue
            try:
                with open(os.path.join(self.slozka, f), encoding="utf-8") as h:
                    d = json.load(h)
                vysledek.append({"draft_id": d["id"], "card": d.get("card"), "scene_field": d.get("scene_field"),
                                 "title": (d.get("scene") or {}).get("nazev") or "", "steps_done": d.get("steps", []),
                                 "updated": time.strftime("%Y-%m-%d %H:%M", time.localtime(d.get("updated", 0)))})
            except (OSError, ValueError, KeyError):
                continue
        return vysledek



def rozloz_cestu(cesta):
    if not isinstance(cesta, str) or not cesta.strip():
        raise ChybaApi("Empty path. Example: {\"path\": \"panely[0].popis\", \"value\": \"…\"}")
    tokeny = []
    for cast in cesta.strip().split("."):
        m = re.fullmatch(r"([^\[\]]*)((?:\[\d+\])*)", cast)
        if not m or not cast:
            raise ChybaApi(f"Bad path part {cast!r} in {cesta!r}. Use dots and [index], e.g. panely[2].sekundy.")
        if m.group(1):
            tokeny.append(m.group(1))
        tokeny += [int(i) for i in re.findall(r"\[(\d+)\]", m.group(2))]
    if not tokeny:
        raise ChybaApi(f"Bad path {cesta!r}.")
    return tokeny


def nastav_cestou(koren, cesta, hodnota, smazat=False):
    tokeny = rozloz_cestu(cesta)
    obj = koren
    for i, t in enumerate(tokeny[:-1]):
        dalsi = tokeny[i + 1]
        if isinstance(t, int):
            if not isinstance(obj, list) or t >= len(obj):
                raise ChybaApi(f"Path {cesta!r}: index [{t}] does not exist (list has {len(obj) if isinstance(obj, list) else 0} items).")
            obj = obj[t]
        else:
            if not isinstance(obj, dict):
                raise ChybaApi(f"Path {cesta!r}: {t!r} is not inside an object.")
            if t not in obj or obj[t] is None:
                obj[t] = [] if isinstance(dalsi, int) else {}
            obj = obj[t]
    posledni = tokeny[-1]
    if isinstance(posledni, int):
        if not isinstance(obj, list):
            raise ChybaApi(f"Path {cesta!r}: not a list.")
        if smazat:
            if posledni >= len(obj):
                raise ChybaApi(f"Path {cesta!r}: index [{posledni}] does not exist.")
            del obj[posledni]
        elif posledni == len(obj):
            obj.append(hodnota)
        elif posledni < len(obj):
            obj[posledni] = hodnota
        else:
            raise ChybaApi(f"Path {cesta!r}: index [{posledni}] is past the end (use [{len(obj)}] to append).")
    else:
        if not isinstance(obj, dict):
            raise ChybaApi(f"Path {cesta!r}: not an object.")
        if smazat:
            obj.pop(posledni, None)
        else:
            obj[posledni] = hodnota



def zkrat(o, retezec=400, seznam=30, hloubka=6):
    if hloubka <= 0:
        return "…"
    if isinstance(o, str):
        return o if len(o) <= retezec else o[:retezec] + f"…(+{len(o) - retezec} chars)"
    if isinstance(o, list):
        kratky = [zkrat(x, retezec, seznam, hloubka - 1) for x in o[:seznam]]
        if len(o) > seznam:
            kratky.append(f"…(+{len(o) - seznam} more items)")
        return kratky
    if isinstance(o, dict):
        return {k: zkrat(v, retezec, seznam, hloubka - 1) for k, v in o.items()}
    return o


def jako_text(data, rada=None):
    text = json.dumps(data, ensure_ascii=False, indent=1)
    if len(text) > MAX_TEXT:
        text = text[:MAX_TEXT] + "\n…(truncated" + (f"; {rada}" if rada else "") + ")"
    return text


def druh_souboru(jmeno):
    j = jmeno.lower()
    if j.endswith(PRIPONY_OBRAZKU):
        return "image"
    if j.endswith((".mp4", ".webm", ".mov", ".mkv", ".gif")):
        return "video"
    if j.endswith((".wav", ".mp3", ".flac", ".ogg", ".m4a")):
        return "audio"
    if j.endswith((".glb", ".obj", ".ply", ".fbx")):
        return "3d"
    return "other"


DRUHY_JADRA = {"obrazek": "image", "video": "video", "zvuk": "audio", "model": "3d", "jine": "other"}


def adresa_view(zaklad, soubor, podslozka="", typ="output"):
    q = urllib.parse.urlencode({"filename": soubor, "subfolder": podslozka or "", "type": typ or "output"})
    return f"{zaklad}/comfy/view?{q}"


def nahled_obrazku(data, max_px=NAHLED_PX):
    try:
        from PIL import Image as PilImage
        with PilImage.open(io.BytesIO(data)) as im:
            im.thumbnail((max_px, max_px))
            if im.mode not in ("RGB", "L"):
                pozadi = PilImage.new("RGB", im.size, (255, 255, 255))
                if im.mode in ("RGBA", "LA", "P"):
                    im = im.convert("RGBA")
                    pozadi.paste(im, mask=im.split()[-1])
                else:
                    pozadi.paste(im.convert("RGB"))
                im = pozadi
            vystup = io.BytesIO()
            im.save(vystup, format="JPEG", quality=85)
            return vystup.getvalue(), "image/jpeg"
    except ImportError:
        if len(data) <= MAX_SOUBOR_BEZ_PIL:
            return data, mimetypes.guess_type("x.png")[0] or "image/png"
        return None
    except Exception:
        return None



class PocketComfy:

    def __init__(self, api, koncepty, smi_cist_disk=True, verejna_adresa=None, spoustec="/higgs"):
        self.api = api
        self.koncepty = koncepty
        self.smi_cist_disk = smi_cist_disk
        self.spoustec = spoustec
        self.verejna = (verejna_adresa or api.zaklad).rstrip("/")
        self._druhy_id = {}
        self._karty = None
        self._karty_cas = 0
        self._cekajici_koncept = {}

    def karty(self):
        if self._karty is None or time.time() - self._karty_cas > 300:
            self._karty = self.api.get("/core/karty", timeout=60)
            self._karty_cas = time.time()
        return self._karty

    def _karta(self, karta):
        d = self.karty()
        k = str(karta or "").strip().upper()
        for c in d.get("karty", []):
            if c.get("id") == k:
                return c
        ids = ", ".join(c.get("id") for c in d.get("karty", []) if c.get("generuje", True))
        raise ChybaApi(f"Unknown card {karta!r}. Cards that generate: {ids}. (list_cards shows what each does.)")

    def stav(self):
        s = self.api.get("/status", timeout=20)
        vysledek = {
            "server": s.get("server"), "version": s.get("verze"),
            "comfyui_alive": bool(s.get("comfyZije")), "comfyui_starting": bool(s.get("comfyStartuje")),
            "core_alive": bool(s.get("jadroZije")),
            "model_downloads": s.get("modely"),
            "web": self.verejna + "/",
        }
        try:
            fronta = self.api.get("/comfy/queue", timeout=10)
            vysledek["comfyui_queue"] = {"running": len(fronta.get("queue_running") or []),
                                         "pending": len(fronta.get("queue_pending") or [])}
        except ChybaApi:
            vysledek["comfyui_queue"] = None
        try:
            behy = self.api.get("/core/beh", timeout=15).get("behy", [])
            vysledek["active_jobs"] = [self._souhrn_behu(b, bez_vysledku=True) for b in behy if b.get("stav") not in KONEC][:10]
        except ChybaApi:
            vysledek["active_jobs"] = None
        if not vysledek["comfyui_alive"]:
            vysledek["hint"] = "ComfyUI is not running — jobs will wait or fail. The user can start it in the PocketComfy web (Settings) or on the PC."
        return vysledek

    def seznam_karet(self):
        d = self.karty()
        karty = []
        for c in d.get("karty", []):
            karty.append({"card": c.get("id"), "name": c.get("nazev"), "generates": c.get("generuje", True),
                          "scenes": c.get("sceny", []), "pre_steps": c.get("predkroky", []),
                          "text_to_image_default": c.get("t2i")})
        return {"cards": karty, "input_fields": [p.get("jmeno") for p in (d.get("vstupy") or {}).get("pole", [])],
                "hint": "describe_card(card) gives field names, defaults and allowed values. Read pocketcomfy://guide for multi-step cards."}

    def popis_karty(self, karta, detail=None):
        c = self._karta(karta)
        d = self.karty()

        def pole(trida):
            out = []
            for p in (trida or {}).get("pole", []):
                radek = {"name": p.get("jmeno"), "type": p.get("typ"), "default": zkrat(p.get("vychozi"), 120, 8, 3)}
                if p.get("vycet"):
                    radek["values"] = p["vycet"]
                out.append(radek)
            return out

        sceny = {}
        for s in c.get("sceny", []):
            popis = (d.get("sceny") or {}).get(s) or {}
            if detail and detail != s:
                sceny[s] = {"class": popis.get("trida"), "fields": len(popis.get("pole", [])),
                            "hint": f"describe_card({c.get('id')!r}, detail={s!r}) for all fields"}
            else:
                sceny[s] = {"class": popis.get("trida"), "fields": pole(popis)}
        params = d.get("params") or {}
        vysledek = {"card": c.get("id"), "name": c.get("nazev"), "pre_steps": c.get("predkroky", []),
                    "controls": c.get("ovlada"), "scenes": sceny,
                    "task_shape": {"params": "{…GenParams fields…}", "<one scene field>": "{…}"} if c.get("sceny") else {"params": "{…}"},
                    "inputs": [p.get("jmeno") for p in (d.get("vstupy") or {}).get("pole", [])]}
        recept = next((r for r in d.get("recepty") or [] if r.get("id") == c.get("id")), None)
        if recept:
            vysledek["recipe"] = {
                "does": recept.get("co"), "app_card": recept.get("kartaAppky"), "prompt_field": recept.get("zadani"),
                "required_inputs": [{"field": "inputs." + str(v.get("pole")), "kind": v.get("druh"), "min": v.get("min"),
                                     "order": v.get("popis")} for v in recept.get("vstupy") or []],
                "produces": recept.get("vyrabi"), "needs_user_hand": recept.get("ruka"),
                "pre_steps_in_order": recept.get("predkroky") or [], "rules": recept.get("poznamka") or None}
        if detail in (None, "params"):
            vysledek["params"] = pole(params)
        else:
            vysledek["params"] = "describe_card(card, detail='params') for the GenParams fields"
        vysledek["note"] = ("Send only fields you change; the core fills the rest with defaults. Enum values and field "
                            "names must match exactly. Nested objects use the same Kotlin field names; their exact shape "
                            "can be seen in a draft after a pre-step (get_draft view='full').")
        return vysledek

    def moznosti(self, druh, karta_lory=None, model=None):
        druh = (druh or "").strip().lower()
        if druh == "voices":
            poznamka = None
            try:
                hlasy = self.api.get("/core/predkroky/hlasy", timeout=30).get("hlasy", [])
            except ChybaApi as e:
                try:
                    hlasy = self.api.get(self.spoustec + "/voices", timeout=30).get("voices", [])
                    poznamka = "Listed from disk; the voice service starts by itself when a line is recorded."
                except ChybaApi:
                    raise ChybaApi(f"{e} — The voice library comes from the voice service (Higgs) on the PC, which "
                                   "does not answer now. Ask the user to start it in the PocketComfy web on the PC "
                                   "(Settings → services).") from None
            pole = ("jazyk", "pohlavi", "vek", "popis", "tags", "language", "gender", "age", "description", "is_preset")
            vysledek = {"voices": [{"id": h.get("id"), "name": h.get("name"),
                                    **{k: v for k, v in h.items() if k in pole and v not in (None, "")}} for h in hlasy
                                   if isinstance(h, dict)]}
            if poznamka:
                vysledek["note"] = poznamka
            return vysledek
        if druh == "library":
            try:
                k = self.api.get(self.spoustec + "/asistent/knihovna", timeout=20)
            except ChybaApi:
                return {"characters": [], "hint": "The character library is not available on this server."}
            postavy = []
            for p in k.get("postavy") or []:
                if not isinstance(p, dict):
                    continue
                postavy.append({"name": p.get("jmeno"), "aliases": p.get("prezdivky") or [],
                                "appearance": zkrat(p.get("vzhled") or "", 400),
                                "photos": [{"file": f.get("soubor"), "role": f.get("role")} for f in p.get("fotky") or []
                                           if isinstance(f, dict) and f.get("soubor")],
                                **({"voice": p["hlas"]} if p.get("hlas") else {})})
            return {"characters": postavy,
                    "hint": "photos[].file are names in the ComfyUI input folder (use them in inputs / scene fields); "
                            "voice is 'lib:<voice id>' of list_options('voices'). Role face = identity photo.",
                    "updated": k.get("zmeneno")}
        if druh == "assistant":
            try:
                return self.api.get(self.spoustec + "/asistent/navod", timeout=20)
            except ChybaApi:
                return {"guide": "", "hint": "This server has no Assistant."}
        if druh == "characters":
            status, data, _ = self.api.pozadavek("GET", "/comfy/minimax_h3/refmods", timeout=30)
            if status != 200:
                return {"characters": [], "hint": "Saved characters (RefMod) are not available on this ComfyUI."}
            polozky = json.loads(data.decode("utf-8")).get("items") or []
            return {"characters": [{"file": (o.get("visual") or {}).get("file"),
                                    "name": o.get("subject_name") or o.get("label"),
                                    "appearance": zkrat(o.get("appearance") or "", 300)} for o in polozky]}
        if druh == "loras":
            if not karta_lory:
                raise ChybaApi("loras need lora_kind: 'obrazek' (with model = zimageModel id), 'uprava' (with model = EditMotor, e.g. QWEN21) or 'h3image'.")
            q = {"druh": karta_lory}
            if model:
                q["model"] = model
            return self.api.get("/core/karty/lory?" + urllib.parse.urlencode(q), timeout=60)
        if druh in ("samplers", "profiles", "schedulers", "turbo", "previs"):
            nabidky = self.karty().get("nabidky") or {}
            klic = {"samplers": "samplery", "profiles": "profily", "schedulers": "planovace", "turbo": "turbo", "previs": "previs"}[druh]
            return {druh: nabidky.get(klic)}
        if druh == "settings":
            return self.api.get("/core/nastaveni", timeout=20)
        if druh == "steps":
            return self.api.get("/core/predkroky", timeout=20)
        raise ChybaApi("Unknown kind. Use one of: voices, library, characters, loras, samplers, profiles, schedulers, turbo, "
                       "previs, settings, steps, assistant.")

    def nahraj(self, filename=None, path=None, data_base64=None):
        if path:
            if not self.smi_cist_disk:
                raise ChybaApi("Reading local paths is disabled over HTTP (the server must not read its own disk for a remote "
                               "client). Send the file as data_base64, or use the stdio MCP server on your own machine.")
            cesta = os.path.abspath(os.path.expanduser(path))
            if not os.path.isfile(cesta):
                raise ChybaApi(f"File not found: {path}")
            if os.path.getsize(cesta) > MAX_NAHRANI:
                raise ChybaApi("File is larger than 512 MB.")
            with open(cesta, "rb") as f:
                data = f.read()
            filename = filename or os.path.basename(cesta)
        elif data_base64:
            try:
                data = base64.b64decode(data_base64, validate=False)
            except (ValueError, TypeError):
                raise ChybaApi("data_base64 is not valid base64.")
            if not filename:
                raise ChybaApi("With data_base64 also send filename (with extension, e.g. photo.png).")
        else:
            raise ChybaApi("Send path (stdio only) or data_base64 + filename.")
        filename = os.path.basename(filename.replace("\\", "/")) or "file.bin"
        if "." not in filename:
            raise ChybaApi("filename needs an extension (.png, .jpg, .mp4, .wav …) — ComfyUI decides by it.")
        jmeno = self.api.nahraj(filename, data)
        return {"file": jmeno, "kind": druh_souboru(jmeno), "bytes": len(data),
                "hint": "Use this name in inputs (e.g. inputs={'obrazky': [name]}) or in a scene field."}

    def zaloz_koncept(self, karta, scene_field, scene=None, params=None, inputs=None):
        c = self._karta(karta)
        if scene_field not in c.get("sceny", []):
            raise ChybaApi(f"Card {c['id']} has scenes {c.get('sceny')}; scene_field {scene_field!r} is not one of them.")
        d = self.koncepty.zaloz({"card": c["id"], "scene_field": scene_field, "scene": dict(scene or {}),
                                 "params": dict(params or {}), "inputs": dict(inputs or {})})
        return {"draft_id": d["id"], "card": d["card"], "scene_field": scene_field,
                "next": "run_step(…, draft_id) — see pocketcomfy://guide for the step order of this card",
                "expires_after_days_idle": KONCEPT_DNI}

    def souhrn_konceptu(self, d, pohled="summary"):
        out = {"draft_id": d["id"], "card": d["card"], "scene_field": d["scene_field"], "steps_done": d.get("steps", []),
               "params": d.get("params"), "inputs": d.get("inputs")}
        scena = d.get("scene") or {}
        if pohled == "full":
            out["scene"] = scena
            return out
        out["scene"] = zkrat({k: v for k, v in scena.items() if k not in ("panely", "zadaniUseku", "nahravky")}, 300, 20, 4)
        if "panely" in scena:
            out["panels"] = [{"index": i, **zkrat({k: p.get(k) for k in ("cislo", "popis", "sekundy", "typ", "kamera", "repliky", "podani", "zvuk") if p.get(k) not in (None, "")}, 600, 10, 3)}
                             for i, p in enumerate(scena.get("panely") or [])]
        if scena.get("zadaniUseku"):
            out["segment_prompts"] = [zkrat(z, 500) for z in scena["zadaniUseku"]]
        if scena.get("nahravky"):
            out["recordings"] = sorted((scena.get("nahravky") or {}).keys())
        return out

    def uprav_koncept(self, draft_id, set_=None, remove=None, replace_scene=None, params=None, inputs=None):
        d = self.koncepty.nacti(draft_id)
        if replace_scene is not None:
            if not isinstance(replace_scene, dict):
                raise ChybaApi("replace_scene must be an object (the whole scene).")
            d["scene"] = replace_scene
        zmeny_panelu = False
        for z in set_ or []:
            if not isinstance(z, dict) or "path" not in z:
                raise ChybaApi("Each set item is {\"path\": \"panely[0].popis\", \"value\": …}.")
            nastav_cestou(d["scene"], z["path"], z.get("value"))
            zmeny_panelu |= str(z["path"]).startswith("panely")
        for cesta in remove or []:
            nastav_cestou(d["scene"], cesta, None, smazat=True)
            zmeny_panelu |= str(cesta).startswith("panely")
        if params:
            d["params"] = {**(d.get("params") or {}), **params}
        if inputs:
            d["inputs"] = {**(d.get("inputs") or {}), **inputs}
        poznamka = None
        if (zmeny_panelu or replace_scene is not None) and d["card"] == "SBFILM" and d["scene"].get("zadaniUseku"):
            if zmeny_panelu:
                d["scene"]["zadaniUseku"] = []
                poznamka = "Panels changed → written segment prompts were cleared; run_step('napsat-prompty') again."
        self.koncepty.uloz(d)
        out = self.souhrn_konceptu(d)
        if poznamka:
            out["note"] = poznamka
        return out

    def _souhrn_behu(self, b, bez_vysledku=False):
        out = {"job_id": b.get("id"), "card": b.get("karta"), "status": STAVY.get(b.get("stav"), b.get("stav")),
               "progress": round(float(b.get("postup") or 0), 3), "note": b.get("poznamka"), "error": b.get("chyba")}
        out.update(anglicky(b))
        if b.get("stahovani_modelu"):
            out["downloading_models"] = b["stahovani_modelu"]
        if b.get("licence"):
            out["licenses_waiting"] = [{"name": x.get("nazev"), "link": x.get("odkaz")} for x in b["licence"]]
            out["hint"] = (f"The job waits until the user accepts these model licences on the Models page: {self.verejna}/modely "
                           "— ask the user; do not accept on their behalf.")
        if not bez_vysledku:
            out["results"] = [{"file": (v.get("podslozka") + "/" if v.get("podslozka") else "") + v.get("soubor", ""),
                               "kind": DRUHY_JADRA.get(v.get("druh"), v.get("druh")),
                               "url": adresa_view(self.verejna, v.get("soubor"), v.get("podslozka"), v.get("typ")),
                               "type": v.get("typ")} for v in b.get("vysledky") or []]
            if b.get("texty"):
                out["texts"] = [zkrat(t, 1500) for t in b["texty"]]
            if b.get("seed") is not None:
                out["seed"] = b["seed"]
            if b.get("vylepsene_zadani"):
                out["enhanced_prompt"] = zkrat(b["vylepsene_zadani"], 2000)
            if b.get("kroky"):
                out["segments"] = len(b["kroky"])
        return out

    def _vstupy_konceptu(self, d):
        vstupy = dict(d.get("inputs") or {})
        scena = d.get("scene") or {}
        if d["card"] == "SBFILM" and not vstupy.get("obrazky"):
            obrazky = []
            if scena.get("zdroj", "STORYBOARD") != "DEJ" and scena.get("storyboard"):
                obrazky.append(scena["storyboard"])
            obrazky += [p.get("soubor") for p in scena.get("postavy") or [] if isinstance(p, dict) and p.get("soubor")]
            if obrazky:
                vstupy["obrazky"] = obrazky
        return vstupy

    def spust(self, karta=None, task=None, inputs=None, draft_id=None, chain=None, enhance=None, use_claude=None, extra=None):
        if draft_id:
            d = self.koncepty.nacti(draft_id)
            karta = karta or d["card"]
            if str(karta).upper() != d["card"]:
                raise ChybaApi(f"Draft {draft_id} belongs to card {d['card']}, not {karta}.")
            params = {**(d.get("params") or {}), **((task or {}).get("params") or {})}
            if d["card"] == "SBFILM" and not params.get("prompt") and (d["scene"] or {}).get("nazev"):
                params["prompt"] = d["scene"]["nazev"]
            zadani = {**{k: v for k, v in (task or {}).items() if k != "params"}, "params": params, d["scene_field"]: d["scene"]}
            vstupy = {**self._vstupy_konceptu(d), **(inputs or {})}
        else:
            if not karta:
                raise ChybaApi("Send card (e.g. 'IMAGE') or draft_id.")
            zadani = dict(task or {})
            vstupy = dict(inputs or {})
        c = self._karta(karta)
        if c.get("generuje") is False:
            raise ChybaApi(f"Card {c['id']} does not generate anything (use chat for CHAT).")
        sceny = [k for k in zadani if k not in ("params", "t2i", "sbSpoustece", "talkRefMods")]
        cizi = [k for k in sceny if k not in c.get("sceny", [])]
        if cizi:
            raise ChybaApi(f"Card {c['id']} accepts scenes {c.get('sceny')}; got {cizi}. Put generation settings under task.params.")
        if len(sceny) > 1:
            raise ChybaApi(f"Send at most one scene per job (got {sceny}).")
        telo = {"karta": c["id"], "zadani": zadani, "vstupy": vstupy}
        if enhance is not None:
            telo["vylepsit"] = bool(enhance)
        if use_claude is not None:
            telo["claude"] = bool(use_claude)
        if chain:
            retez = []
            for i, k in enumerate(chain):
                if not isinstance(k, dict):
                    raise ChybaApi(f"chain[{i}] must be an object {{task, inputs?, enhance?}}.")
                krok = {"zadani": k.get("task") or k.get("zadani") or {}}
                if k.get("inputs"):
                    krok["vstupy"] = k["inputs"]
                if k.get("enhance") is not None:
                    krok["vylepsit"] = bool(k["enhance"])
                retez.append(krok)
            telo["retez"] = retez
        for k, v in (extra or {}).items():
            if k in ("pocketcomfy", "klient_id") and v:
                telo[k] = v
        b = self.api.post("/core/beh", telo, timeout=120)
        self._druhy_id[b.get("id")] = "job"
        return self._souhrn_behu(b)

    def beh(self, job_id):
        return self.api.get("/core/beh/" + urllib.parse.quote(job_id, safe=""), timeout=20)

    def behy(self, limit=10):
        behy = self.api.get("/core/beh", timeout=20).get("behy", [])
        return {"jobs": [self._souhrn_behu(b, bez_vysledku=True) | {"results": len(b.get("vysledky") or [])} for b in behy[:max(1, min(50, limit))]]}

    def nahledy(self, b, max_nahledu=MAX_NAHLEDU):
        obrazky = []
        for v in b.get("vysledky") or []:
            if len(obrazky) >= max_nahledu:
                break
            if v.get("druh") != "obrazek" and druh_souboru(v.get("soubor", "")) != "image":
                continue
            if v.get("typ") == "temp" and any(x.get("typ") == "output" for x in b.get("vysledky") or []):
                continue
            try:
                data, _ = self.api.bajty("/comfy/view?" + urllib.parse.urlencode(
                    {"filename": v.get("soubor"), "subfolder": v.get("podslozka") or "", "type": v.get("typ") or "output"}))
            except ChybaApi:
                continue
            n = nahled_obrazku(data)
            if n:
                obrazky.append(n)
        return obrazky

    def _asistent(self, metoda, cesta, telo=None, timeout=60):
        try:
            return self.api.json(metoda, self.spoustec + "/asistent" + cesta, telo, timeout=timeout)
        except ChybaApi as e:
            if metoda == "GET" and cesta == "/zakazky":
                raise ChybaApi(f"This server has no Assistant (it needs Claude Code on the PC): {e}") from None
            raise

    @staticmethod
    def _cesta_zakazky(zid, konec=""):
        return "/zakazka/" + urllib.parse.quote(str(zid or "").strip(), safe="") + konec

    def _soubory_asistenta(self, soubory):
        return [{"file": (v.get("podslozka") + "/" if v.get("podslozka") else "") + v.get("soubor", ""),
                 "kind": DRUHY_JADRA.get(v.get("druh"), v.get("druh")), "seconds": v.get("delka_s"),
                 "url": adresa_view(self.verejna, v.get("soubor"), v.get("podslozka"), v.get("typ"))}
                for v in soubory or [] if isinstance(v, dict) and v.get("soubor")]

    def asistent_zadej(self, text, soubory=None, navazuje_na=None, potvrzovat="long", jazyk="cs"):
        telo = {"klient_id": "mcp-" + secrets.token_hex(12), "text": text, "zdroj": "web", "jazyk": jazyk,
                "potvrzovat": {"long": "dlouhe", "always": "vzdy", "never": "nikdy"}.get(potvrzovat, "dlouhe"),
                "prilohy": [{"soubor": s["file"], "role": s.get("role") or ""} if isinstance(s, dict) else {"soubor": s}
                            for s in soubory or []]}
        if navazuje_na:
            telo["navazuje_na"] = navazuje_na
        return self.asistent_souhrn(self._asistent("GET", self._cesta_zakazky(self._asistent("POST", "/zakazka", telo)["id"])))

    def asistent_stav(self, zid):
        return self._asistent("GET", self._cesta_zakazky(zid))

    def asistent_zakazky(self, limit=10):
        z = self._asistent("GET", "/zakazky").get("zakazky") or []
        return {"tasks": [{"assistant_id": x.get("id"), "status": STAVY_ASISTENTA.get(x.get("stav"), x.get("stav")),
                           "request": zkrat(x.get("text") or "", 160), "summary": zkrat(x.get("shrnuti") or "", 200),
                           "results": self._soubory_asistenta((x.get("vysledek") or {}).get("soubory"))} for x in z[:limit]]}

    def asistent_souhrn(self, z):
        udalosti, plan = z.get("udalosti_seznam") or [], z.get("plan") or {}
        stavy = z.get("kroky") if isinstance(z.get("kroky"), dict) else {}
        posledni = lambda typ: next((u for u in reversed(udalosti) if u.get("typ") == typ), None)
        stav = z.get("stav")
        out = {"assistant_id": z.get("id"), "status": STAVY_ASISTENTA.get(stav, stav),
               "note": z.get("stav_text_en") or z.get("stav_text"), "request": zkrat(z.get("text") or "", 300)}
        if plan:
            out["plan"] = {"version": plan.get("verze"), "summary": plan.get("shrnuti"), "estimate_s": plan.get("odhad_s"),
                           "choices": [{"what": v.get("co"), "value": v.get("hodnota"), "why": v.get("proc")}
                                       for v in plan.get("zvolil") or [] if isinstance(v, dict)],
                           "steps": []}
            for k in plan.get("kroky") or []:
                s = stavy.get(k.get("id")) or {}
                krok = {"id": k.get("id"), "card": k.get("karta"), "does": k.get("popis") or k.get("nazev"),
                        "status": STAVY.get({"ceka": "CEKA", "bezi": "BEZI", "hotovo": "HOTOVO", "chyba": "CHYBA",
                                             "zruseno": "ZRUSENO"}.get(s.get("stav")), s.get("stav"))}
                if s.get("stav") == "bezi":
                    krok.update(progress=s.get("postup"), note=s.get("poznamka_en") or s.get("poznamka"))
                if s.get("chyba"):
                    krok["error"] = zkrat(s.get("chyba_en") or s["chyba"], 600)
                if s.get("vysledky"):
                    krok["results"] = [f["file"] for f in self._soubory_asistenta(s["vysledky"])]
                out["plan"]["steps"].append(krok)
        if stav == "CEKA_SCHVALENI":
            out["next"] = (f"Show the plan to the user. Then assistant_reply(action='approve', plan_version={plan.get('verze')}) "
                           "or action='change' with text.")
        elif stav == "OTAZKA":
            out["questions"] = [{"question": o.get("otazka"), "options": o.get("moznosti") or [], "recommended": o.get("doporucena")}
                                for o in plan.get("otazky") or [] if isinstance(o, dict)]
            out["next"] = "Ask the user, then assistant_reply(action='answer', answers=[one per question]) or action='decide'."
        elif stav == "CEKA_NA_VSTUP":
            v = posledni("vstup") or {}
            out["needs_input"] = {"step": v.get("krok"), "question": v.get("otazka"), "count": v.get("pocet"), "file": v.get("soubor"),
                                  "kind": {"fotka": "photo", "maska": "mask", "policko": "panel number",
                                           "snimek": "frame number"}.get(v.get("druh"), v.get("druh"))}
            out["next"] = ("assistant_reply(action='input', step=…, file=<uploaded photo or mask, white = repaint>) "
                           "or value=<number 1..count>.")
        elif stav in KONEC:
            out["results"] = self._soubory_asistenta((z.get("vysledek") or {}).get("soubory"))
            text = (z.get("vysledek") or {}).get("text")
            if text:
                out["text"] = zkrat(text, 4000)
            k = posledni("kontrola")
            if k:
                out["check"] = {"ok": k.get("sedi"), "text": k.get("text")}
            if stav == "CHYBA":
                ch = posledni("chyba") or {}
                out["error"] = ch.get("text_en") or ch.get("text")
            out["next"] = ("Anything wrong or to be changed: assistant_reply(action='change', text=what to fix); finished steps are "
                           "kept, only what changes is made again." if stav == "HOTOVO" else
                           "assistant_reply(action='retry') continues from the failed step; action='change' with text fixes the plan first.")
        return out

    def asistent_odpovez(self, zid, akce, text=None, odpovedi=None, verze=None, krok=None, soubor=None, hodnota=None):
        z = self.asistent_stav(zid)
        stav = z.get("stav")
        chce = {"approve": ("CEKA_SCHVALENI",), "answer": ("OTAZKA",), "decide": ("OTAZKA",), "input": ("CEKA_NA_VSTUP",),
                "retry": ("CHYBA", "ZRUSENO"), "change": ("CEKA_SCHVALENI", "HOTOVO", "CHYBA", "ZRUSENO")}
        if akce not in chce:
            raise ChybaApi("Unknown action. Use approve, answer, decide, input, change or retry.")
        if stav not in chce[akce]:
            raise ChybaApi(f"Action '{akce}' does not fit now: the task is '{STAVY_ASISTENTA.get(stav, stav)}'. Call assistant_status first.")
        if akce == "approve":
            if verze is None:
                raise ChybaApi("approve needs plan_version from assistant_status (the plan the user has seen).")
            cesta, telo = "/schvalit", {"verze": verze}
        elif akce == "answer":
            cesta, telo = "/odpoved", {"odpovedi": odpovedi or ([text] if text else [])}
        elif akce == "decide":
            cesta, telo = "/odpoved", {"rozhodni_sam": True}
        elif akce == "input":
            cesta, telo = "/vstup", {"krok": krok, "soubor": soubor, "hodnota": hodnota}
        elif akce == "retry":
            cesta, telo = "/zopakovat", {}
        else:
            if not (text or "").strip():
                raise ChybaApi("change needs text: what should be different.")
            cesta, telo = ("/zmenit", {"text": text}) if stav == "CEKA_SCHVALENI" else ("/zopakovat", {"zmena": text})
        self._asistent("POST", self._cesta_zakazky(zid, cesta), telo)
        return self.asistent_souhrn(self.asistent_stav(zid))

    def asistent_zastav(self, zid):
        self._asistent("POST", self._cesta_zakazky(zid, "/zastavit"), {})
        return self.asistent_souhrn(self.asistent_stav(zid))

    def krok(self, nazev, vstup=None, draft_id=None, use_claude=None, plny=False):
        nazev = (nazev or "").strip()
        if not re.fullmatch(r"[a-z][a-z-]{1,30}", nazev):
            raise ChybaApi("Unknown step name. list_options('steps') lists them (cteni, navrh-zaberu, obsadit-hlasy, namluvit, plan, napsat-prompty, vylepsit, …).")
        telo = dict(vstup or {})
        d = None
        if draft_id:
            d = self.koncepty.nacti(draft_id)
            telo.setdefault(d["scene_field"], d["scene"])
        if use_claude is not None:
            telo["claude"] = bool(use_claude)
        if nazev in SYNC_KROKY:
            vysledek = self.api.post(SYNC_KROKY[nazev], telo, timeout=120)
            return self._po_kroku(nazev, {"stav": "HOTOVO", "vysledek": vysledek, "id": None}, d, plny=plny)
        u = self.api.post("/core/predkroky/" + nazev, telo, timeout=120)
        self._druhy_id[u.get("id")] = "step"
        if d is not None:
            self._cekajici_koncept[u.get("id")] = (d["id"], nazev)
        return self._po_kroku(nazev, u, d)

    def _po_kroku(self, nazev, u, d=None, plny=False):
        out = {"step_id": u.get("id"), "step": nazev or u.get("druh"), "status": STAVY.get(u.get("stav"), u.get("stav")),
               "progress": round(float(u.get("postup") or 0), 3), "note": u.get("poznamka"), "error": u.get("chyba")}
        out.update(anglicky(u))
        if u.get("volaniClauda"):
            out["claude_calls"] = u["volaniClauda"]
        if u.get("claudeZprava"):
            out["claude_note"] = u["claudeZprava"]
        if u.get("stav") != "HOTOVO":
            return out
        vysledek = u.get("vysledek") or {}
        if d is None and u.get("id") in self._cekajici_koncept:
            kid, nazev = self._cekajici_koncept.pop(u["id"])
            try:
                d = self.koncepty.nacti(kid)
            except ChybaApi:
                d = None
        if d is not None:
            pole = d["scene_field"]
            if isinstance(vysledek.get(pole), dict):
                d["scene"] = vysledek[pole]
                d.setdefault("steps", []).append(nazev)
                self.koncepty.uloz(d)
                ostatni = {k: v for k, v in vysledek.items() if k != pole}
                out["result"] = ostatni if plny else zkrat(ostatni, 800, 40, 5)
                out["draft"] = self.souhrn_konceptu(d)
                return out
        out["result"] = vysledek if plny else zkrat(vysledek, 4000, 60, 7)
        return out

    def stav_kroku(self, step_id, plny=False):
        u = self.api.get("/core/predkroky/ulohy/" + urllib.parse.quote(step_id, safe=""), timeout=20)
        return self._po_kroku(u.get("druh"), u, plny=plny)

    def druh_id(self, jid):
        if jid in self._druhy_id:
            return self._druhy_id[jid]
        if re.fullmatch(r"u\d+_\d+", str(jid)):
            return "chat"
        status, _, _ = self.api.pozadavek("GET", "/core/beh/" + urllib.parse.quote(jid, safe=""), timeout=15)
        if status == 200:
            return "job"
        status, _, _ = self.api.pozadavek("GET", "/core/predkroky/ulohy/" + urllib.parse.quote(jid, safe=""), timeout=15)
        if status == 200:
            return "step"
        raise ChybaApi(f"No job, step or chat with id {jid!r}. list_jobs shows recent jobs.")

    def zrus(self, jid):
        druh = self.druh_id(jid)
        q = urllib.parse.quote(jid, safe="")
        if druh == "job":
            return self._souhrn_behu(self.api.post(f"/core/beh/{q}/zrusit"), bez_vysledku=True)
        if druh == "step":
            return self._po_kroku(None, self.api.post(f"/core/predkroky/ulohy/{q}/zrusit"))
        self.api.post(f"/higgs/chat/uloha/{q}/zrusit")
        return {"chat_id": jid, "status": "cancelled"}

    def galerie(self, search=None, kind=None, since_hours=None, limit=20, offset=0):
        q = {"max": "2000" if (search or since_hours or kind) else str(min(2000, max(1, offset + limit)))}
        if search:
            q["hledat"] = search[:200]
        if since_hours:
            q["od"] = str(int(time.time() - float(since_hours) * 3600))
        d = self.api.get("/galerie/soubory?" + urllib.parse.urlencode(q), timeout=120)
        mapa = {"image": "obrazek", "video": "video", "audio": "zvuk", "3d": "3d"}
        polozky = d.get("soubory") or []
        if kind:
            polozky = [p for p in polozky if (p.get("druh") or ("video" if p.get("video") else "obrazek")) == mapa.get(kind, kind)]
        okno = polozky[offset:offset + limit]
        out = {"files": [{"file": p["soubor"], "kind": {v: k for k, v in mapa.items()}.get(p.get("druh"), p.get("druh") or ("video" if p.get("video") else "image")),
                          "bytes": p.get("velikost"), "time": time.strftime("%Y-%m-%d %H:%M", time.localtime(p.get("cas") or 0)),
                          **({"prompt": zkrat(p["zadani"], 300)} if p.get("zadani") else {}),
                          "url": adresa_view(self.verejna, os.path.basename(p["soubor"]), os.path.dirname(p["soubor"]))}
                         for p in okno],
               "total_matching": len(polozky), "offset": offset}
        filtr = bool(search or since_hours or kind)
        if not filtr and isinstance(d.get("pocty"), dict):
            out["total_matching"] = sum(v for v in d["pocty"].values() if isinstance(v, int))
        if offset + limit < out["total_matching"]:
            out["next_offset"] = offset + limit
        if d.get("pocty"):
            out["counts_by_kind"] = d["pocty"]
        if search and d.get("zadani_hotovo") is False:
            out["note"] = "The server is still reading prompts from older images; search again in a minute for complete results."
        return out

    def vystup(self, soubor, max_px=NAHLED_PX):
        soubor = (soubor or "").replace("\\", "/").lstrip("/")
        if not soubor or ".." in soubor.split("/"):
            raise ChybaApi("Send a file path as returned by list_outputs / get_job (e.g. 'video/clip_00001_.mp4').")
        podslozka, jmeno = os.path.dirname(soubor), os.path.basename(soubor)
        url = adresa_view(self.verejna, jmeno, podslozka)
        info = {"file": soubor, "kind": druh_souboru(jmeno), "url": url}
        if info["kind"] != "image":
            info["hint"] = "MCP has no video content type; open the URL (or the PocketComfy web gallery) to play it."
            if info["kind"] == "video":
                status, data, _ = self.api.pozadavek(
                    "GET", "/galerie/nahled?" + urllib.parse.urlencode({"soubor": soubor, "w": "768"}), timeout=60)
                if status == 200 and data:
                    info["hint"] = "One still frame of the video is attached; open the URL to play it."
                    return info, [(data, "image/webp")]
            return info, []
        data, _ = self.api.bajty("/comfy/view?" + urllib.parse.urlencode({"filename": jmeno, "subfolder": podslozka, "type": "output"}))
        info["bytes"] = len(data)
        n = nahled_obrazku(data, max(128, min(2048, int(max_px or NAHLED_PX))))
        return info, [n] if n else []

    def smaz(self, soubory):
        if not soubory:
            raise ChybaApi("Send the list of files to move to the trash.")
        v = self.api.post("/galerie/smazat", {"soubory": list(soubory)})
        return {"moved_to_trash": v.get("presunuto"), "batch": v.get("davka"), "errors": v.get("chyby"),
                "hint": "restore_outputs(batch) brings them back."}

    def obnov(self, davka):
        v = self.api.post("/galerie/obnovit", {"davka": davka})
        return {"restored": v.get("obnoveno"), "errors": v.get("chyby")}

    def chat(self, zprava, historie=None, model=None, system=None, cekat=MAX_CEKANI_S):
        zpravy = []
        for z in historie or []:
            role, obsah = z.get("role"), z.get("content") or z.get("obsah")
            if role in ("user", "assistant") and obsah:
                zpravy.append({"role": role, "obsah": str(obsah)})
        zpravy.append({"role": "user", "obsah": str(zprava)})
        telo = {"zpravy": zpravy, "premyslet": False, "web": False}
        if model:
            telo["model"] = model
        if system:
            telo["system"] = system
        radky, hotovo = self.api.radky("POST", "/higgs/chat/zprava", telo, time.time() + max(5, cekat))
        return self._chat_souhrn(radky, hotovo)

    def chat_stav(self, chat_id, cekat=0):
        radky, hotovo = self.api.radky("GET", "/higgs/chat/uloha/" + urllib.parse.quote(chat_id, safe="") + "?od=0", None,
                                       time.time() + max(3, cekat))
        out = self._chat_souhrn(radky, hotovo)
        out["chat_id"] = out.get("chat_id") or chat_id
        return out

    def _chat_souhrn(self, radky, hotovo):
        uid = next((r["uloha"] for r in radky if r.get("uloha")), None)
        if uid:
            self._druhy_id[uid] = "chat"
        radek_chyby = next((r for r in radky if r.get("chyba")), {})
        chyba = radek_chyby.get("chyba")
        text = "".join(r.get("t", "") for r in radky)
        out = {"chat_id": uid, "status": "error" if chyba else ("done" if hotovo else "running"), "answer": text}
        if chyba:
            out["error"] = chyba
            out.update(anglicky(radek_chyby))
        if not hotovo and not chyba:
            out["hint"] = "The model is still loading or writing. Call get_job(chat_id, wait_seconds=30) for the rest."
        return out



CTECI_NASTROJE = ("get_status", "list_cards", "describe_card", "list_options")


def vytvor_mcp(logika, nazev="pocketcomfy", jen_cteni=False):
    from typing import Annotated, Any, Literal

    import anyio
    from pydantic import Field
    from mcp.server import MCPServer
    from mcp.server.mcpserver import Context
    from mcp.server.mcpserver.exceptions import ToolError
    from mcp.types import CallToolResult, ImageContent, TextContent, ToolAnnotations

    mcp = MCPServer(nazev, title="PocketComfy", version=VERZE_MCP,
                    instructions=INSTRUKCE_CTENI if jen_cteni else INSTRUKCE)

    def nastroj(**kw):
        def obal(fn):
            if jen_cteni and fn.__name__ not in CTECI_NASTROJE:
                return fn
            return mcp.tool(**kw)(fn)
        return obal

    CTENI = ToolAnnotations(read_only_hint=True, destructive_hint=False, idempotent_hint=True, open_world_hint=False)
    ZAPIS = ToolAnnotations(read_only_hint=False, destructive_hint=False, idempotent_hint=False, open_world_hint=False)
    ZAPIS_I = ToolAnnotations(read_only_hint=False, destructive_hint=False, idempotent_hint=True, open_world_hint=False)
    NICIVE = ToolAnnotations(read_only_hint=False, destructive_hint=True, idempotent_hint=True, open_world_hint=False)

    async def vlakno(fn, *a, **k):
        try:
            return await anyio.to_thread.run_sync(lambda: fn(*a, **k))
        except ChybaApi as e:
            raise ToolError(str(e)) from None

    def vysledek(data, obrazky=(), rada=None):
        obsah = [TextContent(type="text", text=jako_text(data, rada))]
        for bajty, mime in obrazky or ():
            obsah.append(ImageContent(type="image", data=base64.b64encode(bajty).decode("ascii"), mime_type=mime))
        return CallToolResult(content=obsah, structured_content=data if isinstance(data, dict) else {"result": data})

    async def cekej(ctx, nacti, je_konec, sekund):
        sekund = max(0, min(MAX_CEKANI_S, int(sekund or 0)))
        konec = time.time() + sekund
        stav = await vlakno(nacti)
        while not je_konec(stav) and time.time() < konec:
            try:
                await ctx.report_progress(float(stav.get("postup") or 0) * 100, 100, stav.get("poznamka") or None)
            except Exception:
                pass
            await anyio.sleep(min(2.0, max(0.2, konec - time.time())))
            stav = await vlakno(nacti)
        return stav

    Card = Annotated[str, Field(description="Card id from list_cards, e.g. IMAGE, EDIT, ALLINONE, SBFILM, MUSIC, UPSCALE.")]
    Wait = Annotated[int, Field(description="Seconds to wait for completion inside this call (0–55). Waiting less than the job takes is fine: the job keeps running; call get_job again.", ge=0, le=MAX_CEKANI_S)]

    @nastroj(title="PocketComfy status", annotations=CTENI)
    async def get_status() -> CallToolResult:
        return vysledek(await vlakno(logika.stav))

    @nastroj(title="List cards", annotations=CTENI)
    async def list_cards() -> CallToolResult:
        return vysledek(await vlakno(logika.seznam_karet))

    @nastroj(title="Describe a card", annotations=CTENI)
    async def describe_card(
        card: Card,
        detail: Annotated[str | None, Field(description="Omit for an overview; a scene field name (e.g. 'editScene') or 'params' for all its fields.")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.popis_karty, card, detail), rada="ask describe_card with detail=<one scene>")

    @nastroj(title="List options", annotations=CTENI)
    async def list_options(
        kind: Annotated[Literal["voices", "library", "characters", "loras", "samplers", "profiles", "schedulers", "turbo", "previs", "settings", "steps", "assistant"],
                        Field(description="voices = voice library for speech; library = the user's character library from the phone app (name, photos uploaded on the PC, voice); characters = saved RefMod characters; loras = LoRAs for a model; previs = sets/templates of Scene direction; settings = the user's saved default params; steps = all pre-steps and their inputs; assistant = the recipe format of the PocketComfy Assistant.")],
        lora_kind: Annotated[Literal["obrazek", "uprava", "h3image"] | None, Field(description="Only for kind='loras'.")] = None,
        model: Annotated[str | None, Field(description="Only for kind='loras': zimageModel id (obrazek) or EditMotor (uprava, e.g. QWEN21).")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.moznosti, kind, lora_kind, model))

    @nastroj(title="Upload a file", annotations=ZAPIS)
    async def upload_file(
        path: Annotated[str | None, Field(description="Local file path (only when this MCP server runs on your machine via stdio).")] = None,
        data_base64: Annotated[str | None, Field(description="File content in base64 (any transport).")] = None,
        filename: Annotated[str | None, Field(description="File name with extension; required with data_base64.")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.nahraj, filename, path, data_base64))

    @nastroj(title="Create a draft", annotations=ZAPIS)
    async def create_draft(
        card: Card,
        scene_field: Annotated[str, Field(description="Scene field of the card, e.g. sbFilmScene (SBFILM), talkScene (TALK), obrazkovyScenar (SCENAR), previsScene (PREVIS).")],
        scene: Annotated[dict[str, Any] | None, Field(description="Initial scene fields (only what you set; core defaults fill the rest).")] = None,
        params: Annotated[dict[str, Any] | None, Field(description="GenParams fields for the final job (optional).")] = None,
        inputs: Annotated[dict[str, Any] | None, Field(description="Input files for the final job (optional), e.g. {'obrazky': [...]}.")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.zaloz_koncept, card, scene_field, scene, params, inputs))

    @nastroj(title="Show a draft", annotations=CTENI)
    async def get_draft(
        draft_id: Annotated[str | None, Field(description="Draft id; omit to list drafts.")] = None,
        view: Annotated[Literal["summary", "full"], Field(description="summary = panels/lines/prompts shortened; full = the whole scene JSON.")] = "summary",
    ) -> CallToolResult:
        if not draft_id:
            return vysledek({"drafts": await vlakno(logika.koncepty.seznam)})
        d = await vlakno(logika.koncepty.nacti, draft_id)
        return vysledek(logika.souhrn_konceptu(d, view), rada="use view='summary' or update fields by path")

    @nastroj(title="Edit a draft", annotations=ZAPIS_I)
    async def update_draft(
        draft_id: Annotated[str, Field(description="Draft id from create_draft.")],
        set: Annotated[list[dict[str, Any]] | None, Field(description="Changes [{'path': 'panely[2].popis', 'value': '…'}]; [n] past the end appends.")] = None,
        remove: Annotated[list[str] | None, Field(description="Paths to delete, e.g. ['panely[3]'].")] = None,
        replace_scene: Annotated[dict[str, Any] | None, Field(description="Replace the whole scene (rarely needed).")] = None,
        params: Annotated[dict[str, Any] | None, Field(description="GenParams fields to merge.")] = None,
        inputs: Annotated[dict[str, Any] | None, Field(description="Input files to merge.")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.uprav_koncept, draft_id, set, remove, replace_scene, params, inputs))

    @nastroj(title="Run a pre-step", annotations=ZAPIS)
    async def run_step(
        ctx: Context,
        step: Annotated[str, Field(description="Pre-step name: cteni, navrh-zaberu, obsadit-hlasy, repliky, namluvit, plan, napsat-prompty, vylepsit, nahled, bubliny, odstraneni, nahravky, video-info, hlas-vzorek, previs, storyboard (story → whole storyboard sheet drawn on the PC), storyboard-plan, storyboard-prepis, storyboard-list, storyboard-oprava. list_options('steps') shows inputs.")],
        draft_id: Annotated[str | None, Field(description="Draft whose scene goes in; the resulting scene is written back into the draft.")] = None,
        input: Annotated[dict[str, Any] | None, Field(description="Other step inputs, e.g. {'panel': 1, 'index': 0} for namluvit, {'krokOd': 1} for napsat-prompty, {'druh': 'h3', 'zadani': '…'} for vylepsit, {'zadani': '<story>', 'policek': 9, 'format': '9:16', 'pise': 'claude'|'mistni'} for storyboard (pise = who writes the plan; omit = the local model).")] = None,
        use_claude: Annotated[bool | None, Field(description="Let Claude Code on the PC write storyboard/prompts (like the web setting). Omit for the server default.")] = None,
        wait_seconds: Wait = 25,
    ) -> CallToolResult:
        u = await vlakno(logika.krok, step, input, draft_id, use_claude)
        if u.get("step_id") and u["status"] not in ("done", "error", "cancelled") and wait_seconds:
            sid = u["step_id"]
            stav = await cekej(ctx, lambda: logika.api.get("/core/predkroky/ulohy/" + urllib.parse.quote(sid, safe="")),
                               lambda s: s.get("stav") in KONEC, wait_seconds)
            u = await vlakno(logika._po_kroku, step, stav)
        return vysledek(u)

    @nastroj(title="Start a job", annotations=ZAPIS)
    async def start_job(
        ctx: Context,
        card: Annotated[str | None, Field(description="Card id (omit with draft_id).")] = None,
        task: Annotated[dict[str, Any] | None, Field(description="{'params': {GenParams fields}, '<scene field>': {…}} — only fields you change. Example IMAGE: {'params': {'prompt': 'a red fox in snow'}}.")] = None,
        inputs: Annotated[dict[str, Any] | None, Field(description="Uploaded file names: {'obrazky': [...], 'video': '…', 'talkZvuky': [...], …}.")] = None,
        draft_id: Annotated[str | None, Field(description="Run the card of a draft with its scene/params/inputs.")] = None,
        chain: Annotated[list[dict[str, Any]] | None, Field(description="Further segments [{'task': {…}, 'inputs'?: {…}, 'enhance'?: bool}] for ALLINONE Extend, LONG, LONGMM (max 7 in total).")] = None,
        enhance: Annotated[bool | None, Field(description="Rewrite the prompt like ✨ before the run (where the card supports it).")] = None,
        use_claude: Annotated[bool | None, Field(description="Let Claude Code on the PC write prompts where the card can.")] = None,
        wait_seconds: Wait = 0,
    ) -> CallToolResult:
        b = await vlakno(logika.spust, card, task, inputs, draft_id, chain, enhance, use_claude)
        obrazky = []
        if wait_seconds and b["status"] not in ("done", "error", "cancelled"):
            jid = b["job_id"]
            surovy = await cekej(ctx, lambda: logika.beh(jid), lambda s: s.get("stav") in KONEC, wait_seconds)
            b = logika._souhrn_behu(surovy)
            if surovy.get("stav") == "HOTOVO":
                obrazky = await vlakno(logika.nahledy, surovy)
        return vysledek(b, obrazky)

    @nastroj(title="Job / step / chat status", annotations=CTENI)
    async def get_job(
        ctx: Context,
        job_id: Annotated[str, Field(description="job_id from start_job, step_id from run_step or chat_id from chat.")],
        wait_seconds: Wait = 0,
        previews: Annotated[bool, Field(description="Attach small image previews of finished image results.")] = True,
    ) -> CallToolResult:
        druh = await vlakno(logika.druh_id, job_id)
        if druh == "chat":
            return vysledek(await vlakno(logika.chat_stav, job_id, wait_seconds))
        if druh == "step":
            stav = await cekej(ctx, lambda: logika.api.get("/core/predkroky/ulohy/" + urllib.parse.quote(job_id, safe="")),
                               lambda s: s.get("stav") in KONEC, wait_seconds)
            return vysledek(await vlakno(logika._po_kroku, stav.get("druh"), stav))
        surovy = await cekej(ctx, lambda: logika.beh(job_id), lambda s: s.get("stav") in KONEC, wait_seconds)
        obrazky = await vlakno(logika.nahledy, surovy) if previews and surovy.get("stav") == "HOTOVO" else []
        return vysledek(logika._souhrn_behu(surovy), obrazky)

    @nastroj(title="Recent jobs", annotations=CTENI)
    async def list_jobs(limit: Annotated[int, Field(ge=1, le=50, description="How many recent jobs.")] = 10) -> CallToolResult:
        return vysledek(await vlakno(logika.behy, limit))

    @nastroj(title="Cancel a job", annotations=NICIVE)
    async def cancel_job(job_id: Annotated[str, Field(description="job_id, step_id or chat_id.")]) -> CallToolResult:
        return vysledek(await vlakno(logika.zrus, job_id))

    @nastroj(title="Search outputs", annotations=CTENI)
    async def list_outputs(
        search: Annotated[str | None, Field(description="Words in the file name or in the prompt saved in the image.")] = None,
        kind: Annotated[Literal["image", "video", "audio", "3d"] | None, Field(description="Only this kind.")] = None,
        since_hours: Annotated[float | None, Field(description="Only files from the last N hours.", gt=0)] = None,
        limit: Annotated[int, Field(ge=1, le=100)] = 20,
        offset: Annotated[int, Field(ge=0)] = 0,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.galerie, search, kind, since_hours, limit, offset), rada="narrow with search/kind/since_hours")

    @nastroj(title="Show an output", annotations=CTENI)
    async def get_output(
        file: Annotated[str, Field(description="Path as in list_outputs/get_job, e.g. 'video/x_00001_.mp4' or 'ComfyUI_00012_.png'.")],
        max_px: Annotated[int, Field(ge=128, le=2048, description="Longest side of the image preview.")] = NAHLED_PX,
    ) -> CallToolResult:
        info, obrazky = await vlakno(logika.vystup, file, max_px)
        return vysledek(info, obrazky)

    @nastroj(title="Move outputs to trash", annotations=NICIVE)
    async def delete_outputs(files: Annotated[list[str], Field(description="Paths as in list_outputs.", min_length=1)]) -> CallToolResult:
        return vysledek(await vlakno(logika.smaz, files))

    @nastroj(title="Restore outputs", annotations=ZAPIS_I)
    async def restore_outputs(batch: Annotated[str, Field(description="batch from delete_outputs.")]) -> CallToolResult:
        return vysledek(await vlakno(logika.obnov, batch))

    @nastroj(title="Chat with the PC's language model", annotations=ZAPIS)
    async def chat(
        message: Annotated[str, Field(description="The user message.")],
        history: Annotated[list[dict[str, str]] | None, Field(description="Earlier turns [{'role': 'user'|'assistant', 'content': '…'}].")] = None,
        model: Annotated[str | None, Field(description="Chat model id of the PC (default gemma).")] = None,
        system: Annotated[str | None, Field(description="Extra system instructions.")] = None,
        wait_seconds: Wait = MAX_CEKANI_S,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.chat, message, history, model, system, wait_seconds))

    AssistantId = Annotated[str, Field(description="assistant_id from assistant_start or assistant_status.")]

    @nastroj(title="Give the Assistant a whole task", annotations=ZAPIS)
    async def assistant_start(
        ctx: Context,
        request: Annotated[str, Field(description="What the user wants, in their own words and language, with every detail they gave (length, format, music, characters …).", min_length=1)],
        files: Annotated[list[dict[str, str]] | None, Field(description="Uploaded inputs [{'file': name from upload_file, 'role': 'person' | 'product' | 'background' …}].")] = None,
        continue_from: Annotated[str | None, Field(description="assistant_id of an earlier task to build on ('now make a sequel').")] = None,
        confirm: Annotated[Literal["long", "always", "never"], Field(description="When to stop and show the plan first: long = only for long work, always, never (only if the user said to just do it).")] = "long",
        language: Annotated[Literal["cs", "en"], Field(description="Language of the user.")] = "cs",
        wait_seconds: Wait = 0,
    ) -> CallToolResult:
        z = await vlakno(logika.asistent_zadej, request, files, continue_from, confirm, language)
        if wait_seconds:
            z = await vlakno(logika.asistent_souhrn, await cekej_asistenta(ctx, z["assistant_id"], wait_seconds))
        return vysledek(z)

    async def cekej_asistenta(ctx, zid, sekund):
        return await cekej(ctx, lambda: logika.asistent_stav(zid), lambda s: s.get("stav") in ASISTENT_CEKA_NA_CLOVEKA, sekund)

    @nastroj(title="Assistant task status", annotations=CTENI)
    async def assistant_status(
        ctx: Context,
        assistant_id: Annotated[str | None, Field(description="Omit for the list of recent Assistant tasks (also those from the phone and the web).")] = None,
        wait_seconds: Wait = 0,
    ) -> CallToolResult:
        if not assistant_id:
            return vysledek(await vlakno(logika.asistent_zakazky))
        return vysledek(await vlakno(logika.asistent_souhrn, await cekej_asistenta(ctx, assistant_id, wait_seconds)))

    @nastroj(title="Answer or correct the Assistant", annotations=ZAPIS)
    async def assistant_reply(
        assistant_id: AssistantId,
        action: Annotated[Literal["approve", "answer", "decide", "input", "change", "retry"], Field(description="approve the plan; answer its questions; decide = let it choose; input = the photo/mask/number it waits for; change = correct the plan or a FINISHED result in words; retry after an error.")],
        text: Annotated[str | None, Field(description="change: what should be different, e.g. 'the roar covers her line, move it after it'.")] = None,
        answers: Annotated[list[str] | None, Field(description="answer: one per question, in order.")] = None,
        plan_version: Annotated[int | None, Field(description="approve: version of the plan the user has seen.")] = None,
        step: Annotated[str | None, Field(description="input: needs_input.step.")] = None,
        file: Annotated[str | None, Field(description="input: uploaded photo or mask.")] = None,
        value: Annotated[int | None, Field(description="input: number of the panel or frame.")] = None,
    ) -> CallToolResult:
        return vysledek(await vlakno(logika.asistent_odpovez, assistant_id, action, text, answers, plan_version, step, file, value))

    @nastroj(title="Stop an Assistant task", annotations=NICIVE)
    async def assistant_stop(assistant_id: AssistantId) -> CallToolResult:
        return vysledek(await vlakno(logika.asistent_zastav, assistant_id))

    if jen_cteni:
        return mcp

    @mcp.resource("pocketcomfy://guide", name="guide", title="PocketComfy workflows", mime_type="text/markdown",
                  description="Step order for every card, including multi-step cards (storyboard film, dialogues, screenplay).")
    def pruvodce() -> str:
        return PRUVODCE

    @mcp.prompt(title="Make a film from a storyboard")
    def storyboard_film(story_or_sheet: str = "") -> str:
        return ("Make a film with PocketComfy (card SBFILM). Follow the 'Film from storyboard' section of the resource "
                "pocketcomfy://guide exactly, show me the panels after reading/proposing and the lines before recording, "
                "and ask before starting the final film job.\n\nStoryboard / story: " + (story_or_sheet or "(ask me)"))

    return mcp



class AsgiMost:

    def __init__(self, asgi):
        self.asgi = asgi
        self._lifespan = None
        self._fronta = None
        self._konec = None

    async def start(self):
        import asyncio
        self._fronta = asyncio.Queue()
        nastartovano = asyncio.get_running_loop().create_future()
        self._konec = asyncio.get_running_loop().create_future()

        async def receive():
            return await self._fronta.get()

        async def send(zprava):
            t = zprava.get("type")
            if t == "lifespan.startup.complete" and not nastartovano.done():
                nastartovano.set_result(True)
            elif t == "lifespan.startup.failed" and not nastartovano.done():
                nastartovano.set_exception(RuntimeError(zprava.get("message") or "MCP lifespan failed"))
            elif t in ("lifespan.shutdown.complete", "lifespan.shutdown.failed") and not self._konec.done():
                self._konec.set_result(True)

        await self._fronta.put({"type": "lifespan.startup"})
        self._lifespan = asyncio.get_running_loop().create_task(
            self.asgi({"type": "lifespan", "asgi": {"version": "3.0"}, "state": {}}, receive, send))
        await asyncio.wait_for(nastartovano, 30)

    async def stop(self):
        import asyncio
        if self._lifespan is None:
            return
        await self._fronta.put({"type": "lifespan.shutdown"})
        try:
            await asyncio.wait_for(self._konec, 10)
        except (asyncio.TimeoutError, Exception):
            self._lifespan.cancel()

    async def obsluz(self, request):
        import asyncio
        from aiohttp import web
        telo = await request.read()
        hlavicky = [(k.lower().encode("latin-1"), v.encode("latin-1")) for k, v in request.headers.items()]
        host = request.host or "127.0.0.1"
        scope = {"type": "http", "asgi": {"version": "3.0"}, "http_version": "1.1", "method": request.method,
                 "scheme": request.scheme, "path": request.path, "raw_path": request.path.encode("utf-8"),
                 "query_string": request.query_string.encode("latin-1"), "root_path": "", "headers": hlavicky,
                 "client": (request.remote or "127.0.0.1", 0), "server": (host.split(":")[0], 0), "state": {}}
        odeslano = {"telo": False}
        odpojeno = asyncio.Event()
        stav = {"odpoved": None}

        async def receive():
            if not odeslano["telo"]:
                odeslano["telo"] = True
                return {"type": "http.request", "body": telo, "more_body": False}
            await odpojeno.wait()
            return {"type": "http.disconnect"}

        async def send(zprava):
            if zprava["type"] == "http.response.start":
                o = web.StreamResponse(status=zprava["status"])
                for k, v in zprava.get("headers") or []:
                    jmeno = k.decode("latin-1")
                    if jmeno.lower() in ("content-length", "transfer-encoding", "connection"):
                        continue
                    o.headers.add(jmeno, v.decode("latin-1"))
                await o.prepare(request)
                stav["odpoved"] = o
            elif zprava["type"] == "http.response.body":
                o = stav["odpoved"]
                if zprava.get("body"):
                    await o.write(zprava["body"])
                if not zprava.get("more_body"):
                    await o.write_eof()

        try:
            await self.asgi(scope, receive, send)
        finally:
            odpojeno.set()
        return stav["odpoved"] if stav["odpoved"] is not None else web.Response(status=500, text="MCP: no response")


def _pridej_oddelene_mcp():
    try:
        import mcp
        return
    except ImportError:
        pass
    koren = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    for site in (os.path.join(koren, "mcp_env", "Lib", "site-packages"), os.path.join(koren, "mcp_env", "lib", "site-packages")):
        if os.path.isdir(os.path.join(site, "mcp")):
            sys.path.insert(0, site)
            for jmeno in [m for m in sys.modules if m == "pydantic" or m.startswith(("pydantic.", "pydantic_core"))]:
                del sys.modules[jmeno]
            return


def zapoj(server):
    stav = {"most": None, "cteni": None, "chyba": None}
    listen = getattr(server, "listen", "127.0.0.1")
    host = "127.0.0.1" if listen in ("0.0.0.0", "::", "", "127.0.0.1", "localhost") else listen
    host = f"[{host}]" if ":" in host else host
    zaklad = f"http://{host}:{server.port}"

    async def pri_startu(app):
        try:
            _pridej_oddelene_mcp()
            from mcp.server.transport_security import TransportSecuritySettings
            koncepty = Koncepty(os.path.join(os.path.expanduser("~"), ".pocketcomfy", "mcp_koncepty"))
            logika = PocketComfy(Api(zaklad, token=server.token), koncepty, smi_cist_disk=False)
            mcp = vytvor_mcp(logika)
            asgi = mcp.streamable_http_app(streamable_http_path="/mcp", stateless_http=True,
                                           transport_security=TransportSecuritySettings(enable_dns_rebinding_protection=False))
            stav["most"] = AsgiMost(asgi)
            await stav["most"].start()
            cteni = vytvor_mcp(logika, jen_cteni=True)
            stav["cteni"] = AsgiMost(cteni.streamable_http_app(
                streamable_http_path="/mcp-cteni", stateless_http=True,
                transport_security=TransportSecuritySettings(enable_dns_rebinding_protection=False)))
            await stav["cteni"].start()
            server.log("MCP: /mcp a /mcp-cteni připraveno (Streamable HTTP, launcher/mcp_pocketcomfy.py)")
        except ImportError as e:
            stav["chyba"] = (f"MCP is not available: Python package 'mcp' is missing in the server environment ({e}). "
                             "Install it with: <server python> -m pip install \"mcp==2.3.0\"  — or use the stdio server "
                             "(pc/launcher/mcp_pocketcomfy.py) from any Python that has it.")
            server.log("MCP: vypnuto — chybí balíček mcp")
        except Exception as e:
            stav["chyba"] = f"MCP failed to start: {e!r}"
            server.log(f"MCP: start selhal: {e!r}")

    async def pri_konci(app):
        for klic in ("most", "cteni"):
            if stav[klic]:
                await stav[klic].stop()

    async def h_mcp_cteni(request):
        return await h_mcp(request, "cteni")

    async def h_mcp(request, ktery="most"):
        from aiohttp import web
        from multidict import CIMultiDict
        hlavicky = CIMultiDict(request.headers)
        auth = request.headers.get("Authorization", "")
        if auth.lower().startswith("bearer ") and HLAVICKA_TOKENU not in request.headers:
            hlavicky[HLAVICKA_TOKENU] = auth[7:].strip()
        import zabezpeceni
        if not zabezpeceni.smi_nebezpecne(request.remote, hlavicky, server.token):
            server._zapis_odmitnuti(request, "MCP bez přístupového tokenu")
            return web.json_response({"jsonrpc": "2.0", "id": None, "error": {
                "code": -32001, "message": f"PocketComfy MCP needs the access token (header {HLAVICKA_TOKENU} or "
                                           f"Authorization: Bearer). {TOKEN_RADA}"}}, status=401, headers={"WWW-Authenticate": "Bearer"})
        if stav[ktery] is None:
            return web.json_response({"jsonrpc": "2.0", "id": None, "error": {
                "code": -32603, "message": stav["chyba"] or "MCP is starting."}}, status=503)
        return await stav[ktery].obsluz(request)

    server.mcp_stav = stav
    server.app.router.add_route("*", "/mcp", h_mcp)
    server.app.router.add_route("*", "/mcp-cteni", h_mcp_cteni)
    server.app.on_startup.append(pri_startu)
    server.app.on_cleanup.append(pri_konci)



def main(argv=None):
    p = argparse.ArgumentParser(description="PocketComfy MCP server (stdio). Spouští ho MCP klient, ne člověk.")
    p.add_argument("--server", default=os.environ.get("POCKETCOMFY_SERVER", "http://127.0.0.1:8197"),
                   help="adresa serveru PocketComfy (výchozí http://127.0.0.1:8197)")
    p.add_argument("--token", default=os.environ.get("POCKETCOMFY_TOKEN"),
                   help="přístupový token serveru (nutný z jiného PC; jinak proměnná POCKETCOMFY_TOKEN)")
    p.add_argument("--koncepty", default=os.path.join(os.path.expanduser("~"), ".pocketcomfy", "mcp_koncepty"),
                   help="složka konceptů vícekrokových karet")
    a = p.parse_args(argv)
    try:
        import mcp
    except ImportError:
        sys.stderr.write("Chybí balíček 'mcp' (oficiální MCP SDK). Nainstaluj: python -m pip install \"mcp==2.3.0\"\n")
        return 2
    logika = PocketComfy(Api(a.server, token=a.token), Koncepty(a.koncepty), smi_cist_disk=True)
    vytvor_mcp(logika).run("stdio")
    return 0


if __name__ == "__main__":
    sys.exit(main())
