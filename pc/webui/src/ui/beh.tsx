import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { FileAudio, FileVideo, ImagePlus, X } from "lucide-react";
import { hodnotyVyctu, odesliBeh, usePopisKaret, vychoziPole, type PopisKaret, type TeloBehu } from "../api/beh";
import { nahrajObrazek } from "../api/comfy";
import { predkrokAPockej } from "../api/predkroky";
import { nactiLory } from "../api/server";
import { loryProVideoH3 } from "./lory";
import { useFormular } from "../stav/formular";
import { Pilulka, Posuvnik, Prepinac, PopisekPole } from "./prvky";
import { Pokrocile, Sekce, VyberModelu } from "./formular";
import { EditorLor, VolbaSeedu } from "./volby";
import { t, tk } from "../i18n";

export { usePopisKaret };

export interface ZakladFormulare {
  params: Record<string, unknown>;
  seedNahodny: boolean;
  seed: number;
}

export const ZAKLAD: ZakladFormulare = { params: {}, seedNahodny: true, seed: 0 };

export function param<T>(popis: PopisKaret | undefined, f: ZakladFormulare, jmeno: string, nahradni: T): T {
  if (jmeno in f.params) return f.params[jmeno] as T;
  const v = vychoziPole(popis?.params, jmeno);
  return (v === undefined || v === null ? nahradni : v) as T;
}

export type Siroky<T> = T extends string ? string : T extends number ? number : T extends boolean ? boolean : T;

export function poleSceny<T>(popis: PopisKaret | undefined, scena: string, zmenene: Record<string, unknown>, jmeno: string, nahradni: T): Siroky<T> {
  if (jmeno in zmenene) return zmenene[jmeno] as Siroky<T>;
  const v = vychoziPole(popis?.sceny[scena], jmeno);
  return (v === undefined || v === null ? nahradni : v) as Siroky<T>;
}

export function paramsBehu(f: ZakladFormulare, navic: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    ...f.params,
    ...navic,
    randomSeed: f.seedNahodny,
    ...(f.seedNahodny ? {} : { seed: Math.max(0, Math.floor(f.seed)) }),
  };
}

export interface InfoUlohy {
  zadani: string;
  nazev: string;
  pomer: string;
  sekundy?: number;
  cesta: string;
}

const TEXT_BEH_ODESILAM = tk("Odesílám zadání jádru…");

export function useKartaBehu<T extends ZakladFormulare>(klic: string, vychozi: T) {
  const popis = usePopisKaret();
  const [f, uprav] = useFormular<T>(klic, vychozi);
  const [krok, setKrok] = useState<string | null>(null);
  const odeslani = useMutation({
    mutationFn: async ({ telo, info }: { telo: TeloBehu; info: InfoUlohy }) => {
      setKrok(TEXT_BEH_ODESILAM);
      return odesliBeh(
        telo,
        { cesta: info.cesta, zadani: info.zadani, modelTitle: info.nazev, pomer: info.pomer, sekundy: info.sekundy ?? 0 },
        klic,
        f as unknown as Record<string, unknown>,
      );
    },
    onSettled: () => setKrok(null),
  });
  const upravParams = (zmena: Record<string, unknown>) => uprav((s) => ({ params: { ...s.params, ...zmena } }) as Partial<T>);
  return { popis, f, uprav, upravParams, odeslani, krok };
}

export type DruhSouboru = "obrazek" | "video" | "zvuk";

export interface MetaSouboru {
  sekund: number;
  sirka: number;
  vyska: number;
  snimku: number;
  fps?: number;
  maZvuk?: boolean;
}

export interface Soubor {
  jmeno: string;
  nazev: string;
  meta: MetaSouboru | null;
}

function zmerMedia(s: File, druh: DruhSouboru): Promise<MetaSouboru | null> {
  if (druh === "obrazek") {
    return new Promise((hotovo) => {
      const img = new Image();
      const url = URL.createObjectURL(s);
      img.addEventListener("load", () => {
        hotovo({ sekund: 0, sirka: img.naturalWidth, vyska: img.naturalHeight, snimku: 0 });
        URL.revokeObjectURL(url);
      });
      img.addEventListener("error", () => {
        hotovo(null);
        URL.revokeObjectURL(url);
      });
      img.src = url;
    });
  }
  return new Promise((hotovo) => {
    const el = document.createElement(druh === "video" ? "video" : "audio");
    const url = URL.createObjectURL(s);
    el.preload = "metadata";
    el.addEventListener("loadedmetadata", () => {
      const v = el as HTMLVideoElement;
      const sekund = Number.isFinite(el.duration) ? el.duration : 0;
      hotovo({ sekund, sirka: v.videoWidth ?? 0, vyska: v.videoHeight ?? 0, snimku: Math.round(sekund * 30) });
      URL.revokeObjectURL(url);
    });
    el.addEventListener("error", () => {
      hotovo(null);
      URL.revokeObjectURL(url);
    });
    el.src = url;
  });
}

export async function zmerVideoNaPc(jmeno: string): Promise<MetaSouboru | null> {
  const lomitko = jmeno.lastIndexOf("/");
  try {
    const { vysledek } = await predkrokAPockej<{ sirka?: number; vyska?: number; fps?: number; snimku?: number; sekundy?: number; maZvuk?: boolean }>("video-info", {
      video: jmeno.slice(lomitko + 1),
      slozka: lomitko >= 0 ? jmeno.slice(0, lomitko) : "",
    });
    const sirka = Number(vysledek.sirka) || 0;
    const vyska = Number(vysledek.vyska) || 0;
    const snimku = Number(vysledek.snimku) || 0;
    if (sirka <= 0 || vyska <= 0 || snimku <= 0) return null;
    return {
      sekund: Number(vysledek.sekundy) || 0, sirka, vyska, snimku, fps: Number(vysledek.fps) || undefined,
      ...(typeof vysledek.maZvuk === "boolean" ? { maZvuk: vysledek.maZvuk } : {}),
    };
  } catch {
    return null;
  }
}

export function nahledVstupu(jmeno: string): string {
  const lomitko = jmeno.lastIndexOf("/");
  const p = new URLSearchParams({ filename: jmeno.slice(lomitko + 1), subfolder: lomitko >= 0 ? jmeno.slice(0, lomitko) : "", type: "input" });
  return `/comfy/view?${p}`;
}

const PRIJIMA: Record<DruhSouboru, string> = { obrazek: "image/*", video: "video/*", zvuk: "audio/*,video/mp4,application/ogg" };

export function SlotSouboru({
  druh,
  hodnota,
  onChange,
  popisek,
  ztlumeny,
  drobny,
}: {
  druh: DruhSouboru;
  hodnota: Soubor | null;
  onChange: (s: Soubor | null) => void;
  popisek: string;
  ztlumeny?: boolean;
  drobny?: boolean;
}) {
  const vyber = useRef<HTMLInputElement>(null);
  const posledni = useRef(onChange);
  const zivy = useRef(true);
  useEffect(() => {
    posledni.current = onChange;
  });
  useEffect(() => {
    zivy.current = true;
    return () => {
      zivy.current = false;
    };
  }, []);
  const nahrani = useMutation({
    mutationFn: async (s: File) => {
      const [jmeno, mistni] = await Promise.all([nahrajObrazek(s), zmerMedia(s, druh)]);
      const meta = druh === "video" ? ((await zmerVideoNaPc(jmeno)) ?? mistni) : mistni;
      if (zivy.current) posledni.current({ jmeno, nazev: s.name, meta });
    },
  });
  const nezmerene = druh === "video" && hodnota && !hodnota.meta ? hodnota.jmeno : null;
  const nazevNezmereneho = hodnota?.nazev ?? "";
  useEffect(() => {
    if (!nezmerene) return;
    let plati = true;
    void zmerVideoNaPc(nezmerene).then((meta) => {
      if (plati && meta && zivy.current) posledni.current({ jmeno: nezmerene, nazev: nazevNezmereneho, meta });
    });
    return () => {
      plati = false;
    };
  }, [nezmerene, nazevNezmereneho]);
  const ikona = druh === "obrazek" ? <ImagePlus size={18} /> : druh === "video" ? <FileVideo size={18} /> : <FileAudio size={18} />;
  const delka = hodnota?.meta && druh !== "obrazek" ? ` · ${hodnota.meta.sekund.toFixed(1)} s` : "";
  return (
    <div className={"grid gap-2 " + (ztlumeny ? "opacity-55" : "")}>
      <PopisekPole drobny={drobny}>{popisek}</PopisekPole>
      <div className="flex items-center gap-2">
        {hodnota && druh === "obrazek" ? (
          <img src={nahledVstupu(hodnota.jmeno)} alt={popisek} className="h-16 w-16 shrink-0 rounded-polozka border border-obrys object-cover" />
        ) : null}
        <button
          type="button"
          onClick={() => vyber.current?.click()}
          disabled={nahrani.isPending}
          className="inline-flex min-h-11 min-w-0 flex-1 items-center gap-2.5 rounded-polozka border border-dashed border-obrys-silny bg-plocha2/40 px-3.5 text-left text-[13px] font-semibold text-mid transition-colors hover:border-primarni/70 hover:bg-primarni/5 hover:text-hi disabled:opacity-50"
        >
          {ikona}
          <span className="truncate">{nahrani.isPending ? t("Nahrávám…") : hodnota ? `${hodnota.nazev}${delka}` : t("Vybrat soubor")}</span>
        </button>
        {hodnota ? (
          <button type="button" title={t("Odebrat")} aria-label={t("Odebrat")} onClick={() => onChange(null)} className="dotyk grid h-8 w-8 shrink-0 place-items-center rounded-full text-low transition-colors hover:bg-plocha3 hover:text-varovani">
            <X size={16} />
          </button>
        ) : null}
      </div>
      {nahrani.isError ? <div className="text-xs text-varovani">{(nahrani.error as Error).message}</div> : null}
      <input
        ref={vyber}
        type="file"
        accept={PRIJIMA[druh]}
        hidden
        onChange={(e) => {
          const s = e.target.files?.[0];
          e.target.value = "";
          if (s) nahrani.mutate(s);
        }}
      />
    </div>
  );
}

export function RadaFotek({ fotky, onChange, max, popisek }: { fotky: Soubor[]; onChange: (f: Soubor[]) => void; max: number; popisek: string }) {
  return (
    <div className="grid gap-2">
      {fotky.map((s, i) => (
        <SlotSouboru
          key={`${s.jmeno}-${i}`}
          druh="obrazek"
          drobny
          popisek={`${popisek} ${i + 1}`}
          hodnota={s}
          onChange={(n) => onChange(n ? fotky.map((x, j) => (j === i ? n : x)) : fotky.filter((_, j) => j !== i))}
        />
      ))}
      {fotky.length < max ? (
        <SlotSouboru druh="obrazek" drobny popisek={t("Přidat ({pocet}/{max})", { pocet: fotky.length, max })} hodnota={null} onChange={(n) => n && onChange([...fotky, n])} />
      ) : null}
    </div>
  );
}

const PORADI_RYCHLOSTI = ["FAST", "FASTVIDEO", "TURBO", "EROSTURBO", "FULL", "KVALITA", "EROS", "TRIPLUSDVA", "SINGULARITY", "V2_QUALITY", "V2KVALITA"];
function mistoRychlosti(h: string): number {
  const i = PORADI_RYCHLOSTI.indexOf(h);
  return i < 0 ? PORADI_RYCHLOSTI.length : i;
}
export function podleRychlosti(hodnoty: string[]): string[] {
  return hodnoty.toSorted((a, b) => mistoRychlosti(a) - mistoRychlosti(b));
}

export function VolbaVyctu({
  hodnoty,
  zvolena,
  popisky,
  onChange,
  rychlost,
}: {
  hodnoty: string[];
  zvolena: string;
  popisky: Record<string, string>;
  onChange: (h: string) => void;
  rychlost?: boolean;
}) {
  return (
    <div className="flex flex-wrap gap-1.5">
      {(rychlost ? podleRychlosti(hodnoty) : hodnoty).map((h) => (
        <Pilulka key={h} aktivni={h === zvolena} onClick={() => onChange(h)}>
          {popisky[h] ? t(popisky[h]) : h}
        </Pilulka>
      ))}
    </div>
  );
}

export function vyctyAZvolena(popis: PopisKaret | undefined, scena: string, jmeno: string, jen?: string[]): string[] {
  const vse = hodnotyVyctu(popis?.sceny[scena], jmeno);
  return jen ? vse.filter((h) => jen.includes(h)) : vse;
}

export function PoleTextu({ popisek, hodnota, onChange, placeholder, radku = 3 }: { popisek: string; hodnota: string; onChange: (v: string) => void; placeholder?: string; radku?: number }) {
  return (
    <label className="grid gap-2">
      <PopisekPole>{popisek}</PopisekPole>
      {radku > 1 ? (
        <textarea
          value={hodnota}
          rows={radku}
          placeholder={placeholder}
          onChange={(e) => onChange(e.target.value)}
          className="w-full resize-y rounded-polozka border border-obrys-silny bg-pozadi/60 px-3.5 py-2.5 text-sm leading-relaxed text-hi outline-none transition-colors placeholder:text-low hover:border-low focus:border-primarni"
        />
      ) : (
        <input
          value={hodnota}
          placeholder={placeholder}
          onChange={(e) => onChange(e.target.value)}
          className="h-11 w-full rounded-polozka border border-obrys-silny bg-pozadi/60 px-3.5 text-sm text-hi outline-none transition-colors placeholder:text-low hover:border-low focus:border-primarni"
        />
      )}
    </label>
  );
}

export function KrokBehu({ krok }: { krok: string | null }) {
  return krok ? <div className="pulz px-1 text-xs text-low">{t(krok)}</div> : null;
}

export interface Ovlada {
  profil?: boolean;
  pomer?: boolean;
  rozliseni?: boolean;
  kroky?: boolean;
  lora?: boolean;
  shift?: boolean;
  teaCache?: boolean;
  shiftZvuku?: boolean;
  detaily?: boolean;
  vernost?: boolean;
}

const PROFILY: Record<string, string> = {
  TURBO: tk("Rychlé"),
  FULL: tk("Kvalitní"),
  V2_QUALITY: tk("Nejvěrnější"),
  SINGULARITY: tk("Ostré HD"),
  FAST: tk("Nejrychlejší"),
};
const POPIS_PROFILU: Record<string, string> = {
  TURBO: tk("Rychlejší výpočet v běžné kvalitě. Dobrá volba pro začátek."),
  FULL: tk("Pečlivější obraz i hlas za cenu delšího výpočtu."),
  V2_QUALITY: tk("Nejvíc se drží zadání a fotek, je nejpomalejší."),
  SINGULARITY: tk("Nejdřív menší video, pak z něj dopočítá ostré HD. Pomalejší."),
  FAST: tk("Nejrychlejší zkouška nápadu — nepoužije ale fotky postav."),
};
const POLE_PROFILU = ["steps", "sampler", "scheduler", "shiftVideo", "turboLoraOn"];
const POZORNOST: Record<string, string> = { KITCHEN: tk("Výchozí"), SAGE: tk("Rychlejší (Sage)"), PLNA: tk("Nejjistější (PyTorch)") };
const VELIKOSTI = [0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 0.98, 1.0, 1.2, 1.5, 1.8, 2.0];
const VELIKOSTI_HLAVNI: { mpx: number; nazev: string }[] = [
  { mpx: 0.4, nazev: tk("Malé · rychlé") },
  { mpx: 0.6, nazev: tk("Střední") },
  { mpx: 0.98, nazev: tk("Velké (HD)") },
  { mpx: 2.0, nazev: tk("Největší · pomalé") },
];
export const SAMPLERY = ["euler", "res_multistep", "res_multistep_ancestral", "euler_ancestral", "dpmpp_2m", "dpmpp_2m_sde", "dpmpp_3m_sde", "uni_pc", "ddim", "deis", "lcm"];
export const PLANOVACE = ["beta", "simple", "normal", "sgm_uniform", "karras", "exponential", "ddim_uniform", "linear_quadratic", "kl_optimal", "bong_tangent", "beta57"];

export function nazevPomeru(h: string): string {
  const m = /(\d+)_(\d+)$/.exec(h);
  return m ? `${m[1]}:${m[2]}` : h;
}

export function VyberZeSeznamu({ popisek, hodnota, moznosti, onChange }: { popisek: string; hodnota: string; moznosti: { id: string; nazev: string }[]; onChange: (v: string) => void }) {
  return (
    <label className="grid gap-2">
      <PopisekPole>{popisek}</PopisekPole>
      <select value={hodnota} onChange={(e) => onChange(e.target.value)} className="h-11 w-full rounded-polozka border border-obrys-silny bg-pozadi/60 px-3 text-sm text-hi outline-none transition-colors hover:border-low focus:border-primarni">
        {moznosti.map((m) => (
          <option key={m.id} value={m.id}>
            {m.nazev}
          </option>
        ))}
      </select>
    </label>
  );
}

interface LoraEntry {
  name: string;
  enabled: boolean;
  strength: number;
}

export function NastaveniVidea({
  popis,
  f,
  upravParams,
  uprav,
  ovlada,
  pokrocileNavic,
  profilyMimo,
}: {
  popis: PopisKaret | undefined;
  f: ZakladFormulare;
  upravParams: (z: Record<string, unknown>) => void;
  uprav: (z: Partial<ZakladFormulare>) => void;
  ovlada: Ovlada;
  pokrocileNavic?: ReactNode;
  profilyMimo?: string[];
}) {
  const profil = param(popis, f, "profile", "TURBO");
  const zProfilu = useMemo(() => {
    const profily = (popis?.nabidky?.profily ?? []) as { id?: string; params?: Record<string, unknown> }[];
    return (Array.isArray(profily) ? profily.find((x) => x.id === profil)?.params : undefined) ?? {};
  }, [popis, profil]);
  const p = <T,>(jmeno: string, nahradni: T): T => {
    if (!(jmeno in f.params) && POLE_PROFILU.includes(jmeno) && zProfilu[jmeno] !== undefined && zProfilu[jmeno] !== null) return zProfilu[jmeno] as T;
    return param<T>(popis, f, jmeno, nahradni);
  };
  const zmenProfil = (h: string) => {
    const params = Object.fromEntries(Object.entries(f.params).filter(([k]) => !POLE_PROFILU.includes(k)));
    uprav({ params: { ...params, profile: h } });
  };
  const pomer = p("aspect", "LANDSCAPE_16_9");
  const lory = p<LoraEntry[]>("extraLoras", []);
  const seznamLor = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false, enabled: ovlada.lora });
  const nabidkaLor = useMemo(() => loryProVideoH3(seznamLor.data ?? []), [seznamLor.data]);
  const turbo = p("turboLoraOn", true);
  const souhrn = useMemo(
    () =>
      [
        ovlada.profil ? t(PROFILY[profil] ?? profil) : null,
        ovlada.rozliseni || ovlada.pomer ? nazevPomeru(pomer) : null,
        ovlada.rozliseni
          ? (() => {
              const v = VELIKOSTI_HLAVNI.find((x) => x.mpx === p("megapixels", 0.4));
              return v ? t(v.nazev) : t("Vlastní velikost");
            })()
          : null,
        f.seedNahodny ? null : t("pevné číslo {seed}", { seed: f.seed }),
      ]
        .filter(Boolean)
        .join(" · "),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [ovlada, profil, pomer, f],
  );
  return (
    <>
      {ovlada.profil ? (
        <Sekce nazev={t("Rychlost a kvalita")}>
          <VyberModelu popisek={t("Rychlost a kvalita")} modely={podleRychlosti(hodnotyVyctu(popis?.params, "profile")).filter((id) => !profilyMimo?.includes(id)).map((id) => ({ id, title: t(PROFILY[id] ?? id), popis: POPIS_PROFILU[id] ? t(POPIS_PROFILU[id]) : undefined }))} zvoleny={profil} onChange={zmenProfil} />
        </Sekce>
      ) : null}
      {ovlada.pomer ? (
        <Sekce nazev={t("Poměr stran")}>
          <div className="flex flex-wrap gap-1.5">
            {hodnotyVyctu(popis?.params, "aspect").map((h) => (
              <Pilulka key={h} aktivni={h === pomer} onClick={() => upravParams({ aspect: h })}>
                {nazevPomeru(h)}
              </Pilulka>
            ))}
          </div>
        </Sekce>
      ) : null}
      {ovlada.rozliseni ? (
        <Sekce nazev={t("Velikost videa")}>
          <div className="flex flex-wrap gap-1.5">
            {VELIKOSTI_HLAVNI.map((v) => (
              <Pilulka key={v.mpx} aktivni={v.mpx === p("megapixels", 0.4)} onClick={() => upravParams({ megapixels: v.mpx })}>
                {t(v.nazev)}
              </Pilulka>
            ))}
          </div>
          <p className="text-xs text-low">{t("Větší video je ostřejší, ale počítá se déle. Přesnou velikost nastavíš v Pokročilých.")}</p>
        </Sekce>
      ) : null}
      {ovlada.lora ? (
        <Sekce nazev="LoRA">
          {ovlada.detaily ? (
            <div className="grid gap-2">
              <Prepinac zapnuto={p("detaily", false)} onChange={(v) => upravParams({ detaily: v })} popisek={t("Detaily")} />
              {p("detaily", false) ? (
                <Posuvnik popisek={t("Síla")} hodnota={p("detailySila", 1)} min={0} max={2} krok={0.05} onChange={(v) => upravParams({ detailySila: v })} format={(v) => v.toFixed(2)} />
              ) : null}
            </div>
          ) : null}
          {ovlada.profil ? <Prepinac zapnuto={turbo} onChange={(v) => upravParams({ turboLoraOn: v })} popisek={t("Použít zrychlovací model")} /> : null}
          {ovlada.profil && turbo ? (
            <Posuvnik popisek={t("Síla")} hodnota={p("turboLoraStrength", 1)} min={0} max={2} krok={0.05} onChange={(v) => upravParams({ turboLoraStrength: v })} format={(v) => v.toFixed(2)} />
          ) : null}
          <EditorLor
            lory={lory.map((l) => ({ name: l.name, strength: l.strength }))}
            onChange={(n) => upravParams({ extraLoras: n.map((l) => ({ name: l.name, enabled: true, strength: l.strength })) })}
            nabidka={nabidkaLor}
          />
        </Sekce>
      ) : null}
      <Pokrocile souhrn={souhrn}>
        {pokrocileNavic}
        {ovlada.rozliseni ? (
          <Sekce nazev={t("Přesná velikost")} vpravo={<span className="text-xs tabular-nums text-low">{p("megapixels", 0.4)} MPx</span>}>
            <div className="flex flex-wrap gap-1.5">
              {VELIKOSTI.map((v) => (
                <Pilulka key={v} aktivni={v === p("megapixels", 0.4)} onClick={() => upravParams({ megapixels: v })}>
                  {v}
                </Pilulka>
              ))}
            </div>
            <p className="text-xs text-low">{t("V milionech pixelů (MPx); 1 MPx odpovídá zhruba videu 1280 × 720.")}</p>
          </Sekce>
        ) : null}
        {ovlada.kroky ? (
          <>
            <Posuvnik popisek={t("Počet kroků")} hodnota={p("steps", 8)} min={4} max={40} krok={1} onChange={(v) => upravParams({ steps: v })} />
            <VyberZeSeznamu popisek="Sampler" hodnota={p("sampler", "euler")} moznosti={SAMPLERY.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ sampler: v })} />
            <VyberZeSeznamu popisek={t("Plánovač (scheduler)")} hodnota={p("scheduler", "simple")} moznosti={PLANOVACE.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ scheduler: v })} />
          </>
        ) : null}
        {ovlada.shift ? (
          <Posuvnik popisek={t("Sigma shift – obraz")} hodnota={p("shiftVideo", 12)} min={1} max={20} krok={0.5} onChange={(v) => upravParams({ shiftVideo: v })} />
        ) : null}
        {ovlada.vernost ? (
          <Sekce nazev={t("Věrnost referencí")}>
            <VolbaVyctu hodnoty={["match", "max"]} zvolena={p("refImageSize", "match")} popisky={{ match: tk("Vyvážené"), max: tk("Maximální detail") }} onChange={(h) => upravParams({ refImageSize: h })} />
          </Sekce>
        ) : null}
        <Sekce nazev={t("Způsob výpočtu")}>
          <VolbaVyctu hodnoty={hodnotyVyctu(popis?.params, "pozornost")} zvolena={p("pozornost", "KITCHEN")} popisky={POZORNOST} onChange={(h) => upravParams({ pozornost: h })} />
          <p className="text-xs text-low">{t("Mění jen rychlost výpočtu, ne vzhled. Když si nejsi jistý, nech výchozí.")}</p>
        </Sekce>
        {ovlada.teaCache ? <Prepinac zapnuto={p("teaCache", false)} onChange={(v) => upravParams({ teaCache: v })} popisek="TeaCache" /> : null}
        {ovlada.shiftZvuku ? (
          <Posuvnik popisek={t("Sigma shift – zvuk")} hodnota={p("shiftAudio", 3)} min={1} max={10} krok={0.1} onChange={(v) => upravParams({ shiftAudio: v })} format={(v) => v.toFixed(1)} />
        ) : null}
        <Prepinac zapnuto={p("livePreview", true)} onChange={(v) => upravParams({ livePreview: v })} popisek={t("Živý náhled")} />
        <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
      </Pokrocile>
    </>
  );
}

export function useUnetyH3() {
  return useQuery({
    queryKey: ["comfy", "unety"],
    staleTime: 60_000,
    retry: false,
    queryFn: async () => {
      const r = await fetch("/comfy/object_info/UNETLoader");
      if (!r.ok) return [] as string[];
      const d = (await r.json()) as Record<string, { input?: { required?: { unet_name?: [string[]] } } }>;
      const seznam = d.UNETLoader?.input?.required?.unet_name?.[0] ?? [];
      return seznam.filter((n) => n.toLowerCase().includes("h3"));
    },
  });
}
