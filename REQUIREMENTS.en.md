# What the app needs on the server

PocketComfy is a **remote control for ComfyUI on your phone**. It generates
nothing on its own; your PC does all the work. This file lists what has to be
on that PC. The list comes straight from the workflow templates the app uses.
The **Settings → Check server** button reads the same data and tells you
exactly what is missing on your machine.

You don't need everything. Install only the node packs and models for the
cards you actually use.

## Basics

- **ComfyUI**, current version, started with `--listen 0.0.0.0`. Most models
  (MiniMax H3, MiniMax H3 Image, Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6,
  Ming-Image 0.2, YuE2, TRELLIS.2, Depth Anything 3) have their nodes built into
  ComfyUI core. Minimum version: **0.45.3** (MiniMax H3 Image). The whole guide is tested on a clean
  **ComfyUI 0.46.1** install; a newer ComfyUI or node pack may change things, use this version if you hit problems.
- The phone on the same network, or a VPN (e.g. [Tailscale](https://tailscale.com)).
- Recommended: **ComfyUI-Manager**, so missing custom nodes are a few clicks away.

## Custom nodes (by card)

| Pack | Needed by |
|---|---|
| [ComfyUI-ALLinONE-MinimaxH3](https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3) | All in One, Dialogue (workflow templates and the `/h3one` endpoint) |
| [ComfyUI-VideoHelperSuite](https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite) | video cards, LTX 2.5 |
| [ComfyUI-KJNodes](https://github.com/kijai/ComfyUI-KJNodes) | video cards, live preview, Face swap |
| [rgthree-comfy](https://github.com/rgthree/rgthree-comfy) | video cards, Face swap |
| [ComfyUI-Spectrum-MiniMax-H3](https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3) | Long video |
| [ComfyUI-H3-Motion-Context-MultiRef](https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef) | Long video |
| [Comfyui_Minimax_h3_latent_Upscaler](https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler) | Long video (fast first shot) and Quick video |
| [Minimax-H3-Latent-Continuation](https://github.com/SatoDive/Minimax-H3-Latent-Continuation) | Long MiniMax, Film from storyboard |
| [ComfyUI-MiniMax-H3-Turbo](https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo) | Long MiniMax, Film from storyboard (MiniMaxH3TurboLoRA node) |
| [MaskVidExperiments](https://github.com/drozbay/MaskVidExperiments) | Edit video → Repaint |
| [ComfyUI-MiniMaxH3-TeaCache](https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache) | video cards (optional speed-up) |
| [ComfyUI-LTXVideo](https://github.com/Lightricks/ComfyUI-LTXVideo) | LTX 2.5 (a version that knows LTX 2.5) |
| [ComfyUI_Nvidia_VFX_Nodes](https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes) | Enhance video (RTX), Film from storyboard → Sharpen |
| [ComfyUI-SeedVR2_VideoUpscaler](https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler) | Upscale photo, Enhance video (SeedVR2) |
| [ComfyUI-KSR-Unofficial](https://github.com/the-aSak/ComfyUI-KSR-Unofficial) | Upscale photo → Kandinsky ImageSR 2.0 |
| [ComfyUI-Smart-Upscaler](https://github.com/HallettVisual/ComfyUI-Smart-Upscaler) | Upscale photo → Smart upscale |
| [praveen-tools](https://github.com/Praveenhalder/praveen-tools) | Upscale photo |
| [ComfyUI-DLSS5-Enhancer](https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer) | Upscale photo → DLSS 5 (run `install_runtime.py` once after installing) |
| [ComfyUI-Optical-Realism](https://github.com/skatardude10/ComfyUI-Optical-Realism) | Upscale photo → Realistic photo |
| [ComfyUI-Inpaint-CropAndStitch](https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch) | Inpaint, Face swap |
| [ComfyUI-AusBoss](https://github.com/ausboss/ComfyUI-AusBoss) | Inpaint → Extend |
| [ComfyUI-PixelDriftFix](https://github.com/Mozer/ComfyUI-PixelDriftFix) | Image edit and Photo restore (Qwen Image 2.1; install with `git clone`, no pip) |
| [ComfyUI_essentials](https://github.com/cubiq/ComfyUI_essentials) | Face swap |
| [ComfyUI-Impact-Pack](https://github.com/ltdrdata/ComfyUI-Impact-Pack) | Face swap |
| [ComfyUI-GGUF](https://github.com/city96/ComfyUI-GGUF) | Image → ERNIE Image Turbo and custom GGUF models |
| [ComfyUI_Seed-VC](https://github.com/billwuhao/ComfyUI_Seed-VC) | Edit video → Change voice (models into `models/TTS` per the pack's README) |
| [ComfyUI-BingImageSelector](https://github.com/concarne000/ComfyUI-BingImageSelector) | Image search on the web (optional) |
| [MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) | ✨ Enhance for video (optional, see below) |
| [ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) | ✨ Enhance for images, translation to English, shot planning (optional) |
| [ComfyUI-Drama3](https://github.com/PedroMarinhoDev/ComfyUI-Drama3) | Dialogue → Fish Audio Drama 3 voices (optional, see the [launcher](server/spoustec/NAVOD.md)) |
| ComfyUI-PocketDuckMix (in this repository, `server/custom_nodes`) | Film from storyboard → Add music, Sharpen |
| ComfyUI-PocketPrevis (in this repository, `server/custom_nodes`) | Scene direction, Edit video → Change voice (needs ffmpeg in PATH; downloads Blender 5.x on its own) |
| ComfyUI-H3-AdalnRef2va (in this repository, `server/custom_nodes`) | Film from storyboard → Singularity keeps the voice (option) |
| ComfyUI-PocketPostprodukce (in this repository, `server/custom_nodes`) | Film from storyboard → Action cut, Subtitles, Ambience (see the pack's README) |
| ComfyUI-H3-NativeAudioLock (in this repository, `server/custom_nodes`) | Film finishing → Regenerate 2K |
| ComfyUI-H3-TesseractOCR (in this repository, `server/custom_nodes`) | Film from storyboard → literal reading of captions (optional, needs Tesseract, see the pack's README) |
| [ComfyUI-Fantastic-MiniMaxH3-PromptBuilder](https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder) | characters saved on the PC (RefMod) in films |

The packs in `server/custom_nodes` are installed by copying the folder into
`ComfyUI/custom_nodes/` and restarting ComfyUI (PocketPostprodukce also needs `pip install -r requirements.txt`).

## Patches for third-party packs (`server/patches`)

A few features need a small change to a third-party pack. Every folder in `server/patches` has a README:
- **Minimax-H3-Latent-Continuation**: `patch_refmods.py` adds characters saved on the PC (RefMod) to films
  from the Film from storyboard card and from dialogue. Without it such a run stops with a message.
- **ComfyUI-MiniMax-H3-Turbo**: `patch_turbo_lora.py`; without it the node silently skips some LoRAs (Turbo 8step,
  More realistic look, Details, Eros Max).
- **ComfyUI-PixelDriftFix**: `patch_pixeldrift.py` prevents a distorted photo after a large edit.
- **ComfyUI_Seed-VC**: fixed files for newer torchaudio and huggingface_hub (Change voice).

What counts is the node class, not the pack name: the app's check verifies classes.

## Models (`models/` folder)

On Windows, `instalace-serveru.bat` can download everything that is publicly
available, card by card, so you skip what you won't use. For ComfyUI,
`models/unet` and `models/diffusion_models` are one and the same folder.

### Video: MiniMax H3
From [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3):
- `diffusion_models/minimax_h3_fl2va_pruned_int8_convrot.safetensors` (video from text and images, 19.5 GB)
- `diffusion_models/minimax_h3_ref2va_pruned_int8_convrot.safetensors` (references, Dialogue, 19.5 GB)
- `text_encoders/qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors` (14.6 GB) and
  `text_encoders/qwen3vl_32b_minimax_h3_int8_convrot.safetensors` (Quick video, Scene direction and H3 Image, 25.3 GB)
- `vae/minimax_h3_video_vae_fp16.safetensors`, `vae/minimax_h3_audio_vae_fp32.safetensors`
- `vae/minimax_h3_video_vae_int8_convrot.safetensors` and
  `model_patches/minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors` (Scene direction, Edit video → follow a reference)
- `loras/minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors` (Long MiniMax, Film from storyboard)
- `vae_approx/taeh3.safetensors` (live preview, optional), from [Kijai/MiniMax-H3-TAE](https://huggingface.co/Kijai/MiniMax-H3-TAE)

Turbo profile speed-up LoRAs from [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo):
`minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` (no references) and
`minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` (with references); the app offers other versions it finds on the server.

Optional LoRAs and models (the app offers them once it finds them):
- `loras/h3/TaoMate-H3-3step-ComfyUI.safetensors` (Quick video, 3 + 2 option): save `experimental/minimax_h3_taomate_fl2va_3step_ema_comfyui.safetensors`
  from [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) under this name
- `loras/minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors` and `…_step600_pruned_comfyui.safetensors` (Restore details), from the same repository
- `loras/minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors` (All in One, Fast profile), from [drozbay/MiniMax-H3-FastH3-Preview-LoRA](https://huggingface.co/drozbay/MiniMax-H3-FastH3-Preview-LoRA) (folder `loras/`)
- `loras/h3/open_h3_regenerate_2k_comfyui_bf16_v1.safetensors` (Film finishing, Regenerate 2K): save
  `minimax_h3_open_regenerate_2k_rank576_comfyui_bf16.safetensors` from [Rkss/Open-H3-Regenerate-2K-lora](https://huggingface.co/Rkss/Open-H3-Regenerate-2K-lora) under this name
- `diffusion_models/10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors` and `loras/10Eros_Max_H3_test2_pruned_r128.safetensors` (Long MiniMax, Eros Max option), from [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot)
- `latent_upscale_models/minimax_h3_latent_upscaler_3d_fp16.safetensors` (Quick video, Long video), from [LBH-123-AI/Minimax_h3_latent_Upscaler](https://huggingface.co/LBH-123-AI/Minimax_h3_latent_Upscaler)
- `loras/h3-realism-people-t2v-i2v-r2v.safetensors` (More realistic look), from [fal/MiniMax-H3-Realism-People-LoRA](https://huggingface.co/fal/MiniMax-H3-Realism-People-LoRA)
- `loras/Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors` (Details), from [Jacob121294/h3-restore-enhance-improve-lora](https://huggingface.co/Jacob121294/h3-restore-enhance-improve-lora)
- `loras/h3_character_swap_pro4500_1000.safetensors` (Edit video → replace a character with H3), from [akatz-ai/MiniMax-H3-Character-Swap-LoRA](https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA)
- `diffusion_models/Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors` (Film from storyboard, Long MiniMax), from [WarmBloodAban/Minimax-h3_Singularity](https://huggingface.co/WarmBloodAban/Minimax-h3_Singularity)
- `checkpoints/sam3.1_multiplex_fp16.safetensors` (Edit video → Repaint, replace a character), from [Comfy-Org/sam3.1](https://huggingface.co/Comfy-Org/sam3.1)
- `checkpoints/sdpose_wholebody_fp16.safetensors` and `diffusion_models/rt_detr_v4-x-hgnet_fp16.safetensors` (Edit video → follow a reference), from [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose)

### Video: LTX 2.5
From [Lightricks/LTX-2.5](https://huggingface.co/Lightricks/LTX-2.5) (accept the license on Hugging Face first;
`instalace-serveru.bat` then downloads with your token in the `HF_TOKEN` variable):
`diffusion_models/ltx-2.5-22b-distilled-transformer-comfy-int8-convrot.safetensors` (21 GB),
`text_encoders/gemma4-12b-with-proj-ltx-2.5-comfy-int8-convrot.safetensors` (15 GB),
`vae/ltx-2.5-video-vae-bf16.safetensors`, `vae/ltx-2.5-audio-vae-bf16.safetensors`,
`latent_upscale_models/ltx-2.5-latent-spatial-upscaler-x2-bf16-1.0.safetensors`.

### Video: Character motion and Edit video (Wan)
- Wan-Dancer: `diffusion_models/wan2.2_dancer_14b_global_fp8_scaled.safetensors` and `…_local_fp8_scaled.safetensors`
  from [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer), `text_encoders/umt5_xxl_fp16.safetensors`
- Wan-Animate 2: `diffusion_models/wan_animate_2_int8_convrot.safetensors` and `text_encoders/umt5_xxl_fp8_e4m3fn_scaled.safetensors`
  from [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2)
- SCAIL-2 (replace a character): `diffusion_models/wan2.1_14B_SCAIL_2_int8_convrot.safetensors` and
  `loras/wan2.1_SCAIL_2_DPO_lora_bf16.safetensors` from [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2)
- Bernini-R (edit by instruction): `diffusion_models/wan2.2_bernini_r_high_noise_int8_convrot.safetensors` and `…_low_noise_…`
  from [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R)
- shared: `vae/Wan2_1_VAE_bf16.safetensors` and the LoRAs `lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors`
  / `lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors` from [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy),
  `clip_vision/clip_vision_h.safetensors`
- Enhance video → smoother: `frame_interpolation/film_net_fp16.safetensors` from [Comfy-Org/frame_interpolation](https://huggingface.co/Comfy-Org/frame_interpolation)

### Image
- **Qwen Image 2.1** (Image, Image edit, Photo restore, Inpaint, Face swap, Smart upscale), from
  [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1):
  `diffusion_models/qwen_image_2.1_int8_convrot.safetensors` (7.3 GB), `text_encoders/qwen3vl_8b_int8_convrot.safetensors` (9.4 GB)
  and the VAE `texture_fix_vae_for_qwen_image_2.1_bf16.safetensors` from
  [madebyollin/texture-fix-vae-for-qwen-image-2.1](https://huggingface.co/madebyollin/texture-fix-vae-for-qwen-image-2.1).
  Optional ✨ rewriters `text_encoders/qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors` and `…_pe_i2i…` (9.5 GB each),
  LoRAs `qwen-image-2.1-outpaint-v2.safetensors` (Extend), `Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors`
  (Remove object), `elusarcas-qwen2-1-detailer-v1.safetensors` (Photo restore, Detailer),
  `bfs_head_v1.1_qwen_2.1.safetensors`, `bfs_body_swap_v1.0_qwen_2.1.safetensors` and `p_qwen_image_2.1_8step_v0.1.safetensors`
  (Face swap), preview `vae_approx/TAEQwenImage21_AcademiaSD.safetensors`.
- **MiniMax H3 Image** (Image, Image edit, Storyboard 3×3), from [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image):
  `diffusion_models/minimax_h3_image_pruned_int8_convrot.safetensors` (21 GB), `vae/minimax_h3_image_vae_fp16.safetensors`,
  encoder `qwen3vl_32b_minimax_h3_int8_convrot.safetensors` (see Video).
- **FLUX 3 Klein**, from [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy)
  (accept the license on Hugging Face first): save the model `flux3-image-klein-int8-convrot.safetensors` as
  `diffusion_models/flux3_image_klein_sd_int8_convrot.safetensors`, plus `text_encoders/qwen3vl_4b_int8_convrot.safetensors`,
  and save the VAE from the same repository as `vae/flux3-vae.safetensors`.
- **FLUX.2 Klein 9B** (Image, Image edit, Inpaint): `diffusion_models/flux-2-klein-9b.safetensors` (the fp8 release
  [black-forest-labs/FLUX.2-klein-9b-fp8](https://huggingface.co/black-forest-labs/FLUX.2-klein-9b-fp8), saved under this name),
  `text_encoders/qwen_3_8b_fp8mixed.safetensors` and `vae/flux2-vae.safetensors` from
  [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b),
  and for edits `vae/full_encoder_small_decoder.safetensors` from [black-forest-labs/FLUX.2-small-decoder](https://huggingface.co/black-forest-labs/FLUX.2-small-decoder).
- **SenseNova U1.6** (Image, Image edit), from [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1):
  `checkpoints/sensenova_u1.6_8b_mot_int8_convrot.safetensors` (17.6 GB) and `loras/sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors`;
  the Qwen PE rewriters above.
- **Ming-Image 0.2** (Image, Image edit), from [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image):
  `diffusion_models/ming_image_0.2_design_int8_convrot.safetensors`, `text_encoders/ming_image_0.2_ling_mini_2.0_w4a8.safetensors`,
  `vae/ming_image_vae_bf16.safetensors`.
- **ERNIE Image Turbo**: `ernie-image-turbo-Q8_0.gguf` from [unsloth/ERNIE-Image-Turbo-GGUF](https://huggingface.co/unsloth/ERNIE-Image-Turbo-GGUF)
  and `text_encoders/ministral-3-3b.safetensors` from [Comfy-Org/ERNIE-Image](https://huggingface.co/Comfy-Org/ERNIE-Image), VAE `flux2-vae.safetensors`.
- **Flux Fill** (Inpaint, Face swap): `flux1-Fill-Dev_FP8.safetensors`, `clip_l.safetensors`, `t5xxl_fp16.safetensors`,
  VAE `ae.sft`, LoRAs `comfyui_portrait_lora64.safetensors` (ACE++) and `FLUX.1-Turbo-Alpha.safetensors`.
- **Camera angle**: `diffusion_models/qwen_image_edit_2511_fp8_e4m3fn.safetensors`, `text_encoders/qwen_2.5_vl_7b_fp8_scaled.safetensors`,
  `vae/qwen_image_vae.safetensors`, LoRAs `qwen-image-edit-2511-multiple-angles-lora.safetensors` and
  `Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors`.

### Upscale photo
- SeedVR2: the pack downloads `seedvr2_ema_7b-Q4_K_M.gguf` and `ema_vae_fp16.safetensors` into `models/SEEDVR2` by itself.
- Kandinsky ImageSR 2.0: `diffusion_models/kandinsky_imagesr_2.0.safetensors` (10.3 GB) from
  [hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial](https://huggingface.co/hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial)
  and `vae/ae.safetensors` (the FLUX.1 VAE) from [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo/resolve/main/split_files/vae/ae.safetensors) (the same file as `ae.sft`).
- Smart upscale: Qwen Image 2.1 (above) and `text_encoders/qwen3vl_4b_fp8_scaled.safetensors` from
  [Comfy-Org/Krea-2](https://huggingface.co/Comfy-Org/Krea-2).
- Realistic photo: `geometry_estimation/depth_anything_3_mono_large.safetensors` from
  [Comfy-Org/Depth-Anything-3](https://huggingface.co/Comfy-Org/Depth-Anything-3).
- DLSS 5 has no model; the pack's `install_runtime.py` downloads its runtime.

### Music and 3D
- **YuE2** (Music): `checkpoints/yue2_3b_int8_convrot.safetensors` and, for Remake a recording,
  `audio_encoders/sheetsage2_bf16.safetensors`, both from [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2).
  For background music in Film from storyboard, `loras/yue2/ar_lora_inst_v3abc_comfyui.safetensors` from
  [Mothersuperior/YuE2-instrumental-cot-full-loras](https://huggingface.co/Mothersuperior/YuE2-instrumental-cot-full-loras)
  (CC BY-NC 4.0, non-commercial only).
- **TRELLIS.2** (3D model), from [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2): `diffusion_models/trellis_2_int8_convrot.safetensors`,
  `vae/trellis_2_shape_vae_bf16.safetensors`, `vae/trellis_2_texture_vae_bf16.safetensors`, `clip_vision/dino_v3_vit_l.safetensors`,
  and `background_removal/birefnet.safetensors` from [Comfy-Org/BiRefNet](https://huggingface.co/Comfy-Org/BiRefNet).
- **Pixal3D** (3D model, second engine), from [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D):
  `diffusion_models/pixal3d_int8_convrot.safetensors`, `clip_vision/dino_v3_L_naf_fp32.safetensors`
  and `geometry_estimation/moge_2_vitl_normal_fp16.safetensors` from [Comfy-Org/MoGe](https://huggingface.co/Comfy-Org/MoGe);
  it shares the VAEs with TRELLIS.2.

## Language models (`models/LLM`, optional)

**✨ Enhance**, translation to English and shot planning run as ordinary workflows in your ComfyUI.
Nothing is downloaded to the phone and nothing leaves your home. You need the packs
[ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) (images, translation) and
[MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) (video), and in `models/LLM`:
- [Huihui-Qwen3-VL-8B-Instruct-abliterated](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF)
  (Q4_K_M or Q6_K) and `mmproj-F16.gguf`, saved as `Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf`,
- for video only, the adapter [MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16](https://huggingface.co/pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF).

The **Chat** card and the translation of video prompts to English use `models/LLM/gemma-4-26B-heretic/gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf`
(+ `gemma-4-26B-A4B-it-mmproj-BF16.gguf`) from [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF).

The video rewriter node also downloads MiniMax's writing guides into `ComfyUI/user/minimax_h3_rewriter/guides`.
The app downloads the Qwen Image 2.1 and MiniMax H3 Image enhancer system prompts from the authors' official repositories.
Without language models the app still works; the ✨ buttons just tell you what is missing.

The **Film from storyboard** card has two models of its own, from
[Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models):
- `models/LLM/sbreader/SbReader-v1-Q6_K.gguf` + `mmproj-SbReader-v1.gguf` (reads the storyboard sheet; without it
  the app refuses to read the sheet and says why),
- `models/LLM/sbwriter/SbWriter-v6-Q6_K.gguf` (writes the per-shot prompts; without it the generic Huihui model above writes them).

Keep the names and folders exactly as listed; the app finds the models by name.

## Optional services on the PC

The **launcher** ([server/spoustec](server/spoustec/NAVOD.md), port 8191) runs Higgs Audio and Fish Audio Drama 3 voices
for the Dialogue card and the Chat card (llama.cpp `llama-server`). It frees the GPU before video generation.
All other cards work without it.

## Model licenses

The app neither distributes nor downloads any models; their licenses apply to you as their operator. In particular:
**Qwen Image 2.1** is under the Qwen Research License (non-commercial research and evaluation only,
[license](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); the **MiniMax H3** and **MiniMax H3 Image**
community licenses exclude the EU, the UK, the Republic of Korea and the USA without authorization from MiniMax;
**Higgs TTS 3** is non-commercial only; **Fish Audio Drama 3** has the Fish Audio Community License.
Read the license of every other model on its Hugging Face page.

## How to check you have everything

In the app: **Settings → What's missing on the server → Check server.** The app
asks the server about every node class in its workflows and, for selection
inputs (models, LoRAs, VAEs), verifies the server really offers the file.
Whatever is missing is listed by name, with a download link.
