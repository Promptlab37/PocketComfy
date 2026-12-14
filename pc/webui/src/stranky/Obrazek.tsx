import { useMemo, type ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Sparkles } from "lucide-react";
import { useNavigate } from "react-router";
import { nactiNabidkuObrazku, TEXT_SERVER_NEODPOVIDA } from "../api/jadro";
import { aspektJadra, odesliBeh, usePopisKaret } from "../api/beh";
import { KLIC_OBRAZEK, zapis } from "../api/odeslat";
import { KLIC_UPRAVA } from "../api/odeslatKarty";
import { nactiLory } from "../api/server";
import { useFormular } from "../stav/formular";
import { Chyba, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Pokrocile, Sekce, VyberModelu, VyberPomeru, type CastiFormulare } from "../ui/formular";
import { VolbaSeedu } from "../ui/volby";
import { RadekFotek, useFotky } from "../ui/Fotky";
import { PrepinacVylepseni } from "../ui/VylepsitZadani";
import { DveLory, type VolbaLory } from "../ui/vyber";
import { loryProMotor, type MotorObrazku } from "../ui/lory";
import { rozmeryH3, sceneH3, VolbyH3Image, VYCHOZI_H3, type VolbyH3 } from "../ui/h3image";
import { t, tk, tn } from "../i18n";
import { useViditelneVolby } from "../karty/skryte";

interface Formular {
  zadani: string;
  model: string;
  pomer: string;
  kroky: number | null;
  cfg: number | null;
  seedNahodny: boolean;
  seed: number;
  loryModelu: Record<string, VolbaLory[]>;
  flux3Pup: boolean;
  qwen21Vylepsit: boolean;
  sensenovaVylepsit: boolean;
  obrazekVylepsit: boolean;
  qwen21Dvak: boolean;
  qwen21Detailer: boolean;
  sensenovaTurbo: boolean;
  sensenovaSamooprava: boolean;
  h3: VolbyH3;
}

const VYCHOZI: Formular = {
  zadani: "",
  model: "",
  pomer: "16:9",
  kroky: null,
  cfg: null,
  seedNahodny: true,
  seed: 0,
  loryModelu: {},
  flux3Pup: true,
  qwen21Vylepsit: true,
  sensenovaVylepsit: true,
  obrazekVylepsit: true,
  qwen21Dvak: false,
  qwen21Detailer: false,
  sensenovaTurbo: false,
  sensenovaSamooprava: true,
  h3: VYCHOZI_H3,
};

const KROKY_MIN = 1;

const MOTOR: Record<string, MotorObrazku> = {
  qwen21: "QWEN21",
  h3image: "H3IMAGE",
  ming: "MING",
  flux3: "FLUX3",
  sensenova: "SENSENOVA",
  klein: "KLEIN",
  ernie: "ERNIE",
};

const POLE_VYLEPSENI = (model: string): "flux3Pup" | "qwen21Vylepsit" | "sensenovaVylepsit" | "obrazekVylepsit" =>
  model === "flux3" ? "flux3Pup" : model === "qwen21" ? "qwen21Vylepsit" : model === "sensenova" ? "sensenovaVylepsit" : "obrazekVylepsit";

export function FormularObrazek({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const nabidka = useQuery({ queryKey: ["obrazek", "nabidka"], queryFn: nactiNabidkuObrazku });
  const popis = usePopisKaret();
  const seznamLor = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false });
  const [f, uprav] = useFormular<Formular>(KLIC_OBRAZEK, VYCHOZI);
  const jenViditelne = useViditelneVolby("IMAGE");

  const modely = useMemo(() => nabidka.data?.modely ?? [], [nabidka.data]);
  const model = modely.find((m) => m.id === f.model) ?? modely.find((m) => m.id === nabidka.data?.vychozi) ?? modely[0];
  const h3 = model?.id === "h3image";
  const pomery = (nabidka.data?.pomery ?? []).filter((p) => !model || model.pomery.includes(p.id));
  const pomer = pomery.find((p) => p.id === f.pomer) ?? pomery[0];
  const kroky = f.kroky ?? model?.kroky ?? 20;
  const cfg = f.cfg ?? model?.cfg ?? 1;
  const motor = MOTOR[model?.id ?? ""] ?? "QWEN21";
  const navigace = useNavigate();
  const fotky = useFotky(1, (zmena) => {
    const nove = zmena([]);
    if (!nove.length) return;
    zapis(KLIC_UPRAVA, { fotky: nove, motor: motor === "ERNIE" ? "QWEN21" : motor, zadani: f.zadani.trim() ? f.zadani : "" });
    void navigace("/uprava");
  });
  const poleVylepseni = POLE_VYLEPSENI(model?.id ?? "");
  const vylepsit = f[poleVylepseni];
  const vzorkovani = model && model.id !== "sensenova" && model.id !== "ming";
  const sLorou = model && model.id !== "sensenova" && model.id !== "ming";
  const nabidkaLor = useMemo(() => loryProMotor(motor, seznamLor.data ?? []), [motor, seznamLor.data]);
  const lory = (model ? f.loryModelu[model.id] : undefined) ?? [];
  const h3Rozmer = rozmeryH3(f.h3, false);
  const rozmer = h3
    ? `${h3Rozmer[0]}×${h3Rozmer[1]}`
    : pomer && model && !(model.id === "qwen21" && f.qwen21Dvak) && model.id !== "sensenova" && model.id !== "ming"
      ? `${pomer.sirka}×${pomer.vyska}`
      : null;

  const odeslani = useMutation({
    mutationFn: async () => {
      if (!model || !pomer) throw new Error(t("Nabídka modelů se ještě nenačetla."));
      const zadani = f.zadani.trim();
      const formular = { ...f, model: model.id };
      if (h3) {
        return odesliBeh(
          {
            karta: "H3IMAGE",
            zadani: {
              params: { prompt: zadani, obrazekVylepsit: f.obrazekVylepsit },
              h3ImageScene: sceneH3(f.h3, { storyboard: false, prompt: zadani, dej: "", vylepsit: f.obrazekVylepsit }),
            },
            vstupy: {},
          },
          { cesta: "/obrazek", stitek: tk("Obrázek"), zadani, modelTitle: model.title, pomer: rozmer ?? "" },
          KLIC_OBRAZEK,
          formular,
        );
      }
      const aspekt = aspektJadra(popis.data, pomer.id);
      if (!aspekt) throw new Error(t("Nabídka modelů se ještě nenačetla."));
      const imageLoras = sLorou && lory.length ? { [model.id]: lory.filter((l) => l.name && l.strength > 0).slice(0, 2) } : {};
      return odesliBeh(
        {
          karta: "IMAGE",
          zadani: {
            params: {
              prompt: zadani,
              aspect: aspekt,
              zimageModel: model.id,
              zimageKroky: vzorkovani && f.kroky !== null ? kroky : 0,
              zimageCfg: vzorkovani && f.cfg !== null ? cfg : 0,
              qwen21Dvak: model.id === "qwen21" && f.qwen21Dvak,
              qwen21Detailer: model.id === "qwen21" && f.qwen21Detailer,
              qwen21Vylepsit: f.qwen21Vylepsit,
              flux3Pup: f.flux3Pup,
              sensenovaTurbo: f.sensenovaTurbo,
              sensenovaVylepsit: f.sensenovaVylepsit,
              sensenovaSamooprava: f.sensenovaSamooprava,
              obrazekVylepsit: f.obrazekVylepsit,
              imageLoras,
              seed: f.seedNahodny ? 0 : Math.max(0, Math.floor(f.seed)),
              randomSeed: f.seedNahodny,
            },
          },
          vstupy: {},
        },
        { cesta: "/obrazek", stitek: tk("Obrázek"), zadani, modelTitle: model.title, pomer: rozmer ?? pomer.id },
        KLIC_OBRAZEK,
        formular,
      );
    },
  });

  const duvod = !f.zadani.trim()
    ? t("Napiš, co má na obrázku být.")
    : !model || !pomer || !popis.data
      ? nabidka.isError || popis.isError
        ? t(TEXT_SERVER_NEODPOVIDA)
        : t("Načítá se nabídka modelů…")
      : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  const souhrnPokrocile = [
    vzorkovani ? tn(kroky, "{n} krok", "{n} kroky", "{n} kroků") : null,
    vzorkovani ? t("věrnost zadání {cfg}", { cfg }) : null,
    f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`,
  ]
    .filter(Boolean)
    .join(" · ");

  return ramec({
    souhrn: [model?.title, h3 ? null : pomer?.id, rozmer, lory.length && sLorou ? `LoRA ${lory.length}` : null].filter(Boolean).join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.zadani}
        onChange={(v) => uprav({ zadani: v })}
        onOdeslat={odesli}
        placeholder={h3 ? t("Liška v zasněženém lese, ranní světlo") : t("Popiš, co má na obrázku být — jednoduše a bez záporů")}
        prilohy={<RadekFotek fotky={[]} api={fotky} popisek={() => t("Fotka")} textPrvni={t("Přidat fotku (nepovinné)")} textDalsi={() => ""} />}
        popisek={t("Vygenerovat obrázek")}
        ikona={<Sparkles size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={
          <>
            <PrepinacVylepseni
              zapnuto={vylepsit}
              onChange={(v) => uprav({ [poleVylepseni]: v } as Partial<Formular>)}
              text={f.zadani}
              nastav={(zadani) => uprav({ zadani })}
            />
            {nabidka.isError ? <Chyba text={(nabidka.error as Error).message} /> : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Model")}>
          {nabidka.isPending ? <div className="pulz text-sm text-low">{t("Načítá se nabídka modelů…")}</div> : null}
          {!nabidka.isPending ? <VyberModelu modely={jenViditelne(modely, model?.id.toUpperCase(), (m) => m.id.toUpperCase()).map((m) => ({ ...m, popis: m.podtitul ? t(m.podtitul) : m.podtitul }))} zvoleny={model?.id} onChange={(id) => uprav({ model: id, kroky: null, cfg: null })} /> : null}
        </Sekce>

        {h3 ? (
          <VolbyH3Image v={f.h3} uprav={(z) => uprav((s) => ({ h3: { ...s.h3, ...z } }))} storyboard={false} nabidkaLor={nabidkaLor} />
        ) : (
          <>
            <Sekce nazev={t("Poměr stran")} vpravo={rozmer ? <span className="text-xs tabular-nums text-low">{t("{rozmer} px", { rozmer })}</span> : undefined}>
              <VyberPomeru pomery={pomery} zvoleny={pomer?.id} onChange={(id) => uprav({ pomer: id })} />
            </Sekce>

            {model?.id === "qwen21" ? (
              <Sekce nazev="Qwen Image 2.1">
                <Prepinac zapnuto={f.qwen21Dvak} onChange={(qwen21Dvak) => uprav({ qwen21Dvak })} popisek={t("Generovat ve 2K")} />
                <p className="text-xs text-low">
                  {t("Čtyřikrát víc pixelů, ale i delší výpočet.")}
                </p>
                <Prepinac zapnuto={f.qwen21Detailer} onChange={(qwen21Detailer) => uprav({ qwen21Detailer })} popisek={t("Víc drobných detailů")} />
              </Sekce>
            ) : null}

            {model?.id === "sensenova" ? (
              <Sekce nazev="SenseNova U1.6">
                <Prepinac zapnuto={f.sensenovaTurbo} onChange={(sensenovaTurbo) => uprav({ sensenovaTurbo })} popisek={t("Turbo")} />
                <p className="text-xs text-low">{t("Turbo použije 8 kroků místo 50. Rychlejší výpočet, méně detailu.")}</p>
                <Prepinac zapnuto={f.sensenovaSamooprava} onChange={(sensenovaSamooprava) => uprav({ sensenovaSamooprava })} popisek={t("Samooprava textu v obrázku")} />
                <p className="text-xs text-low">{t("Model si obrázek po vygenerování přečte a chybné nápisy opraví. Delší běh.")}</p>
              </Sekce>
            ) : null}

            {sLorou && model ? (
              <Sekce nazev={t("LoRA")}>
                <DveLory
                  model={model.title}
                  nabidka={nabidkaLor}
                  lory={lory}
                  onChange={(l) => uprav((s) => ({ loryModelu: { ...s.loryModelu, [model.id]: l } }))}
                />
              </Sekce>
            ) : null}

            <Pokrocile souhrn={souhrnPokrocile}>
              {vzorkovani ? (
                <>
                  <Posuvnik popisek={t("Kroky")} hodnota={kroky} min={KROKY_MIN} max={nabidka.data?.krokyMax ?? 50} krok={1} onChange={(v) => uprav({ kroky: v })} />
                  <Posuvnik
                    popisek={t("Věrnost zadání (CFG)")}
                    hodnota={cfg}
                    min={1}
                    max={nabidka.data?.cfgMax ?? 10}
                    krok={0.5}
                    onChange={(v) => uprav({ cfg: v })}
                  />
                </>
              ) : null}
              <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
            </Pokrocile>
          </>
        )}
      </>
    ),
  });
}
