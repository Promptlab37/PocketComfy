import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { aktualniJazyk, t, vetaServeru } from "../i18n";

export type UrovenNalezu = "chyba" | "upozorneni" | "info" | "ok";

export interface NalezKontroly {
  klic: string;
  uroven: UrovenNalezu;
  text: string;
  text_en?: string;
  cas: number | null;
}

export interface VysledekKontroly {
  nalezy: NalezKontroly[];
  souhrn: { uroven: "chyba" | "upozorneni" | "ok"; chyb: number; upozorneni: number };
  zmereno?: number;
}

export type StavKontroly =
  | { stav: "meri" }
  | { stav: "hotovo"; vysledek: VysledekKontroly }
  | { stav: "chyba"; chyba: string }
  | { stav: "neumi" };

async function odpoved(r: Response): Promise<StavKontroly> {
  if (r.status === 404 || !(r.headers.get("content-type") ?? "").includes("json")) return { stav: "neumi" };
  const data = (await r.json().catch(() => null)) as (StavKontroly & { chyba?: string }) | null;
  if (!r.ok) return { stav: "chyba", chyba: vetaServeru(data) ?? t("Server odpověděl {kod}.", { kod: r.status }) };
  if (!data || !("stav" in data)) return { stav: "neumi" };
  return data;
}

export async function nactiKontrolu(soubor: string): Promise<StavKontroly> {
  return odpoved(await fetch(`/galerie/kontrola?${new URLSearchParams({ soubor })}`, { cache: "no-store" }));
}

export async function zmeritZnovu(soubor: string): Promise<StavKontroly> {
  return odpoved(
    await fetch("/galerie/kontrola", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify({ soubor }),
    }),
  );
}

export function urovenKontroly(v: VysledekKontroly): "chyba" | "upozorneni" | "ok" {
  if (v.souhrn?.uroven === "chyba" || v.nalezy.some((n) => n.uroven === "chyba")) return "chyba";
  if (v.souhrn?.uroven === "upozorneni" || v.nalezy.some((n) => n.uroven === "upozorneni")) return "upozorneni";
  return "ok";
}

export function textNalezu(n: NalezKontroly): string {
  return aktualniJazyk() === "en" && n.text_en ? n.text_en : n.text;
}

export function serazeneNalezy(v: VysledekKontroly): NalezKontroly[] {
  const poradi: Record<UrovenNalezu, number> = { chyba: 0, upozorneni: 1, info: 2, ok: 3 };
  return v.nalezy.toSorted((a, b) => poradi[a.uroven] - poradi[b.uroven]);
}

export function casKontroly(s: number): string {
  const c = Math.max(0, Math.floor(s));
  return `${Math.floor(c / 60)}:${String(c % 60).padStart(2, "0")}`;
}

export const useKontrola = (soubor: string, zapnuto = true) =>
  useQuery({
    queryKey: ["kontrola-videa", soubor],
    queryFn: () => nactiKontrolu(soubor),
    enabled: zapnuto && !!soubor,
    staleTime: Infinity,
    retry: false,
    refetchInterval: (q) => (q.state.data?.stav === "meri" ? 3000 : false),
  });

export function useZmeritZnovu(soubor: string) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: () => zmeritZnovu(soubor),
    onSuccess: (data) => qc.setQueryData(["kontrola-videa", soubor], data),
  });
}
