import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Music, X } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Pokrocile, Sekce, type CastiFormulare } from "../ui/formular";
import { Posuvnik, Prepinac, Varovani } from "../ui/prvky";
import { VyberNahravky, VyberPilulek } from "../ui/vyber";
import { ChybaUlohy } from "../ui/ChybaUlohy";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { t, tk } from "../i18n";

export const KLIC_HUDBA = "pocketcomfy.hudba";

type Rezim = "NOVA" | "PREDELAT";
type Plan = "NONE" | "MELODY" | "FULL";

interface Formular {
  styl: string;
  text: string;
  maxSeconds: number;
  plan: Plan;
  rezim: Rezim;
  predloha: string;
  predlohaAkordy: boolean;
}

const VYCHOZI: Formular = { styl: "", text: "", maxSeconds: 240, plan: "FULL", rezim: "NOVA", predloha: "", predlohaAkordy: false };
const MIN_S = 30;
const MAX_S = 360;

const REZIMY: { id: Rezim; nazev: string; popis: string }[] = [
  { id: "NOVA", nazev: tk("Nová skladba"), popis: tk("Model si napíše noty i zpěv sám podle stylu a textu") },
  { id: "PREDELAT", nazev: tk("Předělat nahrávku"), popis: tk("Přepíše melodii z tvé nahrávky do not a zahraje ji v jiném stylu") },
];
const PLANY: { id: Plan; nazev: string; popis: string }[] = [
  { id: "NONE", nazev: tk("Bez plánu"), popis: tk("Rovnou zpívá — nejrychlejší, ale melodie bývá rozvolněná") },
  { id: "MELODY", nazev: tk("Melodie"), popis: tk("Nejdřív si napíše melodii, pak podle ní zpívá") },
  { id: "FULL", nazev: tk("Melodie a akordy"), popis: tk("Napíše si melodii i doprovod — nejmuzikálnější, ale nejdelší běh") },
];

function Pole({ hodnota, onChange, placeholder, radku }: { hodnota: string; onChange: (v: string) => void; placeholder: string; radku: number }) {
  return (
    <div className="relative">
      <textarea
        value={hodnota}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        rows={radku}
        className="w-full resize-y rounded-xl border border-obrys bg-pozadi px-3 py-2.5 pr-9 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
      />
      {hodnota ? (
        <button type="button" onClick={() => onChange("")} title={t("Smazat")} aria-label={t("Smazat")} className="absolute right-2 top-2 rounded-full p-1 text-low hover:text-hi">
          <X size={16} />
        </button>
      ) : null}
    </div>
  );
}

export function FormularHudba({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_HUDBA, VYCHOZI);
  const predelava = f.rezim === "PREDELAT";
  const delka = Math.min(MAX_S, Math.max(MIN_S, f.maxSeconds));
  const plan = PLANY.find((p) => p.id === f.plan) ?? PLANY[2];
  const rezim = REZIMY.find((r) => r.id === f.rezim) ?? REZIMY[0];

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "MUSIC",
          zadani: {
            musicScene: {
              motor: "YUE2",
              styl: f.styl.trim(),
              text: f.text,
              maxSeconds: delka,
              plan: plan.id,
              rezim: rezim.id,
              predloha: predelava ? f.predloha : null,
              predlohaAkordy: f.predlohaAkordy,
            },
          },
          vstupy: predelava ? { hudbaPredloha: f.predloha } : {},
        },
        { cesta: "/hudba", stitek: tk("Hudba"), zadani: f.styl.trim(), modelTitle: "YuE2 3B", pomer: `${delka} s` },
        KLIC_HUDBA,
        { ...f },
      ),
  });

  const duvod = !f.styl.trim()
    ? t("Popiš styl skladby — žánr, nástroje, náladu.")
    : predelava && !f.predloha
      ? t("Vyber nahrávku, ze které se má vzít melodie.")
      : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn: [t(rezim.nazev), `${delka} s`, predelava ? null : t(plan.nazev)].filter(Boolean).join(" · "),
    pole: (
      <div className="grid gap-2.5">
        <div className="grid gap-4 rounded-2xl border border-obrys bg-plocha1 p-4">
          <div className="text-sm font-semibold text-hi">{t("Skladba")}</div>
          <label className="grid gap-1.5">
            <span className="text-xs font-semibold text-low">{t("Styl")}</span>
            <Pole hodnota={f.styl} onChange={(styl) => uprav({ styl })} placeholder={t("Žánr, nástroje, nálada, hlas zpěváka…")} radku={3} />
          </label>
          <TlacitkoPrekladu pole={[{ text: f.styl, nastav: (styl) => uprav({ styl }) }]} />
          <label className="grid gap-1.5">
            <span className="text-xs font-semibold text-low">{t("Text písně (nepovinný)")}</span>
            <Pole hodnota={f.text} onChange={(text) => uprav({ text })} placeholder={t("Sloky a refrén anglicky; prázdné = instrumentálka")} radku={8} />
          </label>
          <div className="flex flex-wrap items-center justify-end gap-3">
            {duvod ? <span className="min-w-0 flex-1 text-xs text-low">{duvod}</span> : null}
            <button
              type="button"
              onClick={odesli}
              disabled={!!duvod || odeslani.isPending}
              title={duvod ?? undefined}
              className="inline-flex h-11 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-5 text-[15px] font-bold disabled:cursor-not-allowed disabled:bg-none disabled:bg-obrys disabled:text-low"
            >
              <Music size={18} />
              {odeslani.isPending ? t("Odesílá se…") : t("Vygenerovat skladbu")}
            </button>
          </div>
        </div>
        <ChybaUlohy text={odeslani.isError ? (odeslani.error as Error).message : null} />
        {!f.text.trim() ? <Varovani text={t("Bez textu písně vyjde instrumentálka. Text piš po slokách, ") + t("anglicky.")} /> : null}
        {podPolem}
      </div>
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Odkud vzít melodii")}>
          <p className="text-xs text-low">{t("Buď si ji model vymyslí, nebo ji vezme z nahrávky, kterou mu dáš")}</p>
          <VyberPilulek moznosti={REZIMY.map((r) => ({ id: r.id, nazev: t(r.nazev), title: t(r.popis) }))} zvolena={rezim.id} onChange={(r) => uprav({ rezim: r })} />
        </Sekce>
        {predelava ? (
          <Sekce nazev={t("Nahrávka")}>
            <VyberNahravky jmeno={f.predloha || null} onChange={(j) => uprav({ predloha: j ?? "" })} />
            <Prepinac zapnuto={f.predlohaAkordy} onChange={(predlohaAkordy) => uprav({ predlohaAkordy })} popisek={t("Převzít i akordy")} />
          </Sekce>
        ) : null}
        <Sekce nazev={t("Délka (nejvýše)")} vpravo={<span className="text-sm font-semibold tabular-nums text-akcent">{delka} s</span>}>
          <Posuvnik popisek="" hodnota={delka} min={MIN_S} max={MAX_S} krok={1} onChange={(maxSeconds) => uprav({ maxSeconds })} format={() => ""} />
        </Sekce>
        {!predelava ? (
          <Pokrocile souhrn={t(plan.nazev)}>
            <Sekce nazev={t("Plán skladby")}>
              <VyberPilulek moznosti={PLANY.map((p) => ({ id: p.id, nazev: t(p.nazev), title: t(p.popis) }))} zvolena={plan.id} onChange={(p) => uprav({ plan: p })} />
              <p className="text-xs text-low">{t(plan.popis)}</p>
            </Sekce>
          </Pokrocile>
        ) : null}
      </>
    ),
  });
}
