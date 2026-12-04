import { Pokrocile, Sekce } from "./formular";
import { DveLory, VyberPilulek, type VolbaLory } from "./vyber";
import { VolbaSeedu } from "./volby";
import { t, tk } from "../i18n";

export type Velikost = "MP4" | "MP9" | "MP16";
export type Panely = "P4" | "P6" | "P9" | "P12" | "P16";
export type TvarPanelu = "NASIRKU" | "NAVYSKU" | "CTVEREC";

export interface VolbyH3 {
  aspect: string;
  velikost: Velikost;
  panely: Panely;
  tvarPanelu: TvarPanelu;
  loras: VolbaLory[];
  nahodnySeed: boolean;
  seed: number;
}

export const VYCHOZI_H3: VolbyH3 = { aspect: "SQUARE_1_1", velikost: "MP4", panely: "P9", tvarPanelu: "NASIRKU", loras: [], nahodnySeed: true, seed: 42 };

const POMERY = ["SQUARE_1_1", "LANDSCAPE_4_3", "PORTRAIT_3_4", "LANDSCAPE_3_2", "PORTRAIT_2_3", "LANDSCAPE_16_9", "PORTRAIT_9_16", "ULTRAWIDE_21_9"];
const VELIKOSTI: { id: Velikost; mpx: number }[] = [
  { id: "MP4", mpx: 4 },
  { id: "MP9", mpx: 9 },
  { id: "MP16", mpx: 16 },
];
const PANELY: { id: Panely; sloupcu: number; radku: number }[] = [
  { id: "P4", sloupcu: 2, radku: 2 },
  { id: "P6", sloupcu: 3, radku: 2 },
  { id: "P9", sloupcu: 3, radku: 3 },
  { id: "P12", sloupcu: 4, radku: 3 },
  { id: "P16", sloupcu: 4, radku: 4 },
];
const TVARY: { id: TvarPanelu; nazev: string; w: number; h: number }[] = [
  { id: "NASIRKU", nazev: tk("Na šířku"), w: 16, h: 9 },
  { id: "NAVYSKU", nazev: tk("Na výšku"), w: 9, h: 16 },
  { id: "CTVEREC", nazev: tk("Čtverec"), w: 1, h: 1 },
];

const stranyAspektu = (a: string) => {
  const m = /_(\d+)_(\d+)$/.exec(a);
  return m ? [Number(m[1]), Number(m[2])] : [1, 1];
};

const na32 = (x: number) => Math.round(x / 32) * 32;

function spocitej(w: number, h: number, mpx: number): [number, number] {
  const k = Math.sqrt((mpx * 1024 * 1024) / (w * h));

  return [na32(w * k), na32(h * k)];
}

export function rozmeryH3(v: VolbyH3, storyboard: boolean): [number, number] {
  if (storyboard) {
    const p = PANELY.find((x) => x.id === v.panely) ?? PANELY[2];
    const tvar = TVARY.find((x) => x.id === v.tvarPanelu) ?? TVARY[0];
    return spocitej(p.sloupcu * tvar.w, p.radku * tvar.h, Math.min(16, Math.max(9, p.sloupcu * p.radku)));
  }
  const [w, h] = stranyAspektu(v.aspect);
  return spocitej(w, h, VELIKOSTI.find((x) => x.id === v.velikost)?.mpx ?? 4);
}

export const pocetPanelu = (v: VolbyH3) => {
  const p = PANELY.find((x) => x.id === v.panely) ?? PANELY[2];
  return p.sloupcu * p.radku;
};

export function sceneH3(v: VolbyH3, o: { storyboard: boolean; prompt: string; dej: string; vylepsit: boolean }) {
  return {
    fotky: [],
    prompt: o.prompt,
    dej: o.dej,
    aspect: POMERY.includes(v.aspect) ? v.aspect : "SQUARE_1_1",
    velikost: v.velikost,
    nahodnySeed: v.nahodnySeed,
    seed: Math.max(0, Math.floor(v.seed)),
    rezim: o.storyboard ? "STORYBOARD" : "OBRAZEK",
    panely: v.panely,
    tvarPanelu: v.tvarPanelu,
    loras: v.loras.filter((l, i, vse) => l.name && l.strength > 0 && vse.findIndex((x) => x.name === l.name) === i).slice(0, 2),
    vylepsit: o.vylepsit,
  };
}

export function VolbyH3Image({
  v,
  uprav,
  storyboard,
  nabidkaLor,
}: {
  v: VolbyH3;
  uprav: (z: Partial<VolbyH3>) => void;
  storyboard: boolean;
  nabidkaLor: string[];
}) {
  const [w, h] = rozmeryH3(v, storyboard);
  return (
    <>
      <Sekce nazev={t("LoRA")}>
        <DveLory model="MiniMax H3 Image" nabidka={nabidkaLor} lory={v.loras} onChange={(loras) => uprav({ loras })} vychoziSila={1} />
      </Sekce>
      <Sekce nazev={t("Rozlišení")} vpravo={<span className="text-sm font-semibold tabular-nums text-akcent">{`${w}×${h}`}</span>}>
        {storyboard ? (
          <>
            <span className="text-sm text-mid">{t("Počet panelů")}</span>
            <VyberPilulek moznosti={PANELY.map((p) => ({ id: p.id, nazev: `${p.sloupcu * p.radku} (${p.sloupcu}×${p.radku})` }))} zvolena={v.panely} onChange={(panely) => uprav({ panely })} />
            <span className="text-sm text-mid">{t("Tvar panelu")}</span>
            <VyberPilulek moznosti={TVARY.map((x) => ({ id: x.id, nazev: t(x.nazev) }))} zvolena={v.tvarPanelu} onChange={(tvarPanelu) => uprav({ tvarPanelu })} />
          </>
        ) : (
          <>
            <span className="text-sm text-mid">{t("Poměr stran")}</span>
            <VyberPilulek moznosti={POMERY.map((a) => ({ id: a, nazev: stranyAspektu(a).join(":") }))} zvolena={v.aspect} onChange={(aspect) => uprav({ aspect })} />
            <span className="text-sm text-mid">{t("Velikost")}</span>
            <VyberPilulek moznosti={VELIKOSTI.map((x) => ({ id: x.id, nazev: `${x.mpx} Mpx` }))} zvolena={v.velikost} onChange={(velikost) => uprav({ velikost })} />
          </>
        )}
      </Sekce>
      <Pokrocile souhrn={v.nahodnySeed ? t("seed náhodný") : `seed ${v.seed}`}>
        <VolbaSeedu
          nahodny={v.nahodnySeed}
          seed={v.seed}
          onChange={(z) => uprav({ ...(z.seedNahodny !== undefined ? { nahodnySeed: z.seedNahodny } : {}), ...(z.seed !== undefined ? { seed: z.seed } : {}) })}
        />
      </Pokrocile>
    </>
  );
}
