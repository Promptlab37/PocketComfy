import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Music, X } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Pokrocile, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { Posuvnik, Prepinac } from "../ui/prvky";
import { VyberNahravky, VyberPilulek } from "../ui/vyber";
import { ChybaUlohy } from "../ui/ChybaUlohy";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { useDuvodComfy } from "../ui/dostupnost";
import { t, tk } from "../i18n";
import { useViditelneVolby } from "../karty/skryte";

export const KLIC_HUDBA = "pocketcomfy.hudba";

type Motor = "YUE2" | "ACE_FLASH";
type Rezim = "NOVA" | "PREDELAT";
type Plan = "NONE" | "MELODY" | "FULL";

interface Formular {
  motor: Motor;
  styl: string;
  text: string;
  maxSeconds: number;
  aceSeconds: number;
  plan: Plan;
  rezim: Rezim;
  predloha: string;
  predlohaAkordy: boolean;
}

const VYCHOZI: Formular = { motor: "YUE2", styl: "", text: "", maxSeconds: 240, aceSeconds: 180, plan: "FULL", rezim: "NOVA", predloha: "", predlohaAkordy: false };

const MOTORY: { id: Motor; nazev: string; popis: string; min: number; max: number; predelat: boolean; plany: Plan[] }[] = [
  {
    id: "YUE2", nazev: "YuE2 3B", popis: tk("Muzikálnější — nejdřív si napíše noty. Zpívá anglicky a čínsky, běh je delší"),
    min: 30, max: 360, predelat: true, plany: ["NONE", "MELODY", "FULL"],
  },
  {
    id: "ACE_FLASH", nazev: "ACE Music v1 Flash", popis: tk("Zpívá česky i v dalších jazycích (celkem 30), celá píseň až 10 minut"),
    min: 30, max: 600, predelat: false, plany: ["NONE", "FULL"],
  },
];
const ACE_MAX_ZNAKU = 4096;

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
        className="w-full resize-y rounded-polozka border border-obrys-silny bg-pozadi/60 px-3.5 py-3 pr-10 text-[15px] leading-relaxed text-hi transition-colors placeholder:text-low hover:border-low focus:border-primarni focus:outline-none"
      />
      {hodnota ? (
        <button type="button" onClick={() => onChange("")} title={t("Smazat")} aria-label={t("Smazat")} className="absolute right-2 top-2 grid h-7 w-7 place-items-center rounded-full text-low transition-colors hover:bg-plocha3 hover:text-hi">
          <X size={16} />
        </button>
      ) : null}
    </div>
  );
}

export function FormularHudba({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_HUDBA, VYCHOZI);
  const jenViditelne = useViditelneVolby("MUSIC");
  const motor = MOTORY.find((m) => m.id === f.motor) ?? MOTORY[0];
  const ace = motor.id === "ACE_FLASH";
  const rezim = (motor.predelat && REZIMY.find((r) => r.id === f.rezim)) || REZIMY[0];
  const predelava = rezim.id === "PREDELAT";
  const delka = Math.min(motor.max, Math.max(motor.min, ace ? (f.aceSeconds ?? VYCHOZI.aceSeconds) : f.maxSeconds));
  const plany = PLANY.filter((p) => motor.plany.includes(p.id));
  const plan = plany.find((p) => p.id === f.plan) ?? PLANY[2];

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "MUSIC",
          zadani: {
            musicScene: {
              motor: motor.id,
              styl: f.styl.trim(),
              text: f.text,
              maxSeconds: ace ? f.maxSeconds : delka,
              aceSeconds: ace ? delka : (f.aceSeconds ?? VYCHOZI.aceSeconds),
              plan: plan.id,
              rezim: rezim.id,
              predloha: predelava ? f.predloha : null,
              predlohaAkordy: f.predlohaAkordy,
            },
          },
          vstupy: predelava ? { hudbaPredloha: f.predloha } : {},
        },
        { cesta: "/hudba", stitek: tk("Hudba"), zadani: f.styl.trim(), modelTitle: motor.nazev, pomer: `${delka} s` },
        KLIC_HUDBA,
        { ...f },
      ),
  });

  const comfy = useDuvodComfy();
  const duvod = comfy
    ? comfy
    : !f.styl.trim()
    ? t("Popiš styl skladby — žánr, nástroje, náladu.")
    : predelava && !f.predloha
      ? t("Vyber nahrávku, ze které se má vzít melodie.")
      : ace && f.styl.trim().length + f.text.length > ACE_MAX_ZNAKU
        ? t("Styl a text písně mají dohromady víc než 4096 znaků — tolik ACE Music nepřijme. Zkrať je.")
        : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn: [t(rezim.nazev), `${delka} s`, predelava ? null : t(plan.nazev)].filter(Boolean).join(" · "),
    pole: (
      <div className="grid gap-3">
        <div className="pole-zadani grid gap-5 p-4 sm:p-5">
          <div className="text-[17px] font-semibold text-hi">{t("Skladba")}</div>
          <label className="grid gap-2">
            <span className="nadpis-sekce">{t("Styl")}</span>
            <Pole hodnota={f.styl} onChange={(styl) => uprav({ styl })} placeholder={t("Žánr, nástroje, nálada, hlas zpěváka…")} radku={3} />
          </label>
          <TlacitkoPrekladu pole={[{ text: f.styl, nastav: (styl) => uprav({ styl }) }]} />
          <label className="grid gap-2">
            <span className="nadpis-sekce">{t("Text písně (nepovinný)")}</span>
            <Pole hodnota={f.text} onChange={(text) => uprav({ text })} placeholder={ace ? t("Sloky a refrén v jazyce písně; prázdné = instrumentálka") : t("Sloky a refrén anglicky; prázdné = instrumentálka")} radku={8} />
          </label>
          <div className="flex flex-wrap items-center justify-end gap-3">
            {duvod ? <span className="min-w-0 flex-1 text-right text-[13px] leading-snug text-mid">{duvod}</span> : null}
            <button
              type="button"
              onClick={odesli}
              disabled={!!duvod || odeslani.isPending}
              title={duvod ?? undefined}
              className="cta-zvednute inline-flex h-12 shrink-0 items-center gap-2 whitespace-nowrap vypln-cta rounded-tlacitko px-6 text-[15px] font-bold transition-[filter,transform,box-shadow]"
            >
              <Music size={18} />
              {odeslani.isPending ? t("Odesílá se…") : t("Vygenerovat skladbu")}
            </button>
          </div>
        </div>
        <ChybaUlohy text={odeslani.isError ? (odeslani.error as Error).message : null} />
        {podPolem}
      </div>
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Model")}>
          <VyberModelu modely={jenViditelne(MOTORY, motor.id, (m) => m.id).map((m) => ({ id: m.id, title: m.nazev, popis: t(m.popis) }))} zvoleny={motor.id} onChange={(m) => uprav({ motor: m })} />
          {ace ? (
            <a href="https://acemusic.ai" target="_blank" rel="noreferrer" className="text-sm font-semibold text-akcent underline underline-offset-2">
              ACE Music
            </a>
          ) : null}
        </Sekce>
        {motor.predelat ? (
          <Sekce nazev={t("Odkud vzít melodii")}>
            <p className="text-xs text-low">{t("Buď si ji model vymyslí, nebo ji vezme z nahrávky, kterou mu dáš")}</p>
            <VyberPilulek moznosti={REZIMY.map((r) => ({ id: r.id, nazev: t(r.nazev), title: t(r.popis) }))} zvolena={rezim.id} onChange={(r) => uprav({ rezim: r })} />
          </Sekce>
        ) : null}
        {predelava ? (
          <Sekce nazev={t("Nahrávka")}>
            <VyberNahravky jmeno={f.predloha || null} onChange={(j) => uprav({ predloha: j ?? "" })} />
            <Prepinac zapnuto={f.predlohaAkordy} onChange={(predlohaAkordy) => uprav({ predlohaAkordy })} popisek={t("Převzít i akordy")} />
          </Sekce>
        ) : null}
        <Sekce nazev={ace ? t("Délka písně") : t("Délka (nejvýše)")} vpravo={<span className="text-sm font-semibold tabular-nums text-akcent">{delka} s</span>}>
          <Posuvnik
            popisek=""
            hodnota={delka}
            min={motor.min}
            max={motor.max}
            krok={1}
            onChange={(s) => uprav(ace ? { aceSeconds: s } : { maxSeconds: s })}
            format={() => ""}
            nazevProCtecku={ace ? t("Délka písně") : t("Délka (nejvýše)")}
            hodnotaProCtecku={`${delka} s`}
          />
          {ace ? (
            <p className="text-xs text-low">
              {t("Píseň bude mít přesně tuhle délku — text jí má odpovídat. Tříminutová píseň ≈ dvě sloky, předrefrén, dva až tři refrény a bridge. Na krátký text model opakuje, na dlouhý ho přeskakuje.")}
            </p>
          ) : null}
        </Sekce>
        {!predelava ? (
          <Pokrocile souhrn={t(plan.nazev)}>
            <Sekce nazev={t("Plán skladby")}>
              <VyberPilulek moznosti={plany.map((p) => ({ id: p.id, nazev: t(p.nazev), title: t(p.popis) }))} zvolena={plan.id} onChange={(p) => uprav({ plan: p })} />
              <p className="text-xs text-low">{t(plan.popis)}</p>
            </Sekce>
          </Pokrocile>
        ) : null}
      </>
    ),
  });
}
