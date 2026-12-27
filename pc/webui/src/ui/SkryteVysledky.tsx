import { Eye, EyeOff } from "lucide-react";
import { schovejVysledky, ukazVysledky, useSkryto } from "../stav/soukromi";
import { t } from "../i18n";
import { Tlacitko } from "./prvky";

export function OkoVysledku() {
  const skryto = useSkryto();
  const popis = skryto ? t("Ukázat výsledky") : t("Schovat výsledky");
  return (
    <button
      type="button"
      title={popis}
      aria-label={popis}
      aria-pressed={skryto}
      onClick={skryto ? ukazVysledky : schovejVysledky}
      className={
        "grid h-8 w-8 shrink-0 place-items-center rounded-full border transition-colors hover:text-hi " +
        (skryto ? "border-primarni/50 text-akcent" : "border-obrys text-mid")
      }
    >
      {skryto ? <EyeOff size={16} aria-hidden /> : <Eye size={16} aria-hidden />}
    </button>
  );
}

export function SkrytaPlocha() {
  return (
    <div className="prazdny-stav flex flex-col items-center gap-4 px-5 py-12 text-center sm:py-16">
      <span className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-primarni/10 text-primarni" aria-hidden>
        <EyeOff size={24} />
      </span>
      <div className="text-[15px] font-semibold text-hi">{t("Výsledky jsou schované")}</div>
      <Tlacitko mala druh="vedlejsi" onClick={ukazVysledky}>
        {t("Ukázat")}
      </Tlacitko>
    </div>
  );
}
