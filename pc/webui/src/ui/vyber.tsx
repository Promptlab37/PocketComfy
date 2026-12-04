import { useRef, useState } from "react";
import { useMutation } from "@tanstack/react-query";
import { AudioLines, ImagePlus, X } from "lucide-react";
import { nahrajObrazek } from "../api/comfy";
import { nahledVstupu } from "./Fotky";
import { Pilulka, Posuvnik } from "./prvky";
import { ChybaUlohy } from "./ChybaUlohy";
import { t } from "../i18n";

export interface Moznost<T extends string | number> {
  id: T;
  nazev: string;
  title?: string;
}

export function VyberPilulek<T extends string | number>({
  moznosti,
  zvolena,
  onChange,
  popisek,
}: {
  moznosti: Moznost<T>[];
  zvolena: T | undefined;
  onChange: (id: T) => void;
  popisek?: string;
}) {
  if (moznosti.length < 2) return null;
  return (
    <div className="flex flex-wrap gap-1.5" role="group" aria-label={popisek}>
      {moznosti.map((m) => (
        <Pilulka key={String(m.id)} aktivni={m.id === zvolena} onClick={() => onChange(m.id)} title={m.title}>
          {m.nazev}
        </Pilulka>
      ))}
    </div>
  );
}

export function VyberLory({
  nabidka,
  vybrana,
  sila,
  onVybrat,
  onSila,
}: {
  nabidka: string[];
  vybrana: string;
  sila: number;
  onVybrat: (jmeno: string) => void;
  onSila: (sila: number) => void;
}) {
  if (!nabidka.length) return <p className="text-xs text-low">{t("Na serveru není žádná LoRA pro tenhle model")}</p>;
  const platna = nabidka.includes(vybrana) ? vybrana : "";
  return (
    <div className="grid gap-3">
      <label className="grid gap-1.5">
        <span className="text-sm text-mid">{t("LoRA")}</span>
        <select
          value={platna}
          onChange={(e) => onVybrat(e.target.value)}
          className="w-full rounded-xl border border-obrys bg-plocha1 px-3 py-2 text-sm text-hi focus:border-primarni focus:outline-none"
        >
          <option value="">{t("Bez LoRA")}</option>
          {nabidka.map((j) => (
            <option key={j} value={j}>
              {j}
            </option>
          ))}
        </select>
      </label>
      {platna ? (
        <div className="grid gap-1">
          <Posuvnik popisek={t("Síla LoRA")} hodnota={sila} min={0.2} max={1.4} krok={0.05} onChange={onSila} format={(v) => v.toFixed(2)} />
          <p className="text-xs text-low">{t("Kolem 0,8–1,0 bývá nejjistější; víc už deformuje okolí.")}</p>
        </div>
      ) : null}
    </div>
  );
}

export interface VolbaLory {
  name: string;
  strength: number;
}

export function DveLory({
  model,
  nabidka,
  lory,
  onChange,
  vychoziSila = 0.8,
}: {
  model: string;
  nabidka: string[];
  lory: VolbaLory[];
  onChange: (lory: VolbaLory[]) => void;
  vychoziSila?: number;
}) {
  if (!nabidka.length) return <p className="text-xs text-low">{t("Na serveru není žádná LoRA pro tenhle model")}</p>;
  const sloty = [lory[0] ?? { name: "", strength: vychoziSila }, lory[1] ?? { name: "", strength: vychoziSila }];
  const zmen = (i: number, z: Partial<VolbaLory>) => {
    const nove = sloty.map((s, j) => (j === i ? { ...s, ...z } : s));
    onChange(nove.filter((s) => s.name));
  };
  return (
    <div className="grid gap-4">
      {sloty.slice(0, sloty[0].name ? 2 : 1).map((s, i) => (
        <div key={i} className="grid gap-2">
          <label className="grid gap-1.5">
            <span className="text-sm text-mid">{i === 0 ? t("LoRA pro {model}", { model }) : t("Druhá LoRA (nepovinná)")}</span>
            <select
              value={nabidka.includes(s.name) ? s.name : ""}
              onChange={(e) => zmen(i, { name: e.target.value })}
              className="w-full rounded-xl border border-obrys bg-plocha1 px-3 py-2 text-sm text-hi focus:border-primarni focus:outline-none"
            >
              <option value="">{t("Bez LoRA")}</option>
              {nabidka.map((j) => (
                <option key={j} value={j}>
                  {j}
                </option>
              ))}
            </select>
          </label>
          {s.name ? (
            <Posuvnik popisek={t("Síla LoRA")} hodnota={s.strength} min={0} max={2} krok={0.05} format={(v) => v.toFixed(2)} onChange={(strength) => zmen(i, { strength })} />
          ) : null}
        </div>
      ))}
    </div>
  );
}

function useNahrani(naJmeno: (jmeno: string, soubor: File) => void) {
  return useMutation({
    mutationFn: async (s: File) => {
      const jmeno = await nahrajObrazek(s);
      naJmeno(jmeno, s);
      return jmeno;
    },
  });
}

export function SlotFotky({
  jmeno,
  onChange,
  popisek,
}: {
  jmeno: string | null;
  onChange: (jmeno: string | null) => void;
  popisek: string;
}) {
  const vstup = useRef<HTMLInputElement>(null);
  const [mistni, setMistni] = useState<Record<string, string>>({});
  const nahrani = useNahrani((j, s) => {
    setMistni((m) => ({ ...m, [j]: URL.createObjectURL(s) }));
    onChange(j);
  });
  return (
    <div className="grid gap-1.5">
      <div className="relative h-28 w-28">
        {jmeno ? (
          <>
            <button type="button" onClick={() => vstup.current?.click()} title={popisek} className="h-full w-full overflow-hidden rounded-xl border border-obrys bg-pozadi">
              <img src={mistni[jmeno] ?? nahledVstupu(jmeno)} alt={popisek} className="h-full w-full object-cover" />
            </button>
            <button
              type="button"
              title={t("Odebrat")}
              aria-label={t("Odebrat: {co}", { co: popisek })}
              onClick={() => onChange(null)}
              className="absolute right-1 top-1 rounded-full bg-zavoj/75 p-0.5 text-na-zavoji hover:text-varovani"
            >
              <X size={14} />
            </button>
          </>
        ) : (
          <button
            type="button"
            onClick={() => vstup.current?.click()}
            disabled={nahrani.isPending}
            className="flex h-full w-full flex-col items-center justify-center gap-1.5 rounded-xl border border-dashed border-obrys px-2 text-center text-xs font-semibold text-mid hover:border-primarni/60 hover:text-hi disabled:opacity-50"
          >
            <ImagePlus size={20} />
            {nahrani.isPending ? t("Nahrávám…") : popisek}
          </button>
        )}
      </div>
      {jmeno ? <span className="max-w-28 text-xs text-low">{popisek}</span> : null}
      <input
        ref={vstup}
        type="file"
        accept="image/*"
        hidden
        onChange={(e) => {
          const s = e.target.files?.[0];
          e.target.value = "";
          if (s) nahrani.mutate(s);
        }}
      />
      <ChybaUlohy text={nahrani.isError ? (nahrani.error as Error).message : null} mala />
    </div>
  );
}

export function VyberNahravky({ jmeno, onChange }: { jmeno: string | null; onChange: (jmeno: string | null) => void }) {
  const vstup = useRef<HTMLInputElement>(null);
  const nahrani = useNahrani((j) => onChange(j));
  return (
    <div className="grid gap-2">
      {jmeno ? (
        <div className="flex items-center gap-2 text-sm text-hi">
          <AudioLines size={16} className="shrink-0 text-primarni" />
          <span className="truncate font-kod text-xs">{jmeno}</span>
        </div>
      ) : null}
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={() => vstup.current?.click()}
          disabled={nahrani.isPending}
          className="inline-flex items-center gap-1.5 rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:border-primarni/60 hover:text-hi disabled:opacity-50"
        >
          <AudioLines size={16} />
          {nahrani.isPending ? t("Nahrávám…") : jmeno ? t("Vybrat jinou") : t("Vybrat nahrávku")}
        </button>
        {jmeno ? (
          <button
            type="button"
            onClick={() => onChange(null)}
            className="inline-flex items-center gap-1.5 rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:text-varovani"
          >
            <X size={16} /> {t("Odebrat nahrávku")}
          </button>
        ) : null}
      </div>
      <input
        ref={vstup}
        type="file"
        accept="audio/*"
        hidden
        onChange={(e) => {
          const s = e.target.files?.[0];
          e.target.value = "";
          if (s) nahrani.mutate(s);
        }}
      />
      <ChybaUlohy text={nahrani.isError ? t("Nahrávku se nepodařilo načíst. Zkus jinou.") : null} mala />
    </div>
  );
}
