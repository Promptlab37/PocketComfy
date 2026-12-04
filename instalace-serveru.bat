@echo off
setlocal enabledelayedexpansion
REM ============================================================
REM  PocketComfy - instalace serverovych zavislosti do ComfyUI
REM  Spust tento soubor ze SLOZKY ComfyUI (tam, kde je main.py).
REM  1) naklonuje potrebne custom nody
REM  2) volitelne stahne verejne dostupne modely (po kartach)
REM  Po dokonceni RESTARTUJ ComfyUI a v aplikaci spust
REM  Nastaveni -^> Co serveru chybi -^> Zkontrolovat server.
REM
REM  Seznam odpovida appce 7.99 a souboru POZADAVKY.md.
REM  Odkazy na modely odpovidaji katalogu, ktery pouziva kontrola serveru v appce.
REM ============================================================

if not exist main.py (
  echo [CHYBA] Tento skript spust ze slozky ComfyUI - tam, kde je main.py.
  pause
  exit /b 1
)

echo.
echo === 1/2  Custom nody ===
REM --- video karty a All in One
call :klon https://github.com/LeonQ8/ComfyUI-ALLinONE-MinimaxH3
REM Karta Dlouhe video - uzel SpectrumApplyMiniMaxH3.
call :klon https://github.com/xmarre/ComfyUI-Spectrum-MiniMax-H3
REM Karta LTX 2.5 - uzly LTXV (verze, ktera zna LTX 2.5).
call :klon https://github.com/Lightricks/ComfyUI-LTXVideo
call :klon https://github.com/rgthree/rgthree-comfy
call :klon https://github.com/kijai/ComfyUI-KJNodes
REM Vymena tvare pres Qwen 2.1 - sampler deis_2m.
call :klon https://github.com/ClownsharkBatwing/RES4LYF
call :klon https://github.com/Kosinkadink/ComfyUI-VideoHelperSuite
REM Volitelne zrychleni video karet.
call :klon https://github.com/Icyoung/ComfyUI-MiniMaxH3-TeaCache
REM Karta Dlouhe video.
call :klon https://github.com/seitanism/ComfyUI-H3-Motion-Context-MultiRef
REM Karta Rychle video a Long MiniMax (volba 3 + 2) - latentni zvetsovac.
call :klon https://github.com/LBH-123-AI/Comfyui_Minimax_h3_latent_Upscaler
REM Karty Long MiniMax a Film ze storyboardu - navazovani pres ulozeny latent.
call :klon https://github.com/SatoDive/Minimax-H3-Latent-Continuation
REM Karty Long MiniMax a Film ze storyboardu - uzel MiniMaxH3TurboLoRA (plus zaplata viz server/patches).
call :klon https://github.com/Larryvrh/ComfyUI-MiniMax-H3-Turbo
REM Upravit video - Premalovat.
call :klon https://github.com/drozbay/MaskVidExperiments
REM Postavy ulozene na pocitaci (RefMod) ve filmech - plus zaplata viz server\patches.
call :klon https://github.com/Adudeguyman/ComfyUI-Fantastic-MiniMaxH3-PromptBuilder
REM --- karta Zvetsit fotku
call :klon https://github.com/numz/ComfyUI-SeedVR2_VideoUpscaler
call :klon https://github.com/Praveenhalder/praveen-tools
REM Metoda Chytre zvetseni na karte Zvetsit fotku (modely viz nize).
call :klon https://github.com/HallettVisual/ComfyUI-Smart-Upscaler
REM Vyber obrazku: Hledat na internetu (Bing). Zavislosti (Pillow, numpy) ComfyUI uz ma.
call :klon https://github.com/concarne000/ComfyUI-BingImageSelector
REM Volitelne: metoda DLSS 5 na karte Zvetsit fotku. Po naklonovani je potreba
REM jeste jednou spustit install_runtime.py - viz konec skriptu.
call :klon https://github.com/Blueforcer/ComfyUI-DLSS5-Enhancer
REM Vylepsit video (RTX) a Film ze storyboardu - Doostrit. Potrebuje grafiku NVIDIA RTX.
call :klon https://github.com/Comfy-Org/ComfyUI_Nvidia_VFX_Nodes
REM Zvetsit fotku - Kandinsky ImageSR 2.0.
call :klon https://github.com/the-aSak/ComfyUI-KSR-Unofficial
REM Zvetsit fotku - Realisticka fotka.
call :klon https://github.com/skatardude10/ComfyUI-Optical-Realism
REM Upravit video - Zmenit hlas (modely podle README balicku do models\TTS).
call :klon https://github.com/billwuhao/ComfyUI_Seed-VC
REM Volitelne: hlasy Fish Audio Drama 3 na karte Dialogy (viz server\spoustec\NAVOD.md).
call :klon https://github.com/PedroMarinhoDev/ComfyUI-Drama3
REM --- karty s obrazky
call :klon https://github.com/lquesada/ComfyUI-Inpaint-CropAndStitch
REM Domalovat - Rozsirit obrazek.
call :klon https://github.com/ausboss/ComfyUI-AusBoss
REM Uprava obrazku a Oprava fotky - Qwen Image 2.1.
call :klon https://github.com/Mozer/ComfyUI-PixelDriftFix
call :klon https://github.com/cubiq/ComfyUI_essentials
call :klon https://github.com/ltdrdata/ComfyUI-Impact-Pack
REM Karta Obrazek - volba ERNIE Image Turbo a vlastni modely v GGUF.
call :klon https://github.com/city96/ComfyUI-GGUF
REM Volitelne: tlacitko "Vylepsit (MiniMax)" na kartach All in One, Rychle video
REM a Long MiniMax - LLM prepise kratke zadani na plny H3 prompt. Model viz nabidka nize.
call :klon https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI
REM Volitelne: tlacitka "Vylepsit" a "Vylepsit (odvazane)" - Obrazek, Uprava obrazku,
REM LTX 2.5 - a Prelozit. Tenhle uzel si model sam nestahne - musi lezet
REM v models\LLM, viz nabidka nize.
call :klon https://github.com/lihaoyun6/ComfyUI-llama-cpp_vlm

echo.
echo   Pozn.: knihovny, ktere si nektere balicky zadaji v requirements.txt,
echo          doinstaluj pres ComfyUI-Manager - tlacitko Try Fix u balicku.
echo          Rucni "pip install -U" umi prepsat torch a shodit CUDA.
echo.
echo   Vlastni balicky ze slozky server\custom_nodes tohoto repozitare (PocketDuckMix,
echo   PocketPrevis, PocketPostprodukce, H3-AdalnRef2va, H3-NativeAudioLock, H3-TesseractOCR) zkopiruj
echo   do custom_nodes rucne. Zaplaty cizich balicku jsou ve slozce server\patches
echo   (kazda ma README s postupem).

echo.
echo === 2/2  Modely (volitelne, velke soubory) ===
echo Muzes stahnout jen karty, ktere chces pouzivat. Co uz mas, se preskoci.
echo.

set /p ODP="Video karty - MiniMax H3, cca 59 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/diffusion_models/minimax_h3_fl2va_pruned_int8_convrot.safetensors" "models\diffusion_models\minimax_h3_fl2va_pruned_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/diffusion_models/minimax_h3_ref2va_pruned_int8_convrot.safetensors" "models\diffusion_models\minimax_h3_ref2va_pruned_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/text_encoders/qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors" "models\text_encoders\qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/vae/minimax_h3_video_vae_fp16.safetensors" "models\vae\minimax_h3_video_vae_fp16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/vae/minimax_h3_video_vae_int8_convrot.safetensors" "models\vae\minimax_h3_video_vae_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/vae/minimax_h3_audio_vae_fp32.safetensors" "models\vae\minimax_h3_audio_vae_fp32.safetensors"
)

set /p ODP="Video karty - zrychlovaci Turbo LoRA, cca 5,5 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/loras/minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors" "models\loras\minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/loras/minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors" "models\loras\minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/loras/minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors" "models\loras\minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors"
  echo   Pozn.: nabidku LoRA cte appka ze serveru - staci ty, ktere chces nabizet.
  echo         ref2v_turbo je zaroven LoRA, na ktere jede karta Long MiniMax.
)

set /p ODP="Upravit video - Premalovat a Vymenit postavu - SAM 3.1, cca 1,7 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/sam3.1/resolve/main/checkpoints/sam3.1_multiplex_fp16.safetensors" "models\checkpoints\sam3.1_multiplex_fp16.safetensors"
)

set /p ODP="Rychle video a Long MiniMax (3 + 2) - latentni zvetsovac, cca 0,7 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/LBH-123-AI/Minimax_h3_latent_Upscaler/resolve/main/minimax_h3_latent_upscaler_3d_conv_v1/minimax_h3_latent_upscaler_3d_conv_v1_fp16.safetensors" "models\latent_upscale_models\minimax_h3_latent_upscaler_3d_fp16.safetensors"
)

set /p ODP="Karta Rychle video - textovy enkoder int8, cca 25,3 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  REM Tahle predloha ma enkoder zapsany napevno - nvfp4 z video karet
  REM se pro ni nepouzije.
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/text_encoders/qwen3vl_32b_minimax_h3_int8_convrot.safetensors" "models\text_encoders\qwen3vl_32b_minimax_h3_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/drbaph/MiniMax-H3-Turbo-Lora-ComfyUI/resolve/main/experimental/minimax_h3_taomate_fl2va_3step_ema_comfyui.safetensors" "models\loras\h3\TaoMate-H3-3step-ComfyUI.safetensors"
)

set /p ODP="Karta Zvetsit fotku - Chytre zvetseni (potrebuje Qwen Image 2.1), cca 4,9 GB navic. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Krea-2/resolve/main/text_encoders/qwen3vl_4b_fp8_scaled.safetensors" "models\text_encoders\qwen3vl_4b_fp8_scaled.safetensors"
)

set /p ODP="Karta Zvetsit fotku - Kandinsky ImageSR 2.0, cca 10,6 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/hmdlsk/Kandinsky-ImageSR-2.0-ComfyUI-Unofficial/resolve/main/kandinsky_imagesr_2.0.safetensors" "models\diffusion_models\kandinsky_imagesr_2.0.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/z_image_turbo/resolve/main/split_files/vae/ae.safetensors" "models\vae\ae.safetensors"
)

set /p ODP="Karta Zvetsit fotku - Realisticka fotka (hloubka), cca 1,3 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Depth-Anything-3/resolve/main/geometry_estimation/depth_anything_3_mono_large.safetensors" "models\geometry_estimation\depth_anything_3_mono_large.safetensors"
)

set /p ODP="Karty Obrazek, Uprava a Storyboard - MiniMax H3 Image, cca 22 GB (+ enkoder int8 z karty Rychle video). Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3-Image/resolve/main/diffusion_models/minimax_h3_image_pruned_int8_convrot.safetensors" "models\diffusion_models\minimax_h3_image_pruned_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3-Image/resolve/main/vae/minimax_h3_image_vae_fp16.safetensors" "models\vae\minimax_h3_image_vae_fp16.safetensors"
  echo   Pozn.: vyzaduje ComfyUI 0.45.3 nebo novejsi.
)

set /p ODP="Karty Obrazek a Uprava - SenseNova U1.6, cca 18 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/SenseNova-U1/resolve/main/checkpoints/sensenova_u1.6_8b_mot_int8_convrot.safetensors" "models\checkpoints\sensenova_u1.6_8b_mot_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/SenseNova-U1/resolve/main/loras/sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors" "models\loras\sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors"
)

set /p ODP="Karty Obrazek a Uprava - Ming-Image 0.2. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Ming-Image/resolve/main/diffusion_models/ming_image_0.2_design_int8_convrot.safetensors" "models\diffusion_models\ming_image_0.2_design_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Ming-Image/resolve/main/text_encoders/ming_image_0.2_ling_mini_2.0_w4a8.safetensors" "models\text_encoders\ming_image_0.2_ling_mini_2.0_w4a8.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Ming-Image/resolve/main/vae/ming_image_vae_bf16.safetensors" "models\vae\ming_image_vae_bf16.safetensors"
)

echo.
echo   [rucne] Karta Obrazek - FLUX 3 Klein: licenci je potreba na Hugging Face odklepnout:
echo          https://huggingface.co/black-forest-labs/flux-3-image-klein-comfy
echo          diffusion_models\flux3-image-klein-int8-convrot.safetensors uloz jako
echo            models\diffusion_models\flux3_image_klein_sd_int8_convrot.safetensors
echo          text_encoders\qwen3vl_4b_int8_convrot.safetensors do models\text_encoders
echo          vae\flux2-vae.safetensors uloz jako models\vae\flux3-vae.safetensors
echo.

set /p ODP="Karta Obrazek - ERNIE Image Turbo, cca 15,5 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/unsloth/ERNIE-Image-Turbo-GGUF/resolve/main/ernie-image-turbo-Q8_0.gguf" "models\unet\ernie-image-turbo-Q8_0.gguf"
  call :stahni "https://huggingface.co/Comfy-Org/ERNIE-Image/resolve/main/text_encoders/ministral-3-3b.safetensors" "models\text_encoders\ministral-3-3b.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/ERNIE-Image/resolve/main/vae/flux2-vae.safetensors" "models\vae\flux2-vae.safetensors"
  echo   Pozn.: GGUF nacita uzel z balicku ComfyUI-GGUF, ten uz je naklonovany.
)

set /p ODP="Karty Obrazek a Domalovat - FLUX.2 Klein enkoder a VAE, cca 8,7 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b/resolve/main/split_files/text_encoders/qwen_3_8b_fp8mixed.safetensors" "models\text_encoders\qwen_3_8b_fp8mixed.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/vae-text-encorder-for-flux-klein-9b/resolve/main/split_files/vae/flux2-vae.safetensors" "models\vae\flux2-vae.safetensors"
  REM Uprava fotky pres Klein predlohu enkoduje, takze chce plny enkoder.
  call :stahni "https://huggingface.co/black-forest-labs/FLUX.2-small-decoder/resolve/main/full_encoder_small_decoder.safetensors" "models\vae\full_encoder_small_decoder.safetensors"
  echo   [rucne] samotny model flux-2-klein-9b.safetensors vydava Black Forest Labs
  echo          pod licenci, kterou je potreba na Hugging Face odklepnout:
  echo          https://huggingface.co/black-forest-labs/FLUX.2-klein-9b-fp8
  echo          Soubor uloz do models\diffusion_models pod nazvem flux-2-klein-9b.safetensors.
  echo   Pozn.: druha volba karty Domalovat jede na modelech z karty Vymena tvare.
)

set /p ODP="Karta Hudba - YuE2, cca 3,9 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/YuE2/resolve/main/checkpoints/yue2_3b_int8_convrot.safetensors" "models\checkpoints\yue2_3b_int8_convrot.safetensors"
  echo   Pozn.: uzly YuE2 jsou primo v jadru ComfyUI od verze 0.36.0.
  echo          Na starsi verzi se nic neinstaluje - ComfyUI se aktualizuje.
)

set /p ODP="Karta Hudba - Predelat nahravku - SheetSage2, cca 1,3 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  REM Prepisovac melodie do not. Jiny model nez YuE2 a jina slozka.
  call :stahni "https://huggingface.co/Comfy-Org/YuE2/resolve/main/audio_encoders/sheetsage2_bf16.safetensors" "models\audio_encoders\sheetsage2_bf16.safetensors"
  echo   Pozn.: k tomu je potreba i samotny YuE2 z nabidky vyse.
)

set /p ODP="Film ze storyboardu - podkresova hudba (instrumentalni LoRA pro YuE2), cca 213 MB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  REM Bez ni YuE2 po chvili zacne zpivat. Licence CC BY-NC 4.0 - jen nekomercne.
  call :stahni "https://huggingface.co/Mothersuperior/YuE2-instrumental-cot-full-loras/resolve/main/ar_lora_inst_v3abc_comfyui.safetensors" "models\loras\yue2\ar_lora_inst_v3abc_comfyui.safetensors"
  echo   Pozn.: k tomu je potreba i samotny YuE2 z nabidky vyse.
)

echo.
echo Karta LTX 2.5: modely Lightricks jsou za souhlasem s licenci. Nejdriv na
echo   https://huggingface.co/Lightricks/LTX-2.5 klikni na souhlas a pred spustenim
echo   tohoto skriptu nastav svuj token:  set HF_TOKEN=hf_...  (huggingface.co/settings/tokens)
set /p ODP="Karta LTX 2.5, cca 38 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  REM Vsechny tri rezimy karty: Z textu, Z obrazku a Ze zvuku. V rezimu
  REM Ze zvuku si graf pocet snimku spocita z delky zvuku.
  call :stahni "https://huggingface.co/Lightricks/LTX-2.5/resolve/main/diffusion_models/ltx-2.5-22b-distilled-transformer-comfy-int8-convrot.safetensors" "models\diffusion_models\ltx-2.5-22b-distilled-transformer-comfy-int8-convrot.safetensors"
  call :stahni "https://huggingface.co/Lightricks/LTX-2.5/resolve/main/text_encoders/gemma4-12b-with-proj-ltx-2.5-comfy-int8-convrot.safetensors" "models\text_encoders\gemma4-12b-with-proj-ltx-2.5-comfy-int8-convrot.safetensors"
  call :stahni "https://huggingface.co/Lightricks/LTX-2.5/resolve/main/vae/ltx-2.5-video-vae-bf16.safetensors" "models\vae\ltx-2.5-video-vae-bf16.safetensors"
  call :stahni "https://huggingface.co/Lightricks/LTX-2.5/resolve/main/vae/ltx-2.5-audio-vae-bf16.safetensors" "models\vae\ltx-2.5-audio-vae-bf16.safetensors"
  call :stahni "https://huggingface.co/Lightricks/LTX-2.5/resolve/main/latent_upscale_models/ltx-2.5-latent-spatial-upscaler-x2-bf16-1.0.safetensors" "models\latent_upscale_models\ltx-2.5-latent-spatial-upscaler-x2-bf16-1.0.safetensors"
  echo   Pozn.: balik ComfyUI-LTXVideo je naklonovany vyse; musi byt ve verzi,
  echo         ktera zna LTX 2.5.
)

REM ------------------------------------------------------------------
REM  Qwen Image 2.1 - Obrazek, Uprava obrazku, Oprava fotky, Domalovat,
REM  Vymena tvare a Chytre zvetseni.
REM ------------------------------------------------------------------
set /p ODP="Qwen Image 2.1 - Obrazek, Uprava, Oprava fotky, Domalovat, Vymena tvare; cca 17,5 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image-2.1/resolve/main/diffusion_models/qwen_image_2.1_int8_convrot.safetensors" "models\diffusion_models\qwen_image_2.1_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image-2.1/resolve/main/text_encoders/qwen3vl_8b_int8_convrot.safetensors" "models\text_encoders\qwen3vl_8b_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/madebyollin/texture-fix-vae-for-qwen-image-2.1/resolve/main/texture_fix_vae_for_qwen_image_2.1_bf16.safetensors" "models\vae\texture_fix_vae_for_qwen_image_2.1_bf16.safetensors"
  call :stahni "https://huggingface.co/reverentelusarca/elusarcas-qwen-2.1-detail-enhancer-lora/resolve/main/elusarcas-qwen2-1-detailer-v1.safetensors" "models\loras\elusarcas-qwen2-1-detailer-v1.safetensors"
  call :stahni "https://huggingface.co/prithivMLmods/Qwen-Image-2.1-Object-Remover-Bbox-turbo/resolve/main/Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors" "models\loras\Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors"
  echo   Pozn.: vyzaduje aktualni ComfyUI. Zadny custom node k tomu neni potreba.
)

REM  Vlastni prepisovace zadani od Qwenu. Nepovinne - karty jedou i bez nich,
REM  jen si zadani musis napsat sam.
set /p ODP="Vylepsovace zadani k Qwen Image 2.1 - nepovinne, cca 19 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image-2.1/resolve/main/text_encoders/qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors" "models\text_encoders\qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image-2.1/resolve/main/text_encoders/qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors" "models\text_encoders\qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors"
  echo   Pozn.: PE-I2I je pro upravy, PE-T2I pro generovani. Oba zadani potichu zjemni;
  echo         odvazany prepisovac je nize u vylepsovace promptu.
)

REM ------------------------------------------------------------------
REM  Pohyb postavy, rezim Podle hudby - Wan-Dancer 14B. Z fotky cloveka a hudby video, kde
REM  ten clovek tanci do rytmu. Choreografii si model vymysli sam podle
REM  rytmu; vzorove video s tancem se nikam nedava.
REM  Bezi ve dvou fazich: globalni model rozvrhne pohyb, lokalni ho
REM  dopili na 30 fps. Kazda faze je samostatny soubor po 17,1 GB.
REM ------------------------------------------------------------------
set /p ODP="Pohyb postavy, Podle hudby - Wan-Dancer 14B, cca 34,2 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Wan-Dancer/resolve/main/diffusion_models/wan2.2_dancer_14b_global_fp8_scaled.safetensors" "models\diffusion_models\wan2.2_dancer_14b_global_fp8_scaled.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Wan-Dancer/resolve/main/diffusion_models/wan2.2_dancer_14b_local_fp8_scaled.safetensors" "models\diffusion_models\wan2.2_dancer_14b_local_fp8_scaled.safetensors"
  echo   Pozn.: model vzorkuje 149 snimku najednou a ma 17 GB, tedy vic nez cela
  echo         16GB karta. Beh proto trva dlouho a preleva se do RAM.
)

set /p ODP="Pohyb postavy, Podle hudby - spolecne modely Wan, cca 13 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/main/split_files/text_encoders/umt5_xxl_fp16.safetensors" "models\text_encoders\umt5_xxl_fp16.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Wan2_1_VAE_bf16.safetensors" "models\vae\Wan2_1_VAE_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/main/split_files/clip_vision/clip_vision_h.safetensors" "models\clip_vision\clip_vision_h.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Lightx2v/lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors" "models\loras\lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors"
  echo   Pozn.: bez LoRA lightx2v jede karta na 25 kroku a cfg 5 misto 6 kroku.
)

REM ------------------------------------------------------------------
REM  Karta Vylepsit video - Zplynulit: interpolace snimku FILM (0,07 GB).
REM ------------------------------------------------------------------
set /p ODP="Vylepsit video - zplynuleni FILM, cca 0,07 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/frame_interpolation/resolve/main/frame_interpolation/film_net_fp16.safetensors" "models\frame_interpolation\film_net_fp16.safetensors"
)

REM ------------------------------------------------------------------
REM  Pohyb postavy, rezim Podle videa - Wan-Animate 2. Postava z fotky
REM  zopakuje pohyb z videa. VAE, clip_vision a LoRA lightx2v sdili
REM  s rezimem Podle hudby.
REM ------------------------------------------------------------------
set /p ODP="Pohyb postavy, Podle videa - Wan-Animate 2, cca 23,4 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Wan-Animate-2/resolve/main/diffusion_models/wan_animate_2_int8_convrot.safetensors" "models\diffusion_models\wan_animate_2_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Wan-Animate-2/resolve/main/text_encoders/umt5_xxl_fp8_e4m3fn_scaled.safetensors" "models\text_encoders\umt5_xxl_fp8_e4m3fn_scaled.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Wan2_1_VAE_bf16.safetensors" "models\vae\Wan2_1_VAE_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Wan_2.1_ComfyUI_repackaged/resolve/main/split_files/clip_vision/clip_vision_h.safetensors" "models\clip_vision\clip_vision_h.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Lightx2v/lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors" "models\loras\lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors"
)


REM ------------------------------------------------------------------
REM  Karta Vymena tvare - Qwen Image 2.1 (BFS Head + zrychleni Pruna).
REM  Modely Qwen Image 2.1 stahuje sekce Qwen Image 2.1 vyse.
REM ------------------------------------------------------------------
set /p ODP="Vymena tvare - Qwen 2.1 LoRA, cca 0,6 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Alissonerdx/BFS-Best-Face-Swap/resolve/main/bfs_head_v1.1_qwen_2.1.safetensors" "models\loras\bfs_head_v1.1_qwen_2.1.safetensors"
  call :stahni "https://huggingface.co/ameno-tech/Pruna-Qwen-Image-2.1/resolve/main/p_qwen_image_2.1_8step_v0.1.safetensors" "models\loras\p_qwen_image_2.1_8step_v0.1.safetensors"
)

REM Karta Domalovat - Rozsirit obrazek (outpaint LoRA pro Qwen 2.1).
REM Modely Qwen Image 2.1 stahuje sekce Qwen Image 2.1 vyse.
set /p ODP="Domalovat - Rozsirit obrazek, outpaint LoRA, cca 0,16 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA/resolve/main/qwen-image-2.1-outpaint-v2.safetensors" "models\loras\qwen-image-2.1-outpaint-v2.safetensors"
)

REM ------------------------------------------------------------------
REM  Karta Upravit video - Vymenit postavu (SCAIL-2 a MiniMax H3).
REM  VAE, enkoder, clip_vision a LoRA lightx2v sdili s Pohybem postavy.
REM ------------------------------------------------------------------
set /p ODP="Upravit video - vymenit postavu SCAIL-2, cca 18 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/SCAIL-2/resolve/main/diffusion_models/wan2.1_14B_SCAIL_2_int8_convrot.safetensors" "models\diffusion_models\wan2.1_14B_SCAIL_2_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/SCAIL-2/resolve/main/loras/wan2.1_SCAIL_2_DPO_lora_bf16.safetensors" "models\loras\wan2.1_SCAIL_2_DPO_lora_bf16.safetensors"
)
set /p ODP="Upravit video - vymenit postavu MiniMax H3 (LoRA), cca 0,16 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/akatz-ai/MiniMax-H3-Character-Swap-LoRA/resolve/main/h3_character_swap_pro4500_1000.safetensors" "models\loras\h3_character_swap_pro4500_1000.safetensors"
)

REM ------------------------------------------------------------------
REM  Karta Upravit video - Podle predlohy (MiniMax H3 + Fun ControlNet).
REM ------------------------------------------------------------------
set /p ODP="Upravit video - podle predlohy, cca 4,3 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/MiniMax-H3/resolve/main/model_patches/minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors" "models\model_patches\minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/SDPose/resolve/main/checkpoints/sdpose_wholebody_fp16.safetensors" "models\checkpoints\sdpose_wholebody_fp16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/SDPose/resolve/main/diffusion_models/rt_detr_v4-x-hgnet_fp16.safetensors" "models\diffusion_models\rt_detr_v4-x-hgnet_fp16.safetensors"
)

REM ------------------------------------------------------------------
REM  Karta Upravit video - Podle zadani (Bernini-R na Wan 2.2).
REM  Enkoder a VAE Wan sdili s Pohybem postavy.
REM ------------------------------------------------------------------
set /p ODP="Upravit video - podle zadani Bernini-R, cca 29,4 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Bernini-R/resolve/main/diffusion_models/wan2.2_bernini_r_high_noise_int8_convrot.safetensors" "models\diffusion_models\wan2.2_bernini_r_high_noise_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Bernini-R/resolve/main/diffusion_models/wan2.2_bernini_r_low_noise_int8_convrot.safetensors" "models\diffusion_models\wan2.2_bernini_r_low_noise_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Lightx2v/lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors" "models\loras\lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Wan-Animate-2/resolve/main/text_encoders/umt5_xxl_fp8_e4m3fn_scaled.safetensors" "models\text_encoders\umt5_xxl_fp8_e4m3fn_scaled.safetensors"
  call :stahni "https://huggingface.co/Kijai/WanVideo_comfy/resolve/main/Wan2_1_VAE_bf16.safetensors" "models\vae\Wan2_1_VAE_bf16.safetensors"
)


REM ------------------------------------------------------------------
REM  Karta Long MiniMax - volitelne sestavy modelu. Bez nich karta jede
REM  dal, jen tu volbu nenabidne. Eros Max neni verejne ke stazeni.
REM ------------------------------------------------------------------
set /p ODP="Long MiniMax - sestava FastVideo VSA, cca 22 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Jackxuanxuan/MiniMax-H3-experimental/resolve/main/minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors" "models\diffusion_models\minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors"
  echo   Pozn.: LoRA TaoMate k teto sestave - viz pokyny u karty Rychle video vyse.
)

REM ------------------------------------------------------------------
REM  Uhel kamery je JEDINA karta, ktera zustava na Qwen Image Edit 2511.
REM  Schopnost zmenit pohled je v LoRA multiple-angles a ta je trenovana
REM  na 2511 - na Qwen Image 2.1 nesedi, je to jina architektura.
REM  Proto se tu stahuje i zakladni model, ne jen LoRA.
REM ------------------------------------------------------------------
set /p ODP="Karta Uhel kamery - Qwen Image Edit 2511 + LoRA, cca 31 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/drbaph/Qwen-Image-Edit-2511-FP8/resolve/main/qwen_image_edit_2511_fp8_e4m3fn.safetensors" "models\diffusion_models\qwen_image_edit_2511_fp8_e4m3fn.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI/resolve/main/split_files/text_encoders/qwen_2.5_vl_7b_fp8_scaled.safetensors" "models\text_encoders\qwen_2.5_vl_7b_fp8_scaled.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Qwen-Image_ComfyUI/resolve/main/split_files/vae/qwen_image_vae.safetensors" "models\vae\qwen_image_vae.safetensors"
  call :stahni "https://huggingface.co/fal/Qwen-Image-Edit-2511-Multiple-Angles-LoRA/resolve/main/qwen-image-edit-2511-multiple-angles-lora.safetensors" "models\loras\qwen-image-edit-2511-multiple-angles-lora.safetensors"
  call :stahni "https://huggingface.co/lightx2v/Qwen-Image-Edit-2511-Lightning/resolve/main/Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors" "models\loras\Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors"
  echo   Pozn.: bez LoRA multiple-angles se pohled nezmeni - model fotku jen lehce prekresli.
)

set /p ODP="Karta Vymena tvare - Flux Fill + ACE++, cca 23 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Academia-SD/flux1-Fill-Dev-FP8/resolve/main/flux1-Fill-Dev_FP8.safetensors" "models\diffusion_models\flux1-Fill-Dev_FP8.safetensors"
  call :stahni "https://huggingface.co/comfyanonymous/flux_text_encoders/resolve/main/clip_l.safetensors" "models\text_encoders\clip_l.safetensors"
  call :stahni "https://huggingface.co/comfyanonymous/flux_text_encoders/resolve/main/t5xxl_fp16.safetensors" "models\text_encoders\t5xxl_fp16.safetensors"
  call :stahni "https://huggingface.co/ali-vilab/ACE_Plus/resolve/main/portrait/comfyui_portrait_lora64.safetensors" "models\loras\comfyui_portrait_lora64.safetensors"
  call :stahni "https://huggingface.co/alimama-creative/FLUX.1-Turbo-Alpha/resolve/main/diffusion_pytorch_model.safetensors" "models\loras\FLUX.1-Turbo-Alpha.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/z_image_turbo/resolve/main/split_files/vae/ae.safetensors" "models\vae\ae.sft"
)

set /p ODP="Karta 3D model - TRELLIS.2, cca 8,3 GB. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/TRELLIS.2/resolve/main/diffusion_models/trellis_2_int8_convrot.safetensors" "models\diffusion_models\trellis_2_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/TRELLIS.2/resolve/main/vae/trellis_2_shape_vae_bf16.safetensors" "models\vae\trellis_2_shape_vae_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/TRELLIS.2/resolve/main/vae/trellis_2_texture_vae_bf16.safetensors" "models\vae\trellis_2_texture_vae_bf16.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/TRELLIS.2/resolve/main/clip_vision/dino_v3_vit_l.safetensors" "models\clip_vision\dino_v3_vit_l.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/BiRefNet/resolve/main/background_removal/birefnet.safetensors" "models\background_removal\birefnet.safetensors"
  echo   Pozn.: uzly TRELLIS.2 jsou primo v jadru ComfyUI od verze 0.34.
)

set /p ODP="Karta 3D model - druhy motor Pixal3D, cca 7,5 GB navic. Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Comfy-Org/Pixal3D/resolve/main/diffusion_models/pixal3d_int8_convrot.safetensors" "models\diffusion_models\pixal3d_int8_convrot.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/Pixal3D/resolve/main/clip_vision/dino_v3_L_naf_fp32.safetensors" "models\clip_vision\dino_v3_L_naf_fp32.safetensors"
  call :stahni "https://huggingface.co/Comfy-Org/MoGe/resolve/main/geometry_estimation/moge_2_vitl_normal_fp16.safetensors" "models\geometry_estimation\moge_2_vitl_normal_fp16.safetensors"
  echo   Pozn.: Pixal3D jede na stejnych VAE jako TRELLIS.2 - stahni i je.
)

echo.
echo Tlacitka "Vylepsit (MiniMax)" a "Vylepsit (odvazane)" - jazykovy model do models\LLM, cca 7 GB.
echo   Bez nej karty jedou normalne, jen tlacitko ohlasi chybejici model.
set /p ODP="Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF/resolve/main/Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf" "models\LLM\Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf"
  call :stahni "https://huggingface.co/noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF/resolve/main/mmproj-F16.gguf" "models\LLM\Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf"
  call :stahni "https://huggingface.co/pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF/resolve/main/MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf" "models\LLM\MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf"
  rem Psaci prirucky MiniMaxu - bez nich Vylepsit s referencemi selze.
  call :stahni "https://huggingface.co/MiniMaxAI/MiniMax-H3/resolve/main/docs/VIDEO_PROMPT_WRITING_GUIDE_base_en.md" "user\minimax_h3_rewriter\guides\VIDEO_PROMPT_WRITING_GUIDE_base_en.md"
  call :stahni "https://huggingface.co/MiniMaxAI/MiniMax-H3/resolve/main/docs/VIDEO_PROMPT_WRITING_GUIDE_ref_en.md" "user\minimax_h3_rewriter\guides\VIDEO_PROMPT_WRITING_GUIDE_ref_en.md"
)

echo.
echo Film ze storyboardu - cteni listu (SbReader) a psani promptu (SbWriter), cca 14,6 GB.
echo   Bez SbReaderu karta storyboard neprecte, bez SbWriteru pise prompty obecny model.
set /p ODP="Stahnout? [a/n] "
if /i "!ODP!"=="a" (
  call :stahni "https://huggingface.co/Promptlab37/PocketComfy-storyboard-models/resolve/main/sbreader/SbReader-v1-Q6_K.gguf" "models\LLM\sbreader\SbReader-v1-Q6_K.gguf"
  call :stahni "https://huggingface.co/Promptlab37/PocketComfy-storyboard-models/resolve/main/sbreader/mmproj-SbReader-v1.gguf" "models\LLM\sbreader\mmproj-SbReader-v1.gguf"
  call :stahni "https://huggingface.co/Promptlab37/PocketComfy-storyboard-models/resolve/main/sbwriter/SbWriter-v6-Q6_K.gguf" "models\LLM\sbwriter\SbWriter-v6-Q6_K.gguf"
)

echo.
echo Karta Zvetsit fotku: SeedVR2 si sve modely stahne SAM pri prvnim pouziti.
echo Metoda DLSS 5 chce jeste jeden krok - spust jednou tenhle prikaz,
echo kde PYTHON je python tveho ComfyUI:
echo   PYTHON custom_nodes\ComfyUI-DLSS5-Enhancer\install_runtime.py
echo   Stahne si runtime treti strany, cca 470 MB, a zepta se na licenci.
echo.
echo.
echo HOTOVO. Ted RESTARTUJ ComfyUI a v aplikaci spust:
echo   Nastaveni ^-^> Co serveru chybi ^-^> Zkontrolovat server
echo.
pause
exit /b 0

:klon
set URL=%~1
for %%A in (%URL%) do set NAZEV=%%~nxA
if exist "custom_nodes\!NAZEV!" (
  echo   [ok] !NAZEV! uz je nainstalovany
) else (
  echo   Klonuji !NAZEV! ...
  git clone --depth 1 %URL% "custom_nodes\!NAZEV!"
)
exit /b 0

:stahni
set CIL=%~2
if exist "!CIL!" (
  echo   [ok] uz existuje: !CIL!
  exit /b 0
)
for %%D in ("!CIL!") do if not exist "%%~dpD" mkdir "%%~dpD"
echo   Stahuji !CIL! ...
if defined HF_TOKEN (
  curl.exe -fL --retry 5 --retry-delay 10 -H "Authorization: Bearer %HF_TOKEN%" -o "!CIL!.part" %1
) else (
  curl.exe -fL --retry 5 --retry-delay 10 -o "!CIL!.part" %1
)
if errorlevel 1 (
  echo   [CHYBA] stazeni selhalo: !CIL!
  del "!CIL!.part" 2>nul
  exit /b 1
)
move /y "!CIL!.part" "!CIL!" >nul
exit /b 0
