
import glob
import hashlib
import json
import os
import re
import shutil
import subprocess
import tempfile
import time

import numpy as np
import torch
from PIL import Image

BALIK = os.path.dirname(os.path.abspath(__file__))
SKRIPT = os.path.join(BALIK, 'blender', 'previs_hloubka_v1.py')
SKRIPT_V2 = os.path.join(BALIK, 'blender', 'previs_hloubka_v2.py')
PRENOSNY_URL = 'https://download.blender.org/release/Blender5.2/blender-5.2.1-windows-x64.zip'
PRENOSNY_SHA256 = '0e631dad7d0cad6d5d18abdd2e2550f6c0213215334eda00ddbd3d22b96ecb2c'
PRENOSNY_SLOZKA = 'blender-5.2.1-windows-x64'
PRENOSNE_KORENY = [os.path.join(BALIK, 'blender_prenosny'),
                   os.path.join(os.path.dirname(BALIK), 'ComfyUI-PocketPostprodukce', 'blender_prenosny')]
MAX_SNIMKU = 24 * 20
LIMIT_S = 900


class PrevisChyba(RuntimeError):
    pass


def _log(msg):
    print(f'[PocketPrevis_v1] {msg}', flush=True)


def najdi_blender():
    env = os.environ.get('POCKET_BLENDER')
    if env and os.path.isfile(env):
        return env
    if os.name == 'nt':
        koren = os.path.join(os.environ.get('ProgramFiles', r'C:\Program Files'), 'Blender Foundation')
        kand = []
        if os.path.isdir(koren):
            for d in os.listdir(koren):
                exe = os.path.join(koren, d, 'blender.exe')
                m = re.search(r'(\d+)\.(\d+)', d)
                if os.path.isfile(exe) and m and (int(m.group(1)), int(m.group(2))) >= (5, 0):
                    kand.append(((int(m.group(1)), int(m.group(2))), exe))
        if kand:
            return max(kand)[1]
    exe = shutil.which('blender')
    if exe:
        return exe
    for k in PRENOSNE_KORENY:
        p = os.path.join(k, PRENOSNY_SLOZKA, 'blender.exe')
        if os.path.isfile(p):
            return p
    return None


def zajisti_blender():
    exe = najdi_blender()
    if exe or os.name != 'nt':
        return exe
    import urllib.request
    import zipfile
    cil = PRENOSNE_KORENY[0]
    os.makedirs(cil, exist_ok=True)
    zip_cesta = os.path.join(cil, PRENOSNY_SLOZKA + '.zip')
    castecny = zip_cesta + '.part'
    _log('Blender na serveru chybí – stahuji přenosný Blender 5.2.1 (~350 MB, jednou)')
    poz = urllib.request.Request(PRENOSNY_URL, headers={'User-Agent': 'Mozilla/5.0 (ComfyUI-PocketPrevis)'})
    with urllib.request.urlopen(poz, timeout=60) as r, open(castecny, 'wb') as f:
        shutil.copyfileobj(r, f, 1 << 20)
    h = hashlib.sha256()
    with open(castecny, 'rb') as f:
        for blok in iter(lambda: f.read(1 << 20), b''):
            h.update(blok)
    if h.hexdigest() != PRENOSNY_SHA256:
        os.remove(castecny)
        raise PrevisChyba('Stažený Blender nemá správný kontrolní součet – zkus to znovu.')
    os.replace(castecny, zip_cesta)
    with zipfile.ZipFile(zip_cesta) as z:
        z.extractall(cil)
    os.remove(zip_cesta)
    return najdi_blender()


def _uvolni_grafiku():
    try:
        import comfy.model_management as mm
        mm.unload_all_models()
        mm.soft_empty_cache()
    except Exception:
        pass


def _preruseno():
    try:
        import comfy.model_management as mm
        return bool(mm.processing_interrupted())
    except Exception:
        return False


def zkontroluj_scenu(text):
    try:
        s = json.loads(text)
    except Exception as e:
        raise PrevisChyba(f'Scéna není platný JSON: {e}')
    for k in ('snimku', 'sirka', 'vyska'):
        if not isinstance(s.get(k), (int, float)):
            raise PrevisChyba(f'Scéně chybí „{k}“.')
    n = int(s['snimku'])
    if n < 5 or n > MAX_SNIMKU or (n - 5) % 17:
        raise PrevisChyba(f'Počet snímků {n} není na mřížce 17n+5 (5–{MAX_SNIMKU}).')
    if not (64 <= int(s['sirka']) <= 2048 and 64 <= int(s['vyska']) <= 2048):
        raise PrevisChyba('Rozměry scény mimo rozsah.')
    if not s.get('postavy') and not s.get('objekty'):
        raise PrevisChyba('Scéna je prázdná.')
    if int(s.get('verze', 1)) >= 2 and len(s.get('snimky') or []) != n:
        raise PrevisChyba('Scéna verze 2 nemá polohy pro všechny snímky.')
    return s


def vyrob_hloubku(text, pracovni=None, nahled=False):
    s = zkontroluj_scenu(text)
    blender = zajisti_blender()
    if not blender:
        raise PrevisChyba('Na serveru chybí Blender 5.x (nastav POCKET_BLENDER=cesta\\blender.exe).')
    if not nahled:

        _uvolni_grafiku()
    d = tempfile.mkdtemp(prefix='previs_', dir=pracovni)
    try:
        sc_json = os.path.join(d, 'scena.json')
        with open(sc_json, 'w', encoding='utf-8') as f:
            json.dump(s, f, ensure_ascii=False)
        out = os.path.join(d, 'snimky')
        t = time.time()
        skript = SKRIPT_V2 if int(s.get('verze', 1)) >= 2 else SKRIPT
        p = subprocess.Popen([blender, '-b', '--factory-startup', '-noaudio', '-P', skript, '--', sc_json, out] + (['nahled'] if nahled else []),
                             stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding='utf-8',
                             errors='replace')
        radky = []
        try:
            while True:
                if _preruseno() or time.time() - t > LIMIT_S:
                    p.kill()
                    raise PrevisChyba('Render scény přerušen.' if _preruseno() else 'Render scény trval příliš dlouho.')
                r = p.stdout.readline()
                if not r:
                    if p.poll() is not None:
                        break
                    continue
                radky.append(r.rstrip())
                if r.startswith('[previs]'):
                    _log(r.strip())
        finally:
            if p.poll() is None:
                p.kill()
        snimky = sorted(glob.glob(os.path.join(out, 'd_*.png')))
        cekam = 3 if nahled else int(s['snimku'])
        if p.returncode != 0 or len(snimky) < min(cekam, int(s['snimku'])) or (not nahled and len(snimky) != cekam):
            konec = '\n'.join(x for x in radky[-15:] if x)
            raise PrevisChyba(f'Blender nevyrobil všechny snímky ({len(snimky)}/{s["snimku"]}).\n{konec}')
        info = json.load(open(os.path.join(out, 'info.json'), encoding='utf-8'))
        pole = np.stack([np.asarray(Image.open(x).convert('RGB'), dtype=np.float32) / 255.0 for x in snimky])
        info['cas_celkem_s'] = round(time.time() - t, 1)
        info['uzel'] = 'PocketPrevis_v1'
        return torch.from_numpy(pole), info
    finally:
        shutil.rmtree(d, ignore_errors=True)


class PocketPrevis:
    @classmethod
    def INPUT_TYPES(cls):
        return {'required': {'scena': ('STRING', {'default': '', 'multiline': True})},
                'optional': {'nahled': ('BOOLEAN', {'default': False})}}

    RETURN_TYPES = ('IMAGE', 'STRING')
    RETURN_NAMES = ('hloubka', 'zprava')
    FUNCTION = 'previs'
    CATEGORY = 'video/PocketPrevis'

    def previs(self, scena, nahled=False):
        try:
            import folder_paths
            pracovni = folder_paths.get_temp_directory()
            os.makedirs(pracovni, exist_ok=True)
        except Exception:
            pracovni = None
        snimky, info = vyrob_hloubku(scena, pracovni, nahled=bool(nahled))
        _log(f"hotovo {info['cas_celkem_s']} s, near {info['near']} m, far {info['far']} m")
        return (snimky, json.dumps(info, ensure_ascii=False))


NODE_CLASS_MAPPINGS = {'PocketPrevis_v1': PocketPrevis}
NODE_DISPLAY_NAME_MAPPINGS = {'PocketPrevis_v1': 'Pocket Previs v1 (Blender → hloubka)'}


from .zvuk_v1 import NODE_CLASS_MAPPINGS as _ZVUK_UZLY, NODE_DISPLAY_NAME_MAPPINGS as _ZVUK_NAZVY
NODE_CLASS_MAPPINGS.update(_ZVUK_UZLY)
NODE_DISPLAY_NAME_MAPPINGS.update(_ZVUK_NAZVY)
