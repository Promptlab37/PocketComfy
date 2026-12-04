
import ctypes
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import unicodedata

BALIK = os.path.dirname(os.path.abspath(__file__))
YUNET = os.path.join(BALIK, 'modely', 'face_detection_yunet_2023mar.onnx')


_BELOW_NORMAL = 0x00004000
_NO_WINDOW = 0x08000000
CREATIONFLAGS = (_BELOW_NORMAL | _NO_WINDOW) if os.name == 'nt' else 0


class PostprodukceChyba(RuntimeError):
    pass




def najdi_ffmpeg():
    ff = shutil.which('ffmpeg')
    fp = shutil.which('ffprobe')
    if ff and not fp:
        kand = os.path.join(os.path.dirname(ff), 'ffprobe' + ('.exe' if os.name == 'nt' else ''))
        fp = kand if os.path.exists(kand) else None
    if not ff or not fp:
        raise PostprodukceChyba('Na serveru chybi ffmpeg/ffprobe v PATH.')
    return ff, fp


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
                if os.path.isfile(exe) and m:
                    kand.append(((int(m.group(1)), int(m.group(2))), exe))

        kand = [k for k in kand if k[0] >= (5, 0)]
        if kand:
            return max(kand)[1]
    exe = shutil.which('blender')
    if exe:
        return exe

    prenosny = os.path.join(PRENOSNY_BLENDER_DIR, PRENOSNY_BLENDER_SLOZKA, 'blender.exe')
    return prenosny if os.path.isfile(prenosny) else None




PRENOSNY_BLENDER_URL = 'https://download.blender.org/release/Blender5.2/blender-5.2.1-windows-x64.zip'
PRENOSNY_BLENDER_SHA256 = '0e631dad7d0cad6d5d18abdd2e2550f6c0213215334eda00ddbd3d22b96ecb2c'
PRENOSNY_BLENDER_SLOZKA = 'blender-5.2.1-windows-x64'
PRENOSNY_BLENDER_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'blender_prenosny')


def zajisti_blender(log=None):
    exe = najdi_blender()
    if exe or os.name != 'nt':
        return exe
    import hashlib
    import urllib.request
    import zipfile
    os.makedirs(PRENOSNY_BLENDER_DIR, exist_ok=True)
    zip_cesta = os.path.join(PRENOSNY_BLENDER_DIR, PRENOSNY_BLENDER_SLOZKA + '.zip')
    if log:
        log('Blender na serveru chybi - stahuji prenosny Blender 5.2.1 (~350 MB, jednou)')
    castecny = zip_cesta + '.part'

    pozadavek = urllib.request.Request(PRENOSNY_BLENDER_URL, headers={'User-Agent': 'Mozilla/5.0 (ComfyUI-PocketPostprodukce)'})
    with urllib.request.urlopen(pozadavek, timeout=60) as r, open(castecny, 'wb') as f:
        shutil.copyfileobj(r, f, 1 << 20)
    h = hashlib.sha256()
    with open(castecny, 'rb') as f:
        for blok in iter(lambda: f.read(1 << 20), b''):
            h.update(blok)
    if h.hexdigest() != PRENOSNY_BLENDER_SHA256:
        os.remove(castecny)
        raise PostprodukceChyba('Stazeny Blender nema spravny kontrolni soucet - stazeni se nepovedlo, zkus to znovu.')
    os.replace(castecny, zip_cesta)
    if log:
        log('Rozbaluji Blender')
    with zipfile.ZipFile(zip_cesta) as z:
        z.extractall(PRENOSNY_BLENDER_DIR)
    os.remove(zip_cesta)
    return najdi_blender()


def volna_ram_gb():
    if os.name == 'nt':
        class M(ctypes.Structure):
            _fields_ = [('l', ctypes.c_ulong), ('load', ctypes.c_ulong), ('tot', ctypes.c_ulonglong),
                        ('avail', ctypes.c_ulonglong), ('tp', ctypes.c_ulonglong), ('ap', ctypes.c_ulonglong),
                        ('tv', ctypes.c_ulonglong), ('av', ctypes.c_ulonglong), ('ae', ctypes.c_ulonglong)]
        m = M(); m.l = ctypes.sizeof(M)
        ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(m))
        return m.avail / 2 ** 30
    try:
        with open('/proc/meminfo') as f:
            for r in f:
                if r.startswith('MemAvailable:'):
                    return int(r.split()[1]) / 2 ** 20
    except OSError:
        pass
    return 999.0


def over_ram(potreba_gb, co):
    v = volna_ram_gb()
    if v < potreba_gb:
        raise PostprodukceChyba(f'{co}: malo volne pameti RAM ({v:.1f} GB, potreba aspon {potreba_gb:.0f} GB). '
                                f'Zkus to po dobehnuti jine ulohy.')
    return v


def preruseno():
    try:
        import comfy.model_management as mm
        return bool(mm.processing_interrupted())
    except Exception:
        return False


def spust(cmd, limit_s, popis, cwd=None, env=None, log=None):
    out_f = tempfile.TemporaryFile(mode='w+b')
    p = subprocess.Popen(cmd, stdout=out_f, stderr=subprocess.STDOUT, cwd=cwd, env=env,
                         creationflags=CREATIONFLAGS)
    t0 = time.time()
    duvod = None
    while True:
        try:
            p.wait(timeout=1.0)
            break
        except subprocess.TimeoutExpired:
            if time.time() - t0 > limit_s:
                duvod = f'{popis}: prekrocen casovy limit {limit_s:.0f} s'
            elif preruseno():
                duvod = f'{popis}: zastaveno uzivatelem'
            if duvod:
                p.kill()
                try:
                    p.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    pass
                break
    out_f.seek(0)
    text = out_f.read().decode('utf-8', 'replace')
    out_f.close()
    if log:
        log(f'{popis}: {time.time() - t0:.1f} s, rc={p.returncode}')
    if duvod:
        if 'zastaveno' in duvod:
            try:
                import comfy.model_management as mm
                mm.throw_exception_if_processing_interrupted()
            except ImportError:
                pass
        raise PostprodukceChyba(duvod)
    return p.returncode, text




def sonda(cesta):
    _, fp = najdi_ffmpeg()
    o = subprocess.run([fp, '-v', 'error', '-count_packets', '-show_entries',
                        'stream=index,codec_type,codec_name,width,height,r_frame_rate,nb_read_packets,sample_rate,channels,duration'
                        ':format=duration', '-of', 'json', cesta],
                       capture_output=True, text=True, creationflags=CREATIONFLAGS)
    if o.returncode != 0:
        raise PostprodukceChyba(f'Video nejde precist: {os.path.basename(cesta)}')
    j = json.loads(o.stdout)
    v = next((s for s in j.get('streams', []) if s.get('codec_type') == 'video'), None)
    a = next((s for s in j.get('streams', []) if s.get('codec_type') == 'audio'), None)
    if v is None:
        raise PostprodukceChyba(f'Soubor nema obrazovou stopu: {os.path.basename(cesta)}')
    n, d = v['r_frame_rate'].split('/')
    fps = float(n) / float(d)
    snimku = int(v.get('nb_read_packets') or 0)
    delka = float(j.get('format', {}).get('duration') or (snimku / fps))
    return dict(w=int(v['width']), h=int(v['height']), fps=fps, fps_zlomek=v['r_frame_rate'],
                snimku=snimku, delka=delka, zvuk=a is not None,
                zvuk_kodek=a.get('codec_name') if a else None,
                delka_obrazu=snimku / fps if fps else delka,
                delka_zvuku=float(a['duration']) if a and a.get('duration') else None)


def akceptacni_kontroly(vstup, vystup, md5_vstupu_pred, info_vstupu, navic=()):
    vi = sonda(vystup)
    k = []
    k.append(('pocet snimku', vi['snimku'] == info_vstupu['snimku'], f"{info_vstupu['snimku']} -> {vi['snimku']}"))
    k.append(('fps', vi['fps_zlomek'] == info_vstupu['fps_zlomek'], f"{info_vstupu['fps_zlomek']} -> {vi['fps_zlomek']}"))
    k.append(('delka obrazu', abs(vi['delka_obrazu'] - info_vstupu['delka_obrazu']) < 1e-6,
              f"{info_vstupu['delka_obrazu']:.4f} -> {vi['delka_obrazu']:.4f} s"))
    if info_vstupu['zvuk']:
        dz = abs((vi['delka_zvuku'] or 0) - (info_vstupu['delka_zvuku'] or 0))
        k.append(('delka zvuku (<= 21 ms)', vi['zvuk'] and dz <= 0.021, f'rozdil {dz * 1000:.1f} ms'))
        m0, m1 = md5_zvuku(vstup, False), md5_zvuku(vystup, False)
        k.append(('zvuk MD5 paketu shodny', m0 == m1, m1 or '-'))
    else:
        k.append(('vystup bez zvuku jako vstup', not vi['zvuk'], ''))
    k.append(('vstup beze zmeny (hash)', md5_souboru(vstup) == md5_vstupu_pred, md5_vstupu_pred))
    k.append(('vystup ma novy nazev', os.path.abspath(vstup) != os.path.abspath(vystup), os.path.basename(vystup)))
    k += list(navic)
    return [dict(kontrola=a, ok=bool(b), detail=c) for a, b, c in k]


def vyhodnot(kontroly, docasny, co):
    spatne = [x for x in kontroly if not x['ok']]
    if spatne:
        try:
            os.remove(docasny)
        except OSError:
            pass
        raise PostprodukceChyba(f'{co}: neprosla kontrola - ' + '; '.join(f"{x['kontrola']} ({x['detail']})" for x in spatne))


def md5_zvuku(cesta, dekodovat=True):
    ff, _ = najdi_ffmpeg()
    cmd = [ff, '-v', 'error', '-i', cesta, '-map', '0:a:0']
    cmd += (['-f', 'md5', '-'] if dekodovat else ['-c', 'copy', '-f', 'md5', '-'])
    o = subprocess.run(cmd, capture_output=True, text=True, creationflags=CREATIONFLAGS)
    s = o.stdout.strip()
    return s.split('=', 1)[1] if s.startswith('MD5=') else None


def nacti_zvuk_mono(cesta, sr=16000):
    import numpy as np
    ff, _ = najdi_ffmpeg()
    o = subprocess.run([ff, '-v', 'error', '-i', cesta, '-map', '0:a:0', '-ac', '1', '-ar', str(sr),
                        '-f', 'f32le', '-'], capture_output=True, creationflags=CREATIONFLAGS)
    if o.returncode != 0:
        return np.zeros(0, np.float32)
    return np.frombuffer(o.stdout, dtype=np.float32).copy()


def unikatni(cesta):
    if not os.path.exists(cesta):
        return cesta
    b, e = os.path.splitext(cesta)
    k = 2
    while os.path.exists(f'{b}_{k}{e}'):
        k += 1
    return f'{b}_{k}{e}'


def vystupni_cesta(vstup, krok, vystupni_slozka=None):
    stem = os.path.splitext(os.path.basename(vstup))[0]
    if re.search(r'_(akce|ostry|hudba|ruchy|2k|titulky-[a-z_0-9]+)_\d{5}_$', stem):
        koren = re.sub(r'_\d{5}_$', '', stem)
    elif re.search(r'_\d{5}_$', stem):
        koren = stem[:-1]
    else:
        koren = stem
    slozka = os.path.dirname(os.path.abspath(vstup))
    if vystupni_slozka:
        vo = os.path.abspath(vystupni_slozka)
        if os.path.commonpath([vo, slozka]) != vo:
            slozka = vo
    k = 1
    while True:
        p = os.path.join(slozka, f'{koren}_{krok}_{k:05d}_.mp4')
        if not os.path.exists(p) and not os.path.exists(p + '.castecny.mp4'):
            return p
        k += 1


def md5_souboru(cesta):
    import hashlib
    h = hashlib.md5()
    with open(cesta, 'rb') as f:
        for blok in iter(lambda: f.read(1 << 20), b''):
            h.update(blok)
    return h.hexdigest()






X264 = ['-c:v', 'libx264', '-crf', '16', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-profile:v', 'high',
        '-bsf:v', 'h264_metadata=colour_primaries=1:transfer_characteristics=1:matrix_coefficients=1:video_full_range_flag=0',
        '-movflags', '+faststart']




def _prvni(d, *klice):
    for k in klice:
        if d.get(k) is not None:
            return d[k]
    return None


def _cislo(x, nazev, i):
    try:
        v = float(x)
    except (TypeError, ValueError):
        raise PostprodukceChyba(f'Replika {i + 1}: pole "{nazev}" neni cislo.')
    if v != v or v < 0:
        raise PostprodukceChyba(f'Replika {i + 1}: pole "{nazev}" je zaporne nebo NaN.')
    return v


def nacti_plan(text, delka_videa=None):
    text = (text or '').strip()
    if not text:
        return dict(repliky=[], strihy=[], mluvci={})
    try:
        j = json.loads(text.lstrip('\ufeff'))
    except json.JSONDecodeError as e:
        raise PostprodukceChyba(f'Plan replik neni platny JSON: {e}')
    if isinstance(j, list):
        j = {'repliky': j}
    if isinstance(j.get('planDialogu'), (dict, str)):
        j = j['planDialogu'] if isinstance(j['planDialogu'], dict) else json.loads(j['planDialogu'])
    rep_in = j.get('repliky', j.get('lines', []))
    if not isinstance(rep_in, list):
        raise PostprodukceChyba('Plan replik: "repliky" musi byt seznam.')
    rep = []
    for i, r in enumerate(rep_in):
        if not isinstance(r, dict):
            raise PostprodukceChyba(f'Replika {i + 1} neni objekt.')
        t = unicodedata.normalize('NFC', str(r.get('text', ''))).strip()
        if not t:
            continue
        s = _cislo(_prvni(r, 'od', 'start', 't0'), 'od', i)
        e = _cislo(_prvni(r, 'do', 'end', 't1'), 'do', i)
        if e <= s:
            raise PostprodukceChyba(f'Replika {i + 1} ("{t[:30]}"): "do" musi byt vetsi nez "od".')
        kdo = str(_prvni(r, 'kdo', 'mluvci', 'speaker') or '').strip()
        S = str(r.get('S') or '').strip()

        rep.append(dict(start=s, end=e, text=t, mluvci=kdo, S=S if re.fullmatch(r'S\d|#[0-9A-Fa-f]{6}', S) else '',
                        pointa=bool(r.get('pointa', False)), panel=r.get('panel'),

                        pevny=bool(r.get('pevny', False))))
    rep.sort(key=lambda r: r['start'])
    for a, b in zip(rep, rep[1:]):
        if a['end'] > b['start']:
            a['prekryv_s_dalsi'] = True
            a['end_puvodni'] = a['end']
            a['end'] = max(a['start'] + 0.05, b['start'])
    if delka_videa:
        rep = [r for r in rep if r['start'] < delka_videa]
        for r in rep:
            r['end'] = min(r['end'], delka_videa)

    mapa = {}
    for r in rep:
        if r['S']:
            mapa.setdefault(r['mluvci'] or r['S'], r['S'])
        elif re.fullmatch(r'S\d', r['mluvci'] or ''):
            mapa.setdefault(r['mluvci'], r['mluvci'])
    for r in rep:
        k = r['mluvci'] or r['S'] or '?'
        if k not in mapa:
            volne = [f'S{n}' for n in range(1, 10) if f'S{n}' not in mapa.values()]
            mapa[k] = volne[0] if volne else 'S1'
        r['s'] = r['S'] or mapa[k]
        if not r['mluvci']:
            r['mluvci'] = k if k != '?' else ''
    strihy = []
    for x in j.get('strihy_s', j.get('strihy', [])) or []:
        try:
            strihy.append(float(x))
        except (TypeError, ValueError):
            pass
    return dict(repliky=rep, strihy=sorted(strihy), mluvci=mapa)


def log_tisk(prefix):
    def _l(msg):
        print(f'[{prefix}] {msg}', flush=True)
    return _l


def python_exe():
    return sys.executable
