import { useState } from "react";
import { Download, ExternalLink } from "lucide-react";
import type { LicenceBehu } from "../api/beh";
import { souhlasit } from "../api/modely";
import { zrusMojiUlohu, type Uloha } from "../stav/ulohy";
import { Tlacitko } from "./prvky";
import { t } from "../i18n";
import { nazevLicence } from "../i18n/karty";

export function LicenceModelu({ uloha, licence }: { uloha: Uloha; licence: LicenceBehu[] }) {
  const [prace, setPrace] = useState(false);
  const [chyba, setChyba] = useState<string | null>(null);

  const akce = async (fn: () => Promise<unknown>) => {
    setPrace(true);
    setChyba(null);
    try {
      await fn();
    } catch (e) {
      setChyba((e as Error).message);
      setPrace(false);
    }
  };

  return (
    <div role="dialog" aria-label={t("Licence modelu")} className="grid gap-2.5 border-b border-varovani/40 bg-varovani/5 px-3.5 py-3 text-sm">
      <div className="font-semibold text-hi">{t("Licence modelu")}</div>
      <p className="text-[13px] leading-relaxed text-mid">
        {t("Karta potřebuje model s licencí, se kterou je potřeba souhlasit. Bez souhlasu se model nestáhne.")}
      </p>
      <ul className="grid gap-1.5">
        {licence.map((l) => (
          <li key={l.id} className="grid gap-0.5">
            <span className="font-semibold text-hi">{nazevLicence(l.id, l.nazev)}</span>
            {l.mimo_uzemi?.length ? (
              <span className="text-xs text-varovani">{t("neplatí v: {uzemi}", { uzemi: l.mimo_uzemi.join(", ") })}</span>
            ) : null}
            {l.odkaz ? (
              <a href={l.odkaz} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs font-semibold text-akcent hover:text-hi">
                <ExternalLink size={12} /> {t("Text licence")}
              </a>
            ) : null}
          </li>
        ))}
      </ul>
      <div className="flex flex-wrap gap-2">
        <Tlacitko mala disabled={prace} onClick={() => void akce(async () => { for (const l of licence) await souhlasit(l.id); })}>
          <Download size={14} /> {t("Souhlasím a stáhnout")}
        </Tlacitko>
        <Tlacitko mala druh="vedlejsi" disabled={prace} onClick={() => void akce(() => zrusMojiUlohu(uloha.promptId))}>
          {t("Zrušit")}
        </Tlacitko>
      </div>
      {chyba ? (
        <p role="alert" className="text-xs text-chyba">
          {chyba}
        </p>
      ) : null}
    </div>
  );
}
