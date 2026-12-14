import { useEffect, useState, useSyncExternalStore } from "react";
import { ADAPTER_PODLE_KLICE, type AdapterKarty } from "./konceptyKaret";
import {
  casZapisu,
  popis,
  prazdne,
  rozeber,
  rozeberSeznam,
  rozhodni,
  sluc,
  stejne,
  VERZE,
  ZDROJ_WEB,
  type Koncept,
  type Mistni,
  type Pole,
  type Shrnuti,
} from "./koncepty";

const CESTA = "/api/koncepty";
const KLIC_ZARIZENI = "pocketcomfy.zarizeni";
const KLIC_STAVU = "pocketcomfy.koncepty";
const KLIC_POKRACOVAT = "pocketcomfy.pokracovat";
export const PRODLEVA_ULOZENI_MS = 1500;
const OBNOVA_MS = 30_000;

let zalozniZarizeni: string | null = null;

export function idZarizeni(): string {
  try {
    const u = localStorage.getItem(KLIC_ZARIZENI);
    if (u && /^web-[A-Za-z0-9_.:-]{4,60}$/.test(u)) return u;
    const nove = `web-${Math.random().toString(36).slice(2, 10)}${Date.now().toString(36)}`;
    localStorage.setItem(KLIC_ZARIZENI, nove);
    return nove;
  } catch {
    return zalozniZarizeni ?? (zalozniZarizeni = `web-${Math.random().toString(36).slice(2, 12)}`);
  }
}

function ctiVse(): Record<string, Mistni> {
  try {
    return JSON.parse(localStorage.getItem(KLIC_STAVU) ?? "{}") as Record<string, Mistni>;
  } catch {
    return {};
  }
}

export function ctiMistni(karta: string): Mistni {
  const m = ctiVse()[karta];
  return { znamy: typeof m?.znamy === "number" ? m.znamy : 0, ceka: m?.ceka === true };
}

function ulozMistni(karta: string, m: Mistni) {
  try {
    localStorage.setItem(KLIC_STAVU, JSON.stringify({ ...ctiVse(), [karta]: m }));
  } catch {
  }
}

export function chciPokracovat(karta: string) {
  try {
    sessionStorage.setItem(KLIC_POKRACOVAT, karta);
  } catch {
  }
}

function vezmiPokracovat(karta: string): boolean {
  try {
    if (sessionStorage.getItem(KLIC_POKRACOVAT) !== karta) return false;
    sessionStorage.removeItem(KLIC_POKRACOVAT);
    return true;
  } catch {
    return false;
  }
}

async function nacti(karta: string): Promise<Koncept | null | undefined> {
  try {
    const r = await fetch(`${CESTA}/${karta}`, { cache: "no-store" });
    if (r.status === 404) return null;
    if (!r.ok || !(r.headers.get("content-type") ?? "").includes("json")) return undefined;
    return rozeber(await r.json());
  } catch {
    return undefined;
  }
}

async function zapis(k: Koncept): Promise<{ k: Koncept; ulozeno: boolean } | null> {
  try {
    const r = await fetch(`${CESTA}/${k.karta}`, {
      method: "PUT",
      cache: "no-store",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(k),
    });
    if (!r.ok) return null;
    const d = (await r.json()) as Record<string, unknown>;
    const v = rozeber(d);
    return v ? { k: v, ulozeno: d.ulozeno === true } : null;
  } catch {
    return null;
  }
}

export async function nactiSeznam(): Promise<Shrnuti[] | null> {
  try {
    const r = await fetch(CESTA, { cache: "no-store" });
    if (!r.ok || !(r.headers.get("content-type") ?? "").includes("json")) return null;
    return rozeberSeznam(await r.json());
  } catch {
    return null;
  }
}

interface Nabidka {
  k: Koncept;
  pokracovat: () => void;
  zahodit: () => void;
}

const nabidky = new Map<string, Nabidka>();
const posluchaci = new Set<() => void>();
let verzeNabidek = 0;

function zmenaNabidek() {
  verzeNabidek++;
  posluchaci.forEach((p) => p());
}

function nastavNabidku(karta: string, n: Nabidka | null) {
  if (n) nabidky.set(karta, n);
  else if (!nabidky.delete(karta)) return;
  zmenaNabidek();
}

export function useNabidka(karta: string): Nabidka | null {
  useSyncExternalStore(
    (p) => {
      posluchaci.add(p);
      return () => posluchaci.delete(p);
    },
    () => verzeNabidek,
  );
  return nabidky.get(karta) ?? null;
}

interface Rizeni<T> {
  karta: string;
  adapter: AdapterKarty;
  f: T;
  odeslano: Pole | null;
  server: Pole | null;
  uklada: boolean;
  srovnej: () => Promise<void>;
  uloz: () => Promise<void>;
  aktualni: (f: T) => void;
}

function rizeni<T extends object>(klic: string, f0: T, nastav: (f: T) => void, vychozi: T): Rizeni<T> | null {
  const adapter = ADAPTER_PODLE_KLICE[klic];
  if (!adapter) return null;
  const karta = adapter.karta;
  const r: Rizeni<T> = {
    karta,
    adapter,
    f: f0,
    odeslano: adapter.naPole(f0 as Record<string, unknown>),
    server: null,
    uklada: false,
    srovnej: async () => {},
    uloz: async () => {},
    aktualni: (f) => {
      r.f = f;
    },
  };
  const pouzij = (k: Koncept) => {
    const web = k.pole.web;
    const zWebu = k.zdroj === ZDROJ_WEB && !!web && typeof web === "object" && !Array.isArray(web);
    const zaklad = zWebu
      ? { ...(vychozi as Record<string, unknown>), ...(web as Record<string, unknown>) }
      : (r.f as Record<string, unknown>);
    const nove = adapter.doFormulare(k.pole, zaklad, !zWebu) as T;
    r.odeslano = adapter.naPole(nove as Record<string, unknown>);
    r.server = k.pole;
    r.f = nove;
    ulozMistni(karta, { znamy: k.zmeneno, ceka: false });
    nastavNabidku(karta, null);
    nastav(nove);
  };
  const nabidni = (k: Koncept) =>
    nastavNabidku(karta, {
      k,
      pokracovat: () => pouzij(k),
      zahodit: () => {
        const m = ctiMistni(karta);
        ulozMistni(karta, { ...m, znamy: Math.max(m.znamy, k.zmeneno) });
        nastavNabidku(karta, null);
        if (m.ceka) void r.uloz();
      },
    });
  r.uloz = async () => {
    if (r.uklada) return;
    const pole = adapter.naPole(r.f as Record<string, unknown>);
    if (r.odeslano && stejne(pole, r.odeslano)) {
      ulozMistni(karta, { ...ctiMistni(karta), ceka: false });
      return;
    }
    r.uklada = true;
    try {
      const m = ctiMistni(karta);
      const ja = idZarizeni();
      const cizi = await nacti(karta);
      if (cizi === undefined) return;
      const krok = rozhodni(cizi, ja, m, false);
      if (krok.druh === "nabidnout") {
        nabidni(krok.k);
        return;
      }
      const k: Koncept = {
        karta,
        verze: VERZE,
        zmeneno: casZapisu(Date.now(), m.znamy),
        zdroj: ZDROJ_WEB,
        zarizeni: ja,
        popis: popis(pole),
        pole: sluc(r.server, { ...pole, web: r.f as Record<string, unknown> }),
      };
      const v = await zapis(k);
      if (!v) return;
      r.server = v.k.pole;
      if (v.ulozeno) {
        r.odeslano = pole;
        ulozMistni(karta, { znamy: v.k.zmeneno, ceka: false });
      } else if (v.k.zarizeni !== ja) {
        nabidni(v.k);
      } else {
        ulozMistni(karta, { znamy: v.k.zmeneno, ceka: true });
      }
    } finally {
      r.uklada = false;
    }
  };
  r.srovnej = async () => {
    const server = await nacti(karta);
    if (server === undefined) return;
    if (server) r.server = server.pole;
    const mistni = ctiMistni(karta);
    if (server && server.zarizeni !== idZarizeni() && vezmiPokracovat(karta)) {
      pouzij(server);
      return;
    }
    const vlastni = adapter.naPole(r.f as Record<string, unknown>);
    const krok = rozhodni(server, idZarizeni(), mistni, prazdne(vlastni));
    if (krok.druh === "prevzit") pouzij(krok.k);
    else if (krok.druh === "nabidnout") nabidni(krok.k);
    else if (mistni.ceka) await r.uloz();
  };
  return r;
}

export function useKoncept<T extends object>(klic: string, f: T, nastav: (f: T) => void, vychozi: T) {
  const [r] = useState(() => rizeni(klic, f, nastav, vychozi));
  useEffect(() => {
    r?.aktualni(f);
  }, [r, f]);

  useEffect(() => {
    if (!r) return;
    const fn = r;
    void fn.srovnej();
    const priNavratu = () => {
      if (document.visibilityState === "visible") void fn.srovnej();
    };
    const casovac = window.setInterval(priNavratu, OBNOVA_MS);
    window.addEventListener("focus", priNavratu);
    document.addEventListener("visibilitychange", priNavratu);
    return () => {
      window.clearInterval(casovac);
      window.removeEventListener("focus", priNavratu);
      document.removeEventListener("visibilitychange", priNavratu);
      if (ctiMistni(fn.karta).ceka) void fn.uloz();
      nastavNabidku(fn.karta, null);
    };
  }, [r]);

  useEffect(() => {
    if (!r) return;
    const pole = r.adapter.naPole(f as Record<string, unknown>);
    if (r.odeslano && stejne(pole, r.odeslano)) return;
    ulozMistni(r.karta, { ...ctiMistni(r.karta), ceka: true });
    const id = window.setTimeout(() => void r.uloz(), PRODLEVA_ULOZENI_MS);
    return () => window.clearTimeout(id);
  }, [r, f]);
}
