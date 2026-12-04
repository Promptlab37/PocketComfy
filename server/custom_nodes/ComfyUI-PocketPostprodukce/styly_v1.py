
import copy
import os

FD = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonts').replace('\\', '/')

MLUVCI_BARVY = {'S1': '#FFD23F', 'S2': '#5CE1FF', 'S3': '#FF7AB6', 'S4': '#9BE564'}

STYLY = {
    'vyrazne_slovo': {
        'name': 'Výrazné slovo', 'font': f'{FD}/Montserrat-Black.ttf', 'case': 'upper',
        'size': 0.052, 'size_landscape': 0.075, 'size_square': 0.064, 'cps': 0, 'line_height': 1.18, 'space': 0.24, 'color': '#FFFFFF',
        'outline': 0.06, 'outline_color': '#000000',
        'shadow': {'type': 'comp', 'dx': 0.0, 'dy': 0.07, 'blur': 0.0, 'color': '#000000', 'alpha': 0.6},
        'chunk': {'mode': 'words', 'max_words': 3, 'max_chars': 16}, 'cpl_portrait': 10, 'cpl_landscape': 20,
        'max_lines': 2, 'lead': 0.0, 'hold': 0.35, 'min_dur': 0.3,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.80, 'valign': 'center'},
        'anchor_feed': {'y': 0.70, 'valign': 'center'},
        'in': {'type': 'pop', 'ms': 160, 'from': 0.82, 'over': 1.05}, 'out': {'type': 'cut'},
        'word': {'type': 'highlight_pop', 'scale': 1.12},
    },
    'karaoke': {
        'name': 'Karaoke', 'font': f'{FD}/InterTight-Black.ttf', 'case': None,
        'size': 0.044, 'size_landscape': 0.060, 'size_square': 0.052, 'cps': 17, 'min_dur': 0.84, 'line_height': 1.22, 'color': '#FFFFFF',
        'outline': 0.05, 'outline_color': '#0B0B12',
        'shadow': {'type': 'comp', 'dx': 0.0, 'dy': 0.05, 'blur': 0.12, 'color': '#000000', 'alpha': 0.5},
        'chunk': {'mode': 'line', 'max_chars': 44}, 'cpl_portrait': 16, 'cpl_landscape': 38, 'max_lines': 2,
        'lead': 0.12, 'hold': 0.45,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.82, 'valign': 'center'},
        'anchor_feed': {'y': 0.72, 'valign': 'center'},
        'in': {'type': 'fade_up', 'ms': 160, 'dy': 0.3}, 'out': {'type': 'fade', 'ms': 140},
        'word': {'type': 'wipe'},
    },
    'slovo_po_slove': {
        'name': 'Slovo po slově', 'font': f'{FD}/Anton-Regular.ttf', 'case': 'upper',
        'size': 0.060, 'size_landscape': 0.085, 'size_square': 0.072, 'cps': 0, 'line_height': 1.05, 'space': 0.22, 'color': '#FFFFFF',
        'outline': 0.035, 'outline_color': '#000000',
        'shadow': {'type': 'copy', 'dx': 0.08, 'dy': 0.08, 'color': 'speaker', 'alpha': 1.0},
        'chunk': {'mode': 'words', 'max_words': 3, 'max_chars': 20}, 'cpl_portrait': 14, 'cpl_landscape': 24,
        'max_lines': 2, 'lead': 0.0, 'hold': 0.4, 'min_dur': 0.3,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.80, 'valign': 'center'},
        'anchor_feed': {'y': 0.70, 'valign': 'center'},
        'in': {'type': 'none'}, 'out': {'type': 'shrink', 'ms': 100},
        'word': {'type': 'pop_in'},
    },
    'pruh_pribehu': {
        'name': 'Pruh příběhu', 'font': f'{FD}/InterTight-Bold.ttf', 'case': None,
        'size': 0.036, 'size_landscape': 0.055, 'size_square': 0.046, 'cps': 17, 'min_dur': 0.84, 'line_height': 1.28, 'color': '#FFFFFF', 'dim': '#8C8C92',
        'box': {'color': '#0E0E12', 'alpha': 0.80, 'pad_x': 0.6, 'pad_y': 0.45, 'radius': 0.45, 'stripe': 0.16},
        'chunk': {'mode': 'line', 'max_chars': 50}, 'cpl_portrait': 18, 'cpl_landscape': 40, 'max_lines': 2,
        'lead': 0.15, 'hold': 0.6,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.88, 'valign': 'bottom'},
        'anchor_feed': {'y': 0.78, 'valign': 'bottom'},
        'in': {'type': 'fade_up', 'ms': 200, 'dy': 0.4}, 'out': {'type': 'fade', 'ms': 160},
        'word': {'type': 'dim_to_bright'},
    },
    'filmove': {
        'name': 'Filmové', 'font': f'{FD}/Inter-SemiBold.ttf', 'case': None,
        'size': 0.034, 'size_landscape': 0.058, 'size_square': 0.046, 'cps': 17, 'line_height': 1.30, 'color': '#FFFFFF',
        'speaker_tint': {'S1': '#FFF4D6', 'S2': '#E2F4FF'},
        'outline': 0.03, 'outline_color': '#000000',
        'shadow': {'type': 'comp', 'dx': 0.0, 'dy': 0.03, 'blur': 0.22, 'color': '#000000', 'alpha': 0.75},
        'chunk': {'mode': 'line', 'max_chars': 52}, 'cpl_portrait': 22, 'cpl_landscape': 42, 'max_lines': 2,
        'lead': 0.0, 'hold': 0.8, 'min_dur': 0.84,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.88, 'valign': 'bottom'},
        'anchor_feed': {'y': 0.78, 'valign': 'bottom'},
        'in': {'type': 'fade', 'ms': 100}, 'out': {'type': 'fade', 'ms': 100},
        'word': {'type': 'none'},
    },



    'inter_blue': {
        'name': 'Inter Blue', 'font': f'{FD}/InterTight-Bold.ttf', 'case': None,
        'size': 0.043, 'size_landscape': 0.072, 'size_square': 0.057, 'cps': 17, 'line_height': 1.22, 'color': '#FFFFFF',
        'outline': 0.14, 'outline_color': '#1A178F',
        'shadow': {'type': 'comp', 'dx': 0.0, 'dy': 0.02, 'blur': 0.04, 'color': '#000000', 'alpha': 0.6},
        'chunk': {'mode': 'line', 'max_chars': 48}, 'cpl_portrait': 18, 'cpl_landscape': 36, 'max_lines': 2,
        'lead': 0.0, 'hold': 0.8, 'min_dur': 0.84,
        'anchor_portrait': {'y': 0.75, 'valign': 'bottom'}, 'anchor_landscape': {'y': 0.88, 'valign': 'bottom'},
        'anchor_feed': {'y': 0.78, 'valign': 'bottom'},
        'in': {'type': 'fade', 'ms': 140}, 'out': {'type': 'fade', 'ms': 160},
        'word': {'type': 'none'},
    },
    'komiksova_bublina': {
        'name': 'Komiksová bublina', 'font': f'{FD}/Bangers-Regular.ttf', 'case': 'upper',
        'size': 0.040, 'size_landscape': 0.060, 'size_square': 0.050, 'cps': 17, 'min_dur': 0.84, 'line_height': 1.12, 'space': 0.22, 'color': '#141414',
        'outline': 0.10, 'outline_color': '#111111',
        'bubble': {'pad': 0.40, 'tail_base': 0.8, 'tail_max': 1.3},
        'bubble_tint': {'S1': '#FFF3C4', 'S2': '#DDF5FF'},
        'chunk': {'mode': 'line', 'max_chars': 40}, 'cpl_portrait': 11, 'cpl_landscape': 22, 'max_lines': 3,
        'lead': 0.05, 'hold': 0.5,
        'anchor_portrait': {'y': 0.3, 'valign': 'center'}, 'anchor_landscape': {'y': 0.3, 'valign': 'center'},
        'anchor_feed': {'y': 0.3, 'valign': 'center'},
        'in': {'type': 'bubble', 'ms': 200}, 'out': {'type': 'shrink', 'ms': 120},
        'word': {'type': 'none'},

        'safe_portrait': {'top': 0.16, 'bottom': 0.37, 'left': 0.07, 'right': 0.18},
    },
}




STYLY['akcni_3d'] = {
    'name': 'Akční 3D', 'font': f'{FD}/Montserrat-Black.ttf', 'case': 'upper',
    'size': 0.052, 'size_landscape': 0.072, 'size_square': 0.060, 'cps': 0, 'line_height': 1.2, 'space': 0.42,
    'color': '#FFFFFF', 'accent': '#FFA228', 'shadow_color': '#000000',
    'chunk': {'mode': 'words', 'max_words': 3, 'max_chars': 18}, 'cpl_portrait': 14, 'cpl_landscape': 26,
    'max_lines': 1, 'lead': 0.0, 'hold': 0.5, 'min_dur': 0.3,
    'anchor_portrait': {'y': 0.61, 'valign': 'center'}, 'anchor_landscape': {'y': 0.80, 'valign': 'center'},
    'anchor_feed': {'y': 0.70, 'valign': 'center'},
    'in': {'type': 'pop', 'frames': 3, 'from': 0.9}, 'out': {'type': 'cut'},
    'word': {'type': 'accent_longest', 'min_len': 6},
    'engine': 'eevee', 'slova_whisper': True,
}

NAZVY_STYLU = ['filmove', 'karaoke', 'pruh_pribehu', 'vyrazne_slovo', 'slovo_po_slove', 'komiksova_bublina', 'akcni_3d', 'inter_blue']
VYCHOZI_STYL = 'filmove'
VETNE_STYLY = {k for k, v in STYLY.items() if v['chunk']['mode'] == 'line'}


ZONY = {

    'svisle': {'top': 0.15, 'bottom': 0.25, 'left': 0.178, 'right': 0.178},

    'nasirku': {'top': 0.10, 'bottom': 0.12, 'left': 0.10, 'right': 0.10},

    'feed': {'top': 0.10, 'bottom': 0.20, 'left': 0.10, 'right': 0.13},
}


def orientace(w, h):
    r = w / float(h)
    if r < 0.70:
        return 'svisle'
    if r > 1.30:
        return 'nasirku'
    return 'feed'


def styl_pro_video(nazev, w, h):
    if nazev not in STYLY:
        raise KeyError(nazev)
    st = copy.deepcopy(STYLY[nazev])
    o = orientace(w, h)
    zona = dict(ZONY[o])
    if o == 'svisle' and 'safe_portrait' in st:
        zona = dict(st['safe_portrait'])

    portrait = h > w
    klic = 'anchor_portrait' if o == 'svisle' else ('anchor_landscape' if o == 'nasirku' else 'anchor_feed')
    st['anchor_portrait' if portrait else 'anchor_landscape'] = st[klic]
    st['safe_portrait' if portrait else 'safe_landscape'] = zona
    if o == 'feed':

        st['cpl_portrait' if portrait else 'cpl_landscape'] = int(round((st['cpl_portrait'] + st['cpl_landscape']) / 2))

    st['size'] = st['size'] if o == 'svisle' else (st['size_landscape'] if o == 'nasirku' else st['size_square'])
    st['speaker_colors'] = dict(MLUVCI_BARVY)
    return st, o, zona
