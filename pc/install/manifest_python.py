import datetime, json, re, subprocess, sys
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
PC = Path(__file__).resolve().parent.parent
VYNECHAT = {"torch", "torchvision", "torchaudio", "pip", "setuptools", "wheel"}


def jmeno(radek):
    return re.split(r"[=@ <>!~;]", radek, maxsplit=1)[0].strip().lower().replace("_", "-")


def main():
    py, comfy = sys.argv[1], Path(sys.argv[2])
    fr = subprocess.run([py, "-m", "pip", "freeze", "--all"], capture_output=True, text=True, check=True,
                        env={"PIP_CONFIG_FILE": "nul", "SYSTEMROOT": "C:\\Windows", "PYTHONIOENCODING": "utf-8"})
    radky = [r.strip() for r in fr.stdout.splitlines() if r.strip() and not r.startswith("#")]
    torch = {jmeno(r): r for r in radky if jmeno(r) in ("torch", "torchvision", "torchaudio")}
    zamek = sorted((r for r in radky if jmeno(r) not in VYNECHAT), key=str.lower)
    ver = subprocess.run([py, "-c", "import sys;print(sys.version.split()[0])"], capture_output=True, text=True).stdout.strip()
    hlavicka = [f"# Zámek verzí z ověřeného prostředí (Python {ver}, {datetime.date.today().isoformat()}), {len(zamek)} balíčků.",
                "# torch/torchvision/torchaudio jsou v manifest/python.json (index PyTorch). Instalace: pip install --no-deps -r."]
    (PC / "manifest" / "requirements-lock.txt").write_text("\n".join(hlavicka + zamek) + "\n", encoding="utf-8", newline="\n")
    print("zámek:", len(zamek), "balíčků; torch:", ", ".join(torch.values()))

    g = comfy / ".git"
    h = (g / "HEAD").read_text().strip()
    commit = h if not h.startswith("ref:") else (g / h[5:].strip()).read_text().strip()
    verze = re.search(r'__version__\s*=\s*"([^"]+)"', (comfy / "comfyui_version.py").read_text()).group(1)
    data = {"repo": "https://github.com/comfyanonymous/ComfyUI.git", "commit": commit, "verze": verze, "tag": "v" + verze, "datum": datetime.date.today().isoformat(),
            "pozn": "Ověřeno na čisté instalaci (Python 3.12, torch z manifest/python.json). ComfyUI se do repa nebalí (GPL-3), "
                    "instalátor ho stáhne na tento commit."
                    " Starší ComfyUI v režimu s existujícím ComfyUI = varování."}
    with open(PC / "manifest" / "comfyui.json", "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print("ComfyUI", verze, commit)


if __name__ == "__main__":
    main()
