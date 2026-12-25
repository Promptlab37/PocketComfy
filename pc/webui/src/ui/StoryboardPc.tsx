import { useEffect, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Link, useNavigate } from "react-router";
import { Clapperboard, LayoutGrid, Plus, X } from "lucide-react";
import { ChybaSluzby } from "../api/jadro";
import { zapis } from "../api/odeslat";
import { adresaObrazku } from "../api/comfy";
import { nactiPredkrok, spustPredkrok, zrusPredkrok, type UlohaPredkroku } from "../api/predkroky";
import {
  fotkyProPlan,
  kdoNapsalPlan,
  kdoPrelozil,
  klicPostavy,
  nactiStavPc,
  NAZEV_PISATELE,
  type FormatPolicka,
  type KrokPc,
  type ListPc,
  type Pisatel,
  type PlanPc,
} from "../api/storyboardPc";
import { useFormular } from "../stav/formular";
import { prepiseRozpracovane } from "../stav/znovu";
import { nahledVstupu } from "./Fotky";
import { Chyba, Karta, Napoveda, Pilulka, Popisek, Prepinac, Tlacitko, Varovani } from "./prvky";
import { PoleZadani, Pokrocile, Sekce, type CastiFormulare } from "./formular";
import { StavPredkroku } from "./StavPredkroku";
import { VolbaSeedu } from "./volby";
import { SlotFotky, VyberPilulek } from "./vyber";
import { t, tn } from "../i18n";

const KLIC = "pocketcomfy.storyboard.pc";
const KLIC_FILM = "pocketcomfy.beh.sbfilm";
const MAX_ZADANI = 12_000;
const MAX_POSTAV = 6;

interface Postava {
  jmeno: string;
  fotka: string | null;
}

interface Bezi {
  id: string;
  krok: KrokPc;
  pise: Pisatel;
  kresli?: boolean;
  otisk?: string;
  format?: FormatPolicka;
}

interface Formular {
  zpusob: "dosavadni" | "pc";
  pise: Pisatel;
  policek: 4 | 6 | 9;
  format: FormatPolicka;
  ukazPlan: boolean;
  postavy: Postava[];
  seedNahodny: boolean;
  seed: number;
  plan: PlanPc | null;
  otiskPlanu: string;
  radky: string[];
  komu: Record<string, string>;
  reference: Record<string, string>;
  vysledek: ListPc | null;
  predOpravou: ListPc | null;
  bezi: Bezi | null;
}

const VYCHOZI: Formular = {
  zpusob: "dosavadni", pise: "mistni", policek: 9, format: "9:16", ukazPlan: true, postavy: [], seedNahodny: true, seed: 0,
  plan: null, otiskPlanu: "", radky: [], komu: {}, reference: {}, vysledek: null, predOpravou: null, bezi: null,
};

const KONEC = new Set(["HOTOVO", "CHYBA", "ZRUSENO"]);
const POLE_PLANU = { plan: null, otiskPlanu: "", radky: [], komu: {}, reference: {} };

export function useStoryboardPc() {
  return useFormular<Formular>(KLIC, VYCHOZI);
}

export function VolbaZpusobu({ zpusob, onChange }: { zpusob: Formular["zpusob"]; onChange: (z: Formular["zpusob"]) => void }) {
  return (
    <Sekce nazev={t("Způsob kreslení")}>
      <VyberPilulek
        moznosti={[
          { id: "dosavadni" as const, nazev: t("Dosavadní způsob") },
          { id: "pc" as const, nazev: `${t("Místně na počítači")} · ${t("experimentální")}` },
        ]}
        zvolena={zpusob}
        onChange={onChange}
        popisek={t("Způsob kreslení")}
      />
      <Napoveda>
        {zpusob === "pc"
          ? t("Napíšeš příběh a počítač sám navrhne políčka i postavy a nakreslí celý list.")
          : t("Popíšeš děj nebo políčka a list nakreslí model, který si vybereš.")}
      </Napoveda>
    </Sekce>
  );
}

export function FormularStoryboardPc({
  ramec,
  podPolem,
  dej,
  nastavDej,
  f,
  uprav,
}: {
  ramec: (c: CastiFormulare) => ReactNode;
  podPolem?: ReactNode;
  dej: string;
  nastavDej: (v: string) => void;
  f: Formular;
  uprav: ReturnType<typeof useStoryboardPc>[1];
}) {
  const navigace = useNavigate();
  const stav = useQuery({ queryKey: ["storyboard-pc", "stav"], queryFn: nactiStavPc, staleTime: 15_000, refetchOnMount: "always", retry: 1 });
  const [uloha, setUloha] = useState<UlohaPredkroku | null>(null);
  const [chyba, setChyba] = useState<{ text: string; nabidni: boolean } | null>(null);
  const [zakladam, setZakladam] = useState(false);
  const [policko, setPolicko] = useState<number | null>(null);
  const [veta, setVeta] = useState("");

  const pracuje = zakladam || f.bezi !== null;
  const jmena = f.postavy.map((p) => p.jmeno.trim()).filter(Boolean);
  const otisk = JSON.stringify([dej.trim(), f.policek, jmena, f.format]);
  const maPlan = f.plan !== null;
  const planStary = maPlan && f.otiskPlanu !== "" && f.otiskPlanu !== otisk;
  const zmeneneRadky = f.plan ? f.radky.map((r, i) => (r.trim() && r.trim() !== f.plan?.scenar[i]?.trim() ? i : -1)).filter((i) => i >= 0) : [];
  const prirazeni = fotkyProPlan(f.plan, f.postavy, f.komu);
  const pisatel = stav.data ? (f.pise === "claude" ? (stav.data.claude ?? { jde: false, duvod: t("Počítač ještě neumí nechat plán psát Clauda. Aktualizuj na něm PocketComfy.") }) : stav.data.mistni) : null;

  const spust = async (krok: KrokPc, telo: Record<string, unknown>, navic: Partial<Bezi> = {}) => {
    if (zakladam) return;
    setZakladam(true);
    setChyba(null);
    try {
      const u = await spustPredkrok(krok, { ...telo, karta: "SBLIST", pise: f.pise });
      setUloha(u);
      uprav({ bezi: { id: u.id, krok, pise: f.pise, ...navic } });
    } catch (e) {
      setChyba({ text: (e as Error).message, nabidni: false });
    } finally {
      setZakladam(false);
    }
  };

  const nakresli = async (plan: PlanPc, o: { novySeed?: boolean; novyPlan?: boolean } = {}) => {
    const { fotky, bezMista } = fotkyProPlan(plan, f.postavy, o.novyPlan ? {} : f.komu);
    if (bezMista.length) {
      setChyba({ text: t("Plán nezná postavu, ke které patří fotka: {jmena}. Vyber v plánu, komu fotka patří, a pak nech storyboard nakreslit.", { jmena: bezMista.join(", ") }), nabidni: false });
      return;
    }
    const seed = o.novySeed || f.seedNahodny ? -1 : Math.max(0, Math.floor(f.seed));
    await spust("storyboard-list", { zadani: dej.trim(), plan, format: f.format, fotky, reference: o.novyPlan ? {} : f.reference, seed }, { format: f.format });
  };

  const kresleniPoPlanu = useRef(nakresli);
  useEffect(() => {
    kresleniPoPlanu.current = nakresli;
  });

  const bezi = f.bezi;
  const idBehu = bezi?.id;
  useEffect(() => {
    if (!bezi) return;
    let plati = true;
    let casovac = 0;
    let kreslit: PlanPc | null = null;
    const prevezmi = (u: UlohaPredkroku) => {
      const v = (u.vysledek ?? {}) as Record<string, unknown>;
      if (bezi.krok === "storyboard-plan" || bezi.krok === "storyboard-prepis") {
        const plan = v.plan as PlanPc;
        const prepis = bezi.krok === "storyboard-prepis";
        if (bezi.kresli) kreslit = plan;
        uprav(() => ({
          bezi: null,
          plan,
          radky: plan.scenar,
          ...(prepis ? {} : { otiskPlanu: bezi.otisk ?? "", komu: {}, reference: {}, vysledek: null, predOpravou: null }),
        }));
        const cizi = Object.entries((v.cizi ?? {}) as Record<string, string[]>);
        if (cizi.length) {
          kreslit = null;
          setChyba({
            text: cizi.map(([p, j]) => t("Políčko {n} mluví o postavě, kterou plán nezná ({jmena}). Na listu by chyběla: doplň ji do příběhu a nech storyboard navrhnout znovu, nebo řádek přepiš.", { n: p, jmena: j.join(", ") })).join("\n"),
            nabidni: false,
          });
        }
        return;
      }
      const list = v as unknown as ListPc;
      uprav((s) => ({
        bezi: null,
        vysledek: bezi.krok === "storyboard-oprava" ? { ...list, napsal: s.vysledek?.napsal, seed: s.vysledek?.seed, format: s.vysledek?.format } : { ...list, format: bezi.format },
        predOpravou: bezi.krok === "storyboard-oprava" ? s.vysledek : null,
        reference: { ...s.reference, ...list.reference },
      }));
      if (bezi.krok === "storyboard-oprava") setVeta("");
    };
    const dotaz = async () => {
      try {
        const u = await nactiPredkrok(bezi.id);
        if (!plati) return;
        setUloha(u);
        if (KONEC.has(u.stav)) {
          if (u.stav === "HOTOVO") prevezmi(u);
          else {
            uprav({ bezi: null });
            if (u.stav === "CHYBA") setChyba({ text: u.chyba ?? t("Krok se nepovedl."), nabidni: u.nabidni === "mistni" });
          }
          if (kreslit) void kresleniPoPlanu.current(kreslit, { novyPlan: bezi.krok === "storyboard-plan" });
          return;
        }
      } catch (e) {
        if (!plati) return;
        if (e instanceof ChybaSluzby && e.kod === 404) {
          uprav({ bezi: null });
          setChyba({ text: t("Rozdělaný krok už na počítači není. Spusť ho znovu."), nabidni: false });
          return;
        }
      }
      if (plati) casovac = window.setTimeout(() => void dotaz(), 1000);
    };
    void dotaz();
    return () => {
      plati = false;
      window.clearTimeout(casovac);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [idBehu]);

  const znaku = dej.trim().length;
  const duvodKresleni = stav.data && !stav.data.kresleni.jde ? stav.data.kresleni.duvod : null;
  const duvodPisatele = pisatel && !pisatel.jde ? pisatel.duvod || t("Teď psát nemůže.") : null;
  const duvod = pracuje
    ? t("Storyboard se právě dělá.")
    : stav.isPending
      ? t("Zjišťuji, jestli má počítač všechno potřebné…")
      : stav.isError
        ? t("Počítač teď neodpovídá, takže nejde zjistit, jestli má všechno potřebné.")
        : stav.data === null
          ? t("PocketComfy na počítači tuhle funkci ještě neumí. Aktualizuj ho na počítači a zkus to znovu.")
          : duvodKresleni
            ? duvodKresleni
            : duvodPisatele
              ? t("{kdo} teď plán napsat nemůže. Důvod je u volby, kdo plán píše.", { kdo: t(NAZEV_PISATELE[f.pise]) })
              : !dej.trim()
                ? t("Napiš, co se má ve storyboardu stát.")
                : znaku > MAX_ZADANI
                  ? t("Příběh je moc dlouhý ({n} znaků z nejvýš {max}). Zkrať ho.", { n: znaku, max: MAX_ZADANI })
                  : f.postavy.some((p) => !p.jmeno.trim())
                    ? t("Doplň jméno postavy, nebo ji odeber.")
                    : new Set(jmena.map(klicPostavy)).size !== jmena.length
                      ? t("Dvě postavy mají stejné jméno.")
                      : null;

  const navrhni = () => {
    if (duvod) return;
    if ((f.vysledek || zmeneneRadky.length) && !window.confirm(t("Navrhnout storyboard znovu? Dosavadní plán i list z téhle stránky zmizí (list zůstane v Galerii)."))) return;
    setPolicko(null);
    void spust("storyboard-plan", { zadani: dej.trim(), policek: f.policek, format: f.format, jmena }, { otisk, kresli: !f.ukazPlan });
  };
  const prepis = (kresli: boolean) => {
    if (!f.plan) return;
    void spust("storyboard-prepis", { zadani: dej.trim(), plan: f.plan, radky: f.radky.map((r, i) => r.trim() || f.plan?.scenar[i]), format: f.format }, { kresli });
  };
  const zpetKZadani = () => {
    if (window.confirm(t("Zahodit plán? Přepsaná políčka se neuloží."))) uprav(POLE_PLANU);
  };
  const doFilmu = () => {
    if (!f.vysledek) return;
    const nove = {
      zdroj: "STORYBOARD", list: { jmeno: f.vysledek.jmeno, nazev: t("Hotový storyboard"), meta: null }, cteni: null,
      postavy: Object.entries({ ...f.reference, ...prirazeni.fotky }).slice(0, 3).map(([jmeno, soubor]) => ({ jmeno: soubor, nazev: jmeno, meta: null })),
    };
    let soucasny: Record<string, unknown> = {};
    try {
      soucasny = JSON.parse(localStorage.getItem(KLIC_FILM) ?? "{}") as Record<string, unknown>;
    } catch {
    }
    if (prepiseRozpracovane(soucasny, { ...soucasny, ...nove }) && !window.confirm(t("Nahradit rozdělaný film?"))) return;
    const jmenaFotek = Object.fromEntries(nove.postavy.map((p) => [p.jmeno, p.nazev]));
    zapis(KLIC_FILM, { ...nove, scena: { ...(soucasny.scena as Record<string, unknown> | undefined), panely: [], zadaniUseku: [], nalezy: [], jmenaFotek, pomer: { "9:16": "NAVYSKU", "16:9": "NASIRKU", "1:1": "CTVEREC" }[f.vysledek.format ?? f.format] } });
    void navigace("/film-ze-storyboardu");
  };

  const prepniNaMistni = () => {
    uprav({ pise: "mistni" });
    setChyba(null);
  };
  const pisatelBrani = duvodPisatele ? (
    <div className="grid gap-2">
      <Varovani text={duvodPisatele} />
      {f.pise === "claude" ? (
        <Tlacitko druh="vedlejsi" className="w-fit" disabled={pracuje} onClick={prepniNaMistni}>{t("Přepnout na místní model")}</Tlacitko>
      ) : null}
    </div>
  ) : null;
  const kdo = kdoNapsalPlan(f.vysledek?.napsal ?? f.plan?.napsal);
  const policekPlanu = f.plan?.panels.length ?? f.policek;
  const obrazek = f.vysledek?.soubory[0];

  return ramec({
    souhrn: [t("Místně na počítači"), tn(f.policek, "{n} políčko", "{n} políčka", "{n} políček"), f.format, t("plán píše {kdo}", { kdo: t(NAZEV_PISATELE[f.pise]) })].join(" · "),
    doNastaveni: !!duvodPisatele || !!duvodKresleni,
    pole: (
      <PoleZadani
        hodnota={dej}
        onChange={nastavDej}
        onOdeslat={navrhni}
        placeholder={t("Popiš česky příběh nebo vlož hotový scénář…")}
        popisek={f.ukazPlan ? t("Navrhnout storyboard") : t("Nakreslit storyboard")}
        ikona={<LayoutGrid size={18} />}
        duvod={duvod}
        chyba={null}
        odesila={zakladam}
        pod={
          <div className="grid gap-4">
            <StavPredkroku pracuje={pracuje} poznamka={uloha?.poznamka} onZrusit={f.bezi ? () => void zrusPredkrok(f.bezi?.id ?? "").catch(() => {}) : undefined} />
            {chyba ? (
              <div className="grid gap-2">
                <Chyba text={chyba.text} />
                {chyba.nabidni && f.pise === "claude" ? (
                  <Tlacitko druh="vedlejsi" className="w-fit" onClick={prepniNaMistni}>
                    {t("Přepnout na místní model")}
                  </Tlacitko>
                ) : null}
              </div>
            ) : null}

            {f.plan && !f.vysledek ? (
              <Karta className="grid gap-4">
                <div>
                  <Popisek>{t("Plán storyboardu")}</Popisek>
                  {kdo ? <Napoveda className="mt-1">{kdo}</Napoveda> : null}
                </div>
                {planStary ? <Varovani text={t("Příběh, počet políček, formát nebo postavy se od napsání plánu změnily. Plán patří k původnímu zadání.")} /> : null}
                <ol className="grid gap-2.5">
                  {f.radky.map((radek, i) => (
                    <li key={i} className="grid grid-cols-[1.75rem_1fr] items-start gap-2">
                      <span className="pt-2 text-sm font-semibold tabular-nums text-mid">{i + 1}</span>
                      <textarea
                        value={radek}
                        disabled={pracuje}
                        rows={2}
                        aria-label={t("Políčko {n}", { n: i + 1 })}
                        onChange={(e) => uprav((s) => ({ radky: s.radky.map((r, j) => (j === i ? e.target.value : r)) }))}
                        className={`w-full resize-y rounded-vyber border bg-plocha2 px-3 py-2 text-sm leading-relaxed text-hi [field-sizing:content] disabled:opacity-60 ${zmeneneRadky.includes(i) ? "border-primarni" : "border-obrys"}`}
                      />
                    </li>
                  ))}
                </ol>
                <Napoveda>{t("Postavy v plánu: {jmena}.", { jmena: f.plan.people.map((p) => p.name).join(", ") })}</Napoveda>
                {f.postavy.filter((p) => p.fotka && (prirazeni.bezMista.includes(p.jmeno.trim()) || klicPostavy(p.jmeno) in f.komu)).map((p) => (
                  <label key={p.jmeno} className="grid gap-1.5 text-sm text-mid">
                    {t("Plán pojmenoval postavu „{jmeno}“ jinak. Komu její fotka patří?", { jmeno: p.jmeno })}
                    <select
                      value={klicPostavy(p.jmeno) in f.komu ? f.komu[klicPostavy(p.jmeno)] || "-" : "?"}
                      onChange={(e) => uprav((s) => ({ komu: { ...s.komu, [klicPostavy(p.jmeno)]: e.target.value === "-" ? "" : e.target.value } }))}
                      className="h-11 rounded-vyber border border-obrys bg-plocha2 px-3 text-sm text-hi"
                    >
                      <option value="?" disabled>{t("Vyber…")}</option>
                      {f.plan?.people.map((x) => <option key={x.name} value={x.name}>{x.name}</option>)}
                      <option value="-">{t("Fotku nepoužít")}</option>
                    </select>
                  </label>
                ))}
                <div className="flex flex-wrap gap-2">
                  <Tlacitko
                    disabled={pracuje || prirazeni.bezMista.length > 0 || (zmeneneRadky.length > 0 && !!duvodPisatele)}
                    onClick={() => (zmeneneRadky.length ? prepis(true) : f.plan && void nakresli(f.plan))}
                  >
                    <LayoutGrid size={16} /> {t("Nakreslit storyboard")}
                  </Tlacitko>
                  {zmeneneRadky.length ? (
                    <Tlacitko druh="vedlejsi" disabled={pracuje || !!duvodPisatele} onClick={() => prepis(false)}>{t("Jen přepsat plán")}</Tlacitko>
                  ) : null}
                  <Tlacitko druh="vedlejsi" disabled={pracuje} onClick={zpetKZadani}>{t("Zpět k zadání")}</Tlacitko>
                </div>
                {zmeneneRadky.length ? pisatelBrani : null}
                {zmeneneRadky.length ? <Napoveda>{t("Přepsaná políčka znovu naplánuje {kdo}, ostatní zůstanou, jak jsou.", { kdo: t(NAZEV_PISATELE[f.pise]) })}</Napoveda> : null}
              </Karta>
            ) : null}

            {f.vysledek && obrazek ? (
              <Karta className="grid gap-4">
                <div>
                  <Popisek>{t("Hotový storyboard")}</Popisek>
                  <Napoveda className="mt-1">{[kdo, t("List nakreslil počítač.")].filter(Boolean).join(" ")}</Napoveda>
                </div>
                <a href={adresaObrazku({ filename: obrazek.soubor, subfolder: obrazek.podslozka, type: obrazek.typ })} target="_blank" rel="noreferrer">
                  <img src={nahledVstupu(f.vysledek.jmeno, false)} alt={t("Hotový storyboard")} className="max-h-[75vh] w-auto max-w-full rounded-xl border border-obrys" />
                </a>
                {f.vysledek.pred && f.vysledek.po ? (
                  <div className="grid gap-2">
                    <Napoveda>{[t("Oprava políčka {n}: vlevo původní, vpravo nové.", { n: f.vysledek.policko ?? 0 }), kdoPrelozil(f.vysledek.prelozil)].filter(Boolean).join(" ")}</Napoveda>
                    <div className="grid max-w-md grid-cols-2 gap-2">
                      <img src={nahledVstupu(f.vysledek.pred)} alt={t("Původní")} className="w-full rounded-lg border border-obrys" />
                      <img src={nahledVstupu(f.vysledek.po)} alt={t("Nové")} className="w-full rounded-lg border border-obrys" />
                    </div>
                    {f.predOpravou ? (
                      <Tlacitko druh="vedlejsi" className="w-fit" disabled={pracuje} onClick={() => uprav((s) => ({ vysledek: s.predOpravou, predOpravou: null }))}>{t("Vrátit původní")}</Tlacitko>
                    ) : null}
                  </div>
                ) : null}
                <div className="grid gap-2">
                  <Popisek>{t("Které políčko opravit?")}</Popisek>
                  <div className="flex flex-wrap gap-1.5">
                    {Array.from({ length: policekPlanu }, (_, i) => i + 1).map((n) => (
                      <Pilulka key={n} aktivni={policko === n} onClick={() => setPolicko(policko === n ? null : n)}>{n}</Pilulka>
                    ))}
                  </div>
                  {policko ? (
                    <div className="grid gap-2">
                      <textarea
                        value={veta}
                        onChange={(e) => setVeta(e.target.value)}
                        rows={2}
                        placeholder={t("Napiš, co se má v políčku změnit.")}
                        aria-label={t("Co chceš v políčku {n} změnit?", { n: policko })}
                        className="w-full resize-y rounded-vyber border border-obrys bg-plocha2 px-3 py-2 text-sm leading-relaxed text-hi"
                      />
                      <Tlacitko
                        className="w-fit"
                        disabled={pracuje || !veta.trim() || !!duvodPisatele}
                        onClick={() => f.vysledek && void spust("storyboard-oprava", { zadani: veta.trim(), list: f.vysledek.list, policek: policekPlanu, policko, veta: veta.trim() })}
                      >
                        {t("Opravit políčko {n}", { n: policko })}
                      </Tlacitko>
                      {pisatelBrani}
                      <Napoveda>{t("Větu přeloží {kdo}, políčko překreslí počítač.", { kdo: t(NAZEV_PISATELE[f.pise]) })}</Napoveda>
                    </div>
                  ) : null}
                </div>
                <div className="flex flex-wrap gap-2 border-t border-linka pt-4">
                  <Tlacitko disabled={pracuje} onClick={doFilmu}><Clapperboard size={16} /> {t("Použít ve filmu")}</Tlacitko>
                  {                                                                      }
                  <Tlacitko druh="vedlejsi" disabled={pracuje || !f.plan} onClick={() => f.plan && void nakresli(f.plan, { novySeed: true })}>{t("Nakreslit znovu")}</Tlacitko>
                  <Tlacitko druh="vedlejsi" disabled={pracuje} onClick={() => uprav({ vysledek: null, predOpravou: null })}>{t("Zpět k plánu")}</Tlacitko>
                </div>
              </Karta>
            ) : null}
            {podPolem}
          </div>
        }
      />
    ),
    nastaveni: (
      <>
        <VolbaZpusobu zpusob={f.zpusob} onChange={(zpusob) => !pracuje && uprav({ zpusob })} />
        {duvodKresleni ? (
          <div className="grid gap-2">
            <Varovani text={duvodKresleni} />
            <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">{t("Stáhnout, co chybí")}</Link>
          </div>
        ) : null}
        <Sekce nazev={t("Kdo napíše plán?")}>
          <VyberPilulek
            moznosti={[{ id: "claude" as const, nazev: t(NAZEV_PISATELE.claude) }, { id: "mistni" as const, nazev: t(NAZEV_PISATELE.mistni) }]}
            zvolena={f.pise}
            onChange={(pise) => !pracuje && uprav({ pise })}
            popisek={t("Kdo napíše plán?")}
          />
          <Napoveda>
            {f.pise === "claude"
              ? t("Scénář, plán políček a opravy napíše Claude přes internet. Čerpá limit tvého předplatného Claude. List vždy kreslí počítač.")
              : t("Scénář, plán políček a opravy napíše model na tvém počítači, bez internetu. List vždy kreslí počítač.")}
          </Napoveda>
          {duvodPisatele ? (
            <>
              <Varovani text={duvodPisatele} />
              {f.pise === "claude" ? (
                <Tlacitko druh="vedlejsi" className="w-fit" disabled={pracuje} onClick={prepniNaMistni}>{t("Přepnout na místní model")}</Tlacitko>
              ) : (
                <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
                  <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">{t("Stáhnout místní model")}</Link>
                  {stav.data?.claude?.jde ? <Tlacitko druh="vedlejsi" disabled={pracuje} onClick={() => uprav({ pise: "claude" })}>{t("Přepnout na Clauda")}</Tlacitko> : null}
                </div>
              )}
            </>
          ) : null}
        </Sekce>
        <Sekce nazev={t("Kolik políček?")}>
          <VyberPilulek moznosti={([4, 6, 9] as const).map((n) => ({ id: n, nazev: String(n) }))} zvolena={f.policek} onChange={(policek) => !pracuje && uprav({ policek })} popisek={t("Kolik políček?")} />
        </Sekce>
        <Sekce nazev={t("Formát filmu")}>
          <VyberPilulek moznosti={(["9:16", "16:9", "1:1"] as const).map((x) => ({ id: x, nazev: x }))} zvolena={f.format} onChange={(format) => !pracuje && uprav({ format })} popisek={t("Formát filmu")} />
        </Sekce>
        <Sekce nazev={t("Postavy")} vpravo={<span className="text-xs text-low">{t("Nepovinné")}</span>}>
          {f.postavy.map((p, i) => (
            <div key={i} className="flex items-start gap-3">
              <SlotFotky jmeno={p.fotka} popisek={t("Fotka")} onChange={(fotka) => uprav((s) => ({ postavy: s.postavy.map((x, j) => (j === i ? { ...x, fotka } : x)) }))} />
              <div className="grid min-w-0 flex-1 gap-2">
                <input
                  value={p.jmeno}
                  placeholder={t("Jméno postavy")}
                  aria-label={t("Jméno postavy")}
                  maxLength={80}
                  onChange={(e) => uprav((s) => ({ postavy: s.postavy.map((x, j) => (j === i ? { ...x, jmeno: e.target.value } : x)) }))}
                  className="h-11 w-full rounded-vyber border border-obrys bg-plocha2 px-3 text-sm text-hi"
                />
                <Tlacitko mala druh="vedlejsi" className="w-fit" onClick={() => uprav((s) => ({ postavy: s.postavy.filter((_, j) => j !== i) }))}><X size={13} /> {t("Odebrat postavu")}</Tlacitko>
              </div>
            </div>
          ))}
          {f.postavy.length < MAX_POSTAV ? (
            <Tlacitko druh="vedlejsi" className="w-fit" onClick={() => uprav((s) => ({ postavy: [...s.postavy, { jmeno: "", fotka: null }] }))}><Plus size={16} /> {t("Přidat postavu")}</Tlacitko>
          ) : null}
          <Napoveda>{t("Bez postav tady: jména i vzhled vezme appka z příběhu.")}</Napoveda>
        </Sekce>
        <Prepinac zapnuto={f.ukazPlan} onChange={(ukazPlan) => uprav({ ukazPlan })} popisek={t("Nejdřív mi ukázat plán")} />
        <Pokrocile souhrn={f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`}>
          <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
        </Pokrocile>
      </>
    ),
  });
}
