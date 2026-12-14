import { useState, type ReactNode } from "react";
import { MessageSquare, Plus, Trash2 } from "lucide-react";
import { Chyba, Pilulka } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { KrokBehu, SlotSouboru, ZAKLAD, paramsBehu, useKartaBehu, type Soubor, type ZakladFormulare } from "../ui/beh";
import { RadekRepliky, VLASTNI_ZVUK, VyberHlasu, nahravkaPlati, useNamlouvani, type Nahravka } from "../ui/repliky";
import { karta } from "../karty/karty";
import { t, tk } from "../i18n";

const KLIC = "pocketcomfy.beh.dialogy";
const MAX_POSTAV = 9;
const MAX_REPLIK = 40;

interface Postava {
  key: number;
  fotka: Soubor | null;
  vzhled: string;
  hlas: string;
  hlasNazev: string;
}

interface Replika {
  key: number;
  postava: number;
  text: string;
  podani: string;
  model: string;
  nahravka: Nahravka | null;
}

interface Formular extends ZakladFormulare {
  poznamka: string;
  postavy: Postava[];
  repliky: Replika[];
  prostredi: Soubor | null;
  kamera: string;
}

const VYCHOZI: Formular = { ...ZAKLAD, poznamka: "", postavy: [], repliky: [], prostredi: null, kamera: "STATICKA" };
const KAMERY: Record<string, string> = { STATICKA: tk("Statická"), NAJETI: tk("Pomalé najetí"), ODJEZD: tk("Pomalý odjezd") };

const dalsiKlic = (f: Formular) => Math.max(0, ...f.postavy.map((p) => p.key), ...f.repliky.map((r) => r.key)) + 1;

export function talkScene(f: Formular): Record<string, unknown> {
  return {
    speakers: f.postavy.map((p) => ({
      key: p.key,
      image: p.fotka?.jmeno ?? null,
      look: p.vzhled.trim(),
      voice: p.hlas ? { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: p.hlas, voiceName: p.hlasNazev || p.hlas } : null,
    })),
    lines: f.repliky.map((r) => ({
      key: r.key,
      speakerKey: r.postava,
      text: r.text.trim(),
      podani: r.podani.trim(),
      audio: r.nahravka?.jmeno ?? null,
      spokenText: r.nahravka?.text.trim() ?? "",
      spokenVoice: r.nahravka ? (r.nahravka.hlas === VLASTNI_ZVUK ? VLASTNI_ZVUK : `lib:${r.nahravka.hlas}`) : "",
      spokenPodani: r.nahravka?.podani.trim() ?? "",
      audioSeconds: r.nahravka?.sekundy ?? 0,
      pokus: r.nahravka?.pokus ?? 0,
    })),
    sceneNote: f.poznamka.trim(),
    prostredi: f.prostredi?.jmeno ?? null,
    kamera: f.kamera,
  };
}

export function FormularDialogy({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const { f, uprav, odeslani, krok } = useKartaBehu<Formular>(KLIC, VYCHOZI);
  const nam = useNamlouvani();
  const titul = t(karta("TALK").title);
  const postava = (k: number) => f.postavy.find((p) => p.key === k);
  const cislo = (k: number) => f.postavy.findIndex((p) => p.key === k) + 1;
  const pocetReplik = (k: number) => f.repliky.filter((r) => r.postava === k).length;

  const upravPostavu = (k: number, z: Partial<Postava>) => uprav((st) => ({ postavy: st.postavy.map((p) => (p.key === k ? { ...p, ...z } : p)) }));
  const upravRepliku = (k: number, z: Partial<Replika>) => uprav((st) => ({ repliky: st.repliky.map((r) => (r.key === k ? { ...r, ...z } : r)) }));

  const namluv = async (r: Replika) => {
    const p = postava(r.postava);
    if (!p?.hlas) return;
    const n = await nam.namluv(String(r.key), { text: r.text, model: r.model, hlas: p.hlas, podani: r.podani, pokus: r.nahravka ? r.nahravka.pokus + 1 : 0 });
    if (n) upravRepliku(r.key, { nahravka: n });
  };

  const [chybaZvuku, setChybaZvuku] = useState<string | null>(null);
  const vlastniZvuk = (r: Replika, s: Soubor | null) => {
    setChybaZvuku(null);
    if (!s) return upravRepliku(r.key, { nahravka: null });
    const sekundy = s.meta?.sekund ?? 0;
    if (sekundy <= 0) return setChybaZvuku(t("Délku zvuku se nepodařilo změřit. Vyber jiný soubor."));
    upravRepliku(r.key, { nahravka: { jmeno: s.jmeno, sekundy, model: r.model, text: r.text.trim(), hlas: VLASTNI_ZVUK, podani: r.podani, pokus: 0 } });
  };
  const maVlastniZvuk = (r: Replika) => r.nahravka?.hlas === VLASTNI_ZVUK && nahravkaPlati(r.nahravka, r.text, "", r.podani, r.model);

  const [odebrana, setOdebrana] = useState<{ postava: Postava; misto: number; repliky: { r: Replika; misto: number }[] } | null>(null);
  const odeberPostavu = (p: Postava) => {
    setOdebrana({
      postava: p,
      misto: f.postavy.findIndex((x) => x.key === p.key),
      repliky: f.repliky.flatMap((r, misto) => (r.postava === p.key ? [{ r, misto }] : [])),
    });
    uprav((st) => ({ postavy: st.postavy.filter((x) => x.key !== p.key), repliky: st.repliky.filter((r) => r.postava !== p.key) }));
  };
  const vratPostavu = () => {
    const o = odebrana;
    if (!o) return;
    setOdebrana(null);
    uprav((st) => {
      if (st.postavy.some((x) => x.key === o.postava.key)) return {};
      const postavy = [...st.postavy];
      postavy.splice(Math.min(o.misto, postavy.length), 0, o.postava);
      const repliky = [...st.repliky];
      for (const { r, misto } of o.repliky) if (!repliky.some((x) => x.key === r.key)) repliky.splice(Math.min(misto, repliky.length), 0, r);
      return { postavy, repliky };
    });
  };

  const psane = f.repliky.filter((r) => r.text.trim());
  const duvod = !f.postavy.length
    ? t("Přidej aspoň jednu postavu.")
    : !f.postavy.some((p) => p.fotka)
      ? t("Přidej první postavě fotku.")
      : !psane.length
        ? t("Napiš aspoň jednu repliku.")
        : psane.some((r) => !postava(r.postava)?.fotka)
          ? t("Repliku říká postava bez fotky – doplň jí fotku.")
          : psane.some((r) => !postava(r.postava)?.hlas && !maVlastniZvuk(r))
            ? t("Postava, která mluví, potřebuje vybraný hlas.")
            : psane.some((r) => !nahravkaPlati(r.nahravka, r.text, postava(r.postava)?.hlas ?? "", r.podani, r.model))
              ? psane.some((r) => !r.nahravka)
                ? t("Nech repliky namluvit.")
                : t("Replika se změnila – nech ji namluvit znovu.")
              : nam.bezi
                ? t("Počkej, až se replika namluví.")
                : null;

  const odesli = () => {
    if (duvod || odeslani.isPending) return;
    odeslani.mutate({
      telo: {
        karta: "TALK",
        zadani: { params: paramsBehu(f, { prompt: f.poznamka.trim() }), talkScene: talkScene(f) },
        vstupy: { obrazky: [...f.postavy.map((p) => p.fotka?.jmeno), f.prostredi?.jmeno].filter((x): x is string => !!x) },
      },
      info: {
        zadani: f.poznamka.trim() || psane[0]?.text.trim() || titul,
        nazev: titul,
        pomer: "",
        sekundy: Math.round(psane.reduce((s, r) => s + (r.nahravka?.sekundy ?? 0), 0)),
        cesta: karta("TALK").cesta,
      },
    });
  };

  const doNastaveni = !f.postavy.length || !f.postavy.some((p) => p.fotka) ||
    psane.some((r) => !postava(r.postava)?.fotka || (!postava(r.postava)?.hlas && !maVlastniZvuk(r)));

  return ramec({
    doNastaveni,
    souhrn: [titul, t("{n} postav", { n: f.postavy.length }), t("{n} replik", { n: f.repliky.length })].join(" · "),
    pole: (
      <PoleZadani
        hodnota={f.poznamka}
        onChange={(v) => uprav({ poznamka: v })}
        onOdeslat={odesli}
        placeholder={t("Poznámka ke scéně — kde jsou, co dělají (nepovinné)")}
        popisek={t("Vygenerovat video")}
        ikona={<MessageSquare size={18} />}
        duvod={duvod}
        chyba={odeslani.isError ? (odeslani.error as Error).message : null}
        odesila={odeslani.isPending}
        volitelne
        pod={
          <>
            <KrokBehu krok={krok} />
            <div className="grid gap-2">
              {f.repliky.map((r) => {
                const p = postava(r.postava);
                return (
                  <div key={r.key} className="grid gap-1.5">
                    <div className="flex flex-wrap items-center gap-1.5">
                      {f.postavy.map((x) => (
                        <Pilulka key={x.key} aktivni={x.key === r.postava} onClick={() => upravRepliku(r.key, { postava: x.key })}>
                          {t("Postava {n}", { n: cislo(x.key) })}
                        </Pilulka>
                      ))}
                      <button type="button" className="ml-auto text-low hover:text-varovani" onClick={() => uprav((st) => ({ repliky: st.repliky.filter((x) => x.key !== r.key) }))} aria-label={t("Smazat repliku")}>
                        <Trash2 size={16} />
                      </button>
                    </div>
                    <RadekRepliky
                      kdo={p ? t("Postava {n}", { n: cislo(p.key) }) : ""}
                      text={r.text}
                      onText={(v) => upravRepliku(r.key, { text: v })}
                      podani={r.podani}
                      onPodani={(v) => upravRepliku(r.key, { podani: v })}
                      model={r.model}
                      onModel={(m) => upravRepliku(r.key, { model: m })}
                      nahravka={r.nahravka}
                      platna={nahravkaPlati(r.nahravka, r.text, p?.hlas ?? "", r.podani, r.model)}
                      onNamluvit={() => void namluv(r)}
                      pracuje={nam.klic === String(r.key)}
                      poznamka={nam.poznamka}
                      zablokovano={nam.bezi}
                      duvod={p?.hlas ? null : t("Vyber postavě hlas.")}
                    />
                    {r.text.trim() ? (
                      <SlotSouboru
                        druh="zvuk"
                        drobny
                        popisek={t("Vlastní zvuk místo namluvení (nepovinné)")}
                        hodnota={r.nahravka?.hlas === VLASTNI_ZVUK ? { jmeno: r.nahravka.jmeno, nazev: r.nahravka.jmeno.split("/").pop() ?? r.nahravka.jmeno, meta: null } : null}
                        onChange={(s) => vlastniZvuk(r, s)}
                      />
                    ) : null}
                  </div>
                );
              })}
              <Chyba text={nam.chyba} />
              <Chyba text={chybaZvuku} />
              {f.postavy.length && f.repliky.length < MAX_REPLIK ? (
                <button
                  type="button"
                  onClick={() => uprav((st) => ({ repliky: [...st.repliky, { key: dalsiKlic(st), postava: st.postavy[st.repliky.length % st.postavy.length].key, text: "", podani: "", model: "higgs", nahravka: null }] }))}
                  className="inline-flex items-center gap-1.5 justify-self-start rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:border-primarni/60 hover:text-hi"
                >
                  <Plus size={16} /> {t("Přidat repliku")}
                </button>
              ) : null}
            </div>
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
                <span className="text-sm font-semibold text-hi">{t("Postava {n}", { n: i + 1 })}</span>
                <button
                  type="button"
                  className="dotyk grid h-8 w-8 place-items-center rounded-full text-low hover:bg-plocha3 hover:text-varovani"
                  onClick={() => odeberPostavu(p)}
                  title={pocetReplik(p.key) ? t("Odebrat postavu i s jejími replikami ({n})", { n: pocetReplik(p.key) }) : t("Odebrat postavu")}
                  aria-label={pocetReplik(p.key) ? t("Odebrat postavu i s jejími replikami ({n})", { n: pocetReplik(p.key) }) : t("Odebrat postavu")}
                >
                  <Trash2 size={16} />
                </button>
              </div>
              <SlotSouboru druh="obrazek" popisek={t("Fotka")} hodnota={p.fotka} onChange={(fotka) => upravPostavu(p.key, { fotka })} />
              <input
                value={p.vzhled}
                onChange={(e) => upravPostavu(p.key, { vzhled: e.target.value })}
                placeholder={t("Oblečení, věk… (nepovinné)")}
                className="rounded-xl border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi"
                aria-label={t("Vzhled")}
              />
              <VyberHlasu povinny popisek={t("Hlas")} hlas={p.hlas} onChange={(hlas, hlasNazev) => upravPostavu(p.key, { hlas, hlasNazev })} />
            </div>
          ))}
          {odebrana ? (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-obrys px-3 py-2 text-[13px] text-mid">
              <span>{odebrana.repliky.length ? t("Postava odebrána i s replikami ({n}).", { n: odebrana.repliky.length }) : t("Postava odebrána.")}</span>
              <button type="button" onClick={vratPostavu} className="dotyk font-semibold text-akcent hover:text-hi">
                {t("Vrátit")}
              </button>
            </div>
          ) : null}
          {f.postavy.length < MAX_POSTAV ? (
            <button
              type="button"
              onClick={() => uprav((st) => ({ postavy: [...st.postavy, { key: dalsiKlic(st), fotka: null, vzhled: "", hlas: "", hlasNazev: "" }] }))}
              className="inline-flex items-center gap-1.5 justify-self-start rounded-full border border-obrys px-3.5 py-1.5 text-sm font-semibold text-mid hover:border-primarni/60 hover:text-hi"
            >
              <Plus size={16} /> {t("Přidat postavu")}
            </button>
          ) : null}
        </Sekce>
        <Sekce nazev={t("Prostředí")}>
          <SlotSouboru druh="obrazek" popisek={t("Fotka prostředí (nepovinné)")} hodnota={f.prostredi} onChange={(prostredi) => uprav({ prostredi })} />
        </Sekce>
        <Sekce nazev={t("Kamera")}>
          <div className="flex flex-wrap gap-1.5">
            {Object.keys(KAMERY).map((k) => (
              <Pilulka key={k} aktivni={f.kamera === k} onClick={() => uprav({ kamera: k })}>
                {t(KAMERY[k])}
              </Pilulka>
            ))}
          </div>
        </Sekce>
      </>
    ),
  });
}
