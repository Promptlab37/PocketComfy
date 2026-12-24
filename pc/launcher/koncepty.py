import json
import os
import re
import threading
import time

SLOZKA = "koncepty"
PODSLOZKA_SOUBORU = "pocketcomfy_koncepty"
VERZE = 1
MAX_BAJTU = 256 * 1024
MAX_KARET = 200
MAX_POPIS = 200
MAX_ZARIZENI = 80
_ID = re.compile("^[A-Z0-9_]{1,64}$")
_ZARIZENI = re.compile("^[A-Za-z0-9_.:-]{1,%d}$" % MAX_ZARIZENI)
ZDROJE = ("web", "appka", "asistent")


class ChybaTvaru(ValueError):
    pass


class PrilisVelky(ChybaTvaru):
    pass


def ted_ms():
    return int(time.time() * 1000)


def platne_id(karta):
    return isinstance(karta, str) and bool(_ID.match(karta))


def over(telo, karta, ted=None):
    ted = ted_ms() if ted is None else ted
    if not platne_id(karta):
        raise ChybaTvaru("Id karty smí mít jen velká písmena, číslice a podtržítko.")
    if not isinstance(telo, dict):
        raise ChybaTvaru("Tělo musí být objekt JSON.")
    if telo.get("karta", karta) != karta:
        raise ChybaTvaru("Karta v těle nesouhlasí s adresou.")
    verze = telo.get("verze", VERZE)
    if isinstance(verze, bool) or not isinstance(verze, int) or verze < 1:
        raise ChybaTvaru("verze musí být celé číslo od 1.")
    zmeneno = telo.get("zmeneno", ted)
    if isinstance(zmeneno, bool) or not isinstance(zmeneno, int) or zmeneno < 0:
        raise ChybaTvaru("zmeneno musí být nezáporné celé číslo (milisekundy).")
    zdroj = telo.get("zdroj")
    if zdroj not in ZDROJE:
        raise ChybaTvaru("zdroj smí být jen „web“, „appka“ nebo „asistent“.")
    zarizeni = telo.get("zarizeni", "")
    if not isinstance(zarizeni, str) or (zarizeni and not _ZARIZENI.match(zarizeni)):
        raise ChybaTvaru("zarizeni smí mít jen písmena bez diakritiky, číslice a _.:- (nejvýš %d znaků)." % MAX_ZARIZENI)
    popis = telo.get("popis", "")
    if not isinstance(popis, str):
        raise ChybaTvaru("popis musí být text.")
    pole = telo.get("pole")
    if not isinstance(pole, dict):
        raise ChybaTvaru("pole musí být objekt.")
    vysledek = {
        "karta": karta, "verze": verze, "zmeneno": min(zmeneno, ted) or ted, "zdroj": zdroj,
        "zarizeni": zarizeni, "popis": " ".join(popis.split())[:MAX_POPIS], "pole": pole,
    }
    if len(json.dumps(vysledek, ensure_ascii=False).encode("utf-8")) > MAX_BAJTU:
        raise PrilisVelky("Koncept je větší než %d kB." % (MAX_BAJTU // 1024))
    return vysledek


def shrnuti(k):
    return {"karta": k["karta"], "zmeneno": k["zmeneno"], "zdroj": k["zdroj"], "zarizeni": k.get("zarizeni", ""),
            "popis": k.get("popis", "")}


class Uloziste:

    def __init__(self, slozka):
        self.slozka = slozka
        self._zamek = threading.Lock()

    def _cesta(self, karta):
        return os.path.join(self.slozka, karta + ".json")

    def _cti(self, karta):
        try:
            with open(self._cesta(karta), encoding="utf-8") as f:
                data = json.load(f)
            k = over(data, karta, ted=1 << 62)
            k["zmeneno"] = data.get("zmeneno", 0)
            return k
        except (OSError, ValueError):
            return None

    def cti(self, karta):
        if not platne_id(karta):
            raise ChybaTvaru("Id karty smí mít jen velká písmena, číslice a podtržítko.")
        with self._zamek:
            return self._cti(karta)

    def seznam(self):
        with self._zamek:
            try:
                jmena = os.listdir(self.slozka)
            except OSError:
                return []
            vse = []
            for j in jmena:
                if not j.endswith(".json") or not platne_id(j[:-5]):
                    continue
                k = self._cti(j[:-5])
                if k:
                    vse.append(shrnuti(k))
        vse.sort(key=lambda k: k["zmeneno"], reverse=True)
        return vse

    def zapis(self, karta, telo, ted=None):
        nove = over(telo, karta, ted)
        with self._zamek:
            stare = self._cti(karta)
            if stare is not None and nove["zmeneno"] <= stare["zmeneno"]:
                return stare, False
            if stare is None:
                try:
                    pocet = sum(1 for j in os.listdir(self.slozka) if j.endswith(".json"))
                except OSError:
                    pocet = 0
                if pocet >= MAX_KARET:
                    raise ChybaTvaru("Rozpracovaných karet je moc (nejvýš %d)." % MAX_KARET)
            os.makedirs(self.slozka, exist_ok=True)
            cesta = self._cesta(karta)
            docasny = cesta + ".tmp"
            with open(docasny, "w", encoding="utf-8", newline="\n") as f:
                json.dump(nove, f, ensure_ascii=False)
            os.replace(docasny, cesta)
            return nove, True


def cesta_slozky(cfg, config_cesta, zalozni_slozka):
    vlastni = cfg.get("koncepty")
    if isinstance(vlastni, str) and vlastni.strip():
        return os.path.abspath(os.path.expanduser(vlastni.strip()))
    slozka = os.path.dirname(os.path.abspath(config_cesta)) if config_cesta else zalozni_slozka
    return os.path.join(slozka, SLOZKA)
