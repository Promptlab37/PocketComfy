import { useRef, useState, type ReactNode } from "react";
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
import { useSkryteVolby } from "../karty/skryte";
import { klicVolby } from "../karty/volbyKaret";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { lokal, t, tk } from "../i18n";
import { PAMET_GB, pametGb } from "./VylepsitVideo";

const KLIC = "pocketcomfy.beh.upravit";
const SCENA_REZIMU: Record<string, string | null> = { PREMALOVAT: "scailScene", POSTAVA: "scailScene", PREDLOHA: "cnScene", ZADANI: "berniniScene", HLAS: "hlasScene", RYCHLOST: "rychlostScene" };
const VIDEO_REZIMU: Record<string, string> = { PREMALOVAT: "video", POSTAVA: "scailVideo", PREDLOHA: "cnVideo", ZADANI: "berniniVideo", HLAS: "hlasVideo", RYCHLOST: "rychlostVideo" };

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
  RYCHLOST: tk("Rychlost pohybu"),
};
const MOTORY: Record<string, string> = { SCAIL: tk("SCAIL-2 · celé video"), H3: tk("MiniMax H3 · do 20 s") };
const TEXT_NACITAM_HLAS = tk("Načítám hlas…");
const DRUHY: Record<string, string> = { OBRYSY: tk("Obrysy"), POZA: tk("Póza") };
const MAX_REFS = 6;
const H3_POSTAVA_MAX_S = 20;
const UZEL_RYCHLOSTI = "PocketRychlost_v1";
const RYCHLOST_MIN = 0.5;
const RYCHLOST_MAX = 3;
const RYCHLOST_MIN_USEK_S = 0.2;
const RYCHLOST_NASOBEK = 2;

async function umiRychlost(): Promise<boolean> {
  const r = await fetch(`/comfy/object_info/${UZEL_RYCHLOSTI}`);
  if (!r.ok) return false;
  return UZEL_RYCHLOSTI in ((await r.json()) as Record<string, unknown>);
}

const cislo = (v: number) => v.toLocaleString(lokal(), { minimumFractionDigits: 1, maximumFractionDigits: 1 });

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
  const skryteVolby = useSkryteVolby();
  const motoryVidet = ["SCAIL", "H3"].filter((id) => !skryteVolby.has(klicVolby("UPRAVA_VIDEA", `POSTAVA_${id}`)));
  const m = f.video?.meta ?? null;
  const delka = m?.sekund ?? 0;
  const hlasy = useQuery({ queryKey: ["higgs", "hlasy"], queryFn: nactiHlasy, enabled: rezim === "HLAS", retry: false, staleTime: 60_000 });
  const [chybaHlasu, setChybaHlasu] = useState<string | null>(null);
  const [nacitaHlas, setNacitaHlas] = useState(false);
  const pripravuje = useRef(false);
  const celkem = delka > 0 ? delka : 5;
  const usekOd = Math.min(Math.max(s("postavaOd", 0), 0), Math.max(0, celkem - 2));
  const usekStrop = Math.min(celkem, usekOd + (motor === "H3" ? H3_POSTAVA_MAX_S : Infinity));
  const zvolenyKonec = s("postavaDo", 0);
  const usekDo = Math.max(zvolenyKonec <= 0 ? usekStrop : Math.min(Math.max(zvolenyKonec, usekOd), usekStrop), Math.min(celkem, usekOd + 2));
  const modely = useQuery({ queryKey: ["modely"], queryFn: nactiModely, enabled: rezim === "HLAS", retry: false, staleTime: 20_000 });
  const sluzbaHlasu = modely.data?.sluzby?.seedvc;
  const hlasChybi = rezim === "HLAS" && !!sluzbaHlasu && sluzbaHlasu.stav !== "hotovo";
  const rychlostUmi = useQuery({ queryKey: ["comfy", "uzel", UZEL_RYCHLOSTI], queryFn: umiRychlost, retry: false, staleTime: 60_000 });
  const rychlost = Math.round(Math.min(Math.max(s("rychlost", 1.5), RYCHLOST_MIN), RYCHLOST_MAX) * 10) / 10;
  const jenCast = s("rychlostCast", false) && delka > 0;
  const rychlostOd = jenCast ? Math.min(Math.max(s("rychlostOd", 0), 0), delka) : 0;
  const rychlostDo = !jenCast || s("rychlostDo", 0) <= 0 ? delka : Math.min(Math.max(s("rychlostDo", 0), 0), delka);
  const rychlostUsek = Math.max(rychlostDo - rychlostOd, 0);
  const rychlostVysledek = delka > 0 ? delka - rychlostUsek + rychlostUsek / rychlost : null;
  const titul = t(karta("UPRAVA_VIDEA").title);
  const naAio =rezim === "PREMALOVAT" || (rezim === "POSTAVA" && motor === "H3");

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
              : rezim === "HLAS" && m?.maZvuk === false
                ? t("Video nemá zvuk.")
              : rezim === "HLAS" && !f.hlas
                ? t("Vyber hlas z knihovny.")
                : rezim === "RYCHLOST" && jenCast && rychlostDo - rychlostOd < RYCHLOST_MIN_USEK_S
                  ? t("Začátek úseku musí být před jeho koncem.")
                  : rezim === "RYCHLOST" && m && pametGb(m.sirka, m.vyska, m.snimku, RYCHLOST_NASOBEK) > PAMET_GB
                    ? t("Video je na změnu rychlosti moc dlouhé nebo velké. Zkrať ho nebo zmenši.")
                : !popis.data
                  ? popis.isError
                    ? (popis.error as Error).message
                    : t("Načítá se nabídka…")
                  : null;

  const odesli = async () => {
    if (duvod || odeslani.isPending || pripravuje.current || !f.video) return;
    const scenaPole = SCENA_REZIMU[rezim];
    if (!scenaPole) return;
    setChybaHlasu(null);
    let ukazka = "";
    if (rezim === "HLAS" && f.hlas) {
      pripravuje.current = true;
      setNacitaHlas(true);
      try {
        ukazka = await ukazkaHlasu(f.hlas.id);
      } catch (e) {
        setChybaHlasu((e as Error).message);
        return;
      } finally {
        pripravuje.current = false;
        setNacitaHlas(false);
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
      ...(m?.maZvuk === undefined ? {} : { videoMaZvuk: m.maZvuk }),
      ...(rezim === "POSTAVA" && f.postava ? { postava: f.postava.jmeno } : {}),
      ...(rezim === "PREMALOVAT" ? { refs: f.refs.length ? f.refs.map((r, i) => ({ key: i + 1, image: r.jmeno, thumb: null, position: 1 })) : [{ key: 1, image: null, thumb: null, position: 1 }] } : {}),
      ...(rezim === "ZADANI" && f.reference ? { zadaniReference: f.reference.jmeno } : {}),
      ...(rezim === "HLAS" && f.hlas ? { hlasId: f.hlas.id, hlasNazev: f.hlas.nazev, hlasVzorek: ukazka } : {}),
      ...(rezim === "RYCHLOST" ? { rezim, rychlost, rychlostCast: jenCast, rychlostOd, rychlostDo: jenCast ? rychlostDo : 0, rychlostNabeh: s("rychlostNabeh", 0.5) } : {}),
    };
    const params =
      rezim === "RYCHLOST"
        ? paramsBehu(f, { prompt: `${t("Rychlost pohybu")} ${cislo(rychlost)}×`, steps: 1 })
        : paramsBehu(f, { prompt: rezim === "HLAS" ? (f.hlas?.nazev ?? "") : f.popis.trim() });
    odeslani.mutate({
      telo: {
        karta: "UPRAVA_VIDEA",
        zadani: { params, [scenaPole]: scena },
        vstupy: { obrazky, [poleVidea]: f.video.jmeno, ...(rezim === "HLAS" ? { hlasUkazka: ukazka } : {}) },
      },
      info: {
        zadani: f.popis.trim() || f.video.nazev,
        nazev: `${titul} · ${t(REZIMY[rezim] ?? rezim)}`,
        pomer: m ? `${m.sirka}×${m.vyska}` : "",
        sekundy: Math.round(rezim === "POSTAVA" && delka > 0 ? usekDo - usekOd : rezim === "RYCHLOST" ? (rychlostVysledek ?? delka) : delka),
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
        odesila={odeslani.isPending || nacitaHlas}
        volitelne={rezim === "POSTAVA" || rezim === "HLAS" || rezim === "RYCHLOST"}
        prilohy={
          <SlotSouboru
            druh="video"
            popisek={t("Video")}
            hodnota={f.video}
            onChange={(video) => uprav((st) => (video?.jmeno === st.video?.jmeno ? { video } : { video, scena: { ...st.scena, postavaOd: 0, postavaDo: 0, rychlostCast: false, rychlostOd: 0, rychlostDo: 0 } }))}
          />
        }
        pod={
          <>
            <KrokBehu krok={nacitaHlas ? TEXT_NACITAM_HLAS : krok} />
            {                                                                                                }
            {                                                                                 }
            {rezim === "HLAS" || rezim === "RYCHLOST" ? null : (
              <TlacitkoPrekladu
                pole={[
                  { text: f.popis, nastav: (v) => uprav({ popis: v }) },
                  ...(rezim === "PREMALOVAT" ? [{ text: s("maskTarget", ""), nastav: (v: string) => upravScenu({ maskTarget: v }) }] : []),
                ]}
              />
            )}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Co udělat")}>
          <VolbaVyctu
            hodnoty={vyctyAZvolena(popis.data, "scailScene", "rezim")
              .filter((h) => h !== "RYCHLOST" || rychlostUmi.data === true || rezim === "RYCHLOST")
              .filter((h) => h === rezim || (h === "POSTAVA" ? motoryVidet.length > 0 : !skryteVolby.has(klicVolby("UPRAVA_VIDEA", h))))}
            zvolena={rezim}
            popisky={REZIMY}
            onChange={(h) => upravScenu(h === "POSTAVA" && motoryVidet.length && !motoryVidet.includes(motor) ? { rezim: h, motorPostavy: motoryVidet[0] } : { rezim: h })}
          />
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
              <VyberModelu modely={vyctyAZvolena(popis.data, "scailScene", "motorPostavy").filter((id) => id === motor || motoryVidet.includes(id)).map((id) => ({ id, title: t(MOTORY[id] ?? id) }))} zvoleny={motor} onChange={(h) => upravScenu({ motorPostavy: h })} />
            </Sekce>
            <SlotSouboru druh="obrazek" popisek={t("Nová postava")} hodnota={f.postava} onChange={(postava) => uprav({ postava })} />
            {delka >= 3 ? (
              <Sekce nazev={t("Úsek videa")}>
                {                                                                                                       }
                <Posuvnik popisek={t("Od")} hodnota={Math.floor(usekOd)} min={0} max={Math.max(0, Math.floor(delka) - 2)} krok={1} onChange={(v) => upravScenu({ postavaOd: v })} format={(v) => `${v} s`} />
                <Posuvnik
                  popisek={t("Do")}
                  hodnota={Math.floor(usekDo)}
                  min={2}
                  max={Math.floor(delka)}
                  krok={1}
                  onChange={(v) => upravScenu({ postavaDo: v })}
                  format={(v) => `${v} s`}
                />
                <div className="text-xs text-low">
                  {t("Zpracuje se {od}–{do} s.", { od: usekOd.toFixed(0), do: usekDo.toFixed(0) })}
                  {motor === "H3" && celkem - usekOd > H3_POSTAVA_MAX_S ? ` ${t("MiniMax H3 zvládne nejvýš 20 s.")}` : ""}
                </div>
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

        {rezim === "RYCHLOST" ? (
          <>
            <Sekce nazev={t("Rychlost")}>
              <Posuvnik
                popisek={t("Rychlost pohybu")}
                hodnota={rychlost}
                min={RYCHLOST_MIN}
                max={RYCHLOST_MAX}
                krok={0.1}
                onChange={(v) => upravScenu({ rychlost: Math.round(v * 10) / 10 })}
                format={(v) => (v > 1.04 ? t("{n}× rychleji", { n: cislo(v) }) : v < 0.96 ? t("{n}× pomaleji", { n: cislo(v) }) : t("beze změny"))}
              />
              <div className="text-xs text-low">{t("Pohyb se zrychlí nebo zpomalí plynule a zvuk se přizpůsobí.")}</div>
            </Sekce>
            {                                                 }
            {delka >= 1 ? (
              <Sekce nazev={t("Úsek videa")}>
                <div className="flex flex-wrap gap-1.5">
                  <Pilulka aktivni={!jenCast} onClick={() => upravScenu({ rychlostCast: false })}>
                    {t("Celé video")}
                  </Pilulka>
                  <Pilulka
                    aktivni={jenCast}
                    onClick={() => {
                      const od = s("rychlostOd", 0);
                      const konec = s("rychlostDo", 0);
                      upravScenu(konec <= 0 || konec > delka || od >= konec ? { rychlostCast: true, rychlostOd: Math.round(delka * 2.5) / 10, rychlostDo: Math.round(delka * 7.5) / 10 } : { rychlostCast: true });
                    }}
                  >
                    {t("Jen část")}
                  </Pilulka>
                </div>
                {jenCast ? (
                  <>
                    <Posuvnik popisek={t("Od")} hodnota={rychlostOd} min={0} max={delka} krok={0.1} onChange={(v) => upravScenu({ rychlostOd: Math.round(v * 10) / 10 })} format={(v) => `${cislo(v)} s`} />
                    <Posuvnik popisek={t("Do")} hodnota={rychlostDo} min={0} max={delka} krok={0.1} onChange={(v) => upravScenu({ rychlostDo: Math.round(v * 10) / 10 })} format={(v) => `${cislo(v)} s`} />
                  </>
                ) : null}
                {rychlostVysledek !== null ? <div className="text-xs text-low">{t("Výsledek: {s} s", { s: cislo(rychlostVysledek) })}</div> : null}
              </Sekce>
            ) : null}
          </>
        ) : null}

        <NastaveniVidea popis={popis.data} f={f} upravParams={upravParams} uprav={uprav} ovlada={{}} />
      </>
    ),
  });
}
