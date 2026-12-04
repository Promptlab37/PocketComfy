# Co appka potřebuje na serveru

PocketComfy je **dálkové ovládání ComfyUI z mobilu**. Samo nic negeneruje,
všechno počítá tvůj počítač. Tenhle soubor říká, co na něm musí být.
Seznam vychází přímo ze šablon workflow, které appka používá. Stejná data
čte tlačítko **Nastavení → Zkontrolovat server**, které vypíše, co konkrétně
chybí u tebe.

Nemusíš mít všechno. Stačí balíky a modely pro karty, které opravdu používáš.

## Základ

- **ComfyUI** v aktuální verzi, spuštěné s `--listen 0.0.0.0`. Většina modelů
  (MiniMax H3, MiniMax H3 Image, Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6,
  Ming-Image 0.2, YuE2, TRELLIS.2, LTX 2.5 uzly jádra, Depth Anything 3) má uzly
  přímo v jádře ComfyUI. Minimální verze: **0.45.3** (MiniMax H3 Image). Celý návod je vyzkoušený na čisté
  instalaci **ComfyUI 0.46.1**; novější verze ComfyUI nebo balíků uzlů může něco změnit, při potížích použij tuhle.
- Telefon na stejné síti, nebo VPN (např. [Tailscale](https://tailscale.com)).
- Doporučené: **ComfyUI-Manager**, chybějící custom nody přes něj doinstaluješ
  na pár kliknutí.

## Custom nody (podle karet)

| Balík | Potřebují karty |
|---|---|
| [ComfyUI-ALLinONE-MinimaxH3](https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3) | All in One, Dialogy (šablony workflow a endpoint `/h3one`) |
| [ComfyUI-VideoHelperSuite](https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite) | video karty, LTX 2.5 |
| [ComfyUI-KJNodes](https://github.com/kijai/ComfyUI-KJNodes) | video karty, živý náhled, Výměna tváře |
| [rgthree-comfy](https://github.com/rgthree/rgthree-comfy) | video karty, Výměna tváře |
| [ComfyUI-Spectrum-MiniMax-H3](https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3) | Dlouhé video |
| [ComfyUI-H3-Motion-Context-MultiRef](https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef) | Dlouhé video |
| [Comfyui_Minimax_h3_latent_Upscaler](https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler) | Dlouhé video (rychlý první záběr) a Rychlé video |
| [Minimax-H3-Latent-Continuation](https://github.com/SatoDive/Minimax-H3-Latent-Continuation) | Long MiniMax, Film ze storyboardu |
| [ComfyUI-MiniMax-H3-Turbo](https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo) | Long MiniMax, Film ze storyboardu (uzel MiniMaxH3TurboLoRA) |
| [MaskVidExperiments](https://github.com/drozbay/MaskVidExperiments) | Upravit video → Přemalovat |
| [ComfyUI-MiniMaxH3-TeaCache](https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache) | video karty (volitelné zrychlení) |
| [ComfyUI-LTXVideo](https://github.com/Lightricks/ComfyUI-LTXVideo) | LTX 2.5 (verze, která zná LTX 2.5) |
| [ComfyUI_Nvidia_VFX_Nodes](https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes) | Vylepšit video (RTX), Film ze storyboardu → Doostřit |
| [ComfyUI-SeedVR2_VideoUpscaler](https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler) | Zvětšit fotku, Vylepšit video (SeedVR2) |
| [ComfyUI-KSR-Unofficial](https://github.com/the-aSak/ComfyUI-KSR-Unofficial) | Zvětšit fotku → Kandinsky ImageSR 2.0 |
| [ComfyUI-Smart-Upscaler](https://github.com/HallettVisual/ComfyUI-Smart-Upscaler) | Zvětšit fotku → chytré zvětšení |
| [praveen-tools](https://github.com/Praveenhalder/praveen-tools) | Zvětšit fotku |
| [ComfyUI-DLSS5-Enhancer](https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer) | Zvětšit fotku → DLSS 5 (po instalaci jednou `install_runtime.py`) |
| [ComfyUI-Optical-Realism](https://github.com/skatardude10/ComfyUI-Optical-Realism) | Zvětšit fotku → realistická fotka |
| [ComfyUI-Inpaint-CropAndStitch](https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch) | Domalovat, Výměna tváře |
| [ComfyUI-AusBoss](https://github.com/ausboss/ComfyUI-AusBoss) | Domalovat → Rozšířit |
| [ComfyUI-PixelDriftFix](https://github.com/Mozer/ComfyUI-PixelDriftFix) | Úprava obrázku a Oprava fotky (Qwen Image 2.1; instalovat `git clone` bez pip) |
| [ComfyUI_essentials](https://github.com/cubiq/ComfyUI_essentials) | Výměna tváře |
| [ComfyUI-Impact-Pack](https://github.com/ltdrdata/ComfyUI-Impact-Pack) | Výměna tváře |
| [ComfyUI-GGUF](https://github.com/city96/ComfyUI-GGUF) | Obrázek → ERNIE Image Turbo a vlastní modely v GGUF |
| [ComfyUI_Seed-VC](https://github.com/billwuhao/ComfyUI_Seed-VC) | Upravit video → Změnit hlas (modely podle README balíku do `models/TTS`) |
| [ComfyUI-BingImageSelector](https://github.com/concarne000/ComfyUI-BingImageSelector) | Hledat obrázky na internetu (volitelné) |
| [MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) | ✨ Vylepšit u videa (volitelné, viz níž) |
| [ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) | ✨ Vylepšit u obrázků, překlad do angličtiny, návrh záběrů (volitelné) |
| [ComfyUI-Drama3](https://github.com/PedroMarinhoDev/ComfyUI-Drama3) | Dialogy → hlasy Fish Audio Drama 3 (volitelné, viz [spouštěč](server/spoustec/NAVOD.md)) |
| ComfyUI-PocketDuckMix (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu → Přidat hudbu, Doostřit |
| ComfyUI-PocketPrevis (v tomto repozitáři, `server/custom_nodes`) | Režie scény, Upravit video → Změnit hlas (potřebuje ffmpeg v PATH; Blender 5.x si stáhne sám) |
| ComfyUI-H3-AdalnRef2va (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu → Singularity drží hlas (volba) |
| ComfyUI-PocketPostprodukce (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu → Akční střih, Titulky, Ruchy (viz README balíku) |
| ComfyUI-H3-NativeAudioLock (v tomto repozitáři, `server/custom_nodes`) | Dokončení filmu → Regenerovat 2K |
| ComfyUI-H3-TesseractOCR (v tomto repozitáři, `server/custom_nodes`) | Film ze storyboardu → doslovné čtení popisků (volitelné, potřebuje Tesseract, viz README balíku) |
| [ComfyUI-Fantastic-MiniMaxH3-PromptBuilder](https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder) | postavy uložené na počítači (RefMod) ve filmech |

Vlastní balíky z `server/custom_nodes` se instalují zkopírováním složky do
`ComfyUI/custom_nodes/` a restartem ComfyUI (PocketPostprodukce navíc `pip install -r requirements.txt`).

## Záplaty cizích balíků (`server/patches`)

Některé funkce potřebují malou úpravu cizího balíku. Každá složka v `server/patches` má README s postupem:
- **Minimax-H3-Latent-Continuation**: `patch_refmods.py` přidá postavy uložené na počítači (RefMod) do filmů
  z karty Film ze storyboardu a z dialogů. Bez ní se takový běh zastaví s hláškou.
- **ComfyUI-MiniMax-H3-Turbo**: `patch_turbo_lora.py`, bez ní uzel tiše nepoužije část LoRA (Turbo 8step,
  Realističtější podání, Detaily, Eros Max).
- **ComfyUI-PixelDriftFix**: `patch_pixeldrift.py` zabrání zdeformované fotce po velké úpravě.
- **ComfyUI_Seed-VC**: opravené soubory pro novější torchaudio a huggingface_hub (Změnit hlas).

Rozhoduje třída uzlu, ne jméno balíku: kontrola v appce ověřuje třídy.

## Modely (složka `models/`)

Skript `instalace-serveru.bat` umí stáhnout všechno, co je veřejně dostupné,
po kartách, ať nestahuješ, co nepoužiješ. Složky `models/unet` a
`models/diffusion_models` jsou pro ComfyUI jedna a táž složka.

### Video: MiniMax H3
Z [Comfy-Org/MiniMax-H3](https://huggingface.co/Comfy-Org/MiniMax-H3):
- `diffusion_models/minimax_h3_fl2va_pruned_int8_convrot.safetensors` (video z textu a obrázků, 19,5 GB)
- `diffusion_models/minimax_h3_ref2va_pruned_int8_convrot.safetensors` (reference, Dialogy, 19,5 GB)
- `text_encoders/qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors` (14,6 GB) a
  `text_encoders/qwen3vl_32b_minimax_h3_int8_convrot.safetensors` (Rychlé video, Režie scény a H3 Image, 25,3 GB)
- `vae/minimax_h3_video_vae_fp16.safetensors`, `vae/minimax_h3_audio_vae_fp32.safetensors`
- `vae/minimax_h3_video_vae_int8_convrot.safetensors` a
  `model_patches/minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors` (Režie scény, Upravit video → podle předlohy)
- `loras/minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors` (Long MiniMax, Film ze storyboardu)
- `vae_approx/taeh3.safetensors` (živý náhled, volitelné), z [Kijai/MiniMax-H3-TAE](https://huggingface.co/Kijai/MiniMax-H3-TAE)

Zrychlovací LoRA profilu Turbo z [lightx2v/Minimax-h3-Turbo](https://huggingface.co/lightx2v/Minimax-h3-Turbo):
`minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` (bez referencí) a
`minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors` (s referencemi); další verze nabídne appka podle serveru.

Volitelné LoRA a modely (appka je nabídne, když je najde):
- `loras/h3/TaoMate-H3-3step-ComfyUI.safetensors` (Rychlé video, volba 3 + 2): soubor `experimental/minimax_h3_taomate_fl2va_3step_ema_comfyui.safetensors`
  z [drbaph/MiniMax-H3-Turbo-Lora-ComfyUI](https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI) ulož pod tímto názvem
- `loras/minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors` a `…_step600_pruned_comfyui.safetensors` (Obnovit detaily), z téhož repozitáře
- `loras/minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors` (All in One, profil Fast), z [drozbay/MiniMax-H3-FastH3-Preview-LoRA](https://huggingface.co/drozbay/MiniMax-H3-FastH3-Preview-LoRA) (složka `loras/`)
- `loras/h3/open_h3_regenerate_2k_comfyui_bf16_v1.safetensors` (Dokončení filmu, Regenerovat 2K): soubor
  `minimax_h3_open_regenerate_2k_rank576_comfyui_bf16.safetensors` z [Rkss/Open-H3-Regenerate-2K-lora](https://huggingface.co/Rkss/Open-H3-Regenerate-2K-lora) ulož pod tímto názvem
- `diffusion_models/10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors` a `loras/10Eros_Max_H3_test2_pruned_r128.safetensors` (Long MiniMax, volba Eros Max), z [QrusherZA/10Eros-Max-int8-convrot](https://huggingface.co/QrusherZA/10Eros-Max-int8-convrot)
- `latent_upscale_models/minimax_h3_latent_upscaler_3d_fp16.safetensors` (Rychlé video, Dlouhé video), z [LBH-123-AI/Minimax_h3_latent_Upscaler](https://huggingface.co/LBH-123-AI/Minimax_h3_latent_Upscaler)
- `loras/h3-realism-people-t2v-i2v-r2v.safetensors` (Realističtější podání), z [fal/MiniMax-H3-Realism-People-LoRA](https://huggingface.co/fal/MiniMax-H3-Realism-People-LoRA)
- `loras/Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors` (Detaily), z [Jacob121294/h3-restore-enhance-improve-lora](https://huggingface.co/Jacob121294/h3-restore-enhance-improve-lora)
- `loras/h3_character_swap_pro4500_1000.safetensors` (Upravit video → vyměnit postavu motorem H3), z [akatz-ai/MiniMax-H3-Character-Swap-LoRA](https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA)
- `diffusion_models/Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors` (Film ze storyboardu, Long MiniMax), z [WarmBloodAban/Minimax-h3_Singularity](https://huggingface.co/WarmBloodAban/Minimax-h3_Singularity)
- `checkpoints/sam3.1_multiplex_fp16.safetensors` (Upravit video → Přemalovat, vyměnit postavu), z [Comfy-Org/sam3.1](https://huggingface.co/Comfy-Org/sam3.1)
- `checkpoints/sdpose_wholebody_fp16.safetensors` a `diffusion_models/rt_detr_v4-x-hgnet_fp16.safetensors` (Upravit video → podle předlohy), z [Comfy-Org/SDPose](https://huggingface.co/Comfy-Org/SDPose)

### Video: LTX 2.5
Z [Lightricks/LTX-2.5](https://huggingface.co/Lightricks/LTX-2.5) (licenci je potřeba na Hugging Face odklepnout;
`instalace-serveru.bat` pak stahuje s tvým tokenem v proměnné `HF_TOKEN`):
`diffusion_models/ltx-2.5-22b-distilled-transformer-comfy-int8-convrot.safetensors` (21 GB),
`text_encoders/gemma4-12b-with-proj-ltx-2.5-comfy-int8-convrot.safetensors` (15 GB),
`vae/ltx-2.5-video-vae-bf16.safetensors`, `vae/ltx-2.5-audio-vae-bf16.safetensors`,
`latent_upscale_models/ltx-2.5-latent-spatial-upscaler-x2-bf16-1.0.safetensors`.

### Video: Pohyb postavy a Upravit video (Wan)
- Wan-Dancer: `diffusion_models/wan2.2_dancer_14b_global_fp8_scaled.safetensors` a `…_local_fp8_scaled.safetensors`
  z [Comfy-Org/Wan-Dancer](https://huggingface.co/Comfy-Org/Wan-Dancer), `text_encoders/umt5_xxl_fp16.safetensors`
- Wan-Animate 2: `diffusion_models/wan_animate_2_int8_convrot.safetensors` a `text_encoders/umt5_xxl_fp8_e4m3fn_scaled.safetensors`
  z [Comfy-Org/Wan-Animate-2](https://huggingface.co/Comfy-Org/Wan-Animate-2)
- SCAIL-2 (vyměnit postavu): `diffusion_models/wan2.1_14B_SCAIL_2_int8_convrot.safetensors` a
  `loras/wan2.1_SCAIL_2_DPO_lora_bf16.safetensors` z [Comfy-Org/SCAIL-2](https://huggingface.co/Comfy-Org/SCAIL-2)
- Bernini-R (podle zadání): `diffusion_models/wan2.2_bernini_r_high_noise_int8_convrot.safetensors` a `…_low_noise_…`
  z [Comfy-Org/Bernini-R](https://huggingface.co/Comfy-Org/Bernini-R)
- společné: `vae/Wan2_1_VAE_bf16.safetensors` a LoRA `lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors`
  / `lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors` z [Kijai/WanVideo_comfy](https://huggingface.co/Kijai/WanVideo_comfy),
  `clip_vision/clip_vision_h.safetensors`
- Vylepšit video → zplynulit: `frame_interpolation/film_net_fp16.safetensors` z [Comfy-Org/frame_interpolation](https://huggingface.co/Comfy-Org/frame_interpolation)

### Obrázek
- **Qwen Image 2.1** (Obrázek, Úprava, Oprava fotky, Domalovat, Výměna tváře, chytré zvětšení), z
  [Comfy-Org/Qwen-Image-2.1](https://huggingface.co/Comfy-Org/Qwen-Image-2.1):
  `diffusion_models/qwen_image_2.1_int8_convrot.safetensors` (7,3 GB), `text_encoders/qwen3vl_8b_int8_convrot.safetensors` (9,4 GB)
  a VAE `texture_fix_vae_for_qwen_image_2.1_bf16.safetensors` z
  [madebyollin/texture-fix-vae-for-qwen-image-2.1](https://huggingface.co/madebyollin/texture-fix-vae-for-qwen-image-2.1).
  Volitelně ✨ přepisovače `text_encoders/qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors` a `…_pe_i2i…` (po 9,5 GB),
  LoRA `qwen-image-2.1-outpaint-v2.safetensors` (Rozšířit), `Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors`
  (Odstranit předmět), `elusarcas-qwen2-1-detailer-v1.safetensors` (Oprava fotky, Detailer),
  `bfs_head_v1.1_qwen_2.1.safetensors`, `bfs_body_swap_v1.0_qwen_2.1.safetensors` a `p_qwen_image_2.1_8step_v0.1.safetensors`
  (Výměna tváře), náhled `vae_approx/TAEQwenImage21_AcademiaSD.safetensors`.
- **MiniMax H3 Image** (Obrázek, Úprava, Storyboard 3×3), z [Comfy-Org/MiniMax-H3-Image](https://huggingface.co/Comfy-Org/MiniMax-H3-Image):
  `diffusion_models/minimax_h3_image_pruned_int8_convrot.safetensors` (21 GB), `vae/minimax_h3_image_vae_fp16.safetensors`,
  enkodér `qwen3vl_32b_minimax_h3_int8_convrot.safetensors` (viz Video).
- **FLUX 3 Klein**, z [black-forest-labs/flux-3-image-klein-comfy](https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy)
  (licenci je potřeba na Hugging Face odklepnout): model `flux3-image-klein-int8-convrot.safetensors` ulož jako
  `diffusion_models/flux3_image_klein_sd_int8_convrot.safetensors`, `text_encoders/qwen3vl_4b_int8_convrot.safetensors`,
  a VAE z téhož repozitáře ulož jako `vae/flux3-vae.safetensors`.
- **FLUX.2 Klein 9B** (Obrázek, Úprava, Domalovat): `diffusion_models/flux-2-klein-9b.safetensors` (fp8 vydání
  [black-forest-labs/FLUX.2-klein-9b-fp8](https://huggingface.co/black-forest-labs/FLUX.2-klein-9b-fp8), uložit pod tímhle názvem),
  `text_encoders/qwen_3_8b_fp8mixed.safetensors` a `vae/flux2-vae.safetensors` z
  [Comfy-Org/vae-text-encorder-for-flux-klein-9b](https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b),
  pro úpravy `vae/full_encoder_small_decoder.safetensors` z [black-forest-labs/FLUX.2-small-decoder](https://huggingface.co/black-forest-labs/FLUX.2-small-decoder).
- **SenseNova U1.6** (Obrázek, Úprava), z [Comfy-Org/SenseNova-U1](https://huggingface.co/Comfy-Org/SenseNova-U1):
  `checkpoints/sensenova_u1.6_8b_mot_int8_convrot.safetensors` (17,6 GB) a `loras/sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors`;
  přepisovače Qwen PE výš.
- **Ming-Image 0.2** (Obrázek, Úprava), z [Comfy-Org/Ming-Image](https://huggingface.co/Comfy-Org/Ming-Image):
  `diffusion_models/ming_image_0.2_design_int8_convrot.safetensors`, `text_encoders/ming_image_0.2_ling_mini_2.0_w4a8.safetensors`,
  `vae/ming_image_vae_bf16.safetensors`.
- **ERNIE Image Turbo**: `ernie-image-turbo-Q8_0.gguf` z [unsloth/ERNIE-Image-Turbo-GGUF](https://huggingface.co/unsloth/ERNIE-Image-Turbo-GGUF)
  a `text_encoders/ministral-3-3b.safetensors` z [Comfy-Org/ERNIE-Image](https://huggingface.co/Comfy-Org/ERNIE-Image), VAE `flux2-vae.safetensors`.
- **Flux Fill** (Domalovat, Výměna tváře): `flux1-Fill-Dev_FP8.safetensors`, `clip_l.safetensors`, `t5xxl_fp16.safetensors`,
  VAE `ae.sft`, LoRA `comfyui_portrait_lora64.safetensors` (ACE++) a `FLUX.1-Turbo-Alpha.safetensors`.
- **Úhel kamery**: `diffusion_models/qwen_image_edit_2511_fp8_e4m3fn.safetensors`, `text_encoders/qwen_2.5_vl_7b_fp8_scaled.safetensors`,
  `vae/qwen_image_vae.safetensors`, LoRA `qwen-image-edit-2511-multiple-angles-lora.safetensors` a
  `Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors`.

### Zvětšit fotku
- SeedVR2: `seedvr2_ema_7b-Q4_K_M.gguf` a `ema_vae_fp16.safetensors` si balík stáhne sám do `models/SEEDVR2`.
- Kandinsky ImageSR 2.0: `diffusion_models/kandinsky_imagesr_2.0.safetensors` (10,3 GB) z
  [hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial](https://huggingface.co/hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial)
  a `vae/ae.safetensors` (VAE FLUX.1) z [Comfy-Org/z_image_turbo](https://huggingface.co/Comfy-Org/z_image_turbo/resolve/main/split_files/vae/ae.safetensors) (týž soubor jako `ae.sft`).
- Chytré zvětšení: Qwen Image 2.1 (výš) a `text_encoders/qwen3vl_4b_fp8_scaled.safetensors` z
  [Comfy-Org/Krea-2](https://huggingface.co/Comfy-Org/Krea-2).
- Realistická fotka: `geometry_estimation/depth_anything_3_mono_large.safetensors` z
  [Comfy-Org/Depth-Anything-3](https://huggingface.co/Comfy-Org/Depth-Anything-3).
- DLSS 5 žádný model nemá; runtime stáhne `install_runtime.py` balíku.

### Hudba a 3D
- **YuE2** (Hudba): `checkpoints/yue2_3b_int8_convrot.safetensors` a pro Předělat nahrávku
  `audio_encoders/sheetsage2_bf16.safetensors`, obojí z [Comfy-Org/YuE2](https://huggingface.co/Comfy-Org/YuE2).
  Pro podkresovou hudbu ve Filmu ze storyboardu `loras/yue2/ar_lora_inst_v3abc_comfyui.safetensors` z
  [Mothersuperior/YuE2-instrumental-cot-full-loras](https://huggingface.co/Mothersuperior/YuE2-instrumental-cot-full-loras)
  (licence CC BY-NC 4.0, jen nekomerčně).
- **TRELLIS.2** (3D model), z [Comfy-Org/TRELLIS.2](https://huggingface.co/Comfy-Org/TRELLIS.2): `diffusion_models/trellis_2_int8_convrot.safetensors`,
  `vae/trellis_2_shape_vae_bf16.safetensors`, `vae/trellis_2_texture_vae_bf16.safetensors`, `clip_vision/dino_v3_vit_l.safetensors`,
  a `background_removal/birefnet.safetensors` z [Comfy-Org/BiRefNet](https://huggingface.co/Comfy-Org/BiRefNet).
- **Pixal3D** (3D model, druhý motor), z [Comfy-Org/Pixal3D](https://huggingface.co/Comfy-Org/Pixal3D):
  `diffusion_models/pixal3d_int8_convrot.safetensors`, `clip_vision/dino_v3_L_naf_fp32.safetensors`
  a `geometry_estimation/moge_2_vitl_normal_fp16.safetensors` z [Comfy-Org/MoGe](https://huggingface.co/Comfy-Org/MoGe);
  VAE sdílí s TRELLIS.2.

## Jazykové modely (`models/LLM`, volitelné)

**✨ Vylepšit**, překlad do angličtiny a návrh záběrů jedou jako obyčejné workflow v tvém ComfyUI.
V telefonu se nic nestahuje a nic neodchází z domu. Potřebuješ balíky
[ComfyUI-llama-cpp_vlm](https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm) (obrázky, překlad) a
[MiniMax-H3-Prompt-Rewriter-ComfyUI](https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI) (video) a do `models/LLM`:
- [Huihui-Qwen3-VL-8B-Instruct-abliterated](https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF)
  (Q4_K_M nebo Q6_K) a `mmproj-F16.gguf`, uložený jako `Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf`,
- jen pro video adaptér [MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16](https://huggingface.co/pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF).

Karta **Chat** a překlad zadání do angličtiny u videa používají `models/LLM/gemma-4-26B-heretic/gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf`
(+ `gemma-4-26B-A4B-it-mmproj-BF16.gguf`) z [llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF](https://huggingface.co/llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF).

Uzel přepisovače videa si stáhne i psací příručky MiniMaxu do `ComfyUI/user/minimax_h3_rewriter/guides`.
Systémové prompty vylepšovačů Qwen Image 2.1 a MiniMax H3 Image si stáhne appka z oficiálních repozitářů autorů.
Bez jazykových modelů appka funguje, jen tlačítka ✨ ohlásí, co chybí.

Karta **Film ze storyboardu** má dva vlastní modely z
[Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models):
- `models/LLM/sbreader/SbReader-v1-Q6_K.gguf` + `mmproj-SbReader-v1.gguf` (čte list storyboardu; bez něj appka
  čtení listu odmítne s hláškou),
- `models/LLM/sbwriter/SbWriter-v6-Q6_K.gguf` (píše prompty záběrů; bez něj je píše obecný model Huihui výš).

Názvy a složky musí sedět přesně, appka modely hledá podle jména.

## Volitelné služby na počítači

**Spouštěč** ([server/spoustec](server/spoustec/NAVOD.md), port 8191) obsluhuje hlasy Higgs Audio a Fish Audio Drama 3
na kartě Dialogy a kartu Chat (llama.cpp `llama-server`). Před generováním videa uvolní grafiku. Bez něj fungují
všechny ostatní karty.

## Licence modelů

Appka žádné modely nešíří ani nestahuje; licence platí pro tebe jako jejich provozovatele. Hlavně:
**Qwen Image 2.1** je pod Qwen Research License (jen nekomerční výzkum a vyhodnocování,
[licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); komunitní licence **MiniMax H3** a
**MiniMax H3 Image** vylučují EU, Spojené království, Korejskou republiku a USA bez povolení od MiniMaxu;
**Higgs TTS 3** je jen pro nekomerční použití; **Fish Audio Drama 3** má Fish Audio Community License.
Licenci každého dalšího modelu si přečti na jeho stránce na Hugging Face.

## Jak ověřit, že máš všechno

V appce: **Nastavení → Co serveru chybí → Zkontrolovat server.** Appka se
zeptá serveru na každou třídu uzlu ze svých workflow a u výběrových vstupů
(modely, LoRA, VAE) ověří, že server soubor opravdu nabízí. Co chybí, vypíše
jmenovitě i s odkazem ke stažení.
