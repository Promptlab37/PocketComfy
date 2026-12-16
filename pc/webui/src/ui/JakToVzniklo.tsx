import { useState } from "react";
import { Check, Copy, RotateCcw } from "lucide-react";
import { usePuvod } from "../api/puvod";
import { TEXT_ZKOPIROVANO, useKopirovani } from "./kopirovani";
import { t } from "../i18n";

const radek = (nazev: string, hodnota: string) => (
  <div>
    <div className="text-low">{nazev}</div>
    <div className="whitespace-pre-wrap break-words leading-relaxed text-mid">{hodnota}</div>
  </div>
);

const TLACITKO = "inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 text-xs font-semibold text-mid transition-colors hover:bg-plocha3 hover:text-hi disabled:opacity-40";

export function JakToVzniklo({
  promptId,
  zaloha,
  zadaniZmeneno = false,
  onStejnySeed,
  disabled = false,
}: {
  promptId: string;
  zaloha: { model?: string; seed?: number; zadani?: string | null; vylepsene?: string | null };
  zadaniZmeneno?: boolean;
  onStejnySeed?: () => void;
  disabled?: boolean;
}) {
  const [otevreno, setOtevreno] = useState(false);
  const puvod = usePuvod(promptId, otevreno);
  const { vysledek: zkopirovano, zkopiruj } = useKopirovani();
  const p = puvod.data;
  const zadani = p?.vysledne_zadani ?? zaloha.vylepsene ?? zaloha.zadani ?? null;
  const seed = p?.seed ?? zaloha.seed ?? null;
  const model = p?.modely.length ? p.modely.join("\n") : (zaloha.model ?? "");
  const vylepsene = p ? !!p.vylepsene : !!zaloha.vylepsene;
  const text =
    p?.text ??
    [model ? `Model: ${model}` : "", seed !== null ? `Seed: ${seed}` : "", zadani ? t("Zadání: {zadani}", { zadani }) : ""].filter(Boolean).join("\n");
  return (
    <details className="text-xs" onToggle={(e) => setOtevreno((e.currentTarget as HTMLDetailsElement).open)}>
      <summary className="cursor-pointer text-low hover:text-hi">{t("Jak to vzniklo")}</summary>
      <div className="mt-1.5 flex flex-col gap-1.5">
        {puvod.isFetching ? <div className="text-low">{t("Načítám…")}</div> : null}
        {otevreno && !puvod.isFetching && !p ? (
          <div className="text-low">{t("Podrobnosti už počítač nepamatuje (po restartu ComfyUI). Ukazuji, co si pamatuje web.")}</div>
        ) : null}
        {model ? radek(t("Model"), model) : null}
        {p?.lory.length ? radek("LoRA", p.lory.join("\n")) : null}
        {seed !== null ? radek("Seed", String(seed)) : null}
        {zadani ? radek(vylepsene ? t("Výsledné zadání (po vylepšovači)") : t("Zadání, se kterým se generovalo"), zadani) : null}
        {p?.reference.length ? radek(t("Reference"), p.reference.join("\n")) : null}
        {onStejnySeed && zadaniZmeneno ? (
          <div className="text-varovani">{t("Zadání v kartě se od té doby změnilo. Tlačítko pustí původní zadání tohoto výsledku.")}</div>
        ) : null}
        <div className="-mx-1 flex flex-wrap gap-0.5">
          {text ? (
            <button type="button" className={TLACITKO} onClick={() => void zkopiruj(text)} title={t("Kopírovat")}>
              {zkopirovano?.ok ? <Check size={14} className="text-ok" /> : <Copy size={14} />}
              <span aria-live="polite">{zkopirovano?.ok ? t(TEXT_ZKOPIROVANO) : t("Kopírovat")}</span>
            </button>
          ) : null}
          {onStejnySeed ? (
            <button type="button" className={TLACITKO} onClick={onStejnySeed} title={t("Stejné zadání i seed — stejný výsledek")} disabled={disabled}>
              <RotateCcw size={14} /> {t("Znovu se stejným seedem")}
            </button>
          ) : null}
        </div>
      </div>
    </details>
  );
}
