import { useId, useRef, type ReactNode } from "react";
import { ChevronRight, Info } from "lucide-react";
import type { PomerStran } from "../api/jadro";
import { Napoveda, Popisek, UvnitrSekce } from "./prvky";
import { ChybaUlohy } from "./ChybaUlohy";
import { useDuvodComfy } from "./dostupnost";
import { t } from "../i18n";

export interface CastiFormulare {
  pole: ReactNode;
  nastaveni: ReactNode;
  souhrn: string;
  doNastaveni?: boolean;
  nad?: ReactNode;
}

export function Sekce({ nazev, vpravo, children }: { nazev: string; vpravo?: ReactNode; children: ReactNode }) {
  return (
    <div className="grid gap-2.5">
      <div className="flex min-h-5 items-baseline justify-between gap-3">
        <Popisek>{nazev}</Popisek>
        {vpravo ? <div className="min-w-0 text-right">{vpravo}</div> : null}
      </div>
      <UvnitrSekce>{children}</UvnitrSekce>
    </div>
  );
}

export function Pokrocile({ souhrn, children }: { souhrn: string; children: ReactNode }) {
  return (
    <details className="group/pokrocile border-t border-linka pt-4">
      <summary className="dotyk flex cursor-pointer list-none items-start gap-2 rounded-lg py-1 [&::-webkit-details-marker]:hidden">
        <ChevronRight size={16} className="mt-0.5 shrink-0 text-low transition-transform duration-200 group-open/pokrocile:rotate-90 group-hover/pokrocile:text-hi" />
        <span className="min-w-0">
          <span className="nadpis-sekce block">{t("Pokročilé")}</span>
          <span className="mt-0.5 block text-xs leading-relaxed text-low group-open/pokrocile:hidden">{souhrn}</span>
        </span>
      </summary>
      <div className="vynor mt-4 grid gap-6">
        <Napoveda>{t("Technické volby. Výchozí hodnoty fungují — měň je, jen když víš proč.")}</Napoveda>
        <UvnitrSekce>{children}</UvnitrSekce>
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
    <div className="grid overflow-hidden rounded-vyber border border-obrys bg-plocha2/50" role="radiogroup" aria-label="Model">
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
              "relative grid gap-0.5 border-t border-linka px-3.5 py-2.5 text-left transition-colors first:border-t-0 " +
              (aktivni ? "bg-primarni/10 shadow-[inset_2px_0_0_var(--barva-primarni)]" : "hover:bg-plocha3/60")
            }
          >
            <span className="flex items-center gap-2.5">
              <span
                className={`grid h-4 w-4 shrink-0 place-items-center rounded-full border-[1.5px] transition-colors ${aktivni ? "border-primarni" : "border-low"}`}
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
              "flex h-16 flex-col items-center justify-center gap-1.5 rounded-polozka border text-xs font-semibold tabular-nums transition-colors " +
              (aktivni ? "pilulka-vybrana" : "border-obrys text-mid hover:border-obrys-silny hover:bg-plocha3/50 hover:text-hi")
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
  const idDuvodu = useId();
  const vypnuto = odesila || !!duvod;
  const duvodUTlacitka = duvod && !comfy && !tichyDuvod ? duvod : null;
  return (
    <div className="grid gap-3">
      <div className="pole-zadani">
        <textarea
          ref={pole}
          value={hodnota}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={ctrlEnter(onOdeslat)}
          rows={4}
          placeholder={placeholder}
          aria-label={t("Zadání")}
          aria-describedby={duvodUTlacitka ? idDuvodu : undefined}
          className="bez-obrysu block max-h-[50vh] min-h-[8.5rem] w-full resize-none bg-transparent px-5 pb-3 pt-5 text-[17px] leading-[1.6] text-hi outline-none [field-sizing:content] placeholder:text-low sm:min-h-[9.5rem] sm:px-6 sm:text-[18px]"
        />
        <div className="flex flex-wrap items-end gap-x-4 gap-y-3 px-3 pb-3 sm:pl-6">
          {prilohy ? <div className="min-w-0 flex-1 basis-48">{prilohy}</div> : null}
          {                                                                                                  }
          <div className="ml-auto flex max-w-full flex-wrap items-center justify-end gap-x-4 gap-y-2">
            {duvodUTlacitka ? (
              <span id={idDuvodu} className="flex min-w-0 items-center gap-1.5 text-[13px] leading-snug text-mid">
                <Info size={14} className="shrink-0 text-low" aria-hidden />
                <span className="min-w-0">{duvodUTlacitka}</span>
              </span>
            ) : vypnuto ? null : (
              <kbd className="klavesa hidden sm:block">Ctrl + Enter</kbd>
            )}
            <button
              type="button"
              onClick={onOdeslat}
              disabled={vypnuto}
              title={duvod ?? "Ctrl + Enter"}
              className="cta-zvednute inline-flex h-12 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-6 text-[15px] font-bold transition-[filter,transform,box-shadow]"
            >
              {ikona}
              {odesila ? t("Odesílá se…") : popisek}
            </button>
          </div>
        </div>
      </div>
      <ChybaUlohy text={chyba} />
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
