import { useSyncExternalStore } from "react";
import { NABIZENE, SKUPINY, type IdKarty } from "./karty";

const KLIC_SKRYTE = "pocketcomfy.skryteKarty";
const KLIC_POSLEDNI = "pocketcomfy.posledniKarty";

function cti<T>(klic: string, vychozi: T): T {
  try {
    const v = localStorage.getItem(klic);
    return v ? (JSON.parse(v) as T) : vychozi;
  } catch {
    return vychozi;
  }
}

function pis(klic: string, hodnota: unknown) {
  try {
    localStorage.setItem(klic, JSON.stringify(hodnota));
  } catch {
  }
}

let skryte: ReadonlySet<IdKarty> = new Set(cti<string[]>(KLIC_SKRYTE, []).filter((x): x is IdKarty => NABIZENE.includes(x as IdKarty)));
let posledni: Record<string, IdKarty> = cti(KLIC_POSLEDNI, {});
const posluchaci = new Set<() => void>();
const oznam = () => posluchaci.forEach((p) => p());

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

export function useSkryteKarty(): ReadonlySet<IdKarty> {
  return useSyncExternalStore(odebirej, () => skryte, () => skryte);
}

export function usePosledniKarty(): Record<string, IdKarty> {
  return useSyncExternalStore(odebirej, () => posledni, () => posledni);
}

export function lzeSkryt(karta: IdKarty, mnozina: ReadonlySet<IdKarty> = skryte): boolean {
  return NABIZENE.some((k) => k !== karta && !mnozina.has(k));
}

export function nastavViditelnost(karta: IdKarty, viditelna: boolean) {
  if (!viditelna && !lzeSkryt(karta)) return;
  const nove = new Set(skryte);
  if (viditelna) nove.delete(karta);
  else nove.add(karta);
  skryte = nove;
  pis(KLIC_SKRYTE, [...nove]);
  oznam();
}

export function zobrazitVsechny() {
  skryte = new Set();
  pis(KLIC_SKRYTE, []);
  oznam();
}

export function viditelneVeSkupine(skupina: string, mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty): IdKarty[] {
  return (SKUPINY.find((s) => s.id === skupina)?.karty ?? []).filter((k) => !mnozina.has(k) || k === otevrena);
}

export function viditelneSkupiny(mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty) {
  return SKUPINY.filter((s) => viditelneVeSkupine(s.id, mnozina, otevrena).length > 0);
}

export function zapamatujKartu(karta: IdKarty, skupina: string | null) {
  if (posledni["*"] === karta && (!skupina || posledni[skupina] === karta)) return;
  posledni = { ...posledni, "*": karta, ...(skupina ? { [skupina]: karta } : {}) };
  pis(KLIC_POSLEDNI, posledni);
  oznam();
}

export function kartaKOtevreni(mnozina: ReadonlySet<IdKarty>, minule: Record<string, IdKarty>): IdKarty {
  const m = minule["*"];
  if (m && NABIZENE.includes(m) && !mnozina.has(m)) return m;
  return NABIZENE.find((k) => !mnozina.has(k)) ?? NABIZENE[0];
}
