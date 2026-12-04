*[Česky](README.md) · English*

# PocketComfy for PC

The server part of PocketComfy for a Windows PC with an NVIDIA GPU: a single process on port 8197 starts and
supervises ComfyUI, the core service and the web interface, and serves the Android app, voices (Higgs Audio, Fish
Audio Drama 3), Chat and model downloads.

- Installation and connecting the app: [INSTALL.en.md](../INSTALL.en.md) · [INSTALACE.md](../INSTALACE.md)
- Nodes and models per card: [REQUIREMENTS.en.md](../REQUIREMENTS.en.md)
- Installer details: [docs/INSTALL.en.md](docs/INSTALL.en.md); security, web architecture and the card run API are
  documented in Czech in [docs/](docs)

| Folder | Contents |
|---|---|
| `launcher/` | `pocketcomfy_server.py` (server on port 8197, plus 8190/8191 for older apps), voice, chat, speech transcription, gallery and model download services; settings in `config.json` (template `config.example.json`, described in `launcher/NAVOD.md`) |
| `install/` | `bootstrap.ps1` (one-command install), `install.ps1` (both modes), `autostart.ps1`, `odinstalovat.ps1` (uninstall), `over.ps1` (verification), `Nainstalovat-PocketComfy.bat` |
| `manifest/` | pinned versions of ComfyUI, nodes and Python packages; models per card with sizes and SHA-256 |
| `webui/` | the web interface (React + Vite + Tailwind): `npm ci`, `npm run build`, development `npm run dev` |
| `docs/` | documentation |

The core (`pocketcomfy-core-server.jar`) is built from the `server/` folder at the repository root
(`./gradlew :server:serverJar`); the installer downloads it together with the web interface from a release, per
`manifest/artefakty.json`.

Licence: [FSL-1.1-MIT](../LICENSE.md), the same as the whole repository.
