import { aktualniJazyk, t, tk, vetaServeru } from "../i18n";
import { clientId as idKlienta, extraWebu } from "./comfy";
import { noveId, odesliBezpecne, TEXT_UZ_BEZI, type Dohledani } from "./bezpecneOdeslani";

export const JADRO = "/core";

export interface Status {
  server: string;
  verze: string;
  karty: { id: string; title: string }[];
  api: string[];
  zdroje: string;
  sablony: string[];
  comfy: string | null;
  comfyZije: boolean;
  claude?: { povolen: boolean; vychozi: boolean };
}

export interface ModelObrazku {
  id: string;
  title: string;
  popis: string;
  podtitul: string;
  soubor: string;
  kroky: number;
  cfg: number;
  pomery: string[];
}

export interface PomerStran {
  id: string;
  title: string;
  sirka: number;
  vyska: number;
}

export interface NabidkaObrazku {
  modely: ModelObrazku[];
  vychozi: string;
  pomery: PomerStran[];
  krokyMax: number;
  cfgMax: number;
}

export interface Lora {
  name: string;
  strength: number;
}

export interface PozadavekObrazku {
  zadani: string;
  model: string;
  pomer: string;
  seed: number;
  kroky: number;
  cfg: number;
  lory: Lora[];
  flux3Pup: boolean;
  flux3PupOdvazany: boolean;
  qwen21Vylepsit: boolean;
  qwen21Dvak: boolean;
  qwen21Detailer: boolean;
}

export type Graf = Record<string, { class_type: string; inputs: Record<string, unknown>; _meta?: { title?: string } }>;

export interface VysledekGrafu {
  graf: Graf;
  poznamky: string[];
  seed: number;
  kroky: number;
  cfg: number;
}

export interface NabidkaVidea {
  title: string;
  popis: string;
  pomery: PomerStran[];
  vychoziPomer: string;
  sekundyMin: number;
  sekundyMax: number;
  vychoziSekundy: number;
  maxReferenci: number;
}

export interface PozadavekVidea {
  zadani: string;
  sekundy: number;
  pomer: string;
  seed: number;
  rychlaPozornost: boolean;
  lory: Lora[];
  reference: string[];
}

export interface VysledekVidea {
  graf: Graf;
  poznamky: string[];
  seed: number;
  sekundy: number;
  sirka: number;
  vyska: number;
}

export interface NabidkaZvetseni {
  title: string;
  metody: { id: string; title: string; popis: string }[];
  vychoziMetoda: string;
  mrizky: { id: string; strana: number }[];
  vychoziMrizka: string;
  nasobky: number[];
  vychoziNasobek: number;
}

export interface PozadavekZvetseni {
  fotka: string;
  metoda: string;
  mrizka: string;
  nasobek: number;
  seed: number;
}

export interface VysledekZvetseni {
  graf: Graf;
  poznamky: string[];
  seed: number;
  metoda: string;
}

export interface MotorUpravy {
  id: string;
  title: string;
  maxFotek: number;
  kroky: number;
  volbaKroku: boolean;
}

export interface NabidkaUpravy {
  title: string;
  motory: MotorUpravy[];
  vychozi: string;
  krokyMin: number;
  krokyMax: number;
}

export interface PozadavekUpravy {
  zadani: string;
  fotky: string[];
  motor: string;
  seed: number;
  kroky: number;
  detailer: boolean;
  pruhledne: boolean;
  vylepsit: boolean;
  flux3Pup: boolean;
  flux3PupOdvazany: boolean;
  lora: Lora | null;
}

export interface VysledekUpravy {
  graf: Graf;
  poznamky: string[];
  seed: number;
  kroky: number;
  motor: string;
}

export interface NabidkaStoryboardu {
  title: string;
  popis: string;
  pomery: PomerStran[];
  vychoziPomer: string;
  policek: number;
  kroky: number;
  cfg?: number;
  cfgSLorou?: number;
}

export interface NavrhStoryboardu {
  graf: Graf;
  uzelTextu: string;
}

export interface PozadavekStoryboardu {
  dej: string;
  navrh: string;
  pomer: string;
  seed: number;
  lory: Lora[];
}

export interface VysledekStoryboardu {
  graf: Graf;
  poznamky: string[];
  prompt: string;
  seed: number;
  kroky: number;
  sirka: number;
  vyska: number;
}

export class ChybaSluzby extends Error {
  constructor(
    public kod: number,
    zprava: string,
    public duvod: string | null = null,
  ) {
    super(zprava);
  }
}

const VETY_DUVODU: Record<string, string> = {
  navrh_bez_zaberu: tk("Návrh záběrů se nepovedl. Zkus to znovu."),
};

async function zpracuj<T>(odpoved: Response): Promise<T> {
  const text = await odpoved.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!odpoved.ok) {
    const telo = data as { chyba?: string; kod?: string } | null;
    const duvod = telo?.kod ?? null;
    const prelozena = duvod && duvod in VETY_DUVODU && aktualniJazyk() !== "cs" ? t(VETY_DUVODU[duvod]) : null;
    const veta = prelozena ?? vetaServeru(telo) ?? t("Služba odpověděla {kod}.", { kod: odpoved.status });
    throw new ChybaSluzby(odpoved.status, veta, duvod);
  }
  return data as T;
}

export const TEXT_SERVER_NEODPOVIDA = tk("Server PocketComfy neodpovídá. Zkontroluj, že na počítači běží.");

export async function ctiJson<T>(cesta: string): Promise<T> {
  let odpoved: Response;
  try {
    odpoved = await fetch(JADRO + cesta, { cache: "no-store" });
  } catch {
    throw new ChybaSluzby(0, t(TEXT_SERVER_NEODPOVIDA));
  }
  return zpracuj<T>(odpoved);
}

export async function posliJson<T>(cesta: string, telo: unknown): Promise<T> {
  let odpoved: Response;
  try {
    odpoved = await fetch(JADRO + cesta, {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8", "X-PocketComfy-Klient": idKlienta() },
      body: JSON.stringify(telo),
    });
  } catch {
    throw new ChybaSluzby(0, t(TEXT_SERVER_NEODPOVIDA));
  }
  return zpracuj<T>(odpoved);
}

export const nactiStatus = () => ctiJson<Status>("/status");
export const nactiNabidkuObrazku = () => ctiJson<NabidkaObrazku>("/karty/obrazek/modely");
export const postavGrafObrazku = (p: PozadavekObrazku) => posliJson<VysledekGrafu>("/karty/obrazek/graf", p);
export const nactiNabidkuVidea = () => ctiJson<NabidkaVidea>("/karty/video/nabidka");
export const postavGrafVidea = (p: PozadavekVidea) => posliJson<VysledekVidea>("/karty/video/graf", p);
export const nactiNabidkuZvetseni = () => ctiJson<NabidkaZvetseni>("/karty/zvetsit/nabidka");
export const postavGrafZvetseni = (p: PozadavekZvetseni) => posliJson<VysledekZvetseni>("/karty/zvetsit/graf", p);
export const nactiNabidkuUpravy = () => ctiJson<NabidkaUpravy>("/karty/uprava/nabidka");
export const postavGrafUpravy = (p: PozadavekUpravy) => posliJson<VysledekUpravy>("/karty/uprava/graf", p);
export const nactiNabidkuStoryboardu = () => ctiJson<NabidkaStoryboardu>("/karty/storyboard/nabidka");
export const postavNavrhStoryboardu = (dej: string) => posliJson<NavrhStoryboardu>("/karty/storyboard/navrh", { dej });
export const postavGrafStoryboardu = (p: PozadavekStoryboardu) => posliJson<VysledekStoryboardu>("/karty/storyboard/graf", p);
export async function odesliGraf(graf: Graf, clientId: string, karta = "", zadani = "", pomocny = false): Promise<{ prompt_id: string; poznamky: string[] }> {
  const promptId = noveId();
  const { vysledek, poVypadku } = await odesliBezpecne(
    () => posliJson<{ prompt_id: string }>("/komfy/odeslat", { graf, client_id: clientId, prompt_id: promptId, extra_data: extraWebu(karta, zadani, pomocny) }),
    () => dohledejUlohu(promptId),
  );
  return { prompt_id: vysledek.prompt_id, poznamky: poVypadku ? [t(TEXT_UZ_BEZI)] : [] };
}

async function dohledejUlohu(promptId: string): Promise<Dohledani<{ prompt_id: string }>> {
  try {
    const h = await fetch(`${JADRO}/komfy/historie/${encodeURIComponent(promptId)}`, { cache: "no-store" });
    if (!h.ok) return null;
    if (promptId in ((await h.json()) as Record<string, unknown>)) return { prompt_id: promptId };
    const f = await fetch(`${JADRO}/komfy/fronta`, { cache: "no-store" });
    if (!f.ok) return null;
    const q = (await f.json()) as { queue_running?: unknown[][]; queue_pending?: unknown[][] };
    const ve = [...(q.queue_running ?? []), ...(q.queue_pending ?? [])].some((u) => u[1] === promptId);
    return ve ? { prompt_id: promptId } : "nezna";
  } catch {
    return null;
  }
}

export interface HistorieUlohy {
  prompt: [number, string, Graf, Record<string, unknown>, string[]];
  outputs: Record<string, VystupUzlu>;
  status?: { status_str: string; completed: boolean; messages: unknown[] };
}

export interface ObrazekVystupu {
  filename: string;
  subfolder: string;
  type: string;
}

export interface VystupUzlu {
  images?: ObrazekVystupu[];
  text?: string[];
  [dalsi: string]: unknown;
}
