# Spouštěč PocketComfy (ComfyUI, Higgs, Drama 3, Chat) – porty 8190 a 8191

Malá služba na počítači s ComfyUI. Díky ní aplikace v telefonu:

- **sama zapne ComfyUI**, když neběží, a na požádání ho vypne, ať je grafika volná (port 8190;
  ukončí jen ComfyUI, které sama spustila, a nikdy uprostřed generování),
- **namlouvá repliky hlasem z knihovny Higgs Audio** – spouštěč Higgs sám zapne, a před generováním videa ho vypne,
  ať je grafika volná,
- **namlouvá repliky s emocemi přes Fish Audio Drama 3** (běží v ComfyUI, spouštěč mu připraví hlas a pošle úlohu),
- **používá kartu Chat** s místním jazykovým modelem (llama.cpp `llama-server`).

Spouštěč sám nic nestahuje, poslouchá jen na `127.0.0.1` a ukončuje jen procesy, které sám spustil.
Všechno je volitelné: bez Higgse, Dramy nebo Chatu fungují ostatní karty aplikace normálně.

## Instalace

1. **Python 3.10+** na počítači (stačí ten, který používá ComfyUI nebo Higgs).
2. Zkopíruj `config.example.json` na `config.json` a vyplň cesty:
   - `comfyui_url`, `comfyui_dir` – tvoje ComfyUI; `comfyui_python` – Python, kterým ComfyUI spouštíš,
     `comfyui_parametry` – další parametry ComfyUI jako seznam (např. `["--use-sage-attention"]`),
   - `higgs.root` – složka Higgs Audio Studia (tam, kde je složka `app` a `voices`), `higgs.python` – jeho Python,
   - `chat.llama_server` – cesta k `llama-server.exe`, `chat.modely_dir` – složka s modely GGUF,
   - `ffmpeg` – cesta k `ffmpeg.exe`, pokud není v PATH.
3. Spusť **`Spustit-spoustec.bat`**. Kontrola v prohlížeči na tom počítači: `http://127.0.0.1:8191/status`.
4. **Přístup z telefonu:** spouštěč i Higgs poslouchají jen lokálně. Zpřístupni je jen ve svém soukromém
   tailnetu (Tailscale), ne do internetu:
   ```
   tailscale serve --bg --tcp 8190 tcp://127.0.0.1:8190
   tailscale serve --bg --tcp 8191 tcp://127.0.0.1:8191
   tailscale serve --bg --tcp 7860 tcp://127.0.0.1:7860
   ```
   V aplikaci pak stačí adresa počítače v Nastavení (spouštěč se hledá na stejné adrese, porty 8190 a 8191).

## Higgs Audio

Higgs Audio Studio: <https://github.com/Promptlab37/higgs-audio-studio-webui>. Hlasy z jeho knihovny (`voices/`)
spouštěč čte přímo z disku, takže je aplikace vidí i bez běžícího Higgse.

Built with Higgs TTS 3 licensed from Boson AI USA, Inc. Model Higgs je pod licencí Boson Higgs TTS 3 Research and
Non-Commercial License – jen pro nekomerční použití.

## Drama 3

Potřebuje v ComfyUI balík uzlů **ComfyUI-Drama3** (<https://github.com/PedroMarinhoDev/ComfyUI-Drama3>) a jeho váhy
podle návodu balíku (`drama3_w4a8experts_bf16.safetensors` v `models/diffusion_models`, `drama3_codec.safetensors`
v `models/vae`). Experti modelu drží v systémové RAM kolem 25 GB, spouštěč proto před úlohou kontroluje volnou paměť
(aspoň 28 GB). Hlas se bere z knihovny Higgs a musí mít přepis reference.

Built with Fish Audio. Model Drama 3 je pod licencí Fish Audio Community License.

## Chat

`llama-server` z projektu llama.cpp a model ve formátu GGUF ve složce `chat.modely_dir`. Seznam modelů, které
karta nabízí, je v `chat.py` (`MODELY`). Model se při generování obrázků a videí sám vypne, aby uvolnil grafiku.

## Pravidla použití

Klonuj a používej jen hlasy lidí, kteří s tím souhlasili. Nevytvářej obsah, který by se vydával za skutečný projev
skutečné osoby. Za obsah vytvořený pomocí aplikace odpovídá ten, kdo ho vytvoří a zveřejní.
