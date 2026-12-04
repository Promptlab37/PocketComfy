import argparse, hashlib, json, os, sys, time, urllib.error, urllib.request

sys.stdout.reconfigure(encoding="utf-8", errors="replace")
HF = "https://huggingface.co"
BLOK = 4 * 1024 * 1024


def url_zdroje(z):
    if z.get("typ") == "hf":
        return f"{HF}/{z['repo']}/resolve/{z.get('rev') or 'main'}/{z['cesta']}"
    return z.get("url", "")


def hlavicky(url):
    h = {"User-Agent": "pocketcomfy-instalator"}
    t = os.environ.get("HF_TOKEN", "").strip()
    if t and url.startswith(HF):
        h["Authorization"] = "Bearer " + t
    return h


def head(url):
    req = urllib.request.Request(url, method="HEAD", headers=hlavicky(url))
    try:
        r = urllib.request.urlopen(req, timeout=60)
        v = r.headers.get("X-Linked-Size") or r.headers.get("Content-Length")
        return r.status, int(v) if v else None
    except urllib.error.HTTPError as e:
        v = e.headers.get("X-Linked-Size") if e.headers else None
        return e.code, int(v) if v else None
    except Exception as e:
        return f"{type(e).__name__}", None


def gb(b):
    return f"{(b or 0) / 1e9:.2f} GB"


def sha_souboru(cesta):
    h = hashlib.sha256()
    with open(cesta, "rb") as f:
        while True:
            b = f.read(BLOK)
            if not b:
                return h.hexdigest()
            h.update(b)


def stahni(url, cil, velikost, sha):
    part = cil + ".part"
    for pokus in range(3):
        mam = os.path.getsize(part) if os.path.exists(part) else 0
        h = hlavicky(url)
        if mam:
            h["Range"] = f"bytes={mam}-"
        try:
            r = urllib.request.urlopen(urllib.request.Request(url, headers=h), timeout=60)
            if mam and r.status != 206:
                mam = 0
            with open(part, "ab" if mam else "wb") as f:
                t0, posl = time.time(), 0
                while True:
                    b = r.read(BLOK)
                    if not b:
                        break
                    f.write(b)
                    mam += len(b)
                    if time.time() - posl > 10:
                        posl = time.time()
                        rych = (mam / max(time.time() - t0, 1)) / 1e6
                        print(f"      {gb(mam)} / {gb(velikost)} ({rych:.0f} MB/s)", flush=True)
            break
        except Exception as e:
            print(f"      pokus {pokus + 1}: {type(e).__name__} {getattr(e, 'code', '')}", flush=True)
            time.sleep((5, 15, 45)[pokus])
    else:
        return "stahování selhalo (3 pokusy), rozdělaný soubor zůstává jako .part"
    if velikost and os.path.getsize(part) != velikost:
        return f"velikost {os.path.getsize(part)} nesedí s manifestem {velikost}"
    if sha and sha_souboru(part) != sha:
        os.remove(part)
        return "sha256 nesedí — soubor smazán"
    os.replace(part, cil)
    return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--manifest", required=True)
    ap.add_argument("--models-dir", required=True)
    ap.add_argument("--karty", required=True)
    ap.add_argument("--volitelne", action="store_true")
    ap.add_argument("--dalsi", action="append", default=[])
    ap.add_argument("--souhlas", action="store_true")
    ap.add_argument("--z", default="")
    ap.add_argument("--jen-overit", action="store_true")
    ap.add_argument("--nasucho", action="store_true")
    ap.add_argument("--bez-stahovani", action="store_true")
    a = ap.parse_args()
    man = json.load(open(a.manifest, encoding="utf-8"))
    karty = [] if a.karty in ("", "zadne") else (list(man["karty"]) if a.karty == "vse" else a.karty.split(","))
    nezname = [k for k in karty if k not in man["karty"]]
    if nezname:
        print("neznámé karty:", ", ".join(nezname))
        return 2
    soubory = {}
    for k in karty:
        for s in man["karty"][k]["soubory"]:
            if s["nutny"] or a.volitelne:
                soubory[s["soubor"]] = soubory.get(s["soubor"], False) or s["nutny"]
    lic = man.get("licence", {})
    print(f"Modely karet {', '.join(karty) or '(žádné)'}: {len(soubory)} souborů"
          f"{' (i volitelné)' if a.volitelne else ' (jen nutné)'} → {a.models_dir}"
          f"{' — JEN OVĚŘENÍ ODKAZŮ' if a.jen_overit else ''}{' — SUCHÝ BĚH' if a.nasucho else ''}", flush=True)
    chyby, preskoceno, hotovo, odkazy, bajty = [], [], 0, 0, 0
    index_z = None
    for jm in sorted(soubory):
        m = man["modely"][jm]
        rel = os.path.join(*m["slozka"].split("/"), jm)
        cil = os.path.join(a.models_dir, rel)
        vel, sha = m.get("velikost"), m.get("sha256")
        zdroj = (m.get("zdroje") or [None])[0]
        if not zdroj:
            preskoceno.append(f"{jm}: nemá veřejný zdroj")
            continue
        url = url_zdroje(zdroj)
        if a.jen_overit:
            kod, v = head(url)
            ok = kod == 200 and (not vel or not v or v == vel)
            stav = "OK" if ok else "CHYBA"
            if kod in (401, 403) and zdroj.get("gated"):
                stav, ok = "gated (potřeba přihlášení a souhlas na HF)", True
            print(f"  [{stav}] {kod} {gb(v)} {jm}", flush=True)
            if not ok:
                chyby.append(f"{jm}: HTTP {kod}, velikost {v} / manifest {vel}")
            continue
        uz = None
        for zaklad in [a.models_dir] + a.dalsi:
            c = os.path.join(zaklad, rel)
            if os.path.exists(c) and (not vel or os.path.getsize(c) == vel):
                uz = c
                break
        if uz:
            print(f"  [je] {jm}")
            continue
        nutny_souhlas = lic.get(m.get("licence"), {}).get("souhlas")
        if a.z:
            if index_z is None:
                index_z = {}
                for koren, _, fs in os.walk(a.z):
                    for f in fs:
                        index_z.setdefault(f, []).append(os.path.join(koren, f))
            kand = [os.path.join(a.z, rel)] + index_z.get(jm, [])
            zdroj_f = next((c for c in kand if os.path.isfile(c) and (not vel or os.path.getsize(c) == vel)), None)
            if zdroj_f:
                if a.nasucho:
                    print(f"  [plán] pevný odkaz {jm} ← {zdroj_f}")
                else:
                    os.makedirs(os.path.dirname(cil), exist_ok=True)
                    os.link(zdroj_f, cil)
                    print(f"  [odkaz] {jm}")
                odkazy += 1
                continue
        if a.bez_stahovani:
            preskoceno.append(f"{jm}: není v --z a stahování je vypnuté")
            continue
        if nutny_souhlas and not a.souhlas:
            preskoceno.append(f"{jm}: licence {lic.get(m['licence'], {}).get('nazev', m['licence'])} vyžaduje souhlas (--souhlas, nebo stránka Modely)")
            continue
        if a.nasucho:
            print(f"  [plán] stáhnout {gb(vel)} {jm}")
            bajty += vel or 0
            continue
        print(f"  [stahuji] {gb(vel)} {jm}", flush=True)
        os.makedirs(os.path.dirname(cil), exist_ok=True)
        e = stahni(url, cil, vel, sha)
        if e:
            chyby.append(f"{jm}: {e}")
            print(f"    CHYBA: {e}")
        else:
            hotovo += 1
            bajty += vel or 0
    print(f"Hotovo: staženo {hotovo} ({gb(bajty)}), pevných odkazů {odkazy}, přeskočeno {len(preskoceno)}, chyb {len(chyby)}")
    for p in preskoceno:
        print("  - přeskočeno:", p)
    for c in chyby:
        print("  ! chyba:", c)
    return 1 if chyby else 0


if __name__ == "__main__":
    sys.exit(main())
