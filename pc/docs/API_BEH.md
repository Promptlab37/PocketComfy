# API běhu karet (`/beh`) služby jádra PocketComfy

Služba jádra (`server/`, `java -jar pocketcomfy-core-server.jar`, výchozí port 8195, jen 127.0.0.1) spouští karty
appky **stejným kódem jako appka**: web pošle zadání karty jako JSON, služba z něj postaví graf v jádře
(`core/…/beh/StavbaGrafu.kt` — tentýž kód volá `GenerationEngine` appky), zařadí ho do ComfyUI, sleduje průběh
a vrátí jména výstupních souborů.

Všechno je JSON v UTF-8. Chyba zadání = **400** `{ "chyba": "…", "kod": "…" }`, neznámý běh = **404**,
chyba ComfyUI nebo služby = **500** `{ "chyba": "…" }`.

## Nahrání vstupů (rozhodnuto)

Web nahrává fotky, videa i zvuky **přímo do ComfyUI** přes `POST /comfy/upload/image` (proxy spouštěče na
ComfyUI `/upload/image`, pole `image`, `type=input`, **bez** `overwrite` — stejné jméno se nepřepíše, ComfyUI přidá
číslo a web použije jméno z odpovědi `{name, subfolder}`; ComfyUI bere i video a zvuk) a do `/beh` posílá jen
**jména** souborů ve vstupní složce ComfyUI. Služba jádra soubory nepřijímá (žádné `POST /soubory`): nahrání
už spouštěč umí, a jména jsou to samé, co do grafu dosazuje appka. Jméno s `..`, `\`, `:` nebo začínající `/`
služba odmítne (400).

## Cesty

| metoda | cesta | co dělá |
|---|---|---|
| GET | `/karty` | všechny karty, jejich scény, pole scén (typ, hodnoty výčtů, výchozí hodnoty), výchozí `params`, `ovlada` karty |
| GET | `/karty/lory?druh=…&model=…` | LoRA ze serveru podle modelu karty (jako nabídka appky), se spouštěcím slovem |
| POST | `/karty/rozmer` | `{params}` → `{sirka, vyska}` výsledného obrázku karty Obrázek / Storyboard |
| GET / POST | `/nastaveni` | uložené nastavení uživatele (výchozí `params` pro `/beh`, přežije restart) |
| POST | `/beh` | spustí běh karty → **202** a záznam běhu; s polem `retez` celý řetěz úseků |
| GET | `/beh` | `{ "behy": [záznam…] }`, nejnovější první (služba drží posledních 200) |
| GET | `/beh/<id>` | záznam běhu |
| POST | `/beh/<id>/zrusit` | zruší běh (úloha pryč z fronty ComfyUI, běžící se přeruší) → záznam |
| POST | `/beh/overit` | tělo jako `POST /beh`, nic nespustí → `{ok, chyby[], varovani[], vyrabi, uzlu}` (viz níž) |

Starší cesty `/karty/obrazek|video|zvetsit|uprava|storyboard/…` (jen stavba grafu) a `/komfy/…` zůstávají.

### `POST /beh`

```json
{
  "karta": "ANGLE",
  "zadani": { "params": { "seed": 7, "randomSeed": false }, "angleScene": { "azimut": 45 } },
  "vstupy": { "obrazky": ["eva_portret.png"] }
}
```

- `karta` = jméno karty (`Mode.name`): PROJEKT, ALLINONE, TALK, LONG, THREESTEP, IMAGE, H3IMAGE, SBLIST, EDIT,
  ANGLE, RESTORE, FACESWAP, INPAINT, MODEL3D, UPSCALE, MUSIC, DANCE, ANIMATE, LONGMM, SBFILM, SCENAR,
  PREVIS, POHYB, UPRAVA_VIDEA, VYLEPSENI_VIDEA, CHAT. `params.mode` dosadí služba podle karty; `t2i` podle karty,
  pokud ho klient neposlal.
- `zadani` = `ZadaniBehu` (`core/…/beh/ZadaniBehu.kt`): `params` (= `GenParams`), přepínače `t2i`, `sbSpoustece`,
  `talkRefMods` a **nejvýš jedna scéna** z těch, které karta smí (seznam `sceny` v `/karty`).
- `vstupy` = `NahraneSoubory`: `obrazky` (pořadí jako ve scéně), `video`, `hudbaPredloha`, `danceHudba`,
  `animateVideo`, `interpVideo`, `hlasVideo`, `hlasUkazka`, `scailVideo`, `cnVideo`, `berniniVideo`, `rychlostVideo`, `talkZvuky`
  (pořadí = `<Audio N>`), `sbNahravky` (objekt: cesta souboru ve scéně → jméno na serveru).
- `klient_id` (volitelné, 8.13) = id zvolené klientem předem (UUID malými písmeny). Stejný požadavek se stejným
  `klient_id` vrátí už založený běh a druhý nezaloží; `GET /beh/klient/<klient_id>` → záznam běhu, nebo 404. Web tak
  po výpadku spojení zjistí, jestli služba běh přijala, a nikdy ho nespustí dvakrát. Totéž `prompt_id` u `POST /komfy/odeslat`.

**Převod JSON ↔ scény** dělá obecný kodek `core/…/beh/JsonKodek.kt` (Java reflexe, bez pluginu překladače):
klíč = jméno vlastnosti v Kotlinu, chybějící klíč = výchozí hodnota z Kotlinu, výčet = jméno konstanty (text),
`File` = text (u webu jméno nahraného souboru), seznam = pole, mapa = objekt. Podtřída zapečetěného typu nebo
`object` nese `"@typ": "cz.promptlab.h3video.…"`. Neznámá hodnota výčtu nebo chybějící povinné pole = 400
s cestou k poli (`Zadání: $.params.mode: neznámá hodnota …`). Pole bez výchozí hodnoty poznáš v `/karty`
podle `"vychozi": null` u třídy.

### `POST /beh/overit` (ověření bez spuštění)

Stejné tělo jako `POST /beh`. Zadání se převede jako při běhu, zkontroluje proti katalogu 21 režimů
(`core/…/beh/ReceptyKaret.kt`: povinné soubory, jejich druh a pořadí, zadání), ověří se, že vstupní soubory na
serveru leží, a graf se sestaví nanečisto (chybějící uzel nebo model ohlásí stavba). Do ComfyUI se nic neodešle
a předkrok s jazykovým modelem se nespustí. `zastupne: true` dovolí jména `__zastupny__.<přípona>` místo výsledků
dřívějších kroků, které ještě neexistují. Používá to Asistent před potvrzením plánu, viz [ASISTENT.md](ASISTENT.md).

### Záznam běhu (odpověď `POST /beh`, `GET /beh/<id>`)

```json
{
  "id": "3f6c…", "karta": "ANGLE", "vytvoreno": 1764820000000,
  "stav": "BEZI", "postup": 0.42, "poznamka": "Uzel KSampler · 9/20",
  "prompt_id": "a1b2…", "chyba": null,
  "vysledky": [ { "soubor": "angle_00001_.png", "podslozka": "", "typ": "output", "druh": "obrazek", "uzel": "9" } ],
  "texty": [], "seed": 7, "vylepsene_zadani": null
}
```

- `stav`: `CEKA` → `PRIPRAVA` → (`PREDKROK` = návrh záběrů / vylepšení zadání jazykovým modelem) → `FRONTA` →
  `BEZI` → `HOTOVO` | `CHYBA` | `ZRUSENO`.
- `postup` 0–1 (nikdy neklesá); během vzorkování podle websocketu ComfyUI (`progress value/max`).
- `vysledky`: všechny soubory z výstupů uzlů (`typ` = `output`/`temp` pro ComfyUI `/view?type=`),
  `druh` = obrazek / video / zvuk / model / jine. Stáhnout: `/comfy/view?filename=…&subfolder=…&type=…`.
- `texty`: texty náhledových uzlů (např. napsané zadání), `vylepsene_zadani`: co z předkroků šlo do grafu.
- `seed`: seed, se kterým běh opravdu jel (u H3 Image seed scény `h3ImageScene.seed`, při `nahodnySeed` vylosovaný).
- `pocet_kroku` (1 = běžný běh) a `kroky` (`null`, u řetězu pole `{prompt_id, seed, vylepsene_zadani, vysledky}`
  každého úseku; `vysledky` záznamu = poslední úsek).

### Řetěz úseků jedním během (`retez`, A4)

All in One › Prodloužit, Dlouhé video a Long MiniMax › Navázat jako **jeden** běh, stejná pravidla jako appka
(`core/…/beh/RetezUseku.kt`; appka z něj bere výběr latentu Long MiniMax):

```json
{
  "karta": "LONGMM",
  "zadani": { "longMmScene": { "nazev": "Eva", "prompt": "Eva jde po pláži." } },
  "vstupy": { "obrazky": ["eva.png"] },
  "vylepsit": false,
  "retez": [
    { "zadani": { "longMmScene": { "nazev": "Eva", "prompt": "Sedne si do písku." } }, "vylepsit": true },
    { "zadani": { "longMmScene": { "nazev": "Eva", "prompt": "Dívá se na moře." } }, "vstupy": { "obrazky": ["eva.png"] } }
  ]
}
```

- První krok jede, jak ho klient poslal (All in One smí být i z textu nebo obrázku, ne list postavy). Každý další
  krok převezme **video předchozího kroku** (poslední video `typ=output`, kopie se nahraje do vstupní složky jako
  `retez_<jméno>`): All in One musí být `EXTEND` (→ `vstupy.video`), Dlouhé video dostane `zacatek` EXISTING_VIDEO
  a `vstupy.video`, Long MiniMax režim NAVAZANI, `vstupy.video` a `latent` = nejnovější latent téže scény
  (předpona `nazev` scény; cizí latent nikdy — chybí-li, krok skončí chybou).
- `vylepsit: true` = před během kroku přepis zadání stejným kódem jako ✨ v appce: Prodloužit (překlad, POV,
  přepis podle konce a začátku videa — snímky vytáhne `ffmpeg` na PC, jiný program: proměnná `FFMPEG`),
  Long MiniMax navázání (`prepisNavazani`).
- Nejvýš 7 úseků. Krok, který navázat neumí, = 400 `"kod": "retez"` s pořadím kroku (`retez[0]: …`).
- `postup` jde přes celý řetěz (úsek i z n dostane díl i/n…(i+1)/n), `poznamka` začíná „Úsek i ze n“.
  Zrušení zruší rozjetý úsek i další.

### All in One › Reference s dialogem přes Higgs (A4)

`aioScene` s `mode` REFERENCE, `dialogHiggs: true`, `hlasyRef` (`{"1": {"@typ":
"cz.promptlab.h3video.data.VoiceSource$Library", "voiceId": "eva", "voiceName": "Eva"}}`) a `repliky` (`[{key, speakerKey, text, podani, audio?}]`) služba složí
jako appka (`core/…/beh/DialogAio.kt`): replika s `audio` (jméno WAV ve vstupní složce, např. z předkroku
`namluvit`) platí pro svůj text; replika bez něj se před během namluví Higgsem hlasem své reference (Higgs, který
neběží, spustí spouštěč). Délka videa = délka replik (jako karta Dialogy), zvuky jdou do grafu jako `<Audio N>`
v pořadí replik — `vstupy.talkZvuky` posílat netřeba.

### Dialogy a Obrázkový scénář jako film (A5)

Karta TALK bere místo hotového `talkFilm` i scénu webu `talkScene` (TalkScene: `speakers`, `lines`, `sceneNote`,
`prostredi`, `kamera`), karta SCENAR `obrazkovyScenar` (ObrazkovyScenar: `postavy`, `mista`, `sceny`). Popis polí
dává `/karty` (`sceny.talkScene`, `sceny.obrazkovyScenar`). Nahrávka repliky je `audio` = jméno WAV ve vstupní
složce ComfyUI (předkrok `namluvit`), `spokenText` / `spokenVoice` (`lib:<id>`) / `spokenPodani` říkají, k čemu
patří. Služba v běhu nahrávky stáhne, zkontroluje scénu jako appka (`TalkFilm.kontrola`, `ScenarFilm.problem`:
nenamluvená nebo změněná replika = běh skončí chybou s hláškou appky) a převede ji (`core/…/beh/FilmZeSceny.kt` →
`TalkFilm.beh` / `ScenarFilm.beh`, tvar filmu scénáře podle obrázku první scény); do grafu jdou jména ze vstupní
složky. Jméno mimo vstupní složku (`..`, na začátku `/`, `\`, `:`) = 400. `retez` se scénou karty nejde (400).

Film ze storyboardu (`sbFilmScene`): nahrávky replik, které scéna nese se `soubor` = jméno ve vstupní složce
(předkrok `namluvit` se scénou), jdou do grafu samy — `vstupy.sbNahravky` posílat netřeba. `jmenaFotek` smí mít
klíčem jméno fotky ve vstupní složce (`SbFilmScene.jmenoFotky`).

### Příklady zadání podle karet

Výchozí hodnoty všech polí vrací `/karty` (`sceny.<pole>.vychozi`); níž je jen to, co se obvykle mění.

| karta | `zadani` (bez `params`, pokud není třeba) | `vstupy` |
|---|---|---|
| IMAGE | `{"params":{"prompt":"…","zimageModel":"qwen21"}}` (`t2i` doplní služba; id modelů = `T2iModel.id`) | – |
| SBLIST | `{"params":{"prompt":"děj…","zimageModel":"storyboard"}}` — návrh 9 záběrů jazykovým modelem na serveru | – |
| H3IMAGE | `{"h3ImageScene":{"prompt":"…","rezim":"…"}}` | `obrazky` (úprava) |
| THREESTEP | `{"params":{"prompt":"…","seconds":5}}` | `obrazky` (reference, volitelně) |
| ALLINONE | `{"aioScene":{…}}` — šablona balíku se stáhne z ComfyUI (`/h3one/workflow/<sablona>`) | `obrazky`, `video`, `talkZvuky` |
| TALK | `{"talkScene":{…}}` (A5) nebo `{"params":{"prompt":"…","frames":…},"talkRefMods":[]}` nebo `{"talkFilm":{…}}` | `obrazky`, `talkZvuky` / `sbNahravky` |
| LONG | `{"longScene":{…}}` | `obrazky`, `video` |
| EDIT | `{"editScene":{"motor":"QWEN21","prompt":"…"}}` (MiniMax H3 Image: `h3ImageScene`) | `obrazky` |
| ANGLE / RESTORE / FACESWAP | `{"angleScene":{"azimut":45}}` / `{"restoreScene":{…}}` / `{"swapScene":{…}}` | `obrazky` |
| INPAINT | `{"inpaintScene":{"rezim":"…","prompt":"…"}}` | `obrazky` (fotka + maska, viz níž) |
| MODEL3D | `{"model3dScene":{…}}` | `obrazky` |
| UPSCALE | `{"upscaleScene":{"metoda":"CHYTRE"}}` | `obrazky` |
| MUSIC | `{"musicScene":{…}}` | `hudbaPredloha` (předělávka) |
| POHYB / DANCE / ANIMATE | `{"danceScene":{…}}` nebo `{"animateScene":{…}}` | `obrazky`, `danceHudba` / `animateVideo` |
| LONGMM | `{"longMmScene":{…}}` | `obrazky`, `video` (další záběr) |
| UPRAVA_VIDEA | jedna z `scailScene`, `cnScene`, `berniniScene`, `hlasScene`, `rychlostScene` (vše `UpravaScene`) | `scailVideo` / `cnVideo` / `berniniVideo` / `hlasVideo`+`hlasUkazka` / `rychlostVideo`, `obrazky`; Přemalovat a výměna postavy přes H3 (→ All in One) `video` |
| VYLEPSENI_VIDEA | `{"interpScene":{"rezim":"…"}}`; Zplynulit (`ZPLYNULIT`) bez počtu snímků videa (`snimku` ve scéně) projde jen s `nasobek: 2` — vyšší násobek chce `snimku`, `sirka` a `vyska` (předkrok `video-info`), jinak 400 | `interpVideo`; Zvětšit (→ All in One) `video` |
| PREVIS | `{"previsScene":{…}}` | `obrazky` (hloubka + fotky postav) |
| SBFILM | `{"sbFilmScene":{…}}` (hotové zadání úseků) nebo `{"sbHudba":{…}}` | `obrazky` (list + fotky); nahrávky replik ze scény |
| SCENAR | `{"obrazkovyScenar":{…}}` (A5) nebo `{"talkFilm":{…,"scenar":{…}}}` | `obrazky`, `sbNahravky` |
| PROJEKT, CHAT | nic negenerují → 400 | – |

## Předkroky (`/predkroky/…`, balík A2)

Kroky, které appka dělá **před** během a jejichž mezivýsledek si člověk prohlédne nebo upraví, jsou samostatné
cesty. Kód je v jádře (`core/…/beh/PredkrokyObrazu.kt`, `PredkrokyHlasu.kt`, `PredkrokyFilmu.kt`,
`BehKarty.nahled`) a appka volá tentýž kód (`GenerationEngine`, `MainViewModel`). Každý předkrok je úloha:

| metoda | cesta | co dělá |
|---|---|---|
| GET | `/predkroky` | seznam předkroků a jejich vstupů |
| POST | `/predkroky/<nazev>` | spustí předkrok → **202** `{id, druh, stav, postup, poznamka, chyba, vysledek}` |
| GET | `/predkroky/ulohy/<id>` | stav úlohy; `vysledek` je vyplněný ve stavu `HOTOVO` |
| POST | `/predkroky/ulohy/<id>/zrusit` | zruší úlohu |
| GET | `/predkroky/hlasy` | knihovna hlasů Higgs (`{hlasy: [{id, name, …}]}`), synchronně |
| POST | `/predkroky/repliky` | repliky Filmu ze storyboardu podle jádra, synchronně (A5, viz níž) |
| POST | `/predkroky/previs` | Režie scény: jiná sada / šablona záběru, synchronně (A5, viz níž) |
| POST | `/beh/nahled` | = `/predkroky/nahled` |

Stavy jako u běhu (`PREDKROK` → `HOTOVO` / `CHYBA` / `ZRUSENO`). Jména souborů = vstupní složka ComfyUI
(nahrání viz výš). Neznámý předkrok / špatná karta = 400, chyba při práci = úloha ve stavu `CHYBA` s hláškou.

| `nazev` | vstup (JSON) | výsledek | odpovídá v appce |
|---|---|---|---|
| `odstraneni` | `{fotka, maska}` (čistá fotka + maska štětce) | `{fotka, maska, ramecku}` — fotka s červeným rámečkem a maska rámečku (nahrané) | `OdstraneniSoubory` |
| `bubliny` | `{list, repliky: [text…]}` | `{list, zmeneno}` — list bez bublin s replikou (OCR uzel na serveru; bez něj původní) | `SbBublinyServer` |
| `nahravky` | `{nahravky: [{jmeno, telefon}]}` | `{nahravky: [{puvodni, jmeno}]}` — srovnaná hlasitost, telefonní pásmo | `SbTelefon` při nahrání |
| `namluvit` | `{text, model: "higgs"\|"drama", hlas (id z knihovny) \| vzorek (jméno v input, jen Higgs), podani, pokus, jazyk, smer, seed}` | `{jmeno, sekundy, model}` — WAV ve vstupní složce ComfyUI | `namluvHiggs`, Drama v `namluvFrontu` |
| `namluvit` se scénou (A5) | `{sbFilmScene, panel, index}` — replika `index` (od 0) panelu `panel` | `{sbFilmScene, klic, jmeno, sekundy, model, nahravka}` — scéna s nahrávkou zapsanou jako appka (hlas postavy, model repliky, pokus, podání, tagy Higgse / otisk pokynu Dramy, teplota; `soubor` = jméno v input) a prompty přepočítané z paměti | `namluvFrontu` → `ulozit` (`core/…/beh/NamlouvaniFilmu.kt`) |
| `nahled` | `{karta, zadani, vstupy}` jako `/beh` | `{graf, seed, kroky, vylepsene_zadani}` — graf bez spuštění, s vylepšením zadání / návrhem záběrů | krok 3 enginu |
| `navrh-zaberu` | `{sbFilmScene}` s `dej` (fotky postav = jména v input) | `{sbFilmScene}` s navrženými panely | „Vytvořit z děje“ |
| `plan` | `{sbFilmScene, sbNahravky?}` — nahrávky replik = jména ve vstupní složce ComfyUI | `{sbFilmScene, useky, stopy, problemy, chybejici, bezHlasu, strihy, plan, lzePsat}` — délky panelů podle nahrávek, stopy úseků, meze (přesah repliky, místo za poslední replikou), chybějící nahrávky a hlasy, střih uprostřed repliky; bez jazykového modelu | kontroly karty filmu před „Napsat prompty“ (`SbDialogy.upravPanely/planuj/problemy`, `SbStrihyPodleReci`, `SbPlanDialogu.zmraz`) |
| `napsat-prompty` | `{sbFilmScene, krokOd, claude?, sbNahravky?}` (nahrávky replik = jména v input) | `{sbFilmScene, zadaniUseku, zPameti, nalezy}`; s Claudem nejdřív režie celého filmu | „Napsat prompty“ |
| `cteni` | `{sbFilmScene, claude?}` — `storyboard` = jméno listu v input, `zdroj` STORYBOARD / SCENAR (+ `scenar`) | `{sbFilmScene, cteniObrazku, ctenoClaudem, neshoda, rozdily, sbFilmSceneModelem}` — panely ke kontrole a úpravě | „Přečíst“ (`precistSbStoryboard`, `…Claudem`, `precistSbScenar`, `pouzijScenar`) |
| `vylepsit` | `{druh, zadani, …}` — viz níž | `{text}` | tlačítka ✨ Vylepšit mimo stavbu grafu |
| `hlas-vzorek` | `{hlas}` (id z knihovny) | `{hlasVzorek, hlasId}` — původní nahrávka hlasu ve vstupní složce | Změnit hlas → výběr hlasu (`setUpravaHlas`) |
| `video-info` | `{video, slozka?, typ?: input\|output}` | `{sirka, vyska, fps, snimku, sekundy}` (ffprobe na PC; jiný program: proměnná `FFPROBE`) | měření videa v appce |
| `storyboard` | `{zadani, policek: 4\|6\|9, format: "9:16"\|"16:9"\|"1:1", pise?: "claude"\|"mistni", postavy?: [{jmeno, fotka}], seed?}` | `{soubory, list, jmeno, plan, reference, seed, napsal}` — celý storyboard naráz; `soubory` = list ve výstupech, `list` = tentýž ve vstupech, `jmeno` = list s čísly políček pro film, `napsal` = kdo plán opravdu napsal | Film → Nakreslit storyboard → Místně na počítači (`SbMistniRetez`) |
| `storyboard-plan` | `{zadani, policek, format, jmena?, pise?}` | `{plan, napsal}` | náhled plánu |
| `storyboard-prepis` | `{zadani, plan, radky, format, pise?}` — všechny řádky po úpravě | `{plan, napsal, cizi}` — znovu se napíšou jen změněná políčka; `cizi` = postavy, které plán nezná | přepsaná políčka plánu |
| `storyboard-list` | `{plan, format, fotky?, reference?, seed?, sila?}` (fotky: jméno postavy → jméno v input) | jako `storyboard` bez `plan` | kreslení listu, „Nakreslit znovu“ |
| `storyboard-oprava` | `{list, policek, policko, veta, pise?}` | `{soubory, list, jmeno, pred, po, prelozil}` | oprava políčka větou |
| `obsadit-hlasy` | `{sbFilmScene}` | `{sbFilmScene, stitky}` — automatické obsazení hlasů z knihovny | `SbDialogy.sObsazenim` |

`POST /predkroky/repliky {sbFilmScene}` → `{repliky: [{panel, index, klic, kdo, text, podani, model, platna, stav,
nahravka: {jmeno, sekundy, pokus, model, hlas} | null}], mluvci, souhrn}` — rozbor `SbFilmPrepis.repliky`
(`SbNamlouvani.radky`), `platna` = nahrávka platí podle `SbDialogy.platna` (text, hlas, podání, model, tagy a soubor
ve vstupní složce ComfyUI). Služba běží s „emocemi v hlasu“ zapnutými jako výchozí nastavení appky.

`POST /predkroky/previs {previsScene, sada?, sablona?}` → `{previsScene}`: jiná sada (výchozí nábytek sady, šablona
znovu, jinak srovnaná kamera) a/nebo šablona záběru (`PrevisSablona.pouzij`) — `core/…/beh/PredkrokyRezie.kt`, appka
volá totéž. Sady a šablony s rozměry a nábytkem dává `GET /karty` → `nabidky.previs` (`sady: [{id, interier, sirka,
hloubka, vyskaStropu, rozsah, nabytek}]`, `sablony: [{id, postav}]`). Neznámá sada / šablona = 400.

Higgs a Drama 3 běží na PC za spouštěčem (port 8191); adresa Higgsu: přepínač služby `--higgs`
(výchozí `http://127.0.0.1:7860`). Když Higgs neběží, předkrok ho spustí přes spouštěč a počká (nejvýš 5 min).

**Úpravy vstupů v `/beh` dělá služba sama** (jako appka při nahrání), web posílá stejné vstupy jako appka:
- Domalovat → Odstranit předmět: `obrazky` = [čistá fotka, maska štětce] → služba vyrobí fotku s rámečkem a masku;
- Film ze storyboardu se storyboardem: list se před během zbaví bublin s replikou;
- nahrávky replik filmu (`sbNahravky`): srovnaná hlasitost a telefonní pásmo.

**Vícekrokové běhy** (`sbOstreni` = doostření i Regenerovat 2K, `sbPost` = akční střih / titulky / ruchy) `/beh`
umí stejně jako appka (`core/…/beh/VicekrokoveBehy.kt`): části se pošlou a dočkají jedna po druhé (s kontrolou
volné RAM serveru), výsledkem běhu je poslední úloha (spojení / celý film). `postup` ukazuje díl podle části.

### `vylepsit` (balík A3)

Tentýž kód jako tlačítka ✨ v appce (`core/…/beh/VylepseniZadani.kt`). `druh`:

| `druh` | pole | appka |
|---|---|---|
| `h3` | `zadani`, `pomer` („16:9“…), `sekundy`, volitelně `prvniSnimek`, `posledniSnimek` (jména v input), `prelozit` (výchozí ano), `hudba` (výchozí ne = podkresová hudba se z textu vyhodí) | 3 kroky / Rychlé video, All in One (Z textu, Z obrázku, Klíčové snímky), Long MiniMax (první úsek) |
| `reference` | `zadani`, `fotky` (jména v input), `sekundy`, `pomer` | All in One › Reference, 3 kroky s referencemi |
| `navazani` | `zadani` | Long MiniMax › navázání (`prepisNavazani`) |
| `prodlouzeni` | s `video` (zdrojové video, jméno v input): `zadani`, `sekundy` = délka na kartě, volitelně `extraLoras` — celé jako appka (překlad, POV, snímky konce a začátku vytáhne ffmpeg na PC). Bez `video` jako dřív: `sekundy` = délka nové části, volitelně `snimky` (jména v input) | All in One › Prodloužit (`VylepseniTlacitkem.prodlouzeniKarty`) |
| `preklad` | `zadani` → anglicky beze změny obsahu | 🌐 Přeložit (Domalovat, Obrázek, Pohyb…; `prelozPrompty`) |
| `obrazek` | `zadani`, `model` (id modelu karty Obrázek; `storyboard` = rozvést děj Storyboardu) | ✨ u Obrázku a děje Storyboardu (`vylepsiObrazovyPrompt`) |

```json
POST /predkroky/vylepsit
{ "druh": "h3", "zadani": "Eva jde parkem a zamává Tomášovi", "pomer": "9:16", "sekundy": 6 }
→ 202 { "id": "…", "druh": "vylepsit", "stav": "PREDKROK", … }
GET /predkroky/ulohy/<id> → { "stav": "HOTOVO", "vysledek": { "text": "A young woman walks…" } }
```

Snímky videa pro `prodlouzeni` s polem `video` vytáhne služba sama (`ffmpeg` v PATH, jinak proměnná `FFMPEG`);
když ffmpeg chybí nebo server nemá vidoucí projektor, jede přepis jen z textu (jako appka).

### LoRA, rozměr, ovládání a nastavení (A4)

- `GET /karty/lory?druh=uprava&model=QWEN21` (druhy `uprava` + `EditMotor`, `obrazek` + id modelu `zimageModel`,
  `h3image`) → `{druh, model, lory: [{soubor, shoda, spoustec, popis}]}`. Pořadí a třídění jako nabídka
  v appce (`EditLoraSection`): nejdřív `shoda` MATCH (pro model), pak UNKNOWN (neoznačený model — appka je nechá
  potvrdit), nekompatibilní vynechá. Třídí podle metadat souboru (`/view_metadata/loras`) i jména.
  `spoustec` = spouštěcí slovo z metadat (náhradou tabulka H3 LoRA), `popis` = popis od autora.
- **Spouštěcí slova listu** (`sbSpoustece`): když je web nepošle, doplní je jádro samo z metadat zvolených LoRA —
  H3 Image › Storyboard (aktivní LoRA karty) a Storyboard (LoRA modelu listu), jako `makeRunner` appky.
- `POST /karty/rozmer {"params": {"mode": "IMAGE", "zimageModel": "qwen21", "aspect": "LANDSCAPE_16_9",
  "qwen21Dvak": true}}` → `{sirka, vyska}` (= „Vyjde W×H px.“ appky, `ZImageBuilder.rozmery`: Qwen 2.1 ve 2K,
  SenseNova, list Storyboardu). H3 Image a ostatní karty → `null`.
- `GET /karty` → u každé karty `ovlada` (`core/…/data/Modes.kt` `ovladaProKartu`): `rozliseni`, `kroky`
  (kroky, sampler, plánovač), `lora`, `model`, `shift`, `profil`, `pomer`, `neco` (= panel Nastavení vůbec ukázat)
  a `varianty` pro režimy, kde se to liší (`aioScene.mode=UPSCALE`, `scailScene.rezim=POSTAVA,motorPostavy=H3`,
  `longScene.zacatek=EXISTING_VIDEO`). Co je `false`, appka neukazuje, protože to stavitel grafu té karty nebere.
- `GET /nastaveni` → `{params}`; `POST /nastaveni {"params": {"steps": 12, "qwen21Dvak": true}}` uloží uvedená pole
  `GenParams` (hodnota `null` pole smaže; `mode` se neukládá) → `{params}`. Neznámé pole nebo špatná hodnota = 400.
  Při `/beh` (i v každém kroku řetězu) a `/karty/rozmer` se uložené hodnoty doplní do `params` u polí, která požadavek
  neposlal (`prompt` nikdy); poslaná pole mají přednost. Soubor `nastaveni.json` ve složce dat služby
  (přepínač `--data`, výchozí `~/.pocketcomfy/jadro`).
- **Paměť čtení** (`cteni`: list bez pokynu, scénář modelem; 8 + 8 záznamů) je od A4 v `pamet_cteni.json` ve složce
  dat a přežije restart služby.

### Claude Code na PC (volitelné, 8.03)

Čtení listu a scénáře (`cteni`), návrh záběrů a prompty filmu (`navrh-zaberu`, `napsat-prompty` s režií) a hlavy
na listu v `/beh` zkouší napřed Clauda přes spouštěč (`/claude/pis`, adresa odvozená z `--higgs`; spouštěč volá
Claude Code uživatele, `pc/launcher/claude_pis.py`) — stejně jako appka se zapnutým „Storyboard a prompty píše
Claude“. Jestli se Claude použije, rozhoduje pole `"claude"` v požadavku (web ho posílá podle Nastavení); bez pole
platí `ClaudeVolba.vychozi` = vypnuto. `GET /status` vrací `claude: {povolen, vychozi}`. Když Claude nejede, píše
místní model a úloha má `claudeZprava` s důvodem. Úplné vypnutí: přepínač služby `--claude ne`.
Stav na PC: `GET /higgs/claude/stav` → `{nainstalovany, prihlaseny, verze, hlaska, ok}` (starší spouštěče jen `{ok}`).

### Další úpravy zadání v `/beh` (jako `makeRunner` v appce)

- Upravit video › Přemalovat a Vyměnit postavu přes H3 (`scailScene` s `rezim` PREMALOVAT / POSTAVA + `motorPostavy`
  H3) a Vylepšit video › Zvětšit (`interpScene` s `rezim` ZVETSIT) převede služba na `aioScene` sama
  (`core/…/beh/PrevodZadani.kt`); web posílá scénu karty jako dřív.
- Profil modelu: stačí `params.profile` (TURBO, KVALITA…) — služba dosadí hodnoty profilu (`Profile.applyTo`), pole
  poslaná výslovně mají přednost.
- `GET /karty` má navíc `nabidky`: `samplery`, `planovace`, `turbo` (soubor, popis, kroky, shiftVideo), `profily`
  (hodnoty `GenParams` každého profilu).
- Před během se uvolní grafika po Higgsi (spouštěč složí Higgs, který sám spustil) a po načtené Dramě 3, jako engine.
- `postup` v `GET /beh/<id>` během fáze BEZI už jde (websocket služby, krok/kroků samplování: 0,08 + 0,84 × podíl).

## Co z předkroků appky ještě NENÍ v jádře (stav A4, 4. 12.)

Body 1–4 stavu A3 jsou hotové (řetěz úseků `retez`, dialog All in One, předkrok `plan`, paměť čtení na disku).
Zbývá:

1. `video-info` vrací čísla; přepsání polí scény (`videoSnimku`…) dělá web, ne `/beh` sám.
2. Dlouhé video staví všechny své `useky` v jednom grafu (jako appka); `retez` u něj navazuje další celé běhy
   karty na hotové video.
3. Nastavení uživatele platí pro `/beh` a `/karty/rozmer`; předkroky (`/beh/nahled`, `vylepsit`…) ho nečtou.
4. Kroky megapixelů (`MEGAPIXEL_STEPS`) v `/karty` → `nabidky` pořád nejsou.

## Co je v jádře a co zůstalo v appce

V jádře (`cz.promptlab.h3video.beh`): `ZadaniBehu` (vstup běhu), `StavbaGrafu` (výběr a zapojení vylepšovačů,
návrh záběrů storyboardu, kontroly serveru, stavitelé všech karet, kroky a třídy uzlů pro průběh, živý náhled
Qwen 2.1), `UzlyServeru`/`KomfyUzly` (dotazy na `/object_info`, LoRA), `PlatformaBehu` (co dodá platforma),
`BehKarty` (JVM běh: šablona, stavba, fronta, websocket + `/history`, výsledky, zrušení), `KartyBehu` (karta →
scény, `/karty`), `JsonKodek`.

V appce zůstává (`GenerationEngine` = obal): služba na popředí, notifikace, `StateFlow` průběhu s naučenými odhady
času (SharedPreferences), obnova po pádu procesu, nahrání souborů z telefonu (včetně úprav před nahráním výš),
uvolnění grafiky po Higgsi/Dramě, websocket sledování s fázemi podle karet, uložení výsledků do galerie a historie
(vícekrokové běhy filmu jsou od A2 v jádře, `VicekrokoveBehy`). Důvod: všechno je to vázané na Android (Context,
služba, MediaStore, SharedPreferences) nebo na stav obrazovek; přesun by vyžadoval přepsat sledování a nesměl by
změnit chování appky. Server má pro totéž vlastní JVM verzi `BehKarty`.

## Staré cesty `/karty/*`

`POST /karty/obrazek|video|zvetsit|uprava|storyboard/graf` a `POST /karty/storyboard/navrh` zůstávají kvůli
dnešnímu webu se stejnými klíči požadavku i tvarem odpovědi (`graf`, `poznamky`, `seed`, `kroky`, `cfg`, …), ale graf
už staví **jen `StavbaGrafu`** z jádra (`server/…/StareCesty.kt`): karta rozebere JSON do `GenParams`/`ZadaniBehu`,
žádné vlastní rozhodování o vylepšovačích ani encoderech. Proti dřívějšku:

- **Ignorují se** pole, která appka nemá: `flux3PupOdvazany` (7.93: pup FLUX 3 je vždy odvázaný), `flux3Encoder`,
  `pupModel`, `pupMmproj` (model vylepšovače, projektor i encoder vybírá jádro z `/object_info` ComfyUI).
- **Bez vylepšovače** (ComfyUI neodpovídá, chybí uzly llama.cpp nebo model v `models/LLM`) se graf postaví znovu bez
  vylepšení zadání a důvod je v `poznamky` (u ComfyUI navíc poznámka „ComfyUI neodpovídá…“). FLUX 3 pak jede **bez
  pupu** (dřív oficiální pup s překladem — ten appka nepoužívá).
- **Předkroky s jazykovým modelem** staré cesty nedělají: když by byl potřeba, chyba 400 s `"kod": "predkrok"` → `/beh`.
  Od 8.15 (FLUX.2 Klein 9B, ERNIE a Ming-Image odebrány) se `model`/`motor` `klein`, `ernie`, `ming` tiše čte jako
  výchozí model karty (Obrázek i Úprava Qwen 2.1), uložená scéna s motorem `KLEIN`/`MING` jako `QWEN21`,
  Domalovat s `KLEIN` jako `FILL`.
- Rychlé video: délka v celých sekundách (jako appka) a recept z `GenParams` včetně živého náhledu.
- Storyboard: krok 2 dosadí text návrhu místo jazykového modelu a celý list (prompt, kroky, cfg — s LoRA cfg 4 jako
  appka) staví jádro; krok 1 vrací graf z `StavbaGrafu.navrhniList` (model ze serveru, `pupModel` se ignoruje).
- Jiná chyba stavby (např. nevhodná LoRA) = 400 s `"kod": "stavba"`.

Pro nový web používej `/beh`.

## Ověření

- `core` `JsonKodekTest`: všech 26 tříd (GenParams, všechny scény, TalkFilm.Beh, ZadaniBehu, NahraneSoubory)
  tam a zpět se vzorovými hodnotami v každém poli; `{}` = výchozí hodnoty; srozumitelná chyba výčtu.
- `server` `BehTest`: graf z `StavbaGrafu` = graf, který appka stavěla přímým voláním stavitele (Obrázek, Rychlé
  video, Úhel, Oprava, Výměna tváře, Zvětšit ve všech metodách, Hudba, 3D, Dance, Wan Animate, Upravit video
  ×4, Vylepšit video, Úprava Qwen 2.1); HTTP `/beh` spuštění → HOTOVO, zrušení, chyby 400/404, `/karty`.
- Živě proti zkušebnímu ComfyUI `--cpu` (0.46.1): `POST /beh` karta ANGLE s nahranou fotkou → ComfyUI graf
  přijal (validace prošla, „got prompt“) a začal ho počítat.
- `server` `WebKartyBehuTest`: těla z formulářů webu (`pc/webui/testy/karty/`, 6 karet, 20 případů) se dekódují
  jako ve službě, projdou `KartyBehu.chybaZadani` a (kromě All in One bez šablony) postaví graf se všemi
  nahranými soubory; scény, které API u karty nebere, služba odmítne.
- Živě (4. 12., zkušební ComfyUI `--cpu` 8289 + jádro 18196) se vzorovými těly webu: Rychlé video,
  Vylepšit video › Zplynulit, Pohyb postavy › Podle hudby, Upravit video › Podle zadání, Long MiniMax › První záběr
  → ComfyUI graf přijal („got prompt“, `prompt_id`). All in One › Z textu: graf ze šablony došel do validace ComfyUI
  a neprošel jen kvůli chybějící LoRA Turbo v čisté instalaci. Běhy hned zrušené.

## Storyboard na počítači: kdo píše plán

Pole `pise` předkroků `storyboard…` vybírá, kdo napíše plán a přeloží větu opravy: `claude` = Claude Code uživatele na
počítači, `mistni` = místní model (výchozí, i když pole chybí). Server ani jádro volbu nikdy nezmění. Když Claude
nejede (není připojený, došel limit, neodpověděl včas), skončí úloha stavem `CHYBA` s větou pro uživatele a polem
`"nabidni": "mistni"`: klient ukáže tlačítko na přepnutí. Místní model se při `claude` nespouští a nemusí být stažený.
List se kreslí vždy na počítači a vždy celý najednou.

## Požadavky webu

**Stav po A5 (4. 12.):** hotovo i 17–23 — 17 = druh `preklad` (web: „Jen přeložit“, „Přeložit do angličtiny“)
a `obrazek` s modelem `storyboard` (web: „Vylepšit“ děje Storyboardu); 18 = `talkScene` / `obrazkovyScenar` v `/beh`;
19 = `namluvit` se scénou filmu a nahrávky filmu ze vstupní složky v `/beh`; 20 = `/predkroky/repliky`;
21 = `jmenaFotek` podle jména ve vstupní složce; 22 = `nabidky.previs` + `/predkroky/previs`; 23 = web posílá
u `prodlouzeni` jen `video`. Web už nemá žádný stav „čeká na API“ (`CekaNaApi` odstraněno).

**Stav po A4 (4. 12.):** hotovo 1–16. 3 = `retez` v `/beh`; 8 = dialog Higgs v `aioScene` (`/beh` namluví a složí
repliky); 11 = `/karty/lory`; 12 = spouštěče doplní jádro; 13 = `/karty/rozmer`; 14 = `/predkroky/vylepsit` druhy
`preklad` a `obrazek`; 15 = `/nastaveni` + `ovlada` v `/karty`; 16 = `seed` záznamu běhu je seed scény H3 Image.
Zbývá jen kroky megapixelů z bodu 6 (viz „ještě NENÍ“). Text bodů níž popisuje původní požadavek.

Co web (karty přes `/beh`, agent E2) od API potřebuje a dnes nemá. Formuláře jsou hotové; kde API chybí, tlačítko
řekne proč (`CekaNaApi`) a tělo se neposílá. Vzorová těla: `pc/webui/testy/karty/` (test `WebKartyBehuTest`).

1. **Upravit video › Přemalovat a Vyměnit postavu přes MiniMax H3**: appka je staví ze šablony All in One
   (`UpravaScene.doAio` / `doSwapAio` → `aioScene` MASK). `KartyBehu` u `UPRAVA_VIDEA` `aioScene` nepřijme
   (400 „Scéna aioScene nepatří ke kartě…“). Potřeba: karta převede `scailScene` s `rezim` PREMALOVAT / POSTAVA+H3
   na `aioScene` sama (jako appka), nebo přijme `aioScene`.
2. **Vylepšit video › Zvětšit** (SeedVR2 / RTX): appka jede přes `VylepseniScene.doAio()` (`aioScene` UPSCALE);
   `VYLEPSENI_VIDEA` bere jen `interpScene`. Totéž řešení jako bod 1.
3. **Navazování jako jeden běh**: All in One › Prodloužit a Long MiniMax › Navázat jdou dnes po krocích (web pošle
   úsek; výsledek předchozího úseku uživatel vloží jako `sourceVideo` / `zdroj` dalšího). Řetěz úseků (Dlouhé video
   `useky`) jedním `POST /beh` API zatím neumí.
4. **Vylepšovače videa** (tlačítko „Vylepšit zadání“ u Rychlého videa, All in One, Long MiniMax;
   `prepisNavazani`, `prepisProdlouzeni`): cesta typu `/predkroky/vylepsit {karta, zadani}` → `{zadani}`, ať web
   ukáže vylepšený text a „Vrátit původní“ jako appka. Do té doby je tlačítko vypnuté s vysvětlením.
5. **Profily modelu** (`Profile.applyTo`: Turbo / Kvalita / V2 / Singularity / Fast nastaví kroky, shift, LoRA…):
   web posílá jen `params.profile`; jádro předvolbu na `GenParams` neaplikuje, ostatní pole zůstanou na výchozích
   hodnotách `GenParams`, ne na hodnotách profilu. Potřeba: aplikovat profil na serveru.
6. **Nabídky v `/karty`**: seznam samplerů, plánovačů, kroků megapixelů a vah Turbo (`TURBO.KNOWN`) web dnes drží
   jako kopii; lepší z `/karty`.
7. **Rozměry a délka videa**: `videoSnimku`, `snimku`, `videoSirka`… měří prohlížeč (počet snímků odhaduje z 30 fps).
   Server by měl vstupní video změřit sám (ffprobe) a pole scény přepsat.
8. **Dialog přes Higgs v All in One › Reference** (`dialogHiggs`, `hlasyRef`, `repliky`): namlouvání je předkrok
   `namluvit`, ale složení replik do `aioScene` (pořadí `<Audio N>`, délky) dělá appka — web volbu ukáže a odeslání
   blokuje.
9. **Živý průběh `/beh`**: jádro posílá do ComfyUI s vlastním `client_id`, web proto procenta z websocketu nemá a
   bere jen fronta/hotovo z `/queue` a `/history`. Stačilo by `postup` (0–1) v `GET /beh/<id>` i během fáze BEZI.
10. **Knihovna hlasů** pro Změnit hlas: web čte `/higgs/voices` a původní nahrávku `/higgs/voices/<id>/reference`
    (spouštěč) a sám ji nahraje do ComfyUI; `/predkroky/hlasy` dává jen seznam. Cesta, která vybraný hlas rovnou
    připraví jako `hlasVzorek`, by web zjednodušila.

Obrázkové a ostatní karty (agent E1; vzory `pc/webui/testy/karty/*.json` s polem `karta`, test `KartyWebuTest`):

11. **Rozdělení LoRA podle modelu**: web třídí seznam LoRA pro Obrázek, Úpravu, Storyboard a Domalovat jen podle
    jména souboru (port `EditLoras.classify` / `H3ImageLoras`). Appka bere i metadata safetensors; cesta
    `/karty/lory?model=…` (nebo pole v `/karty`) se seznamem kompatibilních LoRA by kopii odstranila.
12. **Spouštěcí slova LoRA** (`sbSpoustece`, trigger do zadání): appka je doplní z metadat LoRA; web je nemá a
    Storyboard je neposílá. Ať je doplní jádro samo podle zvolené LoRA.
13. **Rozměr výsledku obrázku**: „Vyjde W×H px“ web počítá jen tam, kde zná tabulku (Qwen, Flux, H3 Image).
    U 2K Qwenu a SenseNovy rozměr závisí na kódu jádra — pole `rozmer` v odpovědi `POST /beh/nahled`
    (nebo cesta `/karty/rozmer`) by ho dalo všem kartám.
14. **Okamžitý přepis zadání** (tlačítko „🌐 Přeložit“ u Domalovat a Obrázku, „Vylepšit“ u děje Storyboardu):
    appka text v poli přepíše hned. Stejná cesta jako bod 4 (`/predkroky/vylepsit` / `/predkroky/prelozit`);
    tlačítka jsou na webu připravená a vypnutá (`VYLEPSENI_DEJE` ve stranky/Storyboard.tsx).
15. **Skryté volby z Nastavení appky** (výchozí motor úprav, doplňkový přepisovač, velikost plátna…): web posílá
    jen pole formuláře, zbytek jsou výchozí hodnoty `GenParams`, ne uložené nastavení uživatele.
16. **Seed u H3 Image**: záznam běhu vrací `seed` z `params`; scéna `h3ImageScene` má vlastní seed. Pro „Znovu s úpravou“
    s náhodným seedem by web potřeboval skutečně použitý seed scény.

Vícekrokové karty a vylepšení (agent E3, 4. 12.; tlačítko „Vylepšit zadání“ u Rychlého videa, All in One a Long MiniMax
už jde přes `/predkroky/vylepsit`, formuláře Dialogy, Film ze storyboardu, Obrázkový scénář a Režie scény
jsou ve webu; vzory `pc/webui/testy/karty/{sbfilm,previs,dialogy,scenar}.json`, testy `WebKartyBehuTest`,
`WebScenyDialoguTest`):

17. **Doslovný překlad** („Jen přeložit“ u tlačítka Vylepšit, „Přeložit do angličtiny“ / „Přeložit vše do angličtiny“
    u karet s podobou PREKLAD: Domalovat, Oprava fotky, Upravit video, Pohyb postavy, Režie scény, styl Hudby, List
    postavy, Dlouhé video): `/predkroky/vylepsit` nemá druh `preklad` (appka: `VylepseniTlacitkem` / překlad bez
    doplňování). Web má hotové `TlacitkoPrekladu` a „Jen přeložit“ ve `ui/VylepsitZadani.tsx`; zapne je
    `PREKLAD_V_API = true`, až druh `preklad {zadani} → {text}` bude. Do té doby se neukazují. Stejně „Vylepšit děj“
    Storyboardu (druh `dej`, bod 14).
18. **Dialogy a Obrázkový scénář jako film**: `/beh` u karet TALK a SCENAR bere jen hotový `talkFilm` (TalkFilm.Beh),
    který počítá appka (`TalkFilm.beh(scene, params)`, `ScenarFilm.beh(scenar, params, rozmery)`). Web posílá
    `talkScene` / `obrazkovyScenar` (TalkScene / ObrazkovyScenar podle JsonKodek, vzory dialogy.json a scenar.json) —
    služba by je měla převést sama (jako `PrevodZadani`) a nahrávky replik (`Line.audio` = jméno ve vstupní složce
    ComfyUI z předkroku `namluvit`) nejdřív stáhnout, protože `TalkScene.hlasPlati` chce `audio.exists()` na disku
    služby. `WebScenyDialoguTest` ověřuje, že po stažení nahrávek z webové scény vyjde graf se všemi soubory. Do té
    doby je odeslání v obou kartách zablokované (`CekaNaApi`), namlouvání, přehrání a „Namluvit znovu“ fungují.
19. **Nahrávky replik Filmu ze storyboardu** (`sbFilmScene.nahravky`, kód `SbDialogy.zakoduj` se `soubor` = jméno
    v input + `vstupy.sbNahravky`): `SbDialogy.platna`/`planuj` hledá soubor na disku služby (bod 3 „ještě NENÍ“) a
    u Dramy porovnává otisk pokynu (`otiskDramy(dramaSmer)`), který web neumí spočítat. Potřeba: předkrok
    `namluvit` s `{sbFilmScene, panel, replika}` → vrátí scénu s nahrávkou zapsanou jako appka (model, hlas, tagy,
    teplota, pokus), a `planuj` ve službě bere nahrávky ze vstupní složky ComfyUI.
20. **Seznam replik filmu**: web pro zobrazení rozebírá pole `repliky` panelu jednoduchým rozdělením
    (`replikyPanelu` ve stranky/FilmStoryboard.tsx); přesný rozbor (`SbFilmPrepis.repliky`, mluvčí, vypravěč,
    popisné štítky) má jen jádro. Cesta `POST /predkroky/repliky {sbFilmScene}` → `[{panel, index, kdo, text, podani,
    model, platna}]` by kopii odstranila.
21. **Jména fotek postav filmu** (`sbFilmScene.jmenaFotek`): klíčem je `File.absolutePath` souboru na straně služby,
    web ho neumí sestavit z jména v input. Potřeba: klíč podle jména v input (nebo pole `jmeno` u `postavy`).
22. **Režie scény – sady a šablony**: nábytek sady (`PrevisSada.nabytek()`) a rozměry dává `/karty` jen pro výchozí
    Obývák (`sceny.previsScene.vychozi`). Pro ostatní sady (Kancelář, Kuchyň, Kavárna, Studio, Ulice, Les) a šablony
    (`PrevisSablona`) je potřeba `GET /predkroky/previs-sada?sada=…` (kusy, šířka, hloubka, interiér) a hotové
    šablony scén. Web nabízí jen Obývák (rozměry 6 × 5 m jsou kopie z Previs.kt) a půdorys bez náhledu hloubky
    (`previs-nahled` z Blenderu by šel ukázat před během).
23. **Snímky pro vylepšení prodloužení**: u druhu `prodlouzeni` web snímky konce a začátku zdrojového videa vytahuje
    v prohlížeči (canvas) a nahrává jako PNG. Pohodlnější by bylo `video` (jméno v input) a snímky ve službě (ffmpeg).
