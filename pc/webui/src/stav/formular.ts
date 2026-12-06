import { useEffect, useState } from "react";
import { UDALOST_PREVZIT } from "../api/odeslat";
import { useKoncept } from "./konceptySync";

function nacti<T extends object>(klic: string, vychozi: T): T {
  try {
    const t = localStorage.getItem(klic);
    return t ? { ...vychozi, ...(JSON.parse(t) as Partial<T>) } : vychozi;
  } catch {
    return vychozi;
  }
}

export function useFormular<T extends object>(klic: string, vychozi: T) {
  const [f, setF] = useState<T>(() => nacti(klic, vychozi));

  useEffect(() => {
    try {
      localStorage.setItem(klic, JSON.stringify(f));
    } catch {
    }
  }, [klic, f]);

  useEffect(() => {
    const naPrevzeti = (e: Event) => {
      if ((e as CustomEvent<string>).detail === klic) setF(nacti(klic, vychozi));
    };
    window.addEventListener(UDALOST_PREVZIT, naPrevzeti);
    return () => window.removeEventListener(UDALOST_PREVZIT, naPrevzeti);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [klic]);

  useKoncept(klic, f, setF, vychozi);

  const uprav = (zmena: Partial<T> | ((s: T) => Partial<T>)) => setF((s) => ({ ...s, ...(typeof zmena === "function" ? zmena(s) : zmena) }));
  return [f, uprav] as const;
}
