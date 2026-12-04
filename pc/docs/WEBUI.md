# Webové rozhraní PocketComfy na PC (návrh, 19. 10. 2026)

Zadání uživatele: vedle mobilní appky i vlastní web UI v prohlížeči na PC, stejný server; vycházet ze session

## Klíčové rozhodnutí: jedno jádro karet, dva klienti

Logika karet (56 stavitelů grafů v `comfy/*Builder.kt`, čtení storyboardu, plán úseků, kontrola zadání,
obsazení hlasů, překlady, slovník EN) je ~30 k řádků Kotlinu v appce. Přepsat ji do JS/Pythonu = dvojí údržba.

**Varianta J (doporučená): jádro v Kotlinu/JVM jako služba serveru.**
- Z appky se vyčlení modul `pocketcomfy-core` (čistý Kotlin, bez Androidu): stavitelé, data, kontroly, slovník.
  Dnes 12 stavitelů sahá na `Context`/`R.raw` (šablony) a `Bitmap` — nahradí se rozhraním `Zdroje`
  (šablony jako soubory, obrázky přes `java.awt`/ByteArray). `org.json` je i na JVM.
- Modul se zkompiluje do jednoho JAR (`pocketcomfy-core.jar`) a server ho spouští jako proces s HTTP API
  (`POST /karty/<karta>/graf` → JSON grafu pro ComfyUI, `/karty/<karta>/kontrola`, `/storyboard/precti`…).
  Android appka používá modul přímo (stejný kód), web UI přes HTTP.
- Vyžaduje JRE na PC (instalátor stáhne Temurin 21 JRE, ~50 MB).

Alternativy: Kotlin Multiplatform → JS (větší refaktor, jiný runtime v prohlížeči), nebo přepis do Pythonu (ne).

## Architektura

```
prohlížeč (React, PocketComfy design)  ─┐
                                        ├─ pocketcomfy_server (aiohttp, jeden proces, port 8197; 8190/8191 jen pro starší appky)
Android appka ──────────────────────────┘      ├─ core (JVM, grafy karet)
                                                ├─ ComfyUI headless (8188)
                                                ├─ Higgs Audio Studio (podproces na vyžádání), hlasy, Drama 3, Chat, Diktát (/higgs/*)
                                                └─ fronta, historie, galerie (soubory output/)
```

Web UI a appka sdílejí i „stav karty“ (uložená zadání, knihovna postav, hlasy): server je drží ve své DB
(SQLite, žádný Postgres) — začneme bez sdílení, každý klient má svůj stav, sdílení ve 2. kroku.

## Design PocketComfy (z appky, motiv Šalvěj)

| token | hodnota |
|---|---|
| pozadí | `#121614` |
| plocha 1 / 2 | `#1A201D` / `#151A17` |
| obrys | `#2B332F` |
| primární / akcent | `#9BD1B0` / `#B7E3C8` (text na akcentu `#0F1D15`) |
| text hi / mid / low | `#ECF1EE` / `#B1BDB6` / `#8A968F` |
| stavy | ok `#4ADE80`, varování `#FFB86B` |
| písma | nadpisy Unbounded 600, text Manrope 400–700, kód JetBrains Mono 500 (OFL, v appce `res/font`) |
| tvar | karty 16 px, pilulky 50 %, jemné přechody (`Surface2→Surface1`), žádné vysvětlivky v UI |

Motivy appky (7) jde převzít jako CSS proměnné; „Šalvěj“ výchozí.

## Rozsah první verze webu (odhad 3–4 týdny po jádru)

1. Hlavička se stavem serveru (ComfyUI / Higgs / grafika) a verzí serveru.
2. Karty: Obrázek (Qwen 2.1, FLUX 3 s vylepšovačem a LoRA), Film ze storyboardu, Dialogy, Zvětšit — zbytek postupně.
3. Průběh (websocket z ComfyUI přes server, karta Vylepšené zadání / náhled jako v appce 6.95).
4. Galerie z `output/` (obrázky, videa, přehrávání, stažení, smazání).
5. Nastavení serveru (modely z manifestu — co chybí, stáhnout; aktualizace ComfyUI na nový pin).

Pořadí prací: (1) instalátor dokončit a ověřit → (2) `pocketcomfy-core` z appky (největší kus, 2–3 týdny) →
(3) FastAPI server s jedním portem → (4) web UI.

## Stav webu (`webui/`, 19. 10. 2026)

React 19 + Vite 8 + TypeScript + Tailwind 4 (`@tailwindcss/vite`), TanStack Query, lucide-react, react-router 8;
žádné další UI knihovny. Písma appky (OFL) jsou v `webui/public/pisma/` i s licencí.

**Spuštění (vývoj):** běžící ComfyUI (8188) a služba jádra (`pocketcomfy-core-server.jar --port 8195`), pak
`cd webui && npm install && npm run dev` → `http://localhost:5190`. Vite proxy: `/core` → jádro, `/comfy` →
ComfyUI včetně websocketu (adresy jdou přebít proměnnými `POCKETCOMFY_CORE`, `POCKETCOMFY_COMFY`).
Proxy přepisuje hlavičku `Origin` na adresu ComfyUI — ComfyUI cizí Origin odmítá 403 (websocket i POST).

**Build:** `npm run build` → `webui/dist/` (statické soubory). `npm run lint` = oxlint. `npm run snimky [-- --generovat]` =
snímky stránek Playwrightem do `webui/snimky/` (mimo git).

**Ostrý provoz (od 19. 10. 2026):** web servíruje `launcher/pocketcomfy_server.py` na jednom portu (8197) z `<Root>\jadro\web`
(kopie `webui/dist` přes `install/sestav_artefakty.ps1` + `install.ps1 -JenJadro`) a sám dělá proxy `/core` → jádro (8195)
a `/comfy` → ComfyUI (8188) včetně websocketu a přepisu `Origin`; cesty bez tečky vrací `index.html` (SPA). Web tedy běží
beze změny kódu jak pod Vite (5190), tak pod serverem (8197). Spouštěč nahrazuje FastAPI z původního návrhu — je to
aiohttp z prostředí ComfyUI, žádná závislost navíc.

**Hotovo:** hlavička se stavem ComfyUI a verzí; karta Obrázek (zadání, model, poměr, kroky/cfg, seed, LoRA
ručně, vylepšovače FLUX 3 / Qwen 2.1); Průběh (kruh, krok/celkem, čas, živý náhled z binárních rámců
websocketu, karta Vylepšené zadání z uzlu `PreviewAny`, Zrušit, výsledek z `/history`); Galerie z historie
(mřížka, detail, stažení, klávesy); Nastavení (údaje ze `/status`); **Modely** (`/sprava-modelu`, nad API
spouštěče `/modely` — viz docs/MODELY.md; ve vývoji proxy `/modely` → `POCKETCOMFY_SERVER`, výchozí 8199).

**Pasti websocketu ComfyUI:** jedno sdílené spojení na appku (`src/api/wsComfy.ts`) — dva sockety se stejným
`clientId` těsně po sobě (React StrictMode) ComfyUI při úklidu prvního odstraní z mapy i ten druhý a zprávy
`progress`/`executed` se ztratí.

**Pro čerstvou instalaci (23. 10. 2026):**
- **První spuštění:** když není vybraná žádná karta modelů a nic není na disku, Obrázek i Video místo formuláře ukáže
  „Nejdřív si stáhni modely“ s jedním tlačítkem na stránku Modely (Studio.tsx, `prvniSpusteni`).
- **Kontrola modelů před odesláním:** `odeslat.ts` po sestavení grafu volá `POST /modely/kontrola`; chybí-li soubory, graf
  se NEodešle a pod polem zadání je panel „Pro tuto kartu chybí modely (X GB)“ se seznamem, tlačítkem Stáhnout a odkazem
  na Modely (ui/ChybiModely.tsx). Stahovač vypnutý/nedostupný = graf jde bez kontroly. Platí pro Obrázek, Video i „Znovu“.
- **Služby na stránce Modely:** Higgs, Whisper, Seed-VC se stahují tlačítkem; Blender (zdroj typu url) má „Stáhnout ručně“
  a cílovou složku (stahovač vrací `rucne`).
- **Nastavení:** Připojení appky — adresy z `GET /api/nastaveni` (IP v tailnetu a v domácí síti = rozhraní výchozí cesty,
  ne VPN/WSL), web je ukazuje bez přípony (appka pozná server PocketComfy dotazem `/status` a `/comfy` doplní sama; zkopírovanou příponu usekne),
  návod „appka → Nastavení → Server ComfyUI“; když server poslouchá jen na 127.0.0.1 a `tailscale serve` port nevystavuje,
  návod na `install/autostart.ps1 -Tailscale`. Tokeny HF/Civitai: `POST /api/nastaveni/tokeny` (jen z 127.0.0.1/::1 —
  sem patří i `tailscale serve` —, Origin = vlastní stránka, tělo JSON; HF token se ověří `whoami-v2`, 401 = odmítnuto),
  zápis do configu atomicky; server tokeny nikdy nevrací, jen ano/ne a odkud (config / prostředí / huggingface-cli).
- **Hlavička:** stav ComfyUI / jádra / Hlasů z `/status` spouštěče (na ≥ xl každá služba zvlášť, jinak souhrn); Higgs
  vypnutý = šedá „spustí se při potřebě“, ne chyba. Klik vede do Nastavení. Od serveru 0.5 je `sluzby.higgs` přímo
  Higgs Audio Studio (port `higgs.port` = port Studia, `zije` = Studio odpovídá) a `/status` má navíc
  `higgs.spoustec` (`vestaveny`/`proxy`) a `kompatibilni_porty` (`{název: {port, bezi}}`); `/sluzby/higgs/start|stop`
  zapíná a vypíná Studio stejně jako `/higgs/start|stop`.
- **LoRA:** pole názvu napovídá soubory z `/comfy/object_info/LoraLoader` (datalist), vlastní název jde napsat dál.
- **`/core/status` přes spouštěč** vrací ve `zdroje` jen název složky (proxy cestu zkrátí), web ji neukazuje.
- Snímky stavů: `node skripty/snimky_server.mjs server` proti spouštěči s prázdnou složkou modelů → `snimky/server/`.

**Co chybí:**
- další karty (Film ze storyboardu, Dialogy, Zvětšit) čekají na API jádra; volby `qwen21Dvak`/`qwen21Detailer`
  jádro bere, web je zatím neposílá;
- Blender stahovač neumí (zip z blender.org) — jen ruční stažení;
- `/status` spouštěče má v `sluzby.*.prikaz` absolutní cesty (jen pro správce na PC; ven se server nevystavuje bez Tailscale).

## Design a vzhledy (4. 12. 2026)

Web má působit jako tatáž appka: stejné vzhledy, písma, tvary, karty, skupiny i texty. Co se dá, se **nepřepisuje ručně,
ale generuje z kódu appky** — `npm run z-appky` (skript `webui/skripty/z_appky.mjs`) přečte Kotlin a zapíše:

| zdroj v appce | vygenerováno ve webu |
|---|---|
| `app/…/ui/theme/Theme.kt` (enum `Motiv`, 7 vzhledů) | `src/vzhled/motivy.gen.css` (proměnné na `<html data-vzhled="…">`), `src/vzhled/motivy.gen.ts` (data pro výběr) |
| `core/…/data/Modes.kt` (enum `Mode` + `Skupina`) | `src/karty/kartyAppky.gen.ts` (karty s názvy, krátkými názvy, popisy; skupiny v pořadí appky) |
| `core/…/data/Slovnik*.kt` (anglický slovník appky) | `src/i18n/slovnikAppky.gen.json` |

Vygenerované soubory jsou v gitu (build je nepotřebuje přegenerovat, veřejná verze bez Kotlinu funguje). Po změně
v appce: `npm run z-appky`; `npm run z-appky -- --kontrola` skončí kódem 1, když je web zastaralý.

**Vzhledy.** Výběr v Nastavení → Vzhled (vzorky jako v appce), uloží se v `localStorage` (`pocketcomfy.vzhled`),
výchozí je výchozí vzhled appky (`Motiv.VYCHOZI` = Šalvěj). Přepnutí jen změní atribut `data-vzhled` na `<html>`, barvy
přepne CSS; malý skript v `index.html` ho nastaví před vykreslením (žádné probliknutí). Kód: `src/vzhled/index.ts`
(`useVzhled`, `nastavVzhled`). Záře v pozadí (Aurora, Neon, Smaragd, Nebula) jako `pozadiAplikace` v appce.

**Proměnné a třídy (jediné povolené barvy ve stránkách):**
- Tailwind (`@theme` v `src/index.css`): `pozadi`, `plocha1` / `plocha2` (Surface1/2), `plocha3` (najetí myší, dopočítané),
  `obrys`, `primarni` (rámečky, posuvníky, ikony), `akcent` (odkazy a zvýrazněný text — v appce Cyan; primární barva nemá
  u všech vzhledů kontrast 4,5 : 1 jako text), `hi` / `mid` / `low` (text), `na-akcentu`, `popisek`, pevné `ok`,
  `varovani`, `chyba` (jako appka), `zavoj` / `na-zavoji` (tmavý závoj a bílé písmo přes fotky a videa, ve všech vzhledech
  stejné). Písma `font-nadpis` (Unbounded), `font-text` (Manrope), `font-kod` (JetBrains Mono) — vzhled Původní má
  systémová písma jako v appce. Zaoblení `rounded-karta` 18, `rounded-tlacitko` 16, `rounded-vyber` 14, `rounded-polozka` 12.
- `.vypln-cta` — hlavní tlačítko a vybraná záložka/skupina (appka: `AccentBrush` = přechod `cta` vzhledu + `naAkcentu`).
  Kde by bílé písmo na části přechodu nemělo 4,5 : 1, položí generátor přes přechod nejslabší tmavou clonu
  (Aurora 0,02, Nebula 0,03, Původní 0,39 — u Původní má bílé písmo na azurovém konci přechodu v appce jen 1,8 : 1).
  Vypnuté: `disabled:bg-none disabled:bg-obrys disabled:text-low`.
- `.nadpis-sekce` — nadpis sekce panelu (`Popisek`): u vzhledů Aurora, Neon, Smaragd, Nebula mono verzálky v barvě
  popisků vzhledu, u ostatních polotučná věta (appka: `nadpisSekceStyl`). `.pilulka-vybrana` = vybraná `Pill` appky.
- Barvy jako `#hex`, `text-white`, `bg-black` ve stránkách ne. Výjimka: vzorky vzhledů v Nastavení kreslí barvy
  vzhledu, který představují (data z `motivy.gen.ts`).

**Navigace jako appka.** Hlavní stránky jako spodní lišta appky: **Tvořit** (naposledy otevřená karta), Galerie, Modely,
Nastavení; na telefonu lišta dole. Na stránce karty nahoře dvě patra (`ui/NavigaceKaret.tsx`, appka `ModeTabs`):
skupiny (Projekt, Video, Obrázek, Zvuk, 3D, Chat) a pod nimi karty skupiny (krátké názvy appky); skupina s jednou kartou
druhé patro nemá; po návratu do skupiny se otevře poslední karta té skupiny. Na telefonu pás karet roluje (pravý okraj
se vytrácí), na širším okně se zalomí. Nastavení → **Karty v aplikaci** skrývá karty jako appka (ukládá se, co je
skryté; poslední viditelnou skrýt nejde; otevřená karta má záložku vždy; `src/karty/skryte.ts`). Volby uvnitř karet
(druhá úroveň v appce) web zatím neskrývá.

**Kostra stránky karty a jak přidat kartu.** Každá karta appky má adresu (`src/karty/karty.ts`, záznam `CESTY` — když
appka přidá kartu, TypeScript ohlásí chybějící adresu). Karty, které appka nenabízí (Dlouhé video, Dance, Wan Animate,
H3 Image), přesměrují na náhradní kartu jako v appce. Stránku dělá `stranky/Studio.tsx`: výběr karty, vlevo panel
nastavení (na telefonu sbalený pod polem), vpravo pole zadání s tlačítkem Generovat a pod ním moje úlohy (průběh,
výsledek). Formulář karty:
1. napiš `FormularX({ ramec, podPolem })` ve `stranky/` (vzor `Obrazek.tsx`): vrací
   `ramec({ pole: <PoleZadani …/>, nastaveni: <Sekce nazev={t("…")}>…</Sekce>, souhrn: "…" })`, `podPolem`
   předej do `PoleZadani` (prop `pod`);
2. přidej ho do `FORMULARE` v `src/karty/registr.tsx` pod id karty z appky (`TALK: FormularDialogy`).

Dokud karta formulář nemá, ukazuje stejnou kostru s větou „připravuje se“ a vypnutým Generovat (`stranky/PripravujeSe.tsx`).
Adresy karet se nesmí krýt s API spouštěče na stejném původu (`/core`, `/comfy`, `/higgs`, `/studio`, `/modely`,
`/galerie/…`, `/sluzby/…`, `/status`, `/api/…`, `/spoustec/…`, `/ws`) — nové API dávat pod `/api/`.

**Čeština a angličtina.** `t("česká věta")` hledá překlad nejdřív ve webovém `src/i18n/en.ts`, pak ve slovníku appky
(`slovnikAppky.gen.json`, ~190 kB, načítá se zvlášť až pro angličtinu). Názvy karet, skupin a vzhledů se tak přeloží
stejně jako v appce bez práce navíc (`t(karta.title)`). Webové texty, které appka nemá, patří do `en.ts`. Pojistka
`npm run preklady` bere za přeložené i klíče ze slovníku appky; vygenerované soubory `*.gen.ts` přeskakuje. Klíče appky
s `%d` / `%s` web jako šablony nepoužívá (web má `{jmeno}`).

**Kontrola vzhledu:** `node skripty/snimky_vzhledy.mjs [--jen SALVEJ,AURORA] [--stranky /obrazek] [--bez-snimku]`
(web na `POCKETCOMFY_WEB`, výchozí `http://127.0.0.1:5190`; Google Chrome přes `channel: "chrome"`; v Git Bash
`MSYS_NO_PATHCONV=1`): každá stránka × 7 vzhledů × CS/EN × desktop 1440 / telefon 390 do `snimky/vzhledy/`, k tomu
automatická kontrola useknutého textu, posuvu za okraj a kontrastu textu proti skutečnému pozadí (WCAG AA 4,5 : 1,
velký text 3 : 1; vypnuté prvky se nepočítají, pulzující „načítá se“ se měří v plné síle); nálezy v
`snimky/vzhledy/nalezy.txt`. Bez spouštěče stačí Vite s mrtvými proxy
(`POCKETCOMFY_CORE=http://127.0.0.1:9 POCKETCOMFY_COMFY=… POCKETCOMFY_SERVER=… npx vite --port 5190`) — stránky ukážou
stavy „nedostupné“; výstupy ComfyUI skript nahradí šedou plochou.
