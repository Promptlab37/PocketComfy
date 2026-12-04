import { MODY, SKUPINY, type IdKarty } from "./kartyAppky.gen";

export { MODY, SKUPINY, type IdKarty };

export interface Karta {
  id: IdKarty;
  title: string;
  short: string;
  detail: string;
  skupina: string | null;
  cesta: string;
}

const CESTY: Record<IdKarty, string> = {
  PROJEKT: "/projekt",
  ALLINONE: "/all-in-one",
  TALK: "/dialogy",
  LONG: "/dlouhe-video",
  THREESTEP: "/video",
  IMAGE: "/obrazek",
  H3IMAGE: "/h3-image",
  SBLIST: "/storyboard",
  EDIT: "/uprava",
  ANGLE: "/uhel-kamery",
  RESTORE: "/oprava-fotky",
  FACESWAP: "/vymena-tvare",
  INPAINT: "/domalovat",
  MODEL3D: "/3d-model",
  UPSCALE: "/zvetsit",
  MUSIC: "/hudba",
  DANCE: "/dance",
  ANIMATE: "/wan-animate",
  LONGMM: "/long-minimax",
  SBFILM: "/film-ze-storyboardu",
  SCENAR: "/obrazkovy-scenar",
  PREVIS: "/rezie-sceny",
  POHYB: "/pohyb-postavy",
  UPRAVA_VIDEA: "/upravit-video",
  VYLEPSENI_VIDEA: "/vylepsit-video",
  CHAT: "/chat",
};

export const NAHRADNI: Partial<Record<IdKarty, IdKarty>> = {
  LONG: "LONGMM",
  DANCE: "POHYB",
  ANIMATE: "POHYB",
  H3IMAGE: "IMAGE",
};

export const VIDEO_KARTY = new Set<IdKarty>([
  "ALLINONE",
  "TALK",
  "LONG",
  "DANCE",
  "LONGMM",
  "SBFILM",
  "SCENAR",
  "ANIMATE",
  "THREESTEP",
  "POHYB",
  "PREVIS",
  "UPRAVA_VIDEA",
  "VYLEPSENI_VIDEA",
]);

export const KARTY: Karta[] = MODY.map((m) => ({
  ...m,
  skupina: SKUPINY.find((s) => s.karty.includes(m.id))?.id ?? null,
  cesta: CESTY[m.id],
}));

const PODLE_ID = new Map(KARTY.map((k) => [k.id, k]));

export function karta(id: IdKarty): Karta {
  return PODLE_ID.get(id)!;
}

export const NABIZENE: IdKarty[] = SKUPINY.flatMap((s) => s.karty);

export function kartaPodleCesty(cesta: string): Karta | null {
  return KARTY.find((k) => cesta === k.cesta || cesta.startsWith(`${k.cesta}/`)) ?? null;
}
