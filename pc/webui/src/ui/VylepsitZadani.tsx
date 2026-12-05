import { useState } from "react";
import { Languages, Loader2, Sparkles, Undo2 } from "lucide-react";
import { usePredkrok } from "../api/predkroky";
import { StavPredkroku } from "./StavPredkroku";
import { t } from "../i18n";

interface Preklad {
  onClick: () => void;
  pracuje?: boolean;
  duvod?: string | null;
}

type Vlastnosti =
  | {
      druh: "prepinac";
      zapnuto: boolean;
      onChange: (v: boolean) => void;
      jenPrelozit?: Preklad;
      puvodni?: string | null;
      onVratit?: () => void;
      chyba?: string | null;
    }
  | {
      druh: "tlacitko";
      onVylepsit?: () => void;
      pracuje?: boolean;
      puvodni: string | null;
      onVratit: () => void;
      duvod?: string | null;
      nedostupne?: string;
      jenPrelozit?: Preklad;
      veta?: string;
      poznamka?: string | null;
      claudeZprava?: string | null;
      onZrusit?: () => void;
      chyba?: string | null;
    }
  | {
      druh: "preklad";
      vice?: boolean;
      preklad: Preklad;
      puvodni: string | null;
      onVratit: () => void;
      duvod?: string | null;
      chyba?: string | null;
    };

function Nadpis({ nazev, veta, ikona = "jiskra" }: { nazev: string; veta: string; ikona?: "jiskra" | "preklad" }) {
  return (
    <span className="flex min-w-0 items-start gap-2.5">
      {ikona === "jiskra" ? (
        <Sparkles size={18} className="mt-0.5 shrink-0 text-primarni" aria-hidden />
      ) : (
        <Languages size={18} className="mt-0.5 shrink-0 text-primarni" aria-hidden />
      )}
      <span className="min-w-0">
        <span className="block text-sm font-semibold text-hi">{nazev}</span>
        <span className="block text-xs leading-relaxed text-low">{veta}</span>
      </span>
    </span>
  );
}

const MALE_TLACITKO =
  "inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-xs font-semibold disabled:cursor-not-allowed disabled:opacity-40";

function TlacitkoVratit({ onClick, vypnuto }: { onClick: () => void; vypnuto?: boolean }) {
  return (
    <button type="button" onClick={onClick} disabled={vypnuto} className={MALE_TLACITKO + " border-obrys text-mid hover:border-primarni/60 hover:text-hi"}>
      <Undo2 size={14} /> {t("Vrátit původní")}
    </button>
  );
}

function JenPrelozit({ p, vypnuto }: { p: Preklad; vypnuto?: boolean }) {
  return (
    <button
      type="button"
      onClick={p.onClick}
      disabled={vypnuto || p.pracuje || !!p.duvod}
      title={p.duvod ?? undefined}
      className={MALE_TLACITKO + " border-primarni/60 text-hi hover:bg-primarni/10"}
    >
      {p.pracuje ? <Loader2 size={14} className="animate-spin" /> : <Languages size={14} />}
      {p.pracuje ? t("Překládám…") : t("Přeložit")}
    </button>
  );
}

function Chyba({ text }: { text?: string | null }) {
  return text ? <div className="px-1 text-xs text-varovani">{text}</div> : null;
}

export function VylepsitZadani(p: Vlastnosti) {
  if (p.druh === "prepinac") {
    return (
      <div className="grid gap-1.5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-obrys bg-plocha1 px-4 py-2.5">
          <Nadpis
            nazev={t("Vylepšit zadání")}
            veta={t("Přeložit: hned přeloží do angličtiny přímo v poli. Automaticky: při generování zadání přeloží a doplní podrobnosti (v poli se nezmění).")}
          />
          <span className="flex shrink-0 flex-wrap items-center gap-2">
            {(p.puvodni ?? null) !== null && p.onVratit ? <TlacitkoVratit onClick={p.onVratit} vypnuto={p.jenPrelozit?.pracuje} /> : null}
            {p.jenPrelozit ? <JenPrelozit p={p.jenPrelozit} /> : null}
            <button
              type="button"
              role="switch"
              aria-checked={p.zapnuto}
              onClick={() => p.onChange(!p.zapnuto)}
              className="inline-flex items-center gap-2 rounded-full border border-obrys px-2.5 py-1 text-xs font-semibold text-mid hover:text-hi"
            >
              {t("Automaticky")}
              <span
                aria-hidden
                className={
                  "relative inline-block h-5 w-9 shrink-0 rounded-full border transition-colors " +
                  (p.zapnuto ? "bg-primarni border-primarni" : "bg-plocha2 border-obrys")
                }
              >
                <span
                  className={
                    "absolute left-0 top-[2px] h-3.5 w-3.5 rounded-full transition-transform duration-200 ease-out " + (p.zapnuto ? "translate-x-[18px] bg-na-akcentu" : "translate-x-0.5 bg-low")
                  }
                />
              </span>
            </button>
          </span>
        </div>
        <Chyba text={p.chyba} />
      </div>
    );
  }

  if (p.druh === "preklad") {
    return (
      <div className="grid gap-1.5">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-obrys bg-plocha1 px-4 py-2.5">
          <Nadpis
            nazev={t("Vylepšit zadání")}
            veta={p.vice ? t("Přeložit: všechna pole hned přeloží do angličtiny přímo v nich. Doplňovat podrobnosti tahle karta neumí.") : t("Přeložit: hned přeloží zadání do angličtiny přímo v poli. Doplňovat podrobnosti tahle karta neumí.")}
          />
          <span className="flex shrink-0 items-center gap-2">
            {p.puvodni !== null ? <TlacitkoVratit onClick={p.onVratit} vypnuto={p.preklad.pracuje} /> : null}
            <button
              type="button"
              onClick={p.preklad.onClick}
              disabled={p.preklad.pracuje || !!p.duvod}
              title={p.duvod ?? undefined}
              className={MALE_TLACITKO + " border-primarni/60 text-hi hover:bg-primarni/10"}
            >
              {p.preklad.pracuje ? <Loader2 size={14} className="animate-spin" /> : <Languages size={14} />}
              {p.preklad.pracuje ? t("Překládám…") : t("Přeložit")}
            </button>
          </span>
        </div>
        <Chyba text={p.chyba} />
      </div>
    );
  }

  const nejde = !p.onVylepsit;
  return (
    <div className="grid gap-1.5">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-obrys bg-plocha1 px-4 py-2.5">
        <Nadpis
          nazev={t("Vylepšit zadání")}
          veta={nejde && p.nedostupne ? p.nedostupne : (p.veta ?? (p.jenPrelozit ? t("Přeložit: jen do angličtiny. Vylepšit: přeloží a doplní podrobnosti. Výsledek uvidíš přímo v poli.") : t("Přeloží zadání do angličtiny a doplní podrobnosti. Výsledek uvidíš přímo v poli.")))}
        />
        <span className="flex shrink-0 flex-wrap items-center gap-2">
          {p.jenPrelozit ? <JenPrelozit p={p.jenPrelozit} vypnuto={p.pracuje} /> : null}
          {p.puvodni !== null ? <TlacitkoVratit onClick={p.onVratit} vypnuto={p.pracuje || p.jenPrelozit?.pracuje} /> : null}
          <button
            type="button"
            onClick={p.onVylepsit}
            disabled={nejde || p.pracuje || p.jenPrelozit?.pracuje || !!p.duvod}
            title={(nejde ? p.nedostupne : p.duvod) ?? undefined}
            className={MALE_TLACITKO + " border-primarni/60 text-hi hover:bg-primarni/10"}
          >
            {p.pracuje ? <Loader2 size={14} className="animate-spin" /> : <Sparkles size={14} />}
            {p.pracuje ? t("Vylepšuji…") : t("Vylepšit")}
          </button>
        </span>
      </div>
      <StavPredkroku pracuje={!!p.pracuje} poznamka={p.poznamka} claudeZprava={p.claudeZprava} onZrusit={p.onZrusit} />
      <Chyba text={p.chyba} />
    </div>
  );
}

export function useVylepseni(text: string, nastav: (v: string) => void) {
  const pk = usePredkrok();
  const [puvodni, setPuvodni] = useState<string | null>(null);
  const [druh, setDruh] = useState<"vylepseni" | "preklad" | null>(null);

  const [chybaPripravy, setChybaPripravy] = useState<string | null>(null);

  async function spust(telo: Record<string, unknown> | (() => Promise<Record<string, unknown>>), jako: "vylepseni" | "preklad") {
    const zdroj = text;
    setDruh(jako);
    setChybaPripravy(null);
    let data: Record<string, unknown>;
    try {
      data = typeof telo === "function" ? await telo() : telo;
    } catch (e) {
      setChybaPripravy((e as Error).message);
      setDruh(null);
      return;
    }
    const v = await pk.spust<{ text?: string }>("vylepsit", { ...data, zadani: zdroj.trim() });
    setDruh(null);
    const novy = v?.text?.trim();
    if (novy) {
      setPuvodni((p) => p ?? zdroj);
      nastav(novy);
    }
  }

  return {
    vylepsi: (telo: Record<string, unknown> | (() => Promise<Record<string, unknown>>)) => spust(telo, "vylepseni"),
    preloz: () => spust({ druh: "preklad" }, "preklad"),
    vratit: () => {
      if (puvodni !== null) nastav(puvodni);
      setPuvodni(null);
    },
    puvodni,
    vylepsuje: druh === "vylepseni",
    preklada: druh === "preklad",
    poznamka: pk.uloha?.poznamka ?? null,
    claudeZprava: pk.uloha?.claudeZprava ?? null,
    zrus: pk.zrus,
    chyba: chybaPripravy ?? pk.chyba,
    duvod: !text.trim() ? t("Nejdřív napiš aspoň pár slov.") : null,
  };
}

export function TlacitkoVylepseni({
  text, nastav, telo, veta, bezPrekladu,
}: {
  text: string;
  nastav: (v: string) => void;
  telo: Record<string, unknown> | (() => Promise<Record<string, unknown>>);
  veta?: string;
  bezPrekladu?: boolean;
}) {
  const v = useVylepseni(text, nastav);
  return (
    <VylepsitZadani
      druh="tlacitko"
      onVylepsit={() => void v.vylepsi(telo)}
      pracuje={v.vylepsuje}
      puvodni={v.puvodni}
      onVratit={v.vratit}
      duvod={v.duvod}
      veta={veta}
      poznamka={v.poznamka}
      claudeZprava={v.claudeZprava}
      onZrusit={v.zrus}
      chyba={v.chyba}
      jenPrelozit={bezPrekladu ? undefined : { onClick: () => void v.preloz(), pracuje: v.preklada, duvod: v.duvod }}
    />
  );
}

export function PrepinacVylepseni({
  zapnuto, onChange, text, nastav,
}: {
  zapnuto: boolean;
  onChange: (v: boolean) => void;
  text: string;
  nastav: (v: string) => void;
}) {
  const v = useVylepseni(text, nastav);
  return (
    <VylepsitZadani
      druh="prepinac"
      zapnuto={zapnuto}
      onChange={onChange}
      jenPrelozit={{ onClick: () => void v.preloz(), pracuje: v.preklada, duvod: v.duvod }}
      puvodni={v.puvodni}
      onVratit={v.vratit}
      chyba={v.chyba}
    />
  );
}

export function TlacitkoPrekladu({ pole }: { pole: { text: string; nastav: (v: string) => void }[] }) {
  const [puvodni, setPuvodni] = useState<string[] | null>(null);
  const pk = usePredkrok();
  const neprazdna = pole.filter((p) => p.text.trim());
  const preloz = async () => {
    const stare = pole.map((p) => p.text);
    for (const p of neprazdna) {
      const v = await pk.spust<{ text?: string }>("vylepsit", { druh: "preklad", zadani: p.text.trim() });
      if (v?.text?.trim()) p.nastav(v.text.trim());
      else return;
    }
    setPuvodni((x) => x ?? stare);
  };
  return (
    <VylepsitZadani
      druh="preklad"
      vice={pole.length > 1}
      preklad={{ onClick: () => void preloz(), pracuje: !!pk.bezi }}
      puvodni={puvodni ? puvodni.join("") : null}
      onVratit={() => {
        puvodni?.forEach((t0, i) => pole[i]?.nastav(t0));
        setPuvodni(null);
      }}
      duvod={!neprazdna.length ? t("Nejdřív napiš aspoň pár slov.") : null}
      chyba={pk.chyba}
    />
  );
}

export function pomerProVylepseni(vycet: string): string {
  const m = /(\d+)_(\d+)$/.exec(vycet);
  if (m) return `${m[1]}:${m[2]}`;
  if (/VYSKU|PORTRAIT/i.test(vycet)) return "9:16";
  if (/CTVEREC|SQUARE/i.test(vycet)) return "1:1";
  return "16:9";
}
