import { useEffect, useRef, type RefObject } from "react";

const FOKUSOVATELNE = 'a[href], button:not([disabled]), input:not([disabled]), textarea:not([disabled]), select:not([disabled]), video[controls], [tabindex]:not([tabindex="-1"])';

export function useDialog(kontejner: RefObject<HTMLElement | null>, onClose: () => void) {
  const zavri = useRef(onClose);
  useEffect(() => {
    zavri.current = onClose;
  }, [onClose]);

  useEffect(() => {
    const predtim = document.activeElement as HTMLElement | null;
    const k = kontejner.current;
    if (!k) return;
    const prvky = () => Array.from(k.querySelectorAll<HTMLElement>(FOKUSOVATELNE)).filter((p) => p.offsetParent !== null);
    if (!k.contains(document.activeElement)) (prvky()[0] ?? k).focus({ preventScroll: true });

    const klavesa = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        e.stopPropagation();
        zavri.current();
        return;
      }
      if (e.key !== "Tab") return;
      const p = prvky();
      if (!p.length) {
        e.preventDefault();
        k.focus({ preventScroll: true });
        return;
      }
      const prvni = p[0];
      const posledni = p[p.length - 1];
      const aktivni = document.activeElement as HTMLElement | null;
      if (!aktivni || !k.contains(aktivni)) {
        e.preventDefault();
        prvni.focus();
      } else if (e.shiftKey && aktivni === prvni) {
        e.preventDefault();
        posledni.focus();
      } else if (!e.shiftKey && aktivni === posledni) {
        e.preventDefault();
        prvni.focus();
      }
    };
    document.addEventListener("keydown", klavesa);
    return () => {
      document.removeEventListener("keydown", klavesa);
      if (predtim && document.contains(predtim)) predtim.focus({ preventScroll: true });
    };
  }, [kontejner]);
}
