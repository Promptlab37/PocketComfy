
export interface Mistni {
  skryte: readonly string[];
  volby?: readonly string[];
  cekaVolby?: boolean;
  zmeneno: number;
  ceka: boolean;
}

export interface Vzdaleny {
  skryte: readonly string[];
  volby?: readonly string[];
  zmeneno: number;
}

export type Krok =
  | { druh: "nic" }
  | { druh: "prevzit"; skryte: readonly string[]; volby?: readonly string[]; zmeneno: number }
  | { druh: "zapsat"; skryte: readonly string[]; volby?: readonly string[]; zmeneno: number };

export const ZDROJ_UZIVATEL = "uzivatel";

export function teloZapisu(skryte: readonly string[], zmeneno: number, volby?: readonly string[]) {
  return { skryte_karty: [...skryte], ...(volby ? { skryte_volby: [...volby].slice(0, MAX_VOLEB) } : {}), zmeneno, zdroj: ZDROJ_UZIVATEL };
}

const ID = /^[A-Z0-9_]{1,64}$/;
const VOLBA = /^[A-Z0-9_]+\.[A-Za-z0-9_]+$/;
export const MAX_KARET = 100;
export const MAX_VOLEB = 200;

export function platneId(id: unknown): id is string {
  return typeof id === "string" && ID.test(id);
}

export function platnaVolba(klic: unknown): klic is string {
  return typeof klic === "string" && VOLBA.test(klic);
}

export function stejne(a: readonly string[], b: readonly string[]): boolean {
  const mb = new Set(b);
  return new Set(a).size === mb.size && a.every((x) => mb.has(x));
}

export function sluc(mistni: Mistni, server: Vzdaleny, ted: number): Krok {
  const volby = server.volby && mistni.cekaVolby ? { volby: mistni.volby ?? [] } : {};
  if (stejne(mistni.skryte, server.skryte) && (!server.volby || stejne(mistni.volby ?? [], server.volby))) return { druh: "nic" };
  if (mistni.ceka && (server.zmeneno <= 0 || mistni.zmeneno > server.zmeneno)) {
    return { druh: "zapsat", skryte: mistni.skryte, ...volby, zmeneno: mistni.zmeneno > 0 ? mistni.zmeneno : ted };
  }
  if (server.zmeneno <= 0) return { druh: "nic" };
  return { druh: "prevzit", skryte: server.skryte, ...(server.volby ? { volby: server.volby } : {}), zmeneno: server.zmeneno };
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
  const d = data as { skryte_karty?: unknown; skryte_volby?: unknown; zmeneno?: unknown };
  if (!Array.isArray(d.skryte_karty)) return null;
  const zmeneno = typeof d.zmeneno === "number" && Number.isFinite(d.zmeneno) && d.zmeneno > 0 ? d.zmeneno : 0;
  const volby = Array.isArray(d.skryte_volby) ? { volby: [...new Set(d.skryte_volby.filter(platnaVolba))] } : {};
  return { skryte: [...new Set(d.skryte_karty.filter(platneId))], ...volby, zmeneno };
}
