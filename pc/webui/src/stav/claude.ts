import { useSyncExternalStore } from "react";
import { t, tk } from "../i18n";

const KLIC_STARY = "pocketcomfy.claudePise";

function ctiStary(): string | null {
  try {
    return localStorage.getItem(KLIC_STARY);
  } catch {
    return null;
  }
}

function smazStary() {
  staraVypnuta = false;
  try {
    localStorage.removeItem(KLIC_STARY);
  } catch {
  }
}

let staraVypnuta = ctiStary() === "0";
if (!staraVypnuta && ctiStary() !== null) smazStary();
let volbaNaPc: VolbaPisare | null = null;
let pisarNeznamyServer = false;

function zapamatujPisare(s: StavPisare) {
  volbaNaPc = s.volba;
  if (staraVypnuta && s.volba !== "auto") smazStary();
}

let prevod: Promise<void> | null = null;

export function prevedStarouVolbu(): Promise<void> {
  if (!staraVypnuta || pisarNeznamyServer || typeof window === "undefined") return Promise.resolve();
  prevod ??= (async () => {
    try {
      const s = await nactiPisare();
      if (s.volba === "auto") await nastavPisare("mistni");
    } catch {
    } finally {
      prevod = null;
    }
  })();
  return prevod;
}

const posluchaci = new Set<() => void>();

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

const KLIC_POKYNY = "pocketcomfy.claudePokyny";
export const POKYNY_MAX = 4000;

function ctiPokyny(): string {
  try {
    return localStorage.getItem(KLIC_POKYNY) ?? "";
  } catch {
    return "";
  }
}

let pokyny: string = ctiPokyny();

export function useClaudePokyny(): string {
  return useSyncExternalStore(odebirej, () => pokyny, () => pokyny);
}

export function nastavClaudePokyny(text: string) {
  pokyny = text.slice(0, POKYNY_MAX);
  try {
    if (pokyny) localStorage.setItem(KLIC_POKYNY, pokyny);
    else localStorage.removeItem(KLIC_POKYNY);
  } catch {
  }
  posluchaci.forEach((p) => p());
}

export function sClaudem<T>(telo: T): T {
  if (telo === null || typeof telo !== "object" || Array.isArray(telo)) return telo;
  const navic: Record<string, unknown> = {};
  if (staraVypnuta && volbaNaPc !== "claude" && volbaNaPc !== "mistni" && !("claude" in telo)) {
    navic.claude = false;
    void prevedStarouVolbu();
  }
  const p = pokyny.trim();
  if (p && !("claudePokyny" in telo)) navic.claudePokyny = p;
  return Object.keys(navic).length ? ({ ...telo, ...navic } as T) : telo;
}

export type VolbaPisare = "claude" | "mistni" | "auto";
export type KdoPise = "claude" | "mistni" | "nikdo";

export interface StavPisare {
  volba: VolbaPisare;
  pise: KdoPise;
  mistni_k_dispozici: boolean;
  mistni_duvod: string;
  mistni_stazeny: boolean;
  ulozeno?: boolean;
  claude: StavClauda | null;
}

export class PisarNeznamy extends Error {}

function naStavClauda(d: unknown): StavClauda | null {
  if (!d || typeof d !== "object") return null;
  const c = d as Partial<StavClauda>;
  return { nainstalovany: !!c.nainstalovany, prihlaseny: !!c.prihlaseny, verze: c.verze ?? "", hlaska: c.hlaska ?? "", mistni: !!c.mistni };
}

function naStavPisare(d: unknown): StavPisare {
  const o = (d ?? {}) as Record<string, unknown>;
  const volba: VolbaPisare = o.volba === "claude" || o.volba === "mistni" ? o.volba : "auto";
  const pise: KdoPise = o.pise === "claude" || o.pise === "mistni" ? o.pise : "nikdo";
  return {
    volba,
    pise,
    mistni_k_dispozici: o.mistni_k_dispozici === true,
    mistni_duvod: typeof o.mistni_duvod === "string" ? o.mistni_duvod : "",
    mistni_stazeny: typeof o.mistni_stazeny === "boolean" ? o.mistni_stazeny : o.mistni_k_dispozici === true,
    ulozeno: typeof o.ulozeno === "boolean" ? o.ulozeno : undefined,
    claude: naStavClauda(o.claude),
  };
}

async function odpovedPisare(r: Response): Promise<StavPisare> {
  if (r.status === 404) pisarNeznamyServer = true;
  if (r.status === 404) throw new PisarNeznamy(t("Server na počítači je starší a tuhle volbu ještě nezná. Po aktualizaci serveru půjde vybrat tady."));
  let data: unknown = null;
  try {
    data = await r.json();
  } catch {
    data = null;
  }
  if (!r.ok) throw new Error((data as { chyba?: string } | null)?.chyba ?? t("Server odpověděl {kod}.", { kod: r.status }));
  const s = naStavPisare(data);
  zapamatujPisare(s);
  return s;
}

export async function nactiPisare(znovu = false): Promise<StavPisare> {
  let r: Response;
  try {
    r = await fetch(znovu ? "/higgs/claude/pisar?znovu=1" : "/higgs/claude/pisar", { cache: "no-store" });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  return odpovedPisare(r);
}

let ulozeniBezi = 0;
let posledniUlozeni = 0;

export async function nactiPisareBezPrepsani(drzeno: StavPisare | undefined): Promise<StavPisare> {
  const zacatek = Date.now();
  const s = await nactiPisare();
  if (drzeno && (ulozeniBezi > 0 || posledniUlozeni >= zacatek)) return drzeno;
  return s;
}

export async function nastavPisare(volba: "claude" | "mistni"): Promise<StavPisare> {
  ulozeniBezi++;
  try {
    return await posliVolbu(volba);
  } finally {
    ulozeniBezi--;
    posledniUlozeni = Date.now();
  }
}

async function posliVolbu(volba: "claude" | "mistni"): Promise<StavPisare> {
  let r: Response;
  try {
    r = await fetch("/higgs/claude/pisar", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ volba }) });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  return odpovedPisare(r);
}

export interface StavClauda {
  nainstalovany: boolean;
  prihlaseny: boolean;
  verze: string;
  hlaska: string;
  mistni?: boolean;
}

export async function nactiStavClauda(): Promise<StavClauda | null> {
  try {
    let r = await fetch("/higgs/claude/stav?znovu=1", { cache: "no-store" });
    if (!r.ok)
      r = await fetch("/higgs/claude/stav?znovu=1", { method: "POST", headers: { "Content-Type": "application/json" }, body: "{}" });
    if (!r.ok) return null;
    const d = (await r.json()) as Partial<StavClauda> & { ok?: boolean };
    if (d.nainstalovany === undefined && typeof d.ok === "boolean") return { nainstalovany: d.ok, prihlaseny: d.ok, verze: "", hlaska: "" };
    return { nainstalovany: !!d.nainstalovany, prihlaseny: !!d.prihlaseny, verze: d.verze ?? "", hlaska: d.hlaska ?? "", mistni: !!d.mistni };
  } catch {
    return null;
  }
}

const DUVODY = [
  tk("Místní model není stažený. Stáhni ho na stránce Modely (Pisatel filmu)."),
  tk("Chybí program llama-server. Stáhni Pisatele filmu znovu na stránce Modely."),
  tk("Místní model tahle verze serveru neumí."),
];
const MALO_PAMETI = /^Grafická karta má málo paměti \((\d+) GB, model potřebuje asi (\d+) GB\)\.$/;

export function prelozDuvod(text: string): string {
  if (DUVODY.includes(text)) return t(text);
  const m = MALO_PAMETI.exec(text);
  if (m) return t("Grafická karta má málo paměti ({mam} GB, model potřebuje asi {potreba} GB).", { mam: m[1], potreba: m[2] });
  return text;
}

void prevedStarouVolbu();
