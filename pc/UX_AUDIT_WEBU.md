# UX audit webu PocketComfy

Audit 6. 12. 2026, větev `ux-audit-webui`. Prohlížeč Chrome přes Python Playwright, desktop 1440 × 900 a mobil 390 × 844. Posuzována poloha ovládání, srozumitelnost, duplicity, pravdivost textů, přetékání a klávesnice.

Bezpečnost prohlídky: jediná obsluha požadavků blokuje všechny metody kromě GET; výstupy `/view` nahrazuje šedou plochou. Názvy a zadání soukromých výstupů se pro snímky anonymizují, historie je prázdná, seznam soukromých LoRA skrytý. Pole hesel/tokenů jsou před každým snímkem prázdná. Generování ani stahování modelů se při auditu nespouští.

Priority: P1 = zásadní překážka nebo zavádějící ovládání, P2 = srozumitelnost a pravdivost, P3 = drobnost.

| Stránka / karta | Prvek | Problém | Oprava | Priorita |
| --- | --- | --- | --- | --- |
| Nový obrázek | Model | Sedm modelů s popisy je trvale rozložených. Poměr stran a další nastavení jsou vytlačené dolů. | Společný rozbalovací výběr: zvolený model s krátkým popisem, úplný seznam až po otevření. | P1 |
| Nový obrázek, Nakreslit storyboard | Načítání nabídky | Při pomalejším GET se ukazoval nedostupný výběr současně s načítáním a rozměr 0 × 0 px. | Během načítání jen odpovídající zpráva; nulové rozměry nevypisovat. | P2 |
| Úprava obrázku, Domalovat, Nakreslit storyboard, Výměna tváře, Zvětšit fotku | Model / metoda | Stejný účel má na různých kartách jiné ovládání. Dlouhé pilulky zabírají několik řádků, rozdíly jsou jen v tooltipu nebo pod seznamem. | Použít stejnou komponentu, popisy přímo u možností. Běžné přepínače režimů a velikostí ponechat. | P1 |
| Dlouhé video, Film ze storyboardu a sdílené volby videa | Rychlost a kvalita | Nabídka je ve skutečnosti výběr modelu/sestavy, ale zůstává dlouze rozložená. | Stejný rozbalovací výběr s názvem a popisem, zachovat dosavadní hodnoty i obsluhu změny. | P1 |
| Film ze storyboardu, repliky, Chat | Hlasový / jazykový model | Výběry modelů mají další odlišné podoby. | Sdílený výběr pro více možností; jediný model Chatu ponechat jako informaci bez zbytečné volby. | P2 |
| Úprava obrázku | Průhledné pozadí | I při vypnutém přepínači text tvrdí, že výsledek bude průhledný. | Nápověda popisuje účinek zapnutí, nikoli nepravdivý aktuální stav. | P2 |
| Nový obrázek | Generovat ve 2K | Nápověda tvrdí, že ostatní modely pracují okolo 1 Mpx, přestože nabídka obsahuje i 4–16 Mpx. | Uvést jen rozdíl mezi vypnutou a zapnutou volbou Qwenu. | P2 |
| Rychlé video | Jiný soubor modelu | „Doporučený funguje vždy“ slibuje něco, co závisí na instalaci a serveru. | Doporučení bez absolutní záruky. Výběr převést na společný modelový ovladač. | P2 |
| Tvořit – první instalace | Úvodní nápověda | Tvrdí, že ostatní modely se stáhnou samy při prvním použití; UI ve skutečnosti nabízí potvrzení licence a tlačítko ke stažení. | Popsat skutečný postup přes stránku Modely a upozornění na kartě. | P2 |
| Karty s LoRA | Selhání načtení seznamu | Chyba dotazu na seznam vydává neověřenou příčinu „ComfyUI neodpovídá“. Může jít i o chybu konkrétního uzlu. | Věcná hláška, že seznam nelze načíst, s cestou ke kontrole služeb. | P2 |
| Nový obrázek a Úprava obrázku | SenseNova Turbo | Nápověda z počtu kroků odvozuje pevné „asi dvakrát rychlejší“. | Popsat 8 místo 50 kroků a kompromis detailu; neslibovat konkrétní násobek času. | P2 |
| Tvořit | Popis Rychlého videa | „Za pár minut je hotovo“ nebere v úvahu hardware ani délku fronty. | Popsat postup tvorby bez příslibu času. | P2 |
| 3D model, Upravit video → Vyměnit postavu | Čím počítat / model | I tyto karty mají výběr modelu, ale původně přes pilulky. | Zapojit společný rozbalovací ovladač; vícepohledový režim 3D zachovat jako přepínač. | P1 |
| Nakreslit storyboard, Výměna tváře, Zvětšit fotku, Hudba | Popis karty | Statický popis slibuje vždy 9 panelů, malování masky, zvětšení nebo zpěv, přestože jiné dostupné volby fungují jinak. | Popsat celou kartu a účinek konkrétní volby ukázat u výběru. | P2 |
| Dialogy a Obrázkový scénář | Prázdný hlas | „Bez hlasu (namluví H3)“ odporuje validaci, která pro namluvení replik vyžaduje hlas. | Pro tyto karty výzva „Vybrat hlas“; u voleb, které H3 skutečně namluví, původní možnost zachovat. | P2 |
| Společná nabídka modelů | Klávesnice | Chrome přidává scrollovatelný obal do pořadí fokusu; při Shift+Tab by zůstala nabídka otevřená. | Obal není samostatná tabulační zastávka, Shift+Tab zavře nabídku a vrátí fokus na její tlačítko. | P2 |
| Společná nabídka modelů | Dlouhé popisy v otevřené nabídce | V první pracovní verzi grid s omezenou výškou stlačoval řádky a popisy se překrývaly. Nalezeno při vizuální kontrole před dokončením. | Posuvný sloupec s nesmršťovanými položkami; každá položka má výšku podle obsahu. | P1 |
| Mobil – nabídka modelů | Fokus za spodní navigací | Běžné scrollIntoView zarovnalo vybranou možnost na y=780 až 844; pevná navigace ji překrývala. | Scroll margin nahoře i dole nechá místo pro pevné lišty. Ověřit polohu fokusované možnosti v reálném viewportu. | P1 |
| Tvořit | Cizí úlohy a součty hotových úloh | Původní web ukazuje jen souhrn cizí fronty; počet „hotových“ zahrnuje i neúspěšné/ukončené úlohy. | Jen nález; souběžně řeší druhý agent, do oblasti úloh nezasahovat. | P1 |
| Hlavička | Stav připojení a podpis | Hlavičku spravuje druhý agent. Stav při uzavřeném testovacím websocketu není důkazem chyby skutečného připojení. | Jen zaznamenat; neměnit `Hlavicka.tsx`. | P3 |
| Galerie | 3D modely | Původní filtry galerie nabízejí obrázky, videa a zvuky; 3D výsledky nemají plnohodnotný náhled. | Jen nález pro druhého agenta, neměnit galerii ani 3D náhledy. | P1 |
| Nastavení | O aplikaci | Na kontrolované výchozí stránce chybí přehledná sekce O aplikaci. | Jen nález pro druhého agenta, soubor Nastavení nepřepisovat. | P2 |

## Rozsah prohlídky

Tvořit: Projekt, All in One, Dialogy, Rychlé video, Dlouhé video, Film ze storyboardu, Obrázkový scénář, Režie scény, Pohyb postavy, Upravit video, Vylepšit video, Nový obrázek, Nakreslit storyboard, Úprava obrázku, Úhel kamery, Oprava fotky, Výměna tváře, Domalovat, Zvětšit fotku, Hudba, 3D model, Chat. Dále Galerie, Modely a Nastavení. Mobilní Volby karty se při prohlídce rozbalují.

Odkaz Galerie je v hlavní navigaci u Tvořit a v sekci posledních výsledků; jeho dříve opravenou polohu zachovat. Generování, upload, mazání, instalace, namlouvání a změny serveru jsou mimo rozsah živé zkoušky.
