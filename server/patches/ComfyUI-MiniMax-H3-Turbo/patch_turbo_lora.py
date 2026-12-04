# -*- coding: utf-8 -*-
"""Oprava ComfyUI-MiniMax-H3-Turbo (Larryvrh, Apache-2.0, commit 4274783) pro LoRA v jiných formátech.

Použití:  python patch_turbo_lora.py "<ComfyUI>/custom_nodes/ComfyUI-MiniMax-H3-Turbo/__init__.py"
Po aktualizaci balíku přes Manager spustit znovu a restartovat ComfyUI. Skript je idempotentní a před úpravou
uloží zálohu __init__.py.zaloha_pred_opravou.

Uzel MiniMaxH3TurboLoRA bez opravy tiše nepoužije LoRA s klíči "diffusion_model." (Turbo 8step v1.0,
Realističtější podání), ve formátu kohya "lora_unet_" (Detaily), LoKr/LoHa a LoRA s diff klíči (Eros Max):
v logu je "0 bypass adapters" a video vznikne bez nich. Oprava je změna souboru podle Apache-2.0, čl. 4(b).
"""
import json
import shutil
import sys

ZNACKA = "Pripony klicu LoRA podle formatu (PocketComfy"
PARY = json.loads('[["import comfy.patcher_extension\\nimport folder_paths\\n\\nSHIFT_V, SHIFT_A = 12.0, 3.0\\n", "import comfy.patcher_extension\\nimport folder_paths\\n\\n\\n# Pripony klicu LoRA podle formatu (PocketComfy 5. 10. 2026).\\nimport re as _re\\n_SUFFIX_FORMATU = _re.compile(\\n    r\\"\\\\.(lora_A|lora_B|lora_down|lora_up)\\\\.weight$\\"\\n    r\\"|\\\\.(alpha|dora_scale|diff|diff_b|set_weight|w_norm|b_norm\\"\\n    r\\"|lokr_w1|lokr_w2|lokr_w1_a|lokr_w1_b|lokr_w2_a|lokr_w2_b|lokr_t2\\"\\n    r\\"|hada_w1_a|hada_w1_b|hada_w2_a|hada_w2_b|hada_t1|hada_t2)$\\")\\n\\n\\ndef _adaln_ab(lora, name):\\n    \\"\\"\\"(A, B) nizkohodnostni aktualizace adaln, alpha/rank zapocitane do B; jinak None.\\"\\"\\"\\n    a = lora.get(name + \\".lora_A.weight\\")\\n    b = lora.get(name + \\".lora_B.weight\\")\\n    if a is None or b is None:\\n        a = lora.get(name + \\".lora_down.weight\\")\\n        b = lora.get(name + \\".lora_up.weight\\")\\n    if a is None or b is None:\\n        return None\\n    alpha = lora.get(name + \\".alpha\\")\\n    if alpha is not None:\\n        b = b * (float(alpha) / a.shape[0])\\n    return a, b\\n\\ndef _kohya_na_moduly(lora, dm):\\n    \\"\\"\\"Klice \\"lora_unet_<modul s podtrzitky>.<pripona>\\" -> \\"<modul s teckami>.<pripona>\\" podle skutecnych vah modelu\\n    (PocketComfy 8. 10. 2026). Jine klice beze zmeny; kohya klic bez odpovidajiciho modulu zustane (a nic nezmeni).\\"\\"\\"\\n    if not any(k.startswith(\\"lora_unet_\\") for k in lora):\\n        return lora\\n    mapa = {}\\n    for k in dm.state_dict().keys():\\n        if not k.endswith(\\".weight\\"):\\n            continue\\n        jm = k[:-len(\\".weight\\")]\\n        for kandidat in (jm, jm[:-len(\\".linear\\")] if jm.endswith(\\".linear\\") else None):\\n            if kandidat:\\n                mapa.setdefault(kandidat.replace(\\".\\", \\"_\\"), kandidat)\\n    out = {}\\n    for k, v in lora.items():\\n        if k.startswith(\\"lora_unet_\\"):\\n            zaklad = _SUFFIX_FORMATU.sub(\\"\\", k)\\n            pripona = k[len(zaklad):]\\n            modul = mapa.get(zaklad[len(\\"lora_unet_\\"):])\\n            out[(modul + pripona) if modul else k] = v\\n        else:\\n            out[k] = v\\n    return out\\n\\n\\nSHIFT_V, SHIFT_A = 12.0, 3.0\\n"], ["    sd_keys = set(new_model.model.state_dict().keys())\\n    n = 0\\n    for key, adapter in loaded.items():\\n        if key not in sd_keys:\\n            continue\\n        if isinstance(adapter, comfy.weight_adapter.LoRAAdapter):\\n", "    sd_keys = set(new_model.model.state_dict().keys())\\n    n = 0\\n    bezne = {}\\n    for key, adapter in loaded.items():\\n        if key not in sd_keys:\\n            continue\\n        if not isinstance(adapter, comfy.weight_adapter.WeightAdapterBase):\\n            # diff/diff_b/set (napr. extrakce celeho modelu) — bezne zaplatovani jako v jadre.\\n            bezne[key] = adapter\\n            continue\\n        if isinstance(adapter, comfy.weight_adapter.LoRAAdapter):\\n"], ["    if manager.get_hook_count() > 0:\\n        new_model.set_injections(\\"bypass_lora\\", injections)\\n    return n\\n\\n", "    if manager.get_hook_count() > 0:\\n        new_model.set_injections(\\"bypass_lora\\", injections)\\n    if bezne:\\n        n += len(new_model.add_patches(bezne, strength))\\n    return n\\n\\n"], ["        comfy.patcher_extension.WrappersMP.DIFFUSION_MODEL, \\"h3turbo\\", wrap)\\n    for name in adaln:                       # name = \\"....adaln_proj.linear\\"\\n        a = lora[name + \\".lora_A.weight\\"]\\n        b = lora[name + \\".lora_B.weight\\"] * strength\\n        key = \\"diffusion_model.\\" + name.rsplit(\\".linear\\", 1)[0]\\n        new_model.add_object_patch(\\n", "        comfy.patcher_extension.WrappersMP.DIFFUSION_MODEL, \\"h3turbo\\", wrap)\\n    for name in adaln:                       # name = \\"....adaln_proj.linear\\"\\n        a, b = _adaln_ab(lora, name)\\n        b = b * strength\\n        key = \\"diffusion_model.\\" + name.rsplit(\\".linear\\", 1)[0]\\n        new_model.add_object_patch(\\n"], ["        path = folder_paths.get_full_path(\\"loras\\", lora_name)\\n        lora = comfy.utils.load_torch_file(path, safe_load=True)\\n        dm = model.model.diffusion_model\\n        pruned = getattr(dm, \\"use_adaln_curves\\", False)\\n        modules = sorted({k.rsplit(\\".lora_\\", 1)[0] for k in lora})\\n        new_model = model.clone()\\n        mode = \\"merge\\" if low_vram else \\"bypass\\"\\n", "        path = folder_paths.get_full_path(\\"loras\\", lora_name)\\n        lora = comfy.utils.load_torch_file(path, safe_load=True)\\n        # Oprava 5. 10. 2026 (PocketComfy): LoRA s klici \\"diffusion_model.\\" (Turbo 8step v1.0, realism) jinak nenajdou zadny modul -> 0 bypass adapters.\\n        lora = {k[len(\\"diffusion_model.\\"):] if k.startswith(\\"diffusion_model.\\") else k: v for k, v in lora.items()}\\n        dm = model.model.diffusion_model\\n        # Oprava 8. 10. 2026 (PocketComfy): kohya/musubi klice \\"lora_unet_blocks_0_attn_out_proj.lora_down.weight\\"\\n        # (napr. Restore_Enhance_Improve_rank16_v1_H3-lora) jinak nenajdou zadny modul -> LoRA se tise nepouzije.\\n        lora = _kohya_na_moduly(lora, dm)\\n        pruned = getattr(dm, \\"use_adaln_curves\\", False)\\n        # Oprava 5. 10. 2026 (PocketComfy, LoRA ve Storyboardu): modul = klic bez pripony formatu\\n        # (lora_A/B, lora_down/up, alpha, LoKr, LoHa, diff). Driv jen \\".lora_\\" -> LoKr = 0 adapteru.\\n        modules = sorted({_SUFFIX_FORMATU.sub(\\"\\", k) for k in lora if _SUFFIX_FORMATU.search(k)})\\n        new_model = model.clone()\\n        mode = \\"merge\\" if low_vram else \\"bypass\\"\\n"], ["        if pruned:\\n            backbone = [m for m in modules if \\"adaln_proj\\" not in m]\\n            adaln = [m for m in modules if \\"adaln_proj\\" in m]\\n        else:\\n            backbone, adaln = modules, []\\n", "        if pruned:\\n            backbone = [m for m in modules if \\"adaln_proj\\" not in m]\\n            # Jen nizkohodnostni adaln jde vlozit pres E-grid; diff/LoKr na adaln pruned baze neumi.\\n            adaln = [m for m in modules if \\"adaln_proj\\" in m and _adaln_ab(lora, m) is not None]\\n        else:\\n            backbone, adaln = modules, []\\n"]]')


def main(cesta):
    with open(cesta, encoding="utf-8") as f:
        text = f.read()
    if ZNACKA in text:
        print("Oprava uz je nahrana, nic se nemeni.")
        return 0
    if any(text.count(s) != 1 for s, _ in PARY):
        print("Soubor neodpovida ocekavane verzi uzlu (4274783) - nic jsem nezmenil.")
        return 1
    shutil.copyfile(cesta, cesta + ".zaloha_pred_opravou")
    for s, n in PARY:
        text = text.replace(s, n, 1)
    with open(cesta, "w", encoding="utf-8", newline="") as f:
        f.write(text)
    print("Hotovo. Restartuj ComfyUI.")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
