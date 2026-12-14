import { useMemo, useRef, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Clapperboard } from "lucide-react";
import { Chyba, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Pokrocile, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, PoleTextu, RadaFotek, SlotSouboru, VolbaVyctu, VyberZeSeznamu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, type Siroky, vyctyAZvolena, podleRychlosti,
  type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { VolbaSeedu } from "../ui/volby";
import { TlacitkoVylepseni, pomerProVylepseni } from "../ui/VylepsitZadani";
import { karta } from "../karty/karty";
import { useViditelneVolby } from "../karty/skryte";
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

const REZIMY: Record<string, string> = { PRVNI: tk("Nová scéna"), NAVAZANI: tk("Navázat na předchozí záběr") };
const MODELY: Record<string, string> = {
  TURBO: tk("Rychlé"),
  FASTVIDEO: tk("Nejrychlejší"),
  EROS: tk("Kvalitní s detaily"),
  TRIPLUSDVA: tk("Ostřejší (dva průchody)"),
  EROSTURBO: tk("Rychlé s detaily"),
  SINGULARITY: tk("Ostré HD"),
  V2KVALITA: tk("Nejvěrnější"),
};
const POPIS_MODELU: Record<string, string> = {
  TURBO: tk("Rychlý, běžná kvalita. Dobrá volba pro začátek."),
  FASTVIDEO: tk("Nejrychlejší, méně detailu."),
  EROS: tk("Víc drobných detailů než Rychlé, trvá déle."),
  TRIPLUSDVA: tk("Dva průchody: nejdřív hrubě, pak doladí — ostřejší, pomalejší."),
  EROSTURBO: tk("Víc drobných detailů a pořád rychlé."),
  SINGULARITY: tk("Nejdřív menší video, pak z něj dopočítá ostré HD."),
  V2KVALITA: tk("Nejvíc se drží zadání, je nejpomalejší."),
};
const KROKY_MODELU: Record<string, number> = { TURBO: 7, FASTVIDEO: 4, EROS: 10, TRIPLUSDVA: 3, EROSTURBO: 6, SINGULARITY: 8, V2KVALITA: 20 };
const DVA_PRUCHODY = new Set(["TRIPLUSDVA"]);
const ROZLISENI: Record<string, string> = {
  R480: tk("Malé (480p)"),
  R540: tk("Menší (540p)"),
  R640: tk("Střední (640p)"),
  R720: tk("HD (720p)"),
  R768: tk("Větší (768p)"),
};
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

function posledniLatent(seznam: string[], scena: string): string {
  return seznam.filter((l) => retez(l) === scena).toSorted().at(-1) ?? "";
}

export function FormularLongMiniMax({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const jenViditelne = useViditelneVolby("LONGMM");
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("rezim", "PRVNI");
  const prvni = rezim === "PRVNI";
  const model = s("model", "TURBO");
  const sekundy = s("sekundy", 5);
  const nazev = s("nazev", "zaber");
  const ulozenyLatent = s("latent", "");
  const titul = t(karta("LONGMM").title);
  const latenty = useQuery({ queryKey: ["comfy", "latenty"], queryFn: nactiLatenty, enabled: !prvni, retry: false, staleTime: 10_000 });
  const sceny = useMemo(() => [...new Set((latenty.data ?? []).map(retez))], [latenty.data]);
  const posilaFotky = prvni || s("referenceVNavazani", false);

  const latent = prvni ? ulozenyLatent : posledniLatent(latenty.data ?? [], String(nazev)) || ulozenyLatent;
  const cisloZaberu = Number(/_(\d{5})\./.exec(latent)?.[1] ?? 0);
  const posila = useRef(false);

  const vyberScenu = (jmeno: string) => {
    upravScenu({ nazev: jmeno, latent: posledniLatent(latenty.data ?? [], jmeno) });
  };

  const duvod = !f.prompt.trim()
    ? t("Napiš, co se má v záběru dít.")
    : prvni && !String(nazev).trim()
      ? t("Pojmenuj scénu — podle názvu na ni později navážeš.")
      : !prvni && !f.zdroj
        ? t("Vyber video, na které se má navázat.")
        : !prvni && !latent
          ? t("Vyber scénu, na kterou se navazuje.")
          : !popis.data
            ? popis.isError
              ? (popis.error as Error).message
              : t("Načítá se nabídka…")
            : null;

  const odesli = async () => {
    if (duvod || odeslani.isPending || posila.current) return;
    let navazat = latent;
    if (!prvni) {
      posila.current = true;
      try {
        const cerstve = (await latenty.refetch()).data;
        if (cerstve) navazat = posledniLatent(cerstve, String(nazev)) || navazat;
      } finally {
        posila.current = false;
      }
    }
    const obrazky = posilaFotky ? f.fotky.map((x) => x.jmeno) : [];
    odeslani.mutate({
      telo: {
        karta: "LONGMM",
        zadani: {
          params: paramsBehu(f, { prompt: f.prompt.trim() }),
          [S]: { ...f.scena, ...(prvni ? {} : { latent: navazat }), prompt: f.prompt.trim(), reference: f.fotky.map((x) => ({ soubor: x.jmeno })), zdroj: prvni ? null : (f.zdroj?.jmeno ?? null) },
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
        onOdeslat={() => void odesli()}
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
            {posilaFotky && f.fotky.length ? <div className="px-1 text-xs text-low">{t("V zadání můžeš na fotky odkázat: <Picture 1> je první fotka, <Picture 2> druhá…")}</div> : null}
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
            {latent ? (
              <div className="text-xs text-low">{cisloZaberu ? t("Naváže se na poslední záběr této scény (záběr {n}).", { n: cisloZaberu }) : t("Naváže se na poslední záběr této scény.")}</div>
            ) : null}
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
        <Sekce nazev={t("Rychlost a kvalita")}>
          <VyberModelu
            popisek={t("Rychlost a kvalita")}
            modely={jenViditelne(podleRychlosti(vyctyAZvolena(popis.data, S, "model")), model).map((id) => ({ id, title: t(MODELY[id] ?? id), popis: POPIS_MODELU[id] ? t(POPIS_MODELU[id]) : undefined }))}
            zvoleny={model}
            onChange={(h) => upravScenu({ model: h, kroky: KROKY_MODELU[h] ?? s("kroky", 7), dvaPruchodyVolba: -1 })}
          />
        </Sekce>
        {prvni ? (
          <>
            <Sekce nazev={t("Velikost a tvar videa")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "rozliseni")} zvolena={s("rozliseni", "R540")} popisky={ROZLISENI} onChange={(h) => upravScenu({ rozliseni: h })} />
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "pomer")} zvolena={s("pomer", "NASIRKU")} popisky={POMERY} onChange={(h) => upravScenu({ pomer: h })} />
              <div className="text-xs text-low">{t("Platí pro celou scénu i navazující záběry — později už nejde změnit.")}</div>
            </Sekce>
            <PoleTextu
              popisek={t("Název scény")}
              hodnota={String(nazev) === "zaber" ? "" : String(nazev)}
              onChange={(v) => upravScenu({ nazev: v.trim() ? v : "zaber" })}
              radku={1}
              placeholder={t("např. Vlak na nádraží")}
            />
            <p className="-mt-2 text-xs text-low">{t("Podle názvu na scénu později navážeš. Nepovinné.")}</p>
          </>
        ) : null}
        <Prepinac zapnuto={s("hudba", true)} onChange={(v) => upravScenu({ hudba: v })} popisek={t("Podkresová hudba")} />
        <Posuvnik popisek={t("Délka záběru")} hodnota={sekundy} min={2} max={30} krok={1} onChange={(v) => upravScenu({ sekundy: v })} format={(v) => `${v} s`} />
        <Pokrocile souhrn={f.seedNahodny ? t("kroky, ostrost, výpočet, náhoda") : t("pevné číslo {seed}", { seed: f.seed })}>
          <Posuvnik popisek={t("Počet kroků")} hodnota={s("kroky", 7)} min={2} max={30} krok={1} onChange={(v) => upravScenu({ kroky: v })} />
          <p className="-mt-3 text-xs text-low">{t("Víc kroků = víc detailu, ale déle to trvá. Při změně rychlosti se nastaví doporučená hodnota.")}</p>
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
          <Posuvnik popisek={t("Ostrost detailů")} hodnota={s("ostrost", 0)} min={-0.5} max={0.5} krok={0.05} onChange={(v) => upravScenu({ ostrost: v })} format={(v) => (Math.abs(v) < 0.001 ? t("beze změny") : v > 0 ? t("ostřejší {v}", { v: v.toFixed(2) }) : t("měkčí {v}", { v: v.toFixed(2) }))} />
          <Posuvnik popisek={t("Síla doplňků (LoRA)")} hodnota={Math.max(0, s("loraSila", -1))} min={0} max={1.2} krok={0.05} onChange={(v) => upravScenu({ loraSila: v })} format={(v) => (s("loraSila", -1) < 0 ? t("doporučená") : v === 0 ? t("bez doplňků") : v.toFixed(2))} />
          {prvni ? (
            <>
              <Prepinac zapnuto={s("realismus", false)} onChange={(v) => upravScenu({ realismus: v })} popisek={t("Realističtější podání")} />
              {s("realismus", false) ? <Posuvnik popisek={t("Síla")} hodnota={s("realismusSila", 0.7)} min={0} max={1.5} krok={0.05} onChange={(v) => upravScenu({ realismusSila: v })} format={(v) => v.toFixed(2)} /> : null}
              <Prepinac zapnuto={s("detaily", false)} onChange={(v) => upravScenu({ detaily: v })} popisek={t("Víc drobných detailů")} />
              {s("detaily", false) ? <Posuvnik popisek={t("Síla")} hodnota={s("detailySila", 1)} min={0} max={2} krok={0.05} onChange={(v) => upravScenu({ detailySila: v })} format={(v) => v.toFixed(2)} /> : null}
            </>
          ) : null}
          <Sekce nazev={t("Způsob výpočtu")}>
            <VolbaVyctu
              hodnoty={vyctyAZvolena(popis.data, S, "pozornost")}
              zvolena={s("pozornost", "SAGE")}
              popisky={{ SAGE: tk("Rychlejší (Sage)"), KITCHEN: tk("Výchozí"), SERVER: tk("Podle serveru"), PLNA: tk("Nejjistější (PyTorch)") }}
              onChange={(h) => upravScenu({ pozornost: h })}
            />
            <p className="text-xs text-low">{t("Mění jen rychlost výpočtu, ne vzhled. Když si nejsi jistý, nech výchozí.")}</p>
          </Sekce>
          <Posuvnik popisek={t("Volnost zvuku")} hodnota={s("shiftZvuk", 3)} min={1} max={10} krok={0.1} onChange={(v) => upravScenu({ shiftZvuk: v })} format={(v) => v.toFixed(1)} />
          <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
        </Pokrocile>
      </>
    ),
  });
}
