import {
  ChybaSluzby,
  odesliGraf,
  postavGrafStoryboardu,
  postavGrafUpravy,
  postavGrafZvetseni,
  postavNavrhStoryboardu,
  type ObrazekVystupu,
  type PozadavekObrazku,
  type PozadavekStoryboardu,
  type PozadavekUpravy,
  type PozadavekVidea,
  type PozadavekZvetseni,
  type VysledekStoryboardu,
} from "./jadro";
import { adresaObrazku, clientId, nactiUlohuZHistorie, nahrajObrazek, zrusUlohu } from "./comfy";
import { odesliObrazek, odesliVideo, prevezmiNastaveni, zapis, zkontroluj } from "./odeslat";
import { pridejUlohu, textZVystupu, tridyZGrafu, type Uloha } from "../stav/ulohy";
import { odesliBeh, sNovymSeedem, type PozadavekBehu } from "./beh";
import { t, tk, tn } from "../i18n";
import { nazevKarty } from "../karty/karty";

export const KLIC_UPRAVA = "pocketcomfy.uprava";
export const KLIC_ZVETSIT = "pocketcomfy.zvetsit";
export const KLIC_STORYBOARD = "pocketcomfy.storyboard";

const jenJmeno = (cesta: string) => cesta.slice(cesta.lastIndexOf("/") + 1);

export async function odesliUpravu(p: PozadavekUpravy, modelTitle: string): Promise<string> {
  const v = await postavGrafUpravy(p);
  await zkontroluj(v.graf);
  const { prompt_id } = await odesliGraf(v.graf, clientId(), nazevKarty("/uprava"), p.zadani);
  pridejUlohu({
    promptId: prompt_id,
    druh: "uprava",
    tridyUzlu: tridyZGrafu(v.graf),
    odeslano: Date.now(),
    zadani: p.zadani,
    modelTitle,
    pomer: tn(p.fotky.length, "{n} fotka", "{n} fotky", "{n} fotek"),
    kroky: v.kroky,
    seed: v.seed,
    poznamky: v.poznamky,
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export async function odesliZvetseni(p: PozadavekZvetseni, modelTitle: string, velikost: string): Promise<string> {
  const v = await postavGrafZvetseni(p);
  await zkontroluj(v.graf);
  const { prompt_id } = await odesliGraf(v.graf, clientId(), nazevKarty("/zvetsit"), jenJmeno(p.fotka));
  pridejUlohu({
    promptId: prompt_id,
    druh: "zvetsit",
    tridyUzlu: tridyZGrafu(v.graf),
    odeslano: Date.now(),
    zadani: jenJmeno(p.fotka),
    modelTitle,
    pomer: velikost,
    kroky: 0,
    seed: v.seed,
    poznamky: v.poznamky,
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export const TEXT_KROK_NAVRH = tk("Krok 1 ze 2: navrhuji záběry z děje…");
export const TEXT_KROK_LIST = tk("Krok 2 ze 2: posílám storyboard ke kreslení…");
const TEXT_NAVRH_SELHAL = tk("Návrh záběrů se nepovedl. Zkus to znovu.");
const TEXT_NAVRH_TRVA = tk("Návrh záběrů trvá moc dlouho. Zkus to znovu.");
const NAVRH_NEJDELE_MS = 15 * 60_000;

const pockej = (ms: number) => new Promise((hotovo) => setTimeout(hotovo, ms));

async function pockejNaNavrh(promptId: string, uzelTextu: string): Promise<string> {
  const zacatek = Date.now();
  while (Date.now() - zacatek < NAVRH_NEJDELE_MS) {
    await pockej(1500);
    const z = await nactiUlohuZHistorie(promptId).catch(() => null);
    if (!z) continue;
    if (z.status?.status_str === "error") throw new Error(t(TEXT_NAVRH_SELHAL));
    const text = textZVystupu((z.outputs?.[uzelTextu] as Record<string, unknown> | undefined) ?? null);
    if (text) return text;
    if (z.status?.completed) throw new Error(t(TEXT_NAVRH_SELHAL));
  }
  await zrusUlohu(promptId, false).catch(() => undefined);
  throw new Error(t(TEXT_NAVRH_TRVA));
}

export async function odesliStoryboard(
  p: Omit<PozadavekStoryboardu, "navrh">,
  title: string,
  naKrok?: (text: string) => void,
): Promise<string> {
  let v: VysledekStoryboardu | null = null;
  for (let pokus = 0; pokus < 2 && !v; pokus++) {
    naKrok?.(TEXT_KROK_NAVRH);
    const n = await postavNavrhStoryboardu(p.dej);
    await zkontroluj(n.graf);
    const navrh = await odesliGraf(n.graf, clientId(), nazevKarty("/storyboard"), p.dej, true);
    const text = await pockejNaNavrh(navrh.prompt_id, n.uzelTextu);
    try {
      v = await postavGrafStoryboardu({ ...p, navrh: text });
    } catch (e) {
      if (!(e instanceof ChybaSluzby && e.duvod === "navrh_bez_zaberu" && pokus === 0)) throw e;
    }
  }
  if (!v) throw new Error(t(TEXT_NAVRH_SELHAL));
  naKrok?.(TEXT_KROK_LIST);
  await zkontroluj(v.graf);
  const { prompt_id } = await odesliGraf(v.graf, clientId(), nazevKarty("/storyboard"), p.dej);
  pridejUlohu({
    promptId: prompt_id,
    druh: "storyboard",
    tridyUzlu: tridyZGrafu(v.graf),
    odeslano: Date.now(),
    zadani: p.dej,
    modelTitle: title,
    pomer: `${v.sirka}×${v.vyska}`,
    kroky: v.kroky,
    seed: v.seed,
    poznamky: v.poznamky,
    pozadavek: { ...p, seed: v.seed },
  });
  return prompt_id;
}

export function odesliZnovu(u: Uloha): Promise<string> {
  if (u.behId) {
    const p = u.pozadavek as PozadavekBehu;
    return odesliBeh(
      sNovymSeedem(p.zadost),
      { cesta: u.cesta ?? "/obrazek", stitek: u.stitek, zadani: u.zadani, modelTitle: u.modelTitle, pomer: u.pomer, sekundy: u.sekundy },
      p.klic,
      p.formular,
    );
  }
  switch (u.druh) {
    case "video":
      return odesliVideo({ ...(u.pozadavek as PozadavekVidea), seed: -1 }, u.modelTitle);
    case "uprava":
      return odesliUpravu({ ...(u.pozadavek as PozadavekUpravy), seed: -1 }, u.modelTitle);
    case "zvetsit":
      return odesliZvetseni({ ...(u.pozadavek as PozadavekZvetseni), seed: -1 }, u.modelTitle, u.pomer);
    case "storyboard":
      return odesliStoryboard({ ...(u.pozadavek as Omit<PozadavekStoryboardu, "navrh">), seed: -1 }, u.modelTitle);
    default:
      return odesliObrazek({ ...(u.pozadavek as PozadavekObrazku), seed: -1 }, u.modelTitle, u.pomer);
  }
}

export function prevezmiKartu(u: Uloha) {
  if (u.behId) {
    const b = u.pozadavek as PozadavekBehu;
    zapis(b.klic, "seedNahodny" in b.formular ? { ...b.formular, seedNahodny: false, seed: u.seed } : b.formular);
    return;
  }
  const p = u.pozadavek as Record<string, unknown>;
  switch (u.druh) {
    case "uprava":
      zapis(KLIC_UPRAVA, {
        zadani: p.zadani, fotky: p.fotky ?? [], motor: p.motor, kroky: p.kroky ?? null, detailer: !!p.detailer,
        pruhledne: !!p.pruhledne, vylepsit: p.vylepsit, flux3Pup: p.flux3Pup, flux3PupOdvazany: p.flux3PupOdvazany,
        seedNahodny: false, seed: p.seed,
      });
      break;
    case "zvetsit":
      zapis(KLIC_ZVETSIT, { fotka: p.fotka, metoda: p.metoda, mrizka: p.mrizka, nasobek: p.nasobek, seedNahodny: false, seed: p.seed });
      break;
    case "storyboard":
      zapis(KLIC_STORYBOARD, { dej: p.dej, pomer: p.pomer, seedNahodny: false, seed: p.seed, lory: p.lory ?? [] });
      break;
    case "video":
    case "obrazek":
      prevezmiNastaveni(u.druh, u.pozadavek);
  }
}

export async function doKarty(o: ObrazekVystupu, kam: "uprava" | "zvetsit"): Promise<void> {
  const odpoved = await fetch(adresaObrazku(o));
  if (!odpoved.ok) throw new Error(t("Obrázek se nepodařilo načíst."));
  const blob = await odpoved.blob();
  const jmeno = await nahrajObrazek(new File([blob], o.filename, { type: blob.type || "image/png" }));
  if (kam === "uprava") zapis(KLIC_UPRAVA, { fotky: [jmeno] });
  else zapis(KLIC_ZVETSIT, { fotka: jmeno });
}
