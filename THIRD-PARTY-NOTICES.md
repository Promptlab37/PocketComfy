# Third-party notices

## Bundled in the application

| Component | Licence | Source |
|---|---|---|
| ComfyUI workflow templates (parts of `app/src/main/res/raw/workflow_*.json` are based on them) | MIT, Copyright (c) 2023-present Comfy Org | https://github.com/Comfy-Org/workflow_templates |
| FLUX 3 Image Klein prompt upsampler system prompts (`app/src/main/res/raw/flux3_pup_system_prompts.json`, unmodified) | Apache License 2.0, Black Forest Labs | https://github.com/black-forest-labs/flux-3-image-klein |
| SbWriter system prompt (`app/src/soukrome/main/resources/…/system_sbwriter_v2.txt`, shortened from the node's reference system prompt) | MIT, pytraveler | https://github.com/pytraveler/MiniMax-H3-Prompt-Rewriter-ComfyUI |
| Fonts Unbounded, Manrope, JetBrains Mono | SIL Open Font License 1.1 | `app/src/main/assets/licence_pisma_OFL.txt` |
| AndroidX, Jetpack Compose, Media3 | Apache License 2.0 | https://developer.android.com/jetpack |
| OkHttp | Apache License 2.0 | https://github.com/square/okhttp |
| kotlinx.coroutines | Apache License 2.0 | https://github.com/Kotlin/kotlinx.coroutines |
| SceneView | Apache License 2.0 | https://github.com/SceneView/sceneview-android |
| PdfBox-Android | Apache License 2.0 | https://github.com/TomRoush/PdfBox-Android |
| JSON-java (org.json) | Public Domain | https://github.com/stleary/JSON-java |

Full text of the Apache License 2.0: https://www.apache.org/licenses/LICENSE-2.0.txt
Full text of the MIT License as used by Comfy Org: https://github.com/Comfy-Org/workflow_templates/blob/main/LICENSE

## Downloaded at runtime (not included in this repository)

The prompt-enhancer system prompts below are not distributed with the application. On first use the
application downloads them directly from the official repositories of their authors, and they are used
under the authors' licences:

| Prompts | Licence | Source |
|---|---|---|
| Qwen-Image 2.1 prompt rewriting | Qwen Research License Agreement (non-commercial research and evaluation only) | https://github.com/QwenLM/Qwen-Image-2.1 |
| MiniMax H3 Image prompt enhancement | MiniMax-H3-Image Community License Agreement | https://huggingface.co/MiniMaxAI/MiniMax-H3-Image-PE |

## Models and services you run yourself

The application only sends requests to software you install and operate. It contains no model weights.
The storyboard models SbReader and SbWriter (https://huggingface.co/Promptlab37/PocketComfy-storyboard-models)
are fine-tunes of Huihui-Qwen3-VL-8B-Instruct-abliterated published separately under Apache-2.0.
Check the licence of every model you use, for example MiniMax H3 / H3 Image (territorial restrictions and
an Acceptable Use Policy), Qwen-Image 2.1 (research licence), FLUX 3 Klein (FLUX Kommunity License),
Higgs TTS 3 (non-commercial) and Fish Audio Drama 3 (Fish Audio Community License).
