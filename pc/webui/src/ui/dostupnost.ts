import { useQuery } from "@tanstack/react-query";
import { useLocation } from "react-router";
import { nactiStavServeru } from "../api/server";
import { kartaPodleCesty } from "../karty/karty";
import { t } from "../i18n";

export function useComfyProKartu(): { duvod: string; startuje: boolean; spravuje: boolean } | null {
  const stav = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const k = kartaPodleCesty(useLocation().pathname);
  if (!k?.vystup) return null;
  if (stav.isError) return { duvod: t("Server PocketComfy neodpovídá — teď nejde nic vytvořit."), startuje: false, spravuje: false };
  const s = stav.data;
  if (!s || s.comfyZije) return null;
  const p = s.sluzby.comfyui;
  if (p?.bezi || s.comfyStartuje) return { duvod: t("ComfyUI se teprve spouští — za chvíli půjde generovat."), startuje: true, spravuje: true };
  return { duvod: t("ComfyUI neběží — teď nejde nic vytvořit."), startuje: false, spravuje: !!p };
}

export function useDuvodComfy(): string | null {
  return useComfyProKartu()?.duvod ?? null;
}
