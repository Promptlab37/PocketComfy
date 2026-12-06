# Rešerše: jak správně postavit MCP server (podklad pro napojení PocketComfy)

Stav ke 6. 12. 2026. Všechno níž je ověřené ze zdrojů na konci; co ověřit nešlo, je tak označené.

## 1. Specifikace MCP

- **Aktuální revize je 2026-07-28** (schema `schema/2026-07-28/schema.ts`). Proti 2025-11-25 jsou největší změny:
  - protokol je **bezstavový**: každý požadavek nese v `_meta` verzi protokolu, údaje o klientovi a jeho schopnosti,
    místo jednoho úvodního `initialize`;
  - Streamable HTTP už **nemá relace** (`Mcp-Session-Id`) ani GET proud. Server-to-client dotazy (elicitace,
    sampling) se vracejí jako `InputRequiredResult` (MRTR). Server s novou revizí má na GET a DELETE odpovídat 405
    a hlavičku `Mcp-Session-Id` ignorovat;
  - dlouhé úlohy (**Tasks**) jsou od této revize **rozšíření** (`io.modelcontextprotocol/tasks`), ne jádro.
    Server smí vrátit úlohu jen klientovi, který rozšíření v požadavku deklaruje. Podpora v klientech se liší
    (matice klientů na webu MCP).
- Starší klienti (2025-03-26 až 2025-11-25, `initialize` + relace) dál existují. Oficiální Python SDK 2.x umí obě
  éry: `SUPPORTED_PROTOCOL_VERSIONS` = handshake verze + moderní verze.
- **Nástroje (tools)**:
  - jméno 1–128 znaků, jen `A–Z a–z 0–9 _ - .`, unikátní v serveru;
  - `inputSchema` je JSON Schema (výchozí 2020-12). Nástroj bez parametrů má mít
    `{"type":"object","additionalProperties":false}`;
  - `outputSchema` je volitelné. Když je uvedené, server **MUSÍ** vracet `structuredContent`, který mu odpovídá.
    Strukturovaný výsledek **má** být pro zpětnou kompatibilitu i jako JSON v `TextContent`;
  - obsah výsledku: `text`, `image` (base64 + mimeType), `audio`, `resource_link`, `resource` (vložený);
  - seznam nástrojů má být **deterministický** (stejné pořadí, kvůli cache promptů) a nesmí se lišit podle spojení.
- **Chyby**:
  - neznámý nástroj nebo vadný požadavek = chyba protokolu (JSON-RPC `error`);
  - chyba při vykonání, **včetně chyby vstupu** (špatná hodnota, mimo rozsah) a chyby API = výsledek
    s `isError: true` a srozumitelným textem, ze kterého se model sám opraví. Klienti mají `isError` posílat modelu,
    chyby protokolu nemusí.
- **Anotace nástrojů** (`readOnlyHint`, `destructiveHint` (výchozí true), `idempotentHint`, `openWorldHint`) jsou jen
  nápovědy. Klient je od nedůvěryhodného serveru nesmí brát jako záruku.
- **Stavové nástroje** (neformativní část specifikace): protokol nemá relace, takže stav mezi voláními se drží přes
  **výslovný handle**, který vrátí zakládací nástroj a model ho posílá dál. Handle má být neprůhledný, s dostatkem
  náhody (UUID), s omezenou životností uvedenou v popisu nástroje. Volání s neznámým nebo prošlým handle =
  chyba vykonání, která to řekne.
- **Průběh a zrušení**:
  - server smí posílat `notifications/progress` k požadavku, ale jen když klient poslal `progressToken`;
  - na Streamable HTTP jde průběh po SSE proudu odpovědi a zrušení = klient zavře proud;
  - na stdio klient posílá `notifications/cancelled`.
- **Bezpečnost nástrojů (MUSÍ)**: validovat vstupy, řídit přístup, omezit četnost volání, čistit výstupy. Klient má
  u citlivých operací žádat potvrzení člověka.

## 2. Transporty

- **stdio**:
  - klient spustí server jako podproces;
  - na stdout smí jen zprávy JSON-RPC oddělené novým řádkem, logy patří na stderr;
  - bezpečnostní doporučení pro místní servery: stdio omezí přístup jen na klienta, který server spustil.
- **Streamable HTTP**:
  - jeden endpoint (např. `/mcp`), každá zpráva je POST, odpověď je JSON nebo SSE proud jen k tomu požadavku;
  - server **MUSÍ** kontrolovat hlavičku `Origin` (DNS rebinding) a při neplatné vrátit 403;
  - místně **má** poslouchat jen na 127.0.0.1;
  - **má** mít autentizaci;
  - u revize 2026-07-28 má klient posílat `MCP-Protocol-Version`, `Mcp-Method` a `Mcp-Name`. Server, který zpracuje
    tělo, má nesoulad hlaviček s tělem odmítnout (400, `-32020 HeaderMismatch`). Tohle obstará SDK.
- **Autorizace**:
  - OAuth 2.1 podle specifikace je určené pro vzdálené servery s identitami uživatelů;
  - pro místní server bezpečnostní doporučení výslovně připouštějí jednodušší cestu: „require an authorization
    token“;
  - **token passthrough je zakázaný**: server nesmí přijmout token vydaný pro jinou službu a přeposílat ho dál.

## 3. Bezpečnostní doporučení (Security Best Practices)

- **Confused deputy** se týká MCP proxy s OAuth u třetí strany, statickým client_id a dynamickou registrací.
  PocketComfy nic takového nemá. Obecné poučení: server nesmí jménem klienta dělat víc, než smí sám klient. Proto
  MCP smí jen to, co veřejné HTTP API serveru se stejným oprávněním, a nesmí třeba číst libovolné soubory z disku
  PC pro vzdáleného klienta.
- **Únos handle**: handle (koncept, úloha) není autentizace. Každé volání musí projít stejnou kontrolou přístupu.
  Handle má být náhodný a má expirovat.
- **SSRF**: server, který stahuje URL zadané klientem, může sáhnout do vnitřní sítě. MCP proto nebude stahovat
  libovolné URL na straně serveru.
- **Kompromitace místního serveru**: ochrana proti DNS rebindingu a token u HTTP. Spouštěcí příkaz má být čitelný
  (žádné skryté `&&`).

## 4. Oficiální Python SDK (`mcp`)

- PyPI `mcp` **2.3.0**, licence **MIT**, Python ≥ 3.10, repo `modelcontextprotocol/python-sdk`.
- Verze 2 přejmenovala FastMCP na `mcp.server.MCPServer`:
  - nástroje se registrují dekorátorem `@server.tool(name, title, description, annotations, structured_output)`;
  - schéma vstupu se odvodí z typových anotací;
  - parametr typu `Context` dává `report_progress(progress, total, message)` a logování;
  - nástroj smí vrátit přímo `CallToolResult`;
  - výjimka při vykonání se převede na `isError: true` s textem výjimky.
- **Transporty**:
  - `run("stdio")`;
  - `streamable_http_app(streamable_http_path, stateless_http, json_response, transport_security)` = ASGI aplikace
    Starlette s lifespanem správce relací;
  - `TransportSecuritySettings` kontroluje Host/Origin; když server dělá vlastní kontrolu, dá se vypnout.
- **Klient pro testy**: `mcp.Client(url | server)` (Streamable HTTP pro URL, v paměti pro objekt serveru),
  `list_tools()`, `call_tool()`.
- **Závislosti** (všechny MIT/BSD/Apache): `anyio`, `httpx2`, `jsonschema`, `mcp-types`, `opentelemetry-api`,
  `pydantic>=2.12`, `pyjwt[crypto]`, `python-multipart`, `pywin32` (Windows), `sse-starlette`, `starlette`,
  `typing-extensions`, `typing-inspection`, `uvicorn`.

## 5. Návrh nástrojů pro agenty (Anthropic, „Writing effective tools for agents“)

- Neobalovat každé API 1:1. Méně nástrojů podle skutečných úkolů, vícekrokové toky slučovat.
- Jmenné prostory: MCP klient sám přidává předponu serveru (Claude Code: `mcp__pocketcomfy__…`). Uvnitř stačí
  jasná slovesa.
- Vracet smysluplný kontext, ne interní ID a dlouhé surové JSONy. Parametr pro stručnou nebo podrobnou odpověď.
- Šetřit tokeny: stránkování, filtrování, rozumné výchozí hodnoty, zkracování s radou, jak se zeptat úžeji.
  Claude Code ořezává odpověď nástroje kolem 25 000 tokenů.
- Chyby mají radit: co opravit, s příkladem správného volání, ne kód nebo traceback.
- Popisy psát jako pro nového kolegu: terminologie, vztahy mezi nástroji, formáty. Jednoznačná jména parametrů
  (`job_id`, ne `id`).
- Anotace: označit ničivé a otevřené (open-world) nástroje.

## 6. Referenční servery

**modelcontextprotocol/servers – filesystem**
- Každý nástroj má všechny čtyři anotace: čtecí `readOnly`, zápis `destructive`, `openWorld: false`.
- Volba `--read-only` server omezí jen na čtecí nástroje.
- Média vrací jako `image`/`audio` content, ostatní jako vložený `resource`.

**modelcontextprotocol/servers – everything**
- Vzor dlouhé operace: průběh přes `notifications/progress`, jen když klient poslal `progressToken`.
- Ukazuje i `resource_link` pro velké výstupy a úlohy přes rozšíření Tasks.

**Comfy-Org/comfy-mcp** (oficiální organizace ComfyUI, beta, ~42 nástrojů)
- Dobře:
  - jeden nástroj `job` s akcemi status/wait/cancel;
  - čekání s horní mezí (60–110 s); vypršení čekání **není chyba**, úloha běží dál a jde se na ni zeptat;
  - obrázky inline jen omezeně (8 souborů / 16 MiB);
  - video jako cesta nebo náhledový list;
  - potvrzení před utrácením.
- Špatně:
  - velký počet nástrojů;
  - surový `system_stats` i s příkazovou řádkou.

**joenorton/comfyui-mcp-server** (~410 hvězd)
- Dobře:
  - `generate_image` + `get_job` (odeslání + dotazování);
  - výchozí hodnoty ve vrstvách;
  - `regenerate` s přepsanými parametry;
  - `view_image` pro náhled.
- Špatně:
  - registr výstupů jen v paměti (ID zmizí restartem);
  - jen localhost bez autentizace.

**lalanikarim/comfy-mcp-server**
- Jeden pevný workflow, čeká uvnitř volání bez možnosti zrušení. Na minuty dlouhé video nepoužitelné.

## 7. Co z toho plyne pro PocketComfy

1. MCP volá **jen veřejné HTTP API serveru 8197** (`/core/beh`, `/core/predkroky`, `/galerie`, `/comfy/upload`),
   stejně jako web a appka: stejná logika, stejné kontroly, žádný graf ComfyUI v MCP.
2. **Málo obecných nástrojů nad všemi kartami** (karta a scéna jsou parametry) + `describe_card` pro schéma.
   Ne 26 nástrojů po kartách.
3. **Dlouhé běhy** = start + `get_job` s krátkým volitelným čekáním (do ~55 s) a průběhem přes
   `report_progress`. Vypršení čekání není chyba. Rozšíření Tasks zatím ne: klienti ho podporují nejednotně
   a start + stav funguje všude.
4. **Mezistav vícekrokových toků** (Film ze storyboardu: čtení → úprava panelů → hlasy → namluvení → prompty →
   film) = **koncept s handle** (`draft_id`, náhodný, uložený na disku, expirace 14 dní). Předkrok výsledek do
   konceptu zapíše, model ho přečte, upraví po polích a pustí běh.
5. **Obrázky** jako `image` content jen zmenšené a jen pár. Video a zvuk jako odkaz s adresou ke stažení.
6. **Chyby** jako `isError` s radou. Anotace u všech nástrojů. Mazání z galerie jako ničivé (jde do koše, vratné).
7. **HTTP**: stejná ochrana jako ostatní citlivé akce serveru: Host a Origin kontroluje middleware serveru,
   přístup jen z prohlížeče na PC, nebo s přístupovým tokenem (hlavička `X-PocketComfy-Token` nebo
   `Authorization: Bearer`). Ochranu DNS rebinding v SDK vypnout jen proto, že ji už dělá middleware
   (`zabezpeceni.py`).
8. **Čtení souborů z disku** (`upload_file` s cestou) jen ve stdio režimu: tam běží MCP u klienta a čte jeho
   vlastní soubory. Přes HTTP jen data v base64, žádná cesta na PC serveru a žádná cizí URL (SSRF).
9. **Souhlas s licencí modelů** MCP neodklikne za uživatele: vrátí odkaz na stránku Modely ve webu.

## Zdroje

- Specifikace 2026-07-28, přehled: https://modelcontextprotocol.io/specification/latest
- Tools: https://modelcontextprotocol.io/specification/2026-07-28/server/tools
- Transporty a Streamable HTTP: https://modelcontextprotocol.io/specification/2026-07-28/basic/transports ,
  https://modelcontextprotocol.io/specification/2026-07-28/basic/transports/streamable-http
- Rozšíření Tasks: https://modelcontextprotocol.io/extensions/tasks/overview
- Security Best Practices: https://modelcontextprotocol.io/specification/2026-07-28/basic/security_best_practices
- Python SDK: https://github.com/modelcontextprotocol/python-sdk (README, licence MIT), PyPI `mcp` 2.3.0 (metadata
  balíčku, zdroj `mcp/server/mcpserver/server.py`, `lowlevel/server.py`, `transport_security.py`)
- Anthropic: https://www.anthropic.com/engineering/writing-tools-for-agents
- Referenční servery: https://github.com/modelcontextprotocol/servers/blob/main/src/filesystem/server.ts ,
  https://github.com/modelcontextprotocol/servers/blob/main/src/everything/docs/features.md
- ComfyUI MCP servery: https://github.com/Comfy-Org/comfy-mcp (seznam nástrojů přečtený jen zčásti, stránka byla
  zkrácená), https://github.com/joenorton/comfyui-mcp-server , https://github.com/lalanikarim/comfy-mcp-server
