# -*- coding: utf-8 -*-
"""RefMod postavy v navazovani useku (SatoDive Minimax-H3-Latent-Continuation, commit 4142527).

Pouziti:  python patch_refmods.py "<ComfyUI>/custom_nodes/Minimax-H3-Latent-Continuation/nodes.py"
Po aktualizaci balicku pres Manager spustit znovu a restartovat ComfyUI. Skript je idempotentni (podruhe nic nezmeni)
a pred upravou ulozi zalohu nodes.py.zaloha_pred_refmods.

Co pridava: uzel MiniMaxH3EasyContextSegments_SatoDive ma volitelny vstup `refmods` (H3_REF_MODS z uzlu
MiniMaxH3RefModStack balicku ComfyUI-Fantastic-MiniMaxH3-PromptBuilder). Kazdy usek pak dostane RefMod postavy stejne,
jako je dava RefMod Text Encode: snimky pro textovy enkoder (ulozene v RefModu) a blok reference pro DiT
(mod.ref_block). Cislovani jako v RefMod Text Encode: nejdriv media (obrazky, videa, zvuky), pak RefMody,
kazdy druh pokracuje ve svem poradi (<Video N> po videich z medii).
"""
import sys

ZNACKA = "# PocketComfy RefMods v1"

HELPER = '''

''' + ZNACKA + '''
def _pocket_fantastic_refmod_nodes():
    import sys as _sys
    for _name, _mod in list(_sys.modules.items()):
        if _name.endswith("refmod_nodes") and "Fantastic" in _name and hasattr(_mod, "encoder_view"):
            return _mod
    raise RuntimeError("RefMod postavy potrebuji balicek ComfyUI-Fantastic-MiniMaxH3-PromptBuilder")


def _pocket_refmod_refs(refmods, video_vae):
    """Polozky pro textovy enkoder a bloky reference RefModu, jako MiniMaxH3FantasticRefModTextEncode."""
    rn = _pocket_fantastic_refmod_nodes()
    items, blocks, kinds = [], [], []
    for mod, strength in [(m, s) for m, s in rn.check_bundle(refmods, "MiniMax H3 Easy RefMods") if s > 0]:
        block = mod.ref_block(strength)
        if block is None:
            continue
        block["refmod"] = True
        kind = block["kind"]
        item = {"type": kind}
        if kind != "audio":
            frames, times, _how = rn.encoder_view(mod, video_vae, 24.0)
            frames = rn.soften(frames, strength, mod.latent_h, mod.latent_w)
            if kind == "image":
                item["data"] = frames[:1].clone()
            elif getattr(mod, "source", "") == "stack":
                idx = rn.stack_picks(frames.shape[0], "every 4th", 8)
                item["data"], item["timestamps"] = frames[idx], [i / 2 for i in range(len(idx))]
            else:
                item["data"] = frames.clone()
                item["timestamps"] = times
        items.append(item)
        blocks.append(block)
        kinds.append(kind)
    print(f"[MiniMax H3 Easy] RefMods: {len(blocks)} ({', '.join(kinds)})")
    return items, blocks
'''

UPRAVY = [
    # 1) vstup uzlu
    ('''            "seed_latent": ("LATENT",),
            "prompt_optimizer_resources": ("STRING", {"default": "", "hidden": True}),''',
     '''            "seed_latent": ("LATENT",),
            "refmods": ("H3_REF_MODS",),  ''' + ZNACKA + '''
            "prompt_optimizer_resources": ("STRING", {"default": "", "hidden": True}),'''),
    # 2) RefMody jdou s plánem do každého úseku (stejnou cestou jako síly referencí)
    ('''        "ref_strengths": kwargs.get("ref_strengths", ""),
    }''',
     '''        "ref_strengths": kwargs.get("ref_strengths", ""),
    }
    if kwargs.get("refmods") is not None:  ''' + ZNACKA + '''
        out["refmods"] = kwargs.get("refmods")'''),
    # 3) podminka useku
    ('''    latent, frame_count = h3._empty_av_latent(width, height, length)
    ref_items = []
    ref_blocks = []''',
     '''    latent, frame_count = h3._empty_av_latent(width, height, length)
    refmods = kwargs.pop("refmods", None)  ''' + ZNACKA + '''
    ref_items = []
    ref_blocks = []'''),
    ('''    if not ref_items or all(item.get("type") == "audio" for item in ref_items):
        raise ValueError("Reference mode needs at least one image or video")''',
     '''    if refmods is not None:  ''' + ZNACKA + '''
        _rm_items, _rm_blocks = _pocket_refmod_refs(refmods, bundle.video_vae)
        ref_items.extend(_rm_items)
        ref_blocks.extend(_rm_blocks)

    if not ref_items or all(item.get("type") == "audio" for item in ref_items):
        raise ValueError("Reference mode needs at least one image or video")'''),
    # 3b) kontrola médií: s RefMod postavou smí úsek mít jen nahrávky (postava = video reference z RefModu)
    ('''def _validate_reference_media(items: list[_MediaInput], scope: str = "Reference mode") -> None:''',
     '''def _validate_reference_media(items: list[_MediaInput], scope: str = "Reference mode", allow_audio_only: bool = False) -> None:  ''' + ZNACKA),
    ('''    if counts["image"] == 0 and counts["video"] == 0:
        raise ValueError(f"{scope} needs an image or video in addition to audio")''',
     '''    if counts["image"] == 0 and counts["video"] == 0 and not allow_audio_only:  ''' + ZNACKA + '''
        raise ValueError(f"{scope} needs an image or video in addition to audio")'''),
    ('''        uses_media = source_audio is not None''',
     '''        uses_media = source_audio is not None or (ref_strength_kwargs or {}).get("refmods") is not None  ''' + ZNACKA),
    ('''                _validate_reference_media(media, f"Context Segment {index}")''',
     '''                _validate_reference_media(media, f"Context Segment {index}",
                                          allow_audio_only=(ref_strength_kwargs or {}).get("refmods") is not None)  ''' + ZNACKA),
    ('''        _validate_reference_media(media, "Segment Sample Step")''',
     '''        _validate_reference_media(media, "Segment Sample Step",
                                  allow_audio_only=(plan.get("ref_strength_kwargs") or {}).get("refmods") is not None)  ''' + ZNACKA),
    # 4) úsek jen s RefMod postavou (bez fotek a nahrávek) jde taky referenční cestou
    ('''            if items:
                conditioning, latent = _reference_conditioning(''',
     '''            if items or (plan.get("ref_strength_kwargs") or {}).get("refmods") is not None:  ''' + ZNACKA + '''
                conditioning, latent = _reference_conditioning('''),
    ('''        if items:
            conditioning, latent = _reference_conditioning(''',
     '''        if items or (plan.get("ref_strength_kwargs") or {}).get("refmods") is not None:  ''' + ZNACKA + '''
            conditioning, latent = _reference_conditioning('''),
    ('''            if items:
                conditioning, _unused_latent = _reference_conditioning(''',
     '''            if items or (plan.get("ref_strength_kwargs") or {}).get("refmods") is not None:  ''' + ZNACKA + '''
                conditioning, _unused_latent = _reference_conditioning('''),
]


def main(cesta):
    s = open(cesta, encoding="utf-8", newline="").read()
    if ZNACKA in s:
        print("uz zaplatovano, beze zmeny")
        return
    crlf = "\r\n" in s
    nl = (lambda t: t.replace("\r\n", "\n").replace("\n", "\r\n")) if crlf else (lambda t: t)
    upravy = [(nl(a), nl(b)) for a, b in UPRAVY]
    global HELPER
    HELPER = nl(HELPER)
    for a, b in upravy:
        if s.count(a) != 1:
            raise SystemExit(f"nenalezeno presne jednou (jina verze balicku?): {a[:80]!r}")
        s = s.replace(a, b)
    kotva = nl("\ndef _reference_conditioning(")
    if s.count(kotva) != 1:
        raise SystemExit("nenalezena funkce _reference_conditioning")
    s = s.replace(kotva, HELPER + kotva)
    zaloha = cesta + ".zaloha_pred_refmods"
    open(zaloha, "w", encoding="utf-8", newline="").write(open(cesta, encoding="utf-8", newline="").read())
    open(cesta, "w", encoding="utf-8", newline="").write(s)
    print("zaplatovano, zaloha:", zaloha)


if __name__ == "__main__":
    main(sys.argv[1])
