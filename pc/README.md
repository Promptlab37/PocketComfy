*Česky · [English](README.en.md)*

# PocketComfy pro PC

Serverová část PocketComfy pro počítač s Windows a grafikou NVIDIA: jeden proces na portu 8197 spouští a hlídá
ComfyUI, službu jádra a webové rozhraní, obsluhuje appku pro Android, hlasy (Higgs Audio, Fish Audio Drama 3), Chat
a stahování modelů.

- Instalace a připojení appky: [INSTALACE.md](../INSTALACE.md) · [INSTALL.en.md](../INSTALL.en.md)
- Uzly a modely po kartách: [POZADAVKY.md](../POZADAVKY.md)
- Podrobnosti instalátoru: [docs/INSTALACE.md](docs/INSTALACE.md), bezpečnost: [docs/BEZPECNOST.md](docs/BEZPECNOST.md),
  architektura webu: [docs/WEBUI.md](docs/WEBUI.md), API běhu karet: [docs/API_BEH.md](docs/API_BEH.md)

| Složka | Obsah |
|---|---|
| `launcher/` | `pocketcomfy_server.py` (server na portu 8197, pro starší appky i 8190/8191), služby hlasů, chatu, přepisu řeči, galerie a stahování modelů; nastavení v `config.json` (vzor `config.example.json`, popis `launcher/NAVOD.md`) |
| `install/` | `bootstrap.ps1` (instalace jedním příkazem), `install.ps1` (oba režimy), `autostart.ps1`, `odinstalovat.ps1`, `over.ps1` (ověření), `Nainstalovat-PocketComfy.bat` |
| `manifest/` | připnuté verze ComfyUI, uzlů a Python balíčků, modely po kartách s velikostmi a SHA-256 |
| `webui/` | webové rozhraní (React + Vite + Tailwind): `npm ci`, `npm run build`, vývoj `npm run dev` |
| `docs/` | dokumentace |

Jádro (`pocketcomfy-core-server.jar`) se staví ze složky `server/` v kořeni repozitáře (`./gradlew :server:serverJar`)
a s webem ho instalátor stahuje z vydání podle `manifest/artefakty.json`.

Licence: [FSL-1.1-MIT](../LICENSE.md), stejně jako celý repozitář.
