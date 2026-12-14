import { type ReactNode } from "react";
import { Images, Plus, Trash2 } from "lucide-react";
import { Chyba, Pilulka, Posuvnik, Prepinac } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, SlotSouboru, ZAKLAD, paramsBehu, useKartaBehu, type Soubor, type ZakladFormulare } from "../ui/beh";
import { RadekRepliky, VyberHlasu, nahravkaPlati, useNamlouvani, type Nahravka } from "../ui/repliky";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.scenar";
const MAX_SCEN = 12;
const MIN_S = 3;
const maxS = (i: number) => (i === 0 ? 15 : 14);

interface Postava {
  key: number;
  jmeno: string;
  fotka: Soubor | null;
  popis: string;
  hlas: string;
  hlasNazev: string;
}
interface Misto {
  key: number;
  nazev: string;
  fotka: Soubor | null;
  popis: string;
}
interface Replika {
  key: number;
  postava: number;
  text: string;
  podani: string;
  model: string;
  nahravka: Nahravka | null;
}
interface Scena {
  key: number;
  sObrazkem: boolean;
  obrazek: Soubor | null;
  popis: string;
  sekundy: number;
  postavy: number[];
  misto: number | null;
  repliky: Replika[];
  prechod: string;
  naMluvciho: boolean;
}
interface Formular extends ZakladFormulare {
  postavy: Postava[];
  mista: Misto[];
  sceny: Scena[];
}

const novaScena = (key: number): Scena => ({ key, sObrazkem: true, obrazek: null, popis: "", sekundy: 6, postavy: [], misto: null, repliky: [], prechod: "STRIH", naMluvciho: false });
const VYCHOZI: Formular = { ...ZAKLAD, postavy: [], mista: [], sceny: [novaScena(1)] };
const PRECHODY: Record<string, string> = { STRIH: tk("Střih"), PLYNULE: tk("Napojit na latent") };

const dalsiKlic = (f: Formular) =>
  Math.max(0, ...f.postavy.map((p) => p.key), ...f.mista.map((m) => m.key), ...f.sceny.map((s) => s.key), ...f.sceny.flatMap((s) => s.repliky.map((r) => r.key))) + 1;

export function obrazkovyScenar(f: Formular): Record<string, unknown> {
  return {
    postavy: f.postavy.map((p) => ({
      key: p.key,
      jmeno: p.jmeno.trim(),
      image: p.fotka?.jmeno ?? null,
      popis: p.popis.trim(),
      hlas: p.hlas ? { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: p.hlas, voiceName: p.hlasNazev || p.hlas } : null,
    })),
    mista: f.mista.map((m) => ({ key: m.key, nazev: m.nazev.trim(), image: m.fotka?.jmeno ?? null, popis: m.popis.trim() })),
    sceny: f.sceny.map((s) => ({
      key: s.key,
      sObrazkem: s.sObrazkem,
      obrazek: s.sObrazkem ? (s.obrazek?.jmeno ?? null) : null,
      popis: s.popis.trim(),
      sekundy: s.sekundy,
      postavy: s.postavy,
      misto: s.misto,
      prechod: s.prechod,
      naMluvciho: s.naMluvciho,
      repliky: s.repliky.map((r) => ({
        key: r.key,
        speakerKey: r.postava,
        text: r.text.trim(),
        podani: r.podani.trim(),
        audio: r.nahravka?.jmeno ?? null,
        spokenText: r.nahravka?.text.trim() ?? "",
        spokenVoice: r.nahravka ? `lib:${r.nahravka.hlas}` : "",
        spokenPodani: r.nahravka?.podani.trim() ?? "",
        audioSeconds: r.nahravka?.sekundy ?? 0,
        pokus: r.nahravka?.pokus ?? 0,
      })),
    })),
  };
}

const VSTUP = "rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi";
const PRIDAT = "inline-flex items-center gap-1.5 justify-self-start rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:border-primarni/60 hover:text-hi";

export function FormularObrazkovyScenar({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const nam = useNamlouvani();
  const titul = t(karta("SCENAR").title);
  const nazevPostavy = (k: number) => {
    const i = f.postavy.findIndex((p) => p.key === k);
    return f.postavy[i]?.jmeno.trim() || t("Postava {n}", { n: i + 1 });
  };
  const hlasPostavy = (k: number) => f.postavy.find((p) => p.key === k)?.hlas ?? "";

  const upravScenu = (k: number, z: Partial<Scena> | ((s: Scena) => Partial<Scena>)) =>
    uprav((st) => ({ sceny: st.sceny.map((s) => (s.key === k ? { ...s, ...(typeof z === "function" ? z(s) : z) } : s)) }));
  const upravRepliku = (sk: number, rk: number, z: Partial<Replika>) =>
    upravScenu(sk, (s) => ({ repliky: s.repliky.map((r) => (r.key === rk ? { ...r, ...z } : r)) }));
  const upravPostavu = (k: number, z: Partial<Postava>) => uprav((st) => ({ postavy: st.postavy.map((p) => (p.key === k ? { ...p, ...z } : p)) }));
  const upravMisto = (k: number, z: Partial<Misto>) => uprav((st) => ({ mista: st.mista.map((m) => (m.key === k ? { ...m, ...z } : m)) }));

  const namluv = async (sk: number, r: Replika) => {
    const hlas = hlasPostavy(r.postava);
    if (!hlas) return;
    const n = await nam.namluv(`${sk}:${r.key}`, { text: r.text, model: r.model, hlas, podani: r.podani, pokus: r.nahravka ? r.nahravka.pokus + 1 : 0 });
    if (n) upravRepliku(sk, r.key, { nahravka: n });
  };

  const prvni = f.sceny[0];
  const maFotku = (k: number) => !!f.postavy.find((p) => p.key === k)?.fotka;
  const vada = (): string | null => {
    if (!f.sceny.length) return t("Přidej aspoň jednu scénu.");
    if (prvni && !prvni.popis.trim() && !(prvni.sObrazkem && prvni.obrazek)) return t("Popiš první scénu, nebo k ní vlož obrázek.");
    for (const [i, s] of f.sceny.entries()) {
      if (s.sObrazkem && !s.obrazek) return t("Scéna {n}: vyber obrázek, nebo ji přepni na „Jen text“.", { n: i + 1 });
      if (!s.sObrazkem && !s.popis.trim()) return t("Scéna {n}: napiš, co se v ní děje.", { n: i + 1 });
      const psane = s.repliky.filter((r) => r.text.trim());
      if (psane.some((r) => !maFotku(r.postava))) return t("Scéna {n}: replika patří postavě bez fotky – vyber postavu s fotkou.", { n: i + 1 });
      const spatna = psane.find((r) => hlasPostavy(r.postava) && !nahravkaPlati(r.nahravka, r.text, hlasPostavy(r.postava), r.podani, r.model));
      if (spatna) return spatna.nahravka ? t("Replika se změnila – nech ji namluvit znovu.") : t("Nech repliky namluvit.");
    }
    return nam.bezi ? t("Počkej, až se replika namluví.") : null;
  };
  const duvod = vada();

  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    const obrazky = [
      ...f.postavy.map((p) => p.fotka?.jmeno),
      ...f.mista.map((m) => m.fotka?.jmeno),
      ...f.sceny.map((s) => (s.sObrazkem ? s.obrazek?.jmeno : undefined)),
    ].filter((x): x is string => !!x);
    odeslani.mutate({
      telo: {
        karta: "SCENAR",
        zadani: { params: paramsBehu(f, { prompt: prvni?.popis.trim() ?? "" }), obrazkovyScenar: obrazkovyScenar(f) },
        vstupy: { obrazky: [...new Set(obrazky)] },
      },
      info: {
        zadani: prvni?.popis.trim() || titul,
        nazev: titul,
        pomer: "",
        sekundy: Math.round(f.sceny.reduce((a, s) => a + s.sekundy, 0)),
        cesta: karta("SCENAR").cesta,
      },
    });
  };

  return ramec({
    souhrn: [titul, t("{n} scén", { n: f.sceny.length }), `${f.sceny.reduce((a, s) => a + s.sekundy, 0).toFixed(0)} s`].join(" · "),
    pole: (
      <PoleZadani
        hodnota={prvni?.popis ?? ""}
        onChange={(v) => prvni && upravScenu(prvni.key, { popis: v })}
        onOdeslat={odesli}
        placeholder={t("Co se děje v první scéně — vlastními slovy")}
        popisek={t("Vygenerovat film")}
        ikona={<Images size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        pod={
          <>
            <KrokBehu krok={krok} />
            {f.sceny.map((s, i) => (
              <div key={s.key} className="grid gap-2 rounded-2xl border border-obrys bg-plocha1 p-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-sm font-semibold text-hi">{t("Scéna {n}", { n: i + 1 })}</span>
                  {f.sceny.length > 1 ? (
                    <button type="button" className="text-low hover:text-varovani" onClick={() => uprav((st) => ({ sceny: st.sceny.filter((x) => x.key !== s.key) }))} aria-label={t("Smazat scénu")}>
                      <Trash2 size={16} />
                    </button>
                  ) : null}
                </div>
                <div className="flex flex-wrap gap-1.5">
                  <Pilulka aktivni={s.sObrazkem} onClick={() => upravScenu(s.key, { sObrazkem: true })}>
                    {t("S obrázkem")}
                  </Pilulka>
                  <Pilulka aktivni={!s.sObrazkem} onClick={() => upravScenu(s.key, { sObrazkem: false })}>
                    {t("Jen z textu")}
                  </Pilulka>
                </div>
                {s.sObrazkem ? <SlotSouboru druh="obrazek" popisek={t("Obrázek scény")} hodnota={s.obrazek} onChange={(obrazek) => upravScenu(s.key, { obrazek })} /> : null}
                {i > 0 ? (
                  <textarea value={s.popis} onChange={(e) => upravScenu(s.key, { popis: e.target.value })} placeholder={t("Co se ve scéně děje")} className={VSTUP + " min-h-16 resize-y"} />
                ) : null}
                <Posuvnik
                  popisek={t("Délka")}
                  hodnota={s.sekundy}
                  min={MIN_S}
                  max={maxS(i)}
                  krok={0.5}
                  onChange={(v) => upravScenu(s.key, { sekundy: v })}
                  format={(v) => `${v.toFixed(1)} s`}
                />
                {f.postavy.length ? (
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="text-xs text-low">{t("Ve scéně:")}</span>
                    {f.postavy.map((p) => (
                      <Pilulka
                        key={p.key}
                        aktivni={s.postavy.includes(p.key)}
                        onClick={() => upravScenu(s.key, { postavy: s.postavy.includes(p.key) ? s.postavy.filter((x) => x !== p.key) : [...s.postavy, p.key] })}
                      >
                        {nazevPostavy(p.key)}
                      </Pilulka>
                    ))}
                  </div>
                ) : null}
                {f.mista.length ? (
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="text-xs text-low">{t("Kde:")}</span>
                    {f.mista.map((m, j) => (
                      <Pilulka key={m.key} aktivni={s.misto === m.key} onClick={() => upravScenu(s.key, { misto: s.misto === m.key ? null : m.key })}>
                        {m.nazev.trim() || t("Prostředí {n}", { n: j + 1 })}
                      </Pilulka>
                    ))}
                  </div>
                ) : null}
                {i > 0 ? (
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="text-xs text-low">{t("Navázání:")}</span>
                    {Object.keys(PRECHODY).map((p) => (
                      <Pilulka key={p} aktivni={s.prechod === p} onClick={() => upravScenu(s.key, { prechod: p })}>
                        {t(PRECHODY[p])}
                      </Pilulka>
                    ))}
                  </div>
                ) : null}
                {i > 0 && s.prechod === "STRIH" ? (
                  <Prepinac zapnuto={s.naMluvciho} onChange={(v) => upravScenu(s.key, { naMluvciho: v })} popisek={t("Záběr zblízka na toho, kdo mluví")} />
                ) : null}
                {s.repliky.map((r) => (
                  <div key={r.key} className="grid gap-1.5">
                    <div className="flex flex-wrap items-center gap-1.5">
                      {f.postavy.map((p) => (
                        <Pilulka key={p.key} aktivni={r.postava === p.key} onClick={() => upravRepliku(s.key, r.key, { postava: p.key })}>
                          {nazevPostavy(p.key)}
                        </Pilulka>
                      ))}
                      <button type="button" className="ml-auto text-low hover:text-varovani" onClick={() => upravScenu(s.key, { repliky: s.repliky.filter((x) => x.key !== r.key) })} aria-label={t("Smazat repliku")}>
                        <Trash2 size={16} />
                      </button>
                    </div>
                    <RadekRepliky
                      kdo={nazevPostavy(r.postava)}
                      text={r.text}
                      onText={(v) => upravRepliku(s.key, r.key, { text: v })}
                      podani={r.podani}
                      onPodani={(v) => upravRepliku(s.key, r.key, { podani: v })}
                      model={r.model}
                      onModel={(m) => upravRepliku(s.key, r.key, { model: m })}
                      nahravka={r.nahravka}
                      platna={nahravkaPlati(r.nahravka, r.text, hlasPostavy(r.postava), r.podani, r.model)}
                      onNamluvit={() => void namluv(s.key, r)}
                      pracuje={nam.klic === `${s.key}:${r.key}`}
                      poznamka={nam.poznamka}
                      zablokovano={nam.bezi}
                      duvod={hlasPostavy(r.postava) ? null : t("Bez hlasu repliku namluví H3 sám — pro namluvení vyber postavě hlas.")}
                    />
                  </div>
                ))}
                {f.postavy.length ? (
                  <button
                    type="button"
                    className={PRIDAT}
                    onClick={() =>
                      uprav((st) => ({
                        sceny: st.sceny.map((x) =>
                          x.key === s.key ? { ...x, repliky: [...x.repliky, { key: dalsiKlic(st), postava: x.postavy[0] ?? st.postavy[0].key, text: "", podani: "", model: "higgs", nahravka: null }] } : x,
                        ),
                      }))
                    }
                  >
                    <Plus size={16} /> {t("Přidat repliku")}
                  </button>
                ) : null}
              </div>
            ))}
            <Chyba text={nam.chyba} />
            {f.sceny.length < MAX_SCEN ? (
              <button type="button" className={PRIDAT} onClick={() => uprav((st) => ({ sceny: [...st.sceny, novaScena(dalsiKlic(st))] }))}>
                <Plus size={16} /> {t("Přidat scénu")}
              </button>
            ) : null}
            {podPolem}
          </>
        }
      />
    ),
    nastaveni: (
      <>
        <Sekce nazev={t("Postavy")}>
          {f.postavy.map((p, i) => (
            <div key={p.key} className="grid gap-2 rounded-2xl border border-obrys p-3">
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold text-hi">{p.jmeno.trim() || t("Postava {n}", { n: i + 1 })}</span>
                <button
                  type="button"
                  className="text-low hover:text-varovani"
                  aria-label={t("Odebrat postavu")}
                  onClick={() =>
                    uprav((st) => ({
                      postavy: st.postavy.filter((x) => x.key !== p.key),
                      sceny: st.sceny.map((s) => ({ ...s, postavy: s.postavy.filter((x) => x !== p.key), repliky: s.repliky.filter((r) => r.postava !== p.key) })),
                    }))
                  }
                >
                  <Trash2 size={16} />
                </button>
              </div>
              <input value={p.jmeno} onChange={(e) => upravPostavu(p.key, { jmeno: e.target.value })} placeholder={t("Jméno")} className={VSTUP} aria-label={t("Jméno")} />
              <SlotSouboru druh="obrazek" popisek={t("Fotka")} hodnota={p.fotka} onChange={(fotka) => upravPostavu(p.key, { fotka })} />
              <input value={p.popis} onChange={(e) => upravPostavu(p.key, { popis: e.target.value })} placeholder={t("Oblečení, věk… (nepovinné)")} className={VSTUP} aria-label={t("Popis")} />
              <VyberHlasu popisek={t("Hlas")} hlas={p.hlas} onChange={(hlas, hlasNazev) => upravPostavu(p.key, { hlas, hlasNazev })} />
            </div>
          ))}
          <button type="button" className={PRIDAT} onClick={() => uprav((st) => ({ postavy: [...st.postavy, { key: dalsiKlic(st), jmeno: "", fotka: null, popis: "", hlas: "", hlasNazev: "" }] }))}>
            <Plus size={16} /> {t("Přidat postavu")}
          </button>
        </Sekce>
        <Sekce nazev={t("Prostředí")}>
          {f.mista.map((m, i) => (
            <div key={m.key} className="grid gap-2 rounded-2xl border border-obrys p-3">
              <div className="flex items-center justify-between">
                <span className="text-sm font-semibold text-hi">{m.nazev.trim() || t("Prostředí {n}", { n: i + 1 })}</span>
                <button
                  type="button"
                  className="text-low hover:text-varovani"
                  aria-label={t("Odebrat prostředí")}
                  onClick={() => uprav((st) => ({ mista: st.mista.filter((x) => x.key !== m.key), sceny: st.sceny.map((s) => (s.misto === m.key ? { ...s, misto: null } : s)) }))}
                >
                  <Trash2 size={16} />
                </button>
              </div>
              <input value={m.nazev} onChange={(e) => upravMisto(m.key, { nazev: e.target.value })} placeholder={t("Název")} className={VSTUP} aria-label={t("Název")} />
              <SlotSouboru druh="obrazek" popisek={t("Fotka místa")} hodnota={m.fotka} onChange={(fotka) => upravMisto(m.key, { fotka })} />
              <input value={m.popis} onChange={(e) => upravMisto(m.key, { popis: e.target.value })} placeholder={t("Popis místa (nepovinné)")} className={VSTUP} aria-label={t("Popis")} />
            </div>
          ))}
          <button type="button" className={PRIDAT} onClick={() => uprav((st) => ({ mista: [...st.mista, { key: dalsiKlic(st), nazev: "", fotka: null, popis: "" }] }))}>
            <Plus size={16} /> {t("Přidat prostředí")}
          </button>
        </Sekce>
      </>
    ),
  });
}
