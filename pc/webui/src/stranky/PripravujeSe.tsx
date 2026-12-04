import { Construction, Sparkles } from "lucide-react";
import type { Karta } from "../karty/karty";
import type { VlastnostiFormulare } from "../karty/registr";
import { Sekce } from "../ui/formular";
import { t } from "../i18n";

export function FormularPripravujeSe({ karta, ramec, podPolem }: VlastnostiFormulare & { karta: Karta }) {
  const pole = (
    <div className="grid gap-2.5">
      <div className="rounded-karta border border-obrys bg-plocha1 px-5 pb-3 pt-5">
        <div className="flex items-start gap-3">
          <Construction size={22} className="mt-0.5 shrink-0 text-varovani" aria-hidden />
          <div className="min-w-0">
            <h1 className="font-nadpis text-lg font-semibold text-hi">{t(karta.title)}</h1>
            <p className="mt-1 text-[15px] leading-relaxed text-mid">{t(karta.detail)}</p>
            <p className="mt-3 text-sm leading-relaxed text-low">
              {t("Tahle karta se do prohlížeče teprve připravuje. V mobilní appce PocketComfy už funguje.")}
            </p>
          </div>
        </div>
        <div className="mt-4 flex justify-end">
          <button
            type="button"
            disabled
            className="inline-flex h-11 cursor-not-allowed items-center gap-2 whitespace-nowrap rounded-tlacitko bg-obrys px-5 text-[15px] font-bold text-low"
          >
            <Sparkles size={18} aria-hidden />
            {t("Vygenerovat")}
          </button>
        </div>
      </div>
      {podPolem}
    </div>
  );
  const nastaveni = (
    <Sekce nazev={t("Nastavení")}>
      <p className="text-sm leading-relaxed text-low">{t("Volby karty budou tady, stejné jako v appce.")}</p>
    </Sekce>
  );
  return <>{ramec({ pole, nastaveni, souhrn: t("Připravuje se") })}</>;
}
