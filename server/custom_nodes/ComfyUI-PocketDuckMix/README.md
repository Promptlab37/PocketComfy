# ComfyUI-PocketDuckMix

Jeden uzel: **`DialogueDuckMix_v1`** – smíchá dialogy filmu s podkresovou hudbou
a hudbu pod každou replikou automaticky ztiší (auto-ducking). Používá ho
H3Video, Storyboard → „Přidat hudbu“ (od 5.73).

## Vstupy / výstupy

| | Typ | Výchozí | Popis |
|---|---|---|---|
| `dialog` | AUDIO | | čistá stopa dialogů (zvuk filmu) |
| `hudba` | AUDIO | | hudba; převzorkuje se a ořízne / doplní na délku dialogu |
| `hudba_pod_reci_db` | INT 14–26 | 20 | o kolik dB je hudba pod řečí v každé replice |
| `fade_in_s`, `fade_out_s` | FLOAT (volitelné) | 0,5 / 2,0 | náběh a dojezd hudby |
| `cil_lufs`, `true_peak_db` | FLOAT (volitelné) | −14 / −1 | hlasitost výsledku |
| → `audio` | AUDIO | | hotový mix |
| → `zprava` | STRING | | JSON: poměr řeč/hudba v každé replice, LUFS, true peak, `prosel` |

## Jak to funguje

1. Řeč podle energie (rámce 20 ms, práh 35 dB pod špičkou, min. −55 dBFS),
   mezery pod 0,7 s se slučují, úseky pod 150 ms se zahodí.
2. Pod replikou (0,25 s předem, 0,35 s po) je hudba o `hudba_pod_reci_db` pod
   RMS řeči v tom okně; mezi replikami (pauza < 3 s) 9 dB pod průměrnou řečí,
   bez řeči 5 dB pod ní. Rampy dolů 150 ms, nahoru 500 ms.
3. Kontrola: v každé replice musí být řeč ≥ cíl − 2 dB nad hudbou, jinak se
   hudba v tom okně ubere o chybějící dB a přepočítá.
4. Celý mix na −14 LUFS (BS.1770) s true-peak limiterem ≤ −1 dBTP.

Jen numpy, scipy a torch, které ComfyUI už má. **Nic se neinstaluje přes pip.**
Běží na CPU, 20 s filmu za ~1,3 s, GPU se nedotkne.

## Instalace

Zkopírovat složku `ComfyUI-PocketDuckMix` do `ComfyUI/custom_nodes/`
a restartovat ComfyUI. Ověření: `GET /object_info/DialogueDuckMix_v1`.

## Uzly pro dokončení filmu (od 5.77)

| Uzel | Vstupy | Co dělá |
|---|---|---|
| `PocketUlozObraz_v1` | `images`, `fps`, `filename_prefix`, `crf` (16), `preset` (slow) | snímky → MP4 libx264 high, yuv420p, BT.709, +faststart, **bez zvuku**; vrací `„jméno [output]“` |
| `PocketSpojVideo_v1` | `obraz` (soubory po řádcích), `zvuk_ze_souboru` nebo `zvuk` (AUDIO), `snimky_jako` | obraz **kopií paketů** za sebou, zvuk **kopií** z původního souboru (bit po bitu), nebo nový mix do AAC 320 kb/s |

Kontroly ve `PocketSpojVideo_v1`: počet snímků výsledku = součet částí (a = původní film,
když je zadaný `snimky_jako`), MD5 paketů zvuku shodné s originálem. Když kontrola neprojde,
uzel skončí chybou a soubor nevznikne. Jen PyAV a numpy, které ComfyUI má.
Test bez ComfyUI a bez torch: `python testy/test_video_v1.py`.
