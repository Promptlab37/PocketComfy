import { useEffect, useRef } from "react";
import { Link } from "react-router";
import { karta as kartaPodleId, type IdKarty } from "../karty/karty";
import { usePosledniKarty, useSkryteKarty, viditelneSkupiny, viditelneVeSkupine } from "../karty/skryte";
import { t } from "../i18n";

export function NavigaceKaret({ otevrena }: { otevrena: IdKarty }) {
  const skryte = useSkryteKarty();
  const posledni = usePosledniKarty();
  const skupina = kartaPodleId(otevrena).skupina;
  const karty = skupina ? viditelneVeSkupine(skupina, skryte, otevrena) : [];
  const pas = useRef<HTMLDivElement>(null);

  useEffect(() => {
    pas.current?.querySelector<HTMLElement>(`[data-karta="${otevrena}"]`)?.scrollIntoView({ block: "nearest", inline: "center" });
  }, [otevrena]);

  return (
    <div className="grid gap-1.5">
      <nav
        aria-label={t("Skupiny karet")}
        className="flex gap-1 overflow-x-auto rounded-tlacitko border border-obrys bg-plocha1 p-1 [scrollbar-width:none]"
      >
        {viditelneSkupiny(skryte, otevrena).map((s) => {
          const aktivni = s.id === skupina;
          const nabidka = viditelneVeSkupine(s.id, skryte);
          const cil = (posledni[s.id] && nabidka.includes(posledni[s.id]) ? posledni[s.id] : nabidka[0]) ?? s.karty[0];
          return (
            <Link
              key={s.id}
              to={kartaPodleId(cil).cesta}
              aria-current={aktivni ? "true" : undefined}
              className={
                "flex flex-1 shrink-0 items-center justify-center whitespace-nowrap rounded-polozka px-2.5 py-2.5 text-[13px] transition-colors sm:px-4 sm:text-sm " +
                (aktivni ? "vypln-cta font-bold" : "font-semibold text-mid hover:bg-plocha3/60 hover:text-hi")
              }
            >
              {t(s.title)}
            </Link>
          );
        })}
      </nav>
      {karty.length > 1 ? (
        <div
          ref={pas}
          role="navigation"
          aria-label={t("Karty")}
          style={{ gridTemplateColumns: `repeat(${karty.length <= 6 ? karty.length : Math.ceil(karty.length / 2)}, minmax(0, 1fr))` }}
          className="flex gap-1 overflow-x-auto rounded-tlacitko border border-obrys bg-plocha1 p-1 pr-10 [mask-image:linear-gradient(to_right,black_calc(100%-2.5rem),transparent)] [scrollbar-width:none] md:grid md:overflow-visible md:pr-1 md:[mask-image:none]"
        >
          {karty.map((id) => {
            const k = kartaPodleId(id);
            const aktivni = id === otevrena;
            return (
              <Link
                key={id}
                to={k.cesta}
                title={t(k.title)}
                data-karta={id}
                aria-current={aktivni ? "page" : undefined}
                className={
                  "shrink-0 whitespace-nowrap rounded-polozka px-3 py-2.5 text-sm transition-colors md:truncate md:text-center " +
                  (aktivni ? "vypln-cta font-bold" : "font-semibold text-mid hover:bg-plocha3/60 hover:text-hi")
                }
              >
                {t(k.short)}
              </Link>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}
