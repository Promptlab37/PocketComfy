import { useEffect, useRef } from "react";
import { Link } from "react-router";
import { karta as kartaPodleId, nastrojKarty, SKUPINY, type IdKarty } from "../karty/karty";
import { usePosledniKarty, useSkryteKarty, viditelneSkupiny, viditelneVeSkupine, viditelneVolby } from "../karty/skryte";
import { prenesZadani } from "../stav/prenosZadani";
import { t } from "../i18n";
import { AudioLines, Box, Image, MessageSquare, Video, type LucideIcon } from "lucide-react";

const IKONY_SKUPIN: Record<string, LucideIcon> = {
  VIDEO: Video,
  OBRAZEK: Image,
  ZVUK: AudioLines,
  TRID: Box,
  CHAT: MessageSquare,
};

export function NavigaceKaret({ otevrena }: { otevrena: IdKarty }) {
  const skryte = useSkryteKarty();
  const posledni = usePosledniKarty();
  const skupina = kartaPodleId(otevrena).skupina;
  const nastroj = nastrojKarty(otevrena);
  const karty = (SKUPINY.find((s) => s.id === skupina)?.nastroje ?? []).filter((n) => viditelneVolby(n, skryte, otevrena).length);
  const pas = useRef<HTMLDivElement>(null);

  useEffect(() => {
    pas.current?.querySelector<HTMLElement>(`[data-karta="${nastroj.id}"]`)?.scrollIntoView({ block: "nearest", inline: "center" });
  }, [nastroj.id]);

  return (
    <div className="grid gap-2.5">
      {                                                                                                         }
      <nav
        aria-label={t("Skupiny karet")}
        className="flex w-full max-w-full gap-0.5 overflow-x-auto rounded-full border border-obrys bg-plocha1 p-1 [scrollbar-width:none] md:w-fit"
      >
        {viditelneSkupiny(skryte, otevrena).map((s) => {
          const aktivni = s.id === skupina;
          const nabidka = viditelneVeSkupine(s.id, skryte);
          const cil = (posledni[s.id] && nabidka.includes(posledni[s.id]) ? posledni[s.id] : nabidka[0]) ?? s.karty[0];
          const Ikona = IKONY_SKUPIN[s.id];
          return (
            <Link
              key={s.id}
              to={kartaPodleId(cil).cesta}
              aria-current={aktivni ? "true" : undefined}
              className={
                "flex h-10 flex-1 shrink-0 items-center justify-center gap-2 whitespace-nowrap rounded-full px-2.5 text-[13px] transition-colors md:h-9 md:flex-none md:px-4 " +
                (aktivni ? "vypln-cta font-bold" : "font-semibold text-mid hover:bg-plocha3/70 hover:text-hi")
              }
            >
              {                                                                                 }
              {Ikona ? <Ikona size={15} className="hidden shrink-0 md:block" aria-hidden /> : null}
              {t(s.title)}
            </Link>
          );
        })}
      </nav>
      {                                                                                                    }
      {karty.length > 1 ? (
        <div
          ref={pas}
          role="navigation"
          aria-label={t("Karty")}
          className="-mx-4 flex gap-1.5 overflow-x-auto px-4 pr-12 [mask-image:linear-gradient(to_right,black_calc(100%-3rem),transparent)] [scrollbar-width:none] sm:-mx-6 sm:px-6 md:mx-0 md:flex-wrap md:overflow-visible md:px-0 md:[mask-image:none]"
        >
          {karty.map((n) => {
            const aktivni = n.id === nastroj.id;
            const volby = viditelneVolby(n, skryte, otevrena);
            const minule = posledni[`karta:${n.id}`];
            const cil = aktivni ? otevrena : minule && volby.includes(minule) ? minule : volby[0];
            return (
              <Link
                key={n.id}
                to={kartaPodleId(cil).cesta}
                data-karta={n.id}
                aria-current={aktivni ? "page" : undefined}
                className={
                  "flex h-10 shrink-0 items-center whitespace-nowrap rounded-full border px-3.5 text-[13px] font-semibold transition-colors md:h-[34px] " +
                  (aktivni
                    ? "border-primarni/70 bg-primarni/15 text-hi"
                    : "border-transparent bg-plocha1 text-mid hover:border-obrys-silny hover:bg-plocha3/70 hover:text-hi")
                }
              >
                {t(n.title)}
              </Link>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}

export function VolbyKarty({ otevrena }: { otevrena: IdKarty }) {
  const skryte = useSkryteKarty();
  const nastroj = nastrojKarty(otevrena);
  const volby = viditelneVolby(nastroj, skryte, otevrena);
  if (volby.length < 2) return null;
  return (
    <nav aria-label={t("Volby karty")} className="flex w-fit max-w-full flex-wrap gap-1 rounded-2xl border border-obrys bg-plocha1 p-1">
      {volby.map((id) => {
        const aktivni = id === otevrena;
        return (
          <Link
            key={id}
            to={kartaPodleId(id).cesta}
            onClick={() => prenesZadani(otevrena, id)}
            aria-current={aktivni ? "page" : undefined}
            className={
              "flex h-10 items-center whitespace-nowrap rounded-xl px-3.5 text-[13px] font-semibold transition-colors md:h-8 " +
              (aktivni ? "bg-plocha3 text-hi" : "text-mid hover:text-hi")
            }
          >
            {t(nastroj.volby[nastroj.karty.indexOf(id)])}
          </Link>
        );
      })}
    </nav>
  );
}
