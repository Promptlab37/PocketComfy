import { type ReactNode } from "react";
import { Clapperboard, Plus, Trash2, X } from "lucide-react";
import { Chyba, Pilulka, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import {
  KrokBehu, NastaveniVidea, SlotSouboru, VolbaVyctu, ZAKLAD, nazevPomeru, param, paramsBehu, poleSceny, useKartaBehu, type Siroky, type Ovlada,
  type Soubor, type ZakladFormulare,
} from "../ui/beh";
import { TlacitkoVylepseni, pomerProVylepseni } from "../ui/VylepsitZadani";
import { RadekRepliky, VyberHlasu, nahravkaPlati, useNamlouvani, type Nahravka } from "../ui/repliky";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.allinone";
const S = "aioScene";
const MAX_REFS = 6;
const MAX_KEYS = 6;
const VKARTE = ["TEXT", "IMAGE", "REFERENCE", "KEYFRAMES", "EXTEND", "CHARSHEET"];

interface Klic {
  soubor: Soubor | null;
  pozice: number;
}

interface ReplikaAio {
  key: number;
  ref: number;
  text: string;
  podani: string;
  nahravka: Nahravka | null;
}

interface Formular extends ZakladFormulare {
  scena: Record<string, unknown>;
  prompt: string;
  prvni: Soubor | null;
  posledni: Soubor | null;
  refs: Soubor[];
  role: Record<number, string>;
  refVideo: Soubor | null;
  zdroj: Soubor | null;
  klice: Klic[];
  hlasyRef: Record<number, { id: string; nazev: string }>;
  repliky: ReplikaAio[];
}

const VYCHOZI: Formular = {
  ...ZAKLAD, scena: {}, prompt: "", prvni: null, posledni: null, refs: [], role: {}, refVideo: null, zdroj: null, klice: [{ soubor: null, pozice: 1 }],
  hlasyRef: {}, repliky: [],
};
const MAX_REPLIK = 12;

const REZIMY: Record<string, string> = {
  TEXT: tk("Z textu"),
  IMAGE: tk("Z obrázku"),
  REFERENCE: tk("Reference"),
  KEYFRAMES: tk("Klíčové snímky"),
  EXTEND: tk("Prodloužit"),
  CHARSHEET: tk("List postavy"),
};
const ROLE: Record<string, string> = { POSTAVA: tk("Postava"), TVAR: tk("Jen tvář"), REKVIZITA: tk("Rekvizita"), PROSTREDI: tk("Prostředí") };

function snimku(sekundy: number): number {
  const n = Math.max(5, Math.round(sekundy * 24));
  return n + ((((5 - (n % 17)) % 17) + 17) % 17);
}

function precislujObrazky(text: string, odebrana: number): string {
  return text.replace(/(\s?)<Picture\s*(\d+)>/g, (cela, mezera: string, cislo: string) => {
    const n = Number(cislo);
    if (n === odebrana + 1) return "";
    return n > odebrana + 1 ? `${mezera}<Picture ${n - 1}>` : cela;
  });
}

function ovlada(rezim: string): Ovlada {
  if (rezim === "CHARSHEET") return { profil: true, pomer: true };
  return { profil: true, pomer: true, rozliseni: true, kroky: true, lora: true, shift: true, teaCache: true, shiftZvuku: true, detaily: true, vernost: rezim === "REFERENCE" };
}

function mimoProfily(rezim: string): string[] {
  return [...(rezim === "REFERENCE" || rezim === "CHARSHEET" ? ["FAST"] : []), ...(rezim === "REFERENCE" ? [] : ["SINGULARITY"])];
}

const slot = (s: Soubor | null, key: number, position = 1) => ({ key, image: s?.jmeno ?? null, thumb: null, position });

export function FormularAllInOne({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { popis, f, uprav, upravParams, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const s = <T,>(jmeno: string, nahradni: T): Siroky<T> => poleSceny<T>(popis.data, S, f.scena, jmeno, nahradni);
  const upravScenu = (z: Record<string, unknown>) => uprav((st) => ({ scena: { ...st.scena, ...z } }));
  const rezim = s("mode", "TEXT");
  const sekundy = s("seconds", 5);
  const prodlouzit = rezim === "EXTEND";
  const list = rezim === "CHARSHEET";
  const dialog = s("dialogHiggs", false);
  const frames = snimku(sekundy);
  const pomer = param(popis.data, f, "aspect", "LANDSCAPE_16_9");
  const titul = t(karta("ALLINONE").title);
  const profil = param(popis.data, f, "profile", "TURBO");
  const profilyMimo = mimoProfily(rezim);
  const klice =f.klice.length ? f.klice : [{ soubor: null, pozice: 1 }];
  const nam = useNamlouvani();
  const hlasyRef = f.hlasyRef ?? {};
  const repliky = (f.repliky ?? []).filter((x) => x.ref < f.refs.length);
  const psane = repliky.filter((x) => x.text.trim());
  const upravRepliku = (k: number, z: Partial<ReplikaAio>) => uprav((st) => ({ repliky: (st.repliky ?? []).map((x) => (x.key === k ? { ...x, ...z } : x)) }));
  const namluv = async (x: ReplikaAio) => {
    const hlas = hlasyRef[x.ref]?.id;
    if (!hlas) return;
    const n = await nam.namluv(String(x.key), { text: x.text, model: "higgs", hlas, podani: x.podani, pokus: x.nahravka ? x.nahravka.pokus + 1 : 0 });
    if (n) upravRepliku(x.key, { nahravka: n });
  };
  const problemDialogu = !psane.length
    ? t("Napiš aspoň jednu repliku, nebo přepni zvuk na MiniMax.")
    : psane.some((x) => !hlasyRef[x.ref]?.id)
      ? t("Vyber hlas pro referenci {n}.", { n: (psane.find((x) => !hlasyRef[x.ref]?.id)?.ref ?? 0) + 1 })
      : nam.bezi
        ? t("Počkej, až se replika namluví.")
        : null;

  const duvod =
    !list && !f.prompt.trim()
      ? prodlouzit
        ? t("Napiš, co se má dít v prodloužení.")
        : t("Napiš, co se má ve videu dít.")
      : rezim === "IMAGE" && !f.prvni && !(s("useLastFrame", false) && f.posledni)
        ? t("Vyber snímek, ze kterého se má vyjít.")
        : rezim === "IMAGE" && s("useLastFrame", false) && !f.posledni
          ? t("Vyber poslední snímek, nebo ho vypni.")
          : rezim === "REFERENCE" && !f.refs.length && !f.refVideo
            ? t("Přidej aspoň jednu referenci – obrázek nebo video.")
            : rezim === "REFERENCE" && dialog && !f.refs.length
              ? t("Dialog potřebuje aspoň jednu referenci s obrázkem.")
              : rezim === "REFERENCE" && dialog && problemDialogu
              ? problemDialogu
              : profilyMimo.includes(profil)
              ? t("Zvolená rychlost v tomto režimu nejde. Vyber jinou v nastavení.")
              : rezim === "KEYFRAMES" && !klice.some((k) => k.soubor)
                ? t("Přidej aspoň jeden klíčový snímek.")
                : rezim === "KEYFRAMES" && klice.some((k) => k.soubor && k.pozice > frames)
                  ? t("Klíčový snímek je za koncem videa – zkrať pozici, nebo prodluž video.")
                  : prodlouzit && !f.zdroj
                    ? t("Vyber video, které se má prodloužit.")
                    : list && !f.refs.length
                      ? t("Přidej aspoň jednu fotku postavy, ze které má list vzniknout.")
                      : !popis.data
                        ? popis.isError
                          ? (popis.error as Error).message
                          : t("Načítá se nabídka…")
                        : null;

  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    const refs = f.refs.map((r, i) => slot(r, i + 1));
    const roleRef: Record<string, string> = {};
    f.refs.forEach((_, i) => {
      const r = f.role[i];
      if (r && r !== "POSTAVA") roleRef[String(i + 1)] = r;
    });
    const keys = klice.map((k, i) => slot(k.soubor, i + 1, k.pozice));
    const obrazky =
      rezim === "IMAGE"
        ? [f.prvni?.jmeno, s("useLastFrame", false) ? f.posledni?.jmeno : undefined].filter((x): x is string => !!x)
        : rezim === "REFERENCE" || list
          ? f.refs.map((r) => r.jmeno)
          : rezim === "KEYFRAMES"
            ? klice.flatMap((k) => (k.soubor ? [k.soubor.jmeno] : []))
            : [];
    const video = rezim === "REFERENCE" ? (f.refVideo?.jmeno ?? null) : prodlouzit ? (f.zdroj?.jmeno ?? null) : null;
    odeslani.mutate({
      telo: {
        karta: "ALLINONE",
        zadani: {
          params: paramsBehu(f, { prompt: f.prompt.trim() }),
          [S]: {
            ...f.scena,
            prompt: f.prompt.trim(),
            first: slot(f.prvni, 1),
            last: slot(f.posledni, 2),
            refs: refs.length ? refs : [slot(null, 1)],
            roleRef,
            refVideo: f.refVideo?.jmeno ?? null,
            keys,
            sourceVideo: f.zdroj?.jmeno ?? null,
            ...(rezim === "REFERENCE" && dialog ? dialogScena() : {}),
          },
        },
        vstupy: { obrazky, video },
      },
      info: { zadani: f.prompt.trim(), nazev: `${titul} · ${t(REZIMY[rezim] ?? rezim)}`, pomer: nazevPomeru(pomer), sekundy: list ? undefined : sekundy, cesta: karta("ALLINONE").cesta },
    });
  };

  function dialogScena(): Record<string, unknown> {
    const hlasy: Record<string, unknown> = {};
    f.refs.forEach((_, i) => {
      const h = hlasyRef[i];
      if (h?.id) hlasy[String(i + 1)] = { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: h.id, voiceName: h.nazev || h.id };
    });
    return {
      hlasyRef: hlasy,
      repliky: repliky.map((x) => {
        const n = x.nahravka && nahravkaPlati(x.nahravka, x.text, hlasyRef[x.ref]?.id ?? "", x.podani, "higgs") ? x.nahravka : null;
        return {
          key: x.key,
          speakerKey: x.ref + 1,
          text: x.text.trim(),
          podani: x.podani.trim(),
          audio: n?.jmeno ?? null,
          spokenText: n?.text.trim() ?? "",
          spokenVoice: n ? `lib:${n.hlas}` : "",
          spokenPodani: n?.podani.trim() ?? "",
          audioSeconds: n?.sekundy ?? 0,
          pokus: x.nahravka?.pokus ?? 0,
        };
      }),
    };
  }

  const placeholder = prodlouzit ? t("Co se má dít dál") : list ? t("Popis postavy (nepovinné)") : t("Popis scény");

  return ramec({
    souhrn: [titul, t(REZIMY[rezim] ?? rezim), nazevPomeru(pomer), list ? null : `${sekundy} s`].filter(Boolean).join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.prompt}
        onChange={(v) => uprav({ prompt: v })}
        onOdeslat={odesli}
        placeholder={placeholder}
        popisek={t("Vygenerovat video")}
        ikona={<Clapperboard size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        volitelne={list}
        prilohy={
          rezim === "REFERENCE" && f.refs.length ? (
            <div className="flex flex-wrap gap-1.5">
              {f.refs.map((_, i) => (
                <button
                  key={i}
                  type="button"
                  onClick={() => uprav((st) => ({ prompt: `${st.prompt}${st.prompt && !st.prompt.endsWith(" ") ? " " : ""}<Picture ${i + 1}>` }))}
                  className="rounded-full border border-obrys px-2.5 py-1 font-kod text-xs text-mid hover:border-primarni/60 hover:text-hi"
                >
                  {`<Picture ${i + 1}>`}
                </button>
              ))}
            </div>
          ) : null
        }
        pod={
          <>
            <KrokBehu krok={krok} />
            {!list ? (
              <TlacitkoVylepseni
                text={f.prompt}
                nastav={(v) => uprav({ prompt: v })}
                telo={
                  prodlouzit
                    ?
                      { druh: "prodlouzeni", sekundy, video: f.zdroj?.jmeno }
                    : rezim === "REFERENCE" && f.refs.length
                      ? { druh: "reference", fotky: f.refs.map((r) => r.jmeno), sekundy, pomer: pomerProVylepseni(pomer) }
                      : {
                          druh: "h3",
                          sekundy,
                          pomer: pomerProVylepseni(pomer),
                          prvniSnimek: rezim === "IMAGE" ? f.prvni?.jmeno : undefined,
                          posledniSnimek: rezim === "IMAGE" && s("useLastFrame", false) ? f.posledni?.jmeno : undefined,
                        }
                }
              />
            ) : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        {popis.isError ? <Chyba text={(popis.error as Error).message} /> : null}
        <Sekce nazev={t("Co udělat")}>
          <VolbaVyctu hodnoty={VKARTE} zvolena={rezim} popisky={REZIMY} onChange={(h) => {
              upravScenu({ mode: h });
              if (mimoProfily(h).includes(profil)) upravParams({ profile: "TURBO" });
            }}
          />
        </Sekce>

        {rezim === "IMAGE" ? (
          <Sekce nazev={t("Snímky videa")}>
            <SlotSouboru druh="obrazek" popisek={t("První snímek")} hodnota={f.prvni} onChange={(prvni) => uprav({ prvni })} />
            <SlotSouboru
              druh="obrazek"
              popisek={t("Poslední snímek")}
              hodnota={f.posledni}
              ztlumeny={!s("useLastFrame", false)}
              onChange={(posledni) => {
                uprav({ posledni });
                if (posledni) upravScenu({ useLastFrame: true });
              }}
            />
            <Prepinac zapnuto={s("useLastFrame", false)} onChange={(v) => upravScenu({ useLastFrame: v })} popisek={t("Zadat i poslední snímek")} />
          </Sekce>
        ) : null}

        {rezim === "REFERENCE" || list ? (
          <Sekce nazev={list ? t("Fotky postavy") : t("Reference")}>
            {f.refs.map((r, i) => (
              <div key={`${r.jmeno}-${i}`} className="grid gap-1.5">
                <SlotSouboru
                  druh="obrazek"
                  popisek={t("Reference {cislo}", { cislo: i + 1 })}
                  hodnota={r}
                  onChange={(n) =>
                    uprav((st) => {
                      if (n) return { refs: st.refs.map((x, j) => (j === i ? n : x)) };
                      const role: Record<number, string> = {};
                      st.refs.forEach((_, j) => {
                        if (j < i && st.role[j]) role[j] = st.role[j];
                        if (j > i && st.role[j]) role[j - 1] = st.role[j];
                      });
                      const hlasy: Record<number, { id: string; nazev: string }> = {};
                      Object.entries(st.hlasyRef ?? {}).forEach(([k, v]) => {
                        const j = Number(k);
                        if (j < i) hlasy[j] = v;
                        if (j > i) hlasy[j - 1] = v;
                      });
                      const rep = (st.repliky ?? []).filter((x) => x.ref !== i).map((x) => (x.ref > i ? { ...x, ref: x.ref - 1 } : x));
                      const prompt = precislujObrazky(st.prompt, i);
                      return { refs: st.refs.filter((_, j) => j !== i), role, hlasyRef: hlasy, repliky: rep, prompt };
                    })
                  }
                />
                {!list ? (
                  <VolbaVyctu hodnoty={Object.keys(ROLE)} zvolena={f.role[i] ?? "POSTAVA"} popisky={ROLE} onChange={(h) => uprav((st) => ({ role: { ...st.role, [i]: h } }))} />
                ) : null}
              </div>
            ))}
            {f.refs.length < MAX_REFS ? (
              <SlotSouboru druh="obrazek" popisek={t("Přidat referenci")} hodnota={null} onChange={(n) => n && uprav((st) => ({ refs: [...st.refs, n] }))} />
            ) : null}
          </Sekce>
        ) : null}

        {rezim === "REFERENCE" ? (
          <>
            {!f.refVideo && f.refs.length ? (
              <Prepinac zapnuto={s("zacitFotkou", false)} onChange={(v) => upravScenu({ zacitFotkou: v })} popisek={t("Začít první fotkou")} />
            ) : null}
            <SlotSouboru druh="video" popisek={t("Referenční video")} hodnota={f.refVideo} onChange={(refVideo) => uprav({ refVideo })} />
            {f.refVideo ? <Prepinac zapnuto={s("refVideoAudio", false)} onChange={(v) => upravScenu({ refVideoAudio: v })} popisek={t("Použít i zvuk z videa")} /> : null}
            <Sekce nazev={t("Zvuk")}>
              <VolbaVyctu
                hodnoty={["ne", "ano"]}
                zvolena={dialog ? "ano" : "ne"}
                popisky={{ ne: tk("Zvuk vytvoří video"), ano: tk("Namluvit repliky hlasy z knihovny") }}
                onChange={(h) => upravScenu({ dialogHiggs: h === "ano" })}
              />
              {dialog && !f.refs.length ? <div className="text-xs text-low">{t("Dialog potřebuje aspoň jednu referenci s obrázkem.")}</div> : null}
              {dialog && f.refs.length ? (
                <div className="grid gap-2">
                  {f.refs.map((_, i) => (
                    <VyberHlasu
                      key={i}
                      popisek={t("Hlas reference {cislo}", { cislo: i + 1 })}
                      hlas={hlasyRef[i]?.id ?? ""}
                      onChange={(id, nazev) => uprav((st) => ({ hlasyRef: { ...st.hlasyRef, [i]: { id, nazev } } }))}
                    />
                  ))}
                  {repliky.map((x) => (
                    <div key={x.key} className="grid gap-1.5">
                      <div className="flex flex-wrap items-center gap-1.5">
                        {f.refs.map((_, i) => (
                          <Pilulka key={i} aktivni={x.ref === i} onClick={() => upravRepliku(x.key, { ref: i })}>
                            {t("Reference {cislo}", { cislo: i + 1 })}
                          </Pilulka>
                        ))}
                        <button
                          type="button"
                          className="ml-auto text-low hover:text-varovani"
                          onClick={() => uprav((st) => ({ repliky: (st.repliky ?? []).filter((y) => y.key !== x.key) }))}
                          aria-label={t("Smazat repliku")}
                        >
                          <Trash2 size={16} />
                        </button>
                      </div>
                      <RadekRepliky
                        kdo={t("Reference {cislo}", { cislo: x.ref + 1 })}
                        text={x.text}
                        onText={(v) => upravRepliku(x.key, { text: v })}
                        podani={x.podani}
                        onPodani={(v) => upravRepliku(x.key, { podani: v })}
                        model="higgs"
                        onModel={() => undefined}
                        bezModelu
                        nahravka={x.nahravka}
                        platna={nahravkaPlati(x.nahravka, x.text, hlasyRef[x.ref]?.id ?? "", x.podani, "higgs")}
                        onNamluvit={() => void namluv(x)}
                        pracuje={nam.klic === String(x.key)}
                        poznamka={nam.poznamka}
                        zablokovano={nam.bezi}
                        duvod={hlasyRef[x.ref]?.id ? null : t("Vyber hlas pro tuto referenci.")}
                      />
                    </div>
                  ))}
                  <Chyba text={nam.chyba} />
                  {repliky.length < MAX_REPLIK ? (
                    <button
                      type="button"
                      onClick={() =>
                        uprav((st) => {
                          const rep = st.repliky ?? [];
                          const key = Math.max(0, ...rep.map((y) => y.key)) + 1;
                          return { repliky: [...rep, { key, ref: rep.length % Math.max(1, st.refs.length), text: "", podani: "", nahravka: null }] };
                        })
                      }
                      className="inline-flex items-center gap-1 justify-self-start text-xs font-semibold text-akcent hover:text-hi"
                    >
                      <Plus size={14} /> {t("Přidat repliku")}
                    </button>
                  ) : null}
                  <div className="text-xs text-low">{t("Co nenamluvíš, namluví se samo při generování. Délka videa se řídí replikami.")}</div>
                </div>
              ) : null}
            </Sekce>
          </>
        ) : null}

        {rezim === "KEYFRAMES" ? (
          <Sekce nazev={t("Klíčové snímky")}>
            {klice.map((k, i) => (
              <div key={i} className="grid gap-1.5 rounded-xl border border-obrys p-2.5">
                <div className="flex items-start gap-2">
                  <div className="min-w-0 flex-1">
                    <SlotSouboru
                      druh="obrazek"
                      popisek={t("Snímek {cislo}", { cislo: i + 1 })}
                      hodnota={k.soubor}
                      onChange={(n) => uprav((st) => ({ klice: (st.klice.length ? st.klice : klice).map((x, j) => (j === i ? { ...x, soubor: n } : x)) }))}
                    />
                  </div>
                  {klice.length > 1 ? (
                    <button type="button" title={t("Odebrat")} aria-label={t("Odebrat")} onClick={() => uprav((st) => ({ klice: st.klice.filter((_, j) => j !== i) }))} className="p-1 text-low hover:text-varovani">
                      <X size={16} />
                    </button>
                  ) : null}
                </div>
                <Posuvnik
                  popisek={t("Kde ve videu")}
                  hodnota={Math.min(k.pozice, frames)}
                  min={1}
                  max={frames}
                  krok={1}
                  onChange={(v) => uprav((st) => ({ klice: (st.klice.length ? st.klice : klice).map((x, j) => (j === i ? { ...x, pozice: v } : x)) }))}
                  format={(v) => t("snímek {n} · {s} s", { n: v, s: (v / 24).toFixed(1) })}
                />
              </div>
            ))}
            {klice.length < MAX_KEYS ? (
              <button
                type="button"
                onClick={() => uprav((st) => {
                  const k = st.klice.length ? st.klice : klice;
                  return { klice: [...k, { soubor: null, pozice: Math.min(frames, (k.at(-1)?.pozice ?? 1) + Math.floor(frames / 2)) }] };
                })}
                className="inline-flex items-center gap-1 justify-self-start text-xs font-semibold text-akcent hover:text-hi"
              >
                <Plus size={14} /> {t("Přidat klíčový snímek")}
              </button>
            ) : null}
          </Sekce>
        ) : null}

        {prodlouzit ? <SlotSouboru druh="video" popisek={t("Video, které se má prodloužit")} hodnota={f.zdroj} onChange={(zdroj) => uprav({ zdroj })} /> : null}

        {list ? (
          <>
            <Sekce nazev={t("Počet pohledů")}>
              <VolbaVyctu hodnoty={["6", "4"]} zvolena={String(s("sheetPanels", 6))} popisky={{ "6": tk("6 – plná otočka"), "4": tk("4 – rychlejší") }} onChange={(h) => upravScenu({ sheetPanels: Number(h) })} />
            </Sekce>
            <Prepinac zapnuto={s("sheetPhotoreal", false)} onChange={(v) => upravScenu({ sheetPhotoreal: v })} popisek={t("Fotorealistický styl")} />
          </>
        ) : null}

        {!list ? (
          <>
            <Posuvnik
              popisek={prodlouzit ? t("O kolik prodloužit") : t("Délka videa")}
              hodnota={sekundy}
              min={2}
              max={prodlouzit ? 28 : 15}
              krok={1}
              onChange={(v) => upravScenu({ seconds: v })}
              format={(v) => (prodlouzit ? t("{s} s navíc", { s: v.toFixed(1) }) : t("{s} s", { s: v.toFixed(1) }))}
            />
            <Prepinac zapnuto={param(popis.data, f, "rewriteHudba", false)} onChange={(v) => upravParams({ rewriteHudba: v })} popisek={t("Podkresová hudba")} />
          </>
        ) : null}

        {rezim === "IMAGE" || rezim === "KEYFRAMES" ? (
          <div className="text-xs text-low">
            {t("Model")}: {t("MiniMax H3 fl2va — pro video z obrázku vždy")}
          </div>
        ) : null}
        <NastaveniVidea popis={popis.data} f={f} upravParams={upravParams} uprav={uprav} ovlada={ovlada(rezim)} profilyMimo={profilyMimo} />
        <Pilulka aktivni={false} onClick={() => uprav({ ...VYCHOZI })}>
          {t("Vymazat formulář")}
        </Pilulka>
      </>
    ),
  });
}
