import { type ReactNode } from "react";
import { Clapperboard } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, NastaveniVidea, PLANOVACE, RadaFotek, SAMPLERY, VolbaVyctu, VyberZeSeznamu, ZAKLAD, nazevPomeru, param, paramsBehu, useKartaBehu,
  useUnetyH3, type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { TlacitkoVylepseni, pomerProVylepseni } from "../ui/VylepsitZadani";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";
import { nazevKarty } from "../i18n/karty";

import { KLIC_VIDEO_BEH } from "../api/odeslat";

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
        <Sekce nazev={t("Délka")}>
          <div className="flex flex-wrap gap-1.5">
            {DELKY.map((s) => (
              <Pilulka key={s} aktivni={s === sekundy} onClick={() => upravParams({ seconds: s })}>
                {s} s
              </Pilulka>
            ))}
          </div>
        </Sekce>
        <NastaveniVidea
          popis={popis.data}
          f={f}
          upravParams={upravParams}
          uprav={uprav}
          ovlada={{ pomer: true, lora: true, shiftZvuku: true }}
          pokrocileNavic={
            <div className="grid gap-4">
              <div className="grid gap-1.5">
                <span className="text-sm text-mid">{t("Rozlišení – První průchod")}</span>
                <div className="flex flex-wrap gap-1.5">
                  {PRVNI_PRUCHOD.map((v) => (
                    <Pilulka key={v} aktivni={v === p("tkMpx", 0.2)} onClick={() => upravParams({ tkMpx: v })}>
                      {v} MPx
                    </Pilulka>
                  ))}
                </div>
              </div>
              <Posuvnik popisek={t("Zvětšení v latentu")} hodnota={p("tkZvetseni", 1.5811)} min={1} max={2} krok={0.05} onChange={(v) => upravParams({ tkZvetseni: v })} format={(v) => `×${v.toFixed(2)}`} />
              <Posuvnik popisek={t("Vzorkování – Počet kroků")} hodnota={p("tkKroky", 3)} min={2} max={10} krok={1} onChange={(v) => upravParams({ tkKroky: v })} />
              <VyberZeSeznamu popisek="Sampler" hodnota={p("tkSampler", "euler")} moznosti={SAMPLERY.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ tkSampler: v })} />
              <VyberZeSeznamu popisek={t("Plánovač (scheduler)")} hodnota={p("tkScheduler", "simple")} moznosti={PLANOVACE.map((s) => ({ id: s, nazev: s }))} onChange={(v) => upravParams({ tkScheduler: v })} />
              <Posuvnik popisek={t("Sigma shift – obraz")} hodnota={p("tkShiftObraz", 12)} min={1} max={20} krok={0.5} onChange={(v) => upravParams({ tkShiftObraz: v })} />
              <VyberZeSeznamu
                popisek={t("Model – Váhy")}
                hodnota={p("tkUnet", "")}
                moznosti={[{ id: "", nazev: t("Z předlohy (fl2va)") }, ...(unety.data ?? []).map((n) => ({ id: n, nazev: n }))]}
                onChange={(v) => upravParams({ tkUnet: v })}
              />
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
