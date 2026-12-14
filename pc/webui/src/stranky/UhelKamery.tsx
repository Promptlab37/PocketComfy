import { useRef, type KeyboardEvent as UdalostKlaves, type MouseEvent as UdalostMysi, type PointerEvent as UdalostUkazatele, type ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Camera } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Sekce, type CastiFormulare } from "../ui/formular";
import { PoleFotky, useFotky } from "../ui/Fotky";
import { t, tk } from "../i18n";

export const KLIC_UHEL = "pocketcomfy.uhel";

interface Formular {
  fotka: string;
  azimut: number;
  vyska: number;
  odstup: number;
}

const VYCHOZI: Formular = { fotka: "", azimut: 0, vyska: 1, odstup: 1 };

const AZIMUTY = [
  tk("zepředu"),
  tk("zprava zepředu"),
  tk("zprava"),
  tk("zprava zezadu"),
  tk("zezadu"),
  tk("zleva zezadu"),
  tk("zleva"),
  tk("zleva zepředu"),
];
const VYSKY = [tk("podhled"), tk("v úrovni očí"), tk("mírný nadhled"), tk("nadhled")];
const ODSTUPY = [tk("detail"), tk("polocelek"), tk("celek")];
const VYSKA_STUPNE = [-30, 0, 30, 60];
const ODSTUP_POMER = [0.42, 0.66, 0.92];

export const popisUhlu = (f: { azimut: number; vyska: number; odstup: number }) =>
  [t(AZIMUTY[f.azimut] ?? AZIMUTY[0]), t(VYSKY[f.vyska] ?? VYSKY[1]), t(ODSTUPY[f.odstup] ?? ODSTUPY[1])].join(", ");

const nejblizsi = (seznam: number[], hodnota: number) =>
  seznam.reduce((nej, v, i) => (Math.abs(v - hodnota) < Math.abs(seznam[nej] - hodnota) ? i : nej), 0);

const smerZUhlu = (stupne: number) => Math.round((((stupne % 360) + 360) % 360) / 45) % 8;

const naKruhu = (cx: number, cy: number, r: number, stupne: number) => {
  const rad = (stupne * Math.PI) / 180;
  return { x: cx + r * Math.sin(rad), y: cy + r * Math.cos(rad) };
};

function doSvg(e: { clientX: number; clientY: number; currentTarget: SVGSVGElement }) {
  const r = e.currentTarget.getBoundingClientRect();
  const vb = e.currentTarget.viewBox.baseVal;
  return { x: ((e.clientX - r.left) / r.width) * vb.width, y: ((e.clientY - r.top) / r.height) * vb.height, meritko: vb.width / r.width };
}

function useTah(kamera: () => { x: number; y: number }, onBod: (x: number, y: number) => void) {
  const tazeno = useRef<number | null>(null);
  return {
    onPointerDown: (e: UdalostUkazatele<SVGSVGElement>) => {
      const p = doSvg(e);
      const k = kamera();
      if (Math.hypot(p.x - k.x, p.y - k.y) <= 48 * p.meritko) {
        tazeno.current = e.pointerId;
        e.currentTarget.setPointerCapture(e.pointerId);
        e.preventDefault();
      }
    },
    onPointerMove: (e: UdalostUkazatele<SVGSVGElement>) => {
      if (tazeno.current !== e.pointerId) return;
      const p = doSvg(e);
      onBod(p.x, p.y);
    },
    onPointerUp: (e: UdalostUkazatele<SVGSVGElement>) => {
      if (tazeno.current === e.pointerId) tazeno.current = null;
    },
    onClick: (e: UdalostMysi<SVGSVGElement>) => {
      const p = doSvg(e);
      onBod(p.x, p.y);
    },
  };
}

const VELIKOST = 300;
const OKRAJ = 26;

function Pudorys({ smer, odstup, onZmena }: { smer: number; odstup: number; onZmena: (smer: number, odstup: number) => void }) {
  const c = VELIKOST / 2;
  const polomer = c - OKRAJ - 22;
  const kamera = naKruhu(c, c, polomer * ODSTUP_POMER[odstup], smer * 45);
  const zBodu = (x: number, y: number) => {
    const dx = x - c;
    const dy = y - c;
    const stupne = (Math.atan2(dx, dy) * 180) / Math.PI;
    const pomer = Math.min(1.2, Math.hypot(dx, dy) / polomer);
    onZmena(smerZUhlu(stupne), nejblizsi(ODSTUP_POMER, pomer));
  };
  const tah = useTah(() => kamera, zBodu);
  const r = 18;
  const klavesa = (e: UdalostKlaves<SVGSVGElement>) => {
    const zmena: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, 1], ArrowDown: [0, -1] };
    const z = zmena[e.key];
    if (!z) return;
    e.preventDefault();
    onZmena((smer + z[0] + 8) % 8, Math.min(ODSTUP_POMER.length - 1, Math.max(0, odstup + z[1])));
  };
  return (
    <svg
      viewBox={`0 0 ${VELIKOST} ${VELIKOST}`}
      className="mx-auto block w-full max-w-[300px] touch-pan-y select-none"
      role="group"
      tabIndex={0}
      aria-label={`${t("Kde má být kamera")}: ${t(AZIMUTY[smer])}, ${t(ODSTUPY[odstup])}. ${t("Šipkami změníš směr a vzdálenost.")}`}
      onKeyDown={klavesa}
      {...tah}
    >
      {ODSTUP_POMER.map((p, i) => (
        <circle key={p} cx={c} cy={c} r={polomer * p} fill="none" className={i === odstup ? "stroke-primarni" : "stroke-obrys"} strokeOpacity={i === odstup ? 0.55 : 1} strokeWidth={i === odstup ? 2.5 : 1} />
      ))}
      {AZIMUTY.map((_, i) => {
        const b = naKruhu(c, c, polomer, i * 45);
        return <line key={i} x1={c} y1={c} x2={b.x} y2={b.y} className={i === smer ? "stroke-primarni" : "stroke-obrys"} strokeOpacity={i === smer ? 0.35 : 0.6} strokeWidth={1} />;
      })}
      <circle cx={c} cy={c} r={r} className="fill-plocha2 stroke-mid" strokeWidth={1.5} />
      <path d={`M ${c - r * 0.45} ${c + r * 0.35} L ${c + r * 0.45} ${c + r * 0.35} L ${c} ${c + r * 1.05} Z`} className="fill-mid" />
      {AZIMUTY.map((nazev, i) => {
        const b = naKruhu(c, c, polomer + 16, i * 45);
        return (
          <text key={nazev} x={b.x} y={b.y} textAnchor="middle" dominantBaseline="middle" className={i === smer ? "fill-akcent font-semibold" : "fill-low"} fontSize={12}>
            {t(nazev)}
          </text>
        );
      })}
      <line x1={c} y1={c} x2={kamera.x} y2={kamera.y} className="stroke-primarni" strokeWidth={2} />
      <circle cx={kamera.x} cy={kamera.y} r={18} className="fill-primarni" fillOpacity={0.25} />
      <circle cx={kamera.x} cy={kamera.y} r={9} className="fill-primarni cursor-grab" />
      <circle cx={kamera.x} cy={kamera.y} r={4} className="fill-plocha1" />
    </svg>
  );
}

function Bokorys({ vyska, onZmena }: { vyska: number; onZmena: (vyska: number) => void }) {
  const w = 320;
  const h = 170;
  const zaklad = { x: 44, y: h - 44 };
  const zvednuti = 20;
  const delka = Math.min(w - 96, (zaklad.y - 46) / Math.sin((60 * Math.PI) / 180));
  const bodV = (stupne: number) => {
    const rad = (stupne * Math.PI) / 180;
    return { x: zaklad.x + delka * Math.cos(rad), y: zaklad.y - zvednuti - delka * Math.sin(rad) };
  };
  const kamera = bodV(VYSKA_STUPNE[vyska]);
  const tah = useTah(
    () => kamera,
    (x, y) => onZmena(nejblizsi(VYSKA_STUPNE, (Math.atan2(-(y - zaklad.y), Math.abs(x - zaklad.x)) * 180) / Math.PI)),
  );
  const klavesa = (e: UdalostKlaves<SVGSVGElement>) => {
    const krok = e.key === "ArrowUp" ? 1 : e.key === "ArrowDown" ? -1 : 0;
    if (!krok) return;
    e.preventDefault();
    onZmena(Math.min(VYSKA_STUPNE.length - 1, Math.max(0, vyska + krok)));
  };
  return (
    <svg
      viewBox={`0 0 ${w} ${h}`}
      className="block w-full max-w-[420px] touch-pan-y select-none"
      role="group"
      tabIndex={0}
      aria-label={`${t("Jak vysoko")}: ${t(VYSKY[vyska])}. ${t("Šipkami nahoru a dolů změníš výšku.")}`}
      onKeyDown={klavesa}
      {...tah}
    >
      <line x1={20} y1={zaklad.y} x2={w - 20} y2={zaklad.y} className="stroke-obrys" strokeWidth={1} />
      <circle cx={zaklad.x} cy={zaklad.y - 26} r={6} className="fill-mid" />
      <line x1={zaklad.x} y1={zaklad.y - 20} x2={zaklad.x} y2={zaklad.y} className="stroke-mid" strokeWidth={3} />
      {VYSKA_STUPNE.map((s, i) => {
        const b = bodV(s);
        return (
          <g key={s}>
            <line x1={zaklad.x} y1={zaklad.y - zvednuti} x2={b.x} y2={b.y} className={i === vyska ? "stroke-primarni" : "stroke-obrys"} strokeOpacity={i === vyska ? 0.4 : 0.7} strokeWidth={1} />
            {i !== vyska ? <circle cx={b.x} cy={b.y} r={5} className="fill-obrys" /> : null}
          </g>
        );
      })}
      <circle cx={kamera.x} cy={kamera.y} r={17} className="fill-primarni" fillOpacity={0.25} />
      <circle cx={kamera.x} cy={kamera.y} r={9} className="fill-primarni cursor-grab" />
      <circle cx={kamera.x} cy={kamera.y} r={4} className="fill-plocha1" />
      <text x={kamera.x} y={kamera.y - 22} textAnchor="middle" className="fill-akcent font-semibold" fontSize={12}>
        {t(VYSKY[vyska])}
      </text>
    </svg>
  );
}

function VolbaPolohy({ popisek, nazvy, hodnota, onChange }: { popisek: string; nazvy: string[]; hodnota: number; onChange: (v: number) => void }) {
  return (
    <label className="grid gap-1 text-sm">
      <span className="text-mid">{popisek}</span>
      <select value={hodnota} onChange={(e) => onChange(Number(e.target.value))} className="h-11 w-full rounded-polozka border border-obrys-silny bg-pozadi/60 px-3 text-sm text-hi outline-none transition-colors hover:border-low focus:border-primarni">
        {nazvy.map((n, i) => (
          <option key={n} value={i}>
            {t(n)}
          </option>
        ))}
      </select>
    </label>
  );
}

export function FormularUhelKamery({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_UHEL, VYCHOZI);
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "" })));
  const popis = popisUhlu(f);

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "ANGLE",
          zadani: { angleScene: { source: f.fotka, azimut: f.azimut, vyska: f.vyska, odstup: f.odstup } },
          vstupy: { obrazky: [f.fotka] },
        },
        { cesta: "/uhel-kamery", stitek: tk("Úhel kamery"), zadani: popis, modelTitle: "Qwen Image Edit 2511", pomer: "" },
        KLIC_UHEL,
        { ...f },
      ),
  });

  const duvod = !f.fotka ? t("Vyber fotku, ze které se má udělat jiný úhel.") : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn: popis,
    pole: (
      <PoleFotky
        fotka={f.fotka || null}
        api={fotky}
        onOdeslat={odesli}
        textVyber={t("Postava nebo předmět, na který se chceš podívat z jiné strany")}
        info={popis}
        popisek={t("Otočit pohled")}
        ikona={<Camera size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={podPolem}
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Kde má být kamera")}>
          <p className="text-xs text-low">{t("Táhni kamerou kolem objektu — blíž je detail, dál celek")}</p>
          <Pudorys smer={f.azimut} odstup={f.odstup} onZmena={(azimut, odstup) => uprav({ azimut, odstup })} />
          {                                                                    }
          <div className="grid gap-2 sm:grid-cols-2">
            <VolbaPolohy popisek={t("Směr")} nazvy={AZIMUTY} hodnota={f.azimut} onChange={(azimut) => uprav({ azimut })} />
            <VolbaPolohy popisek={t("Vzdálenost")} nazvy={ODSTUPY} hodnota={f.odstup} onChange={(odstup) => uprav({ odstup })} />
          </div>
        </Sekce>
        <Sekce nazev={t("Jak vysoko")}>
          <p className="text-xs text-low">{t("Táhni kamerou od podhledu po nadhled")}</p>
          <Bokorys vyska={f.vyska} onZmena={(vyska) => uprav({ vyska })} />
          <VolbaPolohy popisek={t("Výška")} nazvy={VYSKY} hodnota={f.vyska} onChange={(vyska) => uprav({ vyska })} />
          <p className="text-sm text-mid">{popis}</p>
        </Sekce>
      </>
    ),
  });
}
