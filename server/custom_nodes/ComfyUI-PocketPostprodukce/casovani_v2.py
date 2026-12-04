
import numpy as np

from .casovani_v1 import (HOP, MIN_PAUZA, OKNO_HLEDANI, PREDSTIH_SLOVA, SR, WIN, _rozloz, _uklid, _znele,
                          obalka_db)
from .spolecne_v1 import PostprodukceChyba, nacti_zvuk_mono

HLEDANI_PRED = 1.5
HLEDANI_ZA = 3.0
ZLEPSENI_MIN = 0.20
POKRYTI_MIN = 0.50
POKUTA_POSUNU = 0.02
VAD_OKRAJ = 0.10
HRANICE_DALSI = 0.30


def maska_reci(pcm, n):
    try:
        from faster_whisper.vad import VadOptions, get_speech_timestamps
        ts = get_speech_timestamps(pcm.astype(np.float32), VadOptions(
            threshold=0.5, min_speech_duration_ms=120, min_silence_duration_ms=100, speech_pad_ms=30), SR)
        m = np.zeros(n, bool)
        for t in ts:
            a = int(t['start'] / SR / HOP)
            b = int(np.ceil(t['end'] / SR / HOP))
            m[max(0, a):min(n, b)] = True
        return m, 'vad'
    except Exception:
        pass
    env = obalka_db(pcm)[:n]
    if env.size == 0:
        return np.zeros(n, bool), 'energie'
    prah = max(float(np.percentile(env, 98)) - 28.0, -50.0)
    m = np.zeros(n, bool)
    m[:env.size] = env > prah
    return m, 'energie'


def _pokryti(kum, a, b):
    a, b = max(0, a), min(len(kum) - 1, b)
    if b <= a:
        return 0.0
    return float(kum[b] - kum[a]) / (b - a)


def najdi_posun(maska, start, end, nejdriv, nejpozdeji_konec=None):
    n = len(maska)
    kum = np.concatenate([[0], np.cumsum(maska)])
    a0, b0 = int(round(start / HOP)), int(round(end / HOP))
    nyni = _pokryti(kum, a0, b0)
    nejlepsi, skore_max = 0.0, nyni
    for k in range(int(-HLEDANI_PRED / HOP), int(HLEDANI_ZA / HOP) + 1):
        d = k * HOP
        if start + d < max(0.0, nejdriv) - 1e-9 or b0 + k > n:
            continue
        if nejpozdeji_konec is not None and end + d > nejpozdeji_konec + 1e-9:
            continue
        skore = _pokryti(kum, a0 + k, b0 + k) - POKUTA_POSUNU * abs(d)
        if skore > skore_max + 1e-9:
            nejlepsi, skore_max = d, skore
    p_nej = _pokryti(kum, a0 + int(round(nejlepsi / HOP)), b0 + int(round(nejlepsi / HOP)))
    if nejlepsi != 0.0 and p_nej >= POKRYTI_MIN and p_nej >= nyni + ZLEPSENI_MIN:
        return round(nejlepsi, 3), nyni, p_nej
    return 0.0, nyni, nyni


def _rucne(r):
    w = _uklid(_rozloz(r['text'].split(), r['start'], r['end']), r['start'], r['end'])
    return dict(r, words=w, zdroj_casu='rucne')


def _plan(r):
    w = _uklid(_rozloz(r['text'].split(), r['start'], r['end']), r['start'], r['end'])
    return dict(r, words=w, zdroj_casu='plan')


def casy_plan_a_zvuk(repliky, video, log=None):
    pcm = nacti_zvuk_mono(video, SR)
    if pcm.size == 0:
        if log:
            log('video nema zvuk -> casy jen z planu')
        return [_rucne(r) if r.get('pevny') else _plan(r) for r in repliky]
    env = obalka_db(pcm)
    maska, zdroj_masky = maska_reci(pcm, len(env))
    if log:
        log(f'maska reci: {zdroj_masky}, {maska.sum() * HOP:.1f} s reci')
    vad_siroka = maska.copy()
    r_ok = int(VAD_OKRAJ / HOP)
    if r_ok > 0 and maska.any():
        kum = np.concatenate([[0], np.cumsum(maska)])
        i = np.arange(len(maska))
        vad_siroka = (kum[np.minimum(len(maska), i + r_ok + 1)] - kum[np.maximum(0, i - r_ok)]) > 0


    posuny, konec_predchozi = [], 0.0
    for i, r in enumerate(repliky):
        if r.get('pevny'):
            posuny.append((0.0, None, None))
            konec_predchozi = r['end']
            continue

        dalsi = repliky[i + 1]['start'] + HRANICE_DALSI if i + 1 < len(repliky) else None
        d, p0, p1 = najdi_posun(maska, r['start'], r['end'], konec_predchozi - 0.05, dalsi)
        posuny.append((d, p0, p1))
        konec_predchozi = r['end'] + d


    out = []
    for i, r in enumerate(repliky):
        if r.get('pevny'):
            out.append(_rucne(r))
            continue
        d = posuny[i][0]
        s, e = r['start'] + d, r['end'] + d
        lo, hi = s - OKNO_HLEDANI, e + OKNO_HLEDANI
        if i > 0:
            lo = max(lo, repliky[i - 1]['end'] + posuny[i - 1][0])
        if i + 1 < len(repliky):
            hi = min(hi, repliky[i + 1]['start'] + posuny[i + 1][0])
        lo, hi = max(0.0, lo), max(lo + 0.1, hi)
        a, m = _znele(env, int(lo / HOP), int(hi / HOP) + 1)
        if m.size:
            m = m & vad_siroka[a:a + m.size]
        sl = r['text'].split()
        posun_info = dict(posun_planu=d, pokryti_reci=[round(posuny[i][1], 2), round(posuny[i][2], 2)])
        if m.size == 0 or m.sum() * HOP < 0.25 * (e - s):
            r2 = dict(r, start=round(s, 3), end=round(e, 3))
            w = _uklid(_rozloz(sl, r2['start'], r2['end']), r2['start'], r2['end'])
            out.append(dict(r2, words=w, zdroj_casu='plan' if d == 0 else 'plan+posun', **posun_info))
            continue
        idx = np.nonzero(m)[0]
        s0 = (a + idx[0]) * HOP + WIN / 2 - 0.02
        s1 = (a + idx[-1]) * HOP + WIN / 2 + 0.02
        ts = (a + np.arange(idx[0], idx[-1] + 2)) * HOP + WIN / 2
        mm = np.concatenate([m[idx[0]:idx[-1] + 1], [False]]).astype(np.float64)
        kum = np.concatenate([[0.0], np.cumsum(mm[:-1])]) * HOP
        w = _uklid(_rozloz(sl, s0, s1, (ts, kum)), s0, s1)
        out.append(dict(r, start=round(s0, 3), end=round(s1, 3), words=w, zdroj_casu='plan+zvuk',
                        posun_nastupu=round(s0 - r['start'], 3), posun_konce=round(s1 - r['end'], 3),
                        maska_reci=zdroj_masky, **posun_info))
    return out


def spocitej(repliky, rezim, zvuk_cesta, log=None):
    if not repliky:
        raise PostprodukceChyba('Plan replik je prazdny - neni z ceho delat titulky.')
    if rezim == 'plan_a_zvuk' and zvuk_cesta:
        out = casy_plan_a_zvuk(repliky, zvuk_cesta, log=log)
    else:
        out = [_rucne(r) if r.get('pevny') else _plan(r) for r in repliky]
    for L in out:
        if L.get('zdroj_casu') == 'rucne':
            continue
        for w in L['words']:
            w['t0'] = round(max(0.0, w['t0'] - PREDSTIH_SLOVA), 3)
    return out


def casy_replik(lines):
    return [dict(text=L['text'], od=round(L['words'][0]['t0'] if L['words'] else L['start'], 3),
                 do=round(L['words'][-1]['t1'] if L['words'] else L['end'], 3), zdroj=L.get('zdroj_casu', ''))
            for L in lines]
