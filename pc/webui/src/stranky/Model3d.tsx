import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Box } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Pokrocile, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { PoleFotky, useFotky } from "../ui/Fotky";
import { SlotFotky, VyberPilulek } from "../ui/vyber";
import { Prepinac } from "../ui/prvky";
import { t, tk } from "../i18n";
import { useSkryteVolby, useViditelneVolby } from "../karty/skryte";

export const KLIC_MODEL3D = "pocketcomfy.model3d";

type Kvalita = "RYCHLA" | "PBR" | "MAXIMALNI";
type Motor = "TRELLIS" | "PIXAL3D" | "PIXAL3D_MV";
type Pohled = "left" | "back" | "right";

interface Formular {
  fotka: string;
  kvalita: Kvalita;
  motor: Motor;
  detail: number;
  textura: number;
  pohledy: Partial<Record<Pohled, string>>;
}

const VYCHOZI: Formular = { fotka: "", kvalita: "PBR", motor: "TRELLIS", detail: 1024, textura: 2048, pohledy: {} };

const KVALITY: { id: Kvalita; nazev: string; popis: string }[] = [
  {
    id: "RYCHLA",
    nazev: tk("Rychlá"),
    popis: tk("Rychlý náhled s přibližnými barvami, bez plných materiálů."),
  },
  {
    id: "PBR",
    nazev: tk("Plné textury"),
    popis: tk("Model s plnými texturami (barva, lesk, kov, nerovnosti), se kterým jde dál pracovat ve 3D programu."),
  },
  {
    id: "MAXIMALNI",
    nazev: tk("Maximální"),
    popis: tk(
      "Jako plné textury, ale jemnější tvar a víc detailu. Trvá nejdéle.",
    ),
  },
];
const MOTORY: { id: Motor; nazev: string; popis: string | null }[] = [
  { id: "TRELLIS", nazev: tk("Rychlý"), popis: tk("Rychlejší a osvědčený způsob (TRELLIS.2).") },
  {
    id: "PIXAL3D",
    nazev: tk("Přesnější tvar"),
    popis: tk(
      "Lépe pozná, jak je předmět na fotce natočený, takže tvar víc sedí. Potřebuje víc paměti (Pixal3D).",
    ),
  },
  { id: "PIXAL3D_MV", nazev: tk("Přesnější tvar"), popis: tk("Přidáš fotky předmětu z dalších stran — tvar sedí nejlépe.") },
];
const DETAILY = [1024, 1536];
const TEXTURY = [1024, 2048, 4096];
const NAROCNE_DETAILY = new Set([1536]);
const NAROCNE_TEXTURY = new Set([4096]);
const POHLEDY: { id: Pohled; nazev: string }[] = [
  { id: "left", nazev: tk("Zleva") },
  { id: "back", nazev: tk("Zezadu") },
  { id: "right", nazev: tk("Zprava") },
];

export function FormularModel3d({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_MODEL3D, VYCHOZI);
  const jenViditelne = useViditelneVolby("MODEL3D");
  const skryteVolby = useSkryteVolby();
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "" })));
  const kvalita = KVALITY.find((k) => k.id === f.kvalita) ?? KVALITY[1];
  const motor = MOTORY.find((m) => m.id === f.motor) ?? MOTORY[0];
  const pbr = kvalita.id !== "RYCHLA";
  const vicePohledu = motor.id === "PIXAL3D_MV";
  const pohledy = vicePohledu ? POHLEDY.filter((p) => f.pohledy[p.id]) : [];
  const souhrn = [t(kvalita.nazev), t(motor.nazev), pbr ? t("{n}×{n} px", { n: f.textura }) : null].filter(Boolean).join(" · ");

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "MODEL3D",
          zadani: {
            model3dScene: {
              source: f.fotka,
              kvalita: kvalita.id,
              motor: motor.id,
              detail: f.detail,
              textura: f.textura,
              pohledy: Object.fromEntries(pohledy.map((p) => [p.id, { soubor: f.pohledy[p.id] }])),
            },
          },
          vstupy: { obrazky: [f.fotka, ...pohledy.map((p) => f.pohledy[p.id]!)] },
        },
        { cesta: "/3d-model", stitek: tk("3D model"), zadani: f.fotka, modelTitle: t(motor.nazev), pomer: t(kvalita.nazev) },
        KLIC_MODEL3D,
        { ...f },
      ),
  });

  const duvod = !f.fotka ? t("Vyber fotku předmětu, ze které se má model udělat.") : null;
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
        textVyber={t("Klikni a vyber fotku předmětu (nebo ji sem přetáhni) — stačí běžná fotka z telefonu, pozadí se odstraní samo")}
        info={souhrn}
        popisek={t("Postavit 3D model")}
        ikona={<Box size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={
          <>
            {vicePohledu ? (
              <div className="grid gap-2 px-1">
                <div className="text-sm font-semibold text-hi">{t("Další pohledy")}</div>
                <div className="flex flex-wrap gap-3">
                  {POHLEDY.map((p) => (
                    <SlotFotky
                      key={p.id}
                      jmeno={f.pohledy[p.id] ?? null}
                      popisek={t(p.nazev)}
                      onChange={(j) => uprav((s) => ({ pohledy: { ...s.pohledy, [p.id]: j ?? undefined } }))}
                    />
                  ))}
                </div>
              </div>
            ) : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Kvalita")}>
          <VyberPilulek moznosti={KVALITY.map((k) => ({ id: k.id, nazev: t(k.nazev), title: t(k.popis) }))} zvolena={kvalita.id} onChange={(k) => uprav({ kvalita: k })} />
          <p className="text-xs text-low">{t(kvalita.popis)}</p>
        </Sekce>
        <Sekce nazev={t("Model")}>
          <div className="grid gap-1.5">
            <VyberModelu
              popisek={t("Čím počítat")}
              modely={jenViditelne(MOTORY.filter((m) => m.id !== "PIXAL3D_MV"), motor.id === "PIXAL3D_MV" ? "PIXAL3D" : motor.id, (m) => m.id).map((m) => ({ id: m.id, title: t(m.nazev), popis: m.popis ? t(m.popis) : undefined }))}
              zvoleny={motor.id === "PIXAL3D_MV" ? "PIXAL3D" : motor.id}
              onChange={(m) => uprav({ motor: m })}
            />
            {vicePohledu && motor.popis ? <p className="text-xs text-low">{t(motor.popis)}</p> : null}
            {motor.id !== "TRELLIS" && (vicePohledu || !skryteVolby.has("MODEL3D.PIXAL3D_MV")) ? (
              <Prepinac
                zapnuto={motor.id === "PIXAL3D_MV"}
                onChange={(v) => uprav({ motor: v ? "PIXAL3D_MV" : "PIXAL3D" })}
                popisek={t("Mám fotky předmětu i z dalších stran")}
              />
            ) : null}
          </div>
        </Sekce>
        <Pokrocile souhrn={pbr ? t("{n}×{n} px", { n: f.textura }) : t("Jemnost tvaru")}>
          <div className="grid gap-1.5">
            <span className="text-sm text-mid">{t("Jemnost tvaru")}</span>
            <VyberPilulek
              moznosti={DETAILY.map((d) => ({ id: d, nazev: NAROCNE_DETAILY.has(d) ? t("Jemná ({n} bodů) • náročné", { n: d }) : t("Běžná ({n} bodů)", { n: d }) }))}
              zvolena={f.detail}
              onChange={(detail) => uprav({ detail })}
            />
          </div>
          {pbr ? (
            <div className="grid gap-1.5">
              <span className="text-sm text-mid">{t("Velikost textury")}</span>
              <VyberPilulek
                moznosti={TEXTURY.map((x) => ({ id: x, nazev: NAROCNE_TEXTURY.has(x) ? t("{n}×{n} px • náročné", { n: x }) : t("{n}×{n} px", { n: x }) }))}
                zvolena={f.textura}
                onChange={(textura) => uprav({ textura })}
              />
            </div>
          ) : null}
        </Pokrocile>
      </>
    ),
  });
}
