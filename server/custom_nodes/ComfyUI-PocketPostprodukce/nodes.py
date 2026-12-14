import json
import os

from .spolecne_v1 import PostprodukceChyba, log_tisk, najdi_blender
from . import akcni_strih_v1, titulky_v1
from .styly_v1 import NAZVY_STYLU, VYCHOZI_STYL

try:
    import folder_paths
except ImportError:
    folder_paths = None

BLENDER = najdi_blender()


def _cesta_videa(nazev, co='Video'):
    nazev = (nazev or '').strip()
    if not nazev:
        raise PostprodukceChyba(f'Chybi vstup: {co}.')
    if folder_paths is None:
        return os.path.abspath(nazev)
    p = os.path.abspath(folder_paths.get_annotated_filepath(nazev))
    povolene = [os.path.abspath(d) for d in (folder_paths.get_input_directory(), folder_paths.get_output_directory(),
                                             folder_paths.get_temp_directory())]
    if not any(os.path.commonpath([d, p]) == d for d in povolene):
        raise PostprodukceChyba(f'{co} musi lezet ve slozce input, output nebo temp ComfyUI.')
    if not os.path.isfile(p):
        raise PostprodukceChyba(f'{co} nenalezeno: {nazev}')
    return p


def _vystupni_slozka():
    return folder_paths.get_output_directory() if folder_paths else None


def _temp():
    if not folder_paths:
        return None
    d = folder_paths.get_temp_directory()
    os.makedirs(d, exist_ok=True)
    return d


def _vysledek(cesta, zprava):
    text = json.dumps(zprava, ensure_ascii=False)
    if folder_paths is None:
        return {'ui': {}, 'result': (cesta, text)}
    out = os.path.abspath(folder_paths.get_output_directory())
    rel = os.path.relpath(cesta, out)
    sub = os.path.dirname(rel).replace('\\', '/')
    jmeno = os.path.basename(cesta)
    anot = (f'{sub}/{jmeno}' if sub else jmeno) + ' [output]'
    return {'ui': {'images': [{'filename': jmeno, 'subfolder': sub, 'type': 'output'}], 'animated': (True,),
                   'text': [text]},
            'result': (anot, text)}


def _otisk(*nazvy):
    o = []
    for n in nazvy:
        try:
            p = _cesta_videa(n) if n else ''
            o.append(f'{p}|{os.path.getmtime(p)}|{os.path.getsize(p)}' if p else '')
        except Exception:
            return float('nan')
    return '||'.join(o)


class PocketTitulky:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'video': ('STRING', {'default': '', 'multiline': False}),
                'styl': (NAZVY_STYLU, {'default': VYCHOZI_STYL}),
                'plan_repliky': ('STRING', {'default': '', 'multiline': True}),
            },
            'optional': {
                'zvuk_koren': ('STRING', {'default': '', 'multiline': False}),
            },
        }

    RETURN_TYPES = ('STRING', 'STRING')
    RETURN_NAMES = ('video', 'zprava')
    FUNCTION = 'titulky'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketPostprodukce'

    @classmethod
    def IS_CHANGED(cls, video, styl, plan_repliky, zvuk_koren=''):
        return _otisk(video, zvuk_koren)

    def titulky(self, video, styl, plan_repliky, zvuk_koren=''):
        log = log_tisk('PocketTitulky_v1')
        cesta = _cesta_videa(video)
        koren = _cesta_videa(zvuk_koren, 'Zvuk korene') if (zvuk_koren or '').strip() else None
        z = titulky_v1.vyrob_titulky(cesta, plan_repliky, styl, zvuk_koren=koren, vystupni_slozka=_vystupni_slozka(),
                                     pracovni_koren=_temp(), log=log)
        log(f"hotovo {z['cas_celkem_s']} s -> {z['vystup']}")
        return _vysledek(z['vystup'], z)


class PocketAkcniStrih:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'video': ('STRING', {'default': '', 'multiline': False}),
                'plan_repliky': ('STRING', {'default': '', 'multiline': True}),
            },
            'optional': {
                'styl': (list(akcni_strih_v1.STYLY), {'default': 'naraz'}),
                'smer': (list(akcni_strih_v1.SMERY), {'default': 'vlevo'}),
            },
        }

    RETURN_TYPES = ('STRING', 'STRING')
    RETURN_NAMES = ('video', 'zprava')
    FUNCTION = 'strih'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketPostprodukce'

    @classmethod
    def IS_CHANGED(cls, video, plan_repliky, styl='naraz', smer='vlevo'):
        return _otisk(video)

    def strih(self, video, plan_repliky, styl='naraz', smer='vlevo'):
        log = log_tisk('PocketAkcniStrih_v1')
        cesta = _cesta_videa(video)
        E = akcni_strih_v1.vyrob_akcni_strih(cesta, plan_repliky, vystupni_slozka=_vystupni_slozka(), log=log,
                                             styl=styl, smer=smer)
        zprava = {k: E.get(k) for k in ('verze', 'styl', 'smer', 'W', 'H', 'fps_zlomek', 'snimku', 'zabery', 'ochrana_reci', 'mluvci',
                                        'pointa', 'bez_efektu', 'tiche_zabery', 'casy_s', 'kontroly', 'prosel',
                                        'vystup', 'edl_soubor')}
        zprava['udalosti'] = E['udalosti']
        zprava['uzel'] = 'PocketAkcniStrih_v1'
        log(f"hotovo {E['casy_s']['celkem']} s -> {E['vystup']}")
        return _vysledek(E['vystup'], zprava)


class PocketRuchy:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {'video': ('STRING', {'default': '', 'multiline': False})},
            'optional': {
                'kontext': ('STRING', {'default': '', 'multiline': True}),
                'seed': ('INT', {'default': 1, 'min': 0, 'max': 2 ** 31 - 1}),
            },
        }

    RETURN_TYPES = ('STRING', 'STRING')
    RETURN_NAMES = ('video', 'zprava')
    FUNCTION = 'ruchy'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketPostprodukce'

    @classmethod
    def IS_CHANGED(cls, video, kontext='', seed=1):
        return _otisk(video)

    def ruchy(self, video, kontext='', seed=1):
        from . import ruchy_uzel_v2
        log = log_tisk('PocketRuchy_v1')
        z = ruchy_uzel_v2.vyrob_ruchy(_cesta_videa(video), vystupni_slozka=_vystupni_slozka(), log=log,
                                      kontext=kontext, seed=seed,
                                      vstupni_slozka=folder_paths.get_input_directory() if folder_paths else None)
        log(f"hotovo {z['cas_s']} s -> {z['vystup']}")
        return _vysledek(z['vystup'], z)


class PocketRychlost:

    @classmethod
    def INPUT_TYPES(cls):
        return {
            'required': {
                'snimky': ('IMAGE',),
                'video': ('STRING', {'default': '', 'multiline': False}),
                'nasobek': ('INT', {'default': 2, 'min': 1, 'max': 8}),
                'rychlost': ('FLOAT', {'default': 1.5, 'min': 0.5, 'max': 3.0, 'step': 0.05}),
            },
            'optional': {
                'od': ('FLOAT', {'default': 0.0, 'min': 0.0, 'max': 36000.0, 'step': 0.05}),
                'do': ('FLOAT', {'default': 0.0, 'min': 0.0, 'max': 36000.0, 'step': 0.05}),
                'nabeh': ('FLOAT', {'default': 0.5, 'min': 0.0, 'max': 5.0, 'step': 0.05}),
                'filename_prefix': ('STRING', {'default': 'PocketRychlost'}),
            },
        }

    RETURN_TYPES = ('STRING', 'STRING')
    RETURN_NAMES = ('video', 'zprava')
    FUNCTION = 'rychlost'
    OUTPUT_NODE = True
    CATEGORY = 'video/PocketPostprodukce'

    def rychlost(self, snimky, video, nasobek, rychlost, od=0.0, do=0.0, nabeh=0.5, filename_prefix='PocketRychlost'):
        from . import rychlost_v1
        log = log_tisk('PocketRychlost_v1')
        slozka = _vystupni_slozka() or os.getcwd()
        prefix = os.path.basename((filename_prefix or 'PocketRychlost').strip()) or 'PocketRychlost'
        k = 1
        while os.path.exists(os.path.join(slozka, f'{prefix}_{k:05d}_.mp4')):
            k += 1
        cil = os.path.join(slozka, f'{prefix}_{k:05d}_.mp4')
        z = rychlost_v1.zmen_rychlost(snimky, _cesta_videa(video), cil, nasobek, od, do, rychlost, nabeh, log=log)
        return _vysledek(cil, z)


NODE_CLASS_MAPPINGS = {'PocketAkcniStrih_v1': PocketAkcniStrih, 'PocketRuchy_v1': PocketRuchy,
                       'PocketRychlost_v1': PocketRychlost}
NODE_DISPLAY_NAME_MAPPINGS = {'PocketAkcniStrih_v1': 'Pocket Akční střih v1 (CPU)', 'PocketRuchy_v1': 'Pocket Ruchy v1 (Stable Audio Open)',
                              'PocketRychlost_v1': 'Pocket Rychlost pohybu v1 (CPU)'}
if BLENDER or os.name == 'nt':
    NODE_CLASS_MAPPINGS['PocketTitulky_v1'] = PocketTitulky
    NODE_DISPLAY_NAME_MAPPINGS['PocketTitulky_v1'] = 'Pocket Titulky v1 (Blender)'
else:
    print('[PocketPostprodukce] Blender 5.x nenalezen - uzel PocketTitulky_v1 se neregistruje '
          '(nastav POCKET_BLENDER=cesta\\blender.exe).')
