import { useMemo, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Clapperboard } from "lucide-react";
import { Chyba, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, PoleTextu, RadaFotek, SlotSouboru, VolbaVyctu, VyberZeSeznamu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, type Siroky, vyctyAZvolena,
  type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { VolbaSeedu } from "../ui/volby";
import { TlacitkoVylepseni, pomerProVylepseni } from "../ui/VylepsitZadani";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.longmm";
const S = "longMmScene";
const MAX_REFERENCI = 4;
const UZEL_LATENTU = "MiniMaxH3EasyLoadLatent_SatoDive";

interface Formular extends ZakladFormulare {
  scena: Record<string, unknown>;
  prompt: string;
  fotky: Soubor[];
  zdroj: Soubor | null;
}

const VYCHOZI: Formular = { ...ZAKLAD, scena: {}, prompt: "", fotky: [], zdroj: null };

const REZIMY: Record<string, string> = { PRVNI: tk("První záběr"), NAVAZANI: tk("Navázat") };
const MODELY: Record<string, string> = {
  TURBO: tk("Turbo"),
  FASTVIDEO: tk("FastVideo VSA"),
  EROS: tk("Eros Max"),
  TRIPLUSDVA: tk("3 + 2"),
  EROSTURBO: tk("Eros Turbo"),
  SINGULARITY: tk("Singularity"),
  V2KVALITA: tk("V2 Kvalita"),
};
const KROKY_MODELU: Record<string, number> = { TURBO: 7, FASTVIDEO: 4, EROS: 10, TRIPLUSDVA: 3, EROSTURBO: 6, SINGULARITY: 8, V2KVALITA: 20 };
const DVA_PRUCHODY = new Set(["TRIPLUSDVA"]);
const ROZLISENI: Record<string, string> = { R480: "480p", R540: tk("540p · 0,5 MP"), R640: "640p", R720: "720p", R768: tk("768p · 1 MP") };
const POMERY: Record<string, string> = { NASIRKU: tk("Na šířku"), NAVYSKU: tk("Na výšku"), CTVEREC: tk("Čtverec") };

async function nactiLatenty(): Promise<string[]> {
  const r = await fetch(`/comfy/object_info/${UZEL_LATENTU}`);
  if (!r.ok) throw new Error(t("Seznam latentů se nepodařilo načíst — server neodpovídá."));
  const d = (await r.json()) as Record<string, { input?: { required?: { latent_file?: [string[]] } } }>;
  return (d[UZEL_LATENTU]?.input?.required?.latent_file?.[0] ?? []).filter((n) => !n.startsWith("("));
}

function retez(latent: string): string {
  const m = /^(.*)_\d{5}\./.exec(latent.slice(latent.lastIndexOf("/") + 1));
  return m ? m[1] : latent;
}

export function FormularLongMiniMax({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("rezim", "PRVNI");
  const prvni = rezim === "PRVNI";
  const model = s("model", "TURBO");
  const sekundy = s("sekundy", 5);
  const nazev = s("nazev", "zaber");
  const latent = s("latent", "");
  const titul = t(karta("LONGMM").title);
  const latenty = useQuery({ queryKey: ["comfy", "latenty"], queryFn: nactiLatenty, enabled: !prvni, retry: false, staleTime: 10_000 });
  const sceny = useMemo(() => [...new Set((latenty.data ?? []).map(retez))], [latenty.data]);
  const posilaFotky = prvni || s("referenceVNavazani", false);

  const vyberScenu = (jmeno: string) => {
    const posledni = (latenty.data ?? []).filter((l) => retez(l) === jmeno).toSorted().at(-1) ?? "";
    upravScenu({ nazev: jmeno, latent: posledni });
  };

  const duvod = !f.prompt.trim()
    ? t("Napiš, co se má v záběru dít.")
    : prvni && !String(nazev).trim()
      ? t("Pojmenuj řetěz — podle toho se latenty na serveru číslují.")
      : !prvni && !f.zdroj
        ? t("Vyber video, na které se má navázat.")
        : !prvni && !latent
          ? t("Vyber latent záběru, ze kterého se pokračuje. Nabídku plní server.")
          : !popis.data
            ? popis.isError
              ? (popis.error as Error).message
              : t("Načítá se nabídka…")
            : null;

  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    const obrazky = posilaFotky ? f.fotky.map((x) => x.jmeno) : [];
    odeslani.mutate({
      telo: {
        karta: "LONGMM",
        zadani: {
          params: paramsBehu(f, { prompt: f.prompt.trim() }),
          [S]: { ...f.scena, prompt: f.prompt.trim(), reference: f.fotky.map((x) => ({ soubor: x.jmeno })), zdroj: prvni ? null : (f.zdroj?.jmeno ?? null) },
        },
        vstupy: { obrazky, video: prvni ? null : (f.zdroj?.jmeno ?? null) },
      },
      info: { zadani: f.prompt.trim(), nazev: `${titul} · ${t(REZIMY[rezim] ?? rezim)} · ${nazev}`, pomer: `${ROZLISENI[s("rozliseni", "R540")] ?? ""}`, sekundy, cesta: karta("LONGMM").cesta },
    });
  };

  return ramec({
    souhrn: [titul, t(REZIMY[rezim] ?? rezim), t(MODELY[model] ?? model), `${sekundy} s`].join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.prompt}
        onChange={(v) => uprav({ prompt: v })}
        onOdeslat={odesli}
        placeholder={t("Co se má dít")}
        popisek={t("Vygenerovat video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        pod={
          <>
            <KrokBehu krok={krok} />
            <TlacitkoVylepseni
              text={f.prompt}
              nastav={(v) => uprav({ prompt: v })}
              telo={
                !prvni
                  ? { druh: "navazani" }
                  : f.fotky.length
                    ? { druh: "reference", fotky: f.fotky.map((x) => x.jmeno), sekundy, pomer: pomerProVylepseni(s("pomer", "NASIRKU")) }
                    : { druh: "h3", sekundy, pomer: pomerProVylepseni(s("pomer", "NASIRKU")) }
              }
            />
            {posilaFotky && f.fotky.length ? <div className="px-1 text-xs text-low">{t("Na fotky se v zadání odkazuje značkami <Picture 1>, <Picture 2>…")}</div> : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Co udělat")}>
          <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "rezim")} zvolena={rezim} popisky={REZIMY} onChange={(h) => upravScenu({ rezim: h })} />
        </Sekce>
        {!prvni ? (
          <>
            {latenty.isError ? <Chyba text={(latenty.error as Error).message} /> : null}
            <VyberZeSeznamu
              popisek={t("Na kterou scénu se navazuje")}
              hodnota={sceny.includes(String(nazev)) ? String(nazev) : ""}
              moznosti={[{ id: "", nazev: "—" }, ...sceny.map((x) => ({ id: x, nazev: x }))]}
              onChange={vyberScenu}
            />
            {latent ? <div className="break-all font-kod text-xs text-low">{String(latent)}</div> : null}
            <button type="button" onClick={() => void latenty.refetch()} className="justify-self-start text-xs font-semibold text-akcent hover:text-hi">
              {t("Načíst znovu ze serveru")}
            </button>
            <SlotSouboru druh="video" popisek={t("Video, na které se navazuje")} hodnota={f.zdroj} onChange={(zdroj) => uprav({ zdroj })} />
            <Prepinac zapnuto={s("referenceVNavazani", false)} onChange={(v) => upravScenu({ referenceVNavazani: v })} popisek={t("Držet podobu z fotek")} />
          </>
        ) : null}
        {posilaFotky ? (
          <Sekce nazev={t("Podoba (reference)")}>
            <RadaFotek fotky={f.fotky} onChange={(fotky) => uprav({ fotky })} max={MAX_REFERENCI} popisek={t("Reference")} />
          </Sekce>
        ) : null}
        <Sekce nazev={t("Model")}>
          <VolbaVyctu
            hodnoty={vyctyAZvolena(popis.data, S, "model")}
            zvolena={model}
            popisky={MODELY}
            onChange={(h) => upravScenu({ model: h, kroky: KROKY_MODELU[h] ?? s("kroky", 7), dvaPruchodyVolba: -1 })}
          />
        </Sekce>
        <Posuvnik popisek={t("Kroky")} hodnota={s("kroky", 7)} min={2} max={30} krok={1} onChange={(v) => upravScenu({ kroky: v })} />
        {DVA_PRUCHODY.has(model) && prvni ? (
          <Sekce nazev={t("Dva průchody")}>
            <VolbaVyctu
              hodnoty={["1", "0"]}
              zvolena={s("dvaPruchodyVolba", -1) === 0 ? "0" : "1"}
              popisky={{ "1": tk("Zapnuto"), "0": tk("Vypnuto") }}
              onChange={(h) => upravScenu({ dvaPruchodyVolba: Number(h) })}
            />
          </Sekce>
        ) : null}
        <Posuvnik popisek={t("Ostrost detailů")} hodnota={s("ostrost", 0)} min={-0.5} max={0.5} krok={0.05} onChange={(v) => upravScenu({ ostrost: v })} format={(v) => (Math.abs(v) < 0.001 ? t("vyp") : v.toFixed(2))} />
        <Posuvnik popisek={t("Síla LoRA")} hodnota={Math.max(0, s("loraSila", -1))} min={0} max={1.2} krok={0.05} onChange={(v) => upravScenu({ loraSila: v })} format={(v) => (s("loraSila", -1) < 0 ? t("podle sestavy") : v === 0 ? t("bez") : v.toFixed(2))} />
        {prvni ? (
          <>
            <Prepinac zapnuto={s("realismus", false)} onChange={(v) => upravScenu({ realismus: v })} popisek={t("Realističtější podání")} />
            {s("realismus", false) ? <Posuvnik popisek={t("Síla")} hodnota={s("realismusSila", 0.7)} min={0} max={1.5} krok={0.05} onChange={(v) => upravScenu({ realismusSila: v })} format={(v) => v.toFixed(2)} /> : null}
            <Prepinac zapnuto={s("detaily", false)} onChange={(v) => upravScenu({ detaily: v })} popisek={t("Detaily")} />
            {s("detaily", false) ? <Posuvnik popisek={t("Síla")} hodnota={s("detailySila", 1)} min={0} max={2} krok={0.05} onChange={(v) => upravScenu({ detailySila: v })} format={(v) => v.toFixed(2)} /> : null}
            <Sekce nazev={t("Plátno")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "rozliseni")} zvolena={s("rozliseni", "R540")} popisky={ROZLISENI} onChange={(h) => upravScenu({ rozliseni: h })} />
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "pomer")} zvolena={s("pomer", "NASIRKU")} popisky={POMERY} onChange={(h) => upravScenu({ pomer: h })} />
              <div className="text-xs text-low">{t("Pro celý řetěz se volí jen teď")}</div>
            </Sekce>
            <PoleTextu popisek={t("Název scény")} hodnota={String(nazev)} onChange={(v) => upravScenu({ nazev: v })} radku={1} />
          </>
        ) : null}
        <Prepinac zapnuto={s("hudba", true)} onChange={(v) => upravScenu({ hudba: v })} popisek={t("Podkresová hudba")} />
        <Posuvnik popisek={t("Délka záběru")} hodnota={sekundy} min={2} max={30} krok={1} onChange={(v) => upravScenu({ sekundy: v })} format={(v) => `${v} s`} />
        <Sekce nazev="Attention">
          <VolbaVyctu
            hodnoty={vyctyAZvolena(popis.data, S, "pozornost")}
            zvolena={s("pozornost", "SAGE")}
            popisky={{ SAGE: tk("Sage Attention"), KITCHEN: tk("Comfy Kitchen"), SERVER: tk("Podle serveru"), PLNA: tk("PyTorch") }}
            onChange={(h) => upravScenu({ pozornost: h })}
          />
        </Sekce>
        <Posuvnik popisek={t("Sigma shift – zvuk")} hodnota={s("shiftZvuk", 3)} min={1} max={10} krok={0.1} onChange={(v) => upravScenu({ shiftZvuk: v })} format={(v) => v.toFixed(1)} />
        <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
      </>
    ),
  });
}
