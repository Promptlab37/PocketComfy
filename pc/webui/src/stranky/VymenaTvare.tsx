import { useState, type ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Brush, Replace } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { nahrajObrazek } from "../api/comfy";
import { nactiLory } from "../api/server";
import { useFormular } from "../stav/formular";
import { Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { nahledVstupu, PoleFotky, useFotky } from "../ui/Fotky";
import { EditorMasky } from "../ui/EditorMasky";
import { SlotFotky, VyberPilulek } from "../ui/vyber";
import { t, tk } from "../i18n";
import { useViditelneVolby } from "../karty/skryte";

export const KLIC_VYMENA = "pocketcomfy.vymena";
export const LORA_TELO = "bfs_body_swap_v1.0_qwen_2.1.safetensors";

type Motor = "QWEN21" | "FLUX";
type Cast = "HLAVA" | "TELO";

interface Formular {
  fotka: string;
  maska: string;
  tvar: string;
  motor: Motor;
  cast: Cast;
}

const VYCHOZI: Formular = { fotka: "", maska: "", tvar: "", motor: "QWEN21", cast: "HLAVA" };

const MOTORY: { id: Motor; nazev: string }[] = [
  { id: "QWEN21", nazev: "Qwen Image 2.1" },
  { id: "FLUX", nazev: "Flux Fill" },
];

export function FormularVymenaTvare({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_VYMENA, VYCHOZI);
  const jenViditelne = useViditelneVolby("FACESWAP");
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "", maska: "" })));
  const lory = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false });
  const [maluje, setMaluje] = useState(false);

  const teloDostupne = f.motor === "QWEN21" && (lory.data ?? []).includes(LORA_TELO);
  const cast: Cast = f.cast === "TELO" && teloDostupne ? "TELO" : "HLAVA";
  const telo = cast === "TELO";
  const chceMasku = f.motor === "FLUX";
  const motorNazev = MOTORY.find((m) => m.id === f.motor)?.nazev ?? "";

  const ulozeniMasky = useMutation({
    mutationFn: (soubor: File) => nahrajObrazek(soubor),
    onSuccess: (jmeno) => {
      uprav({ maska: jmeno });
      setMaluje(false);
    },
  });

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "FACESWAP",
          zadani: {
            swapScene: { target: f.fotka, face: f.tvar, mask: chceMasku ? f.maska : null, motor: f.motor, cast },
          },
          vstupy: { obrazky: chceMasku ? [f.fotka, f.tvar, f.maska] : [f.fotka, f.tvar] },
        },
        { cesta: "/vymena-tvare", stitek: tk("Výměna tváře"), zadani: f.fotka, modelTitle: motorNazev, pomer: telo ? t("Celé tělo") : t("Hlava") },
        KLIC_VYMENA,
        { ...f },
      ),
  });

  const duvod = !f.fotka
    ? t("Vyber fotku, ve které se má vyměnit tvář.")
    : chceMasku && !f.maska
      ? t("Začmárej prstem obličej, který se má vyměnit.")
      : !f.tvar
        ? telo
          ? t("Vyber fotku s novou postavou.")
          : t("Vyber fotku s novou tváří.")
        : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  const napoveda = telo
    ? null
    : f.maska && chceMasku
      ? t("Maska je namalovaná — klepnutím na štětec ji předěláš")
      : t("Vyber fotku a pak myší nebo prstem začmárej obličej, který se má vyměnit");

  return ramec({
    souhrn: [motorNazev, telo ? t("Celé tělo") : null].filter(Boolean).join(" · "),
    pole: (
      <>
        <PoleFotky
          fotka={f.fotka || null}
          api={fotky}
          onOdeslat={odesli}
          textVyber={telo ? t("Fotka, kde se mění postava") : t("Fotka, kde se mění tvář")}
          info={chceMasku ? napoveda : null}
          popisek={telo ? t("Vyměnit postavu") : t("Vyměnit tvář")}
          ikona={<Replace size={18} />}
          duvod={duvod}
          chyba={odeslani.isError ? (odeslani.error as Error).message : ulozeniMasky.isError ? (ulozeniMasky.error as Error).message : fotky.chyba}
          odesila={odeslani.isPending}
          naFotce={
            chceMasku && f.fotka ? (
              <>
                {f.maska ? (
                  <img src={nahledVstupu(f.maska)} alt="" className="pointer-events-none absolute inset-0 h-full w-full object-contain opacity-40 mix-blend-screen" />
                ) : null}
                <button
                  type="button"
                  onClick={() => setMaluje(true)}
                  title={t("Malovat masku")}
                  aria-label={t("Malovat masku")}
                  className={
                    "absolute bottom-2 left-2 inline-flex items-center gap-1.5 rounded-full bg-zavoj/75 px-3 py-1.5 text-xs font-semibold " +
                    (f.maska ? "text-ok" : "text-akcent")
                  }
                >
                  <Brush size={16} /> {t("Malovat masku")}
                </button>
              </>
            ) : null
          }
          pod={
            <>
              <div className="flex flex-wrap items-start gap-4 px-1">
                <SlotFotky jmeno={f.tvar || null} onChange={(j) => uprav({ tvar: j ?? "" })} popisek={telo ? t("Nová postava") : t("Nová tvář")} />
                <p className="max-w-xs pt-2 text-xs text-low">{telo ? t("Celá postava zepředu") : t("Nejlíp ostrá fotka zepředu")}</p>
              </div>
              {podPolem}
            </>
          }
        />
        {maluje && f.fotka ? (
          <EditorMasky
            adresaFotky={nahledVstupu(f.fotka, false)}
            titulek={t("Začmárej obličej, který se vymění")}
            podtitulek={t("Klidně s přesahem přes okraje tváře — přechod se změkčí sám. ") + t("Dvěma prsty přiblížíš na detaily.")}
            vyzva={t("Nejdřív začmárej obličej")}
            onHotovo={(m) => ulozeniMasky.mutate(m)}
            onZavrit={() => setMaluje(false)}
          />
        ) : null}
      </>
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Čím")}>
          <VyberModelu modely={jenViditelne(MOTORY, f.motor, (m) => m.id).map((m) => ({ id: m.id, title: m.nazev, popis: m.id === "FLUX" ? t("Výměna tváře v místě, které označíš maskou.") : t("Výměna hlavy podle fotky; s doplňkem i celé postavy.") }))} zvoleny={f.motor} onChange={(motor) => uprav({ motor })} />
        </Sekce>
        {teloDostupne ? (
          <Sekce nazev={t("Co vyměnit")}>
            <VyberPilulek
              moznosti={[
                { id: "HLAVA" as Cast, nazev: t("Hlava") },
                { id: "TELO" as Cast, nazev: t("Celé tělo") },
              ]}
              zvolena={cast}
              onChange={(c) => uprav({ cast: c })}
            />
          </Sekce>
        ) : null}
      </>
    ),
  });
}
