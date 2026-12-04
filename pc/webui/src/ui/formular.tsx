import { useRef, type ReactNode } from "react";
import { ChevronRight } from "lucide-react";
import type { PomerStran } from "../api/jadro";
import { Popisek } from "./prvky";
import { ChybaUlohy } from "./ChybaUlohy";
import { useDuvodComfy } from "./dostupnost";
import { t } from "../i18n";

export interface CastiFormulare {
  pole: ReactNode;
  nastaveni: ReactNode;
  souhrn: string;
  doNastaveni?: boolean;
}

export function Sekce({ nazev, vpravo, children }: { nazev: string; vpravo?: ReactNode; children: ReactNode }) {
  return (
    <div className="grid gap-3">
      <div className="flex items-baseline justify-between gap-3">
        <Popisek>{nazev}</Popisek>
        {vpravo}
      </div>
      {children}
    </div>
  );
}

export function Pokrocile({ souhrn, children }: { souhrn: string; children: ReactNode }) {
  return (
    <details className="group/pokrocile">
      <summary className="flex cursor-pointer list-none items-start gap-2 rounded-lg py-1 [&::-webkit-details-marker]:hidden">
        <ChevronRight size={16} className="mt-0.5 shrink-0 text-low transition-transform group-open/pokrocile:rotate-90" />
        <span className="min-w-0">
          <span className="block text-[13px] font-semibold text-mid group-hover/pokrocile:text-hi">{t("Pokročilé")}</span>
          <span className="block text-xs leading-relaxed text-low group-open/pokrocile:hidden">{souhrn}</span>
        </span>
      </summary>
      <div className="mt-4 grid gap-5 pl-6">
        <p className="text-xs text-low">{t("Technické volby. Výchozí hodnoty fungují — měň je, jen když víš proč.")}</p>
        {children}
      </div>
    </details>
  );
}

export function VyberModelu<T extends { id: string; title: string; popis?: string }>({
  modely,
  zvoleny,
  onChange,
}: {
  modely: T[];
  zvoleny?: string;
  onChange: (id: string) => void;
}) {
  return (
    <div className="grid overflow-hidden rounded-xl border border-obrys" role="radiogroup" aria-label="Model">
      {modely.map((m) => {
        const aktivni = m.id === zvoleny;
        return (
          <button
            key={m.id}
            type="button"
            role="radio"
            aria-checked={aktivni}
            onClick={() => onChange(m.id)}
            className={
              "grid gap-1 border-t border-obrys px-3.5 py-2.5 text-left transition-colors first:border-t-0 " +
              (aktivni ? "bg-primarni/10" : "hover:bg-plocha3/60")
            }
          >
            <span className="flex items-center gap-2.5">
              <span
                className={`grid h-4 w-4 shrink-0 place-items-center rounded-full border-[1.5px] ${aktivni ? "border-primarni" : "border-low"}`}
                aria-hidden
              >
                {aktivni ? <span className="h-2 w-2 rounded-full bg-primarni" /> : null}
              </span>
              <span className={`text-sm font-semibold ${aktivni ? "text-hi" : "text-mid"}`}>{m.title}</span>
            </span>
            {                                                                                 }
            {m.popis ? <span className={`pl-[26px] text-xs leading-relaxed ${aktivni ? "text-mid" : "text-low"}`}>{m.popis}</span> : null}
          </button>
        );
      })}
    </div>
  );
}

export function VyberPomeru({ pomery, zvoleny, onChange }: { pomery: PomerStran[]; zvoleny?: string; onChange: (id: string) => void }) {
  return (
    <div className="grid grid-cols-4 gap-1.5" role="radiogroup" aria-label={t("Poměr stran")}>
      {pomery.map((p) => {
        const aktivni = p.id === zvoleny;
        const delsi = Math.max(p.sirka, p.vyska);
        return (
          <button
            key={p.id}
            type="button"
            role="radio"
            aria-checked={aktivni}
            title={`${p.sirka} × ${p.vyska}`}
            onClick={() => onChange(p.id)}
            className={
              "flex h-16 flex-col items-center justify-center gap-1.5 rounded-xl border text-xs font-semibold tabular-nums transition-colors " +
              (aktivni ? "border-primarni/70 bg-primarni/10 text-hi" : "border-obrys text-mid hover:border-mid/50 hover:text-hi")
            }
          >
            {                                                                              }
            <span className="grid h-[22px] w-[22px] place-items-center" aria-hidden>
              <span
                className={`block rounded-[3px] border-[1.5px] ${aktivni ? "border-primarni bg-primarni/20" : "border-current"}`}
                style={{ width: Math.round((22 * p.sirka) / delsi), height: Math.round((22 * p.vyska) / delsi) }}
              />
            </span>
            {p.id}
          </button>
        );
      })}
    </div>
  );
}

export function PoleZadani({
  hodnota,
  onChange,
  onOdeslat,
  placeholder,
  prilohy,
  popisek,
  ikona,
  duvod: duvodKarty,
  chyba,
  odesila,
  pod,
  volitelne,
  tichyDuvod,
}: {
  hodnota: string;
  onChange: (v: string) => void;
  onOdeslat: () => void;
  placeholder: string;
  prilohy?: ReactNode;
  popisek: string;
  ikona: ReactNode;
  duvod: string | null;
  chyba: string | null;
  odesila: boolean;
  pod?: ReactNode;
  volitelne?: boolean;
  tichyDuvod?: boolean;
}) {
  const prazdne = !volitelne && !hodnota.trim();
  const comfy = useDuvodComfy();
  const duvod = comfy ?? duvodKarty ?? (prazdne ? t("Nejdřív napiš, co chceš vytvořit.") : null);
  const pole = useRef<HTMLTextAreaElement>(null);
  const vypnuto = odesila || !!duvod;
  return (
    <div className="grid gap-2.5">
      <div className="rounded-2xl border border-obrys bg-plocha1 shadow-[0_1px_0_color-mix(in_srgb,var(--barva-text-hi)_3%,transparent)_inset] transition-[border-color,box-shadow] focus-within:border-primarni focus-within:shadow-[0_0_0_3px_color-mix(in_srgb,var(--barva-primarni)_28%,transparent)]">
        <textarea
          ref={pole}
          value={hodnota}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={ctrlEnter(onOdeslat)}
          rows={4}
          placeholder={placeholder}
          aria-label={t("Zadání")}
          className="bez-obrysu block max-h-[50vh] min-h-[7.5rem] w-full resize-none bg-transparent px-5 pb-2 pt-4 text-[17px] leading-relaxed text-hi outline-none [field-sizing:content] placeholder:text-low"
        />
        <div className="flex flex-wrap items-end gap-3 px-3 pb-3 pl-5">
          <div className="min-w-0 flex-1">{prilohy}</div>
          <span className="hidden pb-3 text-xs text-low sm:block">Ctrl + Enter</span>
          <button
            type="button"
            onClick={onOdeslat}
            disabled={vypnuto}
            title={duvod ?? "Ctrl + Enter"}
            className="inline-flex h-11 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-5 text-[15px] font-bold transition-[filter] disabled:cursor-not-allowed disabled:bg-none disabled:bg-obrys disabled:text-low"
          >
            {ikona}
            {odesila ? t("Odesílá se…") : popisek}
          </button>
        </div>
      </div>
      <ChybaUlohy text={chyba} />
      {                                                                            }
      {duvod && !comfy && !tichyDuvod ? <div className="px-1 text-xs text-low">{duvod}</div> : null}
      {pod}
    </div>
  );
}

export function ctrlEnter(odesli: () => void) {
  return (e: React.KeyboardEvent) => {
    if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
      e.preventDefault();
      odesli();
    }
  };
}
