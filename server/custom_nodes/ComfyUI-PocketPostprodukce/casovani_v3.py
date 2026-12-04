import difflib
import re
import unicodedata

MODEL = 'large-v3'
MIN_PODIL = 0.5
PREDSTIH = 0.0


def _n(s):
    return re.sub(r'[^\w]', '', unicodedata.normalize('NFC', s.lower()))


NASTUP_HLEDANI = 0.6


def znele_ramce(zvuk_cesta):
    import numpy as np
    from .casovani_v1 import SR, obalka_db
    from .spolecne_v1 import nacti_zvuk_mono
    env = obalka_db(nacti_zvuk_mono(zvuk_cesta, SR))
    if env.size == 0:
        return None
    return env > max(float(np.percentile(env, 98)) - 28.0, -50.0)


def nastup_reci(maska, t):
    if maska is None:
        return t
    from .casovani_v1 import HOP
    a = max(0, int(t / HOP))
    b = min(len(maska), int((t + NASTUP_HLEDANI) / HOP) + 1)
    zpet = max(0, a - int(0.1 / HOP))
    if a < len(maska) and maska[a] and maska[zpet:a].all() and a > zpet:


        i = a
        while i < b and maska[i]:
            i += 1
        while i < b and not maska[i]:
            i += 1
        return i * HOP if i < b else t
    for i in range(a, b):
        if maska[i]:
            return max(t, i * HOP)
    return t


def whisper_slova(zvuk_cesta, log=None):
    try:
        from faster_whisper import WhisperModel
    except ImportError:
        if log:
            log('faster-whisper neni -> casy slov z v2')
        return None
    m = WhisperModel(MODEL, device='cpu', compute_type='int8')


    seg, _ = m.transcribe(zvuk_cesta, language='cs', word_timestamps=True, beam_size=5, vad_filter=True,
                          temperature=0)
    return [(w.word.strip(), float(w.start), float(w.end)) for s in seg
            if not (s.no_speech_prob > 0.6 and s.avg_logprob < -1.0) and s.compression_ratio <= 2.4
            for w in (s.words or [])]


def sparuj(plan_slova, wh):
    a = [_n(t) for t in plan_slova]
    b = [_n(w[0]) for w in wh]
    ac, bc = ''.join(a), ''.join(b)
    amap = [i for i, t in enumerate(a) for _ in t]
    bmap = [i for i, t in enumerate(b) for _ in t]
    s = [None] * len(a)
    e = [None] * len(a)
    sm = difflib.SequenceMatcher(None, ac, bc, autojunk=False)
    for blk in sm.get_matching_blocks():
        for k in range(blk.size):
            ai, bi = amap[blk.a + k], bmap[blk.b + k]
            t0, t1 = wh[bi][1], wh[bi][2]
            s[ai] = t0 if s[ai] is None else min(s[ai], t0)
            e[ai] = t1 if e[ai] is None else max(e[ai], t1)
    return [(s[i], e[i]) if s[i] is not None else None for i in range(len(a))]


def zpresni(lines, zvuk_cesta, log=None):
    wh = whisper_slova(zvuk_cesta, log=log)
    if not wh:
        return lines
    plan_slova, kde = [], []
    for li, L in enumerate(lines):
        for wi, w in enumerate(L['words']):
            plan_slova.append(w['text'])
            kde.append((li, wi))
    casy = sparuj(plan_slova, wh)
    try:
        maska = znele_ramce(zvuk_cesta)
    except Exception as e:
        maska = None
        if log:
            log(f'maska znelych ramcu: {e}')

    for i, c in enumerate(casy):
        if c is None:
            p = next((casy[j] for j in range(i - 1, -1, -1) if casy[j]), None)
            q = next((casy[j] for j in range(i + 1, len(casy)) if casy[j]), None)
            if p and q:
                casy[i] = (p[1], max(p[1] + 0.05, q[0]))
    out = []
    for li, L in enumerate(lines):
        idx = [i for i, (l2, _) in enumerate(kde) if l2 == li]
        if L.get('zdroj_casu') == 'rucne' or not idx:
            out.append(L)
            continue
        sparovano = sum(1 for i in idx if casy[i] is not None)
        if sparovano < MIN_PODIL * len(idx):
            if log:
                log(f'replika {li + 1}: Whisper sparoval {sparovano}/{len(idx)} slov -> casy z v2')
            out.append(L)
            continue
        words = []



        plan_od = L['words'][0]['t0'] - float(L.get('posun_planu', 0.0) or 0.0)
        plan_do = L['words'][-1]['t1'] - float(L.get('posun_planu', 0.0) or 0.0)
        od = min(L['words'][0]['t0'], plan_od) - 1.0
        do = max(L['words'][-1]['t1'], plan_do) + 1.0
        for i, w in zip(idx, L['words']):
            c = casy[i] if casy[i] and od <= casy[i][0] <= do else None
            t0, t1 = c if c else (w['t0'], w['t1'])
            words.append(dict(w, t0=round(max(0.0, t0 - PREDSTIH), 3), t1=round(max(t0 + 0.05, t1), 3)))







        w0 = min(w['t0'] for w in words)
        zacatek_reci = nastup_reci(maska, w0)
        if zacatek_reci > w0:
            konec = max(w['t1'] for w in words)
            if konec - zacatek_reci >= 0.05 * len(words):
                k = (konec - zacatek_reci) / max(konec - w0, 1e-6)
                for w in words:
                    w['t0'] = round(zacatek_reci + (w['t0'] - w0) * k, 3)
                    w['t1'] = round(zacatek_reci + (w['t1'] - w0) * k, 3)
            else:
                posun = zacatek_reci - w0
                for w in words:
                    w['t0'] = round(w['t0'] + posun, 3)
                    w['t1'] = round(w['t1'] + posun, 3)


        k = 0
        while k < len(words):
            j = k
            while j + 1 < len(words) and words[j + 1]['t0'] == words[k]['t0'] and words[j + 1]['t1'] == words[k]['t1']:
                j += 1
            if j > k:
                a, b = words[k]['t0'], words[k]['t1']
                delky = [max(1, len(_n(w['text']))) for w in words[k:j + 1]]
                t = a
                for w, d in zip(words[k:j + 1], delky):
                    w['t0'] = round(t, 3)
                    t += (b - a) * d / sum(delky)
                    w['t1'] = round(t, 3)
            k = j + 1

        for k in range(1, len(words)):
            if words[k]['t0'] < words[k - 1]['t0']:
                words[k]['t0'] = words[k - 1]['t0']
            if words[k - 1]['t1'] > words[k]['t0']:
                words[k - 1]['t1'] = words[k]['t0']
        out.append(dict(L, words=words, start=words[0]['t0'], end=max(w['t1'] for w in words),
                        zdroj_casu=L.get('zdroj_casu', 'plan') + '+whisper'))
    if log:
        log(f'whisper: {len(wh)} slov, sparovano {sum(1 for c in casy if c)}/{len(casy)} slov planu')
    return out
