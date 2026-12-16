import type { ReactNode } from "react";

export type Ton = "ok" | "pozor" | "chyba" | "neutralni" | "nacita";

const TECKA: Record<Ton, string> = {
  ok: "bg-ok",
  pozor: "bg-varovani",
  chyba: "bg-chyba",
  neutralni: "bg-low",
  nacita: "bg-low pulz",
};

const TEXT: Record<Ton, string> = {
  ok: "text-mid",
  pozor: "text-varovani",
  chyba: "text-chyba",
  neutralni: "text-mid",
  nacita: "text-low",
};

export function StavRadek({
  ton,
  children,
  className = "",
  jednoRadek = false,
}: {
  ton: Ton;
  children: ReactNode;
  className?: string;
  jednoRadek?: boolean;
}) {
  return (
    <span className={`flex min-w-0 items-start gap-2 text-sm leading-normal ${TEXT[ton]} ${className}`}>
      <span className={`mt-[0.46em] inline-block h-2 w-2 shrink-0 rounded-full ${TECKA[ton]}`} aria-hidden />
      <span className={`min-w-0 ${jednoRadek ? "truncate" : ""}`}>{children}</span>
    </span>
  );
}

export function Sekce({
  nadpis,
  popis,
  doplnek,
  id,
  children,
}: {
  nadpis: ReactNode;
  popis?: ReactNode;
  doplnek?: ReactNode;
  id?: string;
  children?: ReactNode;
}) {
  return (
    <section id={id} className="karta grid min-w-0 scroll-mt-24 grid-cols-1 gap-4 p-5 sm:p-6" aria-labelledby={id ? `${id}-nadpis` : undefined}>
      <div className="flex flex-wrap items-start gap-x-4 gap-y-1">
        <div className="min-w-0 flex-1 basis-[min(15rem,100%)]">
          <h2 id={id ? `${id}-nadpis` : undefined} className="text-base font-semibold text-hi">
            {nadpis}
          </h2>
          {popis ? <p className="mt-1 text-sm leading-relaxed text-mid">{popis}</p> : null}
        </div>
        {doplnek ? <div className="flex min-w-0 flex-wrap items-center gap-x-3 gap-y-1">{doplnek}</div> : null}
      </div>
      {children}
    </section>
  );
}
