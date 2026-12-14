import { type ReactNode } from "react";
import { Sparkles } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, SlotSouboru, VolbaVyctu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, type Siroky, vyctyAZvolena, type Soubor, type ZakladFormulare } from "../ui/beh";
import { karta } from "../karty/karty";
import { useViditelneVolby } from "../karty/skryte";
import { lokal, t, tk } from "../i18n";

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
export const PAMET_GB = 24;

export function pametGb(sirka: number, vyska: number, snimku: number, nasobek: number): number {
  if (sirka <= 0 || vyska <= 0 || snimku <= 0) return 0;
  return (sirka * vyska * 3 * 4 * (snimku + (snimku - 1) * nasobek + 1)) / 2 ** 30;
}

function vysledekZplynuleni(sekund: number, snimku: number, nasobek: number, zpomalit: boolean): { sekund: number; fps: number } | null {
  if (sekund <= 0) return null;
  const n = Math.max(nasobek, 1);
  const fps = snimku > 1 ? snimku / sekund : 0;
  const pomer = snimku > 1 ? ((snimku - 1) * n + 1) / snimku : n;
  return zpomalit ? { sekund: sekund * pomer, fps } : { sekund: (sekund * pomer) / n, fps: fps * n };
}

const cislo = (v: number, mist: number) => v.toLocaleString(lokal(), { minimumFractionDigits: mist, maximumFractionDigits: mist });

export function FormularVylepsitVideo({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const jenViditelne = useViditelneVolby("VYLEPSENI_VIDEA");
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("rezim", "ZVETSIT");
  const upscaler = s("upscaler", "SEEDVR2");
  const m = f.video?.meta ?? null;
  const titul = t(karta("VYLEPSENI_VIDEA").title);

  const nasobek = s("nasobek", 2);
  const nasobky = !m || m.snimku <= 0 ? [2] : NASOBKY.filter((n) => pametGb(m.sirka, m.vyska, m.snimku, n) <= PAMET_GB);
  const zpomalit = s("zpomalit", false);
  const vysledek = m ? vysledekZplynuleni(m.sekund, m.snimku, nasobek, zpomalit) : null;

  const duvod = !f.video
    ? t("Vyber video, které se má vylepšit.")
    : rezim === "ZPLYNULIT" && !nasobky.length
      ? t("Video je na zplynulení moc dlouhé nebo velké. Zkrať ho nebo zmenši.")
      : rezim === "ZPLYNULIT" && !nasobky.includes(nasobek)
        ? t("Tenhle násobek se do paměti nevejde. Vyber menší.")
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
          [S]: { ...f.scena, video: f.video.jmeno, sirka: m?.sirka ?? 0, vyska: m?.vyska ?? 0, snimku: m?.snimku ?? 0, sekund: m?.sekund ?? 0, ...(m?.maZvuk === undefined ? {} : { maZvuk: m.maZvuk }) },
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
          <VolbaVyctu hodnoty={jenViditelne(vyctyAZvolena(popis.data, S, "rezim"), rezim)} zvolena={rezim} popisky={REZIMY} onChange={(h) => upravScenu({ rezim: h })} />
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
                {nasobky.map((n) => (
                  <Pilulka key={n} aktivni={n === nasobek} onClick={() => upravScenu({ nasobek: n })}>
                    {n}×
                  </Pilulka>
                ))}
              </div>
              {nasobky.length < NASOBKY.length ? <div className="text-xs text-low">{t("Větší násobek by se u tohoto videa nevešel do paměti.")}</div> : null}
            </Sekce>
            {                                                                                            }
            <div className="flex flex-wrap gap-1.5">
              <Pilulka aktivni={!zpomalit} onClick={() => upravScenu({ zpomalit: false })}>
                {t("Plynulejší pohyb (stejná délka)")}
              </Pilulka>
              <Pilulka aktivni={zpomalit} onClick={() => upravScenu({ zpomalit: true })}>
                {t("Zpomalený pohyb {n}× (bez zvuku)", { n: nasobek })}
              </Pilulka>
            </div>
            {vysledek ? (
              <div className="text-xs text-low">
                {zpomalit
                  ? t("Výsledek: {s} s bez zvuku", { s: cislo(vysledek.sekund, 1) })
                  : vysledek.fps > 0
                    ? t("Výsledek: {s} s, {fps} snímků/s", { s: cislo(vysledek.sekund, 1), fps: cislo(vysledek.fps, 0) })
                    : t("Výsledek: {s} s", { s: cislo(vysledek.sekund, 1) })}
              </div>
            ) : null}
          </>
        ) : null}
        {m ? <div className="text-xs text-low">{`${m.sekund.toFixed(1)} s · ${m.sirka} × ${m.vyska}`}</div> : null}
      </>
    ),
  });
}
