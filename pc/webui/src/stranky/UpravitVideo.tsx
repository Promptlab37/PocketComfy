import { useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Clapperboard } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { PoleZadani, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, NastaveniVidea, PoleTextu, RadaFotek, SlotSouboru, VolbaVyctu, VyberZeSeznamu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu,
  vyctyAZvolena, type Siroky, type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { nahrajObrazek } from "../api/comfy";
import { nactiModely } from "../api/modely";
import { PruhModely, PruhSluzby } from "../ui/ChybiModely";
import { karta } from "../karty/karty";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.upravit";
const SCENA_REZIMU: Record<string, string | null> = { PREMALOVAT: "scailScene", POSTAVA: "scailScene", PREDLOHA: "cnScene", ZADANI: "berniniScene", HLAS: "hlasScene" };
const VIDEO_REZIMU: Record<string, string> = { PREMALOVAT: "video", POSTAVA: "scailVideo", PREDLOHA: "cnVideo", ZADANI: "berniniVideo", HLAS: "hlasVideo" };

interface Formular extends ZakladFormulare {
  scena: Record<string, unknown>;
  video: Soubor | null;
  popis: string;
  postava: Soubor | null;
  reference: Soubor | null;
  refs: Soubor[];
  hlas: { id: string; nazev: string } | null;
}

const VYCHOZI: Formular = { ...ZAKLAD, scena: {}, video: null, popis: "", postava: null, reference: null, refs: [], hlas: null };

const REZIMY: Record<string, string> = {
  PREMALOVAT: tk("Přemalovat"),
  POSTAVA: tk("Vyměnit postavu"),
  PREDLOHA: tk("Podle předlohy"),
  ZADANI: tk("Podle zadání"),
  HLAS: tk("Změnit hlas"),
};
const MOTORY: Record<string, string> = { SCAIL: tk("SCAIL-2 · celé video"), H3: tk("MiniMax H3 · do 20 s") };
const DRUHY: Record<string, string> = { OBRYSY: tk("Obrysy"), POZA: tk("Póza") };
const MAX_REFS = 6;

interface Hlas {
  id: string;
  name?: string;
}

async function nactiHlasy(): Promise<Hlas[]> {
  const r = await fetch("/higgs/voices");
  if (!r.ok) throw new Error(t("Nepodařilo se načíst seznam hlasů."));
  return ((await r.json()) as { voices?: Hlas[] }).voices ?? [];
}

async function ukazkaHlasu(id: string): Promise<string> {
  const r = await fetch(`/higgs/voices/${encodeURIComponent(id)}/reference`);
  if (!r.ok) throw new Error(t("Ukázku hlasu se nepodařilo stáhnout."));
  const blob = await r.blob();
  return nahrajObrazek(new File([blob], `hlas_${id}.wav`, { type: blob.type || "audio/wav" }));
}

export function FormularUpravitVideo({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, upravParams, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, "scailScene", f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("rezim", "PREMALOVAT");
  const motor = s("motorPostavy", "SCAIL");
  const m = f.video?.meta ?? null;
  const delka = m?.sekund ?? 0;
  const hlasy = useQuery({ queryKey: ["higgs", "hlasy"], queryFn: nactiHlasy, enabled: rezim === "HLAS", retry: false, staleTime: 60_000 });
  const [chybaHlasu, setChybaHlasu] = useState<string | null>(null);
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, enabled: rezim === "HLAS", retry: false, staleTime: 20_000 });
  const sluzbaHlasu = modely.data?.sluzby?.seedvc;
  const hlasChybi = rezim === "HLAS" && !!sluzbaHlasu && sluzbaHlasu.stav !== "hotovo";
  const titul = t(karta("UPRAVA_VIDEA").title);
  const naAio = rezim === "PREMALOVAT" || (rezim === "POSTAVA" && motor === "H3");

  const duvod = hlasChybi
    ? t("Nejdřív stáhni model pro změnu hlasu (tlačítko nad polem).")
    : !f.video
    ? t("Vyber video, které se má upravit.")
    : rezim === "PREMALOVAT" && !f.popis.trim()
      ? t("Napiš, co se má ve videu dít.")
      : rezim === "PREMALOVAT" && !s("maskTarget", "").trim()
        ? t("Napiš, co se má ve videu sledovat — třeba „head“.")
        : rezim === "POSTAVA" && !f.postava
        ? t("Vyber fotku nové postavy.")
        : rezim === "PREDLOHA" && delka > 0.01 && delka < 4.95
          ? t("Video je kratší než 5 s.")
          : rezim === "PREDLOHA" && !f.popis.trim()
            ? t("Napiš, co má ve videu být.")
            : rezim === "ZADANI" && !f.popis.trim()
              ? t("Napiš, co se má ve videu změnit.")
              : rezim === "HLAS" && !f.hlas
                ? t("Vyber hlas z knihovny.")
                : !popis.data
                  ? popis.isError
                    ? (popis.error as Error).message
                    : t("Načítá se nabídka…")
                  : null;

  const odesli = async () => {
    if (duvod || odeslani.isPending || !f.video) return;
    const scenaPole = SCENA_REZIMU[rezim];
    if (!scenaPole) return;
    setChybaHlasu(null);
    let ukazka = "";
    if (rezim === "HLAS" && f.hlas) {
      try {
        ukazka = await ukazkaHlasu(f.hlas.id);
      } catch (e) {
        setChybaHlasu((e as Error).message);
        return;
      }
    }
    const obrazky =
      rezim === "POSTAVA" && f.postava
        ? [f.postava.jmeno]
        : rezim === "ZADANI" && f.reference
          ? [f.reference.jmeno]
          : rezim === "PREMALOVAT"
            ? f.refs.map((r) => r.jmeno)
            : [];
    const poleVidea = naAio ? "video" : VIDEO_REZIMU[rezim];
    const scena: Record<string, unknown> = {
      ...f.scena,
      video: f.video.jmeno,
      popis: f.popis.trim(),
      videoSekund: delka,
      videoSirka: m?.sirka ?? 0,
      videoVyska: m?.vyska ?? 0,
      videoSnimku: m?.snimku ?? 0,
      naVysku: m ? m.vyska >= m.sirka : true,
      ...(rezim === "POSTAVA" && f.postava ? { postava: f.postava.jmeno } : {}),
      ...(rezim === "PREMALOVAT" ? { refs: f.refs.length ? f.refs.map((r, i) => ({ key: i + 1, image: r.jmeno, thumb: null, position: 1 })) : [{ key: 1, image: null, thumb: null, position: 1 }] } : {}),
      ...(rezim === "ZADANI" && f.reference ? { zadaniReference: f.reference.jmeno } : {}),
      ...(rezim === "HLAS" && f.hlas ? { hlasId: f.hlas.id, hlasNazev: f.hlas.nazev, hlasVzorek: ukazka } : {}),
    };
    odeslani.mutate({
      telo: {
        karta: "UPRAVA_VIDEA",
        zadani: { params: paramsBehu(f, { prompt: rezim === "HLAS" ? (f.hlas?.nazev ?? "") : f.popis.trim() }), [scenaPole]: scena },
        vstupy: { obrazky, [poleVidea]: f.video.jmeno, ...(rezim === "HLAS" ? { hlasUkazka: ukazka } : {}) },
      },
      info: {
        zadani: f.popis.trim() || f.video.nazev,
        nazev: `${titul} · ${t(REZIMY[rezim] ?? rezim)}`,
        pomer: m ? `${m.sirka}×${m.vyska}` : "",
        sekundy: Math.round(delka),
        cesta: karta("UPRAVA_VIDEA").cesta,
      },
    });
  };

  const placeholder =
    rezim === "ZADANI" ? t("Co změnit") : rezim === "PREMALOVAT" || rezim === "PREDLOHA" ? t("Popis scény") : rezim === "POSTAVA" ? t("Scéna") : t("Poznámka k úloze (nepovinné)");

  return ramec({
    souhrn: [titul, t(REZIMY[rezim] ?? rezim), f.video?.nazev ?? null].filter(Boolean).join(" · "),
    nad: rezim === "HLAS" ? <PruhSluzby sluzba="seedvc" co={t("Změnit hlas")} /> : <PruhModely karta="UPRAVA_VIDEA" />,
    pole: (
      <PoleZadani
        hodnota={f.popis}
        onChange={(v) => uprav({ popis: v })}
        onOdeslat={() => void odesli()}
        placeholder={placeholder}
        popisek={t("Upravit video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvod}
        chyba={chybaHlasu ?? (odeslani.isError ? (odeslani.error as Error).message : null)}
        odesila={odeslani.isPending}
        volitelne={rezim === "POSTAVA" || rezim === "HLAS"}
        prilohy={<SlotSouboru druh="video" popisek={t("Video")} hodnota={f.video} onChange={(video) => uprav({ video })} />}
        pod={
          <>
            <KrokBehu krok={krok} />
            {                                                                            }
            {rezim === "HLAS" ? null : <TlacitkoPrekladu pole={[{ text: f.popis, nastav: (v) => uprav({ popis: v }) }]} />}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Co udělat")}>
          <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, "scailScene", "rezim")} zvolena={rezim} popisky={REZIMY} onChange={(h) => upravScenu({ rezim: h })} />
        </Sekce>
        {m ? <div className="text-xs text-low">{`${m.sekund.toFixed(1)} s · ${m.sirka} × ${m.vyska}`}</div> : null}

        {rezim === "PREMALOVAT" ? (
          <>
            <PoleTextu popisek={t("Co ve videu sledovat")} hodnota={s("maskTarget", "")} onChange={(v) => upravScenu({ maskTarget: v })} placeholder="head" radku={1} />
            <Sekce nazev={t("Kolik objektů")}>
              <div className="flex gap-1.5">
                {[1, 2, 3].map((n) => (
                  <Pilulka key={n} aktivni={n === s("maskObjects", 1)} onClick={() => upravScenu({ maskObjects: n })}>
                    {n}
                  </Pilulka>
                ))}
              </div>
            </Sekce>
            <Sekce nazev={t("Čím to nahradit (nepovinné)")}>
              <RadaFotek fotky={f.refs} onChange={(refs) => uprav({ refs })} max={MAX_REFS} popisek={t("Reference")} />
            </Sekce>
            <Posuvnik popisek={t("Kolik videa zpracovat")} hodnota={s("sekundy", 5)} min={2} max={15} krok={1} onChange={(v) => upravScenu({ sekundy: v })} format={(v) => `${v} s`} />
          </>
        ) : null}

        {rezim === "POSTAVA" ? (
          <>
            <Sekce nazev={t("Čím")}>
              <VyberModelu modely={vyctyAZvolena(popis.data, "scailScene", "motorPostavy").map((id) => ({ id, title: t(MOTORY[id] ?? id) }))} zvoleny={motor} onChange={(h) => upravScenu({ motorPostavy: h })} />
            </Sekce>
            <SlotSouboru druh="obrazek" popisek={t("Nová postava")} hodnota={f.postava} onChange={(postava) => uprav({ postava })} />
            {delka >= 3 ? (
              <Sekce nazev={t("Úsek videa")}>
                <Posuvnik popisek={t("Od")} hodnota={s("postavaOd", 0)} min={0} max={Math.floor(delka)} krok={1} onChange={(v) => upravScenu({ postavaOd: v })} format={(v) => `${v} s`} />
                <Posuvnik
                  popisek={t("Do")}
                  hodnota={s("postavaDo", 0) || Math.floor(delka)}
                  min={0}
                  max={Math.floor(delka)}
                  krok={1}
                  onChange={(v) => upravScenu({ postavaDo: v })}
                  format={(v) => `${v} s`}
                />
              </Sekce>
            ) : null}
            <PoleTextu popisek={t("Koho ve videu vyměnit")} hodnota={s("kohoVymenit", "")} onChange={(v) => upravScenu({ kohoVymenit: v })} placeholder="human" radku={1} />
          </>
        ) : null}

        {rezim === "PREDLOHA" ? (
          <>
            <Sekce nazev={t("Co z videa vzít")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, "scailScene", "predlohaDruh")} zvolena={s("predlohaDruh", "POZA")} popisky={DRUHY} onChange={(h) => upravScenu({ predlohaDruh: h })} />
            </Sekce>
            {Math.min(delka, 15) >= 6 ? (
              <Posuvnik
                popisek={t("Sekundy")}
                hodnota={s("predlohaSekundy", 5)}
                min={5}
                max={Math.floor(Math.min(delka, 15))}
                krok={1}
                onChange={(v) => upravScenu({ predlohaSekundy: v })}
                format={(v) => t("prvních {s} s videa", { s: v })}
              />
            ) : null}
            <VolbaVyctu hodnoty={["ano", "ne"]} zvolena={s("predlohaRychle", true) ? "ano" : "ne"} popisky={{ ano: tk("Rychlé"), ne: tk("Kvalitní") }} onChange={(h) => upravScenu({ predlohaRychle: h === "ano" })} />
          </>
        ) : null}

        {rezim === "ZADANI" ? (
          <>
            <SlotSouboru druh="obrazek" popisek={t("Reference")} hodnota={f.reference} onChange={(reference) => uprav({ reference })} />
            <VolbaVyctu hodnoty={["ano", "ne"]} zvolena={s("zadaniRychle", true) ? "ano" : "ne"} popisky={{ ano: tk("Rychlé"), ne: tk("Kvalitní") }} onChange={(h) => upravScenu({ zadaniRychle: h === "ano" })} />
          </>
        ) : null}

        {rezim === "HLAS" ? (
          <>
            {hlasy.isError ? <Chyba text={(hlasy.error as Error).message} /> : null}
            <VyberZeSeznamu
              popisek={t("Hlas")}
              hodnota={f.hlas?.id ?? ""}
              moznosti={[{ id: "", nazev: t("Vybrat hlas") }, ...(hlasy.data ?? []).map((h) => ({ id: h.id, nazev: h.name || h.id }))]}
              onChange={(id) => {
                const h = hlasy.data?.find((x) => x.id === id);
                uprav({ hlas: h ? { id: h.id, nazev: h.name || h.id } : null });
              }}
            />
          </>
        ) : null}

        <NastaveniVidea popis={popis.data} f={f} upravParams={upravParams} uprav={uprav} ovlada={{}} />
      </>
    ),
  });
}
