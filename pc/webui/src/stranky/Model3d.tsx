import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Box } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { useFormular } from "../stav/formular";
import { Sekce, type CastiFormulare } from "../ui/formular";
import { PoleFotky, useFotky } from "../ui/Fotky";
import { SlotFotky, VyberPilulek } from "../ui/vyber";
import { t, tk } from "../i18n";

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
    popis: tk("Barvy zapečené do vrcholů sítě. Žádné rozbalování UV ani pečení map — hotové řádově dřív, ale v editoru se s tím nedá pracovat."),
  },
  {
    id: "PBR",
    nazev: tk("Plné textury"),
    popis: tk("Rozbalí UV a upeče base color, kov, drsnost, normály i stínění. Hodnoty jsou ty, které mají uzly jako výchozí."),
  },
  {
    id: "MAXIMALNI",
    nazev: tk("Maximální"),
    popis: tk(
      "Jako plné textury, ale s hodnotami z ukázkové šablony ComfyUI: hustší remesh, 700 tisíc ploch, vyhlazení a normály 2048. Navíc 20 kroků vzorkování ve všech fázích místo 12 — kroky stojí čas, ne paměť. Nejdelší běh.",
    ),
  },
];
const MOTORY: { id: Motor; nazev: string; popis: string | null }[] = [
  { id: "TRELLIS", nazev: "TRELLIS.2", popis: tk("Fotku shrne do jediného otisku a z něj staví tvar. Rychlejší a osvědčené.") },
  {
    id: "PIXAL3D",
    nazev: "Pixal3D",
    popis: tk(
      "Kromě otisku dostane i podrobnosti z celé plochy fotky a odhadnutý úhel záběru objektivu, takže ví, jak je předmět vůči kameře postavený, ne jen jak vypadá. Náročnější na paměť.",
    ),
  },
  { id: "PIXAL3D_MV", nazev: tk("4 pohledy"), popis: null },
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
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "" })));
  const kvalita = KVALITY.find((k) => k.id === f.kvalita) ?? KVALITY[1];
  const motor = MOTORY.find((m) => m.id === f.motor) ?? MOTORY[0];
  const pbr = kvalita.id !== "RYCHLA";
  const vicePohledu = motor.id === "PIXAL3D_MV";
  const pohledy = vicePohledu ? POHLEDY.filter((p) => f.pohledy[p.id]) : [];
  const souhrn = [t(kvalita.nazev), t(motor.nazev), `${f.detail}`, pbr ? `${f.textura}×${f.textura}` : null].filter(Boolean).join(" · ");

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
        textVyber={t("Pozadí odstraní server sám — stačí běžná fotka z telefonu")}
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
        <Sekce nazev={t("Co má z modelu vylézt")}>
          <p className="text-xs text-low">{t("Rozdíl není v tvaru, ale v tom, co se s modelem dá dělat dál")}</p>
          <VyberPilulek moznosti={KVALITY.map((k) => ({ id: k.id, nazev: t(k.nazev), title: t(k.popis) }))} zvolena={kvalita.id} onChange={(k) => uprav({ kvalita: k })} />
          <p className="text-xs text-low">{t(kvalita.popis)}</p>
        </Sekce>
        <Sekce nazev={t("Detail")}>
          <p className="text-xs text-low">{t("Jemnost sítě a velikost textury")}</p>
          <div className="grid gap-1.5">
            <span className="text-sm text-mid">{t("Čím počítat")}</span>
            <VyberPilulek
              moznosti={MOTORY.map((m) => ({ id: m.id, nazev: t(m.nazev), title: m.popis ? t(m.popis) : undefined }))}
              zvolena={motor.id}
              onChange={(m) => uprav({ motor: m })}
            />
            {motor.popis ? <p className="text-xs text-low">{t(motor.popis)}</p> : null}
          </div>
          <div className="grid gap-1.5">
            <span className="text-sm text-mid">{t("Jemnost tvaru")}</span>
            <VyberPilulek
              moznosti={DETAILY.map((d) => ({ id: d, nazev: NAROCNE_DETAILY.has(d) ? t("{n} • náročné", { n: d }) : `${d}` }))}
              zvolena={f.detail}
              onChange={(detail) => uprav({ detail })}
            />
          </div>
          {pbr ? (
            <div className="grid gap-1.5">
              <span className="text-sm text-mid">{t("Textura")}</span>
              <VyberPilulek
                moznosti={TEXTURY.map((x) => ({ id: x, nazev: NAROCNE_TEXTURY.has(x) ? t("{n}×{n} • náročné", { n: x }) : `${x}×${x}` }))}
                zvolena={f.textura}
                onChange={(textura) => uprav({ textura })}
              />
            </div>
          ) : null}
        </Sekce>
      </>
    ),
  });
}
