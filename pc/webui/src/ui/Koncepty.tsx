import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Globe, History, Smartphone } from "lucide-react";
import { KARTY, karta as kartaPodleId, NAHRADNI, type IdKarty } from "../karty/karty";
import { ADAPTER_PODLE_KARTY } from "../stav/konceptyKaret";
import { naposledy, ZDROJ_WEB } from "../stav/koncepty";
import { chciPokracovat, idZarizeni, nactiSeznam, useNabidka } from "../stav/konceptySync";
import { Tlacitko } from "./prvky";
import { textCasu } from "./CiziUlohy";
import { useTed } from "./KartaUlohy";
import { t } from "../i18n";

const naMobilu = (zdroj: string) => zdroj !== ZDROJ_WEB;

export function PruhKonceptu({ karta }: { karta: IdKarty }) {
  const n = useNabidka(karta);
  if (!n) return null;
  const kdy = textCasu(n.k.zmeneno) ?? "";
  const Ikona = naMobilu(n.k.zdroj) ? Smartphone : Globe;
  return (
    <div role="status" data-pruh="koncept" className="pruh-varovani flex max-w-[1100px] flex-wrap items-center gap-x-4 gap-y-2.5 px-4 py-3 text-sm leading-relaxed text-hi">
      <Ikona size={16} className="shrink-0 text-akcent" aria-hidden />
      <span className="min-w-0 flex-1 basis-64">
        {naMobilu(n.k.zdroj)
          ? t("Pokračovat v tom, co jsi dělal na mobilu ({kdy})?", { kdy })
          : t("Pokračovat v tom, co jsi dělal v jiném prohlížeči ({kdy})?", { kdy })}
        {n.k.popis ? <span className="mt-0.5 block truncate text-mid">„{n.k.popis}“</span> : null}
      </span>
      <span className="inline-flex flex-wrap items-center gap-3">
        <Tlacitko mala onClick={n.pokracovat}>
          {t("Pokračovat")}
        </Tlacitko>
        <Tlacitko mala druh="vedlejsi" onClick={n.zahodit}>
          {t("Zahodit")}
        </Tlacitko>
      </span>
    </div>
  );
}

export function NaposledyRozpracovane({ otevrena }: { otevrena: IdKarty }) {
  const seznam = useQuery({ queryKey: ["koncepty"], queryFn: nactiSeznam, refetchInterval: 30_000, staleTime: 10_000, retry: false });
  const umi = KARTY.filter((k) => !NAHRADNI[k.id] && ADAPTER_PODLE_KARTY[k.id]).map((k) => k.id as string);
  const ted = useTed(true);
  const polozky = naposledy(seznam.data ?? [], idZarizeni(), umi, ted).filter((s) => s.karta !== otevrena);
  if (!polozky.length) return null;
  return (
    <section aria-label={t("Naposledy rozpracované")} className="grid max-w-[1100px] gap-2">
      <h2 className="flex items-center gap-1.5 text-[13px] font-semibold text-mid">
        <History size={14} aria-hidden />
        {t("Naposledy rozpracované")}
      </h2>
      <div className="flex flex-wrap gap-2">
        {polozky.map((s) => {
          const k = kartaPodleId(s.karta as IdKarty);
          const Ikona = naMobilu(s.zdroj) ? Smartphone : Globe;
          return (
            <Link
              key={s.karta}
              to={k.cesta}
              onClick={() => chciPokracovat(s.karta)}
              title={naMobilu(s.zdroj) ? t("Rozpracováno na mobilu") : t("Rozpracováno v jiném prohlížeči")}
              className="flex min-w-0 max-w-[340px] items-center gap-2.5 rounded-xl border border-obrys bg-plocha1 px-3 py-2 text-left hover:border-primarni/60"
            >
              <Ikona size={14} className="shrink-0 text-akcent" aria-hidden />
              <span className="min-w-0">
                <span className="block text-[13px] font-semibold text-hi">
                  {t(k.title)} <span className="font-normal text-low">· {textCasu(s.zmeneno, ted)}</span>
                </span>
                {s.popis ? <span className="block truncate text-xs text-mid">{s.popis}</span> : null}
              </span>
            </Link>
          );
        })}
      </div>
    </section>
  );
}
