
export interface Mistni {
  skryte: readonly string[];
  zmeneno: number;
  ceka: boolean;
}

export interface Vzdaleny {
  skryte: readonly string[];
  zmeneno: number;
}

export type Krok =
  | { druh: "nic" }
  | { druh: "prevzit"; skryte: readonly string[]; zmeneno: number }
  | { druh: "zapsat"; skryte: readonly string[]; zmeneno: number };

export const ZDROJ_UZIVATEL = "uzivatel";

export function teloZapisu(skryte: readonly string[], zmeneno: number) {
  return { skryte_karty: [...skryte], zmeneno, zdroj: ZDROJ_UZIVATEL };
}

const ID = /^[A-Z0-9_]{1,64}$/;
export const MAX_KARET = 100;

export function platneId(id: unknown): id is string {
  return typeof id === "string" && ID.test(id);
}

function stejne(a: readonly string[], b: readonly string[]): boolean {
  const mb = new Set(b);
  return new Set(a).size === mb.size && a.every((x) => mb.has(x));
}

export function sluc(mistni: Mistni, server: Vzdaleny, ted: number): Krok {
  if (stejne(mistni.skryte, server.skryte)) return { druh: "nic" };
  if (mistni.ceka && (server.zmeneno <= 0 || mistni.zmeneno > server.zmeneno)) {
    return { druh: "zapsat", skryte: mistni.skryte, zmeneno: mistni.zmeneno > 0 ? mistni.zmeneno : ted };
  }
  if (server.zmeneno <= 0) return { druh: "nic" };
  return { druh: "prevzit", skryte: server.skryte, zmeneno: server.zmeneno };
}

export function casZmeny(ted: number, znamyCasServeru: number): number {
  return Math.max(ted, znamyCasServeru + 1);
}

export function cizi(zeServeru: readonly string[], nabizene: readonly string[]): string[] {
  return zeServeru.filter((id) => platneId(id) && !nabizene.includes(id));
}

export function kOdeslani(skryte: readonly string[], ciziId: readonly string[], nabizene: readonly string[]): string[] {
  const vse = [...nabizene.filter((id) => skryte.includes(id)), ...ciziId.filter(platneId)];
  return [...new Set(vse)].slice(0, MAX_KARET);
}

export function prevezmi(zeServeru: readonly string[], nabizene: readonly string[]): string[] {
  const karty = nabizene.filter((id) => zeServeru.includes(id));
  return karty.length === nabizene.length ? karty.slice(1) : karty;
}

export function rozeber(data: unknown): Vzdaleny | null {
  if (!data || typeof data !== "object") return null;
  const d = data as { skryte_karty?: unknown; zmeneno?: unknown };
  if (!Array.isArray(d.skryte_karty)) return null;
  const zmeneno = typeof d.zmeneno === "number" && Number.isFinite(d.zmeneno) && d.zmeneno > 0 ? d.zmeneno : 0;
  return { skryte: [...new Set(d.skryte_karty.filter(platneId))], zmeneno };
}
