
import json
import os
import shutil
import subprocess
import tempfile

import numpy as np
from PIL import Image

_KANDIDATI_EXE = [
    os.environ.get('H3_TESSERACT_EXE', ''),
    r'C:\Program Files\Tesseract-OCR\tesseract.exe',
]
_KANDIDATI_DATA = [os.environ.get('H3_TESSDATA', '')]


def _najdi_exe():
    for p in _KANDIDATI_EXE:
        if p and os.path.isfile(p):
            return p
    p = shutil.which('tesseract')
    if p:
        return p
    raise RuntimeError('Tesseract nenalezen (nastav H3_TESSERACT_EXE).')


def _najdi_data(jazyk):
    for d in _KANDIDATI_DATA:
        if d and all(os.path.isfile(os.path.join(d, j + '.traineddata')) for j in jazyk.split('+')):
            return d
    return None


def _ocr_jeden(exe, data, png, jazyk, psm, timeout):
    cmd = [exe, png, 'stdout', '-l', jazyk, '--psm', str(psm), '-c', 'tessedit_create_tsv=1']
    if data:
        cmd[3:3] = ['--tessdata-dir', data]
    flags = 0x08000000 if os.name == 'nt' else 0
    r = subprocess.run(cmd, capture_output=True, timeout=timeout, creationflags=flags)
    if r.returncode != 0:
        raise RuntimeError('tesseract selhal: ' + r.stderr.decode('utf-8', 'replace')[-500:])
    return r.stdout.decode('utf-8', 'replace')


def _parsuj_tsv(tsv, meritko, dx, dy):
    slova = []
    for radek in tsv.splitlines()[1:]:
        f = radek.rstrip('\r').split('\t')
        if len(f) != 12 or not f[11].strip():
            continue
        l, t, w, h = (int(v) for v in f[6:10])
        slova.append({
            'text': f[11],
            'conf': round(float(f[10]), 1),
            'box': [round(l / meritko) + dx, round(t / meritko) + dy, round(w / meritko), round(h / meritko)],
            'blok': int(f[2]), 'odst': int(f[3]), 'radek': int(f[4]),
        })
    radky, klic, akt = [], None, []
    for s in slova:
        k = (s['blok'], s['odst'], s['radek'])
        if k != klic and akt:
            radky.append(' '.join(a['text'] for a in akt)); akt = []
        klic = k; akt.append(s)
    if akt:
        radky.append(' '.join(a['text'] for a in akt))
    return slova, radky


class H3TesseractOCR:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'image': ('IMAGE',),
                'jazyk': ('STRING', {'default': 'ces'}),
                'zvetseni': ('INT', {'default': 2, 'min': 1, 'max': 4}),
                'psm': ([3, 4, 6, 11], {'default': 3}),
            },
            'optional': {
                'oblasti': ('STRING', {'default': '', 'multiline': True}),
                'timeout_s': ('INT', {'default': 60, 'min': 5, 'max': 600}),
            },
        }

    RETURN_TYPES = ('STRING', 'STRING')
    RETURN_NAMES = ('text', 'json')
    FUNCTION = 'precti'
    CATEGORY = 'H3/OCR'

    def precti(self, image, jazyk='ces', zvetseni=2, psm=3, oblasti='', timeout_s=60):
        exe = _najdi_exe()
        data = _najdi_data(jazyk)
        obl = json.loads(oblasti) if oblasti and oblasti.strip() else None
        vysl, texty = [], []
        with tempfile.TemporaryDirectory(prefix='h3ocr_') as tmp:
            for bi in range(image.shape[0]):
                arr = (np.clip(image[bi].cpu().numpy(), 0, 1) * 255).astype(np.uint8)
                im = Image.fromarray(arr).convert('RGB')
                oblasti_b = obl or [[0, 0, im.width, im.height]]
                strana = {'obrazek': bi, 'sirka': im.width, 'vyska': im.height, 'oblasti': []}
                for oi, (x, y, w, h) in enumerate(oblasti_b):
                    vyrez = im.crop((x, y, x + w, y + h))
                    if zvetseni > 1:
                        vyrez = vyrez.resize((vyrez.width * zvetseni, vyrez.height * zvetseni), Image.LANCZOS)
                    png = os.path.join(tmp, f'{bi}_{oi}.png')
                    vyrez.save(png)
                    slova, radky = _parsuj_tsv(_ocr_jeden(exe, data, png, jazyk, psm, timeout_s), zvetseni, x, y)
                    strana['oblasti'].append({'box': [x, y, w, h], 'radky': radky, 'slova': slova})
                    texty.append('\n'.join(radky))
                vysl.append(strana)
        return ('\n\n'.join(texty), json.dumps(vysl, ensure_ascii=False))


NODE_CLASS_MAPPINGS = {'H3TesseractOCR_v1': H3TesseractOCR}
NODE_DISPLAY_NAME_MAPPINGS = {'H3TesseractOCR_v1': 'Tesseract OCR CZ v1'}
