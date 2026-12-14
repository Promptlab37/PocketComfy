import { useEffect, useId, useRef, useState, type RefObject } from "react";
import { Star, Trash2, Undo2 } from "lucide-react";
import { lzeUlozitOblibene, smazOblibene, synchronizujOblibena, ulozOblibene, useOblibena, vratOblibene } from "../stav/oblibena";
import { MAX_NAZEV, MAX_OBLIBENYCH, navrhNazvu, vlozDoTextu, type Oblibene } from "../stav/oblibenaSync";
import { Tlacitko } from "./prvky";
import { t } from "../i18n";

export function OblibenaZadani({ hodnota, onChange, pole }: { hodnota: string; onChange: (v: string) => void; pole: RefObject<HTMLTextAreaElement | null> }) {
  const seznam = useOblibena();
  const [otevreno, setOtevreno] = useState(false);
  const [nazev, setNazev] = useState<string | null>(null);
  const [smazane, setSmazane] = useState<{ polozka: Oblibene; misto: number } | null>(null);
  const obal = useRef<HTMLDivElement>(null);
  const tlacitko = useRef<HTMLButtonElement>(null);
  const id = useId();
  const prazdne = !hodnota.trim();

  const zavri = (fokus = true) => {
    setOtevreno(false);
    if (fokus) tlacitko.current?.focus({ preventScroll: true });
  };

  useEffect(() => {
    if (!otevreno) return;
    const ven = (e: PointerEvent) => {
      if (!obal.current?.contains(e.target as Node)) setOtevreno(false);
    };
    document.addEventListener("pointerdown", ven);
    return () => document.removeEventListener("pointerdown", ven);
  }, [otevreno]);

  const otevri = () => {
    setNazev(null);
    setSmazane(null);
    setOtevreno(true);
    void synchronizujOblibena();
  };
  const uloz = () => {
    if (nazev === null || !ulozOblibene(nazev, hodnota)) return;
    setNazev(null);
    setSmazane(null);
  };
  const vloz = (o: Oblibene) => {
    const el = pole.current;
    const v = vlozDoTextu(hodnota, o.text, el?.selectionStart ?? hodnota.length, el?.selectionEnd ?? hodnota.length);
    onChange(v.text);
    zavri(false);
    requestAnimationFrame(() => {
      pole.current?.focus();
      pole.current?.setSelectionRange(v.kurzor, v.kurzor);
    });
  };

  return (
    <div
      ref={obal}
      className="absolute right-2.5 top-2.5 z-20"
      onKeyDown={(e) => {
        if (e.key !== "Escape" || !otevreno) return;
        e.stopPropagation();
        zavri();
      }}
      onBlur={(e) => {
        if (e.relatedTarget && !e.currentTarget.contains(e.relatedTarget as Node)) zavri(false);
      }}
    >
      <button
        ref={tlacitko}
        type="button"
        title={t("Oblíbená zadání")}
        aria-label={t("Oblíbená zadání")}
        aria-expanded={otevreno}
        aria-controls={otevreno ? id : undefined}
        onClick={() => (otevreno ? zavri() : otevri())}
        className={"ml-auto grid h-9 w-9 place-items-center rounded-full transition-colors hover:bg-plocha3 hover:text-hi " + (otevreno ? "bg-plocha3 text-hi" : "text-low")}
      >
        <Star size={18} aria-hidden />
      </button>
      {otevreno ? (
        <div id={id} role="group" aria-label={t("Oblíbená zadání")} className="mt-1.5 grid w-[min(22rem,calc(100vw-3.5rem))] gap-2 rounded-vyber border border-obrys-silny bg-plocha1 p-2.5 shadow-xl">
          {nazev === null ? (
            <Tlacitko
              mala
              druh="vedlejsi"
              disabled={prazdne || !lzeUlozitOblibene()}
              title={prazdne ? t("Nejdřív napiš, co chceš vytvořit.") : undefined}
              onClick={() => setNazev(navrhNazvu(hodnota))}
              className="justify-self-start"
            >
              <Star size={14} aria-hidden /> {t("Uložit jako oblíbené")}
            </Tlacitko>
          ) : (
            <form
              className="grid gap-2"
              onSubmit={(e) => {
                e.preventDefault();
                uloz();
              }}
            >
              <label className="grid gap-1.5">
                <span className="text-[13px] leading-snug text-mid">{t("Název")}</span>
                <input
                  autoFocus
                  value={nazev}
                  maxLength={MAX_NAZEV}
                  onChange={(e) => setNazev(e.target.value)}
                  className="h-10 w-full rounded-polozka border border-obrys-silny bg-pozadi/60 px-3 text-sm text-hi outline-none transition-colors hover:border-low focus:border-primarni"
                />
              </label>
              <div className="flex flex-wrap gap-2">
                <Tlacitko mala type="submit">
                  {t("Uložit")}
                </Tlacitko>
                <Tlacitko mala druh="vedlejsi" onClick={() => setNazev(null)}>
                  {t("Zrušit")}
                </Tlacitko>
              </div>
            </form>
          )}
          {lzeUlozitOblibene() ? null : <p className="text-xs leading-relaxed text-varovani">{t("Oblíbených zadání může být nejvýš {max}. Nejdřív nějaké smaž.", { max: MAX_OBLIBENYCH })}</p>}
          <div className="grid gap-1 border-t border-obrys pt-2">
            <span className="px-1 text-[13px] leading-snug text-mid">{t("Vložit oblíbené")}</span>
            {seznam.length ? (
              <ul className="grid max-h-64 gap-0.5 overflow-y-auto overscroll-contain">
                {seznam.map((o) => (
                  <li key={o.id} className="flex items-start gap-1">
                    <button type="button" onClick={() => vloz(o)} className="grid min-w-0 flex-1 gap-0.5 rounded-polozka px-2.5 py-2 text-left transition-colors hover:bg-plocha3/60">
                      <span className="truncate text-sm font-semibold text-hi">{o.nazev || navrhNazvu(o.text)}</span>
                      <span className="line-clamp-2 text-xs leading-relaxed text-low">{o.text}</span>
                    </button>
                    <button
                      type="button"
                      title={t("Smazat")}
                      aria-label={`${t("Smazat")}: ${o.nazev || navrhNazvu(o.text)}`}
                      onClick={() => setSmazane(smazOblibene(o.id))}
                      className="mt-1 grid h-8 w-8 shrink-0 place-items-center rounded-full text-low transition-colors hover:bg-plocha3 hover:text-varovani"
                    >
                      <Trash2 size={15} aria-hidden />
                    </button>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="px-1 py-1.5 text-sm text-low">{t("Zatím nic uloženého.")}</p>
            )}
          </div>
          {smazane ? (
            <div role="status" className="flex items-center justify-between gap-3 border-t border-obrys px-1 pt-2 text-[13px] text-mid">
              <span>{t("Smazáno")}</span>
              <Tlacitko
                mala
                druh="vedlejsi"
                onClick={() => {
                  vratOblibene(smazane.polozka, smazane.misto);
                  setSmazane(null);
                }}
              >
                <Undo2 size={14} aria-hidden /> {t("Vrátit")}
              </Tlacitko>
            </div>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}
