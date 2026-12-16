# Kontrola kvality videa (8.13)

Server PocketComfy změří hotové video z výstupů ComfyUI na PROCESORU (ffmpeg, jeden průchod, priorita pod normálem)
a vrátí nálezy česky i anglicky. Nic neběží na grafice. Kód: `kontrola_videa.py`, testy `test_kontrola_videa.py`.

## Rozhraní

- `GET /galerie/kontrola?soubor=<cesta ve výstupech>` – uložený výsledek, jinak měření na pozadí (`{"stav":"meri"}`).
- `POST /galerie/kontrola` s `{"soubor": "…"}` – Změřit znovu (výsledek se přepočítá).
- Odpověď: `{"stav":"hotovo","vysledek":{…}}`, `{"stav":"meri"}` nebo `{"stav":"chyba","chyba":"…"}`.
  Výsledek: `souhrn` (`uroven` ok / upozorneni / chyba, počty), `nalezy` (`klic`, `uroven`, `text`, `text_en`, `cas`),
  `mereni` (naměřené hodnoty), `zmereno`.
- Mezipaměť: složka `kontrola_videa` vedle logů serveru, klíč = VERZE pravidel + cesta + velikost + čas změny souboru.
  Měří se vždy jen jedno video naráz.

## Co se měří (jeden průchod ffmpeg)

| větev | filtry | k čemu |
|---|---|---|
| obraz 960 px | signalstats, blurdetect, scdet (t=12) | stojící obraz, zdvojené snímky, střihy, záblesky, blikání, černá, úrovně, ostrost |
| obraz ¼ rozlišení | signalstats (YDIF) | kadence stejným postupem jako ověřený skript `kadence.py` |
| zvuk | ebur128 (peak=true) | hlasitost LUFS a skutečná špička dBTP |

## Prahy

| nález | úroveň | pravidlo |
|---|---|---|
| obraz se nehýbe | chyba | stejné snímky (rozdíl < 0,02) víc než 80 % délky |
| obraz stojí | upozornění | souvislé stání ≥ 1 s (mimo černou) |
| pohyb seká (kadence H3) | chyba | vzor z `kadence.py`: skok > 1,3× okolí a hned snímek < 0,35× skoku, aspoň 3× v okně ±2 s; jen do 30 snímků/s |
| zdvojené snímky | upozornění | aspoň 2 osamocené zdvojené snímky V POHYBU (medián okolí ≥ 1,5) |
| jednosnímkový záblesk | upozornění | snímek o ≥ 6 úrovní jasu světlejší/tmavší než oba sousedé a sousedé si jsou blízko |
| blikání | upozornění / chyba | průměrné kolísání jasu mimo střihy ≥ 0,6 / ≥ 1,5 |
| černé snímky uprostřed | upozornění / info | osamocený (≤ 2 snímky) / delší úsek; černá na začátku a konci = stmívačka, nic |
| úrovně mimo rozsah | info | víc než 2 % bodů mimo 16–235 |
| špička zvuku | upozornění | nad −1 dBTP |
| tichý zvuk | upozornění | zvuková stopa pod −50 LUFS |
| střih | info | střih uvnitř videa (u videa z jednoho záběru stojí za kontrolu) |

## Kalibrace (15. 12. 2026)

Soubory jsou označené jen pořadovým číslem. F = poslední finál z každé složky hotových filmů (16 souborů, nejsou vadné,
kontrola u nich nesmí hlásit chybu). S = 20 náhodných výstupů ComfyUI (náhodný výběr se semenem, měřila se jen čísla,
obsah se neprohlížel ani nekopíroval). Sloupec kadence: podezřelé snímky / snímky ve vzoru, nejdřív tahle kontrola,
pak skript `kadence.py` na tomtéž souboru.

| # | druh | rozlišení · fps · délka | výsledek | nálezy (chyby a upozornění) | kadence: kontrola / kadence.py | měření (čas měření) |
|---|---|---|---|---|---|---|
| F01 | finál | 1080×1954 · 24 · 34,7 s | v pořádku | – | 1/0 · – | pohyb 2,36, blikání 0,14, −16,1 LUFS, −2,8 dBTP, 46 s |
| F02 | finál | 1080×1954 · 24 · 45,3 s | v pořádku | – | 0/0 · – | pohyb 2,47, blikání 0,11, −16,0 LUFS, −2,8 dBTP, 58 s |
| F03 | finál | 2160×3908 · 24,138 · 110,4 s | v pořádku | – | 4/0 · – | pohyb 2,62, blikání 0,17, −16,0 LUFS, −2,6 dBTP, 172 s |
| F04 | finál | 1080×1954 · 24 · 58,9 s | v pořádku | – | 0/0 · 2/0 | pohyb 2,37, blikání 0,13, −16,2 LUFS, −2,7 dBTP, 80 s |
| F05 | finál | 1080×1920 · 30 · 79,9 s | v pořádku | – | 2/0 · 3/3 | pohyb 1,63, blikání 0,11, −15,8 LUFS, −2,7 dBTP, 138 s |
| F06 | finál | 1080×1954 · 24 · 61,5 s | v pořádku | – | 1/0 · – | pohyb 2,25, blikání 0,11, −16,0 LUFS, −2,8 dBTP, 78 s |
| F07 | finál | 1080×1954 · 24 · 74,1 s | v pořádku | – | 2/0 · – | pohyb 2,62, blikání 0,15, −16,0 LUFS, −2,9 dBTP, 97 s |
| F08 | finál | 1080×1954 · 24 · 51,4 s | v pořádku | – | 7/0 · – | pohyb 2,38, blikání 0,13, −16,1 LUFS, −2,8 dBTP, 69 s |
| F09 | finál | 1080×1954 · 24 · 39,1 s | v pořádku | – | 1/0 · – | pohyb 2,84, blikání 0,19, −16,2 LUFS, −2,7 dBTP, 53 s |
| F10 | finál | 1080×1954 · 24 · 63,8 s | v pořádku | – | 1/0 · – | pohyb 3,14, blikání 0,12, −16,0 LUFS, −4,1 dBTP, 79 s |
| F11 | finál | 1080×1954 · 24 · 38,6 s | v pořádku | – | 0/0 · – | pohyb 2,11, blikání 0,16, −16,1 LUFS, −2,8 dBTP, 52 s |
| F12 | finál | 1080×1954 · 24 · 59,2 s | v pořádku | – | 2/0 · – | pohyb 2,78, blikání 0,11, −16,1 LUFS, −2,8 dBTP, 77 s |
| F13 | finál | 1080×1954 · 24 · 43,2 s | v pořádku | – | 1/0 · – | pohyb 2,69, blikání 0,16, −16,0 LUFS, −3,4 dBTP, 59 s |
| F14 | finál | 1080×1954 · 24 · 37,8 s | v pořádku | – | 0/0 · – | pohyb 2,58, blikání 0,13, −16,1 LUFS, −2,8 dBTP, 50 s |
| F15 | finál | 1080×1954 · 24 · 21,5 s | v pořádku | – | 2/0 · – | pohyb 2,74, blikání 0,17, −16,2 LUFS, −2,8 dBTP, 26 s |
| F16 | finál | 2160×3908 · 60 · 50,1 s | v pořádku | – | (nad 30 sn./s se neměří) | pohyb 0,82, blikání 0,08, −16,0 LUFS, −2,9 dBTP, 205 s |
| S01 | surový | 640×640 · 24 · 3,0 s | upozornění | tichý zvuk | 0/0 · 0/0 | pohyb 1,21, blikání 0,05, −70 LUFS, 2 s |
| S02 | surový | 672×384 · 48 · 1,8 s | v pořádku | – | (nad 30 sn./s) · 0/0 | pohyb 2,03, blikání 0,14, −13,8 LUFS, −4,8 dBTP, 1 s |
| S03 | surový | 1442×1080 · 50 · 4,0 s | v pořádku | – | (nad 30 sn./s) · 0/0 | pohyb 1,75, blikání 0,31, bez zvuku, 5 s |
| S04 | surový | 896×896 · 24 · 6,6 s | v pořádku | – | 1/0 · 1/0 | pohyb 5,51, blikání 0,07, −29,3 LUFS, −11,4 dBTP, 5 s |
| S05 | surový | 640×640 · 24 · 15,1 s | v pořádku | – | 1/0 · 1/0 | pohyb 0,41, blikání 0,06, −18,0 LUFS, −1,0 dBTP, 9 s |
| S06 | surový | 896×896 · 24 · 6,6 s | v pořádku | – | 0/0 · 0/0 | pohyb 2,70, blikání 0,11, −36,3 LUFS, −21,6 dBTP, 5 s |
| S07 | surový | 768×512 · 25 · 7,9 s | v pořádku | – | 0/0 · 0/0 | pohyb 0,65, blikání 0,04, −16,8 LUFS, −1,7 dBTP, 4 s |
| S08 | surový | 1344×2432 · 24 · 3,6 s | v pořádku | – | 0/0 · 0/0 | pohyb 2,34, blikání 0,11, bez zvuku, 5 s |
| S09 | surový | 1920×1056 · 30 · 3,4 s | v pořádku | – | 0/0 · 0/0 | pohyb 5,00, blikání 0,10, bez zvuku, 2 s |
| S10 | surový | 640×1152 · 24 · 13,1 s | v pořádku | – | 0/0 · 0/0 | pohyb 1,38, blikání 0,08, bez zvuku, 16 s |
| S11 | surový | 768×512 · 25 · 4,5 s | upozornění | špička zvuku −0,5 dBTP | 0/0 · 0/0 | pohyb 0,65, blikání 0,04, −14,8 LUFS, 2 s |
| S12 | surový | 480×832 · 24 · 20,0 s | upozornění | záblesk (2,5 s a 10,9 s) | 0/0 · 0/0 | pohyb 7,90, blikání 0,38, bez zvuku, 20 s |
| S13 | surový | 672×1216 · 24 · 8,0 s | v pořádku | – | 0/0 · 0/0 | pohyb 0,83, blikání 0,14, −16,0 LUFS, −6,4 dBTP, 8 s |
| S14 | surový | 672×384 · 24 · 1,8 s | v pořádku | – | 0/0 · 0/0 | pohyb 3,60, blikání 0,13, −13,7 LUFS, −5,5 dBTP, 1 s |
| S15 | surový | 768×512 · 25 · 6,5 s | v pořádku | – | 0/0 · 0/0 | pohyb 0,62, blikání 0,03, −16,3 LUFS, −1,2 dBTP, 3 s |
| S16 | surový | 816×1472 · 30 · 1,8 s | chyba | pohyb seká (kadence); blikání 0,63 | 8/8 · 8/8 | pohyb 5,72, bez zvuku, 2 s |
| S17 | surový | 992×736 · 24 · 15,1 s | v pořádku | – | 0/0 · 0/0 | pohyb 4,50, blikání 0,12, −29,6 LUFS, −14,6 dBTP, 8 s |
| S18 | surový | 1344×2432 · 24 · 7,5 s | v pořádku | – | 0/0 · 0/0 | pohyb 2,90, blikání 0,06, bez zvuku, 10 s |
| S19 | surový | 672×1216 · 24 · 3,0 s | v pořádku | – | 0/0 · 0/0 | pohyb 2,16, blikání 0,11, −16,0 LUFS, −6,6 dBTP, 4 s |
| S20 | surový | 1344×2432 · 24 · 2,3 s | v pořádku | – | 0/0 · 0/0 | pohyb 2,85, blikání 0,23, bez zvuku, 3 s |

**Souhrn:** finály 16 / 16 v pořádku (0 chyb, 0 upozornění). Surové výstupy: 16 v pořádku, 3 upozornění, 1 chyba.
Kadence surových výstupů se shoduje s `kadence.py` ve všech 18 měřených (počty podezřelých i vzor).

## Úpravy prahů podle kalibrace (plané poplachy na finálech)

1. **Zmenšení pro kadenci.** `kadence.py` zmenšuje přes OpenCV (INTER_LINEAR na čtvrtinu = průměr dvojice pixelů).
   Průměr celého bloku (ffmpeg `flags=area`) dával rozdíly o 15–25 % menší a jiné podezřelé snímky (finál F04 vyšel
   jako chyba). Teď ořez o 1 px + zmenšení na polovinu + výběr každého druhého pixelu: poměr ke skriptu 0,96–1,01,
   korelace 0,9994–0,9999. Ověřeno i uměle vadným výřezem (vzor „skok o 2 snímky, pak skoro stejný snímek“):
   kontrola i skript shodně 21 podezřelých / 21 ve vzoru, čistý výřez 0 chyb.
2. **Kadence jen do 30 snímků/s.** Finál F16 ve 4K/60 (dopočítané mezisnímky) hlásil 38 snímků ve vzoru; nerovnoměrné
   rozdíly jsou u převedené frekvence záměrné. Výstup H3 je 24–30 snímků/s.
3. **Zdvojené snímky jen v pohybu.** Úvodní a závěrečná grafika finálů (titulek, logo animované po dvou snímcích) měla
   až 25 stejných snímků za sebou (F01). Počítá se jen zdvojený snímek, kolem kterého se obraz hýbe (medián ≥ 1,5;
   klidný obraz 0,3–0,6, animovaná grafika do ~1,2, pohyb postav 2–4).
4. **Záblesk se musí vrátit.** Snímek těsně před střihem (světlejší než předchozí i první snímek nového záběru, F03 v
   92,5 s) není záblesk; teď se navíc žádá, aby si sousedé byli podobní.
5. Časy nálezů se berou ze skutečného času snímku v souboru (proměnná frekvence, F03 má 24,138 snímků/s).

## Nejistoty

- U finálu F05 hlásí sám `kadence.py` vzor ve 3 snímcích (56,8–58,5 s); tahle kontrola tam vzor nevidí (2 podezřelé,
  rozdíly snímků se od skriptu liší o desetiny procenta). Finály jsou podle zadání bez vad, proto se práh neměnil.
- Upozornění u S11 (špička −0,5 dBTP), S01 (tichá stopa) a S12 (dva záblesky) jsou skutečně naměřené hodnoty; zda jde
  o viditelnou či slyšitelnou vadu, ověří až člověk – obsah se nekontroloval.
- Měření trvá u 1080p asi 1,2–1,4× délky videa, u 4K/60 asi 4× (běží na pozadí, nic neblokuje).
