# Zabezpečení serveru PocketComfy

Server (`launcher/pocketcomfy_server.py`, port 8197) je určený pro **vlastní počítač a vlastní zařízení** — do internetu
se nevystavuje. Tahle stránka popisuje, co hlídá sám, co musíš nastavit ty a jak se k němu připojuje appka.

## Proti čemu server chrání

| Hrozba | Ochrana |
|---|---|
| Cizí webová stránka otevřená v prohlížeči na PC pošle požadavek na `http://127.0.0.1:8197` (CSRF) | U všeho, co mění stav (cokoli kromě GET/HEAD, a každý websocket), musí hlavička `Origin` — když ji prohlížeč pošle — ukazovat na stránku serveru (stejný host:port jako `Host`). Jinak 403. Požadavek s `Sec-Fetch-Site: cross-site` taky 403. |
| Formulář na cizí stránce (jde odeslat bez dotazu prohlížeče předem) | Tělo požadavku smí být jen `application/json`, `application/octet-stream` (nahrávka diktátu) a `multipart/form-data` pouze pod `/comfy/` a `/studio/` (nahrání obrázku do ComfyUI, vzorku hlasu do Higgs Studia). `text/plain`, formulářové kódování a tělo bez typu = 403. |
| DNS rebinding (cizí doména přesměrovaná na 127.0.0.1) | Hlavička `Host` musí být `127.0.0.1`, `localhost`, `[::1]`, adresa tohoto stroje (LAN, tailnet), jméno počítače, jméno MagicDNS, nebo položka `povolene_hosty` z configu. Platí i pro GET. Jinak 403. |
| Zařízení z tailnetu přivedené přes `tailscale serve --tcp` vypadá jako spojení z 127.0.0.1 | Nebezpečné akce jdou jen z prohlížeče na PC (spojení z 127.0.0.1 **a** Host `127.0.0.1` / `localhost` / `[::1]` **a** žádná hlavička reverzní proxy), nebo s přístupovým tokenem. |
| Únik cest a příkazů | `/status` mimo PC vrací služby bez příkazu, cest a PID. Logy služeb jsou nebezpečná akce (viz níž). |

Kontrola běží v jednom middleware **před** každým handlerem i před proxy `/comfy/*`, `/core/*`, `/higgs/*`, `/studio/*`.
Proxy `/comfy/*` pak přepisuje `Origin` na adresu ComfyUI (ComfyUI cizí Origin odmítá) — to je v pořádku právě proto,
že původ už zkontroloval server. Tentýž middleware mají i kompatibilní porty 8190 a 8191 (stejný proces,
poslouchají jen na `listen_kompat`, výchozí 127.0.0.1).

Mobilní appka (OkHttp) hlavičku `Origin` neposílá, takže běžné generování funguje beze změny: proxy `/comfy`,
`/core`, čtení galerie, `/status`, `/spoustec/*`, `/higgs/*`, `/studio/*`.

## Nebezpečné akce a přístupový token

Tyhle akce projdou jen z prohlížeče na počítači se serverem, nebo s platným tokenem:

- `POST /vypnout`
- `POST /api/nastaveni/tokeny` (zápis tokenů Hugging Face / Civitai)
- `POST /modely/karty` s neprázdným `odebrat` (maže soubory modelů)
- `GET /sluzby/<název>/log`

Mezi ně záměrně nepatří `PUT|POST /nastaveni/sdilene` (které karty jsou v nabídce schované – výběr společný pro appku
a web). Zapsat ho smí i telefon z tailnetu bez tokenu: není to citlivý údaj, tvar je pevně omezený (nejvýš 100 id
z velkých písmen, číslic a podtržítka) a ukládá se do vlastního souboru `sdilene_nastaveni.json` vedle configu, ne do
configu s tokeny. Kontrola Host, Origin a typu těla platí i tady. Stejnou cestou a do stejného souboru jdou oblíbená
zadání (klíč `oblibena`: nejvýš 200 položek, název do 60 a text do 4000 znaků) – texty, které si uživatel sám uložil
u pole zadání, čitelné pro zařízení z tailnetu stejně jako rozpracované karty.

Token je `pristupovy_token` v `launcher/config.json`. Při prvním startu ho server vygeneruje (32 náhodných bajtů,
urlsafe) a uloží. Nikdy ho nepíše do logu a přes API ho vrací jediný endpoint:

```
GET /api/nastaveni/pristupovy-token      → {"token": "…", "hlavicka": "X-PocketComfy-Token"}
```

Ten odpoví jen prohlížeči na PC (`http://127.0.0.1:8197`); odjinud 403, i s platným tokenem.
Nový token: smaž `pristupovy_token` z configu a server spusť znovu.

### Jak token posílá appka (a web z jiného zařízení)

Hlavičkou u každého požadavku na nebezpečnou akci (u ostatních nevadí, server ji podprocesům nepřeposílá):

```
X-PocketComfy-Token: <hodnota pristupovy_token>
```

Spárování: uživatel na PC otevře Nastavení webu (`http://127.0.0.1:8197`), web si token načte z
`/api/nastaveni/pristupovy-token` a ukáže ho (text nebo QR kód); appka si ho uloží k adrese serveru. V OkHttp stačí
interceptor, který hlavičku přidá ke všem požadavkům na server PocketComfy:

```kotlin
val klient = OkHttpClient.Builder().addInterceptor { retezec ->
    val pozadavek = retezec.request()
    retezec.proceed(if (token.isNullOrEmpty()) pozadavek
                    else pozadavek.newBuilder().header("X-PocketComfy-Token", token).build())
}.build()
```

Bez tokenu dostane appka u nebezpečné akce `403` s `{"chyba": "…"}` — má nabídnout spárování. Token je tajemství
jako heslo: ukládat do šifrovaného úložiště appky, neposílat jinam než na server, nepsat do logů.
`GET /api/nastaveni` vrací `"zapis": true|false` (smí tenhle klient nebezpečné akce?) a `"mistni": true|false`.

## Nastavení v `launcher/config.json`

| Klíč | Výchozí | K čemu |
|---|---|---|
| `listen` | `127.0.0.1` | Adresa, na které server poslouchá. Do tailnetu ho vystaví `tailscale serve --tcp=8197` (`install/autostart.ps1 -Tailscale`). `0.0.0.0` pustí celou domácí síť — jen když víš, kdo v ní je. |
| `povolene_hosty` | `[]` | Další jména / adresy pro hlavičku `Host` (vlastní DNS jméno, adresa za přesměrováním portu). Vlastní adresy stroje a jména z Tailscale server pozná sám. |
| `povolene_originy` | `[]` | Cizí původy, které smějí měnit stav — jen pro vývoj webu (`"http://localhost:5190"`, když Vite proxy posílá požadavky serveru pod svým Origin). V ostrém provozu prázdné. |
| `pristupovy_token` | vygeneruje se | Token pro nebezpečné akce (viz výš). |
| `ffmpeg` | z PATH | Celá cesta k `ffmpeg.exe`, když není v PATH (ukázky hlasů, diktát). |
| `chat` | — | `{"llama_server": cesta k llama-server.exe, "modely_dir": složka GGUF, "log": soubor, "hra_soubor": soubor, který značí běžící hru}`. Bez `llama_server` se hledá v PATH, bez `modely_dir` se bere `<models_dir>/LLM`. |
| `higgs.root`, `higgs.app_dir`, `higgs.python`, `higgs.studio_port` | složka `higgs` vedle ComfyUI, 7860 | Kde leží Higgs Audio Studio a hlasy. |
| `kompatibilni_porty`, `listen_kompat` | `true`, `127.0.0.1` | Porty 8190/8191 pro starší appky (stejný proces a kontroly). |
| `comfyui_launcher` | — | `{"comfyui_dir", "python", "env_root"}` jen pro `comfyui_watchdog.ps1` majitele, když spouští jinou instalaci ComfyUI než server. |

V kódu spouštěče není žádná cesta natvrdo — co config nemá, je vypnuté (hlídá to test `test_zadne_osobni_cesty_v_kodu`).

## Co server NEHLÍDÁ (počítej s tím)

- **Kdo dosáhne na port, smí generovat.** Bez tokenu jde všechno kromě nebezpečných akcí: fronta ComfyUI, galerie
  (i přesun do koše), stahování modelů, start/stop služeb. Proto `listen` nech na `127.0.0.1` a do tailnetu pouštěj jen
  vlastní zařízení (ACL Tailscale).
- **Zařízení v tailnetu může hlavičku `Host` podvrhnout** (není to prohlížeč). U `tailscale serve --tcp` pak server
  nepozná, že požadavek nepřišel z PC, a nebezpečnou akci povolí. Ochrana „jen z tohoto PC“ je proti prohlížečům
  a omylům, ne proti útočníkovi s vlastním zařízením v tailnetu — tomu brání jen to, že v tailnetu není.
- **Spojení není šifrované** (HTTP). V tailnetu šifruje Tailscale; v domácí síti při `listen: 0.0.0.0` ne — token
  i obsah jdou sítí čitelně.
- **`comfyui_watchdog.ps1` (jen u majitele) spouští ComfyUI s `--listen 0.0.0.0`** (starší způsob, appka
  na port 8188 přímo). ComfyUI samo žádné přihlášení nemá. `pocketcomfy_server.py` ho pouští jen na 127.0.0.1.
- **Higgs Audio Studio (7860)** a jádro (8195) poslouchají na 127.0.0.1 bez vlastní ochrany; chrání je jen to, že se
  na ně chodí přes server.
- **Asistent posílá zadání do cloudu.** Zadání, přiložené fotky a jména z knihovny jdou ke Claudovi pod účtem
  přihlášeným na počítači; podrobně [ASISTENT.md](ASISTENT.md). Cesty Asistenta přístupový token nevyžadují. Okno s přihlášením Clauda
  se na pokyn z jiného zařízení otevře až po potvrzení (`potvrzeno`).

## Před zveřejněním změn

`python install/sken_tajemstvi.py` — projde soubory (i `.ts` / `.tsx`) **a zprávy všech commitů** na tokeny, adresy
tailnetu, cesty s uživatelským jménem, e-maily a zakázaná slova. Nenulový návratový kód = nález.
