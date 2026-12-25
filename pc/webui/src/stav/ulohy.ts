import { useSyncExternalStore } from "react";
import type { Graf, ObrazekVystupu } from "../api/jadro";
import { clientId, nactiFrontu, nactiHistorii, nactiUlohuZHistorie, zrusUlohu } from "../api/comfy";
import type { HistorieUlohy } from "../api/jadro";
import { ciziUlohy, type CiziUloha } from "./ciziUlohy";
import { sledujComfy } from "../api/wsComfy";
import { ChybaSluzby } from "../api/jadro";
import { nactiBeh, zrusBeh, type LicenceBehu, type StavBehu, type ZaznamBehu } from "../api/beh";
import { t, vetaServeru } from "../i18n";
import { PrubehGrafu } from "./prubeh";

export const KOD_ULOHA_NEZNAMA = "pocketcomfy:uloha-neznama";
export const KOD_ULOHA_SELHALA = "pocketcomfy:uloha-selhala";

export type DruhUlohy = "obrazek" | "video" | "uprava" | "zvetsit" | "storyboard" | "beh";
export const CESTA_DRUHU: Record<DruhUlohy, string> = {
  obrazek: "/obrazek",
  video: "/video",
  uprava: "/uprava",
  zvetsit: "/zvetsit",
  storyboard: "/storyboard",
  beh: "/obrazek",
};
export type Faze = "ceka" | "bezi" | "hotovo" | "chyba" | "zruseno";

export interface Uloha {
  promptId: string;
  behId?: string;
  comfyId?: string;
  cesta?: string;
  stitek?: string;
  druh: DruhUlohy;
  tridyUzlu: Record<string, string>;
  odeslano: number;
  zadani: string;
  modelTitle: string;
  pomer: string;
  kroky: number;
  seed: number;
  poznamky: string[];
  sekundy?: number;
  pozadavek: unknown;
}

export function cestaUlohy(u: Uloha): string {
  return u.cesta ?? CESTA_DRUHU[u.druh] ?? "/obrazek";
}

export interface ZivyStav {
  faze: Faze;
  procenta: number;
  krokFaze: string | null;
  krok: number;
  celkem: number;
  poradi: number | null;
  nahled: string | null;
  vylepseneZadani: string | null;
  chyba: string | null;
  poznamka: string | null;
  vystupy: ObrazekVystupu[];
  konec: number | null;
  stahovaniModelu: { stazeno: number; celkem: number } | null;
  licence: LicenceBehu[];
  zbyvaS: number | null;
  fazeText: string | null;
}

const KLIC = "pocketcomfy.ulohy";
const MAX_ULOH = 30;

const PRAZDNY: ZivyStav = {
  faze: "ceka", procenta: 0, krokFaze: null, krok: 0, celkem: 0, poradi: null,
  nahled: null, vylepseneZadani: null, chyba: null, poznamka: null, vystupy: [], konec: null,
  stahovaniModelu: null, licence: [], zbyvaS: null, fazeText: null,
};

let ulohy: Uloha[] = nacti();
const KLIC_SKRYTE = "pocketcomfy.skryteUlohy";
let skryte = new Set<string>(nactiSkryte());
let skryteNactena = 0;
let stavy: Record<string, ZivyStav> = {};
let cizi = { celkem: 0, bezi: false };
let ciziSeznam: CiziUloha[] = [];
let historie: Record<string, HistorieUlohy> | null = null;
let historieNactena = 0;
let ciziVeFronte = new Set<string>();
const HISTORIE_MS = 15_000;
const HISTORIE_POLOZEK = 40;
const prubehy = new Map<string, PrubehGrafu>();
let aktualneBezi: string | null = null;
let verze = 0;
const posluchaci = new Set<() => void>();

function nacti(): Uloha[] {
  try {
    const ulozene = localStorage.getItem(KLIC);
    const s = ulozene ? (JSON.parse(ulozene) as Uloha[]) : [];
    return Array.isArray(s) ? s.filter((u) => u && typeof u.promptId === "string") : [];
  } catch {
    return [];
  }
}

function nactiSkryte(): string[] {
  try {
    const s = JSON.parse(localStorage.getItem(KLIC_SKRYTE) ?? "[]") as unknown;
    return Array.isArray(s) ? s.filter((x): x is string => typeof x === "string") : [];
  } catch {
    return [];
  }
}

function ulozSkryte() {
  try {
    localStorage.setItem(KLIC_SKRYTE, JSON.stringify([...skryte].slice(-3000)));
  } catch {
  }
}

async function obnovSkryte() {
  if (Date.now() - skryteNactena < HISTORIE_MS) return;
  skryteNactena = Date.now();
  try {
    const r = await fetch("/ulohy/skryte", { cache: "no-store" });
    if (!r.ok) return;
    const d = (await r.json()) as { ids?: unknown };
    if (Array.isArray(d.ids)) {
      for (const x of d.ids) if (typeof x === "string") skryte.add(x);
      ulozSkryte();
      const pryc = ulohy.filter(
        (u) => (skryte.has(u.promptId) || (u.behId && skryte.has(u.behId)) || (u.comfyId && skryte.has(u.comfyId))) && skoncila(stav(u.promptId).faze),
      );
      if (pryc.length) {
        ulohy = ulohy.filter((u) => !pryc.includes(u));
        uloz();
        oznam();
      }
    }
  } catch {
  }
}

export function skryjUlohy(ids: string[]) {
  const nove = ids.filter((x) => x && !skryte.has(x));
  if (!nove.length) return;
  skryte = new Set([...skryte, ...nove]);
  ulozSkryte();
  ciziSeznam = ciziSeznam.filter((u) => !nove.includes(u.promptId));
  oznam();
  void fetch("/ulohy/skryte", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ ids: nove }) }).catch(() => undefined);
}

function uloz() {
  try {
    localStorage.setItem(KLIC, JSON.stringify(ulohy));
  } catch {
  }
}

function oznam() {
  verze++;
  for (const p of posluchaci) p();
}

function stav(id: string): ZivyStav {
  return stavy[id] ?? PRAZDNY;
}

function zmen(id: string, zmena: Partial<ZivyStav>) {
  const pred = stav(id);
  const novy = { ...pred, ...zmena };
  if (novy.nahled !== pred.nahled && pred.nahled?.startsWith("blob:")) URL.revokeObjectURL(pred.nahled);
  stavy = { ...stavy, [id]: novy };
  if (skoncila(novy.faze)) prubehy.delete(id);
  if ((novy.faze === "hotovo" || novy.faze === "chyba") && pred.faze !== novy.faze) oznamDokonceni(id, novy.faze);
  oznam();
}

const jeMoje = (id: string | null | undefined) => !!id && ulohy.some((u) => u.promptId === id);
const skoncila = (f: Faze) => f === "hotovo" || f === "chyba" || f === "zruseno";

function prubehUlohy(id: string): PrubehGrafu {
  let p = prubehy.get(id);
  if (!p) {
    p = new PrubehGrafu(ulohy.find((u) => u.promptId === id)?.tridyUzlu ?? {});
    prubehy.set(id, p);
  }
  return p;
}

export function pridejUlohu(u: Uloha) {
  ulohy = [u, ...ulohy.filter((x) => x.promptId !== u.promptId)].slice(0, MAX_ULOH);
  uloz();
  zmen(u.promptId, { ...PRAZDNY });
  spust();
  void synchronizuj();
}

export function odeberUlohu(id: string) {
  const u = ulohy.find((x) => x.promptId === id);
  skryjUlohy([id, u?.behId ?? "", u?.comfyId ?? ""]);
  ulohy = ulohy.filter((u) => u.promptId !== id);
  uloz();
  const { [id]: pryc, ...zbytek } = stavy;
  if (pryc?.nahled?.startsWith("blob:")) URL.revokeObjectURL(pryc.nahled);
  stavy = zbytek;
  oznam();
}

export async function zrusMojiUlohu(id: string) {
  const beh = ulohy.find((u) => u.promptId === id)?.behId;
  if (beh) {
    prevezmiBeh(id, await zrusBeh(beh));
    return;
  }
  const bezi = stav(id).faze === "bezi";
  await zrusUlohu(id, bezi);
  if (!bezi) zmen(id, { faze: "zruseno", poradi: null, konec: Date.now() });
  void synchronizuj();
}

export function zavriSkoncene(jen?: (u: Uloha) => boolean) {
  for (const u of ulohy) if (skoncila(stav(u.promptId).faze) && (!jen || jen(u))) odeberUlohu(u.promptId);
}

interface Snimek {
  ulohy: Uloha[];
  stavy: Record<string, ZivyStav>;
  cizi: { celkem: number; bezi: boolean };
  ciziUlohy: CiziUloha[];
}
let snimek: Snimek = { ulohy, stavy, cizi, ciziUlohy: ciziSeznam };
let snimekVerze = -1;
function vezmiSnimek(): Snimek {
  if (snimekVerze !== verze) {
    snimek = { ulohy, stavy, cizi, ciziUlohy: ciziSeznam };
    snimekVerze = verze;
  }
  return snimek;
}

export function useUlohy(): Snimek & { stav: (id: string) => ZivyStav } {
  const s = useSyncExternalStore(
    (cb) => {
      posluchaci.add(cb);
      spust();
      return () => posluchaci.delete(cb);
    },
    vezmiSnimek,
    vezmiSnimek,
  );
  return { ...s, stav: (id: string) => s.stavy[id] ?? PRAZDNY };
}

export function pocetBezicich(s: Snimek): number {
  return s.ulohy.filter((u) => !skoncila((s.stavy[u.promptId] ?? PRAZDNY).faze)).length;
}

let spusteno = false;
let smycka: ReturnType<typeof setTimeout> | null = null;
let probiha = false;

function spust() {
  if (spusteno) return;
  spusteno = true;
  sledujComfy(naUdalost);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) {
      document.title = TITULEK;
      void synchronizuj();
    }
  });
  void synchronizuj();
}

function naplanuj() {
  if (smycka) clearTimeout(smycka);
  const nekoncene = ulohy.some((u) => !skoncila(stav(u.promptId).faze));
  smycka = setTimeout(() => void synchronizuj(), nekoncene ? 3_000 : 15_000);
}

export async function synchronizuj() {
  if (probiha) return;
  probiha = true;
  try {
    const fronta = await nactiFrontu().catch(() => null);
    const bezi = new Set((fronta?.queue_running ?? []).map((p) => p[1]));
    const cekajici = (fronta?.queue_pending ?? []).toSorted((a, b) => a[0] - b[0]);
    if (fronta) await prepocitejCizi(fronta);
    for (const u of ulohy) {
      const s = stav(u.promptId);
      if (skoncila(s.faze)) continue;
      if (u.behId) {
        await dotahniBeh(u);
        continue;
      }
      if (!fronta) continue;
      if (bezi.has(u.promptId)) {
        if (s.faze !== "bezi" || s.poradi !== null) zmen(u.promptId, { faze: "bezi", poradi: null });
        continue;
      }
      const index = cekajici.findIndex((p) => p[1] === u.promptId);
      if (index >= 0) {
        const poradi = index + 1;
        if (s.faze !== "ceka" || s.poradi !== poradi) zmen(u.promptId, { faze: "ceka", poradi });
        continue;
      }
      await dotahniZHistorie(u);
    }
    oznam();
  } catch {
  } finally {
    probiha = false;
    naplanuj();
  }
}

async function prepocitejCizi(fronta: Awaited<ReturnType<typeof nactiFrontu>>) {
  await obnovSkryte();
  const moje = {
    promptIds: new Set([...ulohy.map((u) => u.promptId), ...skryte]),
    behIds: new Set([...ulohy.flatMap((u) => (u.behId ? [u.behId] : [])), ...skryte]),
    clientId: clientId(),
  };
  let v = ciziUlohy(fronta, historie, moje);
  const ted = new Set(v.ulohy.filter((u) => u.faze === "bezi" || u.faze === "ceka").map((u) => u.promptId));
  const dobehla = [...ciziVeFronte].some((id) => !ted.has(id));
  ciziVeFronte = ted;
  if (dobehla || Date.now() - historieNactena > HISTORIE_MS) {
    try {
      historie = await nactiHistorii(HISTORIE_POLOZEK);
      historieNactena = Date.now();
      v = ciziUlohy(fronta, historie, moje);
    } catch {
    }
  }
  cizi = { celkem: v.celkem, bezi: v.bezi };
  ciziSeznam = v.ulohy;
}

export const JE_ZVUK = /\.(mp3|wav|flac|ogg|m4a|opus)$/i;
export const JE_MODEL_3D = /\.(glb|gltf|obj|ply|fbx)$/i;

function fazeBehu(s: StavBehu): Faze {
  switch (s) {
    case "BEZI":
      return "bezi";
    case "HOTOVO":
      return "hotovo";
    case "CHYBA":
      return "chyba";
    case "ZRUSENO":
      return "zruseno";
    default:
      return "ceka";
  }
}

function prevezmiBeh(id: string, z: ZaznamBehu) {
  const faze = fazeBehu(z.stav);
  const u = ulohy.find((x) => x.promptId === id);
  const seed = typeof z.seed === "number" ? z.seed : u?.seed;
  const comfyId = typeof z.prompt_id === "string" && z.prompt_id ? z.prompt_id : u?.comfyId;
  if (u && (seed !== u.seed || comfyId !== u.comfyId)) {
    ulohy = ulohy.map((x) => (x.promptId === id ? { ...x, seed: seed as number, comfyId } : x));
    uloz();
  }
  zmen(id, {
    faze,
    procenta: faze === "hotovo" ? 100 : Math.min(99, Math.round((z.postup ?? 0) * 100)),
    poradi: null,
    poznamka: skoncila(faze) ? null : vetaServeru(z, "poznamka"),
    krok: z.prubeh?.krok ?? 0,
    celkem: z.prubeh?.celkem ?? 0,
    zbyvaS: z.prubeh?.zbyva_s ?? null,
    fazeText: z.prubeh?.faze ?? null,
    vylepseneZadani: z.vylepsene_zadani ?? z.texty?.find((x) => x.trim()) ?? stav(id).vylepseneZadani,
    chyba: faze === "chyba" ? (vetaServeru(z) ?? KOD_ULOHA_SELHALA) : null,
    vystupy: (z.vysledky ?? [])
      .toSorted((a, b) => Number(a.typ !== "output") - Number(b.typ !== "output"))
      .map((v) => ({ filename: v.soubor, subfolder: v.podslozka ?? "", type: v.typ || "output" })),
    konec: skoncila(faze) ? (stav(id).konec ?? Date.now()) : null,
    stahovaniModelu: !skoncila(faze) && z.stahovani_modelu ? { stazeno: z.stahovani_modelu.stazeno, celkem: z.stahovani_modelu.celkem } : null,
    licence: skoncila(faze) ? [] : (z.licence ?? []),
  });
}

async function dotahniBeh(u: Uloha) {
  try {
    prevezmiBeh(u.promptId, await nactiBeh(u.behId!));
  } catch (e) {
    if (e instanceof ChybaSluzby && e.kod === 404) await dohledejBehVComfy(u);
  }
}

function behGrafu(extra: unknown): string | null {
  const p = (extra as { pocketcomfy?: { beh?: unknown } } | undefined)?.pocketcomfy;
  return typeof p?.beh === "string" ? p.beh : null;
}

async function dohledejBehVComfy(u: Uloha) {
  try {
    const fronta = await nactiFrontu();
    if ([...fronta.queue_running, ...fronta.queue_pending].some((p) => behGrafu(p[3]) === u.behId)) {
      zmen(u.promptId, { faze: "bezi", poradi: null });
      return;
    }
    const historie = Object.values(await nactiHistorii(100))
      .filter((h) => behGrafu(h.prompt?.[3]) === u.behId)
      .toSorted((a, b) => b.prompt[0] - a.prompt[0]);
    const posledni = historie[0];
    if (!posledni) {
      zmen(u.promptId, { faze: "chyba", chyba: KOD_ULOHA_NEZNAMA, konec: Date.now() });
      return;
    }
    if ((posledni.status?.messages ?? []).some((m) => Array.isArray(m) && m[0] === "execution_interrupted")) {
      zmen(u.promptId, { faze: "zruseno", konec: Date.now() });
      return;
    }
    if (posledni.status?.status_str === "error") {
      zmen(u.promptId, { faze: "chyba", chyba: KOD_ULOHA_SELHALA, konec: Date.now() });
      return;
    }
    const vystupy: ObrazekVystupu[] = [];
    for (const v of Object.values(posledni.outputs ?? {})) for (const o of v.images ?? []) if (o.type === "output") vystupy.push(o);
    zmen(u.promptId, vystupy.length
      ? { faze: "hotovo", procenta: 100, vystupy, konec: stav(u.promptId).konec ?? Date.now() }
      : { faze: "chyba", chyba: KOD_ULOHA_NEZNAMA, konec: Date.now() });
  } catch {
  }
}

async function dotahniZHistorie(u: Uloha) {
  const z = await nactiUlohuZHistorie(u.promptId);
  if (!z) {
    if (Date.now() - u.odeslano > 120_000) zmen(u.promptId, { faze: "chyba", chyba: KOD_ULOHA_NEZNAMA, konec: Date.now() });
    return;
  }
  const vystupy: ObrazekVystupu[] = [];
  let text: string | null = null;
  for (const [uzel, vystup] of Object.entries(z.outputs ?? {})) {
    if (u.tridyUzlu[uzel] === "PreviewAny") text = textZVystupu(vystup as Record<string, unknown>) ?? text;
    for (const o of vystup.images ?? []) if (o.type === "output") vystupy.push(o);
  }
  const preruseno = (z.status?.messages ?? []).some((m) => Array.isArray(m) && m[0] === "execution_interrupted");
  if (preruseno) {
    zmen(u.promptId, { faze: "zruseno", konec: Date.now() });
    return;
  }
  const status = z.status?.status_str;
  if (status === "error") {
    const zprava = (z.status?.messages ?? []).find((m) => Array.isArray(m) && m[0] === "execution_error") as
      | [string, { node_type?: string; exception_message?: string }]
      | undefined;
    zmen(u.promptId, {
      faze: "chyba",
      chyba: zprava ? `${t("Chyba v uzlu {uzel}:", { uzel: zprava[1].node_type ?? "?" })}\n${zprava[1].exception_message ?? ""}` : KOD_ULOHA_SELHALA,
      vylepseneZadani: text ?? stav(u.promptId).vylepseneZadani,
      konec: Date.now(),
    });
    return;
  }
  if (z.status?.completed) {
    zmen(u.promptId, {
      faze: "hotovo", procenta: 100, vystupy, poradi: null, nahled: null,
      vylepseneZadani: text ?? stav(u.promptId).vylepseneZadani, konec: Date.now(),
    });
  }
}

export function textZVystupu(output: Record<string, unknown> | null): string | null {
  const casti = output?.text;
  if (!Array.isArray(casti)) return null;
  const text = casti.map((x) => String(x)).join("").trim();
  return text ? text.replace(/\\n/g, "\n").replace(/\\"/g, '"') : null;
}

function naUdalost(udalost: import("../api/wsComfy").UdalostComfy) {
  if (udalost.druh === "nahled") {
    if (jeMoje(aktualneBezi)) zmen(aktualneBezi!, { nahled: URL.createObjectURL(udalost.blob) });
    return;
  }
  const z = udalost.zprava;
  const d = (z.data ?? {}) as Record<string, unknown>;
  const pid = typeof d.prompt_id === "string" ? d.prompt_id : null;
  switch (z.type) {
    case "status":
      void synchronizuj();
      break;
    case "execution_start":
      aktualneBezi = pid;
      if (jeMoje(pid)) zmen(pid!, { faze: "bezi", poradi: null });
      break;
    case "executing":
      if (pid) aktualneBezi = d.node === null ? null : pid;
      if (jeMoje(pid)) {
        const p = prubehUlohy(pid!);
        p.uzel(typeof d.node === "string" ? d.node : null);
        if (typeof d.node === "string") zmen(pid!, { fazeText: p.faze });
      }
      break;
    case "progress": {
      const id = pid ?? aktualneBezi;
      if (!jeMoje(id)) break;
      const p = prubehUlohy(id!);
      p.krokUzlu(typeof d.node === "string" ? d.node : null, Number(d.value ?? 0), Number(d.max ?? 0));
      const s = p.stav();
      zmen(id!, {
        faze: "bezi",
        poradi: null,
        krok: s.krok,
        celkem: s.celkem,
        procenta: Math.max(stav(id!).procenta, Math.min(99, Math.round((s.podil ?? 0) * 100))),
        krokFaze: null,
        zbyvaS: s.zbyvaS,
        fazeText: s.faze,
      });
      break;
    }
    case "executed":
      if (jeMoje(pid) && typeof d.node === "string") {
        const u = ulohy.find((x) => x.promptId === pid)!;
        if (u.tridyUzlu[d.node] === "PreviewAny") {
          const text = textZVystupu((d.output as Record<string, unknown>) ?? null);
          if (text) zmen(pid!, { vylepseneZadani: text });
        }
      }
      break;
    case "execution_success":
    case "execution_error":
    case "execution_interrupted":
      if (pid === aktualneBezi) aktualneBezi = null;
      if (jeMoje(pid)) void synchronizuj();
      break;
  }
}

const TITULEK = document.title || "PocketComfy";

function oznamDokonceni(id: string, faze: Faze) {
  if (!document.hidden) return;
  const u = ulohy.find((x) => x.promptId === id);
  if (!u) return;
  const video = u.druh === "video";
  document.title =
    faze === "hotovo"
      ? video
        ? t("✓ Hotovo – video · PocketComfy")
        : t("✓ Hotovo – obrázek · PocketComfy")
      : video
        ? t("✗ Chyba – video · PocketComfy")
        : t("✗ Chyba – obrázek · PocketComfy");
}

export function tridyZGrafu(graf: Graf): Record<string, string> {
  const tridy: Record<string, string> = {};
  for (const [id, uzel] of Object.entries(graf)) tridy[id] = uzel.class_type;
  return tridy;
}
