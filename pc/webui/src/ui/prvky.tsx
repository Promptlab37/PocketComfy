import type { CSSProperties, ReactNode } from "react";

export function Karta({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <section className={`karta p-5 ${className}`}>{children}</section>;
}

export function Popisek({ children, className = "" }: { children: ReactNode; className?: string }) {
  return <div className={`nadpis-sekce ${className}`}>{children}</div>;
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
        "rounded-full px-4 py-1.5 text-sm font-semibold transition-colors border " +
        (aktivni ? "pilulka-vybrana" : "bg-transparent text-mid border-obrys hover:border-primarni/60 hover:text-hi")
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
}: {
  hodnota: number;
  min: number;
  max: number;
  krok: number;
  onChange: (v: number) => void;
  popisek: string;
  format?: (v: number) => string;
}) {
  const podil = max > min ? ((hodnota - min) / (max - min)) * 100 : 0;
  return (
    <label className="block">
      <div className="flex items-baseline justify-between mb-1">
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
      className="flex w-full items-center justify-between gap-4 py-1 text-left"
    >
      <span className="text-sm text-hi">{popisek}</span>
      <span
        className={
          "relative inline-block h-6 w-11 shrink-0 rounded-full border transition-colors " +
          (zapnuto ? "bg-primarni border-primarni" : "bg-plocha2 border-obrys")
        }
      >
        <span
          className={
            "absolute top-0.5 h-5 w-5 rounded-full transition-transform " +
            (zapnuto ? "translate-x-[22px] bg-na-akcentu" : "translate-x-0.5 bg-low")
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
      ? "vypln-cta disabled:bg-none disabled:bg-obrys disabled:text-low"
      : druh === "varovne"
        ? "bg-transparent text-varovani border border-varovani/60 hover:bg-varovani/10"
        : "bg-transparent text-hi border border-obrys hover:border-primarni/60";
  return (
    <button
      type={type}
      onClick={onClick}
      disabled={disabled}
      title={title}
      className={`inline-flex items-center justify-center font-bold transition-colors disabled:opacity-40 disabled:cursor-not-allowed ${
        mala ? "gap-1.5 rounded-full px-3 py-1.5 text-xs" : "gap-2 rounded-tlacitko px-5 py-2.5 text-sm"
      } ${vzhled} ${className}`}
    >
      {children}
    </button>
  );
}

export function Chyba({ text }: { text: string | null | undefined }) {
  if (!text) return null;
  return (
    <div className="rounded-xl border border-chyba/40 bg-chyba/10 px-4 py-3 text-sm text-hi whitespace-pre-wrap">{text}</div>
  );
}

export function Varovani({ text }: { text: string | null | undefined }) {
  if (!text) return null;
  return (
    <div className="rounded-xl border border-varovani/40 bg-varovani/10 px-4 py-3 text-sm text-hi whitespace-pre-wrap">
      {text}
    </div>
  );
}
