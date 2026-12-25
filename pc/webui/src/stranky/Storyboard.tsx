import type { ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { LayoutGrid } from "lucide-react";
import { nactiNabidkuStoryboardu, TEXT_SERVER_NEODPOVIDA } from "../api/jadro";
import { aspektJadra, odesliBeh, usePopisKaret } from "../api/beh";
import { KLIC_STORYBOARD } from "../api/odeslatKarty";
import { nactiLory } from "../api/server";
import { useFormular } from "../stav/formular";
import { Chyba, Posuvnik } from "../ui/prvky";
import { PoleZadani, Pokrocile, Sekce, VyberModelu, VyberPomeru, type CastiFormulare } from "../ui/formular";
import { VolbaSeedu } from "../ui/volby";
import { PrepinacVylepseni, TlacitkoVylepseni } from "../ui/VylepsitZadani";
import { DveLory, type VolbaLory } from "../ui/vyber";
import { loryProMotor } from "../ui/lory";
import { pocetPanelu, rozmeryH3, sceneH3, VolbyH3Image, VYCHOZI_H3, type VolbyH3 } from "../ui/h3image";
import { FormularStoryboardPc, useStoryboardPc, VolbaZpusobu } from "../ui/StoryboardPc";
import { t, tk, tn } from "../i18n";
import { useViditelneVolby } from "../karty/skryte";

interface Formular {
  dej: string;
  model: "qwen21" | "h3image";
  pomer: string;
  kroky: number | null;
  cfg: number | null;
  seedNahodny: boolean;
  seed: number;
  lory: VolbaLory[];
  obrazekVylepsit: boolean;
  h3: VolbyH3;
}

const VYCHOZI: Formular = {
  dej: "",
  model: "qwen21",
  pomer: "16:9",
  kroky: null,
  cfg: null,
  seedNahodny: true,
  seed: 0,
  lory: [],
  obrazekVylepsit: true,
  h3: VYCHOZI_H3,
};

type Vlastnosti = { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode };

export function FormularStoryboard(p: Vlastnosti) {
  const formular = useFormular<Formular>(KLIC_STORYBOARD, VYCHOZI);
  const [pc, upravPc] = useStoryboardPc();
  const [f, uprav] = formular;
  return pc.zpusob === "pc" ? (
    <FormularStoryboardPc {...p} dej={f.dej} nastavDej={(dej) => uprav({ dej })} f={pc} uprav={upravPc} />
  ) : (
    <FormularDosavadni {...p} formular={formular} zpusob={<VolbaZpusobu zpusob={pc.zpusob} onChange={(zpusob) => upravPc({ zpusob })} />} />
  );
}

function FormularDosavadni({ ramec, podPolem, formular, zpusob }: Vlastnosti & { formular: ReturnType<typeof useFormular<Formular>>; zpusob: ReactNode }) {
  const nabidka = useQuery({ queryKey: ["storyboard", "nabidka"], queryFn: nactiNabidkuStoryboardu });
  const popis = usePopisKaret();
  const seznamLor = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false });
  const [f, uprav] = formular;
  const jenViditelne = useViditelneVolby("SBLIST");
  const h3 = f.model === "h3image";
  const pomery = nabidka.data?.pomery ?? [];
  const pomer = pomery.find((p) => p.id === f.pomer) ?? pomery.find((p) => p.id === nabidka.data?.vychoziPomer) ?? pomery[0];
  const kroky = f.kroky ?? nabidka.data?.kroky ?? 25;
  const sLorou = f.lory.some((l) => l.name && l.strength > 0);
  const cfg = f.cfg ?? (sLorou ? nabidka.data?.cfgSLorou : nabidka.data?.cfg) ?? (sLorou ? 4 : 1);
  const nabidkaLor = loryProMotor(h3 ? "H3IMAGE" : "QWEN21", seznamLor.data ?? []);
  const [w, h] = h3 ? rozmeryH3(f.h3, true) : [pomer?.sirka ?? 0, pomer?.vyska ?? 0];
  const panelu = h3 ? pocetPanelu(f.h3) : (nabidka.data?.policek ?? 9);
  const modelTitle = h3 ? "MiniMax H3 Image" : "Qwen Image 2.1";

  const odeslani = useMutation({
    mutationFn: async () => {
      const dej = f.dej.trim();
      const popisUlohy = { cesta: "/storyboard", stitek: tk("Storyboard"), zadani: dej, modelTitle, pomer: `${w}×${h}` };
      if (h3) {
        return odesliBeh(
          {
            karta: "H3IMAGE",
            zadani: {
              params: { prompt: dej, obrazekVylepsit: f.obrazekVylepsit, sbListModel: "h3image" },
              h3ImageScene: sceneH3(f.h3, { storyboard: true, prompt: "", dej, vylepsit: f.obrazekVylepsit }),
            },
            vstupy: {},
          },
          popisUlohy,
          KLIC_STORYBOARD,
          { ...f },
        );
      }
      const aspekt = pomer ? aspektJadra(popis.data, pomer.id) : undefined;
      if (!aspekt) throw new Error(t("Načítá se nabídka…"));
      return odesliBeh(
        {
          karta: "SBLIST",
          zadani: {
            params: {
              prompt: dej,
              aspect: aspekt,
              sbListModel: "qwen21",
              zimageModel: "storyboard",
              sbListKroky: f.kroky !== null ? kroky : 0,
              sbListCfg: f.cfg !== null ? cfg : 0,
              imageLoras: f.lory.length ? { storyboard: f.lory.filter((l) => l.name && l.strength > 0).slice(0, 2) } : {},
              seed: f.seedNahodny ? 0 : Math.max(0, Math.floor(f.seed)),
              randomSeed: f.seedNahodny,
            },
          },
          vstupy: {},
        },
        popisUlohy,
        KLIC_STORYBOARD,
        { ...f },
      );
    },
  });

  const duvod = !f.dej.trim()
    ? h3
      ? t("Napiš, o čem má storyboard být.")
      : t("Napiš děj, ze kterého má storyboard vzniknout.")
    : !h3 && (!pomer || !popis.data)
      ? nabidka.isError || popis.isError
        ? t(TEXT_SERVER_NEODPOVIDA)
        : t("Načítá se nabídka…")
      : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn: [modelTitle, tn(panelu, "{n} záběr na jednom listu", "{n} záběry na jednom listu", "{n} záběrů na jednom listu"), `${w}×${h}`].join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.dej}
        onChange={(v) => uprav({ dej: v })}
        onOdeslat={odesli}
        placeholder={h3 ? t("Pes najde v lese ztracenou holčičku a dovede ji domů") : t("Vězeň v železné masce je osvobozen a ukáže se, že je to král")}
        popisek={t("Nakreslit storyboard")}
        ikona={<LayoutGrid size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        pod={
          <>
            {h3 ? (
              <PrepinacVylepseni
                zapnuto={f.obrazekVylepsit}
                onChange={(obrazekVylepsit) => uprav({ obrazekVylepsit })}
                text={f.dej}
                nastav={(dej) => uprav({ dej })}
              />
            ) : (
              <TlacitkoVylepseni
                text={f.dej}
                nastav={(dej) => uprav({ dej })}
                telo={{ druh: "obrazek", model: "storyboard" }}
                veta={t("Rozvede děj a doplní podrobnosti.")}
              />
            )}
            {nabidka.isError ? <Chyba text={(nabidka.error as Error).message} /> : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {zpusob}
        <Sekce nazev={t("Model")}>
          <VyberModelu
            modely={jenViditelne(
              [
                { id: "qwen21" as const, title: "Qwen Image 2.1", popis: t("Storyboard s 9 záběry na jednom listu.") },
                { id: "h3image" as const, title: "MiniMax H3 Image", popis: t("Storyboard se 4 až 16 záběry a volitelným tvarem panelů.") },
              ],
              f.model === "h3image" ? "H3IMAGE" : "STORYBOARD",
              (m) => (m.id === "h3image" ? "H3IMAGE" : "STORYBOARD"),
            )}
            zvoleny={f.model}
            onChange={(model) => uprav({ model })}
          />
        </Sekce>
        {h3 ? (
          <VolbyH3Image v={f.h3} uprav={(z) => uprav((s) => ({ h3: { ...s.h3, ...z } }))} storyboard nabidkaLor={nabidkaLor} />
        ) : (
          <>
            <Sekce nazev={t("Poměr stran")} vpravo={<span className="text-xs tabular-nums text-low">{w && h ? t("{rozmer} px", { rozmer: `${w}×${h}` }) : nabidka.isPending ? t("Načítá se…") : null}</span>}>
              <VyberPomeru pomery={pomery} zvoleny={pomer?.id} onChange={(id) => uprav({ pomer: id })} />
            </Sekce>
            <Sekce nazev={t("LoRA")}>
              <DveLory model="Qwen Image 2.1" nabidka={nabidkaLor} lory={f.lory} onChange={(lory) => uprav({ lory })} />
            </Sekce>
            <Pokrocile souhrn={[tn(kroky, "{n} krok", "{n} kroky", "{n} kroků"), t("věrnost zadání {cfg}", { cfg }), f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`].join(" · ")}>
              <Posuvnik popisek={t("Kroky")} hodnota={kroky} min={1} max={50} krok={1} onChange={(v) => uprav({ kroky: v })} />
              <Posuvnik popisek={t("Věrnost zadání (CFG)")} hodnota={cfg} min={1} max={10} krok={0.5} onChange={(v) => uprav({ cfg: v })} />
              <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
            </Pokrocile>
          </>
        )}
      </>
    ),
  });
}
