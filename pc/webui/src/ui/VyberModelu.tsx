import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { Check, ChevronDown } from "lucide-react";
import { t } from "../i18n";

export function VyberModelu<T extends string>({
  modely, zvoleny, onChange, popisek = t("Model"), disabled = false,
}: {
  modely: { id: T; title: string; popis?: string }[];
  zvoleny?: string;
  onChange: (id: T) => void;
  popisek?: string;
  disabled?: boolean;
}) {
  const [otevreno, setOtevreno] = useState(false);
  const [aktivni, setAktivni] = useState(0);
  const obal = useRef<HTMLDivElement>(null);
  const tlacitko = useRef<HTMLButtonElement>(null);
  const volby = useRef<(HTMLButtonElement | null)[]>([]);
  const hledani = useRef({ text: "", cas: 0 });
  const id = useId();
  const model = modely.find((m) => m.id === zvoleny);

  useEffect(() => {
    if (!otevreno) return;
    const ven = (e: PointerEvent) => {
      if (!obal.current?.contains(e.target as Node)) setOtevreno(false);
    };
    document.addEventListener("pointerdown", ven);
    return () => document.removeEventListener("pointerdown", ven);
  }, [otevreno]);

  useEffect(() => {
    if (!otevreno) return;
    volby.current[aktivni]?.focus({ preventScroll: true });
    volby.current[aktivni]?.scrollIntoView({ block: "nearest" });
  }, [otevreno, aktivni]);

  const otevri = (posledni = false) => {
    hledani.current = { text: "", cas: 0 };
    setAktivni(posledni ? modely.length - 1 : Math.max(0, modely.findIndex((m) => m.id === zvoleny)));
    setOtevreno(true);
  };
  const zavri = () => {
    setOtevreno(false);
    tlacitko.current?.focus({ preventScroll: true });
  };
  const zvol = (index: number) => {
    if (modely[index]) onChange(modely[index].id);
    zavri();
  };
  const klavesa = (e: KeyboardEvent) => {
    if (e.key === "Tab") {
      if (e.shiftKey) {
        e.preventDefault();
        zavri();
      }
      return;
    }
    if (e.key === "Escape") {
      e.preventDefault();
      e.stopPropagation();
      zavri();
      return;
    }
    if (["ArrowDown", "ArrowUp", "Home", "End", "Enter", " "].includes(e.key)) {
      e.preventDefault();
      if (e.key === "ArrowDown") setAktivni((i) => (i + 1) % modely.length);
      else if (e.key === "ArrowUp") setAktivni((i) => (i + modely.length - 1) % modely.length);
      else if (e.key === "Home") setAktivni(0);
      else if (e.key === "End") setAktivni(modely.length - 1);
      else zvol(aktivni);
    } else if (e.key.length === 1 && !e.ctrlKey && !e.metaKey && !e.altKey) {
      e.preventDefault();
      const cas = e.timeStamp;
      const text = (cas - hledani.current.cas < 700 ? hledani.current.text : "") + e.key.toLocaleLowerCase();
      hledani.current = { text, cas };
      const index = modely.findIndex((m) => m.title.toLocaleLowerCase().startsWith(text));
      if (index >= 0) setAktivni(index);
    }
  };

  return (
    <div ref={obal} className="grid min-w-0 gap-1.5" onBlur={(e) => {
      if (!e.currentTarget.contains(e.relatedTarget as Node | null)) setOtevreno(false);
    }}>
      <button
        ref={tlacitko}
        type="button"
        aria-label={`${popisek}: ${model?.title ?? t("Vybrat model")}`}
        aria-haspopup="listbox"
        aria-expanded={otevreno}
        aria-controls={otevreno ? id : undefined}
        aria-describedby={model?.popis ? `${id}-popis` : undefined}
        disabled={disabled || !modely.length}
        onClick={() => otevreno ? zavri() : otevri()}
        onKeyDown={(e) => {
          if (e.key === "ArrowDown" || e.key === "ArrowUp") {
            e.preventDefault();
            otevri(e.key === "ArrowUp" && !model);
          }
        }}
        className="flex min-h-11 w-full items-center justify-between gap-3 rounded-vyber border border-obrys-silny bg-plocha2 px-3.5 py-3 text-left text-hi transition-colors hover:border-primarni focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primarni disabled:opacity-50"
      >
        <span className="grid min-w-0 gap-1">
          <span className="text-sm font-semibold">{model?.title ?? (modely.length ? t("Vybrat model") : t("Nabídka modelů není dostupná."))}</span>
          {model?.popis ? <span id={`${id}-popis`} className="text-xs leading-relaxed text-mid">{model.popis}</span> : null}
        </span>
        <ChevronDown size={18} aria-hidden className={`shrink-0 text-low transition-transform ${otevreno ? "rotate-180" : ""}`} />
      </button>
      {otevreno && !disabled && modely.length ? (
        <div id={id} role="listbox" tabIndex={-1} aria-label={popisek} onKeyDown={klavesa} className="flex max-h-80 flex-col gap-1 overflow-y-auto overscroll-contain rounded-vyber border border-obrys-silny bg-plocha1 p-1">
          {modely.map((m, i) => (
            <button
              key={m.id}
              ref={(el) => { volby.current[i] = el; }}
              type="button"
              role="option"
              aria-selected={m.id === zvoleny}
              tabIndex={-1}
              onFocus={() => setAktivni(i)}
              onClick={() => zvol(i)}
              className={`flex min-h-11 shrink-0 scroll-mt-20 scroll-mb-24 items-start gap-2 rounded-polozka px-3 py-2.5 text-left focus-visible:outline-2 focus-visible:outline-primarni ${m.id === zvoleny ? "bg-primarni/10 text-hi" : "text-mid hover:bg-plocha3"}`}
            >
              <span className="grid min-w-0 flex-1 gap-1">
                <span className="text-sm font-semibold">{m.title}</span>
                {m.popis ? <span className="text-xs leading-relaxed text-low">{m.popis}</span> : null}
              </span>
              {m.id === zvoleny ? <Check size={16} aria-hidden className="mt-0.5 shrink-0 text-primarni" /> : null}
            </button>
          ))}
        </div>
      ) : null}
    </div>
  );
}
