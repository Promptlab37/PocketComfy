<div align="center">

***Česky** · [English](README.en.md)*

# 🎬 PocketComfy

### Celé AI studio v kapse i v prohlížeči, poháněné tvým vlastním počítačem

**Video · Obrázky · Domalování a rozšíření · Výměna tváře · Zvětšení · Hudba · 3D**

Androidí appka a webové rozhraní pro tvůj vlastní počítač s ComfyUI. Žádný cloud, žádné předplatné, žádná data
neopouštějí domov: počítá tvoje grafická karta, telefon a prohlížeč jsou jen ovládání.

![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8%2B-3DDC84?logo=android&logoColor=white)
![Windows](https://img.shields.io/badge/PC-Windows%2010%2F11-0078D4?logo=windows&logoColor=white)
![ComfyUI](https://img.shields.io/badge/ComfyUI-0.46.1-1a1a2e)
![License](https://img.shields.io/badge/license-FSL--1.1--MIT-blue)
![Cloud](https://img.shields.io/badge/cloud-0%20%25-success)

<br>

<img src="docs/screenshoty/cs-01-allinone.png" width="24%" alt="Karta Video">&nbsp;
<img src="docs/screenshoty/cs-02-image.png" width="24%" alt="Karta Obrázek">&nbsp;
<img src="docs/screenshoty/cs-03-outpaint.png" width="24%" alt="Retuš → Rozšířit obrázek">&nbsp;
<img src="docs/screenshoty/cs-04-server-check.png" width="24%" alt="Kontrola serveru">

<br>

<img src="docs/screenshoty/cs-web-01.png" width="49%" alt="Web na PC: Obrázek s hotovým výsledkem">&nbsp;
<img src="docs/screenshoty/cs-web-02.png" width="49%" alt="Web na PC ve vzhledu Aurora">

</div>

---

## 🚀 Rychlý start

**Co potřebuješ:** počítač s Windows 10/11 a grafikou NVIDIA (obrázky od 12 GB VRAM, video od 16 GB VRAM, ovladač 580+),
aspoň 32 GB RAM a volné místo na disku: program asi 15 GB + modely karet, které chceš používat (obrázky asi 17 GB,
video MiniMax H3 asi 65 GB). K tomu telefon s Androidem 8 a novějším. Práva správce ani předem nainstalovaný Python
nejsou potřeba.

1. **Nainstaluj PocketComfy na PC** jedním příkazem v PowerShellu ([níž](#instalace-na-pc)). Instalátor stáhne vše
   potřebné, server se pak spouští sám po přihlášení do Windows a v prohlížeči se otevře web
   `http://127.0.0.1:8197` se stránkou **Modely**, kde si vybereš, co stáhnout hned.
2. **Nainstaluj appku a připoj ji k PC.** APK stáhni z [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest)
   a otevři v telefonu. Na PC i do telefonu nainstaluj [Tailscale](https://tailscale.com/download) (zdarma) a na obou
   se přihlas stejným účtem: appka pak funguje doma i na cestách a nic se nevystavuje do internetu. Když má PC
   Tailscale už při instalaci, instalátor ho nastaví sám; jinak ti web v **Nastavení** ukáže jeden příkaz.
   Adresu pro appku najdeš ve webu v **Nastavení** (tlačítko Kopírovat). Appka se na ni zeptá při prvním spuštění;
   vlož ji a klepni na **Otestovat spojení**.
3. **První obrázek a video.** Karta **Obrázek**: napiš pár slov a klepni na **Vygenerovat obrázek**. Video dělá
   karta **Video**. Chybějící modely si appka i web stáhnou samy při prvním použití karty (nebo je stáhneš
   předem na stránce Modely, kde vidíš i jejich velikost a licenci).

**Claude je volitelný** a ve výchozím stavu vypnutý: bez něj píše storyboard a prompty místní model na tvém PC
(viz [Claude](#claude-volitelné)).

## Dvě části, jeden projekt

| | Co to je | Kde |
|---|---|---|
| 📱 **Appka pro Android** | Klient s kartami (video, obrázky, zvuk, 3D, chat), frontou úloh a galerií. | `app/`, `core/` |
| 🖥️ **PocketComfy pro PC** | Server na počítači s grafikou NVIDIA: spouští a hlídá ComfyUI, obsluhuje appku, nabízí **webové rozhraní se stejnými kartami jako appka** a stahuje modely podle karet, které vybereš. | `pc/`, `server/` |

Obě části staví grafy ComfyUI **stejným kódem** (`core/`): karta ve webu pošle do ComfyUI přesně tentýž graf jako
karta v appce. Appka funguje i bez PC části s jakýmkoli ComfyUI v síti; PC část k tomu přidá instalaci, správu
modelů, hlasy, chat, web a spolehlivé spouštění ComfyUI.

## Instalace na PC

Windows 10/11 (64bit), grafika NVIDIA s ovladačem 580+, bez práv správce. Otevři **PowerShell** a spusť:

```powershell
irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1"
```

Instalátor se zeptá na jazyk a režim:

- **Nemám ComfyUI:** postaví vše do vlastní složky (Python, Git, ComfyUI 0.46.1, uzly na ověřených verzích,
  záplaty, Java, jádro, web, hlasy) a nastaví spouštění po přihlášení.
- **Mám vlastní ComfyUI:** použije ho tak, jak je. Nic v něm nepřeinstaluje, jen doplní chybějící uzly; naše část
  jde do samostatné složky.

Po instalaci se v prohlížeči otevře stránka **Modely**: vybereš karty a modely se stáhnou přímo od autorů. Co
nestáhneš předem, si appka i web stáhnou samy při prvním použití karty.
Podrobný návod, parametry a řešení potíží: **[INSTALACE.md](INSTALACE.md)**. Seznam uzlů a modelů:
**[POZADAVKY.md](POZADAVKY.md)**.

Kdo má repozitář stažený, může místo příkazů spustit `pc\install\Nainstalovat-PocketComfy.bat`.

### Pisatel filmu: místní model místo Clauda

V kartě Film čte scénář a storyboard, navrhuje záběry z děje a píše prompty jazykový model přímo na tvém PC. Zdarma
a bez účtu. Ten nejlepší, Qwen3.8 27B, stáhneš na stránce **Modely** jako **Pisatel filmu** (19 GB, i s programem
llama.cpp). Po stažení se zapne sám a nic se nenastavuje. Potřebuje grafiku NVIDIA s 24 GB; grafiku si s ComfyUI
předává automaticky. Na menší grafice píšou menší modely v ComfyUI.

### Storyboard z příběhu na počítači (experimentální)

V kartě **Film → Nakreslit storyboard** (ve webu v kartě **Storyboard**) si způsob kreslení vybíráš přepínačem. Výchozí je **Dosavadní způsob**
a nic se na něm nemění. Když přepneš na **Místně na počítači**, stačí napsat příběh a počítač z něj sám udělá celý
storyboard: jazykový model napíše scénář a plán políček (4, 6 nebo 9), MiniMax H3 Image nakreslí postavy
a celý list a jednotlivá políčka pak jdou opravit jednou větou. Hotový list pošleš rovnou do Filmu ze storyboardu.
Je to zkušební funkce: některá políčka můžou vyjít s chybou. Na stránce **Modely** k tomu stáhni kartu **Storyboard
na počítači (experimentální)**: MiniMax H3 Image a jeho LoRA storyboardu, volitelně místní jazykový model Qwen3.8 27B
(stejný jako Pisatel filmu, 19 GB) a Qwen Image 2.1 na opravy políček. Nutné soubory mají asi 50 GB; co už máš z jiných
karet, se nestahuje znovu. Potřebuje grafiku NVIDIA s 24 GB, jazykový model a kreslení se na ní střídají samy. Když
něco chybí, appka řekne co a nabídne **Stáhnout, co chybí**.

**Kdo napíše plán, vybereš přímo u zadání:** místní model na tvém počítači (výchozí, bez internetu), nebo **Claude**
přes tvůj vlastní Claude Code (čerpá limit tvého předplatného). Volba se pamatuje, sama se nikdy nepřepne a u plánu
i hotového listu vidíš, kdo ho opravdu napsal. Když Claude není připojený nebo mu dojde limit, řekne se to a nabídne
se přepnutí na místní model. List kreslí vždy tvůj počítač a chyby v políčkách můžou vyjít u obou voleb.

### Claude (volitelné)

Storyboard a prompty filmů může místo místního jazykového modelu psát Claude přes tvůj vlastní
[Claude Code](https://claude.com/claude-code). Nainstaluj ho na PC podle [oficiálního návodu](https://code.claude.com/docs/en/setup), spusť v terminálu
`claude` a přihlas se svým účtem; pak v appce zapni **Nastavení → Storyboard a prompty píše Claude**. Claude běží pod
tvým účtem a čerpá limit tvého předplatného (nebo kredit API). Přepínač je ve výchozím stavu vypnutý a jde zapnout, jen když server hlásí nainstalovaný a přihlášený Claude Code. Bez něj appka píše
místním modelem v ComfyUI.

### Asistent: řekni, co chceš, a počítač to udělá

Tlačítko **Asistent** najdeš v záhlaví appky a v menu webu. Napiš nebo nadiktuj vlastními slovy, co chceš vytvořit,
a klidně přilož fotky, video nebo zvuk (u každé přílohy jde říct, k čemu je: postava, pozadí, předloha pohybu).
Claude na tvém PC z toho sestaví plán a počítač ho provede na kartách PocketComfy. Asistent ovládá všechny karty:
obrázek, úpravu a retuš fotky, video, mluvící postavu, hlas a dialog, hudbu, storyboard a film včetně dokončení,
zvětšení, jiný úhel kamery, 3D model i práci se soubory z galerie, a to i víc kroků za sebou. Seznam s příklady je
na obrazovce zadání pod **Co všechno umím**.

Co Claude zvolil za tebe, vidíš u plánu dřív, než ho spustíš; tlačítkem **Změnit plán** napíšeš, co má být jinak.
Když si není jistý, zeptá se. Otázky přečte telefon nahlas hlasem, který máš v telefonu nastavený, po přečtení sám
poslouchá a ptá se postupně jako v rozhovoru. Co se slovy zadat nedá, uděláš rukou: označíš místo na fotce, vybereš
políčko storyboardu nebo snímek videa (klepnutím nebo slovem, třeba „to třetí“). Hotový výsledek je nahoře, jde
upravit dalším zadáním nebo tlačítkem **Otevřít v kartě** doladit ručně. Zakázka běží na počítači: appku můžeš
zavřít a stejnou zakázku uvidíš v telefonu i ve webu.

Asistent potřebuje na PC nainstalovaný a přihlášený [Claude Code](https://claude.com/claude-code). Když chybí,
obrazovka Asistenta ukáže kroky pro tvůj počítač a připojení sama zkontroluje. Claude jen plánuje a nakonec
zkontroluje výsledek, generuje se dál na tvé grafice. Ke Claudovi do cloudu jde tvoje zadání, přiložené fotky
a jména z tvé knihovny postav a hlasů. Běží pod tvým účtem a čerpá limit tvého předplatného; obvykle
stačí jedno až dvě volání na zakázku, strop je osm. Celý film jich potřebuje víc (strop 30). Diktování v telefonu používá rozpoznávání řeči
nainstalované v telefonu, ve webu rozpoznávání prohlížeče (Chrome, Edge).

**Celé video na jedno zadání.** Napiš třeba „udělej reklamu na můj obchod, na výšku, do 40 vteřin, s dialogem a hudbou“.
Asistent připraví postavy a hlasy, napíše a zkontroluje zadání záběrů, natočí film, prohlédne si ho a přidá hudbu,
zvukové efekty, střih a titulky. Vadný záběr umí vyměnit sám a hotové video opravíš větou, třeba „ztiš hudbu“.
Počítej s desítkami minut až hodinami podle grafiky. Výsledek si vždycky pusť, Asistent ho kontroluje podle snímků
a přepisu řeči, zvuk neslyší. Zvukové efekty bere z volně použitelných nahrávek (CC0) na internetu.

### Ovládání z Claude Code, Codexu a dalších (MCP)

Server PocketComfy je zároveň MCP server na adrese `http://127.0.0.1:8197/mcp`. Připojený program umí používat všechny
karty a přes nástroje `assistant_start`, `assistant_status`, `assistant_reply` a `assistant_stop` zadat celé video
Asistentovi, sledovat ho a nechat opravit. V Claude Code stačí `claude mcp add --transport http pocketcomfy
http://127.0.0.1:8197/mcp`. Z jiného počítače je potřeba přístupový token serveru.

## Appka pro Android

**[Nejnovější podepsané APK](https://github.com/Promptlab37/PocketComfy/releases/latest)**. Aktualizace nabízí
přímo appka (v Nastavení), účet na GitHubu není potřeba. Nebo si ji sestav sám, viz [INSTALACE.md](INSTALACE.md#část-b--appka-pro-android).

Appka se připojí k PC části (adresu vypíše instalátor a najdeš ji i ve webu v Nastavení), nebo přímo k jakémukoli
ComfyUI spuštěnému s `--listen 0.0.0.0`. Mimo domácí síť přes [Tailscale](https://tailscale.com).

> **Jazyk:** appka i web mluví česky a anglicky. Appka se řídí jazykem telefonu; vynutit jde v
> **Nastavení → Aplikace → Jazyk**, ve webu v Nastavení.

## ✨ Co umí

- 🏠 **100 % lokálně.** Práci dělá tvůj počítač; appka a web jen zadávají úlohy a zobrazují výsledky.
- 🧠 **Skutečná workflow, žádné improvizace.** Každá karta spouští hotovou šablonu workflow a dosazuje do ní jen tvoje
  vstupy. Testy hlídají, že se nic dalšího v grafu nezmění.
- 🖥️ **Web na PC se stejnými kartami jako appka**, se stejným vzhledem a stejnými volbami, frontou úloh, galerií
  a správou modelů.
- 🔍 **„Co serveru chybí" na jedno klepnutí.** Appka porovná svá workflow s tvým ComfyUI a vypíše, jaký balík uzlů
  doinstalovat a který model patří do které složky.
- 📦 **Modely podle karet.** Stránka Modely na PC ukáže velikost a licenci každé karty a stáhne jen to, co vybereš.
- 🔗 **Řetězení.** Obrázek → Úprava → Domalovat / Rozšířit → Zvětšit, bez stahování a nahrávání.
- 📴 **Výpadek sítě úlohu nezabije.** Počítač počítá dál, appka i web se k běhu znovu připojí.
- ✨ **Vylepšovač a překladač zadání** na místním jazykovém modelu ve tvém ComfyUI.
- 🔊 **Hlasy a Chat** na tvém počítači: Higgs Audio, Fish Audio Drama 3, llama.cpp.
- 🎨 **Sedm vzhledů** v appce i ve webu (Šalvěj, Aurora, Neonový kód, Smaragdová, Klidná laboratoř, Nebula, Původní).

## 🃏 Karty

Třináct karet ve skupinách **Video · Obrázek · Zvuk · 3D · Chat**. Stejné karty má appka i web na PC.

**Video**

| Karta | Volby | Modely | Co dělá |
|---|---|---|---|
| **Video** | Všechny možnosti · Rychlý návrh · Navazující záběry | MiniMax H3 | video z textu, obrázku, referencí nebo klíčových snímků; prodloužení; delší scéna po záběrech |
| **Dialogy** | | MiniMax H3 + Higgs Audio / Fish Audio Drama 3 | postavy z fotek řeknou tvoje repliky |
| **Film** | Ze storyboardu · Ze scén · Nakreslit storyboard | MiniMax H3 + Qwen3.8 27B nebo SbReader / SbWriter | film ze storyboardu, z krátkého děje nebo ze scén s postavami a replikami |
| **Režie scény** | | MiniMax H3 | rozestavíš postavy a kameru, video se natočí podle nich |
| **Pohyb postavy** | | Wan-Dancer / Wan-Animate 2 | postava z fotky tančí do hudby, nebo zopakuje pohyb z videa |
| **Upravit video** | Změnit obsah · Zlepšit kvalitu | MiniMax H3 · SCAIL-2 · Wan 2.2 · SeedVR2 / RTX Video SR · FILM | přemaluje objekt, vymění postavu, upraví video podle pokynu; zvětší ho nebo zplynulí |

**Obrázek**

| Karta | Volby | Modely | Co dělá |
|---|---|---|---|
| **Obrázek** | Z textu · S fotkou | Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6, MiniMax H3 Image | nový obrázek z textu; s přidanou fotkou ji upraví, nebo podle ní vytvoří nový |
| **Retuš** | Domalovat a rozšířit · Vyměnit tvář | Flux Fill, Qwen Image 2.1, BFS, ACE++ | přemaluje místo, které začmáráš, rozšíří obrázek, vymění tvář (jen se souhlasem zobrazených lidí) |
| **Úhel kamery** | | Qwen Image Edit 2511 + Multiple Angles LoRA | tentýž objekt z jiného místa, bez psaní |
| **Vylepšit fotku** | Zvětšit · Opravit starou fotku | SeedVR2 · DLSS 5 · Kandinsky ImageSR 2.0 · Qwen Image 2.1 | zvětšení a doostření; oprava staré nebo poškozené fotky |

**Zvuk, 3D a Chat**

| Karta | Modely | Co dělá |
|---|---|---|
| **Hudba** | YuE2 · [ACE Music](https://acemusic.ai) v1 Flash | celá píseň z textu (styl, text, zpěv), nebo předělání nahrávky |
| **3D model** | TRELLIS.2 / Pixal3D | otexturovaná síť (`.glb`) z jedné fotky |
| **Chat** | místní jazykový model (llama.cpp) | rozhovor s modelem na tvém počítači |

## 🧭 Jak to funguje uvnitř

```mermaid
flowchart LR
    A[📱 Appka] -->|graf karty| C
    W[🖥️ Web na PC] -->|karta + vstupy| S[PocketComfy server :8197]
    S -->|jádro core: stejný graf jako appka| C[ComfyUI]
    A -. volitelně přes server .-> S
    C -->|průběh a výsledky| A
    C -->|průběh a výsledky| W
```

| Složka | Obsah |
|---|---|
| `core/` | jádro karet v čistém Kotlinu: šablony workflow, stavitelé grafů (`comfy/*Builder.kt`), běh karet (`beh/`) |
| `app/` | appka pro Android (Jetpack Compose) |
| `server/src` | služba jádra pro PC (JAR, HTTP API), kterou volá web; stejné stavitele jako appka |
| `server/custom_nodes`, `server/patches` | vlastní uzly pro ComfyUI a skripty se záplatami cizích balíků |
| `pc/launcher` | server na PC (`pocketcomfy_server.py`, port 8197): ComfyUI, jádro, web, hlasy, chat, stahování modelů |
| `pc/install` | instalátor (PowerShell, bez `.exe`), autostart, odinstalace, ověření |
| `pc/manifest` | připnuté verze: ComfyUI, uzly, Python balíčky, modely po kartách |
| `pc/webui` | webové rozhraní (React + Vite + Tailwind) |

Dokumentace PC části: [pc/docs](pc/docs) (instalace, bezpečnost, architektura webu, API běhu karet).

## 🛡️ Pravidla použití

- **Žádné intimní ani sexuální zobrazení skutečných lidí bez jejich výslovného souhlasu.** PocketComfy nesmí sloužit
  ke „svlékání" lidí z fotek ani k deepfake pornografii.
- **Nic, co se týká nezletilých** v sexuálním nebo sugestivním smyslu. Takové zadání se odmítne.
- **Výměnu tváře, postavy a klonování hlasu používej jen se souhlasem lidí**, kterých se týká, a neklam diváky:
  zveřejněný obsah vytvořený AI označ jako uměle vytvořený (EU AI Act, čl. 50).
- Za obsah, který vytvoříš a zveřejníš, odpovídáš ty. Zneužití nahlas přes Issues tohoto repozitáře.

## ⚖️ Licence a upozornění

- Kód appky, jádra, služby jádra a PC části (`pc/`: server, instalátor, web):
  [Functional Source License 1.1, MIT Future License (FSL-1.1-MIT)](LICENSE.md).
  Smíš ho používat, upravovat a sdílet, jen ho nesmíš nabízet jako konkurenční komerční produkt.
- Vlastní uzly pro ComfyUI ve složce `server/custom_nodes`: [MIT](server/custom_nodes/LICENSE).
- Modely pro storyboard SbReader a SbWriter:
  [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models), Apache-2.0.
- Převzaté části a jejich licence: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md), [NOTICE](NOTICE).
- **Repozitář neobsahuje žádné modely ani váhy.** ComfyUI, balíky uzlů a modely instalátor a stránka Modely stahují
  přímo z repozitářů jejich autorů; licence modelů platí pro tebe jako jejich provozovatele. Systémové prompty
  vylepšovačů Qwen-Image 2.1 a MiniMax H3 Image se stahují při prvním použití z oficiálních repozitářů autorů.
- **Licence modelů si zkontroluj sám.** Hlavně: komunitní licence **MiniMax H3** a **MiniMax H3 Image** vylučují použití
  v EU, Spojeném království, Korejské republice a USA bez povolení od MiniMaxu; **Qwen Image 2.1** je jen pro
  nekomerční výzkum a vyhodnocování ([licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE));
  **Higgs TTS 3** je jen pro nekomerční použití; **Fish Audio Drama 3** má Fish Audio Community License;
  **[ACE Music](https://acemusic.ai) v1 Flash** má ACE Music v1 Flash Community License Agreement.
  Stránka Modely na PC licenci ukáže a stahování spustí až po souhlasu.
- Šablony workflow jsou funkční grafy odvozené z oficiálních šablon ComfyUI (Comfy Org, MIT) a komunitních workflow;
  rozšíření obrázku vychází z [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA)
  a výměna tváře stojí na inpaint workflow ACE++ od [Sebastiana Kampha](https://www.patreon.com/sebastiankamph).
  Díky všem autorům.

---

<div align="center">

**Líbí se ti? Nech ⭐ — pomůže to projektu dostat se k dalším lidem, kteří provozují vlastní ComfyUI.**

</div>
