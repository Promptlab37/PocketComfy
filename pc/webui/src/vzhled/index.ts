import { useSyncExternalStore } from "react";
import { MOTIVY, VYCHOZI_MOTIV, type MotivAppky } from "./motivy.gen";

export { MOTIVY, type MotivAppky };

const KLIC = "pocketcomfy.vzhled";

function nactiUlozeny(): string {
  try {
    const v = localStorage.getItem(KLIC);
    if (v && MOTIVY.some((m) => m.id === v)) return v;
  } catch {
  }
  return VYCHOZI_MOTIV;
}

function zapis(id: string) {
  if (typeof document === "undefined") return;
  document.documentElement.dataset.vzhled = id;
  const m = MOTIVY.find((x) => x.id === id);
  const meta = document.querySelector('meta[name="theme-color"]');
  if (m && meta) meta.setAttribute("content", m.bg);
}

let vzhled = nactiUlozeny();
zapis(vzhled);
const posluchaci = new Set<() => void>();

export function aktualniVzhled(): string {
  return vzhled;
}

export function nastavVzhled(id: string) {
  if (id === vzhled || !MOTIVY.some((m) => m.id === id)) return;
  vzhled = id;
  try {
    localStorage.setItem(KLIC, id);
  } catch {
  }
  zapis(id);
  for (const p of posluchaci) p();
}

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

export function useVzhled(): string {
  return useSyncExternalStore(odebirej, aktualniVzhled, aktualniVzhled);
}
