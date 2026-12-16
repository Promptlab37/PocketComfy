import { useQuery } from "@tanstack/react-query";
import { ChybaSluzby, ctiJson, posliJson } from "./jadro";
import { sClaudem } from "../stav/claude";
import { pridejUlohu } from "../stav/ulohy";
import { nazevKarty, type IdKarty } from "../karty/karty";
import { MAX_ZADANI_POPISU } from "./comfy";
import { noveId, odesliBezpecne, TEXT_UZ_BEZI, type Dohledani } from "./bezpecneOdeslani";
import { t } from "../i18n";

export type StavBehu = "CEKA" | "PRIPRAVA" | "PREDKROK" | "FRONTA" | "BEZI" | "HOTOVO" | "CHYBA" | "ZRUSENO";

export interface VysledekBehu {
  soubor: string;
  podslozka: string;
  typ: string;
  druh: string;
  uzel: string;
}

export interface ZaznamBehu {
  id: string;
  karta: string;
  vytvoreno: number;
  stav: StavBehu;
  postup: number;
  poznamka: string | null;
  prubeh?: { krok: number; celkem: number; zbyva_s: number | null; faze: string | null } | null;
  prompt_id: string | null;
  chyba: string | null;
  vysledky: VysledekBehu[];
  texty: string[];
  seed: number | null;
  vylepsene_zadani: string | null;
  stahovani_modelu?: { stazeno: number; celkem: number; souboru: number } | null;
  licence?: LicenceBehu[];
}

export interface LicenceBehu {
  id: string;
  nazev: string;
  odkaz: string;
  mimo_uzemi: string[];
}

export interface TeloBehu {
  karta: IdKarty;
  zadani: Record<string, unknown>;
  vstupy: Record<string, unknown>;
  pocketcomfy?: { karta: string; zadani: string };
  klient_id?: string;
}
export type ZadostBehu = TeloBehu;

export interface PolePopisu {
  jmeno: string;
  typ: string;
  vychozi: unknown;
  vycet?: string[];
}

export interface PopisTridy {
  trida: string;
  vychozi: Record<string, unknown> | null;
  pole: PolePopisu[];
}

export interface PopisKarty {
  id: IdKarty;
  nazev: string;
  sceny: string[];
  t2i: boolean;
  generuje: boolean;
  predkroky: string[];
}

export interface PopisKaret {
  karty: PopisKarty[];
  params: PopisTridy;
  vstupy: PopisTridy;
  sceny: Record<string, PopisTridy>;
  nabidky?: { previs?: NabidkaPrevis; [k: string]: unknown };
}

export interface SadaPrevis {
  id: string;
  interier: boolean;
  sirka: number;
  hloubka: number;
  vyskaStropu: number;
  rozsah: { xOd: number; xDo: number; yOd: number; yDo: number };
  nabytek: Record<string, unknown>[];
}

export interface NabidkaPrevis {
  sady: SadaPrevis[];
  sablony: { id: string; postav: number }[];
}

export const nactiPopisKaret = () => ctiJson<PopisKaret>("/karty");
export const spustBeh = (z: TeloBehu) => posliJson<ZaznamBehu>("/beh", sClaudem(z));
export const nactiBeh = (id: string) => ctiJson<ZaznamBehu>(`/beh/${encodeURIComponent(id)}`);
export const zrusBeh = (id: string) => posliJson<ZaznamBehu>(`/beh/${encodeURIComponent(id)}/zrusit`, {});

async function dohledejBeh(klientId: string): Promise<Dohledani<ZaznamBehu>> {
  try {
    return await ctiJson<ZaznamBehu>(`/beh/klient/${encodeURIComponent(klientId)}`);
  } catch (e) {
    return e instanceof ChybaSluzby && e.kod === 404 ? "nezna" : null;
  }
}

export function usePopisKaret() {
  return useQuery({ queryKey: ["beh", "karty"], queryFn: nactiPopisKaret, staleTime: Infinity, retry: 1 });
}

export function vychoziPole(tr: PopisTridy | undefined, jmeno: string): unknown {
  return tr?.pole.find((p) => p.jmeno === jmeno)?.vychozi;
}

export function hodnotyVyctu(tr: PopisTridy | undefined, jmeno: string): string[] {
  return tr?.pole.find((p) => p.jmeno === jmeno)?.vycet ?? [];
}

export function aspektJadra(popis: PopisKaret | undefined, stitek: string): string | undefined {
  const [w, h] = stitek.split(":");
  return hodnotyVyctu(popis?.params, "aspect").find((a) => a.endsWith(`_${w}_${h}`));
}

export interface PozadavekBehu {
  zadost: TeloBehu;
  klic: string;
  formular: Record<string, unknown>;
}

export interface PopisUlohy {
  cesta: string;
  stitek?: string;
  zadani: string;
  modelTitle: string;
  pomer: string;
  sekundy?: number;
}

export async function odesliBeh(zadost: TeloBehu, popis: PopisUlohy, klic: string, formular: Record<string, unknown>): Promise<string> {
  const nazev = popis.stitek || nazevKarty(popis.cesta);
  const klientId = noveId();
  const { vysledek: z, poVypadku } = await odesliBezpecne(
    () => spustBeh({ ...zadost, pocketcomfy: { karta: nazev, zadani: popis.zadani.slice(0, MAX_ZADANI_POPISU) }, klient_id: klientId }),
    () => dohledejBeh(klientId),
  );
  const pozadavek: PozadavekBehu = { zadost, klic, formular };
  pridejUlohu({
    promptId: `beh:${z.id}`,
    behId: z.id,
    druh: popis.sekundy !== undefined ? "video" : "beh",
    cesta: popis.cesta,
    stitek: popis.stitek,
    tridyUzlu: {},
    odeslano: Date.now(),
    zadani: popis.zadani,
    modelTitle: popis.modelTitle,
    pomer: popis.pomer,
    sekundy: popis.sekundy,
    kroky: 0,
    seed: z.seed ?? 0,
    poznamky: poVypadku ? [t(TEXT_UZ_BEZI)] : [],
    pozadavek,
  });
  return z.id;
}

export function seStejnymSeedem(z: TeloBehu, seed: number): TeloBehu {
  const zadani: Record<string, unknown> = { ...z.zadani };
  const params = (zadani.params as Record<string, unknown> | undefined) ?? {};
  zadani.params = { ...params, seed, randomSeed: false };
  const h3 = zadani.h3ImageScene as Record<string, unknown> | undefined;
  if (h3) zadani.h3ImageScene = { ...h3, seed, nahodnySeed: false };
  return { ...z, zadani };
}

export function sNovymSeedem(z: TeloBehu): TeloBehu {
  const zadani: Record<string, unknown> = { ...z.zadani };
  const params = (zadani.params as Record<string, unknown> | undefined) ?? {};
  zadani.params = { ...params, randomSeed: true };
  const h3 = zadani.h3ImageScene as Record<string, unknown> | undefined;
  if (h3) zadani.h3ImageScene = { ...h3, nahodnySeed: true };
  return { ...z, zadani };
}
