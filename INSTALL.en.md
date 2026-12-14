*[Česky](INSTALACE.md) · **English***

# Installation

Three parts: **A** — PocketComfy on the PC (server, web interface, ComfyUI, models), **B** — the Android app,
**C** — connecting the app to the PC. Troubleshooting is at the end.

---

## Part A — PocketComfy on the PC

### Requirements

| | minimum | recommended |
|---|---|---|
| system | Windows 10 (2004+) or 11, 64-bit | Windows 11 |
| GPU | NVIDIA with 12 GB VRAM (images) | NVIDIA RTX with 16 GB VRAM or more (video too) |
| NVIDIA driver | 580 or newer | latest from [nvidia.com/drivers](https://www.nvidia.com/drivers) |
| RAM | 32 GB | 64 GB |
| disk | about 15 GB for the program (~2 GB with your own ComfyUI) + models of the selected cards | SSD |

No admin rights are needed and you do not have to install Python, Git or anything else first. The installer uses no
`.exe` files: everything is done by readable PowerShell scripts in [`pc/install`](pc/install). It calculates the disk
space in advance (including the models of the selected cards) and stops before downloading anything if it does not fit.

### One-command install

In PowerShell (Start → type `PowerShell`):

```powershell
irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1"
```

The file is saved first and then run. Do not use `irm … | iex`: the script is saved with a BOM (for Windows
PowerShell 5.1), `iex` would not run it correctly and parameters could not be passed.

If you have the repository downloaded, double-click `pc\install\Nainstalovat-PocketComfy.bat` instead.

Without parameters a **guide** starts (Czech / English). It asks for the language, the mode (**1** = I don't have
ComfyUI, **2** = I have my own ComfyUI), in mode 2 for your ComfyUI folder (the one containing `main.py`) and possibly
its Python, and for the PocketComfy folder (default: the drive with the most free space, `X:\PocketComfy`).

### Mode A: I don't have ComfyUI

The installer builds everything in the chosen folder (`-Root`, e.g. `D:\PocketComfy`):

| Step | What happens |
|---|---|
| tools | Git (system one, otherwise MinGit in `tools\git`) and Python 3.12 (system one, otherwise via uv in `tools\python`); both pinned, SHA-256 checked |
| environment | Python environment `env`, torch per `pc/manifest/python.json`, other packages exactly per the lock `pc/manifest/requirements-lock.txt` |
| ComfyUI | ComfyUI 0.46.1 at a pinned commit (`pc/manifest/comfyui.json`) |
| nodes | node packages at pinned commits (`pc/manifest/custom_nodes.json`) and our nodes from `server/custom_nodes` |
| patches | scripts from `server/patches` (each checks that it patches the file version it was written for) |
| PocketComfy | Java (Temurin 21), the core (`pocketcomfy-core-server.jar`), the web interface and the server config |
| voices | Higgs Audio Studio in its own environment (skip with `-BezHiggs`) |
| autostart | the server starts when you sign in to Windows, without a window |

### Mode B: I have my own ComfyUI

```powershell
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1" -ExistujiciComfy D:\ComfyUI [-Python D:\ComfyUI\venv\Scripts\python.exe]
```

- **Nothing is reinstalled:** ComfyUI, its Python, torch and installed package versions stay as they are; pip gets
  your environment's `pip freeze` as a constraint and may only add what is missing. At the end the installer checks
  that torch did not change.
- Only **missing** node packages are added, at the pinned commit. A package you already have in another version is
  not switched; the installer only warns.
- Patches are applied only to packages the installer added itself or that are at the tested commit.
- If your ComfyUI is older than 0.46.1, the installer warns (it does not change the version).
- Models are downloaded into your ComfyUI models folder; folders from `extra_model_paths.yaml` are respected and the
  file is not changed.
- Java, the core, the web interface and the server go into their own `-Root` folder, not into ComfyUI.
- What the installer added to your ComfyUI is recorded in `<Root>\instalace.json`; uninstalling removes only that.

The installer looks for your ComfyUI's Python in `python_embeded`, `venv` and `.venv` (in the ComfyUI folder and one
level up) and, for a running ComfyUI, from the process on its port. Otherwise pass `-Python`. Restart your ComfyUI
after the installation so that it loads the added nodes.

Useful mode B parameters: `-ComfyAdresa http://127.0.0.1:8189` (another port), `-NespoustetComfy` (the server does
not start ComfyUI itself, it only connects to it). ComfyUI must run on the same PC as the server.

### Models

Models are chosen per card. After installation the **Models** page opens in your browser
(`http://127.0.0.1:8197/sprava-modelu`): pick the cards, accept the licences and the models download in the
background straight from their authors' repositories. Interrupted downloads resume where they stopped.

You can also download them during installation:

```powershell
… -Karty image,talk -Modely ted -SouhlasLicence
```

- `-Karty` = comma-separated card ids, `vse` (all) or `zadne` (none); the installer lists the ids. Without it the
  default cards are used.
- `-Modely ted` downloads the required files of the selected cards, `-Modely overit` only checks the links.
- Without `-SouhlasLicence`, files whose licence needs consent (MiniMax H3, Qwen, FLUX…) are skipped and downloaded
  later from the Models page.
- Some Hugging Face repositories are gated (e.g. FLUX 3): you need an account, accept the licence on the model page
  and enter a Hugging Face token in the web interface under Settings.

Full list of nodes and models per card: [REQUIREMENTS.en.md](REQUIREMENTS.en.md).

### Installer parameters

| Parameter | Meaning |
|---|---|
| `-Root <folder>` | where to install |
| `-ExistujiciComfy <folder>`, `-Python <python.exe>` | mode B |
| `-ComfyAdresa`, `-NespoustetComfy` | mode B: ComfyUI port, do not start ComfyUI automatically |
| `-Karty`, `-Modely`, `-SouhlasLicence` | models (see above) |
| `-Nasucho` | dry run: installs and writes nothing, only prints the plan (what, where, how many GB) |
| `-BezHiggs` | without Higgs voices |
| `-BezAutostartu` | no automatic start at sign-in |
| `-Jazyk cs` / `en`, `-BezDotazu` | guide language, install without questions |
| `-Verze <tag>` | install a specific release (default: the one pinned in `bootstrap.ps1`) |

### After installation

- Web interface: `http://127.0.0.1:8197` — the same cards as the app, gallery, job queue, Models and Settings (look,
  language, Hugging Face and Civitai tokens, address for the app).
- The server is a single process on port 8197; for older app versions it also serves ports 8190 and 8191.
- Install summary: `<Root>\instalace-souhrn.txt`, progress log: `<Root>\install.log`, server logs: `<Root>\logs_server`.
- **Update:** run both install commands again. Finished steps are skipped; an install with your own ComfyUI remembers
  its mode.
- **Uninstall:** `powershell -ExecutionPolicy Bypass -File <Root>\server\pc\install\odinstalovat.ps1 -Root <Root>`
  (`-Nasucho` only lists what would be removed; `-NechatModely` keeps downloaded models). In mode B only the nodes the
  installer added are removed from your ComfyUI.

Details (in Czech): [pc/docs/INSTALACE.md](pc/docs/INSTALACE.md) (English: [pc/docs/INSTALL.en.md](pc/docs/INSTALL.en.md)),
server security: [pc/docs/BEZPECNOST.md](pc/docs/BEZPECNOST.md).

### Film writer: a local model instead of Claude

In the Film card a language model on your own PC reads the script and the storyboard, plans shots from a story and
writes the prompts. Free and without any account. Download the best one, Qwen3.8 27B, on the **Models** page as
**Film writer** (19 GB including the llama.cpp program). It turns on by itself after the download, with nothing to set
up. It needs an NVIDIA card with 24 GB and hands the card over to ComfyUI automatically. On smaller cards the smaller
models in ComfyUI do the writing.

### Claude (optional)

The Film from storyboard and Picture script cards can use Claude through your own Claude Code instead of the local
model. Nothing is shared with anyone else: Claude runs under your account and on your usage limit.

1. Install Claude Code on the PC running PocketComfy per the [official guide](https://code.claude.com/docs/en/setup).
2. Run `claude` in a terminal and sign in with your account.
3. In the app (or the web interface) turn on **Settings → Claude writes the storyboard and prompts**. The switch can
   be turned on once the server reports Claude Code as installed and signed in.

Without Claude the app writes with the local language model in ComfyUI (models in `models/LLM`, see
[REQUIREMENTS.en.md](REQUIREMENTS.en.md)).

### Without the PC part

The app also works with any ComfyUI on your network without PocketComfy for PC. Start ComfyUI with
`--listen 0.0.0.0`, install nodes and models per [REQUIREMENTS.en.md](REQUIREMENTS.en.md) (most easily via
[ComfyUI-Manager](https://github.com/Comfy-Org/ComfyUI-Manager)); the app lists what is missing in
**Settings → What the server is missing → Check server**. Without the PC part there is no web interface, model
management, voices, Chat or automatic ComfyUI start.

---

## Part B — Android app

The easiest way is the signed APK from [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest):
download it to the phone and open it (Android asks to allow installs from unknown sources). The app offers newer
versions itself in Settings.

Building from source:

1. [Android Studio](https://developer.android.com/studio) → **Open** → the repository folder → wait for Gradle sync.
2. On the phone enable **USB debugging** (Settings → About phone → tap Build number 7× → Developer options → USB
   debugging), connect it with a cable and press **▶ Run**.

From the command line (JDK 17 and Android SDK):

```bash
git clone https://github.com/Promptlab37/PocketComfy.git
cd PocketComfy
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
# result: app/build/outputs/apk/debug/app-debug.apk
```

The core service for the PC is built the same way: `./gradlew :server:serverJar` (result
`server/build/libs/pocketcomfy-core-server.jar`), the web interface in `pc/webui`: `npm ci` and `npm run build`.

---

## Part C — Connecting the app to the PC

**At home and away via [Tailscale](https://tailscale.com/download)** (free for personal use, nothing is exposed to
the internet):

1. Install Tailscale on the PC and the phone and sign in with the same account on both.
2. Run the installation again (same commands), or just
   `powershell -ExecutionPolicy Bypass -File <Root>\server\pc\install\autostart.ps1 -Root <Root> -Tailscale`.
   The server becomes reachable in your Tailscale network and the installer prints the address for the app.
3. Paste the address on the app's welcome screen (tap **Test connection**), or later in
   **Settings → ComfyUI server** (button **Save and test**). The bare Tailscale IP also works, the app finds the port.

The address for the app is also shown in the web interface under **Settings**. The server listens only on this PC
(`127.0.0.1`); the `listen` setting in the server config opens it to the whole home network, see
[pc/docs/BEZPECNOST.md](pc/docs/BEZPECNOST.md).

> Android tip: exempt Tailscale from battery optimisation (Settings → Apps → Tailscale → Battery → Unrestricted),
> otherwise the system puts it to sleep and the app reports that the PC is not responding.

First test: in the app **Settings → What the server is missing → Check server**, then the **Image** card, a few
words and **Generate image**.

---

## Troubleshooting

| What you see | What to do |
|---|---|
| "NVIDIA GPU not found" / "driver is too old" | install the latest driver from nvidia.com/drivers and run the installation again |
| "NOT ENOUGH DISK SPACE" | free some space, choose another drive (`-Root`), or count with fewer cards (`-Karty zadne`) |
| "Python of your ComfyUI not found" | start your ComfyUI and repeat the installation, or pass `-Python C:\path\python.exe` |
| the installation stopped halfway (network drop, closed window) | run it again with the same command; each step checks what is already done and continues |
| "TORCH WAS OVERWRITTEN" | a package forced another version; the message explains how to restore it |
| the app says the PC is not responding | turn on Tailscale on the phone and the PC; on the PC open `http://127.0.0.1:8197` |
| a card reports missing models | the app and the web download them by themselves the first time you use the card; download them in advance on the Models page |
| Gradle sync in Android Studio fails | check the connection and JDK 17 (File → Settings → Build Tools → Gradle → Gradle JDK) |
| anything else | logs are in `<Root>\logs_server`, the install log in `<Root>\install.log` |

If you are stuck, open an [Issue](https://github.com/Promptlab37/PocketComfy/issues) and attach the error text and
the end of `install.log`.
