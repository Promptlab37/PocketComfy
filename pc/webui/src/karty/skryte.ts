import { useSyncExternalStore } from "react";
import { NABIZENE, nastrojKarty, SKUPINY, type IdKarty, type Nastroj } from "./karty";
import { casZmeny, cizi, kOdeslani, platnaVolba, platneId, prevezmi, rozeber, sluc, stejne, teloZapisu, type Vzdaleny } from "./skryteSync";
import { kliceKarty, viditelneHodnoty } from "./volbyKaret";

const KLIC_SKRYTE = "pocketcomfy.skryteKarty";
const KLIC_VOLBY = "pocketcomfy.skryteVolby";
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
let skryteVolby: ReadonlySet<string> = new Set(cti<unknown[]>(KLIC_VOLBY, []).filter(platnaVolba));
let posledni: Record<string, IdKarty> = cti(KLIC_POSLEDNI, {});
const posluchaci = new Set<() => void>();
const oznam = () => posluchaci.forEach((p) => p());

function odebirej(cb: () => void) {
  posluchaci.add(cb);
  return () => posluchaci.delete(cb);
}

let ucinne: { karty: ReadonlySet<IdKarty>; volby: ReadonlySet<string>; vysledek: ReadonlySet<IdKarty> } | null = null;
function ucinneSkryte(): ReadonlySet<IdKarty> {
  if (ucinne && ucinne.karty === skryte && ucinne.volby === skryteVolby) return ucinne.vysledek;
  const bezVoleb = skryteVolby.size ? NABIZENE.filter((k) => !skryte.has(k) && kliceKarty(k).length && kliceKarty(k).every((v) => skryteVolby.has(v))) : [];
  const vse = new Set([...skryte, ...bezVoleb]);
  const vysledek = bezVoleb.length && NABIZENE.some((k) => !vse.has(k)) ? vse : skryte;
  ucinne = { karty: skryte, volby: skryteVolby, vysledek };
  return vysledek;
}

export function useSkryteKarty(): ReadonlySet<IdKarty> {
  return useSyncExternalStore(odebirej, ucinneSkryte, ucinneSkryte);
}

export function usePosledniKarty(): Record<string, IdKarty> {
  return useSyncExternalStore(odebirej, () => posledni, () => posledni);
}

export function lzeSkryt(karta: IdKarty, mnozina: ReadonlySet<IdKarty> = skryte): boolean {
  return NABIZENE.some((k) => k !== karta && !mnozina.has(k));
}

export function useSkryteVolby(): ReadonlySet<string> {
  return useSyncExternalStore(odebirej, () => skryteVolby, () => skryteVolby);
}

export function useViditelneVolby(karta: IdKarty) {
  const mnozina = useSkryteVolby();
  return <T>(hodnoty: readonly T[], zvolena?: unknown, jmeno?: (h: T) => string): T[] => viditelneHodnoty(karta, hodnoty, mnozina, zvolena, jmeno);
}

export function lzeSkrytVolbu(karta: IdKarty, klic: string, mnozina: ReadonlySet<string> = skryteVolby): boolean {
  return kliceKarty(karta).some((k) => k !== klic && !mnozina.has(k));
}

export function nastavViditelnostVolby(karta: IdKarty, klic: string, viditelna: boolean) {
  if (!viditelna && !lzeSkrytVolbu(karta, klic)) return;
  const nove = new Set(skryteVolby);
  if (viditelna) nove.delete(klic);
  else nove.add(klic);
  zmenMistne(skryte, nove);
}

function volbyPoZapnuti(karty: readonly IdKarty[]): ReadonlySet<string> {
  const schovane = ucinneSkryte();
  const predpony = karty.filter((k) => schovane.has(k)).map((k) => `${k}.`);
  const zbyle = [...skryteVolby].filter((v) => !predpony.some((p) => v.startsWith(p)));
  return zbyle.length === skryteVolby.size ? skryteVolby : new Set(zbyle);
}

export function nastavViditelnost(karta: IdKarty, viditelna: boolean) {
  if (!viditelna && !lzeSkryt(karta)) return;
  const nove = new Set(skryte);
  if (viditelna) nove.delete(karta);
  else nove.add(karta);
  zmenMistne(nove, viditelna ? volbyPoZapnuti([karta]) : skryteVolby);
}

export function viditelneVolby(n: Nastroj, mnozina: ReadonlySet<IdKarty>, otevrena?: IdKarty): IdKarty[] {
  return n.karty.filter((k) => !mnozina.has(k) || k === otevrena);
}

export function lzeSkrytNastroj(n: Nastroj, mnozina: ReadonlySet<IdKarty> = skryte): boolean {
  return NABIZENE.some((k) => !n.karty.includes(k) && !mnozina.has(k));
}

export function nastavViditelnostNastroje(n: Nastroj, viditelny: boolean) {
  if (!viditelny && !lzeSkrytNastroj(n)) return;
  zmenMistne(new Set(viditelny ? [...skryte].filter((k) => !n.karty.includes(k)) : [...skryte, ...n.karty]), viditelny ? volbyPoZapnuti(n.karty) : skryteVolby);
}

export function zobrazitVsechny() {
  zmenMistne(new Set(), volbyPoZapnuti(NABIZENE));
}

const KLIC_SYNC = "pocketcomfy.skryteKartySync";
const CESTA_SDILENE = "/api/nastaveni/sdilene";

interface StavSync {
  zmeneno: number;
  ceka: boolean;
  cekaVolby: boolean;
  server: number;
  cizi: string[];
}

const cislo = (x: unknown) => (typeof x === "number" && Number.isFinite(x) && x > 0 ? x : 0);

function nactiSync(): StavSync {
  const s = cti<Partial<StavSync>>(KLIC_SYNC, {});
  return { zmeneno: cislo(s.zmeneno), ceka: s.ceka === true, cekaVolby: s.ceka === true && s.cekaVolby === true, server: cislo(s.server), cizi: Array.isArray(s.cizi) ? s.cizi.filter(platneId) : [] };
}

let sync = nactiSync();
let verzeZmen = 0;
let bezi: Promise<void> | null = null;

function ulozSync(zmena: Partial<StavSync>) {
  sync = { ...sync, ...zmena };
  pis(KLIC_SYNC, sync);
}

function zmenMistne(nove: ReadonlySet<IdKarty>, volby: ReadonlySet<string> = skryteVolby) {
  skryte = nove;
  pis(KLIC_SKRYTE, [...nove]);
  const zmenaVoleb = volby !== skryteVolby;
  if (zmenaVoleb) {
    skryteVolby = volby;
    pis(KLIC_VOLBY, [...volby]);
  }
  verzeZmen++;
  ulozSync({ zmeneno: casZmeny(Date.now(), sync.server), ceka: true, cekaVolby: sync.cekaVolby || zmenaVoleb });
  oznam();
  void synchronizujKarty();
}

function prevezmiZeServeru(zeServeru: readonly string[], zmeneno: number, volby?: readonly string[]) {
  ulozSync({ cizi: cizi(zeServeru, NABIZENE), server: zmeneno, zmeneno, ceka: false, cekaVolby: false });
  const nove = prevezmi(zeServeru, NABIZENE) as IdKarty[];
  const stejneKarty = nove.length === skryte.size && nove.every((k) => skryte.has(k));
  const stejneVolby = !volby || stejne(volby, [...skryteVolby]);
  if (stejneKarty && stejneVolby) return;
  if (!stejneKarty) {
    skryte = new Set(nove);
    pis(KLIC_SKRYTE, nove);
  }
  if (volby && !stejneVolby) {
    skryteVolby = new Set(volby);
    pis(KLIC_VOLBY, [...volby]);
  }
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
  const mistni = { skryte: kOdeslani([...skryte], sync.cizi, NABIZENE), volby: [...skryteVolby], cekaVolby: sync.cekaVolby, zmeneno: sync.zmeneno, ceka: sync.ceka };
  const server = await dotaz();
  if (!server) return true;
  if (verze !== verzeZmen) return false;
  const krok = sluc(mistni, server, Date.now());
  if (krok.druh === "nic") ulozSync({ server: server.zmeneno, ceka: false, cekaVolby: false });
  else if (krok.druh === "prevzit") prevezmiZeServeru(krok.skryte, krok.zmeneno, krok.volby);
  else {
    const po = await dotaz(teloZapisu(krok.skryte, krok.zmeneno, krok.volby));
    if (!po) return true;
    if (verze !== verzeZmen) return false;
    const vzal = stejne(po.skryte, krok.skryte) && (!po.volby || stejne(po.volby, krok.volby ?? [...skryteVolby]));
    if (vzal) ulozSync({ server: po.zmeneno, ceka: false, cekaVolby: false });
    else prevezmiZeServeru(po.skryte, po.zmeneno, po.volby);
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
