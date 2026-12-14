import { useEffect, useState, type ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Brush, Paintbrush, X } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { nahrajObrazek } from "../api/comfy";
import { nactiLory } from "../api/server";
import { useFormular } from "../stav/formular";
import { Pokrocile, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { nahledVstupu, PoleFotky, useFotky } from "../ui/Fotky";
import { EditorMasky } from "../ui/EditorMasky";
import { BARVA_RAMECKU, rameckyMasky } from "../ui/odstraneni";
import { loryProModel, type ModelDomalovani } from "../ui/lory";
import { Pilulka, Posuvnik, Varovani } from "../ui/prvky";
import { VyberLory, VyberPilulek } from "../ui/vyber";
import { lokal, t, tk } from "../i18n";
import { useViditelneVolby } from "../karty/skryte";

export const KLIC_DOMALOVAT = "pocketcomfy.domalovat";
export const LORA_ODSTRANENI = "Qwen-Image-2.1-Object-Remover-Bbox-turbo-4000.safetensors";

type Rezim = "MASKA" | "ROZSIRIT" | "ODSTRANIT";
type Smer = "DOLU" | "NAHORU" | "VLEVO" | "VPRAVO";

interface Formular {
  fotka: string;
  maska: string;
  prompt: string;
  model: ModelDomalovani;
  lora: string;
  loraSila: number;
  sila: number;
  rezim: Rezim;
  smery: Smer[];
  procenta: Partial<Record<Smer, number>>;
}

const VYCHOZI: Formular = {
  fotka: "",
  maska: "",
  prompt: "",
  model: "FILL",
  lora: "",
  loraSila: 0.9,
  sila: 1,
  rezim: "MASKA",
  smery: ["DOLU"],
  procenta: {},
};

const PROCENT_VYCHOZI = 40;
const PROCENT_MIN = 10;
const PROCENT_MAX = 100;
const PODIL_VAROVANI = 45;

const MODELY: { id: ModelDomalovani; nazev: string; popis: string }[] = [
  { id: "FILL", nazev: "Flux Fill", popis: tk("Domaluje do masky to, co popíšeš — na tohle je trénovaný") },
  { id: "KLEIN", nazev: "FLUX.2 Klein", popis: tk("Rychlejší (4 kroky), ale poslouchá příkazy — „dej mu plnovous“") },
  { id: "QWEN21", nazev: "Qwen Image 2.1", popis: tk("Nejlíp drží podobu lidí, ale je nejpomalejší (25 kroků)") },
];
const REZIMY: { id: Rezim; nazev: string }[] = [
  { id: "MASKA", nazev: tk("Domalovat do masky") },
  { id: "ROZSIRIT", nazev: tk("Rozšířit obrázek") },
  { id: "ODSTRANIT", nazev: tk("Odstranit předmět") },
];
const SMERY: { id: Smer; nazev: string }[] = [
  { id: "DOLU", nazev: tk("Dolů") },
  { id: "NAHORU", nazev: tk("Nahoru") },
  { id: "VLEVO", nazev: tk("Vlevo") },
  { id: "VPRAVO", nazev: tk("Vpravo") },
];

function podilFotky(f: Formular): number {
  const dil = (s: Smer) => (f.smery.includes(s) ? (f.procenta[s] ?? PROCENT_VYCHOZI) / 100 : 0);
  const w = 1 + dil("VLEVO") + dil("VPRAVO");
  const h = 1 + dil("NAHORU") + dil("DOLU");
  return Math.floor(100 / (w * h) + 1e-9);
}

function NahledRozsireni({ adresa, f, rozmer }: { adresa: string; f: Formular; rozmer: { w: number; h: number } | null }) {
  const dil = (s: Smer) => (f.smery.includes(s) ? (f.procenta[s] ?? PROCENT_VYCHOZI) / 100 : 0);
  const l = dil("VLEVO"), r = dil("VPRAVO"), n = dil("NAHORU"), d = dil("DOLU");
  if ((!l && !r && !n && !d) || !rozmer) return null;
  const sirka = 1 + l + r;
  const vyska = 1 + n + d;
  const pruh = (styl: React.CSSProperties, popis: string, svisly: boolean) => (
    <div
      className="absolute flex items-center justify-center text-[11px] font-semibold text-hi"
      style={{
        ...styl,
        backgroundImage: "repeating-linear-gradient(45deg, color-mix(in srgb, var(--barva-primarni) 28%, transparent) 0 6px, transparent 6px 12px)",
      }}
    >
      <span className={"rounded-full bg-zavoj/75 px-2 py-0.5 " + (svisly ? "[writing-mode:vertical-rl]" : "")}>{popis}</span>
    </div>
  );
  return (
    <div className="pointer-events-none absolute inset-0 flex items-center justify-center bg-plocha1" aria-hidden>
      {                                                                        }
      <div className="relative max-h-full max-w-full border border-dashed border-primarni/70" style={{ aspectRatio: `${rozmer.w * sirka} / ${rozmer.h * vyska}`, height: "100%" }}>
        <img
          src={adresa}
          alt=""
          className="absolute"
          style={{ left: `${(l / sirka) * 100}%`, top: `${(n / vyska) * 100}%`, width: `${(1 / sirka) * 100}%`, height: `${(1 / vyska) * 100}%` }}
        />
        {n ? pruh({ left: 0, right: 0, top: 0, height: `${(n / vyska) * 100}%` }, `+${Math.round(n * 100)} %`, false) : null}
        {d ? pruh({ left: 0, right: 0, bottom: 0, height: `${(d / vyska) * 100}%` }, `+${Math.round(d * 100)} %`, false) : null}
        {l ? pruh({ left: 0, top: `${(n / vyska) * 100}%`, bottom: `${(d / vyska) * 100}%`, width: `${(l / sirka) * 100}%` }, `+${Math.round(l * 100)} %`, true) : null}
        {r ? pruh({ right: 0, top: `${(n / vyska) * 100}%`, bottom: `${(d / vyska) * 100}%`, width: `${(r / sirka) * 100}%` }, `+${Math.round(r * 100)} %`, true) : null}
      </div>
    </div>
  );
}

function useRozmer(jmeno: string) {
  const [r, setR] = useState<{ jmeno: string; w: number; h: number } | null>(null);
  useEffect(() => {
    if (!jmeno) return;
    const img = new Image();
    img.addEventListener("load", () => setR({ jmeno, w: img.naturalWidth, h: img.naturalHeight }), { once: true });
    img.src = nahledVstupu(jmeno, false);
  }, [jmeno]);
  return r && r.jmeno === jmeno ? r : null;
}

function RameckyOdstraneni({ maska }: { maska: string }) {
  const r = useQuery({ queryKey: ["ramecky", maska], queryFn: () => rameckyMasky(nahledVstupu(maska, false)), staleTime: Infinity });
  if (!r.data) return null;
  const { w, h, ramecky, tloustka } = r.data;
  return (
    <svg viewBox={`0 0 ${w} ${h}`} preserveAspectRatio="none" className="pointer-events-none absolute inset-0 h-full w-full" aria-hidden>
      {ramecky.map((o) => (
        <rect
          key={`${o.x0}-${o.y0}`}
          x={o.x0 + tloustka / 2}
          y={o.y0 + tloustka / 2}
          width={Math.max(0, o.x1 - o.x0 - tloustka)}
          height={Math.max(0, o.y1 - o.y0 - tloustka)}
          fill="none"
          stroke={BARVA_RAMECKU}
          strokeWidth={tloustka}
        />
      ))}
    </svg>
  );
}

export function FormularDomalovat({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_DOMALOVAT, VYCHOZI);
  const jenViditelne = useViditelneVolby("INPAINT");
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "", maska: "" })));
  const lory = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false });
  const vsechnyLory = lory.data ?? [];
  const [maluje, setMaluje] = useState(false);
  const rozmer = useRozmer(f.fotka);

  const odstraneniDostupne = f.model === "QWEN21" && vsechnyLory.includes(LORA_ODSTRANENI);
  const rezim: Rezim = f.rezim === "ODSTRANIT" && !odstraneniDostupne ? "MASKA" : f.rezim;
  const odstranit = rezim === "ODSTRANIT";
  const masku = rezim !== "ROZSIRIT";
  const chceZadani = rezim !== "ODSTRANIT";
  const rezimy = REZIMY.filter((r) => r.id !== "ODSTRANIT" || odstraneniDostupne);
  const nabidkaLor = loryProModel(masku ? f.model : "QWEN21", vsechnyLory);
  const loraPlati = !odstranit && f.lora !== "" && nabidkaLor.includes(f.lora);
  const model = MODELY.find((m) => m.id === f.model) ?? MODELY[0];
  const podil = podilFotky(f);

  const ulozeniMasky = useMutation({
    mutationFn: (soubor: File) => nahrajObrazek(soubor),
    onSuccess: (jmeno) => {
      uprav({ maska: jmeno });
      setMaluje(false);
    },
  });

  const odeslani = useMutation({
    mutationFn: async () => {
      const fotka = f.fotka;
      const maska = masku ? f.maska : "";
      const procenta = Object.fromEntries(SMERY.map((s) => [s.id, f.procenta[s.id] ?? PROCENT_VYCHOZI]));
      return odesliBeh(
        {
          karta: "INPAINT",
          zadani: {
            inpaintScene: {
              source: fotka,
              sirka: rozmer?.w ?? 0,
              vyska: rozmer?.h ?? 0,
              mask: maska || null,
              prompt: chceZadani ? f.prompt.trim() : "",
              model: odstranit || !masku ? "QWEN21" : f.model,
              lora: loraPlati ? f.lora : "",
              loraSila: f.loraSila,
              sila: f.sila,
              rezim,
              smery: f.smery,
              procenta,
            },
          },
          vstupy: { obrazky: masku ? [fotka, maska] : [fotka] },
        },
        {
          cesta: "/domalovat",
          stitek: tk("Domalovat"),
          zadani: (chceZadani ? f.prompt.trim() : "") || t(REZIMY.find((r) => r.id === rezim)!.nazev),
          modelTitle: odstranit || !masku ? "Qwen Image 2.1" : model.nazev,
          pomer: t(REZIMY.find((r) => r.id === rezim)!.nazev),
        },
        KLIC_DOMALOVAT,
        { ...f },
      );
    },
  });

  const duvod = !f.fotka
    ? masku
      ? t("Vyber fotku, do které se má domalovávat.")
      : t("Vyber fotku, kterou chceš rozšířit.")
    : odstranit && !f.maska
      ? t("Začmárej prstem předmět, který má zmizet.")
      : masku && !f.maska
        ? t("Začmárej prstem místo, které se má přemalovat.")
        : !masku && !f.smery.length
          ? t("Vyber aspoň jeden směr, kam se má fotka rozšířit.")
          : masku && chceZadani && !f.prompt.trim()
            ? t("Napiš, co má na zamaskovaném místě být.")
            : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  const podtitulekFotky = !masku
    ? t("Štětec tady není potřeba — nové místo si graf označí sám")
    : f.maska
      ? t("Maska je namalovaná — klepnutím na štětec ji předěláš")
      : f.fotka
        ? null
        : odstranit
        ? t("Vyber fotku a pak myší nebo prstem začmárej předmět")
        : t("Vyber fotku a pak myší nebo prstem začmárej místo, které se má přemalovat");

  const prepniSmer = (s: Smer) => uprav((x) => ({ smery: x.smery.includes(s) ? x.smery.filter((y) => y !== s) : [...x.smery, s] }));

  const zadani = chceZadani ? (
    <div className="grid gap-2 rounded-xl border border-obrys bg-pozadi/40 p-3">
      <div className="text-sm font-semibold text-hi">{masku ? t("Co má na tom místě být") : t("Co má na přilepeném místě být (nepovinné)")}</div>
      <p className="text-xs text-low">
        {!masku
          ? t("Můžeš nechat prázdné — model scénu dotáhne podle fotky")
          : f.model === "FILL"
            ? t("Popiš to jako výsledný obraz, ne jako příkaz")
            : t("Tenhle model poslouchá příkazy — napiš, co se s tím místem má stát")}
      </p>
      <div className="relative">
        <textarea
          value={f.prompt}
          onChange={(e) => uprav({ prompt: e.target.value })}
          placeholder={
            !masku
              ? t("celá postava, nohy v džínách a botách, dlážděný chodník")
              : f.model === "FILL"
                ? t("dřevěná lavička pod stromem, dopolední světlo")
                : t("posaď ho na dřevěnou lavičku pod stromem")
          }
          rows={3}
          className="w-full resize-y rounded-xl border border-obrys bg-pozadi px-3 py-2.5 pr-9 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
        />
        {f.prompt ? (
          <button type="button" onClick={() => uprav({ prompt: "" })} title={t("Smazat")} aria-label={t("Smazat")} className="absolute right-2 top-2 rounded-full p-1 text-low hover:text-hi">
            <X size={16} />
          </button>
        ) : null}
      </div>
    </div>
  ) : null;

  const souhrnNastaveni = [model.nazev, loraPlati ? "LoRA" : null, f.model === "FILL" && f.sila < 1 ? t("síla {sila}", { sila: f.sila.toLocaleString(lokal(), { minimumFractionDigits: 2 }) }) : null]
    .filter(Boolean)
    .join(" · ");

  return ramec({
    souhrn: [t(REZIMY.find((r) => r.id === rezim)!.nazev), masku && !odstranit ? model.nazev : "Qwen Image 2.1"].join(" · "),
    pole: (
      <>
        <PoleFotky
          fotka={f.fotka || null}
          api={fotky}
          onOdeslat={odesli}
          textVyber={odstranit ? t("Fotka") : masku ? t("Fotka, do které se maluje") : t("Fotka, která se rozšíří")}
          info={podtitulekFotky}
          popisek={rezim === "ODSTRANIT" ? t("Odstranit předmět") : rezim === "ROZSIRIT" ? t("Rozšířit obrázek") : t("Domalovat do masky")}
          ikona={<Paintbrush size={18} />}
          duvod={duvod}
          chyba={odeslani.isError ? (odeslani.error as Error).message : ulozeniMasky.isError ? (ulozeniMasky.error as Error).message : fotky.chyba}
          odesila={odeslani.isPending}
          naFotce={
            !masku && f.fotka ? (
              <NahledRozsireni adresa={nahledVstupu(f.fotka, false)} f={f} rozmer={rozmer} />
            ) : masku && f.fotka ? (
              <>
                {f.maska && odstranit ? <RameckyOdstraneni maska={f.maska} /> : null}
                {f.maska && !odstranit ? (
                  <img src={nahledVstupu(f.maska)} alt="" className="pointer-events-none absolute inset-0 h-full w-full object-contain opacity-40 mix-blend-screen" />
                ) : null}
                <button
                  type="button"
                  onClick={() => setMaluje(true)}
                  title={t("Malovat masku")}
                  aria-label={t("Malovat masku")}
                  className={"absolute bottom-2 left-2 inline-flex items-center gap-1.5 rounded-full bg-zavoj/75 px-3 py-1.5 text-xs font-semibold " + (f.maska ? "text-ok" : "text-akcent")}
                >
                  <Brush size={16} /> {t("Malovat masku")}
                </button>
              </>
            ) : null
          }
          predTlacitkem={zadani}
          pod={podPolem}
        />
        {maluje && f.fotka ? (
          <EditorMasky
            adresaFotky={nahledVstupu(f.fotka, false)}
            titulek={odstranit ? t("Začmárej předmět, který zmizí") : t("Začmárej místo, které se přemaluje")}
            podtitulek={
              odstranit
                ? t("Dvěma prsty přiblížíš na detaily.")
                : t("Maluj s malým přesahem — okraje se prolnou samy. ") + t("Dvěma prsty přiblížíš na detaily.")
            }
            vyzva={odstranit ? t("Nejdřív začmárej předmět") : t("Nejdřív začmárej místo")}
            onHotovo={(m) => ulozeniMasky.mutate(m)}
            onZavrit={() => setMaluje(false)}
          />
        ) : null}
      </>
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Co udělat")}>
          <VyberPilulek moznosti={rezimy.map((r) => ({ id: r.id, nazev: t(r.nazev) }))} zvolena={rezim} onChange={(r) => uprav({ rezim: r })} />
        </Sekce>

        {!masku ? (
          <Sekce nazev={t("Kam a o kolik")}>
            <div className="flex flex-wrap gap-2">
              {SMERY.map((s) => (
                <Pilulka key={s.id} aktivni={f.smery.includes(s.id)} onClick={() => prepniSmer(s.id)}>
                  {(f.smery.includes(s.id) ? "✓ " : "") + t(s.nazev)}
                </Pilulka>
              ))}
            </div>
            {SMERY.filter((s) => f.smery.includes(s.id)).map((s) => (
              <Posuvnik
                key={s.id}
                popisek={t(s.nazev)}
                hodnota={f.procenta[s.id] ?? PROCENT_VYCHOZI}
                min={PROCENT_MIN}
                max={PROCENT_MAX}
                krok={5}
                format={(v) => `${v} %`}
                onChange={(v) => uprav((x) => ({ procenta: { ...x.procenta, [s.id]: v } }))}
              />
            ))}
            {f.smery.length && podil < PODIL_VAROVANI ? <Varovani text={t("Fotka zabere jen {podil} % obrázku. Spolehlivější je rozšířit dvakrát.", { podil })} /> : null}
          </Sekce>
        ) : null}

        {!masku ? (
          <Sekce nazev={t("Doplňková LoRA")}>
            <VyberLory nabidka={nabidkaLor} vybrana={f.lora} sila={f.loraSila} onVybrat={(lora) => uprav({ lora })} onSila={(loraSila) => uprav({ loraSila })} />
          </Sekce>
        ) : null}

        {masku && !odstranit ? (
          <Pokrocile souhrn={souhrnNastaveni}>
            <Sekce nazev={t("Čím domalovat")}>
              <p className="text-xs text-low">{t("Když se výsledek nepovede, zkus jiný model — každý kreslí jinak")}</p>
              <VyberModelu
                modely={jenViditelne(MODELY, f.model, (m) => m.id).map((m) => ({ id: m.id, title: m.nazev, popis: t(m.popis) }))}
                zvoleny={f.model}
                onChange={(m) => uprav({ model: m })}
              />
            </Sekce>
            <Sekce nazev={t("Doplňková LoRA")}>
              <VyberLory nabidka={nabidkaLor} vybrana={f.lora} sila={f.loraSila} onVybrat={(lora) => uprav({ lora })} onSila={(loraSila) => uprav({ loraSila })} />
            </Sekce>
            {f.model === "FILL" ? (
              <Sekce nazev={t("Síla přemalování")}>
                <p className="text-xs text-low">{t("Kolik z původního místa se smí zahodit")}</p>
                <Posuvnik popisek={t("Síla")} hodnota={f.sila} min={0.3} max={1} krok={0.05} format={(v) => v.toFixed(2)} onChange={(sila) => uprav({ sila })} />
                <p className="text-xs text-low">
                  {t("1,00 = pod maskou vzniká všechno znovu. Na dokreslení detailu (ne výměnu obsahu) zkus 0,50–0,70 — tvar a póza zůstanou.")}
                </p>
              </Sekce>
            ) : null}
          </Pokrocile>
        ) : null}
      </>
    ),
  });
}
