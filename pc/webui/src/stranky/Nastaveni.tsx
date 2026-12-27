import { Fragment, useEffect, useRef, type ComponentType, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, Navigate, NavLink, useLocation, useParams } from "react-router";
import { ArrowRight, Boxes, ChevronLeft, ChevronRight, Info, Palette, PenLine, Server, Smartphone } from "lucide-react";
import { nactiNastaveni, nactiStavServeru } from "../api/server";
import { PripojeniAppky, Tokeny } from "../ui/nastaveniServeru";
import { nactiStatus } from "../api/jadro";
import { ChybaStahovace, chybiVybranym, gb, nactiModely } from "../api/modely";
import { Chyba, Pilulka } from "../ui/prvky";
import { OvladaniSluzeb } from "../ui/Sluzby";
import { KartyVAplikaci, SoukromiVysledku, VolbaVzhledu } from "../ui/nastaveniVzhledu";
import { NastaveniClauda, shrnutiPisare, useStavPisare } from "../ui/nastaveniClauda";
import { Sekce, StavRadek, type Ton } from "../ui/nastaveniRozvrzeni";
import { MOTIVY, useVzhled } from "../vzhled";
import { NASTROJE } from "../karty/karty";
import { useSkryteKarty, viditelneVolby } from "../karty/skryte";
import { JAZYKY, nastavJazyk, t, tk, tn, useJazyk } from "../i18n";

type IdOblasti = "psani" | "pripojeni" | "modely" | "pocitac" | "aplikace" | "o-aplikaci";

interface Oblast {
  id: IdOblasti;
  nazev: string;
  popis: string;
  ikona: ComponentType<{ size?: number; className?: string; "aria-hidden"?: boolean }>;
}

const OBLASTI: Oblast[] = [
  { id: "psani", nazev: tk("Psaní a AI"), popis: tk("Kdo píše storyboard a prompty, pokyny pro Clauda"), ikona: PenLine },
  { id: "pripojeni", nazev: tk("Připojení telefonu"), popis: tk("Adresa serveru pro appku PocketComfy"), ikona: Smartphone },
  { id: "modely", nazev: tk("Modely a tokeny"), popis: tk("Stažené modely, tokeny Hugging Face a Civitai"), ikona: Boxes },
  { id: "pocitac", nazev: tk("Počítač a služby"), popis: tk("ComfyUI, příprava úloh a hlasy na počítači"), ikona: Server },
  { id: "aplikace", nazev: tk("Vzhled a karty"), popis: tk("Vzhled, jazyk a karty v nabídce Tvořit"), ikona: Palette },
  { id: "o-aplikaci", nazev: tk("O aplikaci"), popis: tk("Verze, autor, licence a údaje pro vývojáře"), ikona: Info },
];

const KOTVY: Record<string, IdOblasti> = { tokeny: "modely", sluzby: "pocitac", "o-aplikaci": "o-aplikaci" };

let posledniOblast: { id: IdOblasti; kdy: number } | null = null;

function useStavyOblasti(): Record<IdOblasti, { ton: Ton; text: string }> {
  const jazyk = useJazyk();
  const vzhled = useVzhled();
  const skryte = useSkryteKarty();
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const server = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, refetchInterval: 10_000, retry: false });
  const nastaveni = useQuery({ queryKey: ["nastaveni-serveru"], queryFn: nactiNastaveni, staleTime: 60_000, retry: 1 });
  const pisar = useStavPisare();

  const pripojeni = ((): { ton: Ton; text: string } => {
    if (nastaveni.isError) return { ton: "chyba", text: t("Server neodpovídá") };
    const d = nastaveni.data;
    if (!d) return { ton: "nacita", text: t("Zjišťuji…") };
    const tailnet = d.adresy.find((a) => a.druh === "tailnet" && a.dosazitelna);
    if (tailnet) return { ton: "ok", text: t("Odkudkoli přes Tailscale") };
    if (d.adresy.some((a) => a.dosazitelna)) return { ton: "ok", text: t("Jen v domácí síti") };
    return { ton: "pozor", text: t("Telefon se zatím nepřipojí") };
  })();

  const pocitac = ((): { ton: Ton; text: string } => {
    const s = server.data;
    if (!s) {
      if (server.isError) return status.data ? { ton: "ok", text: t("Příprava úloh běží") } : { ton: "chyba", text: t("Server neodpovídá") };
      return { ton: "nacita", text: t("Zjišťuji…") };
    }
    if (!s.jadroZije) return { ton: "pozor", text: t("Příprava úloh neběží") };
    if (!s.comfyZije) return s.comfyStartuje ? { ton: "nacita", text: t("ComfyUI se spouští…") } : { ton: "pozor", text: t("ComfyUI neběží") };
    return { ton: "ok", text: t("Všechno běží") };
  })();

  const modelyStav = ((): { ton: Ton; text: string } => {
    if (modely.isError)
      return modely.error instanceof ChybaStahovace && modely.error.kod === 503
        ? { ton: "neutralni", text: t("Stahování modelů je na tomhle serveru vypnuté") }
        : { ton: "chyba", text: t("Server neodpovídá") };
    const chybi = modely.data ? chybiVybranym(modely.data) : null;
    if (!chybi) return { ton: "nacita", text: t("Zjišťuji…") };
    if (chybi.karet === 0) return { ton: "neutralni", text: t("Přehled stažených modelů a stahování nových") };
    if (chybi.soubory === 0) return { ton: "ok", text: t("Vybrané karty jsou na disku") };
    return {
      ton: "pozor",
      text: tn(chybi.soubory, "Chybí {n} soubor · {gb}", "Chybí {n} soubory · {gb}", "Chybí {n} souborů · {gb}", { gb: gb(chybi.gb * 1e9) }),
    };
  })();

  const motiv = MOTIVY.find((m) => m.id === vzhled) ?? MOTIVY[0];
  const zobrazeno = NASTROJE.filter((n) => viditelneVolby(n, skryte).length).length;
  const nazevJazyka = JAZYKY.find((j) => j.id === jazyk)?.nazev ?? jazyk;
  const verze = server.data?.verze_serveru ?? status.data?.verze;
  const pocetKaret = t("{n} z {celkem} karet", { n: zobrazeno, celkem: NASTROJE.length });

  return {
    psani: shrnutiPisare(pisar.data, pisar.error),
    pripojeni,
    modely: modelyStav,
    pocitac,
    aplikace: {
      ton: "neutralni",
      text: [t(motiv.nazev), nazevJazyka, pocetKaret].join(" · "),
    },
    "o-aplikaci": { ton: "neutralni", text: verze ? t("Verze {verze} · FSL-1.1-MIT", { verze }) : "FSL-1.1-MIT" },
  };
}

export function Nastaveni() {
  const { oblast } = useParams();
  const kotva = useLocation().hash.slice(1);
  if (!oblast) {
    const cil = KOTVY[kotva];
    if (cil) return <Navigate replace to={`/nastaveni/${cil}${kotva === cil ? "" : `#${kotva}`}`} />;
    return <Prehled />;
  }
  const o = OBLASTI.find((x) => x.id === oblast);
  if (!o) return <Navigate replace to="/nastaveni" />;
  return <Detail oblast={o} />;
}

function Prehled() {
  const stavy = useStavyOblasti();
  const karty = useRef<Partial<Record<IdOblasti, HTMLAnchorElement | null>>>({});
  useEffect(() => {
    if (posledniOblast && Date.now() - posledniOblast.kdy < 1500) karty.current[posledniOblast.id]?.focus({ preventScroll: false });
    posledniOblast = null;
  }, []);
  return (
    <div className="mx-auto grid max-w-[1120px] grid-cols-1 gap-6">
      <header className="grid gap-1">
        <h1 className="nadpis-stranky">{t("Nastavení")}</h1>
        <p className="text-sm text-mid">{t("Web, appka v telefonu a počítač se serverem na jednom místě.")}</p>
      </header>
      <ul className="grid auto-rows-fr grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-3" aria-label={t("Oblasti nastavení")}>
        {OBLASTI.map((o) => {
          const Ikona = o.ikona;
          const s = stavy[o.id];
          const pozor = s.ton === "pozor" || s.ton === "chyba";
          return (
            <li key={o.id} className="grid min-w-0">
              <Link
                ref={(el) => {
                  karty.current[o.id] = el;
                }}
                to={`/nastaveni/${o.id}`}
                className={
                  "karta group/oblast grid grid-cols-[minmax(0,1fr)_auto] min-[22rem]:grid-cols-[auto_minmax(0,1fr)_auto] content-start gap-x-4 gap-y-3 p-5 transition-colors hover:border-obrys-silny " +
                  (pozor ? "border-varovani/45" : "")
                }
              >
                <span className="hidden h-11 w-11 place-items-center rounded-xl border border-obrys-silny bg-plocha2 text-akcent min-[22rem]:grid">
                  <Ikona size={20} aria-hidden />
                </span>
                <span className="grid min-w-0 content-center gap-0.5">
                  <span className="text-base font-semibold text-hi">{t(o.nazev)}</span>
                  <span className="text-sm leading-snug text-low">{t(o.popis)}</span>
                </span>
                <ChevronRight size={18} className="mt-3 text-low transition-transform group-hover/oblast:translate-x-0.5 group-hover/oblast:text-hi" aria-hidden />
                <span className="col-span-full border-t border-linka pt-3">
                  <StavRadek ton={s.ton} jednoRadek>
                    {s.text}
                  </StavRadek>
                </span>
              </Link>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

function Detail({ oblast }: { oblast: Oblast }) {
  const stavy = useStavyOblasti();
  const nadpis = useRef<HTMLHeadingElement>(null);
  const { hash } = useLocation();
  useEffect(() => {
    const id = oblast.id;
    const uklid = () => {
      posledniOblast = { id, kdy: Date.now() };
    };
    if (hash) return uklid;
    window.scrollTo({ top: 0 });
    nadpis.current?.focus({ preventScroll: true });
    return uklid;
  }, [oblast.id, hash]);
  const Ikona = oblast.ikona;

  return (
    <div className="mx-auto grid max-w-[1120px] grid-cols-1 gap-5 lg:grid-cols-[240px_minmax(0,1fr)] lg:gap-10">
      {                                                                                   }
      <aside className="hidden lg:block">
        <nav aria-label={t("Oblasti nastavení")} className="sticky top-24 grid gap-1">
          <Link to="/nastaveni" className="dotyk mb-2 inline-flex items-center gap-1.5 rounded-lg px-3 py-2 text-sm font-semibold text-mid hover:text-hi">
            <ChevronLeft size={16} aria-hidden /> {t("Všechna nastavení")}
          </Link>
          {OBLASTI.map((o) => {
            const I = o.ikona;
            const s = stavy[o.id];
            return (
              <NavLink
                key={o.id}
                to={`/nastaveni/${o.id}`}
                className={({ isActive }) =>
                  "flex min-h-11 items-center gap-3 rounded-xl px-3 py-2 text-sm font-semibold transition-colors " +
                  (isActive ? "bg-plocha3 text-hi" : "text-mid hover:bg-plocha3/50 hover:text-hi")
                }
              >
                <I size={18} aria-hidden className="shrink-0" />
                <span className="min-w-0 flex-1 truncate">{t(o.nazev)}</span>
                {s.ton === "pozor" || s.ton === "chyba" ? (
                  <span className={`h-2 w-2 shrink-0 rounded-full ${s.ton === "chyba" ? "bg-chyba" : "bg-varovani"}`} title={s.text} aria-label={s.text} role="img" />
                ) : null}
              </NavLink>
            );
          })}
        </nav>
      </aside>

      <div className="grid min-w-0 grid-cols-1 content-start gap-5">
        {                                                                       }
        <Link to="/nastaveni" className="dotyk -ml-2 inline-flex min-h-11 w-fit items-center gap-1 rounded-lg px-2 text-sm font-semibold text-akcent hover:text-hi lg:hidden">
          <ChevronLeft size={18} aria-hidden /> {t("Nastavení")}
        </Link>
        <header className="flex items-start gap-4">
          <span className="hidden h-11 w-11 shrink-0 place-items-center rounded-xl border border-obrys-silny bg-plocha2 text-akcent sm:grid">
            <Ikona size={20} aria-hidden />
          </span>
          <div className="grid min-w-0 gap-1">
            <h1 ref={nadpis} tabIndex={-1} className="nadpis-stranky bez-obrysu">
              {t(oblast.nazev)}
            </h1>
            <StavRadek ton={stavy[oblast.id].ton}>{stavy[oblast.id].text}</StavRadek>
          </div>
        </header>
        <ObsahOblasti id={oblast.id} />
      </div>
    </div>
  );
}

function ObsahOblasti({ id }: { id: IdOblasti }): ReactNode {
  switch (id) {
    case "psani":
      return <NastaveniClauda />;
    case "pripojeni":
      return <PripojeniAppky />;
    case "modely":
      return (
        <>
          <SekceModely />
          <Tokeny />
        </>
      );
    case "pocitac":
      return <SekcePocitac />;
    case "aplikace":
      return (
        <>
          <VolbaVzhledu />
          <SoukromiVysledku />
          <SekceJazyk />
          <KartyVAplikaci />
        </>
      );
    case "o-aplikaci":
      return <SekceOAplikaci />;
  }
}

function SekceModely() {
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, refetchInterval: 10_000, retry: false });
  const chybi = modely.data ? chybiVybranym(modely.data) : null;
  return (
    <Sekce
      nadpis={t("Modely")}
      popis={t("Které modely jsou na disku, co chybí vybraným kartám a stahování nových.")}
      doplnek={
        <Link to="/sprava-modelu" className="dotyk group/odkaz inline-flex items-center gap-1 text-sm font-semibold text-akcent hover:text-hi">
          {t("Spravovat")}
          <ArrowRight size={14} className="transition-transform group-hover/odkaz:translate-x-0.5" aria-hidden />
        </Link>
      }
    >
      {modely.isError ? (
        <Chyba
          text={
            modely.error instanceof ChybaStahovace && modely.error.kod === 503
              ? t("Stahování modelů je na tomhle serveru vypnuté")
              : t("Server neodpovídá")
          }
        />
      ) : !chybi ? (
        <StavRadek ton="nacita">{t("Zjišťuji…")}</StavRadek>
      ) : chybi.karet > 0 && chybi.soubory > 0 ? (
        <StavRadek ton="pozor">
          {tn(chybi.soubory, "Chybí {n} soubor · {gb}", "Chybí {n} soubory · {gb}", "Chybí {n} souborů · {gb}", { gb: gb(chybi.gb * 1e9) })}
        </StavRadek>
      ) : (
        <StavRadek ton="ok">{t("Vybrané karty jsou na disku")}</StavRadek>
      )}
    </Sekce>
  );
}

function SekcePocitac() {
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const s = status.data;
  const server = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const spravuje = !!server.data && Object.keys(server.data.sluzby).length > 0;
  return (
    <Sekce
      id="sluzby"
      nadpis={t("Služby")}
      popis={t("Programy na počítači, které pro web generují. Když všechno běží, nic tu nastavovat nemusíš.")}
      doplnek={
        <span className="text-sm tabular-nums text-low">
          {server.data ? t("server {server} · příprava úloh {jadro}", { server: server.data.verze_serveru, jadro: server.data.verze }) : (s?.verze ?? "")}
        </span>
      }
    >
      {status.isError && server.isError ? <Chyba text={(server.error as Error).message} /> : null}
      {spravuje ? (
        <OvladaniSluzeb stav={server.data} />
      ) : (
        <dl className="grid grid-cols-1 gap-x-5 gap-y-1 text-sm min-[30rem]:grid-cols-[minmax(7rem,auto)_minmax(0,1fr)] min-[30rem]:gap-y-2.5">
          {[
            ["ComfyUI", server.data ? server.data.comfyZije : s?.comfyZije],
            [t("Příprava úloh"), server.data ? server.data.jadroZije : !status.isError && !!s],
          ].map(([nazev, zije]) => (
            <Fragment key={String(nazev)}>
              <dt className="text-low">{nazev}</dt>
              <dd>
                <StavRadek ton={zije === undefined ? "nacita" : zije ? "ok" : "pozor"}>
                  {zije === undefined ? "–" : zije ? t("běží") : t("nedostupné")}
                </StavRadek>
              </dd>
            </Fragment>
          ))}
          {server.data?.higgs.nakonfigurovano ? (
            <>
              <dt className="text-low">{t("Hlasy")}</dt>
              <dd>
                <StavRadek ton={server.data.higgs.zije ? "ok" : "neutralni"}>
                  {server.data.higgs.zije ? t("Hlasy připravené") : t("Hlasy se spustí, až budou potřeba")}
                </StavRadek>
              </dd>
            </>
          ) : null}
        </dl>
      )}
    </Sekce>
  );
}

function SekceJazyk() {
  const jazyk = useJazyk();
  return (
    <Sekce nadpis={t("Jazyk")} popis={t("Jazyk webu. Appka v telefonu má vlastní volbu.")}>
      <div className="flex flex-wrap gap-1.5" role="group" aria-label={t("Jazyk")}>
        {JAZYKY.map((j) => (
          <Pilulka key={j.id} aktivni={jazyk === j.id} onClick={() => nastavJazyk(j.id)}>
            {j.nazev}
          </Pilulka>
        ))}
      </div>
    </Sekce>
  );
}

function SekceOAplikaci() {
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const s = status.data;
  const server = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  return (
    <>
      {                                                                    }
      <Sekce nadpis={t("O aplikaci")}>
        <details className="group/oaplikaci">
          <summary className="dotyk flex w-fit cursor-pointer list-none items-center gap-1.5 rounded-lg text-sm font-semibold text-akcent hover:text-hi [&::-webkit-details-marker]:hidden">
            <ChevronRight size={16} className="transition-transform group-open/oaplikaci:rotate-90" aria-hidden />
            {t("Zobrazit")}
          </summary>
        <dl className="mt-4 grid grid-cols-1 gap-x-5 gap-y-1 text-sm min-[30rem]:grid-cols-[minmax(7rem,auto)_minmax(0,1fr)] min-[30rem]:gap-y-2.5">
          <dt className="text-low">{t("Aplikace")}</dt>
          <dd className="text-hi">PocketComfy</dd>
          <dt className="text-low">{t("Verze")}</dt>
          <dd className="tabular-nums text-hi">{server.data?.verze_serveru ?? s?.verze ?? "–"}</dd>
          <dt className="text-low">{t("Autor")}</dt>
          <dd className="text-hi">{t("Vytvořil Josef Tarič, PromptLab")}</dd>
          <dt className="text-low">{t("Web")}</dt>
          <dd>
            <a href="https://promptlab.cz" target="_blank" rel="noopener noreferrer" className="break-all font-semibold text-akcent hover:text-hi">
              promptlab.cz
            </a>
          </dd>
          <dt className="text-low">{t("Licence")}</dt>
          <dd className="font-kod text-hi">FSL-1.1-MIT</dd>
        </dl>
        </details>
      </Sekce>

      {                                                                                          }
      <Sekce nadpis={t("Pro vývojáře")} popis={t("karty jádra, šablony grafů, API")}>
        <details className="group/vyvoj">
          <summary className="dotyk flex w-fit cursor-pointer list-none items-center gap-1.5 rounded-lg text-sm font-semibold text-akcent hover:text-hi [&::-webkit-details-marker]:hidden">
            <ChevronRight size={16} className="transition-transform group-open/vyvoj:rotate-90" aria-hidden />
            {t("Zobrazit")}
          </summary>
          <div className="mt-5 grid gap-6">
            {status.isError ? <Chyba text={(status.error as Error).message} /> : null}
            <section className="grid gap-3">
              <h3 className="text-sm font-semibold text-hi">
                {t("Karty jádra")} <span className="font-normal text-low">{s?.karty.length ?? 0}</span>
              </h3>
              <div className="flex flex-wrap gap-2">
                {(s?.karty ?? []).map((k) => (
                  <span key={k.id} className="rounded-full border border-obrys px-3 py-1 text-xs font-semibold text-mid" title={k.id}>
                    {k.title}
                  </span>
                ))}
              </div>
            </section>
            <section className="grid gap-3">
              <h3 className="text-sm font-semibold text-hi">
                {t("Šablony grafů")} <span className="font-normal text-low">{s?.sablony.length ?? 0}</span>
              </h3>
              <ul className="columns-1 gap-8 font-kod text-xs leading-6 text-mid sm:columns-2">
                {(s?.sablony ?? []).map((n) => (
                  <li key={n} className="break-inside-avoid truncate" title={n}>
                    {n}
                  </li>
                ))}
              </ul>
            </section>
            <section className="grid gap-3">
              <h3 className="text-sm font-semibold text-hi">{t("API služby")}</h3>
              <ul className="columns-1 gap-8 font-kod text-xs leading-6 text-mid sm:columns-2">
                {(s?.api ?? []).map((a) => (
                  <li key={a} className="break-inside-avoid">
                    {a}
                  </li>
                ))}
              </ul>
            </section>
          </div>
        </details>
      </Sekce>
    </>
  );
}
