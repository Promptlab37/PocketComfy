# Oprava ComfyUI-PixelDriftFix (Mozer, verze 1.0 i 1.1)

```
python patch_pixeldrift.py "<ComfyUI>/custom_nodes/ComfyUI-PixelDriftFix/pixel_drift_fix_node.py"
```

Pak restartuj ComfyUI. Po aktualizaci uzlu přes Manager spusť skript znovu (podruhé nic nezmění).

**Co opravuje:** uzel (za dekodérem v Úpravě obrázku přes Qwen 2.1) srovnává výsledek na předlohu perspektivní
maticí z RANSAC. Kontroluje jen počet shodných bodů (≥ 10), ne to, jestli matice odpovídá malému posunu. Když se
výsledek od předlohy hodně liší (velká úprava, hladký obličej, body ve shluku nebo v řadě), vyjde zvrhlá matice
a z fotky vzniknou paprsky sbíhající se do jednoho bodu.

Skript přidá kontrolu `_matice_rozumna()`: matice musí být konečná, rohy se nesmí promítnout „za kameru“,
promítnutý obdélník musí být konvexní, plocha 0,7–1,4× a žádný roh se nesmí posunout o víc než 15 % úhlopříčky.
Jinak jde výsledek dál bez srovnání (stejně jako když uzel nenajde dost bodů). Malý posun srovná dál stejně jako
originál.
