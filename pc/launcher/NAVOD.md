# Server PocketComfy na PC: jeden proces

Od verze 0.5 běží na PC **jediný program**: `launcher/pocketcomfy_server.py`. Nahrazuje dřívější tři procesy
(server 8197, spouštěč ComfyUI 8190 a spouštěč Higgs 8191). Starší appky přitom fungují beze změny, protože
server odpovídá i na starých portech se stejnými cestami a odpověďmi.

## Spuštění

```
<Root>\env\Scripts\python.exe launcher\pocketcomfy_server.py [--config launcher\config.json] [--port 8197]
                                                            [--listen 127.0.0.1] [--bez-startu]
```

- Config: `launcher\config.json`, vzor `config.example.json`. Cestu dostanou moduly v proměnné `POCKETCOMFY_CONFIG`.
- `--bez-startu`: ComfyUI ani jádro se při startu nespustí, zapnou se až na vyžádání (web, appka).
- Instalátor a autostart spouští **jen tento jeden skript**. Samostatné úlohy pro 8190 a 8191 už nejsou potřeba;
  soubory `higgs_launcher.py` a `comfyui_launcher.py` byly odstraněny.

## Porty

| Port (klíč v `porty`) | Výchozí | Adresa | Co tam je |
|---|---|---|---|
| `server` | 8197 | `listen` | Všechno: web, `/comfy/*`, `/core/*`, `/studio/*`, `/higgs/*`, `/spoustec/*`, `/status`, `/sluzby/*`, `/modely`, `/galerie`, `/api/*`. |
| `comfyui_launcher` | 8190 | `listen_kompat` | Pro starší appky: `GET /status`, `GET /`, `POST /start` (`?dry=1`), `POST /stop` (`?force=1`). Totéž jako `/spoustec/*` na 8197. |
| `higgs_launcher` | 8191 | `listen_kompat` | Pro starší appky: všechny cesty spouštěče bez předpony. Totéž jako `/higgs/*` na 8197. |
| `comfyui` | 8188 | 127.0.0.1 | Headless ComfyUI (podproces). |
| `core` | 8195 | 127.0.0.1 | Služba jádra na JVM (podproces). |
| `higgs.studio_port` | 7860 | 127.0.0.1 | Higgs Audio Studio (podproces, jen na vyžádání). |
| — | 8414 | 127.0.0.1 | llama-server chatu (podproces, jen když se chatuje). |

Oba kompatibilní porty běží ve **stejném procesu a smyčce** a mají stejný middleware zabezpečení (Host, Origin, typ
těla, token) jako hlavní port. Když je kompatibilní port obsazený (třeba tam ještě běží starý spouštěč), server to jen
zapíše do logu a běží dál; `/status` → `kompatibilni_porty.<název>.bezi` ukáže `false`.

## Služby

| Služba | Kde | Poznámka |
|---|---|---|
| ComfyUI | podproces `comfyui` | Spouští se jen s `python` + `comfyui_dir` v configu a jen na tomto PC. Když už na portu nějaké ComfyUI běží, druhé se nespustí (`/start` vrátí „ComfyUI už běží“). Stop s rozjetou frontou jen s `?force=1`. |
| Jádro (JVM) | podproces `core` | `java` + `core_jar`. |
| Higgs Audio Studio | podproces `higgs` | `<higgs.app_dir>\run.py --no-browser` s `HIGGS_QUANTIZE=int8`, `HIGGS_NO_PHONE=1`. Spouští se **jen na vyžádání** (`/higgs/start`, `/sluzby/higgs/start`) a po pádu se sám znovu nespouští, protože grafiku si dělí s H3. Server ukončuje jen Studio, které sám spustil. |
| Knihovna hlasů | v procesu (`hlasy.py`) | `<higgs.root>\voices\<id>\audio.wav + meta.json`. Ukázky MP3 (ffmpeg) v `<higgs.root>\ukazky_cache`. Higgs kvůli tomu nemusí běžet. |
| Drama 3 | v procesu (`drama_sluzba.py`) | Graf posílá do stejného ComfyUI. Potřebuje `comfyui_dir` (hlas kopíruje do `input/`). Před startem vypne Higgs Studio. |
| Chat | v procesu (`chat.py`) + podproces llama-server | Bez llama-serveru nebo modelu vrátí srozumitelnou větu. |
| Diktát | v procesu (`diktat.py`) | faster-whisper (CPU/GPU). Oprava textu jazykovým modelem (`diktat_cistic.py`) je jen u majitele. |

## Cesty spouštěče (na 8197 s předponou `/higgs`, na 8191 bez ní)

- `GET /status` → `{"higgs": running|starting|stopped, "pid", "since", "mine", "voices_api": 1, "drama_api": 1, "chat_api": 1, "diktat_api": 2|1}`.
  `diktat_api` je 2 s opravou textu, jinak 1. `storyboardy_api` má jen počítač majitele.
- `POST /start` (`?dry=1` = jen zjistit, zda by se spouštělo), `POST /stop`.
- `GET /voices` → `{"voices": [...], "rev"}`; `GET /voices/<id>/sample` (MP3, hlavička `X-Voice-Ver`); `GET /voices/<id>/reference` (WAV).
- `GET /drama/stav`, `POST /drama/generate`, `GET /drama/jobs/<id>`, `GET /drama/jobs/<id>/audio`, `POST /drama/jobs/<id>/cancel`, `POST /drama/uvolni`.
- `GET /chat/stav`, `POST /chat/zprava` (NDJSON proud: první řádek `{"uloha"}`), `GET /chat/uloha/<id>?od=N` (dočtení po výpadku), `POST /chat/uloha/<id>/zrusit`, `POST /chat/priprav`, `POST /chat/stop`.
- `POST /diktat?jazyk=&format=&jmena=` (binární tělo, max 8 MB), `POST /diktat/priprav`, `POST /diktat/vycistit` (jen s opravou textu).
- Neznámá cesta → 404 `{"error": "neznamy endpoint"}` (appka podle toho pozná starší spouštěč, např. u `/claude/pis`).

## Kompatibilita s appkou (appka se měnit nemusí)

Appka už umí oba režimy, rozhoduje podle adres v Nastavení:

- **Jeden port (nové instalace):** adresa ComfyUI končí `/comfy` a adresa Higgse `/studio`. Appka pak volá
  `http://<pc>:8197/spoustec/*` (ComfyUI) a `http://<pc>:8197/higgs/*` (Higgs, hlasy, Drama, Chat, Diktát).
  Server pozná podle `GET /status` → `"server": "pocketcomfy"`.
- **Staré adresy:** appka volá `http://<pc>:8190/*` a `http://<pc>:8191/*`. Na těch portech odpovídá tentýž
  server stejnými cestami a odpověďmi, jaké dávaly staré spouštěče.

Kompatibilní porty poslouchají ve výchozím stavu jen na `127.0.0.1` (`listen_kompat`). Starší appka z telefonu na ně
dosáhne jen tehdy, když je vystavíš do tailnetu (`tailscale serve --tcp=8190` a `--tcp=8191`), nebo když dáš
`listen_kompat` na adresu tailnetu. Doporučení: v appce přepnout adresy na `…:8197/comfy` a `…:8197/studio`.

## Config (nové a změněné klíče)

| Klíč | Výchozí | Význam |
|---|---|---|
| `kompatibilni_porty` | `true` | `false` = neotevírat 8190 a 8191. |
| `listen_kompat` | `127.0.0.1` | Adresa kompatibilních portů. |
| `porty.comfyui_launcher`, `porty.higgs_launcher` | 8190, 8191 | Čísla kompatibilních portů. |
| `ffmpeg` | z PATH | Celá cesta k ffmpeg (ukázky hlasů, Drama, diktát). |
| `higgs.root` | složka `higgs` vedle `comfyui_dir` | Kořen Higgse (`voices/`, `app/`, `models/`). |
| `higgs.app_dir` | `<root>\app` | Složka Studia s `run.py`. Higgs se nabízí jen tehdy, když `run.py` existuje (nebo `higgs.spoustet: true`). |
| `higgs.python`, `higgs.env_root` | `python` / `env_root` serveru | Python a venv Studia (Higgs má vlastní venv). |
| `higgs.studio_port` | 7860 | Port Studia. |
| `higgs.model_dir` | — | `HIGGS_MODEL_DIR` pro Studio. |
| `higgs.proxy_url` | — | Jen výjimečně: `/higgs/*` poslat na samostatný spouštěč jinde (pak se 8191 neotevírá). |
| `chat.llama_server`, `chat.modely_dir`, `chat.model`, `chat.modely`, `chat.hra_soubor` | z PATH, `<models_dir>\LLM` | Chat. |
| `diktat.cache_dir` | `<higgs.root>\models\whisper` | Kam se stahuje model Whisperu. |

Odebrané klíče: `higgs.port`, `higgs.spoustet` (už není samostatný proces; `spoustet` jen vynutí nabídku Studia),

