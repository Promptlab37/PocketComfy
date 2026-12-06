import { MODY, SKUPINY, type IdKarty } from "./kartyAppky.gen";
import { tk } from "../i18n";

export { MODY, SKUPINY, type IdKarty };

export interface Karta {
  id: IdKarty;
  title: string;
  short: string;
  detail: string;
  skupina: string | null;
  cesta: string;
  vystup: DruhVystupu | null;
}

const POPIS_WEBU: Partial<Record<IdKarty, string>> = {
  ALLINONE: tk("Video z popisu, z fotky nebo z několika fotek. Umí i navázat na hotové video."),
  THREESTEP: tk("Vytvoří video z popisu. Můžeš přidat fotky jako předlohu vzhledu."),
  LONGMM: tk("Delší scéna složená ze záběrů, které na sebe plynule navazují."),
  SBFILM: tk("Z obrázku storyboardu (víc políček s dějem) udělá jedno video."),
  MODEL3D: tk("Z fotky předmětu udělá 3D model, který otevřeš v 3D programu nebo hře."),
  UPSCALE: tk("Zvětší fotku, doostří ji nebo upraví její vzhled podle zvolené metody."),
  MUSIC: tk("Vytvoří hudbu podle popisu stylu. S textem písně přidá i zpěv."),
  SBLIST: tk("Z děje vytvoří přehled záběrů na jednom listu."),
  FACESWAP: tk("Vymění hlavu nebo tvář podle referenční fotky."),
  CHAT: tk("Ptej se jazykového modelu, který běží na tvém počítači."),
  PROJEKT: tk("Plán filmu: záběry v pořadí, ke každému popis a hotový výsledek. Vyrábí se v ostatních kartách."),
};

export const SLUZBY_MODELU: Record<string, string> = {
  higgs: tk("Hlasy (Dialogy, Film ze storyboardu)"),
  whisper: tk("Přepis řeči na text (titulky, kontrola řeči)"),
  seedvc: tk("Změnit hlas"),
  blender: tk("Blender (3D titulky, Režie scény)"),
};

const NAZEV_WEBU: Partial<Record<IdKarty, string>> = {
  IMAGE: tk("Nový obrázek"),
  SBLIST: tk("Nakreslit storyboard"),
  EDIT: tk("Úprava obrázku"),
  ANGLE: tk("Úhel kamery"),
  RESTORE: tk("Oprava fotky"),
  FACESWAP: tk("Výměna tváře"),
  MODEL3D: tk("3D model"),
  LONGMM: tk("Dlouhé video"),
  LONG: tk("Dlouhé video (stará verze)"),
  H3IMAGE: tk("MiniMax H3 Image"),
  DANCE: tk("Dance (nahradil ji Pohyb postavy)"),
  ANIMATE: tk("Wan Animate (nahradil ji Pohyb postavy)"),
  SBFILM: tk("Film ze storyboardu"),
  SCENAR: tk("Obrázkový scénář"),
};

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

export type DruhVystupu = "obrazek" | "video" | "zvuk" | "3d";
const VYSTUP: Record<IdKarty, DruhVystupu | null> = {
  PROJEKT: null,
  CHAT: null,
  ALLINONE: "video",
  TALK: "video",
  LONG: "video",
  THREESTEP: "video",
  DANCE: "video",
  ANIMATE: "video",
  LONGMM: "video",
  SBFILM: "video",
  SCENAR: "video",
  PREVIS: "video",
  POHYB: "video",
  UPRAVA_VIDEA: "video",
  VYLEPSENI_VIDEA: "video",
  IMAGE: "obrazek",
  H3IMAGE: "obrazek",
  SBLIST: "obrazek",
  EDIT: "obrazek",
  ANGLE: "obrazek",
  RESTORE: "obrazek",
  FACESWAP: "obrazek",
  INPAINT: "obrazek",
  UPSCALE: "obrazek",
  MUSIC: "zvuk",
  MODEL3D: "3d",
};

export const KARTY: Karta[] = MODY.map((m) => ({
  ...m,
  title: NAZEV_WEBU[m.id] ?? m.title,
  short: NAZEV_WEBU[m.id] ?? (m.short === m.title ? m.short : m.title),
  detail: POPIS_WEBU[m.id] ?? m.detail,
  skupina: SKUPINY.find((s) => s.karty.includes(m.id))?.id ?? null,
  cesta: CESTY[m.id],
  vystup: VYSTUP[m.id],
}));

const PODLE_ID = new Map(KARTY.map((k) => [k.id, k]));

export function karta(id: IdKarty): Karta {
  return PODLE_ID.get(id)!;
}

export const NABIZENE: IdKarty[] = SKUPINY.flatMap((s) => s.karty);

export function nazevKarty(cesta: string): string {
  return kartaPodleCesty(cesta)?.title ?? "";
}

export function kartaPodleCesty(cesta: string): Karta | null {
  return KARTY.find((k) => cesta === k.cesta || cesta.startsWith(`${k.cesta}/`)) ?? null;
}
