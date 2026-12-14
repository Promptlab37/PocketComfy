import os
import subprocess
import tempfile

from .spolecne_v1 import CREATIONFLAGS, PostprodukceChyba, najdi_ffmpeg, preruseno, sonda

RYCHLOST_MIN, RYCHLOST_MAX = 0.5, 3.0
SR = 48000
PROLNUTI_S = 0.015


def body_rychlosti(delka, od, do, rychlost, nabeh):
    od = max(0.0, min(float(od), delka))
    do = delka if do <= 0 else max(od, min(float(do), delka))
    r = max(RYCHLOST_MIN, min(float(rychlost), RYCHLOST_MAX))
    n = max(0.0, min(float(nabeh), (do - od))) / 2
    body = [(0.0, 1.0 if od - n > 0 else r)]
    if od - n > 0:
        body += [(od - n, 1.0), (od + n, r)]
    if do + n < delka:
        body += [(do - n, r), (do + n, 1.0), (delka, 1.0)]
    else:
        body += [(delka, r)]
    ven = [body[0]]
    for t, v in body[1:]:
        if t > ven[-1][0]:
            ven.append((t, v))
    return ven


def rychlost_v(body, t):
    if t <= body[0][0]:
        return body[0][1]
    for (t0, v0), (t1, v1) in zip(body, body[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * (t - t0) / (t1 - t0)
    return body[-1][1]


def vyber_snimku(pocet_hustych, fps, nasobek, body):
    husta = fps * nasobek
    t, vyber, mapa = 0.0, [], []
    while int(round(t * husta)) < pocet_hustych:
        vyber.append(int(round(t * husta)))
        mapa.append((t, (len(vyber) - 1) / fps))
        t += rychlost_v(body, t) / fps
    return vyber, mapa


def cas_vystupu(mapa, t):
    if t <= mapa[0][0]:
        return mapa[0][1]
    for (a0, b0), (a1, b1) in zip(mapa, mapa[1:]):
        if t <= a1:
            return b0 + (b1 - b0) * (t - a0) / (a1 - a0)
    (a0, b0), (a1, b1) = mapa[-2], mapa[-1]
    return b1 + (t - a1) * (b1 - b0) / max(a1 - a0, 1e-6)


def useky_zvuku(body, mapa, delka):
    casy = sorted({0.0, delka} | {t for t, _ in body if 0 < t < delka})
    ven = []
    for a, b in zip(casy, casy[1:]):
        if b - a < 0.02:
            continue
        ca, cb = cas_vystupu(mapa, a), cas_vystupu(mapa, b)
        ven.append((a, b, (b - a) / max(cb - ca, 1e-3), ca))
    return ven


def _zvuk_filtr(useky):
    casti, jmena = [], []
    for i, (a, b, tempo, kam) in enumerate(useky):
        tempo = max(0.5, min(tempo, 4.0))
        d = (b - a) / tempo
        f = min(PROLNUTI_S, d / 4)
        casti.append(
            f'[0:a]atrim=start={a:.4f}:end={b:.4f},asetpts=PTS-STARTPTS,aresample={SR},atempo={tempo:.5f},'
            f'afade=t=in:d={f:.4f},afade=t=out:st={max(d - f, 0):.4f}:d={f:.4f},'
            f'adelay={int(round(kam * 1000))}:all=1[u{i}]')
        jmena.append(f'[u{i}]')
    casti.append(''.join(jmena) + f'amix=inputs={len(jmena)}:normalize=0:dropout_transition=0[a]')
    return ';'.join(casti)


def zmen_rychlost(snimky, puvodni, vystup, nasobek, od, do, rychlost, nabeh, log=None):
    import numpy as np
    info = sonda(puvodni)
    nasobek = max(1, int(nasobek))
    n = int(snimky.shape[0])
    h, w = int(snimky.shape[1]), int(snimky.shape[2])
    puvodnich = (n - 1) / nasobek + 1
    if n < 2 or puvodnich < 3:
        raise PostprodukceChyba('Video je moc kratke.')
    fps, fps_text, delka = info['fps'], info['fps_zlomek'], info['delka_obrazu']
    skutecne = puvodnich / info['delka'] if info['delka'] and info['delka'] > 0 else 0
    if skutecne > 0 and (fps <= 0 or abs(skutecne - fps) / max(fps, 1e-6) > 0.02):
        fps, fps_text = skutecne, f'{skutecne:.4f}'
    if fps <= 0:
        raise PostprodukceChyba('U videa nejde zjistit pocet snimku za sekundu.')
    delka = puvodnich / fps
    body = body_rychlosti(delka, od, do, rychlost, nabeh)
    vyber, mapa = vyber_snimku(n, fps, nasobek, body)
    if len(vyber) < 2:
        raise PostprodukceChyba('Video je moc kratke.')
    nova_delka = len(vyber) / fps
    ffmpeg, _ = najdi_ffmpeg()
    docasny = vystup + '.castecny.mp4'
    cmd = [ffmpeg, '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{w}x{h}',
           '-r', fps_text, '-i', '-']
    if info['zvuk']:
        cmd += ['-i', puvodni, '-filter_complex', _zvuk_filtr(useky_zvuku(body, mapa, delka)).replace('[0:a]', '[1:a]'),
                '-map', '0:v', '-map', '[a]', '-c:a', 'aac', '-b:a', '192k', '-t', f'{nova_delka:.4f}']
    cmd += ['-vf', 'pad=ceil(iw/2)*2:ceil(ih/2)*2', '-c:v', 'libx264', '-crf', '14', '-preset', 'medium',
            '-pix_fmt', 'yuv420p', '-movflags', '+faststart', '-f', 'mp4', docasny]
    chyby_f = tempfile.TemporaryFile(mode='w+b')

    def _chyba():
        try:
            chyby_f.seek(0)
            return chyby_f.read().decode('utf-8', 'replace')[-400:]
        except Exception:
            return ''

    def _uklid():
        try:
            if p.stdin and not p.stdin.closed:
                p.stdin.close()
        except OSError:
            pass
        if p.poll() is None:
            p.kill()
        try:
            p.wait(timeout=15)
        except subprocess.TimeoutExpired:
            pass
        try:
            if os.path.exists(docasny):
                os.remove(docasny)
        except OSError:
            pass

    p = subprocess.Popen(cmd, stdin=subprocess.PIPE, stderr=chyby_f, creationflags=CREATIONFLAGS)
    try:
        for k in vyber:
            if preruseno():
                raise PostprodukceChyba('Rychlost pohybu: zastaveno uzivatelem')
            s = snimky[k]
            s = s.cpu().numpy() if hasattr(s, 'cpu') else np.asarray(s)
            try:
                p.stdin.write((np.clip(s[..., :3], 0, 1) * 255 + 0.5).astype(np.uint8).tobytes())
            except OSError:
                p.wait(timeout=15)
                raise PostprodukceChyba('Rychlost pohybu: video se nepodarilo ulozit. ' + _chyba())
        p.stdin.close()
        p.wait()
    except BaseException:
        _uklid()
        chyby_f.close()
        raise
    chyba = _chyba()
    chyby_f.close()
    if p.returncode != 0 or not os.path.exists(docasny):
        _uklid()
        raise PostprodukceChyba('Rychlost pohybu: video se nepodarilo ulozit. ' + chyba)
    os.replace(docasny, vystup)
    zprava = dict(vystup=vystup, puvodni_delka_s=round(delka, 3), nova_delka_s=round(nova_delka, 3),
                  snimku=len(vyber), fps=round(fps, 3), zvuk=bool(info['zvuk']), body=body)
    if log:
        log(f'{delka:.2f} s -> {nova_delka:.2f} s, {len(vyber)} snimku')
    return zprava
