import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Sparkles, X } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Sekce, type CastiFormulare } from "../ui/formular";
import { PoleFotky, useFotky } from "../ui/Fotky";
import { Prepinac } from "../ui/prvky";
import { VyberPilulek } from "../ui/vyber";
import { t, tk } from "../i18n";

export const KLIC_OPRAVA = "pocketcomfy.oprava";

interface Formular {
  fotka: string;
  pokyn: string;
  verne: boolean;
  doostrit: boolean;
  doostritNasobek: string;
}

const VYCHOZI: Formular = { fotka: "", pokyn: "", verne: true, doostrit: true, doostritNasobek: "1x" };

export function FormularOpravaFotky({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_OPRAVA, VYCHOZI);
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "" })));
  const obliceje = f.verne ? t("Věrně · 2048 px") : t("Rychle · 1024 px");
  const ostreni = f.doostrit ? (f.doostritNasobek === "2x" ? t("Doostřit a zvětšit 2×") : t("Jen doostřit")) : null;
  const souhrn = [obliceje, ostreni].filter(Boolean).join(" · ");

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "RESTORE",
          zadani: {
            restoreScene: { source: f.fotka, pokyn: f.pokyn.trim(), doostrit: f.doostrit, doostritNasobek: f.doostritNasobek, verne: f.verne },
          },
          vstupy: { obrazky: [f.fotka] },
        },
        { cesta: "/oprava-fotky", stitek: tk("Oprava fotky"), zadani: f.pokyn.trim() || f.fotka, modelTitle: "Qwen Image 2.1", pomer: obliceje },
        KLIC_OPRAVA,
        { ...f },
      ),
  });

  const duvod = !f.fotka ? t("Vyber fotku, kterou chceš opravit.") : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn,
    pole: (
      <PoleFotky
        fotka={f.fotka || null}
        api={fotky}
        onOdeslat={odesli}
        textVyber={t("Stará nebo poškozená fotka — škrábance, prach, vybledlé barvy i trhliny se opraví naráz")}
        info={souhrn}
        popisek={t("Opravit fotku")}
        ikona={<Sparkles size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={podPolem}
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Cílená oprava")}>
          <p className="text-xs text-low">{t("Nepovinné. Napiš, co přesně opravit; když necháš prázdné, opraví se fotka celkově.")}</p>
          <div className="relative">
            <textarea
              value={f.pokyn}
              onChange={(e) => uprav({ pokyn: e.target.value })}
              placeholder="remove scratches, restore colors"
              rows={3}
              className="w-full resize-y rounded-xl border border-obrys bg-plocha1 px-3 py-2.5 pr-9 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
            />
            {f.pokyn ? (
              <button type="button" onClick={() => uprav({ pokyn: "" })} title={t("Smazat")} aria-label={t("Smazat")} className="absolute right-2 top-2 rounded-full p-1 text-low hover:text-hi">
                <X size={16} />
              </button>
            ) : null}
          </div>
        </Sekce>
        <Sekce nazev={t("Obličeje")}>
          <VyberPilulek
            moznosti={[
              { id: "verne", nazev: t("Věrně · 2048 px") },
              { id: "rychle", nazev: t("Rychle · 1024 px") },
            ]}
            zvolena={f.verne ? "verne" : "rychle"}
            onChange={(id) => uprav({ verne: id === "verne" })}
          />
        </Sekce>
        <Sekce nazev={t("Doostření")}>
          <Prepinac zapnuto={f.doostrit} onChange={(doostrit) => uprav({ doostrit })} popisek={t("Nakonec doostřit (nic nového nedokresluje)")} />
          {f.doostrit ? (
            <VyberPilulek
              moznosti={[
                { id: "1x", nazev: t("Jen doostřit") },
                { id: "2x", nazev: t("Doostřit a zvětšit 2×") },
              ]}
              zvolena={f.doostritNasobek}
              onChange={(doostritNasobek) => uprav({ doostritNasobek })}
            />
          ) : null}
        </Sekce>
      </>
    ),
  });
}
