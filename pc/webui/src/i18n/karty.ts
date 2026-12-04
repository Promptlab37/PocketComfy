import { aktualniJazyk } from "./index";

const KARTY_EN: Record<string, string> = {
  allinone: "All in One",
  talk: "Dialogues",
  longmm: "Long MiniMax",
  sbfilm: "Film from storyboard",
  previs: "Scene direction",
  threestep: "Quick video",
  pohyb: "Character motion",
  uprava_videa: "Edit video",
  vylepseni_videa: "Enhance video",
  image: "Image",
  sblist: "Storyboard",
  edit: "Image edit",
  inpaint: "Inpaint",
  angle: "Camera angle",
  restore: "Photo restore",
  faceswap: "Face swap",
  upscale: "Upscale photo",
  model3d: "3D model",
  music: "Music",
  long: "Long video",
  dance: "Dance",
  animate: "Wan Animate",
  hlas: "Change voice",
};

const SLUZBY_EN: Record<string, string> = {
  higgs: "Voices — Higgs Audio v3 (Dialogues, Film from storyboard)",
  whisper: "Whisper large-v3 (subtitles, speech check)",
  seedvc: "Change voice — Seed-VC",
  blender: "Blender (Action 3D subtitles, Scene direction)",
};

const LICENCE_EN: Record<string, string> = {
  "cc-by-nc": "CC BY-NC (non-commercial only)",
  "qwen-research": "Qwen Research License (non-commercial research only)",
  "flux-klein": "FLUX Klein (BFL — accept the licence on Hugging Face)",
  civitai: "Set by the author on Civitai",
  neuvedeno: "See the model page",
};

const anglicky = (slovnik: Record<string, string>, id: string, zeServeru: string) =>
  aktualniJazyk() === "en" ? (slovnik[id] ?? zeServeru) : zeServeru;

export const nazevKarty = (id: string, zeServeru: string) => anglicky(KARTY_EN, id, zeServeru);
export const nazevSluzbyModelu = (id: string, zeServeru: string) => anglicky(SLUZBY_EN, id, zeServeru);
export const nazevLicence = (id: string, zeServeru: string) => anglicky(LICENCE_EN, id, zeServeru);
