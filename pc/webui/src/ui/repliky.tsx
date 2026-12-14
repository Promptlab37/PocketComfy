import { useState } from "react";
import { Loader2, Mic, RotateCcw } from "lucide-react";
import { adresaVstupu, useHlasy, usePredkrok } from "../api/predkroky";
import { Chyba } from "./prvky";
import { t, tk } from "../i18n";
import { VyberModelu } from "./VyberModelu";

export const HLASOVE_MODELY: Record<string, string> = { higgs: tk("Rychlejší hlas"), drama: tk("Hlas s víc emocemi") };

export interface Nahravka {
  jmeno: string;
  sekundy: number | null;
  model: string;
  text: string;
  hlas: string;
  podani: string;
  pokus: number;
}

export const VLASTNI_ZVUK = "vlastni";

export function nahravkaPlati(n: Nahravka | null | undefined, text: string, hlas: string, podani: string, model: string): boolean {
  if (!n || n.text.trim() !== text.trim() || n.podani.trim() !== podani.trim()) return false;
  return n.hlas === VLASTNI_ZVUK || (n.hlas === hlas && n.model === model);
}

const VYBER = "w-full rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi focus:border-primarni focus:outline-none";

export function VyberHlasu({ hlas, onChange, popisek, povinny = false }: { hlas: string; onChange: (id: string, nazev: string) => void; popisek?: string; povinny?: boolean }) {
  const hlasy = useHlasy();
  return (
    <label className="grid min-w-0 gap-1">
      {popisek ? <span className="text-xs text-low">{popisek}</span> : null}
      <select
        className={VYBER}
        value={hlas}
        onChange={(e) => onChange(e.target.value, hlasy.data?.find((h) => h.id === e.target.value)?.name ?? e.target.value)}
      >
        <option value="">{hlasy.isLoading ? t("Načítám hlasy…") : povinny ? t("Vybrat hlas") : t("Bez hlasu (namluví H3)")}</option>
        {(hlasy.data ?? []).map((h) => (
          <option key={h.id} value={h.id}>
            {h.name}
          </option>
        ))}
        {hlas && !hlasy.data?.some((h) => h.id === hlas) ? <option value={hlas}>{hlas}</option> : null}
      </select>
      {hlasy.isError ? <span className="text-xs text-varovani">{t("Knihovna hlasů neodpovídá — běží na počítači spouštěč hlasů?")}</span> : null}
    </label>
  );
}

export function VyberModeluHlasu({ model, onChange }: { model: string; onChange: (m: string) => void }) {
  return (
    <VyberModelu popisek={t("Hlasový model")} modely={Object.entries(HLASOVE_MODELY).map(([id, title]) => ({ id, title: t(title) }))} zvoleny={model} onChange={onChange} />
  );
}

export function useNamlouvani() {
  const pk = usePredkrok();
  const [klic, setKlic] = useState<string | null>(null);
  async function namluv(k: string, telo: { text: string; model: string; hlas: string; podani: string; pokus: number; jazyk?: string }) {
    setKlic(k);
    const v = await pk.spust<{ jmeno: string; sekundy: number | null; model: string }>("namluvit", {
      text: telo.text.trim(),
      model: telo.model,
      hlas: telo.hlas,
      podani: telo.podani,
      pokus: telo.pokus,
      jazyk: telo.jazyk ?? "cs",
    });
    setKlic(null);
    if (!v) return null;
    const n: Nahravka = { jmeno: v.jmeno, sekundy: v.sekundy, model: v.model, text: telo.text.trim(), hlas: telo.hlas, podani: telo.podani, pokus: telo.pokus };
    return n;
  }
  return { namluv, klic, bezi: !!pk.bezi, chyba: pk.chyba, poznamka: pk.uloha?.poznamka ?? null, zrus: pk.zrus };
}

export function RadekRepliky({
  kdo, text, onText, podani, onPodani, model, onModel, nahravka, platna, onNamluvit, pracuje, poznamka, zablokovano, duvod, bezModelu,
}: {
  kdo: string;
  text: string;
  onText?: (v: string) => void;
  podani: string;
  onPodani: (v: string) => void;
  model: string;
  onModel: (m: string) => void;
  nahravka: Nahravka | null;
  platna: boolean;
  onNamluvit: () => void;
  pracuje: boolean;
  poznamka?: string | null;
  zablokovano?: boolean;
  duvod?: string | null;
  bezModelu?: boolean;
}) {
  return (
    <div className="grid gap-2 rounded-2xl border border-obrys bg-plocha1 p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="text-sm font-semibold text-hi">{kdo || t("Bez mluvčího")}</span>
        {bezModelu ? null : <VyberModeluHlasu model={model} onChange={onModel} />}
      </div>
      {onText ? (
        <textarea
          className={VYBER + " min-h-16 resize-y"}
          value={text}
          onChange={(e) => onText(e.target.value)}
          placeholder={t("Co postava řekne")}
          aria-label={t("Replika")}
        />
      ) : (
        <div className="text-sm text-mid">{text}</div>
      )}
      <input className={VYBER} value={podani} onChange={(e) => onPodani(e.target.value)} placeholder={t("Podání (např. pobaveně, šeptem)")} aria-label={t("Podání")} />
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={onNamluvit}
          disabled={pracuje || zablokovano || !!duvod || !text.trim()}
          title={duvod ?? undefined}
          className="inline-flex items-center gap-1.5 rounded-full border border-primarni/60 px-3 py-1.5 text-xs font-semibold text-hi hover:bg-primarni/10 disabled:cursor-not-allowed disabled:opacity-40"
        >
          {pracuje ? <Loader2 size={14} className="animate-spin" /> : nahravka ? <RotateCcw size={14} /> : <Mic size={14} />}
          {pracuje ? t("Namlouvám…") : nahravka ? t("Namluvit znovu") : t("Namluvit")}
        </button>
        {nahravka ? (
          <span className={"text-xs " + (platna ? "text-low" : "text-varovani")}>
            {platna
              ? nahravka.sekundy != null
                ? t("{s} s · pokus {n}", { s: nahravka.sekundy.toFixed(1), n: nahravka.pokus + 1 })
                : t("pokus {n}", { n: nahravka.pokus + 1 })
              : t("Nahrávka je ke starému textu nebo hlasu — namluv znovu.")}
          </span>
        ) : null}
      </div>
      {                                                      }
      {duvod && text.trim() ? <div className="text-xs text-low">{duvod}</div> : null}
      {pracuje && poznamka ? <div className="pulz text-xs text-low">{poznamka}</div> : null}
      {nahravka ? <audio controls preload="none" className="h-9 w-full" src={adresaVstupu(nahravka.jmeno)} /> : null}
    </div>
  );
}

export function ChybaNamlouvani({ text }: { text: string | null }) {
  return <Chyba text={text} />;
}
