import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { Boxes, ChevronDown, Loader2, Play, SlidersHorizontal } from "lucide-react";
import { gbChybiKartam, jeKartaWebu, nactiModely, prvniSpusteni, type PrehledModelu } from "../api/modely";
import { nactiSouboryGalerie } from "../api/galerie";
import type { ObrazekVystupu } from "../api/jadro";
import { adresaObrazku } from "../api/comfy";
import { pocetBezicich, useUlohy, zavriSkoncene, type Uloha, type ZivyStav } from "../stav/ulohy";
import { KartaUlohy, popisStavu, useTed } from "../ui/KartaUlohy";
import { Lightbox } from "../ui/Lightbox";
import type { CastiFormulare } from "../ui/formular";
import { NavigaceKaret } from "../ui/NavigaceKaret";
import { karta as kartaPodleId, VIDEO_KARTY, type IdKarty } from "../karty/karty";
import { FORMULARE } from "../karty/registr";
import { zapamatujKartu } from "../karty/skryte";
import { FormularPripravujeSe } from "./PripravujeSe";
import { t, tn } from "../i18n";

function Minipruh({ uloha, stav, onClick }: { uloha: Uloha; stav: ZivyStav; onClick: () => void }) {
  const ted = useTed(true);
  return (
    <button type="button" onClick={onClick} className="flex items-center gap-3 rounded-2xl border border-obrys bg-plocha1 p-2 text-left lg:hidden">
      <div className="h-10 w-10 shrink-0 overflow-hidden rounded-lg bg-zavoj/40">
        {stav.nahled ? <img src={stav.nahled} alt="" className="h-full w-full object-cover" /> : null}
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-1.5 text-xs text-hi">
          <Loader2 size={12} className="shrink-0 animate-spin text-primarni" />
          <span className="truncate">{popisStavu(uloha, stav, ted)}</span>
        </div>
        <div className="mt-1.5 h-1 overflow-hidden rounded-full bg-obrys">
          <div className="h-full bg-primarni transition-[width] duration-300" style={{ width: `${stav.faze === "bezi" ? stav.procenta : 0}%` }} />
        </div>
      </div>
      <span className="pr-1 text-xs font-semibold text-akcent">{t("Ukázat")}</span>
    </button>
  );
}

const NAPOSLEDY = 12;

function Naposledy({ video }: { video: boolean }) {
  const soubory = useQuery({ queryKey: ["galerie-server"], queryFn: nactiSouboryGalerie, staleTime: 15_000, retry: false });
  const [velky, setVelky] = useState<ObrazekVystupu | null>(null);
  const polozky = useMemo(() => {
    const vse = soubory.data ?? [];
    return vse
      .filter((s) => s.video === video)
      .slice(0, NAPOSLEDY)
      .map((s): ObrazekVystupu => {
        const lomitko = s.soubor.lastIndexOf("/");
        return { filename: s.soubor.slice(lomitko + 1), subfolder: lomitko >= 0 ? s.soubor.slice(0, lomitko) : "", type: "output" };
      });
  }, [soubory.data, video]);

  return (
    <div className="grid gap-4">
      <p className="text-sm leading-relaxed text-low">{t("Výsledky se objeví tady. Další zadání můžeš posílat hned, řadí se do fronty.")}</p>
      {polozky.length ? (
        <>
          <div className="flex items-baseline justify-between gap-3 pt-2">
            <h3 className="text-sm font-semibold text-hi">{video ? t("Poslední videa") : t("Poslední obrázky")}</h3>
            <Link to="/galerie" className="whitespace-nowrap text-[13px] font-semibold text-akcent hover:text-hi">
              {t("Celá galerie")}
            </Link>
          </div>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(150px,1fr))] gap-2">
            {polozky.map((o) => (
              <button
                key={`${o.subfolder}/${o.filename}`}
                type="button"
                onClick={() => setVelky(o)}
                title={o.filename}
                className="group relative aspect-square overflow-hidden rounded-xl bg-plocha1 max-sm:[&:nth-child(n+7)]:hidden"
              >
                {video ? (
                  <>
                    <video src={`${adresaObrazku(o)}#t=0.5`} muted preload="metadata" playsInline className="h-full w-full object-cover opacity-80 transition-opacity group-hover:opacity-100" />
                    <Play size={18} className="absolute bottom-2 left-2 text-na-zavoji drop-shadow" />
                  </>
                ) : (
                  <img src={adresaObrazku(o, true)} alt="" loading="lazy" className="h-full w-full object-cover opacity-80 transition-opacity group-hover:opacity-100" />
                )}
              </button>
            ))}
          </div>
        </>
      ) : null}
      {velky ? <Lightbox soubor={velky} onClose={() => setVelky(null)} /> : null}
    </div>
  );
}

function ZacniModely({ p }: { p: PrehledModelu }) {
  const proWeb = p.karty.filter((k) => jeKartaWebu(k.id));
  const gbWeb = Math.round(gbChybiKartam(p, proWeb.map((k) => k.id)));
  return (
    <div className="mx-auto grid max-w-[560px] justify-items-start gap-4 px-4 pb-28 pt-16 sm:px-6">
      <Boxes size={28} className="text-primarni" />
      <h1 className="font-nadpis text-xl font-semibold text-hi">{t("Nejdřív si stáhni modely")}</h1>
      <p className="text-[15px] leading-relaxed text-mid">
        {t(
          "Server je nainstalovaný, ale zatím nemá žádné modely. Pro začátek máš na stránce Modely předvybrané obrázky a rychlé video a stáhneš je jedním tlačítkem. Modely ostatních karet se stáhnou samy, až kartu poprvé použiješ.",
        )}
      </p>
      {proWeb.length ? <p className="text-[15px] font-semibold tabular-nums text-hi">{t("Ke stažení je asi {gb} GB.", { gb: gbWeb })}</p> : null}
      <Link
        to="/sprava-modelu"
        className="inline-flex items-center gap-2 vypln-cta rounded-tlacitko px-5 py-2.5 text-sm font-semibold"
      >
        {t("Vybrat modely")}
      </Link>
    </div>
  );
}

function MobilniNastaveni({ nastaveni, souhrn, doNastaveni }: { nastaveni: ReactNode; souhrn: string; doNastaveni: boolean }) {
  const [otevreno, setOtevreno] = useState(doNastaveni);
  const [chybelo, setChybelo] = useState(doNastaveni);
  if (doNastaveni !== chybelo) {
    setChybelo(doNastaveni);
    if (doNastaveni) setOtevreno(true);
  }
  return (
    <details
      open={otevreno}
      onToggle={(e) => setOtevreno((e.currentTarget as HTMLDetailsElement).open)}
      className={"group/nastaveni rounded-2xl border bg-plocha1 lg:hidden " + (doNastaveni ? "border-varovani/60" : "border-obrys")}
    >
      <summary className="flex cursor-pointer list-none items-center gap-3 px-4 py-3 [&::-webkit-details-marker]:hidden">
        <SlidersHorizontal size={18} className={"shrink-0 " + (doNastaveni ? "text-varovani" : "text-mid")} />
        <span className="min-w-0 flex-1">
          <span className="block text-sm font-semibold text-hi">{t("Nastavení")}</span>
          <span className={"block text-xs leading-relaxed " + (doNastaveni ? "text-varovani" : "text-low")}>
            {doNastaveni ? t("Tady doplň, co chybí.") : souhrn}
          </span>
        </span>
        <ChevronDown size={18} className="shrink-0 text-low transition-transform group-open/nastaveni:rotate-180" />
      </summary>
      <div className="grid gap-7 border-t border-obrys px-4 py-5">{nastaveni}</div>
    </details>
  );
}

export function Studio({ karta }: { karta: IdKarty }) {
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, staleTime: 10_000, retry: false });
  const k = kartaPodleId(karta);
  useEffect(() => zapamatujKartu(karta, k.skupina), [karta, k.skupina]);
  if (prvniSpusteni(modely.data)) return <ZacniModely p={modely.data!} />;
  return <StudioPlocha karta={karta} />;
}

function StudioPlocha({ karta }: { karta: IdKarty }) {
  const s = useUlohy();
  const vysledky = useRef<HTMLElement>(null);
  const bezicich = pocetBezicich(s);
  const posledniBezici = s.ulohy.find((u) => {
    const f = s.stav(u.promptId).faze;
    return f === "ceka" || f === "bezi";
  });
  const skoncenych = s.ulohy.length - bezicich;

  const minipruh = posledniBezici ? (
    <Minipruh
      uloha={posledniBezici}
      stav={s.stav(posledniBezici.promptId)}
      onClick={() => vysledky.current?.scrollIntoView({ behavior: "smooth", block: "start" })}
    />
  ) : null;

  const ramec = ({ pole, nastaveni, souhrn, doNastaveni }: CastiFormulare) => (
    <div className="grid grid-cols-[minmax(0,1fr)] lg:grid-cols-[340px_minmax(0,1fr)] 2xl:grid-cols-[380px_minmax(0,1fr)]">
      {                                                                                          }
      <aside
        aria-label={t("Nastavení")}
        className="hidden border-r border-obrys lg:sticky lg:top-[var(--vyska-hlavicky,57px)] lg:block lg:h-[calc(100dvh-var(--vyska-hlavicky,57px))] lg:overflow-y-auto"
      >
        <div className="grid gap-7 px-6 py-6">{nastaveni}</div>
      </aside>

      <div className="grid min-w-0 content-start gap-6 px-4 pb-28 pt-5 sm:px-6 md:pb-10 lg:px-8 lg:pt-6 2xl:px-12">
        <NavigaceKaret otevrena={karta} />
        <div className="max-w-[1100px]">{pole}</div>

        <MobilniNastaveni nastaveni={nastaveni} souhrn={souhrn} doNastaveni={!!doNastaveni} />

        <section ref={vysledky} aria-label={t("Výsledky")} className="grid min-w-0 scroll-mt-20 content-start gap-4">
          {s.ulohy.length ? (
            <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
              <h2 className="text-[15px] font-semibold text-hi">
                {t("Moje úlohy")}
                <span className="ml-2 font-normal text-low">
                  {bezicich ? t("{bezi} běží · {hotove} hotové", { bezi: bezicich, hotove: skoncenych }) : s.ulohy.length}
                </span>
              </h2>
              <div className="ml-auto flex items-center gap-4 text-[13px]">
                {skoncenych > 1 ? (
                  <button type="button" onClick={zavriSkoncene} className="font-semibold text-mid hover:text-hi">
                    {t("Zavřít hotové")}
                  </button>
                ) : null}
                <Link to="/galerie" className="font-semibold text-akcent hover:text-hi">
                  {t("Galerie")}
                </Link>
              </div>
              {                                                                                 }
              {s.cizi.celkem ? (
                <p className="basis-full text-xs text-low">
                  {s.cizi.bezi
                    ? tn(
                        s.cizi.celkem,
                        "Ve frontě je {n} cizí úloha (právě běží úloha z jiného zařízení)",
                        "Ve frontě jsou {n} cizí úlohy (právě běží úloha z jiného zařízení)",
                        "Ve frontě je {n} cizích úloh (právě běží úloha z jiného zařízení)",
                      )
                    : tn(s.cizi.celkem, "Ve frontě je {n} cizí úloha", "Ve frontě jsou {n} cizí úlohy", "Ve frontě je {n} cizích úloh")}
                </p>
              ) : null}
            </div>
          ) : null}

          {s.ulohy.length === 0 ? (
            <Naposledy video={VIDEO_KARTY.has(karta)} />
          ) : (
            <div className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,320px),1fr))] items-start gap-4">
              {s.ulohy.map((u) => (
                <KartaUlohy key={u.promptId} uloha={u} stav={s.stav(u.promptId)} />
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );

  const Formular = FORMULARE[karta];
  return Formular ? (
    <Formular ramec={ramec} podPolem={minipruh} />
  ) : (
    <FormularPripravujeSe karta={kartaPodleId(karta)} ramec={ramec} podPolem={minipruh} />
  );
}
