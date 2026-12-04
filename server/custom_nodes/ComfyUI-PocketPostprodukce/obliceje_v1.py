
import numpy as np
import cv2

from .spolecne_v1 import YUNET

SIRKA_ANALYZY = 368


def nacti_sede(film, sirka=SIRKA_ANALYZY, od=0, do=None):
    cap = cv2.VideoCapture(film)
    if od:
        cap.set(cv2.CAP_PROP_POS_FRAMES, od)
    fr, i, meritko = [], od, 1.0
    while do is None or i < do:
        ok, f = cap.read()
        if not ok:
            break
        h = int(f.shape[0] * sirka / f.shape[1])
        meritko = f.shape[1] / float(sirka)
        fr.append(cv2.cvtColor(cv2.resize(f, (sirka, h), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY))
        i += 1
    cap.release()
    return fr, meritko


def obliceje(img):
    d = cv2.FaceDetectorYN.create(YUNET, '', (img.shape[1], img.shape[0]), 0.6)
    _, r = d.detect(cv2.cvtColor(img, cv2.COLOR_GRAY2BGR) if img.ndim == 2 else img)
    return [] if r is None else r


def mluvci(sede, a, b, meritko):
    b = min(b, len(sede))
    a = max(0, min(a, b - 2))
    if b - a < 2:
        return None, [], None
    tv = obliceje(sede[(a + b) // 2])
    if len(tv) == 0:
        return None, [], None
    skore = []
    H_, W_ = sede[0].shape
    cl = lambda v, m: max(0, min(m, v))
    for f in tv:
        x, y, w, h = f[:4]
        mx, my = (f[10] + f[12]) / 2, (f[11] + f[13]) / 2
        ux0, ux1, uy0, uy1 = int(mx - 0.3 * w), int(mx + 0.3 * w), int(my - 0.12 * h), int(my + 0.18 * h)
        hx0, hx1, hy0, hy1 = int(x + 0.15 * w), int(x + 0.85 * w), int(y), int(y + 0.45 * h)
        ux0, ux1, hx0, hx1 = [cl(v, W_) for v in (ux0, ux1, hx0, hx1)]
        uy0, uy1, hy0, hy1 = [cl(v, H_) for v in (uy0, uy1, hy0, hy1)]
        if ux1 <= ux0 or uy1 <= uy0 or hx1 <= hx0 or hy1 <= hy0:
            skore.append(-1e9)
            continue
        du = [np.mean(np.abs(sede[j][uy0:uy1, ux0:ux1].astype(np.int16) - sede[j - 1][uy0:uy1, ux0:ux1])) for j in range(a + 1, b)]
        dh = [np.mean(np.abs(sede[j][hy0:hy1, hx0:hx1].astype(np.int16) - sede[j - 1][hy0:hy1, hx0:hx1])) for j in range(a + 1, b)]
        skore.append(float(np.mean(du) - 0.7 * np.mean(dh)))
    i = int(np.argmax(skore))
    f = tv[i]
    stred = [round(float(f[0] + f[2] / 2) * meritko, 1), round(float(f[1] + f[3] * 0.55) * meritko, 1)]
    kandidati = [[int(v * meritko) for v in g[:4]] + [round(s, 2)] for g, s in zip(tv, skore)]
    detail = dict(box=[float(v) * meritko for v in f[:4]],
                  usta=[float((f[10] + f[12]) / 2) * meritko, float((f[11] + f[13]) / 2) * meritko],
                  vsechny=[dict(stred=[round(float(g[0] + g[2] / 2) * meritko, 1), round(float(g[1] + g[3] * 0.55) * meritko, 1)],
                                box=[float(v) * meritko for v in g[:4]], skore=float(s)) for g, s in zip(tv, skore)])
    return stred, kandidati, detail


def stred_mluvciho(sede, a, b, meritko, W, H):
    stred, kandidati, det = mluvci(sede, a, b, meritko)
    if stred is None:
        return [round(0.5 * W, 1), round(0.4 * H, 1)], 'zadna_tvar', []
    vs = sorted(det['vsechny'], key=lambda d: -d['skore'])
    if len(vs) >= 2 and vs[0]['skore'] > 0:
        s1, s2 = vs[0]['skore'], vs[1]['skore']
        if (s1 - s2) / abs(s1) < 0.15:
            c = [round((vs[0]['stred'][0] + vs[1]['stred'][0]) / 2, 1), round((vs[0]['stred'][1] + vs[1]['stred'][1]) / 2, 1)]
            return c, 'stred_mezi_tvaremi', kandidati
    return stred, 'mluvci', kandidati
