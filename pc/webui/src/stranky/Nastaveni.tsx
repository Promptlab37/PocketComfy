import { Fragment, useEffect } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useLocation } from "react-router";
import { ChevronRight } from "lucide-react";
import { nactiStavServeru } from "../api/server";
import { PripojeniAppky, Tokeny } from "../ui/nastaveniServeru";
import { nactiStatus } from "../api/jadro";
import { ChybaStahovace, chybiVybranym, gb, nactiModely } from "../api/modely";
import { Chyba, Pilulka } from "../ui/prvky";
import { OvladaniSluzeb } from "../ui/Sluzby";
import { KartyVAplikaci, VolbaVzhledu } from "../ui/nastaveniVzhledu";
import { NastaveniClauda } from "../ui/nastaveniClauda";
import { JAZYKY, nastavJazyk, t, tn, useJazyk } from "../i18n";

export function Nastaveni() {
  const jazyk = useJazyk();
  const kotva = useLocation().hash;
  useEffect(() => {
    if (kotva) document.getElementById(kotva.slice(1))?.scrollIntoView({ block: "start" });
  }, [kotva]);
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const s = status.data;
  const server = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, refetchInterval: 10_000, retry: false });
  const spravuje = !!server.data && Object.keys(server.data.sluzby).length > 0;
  const chybi = modely.data ? chybiVybranym(modely.data) : null;
  const textModelu = modely.isError
    ? modely.error instanceof ChybaStahovace && modely.error.kod === 503
      ? t("Stahování modelů je na tomhle serveru vypnuté")
      : t("Server neodpovídá")
    : !chybi
      ? "–"
      : chybi.karet === 0
        ? t("Přehled stažených modelů a stahování nových")
        : chybi.soubory === 0
        ? t("Vybrané karty jsou na disku")
        : tn(chybi.soubory, "Chybí {n} soubor · {gb}", "Chybí {n} soubory · {gb}", "Chybí {n} souborů · {gb}", { gb: gb(chybi.gb * 1e9) });

  return (
    <div className="mx-auto grid max-w-[1040px] gap-8">
      <h1 className="nadpis-stranky">{t("Nastavení")}</h1>
      {status.isError ? <Chyba text={(status.error as Error).message} /> : null}

      <Link to="/sprava-modelu" className="karta flex items-center gap-4 p-5 transition-colors hover:border-primarni/60">
        <div className="min-w-0 flex-1">
          <div className="text-[15px] font-semibold text-hi">{t("Modely")}</div>
          <div className={`mt-0.5 text-sm ${chybi && chybi.soubory > 0 ? "text-varovani" : "text-mid"}`}>{textModelu}</div>
        </div>
        <span className="text-[13px] font-semibold text-akcent">{t("Spravovat")}</span>
        <ChevronRight size={18} className="shrink-0 text-akcent" />
      </Link>

      <VolbaVzhledu />

      <section className="grid gap-3 border-t border-obrys pt-6">
        <h2 className="text-[15px] font-semibold text-hi">{t("Jazyk")}</h2>
        <div className="flex flex-wrap gap-1.5" role="group" aria-label={t("Jazyk")}>
          {JAZYKY.map((j) => (
            <Pilulka key={j.id} aktivni={jazyk === j.id} onClick={() => nastavJazyk(j.id)}>
              {j.nazev}
            </Pilulka>
          ))}
        </div>
      </section>

      <KartyVAplikaci />

      <NastaveniClauda />

      <PripojeniAppky />

      <Tokeny />

      <section id="sluzby" className="grid scroll-mt-24 gap-3 border-t border-obrys pt-6">
        <h2 className="text-[15px] font-semibold text-hi">{t("Počítač a služby")}</h2>
        <p className="text-sm text-mid">{t("Programy na počítači, které pro web generují. Když všechno běží, nic tu nastavovat nemusíš.")}</p>
        <dl className="grid grid-cols-[7rem_minmax(0,1fr)] gap-x-5 gap-y-2.5 text-sm">
          <dt className="text-low">{t("Verze")}</dt>
          <dd className="tabular-nums text-hi">
            {server.data ? t("server {server} · příprava úloh {jadro}", { server: server.data.verze_serveru, jadro: server.data.verze }) : (s?.verze ?? "–")}
          </dd>
          {spravuje ? null : (
            <>
          {[
            ["ComfyUI", server.data ? server.data.comfyZije : s?.comfyZije],
            [t("Příprava úloh"), server.data ? server.data.jadroZije : !status.isError && !!s],
          ].map(([nazev, zije]) => (
            <Fragment key={String(nazev)}>
              <dt className="text-low">{nazev}</dt>
              <dd className="flex items-center gap-2 text-hi">
                <span className={`inline-block h-2 w-2 rounded-full ${zije === undefined ? "bg-low" : zije ? "bg-ok" : "bg-varovani"}`} />
                {zije === undefined ? "–" : zije ? t("běží") : t("nedostupné")}
              </dd>
            </Fragment>
          ))}
          {server.data?.higgs.nakonfigurovano ? (
            <>
              <dt className="text-low">{t("Hlasy")}</dt>
              <dd className="flex items-center gap-2 text-hi">
                <span className={`inline-block h-2 w-2 rounded-full ${server.data.higgs.zije ? "bg-ok" : "bg-low"}`} />
                {server.data.higgs.zije ? t("Hlasy připravené") : t("Hlasy se spustí, až budou potřeba")}
              </dd>
            </>
          ) : null}
            </>
          )}
        </dl>
        {spravuje ? <OvladaniSluzeb stav={server.data} /> : null}
      </section>

      {                                                                                          }
      <details className="group border-t border-obrys pt-6">
        <summary className="flex cursor-pointer list-none items-center gap-2 text-[15px] font-semibold text-hi [&::-webkit-details-marker]:hidden">
          <ChevronRight size={16} className="text-low transition-transform group-open:rotate-90" />
          {t("Pro vývojáře")}
          <span className="font-normal text-low">{t("karty jádra, šablony grafů, API")}</span>
        </summary>
        <div className="mt-5 grid gap-8">
      <section className="grid gap-3 pt-2">
        <h2 className="text-[15px] font-semibold text-hi">
          {t("Karty jádra")} <span className="font-normal text-low">{s?.karty.length ?? 0}</span>
        </h2>
        <div className="flex flex-wrap gap-2">
          {(s?.karty ?? []).map((k) => (
            <span
              key={k.id}
              className={
                "rounded-full border px-3 py-1 text-xs font-semibold " +
                (k.id === "IMAGE" ? "border-primarni/70 text-akcent" : "border-obrys text-mid")
              }
              title={k.id}
            >
              {k.title}
            </span>
          ))}
        </div>
      </section>

      <section className="grid gap-3 pt-2">
        <h2 className="text-[15px] font-semibold text-hi">
          {t("Šablony grafů")} <span className="font-normal text-low">{s?.sablony.length ?? 0}</span>
        </h2>
        <ul className="columns-1 gap-8 font-kod text-xs leading-6 text-mid sm:columns-2 lg:columns-3">
          {(s?.sablony ?? []).map((n) => (
            <li key={n} className="break-inside-avoid truncate" title={n}>
              {n}
            </li>
          ))}
        </ul>
      </section>

      <section className="grid gap-3 pt-2">
        <h2 className="text-[15px] font-semibold text-hi">{t("API služby")}</h2>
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

      {                                                                    }
      <details id="o-aplikaci" className="group/oaplikaci border-t border-obrys pt-6">
        <summary className="flex cursor-pointer list-none items-center gap-2 text-[15px] font-semibold text-hi [&::-webkit-details-marker]:hidden">
          <ChevronRight size={16} className="text-low transition-transform group-open/oaplikaci:rotate-90" />
          {t("O aplikaci")}
        </summary>
        <dl className="mt-4 grid grid-cols-[7rem_minmax(0,1fr)] gap-x-5 gap-y-2.5 text-sm">
          <dt className="text-low">{t("Aplikace")}</dt>
          <dd className="text-hi">PocketComfy</dd>
          <dt className="text-low">{t("Verze")}</dt>
          <dd className="tabular-nums text-hi">{server.data?.verze_serveru ?? s?.verze ?? "–"}</dd>
          <dt className="text-low">{t("Autor")}</dt>
          <dd className="text-hi">{t("Vytvořil Josef Tarič, PromptLab")}</dd>
          <dt className="text-low">{t("Web")}</dt>
          <dd>
            <a href="https://promptlab.cz" target="_blank" rel="noopener noreferrer" className="font-semibold text-akcent hover:text-hi">
              promptlab.cz
            </a>
          </dd>
          <dt className="text-low">{t("Licence")}</dt>
          <dd className="font-kod text-hi">FSL-1.1-MIT</dd>
        </dl>
      </details>
    </div>
  );
}
