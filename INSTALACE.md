***Česky** · [English](INSTALL.en.md)*

# Instalace

Tři části: **A** — PocketComfy na PC (server, web, ComfyUI, modely), **B** — appka pro Android, **C** — propojení
appky s počítačem. Na konci je řešení nejčastějších potíží.

---

## Část A — PocketComfy na PC

### Co potřebuješ

| | minimum | doporučeno |
|---|---|---|
| systém | Windows 10 (2004+) nebo 11, 64 bit | Windows 11 |
| grafika | NVIDIA s 12 GB VRAM (obrázky) | NVIDIA RTX se 16 GB VRAM a víc (i video) |
| ovladač NVIDIA | 580 a novější | nejnovější z [nvidia.com/drivers](https://www.nvidia.com/drivers) |
| paměť RAM | 32 GB | 64 GB |
| disk | program asi 15 GB (s vlastním ComfyUI ~2 GB) + modely vybraných karet | SSD |

Práva správce nejsou potřeba a předem nemusíš instalovat Python, Git ani nic dalšího. Instalátor nepoužívá žádné
`.exe` soubory: všechno dělají čitelné skripty PowerShellu ve složce [`pc/install`](pc/install). Místo na disku
spočítá předem (i s modely vybraných karet) a když se nevejde, zastaví se dřív, než cokoli stáhne.

### Instalace jedním příkazem

V PowerShellu (Start → napiš `PowerShell`):

```powershell
irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1"
```

Soubor se nejdřív uloží a pak spustí. Nepoužívej `irm … | iex`: skript je uložený s BOM (kvůli Windows PowerShellu
5.1), `iex` by ho nespustil správně a nešly by mu předat parametry.

Kdo má repozitář stažený, spustí místo toho dvojklikem `pc\install\Nainstalovat-PocketComfy.bat`.

Bez parametrů se spustí **průvodce** (čeština / English). Zeptá se na jazyk, na režim (**1** = nemám ComfyUI,
**2** = mám vlastní ComfyUI), v režimu 2 na složku tvého ComfyUI (tu, kde leží `main.py`) a případně na jeho Python,
a na složku pro PocketComfy (výchozí je disk s nejvíc volného místa, `X:\PocketComfy`).

### Režim A: nemám ComfyUI

Instalátor postaví vše do zvolené složky (`-Root`, např. `D:\PocketComfy`):

| Krok | Co se stane |
|---|---|
| nástroje | Git (systémový, jinak MinGit do `tools\git`) a Python 3.12 (systémový, jinak přes uv do `tools\python`); obojí na připnuté verzi s kontrolou SHA-256 |
| prostředí | Python prostředí `env`, torch podle `pc/manifest/python.json`, ostatní balíčky přesně podle zámku `pc/manifest/requirements-lock.txt` |
| ComfyUI | ComfyUI 0.46.1 na připnutém commitu (`pc/manifest/comfyui.json`) |
| uzly | balíky uzlů na připnutých commitech (`pc/manifest/custom_nodes.json`) a vlastní uzly ze `server/custom_nodes` |
| záplaty | skripty ze `server/patches` (každý ověří, že upravuje tu verzi souboru, pro kterou je) |
| PocketComfy | Java (Temurin 21), jádro (`pocketcomfy-core-server.jar`), web a config serveru |
| hlasy | Higgs Audio Studio ve vlastním prostředí (jde vynechat `-BezHiggs`) |
| autostart | server se spouští po přihlášení do Windows, bez okna |

### Režim B: mám vlastní ComfyUI

```powershell
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1" -ExistujiciComfy D:\ComfyUI [-Python D:\ComfyUI\venv\Scripts\python.exe]
```

- **Nic se nepřeinstalovává:** ComfyUI, jeho Python, torch ani verze nainstalovaných balíčků se nemění; pip dostane jako
  zámek `pip freeze` tvého prostředí a smí jen přidat, co chybí. Na konci instalátor ověří, že torch zůstal stejný.
- Doplní se jen **chybějící** balíky uzlů, na připnutém commitu. Balík, který už máš v jiné verzi, se nepřepíná;
  instalátor jen upozorní.
- Záplaty se nasadí jen do balíků, které instalátor sám přidal nebo které jsou na zkoušeném commitu.
- Je-li tvoje ComfyUI starší než 0.46.1, instalátor upozorní (verzi nemění).
- Modely se stahují do složky modelů tvého ComfyUI; složky z `extra_model_paths.yaml` se respektují a soubor se nemění.
- Java, jádro, web a server jdou do vlastní složky `-Root`, ne do ComfyUI.
- Co instalátor do tvého ComfyUI přidal, si zapíše do `<Root>\instalace.json`; odinstalace smaže jen to.

Python tvého ComfyUI instalátor hledá v `python_embeded`, `venv` a `.venv` (ve složce ComfyUI i o úroveň výš)
a u běžícího ComfyUI podle procesu na jeho portu. Jinak ho zadej parametrem `-Python`. Po instalaci restartuj své
ComfyUI, aby načetlo doplněné uzly.

Užitečné parametry režimu B: `-ComfyAdresa http://127.0.0.1:8189` (jiný port), `-NespoustetComfy` (server ComfyUI
sám nespouští, jen se k němu připojí). ComfyUI musí běžet na stejném počítači jako server.

### Modely

Modely se vybírají podle karet. Po instalaci se v prohlížeči otevře stránka **Modely**
(`http://127.0.0.1:8197/sprava-modelu`): vybereš karty, odsouhlasíš licence a modely se stáhnou na pozadí přímo
z repozitářů autorů. Rozdělané stahování pokračuje tam, kde skončilo.

Stáhnout je jde i rovnou při instalaci:

```powershell
… -Karty image,talk -Modely ted -SouhlasLicence
```

- `-Karty` = id karet oddělená čárkou, `vse` nebo `zadne` (seznam id instalátor vypíše). Bez něj se počítá
  s výchozími kartami.
- `-Modely ted` stáhne nutné soubory vybraných karet, `-Modely overit` jen ověří odkazy.
- Bez `-SouhlasLicence` se soubory s licencí, která vyžaduje souhlas (MiniMax H3, Qwen, FLUX…), přeskočí a stáhne
  je až stránka Modely.
- Některé repozitáře na Hugging Face jsou „gated" (např. FLUX 3): potřebuješ účet, odsouhlasit licenci na stránce
  modelu a token Hugging Face vložený ve webu v Nastavení.

Úplný seznam uzlů a modelů po kartách: [POZADAVKY.md](POZADAVKY.md).

### Parametry instalátoru

| Parametr | Význam |
|---|---|
| `-Root <složka>` | kam instalovat |
| `-ExistujiciComfy <složka>`, `-Python <python.exe>` | režim B |
| `-ComfyAdresa`, `-NespoustetComfy` | režim B: port ComfyUI, nespouštět ComfyUI samo |
| `-Karty`, `-Modely`, `-SouhlasLicence` | modely (viz výš) |
| `-Nasucho` | nic neinstaluje ani nezapíše, jen vypíše plán (co, kam, kolik GB) |
| `-BezHiggs` | bez hlasů Higgs |
| `-BezAutostartu` | bez automatického spouštění po přihlášení |
| `-Jazyk cs` / `en`, `-BezDotazu` | jazyk průvodce, instalace bez otázek |
| `-Verze <značka>` | instalovat konkrétní vydání (výchozí je připnuté v `bootstrap.ps1`) |

### Po instalaci

- Web: `http://127.0.0.1:8197` — stejné karty jako appka, galerie, fronta úloh, Modely a Nastavení (vzhled, jazyk,
  tokeny Hugging Face a Civitai, adresa pro appku).
- Server běží jako jeden proces na portu 8197; pro starší verze appky obsluhuje i porty 8190 a 8191.
- Souhrn instalace: `<Root>\instalace-souhrn.txt`, průběh: `<Root>\install.log`, logy serveru: `<Root>\logs_server`.
- **Aktualizace:** spusť znovu oba instalační příkazy. Hotové kroky se přeskočí; instalace s vlastním ComfyUI si
  režim pamatuje.
- **Odinstalace:** `powershell -ExecutionPolicy Bypass -File <Root>\server\pc\install\odinstalovat.ps1 -Root <Root>`
  (s `-Nasucho` jen vypíše, co by smazal; `-NechatModely` ponechá stažené modely). V režimu B se z tvého ComfyUI
  odeberou jen uzly, které přidal instalátor.

Podrobnosti: [pc/docs/INSTALACE.md](pc/docs/INSTALACE.md), bezpečnost serveru: [pc/docs/BEZPECNOST.md](pc/docs/BEZPECNOST.md).

### Pisatel filmu: místní model místo Clauda

V kartě Film čte scénář a storyboard, navrhuje záběry z děje a píše prompty jazykový model přímo na tvém PC. Zdarma
a bez účtu. Ten nejlepší, Qwen3.8 27B, stáhneš na stránce **Modely** jako **Pisatel filmu** (19 GB, i s programem
llama.cpp). Po stažení se zapne sám a nic se nenastavuje. Potřebuje grafiku NVIDIA s 24 GB; grafiku si s ComfyUI
předává automaticky. Na menší grafice píšou menší modely v ComfyUI.

### Claude (volitelné)

Karta Film ze storyboardu a obrázkový scénář umí místo místního modelu použít Clauda přes tvůj vlastní Claude Code.
Nic se tím nesdílí s nikým jiným: Claude běží pod tvým účtem a na tvůj limit.

1. Nainstaluj Claude Code na počítač s PocketComfy podle [oficiálního návodu](https://code.claude.com/docs/en/setup).
2. V terminálu spusť `claude` a přihlas se svým účtem.
3. V appce (nebo ve webu) zapni **Nastavení → Storyboard a prompty píše Claude**. Přepínač jde zapnout, až server
   hlásí Claude Code nainstalovaný a přihlášený.

Bez Clauda appka píše místním jazykovým modelem v ComfyUI (modely ve `models/LLM`, viz [POZADAVKY.md](POZADAVKY.md)).

### Bez PC části

Appka umí pracovat i s jakýmkoli ComfyUI na síti bez PocketComfy pro PC. ComfyUI spusť s `--listen 0.0.0.0`,
uzly a modely doinstaluj podle [POZADAVKY.md](POZADAVKY.md) (nejpohodlněji přes
[ComfyUI-Manager](https://github.com/Comfy-Org/ComfyUI-Manager)) a co chybí, ti vypíše appka v
**Nastavení → Co serveru chybí → Zkontrolovat server**. Bez PC části nebude web, správa modelů, hlasy, Chat ani
automatické zapínání ComfyUI.

---

## Část B — Appka pro Android

Nejjednodušší je podepsané APK z [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest): stáhni ho
do telefonu a otevři (Android se zeptá na povolení instalace z neznámých zdrojů). Další verze nabízí appka sama
v Nastavení.

Sestavení ze zdrojových kódů:

1. [Android Studio](https://developer.android.com/studio) → **Open** → složka repozitáře → počkej na Gradle sync.
2. V telefonu povol **ladění USB** (Nastavení → Info o telefonu → 7× Číslo sestavení → Pro vývojáře → Ladění USB),
   připoj ho kabelem a stiskni **▶ Run**.

Z příkazové řádky (JDK 17 a Android SDK):

```bash
git clone https://github.com/Promptlab37/PocketComfy.git
cd PocketComfy
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
# výsledek: app/build/outputs/apk/debug/app-debug.apk
```

Služba jádra pro PC se staví stejně: `./gradlew :server:serverJar` (výsledek `server/build/libs/pocketcomfy-core-server.jar`),
web v `pc/webui`: `npm ci` a `npm run build`.

---

## Část C — Propojení appky s počítačem

**Na cestách i doma přes [Tailscale](https://tailscale.com/download)** (zdarma pro osobní použití, nic se nevystavuje
do internetu):

1. Nainstaluj Tailscale na počítač i do telefonu a na obou se přihlas stejným účtem.
2. Spusť instalaci znovu (stejné příkazy), nebo jen
   `powershell -ExecutionPolicy Bypass -File <Root>\server\pc\install\autostart.ps1 -Root <Root> -Tailscale`.
   Server se zpřístupní ve tvé síti Tailscale a instalátor vypíše adresu pro appku.
3. V appce vlož adresu na úvodní obrazovce (klepni na **Otestovat spojení**), nebo později v
   **Nastavení → Server ComfyUI** (tlačítko **Uložit a otestovat**). Stačí i samotná IP z Tailscale, port appka dohledá.

Adresu pro appku najdeš kdykoli i ve webu v **Nastavení**. Server poslouchá jen na tomto počítači (`127.0.0.1`);
celou domácí síť pustí nastavení `listen` v configu serveru, viz [pc/docs/BEZPECNOST.md](pc/docs/BEZPECNOST.md).

> Tip pro Android: dej Tailscale výjimku z optimalizace baterie (Nastavení → Aplikace → Tailscale → Baterie →
> Neomezeno), jinak ho systém po čase uspí a appka ohlásí „počítač neodpovídá".

První test: v appce **Nastavení → Co serveru chybí → Zkontrolovat server**, pak karta **Obrázek**, pár slov
a **Vygenerovat obrázek**.

---

## Když něco nejde

| Co vidíš | Co s tím |
|---|---|
| „nenašel jsem grafiku NVIDIA" / „ovladač je starý" | nainstaluj nejnovější ovladač z nvidia.com/drivers a spusť instalaci znovu |
| „NENÍ DOST MÍSTA NA DISKU" | uvolni místo, zvol jiný disk (`-Root`), nebo počítej s méně kartami (`-Karty zadne`) |
| „Nenašel jsem Python tvého ComfyUI" | spusť své ComfyUI a instalaci zopakuj, nebo zadej `-Python C:\cesta\python.exe` |
| instalace spadla uprostřed (výpadek internetu, zavřené okno) | spusť ji znovu stejným příkazem; každý krok si ověří, co už je hotové, a pokračuje |
| „TORCH BYL PŘEPSÁN" | některý doplněk si vynutil jinou verzi; zpráva obsahuje postup, jak ji vrátit |
| appka píše, že počítač neodpovídá | v telefonu i na PC zapni Tailscale; na PC otevři `http://127.0.0.1:8197` |
| karta hlásí chybějící modely | appka i web je stáhnou samy při prvním použití karty; předem je stáhneš na stránce Modely |
| Gradle sync v Android Studiu selže | zkontroluj připojení a JDK 17 (File → Settings → Build Tools → Gradle → Gradle JDK) |
| cokoli jiného | logy jsou v `<Root>\logs_server`, průběh instalace v `<Root>\install.log` |

Když si nevíš rady, otevři [Issue](https://github.com/Promptlab37/PocketComfy/issues) a přilož text chyby
a konec `install.log`.
