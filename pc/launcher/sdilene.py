import json
import os
import re
import threading
import time

SOUBOR = "sdilene_nastaveni.json"
MAX_KARET = 100
MAX_VOLEB = 200
_ID = re.compile("^[A-Z0-9_]{1,64}$")
_VOLBA = re.compile("^[A-Z0-9_]+\\.[A-Za-z0-9_]+$")
MAX_OBLIBENYCH = 200
MAX_NAZEV = 60
MAX_TEXT = 4000
_ID_OBLIBENEHO = re.compile("^[^\\s\\x00-\\x1f\\x7f]{1,64}$")
_KLICE_OBLIBENEHO = frozenset({"id", "nazev", "text"})
_KLICE = frozenset({"skryte_karty", "skryte_volby", "zmeneno", "zdroj", "oblibena"})
UZIVATEL = "uzivatel"
VYCHOZI = "vychozi"
ZDROJE = (UZIVATEL, VYCHOZI)
PRAZDNE = {"skryte_karty": [], "skryte_volby": [], "zmeneno": 0, "zdroj": VYCHOZI, "oblibena": []}


class ChybaTvaru(ValueError):
    pass


def ted_ms():
    return int(time.time() * 1000)


def over_oblibena(seznam):
    if not isinstance(seznam, list):
        raise ChybaTvaru("oblibena musí být pole.")
    if len(seznam) > MAX_OBLIBENYCH:
        raise ChybaTvaru("oblibena smí mít nejvýš %d položek." % MAX_OBLIBENYCH)
    vysledek, videna = [], set()
    for o in seznam:
        if not isinstance(o, dict) or set(o) != _KLICE_OBLIBENEHO:
            raise ChybaTvaru("Oblíbené zadání musí mít právě klíče id, nazev a text.")
        ident, nazev, text = o["id"], o["nazev"], o["text"]
        if not isinstance(ident, str) or not _ID_OBLIBENEHO.match(ident):
            raise ChybaTvaru("Id oblíbeného zadání smí mít nejvýš 64 znaků bez mezer.")
        if ident in videna:
            raise ChybaTvaru("Id oblíbeného zadání se nesmí opakovat.")
        if not isinstance(nazev, str) or len(nazev) > MAX_NAZEV:
            raise ChybaTvaru("Název oblíbeného zadání smí mít nejvýš %d znaků." % MAX_NAZEV)
        if not isinstance(text, str) or not text.strip() or len(text) > MAX_TEXT:
            raise ChybaTvaru("Text oblíbeného zadání musí mít 1 až %d znaků." % MAX_TEXT)
        videna.add(ident)
        vysledek.append({"id": ident, "nazev": nazev, "text": text})
    return vysledek


def over(telo, ted=None):
    ted = ted_ms() if ted is None else ted
    if not isinstance(telo, dict):
        raise ChybaTvaru("Tělo musí být objekt JSON.")
    cizi = sorted(set(telo) - _KLICE)
    if cizi:
        raise ChybaTvaru("Neznámý klíč: " + ", ".join(str(k)[:40] for k in cizi[:5]))
    if "oblibena" in telo and "skryte_karty" not in telo and "skryte_volby" not in telo:
        return {"oblibena": over_oblibena(telo["oblibena"])}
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
    stav = {"skryte_karty": sorted(set(karty)), "zmeneno": min(zmeneno, ted) or ted, "zdroj": zdroj}
    if "skryte_volby" in telo:
        volby = telo["skryte_volby"]
        if not isinstance(volby, list):
            raise ChybaTvaru("skryte_volby musí být pole.")
        if len(volby) > MAX_VOLEB:
            raise ChybaTvaru("skryte_volby smí mít nejvýš %d položek." % MAX_VOLEB)
        for v in volby:
            if not isinstance(v, str) or not _VOLBA.match(v):
                raise ChybaTvaru("Volba karty musí mít tvar KARTA.VOLBA.")
        stav["skryte_volby"] = sorted(set(volby))
    if "oblibena" in telo:
        stav["oblibena"] = over_oblibena(telo["oblibena"])
    return stav


class Uloziste:

    def __init__(self, cesta):
        self.cesta = cesta
        self._zamek = threading.Lock()

    def _cti(self):
        try:
            with open(self.cesta, encoding="utf-8") as f:
                data = json.load(f)
            stav = dict(PRAZDNE, **over(data, ted=1 << 62))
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
            oblibena = nove.pop("oblibena", stare["oblibena"])
            stav = self._vyber_karet(stare, nove) if nove else stare
            if stav is stare and oblibena == stare["oblibena"]:
                return stare, False
            stav = dict(stav, oblibena=oblibena)
            os.makedirs(os.path.dirname(self.cesta) or ".", exist_ok=True)
            docasny = self.cesta + ".tmp"
            with open(docasny, "w", encoding="utf-8", newline="\n") as f:
                json.dump(stav, f, ensure_ascii=False)
            os.replace(docasny, self.cesta)
            return stav, True

    @staticmethod
    def _vyber_karet(stare, nove):
        nove.setdefault("skryte_volby", stare["skryte_volby"])
        stejne = nove["skryte_karty"] == stare["skryte_karty"] and nove["skryte_volby"] == stare["skryte_volby"]
        povyseni = stejne and stare["zdroj"] == VYCHOZI and nove["zdroj"] == UZIVATEL
        if (stejne and not povyseni) or nove["zmeneno"] <= stare["zmeneno"]:
            return stare
        if nove["zdroj"] == VYCHOZI and stare["zdroj"] == UZIVATEL and stare["zmeneno"] > 0:
            return stare
        return nove


def cesta_souboru(cfg, config_cesta, zalozni_slozka):
    vlastni = cfg.get("sdilene_nastaveni")
    if isinstance(vlastni, str) and vlastni.strip():
        return os.path.abspath(os.path.expanduser(vlastni.strip()))
    slozka = os.path.dirname(os.path.abspath(config_cesta)) if config_cesta else zalozni_slozka
    return os.path.join(slozka, SOUBOR)
