import { useEffect, useSyncExternalStore } from "react";
import type { ObrazekVystupu } from "../api/jadro";
import { UDALOST_PREVZIT } from "../api/odeslat";
import type { useUlohy } from "./ulohy";
import type { IdKarty } from "../karty/karty";

export const KLIC_PROJEKTU = "pocketcomfy.projekty";

export interface Vysledek extends ObrazekVystupu {
  uloha: string;
}

export interface Zaber {
  id: number;
  nazev: string;
  popis: string;
  karta: IdKarty | null;
  vysledek: Vysledek | null;
  poznamka: string;
}

export interface Projekt {
  id: number;
  nazev: string;
  zabery: Zaber[];
}

export interface StavProjektu {
  projekty: Projekt[];
  otevreny: number | null;
  ceka: { projekt: number; zaber: number; od: number } | null;
}

const PRAZDNY: StavProjektu = { projekty: [], otevreny: null, ceka: null };
const posluchaci = new Set<() => void>();
let stav: StavProjektu = nacti();

function nacti(): StavProjektu {
  try {
    const s = JSON.parse(localStorage.getItem(KLIC_PROJEKTU) ?? "null") as StavProjektu | null;
    return s && Array.isArray(s.projekty) ? { ...PRAZDNY, ...s } : PRAZDNY;
  } catch {
    return PRAZDNY;
  }
}

export function upravProjekty(zmena: (s: StavProjektu) => Partial<StavProjektu>) {
  stav = { ...stav, ...zmena(stav) };
  try {
    localStorage.setItem(KLIC_PROJEKTU, JSON.stringify(stav));
  } catch {
  }
  posluchaci.forEach((p) => p());
}

export function useProjekty(): StavProjektu {
  return useSyncExternalStore(
    (cb) => {
      posluchaci.add(cb);
      return () => posluchaci.delete(cb);
    },
    () => stav,
    () => stav,
  );
}

export function upravZaber(projekt: number, zaber: number, z: Partial<Zaber>) {
  upravProjekty((s) => ({
    projekty: s.projekty.map((p) => (p.id !== projekt ? p : { ...p, zabery: p.zabery.map((x) => (x.id === zaber ? { ...x, ...z } : x)) })),
  }));
}

export const POLE_ZADANI: Partial<Record<IdKarty, { klic: string; pole: string; vnorene?: string }>> = {
  THREESTEP: { klic: "pocketcomfy.beh.threestep", pole: "zadani" },
  ALLINONE: { klic: "pocketcomfy.beh.allinone", pole: "prompt" },
  LONGMM: { klic: "pocketcomfy.beh.longmm", pole: "prompt" },
  UPRAVA_VIDEA: { klic: "pocketcomfy.beh.upravit", pole: "popis" },
  POHYB: { klic: "pocketcomfy.beh.pohyb", pole: "popis" },
};

export function vlozPopisDoKarty(karta: IdKarty, popis: string) {
  const c = POLE_ZADANI[karta];
  if (!c || !popis.trim()) return;
  try {
    const f = JSON.parse(localStorage.getItem(c.klic) ?? "{}") as Record<string, unknown>;
    if (typeof f[c.pole] === "string" && (f[c.pole] as string).trim()) return;
    localStorage.setItem(c.klic, JSON.stringify({ ...f, [c.pole]: popis.trim() }));
    window.dispatchEvent(new CustomEvent(UDALOST_PREVZIT, { detail: c.klic }));
  } catch {
  }
}

export function useHlidacProjektu(ulohy: ReturnType<typeof useUlohy>) {
  const p = useProjekty();
  useEffect(() => {
    const ceka = p.ceka;
    if (!ceka) return;
    const hotova = ulohy.ulohy
      .filter((u) => u.odeslano >= ceka.od)
      .toSorted((a, b) => a.odeslano - b.odeslano)
      .find((u) => ulohy.stav(u.promptId).faze === "hotovo" && ulohy.stav(u.promptId).vystupy.length > 0);
    if (!hotova) return;
    const v = ulohy.stav(hotova.promptId).vystupy[0];
    upravZaber(ceka.projekt, ceka.zaber, { vysledek: { ...v, uloha: hotova.promptId } });
    upravProjekty(() => ({ ceka: null }));
  }, [p.ceka, ulohy]);
}
