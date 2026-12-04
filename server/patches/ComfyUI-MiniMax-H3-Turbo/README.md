# Oprava ComfyUI-MiniMax-H3-Turbo (Larryvrh, Apache-2.0, commit 4274783)

```
python patch_turbo_lora.py "<ComfyUI>/custom_nodes/ComfyUI-MiniMax-H3-Turbo/__init__.py"
```

Pak restartuj ComfyUI. Po aktualizaci balíku přes Manager spusť skript znovu (podruhé nic nezmění).

**Co opravuje:** uzel `MiniMaxH3TurboLoRA` (karty Long MiniMax a Film ze storyboardu) bez opravy tiše nepoužije
LoRA s klíči `diffusion_model.` (Turbo 8step v1.0, Realističtější podání), ve formátu kohya `lora_unet_`
(Detaily), LoKr a LoHa a LoRA s klíči `diff` (Eros Max). V logu ComfyUI je pak „0 bypass adapters“ a video
vznikne bez LoRA. Oprava je změna souboru podle licence Apache-2.0, čl. 4(b).
