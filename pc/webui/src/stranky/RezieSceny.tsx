import { useRef, useState, type PointerEvent as ReactPointerEvent, type ReactNode } from "react";
import { Clapperboard, Plus, Trash2 } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { Pokrocile, PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, SlotSouboru, ZAKLAD, paramsBehu, useKartaBehu, type Soubor, type ZakladFormulare } from "../ui/beh";
import { upravPrevis } from "../api/predkroky";
import type { SadaPrevis } from "../api/beh";
import { VolbaSeedu } from "../ui/volby";
import { karta } from "../karty/karty";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.previs";
const S = "previsScene";
const MAX_POSTAV = 3;
const MIN_S = 5;
const MAX_S = 15;

interface Kus {
  id: number;
  nazevCs: string;
  tvar: string;
  x: number;
  y: number;
  sx: number;
  sy: number;
  rot?: number;
  konstrukce?: boolean;
  [k: string]: unknown;
}
interface Postava {
  startX: number;
  startY: number;
  cilX: number;
  cilY: number;
  akce: string;
  vyska: string;
  divaSe: number;
  jmeno: string;
  fotka: Soubor | null;
}
interface Kamera {
  x: number;
  y: number;
  vyska: string;
  ohnisko: number;
  zaber: string;
  na: number;
  pohyb: string;
  mira: number;
}

interface Formular extends ZakladFormulare {
  sada: string;
  kusy: Kus[] | null;
  sablona: string | null;
  popis: string;
  postavy: Postava[];
  kamera: Kamera | null;
  sekundy: number;
  naVysku: boolean;
  rychle: boolean;
}

const VYCHOZI: Formular = { ...ZAKLAD, sada: "OBYVAK", kusy: null, sablona: null, popis: "", postavy: [], kamera: null, sekundy: 6, naVysku: false, rychle: true };

const SADY: Record<string, string> = {
  OBYVAK: tk("Obývák"), KANCELAR: tk("Kancelář"), KUCHYN: tk("Kuchyň"), KAVARNA: tk("Kavárna"), STUDIO: tk("Studio"), ULICE: tk("Ulice"), LES: tk("Les"),
};
const SABLONY: Record<string, string> = {
  KE_KAMERE: tk("Jde ke kameře"), PRECHAZI: tk("Přechází záběr"), ODCHAZI: tk("Odchází"), PRIBEHNE: tk("Přiběhne"), DVA_MLUVI: tk("Dva mluví"), PRES_RAMENO: tk("Přes rameno"),
};
const OKRAJ_STENY = 0.3;
const AKCE: Record<string, string> = { STOJI: tk("Stojí"), JDE: tk("Jde"), BEZI: tk("Běží"), MLUVI: tk("Mluví") };
const VYSKY: Record<string, string> = { DITE: tk("Dítě"), DOSPELY: tk("Dospělý"), VYSOKY: tk("Vysoký") };
const ZABERY: Record<string, string> = { CELEK: tk("Celek"), POLOCELEK: tk("Polocelek"), DETAIL: tk("Detail"), PRES_RAMENO: tk("Přes rameno") };
const VYSKY_KAMERY: Record<string, string> = { ZABI: tk("Podhled"), OCNI: tk("Oči"), NADHLED: tk("Nadhled") };
const POHYBY: Record<string, string> = { STATICKA: tk("Statická"), NAJEZD: tk("Nájezd"), ODJEZD: tk("Odjezd"), JIZDA: tk("Jízda"), SLEDUJE: tk("Sleduje") };
const S_MIROU = new Set(["NAJEZD", "ODJEZD", "JIZDA"]);
const OBJEKTIVY = [24, 35, 50, 85];
const OBJEKTIVY_NAZVY: Record<number, string> = {
  24: tk("Široký pohled"),
  35: tk("Běžný pohled"),
  50: tk("Jako oko"),
  85: tk("Přiblížený, rozmazané pozadí"),
};

function omezNaSadu(sada: SadaPrevis, x: number, y: number) {
  const r = sada.interier
    ? { xOd: -sada.sirka / 2 + OKRAJ_STENY, xDo: sada.sirka / 2 - OKRAJ_STENY, yOd: -sada.hloubka / 2 + OKRAJ_STENY, yDo: sada.hloubka / 2 - OKRAJ_STENY }
    : sada.rozsah;
  return { x: Math.min(r.xDo, Math.max(r.xOd, x)), y: Math.min(r.yDo, Math.max(r.yOd, y)) };
}

function Volby({ hodnoty, zvolena, onChange }: { hodnoty: Record<string, string>; zvolena: string; onChange: (h: string) => void }) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {Object.keys(hodnoty).map((h) => (
        <Pilulka key={h} aktivni={zvolena === h} onClick={() => onChange(h)}>
          {t(hodnoty[h])}
        </Pilulka>
      ))}
    </div>
  );
}

type Tah = { co: "start" | "cil"; i: number } | { co: "kamera" } | null;

function Pudorys({ sada, kusy, postavy, kamera, onPostava, onKamera }: {
  sada: SadaPrevis;
  kusy: Kus[];
  postavy: Postava[];
  kamera: Kamera;
  onPostava: (i: number, z: Partial<Postava>) => void;
  onKamera: (z: Partial<Kamera>) => void;
}) {
  const svg = useRef<SVGSVGElement>(null);
  const [tah, setTah] = useState<Tah>(null);
  const { xOd, xDo, yOd, yDo } = sada.rozsah;
  const naMetry = (e: ReactPointerEvent) => {
    const r = svg.current!.getBoundingClientRect();
    const x = xOd + ((e.clientX - r.left) / r.width) * (xDo - xOd);
    const y = yDo - ((e.clientY - r.top) / r.height) * (yDo - yOd);
    return omezNaSadu(sada, x, y);
  };
  const pohyb = (e: ReactPointerEvent) => {
    if (!tah) return;
    const { x, y } = naMetry(e);
    if (tah.co === "kamera") onKamera({ x, y });
    else if (tah.co === "start") onPostava(tah.i, { startX: x, startY: y });
    else onPostava(tah.i, { cilX: x, cilY: y });
  };
  const chyt = (t0: Tah) => (e: ReactPointerEvent) => {
    e.stopPropagation();
    (e.currentTarget as Element).setPointerCapture?.(e.pointerId);
    setTah(t0);
  };
  const cile = postavy[kamera.na] ? [postavy[kamera.na]] : postavy;
  const cil = cile.length ? { startX: cile.reduce((a, p) => a + p.startX, 0) / cile.length, startY: cile.reduce((a, p) => a + p.startY, 0) / cile.length } : null;
  const smer = cil ? Math.atan2(cil.startY - kamera.y, cil.startX - kamera.x) : Math.PI / 2;
  return (
    <svg
      ref={svg}
      viewBox={`${xOd} ${-yDo} ${xDo - xOd} ${yDo - yOd}`}
      className="mx-auto w-full max-w-2xl touch-none rounded-2xl border border-obrys bg-plocha2"
      style={{ aspectRatio: `${xDo - xOd} / ${yDo - yOd}` }}
      onPointerMove={pohyb}
      onPointerUp={() => setTah(null)}
      onPointerLeave={() => setTah(null)}
      role="img"
      aria-label={t("Půdorys scény")}
    >
      {sada.interier ? (
        <rect x={-sada.sirka / 2} y={-sada.hloubka / 2} width={sada.sirka} height={sada.hloubka} className="fill-plocha1 stroke-obrys" strokeWidth={0.04} />
      ) : null}
      {kusy
        .filter((k) => !k.konstrukce)
        .map((k) => (
          <g key={k.id} transform={`translate(${k.x} ${-k.y}) rotate(${-(k.rot ?? 0)})`}>
            {k.tvar === "VALEC" ? (
              <ellipse rx={k.sx / 2} ry={k.sy / 2} className="fill-obrys/40 stroke-obrys" strokeWidth={0.02} />
            ) : (
              <rect x={-k.sx / 2} y={-k.sy / 2} width={k.sx} height={k.sy} className="fill-obrys/40 stroke-obrys" strokeWidth={0.02} />
            )}
            <text y={0.05} textAnchor="middle" fontSize={0.15} className="pointer-events-none fill-low">
              {t(k.nazevCs)}
            </text>
          </g>
        ))}
      {postavy.map((p, i) => (
        <g key={i}>
          <line x1={p.startX} y1={-p.startY} x2={p.cilX} y2={-p.cilY} className="stroke-primarni" strokeWidth={0.04} strokeDasharray="0.12 0.08" />
          <circle cx={p.cilX} cy={-p.cilY} r={0.16} className="cursor-grab fill-plocha1 stroke-primarni" strokeWidth={0.05} onPointerDown={chyt({ co: "cil", i })} />
          <circle cx={p.startX} cy={-p.startY} r={0.22} className="cursor-grab fill-primarni" onPointerDown={chyt({ co: "start", i })} />
          <text x={p.startX} y={-p.startY + 0.08} textAnchor="middle" fontSize={0.22} className="pointer-events-none fill-na-akcentu font-semibold">
            {i + 1}
          </text>
        </g>
      ))}
      <g transform={`translate(${kamera.x} ${-kamera.y}) rotate(${(-smer * 180) / Math.PI})`} className="cursor-grab" onPointerDown={chyt({ co: "kamera" })}>
        <polygon points="0.32,0 -0.18,0.2 -0.18,-0.2" className="fill-akcent" />
      </g>
    </svg>
  );
}

export function FormularRezieSceny({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const titul = t(karta("PREVIS").title);
  const vychozi = (popis.data?.sceny?.[S]?.vychozi ?? null) as { kusy?: Kus[]; kamera?: Kamera } | null;
  const sady = popis.data?.nabidky?.previs?.sady ?? [];
  const sablony = popis.data?.nabidky?.previs?.sablony ?? [];
  const sada = sady.find((x) => x.id === f.sada) ?? sady[0];
  const kusy = f.kusy ?? ((sada?.nabytek as Kus[] | undefined) ?? vychozi?.kusy ?? []);
  const kamera: Kamera = f.kamera ?? vychozi?.kamera ?? { x: 0, y: -2, vyska: "OCNI", ohnisko: 35, zaber: "POLOCELEK", na: 0, pohyb: "STATICKA", mira: 0.5 };
  const [meni, setMeni] = useState(false);
  const [chybaRezie, setChybaRezie] = useState<string | null>(null);
  const upravKameru = (z: Partial<Kamera>) => uprav((st) => ({ kamera: { ...(st.kamera ?? kamera), ...z } }));
  const upravPostavu = (i: number, z: Partial<Postava>) => uprav((st) => ({ postavy: st.postavy.map((p, j) => (j === i ? { ...p, ...z } : p)) }));

  const zmenAkci = (i: number, akce: string) =>
    uprav((st) => ({
      postavy: st.postavy.map((p, j) => {
        if (j !== i) return p;
        if (akce !== "JDE" && akce !== "BEZI") return { ...p, akce, cilX: p.startX, cilY: p.startY };
        if (Math.hypot(p.cilX - p.startX, p.cilY - p.startY) > 0.05) return { ...p, akce };
        const omez = (x: number) => (sada ? omezNaSadu(sada, x, p.startY) : { x, y: p.startY });
        const vpravo = omez(p.startX + 2.5);
        const cil = Math.abs(vpravo.x - p.startX) > 0.5 ? vpravo : omez(p.startX - 2.5);
        return { ...p, akce, cilX: cil.x, cilY: cil.y };
      }),
    }));
  const zmenPohyb = (pohyb: string) =>
    upravKameru({ pohyb, mira: pohyb === "JIZDA" ? (kamera.mira >= -1 && kamera.mira <= 1 && kamera.mira !== 0 ? kamera.mira : 0.5) : Math.min(1, Math.max(0.1, kamera.mira)) });
  const jizda = kamera.pohyb === "JIZDA";
  const zabery = Object.fromEntries(Object.entries(ZABERY).filter(([id]) => id !== "PRES_RAMENO" || f.postavy.length >= 2));
  const presRameno = kamera.zaber === "PRES_RAMENO";

  const pridej = () =>
    uprav((st) => {
      const x = Math.min(2, -1 + st.postavy.length * 1);
      return { postavy: [...st.postavy, { startX: x, startY: 0, cilX: x, cilY: 0, akce: "STOJI", vyska: "DOSPELY", divaSe: -1, jmeno: "", fotka: null }] };
    });

  const scenaJadra = () => ({
    sada: sada?.id ?? f.sada,
    kusy,
    postavy: f.postavy.map((p) => ({
      startX: p.startX, startY: p.startY, cilX: p.cilX, cilY: p.cilY, akce: p.akce, vyska: p.vyska, divaSe: p.divaSe,
      jmeno: p.jmeno.trim(), fotka: p.fotka?.jmeno ?? null,
    })),
    kamera,
    sablona: f.sablona,
    sekundy: f.sekundy,
    naVysku: f.naVysku,
    popis: f.popis.trim(),
    rychle: f.rychle,
  });

  const zmen = async (zmena: { sada?: string; sablona?: string }) => {
    setMeni(true);
    setChybaRezie(null);
    try {
      const v = (await upravPrevis(scenaJadra(), zmena)).previsScene as {
        sada: string; kusy: Kus[]; sablona: string | null; kamera: Kamera;
        postavy: { startX: number; startY: number; cilX: number; cilY: number; akce: string; vyska: string; divaSe: number }[];
      };
      uprav((st) => ({
        sada: v.sada,
        kusy: v.kusy,
        sablona: v.sablona,
        kamera: v.kamera,
        postavy: v.postavy.map((p, i) => ({
          startX: p.startX, startY: p.startY, cilX: p.cilX, cilY: p.cilY, akce: p.akce, vyska: p.vyska, divaSe: p.divaSe,
          jmeno: st.postavy[i]?.jmeno ?? "", fotka: st.postavy[i]?.fotka ?? null,
        })),
      }));
    } catch (e) {
      setChybaRezie((e as Error).message);
    } finally {
      setMeni(false);
    }
  };

  const duvod = !f.postavy.length
    ? t("Přidej aspoň jednu postavu.")
    : !popis.data
      ? popis.isError
        ? (popis.error as Error).message
        : t("Načítá se nabídka…")
      : !sada
        ? t("Jádro nedalo sady Režie scény — aktualizuj jádro.")
        : meni
          ? t("Počkej, než se scéna přestaví.")
          : null;

  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    const scena = scenaJadra();
    odeslani.mutate({
      telo: {
        karta: "PREVIS",
        zadani: { params: paramsBehu(f, { prompt: f.popis.trim() }), [S]: scena },
        vstupy: { obrazky: f.postavy.flatMap((p) => (p.fotka ? [p.fotka.jmeno] : [])) },
      },
      info: { zadani: f.popis.trim() || titul, nazev: titul, pomer: f.naVysku ? t("Na výšku") : t("Na šířku"), sekundy: f.sekundy, cesta: karta("PREVIS").cesta },
    });
  };

  return ramec({
    doNastaveni: !f.postavy.length,
    souhrn: [titul, t("{n} postav", { n: f.postavy.length }), t(ZABERY[kamera.zaber] ?? kamera.zaber), `${f.sekundy} s`].join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.popis}
        onChange={(v) => uprav({ popis: v })}
        onOdeslat={odesli}
        placeholder={t("Co se ve scéně děje (nepovinné)")}
        popisek={t("Vygenerovat video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        volitelne
        pod={
          <>
            <KrokBehu krok={krok} />
            <TlacitkoPrekladu pole={[{ text: f.popis, nastav: (v) => uprav({ popis: v }) }]} />
            {sada ? <Pudorys sada={sada} kusy={kusy} postavy={f.postavy} kamera={kamera} onPostava={upravPostavu} onKamera={upravKameru} /> : null}
            <div className="px-1 text-xs text-low">{t("Táhni postavu (●), její cíl (○) a kameru (▲).")}</div>
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Sada")}>
          <div className="flex flex-wrap gap-1.5">
            {sady.map((x) => (
              <Pilulka key={x.id} aktivni={x.id === sada?.id} onClick={() => !meni && x.id !== sada?.id && void zmen({ sada: x.id })}>
                {SADY[x.id] ? t(SADY[x.id]) : x.id}
              </Pilulka>
            ))}
          </div>
          {sada ? <div className="text-xs text-low">{sada.interier ? `${sada.sirka} × ${sada.hloubka} m` : t("Venku")}</div> : null}
        </Sekce>
        {sablony.length ? (
          <Sekce nazev={t("Šablona záběru")}>
            <div className="flex flex-wrap gap-1.5">
              {sablony.map((x) => (
                <Pilulka key={x.id} aktivni={x.id === f.sablona} onClick={() => !meni && void zmen({ sablona: x.id })}>
                  {SABLONY[x.id] ? t(SABLONY[x.id]) : x.id}
                </Pilulka>
              ))}
            </div>
            <div className="text-xs text-low">{t("Rozestaví postavy a kameru; fotky a jména postav zůstanou.")}</div>
          </Sekce>
        ) : null}
        <Chyba text={chybaRezie} />
        <Sekce nazev={t("Postavy")}>
          {f.postavy.map((p, i) => (
            <div key={i} className="grid gap-2 rounded-2xl border border-obrys p-3">
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold text-hi">{p.jmeno.trim() || t("Postava {n}", { n: i + 1 })}</span>
                <button
                  type="button"
                  className="text-low hover:text-varovani"
                  aria-label={t("Odebrat postavu")}
                  onClick={() => {
                    uprav((st) => ({
                      postavy: st.postavy.filter((_, j) => j !== i).map((x) => ({ ...x, divaSe: x.divaSe === i ? -1 : x.divaSe > i ? x.divaSe - 1 : x.divaSe })),
                    }));
                    if (kamera.na >= i && kamera.na > 0) upravKameru({ na: kamera.na - 1 });
                  }}
                >
                  <Trash2 size={16} />
                </button>
              </div>
              <input
                value={p.jmeno}
                onChange={(e) => upravPostavu(i, { jmeno: e.target.value })}
                placeholder={t("Jméno")}
                className="rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi"
                aria-label={t("Jméno")}
              />
              <SlotSouboru druh="obrazek" popisek={t("Fotka")} hodnota={p.fotka} onChange={(fotka) => upravPostavu(i, { fotka })} />
              <Volby hodnoty={AKCE} zvolena={p.akce} onChange={(akce) => zmenAkci(i, akce)} />
              {(p.akce === "JDE" || p.akce === "BEZI") && Math.hypot(p.cilX - p.startX, p.cilY - p.startY) <= 0.05 ? (
                <div className="text-xs text-varovani">{t("Posuň cíl chůze (prázdné kolečko v půdorysu).")}</div>
              ) : null}
              <Volby hodnoty={VYSKY} zvolena={p.vyska} onChange={(vyska) => upravPostavu(i, { vyska })} />
              {f.postavy.length > 1 ? (
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="text-xs text-low">{t("Dívá se na:")}</span>
                  <Pilulka aktivni={p.divaSe < 0} onClick={() => upravPostavu(i, { divaSe: -1 })}>
                    {t("Před sebe")}
                  </Pilulka>
                  {f.postavy.map((_, j) =>
                    j === i ? null : (
                      <Pilulka key={j} aktivni={p.divaSe === j} onClick={() => upravPostavu(i, { divaSe: j })}>
                        {t("Postava {n}", { n: j + 1 })}
                      </Pilulka>
                    ),
                  )}
                </div>
              ) : null}
            </div>
          ))}
          {f.postavy.length < MAX_POSTAV ? (
            <button
              type="button"
              onClick={pridej}
              className="inline-flex items-center gap-1.5 justify-self-start rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:border-primarni/60 hover:text-hi"
            >
              <Plus size={16} /> {t("Přidat postavu")}
            </button>
          ) : null}
        </Sekce>
        <Sekce nazev={t("Kamera")}>
          <Volby hodnoty={zabery} zvolena={kamera.zaber} onChange={(zaber) => upravKameru(zaber === "PRES_RAMENO" && !f.postavy[kamera.na] ? { zaber, na: 0 } : { zaber })} />
          <Volby hodnoty={VYSKY_KAMERY} zvolena={kamera.vyska} onChange={(vyska) => upravKameru({ vyska })} />
          <div className="flex flex-wrap gap-1.5">
            {OBJEKTIVY.map((o) => (
              <Pilulka key={o} aktivni={kamera.ohnisko === o} onClick={() => upravKameru({ ohnisko: o })}>
                {t(OBJEKTIVY_NAZVY[o])} ({o} mm)
              </Pilulka>
            ))}
          </div>
          {f.postavy.length > 1 ? (
            <div className="flex flex-wrap items-center gap-1.5">
              <span className="text-xs text-low">{t("Míří na:")}</span>
              {presRameno ? null : (
                <Pilulka aktivni={!f.postavy[kamera.na]} onClick={() => upravKameru({ na: -1 })}>
                  {t("Všichni")}
                </Pilulka>
              )}
              {f.postavy.map((_, j) => (
                <Pilulka key={j} aktivni={kamera.na === j} onClick={() => upravKameru({ na: j })}>
                  {t("Postava {n}", { n: j + 1 })}
                </Pilulka>
              ))}
            </div>
          ) : null}
          <Volby hodnoty={POHYBY} zvolena={kamera.pohyb} onChange={zmenPohyb} />
          {S_MIROU.has(kamera.pohyb) ? (
            <Posuvnik
              popisek={t("Míra pohybu")}
              hodnota={kamera.mira}
              min={jizda ? -1 : 0.1}
              max={1}
              krok={0.05}
              onChange={(mira) => upravKameru({ mira })}
              format={(v) => (jizda ? `${v < 0 ? "←" : "→"} ${(Math.abs(v) * 3).toFixed(1)} m` : `${Math.round(v * 100)} %`)}
            />
          ) : null}
        </Sekce>
        <Sekce nazev={t("Délka a tvar")}>
          <Posuvnik popisek={t("Délka")} hodnota={f.sekundy} min={MIN_S} max={MAX_S} krok={1} onChange={(sekundy) => uprav({ sekundy })} format={(v) => `${v.toFixed(0)} s`} />
          <div className="flex flex-wrap gap-1.5">
            <Pilulka aktivni={!f.naVysku} onClick={() => uprav({ naVysku: false })}>
              {t("Na šířku")}
            </Pilulka>
            <Pilulka aktivni={f.naVysku} onClick={() => uprav({ naVysku: true })}>
              {t("Na výšku")}
            </Pilulka>
          </div>
          <div className="flex flex-wrap gap-1.5">
            <Pilulka aktivni={f.rychle} onClick={() => uprav({ rychle: true })}>
              {t("Rychlé")}
            </Pilulka>
            <Pilulka aktivni={!f.rychle} onClick={() => uprav({ rychle: false })}>
              {t("Kvalitní")}
            </Pilulka>
          </div>
        </Sekce>
        <Pokrocile souhrn={f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`}>
          <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
        </Pokrocile>
      </>
    ),
  });
}
