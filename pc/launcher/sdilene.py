import json
import os
import re
import threading
import time

SOUBOR = "sdilene_nastaveni.json"
MAX_KARET = 100
_ID = re.compile("^[A-Z0-9_]{1,64}$")
_KLICE = frozenset({"skryte_karty", "zmeneno", "zdroj"})
UZIVATEL = "uzivatel"
VYCHOZI = "vychozi"
ZDROJE = (UZIVATEL, VYCHOZI)
PRAZDNE = {"skryte_karty": [], "zmeneno": 0, "zdroj": VYCHOZI}


class ChybaTvaru(ValueError):
    pass


def ted_ms():
    return int(time.time() * 1000)


def over(telo, ted=None):
    ted = ted_ms() if ted is None else ted
    if not isinstance(telo, dict):
        raise ChybaTvaru("Tělo musí být objekt JSON.")
    cizi = sorted(set(telo) - _KLICE)
    if cizi:
        raise ChybaTvaru("Neznámý klíč: " + ", ".join(str(k)[:40] for k in cizi[:5]))
    karty = telo.get("skryte_karty")
    if not isinstance(karty, list):
        raise ChybaTvaru("skryte_karty musí být pole.")
    if len(karty) > MAX_KARET:
        raise ChybaTvaru("skryte_karty smí mít nejvýš %d položek." % MAX_KARET)
    for k in karty:
        if not isinstance(k, str) or not _ID.match(k):
            raise ChybaTvaru("Id karty smí mít jen velká písmena, číslice a podtržítko.")
    zmeneno = telo.get("zmeneno", ted)
    if isinstance(zmeneno, bool) or not isinstance(zmeneno, int) or zmeneno < 0:
        raise ChybaTvaru("zmeneno musí být nezáporné celé číslo (milisekundy).")
    zdroj = telo.get("zdroj", VYCHOZI)
    if zdroj not in ZDROJE:
        raise ChybaTvaru("zdroj smí být jen „uzivatel“ nebo „vychozi“.")
    return {"skryte_karty": sorted(set(karty)), "zmeneno": min(zmeneno, ted) or ted, "zdroj": zdroj}


class Uloziste:

    def __init__(self, cesta):
        self.cesta = cesta
        self._zamek = threading.Lock()

    def _cti(self):
        try:
            with open(self.cesta, encoding="utf-8") as f:
                data = json.load(f)
            stav = over(data, ted=1 << 62)
            stav["zmeneno"] = data.get("zmeneno", 0)
            return stav
        except (OSError, ValueError):
            return dict(PRAZDNE)

    def cti(self):
        with self._zamek:
            return self._cti()

    def zapis(self, telo, ted=None):
        nove = over(telo, ted)
        with self._zamek:
            stare = self._cti()
            stejne = nove["skryte_karty"] == stare["skryte_karty"]
            povyseni = stejne and stare["zdroj"] == VYCHOZI and nove["zdroj"] == UZIVATEL
            if (stejne and not povyseni) or nove["zmeneno"] <= stare["zmeneno"]:
                return stare, False
            if nove["zdroj"] == VYCHOZI and stare["zdroj"] == UZIVATEL and stare["zmeneno"] > 0:
                return stare, False
            os.makedirs(os.path.dirname(self.cesta) or ".", exist_ok=True)
            docasny = self.cesta + ".tmp"
            with open(docasny, "w", encoding="utf-8", newline="\n") as f:
                json.dump(nove, f, ensure_ascii=False)
            os.replace(docasny, self.cesta)
            return nove, True


def cesta_souboru(cfg, config_cesta, zalozni_slozka):
    vlastni = cfg.get("sdilene_nastaveni")
    if isinstance(vlastni, str) and vlastni.strip():
        return os.path.abspath(os.path.expanduser(vlastni.strip()))
    slozka = os.path.dirname(os.path.abspath(config_cesta)) if config_cesta else zalozni_slozka
    return os.path.join(slozka, SOUBOR)
