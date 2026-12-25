import { t, vetaServeru } from "../i18n";

export interface SouborGalerie {
  soubor: string;
  video: boolean;
  druh?: "obrazek" | "video" | "zvuk" | "3d";
  velikost: number;
  cas: number;
  zadani?: string;
  skupina?: string;
}

export const SIRKY_NAHLEDU = [256, 384, 512] as const;

export function adresaNahledu(soubor: string, sirka: number, verze?: string): string {
  const p = new URLSearchParams({ soubor, w: String(sirka) });
  if (verze) p.set("v", verze);
  return `/galerie/nahled?${p.toString()}`;
}

export function verzeSouboru(cas?: number | null, velikost?: number): string | undefined {
  return cas == null ? undefined : `${Math.round(cas * 1000).toString(36)}-${(velikost ?? 0).toString(36)}`;
}

export function srcsetNahledu(soubor: string, verze?: string): string {
  return SIRKY_NAHLEDU.map((w) => `${adresaNahledu(soubor, w, verze)} ${w}w`).join(", ");
}

export interface VysledekSmazani {
  davka: string | null;
  presunuto: string[];
  chyby: { soubor: string; chyba: string }[];
}

async function json<T>(odpoved: Response): Promise<T> {
  const data = (await odpoved.json().catch(() => null)) as (T & { chyba?: string }) | null;
  if (!odpoved.ok) throw new Error(vetaServeru(data) ?? t("Server odpověděl {kod}.", { kod: odpoved.status }));
  return data as T;
}

export const MAX_VYPISU = 5000;

export interface VypisGalerie {
  soubory: SouborGalerie[];
  pocty: Partial<Record<NonNullable<SouborGalerie["druh"]>, number>> | null;
}

export async function nactiSouboryGalerie(): Promise<VypisGalerie | null> {
  const odpoved = await fetch(`/galerie/soubory?max=${MAX_VYPISU}`, { cache: "no-store" });
  if (odpoved.status === 404 || !(odpoved.headers.get("content-type") ?? "").includes("json")) return null;
  const data = await json<{ soubory: SouborGalerie[]; pocty?: VypisGalerie["pocty"] }>(odpoved);
  return { soubory: data.soubory, pocty: data.pocty ?? null };
}

export interface HledaniGalerie {
  soubory: SouborGalerie[];
  pocty: Partial<Record<NonNullable<SouborGalerie["druh"]>, number>>;
  zadaniZnamo: number;
  celkem: number;
  zadaniHotovo: boolean;
}

export async function hledejVGalerii(hledat: string, od: number | null): Promise<HledaniGalerie | null> {
  const parametry = new URLSearchParams({ max: String(MAX_VYPISU) });
  if (hledat) parametry.set("hledat", hledat);
  if (od !== null) parametry.set("od", String(Math.floor(od)));
  const odpoved = await fetch(`/galerie/soubory?${parametry}`, { cache: "no-store" });
  if (odpoved.status === 404 || !(odpoved.headers.get("content-type") ?? "").includes("json")) return null;
  const data = await json<{ soubory: SouborGalerie[]; pocty?: HledaniGalerie["pocty"]; filtr?: boolean; zadani_znamo?: number; celkem?: number; zadani_hotovo?: boolean }>(odpoved);
  if (!data.filtr) return null;
  return {
    soubory: data.soubory,
    pocty: data.pocty ?? {},
    zadaniZnamo: data.zadani_znamo ?? 0,
    celkem: data.celkem ?? data.soubory.length,
    zadaniHotovo: data.zadani_hotovo !== false,
  };
}

export interface ZadaniGalerie {
  zadani: Record<string, string>;
  hotovo: boolean;
}

export async function nactiZadaniGalerie(): Promise<ZadaniGalerie | null> {
  const odpoved = await fetch("/galerie/zadani", { cache: "no-store" });
  if (odpoved.status === 404 || !(odpoved.headers.get("content-type") ?? "").includes("json")) return null;
  const data = await json<{ zadani: Record<string, string>; hotovo?: boolean }>(odpoved);
  return { zadani: data.zadani ?? {}, hotovo: data.hotovo !== false };
}

export async function smazatZGalerie(soubory: string[]): Promise<VysledekSmazani> {
  return json<VysledekSmazani>(
    await fetch("/galerie/smazat", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify({ soubory }),
    }),
  );
}

export async function obnovitDoGalerie(davka: string): Promise<{ obnoveno: string[]; chyby: { soubor: string; chyba: string }[] }> {
  return json(
    await fetch("/galerie/obnovit", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify({ davka }),
    }),
  );
}
