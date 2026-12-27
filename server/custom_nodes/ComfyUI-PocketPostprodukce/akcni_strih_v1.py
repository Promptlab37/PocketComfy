import json
import math
import os
import re
import subprocess
import time

import numpy as np
import cv2

from .spolecne_v1 import (CREATIONFLAGS, X264, PostprodukceChyba, akceptacni_kontroly, md5_souboru, najdi_ffmpeg,
                          nacti_plan, over_ram, preruseno, sonda, vystupni_cesta, vyhodnot)

KROK = 'akce'
GUARD = 0.15
NABEH = 0.17
ZOOM = 1.15
ZOOM_POINTA = 1.22
ZABLESK = 0.85
OTRES_S = 0.019
ROTACE_ST = 0.9
SMYK_S = 0.035
MIN_REPLIKA = 0.6
ROZESTUP = 1.0
K_STRIHU = 0.15
DOJEZD_NAVIC = 0.25
DOJEZD = 0.3
MIN_PRES_STRIH = 0.5
BLIZKE_TVARE = 0.15
SMYK_OD_RECI = 0.35
NARAZ_OD_SMYKU = 0.5
STYLY = ('naraz', 'swipe', 'jemny')
SMERY = ('vlevo', 'vpravo', 'stridat')
SWIPE_S = 0.125
SWIPE_ROZMAZ = 0.6
SWIPE_ROZMAZ_MAX = 0.25


def _vlakna():
    n = os.cpu_count() or 4
    return max(2, min(8, n // 2))


ease = lambda x: 1 - (1 - min(max(x, 0), 1)) ** 3



def zabery(film, fps, n, prah=8):
    ff, _ = najdi_ffmpeg()
    o = subprocess.run([ff, '-hide_banner', '-i', film, '-vf', f'scdet=threshold={prah}', '-an', '-f', 'null', '-'],
                       capture_output=True, text=True, creationflags=CREATIONFLAGS).stderr
    cuts = sorted({int(round(float(t) * fps)) for t in re.findall(r'lavfi\.scd\.time: ([0-9.]+)', o)})
    return [c for c in cuts if 0 < c < n]


def _na_zabery(cuts, n):
    hr = [0] + sorted(set(cuts)) + [n]
    return [(hr[i], hr[i + 1]) for i in range(len(hr) - 1)]


def _naraz_param(u, t, S):
    dt = t - u['t']
    if not (0 <= dt < 0.5):
        return 0.0, 0.0, 0.0, 0.0
    d = math.exp(-dt / 0.09)
    A = OTRES_S * S
    dx = A * d * math.sin(2 * math.pi * 17 * dt + 0.6)
    dy = A * 0.8 * d * math.cos(2 * math.pi * 13 * dt)
    rot = ROTACE_ST * d * math.sin(2 * math.pi * 11 * dt)
    fl = u['zablesk'] * math.exp(-dt / 0.06)
    return dx, dy, rot, fl


def _vyrez_uvnitr(M, W, H, tol=0.5):
    Mi = cv2.invertAffineTransform(np.asarray(M, np.float64))
    for x, y in ((0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)):
        sx = Mi[0, 0] * x + Mi[0, 1] * y + Mi[0, 2]
        sy = Mi[1, 0] * x + Mi[1, 1] * y + Mi[1, 2]
        if sx < -tol or sy < -tol or sx > W - 1 + tol or sy > H - 1 + tol:
            return False
    return True


def _matice(z, c, dx, dy, rot):
    M = cv2.getRotationMatrix2D((float(c[0]), float(c[1])), rot, z)
    M[0, 2] += dx
    M[1, 2] += dy
    return M


def _posun_stredu_pro_naraz(c, W, H, fps, S):
    u = dict(t=0.0, zablesk=ZABLESK)
    stred = np.array([W / 2, H / 2], float)
    c = np.array(c, float)
    for k in range(0, 101):
        cc = c + (stred - c) * k / 100
        ok = True
        for i in range(int(0.5 * fps) + 1):
            dx, dy, rot, _ = _naraz_param(u, i / fps, S)
            if not _vyrez_uvnitr(_matice(ZOOM_POINTA, cc, 1.2 * dx, 1.2 * dy, 1.2 * rot), W, H):
                ok = False
                break
        if ok:
            return [round(float(cc[0]), 1), round(float(cc[1]), 1)], k > 0
    return [W / 2, H / 2], True


ZVUK_OD_RECI = 0.3
ZVUK_NABEH_DB = 12.0
ZVUK_POD_RECI_DB = 8.0
ZVUK_KE_STRIHU = 0.1


def _stred_pohybu(sede, meritko, a, b):
    if b - a < 2 or b > len(sede):
        return None
    acc = None
    for i in range(a + 1, b):
        d = cv2.absdiff(sede[i], sede[i - 1]).astype(np.float32)
        acc = d if acc is None else acc + d
    if acc is None:
        return None
    acc = np.where(acc > np.percentile(acc, 95), acc, 0)
    if acc.sum() <= 0:
        return None
    ys, xs = np.indices(acc.shape)
    return [round(float((xs * acc).sum() / acc.sum() * meritko), 1), round(float((ys * acc).sum() / acc.sum() * meritko), 1)]


def zvukova_pointa(film, repliky, zab, fps, T):
    from .spolecne_v1 import nacti_zvuk_mono
    if not repliky:
        return None
    sr, okno = 16000, 0.05
    a = nacti_zvuk_mono(film, sr)
    k = int(sr * okno)
    if len(a) < k * 10:
        return None
    m = len(a) // k
    db = 20 * np.log10(np.sqrt((a[:m * k].reshape(m, k) ** 2).mean(axis=1)) + 1e-9)
    t_okna = lambda i: i * okno
    rec = [db[i] for i in range(m) if any(r['start'] <= t_okna(i) < r['end'] for r in repliky)]
    if not rec:
        return None
    rec_med = float(np.median(rec))
    od = max(r['end'] for r in repliky) + ZVUK_OD_RECI
    nej = None
    zpet = int(round(0.3 / okno))
    for i in range(int(od / okno) + zpet, m):
        t = t_okna(i)
        if t > T - 0.4:
            break
        skok = db[i] - float(db[i - zpet:i].min())
        if skok >= ZVUK_NABEH_DB and db[i] >= rec_med - ZVUK_POD_RECI_DB and (nej is None or db[i] > nej[1]):
            nej = (t, float(db[i]), skok)
    if nej is None:
        return None
    t = nej[0]
    strihy = [z[0] / fps for z in zab[1:]]
    blizko = [c for c in strihy if abs(c - t) <= ZVUK_KE_STRIHU]
    if blizko:
        t = min(blizko, key=lambda c: abs(c - t))
    return dict(t=round(float(t), 3), zvuk_t=round(float(nej[0]), 3), db=round(float(nej[1]), 1),
                skok_db=round(float(nej[2]), 1), rec_med_db=round(float(rec_med), 1))


def edl(film, plan, log=None, styl='naraz', smer='vlevo'):
    from .obliceje_v1 import nacti_sede, stred_mluvciho
    if styl not in STYLY:
        raise PostprodukceChyba(f'Neznamy styl strihu: {styl}')
    if smer not in SMERY:
        raise PostprodukceChyba(f'Neznamy smer swipe: {smer}')
    info = sonda(film)
    W, H, fps, n = info['w'], info['h'], info['fps'], info['snimku']
    S = min(W, H)
    T = n / fps
    repliky = plan['repliky']
    cuts = zabery(film, fps, n)
    zab = _na_zabery(cuts, n)
    sede, meritko = nacti_sede(film)
    zaber_v = lambda f: next((z for z in zab if z[0] <= f < z[1]), zab[-1])
    stred_v = lambda a, b: stred_mluvciho(sede, a, max(a + 6, b), meritko, W, H)

    guard = []
    for r in repliky:
        for a, b in zab:
            if a / fps < r['end'] and r['start'] < b / fps:
                guard.append((round(max(r['start'] - GUARD, a / fps), 3), round(min(r['end'] + GUARD, b / fps), 3)))

    repliky = [dict(r) for r in repliky]
    for r in repliky:
        for a, _ in zab[1:]:
            if 0 < a / fps - r['start'] < K_STRIHU and r['end'] - a / fps > 0.3:
                r['start'] = a / fps

    oznacene = [i for i, r in enumerate(repliky) if r.get('pointa')]
    i_pointa = oznacene[-1] if oznacene else (len(repliky) - 1 if repliky else None)
    if styl != 'naraz':
        i_pointa = None
    zvuk = zvukova_pointa(film, repliky, zab, fps, T) if styl == 'naraz' else None
    if zvuk:
        if log:
            log(f'pointa beze slov: zvuk v {zvuk["zvuk_t"]} s ({zvuk["db"]} dB, skok {zvuk["skok_db"]} dB) -> naraz v {zvuk["t"]} s')

    bez_efektu, ucinne = [], []
    for i, r in enumerate(repliky):
        if r['end'] - r['start'] < MIN_REPLIKA:
            bez_efektu.append(dict(replika=r['text'], duvod='replika < 0,6 s'))
        elif r['start'] > T - 0.5:
            bez_efektu.append(dict(replika=r['text'], duvod='zacatek < 0,5 s pred koncem filmu'))
        else:
            ucinne.append(i)

    ramy = []
    posledni_zmena = -1e9

    def pridej(od, zoom, stred, nabeh, replika, duvod, z_od=1.0):
        nonlocal posledni_zmena
        if ramy and ramy[-1]['do'] is None:
            ramy[-1]['do'] = round(od, 3)
            ramy[-1].setdefault('konec', 'navazuje')
        ramy.append(dict(od=round(od, 3), do=None, zoom=zoom, z_od=z_od, nabeh=nabeh, stred=stred,
                         replika=replika, duvod=duvod))
        posledni_zmena = od

    def ukonci(do, konec):
        if ramy and ramy[-1]['do'] is None:
            ramy[-1]['do'] = round(do, 3)
            ramy[-1]['konec'] = konec

    aktivni = None
    naraz = None
    for k, i in enumerate(ucinne):
        r = repliky[i]
        fa = min(int(round(r['start'] * fps)), n - 1)
        z = zaber_v(fa)
        fb = min(int(round(r['end'] * fps)), z[1] - 1)
        je_pointa = (i == i_pointa)
        drzi = aktivni is not None and ramy and ramy[-1]['do'] is None
        if not drzi:
            stred, popis, _ = stred_v(fa, fb)
            if popis == 'zadna_tvar':
                bez_efektu.append(dict(replika=r['text'], duvod='mluvci neni v zaberu'))
                aktivni = None
                continue
            if je_pointa or r['start'] - posledni_zmena >= ROZESTUP:
                pridej(r['start'], ZOOM, stred, NABEH, r['text'], 'punch-in (' + popis + ')')
                aktivni = (r['mluvci'], stred)
            else:
                aktivni = None
        if je_pointa:
            c0 = aktivni[1] if aktivni and aktivni[0] == r['mluvci'] else stred_v(fa, fb)[0]
            c, posunut = _posun_stredu_pro_naraz(c0, W, H, fps, S)
            z_od = ramy[-1]['zoom'] if ramy and ramy[-1]['do'] is None else 1.0
            if ramy and ramy[-1]['do'] is None and ramy[-1]['od'] >= r['start'] - 1e-6:
                ramy.pop()
            pridej(r['start'], ZOOM_POINTA, c, 0.0, r['text'], 'naraz na pointe' + (' (stred posunut od kraje)' if posunut else ''), z_od)
            aktivni = (r['mluvci'], c)
            if not zvuk:
                naraz = dict(typ='naraz', t=r['start'], zablesk=ZABLESK, otres_px=round(OTRES_S * S, 1), replika=r['text'])
            else:
                ramy[-1]['duvod'] = 'ostre priblizeni na slovni pointe (naraz dostane rana)'
        dalsi = repliky[ucinne[k + 1]] if k + 1 < len(ucinne) else None
        if aktivni is None:
            continue
        konec_zaberu = z[1] / fps
        if r['end'] > konec_zaberu + 1e-6:
            ukonci(konec_zaberu, 'do_strihu')
            z2 = zaber_v(z[1])
            if r['end'] - konec_zaberu >= MIN_PRES_STRIH:
                stred2, popis2, _ = stred_v(z2[0], min(int(round(r['end'] * fps)), z2[1] - 1))
                if popis2 == 'zadna_tvar':
                    aktivni = None
                    continue
                pridej(konec_zaberu, ZOOM, stred2, 0.0, r['text'], 'replika pres strih (' + popis2 + ')', ZOOM)
                aktivni = (r['mluvci'], stred2)
                z = z2
                konec_zaberu = z[1] / fps
            else:
                aktivni = None
                continue
        if dalsi and int(round(dalsi['start'] * fps)) < z[1]:
            stejny = (dalsi['mluvci'] == r['mluvci']) or r.get('prekryv_s_dalsi')
            if stejny:
                continue
            if ucinne[k + 1] == i_pointa:
                continue
            mid = (r['end'] + dalsi['start']) / 2
            fa2 = min(int(round(dalsi['start'] * fps)), n - 1)
            fb2 = min(int(round(dalsi['end'] * fps)), z[1] - 1)
            stred2, popis2, _ = stred_v(fa2, fb2)
            if mid - posledni_zmena < ROZESTUP:
                continue
            blizko = math.hypot(stred2[0] - aktivni[1][0], stred2[1] - aktivni[1][1]) < BLIZKE_TVARE * W
            pridej(mid, 1.0 if blizko else ZOOM, stred2, 0.0, dalsi['text'],
                   'falesny strih' + (' - tvare blizko, 1,0x' if blizko else '') + f' ({popis2})', 1.0 if blizko else ZOOM)
            aktivni = (dalsi['mluvci'], stred2)
            continue
        if konec_zaberu - r['end'] >= 1.0:
            ukonci(r['end'] + DOJEZD_NAVIC, 'dojezd')
        else:
            ukonci(konec_zaberu, 'do_strihu')
        aktivni = None
    if zvuk:
        t = zvuk['t']
        if ramy and ramy[-1]['do'] is None:
            ukonci(t, 'do_strihu')
        f = min(int(round(t * fps)), n - 1)
        z = zaber_v(f)
        c0 = _stred_pohybu(sede, meritko, f, min(z[1], f + int(1.2 * fps))) or [W / 2, H / 2]
        c, posunut = _posun_stredu_pro_naraz(c0, W, H, fps, S)
        pridej(t, ZOOM_POINTA, c, 0.0, None, 'naraz na rane po posledni replice (stred na pohybu po rane)')
        konec_z = z[1] / fps
        ukonci(min(konec_z, t + 1.2, T), 'dojezd' if t + 1.2 < konec_z else 'do_strihu')
        naraz = dict(typ='naraz', t=t, zablesk=ZABLESK, otres_px=round(OTRES_S * S, 1), replika=None, zvuk=zvuk)
    if ramy and ramy[-1]['do'] is None:
        ukonci(T, 'konec_filmu')

    smyky = []
    K = max(1, min(3, int(round(SWIPE_S * fps))))
    for a, b in zab[1:]:
        t = a / fps
        if styl == 'jemny':
            break
        if styl == 'swipe':
            if any(r['start'] < t < r['end'] for r in repliky):
                continue
            pred = next(z for z in zab if z[1] == a)
            if a - pred[0] < 2 * K or b - a < 2 * K:
                continue
            if smer == 'stridat':
                znam = -1 if sum(1 for s in smyky if s['typ'] == 'swipe') % 2 == 0 else 1
            else:
                znam = 1 if smer == 'vlevo' else -1
            smyky.append(dict(typ='swipe', t=round(t, 3), strih_snimek=a, snimku=K, smer=znam))
            continue
        if any(r['start'] - SMYK_OD_RECI < t < r['end'] + SMYK_OD_RECI for r in repliky):
            continue
        if smyky and t - smyky[-1]['t'] < 1.0:
            continue
        if naraz and abs(t - naraz['t']) < NARAZ_OD_SMYKU:
            continue
        smyky.append(dict(typ='smyk', t=round(t, 3), strih_snimek=a, sila_px=round(SMYK_S * S, 1)))

    U = [dict(typ='ram', **{k: v for k, v in r.items()}) for r in ramy]
    if naraz:
        U.append(naraz)
    U += smyky
    return dict(verze='PocketAkcniStrih_v1', styl=styl, smer=smer, film=film, W=W, H=H, S=S, fps=fps, fps_zlomek=info['fps_zlomek'],
                snimku=n, zabery=zab, ochrana_reci=guard, udalosti=U, bez_efektu=bez_efektu,
                pointa=('(zvuk po posledni replice)' if zvuk else (repliky[i_pointa]['text'] if i_pointa is not None else None)),
                mluvci=plan.get('mluvci'))



def parametry(E, i):
    fps, W, H, S = E['fps'], E['W'], E['H'], E['S']
    t = i / fps
    z, c, dx, dy, rot, fl, whip = 1.0, [W / 2, H / 2], 0.0, 0.0, 0.0, 0.0, 0.0
    for u in E['udalosti']:
        if u['typ'] != 'ram':
            continue
        konec = u['do'] + (DOJEZD if u.get('konec') == 'dojezd' else 0.0)
        if u['od'] <= t < konec:
            if t < u['do']:
                z = u['zoom'] if u['nabeh'] <= 0 else u['z_od'] + (u['zoom'] - u['z_od']) * ease((t - u['od']) / u['nabeh'])
            else:
                z = 1 + (u['zoom'] - 1) * (1 - ease((t - u['do']) / DOJEZD))
            c = u['stred']
    for u in E['udalosti']:
        if u['typ'] == 'naraz':
            a, b, r_, f_ = _naraz_param(u, t, S)
            dx, dy, rot, fl = dx + a, dy + b, rot + r_, max(fl, f_)
        elif u['typ'] == 'smyk':
            d = i - u['strih_snimek'] + 0.5
            if abs(d) < 3.5:
                whip = math.copysign(u['sila_px'] * (1 - abs(d) / 3.5), d)
    if abs(whip) > 0.5:
        posun = abs(whip) * 0.6
        okraj = min(c[0], W - 1 - c[0])
        if okraj < W * 0.25:
            c = [W / 2, c[1]]
            okraj = W / 2 - 0.5
        z = max(z, 1 + (posun + 1) / okraj)
        dx += -whip * 0.6
    return z, c, dx, dy, rot, fl, whip



def _transformuj(plane, M, w, h, flags=cv2.INTER_LANCZOS4):
    return cv2.warpAffine(plane, M, (w, h), flags=flags, borderMode=cv2.BORDER_REFLECT101)


def render(E, docasny, log=None, crf=None):
    W, H, n = E['W'], E['H'], E['snimku']
    if W % 2 or H % 2:
        raise PostprodukceChyba('Akcni strih potrebuje sudy rozmer videa.')
    ff, _ = najdi_ffmpeg()
    cv2.setNumThreads(_vlakna())
    vel = W * H * 3 // 2
    dec = subprocess.Popen([ff, '-v', 'error', '-i', E['film'], '-map', '0:v:0', '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-'],
                           stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, creationflags=CREATIONFLAGS)
    enc = subprocess.Popen([ff, '-v', 'error', '-n', '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-s', f'{W}x{H}',
                            '-r', E['fps_zlomek'], '-i', '-', '-i', E['film'], '-map', '0:v:0', '-map', '1:a:0?']
                           + (X264 if crf is None else ['-c:v', 'libx264', '-crf', str(crf)] + X264[4:])
                           + ['-c:a', 'copy', '-threads', str(_vlakna()), docasny],
                           stdin=subprocess.PIPE, stderr=subprocess.PIPE, creationflags=CREATIONFLAGS)
    zaznam = []
    surove = {}
    hotove = {}
    swipe = {}
    for s in E['udalosti']:
        if s['typ'] == 'swipe':
            a, K = s['strih_snimek'], s['snimku']
            for j in range(a - K, a + K):
                swipe[j] = (s, (j - (a - K) + 0.5) / (2 * K))
    precteno = [0]

    def cti(j):
        while precteno[0] <= j:
            buf = dec.stdout.read(vel)
            if len(buf) < vel:
                raise PostprodukceChyba(f'Nelze precist snimek {precteno[0]} z {n}.')
            surove[precteno[0]] = buf
            precteno[0] += 1
        return surove[j]

    def zpracuj(j):
        if j in hotove:
            return hotove[j]
        buf = cti(j)
        z, c, dx, dy, rot, fl, whip = parametry(E, j)
        M = _matice(z, c, dx, dy, rot)
        identita = not (abs(z - 1) > 1e-6 or dx or dy or rot or abs(whip) > 0.5 or fl > 0.01)
        y = np.frombuffer(buf, np.uint8, W * H).reshape(H, W)
        u = np.frombuffer(buf, np.uint8, W * H // 4, W * H).reshape(H // 2, W // 2)
        v = np.frombuffer(buf, np.uint8, W * H // 4, W * H * 5 // 4).reshape(H // 2, W // 2)
        if not identita:
            Mc = M.copy()
            Mc[:, 2] /= 2.0
            y = _transformuj(y, M, W, H)
            u = _transformuj(u, Mc, W // 2, H // 2)
            v = _transformuj(v, Mc, W // 2, H // 2)
            if abs(whip) > 0.5:
                L = int(abs(whip)) | 1
                Lc = max(1, int(abs(whip) / 2)) | 1
                y = cv2.filter2D(y, -1, np.full((1, L), 1.0 / L, np.float32), borderType=cv2.BORDER_REFLECT101)
                u = cv2.filter2D(u, -1, np.full((1, Lc), 1.0 / Lc, np.float32), borderType=cv2.BORDER_REFLECT101)
                v = cv2.filter2D(v, -1, np.full((1, Lc), 1.0 / Lc, np.float32), borderType=cv2.BORDER_REFLECT101)
            if fl > 0.01:
                y = cv2.addWeighted(y, 1 - fl, np.full_like(y, 235), fl, 0)
                u = cv2.addWeighted(u, 1 - fl, np.full_like(u, 128), fl, 0)
                v = cv2.addWeighted(v, 1 - fl, np.full_like(v, 128), fl, 0)
        hotove[j] = (y, u, v, dict(zoom=round(float(z), 4), M=np.round(M, 5).tolist(), identita=identita,
                                   zablesk=round(fl, 3), smyk=round(whip, 1)))
        return hotove[j]

    def posun(rovina, d):
        out = np.zeros_like(rovina)
        w = rovina.shape[1]
        if d >= 0:
            out[:, d:] = rovina[:, :w - d]
        else:
            out[:, :w + d] = rovina[:, -d:]
        return out

    def slozeny(j):
        s, p = swipe[j]
        a, K, znam = s['strih_snimek'], s['snimku'], s['smer']
        stary = zpracuj(min(j, a - 1))
        novy = zpracuj(max(j, a))
        e = lambda x: x * x * (3 - 2 * x)
        sx = int(round(e(p) * W)) & ~1
        rychlost = W * 6 * p * (1 - p) / (2 * K)
        roviny = []
        for k, (ro, rn) in enumerate(zip(stary[:3], novy[:3])):
            d = sx if k == 0 else sx // 2
            w = ro.shape[1]
            if znam < 0:
                r = posun(ro, -d) + posun(rn, w - d)
            else:
                r = posun(ro, d) + posun(rn, d - w)
            L = int(min(rychlost * SWIPE_ROZMAZ, W * SWIPE_ROZMAZ_MAX) / (1 if k == 0 else 2)) | 1
            if L > 1:
                r = cv2.filter2D(r, -1, np.full((1, L), 1.0 / L, np.float32), borderType=cv2.BORDER_REFLECT101)
            roviny.append(r)
        info = dict(zpracuj(j)[3])
        info.update(identita=False, swipe=round(e(p), 3))
        return roviny[0], roviny[1], roviny[2], info

    try:
        for i in range(n):
            if i % 24 == 0 and preruseno():
                raise PostprodukceChyba('Akcni strih: zastaveno uzivatelem')
            y, u, v, info = slozeny(i) if i in swipe else zpracuj(i)
            enc.stdin.write(y.tobytes() + u.tobytes() + v.tobytes())
            zaznam.append(dict(i=i, zdroj=i, **info))
            for j in [j for j in surove if j < i - 3]:
                del surove[j]
            for j in [j for j in hotove if j < i - 3]:
                del hotove[j]
        enc.stdin.close()
        err = enc.stderr.read().decode('utf-8', 'replace')
        enc.wait(timeout=300)
        if enc.returncode != 0:
            raise PostprodukceChyba('ffmpeg selhal: ' + err[-800:])
    except BaseException:
        for p in (enc, dec):
            try:
                p.kill()
                p.wait(timeout=15)
            except Exception:
                pass
        if os.path.exists(docasny):
            os.remove(docasny)
        raise
    finally:
        try:
            dec.kill()
            dec.wait(timeout=15)
        except Exception:
            pass
    return zaznam



def _psnr_tichych(E, vystup, tiche):
    ff, _ = najdi_ffmpeg()
    W, H = E['W'], E['H']
    chtene = set(i for a, b in tiche for i in range(a + 3, b - 3))
    if not chtene:
        return None, 0
    vel = W * H * 3 // 2
    pa = subprocess.Popen([ff, '-v', 'error', '-i', E['film'], '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-'],
                          stdout=subprocess.PIPE, creationflags=CREATIONFLAGS)
    pb = subprocess.Popen([ff, '-v', 'error', '-i', vystup, '-f', 'rawvideo', '-pix_fmt', 'yuv420p', '-'],
                          stdout=subprocess.PIPE, creationflags=CREATIONFLAGS)
    nejhorsi = 99.0
    try:
        for i in range(E['snimku']):
            a, b = pa.stdout.read(vel), pb.stdout.read(vel)
            if len(a) < vel or len(b) < vel:
                break
            if i in chtene:
                x = np.frombuffer(a, np.uint8, W * H).astype(np.float32)
                y = np.frombuffer(b, np.uint8, W * H).astype(np.float32)
                mse = float(np.mean((x - y) ** 2))
                nejhorsi = min(nejhorsi, 99.0 if mse == 0 else 10 * math.log10(255 ** 2 / mse))
    finally:
        for p in (pa, pb):
            p.kill()
            p.wait()
    return round(nejhorsi, 2), len(chtene)


def kontroly_akce(E, zaznam, docasny):
    fps, W, H = E['fps'], E['W'], E['H']
    k = []
    v_reci = [i for i in range(E['snimku']) if any(a <= i / fps < b for a, b in E['ochrana_reci'])]
    k.append(('casova mapa v ochrane reci identicka', all(zaznam[i]['zdroj'] == i for i in v_reci), f'{len(v_reci)} snimku'))
    tiche = [z for z in E['zabery'] if not any(a < z[1] / fps and z[0] / fps < b for a, b in E['ochrana_reci'])]
    rany = [u['t'] for u in E['udalosti'] if u['typ'] == 'naraz' and u.get('zvuk')]
    tiche = [z for z in tiche if not any(z[0] / fps - 1e-6 <= t < z[1] / fps for t in rany)]
    neid = [s['i'] for a, b in tiche for s in zaznam[a + 3:b - 3] if not s['identita']]
    k.append(('tiche zabery bez efektu (krome 3 krajnich snimku)', not neid,
              f'{len(tiche)} tichych zaberu' + (f', efekt ve snimcich {neid[:5]}' if neid else '')))
    psnr, poc = _psnr_tichych(E, docasny, tiche)
    k.append(('tiche zabery PSNR >= 45 dB', psnr is None or psnr >= 45.0,
              'zadny tichy zaber' if psnr is None else f'nejhorsi {psnr} dB z {poc} snimku'))
    nar = [u for u in E['udalosti'] if u['typ'] == 'naraz']
    k.append(('nejvys 1 naraz', len(nar) <= 1, f'{len(nar)}'))
    zabl = [s['i'] for s in zaznam if s['zablesk'] > 0.3]
    max_s = 0
    if zabl:
        zac = [i for i in zabl if i - 1 not in zabl]
        max_s = max(sum(1 for j in zac if a <= j < a + fps) for a in zac)
    k.append(('<= 3 zablesky za sekundu', max_s <= 3, f'max {max_s}/s'))
    mimo = [s['i'] for s in zaznam if not s['identita'] and not _vyrez_uvnitr(s['M'], W, H)]
    k.append(('vyrez lezi uvnitr snimku', not mimo, f'mimo: {mimo[:5]}' if mimo else 'vsech snimku'))
    zak = [u['typ'] for u in E['udalosti'] if u['typ'] in ('beat_puls', 'rampa', 'zmrazeni')]
    k.append(('zadne pulzy, rampy, zmrazeni', not zak, ','.join(zak)))
    return k, tiche, psnr



def _posun_na_rec(plan, plan_json, video, log=None):
    try:
        raw = json.loads((plan_json or '').lstrip('﻿'))
        if isinstance(raw, dict) and isinstance(raw.get('planDialogu'), (dict, str)):
            raw = raw['planDialogu'] if isinstance(raw['planDialogu'], dict) else json.loads(raw['planDialogu'])
    except (ValueError, TypeError):
        raw = {}
    if isinstance(raw, dict) and raw.get('digital_human'):
        return 0
    from . import casovani_v2
    try:
        lines = casovani_v2.casy_plan_a_zvuk(plan['repliky'], video, log=log)
    except Exception as e:
        if log:
            log(f'posun replik na rec preskocen: {e}')
        return 0
    n = 0
    for r, L in zip(plan['repliky'], lines):
        if abs(L['start'] - r['start']) > 0.01 or abs(L['end'] - r['end']) > 0.01:
            n += 1
        r['start'], r['end'] = L['start'], L['end']
    if log:
        log(f'repliky posunute na rec: {n} z {len(lines)}')
    return n


def vyrob_akcni_strih(video, plan_json, vystupni_slozka=None, log=print, ulozit_edl=True, styl='naraz', smer='vlevo'):
    t0 = time.time()
    if not os.path.isfile(video):
        raise PostprodukceChyba(f'Video neexistuje: {video}')
    md5_pred = md5_souboru(video)
    info = sonda(video)
    over_ram(4.0 + info['snimku'] * 0.25 / 1024, 'Akcni strih')
    plan = nacti_plan(plan_json, info['delka'])
    if not plan['repliky']:
        raise PostprodukceChyba('Plan replik je prazdny - akcni strih stavi na replikach.')
    plan['posun_na_rec'] = _posun_na_rec(plan, plan_json, video, log)
    vystup = vystupni_cesta(video, KROK, vystupni_slozka)
    docasny = vystup + '.castecny.mp4'
    if log:
        log('Hledam strihy a tvare')
    E = edl(video, plan, log=log, styl=styl, smer=smer)
    t1 = time.time()
    if log:
        log('Strihám')
    zaznam = render(E, docasny, log=log)
    t2 = time.time()
    if log:
        log('Kontroluji')
    navic, tiche, psnr = kontroly_akce(E, zaznam, docasny)
    for crf in (13, 10):
        if psnr is None or psnr >= 45.0:
            break
        if log:
            log(f'tiche zabery {psnr} dB, ukladam znovu s crf {crf}')
        os.remove(docasny)
        zaznam = render(E, docasny, log=log, crf=crf)
        navic, tiche, psnr = kontroly_akce(E, zaznam, docasny)
    kontroly = akceptacni_kontroly(video, docasny, md5_pred, info, navic)
    vyhodnot(kontroly, docasny, 'Akcni strih')
    if os.path.exists(vystup):
        vystup = vystupni_cesta(video, KROK, vystupni_slozka)
    os.replace(docasny, vystup)
    E['vystup'] = vystup
    E['casy_s'] = dict(analyza=round(t1 - t0, 1), render=round(t2 - t1, 1), celkem=round(time.time() - t0, 1))
    E['kontroly'] = kontroly
    E['tiche_zabery'] = tiche
    E['prosel'] = True
    if ulozit_edl:
        ef = os.path.splitext(vystup)[0] + '_edl.json'
        if not os.path.exists(ef):
            with open(ef, 'w', encoding='utf-8') as f:
                json.dump(dict(E, snimky=zaznam), f, ensure_ascii=False, indent=0)
            E['edl_soubor'] = ef
    return E
