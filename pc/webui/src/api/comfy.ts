import type { HistorieUlohy, ObrazekVystupu } from "./jadro";
import { t } from "../i18n";

export const COMFY = "/comfy";

export function adresaObrazku(o: ObrazekVystupu, nahled = false): string {
  const p = new URLSearchParams({ filename: o.filename, subfolder: o.subfolder ?? "", type: o.type ?? "output" });
  if (nahled) p.set("preview", "webp;70");
  return `${COMFY}/view?${p.toString()}`;
}

export async function nactiHistorii(max = 50): Promise<Record<string, HistorieUlohy>> {
  const odpoved = await fetch(`${COMFY}/history?max_items=${max}`, { cache: "no-store" });
  if (!odpoved.ok) throw new Error(t("ComfyUI odpovědělo {kod}.", { kod: odpoved.status }));
  return (await odpoved.json()) as Record<string, HistorieUlohy>;
}

export async function nactiVystupy(): Promise<string[] | null> {
  const odpoved = await fetch(`${COMFY}/internal/files/output`, { cache: "no-store" });
  if (odpoved.status === 404) return null;
  if (!odpoved.ok) throw new Error(t("ComfyUI odpovědělo {kod}.", { kod: odpoved.status }));
  const seznam = (await odpoved.json()) as unknown;
  if (!Array.isArray(seznam)) return null;
  return seznam.filter((s): s is string => typeof s === "string").map((s) => s.replace(/ \[output\]$/, ""));
}

export const JE_VIDEO = /\.(mp4|webm|mov|mkv)$/i;

export async function nahrajObrazek(soubor: File): Promise<string> {
  const data = new FormData();
  data.append("image", soubor, soubor.name);
  data.append("type", "input");
  let odpoved: Response;
  try {
    odpoved = await fetch(`${COMFY}/upload/image`, { method: "POST", body: data });
  } catch {
    throw new Error(t("ComfyUI neodpovídá — fotka se nenahrála."));
  }
  if (!odpoved.ok) throw new Error(t("Nahrání fotky selhalo (ComfyUI {kod}).", { kod: odpoved.status }));
  const j = (await odpoved.json()) as { name: string; subfolder?: string };
  return j.subfolder ? `${j.subfolder}/${j.name}` : j.name;
}

export async function zrusUlohu(promptId: string, bezi: boolean): Promise<void> {
  const telo = bezi ? { prompt_id: promptId } : { delete: [promptId] };
  await fetch(`${COMFY}/${bezi ? "interrupt" : "queue"}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(telo),
  });
}

export type PolozkaFronty = [number, string, unknown, ExtraData | undefined, unknown];

export interface ExtraData {
  client_id?: string;
  create_time?: number;
  pocketcomfy?: PopisUlohy;
  [dalsi: string]: unknown;
}

export interface PopisUlohy {
  zdroj?: "web" | "appka" | string;
  karta?: string;
  mod?: string;
  zadani?: string;
  od?: number;
  klient?: string;
  beh?: string;
  pomocny?: boolean;
}

export const MAX_ZADANI_POPISU = 300;

export function extraWebu(karta: string, zadani: string, pomocny = false): ExtraData {
  const p: PopisUlohy = { zdroj: "web", karta, zadani: zadani.trim().slice(0, MAX_ZADANI_POPISU), od: Date.now() };
  if (pomocny) p.pomocny = true;
  return { pocketcomfy: p };
}

export async function nactiFrontu(): Promise<{ queue_running: PolozkaFronty[]; queue_pending: PolozkaFronty[] }> {
  const odpoved = await fetch(`${COMFY}/queue`, { cache: "no-store" });
  if (!odpoved.ok) throw new Error(t("ComfyUI odpovědělo {kod}.", { kod: odpoved.status }));
  return (await odpoved.json()) as { queue_running: PolozkaFronty[]; queue_pending: PolozkaFronty[] };
}

export async function nactiUlohuZHistorie(id: string): Promise<HistorieUlohy | null> {
  const odpoved = await fetch(`${COMFY}/history/${encodeURIComponent(id)}`, { cache: "no-store" });
  if (!odpoved.ok) throw new Error(t("ComfyUI odpovědělo {kod}.", { kod: odpoved.status }));
  const data = (await odpoved.json()) as Record<string, HistorieUlohy>;
  return data[id] ?? null;
}

export function noveId(): string {
  if (typeof crypto.randomUUID === "function") return crypto.randomUUID();
  const b = crypto.getRandomValues(new Uint8Array(16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const h = Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("");
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

export function adresaWs(id: string): string {
  const protokol = location.protocol === "https:" ? "wss:" : "ws:";
  return `${protokol}//${location.host}${COMFY}/ws?clientId=${encodeURIComponent(id)}`;
}

export function clientId(): string {
  const KLIC = "pocketcomfy.clientId";
  try {
    const u = sessionStorage.getItem(KLIC);
    if (u && u.startsWith("web-")) return u;
    const nove = `web-${noveId()}`;
    sessionStorage.setItem(KLIC, nove);
    return nove;
  } catch {
    return zalozniId ?? (zalozniId = `web-${noveId()}`);
  }
}
let zalozniId: string | null = null;

export type ZpravaWs =
  | { type: "status"; data: { status: { exec_info: { queue_remaining: number } } } }
  | { type: "execution_start"; data: { prompt_id: string } }
  | { type: "execution_cached"; data: { prompt_id: string; nodes: string[] } }
  | { type: "executing"; data: { prompt_id?: string; node: string | null } }
  | { type: "progress"; data: { prompt_id?: string; node?: string | null; value: number; max: number } }
  | { type: "executed"; data: { prompt_id: string; node: string; output: Record<string, unknown> | null } }
  | { type: "execution_success"; data: { prompt_id: string } }
  | { type: "execution_interrupted"; data: { prompt_id: string } }
  | { type: "execution_error"; data: { prompt_id: string; node_type?: string; exception_message?: string } }
  | { type: string; data: unknown };

export function nahledZRamce(buf: ArrayBuffer): Blob | null {
  if (buf.byteLength < 8) return null;
  const pohled = new DataView(buf);
  const udalost = pohled.getUint32(0);
  if (udalost !== 1) return null;
  const format = pohled.getUint32(4);
  const typ = format === 2 ? "image/png" : "image/jpeg";
  return new Blob([buf.slice(8)], { type: typ });
}
