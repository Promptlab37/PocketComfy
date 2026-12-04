<div align="center">

*[Česky](README.md) · **English***

# 🎬 PocketComfy

### A whole AI studio in your pocket, running on your own PC

**Video · Images · Inpaint & outpaint · Face swap · Upscale · Music · 3D**

A native Android client for your own ComfyUI server. No cloud, no subscription,
no data leaving your home: the phone is a remote control for the machine with
the GPU.

![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-8%2B-3DDC84?logo=android&logoColor=white)
![ComfyUI](https://img.shields.io/badge/ComfyUI-client-1a1a2e)
![License](https://img.shields.io/badge/license-FSL--1.1--MIT-blue)
![Cloud](https://img.shields.io/badge/cloud-0%20%25-success)

<br>

<img src="docs/screenshoty/en-01-allinone.png" width="24%" alt="All in One card">&nbsp;
<img src="docs/screenshoty/en-02-image.png" width="24%" alt="Image card">&nbsp;
<img src="docs/screenshoty/en-03-outpaint.png" width="24%" alt="Inpaint → Extend the image">&nbsp;
<img src="docs/screenshoty/en-04-server-check.png" width="24%" alt="Server check">

</div>

> **Language:** the app speaks English and Czech. It follows your phone's
> language (any language other than Czech gets English); you can force either
> one in **Settings → App → Language**.

---

## Download

**[Latest signed APK](https://github.com/Promptlab37/PocketComfy/releases/latest)**.
Updates are offered right in the app (Settings), no GitHub account needed.
Or build it yourself from this repository, see [Quick start](#-quick-start).

## ⚠️ What you need before you start

PocketComfy is a **client**; it generates nothing on its own:

| | Requirement | Details |
|---|---|---|
| 🖥️ | **PC with an NVIDIA GPU** (developed on 16 GB VRAM) running **[ComfyUI](https://github.com/comfyanonymous/ComfyUI)** | started with `--listen 0.0.0.0` |
| 🧩 | **Custom nodes and models** for the cards you want to use | full list: **[REQUIREMENTS.en.md](REQUIREMENTS.en.md)** · on Windows **[instalace-serveru.bat](instalace-serveru.bat)** installs the node packs and offers the models card by card · whatever is missing, the app tells you |
| 📱 | **An Android phone** (Android 8+) | on the same network as the PC |
| 🌍 | **[Tailscale](https://tailscale.com)** (optional) | free VPN, so the app works away from home, [see INSTALL.en.md](INSTALL.en.md#access-from-anywhere-optional-recommended) |

📖 **Full walkthrough from zero to your first video: [INSTALL.en.md](INSTALL.en.md)**

## ✨ Why you may like it

- 🏠 **100 % local.** Your PC does the work; the app only submits jobs and downloads results.
- 🧠 **Real workflows, not improvisations.** Every card runs a finished workflow template and only substitutes your inputs (photo, prompt, seed, size…). Unit tests guard that nothing else in the graph changes.
- 🔍 **"What's missing on the server" in one tap.** The app compares its workflows with your ComfyUI (`/object_info`) and lists **which node pack to install and which model goes into which folder, with download links**.
- 🔗 **One-tap chaining.** Image → Edit → Inpaint / Extend → Upscale, without downloading and re-uploading.
- 📴 **A network drop never kills a job.** The phone can sleep, the PC keeps computing, the app re-attaches to the run.
- 📋 **Job queue.** Prepare the next job while one is running; runs start one after another.
- ✨ **Prompt enhancer and translator.** A local language model inside your ComfyUI expands a few words into a full prompt, or translates your own language into English.
- 🖌️ **Paint masks with your finger.** Pinch to zoom, brush size, undo, eraser.
- 🗂️ **Gallery** with filters, search, favorites and batch delete.
- 🎨 **Seven looks** to choose from in Settings.

## 🃏 The cards

Cards are grouped into **Video · Image · Audio · 3D**, plus a **Project** board
for planning a film shot by shot and a **Chat** card. Any card you don't use can be hidden in Settings.

**Video**

| Card | Models | What it does |
|---|---|---|
| **All in One** | MiniMax H3 | video from text, an image, references or keyframes; extend a video; character sheet |
| **Dialogue** | MiniMax H3 + Higgs Audio / Fish Audio Drama 3 | characters from photos speak your lines |
| **Long video** | MiniMax H3 | up to six connected segments at once, each with its own prompt |
| **Long MiniMax** | MiniMax H3 | shot after shot of one scene, each continuing from the latent of the previous one |
| **Film from storyboard** | MiniMax H3 + our SbReader / SbWriter | one continuous video from a storyboard, length from the panels; or shots planned from a short story |
| **Picture script** | MiniMax H3 | scenes from pictures or text one after another, with characters and lines |
| **Scene blocking** | MiniMax H3 | you place the characters and the camera, the video is shot from that |
| **Quick video** | MiniMax H3 + 3-step LoRA | three steps at low resolution, latent upscale, two refining steps |
| **LTX 2.5** | LTX 2.5 | video with native sound from text or an image, or a photo speaking a recorded audio track |
| **Character motion** | Wan-Dancer / Wan-Animate 2 | a character from a photo dances to music, or repeats the motion from a video |
| **Edit video** | MiniMax H3 · SCAIL-2 · Wan 2.2 | repaint an object, replace a character, follow a pose, or edit a video by instruction |
| **Enhance video** | SeedVR2 / RTX Video SR · FILM | upscale a video, or make it smoother (frame interpolation) |

**Image**

| Card | Models | What it does |
|---|---|---|
| **Image** | Qwen Image 2.1, FLUX 3 Klein, FLUX.2 Klein 9B, ERNIE Image Turbo, SenseNova U1.6, Ming-Image 0.2, MiniMax H3 Image | a new picture from text |
| **H3 Image** | MiniMax H3 Image | a picture from text, an edit guided by photos, or a storyboard |
| **Storyboard 3×3** | MiniMax H3 Image | nine shots from a story as one storyboard |
| **Image edit** | Qwen Image 2.1, FLUX.2 Klein, FLUX 3 Klein, MiniMax H3 Image, SenseNova U1.6, Ming-Image 0.2 | "give her a red jacket", the face stays |
| **Inpaint** | Flux Fill, FLUX.2 Klein, Qwen Image 2.1 | repaint only the spot you scribbled over; or extend the image in any direction |
| **Camera angle** | Qwen Image Edit 2511 + Multiple Angles LoRA | the same subject from another spot, no typing |
| **Photo restore** | Qwen Image 2.1 | an old or damaged photo as new, including colorization |
| **Face swap** | Qwen Image 2.1 + BFS, or Flux Fill + ACE++ | scribble over the face, pick a new one (only with the consent of the people shown) |
| **Upscale photo** | SeedVR2 · DLSS 5 · Kandinsky ImageSR 2.0 · smart upscale · realistic photo | tiled upscale, sharpening, or grain and depth like a real photo |

**Audio, 3D and Chat**

| Card | Models | What it does |
|---|---|---|
| **Music** | YuE2 | a whole song from text (style, lyrics, vocals), or remake a recording |
| **3D model** | TRELLIS.2 / Pixal3D | a textured mesh (`.glb`) from one photo, orbit it with your finger |
| **Chat** | local language model (llama.cpp) | chat with a model on your PC, the history stays on your phone |

## 🚀 Quick start

> 📖 **Step-by-step guide: [INSTALL.en.md](INSTALL.en.md)**: server, nodes,
> models, building the app, Tailscale and troubleshooting.

1. **Server:** a PC with ComfyUI and an NVIDIA GPU, started with
   `--listen 0.0.0.0`. Custom nodes and models per
   [REQUIREMENTS.en.md](REQUIREMENTS.en.md); you only need what the cards you
   use require. The app lists whatever is missing under **Settings → Check server**.
2. **Install the app:** the signed APK from
   [Releases](https://github.com/Promptlab37/PocketComfy/releases/latest), or build it:

   ```bash
   git clone https://github.com/Promptlab37/PocketComfy.git
   cd PocketComfy
   ./gradlew assembleDebug
   # result: app/build/outputs/apk/debug/app-debug.apk
   ```

3. **First launch:** enter the server address (e.g. `http://192.168.1.23:8188`),
   test the connection, and create.

## 🧭 How it works inside

```mermaid
flowchart LR
    A[📱 Card in the app] -->|substitutes inputs only| B[Workflow template]
    B -->|/prompt| C[🖥️ ComfyUI server]
    C -->|progress over WebSocket| A
    C -->|finished result| D[In-app gallery]
    D -->|one tap| E[Edit → Upscale → …]
```

- `comfy/*Builder.kt`: value substitution into the templates in `res/raw` (tests assert nothing else changes)
- `engine/GenerationEngine.kt`: upload → queue → watch → download; a network drop never kills a run
- `comfy/ServerAudit.kt` + `comfy/Katalog.kt`: templates compared with `/object_info` ("what's missing on the server")

Identifiers are in Czech; this document and [INSTALL.en.md](INSTALL.en.md)
cover what you need to run and modify the app.

## 🔊 Voices and Chat: the launcher on your PC

Higgs Audio, Fish Audio Drama 3 and the Chat card need a small service on the PC with ComfyUI:
[server/spoustec](server/spoustec/NAVOD.md). It is optional; every other card works without it.
Our own ComfyUI nodes (dialogue and music mix, previz) are in [server/custom_nodes](server/custom_nodes).

## 🛡️ Rules of use

- **No intimate or sexual depictions of real people without their explicit consent.** The app must not be used
  to "undress" people in photos or for deepfake pornography.
- **Nothing involving minors** in a sexual or suggestive sense. The app refuses such requests.
- **Use face swap, character replacement and voice cloning only with the consent of the people involved**, and
  don't mislead viewers: label published AI-generated content as artificially generated (EU AI Act, Art. 50).
- You are responsible for the content you create and publish. Report misuse through this repository's Issues.

## ⚖️ License and disclaimers

- App code: [Functional Source License 1.1, MIT Future License (FSL-1.1-MIT)](LICENSE.md).
  You may use, modify and share the app; you may not offer it as a competing commercial product.
  Each version turns into the MIT license two years after its release.
- Our ComfyUI nodes in `server/custom_nodes`: [MIT](server/custom_nodes/LICENSE).
- Our storyboard models SbReader and SbWriter:
  [Promptlab37/PocketComfy-storyboard-models](https://huggingface.co/Promptlab37/PocketComfy-storyboard-models), Apache-2.0.
- Third-party parts and their licenses: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md), [NOTICE](NOTICE).
- **The app contains and distributes no models or weights.** It is a client: it sends requests to ComfyUI
  (and optionally to the launcher) that you install and operate yourself. Model licenses apply to you as their
  operator. The Qwen-Image 2.1 and MiniMax H3 Image enhancer system prompts are downloaded by the app on first
  use from the authors' official repositories.
- **Check the model licenses yourself.** In particular: the **MiniMax H3** and **MiniMax H3 Image** community
  licenses exclude use in the EU, the UK, the Republic of Korea and the USA without authorization from MiniMax;
  **Qwen Image 2.1** is for non-commercial research and evaluation only
  ([license](https://github.com/QwenLM/Qwen-Image-2.1/blob/main/LICENSE)); **Higgs TTS 3** is non-commercial
  only; **Fish Audio Drama 3** has the Fish Audio Community License.
- The workflow templates are functional graphs derived from official ComfyUI templates (Comfy Org, MIT)
  and community workflows; image extension follows
  [ausboss/Qwen-Image-2.1-Outpaint-LoRA](https://huggingface.co/ausboss/Qwen-Image-2.1-Outpaint-LoRA)
  and face swap builds on the ACE++ inpaint workflow by
  [Sebastian Kamph](https://www.patreon.com/sebastiankamph). Thanks to all authors.

---

<div align="center">

**Like it? Leave a ⭐ — it helps the app reach other people running their own ComfyUI.**

</div>
