*[Česky](POZADAVKY.md) · **English***

# What the PC needs

Your PC with ComfyUI does all the work; the app and the web interface only submit jobs. This file lists the nodes and
models the cards use. It is generated from the installer manifests (`pc/manifest/custom_nodes.json` and
`pc/manifest/modely.json`), so it matches what the [PC installer](INSTALL.en.md) installs.

**With the PC installer you do not have to do any of this by hand:** it installs the nodes at tested versions and the
Models page downloads the models for the cards you pick. The manual route is for people who use the app with their
own ComfyUI without the PC part.

You do not need everything — only the nodes and models of the cards you actually use.

## Basics

- **ComfyUI 0.46.1** (everything is tested on a clean install of this version; the minimum is 0.45.3 because of
  MiniMax H3 Image). Most models (MiniMax H3, MiniMax H3 Image, Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6,
  Ming-Image 0.2, YuE2, TRELLIS.2, Depth Anything 3) have their nodes in ComfyUI core.
- Without the PC part: ComfyUI started with `--listen 0.0.0.0` and the phone on the same network or a VPN
  (e.g. [Tailscale](https://tailscale.com)). [ComfyUI-Manager](https://github.com/Comfy-Org/ComfyUI-Manager) is recommended.

## Node packages

The pinned commit is the version the app is tested with; a newer package version may change something.

| Package | Cards | Pinned commit | Optional |
|---|---|---|---|
| [ComfyUI-ALLinONE-MinimaxH3](https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3) | All in One, Dialogue | `9c9d94da20` | no |
| [ComfyUI-Spectrum-MiniMax-H3](https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3) | Long video | `7df883bb23` | no |
| [rgthree-comfy](https://github.com/rgthree/rgthree-comfy) | video cards, Face swap | `bc48c6aaec` | no |
| [ComfyUI-KJNodes](https://github.com/kijai/ComfyUI-KJNodes) | video cards, live preview, Face swap | `a3e7a0ed74` | no |
| [RES4LYF](https://github.com/ClownsharkBatwing/RES4LYF) | Face swap (Qwen 2.1) | `cb2c312d97` | no |
| [ComfyUI-VideoHelperSuite](https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite) | video cards | `775ae691ec` | no |
| [ComfyUI-MiniMaxH3-TeaCache](https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache) | video cards (speed-up) | `4cbb50d69c` | yes |
| [ComfyUI-H3-Motion-Context-MultiRef](https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef) | Long video | `361624fb40` | no |
| [Comfyui_Minimax_h3_latent_Upscaler](https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler) | Quick video, Long video | `f34cadb19f` | no |
| [Minimax-H3-Latent-Continuation](https://github.com/SatoDive/Minimax-H3-Latent-Continuation) | Long MiniMax, Film from storyboard | `4142527f8f` | no |
| [ComfyUI-MiniMax-H3-Turbo](https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo) | Long MiniMax, Film from storyboard | `4274783a23` | no |
| [MaskVidExperiments](https://github.com/drozbay/MaskVidExperiments) | Edit video (Repaint) | `c32ed8c17e` | no |
| [ComfyUI-Fantastic-MiniMaxH3-PromptBuilder](https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder) | characters saved on the PC (RefMod) | `22e719fe89` | no |
| [ComfyUI-SeedVR2_VideoUpscaler](https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler) | Upscale photo, Enhance video | `f7362118d6` | no |
| [praveen-tools](https://github.com/Praveenhalder/praveen-tools) | Upscale photo | `df17cf665f` | no |
| [ComfyUI-Smart-Upscaler](https://github.com/HallettVisual/ComfyUI-Smart-Upscaler) | Upscale photo (smart upscale) | `62c9b2aff0` | no |
| [ComfyUI-BingImageSelector](https://github.com/concarne000/ComfyUI-BingImageSelector) | Search images on the web | `17aab87ec9` | yes |
| [ComfyUI-DLSS5-Enhancer](https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer) | Upscale photo (DLSS 5, after install run install_runtime.py) | `796ed5927a` | yes |
| [ComfyUI-ReCaVSR](https://github.com/PedroMarinhoDev/ComfyUI-ReCaVSR) | Enhance video (ReCaVSR) | `831769467c` | yes |
| [ComfyUI_Nvidia_VFX_Nodes](https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes) | Enhance video (RTX), Film from storyboard (Sharpen) | `38d790ded0` | yes |
| [ComfyUI-KSR-Unofficial](https://github.com/the-aSak/ComfyUI-KSR-Unofficial) | Upscale photo (Kandinsky ImageSR) | `d4d6038c91` | no |
| [ComfyUI-Optical-Realism](https://github.com/skatardude10/ComfyUI-Optical-Realism) | Upscale photo (realistic photo) | `565b6b2f57` | no |
| [ComfyUI_Seed-VC](https://github.com/billwuhao/ComfyUI_Seed-VC) | Edit video (Change voice) | `02c0cb8b05` | no |
| [ComfyUI-Drama3](https://github.com/PedroMarinhoDev/ComfyUI-Drama3) | Dialogue (voices Drama 3) | `cb44d7cbbe` | yes |
| [ComfyUI-Inpaint-CropAndStitch](https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch) | Inpaint, Face swap | `6005efc02f` | no |
| [ComfyUI-AusBoss](https://github.com/ausboss/ComfyUI-AusBoss) | Inpaint (Outpaint) | `234bc7b5d8` | no |
| [ComfyUI-PixelDriftFix](https://github.com/Mozer/ComfyUI-PixelDriftFix) | Image edit, Photo restore | `acc9bbbbd8` | no |
| [ComfyUI_essentials](https://github.com/cubiq/ComfyUI_essentials) | Face swap | `9d9f4bedfc` | no |
| [ComfyUI-Impact-Pack](https://github.com/ltdrdata/ComfyUI-Impact-Pack) | Face swap | `7185cc86a2` | no |
| [ComfyUI-GGUF](https://github.com/city96/ComfyUI-GGUF) | Image (ERNIE, GGUF models) | `6ea2651e7d` | no |
| [MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) | Enhance prompt for video | `e7a1a85cd3` | yes |
| [ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) | Enhance prompt for images, translation, shot planning | `f2209cccb7` | yes |
| ComfyUI-PocketDuckMix (in this repository, `server/custom_nodes`) | Film from storyboard (music, Sharpen) | – | no |
| ComfyUI-PocketPrevis (in this repository, `server/custom_nodes`) | Scene blocking, Edit video (Change voice) | – | no |
| ComfyUI-H3-AdalnRef2va (in this repository, `server/custom_nodes`) | Film from storyboard (Singularity keeps the voice) | – | no |
| ComfyUI-PocketPostprodukce (in this repository, `server/custom_nodes`) | Film from storyboard (Action cut, Subtitles, Sound effects), Edit video – Rychlost pohybu | – | no |
| ComfyUI-H3-NativeAudioLock (in this repository, `server/custom_nodes`) | Film finishing (Regenerate 2K) | – | no |
| ComfyUI-H3-TesseractOCR (in this repository, `server/custom_nodes`) | Film from storyboard (reading captions, needs Tesseract) | – | no |

Our packages from `server/custom_nodes` are installed by copying the folder into `ComfyUI/custom_nodes/` and
restarting ComfyUI (PocketPostprodukce also needs `pip install -r requirements.txt`).

## Patches for third-party packages (`server/patches`)

Some features need a small change in a third-party package. The PC installer applies them; by hand, run each script
against the package folder (see the README next to each patch):

- **Minimax-H3-Latent-Continuation**: `patch_refmods.py` adds characters saved on the PC (RefMod) to films from the
  Film from storyboard card and from dialogues.
- **ComfyUI-MiniMax-H3-Turbo**: `patch_turbo_lora.py`; without it the node ignores part of some LoRAs.
- **ComfyUI-PixelDriftFix**: `patch_pixeldrift.py` prevents a distorted photo after a large edit.
- **ComfyUI_Seed-VC**: fixed files for newer torchaudio and huggingface_hub (Change voice).

What matters is the node class, not the package name: the check in the app verifies classes.

## Models

Folders are relative to `ComfyUI/models/`. Cards in italics use the model optionally. Sizes and SHA-256 checksums are
in `pc/manifest/modely.json`; the Models page on the PC verifies them while downloading.

| File | Folder `models/` | Size | Cards (required / *optional*) | Source | Licence |
|---|---|---|---|---|---|
| `10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21.0 GB | *Long MiniMax* | [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot) | MiniMax H3 Community License |
| `10Eros_Max_H3_test2_pruned_r128.safetensors` | `loras` | 1.3 GB | *Long MiniMax* | [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot) | MiniMax H3 Community License |
| `10Eros_Max_h3_TURBO-hybrid_beta5_int8.safetensors` | `diffusion_models` | 21.0 GB | *Long MiniMax* | [TenStrip/10Eros-Max](https://huggingface.co/TenStrip/10Eros-Max) | see the model page |
| `ace_music_v1_flash_int8_convrot.safetensors` | `checkpoints` | 6.9 GB | *Music* | [Comfy-Org/ACE-Music-V1-Flash](https://huggingface.co/Comfy-Org/ACE-Music-V1-Flash) | ace-music |
| `ae.safetensors` | `vae` | 0.3 GB | *Upscale photo* | [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo) | see the model page |
| `ae.sft` | `vae` | 0.3 GB | *Face swap*, *Inpaint* | [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo) | see the model page |
| `ar_lora_inst_v3abc_comfyui.safetensors` | `loras/yue2` | 0.2 GB | *Film from storyboard*, *Picture script* | [Mothersuperior/YuE2-instrumental-cot-full-loras](https://huggingface.co/Mothersuperior/YuE2-instrumental-cot-full-loras) | CC BY-NC 4.0 (non-commercial) |
| `bfs_body_swap_v1.0_qwen_2.1.safetensors` | `loras` | 0.2 GB | *Face swap* | [Alissonerdx/BFS-Best-Face-Swap](https://huggingface.co/Alissonerdx/BFS-Best-Face-Swap) | see the model page |
| `bfs_head_v1.1_qwen_2.1.safetensors` | `loras` | 0.3 GB | Face swap | [Alissonerdx/BFS-Best-Face-Swap](https://huggingface.co/Alissonerdx/BFS-Best-Face-Swap) | see the model page |
| `birefnet.safetensors` | `background_removal` | 0.4 GB | 3D model | [Comfy-Org/BiRefNet](https://huggingface.co/Comfy-Org/BiRefNet) | see the model page |
| `clip_l.safetensors` | `text_encoders` | 0.2 GB | *Face swap*, *Inpaint* | [comfyanonymous/flux_text_encoders](https://huggingface.co/comfyanonymous/flux_text_encoders) | see the model page |
| `clip_vision_h.safetensors` | `clip_vision` | 1.3 GB | Dance, Wan Animate, Character motion | [Comfy-Org/Wan_2.1_ComfyUI_repackaged](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged) | see the model page |
| `comfyui_portrait_lora64.safetensors` | `loras` | 0.6 GB | *Face swap* | [ali-vilab/ACE_Plus](https://huggingface.co/ali-vilab/ACE_Plus) | see the model page |
| `cudart-llama-bin-win-cuda-12.4-x64.zip` | `pisatel/llama.cpp` | 0.4 GB | Film writer, Chat | https://github.com/ggml-org/llama.cpp/releases/download/b11700/cudart-llama-bin-win-cuda-12.4-x64.zip | see the model page |
| `depth_anything_3_mono_large.safetensors` | `geometry_estimation` | 1.3 GB | *Upscale photo* | [Comfy-Org/Depth-Anything-3](https://huggingface.co/Comfy-Org/Depth-Anything-3) | see the model page |
| `dino_v3_L_naf_fp32.safetensors` | `clip_vision` | 1.2 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | see the model page |
| `dino_v3_vit_l.safetensors` | `clip_vision` | 1.2 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | see the model page |
| `elusarcas-qwen2-1-detailer-v1.safetensors` | `loras` | 0.1 GB | *Image*, *Image edit*, Photo restore | [reverentelusarca/elusarcas-qwen-2.1-detail-enhancer-lora](https://huggingface.co/reverentelusarca/elusarcas-qwen-2.1-detail-enhancer-lora) | see the model page |
| `ernie-image-turbo-Q8_0.gguf` | `diffusion_models` | 8.7 GB | *Image* | [unsloth/ERNIE-Image-Turbo-GGUF](https://huggingface.co/unsloth/ERNIE-Image-Turbo-GGUF) | see the model page |
| `film_net_fp16.safetensors` | `frame_interpolation` | 0.1 GB | Edit video, Enhance video | [Comfy-Org/frame_interpolation](https://huggingface.co/Comfy-Org/frame_interpolation) | see the model page |
| `flashdecoder.safetensors` | `recavsr` | 0.2 GB | *Enhance video* | [kopper/ReCaVSR](https://huggingface.co/kopper/ReCaVSR) | see the model page |
| `flux-2-klein-9b.safetensors` | `diffusion_models` | 9.4 GB | *Image*, *Image edit*, *Inpaint* | [black-forest-labs/FLUX.2-klein-9b-fp8](https://huggingface.co/black-forest-labs/FLUX.2-klein-9b-fp8) (gated) | FLUX Klein licence (accept it on Hugging Face) |
| `FLUX.1-Turbo-Alpha.safetensors` | `loras` | 0.7 GB | *Face swap* | [alimama-creative/FLUX.1-Turbo-Alpha](https://huggingface.co/alimama-creative/FLUX.1-Turbo-Alpha) | see the model page |
| `flux1-Fill-Dev_FP8.safetensors` | `diffusion_models` | 11.9 GB | *Face swap*, *Inpaint* | [Academia-SD/flux1-Fill-Dev-FP8](https://huggingface.co/Academia-SD/flux1-Fill-Dev-FP8) | see the model page |
| `flux2-vae.safetensors` | `vae` | 0.3 GB | *Image*, *Image edit*, *Inpaint* | [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b) | see the model page |
| `flux3-vae.safetensors` | `vae` | 0.3 GB | *Image*, *Image edit* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein licence (accept it on Hugging Face) |
| `flux3_image_klein_sd_int8_convrot.safetensors` | `diffusion_models` | 5.8 GB | *Image*, *Image edit* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein licence (accept it on Hugging Face) |
| `full_encoder_small_decoder.safetensors` | `vae` | 0.2 GB | *Image edit*, *Inpaint* | [black-forest-labs/FLUX.2-small-decoder](https://huggingface.co/black-forest-labs/FLUX.2-small-decoder) | FLUX Klein licence (accept it on Hugging Face) |
| `gemma-4-26B-A4B-it-mmproj-BF16.gguf` | `LLM/gemma-4-26B-heretic` | 1.2 GB | *Chat* | [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF) | see the model page |
| `gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf` | `LLM/gemma-4-26B-heretic` | 16.8 GB | *All in One*, *Dialogue*, *Long video*, *Quick video*, *Long MiniMax*, *Film from storyboard*, *Picture script*, *Scene blocking*, *Edit video*, Chat | [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF) | see the model page |
| `h3-realism-people-t2v-i2v-r2v.safetensors` | `loras` | 0.1 GB | *Long MiniMax*, *Film from storyboard*, *Picture script* | [fal/MiniMax-H3-Realism-People-LoRA](https://huggingface.co/fal/MiniMax-H3-Realism-People-LoRA) | MiniMax H3 Community License |
| `h3_character_swap_pro4500_1000.safetensors` | `loras` | 0.2 GB | *Edit video* | [akatz-ai/MiniMax-H3-Character-Swap-LoRA](https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA) | MiniMax H3 Community License |
| `Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf` | `LLM` | 1.2 GB | *All in One*, *Dialogue*, *Long video*, *Quick video*, *Image*, *Storyboard*, *Image edit*, *Long MiniMax*, *Film from storyboard*, *Picture script*, *Scene blocking*, *Edit video* | [noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF) | Apache 2.0 |
| `Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf` | `LLM` | 5.0 GB | *All in One*, *Dialogue*, *Long video*, *Quick video*, *Image*, *Storyboard*, *Image edit*, *Long MiniMax*, *Film from storyboard*, *Picture script*, *Scene blocking*, *Edit video* | [noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF) | Apache 2.0 |
| `kandinsky_imagesr_2.0.safetensors` | `diffusion_models` | 10.3 GB | *Upscale photo* | [hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial](https://huggingface.co/hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial) | MIT |
| `lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors` | `loras` | 0.7 GB | *Dance*, *Wan Animate*, *Character motion* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | see the model page |
| `lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors` | `loras` | 0.6 GB | *Edit video* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | see the model page |
| `llama-b11700-bin-win-cuda-12.4-x64.zip` | `pisatel/llama.cpp` | 0.3 GB | Film writer, Chat | https://github.com/ggml-org/llama.cpp/releases/download/b11700/llama-b11700-bin-win-cuda-12.4-x64.zip | MIT |
| `ming_image_0.2_design_int8_convrot.safetensors` | `diffusion_models` | 6.2 GB | *Image*, *Image edit* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `ming_image_0.2_ling_mini_2.0_w4a8.safetensors` | `text_encoders` | 12.8 GB | *Image*, *Image edit* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `ming_image_vae_bf16.safetensors` | `vae` | 0.3 GB | *Image*, *Image edit* | [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image) | MIT |
| `MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf` | `LLM` | 1.4 GB | *All in One*, *Dialogue*, *Long video*, *Quick video*, *Long MiniMax*, *Film from storyboard*, *Picture script*, *Scene blocking*, *Edit video* | [pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF](https://huggingface.co/pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF) | see the model page |
| `Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors` | `diffusion_models` | 21.0 GB | *Long MiniMax*, *Film from storyboard*, *Picture script* | [WarmBloodAban/Minimax-h3_Singularity](https://huggingface.co/WarmBloodAban/Minimax-h3_Singularity) | MiniMax H3 Community License |
| `minimax_h3_audio_vae_fp32.safetensors` | `vae` | 0.6 GB | All in One, Dialogue, Long video, Quick video, Long MiniMax, Film from storyboard, Picture script, Scene blocking, Edit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors` | `diffusion_models` | 22.9 GB | *Long MiniMax* | [Jackxuanxuan/MiniMax-H3-experimental](https://huggingface.co/Jackxuanxuan/MiniMax-H3-experimental) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2.0 GB | *All in One*, *Long MiniMax*, *Film from storyboard*, *Picture script* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_4step_v1.2_768p_comfyui_bf16.safetensors` | `loras` | 2.0 GB | *All in One*, *Long MiniMax*, *Film from storyboard*, *Picture script* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2.0 GB | *All in One*, *Long MiniMax*, *Film from storyboard*, *Picture script* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors` | `loras` | 2.0 GB | *All in One*, *Long MiniMax*, *Film from storyboard*, *Picture script* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors` | `loras` | 1.3 GB | *All in One* | [drozbay/MiniMax-H3-FastH3-Preview-LoRA](https://huggingface.co/drozbay/MiniMax-H3-FastH3-Preview-LoRA) | MiniMax H3 Community License |
| `minimax_h3_fl2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21.0 GB | All in One, Dialogue, Long video, Quick video, Long MiniMax, Film from storyboard, Picture script, Scene blocking, Edit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors` | `model_patches` | 2.3 GB | Scene blocking, *Edit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_image_pruned_int8_convrot.safetensors` | `diffusion_models` | 21.0 GB | *Image*, H3 Image, *Storyboard*, *Image edit* | [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image) | MiniMax H3 Community License |
| `minimax_h3_image_vae_fp16.safetensors` | `vae` | 1.2 GB | *Image*, H3 Image, *Storyboard*, *Image edit* | [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image) | MiniMax H3 Community License |
| `minimax_h3_latent_upscaler_3d_fp16.safetensors` | `latent_upscale_models` | 0.7 GB | *Long video*, Quick video, *Long MiniMax* | [LBH-123-AI/Minimax_h3_latent_Upscaler](https://huggingface.co/LBH-123-AI/Minimax_h3_latent_Upscaler) | MiniMax H3 Community License |
| `minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors` | `loras` | 2.0 GB | Long MiniMax, Film from storyboard, Picture script | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` | `loras` | 2.0 GB | *All in One*, *Dialogue*, *Long MiniMax*, *Film from storyboard*, *Picture script* | [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo) | MiniMax H3 Community License |
| `minimax_h3_ref2va_pruned_int8_convrot.safetensors` | `diffusion_models` | 21.0 GB | All in One, Dialogue, Long MiniMax, Film from storyboard, Picture script, *Edit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors` | `loras` | 0.6 GB | *Long MiniMax*, *Film from storyboard*, *Picture script* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `minimax_h3_turbo_v4_step600_pruned_comfyui.safetensors` | `loras` | 0.6 GB | *Long MiniMax*, *Film from storyboard*, *Picture script* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `minimax_h3_video_vae_fp16.safetensors` | `vae` | 5.2 GB | All in One, Dialogue, Long video, Quick video, Long MiniMax, Film from storyboard, Picture script, Scene blocking, Edit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `minimax_h3_video_vae_int8_convrot.safetensors` | `vae` | 2.8 GB | Scene blocking, *Edit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `ministral-3-3b.safetensors` | `text_encoders` | 7.7 GB | *Image* | [Comfy-Org/ERNIE-Image](https://huggingface.co/Comfy-Org/ERNIE-Image) | see the model page |
| `mmproj-SbReader-v1.gguf` | `LLM/sbreader` | 1.2 GB | Film from storyboard | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | see the model page |
| `moge_2_vitl_normal_fp16.safetensors` | `geometry_estimation` | 0.7 GB | *3D model* | [Comfy-Org/MoGe](https://huggingface.co/Comfy-Org/MoGe) | see the model page |
| `open_h3_regenerate_2k_comfyui_bf16_v1.safetensors` | `loras/h3` | 8.8 GB | *Film from storyboard*, *Picture script* | [Rkss/Open-H3-Regenerate-2K-lora](https://huggingface.co/Rkss/Open-H3-Regenerate-2K-lora) | MiniMax H3 Community License |
| `p_qwen_image_2.1_8step_v0.1.safetensors` | `loras` | 0.3 GB | *Face swap* | [ameno-tech/Pruna-Qwen-Image-2.1](https://huggingface.co/ameno-tech/Pruna-Qwen-Image-2.1) | see the model page |
| `pixal3d_int8_convrot.safetensors` | `diffusion_models` | 5.6 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | see the model page |
| `pixal3d_multiview_int8_convrot.safetensors` | `diffusion_models` | 5.6 GB | *3D model* | [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D) | see the model page |
| `prompt.safetensors` | `recavsr` | 0.0 GB | *Enhance video* | [kopper/ReCaVSR](https://huggingface.co/kopper/ReCaVSR) | see the model page |
| `Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors` | `loras` | 0.1 GB | *Inpaint* | [prithivMLmods/Qwen-Image-2.1-Object-Remover-Bbox-turbo](https://huggingface.co/prithivMLmods/Qwen-Image-2.1-Object-Remover-Bbox-turbo) | see the model page |
| `qwen-image-2.1-outpaint-v2.safetensors` | `loras` | 0.2 GB | Inpaint | [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA) | see the model page |
| `Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors` | `loras` | 1.7 GB | *Camera angle* | [lightx2v/Qwen-Image-Edit-2511-Lightning](https://huggingface.co/lightx2v/Qwen-Image-Edit-2511-Lightning) | see the model page |
| `qwen-image-edit-2511-multiple-angles-lora.safetensors` | `loras` | 0.3 GB | Camera angle | [fal/Qwen-Image-Edit-2511-Multiple-Angles-LoRA](https://huggingface.co/fal/Qwen-Image-Edit-2511-Multiple-Angles-LoRA) | see the model page |
| `qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors` | `text_encoders` | 9.7 GB | *Image*, *Image edit* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein licence (accept it on Hugging Face) |
| `qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors` | `text_encoders` | 9.5 GB | *Image edit* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (non-commercial research only) |
| `qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors` | `text_encoders` | 9.5 GB | *Image* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (non-commercial research only) |
| `Qwen3.8-27B-mmproj-F16.gguf` | `pisatel` | 0.9 GB | Film writer | [unsloth/Qwen3.8-27B-GGUF](https://huggingface.co/unsloth/Qwen3.8-27B-GGUF) | Apache 2.0 |
| `Qwen3.8-27B-UD-Q4_K_XL.gguf` | `pisatel` | 17.7 GB | Film writer | [unsloth/Qwen3.8-27B-GGUF](https://huggingface.co/unsloth/Qwen3.8-27B-GGUF) | Apache 2.0 |
| `qwen3vl_32b_minimax_h3_int8_convrot.safetensors` | `text_encoders` | 27.1 GB | Quick video, *Image*, H3 Image, *Storyboard*, *Image edit*, Scene blocking, *Edit video* | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors` | `text_encoders` | 15.7 GB | All in One, Dialogue, Long video, Long MiniMax, Film from storyboard, Picture script, Scene blocking, Edit video | [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3) | MiniMax H3 Community License |
| `qwen3vl_4b_fp8_scaled.safetensors` | `text_encoders` | 5.2 GB | *Upscale photo* | [Comfy-Org/Krea-2](https://huggingface.co/Comfy-Org/Krea-2) | see the model page |
| `qwen3vl_4b_int8_convrot.safetensors` | `text_encoders` | 4.9 GB | *Image*, *Image edit* | [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy) (gated) | FLUX Klein licence (accept it on Hugging Face) |
| `qwen3vl_8b_int8_convrot.safetensors` | `text_encoders` | 9.4 GB | Image, Storyboard, Image edit, Photo restore, Face swap, Inpaint, *Upscale photo* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (non-commercial research only) |
| `qwen_2.5_vl_7b_fp8_scaled.safetensors` | `text_encoders` | 9.4 GB | Camera angle | [Comfy-Org/Qwen-Image_ComfyUI](https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI) | see the model page |
| `qwen_3_8b_fp8mixed.safetensors` | `text_encoders` | 8.7 GB | *Image*, *Image edit*, *Inpaint* | [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b) | see the model page |
| `qwen_image_2.1_int8_convrot.safetensors` | `diffusion_models` | 7.3 GB | Image, Storyboard, Image edit, Photo restore, Face swap, Inpaint, *Upscale photo* | [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1) | Qwen Research License (non-commercial research only) |
| `qwen_image_edit_2511_fp8_e4m3fn.safetensors` | `diffusion_models` | 20.4 GB | Camera angle | [drbaph/Qwen-Image-Edit-2511-FP8](https://huggingface.co/drbaph/Qwen-Image-Edit-2511-FP8) | see the model page |
| `qwen_image_vae.safetensors` | `vae` | 0.3 GB | Camera angle | [Comfy-Org/Qwen-Image_ComfyUI](https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI) | see the model page |
| `Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors` | `loras` | 0.1 GB | *Long MiniMax*, *Film from storyboard*, *Picture script* | [Jacob121294/h3-restore-enhance-improve-lora](https://huggingface.co/Jacob121294/h3-restore-enhance-improve-lora) | MiniMax H3 Community License |
| `rt_detr_v4-x-hgnet_fp16.safetensors` | `diffusion_models` | 0.1 GB | *Edit video* | [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose) | see the model page |
| `sam3.1_multiplex_fp16.safetensors` | `checkpoints` | 1.7 GB | *All in One*, Edit video | [Comfy-Org/sam3.1](https://huggingface.co/Comfy-Org/sam3.1) | see the model page |
| `SbReader-v1-Q6_K.gguf` | `LLM/sbreader` | 6.7 GB | Film from storyboard | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | see the model page |
| `SbWriter-v6-Q6_K.gguf` | `LLM/sbwriter` | 6.7 GB | *Film from storyboard* | [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models) | see the model page |
| `sdpose_wholebody_fp16.safetensors` | `checkpoints` | 1.9 GB | *Edit video* | [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose) | see the model page |
| `sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors` | `loras` | 0.8 GB | *Image*, *Image edit* | [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1) | Apache 2.0 |
| `sensenova_u1.6_8b_mot_int8_convrot.safetensors` | `checkpoints` | 17.6 GB | *Image*, *Image edit* | [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1) | Apache 2.0 |
| `sheetsage2_bf16.safetensors` | `audio_encoders` | 1.4 GB | *Music* | [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2) | see the model page |
| `t5xxl_fp16.safetensors` | `text_encoders` | 9.8 GB | *Face swap*, *Inpaint* | [comfyanonymous/flux_text_encoders](https://huggingface.co/comfyanonymous/flux_text_encoders) | see the model page |
| `taeh3.safetensors` | `vae_approx` | 0.0 GB | *All in One*, *Dialogue*, *Long video*, *Long MiniMax*, *Film from storyboard*, *Picture script*, *Scene blocking*, *Edit video* | [Kijai/MiniMax-H3-TAE](https://huggingface.co/Kijai/MiniMax-H3-TAE) | MiniMax H3 Community License |
| `TAEQwenImage21_AcademiaSD.safetensors` | `vae_approx` | 0.0 GB | *Image*, *Storyboard*, *Image edit*, *Photo restore*, *Face swap*, *Inpaint*, *Upscale photo* | [AcademiaSD/TAE-Qwen-Image-2.1](https://huggingface.co/AcademiaSD/TAE-Qwen-Image-2.1) | see the model page |
| `TaoMate-H3-3step-ComfyUI.safetensors` | `loras/h3` | 2.5 GB | Quick video, *Long MiniMax*, *Film from storyboard*, *Picture script* | [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) | MiniMax H3 Community License |
| `texture_fix_vae_for_qwen_image_2.1_bf16.safetensors` | `vae` | 0.7 GB | Image, Storyboard, Image edit, Photo restore, Face swap, Inpaint, *Upscale photo* | [madebyollin/texture-fix-vae-for-qwen-image-2.1](https://huggingface.co/madebyollin/texture-fix-vae-for-qwen-image-2.1) | Qwen Research License (non-commercial research only) |
| `transformer_int8_convrot.safetensors` | `recavsr` | 6.3 GB | *Enhance video* | [PedroMarinhoDev/ReCaVSR-ComfyUI](https://huggingface.co/PedroMarinhoDev/ReCaVSR-ComfyUI) | see the model page |
| `trellis_2_int8_convrot.safetensors` | `diffusion_models` | 5.3 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | see the model page |
| `trellis_2_shape_vae_bf16.safetensors` | `vae` | 1.1 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | see the model page |
| `trellis_2_texture_vae_bf16.safetensors` | `vae` | 0.9 GB | 3D model | [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2) | see the model page |
| `umt5_xxl_fp16.safetensors` | `text_encoders` | 11.4 GB | Dance, Character motion | [Comfy-Org/Wan_2.1_ComfyUI_repackaged](https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged) | see the model page |
| `umt5_xxl_fp8_e4m3fn_scaled.safetensors` | `text_encoders` | 6.7 GB | Wan Animate, *Character motion*, *Edit video* | [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2) | see the model page |
| `wan2.1_14B_SCAIL_2_int8_convrot.safetensors` | `diffusion_models` | 16.7 GB | *Edit video* | [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2) | see the model page |
| `wan2.1_SCAIL_2_DPO_lora_bf16.safetensors` | `loras` | 1.2 GB | *Edit video* | [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2) | see the model page |
| `wan2.2_bernini_r_high_noise_int8_convrot.safetensors` | `diffusion_models` | 14.5 GB | *Edit video* | [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R) | see the model page |
| `wan2.2_bernini_r_low_noise_int8_convrot.safetensors` | `diffusion_models` | 14.5 GB | *Edit video* | [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R) | see the model page |
| `wan2.2_dancer_14b_global_fp8_scaled.safetensors` | `diffusion_models` | 18.3 GB | Dance, Character motion | [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer) | see the model page |
| `wan2.2_dancer_14b_local_fp8_scaled.safetensors` | `diffusion_models` | 18.3 GB | Dance, Character motion | [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer) | see the model page |
| `Wan2_1_VAE_bf16.safetensors` | `vae` | 0.3 GB | Dance, Wan Animate, Character motion, *Edit video* | [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy) | see the model page |
| `wan_animate_2_int8_convrot.safetensors` | `diffusion_models` | 16.7 GB | Wan Animate, *Character motion* | [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2) | see the model page |
| `yue2_3b_int8_convrot.safetensors` | `checkpoints` | 4.0 GB | Music, *Film from storyboard*, *Picture script* | [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2) | see the model page |

## Language models and the prompt enhancer

**✨ Enhance**, translation to English and shot planning run as ordinary workflows in your ComfyUI; nothing leaves
your home. They need the ComfyUI-llama-cpp_vlm package (images, translation) and MiniMax-H3-Prompt-Rewriter-ComfyUI
(video), plus the models in `models/LLM` from the table above. The video rewriter node downloads MiniMax's writing
guides into `ComfyUI/user/minimax_h3_rewriter/guides`. The system prompts of the Qwen Image 2.1 and MiniMax H3 Image
enhancers are downloaded from the authors' official repositories. Without language models everything works; the ✨
buttons only report what is missing.

The **Film from storyboard** card has two models of its own from
[Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models):
SbReader reads the storyboard sheet and SbWriter writes the shot prompts. Names and folders must match exactly; the
app looks for the models by name.

## Services on the PC

PocketComfy for PC ([pc/launcher](pc/launcher)) also runs the **Higgs Audio** and **Fish Audio Drama 3** voices
(Dialogue card, voices in films), the **Chat** card (llama.cpp `llama-server`) and speech transcription (Whisper), and
frees the GPU before video generation. Without the PC part all other cards still work.

## Model licences

The repository contains no models; the installer and the Models page download them straight from their authors and
the licences apply to you as their operator. In particular: **Qwen Image 2.1** is under the Qwen Research License
(non-commercial research and evaluation only, [licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE));
the **MiniMax H3** and **MiniMax H3 Image** community licences exclude the EU, the United Kingdom, the Republic of
Korea and the USA without permission from MiniMax; **Higgs TTS 3** is non-commercial only; **Fish Audio Drama 3** uses
the Fish Audio Community License. Read the licence of every other model on its Hugging Face page.

## How to check you have everything

- In the app: **Settings → What the server is missing → Check server.** The app asks the server about every node
  class in its workflows and checks that the server offers the selected files (models, LoRA, VAE). Anything missing is
  listed with a link.
- On the PC: the **Models** page shows for each card what is downloaded and what is missing;
  `pc\install\over.ps1 -Root <Root>` verifies the installation (node classes, server, core, web interface).
