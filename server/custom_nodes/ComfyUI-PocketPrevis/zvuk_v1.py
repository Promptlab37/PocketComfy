
import os
import shutil
import subprocess
import tempfile

import numpy as np
import torch

try:
    import folder_paths
except ImportError:
    folder_paths = None

VZOREK = 44100


class ZvukChyba(RuntimeError):
    pass


def _ffmpeg():
    ff = shutil.which('ffmpeg')
    if not ff:
        raise ZvukChyba('Na serveru chybí ffmpeg v PATH.')
    return ff


def _cesta(nazev):
    nazev = (nazev or '').strip()
    if not nazev:
        raise ZvukChyba('Chybí video.')
    if folder_paths is None:
        return os.path.abspath(nazev)
    p = os.path.abspath(folder_paths.get_annotated_filepath(nazev))
    povolene = [os.path.abspath(d) for d in (folder_paths.get_input_directory(), folder_paths.get_output_directory(),
                                             folder_paths.get_temp_directory())]
    if not any(os.path.commonpath([d, p]) == d for d in povolene):
        raise ZvukChyba('Video musí ležet ve složce input, output nebo temp ComfyUI.')
    if not os.path.isfile(p):
        raise ZvukChyba(f'Video nenalezeno: {nazev}')
    return p


def zvuk_z_videa(cesta):
    r = subprocess.run([_ffmpeg(), '-v', 'error', '-i', cesta, '-vn', '-ac', '2', '-ar', str(VZOREK),
                        '-f', 'f32le', '-'], capture_output=True)
    if r.returncode != 0:
        raise ZvukChyba('Zvuk z videa se nepodařilo přečíst: ' + r.stderr.decode('utf-8', 'replace')[-300:])
    data = np.frombuffer(r.stdout, dtype=np.float32)
    if data.size < 2:
        raise ZvukChyba('Video nemá zvukovou stopu.')
    vlna = torch.from_numpy(data.reshape(-1, 2).T.copy()).unsqueeze(0)
    return {'waveform': vlna, 'sample_rate': VZOREK}


def zvuk_do_videa(cesta, zvuk, cil):
    vlna = zvuk['waveform']
    if vlna.dim() == 3:
        vlna = vlna[0]
    vlna = vlna.detach().float().cpu().numpy()
    kanalu = vlna.shape[0]
    sr = int(zvuk['sample_rate'])
    with tempfile.NamedTemporaryFile(suffix='.f32', delete=False) as f:
        f.write(np.ascontiguousarray(vlna.T).astype(np.float32).tobytes())
        surovy = f.name
    try:
        r = subprocess.run([_ffmpeg(), '-v', 'error', '-y', '-i', cesta,
                            '-f', 'f32le', '-ar', str(sr), '-ac', str(kanalu), '-i', surovy,
                            '-map', '0:v:0', '-map', '1:a:0', '-c:v', 'copy', '-c:a', 'aac', '-b:a', '192k',
                            '-shortest', '-movflags', '+faststart', cil], capture_output=True)
        if r.returncode != 0 or not os.path.isfile(cil):
            raise ZvukChyba('Video s novým zvukem se nepodařilo složit: ' + r.stderr.decode('utf-8', 'replace')[-300:])
    finally:
        os.remove(surovy)
    return cil


class PocketZvukZVidea:
    @classmethod
    def INPUT_TYPES(cls):
        return {'required': {'video': ('STRING', {'default': '', 'multiline': False})}}

    RETURN_TYPES = ('AUDIO',)
    RETURN_NAMES = ('zvuk',)
    FUNCTION = 'zvuk'
    CATEGORY = 'audio/PocketPrevis'

    def zvuk(self, video):
        return (zvuk_z_videa(_cesta(video)),)


class PocketZvukDoVidea:
    @classmethod
    def INPUT_TYPES(cls):
        return {'required': {'video': ('STRING', {'default': '', 'multiline': False}), 'zvuk': ('AUDIO',),
                             'filename_prefix': ('STRING', {'default': 'PocketHlas'})}}

    RETURN_TYPES = ('STRING',)
    RETURN_NAMES = ('video',)
    FUNCTION = 'sloz'
    OUTPUT_NODE = True
    CATEGORY = 'audio/PocketPrevis'

    def sloz(self, video, zvuk, filename_prefix='PocketHlas'):
        zdroj = _cesta(video)
        out = folder_paths.get_output_directory() if folder_paths else os.path.dirname(zdroj)
        n = 1
        while os.path.exists(os.path.join(out, f'{filename_prefix}_{n:05d}_.mp4')):
            n += 1
        jmeno = f'{filename_prefix}_{n:05d}_.mp4'
        zvuk_do_videa(zdroj, zvuk, os.path.join(out, jmeno))
        return {'ui': {'images': [{'filename': jmeno, 'subfolder': '', 'type': 'output'}], 'animated': (True,)},
                'result': (jmeno,)}


NODE_CLASS_MAPPINGS = {'PocketZvukZVidea_v1': PocketZvukZVidea, 'PocketZvukDoVidea_v1': PocketZvukDoVidea}
NODE_DISPLAY_NAME_MAPPINGS = {'PocketZvukZVidea_v1': 'Pocket Zvuk z videa v1', 'PocketZvukDoVidea_v1': 'Pocket Zvuk do videa v1'}
