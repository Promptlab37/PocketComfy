# ComfyUI-H3-TesseractOCR (volitelné)

Uzel `H3TesseractOCR_v1` doslova přečte české popisky storyboardu (karta **Film ze storyboardu**) jako druhý,
nezávislý zdroj vedle čtecího modelu. Bez něj appka OCR přeskočí a čte jen modelem.

## Instalace

1. Nainstaluj Tesseract OCR (Windows: instalátor UB Mannheim do `C:\Program Files\Tesseract-OCR`, jinde ho dej do PATH,
   nebo nastav proměnnou `H3_TESSERACT_EXE` na cestu k `tesseract.exe`).
2. Stáhni češtinu `ces.traineddata` z [tesseract-ocr/tessdata_best](https://github.com/tesseract-ocr/tessdata_best)
   do složky `tessdata` Tesseractu, nebo do vlastní složky a nastav na ni proměnnou `H3_TESSDATA`.
3. Zkopíruj složku `ComfyUI-H3-TesseractOCR` do `ComfyUI/custom_nodes/` a restartuj ComfyUI. Přes pip se nic neinstaluje.

Licence: MIT (viz `server/custom_nodes/LICENSE` repozitáře PocketComfy). Tesseract (Apache-2.0) se volá jako
samostatný program, není součástí balíku.
