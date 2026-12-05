import { useEffect, useRef } from "react";
import { Link } from "react-router";
import { karta as kartaPodleId, type IdKarty } from "../karty/karty";
import { usePosledniKarty, useSkryteKarty, viditelneSkupiny, viditelneVeSkupine } from "../karty/skryte";
import { t } from "../i18n";
import { AudioLines, Box, FolderKanban, Image, MessageSquare, Video, type LucideIcon } from "lucide-react";

const IKONY_SKUPIN: Record<string, LucideIcon> = {
  PROJEKT: FolderKanban,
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
  const karty = skupina ? viditelneVeSkupine(skupina, skryte, otevrena) : [];
  const pas = useRef<HTMLDivElement>(null);

  useEffect(() => {
    pas.current?.querySelector<HTMLElement>(`[data-karta="${otevrena}"]`)?.scrollIntoView({ block: "nearest", inline: "center" });
  }, [otevrena]);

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
                  "flex h-10 shrink-0 items-center whitespace-nowrap rounded-full border px-3.5 text-[13px] font-semibold transition-colors md:h-[34px] " +
                  (aktivni
                    ? "border-primarni/70 bg-primarni/15 text-hi"
                    : "border-transparent bg-plocha1 text-mid hover:border-obrys-silny hover:bg-plocha3/70 hover:text-hi")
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
