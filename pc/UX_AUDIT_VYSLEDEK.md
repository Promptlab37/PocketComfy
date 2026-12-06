# Výsledek UX auditu webu PocketComfy

Dokončeno 6. 12. 2026 ve větvi `ux-audit-webui`. Podrobné nálezy a priority jsou v [UX_AUDIT_WEBU.md](UX_AUDIT_WEBU.md).

## Opraveno

- Sdílená komponenta `src/ui/VyberModelu.tsx`: zavřená ukazuje zvolený model a popis, otevřená posuvný seznam s popisy a označením výběru. Používá existující barvy, zaoblení a typografii vzhledů.
- Zapojení do Nového obrázku, Úpravy obrázku, Storyboardu, Domalovat, Výměny tváře, Zvětšit fotku, 3D modelu, Dlouhého videa, Filmu ze storyboardu, režimu Vyměnit postavu ve videu, technického výběru vah Rychlého videa a sdílených profilů videa. Stejnou komponentu používají hlasové modely. Chat ji má připravenou pro více modelů; současná jediná Gemma zůstává jednoduchým údajem.
- Klávesnice: Tab, Shift+Tab, Enter, mezerník, Esc, šipky, Home/End a hledání psaním názvu. Esc výběr nemění, po potvrzení vrací fokus na tlačítko. Nabídku zavře i opakované kliknutí na tlačítko a kliknutí mimo ni.
- Dlouhé popisy se v seznamu nepřekrývají. Fokusovanou možnost na mobilu nezakrývá spodní navigace.
- Pravdivé nápovědy pro průhledné pozadí, Qwen 2K, SenseNova Turbo, doporučené váhy videa a načítání LoRA. Pryč jsou neověřené přísliby konkrétní doby/násobku výpočtu v dotčených profilech videa.
- Úvod první instalace už neslibuje automatické stažení ostatních modelů. Popisy Storyboardu, Výměny tváře, Zvětšení a Hudby odpovídají dostupným režimům. Povinný hlas v Dialozích a Obrázkovém scénáři už neslibuje náhradu přes H3.
- Při načítání nabídky obrázků se současně nehlásí její nedostupnost; Storyboard nevypisuje rozměr 0 × 0 px.
- Všechny nové texty jsou přes `t(...)` / `tk(...)` a mají anglický překlad v `src/i18n/en.ts`.

## Ověření

| Kontrola | Výsledek |
| --- | --- |
| `npx tsc --noEmit -p .` | Prošlo, návratový kód 0 |
| `npm run lint` | Prošlo, návratový kód 0 |
| `npm run build` | Prošlo, návratový kód 0 |
| `npm run preklady` | 0 chybějících překladů, 0 nepoužitých položek, 0 textů mimo překlad, 0 chyb zástupných symbolů |
| Prohlídka před opravou | 25 stránek/karet × desktop a mobil = 50 snímků |
| Prohlídka po opravě | 25 stránek/karet × desktop a mobil × Šalvěj/Aurora = 100 základních snímků; 0 přetečení šířky a 0 nezachycených výjimek JavaScriptu |
| Modely a klávesnice | 54 kontrol v obou rozměrech a vzhledech, 200 potvrzení jednotlivých možností; vše prošlo |
| Režimy a doplňkové formuláře | 50 kontrol, včetně 23 režimů na desktopu i mobilu a povinného hlasu na dvou kartách; vše prošlo |
| Fokus ve viewportu | 16 měření polohy při Home/End/šipkách; fokus nad spodní navigací, vše prošlo |
| Pomalejší načítání | 8 kontrol Nového obrázku a Storyboardu v obou rozměrech a vzhledech; vše prošlo |

Vizuálně prohlédnuté jsou kontaktní listy všech stránek před/po, otevřené nabídky a samostatné snímky hlavních změn. U otevřených nabídek se měřila také výška obsahu položek vůči jejich rámečkům. U mobilního fokusu rozhoduje snímek skutečného viewportu, nikoli poloha pevné navigace na dlouhém snímku celé stránky.

Vite pouze upozorňuje na hlavní JS balík přes 500 kB (výsledně 748,65 kB, gzip 230,88 kB). Rozdělení celé aplikace do balíků tento audit neřeší.

## Co zůstalo beze změny

Cizí úlohy a součty úloh, hlavička včetně podpisu, sekce O aplikaci v Nastavení a 3D náhledy Galerie jsou ponechané druhému agentovi podle zadání. Nálezy jsou zaznamenané v auditu. `Hlavicka.tsx`, `Nastaveni.tsx`, `Galerie.tsx` ani `stav/ulohy.ts` nejsou součástí tohoto commitu.

Logika generování, grafy, API a server se neměnily. Živé generování, upload, mazání, stahování, uložení tokenů ani ovládání služeb se nezkoušely. Při prohlídce byla na jediné společné trase blokována každá metoda kromě GET; žádný test se o mutující požadavek ani nepokusil. Chrome běžel s `--disable-gpu`. Soukromé obrázky a videa jsou v náhledech šedé, názvy anonymizované, tokeny prázdné. Websocket s náhledy byl během testů zavřený; text „Připojuji…“ v hlavičce na snímcích je proto očekávaný testovací stav.

## Snímky a záznamy

Základní složka všech snímků a zkušebních skriptů:


Před: `pred_SALVEJ_desktop_<stranka>.png` a `pred_SALVEJ_mobil_<stranka>.png`.

Po: `po_final_<vzhled>_<zarizeni>_<stranka>.png`, kde vzhled je `SALVEJ` nebo `AURORA`, zařízení `desktop` nebo `mobil` a stránka je cesta bez úvodního lomítka (všech 25 cest je v `audit.py`). Kontaktní listy jsou `pred_SALVEJ_<zarizeni>_sheet_1.jpg` až `_5.jpg` a `po_final_<vzhled>_<zarizeni>_sheet_1.jpg` až `_5.jpg`.

Poslední doplněk pro pomalé načítání a načtené nabídky Obrázku/Storyboardu má předponu `po_doplnek_`; u těchto dvou stránek použít tyto novější snímky. Snímky otevřených nabídek mají příponu `_otevreno.png`, jednotlivé režimy `_rezim_<cislo>.png`, posunuté boční panely `_panel_<posun>.png`.

Konkrétní páry a ukázky (vše relativně k základní složce):

| Ukázka | Před | Po |
| --- | --- | --- |
| Nový obrázek, desktop Šalvěj | `pred_SALVEJ_desktop_obrazek.png` | `po_doplnek_SALVEJ_desktop_obrazek.png` |
| Nový obrázek, mobil Šalvěj | `pred_SALVEJ_mobil_obrazek.png` | `po_doplnek_SALVEJ_mobil_obrazek.png` |
| Úprava obrázku, desktop | `pred_SALVEJ_desktop_uprava.png` | `po_final_SALVEJ_desktop_uprava.png` |
| Úprava obrázku, mobil Aurora | `pred_SALVEJ_mobil_uprava.png` | `po_final_AURORA_mobil_uprava.png` |
| Dlouhé video, desktop | `pred_SALVEJ_desktop_long-minimax.png` | `po_final_SALVEJ_desktop_long-minimax.png` |
| Nabídka s dlouhými popisy | — | `po_final_AURORA_mobil_uprava_otevreno.png` |
| Klávesnice nad navigací | — | `po_final_AURORA_mobil_klavesnice_viewport.png` |

Strojové záznamy: `pred_report.json`, `po_final_report.json`, `interakce_report.json`, `rezimy_report.json`, `fokus_report.json`, `nacitani_report.json`. Mezilehlé snímky s pouhou předponou `po_` jsou pracovní verze, nikoli výsledná kontrola.
