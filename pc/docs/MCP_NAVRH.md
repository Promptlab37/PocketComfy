# Návrh: PocketComfy jako MCP server

Podklad: `MCP_RESERSE.md`. Kód je v `pc/launcher/mcp_pocketcomfy.py`.

## Princip

- MCP **nestaví grafy a nesahá na ComfyUI napřímo**. Volá veřejné HTTP API serveru PocketComfy (port 8197)
  stejně jako web (`pc/webui/src/api/*.ts`):
  - `/core/karty`, `/core/beh`, `/core/predkroky/*` (jádro, stejný kód jako appka);
  - `/galerie/*`;
  - `/comfy/upload/image`, `/comfy/view`;
  - `/higgs/chat/*`.
- Všechno, co umí web, jde i přes MCP, protože web nemá jinou cestu než tohle API. Všech 26 karet jádra se
  spouští jedním obecným nástrojem. Karta a scéna jsou parametry, schéma polí vrátí `describe_card`.
- Dva transporty, jeden kód:
  - **stdio**: `python mcp_pocketcomfy.py --server http://127.0.0.1:8197 [--token …]`. MCP běží u klienta
    (i na jiném PC v tailnetu) a volá server přes HTTP;
  - **Streamable HTTP** na samotném serveru: `http://<pc>:8197/mcp`. Bezstavové; odpověď jde jako SSE, aby mohl
    chodit průběh dlouhého čekání (oficiální SDK, most aiohttp ↔ ASGI v `AsgiMost`). Ochrana stejná
    jako u citlivých akcí serveru (Host a Origin kontroluje middleware `zabezpeceni.py`), přístup jen z prohlížeče
    na tomto PC nebo s přístupovým tokenem (`X-PocketComfy-Token: …` nebo `Authorization: Bearer …`).

## Nástroje (18)

Pořadí v seznamu je pevné. Popisy jsou anglicky (pro modely). Anotace: R = readOnly, D = destructive,
I = idempotent; všechny mají `openWorld: false`.

| nástroj | co dělá | API | anotace |
|---|---|---|---|
| `get_status` | Je PC/ComfyUI/jádro živé, fronta ComfyUI, rozjeté běhy, stahování modelů | `/status`, `/comfy/queue`, `/core/beh` | R I |
| `list_cards` | Karty (id, název, scény, předkroky, co ovládají, typické vstupy) | `/core/karty` | R I |
| `describe_card` | Pole `params` a scén karty: typ, výchozí hodnota, výčty; `detail` = jedna scéna celá | `/core/karty` | R I |
| `list_options` | Nabídky: `voices`, `characters` (RefMod), `loras` (podle druhu a modelu), `samplers`/`profiles`/`schedulers`, `previs`, `settings` (uložené výchozí params), `steps` (seznam předkroků) | `/core/predkroky/hlasy`, `/comfy/minimax_h3/refmods`, `/core/karty/lory`, `/core/karty`, `/core/nastaveni`, `/core/predkroky` | R I |
| `upload_file` | Nahraje fotku, video nebo zvuk do vstupní složky ComfyUI a vrátí jméno pro `inputs` / scénu. stdio: `path` (soubor u klienta) nebo `data_base64`; HTTP: jen `data_base64` | `/comfy/upload/image` | – |
| `create_draft` | Koncept vícekrokové karty (karta + scéna + params + inputs) → `draft_id` | (MCP, disk) | – |
| `get_draft` | Koncept: `summary` (panely, repliky, nahrávky, prompty zkrácené) nebo `full` (celá scéna JSON); bez id = seznam konceptů | (MCP) | R I |
| `update_draft` | Úprava konceptu: `set` [{path, value}] (cesta `panely[2].repliky[0]`), `remove`, `replace_scene`, `params`, `inputs` | (MCP) | I |
| `run_step` | Předkrok karty (`cteni`, `navrh-zaberu`, `obsadit-hlasy`, `namluvit`, `plan`, `napsat-prompty`, `vylepsit`, `nahled`, `bubliny`, `odstraneni`, `nahravky`, `video-info`, `hlas-vzorek`, synchronní `repliky`, `previs`). S `draft_id` vezme scénu z konceptu a výsledek do něj zapíše. Krátké čekání (výchozí 25 s) s průběhem | `/core/predkroky/*` | – |
| `start_job` | Spustí kartu: `card` + `task` (params + jedna scéna) + `inputs`, nebo `draft_id`; volitelně `chain` (řetěz úseků). Výchozí čekání 0 s → hned vrátí `job_id` | `POST /core/beh` | – |
| `get_job` | Stav běhu, předkroku nebo chatu podle id. Volitelné čekání do 55 s s průběhem. Hotový běh vrátí výsledky (soubor, druh, adresa) a u obrázků zmenšený náhled | `/core/beh/<id>`, `/core/predkroky/ulohy/<id>` | R I |
| `list_jobs` | Poslední běhy (stav, karta, výsledky) | `/core/beh` | R I |
| `cancel_job` | Zruší běh nebo předkrok (z fronty ComfyUI pryč, běžící přeruší) | `…/zrusit` | D |
| `list_outputs` | Galerie výstupů: hledání v názvu a zadání, druh, období, stránkování | `/galerie/soubory` | R I |
| `get_output` | Jeden výstup: obrázek jako image content (zmenšený), jinak odkaz a velikost | `/comfy/view` | R I |
| `delete_outputs` | Přesune soubory do koše (vratné) → `batch` | `/galerie/smazat` | D |
| `restore_outputs` | Vrátí dávku z koše | `/galerie/obnovit` | I |
| `chat` | Zpráva jazykovému modelu na PC (karta Chat). Odpověď, nebo po čekání `chat_id` pro `get_job` | `/higgs/chat/*` | – |

| `assistant_start` | Celé zadání slovy pro Asistenta (reklama, film, video s dialogy): sám naplánuje, vyrobí, zkontroluje a dokončí | `POST /higgs/asistent/zakazka` | – |
| `assistant_status` | Plán, průběh kroků, otázky, výsledky a kontrola; bez id seznam posledních zakázek (i z telefonu a webu) | `/higgs/asistent/zakazka/<id>`, `/zakazky` | R I |
| `assistant_reply` | Schválit plán, odpovědět, dodat vstup, změnit plán nebo HOTOVÝ výsledek slovy, zkusit znovu | `…/schvalit`, `/odpoved`, `/vstup`, `/zmenit`, `/zopakovat` | – |
| `assistant_stop` | Zastaví zakázku Asistenta | `…/zastavit` | D |

### Proč takhle

- **Obecné `start_job` místo 26 nástrojů**: karty se v jádře přidávají. Obecný nástroj s `describe_card` drží
  MCP v souladu s jádrem bez úprav a seznam nástrojů je malý (méně tokenů v kontextu modelu).
- **Koncept s handle** pokrývá mezistav, který web drží ve formuláři: výsledek předkroku → člověk nebo model
  upraví → pokračuje se. Model neposílá desítky kB scény tam a zpátky, mění jen pole.
- **Krátké čekání + `get_job`**: video běží minuty až hodiny. Žádné volání neblokuje déle než 55 s a vypršení
  čekání není chyba.

## Vícekrokové toky (pořadí jako ve webu)

**Film ze storyboardu (`SBFILM`, scéna `sbFilmScene`)** — stejně jako `FilmStoryboard.tsx`:
1. `upload_file` list storyboardu a fotky postav.
2. `create_draft(card="SBFILM", scene_field="sbFilmScene", scene={zdroj: "STORYBOARD", storyboard: <list>,
   postavy: [{soubor: <fotka>}], jmenaFotek: {<fotka>: "Eva"}, nazev})`. Bez listu: `zdroj: "DEJ"`, `dej: "…"`.
3. `run_step("cteni", draft_id)`, bez listu `run_step("navrh-zaberu", draft_id)`. Výsledek se zapíše do konceptu;
   když se čtení Claudem a modelem liší, vrátí i `rozdily`.
4. `get_draft` → kontrola panelů. Opravy přes `update_draft` (změna panelů smaže napsané prompty, jako web).
5. `run_step("obsadit-hlasy", draft_id)` → hlasy postav (`hlasyMluvcich`, ruční změna přes `update_draft`,
   hlasy vrátí `list_options("voices")`).
6. `run_step("repliky", draft_id)` → repliky a platnost nahrávek; každou nenamluvenou
   `run_step("namluvit", draft_id, input={panel, index})`.
7. Volitelně `run_step("plan", draft_id)` → kontrola délek a střihů bez jazykového modelu.
8. `run_step("napsat-prompty", draft_id, input={krokOd: 1})`.
9. `start_job(draft_id=…, inputs={obrazky: [list, fotky…]})`. MCP doplní `inputs.obrazky` z konceptu
   (list + fotky postav), když chybí.

**Dialogy (`TALK`, `talkScene`) a Obrázkový scénář (`SCENAR`, `obrazkovyScenar`)**: koncept → pro každou
repliku `run_step("namluvit", input={text, model, hlas, podani, pokus})` → jméno WAV zapsat do repliky
(`audio`, `spokenText`, `spokenVoice: "lib:<id>"`) přes `update_draft` → `start_job(draft_id)`.

**Úprava, Obrázek, video (✨ Vylepšit)**: volitelně `run_step("vylepsit", input={druh, zadani, …})` → text
→ `start_job` s ním.

**Domalovat › Odstranit předmět**: nahrát fotku i masku (bílá = odstranit) → `start_job("INPAINT",
inputs={obrazky: [fotka, maska]})`. Rámeček udělá služba sama.

**Režie scény (`PREVIS`)**: `run_step("previs", draft_id, input={sada | sablona})` (synchronní).

**Řetěz úseků** (All in One › Prodloužit, Dlouhé video, Long MiniMax): `start_job(…, chain=[{task, inputs?,
enhance?}])` = pole `retez` jádra.

## Výsledky a obrázky

- `get_job` hotového běhu vrátí:
  - `structuredContent` se seznamem výsledků (`file`, `kind`, `url`);
  - textový souhrn;
  - u obrázků nejvýš 4 náhledy (JPEG, delší strana 768 px, když je k dispozici Pillow; jinak originál do 1,5 MB,
    nad tím jen odkaz).
- Video a zvuk jen jako odkaz (`/comfy/view?...`). MCP nemá typ obsahu pro video.
- `get_output(file, max_px)` pro jakýkoli soubor galerie.

## Bezpečnost

- **HTTP `/mcp`**:
  - middleware serveru (Host, Origin, typ těla) jako u všeho ostatního;
  - navíc `_smi_nebezpecne`: prohlížeč na tomto PC, nebo přístupový token (`X-PocketComfy-Token`, nebo
    `Authorization: Bearer`). Token je jen pro tento server a dál se nepřeposílá;
  - ochrana DNS rebinding v SDK je vypnutá jen proto, že ji dělá middleware (tailnet a MagicDNS jména zná jen
    `zabezpeceni.PovoleneHosty`).
- **Soubory z disku**: `upload_file(path)` jen ve stdio (soubory klienta). V HTTP režimu `path` odmítne, aby
  vzdálený klient nemohl číst soubory PC serveru (confused deputy). Žádné stahování cizích URL (SSRF).
- **Koncepty**:
  - `draft_id` je náhodný (`secrets.token_urlsafe`), expirace 14 dní;
  - uložené v `~/.pocketcomfy/mcp_koncepty/` (stdio u klienta, HTTP na serveru);
  - handle není autentizace: každé volání projde stejnou kontrolou přístupu.
- **Licence modelů**: když běh čeká na souhlas s licencí, `get_job` to řekne a pošle uživatele na stránku Modely
  ve webu. MCP souhlas neodklikne.
- **Mazání**: jen do koše (vratné), nástroj je označený jako ničivý.

## Co MCP záměrně nedělá

- Nespouští ani nevypíná služby, nemaže modely, nemění tokeny HF/Civitai. To zůstává jen ve webu na PC.
- Nepoužívá rozšíření Tasks (podpora v klientech je nejednotná). Až ho podporují běžní klienti, jde přidat nad
  stejné `job_id`.
