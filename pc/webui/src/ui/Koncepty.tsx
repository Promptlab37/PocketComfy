import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Globe, History, Smartphone, Sparkles } from "lucide-react";
import { KARTY, karta as kartaPodleId, NAHRADNI, type IdKarty } from "../karty/karty";
import { ADAPTER_PODLE_KARTY } from "../stav/konceptyKaret";
import { naposledy, ZDROJ_ASISTENT, ZDROJ_WEB } from "../stav/koncepty";
import { chciPokracovat, idZarizeni, nactiSeznam, useNabidka } from "../stav/konceptySync";
import { Tlacitko } from "./prvky";
import { textCasu } from "./CiziUlohy";
import { useTed } from "./KartaUlohy";
import { t } from "../i18n";

const odAsistenta = (zdroj: string) => zdroj === ZDROJ_ASISTENT;
const naMobilu = (zdroj: string) => zdroj !== ZDROJ_WEB && !odAsistenta(zdroj);
function IkonaZdroje({ zdroj, size }: { zdroj: string; size: number }) {
  if (odAsistenta(zdroj)) return <Sparkles size={size} className="shrink-0 text-akcent" aria-hidden />;
  if (naMobilu(zdroj)) return <Smartphone size={size} className="shrink-0 text-akcent" aria-hidden />;
  return <Globe size={size} className="shrink-0 text-akcent" aria-hidden />;
}

export function PruhKonceptu({ karta }: { karta: IdKarty }) {
  const n = useNabidka(karta);
  if (!n) return null;
  const kdy = textCasu(n.k.zmeneno) ?? "";
  return (
    <div role="status" data-pruh="koncept" className="pruh-varovani flex max-w-[1100px] flex-wrap items-center gap-x-4 gap-y-2.5 px-4 py-3 text-sm leading-relaxed text-hi">
      <IkonaZdroje zdroj={n.k.zdroj} size={16} />
      <span className="min-w-0 flex-1 basis-64">
        {odAsistenta(n.k.zdroj)
          ? t("Pokračovat v zadání, které připravil Asistent ({kdy})?", { kdy })
          : naMobilu(n.k.zdroj)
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
          return (
            <Link
              key={s.karta}
              to={k.cesta}
              onClick={() => chciPokracovat(s.karta)}
              title={odAsistenta(s.zdroj) ? t("Připravil Asistent") : naMobilu(s.zdroj) ? t("Rozpracováno na mobilu") : t("Rozpracováno v jiném prohlížeči")}
              className="flex min-w-0 max-w-[340px] items-center gap-2.5 rounded-xl border border-obrys bg-plocha1 px-3 py-2 text-left hover:border-primarni/60"
            >
              <IkonaZdroje zdroj={s.zdroj} size={14} />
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
