import json, os, re, sys
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
PC = Path(__file__).resolve().parent.parent
KOREN = PC.parent

BALIKY = [
    ("ComfyUI-ALLinONE-MinimaxH3", "https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3", "All in One, Dialogy", "zamek", False),
    ("ComfyUI-Spectrum-MiniMax-H3", "https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3", "Dlouhé video", "zamek", False),
    ("rgthree-comfy", "https://github.com/rgthree/rgthree-comfy", "video karty, Výměna tváře", "zamek", False),
    ("ComfyUI-KJNodes", "https://github.com/kijai/ComfyUI-KJNodes", "video karty, živý náhled, Výměna tváře", "zamek", False),
    ("RES4LYF", "https://github.com/ClownsharkBatwing/RES4LYF", "Výměna tváře (Qwen 2.1)", "zamek", False),
    ("ComfyUI-VideoHelperSuite", "https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite", "video karty", "zamek", False),
    ("ComfyUI-MiniMaxH3-TeaCache", "https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache", "video karty (zrychlení)", "zamek", True),
    ("ComfyUI-H3-Motion-Context-MultiRef", "https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef", "Dlouhé video", "zamek", False),
    ("Comfyui_Minimax_h3_latent_Upscaler", "https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler", "Rychlé video, Dlouhé video", "zamek", False),
    ("Minimax-H3-Latent-Continuation", "https://github.com/SatoDive/Minimax-H3-Latent-Continuation", "Long MiniMax, Film ze storyboardu", "zamek", False),
    ("ComfyUI-MiniMax-H3-Turbo", "https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo", "Long MiniMax, Film ze storyboardu", "zamek", False),
    ("MaskVidExperiments", "https://github.com/drozbay/MaskVidExperiments", "Upravit video (Přemalovat)", "zamek", False),
    ("ComfyUI-Fantastic-MiniMaxH3-PromptBuilder", "https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder", "postavy uložené na počítači (RefMod)", "zamek", False),
    ("ComfyUI-SeedVR2_VideoUpscaler", "https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler", "Zvětšit fotku, Vylepšit video", "zamek", False),
    ("praveen-tools", "https://github.com/Praveenhalder/praveen-tools", "Zvětšit fotku", "zamek", False),
    ("ComfyUI-Smart-Upscaler", "https://github.com/HallettVisual/ComfyUI-Smart-Upscaler", "Zvětšit fotku (chytré zvětšení)", "zamek", False),
    ("ComfyUI-BingImageSelector", "https://github.com/concarne000/ComfyUI-BingImageSelector", "Hledat obrázky na internetu", "zamek", True),
    ("ComfyUI-DLSS5-Enhancer", "https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer", "Zvětšit fotku (DLSS 5, po instalaci install_runtime.py)", "zamek", True),
    ("ComfyUI-ReCaVSR", "https://github.com/PedroMarinhoDev/ComfyUI-ReCaVSR", "Vylepšit video (ReCaVSR)", "bez", True),
    ("ComfyUI_Nvidia_VFX_Nodes", "https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes", "Vylepšit video (RTX), Film ze storyboardu (Doostřit)", "zamek", True),
    ("ComfyUI-KSR-Unofficial", "https://github.com/the-aSak/ComfyUI-KSR-Unofficial", "Zvětšit fotku (Kandinsky ImageSR)", "zamek", False),
    ("ComfyUI-Optical-Realism", "https://github.com/skatardude10/ComfyUI-Optical-Realism", "Zvětšit fotku (realistická fotka)", "zamek", False),
    ("ComfyUI_Seed-VC", "https://github.com/billwuhao/ComfyUI_Seed-VC", "Upravit video (Změnit hlas)", "seedvc", False),
    ("ComfyUI-Drama3", "https://github.com/PedroMarinhoDev/ComfyUI-Drama3", "Dialogy (hlasy Drama 3)", "zamek", True),
    ("ComfyUI-Inpaint-CropAndStitch", "https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch", "Domalovat, Výměna tváře", "zamek", False),
    ("ComfyUI-AusBoss", "https://github.com/ausboss/ComfyUI-AusBoss", "Domalovat (Rozšířit)", "zamek", False),
    ("ComfyUI-PixelDriftFix", "https://github.com/Mozer/ComfyUI-PixelDriftFix", "Úprava obrázku, Oprava fotky", "bez", False),
    ("ComfyUI_essentials", "https://github.com/cubiq/ComfyUI_essentials", "Výměna tváře", "zamek", False),
    ("ComfyUI-Impact-Pack", "https://github.com/ltdrdata/ComfyUI-Impact-Pack", "Výměna tváře", "zamek", False),
    ("ComfyUI-GGUF", "https://github.com/city96/ComfyUI-GGUF", "Obrázek (ERNIE, modely v GGUF)", "zamek", False),
    ("MiniMax-H3-Prompt-Rewriter-ComfyUI", "https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI", "Vylepšit zadání u videa", "zamek", True),
    ("ComfyUI-llama-cpp_vlm", "https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm", "Vylepšit zadání u obrázků, překlad, návrh záběrů", "zamek", True),
]
NASE = [
    ("ComfyUI-PocketDuckMix", "Film ze storyboardu (hudba, Doostřit)", "zamek"),
    ("ComfyUI-PocketPrevis", "Režie scény, Upravit video (Změnit hlas)", "zamek"),
    ("ComfyUI-H3-AdalnRef2va", "Film ze storyboardu (Singularity drží hlas)", "zamek"),
    ("ComfyUI-PocketPostprodukce", "Film ze storyboardu (Akční střih, Titulky, Ruchy), Upravit video – Rychlost pohybu", "zamek"),
    ("ComfyUI-H3-NativeAudioLock", "Dokončení filmu (Regenerovat 2K)", "zamek"),
    ("ComfyUI-H3-TesseractOCR", "Film ze storyboardu (čtení popisků, potřebuje Tesseract)", "zamek"),
]


def head(g: Path):
    h = (g / "HEAD").read_text().strip()
    if not h.startswith("ref:"):
        return h
    ref = h[5:].strip()
    if (g / ref).exists():
        return (g / ref).read_text().strip()
    pr = g / "packed-refs"
    if pr.exists():
        for r in pr.read_text().splitlines():
            if r.endswith(" " + ref):
                return r.split()[0]
    return None


def origin(g: Path):
    m = re.search(r'\[remote "origin"\][^\[]*?url\s*=\s*(\S+)', (g / "config").read_text(errors="replace"), re.S)
    return m.group(1) if m else None


def norm(u):
    return (u or "").lower().rstrip("/").removesuffix(".git")


def main():
    if len(sys.argv) < 2:
        print(__doc__ if __doc__ else "python manifest_uzly.py <ComfyUI>/custom_nodes [--jen-vypis]")
        sys.exit(2)
    cn = Path(sys.argv[1])
    chyby = 0
    vystup = []
    for nazev, url, karty, pip, volitelny in BALIKY:
        g = cn / nazev / ".git"
        if not g.is_dir():
            print(f"  ! {nazev}: v {cn} chybí nebo nemá .git")
            chyby += 1
            continue
        c, o = head(g), origin(g)
        if not c or not re.fullmatch(r"[0-9a-f]{40}", c):
            print(f"  ! {nazev}: nečitelný commit {c!r}")
            chyby += 1
            continue
        if norm(o) != norm(url):
            print(f"  ! {nazev}: origin {o} se liší od {url}")
            chyby += 1
        vystup.append({"nazev": nazev, "zdroj": "git", "url": url, "commit": c, "pip": pip, "volitelny": volitelny, "karty": karty})
    for nazev, karty, pip in NASE:
        cesta = f"server/custom_nodes/{nazev}"
        if not (KOREN / cesta / "__init__.py").exists():
            print(f"  ! {nazev}: v repozitáři chybí {cesta}/__init__.py")
            chyby += 1
        vystup.append({"nazev": nazev, "zdroj": "nas", "cesta": cesta, "pip": pip, "volitelny": False, "karty": karty})
    for x in vystup:
        print(f"  {x['nazev']:44s} {x.get('commit', 'náš')[:9]:9s} {x['pip']:6s} {'volitelný' if x['volitelny'] else ''}")
    print(f"balíků: {len(vystup)}, chyb: {chyby}")
    if chyby:
        sys.exit(1)
    if "--jen-vypis" in sys.argv:
        return
    cil = PC / "manifest" / "custom_nodes.json"
    with open(cil, "w", encoding="utf-8", newline="\n") as f:
        json.dump(vystup, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print("zapsáno", cil)


if __name__ == "__main__":
    main()
