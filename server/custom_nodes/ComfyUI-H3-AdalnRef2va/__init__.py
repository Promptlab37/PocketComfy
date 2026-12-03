import logging

import folder_paths
from safetensors import safe_open

KLIC_PRED = "diffusion_model."


def _bloky(spec):
    out = set()
    for cast in str(spec).replace(" ", "").split(","):
        if not cast:
            continue
        if "-" in cast:
            a, b = cast.split("-", 1)
            out.update(range(int(a), int(b) + 1))
        else:
            out.add(int(cast))
    return sorted(out)


class MiniMaxH3AdalnZRef2va:
    @classmethod
    def INPUT_TYPES(cls):
        return {"required": {
            "model": ("MODEL",),
            "ref2va": (folder_paths.get_filename_list("diffusion_models"),
                       {"default": "minimax_h3_ref2va_pruned_int8_convrot.safetensors"}),
            "bloky": ("STRING", {"default": "15-24"}),
            "final_layer": ("BOOLEAN", {"default": True}),
        }}

    RETURN_TYPES = ("MODEL",)
    FUNCTION = "patch"
    CATEGORY = "MiniMax H3"

    def patch(self, model, ref2va, bloky, final_layer):
        m = model.clone()
        sd = m.model_state_dict()
        cesta = folder_paths.get_full_path_or_raise("diffusion_models", ref2va)
        jmena = [f"blocks.{b}.adaln_proj.linear.{p}" for b in _bloky(bloky) for p in ("weight", "bias")]
        if final_layer:
            jmena += ["final_layer.adaln_proj.linear.weight", "final_layer.adaln_proj.linear.bias"]
        patche, chybi = {}, []
        with safe_open(cesta, "pt") as f:
            klice = set(f.keys())
            for j in jmena:
                zdroj = j if j in klice else ("model.diffusion_model." + j if "model.diffusion_model." + j in klice else None)
                cil = KLIC_PRED + j
                if zdroj is None or cil not in sd:
                    chybi.append(j)
                    continue
                r = f.get_tensor(zdroj)
                w = sd[cil]
                if r.shape != w.shape:
                    chybi.append(j)
                    continue
                patche[cil] = ((r.to(w.device, dtype=w.dtype if w.is_floating_point() else r.dtype).float() - w.float()).to(w.dtype),)
        m.add_patches(patche, 1.0)
        logging.info("[H3 adaln z ref2va] %d vah z %s (bloky %s, final_layer=%s), chybí %d: %s",
                     len(patche), ref2va, bloky, final_layer, len(chybi), chybi[:4])
        return (m,)


NODE_CLASS_MAPPINGS = {"MiniMaxH3AdalnZRef2va": MiniMaxH3AdalnZRef2va}
NODE_DISPLAY_NAME_MAPPINGS = {"MiniMaxH3AdalnZRef2va": "MiniMax H3 adaln z ref2va (PromptLab)"}
