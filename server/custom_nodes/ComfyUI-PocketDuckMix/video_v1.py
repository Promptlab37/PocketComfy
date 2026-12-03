
import hashlib
import json
import os
from fractions import Fraction

import av
import numpy as np

VERZE_ULOZ = 'PocketUlozObraz_v1'
VERZE_SPOJ = 'PocketSpojVideo_v1'

KODOVANI = dict(crf=16, preset='slow', profile='high', pix_fmt='yuv420p')
ZVUK_AAC_BITRATE = 320_000




def zakoduj_obraz(snimky, sirka, vyska, fps, cesta, crf=KODOVANI['crf'], preset=KODOVANI['preset']):
    rate = Fraction(round(float(fps) * 1000), 1000)
    pocet = 0
    with av.open(cesta, mode='w', format='mp4', options={'movflags': '+faststart'}) as out:
        st = out.add_stream('libx264', rate=rate)
        st.width, st.height = int(sirka), int(vyska)
        st.pix_fmt = KODOVANI['pix_fmt']
        st.options = {
            'crf': str(crf), 'preset': preset, 'profile': KODOVANI['profile'],
            'x264-params': 'colorprim=bt709:transfer=bt709:colormatrix=bt709:fullrange=off',
        }
        for img in snimky:
            fr = av.VideoFrame.from_ndarray(np.ascontiguousarray(img), format='rgb24')
            fr = fr.reformat(format=KODOVANI['pix_fmt'], dst_colorspace='ITU709', dst_color_range='MPEG')
            for p in st.encode(fr):
                out.mux(p)
            pocet += 1
        for p in st.encode(None):
            out.mux(p)
    return pocet


def _md5_paketu(cesta, druh):
    h = hashlib.md5()
    n = 0
    with av.open(cesta) as c:
        proudy = c.streams.audio if druh == 'audio' else c.streams.video
        if not proudy:
            return None, 0
        for p in c.demux(proudy[0]):
            if p.dts is None and p.pts is None:
                continue
            h.update(bytes(p))
            n += 1
    return h.hexdigest(), n


def pocet_snimku(cesta):
    return _md5_paketu(cesta, 'video')[1]


def _podpis(st):
    cc = st.codec_context
    return (st.codec.canonical_name, bytes(cc.extradata or b''), cc.width, cc.height)


def spoj(obrazy, cesta, zvuk_soubor=None, zvuk_pcm=None, ocekavane_snimky=None):
    if not obrazy:
        raise ValueError('Zadne video k slozeni.')
    if zvuk_soubor and zvuk_pcm is not None:
        raise ValueError('Zvuk bud ze souboru, nebo jako AUDIO, ne oboje.')
    zprava = {'casti': [], 'snimku': 0}
    vstupy = []
    zdroj_zvuku = None
    try:

        vstupy = [av.open(f) for f in obrazy]
        if zvuk_soubor:
            zdroj_zvuku = av.open(zvuk_soubor)
            if not zdroj_zvuku.streams.audio:
                raise ValueError('Puvodni soubor nema zvuk.')
        podpis = _podpis(vstupy[0].streams.video[0])
        for i, c in enumerate(vstupy[1:], start=2):
            if _podpis(c.streams.video[0]) != podpis:
                raise ValueError(f'Cast {i} ma jine kodovani nez prvni - nejde slozit bez prekodovani.')


        plan = []
        posun = Fraction(0)
        for i, c in enumerate(vstupy):
            vs = c.streams.video[0]
            tb = vs.time_base
            pakety = [p for p in c.demux(vs) if p.dts is not None or p.pts is not None]
            if not pakety:
                raise ValueError(f'Cast {i + 1} nema zadny snimek.')
            pocatek = min(Fraction(p.pts if p.pts is not None else p.dts) for p in pakety)
            konec = posun
            for p in pakety:
                if p.pts is not None:
                    p.pts = int(Fraction(p.pts) - pocatek + posun / tb)
                    konec = max(konec, Fraction(p.pts + (p.duration or 0)) * tb)
                if p.dts is not None:
                    p.dts = int(Fraction(p.dts) - pocatek + posun / tb)
            plan.append(pakety)
            zprava['casti'].append({'soubor': os.path.basename(obrazy[i]), 'snimku': len(pakety)})
            zprava['snimku'] += len(pakety)
            posun = konec
        zprava['delka_obrazu_s'] = float(posun)

        with av.open(cesta, mode='w', format='mp4', options={'movflags': '+faststart'}) as out:
            ov = out.add_stream_from_template(vstupy[0].streams.video[0], opaque=True)
            oa = None
            if zdroj_zvuku is not None:
                oa = out.add_stream_from_template(zdroj_zvuku.streams.audio[0], opaque=True)
            elif zvuk_pcm is not None:
                wave, sr = zvuk_pcm
                wave = np.asarray(wave, dtype=np.float32)
                if wave.ndim == 1:
                    wave = wave[None, :]
                if wave.shape[0] > 2:
                    wave = wave[:2]
                wave = wave[:, : int(round(sr * float(posun)))]
                layout = {1: 'mono', 2: 'stereo'}[wave.shape[0]]
                oa = out.add_stream('aac', rate=int(sr), layout=layout)
                oa.bit_rate = ZVUK_AAC_BITRATE

            for pakety in plan:
                for p in pakety:
                    p.stream = ov
                    out.mux(p)

            if zdroj_zvuku is not None:
                a = zdroj_zvuku.streams.audio[0]
                for p in zdroj_zvuku.demux(a):
                    if p.dts is None:
                        continue
                    p.stream = oa
                    out.mux(p)
            elif oa is not None:
                fr = av.AudioFrame.from_ndarray(np.ascontiguousarray(wave), format='fltp', layout=layout)
                fr.sample_rate = int(sr)
                fr.pts = 0
                for p in oa.encode(fr):
                    out.mux(p)
                for p in oa.encode(None):
                    out.mux(p)
        for c in vstupy:
            c.close()
        vstupy = []
        if zdroj_zvuku is not None:
            zdroj_zvuku.close()
            zdroj_zvuku = None


        vysledek_snimku = pocet_snimku(cesta)
        if vysledek_snimku != zprava['snimku']:
            raise ValueError(f'Kontrola: vysledek ma {vysledek_snimku} snimku, casti {zprava["snimku"]}.')
        if ocekavane_snimky is not None and vysledek_snimku != ocekavane_snimky:
            raise ValueError(f'Kontrola: vysledek ma {vysledek_snimku} snimku, puvodni film {ocekavane_snimky}.')
        if zvuk_soubor:
            md5_puvodni, _ = _md5_paketu(zvuk_soubor, 'audio')
            md5_novy, n = _md5_paketu(cesta, 'audio')
            if md5_puvodni != md5_novy:
                raise ValueError('Kontrola: zvuk neni bitove shodny s puvodnim.')
            zprava['zvuk_md5'] = md5_novy
            zprava['zvuk_paketu'] = n
        with av.open(cesta) as c:
            if c.streams.audio:
                a = c.streams.audio[0]
                if a.duration is not None:
                    zprava['delka_zvuku_s'] = float(a.duration * a.time_base)
        zprava['prosel'] = True
        return zprava
    except Exception:
        for c in vstupy:
            c.close()
        if zdroj_zvuku is not None:
            zdroj_zvuku.close()
        if os.path.exists(cesta):
            os.remove(cesta)
        raise


def _snimky(cesta):
    with av.open(cesta) as c:
        for fr in c.decode(c.streams.video[0]):
            yield fr.to_ndarray(format='rgb24')


def prolni(obrazy, cesta, prekryv, fps):
    k = int(prekryv)
    if k <= 0 or len(obrazy) < 2:
        raise ValueError('Prolnuti potrebuje prekryv > 0 a aspon dve casti.')
    with av.open(obrazy[0]) as c:
        w, h = c.streams.video[0].codec_context.width, c.streams.video[0].codec_context.height

    def snimky():
        ocas = []
        for i, f in enumerate(obrazy):
            posledni = i == len(obrazy) - 1
            vstup = _snimky(f)
            if ocas:
                for j, b in enumerate(ocas):
                    nove = next(vstup, None)
                    if nove is None:
                        raise ValueError(f'Cast {i + 1} je kratsi nez prekryv {k} snimku.')
                    v = (j + 1) / (k + 1)
                    yield (b.astype(np.float32) * (1 - v) + nove.astype(np.float32) * v).round().astype(np.uint8)
                ocas = []
            fronta = []
            for img in vstup:
                fronta.append(img)
                if not posledni and len(fronta) > k:
                    yield fronta.pop(0)
                elif posledni:
                    yield fronta.pop(0)
            if not posledni:
                if len(fronta) < k:
                    raise ValueError(f'Cast {i + 1} je kratsi nez prekryv {k} snimku.')
                ocas = fronta

    return zakoduj_obraz(snimky(), w, h, fps, cesta)




def _vystup(prefix, sirka, vyska):
    import folder_paths
    slozka, jmeno, citac, podslozka, _ = folder_paths.get_save_image_path(
        prefix, folder_paths.get_output_directory(), sirka, vyska)
    soubor = f'{jmeno}_{citac:05}_.mp4'
    return os.path.join(slozka, soubor), soubor, podslozka


def _cesta(anotovana):
    import folder_paths
    a = anotovana.strip()
    if not folder_paths.exists_annotated_filepath(a):
        raise ValueError(f'Soubor neexistuje: {a}')
    return folder_paths.get_annotated_filepath(a)


def _anotace(soubor, podslozka):
    return (f'{podslozka}/{soubor}' if podslozka else soubor) + ' [output]'


class PocketUlozObraz:
    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'images': ('IMAGE',),
                'fps': ('FLOAT', {'default': 24.0, 'min': 1.0, 'max': 120.0, 'step': 0.001}),
                'filename_prefix': ('STRING', {'default': 'pocket/obraz'}),
            },
            'optional': {
                'crf': ('INT', {'default': KODOVANI['crf'], 'min': 0, 'max': 51}),
                'preset': (['ultrafast', 'superfast', 'veryfast', 'faster', 'fast', 'medium', 'slow', 'slower'],
                           {'default': KODOVANI['preset']}),
            },
        }

    RETURN_TYPES = ('STRING',)
    RETURN_NAMES = ('soubor',)
    FUNCTION = 'uloz'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketDuckMix'

    def uloz(self, images, fps, filename_prefix, crf=KODOVANI['crf'], preset=KODOVANI['preset']):
        n, h, w = int(images.shape[0]), int(images.shape[1]), int(images.shape[2])
        cesta, soubor, podslozka = _vystup(filename_prefix, w, h)

        def snimky():
            for i in range(n):
                yield (images[i, :, :, :3] * 255).clamp(0, 255).byte().cpu().numpy()

        zakoduj_obraz(snimky(), w, h, fps, cesta, crf=crf, preset=preset)
        return {'ui': {'images': [{'filename': soubor, 'subfolder': podslozka, 'type': 'output'}], 'animated': (True,)},
                'result': (_anotace(soubor, podslozka),)}


class PocketSpojVideo:
    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {

                'obraz': ('STRING', {'multiline': True, 'default': ''}),
                'filename_prefix': ('STRING', {'default': 'pocket/video'}),
            },
            'optional': {

                'zvuk_ze_souboru': ('STRING', {'default': ''}),

                'zvuk': ('AUDIO',),

                'snimky_jako': ('STRING', {'default': ''}),

                'prekryv': ('INT', {'default': 0, 'min': 0, 'max': 240}),
            },
        }

    RETURN_TYPES = ('STRING',)
    RETURN_NAMES = ('zprava',)
    FUNCTION = 'spoj'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketDuckMix'

    def spoj(self, obraz, filename_prefix, zvuk_ze_souboru='', zvuk=None, snimky_jako='', prekryv=0):
        obrazy = [_cesta(r) for r in obraz.splitlines() if r.strip()]
        with av.open(obrazy[0]) as c:
            w, h = c.streams.video[0].codec_context.width, c.streams.video[0].codec_context.height
            fps = c.streams.video[0].average_rate or Fraction(24)
        cesta, soubor, podslozka = _vystup(filename_prefix, w, h)
        docasny = None
        if int(prekryv) > 0 and len(obrazy) > 1:
            docasny = cesta[:-4] + '_prolnuti.mp4'
            prolni(obrazy, docasny, prekryv, float(fps))
            obrazy = [docasny]
        pcm = None
        if zvuk is not None:
            wf = zvuk['waveform']
            pcm = (wf[0].float().cpu().numpy(), int(zvuk['sample_rate']))
        ocekavane = pocet_snimku(_cesta(snimky_jako)) if snimky_jako.strip() else None
        try:
            zprava = spoj(obrazy, cesta, zvuk_soubor=_cesta(zvuk_ze_souboru) if zvuk_ze_souboru.strip() else None,
                          zvuk_pcm=pcm, ocekavane_snimky=ocekavane)
        finally:
            if docasny and os.path.exists(docasny):
                os.remove(docasny)
        return {'ui': {'images': [{'filename': soubor, 'subfolder': podslozka, 'type': 'output'}], 'animated': (True,)},
                'result': (json.dumps(zprava, ensure_ascii=False),)}
