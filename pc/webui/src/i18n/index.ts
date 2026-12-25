import { createElement, Fragment, useSyncExternalStore, type ReactNode } from "react";
import { EN } from "./en";

export type Jazyk = "cs" | "en";

export const JAZYKY: { id: Jazyk; zkratka: string; nazev: string }[] = [
  { id: "cs", zkratka: "CS", nazev: "Čeština" },
  { id: "en", zkratka: "EN", nazev: "English" },
];

const KLIC = "pocketcomfy.jazyk";

function vychoziJazyk(): Jazyk {
  try {
    const ulozeny = localStorage.getItem(KLIC);
    if (ulozeny === "cs" || ulozeny === "en") return ulozeny;
  } catch {
  }
  const prohlizec = (typeof navigator !== "undefined" ? (navigator.language ?? "") : "").toLowerCase();
  return /^(cs|sk)(-|$)/.test(prohlizec) ? "cs" : "en";
}

function zapisDoStranky(j: Jazyk) {
  if (typeof document !== "undefined") document.documentElement.lang = j;
}

let jazyk: Jazyk = vychoziJazyk();
zapisDoStranky(jazyk);
const posluchaci = new Set<() => void>();
let verze = 0;
let slovnikAppky: Record<string, string> = {};
let nacitaSe = false;

function nactiSlovnikAppky() {
  if (nacitaSe) return;
  nacitaSe = true;
  import("./slovnikAppky.gen.json")
    .then((m) => {
      slovnikAppky = m.default;
      verze++;
      for (const p of posluchaci) p();
    })
    .catch(() => {
      nacitaSe = false;
    });
}
if (jazyk === "en") nactiSlovnikAppky();

export function aktualniJazyk(): Jazyk {
  return jazyk;
}

export function nastavJazyk(novy: Jazyk) {
  if (novy === jazyk) return;
  jazyk = novy;
  try {
    localStorage.setItem(KLIC, novy);
  } catch {
  }
  zapisDoStranky(novy);
  if (novy === "en") nactiSlovnikAppky();
  for (const p of posluchaci) p();
}

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

const snimek = () => `${jazyk}:${verze}`;

export function useJazyk(): Jazyk {
  useSyncExternalStore(odebirej, snimek, snimek);
  return jazyk;
}

export function lokal(): string {
  return jazyk === "cs" ? "cs-CZ" : "en-US";
}

type Hodnoty = Record<string, string | number>;

const ZASTUPNY = /\{(\w+)\}/g;

function vzor(text: string): string {
  return jazyk === "en" ? (EN[text] ?? slovnikAppky[text] ?? text) : text;
}

export function t(text: string, hodnoty?: Hodnoty): string {
  const v = vzor(text);
  return hodnoty ? v.replace(ZASTUPNY, (cele, jmeno: string) => (jmeno in hodnoty ? String(hodnoty[jmeno]) : cele)) : v;
}

export function vetaServeru(data: unknown, klic = "chyba"): string | null {
  const o = (data && typeof data === "object" ? data : {}) as Record<string, unknown>;
  const text = (k: string) => (typeof o[k] === "string" && (o[k] as string).trim() ? (o[k] as string) : null);
  const cesky = text(klic);
  if (cesky === null || jazyk !== "en") return cesky;
  return text(klic + "_en") ?? vzor(cesky);
}

export function tk(text: string): string {
  return text;
}

export function tn(n: number, jeden: string, dva: string, pet: string, hodnoty?: Hodnoty): string {
  const tvar = jazyk === "en" ? (n === 1 ? jeden : pet) : n === 1 ? jeden : n >= 2 && n <= 4 ? dva : pet;
  return t(tvar, { n, ...hodnoty });
}

export function tx(text: string, prvky: Record<string, ReactNode>): ReactNode {
  const casti = vzor(text).split(/(\{\w+\})/);
  return casti.map((cast, i) => {
    const jmeno = /^\{(\w+)\}$/.exec(cast)?.[1];
    return createElement(Fragment, { key: i }, jmeno && jmeno in prvky ? prvky[jmeno] : cast);
  });
}
