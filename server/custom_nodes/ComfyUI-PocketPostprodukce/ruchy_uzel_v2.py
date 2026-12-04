
import json
import os
import subprocess
import tempfile
import time
import urllib.request

import numpy as np

from .spolecne_v1 import PostprodukceChyba, najdi_ffmpeg, nacti_zvuk_mono, sonda, spust, vystupni_cesta
from .akcni_strih_v1 import zabery as najdi_zabery, _na_zabery

KROK = 'ruchy'
CKPT = 'stable-audio-open-1.0.safetensors'
T5 = 't5-base.safetensors'
NEG = 'speech, talking, voices, dialogue, singing, vocals, music, melody, musical instruments, beat'
POD_DIALOGEM_LU = 18.0
PROLNUTI_S = 0.4
NABEH_S = 0.15
MAX_PODKLAD_S = 47.0
SR = 44100
CLAUDE = os.environ.get('POCKET_CLAUDE_PISAR', 'http://127.0.0.1:8191/claude/pis')

SYSTEM = (
    "You are a film sound designer. The pictures are one frame from each shot of a finished short film, in order. "
    "Decide where each shot takes place and write an ambience bed (background sound only) for the text-to-audio model "
    "Stable Audio Open. Shots in the same location share one bed. Reply with ONLY JSON: "
    '{"beds": [{"shots": [1, 2], "prompt": "..."}]} covering every shot exactly once. '
    "Each prompt is in English and describes a field recording of the location's background, for example "
    "'field recording, distant crowd of a street demonstration on a city square, muffled cheering and whistles, "
    "light wind, no clear speech' or 'field recording, quiet home kitchen room tone, soft fridge hum, faint distant "
    "traffic'. Never ask for clear voices, dialogue, singing or music. A black or empty frame gets an empty prompt "
    "(silence).")


def _claude(snimky_comfy, delky, kontext, log=None):
    zadani = ("Shots (number: duration in seconds): " + ", ".join(f"{i + 1}: {d:.1f}" for i, d in enumerate(delky)) +
              ("\n\nWhat the screenplay says about the sound of the scenes:\n" + kontext.strip() if kontext.strip() else ""))
    telo = json.dumps({"system": SYSTEM, "zadani": zadani, "obrazky": [{"comfy": s} for s in snimky_comfy]}).encode()
    try:
        r = json.loads(urllib.request.urlopen(urllib.request.Request(CLAUDE, telo, {"Content-Type": "application/json"}),
                                              timeout=400).read())
        if not r.get("ok"):
            raise ValueError(r.get("chyba"))
        t = r["text"].strip()
        t = t[t.find("{"):t.rfind("}") + 1]
        beds = json.loads(t)["beds"]
        prirazeno = sorted(s for b in beds for s in b["shots"])
        if prirazeno != list(range(1, len(delky) + 1)):
            raise ValueError(f"zabery {prirazeno}")
        return [dict(zabery=[int(s) - 1 for s in b["shots"]], prompt=str(b.get("prompt") or "").strip()) for b in beds]
    except Exception as e:
        if log:
            log(f"Claude ruchy neurcil ({e}) -> obecny podklad")
        return [dict(zabery=list(range(len(delky))), prompt="field recording, subtle natural room tone and ambience, no speech")]


def _stable_audio(prompt, sekundy, seed):
    import torch
    import nodes
    import comfy.model_management as mm
    from comfy_extras.nodes_audio import vae_decode_audio
    model, _, vae = nodes.CheckpointLoaderSimple().load_checkpoint(CKPT)[:3]
    clip = nodes.CLIPLoader().load_clip(T5, 'stable_audio')[0]
    pos = nodes.CLIPTextEncode().encode(clip, prompt)[0]
    neg = nodes.CLIPTextEncode().encode(clip, NEG)[0]
    delka = round((sekundy * 44100 / 2048) / 2) * 2
    lat = {"samples": torch.zeros([1, 64, delka], device=mm.intermediate_device()), "type": "audio",
           "downscale_ratio_temporal": 2048}
    out = nodes.common_ksampler(model, seed, 50, 4.98, 'dpmpp_3m_sde_gpu', 'exponential', pos, neg, lat)[0]
    a = vae_decode_audio(vae, out)
    w = a["waveform"][0].float().cpu().numpy()
    mono = w.mean(axis=0)
    if a["sample_rate"] != SR:
        import torchaudio
        mono = torchaudio.functional.resample(torch.from_numpy(mono), a["sample_rate"], SR).numpy()
    return mono.astype(np.float32)


def _ma_rec(x, log=None):
    try:
        from faster_whisper import WhisperModel
    except ImportError:
        return False
    import torchaudio
    import torch
    y = torchaudio.functional.resample(torch.from_numpy(x), SR, 16000).numpy()
    m = WhisperModel('large-v3', device='cpu', compute_type='int8')
    seg, _ = m.transcribe(y, language=None, vad_filter=True, beam_size=5, temperature=0)
    rec = [s.text.strip() for s in seg if s.no_speech_prob < 0.5 and s.avg_logprob > -0.8 and len(s.text.strip()) > 3]
    if rec and log:
        log(f"podklad ma rec: {rec[:3]}")
    return bool(rec)


def _lufs(x, sr):
    import pyloudnorm as pyln
    try:
        return pyln.Meter(sr).integrated_loudness(x.astype(np.float64))
    except Exception:
        return -70.0


def vyrob_ruchy(video, vystupni_slozka=None, log=print, kontext='', seed=1, vstupni_slozka=None):
    t0 = time.time()
    info = sonda(video)
    ff, _ = najdi_ffmpeg()
    fps, T = info['fps'], info['delka']
    zab = [(a / fps, b / fps) for a, b in _na_zabery(najdi_zabery(video, fps, info['snimku']), info['snimku'])]

    vstup = vstupni_slozka or os.path.join(os.path.dirname(video), '..', 'input')
    os.makedirs(os.path.join(vstup, 'h3app'), exist_ok=True)
    znacka = f"ruchy_{int(t0)}"
    snimky = []
    for i, (a, b) in enumerate(zab):
        jm = f"h3app/{znacka}_{i + 1:02d}.jpg"
        subprocess.run([ff, '-v', 'error', '-y', '-ss', f"{(a + b) / 2:.3f}", '-i', video, '-frames:v', '1',
                        '-vf', 'scale=512:-2', os.path.join(vstup, jm)], check=True)
        snimky.append(jm)
    beds = _claude(snimky, [b - a for a, b in zab], kontext, log)
    for s in snimky:
        try:
            os.remove(os.path.join(vstup, s))
        except OSError:
            pass
    if log:
        log('podklady: ' + json.dumps(beds, ensure_ascii=False))

    import comfy.model_management as mm
    mm.unload_all_models()
    mm.soft_empty_cache()
    stopa = np.zeros(int(round(T * SR)) + 1, dtype=np.float32)
    zpravy = []
    for bi, bed in enumerate(beds):
        useky = [zab[i] for i in sorted(bed['zabery'])]
        if not bed['prompt']:
            zpravy.append(dict(prompt='', zabery=bed['zabery'], ticho=True))
            continue
        potreba = sum(b - a for a, b in useky) + 2 * PROLNUTI_S * len(useky)
        delka = min(MAX_PODKLAD_S, potreba + 1.0)
        x, pokusu = None, 0
        for pokus in range(3):
            pokusu = pokus + 1
            x = _stable_audio(bed['prompt'], delka, seed + 1000 * bi + pokus)
            if not _ma_rec(x, log):
                break

        while len(x) < potreba * SR:
            p = SR
            x = np.concatenate([x[:-p], x[-p:] * np.linspace(1, 0, p) + x[:p] * np.linspace(0, 1, p), x[p:]])



        l_mista = _lufs(x[:int(potreba * SR)], SR)
        if l_mista > -70:
            x = x * 10 ** ((-30.0 - l_mista) / 20)
        kurzor = 0
        for a, b in useky:
            a2, b2 = max(0.0, a - NABEH_S - PROLNUTI_S / 2), min(T, b + PROLNUTI_S / 2)
            n = int(round((b2 - a2) * SR))
            kus = x[kurzor:kurzor + n].copy()
            kurzor += n
            p = int(PROLNUTI_S * SR)
            if a2 > 0 and len(kus) > 2 * p:
                kus[:p] *= np.linspace(0, 1, p)
            if b2 < T and len(kus) > 2 * p:
                kus[-p:] *= np.linspace(1, 0, p)
            z = int(round(a2 * SR))
            stopa[z:z + len(kus)] += kus[:len(stopa) - z]
        zpravy.append(dict(prompt=bed['prompt'], zabery=bed['zabery'], pokusu=pokusu))

    o = subprocess.run([ff, '-hide_banner', '-i', video, '-vf', 'blackdetect=d=0.2:pix_th=0.10', '-an', '-f', 'null', '-'],
                       capture_output=True, text=True).stderr
    cerne = [(float(x), float(y)) for x, y in __import__('re').findall(r'black_start:([0-9.]+) black_end:([0-9.]+)', o)]
    for a_, b_ in cerne:
        za, zb = int(round(a_ * SR)), int(round(b_ * SR))
        p = min(int(0.05 * SR), za)
        stopa[za - p:za] *= np.linspace(1, 0, p) if p else 1
        stopa[za:zb] = 0

    dialog = nacti_zvuk_mono(video, SR)
    l_dialog, l_podklad = _lufs(dialog, SR), _lufs(stopa, SR)
    zisk_db = (l_dialog - POD_DIALOGEM_LU) - l_podklad if l_podklad > -60 else 0.0
    stopa *= 10 ** (zisk_db / 20)
    tmp = tempfile.mkdtemp(prefix='pocket_ruchy_')
    wav = os.path.join(tmp, 'podklad.wav')
    import soundfile as sf
    sf.write(wav, stopa, SR)
    vystup = vystupni_cesta(video, KROK, vystupni_slozka)
    docasny = vystup + '.castecny.mp4'
    flt = ('[1:a]aformat=channel_layouts=mono,highpass=f=90,equalizer=f=2500:t=q:w=1:g=-3,'
           'aformat=channel_layouts=stereo,aresample=48000[r];'
           '[0:a]aresample=48000,aformat=channel_layouts=stereo[d];'
           '[d][r]amix=inputs=2:normalize=0:duration=first,alimiter=limit=0.891[a]')
    rc, txt = spust([ff, '-v', 'error', '-n', '-i', video, '-i', wav, '-filter_complex', flt, '-map', '0:v', '-map', '[a]',
                     '-c:v', 'copy', '-c:a', 'aac', '-b:a', '192k', '-movflags', '+faststart', docasny],
                    limit_s=120.0 + 5.0 * T, popis='ffmpeg mix ruchu', log=log)
    if rc != 0:
        raise PostprodukceChyba('Mix ruchu selhal: ' + (txt or '')[-300:])
    i2 = sonda(docasny)
    kontroly = [
        dict(kontrola='pocet snimku', ok=i2['snimku'] == info['snimku'], detail=f"{info['snimku']} -> {i2['snimku']}"),
        dict(kontrola='delka', ok=abs(i2['delka'] - T) <= 0.05, detail=f"{T:.3f} -> {i2['delka']:.3f}"),
    ]
    if not all(k['ok'] for k in kontroly):
        os.remove(docasny)
        raise PostprodukceChyba('Ruchy: neprosla kontrola - ' + '; '.join(k['kontrola'] for k in kontroly if not k['ok']))
    os.replace(docasny, vystup)
    if os.environ.get('POCKET_RUCHY_LADENI'):
        import shutil
        shutil.copy(wav, os.environ['POCKET_RUCHY_LADENI'])
    return dict(uzel='PocketRuchy_v1', verze_postupu=2, vystup=vystup, podklady=zpravy, cerne=cerne, podklad_wav=wav,
                lufs_dialog=round(l_dialog, 1), lufs_podklad=round(l_podklad + zisk_db, 1), kontroly=kontroly,
                cas_s=round(time.time() - t0, 1))
