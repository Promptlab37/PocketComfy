import { useEffect, useRef } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, NavLink, useLocation, useNavigate } from "react-router";
import { Boxes, LayoutGrid, Loader2, Settings, Sparkles } from "lucide-react";
import { nactiStavServeru, type StavServeru } from "../api/server";
import { cestaUlohy, pocetBezicich, useUlohy } from "../stav/ulohy";
import { useHlidacProjektu } from "../stav/projekty";
import { SpustitComfy } from "./Sluzby";
import { JAZYKY, nastavJazyk, t, tk, useJazyk } from "../i18n";
import { karta, kartaPodleCesty } from "../karty/karty";
import { kartaKOtevreni, usePosledniKarty, useSkryteKarty } from "../karty/skryte";

const STRANKY = [
  { cesta: "/tvorit", nazev: tk("Tvořit"), ikona: Sparkles },
  { cesta: "/galerie", nazev: tk("Galerie"), ikona: LayoutGrid },
  { cesta: "/sprava-modelu", nazev: tk("Modely"), ikona: Boxes },
  { cesta: "/nastaveni", nazev: tk("Nastavení"), ikona: Settings },
];

function PrepinacJazyka() {
  const jazyk = useJazyk();
  const druhy = JAZYKY.find((j) => j.id !== jazyk) ?? JAZYKY[0];
  return (
    <button
      type="button"
      lang={druhy.id}
      title={druhy.nazev}
      aria-label={`${t("Jazyk")}: ${druhy.nazev}`}
      onClick={() => nastavJazyk(druhy.id)}
      className="hidden rounded-full border border-obrys px-2 py-1 text-xs font-semibold text-low transition-colors hover:text-hi lg:inline-flex"
    >
      {druhy.zkratka}
    </button>
  );
}

export function Hlavicka() {
  const status = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const ulohy = useUlohy();
  useHlidacProjektu(ulohy);
  const bezi = pocetBezicich(ulohy);
  const navigace = useNavigate();
  const cesta = useLocation().pathname;
  const naKarte = kartaPodleCesty(cesta) !== null;
  const tvorit = karta(kartaKOtevreni(useSkryteKarty(), usePosledniKarty())).cesta;
  const kam = (stranka: string) => (stranka === "/tvorit" ? tvorit : stranka);
  const aktivni = (stranka: string, isActive: boolean) => (stranka === "/tvorit" ? naKarte : isActive);
  const ref = useRef<HTMLElement>(null);

  useEffect(() => {
    const h = ref.current;
    if (!h) return;
    const zapis = () => document.documentElement.style.setProperty("--vyska-hlavicky", `${h.offsetHeight}px`);
    zapis();
    const ro = new ResizeObserver(zapis);
    ro.observe(h);
    return () => ro.disconnect();
  }, []);

  const casti = status.data ? castiStavu(status.data) : [];
  const vse = casti.length > 0 && casti.every((c) => c.ok);
  const barva = status.isPending ? "bg-low" : status.isError ? "bg-varovani" : vse ? "bg-ok" : "bg-varovani";
  const text = status.isPending
    ? t("Připojuji…")
    : status.isError
      ? t("Server neodpovídá")
      : vse
        ? t("Připraveno")
        : (casti.find((c) => !c.ok)?.text ?? t("Připraveno"));
  const titulek = status.data
    ? [...casti.map((c) => c.text), t("server {server}, jádro {jadro}", { server: status.data.verze_serveru, jadro: status.data.verze })].join("\n")
    : text;

  return (
    <>
      <header ref={ref} className="sticky top-0 z-20 border-b border-obrys bg-pozadi/90 backdrop-blur">
        <div className="flex h-14 w-full items-stretch gap-x-6 px-4 sm:px-6 lg:px-8 2xl:px-12">
          <div className="flex items-center leading-none">
            <span className="font-nadpis text-[18px] font-semibold text-hi">PocketComfy</span>
          </div>
          {                                                                                        }
          <nav className="hidden flex-1 items-stretch gap-1 md:flex" aria-label={t("Stránky")}>
            {STRANKY.map((s) => (
              <NavLink
                key={s.cesta}
                to={kam(s.cesta)}
                className={({ isActive }) =>
                  "relative flex items-center gap-2 whitespace-nowrap px-3 text-sm font-semibold transition-colors " +
                  (aktivni(s.cesta, isActive)
                    ? "text-hi after:absolute after:inset-x-3 after:-bottom-px after:h-0.5 after:rounded-full after:bg-primarni"
                    : "text-mid hover:text-hi")
                }
              >
                <s.ikona size={16} className="opacity-80" />
                {t(s.nazev)}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex items-center gap-3">
            {bezi ? (
              <button
                type="button"
                onClick={() => {
                  const u = ulohy.ulohy.find((x) => ["ceka", "bezi"].includes(ulohy.stav(x.promptId).faze));
                  navigace(u ? cestaUlohy(u) : tvorit);
                }}
                className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-primarni/50 px-3 py-1 text-xs font-semibold text-hi"
                title={t("Moje úlohy, které ještě běží nebo čekají")}
              >
                <Loader2 size={13} className="animate-spin text-primarni" />
                {t("{pocet} běží", { pocet: bezi })}
              </button>
            ) : null}
            {                                                                                     }
            {status.data?.sluzby.comfyui && !status.data.comfyZije ? null : <PrepinacJazyka />}
            {                                                                                                     }
            <SpustitComfy bublina />
            {                                                          }
            <Link
              to="/nastaveni"
              className="inline-flex items-center gap-2 rounded-full border border-obrys px-3 py-1 text-xs font-semibold text-mid hover:text-hi"
              title={titulek}
            >
              {                                                                             }
              {casti.length ? (
                <span className="hidden items-center gap-3 xl:inline-flex">
                  {casti.map((c) => (
                    <span key={c.id} className="inline-flex items-center gap-1.5">
                      <span className={`inline-block h-2 w-2 rounded-full ${c.ceka ? "bg-low" : c.ok ? "bg-ok" : "bg-varovani"}`} aria-hidden />
                      {c.nazev}
                    </span>
                  ))}
                </span>
              ) : null}
              <span className={casti.length ? "inline-flex items-center gap-2 xl:hidden" : "inline-flex items-center gap-2"}>
                <span className={`inline-block h-2 w-2 rounded-full ${barva}`} aria-hidden />
                <span className="hidden sm:inline">{text}</span>
              </span>
            </Link>
          </div>
        </div>
      </header>

      <nav
        className="fixed inset-x-0 bottom-0 z-30 grid grid-cols-4 border-t border-obrys bg-plocha1/95 pb-[env(safe-area-inset-bottom)] backdrop-blur md:hidden"
        aria-label={t("Stránky")}
      >
        {STRANKY.map((s) => (
          <NavLink
            key={s.cesta}
            to={kam(s.cesta)}
            className={({ isActive }) =>
              "flex min-w-0 flex-col items-center gap-0.5 px-0.5 py-2 text-xs font-semibold " + (aktivni(s.cesta, isActive) ? "text-hi [&>svg]:text-akcent" : "text-low")
            }
          >
            <s.ikona size={20} />
            <span className="max-w-full truncate">{t(s.nazev)}</span>
          </NavLink>
        ))}
      </nav>
    </>
  );
}

interface CastStavu {
  id: string;
  nazev: string;
  ok: boolean;
  ceka: boolean;
  text: string;
}

function castiStavu(s: StavServeru): CastStavu[] {
  const podproces = (id: string, nazev: string, zije: boolean): CastStavu => {
    const p = s.sluzby[id];
    if (zije) return { id, nazev, ok: true, ceka: false, text: t("{nazev}: běží", { nazev }) };
    if (p?.bezi) return { id, nazev, ok: false, ceka: true, text: t("{nazev}: startuje…", { nazev }) };
    if (p && !p.chteno) return { id, nazev, ok: false, ceka: true, text: t("{nazev}: vypnuté", { nazev }) };
    return {
      id,
      nazev,
      ok: false,
      ceka: false,
      text: p?.posledni_chyba ? t("{nazev}: nedostupné ({chyba})", { nazev, chyba: p.posledni_chyba }) : t("{nazev}: nedostupné", { nazev }),
    };
  };
  const casti = [podproces("comfyui", "ComfyUI", s.comfyZije), podproces("core", t("Jádro"), s.jadroZije)];
  if (s.higgs.nakonfigurovano) {
    casti.push(
      s.higgs.zije
        ? { id: "higgs", nazev: t("Hlasy"), ok: true, ceka: false, text: t("Hlasy (Higgs): připravené") }
        : { id: "higgs", nazev: t("Hlasy"), ok: true, ceka: true, text: t("Hlasy (Higgs): spustí se při potřebě") },
    );
  }
  return casti;
}
