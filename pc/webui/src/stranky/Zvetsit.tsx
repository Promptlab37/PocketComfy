import type { ReactNode } from "react";
import { useMutation } from "@tanstack/react-query";
import { Maximize2 } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { KLIC_ZVETSIT } from "../api/odeslatKarty";
import { useFormular } from "../stav/formular";
import { Sekce, type CastiFormulare } from "../ui/formular";
import { PoleFotky, useFotky } from "../ui/Fotky";
import { Posuvnik, Prepinac } from "../ui/prvky";
import { VyberPilulek } from "../ui/vyber";
import { lokal, t, tk } from "../i18n";

type Metoda = "SEEDVR2" | "DLSS" | "CHYTRE" | "KANDINSKY" | "REALNA";
type Styl = "VYCHOZI" | "PRIROZENY" | "FILMOVY";

interface Formular {
  fotka: string;
  metoda: Metoda;
  grid: string;
  dlssNasobek: string;
  dlssStyl: Styl;
  dlssSila: number;
  dlssPlet: boolean;
  chytreNasobek: number;
  realSila: number;
  kandinskyNasobek: string;
  kandinskyKreativita: number;
}

const VYCHOZI: Formular = {
  fotka: "",
  metoda: "SEEDVR2",
  grid: "2x2",
  dlssNasobek: "1x",
  dlssStyl: "PRIROZENY",
  dlssSila: 1,
  dlssPlet: true,
  chytreNasobek: 2,
  realSila: 1,
  kandinskyNasobek: "4",
  kandinskyKreativita: 4,
};

const METODY: { id: Metoda; nazev: string; popis: string }[] = [
  { id: "SEEDVR2", nazev: "SeedVR2 (gigapixel)", popis: tk("Difuzní model dokreslí detaily, které v předloze nejsou. Minuty až desítky minut.") },
  { id: "DLSS", nazev: tk("DLSS 5 (rychlé)"), popis: tk("NVIDIA Neural Rendering rekonstruuje, co ve fotce je. Sekundy, ale nic si nevymýšlí.") },
  {
    id: "CHYTRE",
    nazev: tk("Chytré zvětšení"),
    popis: tk("Vidoucí model napíše prompt každé dlaždici a Qwen Image 2.1 ji přegeneruje s novým detailem. Minuty."),
  },
  { id: "KANDINSKY", nazev: "Kandinsky ImageSR", popis: tk("Jednokrokový difuzní model zvětší fotku 2× nebo 4× a dokreslí ostré detaily. Sekundy až pár minut.") },
  {
    id: "REALNA",
    nazev: tk("Realistická fotka"),
    popis: tk(
      "Podle hloubky obrazu přidá rozostření pozadí, filmové zrno, opar a vady objektivu, aby obrázek působil jako skutečná fotka. Nezvětšuje. Pár sekund.",
    ),
  },
];
const GRIDY = ["2x2", "3x3", "4x4"];
const DLSS_NASOBKY = ["1x", "1.5x", "2x", "3x"];
const STYLY: { id: Styl; nazev: string }[] = [
  { id: "VYCHOZI", nazev: tk("Výchozí") },
  { id: "PRIROZENY", nazev: tk("Přirozený") },
  { id: "FILMOVY", nazev: tk("Filmový") },
];
const CHYTRE_NASOBKY = [1.5, 2, 3, 4];
const KANDINSKY_NASOBKY = ["2", "4"];
const KREATIVITA_MAX = 8;

const cislo = (n: number, mista = 1) => n.toLocaleString(lokal(), { maximumFractionDigits: mista });

export function FormularZvetsit({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_ZVETSIT, VYCHOZI);
  const fotky = useFotky(1, (zmena) => uprav((s) => ({ fotka: zmena(s.fotka ? [s.fotka] : [])[0] ?? "" })));
  const metoda = METODY.find((m) => m.id === f.metoda) ?? METODY[0];

  const velikost =
    metoda.id === "SEEDVR2"
      ? f.grid
      : metoda.id === "DLSS"
        ? f.dlssNasobek
        : metoda.id === "CHYTRE"
          ? `×${cislo(f.chytreNasobek)}`
          : metoda.id === "KANDINSKY"
            ? `×${f.kandinskyNasobek}`
            : `${cislo(f.realSila)}×`;

  const odeslani = useMutation({
    mutationFn: () =>
      odesliBeh(
        {
          karta: "UPSCALE",
          zadani: {
            upscaleScene: {
              source: f.fotka,
              metoda: metoda.id,
              grid: f.grid,
              dlssNasobek: f.dlssNasobek,
              dlssStyl: f.dlssStyl,
              dlssSila: f.dlssSila,
              dlssPlet: f.dlssPlet,
              chytreNasobek: f.chytreNasobek,
              realSila: f.realSila,
              kandinskyNasobek: f.kandinskyNasobek,
              kandinskyKreativita: f.kandinskyKreativita,
            },
          },
          vstupy: { obrazky: [f.fotka] },
        },
        { cesta: "/zvetsit", stitek: tk("Zvětšení"), zadani: f.fotka.slice(f.fotka.lastIndexOf("/") + 1), modelTitle: t(metoda.nazev), pomer: velikost },
        KLIC_ZVETSIT,
        { ...f },
      ),
  });

  const duvod = !f.fotka ? t("Vyber fotku, kterou chceš zvětšit.") : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  return ramec({
    souhrn: `${t(metoda.nazev)} · ${velikost}`,
    pole: (
      <PoleFotky
        fotka={f.fotka || null}
        api={fotky}
        onOdeslat={odesli}
        textVyber={t("Vezme se v plném rozlišení, bez překódování")}
        info={`${t(metoda.nazev)} · ${velikost}`}
        popisek={t("Zvětšit fotku")}
        ikona={<Maximize2 size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={podPolem}
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Čím zvětšit")}>
          <p className="text-xs text-low">{t("Dvě různé cesty — jedna dokresluje, druhá rekonstruuje")}</p>
          <VyberPilulek moznosti={METODY.map((m) => ({ id: m.id, nazev: t(m.nazev), title: t(m.popis) }))} zvolena={metoda.id} onChange={(m) => uprav({ metoda: m })} />
          <p className="text-xs text-low">{t(metoda.popis)}</p>
        </Sekce>

        {metoda.id === "SEEDVR2" ? (
          <Sekce nazev={t("Velikost zvětšení")}>
            <p className="text-xs text-low">{t("Fotka se rozdělí na dlaždice, každá se zvětší na 3200 px a slepí se")}</p>
            <VyberPilulek
              moznosti={GRIDY.map((g) => ({ id: g, nazev: t("{mrizka} · ~{tisic} tis. px", { mrizka: g, tisic: Number(g[0]) * 3 }) }))}
              zvolena={f.grid}
              onChange={(grid) => uprav({ grid })}
            />
          </Sekce>
        ) : null}

        {metoda.id === "CHYTRE" ? (
          <Sekce nazev={t("Chytré zvětšení")}>
            <p className="text-xs text-low">{t("Vyšší zvětšení = víc dlaždic a víc času")}</p>
            <span className="text-sm text-mid">{t("Zvětšení")}</span>
            <VyberPilulek moznosti={CHYTRE_NASOBKY.map((n) => ({ id: n, nazev: `×${cislo(n)}` }))} zvolena={f.chytreNasobek} onChange={(chytreNasobek) => uprav({ chytreNasobek })} />
          </Sekce>
        ) : null}

        {metoda.id === "KANDINSKY" ? (
          <Sekce nazev="Kandinsky ImageSR">
            <p className="text-xs text-low">{t("Jeden krok difuzního modelu na každou dlaždici. Bez seedu, stejná fotka dá vždy stejný výsledek.")}</p>
            <span className="text-sm text-mid">{t("Zvětšení")}</span>
            <VyberPilulek moznosti={KANDINSKY_NASOBKY.map((n) => ({ id: n, nazev: `×${n}` }))} zvolena={f.kandinskyNasobek} onChange={(kandinskyNasobek) => uprav({ kandinskyNasobek })} />
            <Posuvnik popisek={t("Kreativita")} hodnota={f.kandinskyKreativita} min={0} max={KREATIVITA_MAX} krok={1} onChange={(kandinskyKreativita) => uprav({ kandinskyKreativita })} />
            <p className="text-xs text-low">{t("4 = výchozí nastavení modelu. Méně drží předlohu věrněji, víc dokreslí výraznější detail.")}</p>
          </Sekce>
        ) : null}

        {metoda.id === "REALNA" ? (
          <Sekce nazev={t("Realistická fotka")}>
            <p className="text-xs text-low">{t("Hloubka ostrosti, filmové zrno, opar a vady objektivu podle hloubky obrazu. Fotka se nezvětšuje.")}</p>
            <Posuvnik popisek={t("Síla")} hodnota={f.realSila} min={0.5} max={2} krok={0.1} format={(v) => `${cislo(v)}×`} onChange={(realSila) => uprav({ realSila })} />
            <p className="text-xs text-low">{t("1× = jemné výchozí nastavení. Víc působí silněji, ale snadno přefiltrovaně.")}</p>
          </Sekce>
        ) : null}

        {metoda.id === "DLSS" ? (
          <Sekce nazev={t("Nastavení DLSS 5")}>
            <p className="text-xs text-low">{t("Neural Rendering na grafické kartě, výsledek za pár sekund")}</p>
            <span className="text-sm text-mid">{t("Zvětšení")}</span>
            <VyberPilulek moznosti={DLSS_NASOBKY.map((n) => ({ id: n, nazev: n === "1x" ? t("1× jen doostřit") : n }))} zvolena={f.dlssNasobek} onChange={(dlssNasobek) => uprav({ dlssNasobek })} />
            <span className="text-sm text-mid">{t("Styl")}</span>
            <VyberPilulek moznosti={STYLY.map((s) => ({ id: s.id, nazev: t(s.nazev) }))} zvolena={f.dlssStyl} onChange={(dlssStyl) => uprav({ dlssStyl })} />
            <Posuvnik popisek={t("Síla")} hodnota={f.dlssSila} min={0} max={1} krok={0.05} format={(v) => v.toFixed(2)} onChange={(dlssSila) => uprav({ dlssSila })} />
            <Prepinac zapnuto={f.dlssPlet} onChange={(dlssPlet) => uprav({ dlssPlet })} popisek={t("Rekonstruovat pleť")} />
          </Sekce>
        ) : null}
      </>
    ),
  });
}
