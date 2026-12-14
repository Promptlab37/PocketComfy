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
  ALLINONE: tk("Video z textu, z fotky nebo podle předloh."),
  THREESTEP: tk("Krátké video za zlomek času. Hodí se na vyzkoušení nápadu."),
  LONGMM: tk("Delší scéna po záběrech, které na sebe plynule navazují."),
  IMAGE: tk("Nový obrázek podle popisu. Přidej fotku a obrázek vznikne podle ní."),
  EDIT: tk("Uprav fotku, nebo podle ní vytvoř nový obrázek."),
  ANGLE: tk("Stejný člověk nebo předmět z jiné strany."),
  INPAINT: tk("Označ místo na fotce a napiš, co tam má být."),
  RESTORE: tk("Opraví škrábance, vybledlé barvy a rozmazané obličeje."),
  SCENAR: tk("Poskládej film ze scén s postavami a replikami."),
  SBFILM: tk("Film ze storyboardu nebo přímo z děje."),
  MODEL3D: tk("Z fotky předmětu udělá 3D model, který otevřeš v 3D programu nebo hře."),
  UPSCALE: tk("Větší a ostřejší fotka."),
  MUSIC: tk("Vytvoří hudbu podle popisu stylu. S textem písně přidá i zpěv."),
  SBLIST: tk("Z děje vytvoří přehled záběrů na jednom listu."),
  FACESWAP: tk("Vymění hlavu nebo tvář podle referenční fotky."),
  CHAT: tk("Ptej se jazykového modelu, který běží na tvém počítači."),
};

export const SLUZBY_MODELU: Record<string, string> = {
  higgs: tk("Hlasy (Dialogy, Film ze storyboardu)"),
  whisper: tk("Přepis řeči na text (titulky, kontrola řeči)"),
  seedvc: tk("Změnit hlas"),
  blender: tk("Blender (3D titulky, Režie scény)"),
};

const NAZEV_WEBU: Partial<Record<IdKarty, string>> = {
  IMAGE: tk("Obrázek z textu"),
  SBLIST: tk("Nakreslit storyboard"),
  EDIT: tk("Úprava obrázku"),
  ANGLE: tk("Úhel kamery"),
  RESTORE: tk("Oprava fotky"),
  FACESWAP: tk("Výměna tváře"),
  MODEL3D: tk("3D model"),
  ALLINONE: tk("Video"),
  THREESTEP: tk("Rychlý návrh videa"),
  LONGMM: tk("Navazující záběry"),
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
  PROJEKT: "SBFILM",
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

export type Nastroj = (typeof SKUPINY)[number]["nastroje"][number];
export const NASTROJE: Nastroj[] = SKUPINY.flatMap((s) => s.nastroje);

export function nastrojKarty(id: IdKarty): Nastroj {
  const cil = NAHRADNI[id] ?? id;
  return NASTROJE.find((n) => n.karty.includes(cil)) ?? NASTROJE[0];
}

export function nazevVNabidce(titul: string, mod?: string): { nastroj: string; volba: string | null } | null {
  const m = (mod ? MODY.find((x) => x.id === mod) : undefined) ?? MODY.find((x) => x.title === titul);
  if (!m) return null;
  const cil = NAHRADNI[m.id] ?? m.id;
  const n = NASTROJE.find((x) => x.karty.includes(cil));
  if (!n) return null;
  return { nastroj: n.title, volba: n.karty.length > 1 ? (n.volby[n.karty.indexOf(cil)] ?? null) : null };
}

export const NABIZENE: IdKarty[] = SKUPINY.flatMap((s) => s.karty);

export function nazevKarty(cesta: string): string {
  return kartaPodleCesty(cesta)?.title ?? "";
}

export function kartaPodleCesty(cesta: string): Karta | null {
  return KARTY.find((k) => cesta === k.cesta || cesta.startsWith(`${k.cesta}/`)) ?? null;
}
