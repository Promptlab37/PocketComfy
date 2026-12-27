<div align="center">

*[Česky](README.md) · **English***

# 🎬 PocketComfy

### A whole AI studio in your pocket and in your browser, powered by your own PC

**Video · Images · Inpainting and outpainting · Face swap · Upscaling · Music · 3D**

An Android app and a web interface for your own PC running ComfyUI. No cloud, no subscription, no data leaving your
home: your graphics card does the work, the phone and the browser are just the controls.

![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8%2B-3DDC84?logo=android&logoColor=white)
![Windows](https://img.shields.io/badge/PC-Windows%2010%2F11-0078D4?logo=windows&logoColor=white)
![ComfyUI](https://img.shields.io/badge/ComfyUI-0.46.1-1a1a2e)
![License](https://img.shields.io/badge/license-FSL--1.1--MIT-blue)
![Cloud](https://img.shields.io/badge/cloud-0%20%25-success)

<br>

<img src="docs/screenshoty/en-01-allinone.png" width="24%" alt="Video card">&nbsp;
<img src="docs/screenshoty/en-02-image.png" width="24%" alt="Image card">&nbsp;
<img src="docs/screenshoty/en-03-outpaint.png" width="24%" alt="Retouch → Extend the image">&nbsp;
<img src="docs/screenshoty/en-04-server-check.png" width="24%" alt="Server check">

<br>

<img src="docs/screenshoty/en-web-01.png" width="49%" alt="Web on the PC: Image with a finished result">&nbsp;
<img src="docs/screenshoty/en-web-02.png" width="49%" alt="Web on the PC in the Aurora theme">

</div>

---

## 🚀 Quick start

**What you need:** a Windows 10/11 PC with an NVIDIA graphics card (images from 12 GB VRAM, video from 16 GB VRAM,
driver 580+), at least 32 GB RAM and free disk space: the program takes about 15 GB plus the models of the cards you
want to use (images about 17 GB, MiniMax H3 video about 65 GB). And a phone with Android 8 or newer. No admin rights
and no pre-installed Python are needed.

1. **Install PocketComfy on the PC** with one command in PowerShell ([below](#installing-on-a-pc)). The installer
   downloads everything it needs, the server then starts by itself when you sign in to Windows, and the web interface
   `http://127.0.0.1:8197` opens in your browser on the **Models** page, where you pick what to download right away.
2. **Install the app and connect it to the PC.** Download the APK from
   [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest) and open it on the phone. Install
   [Tailscale](https://tailscale.com/download) (free) on the PC and on the phone and sign in with the same account on
   both: the app then works at home and on the go, and nothing is exposed to the internet. If the PC already has
   Tailscale during installation, the installer sets it up; otherwise the web shows you one command under **Settings**.
   The address for the app is in the web under **Settings** (Copy button). The app asks for it on first start; paste
   it and tap **Test connection**.
3. **First image and video.** The **Image** card: type a few words and tap **Generate image**. Video is made by the
   **Video** card. The app and the web download missing models by themselves the first time you use a card (or
   download them in advance on the Models page, which also shows their size and licence).

**Claude is optional** and off by default: without it, storyboards and prompts are written by a local model on your
PC (see [Claude](#claude-optional)).

## Two parts, one project

| | What it is | Where |
|---|---|---|
| 📱 **Android app** | A client with cards (video, images, audio, 3D, chat), a job queue and a gallery. | `app/`, `core/` |
| 🖥️ **PocketComfy for PC** | A server for a PC with an NVIDIA GPU: starts and supervises ComfyUI, serves the app, provides a **web interface with the same cards as the app** and downloads models for the cards you pick. | `pc/`, `server/` |

Both parts build ComfyUI graphs with **the same code** (`core/`): a card in the web interface sends exactly the same
graph to ComfyUI as the same card in the app. The app also works without the PC part, with any ComfyUI on your
network; the PC part adds installation, model management, voices, chat, the web interface and reliable ComfyUI
start-up.

## Installing on a PC

Windows 10/11 (64-bit), NVIDIA GPU with driver 580 or newer, no admin rights. Open **PowerShell** and run:

```powershell
irm https://raw.githubusercontent.com/Promptlab37/PocketComfy/main/pc/install/bootstrap.ps1 -OutFile "$env:TEMP\pocketcomfy.ps1"
powershell -ExecutionPolicy Bypass -File "$env:TEMP\pocketcomfy.ps1"
```

The installer asks for a language and a mode:

- **I don't have ComfyUI:** installs everything into its own folder (Python, Git, ComfyUI 0.46.1, nodes at tested
  versions, patches, Java, the core, the web interface, voices) and sets it to start when you sign in.
- **I have my own ComfyUI:** uses it as it is. Nothing in it is reinstalled; only missing nodes are added, and our
  part goes into a separate folder.

After installation the **Models** page opens in your browser (anything you skip there, the app and the web download
by themselves the first time you use a card): pick the cards and the models are downloaded straight
from their authors. Full guide, parameters and troubleshooting: **[INSTALL.en.md](INSTALL.en.md)**. Nodes and models:
**[REQUIREMENTS.en.md](REQUIREMENTS.en.md)**.

If you have the repository downloaded, you can run `pc\install\Nainstalovat-PocketComfy.bat` instead.

### Film writer: a local model instead of Claude

In the Film card a language model on your own PC reads the script and the storyboard, plans shots from a story and
writes the prompts. Free and without any account. Download the best one, Qwen3.8 27B, on the **Models** page as
**Film writer** (19 GB including the llama.cpp program). It turns on by itself after the download, with nothing to set
up. It needs an NVIDIA card with 24 GB and hands the card over to ComfyUI automatically. On smaller cards the smaller
models in ComfyUI do the writing.

### Storyboard from a story, drawn on the PC (experimental)

Under **Film → Draw storyboard** (in the web interface in the **Storyboard** card) a switch lets you choose how the storyboard is drawn. The default is **The usual
way**, and nothing changes about it. When you switch to **Locally on the PC**, you just write a story and the PC turns
it into a whole storyboard: a language model writes the script and the panel plan (4, 6 or 9 panels), MiniMax
H3 Image draws the characters and the whole sheet, and single panels can then be fixed with one sentence. The finished
sheet goes straight into Film from storyboard. It is a trial feature: some panels may come out with a mistake. On the
**Models** page download the **Storyboard on the PC (experimental)** card for it: MiniMax H3 Image and its
storyboard LoRA, and optionally the local language model Qwen3.8 27B (the same as Film writer, 19 GB) and Qwen Image
2.1 for fixing panels. The required files are about 50 GB; whatever you already have from other cards is not downloaded again. It needs an
NVIDIA card with 24 GB; the language model and the drawing take turns on it by themselves. When something is missing,
the app says what and offers **Download what is missing**.

**Who writes the plan is chosen right next to the story:** the local model on your PC (the default, no internet), or
**Claude** through your own Claude Code (it uses the limit of your plan). The choice is remembered, never switches by
itself, and both the plan and the finished sheet say who really wrote it. When Claude is not connected or runs out of
its limit, you are told so and offered a switch to the local model. Your PC always draws the sheet, and panels can come
out with mistakes with either choice.

### Claude (optional)

Instead of the local language model, Claude can write the storyboards and film prompts through your own
[Claude Code](https://claude.com/claude-code). Install it on the PC per the [official guide](https://code.claude.com/docs/en/setup), run `claude` in a
terminal and sign in with your account; then turn on **Settings → Claude writes the storyboard and prompts** in the
app. Claude runs under your account and uses the limit of your subscription (or API credit). The switch is off by default and can only be turned on when the server reports Claude Code as installed and
signed in. Without it the app writes with the local model in ComfyUI.

### Assistant: say what you want and the PC makes it

The **Assistant** button is in the app header and in the web menu. Type or dictate in your own words what you want
to create, and attach photos, video or audio if you like (each attachment can be given a role: character,
background, motion reference). Claude on your PC turns it into a plan and the computer carries it out on the
PocketComfy cards. The Assistant drives every card: image, photo edit and retouch, video, talking character, voice
and dialogue, music, storyboard and film including finishing, upscaling, another camera angle, 3D model and work
with files from the gallery, also several steps in a row. A list with examples is on the request screen under
**Everything I can do**.

What Claude chose for you is shown with the plan before you run it; **Change the plan** lets you write what should
be different. When it is not sure, it asks. The phone reads the questions aloud with the voice set in your phone,
listens by itself after reading and asks one question at a time, like a conversation. What cannot be said in words
you do by hand: mark the place in a photo, choose a storyboard panel or a video frame (by tapping or by saying it,
such as "the third one"). The finished result is at the top; change it with a follow-up request or fine-tune it by
hand with **Open in the card**. The order runs on the computer: you can close the app, and the same order shows up
on the phone and in the web UI.

The Assistant needs [Claude Code](https://claude.com/claude-code) installed and signed in on the PC. When it is
missing, the Assistant screen shows the steps for your computer and checks the connection by itself. Claude only
plans and checks the result at the end; everything is still generated on your own graphics card. Your request, the
attached photos and the names from your library of characters and voices go to Claude in the cloud. It runs under
your account and uses the limit of your subscription; one or two calls are usually enough for an order, the
cap is eight. A whole film needs more of them (cap 30). Dictation uses the speech recognition installed on the phone and the browser's
recognition in the web UI (Chrome, Edge).

**A whole video from one request.** Write, for example, "make an ad for my shop, vertical, up to 40 seconds, with
dialogue and music". The Assistant prepares the characters and voices, writes and checks the shot prompts, makes the
film, looks at it and adds music, sound effects, cuts and captions. It can replace a bad shot by itself, and you fix
the finished video with a sentence such as "make the music quieter". Expect tens of minutes to hours depending on your
graphics card. Always play the result: the Assistant checks frames and the speech transcript, it does not hear the
sound. Sound effects come from freely usable recordings (CC0) on the internet.

### Control from Claude Code, Codex and others (MCP)

The PocketComfy server is also an MCP server at `http://127.0.0.1:8197/mcp`. A connected program can use every card,
and with the tools `assistant_start`, `assistant_status`, `assistant_reply` and `assistant_stop` it can hand a whole
video to the Assistant, follow it and have it corrected. In Claude Code run `claude mcp add --transport http
pocketcomfy http://127.0.0.1:8197/mcp`. From another computer you need the server's access token.

## Android app

**[Latest signed APK](https://github.com/Promptlab37/PocketComfy/releases/latest)**. Updates are offered right in
the app (Settings), no GitHub account needed. Or build it yourself, see [INSTALL.en.md](INSTALL.en.md#part-b--android-app).

The app connects to the PC part (the installer prints the address, and the web interface shows it in Settings), or
directly to any ComfyUI started with `--listen 0.0.0.0`. Away from home, use [Tailscale](https://tailscale.com).

> **Language:** the app and the web interface speak English and Czech. The app follows your phone's language; you
> can force one in **Settings → App → Language**, in the web interface in Settings.

## ✨ Highlights

- 🏠 **100 % local.** Your PC does the work; the app and the web interface only submit jobs and show results.
- 🧠 **Real workflows, no improvisation.** Every card runs a finished workflow template and only fills in your
  inputs. Tests make sure nothing else in the graph changes.
- 🖥️ **A web interface on the PC with the same cards as the app**, the same look and the same options, plus a job
  queue, gallery and model management.
- 🔍 **"What is my server missing" in one tap.** The app compares its workflows with your ComfyUI and lists which node
  package to install and which model goes into which folder.
- 📦 **Models per card.** The Models page on the PC shows the size and licence of each card and downloads only what
  you pick.
- 🔗 **Chaining.** Image → Edit → Inpaint / Outpaint → Upscale, without downloading and re-uploading.
- 📴 **A network drop does not kill a job.** The PC keeps working; the app and the web interface reconnect.
- ✨ **Prompt enhancer and translator** running on a local language model in your ComfyUI.
- 🔊 **Voices and Chat** on your PC: Higgs Audio, Fish Audio Drama 3, llama.cpp.
- 🎨 **Seven looks** in the app and on the web (Sage, Aurora, Neon Code, Emerald, Calm Lab, Nebula, Original).

## 🃏 Cards

Thirteen cards grouped into **Video · Image · Audio · 3D · Chat**. The app and the web interface have the same cards.

**Video**

| Card | Options | Models | What it does |
|---|---|---|---|
| **Video** | All options · Quick draft · Continuous shots | MiniMax H3 | video from text, an image, references or keyframes; extension; a longer scene shot by shot |
| **Dialogue** | | MiniMax H3 + Higgs Audio / Fish Audio Drama 3 | characters from photos speak your lines |
| **Film** | From a storyboard · From scenes · Draw storyboard | MiniMax H3 + Qwen3.8 27B or SbReader / SbWriter | a film from a storyboard, a short plot, or scenes with characters and lines |
| **Scene blocking** | | MiniMax H3 | place characters and the camera, the video follows them |
| **Character motion** | | Wan-Dancer / Wan-Animate 2 | a character from a photo dances to music or repeats motion from a video |
| **Edit video** | Change content · Improve quality | MiniMax H3 · SCAIL-2 · Wan 2.2 · SeedVR2 / RTX Video SR · FILM | repaint an object, swap a character, edit by instruction; upscale or smooth a video |

**Image**

| Card | Options | Models | What it does |
|---|---|---|---|
| **Image** | From text · With a photo | Qwen Image 2.1, FLUX 3 Klein, SenseNova U1.6, MiniMax H3 Image | a new image from text; add a photo to edit it or to base a new image on it |
| **Retouch** | Inpaint and extend · Swap the face | Flux Fill, Qwen Image 2.1, BFS, ACE++ | repaints the area you scribble over, extends the image, swaps a face (only with the consent of the people shown) |
| **Camera angle** | | Qwen Image Edit 2511 + Multiple Angles LoRA | the same subject from another viewpoint, no typing |
| **Enhance photo** | Upscale · Restore an old photo | SeedVR2 · DLSS 5 · Kandinsky ImageSR 2.0 · Qwen Image 2.1 | upscaling and sharpening; repair of an old or damaged photo |

**Audio, 3D and Chat**

| Card | Models | What it does |
|---|---|---|
| **Music** | YuE2 · [ACE Music](https://acemusic.ai) v1 Flash | a whole song from text (style, lyrics, vocals), or a remake of a recording |
| **3D model** | TRELLIS.2 / Pixal3D | a textured mesh (`.glb`) from one photo |
| **Chat** | a local language model (llama.cpp) | a conversation with a model on your PC |

## 🧭 How it works

```mermaid
flowchart LR
    A[📱 App] -->|card graph| C
    W[🖥️ Web on the PC] -->|card + inputs| S[PocketComfy server :8197]
    S -->|core: the same graph as the app| C[ComfyUI]
    A -. optionally via the server .-> S
    C -->|progress and results| A
    C -->|progress and results| W
```

| Folder | Contents |
|---|---|
| `core/` | the card core in plain Kotlin: workflow templates, graph builders (`comfy/*Builder.kt`), card runs (`beh/`) |
| `app/` | the Android app (Jetpack Compose) |
| `server/src` | the core service for the PC (JAR, HTTP API) used by the web interface; the same builders as the app |
| `server/custom_nodes`, `server/patches` | our ComfyUI nodes and the scripts that patch third-party packages |
| `pc/launcher` | the PC server (`pocketcomfy_server.py`, port 8197): ComfyUI, the core, the web interface, voices, chat, model downloads |
| `pc/install` | the installer (PowerShell, no `.exe`), autostart, uninstall, verification |
| `pc/manifest` | pinned versions: ComfyUI, nodes, Python packages, models per card |
| `pc/webui` | the web interface (React + Vite + Tailwind) |

PC documentation (mostly in Czech): [pc/docs](pc/docs) — installation, security, web architecture, card run API.

## 🛡️ Rules of use

- **No intimate or sexual depictions of real people without their explicit consent.** PocketComfy must not be used to
  "undress" people from photos or for deepfake pornography.
- **Nothing involving minors** in a sexual or suggestive way. Such requests are refused.
- **Use face swap, character swap and voice cloning only with the consent of the people involved**, and do not mislead
  viewers: label published AI-generated content as artificially generated (EU AI Act, Art. 50).
- You are responsible for what you create and publish. Report misuse via the Issues of this repository.

## ⚖️ Licence and notices

- App, core, core service and PC part (`pc/`: server, installer, web interface):
  [Functional Source License 1.1, MIT Future License (FSL-1.1-MIT)](LICENSE.md).
  You may use, modify and share it, but not offer it as a competing commercial product.
- Our ComfyUI nodes in `server/custom_nodes`: [MIT](server/custom_nodes/LICENSE).
- Storyboard models SbReader and SbWriter:
  [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models), Apache-2.0.
- Third-party parts and their licences: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md), [NOTICE](NOTICE).
- **This repository contains no models or weights.** The installer and the Models page download ComfyUI, node
  packages and models straight from their authors' repositories; model licences apply to you as their operator.
  The system prompts of the Qwen-Image 2.1 and MiniMax H3 Image enhancers are downloaded on first use from the
  authors' official repositories.
- **Check model licences yourself.** In particular: the **MiniMax H3** and **MiniMax H3 Image** community licences
  exclude use in the EU, the United Kingdom, the Republic of Korea and the USA without permission from MiniMax;
  **Qwen Image 2.1** is for non-commercial research and evaluation only
  ([licence](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); **Higgs TTS 3** is non-commercial only;
  **Fish Audio Drama 3** uses the Fish Audio Community License; **[ACE Music](https://acemusic.ai) v1 Flash** uses the
  ACE Music v1 Flash Community License Agreement. The Models page on the PC shows the licence and
  starts the download only after you accept it.
- The workflow templates are functional graphs derived from the official ComfyUI templates (Comfy Org, MIT) and
  community workflows; outpainting is based on
  [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA) and face swap
  builds on the ACE++ inpaint workflow by [Sebastian Kamph](https://www.patreon.com/sebastiankamph). Thanks to all
  the authors.

---

<div align="center">

**Like it? Leave a ⭐ — it helps the project reach more people who run their own ComfyUI.**

</div>
