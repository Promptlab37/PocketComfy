# Instalace PocketComfy na PC

PocketComfy pro PC je server, ke kterému se připojuje appka v telefonu a webové rozhraní v prohlížeči.
Instaluje se bez práv správce a bez cizích `.exe` souborů: vše dělají čitelné skripty PowerShellu
v `pc/install`. English: [INSTALL.en.md](INSTALL.en.md).

## Co potřebuješ

- Windows 10 (2004 a novější) nebo Windows 11, 64 bit.
- Grafiku NVIDIA s ovladačem 580 a novějším. Video karty potřebují aspoň 16 GB VRAM, obrázky jdou i s menší.
- Volné místo: program asi 15 GB (s vlastním ComfyUI) a k tomu modely podle karet, které chceš používat.
  Instalátor místo spočítá předem a při nedostatku se zastaví.

## Instalace jedním příkazem

V PowerShellu (Start → napiš `PowerShell`):

```powershell
irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1"
```

Soubor se nejdřív uloží a pak spustí. Nepoužívej `irm … | iex`: skript je uložený s BOM (kvůli PowerShellu 5.1)
a `iex` by ho nespustil správně.

Kdo má repozitář stažený, spustí místo toho `pc\install\Nainstalovat-PocketComfy.bat` (dvojklik).

Bez parametrů se spustí **průvodce** (čeština / English). Zeptá se na:

1. jazyk,
2. režim: **1** = nemám ComfyUI (nainstaluje vše), **2** = mám vlastní ComfyUI,
3. v režimu 2 na složku tvého ComfyUI (tu, kde leží `main.py`) a případně na jeho Python,
4. na složku pro PocketComfy (výchozí je disk s nejvíc místem, `X:\PocketComfy`).

## Režim A: nemám ComfyUI

Instalátor postaví vše do zvolené složky (`-Root`, např. `D:\PocketComfy`):

| Krok | Co se stane |
|---|---|
| nástroje | git (systémový, jinak MinGit do `tools\git`), Python 3.12 (systémový, jinak přes uv do `tools\python`); obojí připnutá verze s kontrolou SHA-256 |
| 1–2 | Python prostředí `env`, torch podle `pc/manifest/python.json`, ostatní balíčky přesně podle zámku `requirements-lock.txt` |
| 3 | ComfyUI 0.46.1 (`pc/manifest/comfyui.json`), stažené z GitHubu na připnutý commit |
| 4 | 32 balíků uzlů na připnutých commitech (`pc/manifest/custom_nodes.json`) a 6 našich uzlů ze `server/custom_nodes` |
| 5 | záplaty uzlů ze `server/patches` (skripty kontrolují, že soubor je ta verze, pro kterou jsou) |
| 6 | složka modelů `models` a `extra_model_paths.yaml` |
| 7–10 | config spouštěče, Java (Temurin 21), jádro serveru a web |
| 12 | hlasy Higgs Audio Studio (vlastní prostředí, jde vynechat `-BezHiggs`) |

pip běží vždy bez uživatelských i systémových `pip.ini` (`PIP_CONFIG_FILE=nul`). Dočasné soubory a cache pipu jdou
na disk instalace, ne na C:.

## Režim B: mám vlastní ComfyUI

```powershell
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1" -ExistujiciComfy D:\ComfyUI [-Python D:\ComfyUI\venv\Scripts\python.exe]
```

- **Nic se nepřeinstalovává:** ComfyUI, jeho Python, torch ani verze nainstalovaných balíčků se nemění
  (pip dostane jako zámek `pip freeze` tvého prostředí).
- Doplní se jen **chybějící** balíky uzlů, na připnutém commitu. Balík, který už máš v jiné verzi, se nepřepíná,
  instalátor jen upozorní.
- Záplaty se nasadí jen do balíků, které instalátor sám přidal nebo které jsou na zkoušeném commitu.
- Je-li tvoje ComfyUI starší než 0.46.1, instalátor upozorní (verzi nemění).
- Modely se stahují do složky modelů tvého ComfyUI; složky z jeho `extra_model_paths.yaml` se respektují
  (co tam už je, se nestahuje). Soubor `extra_model_paths.yaml` se nemění.
- Java, jádro, web a spouštěč jdou do vlastní složky `-Root`, ne do ComfyUI.
- Co instalátor do tvého ComfyUI přidal, je v `<Root>\instalace.json`; odinstalace smaže jen to.

Python tvého ComfyUI instalátor hledá v `python_embeded`, `venv` a `.venv` (ve složce ComfyUI a o úroveň výš)
a u běžícího ComfyUI podle procesu na jeho portu. Jinak ho zadej `-Python`.

## Modely

Modely se vybírají podle karet appky. Výchozí cesta: po instalaci se otevře stránka **Modely** ve webu
(`http://127.0.0.1:8197/sprava-modelu`), tam vybereš karty, odklikneš licence a modely se stáhnou na pozadí.

Stáhnout je jde i hned při instalaci:

```powershell
… -Karty image,talk -Modely ted -SouhlasLicence
```

- `-Karty` = id karet oddělená čárkou, `vse` nebo `zadne`. Bez něj se počítají výchozí karty.
- `-Modely ted` stáhne nutné soubory karet (`-ModelyVolitelne` i volitelné), `-Modely overit` jen ověří odkazy.
- Bez `-SouhlasLicence` se soubory s licencí, která souhlas vyžaduje (MiniMax H3, Qwen, FLUX…), přeskočí
  a stáhne je až stránka Modely.
- Některé repozitáře na Hugging Face jsou „gated“ (FLUX 3): potřebuješ účet, odkliknout licenci na stránce
  modelu a token (`-HfToken`, nebo ve webu v Nastavení).

Seznam modelů je v `pc/manifest/modely.json` (vyrábí `pc/install/manifest_modely.py` přímo z katalogu appky).

## Parametry instalátoru

| Parametr | Význam |
|---|---|
| `-Root <složka>` | kam instalovat |
| `-ExistujiciComfy <složka>`, `-Python <python.exe>` | režim B |
| `-ComfyAdresa http://127.0.0.1:<port>`, `-NespoustetComfy`, `-ComfyParametry "…"` | režim B: port, nespouštět ComfyUI samo, parametry navíc |
| `-Karty`, `-Modely`, `-ModelyVolitelne`, `-SouhlasLicence` | modely (viz výš) |
| `-Nasucho` | nic neinstaluje, jen vypíše plán (co, kam, kolik GB) |
| `-BezHiggs` | bez hlasů Higgs |
| `-BezAutostartu` | (bootstrap) bez automatického spouštění po přihlášení |
| `-Jazyk cs/en`, `-BezDotazu` | (bootstrap) jazyk průvodce, instalace bez otázek |
| `-BezKontroly` | (bootstrap) přeskočit kontrolu grafiky a místa |

## Claude (volitelné)

Storyboard, scénář a prompty filmu umí místo místního modelu psát Claude — tvůj vlastní Claude Code na tomhle
počítači. Bez něj vše funguje dál, píše místní model zdarma.

1. Nainstaluj Claude Code podle oficiálního návodu: https://code.claude.com/docs/en/setup
2. V terminálu spusť `claude` a přihlas se vlastním účtem (předplatné Claude nebo API klíč).
3. V appce (Nastavení) nebo ve webu (Nastavení) zapni **Storyboard a prompty píše Claude**. Server ověří, že je
   Claude Code nainstalovaný a přihlášený; jinak přepínač zůstane vypnutý.

Přepínač je výchozí vypnutý: čerpá limit tvého předplatného Claude (nebo kredit API). Claude dostane jen zadání
a obrázky dané úlohy a smí jen číst soubory v dočasné složce. Když neodpoví, úloha pokračuje s místním modelem.

## Po instalaci

- Web: `http://127.0.0.1:8197`.
- Server se spouští po přihlášení (naplánovaná úloha „PocketComfy Server“, skrytě). Jeden proces drží port 8197
  a pro starší appky i 8190/8191.
- Appka v telefonu: APK z [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest). Připojení
  přes Tailscale (doma i na cestách): nainstaluj [Tailscale](https://tailscale.com/download) na PC i telefon,
  přihlas se na obou stejným účtem a spusť `pc\install\autostart.ps1 -Root <Root> -Tailscale` (instalátor to udělá
  sám, když Tailscale na PC najde). Adresu pro appku (`http://<IP z Tailscale>:8197`) ukáže web v **Nastavení**
  s tlačítkem Kopírovat; v appce ji vlož do **Nastavení → Server ComfyUI** a klepni na **Uložit a otestovat**.
  Stačí i samotná IP, port appka dohledá.
- Chybějící modely si appka i web stáhnou samy při prvním použití karty; stránka Modely je na to, abys je stáhl
  předem (a viděl velikosti a licence).
- Souhrn instalace: `<Root>\instalace-souhrn.txt`, log: `<Root>\install.log`.
- Odinstalace: `pc\install\odinstalovat.ps1 -Root <Root>` (s `-Nasucho` jen vypíše, co by smazal).

## Pro vývojáře

| Skript | Co dělá |
|---|---|
| `manifest_uzly.py <ComfyUI>/custom_nodes` | připne uzly na commity ověřené instalace |
| `manifest_python.py <python.exe> <ComfyUI>` | zámek balíčků a verze ComfyUI z ověřené instalace |
| `manifest_modely.py` | modely po kartách z `Katalog.kt`, velikosti a sha256 z Hugging Face |
| `stahni_modely.py --jen-overit --karty vse --volitelne …` | ověří všechny odkazy (HTTP HEAD) |
| `sestav_artefakty.ps1` | sestaví JAR jádra a web z tohoto repozitáře do `pc/artefakty` |
| `vydat.ps1` | zip artefaktů, `manifest/artefakty.json`, připnutí verze v bootstrapu |
| `over.ps1 -Root <Root> -Cpu [-Cely]` | ověření instalace: třídy uzlů v `/object_info`, server, jádro, web |

Zkušební přepínače instalátoru: `-PipCacheZ <složka>` (pevné odkazy na jinou cache pipu, torch se nestahuje znovu)
a `-ModelyZ <složka>` (pevné odkazy na modely z jiné složky na tomtéž disku).
