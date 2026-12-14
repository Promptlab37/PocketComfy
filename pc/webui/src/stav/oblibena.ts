import { useSyncExternalStore } from "react";
import { noveId } from "../api/comfy";
import { MAX_OBLIBENYCH, novaPolozka, procisti, rozeberOblibena, slucOblibena, stejnaOblibena, type Oblibene } from "./oblibenaSync";

const KLIC = "pocketcomfy.oblibena";
const CESTA_SDILENE = "/api/nastaveni/sdilene";

interface Stav {
  seznam: Oblibene[];
  pridana: string[];
  smazana: string[];
}

const seznamId = (x: unknown) => (Array.isArray(x) ? x.filter((i): i is string => typeof i === "string") : []);

function nacti(): Stav {
  try {
    const s = JSON.parse(localStorage.getItem(KLIC) ?? "{}") as Partial<Stav>;
    return { seznam: procisti(s.seznam), pridana: seznamId(s.pridana), smazana: seznamId(s.smazana) };
  } catch {
    return { seznam: [], pridana: [], smazana: [] };
  }
}

let stav: Stav = typeof localStorage === "undefined" ? { seznam: [], pridana: [], smazana: [] } : nacti();
let verzeZmen = 0;
let bezi: Promise<void> | null = null;
const posluchaci = new Set<() => void>();

function nastav(novy: Stav) {
  stav = novy;
  try {
    localStorage.setItem(KLIC, JSON.stringify(novy));
  } catch {
  }
  posluchaci.forEach((p) => p());
}

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

const seznam = () => stav.seznam;

export function useOblibena(): readonly Oblibene[] {
  return useSyncExternalStore(odebirej, seznam, seznam);
}

function zmenMistne(novy: Stav) {
  verzeZmen++;
  nastav(novy);
  void synchronizujOblibena();
}

export function lzeUlozitOblibene(): boolean {
  return stav.seznam.length < MAX_OBLIBENYCH;
}

export function ulozOblibene(nazev: string, text: string): boolean {
  const o = lzeUlozitOblibene() ? novaPolozka(noveId(), nazev, text) : null;
  if (!o) return false;
  zmenMistne({ ...stav, seznam: [o, ...stav.seznam], pridana: [...stav.pridana, o.id] });
  return true;
}

export function smazOblibene(id: string): { polozka: Oblibene; misto: number } | null {
  const misto = stav.seznam.findIndex((o) => o.id === id);
  if (misto < 0) return null;
  const polozka = stav.seznam[misto];
  const ceka = stav.pridana.includes(id);
  zmenMistne({
    seznam: stav.seznam.filter((o) => o.id !== id),
    pridana: stav.pridana.filter((i) => i !== id),
    smazana: ceka ? stav.smazana : [...stav.smazana, id],
  });
  return { polozka, misto };
}

export function vratOblibene(polozka: Oblibene, misto: number) {
  if (stav.seznam.some((o) => o.id === polozka.id) || !lzeUlozitOblibene()) return;
  const nove = [...stav.seznam];
  nove.splice(Math.min(misto, nove.length), 0, polozka);
  zmenMistne({ seznam: nove, pridana: [...stav.pridana, polozka.id], smazana: stav.smazana.filter((i) => i !== polozka.id) });
}

async function dotaz(telo?: unknown): Promise<Oblibene[] | null> {
  try {
    const odpoved = await fetch(CESTA_SDILENE, {
      method: telo === undefined ? "GET" : "PUT",
      cache: "no-store",
      ...(telo === undefined ? {} : { headers: { "Content-Type": "application/json" }, body: JSON.stringify(telo) }),
    });
    return odpoved.ok ? rozeberOblibena(await odpoved.json()) : null;
  } catch {
    return null;
  }
}

async function srovnej(): Promise<boolean> {
  const verze = verzeZmen;
  const server = await dotaz();
  if (!server) return true;
  if (verze !== verzeZmen) return false;
  const cil = slucOblibena(server, stav.seznam, stav.pridana, stav.smazana);
  const po = stejnaOblibena(cil, server) ? server : await dotaz({ oblibena: cil });
  if (!po) return true;
  if (verze !== verzeZmen) return false;
  if (stav.pridana.length || stav.smazana.length || !stejnaOblibena(po, stav.seznam)) nastav({ seznam: po, pridana: [], smazana: [] });
  return true;
}

export function synchronizujOblibena(): Promise<void> {
  bezi ??= (async () => {
    try {
      let hotovo = false;
      for (let i = 0; i < 3 && !hotovo; i++) hotovo = await srovnej();
    } finally {
      bezi = null;
    }
  })();
  return bezi;
}

if (typeof window !== "undefined" && typeof document !== "undefined") {
  void synchronizujOblibena();
  window.addEventListener("focus", () => void synchronizujOblibena());
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") void synchronizujOblibena();
  });
}
