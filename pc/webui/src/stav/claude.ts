import { useSyncExternalStore } from "react";

const KLIC = "pocketcomfy.claudePise";

function cti(): boolean | null {
  try {
    const v = localStorage.getItem(KLIC);
    return v === "1" ? true : v === "0" ? false : null;
  } catch {
    return null;
  }
}

let ulozena: boolean | null = cti();
const posluchaci = new Set<() => void>();

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

export function useClaudeVolba(): boolean | null {
  return useSyncExternalStore(odebirej, () => ulozena, () => ulozena);
}

export function nastavClaude(zapnuto: boolean) {
  ulozena = zapnuto;
  try {
    localStorage.setItem(KLIC, zapnuto ? "1" : "0");
  } catch {
  }
  posluchaci.forEach((p) => p());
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
  if (ulozena !== null && !("claude" in telo)) navic.claude = ulozena;
  const p = pokyny.trim();
  if (p && !("claudePokyny" in telo)) navic.claudePokyny = p;
  return Object.keys(navic).length ? ({ ...telo, ...navic } as T) : telo;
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
