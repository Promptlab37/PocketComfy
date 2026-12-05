import { useEffect, useRef, useState, type DragEvent, type ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { ImagePlus, Info, X } from "lucide-react";
import { nahrajObrazek } from "../api/comfy";
import { ChybaUlohy } from "./ChybaUlohy";
import { useDuvodComfy } from "./dostupnost";
import { t } from "../i18n";

export function nahledVstupu(jmeno: string, maly = true): string {
  const lomitko = jmeno.lastIndexOf("/");
  const p = new URLSearchParams({
    filename: jmeno.slice(lomitko + 1),
    subfolder: lomitko >= 0 ? jmeno.slice(0, lomitko) : "",
    type: "input",
  });
  if (maly) p.set("preview", "webp;70");
  return `/comfy/view?${p}`;
}

type Zmena = (stare: string[]) => string[];

export function useFotky(max: number, uprav: (zmena: Zmena) => void) {
  const [nahledy, setNahledy] = useState<Record<string, string>>({});
  const adresy = useRef<Record<string, string>>({});
  useEffect(
    () => () => {
      for (const a of Object.values(adresy.current)) URL.revokeObjectURL(a);
      adresy.current = {};
    },
    [],
  );

  const nahrani = useMutation({
    mutationFn: async ({ soubory, volno }: { soubory: File[]; volno: number }) => {
      for (const s of soubory.filter((x) => x.type.startsWith("image/")).slice(0, Math.max(0, volno))) {
        const jmeno = await nahrajObrazek(s);
        const adresa = URL.createObjectURL(s);
        if (adresy.current[jmeno]) URL.revokeObjectURL(adresy.current[jmeno]);
        adresy.current[jmeno] = adresa;
        setNahledy((n) => ({ ...n, [jmeno]: adresa }));
        uprav((stare) => (max === 1 ? [jmeno] : [...stare.filter((x) => x !== jmeno), jmeno].slice(0, max)));
      }
    },
  });

  const odeber = (jmeno: string) => {
    uprav((stare) => stare.filter((x) => x !== jmeno));
    const a = adresy.current[jmeno];
    if (a) {
      URL.revokeObjectURL(a);
      delete adresy.current[jmeno];
      setNahledy((n) => {
        const { [jmeno]: _pryc, ...zbytek } = n;
        return zbytek;
      });
    }
  };

  return {
    max,
    nahrava: nahrani.isPending,
    chyba: nahrani.isError ? (nahrani.error as Error).message : null,
    nahraj: (soubory: File[], volno: number) => {
      if (soubory.length) nahrani.mutate({ soubory, volno });
    },
    odeber,
    adresa: (jmeno: string, maly = true) => nahledy[jmeno] ?? nahledVstupu(jmeno, maly),
  };
}

export type Fotky = ReturnType<typeof useFotky>;

function useVyberSouboru(naSoubory: (s: File[]) => void, vic: boolean) {
  const ref = useRef<HTMLInputElement>(null);
  const prvek = (
    <input
      ref={ref}
      type="file"
      accept="image/*"
      multiple={vic}
      hidden
      onChange={(e) => {
        const s = Array.from(e.target.files ?? []);
        e.target.value = "";
        naSoubory(s);
      }}
    />
  );
  return { prvek, otevri: () => ref.current?.click() };
}

export function RadekFotek({
  fotky,
  api,
  popisek,
  textPrvni,
  textDalsi,
  napoveda,
}: {
  fotky: string[];
  api: Fotky;
  popisek: (i: number) => string;
  textPrvni: string;
  textDalsi: (pocet: number, max: number) => string;
  napoveda?: string;
}) {
  const volno = api.max - fotky.length;
  const vyber = useVyberSouboru((s) => api.nahraj(s, volno), api.max > 1);
  return (
    <div className="flex flex-wrap items-center gap-2">
      {fotky.map((jmeno, i) => (
        <div key={jmeno} className="relative h-14 w-14 overflow-hidden rounded-xl border border-obrys bg-pozadi" title={`${popisek(i)} · ${jmeno}`}>
          <img src={api.adresa(jmeno)} alt={popisek(i)} className="h-full w-full object-cover" />
          <span className="absolute bottom-1 left-1 rounded-md bg-zavoj/75 px-1.5 text-xs font-bold tabular-nums text-na-zavoji">{i + 1}</span>
          <button
            type="button"
            title={t("Odebrat")}
            aria-label={t("Odebrat: {co}", { co: popisek(i) })}
            onClick={() => api.odeber(jmeno)}
            className="absolute right-1 top-1 rounded-full bg-zavoj/75 p-0.5 text-na-zavoji hover:text-varovani"
          >
            <X size={12} />
          </button>
        </div>
      ))}
      {volno > 0 ? (
        <button
          type="button"
          onClick={vyber.otevri}
          disabled={api.nahrava}
          title={napoveda}
          className="inline-flex h-14 items-center gap-2 whitespace-nowrap rounded-xl border border-dashed border-obrys px-3.5 text-[13px] font-semibold text-mid hover:border-primarni/60 hover:text-hi disabled:opacity-50"
        >
          <ImagePlus size={18} />
          {api.nahrava ? t("Nahrávám…") : fotky.length ? textDalsi(fotky.length, api.max) : textPrvni}
        </button>
      ) : null}
      {vyber.prvek}
    </div>
  );
}

export function PoleFotky({
  fotka,
  api,
  onOdeslat,
  textVyber,
  info,
  popisek,
  ikona,
  duvod: duvodKarty,
  chyba,
  odesila,
  pod,
  naFotce,
  predTlacitkem,
}: {
  fotka: string | null;
  api: Fotky;
  onOdeslat: () => void;
  textVyber: string;
  info?: ReactNode;
  popisek: string;
  ikona: ReactNode;
  duvod: string | null;
  chyba: string | null;
  odesila: boolean;
  pod?: ReactNode;
  naFotce?: ReactNode;
  predTlacitkem?: ReactNode;
}) {
  const [nad, setNad] = useState(false);
  const comfy = useDuvodComfy();
  const duvod = comfy ?? (!fotka ? t("Nejdřív vyber fotku.") : duvodKarty);
  const vyber = useVyberSouboru((s) => api.nahraj(s, 1), false);
  const pust = (e: DragEvent) => {
    e.preventDefault();
    setNad(false);
    api.nahraj(Array.from(e.dataTransfer.files), 1);
  };
  return (
    <div className="grid gap-3">
      <div
        onDragOver={(e) => {
          e.preventDefault();
          setNad(true);
        }}
        onDragLeave={() => setNad(false)}
        onDrop={pust}
        className={"pole-zadani " + (nad ? "border-primarni! shadow-[0_0_0_3px_color-mix(in_srgb,var(--barva-primarni)_20%,transparent),0_0_48px_-12px_color-mix(in_srgb,var(--barva-primarni)_50%,transparent)]!" : "")}
      >
        <div className="p-3 pb-2">
          {fotka ? (
            <div className="relative flex justify-center overflow-hidden rounded-xl bg-zavoj/40">
              <div className="relative">
                <img src={api.adresa(fotka, false)} alt={t("Vybraná fotka")} className="block max-h-[46vh] w-auto max-w-full object-contain" />
                {naFotce}
              </div>
              <button
                type="button"
                title={t("Odebrat fotku")}
                aria-label={t("Odebrat fotku")}
                onClick={() => api.odeber(fotka)}
                className="absolute right-2 top-2 rounded-full bg-zavoj/70 p-1.5 text-na-zavoji hover:text-varovani"
              >
                <X size={16} />
              </button>
            </div>
          ) : (
            <button
              type="button"
              onClick={vyber.otevri}
              disabled={api.nahrava}
              className="group/vyber flex min-h-[12rem] w-full flex-col items-center justify-center gap-3 rounded-[14px] border border-dashed border-obrys-silny bg-plocha2/40 px-5 py-6 text-center text-mid transition-colors hover:border-primarni/70 hover:bg-primarni/5 hover:text-hi disabled:opacity-50"
            >
              <span className="grid h-12 w-12 place-items-center rounded-full bg-primarni/10 text-primarni transition-transform duration-200 group-hover/vyber:-translate-y-0.5" aria-hidden>
                <ImagePlus size={22} />
              </span>
              <span className="max-w-[52ch] text-[16px] font-semibold leading-snug sm:text-[17px]">{api.nahrava ? t("Nahrávám…") : textVyber}</span>
            </button>
          )}
        </div>
        {predTlacitkem ? <div className="px-3 pb-2">{predTlacitkem}</div> : null}
        <div className="flex flex-wrap items-center gap-x-4 gap-y-3 px-3 pb-3 sm:pl-5">
          {info ? <div className="min-w-0 flex-1 basis-40 text-xs leading-relaxed text-low">{info}</div> : null}
          {                                                                                              }
          <div className="ml-auto flex min-w-0 flex-wrap items-center justify-end gap-x-4 gap-y-3">
          {duvod && !comfy ? (
            <span className="flex min-w-0 items-center gap-1.5 text-[13px] leading-snug text-mid">
              <Info size={14} className="shrink-0 text-low" aria-hidden />
              <span className="min-w-0">{duvod}</span>
            </span>
          ) : null}
          {fotka ? (
            <button
              type="button"
              onClick={vyber.otevri}
              disabled={api.nahrava}
              className={"inline-flex h-12 shrink-0 items-center whitespace-nowrap rounded-tlacitko border border-obrys-silny px-4 text-sm font-semibold text-mid transition-colors hover:border-primarni/60 hover:text-hi disabled:opacity-50"}
            >
              {api.nahrava ? t("Nahrávám…") : t("Jiná fotka")}
            </button>
          ) : null}
          <button
            type="button"
            onClick={onOdeslat}
            disabled={odesila || api.nahrava || !!duvod}
            title={duvod ?? undefined}
            className="cta-zvednute inline-flex h-12 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-6 text-[15px] font-bold transition-[filter,transform,box-shadow]"
          >
            {ikona}
            {odesila ? t("Odesílá se…") : popisek}
          </button>
          </div>
        </div>
        {vyber.prvek}
      </div>
      <ChybaUlohy text={chyba} />
      {pod}
    </div>
  );
}
