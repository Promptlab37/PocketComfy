import { Dices, Plus, Trash2 } from "lucide-react";
import type { Lora } from "../api/jadro";
import { Pilulka, Posuvnik } from "./prvky";
import { RozbalovaciLora } from "./vyber";
import { t, tn } from "../i18n";

export function nahodnySeed(): number {
  return Math.floor(Math.random() * Number.MAX_SAFE_INTEGER);
}

export function VolbaSeedu({
  nahodny,
  seed,
  onChange,
}: {
  nahodny: boolean;
  seed: number;
  onChange: (z: { seedNahodny?: boolean; seed?: number }) => void;
}) {
  return (
    <div className="grid gap-2">
      <div className="flex items-center justify-between gap-3">
        <span className="text-sm text-mid">{t("Náhoda (seed)")}</span>
        <div className="flex gap-1.5">
          <Pilulka aktivni={nahodny} onClick={() => onChange({ seedNahodny: true })}>
            {t("Náhodný")}
          </Pilulka>
          <Pilulka aktivni={!nahodny} onClick={() => onChange({ seedNahodny: false, seed: seed || nahodnySeed() })}>
            {t("Pevný")}
          </Pilulka>
        </div>
      </div>
      <p className="text-xs text-low">
        {t("Náhodný = každý běh dopadne jinak. Pevné číslo = stejné zadání dá stejný výsledek, hodí se k drobným úpravám.")}
      </p>
      {!nahodny ? (
        <div className="flex gap-2">
          <input
            type="number"
            min={0}
            value={seed}
            aria-label="Seed"
            onChange={(e) => onChange({ seed: Number(e.target.value) || 0 })}
            className="w-full rounded-xl border border-obrys bg-pozadi/60 px-3 py-2 font-kod text-sm text-hi outline-none focus:border-primarni"
          />
          <button
            type="button"
            title={t("Nový náhodný seed")}
            aria-label={t("Nový náhodný seed")}
            onClick={() => onChange({ seed: nahodnySeed() })}
            className="rounded-xl border border-obrys px-3 text-mid hover:border-primarni/60 hover:text-hi"
          >
            <Dices size={18} />
          </button>
        </div>
      ) : null}
    </div>
  );
}

export function EditorLor({ lory, onChange, nabidka = [] }: { lory: Lora[]; onChange: (l: Lora[]) => void; nabidka?: string[] }) {
  return (
    <div className="grid gap-2">
      <div className="flex items-center justify-between">
        <span className="text-sm text-mid">{lory.length ? tn(lory.length, "{n} doplněk", "{n} doplňky", "{n} doplňků") : t("Žádná — přidej, když chceš styl nebo postavu navíc")}</span>
        <button
          type="button"
          onClick={() => onChange([...lory, { name: "", strength: 0.8 }])}
          className="inline-flex items-center gap-1 text-xs font-semibold text-akcent hover:text-hi"
        >
          <Plus size={14} /> {t("Přidat")}
        </button>
      </div>
      {lory.map((l, i) => (
        <div key={i} className="grid gap-2 rounded-xl border border-obrys p-3">
          <div className="flex items-end gap-2">
            {nabidka.length ? (
              <div className="min-w-0 flex-1">
                <RozbalovaciLora
                  nabidka={nabidka}
                  vybrana={l.name}
                  popisek={t("Doplněk {n}", { n: i + 1 })}
                  onVybrat={(name) => onChange(lory.map((x, j) => (j === i ? { ...x, name } : x)))}
                />
              </div>
            ) : (
              <input
                type="text"
                value={l.name}
                placeholder={t("Název souboru LoRA")}
                aria-label={t("Název souboru LoRA")}
                onChange={(e) => onChange(lory.map((x, j) => (j === i ? { ...x, name: e.target.value } : x)))}
                className="w-full rounded-lg border border-obrys bg-pozadi/60 px-3 py-1.5 font-kod text-xs text-hi outline-none focus:border-primarni"
              />
            )}
            <button
              type="button"
              title={t("Odebrat")}
              aria-label={t("Odebrat")}
              onClick={() => onChange(lory.filter((_, j) => j !== i))}
              className="h-10 rounded-lg border border-obrys px-2 text-low hover:text-varovani"
            >
              <Trash2 size={16} />
            </button>
          </div>
          <Posuvnik
            popisek={t("Síla")}
            hodnota={l.strength}
            min={0}
            max={2}
            krok={0.05}
            onChange={(v) => onChange(lory.map((x, j) => (j === i ? { ...x, strength: Math.round(v * 100) / 100 } : x)))}
            format={(v) => v.toFixed(2)}
          />
        </div>
      ))}
    </div>
  );
}
