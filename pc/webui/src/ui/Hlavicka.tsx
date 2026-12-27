import { useEffect, useRef, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, NavLink, useLocation, useNavigate } from "react-router";
import { Boxes, LayoutGrid, Loader2, Settings, Smartphone, Sparkles, Wand2 } from "lucide-react";
import { nactiStavServeru, type StavServeru } from "../api/server";
import { cestaUlohy, pocetBezicich, useUlohy } from "../stav/ulohy";
import { SpustitComfy } from "./Sluzby";
import { RadekCiziUlohy } from "./CiziUlohy";
import { OkoVysledku, SkrytaPlocha } from "./SkryteVysledky";
import { useSkryto } from "../stav/soukromi";
import { JAZYKY, nastavJazyk, t, tk, tn, useJazyk } from "../i18n";
import { karta, kartaPodleCesty } from "../karty/karty";
import { kartaKOtevreni, usePosledniKarty, useSkryteKarty } from "../karty/skryte";

const STRANKY = [
  { cesta: "/tvorit", nazev: tk("Tvořit"), ikona: Sparkles },
  { cesta: "/asistent", nazev: tk("Asistent"), ikona: Wand2 },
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
      className="hidden shrink-0 rounded-full sm:inline-flex border border-obrys px-2 py-1 text-xs font-semibold text-low transition-colors hover:text-hi"
    >
      {druhy.zkratka}
    </button>
  );
}

function CiziVHlavicce() {
  const { ciziUlohy, cizi } = useUlohy();
  const skryto = useSkryto();
  const [otevreno, setOtevreno] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const navigace = useNavigate();
  useEffect(() => {
    if (!otevreno) return;
    const mimo = (e: PointerEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOtevreno(false);
    };
    const esc = (e: KeyboardEvent) => {
      if (e.key === "Escape") setOtevreno(false);
    };
    document.addEventListener("pointerdown", mimo);
    document.addEventListener("keydown", esc);
    return () => {
      document.removeEventListener("pointerdown", mimo);
      document.removeEventListener("keydown", esc);
    };
  }, [otevreno]);
  const aktivni = ciziUlohy.filter((u) => u.faze === "bezi" || u.faze === "ceka").length;
  const veFronte = Math.max(aktivni, cizi.celkem);
  if (!ciziUlohy.length && !veFronte) return null;
  const titulek = veFronte
    ? tn(veFronte, "{n} úloha z jiného zařízení ve frontě", "{n} úlohy z jiných zařízení ve frontě", "{n} úloh z jiných zařízení ve frontě")
    : t("Nedávno z jiných zařízení");
  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        onClick={() => setOtevreno((o) => !o)}
        aria-expanded={otevreno}
        aria-haspopup="true"
        title={titulek}
        aria-label={titulek}
        className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border px-2.5 py-1 text-xs font-semibold ${
          veFronte ? "border-primarni/50 text-hi" : "border-obrys text-mid hover:text-hi"
        }`}
      >
        {cizi.bezi ? <Loader2 size={13} className="animate-spin text-primarni" /> : <Smartphone size={13} />}
        <span className="tabular-nums">{veFronte || ciziUlohy.length}</span>
        <span className="hidden lg:inline">{veFronte ? t("z jiných zařízení") : t("nedávno odjinud")}</span>
      </button>
      {otevreno ? (
        <div
          role="dialog"
          aria-label={t("Z mobilu a jiných zařízení")}
          className="fixed inset-x-3 top-[calc(var(--vyska-hlavicky,56px)+6px)] z-40 max-h-[70vh] overflow-y-auto rounded-2xl border border-obrys bg-plocha1 p-2 shadow-xl sm:absolute sm:inset-x-auto sm:right-0 sm:top-full sm:mt-2 sm:w-[22rem]"
        >
          <div className="px-2 pb-1 pt-1 text-[13px] font-semibold text-hi">{t("Z mobilu a jiných zařízení")}</div>
          {skryto ? (
            <SkrytaPlocha />
          ) : ciziUlohy.length ? (
            <ul className="grid">
              {ciziUlohy.map((u) => (
                <RadekCiziUlohy
                  key={u.promptId}
                  uloha={u}
                  onOtevri={() => {
                    setOtevreno(false);
                    navigace("/galerie#cizi");
                  }}
                />
              ))}
            </ul>
          ) : (
            <p className="px-2 py-2 text-xs text-mid">{t("Ve frontě jsou úlohy jiného programu — podrobnosti neposlal.")}</p>
          )}
          <button
            type="button"
            onClick={() => {
              setOtevreno(false);
              navigace("/galerie#cizi");
            }}
            className="mt-1 w-full rounded-xl px-2 py-2 text-left text-xs font-semibold text-akcent hover:bg-plocha2"
          >
            {t("Otevřít v Galerii →")}
          </button>
        </div>
      ) : null}
    </div>
  );
}

export function Hlavicka() {
  const status = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const ulohy = useUlohy();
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
        ? t("Počítač připraven")
        : (casti.find((c) => !c.ok)?.text ?? t("Počítač připraven"));
  const titulek = status.data
    ? [...casti.map((c) => c.text), t("server {server}, příprava úloh {jadro}", { server: status.data.verze_serveru, jadro: status.data.verze })].join("\n")
    : text;

  return (
    <>
      <header ref={ref} className="sticky top-0 z-20 border-b border-obrys bg-pozadi/90 backdrop-blur">
        <div className="flex h-14 w-full items-stretch gap-x-6 px-4 sm:px-6 lg:px-8 2xl:px-12">
          {                                                                                    }
          <div className="flex flex-col justify-center leading-none">
            <span className="font-nadpis text-[18px] font-semibold text-hi">PocketComfy</span>
            <span className="mt-1 font-kod text-[10px] tracking-[0.06em] text-low">by PromptLab</span>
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
                    ? "text-hi after:absolute after:inset-x-3 after:top-auto after:-bottom-px after:h-0.5 after:rounded-full after:bg-primarni"
                    : "text-mid hover:text-hi")
                }
              >
                <s.ikona size={16} className="opacity-80" />
                {t(s.nazev)}
              </NavLink>
            ))}
          </nav>
          <div className="ml-auto flex min-w-0 items-center gap-2 sm:gap-3">
            <CiziVHlavicce />
            <OkoVysledku />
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
            {
                                                                   }
            <Link
              to="/nastaveni/pocitac"
              className="inline-flex min-w-0 items-center gap-2 rounded-full border border-obrys px-3 py-1 text-xs font-semibold text-mid hover:text-hi"
              title={[titulek, t("Podrobnosti v Nastavení")].join("\n")}
            >
              <span className={`inline-block h-2 w-2 shrink-0 rounded-full ${barva}`} aria-hidden />
              <span className="max-w-[7.5rem] truncate sm:max-w-none">{text}</span>
            </Link>
          </div>
        </div>
      </header>

      <nav
        className="fixed inset-x-0 bottom-0 z-30 grid grid-cols-5 border-t border-obrys bg-plocha1/95 pb-[env(safe-area-inset-bottom)] backdrop-blur md:hidden"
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
  const podproces = (id: string, nazev: string, zije: boolean, startuje = false): CastStavu => {
    const p = s.sluzby[id];
    if (zije) return { id, nazev, ok: true, ceka: false, text: t("{nazev}: běží", { nazev }) };
    if (p?.bezi || startuje) return { id, nazev, ok: false, ceka: true, text: t("{nazev}: startuje…", { nazev }) };
    if (p && !p.chteno) return { id, nazev, ok: false, ceka: true, text: t("{nazev}: vypnuté", { nazev }) };
    return {
      id,
      nazev,
      ok: false,
      ceka: false,
      text: p?.posledni_chyba ? t("{nazev}: nedostupné ({chyba})", { nazev, chyba: p.posledni_chyba }) : t("{nazev}: nedostupné", { nazev }),
    };
  };
  const casti = [podproces("comfyui", "ComfyUI", s.comfyZije, !!s.comfyStartuje), podproces("core", t("Příprava úloh"), s.jadroZije)];
  if (s.higgs.nakonfigurovano) {
    casti.push(
      s.higgs.zije
        ? { id: "higgs", nazev: t("Hlasy"), ok: true, ceka: false, text: t("Hlasy: připravené") }
        : { id: "higgs", nazev: t("Hlasy"), ok: true, ceka: true, text: t("Hlasy: spustí se při potřebě") },
    );
  }
  return casti;
}
