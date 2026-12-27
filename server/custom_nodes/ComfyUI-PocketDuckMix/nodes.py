import json
import math

import numpy as np
import torch
from scipy.ndimage import minimum_filter1d, uniform_filter1d
from scipy.signal import lfilter, resample_poly

VERZE = 'DialogueDuckMix_v1'

P = dict(
    frame_s=0.02, vad_rel_db=-35.0, vad_abs_db=-55.0, min_rec_s=0.15,
    hold_s=0.7, pre_s=0.25, post_s=0.35,
    mezi_replikami_db=-9.0, bez_reci_db=-5.0, dlouha_pauza_s=3.0,
    dolu_s=0.15, nahoru_s=0.5, lokalni_s=0.4, strop_db=3.0, podlaha_db=12.0,
    tolerance_db=2.0, max_kol=4,
    limiter_okno_s=0.01,
    limiter_max_db=3.0,
    nabeh_pod_db=8.0, nabeh_max_s=20.0,
    lupanec_prah=20.0, lupanec_abs=0.02,
)


def lupance(x, sr, prah=None):
    prah = P['lupanec_prah'] if prah is None else prah
    if x.size < 2:
        return []
    d = np.abs(np.diff(x))
    ok = uniform_filter1d(d, max(1, int(0.02 * sr)), mode='nearest') + 1e-6
    i = np.where((d > prah * ok) & (d > P['lupanec_abs']))[0]
    out = []
    for k in i:
        if not out or k - out[-1] > 0.03 * sr:
            out.append(int(k))
    return [k / sr for k in out]


def _db(power):
    return 10.0 * math.log10(max(float(power), 1e-24))


def _power(x):
    return float(np.mean(np.square(x))) if x.size else 0.0



def _k_filtr(sr):
    def shelf(G, Q, fc):
        A = 10 ** (G / 40.0); w0 = 2 * math.pi * fc / sr; al = math.sin(w0) / (2 * Q); c = math.cos(w0); s = 2 * math.sqrt(A) * al
        b = [A * ((A + 1) + (A - 1) * c + s), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - s)]
        a = [(A + 1) - (A - 1) * c + s, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - s]
        return np.array(b) / a[0], np.array(a) / a[0]

    def hp(Q, fc):
        w0 = 2 * math.pi * fc / sr; al = math.sin(w0) / (2 * Q); c = math.cos(w0)
        b = [(1 + c) / 2, -(1 + c), (1 + c) / 2]
        a = [1 + al, -2 * c, 1 - al]
        return np.array(b) / a[0], np.array(a) / a[0]

    return shelf(4.0, 1 / math.sqrt(2), 1500.0), hp(0.5, 38.0)


def lufs(x, sr):
    if x.shape[-1] < int(0.4 * sr):
        return -70.0
    (b1, a1), (b2, a2) = _k_filtr(sr)
    y = lfilter(b2, a2, lfilter(b1, a1, x, axis=-1), axis=-1)
    blok, krok = int(0.4 * sr), int(0.1 * sr)
    c = np.concatenate([np.zeros((y.shape[0], 1)), np.cumsum(np.square(y), axis=-1)], axis=-1)
    zacatky = np.arange(0, y.shape[-1] - blok + 1, krok)
    z = (c[:, zacatky + blok] - c[:, zacatky]) / blok
    zs = z.sum(axis=0)
    l = -0.691 + 10 * np.log10(np.maximum(zs, 1e-24))
    m = l > -70.0
    if not m.any():
        return -70.0
    rel = -0.691 + 10 * math.log10(zs[m].mean()) - 10.0
    m &= l > rel
    if not m.any():
        return -70.0
    return -0.691 + 10 * math.log10(zs[m].mean())


def _spicky_tp(x):
    n = x.shape[-1]
    o = np.abs(resample_poly(x, 4, 1, axis=-1))[:, :4 * n]
    return o.reshape(x.shape[0], n, 4).max(axis=2).max(axis=0)


def true_peak_db(x):
    if x.size == 0:
        return -120.0
    return 20 * math.log10(max(float(_spicky_tp(x).max()), 1e-12))


def _limiter_gain(x, sr, strop_db):
    pk = _spicky_tp(x)
    strop = 10 ** (strop_db / 20)
    req = np.minimum(1.0, strop / np.maximum(pk, 1e-12))
    if req.min() >= 1.0:
        return np.ones_like(req)
    w = int(P['limiter_okno_s'] * sr) | 1
    return np.minimum(uniform_filter1d(minimum_filter1d(req, w, mode='nearest'), w, mode='nearest'), 1.0)



def vad(power_mono, sr):
    f = max(1, int(P['frame_s'] * sr)); n = len(power_mono) // f
    if n == 0:
        return []
    e = 10 * np.log10(power_mono[:n * f].reshape(n, f).mean(axis=1) + 1e-24)
    thr = max(float(e.max()) + P['vad_rel_db'], P['vad_abs_db'])
    on = np.concatenate([[False], e > thr, [False]])
    d = np.diff(on.astype(np.int8))
    zac, kon = np.where(d == 1)[0], np.where(d == -1)[0]
    out = []
    for a, b in zip(zac * f / sr, kon * f / sr):
        if out and a - out[-1][1] < P['hold_s']:
            out[-1][1] = b
        else:
            out.append([a, b])
    return [(float(a), float(b)) for a, b in out if b - a >= P['min_rec_s']]


def _rampy(g_db, sr):
    n = len(g_db)
    h = max(1, sr // 200)
    gc = g_db[::h]
    a_dn = math.exp(-h / (P['dolu_s'] * sr / 3)); a_up = math.exp(-h / (P['nahoru_s'] * sr / 3))
    gs = np.empty(len(gc)); y = float(gc[0])
    for i, x in enumerate(gc):
        a = a_dn if x < y else a_up
        y = a * y + (1 - a) * float(x); gs[i] = y
    return np.interp(np.arange(n), np.arange(len(gc)) * h, gs)


def bez_ticheho_nabehu(mus, sr, n):
    navic = min(mus.shape[-1] - n, int(P['nabeh_max_s'] * sr))
    k = int(0.5 * sr)
    if navic < k or n < k:
        return mus, 0.0
    m = (mus.shape[-1] // k) * k
    e = 10 * np.log10(np.mean(np.square(mus[:, :m]), axis=0).reshape(-1, k).mean(axis=1) + 1e-12)
    prah = float(np.median(e)) - P['nabeh_pod_db']
    i = int(np.argmax(e >= prah))
    od = min(i * k, navic)
    return (mus[:, od:], od / sr) if od > 0 else (mus, 0.0)


def smichej(dlg, mus, sr, pod_reci_db=20.0, fade_in_s=0.5, fade_out_s=2.0, cil_lufs=-14.0, tp_db=-1.0):
    n = dlg.shape[-1]
    T = n / sr
    mus, nabeh_s = bez_ticheho_nabehu(mus, sr, n)
    puvodni_delka_hudby = mus.shape[-1]
    if mus.shape[-1] >= n:
        mus = mus[:, :n]
    else:
        mus = np.pad(mus, ((0, 0), (0, n - mus.shape[-1])))
    C = max(dlg.shape[0], mus.shape[0])
    if dlg.shape[0] < C:
        dlg = np.repeat(dlg[:1], C, axis=0)
    if mus.shape[0] < C:
        mus = np.repeat(mus[:1], C, axis=0)

    pd = np.mean(np.square(dlg), axis=0)
    pm = np.mean(np.square(mus), axis=0)
    okna = vad(pd, sr)
    S = lambda t: int(round(min(max(t, 0.0), T) * sr))
    rec_db = _db(np.concatenate([pd[S(a):S(b)] for a, b in okna]).mean()) if okna else -20.0
    platna = max(1, min(puvodni_delka_hudby, n))
    hud_db = _db(pm[:platna].mean())
    rec_okna = [_db(pd[S(a):S(b)].mean()) for a, b in okna]

    k = max(1, int(P['lokalni_s'] * sr))
    c = np.concatenate([[0.0], np.cumsum(pm)])
    idx = np.arange(n)
    i0 = np.clip(idx - k // 2, 0, n); i1 = np.clip(idx + k // 2, 0, n)
    loc = 10 * np.log10((c[i1] - c[i0]) / np.maximum(i1 - i0, 1) + 1e-24)
    loc = np.maximum(loc, hud_db - P['podlaha_db'])
    strop = rec_db + P['bez_reci_db'] - hud_db + P['strop_db']

    fi = min(int(fade_in_s * sr), n)
    fo = min(int(min(fade_out_s, T / 4) * sr), n)
    fade = np.ones(n)
    if fi > 0:
        fade[:fi] *= np.linspace(0, 1, fi)
    if fo > 0:
        fade[n - fo:] *= np.linspace(1, 0, fo)

    korekce = [0.0] * len(okna)
    kola = 0
    while True:
        kola += 1
        cil = np.full(n, rec_db + P['bez_reci_db'])
        for (a1, b1), (a2, b2) in zip(okna, okna[1:]):
            if a2 - b1 < P['dlouha_pauza_s']:
                cil[S(b1):S(a2)] = rec_db + P['mezi_replikami_db']
        for (a, b), r, kor in zip(okna, rec_okna, korekce):
            cil[S(a - P['pre_s']):S(b + P['post_s'])] = r - pod_reci_db + kor
        g_db = np.minimum(cil - loc, strop)
        gl = 10 ** (_rampy(g_db, sr) / 20) * fade
        hudba = mus * gl[None, :]
        pomery = []
        for (a, b), r in zip(okna, rec_okna):
            pomery.append(r - _db(_power(hudba[:, S(a):S(b)])))
        chybi = [max(0.0, (pod_reci_db - P['tolerance_db']) - p) for p in pomery]
        if not any(x > 0.05 for x in chybi) or kola >= P['max_kol']:
            break
        for i, p in enumerate(pomery):
            if chybi[i] > 0.05:
                korekce[i] -= (pod_reci_db - p)

    mix = dlg + hudba
    vstup_lufs = lufs(mix, sr)
    zisk_db = (cil_lufs - vstup_lufs) if vstup_lufs > -70 else 0.0
    strop_lim = tp_db - 0.1
    lim = np.ones(n)
    omezeno = False
    for _ in range(10):
        y = mix * 10 ** (zisk_db / 20)
        lim = _limiter_gain(y, sr, strop_lim)
        lim_db = 20 * math.log10(max(float(lim.min()), 1e-12))
        if lim_db < -P['limiter_max_db'] - 0.05:
            zisk_db += lim_db + P['limiter_max_db']
            omezeno = True
            continue
        y = y * lim[None, :]
        tp = true_peak_db(y)
        if tp > tp_db:
            strop_lim -= (tp - tp_db) + 0.05
            continue
        l_out = lufs(y, sr)
        if l_out <= -70 or abs(l_out - cil_lufs) < 0.05 or (omezeno and l_out < cil_lufs):
            break
        zisk_db += cil_lufs - l_out
    y = mix * 10 ** (zisk_db / 20)
    lim = _limiter_gain(y, sr, strop_lim)
    y = y * lim[None, :]
    l_out = lufs(y, sr); tp = true_peak_db(y)
    vstup = (dlg + hudba).mean(axis=0) * 10 ** (zisk_db / 20)
    puv = np.array(lupance(vstup, sr, prah=8.0) or [-1.0])
    nove_lup = [round(t, 2) for t in lupance(y.mean(axis=0), sr) if np.abs(puv - t).min() > 0.03]

    gfin = 10 ** (zisk_db / 20) * lim
    repliky = []
    for (a, b), kor in zip(okna, korekce):
        s = slice(S(a), S(b))
        r = _db(_power(dlg[:, s] * gfin[None, s]))
        h = _db(_power(hudba[:, s] * gfin[None, s]))
        p = round(min(r - h, 99.9), 1)
        repliky.append(dict(od=round(a, 2), do=round(b, 2), rec_nad_hudbou_db=p,
                            ok=bool(p >= pod_reci_db - P['tolerance_db']), korekce_db=round(kor, 1)))
    zprava = dict(
        uzel=VERZE, cil_pod_reci_db=pod_reci_db, delka_s=round(T, 2), sample_rate=sr,
        repliky=repliky, kola_kontroly=kola,
        min_pomer_db=min((r['rec_nad_hudbou_db'] for r in repliky), default=None),
        vstup_lufs=round(vstup_lufs, 2), lufs=round(l_out, 2), true_peak_dbtp=round(tp, 2),
        zisk_db=round(zisk_db, 2), limiter_max_db=round(20 * math.log10(max(float(lim.min()), 1e-12)), 2),
        hudba_od_s=round(nabeh_s, 1), hlasitost_omezena=omezeno, lupance_nove=nove_lup[:20],
        prosel=bool(all(r['ok'] for r in repliky) and (abs(l_out - cil_lufs) <= 1.0 or omezeno)
                    and tp <= tp_db + 1e-6 and not nove_lup),
    )
    return y.astype(np.float32), zprava



def _na_sr(w, sr_z, sr_do):
    if sr_z == sr_do:
        return w
    try:
        import comfy.audio
        return comfy.audio.resample(w, sr_z, sr_do)
    except Exception:
        g = math.gcd(int(sr_z), int(sr_do))
        return torch.from_numpy(resample_poly(w.numpy(), int(sr_do) // g, int(sr_z) // g, axis=-1).astype(np.float32))


class DialogueDuckMix:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'dialog': ('AUDIO',),
                'hudba': ('AUDIO',),
                'hudba_pod_reci_db': ('INT', {'default': 20, 'min': 14, 'max': 26, 'step': 1}),
            },
            'optional': {
                'fade_in_s': ('FLOAT', {'default': 0.5, 'min': 0.0, 'max': 10.0, 'step': 0.05}),
                'fade_out_s': ('FLOAT', {'default': 2.0, 'min': 0.0, 'max': 20.0, 'step': 0.05}),
                'cil_lufs': ('FLOAT', {'default': -14.0, 'min': -30.0, 'max': -8.0, 'step': 0.5}),
                'true_peak_db': ('FLOAT', {'default': -1.0, 'min': -6.0, 'max': 0.0, 'step': 0.1}),
            },
        }

    RETURN_TYPES = ('AUDIO', 'STRING')
    RETURN_NAMES = ('audio', 'zprava')
    FUNCTION = 'smichej'
    CATEGORY = 'audio/PocketDuckMix'

    def smichej(self, dialog, hudba, hudba_pod_reci_db=20, fade_in_s=0.5, fade_out_s=2.0, cil_lufs=-14.0,
                true_peak_db=-1.0):
        hw = hudba['waveform'][0].detach().float().cpu()
        hsr = int(hudba['sample_rate'])
        if dialog is None:
            sr = hsr
            dw = torch.zeros_like(hw)
        else:
            dw = dialog['waveform'][0].detach().float().cpu()
            sr = int(dialog['sample_rate'])
        hw = _na_sr(hw, hsr, sr)
        mix, zprava = smichej(dw.numpy().astype(np.float64), hw.numpy().astype(np.float64), sr,
                              pod_reci_db=float(hudba_pod_reci_db), fade_in_s=fade_in_s, fade_out_s=fade_out_s,
                              cil_lufs=cil_lufs, tp_db=true_peak_db)
        text = json.dumps(zprava, ensure_ascii=False)
        print('[%s] %s' % (VERZE, text))
        return ({'waveform': torch.from_numpy(mix).unsqueeze(0), 'sample_rate': sr}, text)


from .video_v1 import VERZE_SPOJ, VERZE_ULOZ, PocketSpojVideo, PocketUlozObraz

NODE_CLASS_MAPPINGS = {VERZE: DialogueDuckMix, VERZE_ULOZ: PocketUlozObraz, VERZE_SPOJ: PocketSpojVideo}
NODE_DISPLAY_NAME_MAPPINGS = {
    VERZE: 'Dialogue Duck Mix v1 (hudba pod reci)',
    VERZE_ULOZ: 'Pocket Ulozit obraz v1 (h264 crf 16, bez zvuku)',
    VERZE_SPOJ: 'Pocket Spojit video v1 (obraz i zvuk kopii)',
}
