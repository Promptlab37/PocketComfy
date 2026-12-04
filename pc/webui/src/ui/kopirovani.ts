import { useCallback, useEffect, useRef, useState } from "react";
import { tk } from "../i18n";

function kopirujNahradne(text: string): boolean {
  const predtim = document.activeElement as HTMLElement | null;
  const pole = document.createElement("textarea");
  pole.value = text;
  pole.setAttribute("readonly", "");
  pole.setAttribute("aria-hidden", "true");
  pole.style.position = "fixed";
  pole.style.top = "0";
  pole.style.left = "-9999px";
  pole.style.opacity = "0";
  document.body.appendChild(pole);
  let ok = false;
  try {
    pole.focus({ preventScroll: true });
    pole.select();
    pole.setSelectionRange(0, text.length);
    ok = document.execCommand("copy");
  } catch {
    ok = false;
  }
  pole.remove();
  predtim?.focus?.({ preventScroll: true });
  return ok;
}

export async function kopiruj(text: string): Promise<boolean> {
  try {
    if (window.isSecureContext && navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch {
  }
  return kopirujNahradne(text);
}

export const TEXT_ZKOPIROVANO = tk("Zkopírováno");
export const TEXT_NEZKOPIROVANO = tk("Nejde zkopírovat, označ text a zkopíruj ho ručně");

export function useKopirovani() {
  const [vysledek, setVysledek] = useState<{ klic: string; ok: boolean } | null>(null);
  const casovac = useRef<number | undefined>(undefined);
  useEffect(() => () => window.clearTimeout(casovac.current), []);
  const zkopiruj = useCallback(async (text: string, klic = "") => {
    const ok = await kopiruj(text);
    setVysledek({ klic, ok });
    window.clearTimeout(casovac.current);
    casovac.current = window.setTimeout(() => setVysledek(null), ok ? 2000 : 5000);
  }, []);
  return { vysledek, zkopiruj };
}
