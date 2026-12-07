import { UDALOST_PREVZIT } from "../api/odeslat";
import type { IdKarty } from "../karty/karty";

const POLE_ZADANI: Partial<Record<IdKarty, { klic: string; pole: string; vnorene?: string }>> = {
  THREESTEP: { klic: "pocketcomfy.beh.threestep", pole: "zadani" },
  ALLINONE: { klic: "pocketcomfy.beh.allinone", pole: "prompt" },
  LONGMM: { klic: "pocketcomfy.beh.longmm", pole: "prompt" },
  UPRAVA_VIDEA: { klic: "pocketcomfy.beh.upravit", pole: "popis" },
  POHYB: { klic: "pocketcomfy.beh.pohyb", pole: "popis" },
  IMAGE: { klic: "pocketcomfy.obrazek", pole: "zadani" },
  EDIT: { klic: "pocketcomfy.uprava", pole: "zadani" },
};

export function prenesZadani(odkud: IdKarty, kam: IdKarty) {
  const c = POLE_ZADANI[odkud];
  if (!c || odkud === kam) return;
  try {
    const f = JSON.parse(localStorage.getItem(c.klic) ?? "{}") as Record<string, unknown>;
    if (typeof f[c.pole] === "string") vlozPopisDoKarty(kam, f[c.pole] as string);
  } catch {
  }
}

function vlozPopisDoKarty(karta: IdKarty, popis: string) {
  const c = POLE_ZADANI[karta];
  if (!c || !popis.trim()) return;
  try {
    const f = JSON.parse(localStorage.getItem(c.klic) ?? "{}") as Record<string, unknown>;
    if (typeof f[c.pole] === "string" && (f[c.pole] as string).trim()) return;
    localStorage.setItem(c.klic, JSON.stringify({ ...f, [c.pole]: popis.trim() }));
    window.dispatchEvent(new CustomEvent(UDALOST_PREVZIT, { detail: c.klic }));
  } catch {
  }
}
