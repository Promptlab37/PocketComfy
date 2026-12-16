import { useQuery } from "@tanstack/react-query";
import { ChybaSluzby, ctiJson } from "./jadro";

export interface PuvodVysledku {
  modely: string[];
  lory: string[];
  seed: number | null;
  zadani: string[];
  vylepsene: string | null;
  vysledne_zadani: string | null;
  reference: string[];
  text: string;
}

export async function nactiPuvod(promptId: string): Promise<PuvodVysledku | null> {
  try {
    return await ctiJson<PuvodVysledku>(`/komfy/puvod/${encodeURIComponent(promptId)}`);
  } catch (e) {
    if (e instanceof ChybaSluzby && e.kod === 404) return null;
    throw e;
  }
}

export const usePuvod = (promptId: string, zapnuto: boolean) =>
  useQuery({ queryKey: ["puvod", promptId], queryFn: () => nactiPuvod(promptId), enabled: zapnuto, staleTime: Infinity, retry: false });
