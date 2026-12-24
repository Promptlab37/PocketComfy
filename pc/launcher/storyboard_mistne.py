import os
import re
import threading
import time
import uuid

import llama_program
import mistni_pis
import storyboard_pokyny as P

LORA = "h3image/PromptLab_H3Image_Storyboard_v1.safetensors"
POCTY = (4, 6, 9)
MAX_TEXTU = 12000
MAX_VETY = 600
MAX_POSTAV = 6
TOKENU_SCENAR = 8000
TOKENU_PLAN = 8000
TOKENU_PREKLAD = 400
POLE_POLICKA = ("shot", "action", "staging", "gaze", "hands", "outfit", "props")
STROP_KROKU_S = 600
ULOHA_DRZET_S = 1800
ULOHA_PO_VYZVEDNUTI_S = 180
MAX_ULOH = 24

_ulohy = {}
_ulohy_zamek = threading.Lock()


def _log(text):
    mistni_pis.LOG("storyboard místně: " + text)


def lora(cfg):
    n = (cfg or {}).get("mistni_pisar")
    vlastni = str(n.get("lora_storyboard") or "") if isinstance(n, dict) else ""
    if vlastni:
        return vlastni if os.path.isfile(vlastni) else ""
    koreny = list(llama_program.slozky_modelu(cfg))
    comfy = (cfg or {}).get("comfyui_dir")
    if isinstance(comfy, str) and comfy.strip():
        koreny.append(os.path.join(comfy, "models"))
    for k in koreny:
        p = os.path.join(k, "loras", *LORA.split("/"))
        if os.path.isfile(p):
            return p
    return ""


def stav(cfg):
    model, duvod = mistni_pis.dostupnost(cfg)
    ma_loru = bool(lora(cfg))
    if model and not ma_loru:
        duvod = "Na počítači chybí LoRA pro kreslení storyboardu (loras/" + LORA + ")."
    return {"ok": True, "api": 2, "k_dispozici": bool(model and ma_loru), "duvod": duvod if not (model and ma_loru) else "",
            "model": bool(model), "adapter": bool(mistni_pis.adapter(cfg)), "lora": ma_loru, "max_textu": MAX_TEXTU,
            "pokyny": P.sada(cfg, _log).jmeno}


def _text(x, strop):
    return x.strip()[:strop] if isinstance(x, str) else ""


def _chyba(text, **dalsi):
    return dict({"ok": False, "chyba": text}, **dalsi)


MOC_POSTAV = f"Postav může být nejvýš {MAX_POSTAV}. Některou uber, nebo ji nech jen v příběhu bez vlastní fotky."


def _lide(seznam):
    if not isinstance(seznam, list):
        return None
    lide, jmena = [], set()
    for x in seznam[:MAX_POSTAV]:
        if not isinstance(x, dict):
            return None
        jmeno = _text(x.get("name"), 80)
        if not jmeno or jmeno in jmena:
            continue
        jmena.add(jmeno)
        lide.append({"name": jmeno, "look": _text(x.get("look"), 600), "outfit_start": _text(x.get("outfit_start"), 600)})
    return lide


def _kw(uloha):
    kw = {"konec": time.time() + STROP_KROKU_S}
    if uloha is not None:
        kw["zruseno"] = uloha["zruseno"]
        kw["pri_startu"] = lambda: uloha.update(stav="bezi")
    return kw


LIDSKY_KONTROLA = {
    "scenar": "Scénář se nepodařilo napsat souvisle. Zkus to znovu, nebo zadání zjednoduš.",
    "plan": "Plán políček se nepodařilo napsat celý. Zkus to znovu.",
    "preklad": "Větu opravy se nepodařilo přeložit. Zkus ji napsat jinak.",
}


def _lidsky(v, krok):
    duvod = v.get("duvod")
    if duvod == "zruseno":
        return _chyba("Zrušeno.", zruseno=True)
    if duvod == "cas":
        return _chyba(f"Počítači to trvá moc dlouho (přes {STROP_KROKU_S // 60} minut), krok jsem ukončila. Zkus to znovu, případně s kratším zadáním.")
    if duvod == "kontrola":
        if "postav" in str(v.get("vyhrada") or ""):
            return _chyba(f"Příběh má víc než {MAX_POSTAV} postav a tolik se jich na list nevejde. Zjednoduš zadání.")
        return _chyba(LIDSKY_KONTROLA[krok])
    if duvod == "model":
        return _chyba("Místní model na počítači neodpověděl správně. Zkus to znovu; důvod je v logu serveru na počítači.")
    text = str(v.get("chyba") or "místní model neodpověděl")
    return _chyba(text[:1].upper() + text[1:] + ("" if text.endswith(".") else "."))


def _kontrola_scenare(n, podklady_planu=None):
    podklady_planu = podklady_planu or P.podklady_planu
    moc_postav = [0]

    def kontrola(d):
        if not isinstance(d, dict) or not isinstance(d.get("panels"), list) or not isinstance(d.get("people"), list):
            return "scénář nemá postavy a políčka"
        radky = [x for x in d["panels"] if isinstance(x, str) and x.strip()]
        if len(radky) != n or len(d["panels"]) != n:
            return f"scénář má {len(radky)} políček místo {n}"
        if len(d["people"]) > MAX_POSTAV:
            moc_postav[0] += 1
            text = f"scénář má {len(d['people'])} postav, nejvýš jich smí být {MAX_POSTAV}"
            return mistni_pis.KonecnaVyhrada(text) if moc_postav[0] >= 2 else text
        if not _lide(d["people"]) and d["people"]:
            return "postavy scénáře nejdou přečíst"
        try:
            podklady_planu(d, n)
        except (ValueError, KeyError, TypeError, AttributeError, IndexError) as e:
            return f"scénář neprošel kontrolou návaznosti ({e})"
        return None
    return kontrola


def _s_diakritikou(text):
    return any(ord(z) > 127 and z.isalpha() for z in text)


ANGLICKA = frozenset("the and is are with his her their of at into from while she he they stands holds looks".split())


def _anglicky(radek):
    if _s_diakritikou(radek):
        return False
    slova = re.findall(r"[a-z]+", radek.lower())
    return "the" in slova or sum(1 for s in slova if s in ANGLICKA) >= 2


def neni_cesky(radky, zadani):
    if not _s_diakritikou(zadani):
        return False
    return any(_anglicky(x) for x in radky) or not any(_s_diakritikou(x) for x in radky)


def _dodatek(lide, radky, layout, objects, podklady_planu=None):
    podklady_planu = podklady_planu or P.podklady_planu
    return _dodatek_z(lide, radky, layout, objects, podklady_planu)


def _dodatek_z(lide, radky, layout, objects, podklady_planu):
    if not isinstance(layout, list) or not layout:
        _log("plán se píše bez podkladů scénáře (rozmístění appka neposlala)")
        return ""
    try:
        if isinstance(objects, list):
            return podklady_planu({"people": lide, "layout": layout, "panels": radky, "objects": objects}, len(radky))
        _log("plán se píše jen s rozmístěním, bez předmětů po políčkách (řádky se od scénáře změnily)")
        return podklady_planu({"people": lide, "layout": layout, "panels": radky, "objects": []}, len(radky)).split("\nVISIBLE OBJECTS BY PANEL:")[0]
    except (ValueError, KeyError, TypeError, AttributeError, IndexError) as e:
        _log(f"plán se píše bez podkladů scénáře, nejdou použít ({e.__class__.__name__}: {e})")
        return ""


def scenar(telo, cfg, comfy_url, uloha=None):
    telo = telo if isinstance(telo, dict) else {}
    syrovy = telo.get("text").strip() if isinstance(telo.get("text"), str) else ""
    n = telo.get("policek")
    if not syrovy:
        return _chyba("Chybí zadání storyboardu.")
    if len(syrovy) > MAX_TEXTU:
        return _chyba(f"Zadání je moc dlouhé ({len(syrovy)} znaků). Nejvýš jich smí být {MAX_TEXTU}, zkrať ho prosím.")
    text = syrovy
    if type(n) is not int or n not in POCTY:
        return _chyba("Počet políček musí být 4, 6 nebo 9.")
    jmena = []
    for j in (telo.get("jmena") if isinstance(telo.get("jmena"), list) else []):
        j = _text(j, 80)
        if j and j not in jmena:
            jmena.append(j)
    if len(jmena) > MAX_POSTAV:
        return _chyba(MOC_POSTAV)
    s = 0.0
    kw = _kw(uloha)
    S = P.sada(cfg, _log)
    for cesky in (False, True):
        v = mistni_pis.json_dotaz(S.SCENAR, P.zprava_scenare(text, n, jmena, cesky), S.schema_scenare(n), cfg, comfy_url,
                                  adapter=False, max_tokenu=TOKENU_SCENAR, kontrola=_kontrola_scenare(n, S.podklady_planu),
                                  nacti_adapter=True, **kw)
        if not v.get("ok"):
            return _lidsky(v, "scenar")
        d = v["data"]
        s += v["s"]
        radky = [x.strip() for x in d["panels"]]
        if not neni_cesky(radky, text):
            return {"ok": True, "people": _lide(d["people"]) or [], "panels": radky,
                    "layout": d.get("layout") or [], "objects": d.get("objects") or [], "s": round(s, 1)}
        _log("scénář má anglické řádky políček" + (", ani druhý pokus nepomohl" if cesky else ", píšu ho znovu s dovětkem"))
    return _chyba("Místní model napsal políčka anglicky i na druhý pokus. Zkus to znovu.")


def _kontrola_planu(n):
    def kontrola(d):
        if not isinstance(d, dict) or not isinstance(d.get("panels"), list) or not isinstance(d.get("place"), str):
            return "plán nemá místo a políčka"
        if len(d["panels"]) != n:
            return f"plán má {len(d['panels'])} políček místo {n}"
        for x in d["panels"]:
            if not isinstance(x, dict) or not isinstance(x.get("visible"), list) or any(not isinstance(x.get(k), str) for k in POLE_POLICKA):
                return "políčko plánu není úplné"
        return None
    return kontrola


def sloz_plan(lide, radky, odpoved):
    znaky = {x.get("name"): x.get("marks") for x in (odpoved.get("cast") or []) if isinstance(x, dict)}
    jmena = [x["name"] for x in lide]

    def viditelni(x):
        return list(dict.fromkeys(v.strip() for v in x["visible"] if isinstance(v, str) and v.strip()))

    return {"place": odpoved["place"],
            "people": [dict(x, marks=znaky.get(x["name"]) if isinstance(znaky.get(x["name"]), str) else "") for x in lide],
            "scenar": list(radky),
            "panels": [dict({k: x[k] for k in POLE_POLICKA}, number=k,
                            visible=[q for q in viditelni(x) if q in jmena], cizi=[q for q in viditelni(x) if q not in jmena])
                       for k, x in enumerate(odpoved["panels"], 1)]}


def plan(telo, cfg, comfy_url, uloha=None):
    telo = telo if isinstance(telo, dict) else {}
    if isinstance(telo.get("people"), list) and len(telo["people"]) > MAX_POSTAV:
        return _chyba(MOC_POSTAV)
    lide = _lide(telo.get("people"))
    radky = telo.get("panels")
    if lide is None or not isinstance(radky, list) or any(not isinstance(x, str) or not x.strip() for x in radky):
        return _chyba("Scénář storyboardu není úplný.")
    radky = [x.strip()[:1000] for x in radky]
    n = len(radky)
    if n not in POCTY:
        return _chyba("Počet políček musí být 4, 6 nebo 9.")
    S = P.sada(cfg, _log)
    dodatek = _dodatek(lide, radky, telo.get("layout"), telo.get("objects"), S.podklady_planu)
    v = mistni_pis.json_dotaz(S.POKYN_PLANU, P.zprava_planu(lide, radky, dodatek), P.schema_planu(n), cfg, comfy_url,
                              adapter=bool(mistni_pis.adapter(cfg)), max_tokenu=TOKENU_PLAN, kontrola=_kontrola_planu(n), **_kw(uloha))
    if not v.get("ok"):
        return _lidsky(v, "plan")
    return dict(sloz_plan(lide, radky, v["data"]), ok=True, s=v["s"])


def _kontrola_prekladu(d):
    if not isinstance(d, dict) or not isinstance(d.get("instruction"), str) or not d["instruction"].strip():
        return "překlad je prázdný"
    return None


def preklad(telo, cfg, comfy_url, uloha=None):
    veta = _text(telo.get("veta") if isinstance(telo, dict) else None, MAX_VETY)
    if not veta:
        return _chyba("Napiš, co se má v políčku změnit.")
    v = mistni_pis.json_dotaz(P.PREKLAD, P.zprava_prekladu(veta), P.SCHEMA_PREKLADU, cfg, comfy_url,
                              adapter=False, max_tokenu=TOKENU_PREKLAD, kontrola=_kontrola_prekladu, **_kw(uloha))
    if not v.get("ok"):
        return _lidsky(v, "preklad")
    return {"ok": True, "text": " ".join(v["data"]["instruction"].split()), "s": v["s"]}


KROKY = {"scenar": scenar, "plan": plan, "preklad": preklad}
NEZNAMA_ULOHA = ("Rozdělaný krok už na počítači není (server na počítači se mezitím restartoval, nebo výsledek vypršel). "
                 "Spusť ho znovu.")


def _uklid_uloh(ted=None):
    ted = time.time() if ted is None else ted
    for uid, u in list(_ulohy.items()):
        if u["stav"] != "hotovo":
            continue
        if (u["vyzvednuto"] is not None and ted - u["vyzvednuto"] > ULOHA_PO_VYZVEDNUTI_S) or ted - u["konec"] > ULOHA_DRZET_S:
            del _ulohy[uid]


def zaloz(telo, cfg, comfy_url):
    krok = telo.get("krok") if isinstance(telo, dict) else None
    if krok not in KROKY:
        return _chyba("Neznámý krok storyboardu.")
    udalost = threading.Event()
    u = {"id": uuid.uuid4().hex, "krok": krok, "stav": "ceka", "vysledek": None, "od": time.time(), "konec": None,
         "vyzvednuto": None, "zrus": udalost, "zruseno": udalost.is_set}
    with _ulohy_zamek:
        _uklid_uloh()
        if len(_ulohy) >= MAX_ULOH:
            return _chyba("Na počítači čeká moc rozdělaných kroků storyboardu. Zkus to za chvíli.")
        _ulohy[u["id"]] = u
    threading.Thread(target=_bez, args=(u, telo, cfg, comfy_url), daemon=True, name="storyboard-" + krok).start()
    return {"ok": True, "id": u["id"]}


def _bez(u, telo, cfg, comfy_url):
    try:
        v = KROKY[u["krok"]](telo, cfg, comfy_url, uloha=u)
    except Exception as e:
        _log(f"krok {u['krok']} spadl: {e!r}")
        v = _chyba("Na počítači se krok nepovedl. Důvod je v logu serveru na počítači.")
    if u["zrus"].is_set():
        v = _chyba("Zrušeno.", zruseno=True)
    u.update(vysledek=v, konec=time.time(), stav="hotovo")
    _log(f"krok {u['krok']} hotový za {u['konec'] - u['od']:.0f} s" + ("" if v.get("ok") else f": {v.get('chyba')}"))


def uloha(uid):
    with _ulohy_zamek:
        _uklid_uloh()
        u = _ulohy.get(uid)
        if u is None:
            return _chyba(NEZNAMA_ULOHA, neznama=True)
        if u["stav"] == "hotovo":
            if u["vyzvednuto"] is None:
                u["vyzvednuto"] = time.time()
            return {"ok": True, "stav": "hotovo", "vysledek": u["vysledek"]}
        return {"ok": True, "stav": u["stav"], "s": round(time.time() - u["od"])}


def zrus(uid):
    with _ulohy_zamek:
        u = _ulohy.get(uid)
    if u is None or u["stav"] == "hotovo":
        return {"ok": True, "zruseno": False}
    u["zrus"].set()
    mistni_pis.prerus(u["zruseno"])
    return {"ok": True, "zruseno": True}


def uvolni():
    return {"ok": True, "uvolneno": bool(mistni_pis.uvolni())}
