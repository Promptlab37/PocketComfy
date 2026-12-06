import { nastavInfoLor, type InfoLory } from "../ui/lory";
import { t } from "../i18n";

export interface StavPodprocesu {
  bezi: boolean;
  zije: boolean;
  chteno: boolean;
  restarty: number;
  posledni_chyba: string | null;
}

export interface StavServeru {
  server: string;
  verze_serveru: string;
  verze: string;
  sluzby: Record<string, StavPodprocesu>;
  higgs: { nakonfigurovano: boolean; spousti: boolean; port: number | null; zije: boolean | null };
  comfyZije: boolean;
  comfyStartuje?: boolean;
  jadroZije: boolean;
}

export interface AdresaServeru {
  druh: "tailnet" | "lan";
  adresa: string;
  dosazitelna: boolean;
}

export interface Nastaveni {
  tokeny: { hf: boolean; hf_odkud: "config" | "prostredi" | "huggingface-cli" | null; civitai: boolean };
  zapis: boolean;
  listen: string;
  port: number;
  tailscale: { nainstalovany: boolean; ip: string | null; jmeno: string | null; serve: boolean; online?: boolean };
  adresy: AdresaServeru[];
}

async function json<T>(odpoved: Response): Promise<T> {
  const text = await odpoved.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!odpoved.ok) throw new Error((data as { chyba?: string } | null)?.chyba ?? t("Server odpověděl {kod}.", { kod: odpoved.status }));
  return data as T;
}

async function cti<T>(cesta: string): Promise<T> {
  let odpoved: Response;
  try {
    odpoved = await fetch(cesta, { cache: "no-store" });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  return json<T>(odpoved);
}

export const nactiStavServeru = () => cti<StavServeru>("/status");

export type AkceSluzby = "start" | "stop" | "restart";

export class ChybaSluzeb extends Error {
  constructor(
    public kod: number,
    zprava: string,
  ) {
    super(zprava);
  }
}

async function jsonSluzeb<T>(odpoved: Response): Promise<T> {
  const text = await odpoved.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (odpoved.status === 403) throw new ChybaSluzeb(403, t("Tohle jde jen z prohlížeče na počítači, kde server běží."));
  if (!odpoved.ok) throw new ChybaSluzeb(odpoved.status, (data as { chyba?: string } | null)?.chyba ?? t("Server odpověděl {kod}.", { kod: odpoved.status }));
  return data as T;
}

export async function akceSluzby(nazev: string, akce: AkceSluzby, vynutit = false): Promise<{ ok: boolean; zprava: string; sluzba: StavPodprocesu }> {
  let odpoved: Response;
  try {
    odpoved = await fetch(`/sluzby/${encodeURIComponent(nazev)}/${akce}${vynutit ? "?force=1" : ""}`, { method: "POST" });
  } catch {
    throw new ChybaSluzeb(0, t("Server neodpovídá."));
  }
  return jsonSluzeb(odpoved);
}

export async function nactiLogSluzby(nazev: string, radky = 200): Promise<{ sluzba: string; soubor: string; radky: string[] | string }> {
  let odpoved: Response;
  try {
    odpoved = await fetch(`/sluzby/${encodeURIComponent(nazev)}/log?radky=${radky}`, { cache: "no-store" });
  } catch {
    throw new ChybaSluzeb(0, t("Server neodpovídá."));
  }
  return jsonSluzeb(odpoved);
}
export const nactiNastaveni = () => cti<Nastaveni>("/api/nastaveni");

export async function ulozTokeny(tokeny: { hf?: string; civitai?: string }): Promise<{ ok: boolean; overeno: { hf?: boolean | null } }> {
  let odpoved: Response;
  try {
    odpoved = await fetch("/api/nastaveni/tokeny", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify(tokeny),
    });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  return json(odpoved);
}

export async function nactiLory(): Promise<string[]> {
  const [info, popisy] = await Promise.all([
    cti<Record<string, { input?: { required?: { lora_name?: [string[]] } } }>>("/comfy/object_info/LoraLoader"),
    cti<{ lory?: Record<string, InfoLory> }>("/lory/info").catch(() => ({ lory: {} })),
  ]);
  nastavInfoLor(popisy.lory ?? {});
  const seznam = info.LoraLoader?.input?.required?.lora_name?.[0];
  return Array.isArray(seznam) ? seznam : [];
}
