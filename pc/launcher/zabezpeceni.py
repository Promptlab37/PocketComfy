
import hmac
import json
import os
import secrets
import shutil
import socket
import subprocess
import threading
import time

HLAVICKA_TOKENU = "X-PocketComfy-Token"
LOKALNI_HOSTY = frozenset({"127.0.0.1", "localhost", "::1"})
LOKALNI_ADRESY = frozenset({"127.0.0.1", "::1", "::ffff:127.0.0.1"})
BEZPECNE_METODY = frozenset({"GET", "HEAD"})
TYPY_TELA = frozenset({"application/json", "application/octet-stream"})
CESTY_MULTIPART = ("/comfy/", "/studio/")
MIN_DELKA_TOKENU = 16
_ZNAKY_HOSTU = frozenset("abcdefghijklmnopqrstuvwxyz0123456789.-_:")



def cesta_configu():
    return os.environ.get("POCKETCOMFY_CONFIG") or os.path.join(os.path.dirname(os.path.abspath(__file__)), "config.json")


def nacti_config(cesta=None):
    try:
        with open(cesta or cesta_configu(), encoding="utf-8") as f:
            data = json.load(f)
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


_ZAMEK_CONFIGU = threading.Lock()


def uloz_do_configu(cesta, zmeny):
    with _ZAMEK_CONFIGU:
        with open(cesta, encoding="utf-8") as f:
            soubor = json.load(f)
        if not isinstance(soubor, dict):
            raise ValueError("config není objekt")
        for klic, hodnota in zmeny.items():
            if hodnota is None:
                soubor.pop(klic, None)
            else:
                soubor[klic] = hodnota
        docasny = cesta + ".novy"
        with open(docasny, "w", encoding="utf-8", newline="\n") as f:
            json.dump(soubor, f, ensure_ascii=False, indent=2)
        os.replace(docasny, cesta)


def pravda(hodnota):
    if isinstance(hodnota, str):
        return hodnota.strip().lower() in ("1", "true", "ano", "yes")
    return hodnota is True



def jmeno_hostu(hlavicka):
    if not isinstance(hlavicka, str):
        return None
    h = hlavicka.strip().lower()
    if not h:
        return None
    if h.startswith("["):
        konec = h.find("]")
        if konec < 0:
            return None
        jmeno, zbytek = h[1:konec], h[konec + 1:]
        if zbytek and not (zbytek.startswith(":") and zbytek[1:].isdigit()):
            return None
    elif h.count(":") == 1:
        jmeno, port = h.split(":")
        if not port.isdigit():
            return None
    else:
        jmeno = h
    jmeno = jmeno.rstrip(".")
    if not jmeno or any(z not in _ZNAKY_HOSTU for z in jmeno):
        return None
    return jmeno


def rychle_hosty():
    hosty = set(LOKALNI_HOSTY)
    try:
        jmeno = socket.gethostname().strip().lower().rstrip(".")
    except OSError:
        jmeno = ""
    if jmeno:
        hosty.add(jmeno)
        try:
            for polozka in socket.getaddrinfo(jmeno, None):
                hosty.add(polozka[4][0].split("%")[0].lower())
        except OSError:
            pass
        try:
            cele = socket.getfqdn().strip().lower().rstrip(".")
            if cele:
                hosty.add(cele)
        except OSError:
            pass
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("192.0.2.1", 9))
            hosty.add(s.getsockname()[0])
    except OSError:
        pass
    return hosty


def tailscale_hosty():
    exe = shutil.which("tailscale")
    if not exe:
        k = os.path.join(os.environ.get("ProgramFiles", "C:/Program Files"), "Tailscale", "tailscale.exe")
        exe = k if os.path.isfile(k) else None
    if not exe:
        return set()
    try:
        v = subprocess.run([exe, "status", "--json"], capture_output=True, timeout=4,
                           creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        ja = (json.loads(v.stdout.decode("utf-8", "replace") or "null") or {}).get("Self") or {} if v.returncode == 0 else {}
    except (OSError, subprocess.TimeoutExpired, ValueError, AttributeError):
        return set()
    hosty = {str(ip).lower() for ip in (ja.get("TailscaleIPs") or [])}
    dns = str(ja.get("DNSName") or "").strip().lower().rstrip(".")
    if dns:
        hosty.add(dns)
        hosty.add(dns.split(".")[0])
    kratke = str(ja.get("HostName") or "").strip().lower()
    if kratke:
        hosty.add(kratke)
    return hosty


class PovoleneHosty:

    def __init__(self, extra=(), rychle=rychle_hosty, pomale=tailscale_hosty, po_odmitnuti_s=10):
        self.extra = set()
        for h in extra or ():
            j = jmeno_hostu(h) if isinstance(h, str) else None
            if j:
                self.extra.add(j)
        self._rychle = rychle
        self._pomale = pomale
        self._po_odmitnuti_s = po_odmitnuti_s
        self._z_pomalych = set()
        self._posledni = 0.0
        self._vlakno = None
        self.hosty = set(LOKALNI_HOSTY) | self.extra
        self.obnov(pomale_taky=False)

    def obnov(self, pomale_taky=True):
        if pomale_taky:
            try:
                self._z_pomalych = set(self._pomale() or ())
            except Exception:
                pass
        try:
            rychle = set(self._rychle() or ())
        except Exception:
            rychle = set()
        self.hosty = set(LOKALNI_HOSTY) | self.extra | rychle | self._z_pomalych
        self._posledni = time.time()

    def povolen(self, hlavicka):
        jmeno = jmeno_hostu(hlavicka)
        if jmeno is None:
            return False
        if jmeno in self.hosty:
            return True
        if time.time() - self._posledni > self._po_odmitnuti_s:
            self.obnov(pomale_taky=False)
            return jmeno in self.hosty
        return False

    def spust_obnovu(self, interval_s=300):
        if self._vlakno is not None:
            return

        def smycka():
            while True:
                self.obnov(pomale_taky=True)
                time.sleep(interval_s)

        self._vlakno = threading.Thread(target=smycka, name="povolene-hosty", daemon=True)
        self._vlakno.start()



def _bez_vychoziho_portu(schema, adresa):
    vychozi = {"http": ":80", "https": ":443"}.get(schema, "")
    return adresa[:-len(vychozi)] if vychozi and adresa.endswith(vychozi) else adresa


def origin_povolen(origin, host, povolene_originy=()):
    if origin is None or origin == "":
        return True
    o = origin.strip().lower().rstrip("/")
    if o in {str(p).strip().lower().rstrip("/") for p in (povolene_originy or ())}:
        return True
    if "://" not in o:
        return False
    schema, adresa = o.split("://", 1)
    if schema not in ("http", "https") or not adresa or "/" in adresa or not isinstance(host, str):
        return False
    h = host.strip().lower()
    return bool(h) and (adresa == h or _bez_vychoziho_portu(schema, adresa) == _bez_vychoziho_portu(schema, h))


def ma_telo(hlavicky):
    if hlavicky.get("Transfer-Encoding"):
        return True
    try:
        return int(hlavicky.get("Content-Length") or 0) > 0
    except (TypeError, ValueError):
        return True


def typ_tela_povolen(content_type, cesta, cesty_multipart=CESTY_MULTIPART):
    typ = (content_type or "").split(";")[0].strip().lower()
    if typ in TYPY_TELA:
        return True
    return typ == "multipart/form-data" and any(cesta.startswith(c) for c in cesty_multipart)


KOD_HOST = "neznamy_host"
KOD_ORIGIN = "cizi_origin"
KOD_TYP = "spatny_typ"
KOD_JEN_Z_PC = "jen_z_pc"


def zkontroluj_s_kodem(metoda, cesta, hlavicky, hosty, povolene_originy=(), cesty_multipart=CESTY_MULTIPART):
    host = hlavicky.get("Host")
    if not hosty.povolen(host):
        return False, KOD_HOST, "Neznámá adresa serveru v hlavičce Host. Vlastní jméno nebo adresu přidej do `povolene_hosty` v configu."
    websocket = (hlavicky.get("Upgrade") or "").strip().lower() == "websocket"
    if metoda.upper() in BEZPECNE_METODY and not websocket:
        return True, "", ""
    if not origin_povolen(hlavicky.get("Origin"), host, povolene_originy):
        return False, KOD_ORIGIN, "Požadavek nepřišel ze stránky serveru (hlavička Origin)."
    if (hlavicky.get("Sec-Fetch-Site") or "").strip().lower() == "cross-site":
        return False, KOD_ORIGIN, "Požadavek nepřišel ze stránky serveru (cizí web)."
    if not websocket and ma_telo(hlavicky) and not typ_tela_povolen(hlavicky.get("Content-Type"), cesta, cesty_multipart):
        return False, KOD_TYP, "Tělo požadavku musí být JSON (Content-Type: application/json)."
    return True, "", ""


def zkontroluj(metoda, cesta, hlavicky, hosty, povolene_originy=(), cesty_multipart=CESTY_MULTIPART):
    ok, _, duvod = zkontroluj_s_kodem(metoda, cesta, hlavicky, hosty, povolene_originy, cesty_multipart)
    return ok, duvod



HLAVICKY_PROXY = ("X-Forwarded-For", "X-Forwarded-Host", "Forwarded", "Tailscale-User-Login")


def je_mistni(adresa_spojeni, hlavicky):
    if adresa_spojeni not in LOKALNI_ADRESY or any(hlavicky.get(h) for h in HLAVICKY_PROXY):
        return False
    return jmeno_hostu(hlavicky.get("Host")) in LOKALNI_HOSTY


def token_plati(poslany, ocekavany):
    if not isinstance(poslany, str) or not isinstance(ocekavany, str) or len(ocekavany) < MIN_DELKA_TOKENU:
        return False
    return hmac.compare_digest(poslany.strip().encode("utf-8"), ocekavany.encode("utf-8"))


def smi_nebezpecne(adresa_spojeni, hlavicky, token):
    return je_mistni(adresa_spojeni, hlavicky) or token_plati(hlavicky.get(HLAVICKA_TOKENU), token)


def zajisti_token(cfg, cesta=None, log=None):
    token = cfg.get("pristupovy_token")
    if isinstance(token, str) and len(token.strip()) >= MIN_DELKA_TOKENU:
        return token.strip()
    token = secrets.token_urlsafe(32)
    cfg["pristupovy_token"] = token
    ulozeno = False
    if cesta:
        try:
            uloz_do_configu(cesta, {"pristupovy_token": token})
            ulozeno = True
        except (OSError, ValueError) as e:
            if log:
                log(f"přístupový token nejde uložit do configu ({e.__class__.__name__}) — platí jen do ukončení serveru")
    if log and ulozeno:
        log("vygenerován přístupový token (config `pristupovy_token`); ukáže ho Nastavení na tomto PC")
    return token
