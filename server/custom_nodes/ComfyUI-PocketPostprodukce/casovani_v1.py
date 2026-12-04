
import re

import numpy as np

from .spolecne_v1 import PostprodukceChyba, nacti_zvuk_mono

SR = 16000
HOP = 0.01
WIN = 0.02
OKNO_HLEDANI = 0.15
PREDSTIH_SLOVA = 0.05
MIN_PAUZA = 0.12
MIN_SLOVO = 0.08

SAMOHLASKY = set('aeiouyáéíóúůýěäöü')
SOUHLASKY_SLABICNE = set('rl')


def slabiky(slovo):
    s = re.sub(r'[^\w]', '', slovo.lower())
    if not s:
        return 0
    n, predchozi = 0, False
    for c in s:
        v = c in SAMOHLASKY
        if v and not predchozi:
            n += 1
        predchozi = v
    if n == 0 and any(c in SOUHLASKY_SLABICNE for c in s) and len(s) > 1:
        n = 1
    if n == 0 and any(c.isdigit() for c in s):
        n = max(1, len(s))
    return max(n, 1) if len(s) > 1 else max(n, 0)


def vaha(slovo):
    pismena = len(re.sub(r'[^\w]', '', slovo))
    return 1.0 * max(slabiky(slovo), 1) + 0.1 * pismena


def pauza_za(slovo):
    s = slovo.rstrip('"\'“”»«)')
    if s.endswith(('.', '?', '!', '…')):
        return 0.6
    if s.endswith((',', ';', ':', '–', '-')):
        return 0.3
    return 0.0




def obalka_db(pcm):
    hop, win = int(HOP * SR), int(WIN * SR)
    if len(pcm) < win:
        return np.zeros(0)
    n = 1 + (len(pcm) - win) // hop
    c = np.concatenate([[0.0], np.cumsum(pcm.astype(np.float64) ** 2)])
    i0 = np.arange(n) * hop
    p = (c[i0 + win] - c[i0]) / win
    return 10 * np.log10(p + 1e-12)


def _znele(env, a, b, prah_rel=-28.0, prah_abs=-50.0):
    a, b = max(0, a), min(len(env), b)
    if b - a < 3:
        return a, np.zeros(0, bool)
    e = env[a:b]
    prah = max(float(np.percentile(e, 98)) + prah_rel, prah_abs)
    m = e > prah

    mez = int(MIN_PAUZA / HOP)
    i = 0
    while i < len(m):
        if not m[i]:
            j = i
            while j < len(m) and not m[j]:
                j += 1
            if 0 < i and j < len(m) and j - i < mez:
                m[i:j] = True
            i = j
        else:
            i += 1

    kr = int(0.05 / HOP)
    i = 0
    while i < len(m):
        if m[i]:
            j = i
            while j < len(m) and m[j]:
                j += 1
            if j - i < kr:
                m[i:j] = False
            i = j
        else:
            i += 1
    return a, m




def _rozloz(slova, t0, t1, cas_znely=None):
    vahy = [vaha(w) for w in slova]
    celkem = sum(vahy) + sum(pauza_za(w) * 0.5 for w in slova[:-1]) if cas_znely is None else sum(vahy)
    out, acc = [], 0.0
    for k, (w, v) in enumerate(zip(slova, vahy)):
        a, b = acc / celkem, (acc + v) / celkem
        acc += v
        if cas_znely is None and k < len(slova) - 1:
            acc += pauza_za(w) * 0.5
        out.append([w, a, b])
    if cas_znely is None:
        return [dict(text=w, t0=t0 + (t1 - t0) * a, t1=t0 + (t1 - t0) * b) for w, a, b in out]
    ts, kum = cas_znely
    tot = kum[-1]
    res = []
    for w, a, b in out:

        i0 = min(int(np.searchsorted(kum, a * tot, side='right')), len(ts) - 1)
        i1 = min(int(np.searchsorted(kum, b * tot, side='left')), len(ts) - 1)
        res.append(dict(text=w, t0=float(ts[max(0, i0 - 1)] if a > 0 else ts[0]), t1=float(ts[i1])))
    return res


def _uklid(slova, t0, t1):
    for w in slova:
        w['t0'] = round(min(max(w['t0'], t0), t1), 3)
        w['t1'] = round(min(max(w['t1'], w['t0'] + MIN_SLOVO), t1 if t1 > w['t0'] else w['t0'] + MIN_SLOVO), 3)
    for a, b in zip(slova, slova[1:]):
        if b['t0'] < a['t0']:
            b['t0'] = a['t0']
        if a['t1'] > b['t0'] and b['t0'] > a['t0']:
            a['t1'] = b['t0']
    return slova


def casy_jen_plan(repliky):
    out = []
    for r in repliky:
        sl = r['text'].split()
        w = _uklid(_rozloz(sl, r['start'], r['end']), r['start'], r['end'])
        out.append(dict(r, words=w, zdroj_casu='plan'))
    return out


def casy_plan_a_zvuk(repliky, video, log=None):
    pcm = nacti_zvuk_mono(video, SR)
    if pcm.size == 0:
        if log:
            log('video nema zvuk -> casy jen z planu')
        return casy_jen_plan(repliky)
    env = obalka_db(pcm)
    out = []
    for i, r in enumerate(repliky):
        lo = r['start'] - OKNO_HLEDANI
        hi = r['end'] + OKNO_HLEDANI
        if i > 0:
            lo = max(lo, repliky[i - 1]['end'])
        if i + 1 < len(repliky):
            hi = min(hi, repliky[i + 1]['start'])
        lo, hi = max(0.0, lo), max(lo + 0.1, hi)
        a, m = _znele(env, int(lo / HOP), int(hi / HOP) + 1)
        sl = r['text'].split()
        if m.size == 0 or m.sum() * HOP < 0.25 * (r['end'] - r['start']):

            w = _uklid(_rozloz(sl, r['start'], r['end']), r['start'], r['end'])
            out.append(dict(r, words=w, zdroj_casu='plan'))
            continue
        idx = np.nonzero(m)[0]
        s0 = (a + idx[0]) * HOP + WIN / 2 - 0.02
        s1 = (a + idx[-1]) * HOP + WIN / 2 + 0.02
        ts = (a + np.arange(idx[0], idx[-1] + 2)) * HOP + WIN / 2
        mm = np.concatenate([m[idx[0]:idx[-1] + 1], [False]]).astype(np.float64)
        kum = np.concatenate([[0.0], np.cumsum(mm[:-1])]) * HOP
        w = _uklid(_rozloz(sl, s0, s1, (ts, kum)), s0, s1)
        out.append(dict(r, start=round(s0, 3), end=round(s1, 3), words=w, zdroj_casu='plan+zvuk',
                        posun_nastupu=round(s0 - r['start'], 3), posun_konce=round(s1 - r['end'], 3)))
    return out




def spocitej(repliky, rezim, zvuk_cesta, log=None):
    if not repliky:
        raise PostprodukceChyba('Plan replik je prazdny - neni z ceho delat titulky.')
    if rezim == 'plan_a_zvuk' and zvuk_cesta:
        out = casy_plan_a_zvuk(repliky, zvuk_cesta, log=log)
    else:
        out = casy_jen_plan(repliky)
    for L in out:
        for w in L['words']:
            w['t0'] = round(max(0.0, w['t0'] - PREDSTIH_SLOVA), 3)
    return out
