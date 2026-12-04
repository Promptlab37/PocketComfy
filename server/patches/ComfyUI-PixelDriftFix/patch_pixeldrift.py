# -*- coding: utf-8 -*-
"""Oprava ComfyUI-PixelDriftFix (Mozer, verze 1.0 i 1.1): nepoužít zvrhlou perspektivní matici.

Použití:  python patch_pixeldrift.py "<ComfyUI>/custom_nodes/ComfyUI-PixelDriftFix/pixel_drift_fix_node.py"
Po aktualizaci balíku přes Manager spustit znovu a restartovat ComfyUI. Skript je idempotentní (podruhé nic
nezmění) a před úpravou uloží zálohu .zaloha_pred_opravou.

Uzel srovnává výsledek úpravy na předlohu perspektivní maticí z RANSAC a kontroluje jen počet shodných bodů.
Při velké úpravě umí vyjít zvrhlá matice a z fotky vzniknou paprsky sbíhající se do jednoho bodu. Oprava pustí
dál jen matici, která odpovídá malému posunu; jinak jde výsledek dál bez srovnání.
"""
import shutil
import sys

ZNACKA = "# PocketComfy oprava matice v1"

FUNKCE = '''

''' + ZNACKA + '''
def _matice_rozumna(M, width, height):
    if M is None or not np.all(np.isfinite(M)):
        return False
    rohy = np.float32([[0, 0], [width - 1, 0], [width - 1, height - 1], [0, height - 1]])
    jmenovatel = M[2, 0] * rohy[:, 0] + M[2, 1] * rohy[:, 1] + M[2, 2]
    if np.any(jmenovatel <= 1e-6):
        return False
    p = cv2.perspectiveTransform(rohy.reshape(-1, 1, 2), M).reshape(-1, 2)
    if not np.all(np.isfinite(p)) or not cv2.isContourConvex(p.reshape(-1, 1, 2)):
        return False
    pomer = cv2.contourArea(p) / float(width * height)
    if not (0.7 <= pomer <= 1.4):
        return False
    return float(np.max(np.linalg.norm(p - rohy, axis=1))) <= 0.15 * float(np.hypot(width, height))

'''

VERZE = {
    "1.0 (62b79b8)": (
        "class PixelDriftFixNode:",
        "            # Calculate Global Layer",
        "            if not _matice_rozumna(M, width, height):\n"
        "                print(f\"[PixelDriftFix] Warning: degenerate homography in batch {i} (not a small drift). "
        "Passing edited image through.\")\n"
        "                output_tensors.append(edited_image[i])\n"
        "                continue\n\n",
    ),
    "1.1 (e716570)": (
        "def _fix_one(orig_bgr, mod_bgr, method, max_mesh_points, downscale, refine_ecc):",
        "    if method == \"mesh\":\n        warped = _warp_mesh(",
        "    if not _matice_rozumna(M_full, w, h):\n"
        "        print(\"[PixelDriftFix] Warning: degenerate homography (not a small drift). Passing edited image through.\")\n"
        "        return mod_bgr\n\n",
    ),
}


def main(cesta):
    with open(cesta, encoding="utf-8") as f:
        text = f.read()
    if ZNACKA in text:
        print("Oprava uz je nahrana, nic se nemeni.")
        return 0
    for verze, (kotva_funkce, kotva_kontroly, kontrola) in VERZE.items():
        if text.count(kotva_funkce) == 1 and text.count(kotva_kontroly) == 1:
            break
    else:
        print("Soubor neodpovida zadne zname verzi uzlu (1.0, 1.1) - nic jsem nezmenil.")
        return 1
    shutil.copyfile(cesta, cesta + ".zaloha_pred_opravou")
    text = text.replace(kotva_funkce, FUNKCE.lstrip("\n") + "\n" + kotva_funkce, 1)
    text = text.replace(kotva_kontroly, kontrola + kotva_kontroly, 1)
    print("Verze uzlu", verze)
    with open(cesta, "w", encoding="utf-8", newline="") as f:
        f.write(text)
    print("Hotovo. Restartuj ComfyUI.")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
