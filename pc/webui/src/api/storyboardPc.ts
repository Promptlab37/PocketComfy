import { t, tk, vetaServeru } from "../i18n";

export type Pisatel = "claude" | "mistni";
export type FormatPolicka = "9:16" | "16:9" | "1:1";
export type KrokPc = "storyboard-plan" | "storyboard-prepis" | "storyboard-list" | "storyboard-oprava";

export interface PlanPc {
  people: { name: string }[];
  scenar: string[];
  panels: unknown[];
  napsal?: string;
  [k: string]: unknown;
}

export interface SouborVystupu {
  soubor: string;
  podslozka: string;
  typ: string;
}

export interface ListPc {
  jmeno: string;
  list: string;
  soubory: SouborVystupu[];
  napsal?: string;
  prelozil?: string;
  seed?: number;
  format?: FormatPolicka;
  reference?: Record<string, string>;
  pred?: string;
  po?: string;
  policko?: number;
}

export interface MuzePsat {
  jde: boolean;
  duvod: string;
}

export interface StavPc {
  kresleni: MuzePsat;
  claude: MuzePsat | null;
  mistni: MuzePsat;
}

const muze = (o: unknown): MuzePsat | null =>
  o && typeof o === "object" ? { jde: !!(o as Record<string, unknown>).k_dispozici, duvod: vetaServeru(o, "duvod") ?? "" } : null;

export async function nactiStavPc(): Promise<StavPc | null> {
  const r = await fetch("/higgs/storyboard-mistne/stav", { cache: "no-store" });
  if (r.status === 404) return null;
  if (!r.ok) throw new Error(t("Služba odpověděla {kod}.", { kod: r.status }));
  const d = (await r.json()) as Record<string, unknown>;
  const p = (d.pisatele ?? {}) as Record<string, unknown>;
  const kresleni = muze(d.kresleni);
  const mistni = muze(p.mistni);
  return kresleni && mistni ? { kresleni, mistni, claude: muze(p.claude) } : null;
}

export const NAZEV_PISATELE: Record<Pisatel, string> = { claude: tk("Claude"), mistni: tk("Místní model") };

export function kdoNapsalPlan(napsal: string | undefined): string | null {
  const kdo = new Set((napsal ?? "").split(",").filter((k) => k === "claude" || k === "mistni"));
  if (kdo.size > 1) return t("Plán psal Claude i místní model.");
  if (kdo.has("claude")) return t("Plán napsal Claude.");
  return kdo.has("mistni") ? t("Plán napsal místní model.") : null;
}

export function kdoPrelozil(prelozil: string | undefined): string | null {
  if (prelozil === "claude") return t("Tvou větu přeložil Claude, políčko nakreslil počítač.");
  return prelozil === "mistni" ? t("Tvou větu přeložil místní model, políčko nakreslil počítač.") : null;
}

const klicJmena = (j: string) => j.trim().toLowerCase();

export function fotkyProPlan(
  plan: PlanPc | null,
  postavy: readonly { jmeno: string; fotka: string | null }[],
  komu: Record<string, string>,
): { fotky: Record<string, string>; bezMista: string[] } {
  const fotky: Record<string, string> = {};
  const bezMista: string[] = [];
  for (const p of postavy) {
    if (!p.fotka || !p.jmeno.trim()) continue;
    const vybrana = komu[klicJmena(p.jmeno)];
    if (vybrana === "") continue;
    const cil = plan?.people.find((x) => klicJmena(x.name) === klicJmena(vybrana ?? p.jmeno));
    if (cil) fotky[cil.name] = p.fotka;
    else bezMista.push(p.jmeno.trim());
  }
  return { fotky, bezMista };
}

export const klicPostavy = klicJmena;
