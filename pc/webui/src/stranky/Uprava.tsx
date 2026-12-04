import { useMemo, type ReactNode } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { Wand2 } from "lucide-react";
import { odesliBeh } from "../api/beh";
import { KLIC_UPRAVA } from "../api/odeslatKarty";
import { nactiLory } from "../api/server";
import { useFormular } from "../stav/formular";
import { Posuvnik, Prepinac, Varovani } from "../ui/prvky";
import { PoleZadani, Pokrocile, Sekce, type CastiFormulare } from "../ui/formular";
import { RadekFotek, useFotky } from "../ui/Fotky";
import { PrepinacVylepseni } from "../ui/VylepsitZadani";
import { DveLory, VyberPilulek, type VolbaLory } from "../ui/vyber";
import { loryProMotor, type MotorObrazku } from "../ui/lory";
import { lokal, t, tk, tn } from "../i18n";

type Motor = "QWEN21" | "KLEIN" | "FLUX3" | "H3IMAGE" | "SENSENOVA" | "MING";

interface Formular {
  zadani: string;
  fotky: string[];
  motor: Motor;
  qwen21Steps: number;
  qwen21Resolution: string;
  qwen21CacheDevice: string;
  qwen21CachePrecision: string;
  qwen21Transparent: boolean;
  qwen21Detailer: boolean;
  flux3Pup: boolean;
  qwen21Vylepsit: boolean;
  sensenovaTurbo: boolean;
  sensenovaVylepsit: boolean;
  sensenovaSamooprava: boolean;
  vylepsit: boolean;
  lory: Partial<Record<Motor, VolbaLory>>;
  megapixels: number;
  aspect: string;
  h3Velikost: string;
}

const VYCHOZI: Formular = {
  zadani: "",
  fotky: [],
  motor: "QWEN21",
  qwen21Steps: 25,
  qwen21Resolution: "STANDARD",
  qwen21CacheDevice: "AUTO",
  qwen21CachePrecision: "DEFAULT",
  qwen21Transparent: false,
  qwen21Detailer: false,
  flux3Pup: true,
  qwen21Vylepsit: true,
  sensenovaTurbo: false,
  sensenovaVylepsit: true,
  sensenovaSamooprava: true,
  vylepsit: true,
  lory: {},
  megapixels: 1,
  aspect: "SQUARE_1_1",
  h3Velikost: "MP4",
};

const MOTORY: { id: Motor; nazev: string; popis: string; predloh: number }[] = [
  {
    id: "QWEN21",
    nazev: "Qwen Image 2.1",
    popis: tk(
      "Nový 7B model pro přesné úpravy, text a věrnost lidí i výrobků. Umí až 10 obrázků a průhledné RGBA, ale potřebuje nejnovější ComfyUI. Výzkumná licence dovoluje bez zvláštního souhlasu jen nekomerční použití.",
    ),
    predloh: 9,
  },
  {
    id: "KLEIN",
    nazev: "FLUX.2 Klein 9B",
    popis: tk("Lépe rozumí složitějšímu zadání a na obě předlohy se dá v textu odkázat („Figure 1\", „Figure 2\"). Nemá páčku na věrnost a je pomalejší."),
    predloh: 1,
  },
  { id: "FLUX3", nazev: "FLUX 3 Klein", popis: tk("Nejnovější FLUX. Na předlohy se v zadání odkazuje <ref_image_0> a <ref_image_1>."), predloh: 1 },
  {
    id: "H3IMAGE",
    nazev: "MiniMax H3 Image",
    popis: tk("Velké rozlišení (4–16 Mpx), ostrý detail a nápisy. Na předlohy se v zadání odkazuje <Picture 1>, <Picture 2>… Podobu tváře drží hůř než Qwen Image 2.1."),
    predloh: 5,
  },
  { id: "SENSENOVA", nazev: "SenseNova U1.6", popis: tk("Ostrý drobný text a samooprava nápisů, výsledek ve 4 Mpx podle tvaru fotky. Až 3 předlohy navíc."), predloh: 3 },
  {
    id: "MING",
    nazev: "Ming-Image 0.2",
    popis: tk("Nejvýš hodnocený otevřený model, silný v designu a nápisech. Výsledek ve 4 Mpx podle tvaru fotky, až 7 předloh navíc. MIT licence."),
    predloh: 7,
  },
];
const ROZLISENI = [
  { id: "ORIGINAL", nazev: tk("Původní velikost") },
  { id: "STANDARD", nazev: tk("1024 px — doporučeno") },
  { id: "NATIVE_2K", nazev: tk("2048 px — maximum") },
];
const CACHE_KAM = [
  { id: "AUTO", nazev: tk("Automaticky") },
  { id: "GPU", nazev: tk("Grafická karta") },
  { id: "CPU", nazev: tk("Operační paměť") },
  { id: "OFF", nazev: tk("Vypnout cache") },
];
const CACHE_PRESNOST = [
  { id: "DEFAULT", nazev: tk("Plná přesnost") },
  { id: "INT8", nazev: tk("INT8 — poloviční cache") },
  { id: "INT4", nazev: tk("INT4 — čtvrtinová cache") },
];
const POMERY_UPRAVY = ["SQUARE_1_1", "PORTRAIT_9_16", "LANDSCAPE_16_9", "PORTRAIT_3_4", "LANDSCAPE_4_3"];
const H3_VELIKOSTI = ["MP4", "MP9", "MP16"];
const MAZANI = /odeber|smaž|smaz|vymaž|vymaz|remove|delete|erase/;

const stitekPomeru = (a: string) => (/_(\d+)_(\d+)$/.exec(a) ?? ["", "1", "1"]).slice(1, 3).join(":");

function rady(f: Formular, motor: Motor): string[] {
  const predlohy = f.fotky.length > 1;
  if (motor === "QWEN21") {
    return [
      predlohy && !/<image\d+>/.test(f.zadani) ? t("U více předloh napiš do zadání <image1>, <image2>… Model pak přesně ví, z které má co převzít.") : null,
      f.qwen21Resolution === "NATIVE_2K" ? t("Kódování referencí ve 2K bere výrazně víc paměti. Když dojde VRAM nebo RAM, vrať 1024 px a cache dej na INT8.") : null,
    ].filter((x): x is string => !!x);
  }
  if (motor === "H3IMAGE") {
    return predlohy && !/<Picture \d+>/.test(f.zadani) ? [t("U více předloh napiš do zadání <Picture 1>, <Picture 2>… Model pak přesně ví, z které má co převzít.")] : [];
  }
  const text = f.zadani.toLowerCase();
  return [
    MAZANI.test(text)
      ? t("Mazání věcí z obrázku tenhle model spolehlivě neumí — je to jeho ") + t("nejslabší úloha. Zkus místo mazání popsat, co má být na tom místě místo toho.")
      : null,
    predlohy ? t("Obě předlohy jdou do modelu naráz: první je scéna, druhá vkládaná osoba. ") + t("U dvou lidí drž rozlišení kolem 1 MP, výš se podoba rozpadá.") : null,
    f.megapixels > 1.2 ? t("Nad zhruba 1 MP se u tohohle modelu začíná obsah zdvojovat. ") + t("Radši uprav v menším a zvětši potom v kartě All in One.") : null,
  ].filter((x): x is string => !!x);
}

export function FormularUprava({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [f, uprav] = useFormular<Formular>(KLIC_UPRAVA, VYCHOZI);
  const seznamLor = useQuery({ queryKey: ["lory"], queryFn: nactiLory, staleTime: 30_000, retry: false });
  const motor = MOTORY.find((m) => m.id === f.motor) ?? MOTORY[0];
  const max = 1 + motor.predloh;
  const fotky = useFotky(max, (zmena) => uprav((s) => ({ fotky: zmena(s.fotky) })));
  const pouzite = f.fotky.slice(0, max);
  const sLorou = motor.id !== "SENSENOVA" && motor.id !== "MING";
  const nabidkaLor = useMemo(() => loryProMotor(motor.id as MotorObrazku, seznamLor.data ?? []), [motor.id, seznamLor.data]);
  const lora = f.lory[motor.id];
  const poleVylepseni = motor.id === "QWEN21" ? "qwen21Vylepsit" : motor.id === "FLUX3" ? "flux3Pup" : motor.id === "SENSENOVA" ? "sensenovaVylepsit" : "vylepsit";
  const sVylepsenim = motor.id !== "MING";
  const mp = f.megapixels.toLocaleString(lokal(), { minimumFractionDigits: 1, maximumFractionDigits: 1 });

  const odeslani = useMutation({
    mutationFn: () => {
      const zadani = f.zadani.trim();
      const [zdroj, ...predlohy] = pouzite;
      const popis = {
        cesta: "/uprava",
        stitek: tk("Úprava"),
        zadani,
        modelTitle: motor.nazev,
        pomer: tn(pouzite.length, "{n} fotka", "{n} fotky", "{n} fotek"),
      };
      if (motor.id === "H3IMAGE") {
        return odesliBeh(
          {
            karta: "EDIT",
            zadani: {
              h3ImageScene: {
                fotky: pouzite.map((file) => ({ file })),
                prompt: zadani,
                velikost: f.h3Velikost,
                loras: lora?.name ? [lora] : [],
                vylepsit: f.vylepsit,
                rezim: "OBRAZEK",
              },
            },
            vstupy: { obrazky: pouzite },
          },
          popis,
          KLIC_UPRAVA,
          { ...f },
        );
      }
      const vice = motor.id === "QWEN21" || motor.id === "SENSENOVA" || motor.id === "MING";
      return odesliBeh(
        {
          karta: "EDIT",
          zadani: {
            editScene: {
              motor: motor.id,
              source: zdroj,
              person: predlohy[0] ?? null,
              moreReferences: vice ? predlohy.slice(1).map((file) => ({ file })) : [],
              prompt: zadani,
              qwen21Steps: f.qwen21Steps,
              qwen21Resolution: f.qwen21Resolution,
              qwen21CacheDevice: f.qwen21CacheDevice,
              qwen21CachePrecision: f.qwen21CachePrecision,
              qwen21Transparent: f.qwen21Transparent,
              qwen21Detailer: f.qwen21Detailer,
              flux3Pup: f.flux3Pup,
              qwen21Vylepsit: f.qwen21Vylepsit,
              sensenovaTurbo: f.sensenovaTurbo,
              sensenovaVylepsit: f.sensenovaVylepsit,
              sensenovaSamooprava: f.sensenovaSamooprava,
              vylepsit: f.vylepsit,
              modelLoras: sLorou && lora?.name ? { [motor.id]: lora } : {},
              megapixels: f.megapixels,
              aspect: f.aspect,
              h3Velikost: f.h3Velikost,
            },
          },
          vstupy: { obrazky: pouzite },
        },
        popis,
        KLIC_UPRAVA,
        { ...f },
      );
    },
  });

  const duvod = !pouzite.length ? t("Vyber fotku, kterou chceš upravit.") : !f.zadani.trim() ? t("Napiš, co se má na fotce změnit.") : null;
  const odesli = () => {
    if (!duvod && !odeslani.isPending) odeslani.mutate();
  };

  const popisekFotky = (i: number) =>
    i === 0
      ? motor.id === "QWEN21"
        ? t("Obrázek 1 — upravovaný")
        : motor.id === "H3IMAGE"
          ? "<Picture 1>"
          : t("Upravovaná fotka")
      : motor.predloh === 1
        ? t("Osoba navíc (nepovinné)")
        : motor.id === "H3IMAGE"
          ? `<Picture ${i + 1}>`
          : t("Obrázek {n}", { n: i + 1 });

  const placeholder =
    motor.id === "QWEN21" && pouzite.length > 1
      ? t("Ponech člověka z <image1> a obleč mu bundu z <image2>")
      : motor.id === "H3IMAGE"
        ? t("Vyměň auto na <Picture 1> za růžový zmrzlinový vůz")
        : t("Dej jí červenou bundu a přesaď je na zasněženou horskou cestu");

  const napovedaPredloh =
    motor.id === "H3IMAGE"
      ? t("Až 5 předloh navíc; v zadání je označ <Picture 2> až <Picture 6>")
      : motor.id === "SENSENOVA"
        ? t("Až 3 předlohy navíc (osoba, oblečení, předmět); v zadání je popiš slovy")
        : motor.id === "MING"
          ? t("Až 7 předloh navíc; v zadání je popiš slovy")
          : motor.id === "QWEN21"
            ? t("Až 9 referencí navíc; v zadání je označ <image2> až <image10>")
            : t("Z ní se bere podoba i scéna");

  return ramec({
    souhrn: [motor.nazev, sLorou && lora?.name ? "LoRA" : null].filter(Boolean).join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.zadani}
        onChange={(v) => uprav({ zadani: v })}
        onOdeslat={odesli}
        placeholder={placeholder}
        prilohy={
          <RadekFotek
            fotky={pouzite}
            api={fotky}
            popisek={popisekFotky}
            textPrvni={t("Fotka k úpravě")}
            textDalsi={(pocet, celkem) => t("Předloha ({pocet}/{max})", { pocet, max: celkem })}
            napoveda={napovedaPredloh}
          />
        }
        popisek={t("Upravit obrázek")}
        ikona={<Wand2 size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : fotky.chyba}
        odesila={odeslani.isPending}
        pod={
          <>
            {sVylepsenim ? (
              <PrepinacVylepseni
                zapnuto={f[poleVylepseni]}
                onChange={(v) => uprav({ [poleVylepseni]: v } as Partial<Formular>)}
                text={f.zadani}
                nastav={(zadani) => uprav({ zadani })}
              />
            ) : null}
            {rady(f, motor.id).map((r) => (
              <Varovani key={r} text={r} />
            ))}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Čím upravit")}>
          <p className="text-xs text-low">{t("Vyberte model podle požadované úpravy")}</p>
          <VyberPilulek moznosti={MOTORY.map((m) => ({ id: m.id, nazev: m.nazev, title: t(m.popis) }))} zvolena={motor.id} onChange={(m) => uprav({ motor: m })} />
          <p className="text-xs text-low">{t(motor.popis)}</p>
        </Sekce>

        {sLorou ? (
          <Sekce nazev={t("LoRA")}>
            <DveLory
              model={motor.nazev}
              nabidka={nabidkaLor}
              lory={lora?.name ? [lora] : []}
              onChange={(l) => uprav((s) => ({ lory: { ...s.lory, [motor.id]: l[0] } }))}
            />
          </Sekce>
        ) : null}

        {motor.id === "SENSENOVA" ? (
          <Sekce nazev={t("Rozlišení")} vpravo={<span className="text-sm font-semibold text-akcent">{t("podle fotky · 4 Mpx")}</span>}>
            <Prepinac zapnuto={f.sensenovaTurbo} onChange={(sensenovaTurbo) => uprav({ sensenovaTurbo })} popisek={t("Turbo")} />
            <p className="text-xs text-low">{t("8 kroků místo 50 — asi dvakrát rychlejší, méně detailu.")}</p>
            <Prepinac zapnuto={f.sensenovaSamooprava} onChange={(sensenovaSamooprava) => uprav({ sensenovaSamooprava })} popisek={t("Samooprava textu v obrázku")} />
            <p className="text-xs text-low">{t("Model si obrázek po vygenerování přečte a chybné nápisy opraví. Delší běh.")}</p>
          </Sekce>
        ) : null}

        {motor.id === "QWEN21" ? (
          <>
            <Sekce nazev="Qwen Image 2.1">
              <p className="text-xs text-low">{t("Nativní 2K, více předloh a průhledné RGBA")}</p>
              <Prepinac zapnuto={f.qwen21Detailer} onChange={(qwen21Detailer) => uprav({ qwen21Detailer })} popisek={t("LoRA Detailer")} />
              <Posuvnik popisek={t("Počet kroků")} hodnota={f.qwen21Steps} min={10} max={50} krok={1} onChange={(qwen21Steps) => uprav({ qwen21Steps })} />
              <p className="text-xs text-low">{t("Oficiální workflow začíná na 25. Pro maximum detailu použij 40–50.")}</p>
              <span className="text-sm text-mid">{t("Velikost referencí")}</span>
              <VyberPilulek moznosti={ROZLISENI.map((r) => ({ id: r.id, nazev: t(r.nazev) }))} zvolena={f.qwen21Resolution} onChange={(qwen21Resolution) => uprav({ qwen21Resolution })} />
              <Prepinac zapnuto={f.qwen21Transparent} onChange={(qwen21Transparent) => uprav({ qwen21Transparent })} popisek={t("Průhledné pozadí (RGBA)")} />
              <p className="text-xs text-low">{t("Přidá do zadání výslovný pokyn k alfa kanálu. Výsledek zůstane PNG.")}</p>
            </Sekce>
          </>
        ) : null}

        {motor.id === "H3IMAGE" ? (
          <Sekce nazev={t("Rozlišení")} vpravo={<span className="text-sm font-semibold text-akcent">{t("podle fotky · {velikost}", { velikost: `${f.h3Velikost.slice(2)} Mpx` })}</span>}>
            <span className="text-sm text-mid">{t("Velikost")}</span>
            <VyberPilulek moznosti={H3_VELIKOSTI.map((v) => ({ id: v, nazev: `${v.slice(2)} Mpx` }))} zvolena={f.h3Velikost} onChange={(h3Velikost) => uprav({ h3Velikost })} />
          </Sekce>
        ) : null}

        {motor.id === "QWEN21" || motor.id === "KLEIN" || motor.id === "FLUX3" ? (
          <Pokrocile
            souhrn={
              motor.id === "QWEN21"
                ? t("cache {kam} · {presnost}", {
                    kam: t(CACHE_KAM.find((c) => c.id === f.qwen21CacheDevice)?.nazev ?? CACHE_KAM[0].nazev),
                    presnost: t(CACHE_PRESNOST.find((c) => c.id === f.qwen21CachePrecision)?.nazev ?? CACHE_PRESNOST[0].nazev),
                  })
                : motor.id === "FLUX3"
                  ? t("rozměry podle předlohy")
                  : `${stitekPomeru(f.aspect)} · ${mp} MP`
            }
          >
            {motor.id !== "QWEN21" ? (
              <Sekce nazev={t("Rozlišení")}>
                <p className="text-xs text-low">{t("Kolem 1 MP je u tohohle modelu nejjistější")}</p>
                {motor.id !== "FLUX3" ? (
                  <>
                    <span className="text-sm text-mid">{t("Poměr stran")}</span>
                    <VyberPilulek moznosti={POMERY_UPRAVY.map((a) => ({ id: a, nazev: stitekPomeru(a) }))} zvolena={f.aspect} onChange={(aspect) => uprav({ aspect })} />
                  </>
                ) : null}
                <Posuvnik popisek={t("Velikost")} hodnota={f.megapixels} min={0.4} max={2} krok={0.1} format={() => `${mp} MP`} onChange={(megapixels) => uprav({ megapixels })} />
                <p className="text-xs text-low">{t("Nad 1 MP se u dvou lidí začíná rozpadat podoba.")}</p>
              </Sekce>
            ) : (
              <Sekce nazev={t("KV cache")}>
                <p className="text-xs text-low">{t("Qwen si reference spočítá jednou a používá je ve všech krocích")}</p>
                <span className="text-sm text-mid">{t("Kam uložit cache")}</span>
                <VyberPilulek moznosti={CACHE_KAM.map((c) => ({ id: c.id, nazev: t(c.nazev) }))} zvolena={f.qwen21CacheDevice} onChange={(qwen21CacheDevice) => uprav({ qwen21CacheDevice })} />
                <span className="text-sm text-mid">{t("Přesnost cache")}</span>
                <VyberPilulek
                  moznosti={CACHE_PRESNOST.map((c) => ({ id: c.id, nazev: t(c.nazev) }))}
                  zvolena={f.qwen21CachePrecision}
                  onChange={(qwen21CachePrecision) => uprav({ qwen21CachePrecision })}
                />
              </Sekce>
            )}
          </Pokrocile>
        ) : null}
      </>
    ),
  });
}
