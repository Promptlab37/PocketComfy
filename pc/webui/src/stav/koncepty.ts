
export type Pole = Record<string, unknown>;

export interface Koncept {
  karta: string;
  verze: number;
  zmeneno: number;
  zdroj: string;
  zarizeni: string;
  popis: string;
  pole: Pole;
}

export interface Shrnuti {
  karta: string;
  zmeneno: number;
  zdroj: string;
  zarizeni: string;
  popis: string;
}

export const VERZE = 1;
export const ZDROJ_WEB = "web";
export const ZDROJ_ASISTENT = "asistent";
export const MAX_POPIS = 120;
export const KARTY_KONCEPTU = ["IMAGE", "EDIT", "THREESTEP", "ALLINONE", "UPSCALE", "INPAINT", "SBLIST", "SBFILM", "TALK", "MUSIC", "UPRAVA_VIDEA"] as const;

export interface Mistni {
  znamy: number;
  ceka: boolean;
}

export type Krok = { druh: "nic" } | { druh: "prevzit"; k: Koncept } | { druh: "nabidnout"; k: Koncept };

export function rozhodni(server: Koncept | null, ja: string, mistni: Mistni, prazdna: boolean): Krok {
  if (!server) return { druh: "nic" };
  if (server.zarizeni && server.zarizeni === ja) return { druh: "nic" };
  if (server.zmeneno <= mistni.znamy) return { druh: "nic" };
  if (prazdna && !mistni.ceka) return { druh: "prevzit", k: server };
  return { druh: "nabidnout", k: server };
}

export function casZapisu(ted: number, znamy: number): number {
  return Math.max(ted, znamy + 1);
}

const TEXTY = ["prompt", "dej", "scenar", "text", "styl", "popis", "sceneNote", "nazev", "look"];
const SOUBORY = new Set([
  "source", "person", "mask", "image", "file", "storyboard", "soubor", "predloha", "video", "prostredi", "obrazky",
  "refVideo", "sourceVideo", "postava", "zadaniReference",
]);

function jeObjekt(h: unknown): h is Record<string, unknown> {
  return !!h && typeof h === "object" && !Array.isArray(h);
}

function maObsah(h: unknown): boolean {
  if (Array.isArray(h)) return h.some(maObsah);
  if (!jeObjekt(h)) return false;
  return Object.entries(h).some(([k, v]) => {
    if ((TEXTY.includes(k) || SOUBORY.has(k)) && typeof v === "string") return v.trim() !== "";
    if (SOUBORY.has(k) && Array.isArray(v)) return v.some((x) => typeof x === "string" && x.trim() !== "");
    return maObsah(v);
  });
}

export function prazdne(pole: Pole): boolean {
  return !maObsah(pole);
}

function prvniText(h: unknown): string | null {
  if (Array.isArray(h)) {
    for (const x of h) {
      const t = prvniText(x);
      if (t) return t;
    }
    return null;
  }
  if (!jeObjekt(h)) return null;
  for (const k of TEXTY) {
    const v = h[k];
    if (typeof v === "string" && v.trim()) return v;
  }
  for (const k of Object.keys(h).toSorted()) {
    const t = prvniText(h[k]);
    if (t) return t;
  }
  return null;
}

export function popis(pole: Pole): string {
  return (prvniText(pole) ?? "").split(/\s+/).filter(Boolean).join(" ").slice(0, MAX_POPIS);
}

export function sluc(stare: Pole | null | undefined, nove: Pole): Pole {
  const v: Pole = stare ? (JSON.parse(JSON.stringify(stare)) as Pole) : {};
  for (const [k, b] of Object.entries(nove)) {
    const a = v[k];
    v[k] = jeObjekt(a) && jeObjekt(b) ? sluc(a, b) : b;
  }
  return v;
}

export function stejne(a: unknown, b: unknown): boolean {
  if ((a === null || a === undefined) && (b === null || b === undefined)) return true;
  if (Array.isArray(a) && Array.isArray(b)) return a.length === b.length && a.every((x, i) => stejne(x, b[i]));
  if (jeObjekt(a) && jeObjekt(b)) {
    return [...new Set([...Object.keys(a), ...Object.keys(b)])].every((k) => stejne(a[k], b[k]));
  }
  return a === b;
}

const ID = /^[A-Z0-9_]{1,64}$/;
const cislo = (x: unknown) => (typeof x === "number" && Number.isFinite(x) && x > 0 ? x : 0);

export function rozeber(data: unknown): Koncept | null {
  if (!jeObjekt(data)) return null;
  const karta = data.karta;
  if (typeof karta !== "string" || !ID.test(karta) || !jeObjekt(data.pole)) return null;
  return {
    karta,
    verze: typeof data.verze === "number" ? data.verze : VERZE,
    zmeneno: cislo(data.zmeneno),
    zdroj: typeof data.zdroj === "string" ? data.zdroj : "",
    zarizeni: typeof data.zarizeni === "string" ? data.zarizeni : "",
    popis: typeof data.popis === "string" ? data.popis : "",
    pole: data.pole,
  };
}

export function rozeberSeznam(data: unknown): Shrnuti[] {
  if (!jeObjekt(data) || !Array.isArray(data.koncepty)) return [];
  return data.koncepty
    .filter(jeObjekt)
    .filter((o) => typeof o.karta === "string" && o.karta)
    .map((o) => ({
      karta: o.karta as string,
      zmeneno: typeof o.zmeneno === "number" ? o.zmeneno : 0,
      zdroj: typeof o.zdroj === "string" ? o.zdroj : "",
      zarizeni: typeof o.zarizeni === "string" ? o.zarizeni : "",
      popis: typeof o.popis === "string" ? o.popis : "",
    }))
    .toSorted((a, b) => b.zmeneno - a.zmeneno);
}

export function naposledy(seznam: readonly Shrnuti[], ja: string, umi: readonly string[], ted: number, max = 4, stariMs = 7 * 24 * 3600 * 1000): Shrnuti[] {
  return seznam
    .filter((s) => s.zarizeni !== ja && umi.includes(s.karta) && ted - s.zmeneno <= stariMs)
    .toSorted((a, b) => b.zmeneno - a.zmeneno)
    .slice(0, max);
}
