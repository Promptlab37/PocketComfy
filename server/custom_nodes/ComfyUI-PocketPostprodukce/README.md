# ComfyUI-PocketPostprodukce

Uzly pro dokončení filmu z karty **Film ze storyboardu** v aplikaci PocketComfy. Výsledek je vždy nová verze
vedle vstupu, vstup se nemění; po každém kroku běží automatické kontroly a když selžou, verze nevznikne.

| Uzel | Co dělá | Výstup |
|---|---|---|
| `PocketAkcniStrih_v1` | přiblížení na mluvčího, střih při změně mluvčího, náraz na pointě | `<název>_akce_NNNNN_.mp4` |
| `PocketTitulky_v1` | titulky v jednom ze 7 stylů, vrstva z Blenderu + ffmpeg | `<název>_titulky-<styl>_NNNNN_.mp4` |
| `PocketRuchy_v1` | podklad zvuků prostředí pod dialog (Stable Audio Open 1.0) | `<název>_ruchy_NNNNN_.mp4` |

## Instalace

1. Zkopíruj složku `ComfyUI-PocketPostprodukce` do `ComfyUI/custom_nodes/`.
2. `pip install -r requirements.txt` v Pythonu, kterým běží ComfyUI (faster-whisper, fonttools).
3. Restartuj ComfyUI. Ověření: `GET /object_info/PocketTitulky_v1`.

Dál je potřeba `ffmpeg` a `ffprobe` v PATH. Titulky potřebují **Blender 5.x**: hledá se ve
`C:\Program Files\Blender Foundation`, jinde nastav proměnnou `POCKET_BLENDER` na `blender.exe`. Když Blender
chybí, uzel si při prvním použití stáhne oficiální přenosný Blender 5.2.1 z download.blender.org (ověřený SHA-256).

Uzel `PocketRuchy_v1` potřebuje v ComfyUI model `checkpoints/stable-audio-open-1.0.safetensors` a
`text_encoders/t5-base.safetensors` (Stability AI Community License, na Hugging Face je potřeba souhlas).

## Licence

Kód: MIT (viz `server/custom_nodes/LICENSE` repozitáře PocketComfy). Písma Montserrat, Inter, Inter Tight, Anton
a Bangers: SIL Open Font License 1.1 (`fonts/OFL_*.txt`). `modely/face_detection_yunet_2023mar.onnx`: OpenCV Zoo
YuNet, MIT. Blender a ffmpeg se volají jako samostatné programy, nejsou součástí balíku.
