import argparse, datetime, json, os, re, sys, urllib.parse, urllib.request
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
PC = Path(__file__).resolve().parent.parent
KOREN = PC.parent
COMFY_SRC = KOREN / "core" / "src" / "main" / "kotlin" / "cz" / "promptlab" / "h3video" / "comfy"
HF = "https://huggingface.co"

LICENCE = {
    "minimax-h3": {"nazev": "MiniMax H3 Community License", "souhlas": True, "mimo_uzemi": ["EU", "UK", "KR", "US"],
                   "odkaz": f"{HF}/MiniMaxAI/MiniMax-H3/blob/main/LICENSE"},
    "qwen-research": {"nazev": "Qwen Research License (jen nekomerční výzkum)", "souhlas": True,
                      "odkaz": "https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE"},
    "flux-klein": {"nazev": "FLUX Klein (BFL, licenci je potřeba odklepnout na Hugging Face)", "souhlas": True,
                   "odkaz": f"{HF}/black-forest-labs/flux-3-image-klein-comfy"},
    "higgs-v3": {"nazev": "Boson Higgs TTS 3 — Research and Non-Commercial License", "souhlas": True,
                 "odkaz": f"{HF}/bosonai/higgs-tts-3-4b/blob/main/LICENSE"},
    "cc-by-nc": {"nazev": "CC BY-NC 4.0 (jen nekomerčně)", "souhlas": True},
    "ace-music": {"nazev": "ACE Music v1 Flash Community License", "souhlas": True,
                  "odkaz": f"{HF}/ACE-Music/ACE-Music-V1-Flash/blob/main/LICENSE"},
    "apache-2.0": {"nazev": "Apache 2.0", "souhlas": False},
    "mit": {"nazev": "MIT", "souhlas": False},
    "neuvedeno": {"nazev": "Viz stránka modelu", "souhlas": False},
}
LICENCE_PODLE_REPA = [
    ("Comfy-Org/MiniMax-H3", "minimax-h3"), ("lightx2v/Minimax-h3", "minimax-h3"), ("drbaph/MiniMax-H3", "minimax-h3"),
    ("Kijai/MiniMax-H3", "minimax-h3"), ("drozbay/MiniMax-H3", "minimax-h3"), ("fal/MiniMax-H3", "minimax-h3"),
    ("Jacob121294/h3", "minimax-h3"), ("akatz-ai/MiniMax-H3", "minimax-h3"), ("WarmBloodAban/", "minimax-h3"),
    ("QrusherZA/10Eros", "minimax-h3"), ("Jackxuanxuan/MiniMax-H3", "minimax-h3"), ("Rkss/Open-H3", "minimax-h3"),
    ("LBH-123-AI/", "minimax-h3"),
    ("Comfy-Org/Qwen-Image-2.1", "qwen-research"), ("madebyollin/texture-fix-vae-for-qwen-image-2.1", "qwen-research"),
    ("black-forest-labs/", "flux-klein"), ("Mothersuperior/", "cc-by-nc"),
    ("Comfy-Org/SenseNova", "apache-2.0"), ("hmdlsk/Kandinsky", "mit"),
    ("noctrex/Huihui", "apache-2.0"), ("unsloth/Qwen3.8", "apache-2.0"), ("Comfy-Org/ACE-Music-V1-Flash", "ace-music"),
]

def hf(repo, cesta, slozka, popis=""):
    return {"slozka": slozka, "popis": popis, "zdroje": [{"typ": "hf", "repo": repo, "cesta": cesta}]}

H3 = "Comfy-Org/MiniMax-H3"
DOPLNEK = {
    "minimax_h3_fl2va_pruned_int8_convrot.safetensors": hf(H3, "diffusion_models/minimax_h3_fl2va_pruned_int8_convrot.safetensors", "diffusion_models", "video karty"),
    "minimax_h3_ref2va_pruned_int8_convrot.safetensors": hf(H3, "diffusion_models/minimax_h3_ref2va_pruned_int8_convrot.safetensors", "diffusion_models", "video karty s referencemi a Dialogy"),
    "minimax_h3_video_vae_fp16.safetensors": hf(H3, "vae/minimax_h3_video_vae_fp16.safetensors", "vae", "video karty"),
    "minimax_h3_audio_vae_fp32.safetensors": hf(H3, "vae/minimax_h3_audio_vae_fp32.safetensors", "vae", "video karty"),
    "open_h3_regenerate_2k_comfyui_bf16_v1.safetensors": hf("Rkss/Open-H3-Regenerate-2K-lora", "minimax_h3_open_regenerate_2k_rank576_comfyui_bf16.safetensors", "loras/h3", "Dokončení filmu — Regenerovat 2K"),
    "Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf": hf("noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF", "Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf", "LLM", "✨ Vylepšit, překlad, návrh záběrů"),
    "Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf": hf("noctrex/Huihui-Qwen3-VL-8B-Instruct-abliterated-GGUF", "mmproj-F16.gguf", "LLM", "✨ Vylepšit — vidění fotek"),
    "MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf": hf("pytraveler/MiniMax-H3-Prompt-Rewriter-LoRA-8B-GGUF", "MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf", "LLM", "✨ Vylepšit u videa — adaptér"),
    "gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf": hf("llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF", "gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf", "LLM/gemma-4-26B-heretic", "Chat a překlad zadání u videa"),
    "gemma-4-26B-A4B-it-mmproj-BF16.gguf": hf("llmfan46/gemma-4-26B-A4B-it-ultra-uncensored-heretic-GGUF", "gemma-4-26B-A4B-it-mmproj-BF16.gguf", "LLM/gemma-4-26B-heretic", "Chat — vidění fotek"),
    "SbReader-v1-Q6_K.gguf": hf("Promptlab37/PocketComfy-storyboard-models", "sbreader/SbReader-v1-Q6_K.gguf", "LLM/sbreader", "Film ze storyboardu — čtení listu"),
    "mmproj-SbReader-v1.gguf": hf("Promptlab37/PocketComfy-storyboard-models", "sbreader/mmproj-SbReader-v1.gguf", "LLM/sbreader", "Film ze storyboardu — čtení listu"),
    "SbWriter-v6-Q6_K.gguf": hf("Promptlab37/PocketComfy-storyboard-models", "sbwriter/SbWriter-v6-Q6_K.gguf", "LLM/sbwriter", "Film ze storyboardu — prompty záběrů"),
    "qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors": hf("black-forest-labs/flux-3-image-klein-comfy", "text_encoders/qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors", "text_encoders", "✨ Vylepšit u FLUX 3"),
}
DOPLNEK["PromptLab_H3Image_Storyboard_v1.safetensors"] = dict(
    hf("Promptlab37/PocketComfy-storyboard-models", "h3image_storyboard/PromptLab_H3Image_Storyboard_v1.safetensors", "loras/h3image", "Film — storyboard nakreslený na počítači (experimentální)"),
    navic={"licence": "minimax-h3"})
QWEN38 = "unsloth/Qwen3.8-27B-GGUF"
DOPLNEK["Qwen3.8-27B-UD-Q4_K_XL.gguf"] = hf(QWEN38, "Qwen3.8-27B-UD-Q4_K_XL.gguf", "pisatel", "Film — čtení scénáře a storyboardu, záběry a prompty")
DOPLNEK["Qwen3.8-27B-mmproj-F16.gguf"] = dict(hf(QWEN38, "mmproj-F16.gguf", "pisatel", "Film — vidění storyboardu"), navic={"jinak": "mmproj-F16.gguf"})
LLAMA_GH = "https://github.com/ggml-org/llama.cpp/releases/download/b11700/"
for _jm, _popis, _lic, _vel, _sha in (
        ("llama-b11700-bin-win-cuda-12.4-x64.zip", "Program llama.cpp, který místní model spouští", "mit", 266814439,
         "119f65b8000dfb37ee7daa578ad68bd47f41fbf4e3984fd0e50576d17a7b4920"),
        ("cudart-llama-bin-win-cuda-12.4-x64.zip", "Knihovny CUDA pro llama.cpp", "neuvedeno", 391443627,
         "8c79a9b226de4b3cacfd1f83d24f962d0773be79f1e7b75c6af4ded7e32ae1d6")):
    DOPLNEK[_jm] = {"slozka": "pisatel/llama.cpp", "popis": _popis, "zdroje": [{"typ": "url", "url": LLAMA_GH + _jm}],
                    "navic": {"program": "llama", "velikost": _vel, "sha256": _sha, "licence": _lic}}
LLAMA = ["+llama-b11700-bin-win-cuda-12.4-x64.zip", "+cudart-llama-bin-win-cuda-12.4-x64.zip"]
PREPIS_ZDROJE = {}
VYNECHAT = {"qwen_image_2.1_vae_bf16.safetensors", "seedvr2_ema_7b-Q4_K_M.gguf", "ema_vae_fp16.safetensors",
            "Sakura-TextEncoder-Qwen3VL-4B-Uncensored-bf16.safetensors"}

SLUZBY = {
    "higgs": {"nazev": "Hlasy — Higgs Audio (Dialogy, Film ze storyboardu)", "velikost": 9_320_000_000, "licence": "higgs-v3",
              "cil": "higgs/models/higgs-audio-v3-tts-4b", "zdroje": [{"typ": "hf", "repo": "bosonai/higgs-tts-3-4b", "cesta": "*"}]},
    "whisper": {"nazev": "Whisper large-v3 (titulky, kontrola řeči)", "velikost": 3_100_000_000, "licence": "apache-2.0",
                "cil": "higgs/models/whisper", "zdroje": [{"typ": "hf", "repo": "Systran/faster-whisper-large-v3", "cesta": "*"}]},
    "seedvc": {"nazev": "Změnit hlas — Seed-VC", "velikost": 1_400_000_000, "licence": "neuvedeno",
               "cil": "models/TTS/Seed-VC", "zdroje": [{"typ": "hf", "repo": "Plachta/Seed-VC", "cesta": "*"}]},
}

Q21 = ["+qwen_image_2.1_int8_convrot.safetensors", "+qwen3vl_8b_int8_convrot.safetensors",
       "+texture_fix_vae_for_qwen_image_2.1_bf16.safetensors", "?TAEQwenImage21_AcademiaSD.safetensors"]
H3Z = ["+minimax_h3_fl2va_pruned_int8_convrot.safetensors", "+minimax_h3_video_vae_fp16.safetensors",
       "+minimax_h3_audio_vae_fp32.safetensors", "+qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors", "?taeh3.safetensors"]
REF = ["+minimax_h3_ref2va_pruned_int8_convrot.safetensors"]
LLM = ["?Huihui-Qwen3-VL-8B-Instruct-abliterated-Q4_K_M.gguf", "?Huihui-Qwen3-VL-8B-Instruct-abliterated-mmproj-F16.gguf"]
LLM_VIDEO = LLM + ["?MiniMax-H3-Prompt-Rewriter-LoRA-8B-F16.gguf", "?gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf"]
H3IMG = ["?minimax_h3_image_pruned_int8_convrot.safetensors", "?minimax_h3_image_vae_fp16.safetensors",
         "?qwen3vl_32b_minimax_h3_int8_convrot.safetensors"]
F3 = ["?flux3_image_klein_sd_int8_convrot.safetensors", "?qwen3vl_4b_int8_convrot.safetensors", "?flux3-vae.safetensors",
      "?qwen3.5_9b_flux3_prompt_upsampler_int8_convrot.safetensors", "?flux2-vae.safetensors"]
SENSE = ["?sensenova_u1.6_8b_mot_int8_convrot.safetensors", "?sensenova_u1.6_8b_mot_8step_lora_bf16.safetensors"]
FILL = ["?flux1-Fill-Dev_FP8.safetensors", "?clip_l.safetensors", "?t5xxl_fp16.safetensors", "?ae.sft"]
TURBO = ["?minimax_h3_fl2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors", "?minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors",
         "?minimax_h3_fl2v_turbo_4step_v1.2_768p_comfyui_bf16.safetensors", "?minimax_h3_fl2v_turbo_4step_v1.0_768p_comfyui_bf16.safetensors",
         "?minimax_h3_fl2v_turbo_8step_v1.0_comfyui_bf16.safetensors"]
H3VOLBY = ["?h3-realism-people-t2v-i2v-r2v.safetensors", "?Restore_Enhance_Improve_rank16_v1_H3-lora.safetensors",
           "?minimax_h3_turbo_v4_step600_ema_pruned_comfyui.safetensors", "?minimax_h3_turbo_v4_step600_pruned_comfyui.safetensors"]
FILM = H3Z + REF + ["+minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors", "?Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors",
                    "?TaoMate-H3-3step-ComfyUI.safetensors", "?open_h3_regenerate_2k_comfyui_bf16_v1.safetensors",
                    "?yue2_3b_int8_convrot.safetensors", "?ar_lora_inst_v3abc_comfyui.safetensors"] + H3VOLBY + TURBO + LLM_VIDEO
WAN = ["+Wan2_1_VAE_bf16.safetensors", "+clip_vision_h.safetensors"]
DANCER = ["+wan2.2_dancer_14b_global_fp8_scaled.safetensors", "+wan2.2_dancer_14b_local_fp8_scaled.safetensors",
          "+umt5_xxl_fp16.safetensors", "?lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors"] + WAN
ANIMATE = ["+wan_animate_2_int8_convrot.safetensors", "+umt5_xxl_fp8_e4m3fn_scaled.safetensors",
           "?lightx2v_I2V_14B_480p_cfg_step_distill_rank64_bf16.safetensors"] + WAN

def volitelne(seznam):
    return ["?" + s[1:] for s in seznam]

KARTY = {
    "projekt": dict(nazev="Projekt", soubory=[]),
    "allinone": dict(nazev="All in One", soubory=H3Z + REF + TURBO + ["?minimax_h3_fl2va_fasth3_preview_v0.2_lora_pruned_rank128_fp16.safetensors",
                                                                       "?sam3.1_multiplex_fp16.safetensors"] + LLM_VIDEO),
    "talk": dict(nazev="Dialogy", vychozi=True, soubory=H3Z + REF + ["?minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors"] + LLM_VIDEO,
                 sluzby=["higgs"]),
    "long": dict(nazev="Dlouhé video", soubory=H3Z + ["?minimax_h3_latent_upscaler_3d_fp16.safetensors"] + LLM_VIDEO),
    "threestep": dict(nazev="Rychlé video", soubory=["+minimax_h3_fl2va_pruned_int8_convrot.safetensors", "+minimax_h3_video_vae_fp16.safetensors",
                                                     "+minimax_h3_audio_vae_fp32.safetensors", "+qwen3vl_32b_minimax_h3_int8_convrot.safetensors",
                                                     "+TaoMate-H3-3step-ComfyUI.safetensors", "+minimax_h3_latent_upscaler_3d_fp16.safetensors"] + LLM_VIDEO),
    "image": dict(nazev="Obrázek", vychozi=True, soubory=Q21 + ["?elusarcas-qwen2-1-detailer-v1.safetensors",
                  "?qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors"] + H3IMG + F3 + SENSE + LLM),
    "h3image": dict(nazev="H3 Image", skryta=True, soubory=["+minimax_h3_image_pruned_int8_convrot.safetensors", "+minimax_h3_image_vae_fp16.safetensors",
                                                           "+qwen3vl_32b_minimax_h3_int8_convrot.safetensors"]),
    "sblist": dict(nazev="Storyboard", soubory=Q21 + H3IMG + LLM),
    "edit": dict(nazev="Úprava obrázku", vychozi=True, soubory=Q21 + ["?elusarcas-qwen2-1-detailer-v1.safetensors",
                 "?qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors"] + H3IMG + F3 + SENSE + LLM),
    "angle": dict(nazev="Úhel kamery", soubory=["+qwen_image_edit_2511_fp8_e4m3fn.safetensors", "+qwen-image-edit-2511-multiple-angles-lora.safetensors",
                                                "+qwen_2.5_vl_7b_fp8_scaled.safetensors", "+qwen_image_vae.safetensors",
                                                "?Qwen-Image-Edit-2511-Lightning-8steps-V1.0-fp32.safetensors"]),
    "restore": dict(nazev="Oprava fotky", soubory=Q21 + ["+elusarcas-qwen2-1-detailer-v1.safetensors"]),
    "faceswap": dict(nazev="Výměna tváře", soubory=Q21 + ["+bfs_head_v1.1_qwen_2.1.safetensors", "?p_qwen_image_2.1_8step_v0.1.safetensors",
                     "?bfs_body_swap_v1.0_qwen_2.1.safetensors"] + FILL + ["?comfyui_portrait_lora64.safetensors", "?FLUX.1-Turbo-Alpha.safetensors"]),
    "inpaint": dict(nazev="Domalovat", soubory=Q21 + ["+qwen-image-2.1-outpaint-v2.safetensors", "?Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors"]
                    + FILL),
    "model3d": dict(nazev="3D model", soubory=["+trellis_2_int8_convrot.safetensors", "+trellis_2_shape_vae_bf16.safetensors",
                                               "+trellis_2_texture_vae_bf16.safetensors", "+dino_v3_vit_l.safetensors", "+birefnet.safetensors",
                                               "?pixal3d_int8_convrot.safetensors", "?pixal3d_multiview_int8_convrot.safetensors",
                                               "?dino_v3_L_naf_fp32.safetensors", "?moge_2_vitl_normal_fp16.safetensors"]),
    "upscale": dict(nazev="Zvětšit fotku", soubory=["?kandinsky_imagesr_2.0.safetensors", "?ae.safetensors", "?qwen3vl_4b_fp8_scaled.safetensors",
                                                     "?depth_anything_3_mono_large.safetensors"] + volitelne(Q21)),
    "music": dict(nazev="Hudba", soubory=["+yue2_3b_int8_convrot.safetensors", "?sheetsage2_bf16.safetensors",
                                          "?ace_music_v1_flash_int8_convrot.safetensors"]),
    "dance": dict(nazev="Dance", skryta=True, soubory=DANCER),
    "animate": dict(nazev="Wan Animate", skryta=True, soubory=ANIMATE),
    "longmm": dict(nazev="Long MiniMax", soubory=H3Z + REF + ["+minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors",
                   "?10Eros_Max_h3_fl2va_pruned_int8_convrot.safetensors", "?10Eros_Max_H3_test2_pruned_r128.safetensors",
                   "?10Eros_Max_h3_TURBO-hybrid_beta5_int8.safetensors", "?Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors",
                   "?minimax_h3_fastvideo_vsa_datafree_1300step_4step_int8_convrot.safetensors", "?TaoMate-H3-3step-ComfyUI.safetensors",
                   "?minimax_h3_latent_upscaler_3d_fp16.safetensors"] + H3VOLBY + TURBO + LLM_VIDEO),
    "sbfilm": dict(nazev="Film ze storyboardu", vychozi=True, soubory=FILM + ["+SbReader-v1-Q6_K.gguf", "+mmproj-SbReader-v1.gguf",
                   "?SbWriter-v6-Q6_K.gguf"], sluzby=["higgs"]),
    "scenar": dict(nazev="Obrázkový scénář", soubory=FILM, sluzby=["higgs"]),
    "previs": dict(nazev="Režie scény", soubory=H3Z + ["+minimax_h3_video_vae_int8_convrot.safetensors",
                   "+minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors", "+qwen3vl_32b_minimax_h3_int8_convrot.safetensors"] + LLM_VIDEO),
    "pohyb": dict(nazev="Pohyb postavy", soubory=DANCER + volitelne(ANIMATE)),
    "uprava_videa": dict(nazev="Upravit video", soubory=H3Z + ["+sam3.1_multiplex_fp16.safetensors",
                         "+film_net_fp16.safetensors", "?wan2.1_14B_SCAIL_2_int8_convrot.safetensors", "?wan2.1_SCAIL_2_DPO_lora_bf16.safetensors",
                         "?h3_character_swap_pro4500_1000.safetensors", "?minimax_h3_ref2va_pruned_int8_convrot.safetensors",
                         "?minimax_h3_fun_controlnet_union_pruned_int8_convrot.safetensors", "?sdpose_wholebody_fp16.safetensors",
                         "?rt_detr_v4-x-hgnet_fp16.safetensors", "?minimax_h3_video_vae_int8_convrot.safetensors",
                         "?qwen3vl_32b_minimax_h3_int8_convrot.safetensors", "?wan2.2_bernini_r_high_noise_int8_convrot.safetensors",
                         "?wan2.2_bernini_r_low_noise_int8_convrot.safetensors", "?lightx2v_T2V_14B_cfg_step_distill_v2_lora_rank64_bf16.safetensors",
                         "?umt5_xxl_fp8_e4m3fn_scaled.safetensors", "?Wan2_1_VAE_bf16.safetensors"] + LLM_VIDEO, sluzby=["seedvc"]),
    "vylepseni_videa": dict(nazev="Vylepšit video", soubory=["+film_net_fp16.safetensors", "?transformer_int8_convrot.safetensors",
                            "?prompt.safetensors", "?flashdecoder.safetensors"]),
    "chat": dict(nazev="Chat", soubory=["+gemma-4-26B-A4B-it-ultra-uncensored-heretic-Q4_K_M.gguf", "?gemma-4-26B-A4B-it-mmproj-BF16.gguf"] + LLAMA),
    "pisatel": dict(nazev="Pisatel filmu", soubory=["+Qwen3.8-27B-UD-Q4_K_XL.gguf", "+Qwen3.8-27B-mmproj-F16.gguf"] + LLAMA),
    "sbmistne": dict(nazev="Storyboard na počítači (experimentální)", soubory=["+PromptLab_H3Image_Storyboard_v1.safetensors"]
                     + ["+" + s[1:] for s in H3IMG] + ["?" + s[1:] for s in ["+Qwen3.8-27B-UD-Q4_K_XL.gguf", "+Qwen3.8-27B-mmproj-F16.gguf"] + LLAMA]
                     + ["?" + s[1:] for s in Q21]),
}


def konstanty_builderu():
    k = {}
    for f in COMFY_SRC.glob("*.kt"):
        obj = None
        for r in f.read_text(encoding="utf-8").splitlines():
            m = re.match(r"\s*(?:internal |private )?object (\w+)", r)
            if m:
                obj = m.group(1)
            m = re.match(r'\s*(?:internal |private )?const val (\w+)\s*=\s*"([^"]+)"', r)
            if m and obj:
                k[f"{obj}.{m.group(1)}"] = m.group(2)
    return k


def katalog():
    text = (COMFY_SRC / "Katalog.kt").read_text(encoding="utf-8")
    text = re.sub(r"//[^\n]*", "", text)
    unet = "diffusion_models"
    const = konstanty_builderu()
    soubory = text[text.index("private val SOUBORY"):]
    vzor = re.compile(r'(?:"([^"]+)"|(\w+\.\w+))\s+to\s+Soubor\(\s*(UNET|"[^"]*")\s*,\s*((?:"(?:[^"\\]|\\.)*"\s*\+?\s*)+)(?:,\s*"([^"]*)"\s*)?,?\s*\)', re.S)
    vysl = {}
    for m in vzor.finditer(soubory):
        jmeno = m.group(1) or const.get(m.group(2))
        if not jmeno:
            raise SystemExit(f"Katalog: neznám konstantu {m.group(2)}")
        slozka = unet if m.group(3) == "UNET" else m.group(3).strip('"').replace("models/", "", 1)
        popis = "".join(re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(4)))
        url = (m.group(5) or "").replace("$HF", HF)
        vysl[jmeno] = {"slozka": slozka, "popis": popis, "url": url}
    return vysl


def hf_z_url(url):
    m = re.match(r"https://huggingface\.co/([^/]+/[^/]+)/resolve/([^/]+)/(.+)$", url)
    return (m.group(1), urllib.parse.unquote(m.group(3))) if m else None


def licence_podle_repa(repo):
    for klic, lic in LICENCE_PODLE_REPA:
        if repo.startswith(klic) or klic in repo:
            return lic
    return "neuvedeno"


def token():
    t = os.environ.get("HF_TOKEN", "").strip()
    return t


_repa = {}
def repo_info(repo):
    if repo not in _repa:
        t = token()
        req = urllib.request.Request(f"{HF}/api/models/{repo}?blobs=true", headers={"Authorization": "Bearer " + t} if t else {})
        try:
            d = json.loads(urllib.request.urlopen(req, timeout=60).read())
            _repa[repo] = {"sha": d.get("sha"), "gated": d.get("gated"), "soubory": {s["rfilename"]: s for s in d.get("siblings", [])}}
        except Exception as e:
            print(f"  ! HF {repo}: {type(e).__name__} {getattr(e, 'code', '')}")
            _repa[repo] = None
    return _repa[repo]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--bez-site", action="store_true")
    a = ap.parse_args()

    kat = katalog()
    modely = {}
    for jm, k in kat.items():
        if jm in VYNECHAT:
            continue
        zdroj = PREPIS_ZDROJE.get(jm)
        if not zdroj and k["url"]:
            h = hf_z_url(k["url"])
            if h:
                zdroj = {"typ": "hf", "repo": h[0], "cesta": h[1]}
        if not zdroj and jm not in DOPLNEK:
            continue
        if zdroj:
            modely[jm] = {"soubor": jm, "slozka": k["slozka"], "popis": k["popis"], "zdroje": [zdroj],
                          "licence": licence_podle_repa(zdroj["repo"]), "soukromy": False}
    for jm, d in DOPLNEK.items():
        popis = d["popis"] or (kat.get(jm) or {}).get("popis", "")
        slozka = d["slozka"]
        modely[jm] = {"soubor": jm, "slozka": slozka, "popis": popis, "zdroje": d["zdroje"],
                      "licence": licence_podle_repa(d["zdroje"][0].get("repo", "")), "soukromy": False, **d.get("navic", {})}

    chyby = 0
    karty = {}
    for kid, k in KARTY.items():
        seznam, videno = [], set()
        for s in k["soubory"]:
            nutny, jm = s[0] == "+", s[1:]
            if jm in videno:
                continue
            videno.add(jm)
            if jm not in modely:
                print(f"  ! karta {kid}: v manifestu chybí {jm}")
                chyby += 1
                continue
            modely[jm].setdefault("karty", {})[kid] = "nutny" if nutny else "volitelny"
            seznam.append({"soubor": jm, "nutny": nutny})
        karty[kid] = {"nazev": k["nazev"], "vychozi": k.get("vychozi", False), "skryta": k.get("skryta", False),
                      "soubory": seznam, "sluzby": k.get("sluzby", [])}
    for jm in [j for j, m in modely.items() if not m.get("karty")]:
        print(f"  - bez karty (vynecháno): {jm}")
        del modely[jm]

    if not a.bez_site:
        for jm, m in modely.items():
            z = m["zdroje"][0]
            if z["typ"] != "hf":
                continue
            info = repo_info(z["repo"])
            if not info:
                chyby += 1
                continue
            s = info["soubory"].get(z["cesta"])
            if not s:
                print(f"  ! {jm}: v repu {z['repo']} není {z['cesta']}")
                chyby += 1
                continue
            z["rev"] = info["sha"]
            z["gated"] = bool(info["gated"])
            if s.get("size"):
                m["velikost"] = s["size"]
            if (s.get("lfs") or {}).get("sha256"):
                m["sha256"] = s["lfs"]["sha256"]

    vystup = {"verze": 2, "vytvoreno": datetime.date.today().isoformat(), "licence": LICENCE, "karty": karty,
              "modely": dict(sorted(modely.items())), "sluzby": SLUZBY}
    if chyby and not a.bez_site:
        print(f"\nCHYB {chyby} — manifest NEZAPSÁN")
        sys.exit(1)
    cil = PC / "manifest" / "modely.json"
    with open(cil, "w", encoding="utf-8", newline="\n") as f:
        json.dump(vystup, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(f"\nZapsáno {cil}: {len(modely)} souborů, {len(karty)} karet")
    print(f"\n{'karta':22s} {'nutné':>9s} {'s volbami':>10s}  souborů")
    for kid, k in karty.items():
        n = sum(modely[s["soubor"]].get("velikost", 0) for s in k["soubory"] if s["nutny"])
        v = sum(modely[s["soubor"]].get("velikost", 0) for s in k["soubory"])
        sl = sum(SLUZBY[s]["velikost"] for s in k["sluzby"])
        print(f"{k['nazev']:22s} {(n + sl) / 1e9:7.1f} GB {(v + sl) / 1e9:7.1f} GB  {len(k['soubory'])}{'  (skrytá)' if k['skryta'] else ''}")


if __name__ == "__main__":
    main()
