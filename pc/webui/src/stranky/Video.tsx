import { type ReactNode } from "react";
import { Clapperboard } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { PoleZadani, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, NastaveniVidea, PLANOVACE, RadaFotek, SAMPLERY, VolbaVyctu, VyberZeSeznamu, ZAKLAD, nazevPomeru, param, paramsBehu, useKartaBehu,
  useUnetyH3, type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { TlacitkoVylepseni, pomerProVylepseni } from "../ui/VylepsitZadani";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";
import { nazevKarty } from "../i18n/karty";

import { KLIC_VIDEO_BEH } from "../api/odeslat";

const TECHNICKE_CASTI = /^(minimax|h3|fl2va|fl2v|pruned|int8|fp8|fp16|bf16|fp32|convrot|comfyui|scaled|ema|safetensors|\d+step|step\d*|r\d+|test\d*|w\d+a\d+|s\d|beta\d*|datafree)$/i;

function nazevModeluVidea(soubor: string): string {
  const casti = soubor
    .replace(/\.[a-z0-9]+$/i, "")
    .split(/[\s_-]+/)
    .filter((c) => c && !TECHNICKE_CASTI.test(c));
  if (!casti.length) return t("MiniMax H3 (základní model)");
  const nazev = casti.join(" ");
  return t("MiniMax H3 – {nazev}", { nazev: nazev.charAt(0).toUpperCase() + nazev.slice(1) });
}

interface Formular extends ZakladFormulare {
  zadani: string;
  fotky: Soubor[];
}

const VYCHOZI: Formular = { ...ZAKLAD, zadani: "", fotky: [] };
const DELKY = [3, 5, 7, 9, 12, 15];
const PRVNI_PRUCHOD = [0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 1.0];
const MAX_REFERENCI = 4;

export function FormularVideo({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, upravParams, odeslani, krok } = useKartaBehu<Formular>(KLIC_VIDEO_BEH, VYCHOZI);
  const unety = useUnetyH3();
  const p = <T,>(jmeno: string, nahradni: T) => param<T>(popis.data, f, jmeno, nahradni);
  const titul = nazevKarty("threestep", t(karta("THREESTEP").title));
  const sekundy = p("seconds", 8);
  const pomer = p("aspect", "LANDSCAPE_16_9");

  const duvod = !f.zadani.trim() ? t("Napiš, co se má ve videu dít.") : popis.isError ? (popis.error as Error).message : !popis.data ? t("Načítá se nabídka…") : null;
  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    odeslani.mutate({
      telo: { karta: "THREESTEP", zadani: { params: paramsBehu(f, { prompt: f.zadani.trim() }) }, vstupy: { obrazky: f.fotky.map((s) => s.jmeno) } },
      info: { zadani: f.zadani.trim(), nazev: titul, pomer: nazevPomeru(pomer), sekundy, cesta: karta("THREESTEP").cesta },
    });
  };

  return ramec({
    souhrn: [titul, nazevPomeru(pomer), `${sekundy} s`].join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.zadani}
        onChange={(v) => uprav({ zadani: v })}
        onOdeslat={odesli}
        placeholder={t("Popiš, co se má ve videu dít — jednoduše a bez záporů")}
        popisek={t("Vygenerovat video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        pod={
          <>
            <KrokBehu krok={krok} />
            <TlacitkoVylepseni
              text={f.zadani}
              nastav={(v) => uprav({ zadani: v })}
              telo={
                f.fotky.length
                  ? { druh: "reference", fotky: f.fotky.map((s) => s.jmeno), sekundy, pomer: pomerProVylepseni(pomer) }
                  : { druh: "h3", sekundy, pomer: pomerProVylepseni(pomer) }
              }
            />
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Podoba (reference)")}>
          <RadaFotek fotky={f.fotky} onChange={(fotky) => uprav({ fotky })} max={MAX_REFERENCI} popisek={t("Reference")} />
        </Sekce>
        {                                                                                                     }
        <Posuvnik
          popisek={t("Délka videa")}
          hodnota={Math.max(0, DELKY.indexOf(sekundy))}
          min={0}
          max={DELKY.length - 1}
          krok={1}
          onChange={(i) => upravParams({ seconds: DELKY[Math.round(i)] })}
          format={(i) => `${DELKY[Math.round(i)]} s`}
        />
        <NastaveniVidea
          popis={popis.data}
          f={f}
          upravParams={upravParams}
          uprav={uprav}
          ovlada={{ pomer: true, lora: true, shiftZvuku: true }}
          pokrocileNavic={
            <div className="grid gap-4">
              <div className="grid gap-1.5">
                <span className="text-sm text-mid">{t("Velikost prvního náčrtu videa")}</span>
                <span className="text-xs text-low">{t("Video se nejdřív spočítá v malém a pak zvětší. Větší náčrt = víc detailů, ale pomalejší.")}</span>
                <div className="flex flex-wrap gap-1.5">
                  {PRVNI_PRUCHOD.map((v) => (
                    <Pilulka key={v} aktivni={v === p("tkMpx", 0.2)} onClick={() => upravParams({ tkMpx: v })}>
                      {v} MPx
                    </Pilulka>
                  ))}
                </div>
              </div>
              <Posuvnik popisek={t("Počet kroků (víc = pečlivější, pomalejší)")} hodnota={p("tkKroky", 3)} min={2} max={10} krok={1} onChange={(v) => upravParams({ tkKroky: v })} />
              {                                                                                           }
              <details className="group/tech rounded-xl border border-obrys px-3 py-2">
                <summary className="cursor-pointer text-sm font-semibold text-mid hover:text-hi">{t("Technické nastavení výpočtu (pro zkušené)")}</summary>
                <div className="mt-3 grid gap-4">
                  <span className="text-xs text-low">{t("Když nevíš, nech výchozí hodnoty — jsou nastavené pro tenhle model.")}</span>
                  <Posuvnik popisek={t("Zvětšení náčrtu")} hodnota={p("tkZvetseni", 1.5811)} min={1} max={2} krok={0.05} onChange={(v) => upravParams({ tkZvetseni: v })} format={(v) => `×${v.toFixed(2)}`} />
                  <VyberZeSeznamu popisek={t("Metoda výpočtu (sampler)")} hodnota={p("tkSampler", "euler")} moznosti={SAMPLERY.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ tkSampler: v })} />
                  <VyberZeSeznamu popisek={t("Průběh výpočtu (scheduler)")} hodnota={p("tkScheduler", "simple")} moznosti={PLANOVACE.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ tkScheduler: v })} />
                  <Posuvnik popisek={t("Posun šumu (sigma shift)")} hodnota={p("tkShiftObraz", 12)} min={1} max={20} krok={0.5} onChange={(v) => upravParams({ tkShiftObraz: v })} />
                  <VyberModelu
                    popisek={t("Jiný soubor modelu")}
                    zvoleny={p("tkUnet", "")}
                    modely={[
                      { id: "", title: t("Doporučený model") },
                      ...(unety.data ?? [])
                        .filter((n) => !/ref2va|singularity|image/i.test(n))
                        .map((n) => ({ id: n, title: nazevModeluVidea(n) })),
                    ]}
                    onChange={(v) => upravParams({ tkUnet: v })}
                  />
                  <span className="text-xs text-low">{t("Ostatní modely jsou upravené verze modelu videa, které sis stáhl k jiným kartám. Mění styl a detail. Pokud si nejsi jistý, nech doporučený model.")}</span>
                </div>
              </details>
              {f.fotky.length ? (
                <div className="grid gap-1.5">
                  <span className="text-sm text-mid">{t("Věrnost referencí")}</span>
                  <VolbaVyctu hodnoty={["max", "match"]} zvolena={p("tkVernost", "max")} popisky={{ max: tk("Maximální detail"), match: tk("Vyvážené") }} onChange={(h) => upravParams({ tkVernost: h })} />
                </div>
              ) : null}
            </div>
          }
        />
      </>
    ),
  });
}
