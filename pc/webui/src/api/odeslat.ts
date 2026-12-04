import { odesliGraf, postavGrafObrazku, postavGrafVidea, type PozadavekObrazku, type PozadavekVidea } from "./jadro";
import { adresaObrazku, clientId, nahrajObrazek } from "./comfy";
import type { ObrazekVystupu } from "./jadro";
import { pridejUlohu, tridyZGrafu } from "../stav/ulohy";
import { gb, kontrolaGrafu, type KontrolaGrafu } from "./modely";
import { t, tn } from "../i18n";

export class ChybiModely extends Error {
  constructor(public kontrola: KontrolaGrafu) {
    const vsechny = kontrola.chybi.map((m) => m.soubor);
    const hodnoty = { nazvy: vsechny.slice(0, 3).join(", "), gb: gb(kontrola.gb_chybi * 1e9) };
    super(
      vsechny.length > 3
        ? tn(
            vsechny.length - 3,
            "Pro tuto kartu chybí: {nazvy} a {n} další ({gb}).",
            "Pro tuto kartu chybí: {nazvy} a {n} další ({gb}).",
            "Pro tuto kartu chybí: {nazvy} a {n} dalších ({gb}).",
            hodnoty,
          )
        : t("Pro tuto kartu chybí: {nazvy} ({gb}).", hodnoty),
    );
  }
}

export async function zkontroluj(graf: unknown) {
  const k = await kontrolaGrafu(graf);
  if (k && !k.ok && k.chybi.length) throw new ChybiModely(k);
}

export async function odesliObrazek(p: PozadavekObrazku, modelTitle: string, pomer: string): Promise<string> {
  const v = await postavGrafObrazku(p);
  await zkontroluj(v.graf);
  const { prompt_id } = await odesliGraf(v.graf, clientId());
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
    poznamky: v.poznamky,
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export async function odesliVideo(p: PozadavekVidea, title: string): Promise<string> {
  const v = await postavGrafVidea(p);
  await zkontroluj(v.graf);
  const { prompt_id } = await odesliGraf(v.graf, clientId());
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
    poznamky: v.poznamky,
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

export function prevezmiNastaveni(druh: "obrazek" | "video", pozadavek: unknown) {
  const p = pozadavek as Record<string, unknown>;
  if (druh === "obrazek") {
    zapis(KLIC_OBRAZEK, {
      zadani: p.zadani, model: p.model, pomer: p.pomer, kroky: p.kroky ?? null, cfg: p.cfg ?? null,
      seedNahodny: false, seed: p.seed, lory: p.lory ?? [], flux3Pup: p.flux3Pup, flux3PupOdvazany: p.flux3PupOdvazany,
      qwen21Vylepsit: p.qwen21Vylepsit, qwen21Dvak: !!p.qwen21Dvak, qwen21Detailer: !!p.qwen21Detailer,
    });
  } else {
    zapis(KLIC_VIDEO, {
      zadani: p.zadani, pomer: p.pomer, sekundy: p.sekundy, rychlaPozornost: p.rychlaPozornost,
      seedNahodny: false, seed: p.seed, lory: p.lory ?? [], fotky: p.reference ?? [],
    });
  }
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
