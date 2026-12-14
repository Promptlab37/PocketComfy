import { type ReactNode } from "react";
import { Clapperboard } from "lucide-react";
import { Chyba, Pilulka, Posuvnik } from "../ui/prvky";
import { Pokrocile, PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, PoleTextu, SlotSouboru, VolbaVyctu, ZAKLAD, paramsBehu, poleSceny, useKartaBehu, type Siroky, vyctyAZvolena, type Soubor, type ZakladFormulare } from "../ui/beh";
import { VolbaSeedu } from "../ui/volby";
import { karta } from "../karty/karty";
import { useViditelneVolby } from "../karty/skryte";
import { TlacitkoPrekladu } from "../ui/VylepsitZadani";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.pohyb";

interface Formular extends ZakladFormulare {
  rezim: "HUDBA" | "VIDEO";
  dance: Record<string, unknown>;
  fotka: Soubor | null;
  hudba: Soubor | null;
  popis: string;
  animFotka: Soubor | null;
  video: Soubor | null;
  postava: string;
  prostredi: string;
  pohyb: string;
}

const VYCHOZI: Formular = {
  ...ZAKLAD, rezim: "HUDBA", dance: {}, fotka: null, hudba: null, popis: "", animFotka: null, video: null, postava: "", prostredi: "", pohyb: "",
};

const REZIMY: Record<string, string> = { HUDBA: tk("Podle hudby"), VIDEO: tk("Podle videa") };
const KVALITY: Record<string, string> = { RYCHLE: tk("480 × 832 — rychlejší"), PLNE: tk("720 × 1280 — jako v předloze") };
const STYLY: Record<string, string> = { LATINA: tk("Latina"), STREET: tk("Street dance"), KPOP: tk("K-pop"), KLASIKA: tk("Klasický tanec"), STEP: tk("Step") };
const ROZSAHY: Record<string, string> = { MALY: tk("Drobné pohyby"), STREDNI: tk("Střední"), VELKY: tk("Výrazné"), MAXIMALNI: tk("Maximální") };
const DELKY = [5, 10, 15, 20, 25, 30];

export function FormularPohyb({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const jenViditelne = useViditelneVolby("POHYB");
  const d = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, "danceScene", f.dance, jmeno, nahradni);
  const upravDance = (z: Record<string, unknown>) => uprav((st) => ({ dance: { ...st.dance, ...z } }));
  const hudba = f.rezim === "HUDBA";
  const sekundy = d("sekundy", 5);
  const titul = t(karta("POHYB").title);

  const duvod = hudba
    ? !f.fotka
      ? t("Vyber fotku člověka, který má tančit.")
      : !f.hudba
        ? t("Vyber hudbu, na kterou se bude tančit.")
        : f.hudba.meta && f.hudba.meta.sekund > 0 && f.hudba.meta.sekund < sekundy
          ? t("Hudba je kratší než zvolená délka videa. Zkrať video nebo vyber delší skladbu.")
          : null
    : !f.animFotka
      ? t("Vyber fotku postavy.")
      : !f.video
        ? t("Vyber video s pohybem.")
        :
          !f.video.meta
          ? t("Video se nepodařilo přečíst. Vyber jiný klip.")
          : null;
  const duvodCely = duvod ?? (!popis.data ? (popis.isError ? (popis.error as Error).message : t("Načítá se nabídka…")) : null);

  const odesli = () => {
    if (duvodCely || odeslani.isPending) return;
    if (hudba) {
      odeslani.mutate({
        telo: {
          karta: "POHYB",
          zadani: {
            params: paramsBehu(f, { prompt: f.popis.trim() }),
            danceScene: { ...f.dance, fotka: f.fotka!.jmeno, hudba: f.hudba!.jmeno, hudbaSekund: f.hudba!.meta?.sekund ?? 0, popis: f.popis.trim() },
          },
          vstupy: { obrazky: [f.fotka!.jmeno], danceHudba: f.hudba!.jmeno },
        },
        info: { zadani: f.popis.trim() || f.hudba!.nazev, nazev: `${titul} · ${t(REZIMY.HUDBA)}`, pomer: t(KVALITY[d("kvalita", "RYCHLE")] ?? KVALITY.RYCHLE), sekundy, cesta: karta("POHYB").cesta },
      });
    } else {
      const m = f.video!.meta;
      odeslani.mutate({
        telo: {
          karta: "POHYB",
          zadani: {
            params: paramsBehu(f, { prompt: f.pohyb.trim() }),
            animateScene: {
              fotka: f.animFotka!.jmeno, video: f.video!.jmeno, videoSekund: m?.sekund ?? 0, videoSnimku: m?.snimku ?? 0,
              naVysku: m ? m.vyska >= m.sirka : true, postava: f.postava.trim(), prostredi: f.prostredi.trim(), pohyb: f.pohyb.trim(),
            },
          },
          vstupy: { obrazky: [f.animFotka!.jmeno], animateVideo: f.video!.jmeno },
        },
        info: { zadani: f.pohyb.trim() || f.video!.nazev, nazev: `${titul} · ${t(REZIMY.VIDEO)}`, pomer: m ? `${m.sirka}×${m.vyska}` : "", sekundy: Math.round(m?.sekund ?? 0), cesta: karta("POHYB").cesta },
      });
    }
  };

  return ramec({
    doNastaveni: duvod !== null,
    souhrn: [titul, t(REZIMY[f.rezim]), hudba ? `${sekundy} s` : null].filter(Boolean).join(" · "),
    pole: (
      <PoleZadani
        hodnota={hudba ? f.popis : f.pohyb}
        onChange={(v) => uprav(hudba ? { popis: v } : { pohyb: v })}
        onOdeslat={odesli}
        placeholder={hudba ? t("Doplnění zadání (nepovinné)") : t("Pohyb")}
        popisek={t("Vygenerovat video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvodCely}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        volitelne
        pod={
          <>
            <KrokBehu krok={krok} />
            {                                                                                         }
            <TlacitkoPrekladu
              pole={
                hudba
                  ? [{ text: f.popis, nastav: (v) => uprav({ popis: v }) }]
                  : [
                      { text: f.pohyb, nastav: (v) => uprav({ pohyb: v }) },
                      { text: f.postava, nastav: (v) => uprav({ postava: v }) },
                      { text: f.prostredi, nastav: (v) => uprav({ prostredi: v }) },
                    ]
              }
            />
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Podle čeho se hýbe")}>
          <div className="flex flex-wrap gap-1.5">
            {jenViditelne(["HUDBA", "VIDEO"] as const, f.rezim).map((r) => (
              <Pilulka key={r} aktivni={f.rezim === r} onClick={() => uprav({ rezim: r })}>
                {t(REZIMY[r])}
              </Pilulka>
            ))}
          </div>
        </Sekce>
        {hudba ? (
          <>
            <SlotSouboru druh="obrazek" popisek={t("Kdo bude tančit")} hodnota={f.fotka} onChange={(fotka) => uprav({ fotka })} />
            <SlotSouboru druh="zvuk" popisek={t("Hudba")} hodnota={f.hudba} onChange={(h) => uprav({ hudba: h })} />
            <Sekce nazev={t("Rozlišení")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, "danceScene", "kvalita")} zvolena={d("kvalita", "RYCHLE")} popisky={KVALITY} onChange={(h) => upravDance({ kvalita: h })} />
            </Sekce>
            <Sekce nazev={t("Druh tance")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, "danceScene", "styl")} zvolena={d("styl", "LATINA")} popisky={STYLY} onChange={(h) => upravDance({ styl: h })} />
            </Sekce>
            <Sekce nazev={t("Rozsah pohybu")}>
              <VolbaVyctu hodnoty={vyctyAZvolena(popis.data, "danceScene", "rozsah")} zvolena={d("rozsah", "STREDNI")} popisky={ROZSAHY} onChange={(h) => upravDance({ rozsah: h })} />
            </Sekce>
            <Posuvnik
              popisek={t("Délka videa")}
              hodnota={Math.max(0, DELKY.indexOf(sekundy))}
              min={0}
              max={DELKY.length - 1}
              krok={1}
              onChange={(i) => upravDance({ sekundy: DELKY[Math.round(i)] })}
              format={(i) => `${DELKY[Math.round(i)]} s`}
            />
          </>
        ) : (
          <>
            <SlotSouboru druh="obrazek" popisek={t("Postava")} hodnota={f.animFotka} onChange={(animFotka) => uprav({ animFotka })} />
            <SlotSouboru druh="video" popisek={t("Video s pohybem")} hodnota={f.video} onChange={(video) => uprav({ video })} />
            {f.video?.meta ? <div className="text-xs text-low">{`${f.video.meta.sekund.toFixed(1)} s · ${f.video.meta.sirka} × ${f.video.meta.vyska}`}</div> : null}
            <PoleTextu popisek={t("Vzhled postavy")} hodnota={f.postava} onChange={(postava) => uprav({ postava })} radku={2} />
            <PoleTextu popisek={t("Prostředí")} hodnota={f.prostredi} onChange={(prostredi) => uprav({ prostredi })} radku={2} />
          </>
        )}
        <Pokrocile souhrn={f.seedNahodny ? t("seed náhodný") : `seed ${f.seed}`}>
          <VolbaSeedu nahodny={f.seedNahodny} seed={f.seed} onChange={(z) => uprav(z)} />
        </Pokrocile>
      </>
    ),
  });
}
