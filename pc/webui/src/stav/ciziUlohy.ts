import type { ExtraData, PolozkaFronty } from "../api/comfy";
import type { HistorieUlohy, ObrazekVystupu } from "../api/jadro";

export type OdkudUlohy = "appka" | "web" | "jine" | "asistent";
export type FazeCizi = "ceka" | "bezi" | "hotovo" | "chyba" | "zruseno";

export interface CiziUloha {
  promptId: string;
  odkud: OdkudUlohy;
  karta: string;
  mod?: string;
  zadani: string;
  faze: FazeCizi;
  poradi: number | null;
  od: number | null;
  vystupy: ObrazekVystupu[];
}

export interface Moje {
  promptIds: ReadonlySet<string>;
  behIds: ReadonlySet<string>;
  clientId: string;
}

export const MAX_CIZICH_HOTOVYCH = 20;
const DEN_MS = 24 * 3600_000;

export function jeMoje(promptId: string, extra: ExtraData | undefined, m: Moje): boolean {
  if (m.promptIds.has(promptId)) return true;
  if (extra?.client_id && extra.client_id === m.clientId) return true;
  const p = extra?.pocketcomfy;
  if (p?.klient && p.klient === m.clientId) return true;
  return !!p?.beh && m.behIds.has(p.beh);
}

export function odkud(extra: ExtraData | undefined): OdkudUlohy {
  const z = extra?.pocketcomfy?.zdroj;
  if (z === "asistent") return "asistent";
  if (z === "appka") return "appka";
  if (z === "web") return "web";
  const c = extra?.client_id ?? "";
  if (c.startsWith("appka-")) return "appka";
  if (c.startsWith("web-")) return "web";
  return "jine";
}

export function maKartu(extra: ExtraData | undefined): boolean {
  const p = extra?.pocketcomfy;
  return !!p && typeof p === "object" && p.pomocny !== true;
}

function zaklad(promptId: string, extra: ExtraData | undefined): Omit<CiziUloha, "faze" | "poradi" | "vystupy"> {
  const p = extra?.pocketcomfy ?? {};
  const od = typeof p.od === "number" && p.od > 0 ? p.od : typeof extra?.create_time === "number" ? extra.create_time : null;
  return {
    promptId,
    odkud: odkud(extra),
    karta: typeof p.karta === "string" ? p.karta.trim() : "",
    ...(typeof p.mod === "string" && p.mod.trim() ? { mod: p.mod.trim() } : {}),
    zadani: typeof p.zadani === "string" ? p.zadani.trim() : "",
    od,
  };
}

export function vystupyHistorie(z: HistorieUlohy): ObrazekVystupu[] {
  const ven: ObrazekVystupu[] = [];
  for (const vystup of Object.values(z.outputs ?? {})) {
    for (const hodnota of Object.values(vystup ?? {})) {
      if (!Array.isArray(hodnota)) continue;
      for (const o of hodnota) {
        if (o && typeof o === "object" && typeof (o as ObrazekVystupu).filename === "string" && (o as ObrazekVystupu).type === "output") {
          const v = o as ObrazekVystupu;
          ven.push({ filename: v.filename, subfolder: v.subfolder ?? "", type: "output" });
        }
      }
    }
  }
  return ven;
}

function fazeHistorie(z: HistorieUlohy): FazeCizi | null {
  const zpravy = z.status?.messages ?? [];
  if (zpravy.some((m) => Array.isArray(m) && m[0] === "execution_interrupted")) return "zruseno";
  if (z.status?.status_str === "error") return "chyba";
  if (z.status?.completed) return "hotovo";
  return null;
}

export interface VysledekCizich {
  ulohy: CiziUloha[];
  celkem: number;
  bezi: boolean;
}

export function ciziUlohy(
  fronta: { queue_running: PolozkaFronty[]; queue_pending: PolozkaFronty[] },
  historie: Record<string, HistorieUlohy> | null,
  m: Moje,
  ted = Date.now(),
): VysledekCizich {
  const cekajici = fronta.queue_pending.toSorted((a, b) => a[0] - b[0]);
  const ve = new Set<string>();
  const ulohy: CiziUloha[] = [];
  let celkem = 0;
  let bezi = false;
  for (const p of fronta.queue_running) {
    ve.add(p[1]);
    if (jeMoje(p[1], p[3], m)) continue;
    celkem++;
    bezi = true;
    if (maKartu(p[3])) ulohy.push({ ...zaklad(p[1], p[3]), faze: "bezi", poradi: null, vystupy: [] });
  }
  cekajici.forEach((p, i) => {
    ve.add(p[1]);
    if (jeMoje(p[1], p[3], m)) return;
    celkem++;
    if (maKartu(p[3])) ulohy.push({ ...zaklad(p[1], p[3]), faze: "ceka", poradi: i + 1, vystupy: [] });
  });
  const hotove: CiziUloha[] = [];
  for (const [id, z] of Object.entries(historie ?? {})) {
    if (ve.has(id)) continue;
    const extra = (Array.isArray(z.prompt) ? z.prompt[3] : undefined) as ExtraData | undefined;
    if (!maKartu(extra) || jeMoje(id, extra, m)) continue;
    const faze = fazeHistorie(z);
    if (!faze) continue;
    const u: CiziUloha = { ...zaklad(id, extra), faze, poradi: null, vystupy: faze === "hotovo" ? vystupyHistorie(z) : [] };
    if (u.od !== null && ted - u.od > DEN_MS) continue;
    hotove.push(u);
  }
  hotove.sort((a, b) => (b.od ?? 0) - (a.od ?? 0));
  return { ulohy: [...ulohy, ...hotove.slice(0, MAX_CIZICH_HOTOVYCH)], celkem, bezi };
}
