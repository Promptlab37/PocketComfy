import type { IdKarty } from "./kartyAppky.gen";
import { tk } from "../i18n";

export interface VolbaKarty {
  jmeno: string;
  nazev: string;
  dovetek?: string;
}

export const VOLBY_KARET: Partial<Record<IdKarty, VolbaKarty[]>> = {
  IMAGE: [
    { jmeno: "QWEN21", nazev: "Qwen Image 2.1" },
    { jmeno: "FLUX3", nazev: "FLUX 3 Klein" },
    { jmeno: "KLEIN", nazev: "FLUX.2 Klein 9B" },
    { jmeno: "ERNIE", nazev: "ERNIE Image Turbo" },
    { jmeno: "SENSENOVA", nazev: "SenseNova U1.6" },
    { jmeno: "MING", nazev: "Ming-Image 0.2" },
    { jmeno: "H3IMAGE", nazev: "MiniMax H3 Image" },
  ],
  SBLIST: [
    { jmeno: "STORYBOARD", nazev: "Qwen Image 2.1" },
    { jmeno: "H3IMAGE", nazev: "MiniMax H3 Image" },
  ],
  EDIT: [
    { jmeno: "QWEN21", nazev: "Qwen Image 2.1" },
    { jmeno: "KLEIN", nazev: "FLUX.2 Klein 9B" },
    { jmeno: "FLUX3", nazev: "FLUX 3 Klein" },
    { jmeno: "H3IMAGE", nazev: "MiniMax H3 Image" },
    { jmeno: "SENSENOVA", nazev: "SenseNova U1.6" },
    { jmeno: "MING", nazev: "Ming-Image 0.2" },
  ],
  INPAINT: [
    { jmeno: "FILL", nazev: "Flux Fill" },
    { jmeno: "KLEIN", nazev: "FLUX.2 Klein" },
    { jmeno: "QWEN21", nazev: "Qwen Image 2.1" },
  ],
  FACESWAP: [
    { jmeno: "QWEN21", nazev: "Qwen Image 2.1" },
    { jmeno: "FLUX", nazev: "Flux Fill" },
  ],
  UPSCALE: [
    { jmeno: "SEEDVR2", nazev: tk("Dokreslit detaily (pomalé)") },
    { jmeno: "DLSS", nazev: tk("Jen zaostřit (rychlé)") },
    { jmeno: "CHYTRE", nazev: tk("Chytré zvětšení") },
    { jmeno: "KANDINSKY", nazev: tk("Zvětšit 2× nebo 4×") },
    { jmeno: "REALNA", nazev: tk("Realistická fotka") },
  ],
  MODEL3D: [
    { jmeno: "TRELLIS", nazev: tk("Rychlý") },
    { jmeno: "PIXAL3D", nazev: tk("Přesnější tvar") },
    { jmeno: "PIXAL3D_MV", nazev: tk("Více pohledů") },
  ],
  MUSIC: [
    { jmeno: "YUE2", nazev: "YuE2 3B" },
    { jmeno: "ACE_FLASH", nazev: "ACE Music v1 Flash" },
  ],
  LONGMM: [
    { jmeno: "TURBO", nazev: tk("Rychlé") },
    { jmeno: "FASTVIDEO", nazev: tk("Nejrychlejší") },
    { jmeno: "EROS", nazev: tk("Kvalitní s detaily") },
    { jmeno: "TRIPLUSDVA", nazev: tk("Ostřejší (dva průchody)") },
    { jmeno: "EROSTURBO", nazev: tk("Rychlé s detaily") },
    { jmeno: "SINGULARITY", nazev: tk("Ostré HD") },
    { jmeno: "V2KVALITA", nazev: tk("Nejvěrnější") },
  ],
  UPRAVA_VIDEA: [
    { jmeno: "PREMALOVAT", nazev: tk("Přemalovat") },
    { jmeno: "POSTAVA_SCAIL", nazev: tk("Vyměnit postavu"), dovetek: "SCAIL-2" },
    { jmeno: "POSTAVA_H3", nazev: tk("Vyměnit postavu"), dovetek: "MiniMax H3" },
    { jmeno: "PREDLOHA", nazev: tk("Podle předlohy") },
    { jmeno: "ZADANI", nazev: tk("Podle zadání") },
    { jmeno: "HLAS", nazev: tk("Změnit hlas") },
    { jmeno: "RYCHLOST", nazev: tk("Rychlost pohybu") },
  ],
  VYLEPSENI_VIDEA: [
    { jmeno: "ZVETSIT", nazev: tk("Zvětšit") },
    { jmeno: "ZPLYNULIT", nazev: tk("Zplynulit") },
    { jmeno: "OBNOVIT", nazev: tk("Obnovit detaily") },
  ],
  POHYB: [
    { jmeno: "HUDBA", nazev: tk("Podle hudby") },
    { jmeno: "VIDEO", nazev: tk("Podle videa") },
  ],
};

export function klicVolby(karta: IdKarty, jmeno: string): string {
  return `${karta}.${jmeno}`;
}

export function kliceKarty(karta: IdKarty): string[] {
  return (VOLBY_KARET[karta] ?? []).map((v) => klicVolby(karta, v.jmeno));
}

export function viditelneHodnoty<T>(karta: IdKarty, hodnoty: readonly T[], skryteVolby: ReadonlySet<string>, zvolena?: unknown, jmeno: (h: T) => string = String): T[] {
  if (!skryteVolby.size) return [...hodnoty];
  const videt = hodnoty.filter((h) => jmeno(h) === zvolena || !skryteVolby.has(klicVolby(karta, jmeno(h))));
  return videt.length ? videt : [...hodnoty];
}
