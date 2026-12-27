import { useSyncExternalStore } from "react";

const KLIC = "pocketcomfy.skryvatVysledky";
const ATRIBUT = "data-skryto";

function ctiVolbu(): boolean {
  try {
    const volba = localStorage.getItem(KLIC);
    return volba === null ? document.documentElement.hasAttribute("data-schovat-vysledky") : volba !== "0";
  } catch {
    return document.documentElement.hasAttribute("data-schovat-vysledky");
  }
}

let skryvat = ctiVolbu();
let skryto = skryvat;
let od = Date.now();
document.documentElement.toggleAttribute(ATRIBUT, skryto);
const posluchaci = new Set<() => void>();

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

function nastav(noveSkryvat: boolean, noveSkryto: boolean) {
  skryvat = noveSkryvat;
  if (noveSkryto && !skryto) od = Date.now();
  skryto = noveSkryto;
  try {
    localStorage.setItem(KLIC, skryvat ? "1" : "0");
  } catch {
  }
  document.documentElement.toggleAttribute(ATRIBUT, skryto);
  posluchaci.forEach((p) => p());
}

export const schovejVysledky = () => nastav(true, true);
export const ukazVysledky = () => nastav(skryvat, false);
export const nastavSkryvani = (ano: boolean) => nastav(ano, ano);

export const useSkryto = () => useSyncExternalStore(odebirej, () => skryto);
export const useSkrytoDo = () => useSyncExternalStore(odebirej, () => (skryto ? od : 0));
export const useSkryvani = () => useSyncExternalStore(odebirej, () => skryvat);
