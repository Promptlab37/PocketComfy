import { odesliGraf, postavGrafObrazku, postavGrafVidea, type PozadavekObrazku, type PozadavekVidea } from "./jadro";
import { adresaObrazku, clientId, nahrajObrazek } from "./comfy";
import type { ObrazekVystupu } from "./jadro";
import { pridejUlohu, tridyZGrafu } from "../stav/ulohy";
import { nazevKarty } from "../karty/karty";
import { gb, kontrolaGrafu, type KontrolaGrafu } from "./modely";
import { t } from "../i18n";

export class ChybiModely extends Error {
  constructor(public kontrola: KontrolaGrafu) {
    super(t("Tahle karta ještě potřebuje stáhnout modely ({gb}). Stáhneš je tlačítkem nad formulářem nebo na stránce Modely.", { gb: gb(kontrola.gb_chybi * 1e9) }));
  }
}

export async function zkontroluj(graf: unknown) {
  const k = await kontrolaGrafu(graf);
  if (k && !k.ok && k.chybi.length) throw new ChybiModely(k);
}

export async function odesliObrazek(p: PozadavekObrazku, modelTitle: string, pomer: string): Promise<string> {
  const v = await postavGrafObrazku(p);
  await zkontroluj(v.graf);
  const { prompt_id, poznamky: poVypadku } = await odesliGraf(v.graf, clientId(), nazevKarty("/obrazek"), p.zadani);
  pridejUlohu({
    promptId: prompt_id,
    druh: "obrazek",
    tridyUzlu: tridyZGrafu(v.graf),
    odeslano: Date.now(),
    zadani: p.zadani,
    modelTitle,
    pomer,
    kroky: v.kroky,
    seed: v.seed,
    poznamky: [...v.poznamky, ...poVypadku],
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export async function odesliVideo(p: PozadavekVidea, title: string): Promise<string> {
  const v = await postavGrafVidea(p);
  await zkontroluj(v.graf);
  const { prompt_id, poznamky: poVypadku } = await odesliGraf(v.graf, clientId(), nazevKarty("/video"), p.zadani);
  pridejUlohu({
    promptId: prompt_id,
    druh: "video",
    tridyUzlu: tridyZGrafu(v.graf),
    odeslano: Date.now(),
    zadani: p.zadani,
    modelTitle: title,
    pomer: `${v.sirka}×${v.vyska}`,
    kroky: 5,
    seed: v.seed,
    poznamky: [...v.poznamky, ...poVypadku],
    sekundy: v.sekundy,
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export const UDALOST_PREVZIT = "pocketcomfy:prevzit";
export const KLIC_OBRAZEK = "pocketcomfy.obrazek";
export const KLIC_VIDEO = "pocketcomfy.video";

export function zapis(klic: string, zmena: Record<string, unknown>) {
  try {
    const stary = JSON.parse(localStorage.getItem(klic) ?? "{}") as Record<string, unknown>;
    localStorage.setItem(klic, JSON.stringify({ ...stary, ...zmena }));
  } catch {
  }
  window.dispatchEvent(new CustomEvent(UDALOST_PREVZIT, { detail: klic }));
}

export function nastaveniUlohy(druh: "obrazek" | "video", pozadavek: unknown): { klic: string; zmena: Record<string, unknown> } {
  const p = pozadavek as Record<string, unknown>;
  if (druh === "obrazek") {
    return {
      klic: KLIC_OBRAZEK,
      zmena: {
        zadani: p.zadani, model: p.model, pomer: p.pomer, kroky: p.kroky ?? null, cfg: p.cfg ?? null,
        seedNahodny: false, seed: p.seed, lory: p.lory ?? [], flux3Pup: p.flux3Pup, flux3PupOdvazany: p.flux3PupOdvazany,
        qwen21Vylepsit: p.qwen21Vylepsit, qwen21Dvak: !!p.qwen21Dvak, qwen21Detailer: !!p.qwen21Detailer,
      },
    };
  }
  return {
    klic: KLIC_VIDEO,
    zmena: {
      zadani: p.zadani, pomer: p.pomer, sekundy: p.sekundy, rychlaPozornost: p.rychlaPozornost,
      seedNahodny: false, seed: p.seed, lory: p.lory ?? [], fotky: p.reference ?? [],
    },
  };
}

export async function doVideaJakoPostava(o: ObrazekVystupu): Promise<void> {
  const odpoved = await fetch(adresaObrazku(o));
  if (!odpoved.ok) throw new Error(t("Obrázek se nepodařilo načíst."));
  const blob = await odpoved.blob();
  const jmeno = await nahrajObrazek(new File([blob], o.filename, { type: blob.type || "image/png" }));
  type Fotka = { jmeno: string; nazev: string; meta: null };
  let fotky: Fotka[] = [];
  try {
    fotky = ((JSON.parse(localStorage.getItem(KLIC_VIDEO_BEH) ?? "{}") as { fotky?: Fotka[] }).fotky ?? []).filter((f) => f && f.jmeno);
  } catch {
    fotky = [];
  }
  zapis(KLIC_VIDEO_BEH, { fotky: [...fotky.filter((f) => f.jmeno !== jmeno), { jmeno, nazev: o.filename, meta: null }].slice(-4) });
}

export const KLIC_VIDEO_BEH = "pocketcomfy.beh.threestep";
