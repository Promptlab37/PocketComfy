import { type ReactNode } from "react";
import { Sparkles } from "lucide-react";
import { Chyba, Pilulka, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, SlotSouboru, VolbaVyctu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, type Siroky, vyctyAZvolena, type Soubor, type ZakladFormulare } from "../ui/beh";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.vylepsit";
const S = "interpScene";
const OBNOVA_MAX_S = 15;

interface Formular extends ZakladFormulare {
  scena: Record<string, unknown>;
  video: Soubor | null;
}

const VYCHOZI: Formular = { ...ZAKLAD, scena: {}, video: null };
const REZIMY: Record<string, string> = { ZVETSIT: tk("Zvětšit"), ZPLYNULIT: tk("Zplynulit"), OBNOVIT: tk("Obnovit detaily") };
const ZVETSOVACE: Record<string, string> = {
  SEEDVR2: tk("Dokreslit detaily (pomalé)"),
  RTX: tk("Jen zaostřit (rychlé)"),
  RECAVSR: tk("ReCaVSR – ostré, drží tváře"),
};
const NASOBKY = [2, 3, 4];

export function FormularVylepsitVideo({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("rezim", "ZVETSIT");
  const upscaler = s("upscaler", "SEEDVR2");
  const m = f.video?.meta ?? null;
  const titul = t(karta("VYLEPSENI_VIDEA").title);

  const duvod = !f.video
    ? t("Vyber video, které se má vylepšit.")
    : rezim === "OBNOVIT" && m && m.sekund > OBNOVA_MAX_S + 0.05
        ? t("Obnovit detaily zvládne video do {s} s. Zkrať ho.", { s: OBNOVA_MAX_S })
        : !popis.data
          ? popis.isError
            ? (popis.error as Error).message
            : t("Načítá se nabídka…")
          : null;

  const odesli = () => {
    if (duvod || odeslani.isPending || !f.video) return;
    odeslani.mutate({
      telo: {
        karta: "VYLEPSENI_VIDEA",
        zadani: {
          params: paramsBehu(f, { prompt: "" }),
          [S]: { ...f.scena, video: f.video.jmeno, sirka: m?.sirka ?? 0, vyska: m?.vyska ?? 0, snimku: m?.snimku ?? 0, sekund: m?.sekund ?? 0 },
        },
        vstupy: rezim === "ZVETSIT" ? { video: f.video.jmeno } : { interpVideo: f.video.jmeno },
      },
      info: { zadani: f.video.nazev, nazev: `${titul} · ${t(REZIMY[rezim] ?? rezim)}`, pomer: m ? `${m.sirka}×${m.vyska}` : "", sekundy: Math.round(m?.sekund ?? 0), cesta: karta("VYLEPSENI_VIDEA").cesta },
    });
  };

  return ramec({
    souhrn: [titul, t(REZIMY[rezim] ?? rezim), f.video?.nazev ?? null].filter(Boolean).join(" · "),
    pole: (
      <PoleZadani
        bezTextu
        hodnota=""
        onChange={() => undefined}
        onOdeslat={odesli}
        placeholder=""
        popisek={t("Vylepšit video")}
        ikona={<Sparkles size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        prilohy={<SlotSouboru druh="video" popisek={t("Video")} hodnota={f.video} onChange={(video) => uprav({ video })} />}
        pod={
          <>
            <KrokBehu krok={krok} />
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
        {rezim === "ZVETSIT" ? (
          <>
            <Sekce nazev={t("Zvětšovač")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, S, "upscaler")} zvolena={upscaler} popisky={ZVETSOVACE} onChange={(h) => upravScenu({ upscaler: h })} />
            </Sekce>
            {upscaler === "SEEDVR2" ? (
              <Posuvnik popisek={t("Kratší hrana výsledku")} hodnota={s("upscaleResolution", 1080)} min={720} max={2160} krok={120} onChange={(v) => upravScenu({ upscaleResolution: v })} format={(v) => `${v} px`} />
            ) : (
              <Posuvnik popisek={t("Kolikrát zvětšit")} hodnota={s("upscaleMultiplier", 2)} min={2} max={4} krok={1} onChange={(v) => upravScenu({ upscaleMultiplier: v })} format={(v) => `${v}×`} />
            )}
            {upscaler === "RECAVSR" ? (
              <p className="text-sm text-mid">{t("Full HD 2× = 4K. Video s víc záběry zvětšuj po záběrech – po střihu se obraz chvíli vlní.")}</p>
            ) : null}
          </>
        ) : null}
        {rezim === "ZPLYNULIT" ? (
          <>
            <Sekce nazev={t("Plynulost (násobek)")}>
              <div className="flex flex-wrap gap-1.5">
                {NASOBKY.map((n) => (
                  <Pilulka key={n} aktivni={n === s("nasobek", 2)} onClick={() => upravScenu({ nasobek: n })}>
                    {n}×
                  </Pilulka>
                ))}
              </div>
            </Sekce>
            <Prepinac zapnuto={s("zpomalit", false)} onChange={(v) => upravScenu({ zpomalit: v })} popisek={t("Zpomalit")} />
          </>
        ) : null}
        {m ? <div className="text-xs text-low">{`${m.sekund.toFixed(1)} s · ${m.sirka} × ${m.vyska}`}</div> : null}
      </>
    ),
  });
}
