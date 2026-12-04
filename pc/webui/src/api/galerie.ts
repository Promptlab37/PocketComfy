import { t } from "../i18n";

export interface SouborGalerie {
  soubor: string;
  video: boolean;
  velikost: number;
  cas: number;
}

export interface VysledekSmazani {
  davka: string | null;
  presunuto: string[];
  chyby: { soubor: string; chyba: string }[];
}

async function json<T>(odpoved: Response): Promise<T> {
  const data = (await odpoved.json().catch(() => null)) as (T & { chyba?: string }) | null;
  if (!odpoved.ok) throw new Error(data?.chyba ?? t("Server odpověděl {kod}.", { kod: odpoved.status }));
  return data as T;
}

export async function nactiSouboryGalerie(): Promise<SouborGalerie[] | null> {
  const odpoved = await fetch("/galerie/soubory?max=5000", { cache: "no-store" });
  if (odpoved.status === 404 || !(odpoved.headers.get("content-type") ?? "").includes("json")) return null;
  return (await json<{ soubory: SouborGalerie[] }>(odpoved)).soubory;
}

export async function smazatZGalerie(soubory: string[]): Promise<VysledekSmazani> {
  return json<VysledekSmazani>(
    await fetch("/galerie/smazat", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify({ soubory }),
    }),
  );
}

export async function obnovitDoGalerie(davka: string): Promise<{ obnoveno: string[]; chyby: { soubor: string; chyba: string }[] }> {
  return json(
    await fetch("/galerie/obnovit", {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=utf-8" },
      body: JSON.stringify({ davka }),
    }),
  );
}
