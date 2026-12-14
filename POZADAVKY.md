***Česky** · [English](REQUIREMENTS.en.md)*

# Co je potřeba na počítači

Všechno počítá tvůj počítač s ComfyUI; appka i web na PC jen zadávají úlohy. Tenhle soubor vypisuje uzly a modely,
které karty používají. Seznam se vytváří z manifestů instalátoru (`pc/manifest/custom_nodes.json` a
`pc/manifest/modely.json`), takže odpovídá tomu, co instaluje [instalátor PC](INSTALACE.md).

**S instalátorem PC nic z toho ručně dělat nemusíš:** uzly nainstaluje na ověřených verzích a modely stáhne stránka
Modely podle karet, které vybereš. Ruční postup je pro ty, kdo appku používají s vlastním ComfyUI bez PC části.

Nemusíš mít všechno. Stačí uzly a modely pro karty, které opravdu používáš.

## Základ

- **ComfyUI 0.46.1** (s touto verzí je vše ověřené na čisté instalaci; minimum je 0.45.3 kvůli MiniMax H3 Image).
  Většina modelů (MiniMax H3, MiniMax H3 Image, Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6, Ming-Image 0.2, YuE2,
  TRELLIS.2, Depth Anything 3) má uzly přímo v jádře ComfyUI.
- Bez PC části: ComfyUI spuštěné s `--listen 0.0.0.0` a telefon ve stejné síti nebo ve VPN
  (např. [Tailscale](https://tailscale.com)). Doporučený je [ComfyUI-Manager](https://github.com/Comfy-Org/ComfyUI-Manager).

## Balíky uzlů

Připnutý commit je verze, se kterou je appka vyzkoušená; novější verze balíku může něco změnit.

| Balík | Karty | Připnutý commit | Volitelný |
|---|---|---|---|
| [ComfyUI-ALLinONE-MinimaxH3](https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3) | All in One, Dialogy | `9c9d94da20` | ne |
| [ComfyUI-Spectrum-MiniMax-H3](https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3) | Dlouhé video | `7df883bb23` | ne |
| [rgthree-comfy](https://github.com/rgthree/rgthree-comfy) | video karty, Výměna tváře | `bc48c6aaec` | ne |
| [ComfyUI-KJNodes](https://github.com/kijai/ComfyUI-KJNodes) | video karty, živý náhled, Výměna tváře | `a3e7a0ed74` | ne |
| [RES4LYF](https://github.com/ClownsharkBatwing/RES4LYF) | Výměna tváře (Qwen 2.1) | `cb2c312d97` | ne |
| [ComfyUI-VideoHelperSuite](https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite) | video karty | `775ae691ec` | ne |
| [ComfyUI-MiniMaxH3-TeaCache](https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache) | video karty (zrychlení) | `4cbb50d69c` | ano |
| [ComfyUI-H3-Motion-Context-MultiRef](https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef) | Dlouhé video | `361624fb40` | ne |
| [Comfyui_Minimax_h3_latent_Upscaler](https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler) | Rychlé video, Dlouhé video | `f34cadb19f` | ne |
| [Minimax-H3-Latent-Continuation](https://github.com/SatoDive/Minimax-H3-Latent-Continuation) | Long MiniMax, Film ze storyboardu | `4142527f8f` | ne |
| [ComfyUI-MiniMax-H3-Turbo](https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo) | Long MiniMax, Film ze storyboardu | `4274783a23` | ne |
| [MaskVidExperiments](https://github.com/drozbay/MaskVidExperiments) | Upravit video (Přemalovat) | `c32ed8c17e` | ne |
| [ComfyUI-Fantastic-MiniMaxH3-PromptBuilder](https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder) | postavy uložené na počítači (RefMod) | `22e719fe89` | ne |
| [ComfyUI-SeedVR2_VideoUpscaler](https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler) | Zvětšit fotku, Vylepšit video | `f7362118d6` | ne |
| [praveen-tools](https://github.com/Praveenhalder/praveen-tools) | Zvětšit fotku | `df17cf665f` | ne |
| [ComfyUI-Smart-Upscaler](https://github.com/HallettVisual/ComfyUI-Smart-Upscaler) | Zvětšit fotku (chytré zvětšení) | `62c9b2aff0` | ne |
| [ComfyUI-BingImageSelector](https://github.com/concarne000/ComfyUI-BingImageSelector) | Hledat obrázky na internetu | `17aab87ec9` | ano |
| [ComfyUI-DLSS5-Enhancer](https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer) | Zvětšit fotku (DLSS 5, po instalaci install_runtime.py) | `796ed5927a` | ano |
| [ComfyUI-ReCaVSR](https://github.com/PedroMarinhoDev/ComfyUI-ReCaVSR) | Vylepšit video (ReCaVSR) | `831769467c` | ano |
| [ComfyUI_Nvidia_VFX_Nodes](https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes) | Vylepšit video (RTX), Film ze storyboardu (Doostřit) | `38d790ded0` | ano |
| [ComfyUI-KSR-Unofficial](https://github.com/the-aSak/ComfyUI-KSR-Unofficial) | Zvětšit fotku (Kandinsky ImageSR) | `d4d6038c91` | ne |
| [ComfyUI-Optical-Realism](https://github.com/skatardude10/ComfyUI-Optical-Realism) | Zvětšit fotku (realistická fotka) | `565b6b2f57` | ne |
| [ComfyUI_Seed-VC](https://github.com/billwuhao/ComfyUI_Seed-VC) | Upravit video (Změnit hlas) | `02c0cb8b05` | ne |
| [ComfyUI-Drama3](https://github.com/PedroMarinhoDev/ComfyUI-Drama3) | Dialogy (hlasy Drama 3) | `cb44d7cbbe` | ano |
| [ComfyUI-Inpaint-CropAndStitch](https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch) | Domalovat, Výměna tváře | `6005efc02f` | ne |
| [ComfyUI-AusBoss](https://github.com/ausboss/ComfyUI-AusBoss) | Domalovat (Rozšířit) | `234bc7b5d8` | ne |
| [ComfyUI-PixelDriftFix](https://github.com/Mozer/ComfyUI-PixelDriftFix) | Úprava obrázku, Oprava fotky | `acc9bbbbd8` | ne |
| [ComfyUI_essentials](https://github.com/cubiq/ComfyUI_essentials) | Výměna tváře | `9d9f4bedfc` | ne |
| [ComfyUI-Impact-Pack](https://github.com/ltdrdata/ComfyUI-Impact-Pack) | Výměna tváře | `7185cc86a2` | ne |
| [ComfyUI-GGUF](https://github.com/city96/ComfyUI-GGUF) | Obrázek (ERNIE, modely v GGUF) | `6ea2651e7d` | ne |
| [MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) | Vylepšit zadání u videa | `e7a1a85cd3` | ano |
| [ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) | Vylepšit zadání u obrázků, překlad, návrh záběrů | `f2209cccb7` | ano |
| ComfyUI-PocketDuckMix (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu (hudba, Doostřit) | – | ne |
| ComfyUI-PocketPrevis (v tomto repozitáři, `server/custom_nodes`) | Režie scény, Upravit video (Změnit hlas) | – | ne |
| ComfyUI-H3-AdalnRef2va (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu (Singularity drží hlas) | – | ne |
| ComfyUI-PocketPostprodukce (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu (Akční střih, Titulky, Ruchy), Upravit video – Rychlost pohybu | – | ne |
| ComfyUI-H3-NativeAudioLock (v tomto repozitáři, `server/custom_nodes`) | Dokončení filmu (Regenerovat 2K) | – | ne |
| ComfyUI-H3-TesseractOCR (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu (čtení popisků, potřebuje Tesseract) | – | ne |

Vlastní balíky ze `server/custom_nodes` se instalují zkopírováním složky do `ComfyUI/custom_nodes/` a restartem
ComfyUI (PocketPostprodukce navíc `pip install -r requirements.txt`).

## Záplaty cizích balíků (`server/patches`)

Některé funkce potřebují malou úpravu cizího balíku. Instalátor PC je nasadí sám; ručně jde každý skript spustit
proti složce balíku (postup je v README u každé záplaty):

- **Minimax-H3-Latent-Continuation**: `patch_refmods.py` přidá postavy uložené na počítači (RefMod) do filmů
  z karty Film ze storyboardu a z dialogů.
- **ComfyUI-MiniMax-H3-Turbo**: `patch_turbo_lora.py`, bez ní uzel nepoužije část LoRA.
- **ComfyUI-PixelDriftFix**: `patch_pixeldrift.py` zabrání zdeformované fotce po velké úpravě.
- **ComfyUI_Seed-VC**: opravené soubory pro novější torchaudio a huggingface_hub (Změnit hlas).

Rozhoduje třída uzlu, ne jméno balíku: kontrola v appce ověřuje třídy.

## Modely

Složka je relativně k `ComfyUI/models/`. Kurzívou jsou karty, pro které je model volitelný. Velikosti a kontrolní
součty SHA-256 jsou v `pc/manifest/modely.json`; stránka Modely na PC je ověřuje při stahování.

| Soubor | Složka `models/` | Velikost | Karty (nutný / *volitelný*) | Zdroj | Licence |
|---|---|---|---|---|---|
| `10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21,0 GB | *Long MiniMax* | [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot) | MiniMax H3 Community License |
| `10Eros_Max_H3_test2_pruned_r128.safetensors` | `loras` | 1,3 GB | *Long MiniMax* | [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot) | MiniMax H3 Community License |
| `10Eros_Max_h3_TURBO-hybrid_beta5_int8.safetensors` | `diffusion_models` | 21,0 GB | *Long MiniMax* | [TenStrip/10Eros-Max](https://huggingface.co/TenStrip/10Eros-Max) | Viz stránka modelu |
| `ace_music_v1_flash_int8_convrot.safetensors` | `checkpoints` | 6,9 GB | *Hudba* | [Comfy-Org/ACE-Music-V1-Flash](https://huggingface.co/Comfy-Org/ACE-Music-V1-Flash) | ACE Music v1 Flash Community License |
| `ae.safetensors` | `vae` | 0,3 GB | *Zvětšit fotku* | [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo) | Viz stránka modelu |
| `ae.sft` | `vae` | 0,3 GB | *Výměna tváře*, *Domalovat* | [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo) | Viz stránka modelu |
| `ar_lora_inst_v3abc_comfyui.safetensors` | `loras/yue2` | 0,2 GB | *Film ze storyboardu*, *Obrázkový scénář* | [Mothersuperior/YuE2-instrumental-cot-full-loras](https://huggingface.co/Mothersuperior/YuE2-instrumental-cot-full-loras) | CC BY-NC 4.0 (jen nekomerčně) |
| `bfs_body_swap_v1.0_qwen_2.1.safetensors` | `loras` | 0,2 GB | *Výměna tváře* | [Alissonerdx/BFS-Best-Face-Swap](https://huggingface.co/Alissonerdx/BFS-Best-Face-Swap) | Viz stránka modelu |
| `bfs_head_v1.1_qwen_2.1.safetensors` | `loras` | 0,3 GB | Výměna tváře | [Alissonerdx/BFS-Best-Face-Swap](https://huggingface.co/Alissonerdx/BFS-Best-Face-Swap) | Viz stránka modelu |
| `birefnet.safetensors` | `background_removal` | 0,4 GB | 3D model | [Comfy-Org/BiRefNet](https://huggingface.co/Comfy-Org/BiRefNet) | Viz stránka modelu |
| `clip_l.safetensors` | `text_encoders` | 0,2 GB | *Výměna tváře*, *Domalovat* | [comfyanonymous/flux_text_encoders](https://huggingface.co/comfyanonymous/flux_text_encoders) | Viz stránka modelu |
| `clip_vision_h.safetensors` | `clip_vision` | 1,3 GB | Dance, Wan Animate, Pohyb postavy | [Comfy-Org/Wan_2.1_ComfyUI_repackaged](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged) | Viz stránka modelu |
| `comfyui_portrait_lora64.safetensors` | `loras` | 0,6 GB | *Výměna tváře* | [ali-vilab/ACE_Plus](https://huggingface.co/ali-vilab/ACE_Plus) | Viz stránka modelu |
| `cudart-llama-bin-win-cuda-12.4-x64.zip` | `pisatel/llama.cpp` | 0,4 GB | Pisatel filmu, Chat | https://github.com/ggml-org/llama.cpp/releases/download/b11700/cudart-llama-bin-win-cuda-12.4-x64.zip | Viz stránka modelu |
| `depth_anything_3_mono_large.safetensors` | `geometry_estimation` | 1,3 GB | *Zvětšit fotku* | [Comfy-Org/Depth-Anything-3](https://huggingface.co/Comfy-Org/Depth-Anything-3) | Viz stránka modelu |
| `dino_v3_L_naf_fp32.safetensors` | `clip_vision` | 1,2 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | Viz stránka modelu |
| `dino_v3_vit_l.safetensors` | `clip_vision` | 1,2 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | Viz stránka modelu |
| `elusarcas-qwen2-1-detailer-v1.safetensors` | `loras` | 0,1 GB | *Obrázek*, *Úprava obrázku*, Oprava fotky | [reverentelusarca/elusarcas-qwen-2.1-detail-enhancer-lora](https://huggingface.co/reverentelusarca/elusarcas-qwen-2.1-detail-enhancer-lora) | Viz stránka modelu |
| `ernie-image-turbo-Q8_0.gguf` | `diffusion_models` | 8,7 GB | *Obrázek* | [unsloth/ERNIE-Image-Turbo-GGUF](https://huggingface.co/unsloth/ERNIE-Image-Turbo-GGUF) | Viz stránka modelu |
| `film_net_fp16.safetensors` | `frame_interpolation` | 0,1 GB | Upravit video, Vylepšit video | [Comfy-Org/frame_interpolation](https://huggingface.co/Comfy-Org/frame_interpolation) | Viz stránka modelu |
| `flashdecoder.safetensors` | `recavsr` | 0,2 GB | *Vylepšit video* | [kopper/ReCaVSR](https://huggingface.co/kopper/ReCaVSR) | Viz stránka modelu |
| `flux-2-klein-9b.safetensors` | `diffusion_models` | 9,4 GB | *Obrázek*, *Úprava obrázku*, *Domalovat* | [black-forest-labs/FLUX.2-klein-9b-fp8](https://huggingface.co/black-forest-labs/FLUX.2-klein-9b-fp8) (gated) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `FLUX.1-Turbo-Alpha.safetensors` | `loras` | 0,7 GB | *Výměna tváře* | [alimama-creative/FLUX.1-Turbo-Alpha](https://huggingface.co/alimama-creative/FLUX.1-Turbo-Alpha) | Viz stránka modelu |
| `flux1-Fill-Dev_FP8.safetensors` | `diffusion_models` | 11,9 GB | *Výměna tváře*, *Domalovat* | [Academia-SD/flux1-Fill-Dev-FP8](https://huggingface.co/Academia-SD/flux1-Fill-Dev-FP8) | Viz stránka modelu |
| `flux2-vae.safetensors` | `vae` | 0,3 GB | *Obrázek*, *Úprava obrázku*, *Domalovat* | [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b) | Viz stránka modelu |
| `flux3-vae.safetensors` | `vae` | 0,3 GB | *Obrázek*, *Úprava obrázku* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `flux3_image_klein_sd_int8_convrot.safetensors` | `diffusion_models` | 5,8 GB | *Obrázek*, *Úprava obrázku* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `full_encoder_small_decoder.safetensors` | `vae` | 0,2 GB | *Úprava obrázku*, *Domalovat* | [black-forest-labs/FLUX.2-small-decoder](https://huggingface.co/black-forest-labs/FLUX.2-small-decoder) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `gemma-4-26B-A4B-it-mmproj-BF16.gguf` | `LLM/gemma-4-26B-heretic` | 1,2 GB | *Chat* | [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF) | Viz stránka modelu |
| `gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf` | `LLM/gemma-4-26B-heretic` | 16,8 GB | *All in One*, *Dialogy*, *Dlouhé video*, *Rychlé video*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář*, *Režie scény*, *Upravit video*, Chat | [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF) | Viz stránka modelu |
| `h3-realism-people-t2v-i2v-r2v.safetensors` | `loras` | 0,1 GB | *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [fal/MiniMax-H3-Realism-People-LoRA](https://huggingface.co/fal/MiniMax-H3-Realism-People-LoRA) | MiniMax H3 Community License |
| `h3_character_swap_pro4500_1000.safetensors` | `loras` | 0,2 GB | *Upravit video* | [akatz-ai/MiniMax-H3-Character-Swap-LoRA](https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA) | MiniMax H3 Community License |
| `Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf` | `LLM` | 1,2 GB | *All in One*, *Dialogy*, *Dlouhé video*, *Rychlé video*, *Obrázek*, *Storyboard*, *Úprava obrázku*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář*, *Režie scény*, *Upravit video* | [noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF) | Apache 2.0 |
| `Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf` | `LLM` | 5,0 GB | *All in One*, *Dialogy*, *Dlouhé video*, *Rychlé video*, *Obrázek*, *Storyboard*, *Úprava obrázku*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář*, *Režie scény*, *Upravit video* | [noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF) | Apache 2.0 |
| `kandinsky_imagesr_2.0.safetensors` | `diffusion_models` | 10,3 GB | *Zvětšit fotku* | [hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial](https://huggingface.co/hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial) | MIT |
| `lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors` | `loras` | 0,7 GB | *Dance*, *Wan Animate*, *Pohyb postavy* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | Viz stránka modelu |
| `lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors` | `loras` | 0,6 GB | *Upravit video* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | Viz stránka modelu |
| `llama-b11700-bin-win-cuda-12.4-x64.zip` | `pisatel/llama.cpp` | 0,3 GB | Pisatel filmu, Chat | https://github.com/ggml-org/llama.cpp/releases/download/b11700/llama-b11700-bin-win-cuda-12.4-x64.zip | MIT |
| `ming_image_0.2_design_int8_convrot.safetensors` | `diffusion_models` | 6,2 GB | *Obrázek*, *Úprava obrázku* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `ming_image_0.2_ling_mini_2.0_w4a8.safetensors` | `text_encoders` | 12,8 GB | *Obrázek*, *Úprava obrázku* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `ming_image_vae_bf16.safetensors` | `vae` | 0,3 GB | *Obrázek*, *Úprava obrázku* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf` | `LLM` | 1,4 GB | *All in One*, *Dialogy*, *Dlouhé video*, *Rychlé video*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář*, *Režie scény*, *Upravit video* | [pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF](https://huggingface.co/pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF) | Viz stránka modelu |
| `Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors` | `diffusion_models` | 21,0 GB | *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [WarmBloodAban/Minimax-h3_Singularity](https://huggingface.co/WarmBloodAban/Minimax-h3_Singularity) | MiniMax H3 Community License |
| `minimax_h3_audio_vae_fp32.safetensors` | `vae` | 0,6 GB | All in One, Dialogy, Dlouhé video, Rychlé video, Long MiniMax, Film ze storyboardu, Obrázkový scénář, Režie scény, Upravit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors` | `diffusion_models` | 22,9 GB | *Long MiniMax* | [Jackxuanxuan/MiniMax-H3-experimental](https://huggingface.co/Jackxuanxuan/MiniMax-H3-experimental) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2,0 GB | *All in One*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_4step_v1.2_768p_comfyui_bf16.safetensors` | `loras` | 2,0 GB | *All in One*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2,0 GB | *All in One*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors` | `loras` | 2,0 GB | *All in One*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors` | `loras` | 1,3 GB | *All in One* | [drozbay/MiniMax-H3-FastH3-Preview-LoRA](https://huggingface.co/drozbay/MiniMax-H3-FastH3-Preview-LoRA) | MiniMax H3 Community License |
| `minimax_h3_fl2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21,0 GB | All in One, Dialogy, Dlouhé video, Rychlé video, Long MiniMax, Film ze storyboardu, Obrázkový scénář, Režie scény, Upravit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors` | `model_patches` | 2,3 GB | Režie scény, *Upravit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_image_pruned_int8_convrot.safetensors` | `diffusion_models` | 21,0 GB | *Obrázek*, H3 Image, *Storyboard*, *Úprava obrázku* | [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image) | MiniMax H3 Community License |
| `minimax_h3_image_vae_fp16.safetensors` | `vae` | 1,2 GB | *Obrázek*, H3 Image, *Storyboard*, *Úprava obrázku* | [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image) | MiniMax H3 Community License |
| `minimax_h3_latent_upscaler_3d_fp16.safetensors` | `latent_upscale_models` | 0,7 GB | *Dlouhé video*, Rychlé video, *Long MiniMax* | [LBH-123-AI/Minimax_h3_latent_Upscaler](https://huggingface.co/LBH-123-AI/Minimax_h3_latent_Upscaler) | MiniMax H3 Community License |
| `minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors` | `loras` | 2,0 GB | Long MiniMax, Film ze storyboardu, Obrázkový scénář | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2,0 GB | *All in One*, *Dialogy*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_ref2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21,0 GB | All in One, Dialogy, Long MiniMax, Film ze storyboardu, Obrázkový scénář, *Upravit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors` | `loras` | 0,6 GB | *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `minimax_h3_turbo_v4_step600_pruned_comfyui.safetensors` | `loras` | 0,6 GB | *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `minimax_h3_video_vae_fp16.safetensors` | `vae` | 5,2 GB | All in One, Dialogy, Dlouhé video, Rychlé video, Long MiniMax, Film ze storyboardu, Obrázkový scénář, Režie scény, Upravit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_video_vae_int8_convrot.safetensors` | `vae` | 2,8 GB | Režie scény, *Upravit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `ministral-3-3b.safetensors` | `text_encoders` | 7,7 GB | *Obrázek* | [Comfy-Org/ERNIE-Image](https://huggingface.co/Comfy-Org/ERNIE-Image) | Viz stránka modelu |
| `mmproj-SbReader-v1.gguf` | `LLM/sbreader` | 1,2 GB | Film ze storyboardu | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | Viz stránka modelu |
| `moge_2_vitl_normal_fp16.safetensors` | `geometry_estimation` | 0,7 GB | *3D model* | [Comfy-Org/MoGe](https://huggingface.co/Comfy-Org/MoGe) | Viz stránka modelu |
| `open_h3_regenerate_2k_comfyui_bf16_v1.safetensors` | `loras/h3` | 8,8 GB | *Film ze storyboardu*, *Obrázkový scénář* | [Rkss/Open-H3-Regenerate-2K-lora](https://huggingface.co/Rkss/Open-H3-Regenerate-2K-lora) | MiniMax H3 Community License |
| `p_qwen_image_2.1_8step_v0.1.safetensors` | `loras` | 0,3 GB | *Výměna tváře* | [ameno-tech/Pruna-Qwen-Image-2.1](https://huggingface.co/ameno-tech/Pruna-Qwen-Image-2.1) | Viz stránka modelu |
| `pixal3d_int8_convrot.safetensors` | `diffusion_models` | 5,6 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | Viz stránka modelu |
| `pixal3d_multiview_int8_convrot.safetensors` | `diffusion_models` | 5,6 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | Viz stránka modelu |
| `prompt.safetensors` | `recavsr` | 0,0 GB | *Vylepšit video* | [kopper/ReCaVSR](https://huggingface.co/kopper/ReCaVSR) | Viz stránka modelu |
| `Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors` | `loras` | 0,1 GB | *Domalovat* | [prithivMLmods/Qwen-Image-2.1-Object-Remover-Bbox-turbo](https://huggingface.co/prithivMLmods/Qwen-Image-2.1-Object-Remover-Bbox-turbo) | Viz stránka modelu |
| `qwen-image-2.1-outpaint-v2.safetensors` | `loras` | 0,2 GB | Domalovat | [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA) | Viz stránka modelu |
| `Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors` | `loras` | 1,7 GB | *Úhel kamery* | [lightx2v/Qwen-Image-Edit-2511-Lightning](https://huggingface.co/lightx2v/Qwen-Image-Edit-2511-Lightning) | Viz stránka modelu |
| `qwen-image-edit-2511-multiple-angles-lora.safetensors` | `loras` | 0,3 GB | Úhel kamery | [fal/Qwen-Image-Edit-2511-Multiple-Angles-LoRA](https://huggingface.co/fal/Qwen-Image-Edit-2511-Multiple-Angles-LoRA) | Viz stránka modelu |
| `qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors` | `text_encoders` | 9,7 GB | *Obrázek*, *Úprava obrázku* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors` | `text_encoders` | 9,5 GB | *Úprava obrázku* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (jen nekomerční výzkum) |
| `qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors` | `text_encoders` | 9,5 GB | *Obrázek* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (jen nekomerční výzkum) |
| `Qwen3.8-27B-mmproj-F16.gguf` | `pisatel` | 0,9 GB | Pisatel filmu | [unsloth/Qwen3.8-27B-GGUF](https://huggingface.co/unsloth/Qwen3.8-27B-GGUF) | Apache 2.0 |
| `Qwen3.8-27B-UD-Q4_K_XL.gguf` | `pisatel` | 17,7 GB | Pisatel filmu | [unsloth/Qwen3.8-27B-GGUF](https://huggingface.co/unsloth/Qwen3.8-27B-GGUF) | Apache 2.0 |
| `qwen3vl_32b_minimax_h3_int8_convrot.safetensors` | `text_encoders` | 27,1 GB | Rychlé video, *Obrázek*, H3 Image, *Storyboard*, *Úprava obrázku*, Režie scény, *Upravit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors` | `text_encoders` | 15,7 GB | All in One, Dialogy, Dlouhé video, Long MiniMax, Film ze storyboardu, Obrázkový scénář, Režie scény, Upravit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `qwen3vl_4b_fp8_scaled.safetensors` | `text_encoders` | 5,2 GB | *Zvětšit fotku* | [Comfy-Org/Krea-2](https://huggingface.co/Comfy-Org/Krea-2) | Viz stránka modelu |
| `qwen3vl_4b_int8_convrot.safetensors` | `text_encoders` | 4,9 GB | *Obrázek*, *Úprava obrázku* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face) |
| `qwen3vl_8b_int8_convrot.safetensors` | `text_encoders` | 9,4 GB | Obrázek, Storyboard, Úprava obrázku, Oprava fotky, Výměna tváře, Domalovat, *Zvětšit fotku* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (jen nekomerční výzkum) |
| `qwen_2.5_vl_7b_fp8_scaled.safetensors` | `text_encoders` | 9,4 GB | Úhel kamery | [Comfy-Org/Qwen-Image_ComfyUI](https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI) | Viz stránka modelu |
| `qwen_3_8b_fp8mixed.safetensors` | `text_encoders` | 8,7 GB | *Obrázek*, *Úprava obrázku*, *Domalovat* | [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b) | Viz stránka modelu |
| `qwen_image_2.1_int8_convrot.safetensors` | `diffusion_models` | 7,3 GB | Obrázek, Storyboard, Úprava obrázku, Oprava fotky, Výměna tváře, Domalovat, *Zvětšit fotku* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (jen nekomerční výzkum) |
| `qwen_image_edit_2511_fp8_e4m3fn.safetensors` | `diffusion_models` | 20,4 GB | Úhel kamery | [drbaph/Qwen-Image-Edit-2511-FP8](https://huggingface.co/drbaph/Qwen-Image-Edit-2511-FP8) | Viz stránka modelu |
| `qwen_image_vae.safetensors` | `vae` | 0,3 GB | Úhel kamery | [Comfy-Org/Qwen-Image_ComfyUI](https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI) | Viz stránka modelu |
| `Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors` | `loras` | 0,1 GB | *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [Jacob121294/h3-restore-enhance-improve-lora](https://huggingface.co/Jacob121294/h3-restore-enhance-improve-lora) | MiniMax H3 Community License |
| `rt_detr_v4-x-hgnet_fp16.safetensors` | `diffusion_models` | 0,1 GB | *Upravit video* | [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose) | Viz stránka modelu |
| `sam3.1_multiplex_fp16.safetensors` | `checkpoints` | 1,7 GB | *All in One*, Upravit video | [Comfy-Org/sam3.1](https://huggingface.co/Comfy-Org/sam3.1) | Viz stránka modelu |
| `SbReader-v1-Q6_K.gguf` | `LLM/sbreader` | 6,7 GB | Film ze storyboardu | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | Viz stránka modelu |
| `SbWriter-v6-Q6_K.gguf` | `LLM/sbwriter` | 6,7 GB | *Film ze storyboardu* | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | Viz stránka modelu |
| `sdpose_wholebody_fp16.safetensors` | `checkpoints` | 1,9 GB | *Upravit video* | [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose) | Viz stránka modelu |
| `sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors` | `loras` | 0,8 GB | *Obrázek*, *Úprava obrázku* | [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1) | Apache 2.0 |
| `sensenova_u1.6_8b_mot_int8_convrot.safetensors` | `checkpoints` | 17,6 GB | *Obrázek*, *Úprava obrázku* | [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1) | Apache 2.0 |
| `sheetsage2_bf16.safetensors` | `audio_encoders` | 1,4 GB | *Hudba* | [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2) | Viz stránka modelu |
| `t5xxl_fp16.safetensors` | `text_encoders` | 9,8 GB | *Výměna tváře*, *Domalovat* | [comfyanonymous/flux_text_encoders](https://huggingface.co/comfyanonymous/flux_text_encoders) | Viz stránka modelu |
| `taeh3.safetensors` | `vae_approx` | 0,0 GB | *All in One*, *Dialogy*, *Dlouhé video*, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář*, *Režie scény*, *Upravit video* | [Kijai/MiniMax-H3-TAE](https://huggingface.co/Kijai/MiniMax-H3-TAE) | MiniMax H3 Community License |
| `TAEQwenImage21_AcademiaSD.safetensors` | `vae_approx` | 0,0 GB | *Obrázek*, *Storyboard*, *Úprava obrázku*, *Oprava fotky*, *Výměna tváře*, *Domalovat*, *Zvětšit fotku* | [AcademiaSD/TAE-Qwen-Image-2.1](https://huggingface.co/AcademiaSD/TAE-Qwen-Image-2.1) | Viz stránka modelu |
| `TaoMate-H3-3step-ComfyUI.safetensors` | `loras/h3` | 2,5 GB | Rychlé video, *Long MiniMax*, *Film ze storyboardu*, *Obrázkový scénář* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `texture_fix_vae_for_qwen_image_2.1_bf16.safetensors` | `vae` | 0,7 GB | Obrázek, Storyboard, Úprava obrázku, Oprava fotky, Výměna tváře, Domalovat, *Zvětšit fotku* | [madebyollin/texture-fix-vae-for-qwen-image-2.1](https://huggingface.co/madebyollin/texture-fix-vae-for-qwen-image-2.1) | Qwen Research License (jen nekomerční výzkum) |
| `transformer_int8_convrot.safetensors` | `recavsr` | 6,3 GB | *Vylepšit video* | [PedroMarinhoDev/ReCaVSR-ComfyUI](https://huggingface.co/PedroMarinhoDev/ReCaVSR-ComfyUI) | Viz stránka modelu |
| `trellis_2_int8_convrot.safetensors` | `diffusion_models` | 5,3 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | Viz stránka modelu |
| `trellis_2_shape_vae_bf16.safetensors` | `vae` | 1,1 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | Viz stránka modelu |
| `trellis_2_texture_vae_bf16.safetensors` | `vae` | 0,9 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | Viz stránka modelu |
| `umt5_xxl_fp16.safetensors` | `text_encoders` | 11,4 GB | Dance, Pohyb postavy | [Comfy-Org/Wan_2.1_ComfyUI_repackaged](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged) | Viz stránka modelu |
| `umt5_xxl_fp8_e4m3fn_scaled.safetensors` | `text_encoders` | 6,7 GB | Wan Animate, *Pohyb postavy*, *Upravit video* | [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2) | Viz stránka modelu |
| `wan2.1_14B_SCAIL_2_int8_convrot.safetensors` | `diffusion_models` | 16,7 GB | *Upravit video* | [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2) | Viz stránka modelu |
| `wan2.1_SCAIL_2_DPO_lora_bf16.safetensors` | `loras` | 1,2 GB | *Upravit video* | [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2) | Viz stránka modelu |
| `wan2.2_bernini_r_high_noise_int8_convrot.safetensors` | `diffusion_models` | 14,5 GB | *Upravit video* | [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R) | Viz stránka modelu |
| `wan2.2_bernini_r_low_noise_int8_convrot.safetensors` | `diffusion_models` | 14,5 GB | *Upravit video* | [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R) | Viz stránka modelu |
| `wan2.2_dancer_14b_global_fp8_scaled.safetensors` | `diffusion_models` | 18,3 GB | Dance, Pohyb postavy | [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer) | Viz stránka modelu |
| `wan2.2_dancer_14b_local_fp8_scaled.safetensors` | `diffusion_models` | 18,3 GB | Dance, Pohyb postavy | [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer) | Viz stránka modelu |
| `Wan2_1_VAE_bf16.safetensors` | `vae` | 0,3 GB | Dance, Wan Animate, Pohyb postavy, *Upravit video* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | Viz stránka modelu |
| `wan_animate_2_int8_convrot.safetensors` | `diffusion_models` | 16,7 GB | Wan Animate, *Pohyb postavy* | [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2) | Viz stránka modelu |
| `yue2_3b_int8_convrot.safetensors` | `checkpoints` | 4,0 GB | Hudba, *Film ze storyboardu*, *Obrázkový scénář* | [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2) | Viz stránka modelu |

## Jazykové modely a vylepšovač zadání

**✨ Vylepšit**, překlad do angličtiny a návrh záběrů jedou jako obyčejné workflow v tvém ComfyUI; nic neodchází
z domu. Potřebují balíky ComfyUI-llama-cpp_vlm (obrázky, překlad) a MiniMax-H3-Prompt-Rewriter-ComfyUI (video)
a modely ve `models/LLM` z tabulky výš. Uzel přepisovače videa si stáhne psací příručky MiniMaxu do
`ComfyUI/user/minimax_h3_rewriter/guides`. Systémové prompty vylepšovačů Qwen Image 2.1 a MiniMax H3 Image se stahují
z oficiálních repozitářů autorů. Bez jazykových modelů vše funguje, jen tlačítka ✨ ohlásí, co chybí.

Karta **Film ze storyboardu** má dva vlastní modely z
[Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models):
SbReader čte list storyboardu, SbWriter píše prompty záběrů. Názvy a složky musí sedět přesně, appka modely hledá
podle jména.

## Služby na počítači

PocketComfy pro PC ([pc/launcher](pc/launcher)) obsluhuje kromě ComfyUI i hlasy **Higgs Audio** a **Fish Audio
Drama 3** (karta Dialogy, hlasy ve filmech), kartu **Chat** (llama.cpp `llama-server`), přepis řeči (Whisper)
a před generováním videa uvolní grafiku. Bez PC části fungují všechny ostatní karty.

## Licence modelů

Repozitář žádné modely neobsahuje; instalátor a stránka Modely je stahují přímo od autorů a licence platí pro tebe
jako jejich provozovatele. Hlavně: **Qwen Image 2.1** je pod Qwen Research License (jen nekomerční výzkum
a vyhodnocování, [licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); komunitní licence
**MiniMax H3** a **MiniMax H3 Image** vylučují EU, Spojené království, Korejskou republiku a USA bez povolení od
MiniMaxu; **Higgs TTS 3** je jen pro nekomerční použití; **Fish Audio Drama 3** má Fish Audio Community License.
Licenci každého dalšího modelu si přečti na jeho stránce na Hugging Face.

## Jak ověřit, že máš všechno

- V appce: **Nastavení → Co serveru chybí → Zkontrolovat server.** Appka se zeptá serveru na každou třídu uzlu ze
  svých workflow a u výběrových vstupů (modely, LoRA, VAE) ověří, že server soubor nabízí. Co chybí, vypíše i s odkazem.
- Na PC: stránka **Modely** ukáže u každé karty, co je stažené a co chybí; `pc\install\over.ps1 -Root <Root>` ověří
  instalaci (třídy uzlů, server, jádro, web).
