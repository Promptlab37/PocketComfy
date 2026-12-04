import argparse
import asyncio
import json
import sys
import time

import aiohttp


async def over(zaklad, cekat):
    chyby = 0
    t0 = time.time()
    async with aiohttp.ClientSession(timeout=aiohttp.ClientTimeout(total=30)) as s:
        stav = None
        while time.time() - t0 < cekat:
            try:
                async with s.get(zaklad + "/status") as r:
                    stav = await r.json()
                sl = stav.get("sluzby", {})
                mrtve = [n for n, v in sl.items() if v.get("chteno") and not v.get("bezi")]
                if mrtve:
                    print(f"CHYBA podproces skončil: {', '.join(mrtve)} — {[sl[n].get('posledni_chyba') for n in mrtve]}")
                    return 1
                if stav.get("comfyZije") and stav.get("jadroZije"):
                    break
                print(f"  čekám ({int(time.time() - t0)} s): ComfyUI {'živé' if stav.get('comfyZije') else 'startuje'}, "
                      f"jádro {'živé' if stav.get('jadroZije') else 'startuje'}")
            except (aiohttp.ClientError, asyncio.TimeoutError, ValueError) as e:
                print(f"  čekám ({int(time.time() - t0)} s): server neodpovídá ({e.__class__.__name__})")
            await asyncio.sleep(5)
        if not stav or not (stav.get("comfyZije") and stav.get("jadroZije")):
            print(f"CHYBA do {cekat} s nenaběhlo: {json.dumps(stav, ensure_ascii=False)[:400]}")
            return 1
        print(f"OK /status: server {stav.get('server')} {stav.get('verze_serveru')}, jádro {stav.get('verze')}, "
              f"ComfyUI PID {stav['sluzby'].get('comfyui', {}).get('pid')} ({int(time.time() - t0)} s), "
              f"jádro PID {stav['sluzby'].get('core', {}).get('pid')}")

        async def get(cesta, co, kontrola):
            nonlocal chyby
            try:
                async with s.get(zaklad + cesta) as r:
                    telo = await r.read()
                    if r.status == 200 and kontrola(r, telo):
                        print(f"OK {cesta}: {co(r, telo)}")
                    else:
                        chyby += 1
                        print(f"CHYBA {cesta}: {r.status} {telo[:200]!r}")
            except Exception as e:
                chyby += 1
                print(f"CHYBA {cesta}: {e}")

        await get("/core/status", lambda r, t: f"verze {json.loads(t).get('verze')}, šablon {len(json.loads(t).get('sablony', []))}, comfyZije {json.loads(t).get('comfyZije')}",
                  lambda r, t: json.loads(t).get("server") is not None)
        await get("/comfy/system_stats", lambda r, t: f"ComfyUI {json.loads(t)['system'].get('comfyui_version')}, python {json.loads(t)['system'].get('python_version', '')[:6]}",
                  lambda r, t: "system" in json.loads(t))
        await get("/", lambda r, t: f"HTML {len(t)} B, {r.headers.get('Content-Type')}",
                  lambda r, t: b"<div id=\"koren\">" in t and "text/html" in (r.headers.get("Content-Type") or ""))
        await get("/karty", lambda r, t: "SPA fallback vrací index.html", lambda r, t: b"<div id=\"koren\">" in t)
        await get("/comfy/object_info/CheckpointLoaderSimple", lambda r, t: f"{len(t)} B JSON", lambda r, t: b"CheckpointLoaderSimple" in t)
        try:
            ws_url = zaklad.replace("http://", "ws://") + "/comfy/ws?clientId=over-server"
            async with s.ws_connect(ws_url, timeout=20) as ws:
                prvni = await ws.receive(timeout=20)
                typ = prvni.type.name
                data = prvni.data if prvni.type == aiohttp.WSMsgType.TEXT else ""
                if prvni.type == aiohttp.WSMsgType.TEXT and "status" in data:
                    print(f"OK /comfy/ws: 101 Switching Protocols, první zpráva {typ}: {data[:80]}")
                else:
                    chyby += 1
                    print(f"CHYBA /comfy/ws: připojeno, ale první zpráva {typ}: {str(prvni.data)[:120]}")
                await ws.close()
        except Exception as e:
            chyby += 1
            print(f"CHYBA /comfy/ws: {e}")
        async with s.get(zaklad + "/sluzby/comfyui/log?radky=5") as r:
            d = await r.json()
            print(f"OK /sluzby/comfyui/log: {len(d.get('radky', []))} řádků z {d.get('soubor')}")
        if stav.get("modely", {}).get("zapnuto"):
            await get("/modely", lambda r, t: f"{len(json.loads(t)['karty'])} karet, {len(json.loads(t)['modely'])} souborů, služeb {len(json.loads(t).get('sluzby', {}))}, volno {(json.loads(t).get('volno') or 0) / 1e9:.0f} GB",
                      lambda r, t: len(json.loads(t).get("karty", [])) >= 20)
        else:
            print("  (stahovač modelů vypnutý — config bez models_dir nebo manifest/modely.json)")
        if "higgs" in stav.get("sluzby", {}):
            for _ in range(12):
                async with s.get(zaklad + "/status") as r:
                    if (await r.json())["sluzby"]["higgs"].get("zije"):
                        break
                await asyncio.sleep(5)
            await get("/higgs/status", lambda r, t: f"launcher Higgs: {json.loads(t).get('higgs')}, voices_api {json.loads(t).get('voices_api')}",
                      lambda r, t: "higgs" in json.loads(t))
            await get("/higgs/voices", lambda r, t: f"{len(json.loads(t).get('voices', []))} hlasů", lambda r, t: "voices" in json.loads(t))
        else:
            print("  (služba higgs není v configu — higgs.spoustet)")
    print("VÝSLEDEK:", "vše prošlo" if not chyby else f"{chyby} chyb")
    return 1 if chyby else 0


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("zaklad")
    ap.add_argument("--cekat", type=int, default=600)
    a = ap.parse_args()
    sys.exit(asyncio.run(over(a.zaklad.rstrip("/"), a.cekat)))
