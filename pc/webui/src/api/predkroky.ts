import { useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { ctiJson, posliJson } from "./jadro";
import { sClaudem } from "../stav/claude";
import { t, vetaServeru } from "../i18n";

export type NazevPredkroku =
  | "cteni"
  | "navrh-zaberu"
  | "napsat-prompty"
  | "namluvit"
  | "nahravky"
  | "bubliny"
  | "nahled"
  | "vylepsit"
  | "video-info"
  | "hlas-vzorek"
  | "obsadit-hlasy"
  | "storyboard-plan"
  | "storyboard-prepis"
  | "storyboard-list"
  | "storyboard-oprava";

export interface UlohaPredkroku {
  id: string;
  druh: string;
  stav: "CEKA" | "PREDKROK" | "HOTOVO" | "CHYBA" | "ZRUSENO" | string;
  postup: number;
  poznamka: string | null;
  claudeZprava: string | null;
  chyba: string | null;
  nabidni?: string;
  vysledek: Record<string, unknown> | null;
}

const KONEC = new Set(["HOTOVO", "CHYBA", "ZRUSENO"]);

export const spustPredkrok = (nazev: NazevPredkroku, telo: unknown) => posliJson<UlohaPredkroku>(`/predkroky/${nazev}`, sClaudem(telo));
export const nactiPredkrok = async (id: string) => vJazyce(await ctiJson<UlohaPredkroku>(`/predkroky/ulohy/${encodeURIComponent(id)}`));
export const zrusPredkrok = (id: string) => posliJson<UlohaPredkroku>(`/predkroky/ulohy/${encodeURIComponent(id)}/zrusit`, {});

function vJazyce(u: UlohaPredkroku): UlohaPredkroku {
  return { ...u, poznamka: vetaServeru(u, "poznamka"), chyba: vetaServeru(u, "chyba"), claudeZprava: vetaServeru(u, "claudeZprava") };
}

const pockej = (ms: number) => new Promise((r) => setTimeout(r, ms));

export async function predkrokAPockej<T = Record<string, unknown>>(
  nazev: NazevPredkroku,
  telo: unknown,
  prubeh?: (u: UlohaPredkroku) => void,
  zruseno?: () => boolean,
): Promise<{ vysledek: T; uloha: UlohaPredkroku }> {
  let u = await spustPredkrok(nazev, telo);
  prubeh?.(u);
  while (!KONEC.has(u.stav)) {
    await pockej(1000);
    if (zruseno?.()) {
      u = await zrusPredkrok(u.id);
      break;
    }
    u = await nactiPredkrok(u.id);
    prubeh?.(u);
  }
  if (u.stav === "CHYBA") throw new Error(u.chyba ?? t("Krok se nepovedl."));
  if (u.stav === "ZRUSENO") throw new Error(t("Zrušeno."));
  return { vysledek: (u.vysledek ?? {}) as T, uloha: u };
}

export function usePredkrok() {
  const [uloha, setUloha] = useState<UlohaPredkroku | null>(null);
  const [bezi, setBezi] = useState<NazevPredkroku | null>(null);
  const [chyba, setChyba] = useState<string | null>(null);
  const zrusit = useRef(false);

  async function spust<T = Record<string, unknown>>(nazev: NazevPredkroku, telo: unknown): Promise<T | null> {
    if (bezi) return null;
    zrusit.current = false;
    setBezi(nazev);
    setChyba(null);
    try {
      const { vysledek, uloha: u } = await predkrokAPockej<T>(nazev, telo, setUloha, () => zrusit.current);
      setUloha(u);
      return vysledek;
    } catch (e) {
      setChyba((e as Error).message);
      return null;
    } finally {
      setBezi(null);
    }
  }

  return {
    spust,
    bezi,
    uloha,
    chyba,
    zrus: () => {
      zrusit.current = true;
    },
    smazChybu: () => setChyba(null),
  };
}

export interface ReplikaFilmu {
  panel: number;
  index: number;
  klic: string;
  kdo: string;
  text: string;
  podani: string;
  model: string;
  platna: boolean;
  stav: string;
  nahravka: { jmeno: string; sekundy: number; pokus: number; model: string; hlas: string } | null;
}

export interface OdhadReci {
  panel: number;
  rec_s: number;
  potreba_s: number;
  panel_s: number;
  max_repliky_s: number;
  namluveno: boolean;
  problem: "panel" | "usek" | null;
  replika: string;
  replika_s: number;
}

export function useReplikyFilmu(scena: Record<string, unknown>, zapnuto: boolean) {
  const panely = ((scena.panely as Record<string, unknown>[] | undefined) ?? []).map((p) => [p.cislo, p.repliky, p.podani, p.sekundy]);
  const klic = JSON.stringify([panely, scena.hlasyMluvcich, scena.modelReplik, scena.hlasovyModel, scena.nahravky, scena.dialogyHiggs, scena.zamcenaStopa, scena.jazyk]);
  return useQuery({
    queryKey: ["predkroky", "repliky", klic],
    queryFn: () => posliJson<{ repliky: ReplikaFilmu[]; mluvci: string[]; souhrn: string; odhady?: OdhadReci[] }>("/predkroky/repliky", { sbFilmScene: scena }),
    enabled: zapnuto,
    placeholderData: (p) => p,
    staleTime: 30_000,
    retry: false,
  });
}

export const upravPrevis = (scena: Record<string, unknown>, zmena: { sada?: string; sablona?: string }) =>
  posliJson<{ previsScene: Record<string, unknown> }>("/predkroky/previs", { previsScene: scena, ...zmena });

export interface Hlas {
  id: string;
  name: string;
  [k: string]: unknown;
}

export function useHlasy(zapnuto = true) {
  return useQuery({
    queryKey: ["predkroky", "hlasy"],
    queryFn: async () => (await ctiJson<{ hlasy: Hlas[] }>("/predkroky/hlasy")).hlasy,
    enabled: zapnuto,
    staleTime: 60_000,
    retry: false,
  });
}

export interface RefMod {
  nazev: string;
  stitek: string;
  vzhled: string;
  jeVideo: boolean;
}

const PLATNY_REFMOD = /^[A-Za-z0-9_\-. ]{1,64}(\/[A-Za-z0-9_\-. ]{1,64}){0,3}$/;

export function useRefMody(zapnuto = true) {
  return useQuery({
    queryKey: ["comfy", "refmods"],
    enabled: zapnuto,
    staleTime: 60_000,
    retry: false,
    queryFn: async (): Promise<RefMod[]> => {
      const r = await fetch("/comfy/minimax_h3/refmods");
      if (!r.ok) return [];
      const d = (await r.json()) as { items?: { visual?: { file?: string; kind?: string }; subject_name?: string; label?: string; appearance?: string }[] };
      return (d.items ?? [])
        .flatMap((o) => {
          const soubor = o.visual?.file ?? "";
          if (!o.visual || !PLATNY_REFMOD.test(soubor) || soubor.split("/").some((c) => c === ".." || c === ".")) return [];
          const stitek = o.subject_name?.trim() || o.label?.trim() || soubor.slice(soubor.lastIndexOf("/") + 1);
          return [{ nazev: soubor, stitek, vzhled: (o.appearance ?? "").replace(/\s+/g, " ").trim().slice(0, 600), jeVideo: o.visual.kind !== "image" }];
        })
        .toSorted((a, b) => a.stitek.toLowerCase().localeCompare(b.stitek.toLowerCase()));
    },
  });
}

export const nahledRefModu = (nazev: string) => `/comfy/minimax_h3/refmods/preview?name=${encodeURIComponent(nazev)}`;

export function adresaVstupu(jmeno: string): string {
  const lomitko = jmeno.lastIndexOf("/");
  const p = new URLSearchParams({ filename: jmeno.slice(lomitko + 1), subfolder: lomitko >= 0 ? jmeno.slice(0, lomitko) : "", type: "input" });
  return `/comfy/view?${p}`;
}
