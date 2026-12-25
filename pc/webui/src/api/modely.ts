import { lokal, t, tk, vetaServeru } from "../i18n";

export const MODELY = "/modely";

export type StavSouboru = "hotovo" | "chybi" | "ceka" | "bezi" | "pauza" | "overuje" | "chyba" | "soukromy" | "souhlas";

export interface SouborModelu {
  soubor: string;
  slozka: string;
  velikost: number | null;
  licence: string | null;
  soukromy: boolean;
  stav: StavSouboru;
  stazeno: number;
  chyba: string | null;
  chyba_en?: string | null;
  rychlost: number | null;
  karty: Record<string, "nutny" | "volitelny">;
}

export interface KartaModelu {
  id: string;
  nazev: string;
  vychozi: boolean;
  skryta: boolean;
  vybrana: boolean;
  sluzby: string[];
  nutne_celkem: number;
  nutne_hotovo: number;
  volitelne_celkem: number;
  volitelne_hotovo: number;
  gb_nutne: number;
  gb_chybi_nutne: number;
  gb_chybi_vse: number;
  soukrome_chybi: string[];
  licence: string[];
}

export interface PolozkaFronty {
  soubor: string;
  stav: StavSouboru;
  stazeno: number;
  celkem: number | null;
  chyba: string | null;
  chyba_en?: string | null;
  od: string | null;
}

export interface Licence {
  nazev: string;
  souhlas: boolean;
  mimo_uzemi?: string[];
  odkaz?: string;
}

export interface SluzbaModelu {
  id: string;
  nazev: string;
  velikost: number | null;
  licence: string | null;
  cil: string;
  znamo_souboru: number;
  hotovo: number;
  ve_fronte: number;
  stav: "chybi" | "stahuje" | "castecne" | "hotovo";
  stazeno_gb: number;
  rucne?: string | null;
}

export interface PrehledModelu {
  models_dir: string;
  volno: number | null;
  karty: KartaModelu[];
  modely: Record<string, SouborModelu>;
  fronta: PolozkaFronty[];
  souhlasy: string[];
  licence: Record<string, Licence>;
  sluzby: Record<string, SluzbaModelu>;
  bezi: boolean;
  pozastaveno: boolean;
}

export class ChybaStahovace extends Error {
  constructor(
    public kod: number,
    zprava: string,
  ) {
    super(zprava);
  }
}

async function zpracuj<T>(odpoved: Response): Promise<T> {
  const text = await odpoved.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!odpoved.ok) {
    const chyba = vetaServeru(data);
    throw new ChybaStahovace(odpoved.status, chyba ?? t("Server odpověděl {kod}.", { kod: odpoved.status }));
  }
  return data as T;
}

export async function nactiModely(): Promise<PrehledModelu> {
  let odpoved: Response;
  try {
    odpoved = await fetch(MODELY, { cache: "no-store" });
  } catch {
    throw new ChybaStahovace(0, t("Server neodpovídá."));
  }
  return zpracuj<PrehledModelu>(odpoved);
}

async function akce<T>(nazev: string, telo: unknown = {}): Promise<T> {
  let odpoved: Response;
  try {
    odpoved = await fetch(`${MODELY}/${nazev}`, {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify(telo),
    });
  } catch {
    throw new ChybaStahovace(0, t("Server neodpovídá."));
  }
  return zpracuj<T>(odpoved);
}

export interface VysledekZarazeni {
  ok: boolean;
  pridano: string[];
  preskoceno: Record<string, string>;
}

export const stahnout = (p: { karty?: string[]; modely?: string[]; volitelne?: boolean }) =>
  akce<VysledekZarazeni>("stahnout", p);
export const souhlasit = (licence: string) => akce<{ ok: boolean; souhlasy: string[] }>("souhlas", { licence });
export const pozastavit = () => akce<{ ok: boolean }>("pozastavit");
export const pokracovat = () => akce<{ ok: boolean }>("pokracovat");
export const vycistit = () => akce<{ ok: boolean }>("vycistit");
export const zrusit = (soubor: string) => akce<{ ok: boolean }>("zrusit", { soubor });
export const overit = (soubor: string) =>
  akce<{ soubor: string; ok: boolean | null; chyba?: string; sha256?: string }>("overit", { soubor });
export const stahnoutSluzbu = (sluzba: string) => akce<VysledekZarazeni>("sluzba", { sluzba });
export const vybratKarty = (p: { vybrat?: string[]; odebrat?: string[] }) =>
  akce<{ ok: boolean; vybrane: string[]; smazane: Record<string, string[]> }>("karty", p);

export function frontaZije(p: PrehledModelu | undefined): boolean {
  return !!p && (p.bezi || p.fronta.some((f) => f.stav === "ceka" || f.stav === "bezi" || f.stav === "overuje"));
}

export function chybiVybranym(p: PrehledModelu): { karet: number; soubory: number; gb: number } {
  const vybrane = p.karty.filter((k) => k.vybrana);
  const soubory = new Set<string>();
  for (const [nazev, m] of Object.entries(p.modely)) {
    if (m.stav !== "hotovo" && vybrane.some((k) => m.karty[k.id] === "nutny")) soubory.add(nazev);
  }
  let b = 0;
  for (const s of soubory) b += p.modely[s].velikost ?? 0;
  return { karet: vybrane.length, soubory: soubory.size, gb: b / 1e9 };
}

export const KARTY_WEBU = { obrazek: "image", video: "threestep", uprava: "edit", zvetsit: "upscale", storyboard: "sblist" } as const;
const WEBOVE: ReadonlySet<string> = new Set(Object.values(KARTY_WEBU));
export const jeKartaWebu = (id: string) => WEBOVE.has(id);

export function prvniSpusteni(p: PrehledModelu | undefined): boolean {
  if (!p) return false;
  return !p.karty.some((k) => k.vybrana) && !Object.values(p.modely).some((m) => m.stav === "hotovo" && Object.keys(m.karty).length);
}

export function gbChybiKartam(p: PrehledModelu, idKaret: Iterable<string>, volitelne: ReadonlySet<string> = new Set()): number {
  const idcka = [...idKaret];
  let b = 0;
  for (const m of Object.values(p.modely)) {
    if (m.stav === "hotovo") continue;
    if (idcka.some((id) => m.karty[id] === "nutny" || (m.karty[id] === "volitelny" && volitelne.has(id)))) b += m.velikost ?? 0;
  }
  return b / 1e9;
}

export function chybiKarte(p: PrehledModelu, idKarty: string): KontrolaGrafu | null {
  if (!p.karty.some((k) => k.id === idKarty)) return null;
  const chybi = Object.values(p.modely).filter((m) => m.karty[idKarty] === "nutny" && m.stav !== "hotovo");
  if (!chybi.length) return null;
  return { ok: false, chybi, neznam: [], gb_chybi: chybi.reduce((s, m) => s + (m.velikost ?? 0), 0) / 1e9 };
}

export function licenceKeStazeni(p: PrehledModelu, idKarty: string, volitelne = false): string[] {
  const vysledek = new Set<string>();
  for (const m of Object.values(p.modely)) {
    const role = m.karty[idKarty];
    if (!role || (role === "volitelny" && !volitelne) || m.stav === "hotovo" || !m.licence) continue;
    if (p.licence[m.licence]?.souhlas && !p.souhlasy.includes(m.licence)) vysledek.add(m.licence);
  }
  return [...vysledek];
}

export function druhModelu(m: { slozka: string }): string {
  const s = m.slozka.toLowerCase();
  if (s.startsWith("loras/yue2")) return tk("doplněk pro hudbu");
  if (s.startsWith("loras")) return tk("doplněk (LoRA)");
  if (s.startsWith("diffusion_models") || s.startsWith("unet") || s.startsWith("checkpoints")) return tk("hlavní model");
  if (s.startsWith("text_encoders") || s.startsWith("clip")) return tk("model pro čtení zadání");
  if (s.startsWith("vae")) return tk("dekodér obrazu nebo zvuku");
  if (s.startsWith("model_patches") || s.startsWith("controlnet")) return tk("řízení pohybu");
  if (s.startsWith("latent_upscale")) return tk("zvětšovač");
  return tk("další soubor");
}

export function gb(bajty: number | null | undefined, desetinna = 1): string {
  if (bajty == null) return "–";
  return `${(bajty / 1e9).toLocaleString(lokal(), { minimumFractionDigits: desetinna, maximumFractionDigits: desetinna })} GB`;
}

export function mbs(bajtyZaS: number | null | undefined): string {
  if (!bajtyZaS) return "";
  return `${(bajtyZaS / 1e6).toLocaleString(lokal(), { maximumFractionDigits: 0 })} MB/s`;
}

export function zbyva(sekundy: number): string {
  if (!Number.isFinite(sekundy) || sekundy < 0) return "";
  const s = Math.round(sekundy);
  if (s < 60) return `${s} s`;
  const m = Math.round(s / 60);
  if (m < 60) return `${m} min`;
  const h = Math.floor(m / 60);
  return `${h} h ${(m % 60).toString().padStart(2, "0")} min`;
}

export interface KontrolaGrafu {
  ok: boolean;
  chybi: SouborModelu[];
  neznam: string[];
  gb_chybi: number;
}

export async function kontrolaGrafu(graf: unknown): Promise<KontrolaGrafu | null> {
  try {
    return await akce<KontrolaGrafu>("kontrola", { graf });
  } catch {
    return null;
  }
}
