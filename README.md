<div align="center">

***Česky** · [English](README.en.md)*

# 🎬 PocketComfy

### Celé AI studio v kapse, poháněné tvým vlastním počítačem

**Video · Obrázky · Domalování a rozšíření · Výměna tváře · Zvětšení · Hudba · 3D**

Nativní androidí klient pro tvůj vlastní server ComfyUI. Žádný cloud, žádné
předplatné, žádná data neopouštějí domov: telefon je dálkové ovládání počítače
s grafickou kartou.

![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8%2B-3DDC84?logo=android&logoColor=white)
![ComfyUI](https://img.shields.io/badge/ComfyUI-client-1a1a2e)
![License](https://img.shields.io/badge/license-FSL--1.1--MIT-blue)
![Cloud](https://img.shields.io/badge/cloud-0%20%25-success)

<br>

<img src="docs/screenshoty/cs-01-allinone.png" width="24%" alt="Karta All in One">&nbsp;
<img src="docs/screenshoty/cs-02-image.png" width="24%" alt="Karta Obrázek">&nbsp;
<img src="docs/screenshoty/cs-03-outpaint.png" width="24%" alt="Domalovat → Rozšířit obrázek">&nbsp;
<img src="docs/screenshoty/cs-04-server-check.png" width="24%" alt="Kontrola serveru">

</div>

> **Jazyk:** appka mluví česky a anglicky. Řídí se jazykem telefonu (na
> jakémkoli jiném než českém je anglicky); vynutit jde kterýkoli z nich
> v **Nastavení → Aplikace → Jazyk**.

---

## Stažení

**[Nejnovější podepsané APK](https://github.com/Promptlab37/PocketComfy/releases/latest)**.
Aktualizace nabízí přímo appka (v Nastavení), účet na GitHubu není potřeba.
Nebo si ji sestav sám z tohoto repozitáře, viz [Rychlý start](#-rychlý-start).

## ⚠️ Co potřebuješ, než začneš

PocketComfy je **klient**; sám nic negeneruje:

| | Požadavek | Podrobnosti |
|---|---|---|
| 🖥️ | **Počítač s grafikou NVIDIA** (vyvíjeno na 16 GB VRAM) s **[ComfyUI](https://github.com/comfyanonymous/ComfyUI)** | spuštěným s `--listen 0.0.0.0` |
| 🧩 | **Custom nody a modely** pro karty, které chceš používat | úplný seznam: **[POZADAVKY.md](POZADAVKY.md)** · na Windows nainstaluje balíky nodů **[instalace-serveru.bat](instalace-serveru.bat)** a modely nabídne po kartách · co chybí, ti řekne appka |
| 📱 | **Telefon s Androidem** (Android 8+) | ve stejné síti jako počítač |
| 🌍 | **[Tailscale](https://tailscale.com)** (volitelně) | VPN zdarma, aby appka fungovala i mimo domov, [viz INSTALACE.md](INSTALACE.md#přístup-odkudkoli-volitelné-doporučené) |

📖 **Kompletní návod od nuly po první video: [INSTALACE.md](INSTALACE.md)**

## ✨ Proč se ti může líbit

- 🏠 **100 % lokálně.** Práci dělá tvůj počítač; appka jen zadává úlohy a stahuje výsledky.
- 🧠 **Skutečná workflow, žádné improvizace.** Každá karta spouští hotovou šablonu workflow a dosazuje do ní jen tvoje vstupy (fotku, prompt, seed, rozměr…). Unit testy hlídají, že se nic dalšího v grafu nezmění.
- 🔍 **„Co serveru chybí" na jedno klepnutí.** Appka porovná svá workflow s tvým ComfyUI (`/object_info`) a vypíše, **jaký balík nodů doinstalovat a který model patří do které složky, i s odkazy ke stažení**.
- 🔗 **Řetězení na jedno klepnutí.** Obrázek → Úprava → Domalovat / Rozšířit → Zvětšit, bez stahování a nahrávání.
- 📴 **Výpadek sítě úlohu nezabije.** Telefon může usnout, počítač počítá dál a appka se k běhu znovu připojí.
- 📋 **Fronta úloh.** Další úlohu si připravíš, zatímco jedna běží; běhy startují jeden po druhém.
- ✨ **Vylepšovač a překladač promptů.** Místní jazykový model ve tvém ComfyUI rozepíše pár slov na plný prompt, nebo přeloží tvůj jazyk do angličtiny.
- 🖌️ **Masky maluješ prstem.** Zoom dvěma prsty, velikost štětce, zpět, guma.
- 🗂️ **Galerie** s filtry, hledáním, oblíbenými a hromadným mazáním.
- 🎨 **Sedm vzhledů** na výběr v Nastavení.

## 🃏 Karty

Karty jsou seskupené do **Video · Obrázek · Zvuk · 3D**, k tomu nástěnka **Projekt**
na plánování filmu záběr po záběru a karta **Chat**. Kartu, kterou nepoužíváš, můžeš v Nastavení skrýt.

**Video**

| Karta | Modely | Co dělá |
|---|---|---|
| **All in One** | MiniMax H3 | video z textu, obrázku, referencí nebo klíčových snímků; prodloužení videa; list postavy |
| **Dialogy** | MiniMax H3 + Higgs Audio / Fish Audio Drama 3 | postavy z fotek řeknou tvoje repliky |
| **Dlouhé video** | MiniMax H3 | až šest navazujících úseků najednou, každý s vlastním zadáním |
| **Long MiniMax** | MiniMax H3 | záběr po záběru jedné scény, každý navazuje na latent předchozího |
| **Film ze storyboardu** | MiniMax H3 + naše SbReader / SbWriter | ze storyboardu jedno souvislé video, délka podle panelů; nebo záběry naplánuje z krátkého děje |
| **Obrázkový scénář** | MiniMax H3 | scény z obrázků nebo textu za sebou, s postavami a replikami |
| **Režie scény** | MiniMax H3 | rozestavíš postavy a kameru, video se natočí podle nich |
| **Rychlé video** | MiniMax H3 + LoRA na 3 kroky | tři kroky v nízkém rozlišení, zvětšení v latentu, dva dotahovací kroky |
| **LTX 2.5** | LTX 2.5 | video s nativním zvukem z textu nebo obrázku, nebo fotka, která mluví na nahraný zvuk |
| **Pohyb postavy** | Wan-Dancer / Wan-Animate 2 | postava z fotky tančí do hudby, nebo zopakuje pohyb z videa |
| **Upravit video** | MiniMax H3 · SCAIL-2 · Wan 2.2 | přemaluje objekt, vymění postavu, řídí se pózou nebo upraví video podle pokynu |
| **Vylepšit video** | SeedVR2 / RTX Video SR · FILM | zvětší video, nebo ho zplynulí (interpolace snímků) |

**Obrázek**

| Karta | Modely | Co dělá |
|---|---|---|
| **Obrázek** | Qwen Image 2.1, FLUX 3 Klein, FLUX.2 Klein 9B, ERNIE Image Turbo, SenseNova U1.6, Ming-Image 0.2, MiniMax H3 Image | nový obrázek z textu |
| **H3 Image** | MiniMax H3 Image | obrázek z textu, úprava podle fotek nebo storyboard |
| **Storyboard 3×3** | MiniMax H3 Image | z děje devět záběrů jako jeden storyboard |
| **Úprava obrázku** | Qwen Image 2.1, FLUX.2 Klein, FLUX 3 Klein, MiniMax H3 Image, SenseNova U1.6, Ming-Image 0.2 | „dej jí červenou bundu", tvář zůstane |
| **Domalovat** | Flux Fill, FLUX.2 Klein, Qwen Image 2.1 | přemaluje jen místo, které začmáráš; nebo rozšíří obrázek libovolným směrem |
| **Úhel kamery** | Qwen Image Edit 2511 + Multiple Angles LoRA | tentýž objekt z jiného místa, bez psaní |
| **Oprava fotky** | Qwen Image 2.1 | stará nebo poškozená fotka jako nová, včetně kolorizace |
| **Výměna tváře** | Qwen Image 2.1 + BFS, nebo Flux Fill + ACE++ | začmáráš obličej, vybereš nový (jen se souhlasem zobrazených lidí) |
| **Zvětšit fotku** | SeedVR2 · DLSS 5 · Kandinsky ImageSR 2.0 · chytré zvětšení · realistická fotka | zvětšení po dlaždicích, doostření, nebo zrno a hloubka jako u skutečné fotky |

**Zvuk, 3D a Chat**

| Karta | Modely | Co dělá |
|---|---|---|
| **Hudba** | YuE2 | celá píseň z textu (styl, text, zpěv), nebo předělání nahrávky |
| **3D model** | TRELLIS.2 / Pixal3D | otexturovaná síť (`.glb`) z jedné fotky, otáčíš s ní prstem |
| **Chat** | místní jazykový model (llama.cpp) | rozhovor s modelem na tvém počítači, historie zůstává jen v telefonu |

## 🚀 Rychlý start

> 📖 **Návod krok za krokem: [INSTALACE.md](INSTALACE.md)**: server, nody,
> modely, sestavení appky, Tailscale a řešení potíží.

1. **Server:** počítač s ComfyUI a grafikou NVIDIA, spuštěný s
   `--listen 0.0.0.0`. Custom nody a modely podle
   [POZADAVKY.md](POZADAVKY.md); stačí to, co potřebují karty, které
   používáš. Co chybí, vypíše appka v **Nastavení → Zkontrolovat server**.
2. **Instalace appky:** podepsané APK z
   [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest), nebo si ji sestav:

   ```bash
   git clone https://github.com/Promptlab37/PocketComfy.git
   cd PocketComfy
   ./gradlew assembleDebug
   # výsledek: app/build/outputs/apk/debug/app-debug.apk
   ```

3. **První spuštění:** zadej adresu serveru (např. `http://192.168.1.23:8188`),
   otestuj spojení a tvoř.

## 🧭 Jak to funguje uvnitř

```mermaid
flowchart LR
    A[📱 Karta v appce] -->|dosadí jen vstupy| B[Šablona workflow]
    B -->|/prompt| C[🖥️ Server ComfyUI]
    C -->|průběh přes WebSocket| A
    C -->|hotový výsledek| D[Galerie v appce]
    D -->|jedno klepnutí| E[Úprava → Zvětšit → …]
```

- `comfy/*Builder.kt`: dosazení hodnot do šablon v `res/raw` (testy hlídají, že se nic jiného nezmění)
- `engine/GenerationEngine.kt`: nahrání → fronta → sledování → stažení; výpadek sítě běh nezabije
- `comfy/ServerAudit.kt` + `comfy/Katalog.kt`: porovnání šablon s `/object_info` („co serveru chybí")

Komentáře ve zdrojácích jsou česky; tenhle dokument a [INSTALACE.md](INSTALACE.md)
pokrývají, co potřebuješ ke zprovoznění a úpravám appky.

## 🔊 Hlasy a Chat: spouštěč na počítači

Higgs Audio, Fish Audio Drama 3 a karta Chat potřebují malou službu na počítači s ComfyUI:
[server/spoustec](server/spoustec/NAVOD.md). Je volitelná; bez ní fungují všechny ostatní karty.
Vlastní uzly pro ComfyUI (mix dialogů a hudby, previz) jsou v [server/custom_nodes](server/custom_nodes).

## 🛡️ Pravidla použití

- **Žádné intimní ani sexuální zobrazení skutečných lidí bez jejich výslovného souhlasu.** Appka nesmí sloužit ke
  „svlékání" lidí z fotek ani k deepfake pornografii.
- **Nic, co se týká nezletilých** v sexuálním nebo sugestivním smyslu. Appka takové zadání odmítne.
- **Výměnu tváře, postavy a klonování hlasu používej jen se souhlasem lidí**, kterých se týká, a neklam diváky:
  zveřejněný obsah vytvořený AI označ jako uměle vytvořený (EU AI Act, čl. 50).
- Za obsah, který vytvoříš a zveřejníš, odpovídáš ty. Zneužití hlas přes Issues tohoto repozitáře.

## ⚖️ Licence a upozornění

- Kód appky: [Functional Source License 1.1, MIT Future License (FSL-1.1-MIT)](LICENSE.md).
  Appku smíš používat, upravovat a sdílet, jen ji nesmíš nabízet jako konkurenční komerční produkt.
  Každá verze se po dvou letech od zveřejnění sama změní na licenci MIT.
- Vlastní uzly pro ComfyUI ve složce `server/custom_nodes`: [MIT](server/custom_nodes/LICENSE).
- Naše modely pro storyboard SbReader a SbWriter:
  [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models), Apache-2.0.
- Převzaté části a jejich licence: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md), [NOTICE](NOTICE).
- **Appka neobsahuje ani nešíří žádné modely ani váhy.** Je to klient: posílá požadavky do ComfyUI
  (a volitelně do spouštěče), které si instaluješ a provozuješ sám. Licence modelů platí pro tebe jako
  jejich provozovatele. Systémové prompty vylepšovačů Qwen-Image 2.1 a MiniMax H3 Image si appka stáhne
  při prvním použití z oficiálních repozitářů autorů.
- **Licence modelů si zkontroluj sám.** Hlavně: komunitní licence **MiniMax H3** a **MiniMax H3 Image**
  vylučují použití v EU, Spojeném království, Korejské republice a USA bez povolení od MiniMaxu;
  **Qwen Image 2.1** je jen pro nekomerční výzkum a vyhodnocování
  ([licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); **Higgs TTS 3** je jen
  pro nekomerční použití; **Fish Audio Drama 3** má Fish Audio Community License.
- Šablony workflow jsou funkční grafy odvozené z oficiálních šablon ComfyUI (Comfy Org, MIT)
  a komunitních workflow; rozšíření obrázku vychází z
  [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA)
  a výměna tváře stojí na inpaint workflow ACE++ od
  [Sebastiana Kampha](https://www.patreon.com/sebastiankamph). Díky všem autorům.

---

<div align="center">

**Líbí se ti? Nech ⭐ — pomůže to appce dostat se k dalším lidem, kteří provozují vlastní ComfyUI.**

</div>
