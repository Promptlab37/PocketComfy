import { createContext, useContext, type CSSProperties, type ReactNode } from "react";
import { AlertTriangle, CircleAlert } from "lucide-react";

export function Karta({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`karta p-5 sm:p-6 ${className}`}>{children}</section>;
}

export function Popisek({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`nadpis-sekce ${className}`}>{children}</div>;
}

const VSekci = createContext(false);

export function UvnitrSekce({ children }: { children: ReactNode }) {
  return <VSekci.Provider value={true}>{children}</VSekci.Provider>;
}

export function PopisekPole({ children, drobny }: { children: ReactNode; drobny?: boolean }) {
  const vSekci = useContext(VSekci);
  return <span className={drobny || vSekci ? "text-[13px] leading-snug text-mid" : "nadpis-sekce"}>{children}</span>;
}

export function Napoveda({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <p className={`text-xs leading-relaxed text-low ${className}`}>{children}</p>;
}

export function Pilulka({
  aktivni,
  onClick,
  children,
  title,
}: {
  aktivni: boolean;
  onClick: () => void;
  children: ReactNode;
  title?: string;
}) {
  return (
    <button
      type="button"
      title={title}
      aria-pressed={aktivni}
      onClick={onClick}
      className={
        "dotyk inline-flex h-9 items-center justify-center whitespace-nowrap rounded-full border px-3.5 text-[13px] font-semibold transition-colors " +
        (aktivni ? "pilulka-vybrana" : "bg-transparent text-mid border-obrys hover:border-obrys-silny hover:bg-plocha3/50 hover:text-hi")
      }
    >
      {children}
    </button>
  );
}

export function Posuvnik({
  hodnota,
  min,
  max,
  krok,
  onChange,
  popisek,
  format,
  nazevProCtecku,
  hodnotaProCtecku,
}: {
  hodnota: number;
  min: number;
  max: number;
  krok: number;
  onChange: (v: number) => void;
  popisek: string;
  format?: (v: number) => string;
  nazevProCtecku?: string;
  hodnotaProCtecku?: string;
}) {
  const podil = max > min ? ((hodnota - min) / (max - min)) * 100 : 0;
  return (
    <label className="block">
      <div className="mb-1.5 flex items-baseline justify-between gap-3">
        <span className="text-sm text-mid">{popisek}</span>
        <span className="text-sm font-semibold tabular-nums text-hi">{format ? format(hodnota) : hodnota}</span>
      </div>
      <input
        type="range"
        className="posuvnik"
        style={{ "--podil": `${podil}%` } as CSSProperties}
        min={min}
        max={max}
        step={krok}
        value={hodnota}
        aria-label={nazevProCtecku}
        aria-valuetext={hodnotaProCtecku}
        onChange={(e) => onChange(Number(e.target.value))}
      />
    </label>
  );
}

export function Prepinac({ zapnuto, onChange, popisek }: { zapnuto: boolean; onChange: (v: boolean) => void; popisek: string }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={zapnuto}
      onClick={() => onChange(!zapnuto)}
      className="dotyk group/prepinac flex w-full items-center justify-between gap-4 rounded-lg py-1 text-left"
    >
      <span className="text-sm text-hi">{popisek}</span>
      <span
        className={
          "relative inline-block h-6 w-11 shrink-0 rounded-full border transition-colors duration-200 " +
          (zapnuto ? "bg-primarni border-primarni" : "bg-plocha2 border-obrys-silny group-hover/prepinac:border-low")
        }
      >
        <span
          className={
            "absolute left-0 top-0.5 h-[18px] w-[18px] rounded-full transition-transform duration-200 ease-out " +
            (zapnuto ? "translate-x-[21px] bg-na-akcentu" : "translate-x-[3px] bg-low")
          }
        />
      </span>
    </button>
  );
}

export function Tlacitko({
  children,
  onClick,
  druh = "hlavni",
  disabled,
  className = "",
  type = "button",
  mala = false,
  title,
}: {
  children: ReactNode;
  onClick?: () => void;
  druh?: "hlavni" | "vedlejsi" | "varovne";
  disabled?: boolean;
  className?: string;
  type?: "button" | "submit";
  mala?: boolean;
  title?: string;
}) {
  const vzhled =
    druh === "hlavni"
      ? "vypln-cta"
      : druh === "varovne"
        ? "bg-transparent text-varovani border border-varovani/60 hover:bg-varovani/10 disabled:opacity-50"
        : "bg-transparent text-hi border border-obrys-silny hover:border-primarni/60 hover:bg-plocha3/50 disabled:opacity-50";
  return (
    <button
      type={type}
      onClick={onClick}
      disabled={disabled}
      title={title}
      className={`dotyk inline-flex items-center justify-center whitespace-nowrap font-bold transition-colors disabled:cursor-not-allowed ${
        mala ? "h-8 gap-1.5 rounded-full px-3.5 text-xs" : "h-11 gap-2 rounded-tlacitko px-5 text-sm"
      } ${vzhled} ${className}`}
    >
      {children}
    </button>
  );
}

export function Chyba({ text }: { text: string | null | undefined }) {
  if (!text) return null;
  return (
    <div className="flex items-start gap-2.5 rounded-vyber border border-chyba/40 bg-chyba/10 px-4 py-3 text-sm leading-relaxed text-hi">
      <CircleAlert size={16} className="mt-0.5 shrink-0 text-chyba" aria-hidden />
      <span className="min-w-0 whitespace-pre-wrap">{text}</span>
    </div>
  );
}

export function Varovani({ text }: { text: string | null | undefined }) {
  if (!text) return null;
  return (
    <div className="pruh-varovani flex items-start gap-2.5 px-4 py-3 text-sm leading-relaxed text-hi">
      <AlertTriangle size={16} className="mt-0.5 shrink-0 text-varovani" aria-hidden />
      <span className="min-w-0 whitespace-pre-wrap">{text}</span>
    </div>
  );
}
