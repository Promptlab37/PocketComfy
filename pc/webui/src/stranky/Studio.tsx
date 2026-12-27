import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link, Navigate } from "react-router";
import { useQuery } from "@tanstack/react-query";
import { AlertTriangle, ArrowRight, Box, Boxes, ChevronDown, Download, Film, Image as ImageIcon, Loader2, Maximize2, Music, Play, SlidersHorizontal } from "lucide-react";
import { gbChybiKartam, jeKartaWebu, nactiModely, prvniSpusteni, type PrehledModelu } from "../api/modely";
import { nactiSouboryGalerie } from "../api/galerie";
import type { ObrazekVystupu } from "../api/jadro";
import { adresaObrazku, JE_VIDEO } from "../api/comfy";
import { cestaUlohy, JE_MODEL_3D, JE_ZVUK, useUlohy, zavriSkoncene, type Uloha, type ZivyStav } from "../stav/ulohy";
import { KartaUlohy, popisStavu, useTed } from "../ui/KartaUlohy";
import { Lightbox } from "../ui/Lightbox";
import { NahledModelu3d } from "../ui/NahledModelu3d";
import type { CastiFormulare } from "../ui/formular";
import { NavigaceKaret, VolbyKarty } from "../ui/NavigaceKaret";
import { karta as kartaPodleId, kartaPodleCesty, NAHRADNI, nastrojKarty, type DruhVystupu, type IdKarty } from "../karty/karty";
import { FORMULARE } from "../karty/registr";
import { zapamatujKartu } from "../karty/skryte";
import { useComfyProKartu } from "../ui/dostupnost";
import { SpustitComfy } from "../ui/Sluzby";
import { PruhModely } from "../ui/ChybiModely";
import { NaposledyRozpracovane, PruhKonceptu } from "../ui/Koncepty";
import { lokal, t, tk, tn } from "../i18n";
import { NahledVystupu } from "../ui/NahledVystupu";
import { SkrytaPlocha } from "../ui/SkryteVysledky";
import { useSkryto, useSkrytoDo } from "../stav/soukromi";

const JE_OBRAZEK = /\.(png|jpe?g|webp)$/i;

function kartaUlohy(u: Uloha): IdKarty | null {
  const id = kartaPodleCesty(cestaUlohy(u))?.id ?? null;
  return id ? (NAHRADNI[id] ?? id) : null;
}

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

function druhSouboru(nazev: string): DruhVystupu | null {
  if (JE_VIDEO.test(nazev)) return "video";
  if (JE_OBRAZEK.test(nazev)) return "obrazek";
  if (JE_ZVUK.test(nazev)) return "zvuk";
  if (JE_MODEL_3D.test(nazev)) return "3d";
  return null;
}

const NADPIS_DRUHU: Record<DruhVystupu, string> = {
  obrazek: tk("Poslední obrázky"),
  video: tk("Poslední videa"),
  zvuk: tk("Poslední skladby"),
  "3d": tk("Poslední 3D modely"),
};

const kdyVznikla = (cas: number) =>
  new Date(cas * 1000).toLocaleString(lokal(), { day: "numeric", month: "numeric", hour: "2-digit", minute: "2-digit" });

function Naposledy({ druh }: { druh: DruhVystupu }) {
  const soubory = useQuery({ queryKey: ["galerie-server"], queryFn: nactiSouboryGalerie, staleTime: 15_000, retry: false });
  const [velky, setVelky] = useState<ObrazekVystupu | null>(null);
  const polozky = useMemo(() => {
    const vse = soubory.data?.soubory ?? [];
    return vse
      .filter((s) => (s.druh ?? druhSouboru(s.soubor)) === druh)
      .slice(0, NAPOSLEDY)
      .map((s): ObrazekVystupu & { cas: number } => {
        const lomitko = s.soubor.lastIndexOf("/");
        return { filename: s.soubor.slice(lomitko + 1), subfolder: lomitko >= 0 ? s.soubor.slice(0, lomitko) : "", type: "output", cas: s.cas };
      });
  }, [soubory.data, druh]);
  const dlazdice = druh === "obrazek" || druh === "video";
  const IkonaDruhu = druh === "video" ? Film : druh === "zvuk" ? Music : druh === "3d" ? Box : ImageIcon;

  return (
    <div className="grid gap-6">
      {                                                                                      }
      {polozky.length || soubory.isPending ? null : (
        <div className="prazdny-stav flex flex-col items-center gap-4 px-5 py-12 text-center sm:py-16">
          <span className="grid h-14 w-14 shrink-0 place-items-center rounded-full bg-primarni/10 text-primarni" aria-hidden>
            <IkonaDruhu size={24} />
          </span>
          <div className="text-[15px] font-semibold text-hi">{t("Výsledky se objeví tady")}</div>
        </div>
      )}
      {polozky.length ? (
        <div className="grid gap-3">
          <div className="flex items-baseline justify-between gap-3">
            <h3 className="text-[15px] font-semibold text-hi">{t(NADPIS_DRUHU[druh])}</h3>
            {dlazdice ? (
              <Link to="/galerie" className="group/vse inline-flex items-center gap-1 whitespace-nowrap text-[13px] font-semibold text-akcent hover:text-hi">
                {t("Celá galerie")}
                <ArrowRight size={14} className="transition-transform group-hover/vse:translate-x-0.5" aria-hidden />
              </Link>
            ) : null}
          </div>
          {dlazdice ? (
            <div className="grid grid-cols-[repeat(auto-fill,minmax(150px,1fr))] gap-2.5">
              {polozky.map((o) => (
                <button
                  key={`${o.subfolder}/${o.filename}`}
                  type="button"
                  onClick={() => setVelky(o)}
                  title={o.filename}
                  className="group relative aspect-square overflow-hidden rounded-vyber bg-plocha1 ring-1 ring-inset ring-obrys transition-shadow hover:ring-2 hover:ring-primarni focus-visible:ring-2 focus-visible:ring-primarni max-sm:[&:nth-child(n+7)]:hidden"
                >
                  {druh === "video" ? (
                    <>
                      <NahledVystupu vystup={o} sizes="150px" className="h-full w-full object-cover opacity-85 transition-[opacity,transform] duration-300 group-hover:scale-[1.04] group-hover:opacity-100" />
                      <span className="absolute bottom-2 left-2 grid h-7 w-7 place-items-center rounded-full bg-zavoj/60 text-na-zavoji backdrop-blur-sm">
                        <Play size={13} className="translate-x-px fill-current" />
                      </span>
                    </>
                  ) : (
                    <NahledVystupu vystup={o} sizes="150px" className="h-full w-full object-cover opacity-85 transition-[opacity,transform] duration-300 group-hover:scale-[1.04] group-hover:opacity-100" />
                  )}
                  <span className="absolute right-2 top-2 grid h-7 w-7 place-items-center rounded-full bg-zavoj/60 text-na-zavoji opacity-0 backdrop-blur-sm transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100" aria-hidden>
                    <Maximize2 size={13} />
                  </span>
                </button>
              ))}
            </div>
          ) : (
            <ul className="grid gap-2">
              {polozky.map((o) => (
                <li key={`${o.subfolder}/${o.filename}`} className="flex flex-wrap items-center gap-3 rounded-vyber border border-obrys bg-plocha1 px-3.5 py-2.5 transition-colors hover:border-obrys-silny">
                  {druh === "zvuk" ? (
                    <Music size={18} className="shrink-0 text-low" />
                  ) : (
                    <button type="button" onClick={() => setVelky(o)} title={t("Zvětšit náhled")} className="h-14 w-14 shrink-0 overflow-hidden rounded-lg bg-zavoj/30 ring-1 ring-inset ring-obrys hover:ring-primarni">
                      <NahledModelu3d
                        src={adresaObrazku(o)}
                        klic={`${o.subfolder}/${o.filename}:${o.cas}`}
                        className="h-full w-full"
                        fallback={<span className="grid h-full w-full place-items-center text-low"><Box size={18} /></span>}
                      />
                    </button>
                  )}
                  {                                                                              }
                  <span className="min-w-0 flex-1 truncate text-sm text-mid">
                    {druh === "zvuk" ? t("Skladba z {kdy}", { kdy: kdyVznikla(o.cas) }) : t("Model z {kdy}", { kdy: kdyVznikla(o.cas) })}
                  </span>
                  {druh === "zvuk" ? <audio src={adresaObrazku(o)} controls preload="none" className="h-9 w-full sm:w-72" /> : null}
                  <a href={adresaObrazku(o)} download={o.filename} className="inline-flex items-center gap-1.5 text-[13px] font-semibold text-akcent hover:text-hi">
                    <Download size={15} /> {t("Stáhnout")}
                  </a>
                </li>
              ))}
            </ul>
          )}
        </div>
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
      <h1 className="nadpis-stranky">{t("Nejdřív si stáhni modely")}</h1>
      <p className="text-[15px] leading-relaxed text-mid">
        {t(
          "Nejdřív si na stránce Modely vyber, co chceš tvořit, potvrď potřebné licence a spusť stahování. Další modely můžeš přidat kdykoli později. Karta tě upozorní, pokud jí něco chybí.",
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
      className={"group/nastaveni rounded-karta border bg-plocha1 lg:hidden " + (doNastaveni ? "border-varovani/60" : "border-obrys")}
    >
      <summary className="flex min-h-14 cursor-pointer list-none items-center gap-3 rounded-karta px-4 py-3 [&::-webkit-details-marker]:hidden">
        <SlidersHorizontal size={18} className={"shrink-0 " + (doNastaveni ? "text-varovani" : "text-mid")} />
        <span className="min-w-0 flex-1">
          <span className="block text-sm font-semibold text-hi">{t("Volby karty")}</span>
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

function PruhComfy() {
  const comfy = useComfyProKartu();
  if (!comfy) return null;
  return (
    <div role="status" className="pruh-varovani flex max-w-[1100px] flex-wrap items-center gap-x-4 gap-y-2.5 px-4 py-3 text-sm leading-relaxed text-hi">
      <AlertTriangle size={16} className="shrink-0 text-varovani" aria-hidden />
      <span className="min-w-0 flex-1 basis-64">
        {comfy.duvod}{" "}
        {comfy.startuje
          ? null
          : comfy.spravuje
            ? t("Spusť ho tlačítkem vpravo.")
            : t("Spusť ho na počítači se serverem tak, jak ho spouštíš obvykle — zástupcem na ploše nebo souborem run_nvidia_gpu.bat ve složce ComfyUI. Stránka to za pár sekund pozná sama.")}
      </span>
      <SpustitComfy />
    </div>
  );
}

function StudioPlocha({ karta }: { karta: IdKarty }) {
  const s = useUlohy();
  const k = kartaPodleId(karta);
  const vysledky = useRef<HTMLElement>(null);
  const bezi = (u: Uloha) => {
    const f = s.stav(u.promptId).faze;
    return f === "ceka" || f === "bezi";
  };
  const nastroj = nastrojKarty(karta);
  const patriSem = (u: Uloha) => {
    const id = kartaUlohy(u);
    return !!id && nastroj.karty.includes(id);
  };
  const moje = s.ulohy.filter(patriSem);
  const comfy = useComfyProKartu();
  const skryto = useSkryto();
  const skrytoDo = useSkrytoDo();
  const videt = moje.filter((u) => u.odeslano >= skrytoDo || !jeHotova(u));
  const bezicich = moje.filter(bezi).length;
  const posledniBezici = moje.find(bezi);
  const jeHotova = (u: Uloha) => s.stav(u.promptId).faze === "hotovo";
  const hotovych = moje.filter(jeHotova).length;
  const jinde = s.ulohy.filter((u) => !patriSem(u) && bezi(u)).length;

  const minipruh = posledniBezici ? (
    <Minipruh
      uloha={posledniBezici}
      stav={s.stav(posledniBezici.promptId)}
      onClick={() => vysledky.current?.scrollIntoView({ behavior: "smooth", block: "start" })}
    />
  ) : null;

  const ramec = ({ pole, nastaveni, souhrn, doNastaveni, nad }: CastiFormulare) => (
    <div className="grid grid-cols-[minmax(0,1fr)] lg:grid-cols-[340px_minmax(0,1fr)] 2xl:grid-cols-[380px_minmax(0,1fr)]">
      {                                                                                          }
      <aside
        aria-label={t("Volby karty")}
        className="hidden border-r border-obrys bg-plocha2/40 lg:sticky lg:top-[var(--vyska-hlavicky,57px)] lg:block lg:h-[calc(100dvh-var(--vyska-hlavicky,57px))] lg:overflow-y-auto"
      >
        <div className="grid gap-7 px-6 pb-10 pt-7">{nastaveni}</div>
      </aside>

      <div className="grid min-w-0 content-start gap-6 px-4 pb-28 pt-5 sm:px-6 md:pb-10 lg:px-8 lg:pt-6 2xl:px-12">
        <NavigaceKaret otevrena={karta} />
        <NaposledyRozpracovane otevrena={karta} />
        {                                                                            }
        <div className="grid max-w-[1100px] gap-3 pt-1">
          <div>
            <h1 className="nadpis-stranky">{t(nastroj.title)}</h1>
            <p className="mt-1.5 max-w-[70ch] text-[15px] leading-relaxed text-mid">{t(k.detail)}</p>
          </div>
          <VolbyKarty otevrena={karta} />
        </div>
        <PruhComfy />
        <PruhKonceptu karta={karta} />
        {                                                                                                  }
        {karta === "UPRAVA_VIDEA" ? null : <PruhModely karta={karta} />}
        {nad ? <div className="grid max-w-[1100px] gap-3 empty:hidden">{nad}</div> : null}
        <div className="max-w-[1100px]">{pole}</div>

        <MobilniNastaveni nastaveni={nastaveni} souhrn={souhrn} doNastaveni={!!doNastaveni} />

        {k.vystup ? (
          <section ref={vysledky} aria-label={t("Výsledky")} className="grid min-w-0 scroll-mt-20 content-start gap-4">
            {moje.length ? (
              <div className="flex flex-wrap items-baseline gap-x-5 gap-y-1">
                <h2 className="text-[15px] font-semibold text-hi">
                  {t("Moje úlohy")}
                  <span className="ml-2 font-normal text-low">
                    {bezicich ? t("{bezi} běží · {hotove} hotové", { bezi: bezicich, hotove: hotovych }) : moje.length}
                  </span>
                </h2>
                <div className="flex items-center gap-4 text-[13px]">
                  {hotovych > 1 ? (
                    <button type="button" onClick={() => zavriSkoncene((u) => patriSem(u) && jeHotova(u))} className="font-semibold text-mid hover:text-hi">
                      {t("Zavřít hotové")}
                    </button>
                  ) : null}
                  {k.vystup === "obrazek" || k.vystup === "video" ? (
                    <Link to="/galerie" className="font-semibold text-akcent hover:text-hi">
                      {t("Všechny výsledky v Galerii →")}
                    </Link>
                  ) : null}
                </div>
              </div>
            ) : null}

            {                                                                           }
            {jinde || s.cizi.celkem ? (
              <p className="text-xs leading-relaxed text-low">
                {[
                  jinde ? tn(jinde, "Na jiné kartě běží {n} tvoje úloha.", "Na jiných kartách běží {n} tvoje úlohy.", "Na jiných kartách běží {n} tvých úloh.") : null,
                  s.cizi.celkem
                    ? s.cizi.bezi
                      ? tn(
                          s.cizi.celkem,
                          "Ve frontě je {n} úloha z jiného zařízení (právě běží).",
                          "Ve frontě jsou {n} úlohy z jiného zařízení (jedna právě běží).",
                          "Ve frontě je {n} úloh z jiného zařízení (jedna právě běží).",
                        )
                      : tn(s.cizi.celkem, "Ve frontě je {n} úloha z jiného zařízení.", "Ve frontě jsou {n} úlohy z jiného zařízení.", "Ve frontě je {n} úloh z jiného zařízení.")
                    : null,
                ]
                  .filter(Boolean)
                  .join(" ")}
                {s.ciziUlohy.length ? (
                  <Link to="/galerie#cizi" className="ml-2 font-semibold text-akcent hover:text-hi">
                    {t("Zobrazit →")}
                  </Link>
                ) : null}
              </p>
            ) : null}

            {moje.length === 0 ? (
              comfy ? (
                <p className="text-sm text-low">{t("Náhledy posledních výsledků se ukážou, až poběží ComfyUI.")}</p>
              ) : (
                skryto ? <SkrytaPlocha /> : <Naposledy druh={k.vystup} />
              )
            ) : (
              <div className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,320px),1fr))] items-start gap-4">
                {videt.map((u) => (
                  <KartaUlohy key={u.promptId} uloha={u} stav={s.stav(u.promptId)} />
                ))}
                {videt.length < moje.length ? <SkrytaPlocha /> : null}
              </div>
            )}
          </section>
        ) : null}
      </div>
    </div>
  );

  const Formular = FORMULARE[karta];
  return Formular ? <Formular ramec={ramec} podPolem={minipruh} /> : <Navigate to="/" replace />;
}
