# Asistent: rozhraní serveru a recept zakázky

Asistent je vrstva nad kartami. Člověk napíše nebo nadiktuje zadání, Claude Code na počítači z něj sestaví plán
(recept) a server plán provede přes stejné rozhraní karet jako web (`/beh`, viz [API_BEH.md](API_BEH.md)). Kód je
v `pc/launcher/asistent.py`, klient appky v `core/…/asistent/`, web ve `pc/webui/src/stranky/Asistent.tsx`.

## Kdo co dělá

- **Claude** plánuje (jedno volání), na přání píše plán storyboardu (jedno až dvě volání), odpovídá na vlastní otázky, při chybě kroku plán opraví a na konci zkontroluje
  výsledek. Negeneruje. Dostane zadání, přílohy, jména z knihovny postav a hlasů a katalog režimů.
- **Server** plán ověří kódem (`POST /beh/overit` jádra, katalog `core/…/beh/ReceptyKaret.kt`), spouští kroky, hlídá
  grafiku (hra, cizí úloha), ukládá stav na disk a po restartu pokračuje.
- **Člověk** potvrzuje delší práci, odpovídá na otázky a dodává vstup, který se slovy zadat nedá (maska, políčko
  listu, snímek videa).

Do cloudu ke Claudovi jde zadání, přiložené fotky a jména z knihovny. Cesty z disku počítače se z událostí pro
klienty i z textů pro Clauda odstraňují. Proměnné `ANTHROPIC_API_KEY` a `ANTHROPIC_AUTH_TOKEN` se Claudovi
nepředávají: běží na přihlášení Claude Code z nastavení serveru.

## Stavy zakázky

`PLANUJE` → (`OTAZKA`) → (`CEKA_SCHVALENI`) → `BEZI` ↔ (`CEKA_NA_VSTUP`, `CEKA_NA_GRAFIKU`, `CEKA_NA_CLAUDA`) →
`KONTROLA` → `HOTOVO` | `CHYBA` | `ZRUSENO`.

Na člověka čekají `OTAZKA`, `CEKA_SCHVALENI` a `CEKA_NA_VSTUP`. Zakázka v nich vydrží i restart serveru; bez reakce
se po třech dnech sama zastaví (důvod je v jejím záznamu). Po 30 dnech se mažou jen zakázky, které skončily.

## Cesty (server PocketComfy)

Na hlavním portu serveru jsou cesty pod `/higgs/asistent/…`, na portu spouštěče pod `/asistent/…`. Tabulka je píše
zkráceně jako `/asistent/…`.

| metoda | cesta | co dělá |
|---|---|---|
| POST | `/asistent/claude/pripojit` | otevře na počítači okno s přihlášením Clauda; z jiného zařízení nejdřív odpoví 409 `okno` a čeká na `{"potvrzeno": true}`; odpověď `{okno, pripojeno}` |
| GET | `/asistent/stav` | jestli jde Asistent použít: `claude` (nainstalovaný, přihlášený, `kroky` a `kroky_en` pro připojení, `jde_pripojit`), hra, `ceka_na_tebe` |
| GET | `/asistent/zakazky` | seznam zakázek (souhrny) |
| POST | `/asistent/zakazka` | založí zakázku: `{text, prilohy:[{soubor, role}], navazuje_na, klient_id, potvrzovat, zdroj, jazyk}` → souhrn. Stejné `klient_id` se stejným zadáním druhou zakázku nezaloží |
| GET | `/asistent/zakazka/{id}` | celá zakázka (plán, kroky, události) |
| GET | `/asistent/zakazka/{id}/udalosti?od=N` | proud událostí NDJSON od pořadí `N`; skončí událostí konce |
| POST | `/asistent/zakazka/{id}/schvalit` | `{verze}` – spustí plán v té verzi, kterou člověk viděl |
| POST | `/asistent/zakazka/{id}/zmenit` | `{text, verze}` – před potvrzením upraví plán podle slov člověka |
| POST | `/asistent/zakazka/{id}/odpoved` | `{odpovedi:[…], verze}` nebo `{rozhodni_sam:true}`; 409 `odpovezeno` / `verze`, když už odpověděl někdo jiný |
| POST | `/asistent/zakazka/{id}/vstup` | `{krok, soubor}` (maska, fotka) nebo `{krok, hodnota}` (políčko, snímek: číslo nebo slova) |
| POST | `/asistent/zakazka/{id}/do-karty` | uloží zadání kroku jako rozpracovanou kartu → `{karta, prepsano}`. Když karta už má rozdělanou práci, bez `{"prepsat": true}` nic nezapíše a vrátí 409 s kódem `prepsat` (klient se zeptá Přepsat / Zrušit) |
| POST | `/asistent/zakazka/{id}/zastavit` | zastaví (i ve stavu s otázkou nebo čekáním na vstup) |
| POST | `/asistent/zakazka/{id}/zopakovat` | pokračuje od místa, kde to skončilo; hotové kroky se nespouštějí znovu. S `{zmena}` (věta, kterou člověk chybu napravuje, třeba vybraný hlas) Claude plán nejdřív upraví – jedno volání navíc |
| POST | `/asistent/zakazka/{id}/skryt` | schová zakázku ze seznamu a uklidí její pomocné soubory |
| GET / PUT | `/asistent/knihovna` | jména postav a hlasů z telefonu (pro plánování); zápis nese `zarizeni` a `otisk` |
| GET | `/asistent/nahled?soubor=…&sirka=…&cast=…&typ=input\|output` | náhled obrázku nebo snímku videa (`cast` 0–1) |

Chyba má tvar `{error, chyba, chyba_en, kod}`. Kódy: `neni` (404), `odpovezeno` a `verze` (409), ostatní 400;
nedostupné jádro 502. Kód `priloha` při založení znamená, že přiložený soubor ve vstupech ComfyUI není (klient si
jeho jméno pamatuje z jiného počítače, nebo ho někdo smazal): klient přílohy nahraje znovu a zadání pošle ještě jednou.

## Události

`stav`, `plan` (s `verze`, `duvod`, `zvolil`, `odhad_s`), `otazky` (s `verze`), `schvaleni`, `kontrola`,
`krok` (stav, `zacatek`, postup, poznámka, výsledky), `vstup` (`krok`, `druh` maska\|policko\|snimek\|fotka, `soubor`, `pocet`, `mrizka`, `otazka`),
`spotreba` (`volani`, `strop`), `zaznam`, `vysledek`, `chyba` (`opakovat` a přímá akce: `akce: "modely"` s `karta`,
když chybí model – klient otevře stránku Modely; `akce: "hlas"`, když chybí hlas – klient nabídne výběr z knihovny
hlasů a pošle `zopakovat` se `zmena`) a událost konce. Každá má pořadí; klient si pamatuje poslední a po výpadku
naváže parametrem `od`.

## Pomocné soubory ve vstupech ComfyUI

Server si pro navazující kroky ukládá do vstupní složky ComfyUI kopie výsledků (`asistent_<jméno výstupu>`) a vstupy
od člověka (normalizovaná maska, vyříznuté políčko, snímek videa). Každý takový soubor si zakázka zapíše do přesného
seznamu a uklízí jen podle něj:

- kopie výsledků se smažou, když zakázka skončí (hotovo, zastavená, chyba bez rozjeté úlohy). „Zkusit znovu“
  a „Otevřít v kartě“ si je vyrobí znovu z výstupů;
- masky, políčka, snímky a přílohy, které klient nahrál jen pro tuhle zakázku, se smažou, až zakázka zmizí ze seznamu
  (člověk ji odebere, nebo je stará), spolu s její pracovní složkou.

Nemaže se nic, co nemá jméno `asistent_…`, co leží mimo vstupní složku, co používá jiná zakázka, co je výsledkem
zakázky, ani to, co dostala rozpracovaná karta přes „Otevřít v kartě“. Přílohy z webu mají původní jméno souboru,
proto zůstávají. Když ComfyUI běží na jiném počítači a vstupní složka není vidět, úklid se přeskočí. Vypíná ho
`"asistent_uklid": false` v nastavení serveru.

Vstupní složku řekne serveru běžící ComfyUI (i když ji má jinou přes `--input-directory` nebo `--base-directory`);
`vstupy_dir` v nastavení serveru ji určí ručně, když ji ComfyUI hlásí relativně nebo ji server nevidí. Dokud ComfyUI
neodpovídá, bere se složka vedle instalace jen jako odhad: příloha se podle ní neodmítne
a co v ní není, se nebere za uklizené. Mazat smí Asistent vždy jen soubory ze svého přesného seznamu.

Stejně po sobě uklízí jádro: video předchozího úseku (`retez_…`) a srovnané nahrávky replik (`…_hlasitost_v1.wav`,
`…_telefon_v2.wav`), které si běh nahrál jen pro sebe, zmizí po jeho konci. Maže se podle přesného seznamu toho, co běh
nahrál (velikost, čas a otisk musí sedět), nikdy podle jména; co tam bylo dřív nebo co čeká ve frontě, zůstává.

## Knihovna postav a přístup

Zápis knihovny (`PUT /asistent/knihovna`) chrání totéž co ostatní cesty spouštěče: server poslouchá jen na povolených
adresách a kontroluje hlavičky `Host` a `Origin` (viz [BEZPECNOST.md](BEZPECNOST.md)). Přístupový token appka ani web
nemají, takže se u knihovny nevyžaduje. Jména a popisy z knihovny proto jdou plánovači výslovně jako data
(v uvozovkách, s větou, že nejsou pokyny) a vzhled postavy s fotkou se do zadání modelů nepíše vůbec.

## Recept (plán)

Plán je seznam kroků, každý má `typ`:

- `uloha` – běh karty (`karta`, `zadani` jako v `POST /beh`); vstupy z dřívějších kroků se zapisují odkazem na krok.
- `koncept`, `uprav_koncept`, `predkrok`, `namluvit_vse` – vícekrokové karty (film, dialogy): rozpracovaná karta,
  její úprava, předkroky (repliky, obsazení hlasů, náhled) a namluvení všech replik, i když jich je víc než 60.
- `vstup` – čeká na člověka (`maska`, `policko`, `snimek`, `fotka` = fotka, o které je v zadání řeč a nikdo ji nepřiložil).
- `galerie` – vezme soubor z galerie (poslední obrázek, video, podle hledání).
- `dokonceni` – dokončení filmu (hudba, ruchy, titulky) nad výsledkem kroku.
- `chat` – odpověď místního jazykového modelu.

Před potvrzením server každý krok ověří: `POST /beh/overit` jádra vrací `{ok, chyby[], varovani[], vyrabi, uzlu}`
a nic nespustí. Kontroluje se režim karty proti katalogu (povinné soubory, jejich druh a pořadí, zadání), existence
vstupních souborů a nanečisto se sestaví graf, takže chybějící model se pozná předem. Plán, který neprojde, se vrátí
Claudovi k opravě; když neprojde ani pak, zakázka skončí chybou s důvodem.

Vlastní rady pro plánovač (nepovinné): klíč `"asistent_zkusenosti"` v nastavení serveru = cesta k textovému souboru, který
se při každém plánování připojí k pokynům (nejvýš 12 000 znaků); nikde se neukazuje, ale jde s plánem ke Claudovi.

## Stropy

- nejvýš 8 volání Clauda na zakázku (30 u celého filmu), 24 na řetěz „Uprav to“, 80 za hodinu přes všechny zakázky
  (`asistent_volani_za_hodinu` v nastavení serveru); počítá se skutečný počet dotazů, i u storyboardu;
- nejvýš 12 příloh na zadání;
- při opakování se krok nespustí podruhé, dokud jeho předchozí pokus v jádře ještě běží.

## Zkušební server vedle ostrého

Druhý (zkušební) server na témže počítači musí být od ostrého úplně oddělený. Vlastní porty serveru, jádra a
kompatibilních portů nestačí, **povinně** nastav ještě:

- `higgs.studio_port` ve zkušebním configu na vlastní číslo (výchozí je 7860 = Studio hlasů ostré instalace; zkušební
  server by jinak přes `/studio` mluvil s ostrou službou hlasů a mohl ji i spustit);
- proměnnou prostředí `POCKETCOMFY_CHAT_PORT` na vlastní číslo (výchozí 8414 = model chatu ostré instalace);
- vlastní config (`--config` / `POCKETCOMFY_CONFIG`) a domovskou složku mimo `~/.pocketcomfy`, aby zkouška nezapsala
  do konceptů, zakázek a nastavení ostrého serveru.

Před zkouškou si ulož otisk `~/.pocketcomfy` a po ní ho porovnej; po zkoušce ověř, že služba hlasů ostré instalace
je ve stavu, v jakém byla.

## ComfyUI a písničky (server 0.20)

- Když ComfyUI neběží, Asistent ho před prvním krokem zapne a počká na něj (`POST /spoustec/start`). ComfyUI, které spouští něco
  jiného než tenhle server, zapíná příkaz z configu `comfyui_start_prikaz` (seznam řetězců; kód 0 = zapnuto, 3 = hraje se, počkat).
- Píseň se zpěvem skládá ACE Music v1 Flash; pravidla pro text a délku jsou v `launcher/asistent_pisen.py`. Hotový zpěv se přepíše
  (nejvýš 10 minut) a Claude ho porovná s textem. Když chybí sloka nebo jméno ze zadání, píseň se jednou předělá.
