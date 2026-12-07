import { useSyncExternalStore } from "react";
import { NABIZENE, nastrojKarty, SKUPINY, type IdKarty, type Nastroj } from "./karty";
import { casZmeny, cizi, kOdeslani, platneId, prevezmi, rozeber, sluc, teloZapisu, type Vzdaleny } from "./skryteSync";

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
  zmenMistne(nove);
}

export function viditelneVolby(n: Nastroj, mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty): IdKarty[] {
  return n.karty.filter((k) => !mnozina.has(k) || k === otevrena);
}

export function lzeSkrytNastroj(n: Nastroj, mnozina: ReadonlySet<IdKarty> = skryte): boolean {
  return NABIZENE.some((k) => !n.karty.includes(k) && !mnozina.has(k));
}

export function nastavViditelnostNastroje(n: Nastroj, viditelny: boolean) {
  if (!viditelny && !lzeSkrytNastroj(n)) return;
  zmenMistne(new Set(viditelny ? [...skryte].filter((k) => !n.karty.includes(k)) : [...skryte, ...n.karty]));
}

export function zobrazitVsechny() {
  zmenMistne(new Set());
}

const KLIC_SYNC = "pocketcomfy.skryteKartySync";
const CESTA_SDILENE = "/api/nastaveni/sdilene";

interface StavSync {
  zmeneno: number;
  ceka: boolean;
  server: number;
  cizi: string[];
}

const cislo = (x: unknown) => (typeof x === "number" && Number.isFinite(x) && x > 0 ? x : 0);

function nactiSync(): StavSync {
  const s = cti<Partial<StavSync>>(KLIC_SYNC, {});
  return { zmeneno: cislo(s.zmeneno), ceka: s.ceka === true, server: cislo(s.server), cizi: Array.isArray(s.cizi) ? s.cizi.filter(platneId) : [] };
}

let sync = nactiSync();
let verzeZmen = 0;
let bezi: Promise<void> | null = null;

function ulozSync(zmena: Partial<StavSync>) {
  sync = { ...sync, ...zmena };
  pis(KLIC_SYNC, sync);
}

function zmenMistne(nove: ReadonlySet<IdKarty>) {
  skryte = nove;
  pis(KLIC_SKRYTE, [...nove]);
  verzeZmen++;
  ulozSync({ zmeneno: casZmeny(Date.now(), sync.server), ceka: true });
  oznam();
  void synchronizujKarty();
}

function prevezmiZeServeru(zeServeru: readonly string[], zmeneno: number) {
  ulozSync({ cizi: cizi(zeServeru, NABIZENE), server: zmeneno, zmeneno, ceka: false });
  const nove = prevezmi(zeServeru, NABIZENE) as IdKarty[];
  if (nove.length === skryte.size && nove.every((k) => skryte.has(k))) return;
  skryte = new Set(nove);
  pis(KLIC_SKRYTE, nove);
  oznam();
}

async function dotaz(telo?: unknown): Promise<Vzdaleny | null> {
  try {
    const odpoved = await fetch(CESTA_SDILENE, {
      method: telo === undefined ? "GET" : "PUT",
      cache: "no-store",
      ...(telo === undefined ? {} : { headers: { "Content-Type": "application/json" }, body: JSON.stringify(telo) }),
    });
    return odpoved.ok ? rozeber(await odpoved.json()) : null;
  } catch {
    return null;
  }
}

async function srovnej(): Promise<boolean> {
  const verze = verzeZmen;
  const mistni = { skryte: kOdeslani([...skryte], sync.cizi, NABIZENE), zmeneno: sync.zmeneno, ceka: sync.ceka };
  const server = await dotaz();
  if (!server) return true;
  if (verze !== verzeZmen) return false;
  const krok = sluc(mistni, server, Date.now());
  if (krok.druh === "nic") ulozSync({ server: server.zmeneno, ceka: false });
  else if (krok.druh === "prevzit") prevezmiZeServeru(krok.skryte, krok.zmeneno);
  else {
    const po = await dotaz(teloZapisu(krok.skryte, krok.zmeneno));
    if (!po) return true;
    if (verze !== verzeZmen) return false;
    const vzal = po.skryte.length === krok.skryte.length && krok.skryte.every((k) => po.skryte.includes(k));
    if (vzal) ulozSync({ server: po.zmeneno, ceka: false });
    else prevezmiZeServeru(po.skryte, po.zmeneno);
  }
  return true;
}

export function synchronizujKarty(): Promise<void> {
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
  void synchronizujKarty();
  window.addEventListener("focus", () => void synchronizujKarty());
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") void synchronizujKarty();
  });
}

export function viditelneVeSkupine(skupina: string, mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty): IdKarty[] {
  return (SKUPINY.find((s) => s.id === skupina)?.karty ?? []).filter((k) => !mnozina.has(k) || k === otevrena);
}

export function viditelneSkupiny(mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty) {
  return SKUPINY.filter((s) => viditelneVeSkupine(s.id, mnozina, otevrena).length > 0);
}

export function zapamatujKartu(karta: IdKarty, skupina: string | null) {
  const klicKarty = `karta:${nastrojKarty(karta).id}`;
  if (posledni["*"] === karta && posledni[klicKarty] === karta && (!skupina || posledni[skupina] === karta)) return;
  posledni = { ...posledni, "*": karta, [klicKarty]: karta, ...(skupina ? { [skupina]: karta } : {}) };
  pis(KLIC_POSLEDNI, posledni);
  oznam();
}

export function kartaKOtevreni(mnozina: ReadonlySet<IdKarty>, minule: Record<string, IdKarty>): IdKarty {
  const m = minule["*"];
  if (m && NABIZENE.includes(m) && !mnozina.has(m)) return m;
  return NABIZENE.find((k) => !mnozina.has(k)) ?? NABIZENE[0];
}
