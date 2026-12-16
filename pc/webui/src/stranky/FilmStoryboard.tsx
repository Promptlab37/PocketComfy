import { useState, type ReactNode } from "react";
import { BookOpen, ChevronDown, Clapperboard, FileText, Loader2, Trash2, Users, Wand2 } from "lucide-react";
import { Chyba, Pilulka, Prepinac } from "../ui/prvky";
import { Pokrocile, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { useDuvodComfy } from "../ui/dostupnost";
import { KrokBehu, RadaFotek, SlotSouboru, VolbaVyctu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, vyctyAZvolena, podleRychlosti, type Siroky, type Soubor, type ZakladFormulare } from "../ui/beh";
import { VolbaSeedu } from "../ui/volby";
import { StavPredkroku } from "../ui/StavPredkroku";
import { RadekRepliky, VyberHlasu, VyberModeluHlasu } from "../ui/repliky";
import { usePredkrok, useReplikyFilmu, type OdhadReci, type ReplikaFilmu } from "../api/predkroky";
import { karta } from "../karty/karty";
import { lokal, t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.sbfilm";

interface Nalez {
  cislo: number;
  text: string;
}

function Upozorneni({ nalezy, brani }: { nalezy: Nalez[]; brani: boolean }) {
  if (!nalezy.length) return null;
  const barva = brani ? "text-chyba" : "text-mid";
  return (
    <details className="group/upozorneni text-xs">
      <summary className={`flex cursor-pointer list-none items-center gap-1.5 py-1 ${barva}`}>
        <span className="flex-1">
          {t("Upozornění ({n})", { n: nalezy.length })}
          {brani ? ` · ${t("brání natočení")}` : ""}
        </span>
        <ChevronDown size={16} aria-hidden className="shrink-0 transition-transform group-open/upozorneni:rotate-180" />
      </summary>
      <ul className={`grid gap-1 pl-1 ${barva}`}>
        {nalezy.map((n, i) => (
          <li key={i}>{n.cislo > 0 ? `${n.cislo} · ${n.text}` : n.text}</li>
        ))}
      </ul>
    </details>
  );
}
const S = "sbFilmScene";
const MAX_POSTAV = 3;

interface Panel {
  cislo: number;
  popis: string;
  typ?: string;
  kamera?: string;
  sekundy: number;
  repliky?: string;
  podani?: string;
  [k: string]: unknown;
}

interface Formular extends ZakladFormulare {
  scena: Record<string, unknown>;
  zdroj: string;
  list: Soubor | null;
  dej: string;
  scenar: string;
  nazev: string;
  postavy: Soubor[];
  cteni: { claudem: boolean; rozdily: string[]; modelem: Record<string, unknown> | null } | null;
  stitky: Record<string, string[]>;
  otiskPodkladu?: string;
}

const VYCHOZI: Formular = {
  ...ZAKLAD, scena: {}, zdroj: "STORYBOARD", list: null, dej: "", scenar: "", nazev: "", postavy: [], cteni: null, stitky: {},
};

const ZDROJE: Record<string, string> = { STORYBOARD: tk("Mám storyboard"), DEJ: tk("Vytvořit z děje"), SCENAR: tk("Storyboard + scénář") };
const MODELY: Record<string, string> = { TURBO: tk("Rychlé"), KVALITA: tk("Kvalitní"), TRIPLUSDVA: tk("Ostřejší (dva průchody)"), SINGULARITY: tk("Ostré HD") };
const POPIS_MODELU: Record<string, string> = {
  TURBO: tk("Rychlejší výpočet v běžné kvalitě."),
  KVALITA: tk("Pečlivější obraz i hlas za cenu delšího výpočtu."),
  TRIPLUSDVA: tk("Dva průchody: nejdřív hrubě, pak doladí — ostřejší, pomalejší."),
  SINGULARITY: tk("Nejdřív menší video, pak z něj dopočítá ostré HD."),
};
const POMERY: Record<string, string> = { NASIRKU: tk("Na šířku"), NAVYSKU: tk("Na výšku"), CTVEREC: tk("Čtverec") };

function idHlasu(kod: unknown): string {
  try {
    const j = JSON.parse(String(kod)) as { typ?: string; id?: string };
    return j.typ === "lib" ? (j.id ?? "") : "";
  } catch {
    return "";
  }
}

export function FormularFilmStoryboard({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const pk = usePredkrok();
  const nam = usePredkrok();
  const [namKlic, setNamKlic] = useState<string | null>(null);
  const titul = t(karta("SBFILM").title);

  const panely = (f.scena.panely as Panel[] | undefined) ?? [];
  const zadaniUseku = (f.scena.zadaniUseku as string[] | undefined) ?? [];
  const nalezy = (f.scena.nalezy as Nalez[] | undefined) ?? [];
  const hlasyMluvcich = (f.scena.hlasyMluvcich as Record<string, string> | undefined) ?? {};
  const modelReplik = (f.scena.modelReplik as Record<string, string> | undefined) ?? {};
  const hlasovyModel = s("hlasovyModel", "higgs");
  const dialogyHiggs = s("dialogyHiggs", false);
  const model = s("model", "TURBO");
  const pomer = s("pomer", "NASIRKU");
  const zDeje = f.zdroj === "DEJ";

  const repliky = useReplikyFilmu(f.scena, panely.length > 0);
  const seznamReplik = panely.length ? (repliky.data?.repliky ?? []) : [];
  const mluvci = panely.length ? (repliky.data?.mluvci ?? []) : [];
  const odhady = new Map((panely.length ? (repliky.data?.odhady ?? []) : []).map((o) => [o.panel, o]));
  const hlasKdo = (kdo: string) => idHlasu(Object.entries(hlasyMluvcich).find(([k]) => k.toLowerCase() === kdo.toLowerCase())?.[1]);

  const podklady = (): Record<string, unknown> => ({
    ...f.scena,
    zdroj: f.zdroj,
    storyboard: zDeje ? null : (f.list?.jmeno ?? null),
    dej: zDeje ? f.dej.trim() : String(f.scena.dej ?? ""),
    scenar: f.zdroj === "SCENAR" ? f.scenar.trim() : String(f.scena.scenar ?? ""),
    nazev: f.nazev.trim() || String(f.scena.nazev ?? ""),
    postavy: f.postavy.map((p) => ({ soubor: p.jmeno })),
    jmenaFotek: jmenaFotek(),
  });
  const jmenaFotek = (): Record<string, string> => {
    const stara = (f.scena.jmenaFotek as Record<string, string> | undefined) ?? {};
    return Object.fromEntries(f.postavy.map((p) => [p.jmeno, stara[p.jmeno] ?? ""]).filter(([, j]) => j.trim()));
  };
  const jmenoFotky = (jmeno: string) => ((f.scena.jmenaFotek as Record<string, string> | undefined) ?? {})[jmeno] ?? "";
  const duvodCteni = zDeje
    ? !f.dej.trim()
      ? t("Napiš děj filmu.")
      : !f.postavy.length
        ? t("Přidej aspoň jednu fotku postavy.")
        : null
    : !f.list
      ? t("Vyber list storyboardu.")
      : f.zdroj === "SCENAR" && !f.scenar.trim()
        ? t("Vlož scénář.")
        : null;

  const otiskPodkladu = JSON.stringify([
    f.zdroj,
    zDeje ? null : (f.list?.jmeno ?? null),
    zDeje ? f.dej.trim() : "",
    f.zdroj === "SCENAR" ? f.scenar.trim() : "",
    f.postavy.map((p) => p.jmeno),
  ]);
  const podkladyZmeneny = panely.length > 0 && f.otiskPodkladu !== undefined && f.otiskPodkladu !== otiskPodkladu;

  const precti = async () => {
    if (duvodCteni) return;
    const otisk = otiskPodkladu;
    if (zDeje) {
      const v = await pk.spust<{ sbFilmScene: Record<string, unknown> }>("navrh-zaberu", { sbFilmScene: podklady() });
      if (v) uprav({ scena: v.sbFilmScene, cteni: null, otiskPodkladu: otisk });
      return;
    }
    const v = await pk.spust<{ sbFilmScene: Record<string, unknown>; ctenoClaudem?: boolean; neshoda?: boolean; rozdily?: string[]; sbFilmSceneModelem?: Record<string, unknown> | null }>(
      "cteni",
      { sbFilmScene: podklady() },
    );
    if (v) uprav({ scena: v.sbFilmScene, cteni: v.neshoda ? { claudem: !!v.ctenoClaudem, rozdily: v.rozdily ?? [], modelem: v.sbFilmSceneModelem ?? null } : null, otiskPodkladu: otisk });
  };

  const upravPanely = (nove: Panel[]) => upravScenu({ panely: nove, zadaniUseku: [] });
  const upravPanel = (i: number, z: Partial<Panel>) => upravPanely(panely.map((p, j) => (j === i ? { ...p, ...z } : p)));

  const obsad = async () => {
    const v = await pk.spust<{ sbFilmScene: Record<string, unknown>; stitky?: Record<string, string[]> }>("obsadit-hlasy", { sbFilmScene: f.scena });
    if (v) uprav({ scena: v.sbFilmScene, stitky: v.stitky ?? {} });
  };
  const napisPrompty = async () => {
    const scena = f.scena;
    const v = await pk.spust<{ sbFilmScene: Record<string, unknown> }>("napsat-prompty", { sbFilmScene: scena, krokOd: 1 });
    if (!v) return;
    uprav((st) => {
      if (JSON.stringify(st.scena) === JSON.stringify(scena)) return { scena: v.sbFilmScene };
      if (JSON.stringify(st.scena.panely) !== JSON.stringify(scena.panely)) return {};
      return { scena: { ...st.scena, zadaniUseku: v.sbFilmScene.zadaniUseku, otiskZadani: v.sbFilmScene.otiskZadani, nalezy: v.sbFilmScene.nalezy } };
    });
  };

  const namluv = async (r: ReplikaFilmu) => {
    setNamKlic(r.klic);
    const scena = f.scena;
    const v = await nam.spust<{ sbFilmScene: Record<string, unknown>; klic: string; nahravka: Record<string, unknown> }>("namluvit", {
      sbFilmScene: scena,
      panel: r.panel,
      index: r.index,
    });
    setNamKlic(null);
    if (!v) return;
    uprav((st) => {
      const nahravky = { ...(st.scena.nahravky as Record<string, string> | undefined), [v.klic]: JSON.stringify(v.nahravka) };
      const stejne = JSON.stringify(st.scena.panely) === JSON.stringify(scena.panely);
      return { scena: { ...st.scena, nahravky, ...(stejne ? { zadaniUseku: v.sbFilmScene.zadaniUseku, otiskZadani: v.sbFilmScene.otiskZadani } : {}) } };
    });
  };

  const replikyBezHlasu = dialogyHiggs && mluvci.some((m) => !hlasKdo(m));
  const duvod = !panely.length
    ? t("Nejdřív přečti storyboard nebo navrhni záběry (krok 2).")
    : podkladyZmeneny
      ? t("Podklady se změnily. Přečti je znovu (krok 2), ať film sedí k novým.")
      : pk.bezi || nam.bezi
        ? t("Počkej, až doběhne rozpracovaný krok.")
    : !zadaniUseku.length
      ? t("Nech napsat zadání úseků (krok 4).")
      : replikyBezHlasu
        ? t("Vyber hlas každé postavě, nebo vypni namlouvání hlasy z knihovny.")
        : !popis.data
          ? popis.isError
            ? (popis.error as Error).message
            : t("Načítá se nabídka…")
          : null;

  const duvodFilmu = useDuvodComfy() ?? duvod;
  const odesli = () => {
    if (duvodFilmu || odeslani.isPending) return;
    const scena = f.scena;
    const obrazky = [...(zDeje || !f.list ? [] : [f.list.jmeno]), ...f.postavy.map((p) => p.jmeno)];
    const nazev = String(scena.nazev ?? "") || f.nazev.trim();
    odeslani.mutate({
      telo: { karta: "SBFILM", zadani: { params: paramsBehu(f, { prompt: nazev || titul }), [S]: scena }, vstupy: { obrazky } },
      info: { zadani: nazev || titul, nazev: titul, pomer: t(POMERY[pomer] ?? pomer), cesta: karta("SBFILM").cesta },
    });
  };

  const prace = pk.bezi;
  const textPole = zDeje ? f.dej : f.zdroj === "SCENAR" ? f.scenar : f.nazev;
  const nastavText = (v: string) => uprav(zDeje ? { dej: v } : f.zdroj === "SCENAR" ? { scenar: v } : { nazev: v });

  return ramec({
    doNastaveni: false,
    souhrn: [titul, t(ZDROJE[f.zdroj] ?? f.zdroj), t(MODELY[model] ?? model), panely.length ? t("{n} panelů", { n: panely.length }) : null].filter(Boolean).join(" · "),
    pole: (
      <div className="grid gap-2.5">
            {                      }
            <div className="grid gap-3 rounded-2xl border border-obrys bg-plocha1 p-3">
              <span className="text-sm font-semibold text-hi">{t("1. Podklady")}</span>
              <div className="flex flex-wrap gap-1.5">
                {Object.keys(ZDROJE).map((z) => (
                  <Pilulka key={z} aktivni={f.zdroj === z} onClick={() => uprav({ zdroj: z })}>
                    {t(ZDROJE[z])}
                  </Pilulka>
                ))}
              </div>
              {!zDeje ? <SlotSouboru druh="obrazek" popisek={t("List storyboardu")} hodnota={f.list} onChange={(list) => uprav({ list })} /> : null}
              {zDeje || f.zdroj === "SCENAR" ? (
                <textarea
                  value={textPole}
                  onChange={(e) => nastavText(e.target.value)}
                  rows={5}
                  placeholder={zDeje ? t("Děj filmu — kdo, kde, co se stane, co kdo řekne") : t("Scénář k listu")}
                  aria-label={zDeje ? t("Děj filmu") : t("Scénář k listu")}
                  className="min-h-28 resize-y rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm leading-relaxed text-hi outline-none focus:border-primarni"
                />
              ) : (
                <input
                  value={f.nazev}
                  onChange={(e) => uprav({ nazev: e.target.value })}
                  placeholder={t("Název filmu (nepovinné)")}
                  aria-label={t("Název filmu (nepovinné)")}
                  className="rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi outline-none focus:border-primarni"
                />
              )}
            </div>
            <KrokBehu krok={krok} />
            {                              }
            <div className="grid gap-2 rounded-2xl border border-obrys bg-plocha1 p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-sm font-semibold text-hi">{zDeje ? t("2. Návrh záběrů z děje") : t("2. Přečíst storyboard")}</span>
                <button
                  type="button"
                  onClick={() => void precti()}
                  disabled={!!duvodCteni || !!prace}
                  title={duvodCteni ?? undefined}
                  className="inline-flex items-center gap-1.5 rounded-full border border-primarni/60 px-3 py-1.5 text-xs font-semibold text-hi hover:bg-primarni/10 disabled:cursor-not-allowed disabled:opacity-40"
                >
                  {prace === "cteni" || prace === "navrh-zaberu" ? <Loader2 size={14} className="animate-spin" /> : <BookOpen size={14} />}
                  {panely.length ? (zDeje ? t("Navrhnout znovu") : t("Přečíst znovu")) : zDeje ? t("Navrhnout záběry") : t("Přečíst storyboard")}
                </button>
              </div>
              {duvodCteni ? <div className="text-xs text-low">{duvodCteni}</div> : null}
              <StavPredkroku pracuje={!!prace} poznamka={pk.uloha?.poznamka} claudeZprava={pk.uloha?.claudeZprava} onZrusit={pk.zrus} />
              <Chyba text={pk.chyba} />
              {f.cteni ? (
                <div className="grid gap-1.5 rounded-xl border border-varovani/50 p-2 text-xs text-mid">
                  <span>{t("Čtení se liší od čtení druhým modelem:")}</span>
                  <ul className="list-disc pl-4">
                    {f.cteni.rozdily.map((r) => (
                      <li key={r}>{r}</li>
                    ))}
                  </ul>
                  {f.cteni.modelem ? (
                    <button type="button" className="justify-self-start text-akcent hover:underline" onClick={() => uprav({ scena: f.cteni!.modelem!, cteni: null })}>
                      {t("Použít čtení modelem")}
                    </button>
                  ) : null}
                </div>
              ) : null}
            </div>

            {            }
            {panely.length ? (
              <div className="grid gap-2">
                {panely.map((p, i) => (
                  <div key={`${p.cislo}-${i}`} className="grid gap-1.5 rounded-2xl border border-obrys bg-plocha1 p-3">
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-sm font-semibold text-hi">
                        {t("Panel {n}", { n: p.cislo })}
                        {p.typ ? <span className="ml-2 text-xs font-normal text-low">{[p.typ, p.kamera].filter(Boolean).join(" · ")}</span> : null}
                      </span>
                      <span className="flex items-center gap-2">
                        <input
                          type="number"
                          min={1}
                          max={15}
                          step={0.5}
                          value={p.sekundy}
                          onChange={(e) => upravPanel(i, { sekundy: Number(e.target.value) || p.sekundy })}
                          className="w-20 rounded-lg border border-obrys bg-plocha2 px-2 py-1 text-sm text-hi"
                          aria-label={t("Délka panelu (s)")}
                        />
                        <span className="text-xs text-low">s</span>
                        <button type="button" onClick={() => upravPanely(panely.filter((_, j) => j !== i))} className="text-low hover:text-varovani" aria-label={t("Smazat panel")}>
                          <Trash2 size={16} />
                        </button>
                      </span>
                    </div>
                    <textarea
                      value={p.popis}
                      onChange={(e) => upravPanel(i, { popis: e.target.value })}
                      className="min-h-14 resize-y rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi"
                      aria-label={t("Popis panelu")}
                    />
                    <input
                      value={p.repliky ?? ""}
                      onChange={(e) => upravPanel(i, { repliky: e.target.value })}
                      placeholder={t("Repliky: Eva: „…“; Tomáš: „…“")}
                      className="rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi"
                      aria-label={t("Repliky")}
                    />
                    <OdhadPanelu odhad={odhady.get(p.cislo)} />
                  </div>
                ))}
              </div>
            ) : null}

            {                             }
            {panely.length && mluvci.length ? (
              <div className="grid gap-2 rounded-2xl border border-obrys bg-plocha1 p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-hi">{t("3. Hlasy a repliky")}</span>
                  <button
                    type="button"
                    onClick={() => void obsad()}
                    disabled={!!prace}
                    className="inline-flex items-center gap-1.5 rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-mid hover:border-primarni/60 hover:text-hi disabled:opacity-40"
                  >
                    {prace === "obsadit-hlasy" ? <Loader2 size={14} className="animate-spin" /> : <Users size={14} />}
                    {t("Obsadit hlasy automaticky")}
                  </button>
                </div>
                <Prepinac zapnuto={dialogyHiggs} onChange={(v) => upravScenu({ dialogyHiggs: v })} popisek={t("Namluvit repliky hlasy z knihovny")} />
                {mluvci.map((m) => (
                  <div key={m} className="grid gap-1">
                    <VyberHlasu
                      popisek={m}
                      hlas={hlasKdo(m)}
                      onChange={(id, nazev) =>
                        upravScenu({ hlasyMluvcich: { ...hlasyMluvcich, [m]: id ? JSON.stringify({ typ: "lib", id, nazev }) : undefined } })
                      }
                    />
                    {f.stitky[m]?.length ? <span className="text-xs text-low">{f.stitky[m].join(" · ")}</span> : null}
                  </div>
                ))}
                {dialogyHiggs
                  ? seznamReplik.map((r) => {
                      const pi = panely.findIndex((p) => p.cislo === r.panel);
                      const podani = (panely[pi]?.podani ?? "").split(";");
                      const n = r.nahravka;
                      return (
                        <RadekRepliky
                          key={r.klic}
                          kdo={`${r.kdo} · ${t("panel {n}", { n: r.panel })}`}
                          text={r.text}
                          podani={r.podani}
                          onPodani={(v) => {
                            const nove = [...podani];
                            while (nove.length <= r.index) nove.push("");
                            nove[r.index] = v;
                            if (pi >= 0) upravPanel(pi, { podani: nove.join(";") });
                          }}
                          model={r.model}
                          onModel={(v) => upravScenu({ modelReplik: { ...modelReplik, [r.klic]: v } })}
                          nahravka={n ? { jmeno: n.jmeno, sekundy: n.sekundy, model: n.model, text: r.text, hlas: n.hlas, podani: r.podani, pokus: n.pokus } : null}
                          platna={r.platna}
                          onNamluvit={() => void namluv(r)}
                          pracuje={namKlic === r.klic}
                          poznamka={nam.uloha?.poznamka ?? null}
                          zablokovano={!!nam.bezi || repliky.isFetching}
                          duvod={hlasKdo(r.kdo) ? null : t("Vyber postavě hlas.")}
                        />
                      );
                    })
                  : null}
                {repliky.isError ? <Chyba text={(repliky.error as Error).message} /> : null}
                <Chyba text={nam.chyba} />
              </div>
            ) : null}

            {                     }
            {panely.length ? (
              <div className="grid gap-2 rounded-2xl border border-obrys bg-plocha1 p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-hi">{t("4. Prompty úseků")}</span>
                  <button
                    type="button"
                    onClick={() => void napisPrompty()}
                    disabled={!!prace}
                    className="inline-flex items-center gap-1.5 rounded-full border border-primarni/60 px-3 py-1.5 text-xs font-semibold text-hi hover:bg-primarni/10 disabled:opacity-40"
                  >
                    {prace === "napsat-prompty" ? <Loader2 size={14} className="animate-spin" /> : <Wand2 size={14} />}
                    {zadaniUseku.length ? t("Napsat zadání znovu") : t("Napsat zadání úseků")}
                  </button>
                </div>
                {zadaniUseku.map((z, i) => (
                  <label key={i} className="grid gap-1">
                    <span className="flex items-center gap-1.5 text-xs text-low">
                      <FileText size={14} /> {t("Úsek {n}", { n: i + 1 })}
                    </span>
                    <textarea
                      value={z}
                      onChange={(e) => upravScenu({ zadaniUseku: zadaniUseku.map((x, j) => (j === i ? e.target.value : x)) })}
                      className="min-h-28 resize-y rounded-xl border border-obrys bg-plocha2 px-3 py-2 font-kod text-xs text-hi"
                    />
                  </label>
                ))}
                <Upozorneni nalezy={nalezy} brani={nalezy.length > 0 && !zadaniUseku.length} />
              </div>
            ) : null}
            {                  }
            <div className="flex flex-wrap items-center justify-end gap-x-4 gap-y-3 rounded-karta border border-obrys-silny bg-plocha1 p-3 pl-5">
              <span className="min-w-0 flex-1 text-[15px] font-semibold text-hi">{t("Film")}</span>
              {duvodFilmu ? <span className="basis-full text-[13px] leading-snug text-mid sm:order-none sm:basis-auto">{duvodFilmu}</span> : null}
              <button
                type="button"
                onClick={odesli}
                disabled={!!duvodFilmu || odeslani.isPending}
                title={duvodFilmu ?? undefined}
                className="cta-zvednute inline-flex h-12 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-6 text-[15px] font-bold transition-[filter,transform,box-shadow]"
              >
                <Clapperboard size={18} />
                {odeslani.isPending ? t("Odesílá se…") : t("Vygenerovat film")}
              </button>
            </div>
            <Chyba text={odeslani.isError ? (odeslani.error as Error).message : null} />
            {podPolem}
      </div>
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Postavy (fotky)")}>
          <RadaFotek fotky={f.postavy} onChange={(postavy) => uprav({ postavy })} max={MAX_POSTAV} popisek={t("Postava")} />
          {f.postavy.map((p, i) => (
            <input
              key={p.jmeno}
              value={jmenoFotky(p.jmeno)}
              onChange={(e) => upravScenu({ jmenaFotek: { ...(f.scena.jmenaFotek as Record<string, string> | undefined), [p.jmeno]: e.target.value } })}
              placeholder={t("Kdo je na fotce {n} (jméno postavy)", { n: i + 1 })}
              className="rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi"
              aria-label={t("Kdo je na fotce {n}", { n: i + 1 })}
            />
          ))}
        </Sekce>
        <Sekce nazev={t("Rychlost a kvalita")}>
          <VyberModelu popisek={t("Rychlost a kvalita")} modely={podleRychlosti(vyctyAZvolena(popis.data, S, "model")).map((id) => ({ id, title: t(MODELY[id] ?? id), popis: POPIS_MODELU[id] ? t(POPIS_MODELU[id]) : undefined }))} zvoleny={model} onChange={(h) => upravScenu({ model: h })} />
        </Sekce>
        <Sekce nazev={t("Tvar obrazu")}>
          <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "pomer")} zvolena={pomer} popisky={POMERY} onChange={(h) => upravScenu({ pomer: h })} />
        </Sekce>
        <Sekce nazev={t("Hlas")}>
          <VyberModeluHlasu model={hlasovyModel} onChange={(m) => upravScenu({ hlasovyModel: m })} />
          <Prepinac zapnuto={s("zamcenaStopa", false)} onChange={(v) => upravScenu({ zamcenaStopa: v })} popisek={t("Zamknout zvukovou stopu")} />
          <p className="text-xs text-low">{t("Namluvené repliky zůstanou beze změny a video se jim přizpůsobí.")}</p>
        </Sekce>
        <Pokrocile souhrn={f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`}>
          <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
        </Pokrocile>
      </>
    ),
  });
}

const sekundy = (s: number) => s.toLocaleString(lokal(), { minimumFractionDigits: 1, maximumFractionDigits: 1 });

function OdhadPanelu({ odhad: o }: { odhad: OdhadReci | undefined }) {
  if (!o) return null;
  const replika = o.replika.length > 30 ? `${o.replika.slice(0, 30).trimEnd()}…` : o.replika;
  const duvod =
    o.problem === "usek"
      ? o.replika_s > o.max_repliky_s + 0.01
        ? t("Replika „{replika}“ má asi {rec} s řeči, do jednoho úseku se vejde nejvýš {max} s. Zkrať ji, nebo ji rozděl na dvě.", { replika, rec: sekundy(o.replika_s), max: sekundy(o.max_repliky_s) })
        : t("Řeč panelu má asi {rec} s a do jednoho úseku se nevejde. Rozděl repliky do dvou panelů.", { rec: sekundy(o.rec_s) })
      : o.problem === "panel"
        ? t("Řeč zabere asi {rec} s, panel má jen {panel} s. Prodluž panel, nebo repliky zkrať.", { rec: sekundy(o.potreba_s), panel: sekundy(o.panel_s) })
        : null;
  return (
    <div className={`grid gap-0.5 text-xs ${duvod ? "text-chyba" : "text-low"}`}>
      <span className={duvod ? "font-semibold" : undefined}>
        {o.namluveno ? t("Řeč {rec} s (namluveno)", { rec: sekundy(o.rec_s) }) : t("Řeč asi {rec} s", { rec: sekundy(o.rec_s) })}
      </span>
      {duvod ? <span role="alert">{duvod}</span> : null}
    </div>
  );
}
