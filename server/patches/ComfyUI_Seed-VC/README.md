# Úpravy uzlu ComfyUI_Seed-VC (billwuhao, commit 02c0cb8) pro Změnit hlas (6.31)

Na serveru s novějším huggingface_hub / torchaudio uzel bez úprav spadne:

1. `seedvcnode.py` → nahradit `custom_nodes/ComfyUI_Seed-VC/seedvcnode.py`
   (ukládání zvuku přes soundfile; `torchaudio.save` teď vyžaduje torchcodec).
2. `bigvgan.py` → nahradit `custom_nodes/ComfyUI_Seed-VC/seed_vc/modules/bigvgan/bigvgan.py`
   (výchozí hodnoty `proxies` a `resume_download` v `_from_pretrained`).

Knihovny: `pip install librosa munch argbind pyloudnorm julius ffmpy pystoi torch-stoi flatten-dict markdown2 randomname importlib_resources`,
`pip install --no-deps descript-audiotools==0.7.2`, `pip install tensorboard "protobuf==<tvoje stávající verze>"`.
**Ne** `pip install -r requirements.txt` — `descript-audio-codec` stáhne protobuf 3.19 a rozbije jiné uzly
(řádek z requirements.txt smazat, ať ho ComfyUI-Manager nestáhne sám).

Modely do `models/TTS` podle README uzlu (Seed-VC DiT whisper_small_wavenet + f0_44k, campplus, rmvpe → `TTS/Seed-VC`;
`bigvgan_v2_22khz_80band_256x`, `bigvgan_v2_44khz_128band_512x`, `whisper-small` → `TTS/`). Celkem asi 3,2 GB.
