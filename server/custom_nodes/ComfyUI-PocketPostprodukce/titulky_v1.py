
import glob
import json
import os
import re
import shutil
import tempfile
import time

import numpy as np

from . import casovani_v2 as casovani
from .spolecne_v1 import (BALIK, X264, PostprodukceChyba, akceptacni_kontroly, md5_souboru, najdi_blender, zajisti_blender,
                          najdi_ffmpeg, nacti_plan, over_ram, sonda, spust, vystupni_cesta, vyhodnot)
from .styly_v1 import NAZVY_STYLU, VETNE_STYLY, styl_pro_video
from . import casovani_v3

BLENDER_SKRIPT = os.path.join(BALIK, 'blender', 'titulky_blender_cpu_v1.py')

BLENDER_SKRIPT_EEVEE = os.path.join(BALIK, 'blender', 'titulky_blender_akcni3d_v1.py')


def _uvolni_grafiku(log=None):
    try:
        import comfy.model_management as mm
        mm.unload_all_models()
        mm.soft_empty_cache()
        if log:
            log('grafika uvolnena pro EEVEE')
    except Exception as e:
        if log:
            log(f'uvolneni grafiky preskoceno: {e}')


def _vlakna():
    n = os.cpu_count() or 4
    return max(2, min(8, n // 2))




def _rozmer_bubliny(text, st, W, H):
    size = st['size'] * H
    cpl = st['cpl_portrait'] if H > W else st['cpl_landscape']
    znaku = len(text)
    radku = min(st.get('max_lines', 3), max(1, -(-znaku // cpl)))
    sirka = min(znaku, cpl) * 0.42 * size
    vyska = (radku - 1) * st['line_height'] * size + 0.75 * size
    pad = st['bubble']['pad'] * size
    a = sirka / 2 * 1.18 + pad
    b = vyska / 2 * 1.35 + pad
    return a * 1.08 / W, b * 1.08 / H


def _poloha_bubliny(det, text, st, zona, W, H):
    a, b = _rozmer_bubliny(text, st, W, H)
    x, y, w, h = [v for v in det['box']]
    fx0, fy0, fx1, fy1 = x / W, y / H, (x + w) / W, (y + h) / H
    mx, my = det['usta'][0] / W, det['usta'][1] / H
    mezera = 0.02
    kandidati = [
        ('vlevo', fx0 - mezera - a, fy0 + 0.25 * (fy1 - fy0)),
        ('vpravo', fx1 + mezera + a, fy0 + 0.25 * (fy1 - fy0)),
        ('nad_hlavou', (fx0 + fx1) / 2, fy0 - mezera - b),
    ]
    if (fx0 + fx1) / 2 < 0.5:
        kandidati[0], kandidati[1] = kandidati[1], kandidati[0]
    for nazev, cx, cy in kandidati:
        v_zone = (cx - a >= zona['left'] and cx + a <= 1 - zona['right'] and cy - b >= zona['top']
                  and cy + b <= 1 - zona['bottom'])
        prekryv = not (cx + a < fx0 or cx - a > fx1 or cy + b < fy0 or cy - b > fy1)
        if v_zone and not prekryv:
            return dict(center=[round(cx, 3), round(cy, 3)], tail=[round(mx, 3), round(my, 3)], poloha=nazev)

    def zakryti(cx, cy):
        cx = min(max(cx, zona['left'] + a), 1 - zona['right'] - a)
        cy = min(max(cy, zona['top'] + b), 1 - zona['bottom'] - b)
        ox = max(0.0, min(cx + a, fx1) - max(cx - a, fx0))
        oy = max(0.0, min(cy + b, fy1) - max(cy - b, fy0))
        return ox * oy / max((fx1 - fx0) * (fy1 - fy0), 1e-6), cx, cy
    vys = [(zakryti(cx, cy), nazev) for nazev, cx, cy in kandidati]
    (podil, cx, cy), nazev = min(vys, key=lambda v: v[0][0])
    return dict(center=[round(cx, 3), round(cy, 3)], tail=[round(mx, 3), round(my, 3)],
                poloha=f'{nazev}_dotlaceno (zakryje {podil * 100:.0f} % tvare)')


def bubliny(video, info, lines, st, zona, log=None):
    from .obliceje_v1 import mluvci, nacti_sede
    from .akcni_strih_v1 import zabery
    W, H, fps = info['w'], info['h'], info['fps']
    cuts = []



    for c in sorted(c / fps for c in zabery(video, fps, info['snimku'])):
        if not cuts or c - cuts[-1] >= 0.4:
            cuts.append(c)
    out = []
    for L in lines:
        casti, akt = [], []
        for w in L['words']:
            if akt and any(akt[-1]['t0'] < c <= w['t0'] + 0.02 for c in cuts):
                casti.append(akt)
                akt = []
            akt.append(w)
        casti.append(akt)

        spojene = []
        for ws in casti:
            if spojene and (ws[-1]['t1'] - ws[0]['t0'] < 0.6 or spojene[-1][-1]['t1'] - spojene[-1][0]['t0'] < 0.6):
                spojene[-1] = spojene[-1] + ws
            else:
                spojene.append(ws)
        casti = spojene
        for ws in casti:
            a = int(round(ws[0]['t0'] * fps))
            b = max(a + 6, int(round(ws[-1]['t1'] * fps)))


            konec_zaberu = next((int(round(c * fps)) for c in cuts if c * fps > max(a + 1, ws[-1]['t0'] * fps)), info['snimku'])
            b = min(b, konec_zaberu)
            sede, meritko = nacti_sede(video, od=a, do=max(a + 2, b))
            det = mluvci(sede, 0, len(sede), meritko)[2] if len(sede) >= 2 else None
            text = ' '.join(w['text'] for w in ws)
            if det is None:
                vlevo = L.get('s', 'S1') in ('S1', 'S3')
                ab = _rozmer_bubliny(text, st, W, H)
                cx = zona['left'] + ab[0] if vlevo else 1 - zona['right'] - ab[0]
                bub = dict(center=[round(cx, 3), round(zona['top'] + ab[1], 3)], tail=None, poloha='horni_roh_bez_tvare')
            else:
                bub = _poloha_bubliny(det, text, st, zona, W, H)
            out.append(dict(L, words=ws, text=text, bubble=bub, cast_repliky=len(casti) > 1))
    if log:
        log('bubliny: ' + ', '.join(x['bubble']['poloha'] for x in out))
    return out




def sloucit_prekryvy(lines):
    out, i = [], 0
    while i < len(lines):
        L = lines[i]
        if L.get('prekryv_s_dalsi') and i + 1 < len(lines):
            M = lines[i + 1]
            pom = lambda ws, br: [dict(text='–', t0=ws[0]['t0'], t1=ws[0]['t0'], **({'br_pred': True} if br else {}))]
            ws = pom(L['words'], False) + L['words'] + pom(M['words'], True) + M['words']
            out.append(dict(L, words=ws, text=L['text'] + ' / ' + M['text'], sloucene=[L['text'], M['text']]))
            i += 2
        else:
            out.append(L)
            i += 1
    return out




def _norm_text(t):
    return re.sub(r'\s+', ' ', t.replace('–', ' ').lower()).strip()


def _chybejici_znaky(font, text):
    try:
        from fontTools.ttLib import TTFont
    except ImportError:
        return None
    cmap = TTFont(font, lazy=True).getBestCmap()
    return sorted({c for c in text if not c.isspace() and ord(c) not in cmap})


def _alfa_bbox(snimky_dir, f0, f1, krok=2):
    import cv2
    x0 = y0 = 10 ** 9
    x1 = y1 = -1
    w = h = 1
    for f in range(f0, f1 + 1, krok):
        img = cv2.imread(os.path.join(snimky_dir, f'f_{f:04d}.png'), cv2.IMREAD_UNCHANGED)
        if img is None or img.ndim < 3 or img.shape[2] < 4:
            continue
        h, w = img.shape[:2]
        ys, xs = np.nonzero(img[:, :, 3] > 24)
        if len(xs):
            x0, x1 = min(x0, int(xs.min())), max(x1, int(xs.max()))
            y0, y1 = min(y0, int(ys.min())), max(y1, int(ys.max()))
    if x1 < 0:
        return None
    return {'left': round(x0 / w, 3), 'right': round(1 - (x1 + 1) / w, 3),
            'top': round(y0 / h, 3), 'bottom': round(1 - (y1 + 1) / h, 3)}


def _zona_kontroly(zona, styl):

    return dict(zona, right=min(zona['right'], 0.06)) if styl == 'komiksova_bublina' else zona


def dotlac_do_zony(pages, snimky, zona, styl, log=None):
    import cv2
    z = _zona_kontroly(zona, styl)
    posunuto = []
    for p in pages:
        bb = _alfa_bbox(snimky, p['f0'], p['f1'], krok=1)
        if bb is None:
            continue
        dy = dx = 0.0
        if bb['bottom'] < z['bottom']:
            dy = -(z['bottom'] - bb['bottom'] + 0.003)
        elif bb['top'] < z['top']:
            dy = z['top'] - bb['top'] + 0.003
        if bb['right'] < z['right']:
            dx = -(z['right'] - bb['right'] + 0.003)
        elif bb['left'] < z['left']:
            dx = z['left'] - bb['left'] + 0.003
        if not dx and not dy:
            continue
        for f in range(p['f0'], p['f1'] + 1):
            cesta = os.path.join(snimky, f'f_{f:04d}.png')
            img = cv2.imread(cesta, cv2.IMREAD_UNCHANGED)
            if img is None or img.ndim < 3 or img.shape[2] < 4:
                continue
            h, w = img.shape[:2]
            M = np.float32([[1, 0, round(dx * w)], [0, 1, round(dy * h)]])
            img = cv2.warpAffine(img, M, (w, h), flags=cv2.INTER_NEAREST, borderMode=cv2.BORDER_CONSTANT, borderValue=(0, 0, 0, 0))
            cv2.imwrite(cesta, img)
        posunuto.append((p['stranka'], round(dx, 3), round(dy, 3)))
    if posunuto and log:
        log(f'Stranky dotlacene do bezpecne zony: {posunuto}')
    return posunuto


def kontroly_titulku(pages, lines_plan, snimky, zona, styl, st, fps, n_radku):
    k = []

    z = dict(zona, right=min(zona['right'], 0.06)) if styl == 'komiksova_bublina' else zona
    mimo = []
    for p in pages:
        bb = _alfa_bbox(snimky, p['f0'], p['f1'])
        p['okraje'] = bb
        if bb is None or any(bb[s] < z[s] - 0.005 for s in bb):
            mimo.append((p['stranka'], bb))
    k.append(('alfa kazde stranky v bezpecne zone', not mimo, f'{len(pages)} stranek' + (f', mimo: {mimo[:3]}' if mimo else '')))

    podle = {}
    for p in pages:
        podle.setdefault(p['replika'], []).append(p['text'])
    plan_txt = _norm_text(' '.join(lines_plan))
    tit_txt = _norm_text(' '.join(' '.join(v) for _, v in sorted(podle.items())))
    k.append(('text stranek = text planu', plan_txt == tit_txt, 'shoda' if plan_txt == tit_txt else f'{tit_txt[:80]} != {plan_txt[:80]}'))

    bez = [i for i in range(n_radku) if i not in podle]
    bez_planu = [t[:30] for t in lines_plan if _norm_text(t) not in tit_txt]
    k.append(('kazda replika ma stranku', not bez and not bez_planu,
              f'{len(lines_plan)} replik' + (f', bez stranky: {bez_planu or bez}' if bez or bez_planu else '')))


    doba = {}
    for p in pages:
        doba[p['replika']] = doba.get(p['replika'], 0.0) + (p['f1'] - p['f0'] + 1) / fps
    kratke = [(i, round(doba.get(i, 0.0), 2)) for i in range(n_radku) if doba.get(i, 0.0) < 0.6]
    k.append(('kazda replika na obrazovce aspon 0,6 s', not kratke, f'kratke: {kratke[:3]}' if kratke else ''))
    srt = sorted(pages, key=lambda p: p['f0'])
    prekryv =[(a['stranka'], b['stranka']) for a, b in zip(srt, srt[1:]) if a['f1'] >= b['f0']]
    k.append(('stranky se neprekryvaji', not prekryv, str(prekryv[:3]) if prekryv else ''))

    vse = ''.join(p['text'] for p in pages)
    if st.get('case') == 'upper':
        vse = vse.upper()
    chybi = _chybejici_znaky(st['font'], vse)
    k.append(('pismo ma vsechny znaky', chybi is None or not chybi,
              'fontTools neni' if chybi is None else (''.join(chybi) or 'vse')))

    fit = [p['stranka'] for p in pages if p['fit'] < 0.999]
    k.append(('bez zmenseni pisma (fit)', not fit, f'zmenseno: {fit}' if fit else ''))
    return k




def vyrob_titulky(video, plan_json, styl='filmove', zvuk_koren=None, vystupni_slozka=None, pracovni_koren=None,
                  vzorky=16, log=print, ponechat_pracovni=False):
    t_start = time.time()
    if styl not in NAZVY_STYLU:
        raise PostprodukceChyba(f'Neznamy styl titulku: {styl}')
    if not os.path.isfile(video):
        raise PostprodukceChyba(f'Video neexistuje: {video}')
    blender = zajisti_blender(log=log)
    if not blender:
        raise PostprodukceChyba('Na serveru chybi Blender 5.x.')
    ff, _ = najdi_ffmpeg()
    md5_pred = md5_souboru(video)
    info = sonda(video)
    over_ram(6.0, 'Titulky')
    plan = nacti_plan(plan_json, info['delka'])
    if not plan['repliky']:
        raise PostprodukceChyba('Plan replik je prazdny - neni z ceho delat titulky.')
    vystup = vystupni_cesta(video, f'titulky-{styl}', vystupni_slozka)
    docasny = vystup + '.castecny.mp4'
    pracovni = tempfile.mkdtemp(prefix='pocket_titulky_', dir=pracovni_koren)
    zprava = dict(uzel='PocketTitulky_v1', styl=styl, video=dict(info), mluvci=plan['mluvci'])
    try:

        if log:
            log('Casuji slova')
        t = time.time()
        rezim = 'plan_a_zvuk' if zvuk_koren else 'jen_plan'
        if zvuk_koren and not os.path.isfile(zvuk_koren):
            raise PostprodukceChyba(f'Zvuk korene neexistuje: {zvuk_koren}')
        lines = casovani.spocitej(plan['repliky'], rezim, zvuk_koren, log=log)
        zprava['casovani'] = rezim + (' (zvuk korene)' if zvuk_koren else ' (bez zvuku korene)')
        zprava['cas_casovani_s'] = round(time.time() - t, 2)
        st, orient, zona = styl_pro_video(styl, info['w'], info['h'])


        if zvuk_koren or st.get('slova_whisper'):

            t = time.time()
            lines = casovani_v3.zpresni(lines, zvuk_koren or video, log=log)
            zprava['casovani'] += ' + slova whisper'
            zprava['cas_whisper_s'] = round(time.time() - t, 2)
        zprava['casy_replik'] = casovani.casy_replik(lines)
        zprava['orientace'], zprava['bezpecna_zona'], zprava['velikost_pisma_px'] = orient, zona, round(st['size'] * info['h'], 1)

        if len({L.get('s') for L in lines}) < 2:
            st.pop('speaker_tint', None)
            st.pop('bubble_tint', None)
            st['speaker_colors'] = {k: '#FFD23F' for k in st['speaker_colors']}
            zprava['barvy_mluvcich'] = False
        else:
            zprava['barvy_mluvcich'] = True
        if styl in VETNE_STYLY:
            lines = sloucit_prekryvy(lines)
        if styl == 'komiksova_bublina':
            t = time.time()
            lines = bubliny(video, info, lines, st, zona, log=log)
            zprava['cas_bubliny_s'] = round(time.time() - t, 2)
        spec_lines = []
        for L in lines:
            d = {'text': L['text'], 'speaker': L.get('s', 'S1'),
                 'words': [{k: w[k] for k in ('text', 't0', 't1', 'br_pred') if k in w} for w in L['words']]}
            if L.get('bubble'):
                d['bubble'] = {'center': L['bubble']['center'], 'tail': L['bubble']['tail']}
            spec_lines.append(d)
        zprava['repliky'] = [dict(text=L['text'], mluvci=L.get('mluvci'), s=L.get('s'), od=L['start'], do=L['end'],
                                  zdroj_casu=L.get('zdroj_casu'), slova=[[w['text'], w['t0'], w['t1']] for w in L['words']],
                                  **({'bublina': L['bubble']} if L.get('bubble') else {})) for L in lines]
        spec = {'video': {'w': info['w'], 'h': info['h'], 'fps': info['fps'], 'duration': info['delka'],
                          'frames': info['snimku']},
                'style': st, 'lines': spec_lines, 'speaker_colors': st['speaker_colors']}

        try:
            from .akcni_strih_v1 import zabery
            strihy = []
            nalezene = [c / info['fps'] for c in zabery(video, info['fps'], info['snimku'])]


            z_planu = [float(x) for x in plan.get('strihy', []) if float(x) > 0.05]
            for c in sorted(nalezene + [x for x in z_planu if all(abs(x - n) > 0.3 for n in nalezene)]):
                if not strihy or c - strihy[-1] >= 0.4:
                    strihy.append(round(c, 3))
            spec['cuts'] = strihy
            zprava['strihy'] = strihy
        except Exception as e:
            if log:
                log(f'strihy nezjisteny ({e}) - titulky bez ohledu na strihy')
        sp = os.path.join(pracovni, 'spec.json')
        with open(sp, 'w', encoding='utf-8') as f:
            json.dump(spec, f, ensure_ascii=False, indent=1)


        if log:
            log('Kreslim titulky')
        t = time.time()
        vl = _vlakna()
        eevee = st.get('engine') == 'eevee'
        if eevee:
            _uvolni_grafiku(log)
        rc, txt = spust([blender, '-b', '--factory-startup', '-noaudio', '-P', BLENDER_SKRIPT_EEVEE if eevee else BLENDER_SKRIPT, '--',
                         '--spec', sp, '--out', pracovni, '--samples', str(int(vzorky)), '--threads', str(vl)],
                        limit_s=300.0 + 60.0 * info['delka'], popis='Blender', log=log)
        zprava['cas_blender_s'] = round(time.time() - t, 1)
        zprava['blender_log'] = [x for x in txt.splitlines() if x.startswith(('[titulky', 'rendered'))]
        if rc != 0 or 'Traceback' in txt:
            raise PostprodukceChyba('Blender selhal: ' + txt[-1500:])
        snimky = os.path.join(pracovni, 'frames')
        n_png = len(glob.glob(os.path.join(snimky, 'f_*.png')))
        if n_png != info['snimku']:
            raise PostprodukceChyba(f'Blender vyrobil {n_png} snimku vrstvy, video ma {info["snimku"]}.')
        pages = json.load(open(os.path.join(pracovni, 'pages.json'), encoding='utf-8'))
        zprava['dotlaceno'] = dotlac_do_zony(pages, snimky, zona, styl, log=log)


        if log:
            log('Vypaluji do videa')
        t = time.time()
        cmd = [ff, '-v', 'error', '-n', '-i', video, '-framerate', info['fps_zlomek'], '-start_number', '1',
               '-i', os.path.join(snimky, 'f_%04d.png'),
               '-filter_complex', '[1:v]format=rgba,scale=out_color_matrix=bt709:out_range=tv,format=yuva420p[t];'
                                  '[0:v][t]overlay=0:0:eof_action=pass:format=yuv420[v]',
               '-map', '[v]', '-map', '0:a?'] + X264 + ['-c:a', 'copy', '-fps_mode', 'passthrough',
                                                       '-threads', str(vl), docasny]
        rc, txt = spust(cmd, limit_s=180.0 + 15.0 * info['delka'], popis='ffmpeg overlay', log=log)
        if rc != 0 or not os.path.exists(docasny):
            if os.path.exists(docasny):
                os.remove(docasny)
            raise PostprodukceChyba('ffmpeg selhal: ' + txt[-800:])
        zprava['cas_ffmpeg_s'] = round(time.time() - t, 1)


        navic = kontroly_titulku(pages, [r['text'] for r in plan['repliky']], snimky, zona, styl, st, info['fps'],
                                 len(spec_lines))
        kontroly = akceptacni_kontroly(video, docasny, md5_pred, info, navic)
        zprava['kontroly'] = kontroly
        zprava['stranky'] = pages
        zprava['rychlost_cteni'] = [dict(stranka=p['stranka'], poznamka=p['cps_poznamka']) for p in pages if p.get('cps_poznamka')]
        vyhodnot(kontroly, docasny, 'Titulky')
        if os.path.exists(vystup):
            vystup = vystupni_cesta(video, f'titulky-{styl}', vystupni_slozka)
        os.replace(docasny, vystup)
        zprava['vystup'] = vystup
        zprava['cas_celkem_s'] = round(time.time() - t_start, 1)
        zprava['prosel'] = True
        if ponechat_pracovni:
            zprava['pracovni'] = pracovni
        return zprava
    finally:
        if os.path.exists(docasny):
            try:
                os.remove(docasny)
            except OSError:
                pass
        if not ponechat_pracovni:
            shutil.rmtree(pracovni, ignore_errors=True)
